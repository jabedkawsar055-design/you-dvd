package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.ChannelEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.VideoEntity
import com.example.data.repository.TuboxRepository
import com.example.live.HomeFeedArrangementPlanner
import com.example.live.LiveDistributionPlanner
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.model.ChannelType
import com.example.model.ChannelVerificationStatus
import com.example.model.ContentType
import com.example.model.MonetizationStatus
import com.example.model.PublishStatus
import com.example.ui.screens.ChannelPageScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DualHomePageArrangementRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun seedVideo(
        id: String,
        channelId: String,
        title: String,
        type: ContentType,
        views: Long = 1_000L
    ) = VideoEntity(
        id = id,
        channelId = channelId,
        title = title,
        description = "Test description for $title",
        mediaUri = "https://example.com/$id.mp4",
        category = "Entertainment",
        contentType = type,
        aspectRatio = if (type == ContentType.SHORT) "9:16" else "16:9",
        durationSeconds = if (type == ContentType.SHORT) 25L else 320L,
        publishStatus = PublishStatus.PUBLISHED,
        isApproved = true,
        views = views,
        createdAt = System.currentTimeMillis()
    )

    @Test
    fun migration_35_to_36_adds_home_feed_arrangement_columns_and_preserves_data() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_35_36_test_${System.nanoTime()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(35) {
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
        TuboxDatabase.MIGRATION_35_36.migrate(sqliteDb)

        val cursor = sqliteDb.query(
            """
            SELECT homeFeedArrangementEnabled, homeFeedShortsCount, homeFeedLongsCount, homeFeedRepeatEnabled
            FROM platform_config WHERE id = 1
            """.trimIndent()
        )
        assertTrue(cursor.moveToFirst())
        assertEquals(1, cursor.getInt(0))
        assertEquals(3, cursor.getInt(1))
        assertEquals(2, cursor.getInt(2))
        assertEquals(1, cursor.getInt(3))
        cursor.close()
        sqliteDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun home_feed_arrangement_planner_alternates_shorts_and_longs_continuously() {
        val shorts = (1..7).map { seedVideo("s$it", "ch1", "Short $it", ContentType.SHORT) }
        val longs = (1..5).map {
            LiveDistributionPlanner.HomeFeedEntry.LongVideoItem(
                seedVideo("l$it", "ch1", "Long $it", ContentType.LONG)
            )
        }

        // Pattern 1: 3 Shorts -> 2 Long -> Repeat
        val arranged32 = HomeFeedArrangementPlanner.buildArrangedHomeFeed(
            shorts = shorts,
            feedEntries = longs,
            arrangementEnabled = true,
            shortsPerBlock = 3,
            longsPerBlock = 2,
            repeatEnabled = true
        )
        val shortBlocks32 = arranged32.filterIsInstance<HomeFeedArrangementPlanner.ArrangedHomeItem.ShortsBlock>()
        assertEquals(3, shortBlocks32.size)
        assertEquals(listOf("s1", "s2", "s3"), shortBlocks32[0].shorts.map { it.id })
        assertEquals(listOf("s4", "s5", "s6"), shortBlocks32[1].shorts.map { it.id })
        assertEquals(listOf("s7"), shortBlocks32[2].shorts.map { it.id })
        assertTrue(arranged32[1] is HomeFeedArrangementPlanner.ArrangedHomeItem.FeedEntry)
        assertTrue(arranged32[2] is HomeFeedArrangementPlanner.ArrangedHomeItem.FeedEntry)
        assertTrue(arranged32[3] is HomeFeedArrangementPlanner.ArrangedHomeItem.ShortsBlock)

        // Pattern 2: 5 Shorts -> 3 Long -> Repeat
        val arranged53 = HomeFeedArrangementPlanner.buildArrangedHomeFeed(
            shorts = shorts,
            feedEntries = longs,
            arrangementEnabled = true,
            shortsPerBlock = 5,
            longsPerBlock = 3,
            repeatEnabled = true
        )
        val shortBlocks53 = arranged53.filterIsInstance<HomeFeedArrangementPlanner.ArrangedHomeItem.ShortsBlock>()
        assertEquals(2, shortBlocks53.size)
        assertEquals(5, shortBlocks53[0].shorts.size)
        assertEquals(2, shortBlocks53[1].shorts.size)
        assertTrue(arranged53[0] is HomeFeedArrangementPlanner.ArrangedHomeItem.ShortsBlock)
        assertTrue(arranged53[1] is HomeFeedArrangementPlanner.ArrangedHomeItem.FeedEntry)
        assertTrue(arranged53[2] is HomeFeedArrangementPlanner.ArrangedHomeItem.FeedEntry)
        assertTrue(arranged53[3] is HomeFeedArrangementPlanner.ArrangedHomeItem.FeedEntry)
        assertTrue(arranged53[4] is HomeFeedArrangementPlanner.ArrangedHomeItem.ShortsBlock)

        // Pattern 3: arrangementEnabled = false -> single Shorts strip then all Longs
        val fallback = HomeFeedArrangementPlanner.buildArrangedHomeFeed(
            shorts = shorts,
            feedEntries = longs,
            arrangementEnabled = false,
            shortsPerBlock = 3,
            longsPerBlock = 2,
            repeatEnabled = true
        )
        assertEquals(1, fallback.filterIsInstance<HomeFeedArrangementPlanner.ArrangedHomeItem.ShortsBlock>().size)
        assertEquals(5, fallback.filterIsInstance<HomeFeedArrangementPlanner.ArrangedHomeItem.FeedEntry>().size)
    }

    @Test
    fun repository_owner_update_home_feed_arrangement_persists_and_blocks_non_owner() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = UserPreferencesDataStore(context)
            val repo = TuboxRepository(db.tuboxDao(), prefs, aiKeyStore = AiSecureKeyStore(context))

            val regularUser = repo.signInWithGoogleProfile("Creator", "creator_${System.nanoTime()}@gmail.com").getOrThrow()
            val denied = repo.ownerUpdateHomeFeedArrangement(
                actingUserId = regularUser.id,
                enabled = true,
                shortsCount = 5,
                longsCount = 3,
                repeatEnabled = true
            )
            assertTrue("Non-owner must be blocked by RBAC", denied.isFailure)

            val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
            val updated = repo.ownerUpdateHomeFeedArrangement(
                actingUserId = owner.id,
                enabled = true,
                shortsCount = 5,
                longsCount = 3,
                repeatEnabled = true
            ).getOrThrow()

            assertTrue(updated.homeFeedArrangementEnabled)
            assertEquals(5, updated.homeFeedShortsCount)
            assertEquals(3, updated.homeFeedLongsCount)
            assertTrue(updated.homeFeedRepeatEnabled)

            val reloaded = db.tuboxDao().observePlatformConfig().first()!!
            assertEquals(5, reloaded.homeFeedShortsCount)
            assertEquals(3, reloaded.homeFeedLongsCount)
        } finally {
            db.close()
        }
    }

    @Test
    fun channel_owner_home_page_removes_upload_button_and_displays_4_stats_and_quick_strip() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()

        runBlocking(Dispatchers.IO) {
            val owner = vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
            val dao = TuboxDatabase.getInstance(app).tuboxDao()
            val ch = ChannelEntity(
                id = "ch_dual_owner_$suffix",
                ownerUserId = owner.id,
                name = "Tech Bangla Pro",
                handle = "@TechBanglaPro",
                description = "Educational, tech, and creative content on YOU DVD.",
                phone = "+8801700001122",
                email = owner.email,
                category = "Tech",
                channelType = ChannelType.CREATOR,
                subscriberCount = 14500,
                isVerified = true,
                verificationStatus = ChannelVerificationStatus.VERIFIED,
                monetizationStatus = MonetizationStatus.APPROVED
            )
            dao.upsertChannel(ch)
            dao.upsertVideo(seedVideo("ch_vid_1_$suffix", ch.id, "Beautiful Nature in 4K Ultra HD", ContentType.LONG, 23_000L))
            dao.upsertVideo(seedVideo("ch_short_1_$suffix", ch.id, "Quick Tech Tip", ContentType.SHORT, 5_400L))
        }

        var monetizationClicked = false
        composeRule.setContent {
            TuboxTheme {
                ChannelPageScreen(
                    channelId = null,
                    vm = vm,
                    strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH),
                    onCreateChannel = {},
                    onOpenStudio = {},
                    onWatchVideo = {},
                    onOpenSignIn = {},
                    onMessageCreator = {},
                    onOpenMonetization = { monetizationClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Direct upload button must be completely removed from Channel Page
        assertEquals(0, composeRule.onAllNodesWithTag("my_channel_upload_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodes(hasText("Create / Upload")).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodes(hasText("Upload Video")).fetchSemanticsNodes().size)

        // 2. Stats row with 4 cards + Feed Arrangement pill + Your Videos
        composeRule.onNodeWithTag("channel_stats_row").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_stat_subscribers").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_stat_videos").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_stat_views").assertIsDisplayed()
        // 2. Stats row with 4 cards + strictly 2 owner action buttons (no sliding extra buttons) + Your Videos
        composeRule.onNodeWithTag("channel_stat_earnings").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_owner_action_row").assertIsDisplayed()
        composeRule.onNodeWithTag("customize_channel_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_page_open_studio_btn").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("channel_page_feed_arrangement_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("channel_page_open_settings_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("channel_page_open_payment_settings_btn").fetchSemanticsNodes().size)

        composeRule.onNodeWithTag("youtube_channel_page")
            .performScrollToNode(hasTestTag("channel_your_videos_view_all_btn"))
        composeRule.onNodeWithTag("channel_your_videos_view_all_btn").assertIsDisplayed()

        // 3. Scroll down to verify Owner quick strip & Monetization click navigation
        composeRule.onNodeWithTag("youtube_channel_page")
            .performScrollToNode(hasTestTag("channel_owner_quick_bar"))
        composeRule.onNodeWithTag("channel_quick_monetization_btn").performClick()
        assertTrue(monetizationClicked)
    }

    @Test
    fun general_user_home_screen_dynamically_updates_when_feed_arrangement_counts_change() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()
        var ownerId = ""

        runBlocking(Dispatchers.IO) {
            val owner = vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
            ownerId = owner.id
            val dao = TuboxDatabase.getInstance(app).tuboxDao()
            val ch = ChannelEntity(
                id = "ch_home_arr_$suffix",
                ownerUserId = owner.id,
                name = "Global Tech Pulse",
                phone = "+8801700009999",
                email = owner.email,
                category = "Tech",
                channelType = ChannelType.CREATOR,
                subscriberCount = 840
            )
            dao.upsertChannel(ch)
            (1..8).forEach { i ->
                dao.upsertVideo(seedVideo("arr_s_${i}_$suffix", ch.id, "Short Arr $i", ContentType.SHORT, 900_000_000L - i))
            }
            (1..5).forEach { i ->
                dao.upsertVideo(seedVideo("arr_l_${i}_$suffix", ch.id, "Long Arr $i", ContentType.LONG, 900_000_000L - i))
            }
            vm.repository.ownerUpdateHomeFeedArrangement(
                actingUserId = ownerId,
                enabled = true,
                shortsCount = 3,
                longsCount = 2,
                repeatEnabled = true
            ).getOrThrow()
        }

        composeRule.setContent {
            TuboxTheme {
                HomeScreen(
                    vm = vm,
                    strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH),
                    onWatchVideo = {},
                    onOpenSignIn = {},
                    onOpenShorts = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Default 3 Shorts -> 2 Long -> Repeating block_1 and block_2 reachable on scroll
        composeRule.onNodeWithTag("home_shorts_section").assertIsDisplayed()
        composeRule.onNodeWithTag("home_feed_lazy_column")
            .performScrollToNode(hasTestTag("home_shorts_section_1"))
        composeRule.onNodeWithTag("home_shorts_section_1").assertIsDisplayed()
        composeRule.onNodeWithTag("home_feed_lazy_column")
            .performScrollToNode(hasTestTag("home_shorts_section_2"))
        composeRule.onNodeWithTag("home_shorts_section_2").assertIsDisplayed()

        // Dynamically change to 5 Shorts -> 3 Long: scroll back to block 0 and verify 4th short moved into block 0 row
        runBlocking(Dispatchers.IO) {
            vm.repository.ownerUpdateHomeFeedArrangement(
                actingUserId = ownerId,
                enabled = true,
                shortsCount = 5,
                longsCount = 3,
                repeatEnabled = true
            ).getOrThrow()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_feed_lazy_column")
            .performScrollToNode(hasTestTag("home_shorts_section"))
        composeRule.onNodeWithTag("home_shorts_lazy_row")
            .performScrollToNode(hasTestTag("home_short_card_arr_s_4_$suffix"))
        composeRule.onNodeWithTag("home_short_card_arr_s_4_$suffix").assertIsDisplayed()
    }
}
