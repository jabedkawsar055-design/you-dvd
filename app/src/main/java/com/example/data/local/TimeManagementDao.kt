package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.model.TimeManagementFeatureKey
import kotlinx.coroutines.flow.Flow

@Dao
interface TimeManagementDao {
    // Owner Feature Availability Config (ONLY Feature Keys + ON/OFF switches)
    @Query("SELECT * FROM owner_time_feature_config WHERE id = 1 LIMIT 1")
    fun observeOwnerFeatureConfig(): Flow<OwnerTimeFeatureConfigEntity?>

    @Query("SELECT * FROM owner_time_feature_config WHERE id = 1 LIMIT 1")
    suspend fun getOwnerFeatureConfigSync(): OwnerTimeFeatureConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOwnerFeatureConfig(config: OwnerTimeFeatureConfigEntity)

    // User Profile (strictly scoped by userId)
    @Query("SELECT * FROM user_time_management_profiles WHERE userId = :userId LIMIT 1")
    fun observeUserProfile(userId: String): Flow<UserTimeManagementProfileEntity?>

    @Query("SELECT * FROM user_time_management_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getUserProfileSync(userId: String): UserTimeManagementProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: UserTimeManagementProfileEntity)

    @Query("DELETE FROM user_time_management_profiles WHERE userId = :userId")
    suspend fun deleteUserProfile(userId: String)

    // User Items (strictly scoped by userId)
    @Query("SELECT * FROM user_time_management_items WHERE userId = :userId ORDER BY sortOrder ASC, startMinuteOfDay ASC, createdAtMs DESC")
    fun observeUserItems(userId: String): Flow<List<UserTimeManagementItemEntity>>

    @Query("SELECT * FROM user_time_management_items WHERE userId = :userId ORDER BY sortOrder ASC, startMinuteOfDay ASC, createdAtMs DESC")
    suspend fun getUserItemsSync(userId: String): List<UserTimeManagementItemEntity>

    @Query("SELECT * FROM user_time_management_items WHERE id = :itemId LIMIT 1")
    suspend fun getItemByIdSync(itemId: String): UserTimeManagementItemEntity?

    @Query("SELECT * FROM user_time_management_items WHERE userId = :userId AND featureKey = :featureKey ORDER BY sortOrder ASC, startMinuteOfDay ASC")
    suspend fun getUserItemsForFeatureSync(userId: String, featureKey: TimeManagementFeatureKey): List<UserTimeManagementItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: UserTimeManagementItemEntity)

    @Query("DELETE FROM user_time_management_items WHERE id = :itemId AND userId = :userId")
    suspend fun deleteItemForUser(itemId: String, userId: String)

    @Query("DELETE FROM user_time_management_items WHERE userId = :userId AND dateEpochDay < :minEpochDay")
    suspend fun deleteOldDatedItemsForUser(userId: String, minEpochDay: Long)

    @Query("DELETE FROM user_time_management_items WHERE userId = :userId")
    suspend fun deleteAllItemsForUser(userId: String)

    // Rolling 7-Day Daily Logs (strictly scoped by userId)
    @Query("SELECT * FROM user_daily_time_logs WHERE userId = :userId AND isArchived = 0 ORDER BY dateEpochDay DESC")
    fun observeActiveDailyLogs(userId: String): Flow<List<UserDailyTimeLogEntity>>

    @Query("SELECT * FROM user_daily_time_logs WHERE userId = :userId AND isArchived = 0 ORDER BY dateEpochDay DESC")
    suspend fun getActiveDailyLogsSync(userId: String): List<UserDailyTimeLogEntity>

    @Query("SELECT * FROM user_daily_time_logs WHERE userId = :userId AND isArchived = 1 ORDER BY dateEpochDay DESC")
    fun observeArchivedDailyLogs(userId: String): Flow<List<UserDailyTimeLogEntity>>

    @Query("SELECT * FROM user_daily_time_logs WHERE userId = :userId AND isArchived = 1 ORDER BY dateEpochDay DESC")
    suspend fun getArchivedDailyLogsSync(userId: String): List<UserDailyTimeLogEntity>

    @Query("SELECT COUNT(*) FROM user_daily_time_logs WHERE userId = :userId AND isArchived = 1")
    fun observeArchivedCount(userId: String): Flow<Int>

    @Query("SELECT * FROM user_daily_time_logs WHERE id = :logId AND userId = :userId LIMIT 1")
    suspend fun getDailyLogByIdSync(logId: String, userId: String): UserDailyTimeLogEntity?

    @Query("SELECT * FROM user_daily_time_logs WHERE userId = :userId AND dateKey = :dateKey LIMIT 1")
    fun observeDailyLogForDate(userId: String, dateKey: String): Flow<UserDailyTimeLogEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyLog(log: UserDailyTimeLogEntity)

    @Query("UPDATE user_daily_time_logs SET isArchived = 1 WHERE userId = :userId AND isArchived = 0 AND dateEpochDay < :minEpochDay")
    suspend fun archiveDailyLogsOlderThan(userId: String, minEpochDay: Long)

    @Query("DELETE FROM user_daily_time_logs WHERE userId = :userId AND isArchived = 0 AND dateEpochDay < :minEpochDay")
    suspend fun deleteActiveDailyLogsOlderThan(userId: String, minEpochDay: Long)

    @Query("DELETE FROM user_daily_time_logs WHERE userId = :userId AND isArchived = 1")
    suspend fun deleteArchivedLogsForUser(userId: String)

    @Query("DELETE FROM user_daily_time_logs WHERE userId = :userId")
    suspend fun deleteAllDailyLogsForUser(userId: String)

    // Focus Timer Sessions (strictly scoped by userId)
    @Query("SELECT * FROM user_focus_sessions WHERE userId = :userId ORDER BY startedAtMs DESC")
    fun observeFocusSessions(userId: String): Flow<List<UserFocusSessionEntity>>

    @Query("SELECT * FROM user_focus_sessions WHERE userId = :userId ORDER BY startedAtMs DESC")
    suspend fun getFocusSessionsSync(userId: String): List<UserFocusSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFocusSession(session: UserFocusSessionEntity)

    @Query("DELETE FROM user_focus_sessions WHERE userId = :userId AND dateEpochDay < :minEpochDay")
    suspend fun deleteFocusSessionsOlderThan(userId: String, minEpochDay: Long)

    @Query("DELETE FROM user_focus_sessions WHERE userId = :userId")
    suspend fun deleteAllFocusSessionsForUser(userId: String)
}
