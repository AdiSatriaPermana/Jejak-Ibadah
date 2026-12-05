package lat.pam.jejakibadah.domain

import lat.pam.jejakibadah.data.local.entity.IbadahLogEntity
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Logika perhitungan streak non-judgmental (PDF modul 2).
 *
 * Pemilik tugas: Orang 2 (feat/backend-streak-persistensi).
 * Aturan status pada ibadah_log.status:
 *   TEPAT_WAKTU, TERLAMBAT -> memperpanjang streak
 *   JEDA                   -> streak berhenti hari ini (besok mulai dari nol bila belum dicatat)
 *   FREEZE                 -> hari dilewati tanpa memutus streak (kuota 2/bulan)
 *   BELUM                  -> hari ini belum dicatat
 *
 * Catatan: tanggal berformat "yyyy-MM-dd" dan dihitung mulai Subuh (lihat IbadahLogEntity).
 */
object StreakCalculator {

    /** Status yang dihitung memperpanjang rentetan. */
    private val STATUS_AKTIF = setOf("TEPAT_WAKTU", "TERLAMBAT", "FREEZE")

    private fun parse(tanggal: String): LocalDate? = try {
        LocalDate.parse(tanggal)
    } catch (e: DateTimeParseException) {
        null
    }

    /** Rentetan hari aktif terakhir per jenis ibadah. */
    fun streakAktif(logs: List<IbadahLogEntity>, tanggalHariIni: String): Int {
        val hariIni = parse(tanggalHariIni) ?: return 0
        val statusPerTanggal = logs.associateBy({ it.tanggal }, { it.status })

        // Hari ini JEDA (atau status tak dikenal) -> rentetan putus hari ini.
        // BELUM = "belum dicatat" -> sama dengan tidak ada log: kemarin masih dihitung.
        val statusHariIni = statusPerTanggal[tanggalHariIni]
        if (statusHariIni != null && statusHariIni !in STATUS_AKTIF && statusHariIni != "BELUM") return 0

        // Mulai dari hari ini bila sudah aktif, kalau belum dicatat mulai dari kemarin.
        var cursor = if (statusHariIni in STATUS_AKTIF) hariIni else hariIni.minusDays(1)
        var streak = 0
        while (true) {
            val status = statusPerTanggal[cursor.toString()] ?: break
            if (status !in STATUS_AKTIF) break
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /** Rekor rentetan terpanjang sepanjang riwayat. */
    fun rekorTerpanjang(logs: List<IbadahLogEntity>): Int {
        val terurut = logs
            .mapNotNull { log -> parse(log.tanggal)?.let { it to log.status } }
            .sortedBy { it.first }
            .distinctBy { it.first } // satu log per hari (index unik typeId+tanggal)

        var rekor = 0
        var berjalan = 0
        var hariSebelumnya: LocalDate? = null
        for ((tanggal, status) in terurut) {
            val berurutan = hariSebelumnya != null && tanggal == hariSebelumnya.plusDays(1)
            berjalan = if (status in STATUS_AKTIF && (berurutan || hariSebelumnya == null)) {
                berjalan + 1
            } else if (status in STATUS_AKTIF) {
                1 // putus lalu mulai lagi
            } else {
                0
            }
            if (berjalan > rekor) rekor = berjalan
            hariSebelumnya = tanggal
        }
        return rekor
    }

    /** Status hari ini untuk satu jenis ibadah: TEPAT_WAKTU / TERLAMBAT / JEDA / FREEZE / BELUM. */
    fun statusHariIni(logs: List<IbadahLogEntity>, tanggalHariIni: String): String {
        val status = logs.firstOrNull { it.tanggal == tanggalHariIni }?.status
        return if (status.isNullOrBlank()) "BELUM" else status
    }

    /** Urutan "kebaikan" status untuk ringkasan satu hari (heatmap JejakScreen). */
    private val PRIORITAS_STATUS = listOf("TEPAT_WAKTU", "TERLAMBAT", "FREEZE", "JEDA", "BELUM")

    /**
     * Gabungkan banyak log pada tanggal yang sama menjadi satu log representatif
     * dengan status terbaik. Dipakai JejakScreen saat filter mencakup banyak jenis
     * ibadah (mis. "Semua Salat") supaya streak, rekor, dan persentase tidak
     * menghitung hari yang sama dua kali.
     */
    fun gabungPerHari(logs: List<IbadahLogEntity>): List<IbadahLogEntity> =
        logs.groupBy { it.tanggal }.values.map { perHari ->
            perHari.minByOrNull { log ->
                val indeks = PRIORITAS_STATUS.indexOf(log.status)
                if (indeks < 0) Int.MAX_VALUE else indeks
            } ?: perHari.first()
        }

    /**
     * Jendela koreksi data: H-1, H-2, H-3 (boleh diedit dari JejakScreen).
     * Mengembalikan daftar tanggal "yyyy-MM-dd" yang masih boleh dikoreksi.
     */
    fun jendelaKoreksi(tanggalHariIni: String): List<String> {
        val hariIni = parse(tanggalHariIni) ?: return emptyList()
        return (1..3).map { hariIni.minusDays(it.toLong()).toString() }
    }

    /** Persentase pemenuhan untuk chip '92% Terpenuhi' di JejakScreen (L763) — jangan lagi literal. */
    fun persentasePemenuhan(logs: List<IbadahLogEntity>, hariDalamBulan: Int): Int {
        if (hariDalamBulan <= 0) return 0
        val terpenuhi = logs.count { it.status in STATUS_AKTIF }
        return ((terpenuhi * 100) / hariDalamBulan).coerceIn(0, 100)
    }
}
