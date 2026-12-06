package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.*
import com.example.model.*
import com.example.ui.components.ChannelAvatar
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerIntelligenceDashboardView(
    vm: TuboxViewModel,
    snapshot: OwnerIntelligenceSnapshot,
    platformConfig: PlatformConfigEntity,
    adConfig: AdPlatformConfigEntity,
    adTypeConfigs: List<AdTypeConfigEntity>,
    campaigns: List<AdCampaignEntity>,
    aiPermissions: List<AiSettingPermissionEntity>,
    notifications: List<NotificationEntity>,
    selectedRange: OwnerAnalyticsRange,
    isBn: Boolean,
    onNavigateSection: (Int) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_intelligence_dashboard")
    ) {
        val isWide = maxWidth >= 820.dp
        val isMedium = maxWidth >= 560.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Hero Banner (exact reference gradient & System Active pill)
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, OwnerCyanNeon.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .background(OwnerHeroBannerBrush)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = null,
                                tint = Color(0xFFFFD54F),
                                modifier = Modifier.padding(10.dp).size(30.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "বিজ্ঞাপন ব্যবস্থাপনা" else "Advertisement Management",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (isBn) "বিজ্ঞাপন, ক্যাম্পেইন ও পারফরম্যান্স পরিচালনা করুন" else "Manage Ads, Run Campaigns & Track Performance",
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2
                            )
                        }
                        Surface(
                            color = if (platformConfig.adsEnabled) OwnerGreenActive else OwnerRedOff,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.clickable {
                                vm.ownerUpdateMasterFeatureFlags(platformConfig.copy(adsEnabled = !platformConfig.adsEnabled))
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (platformConfig.adsEnabled) Icons.Filled.CheckCircle else Icons.Filled.PauseCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (platformConfig.adsEnabled) {
                                        if (isBn) "সিস্টেম চালু" else "System Active"
                                    } else {
                                        if (isBn) "সিস্টেম বন্ধ" else "System Off"
                                    },
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 2. Top 4 Gradient KPI Tiles
            item {
                val tiles = listOf(
                    KpiTileSpec(if (isBn) "মোট আবেদন" else "Total Applications", "${snapshot.totalApplications}", Icons.Filled.Handshake, OwnerKpiBlueBrush, 1),
                    KpiTileSpec(if (isBn) "অনুমোদিত বিজ্ঞাপন" else "Approved Ads", "${snapshot.approvedAds}", Icons.Filled.CheckCircle, OwnerKpiGreenBrush, 1),
                    KpiTileSpec(if (isBn) "চলমান বিজ্ঞাপন" else "Running Ads", "${snapshot.runningAds}", Icons.Filled.PlayArrow, OwnerKpiOrangeBrush, 10),
                    KpiTileSpec(if (isBn) "মোট আয়" else "Total Revenue", "৳${formatCompactOwner(snapshot.totalAdRevenueBdt.toLong())}", Icons.Filled.BarChart, OwnerKpiPurpleBrush, 12)
                )
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        tiles.forEach { t ->
                            KpiGradientCard(t, modifier = Modifier.weight(1f)) { onNavigateSection(t.targetSection) }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiGradientCard(tiles[0], modifier = Modifier.weight(1f)) { onNavigateSection(1) }
                            KpiGradientCard(tiles[1], modifier = Modifier.weight(1f)) { onNavigateSection(1) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiGradientCard(tiles[2], modifier = Modifier.weight(1f)) { onNavigateSection(10) }
                            KpiGradientCard(tiles[3], modifier = Modifier.weight(1f)) { onNavigateSection(12) }
                        }
                    }
                }
            }

            // 3. Row 1: Ad Control Center | Audience Analytics Chart | Popular Channels
            item {
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        AdControlCenterDashboardCard(
                            platformConfig = platformConfig,
                            adConfig = adConfig,
                            adTypeConfigs = adTypeConfigs,
                            vm = vm,
                            isBn = isBn,
                            modifier = Modifier.weight(1.05f),
                            onOpenAllTypes = { onNavigateSection(1) }
                        )
                        AudienceChartDashboardCard(
                            snapshot = snapshot,
                            selectedRange = selectedRange,
                            isBn = isBn,
                            onSelectRange = { vm.setOwnerAnalyticsRange(it) },
                            modifier = Modifier.weight(1.25f)
                        )
                        PopularChannelsDashboardCard(
                            channels = snapshot.popularChannels,
                            isBn = isBn,
                            modifier = Modifier.weight(1f),
                            onOpenChannelAnalytics = { onNavigateSection(3) }
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AdControlCenterDashboardCard(
                            platformConfig = platformConfig,
                            adConfig = adConfig,
                            adTypeConfigs = adTypeConfigs,
                            vm = vm,
                            isBn = isBn,
                            modifier = Modifier.fillMaxWidth(),
                            onOpenAllTypes = { onNavigateSection(1) }
                        )
                        AudienceChartDashboardCard(
                            snapshot = snapshot,
                            selectedRange = selectedRange,
                            isBn = isBn,
                            onSelectRange = { vm.setOwnerAnalyticsRange(it) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        PopularChannelsDashboardCard(
                            channels = snapshot.popularChannels,
                            isBn = isBn,
                            modifier = Modifier.fillMaxWidth(),
                            onOpenChannelAnalytics = { onNavigateSection(3) }
                        )
                    }
                }
            }

            // 4. Row 2: Popular Videos | Viewer Interests Donut | Smart Video Promo | AI Assistant Permissions
            item {
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        PopularVideosDashboardCard(snapshot.popularVideos, isBn, Modifier.weight(1.1f)) { onNavigateSection(4) }
                        ViewerInterestsDonutCard(snapshot.categoryInterests, isBn, Modifier.weight(1.1f)) { onNavigateSection(2) }
                        SmartVideoPromoDashboardCard(adConfig, vm, isBn, Modifier.weight(1f)) { onNavigateSection(5) }
                        AiPermissionsSummaryCard(aiPermissions, vm, isBn, Modifier.weight(1f)) { onNavigateSection(7) }
                    }
                } else if (isMedium) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            PopularVideosDashboardCard(snapshot.popularVideos, isBn, Modifier.weight(1f)) { onNavigateSection(4) }
                            ViewerInterestsDonutCard(snapshot.categoryInterests, isBn, Modifier.weight(1f)) { onNavigateSection(2) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            SmartVideoPromoDashboardCard(adConfig, vm, isBn, Modifier.weight(1f)) { onNavigateSection(5) }
                            AiPermissionsSummaryCard(aiPermissions, vm, isBn, Modifier.weight(1f)) { onNavigateSection(7) }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PopularVideosDashboardCard(snapshot.popularVideos, isBn, Modifier.fillMaxWidth()) { onNavigateSection(4) }
                        ViewerInterestsDonutCard(snapshot.categoryInterests, isBn, Modifier.fillMaxWidth()) { onNavigateSection(2) }
                        SmartVideoPromoDashboardCard(adConfig, vm, isBn, Modifier.fillMaxWidth()) { onNavigateSection(5) }
                        AiPermissionsSummaryCard(aiPermissions, vm, isBn, Modifier.fillMaxWidth()) { onNavigateSection(7) }
                    }
                }
            }

            // 5. Row 3: Ad Campaign Management | Ad Revenue | Recent Notifications
            item {
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        CampaignManagementSummaryCard(campaigns, vm, isBn, Modifier.weight(1.45f), { onNavigateSection(9) }, { onNavigateSection(10) })
                        AdRevenueSummaryCard(snapshot, isBn, Modifier.weight(0.95f)) { onNavigateSection(12) }
                        RecentNotificationsDashboardCard(notifications, isBn, Modifier.weight(1.1f)) { onNavigateSection(13) }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CampaignManagementSummaryCard(campaigns, vm, isBn, Modifier.fillMaxWidth(), { onNavigateSection(9) }, { onNavigateSection(10) })
                        AdRevenueSummaryCard(snapshot, isBn, Modifier.fillMaxWidth()) { onNavigateSection(12) }
                        RecentNotificationsDashboardCard(notifications, isBn, Modifier.fillMaxWidth()) { onNavigateSection(13) }
                    }
                }
            }
        }
    }
}

private data class KpiTileSpec(
    val title: String,
    val value: String,
    val icon: ImageVector,
    val brush: Brush,
    val targetSection: Int
)

@Composable
private fun KpiGradientCard(
    spec: KpiTileSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .height(82.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(spec.brush)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = spec.icon,
                contentDescription = spec.title,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(30.dp)
            )
            Column {
                Text(
                    text = spec.title,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = spec.value,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AdControlCenterDashboardCard(
    platformConfig: PlatformConfigEntity,
    adConfig: AdPlatformConfigEntity,
    adTypeConfigs: List<AdTypeConfigEntity>,
    vm: TuboxViewModel,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    onOpenAllTypes: () -> Unit
) {
    val typeMap = remember(adTypeConfigs) { adTypeConfigs.associateBy { it.code.uppercase() } }
    val enabledCsvSet = remember(adConfig.enabledAdTypesCsv) {
        vm.repository.adEngine.parseEnabledAdTypeCodes(adConfig)
    }
    val quickRows = remember(isBn) {
        listOf(
            "SKIPPABLE_VIDEO" to (if (isBn) "স্কিপ বিজ্ঞাপন (Skip Ad)" else "Skippable Ad"),
            "FIXED_DURATION" to (if (isBn) "নির্দিষ্ট সময়ের বিজ্ঞাপন" else "Fixed Duration Ad"),
            "BANNER_AD" to (if (isBn) "ব্যানার বিজ্ঞাপন" else "Banner Ad"),
            "NON_SKIPPABLE_VIDEO" to (if (isBn) "নন-স্কিপ বিজ্ঞাপন" else "Non-Skippable Ad"),
            "VIDEO_PRE_ROLL" to (if (isBn) "ভিডিও প্রী-রোল" else "Video Pre-Roll"),
            "VIDEO_MID_ROLL" to (if (isBn) "ভিডিও মিড-রোল" else "Video Mid-Roll"),
            "VIDEO_POST_ROLL" to (if (isBn) "ভিডিও পোস্ট-রোল" else "Video Post-Roll")
        )
    }

    OwnerGlowCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f).clickable { onOpenAllTypes() }
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isBn) "বিজ্ঞাপন নিয়ন্ত্রণ কেন্দ্র" else "Ad Control Center",
                    color = OwnerTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OwnerPillSwitch(
                checked = platformConfig.adsEnabled,
                onCheckedChange = { vm.ownerUpdateMasterFeatureFlags(platformConfig.copy(adsEnabled = it)) },
                onText = "ON",
                offText = "OFF",
                tag = "dash_master_ads_switch"
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            quickRows.forEach { (code, labelText) ->
                val isEnabled = typeMap[code]?.isEnabled ?: (code in enabledCsvSet)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(OwnerNavyCardInner)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = labelText,
                        color = OwnerTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    OwnerPillSwitch(
                        checked = isEnabled,
                        onCheckedChange = { vm.ownerToggleAdTypeByCode(code, it) },
                        tag = "dash_adtype_switch_$code"
                    )
                }
            }
        }
    }
}

@Composable
private fun AudienceChartDashboardCard(
    snapshot: OwnerIntelligenceSnapshot,
    selectedRange: OwnerAnalyticsRange,
    isBn: Boolean,
    onSelectRange: (OwnerAnalyticsRange) -> Unit,
    modifier: Modifier = Modifier
) {
    OwnerGlowCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.ShowChart, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isBn) "দর্শক বিশ্লেষণ (${selectedRange.labelBn})" else "Audience Analytics (${selectedRange.code})",
                    color = OwnerTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(OwnerAnalyticsRange.DAYS_30, OwnerAnalyticsRange.DAYS_7, OwnerAnalyticsRange.HOURS_24).forEach { r ->
                    val active = selectedRange == r
                    Surface(
                        color = if (active) OwnerBlueNeon else OwnerNavyCardInner,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (active) OwnerCyanNeon else OwnerBorderBlue),
                        modifier = Modifier.clickable { onSelectRange(r) }
                    ) {
                        Text(
                            text = r.code,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        OwnerBezierLineChart(points = snapshot.timeSeries, modifier = Modifier.fillMaxWidth())
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = (if (isBn) "মোট ভিউ: " else "Total Views: ") + formatCompactOwner(snapshot.totalVideoViews),
                color = OwnerCyanNeon,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = (if (isBn) "সক্রিয় দর্শক: " else "Active Viewers: ") + "${snapshot.activeViewersCount}",
                color = OwnerGreenActive,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PopularChannelsDashboardCard(
    channels: List<ChannelAnalyticsRow>,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    onOpenChannelAnalytics: () -> Unit
) {
    OwnerGlowCard(modifier = modifier, onClick = onOpenChannelAnalytics) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Whatshot, contentDescription = null, tint = Color(0xFFFF7043), modifier = Modifier.size(18.dp))
                Text(if (isBn) "জনপ্রিয় চ্যানেলসমূহ" else "Popular Channels", color = OwnerTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Text(if (isBn) "আরো »" else "More »", color = OwnerCyanNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        if (channels.isEmpty()) {
            Text(if (isBn) "এখনো কোনো চ্যানেল তৈরি হয়নি" else "No channels created yet", color = OwnerTextMuted, fontSize = 12.sp)
        } else {
            channels.take(5).forEachIndexed { idx, ch ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(OwnerNavyCardInner)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${idx + 1}",
                        color = OwnerGoldCrown,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    ChannelAvatar(name = ch.channelName, avatarUri = ch.avatarUri, size = 28.dp)
                    Text(
                        text = ch.channelName,
                        color = OwnerTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatCompactOwner(ch.totalViews),
                        color = OwnerTextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PopularVideosDashboardCard(
    videos: List<VideoAnalyticsRow>,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    onOpenMore: () -> Unit
) {
    OwnerGlowCard(modifier = modifier, onClick = onOpenMore) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.PlayCircleFilled, contentDescription = null, tint = OwnerRedOff, modifier = Modifier.size(18.dp))
                Text(if (isBn) "জনপ্রিয় ভিডিওসমূহ" else "Popular Videos", color = OwnerTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Text(if (isBn) "আরো দেখুন »" else "See More »", color = OwnerCyanNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        if (videos.isEmpty()) {
            Text(if (isBn) "এখনো কোনো ভিডিও আপলোড হয়নি" else "No videos uploaded yet", color = OwnerTextMuted, fontSize = 12.sp)
        } else {
            videos.take(3).forEachIndexed { idx, v ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(OwnerNavyCardInner)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("${idx + 1}", color = OwnerGoldCrown, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    if (v.thumbnailUri.isNotBlank()) {
                        AsyncImage(
                            model = v.thumbnailUri,
                            contentDescription = v.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(width = 38.dp, height = 26.dp).clip(RoundedCornerShape(5.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(width = 38.dp, height = 26.dp).clip(RoundedCornerShape(5.dp)).background(OwnerBorderBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Movie, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        text = v.title,
                        color = OwnerTextPrimary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Filled.Visibility, contentDescription = null, tint = OwnerTextMuted, modifier = Modifier.size(13.dp))
                    Text(formatCompactOwner(v.views), color = OwnerTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ViewerInterestsDonutCard(
    slices: List<CategoryInterestSlice>,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    onOpenAudience: () -> Unit
) {
    OwnerGlowCard(modifier = modifier, onClick = onOpenAudience) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.PieChart, contentDescription = null, tint = OwnerGoldCrown, modifier = Modifier.size(18.dp))
            Text(if (isBn) "দর্শকদের পছন্দের ধরন" else "Viewer Interests", color = OwnerTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OwnerCategoryDonutChart(slices = slices)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                slices.take(5).forEach { s ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(s.colorHex)))
                            Text(if (isBn) s.categoryNameBn else s.categoryName, color = OwnerTextPrimary, fontSize = 11.sp, maxLines = 1)
                        }
                        Text("${s.percentage.toInt()}%", color = OwnerTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartVideoPromoDashboardCard(
    adConfig: AdPlatformConfigEntity,
    vm: TuboxViewModel,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    onOpenSmartPromo: () -> Unit
) {
    OwnerGlowCard(modifier = modifier, onClick = onOpenSmartPromo) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(18.dp))
                Text(if (isBn) "স্মার্ট ভিডিও প্রচার" else "Smart Video Promo", color = OwnerTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            OwnerPillSwitch(
                checked = adConfig.smartPromotionEnabled,
                onCheckedChange = { vm.ownerUpdateAdPlatformConfig(adConfig.copy(smartPromotionEnabled = it)) },
                onText = "ON",
                offText = "OFF",
                tag = "dash_smart_promo_switch"
            )
        }
        val items = listOf(
            (if (isBn) "জনপ্রিয় ভিডিও সাজেশন" else "Popular Video Boost") to adConfig.smartPromotionEnabled,
            (if (isBn) "নতুন ক্রিয়েটর প্রচার" else "New Creator Promo") to adConfig.newCreatorPromotionEnabled,
            (if (isBn) "দর্শকের পছন্দ অনুযায়ী ভিডিও" else "Interest-Matched Videos") to adConfig.smartPromotionEnabled,
            (if (isBn) "ছোট চ্যানেল ও মানসম্মত প্রচার" else "Small Channel Quality Promo") to adConfig.smallChannelPromotionEnabled
        )
        items.forEach { (label, active) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                OwnerAiTickBadge(allowed = active)
                Text(label, color = OwnerTextPrimary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun AiPermissionsSummaryCard(
    aiPermissions: List<AiSettingPermissionEntity>,
    vm: TuboxViewModel,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    onOpenAi: () -> Unit
) {
    val permMap = remember(aiPermissions) { aiPermissions.associateBy { it.settingKey } }
    val previewKeys = if (isBn) {
        listOf(
            "ai_ad_management" to "বিজ্ঞাপন ব্যবস্থাপনা",
            "ai_audience_analytics" to "দর্শক বিশ্লেষণ",
            "ai_video_analytics" to "ভিডিও বিশ্লেষণ",
            "ai_analytics_report" to "রিপোর্ট তৈরি",
            "ai_smart_suggestion" to "স্মার্ট সাজেশন"
        )
    } else {
        listOf(
            "ai_ad_management" to "Ad Management",
            "ai_audience_analytics" to "Audience Analytics",
            "ai_video_analytics" to "Video Analytics",
            "ai_analytics_report" to "Report Generation",
            "ai_smart_suggestion" to "Smart Suggestions"
        )
    }
    OwnerGlowCard(modifier = modifier, onClick = onOpenAi) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(color = OwnerPurpleNeon, shape = RoundedCornerShape(6.dp)) {
                    Text("AI", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                }
                Text(if (isBn) "সহকারী অনুমতি" else "Assistant Permissions", color = OwnerTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Text("»", color = OwnerCyanNeon, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        previewKeys.forEach { (key, label) ->
            val p = permMap[key]
            val allowed = p?.aiAllowedToControl ?: false
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, color = OwnerTextPrimary, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                OwnerAiTickBadge(
                    allowed = allowed,
                    tag = "dash_ai_badge_$key",
                    onClick = {
                        vm.ownerUpdateSettingPermission(key, !allowed, p?.requiresOwnerApproval ?: false)
                    }
                )
            }
        }
    }
}

@Composable
private fun CampaignManagementSummaryCard(
    campaigns: List<AdCampaignEntity>,
    vm: TuboxViewModel,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    onNewCampaign: () -> Unit,
    onOpenAllCampaigns: () -> Unit
) {
    val featured = campaigns.firstOrNull { it.status == AdCampaignStatus.RUNNING && !it.isPausedByOwner } ?: campaigns.firstOrNull()
    val fmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    OwnerGlowCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.clickable { onOpenAllCampaigns() }
            ) {
                Icon(Icons.Filled.Campaign, contentDescription = null, tint = OwnerPurpleNeon, modifier = Modifier.size(18.dp))
                Text(if (isBn) "অ্যাড ক্যাম্পেইন ম্যানেজমেন্ট" else "Ad Campaign Management", color = OwnerTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Surface(
                color = OwnerBlueNeon,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable(onClick = onNewCampaign).testTag("dash_new_campaign_btn")
            ) {
                Text(
                    text = if (isBn) "+ নতুন ক্যাম্পেইন" else "+ New Campaign",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        if (featured == null) {
            Text(
                if (isBn) "কোনো বিজ্ঞাপন ক্যাম্পেইন নেই — '+ নতুন ক্যাম্পেইন' থেকে শুরু করুন।" else "No campaigns yet — tap '+ New Campaign' to create one.",
                color = OwnerTextMuted,
                fontSize = 12.sp
            )
        } else {
            val isRunning = featured.status == AdCampaignStatus.RUNNING && !featured.isPausedByOwner
            val progress = if (featured.targetImpressions > 0L) {
                (featured.impressionsServed.toFloat() / featured.targetImpressions.toFloat()).coerceIn(0f, 1f)
            } else 0f
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(OwnerNavyCardInner)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 86.dp, height = 56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(OwnerHeroBannerBrush),
                    contentAlignment = Alignment.TopStart
                ) {
                    if (featured.adVideoUri.isNotBlank() && featured.adFileType == "IMAGE") {
                        AsyncImage(
                            model = featured.adVideoUri,
                            contentDescription = featured.adVideoTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        color = if (isRunning) OwnerRedOff else OwnerGoldCrown,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Text(
                            text = if (isRunning) (if (isBn) "চলমান" else "LIVE") else (if (isBn) featured.status.labelBn else featured.status.name),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(featured.adVideoTitle.ifBlank { featured.companyName }, color = OwnerTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(featured.companyName, color = OwnerTextMuted, fontSize = 11.sp, maxLines = 1)
                    val sDate = featured.startDateMs?.let { fmt.format(Date(it)) } ?: "Now"
                    val eDate = featured.endDateMs?.let { fmt.format(Date(it)) } ?: "+${featured.campaignDays}d"
                    Text("📅 $sDate – $eDate", color = OwnerTextMuted, fontSize = 10.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = OwnerGreenActive,
                            trackColor = OwnerBorderBlue,
                            modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                        Text("${(progress * 100).toInt()}%", color = OwnerTextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                OwnerPillSwitch(
                    checked = isRunning,
                    onCheckedChange = { wantRun ->
                        vm.ownerUpdateAdCampaignStatus(
                            featured.id,
                            if (wantRun) AdCampaignStatus.RUNNING else AdCampaignStatus.PAUSED,
                            adminNote = "Dashboard quick toggle"
                        )
                    },
                    onText = "ON",
                    offText = "OFF"
                )
            }
        }
    }
}

@Composable
private fun AdRevenueSummaryCard(
    snapshot: OwnerIntelligenceSnapshot,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    onOpenRevenue: () -> Unit
) {
    OwnerGlowCard(modifier = modifier, onClick = onOpenRevenue) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = OwnerGoldCrown, modifier = Modifier.size(18.dp))
            Text(if (isBn) "বিজ্ঞাপন আয় (গত ৩০ দিন)" else "Ad Revenue (Last 30d)", color = OwnerTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "৳ ${"%,.0f".format(snapshot.monthlyAdRevenueBdt)}",
                    color = OwnerGreenActive,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (isBn) {
                        "সাপ্তাহিক: ৳${"%,.0f".format(snapshot.weeklyAdRevenueBdt)} • মোট: ৳${"%,.0f".format(snapshot.totalAdRevenueBdt)}"
                    } else {
                        "Weekly: ৳${"%,.0f".format(snapshot.weeklyAdRevenueBdt)} • Total: ৳${"%,.0f".format(snapshot.totalAdRevenueBdt)}"
                    },
                    color = OwnerTextMuted,
                    fontSize = 10.sp
                )
            }
            OwnerMiniGreenBarGraphic()
        }
    }
}

@Composable
private fun RecentNotificationsDashboardCard(
    notifications: List<NotificationEntity>,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    onSeeAll: () -> Unit
) {
    OwnerGlowCard(modifier = modifier, onClick = onSeeAll) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = Color(0xFFC084FC), modifier = Modifier.size(18.dp))
                Text(if (isBn) "সাম্প্রতিক নোটিফিকেশন" else "Recent Notifications", color = OwnerTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Text(if (isBn) "সব দেখুন »" else "See All »", color = OwnerCyanNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        if (notifications.isEmpty()) {
            Text(if (isBn) "কোনো সাম্প্রতিক নোটিফিকেশন নেই" else "No recent notifications", color = OwnerTextMuted, fontSize = 12.sp)
        } else {
            notifications.take(3).forEach { notif ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = OwnerGoldCrown, modifier = Modifier.size(14.dp))
                    Text(
                        text = notif.title,
                        color = OwnerTextPrimary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatRelativeTimeOwner(notif.createdAt, isBn),
                        color = OwnerTextMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}
