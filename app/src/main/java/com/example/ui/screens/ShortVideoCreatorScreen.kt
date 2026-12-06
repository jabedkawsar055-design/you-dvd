package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ShortDraftEntity
import com.example.localization.ShortCreatorLocalization
import com.example.media.ShortVideoExportEngine
import com.example.model.*
import com.example.ui.components.YouDvdShutterButton
import com.example.ui.theme.BrandDeepBlack
import com.example.ui.theme.BrandElectricBlue
import com.example.ui.theme.BrandNeonCyan
import com.example.ui.theme.BrandNeonMagenta
import com.example.ui.theme.BrandSilverMuted
import com.example.ui.theme.BrandSilverWhite
import com.example.ui.theme.BrandVibrantPurple
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class ShortCreatorStage {
    CAMERA,
    EDITOR,
    PREVIEW,
    UPLOAD_DETAILS
}

private data class ShortRailTool(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val valueText: String,
    val isActive: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortVideoCreatorScreen(
    vm: TuboxViewModel,
    initialDraftId: String? = null,
    onCloseCreator: () -> Unit,
    onPublishedNavigateToShorts: () -> Unit,
    onOpenSignIn: () -> Unit,
    onCreateChannel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val language by vm.language.collectAsStateWithLifecycle()
    val s = remember(language) { ShortCreatorLocalization.forLanguage(language) }
    val isBn = language == AppLanguage.BENGALI
    val drafts by vm.myShortDrafts.collectAsStateWithLifecycle()
    val currentUserId by vm.currentUserId.collectAsStateWithLifecycle()
    val shortsConfig by vm.shortsSystemConfig.collectAsStateWithLifecycle()
    val shortsEffectItems by vm.shortsEffectItems.collectAsStateWithLifecycle()

    if (!shortsConfig.isSystemActive) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BrandDeepBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = BrandNeonMagenta, modifier = Modifier.size(56.dp))
                Text(
                    text = if (isBn) "শর্টস ক্রিয়েটর সিস্টেম বন্ধ আছে" else "Shorts Creator Disabled",
                    color = BrandSilverWhite,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isBn) "অ্যাপ মালিক বর্তমানে Shorts Management মাস্টার সুইচ বন্ধ রেখেছেন।" else "The YOU DVD Owner has currently disabled the Shorts system.",
                    color = BrandSilverMuted,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall
                )
                Button(
                    onClick = onCloseCreator,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandVibrantPurple)
                ) {
                    Text(if (isBn) "ফিরে যান" else "Go Back", color = BrandSilverWhite)
                }
            }
        }
        return
    }

    var stage by remember { mutableStateOf(ShortCreatorStage.CAMERA) }
    var activeDraftId by remember {
        mutableStateOf(initialDraftId?.takeIf { it.isNotBlank() } ?: "sdraft_${UUID.randomUUID().toString().take(8)}")
    }
    var project by remember {
        mutableStateOf(ShortEditProjectState(draftId = activeDraftId))
    }

    // Upload Metadata synced with drafts
    var draftTitle by remember { mutableStateOf("") }
    var draftDescription by remember { mutableStateOf("") }
    var draftHashtags by remember { mutableStateOf("#shorts #youdvd") }
    var draftCategory by remember { mutableStateOf("Entertainment") }
    var draftCoverUri by remember { mutableStateOf("") }
    var draftAudience by remember { mutableStateOf(AudienceType.GENERAL) }
    var draftPublishStatus by remember { mutableStateOf(PublishStatus.PUBLISHED) }
    var draftCommentPolicy by remember { mutableStateOf(CommentPolicy.ALLOW_ALL) }
    var exportedMediaUri by remember { mutableStateOf("") }

    fun loadDraftIntoWorkspace(draft: ShortDraftEntity, jumpToEditor: Boolean = true) {
        activeDraftId = draft.id
        val parsed = ShortEditProjectState.fromJsonString(draft.projectJson).copy(draftId = draft.id)
        project = parsed
        draftTitle = draft.title
        draftDescription = draft.description
        draftHashtags = draft.hashtags.ifBlank { "#shorts #youdvd" }
        draftCategory = draft.category.ifBlank { "Entertainment" }
        draftCoverUri = draft.coverImageUri
        draftAudience = draft.audienceType
        draftPublishStatus = draft.publishStatus
        draftCommentPolicy = draft.commentPolicy
        exportedMediaUri = draft.exportedVideoUri
        if (parsed.clips.isNotEmpty() && jumpToEditor) {
            stage = ShortCreatorStage.EDITOR
        }
    }

    LaunchedEffect(initialDraftId) {
        if (!initialDraftId.isNullOrBlank()) {
            val found = vm.repository.getShortDraftById(initialDraftId)
            if (found != null) {
                loadDraftIntoWorkspace(found, jumpToEditor = found.projectJson.isNotBlank())
            }
        }
    }

    fun persistCurrentDraft(silent: Boolean = false) {
        val totalSec = (ShortVideoExportEngine.computeEffectiveDurationMs(
            project.clips, project.cutRange, project.globalSpeed
        ) / 1000L).coerceAtLeast(1L)
        val draft = ShortDraftEntity(
            id = activeDraftId,
            ownerUserId = currentUserId ?: "guest_local_draft",
            title = draftTitle,
            description = draftDescription,
            hashtags = draftHashtags,
            category = draftCategory,
            audienceType = draftAudience,
            publishStatus = draftPublishStatus,
            commentPolicy = draftCommentPolicy,
            coverImageUri = draftCoverUri,
            exportedVideoUri = exportedMediaUri,
            durationSeconds = totalSec,
            projectJson = project.copy(draftId = activeDraftId).toJsonString(),
            updatedAtMs = System.currentTimeMillis()
        )
        vm.saveShortDraft(draft) {
            if (silent) {
                // Saved silently
            }
        }
    }

    // Sub-screen back navigation handling
    BackHandler {
        when (stage) {
            ShortCreatorStage.UPLOAD_DETAILS -> stage = ShortCreatorStage.PREVIEW
            ShortCreatorStage.PREVIEW -> stage = ShortCreatorStage.EDITOR
            ShortCreatorStage.EDITOR -> stage = ShortCreatorStage.CAMERA
            ShortCreatorStage.CAMERA -> onCloseCreator()
        }
    }

    var showDraftsSheet by remember { mutableStateOf(false) }
    var showCameraSettingsSheet by remember { mutableStateOf(false) }
    var swapDraftTarget by remember { mutableStateOf<ShortDraftEntity?>(null) }

    // CameraX States
    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasPermissions = grants[Manifest.permission.CAMERA] == true &&
            grants[Manifest.permission.RECORD_AUDIO] == true
    }

    var useFrontCamera by remember { mutableStateOf(!shortsConfig.camBackEnabled && shortsConfig.camFrontEnabled) }
    LaunchedEffect(shortsConfig.camFrontEnabled, shortsConfig.camBackEnabled) {
        if (!shortsConfig.camFrontEnabled && useFrontCamera) useFrontCamera = false
        if (!shortsConfig.camBackEnabled && shortsConfig.camFrontEnabled && !useFrontCamera) useFrontCamera = true
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var timerSeconds by remember { mutableIntStateOf(0) }
    var countdownRemaining by remember { mutableIntStateOf(0) }
    var isRecording by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var currentClipElapsedSec by remember { mutableIntStateOf(0) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var videoCaptureUseCase by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    // Photo Picker (Zero-permission multi-video selection from Gallery!)
    val galleryMultiPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val baseOrder = project.clips.size
                val added = uris.mapIndexed { idx, uri ->
                    val durMs = ShortVideoExportEngine.inspectVideoDurationMs(context, uri.toString())
                    ShortClipSegment(
                        id = "clip_${UUID.randomUUID().toString().take(8)}",
                        uri = uri.toString(),
                        sourceType = "GALLERY",
                        durationMs = durMs,
                        trimStartMs = 0L,
                        trimEndMs = durMs,
                        speed = project.globalSpeed,
                        recordedOrder = baseOrder + idx
                    )
                }
                project = project.copy(clips = project.clips + added)
                stage = ShortCreatorStage.EDITOR
            }
        }
    }

    val swapVideoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = swapDraftTarget
        if (uri != null && target != null) {
            scope.launch {
                val durMs = ShortVideoExportEngine.inspectVideoDurationMs(context, uri.toString())
                val oldProj = ShortEditProjectState.fromJsonString(target.projectJson)
                val newClip = ShortClipSegment(
                    id = "clip_${UUID.randomUUID().toString().take(8)}",
                    uri = uri.toString(),
                    sourceType = "GALLERY",
                    durationMs = durMs,
                    trimStartMs = 0L,
                    trimEndMs = durMs,
                    recordedOrder = 0
                )
                val updatedProj = oldProj.copy(draftId = target.id, clips = listOf(newClip), cutRange = ShortCutRange())
                val updatedDraft = target.copy(
                    exportedVideoUri = "",
                    durationSeconds = (durMs / 1000L).coerceAtLeast(1L),
                    projectJson = updatedProj.toJsonString(),
                    updatedAtMs = System.currentTimeMillis()
                )
                vm.saveShortDraft(updatedDraft) {
                    loadDraftIntoWorkspace(it, jumpToEditor = true)
                    showDraftsSheet = false
                }
                swapDraftTarget = null
            }
        }
    }

    // Torch live sync
    LaunchedEffect(boundCamera, torchEnabled, useFrontCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        runCatching {
            if (!useFrontCamera && cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(torchEnabled)
            } else if (useFrontCamera && torchEnabled) {
                torchEnabled = false
            }
        }
    }

    val totalRecordedSec = remember(project.clips, currentClipElapsedSec) {
        val pastSec = project.clips.sumOf { (it.trimmedDurationMs / 1000L).coerceAtLeast(1L) }.toInt()
        pastSec + currentClipElapsedSec
    }

    fun startCameraClipRecording() {
        val vc = videoCaptureUseCase ?: return
        val dir = File(context.filesDir, "youdvd_short_drafts/$activeDraftId").apply { mkdirs() }
        val outFile = File(dir, "clip_${System.currentTimeMillis()}.mp4")
        val outputOptions = FileOutputOptions.Builder(outFile).build()

        val pending = vc.output
            .prepareRecording(context, outputOptions)
            .let { rec ->
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    rec.withAudioEnabled()
                } else rec
            }

        currentClipElapsedSec = 0
        isRecording = true
        isPaused = false
        val captureSpeed = project.globalSpeed

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Pause -> isPaused = true
                is VideoRecordEvent.Resume -> isPaused = false
                is VideoRecordEvent.Finalize -> {
                    val recordedSecs = currentClipElapsedSec.coerceAtLeast(1)
                    isRecording = false
                    isPaused = false
                    currentClipElapsedSec = 0
                    activeRecording = null
                    if (!event.hasError()) {
                        val fileUri = Uri.fromFile(outFile).toString()
                        scope.launch {
                            val measuredMs = ShortVideoExportEngine.inspectVideoDurationMs(context, fileUri)
                            val durMs = maxOf(measuredMs, recordedSecs * 1000L)
                            val segment = ShortClipSegment(
                                id = "clip_${UUID.randomUUID().toString().take(8)}",
                                uri = fileUri,
                                sourceType = "CAMERA",
                                durationMs = durMs,
                                trimStartMs = 0L,
                                trimEndMs = durMs,
                                speed = captureSpeed,
                                recordedOrder = project.clips.size
                            )
                            project = project.copy(clips = project.clips + segment)
                        }
                    } else {
                        cameraError = "Clip recording error (${event.error})"
                    }
                }
            }
        }
    }

    LaunchedEffect(countdownRemaining) {
        if (countdownRemaining > 0) {
            delay(1000L)
            val next = countdownRemaining - 1
            countdownRemaining = next
            if (next == 0) startCameraClipRecording()
        }
    }

    LaunchedEffect(isRecording, isPaused, project.durationLimitSec) {
        while (isRecording) {
            delay(1000L)
            if (!isPaused) {
                currentClipElapsedSec += 1
                if (totalRecordedSec >= project.durationLimitSec) {
                    activeRecording?.stop()
                    break
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecording?.stop() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandDeepBlack)
    ) {
        when (stage) {
            ShortCreatorStage.CAMERA -> {
                // Full-Screen Vertical Camera Studio
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!shortsConfig.effectiveCameraEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VideocamOff,
                                contentDescription = null,
                                tint = BrandNeonMagenta,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = if (isBn) "শর্টস ক্যামেরা মালিক দ্বারা বন্ধ রাখা হয়েছে" else "Shorts Camera Disabled by Owner",
                                color = BrandSilverWhite,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            if (shortsConfig.effectiveUploadEnabled && shortsConfig.uploadAllowGalleryPick) {
                                Spacer(Modifier.height(16.dp))
                                OutlinedButton(
                                    onClick = {
                                        galleryMultiPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    border = BorderStroke(1.dp, BrandNeonCyan),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = BrandNeonCyan)
                                    Spacer(Modifier.width(8.dp))
                                    Text(s.galleryBtn, color = BrandSilverWhite)
                                }
                            }
                        }
                    } else if (!hasPermissions) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = s.grantPermissionsTitle,
                                tint = BrandNeonMagenta,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = s.grantPermissionsTitle,
                                color = BrandSilverWhite,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = {
                                    permissionLauncher.launch(
                                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandVibrantPurple),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("short_grant_permissions_btn")
                            ) {
                                Text(s.grantPermissionsBtn, color = BrandSilverWhite, fontWeight = FontWeight.Bold)
                            }
                            if (shortsConfig.effectiveUploadEnabled && shortsConfig.uploadAllowGalleryPick) {
                                Spacer(Modifier.height(16.dp))
                                OutlinedButton(
                                    onClick = {
                                        galleryMultiPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    border = BorderStroke(1.dp, BrandNeonCyan),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("short_permission_fallback_gallery_btn")
                                ) {
                                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = BrandNeonCyan)
                                    Spacer(Modifier.width(8.dp))
                                    Text(s.galleryBtn, color = BrandSilverWhite)
                                }
                            }
                        }
                    } else {
                        val camQuality = if (project.cameraResolution == "1080p" && shortsConfig.camRecordingQualityEnabled) Quality.FHD else Quality.HD
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }
                            },
                            update = { previewView ->
                                val future = ProcessCameraProvider.getInstance(context)
                                future.addListener({
                                    runCatching {
                                        val provider = future.get()
                                        val preview = Preview.Builder().build().also {
                                            it.setSurfaceProvider(previewView.surfaceProvider)
                                        }
                                        val recorder = Recorder.Builder()
                                            .setQualitySelector(QualitySelector.from(camQuality))
                                            .build()
                                        val vc = VideoCapture.withOutput(recorder)
                                        val selector = if (useFrontCamera) {
                                            CameraSelector.DEFAULT_FRONT_CAMERA
                                        } else {
                                            CameraSelector.DEFAULT_BACK_CAMERA
                                        }
                                        provider.unbindAll()
                                        val cam = provider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                                        boundCamera = cam
                                        videoCaptureUseCase = vc
                                        cameraError = null
                                    }.onFailure { err ->
                                        cameraError = err.localizedMessage ?: "Camera preview unavailable"
                                    }
                                }, ContextCompat.getMainExecutor(context))
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Live Visual Filter & Background Preview Overlay
                        val filterOverlay = when (project.colorFilter) {
                            ShortColorFilter.NEON_PURPLE -> Color(0x288B2CFF)
                            ShortColorFilter.CYBER_CYAN -> Color(0x2400E5FF)
                            ShortColorFilter.MAGENTA_GLOW -> Color(0x28E024FF)
                            ShortColorFilter.CINEMA -> Color(0x2A0A1B2E)
                            ShortColorFilter.VIVID -> Color(0x22FF5722)
                            ShortColorFilter.WARM -> Color(0x28FFB300)
                            ShortColorFilter.MONO -> Color(0x45303038)
                            ShortColorFilter.ORIGINAL -> Color.Transparent
                        }
                        if (filterOverlay != Color.Transparent) {
                            Box(modifier = Modifier.fillMaxSize().background(filterOverlay))
                        }
                        if (project.visualEffect == ShortVisualEffect.NEON_FRAME) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(
                                        width = 4.dp,
                                        brush = Brush.linearGradient(listOf(BrandVibrantPurple, BrandNeonMagenta, BrandNeonCyan)),
                                        shape = RoundedCornerShape(0.dp)
                                    )
                            )
                        } else if (project.visualEffect == ShortVisualEffect.VIGNETTE) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
                            )
                        }
                        if (project.gridEnabled) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val c = Color.White.copy(alpha = 0.28f)
                                drawLine(c, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1.dp.toPx())
                                drawLine(c, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), strokeWidth = 1.dp.toPx())
                                drawLine(c, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1.dp.toPx())
                                drawLine(c, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), strokeWidth = 1.dp.toPx())
                            }
                        }
                    }

                    if (cameraError != null) {
                        Surface(
                            color = BrandDeepBlack.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(20.dp)
                        ) {
                            Text(
                                text = cameraError!!,
                                color = BrandSilverWhite,
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    if (countdownRemaining > 0) {
                        Surface(
                            shape = CircleShape,
                            color = BrandVibrantPurple.copy(alpha = 0.9f),
                            border = BorderStroke(2.dp, BrandNeonCyan),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(96.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$countdownRemaining",
                                    color = BrandSilverWhite,
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    // TOP BAR: Segmented Progress + Back + Camera Settings + Duration Selector
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Segmented clip progress bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.White.copy(alpha = 0.22f)),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            val totalWeight = project.durationLimitSec.coerceAtLeast(15).toFloat()
                            val filledPct = (totalRecordedSec.toFloat() / totalWeight).coerceIn(0f, 1f)
                            if (filledPct > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(filledPct)
                                        .background(Brush.horizontalGradient(listOf(BrandVibrantPurple, BrandNeonMagenta, BrandNeonCyan)))
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = onCloseCreator,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(BrandDeepBlack.copy(alpha = 0.55f))
                                    .testTag("short_cam_close_btn")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Close", tint = BrandSilverWhite)
                            }

                            // Duration Limit Selector (filtered by Owner uploadMaxDurationSec)
                            val allowedDurations = remember(shortsConfig.uploadMaxDurationSec) {
                                listOf(15, 30, 60, 180).filter { it <= shortsConfig.uploadMaxDurationSec }.ifEmpty { listOf(15) }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(BrandDeepBlack.copy(alpha = 0.58f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                items(allowedDurations) { limitSec ->
                                    val selected = project.durationLimitSec == limitSec
                                    Surface(
                                        onClick = { if (!isRecording) project = project.copy(durationLimitSec = limitSec) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) BrandVibrantPurple else Color.Transparent,
                                        modifier = Modifier.testTag("short_duration_${limitSec}s")
                                    ) {
                                        Text(
                                            text = "${limitSec}s",
                                            color = if (selected) BrandSilverWhite else BrandSilverMuted,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { showCameraSettingsSheet = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(BrandDeepBlack.copy(alpha = 0.55f))
                                    .testTag("short_cam_settings_btn")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = s.cameraSettings, tint = BrandNeonCyan)
                            }
                        }

                        if (isRecording || project.clips.isNotEmpty() || project.backgroundMode != ShortBackgroundMode.OFF) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isRecording && !isPaused) Color(0xCC9B1C31) else BrandDeepBlack.copy(alpha = 0.68f)
                                ) {
                                    Text(
                                        text = buildString {
                                            if (isRecording) {
                                                append(if (isPaused) "PAUSED " else "REC ")
                                            }
                                            append("${totalRecordedSec}s / ${project.durationLimitSec}s")
                                            if (project.clips.isNotEmpty()) append(" • ${project.clips.size} ${s.clipsCount}")
                                        },
                                        color = BrandSilverWhite,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                if (project.backgroundMode != ShortBackgroundMode.OFF) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = BrandVibrantPurple.copy(alpha = 0.85f)
                                    ) {
                                        Text(
                                            text = "AI BG: ${if (isBn) project.backgroundMode.labelBn else project.backgroundMode.labelEn}",
                                            color = BrandSilverWhite,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // RIGHT RAIL: Custom YOU DVD Camera Tools (Owner-controlled via ShortsSystemConfigEntity)
                    val disabledFilters = remember(shortsConfig.disabledFiltersCsv) { shortsConfig.disabledFilterNames() }
                    val allowedFilters = remember(disabledFilters) {
                        ShortColorFilter.entries.filter { it == ShortColorFilter.ORIGINAL || it.name !in disabledFilters }
                    }
                    val railTools = buildList {
                        if (shortsConfig.camSwitchEnabled && shortsConfig.camFrontEnabled && shortsConfig.camBackEnabled) {
                            add(ShortRailTool("flip", s.flipCamera, Icons.Filled.Cameraswitch, if (useFrontCamera) "Front" else "Back", useFrontCamera))
                        }
                        if (shortsConfig.camFlashEnabled) {
                            add(ShortRailTool("flash", s.flashTorch, if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff, if (torchEnabled) "On" else "Off", torchEnabled))
                        }
                        if (shortsConfig.effectiveEditingEnabled && shortsConfig.editSpeedEnabled) {
                            add(ShortRailTool("speed", s.speedLabel, Icons.Filled.Speed, "${project.globalSpeed}x", project.globalSpeed != 1f))
                        }
                        if (shortsConfig.camTimerEnabled) {
                            add(ShortRailTool("timer", s.timerLabel, Icons.Filled.Timer, if (timerSeconds == 0) "Off" else "${timerSeconds}s", timerSeconds > 0))
                        }
                        if (shortsConfig.effectiveFiltersEnabled && allowedFilters.isNotEmpty()) {
                            add(ShortRailTool("filter", s.filtersLabel, Icons.Filled.FilterVintage, if (isBn) project.colorFilter.labelBn else project.colorFilter.labelEn, project.colorFilter != ShortColorFilter.ORIGINAL))
                        }
                        if (shortsConfig.effectiveEffectsEnabled) {
                            add(ShortRailTool("effect", s.effectsLabel, Icons.Filled.AutoAwesome, if (isBn) project.visualEffect.labelBn else project.visualEffect.labelEn, project.visualEffect != ShortVisualEffect.NONE))
                        }
                        if (shortsConfig.effectiveBackgroundRemoveEnabled) {
                            add(ShortRailTool("bg", s.backgroundLabel, Icons.Filled.PersonPin, if (project.backgroundMode == ShortBackgroundMode.OFF) "Off" else "AI", project.backgroundMode != ShortBackgroundMode.OFF))
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp, top = 100.dp, bottom = 140.dp)
                            .width(72.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        items(railTools) { tool ->
                            Surface(
                                onClick = {
                                    when (tool.key) {
                                        "flip" -> if (!isRecording) useFrontCamera = !useFrontCamera
                                        "flash" -> if (!useFrontCamera) torchEnabled = !torchEnabled
                                        "speed" -> {
                                            val speeds = listOf(0.5f, 1.0f, 1.5f, 2.0f)
                                            val next = speeds[(speeds.indexOf(project.globalSpeed) + 1) % speeds.size]
                                            project = project.copy(globalSpeed = next)
                                        }
                                        "timer" -> timerSeconds = when (timerSeconds) { 0 -> 3; 3 -> 5; 5 -> 10; else -> 0 }
                                        "filter" -> {
                                            val curIdx = allowedFilters.indexOf(project.colorFilter).coerceAtLeast(0)
                                            project = project.copy(colorFilter = allowedFilters[(curIdx + 1) % allowedFilters.size])
                                        }
                                        "effect" -> {
                                            val all = ShortVisualEffect.entries
                                            project = project.copy(visualEffect = all[(all.indexOf(project.visualEffect) + 1) % all.size])
                                        }
                                        "bg" -> {
                                            val all = ShortBackgroundMode.entries
                                            project = project.copy(backgroundMode = all[(all.indexOf(project.backgroundMode) + 1) % all.size])
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (tool.isActive) BrandVibrantPurple.copy(alpha = 0.78f) else BrandDeepBlack.copy(alpha = 0.62f),
                                border = BorderStroke(1.dp, if (tool.isActive) BrandNeonCyan else Color.White.copy(alpha = 0.2f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("short_rail_${tool.key}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(tool.icon, contentDescription = tool.label, tint = BrandSilverWhite, modifier = Modifier.size(19.dp))
                                    Text(tool.label, color = BrandSilverWhite, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(tool.valueText, color = BrandNeonCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    // BOTTOM CONTROLS: Gallery + Record/Pause/Resume/Stop + Drafts + Next(Edit)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, BrandDeepBlack.copy(alpha = 0.88f))))
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (isRecording) {
                            // Pause / Resume + Stop Clip Controls
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        if (isPaused) activeRecording?.resume() else activeRecording?.pause()
                                    },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = BrandElectricBlue.copy(alpha = 0.85f),
                                        contentColor = BrandSilverWhite
                                    ),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("short_cam_pause_resume_btn")
                                ) {
                                    Icon(if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isPaused) s.resumeBtn else s.pauseBtn)
                                }
                                Button(
                                    onClick = { activeRecording?.stop() },
                                    colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("short_cam_stop_clip_btn")
                                ) {
                                    Icon(Icons.Filled.Stop, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.stopClipBtn)
                                }
                            }
                        } else if (project.clips.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        project = project.copy(clips = project.clips.dropLast(1))
                                    },
                                    modifier = Modifier.testTag("short_cam_undo_clip_btn")
                                ) {
                                    Icon(Icons.Filled.Backspace, contentDescription = null, tint = BrandNeonMagenta, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.deleteLastClip, color = BrandSilverWhite)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Gallery Picker
                            if (shortsConfig.effectiveUploadEnabled && shortsConfig.uploadAllowGalleryPick) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = !isRecording) {
                                            galleryMultiPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                            )
                                        }
                                        .padding(6.dp)
                                        .testTag("short_cam_gallery_btn")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(BrandVibrantPurple.copy(alpha = 0.45f))
                                            .border(1.dp, BrandNeonCyan, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.PhotoLibrary, contentDescription = s.galleryBtn, tint = BrandSilverWhite, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(s.galleryBtn, color = BrandSilverWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            } else {
                                Spacer(Modifier.width(56.dp))
                            }

                            // Drafts Button
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isRecording) { showDraftsSheet = true }
                                    .padding(6.dp)
                                    .testTag("short_cam_drafts_btn")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (drafts.isNotEmpty()) {
                                            Badge(containerColor = BrandNeonMagenta) { Text("${drafts.size}") }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.Drafts, contentDescription = s.draftsBtn, tint = BrandSilverWhite, modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(s.draftsBtn, color = BrandSilverWhite, fontSize = 11.sp)
                            }

                            // Center YOU DVD Shutter Record Button
                            if (shortsConfig.effectiveCameraEnabled) {
                                YouDvdShutterButton(
                                    isRecording = isRecording,
                                    isPaused = isPaused,
                                    contentDesc = if (isRecording) s.stopClipBtn else s.recordBtn,
                                    onClick = {
                                        if (!hasPermissions) {
                                            permissionLauncher.launch(
                                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                            )
                                        } else if (isRecording) {
                                            activeRecording?.stop()
                                        } else if (timerSeconds > 0) {
                                            countdownRemaining = timerSeconds
                                        } else {
                                            startCameraClipRecording()
                                        }
                                    },
                                    modifier = Modifier.testTag("short_cam_record_btn")
                                )
                            } else {
                                Spacer(Modifier.width(64.dp))
                            }

                            // Next / Edit Button
                            if (project.clips.isNotEmpty() && !isRecording) {
                                Button(
                                    onClick = {
                                        stage = if (shortsConfig.effectiveEditingEnabled) {
                                            ShortCreatorStage.EDITOR
                                        } else {
                                            ShortCreatorStage.PREVIEW
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandNeonCyan, contentColor = BrandDeepBlack),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("short_cam_next_edit_btn")
                                ) {
                                    Text(s.nextEditBtn, fontWeight = FontWeight.ExtraBold)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Filled.Check, contentDescription = s.nextEditBtn, modifier = Modifier.size(18.dp))
                                }
                            } else {
                                Spacer(Modifier.width(72.dp))
                            }
                        }
                    }
                }
            }

            ShortCreatorStage.EDITOR -> {
                ShortVideoEditorView(
                    vm = vm,
                    strings = s,
                    isBn = isBn,
                    project = project,
                    shortsConfig = shortsConfig,
                    shortsEffects = shortsEffectItems,
                    onProjectChange = { project = it },
                    onBackToCamera = { stage = ShortCreatorStage.CAMERA },
                    onSaveDraft = { persistCurrentDraft() },
                    onAddMoreFromGallery = {
                        if (shortsConfig.effectiveUploadEnabled && shortsConfig.uploadAllowGalleryPick) {
                            galleryMultiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                    },
                    onProceedToPreview = { finalUri ->
                        exportedMediaUri = finalUri
                        stage = ShortCreatorStage.PREVIEW
                    }
                )
            }

            ShortCreatorStage.PREVIEW -> {
                ShortVideoPreviewView(
                    strings = s,
                    isBn = isBn,
                    project = project,
                    exportedMediaUri = exportedMediaUri.ifBlank { project.clips.firstOrNull()?.uri.orEmpty() },
                    onEditAgain = { stage = ShortCreatorStage.EDITOR },
                    onSaveDraft = { persistCurrentDraft() },
                    onContinueUpload = {
                        vm.resetShortUploadProgress()
                        stage = ShortCreatorStage.UPLOAD_DETAILS
                    }
                )
            }

            ShortCreatorStage.UPLOAD_DETAILS -> {
                ShortUploadDetailsView(
                    vm = vm,
                    strings = s,
                    isBn = isBn,
                    project = project,
                    exportedMediaUri = exportedMediaUri.ifBlank { project.clips.firstOrNull()?.uri.orEmpty() },
                    draftId = activeDraftId,
                    title = draftTitle,
                    onTitleChange = { draftTitle = it },
                    description = draftDescription,
                    onDescriptionChange = { draftDescription = it },
                    hashtags = draftHashtags,
                    onHashtagsChange = { draftHashtags = it },
                    category = draftCategory,
                    onCategoryChange = { draftCategory = it },
                    coverImageUri = draftCoverUri,
                    onCoverImageUriChange = { draftCoverUri = it },
                    audienceType = draftAudience,
                    onAudienceTypeChange = { draftAudience = it },
                    publishStatus = draftPublishStatus,
                    onPublishStatusChange = { draftPublishStatus = it },
                    commentPolicy = draftCommentPolicy,
                    onCommentPolicyChange = { draftCommentPolicy = it },
                    onBackToPreview = { stage = ShortCreatorStage.PREVIEW },
                    onSaveDraft = { persistCurrentDraft() },
                    onOpenSignIn = onOpenSignIn,
                    onCreateChannel = onCreateChannel,
                    onPublished = {
                        onPublishedNavigateToShorts()
                    }
                )
            }
        }
    }

    if (showCameraSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCameraSettingsSheet = false },
            containerColor = Color(0xFF141126),
            contentColor = BrandSilverWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(s.cameraSettings, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (shortsConfig.camResolutionEnabled) {
                    Text(s.resolutionLabel, style = MaterialTheme.typography.labelMedium, color = BrandSilverMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("720p", "1080p").forEach { res ->
                            FilterChip(
                                selected = project.cameraResolution == res,
                                onClick = { project = project.copy(cameraResolution = res) },
                                label = { Text(res) }
                            )
                        }
                    }
                }
                if (shortsConfig.camFrameRateEnabled) {
                    Text(s.fpsLabel, style = MaterialTheme.typography.labelMedium, color = BrandSilverMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30, 60).forEach { fps ->
                            FilterChip(
                                selected = project.cameraFps == fps,
                                onClick = { project = project.copy(cameraFps = fps) },
                                label = { Text("${fps} FPS") }
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.gridLines, modifier = Modifier.weight(1f))
                    Switch(
                        checked = project.gridEnabled,
                        onCheckedChange = { project = project.copy(gridEnabled = it) },
                        modifier = Modifier.testTag("short_cam_grid_switch")
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.stabilization, modifier = Modifier.weight(1f))
                    Switch(
                        checked = project.stabilizationEnabled,
                        onCheckedChange = { project = project.copy(stabilizationEnabled = it) }
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showDraftsSheet) {
        ShortDraftsModalSheet(
            drafts = drafts,
            strings = s,
            onDismiss = { showDraftsSheet = false },
            onReopenDraft = { draft ->
                loadDraftIntoWorkspace(draft, jumpToEditor = draft.projectJson.isNotBlank())
                showDraftsSheet = false
            },
            onSwapDraftVideo = { draft ->
                swapDraftTarget = draft
                swapVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            },
            onDeleteDraft = { draft -> vm.deleteShortDraft(draft.id) }
        )
    }
}
