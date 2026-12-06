package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CategoryInterestSlice
import com.example.model.ViewTimeSeriesPoint
import kotlin.math.max

val OwnerNavyBg = Color(0xFF05050A)
val OwnerNavyTopBar = Color(0xFF0A0A14)
val OwnerNavySidebar = Color(0xFF0D0D1A)
val OwnerNavyCard = Color(0xFF131326)
val OwnerNavyCardInner = Color(0xFF0E0E1E)
val OwnerBorderBlue = Color(0xFF31315E)
val OwnerCyanNeon = Color(0xFF00E5FF)
val OwnerBlueNeon = Color(0xFF2563FF)
val OwnerPurpleNeon = Color(0xFF8B2CFF)
val OwnerMagentaNeon = Color(0xFFE024FF)
val OwnerGreenActive = Color(0xFF00C853)
val OwnerRedOff = Color(0xFFFF3B5C)
val OwnerGoldCrown = Color(0xFF00E5FF)
val OwnerTextPrimary = Color(0xFFF2F5FF)
val OwnerTextMuted = Color(0xFFA6B0CE)

val OwnerHeroBannerBrush = Brush.horizontalGradient(
    listOf(Color(0xFF8B2CFF), Color(0xFFE024FF), Color(0xFF2563FF))
)

val OwnerKpiBlueBrush = Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFF2563FF)))
val OwnerKpiGreenBrush = Brush.linearGradient(listOf(Color(0xFF00E676), Color(0xFF00A152)))
val OwnerKpiOrangeBrush = Brush.linearGradient(listOf(Color(0xFFE024FF), Color(0xFF8B2CFF)))
val OwnerKpiPurpleBrush = Brush.linearGradient(listOf(Color(0xFF8B2CFF), Color(0xFF2563FF)))

val OwnerSidebarActiveBrush = Brush.horizontalGradient(
    listOf(Color(0xFF8B2CFF), Color(0xFF2563FF))
)

@Composable
fun OwnerGlowCard(
    modifier: Modifier = Modifier,
    containerColor: Color = OwnerNavyCard,
    borderColor: Color = OwnerBorderBlue,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    Surface(
        modifier = cardModifier,
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun OwnerPillSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onText: String = "চালু",
    offText: String = "বন্ধ",
    tag: String = ""
) {
    val bgColor by animateColorAsState(
        targetValue = if (checked) OwnerGreenActive else OwnerRedOff,
        label = "pill_switch_bg"
    )
    Row(
        modifier = Modifier
            .defaultMinSize(minWidth = 66.dp, minHeight = 32.dp)
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .let { if (tag.isNotBlank()) it.testTag(tag) else it },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        if (checked) {
            Text(
                text = onText,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 6.dp, end = 6.dp)
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
            Text(
                text = offText,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 6.dp, end = 6.dp)
            )
        }
    }
}

@Composable
fun OwnerAiTickBadge(
    allowed: Boolean,
    tag: String = "",
    onClick: (() -> Unit)? = null
) {
    val mod = Modifier
        .size(24.dp)
        .clip(CircleShape)
        .background(if (allowed) OwnerGreenActive else OwnerRedOff)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .let { if (tag.isNotBlank()) it.testTag(tag) else it }
    Box(modifier = mod, contentAlignment = Alignment.Center) {
        Icon(
            imageVector = if (allowed) Icons.Filled.Check else Icons.Filled.Close,
            contentDescription = if (allowed) "Allowed" else "Denied",
            tint = Color.White,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
fun OwnerBezierLineChart(
    points: List<ViewTimeSeriesPoint>,
    modifier: Modifier = Modifier
) {
    val safePoints = if (points.isEmpty()) {
        listOf(
            ViewTimeSeriesPoint("D1", 0, 0),
            ViewTimeSeriesPoint("D2", 0, 0),
            ViewTimeSeriesPoint("D3", 0, 0)
        )
    } else points

    val maxVal = max(1L, safePoints.maxOf { it.views }).toFloat()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth().height(130.dp)) {
            Column(
                modifier = Modifier
                    .width(38.dp)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatCompactOwner(maxVal.toLong()), fontSize = 10.sp, color = OwnerTextMuted)
                Text(formatCompactOwner((maxVal * 0.66f).toLong()), fontSize = 10.sp, color = OwnerTextMuted)
                Text(formatCompactOwner((maxVal * 0.33f).toLong()), fontSize = 10.sp, color = OwnerTextMuted)
                Text("0", fontSize = 10.sp, color = OwnerTextMuted)
            }
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 6.dp, horizontal = 4.dp)
            ) {
                val w = size.width
                val h = size.height
                val gridColor = Color(0xFF1F3260)

                // Horizontal & vertical grid lines
                for (i in 0..3) {
                    val y = h * (i / 3f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }
                val count = safePoints.size
                val stepX = if (count > 1) w / (count - 1).toFloat() else w

                val coords = safePoints.mapIndexed { idx, pt ->
                    val x = if (count == 1) w / 2f else idx * stepX
                    val ratio = (pt.views.toFloat() / maxVal).coerceIn(0f, 1f)
                    val y = h - (ratio * (h * 0.88f)) - (h * 0.04f)
                    drawLine(gridColor.copy(alpha = 0.45f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                    Offset(x, y)
                }

                if (coords.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.size - 1) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }
                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, h)
                        lineTo(coords.first().x, h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(OwnerCyanNeon.copy(alpha = 0.34f), Color.Transparent)
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = OwnerCyanNeon,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                coords.forEach { pt ->
                    drawCircle(color = OwnerCyanNeon.copy(alpha = 0.35f), radius = 11f, center = pt)
                    drawCircle(color = OwnerCyanNeon, radius = 6f, center = pt)
                    drawCircle(color = Color.White, radius = 2.6f, center = pt)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 38.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            safePoints.forEach { pt ->
                Text(pt.label, fontSize = 10.sp, color = OwnerTextMuted, maxLines = 1)
            }
        }
    }
}

@Composable
fun OwnerCategoryDonutChart(
    slices: List<CategoryInterestSlice>,
    modifier: Modifier = Modifier
) {
    val nonZero = slices.filter { it.views > 0L }
    val display = if (nonZero.isNotEmpty()) nonZero else slices.take(5)
    val total = max(1L, display.sumOf { it.views }).toFloat()

    Canvas(modifier = modifier.size(108.dp)) {
        val stroke = size.width * 0.42f
        if (nonZero.isEmpty()) {
            val defaultColors = listOf(0xFF00D2FFL, 0xFFFF9F00L, 0xFF10E070L, 0xFFB84DFFL, 0xFF94A3B8L)
            val sweep = 360f / defaultColors.size
            defaultColors.forEachIndexed { idx, hex ->
                drawArc(
                    color = Color(hex).copy(alpha = 0.65f),
                    startAngle = -90f + idx * sweep,
                    sweepAngle = sweep - 2f,
                    useCenter = true,
                    size = Size(size.width, size.height)
                )
            }
        } else {
            var start = -90f
            nonZero.forEach { slice ->
                val sweep = (slice.views.toFloat() / total) * 360f
                drawArc(
                    color = Color(slice.colorHex),
                    startAngle = start,
                    sweepAngle = sweep.coerceAtLeast(2f),
                    useCenter = true,
                    size = Size(size.width, size.height)
                )
                start += sweep
            }
        }
        drawCircle(
            color = OwnerNavyCard,
            radius = (size.minDimension - stroke * 1.45f) / 2f
        )
    }
}

@Composable
fun OwnerMiniGreenBarGraphic(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 56.dp, height = 52.dp)) {
        val barW = size.width / 4.2f
        val heights = listOf(0.45f, 0.72f, 1.0f)
        heights.forEachIndexed { idx, ratio ->
            val left = idx * (barW * 1.35f)
            val barH = size.height * ratio
            drawRoundRect(
                color = OwnerGreenActive.copy(alpha = 0.65f + (idx * 0.17f)),
                topLeft = Offset(left, size.height - barH),
                size = Size(barW, barH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
            )
        }
    }
}

fun formatCompactOwner(value: Long): String = when {
    value >= 1_000_000L -> "${"%.1f".format(value / 1_000_000.0)}M"
    value >= 1_000L -> "${"%.1f".format(value / 1_000.0)}K"
    else -> value.toString()
}

fun formatRelativeTimeOwner(timestampMs: Long, isBn: Boolean): String {
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(1L)
    return when {
        diffSec < 60L -> if (isBn) "${diffSec}s আগে" else "${diffSec}s ago"
        diffSec < 3600L -> "${diffSec / 60L}m"
        diffSec < 86400L -> "${diffSec / 3600L}h"
        else -> "${diffSec / 86400L}d"
    }
}
