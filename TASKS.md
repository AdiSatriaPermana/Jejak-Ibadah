# TASKS — `feat/backend-streak-persistensi`

**Pemilik:** Orang 2 · **Urutan PR ke `main`:** #1 (pertama — semua orang menunggu hasil Anda)
**Modul PDF:** 2 (Pelacakan Ibadah & Streak) + 6 (Preferensi, Ekspor CSV, Reset Data)

---

## Tujuan
Mengubah data ibadah yang saat ini **palsu/in-memory** menjadi nyata: tersimpan di Room,
dihitung dari log, bertahan setelah aplikasi ditutup, dan tersinkron ke Turso bila pengguna login.

## File yang SUDAH disediakan kerangka (tinggal mengisi `TODO`)
| File | Isi kerangka |
|---|---|
| `data/local/entity/StreakFreezeEntity.kt` | Entity kuota freeze 2/bulan |
| `data/local/entity/TasbihHistoryEntity.kt` | Entity counter tasbih |
| `data/preferences/UserPreferencesRepository.kt` | DataStore: sesi, tema, tab, koreksi Hijriah (+ kunci baru) |
| `data/repository/IbadahRepository.kt` | Pintu data Room→UI + metode `TODO` |
| `domain/StreakCalculator.kt` | streak, rekor, status hari ini, jendela koreksi, persentase |
| `util/CsvExporter.kt` | Ekspor CSV nyata |
| `AppDatabase.kt` | 2 entity baru sudah terdaftar (version = 2) |

## Daftar Tugas (berurutan)

1. **Aktifkan Room** — `AppDatabase.getDatabase()` **belum pernah dipanggil** di aplikasi mana pun.
   Buat penyedia singleton (Application class atau di IbadahRepository), aktifkan `exportSchema`,
   dan siapkan `Migration(1, 2)` (jangan `fallbackToDestructiveMigration` — data user bisa hilang).
2. **Lengkapi DAO** — tambahkan query pada blok komentar di `JejakIbadahDao.kt` (freeze, tasbih, log per jenis+ tanggal, hapus penuh).
3. **`UserPreferencesRepository`** — tambahkan kunci kota/koordinat, metode salat, ihtiyati, mode azan
   (dipakai Orang 1) dan lengkapi setter/getter yang masih `TODO`.
4. **`IbadahRepository`** — implementasikan `catatIbadah`, `catatIbadahDenganKoreksi`, `pakaiStreakFreeze`, `backupKeTurso`.
5. **`StreakCalculator`** — implementasikan semua fungsi (aturan status ada di KDoc file).
6. **HomeScreen.kt** — ganti seed in-memory (L104–114) dan seluruh mutasi checklist
   (L281–291, L401–410, L439–448, L466–475, L534–558) ke repository. **Jangan sentuh bagian jadwal salat (L84–138, L845, L868) — milik Orang 1.**
7. **JejakScreen.kt** — ganti `currentStreak`/`longestStreak`/`freezeQuota` (L65–67),
   heatmap sintetis (L72–82), persentase literal (L763), sheet freeze/jeda/koreksi (L511–698), navigasi bulan (L738–747).
8. **SettingsScreen.kt** — hanya **3 bagian ini**: Tema (persist ke DataStore), Ekspor CSV (L721–723 → `CsvExporter` + share intent + `<provider>` FileProvider),
   Hapus Semua Data (L1080–1083 → `clearAllLogs()` + konfirmasi). **Bagian lain milik Orang 1 & 4.**
9. **Sesi** — pindahkan sesi dari SharedPreferences (`AuthViewModel.kt` L23) ke `UserPreferencesRepository`,
   lalu baca `isLoggedIn` di `MainActivity.kt` (L49–53) dan kartu akun `SettingsScreen.kt`.

## BUKAN tugas Anda (jangan disentuh)
- Jadwal salat, adhan2, GPS/kota, azan → **Orang 1** (`feat/backend-jadwal-salat-azan`)
- Kiblat, kompas, kalender Hijriah, dzikir, tasbih-UI → **Orang 3** (`feat/kiblat-dzikir-kalender`)
- Token Turso/BuildConfig, hash password, Navigation Compose, pecahan SettingsScreen → **Orang 4** (`feat/autentikasi-keamanan-nav`)

## Kriteria Selesai (DoD)
- [ ] Checklist harian tersimpan di Room dan **selamat setelah aplikasi ditutup**.
- [ ] Streak, rekor, heatmap, freeze 2/2, dan koreksi H-1..H-3 dihitung dari log (bukan angka `remember`).
- [ ] Persentase "92% Terpenuhi" dihitung, bukan literal.
- [ ] Ekspor CSV menghasilkan berkas nyata yang bisa dibagikan.
- [ ] Hapus semua data benar-benar menghapus (bukan toast).
- [ ] Tema, sesi login, dan tab bertahan setelah aplikasi dibuka ulang.
- [ ] `gradlew build` lolos tanpa error.

## Catatan integrasi
- Kerjakan **sebelum** Orang 1/3/4 menggabungkan PR — mereka memakai `UserPreferencesRepository` dan `IbadahRepository` Anda.
- Setelah selesai, buka PR ke `main` dan minta review; anggota lain menyesuaikan dari branch Anda.
