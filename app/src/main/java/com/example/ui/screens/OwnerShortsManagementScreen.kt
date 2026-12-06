package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.ShortsManagementAnalyticsSummary
import com.example.data.local.*
import com.example.localization.OwnerShortsLocalization
import com.example.localization.ShortsMgmtSectionKey
import com.example.model.AppLanguage
import com.example.model.ShortColorFilter
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

/**
 * বাংলা নোট:
 * Owner Box → All App Settings → Shorts Management (PART 1 থেকে PART 14)।
 * এটি Simple Video Management থেকে সম্পূর্ণ আলাদা।
 */
@Composable
fun OwnerShortsManagementScreen(
    vm: TuboxViewModel,
    isBn: Boolean,
    initialSection: ShortsMgmtSectionKey = ShortsMgmtSectionKey.MAIN_CONTROL,
    onBack: () -> Unit
) {
    val strings = remember(isBn) {
        OwnerShortsLocalization.forLanguage(if (isBn) AppLanguage.BENGALI else AppLanguage.ENGLISH)
    }
    val config by vm.shortsSystemConfig.collectAsStateWithLifecycle()
    val adsLibrary by vm.shortsAdLibrary.collectAsStateWithLifecycle()
    val assignments by vm.shortsChannelAdAssignments.collectAsStateWithLifecycle()
    val effects by vm.shortsEffectItems.collectAsStateWithLifecycle()
    val recommendations by vm.shortsAiRecommendations.collectAsStateWithLifecycle()
    val auditLogs by vm.shortsManagementAuditLogs.collectAsStateWithLifecycle()
    val analytics by vm.shortsManagementAnalytics.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val aiPermissions by vm.aiSettingPermissions.collectAsStateWithLifecycle()
    val platformConfig by vm.platformConfig.collectAsStateWithLifecycle()

    var selectedSection by remember(initialSection) { mutableStateOf(initialSection) }
    var showAddEffectDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OwnerNavyBg)
            .testTag("owner_shorts_management_screen")
    ) {
        // Top Header + Back + Master Status
        Surface(color = OwnerNavyTopBar, tonalElevation = 2.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("owner_shorts_back_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backLabel,
                            tint = OwnerTextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.shortsMgmtTitle,
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.ownerBreadcrumb,
                            color = OwnerTextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Quick Bangla / English Toggle right inside Shorts Management
                    Surface(
                        color = OwnerNavyCard,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, OwnerCyanNeon.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .clickable {
                                vm.setLanguage(if (isBn) AppLanguage.ENGLISH else AppLanguage.BENGALI)
                            }
                            .testTag("owner_shorts_lang_quick_toggle")
                    ) {
                        Text(
                            text = if (isBn) "বাংলা ✓ | EN" else "EN ✓ | বাংলা",
                            color = OwnerCyanNeon,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Hero Banner matching reference screenshot
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OwnerHeroBannerBrush)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.PlayCircleFilled,
                                    contentDescription = "Shorts Management",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = strings.shortsMgmtTitle,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = selectedSection.title(isBn) + " • " + selectedSection.subtitle(isBn),
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            color = if (config.isSystemActive) OwnerGreenActive else OwnerRedOff,
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (config.isSystemActive) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (config.isSystemActive) strings.activeBadge else strings.offBadge,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 14 Dedicated Sections Selector Bar (PART 1)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShortsMgmtSectionKey.entries.forEachIndexed { idx, section ->
                        val selected = selectedSection == section
                        Surface(
                            color = if (selected) OwnerPurpleNeon else OwnerNavyCard,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                if (selected) OwnerCyanNeon else OwnerBorderBlue
                            ),
                            modifier = Modifier
                                .clickable { selectedSection = section }
                                .testTag("shorts_mgmt_tab_${section.id}")
                        ) {
                            Text(
                                text = "${idx + 1}. ${section.title(isBn)}",
                                color = if (selected) Color.White else OwnerTextMuted,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // Section Body
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedSection) {
                ShortsMgmtSectionKey.MAIN_CONTROL -> {
                    ShortsMainControlSection(
                        config = config,
                        isBn = isBn,
                        strings = strings,
                        onUpdate = { next, msgBn, msgEn ->
                            vm.ownerUpdateShortsSystemConfig(next, selectedSection.id, msgBn, msgEn)
                        },
                        onNavigateSection = { selectedSection = it }
                    )
                }
                ShortsMgmtSectionKey.CAMERA_SETTINGS -> {
                    ShortsCameraSettingsSection(
                        config = config,
                        isBn = isBn,
                        strings = strings,
                        onUpdate = { next, msgBn, msgEn ->
                            vm.ownerUpdateShortsSystemConfig(next, selectedSection.id, msgBn, msgEn)
                        }
                    )
                }
                ShortsMgmtSectionKey.EFFECTS_STUDIO -> {
                    ShortsEffectsStudioSection(
                        config = config,
                        effects = effects,
                        isBn = isBn,
                        strings = strings,
                        onToggleEffect = { id, en -> vm.ownerToggleShortsEffect(id, en) },
                        onRunAiCompat = { id -> vm.ownerRunAiEffectCompatibilityCheck(id) },
                        onOpenAddEffect = { showAddEffectDialog = true }
                    )
                }
                ShortsMgmtSectionKey.FILTER_MANAGEMENT -> {
                    ShortsFilterManagementSection(
                        config = config,
                        isBn = isBn,
                        strings = strings,
                        onUpdate = { next, msgBn, msgEn ->
                            vm.ownerUpdateShortsSystemConfig(next, selectedSection.id, msgBn, msgEn)
                        }
                    )
                }
                ShortsMgmtSectionKey.AUDIO_VOICE -> {
                    ShortsAudioVoiceSection(
                        config = config,
                        isBn = isBn,
                        strings = strings,
                        onUpdate = { next, msgBn, msgEn ->
                            vm.ownerUpdateShortsSystemConfig(next, selectedSection.id, msgBn, msgEn)
                        }
                    )
                }
                ShortsMgmtSectionKey.VIDEO_EDITING -> {
                    ShortsVideoEditingSection(
                        config = config,
                        isBn = isBn,
                        strings = strings,
                        onUpdate = { next, msgBn, msgEn ->
                            vm.ownerUpdateShortsSystemConfig(next, selectedSection.id, msgBn, msgEn)
                        }
                    )
                }
                ShortsMgmtSectionKey.UPLOAD_SETTINGS -> {
                    ShortsUploadSettingsSection(
                        config = config,
                        isBn = isBn,
                        strings = strings,
                        onUpdate = { next, msgBn, msgEn ->
                            vm.ownerUpdateShortsSystemConfig(next, selectedSection.id, msgBn, msgEn)
                        }
                    )
                }
                ShortsMgmtSectionKey.AD_CONTROL_AND_FORMATS -> {
                    OwnerShortsAdControlAndFormatsPage(
                        config = config,
                        platformAdsEnabled = platformConfig.adsEnabled,
                        isBn = isBn,
                        strings = strings,
                        onUpdateConfig = { next, msgBn, msgEn ->
                            vm.ownerUpdateShortsSystemConfig(next, selectedSection.id, msgBn, msgEn)
                        }
                    )
                }
                ShortsMgmtSectionKey.AD_VIDEO_LIBRARY -> {
                    OwnerShortsAdVideoLibraryPage(
                        adsLibrary = adsLibrary,
                        channels = channels,
                        isBn = isBn,
                        strings = strings,
                        onSaveAd = { ad, uploadCloud, cb -> vm.ownerUpsertShortsAd(ad, uploadCloud, cb) },
                        onSetStatus = { id, status -> vm.ownerSetShortsAdStatus(id, status) }
                    )
                }
                ShortsMgmtSectionKey.CHANNEL_AD_ASSIGNMENT -> {
                    OwnerShortsChannelAdAssignmentPage(
                        adsLibrary = adsLibrary,
                        channels = channels,
                        assignments = assignments,
                        isBn = isBn,
                        strings = strings,
                        onAssign = { adId, chIds, fmt, freq, maxDaily, start, end, cb ->
                            vm.ownerAssignAdToChannels(adId, chIds, fmt, freq, maxDaily, start, end, cb)
                        },
                        onUpdateAssignment = { vm.ownerUpdateChannelAdAssignment(it) },
                        onRemoveAssignment = { vm.ownerRemoveChannelAdAssignment(it) }
                    )
                }
                ShortsMgmtSectionKey.AD_SCHEDULE -> {
                    OwnerShortsAdSchedulePage(
                        config = config,
                        adsLibrary = adsLibrary,
                        assignments = assignments,
                        isBn = isBn,
                        strings = strings,
                        onUpdateConfig = { next, msgBn, msgEn ->
                            vm.ownerUpdateShortsSystemConfig(next, selectedSection.id, msgBn, msgEn)
                        },
                        onUpdateAssignment = { vm.ownerUpdateChannelAdAssignment(it) }
                    )
                }
                ShortsMgmtSectionKey.SHORTS_ANALYTICS -> {
                    ShortsAnalyticsSection(
                        analytics = analytics,
                        isBn = isBn,
                        strings = strings
                    )
                }
                ShortsMgmtSectionKey.AI_ASSISTANT_CONTROL -> {
                    OwnerShortsAiControlPage(
                        config = config,
                        aiPermissions = aiPermissions,
                        recommendations = recommendations,
                        auditLogs = auditLogs,
                        isBn = isBn,
                        strings = strings,
                        onToggleAiPermission = { key, allowed ->
                            val existing = aiPermissions.firstOrNull { it.settingKey == key }
                            vm.ownerUpdateSettingPermission(key, allowed, existing?.requiresOwnerApproval ?: false)
                        },
                        onTriggerAiAnalysis = { vm.ownerTriggerAiShortsRecommendations() },
                        onReviewRecommendation = { recId, action, freq, note ->
                            vm.ownerReviewShortsAiRecommendation(recId, action, freq, note)
                        }
                    )
                }
                ShortsMgmtSectionKey.LANGUAGE_SETTINGS -> {
                    ShortsLanguageAndAuditSection(
                        isBn = isBn,
                        strings = strings,
                        cloudSyncEnabled = platformConfig.cloudSyncEnabled,
                        auditLogs = auditLogs,
                        onSelectLanguage = { vm.setLanguage(it) }
                    )
                }
            }
        }
    }

    if (showAddEffectDialog) {
        AddShortsEffectDialog(
            isBn = isBn,
            onDismiss = { showAddEffectDialog = false },
            onSave = { nameEn, nameBn, category, code ->
                vm.ownerAddShortsEffect(nameEn, nameBn, category, code)
                showAddEffectDialog = false
            }
        )
    }
}

@Composable
fun OwnerGreenRedToggleRow(
    title: String,
    subtitle: String = "",
    icon: ImageVector,
    iconTint: Color = OwnerCyanNeon,
    checked: Boolean,
    isBn: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = OwnerNavyCardInner,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (checked) OwnerGreenActive.copy(alpha = 0.45f) else OwnerRedOff.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = OwnerTextMuted,
                        fontSize = 11.sp
                    )
                }
            }
            OwnerAiTickBadge(allowed = checked)
            OwnerPillSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                onText = if (isBn) "চালু" else "ON",
                offText = if (isBn) "বন্ধ" else "OFF",
                tag = testTag
            )
        }
    }
}

@Composable
private fun ShortsMainControlSection(
    config: ShortsSystemConfigEntity,
    isBn: Boolean,
    strings: com.example.localization.OwnerShortsUiStrings,
    onUpdate: (ShortsSystemConfigEntity, String, String) -> Unit,
    onNavigateSection: (ShortsMgmtSectionKey) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (config.masterEnabled) OwnerGreenActive else OwnerRedOff
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${strings.masterSwitchLabel} — ${if (isBn) "সম্পূর্ণ শর্টস সিস্টেম" else "All Shorts Features"}",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (config.isSystemActive) strings.greenTickLabel else strings.redCrossLabel,
                            color = if (config.isSystemActive) OwnerGreenActive else OwnerRedOff,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OwnerPillSwitch(
                        checked = config.masterEnabled,
                        onCheckedChange = {
                            onUpdate(config.copy(masterEnabled = it), "মাস্টার শর্টস সুইচ পরিবর্তন", "Master Shorts switch toggled")
                        },
                        onText = if (isBn) "চালু" else "ON",
                        offText = if (isBn) "বন্ধ" else "OFF",
                        tag = "shorts_master_switch"
                    )
                }
            }
        }

        // 12 Main Controls
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "শর্টস প্রধান নিয়ন্ত্রণ (১২টি কোর ফিচার)" else "Shorts Main Control (12 Core Features)",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerGreenRedToggleRow(
                        title = if (isBn) "শর্টস সিস্টেম (Shorts System)" else "Shorts System",
                        icon = Icons.Filled.PlayCircle,
                        iconTint = OwnerCyanNeon,
                        checked = config.shortsSystemEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_system"
                    ) { onUpdate(config.copy(shortsSystemEnabled = it), "Shorts System পরিবর্তন", "Toggled Shorts System") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "শর্টস ক্যামেরা (Shorts Camera)" else "Shorts Camera",
                        icon = Icons.Filled.Videocam,
                        iconTint = Color(0xFFFF6D00),
                        checked = config.shortsCameraEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_camera"
                    ) { onUpdate(config.copy(shortsCameraEnabled = it), "Shorts Camera পরিবর্তন", "Toggled Shorts Camera") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "শর্টস আপলোড (Shorts Upload)" else "Shorts Upload",
                        icon = Icons.Filled.CloudUpload,
                        iconTint = OwnerPurpleNeon,
                        checked = config.shortsUploadEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_upload"
                    ) { onUpdate(config.copy(shortsUploadEnabled = it), "Shorts Upload পরিবর্তন", "Toggled Shorts Upload") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "শর্টস এডিটিং (Shorts Editing)" else "Shorts Editing",
                        icon = Icons.Filled.Edit,
                        iconTint = Color(0xFFFFB300),
                        checked = config.shortsEditingEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_editing"
                    ) { onUpdate(config.copy(shortsEditingEnabled = it), "Shorts Editing পরিবর্তন", "Toggled Shorts Editing") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "ক্যামেরা ইফেক্টস (Camera Effects)" else "Camera Effects",
                        icon = Icons.Filled.AutoAwesome,
                        iconTint = OwnerGreenActive,
                        checked = config.cameraEffectsEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_cam_effects"
                    ) { onUpdate(config.copy(cameraEffectsEnabled = it), "Camera Effects পরিবর্তন", "Toggled Camera Effects") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "ভিডিও ফিল্টার (Video Filters)" else "Video Filters",
                        icon = Icons.Filled.FilterVintage,
                        iconTint = OwnerBlueNeon,
                        checked = config.videoFiltersEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_filters"
                    ) { onUpdate(config.copy(videoFiltersEnabled = it), "Video Filters পরিবর্তন", "Toggled Video Filters") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "AR ইফেক্টস (AR Effects)" else "AR Effects",
                        icon = Icons.Filled.FaceRetouchingNatural,
                        iconTint = OwnerMagentaNeon,
                        checked = config.arEffectsEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_ar"
                    ) { onUpdate(config.copy(arEffectsEnabled = it), "AR Effects পরিবর্তন", "Toggled AR Effects") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "বিউটি ইফেক্টস (Beauty Effects)" else "Beauty Effects",
                        icon = Icons.Filled.Mood,
                        iconTint = Color(0xFFEC4899),
                        checked = config.beautyEffectsEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_beauty"
                    ) { onUpdate(config.copy(beautyEffectsEnabled = it), "Beauty Effects পরিবর্তন", "Toggled Beauty Effects") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "অডিও ইফেক্টস (Audio Effects)" else "Audio Effects",
                        icon = Icons.Filled.MusicNote,
                        iconTint = Color(0xFFFF9100),
                        checked = config.audioEffectsEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_audio"
                    ) { onUpdate(config.copy(audioEffectsEnabled = it), "Audio Effects পরিবর্তন", "Toggled Audio Effects") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "ব্যাকগ্রাউন্ড রিমুভ (Background Remove)" else "Background Remove",
                        icon = Icons.Filled.Wallpaper,
                        iconTint = Color(0xFF10B981),
                        checked = config.backgroundRemoveEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_bg_remove"
                    ) { onUpdate(config.copy(backgroundRemoveEnabled = it), "Background Remove পরিবর্তন", "Toggled Background Remove") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "নয়েজ রিমুভাল (Noise Removal)" else "Noise Removal",
                        icon = Icons.Filled.GraphicEq,
                        iconTint = OwnerCyanNeon,
                        checked = config.noiseRemovalEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_noise_remove"
                    ) { onUpdate(config.copy(noiseRemovalEnabled = it), "Noise Removal পরিবর্তন", "Toggled Noise Removal") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "শর্টস রিকমেন্ডেশন (Shorts Recommendation)" else "Shorts Recommendation",
                        icon = Icons.Filled.LocalFireDepartment,
                        iconTint = OwnerRedOff,
                        checked = config.shortsRecommendationEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_recommendation"
                    ) { onUpdate(config.copy(shortsRecommendationEnabled = it), "Shorts Recommendation পরিবর্তন", "Toggled Shorts Recommendation") }

                    OwnerGreenRedToggleRow(
                        title = if (isBn) "শর্টস ভিউয়ার (Shorts Viewer)" else "Shorts Viewer",
                        icon = Icons.Filled.Visibility,
                        iconTint = OwnerBlueNeon,
                        checked = config.shortsViewerEnabled,
                        isBn = isBn,
                        testTag = "shorts_toggle_viewer"
                    ) { onUpdate(config.copy(shortsViewerEnabled = it), "Shorts Viewer পরিবর্তন", "Toggled Shorts Viewer") }
                }
            }
        }

        // Quick Shortcut Grid to All 14 Sections
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "সকল ১৪টি শর্টস ও বিজ্ঞাপন সেকশন" else "All 14 Shorts & Advertisement Sections",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                ShortsMgmtSectionKey.entries.forEachIndexed { index, sec ->
                    Surface(
                        color = OwnerNavyCardInner,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateSection(sec) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${index + 1}. ${sec.title(isBn)}", color = OwnerTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(sec.subtitle(isBn), color = OwnerTextMuted, fontSize = 11.sp)
                            }
                            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = OwnerCyanNeon)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortsCameraSettingsSection(
    config: ShortsSystemConfigEntity,
    isBn: Boolean,
    strings: com.example.localization.OwnerShortsUiStrings,
    onUpdate: (ShortsSystemConfigEntity, String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "ক্যামেরা সেটিংস (১০টি নিয়ন্ত্রণ)" else "Camera Settings (10 Controls)",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerGreenRedToggleRow(if (isBn) "ফ্রন্ট ক্যামেরা (Front Camera)" else "Front Camera", icon = Icons.Filled.CameraFront, checked = config.camFrontEnabled, isBn = isBn, testTag = "cam_front") {
                        onUpdate(config.copy(camFrontEnabled = it), "Front Camera পরিবর্তন", "Toggled Front Camera")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "ব্যাক ক্যামেরা (Back Camera)" else "Back Camera", icon = Icons.Filled.CameraRear, checked = config.camBackEnabled, isBn = isBn, testTag = "cam_back") {
                        onUpdate(config.copy(camBackEnabled = it), "Back Camera পরিবর্তন", "Toggled Back Camera")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "ক্যামেরা সুইচিং (Camera Switching)" else "Camera Switching", icon = Icons.Filled.FlipCameraAndroid, checked = config.camSwitchEnabled, isBn = isBn, testTag = "cam_switch") {
                        onUpdate(config.copy(camSwitchEnabled = it), "Camera Switching পরিবর্তন", "Toggled Camera Switching")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "ফ্ল্যাশ (Flash)" else "Flash", icon = Icons.Filled.FlashOn, checked = config.camFlashEnabled, isBn = isBn, testTag = "cam_flash") {
                        onUpdate(config.copy(camFlashEnabled = it), "Flash পরিবর্তন", "Toggled Flash")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "জুম (Zoom)" else "Zoom", icon = Icons.Filled.ZoomIn, checked = config.camZoomEnabled, isBn = isBn, testTag = "cam_zoom") {
                        onUpdate(config.copy(camZoomEnabled = it), "Zoom পরিবর্তন", "Toggled Zoom")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "ক্যামেরা টাইমার (Camera Timer)" else "Camera Timer", icon = Icons.Filled.Timer, checked = config.camTimerEnabled, isBn = isBn, testTag = "cam_timer") {
                        onUpdate(config.copy(camTimerEnabled = it), "Camera Timer পরিবর্তন", "Toggled Camera Timer")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "ভিডিও রেজোলিউশন (Video Resolution)" else "Video Resolution", icon = Icons.Filled.Hd, checked = config.camResolutionEnabled, isBn = isBn, testTag = "cam_res") {
                        onUpdate(config.copy(camResolutionEnabled = it), "Video Resolution পরিবর্তন", "Toggled Video Resolution")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "ফ্রেম রেট (Frame Rate)" else "Frame Rate", icon = Icons.Filled.ShutterSpeed, checked = config.camFrameRateEnabled, isBn = isBn, testTag = "cam_fps") {
                        onUpdate(config.copy(camFrameRateEnabled = it), "Frame Rate পরিবর্তন", "Toggled Frame Rate")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "রেকর্ডিং কোয়ালিটি (Recording Quality)" else "Recording Quality", icon = Icons.Filled.HighQuality, checked = config.camRecordingQualityEnabled, isBn = isBn, testTag = "cam_quality") {
                        onUpdate(config.copy(camRecordingQualityEnabled = it), "Recording Quality পরিবর্তন", "Toggled Recording Quality")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "ক্যামেরা অ্যাক্সেস (Camera Access)" else "Camera Access", icon = Icons.Filled.NoPhotography, checked = config.camAccessEnabled, isBn = isBn, testTag = "cam_access") {
                        onUpdate(config.copy(camAccessEnabled = it), "Camera Access পরিবর্তন", "Toggled Camera Access")
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortsEffectsStudioSection(
    config: ShortsSystemConfigEntity,
    effects: List<ShortsEffectItemEntity>,
    isBn: Boolean,
    strings: com.example.localization.OwnerShortsUiStrings,
    onToggleEffect: (String, Boolean) -> Unit,
    onRunAiCompat: (String) -> Unit,
    onOpenAddEffect: () -> Unit
) {
    var selectedCat by remember { mutableStateOf("ALL") }
    val cats = listOf("ALL", "FACE", "BEAUTY", "FUNNY", "3D", "AR", "BACKGROUND")
    val filtered = remember(effects, selectedCat) {
        if (selectedCat == "ALL") effects else effects.filter { it.category.equals(selectedCat, ignoreCase = true) }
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
                            text = if (isBn) "ইফেক্টস স্টুডিও (Effects Studio)" else "Effects Studio",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (config.effectiveEffectsEnabled) strings.greenTickLabel else strings.redCrossLabel,
                            color = if (config.effectiveEffectsEnabled) OwnerGreenActive else OwnerRedOff,
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = onOpenAddEffect,
                        colors = ButtonDefaults.buttonColors(containerColor = OwnerBlueNeon),
                        modifier = Modifier.testTag("shorts_add_effect_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "নতুন ইফেক্ট" else "Add New Effect", fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cats.forEach { c ->
                        val active = selectedCat == c
                        FilterChip(
                            selected = active,
                            onClick = { selectedCat = c },
                            label = { Text(if (c == "ALL") (if (isBn) "সবগুলো" else "All Effects") else c, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { fx ->
            val gradient = when (fx.category.uppercase()) {
                "BEAUTY" -> Brush.linearGradient(listOf(Color(0xFFEC4899), Color(0xFF8B5CF6)))
                "FUNNY" -> Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFEF4444)))
                "3D" -> Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFF06B6D4)))
                "AR" -> Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF3B82F6)))
                "BACKGROUND" -> Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF1E3A8A)))
                else -> Brush.linearGradient(listOf(Color(0xFFD946EF), Color(0xFF2563EB)))
            }
            OwnerGlowCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (fx.isEnabled) OwnerGreenActive.copy(alpha = 0.55f) else OwnerRedOff.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(gradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = fx.nameEn,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isBn) "${fx.nameBn} (${fx.nameEn})" else fx.nameEn,
                                color = OwnerTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Surface(color = OwnerNavyCardInner, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = fx.category,
                                    color = OwnerCyanNeon,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = fx.aiCompatibilityNote,
                            color = OwnerTextMuted,
                            fontSize = 11.sp,
                            maxLines = 2
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { onRunAiCompat(fx.id) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (isBn) "AI সামঞ্জস্য যাচাই" else "AI Compatibility Check",
                                    color = OwnerCyanNeon,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    OwnerPillSwitch(
                        checked = fx.isEnabled,
                        onCheckedChange = { onToggleEffect(fx.id, it) },
                        onText = if (isBn) "চালু" else "ON",
                        offText = if (isBn) "বন্ধ" else "OFF",
                        tag = "effect_switch_${fx.id}"
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortsFilterManagementSection(
    config: ShortsSystemConfigEntity,
    isBn: Boolean,
    strings: com.example.localization.OwnerShortsUiStrings,
    onUpdate: (ShortsSystemConfigEntity, String, String) -> Unit
) {
    val disabledSet = remember(config.disabledFiltersCsv) { config.disabledFilterNames() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "ফিল্টার ব্যবস্থাপনা (Filter Management)" else "Filter Management",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Text(
                    text = if (isBn) "এখানে বন্ধ (Red) ফিল্টারগুলো শর্টস ক্যামেরা ও এডিটরে প্রদর্শিত হবে না।" else "Disabled filters are hidden from Shorts Camera & Editor.",
                    color = OwnerTextMuted,
                    fontSize = 12.sp
                )
            }
        }
        items(ShortColorFilter.entries) { filter ->
            val isEnabled = filter.name.uppercase() !in disabledSet
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val filterSwatchColor = when (filter) {
                        ShortColorFilter.ORIGINAL -> OwnerBorderBlue
                        ShortColorFilter.NEON_PURPLE -> Color(0xFF8B2CFF)
                        ShortColorFilter.CYBER_CYAN -> Color(0xFF00E5FF)
                        ShortColorFilter.MAGENTA_GLOW -> Color(0xFFE024FF)
                        ShortColorFilter.CINEMA -> Color(0xFF1565C0)
                        ShortColorFilter.VIVID -> Color(0xFFFF5722)
                        ShortColorFilter.WARM -> Color(0xFFFFB300)
                        ShortColorFilter.MONO -> Color(0xFF546E7A)
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(filterSwatchColor.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Palette, contentDescription = filter.labelEn, tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isBn) filter.labelBn else filter.labelEn, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(filter.name, color = OwnerTextMuted, fontSize = 11.sp)
                    }
                    OwnerAiTickBadge(allowed = isEnabled)
                    OwnerPillSwitch(
                        checked = isEnabled,
                        onCheckedChange = { enable ->
                            val nextSet = disabledSet.toMutableSet()
                            if (enable) nextSet.remove(filter.name.uppercase()) else nextSet.add(filter.name.uppercase())
                            onUpdate(
                                config.copy(disabledFiltersCsv = nextSet.joinToString(",")),
                                "ফিল্টার ${filter.labelBn} ${if (enable) "চালু" else "বন্ধ"}",
                                "Filter ${filter.labelEn} turned ${if (enable) "ON" else "OFF"}"
                            )
                        },
                        onText = if (isBn) "চালু" else "ON",
                        offText = if (isBn) "বন্ধ" else "OFF",
                        tag = "filter_toggle_${filter.name}"
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortsAudioVoiceSection(
    config: ShortsSystemConfigEntity,
    isBn: Boolean,
    strings: com.example.localization.OwnerShortsUiStrings,
    onUpdate: (ShortsSystemConfigEntity, String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(if (isBn) "অডিও ও ভয়েস ইফেক্টস নিয়ন্ত্রণ" else "Audio & Voice Effects Control", color = OwnerTextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerGreenRedToggleRow(if (isBn) "ভয়েস রেকর্ডিং ও ভয়েসওভার (Voice)" else "Voiceover & Voice FX", icon = Icons.Filled.Mic, checked = config.audioVoiceEnabled, isBn = isBn, testTag = "audio_voice") {
                        onUpdate(config.copy(audioVoiceEnabled = it), "Voiceover পরিবর্তন", "Toggled Voiceover")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "মিউজিক লাইব্রেরি (Music)" else "Music Library", icon = Icons.Filled.LibraryMusic, checked = config.audioMusicLibraryEnabled, isBn = isBn, testTag = "audio_music") {
                        onUpdate(config.copy(audioMusicLibraryEnabled = it), "Music Library পরিবর্তন", "Toggled Music Library")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "সাউন্ড ইফেক্টস (SFX Effects)" else "Sound Effects (SFX)", icon = Icons.Filled.GraphicEq, checked = config.audioSfxEnabled, isBn = isBn, testTag = "audio_sfx") {
                        onUpdate(config.copy(audioSfxEnabled = it), "SFX পরিবর্তন", "Toggled Sound Effects")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "ডিজে ও ভয়েস রিমিক্স (DJ Mode)" else "DJ & Voice Pitch Remix", icon = Icons.Filled.Headphones, checked = config.audioDjRemixEnabled, isBn = isBn, testTag = "audio_dj") {
                        onUpdate(config.copy(audioDjRemixEnabled = it), "DJ Remix পরিবর্তন", "Toggled DJ Remix")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "নয়েজ রিমুভাল (Noise Removal)" else "Noise Removal (DSP)", icon = Icons.Filled.NoiseControlOff, checked = config.noiseRemovalEnabled, isBn = isBn, testTag = "audio_noise_dsp") {
                        onUpdate(config.copy(noiseRemovalEnabled = it), "Noise Removal পরিবর্তন", "Toggled Noise Removal")
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortsVideoEditingSection(
    config: ShortsSystemConfigEntity,
    isBn: Boolean,
    strings: com.example.localization.OwnerShortsUiStrings,
    onUpdate: (ShortsSystemConfigEntity, String, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(if (isBn) "ভিডিও এডিটিং নিয়ন্ত্রণ" else "Video Editing Control", color = OwnerTextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerGreenRedToggleRow(if (isBn) "ভিডিও ট্রিম (Trim)" else "Trim Video", icon = Icons.Filled.ContentCut, checked = config.editTrimEnabled, isBn = isBn, testTag = "edit_trim") {
                        onUpdate(config.copy(editTrimEnabled = it), "Trim পরিবর্তন", "Toggled Trim")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "ক্রপ ও রেশিও (Crop)" else "Crop & Ratio", icon = Icons.Filled.Crop, checked = config.editCropEnabled, isBn = isBn, testTag = "edit_crop") {
                        onUpdate(config.copy(editCropEnabled = it), "Crop পরিবর্তন", "Toggled Crop")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "স্পিড কন্ট্রোল (Speed)" else "Playback Speed (0.5x–2x)", icon = Icons.Filled.Speed, checked = config.editSpeedEnabled, isBn = isBn, testTag = "edit_speed") {
                        onUpdate(config.copy(editSpeedEnabled = it), "Speed পরিবর্তন", "Toggled Speed")
                    }
                    OwnerGreenRedToggleRow(if (isBn) "টেক্সট ওভারলে (Text)" else "Text & Stickers Overlay", icon = Icons.Filled.TextFields, checked = config.editTextOverlayEnabled, isBn = isBn, testTag = "edit_text") {
                        onUpdate(config.copy(editTextOverlayEnabled = it), "Text Overlay পরিবর্তন", "Toggled Text Overlay")
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortsUploadSettingsSection(
    config: ShortsSystemConfigEntity,
    isBn: Boolean,
    strings: com.example.localization.OwnerShortsUiStrings,
    onUpdate: (ShortsSystemConfigEntity, String, String) -> Unit
) {
    var maxDuration by remember(config.uploadMaxDurationSec) { mutableStateOf(config.uploadMaxDurationSec.toString()) }
    var maxSizeMb by remember(config.uploadMaxSizeMb) { mutableStateOf(config.uploadMaxSizeMb.toString()) }
    var formatsCsv by remember(config.uploadAllowedFormatsCsv) { mutableStateOf(config.uploadAllowedFormatsCsv) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(if (isBn) "শর্টস আপলোড সেটিংস" else "Shorts Upload Settings", color = OwnerTextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                OutlinedTextField(
                    value = maxDuration,
                    onValueChange = { maxDuration = it.filter(Char::isDigit) },
                    label = { Text(if (isBn) "সর্বোচ্চ সময়সীমা (সেকেন্ড)" else "Max Duration (Seconds)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = maxSizeMb,
                    onValueChange = { maxSizeMb = it.filter(Char::isDigit) },
                    label = { Text(if (isBn) "সর্বোচ্চ ফাইল সাইজ (MB)" else "Max File Size (MB)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = formatsCsv,
                    onValueChange = { formatsCsv = it },
                    label = { Text(if (isBn) "অনুমোদিত ফরম্যাট (CSV)" else "Allowed Formats (CSV)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Button(
                    onClick = {
                        onUpdate(
                            config.copy(
                                uploadMaxDurationSec = maxDuration.toIntOrNull() ?: 180,
                                uploadMaxSizeMb = maxSizeMb.toIntOrNull() ?: 500,
                                uploadAllowedFormatsCsv = formatsCsv.ifBlank { "mp4,mov,mkv" }
                            ),
                            "শর্টস আপলোড সীমা আপডেট",
                            "Updated Shorts upload limits"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OwnerBlueNeon),
                    modifier = Modifier.fillMaxWidth().testTag("save_shorts_upload_limits")
                ) {
                    Text(strings.saveBtn)
                }
            }
        }
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                OwnerGreenRedToggleRow(if (isBn) "প্রকাশের আগে মালিকের অনুমোদন প্রয়োজন" else "Require Owner Approval Before Publish", icon = Icons.Filled.VerifiedUser, checked = config.uploadRequireOwnerApproval, isBn = isBn, testTag = "upload_req_approval") {
                    onUpdate(config.copy(uploadRequireOwnerApproval = it), "Owner approval নীতি পরিবর্তন", "Toggled Owner approval gate")
                }
                OwnerGreenRedToggleRow(if (isBn) "গ্যালারি থেকে ভিডিও নির্বাচন" else "Allow Gallery Pick", icon = Icons.Filled.PhotoLibrary, checked = config.uploadAllowGalleryPick, isBn = isBn, testTag = "upload_gallery_pick") {
                    onUpdate(config.copy(uploadAllowGalleryPick = it), "Gallery pick পরিবর্তন", "Toggled Gallery pick")
                }
                OwnerGreenRedToggleRow(if (isBn) "কভার ছবি যুক্ত করা" else "Allow Custom Cover Thumbnail", icon = Icons.Filled.Image, checked = config.uploadAllowCoverImage, isBn = isBn, testTag = "upload_cover_img") {
                    onUpdate(config.copy(uploadAllowCoverImage = it), "Cover image পরিবর্তন", "Toggled Cover image")
                }
                OwnerGreenRedToggleRow(if (isBn) "ক্লাউড স্টোরেজ আপলোড বাধ্যতামূলক" else "Require Cloud Storage Upload", icon = Icons.Filled.CloudDone, checked = config.uploadRequireCloudStorage, isBn = isBn, testTag = "upload_cloud_req") {
                    onUpdate(config.copy(uploadRequireCloudStorage = it), "Cloud storage নীতি পরিবর্তন", "Toggled Cloud storage requirement")
                }
            }
        }
    }
}

@Composable
private fun ShortsAnalyticsSection(
    analytics: ShortsManagementAnalyticsSummary,
    isBn: Boolean,
    strings: com.example.localization.OwnerShortsUiStrings
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(if (isBn) "শর্টস ও বিজ্ঞাপন অ্যানালিটিক্স (রিয়েল ডেটা)" else "Shorts & Advertisement Analytics (Live DB)", color = OwnerTextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortsStatMiniBox(if (isBn) "মোট শর্টস" else "Total Shorts", analytics.totalShortsCount.toString(), OwnerCyanNeon, Modifier.weight(1f))
                    ShortsStatMiniBox(if (isBn) "মোট ভিউ" else "Total Views", formatCompactOwner(analytics.totalShortViews), OwnerGreenActive, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortsStatMiniBox(if (isBn) "মোট লাইক" else "Total Likes", formatCompactOwner(analytics.totalShortLikes), OwnerMagentaNeon, Modifier.weight(1f))
                    ShortsStatMiniBox(if (isBn) "মোট কমেন্ট" else "Comments", formatCompactOwner(analytics.totalShortComments), OwnerBlueNeon, Modifier.weight(1f))
                }
            }
        }
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(if (isBn) "বিজ্ঞাপন পারফরম্যান্স সারসংক্ষেপ" else "Advertisement Performance Summary", color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortsStatMiniBox(if (isBn) "লাইব্রেরি অ্যাড" else "Ads Library", "${analytics.livePublishedAdsCount}/${analytics.totalAdsInLibrary}", OwnerPurpleNeon, Modifier.weight(1f))
                    ShortsStatMiniBox(if (isBn) "চ্যানেল বরাদ্দ" else "Assignments", analytics.activeChannelAssignmentsCount.toString(), OwnerCyanNeon, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortsStatMiniBox(if (isBn) "ইমপ্রেশন" else "Impressions", formatCompactOwner(analytics.totalAdImpressions), OwnerGreenActive, Modifier.weight(1f))
                    ShortsStatMiniBox(if (isBn) "স্কিপ হার" else "Skip Rate", "${"%.1f".format(analytics.skipRatePercent)}%", OwnerRedOff, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShortsStatMiniBox(if (isBn) "সমাপ্তি হার" else "Completion", "${"%.1f".format(analytics.completionRatePercent)}%", OwnerGreenActive, Modifier.weight(1f))
                    ShortsStatMiniBox("CTR", "${"%.1f".format(analytics.ctrPercent)}%", OwnerCyanNeon, Modifier.weight(1f))
                }
            }
        }
        if (analytics.topShorts.isNotEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(if (isBn) "শীর্ষ শর্টস ভিডিও" else "Top Performing Shorts", color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    analytics.topShorts.forEach { v ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(v.title, color = OwnerTextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("${v.views} views • ${v.likes} likes", color = OwnerCyanNeon, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortsStatMiniBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = OwnerNavyCardInner,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = OwnerTextMuted, fontSize = 11.sp)
            Text(value, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
        }
    }
}

@Composable
private fun ShortsLanguageAndAuditSection(
    isBn: Boolean,
    strings: com.example.localization.OwnerShortsUiStrings,
    cloudSyncEnabled: Boolean,
    auditLogs: List<ShortsManagementAuditLogEntity>,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(strings.languageSwitchTitle, color = OwnerTextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text(
                    text = if (isBn) "এখানে ভাষা পরিবর্তন করলে অ্যাপের সম্পূর্ণ Owner Box একসাথে পরিবর্তিত হবে।" else "Switching language updates the entire Owner Box immediately.",
                    color = OwnerTextMuted,
                    fontSize = 12.sp
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onSelectLanguage(AppLanguage.BENGALI) },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isBn) OwnerGreenActive else OwnerNavyCardInner),
                        modifier = Modifier.weight(1f).testTag("lang_btn_bn")
                    ) {
                        Text(strings.languageBangla, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                        colors = ButtonDefaults.buttonColors(containerColor = if (!isBn) OwnerGreenActive else OwnerNavyCardInner),
                        modifier = Modifier.weight(1f).testTag("lang_btn_en")
                    ) {
                        Text(strings.languageEnglish, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(strings.cloudStorageTitle, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                    text = if (cloudSyncEnabled) (if (isBn) "✓ Room DB + Cloud Firestore সিঙ্ক সক্রিয়" else "✓ Room DB + Cloud Firestore sync active")
                    else (if (isBn) "✕ ক্লাউড সিঙ্ক সাময়িক বন্ধ (Room লোকালে সংরক্ষিত হচ্ছে)" else "✕ Cloud sync paused (Saving locally in Room DB)"),
                    color = if (cloudSyncEnabled) OwnerGreenActive else OwnerCyanNeon,
                    fontSize = 12.sp
                )
            }
        }
        item {
            Text(strings.activityLogTitle, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        if (auditLogs.isEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(strings.noDataFound, color = OwnerTextMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(auditLogs, key = { it.id }) { log ->
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Surface(
                            color = if (log.actorRole == "APP_OWNER") OwnerBlueNeon else OwnerPurpleNeon,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(log.actorRole, color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                        Text(formatRelativeTimeOwner(log.timestampMs, isBn), color = OwnerTextMuted, fontSize = 11.sp)
                    }
                    Text(if (isBn) log.summaryBn else log.summaryEn, color = OwnerTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    if (log.previousValue.isNotBlank() || log.newValue.isNotBlank()) {
                        Text("${log.previousValue} → ${log.newValue}", color = OwnerTextMuted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddShortsEffectDialog(
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var nameEn by remember { mutableStateOf("") }
    var nameBn by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("AR") }
    val categories = listOf("FACE", "BEAUTY", "FUNNY", "3D", "AR", "BACKGROUND")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBn) "নতুন ইফেক্ট যোগ করুন" else "Add New Effect") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(if (isBn) "ইংরেজি নাম (উদা: Cyber Spark)" else "Effect Name (English)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameBn,
                    onValueChange = { nameBn = it },
                    label = { Text(if (isBn) "বাংলা নাম (উদা: সাইবার স্পার্ক)" else "Effect Name (Bangla)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(if (isBn) "ক্যাটাগরি:" else "Category:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, fontSize = 11.sp) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nameEn.isNotBlank()) {
                        onSave(nameEn, nameBn, category, nameEn.uppercase().replace(" ", "_"))
                    }
                }
            ) {
                Text(if (isBn) "যোগ করুন" else "Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        }
    )
}
