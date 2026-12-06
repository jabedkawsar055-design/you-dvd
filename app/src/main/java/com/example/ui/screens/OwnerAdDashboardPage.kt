package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import com.example.localization.AdMgmtStrings
import com.example.model.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun OwnerAdDashboardFullPage(
    vm: TuboxViewModel,
    s: AdMgmtStrings,
    platformConfig: PlatformConfigEntity,
    adConfig: AdPlatformConfigEntity,
    adTypeConfigs: List<AdTypeConfigEntity>,
    campaigns: List<AdCampaignEntity>,
    packages: List<AdPackageEntity>,
    metrics: List<AdDailyMetricEntity>,
    snapshot: OwnerIntelligenceSnapshot,
    onOpenReportsPage: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Overview, 1=Ad Types, 2=Rules & Pricing, 3=Packages, 4=Payment Gateways
    val summary = remember(campaigns, packages, metrics) {
        vm.repository.adEngine.buildOwnerAdRevenueSummary(campaigns, packages, metrics, AdReportPeriod.DAILY)
    }
    val typeMap = remember(adTypeConfigs) { adTypeConfigs.associateBy { it.code.uppercase() } }
    val enabledCsv = remember(adConfig.enabledAdTypesCsv) {
        vm.repository.adEngine.parseEnabledAdTypeCodes(adConfig)
    }

    val chartPoints = remember(summary.periodBreakdown, snapshot.timeSeries) {
        val fromAds = summary.periodBreakdown.take(15).reversed().map { row ->
            ViewTimeSeriesPoint(
                label = row.periodLabel.takeLast(5),
                views = row.impressions,
                watchSeconds = row.displayedSeconds
            )
        }
        if (fromAds.isNotEmpty()) fromAds else snapshot.timeSeries.takeLast(12)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("ad_mgmt_page_dashboard"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text(s.tabOverview) },
                    modifier = Modifier.testTag("ad_dash_tab_overview")
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text(s.tabAdTypes) },
                    modifier = Modifier.testTag("ad_dash_tab_types")
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    label = { Text(s.tabRulesPricing) },
                    modifier = Modifier.testTag("ad_dash_tab_rules")
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    label = { Text("${s.tabPackages} (${packages.size})") },
                    modifier = Modifier.testTag("ad_dash_tab_packages")
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    label = { Text(s.tabGateways) },
                    modifier = Modifier.testTag("ad_dash_tab_gateways")
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        OwnerGlowCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(s.masterAdsTitle, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(s.masterAdsSub, color = OwnerTextMuted, fontSize = 11.sp)
                                }
                                OwnerPillSwitch(
                                    checked = platformConfig.adsEnabled,
                                    onCheckedChange = { vm.ownerUpdateMasterFeatureFlags(platformConfig.copy(adsEnabled = it)) },
                                    tag = "ad_dash_master_switch"
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = s.overallSummary,
                            color = OwnerTextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    item {
                        val ctrPct = if (summary.totalImpressions > 0L) (summary.totalClicks * 100.0 / summary.totalImpressions.toDouble()) else 0.0
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AdDashKpiBox(
                                    title = s.totalImpressions,
                                    value = formatCompactOwner(summary.totalImpressions),
                                    sub = "${s.runningAndTotalAds}: ${summary.runningCampaigns}/${summary.totalCampaigns}",
                                    icon = Icons.Filled.Visibility,
                                    brush = Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF2563EB))),
                                    modifier = Modifier.weight(1f)
                                )
                                AdDashKpiBox(
                                    title = s.totalClicks,
                                    value = formatCompactOwner(summary.totalClicks),
                                    sub = "${s.ctrLabel}: ${"%.1f".format(ctrPct)}%",
                                    icon = Icons.Filled.AdsClick,
                                    brush = Brush.linearGradient(listOf(Color(0xFF0F766E), Color(0xFF14B8A6))),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AdDashKpiBox(
                                    title = s.totalRevenue,
                                    value = "৳${"%.0f".format(summary.verifiedRevenueBdt)}",
                                    sub = "${s.pendingRevLabel}: ৳${"%.0f".format(summary.pendingRevenueBdt)}",
                                    icon = Icons.Filled.AccountBalanceWallet,
                                    brush = Brush.linearGradient(listOf(Color(0xFF6D28D9), Color(0xFFA855F7))),
                                    modifier = Modifier.weight(1f)
                                )
                                AdDashKpiBox(
                                    title = s.totalSpend,
                                    value = "৳${"%.0f".format(summary.totalSpendBdt)}",
                                    sub = "${s.completionsLabel}: ${formatCompactOwner(summary.totalCompletedViews)}",
                                    icon = Icons.Filled.TrackChanges,
                                    brush = Brush.linearGradient(listOf(Color(0xFF15803D), Color(0xFF22C55E))),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item {
                        OwnerGlowCard {
                            Text(
                                text = s.last30DaysReport,
                                color = OwnerTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            OwnerBezierLineChart(points = chartPoints)
                            Button(
                                onClick = onOpenReportsPage,
                                colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive, contentColor = Color.White),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("ad_dash_open_reports_btn")
                            ) {
                                Icon(Icons.Filled.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(s.viewDetailedReportBtn, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(StandardAdTypesCatalog.all13, key = { it.code }) { spec ->
                        val enabled = typeMap[spec.code]?.isEnabled ?: (spec.code in enabledCsv)
                        OwnerGlowCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (s.isBn) spec.nameBn else spec.nameEn,
                                        color = OwnerTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = "${spec.code} • ${spec.defaultDurationSec}s • ${if (spec.isSkippable) "Skip @ ${spec.skipAfterSeconds}s" else "Non-Skippable"}",
                                        color = OwnerTextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                OwnerPillSwitch(
                                    checked = enabled,
                                    onCheckedChange = { vm.ownerToggleAdTypeByCode(spec.code, it) },
                                    tag = "adtype_toggle_${spec.code}"
                                )
                            }
                        }
                    }
                }

                2 -> OwnerAdPricingAndTargetingSection(
                    adConfig = adConfig,
                    adTypes = adTypeConfigs,
                    isBn = s.isBn,
                    vm = vm
                )

                3 -> OwnerAdPackagesManagerSection(
                    packages = packages,
                    adTypes = adTypeConfigs,
                    isBn = s.isBn,
                    vm = vm
                )

                4 -> OwnerAdPaymentGatewaysSection(
                    adConfig = adConfig,
                    isBn = s.isBn,
                    vm = vm
                )
            }
        }
    }
}

@Composable
private fun AdDashKpiBox(
    title: String,
    value: String,
    sub: String,
    icon: ImageVector,
    brush: Brush,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(brush)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text(
                    text = title,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = sub,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
