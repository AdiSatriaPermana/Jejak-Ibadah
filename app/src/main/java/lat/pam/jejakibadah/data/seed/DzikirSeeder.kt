package lat.pam.jejakibadah.data.seed

import android.content.Context
import lat.pam.jejakibadah.data.local.dao.JejakIbadahDao
import lat.pam.jejakibadah.data.local.entity.DzikirEntity
import org.json.JSONObject

/**
 * KERANGKA — Memuat assets/dzikir_data.json → tabel dzikir Room (PDF modul 4).
 *
 * Pemilik tugas: Orang 3 (feat/kiblat-dzikir-kalender).
 *
 * Saat ini DzikirScreen.kt menampilkan 5 bacaan HARDLOCKED inline (L85-140)
 * dan folder assets/ tidak ada sama sekali. Setelah seeder ini berjalan,
 * layar membaca dari Room (DAO getDzikirByKategori / updateFavoritDzikir sudah tersedia).
 *
 * Jalankan sekali saat aplikasi dibuka (mis. dari DatabaseCallback milik Orang 2
 * — koordinasi dengannya) dengan mode insert-ignore agar bookmark pengguna tidak hilang.
 */
object DzikirSeeder {

    const val PATH = "dzikir_data.json"

    /** Skema JSON yang didukung (lihat assets/dzikir_data.json). */
    data class DzikirDto(
        val id: String,
        val kategori: String,     // PAGI | PETANG | SETELAH_SALAT | DOA_HARIAN
        val judul: String,
        val arab: String,
        val latin: String,
        val terjemahan: String,
        val target: Int,
        val rujukan: String,
    )

    /** Baca & parse berkas aset. */
    fun bacaDariAset(context: Context): List<DzikirDto> {
        TODO("Orang 3: context.assets.open(PATH) → JSONObject → JSONArray → map ke DzikirDto")
    }

    /** Simpan ke Room lewat dao.insertAllDzikir (OnConflictStrategy.IGNORE sudah disetel). */
    suspend fun seeder(dao: JejakIbadahDao, context: Context) {
        TODO("Orang 3: dao.insertAllDzikir(bacaDariAset(context).map { ... DzikirEntity(...) })")
    }
}
