package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.ScheduleEntity
import com.example.system.ScheduleEvaluator
import com.example.ui.FocusPreset
import com.example.ui.StudyLockUiState
import com.example.ui.components.CleanWhiteCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoftBlueCard
import com.example.ui.components.StatusBadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDuration
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors
import java.util.Locale

@Composable
fun FocusAndScheduleScreen(
    uiState: StudyLockUiState,
    initialSubTab: Int,
    onSelectPreset: (FocusPreset) -> Unit,
    onCustomMinutesChange: (Int) -> Unit,
    onSessionStrictToggle: (Boolean) -> Unit,
    onStartSession: () -> Unit,
    onPauseSession: () -> Unit,
    onResumeSession: () -> Unit,
    onRequestEndSession: () -> Unit,
    onDismissCompleted: () -> Unit,
    onAddSchedule: (String, Int, Int, Int, Int, Boolean, Int, Boolean) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    onDeleteSchedule: (ScheduleEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    var activeTab by remember { mutableIntStateOf(initialSubTab) }

    LaunchedEffect(initialSubTab) {
        activeTab = initialSubTab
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = strings.focusTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // Premium Segmented Pill Switch: Focus Timer | Schedules
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = extended.softBlueCard,
                    border = BorderStroke(1.dp, extended.softBlueCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SegmentTabButton(
                            label = strings.tabFocusTimer,
                            selected = activeTab == 0,
                            onClick = { activeTab = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("focus_subtab_timer")
                        )
                        SegmentTabButton(
                            label = strings.tabSchedules,
                            selected = activeTab == 1,
                            onClick = { activeTab = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("focus_subtab_schedules")
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = activeTab,
                label = "focus_schedule_tab",
                modifier = Modifier.weight(1f)
            ) { tab ->
                if (tab == 0) {
                    FocusTimerContent(
                        uiState = uiState,
                        onSelectPreset = onSelectPreset,
                        onCustomMinutesChange = onCustomMinutesChange,
                        onSessionStrictToggle = onSessionStrictToggle,
                        onStartSession = onStartSession,
                        onPauseSession = onPauseSession,
                        onResumeSession = onResumeSession,
                        onRequestEndSession = onRequestEndSession,
                        onDismissCompleted = onDismissCompleted
                    )
                } else {
                    SchedulesContent(
                        uiState = uiState,
                        onAddSchedule = onAddSchedule,
                        onToggleSchedule = onToggleSchedule,
                        onDeleteSchedule = onDeleteSchedule
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusTimerContent(
    uiState: StudyLockUiState,
    onSelectPreset: (FocusPreset) -> Unit,
    onCustomMinutesChange: (Int) -> Unit,
    onSessionStrictToggle: (Boolean) -> Unit,
    onStartSession: () -> Unit,
    onPauseSession: () -> Unit,
    onResumeSession: () -> Unit,
    onRequestEndSession: () -> Unit,
    onDismissCompleted: () -> Unit
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val timer = uiState.timer
    val isActive = timer.isRunning || timer.isPaused

    val animatedProgress by animateFloatAsState(
        targetValue = timer.progressFraction,
        animationSpec = spring(stiffness = 200f),
        label = "timer_ring_progress"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            AnimatedVisibility(visible = timer.justCompletedBanner) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = extended.positiveContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = extended.positive,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.sessionCompletedTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = extended.positive
                            )
                            Text(
                                text = strings.sessionCompletedBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = onDismissCompleted) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.cancel,
                                tint = extended.positive
                            )
                        }
                    }
                }
            }
        }

        // Focus Timer Ring Card
        item {
            SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    val mins = timer.remainingSeconds / 60
                    val secs = timer.remainingSeconds % 60
                    val timeFormatted = String.format(Locale.US, "%02d:%02d", mins, secs)

                    val trackColor = extended.softBlueCardBorder
                    val progressColor = if (timer.strictLockEnabled) extended.danger else MaterialTheme.colorScheme.primary

                    Box(
                        modifier = Modifier.size(224.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 14.dp.toPx()
                            val diameter = size.minDimension - strokeWidth
                            val topLeft = Offset(
                                (size.width - diameter) / 2f,
                                (size.height - diameter) / 2f
                            )
                            val arcSize = Size(diameter, diameter)

                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )

                            drawArc(
                                color = progressColor,
                                startAngle = -90f,
                                sweepAngle = animatedProgress * 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = timeFormatted,
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("focus_timer_display")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusPill(
                                label = when {
                                    timer.isRunning && timer.strictLockEnabled -> strings.protectionStrictActive
                                    timer.isRunning -> strings.active
                                    timer.isPaused -> strings.pauseSession
                                    else -> presetLabel(timer.selectedPreset, strings)
                                },
                                tone = when {
                                    timer.isRunning && timer.strictLockEnabled -> StatusBadgeTone.DANGER
                                    timer.isRunning -> StatusBadgeTone.POSITIVE
                                    else -> StatusBadgeTone.NEUTRAL
                                }
                            )
                        }
                    }

                    // Strict Mode Toggle for Session
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = if (timer.strictLockEnabled) extended.danger else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.strictModeForSession,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = strings.strictModeLockHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = timer.strictLockEnabled,
                            enabled = !isActive,
                            onCheckedChange = onSessionStrictToggle,
                            modifier = Modifier.testTag("focus_strict_toggle")
                        )
                    }

                    // Primary Controls
                    if (!isActive) {
                        Button(
                            onClick = onStartSession,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("focus_start_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.startSession, style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!timer.strictLockEnabled) {
                                OutlinedButton(
                                    onClick = if (timer.isRunning) onPauseSession else onResumeSession,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .testTag("focus_pause_resume_button"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(
                                        imageVector = if (timer.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (timer.isRunning) strings.pauseSession else strings.resumeSession)
                                }
                            }
                            Button(
                                onClick = onRequestEndSession,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("focus_end_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = extended.danger,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.endSession)
                            }
                        }
                    }

                    Text(
                        text = strings.strictFocusUninstallLimitation,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Preset Selector Chips
        item {
            CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FocusPreset.entries.forEach { preset ->
                        val selected = timer.selectedPreset == preset
                        FilterChip(
                            selected = selected,
                            enabled = !isActive,
                            onClick = { onSelectPreset(preset) },
                            label = { Text(presetLabel(preset, strings)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("focus_preset_${preset.key}")
                        )
                    }
                }

                AnimatedVisibility(visible = timer.selectedPreset == FocusPreset.CUSTOM && !isActive) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.customDurationLabel,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${timer.customMinutes} ${strings.minutesShort}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = timer.customMinutes.toFloat(),
                            onValueChange = { onCustomMinutesChange((it / 5f).toInt() * 5) },
                            valueRange = 5f..180f,
                            steps = 34,
                            modifier = Modifier.testTag("focus_custom_slider")
                        )
                    }
                }
            }
        }

        // Recent Focus Sessions
        item {
            SectionHeader(title = strings.recentSessions)
            Spacer(modifier = Modifier.height(10.dp))
            CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                if (uiState.focusSessions.isEmpty()) {
                    Text(
                        text = strings.noSessionsYet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.focusSessions.take(6).forEachIndexed { index, session ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${session.plannedMinutes}${strings.minutesShort} • ${session.dateKey}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = formatDuration(
                                        (session.completedSeconds / 60).coerceAtLeast(1),
                                        strings.hoursShort,
                                        strings.minutesShort
                                    ),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = if (session.completed) strings.active else strings.endSession,
                                tone = if (session.completed) StatusBadgeTone.POSITIVE else StatusBadgeTone.WARNING
                            )
                        }
                        if (index < uiState.focusSessions.take(6).lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 10.dp),
                                color = extended.softBlueCardBorder
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchedulesContent(
    uiState: StudyLockUiState,
    onAddSchedule: (String, Int, Int, Int, Int, Boolean, Int, Boolean) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    onDeleteSchedule: (ScheduleEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val strictLocked = uiState.preferences.strictModeActive
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.schedulesTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.scheduleAutoNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("schedules_add_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.addSchedule, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (uiState.schedules.isEmpty()) {
            item {
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = strings.noSchedulesCreated,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(uiState.schedules.size, key = { uiState.schedules[it].id }) { idx ->
                val schedule = uiState.schedules[idx]
                val isActiveNow = uiState.activeSchedules.any { it.id == schedule.id }
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = schedule.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (isActiveNow) {
                                    StatusPill(
                                        label = strings.scheduleActiveNow,
                                        tone = StatusBadgeTone.POSITIVE
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${ScheduleEvaluator.formatTime(schedule.startHour, schedule.startMinute)}  —  ${ScheduleEvaluator.formatTime(schedule.endHour, schedule.endMinute)}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFamily
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Switch(
                            checked = schedule.isEnabled,
                            enabled = !(strictLocked && schedule.isEnabled),
                            onCheckedChange = { onToggleSchedule(schedule.id, it) },
                            modifier = Modifier.testTag("schedule_toggle_${schedule.id}")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            strings.dayShortNames.forEachIndexed { dayIdx, dayLabel ->
                                val activeDay = schedule.includesDayIndex(dayIdx)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (activeDay) MaterialTheme.colorScheme.primary
                                            else extended.softBlueCard
                                        )
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (activeDay) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (!strictLocked) {
                            IconButton(
                                onClick = { onDeleteSchedule(schedule) },
                                modifier = Modifier.testTag("delete_schedule_${schedule.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateScheduleDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, sh, sm, eh, em, daily, mask, strict ->
                onAddSchedule(title, sh, sm, eh, em, daily, mask, strict)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CreateScheduleDialog(
    onDismiss: () -> Unit,
    onSave: (String, Int, Int, Int, Int, Boolean, Int, Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var isDaily by remember { mutableStateOf(true) }
    var daysMask by remember { mutableIntStateOf(31) } // Mon-Fri default for weekly
    var startHour by remember { mutableIntStateOf(20) }
    var startMinute by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(22) }
    var endMinute by remember { mutableIntStateOf(30) }
    var strictDuring by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addSchedule) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text(strings.scheduleNameHint) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SegmentTabButton(
                        label = strings.dailyAutomaticLock,
                        selected = isDaily,
                        onClick = { isDaily = true },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentTabButton(
                        label = strings.weeklySchedule,
                        selected = !isDaily,
                        onClick = { isDaily = false },
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(visible = !isDaily) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.selectDaysLabel, style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            strings.dayShortNames.forEachIndexed { idx, label ->
                                val selected = (daysMask and (1 shl idx)) != 0
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .clickable {
                                            val toggled = daysMask xor (1 shl idx)
                                            if (toggled != 0) daysMask = toggled
                                        }
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TimeStepperBox(
                        label = strings.startTimeLabel,
                        hour = startHour,
                        minute = startMinute,
                        onHourChange = { startHour = it },
                        onMinuteChange = { startMinute = it },
                        modifier = Modifier.weight(1f)
                    )
                    TimeStepperBox(
                        label = strings.endTimeLabel,
                        hour = endHour,
                        minute = endMinute,
                        onHourChange = { endHour = it },
                        onMinuteChange = { endMinute = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.strictLockDuringSchedule,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = strictDuring,
                        onCheckedChange = { strictDuring = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, startHour, startMinute, endHour, endMinute, isDaily, daysMask, strictDuring)
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_schedule_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun TimeStepperBox(
    label: String,
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = extended.softBlueCard,
        border = BorderStroke(1.dp, extended.softBlueCardBorder)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { onHourChange((hour + 1) % 24) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
                    }
                    Text(
                        text = String.format(Locale.US, "%02d", hour),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily)
                    )
                    IconButton(
                        onClick = { onHourChange((hour + 23) % 24) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                    }
                }
                Text(":", style = MaterialTheme.typography.titleMedium)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { onMinuteChange((minute + 15) % 60) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
                    }
                    Text(
                        text = String.format(Locale.US, "%02d", minute),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily)
                    )
                    IconButton(
                        onClick = { onMinuteChange((minute + 45) % 60) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

private fun presetLabel(preset: FocusPreset, strings: AppStrings): String = when (preset) {
    FocusPreset.POMODORO_25 -> strings.presetPomodoro
    FocusPreset.STUDY_45 -> strings.presetStudy45
    FocusPreset.STUDY_60 -> strings.presetStudy60
    FocusPreset.DEEP_90 -> strings.presetDeep90
    FocusPreset.CUSTOM -> strings.presetCustom
}
