package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.TimeRegainCalculator
import com.example.ui.FocusPreset
import com.example.ui.StudyLockUiState
import com.example.ui.components.TimeRegainCard
import com.example.ui.components.formatDuration
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    uiState: StudyLockUiState,
    onSelectPreset: (FocusPreset) -> Unit,
    onCustomMinutesChange: (Int) -> Unit,
    onAdjustCustomMinutes: (Int) -> Unit,
    onSessionStrictToggle: (Boolean) -> Unit,
    onStartSession: () -> Unit,
    onPauseSession: () -> Unit,
    onResumeSession: () -> Unit,
    onRequestEndSession: () -> Unit,
    onDismissCompleted: () -> Unit,
    onToggleStrictModeClick: () -> Unit,
    onClaimRegainPass: (packageName: String, appLabel: String, minutes: Int) -> Unit,
    onEndRegainPass: (refundUnused: Boolean) -> Unit,
    onOpenSchedulesClick: () -> Unit,
    onOpenAiEngineClick: () -> Unit,
    onOpenSecurityDashboardClick: () -> Unit,
    onOpenContentProtectionClick: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onSwitchLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current

    val timer = uiState.timer
    val isActive = timer.isRunning || timer.isPaused
    val isStrict = uiState.preferences.strictModeActive
    val hasTamperAlert = uiState.tamperAlerts.hasAnyAlert

    var showCustomControls by rememberSaveable { mutableStateOf(false) }
    var customInputText by remember(timer.activeMinutesTarget) {
        mutableStateOf(timer.activeMinutesTarget.toString())
    }

    LaunchedEffect(timer.selectedPreset) {
        if (timer.selectedPreset == FocusPreset.CUSTOM) {
            showCustomControls = true
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = if (isActive) timer.progressFraction else 1f,
        animationSpec = spring(stiffness = 220f),
        label = "dashboard_timer_ring"
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Clean Minimal Top Header — Zero Tagline / Intro Clutter
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = strings.brandTitle,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            onClick = onToggleStrictModeClick,
                            shape = RoundedCornerShape(999.dp),
                            color = if (isStrict) extended.dangerContainer else extended.softBlueCard,
                            border = BorderStroke(
                                1.dp,
                                if (isStrict) extended.danger.copy(alpha = 0.35f) else extended.softBlueCardBorder
                            ),
                            modifier = Modifier.testTag("home_strict_mode_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isStrict) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                    contentDescription = strings.strictShortLabel,
                                    tint = if (isStrict) extended.danger else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isStrict) strings.strictShortLabel else "${uiState.activeRuleCount}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isStrict) extended.danger else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LanguageQuickChip(
                            current = uiState.preferences.language,
                            onSelect = onSwitchLanguage
                        )
                        IconButton(
                            onClick = onOpenSecurityDashboardClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_open_security_dashboard_card")
                        ) {
                            Icon(
                                imageVector = if (hasTamperAlert) Icons.Filled.WarningAmber else Icons.Filled.Security,
                                contentDescription = strings.securityDashboardTitle,
                                tint = if (hasTamperAlert) extended.warning else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // 2. Centerpiece Focus Timer Hero Card (Timer + Customize Time + Start/Pause/End)
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(extended.navyHeroStart, extended.navyHeroEnd)
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Compact completion banner with earned Time Regain minutes
                            AnimatedVisibility(visible = timer.justCompletedBanner) {
                                val earnedMins = TimeRegainCalculator.earnedRegainMinutesForFocus(
                                    timer.activeMinutesTarget
                                )
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "${strings.sessionCompletedTitle} • +${earnedMins}${strings.minutesShort} ${strings.timeRegainEarnedPrefix}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = onDismissCompleted,
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = strings.cancel,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Live Circular Focus Timer Dial
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(204.dp)
                                    .testTag("home_focus_timer_dial")
                            ) {
                                val trackColor = Color.White.copy(alpha = 0.14f)
                                val arcColor = Color.White
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 10.dp.toPx()
                                    val inset = strokeWidth / 2f
                                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                                    drawArc(
                                        color = trackColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        color = arcColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f * animatedProgress,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = formatTimerClock(timer.remainingSeconds),
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-1).sp
                                        ),
                                        color = Color.White
                                    )
                                    Text(
                                        text = when {
                                            timer.isRunning && timer.strictLockEnabled -> strings.strictShortLabel
                                            timer.isRunning -> strings.active
                                            timer.isPaused -> strings.pauseSession
                                            else -> "${timer.activeMinutesTarget}${strings.minutesShort}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }
                            }

                            if (!isActive) {
                                // Preset Pills: 25m | 45m | 60m | 90m | Custom
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val presets = listOf(
                                        FocusPreset.POMODORO_25 to "25${strings.minutesShort}",
                                        FocusPreset.STUDY_45 to "45${strings.minutesShort}",
                                        FocusPreset.STUDY_60 to "60${strings.minutesShort}",
                                        FocusPreset.DEEP_90 to "90${strings.minutesShort}",
                                        FocusPreset.CUSTOM to strings.presetCustom
                                    )
                                    presets.forEach { (preset, label) ->
                                        val selected = timer.selectedPreset == preset
                                        Surface(
                                            onClick = {
                                                onSelectPreset(preset)
                                                showCustomControls = preset == FocusPreset.CUSTOM
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.12f),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(40.dp)
                                                .testTag("home_preset_${preset.key}")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = if (selected) extended.navyHeroStart else Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                // Quick -5m / Customize Time / +5m Bar
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        onClick = { onAdjustCustomMinutes(-5) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = 0.12f),
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("home_custom_minus_5_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Remove,
                                                contentDescription = "-5m",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = { showCustomControls = !showCustomControls },
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = if (showCustomControls) 0.22f else 0.12f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("home_customize_time_toggle")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Tune,
                                                contentDescription = strings.customizeTimeLabel,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "${strings.customizeTimeLabel} • ${timer.activeMinutesTarget}${strings.minutesShort}",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = JetBrainsMonoFamily
                                                ),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = { onAdjustCustomMinutes(5) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = 0.12f),
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("home_custom_plus_5_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = "+5m",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                // Expandable Fine-Grained Customize Time (Slider + Direct Minutes Input)
                                AnimatedVisibility(visible = showCustomControls) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White.copy(alpha = 0.10f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Slider(
                                                    value = timer.activeMinutesTarget.toFloat().coerceIn(5f, 240f),
                                                    onValueChange = { value ->
                                                        val snapped = (value / 5f).roundToInt() * 5
                                                        onCustomMinutesChange(snapped.coerceIn(5, 240))
                                                    },
                                                    valueRange = 5f..240f,
                                                    colors = SliderDefaults.colors(
                                                        thumbColor = Color.White,
                                                        activeTrackColor = Color.White,
                                                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("home_custom_time_slider")
                                                )

                                                OutlinedTextField(
                                                    value = customInputText,
                                                    onValueChange = { raw ->
                                                        val digits = raw.filter { it.isDigit() }.take(3)
                                                        customInputText = digits
                                                        digits.toIntOrNull()?.let { parsed ->
                                                            if (parsed in 5..240) {
                                                                onCustomMinutesChange(parsed)
                                                            }
                                                        }
                                                    },
                                                    singleLine = true,
                                                    placeholder = {
                                                        Text(
                                                            text = strings.customMinutesInputHint,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White.copy(alpha = 0.55f)
                                                        )
                                                    },
                                                    textStyle = MaterialTheme.typography.labelLarge.copy(
                                                        fontFamily = JetBrainsMonoFamily,
                                                        textAlign = TextAlign.Center,
                                                        color = Color.White
                                                    ),
                                                    keyboardOptions = KeyboardOptions(
                                                        keyboardType = KeyboardType.Number,
                                                        imeAction = ImeAction.Done
                                                    ),
                                                    keyboardActions = KeyboardActions(
                                                        onDone = {
                                                            val clamped = (customInputText.toIntOrNull()
                                                                ?: timer.activeMinutesTarget).coerceIn(5, 240)
                                                            customInputText = clamped.toString()
                                                            onCustomMinutesChange(clamped)
                                                            focusManager.clearFocus()
                                                        }
                                                    ),
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = Color.White,
                                                        unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                                                        cursorColor = Color.White,
                                                        focusedTextColor = Color.White,
                                                        unfocusedTextColor = Color.White
                                                    ),
                                                    modifier = Modifier
                                                        .width(78.dp)
                                                        .testTag("home_custom_minutes_input")
                                                )
                                            }
                                        }
                                    }
                                }

                                // Primary Action Row: Strict Toggle + Start Focus
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = { onSessionStrictToggle(!timer.strictLockEnabled) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (timer.strictLockEnabled) {
                                            Color.White.copy(alpha = 0.24f)
                                        } else {
                                            Color.White.copy(alpha = 0.10f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (timer.strictLockEnabled) Color.White else Color.White.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier
                                            .height(50.dp)
                                            .testTag("home_session_strict_toggle")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (timer.strictLockEnabled) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                                contentDescription = strings.strictShortLabel,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = strings.strictShortLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = onStartSession,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = extended.navyHeroStart
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("home_start_focus_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.startFocus,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            } else {
                                // Running / Paused Session Controls
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (!timer.strictLockEnabled) {
                                        Button(
                                            onClick = {
                                                if (timer.isRunning) onPauseSession() else onResumeSession()
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color.White,
                                                contentColor = extended.navyHeroStart
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(50.dp)
                                                .testTag("home_pause_resume_button")
                                        ) {
                                            Icon(
                                                imageVector = if (timer.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (timer.isRunning) strings.pauseSession else strings.resumeSession,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = onRequestEndSession,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("home_end_session_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Stop,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.endSession,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Compact 4-Metric Dashboard Strip (Clean Numbers Only, Zero Blurbs)
            item {
                val screenText = if (uiState.usageSnapshot.isUsageAccessGranted &&
                    uiState.usageSnapshot.todayScreenTimeMinutes != null
                ) {
                    formatDuration(
                        uiState.usageSnapshot.todayScreenTimeMinutes,
                        strings.hoursShort,
                        strings.minutesShort
                    )
                } else {
                    "—"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactStatTile(
                        icon = Icons.Filled.Timer,
                        value = formatDuration(
                            uiState.todayFocusMinutes,
                            strings.hoursShort,
                            strings.minutesShort
                        ),
                        label = strings.dashStatFocus,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_focus_time_card")
                    )
                    CompactStatTile(
                        icon = Icons.Filled.Smartphone,
                        value = screenText,
                        label = strings.dashStatScreen,
                        tint = if (uiState.usageSnapshot.isUsageAccessGranted) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            extended.warning
                        },
                        onClick = if (!uiState.usageSnapshot.isUsageAccessGranted) {
                            onRequestUsageAccess
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_screen_time_card")
                    )
                    CompactStatTile(
                        icon = Icons.Filled.Block,
                        value = uiState.blockedAttemptsTotal.toString(),
                        label = strings.dashStatBlocked,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_blocked_attempts_card")
                    )
                    CompactStatTile(
                        icon = Icons.Filled.LocalFireDepartment,
                        value = "${uiState.studyStreakDays}",
                        label = strings.dashStatStreak,
                        tint = extended.warning,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_study_streak_card")
                    )
                }
            }

            // 4. Time Regain App System Card
            item {
                TimeRegainCard(
                    bankMinutes = uiState.preferences.timeRegainBankMinutes,
                    activePass = uiState.preferences.activeRegainPass,
                    blockerRules = uiState.blockerRules,
                    isLockedByFocusOrStrict = isStrict || timer.isRunning,
                    onClaimPass = onClaimRegainPass,
                    onEndPass = onEndRegainPass
                )
            }

            // 5. Minimal Quick-Access Pills (AI Rules, Schedules, Content)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickPillAction(
                        icon = Icons.Filled.AutoAwesome,
                        label = strings.dashShortcutAi,
                        onClick = onOpenAiEngineClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_open_ai_engine_button")
                    )
                    QuickPillAction(
                        icon = Icons.Filled.Schedule,
                        label = strings.dashShortcutSchedules,
                        onClick = onOpenSchedulesClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_manage_schedules_button")
                    )
                    QuickPillAction(
                        icon = Icons.Filled.Policy,
                        label = strings.dashShortcutContent,
                        onClick = onOpenContentProtectionClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_open_content_protection_card")
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }

        // Floating Personal AI Assistant Button
        ExtendedFloatingActionButton(
            onClick = onOpenAiEngineClick,
            icon = {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = strings.aiAssistantFabLabel
                )
            },
            text = {
                Text(
                    text = strings.aiAssistantFabLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 16.dp)
                .testTag("home_ai_assistant_fab")
        )
    }
}

@Composable
private fun CompactStatTile(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val extended = LocalExtendedColors.current
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.softBlueCardBorder),
            modifier = modifier
        ) { content() }
    } else {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.softBlueCardBorder),
            modifier = modifier
        ) { content() }
    }
}

@Composable
private fun QuickPillAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = extended.softBlueCard,
        border = BorderStroke(1.dp, extended.softBlueCardBorder),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LanguageQuickChip(
    current: AppLanguage,
    onSelect: (AppLanguage) -> Unit
) {
    val extended = LocalExtendedColors.current
    Surface(
        onClick = {
            val next = if (current == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN
            onSelect(next)
        },
        shape = RoundedCornerShape(999.dp),
        color = extended.softBlueCard,
        border = BorderStroke(1.dp, extended.softBlueCardBorder),
        modifier = Modifier
            .height(36.dp)
            .testTag("home_language_toggle")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = if (current == AppLanguage.EN) "EN" else "বাংলা",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (current == AppLanguage.EN) "বাংলা" else "EN",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatTimerClock(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
