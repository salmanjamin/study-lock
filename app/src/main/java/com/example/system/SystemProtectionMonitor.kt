package com.example.system

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import com.example.blocker.StudyLockAccessibilityService
import com.example.security.StudyLockUninstallAdminReceiver
import com.example.security.TamperProtectionManager
import com.example.vpn.StudyLockVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class SystemProtectionSnapshot(
    val isAccessibilityEnabled: Boolean = false,
    val isUsageAccessGranted: Boolean = false,
    val isStudyLockVpnActive: Boolean = false,
    val isVpnTransportActive: Boolean = false,
    val isVpnConsentGranted: Boolean = false,
    val isNotificationsGranted: Boolean = true,
    val isBatteryOptimizationIgnored: Boolean = false,
    val isUninstallAdminActive: Boolean = false,
    val manufacturerName: String = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() },
    val androidVersionLabel: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
)

data class InstalledAppInfo(
    val appName: String,
    val packageName: String
)

data class DailyUsagePoint(
    val dateKey: String,
    val dayShortLabel: String,
    val screenTimeMinutes: Int
)

data class ForegroundAppEvent(
    val packageName: String,
    val appLabel: String,
    val lastActiveMillis: Long
)

data class RealUsageSnapshot(
    val isUsageAccessGranted: Boolean = false,
    val todayScreenTimeMinutes: Int? = null,
    val weeklyScreenTimeMinutes: Int? = null,
    val last7Days: List<DailyUsagePoint> = emptyList(),
    val errorMessage: String? = null
)

/**
 * Queries real Android public API protection statuses without Device Owner, Device Admin,
 * root, ADB, or hidden APIs.
 */
class SystemProtectionMonitor(private val context: Context) {

    private val appContext: Context = context.applicationContext

    fun queryProtectionSnapshot(): SystemProtectionSnapshot {
        val isUsageGranted = checkUsageAccessGranted()
        val isAccessibilityEnabled = checkAccessibilityEnabled()
        val isStudyLockVpn = StudyLockVpnService.isRunning.value
        val isVpnActive = isStudyLockVpn || checkActiveVpnTransport()
        val isVpnConsent = runCatching { VpnService.prepare(appContext) == null }.getOrDefault(false)
        val isNotifGranted = TamperProtectionManager.isNotificationPermissionGranted(appContext)
        val isBatteryIgnored = checkBatteryOptimizationIgnored()
        val isUninstallAdminActive = StudyLockUninstallAdminReceiver.isAdminActive(appContext)

        return SystemProtectionSnapshot(
            isAccessibilityEnabled = isAccessibilityEnabled,
            isUsageAccessGranted = isUsageGranted,
            isStudyLockVpnActive = isStudyLockVpn,
            isVpnTransportActive = isVpnActive,
            isVpnConsentGranted = isVpnConsent,
            isNotificationsGranted = isNotifGranted,
            isBatteryOptimizationIgnored = isBatteryIgnored,
            isUninstallAdminActive = isUninstallAdminActive
        )
    }

    fun checkBatteryOptimizationIgnored(): Boolean {
        return runCatching {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
                ?: return false
            pm.isIgnoringBatteryOptimizations(appContext.packageName)
        }.getOrDefault(false)
    }

    fun checkUsageAccessGranted(): Boolean {
        return runCatching {
            val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    appContext.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    appContext.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    private fun checkAccessibilityEnabled(): Boolean {
        return runCatching {
            val enabledServices = Settings.Secure.getString(
                appContext.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val targetComponent = ComponentName(appContext, StudyLockAccessibilityService::class.java)
            val fullName = targetComponent.flattenToString()
            val shortName = targetComponent.flattenToShortString()
            enabledServices.split(':').any { entry ->
                entry.equals(fullName, ignoreCase = true) ||
                    entry.equals(shortName, ignoreCase = true) ||
                    entry.startsWith("${appContext.packageName}/", ignoreCase = true)
            }
        }.getOrDefault(false)
    }

    private fun checkActiveVpnTransport(): Boolean {
        return runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }.getOrDefault(false)
    }

    suspend fun queryRealUsageStats(): RealUsageSnapshot = withContext(Dispatchers.IO) {
        val granted = checkUsageAccessGranted()
        if (!granted) {
            return@withContext RealUsageSnapshot(
                isUsageAccessGranted = false,
                todayScreenTimeMinutes = null,
                weeklyScreenTimeMinutes = null,
                last7Days = buildEmptyLast7Days()
            )
        }

        try {
            val usm = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext RealUsageSnapshot(
                    isUsageAccessGranted = true,
                    todayScreenTimeMinutes = 0,
                    weeklyScreenTimeMinutes = 0,
                    last7Days = buildEmptyLast7Days()
                )

            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val dayFormat = SimpleDateFormat("EEE", Locale.US)
            val points = mutableListOf<DailyUsagePoint>()
            val cal = Calendar.getInstance()
            val now = System.currentTimeMillis()

            for (daysAgo in 6 downTo 0) {
                cal.timeInMillis = now
                cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val startOfDay = cal.timeInMillis
                val endOfDay = if (daysAgo == 0) {
                    now
                } else {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    cal.timeInMillis - 1L
                }

                val stats = usm.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    startOfDay,
                    endOfDay
                )
                val totalForegroundMs = stats
                    ?.filter { it.lastTimeUsed >= startOfDay }
                    ?.sumOf { it.totalTimeInForeground }
                    ?: 0L
                val minutes = (totalForegroundMs / 60_000L).toInt().coerceAtLeast(0)
                val dayDate = Date(startOfDay)
                points.add(
                    DailyUsagePoint(
                        dateKey = dateFormat.format(dayDate),
                        dayShortLabel = dayFormat.format(dayDate),
                        screenTimeMinutes = minutes
                    )
                )
            }

            val todayMins = points.lastOrNull()?.screenTimeMinutes ?: 0
            val weeklyMins = points.sumOf { it.screenTimeMinutes }

            RealUsageSnapshot(
                isUsageAccessGranted = true,
                todayScreenTimeMinutes = todayMins,
                weeklyScreenTimeMinutes = weeklyMins,
                last7Days = points
            )
        } catch (t: Throwable) {
            RealUsageSnapshot(
                isUsageAccessGranted = true,
                todayScreenTimeMinutes = null,
                weeklyScreenTimeMinutes = null,
                last7Days = buildEmptyLast7Days(),
                errorMessage = t.localizedMessage ?: "Unable to read device usage statistics."
            )
        }
    }

    suspend fun loadInstalledLauncherApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val pm = appContext.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }

            resolved
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == appContext.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                    if (label.isEmpty()) return@mapNotNull null
                    InstalledAppInfo(appName = label, packageName = pkg)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.appName.lowercase(Locale.ROOT) }
        }.getOrDefault(emptyList())
    }

    fun buildUsageAccessIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun buildAccessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun buildVpnSettingsIntent(): Intent =
        Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun buildAppInfoSettingsIntent(): Intent =
        TamperProtectionManager.buildAppInfoIntent(appContext)

    fun buildBatteryOptimizationSettingsIntent(): Intent {
        val batteryListIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (runCatching { batteryListIntent.resolveActivity(appContext.packageManager) != null }.getOrDefault(false)) {
            batteryListIntent
        } else {
            buildAppInfoSettingsIntent()
        }
    }

    fun prepareLocalVpnConsentIntent(): Intent? =
        runCatching { VpnService.prepare(appContext) }.getOrNull()

    fun buildUninstallAdminActivationIntent(explanation: String): Intent =
        StudyLockUninstallAdminReceiver.buildActivateIntent(appContext, explanation)

    fun deactivateUninstallAdmin(): Boolean =
        StudyLockUninstallAdminReceiver.removeActiveAdmin(appContext)

    suspend fun queryTodayUsageByPackage(): Map<String, Int> = withContext(Dispatchers.IO) {
        if (!checkUsageAccessGranted()) return@withContext emptyMap()
        runCatching {
            val usm = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext emptyMap()
            val now = System.currentTimeMillis()
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startOfDay = cal.timeInMillis
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now)
                ?: return@withContext emptyMap()
            stats
                .filter { it.lastTimeUsed >= startOfDay && it.totalTimeInForeground > 0L }
                .groupBy { it.packageName }
                .mapValues { (_, list) ->
                    (list.sumOf { it.totalTimeInForeground } / 60_000L).toInt().coerceAtLeast(0)
                }
        }.getOrDefault(emptyMap())
    }

    suspend fun queryRecentForegroundApp(): ForegroundAppEvent? = withContext(Dispatchers.IO) {
        if (!checkUsageAccessGranted()) return@withContext null
        runCatching {
            val usm = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext null
            val now = System.currentTimeMillis()
            val windowStart = now - 15L * 60_000L
            val events = usm.queryEvents(windowStart, now) ?: return@withContext null
            val event = UsageEvents.Event()
            var latestPkg: String? = null
            var latestTs = 0L

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForeground = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (isForeground && !event.packageName.isNullOrBlank() &&
                    event.packageName != appContext.packageName &&
                    event.timeStamp >= latestTs
                ) {
                    latestPkg = event.packageName
                    latestTs = event.timeStamp
                }
            }

            val pkg = latestPkg ?: return@withContext null
            ForegroundAppEvent(
                packageName = pkg,
                appLabel = resolveAppLabel(pkg),
                lastActiveMillis = latestTs
            )
        }.getOrNull()
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val pm = appContext.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo)?.toString()?.trim().takeUnless { it.isNullOrEmpty() }
                ?: packageName
        }.getOrDefault(packageName)
    }

    private fun buildEmptyLast7Days(): List<DailyUsagePoint> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFormat = SimpleDateFormat("EEE", Locale.US)
        val cal = Calendar.getInstance()
        val now = System.currentTimeMillis()
        return (6 downTo 0).map { daysAgo ->
            cal.timeInMillis = now
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            val d = Date(cal.timeInMillis)
            DailyUsagePoint(
                dateKey = dateFormat.format(d),
                dayShortLabel = dayFormat.format(d),
                screenTimeMinutes = 0
            )
        }
    }
}
