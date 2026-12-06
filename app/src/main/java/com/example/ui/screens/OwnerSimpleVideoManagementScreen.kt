package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.data.local.SimpleVideoConfigEntity
import com.example.data.local.VideoCategoryEntity
import com.example.data.local.VideoEntity
import com.example.model.ContentType
import com.example.model.PublishStatus
import com.example.ui.components.formatDuration
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

/**
 * Owner Box -> All App Settings -> Video Management
 * Strictly keeps Simple Video Management separate from Shorts Management.
 */
@Composable
fun OwnerVideoManagementHubScreen(
    vm: TuboxViewModel,
    isBn: Boolean,
    onBack: () -> Unit,
    onOpenSimpleVideo: () -> Unit,
    onOpenShortsNotice: () -> Unit
) {
    val simpleConfig by vm.simpleVideoConfig.collectAsStateWithLifecycle()
    val analytics by vm.simpleVideoAnalytics.collectAsStateWithLifecycle()
    val platformConfig by vm.platformConfig.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OwnerNavyBg)
            .testTag("owner_video_management_hub"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("owner_video_mgmt_back_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isBn) "ফিরে যান" else "Back",
                        tint = OwnerTextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "ভিডিও ম্যানেজমেন্ট" else "Video Management",
                        color = OwnerTextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = "Owner Box → All App Settings → Video Management",
                        color = OwnerTextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Primary Entry: Simple Video
        item {
            val active = simpleConfig.isSystemActive
            OwnerGlowCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_open_simple_video_card"),
                borderColor = if (active) OwnerGreenActive.copy(alpha = 0.7f) else OwnerRedOff.copy(alpha = 0.7f),
                onClick = onOpenSimpleVideo
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(OwnerHeroBannerBrush),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.OndemandVideo,
                            contentDescription = "Simple Video",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Simple Video",
                                color = OwnerTextPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                            Surface(
                                color = if (active) OwnerGreenActive else OwnerRedOff,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (active) "ACTIVE" else "OFF",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isBn) {
                                "সাধারণ ভিডিও আপলোড, প্লেয়ার, ক্যাটাগরি, ভিজিবিলিটি ও অ্যানালিটিক্স (${analytics.totalUploadedVideos}টি ভিডিও)"
                            } else {
                                "Standard video upload, player, categories, visibility & analytics (${analytics.totalUploadedVideos} videos)"
                            },
                            color = OwnerTextMuted,
                            fontSize = 12.sp
                        )
                    }
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = "Open Simple Video",
                        tint = OwnerCyanNeon
                    )
                }
            }
        }

        // Separate Shorts Management Notice / Link (keeps Shorts strictly separate from Simple Video)
        item {
            OwnerGlowCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_video_mgmt_shorts_separate_card"),
                borderColor = OwnerBorderBlue,
                onClick = onOpenShortsNotice
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(OwnerPurpleNeon.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.VideoLibrary,
                            contentDescription = "Shorts Management",
                            tint = OwnerMagentaNeon,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "Shorts Management (পৃথক সিস্টেম)" else "Shorts Management (Separate)",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (isBn) {
                                "শর্টস ক্যামেরা, AR ও ইফেক্টস আলাদা সেকশনে সংরক্ষিত • ${if (platformConfig.shortsEnabled) "চালু" else "বন্ধ"}"
                            } else {
                                "Shorts camera, AR & effects stay separated • ${if (platformConfig.shortsEnabled) "ON" else "OFF"}"
                            },
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = OwnerTextMuted)
                }
            }
        }
    }
}

/**
 * Owner Box -> All App Settings -> Video Management -> Simple Video
 * Clean Card Layout matching the Owner Box design + Green ON / Red OFF pill switches.
 * Strictly excludes Shorts Editing / Camera Effects / AR / Filter controls.
 */
@Composable
fun OwnerSimpleVideoManagementScreen(
    vm: TuboxViewModel,
    isBn: Boolean,
    onBack: () -> Unit
) {
    val config by vm.simpleVideoConfig.collectAsStateWithLifecycle()
    val categories by vm.videoCategories.collectAsStateWithLifecycle()
    val allVideos by vm.allVideos.collectAsStateWithLifecycle()
    val analytics by vm.simpleVideoAnalytics.collectAsStateWithLifecycle()

    val simpleVideos = remember(allVideos) {
        allVideos.filter { it.contentType == ContentType.LONG }
    }

    var formatsCsvDraft by remember(config.allowedFormatsCsv) { mutableStateOf(config.allowedFormatsCsv) }
    var maxSizeMbDraft by remember(config.maxSizeMb) { mutableStateOf(config.maxSizeMb.toString()) }
    var maxDurationMinDraft by remember(config.maxDurationSeconds) {
        mutableStateOf(((config.maxDurationSeconds / 60L).coerceAtLeast(1L)).toString())
    }
    var newCategoryName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<VideoCategoryEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    fun updateCfg(transform: (SimpleVideoConfigEntity) -> SimpleVideoConfigEntity) {
        vm.ownerUpdateSimpleVideoConfig(transform(config))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OwnerNavyBg)
            .testTag("owner_simple_video_management_screen"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Back Breadcrumb
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("owner_simple_video_back_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isBn) "ফিরে যান" else "Back",
                        tint = OwnerTextPrimary
                    )
                }
                Text(
                    text = "Owner Box → All App Settings → Video Management → Simple Video",
                    color = OwnerTextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Hero Banner Card (matching reference screenshot)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(OwnerHeroBannerBrush)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.SmartDisplay,
                                contentDescription = "Simple Video Management",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Simple Video Management",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp
                        )
                        Text(
                            text = if (isBn) "সাধারণ ভিডিও আপলোড, প্লেয়ার ও দর্শক নিয়ন্ত্রণ"
                            else "Standard Video Upload, Player & Viewer Control",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 11.sp
                        )
                    }
                    Surface(
                        color = if (config.isSystemActive) OwnerGreenActive else OwnerRedOff,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("simple_video_hero_status_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (config.isSystemActive) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (config.isSystemActive) "ACTIVE" else "OFF",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // Section 2: Simple Video Main Control (Master Switch + 12 Green ON / Red OFF Switches)
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = OwnerCyanNeon)
                        Column {
                            Text(
                                text = "Simple Video Main Control",
                                color = OwnerTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = if (isBn) "সকল সাধারণ ভিডিও ফিচারের মাস্টার ও ব্যক্তিগত সুইচ"
                                else "Master switch & individual feature controls",
                                color = OwnerTextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Master",
                            color = OwnerTextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        OwnerPillSwitch(
                            checked = config.masterEnabled,
                            onCheckedChange = { enabled -> updateCfg { it.copy(masterEnabled = enabled) } },
                            onText = "ON",
                            offText = "OFF",
                            tag = "simple_video_master_switch"
                        )
                    }
                }

                HorizontalDivider(color = OwnerBorderBlue.copy(alpha = 0.5f))

                val mainRows = listOf(
                    SimpleSwitchSpec(
                        icon = Icons.Filled.PowerSettingsNew,
                        tint = OwnerCyanNeon,
                        label = "Simple Video System",
                        checked = config.simpleVideoSystemEnabled,
                        tag = "sv_main_system"
                    ) { v -> updateCfg { it.copy(simpleVideoSystemEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.CloudUpload,
                        tint = OwnerBlueNeon,
                        label = "Video Upload",
                        checked = config.videoUploadEnabled,
                        tag = "sv_main_upload"
                    ) { v -> updateCfg { it.copy(videoUploadEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.PlayCircle,
                        tint = OwnerPurpleNeon,
                        label = "Video Player",
                        checked = config.videoPlayerEnabled,
                        tag = "sv_main_player"
                    ) { v -> updateCfg { it.copy(videoPlayerEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.HighQuality,
                        tint = OwnerCyanNeon,
                        label = "Video Quality",
                        checked = config.videoQualityEnabled,
                        tag = "sv_main_quality"
                    ) { v -> updateCfg { it.copy(videoQualityEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.Image,
                        tint = OwnerMagentaNeon,
                        label = "Video Thumbnail",
                        checked = config.videoThumbnailEnabled,
                        tag = "sv_main_thumbnail"
                    ) { v -> updateCfg { it.copy(videoThumbnailEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.Description,
                        tint = OwnerCyanNeon,
                        label = "Video Description",
                        checked = config.videoDescriptionEnabled,
                        tag = "sv_main_description"
                    ) { v -> updateCfg { it.copy(videoDescriptionEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.Category,
                        tint = OwnerGreenActive,
                        label = "Video Category",
                        checked = config.videoCategoryEnabled,
                        tag = "sv_main_category"
                    ) { v -> updateCfg { it.copy(videoCategoryEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.ThumbUp,
                        tint = OwnerMagentaNeon,
                        label = "Like",
                        checked = config.likeEnabled,
                        tag = "sv_main_like"
                    ) { v -> updateCfg { it.copy(likeEnabled = v, interactionLikeEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.Comment,
                        tint = OwnerCyanNeon,
                        label = "Comment",
                        checked = config.commentEnabled,
                        tag = "sv_main_comment"
                    ) { v -> updateCfg { it.copy(commentEnabled = v, interactionCommentEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.Share,
                        tint = OwnerBlueNeon,
                        label = "Share",
                        checked = config.shareEnabled,
                        tag = "sv_main_share"
                    ) { v -> updateCfg { it.copy(shareEnabled = v, interactionShareEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.Bookmark,
                        tint = OwnerGoldCrown,
                        label = "Save",
                        checked = config.saveEnabled,
                        tag = "sv_main_save"
                    ) { v -> updateCfg { it.copy(saveEnabled = v, interactionSaveEnabled = v) } },
                    SimpleSwitchSpec(
                        icon = Icons.Filled.Flag,
                        tint = OwnerRedOff,
                        label = "Report",
                        checked = config.reportEnabled,
                        tag = "sv_main_report"
                    ) { v -> updateCfg { it.copy(reportEnabled = v, interactionReportEnabled = v) } }
                )

                mainRows.forEach { row ->
                    SimpleVideoSwitchRow(spec = row)
                }
            }
        }

        // Section 3: Simple Video Upload Settings & Validation Rules
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, tint = OwnerCyanNeon)
                    Column {
                        Text(
                            text = "Simple Video Upload Settings",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (isBn) "আপলোডের আগে Format, Size, Duration ও Resolution যাচাই"
                            else "Pre-upload validation & cloud upload progress behavior",
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                HorizontalDivider(color = OwnerBorderBlue.copy(alpha = 0.5f))

                SimpleVideoSwitchRow(
                    SimpleSwitchSpec(Icons.Filled.MovieFilter, OwnerCyanNeon, "Format Validation", config.validateFormat, "sv_val_format") { v ->
                        updateCfg { it.copy(validateFormat = v) }
                    }
                )
                SimpleVideoSwitchRow(
                    SimpleSwitchSpec(Icons.Filled.SdStorage, OwnerPurpleNeon, "File Size Limit Check", config.validateSize, "sv_val_size") { v ->
                        updateCfg { it.copy(validateSize = v) }
                    }
                )
                SimpleVideoSwitchRow(
                    SimpleSwitchSpec(Icons.Filled.Timer, OwnerMagentaNeon, "Duration Limit Check", config.validateDuration, "sv_val_duration") { v ->
                        updateCfg { it.copy(validateDuration = v) }
                    }
                )
                SimpleVideoSwitchRow(
                    SimpleSwitchSpec(Icons.Filled.AspectRatio, OwnerBlueNeon, "Resolution Check", config.validateResolution, "sv_val_resolution") { v ->
                        updateCfg { it.copy(validateResolution = v) }
                    }
                )
                SimpleVideoSwitchRow(
                    SimpleSwitchSpec(Icons.Filled.CloudDone, OwnerGreenActive, "Require Cloud Storage Upload", config.cloudUploadRequired, "sv_cloud_req") { v ->
                        updateCfg { it.copy(cloudUploadRequired = v) }
                    }
                )

                OutlinedTextField(
                    value = formatsCsvDraft,
                    onValueChange = { formatsCsvDraft = it },
                    label = { Text("Allowed Formats CSV") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxSizeMbDraft,
                        onValueChange = { maxSizeMbDraft = it.filter(Char::isDigit) },
                        label = { Text("Max Size (MB)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxDurationMinDraft,
                        onValueChange = { maxDurationMinDraft = it.filter(Char::isDigit) },
                        label = { Text("Max Duration (Min)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        val sizeMb = maxSizeMbDraft.toIntOrNull()?.coerceIn(10, 50_000) ?: config.maxSizeMb
                        val durSec = (maxDurationMinDraft.toLongOrNull()?.coerceIn(1L, 1440L) ?: 180L) * 60L
                        updateCfg {
                            it.copy(
                                allowedFormatsCsv = formatsCsvDraft.trim().ifBlank { "mp4,mkv,mov,webm,3gp" },
                                maxSizeMb = sizeMb,
                                maxDurationSeconds = durSec
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OwnerBlueNeon, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("sv_save_upload_rules_btn")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "আপলোড নিয়ম সেভ করুন" else "Save Upload Rules")
                }
            }
        }

        // Section 4: Video Player Settings
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.SlowMotionVideo, contentDescription = null, tint = OwnerCyanNeon)
                    Column {
                        Text(
                            text = "Video Player Settings",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (isBn) "প্লেয়ারের সকল কন্ট্রোল চালু/বন্ধ করুন"
                            else "Control every playback control in Video Player",
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                HorizontalDivider(color = OwnerBorderBlue.copy(alpha = 0.5f))

                val playerRows = listOf(
                    SimpleSwitchSpec(Icons.Filled.PlayArrow, OwnerGreenActive, "Play / Pause", config.playerPlayPauseEnabled, "sv_player_play_pause") { v ->
                        updateCfg { it.copy(playerPlayPauseEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.Fullscreen, OwnerCyanNeon, "Full Screen", config.playerFullScreenEnabled, "sv_player_fullscreen") { v ->
                        updateCfg { it.copy(playerFullScreenEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.VolumeUp, OwnerBlueNeon, "Volume Control", config.playerVolumeEnabled, "sv_player_volume") { v ->
                        updateCfg { it.copy(playerVolumeEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.Hd, OwnerMagentaNeon, "Video Quality Selection", config.playerQualitySelectionEnabled, "sv_player_quality") { v ->
                        updateCfg { it.copy(playerQualitySelectionEnabled = v, videoQualityEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.LinearScale, OwnerCyanNeon, "Progress Bar", config.playerProgressBarEnabled, "sv_player_progress") { v ->
                        updateCfg { it.copy(playerProgressBarEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.Speed, OwnerPurpleNeon, "Playback Speed", config.playerPlaybackSpeedEnabled, "sv_player_speed") { v ->
                        updateCfg { it.copy(playerPlaybackSpeedEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.PlayCircleFilled, OwnerGreenActive, "Auto Play", config.playerAutoPlayEnabled, "sv_player_autoplay") { v ->
                        updateCfg { it.copy(playerAutoPlayEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.ClosedCaption, OwnerGoldCrown, "Caption / Subtitle", config.playerCaptionEnabled, "sv_player_caption") { v ->
                        updateCfg { it.copy(playerCaptionEnabled = v) }
                    }
                )
                playerRows.forEach { SimpleVideoSwitchRow(it) }
            }
        }

        // Section 5: Viewer Interaction Settings
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.TouchApp, contentDescription = null, tint = OwnerMagentaNeon)
                    Column {
                        Text(
                            text = "Viewer Interaction Settings",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (isBn) "ভিডিও দেখার সময় দর্শকদের অ্যাকশন নিয়ন্ত্রণ"
                            else "Viewer engagement toggles on Video Watch screen",
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                HorizontalDivider(color = OwnerBorderBlue.copy(alpha = 0.5f))

                val interactionRows = listOf(
                    SimpleSwitchSpec(Icons.Filled.ThumbUp, OwnerMagentaNeon, "Like / Unlike", config.interactionLikeEnabled, "sv_int_like") { v ->
                        updateCfg { it.copy(interactionLikeEnabled = v, likeEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.Comment, OwnerCyanNeon, "Comment", config.interactionCommentEnabled, "sv_int_comment") { v ->
                        updateCfg { it.copy(interactionCommentEnabled = v, commentEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.Share, OwnerBlueNeon, "Share", config.interactionShareEnabled, "sv_int_share") { v ->
                        updateCfg { it.copy(interactionShareEnabled = v, shareEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.Bookmark, OwnerGoldCrown, "Save Video", config.interactionSaveEnabled, "sv_int_save") { v ->
                        updateCfg { it.copy(interactionSaveEnabled = v, saveEnabled = v) }
                    },
                    SimpleSwitchSpec(Icons.Filled.Report, OwnerRedOff, "Report Video", config.interactionReportEnabled, "sv_int_report") { v ->
                        updateCfg { it.copy(interactionReportEnabled = v, reportEnabled = v) }
                    }
                )
                interactionRows.forEach { SimpleVideoSwitchRow(it) }
            }
        }

        // Section 6: Video Visibility Control
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, tint = OwnerCyanNeon)
                    Column {
                        Text(
                            text = "Video Visibility Control",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (isBn) "আপলোডের সময় অনুমোদিত ভিজিবিলিটি ও Owner অনুমোদন নিয়ম"
                            else "Allowed visibility modes & Owner Approval gate",
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                HorizontalDivider(color = OwnerBorderBlue.copy(alpha = 0.5f))

                SimpleVideoSwitchRow(
                    SimpleSwitchSpec(Icons.Filled.Public, OwnerGreenActive, "Public", config.visibilityPublicEnabled, "sv_vis_public") { v ->
                        updateCfg { it.copy(visibilityPublicEnabled = v) }
                    }
                )
                SimpleVideoSwitchRow(
                    SimpleSwitchSpec(Icons.Filled.Lock, OwnerPurpleNeon, "Private", config.visibilityPrivateEnabled, "sv_vis_private") { v ->
                        updateCfg { it.copy(visibilityPrivateEnabled = v) }
                    }
                )
                SimpleVideoSwitchRow(
                    SimpleSwitchSpec(Icons.Filled.Link, OwnerCyanNeon, "Unlisted", config.visibilityUnlistedEnabled, "sv_vis_unlisted") { v ->
                        updateCfg { it.copy(visibilityUnlistedEnabled = v) }
                    }
                )
                SimpleVideoSwitchRow(
                    SimpleSwitchSpec(Icons.Filled.VerifiedUser, OwnerRedOff, "Owner Approval Required", config.ownerApprovalRequired, "sv_vis_approval") { v ->
                        updateCfg { it.copy(ownerApprovalRequired = v) }
                    }
                )
            }
        }

        // Section 7: Video Category Management (Add, Rename, Active / Inactive)
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Category, contentDescription = null, tint = OwnerGreenActive)
                    Column {
                        Text(
                            text = "Video Category Management",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (isBn) "নতুন ক্যাটাগরি যোগ, নাম পরিবর্তন ও চালু/বন্ধ"
                            else "Add, rename, or activate/deactivate video categories",
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                HorizontalDivider(color = OwnerBorderBlue.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newCategoryName,
                        onValueChange = { newCategoryName = it },
                        label = { Text(if (isBn) "নতুন ক্যাটাগরি নাম" else "New Category Name") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sv_new_category_input")
                    )
                    Button(
                        onClick = {
                            if (newCategoryName.isNotBlank()) {
                                vm.ownerAddVideoCategory(newCategoryName)
                                newCategoryName = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OwnerBlueNeon, contentColor = Color.White),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("sv_add_category_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add Category", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "যোগ" else "Add")
                    }
                }

                categories.forEach { cat ->
                    Surface(
                        color = OwnerNavyCardInner,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = cat.name,
                                color = if (cat.isActive) OwnerTextPrimary else OwnerTextMuted,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = {
                                    renameTarget = cat
                                    renameText = cat.name
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("sv_rename_cat_${cat.id}")
                            ) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = "Rename ${cat.name}",
                                    tint = OwnerCyanNeon,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            OwnerPillSwitch(
                                checked = cat.isActive,
                                onCheckedChange = { active -> vm.ownerToggleVideoCategory(cat.id, active) },
                                onText = "ON",
                                offText = "OFF",
                                tag = "sv_toggle_cat_${cat.id}"
                            )
                        }
                    }
                }
            }
        }

        // Section 8: Video Upload Storage & Soft Moderation (Disable / Archive — NO Delete)
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.VideoFile, contentDescription = null, tint = OwnerCyanNeon)
                    Column {
                        Text(
                            text = if (isBn) "আপলোডকৃত ভিডিও (Disable / Archive)" else "Uploaded Simple Videos (Disable / Archive)",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (isBn) "পুরোনো ভিডিও মুছে না ফেলে Disable, Archive বা অনুমোদন করুন"
                            else "Disable, archive, or approve videos without deleting records",
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                HorizontalDivider(color = OwnerBorderBlue.copy(alpha = 0.5f))

                if (simpleVideos.isEmpty()) {
                    Text(
                        text = if (isBn) "এখনো কোনো সাধারণ ভিডিও নেই।" else "No simple videos uploaded yet.",
                        color = OwnerTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }

        items(simpleVideos, key = { "sv_mod_${it.id}" }) { vid ->
            OwnerSimpleVideoModerationRow(
                video = vid,
                isBn = isBn,
                onToggleApproved = { vm.ownerSetSimpleVideoApproved(vid.id, !vid.isApproved) },
                onToggleDisabled = { vm.ownerSetSimpleVideoDisabled(vid.id, !vid.isDisabled) },
                onToggleArchived = { vm.ownerSetSimpleVideoArchived(vid.id, !vid.isArchived) }
            )
        }

        // Section 9: Simple Video Analytics (Real Room DB & WatchEvent Metrics)
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.BarChart, contentDescription = null, tint = OwnerCyanNeon)
                        Column {
                            Text(
                                text = "Simple Video Analytics",
                                color = OwnerTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = if (isBn) "রিয়েল ডাটাবেস পারফরম্যান্স সারসংক্ষেপ"
                                else "Live Room DB performance overview",
                                color = OwnerTextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                HorizontalDivider(color = OwnerBorderBlue.copy(alpha = 0.5f))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SimpleAnalyticsTile(
                        title = "Total Videos",
                        value = analytics.totalUploadedVideos.toString(),
                        icon = Icons.Filled.OndemandVideo,
                        accent = OwnerPurpleNeon,
                        modifier = Modifier.weight(1f)
                    )
                    SimpleAnalyticsTile(
                        title = "Total Views",
                        value = formatCompactOwner(analytics.totalViews),
                        icon = Icons.Filled.Visibility,
                        accent = OwnerGreenActive,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SimpleAnalyticsTile(
                        title = "Daily Views",
                        value = formatCompactOwner(analytics.dailyViews),
                        icon = Icons.Filled.Today,
                        accent = OwnerCyanNeon,
                        modifier = Modifier.weight(1f)
                    )
                    SimpleAnalyticsTile(
                        title = "Monthly Views",
                        value = formatCompactOwner(analytics.monthlyViews),
                        icon = Icons.Filled.CalendarMonth,
                        accent = OwnerMagentaNeon,
                        modifier = Modifier.weight(1f)
                    )
                }
                SimpleAnalyticsTile(
                    title = "Total Watch Time",
                    value = formatWatchTimeHoursMinutes(analytics.totalWatchTimeSeconds),
                    icon = Icons.Filled.Schedule,
                    accent = OwnerBlueNeon,
                    modifier = Modifier.fillMaxWidth()
                )

                if (analytics.mostViewedVideos.isNotEmpty()) {
                    Text(
                        text = if (isBn) "সর্বাধিক দেখা ভিডিও (Most Viewed)" else "Most Viewed Videos",
                        color = OwnerTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    analytics.mostViewedVideos.forEachIndexed { idx, vid ->
                        Surface(
                            color = OwnerNavyCardInner,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(OwnerPurpleNeon.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        color = OwnerCyanNeon,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = vid.title,
                                        color = OwnerTextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${vid.category} • ${formatDuration(vid.durationSeconds)} • ${vid.resolutionLabel}",
                                        color = OwnerTextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                                Text(
                                    text = "${formatCompactOwner(vid.views)} views",
                                    color = OwnerGreenActive,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(if (isBn) "ক্যাটাগরি নাম পরিবর্তন" else "Rename Category") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text(if (isBn) "নতুন নাম" else "New Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerRenameVideoCategory(target.id, renameText)
                        renameTarget = null
                    }
                ) {
                    Text(if (isBn) "সেভ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

private data class SimpleSwitchSpec(
    val icon: ImageVector,
    val tint: Color,
    val label: String,
    val checked: Boolean,
    val tag: String,
    val onToggle: (Boolean) -> Unit
)

@Composable
private fun SimpleVideoSwitchRow(spec: SimpleSwitchSpec) {
    Surface(
        color = OwnerNavyCardInner,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(spec.tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = spec.label,
                    tint = spec.tint,
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = spec.label,
                color = OwnerTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            OwnerPillSwitch(
                checked = spec.checked,
                onCheckedChange = spec.onToggle,
                onText = "ON",
                offText = "OFF",
                tag = spec.tag
            )
        }
    }
}

@Composable
private fun OwnerSimpleVideoModerationRow(
    video: VideoEntity,
    isBn: Boolean,
    onToggleApproved: () -> Unit,
    onToggleDisabled: () -> Unit,
    onToggleArchived: () -> Unit
) {
    OwnerGlowCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = OwnerNavyCardInner,
        borderColor = when {
            video.isDisabled -> OwnerRedOff.copy(alpha = 0.65f)
            video.isArchived -> OwnerPurpleNeon.copy(alpha = 0.65f)
            !video.isApproved -> Color(0xFFFFB300).copy(alpha = 0.65f)
            else -> OwnerBorderBlue
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = video.title,
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val statusLabel = buildString {
                    append(video.category)
                    append(" • ")
                    append(video.format.uppercase())
                    append(" • ")
                    append(video.resolutionLabel)
                    if (video.fileSizeMb > 0.0) append(" • ${"%.1f".format(video.fileSizeMb)} MB")
                    append(" • ")
                    append(
                        when (video.publishStatus) {
                            PublishStatus.PUBLISHED -> "Public"
                            PublishStatus.DRAFT -> "Private"
                            PublishStatus.UNLISTED -> "Unlisted"
                            PublishStatus.SCHEDULED -> "Scheduled"
                        }
                    )
                }
                Text(statusLabel, color = OwnerTextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Surface(
                color = when {
                    video.isDisabled -> OwnerRedOff
                    video.isArchived -> OwnerPurpleNeon
                    !video.isApproved -> Color(0xFFFF9800)
                    else -> OwnerGreenActive
                },
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = when {
                        video.isDisabled -> "Disabled"
                        video.isArchived -> "Archived"
                        !video.isApproved -> "Pending"
                        else -> "Live"
                    },
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onToggleApproved,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .testTag("sv_approve_btn_${video.id}")
            ) {
                Text(
                    text = if (video.isApproved) (if (isBn) "হোল্ড" else "Hold") else (if (isBn) "অনুমোদন" else "Approve"),
                    fontSize = 11.sp,
                    color = OwnerGreenActive
                )
            }
            OutlinedButton(
                onClick = onToggleDisabled,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .testTag("sv_disable_btn_${video.id}")
            ) {
                Text(
                    text = if (video.isDisabled) (if (isBn) "সক্রিয়" else "Enable") else "Disable",
                    fontSize = 11.sp,
                    color = if (video.isDisabled) OwnerGreenActive else OwnerRedOff
                )
            }
            OutlinedButton(
                onClick = onToggleArchived,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .testTag("sv_archive_btn_${video.id}")
            ) {
                Text(
                    text = if (video.isArchived) (if (isBn) "রিস্টোর" else "Restore") else "Archive",
                    fontSize = 11.sp,
                    color = OwnerCyanNeon
                )
            }
        }
    }
}

@Composable
private fun SimpleAnalyticsTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = OwnerNavyCardInner,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(title, color = OwnerTextMuted, fontSize = 11.sp)
                Text(value, color = OwnerTextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
        }
    }
}

private fun formatWatchTimeHoursMinutes(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hrs = safe / 3600L
    val mins = (safe % 3600L) / 60L
    return if (hrs > 0L) "${hrs}h ${mins}m" else "${mins}m ${safe % 60L}s"
}
