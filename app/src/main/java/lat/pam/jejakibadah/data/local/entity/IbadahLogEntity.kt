package lat.pam.jejakibadah.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
@Entity(
    tableName = "ibadah_log",
    foreignKeys = [
        ForeignKey(
            entity = IbadahTypeEntity::class,
            parentColumns = ["id"],
            childColumns = ["typeId"],
            onDelete = ForeignKey.CASCADE // Jika jenis ibadah dihapus, log-nya ikut terhapus
        )
    ],
    indices = [
        // Unik per pengguna (fix keamanan S4): akun berbeda boleh punya log
        // jenis+tanggal yang sama tanpa saling menimpa.
        Index(value = ["typeId", "tanggal", "userEmail"], unique = true),
        Index(value = ["tanggal"]) // Mempercepat query heatmap bulanan
    ]
)
data class IbadahLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val typeId: Int,
    val tanggal: String,       // Format "yyyy-MM-dd" (dihitung mulai Subuh)
    val status: String,        // "SELESAI", "TERLAMBAT", "JEDA", "BELUM"
    val jumlah: Int? = null,   // Untuk tilawah (misal: 2 halaman)
    val waktuCatat: Long = System.currentTimeMillis(),
    /**
     * Pemilik baris (fix keamanan S4): email akun, "" bila tamu / baris legacy
     * hasil migrasi v2→v3. Query difilter per email di JejakIbadahDao.
     */
    val userEmail: String = ""
)