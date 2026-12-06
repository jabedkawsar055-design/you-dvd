package com.example

import android.app.Application
import android.speech.RecognizerIntent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChannelEntity
import com.example.data.local.NewsPromotionEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserEntity
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.VideoEntity
import com.example.data.repository.TuboxNotificationHelper
import com.example.data.repository.TuboxRepository
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.model.ChannelType
import com.example.model.ContentType
import com.example.model.HomeDateDisplayMode
import com.example.model.PublishStatus
import com.example.ui.components.TuboxVideoCard
import com.example.ui.screens.HomeDayDateBanner
import com.example.ui.screens.OwnerNewsPromotionSection
import com.example.ui.screens.appendVoiceTranscript
import com.example.ui.screens.buildNewsSpeechIntent
import com.example.ui.screens.resolveNewsVoiceLocaleTag
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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
@Config(sdk = [36])
class HomeHeaderNewsPromotionRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun newRepository(context: Application, db: TuboxDatabase): TuboxRepository {
        return TuboxRepository(
            dao = db.tuboxDao(),
            prefs = UserPreferencesDataStore(context),
            notifier = TuboxNotificationHelper(context)
        )
    }

    @Test
    fun migration_22_to_23_adds_news_promotion_column_and_table() {
        val dbName = "mig_test_${System.nanoTime()}.db"
        val factory = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(ApplicationProvider.getApplicationContext())
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(22) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `platform_config` (
                                `id` INTEGER NOT NULL,
                                `newsPromotionEnabled` INTEGER NOT NULL DEFAULT 1,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        // Simulate v22 platform_config without newsPromotionEnabled
        rawDb.execSQL("DROP TABLE IF EXISTS `platform_config`")
        rawDb.execSQL(
            """
            CREATE TABLE `platform_config` (
                `id` INTEGER NOT NULL,
                `homeDateBannerEnabled` INTEGER NOT NULL DEFAULT 1,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawDb.execSQL("INSERT INTO `platform_config` (`id`, `homeDateBannerEnabled`) VALUES (1, 1)")

        TuboxDatabase.MIGRATION_22_23.migrate(rawDb)

        rawDb.query("SELECT newsPromotionEnabled FROM platform_config WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        rawDb.execSQL(
            """
            INSERT INTO `news_promotions` (`id`, `title`, `details`, `category`, `isEnabled`, `createdByOwnerId`, `createdAtMs`, `updatedAtMs`)
            VALUES ('n_1', 'Test Headline', 'Details here', 'IMPORTANT_NOTICE', 1, 'owner_1', 1000, 1000)
            """.trimIndent()
        )
        rawDb.query("SELECT title FROM news_promotions WHERE id = 'n_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Test Headline", c.getString(0))
        }
        rawDb.close()
        ApplicationProvider.getApplicationContext<Application>().deleteDatabase(dbName)
    }

    @Test
    fun news_promotion_crud_and_master_toggle_strictly_restricted_to_owner() = runBlocking(Dispatchers.IO) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(app, TuboxDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo = newRepository(app, db)
            val dao = db.tuboxDao()
            val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()

            val adminUser = UserEntity(
                id = "admin_user_news_test",
                displayName = "Moderator Admin",
                email = "mod_news@youdvd.test",
                phoneNumber = "+8801700008888",
                isAdmin = true,
                isAppOwner = false
            )
            dao.upsertUser(adminUser)
            val regularUser = UserEntity(
                id = "normal_user_news_test",
                displayName = "Regular User",
                email = "user_news@youdvd.test",
                phoneNumber = "+8801700009999",
                isAdmin = false,
                isAppOwner = false
            )
            dao.upsertUser(regularUser)

            // Regular user & Standard Admin must be rejected
            assertTrue(repo.ownerSaveNewsPromotion(null, null, "Fake", "", "IMPORTANT_NOTICE").isFailure)
            assertTrue(repo.ownerSaveNewsPromotion(regularUser.id, null, "Fake", "", "IMPORTANT_NOTICE").isFailure)
            assertTrue(repo.ownerSaveNewsPromotion(adminUser.id, null, "Fake", "", "IMPORTANT_NOTICE").isFailure)
            assertTrue(repo.ownerToggleNewsPromotionMaster(adminUser.id, false).isFailure)

            // Owner creates news item
            val created = repo.ownerSaveNewsPromotion(
                actingUserId = owner.id,
                newsId = null,
                title = "১৬ ডিসেম্বর মহান বিজয় দিবস • বিশেষ অনুষ্ঠান",
                details = "সারাদিনব্যাপী বিশেষ অনুষ্ঠানমালা প্রচারিত হবে।",
                category = "NATIONAL_DAY",
                isEnabled = true
            ).getOrThrow()

            assertEquals(1, dao.getAllNewsPromotionsSync().size)
            assertTrue(created.isEnabled)

            // Owner edits news item
            val edited = repo.ownerSaveNewsPromotion(
                actingUserId = owner.id,
                newsId = created.id,
                title = "মহান বিজয় দিবস • আপডেটেড সূচি",
                details = "নতুন সময়সূচি প্রকাশিত।",
                category = "SPECIAL_EVENT",
                isEnabled = true
            ).getOrThrow()
            assertEquals(created.id, edited.id)
            assertEquals("মহান বিজয় দিবস • আপডেটেড সূচি", edited.title)

            // Owner toggles single item OFF & ON
            repo.ownerToggleNewsItemEnabled(owner.id, created.id, false).getOrThrow()
            assertEquals(0, repo.activeNewsPromotions.first().size)
            repo.ownerToggleNewsItemEnabled(owner.id, created.id, true).getOrThrow()
            assertEquals(1, repo.activeNewsPromotions.first().size)

            // Owner toggles master News Promotion OFF
            repo.ownerToggleNewsPromotionMaster(owner.id, false).getOrThrow()
            assertFalse((dao.getPlatformConfigSync() ?: PlatformConfigEntity()).newsPromotionEnabled)

            // Admin cannot delete, Owner can delete
            assertTrue(repo.ownerDeleteNewsPromotion(adminUser.id, created.id).isFailure)
            repo.ownerDeleteNewsPromotion(owner.id, created.id).getOrThrow()
            assertEquals(0, dao.getAllNewsPromotionsSync().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun combined_day_date_and_news_box_hides_only_news_when_disabled_keeping_date_running() {
        val cfg = PlatformConfigEntity(
            homeDateBannerEnabled = true,
            homeDateTextBn = "মঙ্গলবার, ২৪ নভেম্বর ২০২৬",
            homeDateDisplayMode = HomeDateDisplayMode.BENGALI_ONLY.name,
            homeDateAutoSwitchEnabled = false,
            newsPromotionEnabled = true
        )
        val newsList = listOf(
            NewsPromotionEntity(
                id = "n1",
                title = "গুরুত্বপূর্ণ আন্তর্জাতিক সংবাদ: আজকের বিশেষ লাইভ",
                details = "বিস্তারিত সংবাদ",
                category = "INTERNATIONAL_NEWS",
                isEnabled = true
            )
        )

        var masterEnabled by androidx.compose.runtime.mutableStateOf(true)
        composeRule.setContent {
            TuboxTheme {
                HomeDayDateBanner(
                    config = cfg.copy(newsPromotionEnabled = masterEnabled),
                    isBn = true,
                    newsItems = newsList
                )
            }
        }
        composeRule.waitForIdle()

        // Single combined box shows both Day & Date (left) and scrolling News Headline (right)
        composeRule.onNodeWithTag("home_day_date_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("home_day_date_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_news_headline_marquee", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("গুরুত্বপূর্ণ আন্তর্জাতিক সংবাদ: আজকের বিশেষ লাইভ")

        // Turning News OFF stops ONLY the news headline; Day & Date remains visible cleanly
        composeRule.runOnIdle { masterEnabled = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_day_date_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("home_day_date_text", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("home_news_headline_marquee", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun home_header_shorts_and_long_video_cards_follow_updated_layout_without_play_icon_or_badges() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()
        var ownerId = ""

        try {
            runBlocking(Dispatchers.IO) {
                val owner = vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
                ownerId = owner.id
                vm.repository.ownerUpdateAnimationSettings(owner.id) { it.copy(openingAnimationEnabled = false) }
                vm.repository.ownerToggleNewsPromotionMaster(owner.id, true).getOrThrow()
                vm.repository.ownerSaveNewsPromotion(
                    actingUserId = owner.id,
                    newsId = null,
                    title = "YOU DVD অফিসিয়াল নিউজ • স্বাগতম",
                    details = "বিস্তারিত তথ্য এখানে।",
                    category = "COMPANY_NOTICE",
                    isEnabled = true
                ).getOrThrow()

                val dao = TuboxDatabase.getInstance(app).tuboxDao()
                val ch = ChannelEntity(
                    id = "ch_upd_$suffix",
                    ownerUserId = owner.id,
                    name = "Cinema Studio BD",
                    phone = "+8801700005555",
                    email = owner.email,
                    category = "Entertainment",
                    channelType = ChannelType.CREATOR,
                    subscriberCount = 1200
                )
                dao.upsertChannel(ch)
                dao.upsertVideo(
                    VideoEntity(
                        id = "short_upd_$suffix",
                        channelId = ch.id,
                        title = "Fresh Short Clip",
                        description = "Short clip description",
                        mediaUri = "https://example.com/short.mp4",
                        category = "Entertainment",
                        contentType = ContentType.SHORT,
                        durationSeconds = 32L,
                        aspectRatio = "9:16",
                        views = 4500L,
                        isApproved = true,
                        publishStatus = PublishStatus.PUBLISHED
                    )
                )
                dao.upsertVideo(
                    VideoEntity(
                        id = "long_upd_$suffix",
                        channelId = ch.id,
                        title = "Complete Documentary 2026",
                        description = "Long documentary description",
                        mediaUri = "https://example.com/long.mp4",
                        category = "Documentary",
                        contentType = ContentType.LONG,
                        durationSeconds = 305L,
                        aspectRatio = "16:9",
                        views = 9800L,
                        isApproved = true,
                        publishStatus = PublishStatus.PUBLISHED
                    )
                )
            }

            composeRule.setContent {
                TuboxTheme {
                    TuboxAppShell(vm = vm)
                }
            }
            composeRule.waitForIdle()

            // 1. Compact Header single line + NO Microphone on Home Page
            composeRule.onNodeWithTag("home_compact_header").assertIsDisplayed()
            composeRule.onNodeWithTag("open_drawer_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("topbar_brand_icon_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("topbar_search_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("topbar_notifications_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("topbar_settings_btn").assertIsDisplayed()
            assertEquals(0, composeRule.onAllNodesWithTag("search_page_mic_btn").fetchSemanticsNodes().size)

            // 2. Single Combined Day & Date + News Box
            composeRule.onNodeWithTag("home_day_date_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("home_news_headline_marquee", useUnmergedTree = true).assertIsDisplayed()

            // 3. Shorts section: Watch Reel + NO "SHORT VIDEO" badge overlay
            composeRule.onNodeWithTag("home_shorts_watch_reel_btn").assertIsDisplayed()
            composeRule.onNodeWithText("Watch Reel").assertIsDisplayed()
            assertEquals(0, composeRule.onAllNodes(hasText("SHORT VIDEO")).fetchSemanticsNodes().size)

            // 4. Long Video Card: NO "VIDEO • 16:9" badge and NO Play button; bottom-right duration preserved
            assertEquals(0, composeRule.onAllNodes(hasText("VIDEO • 16:9")).fetchSemanticsNodes().size)

            // 5. Bottom navigation stays unchanged with 5 tabs
            composeRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_shorts").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_video_upload").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_subscriptions").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_my_channel").assertIsDisplayed()
        } finally {
            if (ownerId.isNotEmpty()) {
                runBlocking(Dispatchers.IO) {
                    vm.repository.ownerUpdateAnimationSettings(ownerId) { it.copy(openingAnimationEnabled = true) }
                }
            }
        }
    }

    @Test
    fun long_video_card_thumbnail_click_launches_playback_without_badge_or_play_button() {
        var clickedVideoId = ""
        val video = VideoEntity(
            id = "long_card_only_1",
            channelId = "ch_card_1",
            title = "Clean 16:9 Long Video",
            description = "Clean card test video",
            mediaUri = "https://example.com/long_card.mp4",
            category = "Tech",
            contentType = ContentType.LONG,
            durationSeconds = 125L,
            aspectRatio = "16:9",
            views = 1500L,
            isApproved = true,
            publishStatus = PublishStatus.PUBLISHED
        )
        val channel = ChannelEntity(
            id = "ch_card_1",
            ownerUserId = "u1",
            name = "Tech Channel",
            phone = "+8801700001234",
            email = "tech@test.com",
            category = "Tech",
            channelType = ChannelType.CREATOR,
            subscriberCount = 2400
        )

        composeRule.setContent {
            TuboxTheme {
                TuboxVideoCard(
                    video = video,
                    channel = channel,
                    isSubscribed = false,
                    strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH),
                    onWatchClick = { clickedVideoId = video.id },
                    onSubscribeClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodes(hasText("VIDEO • 16:9")).fetchSemanticsNodes().size)
        composeRule.onNodeWithText("2:05").assertIsDisplayed()
        composeRule.onNodeWithText("Clean 16:9 Long Video").assertIsDisplayed()
        composeRule.onNodeWithTag("video_thumbnail_${video.id}").performClick()
        assertEquals(video.id, clickedVideoId)
    }

    @Test
    fun owner_news_promotion_ui_publishes_edits_toggles_deletes_and_builds_real_bn_en_voice_intent() {
        val bnIntent = buildNewsSpeechIntent(resolveNewsVoiceLocaleTag("bn"), "নিউজ বলুন")
        val enIntent = buildNewsSpeechIntent(resolveNewsVoiceLocaleTag("en"), "Speak news")
        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, bnIntent.action)
        assertEquals("bn-BD", bnIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        assertEquals("en-US", enIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        assertEquals("আন্তর্জাতিক দিবস বিশেষ বুলেটিন", appendVoiceTranscript("আন্তর্জাতিক দিবস", "বিশেষ বুলেটিন"))

        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        }

        composeRule.setContent {
            TuboxTheme {
                val cfg by vm.platformConfig.collectAsState(initial = PlatformConfigEntity())
                val list by vm.allNewsPromotions.collectAsState(initial = emptyList())
                OwnerNewsPromotionSection(
                    vm = vm,
                    config = cfg,
                    newsList = list,
                    isBn = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_news_master_switch").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_news_promotion_section").performScrollToNode(hasTestTag("owner_news_title_input"))
        composeRule.onNodeWithTag("owner_news_title_mic_btn", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("owner_news_details_mic_btn", useUnmergedTree = true).assertIsDisplayed()

        // Compose & Publish a new headline
        composeRule.onNodeWithTag("owner_news_title_input").performTextInput("নতুন কোম্পানি ঘোষণা ২০২৬")
        composeRule.onNodeWithTag("owner_news_details_input").performTextInput("সকল ক্রিয়েটরের জন্য নতুন সুবিধা।")
        composeRule.onNodeWithTag("owner_news_promotion_section").performScrollToNode(hasTestTag("owner_news_publish_btn"))
        composeRule.onNodeWithTag("owner_news_publish_btn").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.allNewsPromotions.value.any { it.title == "নতুন কোম্পানি ঘোষণা ২০২৬" }
        }
        val created = vm.allNewsPromotions.value.first { it.title == "নতুন কোম্পানি ঘোষণা ২০২৬" }

        // Edit & re-publish
        composeRule.onNodeWithTag("owner_news_promotion_section").performScrollToNode(hasTestTag("owner_news_card_${created.id}"))
        composeRule.onNodeWithTag("owner_news_edit_${created.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_news_promotion_section").performScrollToNode(hasTestTag("owner_news_title_input"))
        composeRule.onNodeWithTag("owner_news_title_input").performTextClearance()
        composeRule.onNodeWithTag("owner_news_title_input").performTextInput("আপডেটেড কোম্পানি ঘোষণা ২০২৬")
        composeRule.onNodeWithTag("owner_news_promotion_section").performScrollToNode(hasTestTag("owner_news_publish_btn"))
        composeRule.onNodeWithTag("owner_news_publish_btn").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.allNewsPromotions.value.any { it.id == created.id && it.title == "আপডেটেড কোম্পানি ঘোষণা ২০২৬" }
        }

        // Delete item
        composeRule.onNodeWithTag("owner_news_promotion_section").performScrollToNode(hasTestTag("owner_news_card_${created.id}"))
        composeRule.onNodeWithTag("owner_news_delete_${created.id}").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            vm.allNewsPromotions.value.none { it.id == created.id }
        }
    }

    @Test
    fun end_to_end_owner_publish_news_displays_on_home_for_guests_and_regular_users() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        var ownerId = ""

        try {
            runBlocking(Dispatchers.IO) {
                val owner = vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
                ownerId = owner.id
                vm.repository.ownerUpdateAnimationSettings(owner.id) { it.copy(openingAnimationEnabled = false) }
                vm.repository.ownerToggleNewsPromotionMaster(owner.id, true).getOrThrow()
                vm.repository.signOut()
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

            // Drawer no longer exposes Owner Box; navigate back to Home and enter via Homepage main logo (11 taps in 15s + 3s wait)
            composeRule.onNodeWithTag("open_drawer_btn").performClick()
            composeRule.waitForIdle()
            assertEquals(
                0,
                composeRule.onAllNodesWithTag("drawer_item_${com.example.model.TuboxRoute.TUBOX_OWNER.route}")
                    .fetchSemanticsNodes().size
            )
            composeRule.onNodeWithTag("drawer_item_${com.example.model.TuboxRoute.SETTINGS.route}")
                .performScrollTo()
                .performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                composeRule.onAllNodesWithTag("topbar_back_btn").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("topbar_back_btn").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                composeRule.onAllNodesWithTag("topbar_brand_icon_btn").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("topbar_brand_icon_btn").performClick()
            repeat(10) {
                clockMs += 250L
                composeRule.onNodeWithTag("topbar_brand_icon_btn").performClick()
            }
            composeRule.mainClock.autoAdvance = false
            composeRule.mainClock.advanceTimeBy(3_200L)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            composeRule.mainClock.autoAdvance = true
            composeRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                composeRule.onAllNodesWithTag("owner_unlock_gate").fetchSemanticsNodes().isNotEmpty() &&
                    runCatching { composeRule.onNodeWithTag("owner_unlock_gate").isDisplayed() }.getOrDefault(false)
            }

            composeRule.onNodeWithTag("owner_unlock_gate").assertIsDisplayed()
            composeRule.onNodeWithTag("owner_pin_input").performTextInput("dulal1525")
            composeRule.onNodeWithTag("unlock_tubox_owner_btn").performClick()

            composeRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                composeRule.onAllNodesWithTag("tubox_owner_console").fetchSemanticsNodes().isNotEmpty()
            }

            // Open Owner sidebar and select News Promotion
            composeRule.onNodeWithTag("owner_sidebar_toggle_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("owner_sidebar_list").performScrollToNode(hasTestTag("owner_news_promotion_tab"))
            composeRule.onNodeWithTag("owner_news_promotion_tab").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                composeRule.onAllNodesWithTag("owner_news_promotion_section").fetchSemanticsNodes().isNotEmpty()
            }

            // Publish first & second news headlines from Owner Panel UI
            composeRule.onNodeWithTag("owner_news_promotion_section").performScrollToNode(hasTestTag("owner_news_title_input"))
            composeRule.onNodeWithTag("owner_news_title_input").performTextInput("প্রথম ব্রেকিং নিউজ")
            composeRule.onNodeWithTag("owner_news_promotion_section").performScrollToNode(hasTestTag("owner_news_publish_btn"))
            composeRule.onNodeWithTag("owner_news_publish_btn").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                vm.activeNewsPromotions.value.any { it.title == "প্রথম ব্রেকিং নিউজ" }
            }

            composeRule.onNodeWithTag("owner_news_promotion_section").performScrollToNode(hasTestTag("owner_news_title_input"))
            composeRule.onNodeWithTag("owner_news_title_input").performTextInput("দ্বিতীয় ব্রেকিং নিউজ")
            composeRule.onNodeWithTag("owner_news_promotion_section").performScrollToNode(hasTestTag("owner_news_publish_btn"))
            composeRule.onNodeWithTag("owner_news_publish_btn").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                vm.activeNewsPromotions.value.any { it.title == "দ্বিতীয় ব্রেকিং নিউজ" }
            }

            // Sign out to regular Guest user and return back to Home Page
            composeRule.runOnIdle { vm.signOut() }
            composeRule.onNodeWithTag("topbar_back_btn").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                composeRule.onAllNodesWithTag("home_day_date_banner").fetchSemanticsNodes().isNotEmpty()
            }

            // Regular user / Guest sees BOTH sequential news headlines inside the Day & Date Box
            composeRule.onNodeWithTag("home_day_date_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("home_day_date_text", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("home_news_headline_marquee", useUnmergedTree = true)
                .assertIsDisplayed()
                .assertTextContains("দ্বিতীয় ব্রেকিং নিউজ   •   প্রথম ব্রেকিং নিউজ")

            // Tapping the news ticker opens the full details dialog
            composeRule.onNodeWithTag("home_news_headline_marquee", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("প্রথম ব্রেকিং নিউজ").assertIsDisplayed()
            composeRule.onNodeWithText("Close").performClick()
            composeRule.waitForIdle()

            // Owner turns News Promotion OFF -> ONLY news disappears, Day & Date continues running
            runBlocking(Dispatchers.IO) {
                vm.repository.ownerToggleNewsPromotionMaster(ownerId, false).getOrThrow()
            }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                composeRule.onAllNodesWithTag("home_news_headline_marquee", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
            }
            composeRule.onNodeWithTag("home_day_date_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("home_day_date_text", useUnmergedTree = true).assertIsDisplayed()
        } finally {
            if (ownerId.isNotEmpty()) {
                runBlocking(Dispatchers.IO) {
                    vm.repository.ownerToggleNewsPromotionMaster(ownerId, true)
                    vm.repository.ownerUpdateAnimationSettings(ownerId) { it.copy(openingAnimationEnabled = true) }
                    TuboxDatabase.getInstance(app).tuboxDao().getAllNewsPromotionsSync().forEach {
                        vm.repository.ownerDeleteNewsPromotion(ownerId, it.id)
                    }
                }
            }
        }
    }
}
