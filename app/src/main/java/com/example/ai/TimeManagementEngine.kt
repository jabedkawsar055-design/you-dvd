package com.example.ai

import com.example.data.local.OwnerTimeFeatureConfigEntity
import com.example.data.local.UserDailyTimeLogEntity
import com.example.data.local.UserFocusSessionEntity
import com.example.data.local.UserTimeManagementItemEntity
import com.example.data.local.UserTimeManagementProfileEntity
import com.example.model.SevenDayDashboardReport
import com.example.model.SevenDayDaySummary
import com.example.model.TimeItemType
import com.example.model.TimeManagementFeatureKey
import com.example.model.WatchAccessDecision
import com.example.model.WatchBlockReason
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure deterministic engine for YOU DVD Personal Time Management & Owner Feature ON/OFF publishing.
 * API-24+ safe (uses Calendar/TimeZone rather than java.time).
 */
object TimeManagementEngine {

    const val ROLLING_DAYS_WINDOW = 7

    fun parseFeatureMap(config: OwnerTimeFeatureConfigEntity?): Map<TimeManagementFeatureKey, Boolean> {
        val raw = config?.featureStatesCsv.orEmpty()
        val parsed = mutableMapOf<TimeManagementFeatureKey, Boolean>()
        if (raw.isNotBlank()) {
            raw.split(",").forEach { token ->
                val parts = token.split("=", limit = 2)
                val keyName = parts.getOrNull(0)?.trim().orEmpty()
                val value = parts.getOrNull(1)?.trim().orEmpty()
                val key = TimeManagementFeatureKey.entries.firstOrNull { it.name == keyName }
                if (key != null) {
                    parsed[key] = value == "1" || value.equals("true", ignoreCase = true)
                }
            }
        }
        // Any newly added feature keys default to true unless explicitly toggled OFF
        return TimeManagementFeatureKey.entries.associateWith { parsed[it] ?: true }
    }

    fun serializeFeatureMap(map: Map<TimeManagementFeatureKey, Boolean>): String =
        TimeManagementFeatureKey.entries.joinToString(",") { key ->
            val enabled = map[key] ?: true
            "${key.name}=${if (enabled) "1" else "0"}"
        }

    fun epochDayFromTimestampMs(timestampMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timestampMs }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        // Compute days since 1970-01-01 using Gregorian calendar math safely
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return gregorianToEpochDay(y, m, d)
    }

    fun gregorianToEpochDay(year: Int, month1To12: Int, day1To31: Int): Long {
        var y = year.toLong()
        var m = month1To12.toLong()
        val d = day1To31.toLong()
        y -= if (m <= 2L) 1L else 0L
        val era = (if (y >= 0L) y else y - 399L) / 400L
        val yoe = y - era * 400L
        val doy = (153L * (m + if (m > 2L) -3L else 9L) + 2L) / 5L + d - 1L
        val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
        return era * 146097L + doe - 719468L
    }

    fun epochDayToDateKey(epochDay: Long): String {
        val (y, m, d) = epochDayToGregorian(epochDay)
        return "%04d-%02d-%02d".format(Locale.US, y, m, d)
    }

    fun epochDayToGregorian(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468L
        val era = (if (z >= 0L) z else z - 146096L) / 146097L
        val doe = z - era * 146097L
        val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = doy - (153L * mp + 2L) / 5L + 1L
        val m = mp + if (mp < 10L) 3L else -9L
        val finalY = y + if (m <= 2L) 1L else 0L
        return Triple(finalY.toInt(), m.toInt(), d.toInt())
    }

    fun dateKeyToEpochDay(dateKey: String): Long {
        val parts = dateKey.trim().split("-")
        if (parts.size != 3) return epochDayFromTimestampMs(System.currentTimeMillis())
        val y = parts[0].toIntOrNull() ?: return epochDayFromTimestampMs(System.currentTimeMillis())
        val m = parts[1].toIntOrNull() ?: return epochDayFromTimestampMs(System.currentTimeMillis())
        val d = parts[2].toIntOrNull() ?: return epochDayFromTimestampMs(System.currentTimeMillis())
        return gregorianToEpochDay(y, m.coerceIn(1, 12), d.coerceIn(1, 31))
    }

    fun minuteOfDayFromTimestampMs(timestampMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timestampMs }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /** Returns ISO weekday 1 (Monday) .. 7 (Sunday) */
    fun dayOfWeek1To7FromTimestampMs(timestampMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = timestampMs }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            else -> 7
        }
    }

    fun isMinuteInWindow(minuteOfDay: Int, startMinute: Int, endMinute: Int): Boolean {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        val s = ((startMinute % 1440) + 1440) % 1440
        val e = ((endMinute % 1440) + 1440) % 1440
        if (s == e) return false
        return if (s < e) {
            m in s until e
        } else {
            // Overnight range, e.g., 22:00 (1320) -> 06:00 (360)
            m >= s || m < e
        }
    }

    fun nextDayMidnightMs(nowMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun nextWindowEndMs(
        nowMs: Long,
        endMinuteOfDay: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        val currentMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val endMin = ((endMinuteOfDay % 1440) + 1440) % 1440
        cal.set(Calendar.HOUR_OF_DAY, endMin / 60)
        cal.set(Calendar.MINUTE, endMin % 60)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (endMin <= currentMin) {
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun evaluateVideoAccess(
        ownerFeatures: Map<TimeManagementFeatureKey, Boolean>,
        profile: UserTimeManagementProfileEntity?,
        todayLog: UserDailyTimeLogEntity?,
        manualBlockSlots: List<UserTimeManagementItemEntity> = emptyList(),
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): WatchAccessDecision {
        if (profile == null) return WatchAccessDecision()

        val autoManageOn = (ownerFeatures[TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT] ?: true) &&
            profile.autoTimeManagementEnabled
        val watchLimitFeatureOn = ownerFeatures[TimeManagementFeatureKey.DAILY_WATCH_LIMIT] ?: true
        val manualScheduleFeatureOn = ownerFeatures[TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE] ?: true
        val autoWarningOn = ownerFeatures[TimeManagementFeatureKey.AUTOMATIC_WARNING] ?: true
        val autoBlockOn = ownerFeatures[TimeManagementFeatureKey.AUTOMATIC_VIDEO_BLOCKING] ?: true
        val autoUnblockOn = ownerFeatures[TimeManagementFeatureKey.AUTOMATIC_UNBLOCKING] ?: true
        val emergencyFeatureOn = ownerFeatures[TimeManagementFeatureKey.EMERGENCY_OVERRIDE] ?: true

        val limitMins = if (watchLimitFeatureOn) profile.dailyWatchLimitMinutes.coerceAtLeast(0) else 0
        val limitSeconds = limitMins * 60L
        val usedSeconds = todayLog?.videoWatchSeconds?.coerceAtLeast(0L) ?: 0L
        val remainingSeconds = if (limitSeconds > 0L) (limitSeconds - usedSeconds).coerceAtLeast(0L) else Long.MAX_VALUE

        val overrideActive = emergencyFeatureOn && profile.overrideExpiresAtMs > nowMs
        val overrideRemainingSec = if (overrideActive) ((profile.overrideExpiresAtMs - nowMs) / 1000L).coerceAtLeast(0L) else 0L

        val nowMin = minuteOfDayFromTimestampMs(nowMs, timeZone)
        val todayDow = dayOfWeek1To7FromTimestampMs(nowMs, timeZone)

        var scheduleBlocked = false
        var scheduleUnblockMs = 0L

        if (manualScheduleFeatureOn && profile.manualScheduleEnabled) {
            val allowedDays = profile.manualAllowedDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
            if (allowedDays.isNotEmpty() && todayDow !in allowedDays) {
                scheduleBlocked = true
                scheduleUnblockMs = nextDayMidnightMs(nowMs, timeZone)
            } else if (isMinuteInWindow(nowMin, profile.manualBlockedStartMinute, profile.manualBlockedEndMinute)) {
                scheduleBlocked = true
                scheduleUnblockMs = nextWindowEndMs(nowMs, profile.manualBlockedEndMinute, timeZone)
            }
        }

        if (!scheduleBlocked && manualScheduleFeatureOn) {
            val activeManualSlot = manualBlockSlots.firstOrNull { slot ->
                slot.isEnabled &&
                    slot.itemType == TimeItemType.MANUAL_SLOT &&
                    (slot.daysOfWeekCsv.isBlank() || todayDow.toString() in slot.daysOfWeekCsv.split(",")) &&
                    isMinuteInWindow(nowMin, slot.startMinuteOfDay, slot.endMinuteOfDay)
            }
            if (activeManualSlot != null) {
                scheduleBlocked = true
                scheduleUnblockMs = nextWindowEndMs(nowMs, activeManualSlot.endMinuteOfDay, timeZone)
            }
        }

        val dailyLimitReached = autoManageOn && limitSeconds > 0L && usedSeconds >= limitSeconds
        val warningThresholdSec = profile.warningBeforeLimitMinutes.coerceAtLeast(1) * 60L
        val shouldWarn = autoWarningOn &&
            limitSeconds > 0L &&
            !dailyLimitReached &&
            remainingSeconds <= warningThresholdSec

        val rawBlockReason = when {
            scheduleBlocked && (autoManageOn || profile.manualScheduleEnabled) -> WatchBlockReason.SCHEDULED_QUIET_HOURS
            dailyLimitReached -> WatchBlockReason.DAILY_LIMIT_REACHED
            else -> WatchBlockReason.NONE
        }

        val shouldHardBlock = rawBlockReason != WatchBlockReason.NONE &&
            autoBlockOn &&
            !overrideActive

        val unblockAtMs = when (rawBlockReason) {
            WatchBlockReason.SCHEDULED_QUIET_HOURS -> if (autoUnblockOn) scheduleUnblockMs else 0L
            WatchBlockReason.DAILY_LIMIT_REACHED -> if (autoUnblockOn) nextDayMidnightMs(nowMs, timeZone) else 0L
            WatchBlockReason.NONE -> 0L
        }

        return WatchAccessDecision(
            allowedToPlayVideos = !shouldHardBlock,
            blockReason = if (shouldHardBlock) rawBlockReason else WatchBlockReason.NONE,
            shouldShowWarning = shouldWarn && !overrideActive,
            usedWatchSecondsToday = usedSeconds,
            remainingWatchSecondsToday = remainingSeconds,
            dailyLimitMinutes = limitMins,
            overrideActive = overrideActive,
            overrideRemainingSeconds = overrideRemainingSec,
            emergencyOverrideAvailable = emergencyFeatureOn,
            emergencyOverrideMinutes = profile.emergencyOverrideDurationMinutes.coerceIn(1, 60),
            autoBlockingEnabled = autoBlockOn,
            autoUnblockingEnabled = autoUnblockOn,
            nextUnblockEpochMs = unblockAtMs
        )
    }

    fun computeSevenDayReport(
        userId: String,
        todayEpochDay: Long,
        activeLogs: List<UserDailyTimeLogEntity>,
        items: List<UserTimeManagementItemEntity>,
        archivedCount: Int,
        personalArchiveConsent: Boolean
    ): SevenDayDashboardReport {
        val minEpoch = todayEpochDay - (ROLLING_DAYS_WINDOW - 1L)
        val logsByEpoch = activeLogs
            .filter { it.userId == userId && !it.isArchived && it.dateEpochDay in minEpoch..todayEpochDay }
            .associateBy { it.dateEpochDay }

        val itemsByEpoch = items
            .filter { it.userId == userId }
            .groupBy { it.dateEpochDay }

        val days = (0 until ROLLING_DAYS_WINDOW).map { offset ->
            val epoch = todayEpochDay - offset
            val key = epochDayToDateKey(epoch)
            val log = logsByEpoch[epoch]
            val dayItems = itemsByEpoch[epoch].orEmpty()
            val recurringOrDayItems = if (offset == 0) {
                items.filter { it.userId == userId && (it.dateEpochDay == epoch || it.itemType == TimeItemType.ROUTINE) }
            } else {
                dayItems
            }
            val totalPlanned = recurringOrDayItems.size
            val completedPlanned = recurringOrDayItems.count { it.isCompleted }

            SevenDayDaySummary(
                dateKey = key,
                dateEpochDay = epoch,
                videoWatchSeconds = log?.videoWatchSeconds ?: 0L,
                shortWatchSeconds = log?.shortWatchSeconds ?: 0L,
                longWatchSeconds = log?.longWatchSeconds ?: 0L,
                screenTimeSeconds = log?.screenTimeSeconds ?: 0L,
                focusMinutesCompleted = log?.focusMinutesCompleted ?: 0,
                studyMinutesLogged = log?.studyMinutesLogged ?: 0,
                workMinutesLogged = log?.workMinutesLogged ?: 0,
                sleepMinutesLogged = log?.sleepMinutesLogged ?: 0,
                breaksTaken = log?.breaksTaken ?: 0,
                routinesCompleted = log?.routinesCompleted ?: 0,
                goalsCompleted = log?.goalsCompleted ?: 0,
                totalPlannedItemsForDay = totalPlanned,
                completedItemsForDay = completedPlanned
            )
        }

        val totalPlannedAll = days.sumOf { it.totalPlannedItemsForDay }
        val totalCompletedAll = days.sumOf { it.completedItemsForDay }
        val overallProgress = if (totalPlannedAll > 0) {
            ((totalCompletedAll * 100f) / totalPlannedAll).toInt().coerceIn(0, 100)
        } else 0

        return SevenDayDashboardReport(
            userId = userId,
            todayDateKey = epochDayToDateKey(todayEpochDay),
            todayEpochDay = todayEpochDay,
            days = days,
            archivedDaysCount = archivedCount,
            personalArchiveConsentEnabled = personalArchiveConsent,
            totalVideoWatchSeconds7d = days.sumOf { it.videoWatchSeconds },
            totalScreenTimeSeconds7d = days.sumOf { it.screenTimeSeconds },
            totalFocusMinutes7d = days.sumOf { it.focusMinutesCompleted },
            totalStudyMinutes7d = days.sumOf { it.studyMinutesLogged },
            totalWorkMinutes7d = days.sumOf { it.workMinutesLogged },
            totalRoutinesCompleted7d = days.sumOf { it.routinesCompleted },
            totalGoalsCompleted7d = days.sumOf { it.goalsCompleted },
            overallProgressPercent = overallProgress
        )
    }

    fun buildPersonalExportJson(
        profile: UserTimeManagementProfileEntity?,
        items: List<UserTimeManagementItemEntity>,
        logs: List<UserDailyTimeLogEntity>,
        sessions: List<UserFocusSessionEntity>
    ): String {
        val root = JSONObject()
        root.put("exportedAtUtc", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date()))
        if (profile != null) {
            root.put("profile", JSONObject().apply {
                put("userId", profile.userId)
                put("dailyWatchLimitMinutes", profile.dailyWatchLimitMinutes)
                put("focusDefaultMinutes", profile.focusDefaultMinutes)
                put("sleepBedtimeMinuteOfDay", profile.sleepBedtimeMinuteOfDay)
                put("sleepWakeMinuteOfDay", profile.sleepWakeMinuteOfDay)
                put("manualScheduleEnabled", profile.manualScheduleEnabled)
                put("personalArchiveConsentEnabled", profile.personalArchiveConsentEnabled)
            })
        }
        val itemsArr = JSONArray()
        items.forEach { item ->
            itemsArr.put(JSONObject().apply {
                put("id", item.id)
                put("featureKey", item.featureKey.name)
                put("type", item.itemType.name)
                put("goalScope", item.goalScope.name)
                put("categoryOrSubject", item.categoryOrSubject)
                put("title", item.title)
                put("dateKey", item.dateKey)
                put("targetMinutes", item.targetMinutes)
                put("completed", item.isCompleted)
            })
        }
        root.put("items", itemsArr)

        val logsArr = JSONArray()
        logs.forEach { log ->
            logsArr.put(JSONObject().apply {
                put("dateKey", log.dateKey)
                put("videoWatchSeconds", log.videoWatchSeconds)
                put("screenTimeSeconds", log.screenTimeSeconds)
                put("focusMinutesCompleted", log.focusMinutesCompleted)
                put("studyMinutesLogged", log.studyMinutesLogged)
                put("workMinutesLogged", log.workMinutesLogged)
                put("routinesCompleted", log.routinesCompleted)
                put("goalsCompleted", log.goalsCompleted)
                put("isArchived", log.isArchived)
            })
        }
        root.put("dailyLogs", logsArr)
        root.put("focusSessionsCount", sessions.size)
        return root.toString(2)
    }
}
