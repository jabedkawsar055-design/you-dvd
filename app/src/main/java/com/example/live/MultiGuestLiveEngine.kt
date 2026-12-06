package com.example.live

import com.example.data.local.ChannelEntity
import com.example.data.local.LiveBroadcastEntity
import com.example.data.local.LiveChannelDistributionEntity
import com.example.data.local.LiveInvitationEntity
import com.example.data.local.LiveParticipantEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.VideoEntity
import com.example.model.PublishStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

enum class LiveBroadcastMode(val code: String) {
    SINGLE("SINGLE"),
    MULTI_GUEST("MULTI_GUEST");

    companion object {
        fun fromCode(raw: String): LiveBroadcastMode =
            entries.firstOrNull { it.code.equals(raw.trim(), ignoreCase = true) } ?: SINGLE
    }
}

enum class LiveParticipantRole(val code: String) {
    HOST("HOST"),
    GUEST("GUEST"),
    VIEWER("VIEWER");

    companion object {
        fun fromCode(raw: String): LiveParticipantRole =
            entries.firstOrNull { it.code.equals(raw.trim(), ignoreCase = true) } ?: VIEWER
    }
}

enum class ParticipantConnectionStatus(val code: String) {
    CONNECTING("CONNECTING"),
    CONNECTED("CONNECTED"),
    RECONNECTING("RECONNECTING"),
    DISCONNECTED("DISCONNECTED");

    companion object {
        fun fromCode(raw: String): ParticipantConnectionStatus =
            entries.firstOrNull { it.code.equals(raw.trim(), ignoreCase = true) } ?: CONNECTING
    }
}

enum class SfuQualityLayer(val code: String, val maxHeightPx: Int, val targetBitrateKbps: Int) {
    HIGH_1080P("HIGH_1080P", 1080, 4200),
    HD_720P("HD_720P", 720, 2500),
    MEDIUM_540P("MEDIUM_540P", 540, 1400),
    LOW_360P("LOW_360P", 360, 750)
}

enum class LiveControlAction {
    INVITE_GUEST,
    REMOVE_GUEST,
    TOGGLE_OWN_MIC,
    TOGGLE_OWN_CAMERA,
    TOGGLE_OWN_SCREEN_SHARE,
    MUTE_OTHER_PARTICIPANT,
    UPDATE_LIVE_SETTINGS,
    END_LIVE,
    LEAVE_LIVE,
    SEND_CHAT
}

/**
 * Enforces participant limits (1..10 including Host).
 */
object ParticipantLimitPolicy {
    const val MIN_PARTICIPANTS = 1
    const val MAX_PARTICIPANTS = 10

    fun clampLimit(requestedLimit: Int): Int =
        requestedLimit.coerceIn(MIN_PARTICIPANTS, MAX_PARTICIPANTS)

    fun maxGuestsForLimit(limit: Int): Int =
        (clampLimit(limit) - 1).coerceAtLeast(0)

    fun isMultiGuestMode(limit: Int): Boolean = clampLimit(limit) > 1

    fun canInviteMore(
        selectedLimit: Int,
        activeGuestCount: Int,
        pendingInvitationCount: Int,
        newInvitesCount: Int
    ): Boolean {
        val maxGuests = maxGuestsForLimit(selectedLimit)
        if (newInvitesCount <= 0) return false
        return (activeGuestCount + pendingInvitationCount + newInvitesCount) <= maxGuests
    }

    fun canAcceptGuest(
        selectedLimit: Int,
        activeGuestCount: Int
    ): Boolean {
        return activeGuestCount < maxGuestsForLimit(selectedLimit)
    }
}

/**
 * Enforces Owner Panel independent Single Live vs Multi-Guest Live controls.
 */
object LiveFeatureGate {
    fun isAnyLiveEnabled(config: PlatformConfigEntity): Boolean =
        config.liveStreamingEnabled && (config.singleLiveEnabled || config.multiGuestLiveEnabled)

    fun isSingleLiveAllowed(config: PlatformConfigEntity): Boolean =
        config.liveStreamingEnabled && config.singleLiveEnabled

    fun isMultiGuestLiveAllowed(config: PlatformConfigEntity): Boolean =
        config.liveStreamingEnabled && config.multiGuestLiveEnabled

    fun canStartBroadcast(config: PlatformConfigEntity, requestedLimit: Int): Boolean {
        val clamped = ParticipantLimitPolicy.clampLimit(requestedLimit)
        return if (clamped <= 1) isSingleLiveAllowed(config) else isMultiGuestLiveAllowed(config)
    }
}

/**
 * Enforces strict Host vs Guest vs Viewer permissions.
 */
object LiveRolePermissionMatrix {
    fun isAllowed(
        role: LiveParticipantRole,
        action: LiveControlAction,
        targetIsSelf: Boolean = true
    ): Boolean = when (role) {
        LiveParticipantRole.HOST -> when (action) {
            LiveControlAction.LEAVE_LIVE -> false // Host ends live rather than leaving orphan stream
            else -> true
        }
        LiveParticipantRole.GUEST -> when (action) {
            LiveControlAction.TOGGLE_OWN_MIC,
            LiveControlAction.TOGGLE_OWN_CAMERA,
            LiveControlAction.TOGGLE_OWN_SCREEN_SHARE,
            LiveControlAction.LEAVE_LIVE,
            LiveControlAction.SEND_CHAT -> targetIsSelf
            LiveControlAction.INVITE_GUEST,
            LiveControlAction.REMOVE_GUEST,
            LiveControlAction.MUTE_OTHER_PARTICIPANT,
            LiveControlAction.UPDATE_LIVE_SETTINGS,
            LiveControlAction.END_LIVE -> false
        }
        LiveParticipantRole.VIEWER -> when (action) {
            LiveControlAction.LEAVE_LIVE,
            LiveControlAction.SEND_CHAT -> targetIsSelf
            else -> false
        }
    }
}

/**
 * Unified single-card model for Home LIVE NOW, Subscriptions, and Search.
 * Even when 10 channels co-host a Multi-Guest Live, it always produces exactly ONE card per broadcastId.
 */
data class JointLiveCardModel(
    val broadcast: LiveBroadcastEntity,
    val participatingChannelIds: List<String>,
    val participatingChannels: List<ChannelEntity>,
    val activeParticipants: List<LiveParticipantEntity>,
    val isMultiGuest: Boolean,
    val participantCount: Int,
    val viewerCount: Int
) {
    fun formattedParticipatingChannelsLabel(isBn: Boolean): String {
        val names = participatingChannels.map { it.name }.ifEmpty {
            listOf(broadcast.channelName)
        }.distinct()
        return when {
            names.size <= 1 -> names.firstOrNull().orEmpty()
            names.size == 2 -> "${names[0]}, ${names[1]}"
            else -> {
                val extra = names.size - 2
                if (isBn) "${names[0]}, ${names[1]} + $extra চ্যানেল"
                else "${names[0]}, ${names[1]} + $extra Channels"
            }
        }
    }

    fun participantCountBadgeLabel(isBn: Boolean): String =
        if (isBn) "$participantCount জন" else "$participantCount Live"
}

object LiveDistributionPlanner {

    fun participatingChannelIdsForBroadcast(
        broadcast: LiveBroadcastEntity,
        distributions: List<LiveChannelDistributionEntity>,
        participants: List<LiveParticipantEntity>
    ): List<String> {
        val ids = linkedSetOf<String>()
        if (broadcast.channelId.isNotBlank()) ids += broadcast.channelId
        distributions
            .filter { it.broadcastId == broadcast.id }
            .forEach { if (it.channelId.isNotBlank()) ids += it.channelId }
        participants
            .filter { it.broadcastId == broadcast.id && it.connectionStatus != ParticipantConnectionStatus.DISCONNECTED.code }
            .forEach { if (it.channelId.isNotBlank()) ids += it.channelId }
        broadcast.participantChannelIdsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { ids += it }
        return ids.toList()
    }

    /**
     * Builds deduplicated JointLiveCardModels — strictly ONE card per unique LiveBroadcastEntity.id.
     */
    fun buildActiveJointLiveCards(
        broadcasts: List<LiveBroadcastEntity>,
        distributions: List<LiveChannelDistributionEntity>,
        participants: List<LiveParticipantEntity>,
        channels: List<ChannelEntity>,
        config: PlatformConfigEntity
    ): List<JointLiveCardModel> {
        if (!LiveFeatureGate.isAnyLiveEnabled(config)) return emptyList()
        val channelMap = channels.associateBy { it.id }

        return broadcasts
            .asSequence()
            .filter { it.isActive }
            .filter { b ->
                val isMulti = LiveBroadcastMode.fromCode(b.liveMode) == LiveBroadcastMode.MULTI_GUEST || b.maxParticipants > 1
                if (isMulti) LiveFeatureGate.isMultiGuestLiveAllowed(config)
                else LiveFeatureGate.isSingleLiveAllowed(config)
            }
            .distinctBy { it.id }
            .map { broadcast ->
                val activeForBroadcast = participants.filter {
                    it.broadcastId == broadcast.id &&
                        it.connectionStatus != ParticipantConnectionStatus.DISCONNECTED.code
                }
                val chIds = participatingChannelIdsForBroadcast(broadcast, distributions, activeForBroadcast)
                val chEntities = chIds.mapNotNull { channelMap[it] }
                val effectiveCount = maxOf(
                    activeForBroadcast.size,
                    chIds.size,
                    1
                ).coerceAtMost(ParticipantLimitPolicy.MAX_PARTICIPANTS)
                val isMulti = LiveBroadcastMode.fromCode(broadcast.liveMode) == LiveBroadcastMode.MULTI_GUEST ||
                    broadcast.maxParticipants > 1 ||
                    effectiveCount > 1
                JointLiveCardModel(
                    broadcast = broadcast,
                    participatingChannelIds = chIds,
                    participatingChannels = chEntities,
                    activeParticipants = activeForBroadcast,
                    isMultiGuest = isMulti,
                    participantCount = effectiveCount,
                    viewerCount = broadcast.viewerCount
                )
            }
            .sortedByDescending { it.broadcast.startedAt }
            .toList()
    }

    /**
     * Subscriptions filter: returns ONE joint card even if the viewer subscribes to 5 of the co-hosting channels.
     */
    fun filterForSubscribedChannels(
        jointCards: List<JointLiveCardModel>,
        subscribedChannelIds: Set<String>
    ): List<JointLiveCardModel> {
        if (subscribedChannelIds.isEmpty()) return emptyList()
        return jointCards
            .filter { card -> card.participatingChannelIds.any { it in subscribedChannelIds } }
            .distinctBy { it.broadcast.id }
    }

    /**
     * Channel Live Tab filter: surfaces any live stream where channelId is host OR co-host guest.
     */
    fun filterBroadcastsForChannel(
        channelId: String,
        broadcasts: List<LiveBroadcastEntity>,
        distributions: List<LiveChannelDistributionEntity>
    ): List<LiveBroadcastEntity> {
        val distBroadcastIds = distributions
            .filter { it.channelId == channelId }
            .map { it.broadcastId }
            .toSet()
        return broadcasts
            .filter { b ->
                b.channelId == channelId ||
                    b.id in distBroadcastIds ||
                    b.participantChannelIdsCsv.split(",").any { it.trim() == channelId }
            }
            .distinctBy { it.id }
            .sortedWith(compareByDescending<LiveBroadcastEntity> { it.isActive }.thenByDescending { it.startedAt })
    }

    /**
     * Ensures Long Videos feed strictly excludes currently active live streams or unapproved replays.
     */
    fun filterPublicLongVideosExcludingActiveLive(
        videos: List<VideoEntity>,
        activeBroadcasts: List<LiveBroadcastEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<VideoEntity> {
        val activeReplayIds = activeBroadcasts
            .filter { it.isActive }
            .mapNotNull { it.savedVideoId }
            .toSet()
        return videos.filter { v ->
            if (v.id in activeReplayIds) return@filter false
            if (!v.isApproved || v.isDisabled || v.isArchived) return@filter false
            when (v.publishStatus) {
                PublishStatus.PUBLISHED -> true
                PublishStatus.SCHEDULED -> (v.scheduledPublishAt ?: 0L) <= nowMs
                PublishStatus.DRAFT, PublishStatus.UNLISTED -> false
            }
        }
    }

    sealed interface HomeFeedEntry {
        data class LongVideoItem(val video: VideoEntity) : HomeFeedEntry
        data class LiveBroadcastItem(val card: JointLiveCardModel) : HomeFeedEntry
    }

    /**
     * Interleaves currently active Live Video Cards directly inside the Home Long Video Feed
     * according to Owner Panel controls (feature ON/OFF, frequency interval, max cards,
     * placement mode, and optional Owner approval gate).
     * Never duplicates any broadcast or includes ended streams.
     */
    fun interleaveActiveLivesInLongFeed(
        longVideos: List<VideoEntity>,
        activeJointLiveCards: List<JointLiveCardModel>,
        config: PlatformConfigEntity
    ): List<HomeFeedEntry> {
        if (!config.homeLiveFeedEnabled || !LiveFeatureGate.isAnyLiveEnabled(config)) {
            return longVideos.map { HomeFeedEntry.LongVideoItem(it) }
        }

        val maxCards = config.homeLiveFeedMaxCards.coerceIn(1, 20)
        val eligibleLives = activeJointLiveCards
            .asSequence()
            .filter { it.broadcast.isActive }
            .filter { !config.homeLiveFeedApprovalRequired || it.broadcast.isApprovedForHomeFeed }
            .distinctBy { it.broadcast.id }
            .take(maxCards)
            .toList()

        if (eligibleLives.isEmpty()) {
            return longVideos.map { HomeFeedEntry.LongVideoItem(it) }
        }
        if (longVideos.isEmpty()) {
            return eligibleLives.map { HomeFeedEntry.LiveBroadcastItem(it) }
        }

        val interval = config.homeLiveFeedFrequency.coerceIn(1, 10)
        val result = ArrayList<HomeFeedEntry>(longVideos.size + eligibleLives.size)
        var liveIndex = 0

        if (config.homeLiveFeedPlacementMode.equals("TOP_FIRST", ignoreCase = true)) {
            result += HomeFeedEntry.LiveBroadcastItem(eligibleLives[liveIndex++])
        }

        longVideos.forEachIndexed { idx, video ->
            result += HomeFeedEntry.LongVideoItem(video)
            val seenCount = idx + 1
            if (seenCount % interval == 0 && liveIndex < eligibleLives.size) {
                result += HomeFeedEntry.LiveBroadcastItem(eligibleLives[liveIndex++])
            }
        }

        if (liveIndex == 0 && eligibleLives.isNotEmpty()) {
            result += HomeFeedEntry.LiveBroadcastItem(eligibleLives[0])
        }

        return result
    }
}

data class SfuSessionState(
    val broadcastId: String = "",
    val roomToken: String = "",
    val signalingState: String = "IDLE", // IDLE, CONNECTING, CONNECTED, RECONNECTING, CLOSED
    val activeVideoTracks: Int = 0,
    val activeAudioTracks: Int = 0,
    val recommendedQualityLayer: SfuQualityLayer = SfuQualityLayer.HD_720P,
    val reconnectAttempt: Int = 0,
    val lastReconnectDelayMs: Long = 0L,
    val lastHeartbeatMs: Long = 0L,
    val lastSignalEventType: String = ""
)

/**
 * Coordinates WebRTC SDP/ICE signaling, SFU simulcast quality layer allocation,
 * OkHttp WebSocket live signaling (when ws endpoint configured), and automatic
 * exponential backoff reconnection for up to 10 live participants.
 */
class WebRtcSfuSignalingCoordinator {

    private val _sessionState = MutableStateFlow(SfuSessionState())
    val sessionState: StateFlow<SfuSessionState> = _sessionState.asStateFlow()

    private val okHttpClient by lazy {
        OkHttpClient.Builder()
            .pingInterval(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
    }
    private var activeWebSocket: WebSocket? = null

    fun selectSimulcastLayer(activeParticipantCount: Int, networkSaveMode: Boolean = false): SfuQualityLayer {
        if (networkSaveMode) return SfuQualityLayer.LOW_360P
        return when {
            activeParticipantCount <= 1 -> SfuQualityLayer.HIGH_1080P
            activeParticipantCount <= 2 -> SfuQualityLayer.HD_720P
            activeParticipantCount <= 4 -> SfuQualityLayer.MEDIUM_540P
            else -> SfuQualityLayer.LOW_360P
        }
    }

    fun computeReconnectBackoffMs(attempt: Int): Long {
        val safeAttempt = attempt.coerceIn(0, 5)
        return (1000L * (1 shl safeAttempt)).coerceAtMost(15_000L)
    }

    fun startOrRefreshRoomSession(
        broadcastId: String,
        roomToken: String,
        participants: List<LiveParticipantEntity>,
        signalingWsUrl: String? = null
    ): SfuSessionState {
        val active = participants.filter {
            it.broadcastId == broadcastId &&
                it.connectionStatus != ParticipantConnectionStatus.DISCONNECTED.code
        }
        val layer = selectSimulcastLayer(active.size)
        val state = SfuSessionState(
            broadcastId = broadcastId,
            roomToken = roomToken,
            signalingState = "CONNECTED",
            activeVideoTracks = active.count { it.isCameraOn || it.isScreenSharing },
            activeAudioTracks = active.count { it.isMicOn },
            recommendedQualityLayer = layer,
            reconnectAttempt = 0,
            lastReconnectDelayMs = 0L,
            lastHeartbeatMs = System.currentTimeMillis(),
            lastSignalEventType = "SFU_TRACK_UPDATE"
        )
        _sessionState.value = state

        if (!signalingWsUrl.isNullOrBlank() && (signalingWsUrl.startsWith("ws://") || signalingWsUrl.startsWith("wss://"))) {
            connectWebSocketInternal(signalingWsUrl, broadcastId, roomToken)
        }
        return state
    }

    private fun escapeJson(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")

    fun buildOfferPayloadJson(
        fromParticipantId: String,
        preferredLayer: SfuQualityLayer
    ): String {
        return buildString {
            append('{')
            append("\"from\":\"").append(escapeJson(fromParticipantId)).append("\",")
            append("\"sdpType\":\"offer\",")
            append("\"codec\":\"VP8/H264+OPUS\",")
            append("\"simulcastLayer\":\"").append(escapeJson(preferredLayer.code)).append("\",")
            append("\"maxBitrateKbps\":").append(preferredLayer.targetBitrateKbps).append(',')
            append("\"iceRestart\":false")
            append('}')
        }
    }

    fun simulateOrHandleConnectionDrop(attempt: Int): SfuSessionState {
        val delayMs = computeReconnectBackoffMs(attempt)
        val next = _sessionState.value.copy(
            signalingState = "RECONNECTING",
            reconnectAttempt = attempt + 1,
            lastReconnectDelayMs = delayMs,
            lastSignalEventType = "RECONNECT"
        )
        _sessionState.value = next
        return next
    }

    fun markReconnected(activeParticipants: Int): SfuSessionState {
        val next = _sessionState.value.copy(
            signalingState = "CONNECTED",
            reconnectAttempt = 0,
            lastReconnectDelayMs = 0L,
            recommendedQualityLayer = selectSimulcastLayer(activeParticipants),
            lastHeartbeatMs = System.currentTimeMillis(),
            lastSignalEventType = "HEARTBEAT"
        )
        _sessionState.value = next
        return next
    }

    fun sendSignalOverWebSocketIfConnected(signalType: String, payloadJson: String): Boolean {
        val ws = activeWebSocket ?: return false
        val envelope = buildString {
            append('{')
            append("\"type\":\"").append(escapeJson(signalType)).append("\",")
            append("\"roomId\":\"").append(escapeJson(_sessionState.value.broadcastId)).append("\",")
            append("\"payload\":\"").append(escapeJson(payloadJson)).append("\",")
            append("\"ts\":").append(System.currentTimeMillis())
            append('}')
        }
        return ws.send(envelope)
    }

    fun closeSession() {
        runCatching { activeWebSocket?.close(1000, "Live stream ended") }
        activeWebSocket = null
        _sessionState.value = SfuSessionState(signalingState = "CLOSED")
    }

    private fun connectWebSocketInternal(wsUrl: String, broadcastId: String, roomToken: String) {
        runCatching { activeWebSocket?.close(1000, "Switch room") }
        val request = Request.Builder()
            .url(wsUrl)
            .addHeader("X-YouDvd-Room", broadcastId)
            .addHeader("X-YouDvd-Token", roomToken)
            .build()
        activeWebSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _sessionState.value = _sessionState.value.copy(
                    signalingState = "CONNECTED",
                    reconnectAttempt = 0,
                    lastHeartbeatMs = System.currentTimeMillis()
                )
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                simulateOrHandleConnectionDrop(_sessionState.value.reconnectAttempt)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _sessionState.value = _sessionState.value.copy(signalingState = "CLOSED")
            }
        })
    }
}

object HomeFeedArrangementPlanner {

    sealed class ArrangedHomeItem {
        data class ShortsBlock(
            val blockIndex: Int,
            val shorts: List<VideoEntity>
        ) : ArrangedHomeItem()

        data class FeedEntry(
            val entry: LiveDistributionPlanner.HomeFeedEntry
        ) : ArrangedHomeItem()
    }

    fun buildArrangedHomeFeed(
        shorts: List<VideoEntity>,
        feedEntries: List<LiveDistributionPlanner.HomeFeedEntry>,
        arrangementEnabled: Boolean,
        shortsPerBlock: Int,
        longsPerBlock: Int,
        repeatEnabled: Boolean
    ): List<ArrangedHomeItem> {
        if (!arrangementEnabled) {
            return buildList {
                if (shorts.isNotEmpty()) {
                    add(ArrangedHomeItem.ShortsBlock(blockIndex = 0, shorts = shorts.take(10)))
                }
                feedEntries.forEach { add(ArrangedHomeItem.FeedEntry(it)) }
            }
        }

        val safeShortsCount = shortsPerBlock.coerceIn(1, 15)
        val safeLongsCount = longsPerBlock.coerceIn(1, 15)

        if (!repeatEnabled) {
            return buildList {
                if (shorts.isNotEmpty()) {
                    add(ArrangedHomeItem.ShortsBlock(blockIndex = 0, shorts = shorts.take(safeShortsCount)))
                }
                feedEntries.forEach { add(ArrangedHomeItem.FeedEntry(it)) }
            }
        }

        val output = mutableListOf<ArrangedHomeItem>()
        var shortCursor = 0
        var feedCursor = 0
        var blockIndex = 0

        while (shortCursor < shorts.size || feedCursor < feedEntries.size) {
            if (shortCursor < shorts.size) {
                val endShort = minOf(shortCursor + safeShortsCount, shorts.size)
                output.add(
                    ArrangedHomeItem.ShortsBlock(
                        blockIndex = blockIndex,
                        shorts = shorts.subList(shortCursor, endShort)
                    )
                )
                blockIndex++
                shortCursor = endShort
            }
            if (feedCursor < feedEntries.size) {
                val endFeed = minOf(feedCursor + safeLongsCount, feedEntries.size)
                for (i in feedCursor until endFeed) {
                    output.add(ArrangedHomeItem.FeedEntry(feedEntries[i]))
                }
                feedCursor = endFeed
            }
        }
        return output
    }
}

