package lat.pam.jejakibadah.domain

import lat.pam.jejakibadah.data.local.entity.IbadahLogEntity

/**
 * KERANGKA — Logika perhitungan streak non-judgmental (PDF modul 2).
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

    /** Rentetan hari aktif terakhir per jenis ibadah. */
    fun streakAktif(logs: List<IbadahLogEntity>, tanggalHariIni: String): Int {
        TODO("Orang 2: urutkan tanggal turun, lanjutkan selama TEPAT_WAKTU/TERLAMBAT/FREEZE, berhenti saat JEDA/BELUM/tanpa log")
    }

    /** Rekor rentetan terpanjang sepanjang riwayat. */
    fun rekorTerpanjang(logs: List<IbadahLogEntity>): Int {
        TODO("Orang 2: iterasi kronologis, simpan streak maksimum")
    }

    /** Status hari ini untuk satu jenis ibadah: TEPAT_WAKTU / TERLAMBAT / JEDA / FREEZE / BELUM. */
    fun statusHariIni(logs: List<IbadahLogEntity>, tanggalHariIni: String): String {
        TODO("Orang 2: baca log hari ini; kosong -> BELUM")
    }

    /**
     * Jendela koreksi data: H-1, H-2, H-3 (boleh diedit dari JejakScreen).
     * Mengembalikan daftar tanggal "yyyy-MM-dd" yang masih boleh dikoreksi.
     */
    fun jendelaKoreksi(tanggalHariIni: String): List<String> {
        TODO("Orang 2: tanggalHariIni - 1, - 2, - 3 hari")
    }

    /** Persentase pemenuhan untuk chip '92% Terpenuhi' di JejakScreen (L763) — jangan lagi literal. */
    fun persentasePemenuhan(logs: List<IbadahLogEntity>, hariDalamBulan: Int): Int {
        TODO("Orang 2: jumlah TEPAT_WAKTU/TERLAMBAT dibagi hari berjalan, dibulatkan")
    }
}
