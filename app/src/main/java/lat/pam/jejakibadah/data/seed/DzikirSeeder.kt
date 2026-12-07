package lat.pam.jejakibadah.data.seed

import android.content.Context
import lat.pam.jejakibadah.data.local.dao.JejakIbadahDao
import lat.pam.jejakibadah.data.local.entity.DzikirEntity
import org.json.JSONObject

object DzikirSeeder {

    const val PATH = "dzikir_data.json"

    data class DzikirDto(
        val id: String,
        val kategori: String,
        val judul: String,
        val arab: String,
        val latin: String,
        val terjemahan: String,
        val target: Int,
        val rujukan: String,
    )

    fun bacaDariAset(context: Context): List<DzikirDto> {
        val jsonString = context.assets.open(PATH).bufferedReader().use { it.readText() }
        val rootObject = JSONObject(jsonString)
        val arrayKeys = listOf("pagi", "petang", "setelah_salat", "doa_harian", "tasbih")
        val hasil = mutableListOf<DzikirDto>()

        for (key in arrayKeys) {
            if (!rootObject.has(key)) continue
            val jsonArray = rootObject.getJSONArray(key)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                hasil.add(
                    DzikirDto(
                        id = obj.optString("id", "${key}_$i"),
                        kategori = obj.optString("kategori", key.uppercase()),
                        judul = obj.getString("judul"),
                        arab = obj.optString("arab", ""),
                        latin = obj.getString("latin"),
                        terjemahan = obj.getString("terjemahan"),
                        target = obj.optInt("target", 1),
                        rujukan = obj.optString("rujukan", "")
                    )
                )
            }
        }
        return hasil
    }

    suspend fun seeder(dao: JejakIbadahDao, context: Context) {
        val entities = bacaDariAset(context).map { dto ->
            DzikirEntity(
                kategori = dto.kategori,
                judul = dto.judul,
                arab = dto.arab,
                latin = dto.latin,
                terjemahan = dto.terjemahan,
                jumlahBaca = dto.target,
                sumber = dto.rujukan
            )
        }
        dao.insertAllDzikir(entities)
    }
}