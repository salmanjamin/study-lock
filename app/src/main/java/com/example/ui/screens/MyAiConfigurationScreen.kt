package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.AiApiConnectionStatus
import com.example.ui.StudyLockUiState
import com.example.ui.components.CleanWhiteCard
import com.example.ui.components.SoftBlueCard
import com.example.ui.components.StatusBadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors

@Composable
fun MyAiConfigurationScreen(
    uiState: StudyLockUiState,
    onNavigateBack: () -> Unit,
    onSaveAndTestKey: (String, (AiApiConnectionStatus, String) -> Unit) -> Unit,
    onTestSavedKey: ((AiApiConnectionStatus, String) -> Unit) -> Unit,
    onRemoveKey: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val context = LocalContext.current
    val config = uiState.personalAiConfig
    val isTesting = uiState.isTestingAiKey

    var keyInput by remember { mutableStateOf("") }
    var showRawInput by remember { mutableStateOf(false) }
    var isEditingKey by remember(config.isKeyConfigured) { mutableStateOf(!config.isKeyConfigured) }
    var showRemoveConfirm by remember { mutableStateOf(false) }

    val (statusLabel, statusTone) = aiStatusPresentation(config.connectionStatus, strings)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("ai_config_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.cancel
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.myAiConfigTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.myAiConfigSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = extended.softBlueCardBorder)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Status + Masked Key Card
                item {
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.aiStatusLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            StatusPill(
                                label = if (isTesting) strings.aiTestingConnection else statusLabel,
                                tone = if (isTesting) StatusBadgeTone.NEUTRAL else statusTone,
                                modifier = Modifier.testTag("ai_config_status_pill")
                            )
                        }

                        if (config.statusDetail.isNotBlank() && config.connectionStatus != AiApiConnectionStatus.CONNECTED) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = config.statusDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.danger
                            )
                        }

                        if (config.isKeyConfigured) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                color = extended.softBlueCard,
                                border = BorderStroke(1.dp, extended.softBlueCardBorder),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Key,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = strings.aiMaskedKeyLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = config.maskedKey,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("ai_config_masked_key")
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = extended.positive,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = strings.aiKeystoreBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extended.positive
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onTestSavedKey { status, _ ->
                                            onShowSnackbar(aiStatusPresentation(status, strings).first)
                                        }
                                    },
                                    enabled = !isTesting,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_config_test_button")
                                ) {
                                    if (isTesting) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.aiTestConnectionButton, maxLines = 1)
                                    }
                                }

                                OutlinedButton(
                                    onClick = { isEditingKey = !isEditingKey },
                                    enabled = !isTesting,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_config_change_button")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.aiChangeKeyButton, maxLines = 1)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = { showRemoveConfirm = true },
                                enabled = !isTesting,
                                colors = ButtonDefaults.textButtonColors(contentColor = extended.danger),
                                modifier = Modifier.testTag("ai_config_remove_button")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.aiRemoveKeyButton)
                            }
                        }
                    }
                }

                // Enter / Change API Key Card
                if (isEditingKey || !config.isKeyConfigured) {
                    item {
                        CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = strings.aiKeyInputLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = keyInput,
                                onValueChange = { keyInput = it },
                                placeholder = { Text(strings.aiKeyInputPlaceholder) },
                                singleLine = true,
                                visualTransformation = if (showRawInput) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showRawInput = !showRawInput }) {
                                        Icon(
                                            imageVector = if (showRawInput) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = strings.aiKeyInputLabel
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_config_key_input")
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    val candidate = keyInput.trim()
                                    onSaveAndTestKey(candidate) { status, _ ->
                                        val label = aiStatusPresentation(status, strings).first
                                        onShowSnackbar(label)
                                        if (status == AiApiConnectionStatus.CONNECTED) {
                                            keyInput = ""
                                            isEditingKey = false
                                        }
                                    }
                                },
                                enabled = !isTesting && keyInput.trim().length >= 20,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("ai_config_save_test_button")
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(strings.aiTestingConnection)
                                } else {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.aiSaveAndTestButton)
                                }
                            }
                        }
                    }
                }

                // How to Obtain Gemini API Key Guide
                item {
                    SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = strings.aiHowToGetKeyTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.aiHowToGetKeySteps,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("ai_config_open_studio_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.aiOpenAiStudioButton)
                        }
                    }
                }

                // Privacy Guarantee Card
                item {
                    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = strings.aiPrivacyGuarantee,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            title = { Text(strings.aiRemoveKeyConfirmTitle) },
            text = { Text(strings.aiRemoveKeyConfirmDesc) },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveConfirm = false
                        keyInput = ""
                        isEditingKey = true
                        onRemoveKey()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extended.danger),
                    modifier = Modifier.testTag("ai_config_remove_confirm_button")
                ) {
                    Text(strings.aiRemoveKeyButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

fun aiStatusPresentation(
    status: AiApiConnectionStatus,
    strings: AppStrings
): Pair<String, StatusBadgeTone> = when (status) {
    AiApiConnectionStatus.CONNECTED -> strings.aiStatusConnected to StatusBadgeTone.POSITIVE
    AiApiConnectionStatus.NOT_CONFIGURED -> strings.aiStatusNotConfigured to StatusBadgeTone.NEUTRAL
    AiApiConnectionStatus.SAVED_UNVERIFIED -> strings.aiStatusSavedUnverified to StatusBadgeTone.WARNING
    AiApiConnectionStatus.INVALID_KEY -> strings.aiStatusInvalidKey to StatusBadgeTone.DANGER
    AiApiConnectionStatus.QUOTA_EXCEEDED -> strings.aiStatusQuotaExceeded to StatusBadgeTone.WARNING
    AiApiConnectionStatus.RATE_LIMITED -> strings.aiStatusRateLimited to StatusBadgeTone.WARNING
    AiApiConnectionStatus.NETWORK_ERROR -> strings.aiStatusNetworkError to StatusBadgeTone.WARNING
}
