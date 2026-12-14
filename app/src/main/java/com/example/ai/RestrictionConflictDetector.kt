package com.example.ai

import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.CustomRestrictionType
import com.example.data.local.ScheduleEntity
import com.example.data.preferences.AppLanguage

enum class ConflictSeverity {
    WARNING,
    CONFLICT
}

data class RestrictionConflict(
    val existingRuleId: Long?,
    val existingRuleTitle: String,
    val severity: ConflictSeverity,
    val messageEn: String,
    val messageBn: String
) {
    fun localizedMessage(language: AppLanguage): String =
        if (language == AppLanguage.BN) messageBn else messageEn
}

object RestrictionConflictDetector {

    fun detectConflicts(
        candidate: RestrictionDraft,
        existingRestrictions: List<CustomRestrictionEntity>,
        existingSchedules: List<ScheduleEntity>
    ): List<RestrictionConflict> {
        val conflicts = mutableListOf<RestrictionConflict>()
        val candidateTargets = expandedTargetSet(candidate.targets)

        val activeOthers = existingRestrictions.filter {
            it.isEnabled && it.id != candidate.editingRuleId
        }

        for (existing in activeOthers) {
            val existingTargets = expandedTargetSet(existing.targetList())
            val overlappingTargets = candidateTargets.intersect(existingTargets)

            // 1. Contradictory Allow-Only vs other restrictions
            if (candidate.restrictionType == CustomRestrictionType.ALLOW_ONLY_CATEGORY &&
                existing.restrictionType == CustomRestrictionType.DAILY_USAGE_LIMIT
            ) {
                conflicts.add(
                    RestrictionConflict(
                        existingRuleId = existing.id,
                        existingRuleTitle = existing.title,
                        severity = ConflictSeverity.CONFLICT,
                        messageEn = "Allow-only mode conflicts with active daily limit '${existing.title}'.",
                        messageBn = "শুধু অনুমোদিত অ্যাপ মোডটি সক্রিয় দৈনিক লিমিট '${existing.title}'-এর সাথে সাংঘর্ষিক।"
                    )
                )
                continue
            }

            if (existing.restrictionType == CustomRestrictionType.ALLOW_ONLY_CATEGORY &&
                candidate.restrictionType == CustomRestrictionType.DAILY_USAGE_LIMIT
            ) {
                conflicts.add(
                    RestrictionConflict(
                        existingRuleId = existing.id,
                        existingRuleTitle = existing.title,
                        severity = ConflictSeverity.CONFLICT,
                        messageEn = "Daily usage limit conflicts with active allow-only rule '${existing.title}'.",
                        messageBn = "দৈনিক ব্যবহারের সীমাটি সক্রিয় শুধুমাত্র-অনুমোদিত নিয়ম '${existing.title}'-এর সাথে সাংঘর্ষিক।"
                    )
                )
                continue
            }

            if (candidate.restrictionType == CustomRestrictionType.ALLOW_ONLY_CATEGORY &&
                existing.restrictionType == CustomRestrictionType.ALLOW_ONLY_CATEGORY
            ) {
                conflicts.add(
                    RestrictionConflict(
                        existingRuleId = existing.id,
                        existingRuleTitle = existing.title,
                        severity = ConflictSeverity.CONFLICT,
                        messageEn = "Another allow-only policy ('${existing.title}') is already active.",
                        messageBn = "আরেকটি শুধুমাত্র-অনুমোদিত নীতি ('${existing.title}') ইতিমধ্যেই সক্রিয় আছে।"
                    )
                )
                continue
            }

            if (overlappingTargets.isEmpty()) continue
            val overlapLabel = overlappingTargets.joinToString(", ")

            // 2. Full block vs Daily Usage Limit contradiction
            val isCandidateFullBlock = candidate.restrictionType == CustomRestrictionType.BLOCK_FOR_DURATION ||
                candidate.restrictionType == CustomRestrictionType.BLOCK_CATEGORY
            val isExistingFullBlock = existing.restrictionType == CustomRestrictionType.BLOCK_FOR_DURATION ||
                existing.restrictionType == CustomRestrictionType.BLOCK_CATEGORY

            if ((isCandidateFullBlock && existing.restrictionType == CustomRestrictionType.DAILY_USAGE_LIMIT) ||
                (candidate.restrictionType == CustomRestrictionType.DAILY_USAGE_LIMIT && isExistingFullBlock)
            ) {
                conflicts.add(
                    RestrictionConflict(
                        existingRuleId = existing.id,
                        existingRuleTitle = existing.title,
                        severity = ConflictSeverity.CONFLICT,
                        messageEn = "Conflict on $overlapLabel: cannot both fully block and allow a daily time limit ('${existing.title}').",
                        messageBn = "$overlapLabel নিয়ে দ্বন্দ্ব: একই সাথে সম্পূর্ণ ব্লক এবং দৈনিক সময়সীমা ('${existing.title}') রাখা যাবে না।"
                    )
                )
                continue
            }

            // 3. Duplicate / differing Daily Usage Limits on same target
            if (candidate.restrictionType == CustomRestrictionType.DAILY_USAGE_LIMIT &&
                existing.restrictionType == CustomRestrictionType.DAILY_USAGE_LIMIT
            ) {
                conflicts.add(
                    RestrictionConflict(
                        existingRuleId = existing.id,
                        existingRuleTitle = existing.title,
                        severity = ConflictSeverity.CONFLICT,
                        messageEn = "Conflicting daily limit for $overlapLabel: '${existing.title}' already sets ${existing.dailyLimitMinutes}m/day.",
                        messageBn = "$overlapLabel-এর জন্য দৈনিক সীমার দ্বন্দ্ব: '${existing.title}' ইতিমধ্যেই দিনে ${existing.dailyLimitMinutes} মিনিট নির্ধারণ করেছে।"
                    )
                )
                continue
            }

            // 4. Overlapping Scheduled Locks
            if (candidate.restrictionType == CustomRestrictionType.SCHEDULED_LOCK &&
                existing.restrictionType == CustomRestrictionType.SCHEDULED_LOCK &&
                timeWindowsOverlap(
                    candidate.startHour, candidate.startMinute, candidate.endHour, candidate.endMinute,
                    existing.startHour, existing.startMinute, existing.endHour, existing.endMinute
                )
            ) {
                conflicts.add(
                    RestrictionConflict(
                        existingRuleId = existing.id,
                        existingRuleTitle = existing.title,
                        severity = ConflictSeverity.WARNING,
                        messageEn = "Schedule overlaps with '${existing.title}' for $overlapLabel.",
                        messageBn = "$overlapLabel-এর জন্য এই সময়সূচি '${existing.title}'-এর সাথে মিলে গেছে।"
                    )
                )
                continue
            }

            // 5. Overlapping Full Block / Duplicate Duration Lock
            if (isCandidateFullBlock && isExistingFullBlock) {
                conflicts.add(
                    RestrictionConflict(
                        existingRuleId = existing.id,
                        existingRuleTitle = existing.title,
                        severity = ConflictSeverity.WARNING,
                        messageEn = "$overlapLabel is already covered by active rule '${existing.title}'.",
                        messageBn = "$overlapLabel ইতিমধ্যেই সক্রিয় নিয়ম '${existing.title}'-এর আওতায় রয়েছে।"
                    )
                )
            }
        }

        // Also check overlap against existing Study Lock manual schedules
        if (candidate.restrictionType == CustomRestrictionType.SCHEDULED_LOCK) {
            existingSchedules.filter { it.isEnabled }.forEach { sched ->
                if (timeWindowsOverlap(
                        candidate.startHour, candidate.startMinute, candidate.endHour, candidate.endMinute,
                        sched.startHour, sched.startMinute, sched.endHour, sched.endMinute
                    )
                ) {
                    conflicts.add(
                        RestrictionConflict(
                            existingRuleId = null,
                            existingRuleTitle = sched.title,
                            severity = ConflictSeverity.WARNING,
                            messageEn = "Time window overlaps with existing Focus Schedule '${sched.title}'.",
                            messageBn = "সময়সূচিটি বিদ্যমান ফোকাস শিডিউল '${sched.title}'-এর সময়ের সাথে মিলে যাচ্ছে।"
                        )
                    )
                }
            }
        }

        return conflicts
    }

    fun detectAllSavedConflicts(
        restrictions: List<CustomRestrictionEntity>,
        schedules: List<ScheduleEntity>
    ): Map<Long, List<RestrictionConflict>> {
        val result = mutableMapOf<Long, List<RestrictionConflict>>()
        for (rule in restrictions) {
            if (!rule.isEnabled) continue
            val draft = RestrictionValidator.fromEntity(rule)
            val list = detectConflicts(draft, restrictions, schedules)
            if (list.isNotEmpty()) {
                result[rule.id] = list
            }
        }
        return result
    }

    private fun expandedTargetSet(targets: List<String>): Set<String> {
        val set = mutableSetOf<String>()
        for (raw in targets) {
            val clean = raw.trim().lowercase()
            if (clean.isEmpty()) continue
            set.add(clean)
            if (clean == "social media") {
                set.addAll(listOf("instagram", "facebook", "tiktok", "snapchat", "x (twitter)", "reddit"))
            }
        }
        return set
    }

    fun timeWindowsOverlap(
        s1h: Int?, s1m: Int?, e1h: Int?, e1m: Int?,
        s2h: Int?, s2m: Int?, e2h: Int?, e2m: Int?
    ): Boolean {
        if (s1h == null || s1m == null || e1h == null || e1m == null) return false
        if (s2h == null || s2m == null || e2h == null || e2m == null) return false

        val ranges1 = splitWindowIntoMinuteRanges(s1h * 60 + s1m, e1h * 60 + e1m)
        val ranges2 = splitWindowIntoMinuteRanges(s2h * 60 + s2m, e2h * 60 + e2m)

        for ((aStart, aEnd) in ranges1) {
            for ((bStart, bEnd) in ranges2) {
                if (aStart < bEnd && bStart < aEnd) return true
            }
        }
        return false
    }

    private fun splitWindowIntoMinuteRanges(start: Int, end: Int): List<Pair<Int, Int>> {
        return if (start < end) {
            listOf(start to end)
        } else {
            // Overnight window splits across midnight [start..1440) and [0..end)
            listOf(start to 1440, 0 to end)
        }
    }
}
