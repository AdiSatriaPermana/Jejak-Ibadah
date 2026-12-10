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
    version = 3,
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

        /**
         * Migrasi v2 -> v3 (fix keamanan S4): kolom `userEmail` sebagai pemilik baris
         * di `ibadah_log` & `streak_freeze`, plus unique index diperluas menjadi
         * per-pengguna supaya akun berbeda tidak saling menimpa.
         *
         * Pola table-rebuild (CREATE baru → salin → DROP → RENAME) — cara standar
         * SQLite menambah kolom NOT NULL tanpa DEFAULT clause, sehingga struktur
         * akhir ditulis TEPAT sesuai anotasi entity (validasi skema Room saat
         * startup cocok persis, tanpa ambiguitas defaultValue).
         * Baris lama di-backfill '' (tanpa pemilik) — diklaim ke akun pertama yang
         * login lewat IbadahRepository.klaimDataTanpaPemilik().
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // --- ibadah_log: + userEmail ---
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ibadah_log_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `typeId` INTEGER NOT NULL,
                        `tanggal` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `jumlah` INTEGER,
                        `waktuCatat` INTEGER NOT NULL,
                        `userEmail` TEXT NOT NULL,
                        FOREIGN KEY(`typeId`) REFERENCES `ibadah_type`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT INTO `ibadah_log_new` " +
                        "(`id`, `typeId`, `tanggal`, `status`, `jumlah`, `waktuCatat`, `userEmail`) " +
                        "SELECT `id`, `typeId`, `tanggal`, `status`, `jumlah`, `waktuCatat`, '' FROM `ibadah_log`"
                )
                db.execSQL("DROP TABLE `ibadah_log`")
                db.execSQL("ALTER TABLE `ibadah_log_new` RENAME TO `ibadah_log`")
                db.execSQL(
                    "CREATE UNIQUE INDEX `index_ibadah_log_typeId_tanggal_userEmail` " +
                        "ON `ibadah_log` (`typeId`, `tanggal`, `userEmail`)"
                )
                db.execSQL("CREATE INDEX `index_ibadah_log_tanggal` ON `ibadah_log` (`tanggal`)")

                // --- streak_freeze: + userEmail ---
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `streak_freeze_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `typeId` INTEGER NOT NULL,
                        `tahun` INTEGER NOT NULL,
                        `bulan` INTEGER NOT NULL,
                        `kuotaTotal` INTEGER NOT NULL,
                        `kuotaTerpakai` INTEGER NOT NULL,
                        `userEmail` TEXT NOT NULL,
                        FOREIGN KEY(`typeId`) REFERENCES `ibadah_type`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT INTO `streak_freeze_new` " +
                        "(`id`, `typeId`, `tahun`, `bulan`, `kuotaTotal`, `kuotaTerpakai`, `userEmail`) " +
                        "SELECT `id`, `typeId`, `tahun`, `bulan`, `kuotaTotal`, `kuotaTerpakai`, '' FROM `streak_freeze`"
                )
                db.execSQL("DROP TABLE `streak_freeze`")
                db.execSQL("ALTER TABLE `streak_freeze_new` RENAME TO `streak_freeze`")
                db.execSQL(
                    "CREATE UNIQUE INDEX `index_streak_freeze_typeId_tahun_bulan_userEmail` " +
                        "ON `streak_freeze` (`typeId`, `tahun`, `bulan`, `userEmail`)"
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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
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