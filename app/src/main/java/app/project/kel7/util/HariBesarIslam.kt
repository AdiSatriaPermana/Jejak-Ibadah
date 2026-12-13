package app.project.kel7.util

import java.time.LocalDate

/** Jenis kejadian hari besar Islam */
enum class JenisHariBesar {
    /** Hari besar / peringatan (notifikasi dikirim di hari-H) */
    HARI_BESAR,
    /** Hari puasa sunnah (notifikasi H-1 sore + hari-H pagi) */
    PUASA
}

/**
 * Satu entri hari besar Islam berdasarkan tanggal Hijriah tetap.
 *
 * @param bulanHijri Bulan Hijriah 1..12 (1 = Muharram, 12 = Zulhijah)
 * @param tanggalHijri Tanggal dalam bulan Hijriah
 * @param nama Nama singkat, mis. "1 Muharram"
 * @param jenis HARI_BESAR atau PUASA
 * @param keterangan Deskripsi panjang untuk dialog keterangan hari
 */
data class HariBesar(
    val bulanHijri: Int,
    val tanggalHijri: Int,
    val nama: String,
    val jenis: JenisHariBesar,
    val keterangan: String
)

/**
 * Registry satu-satunya sumber kebenaran hari besar Islam.
 * Dipakai bersama oleh: penanda kalender (KiblatScreen), card Beranda,
 * dan scheduler notifikasi (Fase 3) — tanpa duplikasi data.
 */
object HariBesarIslam {

    /** Daftar hari besar/tanggal tetap Hijriah (tidak termasuk puasa sunnah berulang) */
    val TETAP: List<HariBesar> = listOf(
        HariBesar(
            bulanHijri = 1, tanggalHijri = 1,
            nama = "1 Muharram", jenis = JenisHariBesar.HARI_BESAR,
            keterangan = "Tahun Baru Hijriah — menandai peristiwa Hijrah Nabi Muhammad SAW dari Makkah ke Madinah. " +
                "Banyak yang berpuasa pada tanggal ini sebagai tanda syukur."
        ),
        HariBesar(
            bulanHijri = 1, tanggalHijri = 10,
            nama = "Puasa Asyura", jenis = JenisHariBesar.PUASA,
            keterangan = "Puasa Asyura — puasa sunnah pada tanggal 10 Muharram. Rasulullah SAW sangat menganjurkan " +
                "puasa ini; dianjurkan pula berpuasa pada 9 atau 11 Muharram."
        ),
        HariBesar(
            bulanHijri = 3, tanggalHijri = 12,
            nama = "Maulid Nabi Muhammad SAW", jenis = JenisHariBesar.HARI_BESAR,
            keterangan = "Maulid Nabi Muhammad SAW — peringatan kelahiran Nabi Muhammad SAW pada 12 Rabiul Awal. " +
                "Disunnahkan membaca shalawat dan memperbanyak kebaikan."
        ),
        HariBesar(
            bulanHijri = 7, tanggalHijri = 27,
            nama = "Isra Mi'raj Nabi Muhammad SAW", jenis = JenisHariBesar.HARI_BESAR,
            keterangan = "Isra Mi'raj Nabi Muhammad SAW — peristiwa perjalanan malam Nabi SAW dari Masjidil Haram " +
                "ke Masjidil Aqsa, lalu naik ke langit ke tujuh dan menerima perintah salat."
        ),
        HariBesar(
            bulanHijri = 8, tanggalHijri = 15,
            nama = "Nisfu Sya'ban", jenis = JenisHariBesar.PUASA,
            keterangan = "Nisfu Sya'ban — malam pertengahan bulan Sya'ban. Banyak umat Islam berpuasa pada tanggal " +
                "ini serta memperbanyak istighfar, doa, dan salawat."
        ),
        HariBesar(
            bulanHijri = 9, tanggalHijri = 1,
            nama = "Awal Ramadan", jenis = JenisHariBesar.HARI_BESAR,
            keterangan = "Awal Ramadan — masuknya bulan suci Ramadan, bulan puasa bagi umat Islam. " +
                "Selamat menunaikan ibadah puasa Ramadan."
        ),
        HariBesar(
            bulanHijri = 10, tanggalHijri = 1,
            nama = "Idul Fitri", jenis = JenisHariBesar.HARI_BESAR,
            keterangan = "Idul Fitri — hari raya kemenangan setelah menunaikan ibadah puasa Ramadan. " +
                "Dimulai dengan takbir dan salat Id berjamaah."
        ),
        HariBesar(
            bulanHijri = 12, tanggalHijri = 9,
            nama = "Puasa Arafah", jenis = JenisHariBesar.PUASA,
            keterangan = "Puasa Arafah — puasa sunnah pada hari ke-9 Zulhijah, sehari sebelum Idul Adha. " +
                "Rasulullah SAW bersabda: puasa Arafah menghapus dosa setahun lalu dan setahun akan datang."
        ),
        HariBesar(
            bulanHijri = 12, tanggalHijri = 10,
            nama = "Idul Adha", jenis = JenisHariBesar.HARI_BESAR,
            keterangan = "Idul Adha — hari raya kurban, dimulai dengan salat Id dan penyembelihan hewan kurban " +
                "sebagai pengorbanan Nabi Ibrahim AS."
        ),
        HariBesar(
            bulanHijri = 12, tanggalHijri = 11,
            nama = "Hari Tasyrik (1)", jenis = JenisHariBesar.HARI_BESAR,
            keterangan = "Hari Tasyrik pertama — hari ke-11 Zulhijah. Tiga hari Tasyrik (11–13 Zulhijah) adalah " +
                "hari makan, minum, dan mengingat Allah SWT; dilarang berpuasa."
        ),
        HariBesar(
            bulanHijri = 12, tanggalHijri = 12,
            nama = "Hari Tasyrik (2)", jenis = JenisHariBesar.HARI_BESAR,
            keterangan = "Hari Tasyrik kedua — hari ke-12 Zulhijah. Tiga hari Tasyrik (11–13 Zulhijah) adalah " +
                "hari makan, minum, dan mengingat Allah SWT; dilarang berpuasa."
        ),
        HariBesar(
            bulanHijri = 12, tanggalHijri = 13,
            nama = "Hari Tasyrik (3)", jenis = JenisHariBesar.HARI_BESAR,
            keterangan = "Hari Tasyrik ketiga — hari ke-13 Zulhijah. Tiga hari Tasyrik (11–13 Zulhijah) adalah " +
                "hari makan, minum, dan mengingat Allah SWT; dilarang berpuasa."
        )
    )

    /** Lookup hari besar berdasarkan tanggal Hijriah, atau null jika tanggal biasa */
    fun cari(bulan: Int, tanggal: Int): HariBesar? =
        TETAP.firstOrNull { it.bulanHijri == bulan && it.tanggalHijri == tanggal }

    /**
     * Hari besar pada tanggal Masehi [date] setelah dikonversi dengan koreksi Hijriah.
     * @param correctionDays Koreksi dari UserPreferencesRepository (-2 s.d. +2)
     */
    fun untukTanggal(date: LocalDate, correctionDays: Int = 0): HariBesar? {
        val hijri = HijriCalendarHelper.toHijri(date, correctionDays)
        return cari(hijri.month, hijri.day)
    }

    /**
     * Puasa sunnah berulang (bukan tanggal tetap) pada hari [date]:
     * Ayyamul Bidh (13–15 Sya'ban/apa pun) atau Senin & Kamis.
     * Keduanya terjadi? Ayyamul Bidh didahulukan (lebih spesifik).
     * Puasa tanggal tetap (Arafah, Asyura, dst.) tidak termasuk — ambil via [cari].
     */
    fun puasaSunnahHariIni(date: LocalDate, correctionDays: Int = 0): String? {
        val hijri = HijriCalendarHelper.toHijri(date, correctionDays)
        if (hijri.isAyyamulBidh) return "Ayyamul Bidh"
        val hari = date.dayOfWeek
        if (hari == java.time.DayOfWeek.MONDAY || hari == java.time.DayOfWeek.THURSDAY) {
            return "Senin & Kamis"
        }
        return null
    }

    /** Puasa sunnah pada hari berikutnya — untuk pengingat H-1 */
    fun puasaSunnahBesok(date: LocalDate, correctionDays: Int = 0): String? =
        puasaSunnahHariIni(date.plusDays(1), correctionDays)

    /** Deskripsi panjang puasa sunnah berulang (untuk dialog keterangan) */
    fun keteranganPuasaSunnah(nama: String): String = when (nama) {
        "Ayyamul Bidh" ->
            "Ayyamul Bidh — puasa sunnah pada tanggal 13, 14, dan 15 setiap bulan Hijriah. " +
                "Rasulullah SAW bersabda: berpuasa tiga hari setiap bulan sama dengan berpuasa selamanya."

        "Senin & Kamis" ->
            "Puasa Senin & Kamis — puasa sunnah yang dianjurkan setiap hari Senin dan Kamis. " +
                "Rasulullah SAW bersabda: amalan-amalan diperlihatkan pada hari Senin dan Kamis, " +
                "maka aku suka diperlihatkan dalam keadaan berpuasa."

        else ->
            "Puasa sunnah — ibadah puasa di luar kewajiban yang sangat dianjurkan dalam syariat Islam."
    }
}
