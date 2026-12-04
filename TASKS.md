# TASKS — `feat/autentikasi-keamanan-nav`

**Pemilik:** Orang 4 · **Urutan PR ke `main`:** #4 (terakhir)
**Modul PDF:** 1 (Autentikasi & Persistensi Sesi) + perbaikan fondasi/keamanan

---

## ⚠️ TUGAS MENDESAK — Keamanan (kerjakan PERTAMA)
1. **Rotasi token Turso** — token lama (`TursoClient.kt` L21-22) sudah ter-commit ke GitHub **publik**
   dan mengendalikan tabel `app_users` (termasuk semua hash password). Buat token BARU di dashboard Turso.
2. **Pindahkan kredensial dari source code:**
   - tambahkan `TURSO_HTTP_URL=` dan `TURSO_AUTH_TOKEN=` ke `local.properties` (sudah di-.gitignore),
   - baca lewat `BuildConfig` (aktifkan `buildConfig = true` + `buildConfigField` di `app/build.gradle.kts`),
   - ganti konstanta hardcoded di `TursoClient.kt` L21-22.

## File yang SUDAH disediakan kerangka (tinggal mengisi `TODO`)
| File | Isi kerangka |
|---|---|
| `util/Security.kt` | hash password bersalt (PBKDF2) + verifikasi + kompatibilitas lama |
| `ui/navigation/Routes.kt` | konstanta rute |
| `ui/navigation/NavGraph.kt` | kerangka NavHost Navigation Compose |
| `ui/components/settings/{Account,Theme,Prayer,Data}Section.kt` | 4 bagian hasil pemecahan SettingsScreen |
| `app/build.gradle.kts` | dependensi `navigation-compose:2.10.2` |

## Daftar Tugas (berurutan)

3. **Perbaiki password** — `AuthViewModel.kt` L170-173 (SHA-256 tanpa salt) → `Security.kt`.
   Putuskan migrasi hash akun lama.
4. **Tombol Google palsu** (`LoginScreen.kt` L296-300) — saat ini diam-diam menjalankan
   `continueAsOfflineGuest()` sambil menjanjikan "Pencadangan streak otomatis". **Pilih:**
   implementasi Google Sign-In asli **atau** ganti label/deskripsi menjadi jujur ("Lanjutkan tanpa akun").
5. **Bug sesi** — `AuthViewModel.kt` L67-70: register selalu menyimpan sesi walau user tidak
   mencentang "Ingat Saya"; samakan dengan perilaku login (L104-111).
6. **Pecah `SettingsScreen.kt` (1.251 baris)** menjadi 4 komponen di `ui/components/settings/`
   (kerangka sudah ada) → memperkecil konflik merge untuk Orang 1 & 2.
7. **Adopsi Navigation Compose** — pindahkan routing `when(route)` di `MainActivity.kt` L89-179
   ke `NavGraph.kt`, hapus `BackHandler` manual (L80-86), startDestination ditentukan sesi login.
8. **Mutasi kecil:** kapt → KSP (`libs.versions.toml`), aktifkan `exportSchema` Room
   (berkoordinasi dengan Orang 2), selaraskan README dengan struktur yang benar-benar ada.

## BUKAN tugas Anda (jangan disentuh)
- Streak/checklist/heatmap/CSV/tema/DataStore → **Orang 2**
- Jadwal salat, azan, GPS → **Orang 1**
- Kiblat, dzikir, kalender → **Orang 3**

## Kriteria Selesai (DoD)
- [ ] Tidak ada lagi token/URL Turso di source code (tercari dengan grep `eyJhbGciOi` = kosong).
- [ ] Token lama sudah dirotasi di dashboard dan tidak berfungsi lagi.
- [ ] Password tersimpan bersalt; akun lama tetap bisa masuk (atau dimigrasikan).
- [ ] Tidak ada klaim fitur palsu di UI (Google sign-in, badge "SQLITE TERENKRIPSI" L138 — perbaiki bila menyesatkan).
- [ ] SettingsScreen terpecah menjadi komponen; navigasi memakai Navigation Compose.
- [ ] `gradlew build` lolos tanpa error.

## Catatan integrasi
- PR terakhir — selesaikan setelah Orang 1-3 merge agar konflik kecil.
- Butuh `UserPreferencesRepository` (Orang 2) untuk menyimpan sesi.
