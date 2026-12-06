package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.AdCampaignEntity
import com.example.data.local.ChannelEntity
import com.example.model.AdCampaignStatus
import com.example.model.AdEntityType
import com.example.model.AdInternationalPaymentMethod
import com.example.model.AdTypeOption
import com.example.model.AppLanguage
import com.example.ui.components.MetricStatCard
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerAdManagementHub(
    vm: TuboxViewModel,
    isBn: Boolean
) {
    val campaigns by vm.allAdCampaigns.collectAsStateWithLifecycle()
    val adConfig by vm.adPlatformConfig.collectAsStateWithLifecycle()
    val adPackages by vm.allAdPackages.collectAsStateWithLifecycle()
    val adTypeConfigs by vm.allAdTypeConfigs.collectAsStateWithLifecycle()
    val adMetrics by vm.allAdDailyMetrics.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val paymentLogs by vm.adPaymentLogs.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()

    var subTab by remember { mutableIntStateOf(0) } // 0=Approvals, 1=Numeric Rules & Types, 2=Packages, 3=Income & Reports, 4=Payment Gateways
    var statusFilter by remember { mutableStateOf<AdCampaignStatus?>(null) }
    var previewCampaign by remember { mutableStateOf<AdCampaignEntity?>(null) }
    var proofCampaign by remember { mutableStateOf<AdCampaignEntity?>(null) }
    var editTermsCampaign by remember { mutableStateOf<AdCampaignEntity?>(null) }

    val totalCount = campaigns.size
    val newSubmittedCount = campaigns.count { it.status == AdCampaignStatus.SUBMITTED }
    val paymentVerifyingCount = campaigns.count { it.status == AdCampaignStatus.PAYMENT_VERIFYING }
    val adReviewingCount = campaigns.count { it.status == AdCampaignStatus.AD_REVIEWING }
    val approvedCount = campaigns.count { it.status == AdCampaignStatus.APPROVED }
    val runningCount = campaigns.count { it.status == AdCampaignStatus.RUNNING && !it.isPausedByOwner }
    val pausedCount = campaigns.count { it.status == AdCampaignStatus.PAUSED || it.isPausedByOwner }
    val completedCount = campaigns.count { it.status == AdCampaignStatus.COMPLETED }
    val rejectedCount = campaigns.count { it.status == AdCampaignStatus.REJECTED }

    val filteredCampaigns = remember(campaigns, statusFilter) {
        if (statusFilter == null) campaigns else campaigns.filter { it.status == statusFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_ad_management_hub"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = TuboxCrimson, modifier = Modifier.size(28.dp))
                Column {
                    Text("YOU DVD Ads Control Center", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = if (isBn) "প্যাকেজ, বিজ্ঞাপনের ধরন, সংখ্যাসূচক নিয়ম, পেমেন্ট যাচাই ও আয় রিপোর্ট নিয়ন্ত্রণ" else "Owner master control for packages, rules, ad types, approvals & revenue CSV",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    label = { Text(if (isBn) "আবেদন ও অনুমোদন ($totalCount)" else "Approvals ($totalCount)") },
                    modifier = Modifier.testTag("ad_mgmt_tab_campaigns")
                )
            }
            item {
                FilterChip(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    label = { Text(if (isBn) "নিয়ম, ধরন ও মূল্য" else "Rules & Ad Types") },
                    modifier = Modifier.testTag("ad_mgmt_tab_pricing")
                )
            }
            item {
                FilterChip(
                    selected = subTab == 2,
                    onClick = { subTab = 2 },
                    label = { Text(if (isBn) "প্যাকেজ (${adPackages.size})" else "Packages (${adPackages.size})") },
                    modifier = Modifier.testTag("ad_mgmt_tab_packages")
                )
            }
            item {
                FilterChip(
                    selected = subTab == 3,
                    onClick = { subTab = 3 },
                    label = { Text(if (isBn) "আয় ও রিপোর্ট" else "Income & Reports") },
                    modifier = Modifier.testTag("ad_mgmt_tab_reports")
                )
            }
            item {
                FilterChip(
                    selected = subTab == 4,
                    onClick = { subTab = 4 },
                    label = { Text(if (isBn) "পেমেন্ট গেটওয়ে" else "Payment Gateways") },
                    modifier = Modifier.testTag("ad_mgmt_tab_payments")
                )
            }
        }

        when (subTab) {
            0 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                MetricStatCard(if (isBn) "মোট আবেদন" else "Total Ads", "$totalCount", icon = Icons.Filled.Campaign, modifier = Modifier.weight(1f))
                                MetricStatCard(if (isBn) "নতুন আবেদন" else "New", "$newSubmittedCount", icon = Icons.Filled.FiberNew, accentColor = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                MetricStatCard(if (isBn) "পেমেন্ট যাচাই" else "Pay Verify", "$paymentVerifyingCount", icon = Icons.Filled.Payments, accentColor = TuboxAmber, modifier = Modifier.weight(1f))
                                MetricStatCard(if (isBn) "পর্যালোচনা" else "Reviewing", "$adReviewingCount", icon = Icons.Filled.RateReview, accentColor = TuboxViolet, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                MetricStatCard(if (isBn) "অনুমোদিত / চলমান" else "Approved / Run", "$approvedCount / $runningCount", icon = Icons.Filled.PlayCircle, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
                                MetricStatCard(if (isBn) "বিরতি (Paused)" else "Paused", "$pausedCount", icon = Icons.Filled.PauseCircle, accentColor = TuboxViolet, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                MetricStatCard(if (isBn) "সম্পন্ন" else "Completed", "$completedCount", icon = Icons.Filled.DoneAll, accentColor = TuboxLiveCyan, modifier = Modifier.weight(1f))
                                MetricStatCard(if (isBn) "বাতিল" else "Rejected", "$rejectedCount", icon = Icons.Filled.Block, accentColor = TuboxCrimson, modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = statusFilter == null,
                                    onClick = { statusFilter = null },
                                    label = { Text(if (isBn) "সব ($totalCount)" else "All ($totalCount)") }
                                )
                            }
                            items(AdCampaignStatus.entries) { st ->
                                val cnt = campaigns.count { it.status == st }
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = { statusFilter = st },
                                    label = { Text("${st.label(language)} ($cnt)") }
                                )
                            }
                        }
                    }

                    if (filteredCampaigns.isEmpty()) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Text(
                                    text = if (isBn) "এই বিভাগে কোনো বিজ্ঞাপন আবেদন নেই।" else "No ad campaigns in this filter.",
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        items(filteredCampaigns, key = { "owner_ad_${it.id}" }) { camp ->
                            OwnerAdCampaignReviewCard(
                                campaign = camp,
                                channels = channels,
                                lang = language,
                                isBn = isBn,
                                onWatchVideo = { previewCampaign = camp },
                                onViewProof = { proofCampaign = camp },
                                onEditTerms = { editTermsCampaign = camp },
                                vm = vm
                            )
                        }
                    }

                    if (paymentLogs.isNotEmpty()) {
                        item {
                            Text(
                                text = if (isBn) "বিজ্ঞাপন পেমেন্ট ও অ্যাকশন অডিট লগ" else "Ad Payment & Audit Logs",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(paymentLogs.take(15), key = { it.id }) { log ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${log.actionType} • ${log.actorRole}", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                                    Text(log.details, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            1 -> OwnerAdPricingAndTargetingSection(
                adConfig = adConfig,
                adTypes = adTypeConfigs,
                isBn = isBn,
                vm = vm
            )

            2 -> OwnerAdPackagesManagerSection(
                packages = adPackages,
                adTypes = adTypeConfigs,
                isBn = isBn,
                vm = vm
            )

            3 -> OwnerAdIncomeReportsSection(
                campaigns = campaigns,
                packages = adPackages,
                metrics = adMetrics,
                isBn = isBn,
                vm = vm
            )

            4 -> OwnerAdPaymentGatewaysSection(
                adConfig = adConfig,
                isBn = isBn,
                vm = vm
            )
        }
    }

    previewCampaign?.let { camp ->
        val isBanner = camp.adFileType == "BANNER" || camp.adTypeCode.equals(AdTypeOption.HOME_BANNER.code, ignoreCase = true)
        AlertDialog(
            onDismissRequest = { previewCampaign = null },
            title = { Text("${camp.companyName} — ${camp.adVideoTitle}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isBanner) {
                        AsyncImage(
                            model = camp.adVideoUri,
                            contentDescription = camp.adVideoTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        TuboxMedia3Player(
                            mediaUri = camp.adVideoUri,
                            autoPlay = true,
                            modifier = Modifier.fillMaxWidth().height(210.dp)
                        )
                    }
                    Text("URI: ${camp.adVideoUri}", style = MaterialTheme.typography.labelSmall)
                    Text("${camp.adTypeCode} • ${camp.durationSeconds}s • ${camp.dailyMinutesLimit}m/day • ${camp.campaignDays}d", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.ownerVerifyAdVideo(camp.id, true, "Ad media reviewed and verified by Owner")
                    previewCampaign = null
                }) {
                    Text(if (isBn) "মিডিয়া যাচাই সম্পন্ন" else "Mark Media Verified")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewCampaign = null }) {
                    Text(if (isBn) "বন্ধ করুন" else "Close")
                }
            }
        )
    }

    proofCampaign?.let { camp ->
        AlertDialog(
            onDismissRequest = { proofCampaign = null },
            title = { Text(if (isBn) "পেমেন্ট রশিদ / প্রমাণ" else "Payment Proof Receipt") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsyncImage(
                        model = camp.paymentProofUri,
                        contentDescription = "Payment Proof",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Text("TrxID: ${camp.paymentTransactionRef}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Text("Proof URI: ${camp.paymentProofUri}", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.ownerVerifyAdPayment(camp.id, false, true, "Payment proof verified by Owner")
                    proofCampaign = null
                }) {
                    Text(if (isBn) "পেমেন্ট অনুমোদন করুন" else "Verify Payment")
                }
            },
            dismissButton = {
                TextButton(onClick = { proofCampaign = null }) { Text(if (isBn) "বন্ধ করুন" else "Close") }
            }
        )
    }

    editTermsCampaign?.let { camp ->
        var daysStr by remember(camp.id) { mutableStateOf(camp.campaignDays.toString()) }
        var dailyMinStr by remember(camp.id) { mutableStateOf(camp.dailyMinutesLimit.toString()) }
        var targetImpStr by remember(camp.id) { mutableStateOf(camp.targetImpressions.toString()) }
        var isSkippable by remember(camp.id) { mutableStateOf(camp.isSkippableRule) }
        var skipSecStr by remember(camp.id) { mutableStateOf(camp.skipAfterSecondsRule.toString()) }
        var note by remember(camp.id) { mutableStateOf(camp.adminNote) }

        AlertDialog(
            onDismissRequest = { editTermsCampaign = null },
            title = { Text(if (isBn) "সময়সীমা ও নিয়ম সংশোধন" else "Modify Campaign Rules & Duration") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = daysStr, onValueChange = { daysStr = it.filter(Char::isDigit) }, label = { Text("Days") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = dailyMinStr, onValueChange = { dailyMinStr = it.filter(Char::isDigit) }, label = { Text("Daily Min") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = targetImpStr, onValueChange = { targetImpStr = it.filter(Char::isDigit) }, label = { Text("Target Impressions") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isBn) "স্কিপযোগ্য (Skippable)" else "Skippable", modifier = Modifier.weight(1f))
                        Switch(checked = isSkippable, onCheckedChange = { isSkippable = it })
                    }
                    OutlinedTextField(value = skipSecStr, onValueChange = { skipSecStr = it.filter(Char::isDigit) }, label = { Text("Skip Delay (sec)") }, singleLine = true, enabled = isSkippable, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Owner Note") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.ownerModifyAdCampaignTerms(
                        campaignId = camp.id,
                        newCampaignDays = daysStr.toIntOrNull() ?: camp.campaignDays,
                        newDailyMinutesLimit = dailyMinStr.toIntOrNull() ?: camp.dailyMinutesLimit,
                        newTargetImpressions = targetImpStr.toLongOrNull() ?: camp.targetImpressions,
                        newSkipAfterSeconds = skipSecStr.toIntOrNull() ?: camp.skipAfterSecondsRule,
                        newIsSkippable = isSkippable,
                        note = note
                    ) { editTermsCampaign = null }
                }) {
                    Text(if (isBn) "আপডেট সেভ" else "Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { editTermsCampaign = null }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }
}

@Composable
internal fun OwnerAdCampaignReviewCard(
    campaign: AdCampaignEntity,
    channels: List<ChannelEntity>,
    lang: AppLanguage,
    isBn: Boolean,
    onWatchVideo: () -> Unit,
    onViewProof: () -> Unit,
    onEditTerms: () -> Unit,
    vm: TuboxViewModel
) {
    var selectedAssignChannelId by remember(campaign.id, campaign.targetChannelId) {
        mutableStateOf(campaign.targetChannelId.ifBlank { channels.firstOrNull()?.id.orEmpty() })
    }
    var reviewNote by remember(campaign.id) { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val runningDaysElapsed = remember(campaign.startDateMs) {
        campaign.startDateMs?.let { (((System.currentTimeMillis() - it).coerceAtLeast(0L)) / 86_400_000L).toInt() + 1 } ?: 0
    }
    val supportsGatewayCheck = AdInternationalPaymentMethod.fromCode(campaign.paymentMethodCode)?.supportsAutomatedGatewayCheck == true
    val entityLabel = AdEntityType.fromCode(campaign.entityType).label(isBn)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.testTag("owner_ad_campaign_card_${campaign.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(campaign.companyName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("$entityLabel • ${campaign.adTypeCode} ${if (campaign.packageNameSnapshot.isNotBlank()) "• ${campaign.packageNameSnapshot}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Text(campaign.status.label(lang), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TuboxAmber)
            }
            Text(
                text = "${campaign.contactPersonName} • ${campaign.phoneCountryCode} ${campaign.phoneNumber} • ${campaign.email}",
                style = MaterialTheme.typography.bodySmall
            )
            if (campaign.fullAddress.isNotBlank() || campaign.city.isNotBlank() || campaign.companyRegNumber.isNotBlank()) {
                Text(
                    text = listOfNotNull(
                        campaign.selectedCountryCode.takeIf { it.isNotBlank() },
                        campaign.stateProvince.takeIf { it.isNotBlank() },
                        campaign.city.takeIf { it.isNotBlank() },
                        campaign.postalCode.takeIf { it.isNotBlank() },
                        campaign.fullAddress.takeIf { it.isNotBlank() },
                        campaign.companyRegNumber.takeIf { it.isNotBlank() }?.let { "Reg: $it" }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "৳${"%.2f".format(campaign.totalPriceBdt)} (${campaign.paymentCurrencyCode}) • ${campaign.paymentMethodCode} (${campaign.paymentVerificationMethod}) • Ref: ${campaign.paymentTransactionRef.ifBlank { "N/A" }}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Target: ${campaign.targetCountriesCsv} • Channel: ${campaign.targetChannelName} ${if (campaign.preferredStartDate.isNotBlank()) "• StartPref: ${campaign.preferredStartDate}" else ""}",
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                text = "${campaign.durationSeconds}s (${if (campaign.isSkippableRule) "Skip@${campaign.skipAfterSecondsRule}s" else "Non-Skippable"}) • ${campaign.dailyMinutesLimit}m/day • ${campaign.campaignDays}d • Elapsed: ${runningDaysElapsed}d • Imp: ${campaign.impressionsServed}/${campaign.targetImpressions} • Comp: ${campaign.completedViews} • Skip: ${campaign.skipsCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (campaign.startDateMs != null && campaign.endDateMs != null) {
                Text(
                    text = "Schedule: ${fmt.format(Date(campaign.startDateMs))} -> ${fmt.format(Date(campaign.endDateMs))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuboxEmerald
                )
            }

            if (channels.isNotEmpty()) {
                Text(if (isBn) "প্রচারের চ্যানেল নির্ধারণ:" else "Assign Channel:", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(channels, key = { "assign_${campaign.id}_${it.id}" }) { ch ->
                        FilterChip(
                            selected = selectedAssignChannelId == ch.id,
                            onClick = { selectedAssignChannelId = ch.id },
                            label = { Text(ch.name) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = reviewNote,
                onValueChange = { reviewNote = it },
                label = { Text(if (isBn) "মন্তব্য / নির্দেশনা" else "Review Note") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(
                    onClick = onWatchVideo,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("owner_watch_ad_video_${campaign.id}")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBn) "বিজ্ঞাপন দেখুন" else "Preview Ad")
                }
                Button(
                    onClick = { vm.ownerVerifyAdVideo(campaign.id, true, reviewNote.ifBlank { "Ad media verified" }) },
                    enabled = !campaign.videoReviewedByOwner,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("owner_verify_ad_video_${campaign.id}")
                ) {
                    Text(if (campaign.videoReviewedByOwner) (if (isBn) "মিডিয়া যাচাই ✓" else "Media OK ✓") else (if (isBn) "মিডিয়া ঠিক আছে" else "Verify Media"))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (campaign.paymentProofUri.isNotBlank()) {
                    FilledTonalButton(
                        onClick = onViewProof,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("owner_view_proof_${campaign.id}")
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "রশিদ দেখুন" else "Proof")
                    }
                }
                if (supportsGatewayCheck) {
                    FilledTonalButton(
                        onClick = { vm.ownerVerifyAdPayment(campaign.id, true, true, reviewNote) },
                        enabled = !campaign.paymentVerified,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("owner_gateway_verify_${campaign.id}")
                    ) {
                        Text(if (isBn) "গেটওয়ে যাচাই" else "Gateway Check")
                    }
                }
                Button(
                    onClick = { vm.ownerVerifyAdPayment(campaign.id, false, true, reviewNote.ifBlank { "Manual payment confirmed" }) },
                    enabled = !campaign.paymentVerified,
                    colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald, contentColor = Color.White),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("owner_manual_verify_pay_${campaign.id}")
                ) {
                    Text(if (campaign.paymentVerified) (if (isBn) "পেমেন্ট যাচাই ✓" else "Paid ✓") else (if (isBn) "পেমেন্ট যাচাই" else "Verify Pay"))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = {
                        vm.ownerUpdateAdCampaignStatus(
                            campaignId = campaign.id,
                            newStatus = AdCampaignStatus.RUNNING,
                            assignedChannelId = selectedAssignChannelId,
                            adminNote = reviewNote.ifBlank { "Approved & launched" }
                        )
                    },
                    enabled = campaign.paymentVerified && campaign.videoReviewedByOwner && campaign.status != AdCampaignStatus.RUNNING,
                    colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald, contentColor = Color.White),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("owner_launch_ad_${campaign.id}")
                ) {
                    Text(if (isBn) "অনুমোদন ও চালু" else "Approve & Run")
                }
                if (campaign.status == AdCampaignStatus.RUNNING || campaign.status == AdCampaignStatus.PAUSED) {
                    FilledTonalButton(
                        onClick = {
                            val next = if (campaign.status == AdCampaignStatus.RUNNING) AdCampaignStatus.PAUSED else AdCampaignStatus.RUNNING
                            vm.ownerUpdateAdCampaignStatus(campaign.id, next, adminNote = reviewNote.ifBlank { next.labelEn })
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("owner_pause_resume_ad_${campaign.id}")
                    ) {
                        Text(if (campaign.status == AdCampaignStatus.RUNNING) (if (isBn) "বিরতি" else "Pause") else (if (isBn) "চালু করুন" else "Resume"))
                    }
                }
                OutlinedButton(
                    onClick = onEditTerms,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_edit_terms_ad_${campaign.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit Rules")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        vm.ownerUpdateAdCampaignStatus(
                            campaignId = campaign.id,
                            newStatus = AdCampaignStatus.NEEDS_REVISION,
                            adminNote = reviewNote.ifBlank { "Please update ad media or payment ref." }
                        )
                    },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("owner_revise_ad_${campaign.id}")
                ) {
                    Text(if (isBn) "সংশোধন" else "Revise")
                }
                OutlinedButton(
                    onClick = {
                        val next = if (campaign.status == AdCampaignStatus.RUNNING || campaign.status == AdCampaignStatus.PAUSED) {
                            AdCampaignStatus.COMPLETED
                        } else {
                            AdCampaignStatus.REJECTED
                        }
                        vm.ownerUpdateAdCampaignStatus(campaign.id, next, adminNote = reviewNote.ifBlank { next.labelEn })
                    },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("owner_reject_or_complete_ad_${campaign.id}")
                ) {
                    Text(
                        if (campaign.status == AdCampaignStatus.RUNNING || campaign.status == AdCampaignStatus.PAUSED) {
                            if (isBn) "সম্পন্ন" else "Complete"
                        } else {
                            if (isBn) "বাতিল" else "Reject"
                        }
                    )
                }
            }
        }
    }
}
