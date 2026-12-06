package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ai.ShortsAdDecisionEngine
import com.example.ai.ShortsFullScreenAdDecision
import com.example.data.local.*
import com.example.data.repository.AdPlaybackEventType
import com.example.localization.OwnerShortsLocalization
import com.example.localization.TuboxUiStrings
import com.example.model.AdCountryOption
import com.example.model.AdPlacementSlot
import com.example.model.AppLanguage
import com.example.model.AudienceType
import com.example.model.ContentType
import com.example.ui.components.*
import com.example.ui.theme.BrandNeonCyan
import com.example.ui.theme.BrandNeonMagenta
import com.example.ui.theme.BrandVibrantPurple
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf

@Composable
fun FullScreenShortsPlayer(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onBackToHome: () -> Unit,
    onOpenChannel: (String) -> Unit = {},
    onOpenSignIn: () -> Unit = {},
    onOpenRemixUpload: () -> Unit = {},
    onOpenTimeManagement: () -> Unit = {}
) {
    BackHandler { onBackToHome() }

    val context = LocalContext.current
    val videos by vm.allVideos.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val allPlaylists by vm.allPlaylists.collectAsStateWithLifecycle()
    val subs by vm.mySubscriptions.collectAsStateWithLifecycle()
    val likedVideoIds by vm.myLikedVideoIds.collectAsStateWithLifecycle()
    val selectedShortSessionId by vm.selectedShortSessionVideoId.collectAsStateWithLifecycle()
    val savedVideos by vm.mySavedVideos.collectAsStateWithLifecycle()
    val downloadedVideos by vm.myDownloadedVideos.collectAsStateWithLifecycle()
    val myPlaylists by vm.myPlaylists.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    val aiPermissions by vm.aiSettingPermissions.collectAsStateWithLifecycle()
    val adPlatformConfig by vm.adPlatformConfig.collectAsStateWithLifecycle()
    val allAdCampaigns by vm.allAdCampaigns.collectAsStateWithLifecycle()
    val allPromotionControls by vm.allPromotionControls.collectAsStateWithLifecycle()
    val myWatchHistory by vm.myWatchHistory.collectAsStateWithLifecycle()
    val watchAccessDecision by vm.watchAccessDecision.collectAsStateWithLifecycle()
    val shortsConfig by vm.shortsSystemConfig.collectAsStateWithLifecycle()
    val shortsAdLibrary by vm.shortsAdLibrary.collectAsStateWithLifecycle()
    val shortsChannelAssignments by vm.shortsChannelAdAssignments.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI

    if (!watchAccessDecision.allowedToPlayVideos) {
        VideoPlaybackTimeBlockOverlay(
            decision = watchAccessDecision,
            language = language,
            isBn = isBn,
            onActivateEmergencyOverride = { vm.activateEmergencyOverride() },
            onOpenTimeManagement = onOpenTimeManagement,
            onBack = onBackToHome,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    if (!config.shortsEnabled || !shortsConfig.effectiveViewerEnabled) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            EmptyStateView(
                icon = Icons.Filled.SlowMotionVideo,
                title = if (isBn) "শর্টস ভিডিও বন্ধ আছে" else "Shorts Feed Disabled",
                subtitle = if (isBn) "অ্যাপ মালিক বর্তমানে শর্টস ভিডিও অপশন বন্ধ রেখেছেন।"
                else "Shorts feed is currently turned off by the YOU DVD Owner.",
                actionLabel = if (isBn) "হোমে ফিরুন" else "Back to Home",
                onAction = onBackToHome
            )
        }
        return
    }

    if (!config.guestWatchingEnabled && currentUser == null) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(14.dp)
                    .align(Alignment.TopStart)
                    .clickable { onBackToHome() }
                    .testTag("shorts_back_btn")
            ) {
                YouDvdShortsBackButtonBadge()
            }
            EmptyStateView(
                icon = Icons.Filled.Lock,
                title = if (isBn) "সাইন ইন প্রয়োজন" else "Sign In Required",
                subtitle = if (isBn) "গেস্ট ভিডিও দেখা বর্তমানে বন্ধ আছে। শর্টস দেখতে আগে সাইন ইন করুন।"
                else "Guest watching is disabled. Sign in to watch Shorts.",
                actionLabel = strings.signIn,
                onAction = onOpenSignIn
            )
        }
        return
    }

    val permMap = remember(aiPermissions) { aiPermissions.associateBy { it.settingKey } }
    fun isOwnerShortOptionEnabled(key: String): Boolean = permMap[key]?.aiAllowedToControl ?: true

    val notInterestedIds = remember(userSettings.notInterestedVideoIdsCsv) {
        userSettings.notInterestedVideoIds()
    }
    var lastHiddenShortId by remember { mutableStateOf<String?>(null) }

    val subbedIds = remember(subs) { subs.map { it.channelId }.toSet() }
    val likedIdsSet = remember(likedVideoIds) { likedVideoIds.toSet() }

    val shorts = remember(
        videos,
        channels,
        allPlaylists,
        selectedShortSessionId,
        userSettings.familyRestrictedMode,
        notInterestedIds,
        allPromotionControls,
        myWatchHistory,
        subbedIds,
        likedIdsSet,
        adPlatformConfig
    ) {
        vm.buildShortsSessionFeed(
            allVideos = videos,
            channels = channels,
            playlists = allPlaylists,
            selectedShortId = selectedShortSessionId,
            watchHistory = myWatchHistory,
            subscribedChannelIds = subbedIds,
            likedVideoIds = likedIdsSet,
            notInterestedIds = notInterestedIds,
            familyRestrictedMode = userSettings.familyRestrictedMode,
            promos = allPromotionControls,
            adConfig = adPlatformConfig
        )
    }

    val adaptiveMaxVideoHeightPx = remember(
        context,
        userSettings.dataSaverEnabled,
        userSettings.limitMobileDataQuality
    ) {
        resolveAdaptiveMaxVideoHeightPx(
            context = context,
            dataSaverEnabled = userSettings.dataSaverEnabled,
            limitMobileDataQuality = userSettings.limitMobileDataQuality
        )
    }

    val shortsFeedAds = remember(allAdCampaigns, language, adPlatformConfig, config.adsEnabled) {
        if (!config.adsEnabled || !adPlatformConfig.placementVideoFeedEnabled) emptyList()
        else vm.repository.adEngine.findMatchingRunningBannerAds(
            campaigns = allAdCampaigns,
            viewerCountryCode = AdCountryOption.fromLanguage(language),
            placementSlot = AdPlacementSlot.VIDEO_FEED,
            adConfig = adPlatformConfig
        )
    }

    val channelMap = remember(channels) { channels.associateBy { it.id } }
    val savedIds = remember(savedVideos) { savedVideos.map { it.videoId }.toSet() }
    val downloadedIds = remember(downloadedVideos) { downloadedVideos.map { it.videoId }.toSet() }

    if (shorts.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(14.dp)
                    .align(Alignment.TopStart)
                    .clickable { onBackToHome() }
                    .testTag("shorts_back_btn")
            ) {
                YouDvdShortsBackButtonBadge()
            }
            EmptyStateView(
                icon = Icons.Filled.SlowMotionVideo,
                title = if (isBn) "কোনো শর্ট ভিডিও নেই" else "No Short Videos Yet",
                subtitle = if (isBn) "হোম পেজে ফিরে যান অথবা প্লাস (+) আইকন থেকে শর্ট আপলোড করুন।"
                else "Return to Home or upload a Short using the Home page plus (+) icon.",
                actionLabel = if (isBn) "হোমে ফিরুন" else "Back to Home",
                onAction = onBackToHome
            )
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { shorts.size })

    LaunchedEffect(selectedShortSessionId) {
        if (shorts.isNotEmpty() && pagerState.currentPage != 0) {
            pagerState.scrollToPage(0)
        }
    }

    var commentSheetTarget by remember { mutableStateOf<VideoEntity?>(null) }
    var moreSheetTarget by remember { mutableStateOf<VideoEntity?>(null) }
    var playlistSheetTarget by remember { mutableStateOf<VideoEntity?>(null) }
    var reportDialogTarget by remember { mutableStateOf<VideoEntity?>(null) }
    var infoSheetTarget by remember { mutableStateOf<VideoEntity?>(null) }
    var remixSheetTarget by remember { mutableStateOf<VideoEntity?>(null) }

    var shortsViewedSinceLastAd by remember { mutableIntStateOf(0) }
    var dailyAdsShownCount by remember { mutableIntStateOf(0) }
    val sessionAdShowCounts = remember { mutableStateMapOf<String, Int>() }
    var activeFullScreenAdDecision by remember { mutableStateOf<ShortsFullScreenAdDecision?>(null) }
    var lastCountedPage by remember { mutableIntStateOf(-1) }
    val viewerCountryCode = remember(language) { AdCountryOption.fromLanguage(language) }

    LaunchedEffect(pagerState.currentPage, shorts, shortsConfig, shortsAdLibrary, shortsChannelAssignments) {
        val current = shorts.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
        vm.recordVideoViewStart(current.id)
        if (lastCountedPage != pagerState.currentPage) {
            if (lastCountedPage != -1) {
                shortsViewedSinceLastAd += 1
            }
            lastCountedPage = pagerState.currentPage
            if (activeFullScreenAdDecision == null) {
                val decision = ShortsAdDecisionEngine.evaluateFullScreenAdTrigger(
                    config = shortsConfig,
                    platformAdsEnabled = config.adsEnabled,
                    adsLibrary = shortsAdLibrary,
                    assignments = shortsChannelAssignments,
                    currentShortChannelId = current.channelId,
                    viewerCountryCode = viewerCountryCode,
                    shortsViewedSinceLastAd = shortsViewedSinceLastAd,
                    dailyAdsShownCount = dailyAdsShownCount,
                    sessionAdShowCounts = sessionAdShowCounts
                )
                if (decision.shouldShowAd && decision.ad != null) {
                    activeFullScreenAdDecision = decision
                    dailyAdsShownCount += 1
                    sessionAdShowCounts[decision.ad.id] = (sessionAdShowCounts[decision.ad.id] ?: 0) + 1
                    shortsViewedSinceLastAd = 0
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        VerticalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("shorts_vertical_pager")
        ) { page ->
            val short = shorts[page]
            val ch = channelMap[short.channelId]
            val isSub = short.channelId in subbedIds
            val isSaved = short.id in savedIds
            val isDownloaded = short.id in downloadedIds
            val isActivePage = pagerState.currentPage == page

            val isLiked by remember(short.id, currentUser?.id) {
                val uid = currentUser?.id
                if (uid == null) flowOf(false) else vm.repository.observeUserVideoLike(short.id, uid)
            }.collectAsStateWithLifecycle(initialValue = false)

            val comments by remember(short.id) {
                vm.repository.observeVideoComments(short.id)
            }.collectAsStateWithLifecycle(initialValue = emptyList())

            val creatorStudioSettings by remember(short.channelId) {
                vm.repository.observeChannelStudioSettings(short.channelId)
            }.collectAsStateWithLifecycle(initialValue = null)

            var isPaused by remember(short.id) { mutableStateOf(false) }
            var showDoubleTapHeart by remember(short.id) { mutableStateOf(false) }
            var expandDescription by remember(short.id) { mutableStateOf(false) }
            var positionMs by remember(short.id) { mutableLongStateOf(0L) }
            var durationMs by remember(short.id) {
                mutableLongStateOf((short.durationSeconds.coerceAtLeast(1L)) * 1000L)
            }
            var seekRequestMs by remember(short.id) { mutableStateOf<Long?>(null) }

            LaunchedEffect(showDoubleTapHeart) {
                if (showDoubleTapHeart) {
                    delay(650L)
                    showDoubleTapHeart = false
                }
            }

            val channelAllowsDownload = creatorStudioSettings?.permissionsCsv
                ?.contains("NO_DOWNLOAD", ignoreCase = true) != true

            val parsedHashtags = remember(short.tags, short.category) {
                parseShortHashtags(short.tags, short.category)
            }

            val showAutoDubLabel = isOwnerShortOptionEnabled("shorts_opt_auto_dub_badge") &&
                short.videoLanguage.isNotBlank() &&
                !short.videoLanguage.equals(language.englishName, ignoreCase = true)

            Box(modifier = Modifier.fillMaxSize()) {
                // Layer 1: Full-screen Video Engine (preserve vertical 9:16 zoom fill, never distort widescreen clips)
                val shouldZoomFill = !short.aspectRatio.startsWith("16:9") &&
                    !short.aspectRatio.startsWith("4:3")
                if (isActivePage) {
                    TuboxMedia3Player(
                        mediaUri = short.mediaUri,
                        modifier = Modifier.fillMaxSize(),
                        autoPlay = activeFullScreenAdDecision == null,
                        useController = false,
                        repeatOne = true,
                        resizeModeZoom = shouldZoomFill,
                        maxVideoHeightPx = adaptiveMaxVideoHeightPx,
                        isPausedExternally = isPaused || activeFullScreenAdDecision != null,
                        seekRequestMs = seekRequestMs,
                        onSeekHandled = { seekRequestMs = null },
                        onPlaybackStateProgress = { pos, dur, _ ->
                            positionMs = pos
                            if (dur > 0L) durationMs = dur
                        },
                        trimStartSeconds = short.trimStartSeconds,
                        trimEndSeconds = short.trimEndSeconds,
                        muteAudio = short.muteAudio || userSettings.mutedPlaybackInFeeds,
                        filterPreset = short.filterPreset,
                        captionsEnabled = userSettings.captionsEnabled,
                        accessibilityControlsEnabled = userSettings.accessibilityControlsEnabled,
                        onWatchProgress = { delta, completed ->
                            vm.recordWatchSession(short.id, delta, completed)
                        }
                    )
                }

                // Layer 2: Interactive Gesture Layer over Video (center remains completely clean)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(short.id, currentUser?.id, isLiked) {
                            detectTapGestures(
                                onTap = {
                                    isPaused = !isPaused
                                },
                                onDoubleTap = {
                                    showDoubleTapHeart = true
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else if (!isLiked) {
                                        vm.toggleLike(short.id)
                                    }
                                }
                            )
                        }
                )

                // Minimal paused indicator only while user explicitly paused playback
                if (isPaused && !showDoubleTapHeart) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.45f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Pause,
                                contentDescription = "Paused",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                // Brief animated heart burst on double tap
                AnimatedVisibility(
                    visible = showDoubleTapHeart,
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    YouDvdShortsHeartIcon(liked = true, size = 76.dp)
                }

                // Subtle Top Scrim for Back Button visibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.48f), Color.Transparent)
                            )
                        )
                )

                // Subtle Bottom Scrim for Channel & Title legibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Black.copy(alpha = 0.88f)
                                )
                            )
                        )
                )

                // Channel-Assigned In-Player Overlay / Sponsored / Banner Ad (PART 4 & 5)
                val inPlayerShortsAd = remember(
                    shortsConfig,
                    config.adsEnabled,
                    shortsAdLibrary,
                    shortsChannelAssignments,
                    short.channelId,
                    viewerCountryCode
                ) {
                    ShortsAdDecisionEngine.findInPlayerOverlayAd(
                        config = shortsConfig,
                        platformAdsEnabled = config.adsEnabled,
                        adsLibrary = shortsAdLibrary,
                        assignments = shortsChannelAssignments,
                        channelId = short.channelId,
                        viewerCountryCode = viewerCountryCode
                    )
                }

                // Sponsored ad pill or channel-assigned Shorts overlay ad at TopEnd
                val interval = adPlatformConfig.defaultVideoIntervalVideos.coerceAtLeast(1)
                val feedAd = if (shortsFeedAds.isNotEmpty() && (page % interval == 0)) {
                    shortsFeedAds[(page / interval) % shortsFeedAds.size]
                } else null
                if (inPlayerShortsAd != null) {
                    LaunchedEffect(inPlayerShortsAd.id, page) {
                        vm.recordShortsAdEvent(inPlayerShortsAd.id, "IMPRESSION")
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BrandNeonCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(end = 14.dp, top = 12.dp)
                            .widthIn(max = 210.dp)
                            .clickable {
                                vm.recordShortsAdEvent(inPlayerShortsAd.id, "CLICK")
                                if (inPlayerShortsAd.ctaUrl.startsWith("http")) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(inPlayerShortsAd.ctaUrl)))
                                    }
                                }
                            }
                            .testTag("shorts_in_player_ad_${inPlayerShortsAd.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Campaign, contentDescription = null, tint = BrandNeonCyan, modifier = Modifier.size(14.dp))
                            Column {
                                Text(
                                    text = "${OwnerShortsLocalization.formatLabel(inPlayerShortsAd.adFormatCode, isBn)} • ${inPlayerShortsAd.advertiserName}",
                                    color = BrandNeonCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = inPlayerShortsAd.ctaLabel.ifBlank { inPlayerShortsAd.name },
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else if (feedAd != null) {
                    LaunchedEffect(feedAd.id, page) { vm.recordAdImpression(feedAd.id) }
                    Surface(
                        color = Color.Black.copy(alpha = 0.68f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(end = 14.dp, top = 12.dp)
                            .clickable {
                                vm.recordAdPlaybackEvent(feedAd.id, AdPlaybackEventType.CLICK)
                                if (feedAd.targetChannelId.isNotBlank()) onOpenChannel(feedAd.targetChannelId)
                            }
                            .testTag("shorts_feed_sponsored_${feedAd.id}")
                    ) {
                        Text(
                            text = "Sponsored • ${feedAd.companyName}",
                            color = BrandNeonCyan,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Bottom Overlay Content + Right Action Column + Bottom Progress Bar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(start = 12.dp, end = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Left: Channel Info, Subscribe, Title, Description, Tags, Original Sound & Auto-Dubbed
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ChannelAvatar(
                                    name = ch?.name ?: "YOU DVD",
                                    avatarUri = ch?.avatarUri ?: "",
                                    size = 34.dp,
                                    modifier = Modifier.clickable { onOpenChannel(short.channelId) }
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .clickable { onOpenChannel(short.channelId) }
                                ) {
                                    val handleText = ch?.handle?.takeIf { it.isNotBlank() }?.let {
                                        if (it.startsWith("@")) it else "@$it"
                                    } ?: (ch?.name ?: "@YouDvd")
                                    Text(
                                        text = handleText,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (ch?.isVerified == true) {
                                        YouDvdVerifiedBadge(
                                            size = 16.dp,
                                            modifier = Modifier
                                                .requiredSize(16.dp)
                                                .let { if (isActivePage) it.testTag("shorts_verified_badge") else it }
                                        )
                                    }
                                }
                                // Crisp white Subscribe pill matching reference image
                                Surface(
                                    onClick = {
                                        if (currentUser == null) {
                                            vm.notifySignInRequired(strings.guestModeNotice)
                                            onOpenSignIn()
                                        } else {
                                            vm.toggleSubscription(short.channelId)
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (isSub) Color.White.copy(alpha = 0.22f) else Color.White,
                                    contentColor = if (isSub) Color.White else Color(0xFF0E0E12),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 30.dp)
                                        .let { if (isActivePage) it.testTag("short_subscribe_btn") else it }
                                ) {
                                    Text(
                                        text = if (isSub) strings.subscribed else strings.subscribe,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Text(
                                text = short.title,
                                color = Color.White,
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = if (expandDescription) 4 else 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { expandDescription = !expandDescription }
                            )

                            if (expandDescription && short.description.isNotBlank()) {
                                Text(
                                    text = short.description,
                                    color = Color.White.copy(alpha = 0.84f),
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { expandDescription = false }
                                )
                            }

                            if (parsedHashtags.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    parsedHashtags.forEach { tagText ->
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.50f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = tagText,
                                                color = Color.White.copy(alpha = 0.92f),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Sound / Original Audio + Optional Auto-Dubbed Indicator
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                YouDvdAudioDiscWaveIcon(size = 16.dp)
                                Text(
                                    text = if (isBn) "অরিজিনাল সাউন্ড - ${ch?.name ?: "YOU DVD"}"
                                    else "Original Sound - ${ch?.name ?: "YOU DVD"}",
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (showAutoDubLabel) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.let { if (isActivePage) it.testTag("shorts_auto_dub_badge") else it }
                                    ) {
                                        Text(
                                            text = if (isBn) "Auto-Dubbed" else "Auto-Dubbed",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Right Action Column (Top-to-Bottom: Like, Save, Comment, Share, Remix, Three Dots)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 2.dp)
                        ) {
                            // 1. Like (Custom YOU DVD Heart: White initially -> Red when Liked -> White when Unliked)
                            ShortsRightActionButton(
                                tag = if (isActivePage) "short_like_btn" else "short_like_btn_preload_${short.id}",
                                label = formatCompactCount(short.likes),
                                onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else {
                                        vm.toggleLike(short.id)
                                    }
                                }
                            ) {
                                YouDvdShortsHeartIcon(liked = isLiked)
                            }

                            // 2. Save
                            ShortsRightActionButton(
                                tag = if (isActivePage) "short_save_btn" else "short_save_btn_preload_${short.id}",
                                label = if (isBn) (if (isSaved) "সেভড" else "সেভ")
                                else (if (isSaved) "Saved" else "Save"),
                                onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else {
                                        vm.toggleSaveVideo(short.id)
                                    }
                                }
                            ) {
                                YouDvdShortsSaveIcon(saved = isSaved)
                            }

                            // 3. Comment
                            if (config.commentsEnabled) {
                                ShortsRightActionButton(
                                    tag = if (isActivePage) "short_comment_btn" else "short_comment_btn_preload_${short.id}",
                                    label = formatCompactCount(comments.size.toLong()),
                                    onClick = { commentSheetTarget = short }
                                ) {
                                    YouDvdShortsCommentIcon()
                                }
                            }

                            // 4. Share
                            ShortsRightActionButton(
                                tag = if (isActivePage) "short_share_btn" else "short_share_btn_preload_${short.id}",
                                label = if (isBn) "শেয়ার" else strings.share,
                                onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else {
                                        vm.recordShare(short.id)
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Watch '${short.title}' on YOU DVD Shorts!")
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, strings.share))
                                    }
                                }
                            ) {
                                YouDvdShortsShareIcon()
                            }

                            // 5. Remix
                            ShortsRightActionButton(
                                tag = if (isActivePage) "short_remix_btn" else "short_remix_btn_preload_${short.id}",
                                label = if (isBn) "রিমিক্স" else "Remix",
                                onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else if (!short.allowRemix) {
                                        vm.notifySignInRequired(
                                            if (isBn) "ক্রিয়েটর এই শর্টে রিমিক্স বন্ধ রেখেছেন।"
                                            else "Creator disabled Remix for this Short."
                                        )
                                    } else {
                                        remixSheetTarget = short
                                    }
                                }
                            ) {
                                YouDvdShortsRemixIcon(enabled = short.allowRemix)
                            }

                            // 6. Three Dots (More Menu)
                            ShortsRightActionButton(
                                tag = if (isActivePage) "short_more_btn" else "short_more_btn_preload_${short.id}",
                                label = "",
                                onClick = { moreSheetTarget = short }
                            ) {
                                YouDvdShortsMoreDotsIcon()
                            }
                        }
                    }

                    // Bottom Edge-to-Edge Interactive Video Progress Bar
                    ShortsInteractiveProgressBar(
                        positionMs = positionMs,
                        durationMs = durationMs.coerceAtLeast(1000L),
                        onSeekTo = { targetMs ->
                            positionMs = targetMs
                            seekRequestMs = targetMs
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .let { if (isActivePage) it.testTag("shorts_progress_bar") else it }
                    )
                }
            }
        }

        // Top-Left: Single pinned Back Button across vertical swipes (matches reference image)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 14.dp, top = 10.dp)
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .clickable { onBackToHome() }
                .testTag("shorts_back_btn"),
            contentAlignment = Alignment.Center
        ) {
            YouDvdShortsBackButtonBadge()
        }

        // Undo Banner if user marked a Short Not Interested
        lastHiddenShortId?.let { hiddenId ->
            Surface(
                color = Color(0xFF1A1A24),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 62.dp, start = 20.dp, end = 20.dp)
                    .testTag("shorts_not_interested_undo_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isBn) "শর্টটি ফিড থেকে সরানো হয়েছে" else "Short hidden from feed",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            vm.undoNotInterested(hiddenId)
                            lastHiddenShortId = null
                        },
                        modifier = Modifier.testTag("shorts_undo_not_interested_btn")
                    ) {
                        Text(if (isBn) "ফিরিয়ে আনুন" else "Undo", color = TuboxCrimson, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { lastHiddenShortId = null }) {
                        Text("OK", color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
        }

        // Full-Screen Shorts Video Advertisement Overlay (PART 3)
        activeFullScreenAdDecision?.takeIf { it.shouldShowAd && it.ad != null }?.let { decision ->
            ShortsFullScreenAdOverlay(
                decision = decision,
                isBn = isBn,
                onImpression = { adId -> vm.recordShortsAdEvent(adId, "IMPRESSION") },
                onSkip = { adId ->
                    vm.recordShortsAdEvent(adId, "SKIP")
                    activeFullScreenAdDecision = null
                },
                onComplete = { adId ->
                    vm.recordShortsAdEvent(adId, "COMPLETE")
                    activeFullScreenAdDecision = null
                },
                onClickCta = { ad ->
                    vm.recordShortsAdEvent(ad.id, "CLICK")
                    if (ad.ctaUrl.startsWith("http")) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ad.ctaUrl)))
                        }
                    }
                }
            )
        }
    }

    // In-Player Comment Bottom Sheet
    commentSheetTarget?.let { target ->
        val comments by remember(target.id) {
            vm.repository.observeVideoComments(target.id)
        }.collectAsStateWithLifecycle(initialValue = emptyList())

        ShortsCommentsSheet(
            short = target,
            comments = comments,
            commentsEnabled = config.commentsEnabled,
            isSignedIn = currentUser != null,
            isBn = isBn,
            strings = strings,
            onPostComment = { text, onDone -> vm.postComment(target.id, text, onDone) },
            onRequireSignIn = {
                commentSheetTarget = null
                vm.notifySignInRequired(strings.guestModeNotice)
                onOpenSignIn()
            },
            onDismiss = { commentSheetTarget = null }
        )
    }

    // Three-Dots More Options Bottom Sheet (Owner Panel configurable)
    moreSheetTarget?.let { target ->
        val creatorSettings by remember(target.channelId) {
            vm.repository.observeChannelStudioSettings(target.channelId)
        }.collectAsStateWithLifecycle(initialValue = null)

        val creatorAllowsDownload = creatorSettings?.permissionsCsv
            ?.contains("NO_DOWNLOAD", ignoreCase = true) != true

        ShortsMoreOptionsSheet(
            isSaved = target.id in savedIds,
            isDownloaded = target.id in downloadedIds,
            allowSave = isOwnerShortOptionEnabled("shorts_opt_save"),
            allowDownload = isOwnerShortOptionEnabled("shorts_opt_download") &&
                config.downloadsEnabled &&
                creatorAllowsDownload,
            allowPlaylist = isOwnerShortOptionEnabled("shorts_opt_playlist"),
            allowReport = isOwnerShortOptionEnabled("shorts_opt_report"),
            allowNotInterested = isOwnerShortOptionEnabled("shorts_opt_not_interested"),
            allowVideoInfo = isOwnerShortOptionEnabled("shorts_opt_video_info"),
            isBn = isBn,
            onSaveToYouDvd = {
                if (currentUser == null) {
                    vm.notifySignInRequired(strings.guestModeNotice)
                    onOpenSignIn()
                } else {
                    vm.toggleSaveVideo(target.id)
                }
            },
            onDownloadToPhone = {
                if (currentUser == null) {
                    vm.notifySignInRequired(strings.guestModeNotice)
                    onOpenSignIn()
                } else {
                    vm.downloadVideo(target)
                }
            },
            onAddToPlaylist = { playlistSheetTarget = target },
            onReportVideo = {
                if (currentUser == null) {
                    vm.notifySignInRequired(strings.guestModeNotice)
                    onOpenSignIn()
                } else {
                    reportDialogTarget = target
                }
            },
            onNotInterested = {
                lastHiddenShortId = target.id
                vm.markNotInterested(target.id)
            },
            onVideoInfo = { infoSheetTarget = target },
            onDismiss = { moreSheetTarget = null }
        )
    }

    playlistSheetTarget?.let { target ->
        ShortsPlaylistPickerSheet(
            short = target,
            channelPlaylists = myPlaylists,
            userSettings = userSettings,
            hasChannel = myChannel != null,
            isBn = isBn,
            onSelectChannelPlaylist = { pl -> vm.assignVideoToPlaylist(target.id, pl.id, pl.title) },
            onSelectPersonalPlaylist = { title -> vm.addVideoToPersonalPlaylist(target.id, title) },
            onCreateChannelPlaylist = { title ->
                vm.createPlaylist(title) { created ->
                    vm.assignVideoToPlaylist(target.id, created.id, created.title)
                }
            },
            onDismiss = { playlistSheetTarget = null }
        )
    }

    reportDialogTarget?.let { target ->
        ShortsReportDialog(
            short = target,
            isBn = isBn,
            onSubmit = { reason, isCopyright, proof ->
                vm.submitReport("VIDEO", target.id, target.title, reason, isCopyright, proof) {
                    reportDialogTarget = null
                }
            },
            onDismiss = { reportDialogTarget = null }
        )
    }

    infoSheetTarget?.let { target ->
        ShortsVideoInfoSheet(
            short = target,
            channel = channelMap[target.channelId],
            isBn = isBn,
            onDismiss = { infoSheetTarget = null }
        )
    }

    remixSheetTarget?.let { target ->
        ShortsRemixDialog(
            short = target,
            isBn = isBn,
            onSelectRemixAction = onOpenRemixUpload,
            onDismiss = { remixSheetTarget = null }
        )
    }
}

@Composable
private fun ShortsRightActionButton(
    tag: String,
    label: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag(tag)
    ) {
        icon()
        if (label.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.shadow(2.dp)
            )
        }
    }
}

@Composable
private fun ShortsInteractiveProgressBar(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    val liveFraction = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val activeFraction = draggingFraction ?: liveFraction

    BoxWithConstraints(
        modifier = modifier
            .requiredHeight(22.dp)
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    onSeekTo((frac * durationMs).toLong())
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        draggingFraction = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        draggingFraction = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        draggingFraction?.let { frac -> onSeekTo((frac * durationMs).toLong()) }
                        draggingFraction = null
                    },
                    onDragCancel = { draggingFraction = null }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val barWidth = maxWidth
        // Background track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.34f))
        )
        // Active progress track
        Box(
            modifier = Modifier
                .fillMaxWidth(activeFraction.coerceAtLeast(0.01f))
                .height(3.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(BrandVibrantPurple, BrandNeonMagenta, BrandNeonCyan)
                    )
                )
        )
        // Crisp Neon Magenta scrubber dot
        val offsetDp = (barWidth - 11.dp) * activeFraction
        Box(
            modifier = Modifier
                .offset(x = offsetDp)
                .size(11.dp)
                .background(BrandNeonMagenta, CircleShape)
        )
    }
}

private fun parseShortHashtags(tagsCsv: String, category: String): List<String> {
    val parsed = tagsCsv
        .split(",", " ", "\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { if (it.startsWith("#")) it else "#$it" }
        .distinctBy { it.lowercase() }
        .take(4)
    if (parsed.isNotEmpty()) return parsed
    val cleanCat = category.replace("&", "").replace(" ", "")
    return listOf("#${cleanCat.ifBlank { "Shorts" }}", "#YouDvd")
}

@Composable
private fun ShortsFullScreenAdOverlay(
    decision: ShortsFullScreenAdDecision,
    isBn: Boolean,
    onImpression: (String) -> Unit,
    onSkip: (String) -> Unit,
    onComplete: (String) -> Unit,
    onClickCta: (ShortsAdLibraryEntity) -> Unit
) {
    val ad = decision.ad ?: return
    val totalDuration = decision.durationSeconds.coerceAtLeast(3)
    val skipAfter = decision.skipAfterSeconds.coerceIn(1, totalDuration)
    var elapsedSec by remember(ad.id) { mutableIntStateOf(0) }

    LaunchedEffect(ad.id) {
        onImpression(ad.id)
        while (elapsedSec < totalDuration) {
            delay(1000L)
            elapsedSec += 1
        }
        onComplete(ad.id)
    }

    val canSkip = decision.isSkippable && elapsedSec >= skipAfter
    val remainingToSkip = (skipAfter - elapsedSec).coerceAtLeast(0)
    val remainingTotal = (totalDuration - elapsedSec).coerceAtLeast(0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B18))
            .pointerInput(ad.id) {
                detectTapGestures { /* Absorb background taps without disturbing ad */ }
            }
            .testTag("shorts_fullscreen_ad_overlay")
    ) {
        // Branded fallback backdrop behind Media3 player so ad load failure never leaves black/stuck UI
        if (ad.thumbnailUri.isNotBlank()) {
            AsyncImage(
                model = ad.thumbnailUri,
                contentDescription = ad.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xCC0A1128),
                            Color(0x55120E28),
                            Color(0xEE080D1F)
                        )
                    )
                )
        )
        TuboxMedia3Player(
            mediaUri = ad.videoUri,
            modifier = Modifier.fillMaxSize(),
            autoPlay = true,
            useController = false,
            repeatOne = false,
            resizeModeZoom = true
        )

        // Top Bar: Sponsored Badge + Countdown / Skip Ad Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, BrandNeonCyan.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Filled.Verified, contentDescription = null, tint = BrandNeonCyan, modifier = Modifier.size(14.dp))
                    Text(
                        text = if (isBn) "স্পন্সর্ড • ${remainingTotal}s" else "Sponsored Ad • ${remainingTotal}s",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                color = if (canSkip) BrandVibrantPurple else Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, if (canSkip) BrandNeonCyan else Color.White.copy(alpha = 0.3f)),
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clickable(enabled = canSkip) { onSkip(ad.id) }
                    .testTag("shorts_ad_skip_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = when {
                            canSkip -> if (isBn) "বিজ্ঞাপন স্কিপ করুন" else "Skip Ad"
                            decision.isSkippable -> if (isBn) "স্কিপ ${remainingToSkip}s পর" else "Skip in ${remainingToSkip}s"
                            else -> if (isBn) "অপেক্ষা ${remainingTotal}s" else "Ad ${remainingTotal}s"
                        },
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (canSkip) {
                        Icon(Icons.Filled.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Bottom Advertiser Info, CTA & Progress Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = Color(0xCC111834),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BrandVibrantPurple.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(ad.advertiserName, color = BrandNeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(ad.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (ad.description.isNotBlank()) {
                            Text(ad.description, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Button(
                        onClick = { onClickCta(ad) },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandNeonMagenta),
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp).testTag("shorts_ad_cta_btn")
                    ) {
                        Text(ad.ctaLabel.ifBlank { if (isBn) "বিস্তারিত" else "Learn More" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }
            LinearProgressIndicator(
                progress = { (elapsedSec.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f) },
                color = BrandNeonCyan,
                trackColor = Color.White.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
            )
        }
    }
}

