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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.*
import com.example.localization.AdMgmtStrings
import com.example.model.*
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun OwnerAdPlacementFullPage(
    vm: TuboxViewModel,
    s: AdMgmtStrings,
    adConfig: AdPlatformConfigEntity
) {
    var slotStates by remember(adConfig) {
        mutableStateOf(
            AdPlacementSlot.entries.associateWith { slot ->
                vm.repository.intelligenceEngine.isPlacementEnabled(adConfig, slot)
            }
        )
    }
    var selectedScope by remember(adConfig.placementDeviceScope) {
        mutableStateOf(AdPlacementDeviceScope.fromCode(adConfig.placementDeviceScope))
    }
    var scopeDropdownExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("ad_mgmt_page_placement"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Place, contentDescription = null, tint = OwnerGreenActive, modifier = Modifier.size(26.dp))
                    Text(
                        text = s.placementBannerTitle,
                        color = OwnerTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }

        items(AdPlacementSlot.entries, key = { it.code }) { slot ->
            val enabled = slotStates[slot] ?: true
            OwnerGlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (enabled) OwnerGreenActive else Color(0xFF28375A))
                            .clickable {
                                slotStates = slotStates.toMutableMap().apply { put(slot, !enabled) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (enabled) {
                            Icon(Icons.Filled.Check, contentDescription = s.activeSlotBadge, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        text = s.slotTitle(slot),
                        color = OwnerTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    OwnerPillSwitch(
                        checked = enabled,
                        onCheckedChange = { newVal ->
                            slotStates = slotStates.toMutableMap().apply { put(slot, newVal) }
                        },
                        onText = s.activeSlotBadge,
                        offText = s.inactiveSlotBadge,
                        tag = "placement_switch_${slot.code}"
                    )
                }
            }
        }

        item {
            OwnerGlowCard {
                Text(s.extraOptionLabel, color = OwnerCyanNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(s.deviceTargetingTitle, color = OwnerTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Box {
                    OutlinedButton(
                        onClick = { scopeDropdownExpanded = true },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("ad_placement_device_dropdown")
                    ) {
                        Text(s.deviceScopeLabel(selectedScope), color = OwnerTextPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = OwnerCyanNeon)
                    }
                    DropdownMenu(
                        expanded = scopeDropdownExpanded,
                        onDismissRequest = { scopeDropdownExpanded = false }
                    ) {
                        AdPlacementDeviceScope.entries.forEach { scopeOpt ->
                            DropdownMenuItem(
                                text = { Text(s.deviceScopeLabel(scopeOpt)) },
                                onClick = {
                                    selectedScope = scopeOpt
                                    scopeDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { vm.ownerSavePlacementSettings(slotStates, selectedScope) },
                    colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("ad_placement_save_btn")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.saveSettingsBtn, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun OwnerAdPublisherFullPage(
    vm: TuboxViewModel,
    s: AdMgmtStrings,
    publishers: List<AdPublisherEntity>,
    campaigns: List<AdCampaignEntity>,
    adConfig: AdPlatformConfigEntity,
    channels: List<ChannelEntity>,
    paymentLogs: List<AdPaymentGatewayLogEntity>
) {
    var subMode by remember { mutableIntStateOf(0) } // 0=Publishers, 1=Advertiser Approvals, 2=Publish & Schedule
    var showAllPublishers by remember { mutableStateOf(false) }
    var editingPublisher by remember { mutableStateOf<AdPublisherEntity?>(null) }
    var showPublisherDialog by remember { mutableStateOf(false) }

    var previewCampaign by remember { mutableStateOf<AdCampaignEntity?>(null) }
    var proofCampaign by remember { mutableStateOf<AdCampaignEntity?>(null) }
    var editTermsCampaign by remember { mutableStateOf<AdCampaignEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("ad_mgmt_page_publisher"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = subMode == 0,
                    onClick = { subMode = 0 },
                    label = { Text("${s.publisherNetworksTab} (${publishers.size})") },
                    modifier = Modifier.testTag("ad_pub_tab_networks")
                )
            }
            item {
                FilterChip(
                    selected = subMode == 1,
                    onClick = { subMode = 1 },
                    label = { Text("${s.advertiserApprovalsTab} (${campaigns.size})") },
                    modifier = Modifier.testTag("ad_pub_tab_approvals")
                )
            }
            item {
                FilterChip(
                    selected = subMode == 2,
                    onClick = { subMode = 2 },
                    label = { Text(s.publishScheduleTab) },
                    modifier = Modifier.testTag("ad_pub_tab_schedule")
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (subMode) {
                0 -> {
                    val displayed = if (showAllPublishers) publishers else publishers.take(6)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            OwnerGlowCard {
                                Text(s.publisherBannerTitle, color = OwnerTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Button(
                                    onClick = {
                                        editingPublisher = null
                                        showPublisherDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = OwnerPurpleNeon, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("ad_publisher_add_btn")
                                ) {
                                    Text(s.addNewPublisherBtn, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        items(displayed, key = { it.id }) { pub ->
                            val st = AdPublisherStatus.fromCode(pub.status)
                            val pType = AdPublisherType.fromCode(pub.publisherType)
                            var menuOpen by remember(pub.id) { mutableStateOf(false) }

                            OwnerGlowCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Brush.linearGradient(listOf(OwnerCyanNeon, OwnerPurpleNeon))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = pub.name.take(1).uppercase(),
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 18.sp
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(pub.name, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "${s.publisherTypeLabel(pType)} • ${pub.countryCode} • ${pub.revenueSharePercent.toInt()}%",
                                            color = OwnerTextMuted,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        color = when (st) {
                                            AdPublisherStatus.ACTIVE -> OwnerGreenActive
                                            AdPublisherStatus.PAUSED -> OwnerGoldCrown
                                            AdPublisherStatus.SUSPENDED -> OwnerRedOff
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = s.publisherStatusLabel(st),
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Box {
                                        IconButton(
                                            onClick = { menuOpen = true },
                                            modifier = Modifier.size(44.dp).testTag("ad_pub_menu_${pub.id}")
                                        ) {
                                            Icon(Icons.Filled.MoreVert, contentDescription = s.editLabel, tint = OwnerTextPrimary)
                                        }
                                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                            AdPublisherStatus.entries.forEach { targetSt ->
                                                DropdownMenuItem(
                                                    text = { Text(s.publisherStatusLabel(targetSt)) },
                                                    onClick = {
                                                        vm.ownerToggleAdPublisherStatus(pub.id, targetSt.code)
                                                        menuOpen = false
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text(s.editLabel) },
                                                onClick = {
                                                    editingPublisher = pub
                                                    showPublisherDialog = true
                                                    menuOpen = false
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(s.deleteLabel, color = OwnerRedOff) },
                                                onClick = {
                                                    vm.ownerDeleteAdPublisher(pub.id)
                                                    menuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (publishers.size > 4) {
                            item {
                                Button(
                                    onClick = { showAllPublishers = !showAllPublishers },
                                    colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(if (showAllPublishers) s.showLessBtn else "${s.viewAllBtn} (${publishers.size})", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                1 -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (campaigns.isEmpty()) {
                        item {
                            OwnerGlowCard {
                                Text(s.noDataYet, color = OwnerTextMuted)
                            }
                        }
                    } else {
                        items(campaigns, key = { "pub_review_${it.id}" }) { camp ->
                            OwnerAdCampaignReviewCard(
                                campaign = camp,
                                channels = channels,
                                lang = if (s.isBn) AppLanguage.BENGALI else AppLanguage.ENGLISH,
                                isBn = s.isBn,
                                onWatchVideo = { previewCampaign = camp },
                                onViewProof = { proofCampaign = camp },
                                onEditTerms = { editTermsCampaign = camp },
                                vm = vm
                            )
                        }
                    }
                    if (paymentLogs.isNotEmpty()) {
                        items(paymentLogs.take(10), key = { it.id }) { log ->
                            OwnerGlowCard {
                                Text("${log.actionType} • ${log.actorRole}", color = OwnerGoldCrown, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(log.details, color = OwnerTextPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                2 -> OwnerAdPublisherSection(
                    vm = vm,
                    campaigns = campaigns,
                    adConfig = adConfig,
                    isBn = s.isBn
                )
            }
        }
    }

    if (showPublisherDialog) {
        var name by remember(editingPublisher) { mutableStateOf(editingPublisher?.name.orEmpty()) }
        var pType by remember(editingPublisher) { mutableStateOf(editingPublisher?.publisherType ?: AdPublisherType.LOCAL_ADS.code) }
        var contactName by remember(editingPublisher) { mutableStateOf(editingPublisher?.contactName.orEmpty()) }
        var email by remember(editingPublisher) { mutableStateOf(editingPublisher?.contactEmail.orEmpty()) }
        var phone by remember(editingPublisher) { mutableStateOf(editingPublisher?.contactPhone.orEmpty()) }
        var country by remember(editingPublisher) { mutableStateOf(editingPublisher?.countryCode ?: "BD") }
        var netId by remember(editingPublisher) { mutableStateOf(editingPublisher?.networkOrGatewayId.orEmpty()) }
        var shareStr by remember(editingPublisher) { mutableStateOf((editingPublisher?.revenueSharePercent ?: 70.0).toInt().toString()) }
        var notes by remember(editingPublisher) { mutableStateOf(editingPublisher?.notes.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showPublisherDialog = false },
            title = { Text(s.addNewPublisherBtn) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 420.dp)) {
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(s.publisherNameHint) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("ad_publisher_name_input")
                        )
                    }
                    item {
                        Text(s.publisherTypeLabel, style = MaterialTheme.typography.labelSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(AdPublisherType.entries, key = { it.code }) { opt ->
                                FilterChip(
                                    selected = pType == opt.code,
                                    onClick = { pType = opt.code },
                                    label = { Text(s.publisherTypeLabel(opt)) }
                                )
                            }
                        }
                    }
                    item { OutlinedTextField(value = contactName, onValueChange = { contactName = it }, label = { Text(s.contactNameHint) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(s.emailHint) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(s.phoneHint) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = country, onValueChange = { country = it.uppercase() }, label = { Text(s.countryCodeHint) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = shareStr, onValueChange = { shareStr = it.filter(Char::isDigit) }, label = { Text(s.revenueShareHint) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    item { OutlinedTextField(value = netId, onValueChange = { netId = it }, label = { Text(s.networkIdHint) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notesHint) }, modifier = Modifier.fillMaxWidth()) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerUpsertAdPublisher(
                            publisherId = editingPublisher?.id,
                            name = name,
                            publisherType = pType,
                            contactName = contactName,
                            contactEmail = email,
                            contactPhone = phone,
                            countryCode = country,
                            networkOrGatewayId = netId,
                            revenueSharePercent = shareStr.toDoubleOrNull() ?: 70.0,
                            notes = notes,
                            status = editingPublisher?.status ?: "ACTIVE"
                        ) {
                            showPublisherDialog = false
                        }
                    },
                    modifier = Modifier.testTag("ad_publisher_dialog_save_btn")
                ) { Text(s.savePublisherBtn) }
            },
            dismissButton = {
                TextButton(onClick = { showPublisherDialog = false }) { Text(s.cancelBtn) }
            }
        )
    }

    previewCampaign?.let { camp ->
        val isBanner = camp.adFileType == "BANNER" || camp.adFileType == "IMAGE" || camp.adTypeCode.contains("BANNER", ignoreCase = true)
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
                            modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(10.dp))
                        )
                    } else if (camp.adVideoUri.isNotBlank()) {
                        TuboxMedia3Player(mediaUri = camp.adVideoUri, autoPlay = false, modifier = Modifier.fillMaxWidth().height(200.dp))
                    }
                    Text("${camp.adTypeCode} • ${camp.durationSeconds}s • ${camp.campaignDays}d")
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.ownerVerifyAdVideo(camp.id, true, "Reviewed in Ad Publisher")
                    previewCampaign = null
                }) { Text(if (s.isBn) "মিডিয়া যাচাই ✓" else "Verify Media") }
            },
            dismissButton = { TextButton(onClick = { previewCampaign = null }) { Text(s.cancelBtn) } }
        )
    }

    proofCampaign?.let { camp ->
        AlertDialog(
            onDismissRequest = { proofCampaign = null },
            title = { Text(if (s.isBn) "পেমেন্ট রশিদ" else "Payment Proof") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AsyncImage(model = camp.paymentProofUri, contentDescription = "Proof", modifier = Modifier.fillMaxWidth().height(200.dp))
                    Text("TrxID: ${camp.paymentTransactionRef}")
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.ownerVerifyAdPayment(camp.id, false, true, "Verified from Ad Publisher")
                    proofCampaign = null
                }) { Text(if (s.isBn) "পেমেন্ট অনুমোদন" else "Verify Pay") }
            },
            dismissButton = { TextButton(onClick = { proofCampaign = null }) { Text(s.cancelBtn) } }
        )
    }

    editTermsCampaign?.let { camp ->
        var daysStr by remember(camp.id) { mutableStateOf(camp.campaignDays.toString()) }
        var dailyMinStr by remember(camp.id) { mutableStateOf(camp.dailyMinutesLimit.toString()) }
        var targetImpStr by remember(camp.id) { mutableStateOf(camp.targetImpressions.toString()) }
        var note by remember(camp.id) { mutableStateOf(camp.adminNote) }
        AlertDialog(
            onDismissRequest = { editTermsCampaign = null },
            title = { Text(s.editLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = daysStr, onValueChange = { daysStr = it.filter(Char::isDigit) }, label = { Text(s.durationDaysHint) }, singleLine = true)
                    OutlinedTextField(value = dailyMinStr, onValueChange = { dailyMinStr = it.filter(Char::isDigit) }, label = { Text("Daily Min") }, singleLine = true)
                    OutlinedTextField(value = targetImpStr, onValueChange = { targetImpStr = it.filter(Char::isDigit) }, label = { Text("Target Impressions") }, singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(s.notesHint) })
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.ownerModifyAdCampaignTerms(
                        campaignId = camp.id,
                        newCampaignDays = daysStr.toIntOrNull() ?: camp.campaignDays,
                        newDailyMinutesLimit = dailyMinStr.toIntOrNull() ?: camp.dailyMinutesLimit,
                        newTargetImpressions = targetImpStr.toLongOrNull() ?: camp.targetImpressions,
                        newSkipAfterSeconds = camp.skipAfterSecondsRule,
                        newIsSkippable = camp.isSkippableRule,
                        note = note
                    ) { editTermsCampaign = null }
                }) { Text(s.saveSettingsBtn) }
            },
            dismissButton = { TextButton(onClick = { editTermsCampaign = null }) { Text(s.cancelBtn) } }
        )
    }
}
