package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.ai.ContentAndSecurityScanner
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserPreferencesDataStore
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
class SettingsAuditRobolectricTest {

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
            aiKeyStore = AiSecureKeyStore(context)
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun all_user_preferences_and_settings_persist_end_to_end() = runTest {
        repo.setLanguage(AppLanguage.BENGALI)
        repo.setThemeMode(AppThemeMode.DARK)
        repo.setChannelBackgroundStyle(ChannelBackgroundStyle.SKY_BLUE)
        repo.setVideoResolution(VideoResolutionOption.P720)
        repo.setTextScale(AppTextScale.LARGE)
        repo.setAppBrightness(0.55f)

        repo.updateUserSettings {
            it.copy(
                autoplayNextVideo = false,
                mutedPlaybackInFeeds = true,
                captionsEnabled = true,
                accessibilityControlsEnabled = true,
                dataSaverEnabled = true,
                limitMobileDataQuality = true,
                downloadOverWifiOnly = false,
                smartDownloadsEnabled = true,
                dailyBreakReminderMinutes = 30,
                bedtimeReminderEnabled = true,
                pauseWatchHistory = true,
                pauseSearchHistory = true,
                privateSubscriptions = true,
                liveChatHoldFilteredMessages = false,
                liveChatShowTimestamps = true,
                familyRestrictedMode = true,
                allowMessageRequests = false,
                pairedTvCode = "TV-9088",
                connectedAppsCsv = "Google Account,Smart TV Cast"
            )
        }

        assertEquals(AppLanguage.BENGALI, repo.language.first())
        assertEquals(AppThemeMode.DARK, repo.themeMode.first())
        assertEquals(ChannelBackgroundStyle.SKY_BLUE, repo.channelBackgroundStyle.first())
        assertEquals(VideoResolutionOption.P720, repo.videoResolution.first())
        assertEquals(AppTextScale.LARGE, repo.textScale.first())
        assertEquals(0.55f, repo.appBrightness.first(), 0.01f)

        val saved = repo.userSettings.first()
        assertFalse(saved.autoplayNextVideo)
        assertTrue(saved.mutedPlaybackInFeeds)
        assertTrue(saved.captionsEnabled)
        assertTrue(saved.accessibilityControlsEnabled)
        assertTrue(saved.dataSaverEnabled)
        assertTrue(saved.limitMobileDataQuality)
        assertFalse(saved.downloadOverWifiOnly)
        assertTrue(saved.smartDownloadsEnabled)
        assertEquals(30, saved.dailyBreakReminderMinutes)
        assertTrue(saved.bedtimeReminderEnabled)
        assertTrue(saved.pauseWatchHistory)
        assertTrue(saved.pauseSearchHistory)
        assertTrue(saved.privateSubscriptions)
        assertFalse(saved.liveChatHoldFilteredMessages)
        assertTrue(saved.liveChatShowTimestamps)
        assertTrue(saved.familyRestrictedMode)
        assertFalse(saved.allowMessageRequests)
        assertEquals("TV-9088", saved.pairedTvCode)
        assertEquals("Google Account,Smart TV Cast", saved.connectedAppsCsv)
    }

    @Test
    fun watch_history_pause_prevents_personal_history_while_preserving_channel_metrics() = runTest {
        val creator = repo.signInWithGoogleProfile("Creator One", "creator1@gmail.com").getOrThrow()
        repo.createChannel(
            ownerUserId = creator.id,
            name = "Tech Bangla",
            phone = "+8801711111111",
            email = "creator1@gmail.com",
            category = "Tech",
            channelType = ChannelType.CREATOR,
            description = "Tech tutorials"
        ).getOrThrow()
        val video = repo.uploadVideo(
            ownerUserId = creator.id,
            title = "Kotlin Coroutines Guide",
            description = "Full tutorial",
            contentType = ContentType.LONG,
            category = "Tech",
            tags = "kotlin",
            mediaUri = "https://example.com/kotlin.mp4",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 300L,
            ownsCopyright = true
        ).getOrThrow()

        // Pause watch history
        repo.updateUserSettings { it.copy(pauseWatchHistory = true) }
        repo.recordWatchSession(video.id, viewerUserId = creator.id, watchedSeconds = 45L, completed = true)

        val userHistoryWhilePaused = repo.observeUserWatchHistory(creator.id).first()
        assertTrue("Watch history should remain empty when paused", userHistoryWhilePaused.isEmpty())

        val updatedVideo = repo.observeVideo(video.id).first()!!
        assertEquals(45L, updatedVideo.watchTimeSeconds)
        assertEquals(1L, updatedVideo.completedViews)

        // Resume watch history
        repo.updateUserSettings { it.copy(pauseWatchHistory = false) }
        repo.recordWatchSession(video.id, viewerUserId = creator.id, watchedSeconds = 20L, completed = false)

        val userHistoryResumed = repo.observeUserWatchHistory(creator.id).first()
        assertEquals(1, userHistoryResumed.size)
        assertEquals(20L, userHistoryResumed.first().watchedSeconds)
    }

    @Test
    fun search_history_pause_recording_clearing_and_restricted_mode_work() = runTest {
        val creator = repo.signInWithGoogleProfile("Creator Two", "creator2@gmail.com").getOrThrow()
        repo.createChannel(
            ownerUserId = creator.id,
            name = "Cinema Hub",
            phone = "+8801822222222",
            email = "creator2@gmail.com",
            category = "Movies",
            channelType = ChannelType.CREATOR,
            description = "Cinema reviews"
        ).getOrThrow()

        repo.uploadVideo(
            ownerUserId = creator.id,
            title = "Family Comedy Film",
            description = "Safe film",
            contentType = ContentType.LONG,
            category = "Movies",
            tags = "cinema",
            mediaUri = "https://example.com/family.mp4",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 120L,
            ownsCopyright = true,
            audienceType = AudienceType.GENERAL
        ).getOrThrow()

        repo.uploadVideo(
            ownerUserId = creator.id,
            title = "Mature Cinema Thriller",
            description = "Adults film",
            contentType = ContentType.LONG,
            category = "Movies",
            tags = "cinema",
            mediaUri = "https://example.com/mature.mp4",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 120L,
            ownsCopyright = true,
            audienceType = AudienceType.ADULTS_18_PLUS
        ).getOrThrow()

        // Pause search history blocks saving queries
        repo.updateUserSettings { it.copy(pauseSearchHistory = true) }
        repo.recordSearchQuery("Cinema")
        assertTrue(repo.userSettings.first().recentSearchQueries().isEmpty())

        // Unpause records queries and deduplicates
        repo.updateUserSettings { it.copy(pauseSearchHistory = false) }
        repo.recordSearchQuery("Cinema")
        repo.recordSearchQuery("Kotlin")
        repo.recordSearchQuery("cinema")
        val recorded = repo.userSettings.first().recentSearchQueries()
        assertEquals(listOf("cinema", "Kotlin"), recorded)

        // Restricted mode filters out 18+ results in search
        repo.updateUserSettings { it.copy(familyRestrictedMode = true) }
        val restrictedResults = repo.search(SearchQueryRequest(query = "Cinema"))
        assertTrue(restrictedResults.any { it.title == "Family Comedy Film" })
        assertFalse(restrictedResults.any { it.title == "Mature Cinema Thriller" })

        // Clearing search history empties list
        repo.clearUserSearchHistory()
        assertTrue(repo.userSettings.first().recentSearchQueries().isEmpty())
    }

    @Test
    fun owner_platform_and_master_config_sync_search_and_payment_settings() = runTest {
        val defaultCfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(defaultCfg.ownerEmail, defaultCfg.ownerPin, null).getOrThrow()

        // Turning off searchEnabled and raising minWithdrawalBdt via Owner Tab 0 syncs both subsystems
        repo.ownerUpdatePlatformConfig(
            actingUserId = owner.id,
            config = defaultCfg.copy(searchEnabled = false, minWithdrawalBdt = 7500.0)
        ).getOrThrow()

        assertFalse(repo.searchSystemConfig.first().masterSearchEnabled)
        assertEquals(7500.0, repo.paymentSystemConfig.first().minPayoutBdt, 0.01)

        // Re-enabling via Master Feature Flags syncs back
        repo.ownerUpdateMasterFeatureFlags(
            actingUserId = owner.id,
            newConfig = defaultCfg.copy(searchEnabled = true, minWithdrawalBdt = 6000.0)
        ).getOrThrow()

        assertTrue(repo.searchSystemConfig.first().masterSearchEnabled)
        assertEquals(6000.0, repo.paymentSystemConfig.first().minPayoutBdt, 0.01)
    }

    @Test
    fun owner_nid_and_face_verification_toggles_are_strictly_enforced() = runTest {
        val defaultCfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(defaultCfg.ownerEmail, defaultCfg.ownerPin, null).getOrThrow()

        val user = repo.signInWithGoogleProfile("Rafiq", "rafiq@gmail.com").getOrThrow()
        // Default config has nidVerificationEnabled = false and faceVerificationEnabled = false:
        // Channel creation succeeds without NID when nidVerificationEnabled = false
        val ch = repo.createChannel(
            ownerUserId = user.id,
            name = "Rafiq Vlogs",
            phone = "+8801611000000",
            email = "rafiq@gmail.com",
            category = "Vlogs",
            channelType = ChannelType.CREATOR,
            description = "Daily life"
        ).getOrThrow()

        // Owner enables NID verification -> channel creation without NID must fail
        repo.ownerUpdatePlatformConfig(
            actingUserId = owner.id,
            config = defaultCfg.copy(nidVerificationEnabled = true, faceVerificationEnabled = true)
        ).getOrThrow()

        val user2 = repo.signInWithGoogleProfile("Karim", "karim2@gmail.com").getOrThrow()
        val missingNidCreate = repo.createChannel(
            ownerUserId = user2.id,
            name = "Karim Minimal",
            phone = "+8801611000001",
            email = "karim2@gmail.com"
        )
        assertTrue("Channel creation without NID must fail when NID verification is ON", missingNidCreate.isFailure)

        // Missing selfie in KYC verification form must fail when Face verification is ON
        val missingSelfie = repo.submitChannelVerification(
            channelId = ch.id,
            ownerUserId = user.id,
            channelName = ch.name,
            ownerFullName = "Rafiq Uddin",
            nidCardNumber = "1995123456789",
            nidFrontImageUri = "content://nid/front.jpg",
            selfieImageUri = "",
            countryName = "Bangladesh",
            divisionCity = "Dhaka",
            thanaPostVillage = "Mirpur"
        )
        assertTrue("Missing selfie must fail when Face verification is ON", missingSelfie.isFailure)

        // With valid NID + selfie provided, KYC verification submission succeeds
        val successResult = repo.submitChannelVerification(
            channelId = ch.id,
            ownerUserId = user.id,
            channelName = ch.name,
            ownerFullName = "Rafiq Uddin",
            nidCardNumber = "1995123456789",
            nidFrontImageUri = "content://nid/front.jpg",
            selfieImageUri = "content://selfie/rafiq.jpg",
            countryName = "Bangladesh",
            divisionCity = "Dhaka",
            thanaPostVillage = "Mirpur"
        )
        assertTrue(successResult.isSuccess)
    }

    @Test
    fun smart_downloads_and_live_chat_safety_filter_work_accurately() = runTest {
        val creator = repo.signInWithGoogleProfile("Samia", "samia@gmail.com").getOrThrow()
        repo.createChannel(
            ownerUserId = creator.id,
            name = "Samia Academy",
            phone = "+8801511000000",
            email = "samia@gmail.com",
            category = "Education",
            channelType = ChannelType.CREATOR,
            description = "Lessons"
        ).getOrThrow()
        repo.uploadVideo(
            ownerUserId = creator.id,
            title = "Smart Offline Lesson",
            description = "Learn fast",
            contentType = ContentType.LONG,
            category = "Education",
            tags = "lesson",
            mediaUri = "content://local/video1.mp4",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 90L,
            ownsCopyright = true
        ).getOrThrow()

        // When dataSaverEnabled is ON, Smart Downloads should pause (0 downloaded)
        repo.updateUserSettings {
            it.copy(
                smartDownloadsEnabled = true,
                dataSaverEnabled = true,
                downloadOverWifiOnly = false
            )
        }
        assertEquals(0, repo.syncSmartDownloads(context, creator.id, VideoResolutionOption.P480))

        // When dataSaverEnabled is OFF & cellular download is allowed, Smart Downloads saves eligible videos
        repo.updateUserSettings { it.copy(dataSaverEnabled = false, downloadOverWifiOnly = false) }
        assertEquals(1, repo.syncSmartDownloads(context, creator.id, VideoResolutionOption.P480))
        assertEquals(1, repo.observeDownloadedVideos(creator.id).first().size)

        // Live chat safety filter
        assertFalse(ContentAndSecurityScanner.isInappropriateLiveChat("Assalamu Alaikum everyone, great stream!"))
        assertTrue(ContentAndSecurityScanner.isInappropriateLiveChat("Check <script>alert(1)</script>"))
        assertTrue(ContentAndSecurityScanner.isInappropriateLiveChat("Free nsfw xxx link"))
    }

    @Test
    fun studio_channel_settings_and_owner_override_rules_work() = runTest {
        val creator = repo.signInWithGoogleProfile("Tahmid", "tahmid@gmail.com").getOrThrow()
        val ch = repo.createChannel(
            ownerUserId = creator.id,
            name = "Tahmid Studio",
            phone = "+8801911223344",
            email = "tahmid@gmail.com",
            category = "Tech",
            channelType = ChannelType.CREATOR,
            description = "Studio"
        ).getOrThrow()

        repo.studioUpdateAudience(creator.id, ch.id, AudienceType.MADE_FOR_KIDS).getOrThrow()
        repo.studioUpdateContentControls(
            actingUserId = creator.id,
            channelId = ch.id,
            commentPolicy = CommentPolicy.HOLD_FOR_REVIEW,
            aiDisclosureDefault = true,
            paidPromotionDefault = true
        ).getOrThrow()
        repo.studioUpdateClipsEnabled(creator.id, ch.id, false).getOrThrow()
        repo.studioUpdateCensorAutoCaptions(creator.id, ch.id, true).getOrThrow()
        repo.studioUpdateBrandPartnerAccess(
            actingUserId = creator.id,
            channelId = ch.id,
            enabled = true,
            contactEmail = "brand@tahmid.io"
        ).getOrThrow()

        val settings = repo.observeChannelStudioSettings(ch.id).first()
        assertEquals(AudienceType.MADE_FOR_KIDS, settings.defaultAudience)
        assertEquals(CommentPolicy.HOLD_FOR_REVIEW, settings.defaultCommentPolicy)
        assertTrue(settings.aiGeneratedDisclosureDefault)
        assertTrue(settings.paidPromotionDefault)
        assertFalse(settings.clipsEnabled)
        assertTrue(settings.censorAutoCaptionsEnabled)
        assertTrue(settings.brandPartnerAccessEnabled)
        assertEquals("brand@tahmid.io", settings.brandPartnerContactEmail)

        // Owner disables Earn tab for this specific channel
        val defaultCfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(defaultCfg.ownerEmail, defaultCfg.ownerPin, null).getOrThrow()
        repo.ownerSetChannelStudioFeatureOverride(
            actingUserId = owner.id,
            channelId = ch.id,
            feature = StudioFeatureKey.EARN,
            overrideEnabled = false
        ).getOrThrow()

        val access = repo.observeEffectiveStudioAccess(ch.id).first()
        assertFalse(access.isEnabled(StudioFeatureKey.EARN))
        assertTrue(access.isEnabled(StudioFeatureKey.COMMUNITY))
    }

    @Test
    fun you_dvd_branding_is_uppercase_everywhere_and_animation_settings_are_owner_only() = runTest {
        val en = com.example.localization.TuboxStrings.forLanguage(AppLanguage.ENGLISH)
        val bn = com.example.localization.TuboxStrings.forLanguage(AppLanguage.BENGALI)
        assertEquals("YOU DVD", en.appName)
        assertEquals("YOU DVD", bn.appName)
        assertTrue(en.creatorStudio.contains("YOU DVD"))
        assertTrue(en.creatorPayment.contains("YOU DVD"))
        assertEquals("YOU DVD", context.getString(R.string.app_name))

        // Default animation state
        val initial = repo.animationSettings.first()
        assertTrue(initial.openingAnimationEnabled)
        assertTrue(initial.adminPanelAnimationEnabled)
        assertTrue(initial.useDefaultAnimation)
        assertEquals(YouDvdAnimationStyle.ENERGY_ORBIT, initial.activeStyle)

        // Regular creator & Admin cannot modify animation settings
        val creator = repo.signInWithGoogleProfile("Viewer One", "viewer1@gmail.com").getOrThrow()
        assertTrue(
            repo.ownerUpdateAnimationSettings(creator.id) { it.copy(openingAnimationEnabled = false) }.isFailure
        )
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        repo.ownerSetUserAdminRole(owner.id, creator.id, true).getOrThrow()
        assertTrue(
            repo.ownerUpdateAnimationSettings(creator.id) { it.copy(adminPanelAnimationEnabled = false) }.isFailure
        )

        // Re-sign as Owner and update all animation settings + add future custom preset
        val reOwner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val updated = repo.ownerUpdateAnimationSettings(reOwner.id) {
            it.copy(
                openingAnimationEnabled = false,
                adminPanelAnimationEnabled = true,
                useDefaultAnimation = false,
                selectedAnimationKey = YouDvdAnimationStyle.NEON_PULSE.key,
                animationDurationMs = 1800
            )
        }.getOrThrow()
        assertFalse(updated.openingAnimationEnabled)
        assertTrue(updated.adminPanelAnimationEnabled)
        assertFalse(updated.useDefaultAnimation)
        assertEquals(YouDvdAnimationStyle.NEON_PULSE, updated.activeStyle)
        assertEquals(1800, updated.animationDurationMs)

        val withPreset = repo.ownerAddCustomAnimationPreset(reOwner.id, " Eid Golden Intro ").getOrThrow()
        assertTrue("Eid Golden Intro" in withPreset.customAnimationEntries())
        assertEquals(withPreset, repo.animationSettings.first())
    }
}

