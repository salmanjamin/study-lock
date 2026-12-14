package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.auth.ActiveUserSessionStore
import com.example.data.preferences.AppLanguage
import com.example.ui.StudyLockUiState
import com.example.ui.components.CleanWhiteCard
import com.example.ui.components.SoftBlueCard
import com.example.ui.components.StatusBadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ProfileScreen(
    uiState: StudyLockUiState,
    onUpdatePhotoUri: (String) -> Unit,
    onUpdateFullName: (String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenMyAiConfig: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSecurityDashboard: () -> Unit,
    onOpenContentProtection: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val session = uiState.accountSession
    val streak = uiState.streakSummary
    val aiConfig = uiState.personalAiConfig

    var showEditNameDialog by remember { mutableStateOf(false) }
    var editedName by remember(session.fullName) { mutableStateOf(session.fullName) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            scope.launch {
                val savedPath = copyAvatarToPrivateStorage(context, session.uid, pickedUri)
                if (savedPath != null) {
                    onUpdatePhotoUri(savedPath)
                }
            }
        }
    }

    val (aiStatusLabel, aiStatusTone) = aiStatusPresentation(aiConfig.connectionStatus, strings)
    val totalHours = streak.totalCompletedFocusMinutes / 60
    val totalRemMins = streak.totalCompletedFocusMinutes % 60
    val formattedTotalFocus = if (totalHours > 0) "${totalHours}h ${totalRemMins}m" else "${totalRemMins}m"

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
            item {
                Text(
                    text = strings.profileTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Profile Identity Card (Photo + Name + Email + Provider Badge)
            item {
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("profile_avatar_picker")
                        ) {
                            val photo = session.photoUri
                            if (!photo.isNullOrBlank()) {
                                AsyncImage(
                                    model = if (photo.startsWith("/")) File(photo) else photo,
                                    contentDescription = strings.profileChangePhoto,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = session.fullName
                                            .trim()
                                            .split(" ")
                                            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                            .take(2)
                                            .joinToString("")
                                            .ifBlank { "S" },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, extended.softBlueCardBorder),
                                modifier = Modifier
                                    .size(26.dp)
                                    .align(Alignment.BottomEnd)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = strings.profileChangePhoto,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = session.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                IconButton(
                                    onClick = {
                                        editedName = session.fullName
                                        showEditNameDialog = true
                                    },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("profile_edit_name_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = strings.profileEditNameTitle,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (session.email.isNotBlank()) {
                                Text(
                                    text = session.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                label = if (session.isFirebaseGoogleUser) {
                                    strings.profileAccountBadgeGoogle
                                } else {
                                    strings.profileAccountBadgeLocal
                                },
                                tone = if (session.isFirebaseGoogleUser) StatusBadgeTone.POSITIVE else StatusBadgeTone.NEUTRAL
                            )
                        }
                    }
                }
            }

            // Key Study Stats Summary Grid
            item {
                SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ProfileStatColumn(
                            label = strings.dashStatStreak,
                            value = "${streak.currentStreakDays}d",
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatColumn(
                            label = strings.streakLongestLabel,
                            value = "${streak.longestStreakDays}d",
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatColumn(
                            label = strings.profileTotalFocusLabel,
                            value = formattedTotalFocus,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatColumn(
                            label = strings.profileDailyGoalLabel,
                            value = "${streak.dailyGoalMinutes}m",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Personal AI Configuration Status Row
            item {
                CleanWhiteCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenMyAiConfig)
                        .testTag("profile_open_my_ai_config")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = strings.profileAiConfigRowTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (aiConfig.isKeyConfigured) aiConfig.maskedKey else strings.aiStatusNotConfigured,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = if (aiConfig.isKeyConfigured) JetBrainsMonoFamily else null,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        StatusPill(label = aiStatusLabel, tone = aiStatusTone)
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Language Preference Card
            item {
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = strings.profileLanguageRowTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = uiState.preferences.language == AppLanguage.EN,
                                onClick = { onSelectLanguage(AppLanguage.EN) },
                                label = { Text("English") },
                                modifier = Modifier.testTag("profile_lang_en")
                            )
                            FilterChip(
                                selected = uiState.preferences.language == AppLanguage.BN,
                                onClick = { onSelectLanguage(AppLanguage.BN) },
                                label = { Text("বাংলা") },
                                modifier = Modifier.testTag("profile_lang_bn")
                            )
                        }
                    }
                }
            }

            // Study Lock Tools (Preserving easy access to Reports, Settings, Security, Content Protection)
            item {
                CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = strings.profileQuickToolsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ProfileNavRow(
                        icon = Icons.Filled.BarChart,
                        label = strings.profileOpenReports,
                        onClick = onOpenReports,
                        testTag = "profile_nav_reports"
                    )
                    HorizontalDivider(color = extended.softBlueCardBorder)
                    ProfileNavRow(
                        icon = Icons.Filled.Settings,
                        label = strings.profileOpenSettings,
                        onClick = onOpenSettings,
                        testTag = "profile_nav_settings"
                    )
                    HorizontalDivider(color = extended.softBlueCardBorder)
                    ProfileNavRow(
                        icon = Icons.Filled.Security,
                        label = strings.profileOpenSecurity,
                        onClick = onOpenSecurityDashboard,
                        testTag = "profile_nav_security"
                    )
                    HorizontalDivider(color = extended.softBlueCardBorder)
                    ProfileNavRow(
                        icon = Icons.Filled.Policy,
                        label = strings.profileOpenContent,
                        onClick = onOpenContentProtection,
                        testTag = "profile_nav_content"
                    )
                }
            }

            // Logout Button
            item {
                OutlinedButton(
                    onClick = { showLogoutConfirm = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.danger),
                    border = BorderStroke(1.dp, extended.danger.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("profile_logout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.profileLogoutButton, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text(strings.profileEditNameTitle) },
            text = {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    singleLine = true,
                    label = { Text(strings.authFullNameLabel) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_edit_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editedName.trim()
                        if (trimmed.length >= 2) {
                            onUpdateFullName(trimmed)
                            showEditNameDialog = false
                        }
                    },
                    modifier = Modifier.testTag("profile_edit_name_save")
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text(strings.profileLogoutConfirmTitle) },
            text = { Text(strings.profileLogoutConfirmDesc) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extended.danger),
                    modifier = Modifier.testTag("profile_logout_confirm_button")
                ) {
                    Text(strings.profileLogoutButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun ProfileStatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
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

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private suspend fun copyAvatarToPrivateStorage(
    context: Context,
    uid: String,
    sourceUri: Uri
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.applicationContext.filesDir, "profile_avatars")
        if (!dir.exists()) dir.mkdirs()
        val safeKey = ActiveUserSessionStore.sanitizeUserKey(uid)
        val outFile = File(dir, "avatar_${safeKey}_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            outFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        outFile.absolutePath.takeIf { outFile.exists() && outFile.length() > 0L }
    }.getOrNull()
}
