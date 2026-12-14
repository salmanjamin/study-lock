package com.example

import com.example.ai.AiApiConnectionStatus
import com.example.ai.AiParseOutcome
import com.example.ai.GeminiRestrictionParser
import com.example.ai.PersonalAiAssistantEngine
import com.example.ai.PersonalAiConfigSnapshot
import com.example.ai.PersonalAiOutcome
import com.example.ai.PersonalGeminiApiClient
import com.example.ai.PersonalGeminiKeyVault
import com.example.ai.StudyReportContext
import com.example.auth.ActiveUserSessionStore
import com.example.auth.PasswordSecurityHelper
import com.example.data.local.CustomRestrictionType
import com.example.data.local.DailyStreakRecordEntity
import com.example.data.local.FocusSessionEntity
import com.example.data.preferences.AppLanguage
import com.example.streak.StudyBadgeId
import com.example.streak.StudyStreakEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AuthStreakAndAiKeyUnitTest {

    @Test
    fun passwordSecurityHelper_hashesVerifiesAndValidatesProperly() {
        val salt1 = PasswordSecurityHelper.generateSaltHex()
        val salt2 = PasswordSecurityHelper.generateSaltHex()
        assertNotEquals(salt1, salt2)

        val hash1 = PasswordSecurityHelper.hashPassword("StudyLock2026", salt1)
        val hash2 = PasswordSecurityHelper.hashPassword("StudyLock2026", salt2)
        assertNotEquals(hash1, hash2)

        assertTrue(PasswordSecurityHelper.verifyPassword("StudyLock2026", hash1, salt1))
        assertFalse(PasswordSecurityHelper.verifyPassword("WrongPass99", hash1, salt1))
        assertFalse(PasswordSecurityHelper.verifyPassword("StudyLock2026", hash1, salt2))

        assertTrue(PasswordSecurityHelper.isValidFullName("Rafiqul Islam"))
        assertFalse(PasswordSecurityHelper.isValidFullName("A"))
        assertTrue(PasswordSecurityHelper.isValidEmail("student@example.com"))
        assertFalse(PasswordSecurityHelper.isValidEmail("not-an-email"))
        assertTrue(PasswordSecurityHelper.isStrongPassword("Study123"))
        assertFalse(PasswordSecurityHelper.isStrongPassword("12345678"))
        assertFalse(PasswordSecurityHelper.isStrongPassword("abcdefgh"))
        assertFalse(PasswordSecurityHelper.isStrongPassword("ab12"))

        val code = PasswordSecurityHelper.generateRecoveryCode()
        assertEquals(9, code.length) // XXXX-XXXX
        assertEquals(8, PasswordSecurityHelper.normalizeRecoveryCode(code).length)
    }

    @Test
    fun activeUserSessionStore_isolatesDifferentUserKeysDeterministically() {
        val k1 = ActiveUserSessionStore.sanitizeUserKey("uid_alice_001")
        val k2 = ActiveUserSessionStore.sanitizeUserKey("uid_bob_002")
        val k1Again = ActiveUserSessionStore.sanitizeUserKey("uid_alice_001")

        assertEquals(k1, k1Again)
        assertNotEquals(k1, k2)
        assertTrue(k1.matches(Regex("^[a-f0-9]{24}$")))
    }

    @Test
    fun personalGeminiKeyVault_masksAndValidatesKeyFormat() {
        assertTrue(PersonalGeminiKeyVault.isPlausibleKeyFormat("AIzaSyA1234567890abcdefghijklmnop"))
        assertFalse(PersonalGeminiKeyVault.isPlausibleKeyFormat("short"))
        assertFalse(PersonalGeminiKeyVault.isPlausibleKeyFormat("AIza key with spaces 1234567890"))

        val masked = PersonalGeminiKeyVault.maskApiKey("AIzaSyA1234567890abcdWXYZ")
        assertEquals("AIza••••••••••WXYZ", masked)
        assertFalse(masked.contains("1234567890"))

        val lockedConfig = PersonalAiConfigSnapshot(
            isKeyConfigured = false,
            connectionStatus = AiApiConnectionStatus.NOT_CONFIGURED
        )
        assertFalse(lockedConfig.isAiUnlocked)

        val invalidConfig = PersonalAiConfigSnapshot(
            isKeyConfigured = true,
            connectionStatus = AiApiConnectionStatus.INVALID_KEY
        )
        assertFalse(invalidConfig.isAiUnlocked)

        val unlockedConfig = PersonalAiConfigSnapshot(
            isKeyConfigured = true,
            isKeyVerified = true,
            connectionStatus = AiApiConnectionStatus.CONNECTED
        )
        assertTrue(unlockedConfig.isAiUnlocked)
    }

    @Test
    fun personalGeminiApiClient_classifiesErrorResponsesCorrectly() {
        val invalid = PersonalGeminiApiClient.classifyHttpError(400, """{"error":{"message":"API_KEY_INVALID"}}""")
        assertEquals(AiApiConnectionStatus.INVALID_KEY, invalid.status)

        val unauthorized = PersonalGeminiApiClient.classifyHttpError(403, """{"error":{"message":"Forbidden"}}""")
        assertEquals(AiApiConnectionStatus.INVALID_KEY, unauthorized.status)

        val quota = PersonalGeminiApiClient.classifyHttpError(429, """{"error":{"message":"Resource has been exhausted (quota exceeded)"}}""")
        assertEquals(AiApiConnectionStatus.QUOTA_EXCEEDED, quota.status)

        val rateLimited = PersonalGeminiApiClient.classifyHttpError(429, """{"error":{"message":"Too many requests"}}""")
        assertEquals(AiApiConnectionStatus.RATE_LIMITED, rateLimited.status)

        val network = PersonalGeminiApiClient.classifyHttpError(503, """{"error":{"message":"Service unavailable"}}""")
        assertEquals(AiApiConnectionStatus.NETWORK_ERROR, network.status)
    }

    @Test
    fun geminiRestrictionParser_blocksExecutionWhenPersonalApiKeyMissing() = runBlocking {
        val parser = GeminiRestrictionParser()
        val enResult = parser.parseUserCommand(
            command = "Block Instagram for 30 days",
            personalApiKey = null,
            preferredLanguage = AppLanguage.EN,
            existingRuleSummaries = emptyList()
        )
        assertTrue(enResult is AiParseOutcome.Error)
        assertTrue((enResult as AiParseOutcome.Error).message.contains("Gemini API Key"))

        val bnResult = parser.parseUserCommand(
            command = "আগামী ৩০ দিনের জন্য Instagram বন্ধ করো",
            personalApiKey = "",
            preferredLanguage = AppLanguage.BN,
            existingRuleSummaries = emptyList()
        )
        assertTrue(bnResult is AiParseOutcome.Error)
        assertTrue((bnResult as AiParseOutcome.Error).message.contains("Gemini API Key"))
    }

    @Test
    fun studyStreakEngine_countsOnlyCompletedSessionsAndEnforcesDailyGoal() {
        val tz = TimeZone.getTimeZone("UTC")
        val baseCal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.MAY, 10, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = baseCal.timeInMillis
        val dayMs = 86_400_000L

        val todayKey = StudyStreakEngine.dateKeyFor(now, tz)
        val yesterdayKey = StudyStreakEngine.dateKeyFor(now - dayMs, tz)
        val twoDaysAgoKey = StudyStreakEngine.dateKeyFor(now - 2 * dayMs, tz)

        val sessions = listOf(
            // Two days ago: two completed 30m sessions -> 60m (goal met)
            FocusSessionEntity(1, "study", 30, 1800, false, true, twoDaysAgoKey, now - 2 * dayMs, now - 2 * dayMs + 1800_000L),
            FocusSessionEntity(2, "study", 30, 1800, false, true, twoDaysAgoKey, now - 2 * dayMs + 3600_000L, now - 2 * dayMs + 5400_000L),
            // Yesterday: 60m completed (goal met) + 45m INCOMPLETE (must be ignored!)
            FocusSessionEntity(3, "study", 60, 3600, false, true, yesterdayKey, now - dayMs, now - dayMs + 3600_000L),
            FocusSessionEntity(4, "study", 45, 2700, false, false, yesterdayKey, now - dayMs + 4000_000L, now - dayMs + 6700_000L),
            // Today: 30m completed (below 60m goal) + 60m INCOMPLETE (must NOT meet goal!)
            FocusSessionEntity(5, "study", 30, 1800, false, true, todayKey, now - 2000_000L, now - 200_000L),
            FocusSessionEntity(6, "study", 60, 3600, false, false, todayKey, now - 100_000L, now)
        )

        val summary = StudyStreakEngine.calculate(
            sessions = sessions,
            persistedDailyRecords = emptyList(),
            persistedAchievements = emptyList(),
            dailyGoalMinutes = 60,
            nowMillis = now,
            timeZone = tz
        )

        // Today is only 30/60m -> not met yet, so current streak continues from yesterday (2 days)
        assertEquals(30, summary.todayCompletedMinutes)
        assertFalse(summary.todayGoalMet)
        assertEquals(2, summary.currentStreakDays)
        assertEquals(2, summary.longestStreakDays)
        assertEquals(2, summary.totalStudyDays)
        assertEquals(150, summary.totalCompletedFocusMinutes) // 60 + 60 + 30 (incomplete excluded)
        assertEquals(7, summary.weeklyCells.size)
        assertEquals(84, summary.heatmapCells.size)
        // Verify heatmap last cell matches today's actual 30m (verifying buildDayCell fix!)
        assertEquals(30, summary.heatmapCells.last().completedMinutes)
        assertEquals(60, summary.heatmapCells[summary.heatmapCells.size - 2].completedMinutes)

        // First Focus should be unlocked; 3-Day Warrior not yet
        val firstFocus = summary.achievements.first { it.badgeId == StudyBadgeId.FIRST_FOCUS }
        val warrior3 = summary.achievements.first { it.badgeId == StudyBadgeId.WARRIOR_3_DAY }
        assertTrue(firstFocus.isUnlocked)
        assertFalse(warrior3.isUnlocked)
    }

    @Test
    fun studyStreakEngine_recoveryPolicyAndAllSixAchievementsWorkAccurately() {
        val tz = TimeZone.getTimeZone("UTC")
        val baseCal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 20, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = baseCal.timeInMillis
        val dayMs = 86_400_000L

        val yesterdayKey = StudyStreakEngine.dateKeyFor(now - dayMs, tz)
        val twoDaysAgoKey = StudyStreakEngine.dateKeyFor(now - 2 * dayMs, tz)

        // Missed yesterday, studied 2 days ago -> eligible for 1-in-30-days recovery shield
        val beforeRecovery = StudyStreakEngine.calculate(
            sessions = listOf(
                FocusSessionEntity(1, "study", 60, 3600, false, true, twoDaysAgoKey, now - 2 * dayMs, now - 2 * dayMs + 3600_000L)
            ),
            persistedDailyRecords = emptyList(),
            persistedAchievements = emptyList(),
            dailyGoalMinutes = 60,
            nowMillis = now,
            timeZone = tz
        )
        assertTrue(beforeRecovery.canRecoverYesterday)
        assertEquals(0, beforeRecovery.currentStreakDays)

        // After applying recovery shield for yesterday -> streak restored to 2 days & shield unavailable for 30 days
        val afterRecovery = StudyStreakEngine.calculate(
            sessions = listOf(
                FocusSessionEntity(1, "study", 60, 3600, false, true, twoDaysAgoKey, now - 2 * dayMs, now - 2 * dayMs + 3600_000L)
            ),
            persistedDailyRecords = listOf(
                DailyStreakRecordEntity(
                    dateKey = yesterdayKey,
                    completedMinutes = 0,
                    dailyGoalMinutes = 60,
                    goalMet = true,
                    usedRecovery = true
                )
            ),
            persistedAchievements = emptyList(),
            dailyGoalMinutes = 60,
            nowMillis = now,
            timeZone = tz
        )
        assertFalse(afterRecovery.canRecoverYesterday)
        assertEquals(2, afterRecovery.currentStreakDays)

        // Verify all 6 badges unlock with 30 consecutive days of 200m (6,000m = 100 hours) including 90m+ deep sessions
        val championSessions = (0 until 30).map { offset ->
            val t = now - offset * dayMs
            FocusSessionEntity(
                id = offset.toLong() + 1L,
                modeKey = "deep_90",
                plannedMinutes = 200,
                completedSeconds = 200 * 60,
                isStrictMode = true,
                completed = true,
                dateKey = StudyStreakEngine.dateKeyFor(t, tz),
                startedAtMillis = t - 200 * 60_000L,
                endedAtMillis = t
            )
        }
        val championSummary = StudyStreakEngine.calculate(
            sessions = championSessions,
            persistedDailyRecords = emptyList(),
            persistedAchievements = emptyList(),
            dailyGoalMinutes = 60,
            nowMillis = now,
            timeZone = tz
        )
        assertEquals(30, championSummary.currentStreakDays)
        assertEquals(30, championSummary.longestStreakDays)
        assertEquals(6000, championSummary.totalCompletedFocusMinutes)
        assertTrue(championSummary.achievements.all { it.isUnlocked })
        assertEquals(6, championSummary.achievements.size)
    }

    @Test
    fun personalAiAssistantEngine_routesStudyChatRestrictionsUnsupportedAndPrivacyContextCorrectly() = runBlocking {
        val engine = PersonalAiAssistantEngine()

        // 1. Blocks execution when user has not configured a personal Gemini API key
        val missingKeyOutcome = engine.processMessage(
            message = "Create a daily study plan",
            personalApiKey = null,
            preferredLanguage = AppLanguage.EN,
            recentHistory = emptyList(),
            existingRuleSummaries = emptyList(),
            reportContext = null
        )
        assertTrue(missingKeyOutcome is PersonalAiOutcome.Error)
        assertEquals(AiApiConnectionStatus.NOT_CONFIGURED, (missingKeyOutcome as PersonalAiOutcome.Error).status)

        // 2. STUDY_CHAT mode in Bengali & English
        val studyReplyJson = """
            {
              "mode": "STUDY_CHAT",
              "assistantReply": "প্রতিদিন ৩ ঘণ্টার জন্য ১ ঘণ্টা গণিত, ১ ঘণ্টা বিজ্ঞান এবং ১ ঘণ্টা রিভিশন রাখুন।",
              "restrictionType": "NONE"
            }
        """.trimIndent()
        val studyOutcome = engine.parseAssistantJson(
            rawJson = studyReplyJson,
            originalMessage = "প্রতিদিন ৩ ঘণ্টার স্টাডি প্ল্যান দাও",
            preferredLanguage = AppLanguage.BN
        )
        assertTrue(studyOutcome is PersonalAiOutcome.StudyReply)
        assertTrue((studyOutcome as PersonalAiOutcome.StudyReply).replyText.contains("৩ ঘণ্টা"))

        // 3. RESTRICTION_COMMAND mode parses & validates Bengali 30-day Instagram block
        val igBlockJson = """
            {
              "mode": "RESTRICTION_COMMAND",
              "assistantReply": "Instagram আগামী ৩০ দিনের জন্য ব্লক করার প্রিভিউ তৈরি হয়েছে। নিচে নিশ্চিত করুন।",
              "restrictionType": "BLOCK_FOR_DURATION",
              "title": "Instagram ৩০ দিনের ব্লক",
              "targets": ["Instagram"],
              "durationDays": 30,
              "strictModeRequired": true
            }
        """.trimIndent()
        val igOutcome = engine.parseAssistantJson(
            rawJson = igBlockJson,
            originalMessage = "আগামী ৩০ দিনের জন্য Instagram block করো।",
            preferredLanguage = AppLanguage.BN
        )
        assertTrue(igOutcome is PersonalAiOutcome.RestrictionProposal)
        val igDraft = (igOutcome as PersonalAiOutcome.RestrictionProposal).draft
        assertEquals(CustomRestrictionType.BLOCK_FOR_DURATION, igDraft.restrictionType)
        assertEquals(listOf("Instagram"), igDraft.targets)
        assertEquals(30, igDraft.durationDays)
        assertTrue(igDraft.strictModeRequired)

        // 4. RESTRICTION_COMMAND mode parses daily YouTube 20m limit & night Social Media lock
        val ytLimitJson = """
            {
              "mode": "RESTRICTION_COMMAND",
              "assistantReply": "YouTube daily 20-minute limit preview ready. Tap Confirm to activate.",
              "restrictionType": "DAILY_USAGE_LIMIT",
              "title": "YouTube 20m Daily Limit",
              "targets": ["YouTube"],
              "dailyLimitMinutes": 20,
              "strictModeRequired": false
            }
        """.trimIndent()
        val ytOutcome = engine.parseAssistantJson(
            rawJson = ytLimitJson,
            originalMessage = "প্রতিদিন YouTube ২০ মিনিটের বেশি চলবে না।",
            preferredLanguage = AppLanguage.BN
        )
        assertTrue(ytOutcome is PersonalAiOutcome.RestrictionProposal)
        assertEquals(20, (ytOutcome as PersonalAiOutcome.RestrictionProposal).draft.dailyLimitMinutes)

        // 5. UNSUPPORTED mode rejects impossible / arbitrary system actions cleanly
        val unsupportedJson = """
            {
              "mode": "UNSUPPORTED",
              "assistantReply": "Study Lock cannot run shell commands or silently uninstall apps.",
              "restrictionType": "NONE",
              "unsupportedReason": "Unsupported system-level action"
            }
        """.trimIndent()
        val unsupportedOutcome = engine.parseAssistantJson(
            rawJson = unsupportedJson,
            originalMessage = "Run root script to delete other apps",
            preferredLanguage = AppLanguage.EN
        )
        assertTrue(unsupportedOutcome is PersonalAiOutcome.UnsupportedOrClarification)

        // 6. Privacy context gating: only attach screen-time metrics when user asks about reports/habits
        assertFalse(PersonalAiAssistantEngine.shouldIncludeUsageContext("Explain Newton's second law of motion"))
        assertFalse(PersonalAiAssistantEngine.shouldIncludeUsageContext("নিউটনের দ্বিতীয় সূত্র সহজ করে বোঝাও"))
        assertTrue(PersonalAiAssistantEngine.shouldIncludeUsageContext("Explain my screen-time report"))
        assertTrue(PersonalAiAssistantEngine.shouldIncludeUsageContext("আমার স্ক্রিন-টাইম রিপোর্ট বিশ্লেষণ করো"))

        val contextStr = PersonalAiAssistantEngine.buildOptionalUsageContext(
            StudyReportContext(
                todayFocusMinutes = 45,
                dailyGoalMinutes = 60,
                todayScreenTimeMinutes = 110,
                weeklyScreenTimeMinutes = 680,
                currentStreakDays = 5,
                blockedAttemptsTotal = 12,
                activeRuleCount = 4
            )
        )
        assertTrue(contextStr.contains("45m/60m"))
        assertTrue(contextStr.contains("110m"))
        assertTrue(contextStr.contains("currentStreak=5"))
    }
}
