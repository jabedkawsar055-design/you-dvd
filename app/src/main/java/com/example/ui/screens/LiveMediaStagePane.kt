package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.LiveBroadcastEntity
import com.example.data.local.LiveParticipantEntity
import com.example.data.local.LiveSharedMediaEntity
import com.example.live.LiveAnnotationCodec
import com.example.live.LiveAnnotationItem
import com.example.live.LiveAnnotationPoint
import com.example.live.LiveAnnotationTool
import com.example.live.LiveParticipantRole
import com.example.live.LiveSharedMediaType
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.TuboxMedia3Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.hypot

private val StagePurple = Color(0xFF6D1BFA)
private val StagePurpleDark = Color(0xFF3B0D99)
private val StageRed = Color(0xFFEF4444)
private val StageGreen = Color(0xFF10B981)

@Composable
fun LiveMediaStagePane(
    media: LiveSharedMediaEntity,
    canAnnotate: Boolean,
    canManageMedia: Boolean,
    isBn: Boolean,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onChangePage: (Int) -> Unit,
    onChangeZoom: (Float) -> Unit,
    onTogglePlayPause: (Boolean) -> Unit,
    onAddAnnotation: (LiveAnnotationItem) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClearAnnotations: () -> Unit,
    onStopMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mediaType = remember(media.mediaType) { LiveSharedMediaType.fromCode(media.mediaType) }
    val allAnnotations = remember(media.annotationsJson) { LiveAnnotationCodec.decode(media.annotationsJson) }
    val pageAnnotations = remember(allAnnotations, media.currentPage) {
        allAnnotations.filter { it.pageNumber == media.currentPage }
    }

    var selectedTool by remember { mutableStateOf(LiveAnnotationTool.PEN) }
    var selectedColorHex by remember { mutableLongStateOf(0xFFEF4444L) }
    var activeStrokePoints by remember { mutableStateOf<List<LiveAnnotationPoint>>(emptyList()) }
    var showTextPrompt by remember { mutableStateOf(false) }
    var pendingTextAnchor by remember { mutableStateOf(LiveAnnotationPoint(0.45f, 0.45f)) }
    var draftAnnotationText by remember { mutableStateOf("") }

    // Real PdfRenderer bitmap loader when a local PDF content URI is shared
    var pdfPageBitmap by remember(media.fileUri, media.currentPage) { mutableStateOf<Bitmap?>(null) }
    var pdfPageCount by remember(media.fileUri) { mutableIntStateOf(media.totalPages.coerceAtLeast(1)) }
    LaunchedEffect(media.fileUri, media.currentPage, mediaType) {
        if (mediaType != LiveSharedMediaType.DOCUMENT || media.fileUri.isBlank()) {
            pdfPageBitmap = null
            return@LaunchedEffect
        }
        val rendered = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(media.fileUri)
                val pfd: ParcelFileDescriptor? = context.contentResolver.openFileDescriptor(uri, "r")
                pfd?.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        pdfPageCount = renderer.pageCount.coerceAtLeast(1)
                        val idx = (media.currentPage - 1).coerceIn(0, renderer.pageCount - 1)
                        renderer.openPage(idx).use { page ->
                            val bmp = Bitmap.createBitmap(
                                (page.width * 2).coerceIn(480, 1440),
                                (page.height * 2).coerceIn(320, 1080),
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }
        pdfPageBitmap = rendered
    }

    val effectiveTotalPages = maxOf(media.totalPages, pdfPageCount, 1)
    val zoomPercent = (media.zoomScale * 100f).toInt().coerceIn(50, 300)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, StagePurple.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_shared_media_stage")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Dark Purple Header Bar matching screenshot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(StagePurpleDark, StagePurple)))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = when (mediaType) {
                        LiveSharedMediaType.DOCUMENT -> Icons.Filled.Description
                        LiveSharedMediaType.IMAGE -> Icons.Filled.Image
                        else -> Icons.Filled.OndemandVideo
                    },
                    contentDescription = stringResource(id = R.string.cd_live_doc_stage),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (mediaType == LiveSharedMediaType.DOCUMENT) {
                        "${media.title.take(18)} (${media.currentPage} / $effectiveTotalPages)"
                    } else {
                        media.title.take(24)
                    },
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onChangeZoom((media.zoomScale - 0.15f).coerceAtLeast(0.5f)) },
                    modifier = Modifier.size(28.dp).testTag("media_zoom_out_btn")
                ) {
                    Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom Out", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Text("$zoomPercent%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = { onChangeZoom((media.zoomScale + 0.15f).coerceAtMost(3.0f)) },
                    modifier = Modifier.size(28.dp).testTag("media_zoom_in_btn")
                ) {
                    Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom In", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.size(28.dp).testTag("media_fullscreen_btn")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = "Fullscreen",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (canManageMedia) {
                    IconButton(
                        onClick = onStopMedia,
                        modifier = Modifier.size(28.dp).testTag("media_stop_share_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Stop Media Share", tint = Color(0xFFFCA5A5), modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Stage Visual Content + Interactive Annotation Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isFullscreen) 320.dp else 210.dp)
                    .background(Color(0xFFF8F9FE))
            ) {
                when (mediaType) {
                    LiveSharedMediaType.VIDEO -> {
                        TuboxMedia3Player(
                            mediaUri = media.fileUri.ifBlank { "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4" },
                            modifier = Modifier.fillMaxSize(),
                            autoPlay = media.isPlaying
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clickable(enabled = canManageMedia || canAnnotate) { onTogglePlayPause(!media.isPlaying) }
                                .testTag("stage_video_play_pause_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (media.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(if (media.isPlaying) "Pause" else "Play", color = Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                    LiveSharedMediaType.IMAGE -> {
                        if (media.fileUri.isNotBlank()) {
                            AsyncImage(
                                model = media.fileUri,
                                contentDescription = media.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            SharedPresentationPosterFallback(title = media.title, subtitle = "Image Presentation", isBn = isBn)
                        }
                    }
                    LiveSharedMediaType.DOCUMENT -> {
                        val bmp = pdfPageBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = media.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            SharedPresentationPosterFallback(
                                title = media.title,
                                subtitle = "${if (isBn) "পৃষ্ঠা" else "Page"} ${media.currentPage} / $effectiveTotalPages • ${media.mimeType.ifBlank { "PDF/DOC" }}",
                                isBn = isBn
                            )
                        }
                    }
                    LiveSharedMediaType.NONE -> Unit
                }

                // Annotation Drawing Canvas Layer
                val canvasModifier = Modifier
                    .fillMaxSize()
                    .testTag("live_annotation_canvas")
                    .let { base ->
                        if (canAnnotate && selectedTool != LiveAnnotationTool.POINTER) {
                            base.pointerInput(selectedTool, selectedColorHex, media.currentPage) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val norm = LiveAnnotationPoint(
                                            x = (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                            y = (start.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        )
                                        if (selectedTool == LiveAnnotationTool.TEXT) {
                                            pendingTextAnchor = norm
                                            showTextPrompt = true
                                        } else {
                                            activeStrokePoints = listOf(norm)
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (selectedTool != LiveAnnotationTool.TEXT) {
                                            val norm = LiveAnnotationPoint(
                                                x = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                                y = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            )
                                            activeStrokePoints = activeStrokePoints + norm
                                        }
                                    },
                                    onDragEnd = {
                                        if (selectedTool != LiveAnnotationTool.TEXT && activeStrokePoints.isNotEmpty()) {
                                            val item = LiveAnnotationItem(
                                                id = "ann_${UUID.randomUUID().toString().take(8)}",
                                                pageNumber = media.currentPage,
                                                tool = selectedTool,
                                                colorHex = selectedColorHex,
                                                strokeWidthDp = if (selectedTool == LiveAnnotationTool.HIGHLIGHTER) 12f else 4f,
                                                points = activeStrokePoints
                                            )
                                            activeStrokePoints = emptyList()
                                            onAddAnnotation(item)
                                        }
                                    },
                                    onDragCancel = { activeStrokePoints = emptyList() }
                                )
                            }
                        } else {
                            base
                        }
                    }

                Canvas(modifier = canvasModifier) {
                    fun drawAnnotationItem(item: LiveAnnotationItem) {
                        if (item.points.isEmpty()) return
                        val baseColor = Color(item.colorHex.toInt())
                        val alpha = if (item.tool == LiveAnnotationTool.HIGHLIGHTER) 0.38f else 0.95f
                        val drawColor = baseColor.copy(alpha = alpha)
                        val strokePx = item.strokeWidthDp.dp.toPx()

                        when (item.tool) {
                            LiveAnnotationTool.PEN,
                            LiveAnnotationTool.HIGHLIGHTER -> {
                                val path = Path()
                                item.points.forEachIndexed { idx, pt ->
                                    val px = pt.x * size.width
                                    val py = pt.y * size.height
                                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                                }
                                drawPath(
                                    path = path,
                                    color = drawColor,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            LiveAnnotationTool.UNDERLINE -> {
                                val first = item.points.first()
                                val last = item.points.last()
                                val y = ((first.y + last.y) * 0.5f) * size.height
                                drawLine(
                                    color = drawColor,
                                    start = Offset(first.x * size.width, y),
                                    end = Offset(last.x * size.width, y),
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round
                                )
                            }
                            LiveAnnotationTool.CIRCLE -> {
                                val first = item.points.first()
                                val last = item.points.last()
                                val cx = first.x * size.width
                                val cy = first.y * size.height
                                val r = hypot((last.x - first.x) * size.width, (last.y - first.y) * size.height).coerceAtLeast(18f)
                                drawCircle(
                                    color = drawColor,
                                    radius = r,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = strokePx)
                                )
                            }
                            LiveAnnotationTool.ARROW -> {
                                val start = Offset(item.points.first().x * size.width, item.points.first().y * size.height)
                                val end = Offset(item.points.last().x * size.width, item.points.last().y * size.height)
                                drawLine(color = drawColor, start = start, end = end, strokeWidth = strokePx, cap = StrokeCap.Round)
                                drawCircle(color = drawColor, radius = strokePx * 1.4f, center = end)
                            }
                            LiveAnnotationTool.TEXT -> {
                                val pt = item.points.first()
                                drawCircle(
                                    color = StagePurple,
                                    radius = 8.dp.toPx(),
                                    center = Offset(pt.x * size.width, pt.y * size.height)
                                )
                            }
                            else -> Unit
                        }
                    }

                    pageAnnotations.forEach(::drawAnnotationItem)
                    if (activeStrokePoints.isNotEmpty()) {
                        drawAnnotationItem(
                            LiveAnnotationItem(
                                id = "draft",
                                pageNumber = media.currentPage,
                                tool = selectedTool,
                                colorHex = selectedColorHex,
                                strokeWidthDp = if (selectedTool == LiveAnnotationTool.HIGHLIGHTER) 12f else 4f,
                                points = activeStrokePoints
                            )
                        )
                    }
                }

                // Render text note badges cleanly over the canvas
                pageAnnotations.filter { it.tool == LiveAnnotationTool.TEXT && it.text.isNotBlank() }.forEach { note ->
                    val pt = note.points.firstOrNull() ?: LiveAnnotationPoint(0.2f, 0.2f)
                    Surface(
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, StagePurple),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(
                                start = (pt.x * 220f).dp.coerceIn(6.dp, 180.dp),
                                top = (pt.y * 140f).dp.coerceIn(6.dp, 140.dp)
                            )
                    ) {
                        Text(
                            text = note.text,
                            color = Color(0xFF1E1B4B),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Bottom Interactive Annotation & Page Control Toolbar matching mockup
            Surface(color = Color.White, tonalElevation = 2.dp) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (mediaType == LiveSharedMediaType.DOCUMENT) {
                        item {
                            IconButton(
                                onClick = { onChangePage((media.currentPage - 1).coerceAtLeast(1)) },
                                enabled = media.currentPage > 1,
                                modifier = Modifier.size(34.dp).testTag("media_prev_page_btn")
                            ) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Page", tint = StagePurple)
                            }
                        }
                        item {
                            Surface(color = Color(0xFFF1ECFF), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "${media.currentPage} / $effectiveTotalPages",
                                    color = StagePurple,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        item {
                            IconButton(
                                onClick = { onChangePage((media.currentPage + 1).coerceAtMost(effectiveTotalPages)) },
                                enabled = media.currentPage < effectiveTotalPages,
                                modifier = Modifier.size(34.dp).testTag("media_next_page_btn")
                            ) {
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Next Page", tint = StagePurple)
                            }
                        }
                    }

                    val tools = listOf(
                        LiveAnnotationTool.POINTER to Icons.Filled.NearMe,
                        LiveAnnotationTool.PEN to Icons.Filled.Edit,
                        LiveAnnotationTool.HIGHLIGHTER to Icons.Filled.Highlight,
                        LiveAnnotationTool.UNDERLINE to Icons.Filled.FormatUnderlined,
                        LiveAnnotationTool.CIRCLE to Icons.Filled.RadioButtonUnchecked,
                        LiveAnnotationTool.ARROW to Icons.Filled.NorthEast,
                        LiveAnnotationTool.TEXT to Icons.Filled.TextFields,
                        LiveAnnotationTool.ERASER to Icons.Filled.AutoFixOff
                    )
                    items(tools, key = { it.first.code }) { (tool, icon) ->
                        val active = selectedTool == tool
                        IconButton(
                            onClick = {
                                selectedTool = tool
                                if (tool == LiveAnnotationTool.TEXT && canAnnotate) {
                                    pendingTextAnchor = LiveAnnotationPoint(0.4f, 0.45f)
                                    showTextPrompt = true
                                }
                            },
                            enabled = canAnnotate || tool == LiveAnnotationTool.POINTER,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color(0xFFF1ECFF) else Color.Transparent)
                                .testTag("annotation_tool_${tool.code}")
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = if (isBn) tool.labelBn else tool.labelEn,
                                tint = if (!canAnnotate && tool != LiveAnnotationTool.POINTER) Color(0xFFCBD5E1)
                                else if (active) StagePurple else Color(0xFF475569),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Color dots
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(0xFFEF4444L, 0xFFF59E0BL, 0xFF6D1BFAL, 0xFF10B981L).forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex.toInt()))
                                        .border(
                                            width = if (selectedColorHex == hex) 2.dp else 0.dp,
                                            color = Color.Black,
                                            shape = CircleShape
                                        )
                                        .clickable(enabled = canAnnotate) { selectedColorHex = hex }
                                )
                            }
                        }
                    }

                    item {
                        IconButton(
                            onClick = onUndo,
                            enabled = canAnnotate && allAnnotations.isNotEmpty(),
                            modifier = Modifier.size(34.dp).testTag("annotation_undo_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = Color(0xFF475569), modifier = Modifier.size(18.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = onRedo,
                            enabled = canAnnotate && media.redoStackJson != "[]",
                            modifier = Modifier.size(34.dp).testTag("annotation_redo_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = Color(0xFF475569), modifier = Modifier.size(18.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = onClearAnnotations,
                            enabled = canAnnotate && allAnnotations.isNotEmpty(),
                            modifier = Modifier.size(34.dp).testTag("annotation_clear_btn")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Clear Annotations", tint = StageRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showTextPrompt) {
        AlertDialog(
            onDismissRequest = { showTextPrompt = false },
            title = { Text(if (isBn) "ডকুমেন্টে টেক্সট নোট লিখুন" else "Add Text Note") },
            text = {
                OutlinedTextField(
                    value = draftAnnotationText,
                    onValueChange = { draftAnnotationText = it },
                    placeholder = { Text(if (isBn) "নোট লিখুন..." else "Enter note...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("annotation_text_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (draftAnnotationText.isNotBlank()) {
                            onAddAnnotation(
                                LiveAnnotationItem(
                                    id = "ann_${UUID.randomUUID().toString().take(8)}",
                                    pageNumber = media.currentPage,
                                    tool = LiveAnnotationTool.TEXT,
                                    colorHex = selectedColorHex,
                                    strokeWidthDp = 4f,
                                    points = listOf(pendingTextAnchor),
                                    text = draftAnnotationText.trim()
                                )
                            )
                        }
                        draftAnnotationText = ""
                        showTextPrompt = false
                    },
                    modifier = Modifier.testTag("annotation_text_save_btn")
                ) {
                    Text(if (isBn) "যুক্ত করুন" else "Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTextPrompt = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun SharedPresentationPosterFallback(title: String, subtitle: String, isBn: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF3EEFF))))
            .padding(14.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BrandLogoImage(
                contentDescription = "YOU DVD",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    color = StagePurple,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = Color(0xFF475569),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                val bullets = if (isBn) {
                    listOf("✔ ডকুমেন্ট শেয়ার", "✔ ছবি প্রদর্শন", "✔ ভিডিও চালানো", "✔ সবার সঙ্গে আলোচনা")
                } else {
                    listOf("✔ Document Share", "✔ Image Stage", "✔ Video Sync", "✔ Team Annotation")
                }
                bullets.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { b ->
                            Text(b, color = StageGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveParticipantHorizontalStrip(
    broadcast: LiveBroadcastEntity,
    participants: List<LiveParticipantEntity>,
    currentUserId: String?,
    canManageGuests: Boolean,
    canManageMics: Boolean,
    onToggleMic: (String) -> Unit,
    onRemoveGuest: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = remember(broadcast, participants) {
        val list = participants.filter { it.connectionStatus != "DISCONNECTED" }
        if (list.isNotEmpty()) list
        else listOf(
            LiveParticipantEntity(
                id = "strip_host_${broadcast.id}",
                broadcastId = broadcast.id,
                channelId = broadcast.channelId,
                userId = broadcast.hostUserId,
                channelName = broadcast.channelName,
                role = LiveParticipantRole.HOST.code
            )
        )
    }.take(10)

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_participants_strip"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(active, key = { it.id }) { p ->
            val isSelf = currentUserId != null && p.userId == currentUserId
            val isHostTile = p.role == LiveParticipantRole.HOST.code
            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1F163D)),
                border = BorderStroke(1.2.dp, if (isHostTile) Color(0xFFF59E0B) else StagePurple.copy(alpha = 0.5f)),
                modifier = Modifier
                    .width(92.dp)
                    .height(92.dp)
                    .testTag("strip_participant_${p.channelId}")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(bottom = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ChannelAvatar(name = p.channelName, avatarUri = p.channelAvatar, size = 40.dp)
                    }
                    if (canManageGuests && !isHostTile) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(StageRed.copy(alpha = 0.85f))
                                .clickable { onRemoveGuest(p.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove Guest", tint = Color.White, modifier = Modifier.size(11.dp))
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (isHostTile) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(11.dp))
                        }
                        Text(
                            text = p.channelName,
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (p.isMicOn) StageGreen else StageRed)
                                .clickable(enabled = canManageMics && (isSelf || canManageGuests)) { onToggleMic(p.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (p.isMicOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                                contentDescription = "Mic",
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
