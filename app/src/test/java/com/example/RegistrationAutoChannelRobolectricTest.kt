package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.auth.OtpDeliveryChannel
import com.example.auth.SmsDispatchGateway
import com.example.auth.SmsDispatchResult
import com.example.cloud.GoogleAuthProfile
import com.example.data.local.AuthGovernanceConfigEntity
import com.example.data.local.ChannelEntity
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
import com.example.ui.screens.ChannelPageScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyAccountScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import com.example.util.CountryDialCodeCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RegistrationAutoChannelRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var prefs: UserPreferencesDataStore
    private lateinit var repo: TuboxRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = UserPreferencesDataStore(context)
        repo = TuboxRepository(
            dao = db.tuboxDao(),
            prefs = prefs,
            aiKeyStore = AiSecureKeyStore(context),
            appContext = context
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun country_dial_code_auto_detection_and_manual_combination_work_cleanly() {
        val bdLocale = Locale.Builder().setLanguage("bn").setRegion("BD").build()
        val inLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()
        assertEquals("+880", CountryDialCodeCatalog.detectDefaultEntry(explicitLocale = bdLocale).dialCode)
        assertEquals("+1", CountryDialCodeCatalog.detectDefaultEntry(explicitLocale = Locale.US).dialCode)
        assertEquals("+91", CountryDialCodeCatalog.detectDefaultEntry(explicitLocale = inLocale).dialCode)
        assertEquals("+44", CountryDialCodeCatalog.detectDefaultEntry(explicitLocale = Locale.UK).dialCode)

        assertEquals("", CountryDialCodeCatalog.sanitizeDialCodeInput(""))
        assertEquals("+358", CountryDialCodeCatalog.sanitizeDialCodeInput("358"))
        assertEquals("+8801712345678", CountryDialCodeCatalog.combinePhoneWithDialCode("+880", "01712345678"))
        assertEquals("+971501234567", CountryDialCodeCatalog.combinePhoneWithDialCode("+971", "501234567"))
    }

    @Test
    fun step1_general_registration_does_not_auto_create_channel_and_step2_creates_separate_channel() = runTest {
        val uniqueSuffix = (System.nanoTime() % 1_000_000L).toString().padStart(6, '0')

        // Step 1A: Mobile registration without OTP creates ONLY UserEntity, NO ChannelEntity
        val mobileUser = repo.registerGeneralUserWithMobile(
            fullName = "সাদিকুর রহমান",
            countryDialCode = "+880",
            mobileNumber = "01712$uniqueSuffix"
        ).getOrThrow()

        assertEquals("সাদিকুর রহমান", mobileUser.displayName)
        assertEquals("+8801712$uniqueSuffix", mobileUser.phoneNumber)
        assertNull("General mobile registration must NOT auto-create a channel", repo.observeChannelByOwner(mobileUser.id).first())

        // Step 1B: Google / Firebase sign-in ALSO creates ONLY UserEntity, NO ChannelEntity
        repo.signOut()
        val googleUser = repo.signInWithFirebaseGoogle(
            GoogleAuthProfile(
                uid = "firebase_uid_$uniqueSuffix",
                displayName = "Tariq Hasan",
                email = "tariq.hasan.$uniqueSuffix@gmail.com",
                photoUrl = ""
            )
        ).getOrThrow()
        assertNull("Google registration must NOT auto-create a channel", repo.observeChannelByOwner(googleUser.id).first())

        // Step 2: Explicit separate channel creation links ChannelEntity to the same UserEntity
        val createdChannel = repo.createChannel(
            ownerUserId = mobileUser.id,
            name = "সাদিক টেক টিভি",
            phone = mobileUser.phoneNumber,
            email = "sadik.channel.$uniqueSuffix@gmail.com"
        ).getOrThrow()
        assertEquals(mobileUser.id, createdChannel.ownerUserId)
        assertEquals("সাদিক টেক টিভি", createdChannel.name)
        assertEquals("সাদিক টেক টিভি", repo.observeChannelByOwner(mobileUser.id).first()?.name)
        assertNull("Other general user still has no channel", repo.observeChannelByOwner(googleUser.id).first())
    }

    @Test
    fun step1_general_user_can_watch_videos_while_channel_features_require_separate_channel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()
        val phoneSuffix = (suffix % 1_000_000L).toString().padStart(6, '0')
        var seededVideoId = ""
        val observedToasts = mutableListOf<String>()
        val toastJob = kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined).launch {
            vm.toastMessages.collect { observedToasts.add(it) }
        }

        runBlocking(Dispatchers.IO) {
            vm.repository.signOut()
            vm.repository.setLanguage(AppLanguage.BENGALI)
            val dao = TuboxDatabase.getInstance(app).tuboxDao()
            val creator = vm.repository.signInWithGoogleProfile("Creator Host", "host_$suffix@gmail.com").getOrThrow()
            val ch = ChannelEntity(
                id = "ch_host_$suffix",
                ownerUserId = creator.id,
                name = "Host TV",
                handle = "@HostTv$phoneSuffix",
                phone = "+8801700$phoneSuffix",
                email = creator.email,
                category = "Tech",
                channelType = ChannelType.CREATOR
            )
            dao.upsertChannel(ch)
            val video = VideoEntity(
                id = "watchable_vid_$suffix",
                channelId = ch.id,
                title = "General User Watchable Video $phoneSuffix",
                description = "Public video",
                contentType = ContentType.LONG,
                category = "Tech",
                mediaUri = "https://example.com/watch_$suffix.mp4",
                aspectRatio = "16:9",
                durationSeconds = 180L,
                publishStatus = PublishStatus.PUBLISHED,
                isApproved = true
            )
            dao.upsertVideo(video)
            seededVideoId = video.id

            // Register Step 1 general user (no channel)
            vm.repository.signOut()
            val generalUser = vm.repository.registerGeneralUserWithMobile(
                fullName = "সাধারণ দর্শক",
                countryDialCode = "+880",
                mobileNumber = "01811$phoneSuffix"
            ).getOrThrow()
            assertNull(vm.repository.observeChannelByOwner(generalUser.id).first())
        }

        // General user can view videos on HomeScreen
        var clickedVideoId = ""
        composeRule.setContent {
            TuboxTheme {
                HomeScreen(
                    vm = vm,
                    strings = TuboxStrings.forLanguage(AppLanguage.BENGALI),
                    onWatchVideo = { clickedVideoId = it },
                    onOpenSignIn = {},
                    onOpenShorts = {}
                )
            }
        }
        val feedDeadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < feedDeadline && vm.allVideos.value.none { it.id == seededVideoId }) {
            composeRule.waitForIdle()
            Thread.sleep(50)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_feed_lazy_column")
            .performScrollToNode(hasTestTag("video_card_$seededVideoId"))
        composeRule.onNodeWithTag("video_card_$seededVideoId").assertIsDisplayed().performClick()
        assertEquals(seededVideoId, clickedVideoId)

        // General user WITHOUT a channel is blocked from Like & Comment with channel creation guidance
        val uid = runBlocking(Dispatchers.IO) { vm.repository.currentUserId.first()!! }
        vm.toggleLike(seededVideoId)
        vm.postComment(seededVideoId, "Test comment") {}
        val toastDeadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < toastDeadline && observedToasts.size < 2) {
            composeRule.waitForIdle()
            Thread.sleep(50)
        }
        assertEquals(0, runBlocking(Dispatchers.IO) { vm.repository.observeVideoComments(seededVideoId).first().size })
        assertTrue(
            "Expected channel-required guidance toast, got $observedToasts",
            observedToasts.any { it.contains("চ্যানেল") || it.contains("channel", ignoreCase = true) }
        )

        // After Step 2 createChannel, Like & Comment work seamlessly
        runBlocking(Dispatchers.IO) {
            vm.repository.createChannel(
                ownerUserId = uid,
                name = "সাধারণ দর্শক চ্যানেল",
                phone = "+8801811$phoneSuffix",
                email = "viewer_ch_$suffix@gmail.com"
            ).getOrThrow()
        }
        vm.toggleLike(seededVideoId)
        var commentPosted = false
        vm.postComment(seededVideoId, "Channel comment OK") { commentPosted = true }
        val commentDeadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < commentDeadline && !commentPosted) {
            composeRule.waitForIdle()
            Thread.sleep(50)
        }
        assertEquals(1, runBlocking(Dispatchers.IO) { vm.repository.observeVideoComments(seededVideoId).first().size })
        toastJob.cancel()
    }

    @Test
    fun registration_ui_creates_only_account_and_shows_separate_create_channel_option() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        var capturedOtp = ""
        vm.setSmsDispatchGatewayForTesting(object : SmsDispatchGateway {
            override fun isLiveGatewayConfigured(): Boolean = true
            override fun isChannelGatewayConfigured(channel: OtpDeliveryChannel, endpointOverride: String): Boolean = true
            override suspend fun sendVerificationSms(
                phoneNumber: String,
                code: String,
                appHashSignature: String,
                language: AppLanguage,
                purpose: String
            ): SmsDispatchResult {
                capturedOtp = code
                return SmsDispatchResult.Dispatched("TEST_GATEWAY", "ref_reg_ui")
            }
        })
        runBlocking(Dispatchers.IO) {
            vm.repository.signOut()
            vm.setLanguage(AppLanguage.BENGALI)
            val dao = TuboxDatabase.getInstance(app).tuboxDao()
            val owner = UserEntity(
                id = "usr_owner_auto_ch",
                displayName = "Owner",
                email = "owner_autoch@tubox.app",
                isAppOwner = true,
                isAdmin = true
            )
            dao.upsertUser(owner)
            vm.repository.updateAuthGovernanceConfig(
                actingUserId = owner.id,
                updatedConfig = AuthGovernanceConfigEntity(
                    id = 1,
                    smsEnabled = true,
                    internationalCountryCodeEnabled = true
                )
            ).getOrThrow()
        }
        val uniqueSuffix = (System.nanoTime() % 1_000_000L).toString().padStart(6, '0')
        val expectedLocal = "501$uniqueSuffix"

        var homeClicked = false
        var createChannelClicked = false
        composeRule.setContent {
            TuboxTheme {
                MyAccountScreen(
                    vm = vm,
                    strings = TuboxStrings.forLanguage(AppLanguage.BENGALI),
                    onCreateChannel = { createChannelClicked = true },
                    onOpenMyChannel = {},
                    onOpenAdminPanel = {},
                    onOpenHome = { homeClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        // Step 1: Mobile & Google options shown, Home button works
        composeRule.onNodeWithTag("registration_form_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_step1_mobile_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("firebase_google_signin_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_home_btn").performScrollTo().performClick()
        assertTrue(homeClicked)

        // Advance Step 1 -> Step 2
        composeRule.onNodeWithTag("reg_step1_mobile_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Step 2: Clean fields (NO OTP section, NO email box, NO clutter)
        composeRule.onNodeWithTag("reg_name_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_country_picker_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_country_code_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_phone_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_pin_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_confirm_pin_input").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("reg_otp_section").assertCountEquals(0)
        composeRule.onAllNodesWithTag("reg_step3_email_input").assertCountEquals(0)
        composeRule.onAllNodesWithText("16:9", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("9:16", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("শর্তাবলি", substring = true).assertCountEquals(0)

        // Pick US (+1), customize (+971), fill details -> Next Step -> Step 3
        composeRule.onNodeWithTag("reg_country_picker_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("country_item_US").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reg_country_code_input").performScrollTo().assertTextContains("+1")

        composeRule.onNodeWithTag("reg_country_code_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("reg_country_code_input").performTextInput("+971")
        composeRule.onNodeWithTag("reg_name_input").performScrollTo().performTextInput("রাকিব আহমেদ")
        composeRule.onNodeWithTag("reg_phone_input").performScrollTo().performTextInput(expectedLocal)
        composeRule.onNodeWithTag("reg_pin_input").performScrollTo().performTextInput("45892")
        composeRule.onNodeWithTag("reg_confirm_pin_input").performScrollTo().performTextInput("45892")
        composeRule.onNodeWithTag("reg_step2_next_btn").performScrollTo().performClick()

        val step3Deadline = System.currentTimeMillis() + 6_000L
        while (System.currentTimeMillis() < step3Deadline &&
            composeRule.onAllNodesWithTag("reg_step3_card").fetchSemanticsNodes().isEmpty()
        ) {
            composeRule.waitForIdle()
            Thread.sleep(50)
        }
        composeRule.onNodeWithTag("reg_step3_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_channel_card_SMS").performScrollTo().assertIsDisplayed()

        // Request OTP -> moves to Step 4
        composeRule.onNodeWithTag("reg_send_otp_btn").performScrollTo().performClick()
        val otpDeadline = System.currentTimeMillis() + 6_000L
        while (System.currentTimeMillis() < otpDeadline &&
            (capturedOtp.length != 5 || composeRule.onAllNodesWithTag("reg_otp_section").fetchSemanticsNodes().isEmpty())
        ) {
            composeRule.waitForIdle()
            Thread.sleep(50)
        }
        assertEquals(5, capturedOtp.length)

        // Step 4: Enter 5-digit OTP & Verify -> creates UserEntity ONLY -> moves to Step 5
        composeRule.onNodeWithTag("reg_otp_input").performScrollTo().performTextInput(capturedOtp)
        composeRule.onNodeWithTag("reg_complete_btn").performScrollTo().performClick()

        val deadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < deadline &&
            (vm.currentUser.value == null || composeRule.onAllNodesWithTag("reg_step5_done_card").fetchSemanticsNodes().isEmpty())
        ) {
            composeRule.waitForIdle()
            Thread.sleep(50)
        }
        val savedUser = vm.currentUser.value
        assertNotNull(savedUser)
        assertTrue("Permanent ID must start with usr_", savedUser!!.id.startsWith("usr_"))
        assertTrue("PIN must be salted PBKDF2 hash", savedUser.passwordHash.startsWith("pbkdf2_sha256$"))
        assertEquals("+971$expectedLocal", savedUser.phoneNumber)
        assertNull("General registration MUST NOT auto-create a channel", vm.myChannel.value)

        // Step 5 celebration card is displayed cleanly
        composeRule.onNodeWithTag("reg_step5_done_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_step5_start_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Signed-in profile prompts separate channel creation
        composeRule.onNodeWithTag("account_create_channel_btn").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(createChannelClicked)
    }

    @Test
    @Config(qualifiers = "w1024dp-h768dp")
    fun channel_page_on_tablet_pc_shows_only_customize_and_studio_side_by_side_and_keeps_tabs_and_quick_strip() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()
        val phoneSuffix = (suffix % 1_000_000L).toString().padStart(6, '0')

        runBlocking(Dispatchers.IO) {
            vm.repository.signOut()
            vm.repository.setLanguage(AppLanguage.BENGALI)
            val user = vm.repository.registerGeneralUserWithMobile(
                fullName = "Desktop User",
                countryDialCode = "+880",
                mobileNumber = "01911$phoneSuffix"
            ).getOrThrow()
            vm.repository.createChannel(
                ownerUserId = user.id,
                name = "Desktop Creator Studio",
                phone = user.phoneNumber,
                email = "desktop_$suffix@gmail.com"
            ).getOrThrow()
        }

        var studioClicked = false
        composeRule.setContent {
            TuboxTheme {
                ChannelPageScreen(
                    channelId = null,
                    vm = vm,
                    strings = TuboxStrings.forLanguage(AppLanguage.BENGALI),
                    onCreateChannel = {},
                    onOpenStudio = { studioClicked = true },
                    onWatchVideo = {},
                    onOpenSignIn = {},
                    onMessageCreator = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Side-by-side Customize Channel & YOU DVD Studio buttons with NO extra sliding shortcuts
        val customizeBounds = composeRule.onNodeWithTag("customize_channel_btn").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val studioBounds = composeRule.onNodeWithTag("channel_page_open_studio_btn").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Customize and Studio must sit side-by-side", customizeBounds.left < studioBounds.left)
        assertEquals(0, composeRule.onAllNodesWithTag("channel_page_feed_arrangement_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("channel_page_open_settings_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("channel_page_open_payment_settings_btn").fetchSemanticsNodes().size)

        // Home, Videos, Shorts, Live tabs and bottom quick strip (Analytics, Monetization, Verification, Settings) remain intact
        composeRule.onNodeWithTag("channel_tab_home").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_tab_videos").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_tab_shorts").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_tab_live").assertIsDisplayed()
        composeRule.onNodeWithTag("youtube_channel_page").performScrollToNode(hasTestTag("channel_owner_quick_bar"))
        composeRule.onNodeWithTag("channel_quick_analytics_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_quick_monetization_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_quick_verification_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_quick_settings_btn").assertIsDisplayed()

        composeRule.onNodeWithTag("channel_page_open_studio_btn").performScrollTo().performClick()
        assertTrue(studioClicked)
    }

    @Test
    fun studio_unlocks_only_after_separate_channel_creation() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()
        val phoneSuffix = (suffix % 1_000_000L).toString().padStart(6, '0')
        var userId = ""

        runBlocking(Dispatchers.IO) {
            vm.repository.signOut()
            vm.repository.setLanguage(AppLanguage.BENGALI)
            val user = vm.repository.registerGeneralUserWithMobile(
                fullName = "Studio Gate User",
                countryDialCode = "+880",
                mobileNumber = "01611$phoneSuffix"
            ).getOrThrow()
            userId = user.id
        }

        var createTriggered = false
        composeRule.setContent {
            TuboxTheme {
                CreatorStudioScreen(
                    vm = vm,
                    strings = TuboxStrings.forLanguage(AppLanguage.BENGALI),
                    onCreateChannel = { createTriggered = true },
                    onUploadVideo = {},
                    onOpenVideoAnalytics = {},
                    onOpenMonetization = {},
                    onOpenInbox = {},
                    onOpenLive = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("YOU DVD Studio — চ্যানেল খুলুন").assertCountEquals(1)
        composeRule.onAllNodesWithText("চ্যানেল তৈরি করুন").get(0).performClick()
        assertTrue(createTriggered)

        // Now complete Step 2 channel creation and verify Studio unlocks
        runBlocking(Dispatchers.IO) {
            vm.repository.createChannel(
                ownerUserId = userId,
                name = "Unlocked Studio Channel",
                phone = "+8801611$phoneSuffix",
                email = "studio_unlock_$suffix@gmail.com"
            ).getOrThrow()
        }
        val studioDeadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < studioDeadline && vm.myChannel.value == null) {
            composeRule.waitForIdle()
            Thread.sleep(50)
        }
        assertNotNull("Expected myChannel to emit after separate channel creation", vm.myChannel.value)
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("YOU DVD Studio — চ্যানেল খুলুন").assertCountEquals(0)
    }
}
