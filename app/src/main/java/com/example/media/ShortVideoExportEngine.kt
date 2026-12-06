package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.RgbMatrix
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.model.ShortClipSegment
import com.example.model.ShortColorFilter
import com.example.model.ShortCropAspect
import com.example.model.ShortCutRange
import com.example.model.ShortEditProjectState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min

data class PlaybackSegmentSlice(
    val clipId: String,
    val uri: String,
    val startMs: Long,
    val endMs: Long,
    val speed: Float
)

data class ShortExportOutcome(
    val success: Boolean,
    val outputFile: File? = null,
    val durationSeconds: Long = 1L,
    val usedTransformer: Boolean = false,
    val errorMessage: String = ""
)

object ShortVideoExportEngine {

    /**
     * Computes exact trimmed + middle-cut segments across 1 or multiple clips (pure JVM).
     */
    fun computePlaybackSegments(
        clips: List<ShortClipSegment>,
        cutRange: ShortCutRange,
        globalSpeed: Float = 1.0f
    ): List<PlaybackSegmentSlice> {
        if (clips.isEmpty()) return emptyList()
        val result = mutableListOf<PlaybackSegmentSlice>()
        var cursorMs = 0L

        for (clip in clips) {
            val clipStart = clip.trimStartMs.coerceAtLeast(0L)
            val clipEnd = clip.trimEndMs.coerceAtLeast(clipStart + 300L)
            val clipSpan = clipEnd - clipStart
            val effSpeed = (clip.speed * globalSpeed).coerceIn(0.5f, 2.0f)

            if (!cutRange.isActive) {
                result.add(PlaybackSegmentSlice(clip.id, clip.uri, clipStart, clipEnd, effSpeed))
            } else {
                val clipGlobalStart = cursorMs
                val clipGlobalEnd = cursorMs + clipSpan
                val cutS = cutRange.startMs.coerceIn(clipGlobalStart, clipGlobalEnd)
                val cutE = cutRange.endMs.coerceIn(cutS, clipGlobalEnd)

                if (cutE <= cutS + 100L) {
                    result.add(PlaybackSegmentSlice(clip.id, clip.uri, clipStart, clipEnd, effSpeed))
                } else {
                    val localCutStart = clipStart + (cutS - clipGlobalStart)
                    val localCutEnd = clipStart + (cutE - clipGlobalStart)
                    if (localCutStart > clipStart + 250L) {
                        result.add(PlaybackSegmentSlice(clip.id, clip.uri, clipStart, localCutStart, effSpeed))
                    }
                    if (clipEnd > localCutEnd + 250L) {
                        result.add(PlaybackSegmentSlice(clip.id, clip.uri, localCutEnd, clipEnd, effSpeed))
                    }
                }
            }
            cursorMs += clipSpan
        }

        if (result.isEmpty() && clips.isNotEmpty()) {
            val first = clips.first()
            result.add(
                PlaybackSegmentSlice(
                    clipId = first.id,
                    uri = first.uri,
                    startMs = first.trimStartMs,
                    endMs = first.trimEndMs.coerceAtLeast(first.trimStartMs + 500L),
                    speed = (first.speed * globalSpeed).coerceIn(0.5f, 2.0f)
                )
            )
        }
        return result
    }

    fun computeEffectiveDurationMs(
        clips: List<ShortClipSegment>,
        cutRange: ShortCutRange,
        globalSpeed: Float = 1.0f
    ): Long {
        val slices = computePlaybackSegments(clips, cutRange, globalSpeed)
        return slices.sumOf { slice ->
            ((slice.endMs - slice.startMs).coerceAtLeast(250L) / slice.speed).toLong()
        }.coerceAtLeast(500L)
    }

    fun clampCutRange(rawStart: Long, rawEnd: Long, totalRawMs: Long): ShortCutRange {
        val safeTotal = totalRawMs.coerceAtLeast(1000L)
        val start = rawStart.coerceIn(0L, safeTotal - 400L)
        val end = rawEnd.coerceIn(start + 300L, safeTotal)
        return ShortCutRange(startMs = start, endMs = end)
    }

    suspend fun inspectVideoDurationMs(context: Context, uriString: String): Long = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file" || uri.scheme.isNullOrBlank()) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durStr?.toLongOrNull()?.coerceAtLeast(1000L) ?: 10_000L
        } catch (_: Exception) {
            10_000L
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun extractVideoFrames(
        context: Context,
        uriString: String,
        frameCount: Int = 6
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file" || uri.scheme.isNullOrBlank()) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 6000L
            val count = frameCount.coerceIn(1, 10)
            for (i in 0 until count) {
                val timeUs = ((durationMs * 1000L) * i / max(1, count)).coerceAtLeast(0L)
                val bmp = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (bmp != null) frames.add(bmp)
            }
        } catch (_: Exception) {
            // Return whatever frames were extracted cleanly
        } finally {
            runCatching { retriever.release() }
        }
        frames
    }

    suspend fun saveBitmapToDraftFile(context: Context, draftId: String, bitmap: Bitmap, fileName: String): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "youdvd_short_drafts/$draftId").apply { mkdirs() }
            val out = File(dir, fileName)
            FileOutputStream(out).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, fos)
            }
            out
        }

    @OptIn(UnstableApi::class)
    suspend fun exportShortProject(
        context: Context,
        project: ShortEditProjectState,
        onProgress: (Int) -> Unit
    ): ShortExportOutcome = withContext(Dispatchers.Main) {
        if (project.clips.isEmpty()) {
            return@withContext ShortExportOutcome(success = false, errorMessage = "No clips selected")
        }
        val draftFolder = project.draftId.ifBlank { "export_${System.currentTimeMillis()}" }
        val outDir = File(context.filesDir, "youdvd_short_exports/$draftFolder").apply { mkdirs() }
        val outFile = File(outDir, "short_export_${System.currentTimeMillis()}.mp4")
        if (outFile.exists()) outFile.delete()

        val slices = computePlaybackSegments(project.clips, project.cutRange, project.globalSpeed)
        val totalEffDurationMs = computeEffectiveDurationMs(project.clips, project.cutRange, project.globalSpeed)

        // Mix audio tracks into a WAV file if music, voiceover, or SFX exist
        val mixedAudioFile = File(outDir, "mixed_audio_${System.currentTimeMillis()}.wav")
        val hasCustomAudio = withContext(Dispatchers.IO) {
            ShortAudioAndDspEngine.mixAudioTracksToWav(
                context = context,
                outputFile = mixedAudioFile,
                durationMs = totalEffDurationMs,
                musicUri = project.selectedMusicUri,
                musicVolume = project.musicVolume,
                voiceoverUri = project.voiceoverUri,
                voiceoverVolume = project.voiceoverVolume,
                sfxUris = project.selectedSfxUris,
                sfxVolume = project.sfxVolume,
                applyNoiseReduction = project.noiseReductionEnabled
            ) != null
        }

        val videoEffects = buildList<Effect> {
            if (project.rotationDegrees % 360 != 0) {
                add(
                    ScaleAndRotateTransformation.Builder()
                        .setRotationDegrees((project.rotationDegrees % 360).toFloat())
                        .build()
                )
            }
            val aspectRatio = project.cropAspect.ratioFloat
            add(Presentation.createForAspectRatio(aspectRatio, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))

            if (kotlin.math.abs(project.brightness) > 0.02f) {
                add(Brightness(project.brightness.coerceIn(-0.6f, 0.6f)))
            }
            if (kotlin.math.abs(project.contrast - 1.0f) > 0.03f) {
                add(Contrast((project.contrast - 1.0f).coerceIn(-0.8f, 0.8f)))
            }
            when (project.colorFilter) {
                ShortColorFilter.MONO -> add(RgbFilter.createGrayscaleFilter())
                ShortColorFilter.WARM -> add(createRgbTintMatrix(1.12f, 1.03f, 0.88f))
                ShortColorFilter.CINEMA -> add(createRgbTintMatrix(0.92f, 0.98f, 1.12f))
                ShortColorFilter.VIVID -> add(createRgbTintMatrix(1.16f, 1.08f, 1.12f))
                ShortColorFilter.NEON_PURPLE -> add(createRgbTintMatrix(1.15f, 0.92f, 1.24f))
                ShortColorFilter.CYBER_CYAN -> add(createRgbTintMatrix(0.88f, 1.12f, 1.22f))
                ShortColorFilter.MAGENTA_GLOW -> add(createRgbTintMatrix(1.22f, 0.88f, 1.18f))
                ShortColorFilter.ORIGINAL -> Unit
            }
            if (kotlin.math.abs(project.globalSpeed - 1.0f) > 0.05f) {
                add(SpeedChangeEffect(project.globalSpeed.coerceIn(0.5f, 2.0f)))
            }
        }

        val videoItems = slices.map { slice ->
            val mediaItem = MediaItem.Builder()
                .setUri(slice.uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(slice.startMs)
                        .setEndPositionMs(slice.endMs)
                        .build()
                )
                .build()
            EditedMediaItem.Builder(mediaItem)
                .setRemoveAudio(project.originalMuted || project.originalVolume <= 0.02f)
                .setEffects(Effects(emptyList(), videoEffects))
                .build()
        }

        val sequences = mutableListOf(EditedMediaItemSequence(videoItems))
        if (hasCustomAudio && mixedAudioFile.exists()) {
            val audioMedia = MediaItem.fromUri(Uri.fromFile(mixedAudioFile))
            val audioEdited = EditedMediaItem.Builder(audioMedia).build()
            sequences.add(EditedMediaItemSequence(listOf(audioEdited)))
        }

        val composition = Composition.Builder(sequences).build()
        val mainHandler = Handler(Looper.getMainLooper())

        suspendCancellableCoroutine { cont ->
            var finished = false
            val progressHolder = ProgressHolder()
            lateinit var transformer: Transformer
            val progressRunnable = object : Runnable {
                override fun run() {
                    if (finished) return
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(progressHolder.progress.coerceIn(5, 95))
                    }
                    if (!finished && state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                        mainHandler.postDelayed(this, 250L)
                    }
                }
            }

            transformer = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        finished = true
                        mainHandler.removeCallbacks(progressRunnable)
                        onProgress(100)
                        if (cont.isActive) {
                            cont.resume(
                                ShortExportOutcome(
                                    success = true,
                                    outputFile = outFile,
                                    durationSeconds = (totalEffDurationMs / 1000L).coerceAtLeast(1L),
                                    usedTransformer = true
                                )
                            )
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        finished = true
                        mainHandler.removeCallbacks(progressRunnable)
                        if (cont.isActive) {
                            cont.resume(
                                ShortExportOutcome(
                                    success = false,
                                    durationSeconds = (totalEffDurationMs / 1000L).coerceAtLeast(1L),
                                    usedTransformer = true,
                                    errorMessage = exportException.localizedMessage ?: "Export error"
                                )
                            )
                        }
                    }
                })
                .build()

            cont.invokeOnCancellation {
                finished = true
                mainHandler.removeCallbacks(progressRunnable)
                runCatching { transformer.cancel() }
            }

            onProgress(5)
            transformer.start(composition, outFile.absolutePath)
            mainHandler.postDelayed(progressRunnable, 200L)
        }
    }

    @OptIn(UnstableApi::class)
    private fun createRgbTintMatrix(rScale: Float, gScale: Float, bScale: Float): RgbMatrix {
        val mat = floatArrayOf(
            rScale, 0f, 0f, 0f,
            0f, gScale, 0f, 0f,
            0f, 0f, bScale, 0f,
            0f, 0f, 0f, 1f
        )
        return RgbMatrix { _, _ -> mat }
    }
}
