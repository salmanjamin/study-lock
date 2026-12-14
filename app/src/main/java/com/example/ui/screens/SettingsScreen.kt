package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiApiConnectionStatus
import com.example.data.preferences.AppLanguage
import com.example.ui.StudyLockUiState
import com.example.ui.components.CleanWhiteCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoftBlueCard
import com.example.ui.components.StatusBadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors

@Composable
fun SettingsScreen(
    uiState: StudyLockUiState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSaveAndTestAiKey: (String, (AiApiConnectionStatus, String) -> Unit) -> Unit,
    onTestSavedAiKey: ((AiApiConnectionStatus, String) -> Unit) -> Unit,
    onRemoveAiKey: () -> Unit,
    onOpenMyAiConfig: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    onTogglePinProtection: () -> Unit,
    onToggleStrictMode: (Boolean) -> Unit,
    onToggleUninstallRestriction: (Boolean) -> Unit,
    onToggleUninstallOsLock: (Boolean) -> Unit,
    onOpenSecurityDashboard: () -> Unit,
    onOpenEmergencyRecovery: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onToggleLocalVpn: (Boolean) -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val prefs = uiState.preferences
    val sys = uiState.systemProtection
    val aiConfig = uiState.personalAiConfig
    val isTestingAi = uiState.isTestingAiKey

    var aiKeyInput by remember { mutableStateOf("") }
    var showRawAiKey by remember { mutableStateOf(false) }
    var isEditingAiKey by remember(aiConfig.isKeyConfigured) { mutableStateOf(!aiConfig.isKeyConfigured) }
    var showRemoveAiKeyConfirm by remember { mutableStateOf(false) }
    val (aiStatusLabel, aiStatusTone) = aiStatusPresentation(aiConfig.connectionStatus, strings)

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
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = strings.settingsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Language & Appearance Section
            item {
                SectionHeader(title = strings.appearanceLanguageSection)
                Spacer(modifier = Modifier.height(10.dp))
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    // Bilingual selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadge(Icons.Filled.Translate)
                        Text(
                            text = strings.languageLabel,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LanguageOptionCard(
                            title = "English",
                            subtitle = "Default",
                            selected = prefs.language == AppLanguage.EN,
                            onClick = { onSelectLanguage(AppLanguage.EN) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_lang_en")
                        )
                        LanguageOptionCard(
                            title = "বাংলা",
                            subtitle = "Bengali Unicode",
                            selected = prefs.language == AppLanguage.BN,
                            onClick = { onSelectLanguage(AppLanguage.BN) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_lang_bn")
                        )
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = extended.softBlueCardBorder
                    )

                    SettingsToggleRow(
                        icon = Icons.Filled.DarkMode,
                        title = strings.darkModeLabel,
                        subtitle = strings.darkModeDesc,
                        checked = prefs.darkMode,
                        testTag = "settings_dark_mode_switch",
                        onCheckedChange = onToggleDarkMode
                    )
                }
            }

            // Personal AI Assistant (BYOK Gemini API Key Management)
            item {
                SectionHeader(title = strings.aiAssistantSectionTitle)
                Spacer(modifier = Modifier.height(10.dp))
                CleanWhiteCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_ai_assistant_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadge(Icons.Filled.AutoAwesome)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.aiAssistantSectionTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.aiAssistantSettingsDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            label = if (isTestingAi) strings.aiTestingConnection else aiStatusLabel,
                            tone = if (isTestingAi) StatusBadgeTone.NEUTRAL else aiStatusTone,
                            modifier = Modifier.testTag("settings_ai_status_pill")
                        )
                    }

                    if (!aiConfig.isKeyConfigured) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extended.softBlueCard,
                            border = BorderStroke(1.dp, extended.softBlueCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.aiNoKeySetupMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (aiConfig.statusDetail.isNotBlank() && aiConfig.connectionStatus != AiApiConnectionStatus.CONNECTED) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = aiConfig.statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.danger
                        )
                    }

                    if (aiConfig.isKeyConfigured) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extended.softBlueCard,
                            border = BorderStroke(1.dp, extended.softBlueCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = strings.aiMaskedKeyLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = aiConfig.maskedKey,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("settings_ai_masked_key")
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = extended.positive,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = strings.aiKeystoreBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extended.positive
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onTestSavedAiKey { status, _ ->
                                        onShowSnackbar(aiStatusPresentation(status, strings).first)
                                    }
                                },
                                enabled = !isTestingAi,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_ai_test_button")
                            ) {
                                if (isTestingAi) {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = strings.aiTestConnectionButton,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { isEditingAiKey = !isEditingAiKey },
                                enabled = !isTestingAi,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_ai_change_button")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = strings.aiChangeKeyButton,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (isEditingAiKey || !aiConfig.isKeyConfigured) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = aiKeyInput,
                            onValueChange = { aiKeyInput = it },
                            label = { Text(strings.aiKeyInputLabel) },
                            placeholder = { Text(strings.aiKeyInputPlaceholder) },
                            singleLine = true,
                            visualTransformation = if (showRawAiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showRawAiKey = !showRawAiKey }) {
                                    Icon(
                                        imageVector = if (showRawAiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = strings.aiKeyInputLabel
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_ai_key_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                val candidate = aiKeyInput.trim()
                                onSaveAndTestAiKey(candidate) { status, _ ->
                                    onShowSnackbar(aiStatusPresentation(status, strings).first)
                                    if (status == AiApiConnectionStatus.CONNECTED) {
                                        aiKeyInput = ""
                                        isEditingAiKey = false
                                    }
                                }
                            },
                            enabled = !isTestingAi && aiKeyInput.trim().length >= 20,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_ai_save_button")
                        ) {
                            if (isTestingAi) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.aiTestingConnection)
                            } else {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.aiSaveKeyButton)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onOpenMyAiConfig,
                            modifier = Modifier.testTag("settings_ai_setup_guide_button")
                        ) {
                            Text(strings.aiOpenFullSetupGuide, style = MaterialTheme.typography.labelMedium)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (aiConfig.isKeyConfigured) {
                                TextButton(
                                    onClick = { showRemoveAiKeyConfirm = true },
                                    enabled = !isTestingAi,
                                    colors = ButtonDefaults.textButtonColors(contentColor = extended.danger),
                                    modifier = Modifier.testTag("settings_ai_delete_button")
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.delete, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (aiConfig.isAiUnlocked) {
                                Button(
                                    onClick = onOpenAiAssistant,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("settings_open_ai_chat_button")
                                ) {
                                    Text(strings.aiOpenChatFromSettings, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Security & Strict Mode Section
            item {
                SectionHeader(title = strings.securityProtectionSection)
                Spacer(modifier = Modifier.height(10.dp))
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    SettingsToggleRow(
                        icon = Icons.Filled.Password,
                        title = strings.pinProtectionLabel,
                        subtitle = when {
                            prefs.isPinEnabled && prefs.isPinKeystoreProtected -> strings.keystorePinActiveDesc
                            prefs.isPinEnabled -> strings.pinProtectionEnabledDesc
                            else -> strings.pinProtectionDisabledDesc
                        },
                        checked = prefs.isPinEnabled,
                        testTag = "settings_pin_switch",
                        onCheckedChange = { onTogglePinProtection() }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = extended.softBlueCardBorder
                    )

                    SettingsToggleRow(
                        icon = Icons.Filled.Lock,
                        title = strings.strictModeLabel,
                        subtitle = strings.strictModeDesc,
                        checked = prefs.strictModeActive,
                        testTag = "settings_strict_mode_switch",
                        onCheckedChange = onToggleStrictMode
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = extended.softBlueCardBorder
                    )

                    SettingsToggleRow(
                        icon = Icons.Filled.AdminPanelSettings,
                        title = strings.uninstallGuardToggleLabel,
                        subtitle = strings.uninstallGuardToggleDesc,
                        checked = prefs.uninstallRestrictionEnabled,
                        testTag = "settings_uninstall_guard_switch",
                        onCheckedChange = onToggleUninstallRestriction
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 12.dp),
                        color = extended.softBlueCardBorder
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadge(Icons.Filled.Key)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.emergencyRecoveryLabel,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = strings.emergencyRecoveryDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenEmergencyRecovery,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("settings_emergency_recovery_button")
                        ) {
                            Text(strings.openEmergencyRecoveryScreen, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Personal Android Security System (Zero Device Owner)
            item {
                SectionHeader(title = strings.systemStatusSection)
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Alternative Security Dashboard Card
                    SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                        SystemStatusRow(
                            icon = Icons.Filled.Security,
                            title = strings.personalSecurityTitle,
                            description = strings.personalSecurityDesc,
                            badgeLabel = if (uiState.tamperAlerts.hasAnyAlert) strings.tamperAlertBannerTitle else strings.active,
                            badgeTone = if (uiState.tamperAlerts.hasAnyAlert) StatusBadgeTone.WARNING else StatusBadgeTone.POSITIVE
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, extended.softBlueCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.noDeviceOwnerBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onOpenSecurityDashboard,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_open_security_dashboard_button")
                        ) {
                            Text(strings.openSecurityDashboard)
                        }
                    }

                    // Accessibility, Usage Access, Local VPN DNS Statuses
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        SystemStatusActionItem(
                            icon = Icons.Filled.AccessibilityNew,
                            title = strings.accessibilityStatus,
                            description = if (sys.isAccessibilityEnabled) {
                                strings.accessibilityEnabledDesc
                            } else strings.accessibilityNotEnabledDesc,
                            badgeLabel = if (sys.isAccessibilityEnabled) strings.active else strings.notConfigured,
                            badgeTone = if (sys.isAccessibilityEnabled) StatusBadgeTone.POSITIVE else StatusBadgeTone.WARNING,
                            actionLabel = strings.openSettings,
                            actionTag = "settings_open_accessibility",
                            onAction = onOpenAccessibilitySettings
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = extended.softBlueCardBorder
                        )

                        SystemStatusActionItem(
                            icon = Icons.Filled.QueryStats,
                            title = strings.usageAccessStatus,
                            description = if (sys.isUsageAccessGranted) {
                                strings.usageAccessGrantedDesc
                            } else strings.usageAccessDeniedDesc,
                            badgeLabel = if (sys.isUsageAccessGranted) strings.granted else strings.notGranted,
                            badgeTone = if (sys.isUsageAccessGranted) StatusBadgeTone.POSITIVE else StatusBadgeTone.WARNING,
                            actionLabel = strings.openSettings,
                            actionTag = "settings_open_usage_access",
                            onAction = onOpenUsageAccessSettings
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = extended.softBlueCardBorder
                        )

                        SystemStatusActionItem(
                            icon = Icons.Filled.VpnKey,
                            title = strings.vpnProtectionStatus,
                            description = if (sys.isStudyLockVpnActive) {
                                strings.vpnActiveDesc
                            } else strings.vpnNotActiveDesc,
                            badgeLabel = if (sys.isStudyLockVpnActive) strings.active else strings.notConfigured,
                            badgeTone = if (sys.isStudyLockVpnActive) StatusBadgeTone.POSITIVE else StatusBadgeTone.NEUTRAL,
                            actionLabel = if (sys.isStudyLockVpnActive) strings.stopLocalVpnButton else strings.startLocalVpnButton,
                            actionTag = "settings_toggle_local_vpn",
                            onAction = { onToggleLocalVpn(!sys.isStudyLockVpnActive) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = extended.softBlueCardBorder
                        )

                        SystemStatusActionItem(
                            icon = Icons.Filled.AdminPanelSettings,
                            title = strings.uninstallOsLockTitle,
                            description = if (sys.isUninstallAdminActive) {
                                strings.uninstallOsLockActiveDesc
                            } else strings.uninstallOsLockInactiveDesc,
                            badgeLabel = if (sys.isUninstallAdminActive) strings.active else strings.inactive,
                            badgeTone = if (sys.isUninstallAdminActive) StatusBadgeTone.POSITIVE else StatusBadgeTone.WARNING,
                            actionLabel = if (sys.isUninstallAdminActive) {
                                strings.disableUninstallOsLockButton
                            } else strings.enableUninstallOsLockButton,
                            actionTag = "settings_toggle_uninstall_os_lock",
                            onAction = { onToggleUninstallOsLock(!sys.isUninstallAdminActive) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = extended.softBlueCardBorder
                        )

                        SystemStatusActionItem(
                            icon = Icons.Filled.BatterySaver,
                            title = strings.batteryOptimizationStatus,
                            description = if (sys.isBatteryOptimizationIgnored) {
                                strings.batteryUnrestrictedDesc
                            } else strings.batteryOptimizedDesc,
                            badgeLabel = if (sys.isBatteryOptimizationIgnored) {
                                strings.batteryUnrestrictedLabel
                            } else strings.batteryOptimizedLabel,
                            badgeTone = if (sys.isBatteryOptimizationIgnored) StatusBadgeTone.POSITIVE else StatusBadgeTone.WARNING,
                            actionLabel = strings.openAppBatterySettings,
                            actionTag = "settings_open_battery_optimization",
                            onAction = onOpenBatteryOptimizationSettings
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showRemoveAiKeyConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveAiKeyConfirm = false },
            title = { Text(strings.aiRemoveKeyConfirmTitle) },
            text = { Text(strings.aiRemoveKeyConfirmDesc) },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveAiKeyConfirm = false
                        aiKeyInput = ""
                        isEditingAiKey = true
                        onRemoveAiKey()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extended.danger),
                    modifier = Modifier.testTag("settings_ai_delete_confirm_button")
                ) {
                    Text(strings.aiRemoveKeyButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveAiKeyConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun LanguageOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalExtendedColors.current
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else extended.softBlueCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extended.softBlueCardBorder
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(icon)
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
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SystemStatusRow(
    icon: ImageVector,
    title: String,
    description: String,
    badgeLabel: String,
    badgeTone: StatusBadgeTone
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconBadge(icon)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(label = badgeLabel, tone = badgeTone)
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SystemStatusActionItem(
    icon: ImageVector,
    title: String,
    description: String,
    badgeLabel: String,
    badgeTone: StatusBadgeTone,
    actionLabel: String,
    actionTag: String,
    onAction: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SystemStatusRow(
            icon = icon,
            title = title,
            description = description,
            badgeLabel = badgeLabel,
            badgeTone = badgeTone
        )
        OutlinedButton(
            onClick = onAction,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier
                .padding(start = 52.dp)
                .testTag(actionTag)
        ) {
            Text(actionLabel, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun IconBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}
