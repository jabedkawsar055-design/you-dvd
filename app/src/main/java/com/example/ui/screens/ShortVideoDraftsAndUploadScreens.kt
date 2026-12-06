package com.example.ui.screens

import android.graphics.Bitmap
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.ShortDraftEntity
import com.example.localization.ShortCreatorUiStrings
import com.example.media.ShortVideoExportEngine
import com.example.model.*
import com.example.ui.theme.BrandDeepBlack
import com.example.ui.theme.BrandElectricBlue
import com.example.ui.theme.BrandNeonCyan
import com.example.ui.theme.BrandNeonMagenta
import com.example.ui.theme.BrandSilverMuted
import com.example.ui.theme.BrandSilverWhite
import com.example.ui.theme.BrandVibrantPurple
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortDraftsModalSheet(
    drafts: List<ShortDraftEntity>,
    strings: ShortCreatorUiStrings,
    onDismiss: () -> Unit,
    onReopenDraft: (ShortDraftEntity) -> Unit,
    onSwapDraftVideo: (ShortDraftEntity) -> Unit,
    onDeleteDraft: (ShortDraftEntity) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141126),
        contentColor = BrandSilverWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = strings.draftsTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (drafts.isEmpty()) {
                Text(
                    text = strings.noDraftsMessage,
                    color = BrandSilverMuted,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(drafts, key = { it.id }) { draft ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF1C1834),
                            border = BorderStroke(1.dp, BrandVibrantPurple.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("short_draft_item_${draft.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (draft.coverImageUri.isNotBlank()) {
                                        AsyncImage(
                                            model = draft.coverImageUri,
                                            contentDescription = draft.title,
                                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(BrandVibrantPurple.copy(alpha = 0.35f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Movie, contentDescription = null, tint = BrandNeonCyan)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = draft.title.ifBlank { "Untitled Short Draft" },
                                            color = BrandSilverWhite,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${draft.durationSeconds}s • ${draft.category}",
                                            color = BrandSilverMuted,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onReopenDraft(draft) },
                                        colors = ButtonDefaults.buttonColors(containerColor = BrandVibrantPurple),
                                        modifier = Modifier.weight(1f).testTag("short_draft_reopen_${draft.id}")
                                    ) {
                                        Text(strings.reopenDraftBtn, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { onSwapDraftVideo(draft) },
                                        border = BorderStroke(1.dp, BrandNeonCyan),
                                        modifier = Modifier.weight(1f).testTag("short_draft_swap_${draft.id}")
                                    ) {
                                        Text(strings.swapVideoBtn, color = BrandSilverWhite, fontSize = 12.sp)
                                    }
                                    IconButton(
                                        onClick = { onDeleteDraft(draft) },
                                        modifier = Modifier.size(48.dp).testTag("short_draft_delete_${draft.id}")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = strings.deleteDraftBtn, tint = BrandNeonMagenta)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
fun ShortUploadDetailsView(
    vm: TuboxViewModel,
    strings: ShortCreatorUiStrings,
    isBn: Boolean,
    project: ShortEditProjectState,
    exportedMediaUri: String,
    draftId: String,
    title: String,
    onTitleChange: (String) -> Unit,
    description: String,
    onDescriptionChange: (String) -> Unit,
    hashtags: String,
    onHashtagsChange: (String) -> Unit,
    category: String,
    onCategoryChange: (String) -> Unit,
    coverImageUri: String,
    onCoverImageUriChange: (String) -> Unit,
    audienceType: AudienceType,
    onAudienceTypeChange: (AudienceType) -> Unit,
    publishStatus: PublishStatus,
    onPublishStatusChange: (PublishStatus) -> Unit,
    commentPolicy: CommentPolicy,
    onCommentPolicyChange: (CommentPolicy) -> Unit,
    onBackToPreview: () -> Unit,
    onSaveDraft: () -> Unit,
    onOpenSignIn: () -> Unit,
    onCreateChannel: () -> Unit,
    onPublished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val uploadProgress by vm.shortUploadProgress.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val shortsConfig by vm.shortsSystemConfig.collectAsStateWithLifecycle()

    var ownsCopyright by remember { mutableStateOf(false) }
    var extractedFrames by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onCoverImageUriChange(it.toString()) }
    }

    val durationSec = remember(project) {
        (ShortVideoExportEngine.computeEffectiveDurationMs(project.clips, project.cutRange, project.globalSpeed) / 1000L)
            .coerceAtLeast(1L)
    }

    val toolsSummary = remember(project) {
        buildList {
            add("Aspect:${project.cropAspect.code}")
            if (project.globalSpeed != 1f) add("Speed:${project.globalSpeed}x")
            if (project.colorFilter != ShortColorFilter.ORIGINAL) add("Filter:${project.colorFilter.name}")
            if (project.backgroundMode != ShortBackgroundMode.OFF) add("BG:${project.backgroundMode.name}")
            if (project.noiseReductionEnabled) add("NoiseReduced")
            if (project.voiceoverUri.isNotBlank()) add("Voiceover")
        }.joinToString(",")
    }

    fun triggerUpload(attemptCloud: Boolean) {
        validationError = null
        if (!shortsConfig.effectiveUploadEnabled) {
            validationError = if (isBn) "শর্টস আপলোড বর্তমানে মালিক দ্বারা বন্ধ রাখা হয়েছে।" else "Shorts Upload is currently disabled by the Owner."
            return
        }
        if (durationSec > shortsConfig.uploadMaxDurationSec.toLong()) {
            validationError = if (isBn) {
                "ভিডিওর সময় (${durationSec}s) সর্বোচ্চ অনুমোদিত সীমা (${shortsConfig.uploadMaxDurationSec}s) ছাড়িয়েছে।"
            } else {
                "Short duration (${durationSec}s) exceeds Owner limit (${shortsConfig.uploadMaxDurationSec}s)."
            }
            return
        }
        if (currentUser == null) {
            validationError = strings.signInRequiredMsg
            return
        }
        if (myChannel == null) {
            validationError = strings.channelRequiredMsg
            return
        }
        if (title.isBlank()) {
            validationError = strings.titleRequiredMsg
            return
        }
        if (!ownsCopyright) {
            validationError = strings.copyrightRequiredMsg
            return
        }
        vm.publishShortVideo(
            title = title,
            description = description,
            hashtags = hashtags,
            category = category,
            mediaUri = exportedMediaUri,
            coverImageUri = if (shortsConfig.uploadAllowCoverImage) coverImageUri else "",
            durationSeconds = durationSec,
            aspectRatio = project.cropAspect.code,
            audienceType = audienceType,
            publishStatus = publishStatus,
            commentPolicy = commentPolicy,
            ownsCopyright = ownsCopyright,
            toolsUsedCsv = toolsSummary,
            draftIdToClear = draftId,
            attemptCloudUpload = attemptCloud || shortsConfig.uploadRequireCloudStorage,
            onPublished = { onPublished() }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandDeepBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBackToPreview,
                modifier = Modifier.size(48.dp).testTag("short_upload_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BrandSilverWhite)
            }
            Text(
                text = strings.uploadDetailsTitle,
                color = BrandSilverWhite,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = onSaveDraft,
                border = BorderStroke(1.dp, BrandVibrantPurple),
                modifier = Modifier.testTag("short_upload_save_draft_btn")
            ) {
                Text(strings.saveDraftBtn, color = BrandSilverWhite, fontSize = 12.sp)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Account / Channel pre-check banner
            if (currentUser == null || myChannel == null) {
                item {
                    Surface(
                        color = BrandVibrantPurple.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, BrandNeonMagenta),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (currentUser == null) strings.signInRequiredMsg else strings.channelRequiredMsg,
                                color = BrandSilverWhite,
                                modifier = Modifier.weight(1f),
                                fontSize = 13.sp
                            )
                            Button(
                                onClick = if (currentUser == null) onOpenSignIn else onCreateChannel,
                                colors = ButtonDefaults.buttonColors(containerColor = BrandNeonMagenta)
                            ) {
                                Text(if (currentUser == null) "Sign In" else "Create Channel", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Owner upload rule status banner
            if (!shortsConfig.effectiveUploadEnabled || shortsConfig.uploadRequireOwnerApproval) {
                item {
                    Surface(
                        color = if (!shortsConfig.effectiveUploadEnabled) TuboxCrimson.copy(alpha = 0.22f) else BrandVibrantPurple.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, if (!shortsConfig.effectiveUploadEnabled) TuboxCrimson else BrandNeonCyan),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (!shortsConfig.effectiveUploadEnabled) {
                                if (isBn) "অ্যাপ মালিক বর্তমানে শর্টস আপলোড বন্ধ রেখেছেন।" else "Shorts upload is currently disabled by Owner."
                            } else {
                                if (isBn) "প্রকাশের আগে এই শর্টটি মালিকের অনুমোদনের জন্য পাঠানো হবে।" else "This Short will be submitted for Owner Approval before going live."
                            },
                            color = BrandSilverWhite,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Cover Photo / Frame Picker Section
            if (shortsConfig.uploadAllowCoverImage) {
                item {
                Text(strings.coverPhotoTitle, color = BrandSilverWhite, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 76.dp, height = 112.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1A1630))
                            .border(1.dp, BrandNeonCyan, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (coverImageUri.isNotBlank()) {
                            AsyncImage(
                                model = coverImageUri,
                                contentDescription = strings.coverPhotoTitle,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Filled.Image, contentDescription = null, tint = BrandSilverMuted)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    extractedFrames = ShortVideoExportEngine.extractVideoFrames(context, exportedMediaUri, 5)
                                }
                            },
                            border = BorderStroke(1.dp, BrandNeonCyan),
                            modifier = Modifier.testTag("short_upload_extract_frame_btn")
                        ) {
                            Text(strings.extractFromFrameBtn, color = BrandSilverWhite, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            border = BorderStroke(1.dp, BrandVibrantPurple),
                            modifier = Modifier.testTag("short_upload_pick_cover_btn")
                        ) {
                            Text(strings.pickCoverImageBtn, color = BrandSilverWhite, fontSize = 12.sp)
                        }
                    }
                }
                if (extractedFrames.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(extractedFrames) { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Extracted frame",
                                modifier = Modifier
                                    .size(width = 56.dp, height = 84.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, BrandNeonMagenta, RoundedCornerShape(8.dp))
                                    .clickable {
                                        scope.launch {
                                            val f = ShortVideoExportEngine.saveBitmapToDraftFile(
                                                context, draftId, bmp, "cover_${System.currentTimeMillis()}.png"
                                            )
                                            onCoverImageUriChange(Uri.fromFile(f).toString())
                                        }
                                    },
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
            }

            // Title, Description, Hashtags
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) onTitleChange(it) },
                    label = { Text(strings.titleHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("short_upload_title_input")
                )
            }
            item {
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 2000) onDescriptionChange(it) },
                    label = { Text(strings.descriptionHint) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("short_upload_description_input")
                )
            }
            item {
                OutlinedTextField(
                    value = hashtags,
                    onValueChange = onHashtagsChange,
                    label = { Text(strings.hashtagsHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("short_upload_hashtags_input")
                )
                LazyRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(listOf("#shorts", "#youdvd", "#bangla", "#music", "#tech")) { tag ->
                        FilterChip(
                            selected = hashtags.contains(tag, ignoreCase = true),
                            onClick = {
                                val updated = if (hashtags.contains(tag, ignoreCase = true)) hashtags else "$hashtags $tag".trim()
                                onHashtagsChange(updated)
                            },
                            label = { Text(tag, fontSize = 11.sp) }
                        )
                    }
                }
            }

            // Audience & Privacy
            item {
                Text(strings.privacyLabel, color = BrandSilverWhite, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(PublishStatus.PUBLISHED, PublishStatus.UNLISTED, PublishStatus.DRAFT)) { ps ->
                        FilterChip(
                            selected = publishStatus == ps,
                            onClick = { onPublishStatusChange(ps) },
                            label = { Text(if (ps == PublishStatus.DRAFT) "Private" else ps.displayName, fontSize = 12.sp) },
                            modifier = Modifier.testTag("short_privacy_${ps.name.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AudienceType.entries) { aud ->
                        FilterChip(
                            selected = audienceType == aud,
                            onClick = { onAudienceTypeChange(aud) },
                            label = { Text(aud.displayName, fontSize = 11.sp) }
                        )
                    }
                }
            }

            // Comments Toggle
            if (config.commentsEnabled) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.commentsToggle, color = BrandSilverWhite, modifier = Modifier.weight(1f))
                        Switch(
                            checked = commentPolicy != CommentPolicy.DISABLED,
                            onCheckedChange = { enabled ->
                                onCommentPolicyChange(if (enabled) CommentPolicy.ALLOW_ALL else CommentPolicy.DISABLED)
                            },
                            modifier = Modifier.testTag("short_upload_comments_switch")
                        )
                    }
                }
            }

            // Copyright Confirmation
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = ownsCopyright,
                        onCheckedChange = { ownsCopyright = it },
                        modifier = Modifier.testTag("short_upload_copyright_checkbox")
                    )
                    Text(strings.copyrightConfirm, color = BrandSilverWhite, fontSize = 12.sp)
                }
            }

            if (validationError != null) {
                item {
                    Text(validationError!!, color = TuboxCrimson, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            // Real Upload Progress, Processing, Error & Retry Card
            if (uploadProgress !is ShortUploadProgressState.Idle) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1A1530),
                        border = BorderStroke(1.dp, BrandNeonCyan),
                        modifier = Modifier.fillMaxWidth().testTag("short_upload_progress_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (val st = uploadProgress) {
                                is ShortUploadProgressState.Exporting -> {
                                    Text("${strings.exportingTitle} ${st.percent}%", color = BrandSilverWhite, fontWeight = FontWeight.Bold)
                                    LinearProgressIndicator(progress = { st.percent / 100f }, color = BrandNeonCyan, modifier = Modifier.fillMaxWidth())
                                }
                                is ShortUploadProgressState.Uploading -> {
                                    Text("${strings.uploadingStage} ${st.percent}%", color = BrandNeonCyan, fontWeight = FontWeight.Bold)
                                    LinearProgressIndicator(progress = { st.percent / 100f }, color = BrandNeonMagenta, modifier = Modifier.fillMaxWidth())
                                }
                                is ShortUploadProgressState.Processing -> {
                                    Text("${strings.processingStage} ${st.percent}%", color = BrandVibrantPurple, fontWeight = FontWeight.Bold)
                                    LinearProgressIndicator(progress = { st.percent / 100f }, color = TuboxEmerald, modifier = Modifier.fillMaxWidth())
                                }
                                is ShortUploadProgressState.Published -> {
                                    Text(strings.publishedStage, color = TuboxEmerald, fontWeight = FontWeight.Bold)
                                }
                                is ShortUploadProgressState.Failed -> {
                                    Text(strings.uploadFailedTitle, color = BrandNeonMagenta, fontWeight = FontWeight.Bold)
                                    Text(if (isBn) st.reasonBn else st.reasonEn, color = BrandSilverWhite, fontSize = 12.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (st.canRetry) {
                                            OutlinedButton(
                                                onClick = { triggerUpload(attemptCloud = true) },
                                                border = BorderStroke(1.dp, BrandNeonCyan),
                                                modifier = Modifier.testTag("short_upload_retry_btn")
                                            ) {
                                                Text(strings.retryUploadBtn, color = BrandSilverWhite, fontSize = 12.sp)
                                            }
                                        }
                                        if (st.isCloudSetupIssue && st.localExportedUri.isNotBlank() && !shortsConfig.uploadRequireCloudStorage) {
                                            Button(
                                                onClick = { triggerUpload(attemptCloud = false) },
                                                colors = ButtonDefaults.buttonColors(containerColor = BrandElectricBlue),
                                                modifier = Modifier.testTag("short_upload_local_publish_btn")
                                            ) {
                                                Text(strings.publishLocallyBtn, color = BrandSilverWhite, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                                ShortUploadProgressState.Idle -> Unit
                            }
                        }
                    }
                }
            }
        }

        // Bottom Publish Bar
        val inFlight = uploadProgress is ShortUploadProgressState.Exporting ||
            uploadProgress is ShortUploadProgressState.Uploading ||
            uploadProgress is ShortUploadProgressState.Processing
        Surface(color = Color(0xFF120E22), tonalElevation = 4.dp) {
            Button(
                onClick = { triggerUpload(attemptCloud = true) },
                enabled = !inFlight && shortsConfig.effectiveUploadEnabled,
                colors = ButtonDefaults.buttonColors(containerColor = BrandVibrantPurple),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("short_upload_publish_btn")
            ) {
                Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = BrandSilverWhite)
                Spacer(Modifier.width(8.dp))
                Text(strings.publishShortBtn, color = BrandSilverWhite, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
