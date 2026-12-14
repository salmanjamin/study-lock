package com.example.content

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.security.TamperProtectionManager
import java.util.concurrent.ConcurrentHashMap

/**
 * Local notification helper for Video & Social Media time warning notifications.
 * Respects Android 13+ POST_NOTIFICATIONS permission and debounces warnings cleanly.
 */
object ContentProtectionNotifier {

    private const val CHANNEL_ID = "study_lock_content_warnings"
    private const val NOTIF_ID_BASE = 4300
    private const val WARNING_DEBOUNCE_MS = 10L * 60_000L

    private val lastNotifiedByType = ConcurrentHashMap<ContentWarningType, Long>()

    fun notifyWarningIfNeeded(
        context: Context,
        warning: ContentLimitEvaluation.WarningDue,
        language: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!TamperProtectionManager.isNotificationPermissionGranted(context)) return false

        val lastSent = lastNotifiedByType[warning.warningType] ?: 0L
        if (nowMillis - lastSent < WARNING_DEBOUNCE_MS) return false
        lastNotifiedByType[warning.warningType] = nowMillis

        val (title, body) = formatWarningText(warning, language)
        postNotification(
            context = context,
            notificationId = NOTIF_ID_BASE + warning.warningType.ordinal,
            title = title,
            body = body
        )
        return true
    }

    fun sendTestWarningNotification(
        context: Context,
        language: AppLanguage
    ): Boolean {
        if (!TamperProtectionManager.isNotificationPermissionGranted(context)) return false
        val title = if (language == AppLanguage.BN) {
            "স্টাডি লক ভিডিও সময় সতর্কতা"
        } else {
            "Study Lock Video Time Warning"
        }
        val body = if (language == AppLanguage.BN) {
            "ভিডিও এবং সোশ্যাল মিডিয়া সময় সতর্কতা সক্রিয় আছে। সীমার কাছাকাছি পৌঁছালে আপনাকে জানানো হবে।"
        } else {
            "Video & social time warnings are active. You will be alerted before reaching your daily or continuous limit."
        }
        postNotification(
            context = context,
            notificationId = NOTIF_ID_BASE + 99,
            title = title,
            body = body
        )
        return true
    }

    private fun formatWarningText(
        warning: ContentLimitEvaluation.WarningDue,
        language: AppLanguage
    ): Pair<String, String> {
        val remaining = (warning.limitMinutes - warning.usedMinutes).coerceAtLeast(1)
        return when (warning.warningType) {
            ContentWarningType.DAILY_VIDEO_APPROACHING -> {
                if (language == AppLanguage.BN) {
                    "দৈনিক ভিডিও সীমার কাছাকাছি" to
                        "আজ ${warning.usedMinutes} মি. / ${warning.limitMinutes} মি. ভিডিও অ্যাপ ব্যবহার হয়েছে (বাকি $remaining মি.)।"
                } else {
                    "Daily Video Limit Approaching" to
                        "Used ${warning.usedMinutes}m of your ${warning.limitMinutes}m daily video limit ($remaining min left)."
                }
            }
            ContentWarningType.CONTINUOUS_VIDEO_APPROACHING -> {
                if (language == AppLanguage.BN) {
                    "একটানা ভিডিও দেখার বিরতি নিন" to
                        "একটানা ${warning.usedMinutes} মি. ভিডিও অ্যাপ চলছে (সীমা ${warning.limitMinutes} মি.)। শিগগিরই বিরতি নিন।"
                } else {
                    "Take a Break from Video Watching" to
                        "Continuous video session at ${warning.usedMinutes}m of ${warning.limitMinutes}m limit ($remaining min left)."
                }
            }
            ContentWarningType.SOCIAL_MEDIA_APPROACHING -> {
                if (language == AppLanguage.BN) {
                    "সোশ্যাল মিডিয়া সীমার কাছাকাছি" to
                        "আজ ${warning.usedMinutes} মি. / ${warning.limitMinutes} মি. সোশ্যাল মিডিয়া ব্যবহার হয়েছে (বাকি $remaining মি.)।"
                } else {
                    "Social Media Limit Approaching" to
                        "Used ${warning.usedMinutes}m of your ${warning.limitMinutes}m daily social media limit ($remaining min left)."
                }
            }
        }
    }

    private fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Study Lock Video & Social Warnings",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when approaching daily video, continuous watching, or social media limits."
            }
            nm.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching { nm.notify(notificationId, notification) }
    }
}
