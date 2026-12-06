package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Original custom-drawn YOU DVD Shorts iconography.
 * Designed specifically for YOU DVD without copying YouTube/TikTok vector shapes.
 */
@Composable
fun YouDvdShortsBackButtonBadge(
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .background(Color.Black.copy(alpha = 0.42f), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
    ) {
        Canvas(modifier = Modifier.size(20.dp)) {
            val w = this.size.width
            val h = this.size.height
            val strokeWidth = w * 0.13f
            val path = Path().apply {
                moveTo(w * 0.52f, h * 0.18f)
                lineTo(w * 0.20f, h * 0.50f)
                lineTo(w * 0.52f, h * 0.82f)
            }
            drawPath(
                path = path,
                color = Color.White,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawLine(
                color = Color.White,
                start = Offset(w * 0.22f, h * 0.50f),
                end = Offset(w * 0.84f, h * 0.50f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun YouDvdShortsHeartIcon(
    liked: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp
) {
    val heartColor by animateColorAsState(
        targetValue = if (liked) Color(0xFFE024FF) else Color.White,
        label = "shorts_heart_color"
    )
    val scale by animateFloatAsState(
        targetValue = if (liked) 1.12f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shorts_heart_scale"
    )
    Canvas(modifier = modifier.size(size).scale(scale)) {
        val w = this.size.width
        val h = this.size.height
        val heartPath = Path().apply {
            moveTo(w * 0.50f, h * 0.88f)
            cubicTo(
                w * 0.14f, h * 0.65f,
                w * 0.04f, h * 0.40f,
                w * 0.14f, h * 0.23f
            )
            cubicTo(
                w * 0.23f, h * 0.09f,
                w * 0.42f, h * 0.11f,
                w * 0.50f, h * 0.27f
            )
            cubicTo(
                w * 0.58f, h * 0.11f,
                w * 0.77f, h * 0.09f,
                w * 0.86f, h * 0.23f
            )
            cubicTo(
                w * 0.96f, h * 0.40f,
                w * 0.86f, h * 0.65f,
                w * 0.50f, h * 0.88f
            )
            close()
        }
        // Subtle dark shadow silhouette underneath for contrast against bright video frames
        drawPath(
            path = heartPath,
            color = Color.Black.copy(alpha = 0.28f),
            style = Stroke(width = w * 0.12f, join = StrokeJoin.Round)
        )
        drawPath(path = heartPath, color = heartColor)
        // Subtle YOU DVD diagonal shine highlight on top-left lobe
        drawArc(
            color = Color.White.copy(alpha = if (liked) 0.35f else 0.45f),
            startAngle = 205f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = Offset(w * 0.18f, h * 0.20f),
            size = Size(w * 0.22f, h * 0.22f),
            style = Stroke(width = w * 0.06f, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun YouDvdShortsSaveIcon(
    saved: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val tint by animateColorAsState(
        targetValue = if (saved) Color(0xFF00E5FF) else Color.White,
        label = "shorts_save_color"
    )
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val ribbon = Path().apply {
            moveTo(w * 0.24f, h * 0.12f)
            lineTo(w * 0.76f, h * 0.12f)
            lineTo(w * 0.76f, h * 0.88f)
            lineTo(w * 0.50f, h * 0.69f)
            lineTo(w * 0.24f, h * 0.88f)
            close()
        }
        drawPath(
            path = ribbon,
            color = Color.Black.copy(alpha = 0.28f),
            style = Stroke(width = w * 0.10f, join = StrokeJoin.Round)
        )
        drawPath(path = ribbon, color = tint)
        // Crisp inner YOU DVD accent slit when not saved, check slit when saved
        if (saved) {
            val check = Path().apply {
                moveTo(w * 0.38f, h * 0.42f)
                lineTo(w * 0.47f, h * 0.51f)
                lineTo(w * 0.63f, h * 0.34f)
            }
            drawPath(
                path = check,
                color = Color(0xFF05050A),
                style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        } else {
            drawLine(
                color = Color(0xFF16161C).copy(alpha = 0.45f),
                start = Offset(w * 0.38f, h * 0.33f),
                end = Offset(w * 0.62f, h * 0.33f),
                strokeWidth = w * 0.07f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun YouDvdShortsCommentIcon(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val bubble = Path().apply {
            moveTo(w * 0.18f, h * 0.16f)
            lineTo(w * 0.82f, h * 0.16f)
            quadraticTo(w * 0.92f, h * 0.16f, w * 0.92f, h * 0.28f)
            lineTo(w * 0.92f, h * 0.64f)
            quadraticTo(w * 0.92f, h * 0.76f, w * 0.82f, h * 0.76f)
            lineTo(w * 0.44f, h * 0.76f)
            lineTo(w * 0.24f, h * 0.90f)
            lineTo(w * 0.27f, h * 0.76f)
            lineTo(w * 0.18f, h * 0.76f)
            quadraticTo(w * 0.08f, h * 0.76f, w * 0.08f, h * 0.64f)
            lineTo(w * 0.08f, h * 0.28f)
            quadraticTo(w * 0.08f, h * 0.16f, w * 0.18f, h * 0.16f)
            close()
        }
        drawPath(
            path = bubble,
            color = Color.Black.copy(alpha = 0.26f),
            style = Stroke(width = w * 0.10f, join = StrokeJoin.Round)
        )
        drawPath(path = bubble, color = Color.White)
        // Three compact dark-slate YOU DVD voice dots inside bubble
        val dotY = h * 0.46f
        val dotR = w * 0.058f
        drawCircle(color = Color(0xFF1A1A22), radius = dotR, center = Offset(w * 0.33f, dotY))
        drawCircle(color = Color(0xFF1A1A22), radius = dotR, center = Offset(w * 0.50f, dotY))
        drawCircle(color = Color(0xFF1A1A22), radius = dotR, center = Offset(w * 0.67f, dotY))
    }
}

@Composable
fun YouDvdShortsShareIcon(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val shareArrow = Path().apply {
            moveTo(w * 0.56f, h * 0.14f)
            lineTo(w * 0.92f, h * 0.45f)
            lineTo(w * 0.56f, h * 0.76f)
            lineTo(w * 0.56f, h * 0.56f)
            cubicTo(
                w * 0.30f, h * 0.56f,
                w * 0.17f, h * 0.66f,
                w * 0.10f, h * 0.85f
            )
            cubicTo(
                w * 0.12f, h * 0.48f,
                w * 0.30f, h * 0.32f,
                w * 0.56f, h * 0.32f
            )
            close()
        }
        drawPath(
            path = shareArrow,
            color = Color.Black.copy(alpha = 0.26f),
            style = Stroke(width = w * 0.09f, join = StrokeJoin.Round)
        )
        drawPath(path = shareArrow, color = Color.White)
    }
}

@Composable
fun YouDvdShortsRemixIcon(
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val pad = w * 0.10f
        val ringSize = Size(w - pad * 2f, h - pad * 2f)
        val stroke = Stroke(width = w * 0.12f, cap = StrokeCap.Round)

        if (enabled) {
            // YOU DVD 3-arc neon DVD orbit ring
            drawArc(
                brush = Brush.sweepGradient(listOf(Color(0xFF00E5FF), Color(0xFF2563FF))),
                startAngle = -35f,
                sweepAngle = 105f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = ringSize,
                style = stroke
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(Color(0xFF8B2CFF), Color(0xFFE024FF))),
                startAngle = 92f,
                sweepAngle = 108f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = ringSize,
                style = stroke
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(Color(0xFF2563FF), Color(0xFF00E5FF))),
                startAngle = 222f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = ringSize,
                style = stroke
            )
        } else {
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = ringSize.width / 2f,
                style = stroke
            )
        }

        // Inner crisp play prism unique to YOU DVD
        val prism = Path().apply {
            moveTo(w * 0.43f, h * 0.35f)
            lineTo(w * 0.67f, h * 0.50f)
            lineTo(w * 0.43f, h * 0.65f)
            close()
        }
        drawPath(
            path = prism,
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun YouDvdShortsMoreDotsIcon(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val r = w * 0.088f
        val centers = listOf(h * 0.24f, h * 0.50f, h * 0.76f)
        centers.forEach { y ->
            drawCircle(color = Color.Black.copy(alpha = 0.30f), radius = r * 1.25f, center = Offset(w * 0.50f, y))
            drawCircle(color = Color.White, radius = r, center = Offset(w * 0.50f, y))
        }
    }
}

@Composable
fun YouDvdVerifiedBadge(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawCircle(
            brush = Brush.linearGradient(
                listOf(Color(0xFF38BDF8), Color(0xFF2563EB))
            ),
            radius = w * 0.48f
        )
        val check = Path().apply {
            moveTo(w * 0.28f, h * 0.52f)
            lineTo(w * 0.44f, h * 0.67f)
            lineTo(w * 0.74f, h * 0.35f)
        }
        drawPath(
            path = check,
            color = Color.White,
            style = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun YouDvdAudioDiscWaveIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.12f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.12f, h * 0.38f),
            size = Size(w * 0.12f, h * 0.28f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.34f, h * 0.18f),
            size = Size(w * 0.12f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.56f, h * 0.28f),
            size = Size(w * 0.12f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.78f, h * 0.42f),
            size = Size(w * 0.12f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        // Subtle glow dot
        drawCircle(
            color = Color(0xFFE024FF).copy(alpha = 0.0f),
            radius = stroke
        )
    }
}
