package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxRepository
import com.example.model.AppLanguage
import com.example.model.TuboxRoute
import com.example.security.OwnerSecretTapDetector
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
class OwnerSecretLogoEntryTest {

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

    private fun advanceComposeQuietWindow(ms: Long) {
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(ms)
        ShadowLooper.idleMainLooper()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    @Test
    fun secret_tap_detector_requires_11_taps_within_15s_and_3s_quiet_wait() {
        var nowMs = 1_000L
        var triggerCount = 0
        val detector = OwnerSecretTapDetector(
            clockMs = { nowMs },
            onTriggered = { triggerCount += 1 }
        )

        // 1. Valid: 11 taps over 10,000ms (<= 15,000ms) + 3,000ms quiet wait with NO extra tap
        assertFalse(detector.registerTap())
        repeat(9) {
            nowMs += 1_000L
            assertFalse(detector.registerTap())
        }
        assertEquals(10, detector.currentTapCount())
        nowMs += 1_000L // 11th tap at 10,000ms total
        assertTrue(detector.registerTap())
        assertTrue(detector.isAwaitingQuietPeriod())
        assertEquals(0, triggerCount)

        // Not yet 3s -> must NOT trigger
        nowMs += 2_900L
        assertFalse(detector.evaluateElapsedTime())
        assertEquals(0, triggerCount)

        // Reaches 3s with zero extra taps -> triggers!
        nowMs += 100L
        assertTrue(detector.evaluateElapsedTime())
        assertEquals(1, triggerCount)
        assertEquals(0, detector.currentTapCount())

        // 2. Invalid: extra 12th tap during the 3s quiet period cancels the trigger
        nowMs += 5_000L
        assertFalse(detector.registerTap())
        repeat(10) {
            nowMs += 250L
            detector.registerTap()
        }
        assertTrue(detector.isAwaitingQuietPeriod())
        nowMs += 1_500L // Extra touch before 3s completes!
        assertFalse(detector.registerTap())
        assertFalse(detector.isAwaitingQuietPeriod())
        nowMs += 4_000L
        assertFalse(detector.evaluateElapsedTime())
        assertEquals(1, triggerCount)

        // 3. Invalid: 11 taps taking > 15s total resets instead of arming
        nowMs += 5_000L
        assertFalse(detector.registerTap())
        repeat(9) {
            nowMs += 1_500L // 9 * 1,500ms = 13,500ms
            assertFalse(detector.registerTap())
        }
        nowMs += 1_600L // 15,100ms > 15,000ms
        assertFalse(detector.registerTap())
        assertFalse(detector.isAwaitingQuietPeriod())
        assertEquals(1, detector.currentTapCount())
        nowMs += 4_000L
        assertFalse(detector.evaluateElapsedTime())
        assertEquals(1, triggerCount)

        // 4. Invalid: only 10 taps within 15s + long wait
        nowMs += 5_000L
        assertFalse(detector.registerTap())
        repeat(9) {
            nowMs += 200L
            assertFalse(detector.registerTap())
        }
        assertEquals(10, detector.currentTapCount())
        assertFalse(detector.isAwaitingQuietPeriod())
        nowMs += 5_000L
        assertFalse(detector.evaluateElapsedTime())
        assertEquals(1, triggerCount)
    }

    @Test
    fun mobile_drawer_hides_owner_box_drawer_logo_is_inert_and_home_logo_requires_11_taps_plus_3s_wait() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            val cfg = PlatformConfigEntity()
            val owner = vm.repository.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
            vm.repository.ownerUpdateAnimationSettings(owner.id) { it.copy(openingAnimationEnabled = false) }
            vm.repository.signOut()
            vm.setLanguage(AppLanguage.BENGALI)
        }

        var clockMs = 1_000L
        composeRule.setContent {
            TuboxTheme {
                TuboxAppShell(
                    vm = vm,
                    secretTapClockMs = { clockMs }
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Open three-line menu -> Owner Box option MUST NOT exist & drawer logo MUST NOT open Owner Box
        composeRule.onNodeWithTag("open_drawer_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("drawer_item_${TuboxRoute.TUBOX_OWNER.route}").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("কেউ টাচ করবেন না চ্যানেলের সমস্যা হতে পারে", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Do not touch", substring = true).fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("drawer_brand_logo").performClick()
        repeat(10) {
            clockMs += 200L
            composeRule.onNodeWithTag("drawer_brand_logo").performClick()
        }
        advanceComposeQuietWindow(3_500L)
        assertEquals(0, composeRule.onAllNodesWithTag("owner_unlock_gate").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("tubox_owner_console").fetchSemanticsNodes().size)

        // Check another page (Settings -> Upload hub) also does NOT expose Homepage logo trigger
        composeRule.onNodeWithTag("drawer_item_${TuboxRoute.SETTINGS.route}")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("topbar_back_btn").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, composeRule.onAllNodesWithTag("topbar_brand_icon_btn").fetchSemanticsNodes().size)

        // Return to Home
        composeRule.onNodeWithTag("topbar_back_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("topbar_brand_icon_btn").fetchSemanticsNodes().isNotEmpty()
        }

        // 2. 11 mobile touches within 15s + extra 12th touch at 1.5s -> MUST NOT open Owner Box
        clockMs += 5_000L
        composeRule.onNodeWithTag("topbar_brand_icon_btn").performTouchInput { click() }
        repeat(10) {
            clockMs += 300L
            composeRule.onNodeWithTag("topbar_brand_icon_btn").performTouchInput { click() }
        }
        advanceComposeQuietWindow(1_500L)
        assertEquals(0, composeRule.onAllNodesWithTag("owner_unlock_gate").fetchSemanticsNodes().size)
        clockMs += 1_500L
        composeRule.onNodeWithTag("topbar_brand_icon_btn").performTouchInput { click() } // 12th extra touch!
        advanceComposeQuietWindow(3_500L)
        assertEquals(0, composeRule.onAllNodesWithTag("owner_unlock_gate").fetchSemanticsNodes().size)

        // 3. Valid: 11 mobile touches within 15s, wait 2s (not open yet), wait past 3s with NO extra touch -> opens password gate
        clockMs += 5_000L
        composeRule.onNodeWithTag("topbar_brand_icon_btn").performTouchInput { click() }
        repeat(10) {
            clockMs += 400L // 10 * 400 = 4,000ms <= 15,000ms
            composeRule.onNodeWithTag("topbar_brand_icon_btn").performTouchInput { click() }
        }
        advanceComposeQuietWindow(2_000L)
        assertEquals(0, composeRule.onAllNodesWithTag("owner_unlock_gate").fetchSemanticsNodes().size)

        advanceComposeQuietWindow(1_200L)
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("owner_unlock_gate").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("owner_unlock_gate").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("tubox_owner_console").fetchSemanticsNodes().size)

        // 4. Wrong password is rejected; valid Owner password unlocks Owner Panel
        composeRule.onNodeWithTag("owner_pin_input").performTextInput("0000")
        composeRule.onNodeWithTag("unlock_tubox_owner_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("tubox_owner_console").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("owner_pin_input").performTextClearance()
        composeRule.onNodeWithTag("owner_pin_input").performTextInput(PlatformConfigEntity().ownerPin)
        composeRule.onNodeWithTag("unlock_tubox_owner_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("tubox_owner_console").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tubox_owner_console").assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    @Config(sdk = [36], qualifiers = "w1080dp-h800dp")
    fun computer_mouse_clicks_on_home_logo_open_owner_box_after_3s_quiet_wait() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            val cfg = PlatformConfigEntity()
            val owner = vm.repository.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
            vm.repository.ownerUpdateAnimationSettings(owner.id) { it.copy(openingAnimationEnabled = false) }
            vm.repository.signOut()
            vm.setLanguage(AppLanguage.ENGLISH)
        }

        var clockMs = 5_000L
        composeRule.setContent {
            TuboxTheme {
                TuboxAppShell(
                    vm = vm,
                    secretTapClockMs = { clockMs }
                )
            }
        }
        composeRule.waitForIdle()

        // 11 mouse clicks within 15s on Homepage logo
        composeRule.onNodeWithTag("topbar_brand_icon_btn").performMouseInput { click() }
        repeat(10) {
            clockMs += 500L // 10 * 500ms = 5,000ms <= 15,000ms
            composeRule.onNodeWithTag("topbar_brand_icon_btn").performMouseInput { click() }
        }
        // Not open before 3s quiet wait
        advanceComposeQuietWindow(2_200L)
        assertEquals(0, composeRule.onAllNodesWithTag("owner_unlock_gate").fetchSemanticsNodes().size)

        // Opens once 3s elapses without extra click
        advanceComposeQuietWindow(1_000L)
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("owner_unlock_gate").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("owner_unlock_gate").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("tubox_owner_console").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("owner_pin_input").performTextInput(PlatformConfigEntity().ownerPin)
        composeRule.onNodeWithTag("unlock_tubox_owner_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("tubox_owner_console").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tubox_owner_console").assertIsDisplayed()
    }

    @Test
    fun regular_users_and_channel_owners_are_strictly_blocked_from_owner_panel() = runTest {
        val cfg = PlatformConfigEntity()
        val regularUser = repo.signInWithGoogleProfile("Normal Viewer", "viewer@youdvd.com").getOrThrow()
        assertFalse(regularUser.isAppOwner)
        assertTrue(repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, regularUser.id).isFailure)

        val channelOwner = repo.signInWithGoogleProfile("Creator Person", "creator@youdvd.com").getOrThrow()
        repo.createChannel(channelOwner.id, "Creator Studio Ch", "+8801711889900", "creator@youdvd.com").getOrThrow()
        assertFalse(channelOwner.isAppOwner)
        assertTrue(repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, channelOwner.id).isFailure)
    }

    @Test
    fun signed_in_channel_owner_triggering_11_taps_sees_access_denied_and_cannot_open_owner_panel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            val cfg = PlatformConfigEntity()
            val owner = vm.repository.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
            vm.repository.ownerUpdateAnimationSettings(owner.id) { it.copy(openingAnimationEnabled = false) }
            vm.repository.signOut()

            val creator = vm.repository.signInWithGoogleProfile("Channel Creator", "channelowner@youdvd.com").getOrThrow()
            vm.repository.createChannel(creator.id, "My Creator TV", "+8801711334455", "channelowner@youdvd.com").getOrThrow()
            vm.setLanguage(AppLanguage.BENGALI)
        }

        var clockMs = 1_000L
        composeRule.setContent {
            TuboxTheme {
                TuboxAppShell(
                    vm = vm,
                    secretTapClockMs = { clockMs }
                )
            }
        }
        composeRule.waitForIdle()

        // 11 taps within 15s + 3s quiet wait on Homepage logo
        composeRule.onNodeWithTag("topbar_brand_icon_btn").performClick()
        repeat(10) {
            clockMs += 300L
            composeRule.onNodeWithTag("topbar_brand_icon_btn").performClick()
        }
        advanceComposeQuietWindow(3_200L)

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            composeRule.onAllNodesWithTag("owner_non_owner_blocked_view").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("owner_non_owner_blocked_view").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("owner_unlock_gate").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("tubox_owner_console").fetchSemanticsNodes().size)
    }
}
