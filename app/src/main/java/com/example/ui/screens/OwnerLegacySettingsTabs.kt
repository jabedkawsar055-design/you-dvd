package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.OwnerSettingRegistry
import com.example.data.local.*
import com.example.model.*
import com.example.ui.components.MetricStatCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import com.example.util.AccountIdentityValidator

@Composable
fun OwnerAllAppSettingsSubTab(
    vm: TuboxViewModel,
    config: PlatformConfigEntity,
    studioGlobalConfig: StudioGlobalConfigEntity,
    users: List<UserEntity>,
    channels: List<ChannelEntity>,
    devices: List<AppDeviceEntity>,
    language: AppLanguage,
    themeMode: AppThemeMode,
    channelBgStyle: ChannelBackgroundStyle,
    videoRes: VideoResolutionOption,
    isBn: Boolean,
    onOpenVideoManagement: () -> Unit = {},
    onOpenShortsManagement: () -> Unit = {},
    onOpenStudioControl: () -> Unit,
    onOpenActivityCenter: () -> Unit = {}
) {
    var ownerEmail by remember { mutableStateOf(config.ownerEmail) }
    var ownerPin by remember { mutableStateOf(config.ownerPin) }
    var adSkipSecStr by remember { mutableStateOf(config.adSkipSeconds.toString()) }
    var maxUploadMbStr by remember { mutableStateOf(config.maxUploadSizeMb.toString()) }
    var minSubsStr by remember { mutableStateOf(config.minSubscribersForMonetization.toString()) }
    var minHoursStr by remember { mutableStateOf(config.minWatchHoursForMonetization.toString()) }
    var windowMonthsStr by remember { mutableStateOf(config.measurementWindowMonths.toString()) }
    var minWdStr by remember { mutableStateOf(config.minWithdrawalBdt.toInt().toString()) }
    var enabledLangsStr by remember { mutableStateOf(config.enabledLanguagesCsv) }
    var enabledCatsStr by remember { mutableStateOf(config.enabledCategoriesCsv) }
    val aiPermissions by vm.aiSettingPermissions.collectAsStateWithLifecycle()
    val simpleVideoConfig by vm.simpleVideoConfig.collectAsStateWithLifecycle()
    val shortsSystemConfig by vm.shortsSystemConfig.collectAsStateWithLifecycle()
    val liveBroadcasts by vm.liveBroadcasts.collectAsStateWithLifecycle()
    val verificationControls by vm.channelVerificationControls.collectAsStateWithLifecycle()

    LaunchedEffect(config) {
        ownerEmail = config.ownerEmail
        ownerPin = config.ownerPin
        adSkipSecStr = config.adSkipSeconds.toString()
        maxUploadMbStr = config.maxUploadSizeMb.toString()
        minSubsStr = config.minSubscribersForMonetization.toString()
        minHoursStr = config.minWatchHoursForMonetization.toString()
        windowMonthsStr = config.measurementWindowMonths.toString()
        minWdStr = config.minWithdrawalBdt.toInt().toString()
        enabledLangsStr = config.enabledLanguagesCsv
        enabledCatsStr = config.enabledCategoriesCsv
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            val disabledGlobalSet = StudioFeatureKey.parseCsv(studioGlobalConfig.disabledFeaturesCsv)
            val activeFeatureCount = StudioFeatureKey.entries.size - disabledGlobalSet.size
            Card(
                onClick = onOpenStudioControl,
                colors = CardDefaults.cardColors(
                    containerColor = if (studioGlobalConfig.masterStudioEnabled) TuboxCrimson.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                ),
                border = BorderStroke(1.5.dp, if (studioGlobalConfig.masterStudioEnabled) TuboxCrimson else MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("owner_all_settings_tubox_btn")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.SpaceDashboard,
                        contentDescription = "YOU DVD Studio Owner Control",
                        tint = if (studioGlobalConfig.masterStudioEnabled) TuboxCrimson else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("YOU DVD", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = if (isBn) "YOU DVD Studio ও সকল চ্যানেলের ১৫টি ফিচার নিয়ন্ত্রণ (${if (studioGlobalConfig.masterStudioEnabled) "✓ চালু" else "✕ বন্ধ"} • $activeFeatureCount/15)"
                            else "Master Studio & 15 Feature Controls (${if (studioGlobalConfig.masterStudioEnabled) "✓ ON" else "✕ OFF"} • $activeFeatureCount/15)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TuboxCrimson)
                }
            }
        }
        item {
            Card(
                onClick = onOpenActivityCenter,
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1D45)),
                border = BorderStroke(1.5.dp, OwnerCyanNeon),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("owner_all_settings_activity_center_btn")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.DevicesOther,
                        contentDescription = if (isBn) "অ্যাকাউন্ট, চ্যানেল ও ডিভাইস কার্যক্রম" else "Account, Channel & Device Activity",
                        tint = OwnerCyanNeon,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "অ্যাকাউন্ট, চ্যানেল ও ডিভাইস কার্যক্রম" else "Account, Channel & Device Activity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = OwnerTextPrimary
                        )
                        Text(
                            text = if (isBn) "নিবন্ধন, চ্যানেল, ডিভাইস সেশন, অপরিবর্তনীয় তথ্য, ইতিহাস ও পিডিএফ/সিএসভি প্রতিবেদন"
                            else "Registrations, channels, device sessions, immutable records, history & PDF/CSV reports",
                            style = MaterialTheme.typography.bodySmall,
                            color = OwnerTextMuted
                        )
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = OwnerCyanNeon)
                }
            }
        }
        item {
            Card(
                onClick = onOpenVideoManagement,
                colors = CardDefaults.cardColors(
                    containerColor = if (simpleVideoConfig.isSystemActive) OwnerPurpleNeon.copy(alpha = 0.16f)
                    else OwnerRedOff.copy(alpha = 0.16f)
                ),
                border = BorderStroke(1.5.dp, if (simpleVideoConfig.isSystemActive) OwnerCyanNeon else OwnerRedOff),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("owner_all_settings_video_mgmt_btn")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.VideoSettings,
                        contentDescription = "Video Management",
                        tint = if (simpleVideoConfig.isSystemActive) OwnerCyanNeon else OwnerRedOff,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isBn) "Video Management (ভিডিও ব্যবস্থাপনা)" else "Video Management",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Surface(
                                color = if (simpleVideoConfig.isSystemActive) OwnerGreenActive else OwnerRedOff,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (simpleVideoConfig.isSystemActive) "ACTIVE" else "OFF",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isBn) "Simple Video আপলোড, প্লেয়ার, ক্যাটাগরি ও অ্যানালিটিক্স নিয়ন্ত্রণ (Shorts থেকে আলাদা)"
                            else "Simple Video upload, player, categories & analytics (separate from Shorts)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = OwnerCyanNeon)
                }
            }
        }
        item {
            Card(
                onClick = onOpenShortsManagement,
                colors = CardDefaults.cardColors(
                    containerColor = if (shortsSystemConfig.isSystemActive) Color(0xFF1F1238)
                    else OwnerRedOff.copy(alpha = 0.16f)
                ),
                border = BorderStroke(1.5.dp, if (shortsSystemConfig.isSystemActive) OwnerMagentaNeon else OwnerRedOff),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("owner_all_settings_shorts_mgmt_btn")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.PlayCircleFilled,
                        contentDescription = "Shorts Management",
                        tint = if (shortsSystemConfig.isSystemActive) OwnerMagentaNeon else OwnerRedOff,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isBn) "Shorts Management (শর্টস ম্যানেজমেন্ট)" else "Shorts Management",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Surface(
                                color = if (shortsSystemConfig.isSystemActive) OwnerGreenActive else OwnerRedOff,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (shortsSystemConfig.isSystemActive) (if (isBn) "চালু" else "ACTIVE") else (if (isBn) "বন্ধ" else "OFF"),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isBn) "ক্যামেরা, ইফেক্টস, ফিল্টার, এডিটিং, ফুল-স্ক্রিন শর্টস অ্যাড, চ্যানেল বরাদ্দ ও AI কন্ট্রোল"
                            else "Camera, Effects Studio, Filters, Editing, Full-Screen Shorts Ads, Channel Assignment & AI",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = OwnerMagentaNeon)
                }
            }
        }
        item {
            OwnerAppManagementBox(
                users = users,
                channels = channels,
                devices = devices,
                isBn = isBn,
                onToggleDeviceActive = { deviceId, active -> vm.ownerSetDeviceActive(deviceId, active) }
            )
        }
        item {
            OwnerVerificationControlsCard(
                vm = vm,
                controls = verificationControls,
                isBn = isBn,
                nidVerificationEnabled = config.nidVerificationEnabled,
                onToggleNidVerification = { vm.ownerSetNidVerification(it) }
            )
        }
        item {
            OwnerHomeDateBannerControlCard(vm = vm, config = config, isBn = isBn)
        }
        item {
            OwnerHomeLiveFeedControlCard(
                vm = vm,
                config = config,
                liveBroadcasts = liveBroadcasts,
                isBn = isBn
            )
        }
        item {
            HomeFeedArrangementControlCard(
                vm = vm,
                config = config,
                isBn = isBn,
                canEdit = true
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBn) "মাস্টার অ্যাপ ফিচার কন্ট্রোল" else "Master Feature Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    LegacySwitchRow(if (isBn) "গেস্ট ভিডিও দেখা চালু" else "Allow Guest Watching", config.guestWatchingEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(guestWatchingEnabled = it)) }
                    LegacySwitchRow(if (isBn) "১. ভিডিও আপলোড (Video)" else "1. Enable Video Uploads", config.videoUploadsEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(videoUploadsEnabled = it)) }
                    LegacySwitchRow(if (isBn) "২. শর্টস ভিডিও (Shorts)" else "2. Enable Shorts", config.shortsEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(shortsEnabled = it)) }
                    LegacySwitchRow(if (isBn) "৩. স্টোরি (Story)" else "3. Enable Stories", config.storyEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(storyEnabled = it)) }
                    LegacySwitchRow(if (isBn) "৪. লাইভ (Master Live)" else "4. Enable Live (Master)", config.liveStreamingEnabled, tag = "owner_master_live_switch") { vm.ownerUpdateMasterFeatureFlags(config.copy(liveStreamingEnabled = it)) }
                    LegacySwitchRow(
                        label = if (isBn) "৪ক. Single Live Streaming (১ জন) — স্বাধীন কন্ট্রোল" else "4a. Single Live Streaming — ON/OFF",
                        checked = config.singleLiveEnabled,
                        tag = "owner_single_live_switch"
                    ) { vm.ownerUpdateMasterFeatureFlags(config.copy(singleLiveEnabled = it)) }
                    LegacySwitchRow(
                        label = if (isBn) "৪খ. Multi-Guest Live (১০ জন + ইনভাইট) — স্বাধীন কন্ট্রোল" else "4b. Multi-Guest Live Streaming — ON/OFF",
                        checked = config.multiGuestLiveEnabled,
                        tag = "owner_multi_guest_live_switch"
                    ) { vm.ownerUpdateMasterFeatureFlags(config.copy(multiGuestLiveEnabled = it)) }
                    LegacySwitchRow(if (isBn) "৫. কমিউনিটি পোস্ট (Post)" else "5. Enable Posts", config.postEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(postEnabled = it)) }
                    LegacySwitchRow(if (isBn) "৬. অ্যাপ সার্চ (Search)" else "6. Enable Search", config.searchEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(searchEnabled = it)) }
                    LegacySwitchRow(if (isBn) "৭. বিজ্ঞাপন ও প্রোমো (Ads)" else "7. Enable Ads & Promos", config.adsEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(adsEnabled = it)) }
                    LegacySwitchRow(if (isBn) "৮. ক্লাউড সিঙ্ক (Cloud)" else "8. Enable Cloud Sync", config.cloudSyncEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(cloudSyncEnabled = it)) }
                    LegacySwitchRow(if (isBn) "৯. ডাটাবেজ (Database)" else "9. Enable Database", config.databaseEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(databaseEnabled = it)) }
                    LegacySwitchRow(if (isBn) "১০. সার্চ ইঞ্জিন" else "10. Enable Search Engine", config.searchEngineEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(searchEngineEnabled = it)) }
                    LegacySwitchRow(if (isBn) "১১. AI সহকারী" else "11. Enable AI Assistant", config.aiAssistantFeatureEnabled) { vm.ownerUpdateMasterFeatureFlags(config.copy(aiAssistantFeatureEnabled = it)) }
                    HorizontalDivider()
                    LegacySwitchRow(if (isBn) "অফলাইন ডাউনলোড" else "Offline Downloads", config.downloadsEnabled) { vm.ownerUpdatePlatformConfig(config.copy(downloadsEnabled = it)) }
                    LegacySwitchRow(if (isBn) "কমেন্ট সেকশন" else "Global Comments", config.commentsEnabled) { vm.ownerUpdatePlatformConfig(config.copy(commentsEnabled = it)) }
                    LegacySwitchRow(if (isBn) "ইন্টারন্যাশনাল পেমেন্ট" else "International Payments", config.internationalPaymentsEnabled) { vm.ownerUpdatePlatformConfig(config.copy(internationalPaymentsEnabled = it)) }
                    LegacySwitchRow(if (isBn) "ফেস ভেরিফিকেশন" else "Face Verification", config.faceVerificationEnabled) { vm.ownerUpdatePlatformConfig(config.copy(faceVerificationEnabled = it)) }
                    LegacySwitchRow(if (isBn) "কপিরাইট স্বয়ংক্রিয় যাচাই" else "Copyright Auto-Check", config.copyrightAutoCheckEnabled) { vm.ownerUpdatePlatformConfig(config.copy(copyrightAutoCheckEnabled = it)) }
                    LegacySwitchRow(if (isBn) "আপলোড ফাইল স্ক্যান" else "Upload Security Scan", config.uploadSecurityScanEnabled) { vm.ownerUpdatePlatformConfig(config.copy(uploadSecurityScanEnabled = it)) }
                    LegacySwitchRow(if (isBn) "আপত্তিকর আপলোড আটকান" else "Auto-Hold Abusive Uploads", config.autoHoldAbusiveUploads) { vm.ownerUpdatePlatformConfig(config.copy(autoHoldAbusiveUploads = it)) }
                }
            }
        }
        item {
            val permMap = remember(aiPermissions) { aiPermissions.associateBy { it.settingKey } }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "শর্টস মেনু অপশন কন্ট্রোল (Three-Dots Menu)" else "Shorts More Menu Controls (Owner)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) "শর্ট ভিডিও প্লেয়ারের থ্রি-ডট মেনুর কোন কোন অপশন দর্শকদের জন্য চালু থাকবে তা নিয়ন্ত্রণ করুন।"
                        else "Control which options appear inside the Shorts Three-Dots More Menu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OwnerSettingRegistry.shortsMoreMenuPermissions.forEach { def ->
                        val enabled = permMap[def.settingKey]?.aiAllowedToControl ?: def.aiAllowedToControl
                        LegacySwitchRow(
                            label = if (isBn) def.titleBn else def.titleEn,
                            checked = enabled,
                            tag = "owner_shorts_perm_${def.settingKey}"
                        ) { checked ->
                            vm.ownerUpdateSettingPermission(def.settingKey, checked, def.requiresOwnerApproval)
                        }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBn) "ইন্টারফেস ও ডিফল্ট সেটিংস" else "Global Interface Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(AppLanguage.BENGALI, AppLanguage.ENGLISH, AppLanguage.ARABIC, AppLanguage.HINDI)) { lang ->
                            FilterChip(selected = language == lang, onClick = { vm.setLanguage(lang) }, label = { Text(lang.nativeName) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AppThemeMode.entries) { mode ->
                            FilterChip(selected = themeMode == mode, onClick = { vm.setThemeMode(mode) }, label = { Text(mode.displayLabel(isBn)) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ChannelBackgroundStyle.entries) { st ->
                            FilterChip(selected = channelBgStyle == st, onClick = { vm.setChannelBackgroundStyle(st) }, label = { Text(st.displayLabel(isBn)) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VideoResolutionOption.entries.take(3)) { res ->
                            FilterChip(selected = videoRes == res, onClick = { vm.setVideoResolution(res) }, label = { Text(res.label) })
                        }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBn) "অ্যাড, আপলোড, মনিটাইজেশন ও ওনার সিকিউরিটি" else "Ad, Upload, Monetization & Owner Security", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(adSkipSecStr, { adSkipSecStr = it.filter(Char::isDigit) }, label = { Text("Ad Skip (s)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(maxUploadMbStr, { maxUploadMbStr = it.filter(Char::isDigit) }, label = { Text("Max Upload (MB)") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(minSubsStr, { minSubsStr = it.filter(Char::isDigit) }, label = { Text("Min Subs") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(minHoursStr, { minHoursStr = it.filter(Char::isDigit) }, label = { Text("Min Watch Hrs") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(windowMonthsStr, { windowMonthsStr = it.filter(Char::isDigit) }, label = { Text("Window (Mo)") }, modifier = Modifier.weight(1f).testTag("owner_window_months_input"), singleLine = true)
                        OutlinedTextField(minWdStr, { minWdStr = it.filter(Char::isDigit) }, label = { Text("Min BDT") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(enabledLangsStr, { enabledLangsStr = it }, label = { Text("Enabled Languages CSV") }, modifier = Modifier.fillMaxWidth())
                    val standardCats = listOf("Movie & Drama", "Entertainment", "Music", "Tech", "Gaming", "Education", "News", "Sports", "Cooking", "Business", "Vlogs")
                    val activeCats = enabledCatsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(standardCats) { cat ->
                            val inc = activeCats.any { it.equals(cat, ignoreCase = true) }
                            FilterChip(
                                selected = inc,
                                onClick = {
                                    val next = if (inc) activeCats.filterNot { it.equals(cat, ignoreCase = true) } else listOf(cat) + activeCats
                                    enabledCatsStr = next.distinct().joinToString(",")
                                    vm.ownerUpdatePlatformConfig(config.copy(enabledCategoriesCsv = enabledCatsStr))
                                },
                                label = { Text(cat) },
                                modifier = Modifier.testTag("owner_panel_cat_${cat.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                    val ownerEmailCheck = remember(ownerEmail) {
                        AccountIdentityValidator.validateEmail(ownerEmail, allowInternalTestDomains = true)
                    }
                    OutlinedTextField(
                        value = ownerEmail,
                        onValueChange = { ownerEmail = it },
                        label = { Text("App Owner Email") },
                        isError = ownerEmail.isNotBlank() && !ownerEmailCheck.isValid,
                        supportingText = if (ownerEmail.isNotBlank() && !ownerEmailCheck.isValid) {
                            { Text(if (isBn) ownerEmailCheck.errorMessageBn else ownerEmailCheck.errorMessageEn) }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    var showPass by remember { mutableStateOf(false) }
                    OutlinedTextField(
                        value = ownerPin,
                        onValueChange = { ownerPin = it },
                        label = { Text("App Owner Password") },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = "Toggle")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            vm.ownerUpdatePlatformConfig(
                                config.copy(
                                    adSkipSeconds = adSkipSecStr.toIntOrNull()?.coerceIn(1, 30) ?: 5,
                                    maxUploadSizeMb = maxUploadMbStr.toIntOrNull()?.coerceAtLeast(10) ?: 2048,
                                    minSubscribersForMonetization = minSubsStr.toIntOrNull() ?: 1000,
                                    minWatchHoursForMonetization = minHoursStr.toIntOrNull() ?: 3000,
                                    measurementWindowMonths = windowMonthsStr.toIntOrNull()?.coerceIn(1, 60) ?: 12,
                                    minWithdrawalBdt = minWdStr.toDoubleOrNull() ?: 5000.0,
                                    enabledLanguagesCsv = enabledLangsStr,
                                    enabledCategoriesCsv = enabledCatsStr,
                                    ownerEmail = ownerEmail.trim().ifBlank { config.ownerEmail },
                                    ownerPin = ownerPin.trim().ifBlank { config.ownerPin }
                                )
                            )
                        },
                        enabled = ownerEmail.isBlank() || ownerEmailCheck.isValid,
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("owner_save_all_settings_btn")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "সব ওনার সেটিংস সেভ করুন" else "Save All Master Settings")
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerCallAndContactSubTab(
    vm: TuboxViewModel,
    config: PlatformConfigEntity,
    channels: List<ChannelEntity>,
    isBn: Boolean
) {
    val context = LocalContext.current
    var supportPhone by remember(config) { mutableStateOf(config.ownerSupportPhone) }
    var ownerCallEnabled by remember(config) { mutableStateOf(config.ownerCallEnabled) }
    var customDial by remember { mutableStateOf("") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (isBn) "YOU DVD ওনার কল সেটিংস ও ডায়ালার" else "Owner Call Settings & Dialer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    LegacySwitchRow(if (isBn) "অ্যাপে সরাসরি ফোন কল চালু রাখুন" else "Enable In-App Direct Call", ownerCallEnabled) {
                        ownerCallEnabled = it
                        vm.ownerUpdatePlatformConfig(config.copy(ownerSupportPhone = supportPhone.trim(), ownerCallEnabled = it))
                    }
                    OutlinedTextField(supportPhone, { supportPhone = it }, label = { Text("Hotline Number") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("owner_support_phone_input"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.ownerUpdatePlatformConfig(config.copy(ownerSupportPhone = supportPhone.trim(), ownerCallEnabled = ownerCallEnabled)) }, modifier = Modifier.weight(1f).testTag("owner_save_call_settings_btn")) {
                            Text(if (isBn) "সেভ" else "Save")
                        }
                        FilledTonalButton(
                            onClick = {
                                val tel = supportPhone.trim()
                                if (tel.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel"))) }
                            },
                            enabled = ownerCallEnabled && supportPhone.isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("owner_call_hotline_btn")
                        ) { Text(if (isBn) "কল" else "Dial") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(customDial, { customDial = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(
                            onClick = {
                                val tel = customDial.trim()
                                if (tel.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel"))) }
                            },
                            enabled = ownerCallEnabled && customDial.isNotBlank(),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) { Icon(Icons.Filled.Call, contentDescription = "Call") }
                    }
                }
            }
        }
        items(channels, key = { it.id }) { ch ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.name, style = MaterialTheme.typography.titleMedium)
                        Text(ch.phone.ifBlank { ch.email }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (ch.phone.isNotBlank()) {
                        Button(
                            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${ch.phone}"))) } },
                            enabled = ownerCallEnabled,
                            colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald, contentColor = Color.White)
                        ) { Text(if (isBn) "কল" else "Call") }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerAdminGovernanceSubTab(
    vm: TuboxViewModel,
    stats: PlatformStats,
    users: List<UserEntity>,
    devices: List<AppDeviceEntity>
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("Total Users", "${stats.totalUsers}", icon = Icons.Filled.People, modifier = Modifier.weight(1f))
                MetricStatCard("Total Channels", "${stats.totalChannels}", icon = Icons.Filled.Tv, accentColor = TuboxViolet, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("Videos", "${stats.totalVideos}", icon = Icons.Filled.VideoLibrary, modifier = Modifier.weight(1f))
                MetricStatCard("Total Earnings", "৳${"%.2f".format(stats.totalEarningsBdt)}", icon = Icons.Filled.Payments, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("Active Devices", "${stats.activeDevices}", icon = Icons.Filled.Devices, modifier = Modifier.weight(1f))
                MetricStatCard("Total Devices", "${devices.size}", icon = Icons.Filled.PhoneAndroid, accentColor = TuboxViolet, modifier = Modifier.weight(1f))
            }
        }
        items(users, key = { it.id }) { u ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${u.email.ifBlank { u.phoneNumber }} • ${if (u.isAppOwner) "APP OWNER" else if (u.isAdmin) "ADMIN" else "USER"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (u.isAppOwner) TuboxAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!u.isAppOwner) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { vm.ownerSetUserAdminRole(u.id, !u.isAdmin) }) {
                                Text(if (u.isAdmin) "Revoke" else "Make Admin")
                            }
                            OutlinedButton(onClick = { vm.adminSetUserBlocked(u.id, !u.isBlocked) }) {
                                Text(if (u.isBlocked) "Unblock" else "Block")
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun LegacySwitchRow(
    label: String,
    checked: Boolean,
    tag: String = "",
    onCheckedChange: (Boolean) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (tag.isNotBlank()) Modifier.testTag(tag) else Modifier
        )
    }
}

@Composable
fun OwnerHomeLiveFeedControlCard(
    vm: TuboxViewModel,
    config: PlatformConfigEntity,
    liveBroadcasts: List<LiveBroadcastEntity>,
    isBn: Boolean
) {
    val activeLives = remember(liveBroadcasts) { liveBroadcasts.filter { it.isActive } }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_home_live_feed_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Sensors, contentDescription = null, tint = TuboxCrimson)
                Text(
                    text = if (isBn) "হোম পেজ লাইভ ভিডিও ফিড কন্ট্রোল (Owner)" else "Home Live Video Feed Controls (Owner)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (isBn) {
                    "হোম পেজের লং ভিডিও ফিডের মাঝে সক্রিয় লাইভ ভিডিও কার্ড দেখানো, কতটি লং ভিডিও পরপর দেখাবে, এবং অনুমোদন নীতি নিয়ন্ত্রণ করুন।"
                } else {
                    "Control whether active Live Video Cards appear interleaved in the Home Long Video Feed, spacing interval, placement, and approval rules."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LegacySwitchRow(
                label = if (isBn) "হোম লং ফিডে লাইভ ভিডিও দেখান (ON/OFF)" else "Show Active Live Cards in Home Long Feed",
                checked = config.homeLiveFeedEnabled,
                tag = "owner_home_live_feed_switch"
            ) { enabled ->
                vm.ownerUpdateHomeLiveFeedSettings(
                    enabled = enabled,
                    frequency = config.homeLiveFeedFrequency,
                    maxCards = config.homeLiveFeedMaxCards,
                    placementMode = config.homeLiveFeedPlacementMode,
                    approvalRequired = config.homeLiveFeedApprovalRequired
                )
            }

            LegacySwitchRow(
                label = if (isBn) "হোম ফিডে প্রকাশের আগে Owner অনুমতি প্রয়োজন" else "Require Owner Approval Before Home Feed Publish",
                checked = config.homeLiveFeedApprovalRequired,
                tag = "owner_home_live_approval_switch"
            ) { reqApproval ->
                vm.ownerUpdateHomeLiveFeedSettings(
                    enabled = config.homeLiveFeedEnabled,
                    frequency = config.homeLiveFeedFrequency,
                    maxCards = config.homeLiveFeedMaxCards,
                    placementMode = config.homeLiveFeedPlacementMode,
                    approvalRequired = reqApproval
                )
            }

            Text(
                text = if (isBn) "কতটি লং ভিডিও পরপর একটি লাইভ দেখাবে (Interval):" else "Show 1 Live Card After Every N Long Videos:",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(2, 3, 4, 5)) { freq ->
                    FilterChip(
                        selected = config.homeLiveFeedFrequency == freq,
                        onClick = {
                            vm.ownerUpdateHomeLiveFeedSettings(
                                enabled = config.homeLiveFeedEnabled,
                                frequency = freq,
                                maxCards = config.homeLiveFeedMaxCards,
                                placementMode = config.homeLiveFeedPlacementMode,
                                approvalRequired = config.homeLiveFeedApprovalRequired
                            )
                        },
                        label = {
                            Text(if (isBn) "$freq টি পরপর" else "Every $freq")
                        },
                        modifier = Modifier.testTag("owner_live_freq_$freq")
                    )
                }
            }

            Text(
                text = if (isBn) "অবস্থান নির্ধারণ (Placement):" else "Placement Mode:",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = config.homeLiveFeedPlacementMode != "TOP_FIRST",
                    onClick = {
                        vm.ownerUpdateHomeLiveFeedSettings(
                            enabled = config.homeLiveFeedEnabled,
                            frequency = config.homeLiveFeedFrequency,
                            maxCards = config.homeLiveFeedMaxCards,
                            placementMode = "INTERLEAVED",
                            approvalRequired = config.homeLiveFeedApprovalRequired
                        )
                    },
                    label = {
                        Text(if (isBn) "লং ফিডের মাঝে" else "Interleaved in Feed")
                    },
                    modifier = Modifier.testTag("owner_live_placement_interleaved")
                )
                FilterChip(
                    selected = config.homeLiveFeedPlacementMode == "TOP_FIRST",
                    onClick = {
                        vm.ownerUpdateHomeLiveFeedSettings(
                            enabled = config.homeLiveFeedEnabled,
                            frequency = config.homeLiveFeedFrequency,
                            maxCards = config.homeLiveFeedMaxCards,
                            placementMode = "TOP_FIRST",
                            approvalRequired = config.homeLiveFeedApprovalRequired
                        )
                    },
                    label = {
                        Text(if (isBn) "শুরুতে ও মাঝে" else "Top + Interleaved")
                    },
                    modifier = Modifier.testTag("owner_live_placement_top")
                )
            }

            Text(
                text = if (isBn) "সর্বোচ্চ লাইভ কার্ড সীমা:" else "Max Live Cards in Feed:",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(2, 3, 5, 10)) { maxC ->
                    FilterChip(
                        selected = config.homeLiveFeedMaxCards == maxC,
                        onClick = {
                            vm.ownerUpdateHomeLiveFeedSettings(
                                enabled = config.homeLiveFeedEnabled,
                                frequency = config.homeLiveFeedFrequency,
                                maxCards = maxC,
                                placementMode = config.homeLiveFeedPlacementMode,
                                approvalRequired = config.homeLiveFeedApprovalRequired
                            )
                        },
                        label = { Text("$maxC") },
                        modifier = Modifier.testTag("owner_live_max_$maxC")
                    )
                }
            }

            if (activeLives.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = if (isBn) "চলমান লাইভ প্রকাশ অনুমতি (${activeLives.size}):" else "Active Live Broadcasts (${activeLives.size}):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                activeLives.forEach { live ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(live.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(
                                text = "${live.channelName} • ${live.viewerCount} viewers",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { vm.ownerSetLiveHomeFeedApproval(live.id, !live.isApprovedForHomeFeed) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("owner_live_approve_${live.id}"),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (live.isApprovedForHomeFeed) TuboxEmerald.copy(alpha = 0.16f) else TuboxCrimson.copy(alpha = 0.16f),
                                contentColor = if (live.isApprovedForHomeFeed) TuboxEmerald else TuboxCrimson
                            )
                        ) {
                            Text(
                                text = if (live.isApprovedForHomeFeed) {
                                    if (isBn) "হোমে অনুমোদিত" else "Approved"
                                } else {
                                    if (isBn) "অনুমোদন দিন" else "Hidden"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
