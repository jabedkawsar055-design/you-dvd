package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ChannelStudioSettingsEntity
import com.example.data.local.CommunityPostEntity
import com.example.data.local.VideoEntity
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.ChannelVerificationStatus
import com.example.model.ContentType
import com.example.model.MonetizationStatus
import com.example.model.PeriodAnalyticsReport
import com.example.model.PublishStatus
import com.example.model.StudioAppearanceMode
import com.example.model.StudioCurrency
import com.example.model.StudioDashboardSnapshot
import com.example.model.StudioFeatureKey
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class StudioNavTab(
    val featureKey: StudioFeatureKey,
    val labelEn: String,
    val labelBn: String,
    val icon: ImageVector
) {
    DASHBOARD(StudioFeatureKey.DASHBOARD, "Dashboard", "ড্যাশবোর্ড", Icons.Filled.Dashboard),
    CONTENT(StudioFeatureKey.CONTENT, "Content", "কনটেন্ট", Icons.Filled.VideoLibrary),
    ANALYTICS(StudioFeatureKey.ANALYTICS, "Analytics", "অ্যানালিটিক্স", Icons.Filled.Analytics),
    COMMUNITY(StudioFeatureKey.COMMUNITY, "Community", "কমিউনিটি", Icons.Filled.Forum),
    EARN(StudioFeatureKey.EARN, "Earn", "আয়", Icons.Filled.MonetizationOn)
}

@Composable
fun CreatorStudioScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onCreateChannel: () -> Unit,
    onUploadVideo: () -> Unit,
    onOpenVideoAnalytics: (String) -> Unit,
    onOpenMonetization: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenLive: () -> Unit,
    onWatchVideo: (String) -> Unit = {},
    onOpenWithdraw: () -> Unit = {}
) {
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI
    val channel by vm.myChannel.collectAsStateWithLifecycle()
    val allVideos by vm.allVideos.collectAsStateWithLifecycle()
    val channelComments by vm.myChannelComments.collectAsStateWithLifecycle()
    val communityPosts by vm.myChannelCommunityPosts.collectAsStateWithLifecycle()
    val daily by vm.dailyReport.collectAsStateWithLifecycle()
    val weekly by vm.weeklyReport.collectAsStateWithLifecycle()
    val monthly by vm.monthlyReport.collectAsStateWithLifecycle()
    val custom by vm.customReport.collectAsStateWithLifecycle()
    val videoRankings by vm.channelVideoAnalytics.collectAsStateWithLifecycle()
    val validWatchHours by vm.validWatchHours.collectAsStateWithLifecycle()
    val monetizationSummary by vm.myChannelMonetizationSummary.collectAsStateWithLifecycle()
    val mStrings = remember(language) {
        com.example.localization.MonetizationLocalization.forLanguage(language)
    }
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val studioSettingsState by vm.myChannelStudioSettings.collectAsStateWithLifecycle()
    val studioAccess by vm.myEffectiveStudioAccess.collectAsStateWithLifecycle()
    val dashboardSnapshot by vm.studioDashboardSnapshot.collectAsStateWithLifecycle()

    if (channel == null) {
        EmptyStateView(
            icon = Icons.Filled.Dashboard,
            title = if (isBn) "YOU DVD Studio — চ্যানেল খুলুন" else "YOU DVD Studio — Open a Channel",
            subtitle = if (isBn) {
                "ড্যাশবোর্ড, কনটেন্ট, অ্যানালিটিক্স, কমিউনিটি ও আয় পরিচালনা করতে প্রথমে আপনার চ্যানেল তৈরি করুন।"
            } else {
                "Create your Creator or Business channel first to unlock Dashboard, Content, Analytics, Community, and Earn in YOU DVD Studio."
            },
            actionLabel = strings.createChannel,
            onAction = onCreateChannel
        )
        return
    }

    val ch = channel!!
    val settings = studioSettingsState ?: ChannelStudioSettingsEntity(
        channelId = ch.id,
        countryOfResidence = ch.location.ifBlank { "Bangladesh" },
        brandPartnerContactEmail = ch.businessContactEmail.ifBlank { ch.email }
    )
    val appearance = StudioAppearanceMode.fromCode(settings.appearanceMode)
    val studioThemeOverride: AppThemeMode? = when (appearance) {
        StudioAppearanceMode.LIGHT -> AppThemeMode.LIGHT
        StudioAppearanceMode.DARK -> AppThemeMode.DARK
        StudioAppearanceMode.DEVICE -> if (isSystemInDarkTheme()) AppThemeMode.DARK else AppThemeMode.LIGHT
    }

    val renderContent: @Composable () -> Unit = {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            // Check Master Studio Control (Global & Per-Channel)
            if (!studioAccess.masterStudioEnabled || !studioAccess.channelStudioEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                        .testTag("tubox_studio_disabled_state"),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StudioLockedFeatureBanner(
                        title = if (isBn) "YOU DVD Studio বর্তমানে বন্ধ আছে" else "YOU DVD Studio Temporarily Disabled",
                        subtitle = if (isBn) {
                            "অ্যাপ মালিক এই মুহূর্তে YOU DVD Studio বন্ধ রেখেছেন। আপনার চ্যানেলের সব ভিডিও, সাবস্ক্রাইবার, আয় ও সেটিংস সম্পূর্ণ নিরাপদ আছে।"
                        } else {
                            "The App Owner has disabled YOU DVD Studio right now. All your videos, subscribers, earnings, and settings remain safely preserved."
                        }
                    )
                }
            } else {
                var showChannelSettings by remember { mutableStateOf(false) }

                LaunchedEffect(ch.id, allVideos.size, channelComments.size) {
                    vm.refreshChannelAnalytics(ch.id)
                    vm.refreshStudioDashboard(ch.id)
                }

                if (showChannelSettings) {
                    StudioChannelSettingsSheet(
                        channel = ch,
                        settings = settings,
                        access = studioAccess,
                        isBn = isBn,
                        vm = vm,
                        onClose = { showChannelSettings = false }
                    )
                } else {
                    val currency = remember(settings.currencyCode) {
                        StudioCurrency.fromCode(settings.currencyCode)
                    }
                    val channelVideos = remember(allVideos, ch.id) { allVideos.filter { it.channelId == ch.id } }
                    val videoTitleMap = remember(channelVideos) { channelVideos.associate { it.id to it.title } }
                    val playlists by remember(ch.id) { vm.repository.observeChannelPlaylists(ch.id) }
                        .collectAsStateWithLifecycle(initialValue = emptyList())

                    val visibleNavTabs = remember(studioAccess) {
                        StudioNavTab.entries.filter { studioAccess.isEnabled(it.featureKey) }
                    }
                    var activeTab by remember { mutableStateOf(StudioNavTab.DASHBOARD) }
                    LaunchedEffect(visibleNavTabs) {
                        if (visibleNavTabs.isNotEmpty() && activeTab !in visibleNavTabs) {
                            activeTab = visibleNavTabs.first()
                        }
                    }

                    var analyticsPeriodTab by remember { mutableIntStateOf(0) } // 0=Daily, 1=Weekly, 2=28d/Monthly, 3=Custom
                    var customStartDays by remember { mutableStateOf("14") }
                    var customEndDays by remember { mutableStateOf("0") }
                    var contentFilter by remember { mutableStateOf("ALL") } // ALL, LONG, SHORT, DRAFT
                    var editingVideo by remember { mutableStateOf<VideoEntity?>(null) }

                    val activeReport: PeriodAnalyticsReport? = when (analyticsPeriodTab) {
                        0 -> daily
                        1 -> weekly
                        2 -> monthly
                        else -> custom
                    }

                    Scaffold(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("tubox_studio_screen"),
                        bottomBar = {
                            if (visibleNavTabs.isNotEmpty()) {
                                NavigationBar(
                                    windowInsets = WindowInsets.navigationBars,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    tonalElevation = 4.dp
                                ) {
                                    visibleNavTabs.forEach { tab ->
                                        NavigationBarItem(
                                            selected = activeTab == tab,
                                            onClick = { activeTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = tab.icon,
                                                    contentDescription = if (isBn) tab.labelBn else tab.labelEn
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = if (isBn) tab.labelBn else tab.labelEn,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.testTag("studio_nav_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            // Top YouTube Studio Mobile-Style Header
                            Surface(
                                tonalElevation = 2.dp,
                                color = MaterialTheme.colorScheme.surfaceContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        ChannelAvatar(name = ch.name, avatarUri = ch.avatarUri, size = 40.dp)
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = ch.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (ch.verificationStatus == ChannelVerificationStatus.VERIFIED) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Verified,
                                                        contentDescription = "Verified Channel",
                                                        tint = TuboxEmerald,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Image(
                                                    painter = painterResource(id = R.drawable.youdvd_logo),
                                                    contentDescription = stringResource(id = R.string.cd_tubox_logo),
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clip(RoundedCornerShape(5.dp)),
                                                    contentScale = ContentScale.Fit
                                                )
                                                Text(
                                                    text = "YOU DVD Studio • ${currency.code} (${currency.symbol})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = onUploadVideo,
                                            modifier = Modifier
                                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                .testTag("studio_quick_upload_btn")
                                        ) {
                                            Icon(
                                                Icons.Filled.AddCircle,
                                                contentDescription = if (isBn) "লং ভিডিও আপলোড" else "Upload Long Video",
                                                tint = TuboxCrimson
                                            )
                                        }
                                        if (studioAccess.isEnabled(StudioFeatureKey.CHANNEL_SETTINGS)) {
                                            IconButton(
                                                onClick = { showChannelSettings = true },
                                                modifier = Modifier
                                                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("studio_channel_settings_btn")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Settings,
                                                    contentDescription = if (isBn) "চ্যানেল সেটিংস" else "Channel Settings"
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                vm.refreshChannelAnalytics(ch.id)
                                                vm.refreshStudioDashboard(ch.id)
                                            },
                                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Refresh,
                                                contentDescription = if (isBn) "রিফ্রেশ" else "Refresh studio"
                                            )
                                        }
                                    }
                                }
                            }

                            if (visibleNavTabs.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    StudioLockedFeatureBanner(
                                        title = if (isBn) "Studio-র সব মেনু বন্ধ রাখা হয়েছে" else "All Studio Menus Disabled",
                                        subtitle = if (isBn) {
                                            "অ্যাপ মালিক বর্তমানে ড্যাশবোর্ড, কনটেন্ট, অ্যানালিটিক্স, কমিউনিটি এবং Earn বন্ধ রেখেছেন।"
                                        } else {
                                            "The App Owner has disabled Dashboard, Content, Analytics, Community, and Earn for now."
                                        }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    when (activeTab) {
                                        StudioNavTab.DASHBOARD -> {
                                            val snap = dashboardSnapshot ?: StudioDashboardSnapshot(
                                                channelId = ch.id,
                                                viewsLast28Days = channelVideos.sumOf { it.views },
                                                watchTimeHoursLast28Days = channelVideos.sumOf { it.watchTimeSeconds } / 3600.0,
                                                revenueLast28DaysBdt = channelVideos.sumOf { it.earningsBdt },
                                                totalViews = channelVideos.sumOf { it.views },
                                                totalWatchTimeHours = validWatchHours
                                            )

                                            // Channel Banner / Identity + Total Subscribers
                                            item {
                                                Card(
                                                    shape = RoundedCornerShape(18.dp),
                                                    colors = CardDefaults.cardColors(
                                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                                    )
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(16.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                                    ) {
                                                        ChannelAvatar(name = ch.name, avatarUri = ch.avatarUri, size = 56.dp)
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = ch.name,
                                                                style = MaterialTheme.typography.titleLarge,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                            Text(
                                                                text = if (isBn) "মোট সাবস্ক্রাইবার" else "Total Subscribers",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            Text(
                                                                text = formatCompactCount(ch.subscriberCount.toLong()),
                                                                style = MaterialTheme.typography.headlineMedium,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = TuboxCrimson,
                                                                modifier = Modifier.testTag("studio_dashboard_subscribers")
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // Last 28 Days Views & Watch Time
                                            item {
                                                Text(
                                                    text = if (isBn) "চ্যানেল অ্যানালিটিক্স (গত ২৮ দিন)" else "Channel Analytics (Last 28 Days)",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(Modifier.height(8.dp))
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    MetricStatCard(
                                                        title = if (isBn) "ভিউস (২৮ দিন)" else "Views (28d)",
                                                        value = formatCompactCount(snap.viewsLast28Days),
                                                        subtitle = if (isBn) "মোট ${snap.totalViews}" else "Total ${snap.totalViews}",
                                                        icon = Icons.Filled.Visibility,
                                                        accentColor = TuboxCrimson,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("studio_dashboard_28d_views")
                                                    )
                                                    MetricStatCard(
                                                        title = if (isBn) "ওয়াচ টাইম (২৮ দিন)" else "Watch Time (28d)",
                                                        value = "${"%.1f".format(snap.watchTimeHoursLast28Days)}h",
                                                        subtitle = "${currency.formatFromBdt(snap.revenueLast28DaysBdt)} est.",
                                                        icon = Icons.Filled.Schedule,
                                                        accentColor = TuboxAmber,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("studio_dashboard_28d_watchtime")
                                                    )
                                                }
                                            }

                                            // Quick Creator Actions
                                            item {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Button(onClick = onUploadVideo, modifier = Modifier.weight(1f)) {
                                                        Icon(Icons.Filled.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(if (isBn) "আপলোড" else "Upload", maxLines = 1)
                                                    }
                                                    if (com.example.live.LiveFeatureGate.isAnyLiveEnabled(config)) {
                                                        FilledTonalButton(onClick = onOpenLive, modifier = Modifier.weight(1f)) {
                                                            Icon(Icons.Filled.Podcasts, contentDescription = null, modifier = Modifier.size(18.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text(strings.live, maxLines = 1)
                                                        }
                                                    }
                                                    FilledTonalButton(onClick = onOpenInbox, modifier = Modifier.weight(1f)) {
                                                        Icon(Icons.Filled.Inbox, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(strings.inbox, maxLines = 1)
                                                    }
                                                }
                                            }

                                            // Latest Published Video Performance (Views, Likes, Comments, Rank, Avg % Viewed)
                                            if (snap.latestVideoId != null) {
                                                item {
                                                    Text(
                                                        text = if (isBn) "সর্বশেষ প্রকাশিত ভিডিওর পারফরম্যান্স" else "Latest Published Content",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Spacer(Modifier.height(6.dp))
                                                    Card(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable { onOpenVideoAnalytics(snap.latestVideoId) }
                                                            .testTag("studio_dashboard_latest_video_card"),
                                                        shape = RoundedCornerShape(16.dp),
                                                        colors = CardDefaults.cardColors(
                                                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                                                        )
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(14.dp),
                                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                            ) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(10.dp),
                                                                    color = TuboxCrimson.copy(alpha = 0.14f),
                                                                    modifier = Modifier.size(48.dp)
                                                                ) {
                                                                    Box(contentAlignment = Alignment.Center) {
                                                                        Icon(
                                                                            Icons.Filled.PlayArrow,
                                                                            contentDescription = null,
                                                                            tint = TuboxCrimson
                                                                        )
                                                                    }
                                                                }
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text(
                                                                        text = snap.latestVideoTitle.orEmpty(),
                                                                        style = MaterialTheme.typography.titleMedium,
                                                                        fontWeight = FontWeight.Bold,
                                                                        maxLines = 2,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                    Text(
                                                                        text = formatDuration(snap.latestVideoDurationSeconds),
                                                                        style = MaterialTheme.typography.bodySmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            }

                                                            HorizontalDivider()

                                                            // Views, Likes, Comments
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                StudioMiniStat(
                                                                    label = if (isBn) "ভিউস" else "Views",
                                                                    value = "${snap.latestVideoViews}"
                                                                )
                                                                StudioMiniStat(
                                                                    label = if (isBn) "লাইকস" else "Likes",
                                                                    value = "${snap.latestVideoLikes}"
                                                                )
                                                                StudioMiniStat(
                                                                    label = if (isBn) "কমেন্টস" else "Comments",
                                                                    value = "${snap.latestVideoComments}"
                                                                )
                                                            }

                                                            HorizontalDivider()

                                                            // Video Ranking & Average Percentage Viewed
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Column {
                                                                    Text(
                                                                        text = if (isBn) "র‍্যাংকিং (Ranking by views)" else "Ranking by views",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                    Text(
                                                                        text = "#${snap.latestVideoRankInChannel} of ${snap.latestVideoTotalInChannel}",
                                                                        style = MaterialTheme.typography.titleMedium,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = TuboxViolet
                                                                    )
                                                                }
                                                                Column(horizontalAlignment = Alignment.End) {
                                                                    Text(
                                                                        text = if (isBn) "গড় দেখার হার (Avg % Viewed)" else "Average percentage viewed",
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                    Text(
                                                                        text = "${"%.1f".format(snap.latestVideoAvgPercentageViewed)}% (${formatDuration(snap.latestVideoAvgViewDurationSeconds.toLong())})",
                                                                        style = MaterialTheme.typography.titleMedium,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = TuboxEmerald
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // Recent Comments Preview if Community is enabled
                                            if (studioAccess.isEnabled(StudioFeatureKey.COMMUNITY) &&
                                                config.commentsEnabled &&
                                                channelComments.isNotEmpty()
                                            ) {
                                                item {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = if (isBn) "সাম্প্রতিক মন্তব্য" else "Recent Comments",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        TextButton(onClick = { activeTab = StudioNavTab.COMMUNITY }) {
                                                            Text(if (isBn) "সব দেখুন" else "View All")
                                                        }
                                                    }
                                                    val recent = channelComments.first()
                                                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                                        Column(modifier = Modifier.padding(12.dp)) {
                                                            Text(
                                                                text = "${recent.authorName} • ${videoTitleMap[recent.videoId] ?: "Video"}",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                color = TuboxAmber
                                                            )
                                                            Spacer(Modifier.height(2.dp))
                                                            Text(recent.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        StudioNavTab.CONTENT -> {
                                            item {
                                                val contentFilters = buildList {
                                                    add("ALL" to if (isBn) "সব (${channelVideos.size})" else "All (${channelVideos.size})")
                                                    add("LONG" to "Long")
                                                    if (config.shortsEnabled) add("SHORT" to "Shorts")
                                                    add("DRAFT" to if (isBn) "ড্রাফট" else "Drafts")
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    contentFilters.forEach { (key, label) ->
                                                        FilterChip(
                                                            selected = contentFilter == key,
                                                            onClick = { contentFilter = key },
                                                            label = { Text(label) }
                                                        )
                                                    }
                                                }
                                            }

                                            val filteredContent = channelVideos.filter { v ->
                                                val shortAllowed = config.shortsEnabled || v.contentType != ContentType.SHORT
                                                shortAllowed && when (contentFilter) {
                                                    "LONG" -> v.contentType == ContentType.LONG
                                                    "SHORT" -> v.contentType == ContentType.SHORT
                                                    "DRAFT" -> v.publishStatus != PublishStatus.PUBLISHED
                                                    else -> true
                                                }
                                            }

                                            if (filteredContent.isEmpty()) {
                                                item {
                                                    val isShortFilter = contentFilter == "SHORT"
                                                    EmptyStateView(
                                                        icon = Icons.Filled.VideoLibrary,
                                                        title = if (isBn) "কোনো ভিডিও নেই" else "No Videos in This Filter",
                                                        subtitle = when {
                                                            isShortFilter && isBn -> "শর্ট ভিডিও আপলোড করতে অ্যাপের হোম পেজের প্লাস (+) আইকন ব্যবহার করুন।"
                                                            isShortFilter -> "Use the plus (+) icon on the app Home page to upload Short videos."
                                                            isBn -> "লং ভিডিও আপলোড করে এখানে পরিচালনা করুন।"
                                                            else -> "Upload Long Videos to manage them inside YOU DVD Studio Content."
                                                        },
                                                        actionLabel = if (isShortFilter) null else if (isBn) "লং ভিডিও আপলোড" else "Upload Long Video",
                                                        onAction = if (isShortFilter) null else onUploadVideo
                                                    )
                                                }
                                            } else {
                                                items(filteredContent, key = { it.id }) { v ->
                                                    Card(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable { onWatchVideo(v.id) },
                                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(12.dp),
                                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text(v.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                                    Text(
                                                                        "${v.contentType.name} • ${v.aspectRatio} • ${v.publishStatus.displayName} • ${v.views} views • ${currency.formatFromBdt(v.earningsBdt)}",
                                                                        style = MaterialTheme.typography.bodySmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                                IconButton(
                                                                    onClick = { editingVideo = v },
                                                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                                ) {
                                                                    Icon(Icons.Filled.Edit, contentDescription = "Edit Video")
                                                                }
                                                                IconButton(
                                                                    onClick = { vm.studioDeleteVideo(ch.id, v.id) },
                                                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                                                ) {
                                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Video", tint = MaterialTheme.colorScheme.error)
                                                                }
                                                            }
                                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                                FilledTonalButton(
                                                                    onClick = { onOpenVideoAnalytics(v.id) },
                                                                    modifier = Modifier.heightIn(min = 40.dp)
                                                                ) {
                                                                    Text("Analytics", style = MaterialTheme.typography.labelSmall)
                                                                }
                                                                if (v.publishStatus != PublishStatus.PUBLISHED) {
                                                                    Button(
                                                                        onClick = { vm.publishVideoNow(v.id) },
                                                                        modifier = Modifier.heightIn(min = 40.dp)
                                                                    ) {
                                                                        Text("Publish Now", style = MaterialTheme.typography.labelSmall)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        StudioNavTab.ANALYTICS -> {
                                            item {
                                                Text(
                                                    text = if (isBn) "চ্যানেল অ্যানালিটিক্স ও র‍্যাংকিং" else "Channel Analytics & Rankings",
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    listOf(
                                                        0 to strings.dailyReport,
                                                        1 to strings.weeklyReport,
                                                        2 to strings.monthlyReport,
                                                        3 to "Custom"
                                                    ).forEach { (idx, label) ->
                                                        FilterChip(
                                                            selected = analyticsPeriodTab == idx,
                                                            onClick = { analyticsPeriodTab = idx },
                                                            label = { Text(label) }
                                                        )
                                                    }
                                                }
                                                if (analyticsPeriodTab == 3) {
                                                    Spacer(Modifier.height(8.dp))
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        OutlinedTextField(
                                                            value = customStartDays,
                                                            onValueChange = { customStartDays = it.filter { c -> c.isDigit() } },
                                                            label = { Text("From days ago") },
                                                            modifier = Modifier.weight(1f),
                                                            singleLine = true
                                                        )
                                                        OutlinedTextField(
                                                            value = customEndDays,
                                                            onValueChange = { customEndDays = it.filter { c -> c.isDigit() } },
                                                            label = { Text("To days ago") },
                                                            modifier = Modifier.weight(1f),
                                                            singleLine = true
                                                        )
                                                        Button(onClick = {
                                                            vm.loadCustomRangeReport(
                                                                ch.id,
                                                                customStartDays.toIntOrNull() ?: 14,
                                                                customEndDays.toIntOrNull() ?: 0
                                                            )
                                                        }) {
                                                            Text("Load")
                                                        }
                                                    }
                                                }
                                            }

                                            if (activeReport != null) {
                                                item {
                                                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                            Text(activeReport.periodLabel, style = MaterialTheme.typography.titleMedium, color = TuboxAmber)
                                                            ReportStatRow("New Subscribers", "+${activeReport.newSubscribers}", currency.formatFromBdt(0.0))
                                                            ReportStatRow("Lost Subscribers", "-${activeReport.lostSubscribers}", "—")
                                                            ReportStatRow("Total Views", "${activeReport.totalViews}", currency.formatFromBdt(activeReport.earningsBdt))
                                                            ReportStatRow("Watch Time", "${"%.2f".format(activeReport.watchTimeHours)} hrs", currency.formatFromBdt(activeReport.earningsBdt))
                                                            if (activeReport.previousMonthViews != null) {
                                                                HorizontalDivider()
                                                                Text(
                                                                    "Previous 30d: ${activeReport.previousMonthViews} views • ${currency.formatFromBdt(activeReport.previousMonthEarningsBdt ?: 0.0)}",
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            item {
                                                Text(
                                                    text = if (isBn) "ভিডিও র‍্যাংকিং ও গড় দেখার হার (${videoRankings.size})" else "Video Rankings & Retention (${videoRankings.size})",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

                                            items(videoRankings, key = { it.videoId }) { va ->
                                                Card(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { onOpenVideoAnalytics(va.videoId) },
                                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                                                ) {
                                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                        Surface(
                                                            shape = RoundedCornerShape(8.dp),
                                                            color = if (va.rankInChannel == 1) TuboxAmber else MaterialTheme.colorScheme.surfaceVariant
                                                        ) {
                                                            Text(
                                                                "#${va.rankInChannel}",
                                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                                fontFamily = MonoFontFamily,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (va.rankInChannel == 1) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        Spacer(Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(va.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            Text(
                                                                "${va.views} views • Avg ${"%.1f".format(va.audienceRetentionPercent)}% viewed • ${currency.formatFromBdt(va.earningsBdt)}",
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        Icon(Icons.Filled.ChevronRight, contentDescription = "View video analytics")
                                                    }
                                                }
                                            }
                                        }

                                        StudioNavTab.COMMUNITY -> {
                                            item {
                                                StudioCommunityTabContent(
                                                    channelId = ch.id,
                                                    posts = communityPosts,
                                                    comments = channelComments,
                                                    commentsEnabledPlatform = config.commentsEnabled,
                                                    videoTitleMap = videoTitleMap,
                                                    isBn = isBn,
                                                    vm = vm
                                                )
                                            }
                                        }

                                        StudioNavTab.EARN -> {
                                            val summary = monetizationSummary

                                            item {
                                                Card(
                                                    colors = CardDefaults.cardColors(
                                                        containerColor = if (ch.monetizationStatus == MonetizationStatus.APPROVED) {
                                                            TuboxEmerald.copy(alpha = 0.14f)
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceContainer
                                                        }
                                                    )
                                                ) {
                                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Text(
                                                            text = if (isBn) "YOU DVD থেকে আয় (Earn)" else "Earn on YOU DVD",
                                                            style = MaterialTheme.typography.titleLarge,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            "Status: ${ch.monetizationStatus.label}",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            color = if (ch.monetizationStatus == MonetizationStatus.APPROVED) TuboxEmerald else TuboxAmber
                                                        )
                                                        Text(
                                                            text = "Available: ${currency.formatFromBdt(ch.balanceBdt)} • Lifetime: ${currency.formatFromBdt(ch.totalEarningsBdt)}",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                            }
                                            item {
                                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                        if (summary != null) {
                                                            Text(
                                                                mStrings.windowLabel(
                                                                    summary.config.timeWindowEnabled,
                                                                    summary.config.timeWindowValue,
                                                                    summary.config.timeWindowUnit
                                                                ),
                                                                style = MaterialTheme.typography.titleMedium
                                                            )
                                                            summary.enabledConditions.forEach { cond ->
                                                                val condTitle = when (cond.type) {
                                                                    com.example.monetization.MonetizationConditionType.SUBSCRIBERS -> mStrings.subscriberCountLabel
                                                                    com.example.monetization.MonetizationConditionType.LONG_WATCH_TIME -> mStrings.longVideoWatchTimeLabel
                                                                    com.example.monetization.MonetizationConditionType.SHORT_VIEWS -> mStrings.shortVideoValidViewsLabel
                                                                    com.example.monetization.MonetizationConditionType.LIVE_DURATION -> mStrings.requiredLiveDurationLabel
                                                                    com.example.monetization.MonetizationConditionType.LIVE_VIEWERS -> mStrings.liveMinViewersLabel
                                                                }
                                                                val unitSuffix = mStrings.unitLabel(cond.unitCode).let { if (it.isBlank()) "" else " $it" }
                                                                val curFormatted = com.example.localization.MonetizationLocalization.formatCount(cond.currentValue, language, if (cond.currentValue < 10.0 && cond.currentValue % 1.0 != 0.0) 1 else 0)
                                                                val reqFormatted = com.example.localization.MonetizationLocalization.formatCount(cond.requiredValue, language, 0)
                                                                Text("$condTitle: $curFormatted$unitSuffix / $reqFormatted$unitSuffix", style = MaterialTheme.typography.bodyMedium)
                                                                LinearProgressIndicator(
                                                                    progress = { cond.progressFraction },
                                                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                                                    color = if (cond.isMet) TuboxEmerald else TuboxViolet
                                                                )
                                                            }
                                                            if (summary.config.levelsEnabled && summary.achievedLevelsCount > 0) {
                                                                Text(
                                                                    text = "${mStrings.levelsSectionTitle}: ${summary.achievedLevelsCount}/${summary.levelStatuses.size} ${mStrings.levelQualifiedBadge}",
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    color = TuboxEmerald,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                            }
                                                        } else {
                                                            val reqSubs = config.minSubscribersForMonetization.coerceAtLeast(1)
                                                            val reqHours = config.minWatchHoursForMonetization.coerceAtLeast(1)
                                                            Text("Subscribers: ${ch.subscriberCount} / $reqSubs", style = MaterialTheme.typography.bodyMedium)
                                                            LinearProgressIndicator(progress = { (ch.subscriberCount.toFloat() / reqSubs).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), color = TuboxViolet)
                                                            Text("Valid Watch Hours: ${"%.2f".format(validWatchHours)} / $reqHours hrs", style = MaterialTheme.typography.bodyMedium)
                                                            LinearProgressIndicator(progress = { (validWatchHours.toFloat() / reqHours).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), color = TuboxCrimson)
                                                        }
                                                        val eligible = summary?.canApplyForGlobalOrAnyLevel ?: false
                                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                            if (ch.monetizationStatus == MonetizationStatus.NOT_APPLIED || ch.monetizationStatus == MonetizationStatus.REJECTED) {
                                                                Button(
                                                                    onClick = { vm.applyForMonetization() },
                                                                    enabled = eligible,
                                                                    modifier = Modifier.weight(1f)
                                                                ) {
                                                                    Text(strings.applyNow)
                                                                }
                                                            }
                                                            FilledTonalButton(onClick = onOpenMonetization, modifier = Modifier.weight(1f)) {
                                                                Text(mStrings.headerTitle)
                                                            }
                                                            FilledTonalButton(
                                                                onClick = onOpenWithdraw,
                                                                modifier = Modifier.weight(1f).testTag("studio_creator_payment_btn")
                                                            ) {
                                                                Text("Creator Payment")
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

                    editingVideo?.let { ev ->
                        EditChannelVideoDialog(
                            video = ev,
                            playlists = playlists,
                            onDismiss = { editingVideo = null },
                            onSave = { title, tagline, desc, status, plId ->
                                vm.studioUpdateVideo(ch.id, ev.id, title, tagline, desc, status, plId)
                                editingVideo = null
                            }
                        )
                    }
                }
            }
        }
    }

    if (studioThemeOverride != null) {
        TuboxTheme(themeMode = studioThemeOverride) {
            renderContent()
        }
    } else {
        renderContent()
    }
}

@Composable
private fun StudioMiniStat(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun StudioCommunityTabContent(
    channelId: String,
    posts: List<CommunityPostEntity>,
    comments: List<com.example.data.local.CommentEntity>,
    commentsEnabledPlatform: Boolean,
    videoTitleMap: Map<String, String>,
    isBn: Boolean,
    vm: TuboxViewModel
) {
    var subTab by remember { mutableIntStateOf(0) } // 0=Comments, 1=Posts & Polls
    var newPostText by remember { mutableStateOf("") }
    var pollA by remember { mutableStateOf("") }
    var pollB by remember { mutableStateOf("") }
    var replyingCommentId by remember { mutableStateOf<String?>(null) }
    var replyText by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                label = { Text(if (isBn) "কমেন্টস (${comments.size})" else "Comments (${comments.size})") }
            )
            FilterChip(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                label = { Text(if (isBn) "পোস্ট ও পোল (${posts.size})" else "Posts & Polls (${posts.size})") }
            )
        }

        if (subTab == 0) {
            if (!commentsEnabledPlatform) {
                StudioLockedFeatureBanner(
                    title = if (isBn) "প্ল্যাটফর্মে কমেন্টস বন্ধ আছে" else "Comments Disabled",
                    subtitle = if (isBn) "অ্যাপের গ্লোবাল কমেন্ট সিস্টেম বর্তমানে বন্ধ রাখা হয়েছে।" else "Global platform comments are currently turned off."
                )
            } else if (comments.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Comment,
                    title = if (isBn) "এখনো কোনো কমেন্ট নেই" else "No Comments Yet",
                    subtitle = if (isBn) "দর্শকদের কমেন্ট এখানে দেখা যাবে যেন আপনি উত্তর ও মডারেট করতে পারেন।" else "Viewer comments across your videos appear here."
                )
            } else {
                comments.forEach { c ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    videoTitleMap[c.videoId] ?: "Channel Video",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TuboxAmber,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date(c.timestamp)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(c.authorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(c.text, style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    replyingCommentId = if (replyingCommentId == c.id) null else c.id
                                    replyText = "@${c.authorName} "
                                }) {
                                    Icon(Icons.Filled.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "উত্তর দিন" else "Reply")
                                }
                                TextButton(onClick = { vm.studioDeleteComment(channelId, c.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "মুছুন" else "Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (replyingCommentId == c.id) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = replyText,
                                        onValueChange = { replyText = it },
                                        modifier = Modifier.weight(1f),
                                        label = { Text(if (isBn) "ক্রিয়েটর উত্তর" else "Creator Reply") },
                                        singleLine = true
                                    )
                                    Button(onClick = {
                                        vm.postComment(c.videoId, replyText) {
                                            replyText = ""
                                            replyingCommentId = null
                                        }
                                    }) {
                                        Text(if (isBn) "পাঠান" else "Send")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "নতুন কমিউনিটি পোস্ট বা পোল লিখুন" else "Create Community Post or Poll",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = newPostText,
                        onValueChange = { newPostText = it },
                        label = { Text(if (isBn) "পোস্টের লেখা লিখুন..." else "Share an update with subscribers...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_community_post_input"),
                        minLines = 2
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pollA,
                            onValueChange = { pollA = it },
                            label = { Text("Poll Option A (Optional)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = pollB,
                            onValueChange = { pollB = it },
                            label = { Text("Poll Option B (Optional)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Button(
                        onClick = {
                            vm.studioCreateCommunityPost(channelId, newPostText, pollA, pollB) {
                                newPostText = ""
                                pollA = ""
                                pollB = ""
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("studio_community_publish_btn")
                    ) {
                        Text(if (isBn) "পোস্ট প্রকাশ করুন" else "Publish Post")
                    }
                }
            }

            if (posts.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Forum,
                    title = if (isBn) "কোনো কমিউনিটি পোস্ট নেই" else "No Community Posts",
                    subtitle = if (isBn) "উপরের বক্স থেকে দর্শকদের জন্য প্রথম পোস্ট তৈরি করুন।" else "Publish an announcement or poll above."
                )
            } else {
                posts.forEach { post ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(post.text, style = MaterialTheme.typography.bodyMedium)
                            if (post.pollOptionA.isNotBlank() && post.pollOptionB.isNotBlank()) {
                                Text(
                                    text = "Poll: ${post.pollOptionA} (${post.votesA}) vs ${post.pollOptionB} (${post.votesB})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TuboxAmber
                                )
                            }
                            Text(
                                text = "Likes: ${post.likesCount} • ${SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(post.createdAt))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
