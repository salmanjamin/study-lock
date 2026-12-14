package com.example.blocker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.data.local.BlockReasonCode
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.UserPreferences
import com.example.ui.components.StatusBadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.StudyLockTheme

class BlockScreenActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty().ifBlank { "Distracting App" }
        val reasonCode = intent.getStringExtra(EXTRA_REASON_CODE) ?: BlockReasonCode.APP_BLOCKED
        val ruleTitle = intent.getStringExtra(EXTRA_RULE_TITLE).orEmpty()
        val todayCount = intent.getIntExtra(EXTRA_TODAY_COUNT, 0)
        val isPreview = intent.getBooleanExtra(EXTRA_IS_PREVIEW, false)

        val settingsStore = SettingsDataStore(applicationContext)

        setContent {
            val prefs by settingsStore.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            StudyLockTheme(
                darkTheme = prefs.darkMode,
                language = prefs.language
            ) {
                BackHandler {
                    if (isPreview) finish() else goToDeviceHome()
                }
                BlockScreenContent(
                    appLabel = appLabel,
                    reasonCode = reasonCode,
                    ruleTitle = ruleTitle,
                    todayCount = todayCount,
                    isPreview = isPreview,
                    onOpenStudyLock = {
                        val openMain = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        startActivity(openMain)
                        finish()
                    },
                    onGoHome = {
                        if (isPreview) finish() else goToDeviceHome()
                    }
                )
            }
        }
    }

    private fun goToDeviceHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
        finish()
    }

    companion object {
        private const val EXTRA_APP_LABEL = "extra_app_label"
        private const val EXTRA_PACKAGE_NAME = "extra_package_name"
        private const val EXTRA_REASON_CODE = "extra_reason_code"
        private const val EXTRA_RULE_TITLE = "extra_rule_title"
        private const val EXTRA_TODAY_COUNT = "extra_today_count"
        private const val EXTRA_IS_PREVIEW = "extra_is_preview"

        fun createIntent(
            context: Context,
            appLabel: String,
            packageName: String,
            reasonCode: String,
            ruleTitle: String,
            todayBlockedCount: Int,
            isPreview: Boolean = false
        ): Intent = Intent(context, BlockScreenActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_APP_LABEL, appLabel)
            putExtra(EXTRA_PACKAGE_NAME, packageName)
            putExtra(EXTRA_REASON_CODE, reasonCode)
            putExtra(EXTRA_RULE_TITLE, ruleTitle)
            putExtra(EXTRA_TODAY_COUNT, todayBlockedCount)
            putExtra(EXTRA_IS_PREVIEW, isPreview)
        }
    }
}

@Composable
private fun BlockScreenContent(
    appLabel: String,
    reasonCode: String,
    ruleTitle: String,
    todayCount: Int,
    isPreview: Boolean,
    onOpenStudyLock: () -> Unit,
    onGoHome: () -> Unit
) {
    val strings = LocalAppStrings.current
    val extended = LocalExtendedColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(extended.navyHeroStart, extended.navyHeroEnd)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = strings.brandTitle,
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }

            Text(
                text = strings.brandTitle,
                style = MaterialTheme.typography.labelLarge.copy(
                    letterSpacing = 2.sp
                ),
                color = Color.White.copy(alpha = 0.78f)
            )

            Text(
                text = appLabel,
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("block_screen_app_label")
            )

            StatusPill(
                label = localizedBlockReason(reasonCode, strings),
                tone = StatusBadgeTone.WARNING
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.tagline,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    if (ruleTitle.isNotBlank()) {
                        Text(
                            text = ruleTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    }
                    if (todayCount > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.blockedAttempts,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Text(
                                text = todayCount.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onOpenStudyLock,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = extended.navyHeroStart
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("block_screen_open_study_lock")
            ) {
                Icon(Icons.Filled.Timer, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.blockScreenReturnStudyLock, style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = onGoHome,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("block_screen_go_home")
            ) {
                Icon(Icons.Filled.Home, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPreview) strings.cancel else strings.blockScreenGoHome,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

fun localizedBlockReason(code: String, strings: AppStrings): String = when (code) {
    BlockReasonCode.SCHEDULED_LOCK -> strings.blockReasonScheduled
    BlockReasonCode.DAILY_LIMIT_REACHED -> strings.blockReasonDailyLimit
    BlockReasonCode.REELS_DETECTED -> strings.blockReasonReels
    BlockReasonCode.SHORTS_DETECTED -> strings.blockReasonShorts
    BlockReasonCode.ALLOW_ONLY_EDU -> strings.blockReasonEduOnly
    BlockReasonCode.ACTIVE_FOCUS_SESSION -> strings.blockReasonFocusSession
    BlockReasonCode.WEBSITE_BLOCKED -> strings.blockReasonWebsiteBlocked
    BlockReasonCode.ADULT_SITE_BLOCKED -> strings.blockReasonAdultSiteBlocked
    BlockReasonCode.SAFE_BROWSING_BLOCKED -> strings.blockReasonSafeBrowsingBlocked
    BlockReasonCode.DAILY_VIDEO_LIMIT -> strings.blockReasonDailyVideoLimit
    BlockReasonCode.CONTINUOUS_VIDEO_LIMIT -> strings.blockReasonContinuousVideoLimit
    BlockReasonCode.SOCIAL_MEDIA_LIMIT -> strings.blockReasonSocialMediaLimit
    BlockReasonCode.UNINSTALL_PROTECTED -> strings.blockReasonUninstallProtected
    else -> strings.blockReasonAppBlocked
}
