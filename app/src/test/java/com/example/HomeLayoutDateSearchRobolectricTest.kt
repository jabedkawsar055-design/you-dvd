package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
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
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.ChannelEntity
import com.example.data.local.LiveBroadcastEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.VideoEntity
import com.example.data.repository.TuboxRepository
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.model.ChannelType
import com.example.model.ContentType
import com.example.model.HomeDateDisplayMode
import com.example.model.PublishStatus
import com.example.ui.screens.HomeDayDateBanner
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OwnerHomeDateBannerControlCard
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.resolveHomeDateBannerContent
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
class HomeLayoutDateSearchRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun seedVideo(
        id: String,
        channelId: String,
        title: String,
        type: ContentType
    ) = VideoEntity(
        id = id,
        channelId = channelId,
        title = title,
        description = "Test description for $title",
        contentType = type,
        category = "Entertainment",
        mediaUri = "https://example.com/$id.mp4",
        aspectRatio = if (type == ContentType.SHORT) "9:16" else "16:9",
        durationSeconds = if (type == ContentType.SHORT) 28L else 360L,
        publishStatus = PublishStatus.PUBLISHED,
        isApproved = true,
        views = 99_999_999L,
        createdAt = System.currentTimeMillis()
    )

    @Test
    fun migration_20_to_21_adds_home_date_columns_and_preserves_existing_platform_config() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_20_21_test_${System.nanoTime()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(20) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS platform_config (
                                id INTEGER NOT NULL PRIMARY KEY,
                                ownerEmail TEXT NOT NULL DEFAULT 'jabedkawsar055@gmail.com'
                            )
                            """.trimIndent()
                        )
                        db.execSQL("INSERT INTO platform_config (id, ownerEmail) VALUES (1, 'owner@youdvd.app')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val sqliteDb = helper.writableDatabase
        TuboxDatabase.MIGRATION_20_21.migrate(sqliteDb)

        val cursor = sqliteDb.query(
            """
            SELECT homeDateBannerEnabled, homeDateTextBn, homeDateTextEn,
                   homeDateDisplayMode, homeDateAutoSwitchEnabled,
                   homeDateBnDurationSeconds, homeDateEnDurationSeconds
            FROM platform_config WHERE id = 1
            """.trimIndent()
        )
        assertTrue(cursor.moveToFirst())
        assertEquals(1, cursor.getInt(0))
        assertEquals("", cursor.getString(1))
        assertEquals("", cursor.getString(2))
        assertEquals("AUTO_SWITCH", cursor.getString(3))
        assertEquals(1, cursor.getInt(4))
        assertEquals(5, cursor.getInt(5))
        assertEquals(5, cursor.getInt(6))
        cursor.close()
        sqliteDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun repository_owner_update_home_date_banner_preserves_verbatim_text_and_blocks_non_owner() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = UserPreferencesDataStore(context)
            val repo = TuboxRepository(db.tuboxDao(), prefs, aiKeyStore = AiSecureKeyStore(context))

            val regularUser = repo.signInWithGoogleProfile("Viewer", "viewer_${System.nanoTime()}@gmail.com").getOrThrow()
            val denied = repo.ownerUpdateHomeDateBanner(
                actingUserId = regularUser.id,
                enabled = true,
                textBn = "অননুমোদিত",
                textEn = "Unauthorized",
                displayMode = HomeDateDisplayMode.AUTO_SWITCH,
                autoSwitchEnabled = true,
                bnDurationSeconds = 5,
                enDurationSeconds = 5
            )
            assertTrue("Non-owner must be rejected", denied.isFailure)

            val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
            val exactBn = "  বুধবার , ২২ এপ্রিল ২০২৬  • স্বাগতম YOU DVD  "
            val exactEn = "  Wednesday , 22 April 2026  • Welcome YOU DVD  "

            val saved = repo.ownerUpdateHomeDateBanner(
                actingUserId = owner.id,
                enabled = true,
                textBn = exactBn,
                textEn = exactEn,
                displayMode = HomeDateDisplayMode.AUTO_SWITCH,
                autoSwitchEnabled = true,
                bnDurationSeconds = 7,
                enDurationSeconds = 4
            ).getOrThrow()

            // Must NOT trim or modify Owner spelling/spacing
            assertEquals(exactBn, saved.homeDateTextBn)
            assertEquals(exactEn, saved.homeDateTextEn)
            assertEquals(7, saved.homeDateBnDurationSeconds)
            assertEquals(4, saved.homeDateEnDurationSeconds)
            assertEquals(HomeDateDisplayMode.AUTO_SWITCH.name, saved.homeDateDisplayMode)
            assertTrue(saved.homeDateAutoSwitchEnabled)
            assertTrue(saved.homeDateBannerEnabled)

            val reloaded = db.tuboxDao().observePlatformConfig().first()!!
            assertEquals(exactBn, reloaded.homeDateTextBn)
            assertEquals(exactEn, reloaded.homeDateTextEn)
        } finally {
            db.close()
        }
    }

    @Test
    fun resolve_home_date_banner_content_handles_modes_durations_and_fallback_correctly() {
        // 1. Both empty -> generated defaults in Bangla & English + auto-switch active
        val defaultRes = resolveHomeDateBannerContent(PlatformConfigEntity())
        assertTrue(defaultRes.bnText.isNotEmpty())
        assertTrue(defaultRes.enText.isNotEmpty())
        assertTrue(defaultRes.canCycleBoth)
        assertEquals(5000L, defaultRes.bnDurationMs)
        assertEquals(5000L, defaultRes.enDurationMs)

        // 2. Both Owner texts set + AUTO_SWITCH
        val customBoth = PlatformConfigEntity(
            homeDateTextBn = "শুক্রবার, ২৪ এপ্রিল ২০২৬",
            homeDateTextEn = "Friday, 24 April 2026",
            homeDateDisplayMode = HomeDateDisplayMode.AUTO_SWITCH.name,
            homeDateAutoSwitchEnabled = true,
            homeDateBnDurationSeconds = 8,
            homeDateEnDurationSeconds = 3
        )
        val autoRes = resolveHomeDateBannerContent(customBoth)
        assertTrue(autoRes.canCycleBoth)
        assertEquals("শুক্রবার, ২৪ এপ্রিল ২০২৬", autoRes.bnText)
        assertEquals("Friday, 24 April 2026", autoRes.enText)
        assertEquals(8000L, autoRes.bnDurationMs)
        assertEquals(3000L, autoRes.enDurationMs)

        // 3. Auto-switch disabled -> fixed single text, no cycling
        val autoOffRes = resolveHomeDateBannerContent(customBoth.copy(homeDateAutoSwitchEnabled = false))
        assertFalse(autoOffRes.canCycleBoth)
        assertEquals("শুক্রবার, ২৪ এপ্রিল ২০২৬", autoOffRes.singleFixedText)

        // 4. BENGALI_ONLY
        val bnOnlyRes = resolveHomeDateBannerContent(customBoth.copy(homeDateDisplayMode = HomeDateDisplayMode.BENGALI_ONLY.name))
        assertFalse(bnOnlyRes.canCycleBoth)
        assertEquals("শুক্রবার, ২৪ এপ্রিল ২০২৬", bnOnlyRes.singleFixedText)

        // 5. ENGLISH_ONLY
        val enOnlyRes = resolveHomeDateBannerContent(customBoth.copy(homeDateDisplayMode = HomeDateDisplayMode.ENGLISH_ONLY.name))
        assertFalse(enOnlyRes.canCycleBoth)
        assertEquals("Friday, 24 April 2026", enOnlyRes.singleFixedText)

        // 6. Owner provided ONLY Bangla text -> never mixes an unrequested English date
        val singleBnRes = resolveHomeDateBannerContent(
            PlatformConfigEntity(
                homeDateTextBn = "আজ বিশেষ অনুষ্ঠান",
                homeDateTextEn = "",
                homeDateDisplayMode = HomeDateDisplayMode.AUTO_SWITCH.name,
                homeDateAutoSwitchEnabled = true
            )
        )
        assertFalse(singleBnRes.canCycleBoth)
        assertEquals("আজ বিশেষ অনুষ্ঠান", singleBnRes.singleFixedText)
    }

    @Test
    fun home_day_date_banner_starts_with_bangla_first_then_switches_to_english_after_configured_seconds() {
        val cfg = PlatformConfigEntity(
            homeDateBannerEnabled = true,
            homeDateTextBn = "আজ বাংলা প্রথম টেক্সট",
            homeDateTextEn = "Today English Second Text",
            homeDateDisplayMode = HomeDateDisplayMode.AUTO_SWITCH.name,
            homeDateAutoSwitchEnabled = true,
            homeDateBnDurationSeconds = 2,
            homeDateEnDurationSeconds = 3
        )
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            TuboxTheme {
                HomeDayDateBanner(config = cfg, isBn = true)
            }
        }
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithTag("home_day_date_text").assertTextEquals("আজ বাংলা প্রথম টেক্সট")

        // Advance past 2s Bangla duration + AnimatedContent crossfade -> switches to English
        composeRule.mainClock.advanceTimeBy(2_100L)
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.onNodeWithTag("home_day_date_text").assertTextEquals("Today English Second Text")

        // Advance past 3s English duration + AnimatedContent crossfade -> cycles back to Bangla
        composeRule.mainClock.advanceTimeBy(3_100L)
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.onNodeWithTag("home_day_date_text").assertTextEquals("আজ বাংলা প্রথম টেক্সট")
    }

    @Test
    fun home_screen_and_app_shell_navigation_to_white_search_page_preserves_top_icons_shorts_and_feeds() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()

        var ownerId = ""
        try {
            runBlocking(Dispatchers.IO) {
                val owner = vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
                ownerId = owner.id
                vm.repository.ownerUpdateAnimationSettings(owner.id) {
                    it.copy(openingAnimationEnabled = false)
                }
                vm.repository.ownerUpdateHomeDateBanner(
                    actingUserId = owner.id,
                    enabled = true,
                    textBn = "বুধবার, ২২ এপ্রিল ২০২৬ • স্বাগতম",
                    textEn = "Wednesday, 22 April 2026 • Welcome",
                    displayMode = HomeDateDisplayMode.BENGALI_ONLY,
                    autoSwitchEnabled = false,
                    bnDurationSeconds = 5,
                    enDurationSeconds = 5
                ).getOrThrow()

                val dao = TuboxDatabase.getInstance(app).tuboxDao()
                val ch = ChannelEntity(
                    id = "ch_home_test_$suffix",
                    ownerUserId = owner.id,
                    name = "YOU DVD Official",
                    phone = "+8801700000011",
                    email = owner.email,
                    category = "Entertainment",
                    channelType = ChannelType.CREATOR,
                    subscriberCount = 500
                )
                dao.upsertChannel(ch)
                dao.upsertVideo(seedVideo("short_home_1_$suffix", ch.id, "Amazing Bird Short", ContentType.SHORT))
                dao.upsertVideo(seedVideo("long_home_1_$suffix", ch.id, "Bangla Natok Full Movie", ContentType.LONG))
                vm.rebuildSearchIndex()
            }

            composeRule.setContent {
                TuboxTheme {
                    TuboxAppShell(vm = vm)
                }
            }
            composeRule.waitForIdle()

            // Home TopAppBar has Brand + Search + Notifications + Settings icons (no extra create icon)
            composeRule.onNodeWithTag("topbar_brand_icon_btn").assertIsDisplayed()
            assertEquals(0, composeRule.onAllNodesWithTag("topbar_create_btn").fetchSemanticsNodes().size)
            composeRule.onNodeWithTag("topbar_search_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("topbar_notifications_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("topbar_settings_btn").assertIsDisplayed()

            // Inner search bar & inline small settings icon were completely removed from Home
            assertEquals(0, composeRule.onAllNodesWithTag("home_search_input").fetchSemanticsNodes().size)
            assertEquals(0, composeRule.onAllNodesWithTag("search_bar_settings_btn").fetchSemanticsNodes().size)

            // Day & Date Banner renders exact owner text
            composeRule.onNodeWithTag("home_day_date_banner").assertIsDisplayed()
            composeRule.onNodeWithText("বুধবার, ২২ এপ্রিল ২০২৬ • স্বাগতম").assertIsDisplayed()

            // Bottom navigation retains the original 5 tabs (Home, Shorts, Upload, Subs, My Channel)
            composeRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_shorts").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_video_upload").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_subscriptions").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_my_channel").assertIsDisplayed()

            // Existing Short Videos section remains present on Home without SHORT VIDEO badge overlay
            composeRule.onNodeWithTag("home_shorts_section").assertIsDisplayed()
            composeRule.onNodeWithTag("home_shorts_watch_reel_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("home_short_card_short_home_1_$suffix", useUnmergedTree = true).assertIsDisplayed()
            assertEquals(0, composeRule.onAllNodes(androidx.compose.ui.test.hasText("SHORT VIDEO")).fetchSemanticsNodes().size)

            // Click Top-Right Search Icon -> Opens White Full-Screen Search Page
            composeRule.onNodeWithTag("topbar_search_btn").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("search_page_root").assertIsDisplayed()
            composeRule.onNodeWithTag("search_page_back_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("search_page_input").assertIsDisplayed()
            composeRule.onNodeWithTag("search_page_mic_btn").assertIsDisplayed()
            assertEquals(0, composeRule.onAllNodesWithTag("bottom_nav_home").fetchSemanticsNodes().size)

            // Type query in Search input and verify real result loads
            composeRule.onNodeWithTag("search_page_input").performTextInput("Natok")
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 3000) {
                composeRule.onAllNodesWithTag("search_result_video_video_long_home_1_$suffix")
                    .fetchSemanticsNodes()
                    .isNotEmpty() ||
                    composeRule.onAllNodes(androidx.compose.ui.test.hasText("Bangla Natok Full Movie"))
                        .fetchSemanticsNodes()
                        .isNotEmpty()
            }
            composeRule.onNodeWithText("Bangla Natok Full Movie").assertIsDisplayed()

            // Tap Back button -> Returns cleanly to Home Page
            composeRule.onNodeWithTag("search_page_back_btn").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_day_date_banner").assertIsDisplayed()
            composeRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed()
        } finally {
            runBlocking(Dispatchers.IO) {
                val dao = TuboxDatabase.getInstance(app).tuboxDao()
                dao.deleteVideo("short_home_1_$suffix")
                dao.deleteVideo("long_home_1_$suffix")
                if (ownerId.isNotEmpty()) {
                    vm.repository.ownerUpdateAnimationSettings(ownerId) {
                        it.copy(openingAnimationEnabled = true)
                    }
                }
            }
        }
    }

    @Test
    fun owner_home_date_control_card_ui_saves_verbatim_bangla_and_english_text_with_durations() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        }

        composeRule.setContent {
            TuboxTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    OwnerHomeDateBannerControlCard(
                        vm = vm,
                        config = PlatformConfigEntity(),
                        isBn = true
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_date_bn_input").performScrollTo()
        composeRule.onNodeWithTag("owner_date_bn_input").performTextInput("বৃহস্পতিবার, ২৩ এপ্রিল ২০২৬")
        composeRule.onNodeWithTag("owner_date_en_input").performScrollTo()
        composeRule.onNodeWithTag("owner_date_en_input").performTextInput("Thursday, 23 April 2026")
        composeRule.onNodeWithTag("owner_date_bn_duration_input").performScrollTo()
        composeRule.onNodeWithTag("owner_date_bn_duration_input").performTextClearance()
        composeRule.onNodeWithTag("owner_date_bn_duration_input").performTextInput("6")
        composeRule.onNodeWithTag("owner_date_en_duration_input").performTextClearance()
        composeRule.onNodeWithTag("owner_date_en_duration_input").performTextInput("4")

        composeRule.onNodeWithTag("owner_date_save_btn").performScrollTo()
        composeRule.onNodeWithTag("owner_date_save_btn").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(timeoutMillis = 5000) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            runBlocking {
                TuboxDatabase.getInstance(app).tuboxDao().getPlatformConfigSync()?.homeDateTextBn == "বৃহস্পতিবার, ২৩ এপ্রিল ২০২৬"
            }
        }
        val updated = runBlocking {
            TuboxDatabase.getInstance(app).tuboxDao().getPlatformConfigSync()!!
        }
        assertEquals("বৃহস্পতিবার, ২৩ এপ্রিল ২০২৬", updated.homeDateTextBn)
        assertEquals("Thursday, 23 April 2026", updated.homeDateTextEn)
        assertEquals(6, updated.homeDateBnDurationSeconds)
        assertEquals(4, updated.homeDateEnDurationSeconds)
        assertEquals(HomeDateDisplayMode.AUTO_SWITCH.name, updated.homeDateDisplayMode)
        assertTrue(updated.homeDateBannerEnabled)
    }

    @Test
    fun home_screen_displays_3_shorts_with_views_interleaves_active_live_and_routes_players_separately() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()
        val liveId = "live_feed_test_$suffix"
        val long1Id = "long_feed_1_$suffix"
        val long2Id = "long_feed_2_$suffix"
        val short1Id = "short_feed_1_$suffix"
        val short2Id = "short_feed_2_$suffix"
        val short3Id = "short_feed_3_$suffix"

        var openedShortId = ""
        var openedLongId = ""
        var openedLiveRoomId = ""
        var ownerId = ""

        runBlocking(Dispatchers.IO) {
            val owner = vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
            ownerId = owner.id
            vm.repository.ownerUpdateHomeLiveFeedSettings(
                actingUserId = owner.id,
                enabled = true,
                frequency = 2,
                maxCards = 5,
                placementMode = "INTERLEAVED",
                approvalRequired = false
            ).getOrThrow()

            val dao = TuboxDatabase.getInstance(app).tuboxDao()
            val ch = ChannelEntity(
                id = "ch_feed_test_$suffix",
                ownerUserId = owner.id,
                name = "Global Tech Pulse",
                phone = "+8801700000022",
                email = owner.email,
                category = "Tech",
                channelType = ChannelType.CREATOR,
                subscriberCount = 840
            )
            dao.upsertChannel(ch)
            dao.upsertVideo(seedVideo(short1Id, ch.id, "Short Alpha", ContentType.SHORT).copy(views = 1_200_000L))
            dao.upsertVideo(seedVideo(short2Id, ch.id, "Short Beta", ContentType.SHORT).copy(views = 856_000L))
            dao.upsertVideo(seedVideo(short3Id, ch.id, "Short Gamma", ContentType.SHORT).copy(views = 1_100_000L))
            dao.upsertVideo(seedVideo(long1Id, ch.id, "Building a Creator Studio", ContentType.LONG))
            dao.upsertVideo(seedVideo(long2Id, ch.id, "Mastering Multi-Guest Live", ContentType.LONG))
            dao.upsertLiveBroadcast(
                LiveBroadcastEntity(
                    id = liveId,
                    channelId = ch.id,
                    channelName = ch.name,
                    title = "ইসলামী আলোচনা ও দোয়া মাহফিল",
                    category = "Talk",
                    isActive = true,
                    viewerCount = 542,
                    liveMode = "SINGLE",
                    maxParticipants = 1,
                    hostUserId = owner.id,
                    isApprovedForHomeFeed = true
                )
            )
        }

        try {
            composeRule.setContent {
                TuboxTheme {
                    HomeScreen(
                        vm = vm,
                        strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH),
                        onWatchVideo = { openedLongId = it },
                        onOpenSignIn = {},
                        onOpenShorts = {},
                        onOpenShortVideo = { openedShortId = it },
                        onOpenLiveRoom = { openedLiveRoomId = it.orEmpty() }
                    )
                }
            }
            composeRule.waitForIdle()

            // 1. All 3 Shorts previews render in row with view counts and route to Shorts player
            composeRule.onNodeWithTag("home_shorts_section").assertIsDisplayed()
            composeRule.onNodeWithTag("home_short_card_$short1Id", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("home_short_card_$short2Id", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("home_short_card_$short3Id", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("home_short_card_$short2Id").performClick()
            assertEquals(short2Id, openedShortId)

            // 2. Interleaved Active Live Video Card renders cleanly inside Long Video feed
            composeRule.onNodeWithTag("home_feed_lazy_column").performScrollToNode(hasTestTag("home_live_feed_card_$liveId"))
            composeRule.onNodeWithTag("home_live_feed_card_$liveId").assertIsDisplayed()
            composeRule.onNodeWithTag("home_live_feed_card_$liveId").performClick()
            assertEquals(liveId, openedLiveRoomId)

            // 3. Long Video card still routes strictly to Long Video Player
            composeRule.onNodeWithTag("home_feed_lazy_column").performScrollToNode(hasTestTag("video_card_$long1Id"))
            composeRule.onNodeWithTag("video_card_$long1Id").performClick()
            assertEquals(long1Id, openedLongId)

            // 4. Owner turning Home Live Feed OFF removes interleaved Live Cards immediately
            runBlocking(Dispatchers.IO) {
                vm.repository.ownerUpdateHomeLiveFeedSettings(
                    actingUserId = ownerId,
                    enabled = false,
                    frequency = 2,
                    maxCards = 5,
                    placementMode = "INTERLEAVED",
                    approvalRequired = false
                ).getOrThrow()
            }
            composeRule.waitForIdle()
            assertEquals(0, composeRule.onAllNodesWithTag("home_live_feed_card_$liveId").fetchSemanticsNodes().size)
        } finally {
            runBlocking(Dispatchers.IO) {
                val dao = TuboxDatabase.getInstance(app).tuboxDao()
                dao.deleteVideo(short1Id)
                dao.deleteVideo(short2Id)
                dao.deleteVideo(short3Id)
                dao.deleteVideo(long1Id)
                dao.deleteVideo(long2Id)
            }
        }
    }

    @Test
    fun home_day_date_box_is_aligned_above_you_dvd_logo_while_news_box_stays_below_header() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        var ownerId = ""

        try {
            runBlocking(Dispatchers.IO) {
                val owner = vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
                ownerId = owner.id
                vm.repository.ownerUpdateAnimationSettings(owner.id) { it.copy(openingAnimationEnabled = false) }
                vm.repository.ownerUpdateHomeDateBanner(
                    actingUserId = owner.id,
                    enabled = true,
                    textBn = "বুধবার, ৩ ডিসেম্বর",
                    textEn = "Wednesday, 3 December",
                    displayMode = HomeDateDisplayMode.BENGALI_ONLY,
                    autoSwitchEnabled = false,
                    bnDurationSeconds = 5,
                    enDurationSeconds = 5
                ).getOrThrow()
                vm.repository.ownerToggleNewsPromotionMaster(owner.id, true).getOrThrow()
                vm.repository.ownerSaveNewsPromotion(
                    actingUserId = owner.id,
                    newsId = null,
                    title = "YOU DVD-র নতুন আপডেট এসেছে",
                    details = "বিস্তারিত",
                    category = "NEWS_UPDATE",
                    isEnabled = true
                ).getOrThrow()
                vm.repository.signOut()
            }

            composeRule.setContent {
                TuboxTheme {
                    TuboxAppShell(vm = vm)
                }
            }
            composeRule.waitForIdle()

            val headerBounds = composeRule.onNodeWithTag("home_compact_header").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val dateBounds = composeRule.onNodeWithTag("home_day_date_banner").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val brandBounds = composeRule.onNodeWithTag("topbar_brand_icon_btn").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val newsBounds = composeRule.onNodeWithTag("home_news_portal_box").assertIsDisplayed().fetchSemanticsNode().boundsInRoot

            // Day-Date box is strictly ABOVE YOU DVD logo/text and evenly aligned on the left
            assertTrue(
                "Day-Date box bottom (${dateBounds.bottom}) must sit above YOU DVD logo top (${brandBounds.top})",
                dateBounds.bottom <= brandBounds.top + 4f
            )
            assertTrue(
                "Day-Date box left (${dateBounds.left}) must align evenly with YOU DVD logo left (${brandBounds.left})",
                kotlin.math.abs(dateBounds.left - brandBounds.left) <= 6f
            )

            // News Portal box stays in its previous position directly below the top header
            assertTrue(
                "News Portal box top (${newsBounds.top}) must sit below header bottom (${headerBounds.bottom})",
                newsBounds.top >= headerBounds.bottom - 2f
            )
            composeRule.onNodeWithTag("home_news_headline_marquee", useUnmergedTree = true).assertIsDisplayed()
            composeRule.onNodeWithTag("home_day_date_text", useUnmergedTree = true).assertTextEquals("বুধবার, ৩ ডিসেম্বর")
        } finally {
            if (ownerId.isNotEmpty()) {
                runBlocking(Dispatchers.IO) {
                    vm.repository.ownerUpdateAnimationSettings(ownerId) { it.copy(openingAnimationEnabled = true) }
                }
            }
        }
    }
}
