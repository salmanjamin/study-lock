package com.example.auth

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic password hashing & validation helper using PBKDF2WithHmacSHA256.
 * Never stores or logs plain-text passwords.
 */
object PasswordSecurityHelper {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val secureRandom = SecureRandom()

    fun normalizeEmail(email: String): String = email.trim().lowercase()

    fun isValidEmail(email: String): Boolean = EMAIL_REGEX.matches(normalizeEmail(email))

    fun isValidFullName(fullName: String): Boolean = fullName.trim().length in 2..100

    fun isStrongPassword(password: String): Boolean {
        if (password.length < 8 || password.length > 128) return false
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        return hasLetter && hasDigit
    }

    fun generateSaltHex(): String {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        return salt.toHexString()
    }

    fun hashPassword(password: String, saltHex: String): String {
        val saltBytes = saltHex.hexToBytes()
        val spec = PBEKeySpec(password.toCharArray(), saltBytes, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded.toHexString()
        } finally {
            spec.clearPassword()
        }
    }

    fun verifyPassword(password: String, expectedHashHex: String?, saltHex: String?): Boolean {
        if (expectedHashHex.isNullOrBlank() || saltHex.isNullOrBlank()) return false
        val actual = runCatching { hashPassword(password, saltHex).hexToBytes() }.getOrNull() ?: return false
        val expected = runCatching { expectedHashHex.hexToBytes() }.getOrNull() ?: return false
        return MessageDigest.isEqual(actual, expected)
    }

    fun generateRecoveryCode(): String {
        val chars = CharArray(8) { RECOVERY_ALPHABET[secureRandom.nextInt(RECOVERY_ALPHABET.length)] }
        return "${String(chars, 0, 4)}-${String(chars, 4, 4)}"
    }

    fun normalizeRecoveryCode(raw: String): String =
        raw.trim().replace("-", "").replace(" ", "").uppercase()

    private fun ByteArray.toHexString(): String =
        joinToString(separator = "") { b -> "%02x".format(b) }

    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0) { "Invalid hex string" }
        return ByteArray(length / 2) { i ->
            substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
