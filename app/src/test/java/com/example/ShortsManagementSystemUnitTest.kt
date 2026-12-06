package com.example

import com.example.ai.ShortsAdDecisionEngine
import com.example.data.local.*
import com.example.localization.OwnerShortsLocalization
import com.example.localization.ShortsMgmtSectionKey
import com.example.model.AppLanguage
import com.example.model.ChannelType
import com.example.model.ContentType
import com.example.model.PublishStatus
import org.junit.Assert.*
import org.junit.Test

/**
 * Pure-JVM unit tests for YOU DVD Advanced Shorts Management, Advertisement Control & AI Assistant.
 */
class ShortsManagementSystemUnitTest {

    private val now = 1_750_000_000_000L

    private fun sampleAd(
        id: String = "ad_1",
        status: String = "PUBLISHED",
        ownerApproved: Boolean = true,
        adFormatCode: String = "FULL_SCREEN_VIDEO",
        isPaidAd: Boolean = false,
        paymentVerified: Boolean = true,
        copyrightVerified: Boolean = true,
        policyVerified: Boolean = true,
        durationSeconds: Int = 15,
        skipAfterSeconds: Int = 5,
        targetCountriesCsv: String = "ALL,BD",
        impressionsCount: Long = 0L,
        skipsCount: Long = 0L,
        clicksCount: Long = 0L,
        completedViewsCount: Long = 0L
    ) = ShortsAdLibraryEntity(
        id = id,
        name = "Sample Ad $id",
        advertiserName = "YOU DVD Partner",
        videoUri = "https://example.com/ads/$id.mp4",
        durationSeconds = durationSeconds,
        skipAfterSeconds = skipAfterSeconds,
        adFormatCode = adFormatCode,
        targetCountriesCsv = targetCountriesCsv,
        startDateMs = now - 86_400_000L,
        endDateMs = now + 7L * 86_400_000L,
        status = status,
        ownerApproved = ownerApproved,
        isPaidAd = isPaidAd,
        paymentVerified = paymentVerified,
        copyrightVerified = copyrightVerified,
        policyVerified = policyVerified,
        impressionsCount = impressionsCount,
        skipsCount = skipsCount,
        clicksCount = clicksCount,
        completedViewsCount = completedViewsCount
    )

    private fun sampleAssignment(
        adId: String = "ad_1",
        channelId: String = "ch_tech",
        frequencyAfterShorts: Int = 5,
        isEnabled: Boolean = true,
        status: String = "ACTIVE"
    ) = ShortsChannelAdAssignmentEntity(
        id = "asg_${adId}_$channelId",
        adId = adId,
        channelId = channelId,
        channelNameSnapshot = "Channel $channelId",
        frequencyAfterShorts = frequencyAfterShorts,
        startDateMs = now - 86_400_000L,
        endDateMs = now + 7L * 86_400_000L,
        status = status,
        isEnabled = isEnabled
    )

    @Test
    fun full_screen_ad_triggers_only_after_configured_interval_and_respects_channel_assignment() {
        val config = ShortsSystemConfigEntity(
            fullScreenAdAfterShortsCount = 5,
            adAllowedChannelMode = "ASSIGNED_ONLY"
        )
        val ads = listOf(sampleAd(id = "ad_tech"))
        val assignments = listOf(sampleAssignment(adId = "ad_tech", channelId = "ch_tech", frequencyAfterShorts = 5))

        // Below threshold (4/5) -> blocked
        val tooEarly = ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
            config = config,
            platformAdsEnabled = true,
            adsLibrary = ads,
            assignments = assignments,
            currentShortChannelId = "ch_tech",
            viewerCountryCode = "BD",
            shortsViewedSinceLastAd = 4,
            dailyAdsShownCount = 0,
            sessionAdShowCounts = emptyMap(),
            nowMs = now,
            hourOfDay = 12
        )
        assertFalse(tooEarly.shouldShowAd)

        // At threshold (5/5) on assigned channel -> triggers
        val eligible = ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
            config = config,
            platformAdsEnabled = true,
            adsLibrary = ads,
            assignments = assignments,
            currentShortChannelId = "ch_tech",
            viewerCountryCode = "BD",
            shortsViewedSinceLastAd = 5,
            dailyAdsShownCount = 0,
            sessionAdShowCounts = emptyMap(),
            nowMs = now,
            hourOfDay = 12
        )
        assertTrue(eligible.shouldShowAd)
        assertEquals("ad_tech", eligible.ad?.id)

        // Strict PART 4 rule: Never force ad onto unassigned channel
        val unassignedChannel = ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
            config = config,
            platformAdsEnabled = true,
            adsLibrary = ads,
            assignments = assignments,
            currentShortChannelId = "ch_other",
            viewerCountryCode = "BD",
            shortsViewedSinceLastAd = 10,
            dailyAdsShownCount = 0,
            sessionAdShowCounts = emptyMap(),
            nowMs = now,
            hourOfDay = 12
        )
        assertFalse(unassignedChannel.shouldShowAd)

        // Custom frequency 3 or 7 works cleanly
        val customConfig = config.copy(fullScreenAdAfterShortsCount = 3)
        val customAsg = listOf(sampleAssignment(adId = "ad_tech", channelId = "ch_tech", frequencyAfterShorts = 3))
        val everyThree = ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
            config = customConfig,
            platformAdsEnabled = true,
            adsLibrary = ads,
            assignments = customAsg,
            currentShortChannelId = "ch_tech",
            viewerCountryCode = "BD",
            shortsViewedSinceLastAd = 3,
            dailyAdsShownCount = 0,
            sessionAdShowCounts = emptyMap(),
            nowMs = now,
            hourOfDay = 12
        )
        assertTrue(everyThree.shouldShowAd)
    }

    @Test
    fun unapproved_paused_unpaid_or_policy_failed_ads_are_never_shown() {
        val config = ShortsSystemConfigEntity(fullScreenAdAfterShortsCount = 3)
        val invalidAds = listOf(
            sampleAd(id = "ad_unapproved", ownerApproved = false, status = "PUBLISHED"),
            sampleAd(id = "ad_paused", ownerApproved = true, status = "PAUSED"),
            sampleAd(id = "ad_unpaid", isPaidAd = true, paymentVerified = false),
            sampleAd(id = "ad_copyright", copyrightVerified = false),
            sampleAd(id = "ad_policy", policyVerified = false)
        )
        val assignments = invalidAds.map {
            sampleAssignment(adId = it.id, channelId = "ch_1", frequencyAfterShorts = 3)
        }
        val decision = ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
            config = config,
            platformAdsEnabled = true,
            adsLibrary = invalidAds,
            assignments = assignments,
            currentShortChannelId = "ch_1",
            viewerCountryCode = "BD",
            shortsViewedSinceLastAd = 3,
            dailyAdsShownCount = 0,
            sessionAdShowCounts = emptyMap(),
            nowMs = now,
            hourOfDay = 14
        )
        assertFalse(decision.shouldShowAd)
        assertNull(decision.ad)
    }

    @Test
    fun caps_schedule_hours_and_format_switches_control_playback() {
        val config = ShortsSystemConfigEntity(
            fullScreenAdAfterShortsCount = 3,
            sameAdMaxRepeatPerSession = 2,
            maxAdsPerUserPerDay = 5,
            adShowStartHour = 9,
            adShowEndHour = 21,
            fmtFullScreenVideoAd = true,
            fmtSkippableAd = false,
            fmtNonSkippableAd = true
        )
        val ads = listOf(sampleAd(id = "ad_1", adFormatCode = "FULL_SCREEN_VIDEO"))
        val assignments = listOf(sampleAssignment(adId = "ad_1", channelId = "ch_1", frequencyAfterShorts = 3))

        // Outside hours (23:00) -> blocked
        assertFalse(
            ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
                config, true, ads, assignments, "ch_1", "BD", 3, 0, emptyMap(), now, hourOfDay = 23
            ).shouldShowAd
        )

        // Wrap-around hour window helper test (22..6)
        assertTrue(ShortsAdDecisionEngine.isWithinActiveHourWindow(23, 22, 6))
        assertTrue(ShortsAdDecisionEngine.isWithinActiveHourWindow(4, 22, 6))
        assertFalse(ShortsAdDecisionEngine.isWithinActiveHourWindow(15, 22, 6))

        // Session repeat cap reached -> blocked
        assertFalse(
            ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
                config, true, ads, assignments, "ch_1", "BD", 3, 0, mapOf("ad_1" to 2), now, hourOfDay = 12
            ).shouldShowAd
        )

        // Daily cap reached -> blocked
        assertFalse(
            ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
                config, true, ads, assignments, "ch_1", "BD", 3, 5, emptyMap(), now, hourOfDay = 12
            ).shouldShowAd
        )

        // Skippable OFF + Non-Skippable ON -> decision sets isSkippable = false
        val nonSkipDecision = ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
            config, true, ads, assignments, "ch_1", "BD", 3, 0, emptyMap(), now, hourOfDay = 12
        )
        assertTrue(nonSkipDecision.shouldShowAd)
        assertFalse(nonSkipDecision.isSkippable)

        // Full screen ad format OFF -> blocked
        assertFalse(
            ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
                config.copy(fmtFullScreenVideoAd = false),
                true, ads, assignments, "ch_1", "BD", 3, 0, emptyMap(), now, hourOfDay = 12
            ).shouldShowAd
        )
    }

    @Test
    fun in_player_overlay_ad_respects_format_toggles_and_channel_assignment() {
        val config = ShortsSystemConfigEntity(fmtBottomBannerAd = true, adAllowedChannelMode = "ASSIGNED_ONLY")
        val bannerAd = sampleAd(id = "ad_banner", adFormatCode = "BOTTOM_BANNER")
        val asg = listOf(sampleAssignment(adId = "ad_banner", channelId = "ch_music"))

        assertNotNull(
            ShortsAdDecisionEngine.findInPlayerOverlayAd(config, true, listOf(bannerAd), asg, "ch_music", "BD", now)
        )
        assertNull(
            ShortsAdDecisionEngine.findInPlayerOverlayAd(config, true, listOf(bannerAd), asg, "ch_other", "BD", now)
        )
        assertNull(
            ShortsAdDecisionEngine.findInPlayerOverlayAd(
                config.copy(fmtBottomBannerAd = false), true, listOf(bannerAd), asg, "ch_music", "BD", now
            )
        )
    }

    @Test
    fun analytics_and_ai_recommendations_use_real_data_and_require_owner_approval() {
        val shorts = listOf(
            VideoEntity(id = "s1", channelId = "ch1", title = "Short 1", description = "", contentType = ContentType.SHORT, category = "Tech", mediaUri = "u1", views = 400L, likes = 40L, publishStatus = PublishStatus.PUBLISHED),
            VideoEntity(id = "s2", channelId = "ch2", title = "Short 2", description = "", contentType = ContentType.SHORT, category = "Music", mediaUri = "u2", views = 100L, likes = 10L, publishStatus = PublishStatus.PUBLISHED, isDisabled = true),
            VideoEntity(id = "l1", channelId = "ch1", title = "Long 1", description = "", contentType = ContentType.LONG, category = "Tech", mediaUri = "u3", views = 99_999L, likes = 9_999L)
        )
        val ads = listOf(
            sampleAd(id = "ad_a", impressionsCount = 100L, completedViewsCount = 60L, skipsCount = 70L, clicksCount = 15L)
        )
        val channels = listOf(
            ChannelEntity(
                id = "ch1",
                ownerUserId = "u1",
                name = "Tech BD",
                handle = "@techbd",
                phone = "01700000000",
                email = "tech@example.com",
                category = "Tech",
                channelType = ChannelType.CREATOR,
                subscriberCount = 5000,
                isApproved = true
            )
        )
        val summary = ShortsAdDecisionEngine.computeShortsManagementAnalytics(
            videos = shorts,
            commentsCountByVideoId = mapOf("s1" to 12, "s2" to 3, "l1" to 500),
            adsLibrary = ads,
            assignments = listOf(sampleAssignment(adId = "ad_a", channelId = "ch2"))
        )

        assertEquals(2, summary.totalShortsCount)
        assertEquals(1, summary.activePublishedShortsCount)
        assertEquals(500L, summary.totalShortViews)
        assertEquals(50L, summary.totalShortLikes)
        assertEquals(15L, summary.totalShortComments)
        assertEquals(100L, summary.totalAdImpressions)
        assertEquals(60f, summary.completionRatePercent, 0.01f)
        assertEquals(70f, summary.skipRatePercent, 0.01f)
        assertEquals(15f, summary.ctrPercent, 0.01f)

        val recs = ShortsAdDecisionEngine.generateShortsAiRecommendations(
            config = ShortsSystemConfigEntity(),
            adsLibrary = ads,
            channels = channels,
            assignments = emptyList(),
            videos = shorts
        )
        assertTrue(recs.isNotEmpty())
        assertTrue(recs.any { it.recommendationType == "AD_PAUSE" })
        assertTrue(recs.any { it.recommendationType == "CHANNEL_FIT" })
        assertTrue(recs.all { it.status == "PENDING" })
    }

    @Test
    fun three_tier_red_cross_blocks_ai_and_bilingual_keys_are_complete() {
        val camOff = ShortsSystemConfigEntity(shortsCameraEnabled = false)
        assertFalse(camOff.effectiveCameraEnabled)
        assertFalse(camOff.isOwnerFeatureEnabledForSettingKey("shorts_ai_camera_settings"))
        assertTrue(camOff.isOwnerFeatureEnabledForSettingKey("shorts_ai_filter_mgmt"))

        val masterOff = ShortsSystemConfigEntity(masterEnabled = false)
        assertFalse(masterOff.isSystemActive)
        assertFalse(masterOff.isOwnerFeatureEnabledForSettingKey("shorts_ai_system_settings"))
        assertFalse(masterOff.isOwnerFeatureEnabledForSettingKey("shorts_ai_ad_review"))

        val bnUi = OwnerShortsLocalization.forLanguage(AppLanguage.BENGALI)
        val enUi = OwnerShortsLocalization.forLanguage(AppLanguage.ENGLISH)
        assertNotEquals(bnUi.shortsMgmtTitle, enUi.shortsMgmtTitle)

        ShortsMgmtSectionKey.entries.forEach { sec ->
            assertTrue(sec.titleBn.isNotBlank())
            assertTrue(sec.titleEn.isNotBlank())
            assertNotEquals(sec.titleBn, sec.titleEn)
        }
        assertEquals(10, OwnerShortsLocalization.adFormatCatalog.size)
        OwnerShortsLocalization.adFormatCatalog.forEach { (code, bn, en) ->
            assertTrue(code.isNotBlank())
            assertTrue(bn.isNotBlank())
            assertTrue(en.isNotBlank())
        }
    }
}
