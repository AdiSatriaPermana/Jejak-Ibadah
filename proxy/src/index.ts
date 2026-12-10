/**
 * JejakIbadah API — proxy tipis Cloudflare Workers (fix keamanan S9 / Item 1).
 *
 * Masalah yang diselesaikan: token database Turso sebelumnya di-compile ke dalam
 * APK (BuildConfig -> string literal di dex), sehingga siapa pun yang men-decompile
 * APK bisa membaca/mengubah seluruh database termasuk hash password.
 *
 * Desain:
 *  - Token Turso ASLI hanya hidup sebagai secret server (TURSO_TOKEN) di sini.
 *  - APK hanya membawa APP_KEY (header X-App-Key) yang hanya boleh memanggil
 *    endpoint ini.
 *  - Endpoint ini MENERUSKAN body /v2/pipeline dari klien, TAPI hanya setelah
 *    melewati ALLOWLIST statement: hanya 8 statement yang dikenal aplikasi
 *    (5 auth + CREATE TABLE backup + 2 varian INSERT log) yang boleh lewat.
 *    Statement lain (DDL liar, SELECT bebas, DROP, ...) ditolak -> menutup
 *    celah "kirim SQL apa saja ke worker".
 *  - Rate-limit login SERVER-SIDE (5 gagal -> kunci 30s, mengganda, maks 15
 *    menit, per IP) — penguat S3 yang tidak bisa di-bypass dari APK.
 *
 * Catatan jujur: state rate-limit in-memory per-isolate Cloudflare; isolasi bisa
 * recycle sehingga counter bisa reset. Cukup untuk ancaman realistis; untuk
 * jaminan kuat pindahkan ke Workers KV (v2).
 */

export interface Env {
  /** URL dasar Turso HTTP API (tanpa /v2/pipeline) — [vars] di wrangler.toml. */
  TURSO_HTTP_URL: string;
  /** Token database Turso ASLI — secret server, TIDAK PERNAH masuk APK. */
  TURSO_TOKEN: string;
  /** App key yang dibawa APK (header X-App-Key). */
  APP_KEY: string;
}

// ---------------------------------------------------------------------------
// Allowlist statement — bentuk ternormalisasi (semua spasi jadi satu).
// Sumbernya persis 6 fungsi di TursoClient.kt aplikasi.
// ---------------------------------------------------------------------------

type StmtKind =
  | "email-exists"
  | "register"
  | "fetch-user"
  | "login"
  | "reset-password"
  | "backup-table"
  | "backup-insert";

interface AllowedStmt {
  /** SQL ternormalisasi (whitespace di-collapse). */
  sql: string;
  /** Jumlah argumen `?` yang wajib. */
  args: number;
  kind: StmtKind;
}

const ALLOWED: AllowedStmt[] = [
  {
    kind: "email-exists",
    args: 1,
    sql: "SELECT 1 FROM app_users WHERE email = ? LIMIT 1",
  },
  {
    kind: "register",
    args: 4,
    sql:
      "INSERT INTO app_users (full_name, email, password_hash, device_info) " +
      "VALUES (?, ?, ?, ?) ON CONFLICT(email) DO NOTHING",
  },
  {
    kind: "fetch-user",
    args: 1,
    sql:
      "SELECT id, full_name, email, device_info, created_at, password_hash " +
      "FROM app_users WHERE email = ? LIMIT 1",
  },
  {
    kind: "login",
    args: 2,
    sql:
      "SELECT id, full_name, email, device_info, created_at " +
      "FROM app_users WHERE email = ? AND password_hash = ? LIMIT 1",
  },
  {
    kind: "reset-password",
    args: 2,
    sql: "UPDATE app_users SET password_hash = ? WHERE email = ?",
  },
  {
    kind: "backup-table",
    args: 0,
    sql:
      "CREATE TABLE IF NOT EXISTS ibadah_log ( " +
      "email TEXT NOT NULL, tanggal TEXT NOT NULL, type_kode TEXT NOT NULL, " +
      "status TEXT NOT NULL, jumlah INTEGER, waktu_catat INTEGER NOT NULL, " +
      "PRIMARY KEY (email, tanggal, type_kode) )",
  },
  {
    kind: "backup-insert",
    args: 5,
    sql:
      "INSERT INTO ibadah_log (email, tanggal, type_kode, status, jumlah, waktu_catat) " +
      "VALUES (?, ?, ?, ?, NULL, ?) ON CONFLICT(email, tanggal, type_kode) DO UPDATE SET " +
      "status = excluded.status, jumlah = excluded.jumlah, waktu_catat = excluded.waktu_catat",
  },
  {
    kind: "backup-insert",
    args: 6,
    sql:
      "INSERT INTO ibadah_log (email, tanggal, type_kode, status, jumlah, waktu_catat) " +
      "VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT(email, tanggal, type_kode) DO UPDATE SET " +
      "status = excluded.status, jumlah = excluded.jumlah, waktu_catat = excluded.waktu_catat",
  },
];

/** Lookup cepat: SQL ternormalisasi -> entri allowlist. */
const ALLOWED_BY_SQL = new Map<string, AllowedStmt>(
  ALLOWED.map((e) => [e.sql, e])
);

function normalizeSql(sql: string): string {
  return sql.replace(/\s+/g, " ").trim();
}

// ---------------------------------------------------------------------------
// Rate-limit login (S3, sisi server)
// ---------------------------------------------------------------------------

const MAX_FAILS = 5;
const BASE_LOCK_MS = 30_000; // 30 detik
const MAX_LOCK_MS = 900_000; // 15 menit

interface AttemptState {
  fails: number;
  lockedUntil: number;
}

/** Per IP — in-memory per isolate (lihat catatan jujur di atas). */
const loginAttempts = new Map<string, AttemptState>();

function lockDurationMs(fails: number): number {
  // Kegagalan ke-5 -> 30s, lalu mengganda tiap kegagalan, maks 15 menit.
  const over = Math.max(0, fails - MAX_FAILS);
  return Math.min(BASE_LOCK_MS * 2 ** over, MAX_LOCK_MS);
}

// ---------------------------------------------------------------------------
// Util
// ---------------------------------------------------------------------------

/** Perbandingan waktu-konstan sederhana untuk app key. */
function ctEqual(a: string, b: string): boolean {
  const enc = new TextEncoder();
  const ab = enc.encode(a);
  const bb = enc.encode(b);
  if (ab.length !== bb.length) return false;
  let diff = 0;
  for (let i = 0; i < ab.length; i++) diff |= ab[i] ^ bb[i];
  return diff === 0;
}

function jsonError(status: number, message: string): Response {
  return new Response(JSON.stringify({ error: message }), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

const MAX_BODY_BYTES = 512 * 1024; // 512 KB — cukup untuk batch backup
const MAX_STATEMENTS = 1_000; // proteksi batch wajar

interface PipelineCheck {
  ok: boolean;
  reason?: string;
  /** Apakah pipeline memuat percobaan login. */
  hasLogin: boolean;
  /** Apakah pipeline memuat reset-password (dihitung juga sebagai autentikasi). */
  hasAuthSensitive: boolean;
}

/**
 * Validasi struktural + allowlist seluruh request dalam body pipeline.
 * Mengembalikan flag login/reset-password untuk rate-limit.
 */
function validatePipeline(body: unknown): PipelineCheck {
  if (typeof body !== "object" || body === null) {
    return { ok: false, reason: "body bukan objek", hasLogin: false, hasAuthSensitive: false };
  }
  const requests = (body as { requests?: unknown }).requests;
  if (!Array.isArray(requests) || requests.length === 0) {
    return { ok: false, reason: "requests kosong", hasLogin: false, hasAuthSensitive: false };
  }
  if (requests.length > MAX_STATEMENTS + 1) {
    return { ok: false, reason: "terlalu banyak statement", hasLogin: false, hasAuthSensitive: false };
  }

  let hasLogin = false;
  let hasAuthSensitive = false;

  for (const r of requests) {
    if (typeof r !== "object" || r === null) {
      return { ok: false, reason: "request bukan objek", hasLogin, hasAuthSensitive };
    }
    const type = (r as { type?: unknown }).type;
    if (type === "close") continue;
    if (type !== "execute") {
      return { ok: false, reason: `tipe request tidak diizinkan: ${String(type)}`, hasLogin, hasAuthSensitive };
    }

    const stmt = (r as { stmt?: unknown }).stmt;
    if (typeof stmt !== "object" || stmt === null) {
      return { ok: false, reason: "stmt bukan objek", hasLogin, hasAuthSensitive };
    }
    const sqlRaw = (stmt as { sql?: unknown }).sql;
    if (typeof sqlRaw !== "string" || sqlRaw.length === 0) {
      return { ok: false, reason: "sql kosong", hasLogin, hasAuthSensitive };
    }
    const argsRaw = (stmt as { args?: unknown }).args;
    const args = Array.isArray(argsRaw) ? argsRaw : [];

    const entry = ALLOWED_BY_SQL.get(normalizeSql(sqlRaw));
    if (!entry) {
      // Statement tidak dikenal -> tolak. Ini penutup celah injeksi SQL.
      return { ok: false, reason: "statement tidak diizinkan", hasLogin, hasAuthSensitive };
    }
    if (args.length !== entry.args) {
      return {
        ok: false,
        reason: `jumlah argumen tidak sesuai untuk ${entry.kind}`,
        hasLogin,
        hasAuthSensitive,
      };
    }
    for (const a of args) {
      if (typeof a !== "object" || a === null) {
        return { ok: false, reason: "argumen bukan objek", hasLogin, hasAuthSensitive };
      }
      const t = (a as { type?: unknown }).type;
      const v = (a as { value?: unknown }).value;
      const valid =
        (t === "text" && typeof v === "string") ||
        (t === "integer" && typeof v === "number" && Number.isInteger(v));
      if (!valid) {
        return { ok: false, reason: "tipe argumen tidak valid", hasLogin, hasAuthSensitive };
      }
    }

    if (entry.kind === "login") hasLogin = true;
    if (entry.kind === "login" || entry.kind === "reset-password") hasAuthSensitive = true;
  }

  return { ok: true, hasLogin, hasAuthSensitive };
}

/** Apakah respons login sukses (ada baris -> kredensial cocok). */
function loginSucceeded(upstreamText: string): boolean {
  try {
    const parsed = JSON.parse(upstreamText) as {
      results?: Array<{ type?: string; response?: { result?: { rows?: unknown[] } } }>;
    };
    const first = parsed.results?.[0];
    const rows = first?.response?.result?.rows;
    return Array.isArray(rows) && rows.length > 0;
  } catch {
    return false; // respons tak terbaca -> anggap gagal (konservatif)
  }
}

// ---------------------------------------------------------------------------
// Handler
// ---------------------------------------------------------------------------

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    // 1. Metode & path
    if (request.method !== "POST") {
      return jsonError(405, "method not allowed");
    }
    const path = new URL(request.url).pathname;
    if (path !== "/v2/pipeline") {
      return jsonError(404, "not found");
    }

    // 2. Konfigurasi server wajib lengkap (deteksi dini saat deploy pertama)
    if (!env.TURSO_TOKEN || !env.APP_KEY || !env.TURSO_HTTP_URL) {
      return jsonError(500, "konfigurasi server belum lengkap");
    }

    // 3. App key (APK hanya membawa kunci terbatas ini)
    const givenKey = request.headers.get("X-App-Key") ?? "";
    if (!ctEqual(givenKey, env.APP_KEY)) {
      return jsonError(401, "app key tidak valid");
    }

    // 4. Baca & batasi body
    const text = await request.text();
    if (text.length > MAX_BODY_BYTES) {
      return jsonError(413, "body terlalu besar");
    }

    // 5. Validasi struktural + allowlist SQL
    let body: unknown;
    try {
      body = JSON.parse(text);
    } catch {
      return jsonError(400, "body bukan JSON valid");
    }
    const check = validatePipeline(body);
    if (!check.ok) {
      return jsonError(403, check.reason ?? "permintaan ditolak");
    }

    // 6. Rate-limit login server-side (sebelum menyentuh Turso)
    const ip = request.headers.get("CF-Connecting-IP") ?? "unknown";
    const now = Date.now();
    if (check.hasAuthSensitive) {
      const state = loginAttempts.get(ip);
      if (state && now < state.lockedUntil) {
        const waitSec = Math.ceil((state.lockedUntil - now) / 1000);
        return jsonError(429, `terlalu banyak percobaan, coba lagi dalam ${waitSec} detik`);
      }
    }

    // 7. Teruskan ke Turso dengan token asli (secret server)
    let upstream: Response;
    try {
      upstream = await fetch(`${env.TURSO_HTTP_URL}/v2/pipeline`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${env.TURSO_TOKEN}`,
          "Content-Type": "application/json",
        },
        body: text,
      });
    } catch {
      return jsonError(502, "turso tidak terjangkau");
    }

    const upstreamText = await upstream.text();

    // 8. Catat hasil login untuk rate-limit
    if (check.hasLogin && upstream.ok) {
      if (loginSucceeded(upstreamText)) {
        loginAttempts.delete(ip); // sukses -> reset counter (sesuai kontrak S3)
      } else {
        const state = loginAttempts.get(ip) ?? { fails: 0, lockedUntil: 0 };
        state.fails += 1;
        if (state.fails >= MAX_FAILS) {
          state.lockedUntil = Date.now() + lockDurationMs(state.fails);
        }
        loginAttempts.set(ip, state);
      }
    }

    // 9. Teruskan respons apa adanya (kontrak JSON dengan aplikasi tidak berubah)
    return new Response(upstreamText, {
      status: upstream.status,
      headers: { "Content-Type": "application/json" },
    });
  },
} satisfies ExportedHandler<Env>;
