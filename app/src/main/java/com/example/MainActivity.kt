package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.auth.AuthRepository
import com.example.auth.UserAccountSession
import com.example.data.preferences.AppLanguage
import com.example.ui.StudyLockApp
import com.example.ui.StudyLockViewModel
import com.example.ui.screens.AuthFlowScreen
import com.example.ui.theme.StudyLockTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            StudyLockAuthRoot()
        }
    }
}

@Composable
private fun StudyLockAuthRoot() {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val authRepository = remember { AuthRepository(application) }
    val scope = rememberCoroutineScope()

    var activeSession by remember { mutableStateOf<UserAccountSession?>(authRepository.getActiveSession()) }
    var authScreenLanguage by remember { mutableStateOf(AppLanguage.EN) }
    var attemptedSilentSignIn by remember { mutableStateOf(false) }

    // Keep Firebase Auth state synchronized with our active session
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { fbAuth ->
            val fbUser = fbAuth.currentUser
            if (fbUser != null) {
                val synced = authRepository.getActiveSession()
                if (synced != null && activeSession?.uid != synced.uid) {
                    activeSession = synced
                }
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Attempt silent Google Sign-In once on cold launch if logged out
    LaunchedEffect(activeSession, attemptedSilentSignIn) {
        if (activeSession == null && !attemptedSilentSignIn) {
            attemptedSilentSignIn = true
            val restored = authRepository.attemptSilentGoogleSignIn(context)
            if (restored != null) {
                activeSession = restored
            }
        }
    }

    val currentSession = activeSession
    if (currentSession == null) {
        StudyLockTheme(
            darkTheme = false,
            language = authScreenLanguage
        ) {
            AuthFlowScreen(
                authRepository = authRepository,
                language = authScreenLanguage,
                onLanguageChange = { authScreenLanguage = it },
                onAuthenticated = { signedIn ->
                    activeSession = signedIn
                }
            )
        }
    } else {
        // Strict per-account ViewModel isolation via key(currentSession.uid)
        key(currentSession.uid) {
            val viewModel: StudyLockViewModel = viewModel(
                key = "studylock_vm_${currentSession.uid}",
                factory = StudyLockViewModel.factory(application, currentSession)
            )
            StudyLockApp(
                viewModel = viewModel,
                onUpdateProfilePhoto = { newPhotoPath ->
                    scope.launch {
                        val updated = authRepository.updateProfilePhoto(currentSession.uid, newPhotoPath)
                        if (updated != null) {
                            activeSession = updated
                            viewModel.updateAccountSession(updated)
                        }
                    }
                },
                onUpdateFullName = { newName ->
                    scope.launch {
                        val updated = authRepository.updateFullName(currentSession.uid, newName)
                        if (updated != null) {
                            activeSession = updated
                            viewModel.updateAccountSession(updated)
                        }
                    }
                },
                onLogout = {
                    scope.launch {
                        authRepository.logout(context)
                        activeSession = null
                    }
                }
            )
        }
    }
}
