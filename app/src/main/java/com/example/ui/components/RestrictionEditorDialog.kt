package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ai.RestrictionDraft
import com.example.data.local.CustomRestrictionType
import com.example.data.local.ExecutionStatus
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings

@Composable
fun RestrictionEditorDialog(
    initialDraft: RestrictionDraft,
    onDismiss: () -> Unit,
    onSaveDraft: (RestrictionDraft) -> String?
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf(initialDraft.title) }
    var targetsText by remember { mutableStateOf(initialDraft.targets.joinToString(", ")) }
    var durationDaysText by remember { mutableStateOf(initialDraft.durationDays?.toString() ?: "7") }
    var dailyLimitText by remember { mutableStateOf(initialDraft.dailyLimitMinutes?.toString() ?: "20") }
    var startHourText by remember { mutableStateOf((initialDraft.startHour ?: 22).toString()) }
    var startMinuteText by remember { mutableStateOf((initialDraft.startMinute ?: 0).toString()) }
    var endHourText by remember { mutableStateOf((initialDraft.endHour ?: 6).toString()) }
    var endMinuteText by remember { mutableStateOf((initialDraft.endMinute ?: 0).toString()) }
    var strictRequired by remember { mutableStateOf(initialDraft.strictModeRequired) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.aiEditRuleTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    singleLine = true,
                    label = { Text(strings.aiRuleTitleField) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_restriction_title_input")
                )

                OutlinedTextField(
                    value = targetsText,
                    onValueChange = { targetsText = it; errorMsg = null },
                    singleLine = false,
                    maxLines = 2,
                    label = { Text(strings.aiTargetsField) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_restriction_targets_input")
                )

                if (initialDraft.restrictionType == CustomRestrictionType.BLOCK_FOR_DURATION) {
                    OutlinedTextField(
                        value = durationDaysText,
                        onValueChange = { v ->
                            if (v.all { it.isDigit() } && v.length <= 3) {
                                durationDaysText = v
                                errorMsg = null
                            }
                        },
                        singleLine = true,
                        label = { Text(strings.aiDaysField) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_restriction_days_input")
                    )
                }

                if (initialDraft.restrictionType == CustomRestrictionType.DAILY_USAGE_LIMIT) {
                    OutlinedTextField(
                        value = dailyLimitText,
                        onValueChange = { v ->
                            if (v.all { it.isDigit() } && v.length <= 3) {
                                dailyLimitText = v
                                errorMsg = null
                            }
                        },
                        singleLine = true,
                        label = { Text(strings.aiMinutesPerDayField) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_restriction_minutes_input")
                    )
                }

                if (initialDraft.restrictionType == CustomRestrictionType.SCHEDULED_LOCK) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = startHourText,
                            onValueChange = { v ->
                                if (v.all { it.isDigit() } && v.length <= 2) startHourText = v
                            },
                            singleLine = true,
                            label = { Text("${strings.startTimeLabel} (HH)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = startMinuteText,
                            onValueChange = { v ->
                                if (v.all { it.isDigit() } && v.length <= 2) startMinuteText = v
                            },
                            singleLine = true,
                            label = { Text("MM") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = endHourText,
                            onValueChange = { v ->
                                if (v.all { it.isDigit() } && v.length <= 2) endHourText = v
                            },
                            singleLine = true,
                            label = { Text("${strings.endTimeLabel} (HH)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endMinuteText,
                            onValueChange = { v ->
                                if (v.all { it.isDigit() } && v.length <= 2) endMinuteText = v
                            },
                            singleLine = true,
                            label = { Text("MM") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.aiStrictBadge,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Switch(
                        checked = strictRequired,
                        onCheckedChange = { strictRequired = it }
                    )
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedTargets = targetsText
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }

                    val updated = initialDraft.copy(
                        title = title,
                        targets = parsedTargets,
                        durationDays = if (initialDraft.restrictionType == CustomRestrictionType.BLOCK_FOR_DURATION) {
                            durationDaysText.toIntOrNull()
                        } else initialDraft.durationDays,
                        dailyLimitMinutes = if (initialDraft.restrictionType == CustomRestrictionType.DAILY_USAGE_LIMIT) {
                            dailyLimitText.toIntOrNull()
                        } else initialDraft.dailyLimitMinutes,
                        startHour = if (initialDraft.restrictionType == CustomRestrictionType.SCHEDULED_LOCK) {
                            startHourText.toIntOrNull()
                        } else initialDraft.startHour,
                        startMinute = if (initialDraft.restrictionType == CustomRestrictionType.SCHEDULED_LOCK) {
                            startMinuteText.toIntOrNull()
                        } else initialDraft.startMinute,
                        endHour = if (initialDraft.restrictionType == CustomRestrictionType.SCHEDULED_LOCK) {
                            endHourText.toIntOrNull()
                        } else initialDraft.endHour,
                        endMinute = if (initialDraft.restrictionType == CustomRestrictionType.SCHEDULED_LOCK) {
                            endMinuteText.toIntOrNull()
                        } else initialDraft.endMinute,
                        strictModeRequired = strictRequired
                    )
                    val err = onSaveDraft(updated)
                    if (err == null) {
                        onDismiss()
                    } else {
                        errorMsg = err
                    }
                },
                modifier = Modifier.testTag("edit_restriction_save_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

fun localizedRestrictionTypeLabel(type: String, strings: AppStrings): String = when (type) {
    CustomRestrictionType.BLOCK_FOR_DURATION -> strings.aiTypeBlockDuration
    CustomRestrictionType.DAILY_USAGE_LIMIT -> strings.aiTypeDailyLimit
    CustomRestrictionType.SCHEDULED_LOCK -> strings.aiTypeScheduledLock
    CustomRestrictionType.ALLOW_ONLY_CATEGORY -> strings.aiTypeAllowOnly
    CustomRestrictionType.BLOCK_CATEGORY -> strings.aiTypeBlockCategory
    CustomRestrictionType.BLOCK_WEBSITES -> strings.aiTypeBlockWebsites
    else -> type
}

fun executionStatusBadge(status: String, strings: AppStrings): Pair<String, StatusBadgeTone> = when (status) {
    ExecutionStatus.ACTIVE_LOCAL_VPN_ENFORCED -> strings.aiStatusLocalVpnEnforced to StatusBadgeTone.POSITIVE
    ExecutionStatus.ACTIVE_ACCESSIBILITY_ENFORCED -> strings.aiStatusAccessibilityEnforced to StatusBadgeTone.POSITIVE
    ExecutionStatus.ACTIVE_USAGE_MONITORING -> strings.aiStatusUsageMonitoring to StatusBadgeTone.POSITIVE
    ExecutionStatus.ACTIVE_SCHEDULE_WINDOW -> strings.aiStatusScheduleWindow to StatusBadgeTone.NEUTRAL
    ExecutionStatus.REQUIRES_USAGE_ACCESS -> strings.aiStatusNeedsUsageAccess to StatusBadgeTone.WARNING
    else -> strings.aiStatusPolicySavedOnly to StatusBadgeTone.WARNING
}
