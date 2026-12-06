package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.AdCampaignEntity
import com.example.data.local.AdPlatformConfigEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxRepository
import com.example.localization.TuboxStrings
import com.example.model.AdCampaignStatus
import com.example.model.AdPlacementDeviceScope
import com.example.model.AdPlacementSlot
import com.example.model.AdReportPeriod
import com.example.model.AppLanguage
import com.example.ui.screens.TuboxOwnerScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerUnifiedAdManagementTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var repo: TuboxRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TuboxRepository(
            dao = db.tuboxDao(),
            prefs = UserPreferencesDataStore(context),
            aiKeyStore = AiSecureKeyStore(context),
            appContext = context
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun room_default_publishers_and_all_11_placement_slots_persist_correctly() = runTest {
        val dao = db.tuboxDao()
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()

        // Seed default publishers like TuboxDatabase.onOpen
        TuboxDatabase.ensureDefaultAdPublishersData(dao)
        val seeded = dao.getAllAdPublishersSync()
        assertEquals(4, seeded.size)
        assertTrue(seeded.any { it.name == "Google Ads" })
        assertTrue(seeded.any { it.name == "Facebook Ads" })
        assertTrue(seeded.any { it.name == "YouTube Ads" })
        assertTrue(seeded.any { it.name == "Local Ads" })

        // Save all 11 placement slots with HOME_OTHER + SIDEBAR disabled and MOBILE_ONLY targeting
        val customSlots = AdPlacementSlot.entries.associateWith { slot ->
            slot != AdPlacementSlot.HOME_OTHER && slot != AdPlacementSlot.SIDEBAR
        }
        val savedCfg = repo.ownerSavePlacementSettings(
            actingUserId = owner.id,
            slotStates = customSlots,
            deviceScope = AdPlacementDeviceScope.MOBILE_ONLY
        ).getOrThrow()

        assertFalse(repo.intelligenceEngine.isPlacementEnabled(savedCfg, AdPlacementSlot.HOME_OTHER))
        assertFalse(repo.intelligenceEngine.isPlacementEnabled(savedCfg, AdPlacementSlot.SIDEBAR))
        assertTrue(repo.intelligenceEngine.isPlacementEnabled(savedCfg, AdPlacementSlot.LIVE_STREAM))
        assertEquals(AdPlacementDeviceScope.MOBILE_ONLY.code, savedCfg.placementDeviceScope)

        // Banner matcher respects HOME_OTHER / LIVE_STREAM / SIDEBAR switches
        val now = System.currentTimeMillis()
        val liveBanner = AdCampaignEntity(
            id = "camp_slot_test_1",
            applicantUserId = owner.id,
            companyName = "Slot Banner Corp",
            contactPersonName = "Owner",
            phoneNumber = "+8801700000001",
            email = "owner@youdvd.app",
            adVideoUri = "https://cdn.youdvd.app/banner.jpg",
            adVideoTitle = "Slot Test Banner",
            durationSeconds = 10,
            dailyDisplayHours = 6,
            campaignDays = 10,
            placementMode = "OWNER_RECOMMENDED",
            targetCountriesCsv = "BD",
            totalPriceBdt = 2000.0,
            paymentRegion = "BANGLADESH",
            paymentMethodCode = "OWNER_DIRECT",
            adTypeCode = "HOME_BANNER",
            placementSlotsCsv = "HOME_OTHER,LIVE_STREAM,SIDEBAR",
            paymentVerified = true,
            videoReviewedByOwner = true,
            status = AdCampaignStatus.RUNNING,
            startDateMs = now - 60_000L,
            endDateMs = now + 86_400_000L
        )
        assertTrue(
            repo.adEngine.findMatchingRunningBannerAds(
                campaigns = listOf(liveBanner),
                viewerCountryCode = "BD",
                nowMs = now,
                placementSlot = AdPlacementSlot.HOME_OTHER,
                adConfig = savedCfg
            ).isEmpty()
        )
        assertEquals(
            1,
            repo.adEngine.findMatchingRunningBannerAds(
                campaigns = listOf(liveBanner),
                viewerCountryCode = "BD",
                nowMs = now,
                placementSlot = AdPlacementSlot.LIVE_STREAM,
                adConfig = savedCfg
            ).size
        )
        assertTrue(
            repo.adEngine.findMatchingRunningBannerAds(
                campaigns = listOf(liveBanner),
                viewerCountryCode = "BD",
                nowMs = now,
                placementSlot = AdPlacementSlot.SIDEBAR,
                adConfig = savedCfg
            ).isEmpty()
        )
    }

    @Test
    fun publisher_crud_direct_campaign_weekly_summary_and_security_guards_work() = runTest {
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val normalUser = repo.signInWithGoogleProfile("Regular User", "regular@youdvd.com").getOrThrow()

        // Non-owner must be blocked from publisher CRUD & direct campaign creation
        assertTrue(
            repo.ownerUpsertAdPublisher(
                actingUserId = normalUser.id,
                publisherId = null,
                name = "Unauthorized Net",
                publisherType = "LOCAL_ADS",
                contactName = "Nobody",
                contactEmail = "no@test.com",
                contactPhone = "01700000000",
                countryCode = "BD",
                networkOrGatewayId = "NET-0",
                revenueSharePercent = 50.0,
                notes = "",
                status = "ACTIVE"
            ).isFailure
        )

        // Owner creates, toggles, edits, and deletes a publisher
        val createdPub = repo.ownerUpsertAdPublisher(
            actingUserId = owner.id,
            publisherId = null,
            name = "bKash Promo Network",
            publisherType = "CUSTOM_NETWORK",
            contactName = "Kamrul Hasan",
            contactEmail = "kamrul@youdvd.com",
            contactPhone = "+8801712345678",
            countryCode = "BD",
            networkOrGatewayId = "BKASH-AD-99",
            revenueSharePercent = 75.0,
            notes = "Verified partner",
            status = "ACTIVE"
        ).getOrThrow()
        assertEquals("bKash Promo Network", createdPub.name)

        val pausedPub = repo.ownerToggleAdPublisherStatus(owner.id, createdPub.id, "PAUSED").getOrThrow()
        assertEquals("PAUSED", pausedPub.status)

        repo.ownerDeleteAdPublisher(owner.id, createdPub.id).getOrThrow()
        assertFalse(db.tuboxDao().getAllAdPublishersSync().any { it.id == createdPub.id })

        // Owner creates direct campaign targeting BD + US
        val createdCamp = repo.ownerCreateDirectAdCampaign(
            actingUserId = owner.id,
            campaignName = "Eid Mega Launch",
            descriptionNote = "Top holiday campaign",
            mediaUri = "https://cdn.youdvd.app/eid.mp4",
            adFileType = "VIDEO",
            adTypeCode = "SKIPPABLE_VIDEO",
            durationDays = 15,
            startDateMs = System.currentTimeMillis() - 10_000L,
            targetCountries = listOf("BD", "US"),
            targetChannelId = "",
            targetChannelName = "",
            targetVideoId = "",
            budgetBdt = 5000.0,
            paymentMethodCode = "OWNER_DIRECT",
            placementSlots = setOf(AdPlacementSlot.HOME_PAGE, AdPlacementSlot.VIDEO_PLAYER_BEFORE),
            launchImmediately = true
        ).getOrThrow().copy(
            impressionsServed = 1200L,
            clicksCount = 150L,
            completedViews = 800L,
            skipsCount = 200L,
            remainingBudgetBdt = 3500.0
        )

        // Verify WEEKLY breakdown + totalClicks + totalSpendBdt + countryBreakdown + CSV export
        val summary = repo.adEngine.buildOwnerAdRevenueSummary(
            campaigns = listOf(createdCamp),
            packages = emptyList(),
            metrics = emptyList(),
            period = AdReportPeriod.WEEKLY
        )
        assertEquals(150L, summary.totalClicks)
        assertEquals(1500.0, summary.totalSpendBdt, 0.01)
        assertTrue(summary.countryBreakdown.any { it.countryCode == "BD" && it.clicks == 150L })
        assertTrue(summary.periodBreakdown.isNotEmpty())

        val csv = repo.adEngine.generateOwnerAdReportCsvContent(summary, listOf(createdCamp))
        assertTrue(csv.contains("Eid Mega Launch"))
        assertTrue(csv.contains("5000.0"))
    }

    @Test
    fun owner_panel_consolidates_sidebar_opens_all_5_fullscreen_pages_and_switches_language() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            val cfg = PlatformConfigEntity()
            vm.repository.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
            TuboxDatabase.ensureDefaultAdPublishersData(TuboxDatabase.getInstance(app).tuboxDao())
            vm.setLanguage(AppLanguage.BENGALI)
        }

        composeRule.setContent {
            val lang by vm.language.collectAsStateWithLifecycle()
            TuboxTheme {
                TuboxOwnerScreen(
                    vm = vm,
                    strings = TuboxStrings.forLanguage(lang)
                )
            }
        }

        // 1. Unlock Owner Gate
        composeRule.waitUntil(timeoutMillis = 8000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("owner_pin_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("owner_pin_input").performTextInput("dulal1525")
        composeRule.onNodeWithTag("unlock_tubox_owner_btn").performClick()

        composeRule.waitUntil(timeoutMillis = 8000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("tubox_owner_console").fetchSemanticsNodes().isNotEmpty()
        }

        // 2. Open Sidebar Drawer & Assert 1 unified entry and 0 duplicate old entries
        composeRule.onNodeWithTag("owner_sidebar_toggle_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("owner_ad_management_tab").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("owner_ad_management_tab").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_nav_placement").assertDoesNotExist()
        composeRule.onNodeWithTag("owner_nav_publisher").assertDoesNotExist()
        composeRule.onNodeWithTag("owner_nav_campaign").assertDoesNotExist()
        composeRule.onNodeWithTag("owner_nav_report").assertDoesNotExist()

        // 3. Open Ad Management Menu & verify all 5 section cards
        composeRule.onNodeWithTag("owner_ad_management_tab").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("owner_ad_mgmt_menu_page").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("owner_ad_mgmt_menu_page").assertIsDisplayed()

        val pagesToVerify = listOf(
            Triple("ad_mgmt_menu_card_dashboard", "ad_mgmt_page_dashboard", "বিজ্ঞাপন ড্যাশবোর্ড"),
            Triple("ad_mgmt_menu_card_placement", "ad_mgmt_page_placement", "বিজ্ঞাপন স্থান নির্ধারণ"),
            Triple("ad_mgmt_menu_card_publisher", "ad_mgmt_page_publisher", "বিজ্ঞাপন প্রকাশক"),
            Triple("ad_mgmt_menu_card_campaign", "ad_mgmt_page_campaign", "বিজ্ঞাপন ক্যাম্পেইন"),
            Triple("ad_mgmt_menu_card_reports", "ad_mgmt_page_reports", "বিজ্ঞাপন রিপোর্ট ও বিশ্লেষণ")
        )

        // 4. Open each of the 5 pages in full-screen mode and return via back icon
        pagesToVerify.forEach { (cardTag, pageTag, bnTitle) ->
            composeRule.onNodeWithTag("owner_ad_mgmt_menu_page").performScrollToNode(hasTestTag(cardTag))
            composeRule.onNodeWithTag(cardTag).performClick()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                ShadowLooper.idleMainLooper()
                composeRule.onAllNodesWithTag(pageTag).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("ad_mgmt_fullscreen_scaffold").assertIsDisplayed()
            composeRule.onNodeWithTag("ad_mgmt_fullscreen_title").assertTextEquals(bnTitle)
            composeRule.onNodeWithTag("ad_mgmt_back_btn").performClick()
            composeRule.waitUntil(timeoutMillis = 5000L) {
                ShadowLooper.idleMainLooper()
                composeRule.onAllNodesWithTag("owner_ad_mgmt_menu_page").fetchSemanticsNodes().isNotEmpty()
            }
        }

        // 5. Open Placement Page & toggle language between Bengali <-> English dynamically
        composeRule.onNodeWithTag("owner_ad_mgmt_menu_page").performScrollToNode(hasTestTag("ad_mgmt_menu_card_placement"))
        composeRule.onNodeWithTag("ad_mgmt_menu_card_placement").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("ad_mgmt_page_placement").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("ad_mgmt_fullscreen_title").assertTextEquals("বিজ্ঞাপন স্থান নির্ধারণ")
        composeRule.onNodeWithTag("ad_mgmt_lang_toggle_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithText("Ad Placement").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("ad_mgmt_fullscreen_title").assertTextEquals("Ad Placement")
        composeRule.onNodeWithTag("placement_switch_HOME_OTHER").performClick()
        composeRule.onNodeWithTag("ad_mgmt_page_placement").performScrollToNode(hasTestTag("ad_placement_save_btn"))
        composeRule.onNodeWithTag("ad_placement_save_btn").performClick()
        composeRule.onNodeWithTag("ad_mgmt_back_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("owner_ad_mgmt_menu_page").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("owner_ad_mgmt_menu_page").performScrollToNode(hasTestTag("ad_mgmt_menu_card_dashboard"))
        composeRule.onNodeWithText("Ad Dashboard").assertIsDisplayed()
    }
}
