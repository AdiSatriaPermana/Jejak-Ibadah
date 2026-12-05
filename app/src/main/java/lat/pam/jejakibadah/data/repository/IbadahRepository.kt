package lat.pam.jejakibadah.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import lat.pam.jejakibadah.data.local.TursoClient
import lat.pam.jejakibadah.data.local.TursoIbadahLogDto
import lat.pam.jejakibadah.data.local.dao.JejakIbadahDao
import lat.pam.jejakibadah.data.local.entity.IbadahLogEntity
import lat.pam.jejakibadah.data.local.entity.IbadahTypeEntity
import lat.pam.jejakibadah.data.local.entity.StreakFreezeEntity
import lat.pam.jejakibadah.data.preferences.UserPreferencesRepository
import lat.pam.jejakibadah.domain.StreakCalculator
import java.time.LocalDate

/**
 * Satu-satunya pintu data untuk layar Beranda & Jejak (PDF modul 2).
 *
 * Pemilik tugas: Orang 2 (feat/backend-streak-persistensi).
 * Semua mutasi checklist kini menulis ke Room (bukan state `remember`), sehingga
 * data bertahan setelah aplikasi ditutup. UI memakai [jenisIbadahAktif],
 * [logsByTanggal] dan [logsByBulan] sebagai aliran reaktif.
 *
 * Status log yang sah: TEPAT_WAKTU, TERLAMBAT, JEDA, FREEZE, BELUM
 * (kontrak yang sama dengan KDoc StreakCalculator & enum DayHeatmapStatus).
 */
class IbadahRepository(
    private val dao: JejakIbadahDao,
    private val preferences: UserPreferencesRepository,
) {
    // --- Aliran reaktif Room → UI (sudah tersedia di DAO) ---
    val jenisIbadahAktif: Flow<List<IbadahTypeEntity>> = dao.getActiveIbadahTypes()

    fun logsByTanggal(tanggal: String): Flow<List<IbadahLogEntity>> = dao.getLogsByDate(tanggal)

    fun logsByBulan(yearMonth: String): Flow<List<IbadahLogEntity>> = dao.getLogsByMonth(yearMonth)

    /** Seluruh log (reaktif) — untuk chip streak di HomeScreen yang melintasi batas bulan. */
    val allLogs: Flow<List<IbadahLogEntity>> = dao.getAllLogsFlow()

    /** Kuota freeze satu jenis ibadah pada bulan tertentu (untuk chip "Streak Freeze 2/2"). */
    fun freeze(typeId: Int, tahun: Int, bulan: Int) = dao.getFreeze(typeId, tahun, bulan)

    /** Seluruh kuota freeze satu bulan — dipakai JejakScreen untuk chip "Freeze (x/2)". */
    fun freezesBulan(tahun: Int, bulan: Int): Flow<List<StreakFreezeEntity>> =
        dao.getFreezesByMonth(tahun, bulan)

    /** Counter tasbih per dzikir (dipakai Orang 3 pada DzikirScreen). */
    fun tasbih(dzikirKey: String) = dao.getTasbih(dzikirKey)

    // --- Operasi tulis ---

    /**
     * Catat/ubah status ibadah untuk satu tanggal.
     * Upsert aman dipanggil berulang: log (typeId, tanggal) bersifat unik di Room.
     */
    suspend fun catatIbadah(tanggal: String, typeKode: String, status: String, jumlah: Int? = null) {
        val type = dao.getIbadahTypeByKode(typeKode) ?: return // jenis tidak dikenal -> abaikan
        val existing = dao.getLogByTypeAndTanggal(type.id, tanggal)
        dao.upsertIbadahLog(
            (existing ?: IbadahLogEntity(typeId = type.id, tanggal = tanggal, status = status))
                .copy(status = status, jumlah = jumlah ?: existing?.jumlah)
        )
    }

    /**
     * Koreksi data H-1 s.d. H-3 dari JejakScreen.
     * Tanggal di luar jendela koreksi diabaikan (tidak ada tulis ke Room).
     */
    suspend fun catatIbadahDenganKoreksi(tanggalAsli: String, typeKode: String, status: String) {
        val hariIni = LocalDate.now().toString()
        val boleh = StreakCalculator.jendelaKoreksi(hariIni)
        if (tanggalAsli !in boleh) return
        catatIbadah(tanggalAsli, typeKode, status)
    }

    /**
     * Pakai satu jatah Streak Freeze untuk hari ini.
     *
     * @return true bila kuota tersedia dan status FREEZE tertulis;
     *         false bila kuota bulan ini habis (2/2) atau hari ini sudah tercatat aktif.
     */
    suspend fun pakaiStreakFreeze(typeId: Int, tahun: Int, bulan: Int): Boolean {
        val hariIni = LocalDate.now().toString()

        // Hari ini sudah tercatat aktif -> freeze tidak diperlukan, kuota tidak dipakai.
        val logHariIni = dao.getLogByTypeAndTanggal(typeId, hariIni)
        if (logHariIni != null && logHariIni.status in setOf("TEPAT_WAKTU", "TERLAMBAT", "FREEZE")) {
            return false
        }

        val freeze = dao.getFreeze(typeId, tahun, bulan).first()
        val terpakai = freeze?.kuotaTerpakai ?: 0
        val total = freeze?.kuotaTotal ?: 2
        if (terpakai >= total) return false // kuota habis

        dao.upsertStreakFreeze(
            (freeze ?: StreakFreezeEntity(typeId = typeId, tahun = tahun, bulan = bulan))
                .copy(kuotaTerpakai = terpakai + 1)
        )
        dao.upsertIbadahLog(
            (logHariIni ?: IbadahLogEntity(typeId = typeId, tanggal = hariIni, status = "FREEZE"))
                .copy(status = "FREEZE")
        )
        return true
    }

    /**
     * Batalkan freeze hari ini (tombol Freeze ditekan sekali lagi) dan kembalikan kuota.
     * Tidak melakukan apa pun bila log hari ini bukan status FREEZE.
     */
    suspend fun batalkanStreakFreeze(typeId: Int, tahun: Int, bulan: Int) {
        val hariIni = LocalDate.now().toString()
        val log = dao.getLogByTypeAndTanggal(typeId, hariIni) ?: return
        if (log.status != "FREEZE") return
        dao.upsertIbadahLog(log.copy(status = "BELUM"))

        val freeze = dao.getFreeze(typeId, tahun, bulan).first() ?: return
        if (freeze.kuotaTerpakai > 0) {
            dao.upsertStreakFreeze(freeze.copy(kuotaTerpakai = freeze.kuotaTerpakai - 1))
        }
    }

    /**
     * Cadangkan seluruh `ibadah_log` ke Turso — hanya bila pengguna login.
     *
     * @return hasil HTTP Turso; [Result.failure] bila belum login atau jaringan gagal.
     *         Pengujian nyata menunggu token baru (rotasi oleh Orang 4).
     */
    suspend fun backupKeTurso(): Result<Unit> {
        if (!preferences.isLoggedIn.first()) {
            return Result.failure(IllegalStateException("Belum login — backup dilewati"))
        }
        val email = preferences.userEmail.first()
        if (email.isBlank()) return Result.failure(IllegalStateException("Email kosong — backup dilewati"))

        val kodePerId = dao.getAllIbadahTypes().associate { it.id to it.kode }
        val logs = dao.getAllLogs().mapNotNull { log ->
            kodePerId[log.typeId]?.let { kode ->
                TursoIbadahLogDto(
                    email = email,
                    tanggal = log.tanggal,
                    typeKode = kode,
                    status = log.status,
                    jumlah = log.jumlah,
                    waktuCatat = log.waktuCatat,
                )
            }
        }
        return TursoClient.pushIbadahLogsToTurso(logs)
    }

    /** Hapus semua data ibadah lokal (tombol 'Hapus Semua Data' di SettingsScreen). */
    suspend fun hapusSemuaData() {
        dao.clearAllLogs()
        dao.clearAllFreezes()
        dao.clearAllTasbih()
    }
}
