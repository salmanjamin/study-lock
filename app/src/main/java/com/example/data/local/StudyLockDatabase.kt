package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.auth.ActiveUserSessionStore
import java.util.concurrent.ConcurrentHashMap

@Database(
    entities = [
        BlockerRuleEntity::class,
        FocusSessionEntity::class,
        ScheduleEntity::class,
        CustomRestrictionEntity::class,
        EducationalAppEntity::class,
        BlockedAttemptEntity::class,
        EducationalWebsiteEntity::class,
        SecurityEventEntity::class,
        DailyStreakRecordEntity::class,
        AchievementEntity::class,
        AiChatMessageEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class StudyLockDatabase : RoomDatabase() {
    abstract fun blockerRuleDao(): BlockerRuleDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun customRestrictionDao(): CustomRestrictionDao
    abstract fun educationalAppDao(): EducationalAppDao
    abstract fun blockedAttemptDao(): BlockedAttemptDao
    abstract fun educationalWebsiteDao(): EducationalWebsiteDao
    abstract fun securityEventDao(): SecurityEventDao
    abstract fun dailyStreakDao(): DailyStreakDao
    abstract fun achievementDao(): AchievementDao
    abstract fun aiChatDao(): AiChatDao

    companion object {
        private val instances = ConcurrentHashMap<String, StudyLockDatabase>()

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_restrictions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `originalCommand` TEXT NOT NULL,
                        `restrictionType` TEXT NOT NULL,
                        `targetsCsv` TEXT NOT NULL,
                        `durationDays` INTEGER,
                        `expiresAtMillis` INTEGER,
                        `dailyLimitMinutes` INTEGER,
                        `startHour` INTEGER,
                        `startMinute` INTEGER,
                        `endHour` INTEGER,
                        `endMinute` INTEGER,
                        `daysMask` INTEGER NOT NULL,
                        `strictModeRequired` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `executionStatus` TEXT NOT NULL,
                        `executionNote` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `educational_whitelist` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `isBuiltIn` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS `index_educational_whitelist_packageName`
                    ON `educational_whitelist` (`packageName`)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `blocked_attempts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        `blockReason` TEXT NOT NULL,
                        `ruleTitle` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `educational_websites` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `isBuiltIn` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS `index_educational_websites_domain`
                    ON `educational_websites` (`domain`)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `security_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `details` TEXT NOT NULL,
                        `severity` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_streak_records` (
                        `dateKey` TEXT NOT NULL,
                        `completedMinutes` INTEGER NOT NULL,
                        `dailyGoalMinutes` INTEGER NOT NULL,
                        `goalMet` INTEGER NOT NULL,
                        `usedRecovery` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`dateKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `unlocked_achievements` (
                        `badgeId` TEXT NOT NULL,
                        `unlockedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`badgeId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_chat_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `messageUuid` TEXT NOT NULL,
                        `isUser` INTEGER NOT NULL,
                        `text` TEXT NOT NULL,
                        `isError` INTEGER NOT NULL,
                        `unsupportedReason` TEXT,
                        `timestampMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Returns the isolated Room database scoped strictly to [userId].
         * Different users never share SQLite files or rows.
         */
        fun getInstance(
            context: Context,
            userId: String = ActiveUserSessionStore.currentUserIdOrDefault(context)
        ): StudyLockDatabase {
            val safeKey = ActiveUserSessionStore.sanitizeUserKey(userId)
            val dbName = if (safeKey == "legacy") "study_lock_db" else "study_lock_u_$safeKey"
            return instances[dbName] ?: synchronized(this) {
                instances[dbName] ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudyLockDatabase::class.java,
                    dbName
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6
                    )
                    .build()
                    .also { instances[dbName] = it }
            }
        }
    }
}
