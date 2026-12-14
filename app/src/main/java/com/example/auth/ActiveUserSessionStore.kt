package com.example.auth

import android.content.Context
import java.security.MessageDigest

data class UserAccountSession(
    val uid: String,
    val fullName: String,
    val email: String,
    val authProvider: String,
    val photoUri: String? = null
) {
    val isFirebaseGoogleUser: Boolean
        get() = authProvider == AuthProviderType.GOOGLE_FIREBASE
}

/**
 * Lightweight, synchronous session pointer stored locally so both Compose UI and background
 * Android services (AccessibilityService, Local VPN, BootRestoreReceiver) always read/write
 * exclusively within the currently signed-in user's isolated database and DataStore.
 */
object ActiveUserSessionStore {
    private const val PREFS_NAME = "study_lock_active_session_v1"
    private const val KEY_UID = "active_uid"
    private const val KEY_NAME = "active_full_name"
    private const val KEY_EMAIL = "active_email"
    private const val KEY_PROVIDER = "active_provider"
    private const val KEY_PHOTO_URI = "active_photo_uri"

    const val LEGACY_FALLBACK_UID = "default_legacy_user"

    fun loadSession(context: Context): UserAccountSession? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val uid = prefs.getString(KEY_UID, null)?.trim()
        if (uid.isNullOrBlank()) return null
        return UserAccountSession(
            uid = uid,
            fullName = prefs.getString(KEY_NAME, "")?.trim().orEmpty().ifBlank { "Student" },
            email = prefs.getString(KEY_EMAIL, "")?.trim().orEmpty(),
            authProvider = prefs.getString(KEY_PROVIDER, AuthProviderType.LOCAL_EMAIL)
                ?: AuthProviderType.LOCAL_EMAIL,
            photoUri = prefs.getString(KEY_PHOTO_URI, null)?.takeIf { it.isNotBlank() }
        )
    }

    fun currentUserIdOrNull(context: Context): String? = loadSession(context)?.uid

    fun currentUserIdOrDefault(context: Context): String =
        currentUserIdOrNull(context) ?: LEGACY_FALLBACK_UID

    fun saveSession(context: Context, session: UserAccountSession) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_UID, session.uid)
            .putString(KEY_NAME, session.fullName)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_PROVIDER, session.authProvider)
            .putString(KEY_PHOTO_URI, session.photoUri)
            .apply()
    }

    fun updatePhotoUri(context: Context, photoUri: String?) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PHOTO_URI, photoUri).apply()
    }

    fun updateFullName(context: Context, fullName: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_NAME, fullName).apply()
    }

    fun clearSession(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    /**
     * Produces a deterministic, collision-resistant filename & Keystore alias key for a given UID
     * so per-user Room DBs, DataStores, and Keystore aliases are 100% isolated and path-safe.
     */
    fun sanitizeUserKey(uid: String): String {
        val clean = uid.trim()
        if (clean.isEmpty() || clean == LEGACY_FALLBACK_UID) return "legacy"
        val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
