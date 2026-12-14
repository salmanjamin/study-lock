package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.preferences.PinAttemptGuard
import com.example.security.KeystoreCryptoManager
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface AuthActionResult {
    data class Success(
        val session: UserAccountSession,
        val recoveryCodeForNewAccount: String? = null
    ) : AuthActionResult

    data object Cancelled : AuthActionResult
    data class Error(val errorCode: AuthErrorCode, val detail: String = "") : AuthActionResult
}

enum class AuthErrorCode {
    INVALID_NAME,
    INVALID_EMAIL,
    WEAK_PASSWORD,
    PASSWORDS_MISMATCH,
    EMAIL_ALREADY_EXISTS,
    INVALID_CREDENTIALS,
    LOCKED_OUT,
    ACCOUNT_NOT_FOUND,
    GOOGLE_ACCOUNT_USE_GOOGLE_RECOVERY,
    INVALID_RECOVERY_CODE,
    GOOGLE_CONFIG_MISSING,
    GOOGLE_SIGN_IN_FAILED
}

/**
 * Unwraps ContextThemeWrapper / ContextWrapper recursively so Credential Manager always receives
 * a real host Activity even from dialogs or sheets.
 */
tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Unified multi-user Authentication Repository supporting:
 * 1. Real Firebase Auth via Jetpack Credential Manager Google Sign-In (`GetSignInWithGoogleOption`).
 * 2. Real on-device Email & Password accounts secured with PBKDF2-HMAC-SHA256 + Android Keystore.
 *
 * Only Google Identity Sign-In is used for Firebase Auth; unprovisioned Firebase auth methods are omitted.
 */
class AuthRepository(private val appContext: Context) {

    private val accountDao = AccountDatabase.getInstance(appContext).accountDao()
    private val loginGuard = PinAttemptGuard(maxFailures = 5, cooldownMillis = 30_000L)

    fun getActiveSession(): UserAccountSession? {
        val firebaseUser = Firebase.auth.currentUser
        if (firebaseUser != null && firebaseUser.uid.isNotBlank()) {
            val saved = ActiveUserSessionStore.loadSession(appContext)
            if (saved != null && saved.uid == firebaseUser.uid) {
                return saved
            }
            val synced = UserAccountSession(
                uid = firebaseUser.uid,
                fullName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                    ?: firebaseUser.email?.substringBefore("@")
                    ?: "Student",
                email = firebaseUser.email.orEmpty(),
                authProvider = AuthProviderType.GOOGLE_FIREBASE,
                photoUri = firebaseUser.photoUrl?.toString()
            )
            ActiveUserSessionStore.saveSession(appContext, synced)
            return synced
        }
        return ActiveUserSessionStore.loadSession(appContext)
    }

    suspend fun attemptSilentGoogleSignIn(activityContext: Context): UserAccountSession? {
        getActiveSession()?.let { return it }
        val activity = activityContext.findActivity() ?: return null
        val clientId = runCatching {
            activityContext.getString(R.string.default_web_client_id)
        }.getOrNull() ?: return null

        val credentialManager = CredentialManager.create(activityContext)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                persistFirebaseGoogleUser()
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): AuthActionResult {
        val activity = activityContext.findActivity()
            ?: return AuthActionResult.Error(AuthErrorCode.GOOGLE_SIGN_IN_FAILED, "No Activity context")

        val clientId = runCatching {
            activityContext.getString(R.string.default_web_client_id)
        }.getOrNull()
            ?: return AuthActionResult.Error(AuthErrorCode.GOOGLE_CONFIG_MISSING)

        val credentialManager = CredentialManager.create(activityContext)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                val session = persistFirebaseGoogleUser()
                    ?: return AuthActionResult.Error(AuthErrorCode.GOOGLE_SIGN_IN_FAILED)
                AuthActionResult.Success(session)
            } else {
                AuthActionResult.Error(AuthErrorCode.GOOGLE_SIGN_IN_FAILED, "Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            AuthActionResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            AuthActionResult.Error(
                AuthErrorCode.GOOGLE_SIGN_IN_FAILED,
                e.localizedMessage.orEmpty()
            )
        }
    }

    private suspend fun persistFirebaseGoogleUser(): UserAccountSession? = withContext(Dispatchers.IO) {
        val fbUser = Firebase.auth.currentUser ?: return@withContext null
        val uid = fbUser.uid.takeIf { it.isNotBlank() } ?: return@withContext null
        val existing = accountDao.findByUid(uid)
        val fullName = existing?.fullName?.takeIf { it.isNotBlank() }
            ?: fbUser.displayName?.takeIf { it.isNotBlank() }
            ?: fbUser.email?.substringBefore("@")
            ?: "Student"
        val email = PasswordSecurityHelper.normalizeEmail(fbUser.email.orEmpty())
        val photoUri = existing?.photoUri ?: fbUser.photoUrl?.toString()

        accountDao.upsertAccount(
            RegisteredAccountEntity(
                uid = uid,
                fullName = fullName,
                email = email.ifBlank { "$uid@google.user" },
                authProvider = AuthProviderType.GOOGLE_FIREBASE,
                photoUri = photoUri,
                createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis()
            )
        )
        val session = UserAccountSession(
            uid = uid,
            fullName = fullName,
            email = email,
            authProvider = AuthProviderType.GOOGLE_FIREBASE,
            photoUri = photoUri
        )
        ActiveUserSessionStore.saveSession(appContext, session)
        session
    }

    suspend fun registerWithEmail(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String
    ): AuthActionResult = withContext(Dispatchers.IO) {
        val cleanName = fullName.trim()
        val normalizedEmail = PasswordSecurityHelper.normalizeEmail(email)

        if (!PasswordSecurityHelper.isValidFullName(cleanName)) {
            return@withContext AuthActionResult.Error(AuthErrorCode.INVALID_NAME)
        }
        if (!PasswordSecurityHelper.isValidEmail(normalizedEmail)) {
            return@withContext AuthActionResult.Error(AuthErrorCode.INVALID_EMAIL)
        }
        if (!PasswordSecurityHelper.isStrongPassword(password)) {
            return@withContext AuthActionResult.Error(AuthErrorCode.WEAK_PASSWORD)
        }
        if (password != confirmPassword) {
            return@withContext AuthActionResult.Error(AuthErrorCode.PASSWORDS_MISMATCH)
        }
        if (accountDao.findByEmail(normalizedEmail) != null) {
            return@withContext AuthActionResult.Error(AuthErrorCode.EMAIL_ALREADY_EXISTS)
        }

        val uid = "local_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val passwordSalt = PasswordSecurityHelper.generateSaltHex()
        val passwordHash = PasswordSecurityHelper.hashPassword(password, passwordSalt)
        val encryptedPasswordHash = KeystoreCryptoManager.encrypt(passwordHash)

        val recoveryCode = PasswordSecurityHelper.generateRecoveryCode()
        val recoverySalt = PasswordSecurityHelper.generateSaltHex()
        val recoveryHash = PasswordSecurityHelper.hashPassword(
            PasswordSecurityHelper.normalizeRecoveryCode(recoveryCode),
            recoverySalt
        )
        val encryptedRecoveryHash = KeystoreCryptoManager.encrypt(recoveryHash)

        val entity = RegisteredAccountEntity(
            uid = uid,
            fullName = cleanName,
            email = normalizedEmail,
            passwordHashEncrypted = encryptedPasswordHash,
            passwordSalt = passwordSalt,
            recoveryHashEncrypted = encryptedRecoveryHash,
            recoverySalt = recoverySalt,
            authProvider = AuthProviderType.LOCAL_EMAIL
        )
        accountDao.upsertAccount(entity)

        val session = UserAccountSession(
            uid = uid,
            fullName = cleanName,
            email = normalizedEmail,
            authProvider = AuthProviderType.LOCAL_EMAIL
        )
        ActiveUserSessionStore.saveSession(appContext, session)
        AuthActionResult.Success(session = session, recoveryCodeForNewAccount = recoveryCode)
    }

    suspend fun loginWithEmail(email: String, password: String): AuthActionResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (loginGuard.isLocked(now)) {
            return@withContext AuthActionResult.Error(
                AuthErrorCode.LOCKED_OUT,
                "${loginGuard.remainingCooldownSeconds(now)}s"
            )
        }

        val normalizedEmail = PasswordSecurityHelper.normalizeEmail(email)
        if (!PasswordSecurityHelper.isValidEmail(normalizedEmail)) {
            return@withContext AuthActionResult.Error(AuthErrorCode.INVALID_EMAIL)
        }

        val account = accountDao.findByEmail(normalizedEmail)
        if (account == null || account.authProvider != AuthProviderType.LOCAL_EMAIL) {
            loginGuard.recordFailure(now)
            return@withContext AuthActionResult.Error(AuthErrorCode.INVALID_CREDENTIALS)
        }

        val storedHash = KeystoreCryptoManager.decryptOrPassThrough(account.passwordHashEncrypted)
        val verified = PasswordSecurityHelper.verifyPassword(password, storedHash, account.passwordSalt)
        if (!verified) {
            val cooldown = loginGuard.recordFailure(now)
            return@withContext if (cooldown > 0) {
                AuthActionResult.Error(AuthErrorCode.LOCKED_OUT, "${cooldown}s")
            } else {
                AuthActionResult.Error(AuthErrorCode.INVALID_CREDENTIALS)
            }
        }

        loginGuard.recordSuccess()
        val session = UserAccountSession(
            uid = account.uid,
            fullName = account.fullName,
            email = account.email,
            authProvider = account.authProvider,
            photoUri = account.photoUri
        )
        ActiveUserSessionStore.saveSession(appContext, session)
        AuthActionResult.Success(session)
    }

    suspend fun resetPasswordWithRecoveryCode(
        email: String,
        recoveryCode: String,
        newPassword: String,
        confirmPassword: String
    ): AuthActionResult = withContext(Dispatchers.IO) {
        val normalizedEmail = PasswordSecurityHelper.normalizeEmail(email)
        if (!PasswordSecurityHelper.isValidEmail(normalizedEmail)) {
            return@withContext AuthActionResult.Error(AuthErrorCode.INVALID_EMAIL)
        }
        val account = accountDao.findByEmail(normalizedEmail)
            ?: return@withContext AuthActionResult.Error(AuthErrorCode.ACCOUNT_NOT_FOUND)

        if (account.authProvider == AuthProviderType.GOOGLE_FIREBASE) {
            return@withContext AuthActionResult.Error(AuthErrorCode.GOOGLE_ACCOUNT_USE_GOOGLE_RECOVERY)
        }
        if (!PasswordSecurityHelper.isStrongPassword(newPassword)) {
            return@withContext AuthActionResult.Error(AuthErrorCode.WEAK_PASSWORD)
        }
        if (newPassword != confirmPassword) {
            return@withContext AuthActionResult.Error(AuthErrorCode.PASSWORDS_MISMATCH)
        }

        val storedRecoveryHash = KeystoreCryptoManager.decryptOrPassThrough(account.recoveryHashEncrypted)
        val normalizedCode = PasswordSecurityHelper.normalizeRecoveryCode(recoveryCode)
        val codeOk = PasswordSecurityHelper.verifyPassword(normalizedCode, storedRecoveryHash, account.recoverySalt)
        if (!codeOk) {
            return@withContext AuthActionResult.Error(AuthErrorCode.INVALID_RECOVERY_CODE)
        }

        val newSalt = PasswordSecurityHelper.generateSaltHex()
        val newHashEncrypted = KeystoreCryptoManager.encrypt(
            PasswordSecurityHelper.hashPassword(newPassword, newSalt)
        )
        accountDao.updatePassword(account.uid, newHashEncrypted, newSalt)

        val session = UserAccountSession(
            uid = account.uid,
            fullName = account.fullName,
            email = account.email,
            authProvider = account.authProvider,
            photoUri = account.photoUri
        )
        ActiveUserSessionStore.saveSession(appContext, session)
        AuthActionResult.Success(session)
    }

    suspend fun updateProfilePhoto(uid: String, photoUri: String?): UserAccountSession? = withContext(Dispatchers.IO) {
        accountDao.updatePhotoUri(uid, photoUri)
        ActiveUserSessionStore.updatePhotoUri(appContext, photoUri)
        ActiveUserSessionStore.loadSession(appContext)
    }

    suspend fun updateFullName(uid: String, fullName: String): UserAccountSession? = withContext(Dispatchers.IO) {
        val clean = fullName.trim()
        if (!PasswordSecurityHelper.isValidFullName(clean)) return@withContext null
        accountDao.updateFullName(uid, clean)
        ActiveUserSessionStore.updateFullName(appContext, clean)
        ActiveUserSessionStore.loadSession(appContext)
    }

    suspend fun logout(activityContext: Context) {
        withContext(NonCancellable) {
            try {
                val credentialManager = CredentialManager.create(activityContext)
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                ActiveUserSessionStore.clearSession(appContext)
            }
        }
    }
}
