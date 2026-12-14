package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.streak.AchievementProgress
import com.example.streak.CalendarDayCell
import com.example.streak.StudyBadgeId
import com.example.ui.StudyLockUiState
import com.example.ui.components.CleanWhiteCard
import com.example.ui.components.SoftBlueCard
import com.example.ui.components.StatusBadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StreakDashboardScreen(
    uiState: StudyLockUiState,
    onUpdateDailyGoal: (Int) -> Unit,
    onApplyYesterdayRecovery: ((Boolean) -> Unit) -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val summary = uiState.streakSummary

    var calendarTab by remember { mutableIntStateOf(0) } // 0 = Weekly, 1 = Monthly
    var customGoalText by remember(summary.dailyGoalMinutes) {
        mutableStateOf(summary.dailyGoalMinutes.toString())
    }
    var selectedHeatmapCell by remember { mutableStateOf<CalendarDayCell?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.streakTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (summary.todayGoalMet) {
                        StatusPill(
                            label = strings.streakGoalCompletedBadge,
                            tone = StatusBadgeTone.POSITIVE,
                            modifier = Modifier.testTag("streak_today_met_pill")
                        )
                    }
                }
            }

            // Hero 2x2 Cards: Current Streak, Longest Streak, Total Study Days, Today's Goal
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StreakHeroCard(
                            label = strings.streakCurrentLabel,
                            value = "${summary.currentStreakDays}",
                            unit = strings.streakDaysUnit,
                            icon = Icons.Filled.LocalFireDepartment,
                            accent = Color(0xFFEA580C),
                            highlighted = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("streak_current_card")
                        )
                        StreakHeroCard(
                            label = strings.streakLongestLabel,
                            value = "${summary.longestStreakDays}",
                            unit = strings.streakDaysUnit,
                            icon = Icons.Filled.EmojiEvents,
                            accent = Color(0xFFD97706),
                            highlighted = false,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("streak_longest_card")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StreakHeroCard(
                            label = strings.streakTotalDaysLabel,
                            value = "${summary.totalStudyDays}",
                            unit = strings.streakDaysUnit,
                            icon = Icons.Filled.MenuBook,
                            accent = MaterialTheme.colorScheme.primary,
                            highlighted = false,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("streak_total_days_card")
                        )
                        CleanWhiteCard(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("streak_todays_goal_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.TrackChanges,
                                    contentDescription = null,
                                    tint = extended.positive,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.streakTodaysGoalLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${summary.todayCompletedMinutes} / ${summary.dailyGoalMinutes}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.streakMinutesUnit,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { summary.todayGoalProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = if (summary.todayGoalMet) extended.positive else MaterialTheme.colorScheme.primary,
                                trackColor = extended.softBlueCard
                            )
                        }
                    }
                }
            }

            // Streak Recovery Policy Card (1 shield per 30 days)
            item {
                SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = strings.streakRecoveryTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (summary.canRecoverYesterday) {
                                        strings.streakRecoveryDesc
                                    } else {
                                        strings.streakRecoveryUnavailableMsg
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (summary.canRecoverYesterday) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onApplyYesterdayRecovery { ok ->
                                        if (ok) onShowSnackbar(strings.streakRecoveryAppliedMsg)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("streak_recover_yesterday_button")
                            ) {
                                Text(strings.streakRecoveryApplyButton)
                            }
                        }
                    }
                }
            }

            // Weekly & Monthly Activity Calendar Card
            item {
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = calendarTab == 0,
                            onClick = { calendarTab = 0 },
                            label = { Text(strings.streakWeeklyTab) },
                            modifier = Modifier.testTag("streak_tab_weekly")
                        )
                        FilterChip(
                            selected = calendarTab == 1,
                            onClick = { calendarTab = 1 },
                            label = { Text(strings.streakMonthlyTab) },
                            modifier = Modifier.testTag("streak_tab_monthly")
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (calendarTab == 0) {
                        WeeklyCalendarRow(cells = summary.weeklyCells)
                    } else {
                        MonthlyCalendarGrid(
                            cells = summary.monthlyCells,
                            leadingEmptySlots = summary.monthlyLeadingEmptySlots
                        )
                    }
                }
            }

            // GitHub-style 12-Week Contribution Heatmap
            item {
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = strings.streakHeatmapTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.streakHeatmapSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    ContributionHeatmapGrid(
                        cells = summary.heatmapCells,
                        onSelectCell = { selectedHeatmapCell = it }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val infoText = selectedHeatmapCell?.let { cell ->
                            "${cell.dateKey}: ${cell.completedMinutes}/${cell.goalMinutes}m"
                        } ?: strings.streakStrictCountingNote
                        Text(
                            text = infoText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(strings.streakLessLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            (0..4).forEach { lvl ->
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(heatmapColorFor(lvl, MaterialTheme.colorScheme.primary, extended.softBlueCard))
                                )
                            }
                            Text(strings.streakMoreLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Daily Focus Goal Customizer
            item {
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = strings.streakDailyGoalTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30, 45, 60, 90, 120).forEach { preset ->
                            FilterChip(
                                selected = summary.dailyGoalMinutes == preset,
                                onClick = {
                                    customGoalText = preset.toString()
                                    onUpdateDailyGoal(preset)
                                },
                                label = { Text("${preset}m") },
                                modifier = Modifier.testTag("streak_goal_preset_$preset")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = customGoalText,
                            onValueChange = { raw -> customGoalText = raw.filter { it.isDigit() }.take(3) },
                            label = { Text(strings.streakCustomGoalHint) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("streak_custom_goal_input")
                        )
                        Button(
                            onClick = {
                                val parsed = customGoalText.toIntOrNull()
                                if (parsed != null) {
                                    onUpdateDailyGoal(parsed.coerceIn(10, 480))
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("streak_save_goal_button")
                        ) {
                            Text(strings.streakSaveGoalButton)
                        }
                    }
                }
            }

            // Achievements (All 6 Badges)
            item {
                Text(
                    text = strings.achievementsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    summary.achievements.chunked(2).forEach { rowBadges ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowBadges.forEach { badge ->
                                AchievementBadgeCard(
                                    progress = badge,
                                    strings = strings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("achievement_badge_${badge.badgeId.id}")
                                )
                            }
                            if (rowBadges.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakHeroCard(
    label: String,
    value: String,
    unit: String,
    icon: ImageVector,
    accent: Color,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    val content: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }

    if (highlighted) {
        SoftBlueCard(modifier = modifier) { content() }
    } else {
        CleanWhiteCard(modifier = modifier) { content() }
    }
}

@Composable
private fun WeeklyCalendarRow(cells: List<CalendarDayCell>) {
    val extended = LocalExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        cells.forEach { cell ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = cell.dayShortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (cell.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.Normal
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                cell.goalMet -> MaterialTheme.colorScheme.primary
                                cell.completedMinutes > 0 -> extended.softBlueCard
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            }
                        )
                        .border(
                            width = if (cell.isToday) 2.dp else 0.dp,
                            color = if (cell.isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (cell.goalMet) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "${cell.dayOfMonth}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text(
                    text = "${cell.completedMinutes}m",
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MonthlyCalendarGrid(
    cells: List<CalendarDayCell>,
    leadingEmptySlots: Int
) {
    val extended = LocalExtendedColors.current
    val headers = listOf("S", "M", "T", "W", "T", "F", "S")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            headers.forEach { h ->
                Text(
                    text = h,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        val padded: List<CalendarDayCell?> = List(leadingEmptySlots) { null } + cells
        padded.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                week.forEach { cell ->
                    if (cell == null) {
                        Spacer(modifier = Modifier.weight(1f))
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    heatmapColorFor(
                                        cell.intensityLevel,
                                        MaterialTheme.colorScheme.primary,
                                        extended.softBlueCard
                                    )
                                )
                                .border(
                                    width = if (cell.isToday) 1.5.dp else 0.dp,
                                    color = if (cell.isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${cell.dayOfMonth}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (cell.isToday || cell.goalMet) FontWeight.Bold else FontWeight.Normal,
                                color = if (cell.intensityLevel >= 3) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                repeat(7 - week.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ContributionHeatmapGrid(
    cells: List<CalendarDayCell>,
    onSelectCell: (CalendarDayCell) -> Unit
) {
    val extended = LocalExtendedColors.current
    val primary = MaterialTheme.colorScheme.primary
    val columns = cells.chunked(7)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        columns.forEach { weekColumn ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                weekColumn.forEach { cell ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(heatmapColorFor(cell.intensityLevel, primary, extended.softBlueCard))
                            .border(
                                width = if (cell.isToday) 1.5.dp else 0.dp,
                                color = if (cell.isToday) primary else Color.Transparent,
                                shape = RoundedCornerShape(4.dp)
                            )
                            .clickable { onSelectCell(cell) }
                    )
                }
            }
        }
    }
}

private fun heatmapColorFor(level: Int, primary: Color, emptyColor: Color): Color = when (level) {
    0 -> emptyColor
    1 -> primary.copy(alpha = 0.25f)
    2 -> primary.copy(alpha = 0.50f)
    3 -> primary.copy(alpha = 0.80f)
    else -> primary
}

@Composable
private fun AchievementBadgeCard(
    progress: AchievementProgress,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    val (title, desc, icon) = when (progress.badgeId) {
        StudyBadgeId.FIRST_FOCUS -> Triple(strings.badgeFirstFocusTitle, strings.badgeFirstFocusDesc, Icons.Filled.Bolt)
        StudyBadgeId.WARRIOR_3_DAY -> Triple(strings.badgeWarrior3Title, strings.badgeWarrior3Desc, Icons.Filled.LocalFireDepartment)
        StudyBadgeId.DISCIPLINE_7_DAY -> Triple(strings.badgeDiscipline7Title, strings.badgeDiscipline7Desc, Icons.Filled.MilitaryTech)
        StudyBadgeId.CHAMPION_30_DAY -> Triple(strings.badgeChampion30Title, strings.badgeChampion30Desc, Icons.Filled.EmojiEvents)
        StudyBadgeId.DEEP_FOCUS -> Triple(strings.badgeDeepFocusTitle, strings.badgeDeepFocusDesc, Icons.Filled.Psychology)
        StudyBadgeId.DIGITAL_MASTER -> Triple(strings.badgeDigitalMasterTitle, strings.badgeDigitalMasterDesc, Icons.Filled.WorkspacePremium)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (progress.isUnlocked) extended.softBlueCard else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (progress.isUnlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else extended.softBlueCardBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (progress.isUnlocked) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (progress.isUnlocked) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                StatusPill(
                    label = if (progress.isUnlocked) strings.achievementUnlockedLabel else strings.achievementLockedLabel,
                    tone = if (progress.isUnlocked) StatusBadgeTone.POSITIVE else StatusBadgeTone.NEUTRAL
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            LinearProgressIndicator(
                progress = { progress.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = if (progress.isUnlocked) extended.positive else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Text(
                text = "${progress.currentValue} / ${progress.targetValue}",
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
