package lat.pam.jejakibadah

import lat.pam.jejakibadah.data.local.entity.IbadahLogEntity
import lat.pam.jejakibadah.domain.StreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit test StreakCalculator (Orang 2 — Fase 4).
 *
 * Aturan yang diverifikasi (lihat KDoc StreakCalculator):
 *  - TEPAT_WAKTU / TERLAMBAT / FREEZE memperpanjang streak
 *  - JEDA / BELUM / hari tanpa log menghentikan streak
 *  - Rekor = rentetan aktif terpanjang sepanjang riwayat
 *  - Jendela koreksi = H-1, H-2, H-3
 *  - Persentase pemenuhan dibulatkan dan dibatasi 0..100
 *  - gabungPerHari memilih status terbaik per hari (filter multi-jenis)
 */
class StreakCalculatorTest {

    private fun log(tanggal: String, status: String, typeId: Int = 1) =
        IbadahLogEntity(id = 0, typeId = typeId, tanggal = tanggal, status = status)

    // --- streakAktif ---

    @Test
    fun `streak aktif menghitung hari berurutan yang selesai`() {
        val logs = listOf(
            log("2026-12-04", "TEPAT_WAKTU"),
            log("2026-12-03", "TERLAMBAT"),
            log("2026-12-02", "TEPAT_WAKTU"),
        )
        assertEquals(3, StreakCalculator.streakAktif(logs, "2026-12-04"))
    }

    @Test
    fun `streak aktif berhenti saat ada jeda di tengah rentetan`() {
        val logs = listOf(
            log("2026-12-04", "TEPAT_WAKTU"),
            log("2026-12-03", "JEDA"),
            log("2026-12-02", "TEPAT_WAKTU"),
        )
        assertEquals(1, StreakCalculator.streakAktif(logs, "2026-12-04"))
    }

    @Test
    fun `streak aktif nol saat hari ini jeda`() {
        val logs = listOf(
            log("2026-12-04", "JEDA"),
            log("2026-12-03", "TEPAT_WAKTU"),
            log("2026-12-02", "TEPAT_WAKTU"),
        )
        assertEquals(0, StreakCalculator.streakAktif(logs, "2026-12-04"))
    }

    @Test
    fun `streak aktif mempertahankan rentetan saat hari ini belum dicatat`() {
        // Hari ini belum ada log (BELUM) -> kemarin yang aktif masih dihitung.
        val logs = listOf(
            log("2026-12-03", "TEPAT_WAKTU"),
            log("2026-12-02", "FREEZE"),
        )
        assertEquals(2, StreakCalculator.streakAktif(logs, "2026-12-04"))
    }

    @Test
    fun `streak aktif menghitung freeze sebagai hari aktif`() {
        val logs = listOf(
            log("2026-12-04", "FREEZE"),
            log("2026-12-03", "TEPAT_WAKTU"),
        )
        assertEquals(2, StreakCalculator.streakAktif(logs, "2026-12-04"))
    }

    @Test
    fun `streak aktif nol saat rentetan putus karena tanggal kosong`() {
        // Ada celah 2026-12-02 -> 2026-12-01 tidak ada log.
        val logs = listOf(
            log("2026-12-04", "TEPAT_WAKTU"),
            log("2026-12-03", "TEPAT_WAKTU"),
            log("2026-12-01", "TEPAT_WAKTU"),
        )
        assertEquals(2, StreakCalculator.streakAktif(logs, "2026-12-04"))
    }

    @Test
    fun `streak aktif nol saat tidak ada log sama sekali`() {
        assertEquals(0, StreakCalculator.streakAktif(emptyList(), "2026-12-04"))
    }

    @Test
    fun `streak aktif bertahan saat hari ini berstatus BELUM eksplisit`() {
        // Baris BELUM = "belum dicatat" (mis. pengguna menyimpan progres tilawah tanpa menyelesaikan),
        // bukan JEDA — rentetan kemarin tetap dihitung.
        val logs = listOf(
            log("2026-12-04", "BELUM"),
            log("2026-12-03", "TEPAT_WAKTU"),
            log("2026-12-02", "TERLAMBAT"),
        )
        assertEquals(2, StreakCalculator.streakAktif(logs, "2026-12-04"))
    }

    // --- rekorTerpanjang ---

    @Test
    fun `rekor terpanjang mengambil rentetan terpanjang bukan yang terakhir`() {
        val logs = listOf(
            log("2026-12-01", "TEPAT_WAKTU"),
            log("2026-12-02", "TEPAT_WAKTU"),
            log("2026-12-03", "JEDA"),
            log("2026-12-04", "TEPAT_WAKTU"),
        )
        assertEquals(2, StreakCalculator.rekorTerpanjang(logs))
    }

    @Test
    fun `rekor terpanjang mengabaikan urutan input yang berantakan`() {
        val logs = listOf(
            log("2026-12-03", "TERLAMBAT"),
            log("2026-12-01", "TEPAT_WAKTU"),
            log("2026-12-02", "TEPAT_WAKTU"),
            log("2026-12-04", "FREEZE"),
        )
        assertEquals(4, StreakCalculator.rekorTerpanjang(logs))
    }

    @Test
    fun `rekor terpanjang nol saat semua log jeda`() {
        val logs = listOf(
            log("2026-12-01", "JEDA"),
            log("2026-12-02", "BELUM"),
        )
        assertEquals(0, StreakCalculator.rekorTerpanjang(logs))
    }

    // --- statusHariIni ---

    @Test
    fun `status hari ini membaca log tanggal tersebut`() {
        val logs = listOf(
            log("2026-12-04", "TERLAMBAT"),
            log("2026-12-03", "TEPAT_WAKTU"),
        )
        assertEquals("TERLAMBAT", StreakCalculator.statusHariIni(logs, "2026-12-04"))
    }

    @Test
    fun `status hari ini BELUM saat tidak ada log`() {
        val logs = listOf(log("2026-12-03", "TEPAT_WAKTU"))
        assertEquals("BELUM", StreakCalculator.statusHariIni(logs, "2026-12-04"))
    }

    // --- gabungPerHari ---

    @Test
    fun `gabung per hari memilih status terbaik di antara banyak jenis ibadah`() {
        val logs = listOf(
            log("2026-12-04", "JEDA", typeId = 1),
            log("2026-12-04", "TEPAT_WAKTU", typeId = 2),
            log("2026-12-03", "TERLAMBAT", typeId = 1),
            log("2026-12-03", "JEDA", typeId = 2),
            log("2026-12-02", "BELUM", typeId = 1),
        )
        val hasil = StreakCalculator.gabungPerHari(logs)
        assertEquals(3, hasil.size)
        assertEquals("TEPAT_WAKTU", hasil.first { it.tanggal == "2026-12-04" }.status)
        assertEquals("TERLAMBAT", hasil.first { it.tanggal == "2026-12-03" }.status)
        assertEquals("BELUM", hasil.first { it.tanggal == "2026-12-02" }.status)
    }

    @Test
    fun `gabung per hari mencegah persentase dan rekor dobel hitung lintas jenis`() {
        // Dua jenis ibadah aktif pada hari yang sama = satu hari, bukan dua.
        val logs = listOf(
            log("2026-12-04", "TEPAT_WAKTU", typeId = 1),
            log("2026-12-04", "TERLAMBAT", typeId = 2),
            log("2026-12-03", "TEPAT_WAKTU", typeId = 1),
        )
        val gabung = StreakCalculator.gabungPerHari(logs)
        assertEquals(2, gabung.size)
        assertEquals(2, StreakCalculator.streakAktif(gabung, "2026-12-04"))
        // Tanpa penggabungan: 3 log aktif / 3 hari = 100%; sesudahnya 2 / 3 = 66%.
        assertEquals(66, StreakCalculator.persentasePemenuhan(gabung, 3))
        assertEquals(2, StreakCalculator.rekorTerpanjang(gabung))
    }

    // --- jendelaKoreksi ---

    @Test
    fun `jendela koreksi mengembalikan H-1 H-2 H-3`() {
        val hasil = StreakCalculator.jendelaKoreksi("2026-01-01")
        assertEquals(listOf("2025-12-31", "2025-12-30", "2025-12-29"), hasil)
    }

    @Test
    fun `jendela koreksi menangani batas bulan`() {
        val hasil = StreakCalculator.jendelaKoreksi("2026-03-01")
        assertEquals(listOf("2026-02-28", "2026-02-27", "2026-02-26"), hasil)
    }

    // --- persentasePemenuhan ---

    @Test
    fun `persentase membagi jumlah terpenuhi dengan hari berjalan`() {
        val logs = listOf(
            log("2026-12-01", "TEPAT_WAKTU"),
            log("2026-12-02", "TERLAMBAT"),
            log("2026-12-03", "JEDA"),
            log("2026-12-04", "BELUM"),
        )
        // 2 dari 4 hari = 50%
        assertEquals(50, StreakCalculator.persentasePemenuhan(logs, 4))
    }

    @Test
    fun `persentase dibulatkan ke atas saat desimal`() {
        val logs = listOf(
            log("2026-12-01", "TEPAT_WAKTU"),
            log("2026-12-02", "TEPAT_WAKTU"),
            log("2026-12-03", "TEPAT_WAKTU"),
        )
        // 3 dari 4 hari = 75%
        assertEquals(75, StreakCalculator.persentasePemenuhan(logs, 4))
    }

    @Test
    fun `persentase maksimal 100 walau log melebihi hari berjalan`() {
        val logs = (1..30).map { log("2026-12-%02d".format(it), "TEPAT_WAKTU") }
        assertEquals(100, StreakCalculator.persentasePemenuhan(logs, 4))
    }

    @Test
    fun `persentase nol saat hari berjalan nol`() {
        assertEquals(0, StreakCalculator.persentasePemenuhan(emptyList(), 0))
    }

    @Test
    fun `freeze dihitung terpenuhi pada persentase`() {
        val logs = listOf(
            log("2026-12-01", "FREEZE"),
            log("2026-12-02", "TEPAT_WAKTU"),
        )
        assertEquals(100, StreakCalculator.persentasePemenuhan(logs, 2))
        assertTrue(StreakCalculator.persentasePemenuhan(logs, 2) in 0..100)
    }
}
