package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.blocker.localizedBlockReason
import com.example.ui.StudyLockUiState
import com.example.ui.components.CleanWhiteCard
import com.example.ui.components.MetricStatCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoftBlueCard
import com.example.ui.components.StatusBadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDuration
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportsScreen(
    uiState: StudyLockUiState,
    onRequestUsageAccess: () -> Unit,
    onOpenContentProtection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val usage = uiState.usageSnapshot

    val dailyScreenStr = if (usage.isUsageAccessGranted && usage.todayScreenTimeMinutes != null) {
        formatDuration(usage.todayScreenTimeMinutes, strings.hoursShort, strings.minutesShort)
    } else "—"

    val weeklyScreenStr = if (usage.isUsageAccessGranted && usage.weeklyScreenTimeMinutes != null) {
        formatDuration(usage.weeklyScreenTimeMinutes, strings.hoursShort, strings.minutesShort)
    } else "—"

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.reportsTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = strings.reportsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!usage.isUsageAccessGranted) {
                item {
                    SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.QueryStats,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.grantUsageAccessTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = strings.grantUsageAccessBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onRequestUsageAccess,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("reports_grant_usage_button")
                                ) {
                                    Text(strings.openSettings)
                                }
                            }
                        }
                    }
                }
            }

            // Screen Time & Wellbeing Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricStatCard(
                            icon = Icons.Filled.Smartphone,
                            label = strings.dailyScreenTime,
                            value = dailyScreenStr,
                            subtitle = if (!usage.isUsageAccessGranted) strings.notGranted else null,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            icon = Icons.Filled.BarChart,
                            label = strings.weeklyScreenTime,
                            value = weeklyScreenStr,
                            subtitle = if (!usage.isUsageAccessGranted) strings.notGranted else null,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricStatCard(
                            icon = Icons.Filled.HourglassBottom,
                            label = strings.timeSaved,
                            value = formatDuration(
                                uiState.savedMinutes,
                                strings.hoursShort,
                                strings.minutesShort
                            ),
                            accentColor = extended.positive,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            icon = Icons.Filled.Block,
                            label = strings.blockedAttempts,
                            value = uiState.blockedAttemptsTotal.toString(),
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricStatCard(
                            icon = Icons.Filled.LocalFireDepartment,
                            label = strings.studyStreak,
                            value = "${uiState.studyStreakDays} ${strings.daysUnit}",
                            accentColor = extended.warning,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            icon = Icons.Filled.CheckCircleOutline,
                            label = strings.completedSessionsLabel,
                            value = uiState.completedSessionsCount.toString(),
                            accentColor = extended.positive,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Local Privacy-Friendly Content Protection Statistics
            item {
                val cpStats = uiState.contentUsageStats
                SectionHeader(title = strings.localContentStatsSection)
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricStatCard(
                            icon = Icons.Filled.OndemandVideo,
                            label = strings.todayVideoTimeLabel,
                            value = if (usage.isUsageAccessGranted) {
                                formatDuration(cpStats.todayVideoMinutes, strings.hoursShort, strings.minutesShort)
                            } else "—",
                            subtitle = if (!usage.isUsageAccessGranted) strings.notGranted else null,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            icon = Icons.Filled.Share,
                            label = strings.todaySocialTimeLabel,
                            value = if (usage.isUsageAccessGranted) {
                                formatDuration(cpStats.todaySocialMinutes, strings.hoursShort, strings.minutesShort)
                            } else "—",
                            subtitle = if (!usage.isUsageAccessGranted) strings.notGranted else null,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricStatCard(
                            icon = Icons.Filled.Policy,
                            label = strings.safeBrowsingAdultBlocksLabel,
                            value = cpStats.totalWebAndSafeBlocks.toString(),
                            accentColor = extended.positive,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatCard(
                            icon = Icons.Filled.Block,
                            label = strings.limitBlocksLabel,
                            value = cpStats.totalVideoAndSocialLimitBlocks.toString(),
                            accentColor = extended.warning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = extended.positive,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.localContentStatsSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenContentProtection,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("reports_open_content_protection_button")
                            ) {
                                Text(strings.openContentProtection)
                            }
                        }
                    }
                }
            }

            // 7-Day Real Screen Time Chart (only shown when real Usage Access is granted)
            if (usage.isUsageAccessGranted && usage.last7Days.isNotEmpty()) {
                item {
                    SectionHeader(title = strings.last7DaysScreenTime)
                    Spacer(modifier = Modifier.height(10.dp))
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        WeeklyBarChart(
                            labels = usage.last7Days.map { it.dayShortLabel },
                            values = usage.last7Days.map { it.screenTimeMinutes },
                            barColor = MaterialTheme.colorScheme.secondary,
                            trackColor = extended.softBlueCard,
                            unitSuffix = strings.minutesShort
                        )
                    }
                }
            }

            // 7-Day Real Focus Statistics Chart
            item {
                SectionHeader(title = strings.focusStatistics)
                Spacer(modifier = Modifier.height(10.dp))
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.last7DaysFocusTime,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            text = "${strings.totalFocusMinutes}: ${formatDuration(uiState.totalFocusMinutes, strings.hoursShort, strings.minutesShort)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    WeeklyBarChart(
                        labels = uiState.last7DaysFocus.map { it.dayShortLabel },
                        values = uiState.last7DaysFocus.map { it.focusMinutes },
                        barColor = MaterialTheme.colorScheme.primary,
                        trackColor = extended.softBlueCard,
                        unitSuffix = strings.minutesShort
                    )
                }
            }

            // Real Foreground App Monitor (UsageStatsManager.queryEvents)
            if (usage.isUsageAccessGranted) {
                item {
                    SectionHeader(title = strings.foregroundActivityTitle)
                    Spacer(modifier = Modifier.height(10.dp))
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        val fg = uiState.recentForegroundApp
                        if (fg == null) {
                            Text(
                                text = strings.foregroundActivityEmpty,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fg.appLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = fg.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = timeFmt.format(Date(fg.lastActiveMillis)),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFamily
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Recent Blocked Attempts (Locally Tracked in Room)
            item {
                SectionHeader(title = strings.recentBlockedAttemptsTitle)
                Spacer(modifier = Modifier.height(10.dp))
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    if (uiState.blockedAttempts.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = strings.noBlockedAttemptsYet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val timeFmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                        val recent = uiState.blockedAttempts.take(15)
                        recent.forEachIndexed { idx, attempt ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = attempt.appLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = timeFmt.format(Date(attempt.timestampMillis)),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = JetBrainsMonoFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(
                                    label = localizedBlockReason(attempt.blockReason, strings),
                                    tone = StatusBadgeTone.WARNING
                                )
                            }
                            if (idx < recent.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = extended.softBlueCardBorder
                                )
                            }
                        }
                    }
                }
            }

            // Honest Metrics Transparency Footnote
            item {
                SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.honestMetricsNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun WeeklyBarChart(
    labels: List<String>,
    values: List<Int>,
    barColor: Color,
    trackColor: Color,
    unitSuffix: String
) {
    val maxVal = (values.maxOrNull() ?: 0).coerceAtLeast(10)

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            val count = values.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.44f).coerceAtMost(28.dp.toPx())
            val corner = CornerRadius(8.dp.toPx(), 8.dp.toPx())

            values.forEachIndexed { idx, value ->
                val x = slotWidth * idx + (slotWidth - barWidth) / 2f
                // Track
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = corner
                )
                // Active Bar
                val fraction = (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val barHeight = (size.height * fraction).coerceAtLeast(
                    if (value > 0) 6.dp.toPx() else 0f
                )
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEachIndexed { idx, label ->
                val v = values.getOrElse(idx) { 0 }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (v > 0) "$v$unitSuffix" else "0",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Medium
                        ),
                        color = if (v > 0) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
