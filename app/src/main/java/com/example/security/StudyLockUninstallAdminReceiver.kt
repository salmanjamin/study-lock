package com.example.security

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.example.data.local.SecurityEventSeverity
import com.example.data.local.SecurityEventType
import com.example.data.local.StudyLockDatabase
import com.example.data.preferences.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Standard personal-phone Android Device Administrator (NOT Device Owner).
 *
 * Works directly on any personal Android phone via Android's built-in activation prompt
 * with zero root, zero ADB, and zero factory reset. When explicitly activated by the user,
 * Android OS disables the Uninstall button until the user deactivates it (or disables
 * Uninstall Restriction inside Study Lock using their Owner PIN / Emergency Recovery).
 */
class StudyLockUninstallAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        logAdminEvent(
            context = context,
            title = "Android OS Uninstall Lock Activated",
            details = "Standard Device Admin enabled by user. Direct app uninstallation is now blocked by Android OS.",
            severity = SecurityEventSeverity.INFO
        )
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        logAdminEvent(
            context = context,
            title = "Uninstall Lock Deactivation Requested",
            details = "Someone requested to deactivate Study Lock's Android OS Uninstall Lock in system Settings.",
            severity = SecurityEventSeverity.WARNING
        )
        return "Disabling this allows STUDY LOCK to be uninstalled and stops study protection."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        logAdminEvent(
            context = context,
            title = "Android OS Uninstall Lock Deactivated",
            details = "Standard Device Admin was deactivated. Study Lock can now be uninstalled from Android Settings.",
            severity = SecurityEventSeverity.CRITICAL
        )
    }

    private fun logAdminEvent(
        context: Context,
        title: String,
        details: String,
        severity: String
    ) {
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val db = StudyLockDatabase.getInstance(appContext)
                db.securityEventDao().insertEvent(
                    com.example.data.local.SecurityEventEntity(
                        eventType = SecurityEventType.UNINSTALL_RESTRICTION_CHANGED,
                        title = title,
                        details = details,
                        severity = severity,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
            } catch (_: Throwable) {
                // Keep receiver resilient
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, StudyLockUninstallAdminReceiver::class.java)

        fun isAdminActive(context: Context): Boolean = runCatching {
            val dpm = context.applicationContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                ?: return false
            dpm.isAdminActive(componentName(context))
        }.getOrDefault(false)

        fun buildActivateIntent(context: Context, explanation: String): Intent =
            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName(context))
                putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, explanation)
            }

        /**
         * Cleanly deactivates this standard Device Admin when the user authorizes
         * disabling Uninstall Restriction via Owner PIN or Emergency Recovery.
         */
        fun removeActiveAdmin(context: Context): Boolean = runCatching {
            val dpm = context.applicationContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                ?: return false
            val component = componentName(context)
            if (dpm.isAdminActive(component)) {
                dpm.removeActiveAdmin(component)
                true
            } else {
                false
            }
        }.getOrDefault(false)

        suspend fun disableAllUninstallRestrictions(context: Context) {
            removeActiveAdmin(context)
            SettingsDataStore(context.applicationContext).setUninstallRestrictionEnabled(false)
        }
    }
}
