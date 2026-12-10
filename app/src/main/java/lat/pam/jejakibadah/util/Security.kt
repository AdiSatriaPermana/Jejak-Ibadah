package lat.pam.jejakibadah.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object Security {

    const val ALGORITHM = "PBKDF2WithHmacSHA256"

    /**
     * Naik dari 120_000 (fix keamanan S6, rekomendasi OWASP untuk PBKDF2-HMAC-SHA256).
     * Hash lama tetap valid — iterasi ikut tersimpan di string hash — dan otomatis
     * di-hash ulang saat login sukses (lihat [needsIterationUpgrade]).
     */
    const val ITERATIONS = 600_000
    const val SALT_BYTES = 16
    private const val KEY_LENGTH = 256
    private const val PREFIX = "pbkdf2"

    /** Salt acak yang aman untuk satu pengguna. */
    fun generateSalt(): ByteArray {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        return salt
    }

    /**
     * Hash password dengan salt → string siap simpan.
     * Format: "pbkdf2$iterations$base64salt$base64hash"
     */
    fun hashPassword(password: String, salt: ByteArray = generateSalt()): String {
        val hash = pbkdf2(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        val encoder = Base64.getEncoder()
        return "$PREFIX$$ITERATIONS$${encoder.encodeToString(salt)}$${encoder.encodeToString(hash)}"
    }

    /** Verifikasi password pengguna terhadap hash tersimpan (timing-safe). */
    fun verifyPassword(password: String, stored: String): Boolean {
        if (!stored.startsWith("$PREFIX$")) {
            return verifyLegacySha256(password, stored)
        }
        val parts = stored.split("$")
        if (parts.size != 4) return false

        val iterations = parts[1].toIntOrNull() ?: return false
        val salt = try {
            Base64.getDecoder().decode(parts[2])
        } catch (_: IllegalArgumentException) {
            return false
        }
        val expectedHash = try {
            Base64.getDecoder().decode(parts[3])
        } catch (_: IllegalArgumentException) {
            return false
        }

        val actualHash = pbkdf2(password.toCharArray(), salt, iterations, expectedHash.size * 8)
        return MessageDigest.isEqual(expectedHash, actualHash)
    }

    /** Kompatibilitas mundur untuk akun lama (SHA-256 polos tanpa salt). */
    fun verifyLegacySha256(password: String, storedHash: String): Boolean {
        val bytes = MessageDigest.getInstance("SHA-256").digest(password.toByteArray())
        val computedHex = bytes.joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(
            computedHex.toByteArray(Charsets.UTF_8),
            storedHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun isLegacyHash(storedHash: String): Boolean = !storedHash.startsWith("$PREFIX$")

    /**
     * True bila hash PBKDF2 tersimpan memakai iterasi lebih rendah dari standar
     * sekarang [ITERATIONS] → perlu di-hash ulang otomatis saat login sukses (S6).
     */
    fun needsIterationUpgrade(storedHash: String): Boolean {
        if (!storedHash.startsWith("$PREFIX$")) return false
        val parts = storedHash.split("$")
        if (parts.size != 4) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        return iterations < ITERATIONS
    }

    /**
     * Hitung kandidat hash dari [password] memakai salt & iterasi milik [stored]
     * (fix keamanan S3). String hasilnya identik dengan hash tersimpan di server
     * HANYA JIKA password benar. Kandidat ini lalu dibandingkan OLEH SERVER
     * (TursoClient.loginUserFromTurso → WHERE email = ? AND password_hash = ?),
     * sehingga mem-bypass verifikasi di client tidak lagi cukup untuk masuk akun.
     * Return null bila format [stored] tidak dikenal.
     */
    fun computeCandidateHash(password: String, stored: String): String? {
        if (!stored.startsWith("$PREFIX$")) {
            // Legacy SHA-256 polos tanpa salt — hex seperti format tersimpan
            val bytes = MessageDigest.getInstance("SHA-256").digest(password.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }
        val parts = stored.split("$")
        if (parts.size != 4) return null
        val iterations = parts[1].toIntOrNull() ?: return null
        val salt = try {
            Base64.getDecoder().decode(parts[2])
        } catch (_: IllegalArgumentException) {
            return null
        }
        val expectedHash = try {
            Base64.getDecoder().decode(parts[3])
        } catch (_: IllegalArgumentException) {
            return null
        }
        val actualHash = pbkdf2(password.toCharArray(), salt, iterations, expectedHash.size * 8)
        val encoder = Base64.getEncoder()
        return "$PREFIX$$iterations$${encoder.encodeToString(salt)}$${encoder.encodeToString(actualHash)}"
    }

    private fun pbkdf2(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        keyLength: Int
    ): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, keyLength)
        return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
    }
}