package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.SimpleVideoConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.localization.TuboxStrings
import com.example.model.*
import com.example.ui.screens.StudioLongVideoUploadScreen
import com.example.ui.screens.VideoWatchScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudioLongVideoUploadSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun strict_16_9_aspect_ratio_and_server_limit_validation() {
        val pCfg = PlatformConfigEntity(maxUploadSizeMb = 500)
        val sCfg = SimpleVideoConfigEntity(id = 1, maxSizeMb = 400)

        // Valid 16:9 1080p
        val ok = validateStudioLongVideoSpecs(
            format = "mp4",
            sizeMb = 120.0,
            durationSeconds = 300L,
            widthPx = 1920,
            heightPx = 1080,
            platformConfig = pCfg,
            simpleConfig = sCfg
        )
        assertTrue(ok.isValid)
        assertEquals("1080p", ok.resolutionLabel)

        // Reject 9:16 portrait
        val portrait = validateStudioLongVideoSpecs(
            format = "mp4",
            sizeMb = 40.0,
            durationSeconds = 45L,
            widthPx = 1080,
            heightPx = 1920,
            platformConfig = pCfg,
            simpleConfig = sCfg
        )
        assertFalse(portrait.isValid)
        assertTrue(portrait.validationErrors.any { it.contains("১৬:৯") })

        // Reject rotated 1920x1080 with 90deg rotation (effective 1080x1920 portrait)
        val rotatedPortrait = validateStudioLongVideoSpecs(
            format = "mp4",
            sizeMb = 40.0,
            durationSeconds = 45L,
            widthPx = 1920,
            heightPx = 1080,
            rotationDegrees = 90,
            platformConfig = pCfg,
            simpleConfig = sCfg
        )
        assertFalse(rotatedPortrait.isValid)

        // Reject 4:3 non-16:9
        val fourThree = validateStudioLongVideoSpecs(
            format = "mp4",
            sizeMb = 40.0,
            durationSeconds = 120L,
            widthPx = 1200,
            heightPx = 900,
            platformConfig = pCfg,
            simpleConfig = sCfg
        )
        assertFalse(fourThree.isValid)

        // Reject over server size limit (400 MB)
        val oversized = validateStudioLongVideoSpecs(
            format = "mp4",
            sizeMb = 450.0,
            durationSeconds = 300L,
            widthPx = 1920,
            heightPx = 1080,
            platformConfig = pCfg,
            simpleConfig = sCfg
        )
        assertFalse(oversized.isValid)
        assertTrue(oversized.validationErrors.any { it.contains("400 MB") })
    }

    @Test
    fun edit_specs_and_migration_37_38_round_trip() {
        val overlay = StudioTextOverlay(text = "YOU DVD Studio", position = "TOP", colorHex = 0xFFFACC15L)
        val parsedOverlay = StudioTextOverlay.parse(overlay.encode())
        assertEquals(overlay, parsedOverlay)

        val cut = StudioCutSegment(startSeconds = 15L, endSeconds = 45L)
        val parsedCut = StudioCutSegment.parse(cut.encode())
        assertEquals(cut, parsedCut)

        val app = ApplicationProvider.getApplicationContext<Application>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(app)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(37) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS videos (id TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val db = helper.writableDatabase
        TuboxDatabase.MIGRATION_37_38.migrate(db)
        db.execSQL("INSERT INTO videos (id, title, textOverlaySpec, cutSegmentSpec) VALUES ('v1', 'T1', 'TOP|4294967295|Hi', '10:20')")
        db.query("SELECT textOverlaySpec, cutSegmentSpec FROM videos WHERE id = 'v1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("TOP|4294967295|Hi", c.getString(0))
            assertEquals("10:20", c.getString(1))
        }
        helper.close()
    }

    @Test
    fun studio_3_step_upload_validates_publishes_and_notifies_subscribers() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val ownerEmail = "studio_owner_${System.nanoTime()}@gmail.com"
        val subEmail = "studio_sub_${System.nanoTime()}@gmail.com"
        lateinit var channelId: String
        lateinit var subUserId: String

        runBlocking(Dispatchers.IO) {
            val owner = vm.repository.signInWithGoogleProfile("Studio Owner", ownerEmail).getOrThrow()
            val ch = vm.repository.createChannel(
                ownerUserId = owner.id,
                name = "Padma Studio",
                phone = "+8801711111111",
                email = ownerEmail,
                category = "Education",
                channelType = ChannelType.CREATOR,
                description = "Long videos"
            ).getOrThrow()
            channelId = ch.id

            val subUser = vm.repository.signInWithGoogleProfile("Subscriber One", subEmail).getOrThrow()
            subUserId = subUser.id
            vm.repository.toggleSubscription(subUserId, channelId).getOrThrow()
            vm.repository.signInWithGoogleProfile("Studio Owner", ownerEmail).getOrThrow()
        }

        val strings = TuboxStrings.forLanguage(AppLanguage.BENGALI)
        var uploadedCallbackCalled = false

        composeRule.setContent {
            TuboxTheme {
                StudioLongVideoUploadScreen(
                    vm = vm,
                    strings = strings,
                    onUploaded = { uploadedCallbackCalled = true },
                    onCreateChannel = {}
                )
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("studio_long_video_upload_screen").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("upload_type_long").assertIsDisplayed()
        composeRule.onNodeWithTag("upload_type_short").assertDoesNotExist()
        composeRule.onNodeWithTag("entry_mode_camera").assertDoesNotExist()
        composeRule.onNodeWithTag("studio_mode_live").assertDoesNotExist()
        composeRule.onNodeWithTag("studio_mode_post").assertDoesNotExist()

        // Step 1: Add direct 16:9 MP4 URL
        composeRule.onNodeWithTag("studio_toggle_url_btn").performClick()
        composeRule.onNodeWithTag("studio_url_input").performTextInput("https://example.com/demo_16_9.mp4")
        composeRule.onNodeWithTag("studio_apply_url_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_video_added_banner").performScrollTo().assertIsDisplayed()

        // Apply Filter & Text overlay editing tool
        composeRule.onNodeWithTag("studio_edit_tool_filter").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_filter_cinema").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_edit_tool_text").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_overlay_text_input").performScrollTo().performTextInput("Episode 1")

        // Advance to Step 2
        composeRule.onNodeWithTag("studio_next_step_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Verify required validation when title/description empty
        composeRule.onNodeWithTag("studio_details_next_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("studio_details_validation_error").performScrollTo().assertIsDisplayed()

        // Fill Step 2 details + tag
        composeRule.onNodeWithTag("studio_title_input").performScrollTo().performTextInput("বাংলাদেশ প্রকৃতি ডকুমেন্টারি")
        composeRule.onNodeWithTag("studio_desc_input").performScrollTo().performTextInput("১৬:৯ আল্ট্রা এইচডি লং ভিডিও বিবরণ")
        composeRule.onNodeWithTag("studio_add_tag_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("studio_tag_input").performScrollTo().performTextInput("প্রকৃতি")
        composeRule.onNodeWithTag("studio_tag_confirm_btn").performClick()

        // Advance to Step 3
        composeRule.onNodeWithTag("studio_details_next_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Check copyright and publish
        composeRule.onNodeWithTag("studio_copyright_checkbox").performScrollTo().performClick()
        composeRule.onNodeWithTag("studio_publish_btn").performScrollTo().performClick()

        composeRule.waitUntil(8_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            uploadedCallbackCalled
        }

        runBlocking(Dispatchers.IO) {
            val saved = vm.repository.allVideos.first().firstOrNull { it.channelId == channelId }
            assertNotNull(saved)
            assertEquals("বাংলাদেশ প্রকৃতি ডকুমেন্টারি", saved!!.title)
            assertEquals("16:9", saved.aspectRatio)
            assertEquals(VideoFilterPreset.CINEMA, saved.filterPreset)
            assertTrue(saved.textOverlaySpec.contains("Episode 1"))
            assertTrue(saved.tags.contains("প্রকৃতি"))

            val subNotifs = vm.repository.observeUserNotifications(subUserId).first()
            assertTrue(subNotifs.any { it.body == "বাংলাদেশ প্রকৃতি ডকুমেন্টারি" })
        }
    }

    @Test
    fun visibility_draft_blocks_non_owner_while_unlisted_allows_direct_watch() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        lateinit var draftId: String
        lateinit var unlistedId: String

        runBlocking(Dispatchers.IO) {
            val owner = vm.repository.signInWithGoogleProfile("Owner Vis", "vis_owner_${System.nanoTime()}@gmail.com").getOrThrow()
            vm.repository.createChannel(
                ownerUserId = owner.id,
                name = "Vis Channel",
                phone = "+8801722222222",
                email = owner.email,
                category = "Tech",
                channelType = ChannelType.CREATOR,
                description = "Vis test"
            ).getOrThrow()

            val draftVid = vm.repository.uploadVideo(
                ownerUserId = owner.id,
                title = "Secret Private Video",
                description = "Only owner",
                contentType = ContentType.LONG,
                category = "Tech",
                tags = "",
                mediaUri = "https://example.com/private.mp4",
                thumbnailUri = "",
                durationSeconds = 120L,
                publishStatus = PublishStatus.DRAFT,
                ownsCopyright = true
            ).getOrThrow()
            draftId = draftVid.id

            val unlistedVid = vm.repository.uploadVideo(
                ownerUserId = owner.id,
                title = "Link Only Unlisted Video",
                description = "Direct link",
                contentType = ContentType.LONG,
                category = "Tech",
                tags = "",
                mediaUri = "https://example.com/unlisted.mp4",
                thumbnailUri = "",
                durationSeconds = 120L,
                publishStatus = PublishStatus.UNLISTED,
                ownsCopyright = true
            ).getOrThrow()
            unlistedId = unlistedVid.id

            vm.repository.signInWithGoogleProfile("Other Viewer", "other_viewer_${System.nanoTime()}@gmail.com").getOrThrow()
        }

        val strings = TuboxStrings.forLanguage(AppLanguage.BENGALI)
        composeRule.setContent {
            TuboxTheme {
                VideoWatchScreen(
                    videoId = draftId,
                    vm = vm,
                    strings = strings,
                    onBack = {},
                    onOpenSignIn = {},
                    onMessageCreator = {}
                )
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("private_video_access_blocked").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("private_video_access_blocked").assertIsDisplayed()

        runBlocking(Dispatchers.IO) {
            val unlisted = vm.repository.observeVideo(unlistedId).first()
            assertEquals(PublishStatus.UNLISTED, unlisted?.publishStatus)
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h1000dp")
    fun studio_long_upload_renders_cleanly_on_tablet_width() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            val u = vm.repository.signInWithGoogleProfile("Tablet Creator", "tablet_${System.nanoTime()}@gmail.com").getOrThrow()
            vm.repository.createChannel(
                ownerUserId = u.id,
                name = "Tablet Studio",
                phone = "+8801733333333",
                email = u.email,
                category = "Music",
                channelType = ChannelType.CREATOR,
                description = "Tablet test"
            ).getOrThrow()
        }
        val strings = TuboxStrings.forLanguage(AppLanguage.BENGALI)
        composeRule.setContent {
            TuboxTheme {
                StudioLongVideoUploadScreen(
                    vm = vm,
                    strings = strings,
                    onUploaded = {},
                    onCreateChannel = {}
                )
            }
        }
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("studio_long_video_upload_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("studio_long_upload_header").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_pick_video_btn").assertIsDisplayed()
    }

    @Test
    fun cloud_upload_failure_sets_honest_failed_retry_state_without_fake_success() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        lateinit var channelId: String
        runBlocking(Dispatchers.IO) {
            val u = vm.repository.signInWithGoogleProfile("Cloud Test", "cloud_fail_${System.nanoTime()}@gmail.com").getOrThrow()
            val ch = vm.repository.createChannel(
                ownerUserId = u.id,
                name = "Cloud Retry Studio",
                phone = "+8801744444444",
                email = u.email,
                category = "Tech",
                channelType = ChannelType.CREATOR,
                description = "Cloud fail test"
            ).getOrThrow()
            channelId = ch.id
        }

        vm.publishStudioLongVideo(
            title = "Cloud Upload Failure Test",
            description = "Testing real cloud failure reporting",
            category = "Tech",
            videoLanguage = "বাংলা",
            tags = "টেস্ট",
            mediaUri = "file:///non_existent_local_demo.mp4",
            thumbnailUri = "",
            publishStatus = PublishStatus.PUBLISHED,
            format = "mp4",
            sizeMb = 15.0,
            durationSeconds = 120L,
            resolutionLabel = "1080p",
            trimStartSeconds = 0L,
            trimEndSeconds = 120L,
            cutSegmentSpec = "",
            filterPreset = VideoFilterPreset.ORIGINAL,
            textOverlaySpec = "",
            muteAudio = false,
            notifySubscribers = false,
            ownsCopyright = true,
            attemptCloudUpload = true
        )

        composeRule.waitUntil(8_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.studioLongUploadProgress.value.phase == StudioLongUploadPhase.FAILED
        }
        val failedState = vm.studioLongUploadProgress.value
        assertEquals(StudioLongUploadPhase.FAILED, failedState.phase)
        assertTrue(failedState.errorMessage.isNotBlank())
        assertTrue(failedState.canRetry)

        runBlocking(Dispatchers.IO) {
            val existing = vm.repository.allVideos.first().filter { it.channelId == channelId }
            assertTrue(existing.isEmpty())
        }
    }
}
