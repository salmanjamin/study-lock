package com.example.blocker

import com.example.ai.KnownAppCatalog
import com.example.data.local.BlockReasonCode
import com.example.data.local.BlockerRuleEntity
import com.example.data.local.BlockerRuleType
import com.example.data.local.BuiltInRuleKeys
import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.CustomRestrictionType
import com.example.data.local.ScheduleEntity
import com.example.system.ScheduleEvaluator

sealed interface BlockDecision {
    data object Allowed : BlockDecision
    data class Blocked(
        val packageName: String,
        val appLabel: String,
        val reasonCode: String,
        val ruleTitle: String,
        val matchedRuleKey: String? = null
    ) : BlockDecision
}

object AppBlockingEvaluator {

    val POPULAR_GAME_PACKAGES = setOf(
        "com.tencent.ig",
        "com.pubg.imobile",
        "com.dts.freefireth",
        "com.dts.freefiremax",
        "com.supercell.clashofclans",
        "com.supercell.clashroyale",
        "com.supercell.brawlstars",
        "com.mojang.minecraftpe",
        "com.roblox.client",
        "com.activision.callofduty.shooter",
        "com.king.candycrushsaga",
        "com.kiloo.subwaysurf",
        "com.mobile.legends"
    )

    val POPULAR_SELECTABLE_APPS = listOf(
        "Instagram" to "com.instagram.android",
        "Facebook" to "com.facebook.katana",
        "YouTube" to "com.google.android.youtube",
        "TikTok" to "com.zhiliaoapp.musically",
        "Snapchat" to "com.snapchat.android",
        "X (Twitter)" to "com.twitter.android",
        "PUBG Mobile" to "com.tencent.ig",
        "Free Fire" to "com.dts.freefireth",
        "Roblox" to "com.roblox.client",
        "Subway Surfers" to "com.kiloo.subwaysurf"
    )

    private val SYSTEM_SAFE_PREFIXES = listOf(
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.emergency",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.launcher",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.oneplus.launcher",
        "com.android.inputmethod",
        "com.google.android.inputmethod"
    )

    fun isSystemEssentialPackage(packageName: String, ownPackageName: String): Boolean {
        val pkg = packageName.trim().lowercase()
        if (pkg.isEmpty() || pkg == ownPackageName.lowercase()) return true
        return SYSTEM_SAFE_PREFIXES.any { prefix ->
            pkg == prefix || pkg.startsWith("$prefix.")
        } || pkg.contains("launcher") || pkg.contains("inputmethod") || pkg.contains("keyboard")
    }

    fun evaluateForegroundApp(
        foregroundPackage: String,
        ownPackageName: String,
        blockerRules: List<BlockerRuleEntity>,
        schedules: List<ScheduleEntity>,
        customRestrictions: List<CustomRestrictionEntity>,
        educationalWhitelistPackages: Set<String>,
        todayUsageByPackage: Map<String, Int>,
        isFocusSessionActive: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        activeRegainPackage: String? = null
    ): BlockDecision {
        val pkg = foregroundPackage.trim().lowercase()
        if (isSystemEssentialPackage(pkg, ownPackageName)) {
            return BlockDecision.Allowed
        }

        val normalizedEduWhitelist = educationalWhitelistPackages.map { it.trim().lowercase() }.toSet()
        // Educational Whitelist ALWAYS exempts the app from blocking
        if (pkg in normalizedEduWhitelist) {
            return BlockDecision.Allowed
        }

        // Active Time Regain Pass temporarily unlocks the chosen app until expiry (disabled during active Focus)
        if (!isFocusSessionActive && !activeRegainPackage.isNullOrBlank() &&
            pkg.equals(activeRegainPackage.trim(), ignoreCase = true)
        ) {
            return BlockDecision.Allowed
        }

        val friendlyLabel = resolveFriendlyLabel(pkg, blockerRules)

        // 1. Active ALLOW_ONLY_CATEGORY ("Educational Apps Only")
        val allowOnlyRule = customRestrictions.firstOrNull {
            it.isEnabled && it.restrictionType == CustomRestrictionType.ALLOW_ONLY_CATEGORY
        }
        if (allowOnlyRule != null) {
            return BlockDecision.Blocked(
                packageName = pkg,
                appLabel = friendlyLabel,
                reasonCode = BlockReasonCode.ALLOW_ONLY_EDU,
                ruleTitle = allowOnlyRule.title
            )
        }

        // 2. Active Custom Restrictions: BLOCK_FOR_DURATION & BLOCK_CATEGORY
        for (rule in customRestrictions) {
            if (!rule.isEnabled) continue
            if (rule.expiresAtMillis != null && rule.expiresAtMillis <= nowMillis) continue

            if (rule.restrictionType == CustomRestrictionType.BLOCK_FOR_DURATION ||
                rule.restrictionType == CustomRestrictionType.BLOCK_CATEGORY
            ) {
                if (matchesRestrictionTargets(pkg, rule.targetList())) {
                    return BlockDecision.Blocked(
                        packageName = pkg,
                        appLabel = friendlyLabel,
                        reasonCode = BlockReasonCode.APP_BLOCKED,
                        ruleTitle = rule.title
                    )
                }
            }
        }

        // 3. Enabled Blocker Rules (Custom Apps, Social Media Apps, Games)
        for (rule in blockerRules) {
            if (!rule.isEnabled) continue
            when (rule.ruleType) {
                BlockerRuleType.CUSTOM_APP -> {
                    if (rule.target.equals(pkg, ignoreCase = true)) {
                        return BlockDecision.Blocked(
                            packageName = pkg,
                            appLabel = rule.label.ifBlank { friendlyLabel },
                            reasonCode = BlockReasonCode.APP_BLOCKED,
                            ruleTitle = rule.label,
                            matchedRuleKey = rule.ruleKey
                        )
                    }
                }
                BlockerRuleType.APP_CATEGORY -> {
                    if (rule.ruleKey == BuiltInRuleKeys.SOCIAL_MEDIA_APPS &&
                        pkg in KnownAppCatalog.SOCIAL_MEDIA_PACKAGES
                    ) {
                        return BlockDecision.Blocked(
                            packageName = pkg,
                            appLabel = friendlyLabel,
                            reasonCode = BlockReasonCode.APP_BLOCKED,
                            ruleTitle = rule.label,
                            matchedRuleKey = rule.ruleKey
                        )
                    }
                    if (rule.ruleKey == BuiltInRuleKeys.GAMES && isGamePackage(pkg)) {
                        return BlockDecision.Blocked(
                            packageName = pkg,
                            appLabel = friendlyLabel,
                            reasonCode = BlockReasonCode.APP_BLOCKED,
                            ruleTitle = rule.label,
                            matchedRuleKey = rule.ruleKey
                        )
                    }
                }
            }
        }

        // 4. Scheduled App Restrictions (Custom AI SCHEDULED_LOCK)
        for (rule in customRestrictions) {
            if (!rule.isEnabled || rule.restrictionType != CustomRestrictionType.SCHEDULED_LOCK) continue
            if (rule.startHour == null || rule.endHour == null) continue
            val tempSchedule = ScheduleEntity(
                title = rule.title,
                startHour = rule.startHour,
                startMinute = rule.startMinute ?: 0,
                endHour = rule.endHour,
                endMinute = rule.endMinute ?: 0,
                daysMask = rule.daysMask,
                isDaily = rule.daysMask == 127,
                isEnabled = true
            )
            if (ScheduleEvaluator.isScheduleActiveNow(tempSchedule, nowMillis) &&
                matchesRestrictionTargets(pkg, rule.targetList())
            ) {
                return BlockDecision.Blocked(
                    packageName = pkg,
                    appLabel = friendlyLabel,
                    reasonCode = BlockReasonCode.SCHEDULED_LOCK,
                    ruleTitle = rule.title
                )
            }
        }

        // 5. Active Focus/Lock Schedules or Active Focus Session (blocks distracting social/game/custom apps)
        val activeSchedules = ScheduleEvaluator.findActiveSchedules(schedules, nowMillis)
        val isDistractingTarget = pkg in KnownAppCatalog.SOCIAL_MEDIA_PACKAGES ||
            POPULAR_SELECTABLE_APPS.any { it.second.equals(pkg, ignoreCase = true) } ||
            isGamePackage(pkg) ||
            blockerRules.any {
                it.ruleType == BlockerRuleType.CUSTOM_APP && it.target.equals(pkg, ignoreCase = true)
            }

        if (activeSchedules.isNotEmpty() && isDistractingTarget) {
            return BlockDecision.Blocked(
                packageName = pkg,
                appLabel = friendlyLabel,
                reasonCode = BlockReasonCode.SCHEDULED_LOCK,
                ruleTitle = activeSchedules.first().title
            )
        }

        if (isFocusSessionActive && isDistractingTarget) {
            return BlockDecision.Blocked(
                packageName = pkg,
                appLabel = friendlyLabel,
                reasonCode = BlockReasonCode.ACTIVE_FOCUS_SESSION,
                ruleTitle = "Active Focus Session"
            )
        }

        // 6. Daily Usage Limit Exceeded (backed by real Android UsageStatsManager data)
        for (rule in customRestrictions) {
            if (!rule.isEnabled || rule.restrictionType != CustomRestrictionType.DAILY_USAGE_LIMIT) continue
            val limitMinutes = rule.dailyLimitMinutes ?: continue
            if (matchesRestrictionTargets(pkg, rule.targetList())) {
                val usedToday = todayUsageByPackage[pkg] ?: 0
                if (usedToday >= limitMinutes) {
                    return BlockDecision.Blocked(
                        packageName = pkg,
                        appLabel = friendlyLabel,
                        reasonCode = BlockReasonCode.DAILY_LIMIT_REACHED,
                        ruleTitle = rule.title
                    )
                }
            }
        }

        return BlockDecision.Allowed
    }

    fun isGamePackage(packageName: String): Boolean {
        val pkg = packageName.lowercase()
        return pkg in POPULAR_GAME_PACKAGES ||
            pkg.contains(".game.") ||
            pkg.contains("games.") ||
            pkg.contains("supercell") ||
            pkg.contains("garena")
    }

    private fun matchesRestrictionTargets(pkg: String, targets: List<String>): Boolean {
        for (target in targets) {
            val lower = target.lowercase()
            if (lower == "games" && isGamePackage(pkg)) return true
            if (lower == "social media" && pkg in KnownAppCatalog.SOCIAL_MEDIA_PACKAGES) return true
            val resolved = KnownAppCatalog.resolvePackageNames(target)
            if (resolved.any { it.equals(pkg, ignoreCase = true) }) return true
        }
        return false
    }

    private fun resolveFriendlyLabel(pkg: String, rules: List<BlockerRuleEntity>): String {
        rules.firstOrNull { it.target.equals(pkg, ignoreCase = true) }?.label?.let {
            if (it.isNotBlank()) return it
        }
        KnownAppCatalog.APPS.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }?.let {
            return it.canonicalName
        }
        POPULAR_SELECTABLE_APPS.firstOrNull { it.second.equals(pkg, ignoreCase = true) }?.let {
            return it.first
        }
        return pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }
}
