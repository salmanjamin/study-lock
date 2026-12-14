package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiApiConnectionStatus
import com.example.ai.AiChatMessage
import com.example.ai.CapabilityPreview
import com.example.ai.GeminiApiCallResult
import com.example.ai.PersonalAiAssistantEngine
import com.example.ai.PersonalAiConfigSnapshot
import com.example.ai.PersonalAiOutcome
import com.example.ai.PersonalGeminiApiClient
import com.example.ai.PersonalGeminiKeyVault
import com.example.ai.RestrictionConflict
import com.example.ai.RestrictionConflictDetector
import com.example.ai.RestrictionDraft
import com.example.ai.RestrictionExecutionEngine
import com.example.ai.RestrictionValidator
import com.example.ai.StudyReportContext
import com.example.auth.ActiveUserSessionStore
import com.example.auth.AuthProviderType
import com.example.auth.UserAccountSession
import com.example.blocker.StudyLockAccessibilityService
import com.example.content.ContentProtectionEngine
import com.example.content.ContentProtectionNotifier
import com.example.content.ContentUsageStats
import com.example.data.cloud.FirestoreSyncRepository
import com.example.data.local.AchievementEntity
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.BlockedAttemptEntity
import com.example.data.local.BlockerRuleEntity
import com.example.data.local.BlockerRuleType
import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.DailyStreakRecordEntity
import com.example.data.local.EducationalAppEntity
import com.example.data.local.EducationalWebsiteEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.local.ScheduleEntity
import com.example.data.local.SecurityEventEntity
import com.example.data.local.SecurityEventSeverity
import com.example.data.local.SecurityEventType
import com.example.data.local.StudyLockDatabase
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ContentProtectionSettings
import com.example.data.preferences.PersistedFocusSession
import com.example.data.preferences.PinAttemptGuard
import com.example.data.preferences.PinSecurityHelper
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.TimeRegainCalculator
import com.example.data.preferences.UserPreferences
import com.example.data.repository.StudyLockRepository
import com.example.security.StudyLockUninstallAdminReceiver
import com.example.security.TamperAlertSummary
import com.example.security.TamperProtectionManager
import com.example.streak.StudyStreakEngine
import com.example.streak.StudyStreakSummary
import com.example.system.ForegroundAppEvent
import com.example.system.InstalledAppInfo
import com.example.system.RealUsageSnapshot
import com.example.system.ScheduleEvaluator
import com.example.system.SystemProtectionMonitor
import com.example.system.SystemProtectionSnapshot
import com.example.vpn.StudyLockVpnService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface LoadStatus {
    data object Loading : LoadStatus
    data object Ready : LoadStatus
    data class Error(val message: String) : LoadStatus
}

enum class FocusPreset(val minutes: Int, val key: String) {
    POMODORO_25(25, "pomodoro_25"),
    STUDY_45(45, "study_45"),
    STUDY_60(60, "study_60"),
    DEEP_90(90, "deep_90"),
    CUSTOM(30, "custom")
}

data class FocusTimerState(
    val selectedPreset: FocusPreset = FocusPreset.POMODORO_25,
    val customMinutes: Int = 30,
    val strictLockEnabled: Boolean = false,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val startedAtMillis: Long = 0L,
    val justCompletedBanner: Boolean = false
) {
    val activeMinutesTarget: Int
        get() = if (selectedPreset == FocusPreset.CUSTOM) customMinutes else selectedPreset.minutes

    val progressFraction: Float
        get() = if (totalSeconds <= 0) 0f
        else ((totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
}

data class DailyFocusPoint(
    val dateKey: String,
    val dayShortLabel: String,
    val focusMinutes: Int
)

data class AiEngineUiState(
    val messages: List<AiChatMessage> = emptyList(),
    val isThinking: Boolean = false,
    val pendingDraft: RestrictionDraft? = null,
    val pendingConflicts: List<RestrictionConflict> = emptyList(),
    val pendingCapability: CapabilityPreview? = null,
    val lastActivatedSummary: String? = null
)

data class StudyLockUiState(
    val loadStatus: LoadStatus = LoadStatus.Loading,
    val accountSession: UserAccountSession = UserAccountSession(
        uid = "default",
        fullName = "Student",
        email = "",
        authProvider = AuthProviderType.LOCAL_EMAIL
    ),
    val personalAiConfig: PersonalAiConfigSnapshot = PersonalAiConfigSnapshot(),
    val isTestingAiKey: Boolean = false,
    val streakSummary: StudyStreakSummary = StudyStreakSummary(),
    val preferences: UserPreferences = UserPreferences(),
    val blockerRules: List<BlockerRuleEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val schedules: List<ScheduleEntity> = emptyList(),
    val customRestrictions: List<CustomRestrictionEntity> = emptyList(),
    val educationalWhitelist: List<EducationalAppEntity> = emptyList(),
    val educationalWebsites: List<EducationalWebsiteEntity> = emptyList(),
    val blockedAttempts: List<BlockedAttemptEntity> = emptyList(),
    val securityEvents: List<SecurityEventEntity> = emptyList(),
    val tamperAlerts: TamperAlertSummary = TamperAlertSummary(),
    val savedRestrictionConflicts: Map<Long, List<RestrictionConflict>> = emptyMap(),
    val todayUsageByPackage: Map<String, Int> = emptyMap(),
    val recentForegroundApp: ForegroundAppEvent? = null,
    val activeSchedules: List<ScheduleEntity> = emptyList(),
    val systemProtection: SystemProtectionSnapshot = SystemProtectionSnapshot(),
    val usageSnapshot: RealUsageSnapshot = RealUsageSnapshot(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val timer: FocusTimerState = FocusTimerState(),
    val aiEngine: AiEngineUiState = AiEngineUiState(),
    val todayFocusMinutes: Int = 0,
    val totalFocusMinutes: Int = 0,
    val completedSessionsCount: Int = 0,
    val savedMinutes: Int = 0,
    val blockedAttemptsTotal: Int = 0,
    val studyStreakDays: Int = 0,
    val last7DaysFocus: List<DailyFocusPoint> = emptyList(),
    val activeRuleCount: Int = 0,
    val contentUsageStats: ContentUsageStats = ContentUsageStats()
)

class StudyLockViewModel(
    application: Application,
    initialSession: UserAccountSession = ActiveUserSessionStore.loadSession(application)
        ?: UserAccountSession(
            uid = ActiveUserSessionStore.currentUserIdOrDefault(application),
            fullName = "Student",
            email = "",
            authProvider = AuthProviderType.LOCAL_EMAIL
        )
) : AndroidViewModel(application) {

    private val userId: String = initialSession.uid
    private val database = StudyLockDatabase.getInstance(application, userId)
    private val settingsDataStore = SettingsDataStore(application, userId)
    private val repository = StudyLockRepository(
        blockerRuleDao = database.blockerRuleDao(),
        focusSessionDao = database.focusSessionDao(),
        scheduleDao = database.scheduleDao(),
        customRestrictionDao = database.customRestrictionDao(),
        educationalAppDao = database.educationalAppDao(),
        educationalWebsiteDao = database.educationalWebsiteDao(),
        blockedAttemptDao = database.blockedAttemptDao(),
        securityEventDao = database.securityEventDao(),
        settingsDataStore = settingsDataStore,
        dailyStreakDao = database.dailyStreakDao(),
        achievementDao = database.achievementDao(),
        aiChatDao = database.aiChatDao()
    )
    private val personalKeyVault = PersonalGeminiKeyVault(application, userId)
    private val firestoreSync = FirestoreSyncRepository(application)
    val systemMonitor = SystemProtectionMonitor(application)
    val pinAttemptGuard = PinAttemptGuard()
    private val personalAiEngine = PersonalAiAssistantEngine()
    private val executionEngine = RestrictionExecutionEngine(repository, systemMonitor)

    private val _accountSession = MutableStateFlow(initialSession)
    private val _personalAiConfig = MutableStateFlow(personalKeyVault.getSnapshot())
    private val _isTestingAiKey = MutableStateFlow(false)
    private val _uiState = MutableStateFlow(
        StudyLockUiState(
            accountSession = initialSession,
            personalAiConfig = _personalAiConfig.value
        )
    )
    val uiState: StateFlow<StudyLockUiState> = _uiState.asStateFlow()

    private val _timerState = MutableStateFlow(FocusTimerState())
    private val _systemSnapshot = MutableStateFlow(SystemProtectionSnapshot())
    private val _usageSnapshot = MutableStateFlow(RealUsageSnapshot())
    private val _todayPackageUsage = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val _recentForegroundApp = MutableStateFlow<ForegroundAppEvent?>(null)
    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _aiState = MutableStateFlow(AiEngineUiState())
    private val _tamperAlerts = MutableStateFlow(TamperAlertSummary())

    private var timerJob: Job? = null
    private var vpnObserverJob: Job? = null

    companion object {
        fun factory(
            application: Application,
            session: UserAccountSession
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return StudyLockViewModel(application, session) as T
            }
        }
    }

    init {
        bootstrap()
    }

    fun bootstrap() {
        viewModelScope.launch {
            _uiState.update { it.copy(loadStatus = LoadStatus.Loading) }
            try {
                repository.ensureBuiltInRulesSeeded()
                val prefs = repository.userPreferences.first()
                restorePersistedFocusSessionIfActive(prefs)
                observeVpnServiceState()
                refreshSystemStatus()
                loadInstalledApps()
                observeAllStreams()
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        loadStatus = LoadStatus.Error(
                            t.localizedMessage ?: "Failed to initialize local Study Lock database."
                        )
                    )
                }
            }
        }
    }

    private fun observeVpnServiceState() {
        vpnObserverJob?.cancel()
        vpnObserverJob = viewModelScope.launch {
            StudyLockVpnService.isRunning.drop(1).collect {
                refreshSystemStatus()
            }
        }
    }

    private suspend fun restorePersistedFocusSessionIfActive(prefs: UserPreferences) {
        val persisted = prefs.activeFocusSession ?: return
        val now = System.currentTimeMillis()
        val plannedMinutes = (persisted.totalSeconds / 60).coerceAtLeast(1)
        if (!persisted.isActiveAt(now)) {
            // Session finished while app was closed; record it and clear persisted state
            repository.recordFocusSession(
                FocusSessionEntity(
                    modeKey = persisted.presetKey,
                    plannedMinutes = plannedMinutes,
                    completedSeconds = persisted.totalSeconds,
                    isStrictMode = persisted.strictLockEnabled,
                    completed = true,
                    dateKey = ScheduleEvaluator.todayDateKey(persisted.endAtMillis),
                    startedAtMillis = persisted.startedAtMillis,
                    endedAtMillis = persisted.endAtMillis
                )
            )
            repository.addRegainedMinutes(
                TimeRegainCalculator.earnedRegainMinutesForFocus(plannedMinutes)
            )
            repository.saveActiveFocusSession(null)
            persistStreakAndAchievementsAfterSession(
                dateKey = ScheduleEvaluator.todayDateKey(persisted.endAtMillis),
                dailyGoalMinutes = prefs.dailyFocusGoalMinutes
            )
            return
        }

        val preset = FocusPreset.entries.firstOrNull { it.key == persisted.presetKey } ?: FocusPreset.CUSTOM
        val totalSecs = persisted.totalSeconds
        val remainingSecs = persisted.remainingSecondsAt(now).coerceIn(1, totalSecs)
        _timerState.value = FocusTimerState(
            selectedPreset = preset,
            customMinutes = plannedMinutes,
            strictLockEnabled = persisted.strictLockEnabled,
            isRunning = true,
            isPaused = false,
            totalSeconds = totalSecs,
            remainingSeconds = remainingSecs,
            startedAtMillis = persisted.startedAtMillis,
            justCompletedBanner = false
        )
        launchTicker()
    }

    private fun observeAllStreams() {
        viewModelScope.launch {
            val dataFlow = combine(
                repository.userPreferences,
                repository.blockerRules,
                repository.focusSessions,
                repository.schedules,
                repository.customRestrictions
            ) { prefs, rules, sessions, schedules, customRestrictions ->
                DataBundle(prefs, rules, sessions, schedules, customRestrictions)
            }

            val blockingExtraFlow = combine(
                repository.educationalWhitelist,
                repository.educationalWebsites,
                repository.blockedAttempts,
                repository.totalBlockedAttemptsCount,
                _recentForegroundApp
            ) { eduWhitelist, eduWebsites, attempts, attemptsCount, recentFg ->
                BlockingExtraBundle(eduWhitelist, eduWebsites, attempts, attemptsCount, recentFg)
            }

            val securityExtraFlow = combine(
                repository.securityEvents,
                _tamperAlerts,
                _aiState,
                repository.aiChatMessages,
                StudyLockAccessibilityService.continuousWatchMinutes
            ) { secEvents, tamper, ai, storedChat, continuousWatchMins ->
                val persistedMessages = storedChat.map { entity ->
                    AiChatMessage(
                        id = entity.messageUuid,
                        isUser = entity.isUser,
                        text = entity.text,
                        timestampMillis = entity.timestampMillis,
                        isError = entity.isError,
                        unsupportedReason = entity.unsupportedReason
                    )
                }
                SecurityAiBundle(
                    securityEvents = secEvents,
                    tamperAlerts = tamper,
                    ai = ai.copy(messages = persistedMessages),
                    continuousWatchMinutes = continuousWatchMins
                )
            }

            val deviceFlow = combine(
                _systemSnapshot,
                _usageSnapshot,
                _todayPackageUsage,
                _installedApps,
                _timerState
            ) { sys, usage, pkgUsage, apps, timer ->
                DeviceBundle(sys, usage, pkgUsage, apps, timer)
            }

            val streakAccountFlow = combine(
                repository.dailyStreakRecords,
                repository.unlockedAchievements,
                _accountSession,
                _personalAiConfig,
                _isTestingAiKey
            ) { streakRecords, achievements, session, aiConfig, testingKey ->
                StreakAccountBundle(streakRecords, achievements, session, aiConfig, testingKey)
            }

            combine(
                dataFlow,
                deviceFlow,
                blockingExtraFlow,
                securityExtraFlow,
                streakAccountFlow
            ) { data, device, extra, secAi, sa ->
                val todayKey = ScheduleEvaluator.todayDateKey()
                val completedSessions = data.sessions.filter { it.completed }
                val todayFocusSecs = completedSessions
                    .filter { it.dateKey == todayKey }
                    .sumOf { it.completedSeconds }
                val totalFocusSecs = completedSessions.sumOf { it.completedSeconds }
                val streakSummary = StudyStreakEngine.calculate(
                    sessions = data.sessions,
                    persistedDailyRecords = sa.streakRecords,
                    persistedAchievements = sa.achievements,
                    dailyGoalMinutes = data.prefs.dailyFocusGoalMinutes
                )
                val activeSchedules = ScheduleEvaluator.findActiveSchedules(data.schedules)
                val last7Focus = computeLast7DaysFocus(data.sessions)
                val savedConflicts = RestrictionConflictDetector.detectAllSavedConflicts(
                    data.customRestrictions,
                    data.schedules
                )
                val contentUsageStats = ContentProtectionEngine.computeLocalStats(
                    todayUsageByPackage = device.pkgUsage,
                    educationalWhitelistPackages = extra.educationalWhitelist.map { it.packageName }.toSet(),
                    educationalExceptionsEnabled = data.prefs.contentProtection.educationalExceptionsEnabled,
                    blockedAttempts = extra.blockedAttempts,
                    continuousVideoMinutes = secAi.continuousWatchMinutes
                )

                StudyLockUiState(
                    loadStatus = LoadStatus.Ready,
                    accountSession = sa.session,
                    personalAiConfig = sa.personalAiConfig,
                    isTestingAiKey = sa.isTestingAiKey,
                    streakSummary = streakSummary,
                    preferences = data.prefs,
                    blockerRules = data.rules,
                    focusSessions = data.sessions,
                    schedules = data.schedules,
                    customRestrictions = data.customRestrictions,
                    educationalWhitelist = extra.educationalWhitelist,
                    educationalWebsites = extra.educationalWebsites,
                    blockedAttempts = extra.blockedAttempts,
                    securityEvents = secAi.securityEvents,
                    tamperAlerts = secAi.tamperAlerts,
                    savedRestrictionConflicts = savedConflicts,
                    todayUsageByPackage = device.pkgUsage,
                    recentForegroundApp = extra.recentForegroundApp,
                    activeSchedules = activeSchedules,
                    systemProtection = device.sys,
                    usageSnapshot = device.usage,
                    installedApps = device.apps,
                    timer = device.timer,
                    aiEngine = secAi.ai,
                    todayFocusMinutes = todayFocusSecs / 60,
                    totalFocusMinutes = totalFocusSecs / 60,
                    completedSessionsCount = completedSessions.size,
                    savedMinutes = totalFocusSecs / 60,
                    blockedAttemptsTotal = extra.totalBlockedCount,
                    studyStreakDays = streakSummary.currentStreakDays,
                    last7DaysFocus = last7Focus,
                    activeRuleCount = data.rules.count { it.isEnabled } + data.customRestrictions.count { it.isEnabled },
                    contentUsageStats = contentUsageStats
                )
            }
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            loadStatus = LoadStatus.Error(
                                e.localizedMessage ?: "Error observing local data."
                            )
                        )
                    }
                }
                .collect { nextState ->
                    _uiState.value = nextState
                }
        }
    }

    fun refreshSystemStatus() {
        viewModelScope.launch {
            val prefs = repository.userPreferences.first()
            val sys = systemMonitor.queryProtectionSnapshot()
            _systemSnapshot.value = sys
            _usageSnapshot.value = systemMonitor.queryRealUsageStats()
            _todayPackageUsage.value = systemMonitor.queryTodayUsageByPackage()
            _recentForegroundApp.value = systemMonitor.queryRecentForegroundApp()

            _tamperAlerts.value = TamperProtectionManager.evaluateAndAlert(
                context = getApplication(),
                repository = repository,
                prefs = prefs,
                snapshot = sys
            )

            // Refresh pending capability preview if a draft is open
            _aiState.value.pendingDraft?.let { draft ->
                _aiState.update {
                    it.copy(pendingCapability = executionEngine.previewCapability(draft, sys))
                }
            }
        }
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = systemMonitor.loadInstalledLauncherApps()
        }
    }

    // --- Personal Gemini API Key Configuration (BYOK, Android Keystore Encrypted, Local Only) ---

    fun saveAndTestPersonalApiKey(
        rawKey: String,
        onCompleted: (AiApiConnectionStatus, String) -> Unit
    ) {
        val cleanKey = rawKey.trim()
        if (!PersonalGeminiKeyVault.isPlausibleKeyFormat(cleanKey)) {
            onCompleted(AiApiConnectionStatus.INVALID_KEY, "Invalid Gemini API key format.")
            return
        }
        viewModelScope.launch {
            _isTestingAiKey.value = true
            personalKeyVault.saveApiKey(cleanKey, AiApiConnectionStatus.SAVED_UNVERIFIED)
            _personalAiConfig.value = personalKeyVault.getSnapshot()
            when (val res = PersonalGeminiApiClient.testApiKeyConnection(cleanKey)) {
                is GeminiApiCallResult.Success -> {
                    personalKeyVault.updateConnectionStatus(AiApiConnectionStatus.CONNECTED, "")
                    _personalAiConfig.value = personalKeyVault.getSnapshot()
                    _isTestingAiKey.value = false
                    onCompleted(AiApiConnectionStatus.CONNECTED, "")
                }

                is GeminiApiCallResult.Failure -> {
                    personalKeyVault.updateConnectionStatus(res.status, res.detail)
                    _personalAiConfig.value = personalKeyVault.getSnapshot()
                    _isTestingAiKey.value = false
                    onCompleted(res.status, res.detail)
                }
            }
        }
    }

    fun testSavedPersonalApiKey(
        onCompleted: (AiApiConnectionStatus, String) -> Unit
    ) {
        val savedKey = personalKeyVault.getDecryptedApiKey()
        if (savedKey.isNullOrBlank()) {
            _personalAiConfig.value = personalKeyVault.getSnapshot()
            onCompleted(AiApiConnectionStatus.NOT_CONFIGURED, "")
            return
        }
        viewModelScope.launch {
            _isTestingAiKey.value = true
            when (val res = PersonalGeminiApiClient.testApiKeyConnection(savedKey)) {
                is GeminiApiCallResult.Success -> {
                    personalKeyVault.updateConnectionStatus(AiApiConnectionStatus.CONNECTED, "")
                    _personalAiConfig.value = personalKeyVault.getSnapshot()
                    _isTestingAiKey.value = false
                    onCompleted(AiApiConnectionStatus.CONNECTED, "")
                }

                is GeminiApiCallResult.Failure -> {
                    personalKeyVault.updateConnectionStatus(res.status, res.detail)
                    _personalAiConfig.value = personalKeyVault.getSnapshot()
                    _isTestingAiKey.value = false
                    onCompleted(res.status, res.detail)
                }
            }
        }
    }

    fun removePersonalApiKey() {
        personalKeyVault.removeApiKey()
        _personalAiConfig.value = personalKeyVault.getSnapshot()
        _aiState.update {
            it.copy(
                pendingDraft = null,
                pendingConflicts = emptyList(),
                pendingCapability = null
            )
        }
    }

    // --- Account & Study Streak Actions ---

    fun updateAccountSession(updated: UserAccountSession) {
        _accountSession.value = updated
        viewModelScope.launch {
            syncProfileToCloudIfEligible()
        }
    }

    fun setDailyFocusGoal(minutes: Int) {
        val clamped = minutes.coerceIn(10, 480)
        viewModelScope.launch {
            repository.setDailyFocusGoalMinutes(clamped)
            persistStreakAndAchievementsAfterSession(
                dateKey = ScheduleEvaluator.todayDateKey(),
                dailyGoalMinutes = clamped
            )
        }
    }

    fun applyYesterdayStreakRecovery(onResult: (Boolean) -> Unit) {
        val summary = _uiState.value.streakSummary
        if (!summary.canRecoverYesterday || summary.yesterdayDateKey.isBlank()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val yesterdayKey = summary.yesterdayDateKey
            val goal = summary.dailyGoalMinutes
            repository.upsertDailyStreakRecord(
                DailyStreakRecordEntity(
                    dateKey = yesterdayKey,
                    completedMinutes = 0,
                    dailyGoalMinutes = goal,
                    goalMet = true,
                    usedRecovery = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            if (firestoreSync.isCloudSyncAvailableFor(userId)) {
                firestoreSync.syncStreakDay(
                    dateKey = yesterdayKey,
                    completedMinutes = 0,
                    goalMinutes = goal,
                    goalMet = true,
                    recoveryUsed = true
                )
            }
            syncProfileToCloudIfEligible()
            onResult(true)
        }
    }

    private suspend fun persistStreakAndAchievementsAfterSession(
        dateKey: String,
        dailyGoalMinutes: Int
    ) {
        val sessions = repository.focusSessions.first()
        val persistedDays = repository.dailyStreakRecords.first()
        val persistedAchievements = repository.unlockedAchievements.first()
        val summary = StudyStreakEngine.calculate(
            sessions = sessions,
            persistedDailyRecords = persistedDays,
            persistedAchievements = persistedAchievements,
            dailyGoalMinutes = dailyGoalMinutes
        )

        val dayCompletedMinutes = sessions
            .filter { it.completed && it.dateKey == dateKey }
            .sumOf { (it.completedSeconds / 60).coerceAtLeast(1) }
        val existingDay = persistedDays.firstOrNull { it.dateKey == dateKey }
        val dayGoalMet = dayCompletedMinutes >= dailyGoalMinutes || existingDay?.usedRecovery == true
        val now = System.currentTimeMillis()

        repository.upsertDailyStreakRecord(
            DailyStreakRecordEntity(
                dateKey = dateKey,
                completedMinutes = dayCompletedMinutes,
                dailyGoalMinutes = dailyGoalMinutes,
                goalMet = dayGoalMet,
                usedRecovery = existingDay?.usedRecovery == true,
                updatedAtMillis = now
            )
        )

        if (firestoreSync.isCloudSyncAvailableFor(userId)) {
            firestoreSync.syncStreakDay(
                dateKey = dateKey,
                completedMinutes = dayCompletedMinutes,
                goalMinutes = dailyGoalMinutes,
                goalMet = dayGoalMet,
                recoveryUsed = existingDay?.usedRecovery == true
            )
        }

        for (badge in summary.newlyUnlockedBadgeIds) {
            repository.unlockAchievementIfAbsent(badge.id, now)
            if (firestoreSync.isCloudSyncAvailableFor(userId)) {
                firestoreSync.syncAchievement(badge.id, now)
            }
        }

        syncProfileToCloudIfEligible()
    }

    private suspend fun syncProfileToCloudIfEligible() {
        if (!firestoreSync.isCloudSyncAvailableFor(userId)) return
        val session = _accountSession.value
        val prefs = repository.userPreferences.first()
        val sessions = repository.focusSessions.first()
        val days = repository.dailyStreakRecords.first()
        val ach = repository.unlockedAchievements.first()
        val streak = StudyStreakEngine.calculate(
            sessions = sessions,
            persistedDailyRecords = days,
            persistedAchievements = ach,
            dailyGoalMinutes = prefs.dailyFocusGoalMinutes
        )
        firestoreSync.syncUserProfile(
            fullName = session.fullName,
            email = session.email,
            photoUri = session.photoUri,
            dailyGoalMinutes = prefs.dailyFocusGoalMinutes,
            languageCode = if (prefs.language == AppLanguage.BN) "bn" else "en",
            currentStreak = streak.currentStreakDays,
            longestStreak = streak.longestStreakDays,
            totalStudyDays = streak.totalStudyDays,
            totalFocusMinutes = streak.totalCompletedFocusMinutes
        )
    }

    // --- Personal AI Assistant & Restriction Actions ---

    fun submitAiCommand(rawCommand: String) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty() || _aiState.value.isThinking) return
        if (!_personalAiConfig.value.isAiUnlocked) return

        val personalKey = personalKeyVault.getDecryptedApiKey()
        if (personalKey.isNullOrBlank()) {
            _personalAiConfig.value = personalKeyVault.getSnapshot()
            return
        }

        val currentUi = _uiState.value
        val priorHistory = currentUi.aiEngine.messages

        _aiState.update {
            it.copy(
                isThinking = true,
                pendingDraft = null,
                pendingConflicts = emptyList(),
                pendingCapability = null,
                lastActivatedSummary = null
            )
        }

        viewModelScope.launch {
            repository.insertAiChatMessage(
                AiChatMessageEntity(
                    messageUuid = UUID.randomUUID().toString(),
                    isUser = true,
                    text = trimmed,
                    timestampMillis = System.currentTimeMillis()
                )
            )

            val existingSummaries = currentUi.customRestrictions
                .filter { it.isEnabled }
                .map { "${it.title} (${it.restrictionType}: ${it.targetsCsv})" }

            val reportContext = StudyReportContext(
                todayFocusMinutes = currentUi.todayFocusMinutes,
                dailyGoalMinutes = currentUi.preferences.dailyFocusGoalMinutes,
                todayScreenTimeMinutes = currentUi.usageSnapshot.todayScreenTimeMinutes,
                weeklyScreenTimeMinutes = currentUi.usageSnapshot.weeklyScreenTimeMinutes,
                currentStreakDays = currentUi.studyStreakDays,
                blockedAttemptsTotal = currentUi.blockedAttemptsTotal,
                activeRuleCount = currentUi.activeRuleCount
            )

            when (
                val outcome = personalAiEngine.processMessage(
                    message = trimmed,
                    personalApiKey = personalKey,
                    preferredLanguage = currentUi.preferences.language,
                    recentHistory = priorHistory,
                    existingRuleSummaries = existingSummaries,
                    reportContext = reportContext
                )
            ) {
                is PersonalAiOutcome.StudyReply -> {
                    repository.insertAiChatMessage(
                        AiChatMessageEntity(
                            messageUuid = UUID.randomUUID().toString(),
                            isUser = false,
                            text = outcome.replyText,
                            timestampMillis = System.currentTimeMillis()
                        )
                    )
                    _aiState.update { it.copy(isThinking = false) }
                }

                is PersonalAiOutcome.RestrictionProposal -> {
                    val sys = systemMonitor.queryProtectionSnapshot()
                    val conflicts = RestrictionConflictDetector.detectConflicts(
                        candidate = outcome.draft,
                        existingRestrictions = _uiState.value.customRestrictions,
                        existingSchedules = _uiState.value.schedules
                    )
                    val capability = executionEngine.previewCapability(outcome.draft, sys)

                    repository.insertAiChatMessage(
                        AiChatMessageEntity(
                            messageUuid = UUID.randomUUID().toString(),
                            isUser = false,
                            text = outcome.assistantMessage,
                            timestampMillis = System.currentTimeMillis()
                        )
                    )
                    _aiState.update {
                        it.copy(
                            isThinking = false,
                            pendingDraft = outcome.draft,
                            pendingConflicts = conflicts,
                            pendingCapability = capability
                        )
                    }
                }

                is PersonalAiOutcome.UnsupportedOrClarification -> {
                    repository.insertAiChatMessage(
                        AiChatMessageEntity(
                            messageUuid = UUID.randomUUID().toString(),
                            isUser = false,
                            text = outcome.assistantMessage,
                            unsupportedReason = outcome.reason.ifBlank { null },
                            timestampMillis = System.currentTimeMillis()
                        )
                    )
                    _aiState.update { it.copy(isThinking = false) }
                }

                is PersonalAiOutcome.Error -> {
                    if (outcome.status == AiApiConnectionStatus.INVALID_KEY ||
                        outcome.status == AiApiConnectionStatus.QUOTA_EXCEEDED ||
                        outcome.status == AiApiConnectionStatus.RATE_LIMITED
                    ) {
                        personalKeyVault.updateConnectionStatus(outcome.status, outcome.message)
                        _personalAiConfig.value = personalKeyVault.getSnapshot()
                    }
                    repository.insertAiChatMessage(
                        AiChatMessageEntity(
                            messageUuid = UUID.randomUUID().toString(),
                            isUser = false,
                            text = outcome.message,
                            isError = true,
                            timestampMillis = System.currentTimeMillis()
                        )
                    )
                    _aiState.update { it.copy(isThinking = false) }
                }
            }
        }
    }

    fun clearAiChatHistory() {
        viewModelScope.launch {
            repository.clearAiChatHistory()
            _aiState.update {
                it.copy(
                    pendingDraft = null,
                    pendingConflicts = emptyList(),
                    pendingCapability = null,
                    lastActivatedSummary = null
                )
            }
        }
    }

    fun updatePendingDraft(editedDraft: RestrictionDraft): String? {
        val lang = _uiState.value.preferences.language
        val validation = RestrictionValidator.validate(editedDraft, lang)
        if (!validation.isValid || validation.sanitizedDraft == null) {
            return validation.errorMessage
        }
        val clean = validation.sanitizedDraft
        val conflicts = RestrictionConflictDetector.detectConflicts(
            candidate = clean,
            existingRestrictions = _uiState.value.customRestrictions,
            existingSchedules = _uiState.value.schedules
        )
        val capability = executionEngine.previewCapability(clean, _systemSnapshot.value)
        _aiState.update {
            it.copy(
                pendingDraft = clean,
                pendingConflicts = conflicts,
                pendingCapability = capability
            )
        }
        return null
    }

    fun cancelPendingDraft() {
        _aiState.update {
            it.copy(
                pendingDraft = null,
                pendingConflicts = emptyList(),
                pendingCapability = null
            )
        }
    }

    fun confirmPendingDraft(onCompleted: (CustomRestrictionEntity) -> Unit = {}) {
        val draft = _aiState.value.pendingDraft ?: return
        viewModelScope.launch {
            val lang = _uiState.value.preferences.language
            val saved = executionEngine.executeAndSave(draft, lang)
            repository.insertAiChatMessage(
                AiChatMessageEntity(
                    messageUuid = UUID.randomUUID().toString(),
                    isUser = false,
                    text = "${saved.title} — ${saved.executionNote}",
                    timestampMillis = System.currentTimeMillis()
                )
            )
            _aiState.update {
                it.copy(
                    pendingDraft = null,
                    pendingConflicts = emptyList(),
                    pendingCapability = null,
                    lastActivatedSummary = saved.executionNote
                )
            }
            if (firestoreSync.isCloudSyncAvailableFor(userId)) {
                firestoreSync.syncRestrictionRule(
                    ruleId = saved.id,
                    title = saved.title,
                    restrictionType = saved.restrictionType,
                    targets = saved.targetsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    enabled = saved.isEnabled
                )
            }
            refreshSystemStatus()
            onCompleted(saved)
        }
    }

    fun saveEditedSavedRestriction(
        editedDraft: RestrictionDraft,
        onError: (String) -> Unit,
        onSaved: () -> Unit
    ) {
        val lang = _uiState.value.preferences.language
        val validation = RestrictionValidator.validate(editedDraft, lang)
        if (!validation.isValid || validation.sanitizedDraft == null) {
            onError(validation.errorMessage ?: "Invalid rule parameters.")
            return
        }
        viewModelScope.launch {
            val saved = executionEngine.executeAndSave(validation.sanitizedDraft, lang)
            if (firestoreSync.isCloudSyncAvailableFor(userId)) {
                firestoreSync.syncRestrictionRule(
                    ruleId = saved.id,
                    title = saved.title,
                    restrictionType = saved.restrictionType,
                    targets = saved.targetsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    enabled = saved.isEnabled
                )
            }
            refreshSystemStatus()
            onSaved()
        }
    }

    fun toggleCustomRestriction(restriction: CustomRestrictionEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.setCustomRestrictionEnabled(restriction.id, enabled)
            if (firestoreSync.isCloudSyncAvailableFor(userId)) {
                firestoreSync.syncRestrictionRule(
                    ruleId = restriction.id,
                    title = restriction.title,
                    restrictionType = restriction.restrictionType,
                    targets = restriction.targetsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    enabled = enabled
                )
            }
            repository.recordSecurityEvent(
                eventType = SecurityEventType.RESTRICTION_CHANGED,
                title = if (enabled) "Restriction Enabled: ${restriction.title}" else "Restriction Paused: ${restriction.title}",
                details = "Rule status changed via My Restrictions.",
                severity = SecurityEventSeverity.INFO
            )
        }
    }

    fun deleteCustomRestriction(restriction: CustomRestrictionEntity) {
        viewModelScope.launch {
            repository.deleteCustomRestriction(restriction)
            if (firestoreSync.isCloudSyncAvailableFor(userId)) {
                firestoreSync.deleteSyncedRestriction(restriction.id)
            }
            repository.recordSecurityEvent(
                eventType = SecurityEventType.RESTRICTION_CHANGED,
                title = "Restriction Deleted: ${restriction.title}",
                details = "Removed custom restriction rule.",
                severity = SecurityEventSeverity.INFO
            )
        }
    }

    fun dismissAiActivatedBanner() {
        _aiState.update { it.copy(lastActivatedSummary = null) }
    }

    // --- Existing Blocker Actions ---

    fun toggleBlockerRule(ruleId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleRule(ruleId, enabled)
        }
    }

    fun addCustomApp(appName: String, packageName: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val inserted = repository.addCustomAppRule(appName, packageName)
            onResult(inserted)
        }
    }

    fun addWebsiteDomain(rawDomain: String, onResult: (WebsiteAddResult) -> Unit) {
        viewModelScope.launch {
            val normalized = StudyLockRepository.normalizeDomain(rawDomain)
            if (normalized == null) {
                onResult(WebsiteAddResult.Invalid)
                return@launch
            }
            val inserted = repository.addWebsiteRule(normalized)
            onResult(if (inserted) WebsiteAddResult.Added else WebsiteAddResult.Duplicate)
        }
    }

    fun deleteCustomRule(ruleId: Long) {
        viewModelScope.launch {
            repository.deleteCustomRule(ruleId)
        }
    }

    fun toggleQuickSelectApp(appName: String, packageName: String, enable: Boolean) {
        viewModelScope.launch {
            val existing = _uiState.value.blockerRules.firstOrNull {
                it.ruleType == BlockerRuleType.CUSTOM_APP &&
                    it.target.equals(packageName, ignoreCase = true)
            }
            if (existing != null) {
                repository.toggleRule(existing.id, enable)
            } else if (enable) {
                repository.addCustomAppRule(appName, packageName)
            }
        }
    }

    fun addEducationalApp(appName: String, packageName: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val inserted = repository.addEducationalApp(appName, packageName)
            onResult(inserted)
        }
    }

    fun removeEducationalApp(id: Long) {
        viewModelScope.launch {
            repository.removeEducationalApp(id)
        }
    }

    fun addEducationalWebsite(rawDomain: String, onResult: (WebsiteAddResult) -> Unit) {
        viewModelScope.launch {
            val normalized = StudyLockRepository.normalizeDomain(rawDomain)
            if (normalized == null) {
                onResult(WebsiteAddResult.Invalid)
                return@launch
            }
            val inserted = repository.addEducationalWebsite(normalized)
            onResult(if (inserted) WebsiteAddResult.Added else WebsiteAddResult.Duplicate)
        }
    }

    fun removeEducationalWebsite(id: Long) {
        viewModelScope.launch {
            repository.removeEducationalWebsite(id)
        }
    }

    // --- Alternative Security Actions (Local VPN DNS Filter & Uninstall Guard) ---

    fun startLocalVpn() {
        viewModelScope.launch {
            repository.setVpnDesiredActive(true)
            StudyLockVpnService.start(getApplication())
            delay(350L)
            refreshSystemStatus()
        }
    }

    fun stopLocalVpn() {
        viewModelScope.launch {
            repository.setVpnDesiredActive(false)
            StudyLockVpnService.stop(getApplication())
            delay(350L)
            refreshSystemStatus()
        }
    }

    fun setUninstallRestriction(enabled: Boolean) {
        viewModelScope.launch {
            repository.setUninstallRestrictionEnabled(enabled)
            repository.recordSecurityEvent(
                eventType = SecurityEventType.UNINSTALL_RESTRICTION_CHANGED,
                title = if (enabled) "Uninstall Guard Enabled" else "Uninstall Guard Disabled",
                details = if (enabled) {
                    "Uninstall & Force-Stop Guard enabled for Study Lock."
                } else {
                    "Uninstall & Force-Stop Guard disabled by owner."
                },
                severity = if (enabled) SecurityEventSeverity.INFO else SecurityEventSeverity.WARNING
            )
            refreshSystemStatus()
        }
    }

    fun deactivateUninstallAdmin() {
        viewModelScope.launch {
            val removed = systemMonitor.deactivateUninstallAdmin()
            repository.setUninstallRestrictionEnabled(false)
            if (removed) {
                repository.recordSecurityEvent(
                    eventType = SecurityEventType.UNINSTALL_RESTRICTION_CHANGED,
                    title = "Uninstall Lock Removed by Owner",
                    details = "Owner deactivated Android OS Uninstall Lock and Uninstall Guard from Study Lock.",
                    severity = SecurityEventSeverity.WARNING
                )
            }
            delay(250L)
            refreshSystemStatus()
        }
    }

    // --- Advanced Content Protection Actions ---

    fun updateContentProtectionSettings(settings: ContentProtectionSettings) {
        viewModelScope.launch {
            repository.updateContentProtectionSettings(settings)
            repository.recordSecurityEvent(
                eventType = SecurityEventType.RESTRICTION_CHANGED,
                title = "Content Protection Updated",
                details = "Safe Browsing: ${if (settings.safeBrowsingEnabled) "On" else "Off"}, " +
                    "Daily Video: ${if (settings.dailyVideoLimitEnabled) "${settings.dailyVideoLimitMinutes}m" else "Off"}, " +
                    "Continuous Video: ${if (settings.continuousVideoLimitEnabled) "${settings.continuousVideoLimitMinutes}m" else "Off"}, " +
                    "Social Limit: ${if (settings.socialMediaLimitEnabled) "${settings.socialMediaLimitMinutes}m" else "Off"}.",
                severity = SecurityEventSeverity.INFO
            )
        }
    }

    fun sendTestVideoWarning(): Boolean {
        val lang = _uiState.value.preferences.language
        return ContentProtectionNotifier.sendTestWarningNotification(getApplication(), lang)
    }

    // --- Existing Focus Timer Actions ---

    fun selectFocusPreset(preset: FocusPreset) {
        if (_timerState.value.isRunning || _timerState.value.isPaused) return
        val minutes = if (preset == FocusPreset.CUSTOM) _timerState.value.customMinutes else preset.minutes
        _timerState.update {
            it.copy(
                selectedPreset = preset,
                totalSeconds = minutes * 60,
                remainingSeconds = minutes * 60,
                justCompletedBanner = false
            )
        }
    }

    fun setCustomMinutes(minutes: Int) {
        if (_timerState.value.isRunning || _timerState.value.isPaused) return
        val clamped = minutes.coerceIn(5, 240)
        _timerState.update {
            it.copy(
                selectedPreset = FocusPreset.CUSTOM,
                customMinutes = clamped,
                totalSeconds = clamped * 60,
                remainingSeconds = clamped * 60,
                justCompletedBanner = false
            )
        }
    }

    fun adjustCustomMinutes(deltaMinutes: Int) {
        if (_timerState.value.isRunning || _timerState.value.isPaused) return
        val base = _timerState.value.activeMinutesTarget
        setCustomMinutes(base + deltaMinutes)
    }

    fun claimAppRegainPass(
        packageName: String,
        appLabel: String,
        minutes: Int,
        onResult: (Boolean) -> Unit = {}
    ) {
        val prefs = _uiState.value.preferences
        if (prefs.strictModeActive || _timerState.value.isRunning) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val granted = repository.startRegainPass(packageName, appLabel, minutes)
            if (granted) {
                repository.recordSecurityEvent(
                    eventType = SecurityEventType.RESTRICTION_CHANGED,
                    title = "Time Regain Pass Activated",
                    details = "$appLabel temporarily unlocked for ${minutes}m using earned Focus Regain time.",
                    severity = SecurityEventSeverity.INFO
                )
            }
            onResult(granted)
        }
    }

    fun endActiveRegainPass(refundUnused: Boolean = true) {
        viewModelScope.launch {
            repository.endRegainPass(refundUnusedMinutes = refundUnused)
        }
    }

    fun setSessionStrictMode(enabled: Boolean) {
        if (_timerState.value.isRunning) return
        _timerState.update { it.copy(strictLockEnabled = enabled) }
    }

    fun startFocusSession(forceStrictMode: Boolean = false) {
        val current = _timerState.value
        val targetMinutes = current.activeMinutesTarget
        val totalSecs = targetMinutes * 60
        val useStrict = forceStrictMode || current.strictLockEnabled
        val now = System.currentTimeMillis()
        val endAt = now + totalSecs * 1000L

        viewModelScope.launch {
            // Re-lock any active Time Regain pass cleanly when a Focus Session begins
            repository.endRegainPass(refundUnusedMinutes = true)
            repository.saveActiveFocusSession(
                PersistedFocusSession(
                    presetKey = current.selectedPreset.key,
                    totalSeconds = totalSecs,
                    startedAtMillis = now,
                    endAtMillis = endAt,
                    strictLockEnabled = useStrict
                )
            )
            if (useStrict) {
                repository.setStrictMode(true, endAt)
            }
            refreshSystemStatus()
        }

        _timerState.value = current.copy(
            strictLockEnabled = useStrict,
            isRunning = true,
            isPaused = false,
            totalSeconds = totalSecs,
            remainingSeconds = totalSecs,
            startedAtMillis = now,
            justCompletedBanner = false
        )
        launchTicker()
    }

    fun pauseFocusSession() {
        val current = _timerState.value
        if (!current.isRunning || current.strictLockEnabled) return
        timerJob?.cancel()
        _timerState.update { it.copy(isRunning = false, isPaused = true) }
    }

    fun resumeFocusSession() {
        val current = _timerState.value
        if (!current.isPaused) return
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            repository.saveActiveFocusSession(
                PersistedFocusSession(
                    presetKey = current.selectedPreset.key,
                    totalSeconds = current.totalSeconds,
                    startedAtMillis = if (current.startedAtMillis > 0L) current.startedAtMillis else now,
                    endAtMillis = now + current.remainingSeconds * 1000L,
                    strictLockEnabled = current.strictLockEnabled
                )
            )
        }
        _timerState.update { it.copy(isRunning = true, isPaused = false) }
        launchTicker()
    }

    fun endFocusSessionEarly() {
        timerJob?.cancel()
        val current = _timerState.value
        val elapsedSeconds = (current.totalSeconds - current.remainingSeconds).coerceAtLeast(0)
        val resetSecs = current.activeMinutesTarget * 60

        viewModelScope.launch {
            repository.saveActiveFocusSession(null)
            if (elapsedSeconds >= 60 && current.startedAtMillis > 0L) {
                repository.recordFocusSession(
                    FocusSessionEntity(
                        modeKey = current.selectedPreset.key,
                        plannedMinutes = current.activeMinutesTarget,
                        completedSeconds = elapsedSeconds,
                        isStrictMode = current.strictLockEnabled,
                        completed = false,
                        dateKey = ScheduleEvaluator.todayDateKey(),
                        startedAtMillis = current.startedAtMillis,
                        endedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            if (current.strictLockEnabled) {
                repository.setStrictMode(false)
            }
            refreshSystemStatus()
        }

        _timerState.update {
            it.copy(
                isRunning = false,
                isPaused = false,
                totalSeconds = resetSecs,
                remainingSeconds = resetSecs,
                startedAtMillis = 0L,
                justCompletedBanner = false
            )
        }
    }

    fun dismissCompletedBanner() {
        _timerState.update { it.copy(justCompletedBanner = false) }
    }

    private fun launchTicker() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_timerState.value.isRunning && _timerState.value.remainingSeconds > 0) {
                delay(1_000L)
                val nextRemaining = (_timerState.value.remainingSeconds - 1).coerceAtLeast(0)
                if (nextRemaining == 0) {
                    completeFocusSession()
                    break
                } else {
                    _timerState.update { it.copy(remainingSeconds = nextRemaining) }
                }
            }
        }
    }

    private suspend fun completeFocusSession() {
        val current = _timerState.value
        val now = System.currentTimeMillis()
        repository.saveActiveFocusSession(null)
        val dateKey = ScheduleEvaluator.todayDateKey(now)
        repository.recordFocusSession(
            FocusSessionEntity(
                modeKey = current.selectedPreset.key,
                plannedMinutes = current.activeMinutesTarget,
                completedSeconds = current.totalSeconds,
                isStrictMode = current.strictLockEnabled,
                completed = true,
                dateKey = dateKey,
                startedAtMillis = if (current.startedAtMillis > 0L) current.startedAtMillis else now,
                endedAtMillis = now
            )
        )
        repository.addRegainedMinutes(
            TimeRegainCalculator.earnedRegainMinutesForFocus(current.activeMinutesTarget)
        )
        val dailyGoal = _uiState.value.preferences.dailyFocusGoalMinutes
        persistStreakAndAchievementsAfterSession(
            dateKey = dateKey,
            dailyGoalMinutes = dailyGoal
        )
        if (current.strictLockEnabled) {
            repository.setStrictMode(false)
        }
        val resetSecs = current.activeMinutesTarget * 60
        _timerState.update {
            it.copy(
                isRunning = false,
                isPaused = false,
                totalSeconds = resetSecs,
                remainingSeconds = resetSecs,
                startedAtMillis = 0L,
                justCompletedBanner = true
            )
        }
        refreshSystemStatus()
    }

    // --- Existing Schedule Actions ---

    fun addSchedule(
        title: String,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
        isDaily: Boolean,
        daysMask: Int,
        isStrictMode: Boolean
    ) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.addSchedule(
                ScheduleEntity(
                    title = trimmed,
                    startHour = startHour.coerceIn(0, 23),
                    startMinute = startMinute.coerceIn(0, 59),
                    endHour = endHour.coerceIn(0, 23),
                    endMinute = endMinute.coerceIn(0, 59),
                    isDaily = isDaily,
                    daysMask = if (isDaily) 127 else daysMask.coerceAtLeast(1),
                    isStrictMode = isStrictMode,
                    isEnabled = true
                )
            )
        }
    }

    fun toggleSchedule(scheduleId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleSchedule(scheduleId, enabled)
        }
    }

    fun deleteSchedule(schedule: ScheduleEntity) {
        viewModelScope.launch {
            repository.deleteSchedule(schedule)
        }
    }

    // --- Preferences & PIN Security Actions ---

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguage(language)
            syncProfileToCloudIfEligible()
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDarkMode(enabled)
        }
    }

    fun enableStrictMode(durationMinutes: Int = 60) {
        viewModelScope.launch {
            val until = System.currentTimeMillis() + durationMinutes * 60_000L
            repository.setStrictMode(true, until)
            repository.recordSecurityEvent(
                eventType = SecurityEventType.STRICT_MODE_CHANGED,
                title = "Strict Focus Mode Activated",
                details = "Strict Focus protection locked for $durationMinutes minutes.",
                severity = SecurityEventSeverity.INFO
            )
            refreshSystemStatus()
        }
    }

    fun disableStrictMode() {
        viewModelScope.launch {
            repository.setStrictMode(false, 0L)
            repository.recordSecurityEvent(
                eventType = SecurityEventType.STRICT_MODE_CHANGED,
                title = "Strict Focus Mode Ended",
                details = "Strict Focus Mode was unlocked by the owner.",
                severity = SecurityEventSeverity.INFO
            )
            refreshSystemStatus()
        }
    }

    fun verifyPin(pinInput: String): Boolean {
        val prefs = _uiState.value.preferences
        return PinSecurityHelper.verifySecret(pinInput, prefs.pinHash, prefs.pinSalt)
    }

    fun saveNewPin(pin: String, onRecoveryGenerated: (String) -> Unit) {
        viewModelScope.launch {
            val recoveryCode = repository.savePin(pin)
            repository.recordSecurityEvent(
                eventType = SecurityEventType.PIN_CHANGED,
                title = "Owner PIN Enabled",
                details = "PIN hash protected with Android Keystore AES-GCM vault.",
                severity = SecurityEventSeverity.INFO
            )
            onRecoveryGenerated(recoveryCode)
        }
    }

    fun removePin() {
        viewModelScope.launch {
            repository.clearPinAndStrictMode()
            repository.recordSecurityEvent(
                eventType = SecurityEventType.PIN_CHANGED,
                title = "Owner PIN Removed",
                details = "Owner PIN protection and Strict Mode were cleared.",
                severity = SecurityEventSeverity.WARNING
            )
        }
    }

    fun attemptEmergencyRecovery(rawCode: String, onResult: (Boolean) -> Unit) {
        val prefs = _uiState.value.preferences
        val normalized = rawCode.trim().replace("-", "").replace(" ", "").uppercase(Locale.US)
        val valid = PinSecurityHelper.verifySecret(
            normalized,
            prefs.recoveryCodeHash,
            prefs.recoveryCodeSalt
        )
        if (valid) {
            viewModelScope.launch {
                timerJob?.cancel()
                StudyLockUninstallAdminReceiver.removeActiveAdmin(getApplication())
                repository.clearPinAndStrictMode()
                repository.saveActiveFocusSession(null)
                repository.recordSecurityEvent(
                    eventType = SecurityEventType.EMERGENCY_RECOVERY_USED,
                    title = "Emergency Recovery Used",
                    details = "Owner PIN, Strict Mode, active focus lock, and Uninstall Restriction were cleared using the recovery key.",
                    severity = SecurityEventSeverity.WARNING
                )
                refreshSystemStatus()
                val resetSecs = _timerState.value.activeMinutesTarget * 60
                _timerState.update {
                    it.copy(
                        strictLockEnabled = false,
                        isRunning = false,
                        isPaused = false,
                        totalSeconds = resetSecs,
                        remainingSeconds = resetSecs,
                        startedAtMillis = 0L
                    )
                }
                onResult(true)
            }
        } else {
            onResult(false)
        }
    }

    private fun computeLast7DaysFocus(sessions: List<FocusSessionEntity>): List<DailyFocusPoint> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayFormat = SimpleDateFormat("EEE", Locale.US)
        val byDate = sessions.groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.completedSeconds } / 60 }

        val cal = Calendar.getInstance()
        val now = System.currentTimeMillis()
        return (6 downTo 0).map { daysAgo ->
            cal.timeInMillis = now
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            val d = Date(cal.timeInMillis)
            val key = dateFormat.format(d)
            DailyFocusPoint(
                dateKey = key,
                dayShortLabel = dayFormat.format(d),
                focusMinutes = byDate[key] ?: 0
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        vpnObserverJob?.cancel()
    }
}

enum class WebsiteAddResult {
    Added,
    Invalid,
    Duplicate
}

private data class DataBundle(
    val prefs: UserPreferences,
    val rules: List<BlockerRuleEntity>,
    val sessions: List<FocusSessionEntity>,
    val schedules: List<ScheduleEntity>,
    val customRestrictions: List<CustomRestrictionEntity>
)

private data class DeviceBundle(
    val sys: SystemProtectionSnapshot,
    val usage: RealUsageSnapshot,
    val pkgUsage: Map<String, Int>,
    val apps: List<InstalledAppInfo>,
    val timer: FocusTimerState
)

private data class BlockingExtraBundle(
    val educationalWhitelist: List<EducationalAppEntity>,
    val educationalWebsites: List<EducationalWebsiteEntity>,
    val blockedAttempts: List<BlockedAttemptEntity>,
    val totalBlockedCount: Int,
    val recentForegroundApp: ForegroundAppEvent?
)

private data class SecurityAiBundle(
    val securityEvents: List<SecurityEventEntity>,
    val tamperAlerts: TamperAlertSummary,
    val ai: AiEngineUiState,
    val continuousWatchMinutes: Int
)

private data class StreakAccountBundle(
    val streakRecords: List<DailyStreakRecordEntity>,
    val achievements: List<AchievementEntity>,
    val session: UserAccountSession,
    val personalAiConfig: PersonalAiConfigSnapshot,
    val isTestingAiKey: Boolean
)
