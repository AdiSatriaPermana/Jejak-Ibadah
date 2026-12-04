package lat.pam.jejakibadah.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import lat.pam.jejakibadah.data.local.dao.JejakIbadahDao
import lat.pam.jejakibadah.data.local.entity.DzikirEntity
import lat.pam.jejakibadah.data.local.entity.IbadahLogEntity
import lat.pam.jejakibadah.data.local.entity.IbadahTypeEntity
import lat.pam.jejakibadah.data.local.entity.PrayerSettingEntity
import lat.pam.jejakibadah.data.local.entity.StreakFreezeEntity
import lat.pam.jejakibadah.data.local.entity.TasbihHistoryEntity

// KERANGKA (Orang 2 — feat/backend-streak-persistensi):
//  - 2 entity baru sudah didaftarkan di bawah.
//  - exportSchema = true + argumen room.schemaLocation ada di app/build.gradle.kts.
//  - fallbackToDestructiveMigration() sudah DIGANTI Migration(1, 2) — data user tidak hilang.
//  - getDatabase() kini dipanggil dari JejakIbadahApplication (singleton).
@Database(
    entities = [
        IbadahTypeEntity::class,
        IbadahLogEntity::class,
        PrayerSettingEntity::class,
        DzikirEntity::class,
        StreakFreezeEntity::class,
        TasbihHistoryEntity::class,
    ],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun jejakIbadahDao(): JejakIbadahDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Migrasi v1 (4 entity lama) -> v2 (menambah streak_freeze & tasbih_history).
         * DITULIS TEPAT sesuai skema yang divalidasi Room — kalau ada selisih satu
         * kolom pun, Room akan gagal saat startup. Skema hasil ekspor tersimpan di
         * app/schemas/ (lihat argumen room.schemaLocation di build.gradle.kts).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `streak_freeze` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `typeId` INTEGER NOT NULL,
                        `tahun` INTEGER NOT NULL,
                        `bulan` INTEGER NOT NULL,
                        `kuotaTotal` INTEGER NOT NULL,
                        `kuotaTerpakai` INTEGER NOT NULL,
                        FOREIGN KEY(`typeId`) REFERENCES `ibadah_type`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_streak_freeze_typeId_tahun_bulan` " +
                        "ON `streak_freeze` (`typeId`, `tahun`, `bulan`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tasbih_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dzikirKey` TEXT NOT NULL,
                        `jumlah` INTEGER NOT NULL,
                        `target` INTEGER NOT NULL,
                        `diubahPada` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "jejak_ibadah_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class DatabaseCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                CoroutineScope(Dispatchers.IO).launch {
                    isiDataAwal(database.jejakIbadahDao())
                }
            }
        }

        suspend fun isiDataAwal(dao: JejakIbadahDao) {
            // 1. Seed Jenis Ibadah Bawaan
            val defaultIbadah = listOf(
                IbadahTypeEntity(
                    kode = "SALAT_SUBUH",
                    nama = "Salat Subuh",
                    kategori = "SALAT",
                    urutan = 1
                ),
                IbadahTypeEntity(
                    kode = "DZIKIR_PAGI",
                    nama = "Dzikir Pagi",
                    kategori = "DZIKIR",
                    urutan = 2
                ),
                IbadahTypeEntity(
                    kode = "SALAT_ZUHUR",
                    nama = "Salat Zuhur",
                    kategori = "SALAT",
                    urutan = 3
                ),
                IbadahTypeEntity(
                    kode = "SALAT_ASAR",
                    nama = "Salat Asar",
                    kategori = "SALAT",
                    urutan = 4
                ),
                IbadahTypeEntity(
                    kode = "DZIKIR_PETANG",
                    nama = "Dzikir Petang",
                    kategori = "DZIKIR",
                    urutan = 5
                ),
                IbadahTypeEntity(
                    kode = "SALAT_MAGRIB",
                    nama = "Salat Magrib",
                    kategori = "SALAT",
                    urutan = 6
                ),
                IbadahTypeEntity(
                    kode = "SALAT_ISYA",
                    nama = "Salat Isya",
                    kategori = "SALAT",
                    urutan = 7
                ),
                IbadahTypeEntity(
                    kode = "TILAWAH",
                    nama = "Tilawah Harian",
                    kategori = "TILAWAH",
                    targetHarian = 2,
                    satuan = "halaman",
                    urutan = 8
                )
            )
            dao.insertAllIbadahTypes(defaultIbadah)

            // 2. Seed Pengaturan 5 Waktu Salat
            val waktuSalat = listOf("SUBUH", "ZUHUR", "ASAR", "MAGRIB", "ISYA")
            waktuSalat.forEach { waktu ->
                dao.upsertPrayerSetting(
                    PrayerSettingEntity(
                        waktu = waktu,
                        suara = if (waktu == "SUBUH") "azan_subuh" else "azan_umum"
                    )
                )
            }
        }
    }
}