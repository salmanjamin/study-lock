package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object CustomRestrictionType {
    const val BLOCK_FOR_DURATION = "BLOCK_FOR_DURATION"
    const val DAILY_USAGE_LIMIT = "DAILY_USAGE_LIMIT"
    const val SCHEDULED_LOCK = "SCHEDULED_LOCK"
    const val ALLOW_ONLY_CATEGORY = "ALLOW_ONLY_CATEGORY"
    const val BLOCK_CATEGORY = "BLOCK_CATEGORY"
    const val BLOCK_WEBSITES = "BLOCK_WEBSITES"

    val ALL_SUPPORTED = setOf(
        BLOCK_FOR_DURATION,
        DAILY_USAGE_LIMIT,
        SCHEDULED_LOCK,
        ALLOW_ONLY_CATEGORY,
        BLOCK_CATEGORY,
        BLOCK_WEBSITES
    )
}

object ExecutionStatus {
    const val ACTIVE_ACCESSIBILITY_ENFORCED = "ACTIVE_ACCESSIBILITY_ENFORCED"
    const val ACTIVE_LOCAL_VPN_ENFORCED = "ACTIVE_LOCAL_VPN_ENFORCED"
    const val ACTIVE_USAGE_MONITORING = "ACTIVE_USAGE_MONITORING"
    const val ACTIVE_SCHEDULE_WINDOW = "ACTIVE_SCHEDULE_WINDOW"
    const val REQUIRES_USAGE_ACCESS = "REQUIRES_USAGE_ACCESS"
    const val POLICY_SAVED_REQUIRES_SYSTEM_ENFORCEMENT = "POLICY_SAVED_REQUIRES_SYSTEM_ENFORCEMENT"
}

@Entity(tableName = "custom_restrictions")
data class CustomRestrictionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val originalCommand: String,
    val restrictionType: String,
    val targetsCsv: String,
    val durationDays: Int? = null,
    val expiresAtMillis: Long? = null,
    val dailyLimitMinutes: Int? = null,
    val startHour: Int? = null,
    val startMinute: Int? = null,
    val endHour: Int? = null,
    val endMinute: Int? = null,
    val daysMask: Int = 127,
    val strictModeRequired: Boolean = false,
    val isEnabled: Boolean = true,
    val executionStatus: String = ExecutionStatus.POLICY_SAVED_REQUIRES_SYSTEM_ENFORCEMENT,
    val executionNote: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun targetList(): List<String> = targetsCsv
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
}
