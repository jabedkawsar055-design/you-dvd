package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.localization.AdPromotionLocalizedStrings
import com.example.localization.TuboxStrings
import com.example.model.AdBangladeshPaymentMethod
import com.example.model.AdCampaignStatus
import com.example.model.AdCountryOption
import com.example.model.AdEntityType
import com.example.model.AdPaymentRegion
import com.example.model.AdPlacementMode
import com.example.model.AdReportPeriod
import com.example.model.AdSpecialPackage
import com.example.model.AdTypeOption
import com.example.model.AppLanguage
import com.example.ui.screens.AdPromotionScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class AdsCenterRedesignLocalizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun all_15_languages_and_all_enums_are_fully_localized() {
        val supported = AdPromotionLocalizedStrings.supportedLanguages()
        assertEquals(AppLanguage.entries.toSet(), supported)

        val en = AdPromotionLocalizedStrings.forLanguage(AppLanguage.ENGLISH)

        AppLanguage.entries.forEach { lang ->
            val str = AdPromotionLocalizedStrings.forLanguage(lang)
            assertTrue("title blank for $lang", str.title.isNotBlank())
            assertTrue("heroBannerTitlePage1 blank for $lang", str.heroBannerTitlePage1.isNotBlank())
            assertTrue("applyNowCta blank for $lang", str.applyNowCta.isNotBlank())
            assertTrue("completeRegistrationCta blank for $lang", str.completeRegistrationCta.isNotBlank())
            assertTrue("submitAndPromoteCta blank for $lang", str.submitAndPromoteCta.isNotBlank())
            assertTrue("safePromotionBullet blank for $lang", str.safePromotionBullet.isNotBlank())
            assertTrue("accurateReportBullet blank for $lang", str.accurateReportBullet.isNotBlank())
            assertTrue("tabAdvertiseShort blank for $lang", str.tabAdvertiseShort.isNotBlank())
            assertTrue("tabAdvertiserShort blank for $lang", str.tabAdvertiserShort.isNotBlank())
            assertTrue("tabUploadPromoteShort blank for $lang", str.tabUploadPromoteShort.isNotBlank())

            if (lang != AppLanguage.ENGLISH) {
                assertFalse("applyNowCta should differ from EN for $lang", str.applyNowCta == en.applyNowCta)
                assertFalse("completeRegistrationCta should differ from EN for $lang", str.completeRegistrationCta == en.completeRegistrationCta)
                assertFalse("submitAndPromoteCta should differ from EN for $lang", str.submitAndPromoteCta == en.submitAndPromoteCta)
            }

            AdCampaignStatus.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            AdEntityType.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            AdTypeOption.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            AdReportPeriod.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            AdPlacementMode.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            AdCountryOption.entries.forEach {
                assertTrue(it.displayName(lang).isNotBlank())
                assertTrue(it.stateLabel(lang).isNotBlank())
                assertTrue(it.postalLabel(lang).isNotBlank())
            }
            AdPaymentRegion.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            AdBangladeshPaymentMethod.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
            AdSpecialPackage.entries.forEach { assertTrue(it.label(lang).isNotBlank()) }
        }
    }

    @Test
    fun three_redesigned_pages_full_flow_pricing_and_back_button_work() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val signedUser = runBlocking(Dispatchers.IO) {
            val u = vm.repository.signInWithGoogleProfile("Redesign Advertiser", "redesign@youdvd.com").getOrThrow()
            vm.repository.setLanguage(AppLanguage.BENGALI)
            u
        }

        var backPressedCount = 0
        composeRule.setContent {
            TuboxTheme {
                AdPromotionScreen(
                    vm = vm,
                    strings = TuboxStrings.forLanguage(AppLanguage.BENGALI),
                    onBack = { backPressedCount++ }
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5000L) {
            ShadowLooper.idleMainLooper()
            vm.currentUserId.value == signedUser.id && vm.language.value == AppLanguage.BENGALI
        }
        composeRule.waitForIdle()

        // Verify Page 1 and top-left circular Back button
        composeRule.onNodeWithTag("ad_promotion_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("ads_page_1_advertise").assertIsDisplayed()
        val backBounds = composeRule.onNodeWithTag("ads_center_back_btn")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        assertTrue("Back button should sit near top-left", backBounds.left < 120f && backBounds.top < 160f)

        // Select 30s duration, 6h daily, 15 days and verify pricing breakdown matches engine
        composeRule.onNodeWithTag("ads_page_1_advertise").performScrollToNode(hasTestTag("ad_duration_chip_30"))
        composeRule.onNodeWithTag("ad_duration_chip_30").performClick()

        composeRule.onNodeWithTag("ads_page_1_advertise").performScrollToNode(hasTestTag("ad_daily_hours_chip_6"))
        composeRule.onNodeWithTag("ad_daily_hours_chip_6").performClick()

        composeRule.onNodeWithTag("ads_page_1_advertise").performScrollToNode(hasTestTag("ad_days_chip_15"))
        composeRule.onNodeWithTag("ad_days_chip_15").performClick()

        val expectedPricing = runBlocking(Dispatchers.IO) {
            val cfg = vm.adPlatformConfig.first()
            vm.repository.calculateAdPricing(
                config = cfg,
                durationSeconds = 30,
                dailyHours = 6,
                campaignDays = 15,
                countryCodes = listOf("BD"),
                specialPackage = AdSpecialPackage.NONE
            )
        }
        val expectedBdtStr = "৳${"%.0f".format(expectedPricing.totalBdt)}"

        composeRule.onNodeWithTag("ads_page_1_advertise").performScrollToNode(hasTestTag("ad_total_price_text"))
        composeRule.onNodeWithTag("ad_total_price_text").assertTextContains(expectedBdtStr, substring = true)

        // Advance Page 1 -> Page 2 via Apply Now CTA
        composeRule.onNodeWithTag("ads_page_1_advertise").performScrollToNode(hasTestTag("ad_page1_apply_cta"))
        composeRule.onNodeWithTag("ad_page1_apply_cta").performClick()
        composeRule.onNodeWithTag("ads_page_2_advertiser").assertIsDisplayed()

        // Test inline validation when Company Name is blank
        composeRule.onNodeWithTag("ads_page_2_advertiser").performScrollToNode(hasTestTag("ad_page2_complete_cta"))
        composeRule.onNodeWithTag("ad_page2_complete_cta").performClick()
        composeRule.onNodeWithTag("ads_page_2_advertiser").performScrollToNode(hasTestTag("ad_page2_error_banner"))
        composeRule.onNodeWithTag("ad_page2_error_banner").assertIsDisplayed()

        // Fill Company, Contact, City, Phone, Email and advance Page 2 -> Page 3
        composeRule.onNodeWithTag("ads_page_2_advertiser").performScrollToNode(hasTestTag("ad_company_name_input"))
        composeRule.onNodeWithTag("ad_company_name_input").performTextReplacement("Padma Media Ltd")
        composeRule.onNodeWithTag("ads_page_2_advertiser").performScrollToNode(hasTestTag("ad_contact_name_input"))
        composeRule.onNodeWithTag("ad_contact_name_input").performTextReplacement("Sajid Hasan")
        composeRule.onNodeWithTag("ads_page_2_advertiser").performScrollToNode(hasTestTag("ad_city_input"))
        composeRule.onNodeWithTag("ad_city_input").performTextReplacement("Dhaka")
        composeRule.onNodeWithTag("ads_page_2_advertiser").performScrollToNode(hasTestTag("ad_phone_input"))
        composeRule.onNodeWithTag("ad_phone_input").performTextReplacement("01712345678")
        composeRule.onNodeWithTag("ads_page_2_advertiser").performScrollToNode(hasTestTag("ad_email_input"))
        composeRule.onNodeWithTag("ad_email_input").performTextReplacement("ads@padmamedia.com")

        composeRule.onNodeWithTag("ads_page_2_advertiser").performScrollToNode(hasTestTag("ad_page2_complete_cta"))
        composeRule.onNodeWithTag("ad_page2_complete_cta").performClick()
        composeRule.onNodeWithTag("ads_page_3_upload_promote").assertIsDisplayed()

        // Fill Page 3 Video URI, Title, Start Date, Txn Ref and submit campaign
        composeRule.onNodeWithTag("ads_page_3_upload_promote").performScrollToNode(hasTestTag("ad_video_uri_input"))
        composeRule.onNodeWithTag("ad_video_uri_input").performScrollTo().performTextReplacement("content://media/promo_spot.mp4")
        composeRule.onNodeWithTag("ads_page_3_upload_promote").performScrollToNode(hasTestTag("ad_video_title_input"))
        composeRule.onNodeWithTag("ad_video_title_input").performScrollTo().performTextReplacement("Winter Megamall Launch")
        composeRule.onNodeWithTag("ads_page_3_upload_promote").performScrollToNode(hasTestTag("ad_preferred_start_input"))
        composeRule.onNodeWithTag("ad_preferred_start_input").performScrollTo().performTextReplacement("2026-12-20")
        composeRule.onNodeWithTag("ads_page_3_upload_promote").performScrollToNode(hasTestTag("ad_txn_ref_input"))
        composeRule.onNodeWithTag("ad_txn_ref_input").performScrollTo().performTextReplacement("BKASH-TXN-778899")

        val toasts = mutableListOf<String>()
        val toastJob = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined).launch {
            vm.toastMessages.collect { toasts += it }
        }

        composeRule.onNodeWithTag("ads_page_3_upload_promote").performScrollToNode(hasTestTag("ad_submit_btn"))
        composeRule.onNodeWithTag("ad_submit_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        val p3Errors = composeRule.onAllNodes(hasTestTag("ad_page3_error_banner")).fetchSemanticsNodes()
            .map { it.config.toString() }
        val p2Errors = composeRule.onAllNodes(hasTestTag("ad_page2_error_banner")).fetchSemanticsNodes()
            .map { it.config.toString() }

        runCatching {
            composeRule.waitUntil(timeoutMillis = 8000L) {
                ShadowLooper.idleMainLooper()
                runBlocking(Dispatchers.IO) { vm.repository.allAdCampaigns.first().isNotEmpty() }
            }
        }.onFailure { err ->
            toastJob.cancel()
            val all = runBlocking(Dispatchers.IO) { vm.repository.allAdCampaigns.first() }
            val uid = vm.currentUserId.value
            val my = vm.myAdCampaigns.value
            val chCount = runBlocking(Dispatchers.IO) { vm.repository.allChannels.first().size }
            val p2Shown = composeRule.onAllNodes(hasTestTag("ads_page_2_advertiser")).fetchSemanticsNodes().size
            val p3Shown = composeRule.onAllNodes(hasTestTag("ads_page_3_upload_promote")).fetchSemanticsNodes().size
            throw AssertionError(
                "Campaign submit failed: uid=$uid, ch=$chCount, p2=$p2Shown, p3=$p3Shown, all=${all.size}, my=${my.size}, p2Err=$p2Errors, p3Err=$p3Errors, toasts=$toasts, cause=${err.message}",
                err
            )
        }
        toastJob.cancel()

        val savedCampaign = runBlocking(Dispatchers.IO) { vm.repository.allAdCampaigns.first().first() }
        assertEquals("Padma Media Ltd", savedCampaign.companyName)
        assertEquals("Winter Megamall Launch", savedCampaign.adVideoTitle)
        assertEquals(30, savedCampaign.durationSeconds)
        assertEquals(15, savedCampaign.campaignDays)
        assertEquals(expectedPricing.totalBdt, savedCampaign.totalPriceBdt, 0.01)

        // Verify Dashboard renders live campaign
        composeRule.onNodeWithTag("ads_page_3_upload_promote").performScrollToNode(hasTestTag("advertiser_dashboard_tab"))
        composeRule.onNodeWithTag("advertiser_dashboard_tab").assertIsDisplayed()

        // Verify Back button triggers navigation callback
        composeRule.onNodeWithTag("ads_center_back_btn").performClick()
        assertEquals(1, backPressedCount)
    }

    @Test
    fun switching_languages_updates_ads_center_live_and_supports_rtl() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            vm.repository.setLanguage(AppLanguage.ENGLISH)
        }

        composeRule.setContent {
            TuboxTheme {
                AdPromotionScreen(
                    vm = vm,
                    strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH),
                    onBack = {}
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5000L) {
            ShadowLooper.idleMainLooper()
            vm.language.value == AppLanguage.ENGLISH
        }
        composeRule.waitForIdle()

        val enStrings = AdPromotionLocalizedStrings.forLanguage(AppLanguage.ENGLISH)
        composeRule.onNodeWithTag("ads_center_header_title").assertTextContains(enStrings.headerShortTitle)

        val checkLanguages = listOf(
            AppLanguage.ARABIC,
            AppLanguage.HINDI,
            AppLanguage.JAPANESE,
            AppLanguage.URDU
        )
        checkLanguages.forEach { lang ->
            runBlocking(Dispatchers.IO) { vm.repository.setLanguage(lang) }
            composeRule.waitUntil(timeoutMillis = 5000L) {
                ShadowLooper.idleMainLooper()
                vm.language.value == lang
            }
            composeRule.waitForIdle()
            val expected = AdPromotionLocalizedStrings.forLanguage(lang)
            composeRule.onNodeWithTag("ads_center_header_title").assertTextContains(expected.headerShortTitle)
        }

        // Verify Urdu CTA updates on Page 1 & RTL flag
        val urStrings = AdPromotionLocalizedStrings.forLanguage(AppLanguage.URDU)
        composeRule.onNodeWithTag("ads_page_1_advertise").performScrollToNode(hasTestTag("ad_page1_apply_cta"))
        composeRule.onNodeWithTag("ad_page1_apply_cta").assertTextContains(urStrings.applyNowCta)

        assertTrue(AppLanguage.ARABIC.isRtl)
        assertTrue(AppLanguage.URDU.isRtl)
        assertFalse(AppLanguage.BENGALI.isRtl)
        assertFalse(AppLanguage.ENGLISH.isRtl)
    }
}
