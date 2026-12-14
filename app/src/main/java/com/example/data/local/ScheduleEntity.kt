package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * daysMask bit flags:
 * bit 0 = Monday (1)
 * bit 1 = Tuesday (2)
 * bit 2 = Wednesday (4)
 * bit 3 = Thursday (8)
 * bit 4 = Friday (16)
 * bit 5 = Saturday (32)
 * bit 6 = Sunday (64)
 * All days = 127
 */
@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val daysMask: Int = 127,
    val isDaily: Boolean = true,
    val isStrictMode: Boolean = false,
    val isEnabled: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun includesDayIndex(dayIndexMonZero: Int): Boolean {
        if (isDaily) return true
        return (daysMask and (1 shl dayIndexMonZero)) != 0
    }
}
