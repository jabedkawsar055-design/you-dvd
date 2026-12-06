package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.OwnerSettingRegistry
import com.example.data.local.*
import com.example.model.AiApiKeyStatus
import com.example.model.OwnerIntelligenceSnapshot
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun OwnerRevenueAndEarningsSection(
    vm: TuboxViewModel,
    snapshot: OwnerIntelligenceSnapshot,
    isBn: Boolean
) {
    var tab by remember { mutableIntStateOf(0) } // 0=Ad Revenue, 1=Creator Payouts & BD Payment Settings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_revenue_earnings_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text(if (isBn) "বিজ্ঞাপন আয় ও কোম্পানি রিপোর্ট" else "Ad Revenue Breakdown") },
                    modifier = Modifier.testTag("revenue_tab_ads")
                )
            }
            item {
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text(if (isBn) "ক্রিয়েটর পেমেন্ট ও উত্তোলন" else "Creator Payouts & MFS") },
                    modifier = Modifier.testTag("revenue_tab_creator_pay")
                )
            }
            item {
                FilterChip(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    label = { Text(if (isBn) "মনিটাইজেশন সেটিংস" else "Monetization Rules") },
                    modifier = Modifier.testTag("revenue_tab_monetization_rules")
                )
            }
        }

        if (tab == 0) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        DarkMetricTile(if (isBn) "মোট আয়" else "Total Revenue", "৳${"%,.0f".format(snapshot.totalAdRevenueBdt)}", OwnerGreenActive, Modifier.weight(1f))
                        DarkMetricTile(if (isBn) "দৈনিক আয়" else "Daily", "৳${"%,.0f".format(snapshot.dailyAdRevenueBdt)}", OwnerCyanNeon, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        DarkMetricTile(if (isBn) "সাপ্তাহিক আয়" else "Weekly", "৳${"%,.0f".format(snapshot.weeklyAdRevenueBdt)}", OwnerGoldCrown, Modifier.weight(1f))
                        DarkMetricTile(if (isBn) "মাসিক আয়" else "Monthly", "৳${"%,.0f".format(snapshot.monthlyAdRevenueBdt)}", OwnerPurpleNeon, Modifier.weight(1f))
                    }
                }
                item {
                    OwnerGlowCard {
                        Text(
                            text = if (isBn) "কোম্পানি ভিত্তিক বিজ্ঞাপন আয় (${snapshot.companyRevenues.size})" else "Company-Wise Revenue (${snapshot.companyRevenues.size})",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        if (snapshot.companyRevenues.isEmpty()) {
                            Text(if (isBn) "এখনো কোনো বিজ্ঞাপনদাতা আয় রেকর্ড হয়নি।" else "No advertiser revenue yet.", color = OwnerTextMuted, fontSize = 12.sp)
                        }
                    }
                }
                items(snapshot.companyRevenues, key = { it.companyName }) { row ->
                    OwnerGlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.companyName, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    text = "${row.campaignsCount} ads • ${formatCompactOwner(row.impressions)} imp • Complete ${"%.1f".format(row.completionRatePercent)}% • Skip ${"%.1f".format(row.skipRatePercent)}%",
                                    color = OwnerTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("৳${"%,.0f".format(row.verifiedRevenueBdt)}", color = OwnerGreenActive, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                if (row.pendingRevenueBdt > 0.0) {
                                    Text("Pending ৳${"%,.0f".format(row.pendingRevenueBdt)}", color = OwnerGoldCrown, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        } else if (tab == 1) {
            OwnerBangladeshPaymentSettingsContent(vm = vm)
        } else {
            OwnerMonetizationControlScreen(vm = vm, isBn = isBn)
        }
    }
}

@Composable
fun OwnerAiIntegratedSection(
    vm: TuboxViewModel,
    isBn: Boolean,
    aiConfig: AiManagementConfigEntity,
    aiPermissions: List<AiSettingPermissionEntity>,
    aiFindings: List<AiModerationFindingEntity>,
    aiActionLogs: List<AiActionLogEntity>,
    keyStatus: AiApiKeyStatus,
    platformConfig: PlatformConfigEntity
) {
    var subTab by remember { mutableIntStateOf(0) } // 0=15 Permission Matrix, 1=AI Chat Hub, 2=Scanners & Approvals, 3=Connection & All Settings
    val permMap = remember(aiPermissions) { aiPermissions.associateBy { it.settingKey } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_ai_integrated_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    label = { Text(if (isBn) "১৫টি AI অনুমতি (✓ / ✕)" else "AI Permissions (15)") },
                    modifier = Modifier.testTag("ai_integrated_tab_matrix")
                )
            }
            item {
                FilterChip(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    label = { Text(if (isBn) "AI নির্দেশনা ও চ্যাট" else "AI Assistant Chat") },
                    modifier = Modifier.testTag("ai_integrated_tab_chat")
                )
            }
            item {
                FilterChip(
                    selected = subTab == 2,
                    onClick = { subTab = 2 },
                    label = { Text(if (isBn) "স্ক্যানার ও অনুমোদন (${aiActionLogs.count { it.status == "PENDING_OWNER_APPROVAL" }})" else "Scanners & Approvals") },
                    modifier = Modifier.testTag("ai_integrated_tab_moderation")
                )
            }
            item {
                FilterChip(
                    selected = subTab == 3,
                    onClick = { subTab = 3 },
                    label = { Text(if (isBn) "API ও সেটিংস কন্ট্রোল" else "API & All Perms") },
                    modifier = Modifier.testTag("ai_integrated_tab_api")
                )
            }
        }

        when (subTab) {
            0 -> {
                val adPerms = remember { OwnerSettingRegistry.ownerAiDashboardPermissions.filter { it.category == "AI_ADS" } }
                val audiencePerms = remember { OwnerSettingRegistry.ownerAiDashboardPermissions.filter { it.category == "AI_AUDIENCE" } }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        OwnerGlowCard {
                            DarkSwitchRow(
                                label = if (isBn) "AI সহকারী সিস্টেম চালু/বন্ধ" else "AI Assistant Master Active",
                                checked = aiConfig.aiAssistantActive,
                                tag = "ai_matrix_master_switch"
                            ) { active ->
                                vm.ownerUpdateAiConfig(aiConfig.copy(aiAssistantActive = active))
                            }
                        }
                    }
                    item {
                        OwnerGlowCard {
                            Text(if (isBn) "বিজ্ঞাপন AI অনুমতি (৭টি)" else "Advertising AI Permissions (7)", color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            adPerms.forEach { seed ->
                                val live = permMap[seed.settingKey] ?: seed
                                AiPermissionMatrixRow(live, isBn, vm)
                            }
                        }
                    }
                    item {
                        OwnerGlowCard {
                            Text(if (isBn) "দর্শক ও বিশ্লেষণ AI অনুমতি (৮টি)" else "Audience & Promotion AI Permissions (8)", color = OwnerPurpleNeon, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            audiencePerms.forEach { seed ->
                                val live = permMap[seed.settingKey] ?: seed
                                AiPermissionMatrixRow(live, isBn, vm)
                            }
                        }
                    }
                }
            }
            1 -> OwnerAiAssistantHub(vm = vm, isBn = isBn)
            2 -> OwnerAiModerationAndApprovalsSection(vm = vm, isBn = isBn, findings = aiFindings, actionLogs = aiActionLogs)
            else -> OwnerAiConnectionAndPermissionsSection(
                vm = vm,
                isBn = isBn,
                aiConfig = aiConfig,
                keyStatus = keyStatus,
                platformConfig = platformConfig,
                permissions = aiPermissions
            )
        }
    }
}

@Composable
private fun AiPermissionMatrixRow(
    perm: AiSettingPermissionEntity,
    isBn: Boolean,
    vm: TuboxViewModel
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(OwnerNavyCardInner)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(if (isBn) perm.titleBn else perm.titleEn, color = OwnerTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(if (isBn) perm.descriptionBn else perm.descriptionEn, color = OwnerTextMuted, fontSize = 11.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OwnerAiTickBadge(
                allowed = perm.aiAllowedToControl,
                tag = "matrix_ai_badge_${perm.settingKey}",
                onClick = {
                    vm.ownerUpdateSettingPermission(
                        settingKey = perm.settingKey,
                        aiAllowed = !perm.aiAllowedToControl,
                        requiresApproval = perm.requiresOwnerApproval
                    )
                }
            )
        }
    }
}

@Composable
fun OwnerAdReportEnhancedSection(
    vm: TuboxViewModel,
    snapshot: OwnerIntelligenceSnapshot,
    campaigns: List<AdCampaignEntity>,
    packages: List<AdPackageEntity>,
    metrics: List<AdDailyMetricEntity>,
    isBn: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_ad_report_enhanced_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DarkMetricTile(if (isBn) "বিজ্ঞাপন সমাপ্তি হার" else "Completion Rate", "${"%.1f".format(snapshot.adCompletionRatePercent)}%", OwnerGreenActive, Modifier.weight(1f))
            DarkMetricTile(if (isBn) "স্কিপ হার (Skip %)" else "Skip Rate", "${"%.1f".format(snapshot.adSkipRatePercent)}%", OwnerRedOff, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DarkMetricTile(if (isBn) "বৈধ বিজ্ঞাপন ভিউ" else "Valid Ad Views", formatCompactOwner(snapshot.validAdViews), OwnerCyanNeon, Modifier.weight(1f))
            DarkMetricTile("CTR %", "${"%.2f".format(snapshot.adCtrPercent)}%", OwnerGoldCrown, Modifier.weight(1f))
        }
        Box(modifier = Modifier.weight(1f)) {
            OwnerAdIncomeReportsSection(
                campaigns = campaigns,
                packages = packages,
                metrics = metrics,
                isBn = isBn,
                vm = vm
            )
        }
    }
}
