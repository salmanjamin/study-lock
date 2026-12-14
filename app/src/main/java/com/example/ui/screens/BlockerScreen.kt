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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.blocker.AppBlockingEvaluator
import com.example.data.local.BlockerRuleEntity
import com.example.data.local.BlockerRuleType
import com.example.data.local.BuiltInRuleKeys
import com.example.data.local.EducationalAppEntity
import com.example.data.local.EducationalWebsiteEntity
import com.example.system.InstalledAppInfo
import com.example.ui.StudyLockUiState
import com.example.ui.WebsiteAddResult
import com.example.ui.components.CleanWhiteCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoftBlueCard
import com.example.ui.components.StatusBadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalExtendedColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockerScreen(
    uiState: StudyLockUiState,
    onToggleRule: (Long, Boolean) -> Unit,
    onAddCustomApp: (String, String, (Boolean) -> Unit) -> Unit,
    onAddWebsite: (String, (WebsiteAddResult) -> Unit) -> Unit,
    onDeleteCustomRule: (Long) -> Unit,
    onToggleQuickApp: (String, String, Boolean) -> Unit,
    onAddEducationalApp: (String, String, (Boolean) -> Unit) -> Unit,
    onRemoveEducationalApp: (Long) -> Unit,
    onAddEducationalWebsite: (String, (WebsiteAddResult) -> Unit) -> Unit,
    onRemoveEducationalWebsite: (Long) -> Unit,
    onToggleLocalVpn: (Boolean) -> Unit,
    onRequestAccessibilityWithDisclosure: () -> Unit,
    onRequestUsageAccessWithDisclosure: () -> Unit,
    onPreviewBlockScreen: () -> Unit,
    onOpenAiEngine: () -> Unit,
    onOpenMyRestrictions: () -> Unit,
    onOpenContentProtection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val strictLocked = uiState.preferences.strictModeActive

    var showAddAppDialog by remember { mutableStateOf(false) }
    var showAddEducationalDialog by remember { mutableStateOf(false) }
    var showAddWebsiteDialog by remember { mutableStateOf(false) }
    var showAddEduWebsiteDialog by remember { mutableStateOf(false) }

    val shortFormRules = remember(uiState.blockerRules) {
        uiState.blockerRules.filter { it.ruleType == BlockerRuleType.SHORT_FORM }
    }
    val categoryRules = remember(uiState.blockerRules) {
        uiState.blockerRules.filter { it.ruleType == BlockerRuleType.APP_CATEGORY }
    }
    val adultRule = remember(uiState.blockerRules) {
        uiState.blockerRules.firstOrNull { it.ruleType == BlockerRuleType.ADULT_FILTER }
    }
    val customAppRules = remember(uiState.blockerRules) {
        uiState.blockerRules.filter { it.ruleType == BlockerRuleType.CUSTOM_APP }
    }
    val websiteRules = remember(uiState.blockerRules) {
        uiState.blockerRules.filter { it.ruleType == BlockerRuleType.WEBSITE }
    }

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
                        text = strings.blockerTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = strings.blockerSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // AI Custom Restriction Engine & My Restrictions Quick Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenAiEngine,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("blocker_open_ai_engine_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.aiOpenChatButton, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenMyRestrictions,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("blocker_open_my_restrictions_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Filled.ListAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "${strings.myRestrictionsTitle} (${uiState.customRestrictions.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Advanced Content Protection Quick Entry Card
            item {
                val cp = uiState.preferences.contentProtection
                val activeLimitsCount = listOf(
                    cp.safeBrowsingEnabled,
                    cp.dailyVideoLimitEnabled,
                    cp.continuousVideoLimitEnabled,
                    cp.socialMediaLimitEnabled
                ).count { it }

                SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Policy,
                                contentDescription = strings.contentProtectionTitle,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.contentProtectionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                StatusPill(
                                    label = "$activeLimitsCount ${strings.active}",
                                    tone = if (activeLimitsCount > 0) StatusBadgeTone.POSITIVE else StatusBadgeTone.NEUTRAL
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = strings.contentProtectionSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onOpenContentProtection,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("blocker_open_content_protection_button")
                    ) {
                        Icon(Icons.Filled.GppGood, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.openContentProtection)
                    }
                }
            }

            // App Blocking Engine Readiness Card (Accessibility + Usage Access + Preview)
            item {
                val a11yActive = uiState.systemProtection.isAccessibilityEnabled
                val usageGranted = uiState.systemProtection.isUsageAccessGranted

                SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = strings.blockingEngineStatusTitle,
                                    tint = if (a11yActive) extended.positive else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = strings.blockingEngineStatusTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            StatusPill(
                                label = if (a11yActive) strings.active else strings.notConfigured,
                                tone = if (a11yActive) StatusBadgeTone.POSITIVE else StatusBadgeTone.WARNING
                            )
                        }

                        Text(
                            text = if (a11yActive) strings.blockingEngineActiveDesc else strings.blockingEngineInactiveDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!a11yActive) {
                                Button(
                                    onClick = onRequestAccessibilityWithDisclosure,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("blocker_enable_accessibility_button")
                                ) {
                                    Icon(Icons.Filled.AccessibilityNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.enableAccessibilityButton, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (!usageGranted) {
                                OutlinedButton(
                                    onClick = onRequestUsageAccessWithDisclosure,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("blocker_grant_usage_button")
                                ) {
                                    Icon(Icons.Filled.QueryStats, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.enableUsageAccessButton, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            OutlinedButton(
                                onClick = onPreviewBlockScreen,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("blocker_preview_screen_button")
                            ) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.previewBlockScreen, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            if (strictLocked) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = extended.dangerContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = extended.danger,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.strictModeActiveBanner,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.danger
                            )
                        }
                    }
                }
            }

            // Short-Form Feeds Section
            item {
                SectionHeader(title = strings.shortFormSection)
                Spacer(modifier = Modifier.height(10.dp))
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    shortFormRules.forEachIndexed { index, rule ->
                        val (title, subtitle, icon) = builtInPresentation(rule.ruleKey, strings)
                        BlockerRuleToggleRow(
                            icon = icon,
                            title = title,
                            subtitle = subtitle,
                            checked = rule.isEnabled,
                            lockDisable = strictLocked && rule.isEnabled,
                            testTag = "blocker_toggle_${rule.ruleKey}",
                            onCheckedChange = { onToggleRule(rule.id, it) }
                        )
                        if (index < shortFormRules.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 10.dp),
                                color = extended.softBlueCardBorder
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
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
                                text = strings.reelsBestEffortNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Popular Distracting Apps Quick-Select (Instagram, Facebook, YouTube, Games, etc.)
            item {
                SectionHeader(title = strings.quickSelectAppsSection)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.quickSelectAppsDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppBlockingEvaluator.POPULAR_SELECTABLE_APPS.forEach { (appLabel, pkg) ->
                            val isSelected = customAppRules.any {
                                it.target.equals(pkg, ignoreCase = true) && it.isEnabled
                            }
                            FilterChip(
                                selected = isSelected,
                                enabled = !(strictLocked && isSelected),
                                onClick = { onToggleQuickApp(appLabel, pkg, !isSelected) },
                                label = { Text(appLabel, style = MaterialTheme.typography.labelMedium) },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("quick_app_chip_${pkg}")
                            )
                        }
                    }
                }
            }

            // App Categories Section
            item {
                SectionHeader(title = strings.categoriesSection)
                Spacer(modifier = Modifier.height(10.dp))
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    categoryRules.forEachIndexed { index, rule ->
                        val (title, subtitle, icon) = builtInPresentation(rule.ruleKey, strings)
                        BlockerRuleToggleRow(
                            icon = icon,
                            title = title,
                            subtitle = subtitle,
                            checked = rule.isEnabled,
                            lockDisable = strictLocked && rule.isEnabled,
                            testTag = "blocker_toggle_${rule.ruleKey}",
                            onCheckedChange = { onToggleRule(rule.id, it) }
                        )
                        if (index < categoryRules.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 10.dp),
                                color = extended.softBlueCardBorder
                            )
                        }
                    }
                }
            }

            // Adult Website Protection Section
            if (adultRule != null) {
                item {
                    SectionHeader(title = strings.adultProtectionSection)
                    Spacer(modifier = Modifier.height(10.dp))
                    SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                        BlockerRuleToggleRow(
                            icon = Icons.Filled.GppGood,
                            title = strings.adultWebsiteProtection,
                            subtitle = strings.adultWebsiteProtectionDesc,
                            checked = adultRule.isEnabled,
                            lockDisable = strictLocked && adultRule.isEnabled,
                            testTag = "blocker_toggle_adult_protection",
                            onCheckedChange = { onToggleRule(adultRule.id, it) }
                        )
                    }
                }
            }

            // Custom Applications Section
            item {
                SectionHeader(
                    title = strings.customAppsSection,
                    trailing = {
                        OutlinedButton(
                            onClick = { showAddAppDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("blocker_add_custom_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.addCustomApp, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    if (customAppRules.isEmpty()) {
                        Text(
                            text = strings.noCustomApps,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        customAppRules.forEachIndexed { index, rule ->
                            CustomRuleRow(
                                icon = Icons.Filled.Apps,
                                rule = rule,
                                strictLocked = strictLocked,
                                onToggle = { onToggleRule(rule.id, it) },
                                onDelete = { onDeleteCustomRule(rule.id) }
                            )
                            if (index < customAppRules.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = extended.softBlueCardBorder
                                )
                            }
                        }
                    }
                }
            }

            // Educational App Whitelist Section (Never Blocked)
            item {
                SectionHeader(
                    title = strings.educationalWhitelistSection,
                    trailing = {
                        OutlinedButton(
                            onClick = { showAddEducationalDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("blocker_add_educational_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.addEducationalApp, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.educationalWhitelistDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                    if (uiState.educationalWhitelist.isEmpty()) {
                        Text(
                            text = strings.noEducationalApps,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.educationalWhitelist.forEachIndexed { index, eduApp ->
                            EducationalAppRow(
                                app = eduApp,
                                strictLocked = strictLocked,
                                onRemove = { onRemoveEducationalApp(eduApp.id) }
                            )
                            if (index < uiState.educationalWhitelist.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    color = extended.softBlueCardBorder
                                )
                            }
                        }
                    }
                }
            }

            // Local VPN DNS Website Filter Control Card
            item {
                val vpnActive = uiState.systemProtection.isStudyLockVpnActive
                SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VpnKey,
                                    contentDescription = strings.localVpnCardTitle,
                                    tint = if (vpnActive) extended.positive else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = strings.localVpnCardTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            StatusPill(
                                label = if (vpnActive) strings.active else strings.notConfigured,
                                tone = if (vpnActive) StatusBadgeTone.POSITIVE else StatusBadgeTone.NEUTRAL
                            )
                        }
                        Text(
                            text = if (vpnActive) strings.localVpnActiveDesc else strings.localVpnInactiveDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (vpnActive) {
                            OutlinedButton(
                                onClick = { onToggleLocalVpn(false) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("blocker_stop_local_vpn_button")
                            ) {
                                Text(strings.stopLocalVpnButton)
                            }
                        } else {
                            Button(
                                onClick = { onToggleLocalVpn(true) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("blocker_start_local_vpn_button")
                            ) {
                                Text(strings.startLocalVpnButton)
                            }
                        }
                    }
                }
            }

            // Website Blacklist Section
            item {
                SectionHeader(
                    title = strings.websiteBlacklistSection,
                    trailing = {
                        OutlinedButton(
                            onClick = { showAddWebsiteDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("blocker_add_website_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.addWebsite, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    if (websiteRules.isEmpty()) {
                        Text(
                            text = strings.noWebsitesBlocked,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        websiteRules.forEachIndexed { index, rule ->
                            CustomRuleRow(
                                icon = Icons.Filled.Public,
                                rule = rule,
                                strictLocked = strictLocked,
                                onToggle = { onToggleRule(rule.id, it) },
                                onDelete = { onDeleteCustomRule(rule.id) }
                            )
                            if (index < websiteRules.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = extended.softBlueCardBorder
                                )
                            }
                        }
                    }
                }
            }

            // Educational Website Whitelist Section (Always Allowed by Local DNS Filter)
            item {
                SectionHeader(
                    title = strings.educationalWebsitesSection,
                    trailing = {
                        OutlinedButton(
                            onClick = { showAddEduWebsiteDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("blocker_add_edu_website_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.addEducationalWebsite, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.educationalWebsitesDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                    if (uiState.educationalWebsites.isEmpty()) {
                        Text(
                            text = strings.noEducationalWebsites,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.educationalWebsites.forEachIndexed { index, eduSite ->
                            EducationalWebsiteRow(
                                site = eduSite,
                                strictLocked = strictLocked,
                                onRemove = { onRemoveEducationalWebsite(eduSite.id) }
                            )
                            if (index < uiState.educationalWebsites.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    color = extended.softBlueCardBorder
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showAddAppDialog) {
        AddCustomAppDialog(
            title = strings.addCustomApp,
            installedApps = uiState.installedApps,
            onDismiss = { showAddAppDialog = false },
            onAdd = { name, pkg, onDone ->
                onAddCustomApp(name, pkg, onDone)
            }
        )
    }

    if (showAddEducationalDialog) {
        AddCustomAppDialog(
            title = strings.addEducationalApp,
            installedApps = uiState.installedApps,
            onDismiss = { showAddEducationalDialog = false },
            onAdd = { name, pkg, onDone ->
                onAddEducationalApp(name, pkg, onDone)
            }
        )
    }

    if (showAddWebsiteDialog) {
        AddWebsiteDialog(
            title = strings.addWebsite,
            onDismiss = { showAddWebsiteDialog = false },
            onAdd = onAddWebsite
        )
    }

    if (showAddEduWebsiteDialog) {
        AddWebsiteDialog(
            title = strings.addEducationalWebsite,
            onDismiss = { showAddEduWebsiteDialog = false },
            onAdd = onAddEducationalWebsite
        )
    }
}

@Composable
private fun EducationalWebsiteRow(
    site: EducationalWebsiteEntity,
    strictLocked: Boolean,
    onRemove: () -> Unit
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(extended.positiveContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Language,
                contentDescription = site.label,
                tint = extended.positive,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = site.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = site.domain,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!strictLocked) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("remove_edu_site_${site.id}")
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

@Composable
private fun EducationalAppRow(
    app: EducationalAppEntity,
    strictLocked: Boolean,
    onRemove: () -> Unit
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(extended.positiveContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.School,
                contentDescription = app.appName,
                tint = extended.positive,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.appName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!strictLocked) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("remove_edu_app_${app.id}")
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

@Composable
private fun BlockerRuleToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    lockDisable: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            enabled = !lockDisable,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun CustomRuleRow(
    icon: ImageVector,
    rule: BlockerRuleEntity,
    strictLocked: Boolean,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = rule.label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rule.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = rule.target,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = rule.isEnabled,
            enabled = !(strictLocked && rule.isEnabled),
            onCheckedChange = onToggle
        )
        if (!strictLocked) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_rule_${rule.id}")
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

@Composable
private fun AddCustomAppDialog(
    title: String,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onAdd: (String, String, (Boolean) -> Unit) -> Unit
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    var pickFromInstalled by remember { mutableStateOf(installedApps.isNotEmpty()) }
    var searchQuery by remember { mutableStateOf("") }
    var manualName by remember { mutableStateOf("") }
    var manualPkg by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val filteredApps = remember(installedApps, searchQuery) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.appName.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModeChip(
                        label = strings.pickInstalledApp,
                        selected = pickFromInstalled,
                        onClick = { pickFromInstalled = true; errorMsg = null },
                        modifier = Modifier.weight(1f)
                    )
                    ModeChip(
                        label = strings.manualAppEntry,
                        selected = !pickFromInstalled,
                        onClick = { pickFromInstalled = false; errorMsg = null },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (pickFromInstalled) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null)
                        },
                        placeholder = { Text(strings.searchAppsHint) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = extended.softBlueCard,
                                border = BorderStroke(1.dp, extended.softBlueCardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAdd(app.appName, app.packageName) { ok ->
                                            if (ok) onDismiss()
                                            else errorMsg = strings.duplicateRuleError
                                        }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = manualName,
                        onValueChange = { manualName = it; errorMsg = null },
                        singleLine = true,
                        label = { Text(strings.appNameHint) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_app_name_input")
                    )
                    OutlinedTextField(
                        value = manualPkg,
                        onValueChange = { manualPkg = it; errorMsg = null },
                        singleLine = true,
                        label = { Text(strings.packageNameHint) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_app_package_input")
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
            if (!pickFromInstalled) {
                Button(
                    onClick = {
                        onAdd(manualName, manualPkg) { ok ->
                            if (ok) onDismiss()
                            else errorMsg = strings.duplicateRuleError
                        }
                    },
                    enabled = manualName.isNotBlank() && manualPkg.isNotBlank(),
                    modifier = Modifier.testTag("confirm_add_custom_app_button")
                ) {
                    Text(strings.add)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun AddWebsiteDialog(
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("website_domain_input")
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
                enabled = domain.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_website_button")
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
private fun ModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun builtInPresentation(
    ruleKey: String,
    strings: AppStrings
): Triple<String, String, ImageVector> = when (ruleKey) {
    BuiltInRuleKeys.INSTAGRAM_REELS -> Triple(
        strings.instagramReels,
        strings.instagramReelsDesc,
        Icons.Filled.OndemandVideo
    )
    BuiltInRuleKeys.FACEBOOK_REELS -> Triple(
        strings.facebookReels,
        strings.facebookReelsDesc,
        Icons.Filled.VideoLibrary
    )
    BuiltInRuleKeys.YOUTUBE_SHORTS -> Triple(
        strings.youtubeShorts,
        strings.youtubeShortsDesc,
        Icons.Filled.PlayCircleOutline
    )
    BuiltInRuleKeys.SOCIAL_MEDIA_APPS -> Triple(
        strings.socialMediaApps,
        strings.socialMediaAppsDesc,
        Icons.Filled.Share
    )
    BuiltInRuleKeys.GAMES -> Triple(
        strings.gamesCategory,
        strings.gamesCategoryDesc,
        Icons.Filled.SportsEsports
    )
    else -> Triple(
        strings.adultWebsiteProtection,
        strings.adultWebsiteProtectionDesc,
        Icons.Filled.GppGood
    )
}
