package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.blocker.AppBlockingEvaluator
import com.example.data.local.BlockerRuleEntity
import com.example.data.local.BlockerRuleType
import com.example.data.preferences.ActiveAppRegainPass
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.delay
import java.util.Locale

private val REGAIN_DURATION_OPTIONS = listOf(5, 10, 15)

@Composable
fun TimeRegainCard(
    bankMinutes: Int,
    activePass: ActiveAppRegainPass?,
    blockerRules: List<BlockerRuleEntity>,
    isLockedByFocusOrStrict: Boolean,
    onClaimPass: (packageName: String, appLabel: String, minutes: Int) -> Unit,
    onEndPass: (refundUnused: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current

    // Build deduplicated selectable app list: user's custom blocked apps first, then popular distracting apps
    val selectableApps = remember(blockerRules) {
        val list = mutableListOf<Pair<String, String>>() // label to packageName
        val seen = mutableSetOf<String>()
        blockerRules
            .filter { it.ruleType == BlockerRuleType.CUSTOM_APP && it.isEnabled && it.target.isNotBlank() }
            .forEach { rule ->
                val pkg = rule.target.trim().lowercase()
                if (seen.add(pkg)) {
                    list.add(rule.label to rule.target.trim())
                }
            }
        AppBlockingEvaluator.POPULAR_SELECTABLE_APPS.forEach { (label, pkg) ->
            if (seen.add(pkg.lowercase())) {
                list.add(label to pkg)
            }
        }
        list
    }

    var selectedPackage by rememberSaveable {
        mutableStateOf(selectableApps.firstOrNull()?.second ?: "com.instagram.android")
    }
    var selectedMinutes by rememberSaveable { mutableIntStateOf(5) }

    val selectedPair = selectableApps.firstOrNull { it.second == selectedPackage }
        ?: selectableApps.firstOrNull()
        ?: ("Instagram" to "com.instagram.android")

    // Live 1-second countdown ticker while an app regain pass is active
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activePass?.expiresAtMillis) {
        if (activePass == null) return@LaunchedEffect
        while (true) {
            val now = System.currentTimeMillis()
            nowMillis = now
            if (!activePass.isActiveAt(now)) {
                onEndPass(false)
                break
            }
            delay(1_000L)
        }
    }

    val isPassCurrentlyActive = activePass != null && activePass.isActiveAt(nowMillis)

    CleanWhiteCard(modifier = modifier.fillMaxWidth()) {
        // Header Row: Title + Rate Badge + Earned Bank Pill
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
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(extended.softBlueCard),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.HourglassTop,
                        contentDescription = strings.timeRegainTitle,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Text(
                        text = strings.timeRegainTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.timeRegainRateChip,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (bankMinutes > 0) extended.positiveContainer else extended.softBlueCard,
                border = BorderStroke(
                    1.dp,
                    if (bankMinutes > 0) extended.positive.copy(alpha = 0.28f) else extended.softBlueCardBorder
                ),
                modifier = Modifier.testTag("home_regain_bank_badge")
            ) {
                Text(
                    text = "${bankMinutes}${strings.minutesShort} ${strings.timeRegainBankLabel}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = if (bankMinutes > 0) extended.positive else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (activePass != null && activePass.isActiveAt(nowMillis)) {
            val remainingSec = activePass.remainingSecondsAt(nowMillis)
            val mins = remainingSec / 60
            val secs = remainingSec % 60
            val formattedCountdown = String.format(Locale.US, "%02d:%02d", mins, secs)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = extended.softBlueCard,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_regain_active_pass_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(extended.positive.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LockOpen,
                                contentDescription = null,
                                tint = extended.positive,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = activePass.appLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$formattedCountdown ${strings.timeRegainLeftSuffix}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = extended.positive
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    OutlinedButton(
                        onClick = { onEndPass(true) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("home_regain_lock_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.timeRegainLockNowButton,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        } else {
            // Selectable App Chips Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(selectableApps, key = { it.second }) { (label, pkg) ->
                    val selected = pkg == selectedPair.second
                    Surface(
                        onClick = { selectedPackage = pkg },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else extended.softBlueCard,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else extended.softBlueCardBorder
                        ),
                        modifier = Modifier.testTag("regain_app_chip_${pkg.substringAfterLast('.')}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Duration Selector Pills + Unlock Action
            val canUnlock = !isLockedByFocusOrStrict && bankMinutes >= selectedMinutes
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                REGAIN_DURATION_OPTIONS.forEach { mins ->
                    val chosen = selectedMinutes == mins
                    val affordable = bankMinutes >= mins
                    Surface(
                        onClick = { selectedMinutes = mins },
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            chosen -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (chosen) MaterialTheme.colorScheme.primary else extended.softBlueCardBorder
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("regain_duration_${mins}m")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = "${mins}${strings.minutesShort}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = when {
                                    chosen -> MaterialTheme.colorScheme.primary
                                    affordable -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                }
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        onClaimPass(selectedPair.second, selectedPair.first, selectedMinutes)
                    },
                    enabled = canUnlock,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_regain_unlock_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.timeRegainUnlockButton,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact one-line status hint only when unavailable
            if (!canUnlock) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isLockedByFocusOrStrict) {
                        strings.timeRegainLockedInFocusHint
                    } else {
                        strings.timeRegainEarnFirstHint
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
