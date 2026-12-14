package com.example.content

import com.example.ai.KnownAppCatalog
import com.example.data.local.BlockReasonCode
import com.example.data.local.BlockedAttemptEntity
import com.example.data.preferences.ContentProtectionSettings

enum class ContentWarningType {
    DAILY_VIDEO_APPROACHING,
    CONTINUOUS_VIDEO_APPROACHING,
    SOCIAL_MEDIA_APPROACHING
}

sealed interface ContentLimitEvaluation {
    data object Allowed : ContentLimitEvaluation

    data class WarningDue(
        val warningType: ContentWarningType,
        val packageName: String,
        val usedMinutes: Int,
        val limitMinutes: Int
    ) : ContentLimitEvaluation

    data class Blocked(
        val packageName: String,
        val reasonCode: String,
        val usedMinutes: Int,
        val limitMinutes: Int,
        val ruleTitle: String
    ) : ContentLimitEvaluation
}

/**
 * Local, privacy-friendly aggregate statistics for Content Protection.
 * Contains ONLY aggregate category minutes and blocked counts — NEVER browsing history or messages.
 */
data class ContentUsageStats(
    val todayVideoMinutes: Int = 0,
    val todaySocialMinutes: Int = 0,
    val continuousVideoMinutes: Int = 0,
    val blockedAdultCount: Int = 0,
    val blockedSafeBrowsingCount: Int = 0,
    val blockedWebsiteCount: Int = 0,
    val blockedVideoLimitCount: Int = 0,
    val blockedSocialLimitCount: Int = 0
) {
    val totalWebAndSafeBlocks: Int
        get() = blockedAdultCount + blockedSafeBrowsingCount + blockedWebsiteCount

    val totalVideoAndSocialLimitBlocks: Int
        get() = blockedVideoLimitCount + blockedSocialLimitCount
}

/**
 * Tracks continuous foreground watching inside video apps without inspecting private video content.
 * Resets automatically after a short break (default 2 minutes) spent outside video apps.
 */
class ContinuousWatchTracker(
    private val breakResetMillis: Long = DEFAULT_BREAK_RESET_MILLIS
) {
    private var sessionStartMillis: Long = 0L
    private var inVideoApp: Boolean = false
    private var leftVideoAtMillis: Long = 0L
    private var activeVideoPackage: String? = null

    @Synchronized
    fun onForegroundPackage(
        packageName: String,
        isVideoApp: Boolean,
        isExempt: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        if (!isVideoApp || isExempt) {
            if (inVideoApp) {
                inVideoApp = false
                leftVideoAtMillis = nowMillis
            } else if (sessionStartMillis > 0L && leftVideoAtMillis > 0L &&
                nowMillis - leftVideoAtMillis >= breakResetMillis
            ) {
                resetLocked()
            }
            return 0
        }

        if (!inVideoApp) {
            if (sessionStartMillis == 0L ||
                (leftVideoAtMillis > 0L && nowMillis - leftVideoAtMillis >= breakResetMillis)
            ) {
                sessionStartMillis = nowMillis
            }
            inVideoApp = true
            leftVideoAtMillis = 0L
        }
        activeVideoPackage = packageName
        return ((nowMillis - sessionStartMillis) / 60_000L).toInt().coerceAtLeast(0)
    }

    @Synchronized
    fun currentContinuousMinutes(nowMillis: Long = System.currentTimeMillis()): Int {
        if (sessionStartMillis == 0L) return 0
        if (!inVideoApp) {
            if (leftVideoAtMillis > 0L && nowMillis - leftVideoAtMillis >= breakResetMillis) {
                resetLocked()
                return 0
            }
            return ((leftVideoAtMillis - sessionStartMillis) / 60_000L).toInt().coerceAtLeast(0)
        }
        return ((nowMillis - sessionStartMillis) / 60_000L).toInt().coerceAtLeast(0)
    }

    @Synchronized
    fun reset() {
        resetLocked()
    }

    private fun resetLocked() {
        sessionStartMillis = 0L
        inVideoApp = false
        leftVideoAtMillis = 0L
        activeVideoPackage = null
    }

    companion object {
        const val DEFAULT_BREAK_RESET_MILLIS = 2L * 60_000L
    }
}

/**
 * Pure, deterministic Content Protection evaluator for video limits, continuous watching limits,
 * social media limits, warning notifications, and privacy-friendly local usage aggregation.
 *
 * Honesty & privacy rules:
 * - Monitors app-level foreground duration via Android UsageStatsManager / Accessibility package events.
 * - Does NOT claim to identify every individual video's content or duration across third-party apps.
 * - Never collects browsing history or private messages.
 */
object ContentProtectionEngine {

    val VIDEO_APP_PACKAGES: Set<String> = setOf(
        "com.google.android.youtube",
        "com.google.android.apps.youtube.kids",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.netflix.mediaclient",
        "com.amazon.avod.thirdpartyclient",
        "in.startv.hotstar",
        "com.disney.disneyplus",
        "tv.twitch.android.app",
        "com.vimeo.android.videoapp",
        "com.dailymotion.dailymotion",
        "com.mxtech.videoplayer.ad",
        "com.mxtech.videoplayer.pro",
        "com.jio.media.ondemand",
        "tv.danmaku.bili",
        "com.bongo.bongobd",
        "com.chorki.android",
        "com.hoichoi.android"
    )

    fun isVideoApp(packageName: String): Boolean {
        val pkg = packageName.trim().lowercase()
        return pkg in VIDEO_APP_PACKAGES ||
            pkg.contains("youtube") ||
            pkg.contains("netflix") ||
            pkg.contains("twitch")
    }

    fun isSocialMediaApp(packageName: String): Boolean {
        val pkg = packageName.trim().lowercase()
        return pkg in KnownAppCatalog.SOCIAL_MEDIA_PACKAGES
    }

    fun computeLocalStats(
        todayUsageByPackage: Map<String, Int>,
        educationalWhitelistPackages: Set<String>,
        educationalExceptionsEnabled: Boolean,
        blockedAttempts: List<BlockedAttemptEntity>,
        continuousVideoMinutes: Int = 0
    ): ContentUsageStats {
        val exemptPkgs = if (educationalExceptionsEnabled) {
            educationalWhitelistPackages.map { it.trim().lowercase() }.toSet()
        } else {
            emptySet()
        }

        var videoMins = 0
        var socialMins = 0
        for ((rawPkg, mins) in todayUsageByPackage) {
            if (mins <= 0) continue
            val pkg = rawPkg.trim().lowercase()
            if (pkg in exemptPkgs) continue
            if (isVideoApp(pkg)) {
                videoMins += mins
            }
            if (isSocialMediaApp(pkg)) {
                socialMins += mins
            }
        }

        var adultBlocked = 0
        var safeBrowsingBlocked = 0
        var websiteBlocked = 0
        var videoLimitBlocked = 0
        var socialLimitBlocked = 0

        for (attempt in blockedAttempts) {
            when (attempt.blockReason) {
                BlockReasonCode.ADULT_SITE_BLOCKED -> adultBlocked++
                BlockReasonCode.SAFE_BROWSING_BLOCKED -> safeBrowsingBlocked++
                BlockReasonCode.WEBSITE_BLOCKED -> websiteBlocked++
                BlockReasonCode.DAILY_VIDEO_LIMIT,
                BlockReasonCode.CONTINUOUS_VIDEO_LIMIT -> videoLimitBlocked++
                BlockReasonCode.SOCIAL_MEDIA_LIMIT -> socialLimitBlocked++
            }
        }

        return ContentUsageStats(
            todayVideoMinutes = videoMins,
            todaySocialMinutes = socialMins,
            continuousVideoMinutes = continuousVideoMinutes,
            blockedAdultCount = adultBlocked,
            blockedSafeBrowsingCount = safeBrowsingBlocked,
            blockedWebsiteCount = websiteBlocked,
            blockedVideoLimitCount = videoLimitBlocked,
            blockedSocialLimitCount = socialLimitBlocked
        )
    }

    fun evaluateContentLimits(
        foregroundPackage: String,
        settings: ContentProtectionSettings,
        todayUsageByPackage: Map<String, Int>,
        educationalWhitelistPackages: Set<String>,
        continuousVideoMinutes: Int
    ): ContentLimitEvaluation {
        val pkg = foregroundPackage.trim().lowercase()
        if (pkg.isEmpty()) return ContentLimitEvaluation.Allowed

        val exemptPkgs = if (settings.educationalExceptionsEnabled) {
            educationalWhitelistPackages.map { it.trim().lowercase() }.toSet()
        } else {
            emptySet()
        }
        if (pkg in exemptPkgs) {
            return ContentLimitEvaluation.Allowed
        }

        val isVideo = isVideoApp(pkg)
        val isSocial = isSocialMediaApp(pkg)
        if (!isVideo && !isSocial) return ContentLimitEvaluation.Allowed

        val todayVideoMins = todayUsageByPackage.entries
            .filter { (k, v) -> v > 0 && k.lowercase() !in exemptPkgs && isVideoApp(k) }
            .sumOf { it.value }

        val todaySocialMins = todayUsageByPackage.entries
            .filter { (k, v) -> v > 0 && k.lowercase() !in exemptPkgs && isSocialMediaApp(k) }
            .sumOf { it.value }

        // 1. Hard Limits (Blocking)
        if (isVideo && settings.dailyVideoLimitEnabled && todayVideoMins >= settings.dailyVideoLimitMinutes) {
            return ContentLimitEvaluation.Blocked(
                packageName = pkg,
                reasonCode = BlockReasonCode.DAILY_VIDEO_LIMIT,
                usedMinutes = todayVideoMins,
                limitMinutes = settings.dailyVideoLimitMinutes,
                ruleTitle = "Daily Video Limit (${settings.dailyVideoLimitMinutes}m)"
            )
        }

        if (isVideo && settings.continuousVideoLimitEnabled && continuousVideoMinutes >= settings.continuousVideoLimitMinutes) {
            return ContentLimitEvaluation.Blocked(
                packageName = pkg,
                reasonCode = BlockReasonCode.CONTINUOUS_VIDEO_LIMIT,
                usedMinutes = continuousVideoMinutes,
                limitMinutes = settings.continuousVideoLimitMinutes,
                ruleTitle = "Continuous Video Limit (${settings.continuousVideoLimitMinutes}m)"
            )
        }

        if (isSocial && settings.socialMediaLimitEnabled && todaySocialMins >= settings.socialMediaLimitMinutes) {
            return ContentLimitEvaluation.Blocked(
                packageName = pkg,
                reasonCode = BlockReasonCode.SOCIAL_MEDIA_LIMIT,
                usedMinutes = todaySocialMins,
                limitMinutes = settings.socialMediaLimitMinutes,
                ruleTitle = "Social Media Limit (${settings.socialMediaLimitMinutes}m)"
            )
        }

        // 2. Warning Notification Thresholds (e.g., 80% used)
        if (!settings.videoTimeWarningsEnabled) {
            return ContentLimitEvaluation.Allowed
        }

        val thresholdRatio = settings.videoWarningThresholdPercent.coerceIn(50, 95) / 100.0

        if (isVideo && settings.continuousVideoLimitEnabled) {
            val warnAt = kotlin.math.ceil(settings.continuousVideoLimitMinutes * thresholdRatio).toInt().coerceAtLeast(1)
            if (continuousVideoMinutes >= warnAt) {
                return ContentLimitEvaluation.WarningDue(
                    warningType = ContentWarningType.CONTINUOUS_VIDEO_APPROACHING,
                    packageName = pkg,
                    usedMinutes = continuousVideoMinutes,
                    limitMinutes = settings.continuousVideoLimitMinutes
                )
            }
        }

        if (isVideo && settings.dailyVideoLimitEnabled) {
            val warnAt = kotlin.math.ceil(settings.dailyVideoLimitMinutes * thresholdRatio).toInt().coerceAtLeast(1)
            if (todayVideoMins >= warnAt) {
                return ContentLimitEvaluation.WarningDue(
                    warningType = ContentWarningType.DAILY_VIDEO_APPROACHING,
                    packageName = pkg,
                    usedMinutes = todayVideoMins,
                    limitMinutes = settings.dailyVideoLimitMinutes
                )
            }
        }

        if (isSocial && settings.socialMediaLimitEnabled) {
            val warnAt = kotlin.math.ceil(settings.socialMediaLimitMinutes * thresholdRatio).toInt().coerceAtLeast(1)
            if (todaySocialMins >= warnAt) {
                return ContentLimitEvaluation.WarningDue(
                    warningType = ContentWarningType.SOCIAL_MEDIA_APPROACHING,
                    packageName = pkg,
                    usedMinutes = todaySocialMins,
                    limitMinutes = settings.socialMediaLimitMinutes
                )
            }
        }

        return ContentLimitEvaluation.Allowed
    }
}
