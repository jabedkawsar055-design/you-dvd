package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.AdPlatformConfigEntity
import com.example.model.*
import com.example.ui.components.ChannelAvatar
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun OwnerAudienceAnalyticsSection(
    vm: TuboxViewModel,
    snapshot: OwnerIntelligenceSnapshot,
    selectedRange: OwnerAnalyticsRange,
    isBn: Boolean
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_audience_analytics_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DarkMetricTile(
                    title = if (isBn) "মোট ভিডিও ভিউ" else "Total Views",
                    value = formatCompactOwner(snapshot.totalVideoViews),
                    accent = OwnerCyanNeon,
                    modifier = Modifier.weight(1f)
                )
                DarkMetricTile(
                    title = if (isBn) "সক্রিয় দর্শক" else "Active Viewers",
                    value = "${snapshot.activeViewersCount}",
                    accent = OwnerGreenActive,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DarkMetricTile(
                    title = if (isBn) "গড় দেখার সময়" else "Avg Watch Time",
                    value = "${snapshot.avgWatchTimeSeconds}s",
                    accent = OwnerGoldCrown,
                    modifier = Modifier.weight(1f)
                )
                DarkMetricTile(
                    title = if (isBn) "গড় ধরে রাখার হার" else "Avg Retention",
                    value = "${"%.1f".format(snapshot.avgRetentionPercent)}%",
                    accent = OwnerPurpleNeon,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            OwnerGlowCard {
                Text(
                    text = if (isBn) "সময়সীমা অনুযায়ী দর্শক প্রবণতা" else "Audience Views Trend",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OwnerAnalyticsRange.entries, key = { it.code }) { range ->
                        FilterChip(
                            selected = selectedRange == range,
                            onClick = { vm.setOwnerAnalyticsRange(range) },
                            label = { Text(if (isBn) range.labelBn else range.labelEn) },
                            modifier = Modifier.testTag("audience_range_${range.code}")
                        )
                    }
                }
                OwnerBezierLineChart(points = snapshot.timeSeries, modifier = Modifier.fillMaxWidth())
            }
        }
        item {
            OwnerGlowCard {
                Text(
                    text = if (isBn) "১১টি ক্যাটাগরিতে দর্শকদের পছন্দ" else "11-Category Viewer Interests",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OwnerCategoryDonutChart(slices = snapshot.categoryInterests)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        snapshot.categoryInterests.forEach { slice ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(slice.colorHex)))
                                    Text(
                                        text = if (isBn) slice.categoryNameBn else slice.categoryName,
                                        color = OwnerTextPrimary,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = "${formatCompactOwner(slice.views)} (${"%.0f".format(slice.percentage)}%)",
                                    color = OwnerTextMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
        item { AudienceLeaderboardCard(if (isBn) "ট্রেন্ডিং ভিডিও" else "Trending Videos", snapshot.trendingVideos, OwnerRedOff) }
        item { AudienceLeaderboardCard(if (isBn) "সবচেয়ে বেশি লাইকড ভিডিও" else "Most Liked Videos", snapshot.mostLikedVideos, OwnerCyanNeon) }
        item { AudienceLeaderboardCard(if (isBn) "সবচেয়ে বেশি শেয়ার্ড ভিডিও" else "Most Shared Videos", snapshot.mostSharedVideos, OwnerGreenActive) }
    }
}

@Composable
private fun AudienceLeaderboardCard(
    title: String,
    videos: List<VideoAnalyticsRow>,
    accent: Color
) {
    OwnerGlowCard {
        Text(title, color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (videos.isEmpty()) {
            Text("কোনো ডেটা নেই", color = OwnerTextMuted, fontSize = 12.sp)
        } else {
            videos.take(5).forEachIndexed { idx, v ->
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(v.title, color = OwnerTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(v.channelName, color = OwnerTextMuted, fontSize = 10.sp)
                    }
                    Text(
                        text = "${formatCompactOwner(v.views)}v • ${v.likes}♥ • ${v.shares}↗",
                        color = OwnerCyanNeon,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun OwnerChannelAnalyticsSection(
    vm: TuboxViewModel,
    snapshot: OwnerIntelligenceSnapshot,
    isBn: Boolean
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_channel_analytics_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard {
                Text(
                    text = if (isBn) "চ্যানেল বিশ্লেষণ ও প্রচার নিয়ন্ত্রণ (${snapshot.popularChannels.size})" else "Channel Analytics (${snapshot.popularChannels.size})",
                    color = OwnerTextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isBn) "প্রতিটি চ্যানেলের সাবস্ক্রাইবার, ভিউ, ওয়াচ আওয়ার, আয় এবং ফিচার্ড/বন্ধ প্রচার এখান থেকে নিয়ন্ত্রণ করুন।" else "Subscribers, views, watch hours, earnings, and promotion override per channel.",
                    color = OwnerTextMuted,
                    fontSize = 11.sp
                )
            }
        }
        items(snapshot.popularChannels, key = { it.channelId }) { ch ->
            OwnerGlowCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChannelAvatar(name = ch.channelName, avatarUri = ch.avatarUri, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.channelName, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            text = "${ch.category} • ${formatCompactOwner(ch.subscribers)} subs • ${ch.videoCount} videos",
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "Views: ${formatCompactOwner(ch.totalViews)} (Recent ${formatCompactOwner(ch.recentViews)}) • ${"%.1f".format(ch.watchHours)}h • ৳${"%.0f".format(ch.earningsBdt)}",
                            color = OwnerCyanNeon,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (ch.isTrending) PromoBadgePill("Trending", OwnerRedOff)
                    if (ch.isFeatured) PromoBadgePill("Featured", OwnerGreenActive)
                    if (ch.isPromotionStopped) PromoBadgePill("Promo Stopped", OwnerGoldCrown)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = {
                            vm.ownerSetPromotionOverride(
                                targetType = "CHANNEL",
                                targetId = ch.channelId,
                                isFeatured = !ch.isFeatured,
                                isPromotionStopped = false,
                                promotionCategory = "CREATOR",
                                priorityBoost = 3
                            )
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("ch_feature_btn_${ch.channelId}")
                    ) {
                        Text(if (ch.isFeatured) (if (isBn) "ফিচার্ড সরান" else "Unfeature") else (if (isBn) "ফিচার প্রচার" else "Feature Promo"))
                    }
                    OutlinedButton(
                        onClick = {
                            vm.ownerSetPromotionOverride(
                                targetType = "CHANNEL",
                                targetId = ch.channelId,
                                isFeatured = false,
                                isPromotionStopped = !ch.isPromotionStopped,
                                promotionCategory = "CREATOR"
                            )
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("ch_stop_promo_btn_${ch.channelId}")
                    ) {
                        Text(
                            text = if (ch.isPromotionStopped) (if (isBn) "পুনরায় চালু" else "Resume") else (if (isBn) "প্রচার বন্ধ" else "Stop Promo"),
                            color = if (ch.isPromotionStopped) OwnerGreenActive else OwnerRedOff
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerVideoAnalyticsSection(
    vm: TuboxViewModel,
    snapshot: OwnerIntelligenceSnapshot,
    isBn: Boolean
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_video_analytics_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard {
                Text(
                    text = if (isBn) "ভিডিও বিশ্লেষণ (${snapshot.popularVideos.size})" else "Video Analytics (${snapshot.popularVideos.size})",
                    color = OwnerTextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isBn) "ভিউ, লাইক, শেয়ার, রিটেনশন % এবং স্মার্ট প্রচার ফিচার বা বন্ধ করুন।" else "Views, likes, shares, retention % and Owner promo overrides.",
                    color = OwnerTextMuted,
                    fontSize = 11.sp
                )
            }
        }
        items(snapshot.popularVideos, key = { it.videoId }) { v ->
            OwnerGlowCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (v.thumbnailUri.isNotBlank()) {
                        AsyncImage(
                            model = v.thumbnailUri,
                            contentDescription = v.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(width = 72.dp, height = 48.dp).clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(width = 72.dp, height = 48.dp).clip(RoundedCornerShape(8.dp)).background(OwnerNavyCardInner),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Movie, contentDescription = null, tint = OwnerCyanNeon)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(v.title, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${v.channelName} • ${v.category}", color = OwnerTextMuted, fontSize = 11.sp)
                        Text(
                            text = "Views ${formatCompactOwner(v.views)} • ♥${v.likes} • ↗${v.shares} • Retention ${"%.1f".format(v.retentionPercent)}%",
                            color = OwnerCyanNeon,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (v.isTrending) PromoBadgePill("Trending", OwnerRedOff)
                    if (v.isFeatured) PromoBadgePill("Featured", OwnerGreenActive)
                    if (v.isPromotionStopped) PromoBadgePill("Stopped", OwnerGoldCrown)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = {
                            vm.ownerSetPromotionOverride(
                                targetType = "VIDEO",
                                targetId = v.videoId,
                                isFeatured = !v.isFeatured,
                                isPromotionStopped = false,
                                promotionCategory = "SMART",
                                priorityBoost = 3
                            )
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("vid_feature_btn_${v.videoId}")
                    ) {
                        Text(if (v.isFeatured) (if (isBn) "ফিচার্ড সরান" else "Unfeature") else (if (isBn) "ফিচার প্রচার" else "Feature Promo"))
                    }
                    OutlinedButton(
                        onClick = {
                            vm.ownerSetPromotionOverride(
                                targetType = "VIDEO",
                                targetId = v.videoId,
                                isFeatured = false,
                                isPromotionStopped = !v.isPromotionStopped,
                                promotionCategory = "SMART"
                            )
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("vid_stop_promo_btn_${v.videoId}")
                    ) {
                        Text(
                            text = if (v.isPromotionStopped) (if (isBn) "পুনরায় চালু" else "Resume") else (if (isBn) "প্রচার বন্ধ" else "Stop Promo"),
                            color = if (v.isPromotionStopped) OwnerGreenActive else OwnerRedOff
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerSmartPromotionSection(
    vm: TuboxViewModel,
    snapshot: OwnerIntelligenceSnapshot,
    adConfig: AdPlatformConfigEntity,
    isBn: Boolean
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_smart_promotion_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard {
                Text(
                    text = if (isBn) "স্মার্ট ভিডিও প্রচার ইঞ্জিন (Smart Promotion)" else "Smart Video Promotion Engine",
                    color = OwnerTextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                DarkSwitchRow(
                    label = if (isBn) "স্মার্ট ভিডিও প্রচার সিস্টেম" else "Smart Promotion Enabled",
                    checked = adConfig.smartPromotionEnabled,
                    tag = "smart_promo_master_switch"
                ) {
                    vm.ownerUpdateAdPlatformConfig(adConfig.copy(smartPromotionEnabled = it))
                }
                DarkSwitchRow(
                    label = if (isBn) "উচ্চ মানসম্পন্ন ভিডিও প্রচার (Quality Boost)" else "Quality Video Promotion",
                    checked = adConfig.qualityVideoPromotionEnabled,
                    tag = "smart_promo_quality_switch"
                ) {
                    vm.ownerUpdateAdPlatformConfig(adConfig.copy(qualityVideoPromotionEnabled = it))
                }
            }
        }
        items(snapshot.smartPromotedVideos, key = { "smart_${it.videoId}" }) { v ->
            OwnerGlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(v.title, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        Text(
                            text = "${v.channelName} • Views ${formatCompactOwner(v.views)} • Retention ${"%.1f".format(v.retentionPercent)}%",
                            color = OwnerCyanNeon,
                            fontSize = 11.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = {
                            vm.ownerSetPromotionOverride("VIDEO", v.videoId, !v.isFeatured, false, "SMART", 4)
                        }) {
                            Text(if (v.isFeatured) "Featured" else "Boost")
                        }
                        OutlinedButton(onClick = {
                            vm.ownerSetPromotionOverride("VIDEO", v.videoId, false, !v.isPromotionStopped, "SMART")
                        }) {
                            Text(if (v.isPromotionStopped) "Resume" else "Stop", color = if (v.isPromotionStopped) OwnerGreenActive else OwnerRedOff)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerCreatorPromotionSection(
    vm: TuboxViewModel,
    snapshot: OwnerIntelligenceSnapshot,
    adConfig: AdPlatformConfigEntity,
    isBn: Boolean
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_creator_promotion_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard {
                Text(
                    text = if (isBn) "ক্রিয়েটর ও ছোট চ্যানেল প্রচার (Creator Promotion)" else "Creator Promotion Controls",
                    color = OwnerTextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                DarkSwitchRow(if (isBn) "নতুন ক্রিয়েটর প্রচার" else "New Creator Promotion", adConfig.newCreatorPromotionEnabled, "creator_promo_new_switch") {
                    vm.ownerUpdateAdPlatformConfig(adConfig.copy(newCreatorPromotionEnabled = it))
                }
                DarkSwitchRow(if (isBn) "ছোট চ্যানেল প্রচার" else "Small Channel Promotion", adConfig.smallChannelPromotionEnabled, "creator_promo_small_switch") {
                    vm.ownerUpdateAdPlatformConfig(adConfig.copy(smallChannelPromotionEnabled = it))
                }
                DarkSwitchRow(if (isBn) "ক্রমবর্ধমান চ্যানেল প্রচার" else "Growing Channel Promotion", adConfig.growingChannelPromotionEnabled, "creator_promo_growing_switch") {
                    vm.ownerUpdateAdPlatformConfig(adConfig.copy(growingChannelPromotionEnabled = it))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isBn) "নতুন ক্রিয়েটর সীমা: ${adConfig.newCreatorDaysThreshold} দিন" else "New Creator Window: ${adConfig.newCreatorDaysThreshold}d", color = OwnerCyanNeon, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = { vm.ownerUpdateAdPlatformConfig(adConfig.copy(newCreatorDaysThreshold = (adConfig.newCreatorDaysThreshold - 5).coerceAtLeast(7))) }) { Text("-5d") }
                        FilledTonalButton(onClick = { vm.ownerUpdateAdPlatformConfig(adConfig.copy(newCreatorDaysThreshold = (adConfig.newCreatorDaysThreshold + 5).coerceAtMost(90))) }) { Text("+5d") }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isBn) "ছোট চ্যানেল সীমা: ${adConfig.smallChannelMaxSubsThreshold} subs" else "Small Channel Max Subs: ${adConfig.smallChannelMaxSubsThreshold}", color = OwnerCyanNeon, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = { vm.ownerUpdateAdPlatformConfig(adConfig.copy(smallChannelMaxSubsThreshold = (adConfig.smallChannelMaxSubsThreshold - 100).coerceAtLeast(100))) }) { Text("-100") }
                        FilledTonalButton(onClick = { vm.ownerUpdateAdPlatformConfig(adConfig.copy(smallChannelMaxSubsThreshold = (adConfig.smallChannelMaxSubsThreshold + 100).coerceAtMost(50000))) }) { Text("+100") }
                    }
                }
            }
        }
        item { CreatorGroupCard(vm, if (isBn) "নতুন ক্রিয়েটর চ্যানেল (${snapshot.newCreatorChannels.size})" else "New Creators", snapshot.newCreatorChannels, "NEW_CREATOR") }
        item { CreatorGroupCard(vm, if (isBn) "ছোট চ্যানেল (${snapshot.smallChannels.size})" else "Small Channels", snapshot.smallChannels, "SMALL_CHANNEL") }
        item { CreatorGroupCard(vm, if (isBn) "ক্রমবর্ধমান চ্যানেল (${snapshot.growingChannels.size})" else "Growing Channels", snapshot.growingChannels, "GROWING_CHANNEL") }
    }
}

@Composable
private fun CreatorGroupCard(
    vm: TuboxViewModel,
    title: String,
    channels: List<ChannelAnalyticsRow>,
    promoCategory: String
) {
    OwnerGlowCard {
        Text(title, color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        if (channels.isEmpty()) {
            Text("এই মুহূর্তে কোনো চ্যানেল নেই", color = OwnerTextMuted, fontSize = 12.sp)
        } else {
            channels.take(10).forEach { ch ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(OwnerNavyCardInner)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChannelAvatar(name = ch.channelName, avatarUri = ch.avatarUri, size = 30.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.channelName, color = OwnerTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("${ch.subscribers} subs • ${formatCompactOwner(ch.totalViews)} views", color = OwnerTextMuted, fontSize = 10.sp)
                    }
                    TextButton(onClick = {
                        vm.ownerSetPromotionOverride("CHANNEL", ch.channelId, !ch.isFeatured, false, promoCategory, 3)
                    }) {
                        Text(if (ch.isFeatured) "Featured" else "Feature", color = OwnerGreenActive, fontSize = 11.sp)
                    }
                    TextButton(onClick = {
                        vm.ownerSetPromotionOverride("CHANNEL", ch.channelId, false, !ch.isPromotionStopped, promoCategory)
                    }) {
                        Text(if (ch.isPromotionStopped) "Resume" else "Stop", color = OwnerRedOff, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DarkMetricTile(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    OwnerGlowCard(modifier = modifier, borderColor = accent.copy(alpha = 0.55f)) {
        Text(title, color = OwnerTextMuted, fontSize = 11.sp, maxLines = 1)
        Text(value, color = accent, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
internal fun DarkSwitchRow(
    label: String,
    checked: Boolean,
    tag: String = "",
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = OwnerTextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
        OwnerPillSwitch(checked = checked, onCheckedChange = onCheckedChange, tag = tag)
    }
}

@Composable
private fun PromoBadgePill(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.2f), border = BorderStroke(1.dp, color), shape = RoundedCornerShape(6.dp)) {
        Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}
