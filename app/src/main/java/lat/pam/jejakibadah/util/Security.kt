package lat.pam.jejakibadah.util

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * KERANGKA — Pengamanan kredensial pengguna (PDF modul 1 + audit keamanan).
 *
 * Pemilik tugas: Orang 4 (feat/autentikasi-keamanan-nav).
 *
 * MASALAH SAAT INI (AuthViewModel.kt L170-173):
 *   Password di-hash dengan SHA-256 TANPA salt → rentan rainbow table & brute force,
 *   dan hash-nya dikirim ke Turso untuk dibandingkan di sisi server.
 *
 * Target: hash bersalt per pengguna (mis. PBKDF2WithHmacSHA256 atau SHA-256 + salt unik),
 * format "pbkdf2$iterations$base64salt$base64hash", disimpan di app_users.password_hash.
 * PENTING: setelah metode hash berubah, akun lama yang hash-nya lama harus tetap bisa
 * diverifikasi atau dimigrasikan (diskusikan di TASKS.md).
 */
object Security {

    const val ALGORITHM = "PBKDF2WithHmacSHA256"
    const val ITERATIONS = 120_000
    const val SALT_BYTES = 16

    /** Salt acak yang aman untuk satu pengguna. */
    fun generateSalt(): ByteArray {
        TODO("Orang 4: SecureRandom().generateSeed / nextBytes(SALT_BYTES)")
    }

    /**
     * Hash password dengan salt → string siap simpan.
     * @param salt salt milik pengguna (hasil generateSalt, di-encode base64).
     */
    fun hashPassword(password: String, salt: ByteArray): String {
        TODO("Orang 4: PBKDF2WithHmacSHA256 dengan ITERATIONS, kembalikan format pbkdf2<iter><salt><hash> (pisahkan dengan tanda dolar)")
    }

    /** Verifikasi password pengguna terhadap hash tersimpan (timing-safe). */
    fun verifyPassword(password: String, stored: String): Boolean {
        TODO("Orang 4: parse format hash, hitung ulang, bandingkan MessageDigest.isEqual")
    }

    /** Kompatibilitas mundur untuk akun lama (SHA-256 polos tanpa salt) — hanya bila masih diperlukan. */
    fun verifyLegacySha256(password: String, storedHash: String): Boolean {
        TODO("Orang 4: SHA-256 polos seperti AuthViewModel L170-173, untuk transisi")
    }
}
