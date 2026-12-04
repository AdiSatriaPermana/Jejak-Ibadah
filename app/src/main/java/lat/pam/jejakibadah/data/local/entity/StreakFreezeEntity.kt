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
        Index(value = ["typeId", "tahun", "bulan"], unique = true) // 1 freeze per jenis per bulan
    ]
)
data class StreakFreezeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val typeId: Int,               // FK ke ibadah_type.id
    val tahun: Int,                // contoh: 2026
    val bulan: Int,                // 1..12
    val kuotaTotal: Int = 2,       // sesuai UI "Streak Freeze (2/2)"
    val kuotaTerpakai: Int = 0
)
