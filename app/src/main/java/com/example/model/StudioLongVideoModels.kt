package com.example.model

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.SimpleVideoConfigEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.abs

/**
 * Pure inspection result for YOU DVD Studio Long Video Upload (strictly 16:9 Long Videos).
 */
data class StudioLongVideoInspection(
    val displayName: String = "",
    val mimeType: String = "video/mp4",
    val format: String = "mp4",
    val sizeMb: Double = 0.0,
    val durationSeconds: Long = 0L,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val rotationDegrees: Int = 0,
    val effectiveWidthPx: Int = 0,
    val effectiveHeightPx: Int = 0,
    val aspectRatioFloat: Float = 16f / 9f,
    val resolutionLabel: String = "1080p",
    val validationErrors: List<String> = emptyList(),
    val isValid: Boolean = false
)

/**
 * Text overlay specification serialized cleanly into VideoEntity.textOverlaySpec.
 * Format: "<position>|<colorHex>|<text>"
 */
data class StudioTextOverlay(
    val text: String = "",
    val position: String = "BOTTOM", // TOP, CENTER, BOTTOM
    val colorHex: Long = 0xFFFFFFFF
) {
    fun encode(): String {
        val clean = text.trim().replace("|", " ")
        if (clean.isBlank()) return ""
        return "${position.uppercase(Locale.ROOT)}|${colorHex}|$clean"
    }

    companion object {
        fun parse(raw: String): StudioTextOverlay? {
            if (raw.isBlank()) return null
            val parts = raw.split("|", limit = 3)
            if (parts.size < 3) {
                return StudioTextOverlay(text = raw.trim())
            }
            val pos = parts[0].uppercase(Locale.ROOT).takeIf { it in setOf("TOP", "CENTER", "BOTTOM") } ?: "BOTTOM"
            val color = parts[1].toLongOrNull() ?: 0xFFFFFFFF
            val txt = parts[2].trim()
            return if (txt.isBlank()) null else StudioTextOverlay(text = txt, position = pos, colorHex = color)
        }
    }
}

/**
 * Middle cut-out segment serialized into VideoEntity.cutSegmentSpec ("startSec:endSec").
 */
data class StudioCutSegment(
    val startSeconds: Long = 0L,
    val endSeconds: Long = 0L
) {
    val isActive: Boolean get() = endSeconds > startSeconds && startSeconds >= 0L

    fun encode(): String = if (isActive) "$startSeconds:$endSeconds" else ""

    companion object {
        fun parse(raw: String): StudioCutSegment? {
            if (raw.isBlank()) return null
            val parts = raw.split(":", limit = 2)
            if (parts.size != 2) return null
            val start = parts[0].toLongOrNull() ?: return null
            val end = parts[1].toLongOrNull() ?: return null
            return if (end > start && start >= 0L) StudioCutSegment(start, end) else null
        }
    }
}

enum class StudioLongUploadPhase {
    IDLE,
    UPLOADING_VIDEO,
    UPLOADING_THUMBNAIL,
    PROCESSING_SAVE,
    COMPLETED,
    FAILED
}

data class StudioLongUploadProgressState(
    val phase: StudioLongUploadPhase = StudioLongUploadPhase.IDLE,
    val progressPercent: Int = 0,
    val uploadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val cloudVideoUrl: String = "",
    val cloudThumbnailUrl: String = "",
    val errorMessage: String = "",
    val canRetry: Boolean = false,
    val canSaveLocalFallback: Boolean = false,
    val savedVideoId: String = ""
) {
    val isBusy: Boolean
        get() = phase == StudioLongUploadPhase.UPLOADING_VIDEO ||
            phase == StudioLongUploadPhase.UPLOADING_THUMBNAIL ||
            phase == StudioLongUploadPhase.PROCESSING_SAVE
}

/**
 * Strict 16:9 Long Video validator for YOU DVD Studio.
 * Rejects 9:16 portrait, square, or non-16:9 aspect ratios, unsupported formats,
 * over-limit file sizes, or zero-duration / sub-minimum videos.
 */
fun validateStudioLongVideoSpecs(
    format: String,
    sizeMb: Double,
    durationSeconds: Long,
    widthPx: Int,
    heightPx: Int,
    rotationDegrees: Int = 0,
    platformConfig: PlatformConfigEntity,
    simpleConfig: SimpleVideoConfigEntity
): StudioLongVideoInspection {
    val errors = mutableListOf<String>()
    val normFormat = format.trim().lowercase(Locale.ROOT)
    val rotateSwap = rotationDegrees == 90 || rotationDegrees == 270
    val effW = if (rotateSwap) heightPx else widthPx
    val effH = if (rotateSwap) widthPx else heightPx

    if (simpleConfig.validateFormat) {
        val allowed = simpleConfig.allowedFormatsCsv
            .split(",")
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
        if (allowed.isNotEmpty() && normFormat.isNotBlank() && normFormat !in allowed) {
            errors += "অসমর্থিত ফরম্যাট '.$normFormat'। অনুমোদিত ফরম্যাট: ${allowed.joinToString(", ") { ".$it" }}"
        }
    }

    val effectiveMaxSizeMb = minOf(platformConfig.maxUploadSizeMb, simpleConfig.maxSizeMb).coerceAtLeast(1)
    if (simpleConfig.validateSize && sizeMb > effectiveMaxSizeMb.toDouble()) {
        errors += "ফাইলের সাইজ (${"%.1f".format(sizeMb)} MB) সার্ভারের সর্বোচ্চ সীমা ($effectiveMaxSizeMb MB) অতিক্রম করেছে।"
    }

    if (simpleConfig.validateDuration) {
        if (durationSeconds <= 0L) {
            errors += "ভিডিওর সময়কাল যাচাই করা যায়নি অথবা এটি ০ সেকেন্ড।"
        } else if (durationSeconds > simpleConfig.maxDurationSeconds) {
            val maxMin = (simpleConfig.maxDurationSeconds / 60L).coerceAtLeast(1L)
            errors += "ভিডিওর সময়কাল (${durationSeconds}s) সর্বোচ্চ অনুমোদিত সীমা ($maxMin মিনিট) অতিক্রম করেছে।"
        }
    }

    var ratio = 16f / 9f
    if (effW > 0 && effH > 0) {
        ratio = effW.toFloat() / effH.toFloat()
        if (effH >= effW || ratio < 1.55f || abs(ratio - (16f / 9f)) > 0.25f) {
            errors += "শুধুমাত্র ১৬:৯ অনুপাতের (16:9 ল্যান্ডস্কেপ) লং ভিডিও অনুমোদিত। বর্তমান ভিডিও: ${effW}x${effH} (${if (effH > effW) "9:16 পোর্ট্রেট" else "%.2f:1".format(ratio)})।"
        }
        if (simpleConfig.validateResolution && (effW < simpleConfig.minWidthPx || effH < simpleConfig.minHeightPx)) {
            errors += "ভিডিও রেজোলিউশন (${effW}x${effH}) সর্বনিম্ন মান (${simpleConfig.minWidthPx}x${simpleConfig.minHeightPx}) এর নিচে।"
        }
    }

    return StudioLongVideoInspection(
        format = normFormat.ifBlank { "mp4" },
        sizeMb = sizeMb,
        durationSeconds = durationSeconds.coerceAtLeast(1L),
        widthPx = widthPx,
        heightPx = heightPx,
        rotationDegrees = rotationDegrees,
        effectiveWidthPx = effW,
        effectiveHeightPx = effH,
        aspectRatioFloat = ratio,
        resolutionLabel = deriveResolutionLabel(effW, effH),
        validationErrors = errors,
        isValid = errors.isEmpty()
    )
}

fun inspectStudioLongVideoUri(
    context: Context,
    uri: Uri,
    platformConfig: PlatformConfigEntity,
    simpleConfig: SimpleVideoConfigEntity
): StudioLongVideoInspection {
    var displayName = uri.lastPathSegment ?: "long_video.mp4"
    var sizeBytes = 0L
    runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
            }
        }
    }
    val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().ifBlank { "video/mp4" }
    val format = extractVideoFormatFromMimeOrName(mimeType, displayName)
    val sizeMb = if (sizeBytes > 0L) sizeBytes / (1024.0 * 1024.0) else 0.0

    var durationSec = 0L
    var widthPx = 0
    var heightPx = 0
    var rotationDeg = 0
    val retriever = MediaMetadataRetriever()
    runCatching {
        retriever.setDataSource(context, uri)
        val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        durationSec = (durMs / 1000L).coerceAtLeast(if (durMs > 0L) 1L else 0L)
        widthPx = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        heightPx = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        rotationDeg = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
    }
    runCatching { retriever.release() }

    val validated = validateStudioLongVideoSpecs(
        format = format,
        sizeMb = sizeMb,
        durationSeconds = if (durationSec > 0L) durationSec else 1L,
        widthPx = widthPx,
        heightPx = heightPx,
        rotationDegrees = rotationDeg,
        platformConfig = platformConfig,
        simpleConfig = simpleConfig
    )
    return validated.copy(
        displayName = displayName,
        mimeType = mimeType
    )
}

/**
 * Extracts 3 real 16:9 frame thumbnails from the selected video URI into app cache directory.
 * Returns a list of local file URIs (`file://...`) ready for preview and cloud upload.
 */
suspend fun extractVideoFrameThumbnails(
    context: Context,
    uri: Uri,
    durationSeconds: Long
): List<String> = withContext(Dispatchers.IO) {
    val thumbDir = File(context.cacheDir, "studio_video_frames").apply { mkdirs() }
    val outPaths = mutableListOf<String>()
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val durUs = (durationSeconds.coerceAtLeast(1L)) * 1_000_000L
        val fractions = listOf(0.15, 0.50, 0.82)
        val stamp = System.currentTimeMillis()
        fractions.forEachIndexed { idx, frac ->
            val timeUs = (durUs * frac).toLong().coerceAtLeast(0L)
            val bmp = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: if (idx == 0) retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) else null
            if (bmp != null) {
                val scaled = Bitmap.createScaledBitmap(bmp, 480, 270, true)
                val outFile = File(thumbDir, "frame_${stamp}_$idx.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                }
                if (scaled !== bmp) scaled.recycle()
                bmp.recycle()
                outPaths += Uri.fromFile(outFile).toString()
            }
        }
    } catch (_: Throwable) {
        // Ignore if source URI cannot be decoded into frames
    } finally {
        runCatching { retriever.release() }
    }
    outPaths
}
