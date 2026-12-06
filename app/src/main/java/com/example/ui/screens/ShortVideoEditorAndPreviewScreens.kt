package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.local.ShortsEffectItemEntity
import com.example.data.local.ShortsSystemConfigEntity
import com.example.localization.ShortCreatorUiStrings
import com.example.media.ShortAudioAndDspEngine
import com.example.media.ShortBackgroundSegmenter
import com.example.media.ShortVideoExportEngine
import com.example.media.VoiceoverRecorderSession
import com.example.model.*
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.components.formatDuration
import com.example.ui.theme.BrandDeepBlack
import com.example.ui.theme.BrandElectricBlue
import com.example.ui.theme.BrandNeonCyan
import com.example.ui.theme.BrandNeonMagenta
import com.example.ui.theme.BrandSilverMuted
import com.example.ui.theme.BrandSilverWhite
import com.example.ui.theme.BrandVibrantPurple
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private enum class EditorToolTab { VIDEO, AUDIO, BACKGROUND, VISUALS }

@Composable
fun ShortVideoEditorView(
    vm: TuboxViewModel,
    strings: ShortCreatorUiStrings,
    isBn: Boolean,
    project: ShortEditProjectState,
    shortsConfig: ShortsSystemConfigEntity = ShortsSystemConfigEntity(),
    shortsEffects: List<ShortsEffectItemEntity> = emptyList(),
    onProjectChange: (ShortEditProjectState) -> Unit,
    onBackToCamera: () -> Unit,
    onSaveDraft: () -> Unit,
    onAddMoreFromGallery: () -> Unit,
    onProceedToPreview: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(EditorToolTab.VIDEO) }
    var selectedClipIdx by remember { mutableIntStateOf(0) }
    val activeClip = project.clips.getOrNull(selectedClipIdx) ?: project.clips.firstOrNull()

    var isExporting by remember { mutableStateOf(false) }
    var exportPercent by remember { mutableIntStateOf(0) }
    var exportError by remember { mutableStateOf<String?>(null) }

    // Audio Voice-over state
    val voiceRecorder = remember { VoiceoverRecorderSession() }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var voiceAmplitude by remember { mutableFloatStateOf(0f) }

    // ML Kit Live Background Cutout Preview Bitmap
    var segmentedPreviewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var isSegmentingPreview by remember { mutableStateOf(false) }

    // Text / Caption input dialogs
    var newTextDraft by remember { mutableStateOf("") }
    var newCaptionDraft by remember { mutableStateOf("") }

    val deviceAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            onProjectChange(
                project.copy(
                    selectedMusicId = "device_audio",
                    selectedMusicUri = it.toString(),
                    selectedMusicTitle = it.lastPathSegment ?: "Device Audio"
                )
            )
        }
    }

    val customBgPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            onProjectChange(
                project.copy(
                    backgroundMode = ShortBackgroundMode.CUSTOM_IMAGE,
                    customBgImageUri = it.toString()
                )
            )
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && !isRecordingVoice) {
            isRecordingVoice = true
            val dir = File(context.filesDir, "youdvd_short_drafts/${project.draftId.ifBlank { "vo" }}").apply { mkdirs() }
            val outFile = File(dir, "voiceover_${System.currentTimeMillis()}.wav")
            scope.launch {
                voiceRecorder.recordToWav(outFile) { amp -> voiceAmplitude = amp }
                    .onSuccess { file ->
                        onProjectChange(project.copy(voiceoverUri = Uri.fromFile(file).toString()))
                    }
                isRecordingVoice = false
            }
        }
    }

    LaunchedEffect(project.backgroundMode, project.customBgImageUri, activeClip?.uri) {
        val clipUri = activeClip?.uri
        if (project.backgroundMode == ShortBackgroundMode.OFF || clipUri.isNullOrBlank()) {
            segmentedPreviewBmp = null
            return@LaunchedEffect
        }
        isSegmentingPreview = true
        val frames = ShortVideoExportEngine.extractVideoFrames(context, clipUri, frameCount = 1)
        val firstFrame = frames.firstOrNull()
        if (firstFrame != null) {
            val customBg = if (project.backgroundMode == ShortBackgroundMode.CUSTOM_IMAGE && project.customBgImageUri.isNotBlank()) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(project.customBgImageUri))?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }.getOrNull()
            } else null
            segmentedPreviewBmp = ShortBackgroundSegmenter.processFrameWithBackground(firstFrame, project.backgroundMode, customBg)
        }
        isSegmentingPreview = false
    }

    val totalRawMs = remember(project.clips) {
        project.clips.sumOf { (it.trimEndMs - it.trimStartMs).coerceAtLeast(500L) }.coerceAtLeast(1000L)
    }
    var cutSliderRange by remember(totalRawMs) {
        mutableStateOf(0f..minOf(totalRawMs.toFloat(), 2000f))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandDeepBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBackToCamera,
                modifier = Modifier.size(48.dp).testTag("short_editor_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrandSilverWhite)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSaveDraft,
                    border = BorderStroke(1.dp, BrandVibrantPurple),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("short_editor_save_draft_btn")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, tint = BrandNeonCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.saveDraftBtn, color = BrandSilverWhite, fontSize = 12.sp)
                }
                Button(
                    onClick = {
                        if (isExporting || project.clips.isEmpty()) return@Button
                        isExporting = true
                        exportPercent = 5
                        exportError = null
                        scope.launch {
                            val outcome = ShortVideoExportEngine.exportShortProject(context, project) { pct ->
                                exportPercent = pct
                            }
                            isExporting = false
                            if (outcome.success && outcome.outputFile != null) {
                                onProceedToPreview(Uri.fromFile(outcome.outputFile).toString())
                            } else {
                                // Still allow live preview of first clip if device codec cannot transcode test/stream URI
                                exportError = outcome.errorMessage.ifBlank { "Export fallback to live edit preview" }
                                onProceedToPreview(project.clips.first().uri)
                            }
                        }
                    },
                    enabled = !isExporting && project.clips.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandNeonMagenta),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("short_editor_export_preview_btn")
                ) {
                    Text(strings.exportPreviewBtn, color = BrandSilverWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        // Video Preview Canvas with Live Filters, Brightness, Contrast, Rotation, Crop & Overlays
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.46f)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(project.cropAspect.ratioFloat)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .rotate((project.rotationDegrees % 360).toFloat()),
                contentAlignment = Alignment.Center
            ) {
                if (project.backgroundMode != ShortBackgroundMode.OFF && segmentedPreviewBmp != null) {
                    Image(
                        bitmap = segmentedPreviewBmp!!.asImageBitmap(),
                        contentDescription = "AI Background Cutout",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else if (activeClip != null) {
                    val mappedFilter = when (project.colorFilter) {
                        ShortColorFilter.CINEMA -> VideoFilterPreset.CINEMA
                        ShortColorFilter.VIVID -> VideoFilterPreset.VIVID
                        ShortColorFilter.WARM -> VideoFilterPreset.WARM
                        else -> VideoFilterPreset.ORIGINAL
                    }
                    TuboxMedia3Player(
                        mediaUri = activeClip.uri,
                        modifier = Modifier.fillMaxSize(),
                        autoPlay = false,
                        trimStartSeconds = activeClip.trimStartMs / 1000L,
                        trimEndSeconds = activeClip.trimEndMs / 1000L,
                        muteAudio = project.originalMuted || project.originalVolume <= 0.02f,
                        filterPreset = mappedFilter
                    )
                }

                // Live Brightness / Contrast / Color Filter tint preview
                if (project.brightness > 0.02f) {
                    Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = (project.brightness * 0.6f).coerceIn(0f, 0.35f))))
                } else if (project.brightness < -0.02f) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (-project.brightness * 0.7f).coerceIn(0f, 0.45f))))
                }
                when (project.colorFilter) {
                    ShortColorFilter.NEON_PURPLE -> Box(Modifier.fillMaxSize().background(Color(0x288B2CFF)))
                    ShortColorFilter.CYBER_CYAN -> Box(Modifier.fillMaxSize().background(Color(0x2400E5FF)))
                    ShortColorFilter.MAGENTA_GLOW -> Box(Modifier.fillMaxSize().background(Color(0x28E024FF)))
                    ShortColorFilter.MONO -> Box(Modifier.fillMaxSize().background(Color(0x452A2A32)))
                    else -> Unit
                }

                if (project.visualEffect == ShortVisualEffect.NEON_FRAME) {
                    Box(Modifier.fillMaxSize().border(3.dp, Brush.linearGradient(listOf(BrandVibrantPurple, BrandNeonMagenta, BrandNeonCyan)), RoundedCornerShape(16.dp)))
                } else if (project.visualEffect == ShortVisualEffect.VIGNETTE) {
                    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))))
                }

                // Text, Sticker & Caption Overlays Preview
                project.textOverlays.forEach { t ->
                    Surface(
                        color = BrandDeepBlack.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp)
                    ) {
                        Text(
                            text = t.text,
                            color = Color(t.colorHex),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                project.stickerOverlays.forEach { st ->
                    Text(
                        text = st.symbol,
                        fontSize = 28.sp,
                        modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                    )
                }
                project.captions.firstOrNull()?.let { cap ->
                    Surface(
                        color = Color.Black.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
                    ) {
                        Text(cap.text, color = BrandNeonCyan, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }

                if (isSegmentingPreview) {
                    CircularProgressIndicator(color = BrandNeonCyan, modifier = Modifier.size(32.dp))
                }
            }
        }

        if (isExporting) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("${strings.exportingTitle} $exportPercent%", color = BrandNeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(
                    progress = { (exportPercent / 100f).coerceIn(0f, 1f) },
                    color = BrandNeonMagenta,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                )
            }
        }
        if (exportError != null) {
            Text(
                text = exportError!!,
                color = BrandNeonCyan,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        // Clip Timeline Strip (Merge & Manage Clips)
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(project.clips) { idx, clip ->
                val isSelected = idx == selectedClipIdx
                Surface(
                    onClick = { selectedClipIdx = idx },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) BrandVibrantPurple else Color(0xFF1A1630),
                    border = BorderStroke(1.dp, if (isSelected) BrandNeonCyan else Color.White.copy(alpha = 0.18f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("#${idx + 1} (${clip.trimmedDurationMs / 1000}s)", color = BrandSilverWhite, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        if (project.clips.size > 1) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remove clip",
                                tint = BrandNeonMagenta,
                                modifier = Modifier.size(16.dp).clickable {
                                    val updated = project.clips.filterNot { it.id == clip.id }
                                    onProjectChange(project.copy(clips = updated))
                                    selectedClipIdx = 0
                                }
                            )
                        }
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = onAddMoreFromGallery,
                    border = BorderStroke(1.dp, BrandNeonCyan),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("short_editor_add_more_clips_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = BrandNeonCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addMoreClipsBtn, color = BrandSilverWhite, fontSize = 11.sp)
                }
            }
        }

        // 4 Main Editor Tool Category Tabs
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                EditorToolTab.VIDEO to strings.tabVideoEdit,
                EditorToolTab.AUDIO to strings.tabAudioEdit,
                EditorToolTab.BACKGROUND to strings.tabBackgroundEdit,
                EditorToolTab.VISUALS to strings.tabVisualEdit
            ).forEach { (tab, label) ->
                val active = selectedTab == tab
                FilterChip(
                    selected = active,
                    onClick = { selectedTab = tab },
                    label = { Text(label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f).testTag("short_editor_tab_${tab.name.lowercase()}")
                )
            }
        }

        // Bottom Scrollable Tool Panel
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.45f)
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                EditorToolTab.VIDEO -> {
                    if (activeClip != null && shortsConfig.effectiveEditingEnabled && shortsConfig.editTrimEnabled) {
                        item {
                            val maxSec = (activeClip.durationMs / 1000f).coerceAtLeast(1f)
                            var trimState by remember(activeClip.id, activeClip.trimStartMs, activeClip.trimEndMs) {
                                mutableStateOf((activeClip.trimStartMs / 1000f)..(activeClip.trimEndMs / 1000f))
                            }
                            Text(
                                "${strings.trimLabel}: ${formatDuration(trimState.start.toLong())} - ${formatDuration(trimState.endInclusive.toLong())}",
                                color = BrandSilverWhite,
                                fontWeight = FontWeight.SemiBold
                            )
                            RangeSlider(
                                value = trimState,
                                onValueChange = { trimState = it },
                                onValueChangeFinished = {
                                    val updated = project.clips.map {
                                        if (it.id == activeClip.id) {
                                            it.copy(
                                                trimStartMs = (trimState.start * 1000L).toLong(),
                                                trimEndMs = maxOf((trimState.endInclusive * 1000L).toLong(), (trimState.start * 1000L).toLong() + 500L)
                                            )
                                        } else it
                                    }
                                    onProjectChange(project.copy(clips = updated))
                                },
                                valueRange = 0f..maxSec,
                                modifier = Modifier.testTag("short_editor_trim_slider")
                            )
                        }
                    }

                    // Cut Middle Section
                    if (shortsConfig.effectiveEditingEnabled && shortsConfig.editTrimEnabled) {
                        item {
                            Text(
                                "${strings.cutMiddleLabel}: ${(cutSliderRange.start / 1000f).toInt()}s - ${(cutSliderRange.endInclusive / 1000f).toInt()}s",
                                color = BrandSilverWhite,
                                fontWeight = FontWeight.SemiBold
                            )
                            RangeSlider(
                                value = cutSliderRange,
                                onValueChange = { cutSliderRange = it },
                                valueRange = 0f..totalRawMs.toFloat(),
                                modifier = Modifier.testTag("short_editor_cut_slider")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val clamped = ShortVideoExportEngine.clampCutRange(
                                            cutSliderRange.start.toLong(),
                                            cutSliderRange.endInclusive.toLong(),
                                            totalRawMs
                                        )
                                        onProjectChange(project.copy(cutRange = clamped))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandVibrantPurple),
                                    modifier = Modifier.testTag("short_editor_apply_cut_btn")
                                ) {
                                    Text(strings.applyCutBtn, fontSize = 12.sp)
                                }
                                if (project.cutRange.isActive) {
                                    OutlinedButton(
                                        onClick = { onProjectChange(project.copy(cutRange = ShortCutRange())) }
                                    ) {
                                        Text(strings.clearCutBtn, color = BrandNeonCyan, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Crop, Rotate, Speed
                    item {
                        if (shortsConfig.effectiveEditingEnabled && shortsConfig.editCropEnabled) {
                            Text(strings.cropRatioLabel, color = BrandSilverWhite, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ShortCropAspect.entries) { aspect ->
                                    FilterChip(
                                        selected = project.cropAspect == aspect,
                                        onClick = { onProjectChange(project.copy(cropAspect = aspect)) },
                                        label = { Text(if (isBn) aspect.labelBn else aspect.labelEn, fontSize = 11.sp) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (shortsConfig.effectiveEditingEnabled && shortsConfig.editCropEnabled) {
                                OutlinedButton(
                                    onClick = { onProjectChange(project.copy(rotationDegrees = (project.rotationDegrees + 90) % 360)) },
                                    modifier = Modifier.testTag("short_editor_rotate_btn")
                                ) {
                                    Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${strings.rotateBtn} (${project.rotationDegrees}°)", fontSize = 12.sp)
                                }
                            }
                            if (shortsConfig.effectiveEditingEnabled && shortsConfig.editSpeedEnabled) {
                                listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { sp ->
                                    FilterChip(
                                        selected = project.globalSpeed == sp,
                                        onClick = { onProjectChange(project.copy(globalSpeed = sp)) },
                                        label = { Text("${sp}x", fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }
                }

                EditorToolTab.AUDIO -> {
                    if (shortsConfig.effectiveAudioEffectsEnabled && shortsConfig.audioMusicLibraryEnabled) {
                        item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.musicLibraryLabel, color = BrandSilverWhite, fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = { deviceAudioPicker.launch("audio/*") }) {
                                Text(strings.pickDeviceAudioBtn, color = BrandNeonCyan, fontSize = 12.sp)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ShortAudioAndDspEngine.builtInMusicCatalog) { track ->
                                val selected = project.selectedMusicId == track.id
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (selected) {
                                            onProjectChange(project.copy(selectedMusicId = "", selectedMusicUri = "", selectedMusicTitle = ""))
                                        } else {
                                            val file = ShortAudioAndDspEngine.ensureBuiltInAudioFile(context, track)
                                            onProjectChange(
                                                project.copy(
                                                    selectedMusicId = track.id,
                                                    selectedMusicUri = Uri.fromFile(file).toString(),
                                                    selectedMusicTitle = if (isBn) track.titleBn else track.titleEn
                                                )
                                            )
                                        }
                                    },
                                    label = { Text(if (isBn) track.titleBn else track.titleEn, fontSize = 11.sp) }
                                )
                            }
                        }
                        }
                    }

                    if (shortsConfig.effectiveAudioEffectsEnabled && shortsConfig.audioSfxEnabled) {
                        item {
                            Text(strings.soundEffectsLabel, color = BrandSilverWhite, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ShortAudioAndDspEngine.builtInSfxCatalog) { sfx ->
                                    val active = sfx.id in project.selectedSfxIds
                                    FilterChip(
                                        selected = active,
                                        onClick = {
                                            val file = ShortAudioAndDspEngine.ensureBuiltInAudioFile(context, sfx)
                                            val uri = Uri.fromFile(file).toString()
                                            if (active) {
                                                onProjectChange(
                                                    project.copy(
                                                        selectedSfxIds = project.selectedSfxIds - sfx.id,
                                                        selectedSfxUris = project.selectedSfxUris - uri
                                                    )
                                                )
                                            } else {
                                                onProjectChange(
                                                    project.copy(
                                                        selectedSfxIds = project.selectedSfxIds + sfx.id,
                                                        selectedSfxUris = project.selectedSfxUris + uri
                                                    )
                                                )
                                            }
                                        },
                                        label = { Text(if (isBn) sfx.titleBn else sfx.titleEn, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }

                    if (shortsConfig.effectiveAudioEffectsEnabled && shortsConfig.audioVoiceEnabled) {
                        item {
                            Text(strings.voiceOverLabel, color = BrandSilverWhite, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = {
                                        if (isRecordingVoice) {
                                            voiceRecorder.stop()
                                        } else {
                                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                isRecordingVoice = true
                                                val dir = File(context.filesDir, "youdvd_short_drafts/${project.draftId.ifBlank { "vo" }}").apply { mkdirs() }
                                                val outFile = File(dir, "voiceover_${System.currentTimeMillis()}.wav")
                                                scope.launch {
                                                    voiceRecorder.recordToWav(outFile) { amp -> voiceAmplitude = amp }
                                                        .onSuccess { file ->
                                                            onProjectChange(project.copy(voiceoverUri = Uri.fromFile(file).toString()))
                                                        }
                                                    isRecordingVoice = false
                                                }
                                            } else {
                                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = if (isRecordingVoice) BrandNeonMagenta else BrandElectricBlue),
                                    modifier = Modifier.testTag("short_editor_voiceover_btn")
                                ) {
                                    Icon(if (isRecordingVoice) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isRecordingVoice) strings.stopVoiceOver else strings.startVoiceOver, fontSize = 12.sp)
                                }
                                if (project.voiceoverUri.isNotBlank() && !isRecordingVoice) {
                                    TextButton(onClick = { onProjectChange(project.copy(voiceoverUri = "")) }) {
                                        Text(strings.clearVoiceOver, color = BrandNeonMagenta, fontSize = 12.sp)
                                    }
                                }
                            }
                            if (isRecordingVoice) {
                                LinearProgressIndicator(
                                    progress = { voiceAmplitude },
                                    color = BrandNeonCyan,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp)
                                )
                            }
                        }
                    }

                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(strings.muteOriginal, color = BrandSilverWhite, modifier = Modifier.weight(1f), fontSize = 13.sp)
                            Switch(checked = project.originalMuted, onCheckedChange = { onProjectChange(project.copy(originalMuted = it)) })
                        }
                        if (shortsConfig.effectiveNoiseRemovalEnabled) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(strings.noiseReduction, color = BrandSilverWhite, modifier = Modifier.weight(1f), fontSize = 13.sp)
                                Switch(
                                    checked = project.noiseReductionEnabled,
                                    onCheckedChange = { onProjectChange(project.copy(noiseReductionEnabled = it)) },
                                    modifier = Modifier.testTag("short_editor_noise_reduction_switch")
                                )
                            }
                        }
                        Text("${strings.originalVol}: ${(project.originalVolume * 100).toInt()}%", color = BrandSilverMuted, fontSize = 11.sp)
                        Slider(value = project.originalVolume, onValueChange = { onProjectChange(project.copy(originalVolume = it)) })
                        Text("${strings.musicVol}: ${(project.musicVolume * 100).toInt()}%", color = BrandSilverMuted, fontSize = 11.sp)
                        Slider(value = project.musicVolume, onValueChange = { onProjectChange(project.copy(musicVolume = it)) })
                        Text("${strings.voiceOverVol}: ${(project.voiceoverVolume * 100).toInt()}%", color = BrandSilverMuted, fontSize = 11.sp)
                        Slider(value = project.voiceoverVolume, onValueChange = { onProjectChange(project.copy(voiceoverVolume = it)) })
                        Text("${strings.sfxVol}: ${(project.sfxVolume * 100).toInt()}%", color = BrandSilverMuted, fontSize = 11.sp)
                        Slider(value = project.sfxVolume, onValueChange = { onProjectChange(project.copy(sfxVolume = it)) })
                    }
                }

                EditorToolTab.BACKGROUND -> {
                    if (!shortsConfig.effectiveBackgroundRemoveEnabled) {
                        item {
                            Text(
                                if (isBn) "ব্যাকগ্রাউন্ড রিমুভ মালিক দ্বারা বন্ধ রাখা হয়েছে।" else "Background Remove is disabled by Owner.",
                                color = BrandSilverMuted,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        item {
                            Text("AI Selfie Segmentation (ML Kit)", color = BrandNeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ShortBackgroundMode.entries) { mode ->
                                    FilterChip(
                                        selected = project.backgroundMode == mode,
                                        onClick = {
                                            if (mode == ShortBackgroundMode.CUSTOM_IMAGE) {
                                                customBgPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            } else {
                                                onProjectChange(project.copy(backgroundMode = mode))
                                            }
                                        },
                                        label = { Text(if (isBn) mode.labelBn else mode.labelEn, fontSize = 11.sp) },
                                        modifier = Modifier.testTag("short_bg_mode_${mode.name.lowercase()}")
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    customBgPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                border = BorderStroke(1.dp, BrandVibrantPurple)
                            ) {
                                Icon(Icons.Filled.Wallpaper, contentDescription = null, tint = BrandNeonCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.customBgPhotoBtn, color = BrandSilverWhite, fontSize = 12.sp)
                            }
                        }
                    }
                }

                EditorToolTab.VISUALS -> {
                    val disabledFilters = shortsConfig.disabledFilterNames()
                    val allowedFilters = ShortColorFilter.entries.filter { it == ShortColorFilter.ORIGINAL || it.name !in disabledFilters }
                    val activeStudioEffects = shortsEffects.filter { it.isEnabled && it.aiCompatibilityChecked }
                    item {
                        if (shortsConfig.effectiveFiltersEnabled) {
                            Text(strings.filtersLabel, color = BrandSilverWhite, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(allowedFilters) { f ->
                                    FilterChip(
                                        selected = project.colorFilter == f,
                                        onClick = { onProjectChange(project.copy(colorFilter = f)) },
                                        label = { Text(if (isBn) f.labelBn else f.labelEn, fontSize = 11.sp) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        if (shortsConfig.effectiveEffectsEnabled) {
                            Text(strings.effectsLabel, color = BrandSilverWhite, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ShortVisualEffect.entries) { ef ->
                                    FilterChip(
                                        selected = project.visualEffect == ef,
                                        onClick = { onProjectChange(project.copy(visualEffect = ef)) },
                                        label = { Text(if (isBn) ef.labelBn else ef.labelEn, fontSize = 11.sp) }
                                    )
                                }
                            }
                            if (activeStudioEffects.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(if (isBn) "ওনার স্টুডিও ইফেক্টস" else "Owner Studio Effects", color = BrandNeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(activeStudioEffects, key = { it.id }) { item ->
                                        AssistChip(
                                            onClick = {
                                                val mapped = when (item.category.uppercase()) {
                                                    "AR", "3D", "NEON" -> ShortVisualEffect.NEON_FRAME
                                                    else -> ShortVisualEffect.VIGNETTE
                                                }
                                                onProjectChange(project.copy(visualEffect = mapped))
                                            },
                                            label = { Text(if (isBn) item.nameBn else item.nameEn, fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("${strings.brightnessLabel}: ${(project.brightness * 100).toInt()}%", color = BrandSilverMuted, fontSize = 11.sp)
                        Slider(value = project.brightness, onValueChange = { onProjectChange(project.copy(brightness = it)) }, valueRange = -0.4f..0.4f)
                        Text("${strings.contrastLabel}: ${(project.contrast * 100).toInt()}%", color = BrandSilverMuted, fontSize = 11.sp)
                        Slider(value = project.contrast, onValueChange = { onProjectChange(project.copy(contrast = it)) }, valueRange = 0.6f..1.6f)
                    }

                    if (shortsConfig.effectiveEditingEnabled && shortsConfig.editTextOverlayEnabled) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newTextDraft,
                                    onValueChange = { newTextDraft = it },
                                    label = { Text(strings.addTextBtn) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        if (newTextDraft.isNotBlank()) {
                                            val ov = ShortTextOverlay(
                                                id = "txt_${UUID.randomUUID().toString().take(6)}",
                                                text = newTextDraft.trim()
                                            )
                                            onProjectChange(project.copy(textOverlays = project.textOverlays + ov))
                                            newTextDraft = ""
                                        }
                                    }
                                ) { Text("+") }
                            }
                            Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newCaptionDraft,
                                onValueChange = { newCaptionDraft = it },
                                label = { Text(strings.addCaptionBtn) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (newCaptionDraft.isNotBlank()) {
                                        val cap = ShortCaptionCue(
                                            id = "cap_${UUID.randomUUID().toString().take(6)}",
                                            text = newCaptionDraft.trim(),
                                            startMs = 0L,
                                            endMs = totalRawMs
                                        )
                                        onProjectChange(project.copy(captions = project.captions + cap))
                                        newCaptionDraft = ""
                                    }
                                }
                            ) { Text("+") }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(strings.addStickerBtn, color = BrandSilverWhite, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("🎬", "🔥", "💜", "⚡", "✨", "🎵")) { sym ->
                                FilterChip(
                                    selected = project.stickerOverlays.any { it.symbol == sym },
                                    onClick = {
                                        val exists = project.stickerOverlays.any { it.symbol == sym }
                                        val next = if (exists) {
                                            project.stickerOverlays.filterNot { it.symbol == sym }
                                        } else {
                                            project.stickerOverlays + ShortStickerOverlay(
                                                id = "stk_${UUID.randomUUID().toString().take(5)}",
                                                symbol = sym,
                                                label = sym
                                            )
                                        }
                                        onProjectChange(project.copy(stickerOverlays = next))
                                    },
                                    label = { Text(sym, fontSize = 16.sp) }
                                )
                            }
                        }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShortVideoPreviewView(
    strings: ShortCreatorUiStrings,
    isBn: Boolean,
    project: ShortEditProjectState,
    exportedMediaUri: String,
    onEditAgain: () -> Unit,
    onSaveDraft: () -> Unit,
    onContinueUpload: () -> Unit
) {
    var isPlaying by remember { mutableStateOf(true) }
    var replaySeed by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandDeepBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.previewTitle,
                color = BrandSilverWhite,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = onSaveDraft,
                border = BorderStroke(1.dp, BrandVibrantPurple),
                modifier = Modifier.testTag("short_preview_save_draft_btn")
            ) {
                Text(strings.saveDraftBtn, color = BrandSilverWhite, fontSize = 12.sp)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            key(replaySeed) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(project.cropAspect.ratioFloat)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black)
                ) {
                    TuboxMedia3Player(
                        mediaUri = exportedMediaUri,
                        modifier = Modifier.fillMaxSize(),
                        autoPlay = isPlaying,
                        muteAudio = project.originalMuted
                    )
                    project.textOverlays.forEach { t ->
                        Surface(
                            color = BrandDeepBlack.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 20.dp)
                        ) {
                            Text(t.text, color = Color(t.colorHex), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                    project.stickerOverlays.forEach { st ->
                        Text(st.symbol, fontSize = 30.sp, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp))
                    }
                }
            }
        }

        // Playback controls: Play / Pause / Replay
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = { isPlaying = !isPlaying },
                modifier = Modifier.testTag("short_preview_play_pause_btn")
            ) {
                Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isPlaying) strings.pausePreviewBtn else strings.playBtn)
            }
            Spacer(Modifier.width(12.dp))
            OutlinedButton(
                onClick = {
                    isPlaying = true
                    replaySeed += 1
                },
                modifier = Modifier.testTag("short_preview_replay_btn")
            ) {
                Icon(Icons.Filled.Replay, contentDescription = null, tint = BrandNeonCyan)
                Spacer(Modifier.width(6.dp))
                Text(strings.replayBtn, color = BrandSilverWhite)
            }
        }

        // Bottom Navigation: Edit Again / Continue to Upload
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onEditAgain,
                border = BorderStroke(1.dp, BrandNeonCyan),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("short_preview_edit_again_btn")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = BrandNeonCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.editAgainBtn, color = BrandSilverWhite)
            }
            Button(
                onClick = onContinueUpload,
                colors = ButtonDefaults.buttonColors(containerColor = BrandVibrantPurple),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("short_preview_continue_upload_btn")
            ) {
                Text(strings.continueUploadBtn, color = BrandSilverWhite, fontWeight = FontWeight.Bold)
            }
        }
    }
}
