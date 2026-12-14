package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.KnownAppCatalog
import com.example.ai.RestrictionConflict
import com.example.ai.RestrictionDraft
import com.example.ai.RestrictionValidator
import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.CustomRestrictionType
import com.example.data.preferences.AppLanguage
import com.example.system.ScheduleEvaluator
import com.example.ui.StudyLockUiState
import com.example.ui.components.CleanWhiteCard
import com.example.ui.components.RestrictionEditorDialog
import com.example.ui.components.SoftBlueCard
import com.example.ui.components.StatusBadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.components.executionStatusBadge
import com.example.ui.components.localizedRestrictionTypeLabel
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors

@Composable
fun MyRestrictionsScreen(
    uiState: StudyLockUiState,
    onNavigateBack: () -> Unit,
    onOpenAiChat: () -> Unit,
    onRequestToggleRestriction: (CustomRestrictionEntity, Boolean) -> Unit,
    onRequestSaveEdit: (RestrictionDraft) -> Unit,
    onRequestDeleteRestriction: (CustomRestrictionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val language = uiState.preferences.language

    var editingEntity by remember { mutableStateOf<CustomRestrictionEntity?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("my_restrictions_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.cancel
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.myRestrictionsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.myRestrictionsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = onOpenAiChat,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("my_restrictions_create_ai_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.aiCreateWithAi, style = MaterialTheme.typography.labelMedium)
                }
            }

            HorizontalDivider(color = extended.softBlueCardBorder)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // PIN security tip banner
                item {
                    SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = if (uiState.preferences.isPinEnabled) extended.positive else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (uiState.preferences.isPinEnabled) {
                                    strings.aiPinRequiredForSensitive
                                } else {
                                    strings.aiOwnerPinTip
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (uiState.customRestrictions.isEmpty()) {
                    item {
                        CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = strings.aiNoSavedRestrictions,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onOpenAiChat,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.aiOpenChatButton)
                                }
                            }
                        }
                    }
                } else {
                    items(uiState.customRestrictions, key = { it.id }) { item ->
                        val conflicts = uiState.savedRestrictionConflicts[item.id].orEmpty()
                        SavedRestrictionCard(
                            restriction = item,
                            conflicts = conflicts,
                            todayUsageByPackage = uiState.todayUsageByPackage,
                            usageAccessGranted = uiState.systemProtection.isUsageAccessGranted,
                            language = language,
                            onToggle = { enabled -> onRequestToggleRestriction(item, enabled) },
                            onEdit = { editingEntity = item },
                            onDelete = { onRequestDeleteRestriction(item) }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }

    editingEntity?.let { entity ->
        RestrictionEditorDialog(
            initialDraft = RestrictionValidator.fromEntity(entity),
            onDismiss = { editingEntity = null },
            onSaveDraft = { updatedDraft ->
                val check = RestrictionValidator.validate(updatedDraft, language)
                if (!check.isValid || check.sanitizedDraft == null) {
                    check.errorMessage ?: "Invalid parameters"
                } else {
                    onRequestSaveEdit(check.sanitizedDraft)
                    null
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedRestrictionCard(
    restriction: CustomRestrictionEntity,
    conflicts: List<RestrictionConflict>,
    todayUsageByPackage: Map<String, Int>,
    usageAccessGranted: Boolean,
    language: AppLanguage,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val (statusLabel, statusTone) = executionStatusBadge(restriction.executionStatus, strings)

    CleanWhiteCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_restriction_card_${restriction.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = restriction.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = localizedRestrictionTypeLabel(restriction.restrictionType, strings),
                        tone = StatusBadgeTone.NEUTRAL
                    )
                    StatusPill(label = statusLabel, tone = statusTone)
                }
            }
            Switch(
                checked = restriction.isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("toggle_restriction_${restriction.id}")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Target chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            restriction.targetList().forEach { target ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = extended.softBlueCard,
                    border = BorderStroke(1.dp, extended.softBlueCardBorder)
                ) {
                    Text(
                        text = target,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Rule details summary
        Spacer(modifier = Modifier.height(10.dp))
        val detailText = buildString {
            restriction.durationDays?.let { append("${strings.aiDurationDaysLabel}: $it ${strings.daysUnit}") }
            restriction.dailyLimitMinutes?.let {
                if (isNotEmpty()) append(" • ")
                append("${strings.aiDailyLimitLabel}: $it${strings.minutesShort}")
            }
            if (restriction.restrictionType == CustomRestrictionType.SCHEDULED_LOCK &&
                restriction.startHour != null && restriction.endHour != null
            ) {
                if (isNotEmpty()) append(" • ")
                append(
                    "${ScheduleEvaluator.formatTime(restriction.startHour, restriction.startMinute ?: 0)} – ${ScheduleEvaluator.formatTime(restriction.endHour, restriction.endMinute ?: 0)}"
                )
            }
            if (restriction.strictModeRequired) {
                if (isNotEmpty()) append(" • ")
                append(strings.aiStrictBadge)
            }
        }

        if (detailText.isNotBlank()) {
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Real Live Daily Usage Bar for DAILY_USAGE_LIMIT rules when Usage Access is granted
        if (restriction.restrictionType == CustomRestrictionType.DAILY_USAGE_LIMIT &&
            restriction.dailyLimitMinutes != null &&
            usageAccessGranted
        ) {
            val pkgs = restriction.targetList().flatMap { KnownAppCatalog.resolvePackageNames(it) }.distinct()
            val usedMinutes = pkgs.sumOf { todayUsageByPackage[it] ?: 0 }
            val limit = restriction.dailyLimitMinutes.coerceAtLeast(1)
            val progress = (usedMinutes.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
            val exceeded = usedMinutes >= limit

            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${usedMinutes}${strings.minutesShort} / ${limit}${strings.minutesShort} ${strings.aiUsedTodaySuffix}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (exceeded) extended.danger else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = if (exceeded) extended.danger else MaterialTheme.colorScheme.primary,
                    trackColor = extended.softBlueCard
                )
            }
        }

        // Conflict Warning Box if any
        if (conflicts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = extended.dangerContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = extended.danger,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.aiConflictsTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.danger
                        )
                    }
                    conflicts.forEach { conflict ->
                        Text(
                            text = "• ${conflict.localizedMessage(language)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.danger
                        )
                    }
                }
            }
        }

        // Honest Android execution status note
        if (restriction.executionNote.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(15.dp)
                )
                Text(
                    text = restriction.executionNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = extended.softBlueCardBorder)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onEdit,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("edit_restriction_${restriction.id}")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.aiEditButton, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_restriction_${restriction.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = strings.delete,
                    tint = extended.danger
                )
            }
        }
    }
}
