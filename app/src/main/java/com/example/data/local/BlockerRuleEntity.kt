package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object BlockerRuleType {
    const val SHORT_FORM = "SHORT_FORM"
    const val APP_CATEGORY = "APP_CATEGORY"
    const val CUSTOM_APP = "CUSTOM_APP"
    const val WEBSITE = "WEBSITE"
    const val ADULT_FILTER = "ADULT_FILTER"
}

object BuiltInRuleKeys {
    const val INSTAGRAM_REELS = "instagram_reels"
    const val FACEBOOK_REELS = "facebook_reels"
    const val YOUTUBE_SHORTS = "youtube_shorts"
    const val SOCIAL_MEDIA_APPS = "social_media_apps"
    const val GAMES = "games"
    const val ADULT_PROTECTION = "adult_protection"
}

@Entity(tableName = "blocker_rules")
data class BlockerRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleKey: String,
    val ruleType: String,
    val label: String,
    val target: String,
    val isEnabled: Boolean = false,
    val blockedAttempts: Int = 0,
    val isBuiltIn: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)
