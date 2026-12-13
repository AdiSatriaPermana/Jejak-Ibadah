package app.project.kel7.data.local

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.project.kel7.BuildConfig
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

data class TursoIbadahLogDto(
    val email: String,
    val tanggal: String,
    val typeKode: String,
    val status: String,
    val jumlah: Int?,
    val waktuCatat: Long
)

object TursoClient {
    // Fix keamanan S9: TURSO_HTTP_URL menunjuk proxy Cloudflare Worker, dan
    // BuildConfig.TURSO_AUTH_TOKEN kini berisi APP_KEY — bukan token database.
    // Token Turso yang asli hanya hidup sebagai secret di worker; setiap request
    // membawa header X-App-Key, dan worker menegakkan allowlist SQL + rate-limit.
    private val TURSO_HTTP_URL: String = BuildConfig.TURSO_HTTP_URL
    private val APP_KEY: String = BuildConfig.TURSO_AUTH_TOKEN

    private fun isConfigValid(): Boolean =
        TURSO_HTTP_URL.isNotBlank() && TURSO_HTTP_URL.startsWith("http")

    /**
     * Cek apakah email sudah terdaftar di `app_users`.
     * Dipakai saat register supaya tidak menimpa akun yang sudah ada.
     */
    suspend fun emailExists(email: String): Result<Boolean> = withContext(Dispatchers.IO) {
        if (!isConfigValid()) {
            return@withContext Result.failure(Exception("Konfigurasi server Turso belum diatur di local.properties"))
        }
        try {
            val url = URL("$TURSO_HTTP_URL/v2/pipeline")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("X-App-Key", APP_KEY)
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
            }

            val args = JSONArray().apply {
                put(JSONObject().put("type", "text").put("value", email))
            }
            val stmt = JSONObject().apply {
                put("sql", "SELECT 1 FROM app_users WHERE email = ? LIMIT 1")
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
                val result = JSONObject(responseText)
                    .getJSONArray("results")
                    .getJSONObject(0)
                if (result.optString("type") != "ok") {
                    val message = result.optJSONObject("error")?.optString("message") ?: responseText
                    Result.failure(Exception(message))
                } else {
                    val rows = result
                        .getJSONObject("response")
                        .getJSONObject("result")
                        .getJSONArray("rows")
                    Result.success(rows.length() > 0)
                }
            } else {
                conn.disconnect()
                Result.failure(Exception("Turso HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Daftarkan user baru. Insert-only (`ON CONFLICT(email) DO NOTHING`) supaya
     * register tidak pernah menimpa password_hash akun yang sudah ada.
     * Mengembalikan true bila baris benar-benar terinsert, false bila email sudah terpakai.
     */
    suspend fun pushUserToTurso(
        fullName: String,
        email: String,
        passwordHash: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        if (!isConfigValid()) {
            return@withContext Result.failure(Exception("Konfigurasi server Turso belum diatur di local.properties"))
        }
        try {
            val url = URL("$TURSO_HTTP_URL/v2/pipeline")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("X-App-Key", APP_KEY)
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
                    ON CONFLICT(email) DO NOTHING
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
            if (code in 200..299) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val result = JSONObject(responseText)
                    .getJSONArray("results")
                    .getJSONObject(0)
                if (result.optString("type") != "ok") {
                    val message = result.optJSONObject("error")?.optString("message") ?: "Turso pipeline error"
                    Result.failure(Exception(message))
                } else {
                    val affected = result
                        .getJSONObject("response")
                        .getJSONObject("result")
                        .optInt("affected_row_count", 0)
                    Result.success(affected > 0)
                }
            } else {
                conn.disconnect()
                Result.failure(Exception("Turso HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchUserAuthByEmail(
        email: String
    ): Result<Pair<TursoUserDto, String>?> = withContext(Dispatchers.IO) {
        if (!isConfigValid()) {
            return@withContext Result.failure(Exception("Konfigurasi server Turso belum diatur di local.properties"))
        }
        try {
            val url = URL("$TURSO_HTTP_URL/v2/pipeline")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("X-App-Key", APP_KEY)
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
            }

            val args = JSONArray().apply {
                put(JSONObject().put("type", "text").put("value", email))
            }
            val stmt = JSONObject().apply {
                put(
                    "sql",
                    "SELECT id, full_name, email, device_info, created_at, password_hash FROM app_users WHERE email = ? LIMIT 1"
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
                    val user = TursoUserDto(
                        id = row.getJSONObject(0).optString("value").toIntOrNull() ?: 0,
                        fullName = row.getJSONObject(1).optString("value"),
                        email = row.getJSONObject(2).optString("value"),
                        deviceInfo = row.getJSONObject(3).optString("value", "-"),
                        createdAt = row.getJSONObject(4).optString("value", "")
                    )
                    val storedHash = row.getJSONObject(5).optString("value", "")
                    Result.success(user to storedHash)
                }
            } else {
                conn.disconnect()
                Result.failure(Exception("Turso HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loginUserFromTurso(
        email: String,
        passwordHash: String
    ): Result<TursoUserDto?> = withContext(Dispatchers.IO) {
        if (!isConfigValid()) {
            return@withContext Result.failure(Exception("Konfigurasi server Turso belum diatur di local.properties"))
        }
        try {
            val url = URL("$TURSO_HTTP_URL/v2/pipeline")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("X-App-Key", APP_KEY)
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
        if (!isConfigValid()) {
            return@withContext Result.failure(Exception("Konfigurasi server Turso belum diatur di local.properties"))
        }
        try {
            val url = URL("$TURSO_HTTP_URL/v2/pipeline")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("X-App-Key", APP_KEY)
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

    suspend fun pushIbadahLogsToTurso(logs: List<TursoIbadahLogDto>): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!isConfigValid()) {
                return@withContext Result.failure(Exception("Konfigurasi server Turso belum diatur di local.properties"))
            }
            try {
                val url = URL("$TURSO_HTTP_URL/v2/pipeline")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("X-App-Key", APP_KEY)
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