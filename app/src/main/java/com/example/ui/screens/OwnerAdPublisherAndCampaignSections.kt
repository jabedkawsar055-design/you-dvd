package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.*
import com.example.model.*
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerAdvertisingManagementSection(
    vm: TuboxViewModel,
    platformConfig: PlatformConfigEntity,
    adConfig: AdPlatformConfigEntity,
    adTypeConfigs: List<AdTypeConfigEntity>,
    isBn: Boolean
) {
    var mode by remember { mutableIntStateOf(0) } // 0=13 Ad Types Control, 1=Approvals/Packages/Rules/Gateways Hub
    val typeMap = remember(adTypeConfigs) { adTypeConfigs.associateBy { it.code.uppercase() } }
    val enabledCsv = remember(adConfig.enabledAdTypesCsv) {
        vm.repository.adEngine.parseEnabledAdTypeCodes(adConfig)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_advertising_mgmt_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == 0,
                onClick = { mode = 0 },
                label = { Text(if (isBn) "১৩টি বিজ্ঞাপনের ধরন" else "All 13 Ad Types") },
                modifier = Modifier.testTag("owner_ad_mgmt_13types_chip")
            )
            FilterChip(
                selected = mode == 1,
                onClick = { mode = 1 },
                label = { Text(if (isBn) "আবেদন, প্যাকেজ ও পেমেন্ট" else "Approvals, Packages & Pay") },
                modifier = Modifier.testTag("owner_ad_mgmt_hub_chip")
            )
        }

        if (mode == 0) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OwnerGlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "মাস্টার বিজ্ঞাপন সিস্টেম (Master Ads)" else "Master Advertisement Switch",
                                    color = OwnerTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isBn) "বন্ধ থাকলে পুরো অ্যাপে কোনো বিজ্ঞাপন চলবে না" else "Master switch for all app advertisements",
                                    color = OwnerTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            OwnerPillSwitch(
                                checked = platformConfig.adsEnabled,
                                onCheckedChange = { vm.ownerUpdateMasterFeatureFlags(platformConfig.copy(adsEnabled = it)) },
                                onText = "ON",
                                offText = "OFF"
                            )
                        }
                    }
                }
                items(StandardAdTypesCatalog.all13, key = { it.code }) { spec ->
                    val enabled = typeMap[spec.code]?.isEnabled ?: (spec.code in enabledCsv)
                    OwnerGlowCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spec.nameBn, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    text = "${spec.nameEn} • ${spec.defaultDurationSec}s • ${if (spec.isSkippable) "Skip @ ${spec.skipAfterSeconds}s" else "Non-Skippable"}",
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
        } else {
            OwnerAdManagementHub(vm = vm, isBn = isBn)
        }
    }
}

@Composable
fun OwnerAdPlacementSection(
    vm: TuboxViewModel,
    adConfig: AdPlatformConfigEntity,
    isBn: Boolean
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_ad_placement_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard {
                Text(
                    text = if (isBn) "বিজ্ঞাপন স্থান (Advertisement Placements — ৮টি স্লট)" else "8 Ad Placement Controls",
                    color = OwnerTextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isBn) "প্রতিটি সুইচ চালু/বন্ধ করলে অ্যাপের সেই স্থানে তাৎক্ষণিকভাবে বিজ্ঞাপন প্রদর্শন নিয়ন্ত্রিত হবে।" else "Each switch directly enforces ad rendering in that section of YOU DVD.",
                    color = OwnerTextMuted,
                    fontSize = 12.sp
                )
            }
        }
        items(AdPlacementSlot.entries, key = { it.code }) { slot ->
            val enabled = vm.repository.intelligenceEngine.isPlacementEnabled(adConfig, slot)
            OwnerGlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Place, contentDescription = null, tint = if (enabled) OwnerGreenActive else OwnerRedOff)
                        Column {
                            Text(slot.labelBn, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(slot.labelEn, color = OwnerTextMuted, fontSize = 11.sp)
                        }
                    }
                    OwnerPillSwitch(
                        checked = enabled,
                        onCheckedChange = { vm.ownerToggleAdPlacement(slot, it) },
                        tag = "placement_switch_${slot.code}"
                    )
                }
            }
        }
    }
}

@Composable
fun OwnerAdPublisherSection(
    vm: TuboxViewModel,
    campaigns: List<AdCampaignEntity>,
    adConfig: AdPlatformConfigEntity,
    isBn: Boolean
) {
    var selectedCampaignId by remember(campaigns) {
        mutableStateOf(campaigns.firstOrNull()?.id.orEmpty())
    }
    val selectedCampaign = campaigns.firstOrNull { it.id == selectedCampaignId } ?: campaigns.firstOrNull()

    var selectedAdType by remember(selectedCampaign?.id) {
        mutableStateOf(selectedCampaign?.adTypeCode ?: "SKIPPABLE_VIDEO")
    }
    var selectedSlots by remember(selectedCampaign?.id) {
        mutableStateOf(
            selectedCampaign?.let { AdPlacementSlot.parseCsv(it.placementSlotsCsv) }
                ?.takeIf { it.isNotEmpty() }
                ?: setOf(AdPlacementSlot.VIDEO_PLAYER_BEFORE, AdPlacementSlot.HOME_PAGE)
        )
    }
    var durationStr by remember(selectedCampaign?.id) { mutableStateOf((selectedCampaign?.durationSeconds ?: 15).toString()) }
    var skipStr by remember(selectedCampaign?.id) { mutableStateOf((selectedCampaign?.skipAfterSecondsRule ?: 5).toString()) }
    var isSkippable by remember(selectedCampaign?.id) { mutableStateOf(selectedCampaign?.isSkippableRule ?: true) }
    var dailyLimitStr by remember(selectedCampaign?.id) { mutableStateOf((selectedCampaign?.dailyMinutesLimit ?: 120).toString()) }
    var intervalStr by remember(selectedCampaign?.id) { mutableStateOf((selectedCampaign?.videoIntervalCount ?: adConfig.defaultVideoIntervalVideos).toString()) }
    var scheduleDaysStr by remember { mutableStateOf("0") }
    var durationDaysStr by remember(selectedCampaign?.id) { mutableStateOf((selectedCampaign?.campaignDays ?: 7).toString()) }
    var priorityScore by remember(selectedCampaign?.id) { mutableIntStateOf(selectedCampaign?.priorityScore ?: 5) }
    var audienceTarget by remember(selectedCampaign?.id) {
        mutableStateOf(AdAudienceTarget.fromCode(selectedCampaign?.audienceTarget ?: "ALL"))
    }
    var selectedCountries by remember(selectedCampaign?.id) {
        mutableStateOf(
            selectedCampaign?.targetCountriesCsv
                ?.split(",")
                ?.map { it.trim().uppercase() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: setOf("BD")
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_ad_publisher_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard {
                Text(
                    text = if (isBn) "বিজ্ঞাপন প্রকাশক (Advertisement Publisher)" else "Owner Advertisement Publisher",
                    color = OwnerTextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isBn) "ক্যাম্পেইন, ধরন, স্থান, সময়সীমা, দেশ ও টার্গেট দর্শক নির্ধারণ করে Publish বা Schedule করুন।" else "Configure type, placements, schedule, interval & audience then publish or schedule.",
                    color = OwnerTextMuted,
                    fontSize = 11.sp
                )
            }
        }

        if (campaigns.isEmpty()) {
            item {
                OwnerGlowCard {
                    Text(
                        text = if (isBn) "এখনো কোনো বিজ্ঞাপন আবেদন জমা হয়নি।" else "No ad campaigns submitted yet.",
                        color = OwnerTextMuted
                    )
                }
            }
        } else {
            item {
                OwnerGlowCard {
                    Text(if (isBn) "১. ক্যাম্পেইন নির্বাচন" else "1. Select Campaign", color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(campaigns, key = { it.id }) { c ->
                            FilterChip(
                                selected = selectedCampaign?.id == c.id,
                                onClick = { selectedCampaignId = c.id },
                                label = { Text("${c.companyName} (${c.status.labelBn})") }
                            )
                        }
                    }

                    Text(if (isBn) "২. বিজ্ঞাপনের ধরন" else "2. Ad Type (13)", color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(StandardAdTypesCatalog.all13, key = { it.code }) { spec ->
                            FilterChip(
                                selected = selectedAdType.equals(spec.code, ignoreCase = true),
                                onClick = { selectedAdType = spec.code },
                                label = { Text(spec.nameBn) }
                            )
                        }
                    }

                    Text(if (isBn) "৩. প্রদর্শন স্থান (Placements)" else "3. Placement Slots", color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AdPlacementSlot.entries, key = { it.code }) { slot ->
                            val picked = slot in selectedSlots
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedSlots = if (picked) selectedSlots - slot else selectedSlots + slot
                                },
                                label = { Text(slot.labelBn) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = durationStr,
                            onValueChange = { durationStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text(if (isBn) "দৈর্ঘ্য (সেকেন্ড)" else "Duration(s)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = skipStr,
                            onValueChange = { skipStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text(if (isBn) "স্কিপ (সেকেন্ড)" else "Skip(s)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dailyLimitStr,
                            onValueChange = { dailyLimitStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text(if (isBn) "দৈনিক সীমা (মিনিট)" else "Daily Min Limit") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = intervalStr,
                            onValueChange = { intervalStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text(if (isBn) "কত ভিডিও পরপর" else "Video Interval") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = scheduleDaysStr,
                            onValueChange = { scheduleDaysStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text(if (isBn) "কত দিন পর শুরু (0=এখন)" else "Start In Days") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = durationDaysStr,
                            onValueChange = { durationDaysStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text(if (isBn) "মোট দিন" else "End Days") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isBn) "স্কিপ করা যাবে (Skippable)" else "Skippable Ad", color = OwnerTextPrimary)
                        OwnerPillSwitch(checked = isSkippable, onCheckedChange = { isSkippable = it })
                    }

                    Text(if (isBn) "৪. দেশ ও দর্শক টার্গেট" else "4. Countries & Audience", color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AdCountryOption.entries, key = { it.code }) { country ->
                            val picked = country.code in selectedCountries
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedCountries = if (picked) selectedCountries - country.code else selectedCountries + country.code
                                },
                                label = { Text("${country.code} • ${country.displayName(if (isBn) AppLanguage.BENGALI else AppLanguage.ENGLISH)}") }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AdAudienceTarget.entries, key = { it.code }) { tgt ->
                            FilterChip(
                                selected = audienceTarget == tgt,
                                onClick = { audienceTarget = tgt },
                                label = { Text(tgt.label(isBn)) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Priority: $priorityScore / 10", color = OwnerTextPrimary, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { priorityScore = (priorityScore - 1).coerceAtLeast(1) }) { Text("-") }
                            FilledTonalButton(onClick = { priorityScore = (priorityScore + 1).coerceAtMost(10) }) { Text("+") }
                        }
                    }

                    val targetId = selectedCampaign?.id.orEmpty()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val now = System.currentTimeMillis()
                                val days = durationDaysStr.toIntOrNull()?.coerceAtLeast(1) ?: 7
                                vm.ownerPublishOrScheduleCampaign(
                                    campaignId = targetId,
                                    placementSlots = selectedSlots,
                                    adTypeCode = selectedAdType,
                                    durationSeconds = durationStr.toIntOrNull() ?: 15,
                                    skipAfterSeconds = skipStr.toIntOrNull() ?: 5,
                                    isSkippable = isSkippable,
                                    dailyMinutesLimit = dailyLimitStr.toIntOrNull() ?: 120,
                                    videoIntervalCount = intervalStr.toIntOrNull() ?: 2,
                                    startDateMs = now,
                                    endDateMs = now + (days * 86_400_000L),
                                    targetCountries = selectedCountries.toList(),
                                    audienceTarget = audienceTarget,
                                    priorityScore = priorityScore,
                                    publishImmediately = true
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive, contentColor = Color.White),
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("publisher_publish_now_btn")
                        ) {
                            Text(if (isBn) "Publish Now" else "Publish Now", fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = {
                                val now = System.currentTimeMillis()
                                val offsetDays = scheduleDaysStr.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                val start = now + (offsetDays * 86_400_000L)
                                val days = durationDaysStr.toIntOrNull()?.coerceAtLeast(1) ?: 7
                                vm.ownerPublishOrScheduleCampaign(
                                    campaignId = targetId,
                                    placementSlots = selectedSlots,
                                    adTypeCode = selectedAdType,
                                    durationSeconds = durationStr.toIntOrNull() ?: 15,
                                    skipAfterSeconds = skipStr.toIntOrNull() ?: 5,
                                    isSkippable = isSkippable,
                                    dailyMinutesLimit = dailyLimitStr.toIntOrNull() ?: 120,
                                    videoIntervalCount = intervalStr.toIntOrNull() ?: 2,
                                    startDateMs = start,
                                    endDateMs = start + (days * 86_400_000L),
                                    targetCountries = selectedCountries.toList(),
                                    audienceTarget = audienceTarget,
                                    priorityScore = priorityScore,
                                    publishImmediately = false
                                )
                            },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("publisher_schedule_btn")
                        ) {
                            Text(if (isBn) "Schedule" else "Schedule", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                vm.ownerUpdateAdCampaignStatus(targetId, AdCampaignStatus.PAUSED, adminNote = "Paused from Publisher")
                            },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Pause", color = OwnerGoldCrown)
                        }
                        OutlinedButton(
                            onClick = {
                                vm.ownerUpdateAdCampaignStatus(targetId, AdCampaignStatus.RUNNING, adminNote = "Resumed from Publisher")
                            },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Resume", color = OwnerCyanNeon)
                        }
                        OutlinedButton(
                            onClick = {
                                vm.ownerUpdateAdCampaignStatus(targetId, AdCampaignStatus.COMPLETED, adminNote = "Stopped by Owner")
                            },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Stop", color = OwnerRedOff)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerAdCampaignRotationSection(
    vm: TuboxViewModel,
    campaigns: List<AdCampaignEntity>,
    adConfig: AdPlatformConfigEntity,
    isBn: Boolean
) {
    var previewCampaign by remember { mutableStateOf<AdCampaignEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<AdCampaignEntity?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("owner_ad_campaign_rotation_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "বিজ্ঞাপন রোটেশন (Advertisement Rotation)" else "Advertisement Rotation",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBn) "চালু থাকলে একাধিক চলমান বিজ্ঞাপন পালাক্রমে (Round-Robin) দেখানো হবে" else "Rotates multiple running campaigns sequentially",
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                    OwnerPillSwitch(
                        checked = adConfig.adRotationEnabled,
                        onCheckedChange = { vm.ownerUpdateAdPlatformConfig(adConfig.copy(adRotationEnabled = it)) },
                        tag = "campaign_rotation_switch"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBn) "কত ভিডিও পরপর বিজ্ঞাপন দেখাবে: ${adConfig.defaultVideoIntervalVideos}টি ভিডিও" else "Interval: every ${adConfig.defaultVideoIntervalVideos} videos",
                        color = OwnerCyanNeon,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = {
                            vm.ownerUpdateAdPlatformConfig(
                                adConfig.copy(defaultVideoIntervalVideos = (adConfig.defaultVideoIntervalVideos - 1).coerceAtLeast(1))
                            )
                        }) { Text("-") }
                        FilledTonalButton(onClick = {
                            vm.ownerUpdateAdPlatformConfig(
                                adConfig.copy(defaultVideoIntervalVideos = (adConfig.defaultVideoIntervalVideos + 1).coerceAtMost(20))
                            )
                        }) { Text("+") }
                    }
                }
            }
        }

        items(campaigns, key = { it.id }) { c ->
            val isRunning = c.status == AdCampaignStatus.RUNNING && !c.isPausedByOwner
            val progress = if (c.targetImpressions > 0L) (c.impressionsServed.toFloat() / c.targetImpressions.toFloat()).coerceIn(0f, 1f) else 0f
            OwnerGlowCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 76.dp, height = 56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(OwnerHeroBannerBrush)
                            .clickable { previewCampaign = c },
                        contentAlignment = Alignment.Center
                    ) {
                        if (c.adVideoUri.isNotBlank() && c.adFileType == "IMAGE") {
                            AsyncImage(model = c.adVideoUri, contentDescription = c.adVideoTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Filled.PlayCircleFilled, contentDescription = "Preview", tint = Color.White)
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(c.companyName, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Surface(
                                color = if (isRunning) OwnerGreenActive else OwnerGoldCrown,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(c.status.labelBn, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                        Text("${c.adVideoTitle} • ${c.adTypeCode}", color = OwnerTextMuted, fontSize = 11.sp)
                        val startLbl = c.startDateMs?.let { fmt.format(Date(it)) } ?: "Pending"
                        val endLbl = c.endDateMs?.let { fmt.format(Date(it)) } ?: "${c.campaignDays}d"
                        Text("📅 $startLbl – $endLbl • Budget ৳${"%.0f".format(c.totalPriceBdt)} • Priority ${c.priorityScore}", color = OwnerCyanNeon, fontSize = 10.sp)
                        LinearProgressIndicator(
                            progress = { progress },
                            color = OwnerGreenActive,
                            trackColor = OwnerBorderBlue,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilledTonalButton(onClick = { previewCampaign = c }) {
                            Text(if (isBn) "প্রিভিউ" else "Preview")
                        }
                    }
                    item {
                        FilledTonalButton(onClick = { vm.ownerUpdateCampaignPriority(c.id, (c.priorityScore + 1).coerceAtMost(10)) }) {
                            Text("Priority +")
                        }
                    }
                    item {
                        FilledTonalButton(onClick = {
                            vm.ownerUpdateAdCampaignStatus(
                                c.id,
                                if (isRunning) AdCampaignStatus.PAUSED else AdCampaignStatus.RUNNING,
                                adminNote = "Campaign manager toggle"
                            )
                        }) {
                            Text(if (isRunning) "Pause" else "Resume")
                        }
                    }
                    item {
                        OutlinedButton(onClick = {
                            vm.ownerUpdateAdCampaignStatus(c.id, AdCampaignStatus.COMPLETED, adminNote = "Stopped by Owner")
                        }) {
                            Text("Stop", color = OwnerGoldCrown)
                        }
                    }
                    item {
                        OutlinedButton(onClick = { deleteCandidate = c }) {
                            Text(if (isBn) "মুছুন" else "Delete", color = OwnerRedOff)
                        }
                    }
                }
            }
        }
    }

    previewCampaign?.let { c ->
        AlertDialog(
            onDismissRequest = { previewCampaign = null },
            title = { Text("${c.companyName} — ${c.adVideoTitle}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (c.adFileType == "IMAGE" && c.adVideoUri.isNotBlank()) {
                        AsyncImage(
                            model = c.adVideoUri,
                            contentDescription = c.adVideoTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(10.dp))
                        )
                    } else if (c.adVideoUri.isNotBlank()) {
                        TuboxMedia3Player(
                            mediaUri = c.adVideoUri,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                            autoPlay = false
                        )
                    }
                    Text("Places: ${c.placementSlotsCsv} | Countries: ${c.targetCountriesCsv}")
                }
            },
            confirmButton = { TextButton(onClick = { previewCampaign = null }) { Text("Close") } }
        )
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(if (isBn) "ক্যাম্পেইন মুছবেন?" else "Delete Campaign?") },
            text = { Text("${target.companyName} (${target.id})") },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerDeleteAdCampaign(target.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OwnerRedOff)
                ) { Text(if (isBn) "হ্যাঁ, মুছুন" else "Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text(if (isBn) "বাতিল" else "Cancel") } }
        )
    }
}
