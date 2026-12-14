package com.example.data.cloud

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val photoUri: String? = null,
    val dailyGoalMinutes: Long = 60L,
    val language: String = "en",
    val currentStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val totalStudyDays: Long = 0L,
    val totalFocusMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudStreakDay(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val completedMinutes: Long = 0L,
    val goalMinutes: Long = 60L,
    val goalMet: Boolean = false,
    val recoveryUsed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudAchievement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val badgeId: String = "",
    val unlockedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Isolated Cloud Firestore repository strictly scoped to `/users/{uid}/...` on the provisioned
 * named Firestore database (`R.string.firestore_database_id`).
 *
 * Security guarantee:
 * - Never writes personal Gemini API keys or passwords to Firestore.
 * - Fails fast unless a real Firebase-authenticated UID is active.
 */
class FirestoreSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireFirebaseUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Firebase Google user must be signed in before accessing Firestore.")
        }
        return uid
    }

    fun isCloudSyncAvailableFor(sessionUid: String): Boolean {
        val fbUid = auth.currentUser?.uid
        return !fbUid.isNullOrBlank() && fbUid == sessionUid
    }

    fun observeProfile(expectedUid: String): Flow<CloudUserProfile?> = flow {
        if (!isCloudSyncAvailableFor(expectedUid)) {
            emit(null)
            return@flow
        }
        val uid = requireFirebaseUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CloudUserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    emit(null)
                }
        )
    }

    suspend fun syncUserProfile(
        fullName: String,
        email: String,
        photoUri: String?,
        dailyGoalMinutes: Int,
        languageCode: String,
        currentStreak: Int,
        longestStreak: Int,
        totalStudyDays: Int,
        totalFocusMinutes: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        return try {
            val safeName = fullName.trim().ifBlank { "Student" }.take(100)
            val safeEmail = email.trim().take(200)
            val safeGoal = dailyGoalMinutes.coerceIn(10, 480)
            val safeLang = if (languageCode == "bn") "bn" else "en"
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = buildMap<String, Any> {
                    put("fullName", safeName)
                    put("email", safeEmail)
                    if (!photoUri.isNullOrBlank() && photoUri.length <= 500) {
                        put("photoUri", photoUri)
                    }
                    put("dailyGoalMinutes", safeGoal)
                    put("language", safeLang)
                    put("currentStreak", currentStreak.coerceIn(0, 10_000))
                    put("longestStreak", longestStreak.coerceIn(0, 10_000))
                    put("totalStudyDays", totalStudyDays.coerceIn(0, 10_000))
                    put("totalFocusMinutes", totalFocusMinutes.coerceIn(0, 10_000_000))
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("fullName", safeName)
                    put("email", safeEmail)
                    if (!photoUri.isNullOrBlank() && photoUri.length <= 500) {
                        put("photoUri", photoUri)
                    }
                    put("dailyGoalMinutes", safeGoal)
                    put("language", safeLang)
                    put("currentStreak", currentStreak.coerceIn(0, 10_000))
                    put("longestStreak", longestStreak.coerceIn(0, 10_000))
                    put("totalStudyDays", totalStudyDays.coerceIn(0, 10_000))
                    put("totalFocusMinutes", totalFocusMinutes.coerceIn(0, 10_000_000))
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncStreakDay(
        dateKey: String,
        completedMinutes: Int,
        goalMinutes: Int,
        goalMet: Boolean,
        recoveryUsed: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || !DATE_KEY_REGEX.matches(dateKey)) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("streakDays").document(dateKey)
        val path = docRef.path
        return try {
            val existing = docRef.get().await()
            val safeCompleted = completedMinutes.coerceIn(0, 1440)
            val safeGoal = goalMinutes.coerceIn(10, 480)
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "completedMinutes" to safeCompleted,
                        "goalMinutes" to safeGoal,
                        "goalMet" to goalMet,
                        "recoveryUsed" to recoveryUsed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "completedMinutes" to safeCompleted,
                        "goalMinutes" to safeGoal,
                        "goalMet" to goalMet,
                        "recoveryUsed" to recoveryUsed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncAchievement(badgeId: String, unlockedAtMillis: Long): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || badgeId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("achievements").document(badgeId)
        val path = docRef.path
        return try {
            val existing = docRef.get().await()
            if (!existing.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "badgeId" to badgeId,
                        "unlockedAtMillis" to unlockedAtMillis.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncRestrictionRule(
        ruleId: Long,
        title: String,
        restrictionType: String,
        targets: List<String>,
        enabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || ruleId <= 0L) return Result.success(Unit)
        val docId = "rule_$ruleId"
        val docRef = db.collection("users").document(uid).collection("restrictions").document(docId)
        val path = docRef.path
        return try {
            val safeTitle = title.trim().ifBlank { "Restriction" }.take(140)
            val safeType = restrictionType.trim().ifBlank { "BLOCK_FOR_DURATION" }.take(64)
            val safeTargets = targets.map { it.trim() }.filter { it.isNotEmpty() }.take(20)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "restrictionType" to safeType,
                        "targets" to safeTargets,
                        "enabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "restrictionType" to safeType,
                        "targets" to safeTargets,
                        "enabled" to enabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSyncedRestriction(ruleId: Long): Result<Unit> {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || ruleId <= 0L) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("restrictions").document("rule_$ruleId")
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    companion object {
        private val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
    }
}
