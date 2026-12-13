package app.project.kel7

import app.project.kel7.util.HariBesarIslam
import app.project.kel7.util.HijriCalendarHelper
import app.project.kel7.util.JenisHariBesar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.chrono.HijrahDate

/**
 * Unit test registry hari besar Islam (HariBesarIslam) — Fase 5.
 *
 * Aturan yang diverifikasi (lihat KDoc HariBesarIslam):
 *  - TETAP = 12 entri dengan pasangan (bulan, tanggal) unik dan keterangan terisi
 *  - cari() menemukan entri yang terdaftar, null untuk tanggal biasa
 *  - untukTanggal() mengonversi tanggal Masehi -> Hijriah lalu lookup
 *    (anchor diturunkan via HijrahDate.of — inverse dari konversi yang dipakai app)
 *  - koreksi hari (-2..+2) menggeser pencarian sesuai perilaku toHijri()
 *  - puasaSunnahHariIni(): Ayyamul Bidh (13-15 Hijriah) didahulukan atas
 *    Senin & Kamis; selain itu null — puasa tanggal tetap tidak termasuk
 *  - puasaSunnahBesok(): H-1 dari hari ini (untuk pengingat sore)
 *  - keteranganPuasaSunnah(): deskripsi untuk dua nama berulang, fallback umum
 */
class HariBesarIslamTest {

    /** Tanggal Masehi untuk tanggal Hijriah tertentu (taut inverse toHijri). */
    private fun tanggalHijri(tahun: Int, bulan: Int, tanggal: Int): LocalDate =
        LocalDate.from(HijrahDate.of(tahun, bulan, tanggal))

    /** Cari tanggal pertama sejak [dari] yang memenuhi [syarat] — menghindari hardcode hari. */
    private fun cariTanggal(dari: LocalDate, syarat: (LocalDate) -> Boolean): LocalDate =
        generateSequence(dari) { it.plusDays(1) }.first(syarat)

    // --- registry & cari ---

    @Test
    fun `registry memuat dua belas hari besar dengan pasangan bulan tanggal unik`() {
        val kunci = HariBesarIslam.TETAP.map { it.bulanHijri to it.tanggalHijri }
        val expected = setOf(
            1 to 1, 1 to 10, 3 to 12, 7 to 27, 8 to 15, 9 to 1,
            10 to 1, 12 to 9, 12 to 10, 12 to 11, 12 to 12, 12 to 13,
        )
        assertEquals(12, kunci.size)
        assertEquals(kunci.toSet().size, kunci.size) // tidak ada duplikat
        assertEquals(expected, kunci.toSet())
    }

    @Test
    fun `setiap entri registry memiliki nama jenis dan keterangan yang valid`() {
        HariBesarIslam.TETAP.forEach { hb ->
            assertTrue("nama kosong", hb.nama.isNotBlank())
            assertTrue("keterangan kosong: ${hb.nama}", hb.keterangan.isNotBlank())
            assertTrue("bulan di luar 1..12", hb.bulanHijri in 1..12)
            assertTrue("tanggal di luar 1..30", hb.tanggalHijri in 1..30)
        }
    }

    @Test
    fun `cari menemukan hari besar pada pasangan bulan dan tanggal yang tepat`() {
        assertEquals("1 Muharram", HariBesarIslam.cari(1, 1)?.nama)
        assertEquals("Puasa Asyura", HariBesarIslam.cari(1, 10)?.nama)
        assertEquals("Idul Fitri", HariBesarIslam.cari(10, 1)?.nama)

        val arafah = HariBesarIslam.cari(12, 9)
        assertNotNull(arafah)
        assertEquals(JenisHariBesar.PUASA, arafah?.jenis)

        val fitri = HariBesarIslam.cari(10, 1)
        assertNotNull(fitri)
        assertEquals(JenisHariBesar.HARI_BESAR, fitri?.jenis)
    }

    @Test
    fun `cari mengembalikan null untuk tanggal yang tidak terdaftar`() {
        assertNull(HariBesarIslam.cari(1, 2))     // 2 Muharram
        assertNull(HariBesarIslam.cari(12, 14))   // 14 Zulhijah (di luar Tasyrik)
        assertNull(HariBesarIslam.cari(6, 15))    // tanggal biasa Jumadil Akhir
    }

    // --- untukTanggal (konversi Masehi -> Hijriah -> lookup) ---

    @Test
    fun `untukTanggal menemukan 1 Muharram pada tanggal Masehi yang sesuai`() {
        val event = HariBesarIslam.untukTanggal(tanggalHijri(1448, 1, 1))
        assertNotNull(event)
        assertEquals("1 Muharram", event?.nama)
        assertEquals(JenisHariBesar.HARI_BESAR, event?.jenis)
    }

    @Test
    fun `untukTanggal menemukan puasa Arafah dan Idul Adha di Zulhijah`() {
        val arafah = HariBesarIslam.untukTanggal(tanggalHijri(1448, 12, 9))
        assertEquals("Puasa Arafah", arafah?.nama)
        assertEquals(JenisHariBesar.PUASA, arafah?.jenis)

        val adha = HariBesarIslam.untukTanggal(tanggalHijri(1448, 12, 10))
        assertEquals("Idul Adha", adha?.nama)
        assertEquals(JenisHariBesar.HARI_BESAR, adha?.jenis)
    }

    @Test
    fun `untukTanggal menemukan tiga hari Tasyrik berurutan`() {
        val nama = (11..13).map { HariBesarIslam.untukTanggal(tanggalHijri(1448, 12, it))?.nama }
        assertEquals(
            listOf("Hari Tasyrik (1)", "Hari Tasyrik (2)", "Hari Tasyrik (3)"),
            nama
        )
    }

    @Test
    fun `untukTanggal null pada hari biasa`() {
        // Sehari sebelum 1 Muharram = akhir Safar, bukan hari besar
        assertNull(HariBesarIslam.untukTanggal(tanggalHijri(1448, 1, 1).minusDays(1)))
    }

    @Test
    fun `koreksi hari menggeser pencarian tanggal Hijriah`() {
        val satuMuharram = tanggalHijri(1448, 1, 1)
        // Tanpa koreksi, 2 hari sebelumnya bukan 1 Muharram
        assertNull(HariBesarIslam.untukTanggal(satuMuharram.minusDays(2), correctionDays = 0))
        // Koreksi +2: toHijri menjumlahkan koreksi -> 1 Muharram ditemukan
        assertEquals(
            "1 Muharram",
            HariBesarIslam.untukTanggal(satuMuharram.minusDays(2), correctionDays = 2)?.nama
        )
        // Koreksi -2 dari arah berlawanan
        assertEquals(
            "1 Muharram",
            HariBesarIslam.untukTanggal(satuMuharram.plusDays(2), correctionDays = -2)?.nama
        )
    }

    // --- puasa sunnah berulang ---

    @Test
    fun `puasa sunnah Ayyamul Bidh pada tanggal 13 14 15 hijriah`() {
        for (tgl in 13..15) {
            assertEquals(
                "Ayyamul Bidh",
                HariBesarIslam.puasaSunnahHariIni(tanggalHijri(1448, 6, tgl))
            )
        }
        // Di luar 13-15 tidak dianggap Ayyamul Bidh (dihitung lewat hari biasa)
        // Cari tanggal Hijriah ke-16 yang jatuh pada hari Selasa (bukan Senin/Kamis)
        val tanggal16 = cariTanggal(LocalDate.of(2026, 1, 1)) {
            HijriCalendarHelper.toHijri(it).day == 16 && it.dayOfWeek == DayOfWeek.TUESDAY
        }
        assertNull(HariBesarIslam.puasaSunnahHariIni(tanggal16))
    }

    @Test
    fun `Ayyamul Bidh didahulukan atas puasa Senin Kamis`() {
        // Senin pertama yang kebetulan jatuh pada 13-15 Hijriah
        val seninBidh = cariTanggal(LocalDate.of(2026, 1, 1)) {
            it.dayOfWeek == DayOfWeek.MONDAY && HijriCalendarHelper.toHijri(it).isAyyamulBidh
        }
        assertEquals(DayOfWeek.MONDAY, seninBidh.dayOfWeek)
        assertEquals("Ayyamul Bidh", HariBesarIslam.puasaSunnahHariIni(seninBidh))
    }

    @Test
    fun `puasa sunnah Senin dan Kamis pada hari itu`() {
        val senin = cariTanggal(LocalDate.of(2026, 1, 1)) {
            it.dayOfWeek == DayOfWeek.MONDAY && !HijriCalendarHelper.toHijri(it).isAyyamulBidh
        }
        val kamis = cariTanggal(LocalDate.of(2026, 1, 1)) {
            it.dayOfWeek == DayOfWeek.THURSDAY && !HijriCalendarHelper.toHijri(it).isAyyamulBidh
        }
        assertEquals("Senin & Kamis", HariBesarIslam.puasaSunnahHariIni(senin))
        assertEquals("Senin & Kamis", HariBesarIslam.puasaSunnahHariIni(kamis))
    }

    @Test
    fun `puasa sunnah null pada hari lain`() {
        val selasa = cariTanggal(LocalDate.of(2026, 1, 1)) {
            it.dayOfWeek == DayOfWeek.TUESDAY && !HijriCalendarHelper.toHijri(it).isAyyamulBidh
        }
        assertNull(HariBesarIslam.puasaSunnahHariIni(selasa))
    }

    @Test
    fun `puasaSunnahBesok menunjuk Senin setelah hari Minggu`() {
        val minggu = cariTanggal(LocalDate.of(2026, 1, 1)) {
            it.dayOfWeek == DayOfWeek.SUNDAY && !HijriCalendarHelper.toHijri(it.plusDays(1)).isAyyamulBidh
        }
        assertEquals("Senin & Kamis", HariBesarIslam.puasaSunnahBesok(minggu))
    }

    @Test
    fun `puasaSunnahBesok null setelah hari Jumat`() {
        val jumat = cariTanggal(LocalDate.of(2026, 1, 1)) {
            it.dayOfWeek == DayOfWeek.FRIDAY && !HijriCalendarHelper.toHijri(it.plusDays(1)).isAyyamulBidh
        }
        assertNull(HariBesarIslam.puasaSunnahBesok(jumat))
    }

    // --- deskripsi puasa sunnah ---

    @Test
    fun `keterangan Ayyamul Bidh menjelaskan tanggal 13 sampai 15`() {
        val k = HariBesarIslam.keteranganPuasaSunnah("Ayyamul Bidh")
        assertTrue(k.contains("13, 14, dan 15"))
    }

    @Test
    fun `keterangan Senin Kamis menjelaskan hari pelaksanaannya`() {
        val k = HariBesarIslam.keteranganPuasaSunnah("Senin & Kamis")
        assertTrue(k.contains("Senin dan Kamis"))
    }

    @Test
    fun `keterangan fallback untuk nama puasa yang tidak dikenal`() {
        val k = HariBesarIslam.keteranganPuasaSunnah("Puasa Dhuha")
        assertTrue(k.isNotBlank())
        assertTrue(k.contains("ibadah puasa"))
    }
}
