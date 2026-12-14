package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.auth.ActiveUserSessionStore
import com.example.security.KeystoreCryptoManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Isolated per-user Preferences DataStore.
 * Every authenticated user gets a dedicated preferences file (`study_lock_prefs_<hash>`) so
 * language, dark mode, daily study goal, PIN, strict mode, Time Regain bank, and content filters
 * are never shared between accounts.
 */
class SettingsDataStore(
    private val context: Context,
    userId: String = ActiveUserSessionStore.currentUserIdOrDefault(context)
) {

    private val dataStore: DataStore<Preferences> = getOrCreateDataStore(context, userId)

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val DAILY_FOCUS_GOAL_MINUTES = intPreferencesKey("daily_focus_goal_minutes")
        val STRICT_MODE_ACTIVE = booleanPreferencesKey("strict_mode_active")
        val STRICT_MODE_END_MILLIS = longPreferencesKey("strict_mode_end_millis")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val RECOVERY_HASH = stringPreferencesKey("recovery_hash")
        val RECOVERY_SALT = stringPreferencesKey("recovery_salt")

        // Persistent focus session state (restored across restarts & reboots)
        val FOCUS_PRESET_KEY = stringPreferencesKey("focus_preset_key")
        val FOCUS_TOTAL_SECONDS = intPreferencesKey("focus_total_seconds")
        val FOCUS_STARTED_MILLIS = longPreferencesKey("focus_started_millis")
        val FOCUS_END_MILLIS = longPreferencesKey("focus_end_millis")
        val FOCUS_STRICT_LOCK = booleanPreferencesKey("focus_strict_lock")

        // Tamper protection baselines
        val VPN_DESIRED_ACTIVE = booleanPreferencesKey("vpn_desired_active")
        val LAST_KNOWN_A11Y = booleanPreferencesKey("last_known_a11y")
        val LAST_KNOWN_USAGE = booleanPreferencesKey("last_known_usage")
        val LAST_KNOWN_VPN = booleanPreferencesKey("last_known_vpn")
        val UNINSTALL_RESTRICTION_ENABLED = booleanPreferencesKey("uninstall_restriction_enabled")

        // Time Regain App System
        val TIME_REGAIN_BANK_MINUTES = intPreferencesKey("time_regain_bank_minutes")
        val REGAIN_PASS_PACKAGE = stringPreferencesKey("regain_pass_package")
        val REGAIN_PASS_LABEL = stringPreferencesKey("regain_pass_label")
        val REGAIN_PASS_MINUTES = intPreferencesKey("regain_pass_minutes")
        val REGAIN_PASS_STARTED_MILLIS = longPreferencesKey("regain_pass_started_millis")
        val REGAIN_PASS_EXPIRES_MILLIS = longPreferencesKey("regain_pass_expires_millis")

        // Advanced Content Protection settings (strictly local, zero browsing history)
        val SAFE_BROWSING_ENABLED = booleanPreferencesKey("cp_safe_browsing_enabled")
        val DAILY_VIDEO_LIMIT_ENABLED = booleanPreferencesKey("cp_daily_video_limit_enabled")
        val DAILY_VIDEO_LIMIT_MINUTES = intPreferencesKey("cp_daily_video_limit_minutes")
        val CONTINUOUS_VIDEO_LIMIT_ENABLED = booleanPreferencesKey("cp_continuous_video_limit_enabled")
        val CONTINUOUS_VIDEO_LIMIT_MINUTES = intPreferencesKey("cp_continuous_video_limit_minutes")
        val SOCIAL_MEDIA_LIMIT_ENABLED = booleanPreferencesKey("cp_social_media_limit_enabled")
        val SOCIAL_MEDIA_LIMIT_MINUTES = intPreferencesKey("cp_social_media_limit_minutes")
        val VIDEO_WARNINGS_ENABLED = booleanPreferencesKey("cp_video_warnings_enabled")
        val VIDEO_WARNING_THRESHOLD_PCT = intPreferencesKey("cp_video_warning_threshold_pct")
        val EDU_EXCEPTIONS_ENABLED = booleanPreferencesKey("cp_edu_exceptions_enabled")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawPinHash = prefs[Keys.PIN_HASH]
            val pinHash = KeystoreCryptoManager.decryptOrPassThrough(rawPinHash)
            val pinSalt = prefs[Keys.PIN_SALT]
            val rawRecoveryHash = prefs[Keys.RECOVERY_HASH]
            val recoveryHash = KeystoreCryptoManager.decryptOrPassThrough(rawRecoveryHash)
            val recoverySalt = prefs[Keys.RECOVERY_SALT]

            val now = System.currentTimeMillis()
            val endMillis = prefs[Keys.STRICT_MODE_END_MILLIS] ?: 0L
            val activeStrict = (prefs[Keys.STRICT_MODE_ACTIVE] ?: false) &&
                (endMillis == 0L || endMillis > now)

            val focusEnd = prefs[Keys.FOCUS_END_MILLIS] ?: 0L
            val focusTotal = prefs[Keys.FOCUS_TOTAL_SECONDS] ?: 0
            val persistedFocus = if (focusEnd > 0L && focusTotal > 0) {
                PersistedFocusSession(
                    presetKey = prefs[Keys.FOCUS_PRESET_KEY] ?: "pomodoro_25",
                    totalSeconds = focusTotal,
                    startedAtMillis = prefs[Keys.FOCUS_STARTED_MILLIS] ?: 0L,
                    endAtMillis = focusEnd,
                    strictLockEnabled = prefs[Keys.FOCUS_STRICT_LOCK] ?: false
                )
            } else null

            UserPreferences(
                language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
                darkMode = prefs[Keys.DARK_MODE] ?: false,
                strictModeActive = activeStrict,
                strictModeEndMillis = if (activeStrict) endMillis else 0L,
                isPinEnabled = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank(),
                isPinKeystoreProtected = KeystoreCryptoManager.isEncryptedPayload(rawPinHash),
                pinHash = pinHash,
                pinSalt = pinSalt,
                hasRecoveryCode = !recoveryHash.isNullOrBlank() && !recoverySalt.isNullOrBlank(),
                recoveryCodeHash = recoveryHash,
                recoveryCodeSalt = recoverySalt,
                activeFocusSession = persistedFocus,
                vpnDesiredActive = prefs[Keys.VPN_DESIRED_ACTIVE] ?: false,
                lastKnownAccessibilityEnabled = prefs[Keys.LAST_KNOWN_A11Y] ?: false,
                lastKnownUsageAccessGranted = prefs[Keys.LAST_KNOWN_USAGE] ?: false,
                lastKnownVpnActive = prefs[Keys.LAST_KNOWN_VPN] ?: false,
                uninstallRestrictionEnabled = prefs[Keys.UNINSTALL_RESTRICTION_ENABLED] ?: false,
                timeRegainBankMinutes = TimeRegainCalculator.clampBankMinutes(
                    prefs[Keys.TIME_REGAIN_BANK_MINUTES] ?: 0
                ),
                activeRegainPass = run {
                    val pkg = prefs[Keys.REGAIN_PASS_PACKAGE].orEmpty()
                    val expires = prefs[Keys.REGAIN_PASS_EXPIRES_MILLIS] ?: 0L
                    if (pkg.isNotBlank() && expires > now) {
                        ActiveAppRegainPass(
                            packageName = pkg,
                            appLabel = prefs[Keys.REGAIN_PASS_LABEL].orEmpty().ifBlank { pkg },
                            grantedMinutes = prefs[Keys.REGAIN_PASS_MINUTES] ?: 5,
                            startedAtMillis = prefs[Keys.REGAIN_PASS_STARTED_MILLIS] ?: 0L,
                            expiresAtMillis = expires
                        )
                    } else null
                },
                dailyFocusGoalMinutes = (prefs[Keys.DAILY_FOCUS_GOAL_MINUTES] ?: 60).coerceIn(10, 480),
                contentProtection = ContentProtectionSettings(
                    safeBrowsingEnabled = prefs[Keys.SAFE_BROWSING_ENABLED] ?: true,
                    dailyVideoLimitEnabled = prefs[Keys.DAILY_VIDEO_LIMIT_ENABLED] ?: false,
                    dailyVideoLimitMinutes = (prefs[Keys.DAILY_VIDEO_LIMIT_MINUTES] ?: 60).coerceIn(10, 240),
                    continuousVideoLimitEnabled = prefs[Keys.CONTINUOUS_VIDEO_LIMIT_ENABLED] ?: false,
                    continuousVideoLimitMinutes = (prefs[Keys.CONTINUOUS_VIDEO_LIMIT_MINUTES] ?: 20).coerceIn(5, 120),
                    socialMediaLimitEnabled = prefs[Keys.SOCIAL_MEDIA_LIMIT_ENABLED] ?: false,
                    socialMediaLimitMinutes = (prefs[Keys.SOCIAL_MEDIA_LIMIT_MINUTES] ?: 45).coerceIn(10, 240),
                    videoTimeWarningsEnabled = prefs[Keys.VIDEO_WARNINGS_ENABLED] ?: true,
                    videoWarningThresholdPercent = (prefs[Keys.VIDEO_WARNING_THRESHOLD_PCT] ?: 80).coerceIn(50, 95),
                    educationalExceptionsEnabled = prefs[Keys.EDU_EXCEPTIONS_ENABLED] ?: true
                )
            )
        }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setDailyFocusGoalMinutes(minutes: Int) {
        dataStore.edit { it[Keys.DAILY_FOCUS_GOAL_MINUTES] = minutes.coerceIn(10, 480) }
    }

    suspend fun setStrictMode(active: Boolean, endMillis: Long = 0L) {
        dataStore.edit {
            it[Keys.STRICT_MODE_ACTIVE] = active
            it[Keys.STRICT_MODE_END_MILLIS] = if (active) endMillis else 0L
        }
    }

    suspend fun saveActiveFocusSession(session: PersistedFocusSession?) {
        dataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(Keys.FOCUS_PRESET_KEY)
                prefs.remove(Keys.FOCUS_TOTAL_SECONDS)
                prefs.remove(Keys.FOCUS_STARTED_MILLIS)
                prefs.remove(Keys.FOCUS_END_MILLIS)
                prefs.remove(Keys.FOCUS_STRICT_LOCK)
            } else {
                prefs[Keys.FOCUS_PRESET_KEY] = session.presetKey
                prefs[Keys.FOCUS_TOTAL_SECONDS] = session.totalSeconds
                prefs[Keys.FOCUS_STARTED_MILLIS] = session.startedAtMillis
                prefs[Keys.FOCUS_END_MILLIS] = session.endAtMillis
                prefs[Keys.FOCUS_STRICT_LOCK] = session.strictLockEnabled
            }
        }
    }

    suspend fun setVpnDesiredActive(desired: Boolean) {
        dataStore.edit { it[Keys.VPN_DESIRED_ACTIVE] = desired }
    }

    suspend fun setUninstallRestrictionEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.UNINSTALL_RESTRICTION_ENABLED] = enabled }
    }

    suspend fun addRegainedMinutes(earnedMinutes: Int) {
        if (earnedMinutes <= 0) return
        dataStore.edit { prefs ->
            val current = prefs[Keys.TIME_REGAIN_BANK_MINUTES] ?: 0
            prefs[Keys.TIME_REGAIN_BANK_MINUTES] = TimeRegainCalculator.clampBankMinutes(current + earnedMinutes)
        }
    }

    suspend fun startRegainPass(
        packageName: String,
        appLabel: String,
        minutes: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val cleanPkg = packageName.trim().lowercase()
        if (cleanPkg.isEmpty() || minutes <= 0) return false
        var granted = false
        dataStore.edit { prefs ->
            val currentBank = prefs[Keys.TIME_REGAIN_BANK_MINUTES] ?: 0
            if (currentBank >= minutes) {
                prefs[Keys.TIME_REGAIN_BANK_MINUTES] = (currentBank - minutes).coerceAtLeast(0)
                prefs[Keys.REGAIN_PASS_PACKAGE] = cleanPkg
                prefs[Keys.REGAIN_PASS_LABEL] = appLabel.trim().ifBlank { cleanPkg }
                prefs[Keys.REGAIN_PASS_MINUTES] = minutes
                prefs[Keys.REGAIN_PASS_STARTED_MILLIS] = nowMillis
                prefs[Keys.REGAIN_PASS_EXPIRES_MILLIS] = nowMillis + minutes * 60_000L
                granted = true
            }
        }
        return granted
    }

    suspend fun endRegainPass(refundUnusedMinutes: Boolean = true, nowMillis: Long = System.currentTimeMillis()) {
        dataStore.edit { prefs ->
            if (refundUnusedMinutes) {
                val expires = prefs[Keys.REGAIN_PASS_EXPIRES_MILLIS] ?: 0L
                val remainingMins = ((expires - nowMillis) / 60_000L).toInt().coerceAtLeast(0)
                if (remainingMins > 0) {
                    val currentBank = prefs[Keys.TIME_REGAIN_BANK_MINUTES] ?: 0
                    prefs[Keys.TIME_REGAIN_BANK_MINUTES] = TimeRegainCalculator.clampBankMinutes(currentBank + remainingMins)
                }
            }
            prefs.remove(Keys.REGAIN_PASS_PACKAGE)
            prefs.remove(Keys.REGAIN_PASS_LABEL)
            prefs.remove(Keys.REGAIN_PASS_MINUTES)
            prefs.remove(Keys.REGAIN_PASS_STARTED_MILLIS)
            prefs.remove(Keys.REGAIN_PASS_EXPIRES_MILLIS)
        }
    }

    suspend fun updatePermissionHealthBaseline(
        accessibilityEnabled: Boolean,
        usageAccessGranted: Boolean,
        vpnActive: Boolean
    ) {
        dataStore.edit {
            it[Keys.LAST_KNOWN_A11Y] = accessibilityEnabled
            it[Keys.LAST_KNOWN_USAGE] = usageAccessGranted
            it[Keys.LAST_KNOWN_VPN] = vpnActive
        }
    }

    suspend fun updateContentProtectionSettings(settings: ContentProtectionSettings) {
        dataStore.edit {
            it[Keys.SAFE_BROWSING_ENABLED] = settings.safeBrowsingEnabled
            it[Keys.DAILY_VIDEO_LIMIT_ENABLED] = settings.dailyVideoLimitEnabled
            it[Keys.DAILY_VIDEO_LIMIT_MINUTES] = settings.dailyVideoLimitMinutes.coerceIn(10, 240)
            it[Keys.CONTINUOUS_VIDEO_LIMIT_ENABLED] = settings.continuousVideoLimitEnabled
            it[Keys.CONTINUOUS_VIDEO_LIMIT_MINUTES] = settings.continuousVideoLimitMinutes.coerceIn(5, 120)
            it[Keys.SOCIAL_MEDIA_LIMIT_ENABLED] = settings.socialMediaLimitEnabled
            it[Keys.SOCIAL_MEDIA_LIMIT_MINUTES] = settings.socialMediaLimitMinutes.coerceIn(10, 240)
            it[Keys.VIDEO_WARNINGS_ENABLED] = settings.videoTimeWarningsEnabled
            it[Keys.VIDEO_WARNING_THRESHOLD_PCT] = settings.videoWarningThresholdPercent.coerceIn(50, 95)
            it[Keys.EDU_EXCEPTIONS_ENABLED] = settings.educationalExceptionsEnabled
        }
    }

    suspend fun savePin(pin: String): String {
        val pinSalt = PinSecurityHelper.generateSalt()
        val pinHash = PinSecurityHelper.hashSecret(pin, pinSalt)
        val encryptedPinHash = KeystoreCryptoManager.encrypt(pinHash)

        val recoveryCode = PinSecurityHelper.generateRecoveryCode()
        val normalizedRecovery = recoveryCode.replace("-", "").uppercase()
        val recoverySalt = PinSecurityHelper.generateSalt()
        val recoveryHash = PinSecurityHelper.hashSecret(normalizedRecovery, recoverySalt)
        val encryptedRecoveryHash = KeystoreCryptoManager.encrypt(recoveryHash)

        dataStore.edit {
            it[Keys.PIN_HASH] = encryptedPinHash
            it[Keys.PIN_SALT] = pinSalt
            it[Keys.RECOVERY_HASH] = encryptedRecoveryHash
            it[Keys.RECOVERY_SALT] = recoverySalt
        }
        return recoveryCode
    }

    suspend fun clearPinAndStrictMode() {
        dataStore.edit {
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
            it.remove(Keys.RECOVERY_HASH)
            it.remove(Keys.RECOVERY_SALT)
            it[Keys.STRICT_MODE_ACTIVE] = false
            it[Keys.STRICT_MODE_END_MILLIS] = 0L
            it[Keys.UNINSTALL_RESTRICTION_ENABLED] = false
            it.remove(Keys.FOCUS_END_MILLIS)
            it.remove(Keys.FOCUS_STRICT_LOCK)
        }
    }

    companion object {
        private val stores = ConcurrentHashMap<String, DataStore<Preferences>>()
        private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private fun getOrCreateDataStore(context: Context, userId: String): DataStore<Preferences> {
            val safeKey = ActiveUserSessionStore.sanitizeUserKey(userId)
            val fileName = if (safeKey == "legacy") "study_lock_settings" else "study_lock_prefs_$safeKey"
            return stores[fileName] ?: synchronized(this) {
                stores[fileName] ?: PreferenceDataStoreFactory.create(
                    scope = storeScope,
                    produceFile = { context.applicationContext.preferencesDataStoreFile(fileName) }
                ).also { stores[fileName] = it }
            }
        }
    }
}
