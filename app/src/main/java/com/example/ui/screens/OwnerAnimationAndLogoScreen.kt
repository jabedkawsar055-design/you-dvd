package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.animation.CountryAnimationResolver
import com.example.animation.CountryEventMediaType
import com.example.animation.ResolvedBrandLogo
import com.example.animation.SupportedCountryCatalog
import com.example.data.local.BrandAnimationSnapshotEntity
import com.example.data.local.ChannelLogoHistoryEntity
import com.example.data.local.CountryAnimationEventEntity
import com.example.media.MediaAssetStorageHelper
import com.example.model.BrandControlOperationState
import com.example.model.YouDvdAnimationSettingsState
import com.example.model.YouDvdAnimationStyle
import com.example.ui.components.BrandAnimationMediaStage
import com.example.ui.components.BrandLogoImage
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.launch

@Composable
fun OwnerAnimationAndLogoScreen(
    vm: TuboxViewModel,
    animationSettings: YouDvdAnimationSettingsState,
    isBn: Boolean,
    onPreviewStandardAnimation: (YouDvdAnimationStyle) -> Unit,
    onPreviewCountryEvent: (CountryAnimationEventEntity) -> Unit = {},
    onPreviewCustomAnimation: (String, CountryEventMediaType) -> Unit = { _, _ -> }
) {
    val countryEvents by vm.countryAnimationEvents.collectAsStateWithLifecycle()
    val logoHistory by vm.channelLogoHistory.collectAsStateWithLifecycle()
    val viewerCountryCode by vm.viewerCountryCode.collectAsStateWithLifecycle()
    val brandControlStatus by vm.effectiveBrandControlStatus.collectAsStateWithLifecycle()
    val brandSnapshots by vm.brandAnimationSnapshots.collectAsStateWithLifecycle()

    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CountryAnimationEventEntity?>(null) }
    var showRollbackDialog by remember { mutableStateOf(false) }
    var mobileFocusFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Anim, 2=Logo, 3=Country

    val nowMs = remember(countryEvents, animationSettings, brandSnapshots) { System.currentTimeMillis() }
    val effectiveBrandLogo = remember(viewerCountryCode, countryEvents, nowMs, animationSettings) {
        CountryAnimationResolver.resolveEffectiveBrandLogo(
            viewerCountryCode = viewerCountryCode,
            events = countryEvents,
            nowMs = nowMs,
            settings = animationSettings
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_animation_settings_hub")
    ) {
        UnifiedBrandHeaderAndStatusBar(
            status = brandControlStatus,
            snapshots = brandSnapshots,
            isBn = isBn,
            onRollbackLatest = {
                val latest = brandSnapshots.firstOrNull()
                if (latest != null) {
                    vm.ownerRollbackLastBrandSnapshot(latest.id)
                }
            },
            onOpenSnapshotList = { showRollbackDialog = true }
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWideLayout = maxWidth >= 780.dp

            if (isWideLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AnimationControlCard(
                            vm = vm,
                            animationSettings = animationSettings,
                            isBn = isBn,
                            onPreviewAnimation = onPreviewStandardAnimation,
                            onPreviewCustomAnimation = onPreviewCustomAnimation
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ChannelLogoUploadCard(
                            vm = vm,
                            animationSettings = animationSettings,
                            effectiveBrandLogo = effectiveBrandLogo,
                            logoHistory = logoHistory,
                            isBn = isBn
                        )
                        CountryBasedAnimationCard(
                            vm = vm,
                            events = countryEvents,
                            viewerCountryCode = viewerCountryCode,
                            nowMs = nowMs,
                            isBn = isBn,
                            onAddEvent = {
                                editingEvent = null
                                showEventDialog = true
                            },
                            onEditEvent = { evt ->
                                editingEvent = evt
                                showEventDialog = true
                            },
                            onPreviewEvent = onPreviewCountryEvent
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val tabs = listOf(
                            0 to if (isBn) "সকল কন্ট্রোল" else "All Controls",
                            1 to if (isBn) "হোম অ্যানিমেশন" else "Animations",
                            2 to if (isBn) "লোগো ব্যবস্থাপনা" else "Logo Manager",
                            3 to if (isBn) "দেশভিত্তিক ইভেন্ট" else "Country Events"
                        )
                        items(tabs) { (idx, label) ->
                            FilterChip(
                                selected = mobileFocusFilter == idx,
                                onClick = { mobileFocusFilter = idx },
                                label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                            )
                        }
                    }

                    if (mobileFocusFilter == 0 || mobileFocusFilter == 1) {
                        AnimationControlCard(
                            vm = vm,
                            animationSettings = animationSettings,
                            isBn = isBn,
                            onPreviewAnimation = onPreviewStandardAnimation,
                            onPreviewCustomAnimation = onPreviewCustomAnimation
                        )
                    }
                    if (mobileFocusFilter == 0 || mobileFocusFilter == 2) {
                        ChannelLogoUploadCard(
                            vm = vm,
                            animationSettings = animationSettings,
                            effectiveBrandLogo = effectiveBrandLogo,
                            logoHistory = logoHistory,
                            isBn = isBn
                        )
                    }
                    if (mobileFocusFilter == 0 || mobileFocusFilter == 3) {
                        CountryBasedAnimationCard(
                            vm = vm,
                            events = countryEvents,
                            viewerCountryCode = viewerCountryCode,
                            nowMs = nowMs,
                            isBn = isBn,
                            onAddEvent = {
                                editingEvent = null
                                showEventDialog = true
                            },
                            onEditEvent = { evt ->
                                editingEvent = evt
                                showEventDialog = true
                            },
                            onPreviewEvent = onPreviewCountryEvent
                        )
                    }
                }
            }
        }
    }

    if (showEventDialog) {
        CountryEventEditorDialog(
            initialEvent = editingEvent,
            isBn = isBn,
            onDismiss = { showEventDialog = false },
            onSave = { id, countryCode, eventName, mediaUri, mediaType, startAtMs, endAtMs, isEnabled, allowOther, eventLogoUri ->
                vm.ownerSaveCountryAnimationEvent(
                    eventId = id,
                    countryCode = countryCode,
                    eventName = eventName,
                    mediaUri = mediaUri,
                    mediaType = mediaType,
                    startAtMs = startAtMs,
                    endAtMs = endAtMs,
                    isEnabled = isEnabled,
                    allowOtherCountries = allowOther,
                    eventLogoUri = eventLogoUri,
                    onSaved = { showEventDialog = false }
                )
            }
        )
    }

    if (showRollbackDialog) {
        AlertDialog(
            onDismissRequest = { showRollbackDialog = false },
            containerColor = OwnerNavyCard,
            titleContentColor = OwnerTextPrimary,
            textContentColor = OwnerTextPrimary,
            title = {
                Text(
                    text = if (isBn) "সংরক্ষিত ব্যাকআপ স্ন্যাপশট" else "Saved Rollback Snapshots",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (brandSnapshots.isEmpty()) {
                        Text(
                            text = if (isBn) "এখনো কোনো রোলব্যাক স্ন্যাপশট সংরক্ষিত হয়নি।" else "No rollback snapshots saved yet.",
                            color = OwnerTextMuted,
                            fontSize = 12.sp
                        )
                    } else {
                        brandSnapshots.forEach { snap ->
                            Surface(
                                color = OwnerNavyCardInner,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.6f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(snap.actionLabel, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(
                                            text = if (isBn) "স্টাইল: ${snap.selectedAnimationKey} • ${snap.animationDurationMs}ms"
                                            else "Style: ${snap.selectedAnimationKey} • ${snap.animationDurationMs}ms",
                                            color = OwnerTextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            vm.ownerRollbackLastBrandSnapshot(snap.id)
                                            showRollbackDialog = false
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = OwnerCyanNeon, contentColor = Color(0xFF001424)),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(if (isBn) "ফিরিয়ে আনুন" else "Restore", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRollbackDialog = false }) {
                    Text(if (isBn) "বন্ধ করুন" else "Close", color = OwnerCyanNeon)
                }
            }
        )
    }
}

@Composable
private fun UnifiedBrandHeaderAndStatusBar(
    status: BrandControlOperationState,
    snapshots: List<BrandAnimationSnapshotEntity>,
    isBn: Boolean,
    onRollbackLatest: () -> Unit,
    onOpenSnapshotList: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = OwnerNavyCard,
            border = BorderStroke(1.dp, OwnerPurpleNeon.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("owner_brand_control_header")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(26.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "YOU DVD অ্যানিমেশন ও ব্র্যান্ড কন্ট্রোল" else "YOU DVD Animation & Brand Control",
                        color = OwnerTextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isBn) "অ্যানিমেশন, লোগো ও দেশভিত্তিক উৎসব এক জায়গায় নিয়ন্ত্রণ"
                        else "Unified home animations, channel logo & country festivals",
                        color = OwnerTextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onRollbackLatest,
                    enabled = snapshots.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("owner_brand_rollback_btn")
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp), tint = OwnerCyanNeon)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isBn) "রোলব্যাক (${snapshots.size})" else "Rollback (${snapshots.size})",
                        color = OwnerCyanNeon,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (snapshots.size > 1) {
                    IconButton(
                        onClick = onOpenSnapshotList,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = if (isBn) "ব্যাকআপ তালিকা" else "Snapshot History", tint = OwnerTextPrimary)
                    }
                }
            }
        }

        // Honest, visible status banner
        val (bannerBg, bannerBorder, bannerTint, bannerIcon, bannerText) = when (status) {
            BrandControlOperationState.Idle -> {
                StatusBannerSpec(
                    OwnerNavyCardInner,
                    OwnerBorderBlue.copy(alpha = 0.5f),
                    OwnerCyanNeon,
                    Icons.Filled.VerifiedUser,
                    if (isBn) "ওনার ব্র্যান্ড কন্ট্রোল সক্রিয় — পরিবর্তনের আগে স্বয়ংক্রিয় ব্যাকআপ সংরক্ষণ হয়"
                    else "Owner Brand Control ready — automatic snapshot backup saved before edits"
                )
            }
            is BrandControlOperationState.Loading -> {
                StatusBannerSpec(
                    Color(0xFF152652),
                    OwnerCyanNeon,
                    OwnerCyanNeon,
                    Icons.Filled.Sync,
                    if (isBn) status.labelBn else status.labelEn
                )
            }
            is BrandControlOperationState.Success -> {
                StatusBannerSpec(
                    OwnerGreenActive.copy(alpha = 0.16f),
                    OwnerGreenActive,
                    OwnerGreenActive,
                    Icons.Filled.CloudDone,
                    if (isBn) status.messageBn else status.messageEn
                )
            }
            is BrandControlOperationState.CloudDisconnected -> {
                StatusBannerSpec(
                    TuboxAmber.copy(alpha = 0.16f),
                    TuboxAmber,
                    TuboxAmber,
                    Icons.Filled.CloudOff,
                    if (isBn) status.messageBn else status.messageEn
                )
            }
            is BrandControlOperationState.Error -> {
                StatusBannerSpec(
                    OwnerRedOff.copy(alpha = 0.16f),
                    OwnerRedOff,
                    OwnerRedOff,
                    Icons.Filled.ErrorOutline,
                    if (isBn) status.messageBn else status.messageEn
                )
            }
        }

        Surface(
            color = bannerBg,
            border = BorderStroke(1.dp, bannerBorder),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("owner_brand_status_banner")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(bannerIcon, contentDescription = null, tint = bannerTint, modifier = Modifier.size(16.dp))
                Text(
                    text = bannerText,
                    color = bannerTint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private data class StatusBannerSpec(
    val bg: Color,
    val border: Color,
    val tint: Color,
    val icon: ImageVector,
    val text: String
)

@Composable
private fun AnimationControlCard(
    vm: TuboxViewModel,
    animationSettings: YouDvdAnimationSettingsState,
    isBn: Boolean,
    onPreviewAnimation: (YouDvdAnimationStyle) -> Unit,
    onPreviewCustomAnimation: (String, CountryEventMediaType) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var customPresetName by remember { mutableStateOf("") }
    var showCustomInput by remember { mutableStateOf(true) }
    var isUploadingCustomAnim by remember { mutableStateOf(false) }
    var durationSlider by remember(animationSettings.animationDurationMs) {
        mutableFloatStateOf(animationSettings.animationDurationMs.toFloat())
    }

    val customAnimPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            isUploadingCustomAnim = true
            scope.launch {
                MediaAssetStorageHelper.persistCustomAnimationAsset(context, pickedUri)
                    .onSuccess { asset ->
                        vm.ownerUploadCustomAnimationMedia(asset.localUri, asset.mediaType.code)
                    }
                    .onFailure { err ->
                        val msg = err.message ?: "Invalid animation file"
                        vm.ownerReportBrandValidationError(
                            messageBn = "ফাইল যাচাইকরণ ব্যর্থ: $msg",
                            messageEn = "File validation failed: $msg"
                        )
                    }
                isUploadingCustomAnim = false
            }
        }
    }

    Surface(
        color = OwnerNavyCard,
        border = BorderStroke(1.dp, OwnerBorderBlue),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(OwnerPurpleNeon.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = OwnerPurpleNeon, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "হোম পেজ অ্যানিমেশন কন্ট্রোল" else "Home Page Animation Control",
                        color = OwnerTextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (isBn) "ওপেনিং, নোটিফিকেশন, নোটিশ ও কাস্টম অ্যানিমেশন" else "Opening, Notification, Notice & Custom Animations",
                        color = OwnerTextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            HorizontalDivider(color = OwnerBorderBlue.copy(alpha = 0.5f))

            NeonSettingSwitchRow(
                icon = Icons.Filled.RocketLaunch,
                iconTint = OwnerMagentaNeon,
                label = if (isBn) "অ্যাপ ওপেনিং অ্যানিমেশন" else "App Opening Animation",
                checked = animationSettings.openingAnimationEnabled,
                testTag = "owner_opening_anim_switch",
                onCheckedChange = { enabled ->
                    vm.ownerUpdateAnimationSettings { it.copy(openingAnimationEnabled = enabled) }
                }
            )
            NeonSettingSwitchRow(
                icon = Icons.Filled.Notifications,
                iconTint = OwnerCyanNeon,
                label = if (isBn) "নোটিফিকেশন অ্যানিমেশন" else "Notification Animation",
                checked = animationSettings.notificationAnimationEnabled,
                testTag = "owner_notification_anim_switch",
                onCheckedChange = { enabled ->
                    vm.ownerUpdateAnimationSettings { it.copy(notificationAnimationEnabled = enabled) }
                }
            )
            NeonSettingSwitchRow(
                icon = Icons.Filled.NotificationsActive,
                iconTint = OwnerRedOff,
                label = if (isBn) "অ্যাডমিন ও ওনার নোটিশ অ্যানিমেশন" else "Admin & Owner Notice Animation",
                checked = animationSettings.adminPanelAnimationEnabled,
                testTag = "owner_admin_anim_switch",
                onCheckedChange = { enabled ->
                    vm.ownerUpdateAnimationSettings { it.copy(adminPanelAnimationEnabled = enabled) }
                }
            )
            NeonSettingSwitchRow(
                icon = Icons.Filled.Animation,
                iconTint = OwnerGreenActive,
                label = if (isBn) "অন্যান্য UI ও হেডার অ্যানিমেশন" else "Other UI & Header Animations",
                checked = animationSettings.otherUiAnimationEnabled,
                testTag = "owner_other_ui_anim_switch",
                onCheckedChange = { enabled ->
                    vm.ownerUpdateAnimationSettings { it.copy(otherUiAnimationEnabled = enabled) }
                }
            )
            NeonSettingSwitchRow(
                icon = Icons.Filled.AutoAwesome,
                iconTint = TuboxAmber,
                label = if (isBn) "ডিফল্ট অ্যানিমেশন ব্যবহার" else "Default Animation Use",
                checked = animationSettings.useDefaultAnimation,
                testTag = "owner_default_anim_switch",
                onCheckedChange = { useDef ->
                    vm.ownerUpdateAnimationSettings { it.copy(useDefaultAnimation = useDef) }
                }
            )

            // Target placement selector for Animations
            Text(
                text = if (isBn) "অ্যানিমেশন প্রদর্শনের স্থান:" else "Animation Display Targets:",
                color = OwnerTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = animationSettings.animTargetAppOpening,
                    onClick = {
                        vm.ownerUpdateAnimationSettings { it.copy(animTargetAppOpening = !it.animTargetAppOpening) }
                    },
                    label = { Text(if (isBn) "অ্যাপ ওপেনিং" else "App Opening", fontSize = 11.sp) },
                    modifier = Modifier.testTag("anim_target_opening")
                )
                FilterChip(
                    selected = animationSettings.animTargetHomeHeaderLogo,
                    onClick = {
                        vm.ownerUpdateAnimationSettings { it.copy(animTargetHomeHeaderLogo = !it.animTargetHomeHeaderLogo) }
                    },
                    label = { Text(if (isBn) "হোম হেডার লোগো" else "Home Logo", fontSize = 11.sp) },
                    modifier = Modifier.testTag("anim_target_home_logo")
                )
                FilterChip(
                    selected = animationSettings.animTargetNotification,
                    onClick = {
                        vm.ownerUpdateAnimationSettings { it.copy(animTargetNotification = !it.animTargetNotification) }
                    },
                    label = { Text(if (isBn) "নোটিফিকেশন" else "Notification", fontSize = 11.sp) },
                    modifier = Modifier.testTag("anim_target_notification")
                )
                FilterChip(
                    selected = animationSettings.animTargetOwnerPanel,
                    onClick = {
                        vm.ownerUpdateAnimationSettings { it.copy(animTargetOwnerPanel = !it.animTargetOwnerPanel) }
                    },
                    label = { Text(if (isBn) "ওনার প্যানেল" else "Owner Panel", fontSize = 11.sp) },
                    modifier = Modifier.testTag("anim_target_owner_panel")
                )
            }

            // Custom Animation File Upload (GIF / MP4 / PNG / JPG)
            Surface(
                color = OwnerNavyCardInner,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isBn) "নিজস্ব অ্যানিমেশন ফাইল আপলোড (GIF / MP4 / JPG / PNG)" else "Custom Animation Upload (GIF / MP4 / JPG / PNG)",
                        color = OwnerTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    if (animationSettings.hasCustomUploadedAnimation) {
                        val customType = CountryEventMediaType.fromCode(animationSettings.customUploadedAnimationType)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp, 46.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BrandDeepBlack)
                            ) {
                                BrandAnimationMediaStage(
                                    mediaUri = animationSettings.customUploadedAnimationUri,
                                    mediaType = customType,
                                    contentDescription = "Custom animation",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "সক্রিয় ফাইল: ${customType.badgeLabel}" else "Active File: ${customType.badgeLabel}",
                                    color = OwnerGreenActive,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = animationSettings.customUploadedAnimationUri.substringAfterLast('/'),
                                    color = OwnerTextMuted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { vm.ownerClearCustomAnimationMedia() },
                                modifier = Modifier.size(48.dp).testTag("owner_clear_custom_anim_btn")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = if (isBn) "মুছুন" else "Clear custom animation", tint = OwnerRedOff)
                            }
                        }
                    }
                    Button(
                        onClick = {
                            customAnimPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        enabled = !isUploadingCustomAnim,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9), contentColor = Color(0xFF001424)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("owner_upload_custom_anim_btn")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isUploadingCustomAnim) {
                                if (isBn) "যাচাই ও আপলোড হচ্ছে..." else "Validating & Uploading..."
                            } else {
                                if (isBn) "কাস্টম অ্যানিমেশন আপলোড করুন" else "Upload Custom Animation"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            Text(
                text = if (isBn) "সময়কাল: ${durationSlider.toInt()} ms" else "Duration: ${durationSlider.toInt()} ms",
                color = OwnerTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            Slider(
                value = durationSlider,
                onValueChange = { durationSlider = it },
                onValueChangeFinished = {
                    vm.ownerUpdateAnimationSettings { it.copy(animationDurationMs = durationSlider.toInt()) }
                },
                valueRange = 1000f..4500f,
                colors = SliderDefaults.colors(
                    thumbColor = OwnerCyanNeon,
                    activeTrackColor = OwnerCyanNeon,
                    inactiveTrackColor = OwnerNavyCardInner
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_anim_duration_slider")
            )

            YouDvdAnimationStyle.entries.forEach { style ->
                val isSelected = animationSettings.activeStyle == style
                Surface(
                    onClick = {
                        vm.ownerUpdateAnimationSettings {
                            it.copy(
                                useDefaultAnimation = (style == YouDvdAnimationStyle.ENERGY_ORBIT),
                                selectedAnimationKey = style.key
                            )
                        }
                    },
                    color = if (isSelected) OwnerCyanNeon.copy(alpha = 0.12f) else OwnerNavyCardInner,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) OwnerCyanNeon else OwnerBorderBlue.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("owner_anim_style_${style.key.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF060919)),
                            contentAlignment = Alignment.Center
                        ) {
                            when (style) {
                                YouDvdAnimationStyle.ENERGY_ORBIT -> BrandLogoImage(
                                    customLogoUri = animationSettings.activeCustomLogoUri,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp))
                                )
                                YouDvdAnimationStyle.NEON_PULSE -> Icon(
                                    Icons.Filled.PlayCircleFilled,
                                    contentDescription = null,
                                    tint = OwnerCyanNeon,
                                    modifier = Modifier.size(24.dp)
                                )
                                YouDvdAnimationStyle.CINEMA_GLOW -> Icon(
                                    Icons.Filled.Theaters,
                                    contentDescription = null,
                                    tint = OwnerPurpleNeon,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = style.label(isBn),
                                color = OwnerTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 2
                            )
                        }
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = OwnerCyanNeon,
                                unselectedColor = OwnerTextMuted
                            )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (animationSettings.hasCustomUploadedAnimation && !animationSettings.useDefaultAnimation) {
                            onPreviewCustomAnimation(
                                animationSettings.customUploadedAnimationUri,
                                CountryEventMediaType.fromCode(animationSettings.customUploadedAnimationType)
                            )
                        } else {
                            onPreviewAnimation(animationSettings.activeStyle)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OwnerPurpleNeon, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("owner_animation_preview_btn")
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isBn) "প্রিভিউ দেখুন" else "Preview Animation",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = {
                        if (customPresetName.isNotBlank()) {
                            vm.ownerAddCustomAnimationPreset(customPresetName)
                            customPresetName = ""
                        } else {
                            showCustomInput = !showCustomInput
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8), contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isBn) "কাস্টম প্রিসেট +" else "Custom Preset +",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showCustomInput) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customPresetName,
                        onValueChange = { customPresetName = it },
                        label = { Text(if (isBn) "কাস্টম প্রিসেটের নাম" else "Custom Preset Name", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("owner_custom_anim_input")
                    )
                    Button(
                        onClick = {
                            if (customPresetName.isNotBlank()) {
                                vm.ownerAddCustomAnimationPreset(customPresetName)
                                customPresetName = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = OwnerCyanNeon, contentColor = Color(0xFF001424)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("owner_add_custom_anim_btn")
                    ) {
                        Text(if (isBn) "সংরক্ষণ" else "Save", fontWeight = FontWeight.Bold)
                    }
                }
            }

            val savedPresets = animationSettings.customAnimationEntries()
            if (savedPresets.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(savedPresets) { preset ->
                        AssistChip(
                            onClick = {
                                vm.ownerUpdateAnimationSettings { it.copy(selectedAnimationKey = preset) }
                            },
                            label = { Text(preset, fontSize = 11.sp, color = OwnerCyanNeon) },
                            leadingIcon = { Icon(Icons.Filled.MovieFilter, contentDescription = null, tint = OwnerPurpleNeon, modifier = Modifier.size(14.dp)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelLogoUploadCard(
    vm: TuboxViewModel,
    animationSettings: YouDvdAnimationSettingsState,
    effectiveBrandLogo: ResolvedBrandLogo,
    logoHistory: List<ChannelLogoHistoryEntity>,
    isBn: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var stagedLogoUri by remember { mutableStateOf("") }
    var statusFeedback by remember { mutableStateOf<String?>(null) }
    var isPicking by remember { mutableStateOf(false) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            isPicking = true
            statusFeedback = null
            scope.launch {
                MediaAssetStorageHelper.persistLogoAsset(context, pickedUri)
                    .onSuccess { asset ->
                        stagedLogoUri = asset.localUri
                        statusFeedback = if (isBn) {
                            "নতুন লোগো প্রিভিউ প্রস্তুত — কার্যকর করতে 'লোগো প্রতিস্থাপন' চাপুন।"
                        } else {
                            "New logo staged for preview — tap 'Replace Logo' to apply."
                        }
                    }
                    .onFailure { err ->
                        val msg = err.message ?: if (isBn) "ফাইল নির্বাচন ব্যর্থ হয়েছে" else "Logo upload failed"
                        statusFeedback = msg
                        vm.ownerReportBrandValidationError("লোগো ফাইল ত্রুটি: $msg", "Logo file error: $msg")
                    }
                isPicking = false
            }
        }
    }

    val displayedLogoUri = stagedLogoUri.ifBlank { effectiveBrandLogo.activeLogoUri }

    Surface(
        color = OwnerNavyCard,
        border = BorderStroke(1.dp, OwnerBorderBlue),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_channel_logo_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = OwnerGoldCrown, modifier = Modifier.size(26.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "চ্যানেল লোগো আপলোড ও পরিবর্তন" else "Channel Logo Upload",
                        color = OwnerTextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (isBn) "আপনার চ্যানেল ও অ্যাপের ব্র্যান্ড লোগো পরিবর্তন করুন" else "Change Your Channel Logo",
                        color = OwnerTextMuted,
                        fontSize = 11.sp
                    )
                }
                if (logoHistory.isNotEmpty()) {
                    Surface(
                        color = OwnerNavyCardInner,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, OwnerBorderBlue)
                    ) {
                        Text(
                            text = if (isBn) "ইতিহাস: ${logoHistory.size}" else "History: ${logoHistory.size}",
                            color = OwnerCyanNeon,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (effectiveBrandLogo.isFestivalOverride) {
                Surface(
                    color = OwnerPurpleNeon.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, OwnerPurpleNeon),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBn) {
                            "উৎসব লোগো সক্রিয় (${effectiveBrandLogo.festivalEventName}) — সময় শেষে পূর্বের লোগো ফিরে আসবে"
                        } else {
                            "Festival Logo Active (${effectiveBrandLogo.festivalEventName}) — will auto-revert after end date"
                        },
                        color = OwnerCyanNeon,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(0.46f)
                ) {
                    Surface(
                        color = Color(0xFF040814),
                        border = BorderStroke(1.5.dp, if (stagedLogoUri.isNotBlank()) TuboxAmber else OwnerCyanNeon),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(118.dp)
                            .testTag("owner_logo_preview_box")
                    ) {
                        Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                            BrandLogoImage(
                                customLogoUri = displayedLogoUri,
                                contentDescription = if (isBn) "চ্যানেল লোগো প্রিভিউ" else "Channel logo preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = if (stagedLogoUri.isNotBlank()) Icons.Filled.Schedule else Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (stagedLogoUri.isNotBlank()) TuboxAmber else OwnerGreenActive,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                stagedLogoUri.isNotBlank() -> if (isBn) "নতুন প্রিভিউ প্রস্তুত" else "Preview Staged"
                                effectiveBrandLogo.isFestivalOverride -> if (isBn) "উৎসব লোগো: সক্রিয়" else "Festival Logo: Active"
                                else -> if (isBn) "বর্তমান লোগো: সক্রিয়" else "Current Logo: Active"
                            },
                            color = if (stagedLogoUri.isNotBlank()) TuboxAmber else OwnerGreenActive,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(0.54f)
                ) {
                    Button(
                        onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isPicking,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED), contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("owner_logo_upload_btn")
                    ) {
                        Text(
                            text = if (isPicking) {
                                if (isBn) "লোড হচ্ছে..." else "Loading..."
                            } else {
                                if (isBn) "নতুন লোগো আপলোড (JPG/PNG)" else "Upload New Logo (JPG/PNG)"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            if (stagedLogoUri.isNotBlank()) {
                                vm.ownerUploadAndReplaceLogo(stagedLogoUri, "Owner Uploaded Logo")
                                stagedLogoUri = ""
                                statusFeedback = if (isBn) "নতুন লোগো সংরক্ষিত হয়েছে।" else "New logo applied and saved."
                            } else {
                                statusFeedback = if (isBn) {
                                    "প্রথমে 'নতুন লোগো আপলোড (JPG/PNG)' বাটনে ক্লিক করে ছবি নির্বাচন করুন।"
                                } else {
                                    "Tap 'Upload New Logo (JPG/PNG)' first to choose a logo file."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A), contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("owner_logo_replace_btn")
                    ) {
                        Text(
                            text = if (isBn) "লোগো প্রতিস্থাপন" else "Replace Logo",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            stagedLogoUri = ""
                            statusFeedback = null
                            vm.ownerRestorePreviousLogo()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB), contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("owner_logo_restore_btn")
                    ) {
                        Text(
                            text = if (isBn) "পূর্বের লোগো ফিরিয়ে আনুন" else "Restore Previous",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Logo display location switches
            Text(
                text = if (isBn) "লোগো প্রদর্শনের স্থান নির্ধারণ:" else "Logo Display Locations:",
                color = OwnerTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = animationSettings.logoTargetHomeHeader,
                    onClick = {
                        vm.ownerUpdateAnimationSettings { it.copy(logoTargetHomeHeader = !it.logoTargetHomeHeader) }
                    },
                    label = { Text(if (isBn) "হোম হেডার" else "Home Header", fontSize = 11.sp) },
                    modifier = Modifier.testTag("logo_target_home_header")
                )
                FilterChip(
                    selected = animationSettings.logoTargetOpeningAnimation,
                    onClick = {
                        vm.ownerUpdateAnimationSettings { it.copy(logoTargetOpeningAnimation = !it.logoTargetOpeningAnimation) }
                    },
                    label = { Text(if (isBn) "ওপেনিং অ্যানিমেশন" else "Opening Splash", fontSize = 11.sp) },
                    modifier = Modifier.testTag("logo_target_opening")
                )
                FilterChip(
                    selected = animationSettings.logoTargetOwnerPanel,
                    onClick = {
                        vm.ownerUpdateAnimationSettings { it.copy(logoTargetOwnerPanel = !it.logoTargetOwnerPanel) }
                    },
                    label = { Text(if (isBn) "ওনার প্যানেল" else "Owner Panel", fontSize = 11.sp) },
                    modifier = Modifier.testTag("logo_target_owner_panel")
                )
                FilterChip(
                    selected = animationSettings.logoTargetStudioAndLive,
                    onClick = {
                        vm.ownerUpdateAnimationSettings { it.copy(logoTargetStudioAndLive = !it.logoTargetStudioAndLive) }
                    },
                    label = { Text(if (isBn) "স্টুডিও ও লাইভ" else "Studio & Live", fontSize = 11.sp) },
                    modifier = Modifier.testTag("logo_target_studio_live")
                )
            }

            statusFeedback?.let { msg ->
                Surface(
                    color = OwnerNavyCardInner,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, OwnerCyanNeon.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = msg,
                        color = OwnerCyanNeon,
                        fontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CountryBasedAnimationCard(
    vm: TuboxViewModel,
    events: List<CountryAnimationEventEntity>,
    viewerCountryCode: String,
    nowMs: Long,
    isBn: Boolean,
    onAddEvent: () -> Unit,
    onEditEvent: (CountryAnimationEventEntity) -> Unit,
    onPreviewEvent: (CountryAnimationEventEntity) -> Unit
) {
    Surface(
        color = OwnerNavyCard,
        border = BorderStroke(1.dp, OwnerBorderBlue),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_country_animation_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Language, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(26.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "দেশভিত্তিক অ্যানিমেশন" else "Country-Based Animation",
                        color = OwnerTextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (isBn) "নির্দিষ্ট দেশ ও বিশেষ দিনের জন্য আলাদা অ্যানিমেশন ও লোগো" else "Special Animations & Logos for Specific Countries & Events",
                        color = OwnerTextMuted,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = onAddEvent,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED), contentColor = Color.White),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("owner_add_country_event_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isBn) "ইভেন্ট যোগ করুন" else "Add Country Event",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            val activeCountrySpec = remember(viewerCountryCode) { SupportedCountryCatalog.findByCode(viewerCountryCode) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isBn) {
                        "বর্তমান ডিটেক্টেড দেশ: ${activeCountrySpec.flagEmoji} ${activeCountrySpec.nameBn}"
                    } else {
                        "Detected Region: ${activeCountrySpec.flagEmoji} ${activeCountrySpec.nameEn}"
                    },
                    color = OwnerCyanNeon,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
            }

            if (events.isEmpty()) {
                Surface(
                    color = OwnerNavyCardInner,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Celebration, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(32.dp))
                        Text(
                            text = if (isBn) "এখনো কোনো দেশভিত্তিক অ্যানিমেশন যোগ করা হয়নি" else "No country-based animation events yet",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = if (isBn) {
                                "বাংলাদেশ (ঈদ, স্বাধীনতা দিবস, বিজয় দিবস), যুক্তরাষ্ট্র (৪ জুলাই), যুক্তরাজ্য (ক্রিসমাস) বা যেকোনো দেশের জন্য বিশেষ অ্যানিমেশন ও উৎসব লোগো যোগ করুন।"
                            } else {
                                "Add festival/national animations and optional festival logos per country with automatic start & end reversion."
                            },
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isTableLayout = maxWidth >= 460.dp
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isTableLayout) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (isBn) "দেশ" else "Country", color = OwnerTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f))
                                Text(if (isBn) "বিশেষ দিন" else "Special Day", color = OwnerTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))
                                Text(if (isBn) "তারিখ" else "Date Range", color = OwnerTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.05f))
                                Text(if (isBn) "অ্যানিমেশন" else "Animation", color = OwnerTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.95f))
                                Text(if (isBn) "অবস্থা" else "Status", color = OwnerTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.3f))
                            }
                        }
                        events.forEach { evt ->
                            CountryAnimationEventRow(
                                event = evt,
                                nowMs = nowMs,
                                isTableLayout = isTableLayout,
                                isBn = isBn,
                                onToggle = { enabled -> vm.ownerToggleCountryAnimationEvent(evt.id, enabled) },
                                onEdit = { onEditEvent(evt) },
                                onDelete = { vm.ownerDeleteCountryAnimationEvent(evt.id) },
                                onPreview = { onPreviewEvent(evt) }
                            )
                        }
                    }
                }
            }

            Surface(
                color = OwnerNavyCardInner,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isBn) {
                            "কোনো বিশেষ ইভেন্ট বা সময়সীমা সক্রিয় না থাকলে স্বাভাবিক অ্যানিমেশন প্রদর্শিত হবে।"
                        } else {
                            "If no special event, normal animation will be shown."
                        },
                        color = TuboxAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CountryAnimationEventRow(
    event: CountryAnimationEventEntity,
    nowMs: Long,
    isTableLayout: Boolean,
    isBn: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPreview: () -> Unit
) {
    val country = remember(event.countryCode) { SupportedCountryCatalog.findByCode(event.countryCode) }
    val dateLabel = remember(event.startAtMs, event.endAtMs, isBn) {
        CountryAnimationResolver.formatEventDateRange(event.startAtMs, event.endAtMs, isBn)
    }
    val mediaType = remember(event.mediaType, event.mediaUri) {
        CountryEventMediaType.fromCode(event.mediaType)
    }
    val scheduleBadge = remember(event.isEnabled, event.startAtMs, event.endAtMs, nowMs, isBn) {
        when {
            !event.isEnabled -> if (isBn) "বন্ধ" else "Disabled"
            nowMs < event.startAtMs -> if (isBn) "আসন্ন" else "Scheduled"
            nowMs > event.endAtMs -> if (isBn) "মেয়াদ শেষ • পূর্বাবস্থায় ফেরত" else "Expired • Reverted"
            else -> if (isBn) "সক্রিয়" else "Live"
        }
    }
    val scheduleTint = when {
        !event.isEnabled -> OwnerTextMuted
        nowMs in event.startAtMs..event.endAtMs -> OwnerGreenActive
        nowMs < event.startAtMs -> OwnerCyanNeon
        else -> TuboxAmber
    }

    Surface(
        color = OwnerNavyCardInner,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("country_event_row_${event.id}")
    ) {
        if (isTableLayout) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${country.flagEmoji} ${country.displayName(isBn)}",
                    color = OwnerTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.1f)
                )
                Column(modifier = Modifier.weight(1.2f)) {
                    Text(
                        text = event.eventName,
                        color = OwnerTextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = scheduleBadge + if (event.eventLogoUri.isNotBlank()) " • ★Logo" else "",
                        color = scheduleTint,
                        fontSize = 9.sp,
                        maxLines = 1
                    )
                }
                Text(
                    text = dateLabel,
                    color = OwnerTextMuted,
                    fontSize = 10.sp,
                    maxLines = 2,
                    modifier = Modifier.weight(1.05f)
                )
                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(BrandDeepBlack)
                        .clickable(onClick = onPreview)
                        .testTag("country_event_preview_${event.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = event.mediaUri,
                        contentDescription = event.eventName,
                        placeholder = painterResource(id = R.drawable.youdvd_logo),
                        error = painterResource(id = R.drawable.youdvd_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = BrandDeepBlack.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp)
                    ) {
                        Text(mediaType.badgeLabel, color = OwnerCyanNeon, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 3.dp))
                    }
                }
                Row(
                    modifier = Modifier.weight(1.3f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Switch(
                        checked = event.isEnabled,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = OwnerGreenActive,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = OwnerRedOff.copy(alpha = 0.75f)
                        ),
                        modifier = Modifier.testTag("country_event_switch_${event.id}")
                    )
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(40.dp).testTag("country_event_edit_${event.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = if (isBn) "সম্পাদনা" else "Edit", tint = OwnerPurpleNeon, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(40.dp).testTag("country_event_delete_${event.id}")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = if (isBn) "মুছুন" else "Delete", tint = OwnerRedOff, modifier = Modifier.size(16.dp))
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(64.dp, 42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(BrandDeepBlack)
                            .clickable(onClick = onPreview)
                            .testTag("country_event_preview_${event.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = event.mediaUri,
                            contentDescription = event.eventName,
                            placeholder = painterResource(id = R.drawable.youdvd_logo),
                            error = painterResource(id = R.drawable.youdvd_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${country.flagEmoji} ${country.displayName(isBn)}", color = OwnerCyanNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(event.eventName, color = OwnerTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                        Text("$dateLabel • $scheduleBadge", color = scheduleTint, fontSize = 10.sp)
                    }
                    Switch(
                        checked = event.isEnabled,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = OwnerGreenActive,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = OwnerRedOff.copy(alpha = 0.75f)
                        ),
                        modifier = Modifier.testTag("country_event_switch_${event.id}")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onPreview,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (isBn) "প্রিভিউ" else "Preview", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("country_event_edit_${event.id}")
                    ) {
                        Text(if (isBn) "সম্পাদনা" else "Edit", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = OwnerRedOff),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("country_event_delete_${event.id}")
                    ) {
                        Text(if (isBn) "মুছুন" else "Delete", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun NeonSettingSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            color = OwnerTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = OwnerCyanNeon,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFF334155)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
