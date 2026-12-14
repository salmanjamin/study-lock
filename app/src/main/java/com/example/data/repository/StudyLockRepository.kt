package com.example.data.repository

import com.example.data.local.AchievementDao
import com.example.data.local.AchievementEntity
import com.example.data.local.AiChatDao
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.BlockedAttemptDao
import com.example.data.local.BlockedAttemptEntity
import com.example.data.local.BlockerRuleDao
import com.example.data.local.BlockerRuleEntity
import com.example.data.local.BlockerRuleType
import com.example.data.local.BuiltInRuleKeys
import com.example.data.local.CustomRestrictionDao
import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.DailyStreakDao
import com.example.data.local.DailyStreakRecordEntity
import com.example.data.local.EducationalAppDao
import com.example.data.local.EducationalAppEntity
import com.example.data.local.EducationalWebsiteDao
import com.example.data.local.EducationalWebsiteEntity
import com.example.data.local.FocusSessionDao
import com.example.data.local.FocusSessionEntity
import com.example.data.local.ScheduleDao
import com.example.data.local.ScheduleEntity
import com.example.data.local.SecurityEventDao
import com.example.data.local.SecurityEventEntity
import com.example.data.local.SecurityEventSeverity
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ContentProtectionSettings
import com.example.data.preferences.PersistedFocusSession
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.UserPreferences
import com.example.system.ScheduleEvaluator
import kotlinx.coroutines.flow.Flow

class StudyLockRepository(
    private val blockerRuleDao: BlockerRuleDao,
    private val focusSessionDao: FocusSessionDao,
    private val scheduleDao: ScheduleDao,
    private val customRestrictionDao: CustomRestrictionDao,
    private val educationalAppDao: EducationalAppDao,
    private val blockedAttemptDao: BlockedAttemptDao,
    private val educationalWebsiteDao: EducationalWebsiteDao,
    private val securityEventDao: SecurityEventDao,
    private val settingsDataStore: SettingsDataStore,
    private val dailyStreakDao: DailyStreakDao? = null,
    private val achievementDao: AchievementDao? = null,
    private val aiChatDao: AiChatDao? = null
) {
    val blockerRules: Flow<List<BlockerRuleEntity>> = blockerRuleDao.observeAllRules()
    val focusSessions: Flow<List<FocusSessionEntity>> = focusSessionDao.observeAllSessions()
    val schedules: Flow<List<ScheduleEntity>> = scheduleDao.observeAllSchedules()
    val customRestrictions: Flow<List<CustomRestrictionEntity>> = customRestrictionDao.observeAllRestrictions()
    val educationalWhitelist: Flow<List<EducationalAppEntity>> = educationalAppDao.observeAllWhitelisted()
    val educationalWebsites: Flow<List<EducationalWebsiteEntity>> = educationalWebsiteDao.observeAllWhitelistedWebsites()
    val blockedAttempts: Flow<List<BlockedAttemptEntity>> = blockedAttemptDao.observeRecentAttempts()
    val totalBlockedAttemptsCount: Flow<Int> = blockedAttemptDao.observeTotalCount()
    val securityEvents: Flow<List<SecurityEventEntity>> = securityEventDao.observeRecentEvents()
    val dailyStreakRecords: Flow<List<DailyStreakRecordEntity>> =
        dailyStreakDao?.observeAllStreakDays() ?: kotlinx.coroutines.flow.flowOf(emptyList())
    val unlockedAchievements: Flow<List<AchievementEntity>> =
        achievementDao?.observeAllUnlocked() ?: kotlinx.coroutines.flow.flowOf(emptyList())
    val aiChatMessages: Flow<List<AiChatMessageEntity>> =
        aiChatDao?.observeAllMessages() ?: kotlinx.coroutines.flow.flowOf(emptyList())
    val userPreferences: Flow<UserPreferences> = settingsDataStore.preferencesFlow

    suspend fun ensureBuiltInRulesSeeded() {
        if (blockerRuleDao.getRuleCount() == 0) {
            val builtIns = listOf(
                BlockerRuleEntity(
                    ruleKey = BuiltInRuleKeys.INSTAGRAM_REELS,
                    ruleType = BlockerRuleType.SHORT_FORM,
                    label = "Instagram Reels",
                    target = "com.instagram.android",
                    isEnabled = false,
                    isBuiltIn = true
                ),
                BlockerRuleEntity(
                    ruleKey = BuiltInRuleKeys.FACEBOOK_REELS,
                    ruleType = BlockerRuleType.SHORT_FORM,
                    label = "Facebook Reels",
                    target = "com.facebook.katana",
                    isEnabled = false,
                    isBuiltIn = true
                ),
                BlockerRuleEntity(
                    ruleKey = BuiltInRuleKeys.YOUTUBE_SHORTS,
                    ruleType = BlockerRuleType.SHORT_FORM,
                    label = "YouTube Shorts",
                    target = "com.google.android.youtube",
                    isEnabled = false,
                    isBuiltIn = true
                ),
                BlockerRuleEntity(
                    ruleKey = BuiltInRuleKeys.SOCIAL_MEDIA_APPS,
                    ruleType = BlockerRuleType.APP_CATEGORY,
                    label = "Social Media Apps",
                    target = "social_category",
                    isEnabled = false,
                    isBuiltIn = true
                ),
                BlockerRuleEntity(
                    ruleKey = BuiltInRuleKeys.GAMES,
                    ruleType = BlockerRuleType.APP_CATEGORY,
                    label = "Games",
                    target = "games_category",
                    isEnabled = false,
                    isBuiltIn = true
                ),
                BlockerRuleEntity(
                    ruleKey = BuiltInRuleKeys.ADULT_PROTECTION,
                    ruleType = BlockerRuleType.ADULT_FILTER,
                    label = "Adult Website Protection",
                    target = "dns_adult_filter",
                    isEnabled = false,
                    isBuiltIn = true
                )
            )
            blockerRuleDao.insertRules(builtIns)
        }

        if (educationalAppDao.getWhitelistCount() == 0) {
            val defaultEduApps = listOf(
                EducationalAppEntity(appName = "Google Classroom", packageName = "com.google.android.apps.classroom", isBuiltIn = true),
                EducationalAppEntity(appName = "Khan Academy", packageName = "org.khanacademy.android", isBuiltIn = true),
                EducationalAppEntity(appName = "Duolingo", packageName = "com.duolingo", isBuiltIn = true),
                EducationalAppEntity(appName = "Coursera", packageName = "org.coursera.android", isBuiltIn = true),
                EducationalAppEntity(appName = "Wikipedia", packageName = "org.wikipedia", isBuiltIn = true),
                EducationalAppEntity(appName = "Google Docs", packageName = "com.google.android.apps.docs.editors.docs", isBuiltIn = true),
                EducationalAppEntity(appName = "AnkiDroid", packageName = "com.ichi2.anki", isBuiltIn = true),
                EducationalAppEntity(appName = "Quizlet", packageName = "com.quizlet.quizletandroid", isBuiltIn = true)
            )
            educationalAppDao.insertApps(defaultEduApps)
        }

        if (educationalWebsiteDao.getCount() == 0) {
            val defaultEduSites = listOf(
                EducationalWebsiteEntity(domain = "wikipedia.org", label = "Wikipedia", isBuiltIn = true),
                EducationalWebsiteEntity(domain = "khanacademy.org", label = "Khan Academy", isBuiltIn = true),
                EducationalWebsiteEntity(domain = "coursera.org", label = "Coursera", isBuiltIn = true),
                EducationalWebsiteEntity(domain = "edx.org", label = "edX", isBuiltIn = true),
                EducationalWebsiteEntity(domain = "scholar.google.com", label = "Google Scholar", isBuiltIn = true),
                EducationalWebsiteEntity(domain = "ocw.mit.edu", label = "MIT OpenCourseWare", isBuiltIn = true),
                EducationalWebsiteEntity(domain = "w3schools.com", label = "W3Schools", isBuiltIn = true),
                EducationalWebsiteEntity(domain = "stackoverflow.com", label = "Stack Overflow", isBuiltIn = true)
            )
            educationalWebsiteDao.insertWebsites(defaultEduSites)
        }
    }

    suspend fun toggleRule(ruleId: Long, enabled: Boolean) {
        blockerRuleDao.setRuleEnabled(ruleId, enabled)
    }

    suspend fun addCustomAppRule(appName: String, packageName: String): Boolean {
        val cleanPkg = packageName.trim().lowercase()
        val cleanName = appName.trim()
        if (cleanPkg.isEmpty() || cleanName.isEmpty()) return false
        val key = "custom_app_$cleanPkg"
        val existing = blockerRuleDao.findByKey(key)
        if (existing != null) {
            if (!existing.isEnabled) {
                blockerRuleDao.setRuleEnabled(existing.id, true)
                return true
            }
            return false
        }
        blockerRuleDao.insertRule(
            BlockerRuleEntity(
                ruleKey = key,
                ruleType = BlockerRuleType.CUSTOM_APP,
                label = cleanName,
                target = cleanPkg,
                isEnabled = true,
                isBuiltIn = false
            )
        )
        return true
    }

    suspend fun addWebsiteRule(rawDomain: String): Boolean {
        val normalized = normalizeDomain(rawDomain) ?: return false
        val key = "website_$normalized"
        if (blockerRuleDao.findByKey(key) != null) return false
        blockerRuleDao.insertRule(
            BlockerRuleEntity(
                ruleKey = key,
                ruleType = BlockerRuleType.WEBSITE,
                label = normalized,
                target = normalized,
                isEnabled = true,
                isBuiltIn = false
            )
        )
        return true
    }

    suspend fun deleteCustomRule(ruleId: Long) {
        blockerRuleDao.deleteCustomRule(ruleId)
    }

    suspend fun addEducationalApp(appName: String, packageName: String): Boolean {
        val cleanPkg = packageName.trim().lowercase()
        val cleanName = appName.trim()
        if (cleanPkg.isEmpty() || cleanName.isEmpty()) return false
        if (educationalAppDao.findByPackage(cleanPkg) != null) return false
        educationalAppDao.insertApp(
            EducationalAppEntity(
                appName = cleanName,
                packageName = cleanPkg,
                isBuiltIn = false
            )
        )
        return true
    }

    suspend fun removeEducationalApp(id: Long) {
        educationalAppDao.deleteById(id)
    }

    suspend fun addEducationalWebsite(rawDomain: String): Boolean {
        val normalized = normalizeDomain(rawDomain) ?: return false
        if (educationalWebsiteDao.findByDomain(normalized) != null) return false
        educationalWebsiteDao.insertWebsite(
            EducationalWebsiteEntity(
                domain = normalized,
                label = normalized,
                isBuiltIn = false
            )
        )
        return true
    }

    suspend fun removeEducationalWebsite(id: Long) {
        educationalWebsiteDao.deleteById(id)
    }

    suspend fun recordSecurityEvent(
        eventType: String,
        title: String,
        details: String,
        severity: String = SecurityEventSeverity.INFO
    ) {
        securityEventDao.insertEvent(
            SecurityEventEntity(
                eventType = eventType,
                title = title,
                details = details,
                severity = severity,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordBlockedAttempt(
        packageName: String,
        appLabel: String,
        blockReason: String,
        ruleTitle: String,
        matchedRuleKey: String? = null
    ): Int {
        val now = System.currentTimeMillis()
        val todayKey = ScheduleEvaluator.todayDateKey(now)
        blockedAttemptDao.insertAttempt(
            BlockedAttemptEntity(
                packageName = packageName,
                appLabel = appLabel,
                blockReason = blockReason,
                ruleTitle = ruleTitle,
                dateKey = todayKey,
                timestampMillis = now
            )
        )
        if (!matchedRuleKey.isNullOrBlank()) {
            blockerRuleDao.incrementBlockedAttemptsByKey(matchedRuleKey)
        } else {
            blockerRuleDao.incrementBlockedAttemptsByTarget(packageName)
        }
        return blockedAttemptDao.getCountForDate(todayKey)
    }

    suspend fun recordFocusSession(session: FocusSessionEntity) {
        focusSessionDao.insertSession(session)
    }

    suspend fun saveActiveFocusSession(session: PersistedFocusSession?) {
        settingsDataStore.saveActiveFocusSession(session)
    }

    suspend fun addSchedule(schedule: ScheduleEntity) {
        scheduleDao.insertSchedule(schedule)
    }

    suspend fun toggleSchedule(scheduleId: Long, enabled: Boolean) {
        scheduleDao.setScheduleEnabled(scheduleId, enabled)
    }

    suspend fun deleteSchedule(schedule: ScheduleEntity) {
        scheduleDao.deleteSchedule(schedule)
    }

    suspend fun setLanguage(language: AppLanguage) {
        settingsDataStore.setLanguage(language)
    }

    suspend fun setDarkMode(enabled: Boolean) {
        settingsDataStore.setDarkMode(enabled)
    }

    suspend fun setDailyFocusGoalMinutes(minutes: Int) {
        settingsDataStore.setDailyFocusGoalMinutes(minutes)
    }

    suspend fun upsertDailyStreakRecord(record: DailyStreakRecordEntity) {
        dailyStreakDao?.upsertRecord(record)
    }

    suspend fun unlockAchievementIfAbsent(badgeId: String, unlockedAtMillis: Long = System.currentTimeMillis()) {
        achievementDao?.insertIfAbsent(AchievementEntity(badgeId = badgeId, unlockedAtMillis = unlockedAtMillis))
    }

    suspend fun insertAiChatMessage(message: AiChatMessageEntity) {
        aiChatDao?.insertMessage(message)
    }

    suspend fun clearAiChatHistory() {
        aiChatDao?.clearAllMessages()
    }

    suspend fun setStrictMode(active: Boolean, endMillis: Long = 0L) {
        settingsDataStore.setStrictMode(active, endMillis)
    }

    suspend fun setVpnDesiredActive(desired: Boolean) {
        settingsDataStore.setVpnDesiredActive(desired)
    }

    suspend fun setUninstallRestrictionEnabled(enabled: Boolean) {
        settingsDataStore.setUninstallRestrictionEnabled(enabled)
    }

    suspend fun addRegainedMinutes(earnedMinutes: Int) {
        settingsDataStore.addRegainedMinutes(earnedMinutes)
    }

    suspend fun startRegainPass(packageName: String, appLabel: String, minutes: Int): Boolean {
        return settingsDataStore.startRegainPass(packageName, appLabel, minutes)
    }

    suspend fun endRegainPass(refundUnusedMinutes: Boolean = true) {
        settingsDataStore.endRegainPass(refundUnusedMinutes)
    }

    suspend fun updatePermissionHealthBaseline(
        accessibilityEnabled: Boolean,
        usageAccessGranted: Boolean,
        vpnActive: Boolean
    ) {
        settingsDataStore.updatePermissionHealthBaseline(
            accessibilityEnabled = accessibilityEnabled,
            usageAccessGranted = usageAccessGranted,
            vpnActive = vpnActive
        )
    }

    suspend fun updateContentProtectionSettings(settings: ContentProtectionSettings) {
        settingsDataStore.updateContentProtectionSettings(settings)
    }

    suspend fun getPreferencesSnapshot(): UserPreferences = settingsDataStore.getSnapshot()

    suspend fun savePin(pin: String): String {
        return settingsDataStore.savePin(pin)
    }

    suspend fun clearPinAndStrictMode() {
        settingsDataStore.clearPinAndStrictMode()
    }

    suspend fun enableBuiltInRuleByKey(ruleKey: String, enabled: Boolean) {
        blockerRuleDao.setRuleEnabledByKey(ruleKey, enabled)
    }

    suspend fun insertCustomRestriction(restriction: CustomRestrictionEntity): Long {
        return customRestrictionDao.insertRestriction(restriction)
    }

    suspend fun updateCustomRestriction(restriction: CustomRestrictionEntity) {
        customRestrictionDao.updateRestriction(restriction)
    }

    suspend fun setCustomRestrictionEnabled(id: Long, enabled: Boolean) {
        customRestrictionDao.setRestrictionEnabled(id, enabled)
    }

    suspend fun deleteCustomRestriction(restriction: CustomRestrictionEntity) {
        customRestrictionDao.deleteRestriction(restriction)
    }

    companion object {
        private val DOMAIN_REGEX = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$")

        fun normalizeDomain(raw: String): String? {
            val cleaned = raw.trim()
                .lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .substringBefore("/")
                .substringBefore("?")
                .substringBefore(":")
                .trim()
            return if (cleaned.isNotEmpty() && DOMAIN_REGEX.matches(cleaned)) cleaned else null
        }
    }
}
