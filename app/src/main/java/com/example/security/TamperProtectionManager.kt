package com.example.security

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.SecurityEventSeverity
import com.example.data.local.SecurityEventType
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.UserPreferences
import com.example.data.repository.StudyLockRepository
import com.example.system.SystemProtectionSnapshot

data class TamperAlertSummary(
    val accessibilityDisabledAlert: Boolean = false,
    val usageAccessRevokedAlert: Boolean = false,
    val vpnStoppedAlert: Boolean = false
) {
    val hasAnyAlert: Boolean
        get() = accessibilityDisabledAlert || usageAccessRevokedAlert || vpnStoppedAlert
}

/**
 * Transparent Tamper Protection & Permission Health Monitor.
 *
 * - Detects when Accessibility Service, Usage Access, or Local VPN DNS Filter are disabled
 *   after having been active (or while Strict Focus / protection is expected).
 * - Logs events locally in Room (`security_events`) and sends clear Android notifications
 *   when notification permission is granted.
 * - NEVER secretly blocks Android Settings, uninstall flows, or emergency functions.
 */
object TamperProtectionManager {

    private const val CHANNEL_ID = "study_lock_security_alerts"
    private const val NOTIF_ID_TAMPER = 4201
    private const val NOTIF_ID_BOOT = 4202

    fun isNotificationPermissionGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    suspend fun evaluateAndAlert(
        context: Context,
        repository: StudyLockRepository,
        prefs: UserPreferences,
        snapshot: SystemProtectionSnapshot
    ): TamperAlertSummary {
        val a11yDisabled = !snapshot.isAccessibilityEnabled &&
            (prefs.lastKnownAccessibilityEnabled || prefs.strictModeActive)
        val usageRevoked = !snapshot.isUsageAccessGranted &&
            (prefs.lastKnownUsageAccessGranted || prefs.strictModeActive)
        val vpnStopped = !snapshot.isStudyLockVpnActive &&
            (prefs.lastKnownVpnActive || prefs.vpnDesiredActive)

        val alertMessages = mutableListOf<String>()

        if (a11yDisabled && prefs.lastKnownAccessibilityEnabled) {
            repository.recordSecurityEvent(
                eventType = SecurityEventType.ACCESSIBILITY_DISABLED,
                title = "Accessibility Protection Disabled",
                details = "Study Lock Accessibility Service was turned off. App blocking and Reels/Shorts detection are paused until re-enabled.",
                severity = SecurityEventSeverity.CRITICAL
            )
            alertMessages.add("Accessibility Service disabled")
        }

        if (usageRevoked && prefs.lastKnownUsageAccessGranted) {
            repository.recordSecurityEvent(
                eventType = SecurityEventType.USAGE_ACCESS_REVOKED,
                title = "Usage Access Permission Revoked",
                details = "Android Usage Access was revoked. Real screen time and daily app limits are paused until granted again.",
                severity = SecurityEventSeverity.WARNING
            )
            alertMessages.add("Usage Access revoked")
        }

        if (vpnStopped && prefs.lastKnownVpnActive) {
            repository.recordSecurityEvent(
                eventType = SecurityEventType.VPN_STOPPED,
                title = "Local DNS Website Filter Disconnected",
                details = "Study Lock Local VPN stopped while website protection was enabled.",
                severity = SecurityEventSeverity.WARNING
            )
            alertMessages.add("Local VPN DNS Filter stopped")
        }

        if (alertMessages.isNotEmpty()) {
            postSecurityNotification(
                context = context,
                notificationId = NOTIF_ID_TAMPER,
                title = if (prefs.language == AppLanguage.BN) {
                    "স্টাডি লক সুরক্ষা সতর্কতা"
                } else {
                    "Study Lock Protection Alert"
                },
                body = alertMessages.joinToString(" • ")
            )
        }

        // Persist updated baseline so we don't duplicate alerts on every resume
        repository.updatePermissionHealthBaseline(
            accessibilityEnabled = snapshot.isAccessibilityEnabled,
            usageAccessGranted = snapshot.isUsageAccessGranted,
            vpnActive = snapshot.isStudyLockVpnActive
        )

        return TamperAlertSummary(
            accessibilityDisabledAlert = a11yDisabled,
            usageAccessRevokedAlert = usageRevoked,
            vpnStoppedAlert = vpnStopped
        )
    }

    fun postBootRestorationNotification(
        context: Context,
        language: AppLanguage,
        body: String
    ) {
        postSecurityNotification(
            context = context,
            notificationId = NOTIF_ID_BOOT,
            title = if (language == AppLanguage.BN) {
                "রিবুটের পর স্টাডি লক পুনরুদ্ধার হয়েছে"
            } else {
                "Study Lock Restored After Reboot"
            },
            body = body
        )
    }

    private fun postSecurityNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (!isNotificationPermissionGranted(context)) return
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Study Lock Security & Permission Health",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when Accessibility, Usage Access, or Local DNS Filter permissions are disabled."
                }
                nm.createNotificationChannel(channel)
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                openIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_shield)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            nm.notify(notificationId, notification)
        }
    }

    /**
     * Manufacturer-specific reliability guidance for Android 10–16 battery/background restrictions.
     */
    fun getManufacturerGuidance(language: AppLanguage): String {
        val brand = Build.MANUFACTURER.orEmpty().lowercase()
        val isBn = language == AppLanguage.BN
        return when {
            "xiaomi" in brand || "redmi" in brand || "poco" in brand -> if (isBn) {
                "Xiaomi/MIUI/HyperOS ডিভাইসে রিবুটের পর অ্যাক্সেসিবিলিটি সচল রাখতে Battery Saver 'No restrictions' এবং Autostart চালু রাখুন।"
            } else {
                "On Xiaomi/MIUI/HyperOS devices, set Battery Saver to 'No restrictions' and enable Autostart so Accessibility stays active after reboot."
            }
            "samsung" in brand -> if (isBn) {
                "Samsung One UI-তে অ্যাপটি যেন ঘুমিয়ে না পড়ে সেজন্য Battery settings-এ Study Lock-কে 'Unrestricted' হিসেবে রাখুন।"
            } else {
                "On Samsung One UI, set Study Lock battery usage to 'Unrestricted' so background protection is not put to sleep."
            }
            "oppo" in brand || "realme" in brand || "oneplus" in brand -> if (isBn) {
                "ColorOS/OxygenOS-এ ব্যাকগ্রাউন্ড সুরক্ষা ধরে রাখতে 'Allow background activity' এবং 'Auto-launch' অনুমতি দিন।"
            } else {
                "On OnePlus/OPPO/Realme devices, allow background activity and auto-launch in App Info to prevent the system from stopping Accessibility."
            }
            "vivo" in brand || "iqoo" in brand -> if (isBn) {
                "Vivo/FuntouchOS-এ Study Lock-এর জন্য 'High background power consumption' চালু রাখলে সুরক্ষা স্থায়ী থাকে।"
            } else {
                "On Vivo/iQOO devices, enable 'High background power consumption' in App Info to keep Study Lock services reliable."
            }
            else -> if (isBn) {
                "অ্যান্ড্রয়েড ১০ থেকে বর্তমান সংস্করণে নিরবচ্ছিন্ন সুরক্ষার জন্য App Info-তে Battery usage 'Unrestricted' রাখুন।"
            } else {
                "For reliable background protection across Android 10–16, set Study Lock Battery usage to 'Unrestricted' in App Info."
            }
        }
    }

    fun buildAppInfoIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
