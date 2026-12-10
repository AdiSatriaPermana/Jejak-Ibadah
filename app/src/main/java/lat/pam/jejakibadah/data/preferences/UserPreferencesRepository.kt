package lat.pam.jejakibadah.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userDataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

/**
 * KERANGKA — Jetpack DataStore sebagai sumber preferensi & sesi aplikasi (PDF modul 1 & 6).
 *
 * Pemilik tugas: Orang 2 (feat/backend-streak-persistensi).
 * Menggantikan SharedPreferences pada AuthViewModel.kt (L23) dan state
 * rememberSaveable pada MainActivity.kt (themeMode, currentTab, isOnboardingCompleted).
 */
class UserPreferencesRepository(private val context: Context) {

    object Keys {
        // --- Sesi autentikasi ---
        val USER_ID = intPreferencesKey("user_id")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_NAME = stringPreferencesKey("user_name")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val REMEMBER_ME = booleanPreferencesKey("remember_me")

        // --- Penalti login gagal (fix keamanan S3 — anti-bruteforce lokal) ---
        val FAILED_LOGIN_EMAIL = stringPreferencesKey("failed_login_email")            // email streak gagal
        val FAILED_LOGIN_COUNT = intPreferencesKey("failed_login_count")               // gagal berturut utk email tsb
        val FAILED_LOGIN_LOCKED_UNTIL = longPreferencesKey("failed_login_locked_until") // epoch ms; 0 = bebas

        // --- Tampilan & pengaturan ---
        val THEME_MODE = stringPreferencesKey("theme_mode")             // "LIGHT" | "DARK" | "SYSTEM"
        val CURRENT_TAB = intPreferencesKey("current_tab")              // tab bawaan saat dibuka
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val INTRO_DONE = booleanPreferencesKey("intro_done")            // intro (welcome/fitur/izin) pernah selesai

        // --- Kalender Hijriah ---
        val HIJRI_CORRECTION = intPreferencesKey("hijri_correction")    // -1 | 0 | +1 hari

        // --- Lokasi & jadwal salat (dipakai Orang 1 — jadwal salat/azan/GPS) ---
        val KOTA = stringPreferencesKey("kota")                         // nama kota tampilan
        val LATITUDE = stringPreferencesKey("latitude")                 // String agar presisi penuh
        val LONGITUDE = stringPreferencesKey("longitude")
        val METODE = intPreferencesKey("metode")                        // index metode perhitungan salat
        val IHYATI_MENIT = intPreferencesKey("ihyati_menit")            // koreksi ihtiyati, menit
        val MODE_AZAN = stringPreferencesKey("mode_azan")               // "ON" | "OFF" | "VIBRATE"
        val PENGINGAT_PUASA = booleanPreferencesKey("pengingat_puasa")  // pengingat puasa sunnah
    }

    // --- Aliran data reaktif ---
    val isLoggedIn: Flow<Boolean> = context.userDataStore.data.map { it[Keys.IS_LOGGED_IN] ?: false }
    val userEmail: Flow<String> = context.userDataStore.data.map { it[Keys.USER_EMAIL] ?: "" }
    val userName: Flow<String> = context.userDataStore.data.map { it[Keys.USER_NAME] ?: "" }
    val rememberMe: Flow<Boolean> = context.userDataStore.data.map { it[Keys.REMEMBER_ME] ?: false }
    val themeMode: Flow<String> = context.userDataStore.data.map { it[Keys.THEME_MODE] ?: "SYSTEM" }
    val currentTab: Flow<Int> = context.userDataStore.data.map { it[Keys.CURRENT_TAB] ?: 0 }
    val onboardingDone: Flow<Boolean> = context.userDataStore.data.map { it[Keys.ONBOARDING_DONE] ?: false }
    val introDone: Flow<Boolean> = context.userDataStore.data.map { it[Keys.INTRO_DONE] ?: false }
    val hijriCorrection: Flow<Int> = context.userDataStore.data.map { it[Keys.HIJRI_CORRECTION] ?: 0 }

    // --- Lokasi & jadwal salat (Orang 1) ---
    val kota: Flow<String> = context.userDataStore.data.map { it[Keys.KOTA] ?: "" }
    val latitude: Flow<String> = context.userDataStore.data.map { it[Keys.LATITUDE] ?: "" }
    val longitude: Flow<String> = context.userDataStore.data.map { it[Keys.LONGITUDE] ?: "" }
    val metode: Flow<Int> = context.userDataStore.data.map { it[Keys.METODE] ?: 0 }
    val ihYatiMenit: Flow<Int> = context.userDataStore.data.map { it[Keys.IHYATI_MENIT] ?: 0 }
    val modeAzan: Flow<String> = context.userDataStore.data.map { it[Keys.MODE_AZAN] ?: "ON" }
    val pengingatPuasa: Flow<Boolean> = context.userDataStore.data.map { it[Keys.PENGINGAT_PUASA] ?: false }

    // --- Penulisan ---
    suspend fun setSession(id: Int, email: String, name: String, remember: Boolean) {
        context.userDataStore.edit { prefs ->
            prefs[Keys.USER_ID] = id
            prefs[Keys.USER_EMAIL] = email
            prefs[Keys.USER_NAME] = name
            prefs[Keys.IS_LOGGED_IN] = true
            prefs[Keys.REMEMBER_ME] = remember
        }
    }

    suspend fun clearSession() {
        context.userDataStore.edit { prefs ->
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_EMAIL)
            prefs.remove(Keys.USER_NAME)
            prefs[Keys.IS_LOGGED_IN] = false
            prefs[Keys.REMEMBER_ME] = false
        }
    }

    // --- Penalti login gagal (fix keamanan S3 — anti-bruteforce lokal) ---

    /** Sisa durasi kunci login dalam detik; 0 bila tidak terkunci. */
    suspend fun loginLockRemainingSeconds(): Long {
        val lockedUntil = context.userDataStore.data.first()[Keys.FAILED_LOGIN_LOCKED_UNTIL] ?: 0L
        val sisaMs = lockedUntil - System.currentTimeMillis()
        return if (sisaMs > 0) (sisaMs + 999) / 1000 else 0
    }

    /**
     * Catat satu login gagal untuk [email] (streak per email).
     * Setelah 5 gagal berturut, kunci login sementara — berlaku untuk SEMUA email
     * selama durasinya (anti-rotate) — durasi menggandakan tiap kegagalan:
     * 30s → 60s → 120s → 240s → 480s, maks 15 menit.
     * Return sisa kunci dalam detik (0 bila tidak terkunci).
     */
    suspend fun recordLoginFailure(email: String): Long {
        var sisaDetik = 0L
        context.userDataStore.edit { prefs ->
            val emailSebelum = prefs[Keys.FAILED_LOGIN_EMAIL] ?: ""
            val count = if (emailSebelum == email) (prefs[Keys.FAILED_LOGIN_COUNT] ?: 0) + 1 else 1
            prefs[Keys.FAILED_LOGIN_EMAIL] = email
            prefs[Keys.FAILED_LOGIN_COUNT] = count

            if (count >= 5) {
                val durasiDetik = if (count >= 10) 900L else 30L shl (count - 5)
                val until = System.currentTimeMillis() + durasiDetik * 1000
                if (until > (prefs[Keys.FAILED_LOGIN_LOCKED_UNTIL] ?: 0L)) {
                    prefs[Keys.FAILED_LOGIN_LOCKED_UNTIL] = until
                }
            }
            val sisaMs = (prefs[Keys.FAILED_LOGIN_LOCKED_UNTIL] ?: 0L) - System.currentTimeMillis()
            sisaDetik = if (sisaMs > 0) (sisaMs + 999) / 1000 else 0
        }
        return sisaDetik
    }

    /** Hapus streak & kunci login — dipanggil saat login berhasil. */
    suspend fun clearLoginFailures() {
        context.userDataStore.edit { prefs ->
            prefs.remove(Keys.FAILED_LOGIN_EMAIL)
            prefs.remove(Keys.FAILED_LOGIN_COUNT)
            prefs[Keys.FAILED_LOGIN_LOCKED_UNTIL] = 0L
        }
    }

    suspend fun setThemeMode(mode: String) {
        context.userDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setHijriCorrection(days: Int) {
        context.userDataStore.edit { it[Keys.HIJRI_CORRECTION] = days.coerceIn(-1, 1) }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.userDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setIntroDone(done: Boolean) {
        context.userDataStore.edit { it[Keys.INTRO_DONE] = done }
    }

    suspend fun setCurrentTab(tab: Int) {
        context.userDataStore.edit { it[Keys.CURRENT_TAB] = tab }
    }

    // --- Lokasi & jadwal salat (Orang 1) ---
    suspend fun setLokasi(kota: String, latitude: String, longitude: String) {
        context.userDataStore.edit {
            it[Keys.KOTA] = kota
            it[Keys.LATITUDE] = latitude
            it[Keys.LONGITUDE] = longitude
        }
    }

    suspend fun setMetode(metode: Int) {
        context.userDataStore.edit { it[Keys.METODE] = metode }
    }

    suspend fun setIHYatiMenit(menit: Int) {
        context.userDataStore.edit { it[Keys.IHYATI_MENIT] = menit.coerceIn(-30, 30) }
    }

    suspend fun setModeAzan(mode: String) {
        context.userDataStore.edit { it[Keys.MODE_AZAN] = mode }
    }

    suspend fun setPengingatPuasa(enabled: Boolean) {
        context.userDataStore.edit { it[Keys.PENGINGAT_PUASA] = enabled }
    }

    // Fase 8–9 (Orang 2) SELESAI: tema → SettingsScreen/MainActivity,
    // sesi → AuthViewModel & kartu akun SettingsScreen, tab & onboarding → MainActivity.
}
