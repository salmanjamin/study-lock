package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object BlockReasonCode {
    const val APP_BLOCKED = "APP_BLOCKED"
    const val SCHEDULED_LOCK = "SCHEDULED_LOCK"
    const val DAILY_LIMIT_REACHED = "DAILY_LIMIT_REACHED"
    const val REELS_DETECTED = "REELS_DETECTED"
    const val SHORTS_DETECTED = "SHORTS_DETECTED"
    const val ALLOW_ONLY_EDU = "ALLOW_ONLY_EDU"
    const val ACTIVE_FOCUS_SESSION = "ACTIVE_FOCUS_SESSION"
    const val WEBSITE_BLOCKED = "WEBSITE_BLOCKED"
    const val ADULT_SITE_BLOCKED = "ADULT_SITE_BLOCKED"
    const val SAFE_BROWSING_BLOCKED = "SAFE_BROWSING_BLOCKED"
    const val DAILY_VIDEO_LIMIT = "DAILY_VIDEO_LIMIT"
    const val CONTINUOUS_VIDEO_LIMIT = "CONTINUOUS_VIDEO_LIMIT"
    const val SOCIAL_MEDIA_LIMIT = "SOCIAL_MEDIA_LIMIT"
    const val UNINSTALL_PROTECTED = "UNINSTALL_PROTECTED"
}

@Entity(tableName = "blocked_attempts")
data class BlockedAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appLabel: String,
    val blockReason: String,
    val ruleTitle: String,
    val dateKey: String,
    val timestampMillis: Long = System.currentTimeMillis()
)
