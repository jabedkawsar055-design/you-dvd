package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.ai.OwnerSettingRegistry
import com.example.data.local.*
import com.example.data.repository.AdPlaybackEventType
import com.example.data.repository.TuboxRepository
import com.example.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerDashboardIntelligenceTest {

    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var repo: TuboxRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            TuboxDatabase.ensureDefaultAdsCenterCatalog(db.tuboxDao())
        }
        repo = TuboxRepository(
            dao = db.tuboxDao(),
            prefs = UserPreferencesDataStore(context),
            aiKeyStore = AiSecureKeyStore(context)
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun registry_seeds_all_13_ad_types_and_15_ai_permissions_with_owner_only_guards() = runTest {
        val defaultCfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(defaultCfg.ownerEmail, defaultCfg.ownerPin, null).getOrThrow()
        val regularUser = repo.signInWithGoogleProfile("Regular Viewer", "viewer@youdvd.com").getOrThrow()
        val adminCandidate = repo.signInWithGoogleProfile("Sub Admin", "admin@youdvd.com").getOrThrow()
        repo.ownerSetUserAdminRole(owner.id, adminCandidate.id, true).getOrThrow()
        // Ensure active session or direct user checks work via actingUserId
        repo.initializeAiSettingsRegistry()

        val allAdTypes = repo.allAdTypeConfigs.first()
        val expectedCodes = StandardAdTypesCatalog.all13.map { it.code }.toSet()
        assertTrue(
            "All 13 standard ad types must be seeded",
            allAdTypes.map { it.code }.toSet().containsAll(expectedCodes)
        )

        val allPerms = repo.aiSettingPermissions.first()
        val expected15AiKeys = OwnerSettingRegistry.ownerAiDashboardPermissions.map { it.settingKey }.toSet()
        assertEquals(15, expected15AiKeys.size)
        assertEquals(7, OwnerSettingRegistry.ownerAiDashboardPermissions.count { it.category == "AI_ADS" })
        assertEquals(8, OwnerSettingRegistry.ownerAiDashboardPermissions.count { it.category == "AI_AUDIENCE" })
        assertTrue(
            "All 15 AI permission keys (7 Ads + 8 Audience) must be seeded",
            allPerms.map { it.settingKey }.toSet().containsAll(expected15AiKeys)
        )

        // Regular user and standard Admin must be blocked by SecurityException from Owner-only AI permissions & commands
        val viewerPermResult = repo.ownerUpdateSettingPermission(regularUser.id, "ai_ad_publish", true, false)
        assertTrue(viewerPermResult.isFailure)
        assertTrue(viewerPermResult.exceptionOrNull() is SecurityException)

        val adminPermResult = repo.ownerUpdateSettingPermission(adminCandidate.id, "ai_ad_publish", true, false)
        assertTrue(adminPermResult.isFailure)
        assertTrue(adminPermResult.exceptionOrNull() is SecurityException)

        val viewerAiCmd = repo.ownerSendAiCommand(regularUser.id, "Status check")
        assertTrue(viewerAiCmd.isFailure)
        assertTrue(viewerAiCmd.exceptionOrNull() is SecurityException)

        val adminAiCmd = repo.ownerSendAiCommand(adminCandidate.id, "Status check")
        assertTrue(adminAiCmd.isFailure)
        assertTrue(adminAiCmd.exceptionOrNull() is SecurityException)

        val adminAiScan = repo.ownerRunAiDomainScan(adminCandidate.id, "ADS")
        assertTrue(adminAiScan.isFailure)
        assertTrue(adminAiScan.exceptionOrNull() is SecurityException)

        // Re-sign as strict Owner and toggle AI permissions cleanly
        val reOwner = repo.signInAsAppOwner(defaultCfg.ownerEmail, defaultCfg.ownerPin, null).getOrThrow()
        repo.ownerUpdateSettingPermission(reOwner.id, "ai_ad_publish", aiAllowed = true, requiresApproval = false).getOrThrow()
        repo.ownerUpdateSettingPermission(reOwner.id, "ai_audience_analytics", aiAllowed = false, requiresApproval = true).getOrThrow()

        val updatedPerms = repo.aiSettingPermissions.first().associateBy { it.settingKey }
        assertTrue(updatedPerms["ai_ad_publish"]!!.aiAllowedToControl)
        assertFalse(updatedPerms["ai_ad_publish"]!!.requiresOwnerApproval)
        assertFalse(updatedPerms["ai_audience_analytics"]!!.aiAllowedToControl)
        assertTrue(updatedPerms["ai_audience_analytics"]!!.requiresOwnerApproval)
    }

    @Test
    fun ad_publisher_placement_slots_rotation_and_type_toggles_are_enforced() = runTest {
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val regularUser = repo.signInWithGoogleProfile("Viewer X", "vx@youdvd.com").getOrThrow()
        val advertiser = repo.signInWithGoogleProfile("Nova Brands", "ads@nova.com").getOrThrow()
        val creator = repo.signInWithGoogleProfile("Bangla Drama", "drama@youdvd.com").getOrThrow()
        val channel = repo.createChannel(creator.id, "Bangla Natok House", "+8801711009988", "drama@youdvd.com").getOrThrow()

        // Regular user cannot toggle placements, ad types, or platform config
        assertTrue(repo.ownerToggleAdPlacement(regularUser.id, AdPlacementSlot.HOME_PAGE, false).exceptionOrNull() is SecurityException)
        assertTrue(repo.ownerToggleAdTypeByCode(regularUser.id, "SKIPPABLE_VIDEO", false).exceptionOrNull() is SecurityException)
        assertTrue(repo.ownerUpdateAdPlatformConfig(regularUser.id, AdPlatformConfigEntity()).exceptionOrNull() is SecurityException)

        // Submit and verify two Pre-Roll / Related / Banner campaigns
        val videoAd1 = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Nova Telecom",
            contactPersonName = "Tareq",
            phoneNumber = "1711223344",
            email = "ads@nova.com",
            adVideoUri = "content://ads/nova1.mp4",
            adVideoTitle = "Nova 5G Launch",
            durationSeconds = 15,
            dailyDisplayHours = 2,
            campaignDays = 7,
            placementMode = AdPlacementMode.OWNER_RECOMMENDED,
            targetChannelId = "",
            targetChannelName = "",
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.BKASH.code,
            paymentTransactionRef = "NOV111"
        ).getOrThrow()

        val videoAd2 = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Nova Food",
            contactPersonName = "Tareq",
            phoneNumber = "1711223344",
            email = "ads@nova.com",
            adVideoUri = "content://ads/nova2.mp4",
            adVideoTitle = "Nova Snacks",
            durationSeconds = 15,
            dailyDisplayHours = 2,
            campaignDays = 7,
            placementMode = AdPlacementMode.OWNER_RECOMMENDED,
            targetChannelId = "",
            targetChannelName = "",
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.NAGAD.code,
            paymentTransactionRef = "NOV222"
        ).getOrThrow()

        // BANNER_AD & VIDEO_MID_ROLL start OFF by default; Owner can enable BANNER_AD before accepting Banner submissions
        val seededTypeMap = repo.allAdTypeConfigs.first().associateBy { it.code }
        assertFalse(seededTypeMap["BANNER_AD"]!!.isEnabled)
        assertFalse(seededTypeMap["VIDEO_MID_ROLL"]!!.isEnabled)
        repo.ownerToggleAdTypeByCode(owner.id, "BANNER_AD", true).getOrThrow()

        val multiSlotBanner = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Nova Mart",
            contactPersonName = "Tareq",
            phoneNumber = "1711223344",
            email = "ads@nova.com",
            adVideoUri = "content://ads/banner_mart.png",
            adVideoTitle = "MegaEid Banner",
            durationSeconds = 15,
            dailyDisplayHours = 2,
            campaignDays = 7,
            placementMode = AdPlacementMode.OWNER_RECOMMENDED,
            targetChannelId = "",
            targetChannelName = "",
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.BKASH.code,
            paymentTransactionRef = "NOV333",
            adTypeCode = "BANNER_AD",
            adFileType = "BANNER"
        ).getOrThrow()

        listOf(videoAd1.id, videoAd2.id, multiSlotBanner.id).forEach { id ->
            repo.ownerVerifyAdVideo(owner.id, id, true, "Verified").getOrThrow()
            repo.ownerVerifyAdPayment(owner.id, id, false, true, "Paid").getOrThrow()
        }

        val now = System.currentTimeMillis()
        // Publish videoAd1 to VIDEO_PLAYER_BEFORE & RELATED_VIDEOS with priority 9
        repo.ownerPublishOrScheduleCampaign(
            actingUserId = owner.id,
            campaignId = videoAd1.id,
            placementSlots = setOf(AdPlacementSlot.VIDEO_PLAYER_BEFORE, AdPlacementSlot.RELATED_VIDEOS),
            adTypeCode = "SKIPPABLE_VIDEO",
            durationSeconds = 20,
            skipAfterSeconds = 5,
            isSkippable = true,
            dailyMinutesLimit = 60,
            videoIntervalCount = 2,
            startDateMs = now - 60_000L,
            endDateMs = now + 7 * 86_400_000L,
            targetCountries = listOf("BD"),
            audienceTarget = AdAudienceTarget.YOUTH,
            priorityScore = 9,
            publishImmediately = true
        ).getOrThrow()

        // Publish videoAd2 only to VIDEO_PLAYER_BEFORE with priority 5
        repo.ownerPublishOrScheduleCampaign(
            actingUserId = owner.id,
            campaignId = videoAd2.id,
            placementSlots = setOf(AdPlacementSlot.VIDEO_PLAYER_BEFORE),
            adTypeCode = "NON_SKIPPABLE_VIDEO",
            durationSeconds = 15,
            skipAfterSeconds = 15,
            isSkippable = false,
            dailyMinutesLimit = 60,
            videoIntervalCount = 2,
            startDateMs = now - 60_000L,
            endDateMs = now + 7 * 86_400_000L,
            targetCountries = listOf("BD"),
            audienceTarget = AdAudienceTarget.ALL,
            priorityScore = 5,
            publishImmediately = true
        ).getOrThrow()

        // Publish banner to HOME_PAGE, SEARCH_RESULTS, VIDEO_FEED, CATEGORY_PAGE
        repo.ownerPublishOrScheduleCampaign(
            actingUserId = owner.id,
            campaignId = multiSlotBanner.id,
            placementSlots = setOf(
                AdPlacementSlot.HOME_PAGE,
                AdPlacementSlot.SEARCH_RESULTS,
                AdPlacementSlot.VIDEO_FEED,
                AdPlacementSlot.CATEGORY_PAGE
            ),
            adTypeCode = "BANNER_AD",
            durationSeconds = 15,
            skipAfterSeconds = 5,
            isSkippable = true,
            dailyMinutesLimit = 120,
            videoIntervalCount = 3,
            startDateMs = now - 60_000L,
            endDateMs = now + 7 * 86_400_000L,
            targetCountries = listOf("BD"),
            audienceTarget = AdAudienceTarget.ALL,
            priorityScore = 8,
            publishImmediately = true
        ).getOrThrow()

        val adCfgOn = repo.adPlatformConfig.first()
        val campaignsNow = repo.allAdCampaigns.first()

        // Ad Rotation picks higher priority first (both lastServedAtMs == 0)
        val firstServed = repo.adEngine.findMatchingRunningAd(
            campaigns = campaignsNow,
            videoChannelId = channel.id,
            videoChannelName = channel.name,
            viewerCountryCode = "BD",
            placementSlot = AdPlacementSlot.VIDEO_PLAYER_BEFORE,
            adConfig = adCfgOn
        )
        assertEquals(videoAd1.id, firstServed?.id)

        // Recording impression updates lastServedAtMs on videoAd1 -> rotation serves videoAd2 next!
        repo.recordAdPlaybackEvent(videoAd1.id, AdPlaybackEventType.IMPRESSION)
        val secondServed = repo.adEngine.findMatchingRunningAd(
            campaigns = repo.allAdCampaigns.first(),
            videoChannelId = channel.id,
            videoChannelName = channel.name,
            viewerCountryCode = "BD",
            placementSlot = AdPlacementSlot.VIDEO_PLAYER_BEFORE,
            adConfig = adCfgOn
        )
        assertEquals(videoAd2.id, secondServed?.id)

        // Disable NON_SKIPPABLE_VIDEO type -> enabledTypeCodes excludes videoAd2
        repo.ownerToggleAdTypeByCode(owner.id, "NON_SKIPPABLE_VIDEO", false).getOrThrow()
        val enabledCodes = repo.allAdTypeConfigs.first().filter { it.isEnabled }.map { it.code.uppercase() }.toSet()
        assertFalse("NON_SKIPPABLE_VIDEO" in enabledCodes)
        val typeFiltered = repo.adEngine.findMatchingRunningAd(
            campaigns = repo.allAdCampaigns.first(),
            videoChannelId = channel.id,
            videoChannelName = channel.name,
            viewerCountryCode = "BD",
            enabledTypeCodes = enabledCodes,
            placementSlot = AdPlacementSlot.VIDEO_PLAYER_BEFORE,
            adConfig = adCfgOn
        )
        assertEquals(videoAd1.id, typeFiltered?.id)

        // RELATED_VIDEOS slot returns videoAd1 when enabled, null when toggled OFF
        assertNotNull(
            repo.adEngine.findMatchingRunningAd(
                campaigns = repo.allAdCampaigns.first(),
                videoChannelId = channel.id,
                videoChannelName = channel.name,
                viewerCountryCode = "BD",
                placementSlot = AdPlacementSlot.RELATED_VIDEOS,
                adConfig = adCfgOn
            )
        )
        val cfgRelatedOff = repo.ownerToggleAdPlacement(owner.id, AdPlacementSlot.RELATED_VIDEOS, false).getOrThrow()
        assertNull(
            repo.adEngine.findMatchingRunningAd(
                campaigns = repo.allAdCampaigns.first(),
                videoChannelId = channel.id,
                videoChannelName = channel.name,
                viewerCountryCode = "BD",
                placementSlot = AdPlacementSlot.RELATED_VIDEOS,
                adConfig = cfgRelatedOff
            )
        )

        // Banner slots (HOME_PAGE, SEARCH_RESULTS, VIDEO_FEED, CATEGORY_PAGE) enforce placement toggles strictly
        listOf(
            AdPlacementSlot.HOME_PAGE,
            AdPlacementSlot.SEARCH_RESULTS,
            AdPlacementSlot.VIDEO_FEED,
            AdPlacementSlot.CATEGORY_PAGE
        ).forEach { slot ->
            val beforeOff = repo.adEngine.findMatchingRunningBannerAds(
                campaigns = repo.allAdCampaigns.first(),
                viewerCountryCode = "BD",
                placementSlot = slot,
                adConfig = repo.adPlatformConfig.first()
            )
            assertEquals("Banner must match enabled slot ${slot.code}", listOf(multiSlotBanner.id), beforeOff.map { it.id })

            val cfgOff = repo.ownerToggleAdPlacement(owner.id, slot, false).getOrThrow()
            val afterOff = repo.adEngine.findMatchingRunningBannerAds(
                campaigns = repo.allAdCampaigns.first(),
                viewerCountryCode = "BD",
                placementSlot = slot,
                adConfig = cfgOff
            )
            assertTrue("Banner must NOT appear when ${slot.code} is OFF", afterOff.isEmpty())
        }
    }

    @Test
    fun promotion_overrides_ranking_and_intelligence_snapshot_analytics_work_accurately() = runTest {
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val viewer = repo.signInWithGoogleProfile("Viewer Pro", "viewerpro@youdvd.com").getOrThrow()
        val creatorSmall = repo.signInWithGoogleProfile("New Creator", "newc@youdvd.com").getOrThrow()
        val creatorBig = repo.signInWithGoogleProfile("Big Creator", "bigc@youdvd.com").getOrThrow()

        val smallChannel = repo.createChannel(
            ownerUserId = creatorSmall.id,
            name = "Comedy Fresh",
            phone = "+8801710000001",
            email = "newc@youdvd.com",
            category = "Comedy"
        ).getOrThrow()

        val bigChannel = repo.createChannel(
            ownerUserId = creatorBig.id,
            name = "Drama Giant",
            phone = "+8801710000002",
            email = "bigc@youdvd.com",
            category = "Drama"
        ).getOrThrow()
        // Boost bigChannel subscriber count above smallChannel threshold
        db.tuboxDao().upsertChannel(bigChannel.copy(subscriberCount = 5000))

        val smallComedyVideo = repo.uploadVideo(
            ownerUserId = creatorSmall.id,
            title = "Funny Sketch 2026",
            description = "Comedy clip",
            contentType = ContentType.LONG,
            category = "Comedy",
            tags = "comedy",
            mediaUri = "content://v/comedy.mp4",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 120L,
            ownsCopyright = true
        ).getOrThrow()

        val dramaVideo = repo.uploadVideo(
            ownerUserId = creatorBig.id,
            title = "Eid Natok Finale",
            description = "Drama clip",
            contentType = ContentType.LONG,
            category = "Drama",
            tags = "drama",
            mediaUri = "content://v/drama.mp4",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 180L,
            ownsCopyright = true
        ).getOrThrow()

        // Record genuine views, watch sessions, likes & shares
        repeat(3) {
            repo.recordVideoViewStart(dramaVideo.id)
            repo.recordWatchSession(dramaVideo.id, viewer.id, watchedSeconds = 90L, completed = true)
        }
        repo.recordVideoViewStart(smallComedyVideo.id)
        repo.recordWatchSession(smallComedyVideo.id, viewer.id, watchedSeconds = 60L, completed = true)
        repo.toggleLike(smallComedyVideo.id, viewer.id).getOrThrow()
        repo.recordShare(smallComedyVideo.id, viewer.id).getOrThrow()

        // Feature smallComedyVideo and STOP promotion on dramaVideo
        repo.ownerSetPromotionOverride(
            actingUserId = owner.id,
            targetType = "VIDEO",
            targetId = smallComedyVideo.id,
            isFeatured = true,
            isPromotionStopped = false,
            promotionCategory = "SMART",
            priorityBoost = 8
        ).getOrThrow()

        repo.ownerSetPromotionOverride(
            actingUserId = owner.id,
            targetType = "VIDEO",
            targetId = dramaVideo.id,
            isFeatured = false,
            isPromotionStopped = true,
            promotionCategory = "SMART",
            priorityBoost = 1
        ).getOrThrow()

        // Non-owner cannot override promotion
        assertTrue(
            repo.ownerSetPromotionOverride(viewer.id, "VIDEO", dramaVideo.id, true, false).exceptionOrNull() is SecurityException
        )

        val videos = repo.allVideos.first()
        val channels = repo.allChannels.first()
        val watchEvents = repo.allWatchEvents.first()
        val promos = repo.allPromotionControls.first()
        val adCfg = repo.adPlatformConfig.first()

        val ranked = repo.rankVideosWithPromotion(videos, channels, watchEvents, promos, adCfg)
        assertEquals(smallComedyVideo.id, ranked.first().id)
        assertEquals(dramaVideo.id, ranked.last().id)

        // Verified campaign revenue -> CompanyRevenueRow breakdown
        val adv = repo.signInWithGoogleProfile("Acme Agency", "acme@ads.com").getOrThrow()
        val acmeCamp = repo.submitAdCampaign(
            applicantUserId = adv.id,
            companyName = "Acme Digital BD",
            contactPersonName = "Sajib",
            phoneNumber = "1811998877",
            email = "acme@ads.com",
            adVideoUri = "content://ads/acme.mp4",
            adVideoTitle = "Acme Offer",
            durationSeconds = 15,
            dailyDisplayHours = 2,
            campaignDays = 7,
            placementMode = AdPlacementMode.OWNER_RECOMMENDED,
            targetChannelId = "",
            targetChannelName = "",
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.BKASH.code,
            paymentTransactionRef = "ACM900"
        ).getOrThrow()
        repo.ownerVerifyAdVideo(owner.id, acmeCamp.id, true, "OK").getOrThrow()
        repo.ownerVerifyAdPayment(owner.id, acmeCamp.id, false, true, "Paid").getOrThrow()
        repo.ownerUpdateAdCampaignStatus(owner.id, acmeCamp.id, AdCampaignStatus.APPROVED, adminNote = "Approved").getOrThrow()

        val snapshot = repo.buildOwnerIntelligenceSnapshot(
            campaigns = repo.allAdCampaigns.first(),
            adMetrics = repo.allAdDailyMetrics.first(),
            videos = videos,
            channels = channels,
            watchEvents = watchEvents,
            promoControls = promos,
            adConfig = adCfg,
            range = OwnerAnalyticsRange.DAYS_30
        )

        assertEquals(1, snapshot.totalApplications)
        assertEquals(1, snapshot.approvedAds)
        assertTrue(snapshot.totalAdRevenueBdt >= acmeCamp.totalPriceBdt)
        assertEquals(4L, snapshot.totalVideoViews)
        assertTrue(snapshot.activeViewersCount >= 1)
        assertTrue(snapshot.avgRetentionPercent > 90f)
        assertEquals(11, snapshot.categoryInterests.size)
        assertTrue(snapshot.categoryInterests.any { it.categoryName == "Drama" && it.views == 3L })
        assertTrue(snapshot.categoryInterests.any { it.categoryName == "Comedy" && it.views == 1L })

        // Smart promoted excludes stopped video and prioritizes featured video
        assertFalse(snapshot.smartPromotedVideos.any { it.videoId == dramaVideo.id })
        assertEquals(smallComedyVideo.id, snapshot.smartPromotedVideos.first().videoId)

        // Creator promotion cohorts
        assertTrue(snapshot.newCreatorChannels.any { it.channelId == smallChannel.id })
        assertTrue(snapshot.smallChannels.any { it.channelId == smallChannel.id })
        assertFalse(snapshot.smallChannels.any { it.channelId == bigChannel.id })
        assertTrue(snapshot.growingChannels.isNotEmpty())

        // Company revenue breakdown
        val acmeRow = snapshot.companyRevenues.firstOrNull { it.companyName == "Acme Digital BD" }
        assertNotNull(acmeRow)
        assertEquals(acmeCamp.totalPriceBdt, acmeRow!!.verifiedRevenueBdt, 0.01)
    }
}
