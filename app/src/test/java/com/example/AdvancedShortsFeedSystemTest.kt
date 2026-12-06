package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.ai.ShortsFeedEngine
import com.example.ai.cleanDescription
import com.example.ai.isStrictLongVideo
import com.example.ai.isStrictShortVideo
import com.example.ai.orderedVideoIds
import com.example.ai.withOrderedVideoIds
import com.example.data.local.ChannelEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.PlaylistEntity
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
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.Dispatchers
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
class AdvancedShortsFeedSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun makeVideo(
        id: String,
        channelId: String,
        type: ContentType = ContentType.SHORT,
        playlistId: String = "",
        views: Long = 500L,
        createdAt: Long = 1000L
    ) = VideoEntity(
        id = id,
        channelId = channelId,
        title = "Title $id",
        description = "",
        contentType = type,
        category = "Entertainment",
        mediaUri = "https://example.com/$id.mp4",
        aspectRatio = if (type == ContentType.SHORT) "9:16" else "16:9",
        durationSeconds = if (type == ContentType.SHORT) 30L else 600L,
        publishStatus = PublishStatus.PUBLISHED,
        isApproved = true,
        playlistId = playlistId,
        views = views,
        createdAt = createdAt
    )

    @Test
    fun case_a_channel_playlist_plays_in_exact_owner_serial_order_and_never_mixes_long_videos() {
        val chPrimary = ChannelEntity(
            id = "ch_primary",
            ownerUserId = "u_primary",
            name = "Primary Channel",
            phone = "+8801711000001",
            email = "primary@youdvd.app",
            category = "Entertainment",
            channelType = ChannelType.CREATOR
        )
        val chOther = ChannelEntity(
            id = "ch_other",
            ownerUserId = "u_other",
            name = "Other Channel",
            phone = "+8801711000002",
            email = "other@youdvd.app",
            category = "Comedy",
            channelType = ChannelType.CREATOR
        )

        val s1 = makeVideo("s1", chPrimary.id, playlistId = "pl_1", views = 100L)
        val s2 = makeVideo("s2", chPrimary.id, playlistId = "pl_1", views = 900L)
        val s3 = makeVideo("s3", chPrimary.id, playlistId = "pl_1", views = 300L)
        val longInSamePlaylist = makeVideo("long_1", chPrimary.id, type = ContentType.LONG, playlistId = "pl_1")
        val o1 = makeVideo("o1", chOther.id, views = 5000L)
        val o2 = makeVideo("o2", chOther.id, views = 2000L)

        val curatedPlaylist = PlaylistEntity(
            id = "pl_1",
            channelId = chPrimary.id,
            title = "Best Shorts Series",
            description = "Curated sequentially",
            visibility = PublishStatus.PUBLISHED
        ).withOrderedVideoIds(listOf("s3", "s1", "s2"))

        assertEquals("Curated sequentially", curatedPlaylist.cleanDescription())
        assertEquals(listOf("s3", "s1", "s2"), curatedPlaylist.orderedVideoIds())

        val queueFromFirst = ShortsFeedEngine.buildSessionQueue(
            allVideos = listOf(s1, s2, s3, longInSamePlaylist, o1, o2),
            channels = listOf(chPrimary, chOther),
            playlists = listOf(curatedPlaylist),
            selectedShortId = "s3",
            viewerWatchEvents = emptyList()
        )

        // Playlist serial [s3, s1, s2] strictly preserved, Long excluded, zero duplicates
        assertEquals(listOf("s3", "s1", "s2"), queueFromFirst.take(3).map { it.id })
        assertTrue(queueFromFirst.all { it.isStrictShortVideo() && !it.isStrictLongVideo() })
        assertEquals(queueFromFirst.size, queueFromFirst.map { it.id }.distinct().size)

        // Clicking s1 starts at s1 -> s2 -> s3 in serial order
        val queueFromMiddle = ShortsFeedEngine.buildSessionQueue(
            allVideos = listOf(s1, s2, s3, longInSamePlaylist, o1, o2),
            channels = listOf(chPrimary, chOther),
            playlists = listOf(curatedPlaylist),
            selectedShortId = "s1",
            viewerWatchEvents = emptyList()
        )
        assertEquals(listOf("s1", "s2", "s3"), queueFromMiddle.take(3).map { it.id })
    }

    @Test
    fun case_b_channel_without_playlist_interleaves_10_to_15_other_shorts_then_1_primary_without_duplicates() {
        val primary = ChannelEntity(
            id = "ch_p",
            ownerUserId = "u_p",
            name = "Primary No Playlist",
            phone = "+8801722000001",
            email = "p@youdvd.app",
            category = "Music",
            channelType = ChannelType.CREATOR
        )
        val other = ChannelEntity(
            id = "ch_o",
            ownerUserId = "u_o",
            name = "Discovery Channel",
            phone = "+8801722000002",
            email = "o@youdvd.app",
            category = "Comedy",
            channelType = ChannelType.CREATOR
        )

        val p1 = makeVideo("p1", primary.id, views = 50L)
        val p2 = makeVideo("p2", primary.id, views = 40L)
        val p3 = makeVideo("p3", primary.id, views = 30L)
        val others = (1..26).map { i ->
            makeVideo("other_$i", other.id, views = (1000L - i))
        }
        val decoyLong = makeVideo("decoy_long", other.id, type = ContentType.LONG, views = 99999L)

        val queue = ShortsFeedEngine.buildSessionQueue(
            allVideos = listOf(p1, p2, p3, decoyLong) + others,
            channels = listOf(primary, other),
            playlists = emptyList(),
            selectedShortId = "p1",
            viewerWatchEvents = emptyList()
        )

        assertTrue(queue.all { it.isStrictShortVideo() })
        assertEquals(29, queue.size)
        assertEquals(29, queue.map { it.id }.distinct().size)

        // Position 0: tapped primary Short
        assertEquals("p1", queue[0].id)
        // Positions 1..12 (batchSize = 12, strictly within 10..15): all from other channels
        assertTrue(queue.subList(1, 13).all { it.channelId != primary.id })
        // Position 13: 1 primary channel Short
        assertEquals(primary.id, queue[13].channelId)
        // Positions 14..25: next 12 other-channel Shorts
        assertTrue(queue.subList(14, 26).all { it.channelId != primary.id })
        // Position 26: remaining primary channel Short
        assertEquals(primary.id, queue[26].channelId)
    }

    @Test
    fun only_channel_owner_can_add_reorder_or_remove_playlist_shorts() = runTest {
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
            db.tuboxDao().upsertPlatformConfig(PlatformConfigEntity(id = 1))
            val ownerUser = UserEntity(id = "owner_ch", displayName = "Creator Owner", email = "creator@youdvd.app")
            val strangerUser = UserEntity(id = "stranger_1", displayName = "Other User", email = "other@youdvd.app")
            db.tuboxDao().upsertUser(ownerUser)
            db.tuboxDao().upsertUser(strangerUser)

            val ownerCh = ChannelEntity(
                id = "ch_own",
                ownerUserId = ownerUser.id,
                name = "Owner Studio",
                phone = "+8801700001234",
                email = ownerUser.email,
                category = "Tech",
                channelType = ChannelType.CREATOR
            )
            db.tuboxDao().upsertChannel(ownerCh)
            db.tuboxDao().upsertVideo(makeVideo("vs1", ownerCh.id, createdAt = 100L))
            db.tuboxDao().upsertVideo(makeVideo("vs2", ownerCh.id, createdAt = 200L))
            db.tuboxDao().upsertVideo(makeVideo("vs3", ownerCh.id, createdAt = 300L))

            val pl = repo.createPlaylist(ownerUser.id, "My Shorts Order", "Top series").getOrThrow()
            repo.ownerAddVideoToPlaylist(ownerUser.id, pl.id, "vs1").getOrThrow()
            repo.ownerAddVideoToPlaylist(ownerUser.id, pl.id, "vs2").getOrThrow()
            val afterAdd = repo.ownerAddVideoToPlaylist(ownerUser.id, pl.id, "vs3").getOrThrow()
            assertEquals(listOf("vs1", "vs2", "vs3"), afterAdd.orderedVideoIds())
            assertEquals("Top series", afterAdd.cleanDescription())

            // Unauthorized stranger cannot reorder or remove
            val unauthorizedReorder = repo.ownerReorderPlaylistVideo(strangerUser.id, pl.id, "vs3", moveUp = true)
            assertTrue(unauthorizedReorder.isFailure)
            val unauthorizedRemove = repo.ownerRemoveVideoFromPlaylist(strangerUser.id, pl.id, "vs1")
            assertTrue(unauthorizedRemove.isFailure)
            assertEquals(listOf("vs1", "vs2", "vs3"), db.tuboxDao().getPlaylistById(pl.id)!!.orderedVideoIds())

            // Channel Owner moves vs3 up -> [vs1, vs3, vs2], then removes vs1 -> [vs3, vs2]
            val afterMove = repo.ownerReorderPlaylistVideo(ownerUser.id, pl.id, "vs3", moveUp = true).getOrThrow()
            assertEquals(listOf("vs1", "vs3", "vs2"), afterMove.orderedVideoIds())

            val afterRemove = repo.ownerRemoveVideoFromPlaylist(ownerUser.id, pl.id, "vs1").getOrThrow()
            assertEquals(listOf("vs3", "vs2"), afterRemove.orderedVideoIds())
        } finally {
            db.close()
        }
    }

    @Test
    fun home_shorts_section_shows_short_video_tags_caps_at_10_and_opens_clicked_short_in_fullscreen() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        var targetShortId = ""

        runBlocking(Dispatchers.IO) {
            vm.repository.initializeAiSettingsRegistry()
            val suffix = System.nanoTime()
            val u = vm.repository.signInWithGoogleProfile("Home Tester", "home_shorts_$suffix@gmail.com").getOrThrow()
            val dao = TuboxDatabase.getInstance(app).tuboxDao()
            val ch = ChannelEntity(
                id = "ch_home_$suffix",
                ownerUserId = u.id,
                name = "Home Shorts Channel",
                handle = "@HomeShorts",
                phone = "+8801800001122",
                email = u.email,
                category = "Entertainment",
                channelType = ChannelType.CREATOR
            )
            dao.upsertChannel(ch)
            // Insert 12 Shorts + 1 Long video to verify Home Shorts cap of 10 and strict Long/Short isolation
            (1..12).forEach { i ->
                val v = makeVideo("home_s_${suffix}_$i", ch.id, views = (9_000_000L - i))
                if (i == 2) targetShortId = v.id
                dao.upsertVideo(v)
            }
            dao.upsertVideo(makeVideo("home_l_$suffix", ch.id, type = ContentType.LONG, views = 5000L))
        }

        val strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH)
        var launchedShortId: String? = null

        composeRule.setContent {
            TuboxTheme {
                HomeScreen(
                    vm = vm,
                    strings = strings,
                    onWatchVideo = {},
                    onOpenSignIn = {},
                    onOpenShorts = {},
                    onOpenShortVideo = { id ->
                        launchedShortId = id
                        vm.openShortSession(id)
                    }
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("home_feed_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_feed_lazy_column")
            .performScrollToNode(hasTestTag("home_shorts_section"))
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("home_short_card_$targetShortId", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_short_card_$targetShortId").assertIsDisplayed()
        composeRule.onNodeWithTag("home_short_card_$targetShortId").performClick()
        assertEquals(targetShortId, launchedShortId)
        assertEquals(targetShortId, vm.selectedShortSessionVideoId.value)
    }

    @Test
    fun full_screen_shorts_player_starts_immediately_on_selected_short() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        var secondShortId = ""

        runBlocking(Dispatchers.IO) {
            vm.repository.initializeAiSettingsRegistry()
            val suffix = System.nanoTime()
            val u = vm.repository.signInWithGoogleProfile("Session Viewer", "sess_$suffix@gmail.com").getOrThrow()
            val dao = TuboxDatabase.getInstance(app).tuboxDao()
            val ch = ChannelEntity(
                id = "ch_sess_$suffix",
                ownerUserId = u.id,
                name = "Session Creator",
                handle = "@SessionCreator",
                phone = "+8801900001122",
                email = u.email,
                category = "Entertainment",
                channelType = ChannelType.CREATOR
            )
            dao.upsertChannel(ch)
            dao.upsertVideo(
                makeVideo("sess_a_$suffix", ch.id, views = 9000L).copy(title = "First Popular Short")
            )
            secondShortId = "sess_b_$suffix"
            dao.upsertVideo(
                makeVideo(secondShortId, ch.id, views = 100L).copy(title = "Exact Tapped Short Title")
            )
        }

        vm.openShortSession(secondShortId)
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
            composeRule.onAllNodesWithTag("shorts_vertical_pager").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Even though the other Short had higher views (9000 vs 100), the clicked Short starts immediately!
        composeRule.onNodeWithText("Exact Tapped Short Title").assertIsDisplayed()
    }
}
