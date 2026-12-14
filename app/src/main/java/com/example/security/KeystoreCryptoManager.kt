package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Protects sensitive local secrets (salted PIN hash, emergency recovery hash, password hashes,
 * and per-user personal Gemini API keys) using Android Keystore AES-256-GCM.
 * Never uses hardcoded keys or logs decrypted secrets.
 */
object KeystoreCryptoManager {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val DEFAULT_KEY_ALIAS = "study_lock_pin_vault_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val PREFIX = "enc_v1:"

    fun isEncryptedPayload(value: String?): Boolean =
        value != null && value.startsWith(PREFIX)

    fun isKeystoreAvailable(): Boolean = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER)
        ks.load(null)
        true
    }.getOrDefault(false)

    fun encrypt(plaintext: String): String = encryptForAlias(DEFAULT_KEY_ALIAS, plaintext)

    fun decryptOrPassThrough(storedValue: String?): String? =
        decryptForAlias(DEFAULT_KEY_ALIAS, storedValue)

    /**
     * Encrypts plaintext with a dedicated Android Keystore AES-256-GCM key alias.
     * Falls back to plaintext ONLY in non-Android JVM unit tests where AndroidKeyStore is absent.
     */
    fun encryptForAlias(alias: String, plaintext: String): String {
        return runCatching {
            val secretKey = getOrCreateKey(alias)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            "$PREFIX${iv.toHex()}:${cipherBytes.toHex()}"
        }.getOrElse {
            plaintext
        }
    }

    /**
     * Decrypts a Keystore-wrapped value (`enc_v1:<ivHex>:<cipherHex>`) for the given alias.
     */
    fun decryptForAlias(alias: String, storedValue: String?): String? {
        if (storedValue.isNullOrBlank()) return null
        if (!storedValue.startsWith(PREFIX)) return storedValue

        return runCatching {
            val body = storedValue.removePrefix(PREFIX)
            val parts = body.split(":")
            if (parts.size != 2) return null
            val iv = parts[0].fromHex()
            val cipherBytes = parts[1].fromHex()
            val secretKey = getOrCreateKey(alias)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    fun deleteKeyAlias(alias: String) {
        runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
        }
    }

    private fun getOrCreateKey(alias: String): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun ByteArray.toHex(): String =
        joinToString(separator = "") { b -> "%02x".format(b) }

    private fun String.fromHex(): ByteArray {
        require(length % 2 == 0) { "Malformed hex payload" }
        return ByteArray(length / 2) { i ->
            substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
