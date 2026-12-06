package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.GoalScope
import com.example.model.TimeItemType
import com.example.model.TimeManagementFeatureKey

/**
 * Owner-only feature visibility toggles.
 * Stores strictly Feature Keys + ON/OFF state. Never stores personal user routines or logs.
 */
@Entity(tableName = "owner_time_feature_config")
data class OwnerTimeFeatureConfigEntity(
    @PrimaryKey val id: Int = 1,
    val featureStatesCsv: String = TimeManagementFeatureKey.entries.joinToString(",") { "${it.name}=1" },
    val updatedByOwnerId: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Per-user Personal Time Management settings & thresholds.
 * Isolated strictly by userId. Turning Owner switches OFF hides UI without deleting this row.
 */
@Entity(tableName = "user_time_management_profiles")
data class UserTimeManagementProfileEntity(
    @PrimaryKey val userId: String,
    val dailyWatchLimitMinutes: Int = 0, // 0 = no watch limit set yet
    val warningBeforeLimitMinutes: Int = 5,
    val focusDefaultMinutes: Int = 25,
    val breakWorkIntervalMinutes: Int = 45,
    val breakStudyIntervalMinutes: Int = 30,
    val sleepBedtimeMinuteOfDay: Int = 23 * 60, // 11:00 PM
    val sleepWakeMinuteOfDay: Int = 7 * 60,     // 7:00 AM
    val sleepReminderLeadMinutes: Int = 20,
    val manualScheduleEnabled: Boolean = false,
    val manualBlockedStartMinute: Int = 22 * 60, // 10:00 PM
    val manualBlockedEndMinute: Int = 6 * 60,    // 6:00 AM
    val manualAllowedDaysCsv: String = "1,2,3,4,5,6,7", // Mon..Sun (Calendar-mapped ISO 1..7)
    val autoTimeManagementEnabled: Boolean = true,
    val emergencyOverrideDurationMinutes: Int = 10,
    val overrideExpiresAtMs: Long = 0L,
    val overrideUsedCountToday: Int = 0,
    val overrideDayKey: String = "",
    val personalArchiveConsentEnabled: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Personal user items across Daily Routine, Study Time, Work Schedule, Goals, Reminders & Custom Manual Slots.
 */
@Entity(tableName = "user_time_management_items")
data class UserTimeManagementItemEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val featureKey: TimeManagementFeatureKey,
    val itemType: TimeItemType,
    val title: String,
    val notes: String = "",
    val categoryOrSubject: String = "",
    val goalScope: GoalScope = GoalScope.DAILY,
    val startMinuteOfDay: Int = 9 * 60,
    val endMinuteOfDay: Int = 10 * 60,
    val targetMinutes: Int = 30,
    val dateKey: String,
    val dateEpochDay: Long,
    val daysOfWeekCsv: String = "1,2,3,4,5,6,7",
    val isCompleted: Boolean = false,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Rolling 7-day daily activity & screen/video time tracker (id = "${userId}_${dateKey}").
 * Idempotent per (userId, dateKey) so offline + reconnect never duplicates records.
 */
@Entity(tableName = "user_daily_time_logs")
data class UserDailyTimeLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val dateKey: String,
    val dateEpochDay: Long,
    val videoWatchSeconds: Long = 0L,
    val shortWatchSeconds: Long = 0L,
    val longWatchSeconds: Long = 0L,
    val screenTimeSeconds: Long = 0L,
    val focusMinutesCompleted: Int = 0,
    val studyMinutesLogged: Int = 0,
    val workMinutesLogged: Int = 0,
    val sleepMinutesLogged: Int = 0,
    val breaksTaken: Int = 0,
    val routinesCompleted: Int = 0,
    val goalsCompleted: Int = 0,
    val remindersTriggered: Int = 0,
    val warningShownToday: Boolean = false,
    val isArchived: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Per-user Focus Timer completed/logged sessions.
 */
@Entity(tableName = "user_focus_sessions")
data class UserFocusSessionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val dateKey: String,
    val dateEpochDay: Long,
    val plannedMinutes: Int,
    val actualSeconds: Int,
    val completed: Boolean,
    val startedAtMs: Long,
    val endedAtMs: Long
)
