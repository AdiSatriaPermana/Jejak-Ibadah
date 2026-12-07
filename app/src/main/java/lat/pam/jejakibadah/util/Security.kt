package lat.pam.jejakibadah.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object Security {

    const val ALGORITHM = "PBKDF2WithHmacSHA256"
    const val ITERATIONS = 120_000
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