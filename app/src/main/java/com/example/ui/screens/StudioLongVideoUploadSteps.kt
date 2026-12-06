package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.SimpleVideoConfigEntity
import com.example.model.*
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.components.formatDuration

internal val StudioPurpleDeep = Color(0xFF5D12D2)
internal val StudioPurpleBright = Color(0xFF7D24F2)
internal val StudioLavenderSoft = Color(0xFFF3EEFF)
internal val StudioLavenderSurface = Color(0xFFF8F6FD)
internal val StudioGreenConfirm = Color(0xFF16A34A)
internal val StudioRedLogo = Color(0xFFE11D48)

internal val StudioHeaderBrush = Brush.horizontalGradient(
    colors = listOf(StudioPurpleDeep, StudioPurpleBright)
)

internal enum class StudioEditToolTab {
    NONE,
    CUT,
    TRIM,
    FILTER,
    TEXT
}

@Composable
internal fun StudioLongUploadTopHeader(
    onBackClick: () -> Unit,
    onHomeClick: () -> Unit
) {
    Surface(
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioHeaderBrush)
            .statusBarsPadding()
            .testTag("studio_long_upload_header")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("studio_header_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back_navigation),
                    tint = Color.White
                )
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioRedLogo),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "YOU DVD Studio",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onHomeClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("studio_header_home_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Home,
                    contentDescription = "হোম",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
internal fun StudioLongUploadStepper(
    currentStep: Int,
    onStepClick: (Int) -> Unit
) {
    val steps = listOf("মিডিয়া ও এডিট", "বিস্তারিত তথ্য", "দৃশ্যমানতা")
    Surface(
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                steps.forEachIndexed { idx, label ->
                    val completed = idx < currentStep
                    val active = idx == currentStep
                    val circleColor = when {
                        completed || active -> StudioPurpleBright
                        else -> Color(0xFFE5E7EB)
                    }
                    val textColor = when {
                        completed || active -> StudioPurpleDeep
                        else -> Color(0xFF6B7280)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = idx <= currentStep) { onStepClick(idx) }
                            .padding(vertical = 4.dp)
                            .testTag("upload_step_$idx")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(circleColor),
                            contentAlignment = Alignment.Center
                        ) {
                            if (completed) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Text(
                                    text = "${idx + 1}",
                                    color = if (active) Color.White else Color(0xFF6B7280),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = label,
                            color = textColor,
                            fontSize = 12.sp,
                            fontWeight = if (active || completed) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (idx < steps.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier
                                .width(20.dp)
                                .padding(bottom = 18.dp),
                            thickness = 2.dp,
                            color = if (idx < currentStep) StudioPurpleBright else Color(0xFFE5E7EB)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudioPurpleSectionBanner(
    icon: ImageVector,
    title: String,
    showLongVideoBadge: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioHeaderBrush, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (showLongVideoBadge) {
                Surface(
                    color = Color.White.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("upload_type_long")
                ) {
                    Text(
                        text = "লং ভিডিও • 16:9",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioLongStepOneMediaAndEdit(
    mediaUri: String,
    inspection: StudioLongVideoInspection?,
    platformConfig: PlatformConfigEntity,
    simpleConfig: SimpleVideoConfigEntity,
    extractedFrames: List<String>,
    isExtractingFrames: Boolean,
    thumbnailUri: String,
    trimStartSec: Long,
    trimEndSec: Long,
    cutStartSec: Long,
    cutEndSec: Long,
    hasCutSegment: Boolean,
    filterPreset: VideoFilterPreset,
    textOverlay: StudioTextOverlay,
    muteAudio: Boolean,
    onPickVideoFromGallery: () -> Unit,
    onApplyDirectVideoUrl: (String) -> Unit,
    onSelectThumbnailUri: (String) -> Unit,
    onPickCustomThumbnail: () -> Unit,
    onUpdateTrimRange: (Long, Long) -> Unit,
    onUpdateCutSegment: (Boolean, Long, Long) -> Unit,
    onSelectFilter: (VideoFilterPreset) -> Unit,
    onUpdateTextOverlay: (StudioTextOverlay) -> Unit,
    onToggleMuteAudio: (Boolean) -> Unit,
    onNextStep: () -> Unit
) {
    var activeEditTool by remember { mutableStateOf(StudioEditToolTab.NONE) }
    var showUrlBox by remember { mutableStateOf(false) }
    var urlDraft by remember { mutableStateOf("") }
    var isPreviewFullscreen by remember { mutableStateOf(false) }

    val totalDuration = (inspection?.durationSeconds ?: 1L).coerceAtLeast(1L)
    val effectiveTrimEnd = if (trimEndSec in 1L..totalDuration) trimEndSec else totalDuration
    val effectiveDuration = remember(totalDuration, trimStartSec, effectiveTrimEnd, hasCutSegment, cutStartSec, cutEndSec) {
        val trimmedLen = (effectiveTrimEnd - trimStartSec).coerceAtLeast(1L)
        val cutOverlap = if (hasCutSegment && cutEndSec > cutStartSec) {
            val s = maxOf(cutStartSec, trimStartSec)
            val e = minOf(cutEndSec, effectiveTrimEnd)
            (e - s).coerceAtLeast(0L)
        } else 0L
        (trimmedLen - cutOverlap).coerceAtLeast(1L)
    }

    val effectiveMaxSizeMb = minOf(platformConfig.maxUploadSizeMb, simpleConfig.maxSizeMb).coerceAtLeast(1)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StudioPurpleSectionBanner(
            icon = Icons.Filled.Movie,
            title = "ভিডিও ও এডিট"
        )

        // 1. Large 16:9 Upload / Video Preview Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (mediaUri.isBlank() || inspection?.isValid == false) {
                    val dashColor = if (inspection != null && !inspection.isValid) {
                        MaterialTheme.colorScheme.error
                    } else {
                        StudioPurpleBright.copy(alpha = 0.7f)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioLavenderSoft.copy(alpha = 0.55f))
                            .drawBehind {
                                drawRoundRect(
                                    color = dashColor,
                                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                                    style = Stroke(
                                        width = 2.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                                    )
                                )
                            }
                            .clickable(onClick = onPickVideoFromGallery)
                            .padding(16.dp)
                            .testTag("studio_video_dropzone"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(StudioPurpleBright.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudUpload,
                                    contentDescription = "লং ভিডিও আপলোড করুন",
                                    tint = StudioPurpleDeep,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = "গ্যালারি বা ফাইল থেকে 16:9 লং ভিডিও বাছুন",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F2937),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "সর্বোচ্চ সাইজ: $effectiveMaxSizeMb MB • শুধুমাত্র 16:9 ল্যান্ডস্কেপ • MP4/MKV/MOV/WEBM",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF6B7280),
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onPickVideoFromGallery,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StudioPurpleBright,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("studio_pick_video_btn")
                            ) {
                                Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("ভিডিও নির্বাচন করুন", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        TextButton(
                            onClick = { showUrlBox = !showUrlBox },
                            modifier = Modifier.testTag("studio_toggle_url_btn")
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp), tint = StudioPurpleDeep)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (showUrlBox) "লিংক ইনপুট লুকান" else "অথবা ভিডিও লিংক (URL) যুক্ত করুন",
                                color = StudioPurpleDeep
                            )
                        }
                    }

                    AnimatedVisibility(visible = showUrlBox) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = urlDraft,
                                onValueChange = { urlDraft = it },
                                label = { Text("ডাইরেক্ট MP4 ভিডিও লিংক") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("studio_url_input")
                            )
                            Button(
                                onClick = {
                                    if (urlDraft.isNotBlank()) onApplyDirectVideoUrl(urlDraft.trim())
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioPurpleBright),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("studio_apply_url_btn")
                            ) {
                                Text("যুক্ত করুন", color = Color.White)
                            }
                        }
                    }

                    if (inspection != null && !inspection.isValid) {
                        Surface(
                            color = Color(0xFFFEE2E2),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFDC2626)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("studio_video_validation_error")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Error, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "ভিডিওটি আপলোডের শর্ত পূরণ করেনি",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF991B1B)
                                    )
                                }
                                inspection.validationErrors.forEach { err ->
                                    Text(
                                        text = "• $err",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF7F1D1D)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Valid 16:9 Video Preview Box matching mockup
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                            .testTag("studio_video_preview_box")
                    ) {
                        TuboxMedia3Player(
                            mediaUri = mediaUri,
                            autoPlay = false,
                            trimStartSeconds = trimStartSec,
                            trimEndSeconds = effectiveTrimEnd,
                            cutStartSeconds = if (hasCutSegment) cutStartSec else 0L,
                            cutEndSeconds = if (hasCutSegment) cutEndSec else 0L,
                            muteAudio = muteAudio,
                            filterPreset = filterPreset,
                            textOverlaySpec = textOverlay.encode(),
                            enableScrubbingControls = true,
                            showFullScreenControl = true,
                            onToggleFullScreen = { isPreviewFullscreen = true },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Top-right Change video pill
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clickable(onClick = onPickVideoFromGallery)
                                .testTag("studio_change_video_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("পরিবর্তন", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        // Bottom-right duration pill matching mockup
                        Surface(
                            color = Color.Black.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .testTag("studio_preview_duration_badge")
                        ) {
                            Text(
                                text = formatDuration(effectiveDuration),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_video_added_banner")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(StudioGreenConfirm),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ভিডিও সফলভাবে যুক্ত হয়েছে",
                            color = Color(0xFF1F2937),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val sizeStr = if (inspection != null && inspection.sizeMb > 0.0) " • ${"%.1f".format(inspection.sizeMb)} MB" else ""
                    Text(
                        text = "${inspection?.resolutionLabel ?: "1080p"} • 16:9 • ${(inspection?.format ?: "mp4").uppercase()}$sizeStr",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF6B7280)
                    )
                }
            }
        }

        // 2. Thumbnail Selection Card matching mockup
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = StudioPurpleBright, modifier = Modifier.size(20.dp))
                    Text(
                        text = "থাম্বনেইল ছবি নির্বাচন করুন",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1F2937)
                    )
                }

                if (isExtractingFrames) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = StudioPurpleBright)
                        Text("ভিডিও ফ্রেম থেকে থাম্বনেইল তৈরি হচ্ছে...", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                    }
                }

                val isCustomThumbSelected = thumbnailUri.isNotBlank() && thumbnailUri !in extractedFrames

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (extractedFrames.isNotEmpty()) {
                        itemsIndexed(extractedFrames) { idx, frameUri ->
                            val selected = thumbnailUri == frameUri
                            Box(
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(68.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) StudioPurpleBright else Color(0xFFD1D5DB),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onSelectThumbnailUri(frameUri) }
                                    .testTag("studio_thumb_frame_$idx")
                            ) {
                                AsyncImage(
                                    model = Uri.parse(frameUri),
                                    contentDescription = "ভিডিও ফ্রেম ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(StudioPurpleBright),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (isCustomThumbSelected) {
                        item {
                            Box(
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(68.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(2.5.dp, StudioPurpleBright, RoundedCornerShape(10.dp))
                                    .clickable(onClick = onPickCustomThumbnail)
                                    .testTag("studio_thumb_custom_preview")
                            ) {
                                AsyncImage(
                                    model = Uri.parse(thumbnailUri),
                                    contentDescription = "কাস্টম থাম্বনেইল",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(StudioPurpleBright),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StudioLavenderSoft.copy(alpha = 0.55f),
                            border = BorderStroke(1.5.dp, StudioPurpleBright.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .width(104.dp)
                                .height(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onPickCustomThumbnail)
                                .testTag("studio_thumb_custom_add_btn")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "গ্যালারি থেকে থাম্বনেইল", tint = StudioPurpleDeep, modifier = Modifier.size(24.dp))
                                Text("গ্যালারি", fontSize = 11.sp, color = StudioPurpleDeep, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // 3. Video Editing Card matching mockup (কাট, ট্রিম, ফিল্টার, টেক্সট)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.ContentCut, contentDescription = null, tint = StudioPurpleBright, modifier = Modifier.size(20.dp))
                    Text(
                        text = "ভিডিও সম্পাদনা (ঐচ্ছিক)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1F2937)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioEditToolButton(
                        icon = Icons.Filled.Crop,
                        label = "কাট",
                        selected = activeEditTool == StudioEditToolTab.CUT,
                        badgeActive = hasCutSegment,
                        onClick = {
                            activeEditTool = if (activeEditTool == StudioEditToolTab.CUT) StudioEditToolTab.NONE else StudioEditToolTab.CUT
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_edit_tool_cut")
                    )
                    StudioEditToolButton(
                        icon = Icons.Filled.ContentCut,
                        label = "ট্রিম",
                        selected = activeEditTool == StudioEditToolTab.TRIM,
                        badgeActive = trimStartSec > 0L || (effectiveTrimEnd < totalDuration),
                        onClick = {
                            activeEditTool = if (activeEditTool == StudioEditToolTab.TRIM) StudioEditToolTab.NONE else StudioEditToolTab.TRIM
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_edit_tool_trim")
                    )
                    StudioEditToolButton(
                        icon = Icons.Filled.Palette,
                        label = "ফিল্টার",
                        selected = activeEditTool == StudioEditToolTab.FILTER,
                        badgeActive = filterPreset != VideoFilterPreset.ORIGINAL || muteAudio,
                        onClick = {
                            activeEditTool = if (activeEditTool == StudioEditToolTab.FILTER) StudioEditToolTab.NONE else StudioEditToolTab.FILTER
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_edit_tool_filter")
                    )
                    StudioEditToolButton(
                        icon = Icons.Filled.TextFields,
                        label = "টেক্সট",
                        selected = activeEditTool == StudioEditToolTab.TEXT,
                        badgeActive = textOverlay.text.isNotBlank(),
                        onClick = {
                            activeEditTool = if (activeEditTool == StudioEditToolTab.TEXT) StudioEditToolTab.NONE else StudioEditToolTab.TEXT
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_edit_tool_text")
                    )
                }

                // Interactive Panel for Active Tool
                if (activeEditTool != StudioEditToolTab.NONE) {
                    Surface(
                        color = StudioLavenderSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioPurpleBright.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (activeEditTool) {
                                StudioEditToolTab.CUT -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "মাঝের অংশ কাট করুন",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = StudioPurpleDeep
                                        )
                                        Switch(
                                            checked = hasCutSegment,
                                            onCheckedChange = { enabled ->
                                                if (enabled && totalDuration >= 3L) {
                                                    val s = (totalDuration / 3L).coerceAtLeast(1L)
                                                    val e = ((totalDuration * 2L) / 3L).coerceAtLeast(s + 1L).coerceAtMost(totalDuration)
                                                    onUpdateCutSegment(true, s, e)
                                                } else {
                                                    onUpdateCutSegment(false, 0L, 0L)
                                                }
                                            },
                                            modifier = Modifier.testTag("studio_cut_toggle_switch")
                                        )
                                    }
                                    if (hasCutSegment && totalDuration >= 3L) {
                                        val cutSliderMax = totalDuration.toFloat().coerceAtLeast(2f)
                                        val sVal = cutStartSec.toFloat().coerceIn(0f, cutSliderMax - 1f)
                                        val eVal = cutEndSec.toFloat().coerceIn(sVal + 1f, cutSliderMax)
                                        Text(
                                            text = "বাদ যাবে: ${formatDuration(sVal.toLong())} - ${formatDuration(eVal.toLong())}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF374151)
                                        )
                                        RangeSlider(
                                            value = sVal..eVal,
                                            onValueChange = { r ->
                                                val ns = r.start.toLong().coerceAtLeast(0L)
                                                val ne = r.endInclusive.toLong().coerceAtLeast(ns + 1L)
                                                onUpdateCutSegment(true, ns, ne)
                                            },
                                            valueRange = 0f..cutSliderMax
                                        )
                                    } else {
                                        Text(
                                            text = "ভিডিওর ভেতরের অনাকাঙ্ক্ষিত অংশ বাদ দিতে সুইচটি চালু করুন (নূন্যতম ৩ সেকেন্ড ভিডিও প্রয়োজন)।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF6B7280)
                                        )
                                    }
                                }

                                StudioEditToolTab.TRIM -> {
                                    val maxF = totalDuration.toFloat().coerceAtLeast(1f)
                                    val startF = trimStartSec.toFloat().coerceIn(0f, maxF)
                                    val endF = effectiveTrimEnd.toFloat().coerceIn(startF, maxF)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "শুরু-শেষ ট্রিম: ${formatDuration(startF.toLong())} - ${formatDuration(endF.toLong())}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = StudioPurpleDeep
                                        )
                                        TextButton(
                                            onClick = { onUpdateTrimRange(0L, totalDuration) },
                                            modifier = Modifier.testTag("studio_trim_reset_btn")
                                        ) {
                                            Text("রিসেট")
                                        }
                                    }
                                    if (totalDuration > 1L) {
                                        RangeSlider(
                                            value = startF..endF,
                                            onValueChange = { range ->
                                                val ns = range.start.toLong().coerceAtLeast(0L)
                                                val ne = range.endInclusive.toLong().coerceAtLeast(ns + 1L).coerceAtMost(totalDuration)
                                                onUpdateTrimRange(ns, ne)
                                            },
                                            valueRange = 0f..maxF
                                        )
                                    }
                                }

                                StudioEditToolTab.FILTER -> {
                                    Text(
                                        text = "রঙের ফিল্টার নির্বাচন করুন",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = StudioPurpleDeep
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        VideoFilterPreset.entries.forEach { preset ->
                                            FilterChip(
                                                selected = filterPreset == preset,
                                                onClick = { onSelectFilter(preset) },
                                                label = { Text(preset.displayName) },
                                                modifier = Modifier.testTag("studio_filter_${preset.name.lowercase()}")
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("ভিডিওর শব্দ মিউট করুন (Mute Audio)", style = MaterialTheme.typography.bodySmall)
                                        Switch(checked = muteAudio, onCheckedChange = onToggleMuteAudio)
                                    }
                                }

                                StudioEditToolTab.TEXT -> {
                                    Text(
                                        text = "ভিডিওতে টেক্সট ওভারলে যুক্ত করুন",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = StudioPurpleDeep
                                    )
                                    OutlinedTextField(
                                        value = textOverlay.text,
                                        onValueChange = { onUpdateTextOverlay(textOverlay.copy(text = it.take(60))) },
                                        label = { Text("প্রিভিউতে দেখানোর টেক্সট") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("studio_overlay_text_input")
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("TOP" to "উপরে", "CENTER" to "মাঝে", "BOTTOM" to "নিচে").forEach { (posKey, posLabel) ->
                                            FilterChip(
                                                selected = textOverlay.position == posKey,
                                                onClick = { onUpdateTextOverlay(textOverlay.copy(position = posKey)) },
                                                label = { Text(posLabel) }
                                            )
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("রঙ:", style = MaterialTheme.typography.bodySmall)
                                        listOf(0xFFFFFFFFL, 0xFFFACC15L, 0xFF38BDF8L, 0xFFE879F9L).forEach { hex ->
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(hex))
                                                    .border(
                                                        width = if (textOverlay.colorHex == hex) 2.5.dp else 1.dp,
                                                        color = if (textOverlay.colorHex == hex) StudioPurpleDeep else Color(0xFF9CA3AF),
                                                        shape = CircleShape
                                                    )
                                                    .clickable { onUpdateTextOverlay(textOverlay.copy(colorHex = hex)) }
                                            )
                                        }
                                    }
                                }

                                StudioEditToolTab.NONE -> Unit
                            }
                        }
                    }
                }
            }
        }

        // Next Step Primary CTA
        Button(
            onClick = onNextStep,
            enabled = mediaUri.isNotBlank() && (inspection?.isValid == true),
            colors = ButtonDefaults.buttonColors(
                containerColor = StudioPurpleBright,
                contentColor = Color.White,
                disabledContainerColor = Color(0xFFD1D5DB),
                disabledContentColor = Color(0xFF6B7280)
            ),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("studio_next_step_btn")
        ) {
            Text("পরবর্তী ধাপে যান", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }

    if (isPreviewFullscreen && mediaUri.isNotBlank()) {
        Dialog(
            onDismissRequest = { isPreviewFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("studio_fullscreen_preview_dialog")
            ) {
                TuboxMedia3Player(
                    mediaUri = mediaUri,
                    autoPlay = true,
                    trimStartSeconds = trimStartSec,
                    trimEndSeconds = effectiveTrimEnd,
                    cutStartSeconds = if (hasCutSegment) cutStartSec else 0L,
                    cutEndSeconds = if (hasCutSegment) cutEndSec else 0L,
                    muteAudio = muteAudio,
                    filterPreset = filterPreset,
                    textOverlaySpec = textOverlay.encode(),
                    enableScrubbingControls = true,
                    isFullScreen = true,
                    onToggleFullScreen = { isPreviewFullscreen = false },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun StudioEditToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    badgeActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) StudioLavenderSoft else Color.White,
        border = BorderStroke(
            width = if (selected || badgeActive) 1.5.dp else 1.dp,
            color = if (selected || badgeActive) StudioPurpleBright else Color(0xFFE5E7EB)
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 68.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected || badgeActive) StudioPurpleDeep else StudioPurpleBright,
                    modifier = Modifier.size(22.dp)
                )
                if (badgeActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 4.dp, y = (-2).dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(StudioGreenConfirm)
                    )
                }
            }
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) StudioPurpleDeep else Color(0xFF374151),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
