package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.ChannelEntity
import com.example.ui.theme.BrandVibrantPurple
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald

private enum class BannerAdjustTab {
    CROP,
    POSITION,
    PREVIEW
}

private enum class BannerDevicePreview(val labelBn: String, val labelEn: String, val heightDp: Int, val widthFraction: Float) {
    MOBILE("মোবাইল", "Mobile", 118, 0.88f),
    TABLET("ট্যাবলেট", "Tablet", 132, 0.96f),
    COMPUTER("কম্পিউটার", "Computer", 142, 1f)
}

@Composable
fun ChannelBannerEditorDialog(
    channel: ChannelEntity,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSaveBanner: (bannerUri: String, scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    onRemoveBanner: () -> Unit
) {
    val context = LocalContext.current
    var draftBannerUri by remember(channel.id, channel.bannerUri) { mutableStateOf(channel.bannerUri) }
    var draftScale by remember(channel.id, channel.bannerScale) { mutableFloatStateOf(channel.bannerScale.coerceIn(1f, 3f)) }
    var draftOffsetX by remember(channel.id, channel.bannerOffsetX) { mutableFloatStateOf(channel.bannerOffsetX.coerceIn(-1f, 1f)) }
    var draftOffsetY by remember(channel.id, channel.bannerOffsetY) { mutableFloatStateOf(channel.bannerOffsetY.coerceIn(-1f, 1f)) }
    var activeTab by remember { mutableStateOf(BannerAdjustTab.CROP) }
    var devicePreview by remember { mutableStateOf(BannerDevicePreview.MOBILE) }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            draftBannerUri = it.toString()
            draftScale = 1f
            draftOffsetX = 0f
            draftOffsetY = 0f
        }
    }

    val computerFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            draftBannerUri = it.toString()
            draftScale = 1f
            draftOffsetX = 0f
            draftOffsetY = 0f
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp)
                .heightIn(max = 760.dp)
                .testTag("channel_banner_editor_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: X + Title + Checkmark
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("banner_editor_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = if (isBn) "বন্ধ করুন" else "Close")
                    }
                    Text(
                        text = if (isBn) "ব্যানার পরিবর্তন" else "Edit Channel Banner",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    FilledIconButton(
                        onClick = {
                            if (draftBannerUri.isNotBlank()) {
                                onSaveBanner(draftBannerUri, draftScale, draftOffsetX, draftOffsetY)
                            }
                        },
                        enabled = draftBannerUri.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = BrandVibrantPurple),
                        modifier = Modifier.testTag("banner_editor_top_save_btn")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = if (isBn) "সংরক্ষণ" else "Save", tint = Color.White)
                    }
                }

                // Upload Source Buttons: Gallery & Computer/Desktop File Picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandVibrantPurple),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("banner_pick_gallery_btn")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isBn) "গ্যালারি থেকে নির্বাচন" else "Pick from Gallery",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = { computerFilePicker.launch(arrayOf("image/*")) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, BrandVibrantPurple),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("banner_pick_computer_btn")
                    ) {
                        Icon(Icons.Filled.Computer, contentDescription = null, tint = BrandVibrantPurple, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isBn) "কম্পিউটার থেকে আপলোড" else "Upload from Computer",
                            color = BrandVibrantPurple,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Preview Header + Device Frame Label
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBn) "প্রিভিউ দেখুন (${devicePreview.labelBn})" else "Preview (${devicePreview.labelEn})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${"%.1f".format(draftScale)}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrandVibrantPurple,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Interactive Banner Crop / Pan / Preview Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(16.dp))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(devicePreview.widthFraction)
                            .height(devicePreview.heightDp.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF1F1638), Color(0xFF33245C))
                                )
                            )
                            .pointerInput(draftBannerUri) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    draftOffsetX = (draftOffsetX + (dragAmount.x / w) * 2f).coerceIn(-1f, 1f)
                                    draftOffsetY = (draftOffsetY + (dragAmount.y / h) * 2f).coerceIn(-1f, 1f)
                                }
                            }
                            .testTag("banner_editor_preview_frame")
                    ) {
                        if (draftBannerUri.isNotBlank()) {
                            AsyncImage(
                                model = draftBannerUri,
                                contentDescription = if (isBn) "ব্যানার প্রিভিউ" else "Banner Preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = draftScale
                                        scaleY = draftScale
                                        translationX = draftOffsetX * size.width * 0.35f
                                        translationY = draftOffsetY * size.height * 0.35f
                                    }
                            )
                        } else {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = if (isBn) "নিজস্ব ব্যানার ছবি নির্বাচন করুন" else "Select your custom banner photo",
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        // Corner Crop Frame Brackets
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 3.dp.toPx()
                            val len = 18.dp.toPx()
                            val pad = 4.dp.toPx()
                            val c = Color(0xFF7C3AED)
                            // Top-left
                            drawLine(c, Offset(pad, pad), Offset(pad + len, pad), stroke, StrokeCap.Round)
                            drawLine(c, Offset(pad, pad), Offset(pad, pad + len), stroke, StrokeCap.Round)
                            // Top-right
                            drawLine(c, Offset(size.width - pad, pad), Offset(size.width - pad - len, pad), stroke, StrokeCap.Round)
                            drawLine(c, Offset(size.width - pad, pad), Offset(size.width - pad, pad + len), stroke, StrokeCap.Round)
                            // Bottom-left
                            drawLine(c, Offset(pad, size.height - pad), Offset(pad + len, size.height - pad), stroke, StrokeCap.Round)
                            drawLine(c, Offset(pad, size.height - pad), Offset(pad, size.height - pad - len), stroke, StrokeCap.Round)
                            // Bottom-right
                            drawLine(c, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - len, size.height - pad), stroke, StrokeCap.Round)
                            drawLine(c, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - len), stroke, StrokeCap.Round)
                        }
                    }
                }

                // 3 Mode Selector Cards: ক্রপ | অবস্থান ঠিক করুন | পূর্বরূপ দেখুন
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BannerModeTile(
                        icon = Icons.Filled.Crop,
                        label = if (isBn) "ক্রপ" else "Crop",
                        selected = activeTab == BannerAdjustTab.CROP,
                        testTag = "banner_mode_crop_btn",
                        onClick = { activeTab = BannerAdjustTab.CROP },
                        modifier = Modifier.weight(1f)
                    )
                    BannerModeTile(
                        icon = Icons.Filled.OpenWith,
                        label = if (isBn) "অবস্থান ঠিক করুন" else "Adjust Position",
                        selected = activeTab == BannerAdjustTab.POSITION,
                        testTag = "banner_mode_position_btn",
                        onClick = { activeTab = BannerAdjustTab.POSITION },
                        modifier = Modifier.weight(1f)
                    )
                    BannerModeTile(
                        icon = Icons.Filled.Visibility,
                        label = if (isBn) "পূর্বরূপ দেখুন" else "Preview",
                        selected = activeTab == BannerAdjustTab.PREVIEW,
                        testTag = "banner_mode_preview_btn",
                        onClick = { activeTab = BannerAdjustTab.PREVIEW },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Active Adjustment Controls
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (activeTab) {
                            BannerAdjustTab.CROP -> {
                                Text(
                                    text = if (isBn) "ব্যানার জুম ও ক্রপ (${"%.1f".format(draftScale)}x)" else "Banner Zoom & Crop (${"%.1f".format(draftScale)}x)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Slider(
                                    value = draftScale,
                                    onValueChange = { draftScale = it.coerceIn(1f, 3f) },
                                    valueRange = 1f..3f,
                                    modifier = Modifier.testTag("banner_crop_scale_slider")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            draftScale = 1f
                                            draftOffsetX = 0f
                                            draftOffsetY = 0f
                                        },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("banner_reset_crop_btn")
                                    ) {
                                        Text(if (isBn) "রিসেট ক্রপ" else "Reset Crop")
                                    }
                                    FilledTonalButton(
                                        onClick = { draftScale = 1.4f },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("banner_zoom_fit_btn")
                                    ) {
                                        Text(if (isBn) "১.৪x ফিট" else "1.4x Fit")
                                    }
                                }
                            }

                            BannerAdjustTab.POSITION -> {
                                Text(
                                    text = if (isBn) "অবস্থান ঠিক করুন (ছবিতে ড্র্যাগ বা স্লাইডার ব্যবহার করুন)" else "Adjust Alignment (Drag preview or use sliders)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isBn) "অনুভূমিক (বাম ↔ ডান): ${(draftOffsetX * 100).toInt()}%" else "Horizontal X: ${(draftOffsetX * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Slider(
                                    value = draftOffsetX,
                                    onValueChange = { draftOffsetX = it.coerceIn(-1f, 1f) },
                                    valueRange = -1f..1f,
                                    modifier = Modifier.testTag("banner_offset_x_slider")
                                )
                                Text(
                                    text = if (isBn) "উল্লম্ব (উপর ↕ নিচ): ${(draftOffsetY * 100).toInt()}%" else "Vertical Y: ${(draftOffsetY * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Slider(
                                    value = draftOffsetY,
                                    onValueChange = { draftOffsetY = it.coerceIn(-1f, 1f) },
                                    valueRange = -1f..1f,
                                    modifier = Modifier.testTag("banner_offset_y_slider")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = { draftOffsetY = (draftOffsetY - 0.15f).coerceIn(-1f, 1f) }) { Text("↑") }
                                    OutlinedButton(onClick = { draftOffsetY = (draftOffsetY + 0.15f).coerceIn(-1f, 1f) }) { Text("↓") }
                                    OutlinedButton(onClick = { draftOffsetX = (draftOffsetX - 0.15f).coerceIn(-1f, 1f) }) { Text("←") }
                                    OutlinedButton(onClick = { draftOffsetX = (draftOffsetX + 0.15f).coerceIn(-1f, 1f) }) { Text("→") }
                                    TextButton(onClick = { draftOffsetX = 0f; draftOffsetY = 0f }) {
                                        Text(if (isBn) "মাঝে আনুন" else "Center")
                                    }
                                }
                            }

                            BannerAdjustTab.PREVIEW -> {
                                Text(
                                    text = if (isBn) "বিভিন্ন স্ক্রিনে প্রিভিউ নির্বাচন করুন" else "Preview Across Screen Sizes",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BannerDevicePreview.entries.forEach { mode ->
                                        FilterChip(
                                            selected = devicePreview == mode,
                                            onClick = { devicePreview = mode },
                                            label = { Text(if (isBn) mode.labelBn else mode.labelEn) },
                                            modifier = Modifier.testTag("banner_device_preview_${mode.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Primary Save Button + Optional Remove Old Banner Button
                Button(
                    onClick = {
                        if (draftBannerUri.isNotBlank()) {
                            onSaveBanner(draftBannerUri, draftScale, draftOffsetX, draftOffsetY)
                        }
                    },
                    enabled = draftBannerUri.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandVibrantPurple),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("banner_save_btn")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isBn) "সংরক্ষণ করুন" else "Save Banner",
                        fontWeight = FontWeight.Bold
                    )
                }

                if (channel.bannerUri.isNotBlank() || draftBannerUri.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            draftBannerUri = ""
                            draftScale = 1f
                            draftOffsetX = 0f
                            draftOffsetY = 0f
                            if (channel.bannerUri.isNotBlank()) {
                                onRemoveBanner()
                            }
                        },
                        border = BorderStroke(1.dp, TuboxCrimson.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TuboxCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("banner_remove_btn")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "পুরোনো ব্যানার মুছুন" else "Remove Current Banner")
                    }
                }
            }
        }
    }
}

@Composable
private fun BannerModeTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) BrandVibrantPurple.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) BrandVibrantPurple else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 64.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) BrandVibrantPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) BrandVibrantPurple else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
