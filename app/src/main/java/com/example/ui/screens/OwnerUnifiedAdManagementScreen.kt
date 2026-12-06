package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import com.example.localization.AdManagementLocalization
import com.example.localization.AdMgmtStrings
import com.example.model.AppLanguage
import com.example.model.OwnerAnalyticsRange
import com.example.model.OwnerIntelligenceSnapshot
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

enum class AdMgmtSubPage {
    MENU,
    DASHBOARD,
    PLACEMENT,
    PUBLISHER,
    CAMPAIGN,
    REPORTS
}

private data class AdMgmtMenuCardSpec(
    val page: AdMgmtSubPage,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val brush: Brush,
    val testTag: String
)

@Composable
fun OwnerAdManagementMenuView(
    isBn: Boolean,
    onToggleLanguage: () -> Unit,
    onOpenPage: (AdMgmtSubPage) -> Unit
) {
    val s = remember(isBn) { AdManagementLocalization.get(isBn) }
    val cards = remember(s) {
        listOf(
            AdMgmtMenuCardSpec(
                page = AdMgmtSubPage.DASHBOARD,
                title = s.pageDashboardTitle,
                subtitle = s.pageDashboardSub,
                icon = Icons.Filled.BarChart,
                brush = Brush.horizontalGradient(listOf(Color(0xFF1D4ED8), Color(0xFF38BDF8))),
                testTag = "ad_mgmt_menu_card_dashboard"
            ),
            AdMgmtMenuCardSpec(
                page = AdMgmtSubPage.PLACEMENT,
                title = s.pagePlacementTitle,
                subtitle = s.pagePlacementSub,
                icon = Icons.Filled.LocationOn,
                brush = Brush.horizontalGradient(listOf(Color(0xFF047857), Color(0xFF22C55E))),
                testTag = "ad_mgmt_menu_card_placement"
            ),
            AdMgmtMenuCardSpec(
                page = AdMgmtSubPage.PUBLISHER,
                title = s.pagePublisherTitle,
                subtitle = s.pagePublisherSub,
                icon = Icons.Filled.Groups,
                brush = Brush.horizontalGradient(listOf(Color(0xFF6D28D9), Color(0xFFEC4899))),
                testTag = "ad_mgmt_menu_card_publisher"
            ),
            AdMgmtMenuCardSpec(
                page = AdMgmtSubPage.CAMPAIGN,
                title = s.pageCampaignTitle,
                subtitle = s.pageCampaignSub,
                icon = Icons.Filled.Campaign,
                brush = Brush.horizontalGradient(listOf(Color(0xFFEA580C), Color(0xFFF59E0B))),
                testTag = "ad_mgmt_menu_card_campaign"
            ),
            AdMgmtMenuCardSpec(
                page = AdMgmtSubPage.REPORTS,
                title = s.pageReportsTitle,
                subtitle = s.pageReportsSub,
                icon = Icons.Filled.Assessment,
                brush = Brush.horizontalGradient(listOf(Color(0xFF15803D), Color(0xFF14B8A6))),
                testTag = "ad_mgmt_menu_card_reports"
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OwnerNavyBg)
            .padding(16.dp)
            .testTag("owner_ad_mgmt_menu_page"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                border = BorderStroke(1.2.dp, OwnerCyanNeon.copy(alpha = 0.45f)),
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.ownerPanelTitle,
                            color = OwnerTextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        FilledTonalButton(
                            onClick = onToggleLanguage,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFF152652),
                                contentColor = OwnerCyanNeon
                            ),
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp).testTag("ad_mgmt_menu_lang_btn")
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.languagePillLabel, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(OwnerCyanNeon.copy(alpha = 0.35f), OwnerPurpleNeon.copy(alpha = 0.15f))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = s.menuHeaderTitle,
                            tint = OwnerCyanNeon,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Text(
                        text = s.menuHeaderTitle,
                        color = OwnerTextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = s.menuHeaderSubtitle,
                        color = OwnerCyanNeon,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        items(cards.size) { index ->
            val card = cards[index]
            Box(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(card.brush)
                    .clickable { onOpenPage(card.page) }
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .testTag(card.testTag)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(card.icon, contentDescription = card.title, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = card.title,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = card.subtitle,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun OwnerUnifiedAdManagementFullScreenHost(
    page: AdMgmtSubPage,
    vm: TuboxViewModel,
    platformConfig: PlatformConfigEntity,
    adConfig: AdPlatformConfigEntity,
    adTypeConfigs: List<AdTypeConfigEntity>,
    publishers: List<AdPublisherEntity>,
    campaigns: List<AdCampaignEntity>,
    packages: List<AdPackageEntity>,
    metrics: List<AdDailyMetricEntity>,
    channels: List<ChannelEntity>,
    videos: List<VideoEntity>,
    paymentLogs: List<AdPaymentGatewayLogEntity>,
    snapshot: OwnerIntelligenceSnapshot,
    isBn: Boolean,
    onNavigatePage: (AdMgmtSubPage) -> Unit,
    onBackToMenu: () -> Unit
) {
    val s = remember(isBn) { AdManagementLocalization.get(isBn) }
    BackHandler { onBackToMenu() }

    val pageTitle = when (page) {
        AdMgmtSubPage.DASHBOARD -> s.pageDashboardTitle
        AdMgmtSubPage.PLACEMENT -> s.pagePlacementTitle
        AdMgmtSubPage.PUBLISHER -> s.pagePublisherTitle
        AdMgmtSubPage.CAMPAIGN -> s.pageCampaignTitle
        AdMgmtSubPage.REPORTS -> s.pageReportsTitle
        AdMgmtSubPage.MENU -> s.menuHeaderTitle
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ad_mgmt_fullscreen_scaffold"),
        containerColor = OwnerNavyBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Surface(
                color = OwnerNavyTopBar,
                shadowElevation = 4.dp,
                border = BorderStroke(0.8.dp, OwnerBorderBlue)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBackToMenu,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ad_mgmt_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = s.backCd,
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pageTitle,
                            color = OwnerTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("ad_mgmt_fullscreen_title")
                        )
                        Text(
                            text = s.menuHeaderTitle,
                            color = OwnerCyanNeon,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            vm.setLanguage(if (isBn) AppLanguage.ENGLISH else AppLanguage.BENGALI)
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFF152652),
                            contentColor = OwnerCyanNeon
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("ad_mgmt_lang_toggle_btn")
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.languagePillLabel, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(OwnerNavyBg),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxSize()) {
                when (page) {
                    AdMgmtSubPage.DASHBOARD -> OwnerAdDashboardFullPage(
                        vm = vm,
                        s = s,
                        platformConfig = platformConfig,
                        adConfig = adConfig,
                        adTypeConfigs = adTypeConfigs,
                        campaigns = campaigns,
                        packages = packages,
                        metrics = metrics,
                        snapshot = snapshot,
                        onOpenReportsPage = { onNavigatePage(AdMgmtSubPage.REPORTS) }
                    )
                    AdMgmtSubPage.PLACEMENT -> OwnerAdPlacementFullPage(
                        vm = vm,
                        s = s,
                        adConfig = adConfig
                    )
                    AdMgmtSubPage.PUBLISHER -> OwnerAdPublisherFullPage(
                        vm = vm,
                        s = s,
                        publishers = publishers,
                        campaigns = campaigns,
                        adConfig = adConfig,
                        channels = channels,
                        paymentLogs = paymentLogs
                    )
                    AdMgmtSubPage.CAMPAIGN -> OwnerAdCampaignFullPage(
                        vm = vm,
                        s = s,
                        campaigns = campaigns,
                        adConfig = adConfig,
                        channels = channels,
                        videos = videos
                    )
                    AdMgmtSubPage.REPORTS -> OwnerAdReportsFullPage(
                        vm = vm,
                        s = s,
                        campaigns = campaigns,
                        packages = packages,
                        metrics = metrics,
                        snapshot = snapshot
                    )
                    AdMgmtSubPage.MENU -> Unit
                }
            }
        }
    }
}
