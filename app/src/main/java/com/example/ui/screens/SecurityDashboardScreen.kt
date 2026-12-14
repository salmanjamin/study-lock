package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SecurityEventSeverity
import com.example.security.TamperProtectionManager
import com.example.ui.StudyLockUiState
import com.example.ui.components.CleanWhiteCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SoftBlueCard
import com.example.ui.components.StatusBadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityDashboardScreen(
    uiState: StudyLockUiState,
    onNavigateBack: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onToggleLocalVpn: (Boolean) -> Unit,
    onRequestNotificationsPermission: () -> Unit,
    onOpenAppBatterySettings: () -> Unit,
    onOpenEmergencyRecovery: () -> Unit,
    onToggleUninstallRestriction: (Boolean) -> Unit,
    onToggleUninstallOsLock: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val sys = uiState.systemProtection
    val prefs = uiState.preferences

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
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("security_dashboard_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.cancel
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.securityDashboardTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.securityDashboardSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = extended.softBlueCardBorder)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Alternative Security Header
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(extended.navyHeroStart, extended.navyHeroEnd)
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = strings.personalSecurityTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = strings.personalSecurityDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = strings.noDeviceOwnerBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Tamper Protection Alert Banner (if any previously active protection is now off)
                if (uiState.tamperAlerts.hasAnyAlert) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = extended.dangerContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("security_tamper_alert_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = extended.danger,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = strings.tamperAlertBannerTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = extended.danger
                                    )
                                    Text(
                                        text = strings.tamperAlertBannerBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extended.danger
                                    )
                                }
                            }
                        }
                    }
                }

                // Strict Focus Status Card
                item {
                    SectionHeader(title = strings.strictFocusStatusTitle)
                    Spacer(modifier = Modifier.height(10.dp))
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = if (prefs.strictModeActive || uiState.timer.isRunning) {
                                            strings.protectionStrictActive
                                        } else {
                                            strings.inactive
                                        },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                StatusPill(
                                    label = if (prefs.isPinEnabled) {
                                        if (prefs.isPinKeystoreProtected) "Keystore PIN" else "PIN Active"
                                    } else strings.notConfigured,
                                    tone = if (prefs.isPinEnabled) StatusBadgeTone.POSITIVE else StatusBadgeTone.WARNING
                                )
                            }

                            Text(
                                text = strings.strictFocusUninstallLimitation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedButton(
                                onClick = onOpenEmergencyRecovery,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("security_open_emergency_recovery_button")
                            ) {
                                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.emergencyRecoveryLabel, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Uninstall Restriction Card (OS Uninstall Lock + Accessibility Guard)
                item {
                    SectionHeader(title = strings.uninstallRestrictionTitle)
                    Spacer(modifier = Modifier.height(10.dp))
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = strings.uninstallOsLockTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(
                                    label = if (sys.isUninstallAdminActive || prefs.uninstallRestrictionEnabled) {
                                        strings.active
                                    } else strings.inactive,
                                    tone = if (sys.isUninstallAdminActive || prefs.uninstallRestrictionEnabled) {
                                        StatusBadgeTone.POSITIVE
                                    } else StatusBadgeTone.WARNING
                                )
                            }

                            Text(
                                text = if (sys.isUninstallAdminActive) {
                                    strings.uninstallOsLockActiveDesc
                                } else strings.uninstallOsLockInactiveDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (sys.isUninstallAdminActive) {
                                OutlinedButton(
                                    onClick = { onToggleUninstallOsLock(false) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("dashboard_disable_uninstall_os_lock")
                                ) {
                                    Text(strings.disableUninstallOsLockButton, style = MaterialTheme.typography.labelMedium)
                                }
                            } else {
                                Button(
                                    onClick = { onToggleUninstallOsLock(true) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("dashboard_enable_uninstall_os_lock")
                                ) {
                                    Text(strings.enableUninstallOsLockButton, style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            HorizontalDivider(color = extended.softBlueCardBorder)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = strings.uninstallGuardToggleLabel,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = strings.uninstallGuardToggleDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = prefs.uninstallRestrictionEnabled,
                                    onCheckedChange = onToggleUninstallRestriction,
                                    modifier = Modifier.testTag("dashboard_uninstall_guard_switch")
                                )
                            }

                            Text(
                                text = strings.uninstallRestrictionHonestyNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Permission Health Dashboard
                item {
                    SectionHeader(title = strings.permissionHealthTitle)
                    Spacer(modifier = Modifier.height(10.dp))
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        PermissionHealthRow(
                            icon = Icons.Filled.AccessibilityNew,
                            title = strings.accessibilityStatus,
                            description = if (sys.isAccessibilityEnabled) {
                                strings.accessibilityEnabledDesc
                            } else strings.accessibilityNotEnabledDesc,
                            badgeLabel = if (sys.isAccessibilityEnabled) strings.active else strings.notConfigured,
                            badgeTone = if (sys.isAccessibilityEnabled) StatusBadgeTone.POSITIVE else StatusBadgeTone.WARNING,
                            actionLabel = strings.openSettings,
                            actionTag = "health_open_accessibility",
                            onAction = onRequestAccessibility
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = extended.softBlueCardBorder
                        )

                        PermissionHealthRow(
                            icon = Icons.Filled.QueryStats,
                            title = strings.usageAccessStatus,
                            description = if (sys.isUsageAccessGranted) {
                                strings.usageAccessGrantedDesc
                            } else strings.usageAccessDeniedDesc,
                            badgeLabel = if (sys.isUsageAccessGranted) strings.granted else strings.notGranted,
                            badgeTone = if (sys.isUsageAccessGranted) StatusBadgeTone.POSITIVE else StatusBadgeTone.WARNING,
                            actionLabel = strings.openSettings,
                            actionTag = "health_open_usage_access",
                            onAction = onRequestUsageAccess
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = extended.softBlueCardBorder
                        )

                        PermissionHealthRow(
                            icon = Icons.Filled.VpnKey,
                            title = strings.localVpnCardTitle,
                            description = if (sys.isStudyLockVpnActive) {
                                strings.localVpnActiveDesc
                            } else strings.localVpnInactiveDesc,
                            badgeLabel = if (sys.isStudyLockVpnActive) strings.active else strings.inactive,
                            badgeTone = if (sys.isStudyLockVpnActive) StatusBadgeTone.POSITIVE else StatusBadgeTone.NEUTRAL,
                            actionLabel = if (sys.isStudyLockVpnActive) strings.stopLocalVpnButton else strings.startLocalVpnButton,
                            actionTag = "health_toggle_local_vpn",
                            usePrimaryButton = !sys.isStudyLockVpnActive,
                            onAction = { onToggleLocalVpn(!sys.isStudyLockVpnActive) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = extended.softBlueCardBorder
                        )

                        PermissionHealthRow(
                            icon = Icons.Filled.NotificationsActive,
                            title = strings.notificationsStatus,
                            description = if (sys.isNotificationsGranted) {
                                strings.notificationsGrantedDesc
                            } else strings.notificationsDeniedDesc,
                            badgeLabel = if (sys.isNotificationsGranted) strings.granted else strings.notGranted,
                            badgeTone = if (sys.isNotificationsGranted) StatusBadgeTone.POSITIVE else StatusBadgeTone.WARNING,
                            actionLabel = strings.enableNotificationsButton,
                            actionTag = "health_enable_notifications",
                            showAction = !sys.isNotificationsGranted,
                            onAction = onRequestNotificationsPermission
                        )
                    }
                }

                // Manufacturer / Android Version Compatibility Card
                item {
                    SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.BatterySaver,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${strings.manufacturerCompatibilityTitle} (${sys.manufacturerName} • ${sys.androidVersionLabel})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(
                                    label = if (sys.isBatteryOptimizationIgnored) {
                                        strings.batteryUnrestrictedLabel
                                    } else {
                                        strings.batteryOptimizedLabel
                                    },
                                    tone = if (sys.isBatteryOptimizationIgnored) {
                                        StatusBadgeTone.POSITIVE
                                    } else {
                                        StatusBadgeTone.WARNING
                                    }
                                )
                            }
                            Text(
                                text = if (sys.isBatteryOptimizationIgnored) {
                                    strings.batteryUnrestrictedDesc
                                } else {
                                    strings.batteryOptimizedDesc
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = TamperProtectionManager.getManufacturerGuidance(prefs.language),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onOpenAppBatterySettings,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("health_open_battery_settings")
                            ) {
                                Text(strings.openAppBatterySettings, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Secure Restriction & Tamper History
                item {
                    SectionHeader(title = strings.securityHistoryTitle)
                    Spacer(modifier = Modifier.height(10.dp))
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        if (uiState.securityEvents.isEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.noSecurityEventsYet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            val timeFmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                            val recent = uiState.securityEvents.take(15)
                            recent.forEachIndexed { idx, event ->
                                val tone = when (event.severity) {
                                    SecurityEventSeverity.CRITICAL -> StatusBadgeTone.DANGER
                                    SecurityEventSeverity.WARNING -> StatusBadgeTone.WARNING
                                    else -> StatusBadgeTone.NEUTRAL
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = event.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        StatusPill(label = event.severity, tone = tone)
                                    }
                                    Text(
                                        text = event.details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = timeFmt.format(Date(event.timestampMillis)),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun PermissionHealthRow(
    icon: ImageVector,
    title: String,
    description: String,
    badgeLabel: String,
    badgeTone: StatusBadgeTone,
    actionLabel: String,
    actionTag: String,
    showAction: Boolean = true,
    usePrimaryButton: Boolean = false,
    onAction: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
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
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(label = badgeLabel, tone = badgeTone)
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showAction) {
            Box(modifier = Modifier.padding(start = 50.dp)) {
                if (usePrimaryButton) {
                    Button(
                        onClick = onAction,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.testTag(actionTag)
                    ) {
                        Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    OutlinedButton(
                        onClick = onAction,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.testTag(actionTag)
                    ) {
                        Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
