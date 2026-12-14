package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BlockerRuleType
import com.example.data.preferences.ContentProtectionSettings
import com.example.system.InstalledAppInfo
import com.example.ui.StudyLockUiState
import com.example.ui.WebsiteAddResult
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
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentProtectionScreen(
    uiState: StudyLockUiState,
    onNavigateBack: () -> Unit,
    onUpdateContentSettings: (ContentProtectionSettings) -> Unit,
    onToggleAdultFilter: (Long, Boolean) -> Unit,
    onToggleLocalVpn: (Boolean) -> Unit,
    onAddBlacklistWebsite: (String, (WebsiteAddResult) -> Unit) -> Unit,
    onDeleteBlacklistRule: (Long) -> Unit,
    onAddEducationalWebsite: (String, (WebsiteAddResult) -> Unit) -> Unit,
    onRemoveEducationalWebsite: (Long) -> Unit,
    onAddEducationalApp: (String, String, (Boolean) -> Unit) -> Unit,
    onRemoveEducationalApp: (Long) -> Unit,
    onRequestNotificationsPermission: () -> Unit,
    onSendTestWarning: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val cp = uiState.preferences.contentProtection
    val stats = uiState.contentUsageStats
    val strictLocked = uiState.preferences.strictModeActive
    val vpnActive = uiState.systemProtection.isStudyLockVpnActive
    val adultRule = remember(uiState.blockerRules) {
        uiState.blockerRules.firstOrNull { it.ruleType == BlockerRuleType.ADULT_FILTER }
    }
    val blacklistedSites = remember(uiState.blockerRules) {
        uiState.blockerRules.filter { it.ruleType == BlockerRuleType.WEBSITE }
    }

    var showAddBlacklistDialog by remember { mutableStateOf(false) }
    var showAddWhitelistSiteDialog by remember { mutableStateOf(false) }
    var showAddEduAppDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("content_protection_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.cancel
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.contentProtectionTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.contentProtectionSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Privacy & Zero-History Guarantee Card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(extended.navyHeroStart, extended.navyHeroEnd)
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = strings.contentPrivacyGuaranteeTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = strings.contentPrivacyGuaranteeBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.86f)
                                )
                            }
                        }
                    }
                }

                // Local Privacy-Friendly Usage Statistics
                item {
                    SectionHeader(title = strings.localContentStatsSection)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.localContentStatsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricStatCard(
                                icon = Icons.Filled.OndemandVideo,
                                label = strings.todayVideoTimeLabel,
                                value = formatDuration(stats.todayVideoMinutes, strings.hoursShort, strings.minutesShort),
                                subtitle = if (cp.dailyVideoLimitEnabled) "/ ${cp.dailyVideoLimitMinutes}${strings.minutesShort}" else null,
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatCard(
                                icon = Icons.Filled.Share,
                                label = strings.todaySocialTimeLabel,
                                value = formatDuration(stats.todaySocialMinutes, strings.hoursShort, strings.minutesShort),
                                subtitle = if (cp.socialMediaLimitEnabled) "/ ${cp.socialMediaLimitMinutes}${strings.minutesShort}" else null,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricStatCard(
                                icon = Icons.Filled.GppGood,
                                label = strings.safeBrowsingAdultBlocksLabel,
                                value = (stats.blockedAdultCount + stats.blockedSafeBrowsingCount + stats.blockedWebsiteCount).toString(),
                                accentColor = extended.positive,
                                modifier = Modifier.weight(1f)
                            )
                            MetricStatCard(
                                icon = Icons.Filled.Timer,
                                label = strings.limitBlocksLabel,
                                value = (stats.blockedVideoLimitCount + stats.blockedSocialLimitCount).toString(),
                                accentColor = extended.warning,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Web & Safe Browsing Protection (Optional Local VPN DNS)
                item {
                    SectionHeader(title = strings.webSafeBrowsingSection)
                    Spacer(modifier = Modifier.height(10.dp))
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        // Optional Local VPN DNS Filter Toggle Card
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
                                ContentIconBadge(Icons.Filled.VpnKey)
                                Column {
                                    Text(
                                        text = strings.localVpnCardTitle,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (vpnActive) strings.localVpnActiveDesc else strings.localVpnInactiveDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                label = if (vpnActive) strings.active else strings.notConfigured,
                                tone = if (vpnActive) StatusBadgeTone.POSITIVE else StatusBadgeTone.NEUTRAL
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        if (vpnActive) {
                            OutlinedButton(
                                onClick = { onToggleLocalVpn(false) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("cp_stop_local_vpn_button")
                            ) {
                                Text(strings.stopLocalVpnButton)
                            }
                        } else {
                            Button(
                                onClick = { onToggleLocalVpn(true) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("cp_start_local_vpn_button")
                            ) {
                                Text(strings.startLocalVpnButton)
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = extended.softBlueCardBorder
                        )

                        // Adult Website Filtering
                        if (adultRule != null) {
                            ContentToggleRow(
                                icon = Icons.Filled.Shield,
                                title = strings.adultWebsiteProtection,
                                subtitle = strings.adultWebsiteProtectionDesc,
                                checked = adultRule.isEnabled,
                                enabled = !(strictLocked && adultRule.isEnabled),
                                testTag = "cp_adult_filter_switch",
                                onCheckedChange = { onToggleAdultFilter(adultRule.id, it) }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 14.dp),
                                color = extended.softBlueCardBorder
                            )
                        }

                        // Safe Browsing Protection
                        ContentToggleRow(
                            icon = Icons.Filled.Policy,
                            title = strings.safeBrowsingLabel,
                            subtitle = strings.safeBrowsingDesc,
                            checked = cp.safeBrowsingEnabled,
                            enabled = !(strictLocked && cp.safeBrowsingEnabled),
                            testTag = "cp_safe_browsing_switch",
                            onCheckedChange = { onUpdateContentSettings(cp.copy(safeBrowsingEnabled = it)) }
                        )
                    }
                }

                // Video & Social Media Limits + Warning Notifications
                item {
                    SectionHeader(title = strings.videoSocialLimitsSection)
                    Spacer(modifier = Modifier.height(10.dp))
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        // Daily Video Limit
                        LimitSliderControl(
                            icon = Icons.Filled.OndemandVideo,
                            title = strings.dailyVideoLimitLabel,
                            subtitle = strings.dailyVideoLimitDesc,
                            enabled = cp.dailyVideoLimitEnabled,
                            lockDisable = strictLocked && cp.dailyVideoLimitEnabled,
                            limitMinutes = cp.dailyVideoLimitMinutes,
                            usedMinutes = stats.todayVideoMinutes,
                            valueRange = 15f..180f,
                            stepMinutes = 5,
                            unitSuffix = strings.minutesShort,
                            switchTag = "cp_daily_video_switch",
                            sliderTag = "cp_daily_video_slider",
                            onToggle = { onUpdateContentSettings(cp.copy(dailyVideoLimitEnabled = it)) },
                            onLimitChange = { onUpdateContentSettings(cp.copy(dailyVideoLimitMinutes = it)) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = extended.softBlueCardBorder
                        )

                        // Continuous Video Watching Limit
                        LimitSliderControl(
                            icon = Icons.Filled.Timer,
                            title = strings.continuousVideoLimitLabel,
                            subtitle = strings.continuousVideoLimitDesc,
                            enabled = cp.continuousVideoLimitEnabled,
                            lockDisable = strictLocked && cp.continuousVideoLimitEnabled,
                            limitMinutes = cp.continuousVideoLimitMinutes,
                            usedMinutes = stats.continuousVideoMinutes,
                            valueRange = 10f..90f,
                            stepMinutes = 5,
                            unitSuffix = strings.minutesShort,
                            switchTag = "cp_continuous_video_switch",
                            sliderTag = "cp_continuous_video_slider",
                            onToggle = { onUpdateContentSettings(cp.copy(continuousVideoLimitEnabled = it)) },
                            onLimitChange = { onUpdateContentSettings(cp.copy(continuousVideoLimitMinutes = it)) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = extended.softBlueCardBorder
                        )

                        // Social Media Usage Limit
                        LimitSliderControl(
                            icon = Icons.Filled.Share,
                            title = strings.socialMediaLimitLabel,
                            subtitle = strings.socialMediaLimitDesc,
                            enabled = cp.socialMediaLimitEnabled,
                            lockDisable = strictLocked && cp.socialMediaLimitEnabled,
                            limitMinutes = cp.socialMediaLimitMinutes,
                            usedMinutes = stats.todaySocialMinutes,
                            valueRange = 15f..180f,
                            stepMinutes = 5,
                            unitSuffix = strings.minutesShort,
                            switchTag = "cp_social_limit_switch",
                            sliderTag = "cp_social_limit_slider",
                            onToggle = { onUpdateContentSettings(cp.copy(socialMediaLimitEnabled = it)) },
                            onLimitChange = { onUpdateContentSettings(cp.copy(socialMediaLimitMinutes = it)) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = extended.softBlueCardBorder
                        )

                        // Video Time Warning Notifications
                        ContentToggleRow(
                            icon = Icons.Filled.NotificationsActive,
                            title = strings.videoWarningsLabel,
                            subtitle = strings.videoWarningsDesc,
                            checked = cp.videoTimeWarningsEnabled,
                            enabled = true,
                            testTag = "cp_video_warnings_switch",
                            onCheckedChange = { onUpdateContentSettings(cp.copy(videoTimeWarningsEnabled = it)) }
                        )

                        if (cp.videoTimeWarningsEnabled) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = strings.warningThresholdLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(70, 80, 90).forEach { pct ->
                                    FilterChip(
                                        selected = cp.videoWarningThresholdPercent == pct,
                                        onClick = {
                                            onUpdateContentSettings(cp.copy(videoWarningThresholdPercent = pct))
                                        },
                                        label = { Text("$pct%") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("cp_warning_pct_$pct")
                                    )
                                }
                                if (!uiState.systemProtection.isNotificationsGranted) {
                                    OutlinedButton(
                                        onClick = onRequestNotificationsPermission,
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("cp_enable_notif_button")
                                    ) {
                                        Text(strings.enableNotificationsButton, style = MaterialTheme.typography.labelMedium)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = onSendTestWarning,
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("cp_test_warning_button")
                                    ) {
                                        Text(strings.testWarningButton, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        // Honest Video Inspection Disclosure
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extended.softBlueCard,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.contentVideoHonestyNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Educational Content Exceptions (Apps + Website Whitelist)
                item {
                    SectionHeader(title = strings.educationalExceptionsSection)
                    Spacer(modifier = Modifier.height(10.dp))
                    SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                        ContentToggleRow(
                            icon = Icons.Filled.School,
                            title = strings.educationalExceptionsToggleLabel,
                            subtitle = strings.educationalExceptionsToggleDesc,
                            checked = cp.educationalExceptionsEnabled,
                            enabled = true,
                            testTag = "cp_edu_exceptions_switch",
                            onCheckedChange = { onUpdateContentSettings(cp.copy(educationalExceptionsEnabled = it)) }
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showAddEduAppDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cp_add_edu_app_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.addEducationalApp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { showAddWhitelistSiteDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cp_add_whitelist_site_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.addWhitelistWebsite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        if (uiState.educationalWhitelist.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "${strings.educationalWhitelistSection} (${uiState.educationalWhitelist.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            uiState.educationalWhitelist.take(6).forEach { eduApp ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = eduApp.appName,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!strictLocked) {
                                        IconButton(
                                            onClick = { onRemoveEducationalApp(eduApp.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = strings.delete,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (uiState.educationalWebsites.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "${strings.websiteWhitelistSection} (${uiState.educationalWebsites.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            uiState.educationalWebsites.take(8).forEach { site ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = site.domain,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!strictLocked) {
                                        IconButton(
                                            onClick = { onRemoveEducationalWebsite(site.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = strings.delete,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Custom Website Blacklist Quick Management
                item {
                    SectionHeader(
                        title = strings.websiteBlacklistSection,
                        trailing = {
                            OutlinedButton(
                                onClick = { showAddBlacklistDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("cp_add_blacklist_site_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.addWebsite, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        if (blacklistedSites.isEmpty()) {
                            Text(
                                text = strings.noWebsitesBlocked,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            blacklistedSites.forEachIndexed { idx, siteRule ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Public,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = siteRule.target,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!strictLocked) {
                                        IconButton(onClick = { onDeleteBlacklistRule(siteRule.id) }) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = strings.delete
                                            )
                                        }
                                    }
                                }
                                if (idx < blacklistedSites.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        color = extended.softBlueCardBorder
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showAddBlacklistDialog) {
        SimpleDomainDialog(
            title = strings.addWebsite,
            onDismiss = { showAddBlacklistDialog = false },
            onAdd = onAddBlacklistWebsite
        )
    }

    if (showAddWhitelistSiteDialog) {
        SimpleDomainDialog(
            title = strings.addWhitelistWebsite,
            onDismiss = { showAddWhitelistSiteDialog = false },
            onAdd = onAddEducationalWebsite
        )
    }

    if (showAddEduAppDialog) {
        SimpleAppPickerDialog(
            title = strings.addEducationalApp,
            installedApps = uiState.installedApps,
            onDismiss = { showAddEduAppDialog = false },
            onAdd = onAddEducationalApp
        )
    }
}

@Composable
private fun ContentToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ContentIconBadge(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun LimitSliderControl(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    lockDisable: Boolean,
    limitMinutes: Int,
    usedMinutes: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    stepMinutes: Int,
    unitSuffix: String,
    switchTag: String,
    sliderTag: String,
    onToggle: (Boolean) -> Unit,
    onLimitChange: (Int) -> Unit
) {
    val extended = LocalExtendedColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ContentToggleRow(
            icon = icon,
            title = title,
            subtitle = subtitle,
            checked = enabled,
            enabled = !lockDisable,
            testTag = switchTag,
            onCheckedChange = onToggle
        )
        if (enabled) {
            val progress = (usedMinutes.toFloat() / limitMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${usedMinutes}$unitSuffix / ${limitMinutes}$unitSuffix",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = if (progress >= 0.8f) extended.warning else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${(progress * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = if (progress >= 1f) extended.danger else MaterialTheme.colorScheme.primary,
                trackColor = extended.softBlueCard,
                strokeCap = StrokeCap.Round
            )
            Slider(
                value = limitMinutes.toFloat().coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = { raw ->
                    val snapped = ((raw / stepMinutes).roundToInt() * stepMinutes)
                        .coerceIn(valueRange.start.toInt(), valueRange.endInclusive.toInt())
                    onLimitChange(snapped)
                },
                enabled = !lockDisable,
                valueRange = valueRange,
                modifier = Modifier.testTag(sliderTag)
            )
        }
    }
}

@Composable
private fun ContentIconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun SimpleDomainDialog(
    title: String,
    onDismiss: () -> Unit,
    onAdd: (String, (WebsiteAddResult) -> Unit) -> Unit
) {
    val strings = LocalAppStrings.current
    var domain by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it; errorMsg = null },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null) },
                    label = { Text(strings.websiteDomainHint) },
                    modifier = Modifier.fillMaxWidth()
                )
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
                    onAdd(domain) { res ->
                        when (res) {
                            WebsiteAddResult.Added -> onDismiss()
                            WebsiteAddResult.Invalid -> errorMsg = strings.invalidDomainError
                            WebsiteAddResult.Duplicate -> errorMsg = strings.duplicateRuleError
                        }
                    }
                },
                enabled = domain.isNotBlank()
            ) {
                Text(strings.add)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun SimpleAppPickerDialog(
    title: String,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onAdd: (String, String, (Boolean) -> Unit) -> Unit
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    var search by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val filtered = remember(installedApps, search) {
        if (search.isBlank()) installedApps
        else installedApps.filter {
            it.appName.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text(strings.searchAppsHint) },
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extended.softBlueCard,
                            border = BorderStroke(1.dp, extended.softBlueCardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAdd(app.appName, app.packageName) { ok ->
                                        if (ok) onDismiss() else errorMsg = strings.duplicateRuleError
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(app.appName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
