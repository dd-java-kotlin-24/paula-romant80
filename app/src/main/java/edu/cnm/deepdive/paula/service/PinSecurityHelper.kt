package edu.cnm.deepdive.paula.service

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Helper for securely hashing and verifying PIN codes.
 *
 * Modern hashes use PBKDF2WithHmacSHA256 with a 16‑byte random salt, 65 536 iterations,
 * and a 256‑bit derived key, stored as `<saltHex>:<hashHex>`. Legacy hashes are unsalted
 * SHA‑256 hex strings.
 */
object PinSecurityHelper {

    private const val ITERATIONS = 65536
    private const val KEY_LENGTH = 256 // bits
    private const val SALT_LENGTH = 16 // bytes
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    private val random = SecureRandom()

    /**
     * Returns a salted PBKDF2 hash of the supplied PIN in the form `<saltHex>:<hashHex>`.
     */
    fun hashPin(pin: String): String {
        val salt = ByteArray(SALT_LENGTH).also { random.nextBytes(it) }
        val hash = pbkdf2(pin, salt)
        return "${toHex(salt)}:${toHex(hash)}"
    }

    /**
     * Verifies a PIN against a stored hash. Returns false if [storedHash] is null,
     * blank, or the verification fails.
     *
     * The stored hash may be either the modern `<saltHex>:<hashHex>` format or a legacy
     * unsalted SHA‑256 hex string.
     */
    fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return false
        return if (storedHash.contains(':')) {
            val parts = storedHash.split(':')
            if (parts.size != 2) return false
            val salt = fromHex(parts[0])
            val expected = fromHex(parts[1])
            val actual = pbkdf2(pin, salt)
            MessageDigest.isEqual(actual, expected)
        } else {
            // Legacy unsalted SHA‑256
            val digest = MessageDigest.getInstance("SHA-256")
            val expected = fromHex(storedHash)
            val actual = digest.digest(pin.toByteArray(Charsets.UTF_8))
            MessageDigest.isEqual(actual, expected)
        }
    }

    /**
     * Returns true if the stored hash is in the legacy unsalted format and therefore
     * should be upgraded to the salted PBKDF2 format.
     */
    fun needsUpgrade(storedHash: String?): Boolean =
        !storedHash.isNullOrBlank() && !storedHash.contains(':')

    private fun pbkdf2(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        val factory = SecretKeyFactory.getInstance(ALGORITHM)
        return factory.generateSecret(spec).encoded
    }

    private fun toHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }

    private fun fromHex(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Invalid hex string." }
        val result = ByteArray(hex.length / 2)
        var i = 0
        while (i < hex.length) {
            val hi = hexDigit(hex[i])
            val lo = hexDigit(hex[i + 1])
            result[i / 2] = ((hi shl 4) + lo).toByte()
            i += 2
        }
        return result
    }

    private fun hexDigit(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> throw IllegalArgumentException("Invalid hex character: $c")
    }
}