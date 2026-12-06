package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PlatformConfigEntity
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.model.ChannelType
import com.example.model.TuboxRoute
import com.example.ui.screens.CameraCreationStudioScreen
import com.example.ui.screens.VideoUploadScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudioShortUploadRestrictionRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createSignedInViewModelWithChannel(email: String): TuboxViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            val user = vm.repository.signInWithGoogleProfile("Creator Test", email).getOrThrow()
            vm.repository.createChannel(
                ownerUserId = user.id,
                name = "Test Studio Channel",
                phone = "+8801700000001",
                email = email,
                category = "Education",
                channelType = ChannelType.CREATOR,
                description = "Test channel"
            ).getOrThrow()
        }
        return vm
    }

    @Test
    fun home_plus_upload_allows_shorts_while_studio_upload_removes_shorts_completely() {
        assertNotEquals(TuboxRoute.VIDEO_UPLOAD.route, TuboxRoute.STUDIO_VIDEO_UPLOAD.route)
        val vm = createSignedInViewModelWithChannel("creator_home_${System.nanoTime()}@gmail.com")
        val strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH)

        composeRule.setContent {
            TuboxTheme {
                VideoUploadScreen(
                    vm = vm,
                    strings = strings,
                    onUploaded = {},
                    onCreateChannel = {},
                    allowShortUpload = true,
                    studioContext = false
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("upload_type_long").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("upload_type_short").assertIsDisplayed()
        composeRule.onNodeWithTag("upload_type_long").assertIsDisplayed()
        composeRule.onNodeWithTag("entry_mode_camera").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_mode_short").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_mode_video").assertIsDisplayed()
    }

    @Test
    fun you_dvd_studio_upload_wizard_and_camera_exclude_short_upload_option() {
        val vm = createSignedInViewModelWithChannel("creator_studio_${System.nanoTime()}@gmail.com")
        val strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH)

        composeRule.setContent {
            TuboxTheme {
                VideoUploadScreen(
                    vm = vm,
                    strings = strings,
                    onUploaded = {},
                    onCreateChannel = {},
                    allowShortUpload = false,
                    studioContext = true
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("upload_type_long").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("YOU DVD Studio Create & Upload").assertIsDisplayed()
        composeRule.onNodeWithTag("upload_type_long").assertIsDisplayed()
        composeRule.onNodeWithTag("upload_type_short").assertDoesNotExist()
        composeRule.onNodeWithTag("entry_mode_camera").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_mode_short").assertDoesNotExist()
        composeRule.onNodeWithTag("studio_mode_video").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_mode_live").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_mode_post").assertIsDisplayed()
    }

    @Test
    fun camera_creation_studio_respects_allowShortCreation_flag() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val cfg = PlatformConfigEntity(
            shortsEnabled = true,
            videoUploadsEnabled = true,
            liveStreamingEnabled = true,
            postEnabled = true
        )

        composeRule.setContent {
            TuboxTheme {
                CameraCreationStudioScreen(
                    vm = vm,
                    config = cfg,
                    onVideoOrShortCaptured = {},
                    onLiveStarted = {},
                    onPostPublished = {},
                    allowShortCreation = false
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_mode_short").assertDoesNotExist()
        composeRule.onNodeWithTag("studio_mode_video").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_mode_live").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_mode_post").assertIsDisplayed()
    }

    @Test
    fun you_dvd_studio_long_only_strict_hides_shorts_live_and_post() {
        val vm = createSignedInViewModelWithChannel("creator_studio_strict_${System.nanoTime()}@gmail.com")
        val strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH)

        composeRule.setContent {
            TuboxTheme {
                VideoUploadScreen(
                    vm = vm,
                    strings = strings,
                    onUploaded = {},
                    onCreateChannel = {},
                    allowShortUpload = false,
                    studioContext = true,
                    longOnlyStrict = true
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("upload_type_long").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("upload_type_long").assertIsDisplayed()
        composeRule.onNodeWithTag("upload_type_short").assertDoesNotExist()
        composeRule.onNodeWithTag("entry_mode_camera").assertDoesNotExist()
        composeRule.onNodeWithTag("studio_mode_live").assertDoesNotExist()
        composeRule.onNodeWithTag("studio_mode_post").assertDoesNotExist()
    }
}
