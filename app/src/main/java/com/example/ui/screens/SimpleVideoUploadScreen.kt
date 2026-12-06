package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.model.PublishStatus
import com.example.model.SimpleVideoInspectionResult
import com.example.model.inspectSimpleVideoUri
import com.example.model.validateSimpleVideoSpecs
import com.example.ui.components.EmptyStateView
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.components.formatDuration
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel

/**
 * Clean, user-friendly Simple Video Upload screen connected to Owner Box Simple Video settings.
 */
@Composable
fun SimpleVideoUploadScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onUploaded: () -> Unit,
    onCreateChannel: () -> Unit
) {
    val context = LocalContext.current
    val channel by vm.myChannel.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI
    val config by vm.simpleVideoConfig.collectAsStateWithLifecycle()
    val activeCategories by vm.activeVideoCategories.collectAsStateWithLifecycle()
    val uploadProgress by vm.simpleUploadProgress.collectAsStateWithLifecycle()

    if (!config.effectiveUploadEnabled) {
        EmptyStateView(
            icon = Icons.Filled.Block,
            title = if (isBn) "সাধারণ ভিডিও আপলোড বন্ধ আছে" else "Simple Video Upload Disabled",
            subtitle = if (isBn) "অ্যাপ মালিক বর্তমানে Simple Video আপলোড ফিচারটি বন্ধ রেখেছেন।"
            else "Simple Video uploads are currently turned off by the App Owner.",
            actionLabel = if (isBn) "চ্যানেল দেখুন" else "View Channel",
            onAction = onUploaded
        )
        return
    }

    if (channel == null || !channel!!.isApproved) {
        EmptyStateView(
            icon = Icons.Filled.Lock,
            title = if (isBn) "অনুমোদিত চ্যানেল প্রয়োজন" else "Approved Channel Required",
            subtitle = if (isBn) "ভিডিও আপলোড করতে আগে একটি চ্যানেল তৈরি করুন।"
            else "Create a Creator or Business channel before uploading videos.",
            actionLabel = strings.createChannel,
            onAction = onCreateChannel
        )
        return
    }

    val ch = channel!!
    val categoryNames = remember(activeCategories, ch.category) {
        activeCategories.map { it.name }.ifEmpty { listOf(ch.category.ifBlank { "Entertainment" }) }
    }
    val allowedVisibilities = remember(
        config.visibilityPublicEnabled,
        config.visibilityPrivateEnabled,
        config.visibilityUnlistedEnabled
    ) {
        config.allowedPublishStatuses()
    }

    var mediaUri by remember { mutableStateOf("") }
    var inspection by remember { mutableStateOf<SimpleVideoInspectionResult?>(null) }
    var showDirectLinkField by remember { mutableStateOf(false) }
    var directUrlDraft by remember { mutableStateOf("") }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var thumbnailUri by remember { mutableStateOf("") }
    var selectedCategory by remember(categoryNames) {
        mutableStateOf(
            categoryNames.firstOrNull { it.equals(ch.category, ignoreCase = true) } ?: categoryNames.first()
        )
    }
    var selectedVisibility by remember(allowedVisibilities) {
        mutableStateOf(allowedVisibilities.firstOrNull() ?: PublishStatus.PUBLISHED)
    }
    var ownsCopyright by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.resetSimpleUploadProgress()
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            mediaUri = it.toString()
            inspection = inspectSimpleVideoUri(context, it, config)
            vm.resetSimpleUploadProgress()
        }
    }
    val thumbPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { thumbnailUri = it.toString() }
    }

    val isVideoValid = mediaUri.isNotBlank() && (inspection?.isValid ?: true)
    val canPublish = !uploadProgress.isUploading &&
        isVideoValid &&
        title.isNotBlank() &&
        ownsCopyright &&
        allowedVisibilities.isNotEmpty()

    fun triggerPublish(attemptCloud: Boolean) {
        val info = inspection ?: SimpleVideoInspectionResult(
            displayName = title,
            format = "mp4",
            sizeMb = 1.0,
            durationSeconds = 60L,
            resolutionLabel = "1080p"
        )
        vm.publishSimpleVideo(
            title = title,
            description = if (config.effectiveDescriptionEnabled) description else "",
            category = if (config.effectiveCategoryEnabled) selectedCategory else "Entertainment",
            mediaUri = mediaUri,
            thumbnailUri = if (config.effectiveThumbnailEnabled) thumbnailUri else "",
            publishStatus = selectedVisibility,
            format = info.format,
            sizeMb = info.sizeMb,
            durationSeconds = info.durationSeconds,
            resolutionLabel = info.resolutionLabel,
            ownsCopyright = ownsCopyright,
            attemptCloudUpload = attemptCloud,
            onPublished = { onUploaded() }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("simple_video_upload_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Notice
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.VideoCall,
                        contentDescription = null,
                        tint = TuboxCrimson,
                        modifier = Modifier.size(30.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "সাধারণ ভিডিও আপলোড (Simple Video)" else "Simple Video Upload",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (config.ownerApprovalRequired) {
                                if (isBn) "Owner অনুমোদন চালু: আপলোডের পর অনুমোদন সাপেক্ষে প্রকাশিত হবে।"
                                else "Owner Approval Required before appearing publicly."
                            } else {
                                if (isBn) "পাবলিশ করলে সাথে সাথে হোম পেজে দেখা যাবে।"
                                else "Published public videos appear on Home Feed immediately."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 1. Select Video
        item {
            OutlinedCard(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isBn) "১. ভিডিও নির্বাচন করুন (Select Video)" else "1. Select Video",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("simple_upload_select_video_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White)
                        ) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "গ্যালারি থেকে ভিডিও" else "Pick Video")
                        }
                        OutlinedButton(
                            onClick = { showDirectLinkField = !showDirectLinkField },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = "Video URL", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (showDirectLinkField) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = directUrlDraft,
                                onValueChange = { directUrlDraft = it },
                                label = { Text("Direct Video URL (MP4)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val clean = directUrlDraft.trim()
                                    if (clean.isNotBlank()) {
                                        mediaUri = clean
                                        val fmt = clean.substringAfterLast('.', "mp4").substringBefore('?').lowercase()
                                        val errs = validateSimpleVideoSpecs(
                                            format = fmt,
                                            sizeMb = 12.0,
                                            durationSeconds = 120L,
                                            widthPx = 1920,
                                            heightPx = 1080,
                                            config = config
                                        )
                                        inspection = SimpleVideoInspectionResult(
                                            displayName = clean.substringAfterLast('/'),
                                            format = fmt,
                                            sizeMb = 12.0,
                                            durationSeconds = 120L,
                                            widthPx = 1920,
                                            heightPx = 1080,
                                            resolutionLabel = "1080p",
                                            validationErrors = errs,
                                            isValid = errs.isEmpty()
                                        )
                                    }
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(if (isBn) "সেট" else "Apply")
                            }
                        }
                    }

                    inspection?.let { info ->
                        Surface(
                            color = if (info.isValid) TuboxEmerald.copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (info.isValid) TuboxEmerald else MaterialTheme.colorScheme.error
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (info.isValid) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                        contentDescription = null,
                                        tint = if (info.isValid) TuboxEmerald else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = info.displayName.ifBlank { "Selected Video" },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Format: ${info.format.uppercase()} • Size: ${"%.1f".format(info.sizeMb)} MB • Duration: ${formatDuration(info.durationSeconds)} • Resolution: ${info.resolutionLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                info.validationErrors.forEach { err ->
                                    Text(
                                        text = "• $err",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Video Preview
        if (mediaUri.isNotBlank() && config.effectivePlayerEnabled) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Black)
                ) {
                    Column {
                        Text(
                            text = if (isBn) "২. ভিডিও প্রিভিউ (Video Preview)" else "2. Video Preview",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                        TuboxMedia3Player(
                            mediaUri = mediaUri,
                            autoPlay = false,
                            enableScrubbingControls = config.playerProgressBarEnabled,
                            showPlayPauseControl = config.playerPlayPauseEnabled,
                            showFullScreenControl = false,
                            showVolumeControl = config.playerVolumeEnabled,
                            showProgressBarControl = config.playerProgressBarEnabled,
                            showPlaybackSpeedControl = config.playerPlaybackSpeedEnabled,
                            showCaptionControl = config.playerCaptionEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        )
                    }
                }
            }
        }

        // 3. Video Title & Description
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isBn) "৩. শিরোনাম ও বিবরণ" else "3. Video Title & Description",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isBn) "ভিডিও শিরোনাম (Video Title) *" else "Video Title *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("simple_upload_title_input")
                    )
                    if (config.effectiveDescriptionEnabled) {
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text(if (isBn) "ভিডিও বিবরণ (Video Description)" else "Video Description") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("simple_upload_desc_input")
                        )
                    }
                }
            }
        }

        // 4. Video Thumbnail (if enabled by Owner)
        if (config.effectiveThumbnailEnabled) {
            item {
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, TuboxAmber.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBn) "৪. ভিডিও থাম্বনেইল (Video Thumbnail)" else "4. Video Thumbnail",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                onClick = {
                                    thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("simple_upload_thumb_btn")
                            ) {
                                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (thumbnailUri.isBlank()) (if (isBn) "থাম্বনেইল বাছুন" else "Pick Thumbnail") else (if (isBn) "পরিবর্তন" else "Change"))
                            }
                        }
                        if (thumbnailUri.isNotBlank()) {
                            AsyncImage(
                                model = Uri.parse(thumbnailUri),
                                contentDescription = "Selected Video Thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }
            }
        }

        // 5. Video Category (if enabled by Owner)
        if (config.effectiveCategoryEnabled) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isBn) "৫. ভিডিও ক্যাটাগরি (Video Category)" else "5. Video Category",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(categoryNames) { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat) },
                                    modifier = Modifier.testTag("simple_upload_cat_${cat.lowercase().replace(" ", "_")}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Video Visibility Control
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isBn) "৬. ভিডিও ভিজিবিলিটি (Video Visibility)" else "6. Video Visibility",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (allowedVisibilities.isEmpty()) {
                        Text(
                            text = if (isBn) "Owner সকল ভিজিবিলিটি অপশন বন্ধ রেখেছেন।" else "All visibility modes disabled by Owner.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(allowedVisibilities) { status ->
                                val label = when (status) {
                                    PublishStatus.PUBLISHED -> "Public"
                                    PublishStatus.DRAFT -> "Private"
                                    PublishStatus.UNLISTED -> "Unlisted"
                                    PublishStatus.SCHEDULED -> "Scheduled"
                                }
                                FilterChip(
                                    selected = selectedVisibility == status,
                                    onClick = { selectedVisibility = status },
                                    label = { Text(label) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (status) {
                                                PublishStatus.PUBLISHED -> Icons.Filled.Public
                                                PublishStatus.DRAFT -> Icons.Filled.Lock
                                                else -> Icons.Filled.Link
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("simple_upload_vis_${status.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Copyright Confirmation & Upload Progress + Publish Button
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { ownsCopyright = !ownsCopyright }
                    ) {
                        Checkbox(
                            checked = ownsCopyright,
                            onCheckedChange = { ownsCopyright = it },
                            modifier = Modifier.testTag("simple_upload_copyright_checkbox")
                        )
                        Text(
                            text = if (isBn) "আমি নিশ্চিত করছি যে এই ভিডিওর স্বত্ব/লাইসেন্স আমার আছে।"
                            else "I confirm I own the rights or distribution license for this video.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (uploadProgress.isUploading || uploadProgress.progressPercent > 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isBn) "আপলোড হচ্ছে..." else "Upload Progress",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${uploadProgress.progressPercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TuboxEmerald,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (uploadProgress.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .testTag("simple_upload_progress_bar")
                            )
                        }
                    }

                    if (uploadProgress.errorMessage.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = uploadProgress.errorMessage,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (uploadProgress.canRetry) {
                                        OutlinedButton(
                                            onClick = { triggerPublish(attemptCloud = true) },
                                            modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isBn) "পুনরায় চেষ্টা" else "Retry")
                                        }
                                    }
                                    if (uploadProgress.canPublishLocalFallback) {
                                        Button(
                                            onClick = { triggerPublish(attemptCloud = false) },
                                            colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald, contentColor = Color.White),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 44.dp)
                                                .testTag("simple_upload_local_fallback_btn")
                                        ) {
                                            Text(if (isBn) "লোকাল ফিডে প্রকাশ" else "Publish Locally")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { triggerPublish(attemptCloud = true) },
                        enabled = canPublish,
                        colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("simple_upload_publish_btn")
                    ) {
                        Icon(Icons.Filled.Publish, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (uploadProgress.isUploading) {
                                if (isBn) "আপলোড হচ্ছে (${uploadProgress.progressPercent}%)" else "Uploading (${uploadProgress.progressPercent}%)"
                            } else {
                                if (isBn) "ভিডিও পাবলিশ করুন (Publish)" else "Publish Video"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
