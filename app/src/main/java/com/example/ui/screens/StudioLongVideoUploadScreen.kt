package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.SimpleVideoConfigEntity
import com.example.localization.TuboxUiStrings
import com.example.model.*
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatDuration
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.launch

@Composable
fun StudioLongVideoUploadScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onUploaded: () -> Unit,
    onCreateChannel: () -> Unit,
    onBackClick: () -> Unit = onUploaded,
    onHomeClick: () -> Unit = onUploaded
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val channel by vm.myChannel.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val simpleConfig by vm.simpleVideoConfig.collectAsStateWithLifecycle()
    val activeVideoCategories by vm.activeVideoCategories.collectAsStateWithLifecycle()
    val uploadProgress by vm.studioLongUploadProgress.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.resetStudioLongUploadProgress()
    }

    if (channel == null || !channel!!.isApproved) {
        Column(modifier = Modifier.fillMaxSize().background(StudioLavenderSurface)) {
            StudioLongUploadTopHeader(onBackClick = onBackClick, onHomeClick = onHomeClick)
            EmptyStateView(
                icon = Icons.Filled.Lock,
                title = "অনুমোদিত চ্যানেল প্রয়োজন",
                subtitle = "YOU DVD Studio থেকে লং ভিডিও আপলোড করতে আগে একটি চ্যানেল তৈরি করুন।",
                actionLabel = strings.createChannel,
                onAction = onCreateChannel
            )
        }
        return
    }

    if (!config.videoUploadsEnabled || !simpleConfig.effectiveUploadEnabled) {
        Column(modifier = Modifier.fillMaxSize().background(StudioLavenderSurface)) {
            StudioLongUploadTopHeader(onBackClick = onBackClick, onHomeClick = onHomeClick)
            EmptyStateView(
                icon = Icons.Filled.CloudOff,
                title = "লং ভিডিও আপলোড বন্ধ আছে",
                subtitle = "অ্যাপের মালিক বর্তমানে সাধারণ/লং ভিডিও আপলোড সাময়িকভাবে বন্ধ রেখেছেন।",
                actionLabel = "ফিরে যান",
                onAction = onBackClick
            )
        }
        return
    }

    val ch = channel!!
    val uploadCategories = remember(activeVideoCategories, config.enabledCategoriesCsv) {
        val dynamic = activeVideoCategories.map { it.name.trim() }.filter { it.isNotEmpty() }
        if (dynamic.isNotEmpty()) {
            dynamic
        } else {
            config.enabledCategoriesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                .ifEmpty { listOf("Entertainment", "Education", "Music", "Tech", "News") }
        }
    }
    val availableLanguages = remember {
        listOf("বাংলা", "English", "हिन्दी", "اردو", "العربية", "Español", "Français")
    }
    val allowedVisibilities = remember(
        simpleConfig.visibilityPublicEnabled,
        simpleConfig.visibilityPrivateEnabled,
        simpleConfig.visibilityUnlistedEnabled
    ) {
        simpleConfig.allowedPublishStatuses().ifEmpty { listOf(PublishStatus.PUBLISHED) }
    }

    var currentStep by remember { mutableIntStateOf(0) } // 0=Media & Edit, 1=Details, 2=Visibility
    var mediaUri by remember { mutableStateOf("") }
    var inspection by remember { mutableStateOf<StudioLongVideoInspection?>(null) }
    var extractedFrames by remember { mutableStateOf<List<String>>(emptyList()) }
    var isExtractingFrames by remember { mutableStateOf(false) }
    var thumbnailUri by remember { mutableStateOf("") }

    // Editing State
    var trimStartSec by remember { mutableLongStateOf(0L) }
    var trimEndSec by remember { mutableLongStateOf(0L) }
    var hasCutSegment by remember { mutableStateOf(false) }
    var cutStartSec by remember { mutableLongStateOf(0L) }
    var cutEndSec by remember { mutableLongStateOf(0L) }
    var filterPreset by remember { mutableStateOf(VideoFilterPreset.ORIGINAL) }
    var textOverlay by remember { mutableStateOf(StudioTextOverlay()) }
    var muteAudio by remember { mutableStateOf(false) }

    // Step 2 Details State
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("") }
    LaunchedEffect(uploadCategories, ch.category) {
        if (selectedCategory.isBlank()) {
            selectedCategory = uploadCategories.firstOrNull { it.equals(ch.category, ignoreCase = true) } ?: ""
        }
    }
    var selectedLanguage by remember { mutableStateOf("বাংলা") }
    var tagsList by remember { mutableStateOf<List<String>>(emptyList()) }
    var notifySubscribers by remember { mutableStateOf(true) }
    var showStep2ValidationErrors by remember { mutableStateOf(false) }

    // Step 3 Visibility State
    var publishStatus by remember(allowedVisibilities) {
        mutableStateOf(allowedVisibilities.firstOrNull() ?: PublishStatus.PUBLISHED)
    }
    var ownsCopyright by remember { mutableStateOf(false) }

    BackHandler(enabled = currentStep > 0 && !uploadProgress.isBusy) {
        currentStep -= 1
    }

    fun applySelectedVideoUri(uri: Uri) {
        val result = inspectStudioLongVideoUri(context, uri, config, simpleConfig)
        inspection = result
        mediaUri = uri.toString()
        trimStartSec = 0L
        trimEndSec = result.durationSeconds
        hasCutSegment = false
        cutStartSec = 0L
        cutEndSec = 0L
        vm.resetStudioLongUploadProgress()

        if (result.isValid) {
            isExtractingFrames = true
            extractedFrames = emptyList()
            scope.launch {
                val frames = extractVideoFrameThumbnails(context, uri, result.durationSeconds)
                extractedFrames = frames
                if (thumbnailUri.isBlank() && frames.isNotEmpty()) {
                    thumbnailUri = frames.getOrElse(1) { frames.first() }
                }
                isExtractingFrames = false
            }
        } else {
            extractedFrames = emptyList()
        }
    }

    fun applyDirectUrl(rawUrl: String) {
        val clean = rawUrl.trim()
        val fmt = extractVideoFormatFromMimeOrName(null, clean)
        val result = validateStudioLongVideoSpecs(
            format = fmt,
            sizeMb = 12.0,
            durationSeconds = 180L,
            widthPx = 1920,
            heightPx = 1080,
            rotationDegrees = 0,
            platformConfig = config,
            simpleConfig = simpleConfig
        ).copy(displayName = clean.substringAfterLast('/'))
        inspection = result
        mediaUri = clean
        trimStartSec = 0L
        trimEndSec = result.durationSeconds
        hasCutSegment = false
        cutStartSec = 0L
        cutEndSec = 0L
        extractedFrames = emptyList()
        vm.resetStudioLongUploadProgress()
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { applySelectedVideoUri(it) }
    }
    val thumbPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { thumbnailUri = it.toString() }
    }

    val effectiveTrimEnd = if (trimEndSec in 1L..(inspection?.durationSeconds ?: 1L)) {
        trimEndSec
    } else {
        (inspection?.durationSeconds ?: 1L).coerceAtLeast(1L)
    }

    fun triggerPublish(attemptCloud: Boolean) {
        val insp = inspection ?: return
        val cutSpec = if (hasCutSegment && cutEndSec > cutStartSec) {
            StudioCutSegment(cutStartSec, cutEndSec).encode()
        } else ""
        vm.publishStudioLongVideo(
            title = title.trim(),
            description = if (simpleConfig.effectiveDescriptionEnabled) description.trim() else "",
            category = if (simpleConfig.effectiveCategoryEnabled) selectedCategory.ifBlank { ch.category } else ch.category,
            videoLanguage = selectedLanguage,
            tags = tagsList.joinToString(", "),
            mediaUri = mediaUri,
            thumbnailUri = if (simpleConfig.effectiveThumbnailEnabled) thumbnailUri else "",
            publishStatus = publishStatus,
            format = insp.format,
            sizeMb = insp.sizeMb,
            durationSeconds = insp.durationSeconds,
            resolutionLabel = insp.resolutionLabel,
            trimStartSeconds = trimStartSec,
            trimEndSeconds = effectiveTrimEnd,
            cutSegmentSpec = cutSpec,
            filterPreset = filterPreset,
            textOverlaySpec = textOverlay.encode(),
            muteAudio = muteAudio,
            notifySubscribers = notifySubscribers,
            ownsCopyright = ownsCopyright,
            attemptCloudUpload = attemptCloud,
            onPublished = { onUploaded() }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioLavenderSurface)
            .testTag("studio_long_video_upload_screen")
    ) {
        StudioLongUploadTopHeader(
            onBackClick = {
                if (currentStep > 0 && !uploadProgress.isBusy) {
                    currentStep -= 1
                } else if (!uploadProgress.isBusy) {
                    onBackClick()
                }
            },
            onHomeClick = {
                if (!uploadProgress.isBusy) onHomeClick()
            }
        )

        StudioLongUploadStepper(
            currentStep = currentStep,
            onStepClick = { target ->
                if (!uploadProgress.isBusy && target <= currentStep) {
                    currentStep = target
                }
            }
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val horizontalPad = if (maxWidth > 640.dp) 24.dp else 14.dp
            val isWideFields = maxWidth >= 420.dp
            AnimatedContent(
                targetState = currentStep,
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 840.dp)
                    .fillMaxWidth(),
                label = "studio_long_upload_step"
            ) { step ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        when (step) {
                            0 -> StudioLongStepOneMediaAndEdit(
                                mediaUri = mediaUri,
                                inspection = inspection,
                                platformConfig = config,
                                simpleConfig = simpleConfig,
                                extractedFrames = extractedFrames,
                                isExtractingFrames = isExtractingFrames,
                                thumbnailUri = thumbnailUri,
                                trimStartSec = trimStartSec,
                                trimEndSec = effectiveTrimEnd,
                                cutStartSec = cutStartSec,
                                cutEndSec = cutEndSec,
                                hasCutSegment = hasCutSegment,
                                filterPreset = filterPreset,
                                textOverlay = textOverlay,
                                muteAudio = muteAudio,
                                onPickVideoFromGallery = {
                                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                },
                                onApplyDirectVideoUrl = ::applyDirectUrl,
                                onSelectThumbnailUri = { thumbnailUri = it },
                                onPickCustomThumbnail = {
                                    thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                onUpdateTrimRange = { s, e ->
                                    trimStartSec = s
                                    trimEndSec = e
                                },
                                onUpdateCutSegment = { enabled, s, e ->
                                    hasCutSegment = enabled
                                    cutStartSec = s
                                    cutEndSec = e
                                },
                                onSelectFilter = { filterPreset = it },
                                onUpdateTextOverlay = { textOverlay = it },
                                onToggleMuteAudio = { muteAudio = it },
                                onNextStep = { currentStep = 1 }
                            )

                            1 -> StudioLongStepTwoDetails(
                                title = title,
                                description = description,
                                selectedCategory = selectedCategory,
                                categories = uploadCategories,
                                selectedLanguage = selectedLanguage,
                                languages = availableLanguages,
                                tagsList = tagsList,
                                notifySubscribers = notifySubscribers,
                                showDescriptionField = simpleConfig.effectiveDescriptionEnabled,
                                showCategoryField = simpleConfig.effectiveCategoryEnabled,
                                showValidationErrors = showStep2ValidationErrors,
                                isWideWidth = isWideFields,
                                onTitleChange = { title = it.take(100) },
                                onDescriptionChange = { description = it.take(500) },
                                onSelectCategory = { selectedCategory = it },
                                onSelectLanguage = { selectedLanguage = it },
                                onAddTag = { newTag ->
                                    val clean = newTag.trim().removePrefix("#")
                                    if (clean.isNotEmpty() && clean !in tagsList) {
                                        tagsList = tagsList + clean
                                    }
                                },
                                onRemoveTag = { tagToRemove ->
                                    tagsList = tagsList.filterNot { it == tagToRemove }
                                },
                                onToggleNotify = { notifySubscribers = it },
                                onBackStep = { currentStep = 0 },
                                onNextStep = {
                                    val titleOk = title.trim().isNotEmpty()
                                    val descOk = !simpleConfig.effectiveDescriptionEnabled || description.trim().isNotEmpty()
                                    val catOk = !simpleConfig.effectiveCategoryEnabled || selectedCategory.isNotBlank()
                                    val langOk = selectedLanguage.isNotBlank()
                                    if (titleOk && descOk && catOk && langOk) {
                                        showStep2ValidationErrors = false
                                        currentStep = 2
                                    } else {
                                        showStep2ValidationErrors = true
                                    }
                                }
                            )

                            else -> StudioLongStepThreeVisibility(
                                allowedVisibilities = allowedVisibilities,
                                selectedVisibility = publishStatus,
                                title = title,
                                thumbnailUri = thumbnailUri,
                                durationSeconds = (effectiveTrimEnd - trimStartSec).coerceAtLeast(1L),
                                category = selectedCategory.ifBlank { ch.category },
                                language = selectedLanguage,
                                filterPreset = filterPreset,
                                hasCutOrTrim = trimStartSec > 0L || effectiveTrimEnd < (inspection?.durationSeconds ?: 1L) || hasCutSegment,
                                hasTextOverlay = textOverlay.text.isNotBlank(),
                                ownsCopyright = ownsCopyright,
                                uploadProgress = uploadProgress,
                                simpleConfig = simpleConfig,
                                onSelectVisibility = { publishStatus = it },
                                onToggleCopyright = { ownsCopyright = it },
                                onBackStep = { currentStep = 1 },
                                onPublish = { triggerPublish(attemptCloud = true) },
                                onRetryCloudUpload = { triggerPublish(attemptCloud = true) },
                                onSaveLocalFallback = { triggerPublish(attemptCloud = false) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioLongStepTwoDetails(
    title: String,
    description: String,
    selectedCategory: String,
    categories: List<String>,
    selectedLanguage: String,
    languages: List<String>,
    tagsList: List<String>,
    notifySubscribers: Boolean,
    showDescriptionField: Boolean,
    showCategoryField: Boolean,
    showValidationErrors: Boolean,
    isWideWidth: Boolean,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onToggleNotify: (Boolean) -> Unit,
    onBackStep: () -> Unit,
    onNextStep: () -> Unit
) {
    var categoryExpanded by remember { mutableStateOf(false) }
    var languageExpanded by remember { mutableStateOf(false) }
    var showAddTagInput by remember { mutableStateOf(false) }
    var tagDraft by remember { mutableStateOf("") }

    val missingFields = remember(showValidationErrors, title, description, selectedCategory, selectedLanguage, showDescriptionField, showCategoryField) {
        if (!showValidationErrors) emptyList()
        else buildList {
            if (title.trim().isEmpty()) add("ভিডিওর শিরোনাম")
            if (showDescriptionField && description.trim().isEmpty()) add("ভিডিওর বিবরণ")
            if (showCategoryField && selectedCategory.isBlank()) add("ক্যাটাগরি")
            if (selectedLanguage.isBlank()) add("ভাষা")
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioPurpleSectionBanner(
            icon = Icons.Filled.Description,
            title = "ভিডিওর বিস্তারিত তথ্য"
        )

        if (missingFields.isNotEmpty()) {
            Surface(
                color = Color(0xFFFEE2E2),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFDC2626)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_details_validation_error")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = Color(0xFFDC2626))
                    Text(
                        text = "অনুগ্রহ করে আবশ্যিক তথ্য পূরণ করুন: ${missingFields.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF991B1B),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Title Field
                Text("* ভিডিওর শিরোনাম", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1F2937))
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    placeholder = { Text("একটি আকর্ষণীয় শিরোনাম লিখুন") },
                    isError = showValidationErrors && title.trim().isEmpty(),
                    singleLine = false,
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_title_input")
                )
                Text(
                    text = "${title.length}/100",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF6B7280),
                    modifier = Modifier.align(Alignment.End)
                )

                // Description Field
                if (showDescriptionField) {
                    Text("* বিবরণ", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1F2937))
                    OutlinedTextField(
                        value = description,
                        onValueChange = onDescriptionChange,
                        placeholder = { Text("আপনার ভিডিও সম্পর্কে দর্শকদের জানান...") },
                        isError = showValidationErrors && description.trim().isEmpty(),
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_desc_input")
                    )
                    Text(
                        text = "${description.length}/500",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF6B7280),
                        modifier = Modifier.align(Alignment.End)
                    )
                }

                // Category & Language Pickers (2-column when wide, stacked on ultra-narrow)
                @Composable
                fun CategoryPickerBox(mod: Modifier) {
                    Box(modifier = mod) {
                        OutlinedCard(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (showValidationErrors && selectedCategory.isBlank()) Color(0xFFDC2626) else Color(0xFFD1D5DB)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clickable { categoryExpanded = true }
                                .testTag("studio_category_dropdown")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.GridView, contentDescription = null, tint = StudioPurpleBright, modifier = Modifier.size(18.dp))
                                Text(
                                    text = selectedCategory.ifBlank { "ক্যাটাগরি নির্বাচন করুন *" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selectedCategory.isBlank()) Color(0xFF6B7280) else Color(0xFF111827),
                                    fontWeight = if (selectedCategory.isBlank()) FontWeight.Normal else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Color(0xFF6B7280))
                            }
                        }
                        DropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false }
                        ) {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat) },
                                    onClick = {
                                        onSelectCategory(cat)
                                        categoryExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                @Composable
                fun LanguagePickerBox(mod: Modifier) {
                    Box(modifier = mod) {
                        OutlinedCard(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFD1D5DB)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .clickable { languageExpanded = true }
                                .testTag("studio_language_dropdown")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Language, contentDescription = null, tint = StudioPurpleBright, modifier = Modifier.size(18.dp))
                                Text(
                                    text = selectedLanguage.ifBlank { "ভাষা নির্বাচন করুন *" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF111827),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Color(0xFF6B7280))
                            }
                        }
                        DropdownMenu(
                            expanded = languageExpanded,
                            onDismissRequest = { languageExpanded = false }
                        ) {
                            languages.forEach { lang ->
                                DropdownMenuItem(
                                    text = { Text(lang) },
                                    onClick = {
                                        onSelectLanguage(lang)
                                        languageExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (isWideWidth) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (showCategoryField) {
                            CategoryPickerBox(Modifier.weight(1f))
                        }
                        LanguagePickerBox(Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (showCategoryField) {
                            CategoryPickerBox(Modifier.fillMaxWidth())
                        }
                        LanguagePickerBox(Modifier.fillMaxWidth())
                    }
                }

                // Keywords / Tags Section
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Sell, contentDescription = null, tint = StudioPurpleBright, modifier = Modifier.size(18.dp))
                    Text("কীওয়ার্ড (ঐচ্ছিক)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFF1F2937))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    tagsList.forEach { tag ->
                        InputChip(
                            selected = true,
                            onClick = { onRemoveTag(tag) },
                            label = { Text(tag, color = StudioPurpleDeep, fontWeight = FontWeight.SemiBold) },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "$tag মুছুন",
                                    tint = StudioPurpleDeep,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            colors = InputChipDefaults.inputChipColors(
                                selectedContainerColor = StudioLavenderSoft
                            ),
                            modifier = Modifier.testTag("studio_tag_chip_$tag")
                        )
                    }
                    AssistChip(
                        onClick = { showAddTagInput = !showAddTagInput },
                        label = { Text("+ যোগ করুন", color = StudioPurpleDeep, fontWeight = FontWeight.SemiBold) },
                        border = BorderStroke(1.dp, StudioPurpleBright.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("studio_add_tag_btn")
                    )
                }

                if (showAddTagInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = tagDraft,
                            onValueChange = { tagDraft = it },
                            label = { Text("ট্যাগ বা কীওয়ার্ড লিখুন") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("studio_tag_input")
                        )
                        Button(
                            onClick = {
                                tagDraft.split(",").forEach { part ->
                                    if (part.isNotBlank()) onAddTag(part)
                                }
                                tagDraft = ""
                                showAddTagInput = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioPurpleBright),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("studio_tag_confirm_btn")
                        ) {
                            Text("যোগ", color = Color.White)
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFFF3F4F6))

                // Notify Subscribers Switch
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
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = StudioPurpleBright, modifier = Modifier.size(20.dp))
                        Column {
                            Text(
                                text = "নোটিফিকেশন পাঠান (ঐচ্ছিক)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F2937)
                            )
                            Text(
                                text = "ভিডিও পাবলিক হলে সাবস্ক্রাইবাররা নোটিফিকেশন পাবে",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF6B7280)
                            )
                        }
                    }
                    Switch(
                        checked = notifySubscribers,
                        onCheckedChange = onToggleNotify,
                        modifier = Modifier.testTag("studio_notify_subscribers_switch")
                    )
                }
            }
        }

        // Step 2 Navigation Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onBackStep,
                shape = RoundedCornerShape(50),
                modifier = Modifier.height(52.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("পেছনে")
            }
            Button(
                onClick = onNextStep,
                colors = ButtonDefaults.buttonColors(containerColor = StudioPurpleBright, contentColor = Color.White),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("studio_details_next_btn")
            ) {
                Text("পরবর্তী ধাপে যান", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun StudioLongStepThreeVisibility(
    allowedVisibilities: List<PublishStatus>,
    selectedVisibility: PublishStatus,
    title: String,
    thumbnailUri: String,
    durationSeconds: Long,
    category: String,
    language: String,
    filterPreset: VideoFilterPreset,
    hasCutOrTrim: Boolean,
    hasTextOverlay: Boolean,
    ownsCopyright: Boolean,
    uploadProgress: StudioLongUploadProgressState,
    simpleConfig: SimpleVideoConfigEntity,
    onSelectVisibility: (PublishStatus) -> Unit,
    onToggleCopyright: (Boolean) -> Unit,
    onBackStep: () -> Unit,
    onPublish: () -> Unit,
    onRetryCloudUpload: () -> Unit,
    onSaveLocalFallback: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var linkCopiedHint by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioPurpleSectionBanner(
            icon = Icons.Filled.Visibility,
            title = "ভিডিওর দৃশ্যমানতা"
        )

        // 3 Visibility Radio Cards
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                allowedVisibilities.forEach { vis ->
                    val selected = selectedVisibility == vis
                    val (visTitle, visSub, visIcon, iconTint) = when (vis) {
                        PublishStatus.PUBLISHED -> Quadruple("সবার জন্য উন্মুক্ত", "যে কেউ দেখতে পারবে", Icons.Filled.Public, Color(0xFF0284C7))
                        PublishStatus.DRAFT -> Quadruple("শুধুমাত্র আমার জন্য", "শুধু আপনি দেখতে পারবেন", Icons.Filled.Lock, StudioPurpleDeep)
                        PublishStatus.UNLISTED -> Quadruple("লিংকের মাধ্যমে", "শুধুমাত্র লিঙ্কধারীরা দেখতে পারবে", Icons.Filled.Link, StudioPurpleBright)
                        PublishStatus.SCHEDULED -> Quadruple("নির্ধারিত সময়", "নির্ধারিত সময়ে প্রকাশিত হবে", Icons.Filled.Schedule, StudioPurpleBright)
                    }
                    OutlinedCard(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) StudioPurpleBright else Color(0xFFE5E7EB)
                        ),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (selected) StudioLavenderSoft.copy(alpha = 0.7f) else Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !uploadProgress.isBusy) { onSelectVisibility(vis) }
                            .testTag("studio_vis_${vis.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(iconTint.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(imageVector = visIcon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(visTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF1F2937))
                                Text(visSub, style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                            }
                            RadioButton(
                                selected = selected,
                                onClick = { if (!uploadProgress.isBusy) onSelectVisibility(vis) },
                                colors = RadioButtonDefaults.colors(selectedColor = StudioPurpleBright)
                            )
                        }
                    }
                }

                if (selectedVisibility == PublishStatus.UNLISTED) {
                    val sharePreviewLink = "youdvd://watch/unlisted-preview"
                    Surface(
                        color = StudioLavenderSoft,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "প্রকাশের পর লিংক: সংরক্ষণের সাথে সাথে চ্যানেল প্যানেলে লিংক পাবেন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioPurpleDeep,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                clipboard.setText(AnnotatedString(sharePreviewLink))
                                linkCopiedHint = true
                            }) {
                                Text(if (linkCopiedHint) "কপি হয়েছে" else "লিংক প্রস্তুত", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Important Info & Final Preview Card matching mockup
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, StudioPurpleBright.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(listOf(Color(0xFFE0F2FE), Color(0xFFF3EEFF))),
                    RoundedCornerShape(18.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(20.dp))
                    Text("গুরুত্বপূর্ণ তথ্য & চূড়ান্ত প্রিভিউ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF1E3A8A))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .height(60.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1F2937)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumbnailUri.isNotBlank()) {
                            AsyncImage(
                                model = Uri.parse(thumbnailUri),
                                contentDescription = "চূড়ান্ত থাম্বনেইল",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Filled.PlayCircleFilled, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                        ) {
                            Text(
                                text = formatDuration(durationSeconds),
                                color = Color.White,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = title.ifBlank { "শিরোনামহীন ভিডিও" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = Color(0xFF111827)
                        )
                        Text(
                            text = "$category • $language • ফিল্টার: ${filterPreset.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF4B5563)
                        )
                        if (hasCutOrTrim || hasTextOverlay) {
                            Text(
                                text = buildList {
                                    if (hasCutOrTrim) add("ট্রিম/কাট যুক্ত")
                                    if (hasTextOverlay) add("টেক্সট ওভারলে যুক্ত")
                                }.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioPurpleDeep,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Text(
                    text = "আপনার ভিডিও এখন প্রকাশের জন্য প্রস্তুত! আপনি চাইলে পরে সেটিংস পরিবর্তন করতে পারবেন!",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF1E3A8A),
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Copyright Confirmation
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !uploadProgress.isBusy) { onToggleCopyright(!ownsCopyright) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Checkbox(
                    checked = ownsCopyright,
                    onCheckedChange = { if (!uploadProgress.isBusy) onToggleCopyright(it) },
                    modifier = Modifier.testTag("studio_copyright_checkbox")
                )
                Text(
                    text = "আমি নিশ্চিত করছি যে এই ভিডিওর স্বত্ব/লাইসেন্স আমার আছে এবং এটি ১৬:৯ লং ভিডিও নীতিমালা মেনে চলে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF374151)
                )
            }
        }

        // Real Upload Progress & Processing Indicator
        if (uploadProgress.isBusy || uploadProgress.phase == StudioLongUploadPhase.COMPLETED) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, StudioPurpleBright.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_upload_progress_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statusLabel = when (uploadProgress.phase) {
                        StudioLongUploadPhase.UPLOADING_VIDEO -> "ক্লাউড স্টোরেজে ভিডিও আপলোড হচ্ছে..."
                        StudioLongUploadPhase.UPLOADING_THUMBNAIL -> "থাম্বনেইল আপলোড হচ্ছে..."
                        StudioLongUploadPhase.PROCESSING_SAVE -> "ভিডিও প্রসেসিং ও চ্যানেলে সংরক্ষণ হচ্ছে..."
                        StudioLongUploadPhase.COMPLETED -> "সম্পন্ন হয়েছে!"
                        else -> ""
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = StudioPurpleDeep)
                        Text("${uploadProgress.progressPercent}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = StudioGreenConfirm)
                    }
                    LinearProgressIndicator(
                        progress = { (uploadProgress.progressPercent / 100f).coerceIn(0f, 1f) },
                        color = StudioPurpleBright,
                        trackColor = StudioLavenderSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .testTag("studio_upload_progress_bar")
                    )
                }
            }
        }

        // Failure & Honest Retry Card
        if (uploadProgress.phase == StudioLongUploadPhase.FAILED && uploadProgress.errorMessage.isNotBlank()) {
            Surface(
                color = Color(0xFFFEE2E2),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFFDC2626)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_upload_failure_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CloudOff, contentDescription = null, tint = Color(0xFFDC2626))
                        Text("আপলোড ব্যর্থ হয়েছে", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF991B1B))
                    }
                    Text(uploadProgress.errorMessage, style = MaterialTheme.typography.bodySmall, color = Color(0xFF7F1D1D))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (uploadProgress.canRetry) {
                            Button(
                                onClick = onRetryCloudUpload,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("studio_upload_retry_btn")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("পুনরায় চেষ্টা করুন")
                            }
                        }
                        if (uploadProgress.canSaveLocalFallback && !simpleConfig.cloudUploadRequired) {
                            OutlinedButton(
                                onClick = onSaveLocalFallback,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("studio_upload_local_fallback_btn")
                            ) {
                                Text("চ্যানেলে স্থানীয়ভাবে সংরক্ষণ")
                            }
                        }
                    }
                }
            }
        }

        // Publish CTA Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onBackStep,
                enabled = !uploadProgress.isBusy,
                shape = RoundedCornerShape(50),
                modifier = Modifier.height(52.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("পেছনে")
            }
            Button(
                onClick = onPublish,
                enabled = !uploadProgress.isBusy && ownsCopyright,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioPurpleBright,
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFFD1D5DB),
                    disabledContentColor = Color(0xFF6B7280)
                ),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("studio_publish_btn")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (uploadProgress.isBusy) {
                        "প্রকাশ হচ্ছে (${uploadProgress.progressPercent}%)"
                    } else {
                        "ভিডিও প্রকাশ করুন"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
