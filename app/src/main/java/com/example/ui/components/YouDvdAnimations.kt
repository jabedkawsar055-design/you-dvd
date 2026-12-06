package com.example.ui.components

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.animation.CountryEventMediaType
import com.example.animation.SupportedCountryCatalog
import com.example.data.local.CountryAnimationEventEntity
import com.example.model.YouDvdAnimationStyle
import com.example.ui.theme.BrandDeepBlack
import com.example.ui.theme.BrandElectricBlue
import com.example.ui.theme.BrandNeonCyan
import com.example.ui.theme.BrandNeonMagenta
import com.example.ui.theme.BrandSilverWhite
import com.example.ui.theme.BrandVibrantPurple
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val SmoothEase = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

/**
 * Official YOU DVD Film Reel & Play Button Logo Reveal Animation.
 * Sequence:
 * 1. Deep Black splash canvas -> rounded neon border + Silver-White 3D Play Button reveal
 * 2. Silver-White Film Reel Ribbon rotates & forms smoothly around the Play Button (no flashes/sparkles/flares)
 * 3. Film Reel finishes rotation and settles cleanly into the official unstretched YOU DVD emblem artwork
 * 4. "YOU DVD" text smoothly slides/fades in from below ("YOU" Silver White, "DVD" Purple-Magenta) and stays steady.
 */
@Composable
fun YouDvdLogoAnimationOverlay(
    style: YouDvdAnimationStyle = YouDvdAnimationStyle.ENERGY_ORBIT,
    durationMs: Int = 2400,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    customLogoUri: String = LocalYouDvdCustomLogoUri.current,
    showLogoEmblem: Boolean = true
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(style, durationMs) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs.coerceIn(700, 6000),
                easing = LinearEasing
            )
        )
        onFinished()
    }

    val t = progress.value

    // Phase 1 (0.00 -> 0.22): Play Button appears cleanly on Deep Black splash background
    val playReveal = SmoothEase.transform((t / 0.22f).coerceIn(0f, 1f))

    // Phase 2 (0.16 -> 0.64): Film Reel Ribbon rotates smoothly & forms around Play Button
    val reelSweepProgress = SmoothEase.transform(((t - 0.16f) / 0.44f).coerceIn(0f, 1f))
    val reelSettleSpinDeg = when (style) {
        YouDvdAnimationStyle.ENERGY_ORBIT -> (1f - reelSweepProgress) * 180f
        YouDvdAnimationStyle.NEON_PULSE -> (1f - reelSweepProgress) * 210f
        YouDvdAnimationStyle.CINEMA_GLOW -> (1f - reelSweepProgress) * 150f
    }

    // Phase 3 (0.58 -> 0.78): Film Reel rotation completes & settles cleanly into official artwork
    val emblemSettle = FastOutSlowInEasing.transform(((t - 0.56f) / 0.20f).coerceIn(0f, 1f))
    val wordmarkReveal = SmoothEase.transform(((t - 0.64f) / 0.20f).coerceIn(0f, 1f))

    // Final Phase (0.84 -> 1.00): Logo & YOU DVD text remain crisp and steady, then fade smoothly at exit
    val exitAlpha = if (t > 0.93f) ((1f - t) / 0.07f).coerceIn(0f, 1f) else 1f

    val borderPrimary = when (style) {
        YouDvdAnimationStyle.ENERGY_ORBIT -> BrandElectricBlue
        YouDvdAnimationStyle.NEON_PULSE -> BrandNeonCyan
        YouDvdAnimationStyle.CINEMA_GLOW -> BrandVibrantPurple
    }
    val borderSecondary = BrandNeonMagenta

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BrandDeepBlack.copy(alpha = exitAlpha))
            .testTag("youdvd_animation_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .alpha(exitAlpha)
        ) {
            Box(
                modifier = Modifier.size(204.dp),
                contentAlignment = Alignment.Center
            ) {
                // Vector stage for Phase 1 & Phase 2: Play Button + Silver-White Film Reel Ribbon formation
                val vectorStageAlpha = (1f - emblemSettle).coerceIn(0f, 1f)
                if (vectorStageAlpha > 0.01f) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(vectorStageAlpha)
                    ) {
                        val w = size.width
                        val h = size.height
                        val minDim = minOf(w, h)
                        val center = Offset(w / 2f, h / 2f)

                        // Deep Black inner icon card with subtle Purple-Blue-Magenta rounded frame (matches approved icon)
                        val cardSize = minDim * (0.86f + 0.08f * playReveal)
                        val cardLeft = center.x - cardSize / 2f
                        val cardTop = center.y - cardSize / 2f
                        val cornerR = cardSize * 0.22f

                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0xFF0A102B), Color(0xFF140826), Color(0xFF07070E))
                            ),
                            topLeft = Offset(cardLeft, cardTop),
                            size = Size(cardSize, cardSize),
                            cornerRadius = CornerRadius(cornerR, cornerR),
                            alpha = playReveal
                        )
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                listOf(BrandNeonCyan, borderPrimary, BrandVibrantPurple, borderSecondary)
                            ),
                            topLeft = Offset(cardLeft, cardTop),
                            size = Size(cardSize, cardSize),
                            cornerRadius = CornerRadius(cornerR, cornerR),
                            style = Stroke(width = minDim * 0.022f),
                            alpha = playReveal
                        )

                        // Back half of Silver-White Film Reel Ribbon passing smoothly behind top of Play Button
                        if (reelSweepProgress > 0.01f) {
                            rotate(degrees = -16f - reelSettleSpinDeg * 0.25f, pivot = center) {
                                val rx = cardSize * 0.42f
                                val ry = cardSize * 0.19f
                                val ribbonBandW = cardSize * 0.095f
                                val backSweep = (180f * reelSweepProgress).coerceIn(0f, 180f)
                                drawArc(
                                    brush = Brush.horizontalGradient(
                                        listOf(Color(0xFFCBD5E1), BrandSilverWhite, Color(0xFFDCE4F4))
                                    ),
                                    startAngle = 180f,
                                    sweepAngle = backSweep,
                                    useCenter = false,
                                    topLeft = Offset(center.x - rx, center.y - ry),
                                    size = Size(rx * 2f, ry * 2f),
                                    style = Stroke(width = ribbonBandW, cap = StrokeCap.Round),
                                    alpha = (reelSweepProgress * 1.25f).coerceIn(0f, 1f)
                                )
                                // Film perforation holes on back arc
                                val holesCount = 8
                                for (i in 0 until holesCount) {
                                    val frac = i.toFloat() / holesCount.toFloat()
                                    if (frac <= reelSweepProgress) {
                                        val deg = 192.0 + frac * 156.0
                                        val rad = deg * PI / 180.0
                                        val hx = center.x + (rx * cos(rad)).toFloat()
                                        val hy = center.y + (ry * sin(rad)).toFloat()
                                        val holeSize = ribbonBandW * 0.48f
                                        drawRoundRect(
                                            color = BrandDeepBlack,
                                            topLeft = Offset(hx - holeSize / 2f, hy - holeSize / 2f),
                                            size = Size(holeSize, holeSize),
                                            cornerRadius = CornerRadius(2f, 2f)
                                        )
                                    }
                                }
                            }
                        }

                        // Step 1: Center 3D Rounded Play Button (Purple-Magenta rim + crisp Silver-White center)
                        val playScale = 0.78f + 0.22f * playReveal
                        val outerR = cardSize * 0.21f * playScale
                        val outerPath = Path().apply {
                            moveTo(center.x - outerR * 0.72f, center.y - outerR * 0.92f)
                            lineTo(center.x + outerR * 1.04f, center.y)
                            lineTo(center.x - outerR * 0.72f, center.y + outerR * 0.92f)
                            close()
                        }
                        drawPath(
                            path = outerPath,
                            brush = Brush.linearGradient(listOf(BrandElectricBlue, BrandVibrantPurple, BrandNeonMagenta)),
                            style = Stroke(width = cardSize * 0.085f, join = StrokeJoin.Round),
                            alpha = playReveal
                        )
                        drawPath(
                            path = outerPath,
                            brush = Brush.verticalGradient(listOf(Color.White, BrandSilverWhite, Color(0xFFD5DDF0))),
                            alpha = playReveal
                        )

                        // Front half of Silver-White Film Reel Ribbon wrapping smoothly across foreground
                        if (reelSweepProgress > 0.15f) {
                            val frontProgress = ((reelSweepProgress - 0.15f) / 0.85f).coerceIn(0f, 1f)
                            rotate(degrees = -16f + reelSettleSpinDeg * 0.25f, pivot = center) {
                                val rx = cardSize * 0.42f
                                val ry = cardSize * 0.19f
                                val ribbonBandW = cardSize * 0.105f
                                val frontSweep = (180f * frontProgress).coerceIn(0f, 180f)
                                drawArc(
                                    brush = Brush.horizontalGradient(
                                        listOf(Color(0xFFE2E8F5), Color.White, Color(0xFFD4DDEE))
                                    ),
                                    startAngle = 0f,
                                    sweepAngle = frontSweep,
                                    useCenter = false,
                                    topLeft = Offset(center.x - rx, center.y - ry),
                                    size = Size(rx * 2f, ry * 2f),
                                    style = Stroke(width = ribbonBandW, cap = StrokeCap.Round),
                                    alpha = frontProgress
                                )
                                // Crisp dark sprocket holes on front film reel arc
                                val holesCount = 8
                                for (i in 0 until holesCount) {
                                    val frac = i.toFloat() / holesCount.toFloat()
                                    if (frac <= frontProgress) {
                                        val deg = 12.0 + frac * 156.0
                                        val rad = deg * PI / 180.0
                                        val hx = center.x + (rx * cos(rad)).toFloat()
                                        val hy = center.y + (ry * sin(rad)).toFloat()
                                        val holeSize = ribbonBandW * 0.50f
                                        drawRoundRect(
                                            color = BrandDeepBlack,
                                            topLeft = Offset(hx - holeSize / 2f, hy - holeSize / 2f),
                                            size = Size(holeSize, holeSize),
                                            cornerRadius = CornerRadius(2f, 2f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Step 3: Settle cleanly into exact unstretched official or custom YOU DVD Logo artwork
                if (emblemSettle > 0.01f && showLogoEmblem) {
                    BrandLogoImage(
                        customLogoUri = customLogoUri,
                        contentDescription = stringResource(id = R.string.cd_tubox_logo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(192.dp)
                            .clip(RoundedCornerShape(42.dp))
                            .graphicsLayer {
                                val s = 0.96f + 0.04f * emblemSettle
                                scaleX = s
                                scaleY = s
                                alpha = emblemSettle
                            }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Step 3 & 4: "YOU DVD" smooth slide-up reveal from below ("YOU" Silver White, "DVD" Purple-Magenta)
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = BrandSilverWhite,
                            fontWeight = FontWeight.Black
                        )
                    ) {
                        append("YOU ")
                    }
                    withStyle(
                        SpanStyle(
                            color = BrandNeonMagenta,
                            fontWeight = FontWeight.Black
                        )
                    ) {
                        append("DVD")
                    }
                },
                style = TextStyle(
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.5.sp
                ),
                modifier = Modifier.graphicsLayer {
                    alpha = wordmarkReveal
                    translationY = (1f - wordmarkReveal) * 28f
                }
            )
        }
    }
}

/**
 * Reusable gate for Admin Panel & Owner Admin Panel:
 * Whenever [triggerKey] changes (entering a panel or tapping a setting tab/section) and [enabled] is true,
 * plays [YouDvdLogoAnimationOverlay] cleanly over [durationMs] and then shows [content] without loops.
 */
@Composable
fun AdminSettingAnimationGate(
    triggerKey: Any,
    enabled: Boolean,
    style: YouDvdAnimationStyle,
    durationMs: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var playingKey by remember { mutableStateOf<Any?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    LaunchedEffect(triggerKey, enabled) {
        if (enabled) {
            playingKey = triggerKey
            isPlaying = true
        } else {
            isPlaying = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        content()
        if (enabled && isPlaying && playingKey == triggerKey) {
            key(triggerKey) {
                YouDvdLogoAnimationOverlay(
                    style = style,
                    durationMs = durationMs,
                    onFinished = { isPlaying = false }
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun BrandAnimationMediaStage(
    mediaUri: String,
    mediaType: CountryEventMediaType,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    when (mediaType) {
        CountryEventMediaType.VIDEO -> {
            val playerHolder = remember(mediaUri) {
                runCatching {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(Uri.parse(mediaUri)))
                        repeatMode = Player.REPEAT_MODE_ONE
                        volume = 0f
                        playWhenReady = true
                        prepare()
                    }
                }.getOrNull()
            }
            if (playerHolder != null) {
                DisposableEffect(playerHolder) {
                    onDispose {
                        runCatching { playerHolder.release() }
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            player = playerHolder
                        }
                    },
                    update = { it.player = playerHolder },
                    modifier = modifier
                )
            } else {
                AsyncImage(
                    model = mediaUri,
                    contentDescription = contentDescription,
                    placeholder = painterResource(id = R.drawable.youdvd_logo),
                    error = painterResource(id = R.drawable.youdvd_logo),
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                )
            }
        }

        CountryEventMediaType.GIF -> {
            val animatedDrawable = remember(mediaUri) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching {
                        val parsed = Uri.parse(mediaUri)
                        val source = if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
                            ImageDecoder.createSource(File(parsed.path!!))
                        } else {
                            ImageDecoder.createSource(context.contentResolver, parsed)
                        }
                        ImageDecoder.decodeDrawable(source) as? AnimatedImageDrawable
                    }.getOrNull()
                } else null
            }
            if (animatedDrawable != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            setImageDrawable(animatedDrawable)
                            animatedDrawable.start()
                        }
                    },
                    update = { iv ->
                        iv.setImageDrawable(animatedDrawable)
                        if (!animatedDrawable.isRunning) animatedDrawable.start()
                    },
                    modifier = modifier
                )
            } else {
                AsyncImage(
                    model = mediaUri,
                    contentDescription = contentDescription,
                    placeholder = painterResource(id = R.drawable.youdvd_logo),
                    error = painterResource(id = R.drawable.youdvd_logo),
                    contentScale = ContentScale.Crop,
                    modifier = modifier
                )
            }
        }

        CountryEventMediaType.IMAGE -> {
            AsyncImage(
                model = mediaUri,
                contentDescription = contentDescription,
                placeholder = painterResource(id = R.drawable.youdvd_logo),
                error = painterResource(id = R.drawable.youdvd_logo),
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
    }
}

/**
 * Full-screen overlay for Owner's uploaded custom animation (GIF/MP4/PNG/JPG/WEBP).
 */
@Composable
fun CustomUploadedAnimationOverlay(
    mediaUri: String,
    mediaType: CountryEventMediaType,
    durationMs: Int = 2400,
    customLogoUri: String = LocalYouDvdCustomLogoUri.current,
    showLogoEmblem: Boolean = true,
    isBn: Boolean = false,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(mediaUri, durationMs) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs.coerceIn(1000, 6000),
                easing = LinearEasing
            )
        )
        onFinished()
    }
    val t = progress.value
    val enterScale = 0.92f + 0.08f * SmoothEase.transform((t / 0.35f).coerceIn(0f, 1f))
    val exitAlpha = if (t > 0.92f) ((1f - t) / 0.08f).coerceIn(0f, 1f) else 1f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BrandDeepBlack.copy(alpha = exitAlpha))
            .testTag("youdvd_custom_animation_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .alpha(exitAlpha)
        ) {
            Surface(
                color = Color(0xFF0E1733),
                border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(BrandNeonCyan, BrandVibrantPurple, BrandNeonMagenta))),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .graphicsLayer {
                        scaleX = enterScale
                        scaleY = enterScale
                    }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    BrandAnimationMediaStage(
                        mediaUri = mediaUri,
                        mediaType = mediaType,
                        contentDescription = "YOU DVD Custom Animation",
                        modifier = Modifier.fillMaxSize()
                    )
                    if (showLogoEmblem) {
                        BrandLogoImage(
                            customLogoUri = customLogoUri,
                            contentDescription = "YOU DVD",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = BrandSilverWhite, fontWeight = FontWeight.Black)) { append("YOU ") }
                    withStyle(SpanStyle(color = BrandNeonMagenta, fontWeight = FontWeight.Black)) { append("DVD") }
                },
                fontSize = 26.sp
            )
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onFinished,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = BrandSilverWhite, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "এড়িয়ে যান" else "Skip", color = BrandSilverWhite)
            }
        }
    }
}

/**
 * Full-screen Country-Based Special Event Animation Overlay.
 * Supports JPG/PNG images, animated GIFs (via ImageDecoder on API 28+), and MP4 videos (via Media3 ExoPlayer).
 */
@Composable
fun CountryEventAnimationOverlay(
    event: CountryAnimationEventEntity,
    durationMs: Int = 2400,
    isBn: Boolean = false,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    val countrySpec = remember(event.countryCode) { SupportedCountryCatalog.findByCode(event.countryCode) }
    val resolvedMediaType = remember(event.mediaUri, event.mediaType) {
        CountryEventMediaType.fromCode(event.mediaType.ifBlank { CountryEventMediaType.detect(event.mediaUri).code })
    }

    LaunchedEffect(event.id, durationMs) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs.coerceIn(1000, 6000),
                easing = LinearEasing
            )
        )
        onFinished()
    }

    val t = progress.value
    val enterScale = 0.92f + 0.08f * SmoothEase.transform((t / 0.35f).coerceIn(0f, 1f))
    val exitAlpha = if (t > 0.92f) ((1f - t) / 0.08f).coerceIn(0f, 1f) else 1f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BrandDeepBlack.copy(alpha = exitAlpha))
            .testTag("youdvd_country_animation_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .alpha(exitAlpha)
        ) {
            Surface(
                color = Color(0xFF0E1733),
                border = BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(BrandNeonCyan, BrandVibrantPurple, BrandNeonMagenta))),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .graphicsLayer {
                        scaleX = enterScale
                        scaleY = enterScale
                    }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    BrandAnimationMediaStage(
                        mediaUri = event.mediaUri,
                        mediaType = resolvedMediaType,
                        contentDescription = event.eventName,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (event.eventLogoUri.isNotBlank()) {
                        BrandLogoImage(
                            customLogoUri = event.eventLogoUri,
                            contentDescription = event.eventName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }

                    // Top country + media pill overlay
                    Surface(
                        color = BrandDeepBlack.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "${countrySpec.flagEmoji} ${countrySpec.displayName(isBn)} • ${resolvedMediaType.badgeLabel}",
                            color = BrandNeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = event.eventName,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = BrandSilverWhite, fontWeight = FontWeight.Black)) {
                        append("YOU ")
                    }
                    withStyle(SpanStyle(color = BrandNeonMagenta, fontWeight = FontWeight.Black)) {
                        append("DVD")
                    }
                    withStyle(SpanStyle(color = BrandNeonCyan, fontWeight = FontWeight.SemiBold)) {
                        append(" • ${countrySpec.flagEmoji} ${countrySpec.displayName(isBn)}")
                    }
                },
                fontSize = 15.sp
            )

            Spacer(Modifier.height(12.dp))

            TextButton(
                onClick = onFinished,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("country_animation_skip_btn")
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = BrandSilverWhite, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isBn) "এড়িয়ে যান" else "Skip", color = BrandSilverWhite)
            }
        }
    }
}

