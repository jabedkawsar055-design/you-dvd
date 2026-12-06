package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.VideoEntity
import com.example.model.ChannelVerificationStatus
import com.example.model.MonetizationStatus
import com.example.model.PublishStatus
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatDuration
import com.example.ui.theme.*

@Composable
fun ChannelHeroBannerCard(
    channel: ChannelEntity,
    isOwner: Boolean,
    onEditBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .height(132.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1F1638),
                        Color(0xFF39236E),
                        Color(0xFF5A25A8)
                    )
                )
            )
            .testTag("channel_hero_banner_card")
    ) {
        if (channel.bannerUri.isNotBlank()) {
            AsyncImage(
                model = channel.bannerUri,
                contentDescription = stringResource(id = R.string.cd_channel_banner),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val safeScale = channel.bannerScale.coerceIn(1f, 3f)
                        scaleX = safeScale
                        scaleY = safeScale
                        translationX = channel.bannerOffsetX.coerceIn(-1f, 1f) * size.width * 0.35f
                        translationY = channel.bannerOffsetY.coerceIn(-1f, 1f) * size.height * 0.35f
                    }
                    .testTag("channel_custom_banner_image"),
                contentScale = ContentScale.Crop
            )
        }
        if (isOwner) {
            IconButton(
                onClick = onEditBanner,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.62f), CircleShape)
                    .testTag("edit_channel_banner_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.PhotoCamera,
                    contentDescription = "ব্যানার পরিবর্তন করুন",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
fun ChannelStatsLavenderRow(
    subscriberCount: Int,
    videosCount: Int,
    totalViews: Long,
    isOwner: Boolean,
    estimatedEarningsBdt: Double,
    categoryLabel: String,
    isBn: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF1A1430) else Color(0xFFF3EBFF)
    val cardBorder = if (isDark) BrandVibrantPurple.copy(alpha = 0.38f) else Color(0xFFE1CFFF)
    val valueColor = if (isDark) Color(0xFFF5F3FF) else Color(0xFF1F0A42)
    val labelColor = if (isDark) Color(0xFFC4B5FD) else Color(0xFF5B3F8C)
    val iconTint = if (isDark) Color(0xFFC084FC) else BrandVibrantPurple

    val items = listOf(
        Triple(
            Icons.Filled.Groups,
            formatCompactCount(subscriberCount.toLong()),
            if (isBn) "সাবস্ক্রাইবার" else "Subscribers"
        ) to "channel_stat_subscribers",
        Triple(
            Icons.Filled.VideoLibrary,
            videosCount.toString(),
            if (isBn) "ভিডিও" else "Videos"
        ) to "channel_stat_videos",
        Triple(
            Icons.Filled.Visibility,
            formatCompactCount(totalViews),
            if (isBn) "মোট ভিউ" else "Total Views"
        ) to "channel_stat_views",
        if (isOwner) {
            Triple(
                Icons.Filled.MonetizationOn,
                "৳${formatCompactCount(estimatedEarningsBdt.toLong())}",
                if (isBn) "সম্ভাব্য আয়" else "Est. Earnings"
            ) to "channel_stat_earnings"
        } else {
            Triple(
                Icons.Filled.Category,
                categoryLabel.ifBlank { "Creator" },
                if (isBn) "ক্যাটাগরি" else "Category"
            ) to "channel_stat_category"
        }
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("channel_stats_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (triple, tag) ->
            val (icon, valText, label) = triple
            Surface(
                color = cardBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.9.dp, cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .testTag(tag)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = valText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = valueColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun ChannelYourVideosPreviewSection(
    videos: List<VideoEntity>,
    isOwner: Boolean,
    isBn: Boolean,
    onViewAllClick: () -> Unit,
    onWatchVideo: (String) -> Unit,
    onEditVideo: (VideoEntity) -> Unit,
    onDeleteVideo: (String) -> Unit,
    onPublishNow: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = BrandVibrantPurple,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (isBn) "আপনার ভিডিওসমূহ" else "Your Videos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = onViewAllClick,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, BrandVibrantPurple.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .testTag("channel_your_videos_view_all_btn")
            ) {
                Text(
                    text = if (isBn) "সব দেখুন" else "View all",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = BrandVibrantPurple
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = BrandVibrantPurple,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(videos.take(10), key = { "your_vid_${it.id}" }) { video ->
                var menuOpen by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .width(154.dp)
                        .clickable { onWatchVideo(video.id) }
                        .testTag("channel_your_video_card_${video.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF1A0938), Color(0xFF4B129E), Color(0xFF111428))
                                )
                            )
                    ) {
                        if (video.thumbnailUri.isNotBlank()) {
                            AsyncImage(
                                model = video.thumbnailUri,
                                contentDescription = video.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.PlayCircleFilled,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.align(Alignment.Center).size(28.dp)
                            )
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = formatDuration(video.durationSeconds),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.title,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatCompactCount(video.views)} views",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isOwner) {
                            Box {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = "Manage Video",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (isBn) "এডিট" else "Edit") },
                                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            onEditVideo(video)
                                        }
                                    )
                                    if (video.publishStatus != PublishStatus.PUBLISHED) {
                                        DropdownMenuItem(
                                            text = { Text(if (isBn) "পাবলিশ করুন" else "Publish Now") },
                                            leadingIcon = { Icon(Icons.Filled.Publish, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                onPublishNow(video.id)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(if (isBn) "মুছুন" else "Delete") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onDeleteVideo(video.id)
                                        }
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
fun ChannelOwnerBottomQuickStrip(
    channel: ChannelEntity,
    isBn: Boolean,
    onOpenAnalytics: () -> Unit,
    onOpenMonetization: () -> Unit,
    onOpenVerification: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val stripBg = if (isDark) Color(0xFF1A1430) else Color(0xFFF3EBFF)
    val stripBorder = if (isDark) BrandVibrantPurple.copy(alpha = 0.35f) else Color(0xFFE0CCFF)
    val iconColor = if (isDark) Color(0xFFC084FC) else BrandVibrantPurple
    val labelColor = if (isDark) Color(0xFFF5F3FF) else Color(0xFF28104E)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFFD9C2FF)

    val isMonetized = channel.monetizationStatus == MonetizationStatus.APPROVED
    val isVerified = channel.isVerified || channel.verificationStatus == ChannelVerificationStatus.VERIFIED

    Surface(
        color = stripBg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, stripBorder),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("channel_owner_quick_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OwnerQuickStripItem(
                icon = Icons.Filled.Assessment,
                label = if (isBn) "অ্যানালিটিক্স" else "Channel\nAnalytics",
                showCheckBadge = false,
                iconTint = iconColor,
                labelColor = labelColor,
                testTag = "channel_quick_analytics_btn",
                onClick = onOpenAnalytics,
                modifier = Modifier.weight(1f)
            )
            VerticalDivider(modifier = Modifier.height(38.dp), color = dividerColor)
            OwnerQuickStripItem(
                icon = Icons.Filled.Campaign,
                label = if (isBn) "মনিটাইজেশন" else "Monetization\nStatus",
                showCheckBadge = isMonetized,
                iconTint = iconColor,
                labelColor = labelColor,
                testTag = "channel_quick_monetization_btn",
                onClick = onOpenMonetization,
                modifier = Modifier.weight(1f)
            )
            VerticalDivider(modifier = Modifier.height(38.dp), color = dividerColor)
            OwnerQuickStripItem(
                icon = Icons.Filled.VerifiedUser,
                label = if (isBn) "ভেরিফিকেশন" else "Channel\nVerification",
                showCheckBadge = isVerified,
                iconTint = iconColor,
                labelColor = labelColor,
                testTag = "channel_quick_verification_btn",
                onClick = onOpenVerification,
                modifier = Modifier.weight(1f)
            )
            VerticalDivider(modifier = Modifier.height(38.dp), color = dividerColor)
            OwnerQuickStripItem(
                icon = Icons.Filled.Settings,
                label = if (isBn) "সেটিংস" else "Channel\nSettings",
                showCheckBadge = false,
                iconTint = iconColor,
                labelColor = labelColor,
                testTag = "channel_quick_settings_btn",
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun OwnerQuickStripItem(
    icon: ImageVector,
    label: String,
    showCheckBadge: Boolean,
    iconTint: Color,
    labelColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label.replace("\n", " "),
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
            if (showCheckBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF16A34A))
                        .border(1.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(9.dp)
                    )
                }
            }
        }
        Text(
            text = label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
