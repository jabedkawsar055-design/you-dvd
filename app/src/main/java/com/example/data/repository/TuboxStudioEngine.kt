package com.example.data.repository

import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelStudioOverrideEntity
import com.example.data.local.ChannelStudioSettingsEntity
import com.example.data.local.CommunityPostEntity
import com.example.data.local.StudioGlobalConfigEntity
import com.example.data.local.TuboxDao
import com.example.data.local.UserEntity
import com.example.data.local.VideoEntity
import com.example.model.AudienceType
import com.example.model.CommentPolicy
import com.example.model.PublishStatus
import com.example.model.StudioAccessResolver
import com.example.model.StudioAppearanceMode
import com.example.model.StudioCurrency
import com.example.model.StudioDashboardSnapshot
import com.example.model.StudioEffectiveAccess
import com.example.model.StudioFeatureKey
import com.example.model.StudioPermissionMember
import com.example.util.AccountIdentityValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

class TuboxStudioEngine(
    private val dao: TuboxDao
) {
    private suspend fun requireStrictOwner(actingUserId: String?): UserEntity {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: throw SecurityException("App Owner authentication required.")
        if (!actor.isAppOwner || actor.isAdmin || actor.isBlocked) {
            throw SecurityException("Access Denied: Only the App Owner can control YOU DVD Studio settings.")
        }
        return actor
    }

    suspend fun getGlobalConfigOrDefault(): StudioGlobalConfigEntity =
        dao.getStudioGlobalConfigSync() ?: StudioGlobalConfigEntity(id = 1)

    suspend fun resolveChannelStudioAccess(channelId: String): StudioEffectiveAccess {
        val global = getGlobalConfigOrDefault()
        val channelOverride = dao.getChannelStudioOverrideSync(channelId)
        return StudioAccessResolver.resolve(
            masterStudioEnabled = global.masterStudioEnabled,
            globalDisabledFeaturesCsv = global.disabledFeaturesCsv,
            channelStudioOverride = channelOverride?.studioEnabledOverride,
            channelEnabledOverridesCsv = channelOverride?.enabledOverridesCsv.orEmpty(),
            channelDisabledOverridesCsv = channelOverride?.disabledOverridesCsv.orEmpty()
        )
    }

    fun observeEffectiveStudioAccess(channelId: String): Flow<StudioEffectiveAccess> =
        combine(
            dao.observeStudioGlobalConfig(),
            dao.observeChannelStudioOverride(channelId)
        ) { globalCfg, channelOverride ->
            val global = globalCfg ?: StudioGlobalConfigEntity(id = 1)
            StudioAccessResolver.resolve(
                masterStudioEnabled = global.masterStudioEnabled,
                globalDisabledFeaturesCsv = global.disabledFeaturesCsv,
                channelStudioOverride = channelOverride?.studioEnabledOverride,
                channelEnabledOverridesCsv = channelOverride?.enabledOverridesCsv.orEmpty(),
                channelDisabledOverridesCsv = channelOverride?.disabledOverridesCsv.orEmpty()
            )
        }

    // গ. Complete Studio Control (Master Switch for all channel owners)
    suspend fun ownerSetCompleteStudioEnabled(
        actingUserId: String?,
        enabled: Boolean
    ): Result<StudioGlobalConfigEntity> = runCatching {
        val owner = requireStrictOwner(actingUserId)
        val current = getGlobalConfigOrDefault()
        val updated = current.copy(
            masterStudioEnabled = enabled,
            updatedByOwnerId = owner.id,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertStudioGlobalConfig(updated)
        updated
    }

    // ক. Global Feature Control (Any of 15 Studio features across all channels)
    suspend fun ownerSetGlobalStudioFeature(
        actingUserId: String?,
        feature: StudioFeatureKey,
        enabled: Boolean
    ): Result<StudioGlobalConfigEntity> = runCatching {
        val owner = requireStrictOwner(actingUserId)
        val current = getGlobalConfigOrDefault()
        val disabledSet = StudioFeatureKey.parseCsv(current.disabledFeaturesCsv).toMutableSet()
        if (enabled) {
            disabledSet.remove(feature)
        } else {
            disabledSet.add(feature)
        }
        val updated = current.copy(
            disabledFeaturesCsv = StudioFeatureKey.toCsv(disabledSet),
            updatedByOwnerId = owner.id,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertStudioGlobalConfig(updated)
        updated
    }

    // খ. Individual Channel Control — Master override (true / false / null=reset)
    suspend fun ownerSetChannelStudioMasterOverride(
        actingUserId: String?,
        channelId: String,
        overrideEnabled: Boolean?
    ): Result<ChannelStudioOverrideEntity> = runCatching {
        val owner = requireStrictOwner(actingUserId)
        dao.getChannelById(channelId)
            ?: throw IllegalArgumentException("Channel not found.")
        val current = dao.getChannelStudioOverrideSync(channelId)
            ?: ChannelStudioOverrideEntity(channelId = channelId)
        val updated = current.copy(
            studioEnabledOverride = overrideEnabled,
            updatedByOwnerId = owner.id,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertChannelStudioOverride(updated)
        updated
    }

    // খ. Individual Channel Control — Feature override (true=enabled, false=disabled, null=inherit global)
    suspend fun ownerSetChannelStudioFeatureOverride(
        actingUserId: String?,
        channelId: String,
        feature: StudioFeatureKey,
        overrideEnabled: Boolean?
    ): Result<ChannelStudioOverrideEntity> = runCatching {
        val owner = requireStrictOwner(actingUserId)
        dao.getChannelById(channelId)
            ?: throw IllegalArgumentException("Channel not found.")
        val current = dao.getChannelStudioOverrideSync(channelId)
            ?: ChannelStudioOverrideEntity(channelId = channelId)
        val enabledOv = StudioFeatureKey.parseCsv(current.enabledOverridesCsv).toMutableSet()
        val disabledOv = StudioFeatureKey.parseCsv(current.disabledOverridesCsv).toMutableSet()
        when (overrideEnabled) {
            true -> {
                enabledOv.add(feature)
                disabledOv.remove(feature)
            }
            false -> {
                disabledOv.add(feature)
                enabledOv.remove(feature)
            }
            null -> {
                enabledOv.remove(feature)
                disabledOv.remove(feature)
            }
        }
        val updated = current.copy(
            enabledOverridesCsv = StudioFeatureKey.toCsv(enabledOv),
            disabledOverridesCsv = StudioFeatureKey.toCsv(disabledOv),
            updatedByOwnerId = owner.id,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertChannelStudioOverride(updated)
        updated
    }

    suspend fun getOrBuildChannelSettings(channelId: String): ChannelStudioSettingsEntity {
        val existing = dao.getChannelStudioSettingsSync(channelId)
        if (existing != null) return existing
        val ch = dao.getChannelById(channelId)
        return ChannelStudioSettingsEntity(
            channelId = channelId,
            countryOfResidence = ch?.location?.ifBlank { "Bangladesh" } ?: "Bangladesh",
            brandPartnerContactEmail = ch?.businessContactEmail?.ifBlank { ch.email }.orEmpty()
        )
    }

    private suspend fun requireChannelOwnerWithFeature(
        actingUserId: String?,
        channelId: String,
        feature: StudioFeatureKey,
        requireChannelSettingsParent: Boolean = false
    ): Pair<ChannelEntity, StudioEffectiveAccess> {
        val uid = actingUserId ?: throw SecurityException("Sign in required.")
        val channel = dao.getChannelById(channelId)
            ?: throw IllegalArgumentException("Channel not found.")
        if (channel.ownerUserId != uid) {
            throw SecurityException("Only the channel owner can perform this Studio action.")
        }
        val access = resolveChannelStudioAccess(channelId)
        if (!access.masterStudioEnabled || !access.channelStudioEnabled) {
            throw SecurityException("YOU DVD Studio is currently disabled by the App Owner.")
        }
        if (requireChannelSettingsParent && !access.isEnabled(StudioFeatureKey.CHANNEL_SETTINGS)) {
            throw SecurityException("Channel Settings is disabled by the App Owner.")
        }
        if (!access.isEnabled(feature)) {
            throw SecurityException("${feature.titleEn} is disabled by the App Owner.")
        }
        return channel to access
    }

    suspend fun updateAudience(
        actingUserId: String?,
        channelId: String,
        audience: AudienceType
    ): Result<ChannelStudioSettingsEntity> = updateSettingInternal(
        actingUserId = actingUserId,
        channelId = channelId,
        feature = StudioFeatureKey.AUDIENCE
    ) { current ->
        current.copy(defaultAudience = audience)
    }

    suspend fun updateCountryOfResidence(
        actingUserId: String?,
        channelId: String,
        country: String
    ): Result<ChannelStudioSettingsEntity> = updateSettingInternal(
        actingUserId = actingUserId,
        channelId = channelId,
        feature = StudioFeatureKey.COUNTRY_OF_RESIDENCE
    ) { current ->
        val clean = country.trim().ifBlank { "Bangladesh" }
        val ch = dao.getChannelById(channelId)
        if (ch != null) {
            dao.updateChannel(ch.copy(location = clean))
        }
        current.copy(countryOfResidence = clean)
    }

    suspend fun addPermissionMember(
        actingUserId: String?,
        channelId: String,
        email: String,
        role: String
    ): Result<ChannelStudioSettingsEntity> = updateSettingInternal(
        actingUserId = actingUserId,
        channelId = channelId,
        feature = StudioFeatureKey.PERMISSIONS
    ) { current ->
        val cleanEmail = email.trim()
        require(cleanEmail.contains("@") && cleanEmail.contains(".")) {
            "Enter a valid collaborator email address."
        }
        val cleanRole = role.trim().ifBlank { "Editor" }
        val list = StudioPermissionMember.parseList(current.permissionsCsv)
            .filterNot { it.email.equals(cleanEmail, ignoreCase = true) } +
            StudioPermissionMember(cleanEmail, cleanRole)
        current.copy(permissionsCsv = StudioPermissionMember.serializeList(list))
    }

    suspend fun removePermissionMember(
        actingUserId: String?,
        channelId: String,
        email: String
    ): Result<ChannelStudioSettingsEntity> = updateSettingInternal(
        actingUserId = actingUserId,
        channelId = channelId,
        feature = StudioFeatureKey.PERMISSIONS
    ) { current ->
        val cleanEmail = email.trim()
        val list = StudioPermissionMember.parseList(current.permissionsCsv)
            .filterNot { it.email.equals(cleanEmail, ignoreCase = true) }
        current.copy(permissionsCsv = StudioPermissionMember.serializeList(list))
    }

    suspend fun updateClipsEnabled(
        actingUserId: String?,
        channelId: String,
        enabled: Boolean
    ): Result<ChannelStudioSettingsEntity> = updateSettingInternal(
        actingUserId = actingUserId,
        channelId = channelId,
        feature = StudioFeatureKey.CLIPS
    ) { current ->
        current.copy(clipsEnabled = enabled)
    }

    suspend fun updateCensorAutoCaptions(
        actingUserId: String?,
        channelId: String,
        enabled: Boolean
    ): Result<ChannelStudioSettingsEntity> = updateSettingInternal(
        actingUserId = actingUserId,
        channelId = channelId,
        feature = StudioFeatureKey.CENSOR_AUTO_CAPTIONS
    ) { current ->
        current.copy(censorAutoCaptionsEnabled = enabled)
    }

    suspend fun updateContentControls(
        actingUserId: String?,
        channelId: String,
        commentPolicy: CommentPolicy,
        aiDisclosureDefault: Boolean,
        paidPromotionDefault: Boolean
    ): Result<ChannelStudioSettingsEntity> = updateSettingInternal(
        actingUserId = actingUserId,
        channelId = channelId,
        feature = StudioFeatureKey.CONTENT_CONTROLS
    ) { current ->
        current.copy(
            defaultCommentPolicy = commentPolicy,
            aiGeneratedDisclosureDefault = aiDisclosureDefault,
            paidPromotionDefault = paidPromotionDefault
        )
    }

    suspend fun updateCurrency(
        actingUserId: String?,
        channelId: String,
        currencyCode: String
    ): Result<ChannelStudioSettingsEntity> = updateSettingInternal(
        actingUserId = actingUserId,
        channelId = channelId,
        feature = StudioFeatureKey.CURRENCY
    ) { current ->
        val resolved = StudioCurrency.fromCode(currencyCode)
        current.copy(currencyCode = resolved.code)
    }

    suspend fun updateBrandPartnerAccess(
        actingUserId: String?,
        channelId: String,
        enabled: Boolean,
        contactEmail: String
    ): Result<ChannelStudioSettingsEntity> = updateSettingInternal(
        actingUserId = actingUserId,
        channelId = channelId,
        feature = StudioFeatureKey.BRAND_PARTNER_ACCESS
    ) { current ->
        val cleanEmail = if (contactEmail.isNotBlank()) {
            val check = AccountIdentityValidator.validateEmail(contactEmail, allowInternalTestDomains = true)
            require(check.isValid) { check.errorMessageEn }
            check.normalizedEmail
        } else ""
        val ch = dao.getChannelById(channelId)
        if (ch != null && cleanEmail.isNotBlank()) {
            dao.updateChannel(ch.copy(businessContactEmail = cleanEmail))
        }
        current.copy(
            brandPartnerAccessEnabled = enabled,
            brandPartnerContactEmail = cleanEmail
        )
    }

    suspend fun updateAppearanceMode(
        actingUserId: String?,
        channelId: String,
        modeCode: String
    ): Result<ChannelStudioSettingsEntity> = updateSettingInternal(
        actingUserId = actingUserId,
        channelId = channelId,
        feature = StudioFeatureKey.APPEARANCE
    ) { current ->
        val resolved = StudioAppearanceMode.fromCode(modeCode)
        current.copy(appearanceMode = resolved.code)
    }

    private suspend fun updateSettingInternal(
        actingUserId: String?,
        channelId: String,
        feature: StudioFeatureKey,
        transform: suspend (ChannelStudioSettingsEntity) -> ChannelStudioSettingsEntity
    ): Result<ChannelStudioSettingsEntity> = runCatching {
        requireChannelOwnerWithFeature(
            actingUserId = actingUserId,
            channelId = channelId,
            feature = feature,
            requireChannelSettingsParent = true
        )
        val current = getOrBuildChannelSettings(channelId)
        val next = transform(current).copy(updatedAt = System.currentTimeMillis())
        dao.upsertChannelStudioSettings(next)
        next
    }

    suspend fun studioCreateCommunityPost(
        actingUserId: String?,
        channelId: String,
        text: String,
        imageUri: String = "",
        pollOptionA: String = "",
        pollOptionB: String = ""
    ): Result<CommunityPostEntity> = runCatching {
        val (channel, _) = requireChannelOwnerWithFeature(
            actingUserId = actingUserId,
            channelId = channelId,
            feature = StudioFeatureKey.COMMUNITY
        )
        require(text.isNotBlank()) { "Post text cannot be empty." }
        val post = CommunityPostEntity(
            id = "post_${UUID.randomUUID().toString().take(8)}",
            channelId = channel.id,
            authorUserId = channel.ownerUserId,
            text = text.trim(),
            imageUri = imageUri.trim(),
            pollOptionA = pollOptionA.trim(),
            pollOptionB = pollOptionB.trim()
        )
        dao.insertCommunityPost(post)
        post
    }

    suspend fun studioDeleteComment(
        actingUserId: String?,
        channelId: String,
        commentId: String
    ): Result<Unit> = runCatching {
        requireChannelOwnerWithFeature(
            actingUserId = actingUserId,
            channelId = channelId,
            feature = StudioFeatureKey.COMMUNITY
        )
        dao.deleteComment(commentId)
    }

    suspend fun studioUpdateVideo(
        actingUserId: String?,
        channelId: String,
        videoId: String,
        title: String,
        tagline: String,
        description: String,
        publishStatus: PublishStatus,
        playlistId: String
    ): Result<Unit> = runCatching {
        requireChannelOwnerWithFeature(
            actingUserId = actingUserId,
            channelId = channelId,
            feature = StudioFeatureKey.CONTENT
        )
        val video = dao.getVideoById(videoId)
            ?: throw IllegalArgumentException("Video not found.")
        if (video.channelId != channelId) {
            throw SecurityException("Video does not belong to your channel.")
        }
        require(title.isNotBlank()) { "Video title cannot be empty." }
        dao.updateVideoDetails(
            videoId = videoId,
            title = title.trim(),
            tagline = tagline.trim(),
            description = description.trim(),
            publishStatus = publishStatus,
            playlistId = playlistId
        )
    }

    suspend fun studioDeleteVideo(
        actingUserId: String?,
        channelId: String,
        videoId: String
    ): Result<Unit> = runCatching {
        requireChannelOwnerWithFeature(
            actingUserId = actingUserId,
            channelId = channelId,
            feature = StudioFeatureKey.CONTENT
        )
        val video = dao.getVideoById(videoId)
            ?: throw IllegalArgumentException("Video not found.")
        if (video.channelId != channelId) {
            throw SecurityException("Video does not belong to your channel.")
        }
        dao.deleteVideo(videoId)
    }

    suspend fun computeDashboardSnapshot(channelId: String): StudioDashboardSnapshot {
        val now = System.currentTimeMillis()
        val from28d = now - 28L * 86_400_000L
        val events28d = dao.getWatchEventsInRange(channelId, from28d, now)
        val videos = dao.getChannelVideosSync(channelId)
        val recentVideos = videos.filter { it.createdAt >= from28d }

        val views28d = maxOf(events28d.size.toLong(), recentVideos.sumOf { it.views })
        val watchSec28d = maxOf(
            events28d.sumOf { it.watchedSeconds },
            recentVideos.sumOf { it.watchTimeSeconds }
        )
        val watchHours28d = watchSec28d / 3600.0
        val revenue28dBdt = recentVideos.sumOf { it.earningsBdt }
        val totalViews = maxOf(views28d, videos.sumOf { it.views })
        val totalWatchHours = maxOf(watchHours28d, videos.sumOf { it.watchTimeSeconds } / 3600.0)

        if (videos.isEmpty()) {
            return StudioDashboardSnapshot(
                channelId = channelId,
                viewsLast28Days = views28d,
                watchTimeHoursLast28Days = watchHours28d,
                revenueLast28DaysBdt = revenue28dBdt,
                totalViews = totalViews,
                totalWatchTimeHours = totalWatchHours
            )
        }

        val ranked = videos.sortedByDescending { v ->
            v.views * 1.0 + (v.watchTimeSeconds / 60.0) * 1.5 + v.likes * 2.0 + v.completedViews * 3.0
        }
        val latest: VideoEntity = videos
            .filter { it.publishStatus == PublishStatus.PUBLISHED }
            .maxByOrNull { it.createdAt }
            ?: videos.maxByOrNull { it.createdAt }!!

        val rankIndex = ranked.indexOfFirst { it.id == latest.id }.let { if (it >= 0) it + 1 else 1 }
        val commentsCount = dao.getCommentCountSync(latest.id)
        val avgViewDuration = if (latest.views > 0) {
            latest.watchTimeSeconds.toDouble() / latest.views.toDouble()
        } else 0.0
        val avgPctViewed = if (latest.durationSeconds > 0 && latest.views > 0) {
            ((avgViewDuration / latest.durationSeconds.toDouble()) * 100.0).coerceIn(0.0, 100.0)
        } else 0.0

        return StudioDashboardSnapshot(
            channelId = channelId,
            viewsLast28Days = views28d,
            watchTimeHoursLast28Days = watchHours28d,
            revenueLast28DaysBdt = revenue28dBdt,
            totalViews = totalViews,
            totalWatchTimeHours = totalWatchHours,
            latestVideoId = latest.id,
            latestVideoTitle = latest.title,
            latestVideoThumbnailUri = latest.thumbnailUri,
            latestVideoPublishedAt = latest.createdAt,
            latestVideoDurationSeconds = latest.durationSeconds,
            latestVideoViews = latest.views,
            latestVideoLikes = latest.likes,
            latestVideoComments = commentsCount,
            latestVideoRankInChannel = rankIndex,
            latestVideoTotalInChannel = ranked.size,
            latestVideoAvgPercentageViewed = avgPctViewed,
            latestVideoAvgViewDurationSeconds = avgViewDuration
        )
    }
}
