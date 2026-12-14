package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.RestrictionDraft
import com.example.blocker.BlockScreenActivity
import com.example.data.local.BlockReasonCode
import com.example.data.local.CustomRestrictionEntity
import com.example.ui.components.AccessibilityDisclosureDialog
import com.example.ui.components.CreatePinDialog
import com.example.ui.components.EmergencyRecoveryDialog
import com.example.ui.components.RecoveryKeyDisplayDialog
import com.example.ui.components.UsageAccessDisclosureDialog
import com.example.ui.components.VerifyPinDialog
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.AiRestrictionScreen
import com.example.ui.screens.BlockerScreen
import com.example.ui.screens.ContentProtectionScreen
import com.example.ui.screens.EmergencyRecoveryScreen
import com.example.ui.screens.FocusAndScheduleScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyAiConfigurationScreen
import com.example.ui.screens.MyRestrictionsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SecurityDashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StreakDashboardScreen
import com.example.ui.theme.StudyLockTheme
import kotlinx.coroutines.launch

object StudyLockRoutes {
    const val HOME = "home"
    const val BLOCKER = "blocker"
    const val FOCUS = "focus"
    const val STREAK = "streak"
    const val PROFILE = "profile"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val AI_ENGINE = "ai_engine"
    const val MY_AI_CONFIGURATION = "my_ai_configuration"
    const val MY_RESTRICTIONS = "my_restrictions"
    const val SECURITY_DASHBOARD = "security_dashboard"
    const val CONTENT_PROTECTION = "content_protection"
    const val EMERGENCY_RECOVERY = "emergency_recovery"
}

private data class NavTab(
    val route: String,
    val label: (AppStrings) -> String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val StudyLockTabs = listOf(
    NavTab(
        route = StudyLockRoutes.HOME,
        label = { it.navHome },
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    NavTab(
        route = StudyLockRoutes.BLOCKER,
        label = { it.navBlocker },
        selectedIcon = Icons.Filled.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_blocker"
    ),
    NavTab(
        route = StudyLockRoutes.FOCUS,
        label = { it.navFocus },
        selectedIcon = Icons.Filled.Timer,
        unselectedIcon = Icons.Outlined.Timer,
        testTag = "nav_focus"
    ),
    NavTab(
        route = StudyLockRoutes.STREAK,
        label = { it.navStreak },
        selectedIcon = Icons.Filled.LocalFireDepartment,
        unselectedIcon = Icons.Outlined.LocalFireDepartment,
        testTag = "nav_streak"
    ),
    NavTab(
        route = StudyLockRoutes.PROFILE,
        label = { it.navProfile },
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_profile"
    )
)

private sealed interface PendingPinAction {
    data object DisableStrictMode : PendingPinAction
    data object EndStrictFocusSession : PendingPinAction
    data object RemovePin : PendingPinAction
    data object StopLocalVpn : PendingPinAction
    data object DisableUninstallRestriction : PendingPinAction
    data object DeactivateUninstallAdmin : PendingPinAction
    data object ConfirmAiDraft : PendingPinAction
    data class ToggleCustomRestriction(val entity: CustomRestrictionEntity, val enabled: Boolean) : PendingPinAction
    data class SaveEditedRestriction(val draft: RestrictionDraft) : PendingPinAction
    data class DeleteCustomRestriction(val entity: CustomRestrictionEntity) : PendingPinAction
}

@Composable
fun StudyLockApp(
    viewModel: StudyLockViewModel,
    onUpdateProfilePhoto: (String) -> Unit = {},
    onUpdateFullName: (String) -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Refresh real Android permissions & UsageStats whenever user returns from system Settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemStatus()
    }

    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startLocalVpn()
        } else {
            viewModel.refreshSystemStatus()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemStatus()
    }

    val uninstallAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSystemStatus()
    }

    StudyLockTheme(
        darkTheme = uiState.preferences.darkMode,
        language = uiState.preferences.language
    ) {
        val strings = LocalAppStrings.current
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: StudyLockRoutes.HOME
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        var focusInitialSubTab by remember { mutableIntStateOf(0) }
        var showCreatePinDialog by remember { mutableStateOf(false) }
        var generatedRecoveryKey by remember { mutableStateOf<String?>(null) }
        var pendingPinAction by remember { mutableStateOf<PendingPinAction?>(null) }
        var showEmergencyRecoveryDialog by remember { mutableStateOf(false) }
        var showAccessibilityDisclosure by remember { mutableStateOf(false) }
        var showUsageAccessDisclosure by remember { mutableStateOf(false) }

        val isTopLevelTab = StudyLockTabs.any { it.route == currentRoute }

        fun navigateToTab(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        fun requestStrictModeToggle(enable: Boolean) {
            if (enable) {
                viewModel.enableStrictMode()
            } else {
                if (uiState.preferences.isPinEnabled) {
                    pendingPinAction = PendingPinAction.DisableStrictMode
                } else {
                    viewModel.disableStrictMode()
                }
            }
        }

        fun requestLocalVpnToggle(enable: Boolean) {
            if (enable) {
                val consentIntent = viewModel.systemMonitor.prepareLocalVpnConsentIntent()
                if (consentIntent != null) {
                    vpnConsentLauncher.launch(consentIntent)
                } else {
                    viewModel.startLocalVpn()
                }
            } else {
                if (uiState.preferences.strictModeActive && uiState.preferences.isPinEnabled) {
                    pendingPinAction = PendingPinAction.StopLocalVpn
                } else {
                    viewModel.stopLocalVpn()
                }
            }
        }

        fun requestNotificationsPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                safeStartActivity(context, viewModel.systemMonitor.buildAppInfoSettingsIntent())
            }
        }

        fun requestUninstallRestrictionToggle(enable: Boolean) {
            if (enable) {
                viewModel.setUninstallRestriction(true)
            } else {
                if (uiState.preferences.isPinEnabled) {
                    pendingPinAction = PendingPinAction.DisableUninstallRestriction
                } else {
                    viewModel.setUninstallRestriction(false)
                }
            }
        }

        fun requestUninstallOsLockToggle(enable: Boolean) {
            if (enable) {
                val intent = viewModel.systemMonitor.buildUninstallAdminActivationIntent(
                    explanation = strings.uninstallAdminPromptExplanation
                )
                runCatching { uninstallAdminLauncher.launch(intent) }
            } else {
                if (uiState.preferences.isPinEnabled) {
                    pendingPinAction = PendingPinAction.DeactivateUninstallAdmin
                } else {
                    viewModel.deactivateUninstallAdmin()
                }
            }
        }

        fun showToastMessage(msg: String) {
            scope.launch { snackbarHostState.showSnackbar(msg) }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 720.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail && isTopLevelTab) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            StudyLockTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab.route == StudyLockRoutes.FOCUS) {
                                            focusInitialSubTab = 0
                                        }
                                        navigateToTab(tab.route)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label(strings)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label(strings),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail && isTopLevelTab) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            StudyLockTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (tab.route == StudyLockRoutes.FOCUS) {
                                            focusInitialSubTab = 0
                                        }
                                        navigateToTab(tab.route)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label(strings)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label(strings),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (val status = uiState.loadStatus) {
                            LoadStatus.Loading -> {
                                Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = strings.loadingData,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            is LoadStatus.Error -> {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = strings.errorOccurred,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = status.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(onClick = { viewModel.bootstrap() }) {
                                        Text(strings.retry)
                                    }
                                }
                            }

                            LoadStatus.Ready -> {
                                NavHost(
                                    navController = navController,
                                    startDestination = StudyLockRoutes.HOME,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    composable(StudyLockRoutes.HOME) {
                                        HomeScreen(
                                            uiState = uiState,
                                            onSelectPreset = viewModel::selectFocusPreset,
                                            onCustomMinutesChange = viewModel::setCustomMinutes,
                                            onAdjustCustomMinutes = viewModel::adjustCustomMinutes,
                                            onSessionStrictToggle = viewModel::setSessionStrictMode,
                                            onStartSession = { viewModel.startFocusSession() },
                                            onPauseSession = viewModel::pauseFocusSession,
                                            onResumeSession = viewModel::resumeFocusSession,
                                            onRequestEndSession = {
                                                if (uiState.timer.strictLockEnabled && uiState.preferences.isPinEnabled) {
                                                    pendingPinAction = PendingPinAction.EndStrictFocusSession
                                                } else {
                                                    viewModel.endFocusSessionEarly()
                                                }
                                            },
                                            onDismissCompleted = viewModel::dismissCompletedBanner,
                                            onToggleStrictModeClick = {
                                                requestStrictModeToggle(!uiState.preferences.strictModeActive)
                                            },
                                            onClaimRegainPass = { pkg, label, mins ->
                                                viewModel.claimAppRegainPass(pkg, label, mins)
                                            },
                                            onEndRegainPass = { refund ->
                                                viewModel.endActiveRegainPass(refund)
                                            },
                                            onOpenSchedulesClick = {
                                                focusInitialSubTab = 1
                                                navigateToTab(StudyLockRoutes.FOCUS)
                                            },
                                            onOpenAiEngineClick = {
                                                navController.navigate(StudyLockRoutes.AI_ENGINE)
                                            },
                                            onOpenSecurityDashboardClick = {
                                                navController.navigate(StudyLockRoutes.SECURITY_DASHBOARD)
                                            },
                                            onOpenContentProtectionClick = {
                                                navController.navigate(StudyLockRoutes.CONTENT_PROTECTION)
                                            },
                                            onRequestUsageAccess = {
                                                showUsageAccessDisclosure = true
                                            },
                                            onSwitchLanguage = viewModel::setLanguage
                                        )
                                    }

                                    composable(StudyLockRoutes.BLOCKER) {
                                        BlockerScreen(
                                            uiState = uiState,
                                            onToggleRule = viewModel::toggleBlockerRule,
                                            onAddCustomApp = viewModel::addCustomApp,
                                            onAddWebsite = viewModel::addWebsiteDomain,
                                            onDeleteCustomRule = viewModel::deleteCustomRule,
                                            onToggleQuickApp = viewModel::toggleQuickSelectApp,
                                            onAddEducationalApp = viewModel::addEducationalApp,
                                            onRemoveEducationalApp = viewModel::removeEducationalApp,
                                            onAddEducationalWebsite = viewModel::addEducationalWebsite,
                                            onRemoveEducationalWebsite = viewModel::removeEducationalWebsite,
                                            onToggleLocalVpn = ::requestLocalVpnToggle,
                                            onRequestAccessibilityWithDisclosure = {
                                                showAccessibilityDisclosure = true
                                            },
                                            onRequestUsageAccessWithDisclosure = {
                                                showUsageAccessDisclosure = true
                                            },
                                            onPreviewBlockScreen = {
                                                safeStartActivity(
                                                    context,
                                                    BlockScreenActivity.createIntent(
                                                        context = context,
                                                        appLabel = "Instagram",
                                                        packageName = "com.instagram.android",
                                                        reasonCode = BlockReasonCode.APP_BLOCKED,
                                                        ruleTitle = strings.previewBlockScreen,
                                                        todayBlockedCount = uiState.blockedAttemptsTotal,
                                                        isPreview = true
                                                    )
                                                )
                                            },
                                            onOpenAiEngine = {
                                                navController.navigate(StudyLockRoutes.AI_ENGINE)
                                            },
                                            onOpenMyRestrictions = {
                                                navController.navigate(StudyLockRoutes.MY_RESTRICTIONS)
                                            },
                                            onOpenContentProtection = {
                                                navController.navigate(StudyLockRoutes.CONTENT_PROTECTION)
                                            }
                                        )
                                    }

                                    composable(StudyLockRoutes.FOCUS) {
                                        FocusAndScheduleScreen(
                                            uiState = uiState,
                                            initialSubTab = focusInitialSubTab,
                                            onSelectPreset = viewModel::selectFocusPreset,
                                            onCustomMinutesChange = viewModel::setCustomMinutes,
                                            onSessionStrictToggle = viewModel::setSessionStrictMode,
                                            onStartSession = { viewModel.startFocusSession() },
                                            onPauseSession = viewModel::pauseFocusSession,
                                            onResumeSession = viewModel::resumeFocusSession,
                                            onRequestEndSession = {
                                                if (uiState.timer.strictLockEnabled && uiState.preferences.isPinEnabled) {
                                                    pendingPinAction = PendingPinAction.EndStrictFocusSession
                                                } else {
                                                    viewModel.endFocusSessionEarly()
                                                }
                                            },
                                            onDismissCompleted = viewModel::dismissCompletedBanner,
                                            onAddSchedule = viewModel::addSchedule,
                                            onToggleSchedule = viewModel::toggleSchedule,
                                            onDeleteSchedule = viewModel::deleteSchedule
                                        )
                                    }

                                    composable(StudyLockRoutes.STREAK) {
                                        StreakDashboardScreen(
                                            uiState = uiState,
                                            onUpdateDailyGoal = viewModel::setDailyFocusGoal,
                                            onApplyYesterdayRecovery = viewModel::applyYesterdayStreakRecovery,
                                            onShowSnackbar = ::showToastMessage
                                        )
                                    }

                                    composable(StudyLockRoutes.PROFILE) {
                                        ProfileScreen(
                                            uiState = uiState,
                                            onUpdatePhotoUri = onUpdateProfilePhoto,
                                            onUpdateFullName = onUpdateFullName,
                                            onSelectLanguage = viewModel::setLanguage,
                                            onOpenMyAiConfig = {
                                                navController.navigate(StudyLockRoutes.MY_AI_CONFIGURATION)
                                            },
                                            onOpenReports = {
                                                navController.navigate(StudyLockRoutes.REPORTS)
                                            },
                                            onOpenSettings = {
                                                navController.navigate(StudyLockRoutes.SETTINGS)
                                            },
                                            onOpenSecurityDashboard = {
                                                navController.navigate(StudyLockRoutes.SECURITY_DASHBOARD)
                                            },
                                            onOpenContentProtection = {
                                                navController.navigate(StudyLockRoutes.CONTENT_PROTECTION)
                                            },
                                            onLogout = onLogout
                                        )
                                    }

                                    composable(StudyLockRoutes.MY_AI_CONFIGURATION) {
                                        MyAiConfigurationScreen(
                                            uiState = uiState,
                                            onNavigateBack = { navController.popBackStack() },
                                            onSaveAndTestKey = viewModel::saveAndTestPersonalApiKey,
                                            onTestSavedKey = viewModel::testSavedPersonalApiKey,
                                            onRemoveKey = viewModel::removePersonalApiKey,
                                            onShowSnackbar = ::showToastMessage
                                        )
                                    }

                                    composable(StudyLockRoutes.REPORTS) {
                                        ReportsScreen(
                                            uiState = uiState,
                                            onRequestUsageAccess = {
                                                showUsageAccessDisclosure = true
                                            },
                                            onOpenContentProtection = {
                                                navController.navigate(StudyLockRoutes.CONTENT_PROTECTION)
                                            }
                                        )
                                    }

                                    composable(StudyLockRoutes.SETTINGS) {
                                        SettingsScreen(
                                            uiState = uiState,
                                            onSelectLanguage = viewModel::setLanguage,
                                            onToggleDarkMode = viewModel::setDarkMode,
                                            onSaveAndTestAiKey = viewModel::saveAndTestPersonalApiKey,
                                            onTestSavedAiKey = viewModel::testSavedPersonalApiKey,
                                            onRemoveAiKey = viewModel::removePersonalApiKey,
                                            onOpenMyAiConfig = {
                                                navController.navigate(StudyLockRoutes.MY_AI_CONFIGURATION)
                                            },
                                            onOpenAiAssistant = {
                                                navController.navigate(StudyLockRoutes.AI_ENGINE)
                                            },
                                            onShowSnackbar = ::showToastMessage,
                                            onTogglePinProtection = {
                                                if (uiState.preferences.isPinEnabled) {
                                                    pendingPinAction = PendingPinAction.RemovePin
                                                } else {
                                                    showCreatePinDialog = true
                                                }
                                            },
                                            onToggleStrictMode = { enabled ->
                                                requestStrictModeToggle(enabled)
                                            },
                                            onToggleUninstallRestriction = ::requestUninstallRestrictionToggle,
                                            onToggleUninstallOsLock = ::requestUninstallOsLockToggle,
                                            onOpenSecurityDashboard = {
                                                navController.navigate(StudyLockRoutes.SECURITY_DASHBOARD)
                                            },
                                            onOpenEmergencyRecovery = {
                                                navController.navigate(StudyLockRoutes.EMERGENCY_RECOVERY)
                                            },
                                            onOpenAccessibilitySettings = {
                                                showAccessibilityDisclosure = true
                                            },
                                            onOpenUsageAccessSettings = {
                                                showUsageAccessDisclosure = true
                                            },
                                            onToggleLocalVpn = ::requestLocalVpnToggle,
                                            onOpenBatteryOptimizationSettings = {
                                                safeStartActivity(
                                                    context,
                                                    viewModel.systemMonitor.buildBatteryOptimizationSettingsIntent()
                                                )
                                            }
                                        )
                                    }

                                    composable(StudyLockRoutes.SECURITY_DASHBOARD) {
                                        SecurityDashboardScreen(
                                            uiState = uiState,
                                            onNavigateBack = { navController.popBackStack() },
                                            onRequestAccessibility = {
                                                showAccessibilityDisclosure = true
                                            },
                                            onRequestUsageAccess = {
                                                showUsageAccessDisclosure = true
                                            },
                                            onToggleLocalVpn = ::requestLocalVpnToggle,
                                            onRequestNotificationsPermission = ::requestNotificationsPermission,
                                            onOpenAppBatterySettings = {
                                                safeStartActivity(
                                                    context,
                                                    viewModel.systemMonitor.buildBatteryOptimizationSettingsIntent()
                                                )
                                            },
                                            onOpenEmergencyRecovery = {
                                                navController.navigate(StudyLockRoutes.EMERGENCY_RECOVERY)
                                            },
                                            onToggleUninstallRestriction = ::requestUninstallRestrictionToggle,
                                            onToggleUninstallOsLock = ::requestUninstallOsLockToggle
                                        )
                                    }

                                    composable(StudyLockRoutes.CONTENT_PROTECTION) {
                                        ContentProtectionScreen(
                                            uiState = uiState,
                                            onNavigateBack = { navController.popBackStack() },
                                            onUpdateContentSettings = viewModel::updateContentProtectionSettings,
                                            onToggleAdultFilter = viewModel::toggleBlockerRule,
                                            onToggleLocalVpn = ::requestLocalVpnToggle,
                                            onAddBlacklistWebsite = viewModel::addWebsiteDomain,
                                            onDeleteBlacklistRule = viewModel::deleteCustomRule,
                                            onAddEducationalWebsite = viewModel::addEducationalWebsite,
                                            onRemoveEducationalWebsite = viewModel::removeEducationalWebsite,
                                            onAddEducationalApp = viewModel::addEducationalApp,
                                            onRemoveEducationalApp = viewModel::removeEducationalApp,
                                            onRequestNotificationsPermission = ::requestNotificationsPermission,
                                            onSendTestWarning = {
                                                val posted = viewModel.sendTestVideoWarning()
                                                if (posted) {
                                                    showToastMessage(strings.warningTestSentMessage)
                                                } else {
                                                    requestNotificationsPermission()
                                                }
                                            }
                                        )
                                    }

                                    composable(StudyLockRoutes.EMERGENCY_RECOVERY) {
                                        EmergencyRecoveryScreen(
                                            uiState = uiState,
                                            onNavigateBack = { navController.popBackStack() },
                                            onAttemptRecovery = { code, onResult ->
                                                viewModel.attemptEmergencyRecovery(code) { ok ->
                                                    onResult(ok)
                                                    if (ok) {
                                                        showToastMessage(strings.recoverySuccessMessage)
                                                    }
                                                }
                                            }
                                        )
                                    }

                                    composable(StudyLockRoutes.AI_ENGINE) {
                                        AiRestrictionScreen(
                                            uiState = uiState,
                                            onNavigateBack = { navController.popBackStack() },
                                            onOpenMyRestrictions = {
                                                navController.navigate(StudyLockRoutes.MY_RESTRICTIONS)
                                            },
                                            onOpenMyAiConfig = {
                                                navController.navigate(StudyLockRoutes.MY_AI_CONFIGURATION)
                                            },
                                            onSubmitCommand = viewModel::submitAiCommand,
                                            onClearChatHistory = viewModel::clearAiChatHistory,
                                            onUpdateDraft = viewModel::updatePendingDraft,
                                            onRequestConfirmDraft = { _, isSensitive ->
                                                if (isSensitive && uiState.preferences.isPinEnabled) {
                                                    pendingPinAction = PendingPinAction.ConfirmAiDraft
                                                } else {
                                                    viewModel.confirmPendingDraft {
                                                        showToastMessage(strings.aiSavedSuccessBanner)
                                                    }
                                                }
                                            },
                                            onCancelDraft = viewModel::cancelPendingDraft,
                                            onShowSnackbar = ::showToastMessage
                                        )
                                    }

                                    composable(StudyLockRoutes.MY_RESTRICTIONS) {
                                        MyRestrictionsScreen(
                                            uiState = uiState,
                                            onNavigateBack = { navController.popBackStack() },
                                            onOpenAiChat = {
                                                navController.navigate(StudyLockRoutes.AI_ENGINE)
                                            },
                                            onRequestToggleRestriction = { entity, enabled ->
                                                val requiresPin = uiState.preferences.isPinEnabled &&
                                                    (!enabled || entity.strictModeRequired)
                                                if (requiresPin) {
                                                    pendingPinAction = PendingPinAction.ToggleCustomRestriction(entity, enabled)
                                                } else {
                                                    viewModel.toggleCustomRestriction(entity, enabled)
                                                }
                                            },
                                            onRequestSaveEdit = { editedDraft ->
                                                if (uiState.preferences.isPinEnabled) {
                                                    pendingPinAction = PendingPinAction.SaveEditedRestriction(editedDraft)
                                                } else {
                                                    viewModel.saveEditedSavedRestriction(
                                                        editedDraft = editedDraft,
                                                        onError = ::showToastMessage,
                                                        onSaved = { showToastMessage(strings.aiSavedSuccessBanner) }
                                                    )
                                                }
                                            },
                                            onRequestDeleteRestriction = { entity ->
                                                if (uiState.preferences.isPinEnabled) {
                                                    pendingPinAction = PendingPinAction.DeleteCustomRestriction(entity)
                                                } else {
                                                    viewModel.deleteCustomRestriction(entity)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Security Dialogs
            if (showCreatePinDialog) {
                CreatePinDialog(
                    onDismiss = { showCreatePinDialog = false },
                    onCreatePin = { newPin ->
                        showCreatePinDialog = false
                        viewModel.saveNewPin(newPin) { key ->
                            generatedRecoveryKey = key
                        }
                    }
                )
            }

            generatedRecoveryKey?.let { key ->
                RecoveryKeyDisplayDialog(
                    recoveryKey = key,
                    onDismiss = { generatedRecoveryKey = null }
                )
            }

            pendingPinAction?.let { action ->
                val dialogTitle = when (action) {
                    PendingPinAction.RemovePin -> strings.disablePinTitle
                    else -> strings.verifyPinTitle
                }
                VerifyPinDialog(
                    title = dialogTitle,
                    hasRecoveryCode = uiState.preferences.hasRecoveryCode,
                    onDismiss = { pendingPinAction = null },
                    onVerify = viewModel::verifyPin,
                    pinAttemptGuard = viewModel.pinAttemptGuard,
                    onSuccess = {
                        when (action) {
                            PendingPinAction.DisableStrictMode -> viewModel.disableStrictMode()
                            PendingPinAction.EndStrictFocusSession -> viewModel.endFocusSessionEarly()
                            PendingPinAction.RemovePin -> viewModel.removePin()
                            PendingPinAction.StopLocalVpn -> viewModel.stopLocalVpn()
                            PendingPinAction.DisableUninstallRestriction -> viewModel.setUninstallRestriction(false)
                            PendingPinAction.DeactivateUninstallAdmin -> viewModel.deactivateUninstallAdmin()
                            PendingPinAction.ConfirmAiDraft -> viewModel.confirmPendingDraft {
                                showToastMessage(strings.aiSavedSuccessBanner)
                            }
                            is PendingPinAction.ToggleCustomRestriction -> {
                                viewModel.toggleCustomRestriction(action.entity, action.enabled)
                            }
                            is PendingPinAction.SaveEditedRestriction -> {
                                viewModel.saveEditedSavedRestriction(
                                    editedDraft = action.draft,
                                    onError = ::showToastMessage,
                                    onSaved = { showToastMessage(strings.aiSavedSuccessBanner) }
                                )
                            }
                            is PendingPinAction.DeleteCustomRestriction -> {
                                viewModel.deleteCustomRestriction(action.entity)
                            }
                        }
                        pendingPinAction = null
                    },
                    onSwitchToRecovery = {
                        pendingPinAction = null
                        showEmergencyRecoveryDialog = true
                    }
                )
            }

            if (showEmergencyRecoveryDialog) {
                EmergencyRecoveryDialog(
                    onDismiss = { showEmergencyRecoveryDialog = false },
                    onAttemptRecovery = { code, onResult ->
                        viewModel.attemptEmergencyRecovery(code) { ok ->
                            onResult(ok)
                            if (ok) {
                                showToastMessage(strings.recoverySuccessMessage)
                            }
                        }
                    }
                )
            }

            if (showAccessibilityDisclosure) {
                AccessibilityDisclosureDialog(
                    onDismiss = { showAccessibilityDisclosure = false },
                    onContinueToSettings = {
                        safeStartActivity(
                            context,
                            viewModel.systemMonitor.buildAccessibilitySettingsIntent()
                        )
                    }
                )
            }

            if (showUsageAccessDisclosure) {
                UsageAccessDisclosureDialog(
                    onDismiss = { showUsageAccessDisclosure = false },
                    onContinueToSettings = {
                        safeStartActivity(
                            context,
                            viewModel.systemMonitor.buildUsageAccessIntent()
                        )
                    }
                )
            }
        }
    }
}

private fun safeStartActivity(context: Context, intent: Intent) {
    runCatching {
        context.startActivity(intent)
    }
}
