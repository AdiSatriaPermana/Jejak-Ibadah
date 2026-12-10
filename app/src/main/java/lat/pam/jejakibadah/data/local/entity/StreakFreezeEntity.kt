package lat.pam.jejakibadah.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * KERANGKA — Kuota Streak Freeze per jenis ibadah per bulan (PDF modul 2).
 *
 * Pemilik tugas: Orang 2 (feat/backend-streak-persistensi).
 * Kontrak: pengguna boleh membekukan streak maksimal 2x per bulan per jenis ibadah,
 * sehingga status hari ini menjadi "FREEZE" tanpa memutus rentetan.
 */
@Entity(
    tableName = "streak_freeze",
    foreignKeys = [
        ForeignKey(
            entity = IbadahTypeEntity::class,
            parentColumns = ["id"],
            childColumns = ["typeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        // Unik per pengguna (fix keamanan S4): kuota freeze terpisah antar akun.
        Index(value = ["typeId", "tahun", "bulan", "userEmail"], unique = true) // 1 freeze per jenis per bulan per pengguna
    ]
)
data class StreakFreezeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val typeId: Int,               // FK ke ibadah_type.id
    val tahun: Int,                // contoh: 2026
    val bulan: Int,                // 1..12
    val kuotaTotal: Int = 2,       // sesuai UI "Streak Freeze (2/2)"
    val kuotaTerpakai: Int = 0,
    /**
     * Pemilik baris (fix keamanan S4): email akun, "" bila tamu / baris legacy
     * hasil migrasi v2→v3.
     */
    val userEmail: String = ""
)
