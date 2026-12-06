package com.example.ai

import com.example.data.local.*
import com.example.model.ContentType
import com.example.model.PublishStatus
import java.util.Calendar
import java.util.Locale
import java.util.UUID

data class ShortsFullScreenAdDecision(
    val shouldShowAd: Boolean,
    val ad: ShortsAdLibraryEntity? = null,
    val assignment: ShortsChannelAdAssignmentEntity? = null,
    val isSkippable: Boolean = true,
    val skipAfterSeconds: Int = 5,
    val durationSeconds: Int = 15,
    val blockedReason: String = ""
)

data class ShortsManagementAnalyticsSummary(
    val totalShortsCount: Int = 0,
    val activePublishedShortsCount: Int = 0,
    val totalShortViews: Long = 0L,
    val totalShortLikes: Long = 0L,
    val totalShortComments: Long = 0L,
    val totalAdsInLibrary: Int = 0,
    val livePublishedAdsCount: Int = 0,
    val pendingApprovalAdsCount: Int = 0,
    val activeChannelAssignmentsCount: Int = 0,
    val totalAdImpressions: Long = 0L,
    val totalAdCompletedViews: Long = 0L,
    val totalAdSkips: Long = 0L,
    val totalAdClicks: Long = 0L,
    val completionRatePercent: Float = 0f,
    val skipRatePercent: Float = 0f,
    val ctrPercent: Float = 0f,
    val topPerformingAds: List<ShortsAdLibraryEntity> = emptyList(),
    val topShorts: List<VideoEntity> = emptyList()
)

/**
 * বাংলা নোট:
 * PART 3, PART 4, PART 5, PART 9 ও PART 13 অনুযায়ী
 * বিশুদ্ধ JVM-টেস্টযোগ্য Shorts Advertisement Decision, Format, Analytics ও AI Recommendation ইঞ্জিন।
 */
object ShortsAdDecisionEngine {

    /**
     * ঘন্টা উইন্ডো যাচাই (উদাহরণ: 9..22 বা রাত 22..6 পর্যন্ত wrap-around সমর্থন)।
     */
    fun isWithinActiveHourWindow(hourOfDay: Int, startHour: Int, endHour: Int): Boolean {
        val h = hourOfDay.coerceIn(0, 23)
        val s = startHour.coerceIn(0, 23)
        val e = endHour.coerceIn(0, 23)
        return if (s <= e) h in s..e else (h >= s || h <= e)
    }

    fun currentHourOfDay(nowMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    /**
     * PART 3 ও PART 4:
     * কতগুলো Shorts দেখার পর Full Screen Ad দেখাবে, কোন চ্যানেলে কোন বিজ্ঞাপন অনুমোদিত,
     * দেশ, সময়, ডেইলি ক্যাপ ও একই বিজ্ঞাপনের সেশন পুনরাবৃত্তি যাচাই করে সিদ্ধান্ত দেয়।
     */
    fun evaluateFullScreenAdTrigger(
        config: ShortsSystemConfigEntity,
        platformAdsEnabled: Boolean,
        adsLibrary: List<ShortsAdLibraryEntity>,
        assignments: List<ShortsChannelAdAssignmentEntity>,
        currentShortChannelId: String,
        viewerCountryCode: String,
        shortsViewedSinceLastAd: Int,
        dailyAdsShownCount: Int,
        sessionAdShowCounts: Map<String, Int>,
        nowMs: Long = System.currentTimeMillis(),
        hourOfDay: Int = currentHourOfDay(nowMs)
    ): ShortsFullScreenAdDecision {
        if (!platformAdsEnabled || !config.isSystemActive || !config.effectiveViewerEnabled) {
            return ShortsFullScreenAdDecision(shouldShowAd = false, blockedReason = "Ads or Shorts system disabled")
        }
        if (!config.fmtFullScreenVideoAd) {
            return ShortsFullScreenAdDecision(shouldShowAd = false, blockedReason = "Full screen ad format disabled")
        }
        if (dailyAdsShownCount >= config.maxAdsPerUserPerDay.coerceAtLeast(1)) {
            return ShortsFullScreenAdDecision(shouldShowAd = false, blockedReason = "Daily per-user ad cap reached")
        }
        if (!isWithinActiveHourWindow(hourOfDay, config.adShowStartHour, config.adShowEndHour)) {
            return ShortsFullScreenAdDecision(shouldShowAd = false, blockedReason = "Outside scheduled ad hours")
        }

        val upperCountry = viewerCountryCode.trim().uppercase(Locale.ROOT).ifBlank { "BD" }
        val allowedGlobalCountries = config.adAllowedCountriesCsv
            .split(",")
            .map { it.trim().uppercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()
        if (allowedGlobalCountries.isNotEmpty() &&
            "ALL" !in allowedGlobalCountries &&
            upperCountry !in allowedGlobalCountries &&
            "OTHER" !in allowedGlobalCountries
        ) {
            return ShortsFullScreenAdDecision(shouldShowAd = false, blockedReason = "Country not targeted")
        }

        // চ্যানেল অনুযায়ী সক্রিয় Assignment খুঁজি (PART 4)
        val activeAssignmentsForChannel = assignments.filter { asg ->
            asg.channelId == currentShortChannelId &&
                asg.isEnabled &&
                asg.status.equals("ACTIVE", ignoreCase = true) &&
                asg.startDateMs <= nowMs &&
                asg.endDateMs > nowMs
        }
        val assignmentByAdId = activeAssignmentsForChannel.associateBy { it.adId }

        val effectiveThreshold = activeAssignmentsForChannel
            .minOfOrNull { it.frequencyAfterShorts.coerceAtLeast(1) }
            ?: config.fullScreenAdAfterShortsCount.coerceAtLeast(1)

        if (shortsViewedSinceLastAd < effectiveThreshold) {
            return ShortsFullScreenAdDecision(
                shouldShowAd = false,
                blockedReason = "Waiting for next ad interval ($shortsViewedSinceLastAd/$effectiveThreshold)"
            )
        }

        // অনুমোদিত ও প্রকাশিত বিজ্ঞাপন ফিল্টার (PART 2, PART 4, PART 5, PART 13)
        val candidates = adsLibrary.filter { ad ->
            if (!ad.ownerApproved || !ad.status.equals("PUBLISHED", ignoreCase = true)) return@filter false
            if (ad.isPaidAd && !ad.paymentVerified) return@filter false
            if (!ad.copyrightVerified || !ad.policyVerified) return@filter false
            if (ad.videoUri.isBlank()) return@filter false
            if (ad.startDateMs > nowMs || ad.endDateMs <= nowMs) return@filter false

            // ফরম্যাট অনুমোদন যাচাই
            if (!config.isFormatEnabled(ad.adFormatCode)) return@filter false
            val isFullScreenType = ad.adFormatCode.uppercase(Locale.ROOT) in setOf(
                "FULL_SCREEN_VIDEO", "SKIPPABLE", "NON_SKIPPABLE", "BRAND_PROMOTION", "APP_INSTALL_AD", "PRODUCT_AD"
            )
            if (!isFullScreenType) return@filter false

            // দেশ যাচাই
            val adCountries = ad.targetCountriesCsv
                .split(",")
                .map { it.trim().uppercase(Locale.ROOT) }
                .filter { it.isNotEmpty() }
                .toSet()
            val countryOk = adCountries.isEmpty() || "ALL" in adCountries || upperCountry in adCountries || "OTHER" in adCountries
            if (!countryOk) return@filter false

            // সেশন পুনরাবৃত্তি সীমা
            val shownInSession = sessionAdShowCounts[ad.id] ?: 0
            if (shownInSession >= config.sameAdMaxRepeatPerSession.coerceAtLeast(1)) return@filter false

            // চ্যানেল বরাদ্দ নিয়ম (PART 4: জোর করে অন্য চ্যানেলে দেখানো যাবে না)
            val hasExplicitAssignment = ad.id in assignmentByAdId
            val adTargetedChannelIds = ad.targetChannelIdsCsv
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            when (config.adAllowedChannelMode) {
                "ALL_APPROVED" -> {
                    hasExplicitAssignment ||
                        adTargetedChannelIds.isEmpty() ||
                        "ALL" in adTargetedChannelIds ||
                        currentShortChannelId in adTargetedChannelIds
                }
                else -> {
                    // ASSIGNED_ONLY (Strict): কেবল মালিক নির্ধারিত চ্যানেলেই দেখাবে
                    hasExplicitAssignment
                }
            }
        }

        val chosen = candidates
            .sortedWith(
                compareBy<ShortsAdLibraryEntity> { sessionAdShowCounts[it.id] ?: 0 }
                    .thenBy { it.impressionsCount }
                    .thenByDescending { it.updatedAtMs }
            )
            .firstOrNull()
            ?: return ShortsFullScreenAdDecision(shouldShowAd = false, blockedReason = "No eligible channel-assigned ad")

        val matchedAssignment = assignmentByAdId[chosen.id]
        val isNonSkippable = chosen.adFormatCode.equals("NON_SKIPPABLE", ignoreCase = true) ||
            (!config.fmtSkippableAd && config.fmtNonSkippableAd)
        val allowSkip = !isNonSkippable && config.fmtSkippableAd
        val effectiveDuration = chosen.durationSeconds.takeIf { it > 0 } ?: config.fullScreenAdDefaultDurationSec.coerceAtLeast(5)
        val effectiveSkipSec = if (allowSkip) {
            (chosen.skipAfterSeconds.takeIf { it > 0 } ?: config.fullScreenAdSkipAfterSec).coerceIn(1, effectiveDuration)
        } else {
            effectiveDuration
        }

        return ShortsFullScreenAdDecision(
            shouldShowAd = true,
            ad = chosen,
            assignment = matchedAssignment,
            isSkippable = allowSkip,
            skipAfterSeconds = effectiveSkipSec,
            durationSeconds = effectiveDuration
        )
    }

    /**
     * PART 4 & PART 5: Overlay / Bottom Banner / Sponsored Shorts / Interactive ইন-প্লেয়ার অ্যাড খোঁজে।
     */
    fun findInPlayerOverlayAd(
        config: ShortsSystemConfigEntity,
        platformAdsEnabled: Boolean,
        adsLibrary: List<ShortsAdLibraryEntity>,
        assignments: List<ShortsChannelAdAssignmentEntity>,
        channelId: String,
        viewerCountryCode: String,
        nowMs: Long = System.currentTimeMillis()
    ): ShortsAdLibraryEntity? {
        if (!platformAdsEnabled || !config.isSystemActive) return null
        val upperCountry = viewerCountryCode.trim().uppercase(Locale.ROOT).ifBlank { "BD" }
        val activeAssignedAdIds = assignments
            .filter {
                it.channelId == channelId &&
                    it.isEnabled &&
                    it.status.equals("ACTIVE", ignoreCase = true) &&
                    it.startDateMs <= nowMs &&
                    it.endDateMs > nowMs
            }
            .map { it.adId }
            .toSet()

        val overlayFormats = setOf("SPONSORED_SHORTS", "OVERLAY_AD", "BOTTOM_BANNER", "PRODUCT_AD", "INTERACTIVE_AD", "APP_INSTALL_AD")
        return adsLibrary.firstOrNull { ad ->
            val formatOk = ad.adFormatCode.uppercase(Locale.ROOT) in overlayFormats && config.isFormatEnabled(ad.adFormatCode)
            val assignedOk = if (config.adAllowedChannelMode == "ALL_APPROVED") {
                ad.id in activeAssignedAdIds || ad.targetChannelIdsCsv.isBlank() || channelId in ad.targetChannelIdsCsv.split(",")
            } else {
                ad.id in activeAssignedAdIds
            }
            val countries = ad.targetCountriesCsv.split(",").map { it.trim().uppercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()
            val countryOk = countries.isEmpty() || "ALL" in countries || upperCountry in countries || "OTHER" in countries
            ad.ownerApproved &&
                ad.status.equals("PUBLISHED", ignoreCase = true) &&
                (!ad.isPaidAd || ad.paymentVerified) &&
                ad.copyrightVerified &&
                ad.policyVerified &&
                ad.startDateMs <= nowMs &&
                ad.endDateMs > nowMs &&
                formatOk &&
                assignedOk &&
                countryOk
        }
    }

    /**
     * PART 12 & PART 1: বাস্তব Room DB ডেটা থেকে Shorts ও Ad Analytics হিসাব করে।
     */
    fun computeShortsManagementAnalytics(
        videos: List<VideoEntity>,
        commentsCountByVideoId: Map<String, Int>,
        adsLibrary: List<ShortsAdLibraryEntity>,
        assignments: List<ShortsChannelAdAssignmentEntity>
    ): ShortsManagementAnalyticsSummary {
        val shorts = videos.filter { it.contentType == ContentType.SHORT }
        val activeShorts = shorts.filter { it.isApproved && !it.isDisabled && !it.isArchived && it.publishStatus == PublishStatus.PUBLISHED }
        val totalShortComments = shorts.sumOf { (commentsCountByVideoId[it.id] ?: 0).toLong() }

        val impressions = adsLibrary.sumOf { it.impressionsCount }
        val completed = adsLibrary.sumOf { it.completedViewsCount }
        val skips = adsLibrary.sumOf { it.skipsCount }
        val clicks = adsLibrary.sumOf { it.clicksCount }

        return ShortsManagementAnalyticsSummary(
            totalShortsCount = shorts.size,
            activePublishedShortsCount = activeShorts.size,
            totalShortViews = shorts.sumOf { it.views },
            totalShortLikes = shorts.sumOf { it.likes },
            totalShortComments = totalShortComments,
            totalAdsInLibrary = adsLibrary.size,
            livePublishedAdsCount = adsLibrary.count { it.status == "PUBLISHED" && it.ownerApproved },
            pendingApprovalAdsCount = adsLibrary.count { !it.ownerApproved || it.status == "PENDING_APPROVAL" },
            activeChannelAssignmentsCount = assignments.count { it.isEnabled && it.status == "ACTIVE" },
            totalAdImpressions = impressions,
            totalAdCompletedViews = completed,
            totalAdSkips = skips,
            totalAdClicks = clicks,
            completionRatePercent = if (impressions > 0L) (completed * 100f / impressions) else 0f,
            skipRatePercent = if (impressions > 0L) (skips * 100f / impressions) else 0f,
            ctrPercent = if (impressions > 0L) (clicks * 100f / impressions) else 0f,
            topPerformingAds = adsLibrary.sortedByDescending { it.impressionsCount + it.clicksCount * 3L }.take(5),
            topShorts = shorts.sortedByDescending { it.views }.take(5)
        )
    }

    /**
     * PART 7 & PART 9:
     * বাস্তব বিজ্ঞাপন লাইব্রেরি, চ্যানেল ও শর্টস ডেটা বিশ্লেষণ করে AI Recommendation প্রস্তাব তৈরি করে।
     * মালিক Approve বা Edit & Approve না করা পর্যন্ত কোনো পরিবর্তন কার্যকর হয় না।
     */
    fun generateShortsAiRecommendations(
        config: ShortsSystemConfigEntity,
        adsLibrary: List<ShortsAdLibraryEntity>,
        channels: List<ChannelEntity>,
        assignments: List<ShortsChannelAdAssignmentEntity>,
        videos: List<VideoEntity>
    ): List<ShortsAiRecommendationEntity> {
        val now = System.currentTimeMillis()
        val recommendations = mutableListOf<ShortsAiRecommendationEntity>()
        val shorts = videos.filter { it.contentType == ContentType.SHORT }
        val approvedChannels = channels.filter { it.isApproved }

        // ১. প্রতিটি অনুমোদিত/প্রকাশিত বিজ্ঞাপনের জন্য মানানসই চ্যানেল ও ফ্রিকোয়েন্সি বিশ্লেষণ
        adsLibrary.filter { it.status != "ARCHIVED" }.forEach { ad ->
            val alreadyAssignedChannels = assignments
                .filter { it.adId == ad.id && it.status == "ACTIVE" && it.isEnabled }
                .map { it.channelId }
                .toSet()

            // বেশি স্কিপ হার হলে বিজ্ঞাপন বিরতির পরামর্শ
            if (ad.impressionsCount >= 20L && ad.skipsCount * 100L / ad.impressionsCount > 65L && ad.status == "PUBLISHED") {
                recommendations += ShortsAiRecommendationEntity(
                    id = "rec_pause_${ad.id}",
                    adId = ad.id,
                    adName = ad.name,
                    recommendedCountry = ad.targetCountriesCsv.substringBefore(",").ifBlank { "BD" },
                    recommendedFrequency = config.fullScreenAdAfterShortsCount,
                    recommendationType = "AD_PAUSE",
                    titleBn = "উচ্চ স্কিপ হারের কারণে '${ad.name}' বিরতির পরামর্শ",
                    titleEn = "Consider Pausing '${ad.name}' (High Skip Rate)",
                    rationaleBn = "${ad.impressionsCount} ইমপ্রেশনের মধ্যে ${ad.skipsCount} বার স্কিপ হয়েছে। বিজ্ঞাপনটি সাময়িক বিরতিতে (Pause) রেখে ক্রিয়েটিভ আপডেট করা ভালো হবে।",
                    rationaleEn = "${ad.skipsCount} skips out of ${ad.impressionsCount} impressions (>65%). Pausing to refresh creative is advised.",
                    suggestedActionPayload = "PAUSE_AD:${ad.id}",
                    createdAtMs = now
                )
            }

            // কোন চ্যানেলে মানানসই হতে পারে তা বিশ্লেষণ
            val bestChannel = approvedChannels
                .filter { it.id !in alreadyAssignedChannels }
                .sortedByDescending { ch ->
                    val catBonus = if (ch.category.equals(ad.category, ignoreCase = true)) 10_000L else 0L
                    val shortViews = shorts.filter { it.channelId == ch.id }.sumOf { it.views }
                    catBonus + shortViews + ch.subscriberCount
                }
                .firstOrNull()

            if (bestChannel != null) {
                val targetCountry = ad.targetCountriesCsv.split(",").firstOrNull { it.isNotBlank() && it != "ALL" } ?: "BD"
                val suggestedFreq = if (ad.durationSeconds >= 25) 7 else 5
                recommendations += ShortsAiRecommendationEntity(
                    id = "rec_fit_${ad.id}_${bestChannel.id}",
                    adId = ad.id,
                    adName = ad.name,
                    targetChannelId = bestChannel.id,
                    targetChannelName = bestChannel.name,
                    recommendedCountry = targetCountry,
                    recommendedFrequency = suggestedFreq,
                    recommendationType = "CHANNEL_FIT",
                    titleBn = "'${ad.name}' বিজ্ঞাপনটি '${bestChannel.name}' চ্যানেলে বরাদ্দের প্রস্তাব",
                    titleEn = "Assign '${ad.name}' to Channel '${bestChannel.name}'",
                    rationaleBn = "চ্যানেল ক্যাটাগরি (${bestChannel.category}) ও দর্শক অ্যানালিটিক্স অনুযায়ী প্রতি $suggestedFreq টি শর্টস পর $targetCountry দর্শকদের জন্য এটি সবচেয়ে উপযুক্ত।",
                    rationaleEn = "Matches channel category (${bestChannel.category}) & Shorts traffic. Recommended every $suggestedFreq Shorts for $targetCountry.",
                    suggestedActionPayload = "ASSIGN_AD:${ad.id}:${bestChannel.id}:$suggestedFreq",
                    createdAtMs = now
                )
            }
        }

        // ২. Full Screen Ad Frequency বিশ্লেষণ পরামর্শ
        val currentFreq = config.fullScreenAdAfterShortsCount
        if (currentFreq < 3 || (shorts.size >= 5 && currentFreq > 10)) {
            val recommendedFreq = 5
            recommendations += ShortsAiRecommendationEntity(
                id = "rec_freq_${now / 60_000L}",
                recommendedCountry = "BD",
                recommendedFrequency = recommendedFreq,
                recommendationType = "FREQUENCY_OPT",
                titleBn = "Full Screen Ad বিরতি প্রতি $recommendedFreq টি শর্টস নির্ধারণের পরামর্শ",
                titleEn = "Optimize Full Screen Ad Interval to Every $recommendedFreq Shorts",
                rationaleBn = "বর্তমান বিরতি ($currentFreq) দর্শকের অভিজ্ঞতা বা বিজ্ঞাপন ইমপ্রেশনে ভারসাম্যহীনতা তৈরি করতে পারে। প্রতি $recommendedFreq টি শর্টস পর বিজ্ঞাপন সবচেয়ে কার্যকর।",
                rationaleEn = "Current interval ($currentFreq) can affect retention or fill rate. Every $recommendedFreq Shorts balances UX & revenue.",
                suggestedActionPayload = "SET_FREQ:$recommendedFreq",
                createdAtMs = now
            )
        }

        if (recommendations.isEmpty()) {
            recommendations += ShortsAiRecommendationEntity(
                id = "rec_sys_health_${now / 60_000L}",
                recommendedCountry = "BD",
                recommendedFrequency = config.fullScreenAdAfterShortsCount,
                recommendationType = "SYSTEM_SUGGESTION",
                titleBn = "Shorts ও Advertisement সিস্টেম সুস্থ অবস্থায় আছে",
                titleEn = "Shorts & Advertisement System Health Optimal",
                rationaleBn = "মোট ${shorts.size}টি শর্টস, ${adsLibrary.size}টি লাইব্রেরি বিজ্ঞাপন এবং ${assignments.count { it.isEnabled }}টি সক্রিয় চ্যানেল বরাদ্দ যাচাইকৃত।",
                rationaleEn = "${shorts.size} Shorts, ${adsLibrary.size} library ads, and ${assignments.count { it.isEnabled }} active channel assignments verified.",
                suggestedActionPayload = "NO_OP",
                createdAtMs = now
            )
        }

        return recommendations.take(8)
    }

    fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"
}
