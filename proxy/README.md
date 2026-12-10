# JejakIbadah API — Proxy Turso (Cloudflare Workers)

Fix keamanan **S9 / Item 1**: token database Turso tidak lagi di-compile ke APK.
Token asli hidup sebagai **secret server** di Worker ini; APK hanya membawa
**app key** yang hanya boleh memanggil 6 operasi yang sudah dikenal.

```
APK  ── X-App-Key ──►  Worker ini  ── Bearer token asli ──►  Turso
                       ├─ allowlist 8 statement SQL
                       └─ rate-limit login per IP (5 gagal → 30s, maks 15 menit)
```

## Struktur

| File | Peran |
|---|---|
| `src/index.ts` | Worker: verifikasi app key, allowlist SQL, rate-limit, teruskan ke Turso |
| `wrangler.toml` | Konfigurasi deploy — **tanpa secret** |
| `.dev.vars` | (lokal, gitignored) secret untuk `wrangler dev` |

## Deploy (sekali saja)

```bash
cd proxy
npm install

# 1. Login Cloudflare (sekali)
npx wrangler login

# 2. Secret 1: token Turso BARU (buat di dashboard Turso → Tokens)
#    JANGAN pakai token lama yang pernah masuk APK — anggap bocor, rotate!
npx wrangler secret put TURSO_TOKEN

# 3. Secret 2: app key acak (yang akan dibawa APK)
node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"
npx wrangler secret put APP_KEY          # tempel hasil di atas

# 4. Deploy
npm run deploy
# Catat URL hasil deploy, mis.: https://jejak-ibadah-api.<akun>.workers.dev
```

## Setelah deploy — sisi aplikasi

1. `local.properties` (tidak pernah di-commit):
   ```
   TURSO_HTTP_URL=https://jejak-ibadah-api.<akun>.workers.dev
   TURSO_AUTH_TOKEN=<app key yang tadi>
   ```
2. **Revoke token Turso LAMA** di dashboard (yang pernah hidup di APK).
3. Build ulang: `.\gradlew.bat build`

## Uji cepat

```bash
# App key salah -> harus 401
curl -s -X POST https://<worker>/v2/pipeline -H "X-App-Key: salah" -d '{}'

# Statement tidak dikenal -> harus 403
curl -s -X POST https://<worker>/v2/pipeline \
  -H "X-App-Key: <app key>" -H "Content-Type: application/json" \
  -d '{"requests":[{"type":"execute","stmt":{"sql":"DROP TABLE users","args":[]}}]}'

# Login 6x salah berturut -> percobaan ke-6 kena 429 (rate-limit server-side)
```

## Batasan jujur (diketahui sebelum rilis)

- **Rate-limit in-memory per-isolate** — counter bisa reset saat Cloudflare
  me-recycle isolate. Cukup untuk ancaman realistis; untuk jaminan kuat
  pindahkan state ke Workers KV (v2).
- **App key tetap di APK** — tapi hanya membuka 6 rute terkontrol; dump tabel,
  DDL liar, dan SQL bebas sudah tertutup oleh allowlist.
- SQL masih berasal dari klien (kontrak lama tidak berubah) — worker menolak
  apa pun di luar 8 statement yang di-hardcode di `src/index.ts`. Jika fungsi
  `TursoClient.kt` ditambah/diubah, **tambahkan statement-nya ke allowlist**.
