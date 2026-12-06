package com.example.model

enum class TimeFeatureCategory {
    PERSONAL_PLANNING,
    VIDEO_CONTROL,
    REPORTS_INSIGHTS
}

enum class TimeManagementFeatureKey(
    val category: TimeFeatureCategory,
    val sortOrder: Int
) {
    DAILY_ROUTINE(TimeFeatureCategory.PERSONAL_PLANNING, 1),
    STUDY_TIME(TimeFeatureCategory.PERSONAL_PLANNING, 2),
    WORK_SCHEDULE(TimeFeatureCategory.PERSONAL_PLANNING, 3),
    FOCUS_TIMER(TimeFeatureCategory.PERSONAL_PLANNING, 4),
    BREAK_REMINDER(TimeFeatureCategory.PERSONAL_PLANNING, 5),
    SLEEP_SCHEDULE(TimeFeatureCategory.PERSONAL_PLANNING, 6),
    GOAL_TRACKER(TimeFeatureCategory.PERSONAL_PLANNING, 7),
    REMINDER_SYSTEM(TimeFeatureCategory.PERSONAL_PLANNING, 8),

    DAILY_WATCH_LIMIT(TimeFeatureCategory.VIDEO_CONTROL, 9),
    SCREEN_TIME_TRACKING(TimeFeatureCategory.VIDEO_CONTROL, 10),
    EMERGENCY_OVERRIDE(TimeFeatureCategory.VIDEO_CONTROL, 11),
    MANUAL_TIME_SCHEDULE(TimeFeatureCategory.VIDEO_CONTROL, 12),
    AUTOMATIC_TIME_MANAGEMENT(TimeFeatureCategory.VIDEO_CONTROL, 13),
    AUTOMATIC_WARNING(TimeFeatureCategory.VIDEO_CONTROL, 14),
    AUTOMATIC_VIDEO_BLOCKING(TimeFeatureCategory.VIDEO_CONTROL, 15),
    AUTOMATIC_UNBLOCKING(TimeFeatureCategory.VIDEO_CONTROL, 16),

    PROGRESS_REPORT(TimeFeatureCategory.REPORTS_INSIGHTS, 17),
    DAILY_USAGE_REPORT(TimeFeatureCategory.REPORTS_INSIGHTS, 18);

    companion object {
        fun defaultAllEnabledMap(): Map<TimeManagementFeatureKey, Boolean> =
            entries.associateWith { true }
    }
}

enum class TimeItemType {
    ROUTINE,
    STUDY,
    WORK,
    GOAL,
    REMINDER,
    MANUAL_SLOT
}

enum class GoalScope {
    DAILY,
    WEEKLY,
    MONTHLY
}

enum class WatchBlockReason {
    NONE,
    DAILY_LIMIT_REACHED,
    SCHEDULED_QUIET_HOURS
}

data class WatchAccessDecision(
    val allowedToPlayVideos: Boolean = true,
    val blockReason: WatchBlockReason = WatchBlockReason.NONE,
    val shouldShowWarning: Boolean = false,
    val usedWatchSecondsToday: Long = 0L,
    val remainingWatchSecondsToday: Long = Long.MAX_VALUE,
    val dailyLimitMinutes: Int = 0,
    val overrideActive: Boolean = false,
    val overrideRemainingSeconds: Long = 0L,
    val emergencyOverrideAvailable: Boolean = false,
    val emergencyOverrideMinutes: Int = 10,
    val autoBlockingEnabled: Boolean = true,
    val autoUnblockingEnabled: Boolean = true,
    val nextUnblockEpochMs: Long = 0L
)

data class SevenDayDaySummary(
    val dateKey: String,
    val dateEpochDay: Long,
    val videoWatchSeconds: Long,
    val shortWatchSeconds: Long,
    val longWatchSeconds: Long,
    val screenTimeSeconds: Long,
    val focusMinutesCompleted: Int,
    val studyMinutesLogged: Int,
    val workMinutesLogged: Int,
    val sleepMinutesLogged: Int,
    val breaksTaken: Int,
    val routinesCompleted: Int,
    val goalsCompleted: Int,
    val totalPlannedItemsForDay: Int,
    val completedItemsForDay: Int
) {
    val completionPercent: Int
        get() {
            val denom = totalPlannedItemsForDay.coerceAtLeast(1)
            return ((completedItemsForDay * 100f) / denom).toInt().coerceIn(0, 100)
        }
}

data class SevenDayDashboardReport(
    val userId: String,
    val todayDateKey: String,
    val todayEpochDay: Long,
    val days: List<SevenDayDaySummary>,
    val archivedDaysCount: Int,
    val personalArchiveConsentEnabled: Boolean,
    val totalVideoWatchSeconds7d: Long,
    val totalScreenTimeSeconds7d: Long,
    val totalFocusMinutes7d: Int,
    val totalStudyMinutes7d: Int,
    val totalWorkMinutes7d: Int,
    val totalRoutinesCompleted7d: Int,
    val totalGoalsCompleted7d: Int,
    val overallProgressPercent: Int
)

data class FocusTimerUiState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val plannedMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val startedAtMs: Long = 0L
)
