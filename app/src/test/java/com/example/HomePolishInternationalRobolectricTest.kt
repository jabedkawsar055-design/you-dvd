package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserEntity
import com.example.model.AppLanguage
import com.example.model.AppTextScale
import com.example.model.ChannelType
import com.example.model.TuboxRoute
import com.example.model.YouTubeSettingSection
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class HomePolishInternationalRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun prepareCleanOwnerDisabledOpeningAnim(vm: TuboxViewModel): String {
        return runBlocking(Dispatchers.IO) {
            val owner = vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
            vm.repository.ownerUpdateAnimationSettings(owner.id) {
                it.copy(
                    openingAnimationEnabled = false,
                    logoTargetHomeHeader = true
                )
            }
            vm.repository.signOut()
            owner.id
        }
    }

    private fun restoreOpeningAnim(vm: TuboxViewModel, ownerId: String) {
        if (ownerId.isNotEmpty()) {
            runBlocking(Dispatchers.IO) {
                vm.repository.ownerUpdateAnimationSettings(ownerId) {
                    it.copy(openingAnimationEnabled = true)
                }
            }
        }
    }

    private fun assertBrandTextHasNoEllipsisOrClip() {
        val brandNode = composeRule.onNodeWithTag("topbar_brand_icon_btn")
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val headerBounds = composeRule.onNodeWithTag("home_compact_header")
            .fetchSemanticsNode()
            .boundsInRoot
        val searchBounds = composeRule.onNodeWithTag("topbar_search_btn")
            .fetchSemanticsNode()
            .boundsInRoot

        assertTrue(
            "Brand mark right edge (${brandNode.boundsInRoot.right}) must fit before search icon (${searchBounds.left})",
            brandNode.boundsInRoot.right <= searchBounds.left + 1f
        )
        assertTrue(
            "Brand mark must sit inside header bounds",
            brandNode.boundsInRoot.left >= headerBounds.left - 1f
        )

        val youDvdNode = composeRule.onNode(
            hasText("YOU DVD") and hasAnyAncestor(hasTestTag("topbar_brand_icon_btn")),
            useUnmergedTree = true
        )
            .assertIsDisplayed()
            .fetchSemanticsNode()
        val layoutResults = mutableListOf<TextLayoutResult>()
        val getLayout = youDvdNode.config[SemanticsActions.GetTextLayoutResult]
        assertTrue("Expected text layout action on YOU DVD node", getLayout.action?.invoke(layoutResults) == true)
        val layout = layoutResults.first()
        assertFalse(
            "YOU DVD brand title must NEVER overflow or show '...' ellipsis",
            layout.hasVisualOverflow
        )
        assertFalse(
            "YOU DVD brand text must not contain ellipsis dots",
            youDvdNode.config[SemanticsProperties.Text].joinToString("") { it.text }.contains("...")
        )
    }

    private fun assertFiveBottomTabsAlignedInsideBar() {
        val barBounds = composeRule.onNodeWithTag("you_dvd_bottom_nav_bar")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .boundsInRoot
        val tags = listOf(
            "bottom_nav_home",
            "bottom_nav_shorts",
            "bottom_nav_video_upload",
            "bottom_nav_subscriptions",
            "bottom_nav_my_channel"
        )
        val tabBounds = tags.map { tag ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        tabBounds.forEachIndexed { idx, bounds ->
            assertTrue("Tab ${tags[idx]} must fit inside nav bar", bounds.left >= barBounds.left - 1f && bounds.right <= barBounds.right + 1f)
            if (idx > 0) {
                assertTrue(
                    "Tab ${tags[idx - 1]} must not overlap ${tags[idx]}",
                    tabBounds[idx - 1].right <= bounds.left + 1.5f
                )
            }
        }
    }

    @Test
    fun narrow_mobile_320dp_with_large_text_scale_shows_full_you_dvd_without_ellipsis() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val ownerId = prepareCleanOwnerDisabledOpeningAnim(vm)
        try {
            vm.setLanguage(AppLanguage.ENGLISH)
            composeRule.setContent {
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = baseDensity.density,
                        fontScale = baseDensity.fontScale * AppTextScale.LARGE.scaleFactor
                    )
                ) {
                    TuboxTheme {
                        Box(modifier = Modifier.size(width = 320.dp, height = 640.dp)) {
                            TuboxAppShell(vm = vm)
                        }
                    }
                }
            }
            composeRule.waitForIdle()

            assertBrandTextHasNoEllipsisOrClip()
            assertFiveBottomTabsAlignedInsideBar()
            composeRule.onNodeWithText("My Channel", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_my_channel_guest_icon", useUnmergedTree = true).assertIsDisplayed()
        } finally {
            restoreOpeningAnim(vm, ownerId)
        }
    }

    @Test
    fun tablet_desktop_1024dp_shows_full_you_dvd_and_aligned_5_tab_bottom_nav() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val ownerId = prepareCleanOwnerDisabledOpeningAnim(vm)
        try {
            vm.setLanguage(AppLanguage.ENGLISH)
            composeRule.setContent {
                TuboxTheme {
                    // Simulate tablet/desktop wide width constraints cleanly in single sandbox
                    Box(modifier = Modifier.size(width = 1024.dp, height = 768.dp)) {
                        TuboxAppShell(vm = vm)
                    }
                }
            }
            composeRule.waitForIdle()

            assertBrandTextHasNoEllipsisOrClip()
            assertFiveBottomTabsAlignedInsideBar()
            composeRule.onNodeWithText("My Channel", useUnmergedTree = true).assertIsDisplayed()
        } finally {
            restoreOpeningAnim(vm, ownerId)
        }
    }

    @Test
    fun my_channel_bottom_nav_state1_guest_shows_slim_icon_and_fixed_my_channel_label_in_bengali() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val ownerId = prepareCleanOwnerDisabledOpeningAnim(vm)

        try {
            runBlocking(Dispatchers.IO) { vm.repository.setLanguage(AppLanguage.BENGALI) }
            composeRule.setContent {
                TuboxTheme {
                    TuboxAppShell(vm = vm)
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("bottom_nav_my_channel_guest_icon", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithText("My Channel", useUnmergedTree = true).assertIsDisplayed()
            assertEquals(0, composeRule.onAllNodesWithText("আমার চ্যানেল", useUnmergedTree = true).fetchSemanticsNodes().size)
            assertEquals(0, composeRule.onAllNodesWithTag("bottom_nav_my_channel_initial", useUnmergedTree = true).fetchSemanticsNodes().size)
            assertEquals(0, composeRule.onAllNodesWithTag("bottom_nav_my_channel_logo", useUnmergedTree = true).fetchSemanticsNodes().size)
        } finally {
            runBlocking(Dispatchers.IO) { vm.repository.setLanguage(AppLanguage.ENGLISH) }
            restoreOpeningAnim(vm, ownerId)
        }
    }

    @Test
    fun my_channel_bottom_nav_state2_signed_in_user_shows_first_letter_in_bengali_and_keeps_profile_separate() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val ownerId = prepareCleanOwnerDisabledOpeningAnim(vm)
        val suffix = System.nanoTime().toString().takeLast(6)
        var createdUserId = ""
        var createdChannelId = ""

        try {
            runBlocking(Dispatchers.IO) {
                val user = vm.repository.registerGeneralUserWithMobile(
                    fullName = "Shakil Ahmed",
                    countryDialCode = "+880",
                    mobileNumber = "01711$suffix",
                    email = "shakil$suffix@youdvd.test"
                ).getOrThrow()
                createdUserId = user.id

                // Even with channel created WITHOUT logo, shows registered user initial "S"
                val channel = vm.repository.createChannel(
                    ownerUserId = createdUserId,
                    name = "Dhaka Vision Studio",
                    phone = "+8801711$suffix",
                    email = "shakil$suffix@youdvd.test",
                    channelType = ChannelType.CREATOR,
                    nidNumber = "1234567890",
                    nidFrontImageUri = "content://test/nid_front.jpg",
                    nidBackImageUri = "content://test/nid_back.jpg",
                    selfieImageUri = "content://test/selfie.jpg"
                ).getOrThrow()
                createdChannelId = channel.id

                // Duplicate second channel for same user must be blocked
                val duplicateAttempt = vm.repository.createChannel(
                    ownerUserId = createdUserId,
                    name = "Second Channel",
                    phone = "+8801711$suffix",
                    email = "shakil$suffix@youdvd.test",
                    nidNumber = "1234567890",
                    nidFrontImageUri = "content://test/nid_front.jpg",
                    nidBackImageUri = "content://test/nid_back.jpg",
                    selfieImageUri = "content://test/selfie.jpg"
                )
                assertTrue("Duplicate channel for same user must be rejected", duplicateAttempt.isFailure)
            }

            runBlocking(Dispatchers.IO) { vm.repository.setLanguage(AppLanguage.BENGALI) }
            composeRule.setContent {
                TuboxTheme {
                    TuboxAppShell(vm = vm)
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("bottom_nav_my_channel_initial", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithText("S", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithText("My Channel", useUnmergedTree = true).assertIsDisplayed()
            assertEquals(0, composeRule.onAllNodesWithTag("bottom_nav_my_channel_guest_icon", useUnmergedTree = true).fetchSemanticsNodes().size)
        } finally {
            runBlocking(Dispatchers.IO) {
                vm.repository.setLanguage(AppLanguage.ENGLISH)
                vm.repository.signOut()
                val dao = TuboxDatabase.getInstance(app).tuboxDao()
                if (createdChannelId.isNotEmpty()) {
                    dao.deleteChannelById(createdChannelId)
                }
            }
            restoreOpeningAnim(vm, ownerId)
        }
    }

    @Test
    fun my_channel_bottom_nav_state3_uploaded_channel_logo_replaces_initial_while_keeping_user_profile_separate() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val ownerId = prepareCleanOwnerDisabledOpeningAnim(vm)
        val suffix = System.nanoTime().toString().takeLast(6)
        var createdUserId = ""
        var createdChannelId = ""

        try {
            val validLocalLogoUri = "android.resource://${app.packageName}/${R.drawable.youdvd_logo}"
            runBlocking(Dispatchers.IO) {
                val user = vm.repository.registerGeneralUserWithMobile(
                    fullName = "Shakil Ahmed",
                    countryDialCode = "+880",
                    mobileNumber = "01712$suffix",
                    email = "shakil2_$suffix@youdvd.test"
                ).getOrThrow()
                createdUserId = user.id

                val channel = vm.repository.createChannel(
                    ownerUserId = createdUserId,
                    name = "Dhaka Vision Studio",
                    phone = "+8801712$suffix",
                    email = "shakil2_$suffix@youdvd.test",
                    channelType = ChannelType.CREATOR,
                    nidNumber = "1234567890",
                    nidFrontImageUri = "content://test/nid_front.jpg",
                    nidBackImageUri = "content://test/nid_back.jpg",
                    selfieImageUri = "content://test/selfie.jpg"
                ).getOrThrow()
                createdChannelId = channel.id

                vm.repository.updateChannelProfile(
                    channelId = createdChannelId,
                    name = "Dhaka Vision Studio",
                    handle = "@dhakavision$suffix",
                    description = "Official Creator",
                    category = "Entertainment",
                    avatarUri = validLocalLogoUri,
                    bannerUri = ""
                ).getOrThrow()
            }

            runBlocking(Dispatchers.IO) { vm.repository.setLanguage(AppLanguage.BENGALI) }
            composeRule.setContent {
                TuboxTheme {
                    TuboxAppShell(vm = vm)
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("bottom_nav_my_channel_logo", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithText("My Channel", useUnmergedTree = true).assertIsDisplayed()
            assertEquals(0, composeRule.onAllNodesWithTag("bottom_nav_my_channel_initial", useUnmergedTree = true).fetchSemanticsNodes().size)

            // Verify UserEntity personal profile remained distinct from ChannelEntity logo
            val storedUser: UserEntity? = runBlocking(Dispatchers.IO) {
                TuboxDatabase.getInstance(app).tuboxDao().getUserById(createdUserId)
            }
            assertEquals("Shakil Ahmed", storedUser?.displayName)
            assertEquals("", storedUser?.avatarUri)
        } finally {
            runBlocking(Dispatchers.IO) {
                vm.repository.setLanguage(AppLanguage.ENGLISH)
                vm.repository.signOut()
                val dao = TuboxDatabase.getInstance(app).tuboxDao()
                if (createdChannelId.isNotEmpty()) {
                    dao.deleteChannelById(createdChannelId)
                }
            }
            restoreOpeningAnim(vm, ownerId)
        }
    }

    @Test
    fun drawer_removes_duplicate_settings_subsections_and_bottom_nav_tabs_keep_working() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val ownerId = prepareCleanOwnerDisabledOpeningAnim(vm)
        try {
            vm.setLanguage(AppLanguage.ENGLISH)
            composeRule.setContent {
                TuboxTheme {
                    TuboxAppShell(vm = vm)
                }
            }
            composeRule.waitForIdle()

            // Open drawer and confirm clean organization without 18 duplicate settings items or duplicate Home/Shorts/Subs
            composeRule.onNodeWithTag("open_drawer_btn").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("drawer_item_${TuboxRoute.LONG_VIDEOS.route}").assertIsDisplayed()
            composeRule.onNodeWithTag("drawer_item_${TuboxRoute.CREATOR_STUDIO.route}").assertIsDisplayed()
            composeRule.onNodeWithTag("drawer_item_${TuboxRoute.MY_ACCOUNT.route}").assertIsDisplayed()
            composeRule.onNodeWithTag("drawer_item_${TuboxRoute.SETTINGS.route}").assertIsDisplayed()
            assertEquals(0, composeRule.onAllNodesWithTag("drawer_item_${TuboxRoute.TUBOX_OWNER.route}").fetchSemanticsNodes().size)

            // Duplicates removed from drawer
            assertEquals(0, composeRule.onAllNodesWithTag("drawer_item_${TuboxRoute.HOME.route}").fetchSemanticsNodes().size)
            assertEquals(0, composeRule.onAllNodesWithTag("drawer_item_${TuboxRoute.SHORTS.route}").fetchSemanticsNodes().size)
            assertEquals(0, composeRule.onAllNodesWithTag("drawer_item_${TuboxRoute.SUBSCRIPTIONS.route}").fetchSemanticsNodes().size)
            assertEquals(0, composeRule.onAllNodesWithTag("drawer_yt_${YouTubeSettingSection.GENERAL.name.lowercase()}").fetchSemanticsNodes().size)
            assertEquals(0, composeRule.onAllNodesWithTag("drawer_yt_${YouTubeSettingSection.PRIVACY.name.lowercase()}").fetchSemanticsNodes().size)

            // Navigate to Settings via drawer and back cleanly
            composeRule.onNodeWithTag("drawer_item_${TuboxRoute.SETTINGS.route}").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("topbar_back_btn").performClick()
            composeRule.waitForIdle()

            // Verify Bottom Nav remains permanently visible and functional across Home <-> Subs <-> My Channel
            composeRule.onNodeWithTag("you_dvd_bottom_nav_bar").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_subscriptions").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("you_dvd_bottom_nav_bar").assertIsDisplayed()

            composeRule.onNodeWithTag("bottom_nav_my_channel").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("you_dvd_bottom_nav_bar").assertIsDisplayed()

            composeRule.onNodeWithTag("bottom_nav_home").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_compact_header").assertIsDisplayed()
            composeRule.onNodeWithTag("you_dvd_bottom_nav_bar").assertIsDisplayed()
        } finally {
            restoreOpeningAnim(vm, ownerId)
        }
    }
}
