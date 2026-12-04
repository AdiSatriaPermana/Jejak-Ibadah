package lat.pam.jejakibadah.domain

/**
 * KERANGKA — Perhitungan waktu salat metode Kemenag RI (PDF modul 3).
 *
 * Pemilik tugas: Orang 1 (feat/backend-jadwal-salat-azan).
 *
 * Dependensi `com.batoulapps.adhan:adhan2:0.0.6` sudah ditambahkan ke gradle
 * (0.0.7 tidak dipakai karena dibangun dengan Kotlin 2.4 — tidak kompatibel).
 * Konfigurasi yang diharapkan:
 *  - CalculationMethod dengan sudut fajr = 20.0° dan isha = 18.0° (standar Kemenag RI)
 *  - Tambahan koreksi ihtiyati (mis. +2 menit) dari preferensi pengguna
 *  - Imsak dihitung dari Subuh - 10 menit; Duha dihitung dari masuknya matahari
 *
 * Saat ini HomeScreen.kt memakai jadwal HARDCODED (L122-128: Subuh 04:08, Zuhur 11:44,
 * Asar 15:12, Magrib 17:52, Isya 19:04), Imsak "03:58" (L845), Duha "05:52" (L868),
 * dan countdown buatan yang berhenti di 0 (L90-96). Semuanya harus diganti hasil hitungan ini.
 */
data class JadwalSalatHarian(
    val subuh: String,
    val imsak: String,
    val terbit: String,
    val duha: String,
    val zuhur: String,
    val asar: String,
    val magrib: String,
    val isya: String,
) {
    companion object {
        /** Jadwal contoh — HANYA penanda kerangka, jangan ditampilkan ke pengguna. */
        val CONTOH = JadwalSalatHarian("04:08", "03:58", "05:24", "05:52", "11:44", "15:12", "17:52", "19:04")
    }
}

object PrayerTimeCalculator {

    /**
     * Menghitung jadwal satu hari pada koordinat [latitude]/[longitude]
     * dengan metode [metodeSalat] dan koreksi ihtiyati [ihtiyatiMenit].
     * Format waktu: "HH:mm" (locale Asia/Jakarta).
     */
    fun hitungJadwal(
        latitude: Double,
        longitude: Double,
        metodeSalat: String = "KEMENAG_RI",
        ihtiyatiMenit: Int = 0,
    ): JadwalSalatHarian {
        TODO("Orang 1: pakai pustaka adhan2 (lihat KDoc di atas), bukan jadwal hardcoded")
    }

    /** Waktu salat berikutnya setelah [waktuSekarang] + nama salatnya, untuk countdown HomeScreen. */
    fun salatBerikutnya(jadwal: JadwalSalatHarian, waktuSekarang: Long): Pair<String, Long> {
        TODO("Orang 1: kembalikan (namaSalat, sisaMillis) — perbaiki countdown yang membeku di 0 (HomeScreen L90-96)")
    }

    /** Nama kota yang aktif — sekarang masih hardcoded "Bandung, ID" (HomeScreen L179). */
    fun namaKotaAktif(): String {
        TODO("Orang 1: ambil dari UserPreferencesRepository (kunci yang Anda tambahkan, koordinasi dengan Orang 2)")
    }
}
