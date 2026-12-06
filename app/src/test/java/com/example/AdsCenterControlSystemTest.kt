package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.*
import com.example.data.repository.AdPlaybackEventType
import com.example.data.repository.TuboxRepository
import com.example.model.*
import kotlinx.coroutines.flow.first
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
class AdsCenterControlSystemTest {
    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var repo: TuboxRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        kotlinx.coroutines.runBlocking {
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
    fun owner_catalog_seeded_and_security_rules_enforced() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val regularUser = repo.signInWithGoogleProfile("Advertiser One", "adv1@example.com").getOrThrow()

        val seededTypes = repo.allAdTypeConfigs.first()
        val seededPackages = repo.allAdPackages.first()
        assertTrue(seededTypes.size >= 6)
        assertTrue(seededPackages.size >= 5)

        // Regular user cannot manage packages, ad types, or campaign terms
        val unauthPkg = repo.ownerUpsertAdPackage(
            regularUser.id,
            AdPackageEntity(id = "pkg_hack", name = "Free Hack", nameBn = "ফ্রি", priceBdt = 1.0)
        )
        assertTrue(unauthPkg.isFailure)
        assertTrue(unauthPkg.exceptionOrNull() is SecurityException)

        val unauthType = repo.ownerUpsertAdTypeConfig(
            regularUser.id,
            AdTypeConfigEntity(code = "HACK_TYPE", nameEn = "Hack", nameBn = "হ্যাক")
        )
        assertTrue(unauthType.isFailure)
        assertTrue(unauthType.exceptionOrNull() is SecurityException)

        // Owner CAN create a custom Ad Type and custom Package
        val customType = repo.ownerUpsertAdTypeConfig(
            owner.id,
            AdTypeConfigEntity(
                code = "MID_ROLL_20S",
                nameEn = "Mid-Roll 20s",
                nameBn = "মিড-রোল ২০ সেকেন্ড",
                defaultDurationSec = 20,
                isSkippable = true,
                skipAfterSeconds = 5,
                isEnabled = true,
                isCustom = true
            )
        ).getOrThrow()
        assertEquals("MID_ROLL_20S", customType.code)

        val customPkg = repo.ownerUpsertAdPackage(
            owner.id,
            AdPackageEntity(
                id = "",
                name = "Eid Prime Pack",
                nameBn = "ঈদ প্রাইম প্যাক",
                adTypeCode = "MID_ROLL_20S",
                durationSeconds = 20,
                isSkippable = true,
                skipAfterSeconds = 6,
                dailyMinutesLimit = 90,
                campaignDays = 10,
                targetImpressions = 5000L,
                priceBdt = 4500.0,
                extraChargePer1kBdt = 60.0,
                terms = "Verified Eid campaign",
                isEnabled = true
            )
        ).getOrThrow()
        assertEquals(4500.0, customPkg.priceBdt, 0.01)
    }

    @Test
    fun advertiser_locked_package_and_individual_company_validation_work() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val advertiser = repo.signInWithGoogleProfile("Karim Digital", "karim@digital.com").getOrThrow()
        val creator = repo.signInWithGoogleProfile("Creator BD", "creator@youdvd.com").getOrThrow()
        val channel = repo.createChannel(creator.id, "Dhaka Beats", "+8801711112222", "creator@youdvd.com").getOrThrow()

        val lockedPkg = repo.ownerUpsertAdPackage(
            owner.id,
            AdPackageEntity(
                id = "pkg_lock_test",
                name = "Strict 15s Non-Skip",
                nameBn = "স্ট্রিক্ট ১৫সে নন-স্কিপ",
                adTypeCode = "NON_SKIPPABLE_VIDEO",
                durationSeconds = 15,
                isSkippable = false,
                skipAfterSeconds = 15,
                dailyMinutesLimit = 30,
                campaignDays = 5,
                targetImpressions = 2L,
                priceBdt = 3200.0,
                extraChargePer1kBdt = 80.0,
                isEnabled = true
            )
        ).getOrThrow()

        // Company submission without company name must fail
        val missingCompany = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "",
            contactPersonName = "Karim",
            phoneNumber = "1711223344",
            email = "karim@digital.com",
            adVideoUri = "content://ad/v1.mp4",
            adVideoTitle = "Spring Sale",
            durationSeconds = 99,
            dailyDisplayHours = 24,
            campaignDays = 99,
            placementMode = AdPlacementMode.SPECIFIC_CHANNEL,
            targetChannelId = channel.id,
            targetChannelName = channel.name,
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.BKASH.code,
            paymentTransactionRef = "BKX998877",
            entityType = AdEntityType.COMPANY,
            packageId = lockedPkg.id
        )
        assertTrue(missingCompany.isFailure)

        // Individual advertiser CAN submit without companyName, and Owner package locks price & limits
        val submitted = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "",
            contactPersonName = "Rafiq Ahmed",
            phoneNumber = "1711223344",
            email = "rafiq@example.com",
            adVideoUri = "content://ad/v1.mp4",
            adVideoTitle = "Solo Creator Promo",
            durationSeconds = 999, // attempted client tamper
            dailyDisplayHours = 24,
            campaignDays = 365, // attempted client tamper
            placementMode = AdPlacementMode.SPECIFIC_CHANNEL,
            targetChannelId = channel.id,
            targetChannelName = channel.name,
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.BKASH.code,
            paymentTransactionRef = "BKX998877",
            entityType = AdEntityType.INDIVIDUAL,
            selectedCountryCode = "BD",
            stateProvince = "Dhaka",
            city = "Banani",
            postalCode = "1213",
            fullAddress = "House 12, Road 4",
            phoneCountryCode = "+880",
            packageId = lockedPkg.id,
            preferredStartDate = "2026-12-01",
            paymentCurrencyCode = "USD",
            paymentProofUri = "content://proof/slip1.jpg"
        ).getOrThrow()

        // Verify Owner package values overwrote tampered inputs
        assertEquals("Rafiq Ahmed", submitted.companyName)
        assertEquals(3200.0, submitted.totalPriceBdt, 0.01)
        assertEquals(15, submitted.durationSeconds)
        assertEquals(30, submitted.dailyMinutesLimit)
        assertEquals(5, submitted.campaignDays)
        assertEquals(2L, submitted.targetImpressions)
        assertFalse(submitted.isSkippableRule)
        assertEquals("content://proof/slip1.jpg", submitted.paymentProofUri)
        assertEquals("USD", submitted.paymentCurrencyCode)

        // Disabled package must be rejected
        repo.ownerToggleAdPackage(owner.id, lockedPkg.id, false).getOrThrow()
        val blockedDisabledPkg = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Org",
            contactPersonName = "Rafiq",
            phoneNumber = "1711223344",
            email = "rafiq@example.com",
            adVideoUri = "content://ad/v2.mp4",
            adVideoTitle = "Blocked Pack",
            durationSeconds = 15,
            dailyDisplayHours = 1,
            campaignDays = 5,
            placementMode = AdPlacementMode.OWNER_RECOMMENDED,
            targetChannelId = "",
            targetChannelName = "",
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.BKASH.code,
            paymentTransactionRef = "BKX112233",
            packageId = lockedPkg.id
        )
        assertTrue(blockedDisabledPkg.isFailure)
    }

    @Test
    fun full_playback_serving_pause_metrics_and_csv_export_work() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val advertiser = repo.signInWithGoogleProfile("Apex Corp", "ads@apex.com").getOrThrow()
        val creator = repo.signInWithGoogleProfile("Cine Creator", "cine@youdvd.com").getOrThrow()
        val channel = repo.createChannel(creator.id, "Cine World", "+8801811223344", "cine@youdvd.com").getOrThrow()

        // Submit 1 Video Ad (targetImpressions = 2 via package) and 1 Homepage Banner Ad
        val videoPkg = repo.ownerUpsertAdPackage(
            owner.id,
            AdPackageEntity(
                id = "pkg_2imp",
                name = "Mini Video Pack",
                nameBn = "মিনি প্যাক",
                adTypeCode = "SKIPPABLE_VIDEO",
                durationSeconds = 15,
                isSkippable = true,
                skipAfterSeconds = 5,
                dailyMinutesLimit = 60,
                campaignDays = 7,
                targetImpressions = 2L,
                priceBdt = 1000.0,
                isEnabled = true
            )
        ).getOrThrow()

        val videoAd = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Apex Corp",
            contactPersonName = "Hasan Ali",
            phoneNumber = "1811223344",
            email = "ads@apex.com",
            adVideoUri = "content://ad/video.mp4",
            adVideoTitle = "Apex Mega Ad",
            durationSeconds = 15,
            dailyDisplayHours = 1,
            campaignDays = 7,
            placementMode = AdPlacementMode.SPECIFIC_CHANNEL,
            targetChannelId = channel.id,
            targetChannelName = channel.name,
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.NAGAD.code,
            paymentTransactionRef = "NGD778899",
            packageId = videoPkg.id
        ).getOrThrow()

        val bannerAd = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Apex Corp",
            contactPersonName = "Hasan Ali",
            phoneNumber = "1811223344",
            email = "ads@apex.com",
            adVideoUri = "content://ad/banner.png",
            adVideoTitle = "Home Banner Promo",
            durationSeconds = 15,
            dailyDisplayHours = 2,
            campaignDays = 7,
            placementMode = AdPlacementMode.OWNER_RECOMMENDED,
            targetChannelId = "",
            targetChannelName = "Owner Choice",
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.BKASH.code,
            paymentTransactionRef = "BKS556677",
            adTypeCode = AdTypeOption.HOME_BANNER.code,
            adFileType = "BANNER"
        ).getOrThrow()

        // Approve & launch both
        listOf(videoAd.id, bannerAd.id).forEach { id ->
            repo.ownerVerifyAdVideo(owner.id, id, true, "OK").getOrThrow()
            repo.ownerVerifyAdPayment(owner.id, id, false, true, "Paid").getOrThrow()
            repo.ownerUpdateAdCampaignStatus(owner.id, id, AdCampaignStatus.RUNNING, channel.id, "", "Live").getOrThrow()
        }

        // Video slot returns videoAd, NOT bannerAd; Banner slot returns bannerAd
        val allAfterLaunch = repo.allAdCampaigns.first()
        val matchedVideo = repo.adEngine.findMatchingRunningAd(allAfterLaunch, channel.id, channel.name, "BD")
        assertEquals(videoAd.id, matchedVideo?.id)
        val matchedBanners = repo.adEngine.findMatchingRunningBannerAds(allAfterLaunch, "BD")
        assertEquals(listOf(bannerAd.id), matchedBanners.map { it.id })

        // Pause hides videoAd; Resume brings it back
        repo.ownerUpdateAdCampaignStatus(owner.id, videoAd.id, AdCampaignStatus.PAUSED, adminNote = "Paused check").getOrThrow()
        assertNull(repo.adEngine.findMatchingRunningAd(repo.allAdCampaigns.first(), channel.id, channel.name, "BD"))
        repo.ownerUpdateAdCampaignStatus(owner.id, videoAd.id, AdCampaignStatus.RUNNING, adminNote = "Resumed").getOrThrow()
        assertNotNull(repo.adEngine.findMatchingRunningAd(repo.allAdCampaigns.first(), channel.id, channel.name, "BD"))

        // Record real playback events -> metrics + campaign counters + auto-completion on targetImpressions
        repo.recordAdPlaybackEvent(videoAd.id, AdPlaybackEventType.IMPRESSION)
        repo.recordAdPlaybackEvent(videoAd.id, AdPlaybackEventType.SECONDS_WATCHED, secondsDelta = 15L)
        repo.recordAdPlaybackEvent(videoAd.id, AdPlaybackEventType.COMPLETED)
        repo.recordAdPlaybackEvent(videoAd.id, AdPlaybackEventType.IMPRESSION) // hits targetImpressions = 2 -> COMPLETED
        repo.recordAdPlaybackEvent(videoAd.id, AdPlaybackEventType.SKIPPED)
        repo.recordAdPlaybackEvent(bannerAd.id, AdPlaybackEventType.CLICK)

        val finalVideoAd = db.tuboxDao().getAdCampaignById(videoAd.id)!!
        assertEquals(2L, finalVideoAd.impressionsServed)
        assertEquals(1L, finalVideoAd.completedViews)
        assertEquals(1L, finalVideoAd.skipsCount)
        assertEquals(15L, finalVideoAd.displayedSecondsTotal)
        assertEquals(AdCampaignStatus.COMPLETED, finalVideoAd.status)

        // Once COMPLETED, videoAd is no longer served in active slot
        assertNull(repo.adEngine.findMatchingRunningAd(repo.allAdCampaigns.first(), channel.id, channel.name, "BD"))

        // Verify Advertiser Dashboard & Owner Revenue Reports + CSV export
        val advCampaigns = repo.observeUserAdCampaigns(advertiser.id).first()
        val advMetrics = repo.observeAdvertiserAdDailyMetrics(advertiser.id).first()
        val advSummary = repo.adEngine.buildAdvertiserDashboardSummary(advCampaigns, advMetrics, AdReportPeriod.DAILY)
        assertEquals(2L, advSummary.totalImpressions)
        assertEquals(1L, advSummary.completedViews)
        assertEquals(1L, advSummary.skipsCount)
        assertEquals(1L, advSummary.clicksCount)
        assertTrue(advSummary.periodBreakdown.isNotEmpty())

        val ownerSummary = repo.adEngine.buildOwnerAdRevenueSummary(
            campaigns = repo.allAdCampaigns.first(),
            packages = repo.allAdPackages.first(),
            metrics = repo.allAdDailyMetrics.first(),
            period = AdReportPeriod.MONTHLY
        )
        assertEquals(1, ownerSummary.totalAdvertisers)
        assertEquals(2, ownerSummary.totalCampaigns)
        assertTrue(ownerSummary.verifiedRevenueBdt >= 1000.0)
        assertTrue(ownerSummary.packageBreakdown.isNotEmpty())
        assertTrue(ownerSummary.advertiserBreakdown.isNotEmpty())

        val csvText = repo.adEngine.generateOwnerAdReportCsvContent(ownerSummary, repo.allAdCampaigns.first())
        assertTrue(csvText.contains("YOU DVD Ads Center"))
        assertTrue(csvText.contains("Apex Mega Ad"))
        assertTrue(csvText.contains("Home Banner Promo"))

        val exportResult = repo.exportOwnerAdReportCsv(context, ownerSummary, repo.allAdCampaigns.first())
        assertTrue(exportResult.isSuccess)
    }

    @Test
    fun owner_can_modify_active_campaign_terms() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val advertiser = repo.signInWithGoogleProfile("Skyline", "sky@line.com").getOrThrow()

        val camp = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Skyline Ltd",
            contactPersonName = "Tariq",
            phoneNumber = "1911223344",
            email = "sky@line.com",
            adVideoUri = "content://ad/sky.mp4",
            adVideoTitle = "Sky Promo",
            durationSeconds = 15,
            dailyDisplayHours = 1,
            campaignDays = 7,
            placementMode = AdPlacementMode.OWNER_RECOMMENDED,
            targetChannelId = "",
            targetChannelName = "Owner Choice",
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.BKASH.code,
            paymentTransactionRef = "TRX12345"
        ).getOrThrow()

        val modified = repo.ownerModifyAdCampaignTerms(
            actingUserId = owner.id,
            campaignId = camp.id,
            newCampaignDays = 21,
            newDailyMinutesLimit = 120,
            newTargetImpressions = 25000L,
            newSkipAfterSeconds = 8,
            newIsSkippable = true,
            note = "Extended by Owner"
        ).getOrThrow()

        assertEquals(21, modified.campaignDays)
        assertEquals(120, modified.dailyMinutesLimit)
        assertEquals(25000L, modified.targetImpressions)
        assertEquals(8, modified.skipAfterSecondsRule)
        assertTrue(modified.isSkippableRule)
        assertEquals("Extended by Owner", modified.adminNote)
    }
}
