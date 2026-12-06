package com.example

import androidx.room.Database
import com.example.data.local.*
import com.example.live.*
import com.example.localization.LiveAndHomeLocalization
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Pure-JVM unit tests verifying Multi-Guest Live (1..10 participants), independent Owner Single/Multi-Guest
 * gates, multi-channel unified card deduplication, Long Video active-live exclusion, Host/Guest/Viewer
 * permissions, WebRTC SFU simulcast/reconnect signaling, localization, and DB schema v27 migration.
 */
class MultiGuestLiveSystemUnitTest {

    private val now = 1_760_000_000_000L

    private fun channel(id: String, name: String, subs: Int = 500_000) = ChannelEntity(
        id = id,
        ownerUserId = "u_$id",
        name = name,
        handle = "@$id",
        phone = "01700000000",
        email = "$id@youdvd.app",
        category = "Technology",
        channelType = ChannelType.CREATOR,
        description = "$name official",
        subscriberCount = subs,
        isApproved = true
    )

    private fun multiBroadcast(
        id: String = "live_1",
        isActive: Boolean = true,
        maxParticipants: Int = 10,
        liveMode: String = "MULTI_GUEST",
        savedVideoId: String? = null
    ) = LiveBroadcastEntity(
        id = id,
        channelId = "ch_host",
        channelName = "Jabed Kawsar",
        title = "সবার জন্য প্রযুক্তি ও উন্নয়ন আলোচনা",
        category = "Technology",
        isActive = isActive,
        viewerCount = 542,
        peakViewers = 600,
        startedAt = now - 755_000L,
        endedAt = if (isActive) null else now,
        savedVideoId = savedVideoId,
        liveMode = liveMode,
        maxParticipants = maxParticipants,
        hostUserId = "u_ch_host",
        participantChannelIdsCsv = (1..9).joinToString(",") { "ch_g$it" }
    )

    @Test
    fun participant_limit_policy_enforces_1_to_10_range_and_guest_capacity() {
        assertEquals(1, ParticipantLimitPolicy.clampLimit(0))
        assertEquals(1, ParticipantLimitPolicy.clampLimit(-5))
        assertEquals(10, ParticipantLimitPolicy.clampLimit(10))
        assertEquals(10, ParticipantLimitPolicy.clampLimit(15))

        assertEquals(0, ParticipantLimitPolicy.maxGuestsForLimit(1))
        assertEquals(9, ParticipantLimitPolicy.maxGuestsForLimit(10))
        assertFalse(ParticipantLimitPolicy.isMultiGuestMode(1))
        assertTrue(ParticipantLimitPolicy.isMultiGuestMode(2))
        assertTrue(ParticipantLimitPolicy.isMultiGuestMode(10))

        // Host chose limit = 4 (max 3 guests)
        assertTrue(ParticipantLimitPolicy.canInviteMore(selectedLimit = 4, activeGuestCount = 1, pendingInvitationCount = 1, newInvitesCount = 1))
        assertFalse(ParticipantLimitPolicy.canInviteMore(selectedLimit = 4, activeGuestCount = 2, pendingInvitationCount = 1, newInvitesCount = 1))
        assertFalse(ParticipantLimitPolicy.canInviteMore(selectedLimit = 1, activeGuestCount = 0, pendingInvitationCount = 0, newInvitesCount = 1))

        assertTrue(ParticipantLimitPolicy.canAcceptGuest(selectedLimit = 10, activeGuestCount = 8))
        assertFalse(ParticipantLimitPolicy.canAcceptGuest(selectedLimit = 10, activeGuestCount = 9))
    }

    @Test
    fun owner_panel_single_and_multi_guest_live_toggles_operate_independently() {
        val bothOn = PlatformConfigEntity(liveStreamingEnabled = true, singleLiveEnabled = true, multiGuestLiveEnabled = true)
        assertTrue(LiveFeatureGate.isAnyLiveEnabled(bothOn))
        assertTrue(LiveFeatureGate.canStartBroadcast(bothOn, 1))
        assertTrue(LiveFeatureGate.canStartBroadcast(bothOn, 10))

        // Disable Multi-Guest only -> Single Live MUST stay enabled
        val onlySingle = bothOn.copy(multiGuestLiveEnabled = false)
        assertTrue(LiveFeatureGate.isAnyLiveEnabled(onlySingle))
        assertTrue(LiveFeatureGate.isSingleLiveAllowed(onlySingle))
        assertFalse(LiveFeatureGate.isMultiGuestLiveAllowed(onlySingle))
        assertTrue(LiveFeatureGate.canStartBroadcast(onlySingle, 1))
        assertFalse(LiveFeatureGate.canStartBroadcast(onlySingle, 2))

        // Disable Single Live only -> Multi-Guest MUST stay enabled
        val onlyMulti = bothOn.copy(singleLiveEnabled = false)
        assertTrue(LiveFeatureGate.isAnyLiveEnabled(onlyMulti))
        assertFalse(LiveFeatureGate.isSingleLiveAllowed(onlyMulti))
        assertTrue(LiveFeatureGate.isMultiGuestLiveAllowed(onlyMulti))
        assertFalse(LiveFeatureGate.canStartBroadcast(onlyMulti, 1))
        assertTrue(LiveFeatureGate.canStartBroadcast(onlyMulti, 5))

        // Master OFF disables everything
        val masterOff = bothOn.copy(liveStreamingEnabled = false)
        assertFalse(LiveFeatureGate.isAnyLiveEnabled(masterOff))
        assertFalse(LiveFeatureGate.canStartBroadcast(masterOff, 1))
        assertFalse(LiveFeatureGate.canStartBroadcast(masterOff, 10))
    }

    @Test
    fun multi_channel_distribution_renders_single_deduplicated_joint_card_across_10_channels() {
        val host = channel("ch_host", "Tech BD", 1_200_000)
        val guests = listOf(
            channel("ch_g1", "Islamic TV", 980_000),
            channel("ch_g2", "Bangla 24", 1_100_000),
            channel("ch_g3", "YouTube Tips", 750_000),
            channel("ch_g4", "Dulal Bhai", 720_000),
            channel("ch_g5", "Riyad Tech"),
            channel("ch_g6", "Shaila Studio"),
            channel("ch_g7", "Hasan Show"),
            channel("ch_g8", "Arif News"),
            channel("ch_g9", "Nusrat Media")
        )
        val allChannels = listOf(host) + guests
        val b = multiBroadcast(id = "live_10", isActive = true)
        val distributions = allChannels.mapIndexed { idx, ch ->
            LiveChannelDistributionEntity(
                id = "dist_${ch.id}",
                broadcastId = b.id,
                channelId = ch.id,
                isHost = idx == 0
            )
        }
        val participants = allChannels.mapIndexed { idx, ch ->
            LiveParticipantEntity(
                id = "part_${ch.id}",
                broadcastId = b.id,
                channelId = ch.id,
                userId = ch.ownerUserId,
                channelName = ch.name,
                channelAvatar = ch.avatarUri,
                role = if (idx == 0) "HOST" else "GUEST",
                connectionStatus = "CONNECTED"
            )
        }

        val cards = LiveDistributionPlanner.buildActiveJointLiveCards(
            broadcasts = listOf(b),
            distributions = distributions,
            participants = participants,
            channels = allChannels,
            config = PlatformConfigEntity()
        )

        // Strictly ONE unified card for 10 participating channels
        assertEquals(1, cards.size)
        val card = cards.single()
        assertEquals(10, card.participantCount)
        assertTrue(card.isMultiGuest)
        assertEquals("Tech BD, Islamic TV + 8 Channels", card.formattedParticipatingChannelsLabel(isBn = false))
        assertEquals("10 জন", card.participantCountBadgeLabel(isBn = true))

        // Subscriber following 5 of the co-hosts still sees strictly ONE unified card
        val subFeedCards = LiveDistributionPlanner.filterForSubscribedChannels(
            jointCards = cards,
            subscribedChannelIds = setOf("ch_g1", "ch_g2", "ch_g5", "ch_g8")
        )
        assertEquals(1, subFeedCards.size)

        // Channel Live Tab includes the joint stream for every participating guest channel
        val guestChannelLives = LiveDistributionPlanner.filterBroadcastsForChannel(
            channelId = "ch_g7",
            broadcasts = listOf(b),
            distributions = distributions
        )
        assertEquals(1, guestChannelLives.size)

        // Ending the broadcast removes it from LIVE NOW immediately
        val endedCards = LiveDistributionPlanner.buildActiveJointLiveCards(
            broadcasts = listOf(b.copy(isActive = false, endedAt = now)),
            distributions = distributions,
            participants = participants,
            channels = allChannels,
            config = PlatformConfigEntity()
        )
        assertTrue(endedCards.isEmpty())
    }

    @Test
    fun long_videos_strictly_exclude_active_live_streams_and_unapproved_replays() {
        val activeReplay = VideoEntity(
            id = "vid_active_live",
            channelId = "ch_host",
            title = "Live Stream Temp Replay",
            description = "Active live temp replay",
            contentType = ContentType.LONG,
            category = "Technology",
            mediaUri = "https://example.com/live_temp.mp4",
            isApproved = true,
            publishStatus = PublishStatus.PUBLISHED
        )
        val pendingReplay = VideoEntity(
            id = "vid_pending_replay",
            channelId = "ch_host",
            title = "Ended Live Awaiting Owner Approval",
            description = "Pending replay",
            contentType = ContentType.LONG,
            category = "Technology",
            mediaUri = "https://example.com/live_pending.mp4",
            isApproved = false,
            publishStatus = PublishStatus.DRAFT
        )
        val approvedLong = VideoEntity(
            id = "vid_normal_long",
            channelId = "ch_host",
            title = "AI এর ভবিষ্যৎ",
            description = "Approved long video",
            contentType = ContentType.LONG,
            category = "Technology",
            mediaUri = "https://example.com/ai_future.mp4",
            isApproved = true,
            publishStatus = PublishStatus.PUBLISHED
        )

        val live = multiBroadcast(id = "live_active", isActive = true, savedVideoId = "vid_active_live")
        val filtered = LiveDistributionPlanner.filterPublicLongVideosExcludingActiveLive(
            videos = listOf(activeReplay, pendingReplay, approvedLong),
            activeBroadcasts = listOf(live),
            nowMs = now
        )

        assertEquals(listOf("vid_normal_long"), filtered.map { it.id })
    }

    @Test
    fun role_permission_matrix_separates_host_guest_and_viewer_capabilities() {
        // Host controls room & cannot leave orphan stream (uses END_LIVE)
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.HOST, LiveControlAction.INVITE_GUEST))
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.HOST, LiveControlAction.REMOVE_GUEST))
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.HOST, LiveControlAction.MUTE_OTHER_PARTICIPANT, targetIsSelf = false))
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.HOST, LiveControlAction.UPDATE_LIVE_SETTINGS))
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.HOST, LiveControlAction.END_LIVE))
        assertFalse(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.HOST, LiveControlAction.LEAVE_LIVE))

        // Guest controls only own mic/cam/share/leave/chat
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.GUEST, LiveControlAction.TOGGLE_OWN_MIC, targetIsSelf = true))
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.GUEST, LiveControlAction.TOGGLE_OWN_CAMERA, targetIsSelf = true))
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.GUEST, LiveControlAction.TOGGLE_OWN_SCREEN_SHARE, targetIsSelf = true))
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.GUEST, LiveControlAction.LEAVE_LIVE, targetIsSelf = true))
        assertFalse(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.GUEST, LiveControlAction.INVITE_GUEST))
        assertFalse(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.GUEST, LiveControlAction.REMOVE_GUEST))
        assertFalse(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.GUEST, LiveControlAction.END_LIVE))
        assertFalse(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.GUEST, LiveControlAction.MUTE_OTHER_PARTICIPANT, targetIsSelf = false))

        // Viewer can only chat & leave
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.VIEWER, LiveControlAction.SEND_CHAT))
        assertTrue(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.VIEWER, LiveControlAction.LEAVE_LIVE))
        assertFalse(LiveRolePermissionMatrix.isAllowed(LiveParticipantRole.VIEWER, LiveControlAction.TOGGLE_OWN_CAMERA))
    }

    @Test
    fun webrtc_sfu_coordinator_scales_simulcast_and_exponential_reconnect_backoff() {
        val sfu = WebRtcSfuSignalingCoordinator()

        assertEquals(SfuQualityLayer.HIGH_1080P, sfu.selectSimulcastLayer(1))
        assertEquals(SfuQualityLayer.HD_720P, sfu.selectSimulcastLayer(2))
        assertEquals(SfuQualityLayer.MEDIUM_540P, sfu.selectSimulcastLayer(4))
        assertEquals(SfuQualityLayer.LOW_360P, sfu.selectSimulcastLayer(10))
        assertEquals(SfuQualityLayer.LOW_360P, sfu.selectSimulcastLayer(1, networkSaveMode = true))

        assertEquals(1000L, sfu.computeReconnectBackoffMs(0))
        assertEquals(2000L, sfu.computeReconnectBackoffMs(1))
        assertEquals(4000L, sfu.computeReconnectBackoffMs(2))
        assertEquals(8000L, sfu.computeReconnectBackoffMs(3))
        assertEquals(15000L, sfu.computeReconnectBackoffMs(4))
        assertEquals(15000L, sfu.computeReconnectBackoffMs(9))

        val offer = sfu.buildOfferPayloadJson("part_host", SfuQualityLayer.LOW_360P)
        assertTrue(offer.contains("\"sdpType\":\"offer\""))
        assertTrue(offer.contains("\"simulcastLayer\":\"LOW_360P\""))

        val drop = sfu.simulateOrHandleConnectionDrop(attempt = 1)
        assertEquals("RECONNECTING", drop.signalingState)
        assertEquals(2000L, drop.lastReconnectDelayMs)

        val restored = sfu.markReconnected(activeParticipants = 8)
        assertEquals("CONNECTED", restored.signalingState)
        assertEquals(SfuQualityLayer.LOW_360P, restored.recommendedQualityLayer)
    }

    @Test
    fun participating_channel_aggregation_includes_host_and_all_guests_for_search_and_distribution() {
        val host = channel("ch_host", "Tech BD")
        val guest = channel("ch_g1", "Islamic TV")
        val live = multiBroadcast(id = "live_search_1", isActive = true)
        val dist = listOf(
            LiveChannelDistributionEntity(id = "d1", broadcastId = live.id, channelId = host.id, isHost = true),
            LiveChannelDistributionEntity(id = "d2", broadcastId = live.id, channelId = guest.id, isHost = false)
        )
        val ids = LiveDistributionPlanner.participatingChannelIdsForBroadcast(
            broadcast = live,
            distributions = dist,
            participants = emptyList()
        )
        assertTrue("ch_host" in ids)
        assertTrue("ch_g1" in ids)
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test
    fun localization_and_database_v27_migration_are_configured() {
        val bn = LiveAndHomeLocalization.forLanguage(AppLanguage.BENGALI)
        val en = LiveAndHomeLocalization.forLanguage(AppLanguage.ENGLISH)
        assertEquals("লাইভ", bn.navLive)
        assertEquals("লাইব্রেরি", bn.navLibrary)
        assertEquals("আমার প্রোফাইল", bn.navMyProfile)
        assertEquals("Live", en.navLive)
        assertEquals("Library", en.navLibrary)
        assertEquals("My Profile", en.navMyProfile)

        assertEquals("library", TuboxRoute.LIBRARY.route)
        assertNotNull(TuboxDatabase.MIGRATION_26_27)
        assertEquals(26, TuboxDatabase.MIGRATION_26_27.startVersion)
        assertEquals(27, TuboxDatabase.MIGRATION_26_27.endVersion)
        assertNotNull(TuboxDatabase.MIGRATION_27_28)
        assertEquals(27, TuboxDatabase.MIGRATION_27_28.startVersion)
        assertEquals(28, TuboxDatabase.MIGRATION_27_28.endVersion)
    }

    private fun longVideo(id: String, title: String = "Long $id") = VideoEntity(
        id = id,
        channelId = "ch_host",
        title = title,
        description = "Long description",
        contentType = ContentType.LONG,
        category = "Tech",
        mediaUri = "https://example.com/$id.mp4",
        isApproved = true,
        publishStatus = PublishStatus.PUBLISHED
    )

    private fun jointCard(
        id: String,
        isActive: Boolean = true,
        approvedForHome: Boolean = true,
        startedOffsetMs: Long = 1_000L
    ): JointLiveCardModel {
        val b = multiBroadcast(id = id, isActive = isActive).copy(
            startedAt = now - startedOffsetMs,
            isApprovedForHomeFeed = approvedForHome
        )
        return JointLiveCardModel(
            broadcast = b,
            participatingChannelIds = listOf("ch_host"),
            participatingChannels = listOf(channel("ch_host", "Tech BD")),
            activeParticipants = emptyList(),
            isMultiGuest = false,
            participantCount = 1,
            viewerCount = b.viewerCount
        )
    }

    @Test
    fun home_live_feed_interleaves_active_lives_by_owner_frequency_without_duplicates() {
        val longs = (1..5).map { longVideo("v$it") }
        val lives = listOf(
            jointCard("live_a", isActive = true, startedOffsetMs = 10_000L),
            jointCard("live_b", isActive = true, startedOffsetMs = 20_000L),
            jointCard("live_a", isActive = true, startedOffsetMs = 10_000L), // duplicate must be ignored
            jointCard("live_ended", isActive = false) // ended must never appear
        )

        // Default interval = 2 -> Long 1, Long 2, Live A, Long 3, Long 4, Live B, Long 5
        val defaultFeed = LiveDistributionPlanner.interleaveActiveLivesInLongFeed(
            longVideos = longs,
            activeJointLiveCards = lives,
            config = PlatformConfigEntity(homeLiveFeedEnabled = true, homeLiveFeedFrequency = 2)
        )
        val keys = defaultFeed.map {
            when (it) {
                is LiveDistributionPlanner.HomeFeedEntry.LongVideoItem -> it.video.id
                is LiveDistributionPlanner.HomeFeedEntry.LiveBroadcastItem -> it.card.broadcast.id
            }
        }
        assertEquals(listOf("v1", "v2", "live_a", "v3", "v4", "live_b", "v5"), keys)

        // Custom frequency = 3 -> Long 1, Long 2, Long 3, Live A, Long 4, Long 5
        val freq3Feed = LiveDistributionPlanner.interleaveActiveLivesInLongFeed(
            longVideos = longs,
            activeJointLiveCards = lives,
            config = PlatformConfigEntity(homeLiveFeedEnabled = true, homeLiveFeedFrequency = 3)
        )
        val keysFreq3 = freq3Feed.map {
            when (it) {
                is LiveDistributionPlanner.HomeFeedEntry.LongVideoItem -> it.video.id
                is LiveDistributionPlanner.HomeFeedEntry.LiveBroadcastItem -> it.card.broadcast.id
            }
        }
        assertEquals(listOf("v1", "v2", "v3", "live_a", "v4", "v5"), keysFreq3)

        // TOP_FIRST placement -> Live A, Long 1, Long 2, Live B, Long 3, Long 4, Long 5
        val topFirstFeed = LiveDistributionPlanner.interleaveActiveLivesInLongFeed(
            longVideos = longs,
            activeJointLiveCards = lives,
            config = PlatformConfigEntity(
                homeLiveFeedEnabled = true,
                homeLiveFeedFrequency = 2,
                homeLiveFeedPlacementMode = "TOP_FIRST"
            )
        )
        val keysTop = topFirstFeed.map {
            when (it) {
                is LiveDistributionPlanner.HomeFeedEntry.LongVideoItem -> it.video.id
                is LiveDistributionPlanner.HomeFeedEntry.LiveBroadcastItem -> it.card.broadcast.id
            }
        }
        assertEquals(listOf("live_a", "v1", "v2", "live_b", "v3", "v4", "v5"), keysTop)
    }

    @Test
    fun home_live_feed_respects_owner_toggle_and_approval_permission() {
        val longs = (1..3).map { longVideo("v$it") }
        val lives = listOf(
            jointCard("live_approved", isActive = true, approvedForHome = true),
            jointCard("live_pending", isActive = true, approvedForHome = false)
        )

        // Owner OFF -> strictly only Long Videos
        val disabledFeed = LiveDistributionPlanner.interleaveActiveLivesInLongFeed(
            longVideos = longs,
            activeJointLiveCards = lives,
            config = PlatformConfigEntity(homeLiveFeedEnabled = false)
        )
        assertTrue(disabledFeed.all { it is LiveDistributionPlanner.HomeFeedEntry.LongVideoItem })
        assertEquals(3, disabledFeed.size)

        // Approval required -> only live_approved is shown
        val approvalFeed = LiveDistributionPlanner.interleaveActiveLivesInLongFeed(
            longVideos = longs,
            activeJointLiveCards = lives,
            config = PlatformConfigEntity(
                homeLiveFeedEnabled = true,
                homeLiveFeedFrequency = 2,
                homeLiveFeedApprovalRequired = true
            )
        )
        val liveIds = approvalFeed.filterIsInstance<LiveDistributionPlanner.HomeFeedEntry.LiveBroadcastItem>()
            .map { it.card.broadcast.id }
        assertEquals(listOf("live_approved"), liveIds)
    }
}
