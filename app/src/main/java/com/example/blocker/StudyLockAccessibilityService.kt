package com.example.blocker

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.example.content.ContentLimitEvaluation
import com.example.content.ContentProtectionEngine
import com.example.content.ContentProtectionNotifier
import com.example.content.ContinuousWatchTracker
import com.example.data.local.BlockReasonCode
import com.example.data.local.BlockerRuleEntity
import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.EducationalAppEntity
import com.example.data.local.ScheduleEntity
import com.example.data.local.SecurityEventSeverity
import com.example.data.local.SecurityEventType
import com.example.data.local.StudyLockDatabase
import com.example.data.preferences.ActiveAppRegainPass
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ContentProtectionSettings
import com.example.data.preferences.PersistedFocusSession
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.StudyLockRepository
import com.example.security.UninstallGuardDetector
import com.example.system.SystemProtectionMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

private const val TAG = "StudyLockA11yService"
private const val INTERCEPT_DEBOUNCE_MS = 1_800L
private const val USAGE_REFRESH_INTERVAL_MS = 20_000L

/**
 * Explicitly user-enabled Android Accessibility Service for Study Lock.
 *
 * Transparency & privacy guarantees:
 * - Only inspects foreground window package names and view IDs on supported short-form video apps
 *   when enabled by the user.
 * - Never reads passwords, messages, text input fields, or transmits any screen data off-device.
 * - Best-effort Reels & Shorts detection is clearly disclosed as heuristic-based.
 */
class StudyLockAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var repository: StudyLockRepository
    private lateinit var systemMonitor: SystemProtectionMonitor

    @Volatile
    private var cachedRules: List<BlockerRuleEntity> = emptyList()

    @Volatile
    private var cachedSchedules: List<ScheduleEntity> = emptyList()

    @Volatile
    private var cachedRestrictions: List<CustomRestrictionEntity> = emptyList()

    @Volatile
    private var cachedEducationalPackages: Set<String> = emptySet()

    @Volatile
    private var cachedTodayUsage: Map<String, Int> = emptyMap()

    @Volatile
    private var cachedActiveFocusSession: PersistedFocusSession? = null

    @Volatile
    private var cachedContentSettings: ContentProtectionSettings = ContentProtectionSettings()

    @Volatile
    private var cachedLanguage: AppLanguage = AppLanguage.EN

    @Volatile
    private var cachedUninstallRestrictionEnabled: Boolean = false

    @Volatile
    private var cachedActiveRegainPass: ActiveAppRegainPass? = null

    private val continuousWatchTracker = ContinuousWatchTracker()

    @Volatile
    private var lastInterceptMillis: Long = 0L

    @Volatile
    private var lastUsageRefreshMillis: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        val db = StudyLockDatabase.getInstance(applicationContext)
        repository = StudyLockRepository(
            blockerRuleDao = db.blockerRuleDao(),
            focusSessionDao = db.focusSessionDao(),
            scheduleDao = db.scheduleDao(),
            customRestrictionDao = db.customRestrictionDao(),
            educationalAppDao = db.educationalAppDao(),
            blockedAttemptDao = db.blockedAttemptDao(),
            educationalWebsiteDao = db.educationalWebsiteDao(),
            securityEventDao = db.securityEventDao(),
            settingsDataStore = SettingsDataStore(applicationContext)
        )
        systemMonitor = SystemProtectionMonitor(applicationContext)

        serviceScope.launch {
            runCatching { repository.ensureBuiltInRulesSeeded() }
            combine(
                repository.blockerRules,
                repository.schedules,
                repository.customRestrictions,
                repository.educationalWhitelist,
                repository.userPreferences
            ) { rules, schedules, restrictions, eduApps, prefs ->
                PolicySnapshot(
                    rules = rules,
                    schedules = schedules,
                    restrictions = restrictions,
                    eduApps = eduApps,
                    activeFocusSession = prefs.activeFocusSession,
                    contentSettings = prefs.contentProtection,
                    language = prefs.language,
                    uninstallRestrictionEnabled = prefs.uninstallRestrictionEnabled,
                    activeRegainPass = prefs.activeRegainPass
                )
            }.collect { snap ->
                cachedRules = snap.rules
                cachedSchedules = snap.schedules
                cachedRestrictions = snap.restrictions
                cachedEducationalPackages = snap.eduApps.map { it.packageName.lowercase() }.toSet()
                cachedActiveFocusSession = snap.activeFocusSession
                cachedContentSettings = snap.contentSettings
                cachedLanguage = snap.language
                cachedUninstallRestrictionEnabled = snap.uninstallRestrictionEnabled
                cachedActiveRegainPass = snap.activeRegainPass
            }
        }
        refreshUsageSnapshotIfStale()
        Log.d(TAG, "StudyLockAccessibilityService connected.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!::repository.isInitialized || !::systemMonitor.isInitialized) return
        val pkg = event.packageName?.toString()?.trim()?.lowercase() ?: return
        if (pkg.isEmpty() || pkg == applicationContext.packageName.lowercase()) return

        val now = System.currentTimeMillis()
        val contentSettings = cachedContentSettings
        val isExempt = contentSettings.educationalExceptionsEnabled && pkg in cachedEducationalPackages
        val continuousVideoMins = continuousWatchTracker.onForegroundPackage(
            packageName = pkg,
            isVideoApp = ContentProtectionEngine.isVideoApp(pkg),
            isExempt = isExempt,
            nowMillis = now
        )
        _continuousWatchMinutes.value = continuousVideoMins

        if (now - lastInterceptMillis < INTERCEPT_DEBOUNCE_MS) return

        // 0. Explicit user-opted-in Uninstall & Force-Stop Guard (strictly surgical: Study Lock only)
        if (cachedUninstallRestrictionEnabled) {
            val uninstallHit = runCatching {
                UninstallGuardDetector.inspectRootNode(
                    packageName = pkg,
                    ownPackageName = applicationContext.packageName,
                    rootNode = rootInActiveWindow,
                    uninstallRestrictionEnabled = true
                )
            }.getOrNull()
            if (uninstallHit != null) {
                lastInterceptMillis = now
                serviceScope.launch {
                    runCatching {
                        repository.recordSecurityEvent(
                            eventType = SecurityEventType.UNINSTALL_ATTEMPT,
                            title = "Uninstall / Force-Stop Blocked",
                            details = "Uninstall Guard intercepted an attempt (${uninstallHit.matchedAction}) in ${uninstallHit.packageName}.",
                            severity = SecurityEventSeverity.CRITICAL
                        )
                    }
                }
                interceptAndShowBlockingScreen(
                    packageName = uninstallHit.packageName,
                    appLabel = "STUDY LOCK",
                    reasonCode = BlockReasonCode.UNINSTALL_PROTECTED,
                    ruleTitle = "Uninstall Restriction Active",
                    matchedRuleKey = null,
                    navigateBackFirst = true
                )
                return
            }
        }

        refreshUsageSnapshotIfStale()

        val focusActive = cachedActiveFocusSession?.isActiveAt(now) == true
        val activeRegainPkg = cachedActiveRegainPass?.takeIf { it.isActiveAt(now) }?.packageName

        // 1. Evaluate full-app, scheduled, focus-session, educational-only, and daily-limit blocking
        val decision = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = pkg,
            ownPackageName = applicationContext.packageName,
            blockerRules = cachedRules,
            schedules = cachedSchedules,
            customRestrictions = cachedRestrictions,
            educationalWhitelistPackages = cachedEducationalPackages,
            todayUsageByPackage = cachedTodayUsage,
            isFocusSessionActive = focusActive,
            nowMillis = now,
            activeRegainPackage = activeRegainPkg
        )

        if (decision is BlockDecision.Blocked) {
            lastInterceptMillis = now
            interceptAndShowBlockingScreen(
                packageName = decision.packageName,
                appLabel = decision.appLabel,
                reasonCode = decision.reasonCode,
                ruleTitle = decision.ruleTitle,
                matchedRuleKey = decision.matchedRuleKey,
                navigateBackFirst = false
            )
            return
        }

        // If this app currently holds an active Time Regain pass (outside Focus Mode), allow use until expiry
        if (!focusActive && !activeRegainPkg.isNullOrBlank() && pkg.equals(activeRegainPkg, ignoreCase = true)) {
            return
        }

        // 2. Evaluate Advanced Content Protection limits (Daily Video, Continuous Watch, Social Media)
        when (
            val contentEval = ContentProtectionEngine.evaluateContentLimits(
                foregroundPackage = pkg,
                settings = contentSettings,
                todayUsageByPackage = cachedTodayUsage,
                educationalWhitelistPackages = cachedEducationalPackages,
                continuousVideoMinutes = continuousVideoMins
            )
        ) {
            is ContentLimitEvaluation.Blocked -> {
                lastInterceptMillis = now
                if (contentEval.reasonCode == com.example.data.local.BlockReasonCode.CONTINUOUS_VIDEO_LIMIT) {
                    continuousWatchTracker.reset()
                    _continuousWatchMinutes.value = 0
                }
                interceptAndShowBlockingScreen(
                    packageName = contentEval.packageName,
                    appLabel = contentEval.ruleTitle,
                    reasonCode = contentEval.reasonCode,
                    ruleTitle = "${contentEval.usedMinutes}m / ${contentEval.limitMinutes}m",
                    matchedRuleKey = null,
                    navigateBackFirst = false
                )
                return
            }
            is ContentLimitEvaluation.WarningDue -> {
                ContentProtectionNotifier.notifyWarningIfNeeded(
                    context = applicationContext,
                    warning = contentEval,
                    language = cachedLanguage,
                    nowMillis = now
                )
            }
            ContentLimitEvaluation.Allowed -> Unit
        }

        // 3. Best-effort Reels & Shorts screen detection on supported host apps
        val shortFormHit = runCatching {
            ShortFormFeedDetector.inspectRootNode(
                packageName = pkg,
                rootNode = rootInActiveWindow,
                blockerRules = cachedRules
            )
        }.getOrNull()

        if (shortFormHit != null) {
            lastInterceptMillis = now
            interceptAndShowBlockingScreen(
                packageName = shortFormHit.packageName,
                appLabel = shortFormHit.feedLabel,
                reasonCode = shortFormHit.reasonCode,
                ruleTitle = shortFormHit.feedLabel,
                matchedRuleKey = shortFormHit.matchedRuleKey,
                navigateBackFirst = true
            )
        }
    }

    private fun interceptAndShowBlockingScreen(
        packageName: String,
        appLabel: String,
        reasonCode: String,
        ruleTitle: String,
        matchedRuleKey: String?,
        navigateBackFirst: Boolean
    ) {
        if (navigateBackFirst) {
            runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }
        }

        serviceScope.launch {
            val todayCount = runCatching {
                repository.recordBlockedAttempt(
                    packageName = packageName,
                    appLabel = appLabel,
                    blockReason = reasonCode,
                    ruleTitle = ruleTitle,
                    matchedRuleKey = matchedRuleKey
                )
            }.getOrDefault(1)

            val blockIntent = BlockScreenActivity.createIntent(
                context = applicationContext,
                appLabel = appLabel,
                packageName = packageName,
                reasonCode = reasonCode,
                ruleTitle = ruleTitle,
                todayBlockedCount = todayCount
            )
            runCatching { startActivity(blockIntent) }
                .onFailure { Log.e(TAG, "Unable to launch BlockScreenActivity", it) }
        }
    }

    private fun refreshUsageSnapshotIfStale() {
        val now = System.currentTimeMillis()
        if (now - lastUsageRefreshMillis < USAGE_REFRESH_INTERVAL_MS) return
        lastUsageRefreshMillis = now
        serviceScope.launch {
            cachedTodayUsage = systemMonitor.queryTodayUsageByPackage()
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "StudyLockAccessibilityService interrupted.")
    }

    override fun onDestroy() {
        super.onDestroy()
        continuousWatchTracker.reset()
        _continuousWatchMinutes.value = 0
        serviceScope.cancel()
    }

    private data class PolicySnapshot(
        val rules: List<BlockerRuleEntity>,
        val schedules: List<ScheduleEntity>,
        val restrictions: List<CustomRestrictionEntity>,
        val eduApps: List<EducationalAppEntity>,
        val activeFocusSession: PersistedFocusSession?,
        val contentSettings: ContentProtectionSettings,
        val language: AppLanguage,
        val uninstallRestrictionEnabled: Boolean,
        val activeRegainPass: ActiveAppRegainPass?
    )

    companion object {
        private val _continuousWatchMinutes = MutableStateFlow(0)
        val continuousWatchMinutes: StateFlow<Int> = _continuousWatchMinutes.asStateFlow()
    }
}
