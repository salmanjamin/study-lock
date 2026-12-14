package com.example.ai

import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.CustomRestrictionType
import com.example.data.preferences.AppLanguage
import com.example.data.repository.StudyLockRepository

data class RestrictionDraft(
    val editingRuleId: Long? = null,
    val title: String,
    val originalCommand: String,
    val restrictionType: String,
    val targets: List<String>,
    val durationDays: Int? = null,
    val dailyLimitMinutes: Int? = null,
    val startHour: Int? = null,
    val startMinute: Int? = null,
    val endHour: Int? = null,
    val endMinute: Int? = null,
    val daysMask: Int = 127,
    val strictModeRequired: Boolean = false,
    val assistantSummary: String = ""
) {
    fun isSensitiveChange(hasConflicts: Boolean): Boolean {
        return strictModeRequired ||
            restrictionType == CustomRestrictionType.ALLOW_ONLY_CATEGORY ||
            (durationDays != null && durationDays >= 7) ||
            hasConflicts ||
            editingRuleId != null
    }
}

sealed interface AiParseOutcome {
    data class ValidProposal(
        val draft: RestrictionDraft,
        val assistantMessage: String
    ) : AiParseOutcome

    data class UnsupportedOrClarification(
        val assistantMessage: String,
        val reason: String
    ) : AiParseOutcome

    data class Error(val message: String) : AiParseOutcome
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isError: Boolean = false,
    val unsupportedReason: String? = null
)

object KnownAppCatalog {
    data class KnownApp(
        val canonicalName: String,
        val packageName: String,
        val aliases: Set<String>
    )

    val APPS = listOf(
        KnownApp("Instagram", "com.instagram.android", setOf("instagram", "insta", "ig", "ইনস্টাগ্রাম", "ইন্সটাগ্রাম")),
        KnownApp("Facebook", "com.facebook.katana", setOf("facebook", "fb", "ফেসবুক")),
        KnownApp("YouTube", "com.google.android.youtube", setOf("youtube", "yt", "ইউটিউব")),
        KnownApp("TikTok", "com.zhiliaoapp.musically", setOf("tiktok", "টিকটক")),
        KnownApp("Snapchat", "com.snapchat.android", setOf("snapchat", "স্ন্যাপচ্যাট")),
        KnownApp("X (Twitter)", "com.twitter.android", setOf("twitter", "x", "টুইটার")),
        KnownApp("WhatsApp", "com.whatsapp", setOf("whatsapp", "হোয়াটসঅ্যাপ")),
        KnownApp("Telegram", "org.telegram.messenger", setOf("telegram", "টেলিগ্রাম")),
        KnownApp("Reddit", "com.reddit.frontpage", setOf("reddit", "রেডিট")),
        KnownApp("PUBG Mobile", "com.tencent.ig", setOf("pubg", "পাবজি")),
        KnownApp("Free Fire", "com.dts.freefireth", setOf("free fire", "freefire", "ফ্রি ফায়ার"))
    )

    val SOCIAL_MEDIA_PACKAGES = listOf(
        "com.instagram.android",
        "com.facebook.katana",
        "com.zhiliaoapp.musically",
        "com.snapchat.android",
        "com.twitter.android",
        "com.reddit.frontpage"
    )

    val SOCIAL_MEDIA_ALIASES = setOf(
        "social media", "social media apps", "social apps", "সোশ্যাল মিডিয়া", "সোশ্যাল মিডিয়া অ্যাপ"
    )

    val GAMES_ALIASES = setOf(
        "games", "gaming", "gaming apps", "গেমস", "গেম"
    )

    val EDUCATIONAL_ALIASES = setOf(
        "educational apps", "education", "study apps", "learning apps",
        "এডুকেশনাল অ্যাপ", "শিক্ষামূলক অ্যাপ", "পড়াশোনার অ্যাপ"
    )

    fun canonicalizeTarget(raw: String, restrictionType: String): String {
        val cleaned = raw.trim().take(80)
        if (cleaned.isEmpty()) return ""
        val lower = cleaned.lowercase()

        if (restrictionType == CustomRestrictionType.BLOCK_WEBSITES) {
            return StudyLockRepository.normalizeDomain(cleaned) ?: cleaned.lowercase()
        }

        if (lower in SOCIAL_MEDIA_ALIASES) return "Social Media"
        if (lower in GAMES_ALIASES) return "Games"
        if (lower in EDUCATIONAL_ALIASES) return "Educational Apps"

        APPS.firstOrNull { app ->
            lower == app.canonicalName.lowercase() ||
                lower == app.packageName.lowercase() ||
                lower in app.aliases
        }?.let { return it.canonicalName }

        return cleaned
    }

    fun resolvePackageNames(target: String): List<String> {
        val lower = target.trim().lowercase()
        if (lower == "social media" || lower in SOCIAL_MEDIA_ALIASES) {
            return SOCIAL_MEDIA_PACKAGES
        }
        APPS.firstOrNull {
            lower == it.canonicalName.lowercase() || lower == it.packageName.lowercase() || lower in it.aliases
        }?.let { return listOf(it.packageName) }

        return if (lower.contains('.') && !lower.contains(' ')) listOf(lower) else emptyList()
    }
}

object RestrictionValidator {

    data class ValidationResult(
        val isValid: Boolean,
        val sanitizedDraft: RestrictionDraft? = null,
        val errorMessage: String? = null
    )

    fun validate(draft: RestrictionDraft, language: AppLanguage): ValidationResult {
        if (draft.restrictionType !in CustomRestrictionType.ALL_SUPPORTED) {
            return ValidationResult(
                isValid = false,
                errorMessage = if (language == AppLanguage.BN) {
                    "অসমর্থিত রেস্ট্রিকশন ধরন। নিরাপদ নির্ধারিত নিয়মগুলোই শুধুমাত্র অনুমোদিত।"
                } else {
                    "Unsupported restriction type. Only validated Study Lock rule types are permitted."
                }
            )
        }

        val cleanTargets = draft.targets
            .map { KnownAppCatalog.canonicalizeTarget(it, draft.restrictionType) }
            .filter { it.isNotBlank() }
            .distinct()

        if (cleanTargets.isEmpty()) {
            return ValidationResult(
                isValid = false,
                errorMessage = if (language == AppLanguage.BN) {
                    "অন্তত একটি অ্যাপ, ক্যাটাগরি বা ওয়েবসাইট নির্বাচন করুন।"
                } else {
                    "Specify at least one valid app, category, or website target."
                }
            )
        }

        if (draft.restrictionType == CustomRestrictionType.BLOCK_WEBSITES) {
            val validDomains = cleanTargets.mapNotNull { StudyLockRepository.normalizeDomain(it) }
            if (validDomains.isEmpty()) {
                return ValidationResult(
                    isValid = false,
                    errorMessage = if (language == AppLanguage.BN) {
                        "সঠিক ওয়েবসাইট ডোমেইন পাওয়া যায়নি (যেমন: reddit.com)।"
                    } else {
                        "No valid website domains were found (for example: reddit.com)."
                    }
                )
            }
        }

        val cleanDuration = when (draft.restrictionType) {
            CustomRestrictionType.BLOCK_FOR_DURATION -> (draft.durationDays ?: 7).coerceIn(1, 365)
            else -> draft.durationDays?.coerceIn(1, 365)
        }

        val cleanDailyLimit = when (draft.restrictionType) {
            CustomRestrictionType.DAILY_USAGE_LIMIT -> (draft.dailyLimitMinutes ?: 20).coerceIn(1, 720)
            else -> null
        }

        val cleanStartHour: Int?
        val cleanStartMinute: Int?
        val cleanEndHour: Int?
        val cleanEndMinute: Int?

        if (draft.restrictionType == CustomRestrictionType.SCHEDULED_LOCK) {
            cleanStartHour = (draft.startHour ?: 22).coerceIn(0, 23)
            cleanStartMinute = (draft.startMinute ?: 0).coerceIn(0, 59)
            cleanEndHour = (draft.endHour ?: 6).coerceIn(0, 23)
            cleanEndMinute = (draft.endMinute ?: 0).coerceIn(0, 59)
            if (cleanStartHour == cleanEndHour && cleanStartMinute == cleanEndMinute) {
                return ValidationResult(
                    isValid = false,
                    errorMessage = if (language == AppLanguage.BN) {
                        "শুরুর সময় এবং শেষের সময় এক হতে পারবে না।"
                    } else {
                        "Start time and end time cannot be identical."
                    }
                )
            }
        } else {
            cleanStartHour = null
            cleanStartMinute = null
            cleanEndHour = null
            cleanEndMinute = null
        }

        val safeTitle = draft.title
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .trim()
            .take(80)
            .ifBlank { cleanTargets.joinToString(", ") }

        val sanitized = draft.copy(
            title = safeTitle,
            targets = cleanTargets,
            durationDays = cleanDuration,
            dailyLimitMinutes = cleanDailyLimit,
            startHour = cleanStartHour,
            startMinute = cleanStartMinute,
            endHour = cleanEndHour,
            endMinute = cleanEndMinute,
            daysMask = draft.daysMask.coerceIn(1, 127)
        )

        return ValidationResult(isValid = true, sanitizedDraft = sanitized)
    }

    fun fromEntity(entity: CustomRestrictionEntity): RestrictionDraft = RestrictionDraft(
        editingRuleId = entity.id,
        title = entity.title,
        originalCommand = entity.originalCommand,
        restrictionType = entity.restrictionType,
        targets = entity.targetList(),
        durationDays = entity.durationDays,
        dailyLimitMinutes = entity.dailyLimitMinutes,
        startHour = entity.startHour,
        startMinute = entity.startMinute,
        endHour = entity.endHour,
        endMinute = entity.endMinute,
        daysMask = entity.daysMask,
        strictModeRequired = entity.strictModeRequired
    )
}
