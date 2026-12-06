package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.PlatformConfigEntity
import com.example.model.AppLanguage
import com.example.model.CommentPolicy
import com.example.model.ContentType
import com.example.model.VideoFilterPreset
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.delay
import java.io.File

enum class CreationStudioMode(val labelBn: String, val labelEn: String) {
    VIDEO("ভিডিও", "Video"),
    SHORT("শর্ট", "Short"),
    LIVE("লাইভ", "Live"),
    POST("পোস্ট", "Post")
}

data class CameraCaptureResult(
    val mediaUri: String,
    val contentType: ContentType,
    val durationSeconds: Long,
    val filterPreset: VideoFilterPreset,
    val commentPolicy: CommentPolicy,
    val toolsUsedCsv: String
)

private data class CameraToolSpec(
    val key: String,
    val labelBn: String,
    val icon: ImageVector,
    val valueText: String
)

@Composable
fun CameraCreationStudioScreen(
    vm: TuboxViewModel,
    config: PlatformConfigEntity,
    onVideoOrShortCaptured: (CameraCaptureResult) -> Unit,
    onLiveStarted: () -> Unit,
    onPostPublished: () -> Unit,
    allowShortCreation: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI

    val availableModes = remember(config, allowShortCreation) {
        buildList {
            if (config.videoUploadsEnabled) add(CreationStudioMode.VIDEO)
            if (allowShortCreation && config.shortsEnabled) add(CreationStudioMode.SHORT)
            if (com.example.live.LiveFeatureGate.isAnyLiveEnabled(config)) add(CreationStudioMode.LIVE)
            if (config.postEnabled) add(CreationStudioMode.POST)
        }.ifEmpty { listOf(CreationStudioMode.VIDEO) }
    }
    var selectedMode by remember(availableModes) {
        mutableStateOf(availableModes.first())
    }
    LaunchedEffect(availableModes) {
        if (selectedMode !in availableModes) {
            selectedMode = availableModes.first()
        }
    }

    // 10 Camera & Studio Tools State
    var useFrontCamera by remember { mutableStateOf(false) } // 1. Flip
    var timerSeconds by remember { mutableIntStateOf(0) } // 2. Timer: 0, 3, 5, 10
    var countdownRemaining by remember { mutableIntStateOf(0) }
    var durationLimitSec by remember { mutableIntStateOf(60) } // 3. Duration: 15, 60, 180, 0(Max)
    var activeEffect by remember { mutableStateOf("None") } // 4. Effects: None, Neon, Vignette, Frame
    var speedLabel by remember { mutableStateOf("1x") } // 5. Speed: 0.5x, 1x, 1.5x, 2x
    var greenScreenMode by remember { mutableStateOf("Off") } // 6. Green Screen: Off, Studio, Cyber, News
    var retouchLevel by remember { mutableStateOf("Off") } // 7. Retouch: Off, Soft, Studio
    var filterPreset by remember { mutableStateOf(VideoFilterPreset.ORIGINAL) } // 8. Filters
    var torchEnabled by remember { mutableStateOf(false) } // 9. Lighting (torch + exposure)
    var exposureStep by remember { mutableIntStateOf(0) }
    var commentPolicy by remember { mutableStateOf(CommentPolicy.ALLOW_ALL) } // 10. Comments

    var expandedToolDrawer by remember { mutableStateOf<String?>(null) }

    // CameraX & Recording state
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

    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var cameraErrorText by remember { mutableStateOf<String?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var videoCaptureUseCase by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }

    // Post Composer state
    var postText by remember { mutableStateOf("") }
    var postImageUri by remember { mutableStateOf("") }
    var postPollA by remember { mutableStateOf("") }
    var postPollB by remember { mutableStateOf("") }
    val postImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { postImageUri = it.toString() }
    }

    // Live Composer state
    var liveTitle by remember { mutableStateOf("") }
    var liveCategory by remember { mutableStateOf("Entertainment") }

    // Torch & Exposure live sync with CameraX CameraControl
    LaunchedEffect(boundCamera, torchEnabled, exposureStep, useFrontCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        runCatching {
            if (!useFrontCamera && cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(torchEnabled)
            } else if (useFrontCamera && torchEnabled) {
                torchEnabled = false
            }
            val expRange = cam.cameraInfo.exposureState.exposureCompensationRange
            val targetIdx = exposureStep.coerceIn(expRange.lower, expRange.upper)
            cam.cameraControl.setExposureCompensationIndex(targetIdx)
        }
    }

    fun startRecordingNow() {
        val vc = videoCaptureUseCase ?: return
        val toolsCsv = buildList {
            add("Camera:${if (useFrontCamera) "Front" else "Back"}")
            if (timerSeconds > 0) add("Timer:${timerSeconds}s")
            if (durationLimitSec > 0) add("Cap:${durationLimitSec}s")
            if (activeEffect != "None") add("Effect:$activeEffect")
            if (speedLabel != "1x") add("Speed:$speedLabel")
            if (greenScreenMode != "Off") add("GreenScreen:$greenScreenMode")
            if (retouchLevel != "Off") add("Retouch:$retouchLevel")
            add("Filter:${filterPreset.name}")
            if (torchEnabled || exposureStep != 0) add("Light:${if (torchEnabled) "Torch" else "Exp$exposureStep"}")
            add("Comments:${commentPolicy.name}")
        }.joinToString(",")

        val outDir = File(context.cacheDir, "tubox_captures").apply { mkdirs() }
        val outFile = File(outDir, "tubox_${System.currentTimeMillis()}.mp4")
        val outputOptions = FileOutputOptions.Builder(outFile).build()

        val pending = vc.output
            .prepareRecording(context, outputOptions)
            .let { rec ->
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    rec.withAudioEnabled()
                } else {
                    rec
                }
            }

        elapsedSec = 0
        isRecording = true
        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Finalize -> {
                    isRecording = false
                    activeRecording = null
                    if (!event.hasError()) {
                        val finalUri = Uri.fromFile(outFile).toString()
                        val targetType = if (allowShortCreation && selectedMode == CreationStudioMode.SHORT) ContentType.SHORT else ContentType.LONG
                        onVideoOrShortCaptured(
                            CameraCaptureResult(
                                mediaUri = finalUri,
                                contentType = targetType,
                                durationSeconds = elapsedSec.coerceAtLeast(1).toLong(),
                                filterPreset = filterPreset,
                                commentPolicy = commentPolicy,
                                toolsUsedCsv = toolsCsv
                            )
                        )
                    } else {
                        cameraErrorText = "রেকর্ডিং সম্পন্ন হয়নি (Error ${event.error})"
                    }
                }
            }
        }
    }

    // Timer Countdown & Recording Duration Timer
    LaunchedEffect(countdownRemaining) {
        if (countdownRemaining > 0) {
            delay(1000L)
            val next = countdownRemaining - 1
            countdownRemaining = next
            if (next == 0) {
                startRecordingNow()
            }
        }
    }

    LaunchedEffect(isRecording, durationLimitSec) {
        while (isRecording) {
            delay(1000L)
            elapsedSec += 1
            if (durationLimitSec > 0 && elapsedSec >= durationLimitSec) {
                activeRecording?.stop()
                break
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecording?.stop() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 4 Publish Mode Selector Bar: 1. Video | 2. Short | 3. Live | 4. Post
        Surface(color = Color(0xFF121218), contentColor = Color.White) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableModes.forEach { mode ->
                    val selected = selectedMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { if (!isRecording) selectedMode = mode },
                        label = {
                            Text(
                                text = if (isBn) mode.labelBn else mode.labelEn,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TuboxCrimson,
                            selectedLabelColor = Color.White,
                            containerColor = Color(0xFF23232D),
                            labelColor = Color(0xFFD0D0DC)
                        ),
                        modifier = Modifier.testTag("studio_mode_${mode.name.lowercase()}")
                    )
                }
            }
        }

        if (selectedMode == CreationStudioMode.POST) {
            // Mode 4: Community Post Composer
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isBn) "নতুন কমিউনিটি পোস্ট তৈরি করুন" else "Create Channel Post",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = postText,
                                onValueChange = { postText = it },
                                label = { Text(if (isBn) "আপনার দর্শকদের কিছু লিখুন (#হ্যাশট্যাগসহ) *" else "Write post caption & #hashtags *") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("studio_post_text_input"),
                                minLines = 3
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = {
                                        postImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("studio_post_image_picker")
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (postImageUri.isBlank()) "ছবি যুক্ত করুন" else "ছবি পরিবর্তিত")
                                }
                                if (postImageUri.isNotBlank()) {
                                    AsyncImage(
                                        model = postImageUri,
                                        contentDescription = "Post attachment preview",
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = postPollA,
                                    onValueChange = { postPollA = it },
                                    label = { Text("Poll অপশন ১ (ঐচ্ছিক)") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = postPollB,
                                    onValueChange = { postPollB = it },
                                    label = { Text("Poll অপশন ২ (ঐচ্ছিক)") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                            Button(
                                onClick = {
                                    vm.createCommunityPost(
                                        text = postText,
                                        imageUri = postImageUri,
                                        pollOptionA = postPollA,
                                        pollOptionB = postPollB,
                                        onPosted = onPostPublished
                                    )
                                },
                                enabled = postText.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("studio_post_publish_btn")
                            ) {
                                Icon(Icons.Filled.Send, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("পোস্ট প্রকাশ করুন")
                            }
                        }
                    }
                }
            }
        } else {
            // Modes 1, 2, 3: Real CameraX Preview + All 10 Studio Tools
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.Black)
            ) {
                if (!hasPermissions) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Filled.CameraAlt,
                            contentDescription = "Camera permission",
                            tint = Color.White,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (isBn) {
                                if (allowShortCreation) "ভিডিও, শর্টস ও লাইভের জন্য ক্যামেরা এবং মাইক্রোফোন অনুমতি দিন"
                                else "ভিডিও ও লাইভের জন্য ক্যামেরা এবং মাইক্রোফোন অনুমতি দিন"
                            } else {
                                "Grant Camera & Microphone permission to record"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("grant_camera_perm_btn")
                        ) {
                            Text(if (isBn) "ক্যামেরা চালু করুন" else "Enable Camera")
                        }
                    }
                } else {
                    // Live CameraX PreviewView
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                            }
                        },
                        update = { previewView ->
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                            cameraProviderFuture.addListener({
                                runCatching {
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }
                                    val recorder = Recorder.Builder()
                                        .setQualitySelector(QualitySelector.from(Quality.HD))
                                        .build()
                                    val vc = VideoCapture.withOutput(recorder)
                                    val selector = if (useFrontCamera) {
                                        CameraSelector.DEFAULT_FRONT_CAMERA
                                    } else {
                                        CameraSelector.DEFAULT_BACK_CAMERA
                                    }
                                    cameraProvider.unbindAll()
                                    val cam = cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                                    boundCamera = cam
                                    videoCaptureUseCase = vc
                                    cameraErrorText = null
                                }.onFailure { err ->
                                    cameraErrorText = err.localizedMessage ?: "Camera preview unavailable on this device"
                                }
                            }, ContextCompat.getMainExecutor(context))
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Visual FX / Filter / Green Screen / Retouch Live Overlays
                    val filterTint = when (filterPreset) {
                        VideoFilterPreset.CINEMA -> Color(0x280D1B2A)
                        VideoFilterPreset.VIVID -> Color(0x22FF5722)
                        VideoFilterPreset.WARM -> Color(0x28FFB300)
                        VideoFilterPreset.ORIGINAL -> Color.Transparent
                    }
                    if (filterTint != Color.Transparent) {
                        Box(modifier = Modifier.fillMaxSize().background(filterTint))
                    }
                    if (greenScreenMode != "Off") {
                        val gsColor = when (greenScreenMode) {
                            "Studio" -> Color(0x40059669)
                            "Cyber" -> Color(0x457C3AED)
                            else -> Color(0x451D4ED8)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(6.dp, gsColor)
                                .background(Brush.verticalGradient(listOf(gsColor, Color.Transparent, gsColor)))
                        )
                    }
                    if (retouchLevel != "Off") {
                        val alpha = if (retouchLevel == "Soft") 0.08f else 0.14f
                        Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = alpha)))
                    }
                    if (activeEffect == "Neon") {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(
                                    width = 4.dp,
                                    brush = Brush.linearGradient(listOf(TuboxCrimson, Color(0xFF22D3EE))),
                                    shape = RoundedCornerShape(0.dp)
                                )
                        )
                    } else if (activeEffect == "Vignette") {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f))
                                    )
                                )
                        )
                    }

                    if (cameraErrorText != null) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = cameraErrorText!!,
                                color = Color.White,
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    // Countdown badge overlay
                    if (countdownRemaining > 0) {
                        Surface(
                            shape = CircleShape,
                            color = TuboxCrimson.copy(alpha = 0.88f),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(92.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$countdownRemaining",
                                    color = Color.White,
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    // Top Status Bar inside camera view
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = buildString {
                                    append(if (selectedMode == CreationStudioMode.LIVE) "LIVE READY" else selectedMode.labelEn.uppercase())
                                    append(" • $speedLabel • ${filterPreset.name}")
                                    if (isRecording) {
                                        append(" • REC ${elapsedSec}s")
                                        if (durationLimitSec > 0) append("/${durationLimitSec}s")
                                    }
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        if (durationLimitSec > 0 && isRecording) {
                            LinearProgressIndicator(
                                progress = { (elapsedSec.toFloat() / durationLimitSec.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.width(96.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = TuboxCrimson
                            )
                        }
                    }

                    // 10 Camera Studio Tools Vertical Side Rail
                    val studioTools = listOf(
                        CameraToolSpec("flip", "ফ্লিপ", Icons.Filled.Cameraswitch, if (useFrontCamera) "Front" else "Back"),
                        CameraToolSpec("timer", "টাইমার", Icons.Filled.Timer, if (timerSeconds == 0) "Off" else "${timerSeconds}s"),
                        CameraToolSpec("duration", "সময়সীমা", Icons.Filled.Schedule, if (durationLimitSec == 0) "Max" else "${durationLimitSec}s"),
                        CameraToolSpec("effects", "ইফেক্ট", Icons.Filled.AutoAwesome, activeEffect),
                        CameraToolSpec("speed", "গতি", Icons.Filled.Speed, speedLabel),
                        CameraToolSpec("greenscreen", "গ্রিন স্ক্রিন", Icons.Filled.Wallpaper, greenScreenMode),
                        CameraToolSpec("retouch", "রিটাচ", Icons.Filled.FaceRetouchingNatural, retouchLevel),
                        CameraToolSpec("filters", "ফিল্টার", Icons.Filled.FilterVintage, filterPreset.name.take(4)),
                        CameraToolSpec("lighting", "লাইটিং", Icons.Filled.FlashOn, if (torchEnabled) "Torch" else "Exp:$exposureStep"),
                        CameraToolSpec("comments", "কমেন্ট", Icons.Filled.Comment, if (commentPolicy == CommentPolicy.DISABLED) "Off" else "On")
                    )

                    LazyColumn(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 8.dp, top = 44.dp, bottom = 92.dp)
                            .width(74.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        items(studioTools) { tool ->
                            Surface(
                                onClick = {
                                    when (tool.key) {
                                        "flip" -> if (!isRecording) useFrontCamera = !useFrontCamera
                                        "timer" -> timerSeconds = when (timerSeconds) { 0 -> 3; 3 -> 5; 5 -> 10; else -> 0 }
                                        "duration" -> durationLimitSec = when (durationLimitSec) { 15 -> 60; 60 -> 180; 180 -> 0; else -> 15 }
                                        "speed" -> speedLabel = when (speedLabel) { "0.5x" -> "1x"; "1x" -> "1.5x"; "1.5x" -> "2x"; else -> "0.5x" }
                                        "effects" -> activeEffect = when (activeEffect) { "None" -> "Neon"; "Neon" -> "Vignette"; "Vignette" -> "Grid"; else -> "None" }
                                        "greenscreen" -> greenScreenMode = when (greenScreenMode) { "Off" -> "Studio"; "Studio" -> "Cyber"; "Cyber" -> "News"; else -> "Off" }
                                        "retouch" -> retouchLevel = when (retouchLevel) { "Off" -> "Soft"; "Soft" -> "Studio"; else -> "Off" }
                                        "filters" -> {
                                            val vals = VideoFilterPreset.entries
                                            filterPreset = vals[(vals.indexOf(filterPreset) + 1) % vals.size]
                                        }
                                        "lighting" -> expandedToolDrawer = if (expandedToolDrawer == "lighting") null else "lighting"
                                        "comments" -> expandedToolDrawer = if (expandedToolDrawer == "comments") null else "comments"
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.62f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("camera_tool_${tool.key}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = tool.icon,
                                        contentDescription = tool.labelBn,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = tool.labelBn,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tool.valueText,
                                        color = TuboxAmber,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Expanded Sub-controls for Lighting / Comments or Live Broadcast Meta
                    if (expandedToolDrawer == "lighting") {
                        Surface(
                            color = Color.Black.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(start = 12.dp, end = 90.dp, bottom = 96.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("টর্চ লাইট (Flash)", color = Color.White, modifier = Modifier.weight(1f))
                                    Switch(checked = torchEnabled, onCheckedChange = { torchEnabled = it })
                                }
                                Text("এক্সপোজার আলো: $exposureStep", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = exposureStep.toFloat(),
                                    onValueChange = { exposureStep = it.toInt() },
                                    valueRange = -4f..4f,
                                    steps = 7
                                )
                            }
                        }
                    } else if (expandedToolDrawer == "comments") {
                        Surface(
                            color = Color.Black.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(start = 12.dp, end = 90.dp, bottom = 96.dp)
                        ) {
                            LazyRow(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(CommentPolicy.entries) { cp ->
                                    FilterChip(
                                        selected = commentPolicy == cp,
                                        onClick = {
                                            commentPolicy = cp
                                            expandedToolDrawer = null
                                        },
                                        label = { Text(cp.displayName) }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Action Bar (Record Video/Short OR Start Live Broadcast)
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        if (selectedMode == CreationStudioMode.LIVE) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = liveTitle,
                                        onValueChange = { liveTitle = it },
                                        placeholder = { Text("লাইভের শিরোনাম লিখুন *") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("studio_live_title_input"),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedContainerColor = Color(0xFF1F1F29),
                                            unfocusedContainerColor = Color(0xFF1F1F29)
                                        )
                                    )
                                    Button(
                                        onClick = {
                                            vm.startLive(liveTitle.ifBlank { "Live Stream" }, liveCategory) {
                                                onLiveStarted()
                                            }
                                        },
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("studio_go_live_btn"),
                                        colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White)
                                    ) {
                                        Icon(Icons.Filled.Sensors, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Go Live", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selectedMode == CreationStudioMode.SHORT) "9:16 শর্ট" else "16:9 ভিডিও",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Button(
                                    onClick = {
                                        if (isRecording) {
                                            activeRecording?.stop()
                                        } else if (timerSeconds > 0) {
                                            countdownRemaining = timerSeconds
                                        } else {
                                            startRecordingNow()
                                        }
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isRecording) TuboxEmerald else TuboxCrimson,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .size(64.dp)
                                        .testTag("studio_record_btn"),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                                        contentDescription = if (isRecording) "Stop recording" else "Start recording",
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Text(
                                    text = if (isRecording) "থামান" else "রেকর্ড",
                                    color = TuboxAmber,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
