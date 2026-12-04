package lat.pam.jejakibadah.domain

/**
 * KERANGKA — Konversi kalender Masehi ↔ Hijriah (PDF modul 5).
 *
 * Pemilik tugas: Orang 3 (feat/kiblat-dzikir-kalender).
 *
 * Saat ini KiblatScreen.kt memakai 3 array mingguan HARDCODED (L94-124) untuk
 * weekOffset -1/0/1, dan HomeScreen.kt membekukan tanggal "12 Jumadil Awal 1448 H"
 * di dalam remember {} (L86). Keduanya harus memakai helper ini.
 *
 * Nilai koreksi tanggal (-1, 0, +1 hari) disimpan di UserPreferencesRepository
 * (kunci HIJRI_CORRECTION, sudah disediakan Orang 2).
 *
 * Catatan: minSdk 27 → java.time.chrono.HijrahDate / java.time.chrono.HijrahChronology
 * tersedia tanpa desugaring. Alternatif: pustaka Umm al-Qura.
 */
object HijriCalendarHelper {

    /** Konversi satu tanggal Masehi ("yyyy-MM-dd") ke Hijriah, mis. "12 Jumadil Awal 1448 H". */
    fun keHijriah(tanggalMasehi: String, koreksiHari: Int = 0): String {
        TODO("Orang 3: pakai HijrahChronology + terapkan koreksiHari")
    }

    /** Nama bulan Hijriah dalam Bahasa Indonesia. */
    fun namaBulanHijriah(bulan: Int): String {
        TODO("Orang 3: Muharram, Safar, Rabiul Awal, ...")
    }

    /**
     * Minggu Hijriah yang ditampilkan KiblatScreen (7 tanggal berturut-turut).
     * @param weekOffset -1 (minggu lalu), 0 (minggu ini), 1 (minggu depan)
     */
    fun mingguHijriah(tanggalMasehi: String, weekOffset: Int, koreksiHari: Int = 0): List<String> {
        TODO("Orang 3: ganti 3 array hardcoded di KiblatScreen L94-124")
    }

    /** Agenda hari besar Islam & puasa sunnah pada rentang minggu berjalan. */
    fun agendaHariBesar(tanggalMasehi: String): List<Pair<String, String>> {
        TODO("Orang 3: mis. (tanggal, nama) — Idul Fitri, Idul Adha, Tahun Baru Hijriah, Mawlid, Nisfu Sya'ban, puasa Arafah & Asyura")
    }
}
