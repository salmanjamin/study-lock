package com.example.ui.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.preferences.AppLanguage

/**
 * Interface-backed bilingual string catalog (English & Bengali).
 * Using an interface + singleton objects avoids the JVM 255-parameter constructor
 * limit that crashes large Kotlin data classes with ClassFormatError at runtime.
 */
@Immutable
interface AppStrings {
    // Brand
    val brandTitle: String
    val tagline: String

    // Bottom Navigation
    val navHome: String
    val navBlocker: String
    val navFocus: String
    val navReports: String
    val navSettings: String

    // Common
    val active: String
    val inactive: String
    val ready: String
    val configured: String
    val notConfigured: String
    val granted: String
    val notGranted: String
    val enabled: String
    val disabled: String
    val save: String
    val cancel: String
    val delete: String
    val add: String
    val confirm: String
    val retry: String
    val openSettings: String
    val loadingData: String
    val errorOccurred: String
    val minutesShort: String
    val hoursShort: String
    val daysUnit: String
    val rulesActiveSuffix: String

    // Home
    val homeGreeting: String
    val protectionStatus: String
    val protectionStrictActive: String
    val protectionScheduleActive: String
    val protectionRulesReady: String
    val protectionSetupNeeded: String
    val protectionNotice: String
    val todaysFocusTime: String
    val todaysScreenTime: String
    val timeSaved: String
    val blockedAttempts: String
    val studyStreak: String
    val startFocus: String
    val startStrictMode: String
    val stopStrictMode: String
    val strictModeActiveBanner: String
    val usagePermissionNeededShort: String
    val quickSchedulesTitle: String
    val manageSchedules: String
    val noActiveSchedulesYet: String

    // Blocker
    val blockerTitle: String
    val blockerSubtitle: String
    val blockerTransparencyTitle: String
    val blockerTransparencyBody: String
    val shortFormSection: String
    val categoriesSection: String
    val customAppsSection: String
    val websiteBlacklistSection: String
    val adultProtectionSection: String
    val instagramReels: String
    val instagramReelsDesc: String
    val facebookReels: String
    val facebookReelsDesc: String
    val youtubeShorts: String
    val youtubeShortsDesc: String
    val socialMediaApps: String
    val socialMediaAppsDesc: String
    val gamesCategory: String
    val gamesCategoryDesc: String
    val adultWebsiteProtection: String
    val adultWebsiteProtectionDesc: String
    val addCustomApp: String
    val pickInstalledApp: String
    val manualAppEntry: String
    val appNameHint: String
    val packageNameHint: String
    val noCustomApps: String
    val addWebsite: String
    val websiteDomainHint: String
    val invalidDomainError: String
    val duplicateRuleError: String
    val noWebsitesBlocked: String
    val searchAppsHint: String

    // Focus & Schedules
    val focusTitle: String
    val tabFocusTimer: String
    val tabSchedules: String
    val presetPomodoro: String
    val presetStudy45: String
    val presetStudy60: String
    val presetDeep90: String
    val presetCustom: String
    val customDurationLabel: String
    val startSession: String
    val pauseSession: String
    val resumeSession: String
    val endSession: String
    val strictModeForSession: String
    val strictModeLockHint: String
    val sessionCompletedTitle: String
    val sessionCompletedBody: String
    val recentSessions: String
    val noSessionsYet: String
    val schedulesTitle: String
    val addSchedule: String
    val scheduleNameHint: String
    val dailyAutomaticLock: String
    val weeklySchedule: String
    val startTimeLabel: String
    val endTimeLabel: String
    val selectDaysLabel: String
    val strictLockDuringSchedule: String
    val scheduleActiveNow: String
    val scheduleAutoNote: String
    val noSchedulesCreated: String
    val dayShortNames: List<String>

    // Reports
    val reportsTitle: String
    val reportsSubtitle: String
    val dailyScreenTime: String
    val weeklyScreenTime: String
    val focusStatistics: String
    val totalFocusMinutes: String
    val completedSessionsLabel: String
    val grantUsageAccessTitle: String
    val grantUsageAccessBody: String
    val last7DaysScreenTime: String
    val last7DaysFocusTime: String
    val honestMetricsNote: String

    // Settings & Security
    val settingsTitle: String
    val settingsSubtitle: String
    val appearanceLanguageSection: String
    val languageLabel: String
    val darkModeLabel: String
    val darkModeDesc: String
    val securityProtectionSection: String
    val pinProtectionLabel: String
    val pinProtectionEnabledDesc: String
    val pinProtectionDisabledDesc: String
    val setPinTitle: String
    val verifyPinTitle: String
    val disablePinTitle: String
    val enterPinHint: String
    val confirmPinHint: String
    val pinMismatchError: String
    val pinLengthError: String
    val incorrectPinError: String
    val strictModeLabel: String
    val strictModeDesc: String
    val emergencyRecoveryLabel: String
    val emergencyRecoveryDesc: String
    val recoveryCodeDialogTitle: String
    val recoveryCodeDialogBody: String
    val enterRecoveryCodeHint: String
    val invalidRecoveryError: String
    val recoverySuccessMessage: String
    val systemStatusSection: String
    val personalSecurityTitle: String
    val personalSecurityDesc: String
    val openSecurityDashboard: String
    val openEmergencyRecoveryScreen: String
    val keystorePinActiveDesc: String
    val accessibilityStatus: String
    val accessibilityEnabledDesc: String
    val accessibilityNotEnabledDesc: String
    val usageAccessStatus: String
    val usageAccessGrantedDesc: String
    val usageAccessDeniedDesc: String
    val vpnProtectionStatus: String
    val vpnActiveDesc: String
    val vpnNotActiveDesc: String

    // AI Custom Restriction Engine & My Restrictions
    val aiEngineTitle: String
    val aiEngineSubtitle: String
    val aiOpenChatButton: String
    val myRestrictionsTitle: String
    val myRestrictionsSubtitle: String
    val aiInputPlaceholder: String
    val aiVoiceTooltip: String
    val aiVoiceUnavailable: String
    val aiThinking: String
    val aiExamplesLabel: String
    val aiWelcomeMessage: String
    val aiPreviewTitle: String
    val aiConfirmButton: String
    val aiEditButton: String
    val aiCancelButton: String
    val aiTargetsLabel: String
    val aiRuleTypeLabel: String
    val aiDurationDaysLabel: String
    val aiDailyLimitLabel: String
    val aiScheduleWindowLabel: String
    val aiStrictBadge: String
    val aiConflictsTitle: String
    val aiNoConflictsLabel: String
    val aiAndroidCapabilityTitle: String
    val aiSavedSuccessBanner: String
    val aiPinRequiredForSensitive: String
    val aiOwnerPinTip: String
    val aiNoSavedRestrictions: String
    val aiCreateWithAi: String
    val aiEditRuleTitle: String
    val aiRuleTitleField: String
    val aiTargetsField: String
    val aiMinutesPerDayField: String
    val aiDaysField: String
    val aiUsedTodaySuffix: String
    val aiTypeBlockDuration: String
    val aiTypeDailyLimit: String
    val aiTypeScheduledLock: String
    val aiTypeAllowOnly: String
    val aiTypeBlockCategory: String
    val aiTypeBlockWebsites: String
    val aiStatusLocalVpnEnforced: String
    val aiStatusAccessibilityEnforced: String
    val aiStatusUsageMonitoring: String
    val aiStatusScheduleWindow: String
    val aiStatusNeedsUsageAccess: String
    val aiStatusPolicySavedOnly: String
    val aiExamples: List<String>

    // App Blocking System, Blocking Screen, Whitelist & Transparent Disclosures
    val blockScreenReturnStudyLock: String
    val blockScreenGoHome: String
    val blockReasonAppBlocked: String
    val blockReasonScheduled: String
    val blockReasonDailyLimit: String
    val blockReasonReels: String
    val blockReasonShorts: String
    val blockReasonEduOnly: String
    val blockReasonFocusSession: String
    val blockReasonWebsiteBlocked: String
    val blockReasonAdultSiteBlocked: String
    val blockReasonSafeBrowsingBlocked: String
    val blockReasonDailyVideoLimit: String
    val blockReasonContinuousVideoLimit: String
    val blockReasonSocialMediaLimit: String

    val a11yDisclosureTitle: String
    val a11yDisclosureBody: String
    val a11yDisclosurePrivacyTitle: String
    val a11yDisclosurePrivacyPoints: List<String>
    val a11yDisclosureLimitation: String
    val a11yDisclosureAgree: String

    val usageDisclosureTitle: String
    val usageDisclosureBody: String
    val usageDisclosurePoints: List<String>
    val usageDisclosureAgree: String

    val blockingEngineStatusTitle: String
    val blockingEngineActiveDesc: String
    val blockingEngineInactiveDesc: String
    val enableAccessibilityButton: String
    val enableUsageAccessButton: String
    val previewBlockScreen: String
    val quickSelectAppsSection: String
    val quickSelectAppsDesc: String
    val educationalWhitelistSection: String
    val educationalWhitelistDesc: String
    val addEducationalApp: String
    val noEducationalApps: String
    val reelsBestEffortNote: String
    val foregroundActivityTitle: String
    val foregroundActivityEmpty: String
    val recentBlockedAttemptsTitle: String
    val noBlockedAttemptsYet: String

    // Alternative Security System (No Device Owner)
    val securityDashboardTitle: String
    val securityDashboardSubtitle: String
    val noDeviceOwnerBadge: String
    val strictFocusStatusTitle: String
    val strictFocusUninstallLimitation: String
    val localVpnCardTitle: String
    val localVpnActiveDesc: String
    val localVpnInactiveDesc: String
    val startLocalVpnButton: String
    val stopLocalVpnButton: String
    val educationalWebsitesSection: String
    val educationalWebsitesDesc: String
    val addEducationalWebsite: String
    val noEducationalWebsites: String
    val permissionHealthTitle: String
    val notificationsStatus: String
    val notificationsGrantedDesc: String
    val notificationsDeniedDesc: String
    val enableNotificationsButton: String
    val tamperAlertBannerTitle: String
    val tamperAlertBannerBody: String
    val manufacturerCompatibilityTitle: String
    val openAppBatterySettings: String
    val securityHistoryTitle: String
    val noSecurityEventsYet: String
    val emergencyRecoveryScreenTitle: String
    val emergencyRecoveryScreenSubtitle: String
    val emergencyRecoveryWhatResets: String
    val emergencyRecoveryWhatStaysSafe: String
    val emergencyRecoveryNoKeyHint: String

    // Advanced Content Protection
    val contentProtectionTitle: String
    val contentProtectionSubtitle: String
    val openContentProtection: String
    val contentPrivacyGuaranteeTitle: String
    val contentPrivacyGuaranteeBody: String
    val contentVideoHonestyNote: String
    val webSafeBrowsingSection: String
    val safeBrowsingLabel: String
    val safeBrowsingDesc: String
    val videoSocialLimitsSection: String
    val dailyVideoLimitLabel: String
    val dailyVideoLimitDesc: String
    val continuousVideoLimitLabel: String
    val continuousVideoLimitDesc: String
    val socialMediaLimitLabel: String
    val socialMediaLimitDesc: String
    val videoWarningsLabel: String
    val videoWarningsDesc: String
    val warningThresholdLabel: String
    val testWarningButton: String
    val warningTestSentMessage: String
    val educationalExceptionsSection: String
    val educationalExceptionsToggleLabel: String
    val educationalExceptionsToggleDesc: String
    val localContentStatsSection: String
    val localContentStatsSubtitle: String
    val todayVideoTimeLabel: String
    val todaySocialTimeLabel: String
    val safeBrowsingAdultBlocksLabel: String
    val limitBlocksLabel: String
    val continuousSessionNowLabel: String
    val websiteWhitelistSection: String
    val websiteWhitelistDesc: String
    val addWhitelistWebsite: String
    val batteryOptimizationStatus: String
    val batteryUnrestrictedLabel: String
    val batteryOptimizedLabel: String
    val batteryUnrestrictedDesc: String
    val batteryOptimizedDesc: String
    val pinLockedOutPrefix: String

    // Uninstall Restriction (Personal Phone OS Admin Lock + Accessibility Guard)
    val uninstallRestrictionTitle: String
    val uninstallRestrictionDesc: String
    val uninstallGuardToggleLabel: String
    val uninstallGuardToggleDesc: String
    val uninstallOsLockTitle: String
    val uninstallOsLockActiveDesc: String
    val uninstallOsLockInactiveDesc: String
    val enableUninstallOsLockButton: String
    val disableUninstallOsLockButton: String
    val uninstallAdminPromptExplanation: String
    val uninstallRestrictionHonestyNote: String
    val blockReasonUninstallProtected: String

    // Clean Focus Dashboard: Customize Time & Time Regain App System
    val customizeTimeLabel: String
    val customMinutesInputHint: String
    val timeRegainTitle: String
    val timeRegainBankLabel: String
    val timeRegainRateChip: String
    val timeRegainUnlockButton: String
    val timeRegainLockNowButton: String
    val timeRegainLeftSuffix: String
    val timeRegainEarnFirstHint: String
    val timeRegainLockedInFocusHint: String
    val timeRegainEarnedPrefix: String
    val dashStatFocus: String
    val dashStatScreen: String
    val dashStatBlocked: String
    val dashStatStreak: String
    val dashShortcutAi: String
    val dashShortcutSchedules: String
    val dashShortcutContent: String
    val strictShortLabel: String

    // Navigation additions (5-tab bar: Home, Blocker, Focus, Streak, Profile)
    val navStreak: String
    val navProfile: String

    // User Authentication System
    val authWelcomeTitle: String
    val authWelcomeSubtitle: String
    val authLoginButton: String
    val authRegisterButton: String
    val authGoogleContinue: String
    val authOrDivider: String
    val authPrivacyNote: String
    val authLoginTitle: String
    val authRegisterTitle: String
    val authForgotTitle: String
    val authForgotSubtitle: String
    val authFullNameLabel: String
    val authEmailLabel: String
    val authPasswordLabel: String
    val authConfirmPasswordLabel: String
    val authPasswordHint: String
    val authForgotPasswordLink: String
    val authNoAccountPrompt: String
    val authHaveAccountPrompt: String
    val authCreateAccountButton: String
    val authRecoveryCodeLabel: String
    val authNewPasswordLabel: String
    val authResetPasswordButton: String
    val authResetSuccess: String
    val authAccountRecoveryTitle: String
    val authAccountRecoveryDesc: String
    val authAccountRecoveryAck: String
    val authErrInvalidName: String
    val authErrInvalidEmail: String
    val authErrWeakPassword: String
    val authErrPasswordsMismatch: String
    val authErrEmailExists: String
    val authErrInvalidCredentials: String
    val authErrLockedOut: String
    val authErrAccountNotFound: String
    val authErrGoogleRecovery: String
    val authErrInvalidRecovery: String
    val authErrGoogleConfigMissing: String
    val authErrGoogleFailed: String

    // Personal Gemini API Key Configuration (MY AI CONFIGURATION)
    val myAiConfigTitle: String
    val myAiConfigSubtitle: String
    val aiLockedMessage: String
    val configureMyAiButton: String
    val aiKeyInputLabel: String
    val aiKeyInputPlaceholder: String
    val aiSaveAndTestButton: String
    val aiTestConnectionButton: String
    val aiChangeKeyButton: String
    val aiRemoveKeyButton: String
    val aiMaskedKeyLabel: String
    val aiKeystoreBadge: String
    val aiStatusLabel: String
    val aiStatusConnected: String
    val aiStatusNotConfigured: String
    val aiStatusSavedUnverified: String
    val aiStatusInvalidKey: String
    val aiStatusQuotaExceeded: String
    val aiStatusRateLimited: String
    val aiStatusNetworkError: String
    val aiTestingConnection: String
    val aiHowToGetKeyTitle: String
    val aiHowToGetKeySteps: String
    val aiOpenAiStudioButton: String
    val aiPrivacyGuarantee: String
    val aiRemoveKeyConfirmTitle: String
    val aiRemoveKeyConfirmDesc: String

    // Study Streak System, Calendar & Heatmap
    val streakTitle: String
    val streakCurrentLabel: String
    val streakLongestLabel: String
    val streakTotalDaysLabel: String
    val streakTodaysGoalLabel: String
    val streakDaysUnit: String
    val streakMinutesUnit: String
    val streakDailyGoalTitle: String
    val streakCustomGoalHint: String
    val streakSaveGoalButton: String
    val streakGoalCompletedBadge: String
    val streakWeeklyTab: String
    val streakMonthlyTab: String
    val streakHeatmapTitle: String
    val streakHeatmapSubtitle: String
    val streakLessLabel: String
    val streakMoreLabel: String
    val streakRecoveryTitle: String
    val streakRecoveryDesc: String
    val streakRecoveryApplyButton: String
    val streakRecoveryAppliedMsg: String
    val streakRecoveryUnavailableMsg: String
    val streakStrictCountingNote: String

    // Achievements System (6 Badges)
    val achievementsTitle: String
    val achievementUnlockedLabel: String
    val achievementLockedLabel: String
    val badgeFirstFocusTitle: String
    val badgeFirstFocusDesc: String
    val badgeWarrior3Title: String
    val badgeWarrior3Desc: String
    val badgeDiscipline7Title: String
    val badgeDiscipline7Desc: String
    val badgeChampion30Title: String
    val badgeChampion30Desc: String
    val badgeDeepFocusTitle: String
    val badgeDeepFocusDesc: String
    val badgeDigitalMasterTitle: String
    val badgeDigitalMasterDesc: String

    // User Profile Screen
    val profileTitle: String
    val profileChangePhoto: String
    val profileEditNameTitle: String
    val profileAccountBadgeGoogle: String
    val profileAccountBadgeLocal: String
    val profileTotalFocusLabel: String
    val profileDailyGoalLabel: String
    val profileAiConfigRowTitle: String
    val profileLanguageRowTitle: String
    val profileQuickToolsTitle: String
    val profileOpenReports: String
    val profileOpenSettings: String
    val profileOpenSecurity: String
    val profileOpenContent: String
    val profileLogoutButton: String
    val profileLogoutConfirmTitle: String
    val profileLogoutConfirmDesc: String

    // Personal AI Assistant (Settings Section, Chat History, Privacy & Home FAB)
    val aiAssistantSectionTitle: String
    val aiAssistantSettingsDesc: String
    val aiAssistantFabLabel: String
    val aiClearHistoryButton: String
    val aiClearHistoryConfirmTitle: String
    val aiClearHistoryConfirmDesc: String
    val aiChatClearedMessage: String
    val aiPrivacyNoticeTitle: String
    val aiPrivacyNoticeBody: String
    val aiStudyExamplesLabel: String
    val aiStudyExamples: List<String>
    val aiRestrictionExamplesLabel: String
    val aiSaveKeyButton: String
    val aiOpenFullSetupGuide: String
    val aiOpenChatFromSettings: String
    val aiNoKeySetupMessage: String
    val aiChatEmptyHint: String
}

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.EN -> EnglishStrings
    AppLanguage.BN -> BengaliStrings
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { EnglishStrings }
