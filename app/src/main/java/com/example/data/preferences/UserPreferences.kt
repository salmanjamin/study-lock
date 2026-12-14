package com.example.data.preferences

import java.security.MessageDigest
import java.security.SecureRandom

enum class AppLanguage(val code: String) {
    EN("en"),
    BN("bn");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: EN
    }
}

data class PersistedFocusSession(
    val presetKey: String = "pomodoro_25",
    val totalSeconds: Int = 25 * 60,
    val startedAtMillis: Long = 0L,
    val endAtMillis: Long = 0L,
    val strictLockEnabled: Boolean = false
) {
    fun isActiveAt(nowMillis: Long = System.currentTimeMillis()): Boolean =
        endAtMillis > nowMillis && totalSeconds > 0

    fun remainingSecondsAt(nowMillis: Long = System.currentTimeMillis()): Int =
        ((endAtMillis - nowMillis) / 1_000L).toInt().coerceAtLeast(0)
}

data class ActiveAppRegainPass(
    val packageName: String,
    val appLabel: String,
    val grantedMinutes: Int,
    val startedAtMillis: Long,
    val expiresAtMillis: Long
) {
    fun isActiveAt(nowMillis: Long = System.currentTimeMillis()): Boolean =
        packageName.isNotBlank() && expiresAtMillis > nowMillis

    fun remainingSecondsAt(nowMillis: Long = System.currentTimeMillis()): Int =
        ((expiresAtMillis - nowMillis) / 1_000L).toInt().coerceAtLeast(0)
}

object TimeRegainCalculator {
    const val FOCUS_MINUTES_PER_REGAIN_MINUTE = 5
    const val MAX_BANK_MINUTES = 180

    fun earnedRegainMinutesForFocus(completedFocusMinutes: Int): Int {
        if (completedFocusMinutes <= 0) return 0
        return (completedFocusMinutes / FOCUS_MINUTES_PER_REGAIN_MINUTE).coerceAtLeast(1)
    }

    fun clampBankMinutes(minutes: Int): Int = minutes.coerceIn(0, MAX_BANK_MINUTES)

    fun unusedWholeMinutes(pass: ActiveAppRegainPass, nowMillis: Long = System.currentTimeMillis()): Int {
        val remainingSecs = pass.remainingSecondsAt(nowMillis)
        return (remainingSecs / 60).coerceAtLeast(0)
    }
}

data class ContentProtectionSettings(
    val safeBrowsingEnabled: Boolean = true,
    val dailyVideoLimitEnabled: Boolean = false,
    val dailyVideoLimitMinutes: Int = 60,
    val continuousVideoLimitEnabled: Boolean = false,
    val continuousVideoLimitMinutes: Int = 20,
    val socialMediaLimitEnabled: Boolean = false,
    val socialMediaLimitMinutes: Int = 45,
    val videoTimeWarningsEnabled: Boolean = true,
    val videoWarningThresholdPercent: Int = 80,
    val educationalExceptionsEnabled: Boolean = true
)

data class UserPreferences(
    val language: AppLanguage = AppLanguage.EN,
    val darkMode: Boolean = false,
    val strictModeActive: Boolean = false,
    val strictModeEndMillis: Long = 0L,
    val isPinEnabled: Boolean = false,
    val isPinKeystoreProtected: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val hasRecoveryCode: Boolean = false,
    val recoveryCodeHash: String? = null,
    val recoveryCodeSalt: String? = null,
    val activeFocusSession: PersistedFocusSession? = null,
    val vpnDesiredActive: Boolean = false,
    val lastKnownAccessibilityEnabled: Boolean = false,
    val lastKnownUsageAccessGranted: Boolean = false,
    val lastKnownVpnActive: Boolean = false,
    val uninstallRestrictionEnabled: Boolean = false,
    val timeRegainBankMinutes: Int = 0,
    val activeRegainPass: ActiveAppRegainPass? = null,
    val dailyFocusGoalMinutes: Int = 60,
    val contentProtection: ContentProtectionSettings = ContentProtectionSettings()
)

object PinSecurityHelper {
    private val secureRandom = SecureRandom()
    private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytes.toHexString()
    }

    fun hashSecret(secret: String, saltHex: String): String {
        val saltBytes = saltHex.hexToBytes()
        val digest = MessageDigest.getInstance("SHA-256")
        var current = digest.digest(saltBytes + secret.toByteArray(Charsets.UTF_8))
        repeat(10_000) {
            digest.reset()
            digest.update(saltBytes)
            current = digest.digest(current)
        }
        return current.toHexString()
    }

    fun verifySecret(input: String, expectedHash: String?, saltHex: String?): Boolean {
        if (expectedHash.isNullOrBlank() || saltHex.isNullOrBlank()) return false
        val actualBytes = runCatching { hashSecret(input, saltHex).hexToBytes() }.getOrNull() ?: return false
        val expectedBytes = runCatching { expectedHash.hexToBytes() }.getOrNull() ?: return false
        return MessageDigest.isEqual(actualBytes, expectedBytes)
    }

    fun generateRecoveryCode(): String {
        val chars = CharArray(8) {
            RECOVERY_ALPHABET[secureRandom.nextInt(RECOVERY_ALPHABET.length)]
        }
        return "${String(chars, 0, 4)}-${String(chars, 4, 4)}"
    }

    private fun ByteArray.toHexString(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte) }

    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0) { "Invalid hex string" }
        return ByteArray(length / 2) { index ->
            substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }
}

/**
 * Pure brute-force rate limiter for Owner PIN verification.
 * Locks further PIN attempts for 30 seconds after 5 consecutive wrong entries.
 */
class PinAttemptGuard(
    private val maxFailures: Int = 5,
    private val cooldownMillis: Long = 30_000L
) {
    private var consecutiveFailures: Int = 0
    private var lockedUntilMillis: Long = 0L

    fun remainingCooldownSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val diff = lockedUntilMillis - nowMillis
        if (diff <= 0L) return 0
        return ((diff + 999L) / 1_000L).toInt()
    }

    fun isLocked(nowMillis: Long = System.currentTimeMillis()): Boolean =
        remainingCooldownSeconds(nowMillis) > 0

    fun recordFailure(nowMillis: Long = System.currentTimeMillis()): Int {
        consecutiveFailures++
        if (consecutiveFailures >= maxFailures) {
            lockedUntilMillis = nowMillis + cooldownMillis
            consecutiveFailures = 0
            return remainingCooldownSeconds(nowMillis)
        }
        return 0
    }

    fun recordSuccess() {
        consecutiveFailures = 0
        lockedUntilMillis = 0L
    }
}
