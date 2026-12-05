package lat.pam.jejakibadah

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import lat.pam.jejakibadah.data.local.TursoClient
import lat.pam.jejakibadah.data.local.TursoUserDto
import java.security.MessageDigest

data class AuthUiState(
    val isLoading: Boolean = false,
    val currentUser: TursoUserDto? = null,
    val isGuestOffline: Boolean = false,
    val errorMessage: String? = null
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    // Fase 9 — Orang 2: sesi login pindah dari SharedPreferences
    // ("jejak_ibadah_session") ke DataStore milik UserPreferencesRepository.
    private val preferences = (application as JejakIbadahApplication).preferences

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        // Pulihkan sesi tersimpan saat aplikasi dibuka (dulu sinkron dari
        // SharedPreferences; kini async — ditunggu di dalam viewModelScope).
        viewModelScope.launch {
            val masuk = preferences.isLoggedIn.first()
            val savedEmail = preferences.userEmail.first()
            val savedName = preferences.userName.first()
            if (masuk && savedEmail.isNotBlank() && savedName.isNotBlank()) {
                _uiState.value = _uiState.value.copy(
                    currentUser = TursoUserDto(
                        id = 0,
                        fullName = savedName,
                        email = savedEmail,
                        deviceInfo = "Android",
                        createdAt = ""
                    )
                )
            }
        }
    }

    fun register(fullName: String, email: String, password: String) {
        val cleanEmail = email.trim().lowercase()
        val cleanName = fullName.trim()

        if (cleanName.length < 2) {
            _uiState.value = _uiState.value.copy(errorMessage = "Nama lengkap minimal 2 karakter.")
            return
        }
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            _uiState.value = _uiState.value.copy(errorMessage = "Format alamat email tidak valid.")
            return
        }
        if (password.length < 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "Kata sandi minimal 6 karakter.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val hash = hashPassword(password)
            val result = TursoClient.pushUserToTurso(cleanName, cleanEmail, hash)
            result.fold(
                onSuccess = {
                    // Register selalu menyimpan sesi (tanpa opsi "Ingat saya").
                    preferences.setSession(
                        id = 0,
                        email = cleanEmail,
                        name = cleanName,
                        remember = true
                    )
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        currentUser = TursoUserDto(0, cleanName, cleanEmail, "Android", ""),
                        isGuestOffline = false
                    )
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Gagal terhubung ke server Turso: ${e.message}"
                    )
                }
            )
        }
    }

    fun login(email: String, password: String, rememberMe: Boolean) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            _uiState.value = _uiState.value.copy(errorMessage = "Masukkan alamat email yang valid.")
            return
        }
        if (password.length < 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "Kata sandi minimal 6 karakter.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val result = TursoClient.loginUserFromTurso(cleanEmail, hashPassword(password))
            result.fold(
                onSuccess = { user ->
                    if (user != null) {
                        if (rememberMe) {
                            preferences.setSession(
                                id = 0,
                                email = user.email,
                                name = user.fullName,
                                remember = true
                            )
                        } else {
                            // "Ingat saya" matang: sesi TIDAK dipertahankan —
                            // aplikasi berikutnya terbuka sebagai pengguna lokal
                            // (kartu akun kembali menampilkan "Mode Offline Lokal").
                            preferences.clearSession()
                        }
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            currentUser = user,
                            isGuestOffline = false
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = "Email atau kata sandi salah, atau akun belum terdaftar."
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = "Gagal terhubung ke server Turso: ${e.message}"
                    )
                }
            )
        }
    }

    fun resetPassword(email: String, newPassword: String, onSuccess: () -> Unit) {
        val cleanEmail = email.trim().lowercase()
        if (newPassword.length < 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "Kata sandi baru minimal 6 karakter.")
            return
        }
        viewModelScope.launch {
            TursoClient.updatePasswordInTurso(cleanEmail, hashPassword(newPassword)).fold(
                onSuccess = { updated ->
                    if (updated) {
                        _uiState.value = _uiState.value.copy(errorMessage = null)
                        onSuccess()
                    } else {
                        _uiState.value = _uiState.value.copy(errorMessage = "Email tidak ditemukan di server.")
                    }
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(errorMessage = "Gagal reset sandi: ${e.message}")
                }
            )
        }
    }

    fun continueAsOfflineGuest() {
        _uiState.value = _uiState.value.copy(isGuestOffline = true, errorMessage = null)
    }

    fun logout() {
        viewModelScope.launch { preferences.clearSession() }
        _uiState.value = AuthUiState()
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    private fun hashPassword(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}