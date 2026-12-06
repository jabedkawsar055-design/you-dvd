package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.isStrictLongVideo
import com.example.ai.isStrictShortVideo
import com.example.data.local.*
import com.example.live.CompleteLivePermissionMatrix
import com.example.live.HomeFeedArrangementPlanner
import com.example.live.JointLiveCardModel
import com.example.live.LiveDistributionPlanner
import com.example.live.LiveManagementFeatureKey
import com.example.live.LiveFeatureGate
import com.example.localization.LiveAndHomeLocalization
import com.example.localization.LiveAndHomeUiStrings
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.model.AudienceType
import com.example.model.ContentType
import com.example.model.PromoPlacement
import com.example.model.PublishStatus
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

internal fun VideoEntity.isPubliclyVisible(now: Long = System.currentTimeMillis()): Boolean {
    if (!isApproved || isDisabled || isArchived) return false
    return when (publishStatus) {
        PublishStatus.PUBLISHED -> true
        PublishStatus.UNLISTED, PublishStatus.DRAFT -> false
        PublishStatus.SCHEDULED -> (scheduledPublishAt ?: 0L) <= now
    }
}

@Composable
fun HomeScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onWatchVideo: (String) -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenShorts: () -> Unit,
    onOpenShortVideo: (String) -> Unit = { onOpenShorts() },
    onOpenChannel: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenLiveRoom: (String?) -> Unit = {},
    onOpenMyChannel: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onOpenLongVideos: () -> Unit = {}
) {
    val videos by vm.allVideos.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val liveBroadcasts by vm.liveBroadcasts.collectAsStateWithLifecycle()
    val jointLiveCards by vm.activeJointLiveCards.collectAsStateWithLifecycle()
    val allParticipants by vm.allLiveParticipants.collectAsStateWithLifecycle()
    val subs by vm.mySubscriptions.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val liveGov by vm.liveGovernanceConfig.collectAsStateWithLifecycle()
    val simpleConfig by vm.simpleVideoConfig.collectAsStateWithLifecycle()
    val isAppOwner = currentUser?.isAppOwner == true
    val homePromoAds by vm.allHomePromoAds.collectAsStateWithLifecycle()
    val allAdCampaigns by vm.allAdCampaigns.collectAsStateWithLifecycle()
    val adPlatformConfig by vm.adPlatformConfig.collectAsStateWithLifecycle()
    val allPromotionControls by vm.allPromotionControls.collectAsStateWithLifecycle()
    val myWatchHistory by vm.myWatchHistory.collectAsStateWithLifecycle()
    val activeNewsPromotions by vm.activeNewsPromotions.collectAsStateWithLifecycle()
    var selectedNewsDetail by remember { mutableStateOf<NewsPromotionEntity?>(null) }
    val isBn = language == AppLanguage.BENGALI
    val homeStrings = remember(language) { LiveAndHomeLocalization.forLanguage(language) }

    if (!config.guestWatchingEnabled && currentUser == null) {
        EmptyStateView(
            icon = Icons.Filled.Lock,
            title = if (isBn) "সাইন ইন প্রয়োজন" else "Sign In Required",
            subtitle = if (isBn) "গেস্ট ভিডিও দেখা বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে। ভিডিও দেখতে আগে সাইন ইন করুন।" else "Guest video watching is currently disabled by YOU DVD Owner. Please sign in to watch videos.",
            actionLabel = strings.signIn,
            onAction = onOpenSignIn
        )
        return
    }

    val channelMap = remember(channels) { channels.associateBy { it.id } }
    val subbedIds = remember(subs) { subs.map { it.channelId }.toSet() }
    val notInterestedIds = remember(userSettings.notInterestedVideoIdsCsv) {
        userSettings.notInterestedVideoIds()
    }

    val feedVideos = remember(
        videos,
        liveBroadcasts,
        simpleConfig.isSystemActive,
        userSettings.familyRestrictedMode,
        allPromotionControls,
        myWatchHistory,
        adPlatformConfig
    ) {
        if (!simpleConfig.isSystemActive) emptyList()
        else {
            val approvedLongs = LiveDistributionPlanner.filterPublicLongVideosExcludingActiveLive(
                videos = videos,
                activeBroadcasts = liveBroadcasts
            ).filter { v ->
                v.isPubliclyVisible() &&
                    v.isStrictLongVideo() &&
                    (!userSettings.familyRestrictedMode || v.audienceType != AudienceType.ADULTS_18_PLUS)
            }
            vm.rankFeedVideos(approvedLongs, myWatchHistory, allPromotionControls, adPlatformConfig)
        }
    }

    val shortsSectionAllowed = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        liveGov, config, LiveManagementFeatureKey.SHORT_VIDEO_SECTION, isAppOwner
    )
    val shortsHighlight = remember(
        videos,
        shortsSectionAllowed,
        userSettings.familyRestrictedMode,
        notInterestedIds,
        allPromotionControls,
        myWatchHistory,
        adPlatformConfig
    ) {
        if (!shortsSectionAllowed) emptyList()
        else {
            val baseShorts = videos.filter {
                it.isPubliclyVisible() &&
                    it.isStrictShortVideo() &&
                    it.id !in notInterestedIds &&
                    (!userSettings.familyRestrictedMode || it.audienceType != AudienceType.ADULTS_18_PLUS)
            }
            vm.rankFeedVideos(baseShorts, myWatchHistory, allPromotionControls, adPlatformConfig)
                .let { ranked ->
                    if (config.homeFeedArrangementEnabled) ranked else ranked.take(10)
                }
        }
    }

    val masterLiveAllowed = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        liveGov, config, LiveManagementFeatureKey.MASTER_LIVE, isAppOwner
    )
    val homeLiveAllowed = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        liveGov, config, LiveManagementFeatureKey.HOME_LIVE_SECTION, isAppOwner
    )
    val recommendationAllowed = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        liveGov, config, LiveManagementFeatureKey.RECOMMENDATION, isAppOwner
    )
    val visibleJointLives = remember(jointLiveCards, masterLiveAllowed, homeLiveAllowed, recommendationAllowed, subbedIds) {
        if (!masterLiveAllowed || !homeLiveAllowed) {
            emptyList()
        } else if (recommendationAllowed) {
            jointLiveCards
        } else {
            jointLiveCards.filter { card -> card.participatingChannelIds.any { it in subbedIds } }
        }
    }
    val mixedFeed = remember(feedVideos, visibleJointLives, config, homeLiveAllowed) {
        LiveDistributionPlanner.interleaveActiveLivesInLongFeed(
            longVideos = feedVideos,
            activeJointLiveCards = visibleJointLives,
            config = config.copy(homeLiveFeedEnabled = homeLiveAllowed)
        )
    }
    val arrangedItems = remember(
        shortsHighlight,
        mixedFeed,
        config.homeFeedArrangementEnabled,
        config.homeFeedShortsCount,
        config.homeFeedLongsCount,
        config.homeFeedRepeatEnabled
    ) {
        HomeFeedArrangementPlanner.buildArrangedHomeFeed(
            shorts = shortsHighlight,
            feedEntries = mixedFeed,
            arrangementEnabled = config.homeFeedArrangementEnabled,
            shortsPerBlock = config.homeFeedShortsCount,
            longsPerBlock = config.homeFeedLongsCount,
            repeatEnabled = config.homeFeedRepeatEnabled
        )
    }
    val viewerCountryCode = com.example.model.AdCountryOption.fromLanguage(language)
    val activeBannerAds = remember(allAdCampaigns, viewerCountryCode, adPlatformConfig) {
        vm.repository.adEngine.findMatchingRunningBannerAds(
            campaigns = allAdCampaigns,
            viewerCountryCode = viewerCountryCode,
            placementSlot = com.example.model.AdPlacementSlot.HOME_PAGE,
            adConfig = adPlatformConfig
        )
    }
    val activeHomeOtherAds = remember(allAdCampaigns, viewerCountryCode, adPlatformConfig) {
        vm.repository.adEngine.findMatchingRunningBannerAds(
            campaigns = allAdCampaigns,
            viewerCountryCode = viewerCountryCode,
            placementSlot = com.example.model.AdPlacementSlot.HOME_OTHER,
            adConfig = adPlatformConfig
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .testTag("home_feed_lazy_column"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // News Portal box remains in its previous position below the top header
        if (config.newsPromotionEnabled && activeNewsPromotions.any { it.isEnabled && it.title.isNotBlank() }) {
            item(key = "home_news_portal_box_item") {
                HomeNewsPortalBox(
                    config = config,
                    isBn = isBn,
                    newsItems = activeNewsPromotions,
                    onNewsClick = { selectedNewsDetail = it }
                )
            }
        }

        // Placement 1: Homepage TOP Promo Ad + Running HOME_BANNER Ads Center campaigns
        item {
            HomePromoPlacementSlot(
                ads = homePromoAds,
                placement = PromoPlacement.TOP,
                adsEnabled = config.adsEnabled,
                isBn = isBn,
                vm = vm,
                onWatchVideo = onWatchVideo
            )
        }
        if (config.adsEnabled && activeBannerAds.isNotEmpty()) {
            items(activeBannerAds, key = { "banner_camp_${it.id}" }) { bannerAd ->
                LaunchedEffect(bannerAd.id) {
                    vm.recordAdImpression(bannerAd.id)
                }
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, TuboxAmber.copy(alpha = 0.7f)),
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_banner_ad_${bannerAd.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(color = TuboxAmber.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = if (isBn) "Sponsored Banner • বিজ্ঞাপন কেন্দ্র" else "Sponsored Banner • YOU DVD Ads",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TuboxAmber,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "${formatCompactCount(bannerAd.impressionsServed)} views",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (bannerAd.adVideoUri.isNotBlank()) {
                            AsyncImage(
                                model = bannerAd.adVideoUri,
                                contentDescription = bannerAd.adVideoTitle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Text(
                            text = bannerAd.adVideoTitle.ifBlank { bannerAd.companyName },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = bannerAd.companyName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                vm.recordAdPlaybackEvent(
                                    bannerAd.id,
                                    com.example.data.repository.AdPlaybackEventType.CLICK
                                )
                                if (bannerAd.targetChannelId.isNotBlank()) {
                                    onOpenChannel(bannerAd.targetChannelId)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("home_banner_cta_${bannerAd.id}"),
                            colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White)
                        ) {
                            Text(if (isBn) "বিস্তারিত দেখুন" else "Learn More")
                        }
                    }
                }
            }
        }

        // Arranged Repeating Home Feed: Shorts block (N) -> Long Videos (M) -> Repeat continuously
        if (arrangedItems.isEmpty()) {
            item {
                HomePromoPlacementSlot(
                    ads = homePromoAds,
                    placement = PromoPlacement.AFTER_SHORTS,
                    adsEnabled = config.adsEnabled,
                    isBn = isBn,
                    vm = vm,
                    onWatchVideo = onWatchVideo
                )
            }
            item {
                EmptyStateView(
                    icon = Icons.Filled.VideoLibrary,
                    title = "No videos match",
                    subtitle = "Try another category, clear search, or upload your own content from Creator Studio."
                )
            }
        } else {
            val hasAnyShortsBlock = arrangedItems.any { it is HomeFeedArrangementPlanner.ArrangedHomeItem.ShortsBlock }
            if (!hasAnyShortsBlock) {
                item(key = "promo_after_shorts_slot") {
                    HomePromoPlacementSlot(
                        ads = homePromoAds,
                        placement = PromoPlacement.AFTER_SHORTS,
                        adsEnabled = config.adsEnabled,
                        isBn = isBn,
                        vm = vm,
                        onWatchVideo = onWatchVideo
                    )
                }
            }
            val midFeedTriggerCount = minOf(config.homeFeedLongsCount.coerceIn(1, 15), mixedFeed.size)
            var emittedFeedCount = 0
            arrangedItems.forEach { arranged ->
                when (arranged) {
                    is HomeFeedArrangementPlanner.ArrangedHomeItem.ShortsBlock -> {
                        item(key = "home_shorts_block_${arranged.blockIndex}") {
                            HomeShortsRowSection(
                                shorts = arranged.shorts,
                                title = if (arranged.blockIndex == 0) strings.shortVideos else "Shorts",
                                blockIndex = arranged.blockIndex,
                                isBn = isBn,
                                onOpenShortVideo = onOpenShortVideo
                            )
                        }
                        if (arranged.blockIndex == 0) {
                            item(key = "promo_after_shorts_slot") {
                                HomePromoPlacementSlot(
                                    ads = homePromoAds,
                                    placement = PromoPlacement.AFTER_SHORTS,
                                    adsEnabled = config.adsEnabled,
                                    isBn = isBn,
                                    vm = vm,
                                    onWatchVideo = onWatchVideo
                                )
                            }
                        }
                    }
                    is HomeFeedArrangementPlanner.ArrangedHomeItem.FeedEntry -> {
                        val entry = arranged.entry
                        val entryKey = when (entry) {
                            is LiveDistributionPlanner.HomeFeedEntry.LongVideoItem -> "long_${entry.video.id}"
                            is LiveDistributionPlanner.HomeFeedEntry.LiveBroadcastItem -> "live_${entry.card.broadcast.id}"
                        }
                        item(key = entryKey) {
                            HomeMixedFeedItem(
                                entry = entry,
                                channelMap = channelMap,
                                subbedIds = subbedIds,
                                allParticipants = allParticipants,
                                strings = strings,
                                isBn = isBn,
                                onWatchVideo = onWatchVideo,
                                onWatchLive = { broadcastId ->
                                    vm.joinLiveViewer(broadcastId)
                                    onOpenLiveRoom(broadcastId)
                                },
                                onSubscribeClick = { chId ->
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else {
                                        vm.toggleSubscription(chId)
                                    }
                                },
                                onChannelClick = onOpenChannel
                            )
                        }
                        emittedFeedCount++
                        if (emittedFeedCount == midFeedTriggerCount) {
                            item(key = "promo_mid_feed_slot") {
                                HomePromoPlacementSlot(
                                    ads = homePromoAds,
                                    placement = PromoPlacement.MID_FEED,
                                    adsEnabled = config.adsEnabled,
                                    isBn = isBn,
                                    vm = vm,
                                    onWatchVideo = onWatchVideo
                                )
                            }
                            if (config.adsEnabled && adPlatformConfig.placementHomeOtherEnabled && activeHomeOtherAds.isNotEmpty()) {
                                val midBanner = activeHomeOtherAds.first()
                                item(key = "home_other_ad_${midBanner.id}") {
                                    LaunchedEffect(midBanner.id) {
                                        vm.recordAdImpression(midBanner.id)
                                    }
                                    OutlinedCard(
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, TuboxAmber.copy(alpha = 0.6f)),
                                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                        modifier = Modifier.fillMaxWidth().testTag("home_other_ad_${midBanner.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(
                                                    text = if (isBn) "স্পন্সরড বিজ্ঞাপন • ${midBanner.companyName}" else "Sponsored Ad • ${midBanner.companyName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TuboxAmber,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = midBanner.adVideoTitle.ifBlank { midBanner.companyName },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = if (isBn) "বিস্তারিত" else "Explore",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        vm.recordAdPlaybackEvent(
                                                            midBanner.id,
                                                            com.example.data.repository.AdPlaybackEventType.CLICK
                                                        )
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (mixedFeed.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.VideoLibrary,
                        title = "No videos match",
                        subtitle = "Try another category, clear search, or upload your own content from Creator Studio."
                    )
                }
            }
        }

        // Placement 4: Homepage BOTTOM Promo Ad
        item {
            HomePromoPlacementSlot(
                ads = homePromoAds,
                placement = PromoPlacement.BOTTOM,
                adsEnabled = config.adsEnabled,
                isBn = isBn,
                vm = vm,
                onWatchVideo = onWatchVideo
            )
        }
    }
    }

    selectedNewsDetail?.let { tappedNews ->
        val itemsToShow = if (activeNewsPromotions.isNotEmpty()) activeNewsPromotions else listOf(tappedNews)
        AlertDialog(
            onDismissRequest = { selectedNewsDetail = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Newspaper, contentDescription = null, tint = TuboxViolet)
                    Text(
                        text = if (isBn) "সর্বশেষ সংবাদ ও ঘোষণা" else "Latest News & Announcements",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsToShow.forEach { item ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (item.details.isNotBlank()) {
                                    Text(
                                        text = item.details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedNewsDetail = null }) {
                    Text(if (isBn) "বন্ধ করুন" else "Close")
                }
            }
        )
    }
}

@Composable
fun ShortVideosScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onOpenVideoDetail: (String) -> Unit,
    onBackToHome: () -> Unit = {},
    onOpenChannel: (String) -> Unit = {},
    onOpenSignIn: () -> Unit = {},
    onOpenRemixUpload: () -> Unit = {},
    onOpenTimeManagement: () -> Unit = {}
) {
    FullScreenShortsPlayer(
        vm = vm,
        strings = strings,
        onBackToHome = onBackToHome,
        onOpenChannel = onOpenChannel,
        onOpenSignIn = onOpenSignIn,
        onOpenRemixUpload = onOpenRemixUpload,
        onOpenTimeManagement = onOpenTimeManagement
    )
}

@Composable
fun LongVideosScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onWatchVideo: (String) -> Unit,
    onOpenChannel: (String) -> Unit = {},
    onOpenSignIn: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val videos by vm.allVideos.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val subs by vm.mySubscriptions.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val simpleConfig by vm.simpleVideoConfig.collectAsStateWithLifecycle()
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    val adPlatformConfig by vm.adPlatformConfig.collectAsStateWithLifecycle()
    val allAdCampaigns by vm.allAdCampaigns.collectAsStateWithLifecycle()
    val allPromotionControls by vm.allPromotionControls.collectAsStateWithLifecycle()
    val myWatchHistory by vm.myWatchHistory.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI

    if (!simpleConfig.isSystemActive) {
        EmptyStateView(
            icon = Icons.Filled.OndemandVideo,
            title = if (isBn) "সাধারণ ভিডিও সিস্টেম বন্ধ" else "Simple Video Disabled",
            subtitle = if (isBn) "অ্যাপ মালিক বর্তমানে সাধারণ ভিডিও সিস্টেম বন্ধ রেখেছেন।"
            else "The Simple Video system is currently turned off by the App Owner."
        )
        return
    }

    if (!config.guestWatchingEnabled && currentUser == null) {
        EmptyStateView(
            icon = Icons.Filled.Lock,
            title = if (isBn) "সাইন ইন প্রয়োজন" else "Sign In Required",
            subtitle = if (isBn) "গেস্ট ভিডিও দেখা বর্তমানে বন্ধ আছে। ভিডিও দেখতে আগে সাইন ইন করুন।" else "Guest watching is disabled. Sign in to watch videos.",
            actionLabel = strings.signIn,
            onAction = onOpenSignIn
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    val liveBroadcasts by vm.liveBroadcasts.collectAsStateWithLifecycle()

    val channelMap = remember(channels) { channels.associateBy { it.id } }
    val subbedIds = remember(subs) { subs.map { it.channelId }.toSet() }
    val longVideos = remember(videos, liveBroadcasts, searchQuery, channelMap, userSettings.familyRestrictedMode, allPromotionControls, myWatchHistory, adPlatformConfig) {
        val base = LiveDistributionPlanner.filterPublicLongVideosExcludingActiveLive(
            videos = videos,
            activeBroadcasts = liveBroadcasts
        ).filter {
            it.isPubliclyVisible() &&
                it.contentType == ContentType.LONG &&
                (!userSettings.familyRestrictedMode || it.audienceType != AudienceType.ADULTS_18_PLUS)
        }
        val ranked = vm.rankFeedVideos(base, myWatchHistory, allPromotionControls, adPlatformConfig)
        if (searchQuery.isBlank()) ranked else {
            val q = searchQuery.trim().lowercase()
            ranked.filter { v ->
                val chName = channelMap[v.channelId]?.name?.lowercase().orEmpty()
                v.title.lowercase().contains(q) ||
                    v.category.lowercase().contains(q) ||
                    v.tags.lowercase().contains(q) ||
                    chName.contains(q)
            }
        }
    }
    val categoryAds = remember(allAdCampaigns, language, adPlatformConfig, config.adsEnabled) {
        if (!config.adsEnabled || !adPlatformConfig.placementCategoryPageEnabled) emptyList()
        else vm.repository.adEngine.findMatchingRunningBannerAds(
            campaigns = allAdCampaigns,
            viewerCountryCode = com.example.model.AdCountryOption.fromLanguage(language),
            placementSlot = com.example.model.AdPlacementSlot.CATEGORY_PAGE,
            adConfig = adPlatformConfig
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(strings.longVideos, style = MaterialTheme.typography.headlineMedium)
        }
        item {
            TuboxSearchBarWithVoice(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = strings.searchHint,
                voicePrompt = strings.voiceSearchPrompt,
                languageCode = language.code,
                onVoiceError = { msg -> vm.notifySignInRequired(msg) },
                onOpenSettings = onOpenSettings,
                settingsContentDescription = strings.settings,
                inputTestTag = "long_search_input",
                micTestTag = "long_search_settings_btn"
            )
        }
        if (categoryAds.isNotEmpty()) {
            val catAd = categoryAds.first()
            item {
                LaunchedEffect(catAd.id) { vm.recordAdImpression(catAd.id) }
                OutlinedCard(
                    onClick = {
                        vm.recordAdPlaybackEvent(catAd.id, com.example.data.repository.AdPlaybackEventType.CLICK)
                        if (catAd.targetChannelId.isNotBlank()) onOpenChannel(catAd.targetChannelId)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("category_sponsored_ad_${catAd.id}")
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sponsored • ${catAd.companyName}", style = MaterialTheme.typography.labelSmall, color = TuboxAmber, fontWeight = FontWeight.Bold)
                            Text(catAd.adVideoTitle.ifBlank { catAd.companyName }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, tint = TuboxCrimson)
                    }
                }
            }
        }
        if (longVideos.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Filled.OndemandVideo,
                    title = "No Long Videos",
                    subtitle = "Upload long-form tutorials, documentaries, or shows from Creator Studio."
                )
            }
        } else {
            items(longVideos, key = { it.id }) { video ->
                TuboxVideoCard(
                    video = video,
                    channel = channelMap[video.channelId],
                    isSubscribed = video.channelId in subbedIds,
                    strings = strings,
                    onWatchClick = { onWatchVideo(video.id) },
                    onSubscribeClick = {
                        if (currentUser == null) {
                            vm.notifySignInRequired(strings.guestModeNotice)
                            onOpenSignIn()
                        } else {
                            vm.toggleSubscription(video.channelId)
                        }
                    },
                    onChannelClick = { onOpenChannel(video.channelId) }
                )
            }
        }
    }
}

@Composable
fun LiveStreamingScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onOpenSignIn: () -> Unit = {},
    onCreateChannel: () -> Unit = {}
) {
    MultiGuestLiveDashboardScreen(
        vm = vm,
        strings = strings,
        onOpenSignIn = onOpenSignIn,
        onCreateChannel = onCreateChannel
    )
}

@Composable
private fun HomeShortsRowSection(
    shorts: List<VideoEntity>,
    title: String,
    blockIndex: Int = 0,
    isBn: Boolean = false,
    onOpenShortVideo: (String) -> Unit
) {
    val sectionTag = if (blockIndex == 0) "home_shorts_section" else "home_shorts_section_$blockIndex"
    val rowTag = if (blockIndex == 0) "home_shorts_lazy_row" else "home_shorts_lazy_row_$blockIndex"
    val actionTag = if (blockIndex == 0) "home_shorts_watch_reel_btn" else "home_shorts_watch_reel_btn_$blockIndex"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(sectionTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SlowMotionVideo,
                    contentDescription = null,
                    tint = TuboxViolet
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (blockIndex == 0) {
                TextButton(
                    onClick = { onOpenShortVideo(shorts.first().id) },
                    modifier = Modifier.testTag(actionTag)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(text = "Watch Reel", color = BrandVibrantPurple, fontWeight = FontWeight.SemiBold)
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = BrandVibrantPurple,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { onOpenShortVideo(shorts.first().id) },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, BrandVibrantPurple.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 34.dp)
                        .testTag(actionTag)
                ) {
                    Text(
                        text = if (isBn) "সব দেখুন >" else "View all >",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandVibrantPurple
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val spacing = 8.dp
            val columns = if (maxWidth >= 600.dp) 4f else 3f
            val cardWidth = ((maxWidth - (spacing * (columns - 1f))) / columns).coerceAtLeast(90.dp)
            val cardHeight = (cardWidth * 1.54f).coerceIn(146.dp, 260.dp)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(rowTag)
            ) {
                items(shorts, key = { "home_short_${blockIndex}_${it.id}" }) { short ->
                    Card(
                        modifier = Modifier
                            .width(cardWidth)
                            .height(cardHeight)
                            .clickable { onOpenShortVideo(short.id) }
                            .testTag("home_short_card_${short.id}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(TuboxViolet.copy(alpha = 0.72f), Color(0xFF14091F))
                                    )
                                )
                        ) {
                            if (short.thumbnailUri.isNotBlank()) {
                                AsyncImage(
                                    model = short.thumbnailUri,
                                    contentDescription = stringResource(id = R.string.cd_video_thumbnail),
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                        )
                                    )
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = formatCompactCount(short.views),
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeMixedFeedItem(
    entry: LiveDistributionPlanner.HomeFeedEntry,
    channelMap: Map<String, ChannelEntity>,
    subbedIds: Set<String>,
    allParticipants: List<LiveParticipantEntity>,
    strings: TuboxUiStrings,
    isBn: Boolean,
    onWatchVideo: (String) -> Unit,
    onWatchLive: (String) -> Unit,
    onSubscribeClick: (String) -> Unit,
    onChannelClick: (String) -> Unit
) {
    when (entry) {
        is LiveDistributionPlanner.HomeFeedEntry.LongVideoItem -> {
            val video = entry.video
            TuboxVideoCard(
                video = video,
                channel = channelMap[video.channelId],
                isSubscribed = video.channelId in subbedIds,
                strings = strings,
                onWatchClick = { onWatchVideo(video.id) },
                onSubscribeClick = { onSubscribeClick(video.channelId) },
                onChannelClick = { onChannelClick(video.channelId) }
            )
        }
        is LiveDistributionPlanner.HomeFeedEntry.LiveBroadcastItem -> {
            val card = entry.card
            val hostChannel = channelMap[card.broadcast.channelId]
            val roomParticipants = allParticipants.filter { it.broadcastId == card.broadcast.id }
            TuboxLiveFeedCard(
                card = card,
                hostChannel = hostChannel,
                participants = roomParticipants,
                isSubscribed = card.broadcast.channelId in subbedIds,
                strings = strings,
                isBn = isBn,
                onWatchLive = { onWatchLive(card.broadcast.id) },
                onSubscribeClick = { onSubscribeClick(card.broadcast.channelId) },
                onChannelClick = { onChannelClick(card.broadcast.channelId) }
            )
        }
    }
}

@Composable
fun TuboxLiveFeedCard(
    card: JointLiveCardModel,
    hostChannel: ChannelEntity?,
    participants: List<LiveParticipantEntity>,
    isSubscribed: Boolean,
    strings: TuboxUiStrings,
    isBn: Boolean,
    onWatchLive: () -> Unit,
    onSubscribeClick: () -> Unit,
    onChannelClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val broadcast = card.broadcast
    val elapsedSeconds by produceState(
        initialValue = ((System.currentTimeMillis() - broadcast.startedAt).coerceAtLeast(0L) / 1000L),
        key1 = broadcast.id,
        key2 = broadcast.startedAt
    ) {
        while (true) {
            value = ((System.currentTimeMillis() - broadcast.startedAt).coerceAtLeast(0L) / 1000L)
            kotlinx.coroutines.delay(5_000L)
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_live_feed_card_${broadcast.id}")
            .clickable(onClick = onWatchLive),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clickable(onClick = onWatchLive)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0E2A5C),
                                Color(0xFF1F3C88),
                                Color(0xFF3A1C71)
                            )
                        )
                    )
                    .testTag("live_thumbnail_${broadcast.id}")
            ) {
                val previewMembers = participants.take(3)
                if (previewMembers.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 22.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        previewMembers.forEach { member ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ChannelAvatar(
                                        name = member.channelName.ifBlank { "Live" },
                                        avatarUri = member.channelAvatar,
                                        size = 44.dp
                                    )
                                    Text(
                                        text = member.channelName.ifBlank { "Live" },
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val coverUri = hostChannel?.avatarUri?.takeIf { it.isNotBlank() }
                        ?: previewMembers.firstOrNull()?.channelAvatar.orEmpty()
                    if (coverUri.isNotBlank()) {
                        AsyncImage(
                            model = coverUri,
                            contentDescription = broadcast.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ChannelAvatar(
                                name = hostChannel?.name ?: broadcast.channelName,
                                avatarUri = "",
                                size = 64.dp
                            )
                        }
                    }
                }

                // Top-left red LIVE + YOU DVD pills
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Surface(
                        color = Color(0xFFFF1E38),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Text(
                                text = "LIVE",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Surface(
                        color = Color(0xFF6D1BFA),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (card.isMultiGuest) {
                                "YOU DVD • ${card.participantCount}"
                            } else {
                                "YOU DVD"
                            },
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                // Top-right viewer count pill
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = formatCompactCount(broadcast.viewerCount.toLong()),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Bottom live badges + overlay title strip
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xFFE61B2E),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "LIVE",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = formatDuration(elapsedSeconds),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        color = Color(0xFF0A122E).copy(alpha = 0.88f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Live: ${broadcast.title}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Below preview: identical channel/title/subscribe structure to TuboxVideoCard
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = broadcast.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChannelAvatar(
                        name = hostChannel?.name ?: broadcast.channelName,
                        avatarUri = hostChannel?.avatarUri ?: "",
                        size = 34.dp,
                        modifier = Modifier.clickable(onClick = onChannelClick)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (card.isMultiGuest) {
                                    card.formattedParticipatingChannelsLabel(isBn)
                                } else {
                                    hostChannel?.name ?: broadcast.channelName
                                },
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clickable(onClick = onChannelClick)
                            )
                            FilledTonalButton(
                                onClick = onSubscribeClick,
                                modifier = Modifier
                                    .height(32.dp)
                                    .defaultMinSize(minHeight = 32.dp)
                                    .testTag("live_subscribe_btn_${broadcast.channelId}"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (isSubscribed) {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    } else {
                                        TuboxCrimson
                                    },
                                    contentColor = if (isSubscribed) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        Color.White
                                    }
                                )
                            ) {
                                Text(
                                    text = if (isSubscribed) strings.subscribed else strings.subscribe,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Text(
                            text = "${formatCompactCount(broadcast.viewerCount.toLong())} ${if (isBn) "দর্শক" else "Viewers"} • ${formatCompactCount((hostChannel?.subscriberCount ?: 0).toLong())} ${strings.subscribersLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
