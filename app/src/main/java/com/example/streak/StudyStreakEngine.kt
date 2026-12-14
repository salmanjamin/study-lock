package com.example.streak

import com.example.data.local.AchievementEntity
import com.example.data.local.DailyStreakRecordEntity
import com.example.data.local.FocusSessionEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CalendarDayCell(
    val dateKey: String,
    val dayOfMonth: Int,
    val dayShortLabel: String,
    val completedMinutes: Int,
    val goalMinutes: Int,
    val goalMet: Boolean,
    val usedRecovery: Boolean,
    val isToday: Boolean,
    /** 0 = none, 1 = partial (<50%), 2 = partial (50-99%), 3 = goal met, 4 = >=150% goal */
    val intensityLevel: Int
)

enum class StudyBadgeId(val id: String) {
    FIRST_FOCUS("first_focus"),
    WARRIOR_3_DAY("warrior_3_day"),
    DISCIPLINE_7_DAY("discipline_7_day"),
    CHAMPION_30_DAY("champion_30_day"),
    DEEP_FOCUS("deep_focus"),
    DIGITAL_MASTER("digital_master")
}

data class AchievementProgress(
    val badgeId: StudyBadgeId,
    val isUnlocked: Boolean,
    val unlockedAtMillis: Long?,
    val currentValue: Int,
    val targetValue: Int
) {
    val progressFraction: Float
        get() = if (targetValue <= 0) 0f else (currentValue.toFloat() / targetValue.toFloat()).coerceIn(0f, 1f)
}

data class StudyStreakSummary(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalStudyDays: Int = 0,
    val totalCompletedFocusMinutes: Int = 0,
    val todayCompletedMinutes: Int = 0,
    val dailyGoalMinutes: Int = 60,
    val todayGoalMet: Boolean = false,
    val canRecoverYesterday: Boolean = false,
    val yesterdayDateKey: String = "",
    val recoveriesUsedLast30Days: Int = 0,
    val weeklyCells: List<CalendarDayCell> = emptyList(),
    val monthlyCells: List<CalendarDayCell> = emptyList(),
    val monthlyLeadingEmptySlots: Int = 0,
    val heatmapCells: List<CalendarDayCell> = emptyList(),
    val achievements: List<AchievementProgress> = emptyList(),
    val newlyUnlockedBadgeIds: List<StudyBadgeId> = emptyList()
) {
    val todayGoalProgress: Float
        get() = if (dailyGoalMinutes <= 0) 0f
        else (todayCompletedMinutes.toFloat() / dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
}

/**
 * Pure, deterministic Study Streak, Activity Calendar, Heatmap & Achievement calculator.
 *
 * Enforced rules:
 * - Counts ONLY completed focus sessions (`session.completed == true`).
 * - Ignores paused or ended-early incomplete sessions.
 * - Uses local timezone date keys (`yyyy-MM-dd`) and prevents duplicate daily entries.
 * - Streak increases ONLY when daily completed minutes >= configured daily goal (default 60m)
 *   or when a valid 1-per-30-days streak recovery shield covers a single missed day.
 */
object StudyStreakEngine {

    const val DEFAULT_DAILY_GOAL_MINUTES = 60
    const val MAX_RECOVERIES_PER_30_DAYS = 1
    const val HEATMAP_DAYS = 84 // 12 weeks x 7 days

    private data class ResolvedDay(
        val dateKey: String,
        val completedMinutes: Int,
        val goalMinutes: Int,
        val goalMet: Boolean,
        val usedRecovery: Boolean
    )

    fun dateKeyFor(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis))
    }

    fun calculate(
        sessions: List<FocusSessionEntity>,
        persistedDailyRecords: List<DailyStreakRecordEntity>,
        persistedAchievements: List<AchievementEntity>,
        dailyGoalMinutes: Int,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): StudyStreakSummary {
        val safeGoal = dailyGoalMinutes.coerceIn(10, 480)
        val completedSessions = sessions.filter { it.completed && it.completedSeconds > 0 }

        // Deduplicated local-date minutes strictly from completed sessions
        val sessionMinutesByDate = mutableMapOf<String, Int>()
        for (session in completedSessions) {
            val key = session.dateKey.trim().ifBlank {
                dateKeyFor(session.endedAtMillis.takeIf { it > 0L } ?: session.startedAtMillis, timeZone)
            }
            val mins = (session.completedSeconds / 60).coerceAtLeast(1)
            sessionMinutesByDate[key] = (sessionMinutesByDate[key] ?: 0) + mins
        }

        // Merge with persisted daily records (preserves historical daily goals & recovery shields)
        val recordsByDate = persistedDailyRecords.associateBy { it.dateKey }
        val allDateKeys = (sessionMinutesByDate.keys + recordsByDate.keys).toSet()

        val resolvedDays = mutableMapOf<String, ResolvedDay>()
        val todayKey = dateKeyFor(nowMillis, timeZone)
        val yesterdayKey = shiftDateKey(nowMillis, -1, timeZone)
        val twoDaysAgoKey = shiftDateKey(nowMillis, -2, timeZone)

        for (key in allDateKeys) {
            val persisted = recordsByDate[key]
            val fromSessions = sessionMinutesByDate[key] ?: 0
            val minutes = maxOf(fromSessions, persisted?.completedMinutes ?: 0)
            // Today always uses current configured daily goal; past days honor recorded goal or current goal
            val dayGoal = if (key == todayKey) safeGoal else (persisted?.dailyGoalMinutes ?: safeGoal)
            val usedRecovery = persisted?.usedRecovery == true
            val met = minutes >= dayGoal || (persisted?.goalMet == true && minutes >= dayGoal) || usedRecovery
            resolvedDays[key] = ResolvedDay(
                dateKey = key,
                completedMinutes = minutes,
                goalMinutes = dayGoal,
                goalMet = met,
                usedRecovery = usedRecovery
            )
        }

        // Qualifying study days (for streak calculation) vs actual studied days (excluding pure recovery shields for totalStudyDays unless minutes >= goal)
        val streakQualifyingDates = resolvedDays.values
            .filter { it.goalMet || it.usedRecovery }
            .map { it.dateKey }
            .toSet()

        val totalStudyDays = resolvedDays.values.count { it.completedMinutes >= it.goalMinutes }

        // Current Streak: walk backwards from today (if today met) or yesterday (if today still in progress)
        var currentStreak = 0
        val startOffset = when {
            todayKey in streakQualifyingDates -> 0
            yesterdayKey in streakQualifyingDates -> -1
            else -> Int.MIN_VALUE
        }
        if (startOffset != Int.MIN_VALUE) {
            var offset = startOffset
            while (true) {
                val k = shiftDateKey(nowMillis, offset, timeZone)
                if (k in streakQualifyingDates) {
                    currentStreak++
                    offset--
                } else {
                    break
                }
            }
        }

        // Longest Streak across all recorded history
        val sortedStreakKeys = streakQualifyingDates.sorted()
        var longestStreak = 0
        var run = 0
        var prevEpochDay: Long? = null
        for (key in sortedStreakKeys) {
            val epochDay = parseDateKeyToDayIndex(key, timeZone) ?: continue
            if (prevEpochDay != null && epochDay == prevEpochDay + 1L) {
                run++
            } else {
                run = 1
            }
            if (run > longestStreak) longestStreak = run
            prevEpochDay = epochDay
        }
        if (currentStreak > longestStreak) longestStreak = currentStreak

        // Streak Recovery Policy: max 1 shield in the last 30 days, eligible if yesterday missed & 2 days ago qualified
        val last30Keys = (0 until 30).map { shiftDateKey(nowMillis, -it, timeZone) }.toSet()
        val recoveriesLast30 = resolvedDays.values.count { it.usedRecovery && it.dateKey in last30Keys }
        val yesterdayMissed = yesterdayKey !in streakQualifyingDates
        val twoDaysAgoQualified = twoDaysAgoKey in streakQualifyingDates
        val canRecoverYesterday = recoveriesLast30 < MAX_RECOVERIES_PER_30_DAYS &&
            yesterdayMissed &&
            twoDaysAgoQualified

        val todayCompleted = resolvedDays[todayKey]?.completedMinutes ?: 0
        val todayMet = todayCompleted >= safeGoal

        // Build Weekly Calendar (last 7 days ending today)
        val weeklyCells = (6 downTo 0).map { daysAgo ->
            buildDayCell(nowMillis, -daysAgo, todayKey, safeGoal, resolvedDays, timeZone)
        }

        // Build Monthly Calendar (all days of current month)
        val monthCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val leadingEmptySlots = (monthCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
        val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val monthlyCells = (1..daysInMonth).map { day ->
            val cal = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMillis
                set(Calendar.DAY_OF_MONTH, day)
            }
            val key = dateKeyFor(cal.timeInMillis, timeZone)
            val resolved = resolvedDays[key]
            val mins = resolved?.completedMinutes ?: 0
            val g = resolved?.goalMinutes ?: safeGoal
            val met = resolved?.goalMet == true
            val rec = resolved?.usedRecovery == true
            CalendarDayCell(
                dateKey = key,
                dayOfMonth = day,
                dayShortLabel = dayShortLabel(cal.timeInMillis, timeZone),
                completedMinutes = mins,
                goalMinutes = g,
                goalMet = met,
                usedRecovery = rec,
                isToday = key == todayKey,
                intensityLevel = computeIntensity(mins, g, met || rec)
            )
        }

        // Build 12-week (84-day) GitHub-style Contribution Heatmap ending today
        val heatmapCells = (HEATMAP_DAYS - 1 downTo 0).map { daysAgo ->
            buildDayCell(nowMillis, -daysAgo, todayKey, safeGoal, resolvedDays, timeZone)
        }

        // Achievements calculation
        val totalCompletedMinutes = completedSessions.sumOf { (it.completedSeconds / 60).coerceAtLeast(1) }
        val deep90Count = completedSessions.count { it.plannedMinutes >= 90 || it.completedSeconds >= 90 * 60 }
        val unlockedMap = persistedAchievements.associateBy { it.badgeId }

        val badgeDefs = listOf(
            Triple(StudyBadgeId.FIRST_FOCUS, completedSessions.size, 1),
            Triple(StudyBadgeId.WARRIOR_3_DAY, longestStreak, 3),
            Triple(StudyBadgeId.DISCIPLINE_7_DAY, longestStreak, 7),
            Triple(StudyBadgeId.CHAMPION_30_DAY, longestStreak, 30),
            Triple(StudyBadgeId.DEEP_FOCUS, deep90Count, 5),
            Triple(StudyBadgeId.DIGITAL_MASTER, totalCompletedMinutes, 6000) // 100 hours = 6000m
        )

        val newlyUnlocked = mutableListOf<StudyBadgeId>()
        val achievements = badgeDefs.map { (badge, currentVal, targetVal) ->
            val persisted = unlockedMap[badge.id]
            val criteriaMet = currentVal >= targetVal
            val unlocked = persisted != null || criteriaMet
            if (criteriaMet && persisted == null) {
                newlyUnlocked.add(badge)
            }
            AchievementProgress(
                badgeId = badge,
                isUnlocked = unlocked,
                unlockedAtMillis = persisted?.unlockedAtMillis ?: if (criteriaMet) nowMillis else null,
                currentValue = currentVal.coerceAtMost(targetVal),
                targetValue = targetVal
            )
        }

        return StudyStreakSummary(
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            totalStudyDays = totalStudyDays,
            totalCompletedFocusMinutes = totalCompletedMinutes,
            todayCompletedMinutes = todayCompleted,
            dailyGoalMinutes = safeGoal,
            todayGoalMet = todayMet,
            canRecoverYesterday = canRecoverYesterday,
            yesterdayDateKey = yesterdayKey,
            recoveriesUsedLast30Days = recoveriesLast30,
            weeklyCells = weeklyCells,
            monthlyCells = monthlyCells,
            monthlyLeadingEmptySlots = leadingEmptySlots,
            heatmapCells = heatmapCells,
            achievements = achievements,
            newlyUnlockedBadgeIds = newlyUnlocked
        )
    }

    private fun buildDayCell(
        nowMillis: Long,
        dayOffset: Int,
        todayKey: String,
        defaultGoal: Int,
        resolvedDays: Map<String, ResolvedDay>,
        timeZone: TimeZone
    ): CalendarDayCell {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        val key = dateKeyFor(cal.timeInMillis, timeZone)
        val resolved = resolvedDays[key]
        val mins = resolved?.completedMinutes ?: 0
        val goal = resolved?.goalMinutes ?: defaultGoal
        val met = resolved?.goalMet == true
        val rec = resolved?.usedRecovery == true
        return CalendarDayCell(
            dateKey = key,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            dayShortLabel = dayShortLabel(cal.timeInMillis, timeZone),
            completedMinutes = mins,
            goalMinutes = goal,
            goalMet = met,
            usedRecovery = rec,
            isToday = key == todayKey,
            intensityLevel = computeIntensity(mins, goal, met || rec)
        )
    }

    private fun computeIntensity(minutes: Int, goal: Int, goalMetOrRecovered: Boolean): Int {
        if (minutes <= 0 && !goalMetOrRecovered) return 0
        if (goalMetOrRecovered && minutes >= (goal * 1.5f).toInt()) return 4
        if (goalMetOrRecovered) return 3
        val ratio = minutes.toFloat() / goal.coerceAtLeast(1).toFloat()
        return if (ratio >= 0.5f) 2 else 1
    }

    private fun shiftDateKey(baseMillis: Long, dayDelta: Int, timeZone: TimeZone): String {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = baseMillis
            add(Calendar.DAY_OF_YEAR, dayDelta)
        }
        return dateKeyFor(cal.timeInMillis, timeZone)
    }

    private fun dayShortLabel(millis: Long, timeZone: TimeZone): String {
        val sdf = SimpleDateFormat("EEE", Locale.US).apply { this.timeZone = timeZone }
        return sdf.format(Date(millis)).take(3)
    }

    private fun parseDateKeyToDayIndex(dateKey: String, timeZone: TimeZone): Long? {
        val parts = dateKey.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, m - 1, d, 12, 0, 0)
        }
        return cal.timeInMillis / 86_400_000L
    }
}
