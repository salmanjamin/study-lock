package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockerRuleDao {
    @Query("SELECT * FROM blocker_rules ORDER BY isBuiltIn DESC, createdAtMillis DESC")
    fun observeAllRules(): Flow<List<BlockerRuleEntity>>

    @Query("SELECT COUNT(*) FROM blocker_rules")
    suspend fun getRuleCount(): Int

    @Query("SELECT * FROM blocker_rules WHERE ruleKey = :ruleKey LIMIT 1")
    suspend fun findByKey(ruleKey: String): BlockerRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: BlockerRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRules(rules: List<BlockerRuleEntity>)

    @Query("UPDATE blocker_rules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setRuleEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE blocker_rules SET isEnabled = :enabled WHERE ruleKey = :ruleKey")
    suspend fun setRuleEnabledByKey(ruleKey: String, enabled: Boolean)

    @Query("UPDATE blocker_rules SET blockedAttempts = blockedAttempts + 1 WHERE ruleKey = :ruleKey")
    suspend fun incrementBlockedAttemptsByKey(ruleKey: String)

    @Query("UPDATE blocker_rules SET blockedAttempts = blockedAttempts + 1 WHERE target = :target")
    suspend fun incrementBlockedAttemptsByTarget(target: String)

    @Query("DELETE FROM blocker_rules WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomRule(id: Long)
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAtMillis DESC")
    fun observeAllSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE dateKey = :dateKey ORDER BY startedAtMillis DESC")
    fun observeSessionsForDate(dateKey: String): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY startHour ASC, startMinute ASC")
    fun observeAllSchedules(): Flow<List<ScheduleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: ScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: ScheduleEntity)

    @Query("UPDATE schedules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setScheduleEnabled(id: Long, enabled: Boolean)

    @Delete
    suspend fun deleteSchedule(schedule: ScheduleEntity)
}

@Dao
interface CustomRestrictionDao {
    @Query("SELECT * FROM custom_restrictions ORDER BY updatedAtMillis DESC")
    fun observeAllRestrictions(): Flow<List<CustomRestrictionEntity>>

    @Query("SELECT * FROM custom_restrictions ORDER BY updatedAtMillis DESC")
    suspend fun getAllRestrictionsOnce(): List<CustomRestrictionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRestriction(restriction: CustomRestrictionEntity): Long

    @Update
    suspend fun updateRestriction(restriction: CustomRestrictionEntity)

    @Query("UPDATE custom_restrictions SET isEnabled = :enabled, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun setRestrictionEnabled(id: Long, enabled: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Delete
    suspend fun deleteRestriction(restriction: CustomRestrictionEntity)
}

@Dao
interface EducationalAppDao {
    @Query("SELECT * FROM educational_whitelist ORDER BY appName ASC")
    fun observeAllWhitelisted(): Flow<List<EducationalAppEntity>>

    @Query("SELECT COUNT(*) FROM educational_whitelist")
    suspend fun getWhitelistCount(): Int

    @Query("SELECT * FROM educational_whitelist WHERE packageName = :packageName LIMIT 1")
    suspend fun findByPackage(packageName: String): EducationalAppEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertApp(app: EducationalAppEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertApps(apps: List<EducationalAppEntity>)

    @Query("DELETE FROM educational_whitelist WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface BlockedAttemptDao {
    @Query("SELECT * FROM blocked_attempts ORDER BY timestampMillis DESC LIMIT 100")
    fun observeRecentAttempts(): Flow<List<BlockedAttemptEntity>>

    @Query("SELECT COUNT(*) FROM blocked_attempts")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM blocked_attempts WHERE dateKey = :dateKey")
    suspend fun getCountForDate(dateKey: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: BlockedAttemptEntity): Long
}

@Dao
interface EducationalWebsiteDao {
    @Query("SELECT * FROM educational_websites ORDER BY label ASC")
    fun observeAllWhitelistedWebsites(): Flow<List<EducationalWebsiteEntity>>

    @Query("SELECT COUNT(*) FROM educational_websites")
    suspend fun getCount(): Int

    @Query("SELECT * FROM educational_websites WHERE domain = :domain LIMIT 1")
    suspend fun findByDomain(domain: String): EducationalWebsiteEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWebsite(site: EducationalWebsiteEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWebsites(sites: List<EducationalWebsiteEntity>)

    @Query("DELETE FROM educational_websites WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SecurityEventDao {
    @Query("SELECT * FROM security_events ORDER BY timestampMillis DESC LIMIT 60")
    fun observeRecentEvents(): Flow<List<SecurityEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: SecurityEventEntity): Long
}
