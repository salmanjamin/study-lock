package com.example.ai

import com.example.data.local.CustomRestrictionType
import com.example.data.preferences.AppLanguage
import org.json.JSONArray
import org.json.JSONObject

/**
 * Converts natural-language Bengali or English restriction instructions into strictly typed,
 * validated JSON restriction rules using the user's OWN personal Gemini API Key via the
 * official Gemini REST API.
 *
 * Security guarantees:
 * - Never uses a shared developer API key or hardcoded key.
 * - Requires a valid user-provided API key before executing any request.
 * - Only parses data matching the fixed JSON schema (`responseSchema`).
 * - Never generates or executes arbitrary code, shell commands, or dynamic scripts.
 */
class GeminiRestrictionParser {

    private val systemPrompt = """
        You are Study Lock's AI Custom Restriction Engine parser.
        Your ONLY job is to convert Bengali or English personal digital wellbeing commands into a single structured JSON rule matching the schema.

        RULES:
        1. Understand both Bengali (including Bengali numerals like ০১২৩৪৫৬৭৮৯ and phrases like 'আগামী ৩০ দিনের জন্য', 'প্রতিদিন সর্বোচ্চ ২০ মিনিট', 'রাত ১০টা থেকে সকাল ৬টা', 'শুধু Educational Apps চালু রাখো') and English fluently.
        2. Map intents accurately:
           - Blocking specific app(s) for N days (e.g., "আগামী ৩০ দিনের জন্য Instagram বন্ধ করো", "আগামী ৭ দিন Facebook বন্ধ রাখো") -> BLOCK_FOR_DURATION, targets=["Instagram"] or ["Facebook"], durationDays=30 or 7, strictModeRequired=true if "lock" or >=7 days.
           - Daily time cap for an app (e.g., "প্রতিদিন YouTube সর্বোচ্চ ২০ মিনিট ব্যবহার করতে পারব") -> DAILY_USAGE_LIMIT, targets=["YouTube"], dailyLimitMinutes=20.
           - Time window lock (e.g., "রাত ১০টা থেকে সকাল ৬টা পর্যন্ত Social Media বন্ধ রাখো") -> SCHEDULED_LOCK, targets=["Social Media"], startHour=22, startMinute=0, endHour=6, endMinute=0.
           - Allow-only category (e.g., "শুধু Educational Apps চালু রাখো", "Keep only educational apps allowed") -> ALLOW_ONLY_CATEGORY, targets=["Educational Apps"], strictModeRequired=true.
           - Category block without duration/schedule -> BLOCK_CATEGORY, targets=["Social Media"] or ["Games"].
           - Domain/website block -> BLOCK_WEBSITES, targets=["example.com"].
        3. NEVER output code, shell commands, ADB scripts, or promises that Android will secretly bypass OS restrictions.
        4. If the prompt asks for something impossible, harmful, system-destructive (like factory reset, uninstalling apps silently, spying on others), or unrelated to digital wellbeing, set supported=false, restrictionType="UNSUPPORTED", and explain clearly in unsupportedReason and assistantReply.
        5. Respond in the same language the user used (Bengali if Bengali, English if English).
    """.trimIndent()

    private val responseSchemaJson: JSONObject by lazy {
        JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put("supported", JSONObject().put("type", "BOOLEAN"))
                    put(
                        "restrictionType",
                        JSONObject().apply {
                            put("type", "STRING")
                            put(
                                "enum",
                                JSONArray(
                                    listOf(
                                        CustomRestrictionType.BLOCK_FOR_DURATION,
                                        CustomRestrictionType.DAILY_USAGE_LIMIT,
                                        CustomRestrictionType.SCHEDULED_LOCK,
                                        CustomRestrictionType.ALLOW_ONLY_CATEGORY,
                                        CustomRestrictionType.BLOCK_CATEGORY,
                                        CustomRestrictionType.BLOCK_WEBSITES,
                                        "UNSUPPORTED"
                                    )
                                )
                            )
                        }
                    )
                    put("title", JSONObject().put("type", "STRING"))
                    put(
                        "targets",
                        JSONObject().apply {
                            put("type", "ARRAY")
                            put("items", JSONObject().put("type", "STRING"))
                        }
                    )
                    put("durationDays", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("dailyLimitMinutes", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("startHour", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("startMinute", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("endHour", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("endMinute", JSONObject().put("type", "INTEGER").put("nullable", true))
                    put("strictModeRequired", JSONObject().put("type", "BOOLEAN"))
                    put("assistantReply", JSONObject().put("type", "STRING"))
                    put("unsupportedReason", JSONObject().put("type", "STRING").put("nullable", true))
                }
            )
            put(
                "required",
                JSONArray(
                    listOf(
                        "supported",
                        "restrictionType",
                        "title",
                        "targets",
                        "strictModeRequired",
                        "assistantReply"
                    )
                )
            )
        }
    }

    suspend fun parseUserCommand(
        command: String,
        personalApiKey: String?,
        preferredLanguage: AppLanguage,
        existingRuleSummaries: List<String>
    ): AiParseOutcome {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) {
            return AiParseOutcome.Error(
                if (preferredLanguage == AppLanguage.BN) {
                    "অনুগ্রহ করে একটি রেস্ট্রিকশন নির্দেশ লিখুন।"
                } else {
                    "Please enter a restriction command."
                }
            )
        }

        val cleanKey = personalApiKey?.trim().orEmpty()
        if (cleanKey.isEmpty()) {
            return AiParseOutcome.Error(
                if (preferredLanguage == AppLanguage.BN) {
                    "এআই রেস্ট্রিকশন আনলক করতে আপনার ব্যক্তিগত Gemini API Key যোগ করুন।"
                } else {
                    "Add your personal Gemini API Key to unlock AI Restrictions."
                }
            )
        }

        val contextBlock = if (existingRuleSummaries.isEmpty()) {
            "Existing saved rules: none."
        } else {
            "Existing saved rules:\n" + existingRuleSummaries.joinToString("\n") { "- $it" }
        }

        val fullPrompt = """
            App UI language: ${if (preferredLanguage == AppLanguage.BN) "Bengali" else "English"}
            $contextBlock
            User command: $trimmed
        """.trimIndent()

        return when (
            val result = PersonalGeminiApiClient.generateStructuredJson(
                apiKey = cleanKey,
                systemInstruction = systemPrompt,
                userPrompt = fullPrompt,
                responseSchema = responseSchemaJson
            )
        ) {
            is GeminiApiCallResult.Success -> {
                runCatching {
                    parseStructuredJson(result.text, trimmed, preferredLanguage)
                }.getOrElse {
                    AiParseOutcome.Error(
                        if (preferredLanguage == AppLanguage.BN) {
                            "জেমিনি থেকে প্রাপ্ত উত্তরটি সঠিকভাবে পড়া যায়নি। আবার চেষ্টা করুন।"
                        } else {
                            "Could not parse structured restriction from Gemini response. Please try again."
                        }
                    )
                }
            }

            is GeminiApiCallResult.Failure -> {
                AiParseOutcome.Error(
                    localizedApiError(result.status, result.detail, preferredLanguage)
                )
            }
        }
    }

    private fun localizedApiError(
        status: AiApiConnectionStatus,
        detail: String,
        lang: AppLanguage
    ): String = when (status) {
        AiApiConnectionStatus.INVALID_KEY -> if (lang == AppLanguage.BN) {
            "আপনার Gemini API Key অবৈধ বা অনুমোদিত নয়। 'আমার এআই কনফিগারেশন' থেকে কী যাচাই করুন।"
        } else {
            "Your Gemini API Key is invalid or unauthorized. Please check it in My AI Configuration."
        }

        AiApiConnectionStatus.QUOTA_EXCEEDED -> if (lang == AppLanguage.BN) {
            "আপনার Gemini API কোটা শেষ হয়ে গেছে। Google AI Studio-তে আপনার কোটা চেক করুন।"
        } else {
            "Your personal Gemini API quota has been exceeded. Check your quota in Google AI Studio."
        }

        AiApiConnectionStatus.RATE_LIMITED -> if (lang == AppLanguage.BN) {
            "অনেক বেশি অনুরোধ পাঠানো হয়েছে। কিছুক্ষণ অপেক্ষা করে আবার চেষ্টা করুন।"
        } else {
            "Rate limit reached on your Gemini API key. Please wait a moment and try again."
        }

        else -> if (lang == AppLanguage.BN) {
            "নেটওয়ার্ক ত্রুটি: Gemini API-এর সাথে সংযোগ করা যায়নি। ইন্টারনেট যাচাই করুন।"
        } else {
            detail.ifBlank { "Network error reaching Gemini API. Please check your internet connection." }
        }
    }

    internal fun parseStructuredJson(
        rawJson: String,
        originalCommand: String,
        preferredLanguage: AppLanguage
    ): AiParseOutcome {
        val json = JSONObject(rawJson)
        val supported = json.optBoolean("supported", false)
        val type = json.optString("restrictionType", "UNSUPPORTED")
        val assistantReply = json.optString("assistantReply", "").trim()
        val unsupportedReason = json.optString("unsupportedReason", "").trim()

        if (!supported || type == "UNSUPPORTED" || type !in CustomRestrictionType.ALL_SUPPORTED) {
            return AiParseOutcome.UnsupportedOrClarification(
                assistantMessage = assistantReply.ifBlank {
                    unsupportedReason.ifBlank {
                        if (preferredLanguage == AppLanguage.BN) {
                            "এই নির্দেশটি একটি বৈধ রেস্ট্রিকশন নিয়মে রূপান্তর করা যায়নি।"
                        } else {
                            "This instruction could not be converted into a supported restriction rule."
                        }
                    }
                },
                reason = unsupportedReason
            )
        }

        val targetsArray = json.optJSONArray("targets")
        val targets = mutableListOf<String>()
        if (targetsArray != null) {
            for (i in 0 until targetsArray.length()) {
                val t = targetsArray.optString(i, "").trim()
                if (t.isNotEmpty()) targets.add(t)
            }
        }

        val draft = RestrictionDraft(
            title = json.optString("title", "").trim(),
            originalCommand = originalCommand,
            restrictionType = type,
            targets = targets,
            durationDays = if (json.isNull("durationDays")) null else json.optInt("durationDays"),
            dailyLimitMinutes = if (json.isNull("dailyLimitMinutes")) null else json.optInt("dailyLimitMinutes"),
            startHour = if (json.isNull("startHour")) null else json.optInt("startHour"),
            startMinute = if (json.isNull("startMinute")) null else json.optInt("startMinute"),
            endHour = if (json.isNull("endHour")) null else json.optInt("endHour"),
            endMinute = if (json.isNull("endMinute")) null else json.optInt("endMinute"),
            strictModeRequired = json.optBoolean("strictModeRequired", false),
            assistantSummary = assistantReply
        )

        val validation = RestrictionValidator.validate(draft, preferredLanguage)
        return if (validation.isValid && validation.sanitizedDraft != null) {
            AiParseOutcome.ValidProposal(
                draft = validation.sanitizedDraft,
                assistantMessage = assistantReply.ifBlank { validation.sanitizedDraft.title }
            )
        } else {
            AiParseOutcome.UnsupportedOrClarification(
                assistantMessage = validation.errorMessage ?: "Invalid restriction parameters.",
                reason = validation.errorMessage.orEmpty()
            )
        }
    }
}
