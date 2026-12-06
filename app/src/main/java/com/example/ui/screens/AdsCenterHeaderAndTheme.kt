package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.AdPromotionUiStrings

internal object AdsCenterPalette {
    val DeepCosmicPurple = Color(0xFF280673)
    val RoyalPurple = Color(0xFF5B1FD6)
    val VividPurple = Color(0xFF7C3AED)
    val BrightViolet = Color(0xFF6D28D9)
    val PageLavenderBg = Color(0xFFF6F1FF)
    val HeroLavender = Color(0xFFF3E8FF)
    val HeroPink = Color(0xFFFCE7F3)
    val CardWhite = Color(0xFFFFFFFF)
    val CardBorder = Color(0xFFE4D6FD)
    val SoftSurface = Color(0xFFF8F4FF)
    val PillBorder = Color(0xFFC4B5FD)
    val TextPrimary = Color(0xFF1F1142)
    val TextSecondary = Color(0xFF5B4D7C)
    val GoldStart = Color(0xFFFEF08A)
    val GoldEnd = Color(0xFFFACC15)
    val GoldBorder = Color(0xFFF59E0B)
    val Emerald = Color(0xFF16A34A)
    val SoftBlueTint = Color(0xFFE0ECFF)
}

internal val AdsPurpleGradient = Brush.horizontalGradient(
    colors = listOf(AdsCenterPalette.RoyalPurple, AdsCenterPalette.VividPurple)
)

internal val AdsDeepHeaderGradient = Brush.verticalGradient(
    colors = listOf(
        AdsCenterPalette.DeepCosmicPurple,
        AdsCenterPalette.RoyalPurple,
        AdsCenterPalette.VividPurple
    )
)

@Composable
internal fun AdsCenterCosmicHeaderAndTabs(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onBack: () -> Unit,
    adStrings: AdPromotionUiStrings,
    campaignCount: Int
) {
    val heroHeadline = when (selectedTab) {
        0 -> adStrings.heroBannerTitlePage1
        1 -> adStrings.heroBannerTitlePage2
        else -> adStrings.heroBannerTitlePage3
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        AdsCenterPalette.HeroLavender,
                        AdsCenterPalette.HeroPink,
                        AdsCenterPalette.PageLavenderBg
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top dark-cosmic purple wave header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AdsDeepHeaderGradient)
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        val stars = listOf(
                            Offset(w * 0.20f, h * 0.25f) to 2.dp.toPx(),
                            Offset(w * 0.45f, h * 0.16f) to 1.6.dp.toPx(),
                            Offset(w * 0.66f, h * 0.30f) to 2.2.dp.toPx(),
                            Offset(w * 0.85f, h * 0.18f) to 1.8.dp.toPx(),
                            Offset(w * 0.34f, h * 0.68f) to 1.5.dp.toPx()
                        )
                        stars.forEach { (pt, r) ->
                            drawCircle(Color.White.copy(alpha = 0.28f), radius = r, center = pt)
                        }
                        val wave = Path().apply {
                            moveTo(0f, h * 0.78f)
                            cubicTo(
                                w * 0.28f, h * 1.05f,
                                w * 0.65f, h * 0.62f,
                                w, h * 0.86f
                            )
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                        drawPath(wave, color = AdsCenterPalette.HeroLavender)
                    }
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Circular white-bordered Back Button (top-left)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                            .testTag("ads_center_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(AdsCenterPalette.VividPurple, AdsCenterPalette.DeepCosmicPurple)
                                    )
                                )
                                .border(2.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = adStrings.backCd,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = adStrings.headerShortTitle,
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("ads_center_header_title")
                        )
                        Text(
                            text = adStrings.headerBrandSubtitle,
                            color = Color(0xFFE9D5FF),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    AdsHeroBadgeGraphic(selectedTab = selectedTab)
                }
            }

            // Hero Headline & Pill area
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = heroHeadline,
                    color = AdsCenterPalette.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.testTag("ads_center_hero_headline")
                )
                if (selectedTab == 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(AdsCenterPalette.DeepCosmicPurple, AdsCenterPalette.RoyalPurple)
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = adStrings.heroBannerPillPage1,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 3-Tab Segmented Switcher
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, AdsCenterPalette.CardBorder),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AdsSegmentedTabItem(
                        selected = selectedTab == 0,
                        icon = Icons.Filled.Campaign,
                        label = adStrings.tabAdvertiseShort,
                        onClick = { onSelectTab(0) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ad_tab_0_advertise")
                    )
                    AdsSegmentedTabItem(
                        selected = selectedTab == 1,
                        icon = Icons.Filled.Groups,
                        label = adStrings.tabAdvertiserShort,
                        onClick = { onSelectTab(1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ad_tab_1_advertiser")
                    )
                    AdsSegmentedTabItem(
                        selected = selectedTab == 2,
                        icon = if (campaignCount > 0) Icons.Filled.Verified else Icons.Filled.CloudUpload,
                        label = adStrings.tabUploadPromoteShort,
                        onClick = { onSelectTab(2) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ad_tab_2_upload_promote")
                    )
                }
            }
        }
    }
}

@Composable
private fun AdsHeroBadgeGraphic(selectedTab: Int) {
    val icon = when (selectedTab) {
        0 -> Icons.Filled.Campaign
        1 -> Icons.Filled.AssignmentInd
        else -> Icons.Filled.MovieCreation
    }
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.25f), Color.White.copy(alpha = 0.08f))
                )
            )
            .border(1.5.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(30.dp)
        )
    }
}

@Composable
private fun AdsSegmentedTabItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(AdsPurpleGradient)
                } else {
                    Modifier
                        .background(Color.White)
                        .border(1.dp, AdsCenterPalette.CardBorder, shape)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else AdsCenterPalette.RoyalPurple,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                color = if (selected) Color.White else AdsCenterPalette.TextPrimary,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun AdsWhiteSectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AdsCenterPalette.CardWhite),
        border = BorderStroke(1.dp, AdsCenterPalette.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
internal fun AdsSectionBannerHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(AdsCenterPalette.DeepCosmicPurple, AdsCenterPalette.RoyalPurple, AdsCenterPalette.VividPurple)
                )
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AdsCenterPalette.RoyalPurple,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun AdsSectionCardTitleRow(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(AdsCenterPalette.RoyalPurple.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AdsCenterPalette.RoyalPurple,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = title,
            color = AdsCenterPalette.TextPrimary,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun AdsSelectablePillChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingBadge: String? = null
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(AdsPurpleGradient)
                } else {
                    Modifier
                        .background(Color.White)
                        .border(1.2.dp, AdsCenterPalette.PillBorder, shape)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!leadingBadge.isNullOrBlank()) {
                Text(text = leadingBadge, fontSize = 14.sp)
            }
            Text(
                text = label,
                color = if (selected) Color.White else AdsCenterPalette.TextPrimary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
internal fun AdsPurpleGradientCtaButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        shadowElevation = if (enabled) 6.dp else 0.dp,
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.7f)),
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (enabled) {
                        Brush.horizontalGradient(
                            listOf(
                                AdsCenterPalette.DeepCosmicPurple,
                                AdsCenterPalette.RoyalPurple,
                                AdsCenterPalette.VividPurple
                            )
                        )
                    } else {
                        Brush.horizontalGradient(listOf(Color(0xFFBDB3D6), Color(0xFFD6CEE9)))
                    }
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = text,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun AdsCenterBottomWaveFooter() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(26.dp)
            .drawBehind {
                val w = size.width
                val h = size.height
                val path = Path().apply {
                    moveTo(0f, h * 0.45f)
                    cubicTo(w * 0.30f, 0f, w * 0.70f, h * 0.90f, w, h * 0.25f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        listOf(AdsCenterPalette.DeepCosmicPurple, AdsCenterPalette.RoyalPurple, AdsCenterPalette.VividPurple)
                    )
                )
            }
    )
}
