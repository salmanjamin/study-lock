package com.example.auth

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

object AuthProviderType {
    const val GOOGLE_FIREBASE = "GOOGLE_FIREBASE"
    const val LOCAL_EMAIL = "LOCAL_EMAIL"
}

@Entity(
    tableName = "registered_accounts",
    indices = [Index(value = ["email"], unique = true)]
)
data class RegisteredAccountEntity(
    @PrimaryKey val uid: String,
    val fullName: String,
    val email: String,
    val passwordHashEncrypted: String? = null,
    val passwordSalt: String? = null,
    val recoveryHashEncrypted: String? = null,
    val recoverySalt: String? = null,
    val authProvider: String = AuthProviderType.LOCAL_EMAIL,
    val photoUri: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface RegisteredAccountDao {
    @Query("SELECT * FROM registered_accounts WHERE email = :normalizedEmail LIMIT 1")
    suspend fun findByEmail(normalizedEmail: String): RegisteredAccountEntity?

    @Query("SELECT * FROM registered_accounts WHERE uid = :uid LIMIT 1")
    suspend fun findByUid(uid: String): RegisteredAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: RegisteredAccountEntity)

    @Query(
        "UPDATE registered_accounts SET passwordHashEncrypted = :newHashEncrypted, passwordSalt = :newSalt " +
            "WHERE uid = :uid"
    )
    suspend fun updatePassword(uid: String, newHashEncrypted: String, newSalt: String)

    @Query("UPDATE registered_accounts SET fullName = :fullName WHERE uid = :uid")
    suspend fun updateFullName(uid: String, fullName: String)

    @Query("UPDATE registered_accounts SET photoUri = :photoUri WHERE uid = :uid")
    suspend fun updatePhotoUri(uid: String, photoUri: String?)
}

@Database(
    entities = [RegisteredAccountEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AccountDatabase : RoomDatabase() {
    abstract fun accountDao(): RegisteredAccountDao

    companion object {
        @Volatile
        private var instance: AccountDatabase? = null

        fun getInstance(context: Context): AccountDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AccountDatabase::class.java,
                    "study_lock_accounts_registry"
                ).build().also { instance = it }
            }
        }
    }
}
