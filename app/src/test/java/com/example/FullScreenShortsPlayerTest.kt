package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.ai.OwnerSettingRegistry
import com.example.data.local.ChannelEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserEntity
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.VideoEntity
import com.example.data.repository.TuboxRepository
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.model.ChannelType
import com.example.model.ContentType
import com.example.model.PublishStatus
import com.example.ui.screens.FullScreenShortsPlayer
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FullScreenShortsPlayerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun seedShortsVm(): Triple<TuboxViewModel, VideoEntity, ChannelEntity> {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        var createdShort: VideoEntity? = null
        var createdChannel: ChannelEntity? = null
        runBlocking(Dispatchers.IO) {
            vm.repository.initializeAiSettingsRegistry()
            val suffix = System.nanoTime()
            val viewer = vm.repository.signInWithGoogleProfile(
                "Viewer Shorts",
                "viewer_shorts_$suffix@gmail.com"
            ).getOrThrow()
            val dao = TuboxDatabase.getInstance(app).tuboxDao()
            val ch = ChannelEntity(
                id = "ch_shorts_$suffix",
                ownerUserId = viewer.id,
                name = "YOU DVD Birds",
                handle = "@YouDvd",
                phone = "+8801700001122",
                email = viewer.email,
                category = "Entertainment",
                channelType = ChannelType.CREATOR,
                isVerified = true,
                subscriberCount = 1200
            )
            dao.upsertChannel(ch)
            val short = VideoEntity(
                id = "short_vid_$suffix",
                channelId = ch.id,
                title = "White Dove Short Video",
                description = "Calm white bird perched near blossoms",
                contentType = ContentType.SHORT,
                category = "Entertainment",
                tags = "Bird,Pigeon,Animal,YouDvd",
                mediaUri = "https://example.com/short_$suffix.mp4",
                aspectRatio = "9:16",
                durationSeconds = 24L,
                videoLanguage = "Bengali",
                publishStatus = PublishStatus.PUBLISHED,
                isApproved = true,
                allowRemix = true,
                views = 4500L,
                likes = 120L
            )
            dao.upsertVideo(short)
            vm.openShortSession(short.id)
            createdShort = short
            createdChannel = ch
        }
        return Triple(vm, createdShort!!, createdChannel!!)
    }

    @Test
    fun full_screen_shorts_displays_back_button_channel_info_actions_and_progress_bar() {
        val (vm, _, _) = seedShortsVm()
        val strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH)
        var backedHome = false

        composeRule.setContent {
            TuboxTheme {
                FullScreenShortsPlayer(
                    vm = vm,
                    strings = strings,
                    onBackToHome = { backedHome = true }
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("shorts_back_btn").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("short_like_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Top-left back button works
        composeRule.onNodeWithTag("shorts_back_btn").assertIsDisplayed().performClick()
        assertTrue(backedHome)

        // Verified badge, channel handle, hashtags, subscribe button, progress bar, and 6 right actions
        composeRule.onNodeWithText("@YouDvd").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_verified_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("short_subscribe_btn").assertIsDisplayed()
        composeRule.onNodeWithText("#Bird").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("short_like_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("short_save_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("short_comment_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("short_share_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("short_remix_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("short_more_btn").assertIsDisplayed()
    }

    @Test
    fun shorts_comments_sheet_posts_comments_and_more_menu_shows_owner_controlled_items() {
        val (vm, _, _) = seedShortsVm()
        val strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH)

        composeRule.setContent {
            TuboxTheme {
                FullScreenShortsPlayer(
                    vm = vm,
                    strings = strings,
                    onBackToHome = {}
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("short_comment_btn").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Comments Bottom Sheet & post a real comment
        composeRule.onNodeWithTag("short_comment_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("shorts_comments_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_comment_input").performTextInput("Nice YOU DVD Short!")
        composeRule.onNodeWithTag("shorts_comment_send_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("shorts_comments_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Nice YOU DVD Short!").assertIsDisplayed()

        // Close Comments sheet and open Three-Dots More Options Menu
        composeRule.onNodeWithContentDescription("Close Comments").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("short_more_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("shorts_more_options_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("shorts_menu_save").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_menu_download").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_menu_playlist").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_menu_report").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_menu_not_interested").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("shorts_menu_info").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun more_menu_respects_owner_panel_permissions_and_playlist_not_interested_persistence() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = TuboxRepository(
                db.tuboxDao(),
                UserPreferencesDataStore(context),
                aiKeyStore = AiSecureKeyStore(context)
            )
            val owner = UserEntity(
                id = "owner_1",
                displayName = "YOU DVD Owner",
                email = "owner@tubox.international",
                isAppOwner = true,
                isAdmin = false
            )
            db.tuboxDao().upsertUser(owner)
            db.tuboxDao().upsertPlatformConfig(PlatformConfigEntity(id = 1))
            repo.initializeAiSettingsRegistry()

            // Verify all 7 Shorts Menu permissions are seeded cleanly
            val seededPerms = db.tuboxDao().getAiSettingPermissionsSync()
            OwnerSettingRegistry.shortsMoreMenuPermissions.forEach { expected ->
                assertTrue(seededPerms.any { it.settingKey == expected.settingKey && it.aiAllowedToControl })
            }

            // Owner disables 'Not Interested' option
            val updateRes = repo.ownerUpdateSettingPermission(
                actingUserId = owner.id,
                settingKey = "shorts_opt_not_interested",
                aiAllowed = false,
                requiresApproval = false
            )
            assertTrue(updateRes.isSuccess)
            val afterDisable = db.tuboxDao().getAiSettingPermissionsSync()
                .first { it.settingKey == "shorts_opt_not_interested" }
            assertFalse(afterDisable.aiAllowedToControl)

            // Verify Not Interested persistence & undo
            repo.markVideoNotInterested("short_99")
            assertTrue("short_99" in repo.userSettings.first().notInterestedVideoIds())
            repo.undoVideoNotInterested("short_99")
            assertFalse("short_99" in repo.userSettings.first().notInterestedVideoIds())

            // Verify Personal Playlist persistence
            repo.addVideoToPersonalPlaylist("short_77", "Watch Later")
            repo.addVideoToPersonalPlaylist("short_88", "Favorites")
            val playlists = repo.userSettings.first().personalPlaylists()
            assertEquals(listOf("short_77"), playlists.first { it.first == "Watch Later" }.second)
            assertEquals(listOf("short_88"), playlists.first { it.first == "Favorites" }.second)
        } finally {
            db.close()
        }
    }
}
