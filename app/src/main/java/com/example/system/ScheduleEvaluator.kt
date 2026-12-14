package com.example.system

import com.example.data.local.ScheduleEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ScheduleEvaluator {

    fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
    }

    fun formatTime(hour24: Int, minute: Int): String {
        val h = hour24.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val suffix = if (h >= 12) "PM" else "AM"
        val displayHour = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return String.format(Locale.US, "%d:%02d %s", displayHour, m, suffix)
    }

    fun isScheduleActiveNow(
        schedule: ScheduleEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!schedule.isEnabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dayIndexMonZero = calendarDayToMonZero(cal.get(Calendar.DAY_OF_WEEK))
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMinutes = schedule.startHour * 60 + schedule.startMinute
        val endMinutes = schedule.endHour * 60 + schedule.endMinute

        return if (startMinutes <= endMinutes) {
            schedule.includesDayIndex(dayIndexMonZero) &&
                nowMinutes in startMinutes until endMinutes
        } else {
            // Overnight window (e.g., 22:00 to 06:00)
            val yesterdayIndex = (dayIndexMonZero + 6) % 7
            (schedule.includesDayIndex(dayIndexMonZero) && nowMinutes >= startMinutes) ||
                (schedule.includesDayIndex(yesterdayIndex) && nowMinutes < endMinutes)
        }
    }

    fun findActiveSchedules(
        schedules: List<ScheduleEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ScheduleEntity> {
        return schedules.filter { isScheduleActiveNow(it, nowMillis) }
    }

    fun calculateStudyStreak(completedDateKeys: Set<String>, nowMillis: Long = System.currentTimeMillis()): Int {
        if (completedDateKeys.isEmpty()) return 0
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        var streak = 0

        // Allow streak to start from today OR yesterday if user hasn't finished today's session yet
        val todayKey = fmt.format(cal.time)
        if (!completedDateKeys.contains(todayKey)) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val yesterdayKey = fmt.format(cal.time)
            if (!completedDateKeys.contains(yesterdayKey)) {
                return 0
            }
        }

        while (true) {
            val key = fmt.format(cal.time)
            if (completedDateKeys.contains(key)) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    private fun calendarDayToMonZero(calendarDayOfWeek: Int): Int {
        return when (calendarDayOfWeek) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
    }
}
