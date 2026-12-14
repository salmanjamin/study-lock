package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.PinAttemptGuard
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.delay

@Composable
fun CreatePinDialog(
    onDismiss: () -> Unit,
    onCreatePin: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.setPinTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { next ->
                        if (next.length <= 6 && next.all { it.isDigit() }) {
                            pin = next
                            errorMsg = null
                        }
                    },
                    singleLine = true,
                    label = { Text(strings.enterPinHint) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { next ->
                        if (next.length <= 6 && next.all { it.isDigit() }) {
                            confirmPin = next
                            errorMsg = null
                        }
                    },
                    singleLine = true,
                    label = { Text(strings.confirmPinHint) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_pin_input")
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
                    when {
                        pin.length !in 4..6 -> errorMsg = strings.pinLengthError
                        pin != confirmPin -> errorMsg = strings.pinMismatchError
                        else -> onCreatePin(pin)
                    }
                },
                modifier = Modifier.testTag("save_pin_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun VerifyPinDialog(
    title: String,
    hasRecoveryCode: Boolean,
    onDismiss: () -> Unit,
    onVerify: (String) -> Boolean,
    onSuccess: () -> Unit,
    onSwitchToRecovery: () -> Unit,
    pinAttemptGuard: PinAttemptGuard = remember { PinAttemptGuard() }
) {
    val strings = LocalAppStrings.current
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var cooldownSeconds by remember { mutableIntStateOf(pinAttemptGuard.remainingCooldownSeconds()) }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1_000L)
            cooldownSeconds = pinAttemptGuard.remainingCooldownSeconds()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { next ->
                        if (next.length <= 6 && next.all { it.isDigit() }) {
                            pin = next
                            errorMsg = null
                        }
                    },
                    enabled = cooldownSeconds == 0,
                    singleLine = true,
                    label = { Text(strings.enterPinHint) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_pin_input")
                )
                if (cooldownSeconds > 0) {
                    Text(
                        text = "${strings.pinLockedOutPrefix} ${cooldownSeconds}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("verify_pin_lockout_text")
                    )
                } else if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (hasRecoveryCode) {
                    TextButton(onClick = onSwitchToRecovery) {
                        Text(strings.emergencyRecoveryLabel)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val remaining = pinAttemptGuard.remainingCooldownSeconds()
                    if (remaining > 0) {
                        cooldownSeconds = remaining
                        return@Button
                    }
                    if (onVerify(pin)) {
                        pinAttemptGuard.recordSuccess()
                        onSuccess()
                    } else {
                        pin = ""
                        val lockSecs = pinAttemptGuard.recordFailure()
                        if (lockSecs > 0) {
                            cooldownSeconds = lockSecs
                            errorMsg = null
                        } else {
                            errorMsg = strings.incorrectPinError
                        }
                    }
                },
                enabled = cooldownSeconds == 0 && pin.length >= 4,
                modifier = Modifier.testTag("verify_pin_confirm_button")
            ) {
                Text(strings.confirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun RecoveryKeyDisplayDialog(
    recoveryKey: String,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.recoveryCodeDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.recoveryCodeDialogBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extended.softBlueCard,
                    border = BorderStroke(1.dp, extended.softBlueCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = recoveryKey,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                            .testTag("generated_recovery_key_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("recovery_key_saved_button")
            ) {
                Text(strings.confirm)
            }
        }
    )
}

@Composable
fun EmergencyRecoveryDialog(
    onDismiss: () -> Unit,
    onAttemptRecovery: (String, (Boolean) -> Unit) -> Unit
) {
    val strings = LocalAppStrings.current
    var code by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.emergencyRecoveryLabel) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.emergencyRecoveryDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it; errorMsg = null },
                    singleLine = true,
                    label = { Text(strings.enterRecoveryCodeHint) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recovery_code_input")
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
                    onAttemptRecovery(code) { ok ->
                        if (ok) onDismiss() else errorMsg = strings.invalidRecoveryError
                    }
                },
                enabled = code.isNotBlank(),
                modifier = Modifier.testTag("confirm_emergency_recovery_button")
            ) {
                Text(strings.confirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
