package com.example.ai

import com.example.data.local.AdPlatformConfigEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PromotionControlEntity
import com.example.data.local.VideoEntity
import com.example.data.local.WatchEventEntity
import com.example.data.repository.OwnerIntelligenceEngine
import com.example.model.AudienceType
import com.example.model.ContentType
import com.example.model.PublishStatus
import com.example.ui.screens.isPubliclyVisible

private const val PLAYLIST_ORDER_PREFIX = "<!--YDVD_ORDER:"
private const val PLAYLIST_ORDER_SUFFIX = "-->"
private val PLAYLIST_ORDER_REGEX = Regex("\\s*<!--YDVD_ORDER:([^-]*)-->")

fun VideoEntity.isStrictShortVideo(): Boolean = contentType == ContentType.SHORT

fun VideoEntity.isStrictLongVideo(): Boolean = contentType == ContentType.LONG

fun PlaylistEntity.cleanDescription(): String =
    description.replace(PLAYLIST_ORDER_REGEX, "").trim()

fun PlaylistEntity.orderedVideoIds(): List<String> {
    val match = PLAYLIST_ORDER_REGEX.find(description) ?: return emptyList()
    val raw = match.groupValues.getOrNull(1).orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}

fun PlaylistEntity.withOrderedVideoIds(videoIds: List<String>): PlaylistEntity {
    val cleanDesc = cleanDescription()
    val distinctIds = videoIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val encodedDesc = if (distinctIds.isEmpty()) {
        cleanDesc
    } else {
        val token = "$PLAYLIST_ORDER_PREFIX${distinctIds.joinToString(",")}$PLAYLIST_ORDER_SUFFIX"
        if (cleanDesc.isBlank()) token else "$cleanDesc\n$token"
    }
    return copy(description = encodedDesc)
}

fun PlaylistEntity.orderedVideosFrom(videos: List<VideoEntity>): List<VideoEntity> {
    val orderedIds = orderedVideoIds()
    val orderIndex = orderedIds.withIndex().associate { it.value to it.index }
    val matching = videos.filter { it.playlistId == id || it.id in orderIndex }
        .distinctBy { it.id }
    return matching.sortedWith(
        compareBy<VideoEntity>(
            { orderIndex[it.id] ?: Int.MAX_VALUE },
            { it.createdAt },
            { it.id }
        )
    )
}

object ShortsFeedEngine {

    const val DEFAULT_OTHER_CHANNEL_BATCH = 12

    fun rankShortsByViewerInterest(
        shorts: List<VideoEntity>,
        channels: List<ChannelEntity>,
        viewerWatchEvents: List<WatchEventEntity>,
        subscribedChannelIds: Set<String>,
        likedVideoIds: Set<String>,
        promoControls: List<PromotionControlEntity>,
        adConfig: AdPlatformConfigEntity,
        nowMs: Long = System.currentTimeMillis()
    ): List<VideoEntity> {
        val channelMap = channels.associateBy { it.id }
        val promoMap = promoControls.associateBy { it.targetKey }
        val videoById = shorts.associateBy { it.id }

        val categoryWatchWeight = mutableMapOf<String, Long>()
        val channelWatchWeight = mutableMapOf<String, Long>()
        viewerWatchEvents.forEach { ev ->
            val v = videoById[ev.videoId]
            val weight = ev.watchedSeconds.coerceAtLeast(1L)
            val cat = v?.category?.trim()?.lowercase().orEmpty()
            if (cat.isNotEmpty()) {
                categoryWatchWeight[cat] = (categoryWatchWeight[cat] ?: 0L) + weight
            }
            if (v != null) {
                channelWatchWeight[v.channelId] = (channelWatchWeight[v.channelId] ?: 0L) + weight
            }
        }
        val maxCatWeight = (categoryWatchWeight.values.maxOrNull() ?: 1L).coerceAtLeast(1L).toDouble()
        val newCreatorWindowMs = adConfig.newCreatorDaysThreshold.coerceAtLeast(1).toLong() * 86_400_000L

        val likedCategories = likedVideoIds.mapNotNull { videoById[it]?.category?.trim()?.lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        return shorts.distinctBy { it.id }.sortedByDescending { v ->
            val ch = channelMap[v.channelId]
            val vPromo = promoMap["VIDEO:${v.id}"]
            val chPromo = promoMap["CHANNEL:${v.channelId}"]
            if (vPromo?.isPromotionStopped == true || chPromo?.isPromotionStopped == true) {
                return@sortedByDescending -100_000.0 + (v.views * 0.01)
            }

            var score = (v.views * 0.35) + (v.likes * 1.5) + (v.shares * 2.0) + (v.completedViews * 1.2)
            if (vPromo?.isFeatured == true) score += 2500.0 + (vPromo.priorityBoost * 150.0)
            if (chPromo?.isFeatured == true) score += 1200.0

            if (adConfig.smartPromotionEnabled) {
                val catW = categoryWatchWeight[v.category.trim().lowercase()] ?: 0L
                score += (catW.toDouble() / maxCatWeight) * 800.0
            }
            if (ch != null) {
                if (adConfig.smallChannelPromotionEnabled && ch.subscriberCount <= adConfig.smallChannelMaxSubsThreshold) {
                    score += 450.0
                }
                if (adConfig.newCreatorPromotionEnabled && (nowMs - ch.createdAt) <= newCreatorWindowMs) {
                    score += 400.0
                }
                if (adConfig.growingChannelPromotionEnabled && v.createdAt >= nowMs - (14L * 86_400_000L) && v.views > 10L) {
                    score += 300.0
                }
            }
            if (adConfig.qualityVideoPromotionEnabled && v.views > 0L) {
                val retention = (v.completedViews.toDouble() / v.views.toDouble()).coerceIn(0.0, 1.0)
                score += retention * 500.0
            }
            if (v.channelId in subscribedChannelIds) {
                score += 650.0
            }
            if (v.category.trim().lowercase() in likedCategories) {
                score += 420.0
            }
            val channelHistorySecs = channelWatchWeight[v.channelId] ?: 0L
            if (channelHistorySecs > 0L) {
                score += (channelHistorySecs.coerceAtMost(600L)).toDouble() * 0.75
            }
            score
        }
    }

    fun buildSessionQueue(
        allVideos: List<VideoEntity>,
        channels: List<ChannelEntity>,
        playlists: List<PlaylistEntity>,
        selectedShortId: String?,
        viewerWatchEvents: List<WatchEventEntity>,
        subscribedChannelIds: Set<String> = emptySet(),
        likedVideoIds: Set<String> = emptySet(),
        notInterestedIds: Set<String> = emptySet(),
        familyRestrictedMode: Boolean = false,
        promoControls: List<PromotionControlEntity> = emptyList(),
        adConfig: AdPlatformConfigEntity = AdPlatformConfigEntity(id = 1),
        otherChannelBatchSize: Int = DEFAULT_OTHER_CHANNEL_BATCH,
        nowMs: Long = System.currentTimeMillis()
    ): List<VideoEntity> {
        val batchSize = otherChannelBatchSize.coerceIn(10, 15)
        val eligibleShorts = allVideos.filter { v ->
            v.isPubliclyVisible(nowMs) &&
                v.isStrictShortVideo() &&
                v.id !in notInterestedIds &&
                (!familyRestrictedMode || v.audienceType != AudienceType.ADULTS_18_PLUS)
        }
        if (eligibleShorts.isEmpty()) return emptyList()

        val rankedShorts = rankShortsByViewerInterest(
            shorts = eligibleShorts,
            channels = channels,
            viewerWatchEvents = viewerWatchEvents,
            subscribedChannelIds = subscribedChannelIds,
            likedVideoIds = likedVideoIds,
            promoControls = promoControls,
            adConfig = adConfig,
            nowMs = nowMs
        )

        val clickedShort = selectedShortId?.let { id -> eligibleShorts.firstOrNull { it.id == id } }
            ?: return rankedShorts.distinctBy { it.id }

        val primaryChannelId = clickedShort.channelId
        val result = mutableListOf<VideoEntity>()
        val seenIds = LinkedHashSet<String>()

        // Check if primary channel has any Owner-curated published Playlist containing Shorts
        val channelPlaylistsWithShorts = playlists
            .filter { it.channelId == primaryChannelId && it.visibility == PublishStatus.PUBLISHED }
            .mapNotNull { pl ->
                val orderedShorts = pl.orderedVideosFrom(eligibleShorts)
                    .filter { it.isStrictShortVideo() }
                if (orderedShorts.isNotEmpty()) pl to orderedShorts else null
            }

        if (channelPlaylistsWithShorts.isNotEmpty()) {
            // Case A: Primary channel has curated Shorts Playlist(s) -> follow Owner's exact sequential order
            val preferredPair = channelPlaylistsWithShorts.firstOrNull { (pl, shortsInPl) ->
                clickedShort.playlistId == pl.id || shortsInPl.any { it.id == clickedShort.id }
            } ?: channelPlaylistsWithShorts.first()

            val primaryPlaylistShorts = preferredPair.second
            val clickedIdx = primaryPlaylistShorts.indexOfFirst { it.id == clickedShort.id }

            if (clickedIdx >= 0) {
                primaryPlaylistShorts.drop(clickedIdx).forEach { s ->
                    if (seenIds.add(s.id)) result += s
                }
                primaryPlaylistShorts.take(clickedIdx).forEach { s ->
                    if (seenIds.add(s.id)) result += s
                }
            } else {
                if (seenIds.add(clickedShort.id)) result += clickedShort
                primaryPlaylistShorts.forEach { s ->
                    if (seenIds.add(s.id)) result += s
                }
            }

            // Include any additional curated Shorts playlists on the same channel in curated order
            channelPlaylistsWithShorts.forEach { (pl, shortsInPl) ->
                if (pl.id != preferredPair.first.id) {
                    shortsInPl.forEach { s ->
                        if (seenIds.add(s.id)) result += s
                    }
                }
            }

            // Append remaining smart-ranked discovery Shorts with zero duplicates
            rankedShorts.forEach { s ->
                if (seenIds.add(s.id)) result += s
            }
            return result
        }

        // Case B: Primary channel has NO Shorts Playlist
        // Show clicked Short first -> 10 to 15 other-channel interest Shorts -> 1 primary channel Short -> repeat without duplicates
        if (seenIds.add(clickedShort.id)) {
            result += clickedShort
        }

        val otherQueue = rankedShorts
            .filter { it.channelId != primaryChannelId && it.id !in seenIds }
            .toMutableList()
        val primaryQueue = rankedShorts
            .filter { it.channelId == primaryChannelId && it.id !in seenIds }
            .toMutableList()

        while (otherQueue.isNotEmpty() || primaryQueue.isNotEmpty()) {
            var addedOther = 0
            while (otherQueue.isNotEmpty() && addedOther < batchSize) {
                val nextOther = otherQueue.removeAt(0)
                if (seenIds.add(nextOther.id)) {
                    result += nextOther
                    addedOther++
                }
            }
            while (primaryQueue.isNotEmpty()) {
                val nextPrimary = primaryQueue.removeAt(0)
                if (seenIds.add(nextPrimary.id)) {
                    result += nextPrimary
                    break
                }
            }
        }

        return result
    }
}
