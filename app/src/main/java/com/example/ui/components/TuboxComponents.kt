package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.annotation.OptIn
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.VideoEntity
import com.example.localization.TuboxUiStrings
import com.example.model.ContentType
import com.example.model.VideoFilterPreset
import com.example.ui.theme.*
import kotlinx.coroutines.delay

val LocalYouDvdCustomLogoUri = compositionLocalOf { "" }
val LocalYouDvdStudioLogoEnabled = compositionLocalOf { true }

@Composable
fun BrandLogoImage(
    modifier: Modifier = Modifier,
    customLogoUri: String = LocalYouDvdCustomLogoUri.current,
    contentDescription: String? = stringResource(id = R.string.cd_tubox_logo),
    contentScale: ContentScale = ContentScale.Fit
) {
    if (customLogoUri.isNotBlank()) {
        AsyncImage(
            model = customLogoUri,
            contentDescription = contentDescription,
            placeholder = painterResource(id = R.drawable.youdvd_logo),
            error = painterResource(id = R.drawable.youdvd_logo),
            fallback = painterResource(id = R.drawable.youdvd_logo),
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.youdvd_logo),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

@Composable
fun TuboxBrandMark(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onDarkHeader: Boolean = false,
    customLogoUri: String = LocalYouDvdCustomLogoUri.current,
    showLogo: Boolean = true,
    animateLogo: Boolean = false
) {
    val logoScale = if (animateLogo) {
        val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "brand_logo_pulse")
        infiniteTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.07f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(1600),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
            ),
            label = "logo_scale"
        ).value
    } else {
        1.0f
    }
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val tightCompact = compact && constraints.hasBoundedWidth && maxWidth < 126.dp
        val logoSize = when {
            !compact -> 38.dp
            tightCompact -> 26.dp
            else -> 30.dp
        }
        val gap = when {
            !compact -> 10.dp
            tightCompact -> 6.dp
            else -> 8.dp
        }
        val textStyle = when {
            !compact -> MaterialTheme.typography.headlineMedium
            tightCompact -> MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp)
            else -> MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            if (showLogo) {
                BrandLogoImage(
                    customLogoUri = customLogoUri,
                    contentDescription = stringResource(id = R.string.cd_tubox_logo),
                    modifier = Modifier
                        .size(logoSize)
                        .clip(RoundedCornerShape(8.dp))
                        .graphicsLayer {
                            scaleX = logoScale
                            scaleY = logoScale
                        },
                    contentScale = ContentScale.Fit
                )
            }
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = if (onDarkHeader) Color.White else MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.ExtraBold
                        )
                    ) {
                        append("YOU ")
                    }
                    withStyle(
                        SpanStyle(
                            color = if (onDarkHeader) Color(0xFFEAEFFF) else MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Black
                        )
                    ) {
                        append("DVD")
                    }
                },
                style = textStyle,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible
            )
        }
    }
}

@Composable
fun ChannelAvatar(
    name: String,
    avatarUri: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "T"
    if (avatarUri.isNotBlank()) {
        AsyncImage(
            model = avatarUri,
            contentDescription = stringResource(id = R.string.cd_channel_avatar),
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(BrandElectricBlue, BrandVibrantPurple, BrandNeonMagenta)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun TuboxVideoCard(
    video: VideoEntity,
    channel: ChannelEntity?,
    isSubscribed: Boolean,
    strings: TuboxUiStrings,
    onWatchClick: () -> Unit,
    onSubscribeClick: () -> Unit,
    onChannelClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_card_${video.id}")
            .clickable(onClick = onWatchClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clickable(onClick = onWatchClick)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0A0D22),
                                Color(0xFF230B47),
                                Color(0xFF05050A)
                            )
                        )
                    )
                    .testTag("video_thumbnail_${video.id}")
            ) {
                val thumb = video.thumbnailUri
                if (thumb.isNotBlank()) {
                    AsyncImage(
                        model = thumb,
                        contentDescription = stringResource(id = R.string.cd_video_thumbnail),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.68f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = video.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }

                // Duration bottom-right
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.78f)
                ) {
                    Text(
                        text = formatDuration(video.durationSeconds),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChannelAvatar(
                        name = channel?.name ?: "YOU DVD",
                        avatarUri = channel?.avatarUri ?: "",
                        size = 34.dp,
                        modifier = Modifier.clickable(onClick = onChannelClick)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = channel?.name ?: "Creator",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clickable(onClick = onChannelClick)
                            )
                            // Subscribe button directly beside channel name
                            FilledTonalButton(
                                onClick = onSubscribeClick,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .height(32.dp)
                                    .defaultMinSize(minHeight = 32.dp)
                                    .testTag("subscribe_btn_${video.channelId}"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (isSubscribed) {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    } else {
                                        BrandVibrantPurple
                                    },
                                    contentColor = if (isSubscribed) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        Color.White
                                    }
                                )
                            ) {
                                Text(
                                    text = if (isSubscribed) strings.subscribed else strings.subscribe,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "${formatCompactCount(video.views)} ${strings.viewsLabel} • ${formatCompactCount((channel?.subscriberCount ?: 0).toLong())} ${strings.subscribersLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

fun resolveAdaptiveMaxVideoHeightPx(
    context: Context,
    dataSaverEnabled: Boolean,
    limitMobileDataQuality: Boolean
): Int {
    if (dataSaverEnabled) return 480
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return Int.MAX_VALUE
    val network = cm.activeNetwork ?: return 480
    val caps = cm.getNetworkCapabilities(network) ?: return 480
    val downstreamKbps = caps.linkDownstreamBandwidthKbps
    val isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    return when {
        downstreamKbps in 1..1_500 -> 480
        limitMobileDataQuality && isMetered -> 720
        else -> Int.MAX_VALUE
    }
}

@OptIn(UnstableApi::class)
@Composable
fun TuboxMedia3Player(
    mediaUri: String,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true,
    useController: Boolean = true,
    repeatOne: Boolean = false,
    trimStartSeconds: Long = 0L,
    trimEndSeconds: Long = 0L,
    cutStartSeconds: Long = 0L,
    cutEndSeconds: Long = 0L,
    muteAudio: Boolean = false,
    filterPreset: VideoFilterPreset = VideoFilterPreset.ORIGINAL,
    textOverlaySpec: String = "",
    showPreRollAd: Boolean = false,
    adSkipSeconds: Int = 5,
    isAdSkippable: Boolean = true,
    adDurationSeconds: Int = 15,
    activeAdCompany: String? = null,
    activeAdTitle: String? = null,
    activeAdMediaUri: String? = null,
    onAdImpression: () -> Unit = {},
    onAdSkipped: () -> Unit = {},
    onAdCompleted: () -> Unit = {},
    onAdSecondsTick: (Long) -> Unit = {},
    enableScrubbingControls: Boolean = false,
    maxVideoHeightPx: Int = Int.MAX_VALUE,
    captionsEnabled: Boolean = false,
    accessibilityControlsEnabled: Boolean = false,
    resizeModeZoom: Boolean = false,
    isPausedExternally: Boolean = false,
    seekRequestMs: Long? = null,
    onSeekHandled: () -> Unit = {},
    showPlayPauseControl: Boolean = true,
    showFullScreenControl: Boolean = true,
    showVolumeControl: Boolean = true,
    showProgressBarControl: Boolean = true,
    showPlaybackSpeedControl: Boolean = true,
    showCaptionControl: Boolean = true,
    isFullScreen: Boolean = false,
    onToggleFullScreen: ((Boolean) -> Unit)? = null,
    onPlaybackStateProgress: ((positionMs: Long, durationMs: Long, isPlaying: Boolean) -> Unit)? = null,
    onWatchProgress: (watchedSecondsDelta: Long, completed: Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var playerError by remember(mediaUri) { mutableStateOf<String?>(null) }
    var isBuffering by remember(mediaUri) { mutableStateOf(true) }
    val effectiveAdDuration = adDurationSeconds.coerceAtLeast(1)
    val effectiveSkipDelay = if (isAdSkippable) adSkipSeconds.coerceIn(1, effectiveAdDuration) else effectiveAdDuration
    var adSecondsRemaining by remember(mediaUri, showPreRollAd, effectiveSkipDelay) {
        mutableIntStateOf(if (showPreRollAd) effectiveSkipDelay else 0)
    }
    var adTotalRemaining by remember(mediaUri, showPreRollAd, effectiveAdDuration) {
        mutableIntStateOf(if (showPreRollAd) effectiveAdDuration else 0)
    }
    var adActive by remember(mediaUri, showPreRollAd) { mutableStateOf(showPreRollAd) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var captionsOn by remember(captionsEnabled) { mutableStateOf(captionsEnabled) }
    var isCurrentlyPlaying by remember { mutableStateOf(autoPlay && !showPreRollAd) }
    var volumeMuted by remember(muteAudio) { mutableStateOf(muteAudio) }

    val trackSelector = remember(mediaUri) { DefaultTrackSelector(context) }
    val loadControl = remember {
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                2_500,
                15_000,
                400,
                1_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
    }

    val exoPlayer = remember(mediaUri, trimStartSeconds, trimEndSeconds) {
        val builder = MediaItem.Builder().setUri(Uri.parse(mediaUri))
        if (trimStartSeconds > 0L || trimEndSeconds > 0L) {
            val clip = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(trimStartSeconds * 1000L)
            if (trimEndSeconds > trimStartSeconds) {
                clip.setEndPositionMs(trimEndSeconds * 1000L)
            }
            builder.setClippingConfiguration(clip.build())
        }
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setMediaItem(builder.build())
                repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                volume = if (muteAudio) 0f else 1f
                playWhenReady = autoPlay && !showPreRollAd
                prepare()
            }
    }

    LaunchedEffect(exoPlayer, muteAudio, volumeMuted) {
        exoPlayer.volume = if (muteAudio || volumeMuted) 0f else 1f
    }

    LaunchedEffect(exoPlayer, isPausedExternally, adActive, autoPlay) {
        if (!adActive) {
            if (isPausedExternally) {
                exoPlayer.pause()
            } else if (autoPlay) {
                exoPlayer.play()
            }
        }
    }

    LaunchedEffect(exoPlayer, seekRequestMs) {
        val target = seekRequestMs ?: return@LaunchedEffect
        exoPlayer.seekTo(target.coerceAtLeast(0L))
        positionMs = target.coerceAtLeast(0L)
        onSeekHandled()
    }

    LaunchedEffect(trackSelector, maxVideoHeightPx, captionsOn) {
        trackSelector.setParameters(
            trackSelector.buildUponParameters()
                .setMaxVideoSize(Int.MAX_VALUE, maxVideoHeightPx)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !captionsOn)
                .apply {
                    if (captionsOn) setPreferredTextLanguage("en")
                }
        )
    }

    // Skippable / Non-Skippable Ad Countdown & Completion Tracker
    LaunchedEffect(adActive) {
        if (adActive) {
            onAdImpression()
            exoPlayer.pause()
            while (adTotalRemaining > 0 && adActive) {
                delay(1000L)
                if (!adActive) break
                onAdSecondsTick(1L)
                if (adSecondsRemaining > 0) {
                    adSecondsRemaining -= 1
                }
                adTotalRemaining -= 1
            }
            if (adActive && adTotalRemaining <= 0) {
                adActive = false
                onAdCompleted()
                if (autoPlay) exoPlayer.play()
            }
        } else if (autoPlay) {
            exoPlayer.play()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) {
                    onWatchProgress(0L, true)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isCurrentlyPlaying = isPlaying
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = error.localizedMessage ?: "Stream unavailable offline. Pick a local video or check connection."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Track real played seconds & update scrub position
    LaunchedEffect(exoPlayer, onPlaybackStateProgress) {
        var accumulatedTicks = 0L
        val tickDelayMs = if (onPlaybackStateProgress != null) 250L else 500L
        val ticksPer5Sec = if (onPlaybackStateProgress != null) 20L else 10L
        while (true) {
            delay(tickDelayMs)
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 0L
            isCurrentlyPlaying = exoPlayer.isPlaying
            if (!adActive && cutEndSeconds > cutStartSeconds && cutStartSeconds >= 0L) {
                val cutStartMs = cutStartSeconds * 1000L
                val cutEndMs = cutEndSeconds * 1000L
                if (positionMs in cutStartMs until cutEndMs) {
                    exoPlayer.seekTo(cutEndMs)
                    positionMs = cutEndMs
                }
            }
            onPlaybackStateProgress?.invoke(positionMs, durationMs, isCurrentlyPlaying)
            if (exoPlayer.isPlaying && !adActive) {
                accumulatedTicks += 1L
                if (accumulatedTicks >= ticksPer5Sec) {
                    onWatchProgress(5L, false)
                    accumulatedTicks = 0L
                }
            }
        }
    }

    Column(modifier = modifier.background(Color.Black)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("media3_video_player")
        ) {
            val useNativeController = useController && !enableScrubbingControls && !adActive && showPlayPauseControl
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        this.useController = useNativeController
                        resizeMode = if (resizeModeZoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                        controllerShowTimeoutMs = if (accessibilityControlsEnabled) 0 else 5000
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    view.player = exoPlayer
                    view.useController = useNativeController
                    view.resizeMode = if (resizeModeZoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                    view.controllerShowTimeoutMs = if (accessibilityControlsEnabled) 0 else 5000
                },
                modifier = Modifier.fillMaxSize()
            )

            if (captionsOn && !adActive) {
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "CC ON",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            // Lightweight visual filter preset tint
            val filterTint = when (filterPreset) {
                VideoFilterPreset.ORIGINAL -> Color.Transparent
                VideoFilterPreset.CINEMA -> Color(0x220D1B2A)
                VideoFilterPreset.VIVID -> Color(0x18FF2A6D)
                VideoFilterPreset.WARM -> Color(0x22FFB703)
            }
            if (filterTint != Color.Transparent) {
                Box(modifier = Modifier.fillMaxSize().background(filterTint))
            }

            val parsedOverlay = remember(textOverlaySpec) { com.example.model.StudioTextOverlay.parse(textOverlaySpec) }
            if (parsedOverlay != null && !adActive) {
                val overlayAlignment = when (parsedOverlay.position) {
                    "TOP" -> Alignment.TopCenter
                    "CENTER" -> Alignment.Center
                    else -> Alignment.BottomCenter
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.60f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(overlayAlignment)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("media3_text_overlay")
                ) {
                    Text(
                        text = parsedOverlay.text,
                        color = Color(parsedOverlay.colorHex),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            if (isBuffering && playerError == null && !adActive) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = BrandNeonCyan
                )
            }

            if (playerError != null && !adActive) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.WifiOff,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = playerError ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            playerError = null
                            exoPlayer.prepare()
                            exoPlayer.play()
                        }
                    ) {
                        Text("Retry Stream", color = Color.White)
                    }
                }
            }

            // Pre-Roll Ad Overlay with 5-Second Skip Button
            if (adActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0B0E24), Color(0xFF280B4A), Color(0xFF05050A))
                            )
                        )
                        .padding(16.dp)
                        .testTag("preroll_ad_overlay")
                ) {
                    Row(
                        modifier = Modifier.align(Alignment.TopStart),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = BrandNeonCyan,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "SPONSORED AD • ${adTotalRemaining}s",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Campaign,
                            contentDescription = null,
                            tint = BrandNeonCyan,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = activeAdCompany ?: "YOU DVD Ads Center Partner",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = activeAdTitle ?: "Supporting verified creators on YOU DVD",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }

                    if (isAdSkippable) {
                        Button(
                            onClick = {
                                if (adSecondsRemaining <= 0) {
                                    adActive = false
                                    onAdSkipped()
                                    exoPlayer.play()
                                }
                            },
                            enabled = adSecondsRemaining <= 0,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("skip_ad_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Black.copy(alpha = 0.85f),
                                disabledContainerColor = Color.Black.copy(alpha = 0.55f)
                            )
                        ) {
                            Text(
                                text = if (adSecondsRemaining > 0) "Skip Ad in ${adSecondsRemaining}s" else "Skip Ad →",
                                color = Color.White
                            )
                        }
                    } else {
                        Surface(
                            color = Color.Black.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .testTag("non_skippable_ad_badge")
                        ) {
                            Text(
                                text = "Ad • ${adTotalRemaining}s remaining",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Video Scrubbing & Player Control Bar (Play/Pause, Volume, Progress Bar, CC, Speed, Full Screen)
        val hasAnyControl = showPlayPauseControl || showVolumeControl || showProgressBarControl ||
            showCaptionControl || showPlaybackSpeedControl || (showFullScreenControl && onToggleFullScreen != null)
        if ((enableScrubbingControls || accessibilityControlsEnabled) && hasAnyControl && !adActive) {
            val btnSize = if (accessibilityControlsEnabled) 48.dp else 36.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BrandDeepBlack)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showPlayPauseControl) {
                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = Modifier.size(btnSize).testTag("player_play_pause_btn")
                    ) {
                        Icon(
                            imageVector = if (isCurrentlyPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isCurrentlyPlaying) "Pause" else "Play",
                            tint = Color.White
                        )
                    }
                }

                if (showVolumeControl) {
                    IconButton(
                        onClick = { volumeMuted = !volumeMuted },
                        modifier = Modifier.size(btnSize).testTag("player_volume_btn")
                    ) {
                        Icon(
                            imageVector = if (volumeMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = if (volumeMuted) "Unmute Volume" else "Mute Volume",
                            tint = if (volumeMuted) TuboxCrimson else Color.White
                        )
                    }
                }

                if (showProgressBarControl) {
                    IconButton(
                        onClick = {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                        },
                        modifier = Modifier.size(btnSize).testTag("seek_back_10s_btn")
                    ) {
                        Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10 seconds", tint = Color.White)
                    }

                    Slider(
                        value = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                        onValueChange = { fraction ->
                            if (durationMs > 0L) {
                                val target = (fraction * durationMs).toLong()
                                positionMs = target
                                exoPlayer.seekTo(target)
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("video_scrub_slider")
                    )

                    IconButton(
                        onClick = {
                            val maxPos = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                            exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(maxPos))
                        },
                        modifier = Modifier.size(btnSize).testTag("seek_forward_10s_btn")
                    ) {
                        Icon(Icons.Filled.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White)
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                if (showCaptionControl) {
                    IconButton(
                        onClick = { captionsOn = !captionsOn },
                        modifier = Modifier.size(btnSize).testTag("toggle_captions_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ClosedCaption,
                            contentDescription = if (captionsOn) "Disable Captions" else "Enable Captions",
                            tint = if (captionsOn) TuboxEmerald else Color.White.copy(alpha = 0.7f)
                        )
                    }
                }

                if (showPlaybackSpeedControl) {
                    TextButton(
                        onClick = {
                            playbackSpeed = when (playbackSpeed) {
                                1.0f -> 1.25f
                                1.25f -> 1.5f
                                1.5f -> 2.0f
                                else -> 1.0f
                            }
                            exoPlayer.setPlaybackSpeed(playbackSpeed)
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("player_speed_btn")
                    ) {
                        Text("${playbackSpeed}x", style = MaterialTheme.typography.labelSmall, color = BrandNeonCyan)
                    }
                }

                if (showFullScreenControl && onToggleFullScreen != null) {
                    IconButton(
                        onClick = { onToggleFullScreen(!isFullScreen) },
                        modifier = Modifier.size(btnSize).testTag("player_fullscreen_btn")
                    ) {
                        Icon(
                            imageVector = if (isFullScreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = if (isFullScreen) "Exit Fullscreen" else "Fullscreen",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CameraLivePreview(
    modifier: Modifier = Modifier,
    useFrontCamera: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }

    LaunchedEffect(useFrontCamera) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
fun MetricStatCard(
    title: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector,
    accentColor: Color = TuboxCrimson,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun GoogleLogoBadge(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = Color.White,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding((size.value * 0.14f).dp)) {
            val w = this.size.width
            val h = this.size.height
            val diameter = minOf(w, h)
            val strokeWidth = diameter * 0.22f
            val inset = strokeWidth * 0.55f
            val arcSize = androidx.compose.ui.geometry.Size(diameter - inset * 2f, diameter - inset * 2f)
            val topLeft = Offset((w - arcSize.width) / 2f, (h - arcSize.height) / 2f)
            val arcStroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

            // Red top arc
            drawArc(
                color = Color(0xFFEA4335),
                startAngle = -142f,
                sweepAngle = 104f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = arcStroke
            )
            // Yellow left arc
            drawArc(
                color = Color(0xFFFBBC05),
                startAngle = 142f,
                sweepAngle = 78f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = arcStroke
            )
            // Green bottom arc
            drawArc(
                color = Color(0xFF34A853),
                startAngle = 42f,
                sweepAngle = 104f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = arcStroke
            )
            // Blue right-bottom arc
            drawArc(
                color = Color(0xFF4285F4),
                startAngle = -5f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = arcStroke
            )
            // Blue horizontal G crossbar
            val centerY = h * 0.5f
            drawLine(
                color = Color(0xFF4285F4),
                start = Offset(w * 0.52f, centerY),
                end = Offset(w - inset * 0.35f, centerY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Butt
            )
        }
    }
}

@Composable
fun GmailLogoBadge(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    GoogleLogoBadge(modifier = modifier, size = size)
}

@Composable
fun TuboxSearchBarWithVoice(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    voicePrompt: String = "",
    languageCode: String = "bn",
    onVoiceError: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    settingsContentDescription: String = "Settings",
    modifier: Modifier = Modifier,
    inputTestTag: String = "home_search_input",
    micTestTag: String = "search_bar_settings_btn"
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag(inputTestTag),
                placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(id = R.string.cd_search_videos))
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )

            FilledTonalIconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(52.dp)
                    .testTag(micTestTag),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = settingsContentDescription
                )
            }
        }
    }
}

fun formatDuration(totalSeconds: Long): String {
    val hrs = totalSeconds / 3600
    val mins = (totalSeconds % 3600) / 60
    val secs = totalSeconds % 60
    return if (hrs > 0) {
        "%d:%02d:%02d".format(hrs, mins, secs)
    } else {
        "%d:%02d".format(mins, secs)
    }
}

fun formatCompactCount(count: Long): String {
    return when {
        count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
        count >= 1_000 -> "%.1fK".format(count / 1_000.0)
        else -> count.toString()
    }
}
