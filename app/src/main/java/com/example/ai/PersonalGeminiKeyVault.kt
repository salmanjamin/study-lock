package com.example.ai

import android.content.Context
import com.example.auth.ActiveUserSessionStore
import com.example.security.KeystoreCryptoManager

enum class AiApiConnectionStatus {
    NOT_CONFIGURED,
    SAVED_UNVERIFIED,
    CONNECTED,
    INVALID_KEY,
    QUOTA_EXCEEDED,
    RATE_LIMITED,
    NETWORK_ERROR;

    companion object {
        fun fromName(raw: String?): AiApiConnectionStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_CONFIGURED
    }
}

data class PersonalAiConfigSnapshot(
    val isKeyConfigured: Boolean = false,
    val isKeyVerified: Boolean = false,
    val maskedKey: String = "",
    val connectionStatus: AiApiConnectionStatus = AiApiConnectionStatus.NOT_CONFIGURED,
    val lastTestedAtMillis: Long = 0L,
    val isKeystoreEncrypted: Boolean = false,
    val statusDetail: String = ""
) {
    /**
     * AI Restriction Engine stays locked until the user has configured and validated their
     * personal Gemini API key (or has an active non-invalid saved key that passed validation).
     */
    val isAiUnlocked: Boolean
        get() = isKeyConfigured && connectionStatus == AiApiConnectionStatus.CONNECTED
}

/**
 * Per-user Android Keystore AES-256-GCM encrypted vault for personal Gemini API Keys.
 *
 * Security invariants:
 * - Keys are encrypted per user with a unique Android Keystore alias.
 * - Keys are NEVER uploaded to Firebase Firestore or logged to logcat.
 * - Full keys are NEVER returned in UI snapshots; only masked representations are exposed to UI.
 */
class PersonalGeminiKeyVault(
    private val appContext: Context,
    private val userId: String
) {
    private val safeKey = ActiveUserSessionStore.sanitizeUserKey(userId)
    private val prefsName = "studylock_ai_vault_$safeKey"
    private val keystoreAlias = "studylock_gemini_key_$safeKey"

    private val prefs by lazy {
        appContext.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    }

    fun getSnapshot(): PersonalAiConfigSnapshot {
        val rawStored = prefs.getString(KEY_ENCRYPTED_API_KEY, null)
        val decrypted = KeystoreCryptoManager.decryptForAlias(keystoreAlias, rawStored)
        val configured = !decrypted.isNullOrBlank()
        val storedStatus = AiApiConnectionStatus.fromName(prefs.getString(KEY_STATUS, null))
        val effectiveStatus = if (!configured) AiApiConnectionStatus.NOT_CONFIGURED else storedStatus
        return PersonalAiConfigSnapshot(
            isKeyConfigured = configured,
            isKeyVerified = configured && effectiveStatus == AiApiConnectionStatus.CONNECTED,
            maskedKey = if (configured) maskApiKey(decrypted.orEmpty()) else "",
            connectionStatus = effectiveStatus,
            lastTestedAtMillis = prefs.getLong(KEY_LAST_TESTED_MILLIS, 0L),
            isKeystoreEncrypted = KeystoreCryptoManager.isEncryptedPayload(rawStored),
            statusDetail = prefs.getString(KEY_STATUS_DETAIL, "").orEmpty()
        )
    }

    fun getDecryptedApiKey(): String? {
        val rawStored = prefs.getString(KEY_ENCRYPTED_API_KEY, null) ?: return null
        return KeystoreCryptoManager.decryptForAlias(keystoreAlias, rawStored)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    fun saveApiKey(
        rawKey: String,
        status: AiApiConnectionStatus = AiApiConnectionStatus.SAVED_UNVERIFIED,
        statusDetail: String = ""
    ) {
        val clean = rawKey.trim()
        require(clean.isNotEmpty()) { "API key must not be empty" }
        val encrypted = KeystoreCryptoManager.encryptForAlias(keystoreAlias, clean)
        prefs.edit()
            .putString(KEY_ENCRYPTED_API_KEY, encrypted)
            .putString(KEY_STATUS, status.name)
            .putString(KEY_STATUS_DETAIL, statusDetail)
            .putLong(KEY_LAST_TESTED_MILLIS, if (status == AiApiConnectionStatus.SAVED_UNVERIFIED) 0L else System.currentTimeMillis())
            .apply()
    }

    fun updateConnectionStatus(status: AiApiConnectionStatus, statusDetail: String = "") {
        prefs.edit()
            .putString(KEY_STATUS, status.name)
            .putString(KEY_STATUS_DETAIL, statusDetail)
            .putLong(KEY_LAST_TESTED_MILLIS, System.currentTimeMillis())
            .apply()
    }

    fun removeApiKey() {
        prefs.edit().clear().apply()
        KeystoreCryptoManager.deleteKeyAlias(keystoreAlias)
    }

    companion object {
        private const val KEY_ENCRYPTED_API_KEY = "enc_gemini_api_key"
        private const val KEY_STATUS = "connection_status"
        private const val KEY_STATUS_DETAIL = "status_detail"
        private const val KEY_LAST_TESTED_MILLIS = "last_tested_millis"

        fun isPlausibleKeyFormat(rawKey: String): Boolean {
            val trimmed = rawKey.trim()
            if (trimmed.length !in 20..128) return false
            if (trimmed.any { it.isWhitespace() }) return false
            return trimmed.all { it.isLetterOrDigit() || it == '_' || it == '-' }
        }

        fun maskApiKey(rawKey: String): String {
            val trimmed = rawKey.trim()
            if (trimmed.length <= 8) return "••••••••"
            val prefix = trimmed.take(4)
            val suffix = trimmed.takeLast(4)
            return "$prefix••••••••••$suffix"
        }
    }
}
