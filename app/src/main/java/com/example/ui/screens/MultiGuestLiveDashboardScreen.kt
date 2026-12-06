package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ChannelEntity
import com.example.data.local.LiveBroadcastEntity
import com.example.data.local.LiveGovernanceConfigEntity
import com.example.data.local.LiveParticipantEntity
import com.example.data.local.PlatformConfigEntity
import com.example.live.*
import com.example.localization.LiveAndHomeLocalization
import com.example.localization.LiveAndHomeUiStrings
import com.example.localization.TuboxUiStrings
import com.example.ui.components.CameraLivePreview
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val LiveHeaderPurple = Color(0xFF6D1BFA)
private val LivePurpleSecondary = Color(0xFF8F2FFF)
private val LiveRedCta = Color(0xFFFF1E38)
private val LiveGreenActive = Color(0xFF10B981)
private val LiveRedMuted = Color(0xFFEF4444)
private val LiveSoftPurpleBg = Color(0xFFF3EEFF)

@Composable
fun MultiGuestLiveDashboardScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onOpenSignIn: () -> Unit = {},
    onCreateChannel: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language.code == "bn"
    val s = remember(language) { LiveAndHomeLocalization.forLanguage(language) }

    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val gov by vm.liveGovernanceConfig.collectAsStateWithLifecycle()
    val channelPerms by vm.allChannelLivePermissions.collectAsStateWithLifecycle()
    val roleAssignments by vm.allLiveRoleAssignments.collectAsStateWithLifecycle()
    val broadcasts by vm.liveBroadcasts.collectAsStateWithLifecycle()
    val allParticipants by vm.allLiveParticipants.collectAsStateWithLifecycle()
    val allInvitations by vm.allLiveInvitations.collectAsStateWithLifecycle()
    val myPendingInvites by vm.myPendingLiveInvitations.collectAsStateWithLifecycle()
    val allChannels by vm.allChannels.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    val selectedRoomId by vm.selectedLiveRoomId.collectAsStateWithLifecycle()
    val myPreSettings by vm.myLivePreSettings.collectAsStateWithLifecycle()
    val allPublishJobs by vm.allLiveRecordingPublishJobs.collectAsStateWithLifecycle()
    val allJointConsents by vm.allLiveJointPublishConsents.collectAsStateWithLifecycle()
    val adPlatformConfig by vm.adPlatformConfig.collectAsStateWithLifecycle()
    val allAdCampaigns by vm.allAdCampaigns.collectAsStateWithLifecycle()
    val liveSponsoredAds = remember(allAdCampaigns, language, adPlatformConfig) {
        val country = com.example.model.AdCountryOption.fromLanguage(language)
        vm.repository.adEngine.findMatchingRunningBannerAds(
            campaigns = allAdCampaigns,
            viewerCountryCode = country,
            placementSlot = com.example.model.AdPlacementSlot.LIVE_STREAM,
            adConfig = adPlatformConfig
        )
    }

    val isAppOwner = currentUser?.isAppOwner == true
    val masterLiveAllowed = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        gov, config, LiveManagementFeatureKey.MASTER_LIVE, isAppOwner
    )
    val multiGuestLiveAllowed = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        gov, config, LiveManagementFeatureKey.MULTI_GUEST_LIVE, isAppOwner
    )
    val canShareDocFeature = CompleteLivePermissionMatrix.isSharedMediaTypeAllowed(
        gov, config, LiveSharedMediaType.DOCUMENT, isAppOwner
    )
    val canShareImageFeature = CompleteLivePermissionMatrix.isSharedMediaTypeAllowed(
        gov, config, LiveSharedMediaType.IMAGE, isAppOwner
    )
    val canShareVideoFeature = CompleteLivePermissionMatrix.isSharedMediaTypeAllowed(
        gov, config, LiveSharedMediaType.VIDEO, isAppOwner
    )
    val canControlCamera = CompleteLivePermissionMatrix.isCameraControlAllowed(gov, config, isAppOwner)
    val canVoiceInputFeature = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        gov, config, LiveManagementFeatureKey.VOICE_INPUT, isAppOwner
    )
    val canVoiceLanguage = CompleteLivePermissionMatrix.isVoiceLanguageAllowed(gov, config, isAppOwner)
    val canReportControl = CompleteLivePermissionMatrix.isReportControlAllowed(gov, config, isAppOwner)
    val canBlockUser = CompleteLivePermissionMatrix.isBlockUserAllowed(gov, config, isAppOwner)
    val canRetryUpload = CompleteLivePermissionMatrix.isUploadRetryAllowed(gov, config, isAppOwner)
    val canRequestChannelApproval = CompleteLivePermissionMatrix.isChannelApprovalFeatureActive(gov, config, isAppOwner)
    val canInviteGuestsFeature = CompleteLivePermissionMatrix.isGuestInvitationAllowed(gov, config, isAppOwner)
    val liveBannerEnabled = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        gov, config, LiveManagementFeatureKey.LIVE_BANNER, isAppOwner
    )
    val adultContentFilterActive = CompleteLivePermissionMatrix.isAdultContentFilterActive(gov, config)

    if (!masterLiveAllowed || (!config.singleLiveEnabled && !multiGuestLiveAllowed && !isAppOwner)) {
        EmptyStateView(
            icon = Icons.Filled.Podcasts,
            title = if (isBn) "লাইভ স্ট্রিমিং বন্ধ আছে" else "Live Streaming Disabled",
            subtitle = s.liveDisabledMsg
        )
        return
    }

    var hasCamPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var hasMicPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (Manifest.permission.CAMERA in grants) hasCamPerm = grants[Manifest.permission.CAMERA] == true
        if (Manifest.permission.RECORD_AUDIO in grants) hasMicPerm = grants[Manifest.permission.RECORD_AUDIO] == true
    }

    val activeBroadcasts = remember(broadcasts, config, gov, isAppOwner, multiGuestLiveAllowed) {
        broadcasts.filter { b ->
            if (!b.isActive) return@filter false
            val isMulti = LiveBroadcastMode.fromCode(b.liveMode) == LiveBroadcastMode.MULTI_GUEST || b.maxParticipants > 1
            if (isMulti) multiGuestLiveAllowed
            else LiveFeatureGate.isSingleLiveAllowed(config) || isAppOwner
        }
    }

    val activeRoom = remember(selectedRoomId, broadcasts, activeBroadcasts, myChannel) {
        broadcasts.firstOrNull { it.id == selectedRoomId && it.isActive }
            ?: activeBroadcasts.firstOrNull { myChannel != null && it.channelId == myChannel!!.id }
            ?: activeBroadcasts.firstOrNull()
    }

    val roomParticipants = remember(allParticipants, activeRoom) {
        if (activeRoom == null) emptyList() else allParticipants.filter { it.broadcastId == activeRoom.id }
    }
    val roomInvitations = remember(allInvitations, activeRoom) {
        if (activeRoom == null) emptyList() else allInvitations.filter { it.broadcastId == activeRoom.id }
    }
    val liveChat by remember(activeRoom?.id) {
        val id = activeRoom?.id
        if (id != null) vm.repository.observeLiveChat(id) else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val sharedMedia by remember(activeRoom?.id) {
        val id = activeRoom?.id
        if (id != null) vm.repository.observeLiveSharedMedia(id) else kotlinx.coroutines.flow.flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    val blockedChatUsers by remember(activeRoom?.id) {
        val id = activeRoom?.id
        if (id != null) vm.repository.observeLiveChatModeration(id) else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val selfParticipant = remember(roomParticipants, currentUser, myChannel) {
        roomParticipants.firstOrNull {
            (currentUser != null && it.userId == currentUser!!.id) ||
                (myChannel != null && it.channelId == myChannel!!.id)
        }
    }
    val actorRole = remember(currentUser, myChannel, activeRoom, selfParticipant, roleAssignments) {
        CompleteLivePermissionMatrix.resolveEffectiveRole(
            user = currentUser,
            channel = myChannel,
            broadcast = activeRoom,
            participant = selfParticipant,
            assignments = roleAssignments
        )
    }
    val delegatedPerms = remember(currentUser, activeRoom, roleAssignments, gov) {
        CompleteLivePermissionMatrix.resolveGrantedDelegatedPermissions(
            user = currentUser,
            broadcastId = activeRoom?.id,
            assignments = roleAssignments,
            governance = gov
        )
    }

    val myChannelPerm = remember(channelPerms, myChannel) {
        myChannel?.let { ch -> channelPerms.firstOrNull { it.channelId == ch.id } }
    }
    val effectiveLiveStatus = remember(myChannel, myChannelPerm, gov) {
        CompleteLivePermissionMatrix.effectiveChannelLiveStatus(myChannel, myChannelPerm, gov)
    }

    val isHost = actorRole == LiveGovernanceRole.CHANNEL_OWNER || actorRole == LiveGovernanceRole.CHAIRMAN_OWNER
    val canModerateChat = CompleteLivePermissionMatrix.isAllowed(actorRole, LiveGovernanceAction.MODERATE_LIVE_REPORTS_CHAT, gov, delegatedPerms)
    val canManageGuests = CompleteLivePermissionMatrix.isAllowed(actorRole, LiveGovernanceAction.INVITE_REMOVE_GUEST, gov, delegatedPerms)
    val canManageMics = CompleteLivePermissionMatrix.isAllowed(actorRole, LiveGovernanceAction.CONTROL_OTHER_MIC, gov, delegatedPerms) || selfParticipant != null
    val canShareMedia = activeRoom?.isActive == true && CompleteLivePermissionMatrix.isAllowed(
        role = actorRole,
        action = LiveGovernanceAction.SHARE_DOC_IMAGE_VIDEO,
        governance = gov,
        delegated = delegatedPerms,
        isEditableParticipant = selfParticipant?.id in LivePreSettingsHelper.parseCsv(sharedMedia?.editableParticipantIdsCsv.orEmpty())
    )
    val canAnnotateMedia = CompleteLivePermissionMatrix.isAllowed(
        role = actorRole,
        action = LiveGovernanceAction.ANNOTATE_SHARED_MEDIA,
        governance = gov,
        delegated = delegatedPerms,
        isPresenter = sharedMedia?.presenterUserId == currentUser?.id,
        isEditableParticipant = selfParticipant?.id in LivePreSettingsHelper.parseCsv(sharedMedia?.editableParticipantIdsCsv.orEmpty())
    )
    val canManageMedia = CompleteLivePermissionMatrix.isAllowed(
        role = actorRole,
        action = LiveGovernanceAction.REMOVE_SHARED_MEDIA,
        governance = gov,
        delegated = delegatedPerms,
        isPresenter = sharedMedia?.presenterUserId == currentUser?.id
    )

    var selectedParticipantLimit by remember(multiGuestLiveAllowed, gov.maxGuestsLimit) {
        mutableIntStateOf(
            if (multiGuestLiveAllowed) gov.maxGuestsLimit.coerceIn(2, 10) else 1
        )
    }
    var channelSearchQuery by remember { mutableStateOf("") }
    val selectedInviteChannelIds = remember { mutableStateListOf<String>() }
    var draftLiveTitle by remember(myPreSettings?.title) { mutableStateOf(myPreSettings?.title.orEmpty()) }
    var draftCategory by remember(myPreSettings?.category) { mutableStateOf(myPreSettings?.category.orEmpty().ifBlank { "Tech" }) }
    var useFrontCam by remember { mutableStateOf(true) }
    var chatInput by remember { mutableStateOf("") }
    var isStageFullscreen by remember { mutableStateOf(false) }

    var showPreSettingsDialog by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showGoLiveModal by remember { mutableStateOf(false) }
    var showInviteGuestDialog by remember { mutableStateOf(false) }
    var showEndLiveConfirmDialog by remember { mutableStateOf(false) }
    var saveReplayOnEnd by remember { mutableStateOf(true) }

    var elapsedSec by remember(activeRoom?.id, activeRoom?.startedAt, activeRoom?.isActive) {
        mutableLongStateOf(
            if (activeRoom != null) ((System.currentTimeMillis() - activeRoom.startedAt) / 1000L).coerceAtLeast(0L) else 0L
        )
    }
    LaunchedEffect(activeRoom?.id, activeRoom?.isActive) {
        if (activeRoom?.isActive == true) {
            while (true) {
                delay(1000L)
                elapsedSec = ((System.currentTimeMillis() - activeRoom.startedAt) / 1000L).coerceAtLeast(0L)
            }
        }
    }

    val maxAllowedByGov = gov.maxGuestsLimit.coerceIn(1, 10)
    val effectiveLimit = when {
        !multiGuestLiveAllowed -> 1
        !LiveFeatureGate.isSingleLiveAllowed(config) -> selectedParticipantLimit.coerceIn(2, maxOf(2, maxAllowedByGov))
        else -> selectedParticipantLimit.coerceIn(1, maxAllowedByGov)
    }
    val maxGuestsAllowed = ParticipantLimitPolicy.maxGuestsForLimit(effectiveLimit)

    val invitableChannels = remember(allChannels, myChannel, activeRoom, roomParticipants, roomInvitations, channelSearchQuery) {
        val excludeIds = buildSet {
            myChannel?.let { add(it.id) }
            activeRoom?.let { add(it.channelId) }
            roomParticipants.forEach { add(it.channelId) }
            roomInvitations.filter { it.status == "PENDING" }.forEach { add(it.invitedChannelId) }
        }
        val q = channelSearchQuery.trim().lowercase()
        allChannels.filter { ch ->
            ch.isApproved && !ch.isChannelInactiveSuspended && ch.id !in excludeIds &&
                (q.isEmpty() || ch.name.lowercase().contains(q) || ch.handle.lowercase().contains(q) || ch.category.lowercase().contains(q))
        }
    }

    fun resolveUriDisplayName(uri: Uri, fallback: String): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val roomId = activeRoom?.id ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch {
                val name = resolveUriDisplayName(uri, "Live Document")
                val mime = context.contentResolver.getType(uri) ?: "application/pdf"
                val pages = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openFileDescriptor(uri, "r")?.use { fd ->
                            PdfRenderer(fd).use { it.pageCount.coerceAtLeast(1) }
                        }
                    }.getOrNull() ?: 1
                }
                vm.startSharedMedia(roomId, LiveSharedMediaType.DOCUMENT, name, uri.toString(), mime, pages)
            }
        }
    }
    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val roomId = activeRoom?.id ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            vm.startSharedMedia(roomId, LiveSharedMediaType.IMAGE, resolveUriDisplayName(uri, "Shared Image"), uri.toString(), "image/*")
        }
    }
    val videoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val roomId = activeRoom?.id ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            vm.startSharedMedia(roomId, LiveSharedMediaType.VIDEO, resolveUriDisplayName(uri, "Shared Video"), uri.toString(), "video/*")
        }
    }

    val myLatestPublishJob = remember(allPublishJobs, myChannel, activeRoom) {
        val targetCh = activeRoom?.channelId ?: myChannel?.id
        allPublishJobs.firstOrNull { it.channelId == targetCh }
    }
    val roomJointConsents = remember(allJointConsents, activeRoom) {
        if (activeRoom == null) emptyList() else allJointConsents.filter { it.broadcastId == activeRoom.id }
    }
    val pendingCount = myPendingInvites.size + roomJointConsents.count {
        it.channelId == myChannel?.id && it.consentStatus == JointPublishConsentStatus.PENDING.code
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F6FC))
            .testTag("multi_guest_live_root"),
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LivePurpleTopBar(
                title = activeRoom?.title ?: myPreSettings?.title?.takeIf { it.isNotBlank() } ?: "Digital Learning & Future Technology",
                isLiveActive = activeRoom?.isActive == true,
                viewerCount = (activeRoom?.viewerCount ?: 0).toLong(),
                participantCount = roomParticipants.count { it.connectionStatus != "DISCONNECTED" }.coerceAtLeast(if (activeRoom != null) 1 else 0),
                pendingRequestsCount = pendingCount,
                isFullscreen = isStageFullscreen,
                liveBannerEnabled = liveBannerEnabled,
                onSearchRoomsClick = { showInviteGuestDialog = activeRoom != null && canInviteGuestsFeature },
                onNotificationsClick = { showPermissionsDialog = true },
                onOpenSettings = { showPreSettingsDialog = true },
                onToggleFullscreen = { isStageFullscreen = !isStageFullscreen }
            )
        }

        if (myPendingInvites.isNotEmpty()) {
            item {
                IncomingLiveInvitationsBanner(
                    invitations = myPendingInvites,
                    s = s,
                    onAccept = { inv ->
                        if (!hasCamPerm || !hasMicPerm) {
                            permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                        }
                        vm.respondToLiveInvitation(inv.id, accept = true)
                    },
                    onDecline = { inv -> vm.respondToLiveInvitation(inv.id, accept = false) }
                )
            }
        }

        // Main Studio Area: Host Camera + Document/Image/Video Stage or Multi-Guest Grid + Right Live Controls
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().testTag("live_stage_container")) {
                val isWide = maxWidth >= 820.dp
                val hasSharedStage = activeRoom != null && sharedMedia?.isActive == true

                val hostTile: @Composable (Modifier) -> Unit = { mod ->
                    LiveHostSpotlightTile(
                        broadcast = activeRoom,
                        hostParticipant = roomParticipants.firstOrNull { it.role == LiveParticipantRole.HOST.code },
                        isSelfHost = currentUser?.id != null && (activeRoom?.hostUserId == currentUser?.id || myChannel?.id == activeRoom?.channelId),
                        hasCamPerm = hasCamPerm,
                        canControlCamera = canControlCamera,
                        useFrontCam = useFrontCam,
                        isBn = isBn,
                        onFlipCam = { useFrontCam = !useFrontCam },
                        onRequestCamPerm = { permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) },
                        onStartLive = { showGoLiveModal = true },
                        modifier = mod
                    )
                }

                val centerStage: @Composable (Modifier) -> Unit = { mod ->
                    Box(modifier = mod.testTag("multi_guest_video_grid")) {
                        if (hasSharedStage && sharedMedia != null) {
                            LiveMediaStagePane(
                                media = sharedMedia!!,
                                canAnnotate = canAnnotateMedia,
                                canManageMedia = canManageMedia,
                                isBn = isBn,
                                isFullscreen = isStageFullscreen,
                                onToggleFullscreen = { isStageFullscreen = !isStageFullscreen },
                                onChangePage = { page -> vm.updateSharedMediaViewport(activeRoom!!.id, currentPage = page) },
                                onChangeZoom = { zoom -> vm.updateSharedMediaViewport(activeRoom!!.id, zoomScale = zoom) },
                                onTogglePlayPause = { play -> vm.updateSharedMediaViewport(activeRoom!!.id, isPlaying = play) },
                                onAddAnnotation = { item -> vm.addSharedMediaAnnotation(activeRoom!!.id, item) },
                                onUndo = { vm.undoOrRedoSharedMediaAnnotation(activeRoom!!.id, isUndo = true) },
                                onRedo = { vm.undoOrRedoSharedMediaAnnotation(activeRoom!!.id, isUndo = false) },
                                onClearAnnotations = { vm.clearSharedMediaAnnotations(activeRoom!!.id) },
                                onStopMedia = { vm.stopSharedMedia(activeRoom!!.id) }
                            )
                        } else if (activeRoom != null) {
                            MultiGuestTileStageGrid(
                                broadcast = activeRoom,
                                participants = roomParticipants,
                                currentUserId = currentUser?.id,
                                canManageGuests = canManageGuests,
                                canManageMics = canManageMics,
                                canControlCamera = canControlCamera,
                                hasCamPerm = hasCamPerm,
                                useFrontCam = useFrontCam,
                                onFlipCam = { useFrontCam = !useFrontCam },
                                onToggleMic = { pId -> vm.toggleLiveParticipantMic(activeRoom.id, pId) },
                                onRemoveGuest = { pId -> vm.removeGuestFromLive(activeRoom.id, pId) }
                            )
                        } else {
                            LiveIdleHeroBanner(
                                myChannel = myChannel,
                                signedIn = currentUser != null,
                                isBn = isBn,
                                onGoLive = { showGoLiveModal = true },
                                onSignIn = onOpenSignIn,
                                onCreateChannel = onCreateChannel
                            )
                        }
                    }
                }

                val rightControls: @Composable (Modifier) -> Unit = { mod ->
                    LiveControlsRightCard(
                        governance = gov,
                        activeRoom = activeRoom,
                        canShareMedia = canShareMedia,
                        canToggleRoomFlags = isHost && activeRoom?.isActive == true,
                        selfMicOn = selfParticipant?.isMicOn ?: true,
                        isBn = isBn,
                        isAppOwner = isAppOwner,
                        onPickDocument = {
                            docPickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        onPickImage = { imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onPickVideo = { videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        onToggleChat = { v -> activeRoom?.let { vm.updateLiveRoomRuntimeFlags(it.id, chatEnabled = v) } },
                        onToggleVoiceInput = { v -> activeRoom?.let { vm.updateLiveRoomRuntimeFlags(it.id, voiceInputEnabled = v) } },
                        onToggleMultiGuest = { v -> activeRoom?.let { vm.updateLiveRoomRuntimeFlags(it.id, multiGuestEnabled = v) } },
                        onToggleMicControl = {
                            val target = selfParticipant ?: roomParticipants.firstOrNull()
                            if (activeRoom != null && target != null) vm.toggleLiveParticipantMic(activeRoom.id, target.id)
                        },
                        onToggleRecording = { v -> activeRoom?.let { vm.updateLiveRoomRuntimeFlags(it.id, recordingEnabled = v) } },
                        onToggleAutoUpload = { v -> activeRoom?.let { vm.updateLiveRoomRuntimeFlags(it.id, autoUploadEnabled = v) } },
                        modifier = mod
                    )
                }

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (!isStageFullscreen && activeRoom != null && hasSharedStage) {
                            hostTile(Modifier.weight(1f))
                        }
                        centerStage(Modifier.weight(if (hasSharedStage && !isStageFullscreen) 1.75f else 2.5f))
                        rightControls(Modifier.width(215.dp))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (activeRoom != null && hasSharedStage) {
                            hostTile(Modifier.fillMaxWidth())
                        }
                        centerStage(Modifier.fillMaxWidth())
                        rightControls(Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // 10-Participant Strip underneath Stage (matching mockup)
        if (activeRoom != null) {
            item {
                LiveParticipantHorizontalStrip(
                    broadcast = activeRoom,
                    participants = roomParticipants,
                    currentUserId = currentUser?.id,
                    canManageGuests = canManageGuests,
                    canManageMics = canManageMics,
                    onToggleMic = { pId -> vm.toggleLiveParticipantMic(activeRoom.id, pId) },
                    onRemoveGuest = { pId -> vm.removeGuestFromLive(activeRoom.id, pId) }
                )
            }
        }

        if (config.adsEnabled && adPlatformConfig.placementLiveStreamEnabled && liveSponsoredAds.isNotEmpty()) {
            val liveAd = liveSponsoredAds.first()
            item(key = "live_stream_ad_${liveAd.id}") {
                LaunchedEffect(liveAd.id) { vm.recordAdImpression(liveAd.id) }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1F1638),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth().testTag("live_stream_ad_${liveAd.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFF59E0B).copy(alpha = 0.2f)) {
                            Text(
                                text = if (isBn) "লাইভ বিজ্ঞাপন" else "Live Ad",
                                color = Color(0xFFFBBF24),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = liveAd.adVideoTitle.ifBlank { liveAd.companyName },
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            vm.recordAdPlaybackEvent(
                                liveAd.id,
                                com.example.data.repository.AdPlaybackEventType.CLICK
                            )
                        }) {
                            Text(if (isBn) "দেখুন" else "Visit", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Bottom 4-Panel Dashboard Grid (Live Chat + Media Preview + Channel Panel + Permissions & Members)
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val chatPanel: @Composable (Modifier) -> Unit = { m ->
                    LiveChatPanelWithVoice(
                        liveChat = liveChat,
                        holdFilteredChat = userSettings.liveChatHoldFilteredMessages || adultContentFilterActive,
                        showChatTimestamps = userSettings.liveChatShowTimestamps,
                        chatInput = chatInput,
                        onChatInputChange = { chatInput = it },
                        onSendChat = {
                            val roomId = activeRoom?.id ?: return@LiveChatPanelWithVoice
                            vm.sendLiveChat(roomId, chatInput) { chatInput = "" }
                        },
                        voiceInputAllowed = (activeRoom?.voiceInputEnabled ?: true) && canVoiceInputFeature,
                        voiceLanguageCode = myPreSettings?.voiceLanguageCode?.takeIf { it.isNotBlank() }
                            ?: gov.defaultVoiceLanguageCode.ifBlank { "bn-BD" },
                        hasMicPermission = hasMicPerm,
                        onRequestMicPermission = { permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) },
                        isSignedIn = currentUser != null,
                        canModerateChat = canModerateChat,
                        reportControlEnabled = canReportControl,
                        blockUserEnabled = canBlockUser,
                        voiceLanguageEnabled = canVoiceLanguage,
                        isBn = isBn,
                        onReportMessage = { chatId -> vm.reportLiveChatMessage(chatId) },
                        onDeleteMessage = { chatId -> activeRoom?.let { vm.moderateDeleteLiveChatMessage(it.id, chatId) } },
                        onBlockUser = { uid, name -> activeRoom?.let { vm.moderateBlockChatUser(it.id, uid, name) } },
                        modifier = m
                    )
                }
                val mediaCard: @Composable (Modifier) -> Unit = { m ->
                    LiveMediaPreviewSwitcherCard(
                        sharedMedia = sharedMedia,
                        canShareMedia = canShareMedia,
                        canShareDocument = canShareMedia && canShareDocFeature,
                        canShareImage = canShareMedia && canShareImageFeature,
                        canShareVideo = canShareMedia && canShareVideoFeature,
                        isBn = isBn,
                        onPickDocument = {
                            docPickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        onPickImage = { imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onPickVideo = { videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        onTogglePlayPause = { play -> activeRoom?.let { vm.updateSharedMediaViewport(it.id, isPlaying = play) } },
                        modifier = m
                    )
                }
                val channelCard: @Composable (Modifier) -> Unit = { m ->
                    LiveChannelPanelCard(
                        myChannel = myChannel,
                        activeRoom = activeRoom,
                        pendingRequestsCount = pendingCount,
                        uploadAfterLive = activeRoom?.autoUploadEnabled ?: (myPreSettings?.autoPublishAfterLive ?: true),
                        isBn = isBn,
                        onStartLiveOrInvite = {
                            if (activeRoom?.isActive == true && canManageGuests && canInviteGuestsFeature) showInviteGuestDialog = true
                            else showGoLiveModal = true
                        },
                        onOpenLiveSettings = { showPreSettingsDialog = true },
                        onOpenPermissions = { showPermissionsDialog = true },
                        onToggleUploadAfterLive = { enabled ->
                            if (activeRoom != null && isHost) {
                                vm.updateLiveRoomRuntimeFlags(activeRoom.id, autoUploadEnabled = enabled)
                            } else if (myChannel != null) {
                                val base = myPreSettings ?: LivePreSettingsHelper.buildDefaultPreSettings(myChannel!!, currentUser?.id.orEmpty())
                                vm.saveChannelLivePreSettings(base.copy(autoPublishAfterLive = enabled))
                            }
                        },
                        modifier = m
                    )
                }
                val permCard: @Composable (Modifier) -> Unit = { m ->
                    LivePermissionsSummaryCard(
                        channelStatus = effectiveLiveStatus,
                        isBn = isBn,
                        onOpenPermissionsDialog = { showPermissionsDialog = true },
                        modifier = m
                    )
                }

                when {
                    maxWidth >= 900.dp -> Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        chatPanel(Modifier.weight(1.1f))
                        mediaCard(Modifier.weight(1.1f))
                        channelCard(Modifier.weight(0.95f))
                        permCard(Modifier.weight(1f))
                    }
                    maxWidth >= 600.dp -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            chatPanel(Modifier.weight(1f))
                            mediaCard(Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            channelCard(Modifier.weight(1f))
                            permCard(Modifier.weight(1f))
                        }
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        chatPanel(Modifier.fillMaxWidth())
                        mediaCard(Modifier.fillMaxWidth())
                        channelCard(Modifier.fillMaxWidth())
                        permCard(Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Guest Limit (1–10) & Channel Invitation Control Panel (preserving legacy testTags cleanly)
        item {
            GuestSelectionAndInviteCard(
                s = s,
                config = config,
                gov = gov,
                multiGuestLiveAllowed = multiGuestLiveAllowed,
                canInviteGuests = canInviteGuestsFeature,
                selectedLimit = effectiveLimit,
                onSelectLimit = { limit ->
                    selectedParticipantLimit = limit
                    val cap = ParticipantLimitPolicy.maxGuestsForLimit(limit)
                    while (selectedInviteChannelIds.size > cap) selectedInviteChannelIds.removeAt(selectedInviteChannelIds.lastIndex)
                },
                searchQuery = channelSearchQuery,
                onSearchQueryChange = { channelSearchQuery = it },
                invitableChannels = invitableChannels,
                selectedInviteIds = selectedInviteChannelIds,
                maxGuestsAllowed = maxGuestsAllowed,
                activeBroadcast = activeRoom,
                canCreateLive = myChannel?.isApproved == true && effectiveLiveStatus == ChannelLiveStatus.APPROVED,
                currentUserSignedIn = currentUser != null,
                onToggleSelectChannel = { chId ->
                    if (chId in selectedInviteChannelIds) selectedInviteChannelIds.remove(chId)
                    else if (selectedInviteChannelIds.size < maxGuestsAllowed) selectedInviteChannelIds.add(chId)
                },
                onSelectAll = {
                    if (selectedInviteChannelIds.size >= minOf(invitableChannels.size, maxGuestsAllowed) && selectedInviteChannelIds.isNotEmpty()) {
                        selectedInviteChannelIds.clear()
                    } else {
                        selectedInviteChannelIds.clear()
                        invitableChannels.take(maxGuestsAllowed).forEach { selectedInviteChannelIds.add(it.id) }
                    }
                },
                onPrimaryAction = {
                    if (!hasCamPerm || !hasMicPerm) {
                        permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                    }
                    if (activeRoom != null && isHost) {
                        if (selectedInviteChannelIds.isNotEmpty()) {
                            vm.inviteChannelsToLive(activeRoom.id, selectedInviteChannelIds.toList()) { selectedInviteChannelIds.clear() }
                        } else if (canInviteGuestsFeature) {
                            showInviteGuestDialog = true
                        }
                    } else {
                        showGoLiveModal = true
                    }
                },
                onOpenSignIn = onOpenSignIn,
                onCreateChannel = onCreateChannel
            )
        }

        // Active & Ended Broadcast Switcher
        if (broadcasts.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isBn) "সক্রিয় ও পূর্ববর্তী লাইভ রুম (${broadcasts.size})" else "Live Rooms (${broadcasts.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        broadcasts.take(6).forEach { b ->
                            val selected = activeRoom?.id == b.id
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) LiveSoftPurpleBg else Color(0xFFF8FAFC),
                                border = if (selected) BorderStroke(1.2.dp, LiveHeaderPurple) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.joinLiveViewer(b.id) }
                                    .testTag("live_lobby_item_${b.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(color = if (b.isActive) LiveRedCta else Color.Gray, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = if (b.isActive) "LIVE" else "ENDED",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(b.title, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text("${b.viewerCount} viewers", fontSize = 11.sp, color = Color(0xFF64748B))
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            val healthOk = effectiveLiveStatus == ChannelLiveStatus.APPROVED &&
                myLatestPublishJob?.status != LiveRecordingPublishStatus.FAILED_RETRY.code
            LiveBottomStatusBar(
                isLiveActive = activeRoom?.isActive == true,
                isHost = isHost,
                elapsedSec = elapsedSec,
                isHealthOk = healthOk,
                isBn = isBn,
                onCheckHealthClick = { showPermissionsDialog = true },
                onEndOrLeaveClick = {
                    if (isHost) showEndLiveConfirmDialog = true
                    else if (activeRoom != null && selfParticipant != null && selfParticipant.role == LiveParticipantRole.GUEST.code) {
                        vm.removeGuestFromLive(activeRoom.id, selfParticipant.id) { vm.selectLiveRoom(null) }
                    } else {
                        vm.selectLiveRoom(null)
                    }
                }
            )
        }
    }

    if (showPreSettingsDialog && myChannel != null) {
        LivePreSettingsDialog(
            myChannel = myChannel!!,
            currentPre = myPreSettings,
            governance = gov,
            hasCamPerm = hasCamPerm,
            hasMicPerm = hasMicPerm,
            isBn = isBn,
            isAppOwner = isAppOwner,
            onRequestCamMicPerm = { permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) },
            onSave = { settings -> vm.saveChannelLivePreSettings(settings) { showPreSettingsDialog = false } },
            onStartLiveWithSaved = { settings ->
                vm.saveChannelLivePreSettings(settings) {
                    vm.startSingleOrMultiLive(
                        title = settings.title,
                        category = settings.category,
                        maxParticipants = settings.maxParticipants,
                        invitedChannelIds = selectedInviteChannelIds.toList(),
                        thumbnailUri = settings.thumbnailUri,
                        description = settings.description,
                        hashtags = settings.hashtags,
                        tags = settings.tags,
                        chatEnabled = settings.liveChatEnabled,
                        autoUploadEnabled = settings.autoPublishAfterLive,
                        onStarted = { showPreSettingsDialog = false }
                    )
                }
            },
            onDismiss = { showPreSettingsDialog = false }
        )
    }

    if (showPermissionsDialog) {
        LivePermissionsAndMembersDialog(
            myChannel = myChannel,
            channelPermission = myChannelPerm,
            effectiveStatus = effectiveLiveStatus,
            activeBroadcast = activeRoom,
            participants = roomParticipants,
            sharedMedia = sharedMedia,
            jointConsents = roomJointConsents,
            blockedChatUsers = blockedChatUsers,
            latestPublishJob = myLatestPublishJob,
            isHostOrModerator = canManageGuests || canManageMics,
            canBlockUser = canBlockUser,
            canRetryUpload = canRetryUpload,
            canRequestChannelApproval = canRequestChannelApproval,
            isBn = isBn,
            onRequestLiveApproval = { chId -> vm.requestChannelLiveApproval(chId) },
            onToggleParticipantMic = { pId -> activeRoom?.let { vm.toggleLiveParticipantMic(it.id, pId) } },
            onRemoveGuest = { pId -> activeRoom?.let { vm.removeGuestFromLive(it.id, pId) } },
            onUpdateEditableParticipants = { ids -> activeRoom?.let { vm.updateSharedMediaEditableParticipants(it.id, ids) } },
            onRespondJointConsent = { chId, ok -> activeRoom?.let { vm.respondJointPublishConsent(it.id, chId, ok) } },
            onUnblockChatUser = { uid -> activeRoom?.let { vm.unblockChatUser(it.id, uid) } },
            onRetryFailedUpload = { jobId -> vm.retryFailedRecordingPublish(jobId) },
            onDismiss = { showPermissionsDialog = false }
        )
    }

    if (showGoLiveModal) {
        AlertDialog(
            onDismissRequest = { showGoLiveModal = false },
            title = { Text(if (effectiveLimit > 1) s.multiGuestLabel else s.singleLiveLabel, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftLiveTitle,
                        onValueChange = { draftLiveTitle = it },
                        label = { Text(s.liveTitleHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("live_setup_title_input")
                    )
                    OutlinedTextField(
                        value = draftCategory,
                        onValueChange = { draftCategory = it },
                        label = { Text(if (isBn) "ক্যাটাগরি" else "Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (isBn) "অংশগ্রহণকারী সীমা: $effectiveLimit জন • নির্বাচিত অতিথি: ${selectedInviteChannelIds.size}"
                        else "Limit: $effectiveLimit • Invited: ${selectedInviteChannelIds.size}",
                        color = LiveHeaderPurple,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.startSingleOrMultiLive(
                            title = draftLiveTitle,
                            category = draftCategory,
                            maxParticipants = effectiveLimit,
                            invitedChannelIds = selectedInviteChannelIds.toList(),
                            onStarted = {
                                draftLiveTitle = ""
                                selectedInviteChannelIds.clear()
                                showGoLiveModal = false
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LiveRedCta),
                    modifier = Modifier.testTag("confirm_start_live_btn")
                ) { Text(s.startLiveNow, color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showGoLiveModal = false }) { Text(s.declineBtn) } }
        )
    }

    if (showInviteGuestDialog && activeRoom != null) {
        AlertDialog(
            onDismissRequest = { showInviteGuestDialog = false },
            title = { Text(s.inviteGuestBtn, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = channelSearchQuery,
                        onValueChange = { channelSearchQuery = it },
                        placeholder = { Text(s.searchChannelHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    invitableChannels.take(8).forEach { ch ->
                        val picked = ch.id in selectedInviteChannelIds
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (picked) LiveSoftPurpleBg else Color(0xFFF8FAFC),
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (picked) selectedInviteChannelIds.remove(ch.id) else selectedInviteChannelIds.add(ch.id)
                            }
                        ) {
                            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChannelAvatar(name = ch.name, avatarUri = ch.avatarUri, size = 30.dp)
                                Text(ch.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                                Checkbox(checked = picked, onCheckedChange = null)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.inviteChannelsToLive(activeRoom.id, selectedInviteChannelIds.toList()) {
                            selectedInviteChannelIds.clear()
                            showInviteGuestDialog = false
                        }
                    },
                    enabled = selectedInviteChannelIds.isNotEmpty()
                ) { Text(s.sendInvitation) }
            },
            dismissButton = { TextButton(onClick = { showInviteGuestDialog = false }) { Text(s.declineBtn) } }
        )
    }

    if (showEndLiveConfirmDialog && activeRoom != null) {
        AlertDialog(
            onDismissRequest = { showEndLiveConfirmDialog = false },
            title = { Text(s.endLiveBtn, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBn) "আপনি কি নিশ্চিতভাবে লাইভ শেষ করতে চান?" else "End this live broadcast now?")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = saveReplayOnEnd, onCheckedChange = { saveReplayOnEnd = it })
                        Text(if (isBn) "লাইভ শেষে স্বয়ংক্রিয়ভাবে ভিডিওতে প্রকাশ করুন" else "Auto-publish replay to channel videos", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { vm.endLive(activeRoom.id, saveReplayOnEnd) { showEndLiveConfirmDialog = false } },
                    colors = ButtonDefaults.buttonColors(containerColor = LiveRedCta),
                    modifier = Modifier.testTag("confirm_end_live_btn")
                ) { Text(s.endLiveBtn, color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showEndLiveConfirmDialog = false }) { Text(s.declineBtn) } }
        )
    }
}

@Composable
private fun LiveHostSpotlightTile(
    broadcast: LiveBroadcastEntity?,
    hostParticipant: LiveParticipantEntity?,
    isSelfHost: Boolean,
    hasCamPerm: Boolean,
    canControlCamera: Boolean,
    useFrontCam: Boolean,
    isBn: Boolean,
    onFlipCam: () -> Unit,
    onRequestCamPerm: () -> Unit,
    onStartLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF171C36),
        border = BorderStroke(1.5.dp, LiveHeaderPurple),
        modifier = modifier.height(250.dp).testTag("live_host_spotlight_tile")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                broadcast == null -> Column(
                    modifier = Modifier.align(Alignment.Center).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Podcasts, contentDescription = null, tint = LivePurpleSecondary, modifier = Modifier.size(38.dp))
                    Text(if (isBn) "হোস্ট প্রিভিউ" else "Host Preview", color = Color.White, fontWeight = FontWeight.Bold)
                    Button(onClick = onStartLive, colors = ButtonDefaults.buttonColors(containerColor = LiveRedCta)) {
                        Text(if (isBn) "Start Live" else "Go Live", color = Color.White)
                    }
                }
                isSelfHost && (hostParticipant?.isCameraOn != false) && hasCamPerm && canControlCamera -> {
                    CameraLivePreview(modifier = Modifier.fillMaxSize(), useFrontCamera = useFrontCam)
                }
                else -> {
                    TuboxMedia3Player(
                        mediaUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
                        modifier = Modifier.fillMaxSize(),
                        autoPlay = broadcast.isActive
                    )
                }
            }

            if (broadcast != null) {
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Surface(color = LiveRedCta, shape = RoundedCornerShape(14.dp)) {
                        Text("● LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                    Surface(color = Color.Black.copy(alpha = 0.65f), shape = RoundedCornerShape(14.dp)) {
                        Text("👁 ${broadcast.viewerCount}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
                Row(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isSelfHost && hasCamPerm && canControlCamera) {
                        IconButton(onClick = onFlipCam, modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).testTag("live_host_flip_cam_btn")) {
                            Icon(Icons.Filled.Cameraswitch, contentDescription = "Flip Cam", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    } else if (isSelfHost && !hasCamPerm && canControlCamera) {
                        IconButton(onClick = onRequestCamPerm, modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f))) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Enable Cam", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Surface(
                    color = LiveHeaderPurple,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(13.dp))
                        Text(broadcast.channelName, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiGuestTileStageGrid(
    broadcast: LiveBroadcastEntity,
    participants: List<LiveParticipantEntity>,
    currentUserId: String?,
    canManageGuests: Boolean,
    canManageMics: Boolean,
    canControlCamera: Boolean,
    hasCamPerm: Boolean,
    useFrontCam: Boolean,
    onFlipCam: () -> Unit,
    onToggleMic: (String) -> Unit,
    onRemoveGuest: (String) -> Unit
) {
    val active = participants.filter { it.connectionStatus != "DISCONNECTED" }.ifEmpty {
        listOf(
            LiveParticipantEntity(
                id = "fb_${broadcast.id}",
                broadcastId = broadcast.id,
                channelId = broadcast.channelId,
                userId = broadcast.hostUserId,
                channelName = broadcast.channelName,
                role = LiveParticipantRole.HOST.code
            )
        )
    }.take(10)
    val cols = when {
        active.size <= 1 -> 1
        active.size <= 4 -> 2
        else -> 3
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        active.chunked(cols).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { p ->
                    val isSelf = currentUserId != null && p.userId == currentUserId
                    val isHostTile = p.role == LiveParticipantRole.HOST.code
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (active.size == 1) 250.dp else 128.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF191F3C))
                            .border(1.dp, if (isHostTile) LiveHeaderPurple else Color(0xFF334155), RoundedCornerShape(12.dp))
                            .testTag("live_participant_tile_${p.channelId}")
                    ) {
                        if (isSelf && p.isCameraOn && hasCamPerm && canControlCamera) {
                            CameraLivePreview(modifier = Modifier.fillMaxSize(), useFrontCamera = useFrontCam)
                        } else {
                            Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                ChannelAvatar(name = p.channelName, avatarUri = p.channelAvatar, size = 44.dp)
                            }
                        }
                        if (isSelf && p.isCameraOn && hasCamPerm && canControlCamera) {
                            IconButton(
                                onClick = onFlipCam,
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).testTag("live_stage_flip_cam_btn")
                            ) {
                                Icon(Icons.Filled.Cameraswitch, contentDescription = "Flip Camera", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        } else if (canManageGuests && !isHostTile) {
                            IconButton(
                                onClick = { onRemoveGuest(p.id) },
                                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).clip(CircleShape).background(LiveRedMuted.copy(alpha = 0.85f)).testTag("live_remove_guest_${p.channelId}")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove Guest", tint = Color.White, modifier = Modifier.size(13.dp))
                            }
                        }
                        Row(
                            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(p.channelName, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier.size(20.dp).clip(CircleShape).background(if (p.isMicOn) LiveGreenActive else LiveRedMuted).clickable(enabled = canManageMics && (isSelf || canManageGuests)) { onToggleMic(p.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(if (p.isMicOn) Icons.Filled.Mic else Icons.Filled.MicOff, contentDescription = "Mic", tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
                repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LiveIdleHeroBanner(
    myChannel: ChannelEntity?,
    signedIn: Boolean,
    isBn: Boolean,
    onGoLive: () -> Unit,
    onSignIn: () -> Unit,
    onCreateChannel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, LiveHeaderPurple.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth().height(250.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFFFFFFF), LiveSoftPurpleBg))).padding(18.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Filled.Podcasts, contentDescription = null, tint = LiveHeaderPurple, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isBn) "আপনার লাইভ এখন আরও শক্তিশালী" else "YOU DVD Complete Live Studio",
                fontWeight = FontWeight.ExtraBold,
                color = LiveHeaderPurple,
                fontSize = 17.sp
            )
            Text(
                text = if (isBn) "ডকুমেন্ট শেয়ার • ছবি ও ভিডিও প্রদর্শন • ১–১০ জন গেস্ট • অটো পাবলিশ"
                else "Document & Media Sharing • 1–10 Multi-Guest • Voice Chat • Auto Upload",
                fontSize = 12.sp,
                color = Color(0xFF475569),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            when {
                !signedIn -> Button(onClick = onSignIn, colors = ButtonDefaults.buttonColors(containerColor = LiveHeaderPurple)) { Text("Sign In to Go Live", color = Color.White) }
                myChannel == null -> Button(onClick = onCreateChannel, colors = ButtonDefaults.buttonColors(containerColor = LiveHeaderPurple)) { Text("Create Channel", color = Color.White) }
                else -> Button(onClick = onGoLive, colors = ButtonDefaults.buttonColors(containerColor = LiveRedCta)) {
                    Text(if (isBn) "লাইভ শুরু করুন" else "Start Live", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GuestSelectionAndInviteCard(
    s: LiveAndHomeUiStrings,
    config: PlatformConfigEntity,
    gov: LiveGovernanceConfigEntity,
    multiGuestLiveAllowed: Boolean,
    canInviteGuests: Boolean,
    selectedLimit: Int,
    onSelectLimit: (Int) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    invitableChannels: List<ChannelEntity>,
    selectedInviteIds: List<String>,
    maxGuestsAllowed: Int,
    activeBroadcast: LiveBroadcastEntity?,
    canCreateLive: Boolean,
    currentUserSignedIn: Boolean,
    onToggleSelectChannel: (String) -> Unit,
    onSelectAll: () -> Unit,
    onPrimaryAction: () -> Unit,
    onOpenSignIn: () -> Unit,
    onCreateChannel: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE5DEFF)),
        modifier = Modifier.fillMaxWidth().testTag("multi_guest_control_panel")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s.stepSelectParticipants, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1E1B4B))
            (1..10).toList().chunked(5).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { count ->
                        val allowed = count <= gov.maxGuestsLimit && (if (count == 1) config.singleLiveEnabled else multiGuestLiveAllowed)
                        val picked = selectedLimit == count
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (picked) LiveSoftPurpleBg else Color(0xFFF8FAFC),
                            border = BorderStroke(if (picked) 1.5.dp else 1.dp, if (picked) LiveHeaderPurple else Color(0xFFE2E8F0)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = allowed) { onSelectLimit(count) }
                                .padding(vertical = 6.dp)
                                .testTag("participant_limit_tile_$count")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 4.dp)) {
                                Text("$count ${s.personUnit}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (allowed) Color(0xFF0F172A) else Color(0xFF94A3B8))
                            }
                        }
                    }
                }
            }

            if (multiGuestLiveAllowed && canInviteGuests && selectedLimit > 1) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text(s.searchChannelHint, fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("live_invite_channel_search_input")
                    )
                    Button(
                        onClick = onSelectAll,
                        colors = ButtonDefaults.buttonColors(containerColor = LiveHeaderPurple),
                        modifier = Modifier.testTag("live_invite_select_all_btn")
                    ) { Text(s.selectAll, fontSize = 11.sp, color = Color.White) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(invitableChannels, key = { it.id }) { ch ->
                        val picked = ch.id in selectedInviteIds
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(64.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (picked) LiveSoftPurpleBg else Color.Transparent)
                                .clickable { onToggleSelectChannel(ch.id) }
                                .padding(4.dp)
                                .testTag("live_invite_channel_item_${ch.id}")
                        ) {
                            ChannelAvatar(name = ch.name, avatarUri = ch.avatarUri, size = 38.dp)
                            Text(ch.name, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            when {
                !currentUserSignedIn -> Button(onClick = onOpenSignIn, modifier = Modifier.fillMaxWidth()) { Text("Sign In to Go Live") }
                !canCreateLive -> Button(onClick = onCreateChannel, modifier = Modifier.fillMaxWidth()) { Text("Approved Channel Required") }
                activeBroadcast?.isActive == true && !canInviteGuests -> Unit
                else -> Button(
                    onClick = onPrimaryAction,
                    colors = ButtonDefaults.buttonColors(containerColor = LiveHeaderPurple),
                    modifier = Modifier.fillMaxWidth().testTag("live_send_invitation_cta")
                ) {
                    Icon(if (activeBroadcast?.isActive == true) Icons.AutoMirrored.Filled.Send else Icons.Filled.Podcasts, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (activeBroadcast?.isActive == true) "${s.sendInvitation} (${selectedInviteIds.size})" else s.startLiveNow, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun IncomingLiveInvitationsBanner(
    invitations: List<com.example.data.local.LiveInvitationEntity>,
    s: LiveAndHomeUiStrings,
    onAccept: (com.example.data.local.LiveInvitationEntity) -> Unit,
    onDecline: (com.example.data.local.LiveInvitationEntity) -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = LiveSoftPurpleBg),
        border = BorderStroke(1.5.dp, LiveHeaderPurple),
        modifier = Modifier.fillMaxWidth().testTag("incoming_live_invitations_banner")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s.incomingInvitesTitle, fontWeight = FontWeight.Bold, color = Color(0xFF1E1B4B))
            invitations.forEach { inv ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChannelAvatar(name = inv.hostChannelName, avatarUri = "", size = 34.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(inv.hostChannelName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Invited ${inv.invitedChannelName}", fontSize = 11.sp, color = Color(0xFF475569))
                    }
                    Button(
                        onClick = { onAccept(inv) },
                        colors = ButtonDefaults.buttonColors(containerColor = LiveGreenActive),
                        modifier = Modifier.testTag("accept_live_invite_${inv.id}")
                    ) { Text(s.acceptJoinBtn, color = Color.White, fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { onDecline(inv) },
                        modifier = Modifier.testTag("decline_live_invite_${inv.id}")
                    ) { Text(s.declineBtn, fontSize = 11.sp) }
                }
            }
        }
    }
}
