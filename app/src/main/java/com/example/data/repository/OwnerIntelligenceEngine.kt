package com.example.data.repository

import com.example.data.local.*
import com.example.model.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class OwnerIntelligenceEngine(
    private val dao: TuboxDao,
    private val firebaseBridge: com.example.cloud.FirestoreCloudBridge? = null
) {
    private suspend fun requireAuthorizedOwnerOrAdmin(actingUserId: String?): UserEntity {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: throw SecurityException("শুধুমাত্র App Owner বা অনুমোদিত Admin এটি পরিচালনা করতে পারবেন।")
        if (!actor.isAppOwner && !actor.isAdmin) {
            throw SecurityException("অনুমতি নেই: শুধু মালিক বা অনুমোদিত অ্যাডমিন এটি পরিবর্তন করতে পারবেন।")
        }
        return actor
    }

    fun isPlacementEnabled(config: AdPlatformConfigEntity, slot: AdPlacementSlot): Boolean = when (slot) {
        AdPlacementSlot.HOME_PAGE -> config.placementHomePageEnabled
        AdPlacementSlot.HOME_OTHER -> config.placementHomeOtherEnabled
        AdPlacementSlot.VIDEO_PLAYER_BEFORE -> config.placementPlayerBeforeEnabled
        AdPlacementSlot.VIDEO_PLAYER_MID -> config.placementPlayerMidEnabled
        AdPlacementSlot.VIDEO_PLAYER_AFTER -> config.placementPlayerAfterEnabled
        AdPlacementSlot.VIDEO_FEED -> config.placementVideoFeedEnabled
        AdPlacementSlot.LIVE_STREAM -> config.placementLiveStreamEnabled
        AdPlacementSlot.SEARCH_RESULTS -> config.placementSearchResultsEnabled
        AdPlacementSlot.CATEGORY_PAGE -> config.placementCategoryPageEnabled
        AdPlacementSlot.RELATED_VIDEOS -> config.placementRelatedVideosEnabled
        AdPlacementSlot.SIDEBAR -> config.placementSidebarEnabled
    }

    suspend fun togglePlacement(
        actingUserId: String?,
        slot: AdPlacementSlot,
        enabled: Boolean
    ): Result<AdPlatformConfigEntity> = runCatching {
        val actor = requireAuthorizedOwnerOrAdmin(actingUserId)
        val cfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
        val updated = when (slot) {
            AdPlacementSlot.HOME_PAGE -> cfg.copy(placementHomePageEnabled = enabled)
            AdPlacementSlot.HOME_OTHER -> cfg.copy(placementHomeOtherEnabled = enabled)
            AdPlacementSlot.VIDEO_PLAYER_BEFORE -> cfg.copy(placementPlayerBeforeEnabled = enabled)
            AdPlacementSlot.VIDEO_PLAYER_MID -> cfg.copy(placementPlayerMidEnabled = enabled)
            AdPlacementSlot.VIDEO_PLAYER_AFTER -> cfg.copy(placementPlayerAfterEnabled = enabled)
            AdPlacementSlot.VIDEO_FEED -> cfg.copy(placementVideoFeedEnabled = enabled)
            AdPlacementSlot.LIVE_STREAM -> cfg.copy(placementLiveStreamEnabled = enabled)
            AdPlacementSlot.SEARCH_RESULTS -> cfg.copy(placementSearchResultsEnabled = enabled)
            AdPlacementSlot.CATEGORY_PAGE -> cfg.copy(placementCategoryPageEnabled = enabled)
            AdPlacementSlot.RELATED_VIDEOS -> cfg.copy(placementRelatedVideosEnabled = enabled)
            AdPlacementSlot.SIDEBAR -> cfg.copy(placementSidebarEnabled = enabled)
        }.copy(updatedAt = System.currentTimeMillis())
        dao.upsertAdPlatformConfig(updated)
        runCatching { firebaseBridge?.syncAdPlatformConfig(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_PLACEMENT_${slot.code}_${if (enabled) "ON" else "OFF"}",
                details = "${slot.labelEn} -> ${if (enabled) "ON" else "OFF"}"
            )
        )
        updated
    }

    suspend fun savePlacementSettings(
        actingUserId: String?,
        slotStates: Map<AdPlacementSlot, Boolean>,
        deviceScope: AdPlacementDeviceScope
    ): Result<AdPlatformConfigEntity> = runCatching {
        val actor = requireAuthorizedOwnerOrAdmin(actingUserId)
        val cfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
        val updated = cfg.copy(
            placementHomePageEnabled = slotStates[AdPlacementSlot.HOME_PAGE] ?: cfg.placementHomePageEnabled,
            placementHomeOtherEnabled = slotStates[AdPlacementSlot.HOME_OTHER] ?: cfg.placementHomeOtherEnabled,
            placementPlayerBeforeEnabled = slotStates[AdPlacementSlot.VIDEO_PLAYER_BEFORE] ?: cfg.placementPlayerBeforeEnabled,
            placementPlayerMidEnabled = slotStates[AdPlacementSlot.VIDEO_PLAYER_MID] ?: cfg.placementPlayerMidEnabled,
            placementPlayerAfterEnabled = slotStates[AdPlacementSlot.VIDEO_PLAYER_AFTER] ?: cfg.placementPlayerAfterEnabled,
            placementVideoFeedEnabled = slotStates[AdPlacementSlot.VIDEO_FEED] ?: cfg.placementVideoFeedEnabled,
            placementLiveStreamEnabled = slotStates[AdPlacementSlot.LIVE_STREAM] ?: cfg.placementLiveStreamEnabled,
            placementSearchResultsEnabled = slotStates[AdPlacementSlot.SEARCH_RESULTS] ?: cfg.placementSearchResultsEnabled,
            placementCategoryPageEnabled = slotStates[AdPlacementSlot.CATEGORY_PAGE] ?: cfg.placementCategoryPageEnabled,
            placementRelatedVideosEnabled = slotStates[AdPlacementSlot.RELATED_VIDEOS] ?: cfg.placementRelatedVideosEnabled,
            placementSidebarEnabled = slotStates[AdPlacementSlot.SIDEBAR] ?: cfg.placementSidebarEnabled,
            placementDeviceScope = deviceScope.code,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdPlatformConfig(updated)
        runCatching { firebaseBridge?.syncAdPlatformConfig(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_PLACEMENT_SAVED",
                details = "Scope=${deviceScope.code}, EnabledSlots=${slotStates.count { it.value }}/${AdPlacementSlot.entries.size}"
            )
        )
        updated
    }

    suspend fun setPromotionOverride(
        actingUserId: String?,
        targetType: String,
        targetId: String,
        isFeatured: Boolean,
        isPromotionStopped: Boolean,
        promotionCategory: String = "SMART",
        priorityBoost: Int = 1
    ): Result<PromotionControlEntity> = runCatching {
        val actor = requireAuthorizedOwnerOrAdmin(actingUserId)
        val key = "${targetType.uppercase()}:$targetId"
        val entity = PromotionControlEntity(
            targetKey = key,
            targetType = targetType.uppercase(),
            targetId = targetId,
            isFeatured = isFeatured,
            isPromotionStopped = isPromotionStopped,
            promotionCategory = promotionCategory,
            priorityBoost = priorityBoost.coerceIn(1, 10),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertPromotionControl(entity)
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "promolog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = if (isPromotionStopped) "PROMOTION_STOPPED" else "PROMOTION_UPDATED",
                details = "$key • Featured=$isFeatured • Stopped=$isPromotionStopped • Cat=$promotionCategory"
            )
        )
        entity
    }

    fun rankVideosWithPromotion(
        videos: List<VideoEntity>,
        channels: List<ChannelEntity>,
        viewerWatchEvents: List<WatchEventEntity>,
        promoControls: List<PromotionControlEntity>,
        adConfig: AdPlatformConfigEntity,
        nowMs: Long = System.currentTimeMillis()
    ): List<VideoEntity> {
        val channelMap = channels.associateBy { it.id }
        val promoMap = promoControls.associateBy { it.targetKey }

        // Viewer category affinity from real watch history
        val videoById = videos.associateBy { it.id }
        val categoryWatchWeight = mutableMapOf<String, Long>()
        viewerWatchEvents.forEach { ev ->
            val cat = videoById[ev.videoId]?.category?.trim()?.lowercase().orEmpty()
            if (cat.isNotEmpty()) {
                categoryWatchWeight[cat] = (categoryWatchWeight[cat] ?: 0L) + ev.watchedSeconds.coerceAtLeast(1L)
            }
        }
        val maxCatWeight = (categoryWatchWeight.values.maxOrNull() ?: 1L).coerceAtLeast(1L).toDouble()

        val newCreatorWindowMs = adConfig.newCreatorDaysThreshold.coerceAtLeast(1).toLong() * 86_400_000L

        return videos.sortedByDescending { v ->
            val ch = channelMap[v.channelId]
            val vPromo = promoMap["VIDEO:${v.id}"]
            val chPromo = promoMap["CHANNEL:${v.channelId}"]
            if (vPromo?.isPromotionStopped == true || chPromo?.isPromotionStopped == true) {
                return@sortedByDescending -10_000.0 + (v.views * 0.01)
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
            score
        }
    }

    fun buildIntelligenceSnapshot(
        campaigns: List<AdCampaignEntity>,
        adMetrics: List<AdDailyMetricEntity>,
        videos: List<VideoEntity>,
        channels: List<ChannelEntity>,
        watchEvents: List<WatchEventEntity>,
        promoControls: List<PromotionControlEntity>,
        adConfig: AdPlatformConfigEntity,
        range: OwnerAnalyticsRange = OwnerAnalyticsRange.DAYS_30,
        nowMs: Long = System.currentTimeMillis()
    ): OwnerIntelligenceSnapshot {
        val promoMap = promoControls.associateBy { it.targetKey }
        val channelMap = channels.associateBy { it.id }

        val approvedAds = campaigns.count {
            it.status == AdCampaignStatus.APPROVED ||
                it.status == AdCampaignStatus.RUNNING ||
                it.status == AdCampaignStatus.COMPLETED
        }
        val runningAds = campaigns.count { it.status == AdCampaignStatus.RUNNING && !it.isPausedByOwner }
        val verifiedCampaigns = campaigns.filter { it.paymentVerified }
        val totalAdRevenue = verifiedCampaigns.sumOf { it.totalPriceBdt }

        val dayMs = 86_400_000L
        val dailyRevenue = verifiedCampaigns.filter { it.updatedAt >= nowMs - dayMs }.sumOf { it.totalPriceBdt }
        val weeklyRevenue = verifiedCampaigns.filter { it.updatedAt >= nowMs - (7L * dayMs) }.sumOf { it.totalPriceBdt }
        val monthlyRevenue = verifiedCampaigns.filter { it.updatedAt >= nowMs - (30L * dayMs) }.sumOf { it.totalPriceBdt }

        val totalImp = campaigns.sumOf { it.impressionsServed }
        val totalComp = campaigns.sumOf { it.completedViews }
        val totalSkips = campaigns.sumOf { it.skipsCount }
        val totalClicks = campaigns.sumOf { it.clicksCount }
        val skipRate = if (totalImp > 0L) (totalSkips * 100f / totalImp.toFloat()) else 0f
        val compRate = if (totalImp > 0L) (totalComp * 100f / totalImp.toFloat()) else 0f
        val ctr = if (totalImp > 0L) (totalClicks * 100f / totalImp.toFloat()) else 0f

        // Real Video & Audience Metrics
        val totalVideoViews = maxOf(
            videos.sumOf { it.views },
            watchEvents.size.toLong()
        )
        val activeViewers = watchEvents
            .filter { it.timestamp >= nowMs - (30L * dayMs) }
            .map { it.viewerUserId }
            .filter { it.isNotBlank() }
            .distinct()
            .size
            .let { if (it > 0) it else if (totalVideoViews > 0L) 1 else 0 }

        val totalWatchSecondsAll = maxOf(
            videos.sumOf { it.watchTimeSeconds },
            watchEvents.sumOf { it.watchedSeconds }
        )
        val avgWatchSec = if (totalVideoViews > 0L) totalWatchSecondsAll / totalVideoViews else 0L
        val totalCompletedVideoViews = maxOf(
            videos.sumOf { it.completedViews },
            watchEvents.count { it.completed }.toLong()
        )
        val avgRetention = if (totalVideoViews > 0L) {
            ((totalCompletedVideoViews.toFloat() / totalVideoViews.toFloat()) * 100f).coerceIn(0f, 100f)
        } else 0f

        // Time series built directly from watchEvents (plus video createdAt fallback if events sparse)
        val timeSeries = buildTimeSeries(watchEvents, videos, range, nowMs)

        // Category Interest Breakdown across all 11 standard categories
        val categorySlices = buildCategoryInterestSlices(videos)

        // Per-video analytics
        val recentCutoff = nowMs - (7L * dayMs)
        val recentEventsByVideo = watchEvents.filter { it.timestamp >= recentCutoff }.groupBy { it.videoId }
        val videoRows = videos.map { v ->
            val ch = channelMap[v.channelId]
            val promo = promoMap["VIDEO:${v.id}"]
            val recentEvCount = recentEventsByVideo[v.id]?.size?.toLong()
                ?: if (v.createdAt >= recentCutoff) v.views else 0L
            val retentionPct = if (v.views > 0L) ((v.completedViews.toFloat() / v.views.toFloat()) * 100f).coerceIn(0f, 100f) else 0f
            val isTrend = recentEvCount > 0L || (v.views >= 25L && v.likes >= 5L)
            VideoAnalyticsRow(
                videoId = v.id,
                title = v.title,
                channelId = v.channelId,
                channelName = ch?.name ?: "Creator",
                thumbnailUri = v.thumbnailUri,
                category = v.category.ifBlank { "Other" },
                views = v.views,
                likes = v.likes,
                shares = v.shares,
                completedViews = v.completedViews,
                watchHours = v.watchTimeSeconds / 3600.0,
                retentionPercent = retentionPct,
                recentViews = recentEvCount,
                createdAt = v.createdAt,
                isTrending = isTrend,
                isFeatured = promo?.isFeatured == true,
                isPromotionStopped = promo?.isPromotionStopped == true
            )
        }

        // Per-channel analytics
        val videosByChannel = videoRows.groupBy { it.channelId }
        val channelRows = channels.map { ch ->
            val chVids = videosByChannel[ch.id].orEmpty()
            val promo = promoMap["CHANNEL:${ch.id}"]
            val sumViews = chVids.sumOf { it.views }
            val sumRecent = chVids.sumOf { it.recentViews }
            val sumHours = chVids.sumOf { it.watchHours }
            ChannelAnalyticsRow(
                channelId = ch.id,
                channelName = ch.name,
                avatarUri = ch.avatarUri,
                category = ch.category,
                subscribers = ch.subscriberCount.toLong(),
                totalViews = sumViews,
                recentViews = sumRecent,
                watchHours = sumHours,
                earningsBdt = ch.totalEarningsBdt,
                videoCount = chVids.size,
                createdAt = ch.createdAt,
                isTrending = sumRecent > 0L || sumViews >= 20L,
                isFeatured = promo?.isFeatured == true,
                isPromotionStopped = promo?.isPromotionStopped == true
            )
        }

        val newCreatorCutoff = nowMs - (adConfig.newCreatorDaysThreshold.coerceAtLeast(1).toLong() * dayMs)
        val smartPromoted = videoRows.filter { !it.isPromotionStopped }
            .sortedByDescending { row ->
                (if (row.isFeatured) 5000L else 0L) + row.views + (row.likes * 3L) + (row.shares * 4L)
            }

        val companyRevenues = campaigns.groupBy { it.companyName.ifBlank { it.contactPersonName } }
            .map { (company, list) ->
                val imp = list.sumOf { it.impressionsServed }
                val comp = list.sumOf { it.completedViews }
                val sk = list.sumOf { it.skipsCount }
                CompanyRevenueRow(
                    companyName = company,
                    campaignsCount = list.size,
                    verifiedRevenueBdt = list.filter { it.paymentVerified }.sumOf { it.totalPriceBdt },
                    pendingRevenueBdt = list.filter { !it.paymentVerified && it.status != AdCampaignStatus.REJECTED }.sumOf { it.totalPriceBdt },
                    impressions = imp,
                    completionRatePercent = if (imp > 0L) (comp * 100f / imp.toFloat()) else 0f,
                    skipRatePercent = if (imp > 0L) (sk * 100f / imp.toFloat()) else 0f
                )
            }
            .sortedByDescending { it.verifiedRevenueBdt + it.pendingRevenueBdt }

        return OwnerIntelligenceSnapshot(
            totalApplications = campaigns.size,
            approvedAds = approvedAds,
            runningAds = runningAds,
            totalAdRevenueBdt = totalAdRevenue,
            dailyAdRevenueBdt = dailyRevenue,
            weeklyAdRevenueBdt = weeklyRevenue,
            monthlyAdRevenueBdt = monthlyRevenue,
            adSkipRatePercent = skipRate,
            adCompletionRatePercent = compRate,
            adCtrPercent = ctr,
            totalAdImpressions = totalImp,
            validAdViews = (totalImp - totalSkips).coerceAtLeast(totalComp),
            totalVideoViews = totalVideoViews,
            activeViewersCount = activeViewers,
            avgWatchTimeSeconds = avgWatchSec,
            avgRetentionPercent = avgRetention,
            timeSeries = timeSeries,
            categoryInterests = categorySlices,
            popularChannels = channelRows.sortedByDescending { it.totalViews + it.subscribers },
            trendingChannels = channelRows.sortedByDescending { it.recentViews + (if (it.isTrending) 10L else 0L) },
            popularVideos = videoRows.sortedByDescending { it.views },
            mostLikedVideos = videoRows.sortedByDescending { it.likes },
            mostSharedVideos = videoRows.sortedByDescending { it.shares },
            trendingVideos = videoRows.sortedByDescending { it.recentViews * 2L + it.likes + it.shares },
            smartPromotedVideos = smartPromoted,
            newCreatorChannels = channelRows.filter { it.createdAt >= newCreatorCutoff }.sortedByDescending { it.createdAt },
            smallChannels = channelRows.filter { it.subscribers <= adConfig.smallChannelMaxSubsThreshold }.sortedByDescending { it.recentViews + it.totalViews },
            growingChannels = channelRows.filter { it.videoCount > 0 && it.recentViews > 0L }.sortedByDescending { it.recentViews },
            companyRevenues = companyRevenues
        )
    }

    private fun buildTimeSeries(
        watchEvents: List<WatchEventEntity>,
        videos: List<VideoEntity>,
        range: OwnerAnalyticsRange,
        nowMs: Long
    ): List<ViewTimeSeriesPoint> {
        val dayMs = 86_400_000L
        return when (range) {
            OwnerAnalyticsRange.HOURS_24 -> {
                val fmt = SimpleDateFormat("HH:00", Locale.US)
                val stepMs = 4L * 3_600_000L
                (5 downTo 0).map { bucket ->
                    val end = nowMs - (bucket * stepMs)
                    val start = end - stepMs
                    val evs = watchEvents.filter { it.timestamp in start..end }
                    val vSum = evs.size.toLong() + videos.filter { it.createdAt in start..end }.sumOf { it.views }
                    val wSum = evs.sumOf { it.watchedSeconds }
                    ViewTimeSeriesPoint(fmt.format(Date(end)), vSum, wSum)
                }
            }
            OwnerAnalyticsRange.DAYS_7, OwnerAnalyticsRange.WEEKLY -> {
                val fmt = SimpleDateFormat("dd MMM", Locale.US)
                (6 downTo 0).map { d ->
                    val end = nowMs - (d * dayMs)
                    val start = end - dayMs
                    val evs = watchEvents.filter { it.timestamp in start..end }
                    val vSum = evs.size.toLong() + videos.filter { it.createdAt in start..end }.sumOf { it.views }
                    val wSum = evs.sumOf { it.watchedSeconds }
                    ViewTimeSeriesPoint(fmt.format(Date(end)), vSum, wSum)
                }
            }
            OwnerAnalyticsRange.DAYS_30 -> {
                val fmt = SimpleDateFormat("dd MMM", Locale.US)
                val stepDays = 5L
                (5 downTo 0).map { b ->
                    val end = nowMs - (b * stepDays * dayMs)
                    val start = end - (stepDays * dayMs)
                    val evs = watchEvents.filter { it.timestamp in start..end }
                    val vSum = evs.size.toLong() + videos.filter { it.createdAt in start..end }.sumOf { it.views }
                    val wSum = evs.sumOf { it.watchedSeconds }
                    ViewTimeSeriesPoint(fmt.format(Date(end)), vSum, wSum)
                }
            }
            OwnerAnalyticsRange.MONTHLY -> {
                val fmt = SimpleDateFormat("MMM yy", Locale.US)
                val monthMs = 30L * dayMs
                (5 downTo 0).map { m ->
                    val end = nowMs - (m * monthMs)
                    val start = end - monthMs
                    val evs = watchEvents.filter { it.timestamp in start..end }
                    val vSum = evs.size.toLong() + videos.filter { it.createdAt in start..end }.sumOf { it.views }
                    val wSum = evs.sumOf { it.watchedSeconds }
                    ViewTimeSeriesPoint(fmt.format(Date(end)), vSum, wSum)
                }
            }
        }
    }

    private fun buildCategoryInterestSlices(videos: List<VideoEntity>): List<CategoryInterestSlice> {
        val standardSpecs = listOf(
            Triple("Comedy", "কমেডি", 0xFF00D2FFL),
            Triple("Drama", "নাটক", 0xFFFF9F00L),
            Triple("Music", "গান", 0xFF10E070L),
            Triple("Movies", "সিনেমা", 0xFFB84DFFL),
            Triple("Education", "শিক্ষামূলক", 0xFF3B82F6L),
            Triple("Sports", "খেলাধুলা", 0xFFEF4444L),
            Triple("Cooking", "রান্না", 0xFFF59E0BL),
            Triple("Travel", "ভ্রমণ", 0xFF06B6D4L),
            Triple("Technology", "প্রযুক্তি", 0xFF8B5CF6L),
            Triple("Entertainment", "বিনোদন", 0xFFEC4899L),
            Triple("Other", "অন্যান্য", 0xFF94A3B8L)
        )

        fun mapVideoCategory(raw: String): String {
            val lower = raw.trim().lowercase()
            return when {
                lower.contains("comedy") -> "Comedy"
                lower.contains("drama") || lower.contains("natok") -> "Drama"
                lower.contains("music") || lower.contains("song") -> "Music"
                lower.contains("movie") || lower.contains("cinema") || lower.contains("film") -> "Movies"
                lower.contains("edu") || lower.contains("islamic") || lower.contains("tutorial") -> "Education"
                lower.contains("sport") || lower.contains("cricket") || lower.contains("football") -> "Sports"
                lower.contains("cook") || lower.contains("food") || lower.contains("recipe") -> "Cooking"
                lower.contains("travel") || lower.contains("vlog") -> "Travel"
                lower.contains("tech") || lower.contains("gaming") -> "Technology"
                lower.contains("entertain") -> "Entertainment"
                else -> "Other"
            }
        }

        val grouped = videos.groupBy { mapVideoCategory(it.category) }
        val totalViews = videos.sumOf { it.views }.coerceAtLeast(1L).toFloat()

        return standardSpecs.map { (en, bn, color) ->
            val list = grouped[en].orEmpty()
            val vCount = list.sumOf { it.views }
            val wSec = list.sumOf { it.watchTimeSeconds }
            val pct = if (videos.sumOf { it.views } > 0L) (vCount.toFloat() / totalViews) * 100f else 0f
            CategoryInterestSlice(
                categoryName = en,
                categoryNameBn = bn,
                views = vCount,
                watchSeconds = wSec,
                percentage = pct,
                colorHex = color
            )
        }.sortedByDescending { it.views }
    }
}
