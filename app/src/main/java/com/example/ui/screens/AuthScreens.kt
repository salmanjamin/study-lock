package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.auth.AuthActionResult
import com.example.auth.AuthErrorCode
import com.example.auth.AuthRepository
import com.example.auth.UserAccountSession
import com.example.data.preferences.AppLanguage
import com.example.ui.components.CleanWhiteCard
import com.example.ui.components.SoftBlueCard
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.launch

private enum class AuthScreenStep {
    WELCOME,
    LOGIN,
    REGISTER,
    FORGOT_PASSWORD
}

@Composable
fun AuthFlowScreen(
    authRepository: AuthRepository,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onAuthenticated: (UserAccountSession) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentStep by remember { mutableStateOf(AuthScreenStep.WELCOME) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingNewAccountSession by remember { mutableStateOf<UserAccountSession?>(null) }
    var newAccountRecoveryCode by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = currentStep != AuthScreenStep.WELCOME && newAccountRecoveryCode == null) {
        errorMessage = null
        currentStep = AuthScreenStep.WELCOME
    }

    fun triggerGoogleSignIn() {
        if (isBusy) return
        errorMessage = null
        isBusy = true
        scope.launch {
            val res = authRepository.signInWithGoogle(context)
            isBusy = false
            when (res) {
                is AuthActionResult.Success -> onAuthenticated(res.session)
                AuthActionResult.Cancelled -> Unit
                is AuthActionResult.Error -> errorMessage = mapAuthError(res.errorCode, res.detail, strings)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Header Bar: Back button (when on sub-screen) + Language switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (currentStep != AuthScreenStep.WELCOME) {
                        IconButton(
                            onClick = {
                                errorMessage = null
                                currentStep = AuthScreenStep.WELCOME
                            },
                            modifier = Modifier.testTag("auth_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.cancel
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(48.dp))
                    }

                    // Bilingual toggle right on the Welcome/Login/Register flow
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = extended.softBlueCard,
                        border = BorderStroke(1.dp, extended.softBlueCardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LangChip(
                                label = "EN",
                                selected = language == AppLanguage.EN,
                                onClick = { onLanguageChange(AppLanguage.EN) },
                                tag = "auth_lang_en"
                            )
                            LangChip(
                                label = "বাংলা",
                                selected = language == AppLanguage.BN,
                                onClick = { onLanguageChange(AppLanguage.BN) },
                                tag = "auth_lang_bn"
                            )
                        }
                    }
                }

                when (currentStep) {
                    AuthScreenStep.WELCOME -> {
                        WelcomeContent(
                            strings = strings,
                            isBusy = isBusy,
                            errorMessage = errorMessage,
                            onLoginClick = {
                                errorMessage = null
                                currentStep = AuthScreenStep.LOGIN
                            },
                            onRegisterClick = {
                                errorMessage = null
                                currentStep = AuthScreenStep.REGISTER
                            },
                            onGoogleClick = ::triggerGoogleSignIn
                        )
                    }

                    AuthScreenStep.LOGIN -> {
                        LoginContent(
                            strings = strings,
                            isBusy = isBusy,
                            errorMessage = errorMessage,
                            onSubmitLogin = { email, password ->
                                if (isBusy) return@LoginContent
                                errorMessage = null
                                isBusy = true
                                scope.launch {
                                    val res = authRepository.loginWithEmail(email, password)
                                    isBusy = false
                                    when (res) {
                                        is AuthActionResult.Success -> onAuthenticated(res.session)
                                        AuthActionResult.Cancelled -> Unit
                                        is AuthActionResult.Error -> errorMessage = mapAuthError(res.errorCode, res.detail, strings)
                                    }
                                }
                            },
                            onGoogleClick = ::triggerGoogleSignIn,
                            onForgotPassword = {
                                errorMessage = null
                                currentStep = AuthScreenStep.FORGOT_PASSWORD
                            },
                            onSwitchToRegister = {
                                errorMessage = null
                                currentStep = AuthScreenStep.REGISTER
                            }
                        )
                    }

                    AuthScreenStep.REGISTER -> {
                        RegisterContent(
                            strings = strings,
                            isBusy = isBusy,
                            errorMessage = errorMessage,
                            onSubmitRegister = { name, email, pass, confirm ->
                                if (isBusy) return@RegisterContent
                                errorMessage = null
                                isBusy = true
                                scope.launch {
                                    val res = authRepository.registerWithEmail(name, email, pass, confirm)
                                    isBusy = false
                                    when (res) {
                                        is AuthActionResult.Success -> {
                                            if (!res.recoveryCodeForNewAccount.isNullOrBlank()) {
                                                pendingNewAccountSession = res.session
                                                newAccountRecoveryCode = res.recoveryCodeForNewAccount
                                            } else {
                                                onAuthenticated(res.session)
                                            }
                                        }
                                        AuthActionResult.Cancelled -> Unit
                                        is AuthActionResult.Error -> errorMessage = mapAuthError(res.errorCode, res.detail, strings)
                                    }
                                }
                            },
                            onGoogleClick = ::triggerGoogleSignIn,
                            onSwitchToLogin = {
                                errorMessage = null
                                currentStep = AuthScreenStep.LOGIN
                            }
                        )
                    }

                    AuthScreenStep.FORGOT_PASSWORD -> {
                        ForgotPasswordContent(
                            strings = strings,
                            isBusy = isBusy,
                            errorMessage = errorMessage,
                            onSubmitReset = { email, code, newPass, confirm ->
                                if (isBusy) return@ForgotPasswordContent
                                errorMessage = null
                                isBusy = true
                                scope.launch {
                                    val res = authRepository.resetPasswordWithRecoveryCode(
                                        email = email,
                                        recoveryCode = code,
                                        newPassword = newPass,
                                        confirmPassword = confirm
                                    )
                                    isBusy = false
                                    when (res) {
                                        is AuthActionResult.Success -> onAuthenticated(res.session)
                                        AuthActionResult.Cancelled -> Unit
                                        is AuthActionResult.Error -> errorMessage = mapAuthError(res.errorCode, res.detail, strings)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // One-time Account Recovery Code dialog displayed immediately after Email registration
    if (newAccountRecoveryCode != null && pendingNewAccountSession != null) {
        val code = newAccountRecoveryCode!!
        val session = pendingNewAccountSession!!
        AlertDialog(
            onDismissRequest = {},
            title = {
                Text(
                    text = strings.authAccountRecoveryTitle,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = strings.authAccountRecoveryDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = extended.softBlueCard,
                        border = BorderStroke(1.dp, extended.softBlueCardBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = code,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp, horizontal = 12.dp)
                                .testTag("auth_recovery_code_display")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        newAccountRecoveryCode = null
                        pendingNewAccountSession = null
                        onAuthenticated(session)
                    },
                    modifier = Modifier.testTag("auth_recovery_ack_button")
                ) {
                    Text(strings.authAccountRecoveryAck)
                }
            }
        )
    }
}

@Composable
private fun LangChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        modifier = Modifier.testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun WelcomeContent(
    strings: AppStrings,
    isBusy: Boolean,
    errorMessage: String?,
    onLoginClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onGoogleClick: () -> Unit
) {
    Spacer(modifier = Modifier.height(12.dp))
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = strings.authWelcomeTitle,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(36.dp)
            )
        }
        Text(
            text = strings.authWelcomeTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = strings.authWelcomeSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }

    errorMessage?.let { AuthErrorBanner(it) }

    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onLoginClick,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("auth_welcome_login_button")
            ) {
                Text(strings.authLoginButton, style = MaterialTheme.typography.titleSmall)
            }

            OutlinedButton(
                onClick = onRegisterClick,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("auth_welcome_register_button")
            ) {
                Text(strings.authRegisterButton, style = MaterialTheme.typography.titleSmall)
            }

            OrDividerRow(strings.authOrDivider)

            OutlinedButton(
                onClick = onGoogleClick,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("auth_welcome_google_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Filled.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.authGoogleContinue, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }

    SoftBlueCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = strings.authPrivacyNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LoginContent(
    strings: AppStrings,
    isBusy: Boolean,
    errorMessage: String?,
    onSubmitLogin: (String, String) -> Unit,
    onGoogleClick: () -> Unit,
    onForgotPassword: () -> Unit,
    onSwitchToRegister: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Text(
        text = strings.authLoginTitle,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )

    errorMessage?.let { AuthErrorBanner(it) }

    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(strings.authEmailLabel) },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_login_email_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(strings.authPasswordLabel) },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = strings.authPasswordLabel
                        )
                    }
                },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_login_password_input")
            )

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(
                    onClick = onForgotPassword,
                    modifier = Modifier.testTag("auth_forgot_password_link")
                ) {
                    Text(strings.authForgotPasswordLink)
                }
            }

            Button(
                onClick = { onSubmitLogin(email, password) },
                enabled = !isBusy && email.isNotBlank() && password.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("auth_login_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(strings.authLoginButton)
                }
            }

            OrDividerRow(strings.authOrDivider)

            OutlinedButton(
                onClick = onGoogleClick,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("auth_login_google_button")
            ) {
                Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.authGoogleContinue)
            }
        }
    }

    TextButton(
        onClick = onSwitchToRegister,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_switch_to_register")
    ) {
        Text(strings.authNoAccountPrompt)
    }
}

@Composable
private fun RegisterContent(
    strings: AppStrings,
    isBusy: Boolean,
    errorMessage: String?,
    onSubmitRegister: (String, String, String, String) -> Unit,
    onGoogleClick: () -> Unit,
    onSwitchToLogin: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Text(
        text = strings.authRegisterTitle,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )

    errorMessage?.let { AuthErrorBanner(it) }

    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text(strings.authFullNameLabel) },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_register_name_input")
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(strings.authEmailLabel) },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_register_email_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(strings.authPasswordLabel) },
                supportingText = { Text(strings.authPasswordHint) },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = strings.authPasswordLabel
                        )
                    }
                },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_register_password_input")
            )

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text(strings.authConfirmPasswordLabel) },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_register_confirm_input")
            )

            Button(
                onClick = { onSubmitRegister(fullName, email, password, confirmPassword) },
                enabled = !isBusy && fullName.isNotBlank() && email.isNotBlank() && password.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("auth_register_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(strings.authCreateAccountButton)
                }
            }

            OrDividerRow(strings.authOrDivider)

            OutlinedButton(
                onClick = onGoogleClick,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("auth_register_google_button")
            ) {
                Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.authGoogleContinue)
            }
        }
    }

    TextButton(
        onClick = onSwitchToLogin,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_switch_to_login")
    ) {
        Text(strings.authHaveAccountPrompt)
    }
}

@Composable
private fun ForgotPasswordContent(
    strings: AppStrings,
    isBusy: Boolean,
    errorMessage: String?,
    onSubmitReset: (String, String, String, String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var recoveryCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    Text(
        text = strings.authForgotTitle,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )
    Text(
        text = strings.authForgotSubtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    errorMessage?.let { AuthErrorBanner(it) }

    CleanWhiteCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(strings.authEmailLabel) },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_forgot_email_input")
            )

            OutlinedTextField(
                value = recoveryCode,
                onValueChange = { recoveryCode = it },
                label = { Text(strings.authRecoveryCodeLabel) },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_forgot_code_input")
            )

            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text(strings.authNewPasswordLabel) },
                supportingText = { Text(strings.authPasswordHint) },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_forgot_new_password_input")
            )

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text(strings.authConfirmPasswordLabel) },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_forgot_confirm_input")
            )

            Button(
                onClick = { onSubmitReset(email, recoveryCode, newPassword, confirmPassword) },
                enabled = !isBusy && email.isNotBlank() && recoveryCode.isNotBlank() && newPassword.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("auth_forgot_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(strings.authResetPasswordButton)
                }
            }
        }
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    val extended = LocalExtendedColors.current
    Surface(
        color = extended.dangerContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_error_banner")
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = extended.danger,
            modifier = Modifier.padding(14.dp)
        )
    }
}

@Composable
private fun OrDividerRow(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HorizontalDivider(modifier = Modifier.weight(1f))
    }
}

private fun mapAuthError(code: AuthErrorCode, detail: String, strings: AppStrings): String = when (code) {
    AuthErrorCode.INVALID_NAME -> strings.authErrInvalidName
    AuthErrorCode.INVALID_EMAIL -> strings.authErrInvalidEmail
    AuthErrorCode.WEAK_PASSWORD -> strings.authErrWeakPassword
    AuthErrorCode.PASSWORDS_MISMATCH -> strings.authErrPasswordsMismatch
    AuthErrorCode.EMAIL_ALREADY_EXISTS -> strings.authErrEmailExists
    AuthErrorCode.INVALID_CREDENTIALS -> strings.authErrInvalidCredentials
    AuthErrorCode.LOCKED_OUT -> if (detail.isNotBlank()) "${strings.authErrLockedOut} ($detail)" else strings.authErrLockedOut
    AuthErrorCode.ACCOUNT_NOT_FOUND -> strings.authErrAccountNotFound
    AuthErrorCode.GOOGLE_ACCOUNT_USE_GOOGLE_RECOVERY -> strings.authErrGoogleRecovery
    AuthErrorCode.INVALID_RECOVERY_CODE -> strings.authErrInvalidRecovery
    AuthErrorCode.GOOGLE_CONFIG_MISSING -> strings.authErrGoogleConfigMissing
    AuthErrorCode.GOOGLE_SIGN_IN_FAILED -> if (detail.isNotBlank()) "${strings.authErrGoogleFailed} ($detail)" else strings.authErrGoogleFailed
}
