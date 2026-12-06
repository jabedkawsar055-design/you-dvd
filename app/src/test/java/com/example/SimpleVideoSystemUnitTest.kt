package com.example

import com.example.data.local.SimpleVideoConfigEntity
import com.example.data.local.VideoEntity
import com.example.data.local.WatchEventEntity
import com.example.model.*
import com.example.ui.screens.isPubliclyVisible
import org.junit.Assert.*
import org.junit.Test

/**
 * Pure-JVM unit tests for YOU DVD Simple Video Upload & Settings:
 * master switch & effective flags, pre-upload spec validation, soft moderation visibility,
 * and real DB-driven Simple Video Analytics.
 */
class SimpleVideoSystemUnitTest {

    private fun sampleVideo(
        id: String = "v1",
        contentType: ContentType = ContentType.LONG,
        views: Long = 100L,
        watchTimeSeconds: Long = 600L,
        isApproved: Boolean = true,
        isDisabled: Boolean = false,
        isArchived: Boolean = false,
        publishStatus: PublishStatus = PublishStatus.PUBLISHED,
        createdAt: Long = 1_700_000_000_000L
    ) = VideoEntity(
        id = id,
        channelId = "ch1",
        title = "Sample Video $id",
        description = "Simple video description",
        contentType = contentType,
        category = "Tech",
        mediaUri = "https://example.com/$id.mp4",
        views = views,
        watchTimeSeconds = watchTimeSeconds,
        isApproved = isApproved,
        isDisabled = isDisabled,
        isArchived = isArchived,
        publishStatus = publishStatus,
        createdAt = createdAt
    )

    @Test
    fun simple_video_config_master_switch_cascades_across_all_effective_flags() {
        val activeDefault = SimpleVideoConfigEntity()
        assertTrue(activeDefault.isSystemActive)
        assertTrue(activeDefault.effectiveUploadEnabled)
        assertTrue(activeDefault.effectivePlayerEnabled)
        assertTrue(activeDefault.effectiveQualityEnabled)
        assertTrue(activeDefault.effectiveThumbnailEnabled)
        assertTrue(activeDefault.effectiveDescriptionEnabled)
        assertTrue(activeDefault.effectiveCategoryEnabled)
        assertTrue(activeDefault.effectiveLikeEnabled)
        assertTrue(activeDefault.effectiveCommentEnabled)
        assertTrue(activeDefault.effectiveShareEnabled)
        assertTrue(activeDefault.effectiveSaveEnabled)
        assertTrue(activeDefault.effectiveReportEnabled)

        val masterOff = activeDefault.copy(masterEnabled = false)
        assertFalse(masterOff.isSystemActive)
        assertFalse(masterOff.effectiveUploadEnabled)
        assertFalse(masterOff.effectivePlayerEnabled)
        assertFalse(masterOff.effectiveQualityEnabled)
        assertFalse(masterOff.effectiveLikeEnabled)
        assertFalse(masterOff.effectiveCommentEnabled)
        assertFalse(masterOff.effectiveShareEnabled)
        assertFalse(masterOff.effectiveSaveEnabled)
        assertFalse(masterOff.effectiveReportEnabled)

        val qualityOff = activeDefault.copy(playerQualitySelectionEnabled = false)
        assertFalse(qualityOff.effectiveQualityEnabled)

        val likeInteractionOff = activeDefault.copy(interactionLikeEnabled = false)
        assertFalse(likeInteractionOff.effectiveLikeEnabled)
        assertTrue(likeInteractionOff.effectiveCommentEnabled)
    }

    @Test
    fun simple_video_config_allowed_publish_statuses_respects_visibility_toggles() {
        val config = SimpleVideoConfigEntity(
            visibilityPublicEnabled = true,
            visibilityPrivateEnabled = false,
            visibilityUnlistedEnabled = true
        )
        val allowed = config.allowedPublishStatuses()
        assertEquals(listOf(PublishStatus.PUBLISHED, PublishStatus.UNLISTED), allowed)
    }

    @Test
    fun pre_upload_spec_validation_enforces_format_size_duration_and_resolution_when_enabled() {
        val strictConfig = SimpleVideoConfigEntity(
            validateFormat = true,
            allowedFormatsCsv = "mp4,mkv",
            validateSize = true,
            maxSizeMb = 500,
            validateDuration = true,
            maxDurationSeconds = 1800L,
            validateResolution = true,
            minWidthPx = 640,
            minHeightPx = 360
        )

        val validErrors = validateSimpleVideoSpecs(
            format = "mp4",
            sizeMb = 120.5,
            durationSeconds = 300L,
            widthPx = 1920,
            heightPx = 1080,
            config = strictConfig
        )
        assertTrue(validErrors.isEmpty())

        val invalidErrors = validateSimpleVideoSpecs(
            format = "avi",
            sizeMb = 650.0,
            durationSeconds = 2400L,
            widthPx = 320,
            heightPx = 240,
            config = strictConfig
        )
        assertEquals(4, invalidErrors.size)
        assertTrue(invalidErrors.any { it.contains("Unsupported format", ignoreCase = true) })
        assertTrue(invalidErrors.any { it.contains("exceeds max limit", ignoreCase = true) })
        assertTrue(invalidErrors.any { it.contains("duration", ignoreCase = true) })
        assertTrue(invalidErrors.any { it.contains("Resolution", ignoreCase = true) })

        val relaxedConfig = strictConfig.copy(
            validateFormat = false,
            validateSize = false,
            validateDuration = false,
            validateResolution = false
        )
        val skippedErrors = validateSimpleVideoSpecs(
            format = "avi",
            sizeMb = 650.0,
            durationSeconds = 0L,
            widthPx = 320,
            heightPx = 240,
            config = relaxedConfig
        )
        assertTrue(skippedErrors.isEmpty())
    }

    @Test
    fun soft_moderation_hides_disabled_archived_and_unapproved_videos_without_deletion() {
        val now = 1_700_000_000_000L
        assertTrue(sampleVideo(createdAt = now - 10_000L).isPubliclyVisible(now))
        assertFalse(sampleVideo(isApproved = false, createdAt = now - 10_000L).isPubliclyVisible(now))
        assertFalse(sampleVideo(isDisabled = true, createdAt = now - 10_000L).isPubliclyVisible(now))
        assertFalse(sampleVideo(isArchived = true, createdAt = now - 10_000L).isPubliclyVisible(now))
        assertFalse(sampleVideo(publishStatus = PublishStatus.DRAFT, createdAt = now - 10_000L).isPubliclyVisible(now))
    }

    @Test
    fun simple_video_analytics_excludes_shorts_and_computes_real_db_metrics() {
        val now = 1_700_000_000_000L
        val videos = listOf(
            sampleVideo(
                id = "long_recent",
                contentType = ContentType.LONG,
                views = 40L,
                watchTimeSeconds = 800L,
                createdAt = now - 3_600_000L
            ),
            sampleVideo(
                id = "long_old_top",
                contentType = ContentType.LONG,
                views = 250L,
                watchTimeSeconds = 5_000L,
                isDisabled = true,
                createdAt = now - 45L * 86_400_000L
            ),
            sampleVideo(
                id = "long_pending",
                contentType = ContentType.LONG,
                views = 10L,
                watchTimeSeconds = 100L,
                isApproved = false,
                createdAt = now - 5L * 86_400_000L
            ),
            // Shorts must NOT pollute Simple Video analytics
            sampleVideo(
                id = "short_1",
                contentType = ContentType.SHORT,
                views = 99_999L,
                watchTimeSeconds = 88_888L,
                createdAt = now - 1_000L
            )
        )
        val watchEvents = listOf(
            WatchEventEntity(
                id = 1L,
                videoId = "long_recent",
                channelId = "ch1",
                viewerUserId = "u1",
                watchedSeconds = 120L,
                completed = true,
                earnedBdt = 0.0,
                timestamp = now - 1_800_000L
            ),
            WatchEventEntity(
                id = 2L,
                videoId = "long_old_top",
                channelId = "ch1",
                viewerUserId = "u2",
                watchedSeconds = 300L,
                completed = true,
                earnedBdt = 0.0,
                timestamp = now - 10L * 86_400_000L
            ),
            WatchEventEntity(
                id = 3L,
                videoId = "short_1",
                channelId = "ch1",
                viewerUserId = "u3",
                watchedSeconds = 999L,
                completed = true,
                earnedBdt = 0.0,
                timestamp = now - 500L
            )
        )

        val summary = computeSimpleVideoAnalytics(videos, watchEvents, nowMs = now)
        assertEquals(3, summary.totalUploadedVideos)
        assertEquals(1, summary.activePublishedVideos)
        assertEquals(1, summary.disabledOrArchivedVideos)
        assertEquals(1, summary.pendingApprovalVideos)
        assertEquals(300L, summary.totalViews)
        assertEquals(40L, summary.dailyViews)
        assertEquals(51L, summary.monthlyViews)
        assertEquals(5_900L, summary.totalWatchTimeSeconds)
        assertEquals(listOf("long_old_top", "long_recent", "long_pending"), summary.mostViewedVideos.map { it.id })
    }
}
