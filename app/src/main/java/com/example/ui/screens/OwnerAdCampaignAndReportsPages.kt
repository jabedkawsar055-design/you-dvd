package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerAdCampaignFullPage(
    vm: TuboxViewModel,
    s: AdMgmtStrings,
    campaigns: List<AdCampaignEntity>,
    adConfig: AdPlatformConfigEntity,
    channels: List<ChannelEntity>,
    videos: List<VideoEntity>
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var previewCampaign by remember { mutableStateOf<AdCampaignEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<AdCampaignEntity?>(null) }
    val fmt = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("ad_mgmt_page_campaign"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard {
                Text(s.campaignBannerTitle, color = OwnerTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Button(
                    onClick = { showCreateDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = OwnerPurpleNeon, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("ad_campaign_create_btn")
                ) {
                    Text(s.addNewCampaignBtn, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            OwnerGlowCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.adRotationTitle, color = OwnerTextPrimary, fontWeight = FontWeight.Bold)
                        Text(s.adRotationSub, color = OwnerTextMuted, fontSize = 11.sp)
                    }
                    OwnerPillSwitch(
                        checked = adConfig.adRotationEnabled,
                        onCheckedChange = { vm.ownerUpdateAdPlatformConfig(adConfig.copy(adRotationEnabled = it)) },
                        onText = s.activeSlotBadge,
                        offText = s.inactiveSlotBadge,
                        tag = "campaign_rotation_switch"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${s.videoIntervalPrefix} ${adConfig.defaultVideoIntervalVideos} ${s.videoUnit}",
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

        if (campaigns.isEmpty()) {
            item {
                OwnerGlowCard { Text(s.noDataYet, color = OwnerTextMuted) }
            }
        } else {
            items(campaigns, key = { it.id }) { c ->
                val isRunning = c.status == AdCampaignStatus.RUNNING && !c.isPausedByOwner
                val progress = if (c.targetImpressions > 0L) (c.impressionsServed.toFloat() / c.targetImpressions.toFloat()).coerceIn(0f, 1f) else 0f
                val statusColor = when (c.status) {
                    AdCampaignStatus.RUNNING -> if (c.isPausedByOwner) OwnerGoldCrown else OwnerGreenActive
                    AdCampaignStatus.APPROVED, AdCampaignStatus.COMPLETED -> OwnerCyanNeon
                    AdCampaignStatus.REJECTED -> OwnerRedOff
                    else -> OwnerGoldCrown
                }

                OwnerGlowCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(width = 76.dp, height = 56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(OwnerHeroBannerBrush)
                                .clickable { previewCampaign = c },
                            contentAlignment = Alignment.Center
                        ) {
                            if (c.adVideoUri.isNotBlank() && (c.adFileType == "IMAGE" || c.adFileType == "BANNER")) {
                                AsyncImage(model = c.adVideoUri, contentDescription = c.adVideoTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                Icon(Icons.Filled.PlayCircleFilled, contentDescription = s.previewBtn, tint = Color.White)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = c.adVideoTitle.ifBlank { c.companyName },
                                    color = OwnerTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(color = statusColor, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = if (s.isBn) c.status.labelBn else c.status.labelEn,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text("${c.companyName} • ${c.adTypeCode} • ${c.targetCountriesCsv}", color = OwnerTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val startLbl = c.startDateMs?.let { fmt.format(Date(it)) } ?: c.preferredStartDate.ifBlank { "-" }
                            Text("$startLbl • ${s.budgetLabel}: ৳${"%.0f".format(c.totalPriceBdt)} • ${s.priorityLabel} ${c.priorityScore}", color = OwnerCyanNeon, fontSize = 11.sp)
                            LinearProgressIndicator(
                                progress = { progress },
                                color = OwnerGreenActive,
                                trackColor = OwnerBorderBlue,
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilledTonalButton(onClick = { previewCampaign = c }) { Text(s.previewBtn) } }
                        item {
                            FilledTonalButton(onClick = { vm.ownerUpdateCampaignPriority(c.id, (c.priorityScore + 1).coerceAtMost(10)) }) {
                                Text("${s.priorityLabel} +")
                            }
                        }
                        item {
                            FilledTonalButton(onClick = {
                                vm.ownerUpdateAdCampaignStatus(
                                    c.id,
                                    if (isRunning) AdCampaignStatus.PAUSED else AdCampaignStatus.RUNNING,
                                    adminNote = "Toggled in Ad Campaign Page"
                                )
                            }) { Text(if (isRunning) s.pauseBtn else s.resumeBtn) }
                        }
                        item {
                            OutlinedButton(onClick = {
                                vm.ownerUpdateAdCampaignStatus(c.id, AdCampaignStatus.COMPLETED, adminNote = "Stopped by Owner")
                            }) { Text(s.stopBtn, color = OwnerGoldCrown) }
                        }
                        item {
                            OutlinedButton(onClick = { deleteCandidate = c }) { Text(s.deleteLabel, color = OwnerRedOff) }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var mediaUri by remember { mutableStateOf("") }
        var fileType by remember { mutableStateOf("VIDEO") }
        var adTypeCode by remember { mutableStateOf("SKIPPABLE_VIDEO") }
        var daysStr by remember { mutableStateOf("15") }
        var startDateStr by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
        var budgetStr by remember { mutableStateOf("2500") }
        var selectedCountries by remember { mutableStateOf(setOf("BD")) }
        var selectedChannelId by remember { mutableStateOf("") }
        var selectedVideoId by remember { mutableStateOf("") }
        var launchNow by remember { mutableStateOf(true) }

        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                mediaUri = uri.toString()
                fileType = "IMAGE"
                adTypeCode = "HOME_BANNER"
            }
        }
        val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                mediaUri = uri.toString()
                fileType = "VIDEO"
                adTypeCode = "SKIPPABLE_VIDEO"
            }
        }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(s.createCampaignTitle) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 440.dp)) {
                    item {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(s.campaignNameHint) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("ad_campaign_name_input")
                        )
                    }
                    item { OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(s.campaignDescHint) }, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.weight(1f)
                            ) { Text(s.pickPhotoBtn) }
                            FilledTonalButton(
                                onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                modifier = Modifier.weight(1f)
                            ) { Text(s.pickVideoBtn) }
                        }
                    }
                    item { OutlinedTextField(value = mediaUri, onValueChange = { mediaUri = it }, label = { Text(s.mediaUrlHint) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = daysStr, onValueChange = { daysStr = it.filter(Char::isDigit) }, label = { Text(s.durationDaysHint) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = budgetStr, onValueChange = { budgetStr = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text(s.budgetBdtHint) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    item { OutlinedTextField(value = startDateStr, onValueChange = { startDateStr = it }, label = { Text(s.startDateHint) }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Text(s.targetCountriesLabel, style = MaterialTheme.typography.labelSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(AdCountryOption.entries, key = { it.code }) { cOpt ->
                                val picked = cOpt.code in selectedCountries
                                FilterChip(
                                    selected = picked,
                                    onClick = { selectedCountries = if (picked && selectedCountries.size > 1) selectedCountries - cOpt.code else selectedCountries + cOpt.code },
                                    label = { Text(if (s.isBn) "${cOpt.code} • ${cOpt.nameBn}" else "${cOpt.code} • ${cOpt.nameEn}") }
                                )
                            }
                        }
                    }
                    if (channels.isNotEmpty()) {
                        item {
                            Text(s.targetChannelLabel, style = MaterialTheme.typography.labelSmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(selected = selectedChannelId.isBlank(), onClick = { selectedChannelId = "" }, label = { Text(s.allChannelsOption) })
                                }
                                items(channels.take(10), key = { it.id }) { ch ->
                                    FilterChip(selected = selectedChannelId == ch.id, onClick = { selectedChannelId = ch.id }, label = { Text(ch.name) })
                                }
                            }
                        }
                    }
                    if (videos.isNotEmpty()) {
                        item {
                            Text(s.targetVideoLabel, style = MaterialTheme.typography.labelSmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(selected = selectedVideoId.isBlank(), onClick = { selectedVideoId = "" }, label = { Text(s.allVideosOption) })
                                }
                                items(videos.take(8), key = { it.id }) { vid ->
                                    FilterChip(selected = selectedVideoId == vid.id, onClick = { selectedVideoId = vid.id }, label = { Text(vid.title.take(18)) })
                                }
                            }
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(s.launchNowSwitch, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Switch(checked = launchNow, onCheckedChange = { launchNow = it })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsedStart = runCatching {
                            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(startDateStr.trim())?.time
                        }.getOrNull() ?: System.currentTimeMillis()
                        val chName = channels.firstOrNull { it.id == selectedChannelId }?.name.orEmpty()
                        vm.ownerCreateDirectAdCampaign(
                            campaignName = name,
                            descriptionNote = desc,
                            mediaUri = mediaUri,
                            adFileType = fileType,
                            adTypeCode = adTypeCode,
                            durationDays = daysStr.toIntOrNull() ?: 15,
                            startDateMs = parsedStart,
                            targetCountries = selectedCountries.toList(),
                            targetChannelId = selectedChannelId,
                            targetChannelName = chName,
                            targetVideoId = selectedVideoId,
                            budgetBdt = budgetStr.toDoubleOrNull() ?: 2500.0,
                            launchImmediately = launchNow
                        ) { showCreateDialog = false }
                    },
                    modifier = Modifier.testTag("ad_campaign_dialog_submit_btn")
                ) { Text(s.createCampaignConfirm) }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text(s.cancelBtn) } }
        )
    }

    previewCampaign?.let { c ->
        AlertDialog(
            onDismissRequest = { previewCampaign = null },
            title = { Text(c.adVideoTitle.ifBlank { c.companyName }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (c.adFileType == "IMAGE" && c.adVideoUri.isNotBlank()) {
                        AsyncImage(model = c.adVideoUri, contentDescription = c.adVideoTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(10.dp)))
                    } else if (c.adVideoUri.isNotBlank()) {
                        TuboxMedia3Player(mediaUri = c.adVideoUri, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f), autoPlay = false)
                    }
                    Text("${c.placementSlotsCsv} | ${c.targetCountriesCsv}")
                }
            },
            confirmButton = { TextButton(onClick = { previewCampaign = null }) { Text(s.cancelBtn) } }
        )
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(s.deleteLabel) },
            text = { Text("${target.companyName} (${target.id})") },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerDeleteAdCampaign(target.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OwnerRedOff)
                ) { Text(s.deleteLabel) }
            },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text(s.cancelBtn) } }
        )
    }
}

@Composable
fun OwnerAdReportsFullPage(
    vm: TuboxViewModel,
    s: AdMgmtStrings,
    campaigns: List<AdCampaignEntity>,
    packages: List<AdPackageEntity>,
    metrics: List<AdDailyMetricEntity>,
    snapshot: OwnerIntelligenceSnapshot
) {
    val context = LocalContext.current
    var selectedViewTab by remember { mutableIntStateOf(0) } // 0=Summary, 1=Detailed, 2=Timeline
    var selectedPeriod by remember { mutableStateOf(AdReportPeriod.MONTHLY) }

    val summary = remember(campaigns, packages, metrics, selectedPeriod) {
        vm.repository.adEngine.buildOwnerAdRevenueSummary(campaigns, packages, metrics, selectedPeriod)
    }
    val ctrPct = if (summary.totalImpressions > 0L) (summary.totalClicks * 100.0 / summary.totalImpressions.toDouble()) else 0.0
    val chartPoints = remember(summary.periodBreakdown, snapshot.timeSeries) {
        val rows = summary.periodBreakdown.take(12).reversed().map {
            ViewTimeSeriesPoint(label = it.periodLabel.takeLast(5), views = it.impressions, watchSeconds = it.displayedSeconds)
        }
        if (rows.isNotEmpty()) rows else snapshot.timeSeries.takeLast(10)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .testTag("ad_mgmt_page_reports"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to s.summaryTab, 1 to s.detailedTab, 2 to s.timelineTab).forEach { (idx, label) ->
                    FilterChip(
                        selected = selectedViewTab == idx,
                        onClick = { selectedViewTab = idx },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f).testTag("ad_report_view_tab_$idx")
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdReportPeriod.entries, key = { it.code }) { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = { Text(s.periodLabel(period)) },
                        modifier = Modifier.testTag("ad_report_period_${period.code}")
                    )
                }
            }
        }

        when (selectedViewTab) {
            0 -> {
                item {
                    OwnerGlowCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(s.totalImpressions, color = OwnerTextMuted, fontSize = 12.sp)
                                Text(formatCompactOwner(summary.totalImpressions), color = OwnerTextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(30.dp))
                        }
                    }
                }
                item {
                    OwnerGlowCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("${s.totalClicks} (${s.ctrLabel} ${"%.1f".format(ctrPct)}%)", color = OwnerTextMuted, fontSize = 12.sp)
                                Text(formatCompactOwner(summary.totalClicks), color = OwnerGreenActive, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Icon(Icons.Filled.AdsClick, contentDescription = null, tint = OwnerGreenActive, modifier = Modifier.size(30.dp))
                        }
                    }
                }
                item {
                    OwnerGlowCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(s.totalRevenue, color = OwnerTextMuted, fontSize = 12.sp)
                                Text("৳${"%.2f".format(summary.verifiedRevenueBdt)}", color = OwnerGoldCrown, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                                Text("${s.totalSpend}: ৳${"%.2f".format(summary.totalSpendBdt)} • ${s.pendingRevLabel}: ৳${"%.0f".format(summary.pendingRevenueBdt)}", color = OwnerTextMuted, fontSize = 11.sp)
                            }
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = OwnerGoldCrown, modifier = Modifier.size(30.dp))
                        }
                    }
                }
                item {
                    OwnerGlowCard {
                        OwnerBezierLineChart(points = chartPoints)
                    }
                }
            }

            1 -> {
                item { Text(s.countryBreakdownTitle, color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                if (summary.countryBreakdown.isEmpty()) {
                    item { OwnerGlowCard { Text(s.noDataYet, color = OwnerTextMuted) } }
                } else {
                    items(summary.countryBreakdown, key = { "country_${it.countryCode}" }) { row ->
                        OwnerGlowCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${row.countryCode} • ${if (s.isBn) row.countryNameBn else row.countryNameEn}", color = OwnerTextPrimary, fontWeight = FontWeight.Bold)
                                Text("৳${"%.0f".format(row.revenueBdt)}", color = OwnerGreenActive, fontWeight = FontWeight.Bold)
                            }
                            Text("${row.campaignsCount} ads • ${row.impressions} imp • ${row.clicks} clicks", color = OwnerTextMuted, fontSize = 11.sp)
                        }
                    }
                }

                item { Text(s.advertiserBreakdownTitle, color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                items(summary.advertiserBreakdown, key = { "adv_${it.userId}" }) { row ->
                    OwnerGlowCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(row.advertiserName, color = OwnerTextPrimary, fontWeight = FontWeight.Bold)
                            Text("৳${"%.0f".format(row.totalSpendBdt)}", color = OwnerGoldCrown, fontWeight = FontWeight.Bold)
                        }
                        Text("${row.campaignsCount} campaigns • ${row.impressionsServed} impressions", color = OwnerTextMuted, fontSize = 11.sp)
                    }
                }

                item { Text(s.packageBreakdownTitle, color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                items(summary.packageBreakdown, key = { "pkg_${it.packageId}" }) { row ->
                    OwnerGlowCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(row.packageName, color = OwnerTextPrimary, fontWeight = FontWeight.Bold)
                            Text("৳${"%.0f".format(row.revenueBdt)}", color = OwnerCyanNeon, fontWeight = FontWeight.Bold)
                        }
                        Text("${row.campaignsCount} campaigns", color = OwnerTextMuted, fontSize = 11.sp)
                    }
                }
            }

            2 -> {
                if (summary.periodBreakdown.isEmpty()) {
                    item { OwnerGlowCard { Text(s.noDataYet, color = OwnerTextMuted) } }
                } else {
                    items(summary.periodBreakdown, key = { "period_${it.periodKey}" }) { row ->
                        OwnerGlowCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(row.periodLabel, color = OwnerTextPrimary, fontWeight = FontWeight.Bold)
                                Text("৳${"%.2f".format(row.revenueBdt)}", color = OwnerGreenActive, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "${row.impressions} imp • ${row.clicks} clicks • ${row.completedViews} completed • ${row.skips} skips",
                                color = OwnerTextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                item { Text(s.campaignBreakdownTitle, color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                items(campaigns, key = { "rep_camp_${it.id}" }) { c ->
                    OwnerGlowCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(c.adVideoTitle.ifBlank { c.companyName }, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("৳${"%.0f".format(c.totalPriceBdt)}", color = OwnerGoldCrown, fontWeight = FontWeight.Bold)
                        }
                        Text("${c.impressionsServed} imp • ${c.clicksCount} clicks • ${c.completedViews} completed • ${c.skipsCount} skips", color = OwnerTextMuted, fontSize = 11.sp)
                    }
                }
            }
        }

        item {
            Button(
                onClick = {
                    vm.exportOwnerAdReportCsv(context, summary, campaigns) { uri ->
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(intent, s.downloadCsvBtn)) }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("ad_report_download_csv_btn")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.downloadCsvBtn, fontWeight = FontWeight.Bold)
            }
        }
    }
}
