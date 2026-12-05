# TASKS — `feat/backend-jadwal-salat-azan`

**Pemilik:** Orang 1 · **Urutan PR ke `main`:** #2 (setelah Orang 2)
**Modul PDF:** 3 (Jadwal Salat Kemenag RI & Pengingat Azan)

---

## Tujuan
Mengganti jadwal salat **hardcoded** dengan hitungan nyata (adhan2), menambahkan GPS/kota,
countdown yang benar, dan alarm azan tepat waktu + audio.

## File yang SUDAH disediakan kerangka (tinggal mengisi `TODO`)
| File | Isi kerangka |
|---|---|
| `domain/PrayerTimeCalculator.kt` | `hitungJadwal`, `salatBerikutnya`, `namaKotaAktif` |
| `service/location/LocationTracker.kt` | FusedLocationProvider → StateFlow koordinat |
| `service/alarm/AzanAlarmScheduler.kt` | jadwalkan/batalkan alarm exact |
| `service/alarm/AzanReceiver.kt` | notifikasi + audio azan (sudah terdaftar di manifest) |
| `res/raw/catatan_audio_azan.txt` | penanda: letakkan `azan_subuh` & `azan_umum` di sini |
| `AndroidManifest.xml` | izin lokasi/exact-alarm/notifikasi/boot sudah ditambahkan |
| `app/build.gradle.kts` | dependensi `adhan2:0.0.6`, `play-services-location:21.4.0`, `work-runtime-ktx:2.12.0` |

## Daftar Tugas (berurutan)

1. **Isi `PrayerTimeCalculator`** — metode Kemenag (fajr 20°, isha 18°) + koreksi ihtiyati dari preferensi.
   Cek API pustaka adhan2 yang terpasang (versi 0.0.6) sebelum menulis kode.
2. **`LocationTracker`** — runtime permission location dari UI, simpan koordinat ke
   `UserPreferencesRepository` (kunci baru — koordinasi dengan Orang 2).
3. **HomeScreen.kt — bagian ATAS saja:**
   - jadwal hardcoded L122–128 → hasil `hitungJadwal`
   - Imsak L845, Duha L868 → hasil hitungan
   - kota "Bandung, ID" L179 & label "Kemenag RI" L745 → dari preferensi
   - tanggal Hijriah L86 → serahkan ke `HijriCalendarHelper` milik Orang 3
   - countdown L90–96 → `salatBerikutnya` (saat ini membeku di 0)
   - **Jangan sentuh checklist ibadah (L104–114, L281–558) — milik Orang 2.**
4. **`AzanAlarmScheduler` + `AzanReceiver`** — notifikasi kanal + audio `R.raw.azan_subuh`/`azan_umum`,
   reschedule setelah azan, reschedule saat reboot (`RECEIVE_BOOT_COMPLETED` sudah di manifest).
5. **Masukkan 2 file audio** ke `res/raw/` (lihat `catatan_audio_azan.txt`).
6. **SettingsScreen.kt — hanya baris:** Kota & Koordinat GPS (L325–328), Metode Perhitungan (L342–347),
   Koreksi Ihtiyati (baris terkait), Suara & Mode Azan (L431–437), Pengingat Puasa Sunnah.
   Simpan ke `UserPreferencesRepository` + `PrayerSettingEntity` (DAO sudah ada `upsertPrayerSetting`).
7. **Runtime permission** location & notifikasi dari MainActivity/SettingsScreen.

## BUKAN tugas Anda (jangan disentuh)
- Checklist/streak/heatmap/CSV/tema/sesi → **Orang 2**
- Kiblat, dzikir, kalender Hijriah → **Orang 3**
- Token Turso, Navigation Compose, pemecahan SettingsScreen → **Orang 4**

## Kriteria Selesai (DoD)
- [ ] Jadwal salat, Imsak, Duha dihitung sesuai koordinat & metode (bukan literal).
- [ ] Countdown menuju salat berikutnya berjalan dan berpindah dengan benar.
- [ ] Kota/GPS bisa dipilih, tersimpan, dan dipakai ulang.
- [ ] Alarm azan berbunyi/notifikasi muncul tepat waktu (uji di perangkat), audio sesuai pilihan.
- [ ] Alarm dijadwalkan ulang setelah reboot.
- [ ] `gradlew build` lolos tanpa error.

## Catatan integrasi
- Butuh `UserPreferencesRepository` (Orang 2) untuk menyimpan kota/metode — bila PR Orang 2 belum masuk,
  kerjakan dengan asumsi kunci yang tertulis di KDoc `UserPreferencesRepository.kt` dan sesuaikan setelah merge.
- `LocationTracker` juga dipakai Orang 3 untuk kiblat — jangan mengubah namanya.
