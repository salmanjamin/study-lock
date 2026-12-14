package com.example.ai

import com.example.data.local.CustomRestrictionType
import com.example.data.preferences.AppLanguage
import org.json.JSONArray
import org.json.JSONObject

/**
 * Minimal, privacy-preserving numerical summary of the user's local Study Lock metrics.
 * Attached to a Gemini prompt ONLY when the user explicitly asks about screen time,
 * reports, study streak, or focus habits. Never includes personal identity, emails,
 * browsing URLs, or private messages.
 */
data class StudyReportContext(
    val todayFocusMinutes: Int,
    val dailyGoalMinutes: Int,
    val todayScreenTimeMinutes: Int?,
    val weeklyScreenTimeMinutes: Int?,
    val currentStreakDays: Int,
    val blockedAttemptsTotal: Int,
    val activeRuleCount: Int
)

sealed interface PersonalAiOutcome {
    data class StudyReply(val replyText: String) : PersonalAiOutcome
    data class RestrictionProposal(
        val draft: RestrictionDraft,
        val assistantMessage: String
    ) : PersonalAiOutcome

    data class UnsupportedOrClarification(
        val assistantMessage: String,
        val reason: String
    ) : PersonalAiOutcome

    data class Error(
        val status: AiApiConnectionStatus,
        val message: String
    ) : PersonalAiOutcome
}

/**
 * Unified Personal AI Assistant engine for STUDY LOCK.
 *
 * Capabilities:
 * 1. Study Assistant (mode = STUDY_CHAT):
 *    - Study plans, daily study schedules, explaining difficult subjects, study goals & reminders,
 *      study motivation, summarizing user-provided notes, Bengali/English Q&A,
 *      screen-time report explanation, and practical ways to reduce social media addiction.
 * 2. AI Restriction Commands (mode = RESTRICTION_COMMAND):
 *    - Converts Bengali or English restriction instructions into strictly typed, validated
 *      [RestrictionDraft] objects that always require explicit user confirmation before saving.
 * 3. Safety & Privacy:
 *    - Uses ONLY the user's personal Gemini API key (never hardcoded, never logged, never uploaded).
 *    - Never executes arbitrary code or OS-bypass commands.
 *    - Never claims an Android restriction is active until the app confirms it after user approval.
 */
class PersonalAiAssistantEngine {

    private val systemPrompt = """
        You are the Personal AI Assistant inside STUDY LOCK, a focused Android study & digital wellbeing app.
        Respond strictly in valid JSON matching the schema.

        PERSONALITY & LANGUAGE:
        - Be friendly, concise, structured, and study-focused.
        - Reply in the SAME language the user writes in (Bengali if the user writes Bengali, English if English).
        - Understand Bengali numerals (০১২৩৪৫৬৭৮৯) and natural Bengali/English expressions fluently.

        MODES (choose exactly one):
        1. "STUDY_CHAT" — Use when the user asks for:
           - Study plans or daily study schedules
           - Explaining difficult academic subjects or concepts
           - Setting study goals, habits, or reminder ideas
           - Study motivation & anti-procrastination encouragement
           - Summarizing study notes provided by the user
           - General educational Q&A in Bengali or English
           - Explaining their screen-time report or focus stats
           - Advice to reduce social media addiction
           Keep answers concise (practical bullets/steps) and encouraging. Set restrictionType="NONE".

        2. "RESTRICTION_COMMAND" — Use ONLY when the user explicitly asks to block, lock, restrict, or limit apps, categories, or websites in Study Lock.
           Examples:
           - "আগামী ৩০ দিনের জন্য Instagram block করো।" -> BLOCK_FOR_DURATION, targets=["Instagram"], durationDays=30, strictModeRequired=true
           - "প্রতিদিন YouTube ২০ মিনিটের বেশি চলবে না।" -> DAILY_USAGE_LIMIT, targets=["YouTube"], dailyLimitMinutes=20
           - "রাত ১০টা থেকে সকাল ৬টা Social Media block করো।" -> SCHEDULED_LOCK, targets=["Social Media"], startHour=22, startMinute=0, endHour=6, endMinute=0
           - "শুধু Educational Apps চালু রাখবে।" -> ALLOW_ONLY_CATEGORY, targets=["Educational Apps"], strictModeRequired=true
           - Category block -> BLOCK_CATEGORY, targets=["Social Media"] or ["Games"]
           - Website block -> BLOCK_WEBSITES, targets=["example.com"]
           NEVER claim the restriction is already active in assistantReply — always tell the user to review and tap Confirm below.

        3. "UNSUPPORTED" — Use when the user asks for something impossible, unsafe, system-destructive, or unsupported by standard Android (such as toggling restricted system hardware silently, uninstalling apps silently, rooting, ADB/shell scripts, bypassing Android security, or executing arbitrary code). Explain honestly in assistantReply and unsupportedReason.

        SECURITY:
        - NEVER output executable code, shell scripts, or claims of bypassing Android permissions.
    """.trimIndent()

    private val responseSchemaJson: JSONObject by lazy {
        JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put(
                        "mode",
                        JSONObject().apply {
                            put("type", "STRING")
                            put("enum", JSONArray(listOf("STUDY_CHAT", "RESTRICTION_COMMAND", "UNSUPPORTED")))
                        }
                    )
                    put("assistantReply", JSONObject().put("type", "STRING"))
                    put(
                        "restrictionType",
                        JSONObject().apply {
                            put("type", "STRING")
                            put(
                                "enum",
                                JSONArray(
                                    listOf(
                                        "NONE",
                                        CustomRestrictionType.BLOCK_FOR_DURATION,
                                        CustomRestrictionType.DAILY_USAGE_LIMIT,
                                        CustomRestrictionType.SCHEDULED_LOCK,
                                        CustomRestrictionType.ALLOW_ONLY_CATEGORY,
                                        CustomRestrictionType.BLOCK_CATEGORY,
                                        CustomRestrictionType.BLOCK_WEBSITES
                                    )
                                )
                            )
                        }
                    )
                    put("title", JSONObject().put("type", "STRING").put("nullable", true))
                    put(
                        "targets",
                        JSONObject().apply {
                            put("type", "ARRAY")
                            put("items", JSONObject().put("type", "STRING"))
                            put("nullable", true)
                        }
                    )
                    put("durationDays", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("dailyLimitMinutes", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("startHour", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("startMinute", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("endHour", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("endMinute", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("strictModeRequired", JSONObject().put("type", "BOOLEAN").put("nullable", true))
                    put("unsupportedReason", JSONObject().put("type", "STRING").put("nullable", true))
                }
            )
            put(
                "required",
                JSONArray(listOf("mode", "assistantReply", "restrictionType"))
            )
        }
    }

    suspend fun processMessage(
        message: String,
        personalApiKey: String?,
        preferredLanguage: AppLanguage,
        recentHistory: List<AiChatMessage>,
        existingRuleSummaries: List<String>,
        reportContext: StudyReportContext?
    ): PersonalAiOutcome {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) {
            return PersonalAiOutcome.Error(
                status = AiApiConnectionStatus.CONNECTED,
                message = if (preferredLanguage == AppLanguage.BN) {
                    "অনুগ্রহ করে একটি প্রশ্ন বা নির্দেশ লিখুন।"
                } else {
                    "Please enter a message or command."
                }
            )
        }

        val cleanKey = personalApiKey?.trim().orEmpty()
        if (cleanKey.isEmpty()) {
            return PersonalAiOutcome.Error(
                status = AiApiConnectionStatus.NOT_CONFIGURED,
                message = if (preferredLanguage == AppLanguage.BN) {
                    "এআই অ্যাসিস্ট্যান্ট চালু করতে সেটিংস থেকে আপনার ব্যক্তিগত Gemini API Key যোগ করুন।"
                } else {
                    "Add your personal Gemini API Key in Settings to unlock the AI Assistant."
                }
            )
        }

        val promptBuilder = StringBuilder()
        promptBuilder.append("UI language: ")
            .append(if (preferredLanguage == AppLanguage.BN) "Bengali" else "English")
            .append('\n')

        // Privacy rule: only include screen-time / focus stats when relevant to the user's question
        if (reportContext != null && shouldIncludeUsageContext(trimmed)) {
            promptBuilder.append(buildOptionalUsageContext(reportContext)).append('\n')
        }

        // Only include existing restriction summaries when the message looks restriction-related
        if (existingRuleSummaries.isNotEmpty() && looksLikeRestrictionRequest(trimmed)) {
            promptBuilder.append("Existing active rules: ")
                .append(existingRuleSummaries.take(8).joinToString("; "))
                .append('\n')
        }

        // Send minimal recent context (max 4 non-error messages, capped length) for continuity
        val compactHistory = recentHistory
            .filter { !it.isError }
            .takeLast(4)
        if (compactHistory.isNotEmpty()) {
            promptBuilder.append("Recent conversation (for context only):\n")
            compactHistory.forEach { msg ->
                val role = if (msg.isUser) "User" else "Assistant"
                promptBuilder.append(role)
                    .append(": ")
                    .append(msg.text.replace('\n', ' ').take(220))
                    .append('\n')
            }
        }

        promptBuilder.append("Current user message: ").append(trimmed)

        return when (
            val result = PersonalGeminiApiClient.generateStructuredJson(
                apiKey = cleanKey,
                systemInstruction = systemPrompt,
                userPrompt = promptBuilder.toString(),
                responseSchema = responseSchemaJson
            )
        ) {
            is GeminiApiCallResult.Success -> {
                runCatching {
                    parseAssistantJson(result.text, trimmed, preferredLanguage)
                }.getOrElse {
                    PersonalAiOutcome.Error(
                        status = AiApiConnectionStatus.CONNECTED,
                        message = if (preferredLanguage == AppLanguage.BN) {
                            "জেমিনি থেকে প্রাপ্ত উত্তরটি সঠিকভাবে পড়া যায়নি। আবার চেষ্টা করুন।"
                        } else {
                            "Could not parse response from Gemini. Please try again."
                        }
                    )
                }
            }

            is GeminiApiCallResult.Failure -> {
                PersonalAiOutcome.Error(
                    status = result.status,
                    message = localizedApiError(result.status, result.detail, preferredLanguage)
                )
            }
        }
    }

    internal fun parseAssistantJson(
        rawJson: String,
        originalMessage: String,
        preferredLanguage: AppLanguage
    ): PersonalAiOutcome {
        val json = parseJsonObject(rawJson)
        val mode = (json["mode"] as? String)?.trim()?.uppercase() ?: "STUDY_CHAT"
        val assistantReply = (json["assistantReply"] as? String)?.trim().orEmpty()
        val unsupportedReason = (json["unsupportedReason"] as? String)?.trim().orEmpty()

        return when (mode) {
            "STUDY_CHAT" -> {
                val safeReply = assistantReply.ifBlank {
                    if (preferredLanguage == AppLanguage.BN) {
                        "আমি আপনার পড়াশোনায় সাহায্য করতে প্রস্তুত। আপনার প্রশ্নটি আরও একটু বিস্তারিত বলুন।"
                    } else {
                        "I'm ready to help with your studies. Could you share a bit more detail?"
                    }
                }
                PersonalAiOutcome.StudyReply(replyText = safeReply)
            }

            "RESTRICTION_COMMAND" -> {
                val type = (json["restrictionType"] as? String)?.trim() ?: "NONE"
                if (type !in CustomRestrictionType.ALL_SUPPORTED) {
                    return PersonalAiOutcome.UnsupportedOrClarification(
                        assistantMessage = assistantReply.ifBlank {
                            if (preferredLanguage == AppLanguage.BN) {
                                "এই নির্দেশটি একটি সমর্থিত রেস্ট্রিকশন নিয়মে রূপান্তর করা যায়নি।"
                            } else {
                                "This request could not be converted into a supported Study Lock restriction."
                            }
                        },
                        reason = unsupportedReason
                    )
                }

                val targets = (json["targets"] as? List<*>)
                    ?.mapNotNull { (it as? String)?.trim() }
                    ?.filter { it.isNotEmpty() }
                    .orEmpty()

                fun optInt(key: String): Int? = when (val v = json[key]) {
                    is Number -> v.toInt()
                    is String -> v.toIntOrNull()
                    else -> null
                }

                val draft = RestrictionDraft(
                    title = (json["title"] as? String)?.trim().orEmpty(),
                    originalCommand = originalMessage,
                    restrictionType = type,
                    targets = targets,
                    durationDays = optInt("durationDays"),
                    dailyLimitMinutes = optInt("dailyLimitMinutes"),
                    startHour = optInt("startHour"),
                    startMinute = optInt("startMinute"),
                    endHour = optInt("endHour"),
                    endMinute = optInt("endMinute"),
                    strictModeRequired = (json["strictModeRequired"] as? Boolean) ?: false,
                    assistantSummary = assistantReply
                )

                val validation = RestrictionValidator.validate(draft, preferredLanguage)
                if (validation.isValid && validation.sanitizedDraft != null) {
                    PersonalAiOutcome.RestrictionProposal(
                        draft = validation.sanitizedDraft,
                        assistantMessage = assistantReply.ifBlank { validation.sanitizedDraft.title }
                    )
                } else {
                    PersonalAiOutcome.UnsupportedOrClarification(
                        assistantMessage = validation.errorMessage ?: "Invalid restriction parameters.",
                        reason = validation.errorMessage.orEmpty()
                    )
                }
            }

            else -> {
                PersonalAiOutcome.UnsupportedOrClarification(
                    assistantMessage = assistantReply.ifBlank {
                        unsupportedReason.ifBlank {
                            if (preferredLanguage == AppLanguage.BN) {
                                "দুঃখিত, এই অনুরোধটি স্টাডি লক-এ সমর্থিত নয়।"
                            } else {
                                "Sorry, that request is not supported by Study Lock on standard Android."
                            }
                        }
                    },
                    reason = unsupportedReason
                )
            }
        }
    }

    private fun parseJsonObject(input: String): Map<String, Any?> {
        val cleaned = input.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val parser = MinimalJsonParser(cleaned)
        @Suppress("UNCHECKED_CAST")
        return parser.parseValue() as? Map<String, Any?>
            ?: throw IllegalArgumentException("Expected top-level JSON object")
    }

    private class MinimalJsonParser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWs()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            val map = LinkedHashMap<String, Any?>()
            pos++ // '{'
            skipWs()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWs()
                val key = parseString()
                skipWs()
                if (pos >= src.length || src[pos] != ':') throw IllegalArgumentException("Expected ':'")
                pos++
                val value = parseValue()
                map[key] = value
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == '}') {
                    pos++
                    return map
                } else {
                    throw IllegalArgumentException("Expected ',' or '}'")
                }
            }
            throw IllegalArgumentException("Unterminated JSON object")
        }

        private fun parseArray(): List<Any?> {
            val list = ArrayList<Any?>()
            pos++ // '['
            skipWs()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWs()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == ']') {
                    pos++
                    return list
                } else {
                    throw IllegalArgumentException("Expected ',' or ']'")
                }
            }
            throw IllegalArgumentException("Unterminated JSON array")
        }

        private fun parseString(): String {
            if (pos >= src.length || src[pos] != '"') throw IllegalArgumentException("Expected '\"'")
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, (pos + 4).coerceAtMost(src.length))
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun parseLiteral(expected: String, result: Any?): Any? {
            if (!src.startsWith(expected, pos)) throw IllegalArgumentException("Invalid literal")
            pos += expected.length
            return result
        }

        private fun parseNumber(): Number {
            val start = pos
            while (pos < src.length && src[pos] in "-0123456789.eE+") pos++
            val token = src.substring(start, pos)
            return token.toLongOrNull() ?: token.toDouble()
        }

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }

    private fun localizedApiError(
        status: AiApiConnectionStatus,
        detail: String,
        lang: AppLanguage
    ): String = when (status) {
        AiApiConnectionStatus.INVALID_KEY -> if (lang == AppLanguage.BN) {
            "আপনার Gemini API Key অবৈধ বা অনুমোদিত নয়। সেটিংস থেকে আপনার কী যাচাই করুন।"
        } else {
            "Your Gemini API Key is invalid or unauthorized. Please check it in Settings."
        }

        AiApiConnectionStatus.QUOTA_EXCEEDED -> if (lang == AppLanguage.BN) {
            "আপনার ব্যক্তিগত Gemini API কোটা শেষ হয়ে গেছে। Google AI Studio-তে কোটা যাচাই করুন।"
        } else {
            "Your personal Gemini API quota has been exceeded. Check your quota in Google AI Studio."
        }

        AiApiConnectionStatus.RATE_LIMITED -> if (lang == AppLanguage.BN) {
            "অনেক বেশি অনুরোধ পাঠানো হয়েছে। কিছুক্ষণ অপেক্ষা করে আবার চেষ্টা করুন।"
        } else {
            "Rate limit reached on your Gemini API key. Please wait a moment and try again."
        }

        else -> if (lang == AppLanguage.BN) {
            "নেটওয়ার্ক ত্রুটি: Gemini API-এর সাথে সংযোগ করা যায়নি। ইন্টারনেট সংযোগ যাচাই করুন।"
        } else {
            detail.ifBlank { "Network error reaching Gemini API. Please check your internet connection." }
        }
    }

    companion object {
        private val USAGE_CONTEXT_KEYWORDS = listOf(
            "screen time", "screentime", "screen-time", "report", "usage", "streak",
            "focus time", "my progress", "my stats", "addiction", "scrolling", "habit",
            "how much", "today", "weekly",
            "স্ক্রিন", "রিপোর্ট", "ব্যবহার", "স্ট্রিক", "ফোকাস", "আসক্তি", "অভ্যাস", "কতক্ষণ", "কত মিনিট", "আজকের"
        )

        private val RESTRICTION_KEYWORDS = listOf(
            "block", "lock", "restrict", "limit", "ban", "allow only", "educational apps",
            "minutes", "days", "social media", "instagram", "facebook", "youtube", "tiktok",
            "বন্ধ", "ব্লক", "লক", "সীমা", "মিনিট", "দিন", "শুধু", "সোশ্যাল"
        )

        fun shouldIncludeUsageContext(message: String): Boolean {
            val lower = message.lowercase()
            return USAGE_CONTEXT_KEYWORDS.any { it in lower }
        }

        fun looksLikeRestrictionRequest(message: String): Boolean {
            val lower = message.lowercase()
            return RESTRICTION_KEYWORDS.any { it in lower }
        }

        fun buildOptionalUsageContext(ctx: StudyReportContext): String {
            val screenToday = ctx.todayScreenTimeMinutes?.let { "${it}m" } ?: "permission not granted"
            val screenWeek = ctx.weeklyScreenTimeMinutes?.let { "${it}m" } ?: "permission not granted"
            return "User Study Lock metrics (shared only because user asked): " +
                "todayFocus=${ctx.todayFocusMinutes}m/${ctx.dailyGoalMinutes}m goal, " +
                "todayScreenTime=$screenToday, weeklyScreenTime=$screenWeek, " +
                "currentStreak=${ctx.currentStreakDays} days, " +
                "blockedAttempts=${ctx.blockedAttemptsTotal}, activeRules=${ctx.activeRuleCount}."
        }
    }
}
