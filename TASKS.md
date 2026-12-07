# TASKS — `feat/kiblat-dzikir-kalender`

**Pemilik:** Orang 3 · **Urutan PR ke `main`:** #3 (setelah Orang 1 & 2)
**Modul PDF:** 4 (Dzikir & Tasbih Digital) + 5 (Kompas Kiblat & Kalender Hijriah)

---

## Tujuan
Mengubah kompas kiblat, kalender Hijriah, dan dzikir/tasbih yang saat ini **purapura/hardcoded** menjadi nyata: sensor GPS asli, konversi kalender sungguhan, dan konten dzikir dari aset + tersimpan di Room.

## File yang SUDAH disediakan kerangka (tinggal mengisi `TODO`)
| File | Isi kerangka |
|---|---|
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
