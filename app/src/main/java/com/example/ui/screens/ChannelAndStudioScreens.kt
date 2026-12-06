package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.model.ChannelType
import com.example.model.PeriodAnalyticsReport
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import com.example.util.AccountIdentityValidator
import java.io.File

private enum class NidCaptureSlot {
    FRONT,
    BACK,
    SELFIE
}

private fun createTempChannelKycUri(context: Context, prefix: String): Uri {
    val dir = File(context.cacheDir, "channel_kyc_photos").apply { mkdirs() }
    val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@Composable
fun ChannelCreateScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onChannelCreated: () -> Unit,
    onOpenSignIn: () -> Unit
) {
    val context = LocalContext.current
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI

    if (currentUser == null) {
        EmptyStateView(
            icon = Icons.Filled.AccountCircle,
            title = if (isBn) "সাইন ইন প্রয়োজন" else "Sign In Required",
            subtitle = if (isBn) {
                "চ্যানেল তৈরি করার আগে আপনার অ্যাকাউন্টে সাইন ইন করুন।"
            } else {
                "Sign in with Google or Mobile Number before creating your YOU DVD channel."
            },
            actionLabel = strings.signIn,
            onAction = onOpenSignIn
        )
        return
    }

    var name by remember(currentUser?.id) { mutableStateOf("") }
    var phone by remember(currentUser?.id) { mutableStateOf(currentUser?.phoneNumber.orEmpty()) }
    var email by remember(currentUser?.id) { mutableStateOf(currentUser?.email.orEmpty()) }
    LaunchedEffect(currentUser?.email, currentUser?.phoneNumber) {
        if (email.isBlank() && !currentUser?.email.isNullOrBlank()) {
            email = currentUser?.email.orEmpty()
        }
        if (phone.isBlank() && !currentUser?.phoneNumber.isNullOrBlank()) {
            phone = currentUser?.phoneNumber.orEmpty()
        }
    }

    var nidNumber by remember { mutableStateOf("") }
    var nidFrontUri by remember { mutableStateOf("") }
    var nidBackUri by remember { mutableStateOf("") }
    var selfieUri by remember { mutableStateOf("") }

    // Ensure zero NID data is kept in UI state when NID Verification is OFF
    LaunchedEffect(config.nidVerificationEnabled) {
        if (!config.nidVerificationEnabled) {
            nidNumber = ""
            nidFrontUri = ""
            nidBackUri = ""
            selfieUri = ""
        }
    }

    var activeSlot by remember { mutableStateOf<NidCaptureSlot?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun assignSlotUri(slot: NidCaptureSlot?, uriString: String) {
        if (!config.nidVerificationEnabled) return
        when (slot) {
            NidCaptureSlot.FRONT -> nidFrontUri = uriString
            NidCaptureSlot.BACK -> nidBackUri = uriString
            NidCaptureSlot.SELFIE -> selfieUri = uriString
            null -> Unit
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            pendingCameraUri?.let { assignSlotUri(activeSlot, it.toString()) }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val slot = activeSlot ?: return@rememberLauncherForActivityResult
            val uri = createTempChannelKycUri(context, slot.name.lowercase())
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            vm.notifySignInRequired(
                if (isBn) "ছবি তুলতে ক্যামেরা অনুমতি দিন অথবা গ্যালারি থেকে আপলোড করুন।"
                else "Allow camera permission to take a photo or pick from Gallery."
            )
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { assignSlotUri(activeSlot, it.toString()) }
    }

    fun launchCamera(slot: NidCaptureSlot) {
        activeSlot = slot
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = createTempChannelKycUri(context, slot.name.lowercase())
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchGallery(slot: NidCaptureSlot) {
        activeSlot = slot
        galleryPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val defaultCategory = remember(config.enabledCategoriesCsv) {
        config.enabledCategoriesCsv.split(",").map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "Entertainment"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.createChannel, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isBn) {
                    "অ্যাপ সাইন-ইনের সাথে স্বয়ংক্রিয়ভাবে চ্যানেল খোলা হয় না। শুধু চ্যানেলের নাম, মোবাইল নাম্বার ও জিমেইল দিয়ে আপনার চ্যানেল তৈরি করুন।"
                } else {
                    "Signing in does not auto-create a channel. Create your channel with just your Channel Name, Mobile Number, and Gmail."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(if (isBn) "চ্যানেলের নাম *" else "Channel Name *") },
                leadingIcon = { Icon(Icons.Filled.Tv, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_channel_name_input"),
                singleLine = true
            )
        }

        item {
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(if (isBn) "মোবাইল নাম্বার *" else "Mobile Number *") },
                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_channel_phone_input"),
                singleLine = true
            )
        }

        item {
            val emailCheck = remember(email) {
                if (email.isBlank()) null
                else AccountIdentityValidator.validateEmail(email, allowInternalTestDomains = false)
            }
            val hasEmailError = emailCheck != null && !emailCheck.isValid
            val isVerifiedGoogleEmail = AccountIdentityValidator.isVerifiedGoogleUser(currentUser) &&
                email.trim().equals(currentUser?.email?.trim(), ignoreCase = true)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(if (isBn) "জিমেইল *" else "Gmail Address *") },
                    leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                    trailingIcon = if (isVerifiedGoogleEmail) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = if (isBn) "Google যাচাইকৃত" else "Google Verified",
                                tint = TuboxEmerald
                            )
                        }
                    } else null,
                    isError = hasEmailError,
                    supportingText = when {
                        hasEmailError -> {
                            { Text(if (isBn) emailCheck?.errorMessageBn.orEmpty() else emailCheck?.errorMessageEn.orEmpty()) }
                        }
                        isVerifiedGoogleEmail -> {
                            {
                                Text(
                                    text = if (isBn) "যাচাইকৃত Google অ্যাকাউন্ট ইমেইল সংযুক্ত" else "Verified Google Account email linked",
                                    color = TuboxEmerald
                                )
                            }
                        }
                        else -> null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_channel_email_input"),
                    singleLine = true
                )
            }
        }

        if (config.nidVerificationEnabled) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_channel_nid_section")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "NID ভেরিফিকেশন বাধ্যতামূলক" else "NID Verification Required",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isBn) {
                                        "অ্যাপ মালিক NID ভেরিফিকেশন চালু রেখেছেন। NID নম্বর, সামনের ও পেছনের ছবি এবং সেলফি দিন।"
                                    } else {
                                        "Enabled by App Owner. Provide NID number, front & back card photos, and selfie."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = nidNumber,
                            onValueChange = { nidNumber = it },
                            label = { Text(if (isBn) "NID নম্বর *" else "NID Number *") },
                            placeholder = { Text("1995XXXXXXXXX") },
                            leadingIcon = { Icon(Icons.Filled.CreditCard, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_channel_nid_number_input")
                        )

                        KycPhotoUploadCard(
                            title = if (isBn) "NID কার্ডের সামনের ছবি *" else "NID Card Front Photo *",
                            imageUri = nidFrontUri,
                            boxTag = "create_channel_nid_front_box",
                            cameraBtnTag = "create_channel_nid_front_camera_btn",
                            galleryBtnTag = "create_channel_nid_front_gallery_btn",
                            isBn = isBn,
                            onTakePhoto = { launchCamera(NidCaptureSlot.FRONT) },
                            onPickGallery = { launchGallery(NidCaptureSlot.FRONT) }
                        )

                        KycPhotoUploadCard(
                            title = if (isBn) "NID কার্ডের পেছনের ছবি *" else "NID Card Back Photo *",
                            imageUri = nidBackUri,
                            boxTag = "create_channel_nid_back_box",
                            cameraBtnTag = "create_channel_nid_back_camera_btn",
                            galleryBtnTag = "create_channel_nid_back_gallery_btn",
                            isBn = isBn,
                            onTakePhoto = { launchCamera(NidCaptureSlot.BACK) },
                            onPickGallery = { launchGallery(NidCaptureSlot.BACK) }
                        )

                        KycPhotoUploadCard(
                            title = if (isBn) "আপনার সেলফি ছবি *" else "Selfie Photo *",
                            imageUri = selfieUri,
                            boxTag = "create_channel_selfie_box",
                            cameraBtnTag = "create_channel_selfie_camera_btn",
                            galleryBtnTag = "create_channel_selfie_gallery_btn",
                            isBn = isBn,
                            onTakePhoto = { launchCamera(NidCaptureSlot.SELFIE) },
                            onPickGallery = { launchGallery(NidCaptureSlot.SELFIE) }
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = {
                    if (config.nidVerificationEnabled) {
                        vm.createChannel(
                            name = name,
                            phone = phone,
                            email = email,
                            category = defaultCategory,
                            type = ChannelType.CREATOR,
                            description = "",
                            nidNumber = nidNumber,
                            nidFrontImageUri = nidFrontUri,
                            nidBackImageUri = nidBackUri,
                            selfieImageUri = selfieUri,
                            onCreated = onChannelCreated
                        )
                    } else {
                        vm.createChannel(
                            name = name,
                            phone = phone,
                            email = email,
                            category = defaultCategory,
                            type = ChannelType.CREATOR,
                            description = "",
                            nidNumber = "",
                            nidFrontImageUri = "",
                            nidBackImageUri = "",
                            selfieImageUri = "",
                            onCreated = onChannelCreated
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("submit_create_channel_btn")
            ) {
                Text(strings.createChannel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun KycPhotoUploadCard(
    title: String,
    imageUri: String,
    boxTag: String,
    cameraBtnTag: String,
    galleryBtnTag: String,
    isBn: Boolean,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 132.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .testTag(boxTag),
            contentAlignment = Alignment.Center
        ) {
            if (imageUri.isNotBlank()) {
                Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                    AsyncImage(
                        model = imageUri,
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onTakePhoto,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag(cameraBtnTag)
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "আবার তুলুন" else "Retake")
                        }
                        FilledTonalButton(
                            onClick = onPickGallery,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag(galleryBtnTag)
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "গ্যালারি" else "Gallery")
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onTakePhoto,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag(cameraBtnTag)
                    ) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "ছবি তুলুন" else "Camera")
                    }
                    OutlinedButton(
                        onClick = onPickGallery,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag(galleryBtnTag)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "আপলোড" else "Upload")
                    }
                }
            }
        }
    }
}


@Composable
internal fun ReportStatRow(label: String, metric: String, earningsBeside: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(metric, fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(16.dp))
        Text(earningsBeside, fontFamily = MonoFontFamily, color = TuboxEmerald)
    }
}

@Composable
fun VideoAnalyticsScreen(
    videoId: String,
    vm: TuboxViewModel
) {
    val rankings by vm.channelVideoAnalytics.collectAsStateWithLifecycle()
    val report = rankings.firstOrNull { it.videoId == videoId }

    if (report == null) {
        EmptyStateView(
            icon = Icons.Filled.BarChart,
            title = "Video Analytics",
            subtitle = "No analytics data recorded yet for this video."
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(report.title, style = MaterialTheme.typography.headlineMedium)
            Text(
                "Channel Rank: #${report.rankInChannel} of ${report.totalChannelVideos} videos (calculated from views, watch time, likes, and completions)",
                style = MaterialTheme.typography.bodyMedium,
                color = TuboxAmber
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("Total Views", "${report.views}", icon = Icons.Filled.Visibility, modifier = Modifier.weight(1f))
                MetricStatCard("Earnings", "৳${"%.2f".format(report.earningsBdt)}", icon = Icons.Filled.Payments, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("Watch Time", "${"%.2f".format(report.watchTimeHours)} hrs", icon = Icons.Filled.Schedule, accentColor = TuboxViolet, modifier = Modifier.weight(1f))
                MetricStatCard("Avg Duration", "${"%.1f".format(report.avgViewingDurationSeconds)}s", icon = Icons.Filled.Timer, accentColor = TuboxLiveCyan, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("Audience Retention", "${"%.1f".format(report.audienceRetentionPercent)}%", icon = Icons.Filled.TrendingUp, modifier = Modifier.weight(1f))
                MetricStatCard("Completion Rate", "${"%.1f".format(report.completionRatePercent)}%", icon = Icons.Filled.CheckCircle, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Engagement Breakdown", style = MaterialTheme.typography.titleMedium)
                    ReportStatRow("Likes", "${report.likes}", "—")
                    ReportStatRow("Comments", "${report.commentsCount}", "—")
                    ReportStatRow("Shares", "${report.shares}", "—")
                }
            }
        }
    }
}
