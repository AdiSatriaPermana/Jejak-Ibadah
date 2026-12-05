package lat.pam.jejakibadah.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * KERANGKA — Progres hitungan tasbih digital terakhir (PDF modul 4).
 *
 * Pemilik tugas: Orang 2 (feat/backend-streak-persistensi).
 * Dipakai Orang 3 (Dzikir) untuk membaca/menyimpan counter & target tasbih
 * agar tidak hilang saat berpindah layar atau aplikasi ditutup.
 */
@Entity(tableName = "tasbih_history")
data class TasbihHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val dzikirKey: String,         // id bacaan di assets/dzikir_data.json (mis. "tasbih_istighfar")
    val jumlah: Int = 0,           // counter terakhir
    val target: Int = 33,          // 33 / 99 / 0 = tak terbatas
    val diubahPada: Long = System.currentTimeMillis()
)
