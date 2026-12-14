package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Deduplicated per-local-date study streak entry.
 * Primary key `dateKey` (`yyyy-MM-dd` in local timezone) prevents duplicate daily streak entries.
 */
@Entity(tableName = "daily_streak_records")
data class DailyStreakRecordEntity(
    @PrimaryKey val dateKey: String,
    val completedMinutes: Int,
    val dailyGoalMinutes: Int,
    val goalMet: Boolean,
    val usedRecovery: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "unlocked_achievements")
data class AchievementEntity(
    @PrimaryKey val badgeId: String,
    val unlockedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface DailyStreakDao {
    @Query("SELECT * FROM daily_streak_records ORDER BY dateKey DESC")
    fun observeAllStreakDays(): Flow<List<DailyStreakRecordEntity>>

    @Query("SELECT * FROM daily_streak_records WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getByDateKey(dateKey: String): DailyStreakRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: DailyStreakRecordEntity)
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM unlocked_achievements ORDER BY unlockedAtMillis ASC")
    fun observeAllUnlocked(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM unlocked_achievements WHERE badgeId = :badgeId LIMIT 1")
    suspend fun findById(badgeId: String): AchievementEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(achievement: AchievementEntity)
}
