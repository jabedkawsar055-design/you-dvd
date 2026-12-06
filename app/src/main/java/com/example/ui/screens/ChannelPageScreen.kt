package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.cleanDescription
import com.example.ai.isStrictShortVideo
import com.example.ai.orderedVideosFrom
import com.example.data.local.ChannelEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.VideoEntity
import com.example.localization.TuboxUiStrings
import com.example.model.ChannelBackgroundStyle
import com.example.model.ChannelVerificationStatus
import com.example.model.ContentType
import com.example.model.MonetizationStatus
import com.example.model.PublishStatus
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatDuration
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ChannelTab(val label: String) {
    HOME("Home"),
    VIDEOS("Videos"),
    SHORTS("Shorts"),
    LIVE("Live"),
    PLAYLISTS("Playlists"),
    COMMUNITY("Community"),
    DRAFTS("Drafts"),
    ABOUT("About")
}

private enum class VideoSortMode(val label: String) {
    LATEST("Latest"),
    POPULAR("Popular"),
    OLDEST("Oldest")
}

@Composable
fun ChannelPageScreen(
    channelId: String?,
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onCreateChannel: () -> Unit,
    onUploadVideo: () -> Unit = {},
    onOpenStudio: () -> Unit,
    onWatchVideo: (String) -> Unit,
    onOpenShortVideo: (String) -> Unit = onWatchVideo,
    onOpenSignIn: () -> Unit,
    onMessageCreator: (String) -> Unit,
    onOpenChannelSettings: () -> Unit = {},
    onOpenPaymentSettings: () -> Unit = {},
    onOpenLive: (String) -> Unit = {},
    onOpenMonetization: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val allVideos by vm.allVideos.collectAsStateWithLifecycle()
    val liveBroadcasts by vm.liveBroadcasts.collectAsStateWithLifecycle()
    val allLiveDistributions by vm.allLiveDistributions.collectAsStateWithLifecycle()
    val subs by vm.mySubscriptions.collectAsStateWithLifecycle()
    val channelBgStyle by vm.channelBackgroundStyle.collectAsStateWithLifecycle()
    val platformConfig by vm.platformConfig.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val creatorIncomeDashboard by vm.creatorIncomeDashboard.collectAsStateWithLifecycle()
    val isBn = language == com.example.model.AppLanguage.BENGALI
    val availableCategories = remember(platformConfig.enabledCategoriesCsv) {
        val parsed = platformConfig.enabledCategoriesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        parsed.ifEmpty { listOf("Entertainment") }
    }

    val resolvedChannel: ChannelEntity? = if (channelId == null) {
        myChannel
    } else {
        val observed by remember(channelId) { vm.repository.observeChannel(channelId) }
            .collectAsStateWithLifecycle(initialValue = null)
        observed
    }

    if (channelId == null && currentUser == null) {
        EmptyStateView(
            icon = Icons.Filled.Person,
            title = "Sign In Required",
            subtitle = "Sign in first, then create your Creator or Business channel.",
            actionLabel = strings.signIn,
            onAction = onOpenSignIn
        )
        return
    }

    if (resolvedChannel == null) {
        EmptyStateView(
            icon = Icons.Filled.VideoCall,
            title = if (channelId == null) {
                if (isBn) "এখনো কোনো চ্যানেল তৈরি করা হয়নি" else "No Channel Created Yet"
            } else {
                if (isBn) "চ্যানেল লোড হচ্ছে..." else "Loading Channel..."
            },
            subtitle = if (isBn) {
                "সাধারণ অ্যাকাউন্ট দিয়ে চ্যানেল তৈরি হয় না। চ্যানেল পেজ, ভিডিও আপলোড এবং YOU DVD Studio ব্যবহার করতে আলাদাভাবে চ্যানেল তৈরি করুন।"
            } else {
                "A general account does not include a channel. Create your Creator or Business channel separately to unlock Channel Page and YOU DVD Studio."
            },
            actionLabel = if (channelId == null) strings.createChannel else null,
            onAction = if (channelId == null) onCreateChannel else null
        )
        return
    }

    val ch = resolvedChannel
    val isOwner = currentUser?.id == ch.ownerUserId
    val isSubscribed = subs.any { it.channelId == ch.id }
    val subRecord = subs.firstOrNull { it.channelId == ch.id }

    val playlists by remember(ch.id) { vm.repository.observeChannelPlaylists(ch.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val communityPosts by remember(ch.id) { vm.repository.observeChannelCommunityPosts(ch.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val studioSettings by remember(ch.id) { vm.repository.observeChannelStudioSettings(ch.id) }
        .collectAsStateWithLifecycle(initialValue = com.example.data.local.ChannelStudioSettingsEntity(channelId = ch.id))

    val allChannelVideos = remember(allVideos, ch.id) { allVideos.filter { it.channelId == ch.id } }
    val publicVideos = remember(allChannelVideos) {
        val now = System.currentTimeMillis()
        allChannelVideos.filter {
            it.isApproved && !it.isDisabled && !it.isArchived && (it.publishStatus == PublishStatus.PUBLISHED ||
                (it.publishStatus == PublishStatus.SCHEDULED && (it.scheduledPublishAt ?: 0L) <= now))
        }
    }
    val draftOrPrivateVideos = remember(allChannelVideos) {
        allChannelVideos.filter { it.publishStatus != PublishStatus.PUBLISHED }
    }
    val channelLives = remember(liveBroadcasts, allLiveDistributions, ch.id) {
        com.example.live.LiveDistributionPlanner.filterBroadcastsForChannel(
            channelId = ch.id,
            broadcasts = liveBroadcasts,
            distributions = allLiveDistributions
        )
    }

    var selectedTab by remember { mutableStateOf(ChannelTab.HOME) }
    var sortMode by remember { mutableStateOf(VideoSortMode.LATEST) }
    var expandedPlaylistId by remember { mutableStateOf<String?>(null) }
    var addVideoTargetPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }

    var showCustomizeDialog by remember { mutableStateOf(false) }
    var showBannerEditorDialog by remember { mutableStateOf(false) }
    val verificationControls by vm.channelVerificationControls.collectAsStateWithLifecycle()
    var editingVideo by remember { mutableStateOf<VideoEntity?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var newPlaylistDesc by remember { mutableStateOf("") }
    var showCreatePostDialog by remember { mutableStateOf(false) }

    val anyLiveEnabled = com.example.live.LiveFeatureGate.isAnyLiveEnabled(platformConfig)
    val visibleTabs = remember(isOwner, platformConfig.shortsEnabled, anyLiveEnabled) {
        ChannelTab.entries.filter { tab ->
            (tab != ChannelTab.DRAFTS || isOwner) &&
                (tab != ChannelTab.SHORTS || platformConfig.shortsEnabled) &&
                (tab != ChannelTab.LIVE || anyLiveEnabled)
        }
    }
    LaunchedEffect(visibleTabs) {
        if (selectedTab !in visibleTabs) {
            selectedTab = ChannelTab.HOME
        }
    }

    val pageBgColor = when (channelBgStyle) {
        ChannelBackgroundStyle.WHITE -> Color.White
        ChannelBackgroundStyle.BLACK -> Color.Black
        ChannelBackgroundStyle.SKY_BLUE -> Color(0xFFE6F2FF)
        ChannelBackgroundStyle.MINT_GREEN -> Color(0xFFE8F8F0)
        ChannelBackgroundStyle.SOFT_LAVENDER -> Color(0xFFF2EBFF)
        ChannelBackgroundStyle.WARM_GOLD -> Color(0xFFFFF5DC)
        ChannelBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.background
    }
    val pageTextColor = when (channelBgStyle) {
        ChannelBackgroundStyle.WHITE -> Color(0xFF111118)
        ChannelBackgroundStyle.BLACK -> Color.White
        ChannelBackgroundStyle.SKY_BLUE -> Color(0xFF0D2440)
        ChannelBackgroundStyle.MINT_GREEN -> Color(0xFF0B3322)
        ChannelBackgroundStyle.SOFT_LAVENDER -> Color(0xFF231042)
        ChannelBackgroundStyle.WARM_GOLD -> Color(0xFF382500)
        ChannelBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onBackground
    }
    val pageSecondaryTextColor = when (channelBgStyle) {
        ChannelBackgroundStyle.WHITE -> Color(0xFF555566)
        ChannelBackgroundStyle.BLACK -> Color(0xFFAAAAAA)
        ChannelBackgroundStyle.SKY_BLUE -> Color(0xFF35537A)
        ChannelBackgroundStyle.MINT_GREEN -> Color(0xFF2F634D)
        ChannelBackgroundStyle.SOFT_LAVENDER -> Color(0xFF553B7D)
        ChannelBackgroundStyle.WARM_GOLD -> Color(0xFF6E4F16)
        ChannelBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val logoQuickPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            vm.updateChannelProfile(
                channelId = ch.id,
                name = ch.name,
                handle = ch.handle,
                description = ch.description,
                category = ch.category,
                linksCsv = ch.linksCsv,
                location = ch.location,
                featuredVideoId = ch.featuredVideoId,
                avatarUri = it.toString(),
                bannerUri = ch.bannerUri,
                businessCollabBox = ch.businessCollabBox,
                businessContactEmail = ch.businessContactEmail
            ) {}
        }
    }
    val bannerQuickPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            vm.updateChannelProfile(
                channelId = ch.id,
                name = ch.name,
                handle = ch.handle,
                description = ch.description,
                category = ch.category,
                linksCsv = ch.linksCsv,
                location = ch.location,
                featuredVideoId = ch.featuredVideoId,
                avatarUri = ch.avatarUri,
                bannerUri = it.toString(),
                businessCollabBox = ch.businessCollabBox,
                businessContactEmail = ch.businessContactEmail
            ) {}
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = pageBgColor,
        contentColor = pageTextColor
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .testTag("youtube_channel_page"),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. YOU DVD Hero Banner + Profile Ring + Name/Badges + 4 Lavender Stat Cards + Action Pills
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ChannelHeroBannerCard(
                            channel = ch,
                            isOwner = isOwner,
                            onEditBanner = { showBannerEditorDialog = true }
                        )

                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier.clickable(enabled = isOwner) {
                                        logoQuickPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(82.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(listOf(BrandVibrantPurple, BrandNeonMagenta, Color(0xFF2563FF)))
                                            )
                                            .padding(2.5.dp)
                                            .clip(CircleShape)
                                            .background(pageBgColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ChannelAvatar(name = ch.name, avatarUri = ch.avatarUri, size = 76.dp)
                                    }
                                    if (isOwner) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF1D9BF0))
                                                .border(1.5.dp, pageBgColor, CircleShape)
                                                .testTag("edit_channel_logo_btn"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Filled.PhotoCamera,
                                                contentDescription = "Change Channel Logo",
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = ch.name,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = pageTextColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (verificationControls.verifiedBadgeEnabled && (ch.isVerified || ch.verificationStatus == ChannelVerificationStatus.VERIFIED)) {
                                            Icon(
                                                Icons.Filled.Verified,
                                                contentDescription = "Verified Channel",
                                                tint = Color(0xFF16A34A),
                                                modifier = Modifier.size(18.dp).testTag("channel_verified_badge_icon")
                                            )
                                        }
                                        if (ch.monetizationStatus == MonetizationStatus.APPROVED) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = "Verified Monetized Creator",
                                                tint = TuboxEmerald,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (isOwner) {
                                            IconButton(
                                                onClick = onOpenChannelSettings,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("edit_channel_pencil_btn")
                                            ) {
                                                Surface(
                                                    color = BrandVibrantPurple.copy(alpha = 0.14f),
                                                    shape = CircleShape
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Edit,
                                                        contentDescription = stringResource(id = R.string.cd_edit_channel),
                                                        tint = BrandVibrantPurple,
                                                        modifier = Modifier.padding(6.dp).size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.youdvd_logo),
                                            contentDescription = stringResource(id = R.string.cd_tubox_logo),
                                            modifier = Modifier
                                                .size(15.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            contentScale = ContentScale.Fit
                                        )
                                        Text(
                                            text = ch.handle.ifBlank { "@" + ch.name.lowercase().replace(" ", "") },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = pageSecondaryTextColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${formatCompactCount(ch.subscriberCount.toLong())} ${strings.subscribersLabel} (${ch.subscriberCount}) • ${publicVideos.size} videos",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = pageTextColor
                                    )
                                }
                            }

                            if (ch.description.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.clickable { selectedTab = ChannelTab.ABOUT },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ch.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = pageSecondaryTextColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text("more >", style = MaterialTheme.typography.labelLarge, color = BrandVibrantPurple, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        ChannelStatsLavenderRow(
                            subscriberCount = ch.subscriberCount,
                            videosCount = publicVideos.size,
                            totalViews = allChannelVideos.sumOf { it.views },
                            isOwner = isOwner,
                            estimatedEarningsBdt = creatorIncomeDashboard?.totalIncomeBdt ?: 0.0,
                            categoryLabel = ch.category,
                            isBn = isBn
                        )

                        Spacer(Modifier.height(12.dp))
                        // Owner vs Viewer Action Bar (Strictly Customize Channel & YOU DVD Studio side-by-side, no sliding extra shortcuts)
                        if (isOwner) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .testTag("channel_owner_action_row"),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { showCustomizeDialog = true },
                                    shape = RoundedCornerShape(50),
                                    border = androidx.compose.foundation.BorderStroke(1.2.dp, BrandVibrantPurple),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("customize_channel_btn")
                                ) {
                                    Icon(Icons.Filled.Palette, contentDescription = null, tint = BrandVibrantPurple, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isBn) "চ্যানেল কাস্টমাইজ" else "Customize Channel",
                                        color = BrandVibrantPurple,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = onOpenStudio,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandVibrantPurple),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("channel_page_open_studio_btn")
                                ) {
                                    Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "YOU DVD Studio",
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (verificationControls.verifiedBadgeEnabled && (ch.isVerified || ch.verificationStatus == ChannelVerificationStatus.VERIFIED)) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = Color(0xFFDFFBE5),
                                    shape = RoundedCornerShape(50),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .testTag("channel_verified_success_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF16A34A),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (isBn) "চ্যানেল সফলভাবে যাচাই করা হয়েছে" else "Channel Successfully Verified",
                                            color = Color(0xFF14532D),
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        if (currentUser == null) onOpenSignIn()
                                        else vm.toggleSubscription(ch.id)
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSubscribed) MaterialTheme.colorScheme.surfaceVariant else BrandVibrantPurple,
                                        contentColor = if (isSubscribed) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                                    ),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .testTag("channel_subscribe_btn")
                                ) {
                                    Text(if (isSubscribed) strings.subscribed else strings.subscribe, fontWeight = FontWeight.Bold)
                                }
                                if (isSubscribed) {
                                    FilledTonalButton(onClick = { vm.toggleSubscriptionNotifications(ch.id) }) {
                                        Icon(
                                            if (subRecord?.notificationsEnabled != false) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                                            contentDescription = "Toggle Bell Notifications",
                                            tint = TuboxAmber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (subRecord?.notificationsEnabled != false) "Alerts On" else "Muted")
                                    }
                                }
                                FilledTonalButton(
                                    onClick = {
                                        if (currentUser == null) onOpenSignIn() else onMessageCreator(ch.ownerUserId)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Mail, contentDescription = "Message", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Message", maxLines = 1)
                                }
                                OutlinedIconButton(onClick = {
                                    if (currentUser == null) {
                                        vm.notifySignInRequired(strings.guestModeNotice)
                                        onOpenSignIn()
                                    } else {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Check out ${ch.name} (${ch.handle}) on YOU DVD!")
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(intent, "Share Channel"))
                                        }.onFailure {
                                            vm.notifySignInRequired("No compatible share app found.")
                                        }
                                    }
                                }) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share Channel")
                                }
                            }
                        }
                    }
                }

                // 2. Rounded Pill Tab Bar matching Channel Owner Home Mockup
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(visibleTabs, key = { it.name }) { tab ->
                            val isSelected = selectedTab == tab
                            val tabIcon = when (tab) {
                                ChannelTab.HOME -> Icons.Filled.Home
                                ChannelTab.VIDEOS -> Icons.Filled.OndemandVideo
                                ChannelTab.SHORTS -> Icons.Filled.SlowMotionVideo
                                ChannelTab.LIVE -> Icons.Filled.Sensors
                                ChannelTab.PLAYLISTS -> Icons.Filled.PlaylistPlay
                                ChannelTab.COMMUNITY -> Icons.Filled.Forum
                                ChannelTab.DRAFTS -> Icons.Filled.Drafts
                                ChannelTab.ABOUT -> Icons.Filled.Info
                            }
                            val badge = if (tab == ChannelTab.DRAFTS && draftOrPrivateVideos.isNotEmpty()) {
                                " (${draftOrPrivateVideos.size})"
                            } else ""
                            Surface(
                                onClick = { selectedTab = tab },
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) BrandVibrantPurple else MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = if (isSelected) Color.White else pageTextColor,
                                border = if (isSelected) null else androidx.compose.foundation.BorderStroke(
                                    0.8.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("channel_tab_${tab.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = tabIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${tab.label}$badge",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Tab Contents
                when (selectedTab) {
                    ChannelTab.HOME -> {
                        val homeLongVideos = publicVideos.filter { it.contentType != ContentType.SHORT }
                        if (homeLongVideos.isNotEmpty()) {
                            item {
                                ChannelYourVideosPreviewSection(
                                    videos = homeLongVideos,
                                    isOwner = isOwner,
                                    isBn = isBn,
                                    onViewAllClick = { selectedTab = ChannelTab.VIDEOS },
                                    onWatchVideo = onWatchVideo,
                                    onEditVideo = { editingVideo = it },
                                    onDeleteVideo = { vm.deleteOwnerVideo(it) },
                                    onPublishNow = { vm.publishVideoNow(it) }
                                )
                            }
                        }

                        val featured = publicVideos.firstOrNull { it.id == ch.featuredVideoId } ?: publicVideos.firstOrNull()
                        if (featured != null) {
                            item {
                                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    Text("Channel Spotlight", style = MaterialTheme.typography.titleMedium, color = TuboxAmber)
                                    Spacer(Modifier.height(6.dp))
                                    ChannelVideoListItem(
                                        video = featured,
                                        isOwner = isOwner,
                                        onClick = { onWatchVideo(featured.id) },
                                        onEdit = { editingVideo = featured },
                                        onDelete = { vm.deleteOwnerVideo(featured.id) },
                                        onPublishNow = { vm.publishVideoNow(featured.id) }
                                    )
                                }
                            }
                        }

                        val channelShorts = publicVideos.filter { it.isStrictShortVideo() }
                        if (platformConfig.shortsEnabled && channelShorts.isNotEmpty()) {
                            item {
                                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    Text("Shorts", style = MaterialTheme.typography.titleLarge)
                                    Spacer(Modifier.height(6.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        items(channelShorts) { s ->
                                            ShortGridCard(
                                                video = s,
                                                onClick = { onOpenShortVideo(s.id) },
                                                modifier = Modifier.width(120.dp).height(190.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val popularLongs = publicVideos.filter { it.contentType != ContentType.SHORT }.sortedByDescending { it.views }
                        if (popularLongs.isNotEmpty()) {
                            item {
                                Text("Popular Videos", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 16.dp))
                            }
                            items(popularLongs.take(5), key = { "home_${it.id}" }) { v ->
                                ChannelVideoListItem(
                                    video = v,
                                    isOwner = isOwner,
                                    onClick = { onWatchVideo(v.id) },
                                    onEdit = { editingVideo = v },
                                    onDelete = { vm.deleteOwnerVideo(v.id) },
                                    onPublishNow = { vm.publishVideoNow(v.id) },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else if (featured == null) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Filled.OndemandVideo,
                                    title = "No Public Videos Yet",
                                    subtitle = if (isOwner) {
                                        if (isBn) "নতুন ভিডিও শেয়ার করতে নিচের + মেনু বা YOU DVD Studio ব্যবহার করুন।"
                                        else "Use the bottom + creation hub or YOU DVD Studio to publish your first video."
                                    } else "This creator has not published videos yet."
                                )
                            }
                        }
                    }

            ChannelTab.VIDEOS -> {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(VideoSortMode.entries) { mode ->
                            FilterChip(
                                selected = sortMode == mode,
                                onClick = { sortMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
                val longList = publicVideos.filter { it.contentType == ContentType.LONG }.let { list ->
                    when (sortMode) {
                        VideoSortMode.LATEST -> list.sortedByDescending { it.createdAt }
                        VideoSortMode.POPULAR -> list.sortedByDescending { it.views }
                        VideoSortMode.OLDEST -> list.sortedBy { it.createdAt }
                    }
                }
                if (longList.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.OndemandVideo,
                            title = "No Long Videos",
                            subtitle = "Long-form uploads appear here."
                        )
                    }
                } else {
                    items(longList, key = { it.id }) { v ->
                        ChannelVideoListItem(
                            video = v,
                            isOwner = isOwner,
                            onClick = { onWatchVideo(v.id) },
                            onEdit = { editingVideo = v },
                            onDelete = { vm.deleteOwnerVideo(v.id) },
                            onPublishNow = { vm.publishVideoNow(v.id) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            ChannelTab.SHORTS -> {
                val shorts = publicVideos.filter { it.isStrictShortVideo() }
                if (shorts.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.SlowMotionVideo,
                            title = "No Shorts Yet",
                            subtitle = "Vertical Shorts uploaded by this channel appear in a 3-column grid."
                        )
                    }
                } else {
                    items(shorts.chunked(3)) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { s ->
                                ShortGridCard(
                                    video = s,
                                    onClick = { onOpenShortVideo(s.id) },
                                    modifier = Modifier.weight(1f).aspectRatio(9f / 15f)
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            ChannelTab.LIVE -> {
                if (channelLives.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.Podcasts,
                            title = "No Live Streams Yet",
                            subtitle = "Live broadcasts by this channel appear here."
                        )
                    }
                } else {
                    items(channelLives, key = { it.id }) { live ->
                        val isJoint = live.liveMode == "MULTI_GUEST"
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clickable(enabled = live.isActive) {
                                    vm.joinLiveViewer(live.id)
                                    onOpenLive(live.id)
                                },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Podcasts, contentDescription = null, tint = if (live.isActive) TuboxCrimson else TuboxAmber)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(live.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        buildString {
                                            append(if (live.isActive) "LIVE NOW • ${live.viewerCount} watching" else "Past Live • Peak ${live.peakViewers}")
                                            if (isJoint) append(" • Multi-Guest (${live.maxParticipants})")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (live.isActive) TuboxCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (live.isActive) {
                                    FilledTonalButton(onClick = {
                                        vm.joinLiveViewer(live.id)
                                        onOpenLive(live.id)
                                    }) {
                                        Text("Watch")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ChannelTab.PLAYLISTS -> {
                if (isOwner) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Button(
                                onClick = { showCreatePlaylistDialog = true },
                                modifier = Modifier.testTag("create_playlist_btn")
                            ) {
                                Icon(Icons.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create New Playlist")
                            }
                        }
                    }
                }
                if (playlists.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.PlaylistPlay,
                            title = "No Playlists Created",
                            subtitle = "Organize Shorts & videos into curated playlists in your exact serial order."
                        )
                    }
                } else {
                    items(playlists, key = { it.id }) { pl ->
                        val plVideos = pl.orderedVideosFrom(if (isOwner) allChannelVideos else publicVideos)
                        val plShorts = plVideos.filter { it.isStrictShortVideo() }
                        val cleanDesc = pl.cleanDescription()
                        val expanded = expandedPlaylistId == pl.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clickable { expandedPlaylistId = if (expanded) null else pl.id }
                                .testTag("channel_playlist_card_${pl.id}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.PlaylistPlay, contentDescription = null, tint = TuboxAmber, modifier = Modifier.size(30.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${plShorts.size} Shorts • ${plVideos.size} total${if (cleanDesc.isNotBlank()) " • $cleanDesc" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null)
                                }
                                if (expanded) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (plShorts.isNotEmpty()) {
                                            FilledTonalButton(
                                                onClick = { onOpenShortVideo(plShorts.first().id) },
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .testTag("playlist_play_shorts_${pl.id}")
                                            ) {
                                                Icon(Icons.Filled.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Play Shorts (${plShorts.size})")
                                            }
                                        }
                                        if (isOwner) {
                                            OutlinedButton(
                                                onClick = { addVideoTargetPlaylist = pl },
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .testTag("playlist_add_video_btn_${pl.id}")
                                            ) {
                                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Add Short / Video")
                                            }
                                        }
                                    }
                                    if (plVideos.isEmpty()) {
                                        Text(
                                            text = "No videos in this playlist yet.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        plVideos.forEachIndexed { idx, pv ->
                                            HorizontalDivider()
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        if (pv.isStrictShortVideo()) onOpenShortVideo(pv.id)
                                                        else onWatchVideo(pv.id)
                                                    }
                                                    .padding(vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "#${idx + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = TuboxAmber,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.width(28.dp)
                                                )
                                                Icon(
                                                    imageVector = if (pv.isStrictShortVideo()) Icons.Filled.SlowMotionVideo else Icons.Filled.PlayArrow,
                                                    contentDescription = null,
                                                    tint = if (pv.isStrictShortVideo()) TuboxViolet else TuboxCrimson,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        pv.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "${if (pv.isStrictShortVideo()) "SHORT" else "VIDEO"} • ${formatDuration(pv.durationSeconds)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (isOwner) {
                                                    IconButton(
                                                        onClick = { vm.movePlaylistVideoUp(pl.id, pv.id) },
                                                        enabled = idx > 0,
                                                        modifier = Modifier.testTag("playlist_move_up_${pl.id}_${pv.id}")
                                                    ) {
                                                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move Up")
                                                    }
                                                    IconButton(
                                                        onClick = { vm.movePlaylistVideoDown(pl.id, pv.id) },
                                                        enabled = idx < plVideos.lastIndex,
                                                        modifier = Modifier.testTag("playlist_move_down_${pl.id}_${pv.id}")
                                                    ) {
                                                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move Down")
                                                    }
                                                    IconButton(
                                                        onClick = { vm.removeVideoFromOwnedPlaylist(pl.id, pv.id) },
                                                        modifier = Modifier.testTag("playlist_remove_video_${pl.id}_${pv.id}")
                                                    ) {
                                                        Icon(Icons.Filled.Close, contentDescription = "Remove from Playlist")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ChannelTab.COMMUNITY -> {
                if (isOwner) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Button(
                                onClick = { showCreatePostDialog = true },
                                modifier = Modifier.testTag("create_community_post_btn")
                            ) {
                                Icon(Icons.Filled.PostAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create Community Post / Poll")
                            }
                        }
                    }
                }
                if (communityPosts.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.Forum,
                            title = "No Community Posts Yet",
                            subtitle = "Creators can share text updates, images, and subscriber polls here."
                        )
                    }
                } else {
                    items(communityPosts, key = { it.id }) { post ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ChannelAvatar(name = ch.name, avatarUri = ch.avatarUri, size = 32.dp)
                                    Column {
                                        Text(ch.name, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(post.createdAt)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(post.text, style = MaterialTheme.typography.bodyMedium)
                                if (post.imageUri.isNotBlank()) {
                                    AsyncImage(
                                        model = post.imageUri,
                                        contentDescription = "Community post image",
                                        modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                if (post.pollOptionA.isNotBlank() && post.pollOptionB.isNotBlank()) {
                                    val totalVotes = (post.votesA + post.votesB).coerceAtLeast(1)
                                    val pctA = (post.votesA * 100) / totalVotes
                                    val pctB = (post.votesB * 100) / totalVotes
                                    OutlinedButton(
                                        onClick = {
                                            if (currentUser == null) {
                                                vm.notifySignInRequired(strings.guestModeNotice)
                                                onOpenSignIn()
                                            } else {
                                                vm.voteCommunityPoll(post.id, 0)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("${post.pollOptionA} (${post.votesA} • $pctA%)")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (currentUser == null) {
                                                vm.notifySignInRequired(strings.guestModeNotice)
                                                onOpenSignIn()
                                            } else {
                                                vm.voteCommunityPoll(post.id, 1)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("${post.pollOptionB} (${post.votesB} • $pctB%)")
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        if (currentUser == null) {
                                            vm.notifySignInRequired(strings.guestModeNotice)
                                            onOpenSignIn()
                                        } else {
                                            vm.likeCommunityPost(post.id)
                                        }
                                    }) {
                                        Icon(Icons.Filled.ThumbUp, contentDescription = "Like Post", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("${post.likesCount}")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ChannelTab.DRAFTS -> {
                if (draftOrPrivateVideos.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Filled.Drafts,
                            title = "No Drafts, Unlisted, or Scheduled Videos",
                            subtitle = "Videos saved as Draft, Unlisted, or Scheduled will show here until made Public."
                        )
                    }
                } else {
                    items(draftOrPrivateVideos, key = { it.id }) { dv ->
                        ChannelVideoListItem(
                            video = dv,
                            isOwner = isOwner,
                            onClick = { onWatchVideo(dv.id) },
                            onEdit = { editingVideo = dv },
                            onDelete = { vm.deleteOwnerVideo(dv.id) },
                            onPublishNow = { vm.publishVideoNow(dv.id) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            ChannelTab.ABOUT -> {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (ch.description.isNotBlank()) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Description", style = MaterialTheme.typography.titleMedium)
                                    Text(ch.description, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        // Brand Sponsorship & Product Shipping Box
                        val isMonetizedOrEligible = ch.monetizationStatus == MonetizationStatus.APPROVED || ch.subscriberCount >= 1000
                        val showBrandDesk = studioSettings.brandPartnerAccessEnabled ||
                            ch.businessCollabBox.isNotBlank() ||
                            ch.businessContactEmail.isNotBlank()
                        if (showBrandDesk) {
                            val effectiveBizEmail = ch.businessContactEmail.ifBlank { studioSettings.brandPartnerContactEmail }
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isMonetizedOrEligible) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.BusinessCenter, contentDescription = null, tint = TuboxAmber)
                                        Text("Brand Sponsorship & Product Shipping Desk", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        ch.businessCollabBox.ifBlank {
                                            if (studioSettings.brandPartnerAccessEnabled) {
                                                "Brand partner sponsorships & collaborations are enabled via YOU DVD Studio."
                                            } else {
                                                "No brand shipping details added yet."
                                            }
                                        },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (effectiveBizEmail.isNotBlank()) {
                                        Text("For Business Inquiries: $effectiveBizEmail", style = MaterialTheme.typography.labelLarge, color = TuboxEmerald)
                                    }
                                }
                            }
                        }

                        if (ch.linksCsv.isNotBlank()) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Links", style = MaterialTheme.typography.titleMedium)
                                    ch.linksCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { link ->
                                        Text(link, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("More Info", style = MaterialTheme.typography.titleMedium)
                                Text("Location: ${ch.location.ifBlank { "Bangladesh" }}")
                                Text("Verification: ${ch.verificationStatus.label}")
                                Text("Category: ${ch.category} • ${ch.channelType.displayName}")
                                Text("Joined: ${SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(ch.createdAt))}")
                                Text("Total Channel Views: ${allChannelVideos.sumOf { it.views }}")
                                Text("Subscribers: ${ch.subscriberCount}")
                            }
                        }
                    }
                }
            }
                }
                if (isOwner) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        ChannelOwnerBottomQuickStrip(
                            channel = ch,
                            isBn = isBn,
                            onOpenAnalytics = onOpenStudio,
                            onOpenMonetization = onOpenMonetization,
                            onOpenVerification = onOpenChannelSettings,
                            onOpenSettings = onOpenChannelSettings
                        )
                    }
                }
            }
        }
    }

    if (showCustomizeDialog) {
        CustomizeChannelDialog(
            channel = ch,
            channelVideos = allChannelVideos,
            strings = strings,
            availableCategories = availableCategories,
            onDismiss = { showCustomizeDialog = false },
            onSave = { name, handle, desc, cat, links, loc, featId, avatar, banner, bizBox, bizEmail ->
                vm.updateChannelProfile(
                    channelId = ch.id,
                    name = name,
                    handle = handle,
                    description = desc,
                    category = cat,
                    linksCsv = links,
                    location = loc,
                    featuredVideoId = featId,
                    avatarUri = avatar,
                    bannerUri = banner,
                    businessCollabBox = bizBox,
                    businessContactEmail = bizEmail
                ) {
                    showCustomizeDialog = false
                }
            }
        )
    }

    if (showBannerEditorDialog) {
        ChannelBannerEditorDialog(
            channel = ch,
            isBn = isBn,
            onDismiss = { showBannerEditorDialog = false },
            onSaveBanner = { bannerUri, scale, offX, offY ->
                vm.updateChannelBanner(
                    channelId = ch.id,
                    bannerUri = bannerUri,
                    bannerScale = scale,
                    bannerOffsetX = offX,
                    bannerOffsetY = offY
                ) {
                    showBannerEditorDialog = false
                }
            },
            onRemoveBanner = {
                vm.removeChannelBanner(ch.id) {
                    showBannerEditorDialog = false
                }
            }
        )
    }

    editingVideo?.let { ev ->
        EditChannelVideoDialog(
            video = ev,
            playlists = playlists,
            onDismiss = { editingVideo = null },
            onSave = { title, tagline, desc, status, plId ->
                vm.updateVideoDetails(ev.id, title, tagline, desc, status, plId) {
                    editingVideo = null
                }
            }
        )
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("Create Channel Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newPlaylistName, onValueChange = { newPlaylistName = it }, label = { Text("Playlist Title *") }, singleLine = true)
                    OutlinedTextField(value = newPlaylistDesc, onValueChange = { newPlaylistDesc = it }, label = { Text("Description") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.createPlaylist(newPlaylistName, newPlaylistDesc) {
                        newPlaylistName = ""
                        newPlaylistDesc = ""
                        showCreatePlaylistDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }

    addVideoTargetPlaylist?.let { targetPl ->
        val alreadyInIds = targetPl.orderedVideosFrom(allChannelVideos).map { it.id }.toSet()
        val candidateVideos = allChannelVideos
            .filter { it.id !in alreadyInIds }
            .sortedByDescending { it.isStrictShortVideo() }
        AlertDialog(
            onDismissRequest = { addVideoTargetPlaylist = null },
            title = { Text("Add to ${targetPl.title}") },
            text = {
                if (candidateVideos.isEmpty()) {
                    Text("All your channel Shorts and videos are already in this playlist.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidateVideos.take(12).forEach { cand ->
                            OutlinedCard(
                                onClick = {
                                    vm.addVideoToOwnedPlaylist(targetPl.id, cand.id) {
                                        addVideoTargetPlaylist = null
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("playlist_pick_candidate_${cand.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (cand.isStrictShortVideo()) Icons.Filled.SlowMotionVideo else Icons.Filled.OndemandVideo,
                                        contentDescription = null,
                                        tint = if (cand.isStrictShortVideo()) TuboxViolet else TuboxCrimson
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cand.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (cand.isStrictShortVideo()) "SHORT VIDEO" else "LONG VIDEO", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addVideoTargetPlaylist = null }) { Text("Close") }
            }
        )
    }

    if (showCreatePostDialog) {
        CreateCommunityPostDialog(
            onDismiss = { showCreatePostDialog = false },
            onPost = { text, img, pollA, pollB ->
                vm.createCommunityPost(text, img, pollA, pollB) {
                    showCreatePostDialog = false
                }
            }
        )
    }
}

@Composable
private fun ChannelVideoListItem(
    video: VideoEntity,
    isOwner: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPublishNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .height(72.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF28112B), Color(0xFF101322))))
            ) {
                val thumb = video.thumbnailUri
                if (thumb.isNotBlank()) {
                    AsyncImage(model = thumb, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Filled.PlayCircleFilled, contentDescription = null, tint = TuboxCrimson, modifier = Modifier.align(Alignment.Center).size(30.dp))
                }
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        formatDuration(video.durationSeconds),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(video.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "${video.publishStatus.displayName} • ${formatCompactCount(video.views)} views",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isOwner && video.publishStatus != PublishStatus.PUBLISHED) {
                    Spacer(Modifier.height(4.dp))
                    FilledTonalButton(
                        onClick = onPublishNow,
                        modifier = Modifier.height(28.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Publish Now", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (isOwner) {
                Column {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Video", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Video", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortGridCard(
    video: VideoEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(TuboxViolet.copy(alpha = 0.75f), Color(0xFF14091F))))
        ) {
            Icon(Icons.Filled.SlowMotionVideo, contentDescription = null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.align(Alignment.Center).size(32.dp))
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .padding(8.dp)
            ) {
                Text(video.title, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${formatCompactCount(video.views)} views", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
            }
        }
    }
}
