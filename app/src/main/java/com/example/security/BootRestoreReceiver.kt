package com.example.security

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.SecurityEventSeverity
import com.example.data.local.SecurityEventType
import com.example.data.local.StudyLockDatabase
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.StudyLockRepository
import com.example.system.SystemProtectionMonitor
import com.example.vpn.StudyLockVpnService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Restores Study Lock protection state after device reboot or app update using supported public APIs.
 * - Verifies persisted Strict Focus session, Strict Mode, Accessibility, Usage Access, and Local VPN.
 * - Re-starts Local VPN DNS filter ONLY when user previously authorized VPN consent & requested it.
 * - Logs a BOOT_RESTORED event locally and notifies the user if any permission requires attention.
 */
class BootRestoreReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val db = StudyLockDatabase.getInstance(appContext)
                val settingsStore = SettingsDataStore(appContext)
                val repository = StudyLockRepository(
                    blockerRuleDao = db.blockerRuleDao(),
                    focusSessionDao = db.focusSessionDao(),
                    scheduleDao = db.scheduleDao(),
                    customRestrictionDao = db.customRestrictionDao(),
                    educationalAppDao = db.educationalAppDao(),
                    blockedAttemptDao = db.blockedAttemptDao(),
                    educationalWebsiteDao = db.educationalWebsiteDao(),
                    securityEventDao = db.securityEventDao(),
                    settingsDataStore = settingsStore
                )
                val monitor = SystemProtectionMonitor(appContext)
                val prefs = repository.getPreferencesSnapshot()
                val snapshot = monitor.queryProtectionSnapshot()

                // Restart Local VPN DNS filter if user enabled it AND Android VPN consent is already granted
                if (prefs.vpnDesiredActive && snapshot.isVpnConsentGranted && !snapshot.isStudyLockVpnActive) {
                    runCatching { StudyLockVpnService.start(appContext) }
                }

                val hasActiveFocus = prefs.activeFocusSession?.isActiveAt() == true
                val detailParts = buildList {
                    if (hasActiveFocus) add("Strict Focus session preserved")
                    if (prefs.strictModeActive) add("Strict Mode active")
                    if (!snapshot.isAccessibilityEnabled) add("Accessibility Service needs re-enabling")
                    if (!snapshot.isUsageAccessGranted) add("Usage Access not granted")
                }

                val summary = if (detailParts.isEmpty()) {
                    "Study Lock rules restored cleanly after reboot."
                } else {
                    detailParts.joinToString(" • ")
                }

                repository.recordSecurityEvent(
                    eventType = SecurityEventType.BOOT_RESTORED,
                    title = "Protection Restored After Reboot",
                    details = summary,
                    severity = if (!snapshot.isAccessibilityEnabled && (prefs.strictModeActive || hasActiveFocus)) {
                        SecurityEventSeverity.WARNING
                    } else {
                        SecurityEventSeverity.INFO
                    }
                )

                if (prefs.strictModeActive || hasActiveFocus || prefs.vpnDesiredActive) {
                    val notifBody = if (prefs.language == AppLanguage.BN) {
                        if (!snapshot.isAccessibilityEnabled) {
                            "রিবুটের পর স্টাডি লক নিয়ম সংরক্ষিত আছে। অ্যাপ ব্লকিং চালু রাখতে অ্যাক্সেসিবিলিটি যাচাই করুন।"
                        } else {
                            "রিবুটের পর আপনার স্ট্রিক্ট ফোকাস ও সুরক্ষা নিয়ম সক্রিয় আছে।"
                        }
                    } else {
                        summary
                    }
                    TamperProtectionManager.postBootRestorationNotification(
                        context = appContext,
                        language = prefs.language,
                        body = notifBody
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
