package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.*
import com.example.localization.OwnerShortsLocalization
import com.example.localization.OwnerShortsUiStrings
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatShortDate(ms: Long): String =
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(ms))

/**
 * PART 3 & PART 5:
 * Shorts Advertisement Control (Full Screen Shorts Video Ad Rules) + ১০টি Advertisement Format Control
 */
@Composable
fun OwnerShortsAdControlAndFormatsPage(
    config: ShortsSystemConfigEntity,
    platformAdsEnabled: Boolean,
    isBn: Boolean,
    strings: OwnerShortsUiStrings,
    onUpdateConfig: (ShortsSystemConfigEntity, String, String) -> Unit
) {
    var intervalText by remember(config.fullScreenAdAfterShortsCount) { mutableStateOf(config.fullScreenAdAfterShortsCount.toString()) }
    var durationText by remember(config.fullScreenAdDefaultDurationSec) { mutableStateOf(config.fullScreenAdDefaultDurationSec.toString()) }
    var skipText by remember(config.fullScreenAdSkipAfterSec) { mutableStateOf(config.fullScreenAdSkipAfterSec.toString()) }
    var repeatText by remember(config.sameAdMaxRepeatPerSession) { mutableStateOf(config.sameAdMaxRepeatPerSession.toString()) }
    var dailyCapText by remember(config.maxAdsPerUserPerDay) { mutableStateOf(config.maxAdsPerUserPerDay.toString()) }
    var startHourText by remember(config.adShowStartHour) { mutableStateOf(config.adShowStartHour.toString()) }
    var endHourText by remember(config.adShowEndHour) { mutableStateOf(config.adShowEndHour.toString()) }
    var countriesCsv by remember(config.adAllowedCountriesCsv) { mutableStateOf(config.adAllowedCountriesCsv) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!platformAdsEnabled) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth(), borderColor = OwnerRedOff) {
                    Text(
                        text = if (isBn) "সতর্কতা: গ্লোবাল Ads সিস্টেম বন্ধ আছে (Platform Config)। বিজ্ঞাপন দেখাতে গ্লোবাল Ads চালু করুন।"
                        else "Notice: Global Ads switch is currently OFF in Platform Settings.",
                        color = OwnerRedOff,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // PART 3: Full Screen Shorts Video Ad Control
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "ফুল স্ক্রিন শর্টস ভিডিও বিজ্ঞাপন নিয়ন্ত্রণ" else "Full Screen Shorts Video Ad Control",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Text(
                    text = if (isBn) "কতগুলো Shorts ভিডিও দেখার পর Full Screen বিজ্ঞাপন আসবে (মালিক নির্ধারিত):"
                    else "Show Full Screen Video Ad after every N Shorts viewed:",
                    color = OwnerTextMuted,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(3, 5, 7, 10).forEach { preset ->
                        FilterChip(
                            selected = intervalText.toIntOrNull() == preset,
                            onClick = { intervalText = preset.toString() },
                            label = { Text(if (isBn) "$preset টি শর্টস" else "$preset Shorts") },
                            modifier = Modifier.testTag("ad_interval_preset_$preset")
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = intervalText,
                        onValueChange = { intervalText = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "কত শর্টস পর" else "After N Shorts") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("ad_interval_custom_input")
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "সময় (সে.)" else "Duration (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = skipText,
                        onValueChange = { skipText = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "স্কিপ (সে.)" else "Skip After (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = repeatText,
                        onValueChange = { repeatText = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "সেশন পুনরাবৃত্তি" else "Max Repeat/Session") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dailyCapText,
                        onValueChange = { dailyCapText = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "দৈনিক সর্বোচ্চ/ইউজার" else "Max Ads/User/Day") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startHourText,
                        onValueChange = { startHourText = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "শুরু ঘণ্টা (0-23)" else "Start Hour (0-23)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHourText,
                        onValueChange = { endHourText = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "শেষ ঘণ্টা (0-23)" else "End Hour (0-23)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = countriesCsv,
                    onValueChange = { countriesCsv = it },
                    label = { Text(if (isBn) "অনুমোদিত দেশসমূহ (CSV)" else "Allowed Countries (CSV)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (isBn) "চ্যানেল বিজ্ঞাপন মোড:" else "Channel Advertisement Mode:",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = config.adAllowedChannelMode == "ASSIGNED_ONLY",
                        onClick = {
                            onUpdateConfig(
                                config.copy(adAllowedChannelMode = "ASSIGNED_ONLY"),
                                "চ্যানেল মোড: শুধুমাত্র মালিক নির্ধারিত চ্যানেল",
                                "Channel Mode: Assigned Channels Only"
                            )
                        },
                        label = { Text(if (isBn) "শুধু নির্ধারিত চ্যানেল ✓" else "Assigned Channels Only ✓", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = config.adAllowedChannelMode == "ALL_APPROVED",
                        onClick = {
                            onUpdateConfig(
                                config.copy(adAllowedChannelMode = "ALL_APPROVED"),
                                "চ্যানেল মোড: সব অনুমোদিত চ্যানেল",
                                "Channel Mode: All Approved Channels"
                            )
                        },
                        label = { Text(if (isBn) "সব অনুমোদিত চ্যানেল" else "All Approved", fontSize = 11.sp) }
                    )
                }

                Button(
                    onClick = {
                        onUpdateConfig(
                            config.copy(
                                fullScreenAdAfterShortsCount = (intervalText.toIntOrNull() ?: 5).coerceAtLeast(1),
                                fullScreenAdDefaultDurationSec = (durationText.toIntOrNull() ?: 15).coerceIn(5, 120),
                                fullScreenAdSkipAfterSec = (skipText.toIntOrNull() ?: 5).coerceIn(1, 60),
                                sameAdMaxRepeatPerSession = (repeatText.toIntOrNull() ?: 2).coerceIn(1, 20),
                                maxAdsPerUserPerDay = (dailyCapText.toIntOrNull() ?: 20).coerceIn(1, 200),
                                adShowStartHour = (startHourText.toIntOrNull() ?: 0).coerceIn(0, 23),
                                adShowEndHour = (endHourText.toIntOrNull() ?: 23).coerceIn(0, 23),
                                adAllowedCountriesCsv = countriesCsv.ifBlank { "ALL,BD" }
                            ),
                            "ফুল স্ক্রিন শর্টস বিজ্ঞাপন সেটিংস সংরক্ষিত",
                            "Saved Full Screen Shorts Ad settings"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OwnerBlueNeon),
                    modifier = Modifier.fillMaxWidth().testTag("save_fullscreen_ad_control_btn")
                ) {
                    Text(strings.saveBtn)
                }
            }
        }

        // PART 5: 10 Advertisement Formats
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "বিজ্ঞাপনের ধরন নিয়ন্ত্রণ (১০টি ফরম্যাট)" else "Advertisement Format Control (10 Formats)",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerShortsLocalization.adFormatCatalog.forEach { (code, titleBn, titleEn) ->
                        val enabled = config.isFormatEnabled(code)
                        OwnerGreenRedToggleRow(
                            title = if (isBn) titleBn else titleEn,
                            subtitle = code,
                            icon = Icons.Filled.Campaign,
                            iconTint = if (enabled) OwnerGreenActive else OwnerRedOff,
                            checked = enabled,
                            isBn = isBn,
                            testTag = "ad_format_toggle_$code"
                        ) { nextVal ->
                            val updatedCfg = when (code) {
                                "FULL_SCREEN_VIDEO" -> config.copy(fmtFullScreenVideoAd = nextVal)
                                "SKIPPABLE" -> config.copy(fmtSkippableAd = nextVal)
                                "NON_SKIPPABLE" -> config.copy(fmtNonSkippableAd = nextVal)
                                "SPONSORED_SHORTS" -> config.copy(fmtSponsoredShorts = nextVal)
                                "OVERLAY_AD" -> config.copy(fmtOverlayAd = nextVal)
                                "BOTTOM_BANNER" -> config.copy(fmtBottomBannerAd = nextVal)
                                "PRODUCT_AD" -> config.copy(fmtProductAd = nextVal)
                                "INTERACTIVE_AD" -> config.copy(fmtInteractiveAd = nextVal)
                                "APP_INSTALL_AD" -> config.copy(fmtAppInstallAd = nextVal)
                                "BRAND_PROMOTION" -> config.copy(fmtBrandPromotionAd = nextVal)
                                else -> config
                            }
                            onUpdateConfig(updatedCfg, "$titleBn ${if (nextVal) "চালু" else "বন্ধ"}", "$titleEn turned ${if (nextVal) "ON" else "OFF"}")
                        }
                    }
                }
            }
        }
    }
}

/**
 * PART 2: Advertisement Video Library
 */
@Composable
fun OwnerShortsAdVideoLibraryPage(
    adsLibrary: List<ShortsAdLibraryEntity>,
    channels: List<ChannelEntity>,
    isBn: Boolean,
    strings: OwnerShortsUiStrings,
    onSaveAd: (ShortsAdLibraryEntity, Boolean, (Boolean) -> Unit) -> Unit,
    onSetStatus: (String, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var editingAd by remember { mutableStateOf<ShortsAdLibraryEntity?>(null) }
    var showAddOrEditDialog by remember { mutableStateOf(false) }
    var previewAd by remember { mutableStateOf<ShortsAdLibraryEntity?>(null) }

    val filtered = remember(adsLibrary, searchQuery, statusFilter) {
        adsLibrary.filter { ad ->
            val matchStatus = statusFilter == "ALL" || ad.status.equals(statusFilter, ignoreCase = true)
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isEmpty() ||
                ad.name.lowercase().contains(q) ||
                ad.id.lowercase().contains(q) ||
                ad.advertiserName.lowercase().contains(q)
            matchStatus && matchQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "বিজ্ঞাপন ভিডিও লাইব্রেরি" else "Advertisement Video Library",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = strings.ownerApprovalGateMsg,
                            color = OwnerCyanNeon,
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = {
                            editingAd = null
                            showAddOrEditDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OwnerBlueNeon),
                        modifier = Modifier.testTag("add_new_shorts_ad_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addNewBtn, fontSize = 12.sp)
                    }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchHint, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL", "PENDING_APPROVAL", "APPROVED", "PUBLISHED", "PAUSED", "DISABLED", "ARCHIVED").forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = st },
                            label = {
                                Text(
                                    if (st == "ALL") strings.allFilterLabel else OwnerShortsLocalization.adStatusLabel(st, isBn),
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(strings.noDataFound, color = OwnerTextMuted, fontSize = 13.sp)
                }
            }
        } else {
            items(filtered, key = { it.id }) { ad ->
                val isLive = ad.status == "PUBLISHED" && ad.ownerApproved
                OwnerGlowCard(
                    modifier = Modifier.fillMaxWidth().testTag("shorts_ad_card_${ad.id}"),
                    borderColor = when {
                        isLive -> OwnerGreenActive.copy(alpha = 0.7f)
                        ad.status == "ARCHIVED" || ad.status == "DISABLED" -> OwnerRedOff.copy(alpha = 0.6f)
                        else -> OwnerBorderBlue
                    }
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ad.name, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${ad.advertiserName} • ID: ${ad.id}", color = OwnerTextMuted, fontSize = 11.sp)
                        }
                        Surface(
                            color = when (ad.status) {
                                "PUBLISHED" -> OwnerGreenActive
                                "APPROVED" -> OwnerBlueNeon
                                "PAUSED" -> Color(0xFFF59E0B)
                                "DISABLED", "ARCHIVED" -> OwnerRedOff
                                else -> OwnerPurpleNeon
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = OwnerShortsLocalization.adStatusLabel(ad.status, isBn),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "${OwnerShortsLocalization.formatLabel(ad.adFormatCode, isBn)} • ${ad.durationSeconds}s • ${ad.targetCountriesCsv}",
                        color = OwnerCyanNeon,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "${formatShortDate(ad.startDateMs)} → ${formatShortDate(ad.endDateMs)} | Imp: ${ad.impressionsCount} • Skip: ${ad.skipsCount} • Click: ${ad.clicksCount}",
                        color = OwnerTextMuted,
                        fontSize = 11.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OwnerAiTickBadge(allowed = ad.ownerApproved)
                        Text(
                            text = if (ad.ownerApproved) (if (isBn) "মালিক অনুমোদিত" else "Owner Approved")
                            else (if (isBn) "মালিকের অনুমোদন বাকি" else "Needs Owner Approval"),
                            color = if (ad.ownerApproved) OwnerGreenActive else OwnerRedOff,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Action Buttons Row (Preview, Edit, Approve, Publish, Pause, Disable, Archive)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(onClick = { previewAd = ad }) { Text(strings.previewBtn, fontSize = 11.sp) }
                        OutlinedButton(onClick = {
                            editingAd = ad
                            showAddOrEditDialog = true
                        }) { Text(strings.editBtn, fontSize = 11.sp) }

                        if (!ad.ownerApproved) {
                            Button(
                                onClick = { onSetStatus(ad.id, "APPROVED") },
                                colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive)
                            ) { Text(strings.approveBtn, fontSize = 11.sp) }
                        }
                        if (ad.status != "PUBLISHED" && ad.status != "ARCHIVED") {
                            Button(
                                onClick = { onSetStatus(ad.id, "PUBLISHED") },
                                colors = ButtonDefaults.buttonColors(containerColor = OwnerBlueNeon)
                            ) { Text(strings.publishBtn, fontSize = 11.sp) }
                        }
                        if (ad.status == "PUBLISHED") {
                            OutlinedButton(onClick = { onSetStatus(ad.id, "PAUSED") }) { Text(strings.pauseBtn, fontSize = 11.sp) }
                        } else if (ad.status == "PAUSED") {
                            OutlinedButton(onClick = { onSetStatus(ad.id, "PUBLISHED") }) { Text(strings.resumeBtn, fontSize = 11.sp) }
                        }
                        if (ad.status != "DISABLED" && ad.status != "ARCHIVED") {
                            OutlinedButton(onClick = { onSetStatus(ad.id, "DISABLED") }) { Text(strings.disableBtn, fontSize = 11.sp) }
                        } else if (ad.status == "DISABLED") {
                            OutlinedButton(onClick = { onSetStatus(ad.id, "APPROVED") }) { Text(strings.enableBtn, fontSize = 11.sp) }
                        }
                        if (ad.status != "ARCHIVED") {
                            OutlinedButton(onClick = { onSetStatus(ad.id, "ARCHIVED") }) { Text(strings.archiveBtn, fontSize = 11.sp) }
                        } else {
                            OutlinedButton(onClick = { onSetStatus(ad.id, "APPROVED") }) { Text(strings.restoreBtn, fontSize = 11.sp) }
                        }
                    }
                }
            }
        }
    }

    if (showAddOrEditDialog) {
        AddOrEditShortsAdDialog(
            initial = editingAd,
            channels = channels,
            isBn = isBn,
            strings = strings,
            onDismiss = { showAddOrEditDialog = false },
            onSave = { ad, uploadCloud ->
                onSaveAd(ad, uploadCloud) { ok ->
                    if (ok) showAddOrEditDialog = false
                }
            }
        )
    }

    previewAd?.let { ad ->
        AlertDialog(
            onDismissRequest = { previewAd = null },
            title = { Text("${strings.previewBtn}: ${ad.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ad.videoUri.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        runCatching {
                                            setVideoURI(Uri.parse(ad.videoUri))
                                            setOnPreparedListener { mp ->
                                                mp.isLooping = true
                                                start()
                                            }
                                            setOnErrorListener { _, _, _ -> true }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Text("${ad.advertiserName} • ${ad.durationSeconds}s", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (ad.description.isNotBlank()) Text(ad.description, fontSize = 12.sp)
                    Text("CTA: ${ad.ctaLabel} ${ad.ctaUrl}", fontSize = 11.sp, color = Color.Gray)
                }
            },
            confirmButton = {
                TextButton(onClick = { previewAd = null }) { Text(if (isBn) "বন্ধ করুন" else "Close") }
            }
        )
    }
}

/**
 * PART 4: Channel-Wise Advertisement Assignment
 */
@Composable
fun OwnerShortsChannelAdAssignmentPage(
    adsLibrary: List<ShortsAdLibraryEntity>,
    channels: List<ChannelEntity>,
    assignments: List<ShortsChannelAdAssignmentEntity>,
    isBn: Boolean,
    strings: OwnerShortsUiStrings,
    onAssign: (String, List<String>, String, Int, Int, Long, Long, (Boolean) -> Unit) -> Unit,
    onUpdateAssignment: (ShortsChannelAdAssignmentEntity) -> Unit,
    onRemoveAssignment: (String) -> Unit
) {
    var searchChannelQuery by remember { mutableStateOf("") }
    var countryFilter by remember { mutableStateOf("ALL") }
    var showAssignDialog by remember { mutableStateOf(false) }
    var editingAssignment by remember { mutableStateOf<ShortsChannelAdAssignmentEntity?>(null) }

    val adsById = remember(adsLibrary) { adsLibrary.associateBy { it.id } }
    val filteredAssignments = remember(assignments, searchChannelQuery, countryFilter) {
        assignments.filter { asg ->
            val q = searchChannelQuery.trim().lowercase()
            val matchQ = q.isEmpty() ||
                asg.channelNameSnapshot.lowercase().contains(q) ||
                asg.channelId.lowercase().contains(q) ||
                asg.channelCategorySnapshot.lowercase().contains(q)
            val matchCountry = countryFilter == "ALL" ||
                asg.channelCountrySnapshot.uppercase().contains(countryFilter)
            matchQ && matchCountry
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "চ্যানেল-ভিত্তিক বিজ্ঞাপন বরাদ্দ" else "Channel Advertisement Assignment",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (isBn) "শুধুমাত্র মালিক অনুমোদিত ও নির্ধারিত চ্যানেলেই বিজ্ঞাপন দেখাবে।"
                            else "Ads show strictly on Owner-assigned channels unless changed.",
                            color = OwnerCyanNeon,
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = { showAssignDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = OwnerBlueNeon),
                        modifier = Modifier.testTag("open_assign_ad_dialog_btn")
                    ) {
                        Icon(Icons.Filled.AddLink, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "বরাদ্দ করুন" else "Assign", fontSize = 12.sp)
                    }
                }
                OutlinedTextField(
                    value = searchChannelQuery,
                    onValueChange = { searchChannelQuery = it },
                    placeholder = { Text(if (isBn) "চ্যানেলের নাম, ID বা ক্যাটাগরি..." else "Search channel name, ID or category...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL", "BANGLADESH", "BD", "INTERNATIONAL", "IN", "US").forEach { c ->
                        FilterChip(
                            selected = countryFilter == c,
                            onClick = { countryFilter = c },
                            label = { Text(c, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        if (filteredAssignments.isEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(strings.noDataFound, color = OwnerTextMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(filteredAssignments, key = { it.id }) { asg ->
                val ad = adsById[asg.adId]
                OwnerGlowCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (asg.isEnabled && asg.status == "ACTIVE") OwnerGreenActive.copy(alpha = 0.6f) else OwnerRedOff.copy(alpha = 0.6f)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(asg.channelNameSnapshot, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("ID: ${asg.channelId} • ${asg.channelCategorySnapshot} • ${asg.channelCountrySnapshot}", color = OwnerTextMuted, fontSize = 11.sp)
                        }
                        OwnerPillSwitch(
                            checked = asg.isEnabled && asg.status == "ACTIVE",
                            onCheckedChange = { enable ->
                                onUpdateAssignment(asg.copy(isEnabled = enable, status = if (enable) "ACTIVE" else "PAUSED"))
                            },
                            onText = if (isBn) "চালু" else "ON",
                            offText = if (isBn) "বিরতি" else "PAUSED",
                            tag = "assignment_switch_${asg.id}"
                        )
                    }
                    Text(
                        text = (if (isBn) "বিজ্ঞাপন: " else "Ad: ") + (ad?.name ?: asg.adId),
                        color = OwnerCyanNeon,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "${OwnerShortsLocalization.formatLabel(asg.placementFormatCode, isBn)} • ${if (isBn) "প্রতি ${asg.frequencyAfterShorts} শর্টস পর" else "Every ${asg.frequencyAfterShorts} Shorts"} • ${formatShortDate(asg.startDateMs)}–${formatShortDate(asg.endDateMs)}",
                        color = OwnerTextMuted,
                        fontSize = 11.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editingAssignment = asg }) {
                            Text(strings.editBtn, fontSize = 11.sp)
                        }
                        OutlinedButton(
                            onClick = { onRemoveAssignment(asg.id) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = OwnerRedOff)
                        ) {
                            Text(if (isBn) "অপসারণ" else "Remove", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }

    if (showAssignDialog) {
        AssignAdToChannelsDialog(
            adsLibrary = adsLibrary,
            channels = channels,
            isBn = isBn,
            onDismiss = { showAssignDialog = false },
            onAssign = { adId, chIds, fmt, freq, maxDaily, startMs, endMs ->
                onAssign(adId, chIds, fmt, freq, maxDaily, startMs, endMs) { ok ->
                    if (ok) showAssignDialog = false
                }
            }
        )
    }

    editingAssignment?.let { asg ->
        var freq by remember(asg.id) { mutableStateOf(asg.frequencyAfterShorts.toString()) }
        var daily by remember(asg.id) { mutableStateOf(asg.maxDailyShows.toString()) }
        AlertDialog(
            onDismissRequest = { editingAssignment = null },
            title = { Text(if (isBn) "বরাদ্দ সম্পাদনা: ${asg.channelNameSnapshot}" else "Edit Assignment: ${asg.channelNameSnapshot}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = freq,
                        onValueChange = { freq = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "কত শর্টস পর বিজ্ঞাপন" else "Frequency (After N Shorts)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = daily,
                        onValueChange = { daily = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "দৈনিক সর্বোচ্চ প্রদর্শন" else "Max Daily Shows") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateAssignment(
                        asg.copy(
                            frequencyAfterShorts = freq.toIntOrNull() ?: asg.frequencyAfterShorts,
                            maxDailyShows = daily.toIntOrNull() ?: asg.maxDailyShows
                        )
                    )
                    editingAssignment = null
                }) { Text(strings.saveBtn) }
            },
            dismissButton = { TextButton(onClick = { editingAssignment = null }) { Text(strings.cancelBtn) } }
        )
    }
}

/**
 * PART 1 (Section 11): Advertisement Schedule Overview & Quick Hour/Date Controls
 */
@Composable
fun OwnerShortsAdSchedulePage(
    config: ShortsSystemConfigEntity,
    adsLibrary: List<ShortsAdLibraryEntity>,
    assignments: List<ShortsChannelAdAssignmentEntity>,
    isBn: Boolean,
    strings: OwnerShortsUiStrings,
    onUpdateConfig: (ShortsSystemConfigEntity, String, String) -> Unit,
    onUpdateAssignment: (ShortsChannelAdAssignmentEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "বিজ্ঞাপন সময়সূচি (Advertisement Schedule)" else "Advertisement Schedule",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Text(
                    text = if (isBn) "সক্রিয় ঘণ্টা: ${config.adShowStartHour}:00 – ${config.adShowEndHour}:59 | বিরতি: প্রতি ${config.fullScreenAdAfterShortsCount} টি শর্টস"
                    else "Active Hours: ${config.adShowStartHour}:00 – ${config.adShowEndHour}:59 | Interval: Every ${config.fullScreenAdAfterShortsCount} Shorts",
                    color = OwnerCyanNeon,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        onUpdateConfig(config.copy(adShowStartHour = 0, adShowEndHour = 23), "২৪ ঘণ্টা বিজ্ঞাপন সময়সূচি সেট", "Set 24-hour ad schedule")
                    }) { Text(if (isBn) "২৪ ঘণ্টা" else "24 Hours", fontSize = 11.sp) }
                    OutlinedButton(onClick = {
                        onUpdateConfig(config.copy(adShowStartHour = 8, adShowEndHour = 23), "সকাল ৮টা–রাত ১১টা সময়সূচি সেট", "Set 8AM–11PM schedule")
                    }) { Text("08:00–23:59", fontSize = 11.sp) }
                }
            }
        }
        items(assignments, key = { it.id }) { asg ->
            val adName = adsLibrary.firstOrNull { it.id == asg.adId }?.name ?: asg.adId
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("$adName → ${asg.channelNameSnapshot}", color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("${formatShortDate(asg.startDateMs)} → ${formatShortDate(asg.endDateMs)}", color = OwnerTextMuted, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = {
                        onUpdateAssignment(asg.copy(endDateMs = asg.endDateMs + 7L * 86_400_000L))
                    }) {
                        Text(if (isBn) "+৭ দিন" else "+7 Days", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddOrEditShortsAdDialog(
    initial: ShortsAdLibraryEntity?,
    channels: List<ChannelEntity>,
    isBn: Boolean,
    strings: OwnerShortsUiStrings,
    onDismiss: () -> Unit,
    onSave: (ShortsAdLibraryEntity, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var advertiser by remember { mutableStateOf(initial?.advertiserName ?: "") }
    var videoUri by remember { mutableStateOf(initial?.videoUri ?: "") }
    var thumbnailUri by remember { mutableStateOf(initial?.thumbnailUri ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "General") }
    var duration by remember { mutableStateOf((initial?.durationSeconds ?: 15).toString()) }
    var skipAfter by remember { mutableStateOf((initial?.skipAfterSeconds ?: 5).toString()) }
    var formatCode by remember { mutableStateOf(initial?.adFormatCode ?: "FULL_SCREEN_VIDEO") }
    var countriesCsv by remember { mutableStateOf(initial?.targetCountriesCsv ?: "ALL,BD") }
    var targetChannelCsv by remember { mutableStateOf(initial?.targetChannelIdsCsv ?: "") }
    var ctaLabel by remember { mutableStateOf(initial?.ctaLabel ?: "Learn More") }
    var ctaUrl by remember { mutableStateOf(initial?.ctaUrl ?: "") }
    var isPaidAd by remember { mutableStateOf(initial?.isPaidAd ?: false) }
    var paymentVerified by remember { mutableStateOf(initial?.paymentVerified ?: true) }
    var copyrightVerified by remember { mutableStateOf(initial?.copyrightVerified ?: true) }
    var policyVerified by remember { mutableStateOf(initial?.policyVerified ?: true) }
    var uploadToCloud by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) videoUri = uri.toString()
    }
    val thumbPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) thumbnailUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) (if (isBn) "নতুন বিজ্ঞাপন যোগ করুন" else "Add New Advertisement") else (if (isBn) "বিজ্ঞাপন সম্পাদনা" else "Edit Advertisement")) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (isBn) "বিজ্ঞাপনের নাম *" else "Ad Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = advertiser, onValueChange = { advertiser = it }, label = { Text(if (isBn) "বিজ্ঞাপনদাতা / কোম্পানি *" else "Advertiser / Company *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isBn) "ভিডিও নির্বাচন" else "Pick Video", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = { thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isBn) "থাম্বনেইল" else "Pick Thumb", fontSize = 11.sp) }
                    }
                    OutlinedTextField(value = videoUri, onValueChange = { videoUri = it }, label = { Text(if (isBn) "ভিডিও URI / URL *" else "Ad Video URI / URL *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(if (isBn) "বিবরণ" else "Description") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(if (isBn) "ক্যাটাগরি" else "Category") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = duration, onValueChange = { duration = it.filter(Char::isDigit) }, label = { Text(if (isBn) "সময়(সে.)" else "Sec") }, singleLine = true, modifier = Modifier.weight(0.7f))
                        OutlinedTextField(value = skipAfter, onValueChange = { skipAfter = it.filter(Char::isDigit) }, label = { Text(if (isBn) "স্কিপ(সে.)" else "Skip(s)") }, singleLine = true, modifier = Modifier.weight(0.7f))
                    }
                    OutlinedTextField(value = countriesCsv, onValueChange = { countriesCsv = it }, label = { Text(if (isBn) "টার্গেট দেশ (CSV)" else "Target Country (CSV)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ctaLabel, onValueChange = { ctaLabel = it }, label = { Text("CTA Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ctaUrl, onValueChange = { ctaUrl = it }, label = { Text("CTA URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Text(if (isBn) "বিজ্ঞাপনের ধরন:" else "Ad Format:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OwnerShortsLocalization.adFormatCatalog.forEach { (code, bn, en) ->
                            FilterChip(
                                selected = formatCode == code,
                                onClick = { formatCode = code },
                                label = { Text(if (isBn) bn else en, fontSize = 10.sp) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isPaidAd, onCheckedChange = { isPaidAd = it })
                        Text(if (isBn) "পেইড বিজ্ঞাপন" else "Paid Ad", fontSize = 12.sp)
                        Spacer(Modifier.width(8.dp))
                        Checkbox(checked = paymentVerified, onCheckedChange = { paymentVerified = it })
                        Text(if (isBn) "পেমেন্ট যাচাইকৃত" else "Payment Verified", fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = copyrightVerified && policyVerified, onCheckedChange = {
                            copyrightVerified = it; policyVerified = it
                        })
                        Text(if (isBn) "কপিরাইট ও নীতিমালা যাচাইকৃত" else "Copyright & Policy Verified", fontSize = 12.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = uploadToCloud, onCheckedChange = { uploadToCloud = it })
                        Text(if (isBn) "ক্লাউড স্টোরেজে আপলোড চেষ্টা করুন" else "Upload local video to Cloud Storage", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    val entity = (initial ?: ShortsAdLibraryEntity(
                        id = "",
                        name = name,
                        advertiserName = advertiser,
                        videoUri = videoUri,
                        startDateMs = now,
                        endDateMs = now + 30L * 86_400_000L
                    )).copy(
                        name = name,
                        advertiserName = advertiser,
                        videoUri = videoUri,
                        thumbnailUri = thumbnailUri,
                        description = description,
                        category = category,
                        durationSeconds = duration.toIntOrNull() ?: 15,
                        skipAfterSeconds = skipAfter.toIntOrNull() ?: 5,
                        adFormatCode = formatCode,
                        targetCountriesCsv = countriesCsv,
                        targetChannelIdsCsv = targetChannelCsv,
                        isPaidAd = isPaidAd,
                        paymentVerified = paymentVerified,
                        copyrightVerified = copyrightVerified,
                        policyVerified = policyVerified,
                        ctaLabel = ctaLabel,
                        ctaUrl = ctaUrl
                    )
                    onSave(entity, uploadToCloud)
                }
            ) { Text(strings.saveBtn) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelBtn) }
        }
    )
}

@Composable
private fun AssignAdToChannelsDialog(
    adsLibrary: List<ShortsAdLibraryEntity>,
    channels: List<ChannelEntity>,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onAssign: (String, List<String>, String, Int, Int, Long, Long) -> Unit
) {
    var selectedAdId by remember { mutableStateOf(adsLibrary.firstOrNull()?.id ?: "") }
    var selectedChannelIds by remember { mutableStateOf(setOf<String>()) }
    var placementFormat by remember { mutableStateOf("FULL_SCREEN_VIDEO") }
    var frequencyText by remember { mutableStateOf("5") }
    var maxDailyText by remember { mutableStateOf("10") }
    var durationDaysText by remember { mutableStateOf("30") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBn) "চ্যানেলে বিজ্ঞাপন বরাদ্দ করুন" else "Assign Ad to Channel(s)") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(if (isBn) "১. বিজ্ঞাপন নির্বাচন করুন:" else "1. Select Advertisement:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    if (adsLibrary.isEmpty()) {
                        Text(if (isBn) "আগে লাইব্রেরিতে একটি বিজ্ঞাপন যোগ করুন।" else "Add an ad in Library first.", color = OwnerRedOff, fontSize = 12.sp)
                    } else {
                        adsLibrary.filter { it.status != "ARCHIVED" }.forEach { ad ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedAdId = ad.id }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = selectedAdId == ad.id, onClick = { selectedAdId = ad.id })
                                Column {
                                    Text(ad.name, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                    Text("${ad.advertiserName} (${OwnerShortsLocalization.adStatusLabel(ad.status, isBn)})", fontSize = 10.sp, color = Color.Gray)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(if (isBn) "২. এক বা একাধিক চ্যানেল নির্বাচন করুন:" else "2. Select 1 or Multiple Channels:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    channels.forEach { ch ->
                        val checked = ch.id in selectedChannelIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedChannelIds = if (checked) selectedChannelIds - ch.id else selectedChannelIds + ch.id
                                }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedChannelIds = if (checked) selectedChannelIds - ch.id else selectedChannelIds + ch.id
                                }
                            )
                            Column {
                                Text(ch.name, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text("${ch.category} • ${ch.location}", fontSize = 10.sp, color = Color.Gray)
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = frequencyText, onValueChange = { frequencyText = it.filter(Char::isDigit) }, label = { Text(if (isBn) "প্রতি N শর্টস" else "Every N Shorts") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxDailyText, onValueChange = { maxDailyText = it.filter(Char::isDigit) }, label = { Text(if (isBn) "দৈনিক সর্বোচ্চ" else "Max/Day") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = durationDaysText, onValueChange = { durationDaysText = it.filter(Char::isDigit) }, label = { Text(if (isBn) "মেয়াদ(দিন)" else "Days") }, singleLine = true, modifier = Modifier.weight(0.8f))
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("FULL_SCREEN_VIDEO", "SPONSORED_SHORTS", "OVERLAY_AD", "BOTTOM_BANNER").forEach { f ->
                            FilterChip(
                                selected = placementFormat == f,
                                onClick = { placementFormat = f },
                                label = { Text(OwnerShortsLocalization.formatLabel(f, isBn), fontSize = 10.sp) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedAdId.isNotBlank() && selectedChannelIds.isNotEmpty(),
                onClick = {
                    val now = System.currentTimeMillis()
                    val days = (durationDaysText.toLongOrNull() ?: 30L).coerceAtLeast(1L)
                    onAssign(
                        selectedAdId,
                        selectedChannelIds.toList(),
                        placementFormat,
                        frequencyText.toIntOrNull() ?: 5,
                        maxDailyText.toIntOrNull() ?: 10,
                        now,
                        now + days * 86_400_000L
                    )
                }
            ) { Text(if (isBn) "বরাদ্দ নিশ্চিত করুন" else "Confirm Assign") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        }
    )
}
