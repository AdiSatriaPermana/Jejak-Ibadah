<<<<<<< HEAD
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
=======
# TASKS — `feat/kiblat-dzikir-kalender`

**Pemilik:** Orang 3 · **Urutan PR ke `main`:** #3 (setelah Orang 1 & 2)
**Modul PDF:** 4 (Dzikir & Tasbih Digital) + 5 (Kompas Kiblat & Kalender Hijriah)

---

## Tujuan
Mengubah kompas kiblat, kalender Hijriah, dan dzikir/tasbih yang saat ini **purapura/hardcoded** menjadi nyata: sensor GPS asli, konversi kalender sungguhan, dan konten dzikir dari aset + tersimpan di Room.
>>>>>>> main

## File yang SUDAH disediakan kerangka (tinggal mengisi `TODO`)
| File | Isi kerangka |
|---|---|
<<<<<<< HEAD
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
=======
| `domain/QiblaCalculator.kt` | bearing & jarak great-circle ke Ka'bah |
| `domain/HijriCalendarHelper.kt` | konversi Hijriah + jendela mingguan + agenda |
| `service/sensor/CompassSensorManager.kt` | SensorEventListener magnetometer + accelerometer |
| `data/seed/DzikirSeeder.kt` | load `assets/dzikir_data.json` → Room |
| `assets/dzikir_data.json` | struktur kategori (pagi/petang/setelah_salat/doa_harian/tasbih) — **isi kontennya** |

## Daftar Tugas (berurutan)

1. **Isi `assets/dzikir_data.json`** dengan bacaan lengkap (arab, latin, terjemahan, target, rujukan hadis).
2. **`DzikirSeeder`** — parse JSON → `dao.insertAllDzikir`. Jalankan sekali dari aplikasi
   (koordinasi dengan Orang 2 yang membuat pemanggilan `AppDatabase.getDatabase()`).
3. **DzikirScreen.kt** — ganti 5 bacaan hardcoded (L85–140) dengan aliran `getDzikirByKategori`,
   bookmark nyata via `updateFavoritDzikir` (L340–344), dan tombol "Simpan" tasbih (L382, L784)
   yang saat ini **tidak menyimpan apa pun** → `TasbihHistoryEntity` (entity sudah disiapkan Orang 2).
4. **`QiblaCalculator`** — implementasi bearing & haversine; koordinat perangkat dari
   `LocationTracker` milik Orang 1 (jangan ubah namanya).
5. **`CompassSensorManager`** — rotasi jarum real-time, status kalibrasi sensor yang jujur
   (ganti animasi dekoratif L77–89), badge "Tepat Menghadap Kiblat" dihitung dari sudut (L629),
   derajat & jarak di L648/L655 dihitung (bukan literal), koordinat ditampilkan apa adanya.
6. **`HijriCalendarHelper`** — konversi + koreksi dari `UserPreferencesRepository.HIJRI_CORRECTION`
   (kunci sudah disiapkan Orang 2). Ganti 3 array minggu hardcoded (KiblatScreen L94–124),
   tanggal membeku di HomeScreen L86, dan panah navigasi bulan JejakScreen yang tidak berfungsi (L738–747).
7. **Agenda** — daftar hari besar Islam & puasa sunnah dihitung dari kalender (KiblatScreen L881–898).

## BUKAN tugas Anda (jangan disentuh)
- Checklist/streak/heatmap/CSV/tema/sesi/DataStore → **Orang 2**
- Jadwal salat, azan, GPS/kota → **Orang 1**
- Token Turso, Navigation Compose, pemecahan SettingsScreen → **Orang 4**
- HomeScreen bagian jadwal/checklist — kecuali tanggal Hijriah L86 (milik Anda, koordinasikan dengan Orang 1)

## Kriteria Selesai (DoD)
- [ ] Jarum kompas bergerak mengikuti perangkat & berhenti saat layar ditutup (hemat baterai).
- [ ] Derajat kiblat & jarak dihitung dari koordinat asli, badge hanya muncul saat benar-benar menghadap.
- [ ] Tanggal Hijriah dihitung, koreksi ±1 hari dari pengaturan berpengaruh.
- [ ] Dzikir dibaca dari aset → Room; bookmark & counter tasbih bertahan setelah app ditutup.
- [ ] `gradlew build` lolos tanpa error.

## Catatan integrasi
- Butuh `UserPreferencesRepository` (Orang 2) dan `LocationTracker` (Orang 1) — kerjakan asumsi kunci
  yang tertulis di KDoc masing-masing, sesuaikan setelah PR mereka merge.
- Urutan PR: Orang 2 → Orang 1 → **Anda** → Orang 4.
>>>>>>> main
