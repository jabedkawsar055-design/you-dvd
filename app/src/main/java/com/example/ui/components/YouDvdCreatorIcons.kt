package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrandDeepBlack
import com.example.ui.theme.BrandElectricBlue
import com.example.ui.theme.BrandNeonCyan
import com.example.ui.theme.BrandNeonMagenta
import com.example.ui.theme.BrandSilverWhite
import com.example.ui.theme.BrandVibrantPurple

/**
 * Custom YOU DVD concentric glowing shutter button (never a generic third-party button).
 */
@Composable
fun YouDvdShutterButton(
    isRecording: Boolean,
    isPaused: Boolean,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 78.dp
) {
    val pulseTransition = rememberInfiniteTransition(label = "youdvd_shutter_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(720),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shutter_scale"
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .semantics { contentDescription = contentDesc }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val radius = this.size.minDimension / 2f
            val ringSweep = Brush.sweepGradient(
                listOf(BrandVibrantPurple, BrandNeonMagenta, BrandNeonCyan, BrandElectricBlue, BrandVibrantPurple)
            )
            // Outer orbital reel ring
            drawCircle(
                brush = ringSweep,
                radius = radius - 3.dp.toPx(),
                style = Stroke(width = if (isRecording && !isPaused) 4.5.dp.toPx() else 3.dp.toPx())
            )
            // Inner dark rim
            drawCircle(
                color = BrandDeepBlack.copy(alpha = 0.85f),
                radius = radius - 7.dp.toPx()
            )

            val coreRadius = (radius - 12.dp.toPx()) * if (isRecording && !isPaused) pulseScale else 1f
            if (!isRecording) {
                // Idle: Glowing YOU DVD Purple->Magenta core with mini film play accent
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(BrandNeonMagenta, BrandVibrantPurple)
                    ),
                    radius = coreRadius
                )
                val triPath = Path().apply {
                    val r = coreRadius * 0.42f
                    moveTo(center.x - r * 0.45f, center.y - r * 0.72f)
                    lineTo(center.x + r * 0.85f, center.y)
                    lineTo(center.x - r * 0.45f, center.y + r * 0.72f)
                    close()
                }
                drawPath(triPath, color = BrandSilverWhite)
            } else if (isPaused) {
                // Paused: Cyan highlight core with play-resume triangle
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(BrandNeonCyan, BrandElectricBlue)
                    ),
                    radius = coreRadius
                )
                val triPath = Path().apply {
                    val r = coreRadius * 0.42f
                    moveTo(center.x - r * 0.45f, center.y - r * 0.72f)
                    lineTo(center.x + r * 0.85f, center.y)
                    lineTo(center.x - r * 0.45f, center.y + r * 0.72f)
                    close()
                }
                drawPath(triPath, color = BrandDeepBlack)
            } else {
                // Active recording: Rounded stop square inside magenta/red ring
                drawCircle(
                    color = Color(0xFF280B2E),
                    radius = coreRadius
                )
                val sqSize = coreRadius * 0.82f
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(BrandNeonMagenta, BrandNeonCyan)),
                    topLeft = Offset(center.x - sqSize / 2f, center.y - sqSize / 2f),
                    size = Size(sqSize, sqSize),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
    }
}

enum class HubCreationEmblemType {
    LONG_VIDEO,
    SHORT_VIDEO,
    LIVE_STREAM
}

@Composable
fun YouDvdCreationTypeEmblem(
    type: HubCreationEmblemType,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    when (type) {
                        HubCreationEmblemType.LONG_VIDEO -> listOf(BrandElectricBlue.copy(alpha = 0.25f), BrandVibrantPurple.copy(alpha = 0.35f))
                        HubCreationEmblemType.SHORT_VIDEO -> listOf(BrandVibrantPurple.copy(alpha = 0.35f), BrandNeonMagenta.copy(alpha = 0.35f))
                        HubCreationEmblemType.LIVE_STREAM -> listOf(BrandNeonCyan.copy(alpha = 0.22f), BrandElectricBlue.copy(alpha = 0.35f))
                    }
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    when (type) {
                        HubCreationEmblemType.LONG_VIDEO -> listOf(BrandElectricBlue, BrandNeonCyan)
                        HubCreationEmblemType.SHORT_VIDEO -> listOf(BrandNeonMagenta, BrandVibrantPurple)
                        HubCreationEmblemType.LIVE_STREAM -> listOf(BrandNeonCyan, BrandNeonMagenta)
                    }
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            val w = this.size.width
            val h = this.size.height
            when (type) {
                HubCreationEmblemType.LONG_VIDEO -> {
                    // 16:9 cinema frame + play triangle
                    drawRoundRect(
                        color = BrandSilverWhite,
                        topLeft = Offset(w * 0.06f, h * 0.2f),
                        size = Size(w * 0.88f, h * 0.6f),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    val p = Path().apply {
                        moveTo(w * 0.41f, h * 0.35f)
                        lineTo(w * 0.66f, h * 0.50f)
                        lineTo(w * 0.41f, h * 0.65f)
                        close()
                    }
                    drawPath(p, color = BrandNeonCyan)
                }
                HubCreationEmblemType.SHORT_VIDEO -> {
                    // 9:16 vertical reel + neon lightning play accent
                    drawRoundRect(
                        color = BrandSilverWhite,
                        topLeft = Offset(w * 0.24f, h * 0.06f),
                        size = Size(w * 0.52f, h * 0.88f),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    val p = Path().apply {
                        moveTo(w * 0.43f, h * 0.36f)
                        lineTo(w * 0.62f, h * 0.50f)
                        lineTo(w * 0.43f, h * 0.64f)
                        close()
                    }
                    drawPath(p, color = BrandNeonMagenta)
                }
                HubCreationEmblemType.LIVE_STREAM -> {
                    // Broadcast center dot + dual radio arcs
                    drawCircle(
                        color = BrandNeonCyan,
                        radius = w * 0.13f,
                        center = Offset(w / 2f, h / 2f)
                    )
                    drawArc(
                        color = BrandSilverWhite,
                        startAngle = -45f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(w * 0.16f, h * 0.16f),
                        size = Size(w * 0.68f, h * 0.68f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = BrandNeonMagenta,
                        startAngle = 135f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(w * 0.16f, h * 0.16f),
                        size = Size(w * 0.68f, h * 0.68f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = BrandNeonCyan,
                        startAngle = -55f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(w * 0.04f, h * 0.04f),
                        size = Size(w * 0.92f, h * 0.92f),
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = BrandNeonCyan,
                        startAngle = 125f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(w * 0.04f, h * 0.04f),
                        size = Size(w * 0.92f, h * 0.92f),
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
