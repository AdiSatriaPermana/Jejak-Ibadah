package lat.pam.jejakibadah.data.local

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class TursoUserDto(
    val id: Int,
    val fullName: String,
    val email: String,
    val deviceInfo: String,
    val createdAt: String
)

/**
 * Baris `ibadah_log` untuk cadangan ke Turso (Orang 2 — Fase 5).
 * [typeKode] dikirim, bukan typeId, agar ID lokal tidak bocor ke server.
 */
data class TursoIbadahLogDto(
    val email: String,
    val tanggal: String,
    val typeKode: String,
    val status: String,
    val jumlah: Int?,
    val waktuCatat: Long
)

object TursoClient {
    // GANTI DENGAN URL (pakai https://) & AUTH TOKEN DARI DASHBOARD TURSO KAMU
    private const val TURSO_HTTP_URL = "https://jejak-ibadah-allprmn.aws-ap-southeast-1.turso.io"
    private const val TURSO_AUTH_TOKEN = "eyJhbGciOiJFZERTQSIsInR5cCI6IkpXVCJ9.eyJhIjoicnciLCJpYXQiOjE3OTU5Njk1OTIsImlkIjoiMDFhMjI3ZmMtYjkwMS03OTE4LWJiNTItZGI2OGM2YTE1Y2RmIiwia2lkIjoiYVE1R2JneC1sdW5hZi16NW4zR0JzbGEtaGFhQUNEQWxHRFVTMzlJVUxyYyIsInJpZCI6ImY5ODhlMzQ1LWQxNWItNGVjNS04MzkzLTU4YjA5ZTZmM2E5NSJ9.f5lyIxLDXPsLjAtbwBG8CUkLJVN4k8jmBUY96LVD8Enn7FWG94WToy2vrwe193_eqGW3-6EFaMPpurLvMrc3Dw"

    suspend fun pushUserToTurso(
        fullName: String,
        email: String,
        passwordHash: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val url = URL("$TURSO_HTTP_URL/v2/pipeline")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Authorization", "Bearer $TURSO_AUTH_TOKEN")
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
            }

            val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
            val args = JSONArray().apply {
                put(JSONObject().put("type", "text").put("value", fullName))
                put(JSONObject().put("type", "text").put("value", email))
                put(JSONObject().put("type", "text").put("value", passwordHash))
                put(JSONObject().put("type", "text").put("value", deviceModel))
            }

            val stmt = JSONObject().apply {
                put(
                    "sql",
                    """
                    INSERT INTO app_users (full_name, email, password_hash, device_info)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT(email) DO UPDATE SET
                        full_name = excluded.full_name,
                        password_hash = excluded.password_hash,
                        device_info = excluded.device_info
                    """.trimIndent()
                )
                put("args", args)
            }

            val requests = JSONArray().apply {
                put(JSONObject().put("type", "execute").put("stmt", stmt))
                put(JSONObject().put("type", "close"))
            }

            conn.outputStream.use {
                it.write(JSONObject().put("requests", requests).toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            conn.disconnect()
            if (code in 200..299) Result.success(Unit)
            else Result.failure(Exception("Turso HTTP $code"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loginUserFromTurso(
        email: String,
        passwordHash: String
    ): Result<TursoUserDto?> = withContext(Dispatchers.IO) {
        try {
            val url = URL("$TURSO_HTTP_URL/v2/pipeline")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Authorization", "Bearer $TURSO_AUTH_TOKEN")
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
            }

            val args = JSONArray().apply {
                put(JSONObject().put("type", "text").put("value", email))
                put(JSONObject().put("type", "text").put("value", passwordHash))
            }
            val stmt = JSONObject().apply {
                put(
                    "sql",
                    "SELECT id, full_name, email, device_info, created_at FROM app_users WHERE email = ? AND password_hash = ? LIMIT 1"
                )
                put("args", args)
            }
            val requests = JSONArray().apply {
                put(JSONObject().put("type", "execute").put("stmt", stmt))
                put(JSONObject().put("type", "close"))
            }

            conn.outputStream.use {
                it.write(JSONObject().put("requests", requests).toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            if (code in 200..299) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val rows = JSONObject(responseText)
                    .getJSONArray("results")
                    .getJSONObject(0)
                    .getJSONObject("response")
                    .getJSONObject("result")
                    .getJSONArray("rows")

                if (rows.length() == 0) {
                    Result.success(null)
                } else {
                    val row = rows.getJSONArray(0)
                    Result.success(
                        TursoUserDto(
                            id = row.getJSONObject(0).optString("value").toIntOrNull() ?: 0,
                            fullName = row.getJSONObject(1).optString("value"),
                            email = row.getJSONObject(2).optString("value"),
                            deviceInfo = row.getJSONObject(3).optString("value", "-"),
                            createdAt = row.getJSONObject(4).optString("value", "")
                        )
                    )
                }
            } else {
                conn.disconnect()
                Result.failure(Exception("Turso HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePasswordInTurso(
        email: String,
        newPasswordHash: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val url = URL("$TURSO_HTTP_URL/v2/pipeline")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Authorization", "Bearer $TURSO_AUTH_TOKEN")
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
            }

            val args = JSONArray().apply {
                put(JSONObject().put("type", "text").put("value", newPasswordHash))
                put(JSONObject().put("type", "text").put("value", email))
            }
            val stmt = JSONObject().apply {
                put("sql", "UPDATE app_users SET password_hash = ? WHERE email = ?")
                put("args", args)
            }
            val requests = JSONArray().apply {
                put(JSONObject().put("type", "execute").put("stmt", stmt))
                put(JSONObject().put("type", "close"))
            }

            conn.outputStream.use {
                it.write(JSONObject().put("requests", requests).toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            if (code in 200..299) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val affected = JSONObject(responseText)
                    .getJSONArray("results")
                    .getJSONObject(0)
                    .getJSONObject("response")
                    .getJSONObject("result")
                    .optInt("affected_row_count", 0)
                Result.success(affected > 0)
            } else {
                conn.disconnect()
                Result.failure(Exception("Turso HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchAllUsersFromTurso(): Result<List<TursoUserDto>> = withContext(Dispatchers.IO) {
        try {
            val url = URL("$TURSO_HTTP_URL/v2/pipeline")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Authorization", "Bearer $TURSO_AUTH_TOKEN")
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
            }

            val stmt = JSONObject().put(
                "sql",
                "SELECT id, full_name, email, device_info, created_at FROM app_users ORDER BY id DESC"
            )
            val requests = JSONArray().apply {
                put(JSONObject().put("type", "execute").put("stmt", stmt))
                put(JSONObject().put("type", "close"))
            }

            conn.outputStream.use {
                it.write(JSONObject().put("requests", requests).toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            if (code in 200..299) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val rows = JSONObject(responseText)
                    .getJSONArray("results")
                    .getJSONObject(0)
                    .getJSONObject("response")
                    .getJSONObject("result")
                    .getJSONArray("rows")

                val users = buildList {
                    for (i in 0 until rows.length()) {
                        val row = rows.getJSONArray(i)
                        add(
                            TursoUserDto(
                                id = row.getJSONObject(0).optString("value").toIntOrNull() ?: 0,
                                fullName = row.getJSONObject(1).optString("value"),
                                email = row.getJSONObject(2).optString("value"),
                                deviceInfo = row.getJSONObject(3).optString("value", "-"),
                                createdAt = row.getJSONObject(4).optString("value", "")
                            )
                        )
                    }
                }
                Result.success(users)
            } else {
                conn.disconnect()
                Result.failure(Exception("Turso HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Cadangkan log ibadah pengguna ke tabel `ibadah_log` di Turso (Orang 2 — Fase 5).
     *
     * Satu permintaan pipeline berisi: CREATE TABLE IF NOT EXISTS + satu INSERT per baris
     * dengan upsert `(email, tanggal, type_kode)` — aman dijalankan berulang, baris lama
     * diperbarui, bukan terduplikasi. Token & URL memakai konstanta yang sama dengan
     * fungsi lain (rotasi token oleh Orang 4 otomatis berlaku juga untuk backup ini).
     */
    suspend fun pushIbadahLogsToTurso(logs: List<TursoIbadahLogDto>): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("$TURSO_HTTP_URL/v2/pipeline")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Authorization", "Bearer $TURSO_AUTH_TOKEN")
                    setRequestProperty("Content-Type", "application/json")
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                }

                val requests = JSONArray().apply {
                    put(
                        JSONObject().put("type", "execute").put(
                            "stmt",
                            JSONObject().put(
                                "sql",
                                """
                                CREATE TABLE IF NOT EXISTS ibadah_log (
                                    email TEXT NOT NULL,
                                    tanggal TEXT NOT NULL,
                                    type_kode TEXT NOT NULL,
                                    status TEXT NOT NULL,
                                    jumlah INTEGER,
                                    waktu_catat INTEGER NOT NULL,
                                    PRIMARY KEY (email, tanggal, type_kode)
                                )
                                """.trimIndent()
                            )
                        )
                    )
                    for (log in logs) {
                        // Dua varian SQL: jumlah NULL tidak dikirim sebagai argumen
                        // (API pipeline Turso tidak punya tipe "null" yang pasti aman).
                        val sql = if (log.jumlah == null) {
                            """
                            INSERT INTO ibadah_log (email, tanggal, type_kode, status, jumlah, waktu_catat)
                            VALUES (?, ?, ?, ?, NULL, ?)
                            ON CONFLICT(email, tanggal, type_kode) DO UPDATE SET
                                status = excluded.status,
                                jumlah = excluded.jumlah,
                                waktu_catat = excluded.waktu_catat
                            """.trimIndent()
                        } else {
                            """
                            INSERT INTO ibadah_log (email, tanggal, type_kode, status, jumlah, waktu_catat)
                            VALUES (?, ?, ?, ?, ?, ?)
                            ON CONFLICT(email, tanggal, type_kode) DO UPDATE SET
                                status = excluded.status,
                                jumlah = excluded.jumlah,
                                waktu_catat = excluded.waktu_catat
                            """.trimIndent()
                        }
                        val args = JSONArray().apply {
                            put(JSONObject().put("type", "text").put("value", log.email))
                            put(JSONObject().put("type", "text").put("value", log.tanggal))
                            put(JSONObject().put("type", "text").put("value", log.typeKode))
                            put(JSONObject().put("type", "text").put("value", log.status))
                            if (log.jumlah != null) {
                                put(JSONObject().put("type", "integer").put("value", log.jumlah))
                            }
                            put(JSONObject().put("type", "integer").put("value", log.waktuCatat))
                        }
                        val stmt = JSONObject().apply {
                            put("sql", sql)
                            put("args", args)
                        }
                        put(JSONObject().put("type", "execute").put("stmt", stmt))
                    }
                    put(JSONObject().put("type", "close"))
                }

                conn.outputStream.use {
                    it.write(JSONObject().put("requests", requests).toString().toByteArray(Charsets.UTF_8))
                }

                val code = conn.responseCode
                conn.disconnect()
                if (code in 200..299) Result.success(Unit)
                else Result.failure(Exception("Turso HTTP $code"))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}