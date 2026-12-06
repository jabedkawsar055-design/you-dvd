package com.example.model

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.SimpleVideoConfigEntity
import com.example.data.local.VideoEntity
import com.example.data.local.WatchEventEntity
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class SimpleVideoInspectionResult(
    val displayName: String = "",
    val mimeType: String = "video/mp4",
    val format: String = "mp4",
    val sizeMb: Double = 0.0,
    val durationSeconds: Long = 0L,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val resolutionLabel: String = "Auto",
    val validationErrors: List<String> = emptyList(),
    val isValid: Boolean = true
)

data class SimpleVideoUploadProgressState(
    val isUploading: Boolean = false,
    val progressPercent: Int = 0,
    val uploadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val cloudDownloadUrl: String = "",
    val errorMessage: String = "",
    val canRetry: Boolean = false,
    val canPublishLocalFallback: Boolean = false
)

data class SimpleVideoAnalyticsSummary(
    val totalUploadedVideos: Int = 0,
    val activePublishedVideos: Int = 0,
    val disabledOrArchivedVideos: Int = 0,
    val pendingApprovalVideos: Int = 0,
    val totalViews: Long = 0L,
    val dailyViews: Long = 0L,
    val monthlyViews: Long = 0L,
    val totalWatchTimeSeconds: Long = 0L,
    val mostViewedVideos: List<VideoEntity> = emptyList()
)

fun deriveResolutionLabel(widthPx: Int, heightPx: Int): String {
    val shortSide = min(widthPx, heightPx)
    return when {
        shortSide >= 2160 -> "4K"
        shortSide >= 1440 -> "1440p"
        shortSide >= 1080 -> "1080p"
        shortSide >= 720 -> "720p"
        shortSide >= 480 -> "480p"
        shortSide >= 360 -> "360p"
        shortSide > 0 -> "${shortSide}p"
        else -> "Auto"
    }
}

fun extractVideoFormatFromMimeOrName(mimeType: String?, fileNameOrUri: String): String {
    val cleanMime = mimeType.orEmpty().lowercase(Locale.ROOT)
    if (cleanMime.startsWith("video/")) {
        return when (val sub = cleanMime.removePrefix("video/").substringBefore(";").trim()) {
            "quicktime" -> "mov"
            "x-matroska" -> "mkv"
            "3gpp" -> "3gp"
            "mpeg" -> "mpeg"
            else -> sub.ifBlank { "mp4" }
        }
    }
    val ext = fileNameOrUri.substringAfterLast('.', "").substringBefore('?').lowercase(Locale.ROOT)
    return ext.takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) } ?: "mp4"
}

/**
 * Pure JVM-testable validator for pre-upload Simple Video checks:
 * Format, File Size (MB), Duration (Seconds), and Resolution (Width x Height).
 */
fun validateSimpleVideoSpecs(
    format: String,
    sizeMb: Double,
    durationSeconds: Long,
    widthPx: Int,
    heightPx: Int,
    config: SimpleVideoConfigEntity
): List<String> {
    val errors = mutableListOf<String>()
    val normFormat = format.trim().lowercase(Locale.ROOT)
    if (config.validateFormat) {
        val allowed = config.allowedFormatsCsv
            .split(",")
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
        if (allowed.isNotEmpty() && normFormat.isNotBlank() && normFormat !in allowed) {
            errors += "Unsupported format '.$normFormat'. Allowed: ${allowed.joinToString(", ") { ".$it" }}"
        }
    }
    if (config.validateSize && sizeMb > config.maxSizeMb.toDouble()) {
        errors += "File size (${"%.1f".format(sizeMb)} MB) exceeds max limit (${config.maxSizeMb} MB)."
    }
    if (config.validateDuration) {
        if (durationSeconds <= 0L) {
            errors += "Video duration could not be verified or is 0 seconds."
        } else if (durationSeconds > config.maxDurationSeconds) {
            val maxMin = (config.maxDurationSeconds / 60L).coerceAtLeast(1L)
            errors += "Video duration (${durationSeconds}s) exceeds max limit (${maxMin} min)."
        }
    }
    if (config.validateResolution && widthPx > 0 && heightPx > 0) {
        if (widthPx < config.minWidthPx || heightPx < config.minHeightPx) {
            errors += "Resolution (${widthPx}x${heightPx}) is below minimum (${config.minWidthPx}x${config.minHeightPx})."
        }
    }
    return errors
}

fun inspectSimpleVideoUri(
    context: Context,
    uri: Uri,
    config: SimpleVideoConfigEntity
): SimpleVideoInspectionResult {
    var displayName = uri.lastPathSegment ?: "video.mp4"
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
    val retriever = MediaMetadataRetriever()
    runCatching {
        retriever.setDataSource(context, uri)
        val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        durationSec = (durMs / 1000L).coerceAtLeast(if (durMs > 0L) 1L else 0L)
        widthPx = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        heightPx = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
    }
    runCatching { retriever.release() }

    val safeDuration = if (durationSec > 0L) durationSec else 1L
    val resolutionLabel = deriveResolutionLabel(widthPx, heightPx)
    val errors = validateSimpleVideoSpecs(
        format = format,
        sizeMb = sizeMb,
        durationSeconds = safeDuration,
        widthPx = widthPx,
        heightPx = heightPx,
        config = config
    )
    return SimpleVideoInspectionResult(
        displayName = displayName,
        mimeType = mimeType,
        format = format,
        sizeMb = sizeMb,
        durationSeconds = safeDuration,
        widthPx = widthPx,
        heightPx = heightPx,
        resolutionLabel = resolutionLabel,
        validationErrors = errors,
        isValid = errors.isEmpty()
    )
}

/**
 * Pure JVM-testable Simple (Long) Video analytics calculator driven by real Room videos & watch_events.
 */
fun computeSimpleVideoAnalytics(
    videos: List<VideoEntity>,
    watchEvents: List<WatchEventEntity>,
    nowMs: Long = System.currentTimeMillis()
): SimpleVideoAnalyticsSummary {
    val simpleVideos = videos.filter { it.contentType == ContentType.LONG }
    if (simpleVideos.isEmpty()) {
        return SimpleVideoAnalyticsSummary()
    }
    val simpleIds = simpleVideos.map { it.id }.toSet()
    val simpleEvents = watchEvents.filter { it.videoId in simpleIds }

    val dayCutoff = nowMs - 86_400_000L
    val monthCutoff = nowMs - 30L * 86_400_000L

    val eventsDailyCount = simpleEvents.count { it.timestamp >= dayCutoff }.toLong()
    val eventsMonthlyCount = simpleEvents.count { it.timestamp >= monthCutoff }.toLong()

    // Attribute views on videos created within the window that don't yet have watch_events rows
    // (e.g., seeded videos or newly incremented view counters), while avoiding double counting.
    val eventVideoCountsDay = simpleEvents.filter { it.timestamp >= dayCutoff }.groupingBy { it.videoId }.eachCount()
    val eventVideoCountsMonth = simpleEvents.filter { it.timestamp >= monthCutoff }.groupingBy { it.videoId }.eachCount()

    val fallbackDailyViews = simpleVideos
        .filter { it.createdAt >= dayCutoff }
        .sumOf { v -> (v.views - (eventVideoCountsDay[v.id]?.toLong() ?: 0L)).coerceAtLeast(0L) }
    val fallbackMonthlyViews = simpleVideos
        .filter { it.createdAt >= monthCutoff }
        .sumOf { v -> (v.views - (eventVideoCountsMonth[v.id]?.toLong() ?: 0L)).coerceAtLeast(0L) }

    val totalViews = simpleVideos.sumOf { it.views }
    val dailyViews = (eventsDailyCount + fallbackDailyViews).coerceAtMost(totalViews)
    val monthlyViews = max(dailyViews, (eventsMonthlyCount + fallbackMonthlyViews).coerceAtMost(totalViews))

    val totalWatchTimeFromVideos = simpleVideos.sumOf { it.watchTimeSeconds }
    val totalWatchTimeFromEvents = simpleEvents.sumOf { it.watchedSeconds }
    val totalWatchTimeSeconds = max(totalWatchTimeFromVideos, totalWatchTimeFromEvents)

    return SimpleVideoAnalyticsSummary(
        totalUploadedVideos = simpleVideos.size,
        activePublishedVideos = simpleVideos.count {
            it.isApproved && !it.isDisabled && !it.isArchived && it.publishStatus == PublishStatus.PUBLISHED
        },
        disabledOrArchivedVideos = simpleVideos.count { it.isDisabled || it.isArchived },
        pendingApprovalVideos = simpleVideos.count { !it.isApproved && !it.isDisabled && !it.isArchived },
        totalViews = totalViews,
        dailyViews = dailyViews,
        monthlyViews = monthlyViews,
        totalWatchTimeSeconds = totalWatchTimeSeconds,
        mostViewedVideos = simpleVideos.sortedByDescending { it.views }.take(5)
    )
}
