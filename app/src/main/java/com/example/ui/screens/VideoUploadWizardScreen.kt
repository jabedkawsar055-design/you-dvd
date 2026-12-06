package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.localization.TuboxUiStrings
import com.example.model.*
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.components.formatDuration
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel

private data class PickedVideoInfo(
    val displayName: String,
    val sizeMb: Double
)

private fun inspectPickedVideo(context: Context, uri: Uri): PickedVideoInfo {
    var name = uri.lastPathSegment ?: "Selected video"
    var sizeBytes = 0L
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
    }
    val sizeMb = if (sizeBytes > 0L) sizeBytes / (1024.0 * 1024.0) else 0.0
    return PickedVideoInfo(displayName = name, sizeMb = sizeMb)
}

@Composable
fun VideoUploadScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onUploaded: () -> Unit,
    onCreateChannel: () -> Unit,
    allowShortUpload: Boolean = true,
    studioContext: Boolean = !allowShortUpload,
    longOnlyStrict: Boolean = false,
    onBackClick: () -> Unit = onUploaded,
    onHomeClick: () -> Unit = onUploaded
) {
    if (longOnlyStrict && studioContext) {
        StudioLongVideoUploadScreen(
            vm = vm,
            strings = strings,
            onUploaded = onUploaded,
            onCreateChannel = onCreateChannel,
            onBackClick = onBackClick,
            onHomeClick = onHomeClick
        )
        return
    }
    val context = LocalContext.current
    val channel by vm.myChannel.collectAsStateWithLifecycle()

    if (channel == null || !channel!!.isApproved) {
        EmptyStateView(
            icon = Icons.Filled.Lock,
            title = "Approved Channel Required",
            subtitle = "YouTube-style Studio uploads unlock once you create your Creator or Business channel.",
            actionLabel = strings.createChannel,
            onAction = onCreateChannel
        )
        return
    }

    val ch = channel!!
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val simpleConfig by vm.simpleVideoConfig.collectAsStateWithLifecycle()
    val activeVideoCategories by vm.activeVideoCategories.collectAsStateWithLifecycle()
    val studioSettings by vm.myChannelStudioSettings.collectAsStateWithLifecycle()
    val uploadCategories = remember(activeVideoCategories, config.enabledCategoriesCsv) {
        val dynamic = activeVideoCategories.map { it.name.trim() }.filter { it.isNotEmpty() }
        if (dynamic.isNotEmpty()) {
            dynamic
        } else {
            val parsed = config.enabledCategoriesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            parsed.ifEmpty { listOf("Entertainment") }
        }
    }
    if (longOnlyStrict && !simpleConfig.effectiveUploadEnabled) {
        EmptyStateView(
            icon = Icons.Filled.CloudOff,
            title = "Simple Video Upload Disabled",
            subtitle = "অ্যাপের মালিক বর্তমানে সাধারণ ভিডিও আপলোড সাময়িকভাবে বন্ধ রেখেছেন।",
            actionLabel = "Back",
            onAction = onUploaded
        )
        return
    }
    val playlists by remember(ch.id) { vm.repository.observeChannelPlaylists(ch.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var studioEntryMode by remember { mutableStateOf("UPLOAD") } // "CAMERA" or "UPLOAD"
    var currentStep by remember { mutableIntStateOf(0) } // 0=Media & Edit, 1=Details & Checks, 2=Visibility
    var contentType by remember { mutableStateOf(ContentType.LONG) }
    var aspectRatio by remember { mutableStateOf(VideoAspectRatio.RATIO_16_9) }
    LaunchedEffect(config.shortsEnabled, allowShortUpload, longOnlyStrict) {
        if (longOnlyStrict) {
            studioEntryMode = "UPLOAD"
            contentType = ContentType.LONG
            aspectRatio = VideoAspectRatio.RATIO_16_9
        } else if ((!config.shortsEnabled || !allowShortUpload) && contentType == ContentType.SHORT) {
            contentType = ContentType.LONG
            aspectRatio = VideoAspectRatio.RATIO_16_9
        }
    }
    var mediaUri by remember { mutableStateOf("") }
    var pickedVideoName by remember { mutableStateOf("") }
    var detectedFileSizeMb by remember { mutableDoubleStateOf(0.0) }
    var showUrlInput by remember { mutableStateOf(false) }

    // Unlimited minutes + seconds support for Long Videos & Shorts
    var durationMinutesStr by remember { mutableStateOf("5") }
    var durationSecondsStr by remember { mutableStateOf("0") }
    val totalDurationSeconds = remember(durationMinutesStr, durationSecondsStr) {
        val mins = durationMinutesStr.toLongOrNull() ?: 0L
        val secs = (durationSecondsStr.toLongOrNull() ?: 0L).coerceIn(0L, 59L)
        (mins * 60L + secs).coerceAtLeast(1L)
    }

    // Step 1 Quick Editor
    val maxDur = totalDurationSeconds.toFloat().coerceAtLeast(1f)
    var trimRange by remember(maxDur) { mutableStateOf(0f..maxDur) }
    var filterPreset by remember { mutableStateOf(VideoFilterPreset.ORIGINAL) }
    var muteAudio by remember { mutableStateOf(false) }
    var isHd by remember { mutableStateOf(true) }
    var hasSubtitles by remember { mutableStateOf(false) }
    var cameraToolsUsedCsv by remember { mutableStateOf("") }
    val isUploadingToCloud by vm.isUploadingMediaToCloud.collectAsStateWithLifecycle()

    // Step 2 Details, Audience & Checks
    var title by remember { mutableStateOf("") }
    var tagline by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ch.category) }
    var tags by remember { mutableStateOf("") }
    var thumbnailUri by remember { mutableStateOf("") }
    var selectedPlaylistId by remember { mutableStateOf("") }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistTitle by remember { mutableStateOf("") }
    var videoLanguage by remember { mutableStateOf("English") }
    var recordingLocation by remember { mutableStateOf(ch.location.ifBlank { "Dhaka, Bangladesh" }) }
    var hasPaidPromotion by remember { mutableStateOf(studioSettings?.paidPromotionDefault ?: false) }
    var audienceType by remember { mutableStateOf(studioSettings?.defaultAudience ?: AudienceType.GENERAL) }
    var isAiGenerated by remember { mutableStateOf(studioSettings?.aiGeneratedDisclosureDefault ?: false) }
    var commentPolicy by remember { mutableStateOf(studioSettings?.defaultCommentPolicy ?: CommentPolicy.ALLOW_ALL) }
    var allowRemix by remember { mutableStateOf(studioSettings?.clipsEnabled ?: true) }
    var studioDefaultsSynced by remember(ch.id) { mutableStateOf(false) }

    LaunchedEffect(studioSettings?.channelId, studioSettings?.updatedAt) {
        val s = studioSettings ?: return@LaunchedEffect
        if (!studioDefaultsSynced || s.updatedAt > 0L) {
            audienceType = s.defaultAudience
            commentPolicy = s.defaultCommentPolicy
            isAiGenerated = s.aiGeneratedDisclosureDefault
            hasPaidPromotion = s.paidPromotionDefault
            allowRemix = s.clipsEnabled
            hasSubtitles = s.censorAutoCaptionsEnabled
            studioDefaultsSynced = true
        }
    }

    // Step 3 Visibility & Terms
    var publishStatus by remember { mutableStateOf(PublishStatus.PUBLISHED) }
    val allowedStatuses = remember(contentType, simpleConfig) {
        if (contentType == ContentType.LONG) {
            val base = simpleConfig.allowedPublishStatuses().toMutableSet()
            if (PublishStatus.PUBLISHED in base) base.add(PublishStatus.SCHEDULED)
            PublishStatus.entries.filter { it in base }.ifEmpty { listOf(PublishStatus.DRAFT) }
        } else {
            PublishStatus.entries
        }
    }
    LaunchedEffect(allowedStatuses) {
        if (publishStatus !in allowedStatuses) {
            publishStatus = allowedStatuses.first()
        }
    }
    var scheduleHoursAhead by remember { mutableStateOf("6") }
    var isPremiere by remember { mutableStateOf(false) }
    var ownsCopyright by remember { mutableStateOf(false) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            mediaUri = it.toString()
            val info = inspectPickedVideo(context, it)
            pickedVideoName = info.displayName
            detectedFileSizeMb = info.sizeMb
        }
    }
    val thumbPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { thumbnailUri = it.toString() }
    }

    val boxOutlineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
    val thumbOutlineColor = TuboxAmber.copy(alpha = 0.85f)

    Column(modifier = Modifier.fillMaxSize()) {
        // Studio Header + Camera Creation vs Upload Switcher
        Surface(tonalElevation = 2.dp, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    text = if (studioContext) "YOU DVD Studio Create & Upload" else "YOU DVD Create & Upload",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = when {
                        studioContext && longOnlyStrict -> "Long Video Upload Only • ${ch.name}"
                        longOnlyStrict -> "Long Video Upload • ${ch.name}"
                        allowShortUpload -> "CameraX 10-Tools (Video / Short / Live / Post) • ${ch.name}"
                        else -> "CameraX Studio (Long Video / Live / Post) • ${ch.name}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!longOnlyStrict) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = studioEntryMode == "CAMERA",
                            onClick = { studioEntryMode = "CAMERA" },
                            leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("ক্যামেরা স্টুডিও (CameraX)") },
                            modifier = Modifier.testTag("entry_mode_camera")
                        )
                        FilterChip(
                            selected = studioEntryMode == "UPLOAD",
                            onClick = { studioEntryMode = "UPLOAD" },
                            leadingIcon = { Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("ভিডিও আপলোড উইজার্ড") },
                            modifier = Modifier.testTag("entry_mode_upload")
                        )
                    }
                }
                if (studioEntryMode == "UPLOAD" || longOnlyStrict) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("1. Media & Edit", "2. Details", "3. Visibility").forEachIndexed { idx, label ->
                            val active = currentStep == idx
                            val done = idx < currentStep
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { currentStep = idx }
                                    .testTag("upload_step_$idx"),
                                color = when {
                                    active -> TuboxCrimson
                                    done -> TuboxEmerald.copy(alpha = 0.2f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (done) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = TuboxEmerald, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (studioEntryMode == "CAMERA" && !longOnlyStrict) {
            Box(modifier = Modifier.weight(1f)) {
                CameraCreationStudioScreen(
                    vm = vm,
                    config = config,
                    allowShortCreation = allowShortUpload,
                    onVideoOrShortCaptured = { captured ->
                        val resolvedType = if (allowShortUpload) captured.contentType else ContentType.LONG
                        mediaUri = captured.mediaUri
                        pickedVideoName = "CameraX Recording (${captured.durationSeconds}s)"
                        contentType = resolvedType
                        aspectRatio = if (resolvedType == ContentType.SHORT) VideoAspectRatio.RATIO_9_16 else VideoAspectRatio.RATIO_16_9
                        durationMinutesStr = (captured.durationSeconds / 60L).toString()
                        durationSecondsStr = (captured.durationSeconds % 60L).toString()
                        filterPreset = captured.filterPreset
                        commentPolicy = captured.commentPolicy
                        cameraToolsUsedCsv = captured.toolsUsedCsv
                        studioEntryMode = "UPLOAD"
                        currentStep = 1
                    },
                    onLiveStarted = onUploaded,
                    onPostPublished = onUploaded
                )
            }
            return
        }

        AnimatedContent(
            targetState = currentStep,
            modifier = Modifier.weight(1f),
            label = "upload_wizard_step"
        ) { step ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (step) {
                    0 -> {
                        // Video Type: Short Videos (Home '+' only) & Long Videos (Unlimited)
                        item {
                            Text("Choose Video Type", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ContentType.entries.filter { ct ->
                                    ct != ContentType.SHORT || (!longOnlyStrict && allowShortUpload && config.shortsEnabled)
                                }.forEach { ct ->
                                    FilterChip(
                                        selected = contentType == ct,
                                        onClick = {
                                            contentType = ct
                                            if (ct == ContentType.SHORT) {
                                                thumbnailUri = ""
                                                aspectRatio = VideoAspectRatio.RATIO_9_16
                                                if ((durationMinutesStr.toLongOrNull() ?: 0L) > 3L) {
                                                    durationMinutesStr = "1"
                                                    durationSecondsStr = "0"
                                                }
                                            } else {
                                                aspectRatio = VideoAspectRatio.RATIO_16_9
                                            }
                                        },
                                        label = {
                                            Text(
                                                when (ct) {
                                                    ContentType.SHORT -> strings.shortVideos
                                                    ContentType.LONG -> "${strings.longVideos} (Unlimited)"
                                                }
                                            )
                                        },
                                        modifier = Modifier.testTag("upload_type_${ct.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // 4-Cornered Video Upload Box + Small 4-Cornered Thumbnail Box right beside it
                        item {
                            Text("Upload Video & Thumbnail", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                // Main 4-Cornered Video Upload Box (চারকোনা বক্স)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(136.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .drawBehind {
                                            drawRoundRect(
                                                color = boxOutlineColor,
                                                cornerRadius = CornerRadius(4.dp.toPx()),
                                                style = Stroke(
                                                    width = 2.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                                                )
                                            )
                                        }
                                        .clickable {
                                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                        }
                                        .padding(12.dp)
                                        .testTag("video_upload_square_box"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = if (mediaUri.isBlank()) Icons.Filled.VideoCall else Icons.Filled.CheckCircle,
                                            contentDescription = "Select video file",
                                            tint = if (mediaUri.isBlank()) MaterialTheme.colorScheme.primary else TuboxEmerald,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (mediaUri.isBlank()) "Tap Box to Add Video" else pickedVideoName.ifBlank { "Video Selected" },
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        val sizeExceeded = detectedFileSizeMb > config.maxUploadSizeMb.toDouble()
                                        val sizeInfo = if (detectedFileSizeMb > 0.0) {
                                            "${"%.1f".format(detectedFileSizeMb)} / ${config.maxUploadSizeMb} MB • ${aspectRatio.code}"
                                        } else {
                                            "Max ${config.maxUploadSizeMb} MB • ${aspectRatio.code}"
                                        }
                                        Text(
                                            text = sizeInfo,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (sizeExceeded) TuboxCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                // Small 4-Cornered Thumbnail Box (ONLY for Long Videos when Thumbnail enabled; Shorts disallow thumbnails)
                                if (contentType == ContentType.LONG && simpleConfig.effectiveThumbnailEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .size(136.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .drawBehind {
                                                drawRoundRect(
                                                    color = thumbOutlineColor,
                                                    cornerRadius = CornerRadius(4.dp.toPx()),
                                                    style = Stroke(
                                                        width = 2.dp.toPx(),
                                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                                    )
                                                )
                                            }
                                            .clickable {
                                                thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            }
                                            .testTag("thumbnail_upload_square_box"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (thumbnailUri.isNotBlank()) {
                                            AsyncImage(
                                                model = thumbnailUri,
                                                contentDescription = "Selected video thumbnail",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                            Surface(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth(),
                                                color = Color.Black.copy(alpha = 0.65f)
                                            ) {
                                                Text(
                                                    text = "Change Thumb",
                                                    modifier = Modifier.padding(vertical = 4.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        } else {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.padding(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                                    contentDescription = "Add Thumbnail",
                                                    tint = TuboxAmber,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = "Thumbnail",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    text = "Tap Box",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { showUrlInput = !showUrlInput },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                ) {
                                    Text(if (showUrlInput) "Hide Stream URL Field" else "Or Paste Video URL")
                                }
                                if (contentType == ContentType.SHORT) {
                                    Text(
                                        "Shorts: No thumbnail option",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (showUrlInput || mediaUri.startsWith("http")) {
                            item {
                                OutlinedTextField(
                                    value = mediaUri,
                                    onValueChange = { mediaUri = it },
                                    label = { Text("Video Stream URL or Content URI *") },
                                    modifier = Modifier.fillMaxWidth().testTag("upload_media_uri_input"),
                                    singleLine = true
                                )
                            }
                        }

                        // Video Size / Aspect Ratio Selector
                        item {
                            Text("Video Size / Aspect Ratio", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(VideoAspectRatio.entries) { ratio ->
                                    FilterChip(
                                        selected = aspectRatio == ratio,
                                        onClick = { aspectRatio = ratio },
                                        label = { Text(ratio.label) },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = if (ratio.ratioFloat >= 1f) 16.dp else 10.dp, height = if (ratio.ratioFloat <= 1f) 16.dp else 10.dp)
                                                    .border(1.5.dp, LocalContentColor.current, RoundedCornerShape(2.dp))
                                            )
                                        },
                                        modifier = Modifier.testTag("aspect_ratio_${ratio.code}")
                                    )
                                }
                            }
                        }

                        // Live Preview framed in chosen Aspect Ratio
                        if (mediaUri.isNotBlank()) {
                            item {
                                Text("Preview (${aspectRatio.code} • ${formatDuration(totalDurationSeconds)})", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.Black),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val previewMod = when (aspectRatio) {
                                        VideoAspectRatio.RATIO_9_16 -> Modifier.height(260.dp).aspectRatio(9f / 16f)
                                        VideoAspectRatio.RATIO_16_9 -> Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                    }
                                    TuboxMedia3Player(
                                        mediaUri = mediaUri,
                                        modifier = previewMod,
                                        autoPlay = false,
                                        trimStartSeconds = trimRange.start.toLong(),
                                        trimEndSeconds = trimRange.endInclusive.toLong(),
                                        muteAudio = muteAudio,
                                        filterPreset = filterPreset
                                    )
                                }
                            }
                        }

                        // Unlimited Minutes & Seconds Duration Input
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        if (contentType == ContentType.LONG) "Video Duration (Unlimited Minutes Allowed)" else "Short Video Duration",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = durationMinutesStr,
                                            onValueChange = { durationMinutesStr = it.filter { c -> c.isDigit() } },
                                            label = { Text("Minutes") },
                                            modifier = Modifier.weight(1f).testTag("upload_duration_minutes_input"),
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = durationSecondsStr,
                                            onValueChange = {
                                                val digits = it.filter { c -> c.isDigit() }
                                                val v = digits.toIntOrNull() ?: 0
                                                durationSecondsStr = if (digits.isEmpty()) "" else v.coerceAtMost(59).toString()
                                            },
                                            label = { Text("Seconds (0-59)") },
                                            modifier = Modifier.weight(1f).testTag("upload_duration_seconds_input"),
                                            singleLine = true
                                        )
                                    }
                                    Text(
                                        "Total Length: ${formatDuration(totalDurationSeconds)} (${totalDurationSeconds / 60} min ${totalDurationSeconds % 60} sec)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TuboxEmerald
                                    )
                                }
                            }
                        }

                        // Quick Video Editor
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Filled.ContentCut, contentDescription = null, tint = TuboxAmber)
                                        Text("Quick Video Editor", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        "Trim: ${formatDuration(trimRange.start.toLong())} — ${formatDuration(trimRange.endInclusive.toLong())}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    RangeSlider(
                                        value = trimRange,
                                        onValueChange = { trimRange = it },
                                        valueRange = 0f..maxDur,
                                        modifier = Modifier.testTag("upload_trim_slider")
                                    )
                                    Text("Color Filter Preset", style = MaterialTheme.typography.labelLarge)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(VideoFilterPreset.entries) { preset ->
                                            FilterChip(
                                                selected = filterPreset == preset,
                                                onClick = { filterPreset = preset },
                                                label = { Text(preset.displayName) }
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Mute Original Audio", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = muteAudio, onCheckedChange = { muteAudio = it })
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("HD Video Quality (1080p)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = isHd, onCheckedChange = { isHd = it }, modifier = Modifier.testTag("upload_hd_switch"))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Subtitles / CC Included", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                        Switch(checked = hasSubtitles, onCheckedChange = { hasSubtitles = it }, modifier = Modifier.testTag("upload_subtitles_switch"))
                                    }
                                    if (mediaUri.isNotBlank() && config.cloudSyncEnabled) {
                                        OutlinedButton(
                                            onClick = {
                                                vm.uploadMediaToCloud(mediaUri, folder = if (contentType == ContentType.SHORT) "shorts" else "videos") { out ->
                                                    if (out.success && out.downloadUrl.isNotBlank()) {
                                                        mediaUri = out.downloadUrl
                                                    }
                                                }
                                            },
                                            enabled = !isUploadingToCloud,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("upload_to_cloud_storage_btn")
                                        ) {
                                            Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text(if (isUploadingToCloud) "Firebase Storage-এ আপলোড হচ্ছে..." else "Firebase Storage-এ ক্লাউড আপলোড (ঐচ্ছিক)")
                                        }
                                    }
                                    if (cameraToolsUsedCsv.isNotBlank()) {
                                        Text(
                                            "Camera Tools: $cameraToolsUsedCsv",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TuboxEmerald
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { if (it.length <= 100) title = it },
                                label = { Text("Title (required) *") },
                                supportingText = { Text("${title.length}/100") },
                                modifier = Modifier.fillMaxWidth().testTag("upload_title_input"),
                                singleLine = true
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = tagline,
                                onValueChange = { tagline = it },
                                label = { Text("Tagline (short headline)") },
                                modifier = Modifier.fillMaxWidth().testTag("upload_tagline_input"),
                                singleLine = true
                            )
                        }
                        if (contentType == ContentType.SHORT || simpleConfig.effectiveDescriptionEnabled) {
                            item {
                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { if (it.length <= 5000) description = it },
                                    label = { Text("Description Box (tell viewers about your video)") },
                                    supportingText = { Text("${description.length}/5000") },
                                    modifier = Modifier.fillMaxWidth().testTag("upload_description_input"),
                                    minLines = 3
                                )
                            }
                        }

                        // Playlists + Category + Language + Location + Tags
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Add to Playlist", style = MaterialTheme.typography.titleMedium)
                                        TextButton(onClick = { showNewPlaylistDialog = true }) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text("New Playlist")
                                        }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            FilterChip(
                                                selected = selectedPlaylistId.isBlank(),
                                                onClick = { selectedPlaylistId = "" },
                                                label = { Text("None") }
                                            )
                                        }
                                        items(playlists) { pl ->
                                            FilterChip(
                                                selected = selectedPlaylistId == pl.id,
                                                onClick = { selectedPlaylistId = pl.id },
                                                label = { Text(pl.title) }
                                            )
                                        }
                                    }
                                    if (contentType == ContentType.SHORT || simpleConfig.effectiveCategoryEnabled) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(uploadCategories) { catOption ->
                                                FilterChip(
                                                    selected = category.equals(catOption, ignoreCase = true),
                                                    onClick = { category = catOption },
                                                    label = { Text(catOption) }
                                                )
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (contentType == ContentType.SHORT || simpleConfig.effectiveCategoryEnabled) {
                                            OutlinedTextField(
                                                value = category,
                                                onValueChange = { category = it },
                                                label = { Text("Category") },
                                                modifier = Modifier.weight(1f),
                                                singleLine = true
                                            )
                                        }
                                        OutlinedTextField(
                                            value = videoLanguage,
                                            onValueChange = { videoLanguage = it },
                                            label = { Text("Video Language") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true
                                        )
                                    }
                                    OutlinedTextField(
                                        value = recordingLocation,
                                        onValueChange = { recordingLocation = it },
                                        label = { Text("Video Location (e.g., Dhaka, Bangladesh)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = tags,
                                        onValueChange = { tags = it },
                                        label = { Text("Tags (comma separated for search)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                }
                            }
                        }

                        // Audience, AI Disclosure, Paid Promotion & Comments Policy
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Audience Guidance *", style = MaterialTheme.typography.titleMedium)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(AudienceType.entries) { aud ->
                                            FilterChip(
                                                selected = audienceType == aud,
                                                onClick = { audienceType = aud },
                                                label = { Text(aud.displayName) },
                                                modifier = Modifier.testTag("audience_${aud.name.lowercase()}")
                                            )
                                        }
                                    }

                                    Text("Altered / AI-Generated Content? *", style = MaterialTheme.typography.titleMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = isAiGenerated,
                                            onClick = { isAiGenerated = true },
                                            label = { Text("Yes (AI-Generated)") },
                                            modifier = Modifier.testTag("ai_generated_yes")
                                        )
                                        FilterChip(
                                            selected = !isAiGenerated,
                                            onClick = { isAiGenerated = false },
                                            label = { Text("No (Original)") },
                                            modifier = Modifier.testTag("ai_generated_no")
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Paid Promotion Disclosure", style = MaterialTheme.typography.titleSmall)
                                            Text("My video includes a brand sponsorship or product placement", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(checked = hasPaidPromotion, onCheckedChange = { hasPaidPromotion = it })
                                    }

                                    if (config.shortsEnabled) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("Allow Shorts Remixing & Clips", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                            Switch(checked = allowRemix, onCheckedChange = { allowRemix = it })
                                        }
                                    }

                                    if (config.commentsEnabled) {
                                        Text("Comments & Ratings Policy", style = MaterialTheme.typography.titleSmall)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(CommentPolicy.entries) { cp ->
                                                FilterChip(
                                                    selected = commentPolicy == cp,
                                                    onClick = { commentPolicy = cp },
                                                    label = { Text(cp.displayName) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Pre-Checks Summary Card
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = TuboxEmerald.copy(alpha = 0.14f))) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = TuboxEmerald)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("Studio Pre-Checks Complete", style = MaterialTheme.typography.titleSmall, color = TuboxEmerald)
                                        Text(
                                            "Format: ${contentType.name} • Size: ${aspectRatio.code} • Length: ${formatDuration(totalDurationSeconds)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        item {
                            Text("Choose When & Who Sees Your Video", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Save or publish just like YouTube: Public, Unlisted, Scheduled Premiere, or Private Draft.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(allowedStatuses) { ps ->
                            val selected = publishStatus == ps
                            OutlinedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { publishStatus = ps }
                                    .testTag("publish_mode_${ps.name.lowercase()}"),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = selected, onClick = { publishStatus = ps })
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ps.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text(ps.youtubeDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        if (publishStatus == PublishStatus.SCHEDULED) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = scheduleHoursAhead,
                                            onValueChange = { scheduleHoursAhead = it.filter { c -> c.isDigit() } },
                                            label = { Text("Publish Hours From Now") },
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("Set as Instant Premiere", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                            Switch(checked = isPremiere, onCheckedChange = { isPremiere = it })
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = ownsCopyright,
                                    onCheckedChange = { ownsCopyright = it },
                                    modifier = Modifier.testTag("upload_copyright_checkbox")
                                )
                                Text(
                                    "I confirm I own or hold legal distribution rights to this content and comply with YOU DVD guidelines.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Wizard Navigation Bar
        Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentStep > 0) {
                    OutlinedButton(onClick = { currentStep -= 1 }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Back")
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }

                if (currentStep < 2) {
                    Button(
                        onClick = { currentStep += 1 },
                        enabled = detectedFileSizeMb <= config.maxUploadSizeMb.toDouble(),
                        modifier = Modifier.testTag("upload_next_step_btn")
                    ) {
                        Text(
                            if (detectedFileSizeMb > config.maxUploadSizeMb.toDouble()) {
                                "Over ${config.maxUploadSizeMb} MB"
                            } else {
                                "Next"
                            }
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                } else {
                    Button(
                        onClick = {
                            val hrs = scheduleHoursAhead.toLongOrNull() ?: 6L
                            val scheduledTs = if (publishStatus == PublishStatus.SCHEDULED) {
                                System.currentTimeMillis() + hrs * 3_600_000L
                            } else null
                            val finalType = if (!longOnlyStrict && allowShortUpload) contentType else ContentType.LONG
                            vm.uploadVideo(
                                title = title,
                                tagline = tagline,
                                description = description,
                                contentType = finalType,
                                category = category,
                                tags = tags,
                                mediaUri = mediaUri,
                                thumbnailUri = if (finalType == ContentType.SHORT) "" else thumbnailUri,
                                aspectRatio = aspectRatio.code,
                                fileSizeMb = detectedFileSizeMb,
                                durationSeconds = totalDurationSeconds,
                                trimStartSeconds = trimRange.start.toLong(),
                                trimEndSeconds = trimRange.endInclusive.toLong(),
                                filterPreset = filterPreset,
                                muteAudio = muteAudio,
                                audienceType = audienceType,
                                isAiGenerated = isAiGenerated,
                                publishStatus = publishStatus,
                                scheduledPublishAt = scheduledTs,
                                playlistId = selectedPlaylistId,
                                videoLanguage = videoLanguage,
                                recordingLocation = recordingLocation,
                                hasPaidPromotion = hasPaidPromotion,
                                commentPolicy = commentPolicy,
                                allowRemix = allowRemix,
                                isPremiere = isPremiere,
                                ownsCopyright = ownsCopyright,
                                isHd = isHd,
                                hasSubtitles = hasSubtitles,
                                cameraToolsUsedCsv = cameraToolsUsedCsv,
                                onUploaded = onUploaded
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("submit_upload_btn")
                    ) {
                        Text(
                            when (publishStatus) {
                                PublishStatus.PUBLISHED -> "Publish"
                                PublishStatus.UNLISTED -> "Save Unlisted"
                                PublishStatus.SCHEDULED -> "Schedule"
                                PublishStatus.DRAFT -> "Save Draft"
                            }
                        )
                    }
                }
            }
        }
    }

    if (showNewPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            title = { Text("Create New Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistTitle,
                    onValueChange = { newPlaylistTitle = it },
                    label = { Text("Playlist Title") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.createPlaylist(newPlaylistTitle) { pl ->
                        selectedPlaylistId = pl.id
                        newPlaylistTitle = ""
                        showNewPlaylistDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }
}
