package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiChatMessage
import com.example.ai.CapabilityPreview
import com.example.ai.ConflictSeverity
import com.example.ai.RestrictionConflict
import com.example.ai.RestrictionDraft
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiRestrictionScreen(
    uiState: StudyLockUiState,
    onNavigateBack: () -> Unit,
    onOpenMyRestrictions: () -> Unit,
    onOpenMyAiConfig: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onClearChatHistory: () -> Unit,
    onUpdateDraft: (RestrictionDraft) -> String?,
    onRequestConfirmDraft: (RestrictionDraft, Boolean) -> Unit,
    onCancelDraft: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val ai = uiState.aiEngine
    val language = uiState.preferences.language
    val isAiUnlocked = uiState.personalAiConfig.isAiUnlocked

    var inputText by remember { mutableStateOf("") }
    var showEditDraftDialog by remember { mutableStateOf(false) }
    var showClearChatConfirm by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                inputText = spoken
                onSubmitCommand(spoken)
            }
        }
    }

    LaunchedEffect(ai.messages.size, ai.pendingDraft, ai.isThinking) {
        val targetIndex = (ai.messages.size + 2).coerceAtLeast(0)
        if (targetIndex > 0) {
            runCatching { listState.animateScrollToItem(targetIndex) }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Minimalist Top Bar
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
                        modifier = Modifier.testTag("ai_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.cancel
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.aiEngineTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Gemini AI • EN / বাংলা",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (ai.messages.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearChatConfirm = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ai_clear_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = strings.aiClearHistoryButton,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenMyRestrictions,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("ai_open_my_restrictions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ListAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "${uiState.customRestrictions.size}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }

            HorizontalDivider(color = extended.softBlueCardBorder)

            // Chat & Preview Scroll Area
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Personal Gemini API Key Lock Gate (AI features stay locked until valid key is configured)
                if (!isAiUnlocked) {
                    item {
                        CleanWhiteCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_locked_gate_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(extended.warningContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = extended.warning,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = strings.myAiConfigTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.aiLockedMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onOpenMyAiConfig,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ai_configure_my_ai_button")
                            ) {
                                Text(strings.configureMyAiButton)
                            }
                        }
                    }
                }

                // Welcome Card + Bengali/English Quick Example Chips
                item {
                    SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = strings.aiEngineTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = strings.aiWelcomeMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = onOpenMyAiConfig,
                                modifier = Modifier.testTag("ai_header_config_button")
                            ) {
                                Text(strings.configureMyAiButton, style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.aiStudyExamplesLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            strings.aiStudyExamples.forEachIndexed { idx, prompt ->
                                Surface(
                                    onClick = {
                                        if (!isAiUnlocked) {
                                            onShowSnackbar(strings.aiLockedMessage)
                                        } else if (!ai.isThinking) {
                                            inputText = prompt
                                            onSubmitCommand(prompt)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, extended.softBlueCardBorder),
                                    modifier = Modifier.testTag("ai_study_example_chip_$idx")
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.aiRestrictionExamplesLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            strings.aiExamples.forEachIndexed { idx, example ->
                                Surface(
                                    onClick = {
                                        if (!isAiUnlocked) {
                                            onShowSnackbar(strings.aiLockedMessage)
                                        } else if (!ai.isThinking) {
                                            inputText = example
                                            onSubmitCommand(example)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, extended.softBlueCardBorder),
                                    modifier = Modifier.testTag("ai_example_chip_$idx")
                                ) {
                                    Text(
                                        text = example,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, extended.softBlueCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PrivacyTip,
                                    contentDescription = strings.aiPrivacyNoticeTitle,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = strings.aiPrivacyNoticeTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = strings.aiPrivacyNoticeBody,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Conversation Messages
                items(ai.messages, key = { it.id }) { msg ->
                    ChatBubbleItem(message = msg)
                }

                // Thinking Indicator
                if (ai.isThinking) {
                    item {
                        SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = strings.aiThinking,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Structured Restriction Preview Card (before activation!)
                ai.pendingDraft?.let { draft ->
                    item {
                        RestrictionPreviewCard(
                            draft = draft,
                            conflicts = ai.pendingConflicts,
                            capability = ai.pendingCapability,
                            language = language,
                            isPinEnabled = uiState.preferences.isPinEnabled,
                            onConfirm = {
                                val sensitive = draft.isSensitiveChange(ai.pendingConflicts.isNotEmpty())
                                onRequestConfirmDraft(draft, sensitive)
                            },
                            onEdit = { showEditDraftDialog = true },
                            onCancel = onCancelDraft
                        )
                    }
                }
            }

            // Bottom Input Bar with Text + Real Android Speech Recognizer Mic + Send
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            val localeTag = if (language == AppLanguage.BN) "bn-BD" else "en-US"
                            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, strings.aiVoiceTooltip)
                            }
                            runCatching { speechLauncher.launch(speechIntent) }
                                .onFailure { onShowSnackbar(strings.aiVoiceUnavailable) }
                        },
                        enabled = isAiUnlocked && !ai.isThinking,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(extended.softBlueCard)
                            .testTag("ai_voice_input_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = strings.aiVoiceTooltip,
                            tint = if (isAiUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        enabled = isAiUnlocked,
                        placeholder = {
                            Text(
                                text = if (isAiUnlocked) strings.aiInputPlaceholder else strings.aiLockedMessage,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_command_input")
                    )

                    IconButton(
                        onClick = {
                            val text = inputText.trim()
                            if (isAiUnlocked && text.isNotEmpty() && !ai.isThinking) {
                                inputText = ""
                                onSubmitCommand(text)
                            }
                        },
                        enabled = isAiUnlocked && inputText.isNotBlank() && !ai.isThinking,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (isAiUnlocked && inputText.isNotBlank() && !ai.isThinking) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    extended.softBlueCard
                                }
                            )
                            .testTag("ai_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = strings.confirm,
                            tint = if (isAiUnlocked && inputText.isNotBlank() && !ai.isThinking) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditDraftDialog && ai.pendingDraft != null) {
        RestrictionEditorDialog(
            initialDraft = ai.pendingDraft,
            onDismiss = { showEditDraftDialog = false },
            onSaveDraft = { edited -> onUpdateDraft(edited) }
        )
    }

    if (showClearChatConfirm) {
        AlertDialog(
            onDismissRequest = { showClearChatConfirm = false },
            title = { Text(strings.aiClearHistoryConfirmTitle) },
            text = { Text(strings.aiClearHistoryConfirmDesc) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearChatConfirm = false
                        onClearChatHistory()
                        onShowSnackbar(strings.aiChatClearedMessage)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extended.danger),
                    modifier = Modifier.testTag("ai_clear_chat_confirm_button")
                ) {
                    Text(strings.aiClearHistoryButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearChatConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun ChatBubbleItem(message: AiChatMessage) {
    val extended = LocalExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            color = when {
                message.isUser -> MaterialTheme.colorScheme.primary
                message.isError -> extended.dangerContainer
                else -> extended.softBlueCard
            },
            border = if (message.isUser) null else BorderStroke(
                1.dp,
                if (message.isError) extended.danger.copy(alpha = 0.4f) else extended.softBlueCardBorder
            ),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (message.isError) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = extended.danger,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.danger
                        )
                    }
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.isUser) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestrictionPreviewCard(
    draft: RestrictionDraft,
    conflicts: List<RestrictionConflict>,
    capability: CapabilityPreview?,
    language: AppLanguage,
    isPinEnabled: Boolean,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onCancel: () -> Unit
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current

    CleanWhiteCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_restriction_preview_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.aiPreviewTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            StatusPill(
                label = localizedRestrictionTypeLabel(draft.restrictionType, strings),
                tone = StatusBadgeTone.NEUTRAL
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = draft.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Targets
        Text(
            text = strings.aiTargetsLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            draft.targets.forEach { target ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = extended.softBlueCard,
                    border = BorderStroke(1.dp, extended.softBlueCardBorder)
                ) {
                    Text(
                        text = target,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Rule parameters
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (draft.durationDays != null) {
                PreviewDetailRow(
                    label = strings.aiDurationDaysLabel,
                    value = "${draft.durationDays} ${strings.daysUnit}"
                )
            }
            if (draft.dailyLimitMinutes != null) {
                PreviewDetailRow(
                    label = strings.aiDailyLimitLabel,
                    value = "${draft.dailyLimitMinutes} ${strings.minutesShort}"
                )
            }
            if (draft.restrictionType == CustomRestrictionType.SCHEDULED_LOCK &&
                draft.startHour != null && draft.endHour != null
            ) {
                PreviewDetailRow(
                    label = strings.aiScheduleWindowLabel,
                    value = "${ScheduleEvaluator.formatTime(draft.startHour, draft.startMinute ?: 0)} – ${ScheduleEvaluator.formatTime(draft.endHour, draft.endMinute ?: 0)}"
                )
            }
            if (draft.strictModeRequired) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = extended.danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = strings.aiStrictBadge,
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.danger
                    )
                }
            }
        }

        // Conflict Detection Section
        Spacer(modifier = Modifier.height(12.dp))
        if (conflicts.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = extended.dangerContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_preview_conflicts_box")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = extended.danger,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.aiConflictsTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = extended.danger
                        )
                    }
                    conflicts.forEach { conflict ->
                        Text(
                            text = "• ${conflict.localizedMessage(language)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (conflict.severity == ConflictSeverity.CONFLICT) extended.danger
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else {
            StatusPill(
                label = strings.aiNoConflictsLabel,
                tone = StatusBadgeTone.POSITIVE
            )
        }

        // Real Android Execution Transparency Section
        if (capability != null) {
            Spacer(modifier = Modifier.height(12.dp))
            val (badgeLabel, badgeTone) = executionStatusBadge(capability.executionStatus, strings)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = extended.softBlueCard,
                border = BorderStroke(1.dp, extended.softBlueCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.aiAndroidCapabilityTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        StatusPill(label = badgeLabel, tone = badgeTone)
                    }
                    Text(
                        text = capability.localizedSummary(language),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = isPinEnabled && draft.isSensitiveChange(conflicts.isNotEmpty())
        ) {
            Text(
                text = strings.aiPinRequiredForSensitive,
                style = MaterialTheme.typography.labelSmall,
                color = extended.warning,
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Confirm, Edit, Cancel Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("ai_preview_confirm_button")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.aiConfirmButton, maxLines = 1)
            }

            OutlinedButton(
                onClick = onEdit,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("ai_preview_edit_button")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.aiEditButton, maxLines = 1)
            }

            TextButton(
                onClick = onCancel,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("ai_preview_cancel_button")
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text(strings.aiCancelButton, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PreviewDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
