package lat.pam.jejakibadah.data.repository

import lat.pam.jejakibadah.data.local.dao.JejakIbadahDao
import lat.pam.jejakibadah.data.local.entity.IbadahLogEntity
import lat.pam.jejakibadah.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow

/**
 * KERANGKA — Satu-satunya pintu data untuk layar Beranda & Jejak (PDF modul 2).
 *
 * Pemilik tugas: Orang 2 (feat/backend-streak-persistensi).
 * Saat ini SEMUA layar memanipulasi data in-memory — tidak ada satu pun
 * panggilan DAO dari UI. Tugas Anda: implementasikan metode di bawah,
 * lalu ganti mutasi `ibadahList = ibadahList.map { ... }` pada HomeScreen.kt
 * dan `remember` map pada JejakScreen.kt dengan aliran (Flow) dari Room.
 */
class IbadahRepository(
    private val dao: JejakIbadahDao,
    private val preferences: UserPreferencesRepository,
) {
    // --- Aliran reaktif Room → UI (sudah tersedia di DAO) ---
    val jenisIbadahAktif: Flow<List<lat.pam.jejakibadah.data.local.entity.IbadahTypeEntity>> =
        dao.getActiveIbadahTypes()

    fun logsByTanggal(tanggal: String): Flow<List<IbadahLogEntity>> = dao.getLogsByDate(tanggal)

    fun logsByBulan(yearMonth: String): Flow<List<IbadahLogEntity>> = dao.getLogsByMonth(yearMonth)

    // --- Operasi yang perlu diimplementasikan ---
    suspend fun catatIbadah(tanggal: String, typeKode: String, status: String, jumlah: Int? = null) {
        TODO("Orang 2: cari typeId dari typeKode, lalu dao.upsertIbadahLog(...) dengan status TEPAT_WAKTU/TERLAMBAT/JEDA/FREEZE/BELUM")
    }

    suspend fun catatIbadahDenganKoreksi(tanggalAsli: String, typeKode: String, status: String) {
        TODO("Orang 2: koreksi data H-1 s.d. H-3 dari JejakScreen (validasi jendela koreksi di StreakCalculator)")
    }

    suspend fun pakaiStreakFreeze(typeId: Int, tahun: Int, bulan: Int): Boolean {
        TODO("Orang 2: cek kuotaStreakFreezeEntity, naikkan kuotaTerpakai bila masih tersedia, tulis status FREEZE ke ibadah_log")
    }

    suspend fun backupKeTurso() {
        TODO("Orang 2: bila isLoggedIn (UserPreferencesRepository), cadangkan ibadah_log ke Turso (lihat pola HTTP di TursoClient.kt)")
    }

    suspend fun hapusSemuaData() {
        dao.clearAllLogs() // sudah ada; sambungkan ke tombol 'Hapus Semua Data' di SettingsScreen (L1080)
    }
}
