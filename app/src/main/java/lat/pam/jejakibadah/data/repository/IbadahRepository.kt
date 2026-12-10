package lat.pam.jejakibadah.data.repository

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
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
 *
 * Fix keamanan S4 (user-scoped): `ibadah_log` & `streak_freeze` dimiliki per
 * email — baca difilter, tulis di-stamp [emailAktif], dan logout TIDAK menghapus
 * data (akun lain hanya tidak bisa melihatnya; data akun ini utuh saat login lagi).
 * Tabel seed/preferensi (ibadah_type, prayer_setting, dzikir, tasbih) tetap
 * device-level — bukan data pribadi satu akun.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class IbadahRepository(
    private val dao: JejakIbadahDao,
    private val preferences: UserPreferencesRepository,
) {
    /**
     * Email pemilik data saat ini ("" bila tamu/belum login). Semua aliran Room
     * untuk 2 tabel inti mengikuti email ini — ganti akun → UI ikut berganti.
     */
    private val emailAktif: Flow<String> = preferences.userEmail

    // --- Aliran reaktif Room → UI (sudah tersedia di DAO) ---
    val jenisIbadahAktif: Flow<List<IbadahTypeEntity>> = dao.getActiveIbadahTypes()

    fun logsByTanggal(tanggal: String): Flow<List<IbadahLogEntity>> =
        emailAktif.flatMapLatest { dao.getLogsByDate(tanggal, it) }

    fun logsByBulan(yearMonth: String): Flow<List<IbadahLogEntity>> =
        emailAktif.flatMapLatest { dao.getLogsByMonth(yearMonth, it) }

    /** Seluruh log milik akun aktif (reaktif) — chip streak di HomeScreen. */
    val allLogs: Flow<List<IbadahLogEntity>> =
        emailAktif.flatMapLatest { dao.getAllLogsFlow(it) }

    /** Kuota freeze satu jenis ibadah pada bulan tertentu (untuk chip "Streak Freeze 2/2"). */
    fun freeze(typeId: Int, tahun: Int, bulan: Int): Flow<StreakFreezeEntity?> =
        emailAktif.flatMapLatest { dao.getFreeze(typeId, tahun, bulan, it) }

    /** Seluruh kuota freeze satu bulan — dipakai JejakScreen untuk chip "Freeze (x/2)". */
    fun freezesBulan(tahun: Int, bulan: Int): Flow<List<StreakFreezeEntity>> =
        emailAktif.flatMapLatest { dao.getFreezesByMonth(tahun, bulan, it) }

    /** Counter tasbih per dzikir (dipakai Orang 3 pada DzikirScreen) — device-level. */
    fun tasbih(dzikirKey: String) = dao.getTasbih(dzikirKey)

    // --- Operasi tulis ---

    /**
     * Catat/ubah status ibadah untuk satu tanggal.
     * Upsert aman dipanggil berulang: log (typeId, tanggal) bersifat unik di Room.
     */
    suspend fun catatIbadah(tanggal: String, typeKode: String, status: String, jumlah: Int? = null) {
        val email = preferences.userEmail.first()
        val type = dao.getIbadahTypeByKode(typeKode) ?: return // jenis tidak dikenal -> abaikan
        val existing = dao.getLogByTypeAndTanggal(type.id, tanggal, email)
        dao.upsertIbadahLog(
            (existing ?: IbadahLogEntity(typeId = type.id, tanggal = tanggal, status = status, userEmail = email))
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
        val email = preferences.userEmail.first()
        val hariIni = LocalDate.now().toString()

        // Hari ini sudah tercatat aktif -> freeze tidak diperlukan, kuota tidak dipakai.
        val logHariIni = dao.getLogByTypeAndTanggal(typeId, hariIni, email)
        if (logHariIni != null && logHariIni.status in setOf("TEPAT_WAKTU", "TERLAMBAT", "FREEZE")) {
            return false
        }

        val freeze = dao.getFreeze(typeId, tahun, bulan, email).first()
        val terpakai = freeze?.kuotaTerpakai ?: 0
        val total = freeze?.kuotaTotal ?: 2
        if (terpakai >= total) return false // kuota habis

        dao.upsertStreakFreeze(
            (freeze ?: StreakFreezeEntity(typeId = typeId, tahun = tahun, bulan = bulan, userEmail = email))
                .copy(kuotaTerpakai = terpakai + 1)
        )
        dao.upsertIbadahLog(
            (logHariIni ?: IbadahLogEntity(typeId = typeId, tanggal = hariIni, status = "FREEZE", userEmail = email))
                .copy(status = "FREEZE")
        )
        return true
    }

    /**
     * Batalkan freeze hari ini (tombol Freeze ditekan sekali lagi) dan kembalikan kuota.
     * Tidak melakukan apa pun bila log hari ini bukan status FREEZE.
     */
    suspend fun batalkanStreakFreeze(typeId: Int, tahun: Int, bulan: Int) {
        val email = preferences.userEmail.first()
        val hariIni = LocalDate.now().toString()
        val log = dao.getLogByTypeAndTanggal(typeId, hariIni, email) ?: return
        if (log.status != "FREEZE") return
        dao.upsertIbadahLog(log.copy(status = "BELUM"))

        val freeze = dao.getFreeze(typeId, tahun, bulan, email).first() ?: return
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
        // S4: hanya log milik akun aktif yang di-push — tidak lagi men-tag
        // catatan akun lain ke email yang sedang login.
        val logs = dao.getAllLogs(email).mapNotNull { log ->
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

    /**
     * Hapus semua data ibadah milik akun aktif (tombol 'Hapus Semua Data' di
     * SettingsScreen). Terbatas pada baris ber-`userEmail` sesi ini (S4) —
     * data akun lain yang tersembunyi tidak ikut terhapus.
     */
    suspend fun hapusSemuaData() {
        val email = preferences.userEmail.first()
        dao.clearLogsForUser(email)
        dao.clearFreezesForUser(email)
        dao.clearAllTasbih() // tasbih tetap device-level
    }

    /**
     * Klaim baris tanpa pemilik (`userEmail = ''` — hasil backfill migrasi v2→v3
     * atau catatan sesi tamu) ke [email] (fix keamanan S4).
     *
     * Dipanggil saat login/register sukses dan saat app start dengan sesi aktif,
     * supaya data pengguna lama tetap terlihat setelah upgrade (Room tidak bisa
     * mengakses DataStore di dalam migrasi). Idempoten — hanya menyentuh baris ''.
     * Akun pertama yang login setelah upgrade berhak atas data tanpa pemilik ini.
     */
    suspend fun klaimDataTanpaPemilik(email: String) {
        if (email.isBlank()) return
        dao.claimLogsWithoutOwner(email)
        dao.claimFreezesWithoutOwner(email)
    }
}
