package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.model.AudienceType
import com.example.model.CommentPolicy
import com.example.model.ContentType
import com.example.model.MonetizationStatus
import com.example.model.PublishStatus
import com.example.model.VideoAspectRatio
import com.example.model.VideoResolutionOption
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.components.TuboxVideoCard
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatDuration
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun VideoWatchScreen(
    videoId: String,
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onBack: () -> Unit,
    onOpenSignIn: () -> Unit,
    onMessageCreator: (String) -> Unit,
    onOpenChannel: (String) -> Unit = {},
    onOpenTimeManagement: () -> Unit = {}
) {
    val context = LocalContext.current
    var activeVideoId by remember(videoId) { mutableStateOf(videoId) }
    var watchStack by remember(videoId) { mutableStateOf<List<String>>(emptyList()) }

    fun handleBack() {
        if (watchStack.isNotEmpty()) {
            activeVideoId = watchStack.last()
            watchStack = watchStack.dropLast(1)
        } else {
            onBack()
        }
    }

    BackHandler(enabled = watchStack.isNotEmpty()) {
        handleBack()
    }

    val video by remember(activeVideoId) { vm.repository.observeVideo(activeVideoId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val allVideos by vm.allVideos.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val subs by vm.mySubscriptions.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI
    val currentResolution by vm.videoResolution.collectAsStateWithLifecycle()
    val savedVideos by vm.mySavedVideos.collectAsStateWithLifecycle()
    val downloadedVideos by vm.myDownloadedVideos.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val simpleConfig by vm.simpleVideoConfig.collectAsStateWithLifecycle()
    val adPlatformConfig by vm.adPlatformConfig.collectAsStateWithLifecycle()
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    val allAdCampaigns by vm.allAdCampaigns.collectAsStateWithLifecycle()
    val allPromotionControls by vm.allPromotionControls.collectAsStateWithLifecycle()
    val myWatchHistory by vm.myWatchHistory.collectAsStateWithLifecycle()
    val watchAccessDecision by vm.watchAccessDecision.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val comments by remember(activeVideoId) { vm.repository.observeVideoComments(activeVideoId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val isLiked by remember(activeVideoId, currentUser?.id) {
        val uid = currentUser?.id
        if (uid == null) kotlinx.coroutines.flow.flowOf(false)
        else vm.repository.observeUserVideoLike(activeVideoId, uid)
    }.collectAsStateWithLifecycle(initialValue = false)

    LaunchedEffect(activeVideoId) {
        vm.recordVideoViewStart(activeVideoId)
        listState.scrollToItem(0)
    }

    var commentText by remember { mutableStateOf("") }
    var showDetailsExpanded by remember { mutableStateOf(false) }
    var showCommentsExpanded by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    var isCopyrightClaim by remember { mutableStateOf(false) }
    var copyrightProof by remember { mutableStateOf("") }
    var isPlayerFullScreen by remember { mutableStateOf(false) }

    val v = video
    if (v == null) {
        Box(modifier = Modifier.fillMaxSize()) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .testTag("watch_back_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back_navigation)
                )
            }
        }
        return
    }

    if (!config.guestWatchingEnabled && currentUser == null) {
        Box(modifier = Modifier.fillMaxSize()) {
            com.example.ui.components.EmptyStateView(
                icon = Icons.Filled.Lock,
                title = "Sign In Required",
                subtitle = "Guest watching is currently disabled by YOU DVD Owner. Please sign in to watch videos.",
                actionLabel = strings.signIn,
                onAction = onOpenSignIn
            )
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .testTag("watch_back_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back_navigation)
                )
            }
        }
        return
    }

    if (userSettings.familyRestrictedMode && v.audienceType == AudienceType.ADULTS_18_PLUS) {
        Box(modifier = Modifier.fillMaxSize()) {
            com.example.ui.components.EmptyStateView(
                icon = Icons.Filled.FamilyRestroom,
                title = if (isBn) "ফ্যামিলি রেস্ট্রিক্টেড মোড চালু" else "Restricted Mode Active",
                subtitle = if (isBn) "১৮+ ভিডিও দেখার জন্য ফ্যামিলি সেন্টার সেটিংস থেকে রেস্ট্রিক্টেড মোড বন্ধ করুন।" else "This 18+ video is hidden because Family Center Restricted Mode is enabled.",
                actionLabel = if (isBn) "ফিরে যান" else "Go Back",
                onAction = { handleBack() }
            )
            IconButton(
                onClick = { handleBack() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .testTag("watch_back_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back_navigation)
                )
            }
        }
        return
    }

    val channelMap = remember(channels) { channels.associateBy { it.id } }
    val subbedIds = remember(subs) { subs.map { it.channelId }.toSet() }
    val channel = channelMap[v.channelId]
    val isVideoOwner = currentUser?.id != null && currentUser?.id == channel?.ownerUserId

    if (v.publishStatus == PublishStatus.DRAFT && !isVideoOwner) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("private_video_access_blocked")
        ) {
            com.example.ui.components.EmptyStateView(
                icon = Icons.Filled.Lock,
                title = if (isBn) "প্রাইভেট ভিডিও" else "Private Video",
                subtitle = if (isBn) "এই ভিডিওটি শুধুমাত্র চ্যানেল মালিকের জন্য সংরক্ষিত।" else "This video is private and can only be viewed by the channel owner.",
                actionLabel = if (isBn) "ফিরে যান" else "Go Back",
                onAction = { handleBack() }
            )
            IconButton(
                onClick = { handleBack() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .testTag("watch_back_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back_navigation)
                )
            }
        }
        return
    }

    val cutSegment = remember(v.cutSegmentSpec) { com.example.model.StudioCutSegment.parse(v.cutSegmentSpec) }
    val isSubscribed = v.channelId in subbedIds
    val viewerCountryCode = remember(language) { com.example.model.AdCountryOption.fromLanguage(language) }
    val enabledAdTypes = remember(adPlatformConfig.enabledAdTypesCsv) {
        vm.repository.adEngine.parseEnabledAdTypeCodes(adPlatformConfig)
    }
    val matchedRunningAd = remember(allAdCampaigns, v.channelId, channel?.name, viewerCountryCode, enabledAdTypes, adPlatformConfig) {
        if (!config.adsEnabled) null
        else vm.repository.adEngine.findMatchingRunningAd(
            campaigns = allAdCampaigns,
            videoChannelId = v.channelId,
            videoChannelName = channel?.name.orEmpty(),
            viewerCountryCode = viewerCountryCode,
            enabledTypeCodes = enabledAdTypes,
            placementSlot = com.example.model.AdPlacementSlot.VIDEO_PLAYER_BEFORE,
            adConfig = adPlatformConfig
        )
    }
    val relatedSponsoredAd = remember(allAdCampaigns, v.channelId, channel?.name, viewerCountryCode, enabledAdTypes, adPlatformConfig) {
        if (!config.adsEnabled || !adPlatformConfig.placementRelatedVideosEnabled) null
        else vm.repository.adEngine.findMatchingRunningAd(
            campaigns = allAdCampaigns,
            videoChannelId = v.channelId,
            videoChannelName = channel?.name.orEmpty(),
            viewerCountryCode = viewerCountryCode,
            enabledTypeCodes = enabledAdTypes,
            placementSlot = com.example.model.AdPlacementSlot.RELATED_VIDEOS,
            adConfig = adPlatformConfig
        ) ?: vm.repository.adEngine.findMatchingRunningBannerAds(
            campaigns = allAdCampaigns,
            viewerCountryCode = viewerCountryCode,
            placementSlot = com.example.model.AdPlacementSlot.RELATED_VIDEOS,
            adConfig = adPlatformConfig
        ).firstOrNull()
    }
    val showSkippableAd = config.adsEnabled &&
        adPlatformConfig.placementPlayerBeforeEnabled &&
        (matchedRunningAd != null || channel?.monetizationStatus == MonetizationStatus.APPROVED)
    val isSaved = savedVideos.any { it.videoId == v.id }
    val downloadedRecord = downloadedVideos.firstOrNull { it.videoId == v.id }
    val isDownloaded = downloadedRecord != null
    val effectiveMediaUri = downloadedRecord?.localFilePath?.takeIf { File(it).exists() } ?: v.mediaUri

    val selectedRatio = VideoAspectRatio.fromCode(v.aspectRatio)
    val effectiveRatio = if (v.contentType == ContentType.LONG) VideoAspectRatio.RATIO_16_9 else selectedRatio

    val isLongVideo = v.contentType == ContentType.LONG
    val playerEnabled = !isLongVideo || simpleConfig.effectivePlayerEnabled
    val qualityEnabled = !isLongVideo || simpleConfig.effectiveQualityEnabled
    val descriptionEnabled = !isLongVideo || simpleConfig.effectiveDescriptionEnabled
    val categoryEnabled = !isLongVideo || simpleConfig.effectiveCategoryEnabled
    val likeEnabled = !isLongVideo || simpleConfig.effectiveLikeEnabled
    val commentEnabled = config.commentsEnabled && (!isLongVideo || simpleConfig.effectiveCommentEnabled)
    val shareEnabled = !isLongVideo || simpleConfig.effectiveShareEnabled
    val saveEnabled = !isLongVideo || simpleConfig.effectiveSaveEnabled
    val reportEnabled = !isLongVideo || simpleConfig.effectiveReportEnabled

    val upNextVideos = remember(allVideos, v.id, v.channelId, userSettings.familyRestrictedMode, config.shortsEnabled, simpleConfig.isSystemActive, allPromotionControls, myWatchHistory, adPlatformConfig) {
        val visible = allVideos.filter { cand ->
            cand.id != v.id &&
                cand.isApproved &&
                !cand.isDisabled &&
                !cand.isArchived &&
                cand.publishStatus == PublishStatus.PUBLISHED &&
                (simpleConfig.isSystemActive || cand.contentType != ContentType.LONG) &&
                (config.shortsEnabled || cand.contentType != ContentType.SHORT) &&
                (!userSettings.familyRestrictedMode || cand.audienceType != AudienceType.ADULTS_18_PLUS)
        }
        val ranked = vm.rankFeedVideos(visible, myWatchHistory, allPromotionControls, adPlatformConfig)
        ranked.filter { it.channelId != v.channelId } + ranked.filter { it.channelId == v.channelId }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Pinned Top Player: Long videos play in exact 16:9 while viewer browses other channels below
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            val playerModifier = when (effectiveRatio) {
                VideoAspectRatio.RATIO_9_16 -> Modifier
                    .heightIn(max = 420.dp)
                    .aspectRatio(9f / 16f)
                VideoAspectRatio.RATIO_16_9 -> Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            }
            val isMeteredCellular = remember(context) { vm.repository.isOnMeteredCellular(context) }
            val effectiveMaxHeightPx = when {
                userSettings.dataSaverEnabled ->
                    minOf(currentResolution.maxHeightPx, VideoResolutionOption.P360.maxHeightPx)
                userSettings.limitMobileDataQuality && isMeteredCellular ->
                    minOf(currentResolution.maxHeightPx, VideoResolutionOption.P480.maxHeightPx)
                else -> currentResolution.maxHeightPx
            }
            if (!playerEnabled) {
                Box(
                    modifier = playerModifier.background(Color(0xFF101322)).testTag("player_disabled_by_owner_box"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(Icons.Filled.PlayDisabled, contentDescription = null, tint = TuboxCrimson, modifier = Modifier.size(36.dp))
                        Text(
                            text = if (isBn) "ভিডিও প্লেয়ার Owner দ্বারা বন্ধ আছে" else "Video Player disabled by Owner",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else if (!watchAccessDecision.allowedToPlayVideos) {
                VideoPlaybackTimeBlockOverlay(
                    decision = watchAccessDecision,
                    language = language,
                    isBn = isBn,
                    onActivateEmergencyOverride = { vm.activateEmergencyOverride() },
                    onOpenTimeManagement = onOpenTimeManagement,
                    onBack = { handleBack() },
                    modifier = playerModifier
                )
            } else if (!isPlayerFullScreen) {
                TuboxMedia3Player(
                    mediaUri = effectiveMediaUri,
                    modifier = playerModifier,
                    autoPlay = if (isLongVideo) simpleConfig.playerAutoPlayEnabled else true,
                    trimStartSeconds = v.trimStartSeconds,
                    trimEndSeconds = v.trimEndSeconds,
                    cutStartSeconds = cutSegment?.startSeconds ?: 0L,
                    cutEndSeconds = cutSegment?.endSeconds ?: 0L,
                    muteAudio = v.muteAudio,
                    filterPreset = v.filterPreset,
                    textOverlaySpec = v.textOverlaySpec,
                    showPreRollAd = showSkippableAd,
                    adSkipSeconds = matchedRunningAd?.skipAfterSecondsRule ?: config.adSkipSeconds,
                    isAdSkippable = matchedRunningAd?.isSkippableRule ?: true,
                    adDurationSeconds = matchedRunningAd?.durationSeconds ?: 15,
                    activeAdCompany = matchedRunningAd?.companyName,
                    activeAdTitle = matchedRunningAd?.adVideoTitle,
                    activeAdMediaUri = matchedRunningAd?.adVideoUri,
                    onAdImpression = {
                        matchedRunningAd?.let { vm.recordAdImpression(it.id) }
                    },
                    onAdSkipped = {
                        matchedRunningAd?.let {
                            vm.recordAdPlaybackEvent(it.id, com.example.data.repository.AdPlaybackEventType.SKIPPED)
                        }
                    },
                    onAdCompleted = {
                        matchedRunningAd?.let {
                            vm.recordAdPlaybackEvent(it.id, com.example.data.repository.AdPlaybackEventType.COMPLETED)
                        }
                    },
                    onAdSecondsTick = { sec ->
                        matchedRunningAd?.let {
                            vm.recordAdPlaybackEvent(it.id, com.example.data.repository.AdPlaybackEventType.SECONDS_WATCHED, sec)
                        }
                    },
                    enableScrubbingControls = true,
                    maxVideoHeightPx = effectiveMaxHeightPx,
                    captionsEnabled = userSettings.captionsEnabled && (!isLongVideo || simpleConfig.playerCaptionEnabled),
                    accessibilityControlsEnabled = userSettings.accessibilityControlsEnabled,
                    showPlayPauseControl = !isLongVideo || simpleConfig.playerPlayPauseEnabled,
                    showFullScreenControl = !isLongVideo || simpleConfig.playerFullScreenEnabled,
                    showVolumeControl = !isLongVideo || simpleConfig.playerVolumeEnabled,
                    showProgressBarControl = !isLongVideo || simpleConfig.playerProgressBarEnabled,
                    showPlaybackSpeedControl = !isLongVideo || simpleConfig.playerPlaybackSpeedEnabled,
                    showCaptionControl = !isLongVideo || simpleConfig.playerCaptionEnabled,
                    isFullScreen = isPlayerFullScreen,
                    onToggleFullScreen = { fs -> isPlayerFullScreen = fs },
                    onWatchProgress = { delta, completed ->
                        vm.recordWatchSession(v.id, delta, completed)
                        if (completed && userSettings.autoplayNextVideo && upNextVideos.isNotEmpty()) {
                            val nextId = upNextVideos.first().id
                            watchStack = watchStack + activeVideoId
                            activeVideoId = nextId
                        }
                    }
                )
            } else {
                Spacer(modifier = playerModifier)
            }
            IconButton(
                onClick = { handleBack() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .testTag("watch_back_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back_navigation),
                    tint = Color.White
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val sizeLabel = if (v.fileSizeMb > 0.0) " • ${"%.1f".format(v.fileSizeMb)} MB" else ""
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDetailsExpanded = !showDetailsExpanded }
                ) {
                    Text(v.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (v.tagline.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(v.tagline, style = MaterialTheme.typography.labelLarge, color = TuboxAmber)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val categoryPart = if (categoryEnabled) " • ${v.category}" else ""
                        Text(
                            "${formatCompactCount(v.views)} ${strings.viewsLabel}$categoryPart • ${formatDuration(v.durationSeconds)} • ${effectiveRatio.code}$sizeLabel",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (showDetailsExpanded) {
                                if (isBn) "কম দেখুন" else "Less"
                            } else {
                                if (isBn) "...আরও" else "...more"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                AnimatedVisibility(visible = showDetailsExpanded) {
                    Column(
                        modifier = Modifier.padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = {},
                                label = { Text(v.audienceType.displayName) },
                                leadingIcon = {
                                    Icon(
                                        if (v.audienceType == AudienceType.MADE_FOR_KIDS) Icons.Filled.ChildCare else Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                            AssistChip(
                                onClick = {},
                                label = { Text(if (v.isAiGenerated) "AI-Generated: Yes" else "Original Content") },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (v.isAiGenerated) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer
                                )
                            )
                        }
                        if (v.hasPaidPromotion) {
                            Text(
                                "Includes paid promotion",
                                style = MaterialTheme.typography.labelMedium,
                                color = TuboxAmber
                            )
                        }
                        if (qualityEnabled) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    Icon(
                                        Icons.Filled.Hd,
                                        contentDescription = "Resolution",
                                        tint = TuboxAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                items(VideoResolutionOption.entries) { res ->
                                    FilterChip(
                                        selected = currentResolution == res,
                                        onClick = { vm.setVideoResolution(res) },
                                        label = { Text(res.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("watch_res_${res.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Channel Bar + Subscribe beside name (clickable to visit Channel Page)
            item {
                Card(
                    modifier = Modifier.clickable { onOpenChannel(v.channelId) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChannelAvatar(
                            name = channel?.name ?: "Creator",
                            avatarUri = channel?.avatarUri ?: "",
                            size = 42.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = channel?.name ?: "YOU DVD Creator",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Button(
                                    onClick = {
                                        if (currentUser == null) {
                                            vm.notifySignInRequired(strings.guestModeNotice)
                                            onOpenSignIn()
                                        } else {
                                            vm.toggleSubscription(v.channelId)
                                        }
                                    },
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("watch_subscribe_btn"),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSubscribed) MaterialTheme.colorScheme.surfaceVariant else TuboxCrimson,
                                        contentColor = if (isSubscribed) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                                    )
                                ) {
                                    Text(
                                        if (isSubscribed) strings.subscribed else strings.subscribe,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Text(
                                "${formatCompactCount((channel?.subscriberCount ?: 0).toLong())} Followers (${channel?.subscriberCount ?: 0})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Action chips: Like, Comment, Save, Download, Share, Message, Report
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (likeEnabled) {
                        item {
                            FilledTonalButton(
                                onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else {
                                        vm.toggleLike(v.id)
                                    }
                                },
                                modifier = Modifier.testTag("watch_like_btn")
                            ) {
                                Icon(
                                    Icons.Filled.ThumbUp,
                                    contentDescription = strings.like,
                                    tint = if (isLiked) TuboxCrimson else LocalContentColor.current,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("${v.likes}")
                            }
                        }
                    }

                    if (commentEnabled) {
                        item {
                            FilledTonalButton(
                                onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else {
                                        showCommentsExpanded = true
                                        scope.launch { listState.animateScrollToItem(3) }
                                    }
                                },
                                modifier = Modifier.testTag("watch_comment_scroll_btn")
                            ) {
                                Icon(Icons.Filled.Comment, contentDescription = strings.comment, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("${comments.size}")
                            }
                        }
                    }

                    if (saveEnabled) {
                        item {
                            FilledTonalButton(
                                onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else {
                                        vm.toggleSaveVideo(v.id)
                                    }
                                },
                                modifier = Modifier.testTag("watch_save_btn")
                            ) {
                                Icon(
                                    if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = "Save Video",
                                    tint = if (isSaved) TuboxAmber else LocalContentColor.current,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSaved) "Saved" else "Save")
                            }
                        }
                    }

                    if (config.downloadsEnabled) {
                        item {
                            FilledTonalButton(
                                onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else if (isDownloaded) {
                                        vm.removeDownload(v.id)
                                    } else {
                                        vm.downloadVideo(v, currentResolution)
                                    }
                                },
                                modifier = Modifier.testTag("watch_download_btn")
                            ) {
                                Icon(
                                    if (isDownloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                                    contentDescription = "Download Video",
                                    tint = if (isDownloaded) TuboxEmerald else LocalContentColor.current,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isDownloaded) "Downloaded" else "Download")
                            }
                        }
                    }

                    if (shareEnabled) {
                        item {
                            FilledTonalButton(
                                onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else {
                                        vm.recordShare(v.id)
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Watch '${v.title}' on YOU DVD!")
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(shareIntent, strings.share))
                                        }.onFailure {
                                            vm.notifySignInRequired("No compatible share app found.")
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("watch_share_btn")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = strings.share, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share (${v.shares})")
                            }
                        }
                    }

                    if (channel != null && currentUser != null && channel.ownerUserId != currentUser?.id) {
                        item {
                            FilledTonalButton(onClick = { onMessageCreator(channel.ownerUserId) }) {
                                Icon(Icons.Filled.Mail, contentDescription = "Message Creator", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    if (reportEnabled) {
                        item {
                            OutlinedButton(
                                onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else {
                                        showReportDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("watch_report_btn")
                            ) {
                                Icon(Icons.Filled.Flag, contentDescription = strings.report, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            if (showDetailsExpanded && descriptionEnabled && v.description.isNotBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(v.description, style = MaterialTheme.typography.bodyMedium)
                            if (v.tags.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    v.tags.split(",").joinToString(" ") { "#${it.trim()}" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Brand / Company Collaboration & Parcel Shipping Description Box (when expanded)
            if (showDetailsExpanded && channel != null && channel.monetizationStatus == MonetizationStatus.APPROVED &&
                (channel.businessCollabBox.isNotBlank() || channel.businessContactEmail.isNotBlank())
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.BusinessCenter, contentDescription = null, tint = TuboxAmber)
                                Text("Brand Sponsorship & Product Shipping Desk", style = MaterialTheme.typography.titleMedium)
                            }
                            if (channel.businessCollabBox.isNotBlank()) {
                                Text(channel.businessCollabBox, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (channel.businessContactEmail.isNotBlank()) {
                                Text("Business Email: ${channel.businessContactEmail}", style = MaterialTheme.typography.labelLarge, color = TuboxEmerald)
                            }
                        }
                    }
                }
            }

            if (commentEnabled) {
                // Compact YouTube-style Comments Box (click to expand/write comments)
                item {
                    Card(
                        onClick = { showCommentsExpanded = !showCommentsExpanded },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watch_comments_card")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${strings.comment} (${comments.size})", style = MaterialTheme.typography.titleMedium)
                                Icon(
                                    imageVector = if (showCommentsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = null
                                )
                            }
                            if (!showCommentsExpanded && comments.isNotEmpty()) {
                                Text(
                                    text = "${comments.first().authorName}: ${comments.first().text}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            AnimatedVisibility(visible = showCommentsExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (v.commentPolicy == CommentPolicy.DISABLED) {
                                        Text(
                                            "Comments are turned off for this video.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else if (currentUser == null) {
                                        OutlinedCard(
                                            onClick = onOpenSignIn,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                strings.guestModeNotice,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = commentText,
                                                onValueChange = { commentText = it },
                                                modifier = Modifier.weight(1f).testTag("comment_input"),
                                                placeholder = {
                                                    Text(
                                                        if (v.commentPolicy == CommentPolicy.HOLD_FOR_REVIEW) {
                                                            "Add comment (held for creator review)..."
                                                        } else {
                                                            "Add a public comment..."
                                                        }
                                                    )
                                                },
                                                singleLine = true
                                            )
                                            IconButton(
                                                onClick = {
                                                    vm.postComment(v.id, commentText) { commentText = "" }
                                                },
                                                modifier = Modifier.minimumInteractiveComponentSize().testTag("post_comment_btn")
                                            ) {
                                                Icon(Icons.Filled.Send, contentDescription = "Post comment")
                                            }
                                        }
                                    }
                                    comments.forEach { comment ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp).fillMaxWidth()) {
                                                Text(comment.authorName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                                                Spacer(Modifier.height(2.dp))
                                                Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Other Channels' Videos Feed Below Playing Video (YouTube-style Up Next)
            if (relatedSponsoredAd != null) {
                item {
                    LaunchedEffect(relatedSponsoredAd.id) {
                        vm.recordAdImpression(relatedSponsoredAd.id)
                    }
                    OutlinedCard(
                        onClick = {
                            vm.recordAdPlaybackEvent(relatedSponsoredAd.id, com.example.data.repository.AdPlaybackEventType.CLICK)
                            if (relatedSponsoredAd.targetChannelId.isNotBlank()) {
                                onOpenChannel(relatedSponsoredAd.targetChannelId)
                            }
                        },
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.fillMaxWidth().testTag("related_sponsored_ad_${relatedSponsoredAd.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "Sponsored • ${relatedSponsoredAd.companyName}" else "Sponsored • ${relatedSponsoredAd.companyName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TuboxAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = relatedSponsoredAd.adVideoTitle.ifBlank { relatedSponsoredAd.companyName },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Icon(Icons.Filled.OpenInNew, contentDescription = "Open Sponsored Ad", tint = TuboxCrimson)
                        }
                    }
                }
            }
            if (upNextVideos.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            Icons.Filled.PlayCircleOutline,
                            contentDescription = null,
                            tint = TuboxCrimson
                        )
                        Text(
                            text = if (isBn) "অন্যান্য চ্যানেলের ভিডিও" else "More videos from other channels",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                items(upNextVideos, key = { it.id }) { nextVideo ->
                    TuboxVideoCard(
                        video = nextVideo,
                        channel = channelMap[nextVideo.channelId],
                        isSubscribed = nextVideo.channelId in subbedIds,
                        strings = strings,
                        onWatchClick = {
                            watchStack = watchStack + v.id
                            activeVideoId = nextVideo.id
                        },
                        onSubscribeClick = {
                            if (currentUser == null) {
                                vm.notifySignInRequired(strings.guestModeNotice)
                                onOpenSignIn()
                            } else {
                                vm.toggleSubscription(nextVideo.channelId)
                            }
                        },
                        onChannelClick = { onOpenChannel(nextVideo.channelId) },
                        modifier = Modifier.testTag("up_next_video_${nextVideo.id}")
                    )
                }
            }
        }
    }

    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(if (isCopyrightClaim) strings.copyrightReport else strings.report) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isCopyrightClaim, onCheckedChange = { isCopyrightClaim = it })
                        Text("This is a Copyright / Ownership Complaint")
                    }
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it },
                        label = { Text("Reason / Violation Details") }
                    )
                    if (isCopyrightClaim) {
                        OutlinedTextField(
                            value = copyrightProof,
                            onValueChange = { copyrightProof = it },
                            label = { Text("Original Work / License Reference") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.submitReport(
                        targetType = "VIDEO",
                        targetId = v.id,
                        targetTitle = v.title,
                        reason = reportReason,
                        isCopyright = isCopyrightClaim,
                        proof = copyrightProof
                    ) {
                        reportReason = ""
                        copyrightProof = ""
                        showReportDialog = false
                    }
                }) {
                    Text("Submit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (isPlayerFullScreen && playerEnabled) {
        Dialog(
            onDismissRequest = { isPlayerFullScreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("watch_fullscreen_player_dialog")
            ) {
                TuboxMedia3Player(
                    mediaUri = effectiveMediaUri,
                    modifier = Modifier.fillMaxSize(),
                    autoPlay = if (isLongVideo) simpleConfig.playerAutoPlayEnabled else true,
                    trimStartSeconds = v.trimStartSeconds,
                    trimEndSeconds = v.trimEndSeconds,
                    cutStartSeconds = cutSegment?.startSeconds ?: 0L,
                    cutEndSeconds = cutSegment?.endSeconds ?: 0L,
                    muteAudio = v.muteAudio,
                    filterPreset = v.filterPreset,
                    textOverlaySpec = v.textOverlaySpec,
                    enableScrubbingControls = true,
                    captionsEnabled = userSettings.captionsEnabled && (!isLongVideo || simpleConfig.playerCaptionEnabled),
                    accessibilityControlsEnabled = userSettings.accessibilityControlsEnabled,
                    showPlayPauseControl = !isLongVideo || simpleConfig.playerPlayPauseEnabled,
                    showFullScreenControl = true,
                    showVolumeControl = !isLongVideo || simpleConfig.playerVolumeEnabled,
                    showProgressBarControl = !isLongVideo || simpleConfig.playerProgressBarEnabled,
                    showPlaybackSpeedControl = !isLongVideo || simpleConfig.playerPlaybackSpeedEnabled,
                    showCaptionControl = !isLongVideo || simpleConfig.playerCaptionEnabled,
                    isFullScreen = true,
                    onToggleFullScreen = { fs -> isPlayerFullScreen = fs },
                    onWatchProgress = { delta, completed ->
                        vm.recordWatchSession(v.id, delta, completed)
                    }
                )
            }
        }
    }
}
