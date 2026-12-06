package com.example.monetization

import com.example.data.local.*
import com.example.model.ContentType
import com.example.model.PublishStatus
import kotlin.math.max
import kotlin.math.min

enum class MonetizationTimeUnit(val code: String) {
    HOURS("HOURS"),
    MINUTES("MINUTES");

    companion object {
        fun fromCode(code: String): MonetizationTimeUnit =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: HOURS
    }
}

enum class MonetizationWindowUnit(val code: String) {
    DAYS("DAYS"),
    MONTHS("MONTHS");

    companion object {
        fun fromCode(code: String): MonetizationWindowUnit =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: MONTHS
    }
}

enum class MonetizationConditionType {
    SUBSCRIBERS,
    LONG_WATCH_TIME,
    SHORT_VIEWS,
    LIVE_DURATION,
    LIVE_VIEWERS
}

data class ConditionProgressItem(
    val type: MonetizationConditionType,
    val enabled: Boolean,
    val currentValue: Double,
    val requiredValue: Double,
    val unitCode: String,
    val progressFraction: Float,
    val remainingValue: Double,
    val isMet: Boolean
)

data class LevelEligibilityStatus(
    val level: MonetizationLevelEntity,
    val conditions: List<ConditionProgressItem>,
    val isEligible: Boolean,
    val progressFraction: Float
)

data class ChannelRealActivityMetrics(
    val validSubscribers: Int = 0,
    val validLongWatchSeconds: Long = 0L,
    val validLongWatchMinutes: Double = 0.0,
    val validLongWatchHours: Double = 0.0,
    val validShortViews: Long = 0L,
    val validLiveDurationMinutes: Double = 0.0,
    val validLiveDurationHours: Double = 0.0,
    val maxLivePeakViewers: Int = 0,
    val validLiveBroadcastCount: Int = 0,
    val excludedSpamWatchEventsCount: Int = 0,
    val excludedInvalidVideosCount: Int = 0,
    val effectiveWindowStartMs: Long = 0L
)

data class ChannelMonetizationSummary(
    val channelId: String,
    val config: MonetizationConfigEntity,
    val metrics: ChannelRealActivityMetrics,
    val enabledConditions: List<ConditionProgressItem>,
    val allGlobalConditionsMet: Boolean,
    val overallProgressFraction: Float,
    val levelStatuses: List<LevelEligibilityStatus>,
    val achievedLevelsCount: Int,
    val hasAnyEnabledCondition: Boolean,
    val computedAtMs: Long = System.currentTimeMillis()
) {
    fun conditionFor(type: MonetizationConditionType): ConditionProgressItem? =
        enabledConditions.firstOrNull { it.type == type }

    val canApplyForGlobalOrAnyLevel: Boolean
        get() = (hasAnyEnabledCondition && allGlobalConditionsMet) ||
            (config.levelsEnabled && levelStatuses.any { it.isEligible })
}

object MonetizationEngine {
    private const val DAY_MS = 86_400_000L
    private const val MIN_VALID_WATCH_SECONDS = 3L
    private const val MAX_PER_VIEWER_BURST_SECONDS = 7_200L // anti-loop cap per video/viewer without genuine diversity
    private const val MAX_SHORTS_VIEWS_PER_VIEWER_PER_VIDEO = 5

    fun computeEffectiveWindowStartMs(
        config: MonetizationConfigEntity,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        if (!config.timeWindowEnabled) return 0L
        val safeVal = config.timeWindowValue.coerceAtLeast(1).toLong()
        val unit = MonetizationWindowUnit.fromCode(config.timeWindowUnit)
        val durationMs = when (unit) {
            MonetizationWindowUnit.DAYS -> safeVal * DAY_MS
            MonetizationWindowUnit.MONTHS -> safeVal * 30L * DAY_MS
        }
        return (nowMs - durationMs).coerceAtLeast(0L)
    }

    fun computeRealActivityMetrics(
        channel: ChannelEntity,
        videos: List<VideoEntity>,
        watchEvents: List<WatchEventEntity>,
        subscriptions: List<SubscriptionEntity>,
        liveBroadcasts: List<LiveBroadcastEntity>,
        config: MonetizationConfigEntity,
        nowMs: Long = System.currentTimeMillis()
    ): ChannelRealActivityMetrics {
        val cutoffMs = computeEffectiveWindowStartMs(config, nowMs)

        // 1. Valid Subscribers: active subscription records + legitimate channel count
        val activeValidSubs = subscriptions.count { sub ->
            sub.channelId == channel.id &&
                sub.isActive &&
                sub.subscriberUserId.isNotBlank() &&
                sub.subscriberUserId != channel.ownerUserId
        }
        val validSubscribers = if (subscriptions.any { it.channelId == channel.id }) {
            max(channel.subscriberCount.coerceAtLeast(0), activeValidSubs)
        } else {
            channel.subscriberCount.coerceAtLeast(0)
        }

        // 2. Filter legitimate publicly eligible videos
        val eligibleVideos = videos.filter { v ->
            v.channelId == channel.id &&
                v.publishStatus == PublishStatus.PUBLISHED &&
                v.isApproved &&
                !v.isCopyrightFlagged &&
                !v.isDisabled &&
                !v.isArchived
        }
        val excludedInvalidVideosCount = videos.count { it.channelId == channel.id } - eligibleVideos.size
        val eligibleById = eligibleVideos.associateBy { it.id }

        // 3. Filter anti-spam WatchEvents
        var spamEventsCount = 0
        val allEventsByVideoSec = mutableMapOf<String, Long>()
        val allEventsCountByVideo = mutableMapOf<String, Long>()
        val validEventsByVideoSec = mutableMapOf<String, Long>()
        val validShortViewsByVideo = mutableMapOf<String, Long>()
        val perViewerVideoSeconds = mutableMapOf<String, Long>()
        val perViewerShortCount = mutableMapOf<String, Int>()

        for (ev in watchEvents) {
            if (ev.channelId != channel.id) continue
            allEventsByVideoSec[ev.videoId] = (allEventsByVideoSec[ev.videoId] ?: 0L) + ev.watchedSeconds.coerceAtLeast(0L)
            allEventsCountByVideo[ev.videoId] = (allEventsCountByVideo[ev.videoId] ?: 0L) + 1L

            val video = eligibleById[ev.videoId]
            if (video == null) {
                spamEventsCount++
                continue
            }
            if (ev.viewerUserId == "__paused_history__" || ev.watchedSeconds < MIN_VALID_WATCH_SECONDS) {
                spamEventsCount++
                continue
            }
            if (config.timeWindowEnabled && ev.timestamp < cutoffMs) {
                continue
            }

            val viewerKey = "${ev.videoId}::${ev.viewerUserId}"
            if (video.contentType == ContentType.LONG) {
                val capPerViewer = max(
                    MAX_PER_VIEWER_BURST_SECONDS,
                    video.durationSeconds.coerceAtLeast(60L) * 3L
                )
                val used = perViewerVideoSeconds[viewerKey] ?: 0L
                val allowedDelta = min(ev.watchedSeconds, (capPerViewer - used).coerceAtLeast(0L))
                if (allowedDelta <= 0L) {
                    spamEventsCount++
                } else {
                    perViewerVideoSeconds[viewerKey] = used + allowedDelta
                    validEventsByVideoSec[ev.videoId] = (validEventsByVideoSec[ev.videoId] ?: 0L) + allowedDelta
                }
            } else {
                val countUsed = perViewerShortCount[viewerKey] ?: 0
                if (countUsed >= MAX_SHORTS_VIEWS_PER_VIEWER_PER_VIDEO) {
                    spamEventsCount++
                } else if (ev.completed || ev.watchedSeconds >= MIN_VALID_WATCH_SECONDS) {
                    perViewerShortCount[viewerKey] = countUsed + 1
                    validShortViewsByVideo[ev.videoId] = (validShortViewsByVideo[ev.videoId] ?: 0L) + 1L
                } else {
                    spamEventsCount++
                }
            }
        }

        var validLongWatchSeconds = 0L
        var validShortViews = 0L

        for (v in eligibleVideos) {
            val inWindowSeed = !config.timeWindowEnabled || v.createdAt >= cutoffMs
            if (v.contentType == ContentType.LONG) {
                val recordedRawSec = allEventsByVideoSec[v.id] ?: 0L
                val preSeedBaselineSec = (v.watchTimeSeconds - recordedRawSec).coerceAtLeast(0L)
                val eventValidSec = validEventsByVideoSec[v.id] ?: 0L
                validLongWatchSeconds += eventValidSec + if (inWindowSeed) preSeedBaselineSec else 0L
            } else {
                val loggedCount = allEventsCountByVideo[v.id] ?: 0L
                val preSeedBaselineViews = (v.views - loggedCount).coerceAtLeast(0L)
                val eventValidViews = validShortViewsByVideo[v.id] ?: 0L
                validShortViews += eventValidViews + if (inWindowSeed) preSeedBaselineViews else 0L
            }
        }

        // 4. Valid Live Broadcasts within time window
        val eligibleLive = liveBroadcasts.filter { b ->
            if (b.channelId != channel.id) return@filter false
            val refTs = b.endedAt ?: b.startedAt
            if (config.timeWindowEnabled && refTs < cutoffMs) return@filter false
            val endMs = b.endedAt ?: nowMs
            val durMin = ((endMs - b.startedAt).coerceAtLeast(0L)) / 60_000.0
            durMin > 0.0 && (b.peakViewers >= 1 || b.viewerCount >= 1)
        }

        val totalLiveMinutes = eligibleLive.sumOf { b ->
            val endMs = b.endedAt ?: nowMs
            ((endMs - b.startedAt).coerceAtLeast(0L)) / 60_000.0
        }
        val maxPeakViewers = eligibleLive.maxOfOrNull { max(it.peakViewers, it.viewerCount) } ?: 0

        return ChannelRealActivityMetrics(
            validSubscribers = validSubscribers,
            validLongWatchSeconds = validLongWatchSeconds,
            validLongWatchMinutes = validLongWatchSeconds / 60.0,
            validLongWatchHours = validLongWatchSeconds / 3600.0,
            validShortViews = validShortViews,
            validLiveDurationMinutes = totalLiveMinutes,
            validLiveDurationHours = totalLiveMinutes / 60.0,
            maxLivePeakViewers = maxPeakViewers,
            validLiveBroadcastCount = eligibleLive.size,
            excludedSpamWatchEventsCount = spamEventsCount,
            excludedInvalidVideosCount = excludedInvalidVideosCount,
            effectiveWindowStartMs = cutoffMs
        )
    }

    fun evaluateSummary(
        channel: ChannelEntity,
        videos: List<VideoEntity>,
        watchEvents: List<WatchEventEntity>,
        subscriptions: List<SubscriptionEntity>,
        liveBroadcasts: List<LiveBroadcastEntity>,
        config: MonetizationConfigEntity,
        levels: List<MonetizationLevelEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): ChannelMonetizationSummary {
        val metrics = computeRealActivityMetrics(
            channel = channel,
            videos = videos,
            watchEvents = watchEvents,
            subscriptions = subscriptions,
            liveBroadcasts = liveBroadcasts,
            config = config,
            nowMs = nowMs
        )

        val enabledConditions = evaluateConditions(
            metrics = metrics,
            subscribersEnabled = config.subscribersEnabled,
            requiredSubscribers = config.requiredSubscribers,
            longWatchTimeEnabled = config.longWatchTimeEnabled,
            requiredLongWatchValue = config.requiredLongWatchValue,
            longWatchUnit = config.longWatchUnit,
            shortViewsEnabled = config.shortViewsEnabled,
            requiredShortViews = config.requiredShortViews,
            liveEligibilityEnabled = config.liveEligibilityEnabled,
            requiredLiveDurationValue = config.requiredLiveDurationValue,
            liveDurationUnit = config.liveDurationUnit,
            liveMinViewersEnabled = config.liveMinViewersEnabled,
            requiredLiveMinViewers = config.requiredLiveMinViewers
        )

        val hasAny = enabledConditions.isNotEmpty()
        val allMet = hasAny && enabledConditions.all { it.isMet }
        val overallProgress = if (enabledConditions.isEmpty()) 0f
        else (enabledConditions.sumOf { it.progressFraction.toDouble() } / enabledConditions.size.toDouble()).toFloat()

        val activeLevels = if (config.levelsEnabled) {
            levels.filter { it.isEnabled }.sortedWith(compareBy({ it.sortOrder }, { it.createdAtMs }))
        } else {
            emptyList()
        }

        val levelStatuses = activeLevels.map { lvl ->
            val lvlConds = evaluateConditions(
                metrics = metrics,
                subscribersEnabled = lvl.subscribersEnabled,
                requiredSubscribers = lvl.requiredSubscribers,
                longWatchTimeEnabled = lvl.longWatchTimeEnabled,
                requiredLongWatchValue = lvl.requiredLongWatchValue,
                longWatchUnit = lvl.longWatchUnit,
                shortViewsEnabled = lvl.shortViewsEnabled,
                requiredShortViews = lvl.requiredShortViews,
                liveEligibilityEnabled = lvl.liveEligibilityEnabled,
                requiredLiveDurationValue = lvl.requiredLiveDurationValue,
                liveDurationUnit = lvl.liveDurationUnit,
                liveMinViewersEnabled = lvl.liveMinViewersEnabled,
                requiredLiveMinViewers = lvl.requiredLiveMinViewers
            )
            val eligible = lvlConds.isNotEmpty() && lvlConds.all { it.isMet }
            val prog = if (lvlConds.isEmpty()) 0f
            else (lvlConds.sumOf { it.progressFraction.toDouble() } / lvlConds.size.toDouble()).toFloat()
            LevelEligibilityStatus(
                level = lvl,
                conditions = lvlConds,
                isEligible = eligible,
                progressFraction = prog
            )
        }

        return ChannelMonetizationSummary(
            channelId = channel.id,
            config = config,
            metrics = metrics,
            enabledConditions = enabledConditions,
            allGlobalConditionsMet = allMet,
            overallProgressFraction = overallProgress,
            levelStatuses = levelStatuses,
            achievedLevelsCount = levelStatuses.count { it.isEligible },
            hasAnyEnabledCondition = hasAny,
            computedAtMs = nowMs
        )
    }

    private fun evaluateConditions(
        metrics: ChannelRealActivityMetrics,
        subscribersEnabled: Boolean,
        requiredSubscribers: Int,
        longWatchTimeEnabled: Boolean,
        requiredLongWatchValue: Int,
        longWatchUnit: String,
        shortViewsEnabled: Boolean,
        requiredShortViews: Long,
        liveEligibilityEnabled: Boolean,
        requiredLiveDurationValue: Int,
        liveDurationUnit: String,
        liveMinViewersEnabled: Boolean,
        requiredLiveMinViewers: Int
    ): List<ConditionProgressItem> = buildList {
        if (subscribersEnabled) {
            val req = requiredSubscribers.coerceAtLeast(1).toDouble()
            val cur = metrics.validSubscribers.toDouble()
            add(
                ConditionProgressItem(
                    type = MonetizationConditionType.SUBSCRIBERS,
                    enabled = true,
                    currentValue = cur,
                    requiredValue = req,
                    unitCode = "SUBSCRIBERS",
                    progressFraction = (cur / req).toFloat().coerceIn(0f, 1f),
                    remainingValue = (req - cur).coerceAtLeast(0.0),
                    isMet = cur >= req
                )
            )
        }
        if (longWatchTimeEnabled) {
            val unit = MonetizationTimeUnit.fromCode(longWatchUnit)
            val cur = if (unit == MonetizationTimeUnit.MINUTES) metrics.validLongWatchMinutes else metrics.validLongWatchHours
            val req = requiredLongWatchValue.coerceAtLeast(1).toDouble()
            add(
                ConditionProgressItem(
                    type = MonetizationConditionType.LONG_WATCH_TIME,
                    enabled = true,
                    currentValue = cur,
                    requiredValue = req,
                    unitCode = unit.code,
                    progressFraction = (cur / req).toFloat().coerceIn(0f, 1f),
                    remainingValue = (req - cur).coerceAtLeast(0.0),
                    isMet = cur >= req
                )
            )
        }
        if (shortViewsEnabled) {
            val req = requiredShortViews.coerceAtLeast(1L).toDouble()
            val cur = metrics.validShortViews.toDouble()
            add(
                ConditionProgressItem(
                    type = MonetizationConditionType.SHORT_VIEWS,
                    enabled = true,
                    currentValue = cur,
                    requiredValue = req,
                    unitCode = "VIEWS",
                    progressFraction = (cur / req).toFloat().coerceIn(0f, 1f),
                    remainingValue = (req - cur).coerceAtLeast(0.0),
                    isMet = cur >= req
                )
            )
        }
        if (liveEligibilityEnabled) {
            val unit = MonetizationTimeUnit.fromCode(liveDurationUnit)
            val cur = if (unit == MonetizationTimeUnit.HOURS) metrics.validLiveDurationHours else metrics.validLiveDurationMinutes
            val req = requiredLiveDurationValue.coerceAtLeast(1).toDouble()
            add(
                ConditionProgressItem(
                    type = MonetizationConditionType.LIVE_DURATION,
                    enabled = true,
                    currentValue = cur,
                    requiredValue = req,
                    unitCode = unit.code,
                    progressFraction = (cur / req).toFloat().coerceIn(0f, 1f),
                    remainingValue = (req - cur).coerceAtLeast(0.0),
                    isMet = cur >= req
                )
            )
            if (liveMinViewersEnabled) {
                val reqViewers = requiredLiveMinViewers.coerceAtLeast(1).toDouble()
                val curViewers = metrics.maxLivePeakViewers.toDouble()
                add(
                    ConditionProgressItem(
                        type = MonetizationConditionType.LIVE_VIEWERS,
                        enabled = true,
                        currentValue = curViewers,
                        requiredValue = reqViewers,
                        unitCode = "VIEWERS",
                        progressFraction = (curViewers / reqViewers).toFloat().coerceIn(0f, 1f),
                        remainingValue = (reqViewers - curViewers).coerceAtLeast(0.0),
                        isMet = curViewers >= reqViewers
                    )
                )
            }
        }
    }

    fun buildApplicationSnapshotJson(summary: ChannelMonetizationSummary): String {
        val m = summary.metrics
        return buildString {
            append("{")
            append("\"subscribers\":").append(m.validSubscribers).append(",")
            append("\"longWatchMinutes\":").append("%.2f".format(m.validLongWatchMinutes)).append(",")
            append("\"shortValidViews\":").append(m.validShortViews).append(",")
            append("\"liveDurationMinutes\":").append("%.2f".format(m.validLiveDurationMinutes)).append(",")
            append("\"livePeakViewers\":").append(m.maxLivePeakViewers).append(",")
            append("\"allGlobalConditionsMet\":").append(summary.allGlobalConditionsMet)
            append("}")
        }
    }
}
