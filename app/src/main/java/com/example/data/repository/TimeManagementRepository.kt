package com.example.data.repository

import com.example.ai.TimeManagementEngine
import com.example.cloud.FirestoreCloudBridge
import com.example.data.local.OwnerTimeFeatureConfigEntity
import com.example.data.local.TimeManagementDao
import com.example.data.local.TuboxDao
import com.example.data.local.UserDailyTimeLogEntity
import com.example.data.local.UserFocusSessionEntity
import com.example.data.local.UserTimeManagementItemEntity
import com.example.data.local.UserTimeManagementProfileEntity
import com.example.model.GoalScope
import com.example.model.SevenDayDashboardReport
import com.example.model.TimeItemType
import com.example.model.TimeManagementFeatureKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class TimeManagementRepository(
    private val tmDao: TimeManagementDao,
    private val tuboxDao: TuboxDao,
    private val notifier: TuboxNotificationHelper? = null,
    private val firebaseBridge: FirestoreCloudBridge? = null
) {
    val ownerFeatureConfig: Flow<OwnerTimeFeatureConfigEntity> =
        tmDao.observeOwnerFeatureConfig().map { it ?: OwnerTimeFeatureConfigEntity(id = 1) }

    val ownerFeatureMap: Flow<Map<TimeManagementFeatureKey, Boolean>> =
        ownerFeatureConfig.map { TimeManagementEngine.parseFeatureMap(it) }

    fun observeUserProfile(userId: String): Flow<UserTimeManagementProfileEntity> =
        tmDao.observeUserProfile(userId).map { it ?: UserTimeManagementProfileEntity(userId = userId) }

    fun observeUserItems(userId: String): Flow<List<UserTimeManagementItemEntity>> =
        tmDao.observeUserItems(userId)

    fun observeActiveDailyLogs(userId: String): Flow<List<UserDailyTimeLogEntity>> =
        tmDao.observeActiveDailyLogs(userId)

    fun observeArchivedDailyLogs(userId: String): Flow<List<UserDailyTimeLogEntity>> =
        tmDao.observeArchivedDailyLogs(userId)

    fun observeFocusSessions(userId: String): Flow<List<UserFocusSessionEntity>> =
        tmDao.observeFocusSessions(userId)

    fun observeSevenDayReport(
        userId: String,
        todayEpochDayProvider: () -> Long = { TimeManagementEngine.epochDayFromTimestampMs(System.currentTimeMillis()) }
    ): Flow<SevenDayDashboardReport> = combine(
        observeUserProfile(userId),
        observeActiveDailyLogs(userId),
        observeUserItems(userId),
        tmDao.observeArchivedCount(userId)
    ) { profile, logs, items, archivedCount ->
        TimeManagementEngine.computeSevenDayReport(
            userId = userId,
            todayEpochDay = todayEpochDayProvider(),
            activeLogs = logs,
            items = items,
            archivedCount = archivedCount,
            personalArchiveConsent = profile.personalArchiveConsentEnabled
        )
    }

    /**
     * Strict Owner-only control: ONLY the App Owner (isAppOwner == true) can enable or disable
     * Time Management features. Neither regular users nor standard admins can mutate this.
     * Turning a feature OFF NEVER deletes saved personal user data.
     */
    suspend fun ownerSetFeatureEnabled(
        actingUserId: String,
        featureKey: TimeManagementFeatureKey,
        enabled: Boolean
    ): Result<Map<TimeManagementFeatureKey, Boolean>> {
        val actor = tuboxDao.getUserById(actingUserId)
            ?: return Result.failure(SecurityException("Owner authentication required"))
        if (!actor.isAppOwner) {
            return Result.failure(SecurityException("Only the YOU DVD App Owner can modify Time Management feature switches."))
        }
        val current = tmDao.getOwnerFeatureConfigSync() ?: OwnerTimeFeatureConfigEntity(id = 1)
        val map = TimeManagementEngine.parseFeatureMap(current).toMutableMap()
        map[featureKey] = enabled
        val updated = current.copy(
            featureStatesCsv = TimeManagementEngine.serializeFeatureMap(map),
            updatedByOwnerId = actor.id,
            updatedAtMs = System.currentTimeMillis()
        )
        tmDao.upsertOwnerFeatureConfig(updated)
        firebaseBridge?.syncOwnerTimeFeatureConfig(updated)
        return Result.success(map)
    }

    suspend fun ownerSetAllFeaturesEnabled(
        actingUserId: String,
        enableAll: Boolean
    ): Result<Map<TimeManagementFeatureKey, Boolean>> {
        val actor = tuboxDao.getUserById(actingUserId)
            ?: return Result.failure(SecurityException("Owner authentication required"))
        if (!actor.isAppOwner) {
            return Result.failure(SecurityException("Only the YOU DVD App Owner can modify Time Management feature switches."))
        }
        val map = TimeManagementFeatureKey.entries.associateWith { enableAll }
        val updated = OwnerTimeFeatureConfigEntity(
            id = 1,
            featureStatesCsv = TimeManagementEngine.serializeFeatureMap(map),
            updatedByOwnerId = actor.id,
            updatedAtMs = System.currentTimeMillis()
        )
        tmDao.upsertOwnerFeatureConfig(updated)
        firebaseBridge?.syncOwnerTimeFeatureConfig(updated)
        return Result.success(map)
    }

    suspend fun getFeatureEnabledMapSync(): Map<TimeManagementFeatureKey, Boolean> =
        TimeManagementEngine.parseFeatureMap(tmDao.getOwnerFeatureConfigSync())

    suspend fun isFeatureEnabledSync(key: TimeManagementFeatureKey): Boolean =
        getFeatureEnabledMapSync()[key] ?: true

    suspend fun ensureUserProfile(userId: String): UserTimeManagementProfileEntity {
        val cleanId = userId.trim().ifBlank { "guest_local" }
        return tmDao.getUserProfileSync(cleanId) ?: UserTimeManagementProfileEntity(userId = cleanId).also {
            tmDao.upsertUserProfile(it)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        transform: (UserTimeManagementProfileEntity) -> UserTimeManagementProfileEntity
    ): UserTimeManagementProfileEntity {
        val cleanId = userId.trim().ifBlank { "guest_local" }
        val current = ensureUserProfile(cleanId)
        val next = transform(current).copy(userId = cleanId, updatedAtMs = System.currentTimeMillis())
        tmDao.upsertUserProfile(next)
        if (cleanId != "guest_local") {
            firebaseBridge?.syncUserTimeProfile(next)
        }
        return next
    }

    suspend fun upsertUserItem(
        requestingUserId: String,
        featureKey: TimeManagementFeatureKey,
        itemType: TimeItemType,
        title: String,
        notes: String = "",
        categoryOrSubject: String = "",
        goalScope: GoalScope = GoalScope.DAILY,
        startMinuteOfDay: Int = 9 * 60,
        endMinuteOfDay: Int = 10 * 60,
        targetMinutes: Int = 30,
        daysOfWeekCsv: String = "1,2,3,4,5,6,7",
        existingItemId: String? = null,
        isEnabled: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): Result<UserTimeManagementItemEntity> {
        val cleanUid = requestingUserId.trim().ifBlank { "guest_local" }
        if (!isFeatureEnabledSync(featureKey)) {
            return Result.failure(IllegalStateException("This feature is currently turned OFF by the app owner."))
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title cannot be empty"))
        }

        val epochDay = TimeManagementEngine.epochDayFromTimestampMs(nowMs)
        val dateKey = TimeManagementEngine.epochDayToDateKey(epochDay)

        val entity = if (!existingItemId.isNullOrBlank()) {
            val existing = tmDao.getItemByIdSync(existingItemId)
                ?: return Result.failure(IllegalArgumentException("Item not found"))
            if (existing.userId != cleanUid) {
                return Result.failure(SecurityException("Access denied: item belongs to another user"))
            }
            existing.copy(
                title = cleanTitle.take(200),
                notes = notes.trim().take(1000),
                categoryOrSubject = categoryOrSubject.trim().take(120),
                goalScope = goalScope,
                startMinuteOfDay = startMinuteOfDay.coerceIn(0, 1439),
                endMinuteOfDay = endMinuteOfDay.coerceIn(0, 1439),
                targetMinutes = targetMinutes.coerceIn(1, 1440),
                daysOfWeekCsv = daysOfWeekCsv,
                isEnabled = isEnabled,
                updatedAtMs = nowMs
            )
        } else {
            UserTimeManagementItemEntity(
                id = "tm_item_${UUID.randomUUID().toString().take(12)}",
                userId = cleanUid,
                featureKey = featureKey,
                itemType = itemType,
                title = cleanTitle.take(200),
                notes = notes.trim().take(1000),
                categoryOrSubject = categoryOrSubject.trim().take(120),
                goalScope = goalScope,
                startMinuteOfDay = startMinuteOfDay.coerceIn(0, 1439),
                endMinuteOfDay = endMinuteOfDay.coerceIn(0, 1439),
                targetMinutes = targetMinutes.coerceIn(1, 1440),
                dateKey = dateKey,
                dateEpochDay = epochDay,
                daysOfWeekCsv = daysOfWeekCsv,
                isCompleted = false,
                isEnabled = isEnabled,
                createdAtMs = nowMs,
                updatedAtMs = nowMs
            )
        }

        tmDao.upsertItem(entity)
        if (cleanUid != "guest_local") {
            firebaseBridge?.syncUserTimeItem(entity)
        }
        return Result.success(entity)
    }

    suspend fun toggleItemCompleted(
        requestingUserId: String,
        itemId: String,
        completed: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Result<UserTimeManagementItemEntity> {
        val cleanUid = requestingUserId.trim().ifBlank { "guest_local" }
        val existing = tmDao.getItemByIdSync(itemId)
            ?: return Result.failure(IllegalArgumentException("Item not found"))
        if (existing.userId != cleanUid) {
            return Result.failure(SecurityException("Access denied: cannot modify another user's item"))
        }
        if (!isFeatureEnabledSync(existing.featureKey)) {
            return Result.failure(IllegalStateException("Feature is turned OFF by owner"))
        }
        val updated = existing.copy(isCompleted = completed, updatedAtMs = nowMs)
        tmDao.upsertItem(updated)

        if (completed && !existing.isCompleted) {
            val epochDay = TimeManagementEngine.epochDayFromTimestampMs(nowMs)
            val dateKey = TimeManagementEngine.epochDayToDateKey(epochDay)
            val log = getOrCreateDailyLog(cleanUid, dateKey, epochDay, nowMs)
            val updatedLog = when (existing.itemType) {
                TimeItemType.ROUTINE -> log.copy(routinesCompleted = log.routinesCompleted + 1, updatedAtMs = nowMs)
                TimeItemType.GOAL -> log.copy(goalsCompleted = log.goalsCompleted + 1, updatedAtMs = nowMs)
                TimeItemType.STUDY -> log.copy(
                    studyMinutesLogged = log.studyMinutesLogged + existing.targetMinutes.coerceAtLeast(1),
                    updatedAtMs = nowMs
                )
                TimeItemType.WORK -> log.copy(
                    workMinutesLogged = log.workMinutesLogged + existing.targetMinutes.coerceAtLeast(1),
                    updatedAtMs = nowMs
                )
                else -> log.copy(updatedAtMs = nowMs)
            }
            tmDao.upsertDailyLog(updatedLog)
            if (cleanUid != "guest_local") {
                firebaseBridge?.syncUserDailyTimeLog(updatedLog)
            }
        }
        if (cleanUid != "guest_local") {
            firebaseBridge?.syncUserTimeItem(updated)
        }
        return Result.success(updated)
    }

    suspend fun toggleItemEnabled(
        requestingUserId: String,
        itemId: String,
        enabled: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val cleanUid = requestingUserId.trim().ifBlank { "guest_local" }
        val existing = tmDao.getItemByIdSync(itemId)
            ?: return Result.failure(IllegalArgumentException("Item not found"))
        if (existing.userId != cleanUid) {
            return Result.failure(SecurityException("Access denied: item belongs to another user"))
        }
        val updated = existing.copy(isEnabled = enabled, updatedAtMs = nowMs)
        tmDao.upsertItem(updated)
        if (cleanUid != "guest_local") {
            firebaseBridge?.syncUserTimeItem(updated)
        }
        return Result.success(Unit)
    }

    suspend fun deleteItem(
        requestingUserId: String,
        itemId: String
    ): Result<Unit> {
        val cleanUid = requestingUserId.trim().ifBlank { "guest_local" }
        val existing = tmDao.getItemByIdSync(itemId)
            ?: return Result.failure(IllegalArgumentException("Item not found"))
        if (existing.userId != cleanUid) {
            return Result.failure(SecurityException("Access denied: item belongs to another user"))
        }
        tmDao.deleteItemForUser(itemId, cleanUid)
        if (cleanUid != "guest_local") {
            firebaseBridge?.deleteUserTimeItem(itemId)
        }
        return Result.success(Unit)
    }

    suspend fun getOrCreateDailyLog(
        userId: String,
        dateKey: String,
        epochDay: Long,
        nowMs: Long = System.currentTimeMillis()
    ): UserDailyTimeLogEntity {
        val id = "${userId}_${dateKey}"
        return tmDao.getDailyLogByIdSync(id, userId) ?: UserDailyTimeLogEntity(
            id = id,
            userId = userId,
            dateKey = dateKey,
            dateEpochDay = epochDay,
            updatedAtMs = nowMs
        ).also {
            tmDao.upsertDailyLog(it)
            enforceSevenDayRollingRetention(userId, epochDay)
        }
    }

    suspend fun recordVideoWatchSeconds(
        userId: String,
        deltaSeconds: Long,
        isShort: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): UserDailyTimeLogEntity {
        val cleanUid = userId.trim().ifBlank { "guest_local" }
        val safeDelta = deltaSeconds.coerceAtLeast(0L)
        val epochDay = TimeManagementEngine.epochDayFromTimestampMs(nowMs)
        val dateKey = TimeManagementEngine.epochDayToDateKey(epochDay)
        val log = getOrCreateDailyLog(cleanUid, dateKey, epochDay, nowMs)
        if (safeDelta == 0L) return log
        val updated = log.copy(
            videoWatchSeconds = log.videoWatchSeconds + safeDelta,
            shortWatchSeconds = log.shortWatchSeconds + if (isShort) safeDelta else 0L,
            longWatchSeconds = log.longWatchSeconds + if (!isShort) safeDelta else 0L,
            updatedAtMs = nowMs
        )
        tmDao.upsertDailyLog(updated)
        if (cleanUid != "guest_local") {
            firebaseBridge?.syncUserDailyTimeLog(updated)
        }
        return updated
    }

    suspend fun recordScreenTimeSeconds(
        userId: String,
        deltaSeconds: Long,
        nowMs: Long = System.currentTimeMillis()
    ): UserDailyTimeLogEntity {
        val cleanUid = userId.trim().ifBlank { "guest_local" }
        val safeDelta = deltaSeconds.coerceAtLeast(0L)
        val epochDay = TimeManagementEngine.epochDayFromTimestampMs(nowMs)
        val dateKey = TimeManagementEngine.epochDayToDateKey(epochDay)
        val log = getOrCreateDailyLog(cleanUid, dateKey, epochDay, nowMs)
        if (safeDelta == 0L) return log
        val updated = log.copy(
            screenTimeSeconds = log.screenTimeSeconds + safeDelta,
            updatedAtMs = nowMs
        )
        tmDao.upsertDailyLog(updated)
        if (cleanUid != "guest_local") {
            firebaseBridge?.syncUserDailyTimeLog(updated)
        }
        return updated
    }

    suspend fun recordFocusSession(
        userId: String,
        plannedMinutes: Int,
        actualSeconds: Int,
        completed: Boolean,
        startedAtMs: Long,
        endedAtMs: Long = System.currentTimeMillis()
    ): Result<UserFocusSessionEntity> {
        val cleanUid = userId.trim().ifBlank { "guest_local" }
        if (!isFeatureEnabledSync(TimeManagementFeatureKey.FOCUS_TIMER)) {
            return Result.failure(IllegalStateException("Focus Timer is currently disabled by owner."))
        }
        val epochDay = TimeManagementEngine.epochDayFromTimestampMs(endedAtMs)
        val dateKey = TimeManagementEngine.epochDayToDateKey(epochDay)
        val session = UserFocusSessionEntity(
            id = "focus_${UUID.randomUUID().toString().take(12)}",
            userId = cleanUid,
            dateKey = dateKey,
            dateEpochDay = epochDay,
            plannedMinutes = plannedMinutes.coerceIn(1, 240),
            actualSeconds = actualSeconds.coerceAtLeast(0),
            completed = completed,
            startedAtMs = startedAtMs,
            endedAtMs = endedAtMs
        )
        tmDao.upsertFocusSession(session)

        val loggedMins = (actualSeconds / 60).coerceAtLeast(if (completed) plannedMinutes else 0)
        if (loggedMins > 0) {
            val log = getOrCreateDailyLog(cleanUid, dateKey, epochDay, endedAtMs)
            val updatedLog = log.copy(
                focusMinutesCompleted = log.focusMinutesCompleted + loggedMins,
                updatedAtMs = endedAtMs
            )
            tmDao.upsertDailyLog(updatedLog)
            if (cleanUid != "guest_local") {
                firebaseBridge?.syncUserDailyTimeLog(updatedLog)
            }
        }
        if (cleanUid != "guest_local") {
            firebaseBridge?.syncUserFocusSession(session)
        }
        return Result.success(session)
    }

    suspend fun logBreakTaken(userId: String, nowMs: Long = System.currentTimeMillis()) {
        val cleanUid = userId.trim().ifBlank { "guest_local" }
        val epochDay = TimeManagementEngine.epochDayFromTimestampMs(nowMs)
        val dateKey = TimeManagementEngine.epochDayToDateKey(epochDay)
        val log = getOrCreateDailyLog(cleanUid, dateKey, epochDay, nowMs)
        val updated = log.copy(breaksTaken = log.breaksTaken + 1, updatedAtMs = nowMs)
        tmDao.upsertDailyLog(updated)
        if (cleanUid != "guest_local") {
            firebaseBridge?.syncUserDailyTimeLog(updated)
        }
    }

    suspend fun activateEmergencyOverride(
        userId: String,
        extraMinutes: Int? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Result<UserTimeManagementProfileEntity> {
        val cleanUid = userId.trim().ifBlank { "guest_local" }
        if (!isFeatureEnabledSync(TimeManagementFeatureKey.EMERGENCY_OVERRIDE)) {
            return Result.failure(IllegalStateException("Emergency Override is turned OFF by owner."))
        }
        val profile = ensureUserProfile(cleanUid)
        val durationMin = (extraMinutes ?: profile.emergencyOverrideDurationMinutes).coerceIn(1, 60)
        val dateKey = TimeManagementEngine.epochDayToDateKey(TimeManagementEngine.epochDayFromTimestampMs(nowMs))
        val todayCount = if (profile.overrideDayKey == dateKey) profile.overrideUsedCountToday + 1 else 1
        val next = updateUserProfile(cleanUid) {
            it.copy(
                emergencyOverrideDurationMinutes = durationMin,
                overrideExpiresAtMs = nowMs + durationMin * 60_000L,
                overrideUsedCountToday = todayCount,
                overrideDayKey = dateKey
            )
        }
        return Result.success(next)
    }

    suspend fun markWarningShownToday(userId: String, nowMs: Long = System.currentTimeMillis()) {
        val cleanUid = userId.trim().ifBlank { "guest_local" }
        val epochDay = TimeManagementEngine.epochDayFromTimestampMs(nowMs)
        val dateKey = TimeManagementEngine.epochDayToDateKey(epochDay)
        val log = getOrCreateDailyLog(cleanUid, dateKey, epochDay, nowMs)
        if (!log.warningShownToday) {
            tmDao.upsertDailyLog(log.copy(warningShownToday = true, updatedAtMs = nowMs))
        }
    }

    /**
     * Strictly maintains a 7-day rolling active window [todayEpochDay - 6 .. todayEpochDay].
     * On the 8th day, day-1 (and earlier) records are purged from active 7-day storage unless
     * the user explicitly opted into Personal Archive consent.
     */
    suspend fun enforceSevenDayRollingRetention(
        userId: String,
        todayEpochDay: Long = TimeManagementEngine.epochDayFromTimestampMs(System.currentTimeMillis())
    ) {
        val cleanUid = userId.trim().ifBlank { "guest_local" }
        val minKeepEpochDay = todayEpochDay - (TimeManagementEngine.ROLLING_DAYS_WINDOW - 1L)
        val profile = tmDao.getUserProfileSync(cleanUid)
        if (profile?.personalArchiveConsentEnabled == true) {
            tmDao.archiveDailyLogsOlderThan(cleanUid, minKeepEpochDay)
        } else {
            tmDao.deleteActiveDailyLogsOlderThan(cleanUid, minKeepEpochDay)
        }
        tmDao.deleteOldDatedItemsForUser(cleanUid, minKeepEpochDay)
        tmDao.deleteFocusSessionsOlderThan(cleanUid, minKeepEpochDay)
    }

    suspend fun setPersonalArchiveConsent(
        userId: String,
        consentEnabled: Boolean,
        deleteExistingArchiveIfRevoked: Boolean = false
    ): UserTimeManagementProfileEntity {
        val cleanUid = userId.trim().ifBlank { "guest_local" }
        val updated = updateUserProfile(cleanUid) { it.copy(personalArchiveConsentEnabled = consentEnabled) }
        if (!consentEnabled && deleteExistingArchiveIfRevoked) {
            tmDao.deleteArchivedLogsForUser(cleanUid)
        }
        return updated
    }

    suspend fun clearPersonalData(
        userId: String,
        includeArchive: Boolean = true
    ) {
        val cleanUid = userId.trim().ifBlank { "guest_local" }
        tmDao.deleteAllItemsForUser(cleanUid)
        tmDao.deleteAllFocusSessionsForUser(cleanUid)
        if (includeArchive) {
            tmDao.deleteAllDailyLogsForUser(cleanUid)
        } else {
            tmDao.deleteActiveDailyLogsOlderThan(cleanUid, Long.MAX_VALUE)
        }
        if (cleanUid != "guest_local") {
            firebaseBridge?.clearUserTimeData(includeArchive)
        }
    }

    suspend fun exportUserJson(userId: String): String {
        val cleanUid = userId.trim().ifBlank { "guest_local" }
        val profile = tmDao.getUserProfileSync(cleanUid)
        val items = tmDao.getUserItemsSync(cleanUid)
        val activeLogs = tmDao.getActiveDailyLogsSync(cleanUid)
        val archivedLogs = if (profile?.personalArchiveConsentEnabled == true) {
            tmDao.getArchivedDailyLogsSync(cleanUid)
        } else {
            emptyList()
        }
        val sessions = tmDao.getFocusSessionsSync(cleanUid)
        return TimeManagementEngine.buildPersonalExportJson(
            profile = profile,
            items = items,
            logs = activeLogs + archivedLogs,
            sessions = sessions
        )
    }

    fun sendNotificationIfAllowed(title: String, body: String) {
        notifier?.showLocalPush(title = title, body = body)
    }
}
