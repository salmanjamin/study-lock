package com.example.ai

import com.example.data.local.BuiltInRuleKeys
import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.CustomRestrictionType
import com.example.data.local.ExecutionStatus
import com.example.data.local.ScheduleEntity
import com.example.data.local.SecurityEventSeverity
import com.example.data.local.SecurityEventType
import com.example.data.preferences.AppLanguage
import com.example.data.repository.StudyLockRepository
import com.example.system.SystemProtectionMonitor
import com.example.system.SystemProtectionSnapshot

data class CapabilityPreview(
    val executionStatus: String,
    val isDirectlyEnforcedByAndroidNow: Boolean,
    val summaryEn: String,
    val summaryBn: String
) {
    fun localizedSummary(language: AppLanguage): String =
        if (language == AppLanguage.BN) summaryBn else summaryEn
}

/**
 * Executes approved restriction rules using ONLY personal-device Android APIs
 * (Accessibility Service, UsageStatsManager, Local VPN DNS Filter, Room Schedules).
 * Zero Device Owner, zero root, zero ADB dependencies.
 */
class RestrictionExecutionEngine(
    private val repository: StudyLockRepository,
    private val systemMonitor: SystemProtectionMonitor
) {

    fun previewCapability(
        draft: RestrictionDraft,
        sys: SystemProtectionSnapshot
    ): CapabilityPreview {
        return when (draft.restrictionType) {
            CustomRestrictionType.DAILY_USAGE_LIMIT -> {
                if (sys.isUsageAccessGranted && sys.isAccessibilityEnabled) {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.ACTIVE_ACCESSIBILITY_ENFORCED,
                        isDirectlyEnforcedByAndroidNow = true,
                        summaryEn = "Usage Access and Study Lock Accessibility Service are both active. Study Lock monitors today's usage and displays the blocking screen once ${draft.dailyLimitMinutes}m is reached.",
                        summaryBn = "Usage Access এবং স্টাডি লক অ্যাক্সেসিবিলিটি সার্ভিস উভয়ই সক্রিয়। আজকের ব্যবহার ${draft.dailyLimitMinutes} মিনিট পূর্ণ হলেই ব্লকিং স্ক্রিন দেখানো হবে।"
                    )
                } else if (sys.isUsageAccessGranted) {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.ACTIVE_USAGE_MONITORING,
                        isDirectlyEnforcedByAndroidNow = true,
                        summaryEn = "Usage Access is granted for live daily limit tracking (${draft.dailyLimitMinutes}m). Enable Study Lock Accessibility Service to launch the blocking screen when the limit is reached.",
                        summaryBn = "Usage Access অনুমোদিত হওয়ায় দৈনিক সীমা (${draft.dailyLimitMinutes} মি.) লাইভ ট্র্যাক হবে। সীমা পূর্ণ হলে ব্লকিং স্ক্রিন দেখাতে অ্যাক্সেসিবিলিটি সার্ভিস চালু করুন।"
                    )
                } else {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.REQUIRES_USAGE_ACCESS,
                        isDirectlyEnforcedByAndroidNow = false,
                        summaryEn = "Saved locally — Android Usage Access is NOT granted yet. Grant Usage Access to monitor daily app limits.",
                        summaryBn = "লোকালভাবে সংরক্ষিত হবে — অ্যান্ড্রয়েড Usage Access এখনও অনুমোদিত নয়। দৈনিক সীমা পর্যবেক্ষণের জন্য অনুমতি দিন।"
                    )
                }
            }

            CustomRestrictionType.SCHEDULED_LOCK -> {
                if (sys.isAccessibilityEnabled) {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.ACTIVE_ACCESSIBILITY_ENFORCED,
                        isDirectlyEnforcedByAndroidNow = true,
                        summaryEn = "Creates a live schedule enforced by Study Lock's Accessibility Service. Target apps trigger the blocking screen during this window (whitelisted educational apps stay allowed).",
                        summaryBn = "লাইভ শিডিউল তৈরি হবে এবং স্টাডি লক অ্যাক্সেসিবিলিটি সার্ভিস নির্ধারিত সময়ে টার্গেট অ্যাপে ব্লকিং স্ক্রিন দেখাবে (হোয়াইটলিস্ট করা শিক্ষামূলক অ্যাপ চালু থাকবে)।"
                    )
                } else {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.ACTIVE_SCHEDULE_WINDOW,
                        isDirectlyEnforcedByAndroidNow = false,
                        summaryEn = "Creates a live Study Lock schedule & links Blocker rules. Enable Study Lock Accessibility Service to show the blocking screen during the scheduled window.",
                        summaryBn = "একটি লাইভ স্টাডি লক শিডিউল ও ব্লকার নিয়ম তৈরি করবে। নির্ধারিত সময়ে ব্লকিং স্ক্রিন চালু করতে অ্যাক্সেসিবিলিটি সার্ভিস সক্রিয় করুন।"
                    )
                }
            }

            CustomRestrictionType.ALLOW_ONLY_CATEGORY -> {
                if (sys.isAccessibilityEnabled) {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.ACTIVE_ACCESSIBILITY_ENFORCED,
                        isDirectlyEnforcedByAndroidNow = true,
                        summaryEn = "Study Lock Accessibility Service is active. Non-whitelisted apps trigger the blocking screen while your Educational App Whitelist and essential system apps stay accessible.",
                        summaryBn = "স্টাডি লক অ্যাক্সেসিবিলিটি সার্ভিস সক্রিয় আছে। আপনার হোয়াইটলিস্ট করা শিক্ষামূলক অ্যাপ ও জরুরি সিস্টেম অ্যাপ ছাড়া অন্যান্য অ্যাপে ব্লকিং স্ক্রিন দেখানো হবে।"
                    )
                } else {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.POLICY_SAVED_REQUIRES_SYSTEM_ENFORCEMENT,
                        isDirectlyEnforcedByAndroidNow = false,
                        summaryEn = "Saved locally and linked to Blocker rules. Enable Study Lock Accessibility Service (with your Educational App Whitelist) to block non-educational apps.",
                        summaryBn = "লোকালভাবে সংরক্ষিত ও ব্লকার নিয়মের সাথে যুক্ত হবে। শিক্ষামূলক অ্যাপ ছাড়া বাকিগুলো ব্লক করতে অ্যাক্সেসিবিলিটি সার্ভিস চালু করুন।"
                    )
                }
            }

            CustomRestrictionType.BLOCK_WEBSITES -> {
                if (sys.isStudyLockVpnActive) {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.ACTIVE_LOCAL_VPN_ENFORCED,
                        isDirectlyEnforcedByAndroidNow = true,
                        summaryEn = "Study Lock Local DNS VPN Filter is active. Added domains will be blocked locally on-device while Educational Whitelist domains remain allowed.",
                        summaryBn = "স্টাডি লক লোকাল ডিএনএস ভিপিএন ফিল্টার সক্রিয় আছে। যুক্ত ডোমেইনগুলো ডিভাইসে লোকালভাবে ব্লক হবে এবং শিক্ষামূলক ওয়েবসাইট চালু থাকবে।"
                    )
                } else {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.POLICY_SAVED_REQUIRES_SYSTEM_ENFORCEMENT,
                        isDirectlyEnforcedByAndroidNow = false,
                        summaryEn = "Adds domains to your local Website Blacklist in Room. Start Study Lock's Local DNS VPN Filter in Blocker or Security Dashboard to block them actively.",
                        summaryBn = "ডোমেইনগুলো আপনার লোকাল ওয়েবসাইট ব্ল্যাকলিস্টে যোগ করবে। সক্রিয়ভাবে ব্লক করতে ব্লকার বা সিকিউরিটি ড্যাশবোর্ড থেকে লোকাল ডিএনএস ভিপিএন চালু করুন।"
                    )
                }
            }

            else -> {
                if (sys.isAccessibilityEnabled) {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.ACTIVE_ACCESSIBILITY_ENFORCED,
                        isDirectlyEnforcedByAndroidNow = true,
                        summaryEn = "Study Lock Accessibility Service is active. Opening selected target apps will immediately trigger the Study Lock blocking screen and log the blocked attempt.",
                        summaryBn = "স্টাডি লক অ্যাক্সেসিবিলিটি সার্ভিস সক্রিয় আছে। নির্বাচিত অ্যাপ খুললেই স্টাডি লক ব্লকিং স্ক্রিন দেখাবে এবং ব্লক প্রচেষ্টা লগ করবে।"
                    )
                } else {
                    CapabilityPreview(
                        executionStatus = ExecutionStatus.POLICY_SAVED_REQUIRES_SYSTEM_ENFORCEMENT,
                        isDirectlyEnforcedByAndroidNow = false,
                        summaryEn = "Saved locally and linked to Study Lock Blocker rules. Enable Study Lock Accessibility Service to launch the blocking screen when target apps are opened.",
                        summaryBn = "লোকালভাবে সংরক্ষিত ও ব্লকার নিয়মের সাথে যুক্ত হবে। টার্গেট অ্যাপ খুললে ব্লকিং স্ক্রিন দেখাতে অ্যাক্সেসিবিলিটি সার্ভিস চালু করুন।"
                    )
                }
            }
        }
    }

    suspend fun executeAndSave(
        draft: RestrictionDraft,
        language: AppLanguage
    ): CustomRestrictionEntity {
        val sys = systemMonitor.queryProtectionSnapshot()
        val preview = previewCapability(draft, sys)
        val now = System.currentTimeMillis()
        val expiresAt = draft.durationDays?.let { days ->
            now + days.toLong() * 24L * 60L * 60L * 1000L
        }

        // Sync with real local Study Lock Room rules & schedules
        syncLocalSubsystems(draft)

        if (draft.strictModeRequired) {
            val strictDuration = draft.durationDays?.let { it * 24 * 60 } ?: 60
            val until = now + strictDuration.toLong().coerceAtMost(365L * 24L * 60L) * 60_000L
            repository.setStrictMode(true, until)
        }

        val entity = CustomRestrictionEntity(
            id = draft.editingRuleId ?: 0L,
            title = draft.title,
            originalCommand = draft.originalCommand,
            restrictionType = draft.restrictionType,
            targetsCsv = draft.targets.joinToString(", "),
            durationDays = draft.durationDays,
            expiresAtMillis = expiresAt,
            dailyLimitMinutes = draft.dailyLimitMinutes,
            startHour = draft.startHour,
            startMinute = draft.startMinute,
            endHour = draft.endHour,
            endMinute = draft.endMinute,
            daysMask = draft.daysMask,
            strictModeRequired = draft.strictModeRequired,
            isEnabled = true,
            executionStatus = preview.executionStatus,
            executionNote = preview.localizedSummary(language),
            createdAtMillis = now,
            updatedAtMillis = now
        )

        repository.recordSecurityEvent(
            eventType = SecurityEventType.RESTRICTION_CHANGED,
            title = draft.title,
            details = "Restriction saved (${draft.restrictionType}): ${draft.targets.joinToString(", ")}",
            severity = SecurityEventSeverity.INFO
        )

        return if (draft.editingRuleId != null && draft.editingRuleId > 0L) {
            repository.updateCustomRestriction(entity)
            entity
        } else {
            val newId = repository.insertCustomRestriction(entity)
            entity.copy(id = newId)
        }
    }

    private suspend fun syncLocalSubsystems(draft: RestrictionDraft) {
        when (draft.restrictionType) {
            CustomRestrictionType.SCHEDULED_LOCK -> {
                if (draft.editingRuleId == null) {
                    repository.addSchedule(
                        ScheduleEntity(
                            title = draft.title,
                            startHour = draft.startHour ?: 22,
                            startMinute = draft.startMinute ?: 0,
                            endHour = draft.endHour ?: 6,
                            endMinute = draft.endMinute ?: 0,
                            daysMask = draft.daysMask,
                            isDaily = draft.daysMask == 127,
                            isStrictMode = draft.strictModeRequired,
                            isEnabled = true
                        )
                    )
                }
                enableMatchingBlockerRules(draft.targets)
            }

            CustomRestrictionType.ALLOW_ONLY_CATEGORY -> {
                repository.enableBuiltInRuleByKey(BuiltInRuleKeys.SOCIAL_MEDIA_APPS, true)
                repository.enableBuiltInRuleByKey(BuiltInRuleKeys.GAMES, true)
                repository.enableBuiltInRuleByKey(BuiltInRuleKeys.INSTAGRAM_REELS, true)
                repository.enableBuiltInRuleByKey(BuiltInRuleKeys.FACEBOOK_REELS, true)
                repository.enableBuiltInRuleByKey(BuiltInRuleKeys.YOUTUBE_SHORTS, true)
            }

            CustomRestrictionType.BLOCK_WEBSITES -> {
                draft.targets.forEach { domain ->
                    repository.addWebsiteRule(domain)
                }
            }

            CustomRestrictionType.BLOCK_FOR_DURATION,
            CustomRestrictionType.BLOCK_CATEGORY -> {
                enableMatchingBlockerRules(draft.targets)
            }

            CustomRestrictionType.DAILY_USAGE_LIMIT -> {
                // Daily limits are monitored via real UsageStatsManager
            }
        }
    }

    private suspend fun enableMatchingBlockerRules(targets: List<String>) {
        for (target in targets) {
            val lower = target.lowercase()
            when {
                lower == "social media" -> {
                    repository.enableBuiltInRuleByKey(BuiltInRuleKeys.SOCIAL_MEDIA_APPS, true)
                }
                lower == "games" -> {
                    repository.enableBuiltInRuleByKey(BuiltInRuleKeys.GAMES, true)
                }
                lower == "instagram" -> {
                    repository.enableBuiltInRuleByKey(BuiltInRuleKeys.INSTAGRAM_REELS, true)
                    repository.addCustomAppRule("Instagram", "com.instagram.android")
                }
                lower == "facebook" -> {
                    repository.enableBuiltInRuleByKey(BuiltInRuleKeys.FACEBOOK_REELS, true)
                    repository.addCustomAppRule("Facebook", "com.facebook.katana")
                }
                lower == "youtube" -> {
                    repository.enableBuiltInRuleByKey(BuiltInRuleKeys.YOUTUBE_SHORTS, true)
                    repository.addCustomAppRule("YouTube", "com.google.android.youtube")
                }
                else -> {
                    val pkg = KnownAppCatalog.resolvePackageNames(target).firstOrNull()
                    if (pkg != null) {
                        repository.addCustomAppRule(target, pkg)
                    }
                }
            }
        }
    }
}
