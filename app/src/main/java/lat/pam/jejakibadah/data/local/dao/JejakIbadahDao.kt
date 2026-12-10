package lat.pam.jejakibadah.data.local.dao

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import lat.pam.jejakibadah.data.local.entity.*

@Dao
interface JejakIbadahDao {

    // --- 1. JENIS IBADAH ---
    @Query("SELECT * FROM ibadah_type WHERE aktif = 1 ORDER BY urutan ASC")
    fun getActiveIbadahTypes(): Flow<List<IbadahTypeEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIbadahTypes(types: List<IbadahTypeEntity>)

    @Query("SELECT * FROM ibadah_type ORDER BY urutan ASC")
    suspend fun getAllIbadahTypes(): List<IbadahTypeEntity>

    // --- 2. LOG HARIAN, STREAK & HEATMAP (fix keamanan S4: difilter per pemilik) ---
    @Query("SELECT * FROM ibadah_log WHERE tanggal = :tanggal AND userEmail = :userEmail")
    fun getLogsByDate(tanggal: String, userEmail: String): Flow<List<IbadahLogEntity>>

    @Query("SELECT * FROM ibadah_log WHERE typeId = :typeId AND userEmail = :userEmail ORDER BY tanggal DESC")
    suspend fun getLogsForStreak(typeId: Int, userEmail: String): List<IbadahLogEntity>

    @Query("SELECT * FROM ibadah_log WHERE tanggal LIKE :yearMonth || '%' AND userEmail = :userEmail")
    fun getLogsByMonth(yearMonth: String, userEmail: String): Flow<List<IbadahLogEntity>>

    @Upsert
    suspend fun upsertIbadahLog(log: IbadahLogEntity)

    // --- 3. PENGATURAN AZAN ---
    @Query("SELECT * FROM prayer_setting")
    fun getAllPrayerSettings(): Flow<List<PrayerSettingEntity>>

    @Upsert
    suspend fun upsertPrayerSetting(setting: PrayerSettingEntity)

    // --- 4. DZIKIR & DOA ---
    @Query("SELECT * FROM dzikir WHERE kategori = :kategori")
    fun getDzikirByKategori(kategori: String): Flow<List<DzikirEntity>>

    @Query("UPDATE dzikir SET favorit = :isFavorit WHERE id = :id")
    suspend fun updateFavoritDzikir(id: Int, isFavorit: Boolean)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllDzikir(list: List<DzikirEntity>)

    // --- 5. HAPUS DATA PER PENGGUNA (fix keamanan S4) ---
    @Query("DELETE FROM ibadah_log WHERE userEmail = :userEmail")
    suspend fun clearLogsForUser(userEmail: String)

    // --- 6. JENIS IBADAH PER KODE (dipakai IbadahRepository.catatIbadah) ---
    @Query("SELECT * FROM ibadah_type WHERE kode = :kode LIMIT 1")
    suspend fun getIbadahTypeByKode(kode: String): IbadahTypeEntity?

    // --- 7. STREAK FREEZE (tabel streak_freeze, fix keamanan S4: per pemilik) ---
    // Kuota maksimum 2/bulan dicek di IbadahRepository, bukan di sini.
    @Query("SELECT * FROM streak_freeze WHERE typeId = :typeId AND tahun = :tahun AND bulan = :bulan AND userEmail = :userEmail LIMIT 1")
    fun getFreeze(typeId: Int, tahun: Int, bulan: Int, userEmail: String): Flow<StreakFreezeEntity?>

    // Seluruh kuota freeze satu bulan — chip "Freeze (x/2)" di JejakScreen (Fase 7).
    @Query("SELECT * FROM streak_freeze WHERE tahun = :tahun AND bulan = :bulan AND userEmail = :userEmail")
    fun getFreezesByMonth(tahun: Int, bulan: Int, userEmail: String): Flow<List<StreakFreezeEntity>>

    @Upsert
    suspend fun upsertStreakFreeze(freeze: StreakFreezeEntity)

    // --- 8. TASBIH (tabel tasbih_history) ---
    // Dipakai Orang 3 pada DzikirScreen — jangan hapus fitur bookmark dzikir yang sudah ada.
    @Query("SELECT * FROM tasbih_history WHERE dzikirKey = :dzikirKey LIMIT 1")
    fun getTasbih(dzikirKey: String): Flow<TasbihHistoryEntity?>

    @Upsert
    suspend fun upsertTasbih(tasbih: TasbihHistoryEntity)

    // --- 9. LOG PER JENIS + TANGGAL (mempercepat StreakCalculator, per pemilik S4) ---
    @Query("SELECT * FROM ibadah_log WHERE typeId = :typeId AND tanggal = :tanggal AND userEmail = :userEmail LIMIT 1")
    suspend fun getLogByTypeAndTanggal(typeId: Int, tanggal: String, userEmail: String): IbadahLogEntity?

    @Query("SELECT * FROM ibadah_log WHERE typeId = :typeId AND userEmail = :userEmail ORDER BY tanggal ASC")
    suspend fun getLogsByType(typeId: Int, userEmail: String): List<IbadahLogEntity>

    @Query("SELECT * FROM ibadah_log WHERE userEmail = :userEmail ORDER BY tanggal ASC")
    suspend fun getAllLogs(userEmail: String): List<IbadahLogEntity>

    // Aliran reaktif seluruh log milik satu pengguna — dipakai HomeScreen untuk chip streak (Fase 6).
    @Query("SELECT * FROM ibadah_log WHERE userEmail = :userEmail ORDER BY tanggal ASC")
    fun getAllLogsFlow(userEmail: String): Flow<List<IbadahLogEntity>>

    // --- 10. HAPUS DATA PENUH PER PENGGUNA (tombol 'Hapus Semua Data' SettingsScreen, S4) ---
    @Query("DELETE FROM streak_freeze WHERE userEmail = :userEmail")
    suspend fun clearFreezesForUser(userEmail: String)

    @Query("DELETE FROM tasbih_history")
    suspend fun clearAllTasbih()

    // --- 11. KLAIM BARIS TANPA PEMILIK (backfill migrasi v2→v3: '' → akun yang login) ---
    // Dipanggil IbadahRepository.klaimDataTanpaPemilik() — idempoten, hanya baris ''.
    @Query("UPDATE ibadah_log SET userEmail = :userEmail WHERE userEmail = ''")
    suspend fun claimLogsWithoutOwner(userEmail: String)

    @Query("UPDATE streak_freeze SET userEmail = :userEmail WHERE userEmail = ''")
    suspend fun claimFreezesWithoutOwner(userEmail: String)
}