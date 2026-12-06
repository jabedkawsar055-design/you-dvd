package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.PaymentAccountEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxRepository
import com.example.localization.TuboxStrings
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
class TuboxRepositoryTest {
    private lateinit var db: TuboxDatabase
    private lateinit var repo: TuboxRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TuboxRepository(
            db.tuboxDao(),
            UserPreferencesDataStore(context),
            aiKeyStore = AiSecureKeyStore(context)
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun guest_cannot_like_comment_or_subscribe() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sampleVid = com.example.data.local.VideoEntity(
            id = "vid_1",
            channelId = "ch_1",
            title = "Guest Watch Video",
            description = "Desc",
            contentType = ContentType.LONG,
            category = "Tech",
            mediaUri = "https://example.com/v.mp4"
        )
        assertTrue(repo.toggleLike("vid_1", null).isFailure)
        assertTrue(repo.postComment("vid_1", null, "Hello").isFailure)
        assertTrue(repo.recordShare("vid_1", null).isFailure)
        assertTrue(repo.toggleSubscription(null, "ch_1").isFailure)
        assertTrue(repo.downloadVideoOffline(context, sampleVid, null, VideoResolutionOption.P720).isFailure)
    }

    @Test
    fun channel_creation_and_copyright_gate_enforced() = runTest {
        val user = repo.signInWithGoogleProfile("Amina Rahman", "amina@gmail.com").getOrThrow()
        // Cannot upload before creating channel
        val noChannelUpload = repo.uploadVideo(
            ownerUserId = user.id,
            title = "Test",
            description = "Desc",
            contentType = ContentType.SHORT,
            category = "Tech",
            tags = "test",
            mediaUri = "content://video/1",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 30L,
            ownsCopyright = true
        )
        assertTrue(noChannelUpload.isFailure)

        val ch = repo.createChannel(
            ownerUserId = user.id,
            name = "Amina Tech",
            phone = "+8801711000000",
            email = "amina@gmail.com",
            category = "Tech",
            channelType = ChannelType.CREATOR,
            description = "Tech tutorials"
        ).getOrThrow()

        // Cannot upload without copyright attestation
        val noCopyright = repo.uploadVideo(
            ownerUserId = user.id,
            title = "My Short",
            description = "Desc",
            contentType = ContentType.SHORT,
            category = "Tech",
            tags = "short",
            mediaUri = "content://video/1",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 30L,
            ownsCopyright = false
        )
        assertTrue(noCopyright.isFailure)

        val video = repo.uploadVideo(
            ownerUserId = user.id,
            title = "My Short",
            description = "Desc",
            contentType = ContentType.SHORT,
            category = "Tech",
            tags = "short",
            mediaUri = "content://video/1",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 30L,
            ownsCopyright = true
        ).getOrThrow()
        assertEquals(ch.id, video.channelId)
    }

    @Test
    fun analytics_ranking_and_withdrawal_minimum_enforced() = runTest {
        val user = repo.signInWithGoogleProfile("Karim", "karim@gmail.com").getOrThrow()
        val ch = repo.createChannel(
            ownerUserId = user.id,
            name = "Karim Media",
            phone = "+8801811000000",
            email = "karim@gmail.com",
            category = "Movies",
            channelType = ChannelType.BUSINESS,
            description = "Cinema"
        ).getOrThrow()

        val v1 = repo.uploadVideo(
            ownerUserId = user.id,
            title = "Video One",
            description = "d1",
            contentType = ContentType.LONG,
            category = "Movies",
            tags = "",
            mediaUri = "https://example.com/1.mp4",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 100L,
            ownsCopyright = true
        ).getOrThrow()
        val v2 = repo.uploadVideo(
            ownerUserId = user.id,
            title = "Video Two",
            description = "d2",
            contentType = ContentType.LONG,
            category = "Movies",
            tags = "",
            mediaUri = "https://example.com/2.mp4",
            thumbnailUri = "",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 100L,
            ownsCopyright = true
        ).getOrThrow()

        // Approve monetization & record watch sessions
        repo.adminReviewMonetization(ch.id, approved = true, note = "Verified")
        repo.recordVideoViewStart(v2.id)
        repo.recordWatchSession(v2.id, viewerUserId = "viewer_1", watchedSeconds = 90L, completed = true)

        val rankings = repo.computeChannelVideoAnalytics(ch.id)
        assertEquals(2, rankings.size)
        assertEquals(v2.id, rankings.first().videoId)
        assertEquals(1, rankings.first().rankInChannel)

        val bKashAcc = PaymentAccountEntity(
            id = "pay_1",
            channelId = ch.id,
            methodType = PaymentMethodType.BKASH,
            accountTitle = "Karim",
            accountNumberOrIban = "01811000000",
            providerId = "mfs_bkash",
            verificationStatus = PaymentAccountVerificationStatus.APPROVED
        )
        // Below BDT 5,000 must fail even for approved accounts
        assertTrue(repo.requestWithdrawal(ch.id, bKashAcc, 1000.0).isFailure)

        // Coming soon international method must fail when disabled
        val intlAcc = PaymentAccountEntity(
            id = "pay_intl",
            channelId = ch.id,
            methodType = PaymentMethodType.INTL_BANK,
            accountTitle = "Karim",
            accountNumberOrIban = "IBAN123"
        )
        assertTrue(repo.addPaymentAccount(ch.id, PaymentMethodType.INTL_BANK, "Karim", "IBAN123", "").isFailure)
        assertTrue(repo.requestWithdrawal(ch.id, intlAcc, 5000.0).isFailure)
    }

    @Test
    fun all_15_languages_and_rtl_supported() {
        assertEquals(15, AppLanguage.entries.size)
        assertTrue(AppLanguage.ARABIC.isRtl)
        assertTrue(AppLanguage.URDU.isRtl)
        assertFalse(AppLanguage.BENGALI.isRtl)
        assertFalse(AppLanguage.ENGLISH.isRtl)
        AppLanguage.entries.forEach { lang ->
            val s = TuboxStrings.forLanguage(lang)
            assertTrue(s.home.isNotBlank())
            assertTrue(s.withdrawMoney.isNotBlank())
        }
    }

    @Test
    fun short_disallows_thumbnail_draft_schedule_publish_and_brand_collab() = runTest {
        val user = repo.signInWithGoogleProfile("Nadia Islam", "nadia@gmail.com").getOrThrow()
        val ch = repo.createChannel(
            ownerUserId = user.id,
            name = "Nadia Lifestyle",
            phone = "+8801911000000",
            email = "nadia@gmail.com",
            category = "Lifestyle",
            channelType = ChannelType.CREATOR,
            description = "Lifestyle vlogs"
        ).getOrThrow()

        // Short video must strip thumbnailUri even if passed
        val shortVideo = repo.uploadVideo(
            ownerUserId = user.id,
            title = "Quick Tip",
            description = "Fast tip",
            contentType = ContentType.SHORT,
            category = "Lifestyle",
            tags = "tip",
            mediaUri = "https://example.com/short.mp4",
            thumbnailUri = "https://example.com/ignored_thumb.jpg",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 40L,
            ownsCopyright = true,
            tagline = "30 sec hack",
            trimStartSeconds = 2,
            trimEndSeconds = 25,
            filterPreset = VideoFilterPreset.WARM,
            muteAudio = true,
            audienceType = AudienceType.MADE_FOR_KIDS,
            isAiGenerated = true,
            publishStatus = PublishStatus.PUBLISHED
        ).getOrThrow()
        assertEquals("", shortVideo.thumbnailUri)
        assertEquals("30 sec hack", shortVideo.tagline)
        assertEquals(AudienceType.MADE_FOR_KIDS, shortVideo.audienceType)
        assertTrue(shortVideo.isAiGenerated)
        assertTrue(shortVideo.muteAudio)
        assertEquals(VideoFilterPreset.WARM, shortVideo.filterPreset)

        // Long video preserves custom thumbnail and supports Draft -> Publish Now
        val draftLong = repo.uploadVideo(
            ownerUserId = user.id,
            title = "Full Documentary",
            description = "Detailed review",
            contentType = ContentType.LONG,
            category = "Lifestyle",
            tags = "doc",
            mediaUri = "https://example.com/long.mp4",
            thumbnailUri = "https://example.com/custom_thumb.jpg",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 300L,
            ownsCopyright = true,
            tagline = "Behind the scenes",
            audienceType = AudienceType.ADULTS_18_PLUS,
            isAiGenerated = false,
            publishStatus = PublishStatus.DRAFT
        ).getOrThrow()
        assertEquals("https://example.com/custom_thumb.jpg", draftLong.thumbnailUri)
        assertEquals(PublishStatus.DRAFT, draftLong.publishStatus)

        repo.publishVideoNow(draftLong.id)
        val updatedLong = db.tuboxDao().getVideoById(draftLong.id)
        assertNotNull(updatedLong)
        assertEquals(PublishStatus.PUBLISHED, updatedLong?.publishStatus)

        // Update brand sponsorship / PR product shipping box
        repo.updateChannelProfile(
            channelId = ch.id,
            name = ch.name,
            description = ch.description,
            category = ch.category,
            avatarUri = ch.avatarUri,
            bannerUri = ch.bannerUri,
            businessCollabBox = "Brands can ship PR packages to Dhaka Office #12",
            businessContactEmail = "brands@nadia.example.com"
        ).getOrThrow()
        val updatedCh = db.tuboxDao().getChannelById(ch.id)
        assertEquals("Brands can ship PR packages to Dhaka Office #12", updatedCh?.businessCollabBox)
        assertEquals("brands@nadia.example.com", updatedCh?.businessContactEmail)
    }

    @Test
    fun youtube_upload_rules_playlists_community_and_comments_enforced() = runTest {
        val owner = repo.signInWithGoogleProfile("Tariq Hasan", "tariq@gmail.com").getOrThrow()
        val viewer = repo.signInWithGoogleProfile("Rafi Ahmed", "rafi@gmail.com").getOrThrow()

        val ch = repo.createChannel(
            ownerUserId = owner.id,
            name = "Tariq Studio",
            phone = "+8801712345678",
            email = "tariq@gmail.com",
            category = "Education",
            channelType = ChannelType.CREATOR,
            description = "Kotlin & Android tutorials"
        ).getOrThrow()
        assertEquals("@tariqstudio", ch.handle)

        val playlist = repo.createPlaylist(owner.id, "Android Masterclass", "Step by step").getOrThrow()
        assertEquals(ch.id, playlist.channelId)

        val unlistedVideo = repo.uploadVideo(
            ownerUserId = owner.id,
            title = "Secret Unlisted Lesson",
            description = "For playlist students",
            contentType = ContentType.LONG,
            category = "Education",
            tags = "kotlin,android",
            mediaUri = "https://example.com/lesson.mp4",
            thumbnailUri = "https://example.com/thumb.jpg",
            posterUri = "",
            releaseDate = "",
            durationSeconds = 420L,
            playlistId = playlist.id,
            videoLanguage = "Bengali",
            recordingLocation = "Dhaka, Bangladesh",
            hasPaidPromotion = true,
            commentPolicy = CommentPolicy.DISABLED,
            allowRemix = false,
            publishStatus = PublishStatus.UNLISTED,
            ownsCopyright = true
        ).getOrThrow()

        assertEquals(PublishStatus.UNLISTED, unlistedVideo.publishStatus)
        assertEquals(playlist.id, unlistedVideo.playlistId)
        assertTrue(unlistedVideo.hasPaidPromotion)
        assertEquals(CommentPolicy.DISABLED, unlistedVideo.commentPolicy)

        // Disabled comments must block posting comments
        assertTrue(repo.postComment(unlistedVideo.id, viewer.id, "Great lesson!").isFailure)

        // Community post & poll voting (only 1 vote per user)
        val post = repo.createCommunityPost(
            ownerUserId = owner.id,
            text = "What topic should we cover next?",
            pollOptionA = "Jetpack Compose",
            pollOptionB = "Room Database"
        ).getOrThrow()
        assertTrue(repo.voteCommunityPoll(post.id, viewer.id, 0).isSuccess)
        assertTrue(repo.voteCommunityPoll(post.id, viewer.id, 1).isFailure)

        // Customize channel handle, links, and featured video
        repo.updateChannelProfile(
            channelId = ch.id,
            name = "Tariq Pro Studio",
            handle = "TariqProBD",
            description = "Updated bio",
            category = "Tech",
            linksCsv = "tariq.dev",
            location = "Chattogram, Bangladesh",
            featuredVideoId = unlistedVideo.id,
            avatarUri = "",
            bannerUri = ""
        ).getOrThrow()
        val refreshedCh = db.tuboxDao().getChannelById(ch.id)
        assertEquals("@tariqprobd", refreshedCh?.handle)
        assertEquals("tariq.dev", refreshedCh?.linksCsv)
        assertEquals(unlistedVideo.id, refreshedCh?.featuredVideoId)
    }

    @Test
    fun unlimited_long_video_minutes_and_aspect_ratio_supported() = runTest {
        val user = repo.signInWithGoogleProfile("Sumon Kabir", "sumon@gmail.com").getOrThrow()
        repo.createChannel(
            ownerUserId = user.id,
            name = "Sumon Docs",
            phone = "+8801711998877",
            email = "sumon@gmail.com",
            category = "Education",
            channelType = ChannelType.CREATOR,
            description = "Long documentaries"
        ).getOrThrow()

        // 240 minutes (4 hours = 14,400 seconds) Long Video with 16:9 size & file size
        val longDoc = repo.uploadVideo(
            ownerUserId = user.id,
            title = "4-Hour Full Course",
            description = "Unlimited duration test",
            contentType = ContentType.LONG,
            category = "Education",
            tags = "course,long",
            mediaUri = "https://example.com/4hr.mp4",
            thumbnailUri = "https://example.com/thumb4hr.jpg",
            aspectRatio = "16:9",
            fileSizeMb = 1420.5,
            durationSeconds = 14_400L,
            ownsCopyright = true
        ).getOrThrow()

        assertEquals(14_400L, longDoc.durationSeconds)
        assertEquals("16:9", longDoc.aspectRatio)
        assertEquals(1420.5, longDoc.fileSizeMb, 0.01)
        assertEquals("https://example.com/thumb4hr.jpg", longDoc.thumbnailUri)

        // Short with 9:16 ignores thumbnail
        val verticalShort = repo.uploadVideo(
            ownerUserId = user.id,
            title = "Vertical Reel",
            description = "9:16 test",
            contentType = ContentType.SHORT,
            category = "Entertainment",
            tags = "shorts",
            mediaUri = "https://example.com/reel.mp4",
            thumbnailUri = "https://example.com/ignored.jpg",
            aspectRatio = "9:16",
            fileSizeMb = 14.2,
            durationSeconds = 25L,
            ownsCopyright = true
        ).getOrThrow()

        assertEquals("9:16", verticalShort.aspectRatio)
        assertEquals("", verticalShort.thumbnailUri)
        assertEquals(2, ContentType.entries.size)
        assertEquals(listOf("9:16", "16:9"), VideoAspectRatio.entries.map { it.code })
        assertFalse(TuboxRoute.entries.any { it.route.contains("movie", ignoreCase = true) })
    }

    @Test
    fun studio_comments_saved_downloaded_and_preferences_work() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val creator = repo.signInWithGoogleProfile("Creator BD", "creator@gmail.com").getOrThrow()
        val viewer = repo.signInWithGoogleProfile("Viewer BD", "viewer@gmail.com").getOrThrow()

        val ch = repo.createChannel(
            ownerUserId = creator.id,
            name = "Creator BD",
            phone = "+8801700001122",
            email = "creator@gmail.com",
            category = "Tech",
            channelType = ChannelType.CREATOR,
            description = "Studio test channel"
        ).getOrThrow()

        val vid = repo.uploadVideo(
            ownerUserId = creator.id,
            title = "Studio Workflow Guide",
            description = "Full tutorial",
            contentType = ContentType.LONG,
            category = "Tech",
            tags = "studio",
            mediaUri = "https://example.com/studio.mp4",
            thumbnailUri = "https://example.com/studio_thumb.jpg",
            aspectRatio = "16:9",
            durationSeconds = 600L,
            ownsCopyright = true
        ).getOrThrow()

        assertTrue(repo.postComment(vid.id, viewer.id, "Awesome tutorial!").isSuccess)
        val channelComments = repo.observeChannelComments(ch.id).first()
        assertEquals(1, channelComments.size)
        assertEquals("Awesome tutorial!", channelComments.first().text)

        repo.deleteChannelComment(channelComments.first().id)
        assertTrue(repo.observeChannelComments(ch.id).first().isEmpty())

        // Save and Download video
        assertTrue(repo.toggleSaveVideo(vid.id, viewer.id))
        assertEquals(1, repo.observeSavedVideos(viewer.id).first().size)
        assertFalse(repo.toggleSaveVideo(vid.id, viewer.id))
        assertEquals(0, repo.observeSavedVideos(viewer.id).first().size)

        repo.updateUserSettings { it.copy(downloadOverWifiOnly = false) }
        val downloaded = repo.downloadVideoOffline(context, vid, viewer.id, VideoResolutionOption.P720).getOrThrow()
        assertEquals("720p HD", downloaded.resolutionLabel)
        assertEquals(1, repo.observeDownloadedVideos(viewer.id).first().size)
        repo.removeDownloadedVideo(vid.id, viewer.id)
        assertEquals(0, repo.observeDownloadedVideos(viewer.id).first().size)

        // Channel Background Color & Video Resolution Settings
        repo.setChannelBackgroundStyle(ChannelBackgroundStyle.WHITE)
        assertEquals(ChannelBackgroundStyle.WHITE, repo.channelBackgroundStyle.first())
        repo.setChannelBackgroundStyle(ChannelBackgroundStyle.BLACK)
        assertEquals(ChannelBackgroundStyle.BLACK, repo.channelBackgroundStyle.first())

        repo.setVideoResolution(VideoResolutionOption.P1080)
        assertEquals(VideoResolutionOption.P1080, repo.videoResolution.first())
    }

    @Test
    fun channel_verification_form_submission_and_admin_approval_works() = runTest {
        // Every supported language maps to a distinct non-blank country name
        assertEquals(15, AppLanguage.entries.size)
        AppLanguage.entries.forEach { lang ->
            assertTrue(lang.countryEnglishName.isNotBlank())
            assertTrue(lang.countryBengaliName.isNotBlank())
        }

        val user = repo.signInWithGoogleProfile("Farhan Sadik", "farhan@gmail.com").getOrThrow()
        val ch = repo.createChannel(
            ownerUserId = user.id,
            name = "Farhan Vlogs",
            phone = "+8801711223344",
            email = "farhan@gmail.com",
            category = "Lifestyle",
            channelType = ChannelType.CREATOR,
            description = "Travel and daily vlogs"
        ).getOrThrow()

        // Short / invalid NID or missing divisionCity / thanaPostVillage must fail
        assertTrue(
            repo.submitChannelVerification(
                channelId = ch.id,
                ownerUserId = user.id,
                channelName = "Farhan Vlogs",
                ownerFullName = "Farhan Sadik",
                nidCardNumber = "123",
                nidFrontImageUri = "",
                countryName = "Bangladesh",
                divisionCity = "Dhaka Division, Dhaka",
                thanaPostVillage = "Mirpur, Mirpur-10, Kazipara"
            ).isFailure
        )
        assertTrue(
            repo.submitChannelVerification(
                channelId = ch.id,
                ownerUserId = user.id,
                channelName = "Farhan Vlogs",
                ownerFullName = "Farhan Sadik",
                nidCardNumber = "1995123456789",
                nidFrontImageUri = "",
                countryName = "Bangladesh",
                divisionCity = "",
                thanaPostVillage = "Mirpur, Mirpur-10, Kazipara"
            ).isFailure
        )
        assertTrue(
            repo.submitChannelVerification(
                channelId = ch.id,
                ownerUserId = user.id,
                channelName = "Farhan Vlogs",
                ownerFullName = "Farhan Sadik",
                nidCardNumber = "1995123456789",
                nidFrontImageUri = "",
                countryName = "Bangladesh",
                divisionCity = "Dhaka Division, Dhaka",
                thanaPostVillage = ""
            ).isFailure
        )

        // Valid verification submission persists PENDING verification with Division/City and Thana/Post/Village
        val submitted = repo.submitChannelVerification(
            channelId = ch.id,
            ownerUserId = user.id,
            channelName = "Farhan Vlogs Official",
            ownerFullName = "Farhan Sadik",
            nidCardNumber = "1995123456789",
            nidFrontImageUri = "content://nid/front.jpg",
            countryName = "Bangladesh",
            divisionCity = "Dhaka Division, Dhaka City",
            thanaPostVillage = "Thana: Mirpur, Post: Mirpur-10, Village: Kazipara",
            fullBiodata = "DOB: 12 May 1995, Full-time Creator"
        ).getOrThrow()

        assertEquals(ChannelVerificationStatus.PENDING, submitted.status)
        assertEquals("Farhan Vlogs Official", submitted.channelName)
        assertEquals("1995123456789", submitted.nidCardNumber)
        assertEquals("Bangladesh", submitted.countryName)
        assertEquals("Dhaka Division, Dhaka City", submitted.divisionCity)
        assertEquals("Thana: Mirpur, Post: Mirpur-10, Village: Kazipara", submitted.thanaPostVillage)

        // Admin approves verification -> ChannelEntity becomes verified
        repo.adminReviewChannelVerification(ch.id, approved = true, note = "Verified NID")
        val updatedCh = db.tuboxDao().getChannelById(ch.id)
        assertNotNull(updatedCh)
        assertTrue(updatedCh!!.isVerified)
        assertEquals(ChannelVerificationStatus.VERIFIED, updatedCh.verificationStatus)
        assertEquals("Farhan Vlogs Official", updatedCh.name)
    }

    @Test
    fun tubox_owner_blocks_admins_and_controls_all_settings() = runTest {
        // 1. Standard Admin cannot unlock TUBOX Owner or modify Owner settings
        val admin = repo.signInAsDemoAdmin()
        assertTrue(admin.isAdmin)
        assertFalse(admin.isAppOwner)

        val blockedUnlock = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", admin.id)
        assertTrue(blockedUnlock.isFailure)

        val blockedConfigSave = repo.ownerUpdatePlatformConfig(
            admin.id,
            com.example.data.local.PlatformConfigEntity(ownerSupportPhone = "+8801999999999")
        )
        assertTrue(blockedConfigSave.isFailure)

        val blockedRoleChange = repo.ownerSetUserAdminRole(admin.id, "some_user", true)
        assertTrue(blockedRoleChange.isFailure)

        // 2. Sign out Admin, unlock as real App Owner with valid password
        repo.signOut()
        val wrongPin = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "0000", null)
        assertTrue(wrongPin.isFailure)

        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        assertTrue(owner.isAppOwner)
        assertFalse(owner.isAdmin)

        // 3. App Owner controls Call & Master App Settings
        val newCfg = com.example.data.local.PlatformConfigEntity(
            ownerSupportPhone = "+8801711009988",
            ownerCallEnabled = true,
            adSkipSeconds = 7,
            shortsEnabled = false,
            downloadsEnabled = true
        )
        repo.ownerUpdatePlatformConfig(owner.id, newCfg).getOrThrow()
        val persistedCfg = repo.platformConfig.first()
        assertEquals("+8801711009988", persistedCfg.ownerSupportPhone)
        assertEquals(7, persistedCfg.adSkipSeconds)
        assertFalse(persistedCfg.shortsEnabled)

        // 4. App Owner can grant/revoke Admin role
        val creator = repo.signInWithGoogleProfile("Promoted Creator", "promoted@gmail.com").getOrThrow()
        repo.ownerSetUserAdminRole(owner.id, creator.id, true).getOrThrow()
        assertTrue(db.tuboxDao().getUserById(creator.id)!!.isAdmin)
        repo.ownerSetUserAdminRole(owner.id, creator.id, false).getOrThrow()
        assertFalse(db.tuboxDao().getUserById(creator.id)!!.isAdmin)
    }

    @Test
    fun youtube_settings_and_history_persist() = runTest {
        assertEquals(18, YouTubeSettingSection.entries.size)

        repo.updateUserSettings {
            it.copy(
                familyRestrictedMode = true,
                dataSaverEnabled = true,
                dailyBreakReminderMinutes = 30,
                autoplayNextVideo = false,
                pairedTvCode = "482910",
                connectedAppsCsv = "Google Account,Smart TV Cast"
            )
        }

        val settings = repo.userSettings.first()
        assertTrue(settings.familyRestrictedMode)
        assertTrue(settings.dataSaverEnabled)
        assertEquals(30, settings.dailyBreakReminderMinutes)
        assertFalse(settings.autoplayNextVideo)
        assertEquals("482910", settings.pairedTvCode)
        assertEquals("Google Account,Smart TV Cast", settings.connectedAppsCsv)
    }

    @Test
    fun gmail_only_and_mobile_password_auth_do_not_create_channel() = runTest {
        // 1. Gmail-only quick sign-in succeeds and starts with email initial, without creating a channel
        val gmailUser = repo.signInWithGoogleProfile("", "tanvir@gmail.com").getOrThrow()
        assertEquals("tanvir", gmailUser.displayName)
        assertEquals('T', gmailUser.displayName.first().uppercaseChar())
        assertNull(repo.observeChannelByOwner(gmailUser.id).first())

        // 2. Mobile password registration validates matching confirm password & duplicate number
        repo.signOut()
        val mismatch = repo.registerWithMobilePassword("Sadia Akter", "+8801712340000", "pass12", "wrong12")
        assertTrue(mismatch.isFailure)

        val registered = repo.registerWithMobilePassword("Sadia Akter", "+8801712340000", "secret99", "secret99").getOrThrow()
        assertEquals("Sadia Akter", registered.displayName)
        assertEquals('S', registered.displayName.first().uppercaseChar())
        assertNull(repo.observeChannelByOwner(registered.id).first())

        // Duplicate phone registration must fail
        val duplicate = repo.registerWithMobilePassword("Another User", "+8801712340000", "secret99", "secret99")
        assertTrue(duplicate.isFailure)

        // 3. Mobile password login validates password
        repo.signOut()
        assertTrue(repo.loginWithMobilePassword("+8801712340000", "wrongpass").isFailure)
        val loggedIn = repo.loginWithMobilePassword("+8801712340000", "secret99").getOrThrow()
        assertEquals(registered.id, loggedIn.id)
    }

    @Test
    fun owner_nid_verification_switch_controls_channel_creation_and_blocks_non_owners() = runTest {
        // Regular user & Admin CANNOT toggle NID Verification
        val regularUser = repo.signInWithGoogleProfile("Karim", "karim.creator@gmail.com").getOrThrow()
        assertTrue(repo.ownerSetNidVerification(regularUser.id, true).isFailure)
        assertFalse(repo.platformConfig.first().nidVerificationEnabled)

        val admin = repo.signInAsDemoAdmin()
        assertTrue(repo.ownerSetNidVerification(admin.id, true).isFailure)
        assertFalse(repo.platformConfig.first().nidVerificationEnabled)

        // Admin saving platform config must NOT override nidVerificationEnabled
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        repo.ownerSetNidVerification(owner.id, true).getOrThrow()
        assertTrue(repo.platformConfig.first().nidVerificationEnabled)

        repo.adminUpdatePlatformConfig(
            repo.platformConfig.first().copy(nidVerificationEnabled = false, minWithdrawalBdt = 4000.0)
        )
        assertTrue(repo.platformConfig.first().nidVerificationEnabled)
        assertEquals(5000.0, repo.platformConfig.first().minWithdrawalBdt, 0.01)

        // When NID Verification is ON: createChannel requires NID number, front photo, back photo, and selfie
        assertTrue(
            repo.createChannel(
                ownerUserId = regularUser.id,
                name = "Karim Minimal",
                phone = "+8801711112222",
                email = "karim.creator@gmail.com"
            ).isFailure
        )
        assertTrue(
            repo.createChannel(
                ownerUserId = regularUser.id,
                name = "Karim Missing Selfie",
                phone = "+8801711112222",
                email = "karim.creator@gmail.com",
                nidNumber = "1995123456",
                nidFrontImageUri = "content://nid/front.jpg",
                nidBackImageUri = "content://nid/back.jpg",
                selfieImageUri = ""
            ).isFailure
        )

        val verifiedOnChannel = repo.createChannel(
            ownerUserId = regularUser.id,
            name = "Karim Full KYC",
            phone = "+8801711112222",
            email = "karim.creator@gmail.com",
            nidNumber = "1995123456",
            nidFrontImageUri = "content://nid/front.jpg",
            nidBackImageUri = "content://nid/back.jpg",
            selfieImageUri = "content://nid/selfie.jpg"
        ).getOrThrow()
        assertEquals("1995123456", verifiedOnChannel.nidNumber)
        assertEquals("content://nid/front.jpg", verifiedOnChannel.nidFrontImageUri)
        assertEquals("content://nid/back.jpg", verifiedOnChannel.nidBackImageUri)
        assertEquals("content://nid/selfie.jpg", verifiedOnChannel.selfieImageUri)
        assertEquals(ChannelVerificationStatus.PENDING, verifiedOnChannel.verificationStatus)
        val savedVer = repo.observeChannelVerification(verifiedOnChannel.id).first()
        assertNotNull(savedVer)
        assertEquals("content://nid/back.jpg", savedVer?.nidBackImageUri)
        assertEquals("content://nid/selfie.jpg", savedVer?.selfieImageUri)

        // When Owner flips NID Verification OFF: channel creation only needs Name, Mobile, Gmail and stores ZERO NID data
        repo.ownerSetNidVerification(owner.id, false).getOrThrow()
        assertFalse(repo.platformConfig.first().nidVerificationEnabled)

        val secondUser = repo.signInWithGoogleProfile("Nila", "nila@gmail.com").getOrThrow()
        val offChannel = repo.createChannel(
            ownerUserId = secondUser.id,
            name = "Nila Daily",
            phone = "+8801811113333",
            email = "nila@gmail.com",
            nidNumber = "9999999999",
            nidFrontImageUri = "content://should_not_store_front.jpg",
            nidBackImageUri = "content://should_not_store_back.jpg",
            selfieImageUri = "content://should_not_store_selfie.jpg"
        ).getOrThrow()
        assertEquals("", offChannel.nidNumber)
        assertEquals("", offChannel.nidFrontImageUri)
        assertEquals("", offChannel.nidBackImageUri)
        assertEquals("", offChannel.selfieImageUri)
        assertEquals(ChannelVerificationStatus.NOT_SUBMITTED, offChannel.verificationStatus)
        assertNull(repo.observeChannelVerification(offChannel.id).first())
    }

    @Test
    fun bangladesh_payment_system_owner_control_forms_admin_review_and_payout_rules() = runTest {
        // 1. Verify catalog structure: 4 MFS + 4 Bank Categories + Sammilito Islami Bank consolidation
        assertEquals(4, BangladeshPaymentCatalog.mfsProviders.size)
        assertEquals(4, BankCategory.entries.size)
        assertTrue(BangladeshPaymentCatalog.scheduledBanks.any { it.id == "bank_sammilito_islami" })

        val creator = repo.signInWithGoogleProfile("Rahim Creator", "rahim.bd@gmail.com").getOrThrow()
        val channel = repo.createChannel(
            ownerUserId = creator.id,
            name = "Rahim Bangla TV",
            phone = "+8801711223344",
            email = "rahim.bd@gmail.com"
        ).getOrThrow()
        // Seed channel balance >= 5,000 BDT so payout gate is isolated cleanly
        db.tuboxDao().addChannelEarnings(channel.id, 8000.0)

        val admin = repo.signInAsDemoAdmin()
        // Non-owners (creator and Admin) CANNOT toggle MFS or Banks
        assertTrue(repo.ownerToggleMfsProvider(creator.id, "mfs_bkash", false).isFailure)
        assertTrue(repo.ownerToggleMfsProvider(admin.id, "mfs_bkash", false).isFailure)
        assertTrue(repo.ownerToggleBankProvider(admin.id, "bank_sonali", false).isFailure)

        // 2. App Owner unlocks & disables Nagad and Sonali Bank
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        repo.ownerToggleMfsProvider(owner.id, "mfs_nagad", false).getOrThrow()
        repo.ownerToggleBankProvider(owner.id, "bank_sonali", false).getOrThrow()

        // Admin config save MUST preserve Owner's enabledMfsCsv & enabledBanksCsv
        repo.adminUpdatePlatformConfig(
            repo.platformConfig.first().copy(enabledMfsCsv = "mfs_nagad", enabledBanksCsv = "bank_sonali")
        )
        val preservedCfg = repo.platformConfig.first()
        assertFalse(BangladeshPaymentCatalog.isMfsEnabled("mfs_nagad", preservedCfg.enabledMfsCsv))
        assertFalse(BangladeshPaymentCatalog.isBankEnabled("bank_sonali", preservedCfg.enabledBanksCsv))

        // 3. Disabled MFS / Bank MUST block channel owner account submission
        assertTrue(
            repo.submitBangladeshMfsAccount(
                channelId = channel.id,
                ownerUserId = creator.id,
                channelOwnerName = "Rahim Uddin",
                channelName = channel.name,
                providerId = "mfs_nagad",
                accountHolderName = "Rahim Uddin",
                mobileNumber = "01711223344",
                mfsMode = MfsAccountMode.PERSONAL,
                contactMobileNumber = "01711223344"
            ).isFailure
        )
        assertTrue(
            repo.submitBangladeshBankAccount(
                channelId = channel.id,
                ownerUserId = creator.id,
                channelOwnerName = "Rahim Uddin",
                channelName = channel.name,
                bankId = "bank_sonali",
                accountHolderName = "Rahim Uddin",
                accountNumber = "123456789012",
                branchName = "Motijheel",
                districtName = "Dhaka",
                routingNumber = "200274351",
                bankAccountType = BankAccountCategoryType.SAVINGS,
                contactMobileNumber = "01711223344"
            ).isFailure
        )

        // 4. Submit valid 7-field MFS (bKash) and 10-field Bank (BRAC) -> starts as PENDING_VERIFICATION
        val bkashAcc = repo.submitBangladeshMfsAccount(
            channelId = channel.id,
            ownerUserId = creator.id,
            channelOwnerName = "Rahim Uddin",
            channelName = channel.name,
            providerId = "mfs_bkash",
            accountHolderName = "Rahim Uddin",
            mobileNumber = "01711223344",
            mfsMode = MfsAccountMode.MERCHANT,
            contactMobileNumber = "01811223344"
        ).getOrThrow()
        assertEquals(PaymentAccountVerificationStatus.PENDING_VERIFICATION, bkashAcc.verificationStatus)
        assertEquals("Merchant", bkashAcc.mfsAccountMode)

        val bracAcc = repo.submitBangladeshBankAccount(
            channelId = channel.id,
            ownerUserId = creator.id,
            channelOwnerName = "Rahim Uddin",
            channelName = channel.name,
            bankId = "bank_brac",
            accountHolderName = "Rahim Uddin",
            accountNumber = "1501204567890001",
            branchName = "Gulshan Branch",
            districtName = "Dhaka",
            routingNumber = "060261726",
            bankAccountType = BankAccountCategoryType.CURRENT,
            contactMobileNumber = "01811223344"
        ).getOrThrow()
        assertEquals(PaymentAccountVerificationStatus.PENDING_VERIFICATION, bracAcc.verificationStatus)
        assertEquals(BankAccountCategoryType.CURRENT.labelBn, bracAcc.bankAccountType)

        // Self-withdrawal is strictly blocked across all states
        assertTrue(repo.requestWithdrawal(channel.id, bkashAcc, 5500.0).isFailure)
        assertTrue(repo.requestWithdrawal(channel.id, bracAcc, 5500.0).isFailure)

        // 5. Standard Admin CANNOT review payment accounts (Owner-exclusive); App Owner approves bKash & rejects BRAC
        assertTrue(
            repo.adminReviewPaymentAccount(
                actingUserId = admin.id,
                accountId = bkashAcc.id,
                status = PaymentAccountVerificationStatus.APPROVED,
                note = "Admin blocked"
            ).isFailure
        )

        repo.adminReviewPaymentAccount(
            actingUserId = owner.id,
            accountId = bracAcc.id,
            status = PaymentAccountVerificationStatus.REJECTED,
            note = "Routing mismatch"
        ).getOrThrow()

        val approvedBkash = repo.adminReviewPaymentAccount(
            actingUserId = owner.id,
            accountId = bkashAcc.id,
            status = PaymentAccountVerificationStatus.APPROVED,
            note = "Verified bKash merchant"
        ).getOrThrow()
        assertEquals(PaymentAccountVerificationStatus.APPROVED, approvedBkash.verificationStatus)

        // Even after approval, self-withdrawal remains disabled
        assertTrue(repo.requestWithdrawal(channel.id, approvedBkash, 5500.0).isFailure)

        // 6. If Owner later disables bKash, saved account stays preserved, while monthly batch skips disabled provider
        repo.ownerToggleMfsProvider(owner.id, "mfs_bkash", false).getOrThrow()
        assertEquals(2, repo.observePaymentAccounts(channel.id).first().size)
        repo.adminReviewMonetization(channel.id, true, "Monetized", actingUserId = owner.id).getOrThrow()
        val skippedBatch = repo.ownerPrepareMonthlyPayouts(owner.id, "2026-04").getOrThrow()
        assertEquals(0, skippedBatch.createdPayouts.size)

        // 7. Re-enable bKash -> Owner prepares monthly payout batch & records audit log
        repo.ownerToggleMfsProvider(owner.id, "mfs_bkash", true).getOrThrow()
        val createdBatch = repo.ownerPrepareMonthlyPayouts(owner.id, "2026-04").getOrThrow()
        assertEquals(1, createdBatch.createdPayouts.size)

        val logs = repo.paymentAuditLogs.first()
        assertTrue(logs.any { it.actionType == "OWNER_DISABLE_MFS" })
        assertTrue(logs.any { it.actionType == "MFS_ACCOUNT_SUBMITTED" })
        assertTrue(logs.any { it.actionType == "BANK_ACCOUNT_SUBMITTED" })
        assertTrue(logs.any { it.actionType == "OWNER_VERIFY_ACCOUNT_APPROVED" })
        assertTrue(logs.any { it.actionType == "PAYOUT_BATCH_CREATED" })
    }

    @Test
    fun owner_toggling_app_features_off_and_on_enforces_visibility_and_blocks_actions() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val creator = repo.signInWithGoogleProfile("Tariq Creator", "tariq@gmail.com").getOrThrow()
        val channel = repo.createChannel(
            ownerUserId = creator.id,
            name = "Tariq Studio",
            phone = "+8801711009988",
            email = "tariq@gmail.com"
        ).getOrThrow()
        val initialVideo = repo.uploadVideo(
            ownerUserId = creator.id,
            title = "Initial Long Video",
            description = "Setup",
            contentType = ContentType.LONG,
            category = "Music",
            tags = "music",
            mediaUri = "content://media/long1.mp4",
            thumbnailUri = "",
            durationSeconds = 120L,
            ownsCopyright = true
        ).getOrThrow()

        // Non-owner cannot alter Master Feature Controls
        val unauthorizedCfg = repo.platformConfig.first().copy(shortsEnabled = false, downloadsEnabled = false)
        assertTrue(repo.ownerUpdatePlatformConfig(creator.id, unauthorizedCfg).isFailure)
        assertTrue(repo.platformConfig.first().shortsEnabled)

        // Owner disables Shorts, Live Streaming, Downloads, Comments, and restricts categories
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        val offCfg = repo.platformConfig.first().copy(
            shortsEnabled = false,
            liveStreamingEnabled = false,
            downloadsEnabled = false,
            commentsEnabled = false,
            guestWatchingEnabled = false,
            enabledCategoriesCsv = "Music,Sports"
        )
        repo.ownerUpdatePlatformConfig(owner.id, offCfg).getOrThrow()
        repo.ownerToggleMfsProvider(owner.id, "mfs_nagad", false).getOrThrow()
        repo.ownerToggleBankProvider(owner.id, "bank_brac", false).getOrThrow()

        val savedOffCfg = repo.platformConfig.first()
        assertFalse(savedOffCfg.shortsEnabled)
        assertFalse(savedOffCfg.liveStreamingEnabled)
        assertFalse(savedOffCfg.downloadsEnabled)
        assertFalse(savedOffCfg.commentsEnabled)
        assertFalse(savedOffCfg.guestWatchingEnabled)
        assertEquals("Music,Sports", savedOffCfg.enabledCategoriesCsv)
        assertFalse(BangladeshPaymentCatalog.isMfsEnabled("mfs_nagad", savedOffCfg.enabledMfsCsv))
        assertFalse(BangladeshPaymentCatalog.isBankEnabled("bank_brac", savedOffCfg.enabledBanksCsv))

        // While OFF, respective repository actions MUST fail
        assertTrue(
            repo.uploadVideo(
                ownerUserId = creator.id,
                title = "Blocked Short",
                description = "Should fail",
                contentType = ContentType.SHORT,
                category = "Music",
                tags = "short",
                mediaUri = "content://media/short.mp4",
                thumbnailUri = "",
                durationSeconds = 20L,
                ownsCopyright = true
            ).isFailure
        )
        assertTrue(repo.startLiveBroadcast(creator.id, "Blocked Live", "Music").isFailure)
        assertTrue(repo.downloadVideoOffline(context, initialVideo, creator.id, VideoResolutionOption.P720).isFailure)
        assertTrue(repo.postComment(initialVideo.id, creator.id, "Blocked comment").isFailure)

        // Owner turns everything back ON -> all actions MUST succeed again
        val onCfg = repo.platformConfig.first().copy(
            shortsEnabled = true,
            liveStreamingEnabled = true,
            downloadsEnabled = true,
            commentsEnabled = true,
            guestWatchingEnabled = true
        )
        repo.ownerUpdatePlatformConfig(owner.id, onCfg).getOrThrow()
        repo.ownerToggleMfsProvider(owner.id, "mfs_nagad", true).getOrThrow()
        repo.ownerToggleBankProvider(owner.id, "bank_brac", true).getOrThrow()

        assertTrue(
            repo.uploadVideo(
                ownerUserId = creator.id,
                title = "Allowed Short",
                description = "Works again",
                contentType = ContentType.SHORT,
                category = "Music",
                tags = "short",
                mediaUri = "content://media/short2.mp4",
                thumbnailUri = "",
                durationSeconds = 20L,
                ownsCopyright = true
            ).isSuccess
        )
        assertTrue(repo.startLiveBroadcast(creator.id, "Live Back ON", "Music").isSuccess)
        assertTrue(repo.downloadVideoOffline(context, initialVideo, creator.id, VideoResolutionOption.P720).isSuccess)
        assertTrue(repo.postComment(initialVideo.id, creator.id, "Comment works").isSuccess)
        val restoredCfg = repo.platformConfig.first()
        assertTrue(BangladeshPaymentCatalog.isMfsEnabled("mfs_nagad", restoredCfg.enabledMfsCsv))
        assertTrue(BangladeshPaymentCatalog.isBankEnabled("bank_brac", restoredCfg.enabledBanksCsv))
    }

    @Test
    fun signin_no_auto_channel_minimal_creation_and_pencil_verification_update() = runTest {
        // 1. Signing in with Google or Mobile Password MUST NOT create a channel automatically
        val googleUser = repo.signInWithGoogleProfile("Karim", "karim.new@gmail.com").getOrThrow()
        assertNull(repo.observeChannelByOwner(googleUser.id).first())

        val mobileUser = repo.registerWithMobilePassword(
            fullName = "Sadia Begum",
            phoneNumber = "+8801712345678",
            password = "pass1234",
            confirmPassword = "pass1234"
        ).getOrThrow()
        assertNull(repo.observeChannelByOwner(mobileUser.id).first())

        // 2. First-time channel creation only needs Name, Mobile Number, and Gmail
        val minimalChannel = repo.createChannel(
            ownerUserId = googleUser.id,
            name = "Karim Bangla",
            phone = "+8801812345678",
            email = "karim.new@gmail.com"
        ).getOrThrow()
        assertEquals("Karim Bangla", minimalChannel.name)
        assertEquals(ChannelVerificationStatus.NOT_SUBMITTED, minimalChannel.verificationStatus)

        // 3. Tapping the Pencil icon opens verification & allows editing Channel Name + full details
        val verification = repo.submitChannelVerification(
            channelId = minimalChannel.id,
            ownerUserId = googleUser.id,
            channelName = "Karim Official TV",
            ownerFullName = "Md. Karim Uddin",
            nidCardNumber = "1994123456789",
            nidFrontImageUri = "content://nid/front.jpg",
            nidBackImageUri = "content://nid/back.jpg",
            selfieImageUri = "content://nid/selfie.jpg",
            countryName = "Bangladesh",
            divisionCity = "Dhaka",
            thanaPostVillage = "Mirpur, Mirpur-10, Kazipara",
            fullBiodata = "Content creator",
            phone = "+8801912345678",
            email = "karim.official@gmail.com",
            category = "News",
            description = "Official Bengali news & creator updates"
        ).getOrThrow()

        assertEquals(ChannelVerificationStatus.PENDING, verification.status)
        val updatedChannel = repo.observeChannelByOwner(googleUser.id).first()!!
        assertEquals("Karim Official TV", updatedChannel.name)
        assertEquals("+8801912345678", updatedChannel.phone)
        assertEquals("karim.official@gmail.com", updatedChannel.email)
        assertEquals("News", updatedChannel.category)
        assertEquals("Official Bengali news & creator updates", updatedChannel.description)
        assertEquals(ChannelVerificationStatus.PENDING, updatedChannel.verificationStatus)
    }

    @Test
    fun app_management_tracks_signed_in_users_channels_and_operating_devices() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val user1 = repo.signInWithGoogleProfile("Tariqul", "tariqul@gmail.com").getOrThrow()
        val user2 = repo.signInWithGoogleProfile("Mitu", "mitu@gmail.com").getOrThrow()

        repo.createChannel(
            ownerUserId = user1.id,
            name = "Tariqul Studio",
            phone = "+8801711112222",
            email = "tariqul@gmail.com"
        ).getOrThrow()

        // Register 2 distinct devices
        repo.registerOrHeartbeatDevice(
            deviceId = "dev_phone_1",
            deviceName = "Samsung Galaxy A54",
            osVersion = "Android 14",
            actingUserId = user1.id
        )
        repo.registerOrHeartbeatDevice(
            deviceId = "dev_tablet_2",
            deviceName = "Xiaomi Pad 6",
            osVersion = "Android 14",
            actingUserId = user2.id
        )
        // Re-heartbeat existing device with updated user should NOT create a duplicate
        repo.registerOrHeartbeatDevice(
            deviceId = "dev_phone_1",
            deviceName = "Samsung Galaxy A54",
            osVersion = "Android 14",
            actingUserId = user2.id
        )

        val stats = repo.platformStats.first()
        val devices = repo.allDevices.first()

        assertEquals(3, stats.totalUsers) // owner + user1 + user2
        assertEquals(1, stats.totalChannels)
        assertEquals(2, devices.size)
        assertEquals(2, stats.activeDevices)

        // Regular user cannot toggle device status; only Owner can
        assertTrue(repo.ownerSetDeviceActive(user1.id, "dev_tablet_2", false).isFailure)
        assertTrue(repo.ownerSetDeviceActive(owner.id, "dev_tablet_2", false).isSuccess)

        val statsAfterDeactivate = repo.platformStats.first()
        assertEquals(1, statsAfterDeactivate.activeDevices)
    }

    @Test
    fun owner_chatgpt_ai_system_enforces_security_permissions_commands_and_reports() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val admin = repo.signInAsDemoAdmin()
        val creatorUser = repo.signInWithGoogleProfile("Nadia", "nadia@gmail.com").getOrThrow()
        repo.createChannel(creatorUser.id, "Nadia Vlog", "+8801711223344", "nadia@gmail.com").getOrThrow()

        // 1. Standard Admin & regular users CANNOT access Owner AI API Key or AI commands
        assertTrue(repo.ownerSaveOpenAiApiKey(admin.id, "sk-test-1234567890abcd").isFailure)
        assertTrue(repo.ownerSaveOpenAiApiKey(creatorUser.id, "sk-test-1234567890abcd").isFailure)
        assertTrue(repo.ownerSendAiCommand(admin.id, "চ্যানেল ভেরিফিকেশন চালু করো").isFailure)

        // 2. Owner saves API Key securely -> exposed only as masked string
        val keyStatus = repo.ownerSaveOpenAiApiKey(owner.id, "sk-proj-tubox9876543210wxyz").getOrThrow()
        assertTrue(keyStatus.hasKey)
        assertTrue(keyStatus.maskedKey.contains("••••"))
        assertFalse(keyStatus.maskedKey.contains("9876543210"))

        // 3. Bengali command executes real setting changes when permitted
        repo.ownerSendAiCommand(owner.id, "চ্যানেল ভেরিফিকেশন চালু করো").getOrThrow()
        assertTrue(repo.platformConfig.first().nidVerificationEnabled)

        repo.ownerSendAiCommand(owner.id, "ভিডিওতে অশ্লীলতা থাকলে আপলোড আটকে রাখো").getOrThrow()
        assertTrue(repo.platformConfig.first().autoHoldAbusiveUploads)

        // 4. Upload Security Scanner blocks dangerous malware/virus extension uploads
        val malwareUpload = repo.uploadVideo(
            ownerUserId = creatorUser.id,
            title = "Free Tool",
            description = "Download app",
            contentType = ContentType.LONG,
            category = "Tech",
            tags = "tool",
            mediaUri = "https://example.com/virus_installer.apk",
            thumbnailUri = "",
            durationSeconds = 60L,
            ownsCopyright = true
        )
        assertTrue(malwareUpload.isFailure)

        // 5. Auto-hold holds obscene/abusive uploads from public approval
        val heldVid = repo.uploadVideo(
            ownerUserId = creatorUser.id,
            title = "NSFW 18+ clip",
            description = "অশ্লীল ভিডিও",
            contentType = ContentType.LONG,
            category = "Entertainment",
            tags = "adult",
            mediaUri = "https://example.com/clip.mp4",
            thumbnailUri = "",
            durationSeconds = 90L,
            ownsCopyright = true
        ).getOrThrow()
        assertFalse(heldVid.isApproved)

        // 6. Per-setting permission OFF blocks AI from changing that setting
        repo.ownerUpdateSettingPermission(owner.id, "nidVerificationEnabled", aiAllowed = false, requiresApproval = false).getOrThrow()
        repo.ownerSendAiCommand(owner.id, "চ্যানেল ভেরিফিকেশন বন্ধ করো").getOrThrow()
        assertTrue(repo.platformConfig.first().nidVerificationEnabled) // must stay ON because permission was revoked

        // 7. Critical settings requiring approval enter PENDING_OWNER_APPROVAL until Owner approves
        repo.ownerSendAiCommand(owner.id, "ইন্টারন্যাশনাল পেমেন্ট চালু করো").getOrThrow()
        assertFalse(repo.platformConfig.first().internationalPaymentsEnabled)
        val pendingLog = repo.aiActionLogs.first().first { it.status == "PENDING_OWNER_APPROVAL" }
        repo.ownerApproveAiAction(owner.id, pendingLog.id).getOrThrow()
        assertTrue(repo.platformConfig.first().internationalPaymentsEnabled)

        // 8. Multi-domain AI scans and report summary counters work accurately
        repo.ownerSendAiCommand(owner.id, "সব ভিডিও পরীক্ষা করো").getOrThrow()
        repo.ownerSendAiCommand(owner.id, "অভিযোগগুলো পরীক্ষা করো").getOrThrow()
        repo.ownerSendAiCommand(owner.id, "আজকের সব কার্যক্রমের রিপোর্ট দাও").getOrThrow()

        val summary = repo.aiReportSummary.first()
        assertTrue(summary.totalActionsExecuted >= 4)
        assertTrue(summary.videosScannedCount >= 1)
        assertTrue(summary.settingsChangedCount >= 2)
        assertEquals(0, summary.pendingApprovalsCount)
    }

    @Test
    fun owner_upload_size_limit_and_face_verification_are_strictly_enforced() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val creator = repo.signInWithGoogleProfile("Arif", "arif@gmail.com").getOrThrow()
        val ch = repo.createChannel(creator.id, "Arif Tech", "+8801711001122", "arif@gmail.com").getOrThrow()

        // Even with uploadSecurityScanEnabled = false, maxUploadSizeMb = 500 must reject 600 MB
        repo.ownerUpdatePlatformConfig(
            owner.id,
            repo.platformConfig.first().copy(maxUploadSizeMb = 500, uploadSecurityScanEnabled = false, faceVerificationEnabled = true)
        ).getOrThrow()

        val overLimit = repo.uploadVideo(
            ownerUserId = creator.id,
            title = "Large 600MB Video",
            description = "Exceeds 500MB limit",
            contentType = ContentType.LONG,
            category = "Tech",
            tags = "large",
            mediaUri = "https://example.com/600mb.mp4",
            thumbnailUri = "",
            fileSizeMb = 600.0,
            durationSeconds = 600L,
            ownsCopyright = true
        )
        assertTrue(overLimit.isFailure)

        // Raising limit to 2048 MB allows 1420.5 MB upload
        repo.ownerUpdatePlatformConfig(
            owner.id,
            repo.platformConfig.first().copy(maxUploadSizeMb = 2048)
        ).getOrThrow()
        assertTrue(
            repo.uploadVideo(
                ownerUserId = creator.id,
                title = "Large 1420MB Video",
                description = "Within 2048MB limit",
                contentType = ContentType.LONG,
                category = "Tech",
                tags = "large",
                mediaUri = "https://example.com/1420mb.mp4",
                thumbnailUri = "",
                fileSizeMb = 1420.5,
                durationSeconds = 1200L,
                ownsCopyright = true
            ).isSuccess
        )

        // Face verification ON rejects missing live selfie, succeeds with selfie
        val noSelfie = repo.submitChannelVerification(
            channelId = ch.id,
            ownerUserId = creator.id,
            channelName = "Arif Tech",
            ownerFullName = "Arif Hossain",
            nidCardNumber = "1993112233445",
            nidFrontImageUri = "content://nid/front.jpg",
            nidBackImageUri = "content://nid/back.jpg",
            selfieImageUri = "",
            countryName = "Bangladesh",
            divisionCity = "Dhaka",
            thanaPostVillage = "Dhanmondi"
        )
        assertTrue(noSelfie.isFailure)

        val withSelfie = repo.submitChannelVerification(
            channelId = ch.id,
            ownerUserId = creator.id,
            channelName = "Arif Tech",
            ownerFullName = "Arif Hossain",
            nidCardNumber = "1993112233445",
            nidFrontImageUri = "content://nid/front.jpg",
            nidBackImageUri = "content://nid/back.jpg",
            selfieImageUri = "content://nid/live_selfie.jpg",
            countryName = "Bangladesh",
            divisionCity = "Dhaka",
            thanaPostVillage = "Dhanmondi"
        )
        assertTrue(withSelfie.isSuccess)
    }

    @Test
    fun admin_role_boundaries_risk_alerts_and_custom_ai_settings_work() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val admin = repo.signInAsDemoAdmin()
        val secondAdminUser = repo.signInWithGoogleProfile("Admin Two", "admin2@gmail.com").getOrThrow()
        repo.ownerSetUserAdminRole(owner.id, secondAdminUser.id, true).getOrThrow()

        val u1 = repo.signInWithGoogleProfile("Creator One", "c1@gmail.com").getOrThrow()
        val u2 = repo.signInWithGoogleProfile("Creator Two", "c2@gmail.com").getOrThrow()
        val ch1 = repo.createChannel(u1.id, "Channel One", "+8801711110001", "c1@gmail.com").getOrThrow()
        val ch2 = repo.createChannel(u2.id, "Channel Two", "+8801711110002", "c2@gmail.com").getOrThrow()

        // 1. Admin CANNOT block App Owner or another Admin; unauthenticated caller is rejected
        val blockOwner = repo.adminSetUserBlocked(owner.id, true, actingUserId = admin.id)
        assertTrue(blockOwner.isFailure)
        assertTrue(blockOwner.exceptionOrNull() is SecurityException)

        val blockAdmin = repo.adminSetUserBlocked(secondAdminUser.id, true, actingUserId = admin.id)
        assertTrue(blockAdmin.isFailure)
        assertTrue(blockAdmin.exceptionOrNull() is SecurityException)

        assertTrue(repo.adminSetUserBlocked(u1.id, true, actingUserId = null).isFailure)
        assertTrue(repo.adminSetChannelApproved(ch1.id, false, actingUserId = u1.id).isFailure)

        // 2. Legal & security risks notify the App Owner automatically
        // Malware upload
        repo.uploadVideo(
            ownerUserId = u1.id,
            title = "Trojan Installer",
            description = "Risky",
            contentType = ContentType.LONG,
            category = "Tech",
            tags = "apk",
            mediaUri = "https://example.com/payload.apk",
            thumbnailUri = "",
            durationSeconds = 60L,
            ownsCopyright = true
        )
        // Copyright claim report
        val okVid = repo.uploadVideo(
            ownerUserId = u1.id,
            title = "Original Song",
            description = "Music",
            contentType = ContentType.LONG,
            category = "Music",
            tags = "song",
            mediaUri = "https://example.com/song.mp4",
            thumbnailUri = "",
            durationSeconds = 180L,
            ownsCopyright = true
        ).getOrThrow()
        repo.submitReport(
            targetType = "VIDEO",
            targetId = okVid.id,
            targetTitle = okVid.title,
            reporterUserId = u2.id,
            reason = "Unauthorized re-upload of my copyrighted track",
            isCopyrightClaim = true,
            copyrightProof = "BRUR-CR-2026"
        ).getOrThrow()
        // Duplicate NID fraud across two channels
        repo.submitChannelVerification(
            channelId = ch1.id,
            ownerUserId = u1.id,
            channelName = "Channel One",
            ownerFullName = "Person One",
            nidCardNumber = "1990998877665",
            nidFrontImageUri = "content://f1.jpg",
            countryName = "Bangladesh",
            divisionCity = "Dhaka",
            thanaPostVillage = "Uttara"
        ).getOrThrow()
        repo.submitChannelVerification(
            channelId = ch2.id,
            ownerUserId = u2.id,
            channelName = "Channel Two",
            ownerFullName = "Person Two",
            nidCardNumber = "1990998877665",
            nidFrontImageUri = "content://f2.jpg",
            countryName = "Bangladesh",
            divisionCity = "Sylhet",
            thanaPostVillage = "Zindabazar"
        ).getOrThrow()

        val ownerNotifications = repo.observeUserNotifications(owner.id).first()
        assertTrue(ownerNotifications.any { it.category.contains("Security", ignoreCase = true) })
        assertTrue(ownerNotifications.any { it.category.contains("Copyright", ignoreCase = true) })
        assertTrue(ownerNotifications.any { it.title.contains("Duplicate NID", ignoreCase = true) })

        // 3. Custom AI setting can be toggled directly by Owner and via Bengali AI command
        repo.ownerRegisterCustomSettingForAi(
            actingUserId = owner.id,
            settingKey = "kidsSafetyFilter",
            titleBn = "শিশু সুরক্ষা ফিল্টার",
            titleEn = "Kids Safety Filter",
            descriptionBn = "শিশুদের জন্য নিরাপদ কন্টেন্ট ফিল্টার",
            category = "CUSTOM",
            initialValue = "OFF",
            aiAllowed = true,
            requiresApproval = false
        ).getOrThrow()

        val toggledOn = repo.ownerToggleCustomSettingValue(owner.id, "kidsSafetyFilter", true).getOrThrow()
        assertEquals("ON", toggledOn.currentValueText)

        repo.ownerSendAiCommand(owner.id, "শিশু সুরক্ষা ফিল্টার বন্ধ করো").getOrThrow()
        val afterAiOff = db.tuboxDao().getAiSettingPermission("kidsSafetyFilter")
        assertEquals("OFF", afterAiOff?.currentValueText)
    }

    @Test
    fun ad_promotion_pricing_payment_toggles_verification_and_targeting_enforced() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val advertiser = repo.signInWithGoogleProfile("Desh Electronics", "ads@deshelec.com").getOrThrow()
        val creator = repo.signInWithGoogleProfile("Tech Creator", "creator@tubox.bd").getOrThrow()
        val targetChannel = repo.createChannel(creator.id, "Tech Bangla", "+8801711223300", "creator@tubox.bd").getOrThrow()
        val otherChannel = repo.createChannel(owner.id, "News Global", "+8801711223399", "owner@tubox.bd").getOrThrow()

        // 1. Unauthorized user CANNOT update ad pricing or toggle BD/International payment methods
        val initialCfg = repo.adPlatformConfig.first()
        val unauthPricing = repo.ownerUpdateAdPlatformConfig(advertiser.id, initialCfg.copy(price15SecBdt = 9999.0))
        assertTrue(unauthPricing.isFailure)
        assertTrue(unauthPricing.exceptionOrNull() is SecurityException)

        assertTrue(repo.ownerToggleAdIntlPaymentMethod(advertiser.id, AdInternationalPaymentMethod.PAYPAL, false).isFailure)
        assertTrue(repo.ownerToggleAdBdPaymentMethod(advertiser.id, AdBangladeshPaymentMethod.BKASH, false).isFailure)

        // 2. Owner dynamically updates pricing -> calculation reflects new rates immediately
        val updatedCfg = repo.ownerUpdateAdPlatformConfig(
            owner.id,
            initialCfg.copy(
                price15SecBdt = 1200.0,
                pricePerDailyHourBdt = 150.0,
                pricePerCampaignDayBdt = 250.0,
                countrySurchargesCsv = "BD:200,IN:400,US:900",
                primeHomePackageBdt = 1000.0
            )
        ).getOrThrow()

        val pricing = repo.calculateAdPricing(
            config = updatedCfg,
            durationSeconds = 15,
            dailyHours = 4,
            campaignDays = 5,
            countryCodes = listOf("BD", "US"),
            specialPackage = AdSpecialPackage.PRIME_HOME
        )
        // 1200 + (4 * 150 = 600) + (5 * 250 = 1250) + (200 + 900 = 1100) + 1000 = 5150
        assertEquals(5150.0, pricing.totalBdt, 0.01)

        // 3. Disabling PayPal immediately removes it from enabled list & rejects PAYPAL submission
        repo.ownerToggleAdIntlPaymentMethod(owner.id, AdInternationalPaymentMethod.PAYPAL, false).getOrThrow()
        val afterDisablePaypal = repo.adPlatformConfig.first()
        assertFalse(
            AdInternationalPaymentMethod.parseEnabledCsv(afterDisablePaypal.intlEnabledMethodsCsv)
                .any { it == AdInternationalPaymentMethod.PAYPAL }
        )
        val blockedPaypal = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Desh Electronics",
            contactPersonName = "Kamrul Islam",
            phoneNumber = "+8801712345678",
            email = "ads@deshelec.com",
            adVideoUri = "https://cdn.example.com/ad_promo.mp4",
            adVideoTitle = "Smart TV Promo",
            durationSeconds = 15,
            dailyDisplayHours = 4,
            campaignDays = 5,
            placementMode = AdPlacementMode.SPECIFIC_CHANNEL,
            targetChannelId = targetChannel.id,
            targetChannelName = targetChannel.name,
            targetCountries = listOf("BD", "US"),
            specialPackage = AdSpecialPackage.PRIME_HOME,
            paymentRegion = AdPaymentRegion.INTERNATIONAL,
            paymentMethodCode = AdInternationalPaymentMethod.PAYPAL.code,
            paymentTransactionRef = "PP-TXN-889900"
        )
        assertTrue(blockedPaypal.isFailure)

        // 4. Disabling ALL international methods blocks all international ad submissions
        AdInternationalPaymentMethod.entries.forEach { method ->
            repo.ownerToggleAdIntlPaymentMethod(owner.id, method, false).getOrThrow()
        }
        assertTrue(AdInternationalPaymentMethod.parseEnabledCsv(repo.adPlatformConfig.first().intlEnabledMethodsCsv).isEmpty())
        val blockedAllIntl = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Desh Electronics",
            contactPersonName = "Kamrul Islam",
            phoneNumber = "+8801712345678",
            email = "ads@deshelec.com",
            adVideoUri = "https://cdn.example.com/ad_promo.mp4",
            adVideoTitle = "Smart TV Promo",
            durationSeconds = 15,
            dailyDisplayHours = 4,
            campaignDays = 5,
            placementMode = AdPlacementMode.SPECIFIC_CHANNEL,
            targetChannelId = targetChannel.id,
            targetChannelName = targetChannel.name,
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.INTERNATIONAL,
            paymentMethodCode = AdInternationalPaymentMethod.VISA.code,
            paymentTransactionRef = "VISA-TXN-112233"
        )
        assertTrue(blockedAllIntl.isFailure)

        // 5. Re-enable VISA -> valid submission succeeds in PAYMENT_VERIFYING state (never APPROVED/RUNNING)
        repo.ownerToggleAdIntlPaymentMethod(owner.id, AdInternationalPaymentMethod.VISA, true).getOrThrow()
        val campaign = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Desh Electronics",
            contactPersonName = "Kamrul Islam",
            phoneNumber = "+8801712345678",
            email = "ads@deshelec.com",
            adVideoUri = "https://cdn.example.com/ad_promo.mp4",
            adVideoTitle = "Smart TV Promo",
            durationSeconds = 15,
            dailyDisplayHours = 4,
            campaignDays = 5,
            placementMode = AdPlacementMode.SPECIFIC_CHANNEL,
            targetChannelId = targetChannel.id,
            targetChannelName = targetChannel.name,
            targetCountries = listOf("BD", "US"),
            specialPackage = AdSpecialPackage.PRIME_HOME,
            paymentRegion = AdPaymentRegion.INTERNATIONAL,
            paymentMethodCode = AdInternationalPaymentMethod.VISA.code,
            paymentTransactionRef = "VISA998877"
        ).getOrThrow()
        assertEquals(AdCampaignStatus.PAYMENT_VERIFYING, campaign.status)
        assertFalse(campaign.videoReviewedByOwner)
        assertFalse(campaign.paymentVerified)

        // 6. Strict launch gate: CANNOT approve or run before BOTH video & payment are verified
        assertTrue(repo.ownerUpdateAdCampaignStatus(owner.id, campaign.id, AdCampaignStatus.APPROVED).isFailure)
        assertTrue(repo.ownerUpdateAdCampaignStatus(owner.id, campaign.id, AdCampaignStatus.RUNNING).isFailure)

        // Verify video -> still cannot run because payment isn't verified yet
        repo.ownerVerifyAdVideo(owner.id, campaign.id, approved = true, note = "Video quality approved").getOrThrow()
        assertTrue(repo.ownerUpdateAdCampaignStatus(owner.id, campaign.id, AdCampaignStatus.RUNNING).isFailure)

        // Gateway server check rejects INVALID/FAIL ref, and confirms valid ref
        val badCampaign = repo.submitAdCampaign(
            applicantUserId = advertiser.id,
            companyName = "Bad Txn Corp",
            contactPersonName = "Test",
            phoneNumber = "+8801711000011",
            email = "bad@corp.com",
            adVideoUri = "https://cdn.example.com/bad.mp4",
            adVideoTitle = "Bad Txn Ad",
            durationSeconds = 15,
            dailyDisplayHours = 2,
            campaignDays = 1,
            placementMode = AdPlacementMode.OWNER_RECOMMENDED,
            targetChannelId = "",
            targetChannelName = "",
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.INTERNATIONAL,
            paymentMethodCode = AdInternationalPaymentMethod.VISA.code,
            paymentTransactionRef = "INVALID_999"
        ).getOrThrow()
        val failedGateway = repo.ownerVerifyAdPayment(owner.id, badCampaign.id, useGatewayServerCheck = true, verified = true, note = "").getOrThrow()
        assertFalse(failedGateway.paymentVerified)
        assertEquals(AdCampaignStatus.NEEDS_REVISION, failedGateway.status)

        val verifiedPayment = repo.ownerVerifyAdPayment(
            actingUserId = owner.id,
            campaignId = campaign.id,
            useGatewayServerCheck = true,
            verified = true,
            note = "Verified via Visa server"
        ).getOrThrow()
        assertTrue(verifiedPayment.paymentVerified)
        assertEquals("GATEWAY_SERVER_VERIFIED", verifiedPayment.paymentVerificationMethod)

        // 7. Launch campaign -> sets runtime timestamps, serves to matching country & channel, tracks impressions
        val running = repo.ownerUpdateAdCampaignStatus(
            actingUserId = owner.id,
            campaignId = campaign.id,
            newStatus = AdCampaignStatus.RUNNING,
            assignedChannelId = targetChannel.id,
            assignedPlacementNote = "Tech Bangla Pre-roll",
            adminNote = "Launched!"
        ).getOrThrow()
        assertEquals(AdCampaignStatus.RUNNING, running.status)
        assertNotNull(running.startDateMs)
        assertNotNull(running.endDateMs)

        val allAds = repo.allAdCampaigns.first()
        assertEquals(running.id, repo.adEngine.findMatchingRunningAd(allAds, targetChannel.id, targetChannel.name, "BD")?.id)
        assertNull(repo.adEngine.findMatchingRunningAd(allAds, otherChannel.id, otherChannel.name, "BD"))
        assertNull(repo.adEngine.findMatchingRunningAd(allAds, targetChannel.id, targetChannel.name, "SA"))

        repo.recordAdCampaignImpression(running.id)
        val afterImp = db.tuboxDao().getAdCampaignById(running.id)
        assertEquals(1L, afterImp?.impressionsServed)
    }

    @Test
    fun owner_ai_assistant_gateway_approvals_pause_edit_cancel_and_recovery_work() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val admin = repo.signInAsDemoAdmin()
        val creator = repo.signInWithGoogleProfile("Creator Joy", "joy@tubox.bd").getOrThrow()

        // 1. Gateway uses labeled Sample/Placeholder implementation requiring Firebase for live Gemini
        assertTrue(repo.aiAssistantGateway.requiresFirebaseNoticeBn.contains("Firebase", ignoreCase = true))

        // 2. Strict Owner-only access enforcement (creator & Admin rejected)
        val creatorSubmit = repo.submitOwnerAiAssistantInstruction(creator.id, "বিকাশ পেমেন্ট চালু করো")
        assertTrue(creatorSubmit.isFailure)
        assertTrue(creatorSubmit.exceptionOrNull() is SecurityException)

        val adminSubmit = repo.submitOwnerAiAssistantInstruction(admin.id, "সব আন্তর্জাতিক পেমেন্ট বন্ধ করো")
        assertTrue(adminSubmit.isFailure)
        assertTrue(adminSubmit.exceptionOrNull() is SecurityException)

        // 3. Clarification gate when command is incomplete (AI never guesses)
        val initialAdCfg = repo.adPlatformConfig.first()
        val ambiguous = repo.submitOwnerAiAssistantInstruction(owner.id, "বিজ্ঞাপনের মূল্য পরিবর্তন করো").getOrThrow()
        assertEquals("NEEDS_CLARIFICATION", ambiguous.status)
        assertTrue(ambiguous.isSamplePlaceholderResponse)
        assertEquals(initialAdCfg.price15SecBdt, repo.adPlatformConfig.first().price15SecBdt, 0.01)

        // Edit ambiguous instruction into a valid pricing instruction -> transitions to PENDING_OWNER_APPROVAL -> Approve
        val edited = repo.editOwnerAiAssistantInstruction(
            owner.id,
            ambiguous.id,
            "১৫ সেকেন্ডের বিজ্ঞাপনের মূল্য ৭৫০ টাকা করো"
        ).getOrThrow()
        assertEquals("PENDING_OWNER_APPROVAL", edited.status)
        assertEquals(initialAdCfg.price15SecBdt, repo.adPlatformConfig.first().price15SecBdt, 0.01)

        val approvedPrice = repo.approveOwnerAiAssistantInstruction(owner.id, edited.id).getOrThrow()
        assertEquals("COMPLETED", approvedPrice.status)
        assertEquals(750.0, repo.adPlatformConfig.first().price15SecBdt, 0.01)

        // 4. Read-only list command executes immediately
        val submittedAd = repo.submitAdCampaign(
            applicantUserId = creator.id,
            companyName = "Padma Foods",
            contactPersonName = "Rafiq Ahmed",
            phoneNumber = "+8801712349988",
            email = "ads@padmafoods.com",
            adVideoUri = "https://cdn.example.com/padma_ad.mp4",
            adVideoTitle = "Padma Oil Promo",
            durationSeconds = 15,
            dailyDisplayHours = 2,
            campaignDays = 3,
            placementMode = AdPlacementMode.OWNER_RECOMMENDED,
            targetChannelId = "",
            targetChannelName = "",
            targetCountries = listOf("BD"),
            specialPackage = AdSpecialPackage.NONE,
            paymentRegion = AdPaymentRegion.BANGLADESH,
            paymentMethodCode = AdBangladeshPaymentMethod.BKASH.code,
            paymentTransactionRef = "BKASH778899"
        ).getOrThrow()

        val listAdsCmd = repo.submitOwnerAiAssistantInstruction(owner.id, "নতুন বিজ্ঞাপনের আবেদনগুলো দেখাও").getOrThrow()
        assertEquals("COMPLETED", listAdsCmd.status)
        assertTrue(listAdsCmd.executionReport.contains("Padma Foods"))

        // 5. Ad approval pre-check: blocks unverified ad before queuing, allows once video & payment verified
        val unverifiedApprove = repo.submitOwnerAiAssistantInstruction(
            owner.id,
            "এই বিজ্ঞাপনটি অনুমোদন করো ${submittedAd.id}"
        ).getOrThrow()
        assertEquals("NEEDS_CLARIFICATION", unverifiedApprove.status)
        assertEquals(AdCampaignStatus.PAYMENT_VERIFYING, db.tuboxDao().getAdCampaignById(submittedAd.id)?.status)

        repo.ownerVerifyAdVideo(owner.id, submittedAd.id, approved = true, note = "Reviewed clean").getOrThrow()
        repo.ownerVerifyAdPayment(owner.id, submittedAd.id, useGatewayServerCheck = false, verified = true, note = "Paid via bKash").getOrThrow()

        val readyToApprove = repo.submitOwnerAiAssistantInstruction(
            owner.id,
            "এই বিজ্ঞাপনটি অনুমোদন করো ${submittedAd.id}"
        ).getOrThrow()
        assertEquals("PENDING_OWNER_APPROVAL", readyToApprove.status)
        repo.approveOwnerAiAssistantInstruction(owner.id, readyToApprove.id).getOrThrow()
        assertEquals(AdCampaignStatus.APPROVED, db.tuboxDao().getAdCampaignById(submittedAd.id)?.status)

        // 6. Payment approval gate & standing rule recovery: "সব আন্তর্জাতিক পেমেন্ট বন্ধ করো"
        repo.ownerUpdatePlatformConfig(
            owner.id,
            repo.platformConfig.first().copy(internationalPaymentsEnabled = true)
        ).getOrThrow()
        assertTrue(AdInternationalPaymentMethod.parseEnabledCsv(repo.adPlatformConfig.first().intlEnabledMethodsCsv).isNotEmpty())
        val intlOffStanding = repo.submitOwnerAiAssistantInstruction(
            owner.id,
            "সব আন্তর্জাতিক পেমেন্ট বন্ধ করো",
            isStandingRule = true
        ).getOrThrow()
        assertEquals("PENDING_OWNER_APPROVAL", intlOffStanding.status)
        // Must still be active until Owner approves
        assertTrue(repo.platformConfig.first().internationalPaymentsEnabled)
        assertTrue(AdInternationalPaymentMethod.parseEnabledCsv(repo.adPlatformConfig.first().intlEnabledMethodsCsv).isNotEmpty())

        val activatedStanding = repo.approveOwnerAiAssistantInstruction(owner.id, intlOffStanding.id).getOrThrow()
        assertEquals("ACTIVE_STANDING", activatedStanding.status)
        assertEquals("", repo.adPlatformConfig.first().intlEnabledMethodsCsv)
        assertFalse(repo.platformConfig.first().internationalPaymentsEnabled)

        // 7. bKash toggle via AI Assistant + Pause / Resume / Cancel / Recovery
        repo.ownerToggleAdBdPaymentMethod(owner.id, AdBangladeshPaymentMethod.BKASH, false).getOrThrow()
        val bkashEnable = repo.submitOwnerAiAssistantInstruction(owner.id, "বিকাশ পেমেন্ট চালু করো").getOrThrow()
        assertEquals("PENDING_OWNER_APPROVAL", bkashEnable.status)

        val pausedBkash = repo.pauseOwnerAiAssistantInstruction(owner.id, bkashEnable.id).getOrThrow()
        assertEquals("PAUSED", pausedBkash.status)

        // Non-owner cannot recover or cancel
        assertTrue(repo.recoverIncompleteOwnerAiInstructions(admin.id).isFailure)
        assertTrue(repo.cancelOwnerAiAssistantInstruction(creator.id, bkashEnable.id).isFailure)

        // Recovery re-hydrates ACTIVE_STANDING rules, never touches PAUSED items
        val recoveredCount = repo.recoverIncompleteOwnerAiInstructions(owner.id).getOrThrow()
        assertEquals(1, recoveredCount)
        val standingAfterRecover = db.tuboxDao().getOwnerAiInstructionById(intlOffStanding.id)
        assertTrue(standingAfterRecover?.recoveredFromRestart == true)
        val bdCodesAfterRecover = repo.adPlatformConfig.first().bdEnabledMethodsCsv
            .split(",").map { it.trim().uppercase() }.toSet()
        assertFalse(AdBangladeshPaymentMethod.BKASH.code in bdCodesAfterRecover)

        // Resume -> Approve -> bKash becomes enabled
        val resumedBkash = repo.resumeOwnerAiAssistantInstruction(owner.id, bkashEnable.id).getOrThrow()
        assertEquals("PENDING_OWNER_APPROVAL", resumedBkash.status)
        repo.approveOwnerAiAssistantInstruction(owner.id, resumedBkash.id).getOrThrow()
        val bdCodesAfterApprove = repo.adPlatformConfig.first().bdEnabledMethodsCsv
            .split(",").map { it.trim().uppercase() }.toSet()
        assertTrue(AdBangladeshPaymentMethod.BKASH.code in bdCodesAfterApprove)

        // Cancel blocks subsequent approval
        val nagadOff = repo.submitOwnerAiAssistantInstruction(owner.id, "নগদ পেমেন্ট বন্ধ করো").getOrThrow()
        val cancelled = repo.cancelOwnerAiAssistantInstruction(owner.id, nagadOff.id).getOrThrow()
        assertEquals("CANCELLED", cancelled.status)
        assertTrue(repo.approveOwnerAiAssistantInstruction(owner.id, nagadOff.id).isFailure)

        // 8. Global AI Master Pause holds newly submitted instructions as PAUSED
        val aiCfg = repo.aiConfig.first()
        repo.ownerUpdateAiConfig(owner.id, aiCfg.copy(aiAssistantActive = false)).getOrThrow()
        val heldWhenPaused = repo.submitOwnerAiAssistantInstruction(owner.id, "নতুন বিজ্ঞাপনের আবেদনগুলো দেখাও").getOrThrow()
        assertEquals("PAUSED", heldWhenPaused.status)
    }

    @Test
    fun tubox_studio_dashboard_settings_and_owner_controls_work() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525").getOrThrow()
        val admin = repo.signInAsDemoAdmin()
        val creatorA = repo.signInWithGoogleProfile("Studio Creator A", "creatora@tubox.bd").getOrThrow()
        val creatorB = repo.signInWithGoogleProfile("Studio Creator B", "creatorb@tubox.bd").getOrThrow()
        val viewer = repo.signInWithGoogleProfile("Regular Viewer", "viewer@tubox.bd").getOrThrow()

        val channelA = repo.createChannel(creatorA.id, "Bangla Studio A", "+8801711111101", "creatora@tubox.bd").getOrThrow()
        val channelB = repo.createChannel(creatorB.id, "Global Studio B", "+8801711111102", "creatorb@tubox.bd").getOrThrow()

        // 1. Seed real video watch metrics + comments on Channel A -> Dashboard Snapshot must reflect real DB values
        val vid1 = repo.uploadVideo(
            ownerUserId = creatorA.id,
            title = "Earlier Popular Video",
            description = "High rank",
            contentType = ContentType.LONG,
            category = "Tech",
            tags = "tech",
            mediaUri = "https://example.com/v1.mp4",
            thumbnailUri = "",
            durationSeconds = 200L,
            ownsCopyright = true
        ).getOrThrow()
        repeat(5) {
            repo.recordVideoViewStart(vid1.id)
            repo.recordWatchSession(vid1.id, viewer.id, 150L, true)
        }

        Thread.sleep(10) // Ensure strictly newer timestamp for latest video
        val latestVid = repo.uploadVideo(
            ownerUserId = creatorA.id,
            title = "Latest Studio Documentary",
            description = "Latest published",
            contentType = ContentType.LONG,
            category = "Tech",
            tags = "studio",
            mediaUri = "https://example.com/v2.mp4",
            thumbnailUri = "",
            durationSeconds = 100L,
            ownsCopyright = true
        ).getOrThrow()
        repo.recordVideoViewStart(latestVid.id)
        repo.recordWatchSession(latestVid.id, viewer.id, 50L, false)
        repo.toggleLike(latestVid.id, viewer.id)
        repo.postComment(latestVid.id, viewer.id, "Great Studio content!")

        val snap = repo.computeStudioDashboardSnapshot(channelA.id)
        assertTrue(snap.viewsLast28Days >= 6L)
        assertTrue(snap.watchTimeHoursLast28Days > 0.0)
        assertEquals(latestVid.id, snap.latestVideoId)
        assertEquals("Latest Studio Documentary", snap.latestVideoTitle)
        assertEquals(1L, snap.latestVideoViews)
        assertEquals(1L, snap.latestVideoLikes)
        assertEquals(1, snap.latestVideoComments)
        assertEquals(2, snap.latestVideoRankInChannel)
        assertEquals(2, snap.latestVideoTotalInChannel)
        assertEquals(50.0, snap.latestVideoAvgPercentageViewed, 0.5)

        // 2. Channel Owner updates all 9 Studio Channel Settings successfully while enabled
        repo.studioUpdateAudience(creatorA.id, channelA.id, AudienceType.MADE_FOR_KIDS).getOrThrow()
        repo.studioUpdateCountryOfResidence(creatorA.id, channelA.id, "Saudi Arabia").getOrThrow()
        repo.studioAddPermissionMember(creatorA.id, channelA.id, "editor@bangla.bd", "Editor").getOrThrow()
        repo.studioAddPermissionMember(creatorA.id, channelA.id, "manager@bangla.bd", "Manager").getOrThrow()
        repo.studioRemovePermissionMember(creatorA.id, channelA.id, "editor@bangla.bd").getOrThrow()
        repo.studioUpdateClipsEnabled(creatorA.id, channelA.id, false).getOrThrow()
        repo.studioUpdateCensorAutoCaptions(creatorA.id, channelA.id, false).getOrThrow()
        repo.studioUpdateContentControls(creatorA.id, channelA.id, CommentPolicy.HOLD_FOR_REVIEW, true, true).getOrThrow()
        repo.studioUpdateCurrency(creatorA.id, channelA.id, "USD").getOrThrow()
        repo.studioUpdateBrandPartnerAccess(creatorA.id, channelA.id, true, "deals@banglastudio.bd").getOrThrow()
        repo.studioUpdateAppearanceMode(creatorA.id, channelA.id, "DARK").getOrThrow()

        val savedSettings = repo.getOrBuildChannelStudioSettings(channelA.id)
        assertEquals(AudienceType.MADE_FOR_KIDS, savedSettings.defaultAudience)
        assertEquals("Saudi Arabia", savedSettings.countryOfResidence)
        assertFalse(savedSettings.clipsEnabled)
        assertFalse(savedSettings.censorAutoCaptionsEnabled)
        assertEquals(CommentPolicy.HOLD_FOR_REVIEW, savedSettings.defaultCommentPolicy)
        assertTrue(savedSettings.aiGeneratedDisclosureDefault)
        assertTrue(savedSettings.paidPromotionDefault)
        assertEquals("USD", savedSettings.currencyCode)
        assertTrue(savedSettings.brandPartnerAccessEnabled)
        assertEquals("deals@banglastudio.bd", savedSettings.brandPartnerContactEmail)
        assertEquals("DARK", savedSettings.appearanceMode)
        val teamMembers = StudioPermissionMember.parseList(savedSettings.permissionsCsv)
        assertEquals(1, teamMembers.size)
        assertEquals("manager@bangla.bd", teamMembers.first().email)

        // 3. Strict Owner-only authorization for Studio Controls (Creator & Admin rejected)
        val unauthMaster = repo.ownerSetCompleteStudioEnabled(creatorA.id, false)
        assertTrue(unauthMaster.isFailure)
        assertTrue(unauthMaster.exceptionOrNull() is SecurityException)

        val adminGlobal = repo.ownerSetGlobalStudioFeature(admin.id, StudioFeatureKey.EARN, false)
        assertTrue(adminGlobal.isFailure)
        assertTrue(adminGlobal.exceptionOrNull() is SecurityException)

        val adminChannel = repo.ownerSetChannelStudioFeatureOverride(admin.id, channelA.id, StudioFeatureKey.CURRENCY, false)
        assertTrue(adminChannel.isFailure)
        assertTrue(adminChannel.exceptionOrNull() is SecurityException)

        // 4. ক. Global Feature Control: Disable CURRENCY & COMMUNITY globally -> affects ALL channels & blocks DB writes
        repo.ownerSetGlobalStudioFeature(owner.id, StudioFeatureKey.CURRENCY, false).getOrThrow()
        repo.ownerSetGlobalStudioFeature(owner.id, StudioFeatureKey.COMMUNITY, false).getOrThrow()

        val accessAGlobalOff = repo.resolveChannelStudioAccess(channelA.id)
        val accessBGlobalOff = repo.resolveChannelStudioAccess(channelB.id)
        assertFalse(accessAGlobalOff.isEnabled(StudioFeatureKey.CURRENCY))
        assertFalse(accessBGlobalOff.isEnabled(StudioFeatureKey.CURRENCY))
        assertTrue(accessAGlobalOff.isEnabled(StudioFeatureKey.DASHBOARD))
        assertTrue(accessAGlobalOff.isEnabled(StudioFeatureKey.ANALYTICS))

        // Channel owners cannot update CURRENCY or create Community posts while Global OFF
        assertTrue(repo.studioUpdateCurrency(creatorA.id, channelA.id, "EUR").isFailure)
        assertTrue(repo.studioUpdateCurrency(creatorB.id, channelB.id, "EUR").isFailure)
        assertTrue(repo.studioCreateCommunityPost(creatorA.id, channelA.id, "Should fail").isFailure)

        // Even if per-channel override tries to force CURRENCY = true, Global OFF wins cleanly!
        repo.ownerSetChannelStudioFeatureOverride(owner.id, channelA.id, StudioFeatureKey.CURRENCY, true).getOrThrow()
        assertFalse(repo.resolveChannelStudioAccess(channelA.id).isEnabled(StudioFeatureKey.CURRENCY))

        // 5. খ. Individual Channel Control: Disable ANALYTICS & APPEARANCE only for Channel A -> Channel B stays unaffected
        repo.ownerSetGlobalStudioFeature(owner.id, StudioFeatureKey.CURRENCY, true).getOrThrow()
        repo.ownerSetChannelStudioFeatureOverride(owner.id, channelA.id, StudioFeatureKey.ANALYTICS, false).getOrThrow()
        repo.ownerSetChannelStudioFeatureOverride(owner.id, channelA.id, StudioFeatureKey.APPEARANCE, false).getOrThrow()

        val accessAChOff = repo.resolveChannelStudioAccess(channelA.id)
        val accessBStillOn = repo.resolveChannelStudioAccess(channelB.id)
        assertFalse(accessAChOff.isEnabled(StudioFeatureKey.ANALYTICS))
        assertFalse(accessAChOff.isEnabled(StudioFeatureKey.APPEARANCE))
        assertTrue(accessBStillOn.isEnabled(StudioFeatureKey.ANALYTICS))
        assertTrue(accessBStillOn.isEnabled(StudioFeatureKey.APPEARANCE))

        assertTrue(repo.studioUpdateAppearanceMode(creatorA.id, channelA.id, "LIGHT").isFailure)
        assertTrue(repo.studioUpdateAppearanceMode(creatorB.id, channelB.id, "LIGHT").isSuccess)

        // 6. গ. Complete Studio Control (Master OFF): Disables ALL of Studio for ALL channels without erasing existing data
        repo.ownerSetCompleteStudioEnabled(owner.id, false).getOrThrow()
        val masterOffA = repo.resolveChannelStudioAccess(channelA.id)
        val masterOffB = repo.resolveChannelStudioAccess(channelB.id)
        assertFalse(masterOffA.masterStudioEnabled)
        assertFalse(masterOffA.channelStudioEnabled)
        assertFalse(masterOffB.channelStudioEnabled)
        StudioFeatureKey.entries.forEach { feature ->
            assertFalse(masterOffA.isEnabled(feature))
            assertFalse(masterOffB.isEnabled(feature))
        }
        assertTrue(repo.studioUpdateAudience(creatorA.id, channelA.id, AudienceType.GENERAL).isFailure)
        assertTrue(repo.studioUpdateClipsEnabled(creatorB.id, channelB.id, false).isFailure)

        // Verify ALL existing channel videos, subscribers, comments, and settings stayed preserved in Room DB!
        assertEquals(2, db.tuboxDao().getChannelVideosSync(channelA.id).size)
        assertEquals("USD", repo.getOrBuildChannelStudioSettings(channelA.id).currencyCode)

        // Turn Complete Studio back ON -> all preserved data & prior Channel A settings intact and active again
        repo.ownerSetCompleteStudioEnabled(owner.id, true).getOrThrow()
        repo.ownerSetChannelStudioFeatureOverride(owner.id, channelA.id, StudioFeatureKey.ANALYTICS, null).getOrThrow()
        val restoredA = repo.resolveChannelStudioAccess(channelA.id)
        assertTrue(restoredA.masterStudioEnabled)
        assertTrue(restoredA.isEnabled(StudioFeatureKey.ANALYTICS))
        assertEquals(100.0 * 0.5, repo.computeStudioDashboardSnapshot(channelA.id).latestVideoAvgPercentageViewed, 0.5)
    }
}


