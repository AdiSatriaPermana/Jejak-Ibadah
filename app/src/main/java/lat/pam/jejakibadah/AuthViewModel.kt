package lat.pam.jejakibadah

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lat.pam.jejakibadah.data.local.TursoClient
import lat.pam.jejakibadah.data.local.TursoUserDto
import lat.pam.jejakibadah.util.Security

data class AuthUiState(
    val isLoading: Boolean = false,
    val currentUser: TursoUserDto? = null,
    val isGuestOffline: Boolean = false,
    val errorMessage: String? = null
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = (application as JejakIbadahApplication).preferences
    private val repository = (application as JejakIbadahApplication).ibadahRepository

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val masuk = preferences.isLoggedIn.first()
            val savedEmail = preferences.userEmail.first()
            val savedName = preferences.userName.first()
            if (masuk && savedEmail.isNotBlank() && savedName.isNotBlank()) {
                // S4: klaim baris tanpa pemilik ('' — backfill migrasi v2→v3) ke
                // sesi ini, supaya data lama tetap terlihat setelah upgrade.
                repository.klaimDataTanpaPemilik(savedEmail)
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

    fun register(fullName: String, email: String, password: String, rememberMe: Boolean = false) {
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
        if (password.length < 8) {
            _uiState.value = _uiState.value.copy(errorMessage = "Kata sandi minimal 8 karakter.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

            // Cek dulu apakah email sudah terdaftar — register tidak boleh
            // menimpa password akun lain (fix keamanan S2).
            val sudahTerdaftar = TursoClient.emailExists(cleanEmail).getOrElse { e ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Gagal terhubung ke server Turso: ${e.message}"
                )
                return@launch
            }
            if (sudahTerdaftar) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Email sudah terdaftar. Gunakan email lain atau masuk ke akun."
                )
                return@launch
            }

            // PBKDF2 600k iterasi di thread IO — terlalu berat untuk UI thread (S6).
            val hash = withContext(Dispatchers.IO) {
                Security.hashPassword(password, Security.generateSalt())
            }
            val result = TursoClient.pushUserToTurso(cleanName, cleanEmail, hash)
            result.fold(
                onSuccess = { inserted ->
                    if (!inserted) {
                        // Email terdaftar di antara cek & insert (race) — tetap tolak.
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = "Email sudah terdaftar. Gunakan email lain atau masuk ke akun."
                        )
                        return@fold
                    }
                    // S4: klaim baris tanpa pemilik ('' — catatan sesi tamu /
                    // backfill upgrade) ke akun baru SEBELUM sesi berganti.
                    repository.klaimDataTanpaPemilik(cleanEmail)
                    if (rememberMe) {
                        preferences.setSession(
                            id = 0,
                            email = cleanEmail,
                            name = cleanName,
                            remember = true
                        )
                    } else {
                        preferences.clearSession()
                    }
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
        // Batas 6 tetap untuk MASUK — akun lama boleh punya sandi 6 karakter.
        // Syarat min 8 hanya untuk sandi BARU (register/reset) — fix keamanan S6.
        if (password.length < 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "Kata sandi minimal 6 karakter.")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)

            // Penalti login gagal (S3): tolak sebelum request bila masih terkunci.
            val terkunci = preferences.loginLockRemainingSeconds()
            if (terkunci > 0) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Terlalu banyak percobaan gagal. Coba lagi dalam $terkunci detik."
                )
                return@launch
            }

            val pesanGagal = "Email atau kata sandi salah, atau akun belum terdaftar."

            val authPair = TursoClient.fetchUserAuthByEmail(cleanEmail).getOrElse { e ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Gagal terhubung ke server Turso: ${e.message}"
                )
                return@launch
            }
            if (authPair == null) {
                catatLoginGagal(cleanEmail, pesanGagal)
                return@launch
            }
            val (user, storedHash) = authPair

            // Kandidat hash dihitung client (salt/iterasi dari server), tetapi
            // PEMBANDINGANNYA di server — fix keamanan S3: mem-bypass verifikasi
            // lokal dengan patch APK tidak lagi cukup untuk masuk ke akun.
            val kandidatHash = withContext(Dispatchers.IO) {
                Security.computeCandidateHash(password, storedHash)
            }
            if (kandidatHash == null) {
                catatLoginGagal(cleanEmail, pesanGagal)
                return@launch
            }

            val serverUser = TursoClient.loginUserFromTurso(cleanEmail, kandidatHash).getOrElse { e ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Gagal terhubung ke server Turso: ${e.message}"
                )
                return@launch
            }
            if (serverUser == null) {
                catatLoginGagal(cleanEmail, pesanGagal)
                return@launch
            }

            // Login SAH dikonfirmasi server — reset penalti gagal (S3).
            preferences.clearLoginFailures()

            // Migrasi hash lama saat login sukses: SHA-256 → PBKDF2,
            // atau PBKDF2 iterasi lama → standar baru 600k (S6).
            if (Security.isLegacyHash(storedHash) || Security.needsIterationUpgrade(storedHash)) {
                val upgradedHash = withContext(Dispatchers.IO) {
                    Security.hashPassword(password, Security.generateSalt())
                }
                TursoClient.updatePasswordInTurso(cleanEmail, upgradedHash)
            }

            // S4: klaim baris tanpa pemilik ('' — backfill upgrade / catatan tamu)
            // ke akun ini SEBELUM sesi berganti, supaya aliran langsung menampilkan.
            repository.klaimDataTanpaPemilik(cleanEmail)

            if (rememberMe) {
                preferences.setSession(
                    id = user.id,
                    email = user.email,
                    name = user.fullName,
                    remember = true
                )
            } else {
                preferences.clearSession()
            }
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                currentUser = user,
                isGuestOffline = false
            )
        }
    }

    /**
     * Catat login gagal ke penalti lokal (S3) lalu tampilkan [pesan] —
     * bila kegagalan mencapai batas, pesan disertai sisa durasi kunci.
     */
    private suspend fun catatLoginGagal(email: String, pesan: String) {
        val sisaKunci = preferences.recordLoginFailure(email)
        _uiState.value = _uiState.value.copy(
            isLoading = false,
            errorMessage = if (sisaKunci > 0) "$pesan Coba lagi dalam $sisaKunci detik." else pesan
        )
    }

    /**
     * Atur ulang kata sandi dengan verifikasi kepemilikan:
     * email harus cocok dengan sesi yang sedang masuk di perangkat ini,
     * dan kata sandi lama harus benar (diverifikasi ke server) sebelum update.
     */
    fun resetPassword(
        email: String,
        newPassword: String,
        currentPassword: String,
        onSuccess: () -> Unit
    ) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            _uiState.value = _uiState.value.copy(errorMessage = "Masukkan alamat email yang valid.")
            return
        }
        if (newPassword.length < 8) {
            _uiState.value = _uiState.value.copy(errorMessage = "Kata sandi baru minimal 8 karakter.")
            return
        }
        if (currentPassword.isEmpty()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Kata sandi lama wajib diisi.")
            return
        }
        viewModelScope.launch {
            // Bukti kepemilikan #1: email harus sama dengan sesi aktif di perangkat ini.
            val sessionEmail = preferences.userEmail.first().trim().lowercase()
            val activeEmail = _uiState.value.currentUser?.email?.trim()?.lowercase()
            if (cleanEmail != sessionEmail && cleanEmail != activeEmail) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Reset kata sandi hanya bisa dilakukan dari akun yang sedang masuk di perangkat ini."
                )
                return@launch
            }

            // Bukti kepemilikan #2: verifikasi kata sandi lama ke server.
            val authResult = TursoClient.fetchUserAuthByEmail(cleanEmail)
            authResult.fold(
                onSuccess = { authPair ->
                    when {
                        authPair == null -> _uiState.value = _uiState.value.copy(
                            errorMessage = "Email tidak ditemukan di server."
                        )
                        // Verifikasi PBKDF2 di thread IO — 600k iterasi terlalu berat untuk UI (S6).
                        !withContext(Dispatchers.IO) {
                            Security.verifyPassword(currentPassword, authPair.second)
                        } ->
                            _uiState.value = _uiState.value.copy(
                                errorMessage = "Kata sandi lama salah."
                            )
                        else -> {
                            val newHash = withContext(Dispatchers.IO) {
                                Security.hashPassword(newPassword, Security.generateSalt())
                            }
                            TursoClient.updatePasswordInTurso(cleanEmail, newHash).fold(
                                onSuccess = { updated ->
                                    if (updated) {
                                        _uiState.value = _uiState.value.copy(errorMessage = null)
                                        onSuccess()
                                    } else {
                                        _uiState.value = _uiState.value.copy(
                                            errorMessage = "Email tidak ditemukan di server."
                                        )
                                    }
                                },
                                onFailure = { e ->
                                    _uiState.value = _uiState.value.copy(
                                        errorMessage = "Gagal reset sandi: ${e.message}"
                                    )
                                }
                            )
                        }
                    }
                },
                onFailure = { e ->
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Gagal reset sandi: ${e.message}"
                    )
                }
            )
        }
    }

    fun continueAsOfflineGuest() {
        _uiState.value = _uiState.value.copy(isGuestOffline = true, errorMessage = null)
    }

    fun logout() {
        // S4: data lokal TIDAK dihapus — sudah dipisah per akun (kolom userEmail),
        // akun berikutnya tidak bisa melihatnya, dan data akun ini tetap utuh
        // saat pemiliknya login lagi.
        viewModelScope.launch { preferences.clearSession() }
        _uiState.value = AuthUiState()
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }
}