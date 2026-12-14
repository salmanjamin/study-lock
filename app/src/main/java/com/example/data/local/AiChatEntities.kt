package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Local-only Room entity storing Personal AI Assistant chat history per user account.
 * Each user has an isolated Room database file, so chat history is never shared across accounts
 * and never uploaded to Firebase.
 */
@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val messageUuid: String,
    val isUser: Boolean,
    val text: String,
    val isError: Boolean = false,
    val unsupportedReason: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Dao
interface AiChatDao {
    @Query("SELECT * FROM ai_chat_messages ORDER BY timestampMillis ASC, id ASC")
    fun observeAllMessages(): Flow<List<AiChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: AiChatMessageEntity): Long

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAllMessages()
}
