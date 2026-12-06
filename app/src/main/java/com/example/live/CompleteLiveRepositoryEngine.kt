package com.example.live

import com.example.ai.ContentAndSecurityScanner
import com.example.cloud.FirestoreCloudBridge
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelLivePermissionAuditEntity
import com.example.data.local.ChannelLivePermissionEntity
import com.example.data.local.LiveBroadcastEntity
import com.example.data.local.LiveChatEntity
import com.example.data.local.LiveChatModerationEntity
import com.example.data.local.LiveFeatureChangeLogEntity
import com.example.data.local.LiveGovernanceConfigEntity
import com.example.data.local.LiveJointPublishConsentEntity
import com.example.data.local.LiveParticipantEntity
import com.example.data.local.LivePreSettingsEntity
import com.example.data.local.LiveRecordingPublishJobEntity
import com.example.data.local.LiveRoleAssignmentEntity
import com.example.data.local.LiveSharedMediaEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.ReportEntity
import com.example.data.local.UserEntity
import com.example.data.local.VideoEntity
import com.example.data.local.TuboxDao
import com.example.data.repository.TuboxNotificationHelper
import com.example.search.TuboxSearchEngine
import com.example.model.ContentType
import com.example.model.PublishStatus
import java.util.UUID

class CompleteLiveRepositoryEngine(
    private val dao: TuboxDao,
    private val firebaseBridge: FirestoreCloudBridge? = null,
    private val notifier: TuboxNotificationHelper? = null,
    private val searchEngine: TuboxSearchEngine? = null
) {

    private suspend fun requireChairman(actingUserId: String?): UserEntity {
        val uid = actingUserId ?: throw SecurityException("Authentication required.")
        val user = dao.getUserById(uid) ?: throw SecurityException("User not found.")
        if (!user.isAppOwner || user.isAdmin) {
            throw SecurityException("শুধুমাত্র চেয়ারম্যান / অ্যাপ ওনার এই পরিবর্তন করতে পারবেন।")
        }
        return user
    }

    private suspend fun resolveActorContext(
        actingUserId: String?,
        broadcastId: String?
    ): ActorContext {
        val uid = actingUserId ?: throw SecurityException("Sign in required.")
        val user = dao.getUserById(uid) ?: throw SecurityException("User not found.")
        val channel = dao.getChannelByOwner(uid)
        val broadcast = broadcastId?.let { dao.getLiveBroadcastById(it) }
        val participants = broadcastId?.let { dao.getLiveParticipantsSync(it) }.orEmpty()
        val selfPart = participants.firstOrNull {
            it.userId == uid || (channel != null && it.channelId == channel.id)
        }
        val assignments = dao.getAllLiveRoleAssignmentsSync()
        val governance = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val role = CompleteLivePermissionMatrix.resolveEffectiveRole(
            user = user,
            channel = channel,
            broadcast = broadcast,
            participant = selfPart,
            assignments = assignments
        )
        val delegated = CompleteLivePermissionMatrix.resolveGrantedDelegatedPermissions(
            user = user,
            broadcastId = broadcastId,
            assignments = assignments,
            governance = governance
        )
        return ActorContext(
            user = user,
            channel = channel,
            broadcast = broadcast,
            selfParticipant = selfPart,
            governance = governance,
            role = role,
            delegated = delegated
        )
    }

    private data class ActorContext(
        val user: UserEntity,
        val channel: ChannelEntity?,
        val broadcast: LiveBroadcastEntity?,
        val selfParticipant: LiveParticipantEntity?,
        val governance: LiveGovernanceConfigEntity,
        val role: LiveGovernanceRole,
        val delegated: Set<LiveDelegatedPermission>
    )

    suspend fun updateGovernanceConfig(
        actingUserId: String?,
        newConfig: LiveGovernanceConfigEntity
    ): Result<LiveGovernanceConfigEntity> = runCatching {
        val chairman = requireChairman(actingUserId)
        val prevGov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val prevPlatform = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val clampedGuests = newConfig.maxGuestsLimit.coerceIn(1, 10)
        val now = System.currentTimeMillis()
        val docFlagChanged = prevGov.docImageVideoSharingEnabled != newConfig.docImageVideoSharingEnabled &&
            prevGov.documentSharingEnabled == newConfig.documentSharingEnabled &&
            prevGov.imageSharingEnabled == newConfig.imageSharingEnabled &&
            prevGov.videoSharingEnabled == newConfig.videoSharingEnabled

        val normalized = newConfig.copy(
            id = 1,
            maxGuestsLimit = clampedGuests,
            documentSharingEnabled = if (docFlagChanged) newConfig.docImageVideoSharingEnabled else newConfig.documentSharingEnabled,
            imageSharingEnabled = if (docFlagChanged) newConfig.docImageVideoSharingEnabled else newConfig.imageSharingEnabled,
            videoSharingEnabled = if (docFlagChanged) newConfig.docImageVideoSharingEnabled else newConfig.videoSharingEnabled,
            updatedByOwnerId = chairman.id,
            updatedAtMs = now
        )
        val resolvedMap = LiveFeatureStatusCodec.resolveAll(normalized, prevPlatform)
        val updated = normalized.copy(featureStatesJson = LiveFeatureStatusCodec.encode(resolvedMap))
        dao.upsertLiveGovernanceConfig(updated)
        val nextPlatform = prevPlatform.copy(
            liveStreamingEnabled = updated.liveStreamingEnabled,
            multiGuestLiveEnabled = if (clampedGuests <= 1) false else updated.multiGuestLiveEnabled
        )
        dao.upsertPlatformConfig(nextPlatform)
        val logs = LiveFeatureStatusCodec.diffToChangeLogs(
            previousGov = prevGov,
            previousPlatform = prevPlatform,
            nextGov = updated,
            nextPlatform = nextPlatform,
            actorUserId = chairman.id,
            actionLabel = "GOVERNANCE_UPDATE",
            nowMs = now
        )
        if (logs.isNotEmpty()) {
            dao.insertLiveFeatureChangeLogs(logs)
        }
        updated
    }

    suspend fun saveLiveManagementSettings(
        actingUserId: String?,
        statuses: Map<LiveManagementFeatureKey, LiveFeatureStatus>,
        maxGuestsLimit: Int,
        defaultVoiceLanguageCode: String,
        requireExplicitChannelLiveApproval: Boolean
    ): Result<Pair<LiveGovernanceConfigEntity, List<LiveFeatureChangeLogEntity>>> = runCatching {
        val chairman = requireChairman(actingUserId)
        val prevGov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val prevPlatform = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val now = System.currentTimeMillis()
        val (appliedGov, appliedPlatform) = LiveFeatureStatusCodec.applyAll(
            baseGov = prevGov,
            basePlatform = prevPlatform,
            statuses = statuses,
            maxGuestsLimit = maxGuestsLimit,
            defaultVoiceLanguageCode = defaultVoiceLanguageCode,
            requireExplicitChannelLiveApproval = requireExplicitChannelLiveApproval
        )
        val finalGov = appliedGov.copy(
            updatedByOwnerId = chairman.id,
            updatedAtMs = now
        )
        dao.upsertLiveGovernanceConfig(finalGov)
        dao.upsertPlatformConfig(appliedPlatform)
        val logs = LiveFeatureStatusCodec.diffToChangeLogs(
            previousGov = prevGov,
            previousPlatform = prevPlatform,
            nextGov = finalGov,
            nextPlatform = appliedPlatform,
            actorUserId = chairman.id,
            actionLabel = "SAVE_SETTINGS",
            nowMs = now
        )
        if (logs.isNotEmpty()) {
            dao.insertLiveFeatureChangeLogs(logs)
        }
        finalGov to logs
    }

    suspend fun resetLiveManagementDefaults(
        actingUserId: String?
    ): Result<Pair<LiveGovernanceConfigEntity, List<LiveFeatureChangeLogEntity>>> = runCatching {
        val chairman = requireChairman(actingUserId)
        val prevGov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val prevPlatform = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val now = System.currentTimeMillis()
        val (resetGov, resetPlatform) = LiveFeatureStatusCodec.buildDefaultReset(prevGov, prevPlatform)
        val finalGov = resetGov.copy(
            updatedByOwnerId = chairman.id,
            updatedAtMs = now
        )
        dao.upsertLiveGovernanceConfig(finalGov)
        dao.upsertPlatformConfig(resetPlatform)
        val logs = LiveFeatureStatusCodec.diffToChangeLogs(
            previousGov = prevGov,
            previousPlatform = prevPlatform,
            nextGov = finalGov,
            nextPlatform = resetPlatform,
            actorUserId = chairman.id,
            actionLabel = "RESET_DEFAULT",
            nowMs = now
        )
        if (logs.isNotEmpty()) {
            dao.insertLiveFeatureChangeLogs(logs)
        }
        finalGov to logs
    }

    suspend fun requestChannelLivePermission(
        actingUserId: String?,
        channelId: String,
        note: String = ""
    ): Result<ChannelLivePermissionEntity> = runCatching {
        val uid = actingUserId ?: error("Sign in required.")
        val ch = dao.getChannelById(channelId) ?: error("Channel not found.")
        val actor = dao.getUserById(uid) ?: error("User not found.")
        if (ch.ownerUserId != uid && !actor.isAppOwner) {
            throw SecurityException("শুধুমাত্র চ্যানেল মালিক লাইভ অনুমতির আবেদন করতে পারবেন।")
        }
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        if (!CompleteLivePermissionMatrix.isChannelApprovalFeatureActive(gov, dao.getPlatformConfigSync(), actor.isAppOwner)) {
            error("অ্যাপের মালিক চ্যানেল লাইভ অনুমোদন সিস্টেম বর্তমানে বন্ধ রেখেছেন।")
        }
        val prev = dao.getChannelLivePermissionSync(channelId)
        val now = System.currentTimeMillis()
        val next = ChannelLivePermissionEntity(
            channelId = ch.id,
            ownerUserId = ch.ownerUserId,
            channelName = ch.name,
            status = ChannelLiveStatus.PENDING.code,
            approvedByOwnerId = prev?.approvedByOwnerId.orEmpty(),
            reasonNote = note.trim().ifBlank { "Channel owner requested Chairman live approval" },
            updatedAtMs = now
        )
        dao.upsertChannelLivePermission(next)
        dao.insertChannelLivePermissionAudit(
            ChannelLivePermissionAuditEntity(
                id = "lpa_${UUID.randomUUID().toString().take(8)}",
                channelId = ch.id,
                channelName = ch.name,
                action = "REQUEST",
                previousStatus = prev?.status ?: "NONE",
                newStatus = next.status,
                actorUserId = uid,
                actorRole = LiveGovernanceRole.CHANNEL_OWNER.code,
                note = next.reasonNote,
                timestampMs = now
            )
        )
        next
    }

    suspend fun setChannelLivePermissionStatus(
        actingUserId: String?,
        channelId: String,
        newStatus: ChannelLiveStatus,
        note: String = ""
    ): Result<ChannelLivePermissionEntity> = runCatching {
        val chairman = requireChairman(actingUserId)
        val ch = dao.getChannelById(channelId) ?: error("Channel not found.")
        val prev = dao.getChannelLivePermissionSync(channelId)
        val now = System.currentTimeMillis()
        val entity = ChannelLivePermissionEntity(
            channelId = ch.id,
            ownerUserId = ch.ownerUserId,
            channelName = ch.name,
            status = newStatus.code,
            approvedByOwnerId = chairman.id,
            reasonNote = note.trim(),
            updatedAtMs = now
        )
        dao.upsertChannelLivePermission(entity)
        dao.insertChannelLivePermissionAudit(
            ChannelLivePermissionAuditEntity(
                id = "lpa_${UUID.randomUUID().toString().take(8)}",
                channelId = ch.id,
                channelName = ch.name,
                action = when (newStatus) {
                    ChannelLiveStatus.APPROVED -> "APPROVE"
                    ChannelLiveStatus.REVOKED -> "REVOKE"
                    ChannelLiveStatus.SUSPENDED -> "SUSPEND"
                    ChannelLiveStatus.PENDING -> "REQUEST"
                },
                previousStatus = prev?.status ?: "NONE",
                newStatus = newStatus.code,
                actorUserId = chairman.id,
                actorRole = LiveGovernanceRole.CHAIRMAN_OWNER.code,
                note = note.trim(),
                timestampMs = now
            )
        )
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = ch.ownerUserId,
                targetAudience = "USER",
                category = "Live Permission",
                title = "${ch.name}: Live Status -> ${newStatus.labelBn}",
                body = note.ifBlank { "চেয়ারম্যান আপনার চ্যানেলের লাইভ অনুমতি '${newStatus.labelBn}' করেছেন।" }
            )
        )
        notifier?.showLocalPush("Live Permission Updated", "${ch.name}: ${newStatus.labelEn}")
        entity
    }

    suspend fun checkChannelCanStartLive(
        channel: ChannelEntity,
        requestedMaxParticipants: Int,
        isAppOwner: Boolean = false
    ): Result<Int> = runCatching {
        val governance = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val platform = dao.getPlatformConfigSync()
        if (!CompleteLivePermissionMatrix.isFeatureAllowedForActor(governance, platform, LiveManagementFeatureKey.MASTER_LIVE, isAppOwner)) {
            error("চেয়ারম্যান লাইভ স্ট্রিমিং সিস্টেম বর্তমানে বন্ধ রেখেছেন।")
        }
        if (requestedMaxParticipants > 1 &&
            !CompleteLivePermissionMatrix.isFeatureAllowedForActor(governance, platform, LiveManagementFeatureKey.MULTI_GUEST_LIVE, isAppOwner)
        ) {
            error("চেয়ারম্যান মাল্টি-গেস্ট লাইভ সিস্টেম বর্তমানে বন্ধ রেখেছেন।")
        }
        if (!CompleteLivePermissionMatrix.isChannelApprovalFeatureActive(governance, platform, isAppOwner)) {
            error("চেয়ারম্যান চ্যানেল লাইভ অনুমোদন ফিচারটি বর্তমানে বন্ধ রেখেছেন।")
        }
        val perm = dao.getChannelLivePermissionSync(channel.id)
        val status = CompleteLivePermissionMatrix.effectiveChannelLiveStatus(channel, perm, governance)
        when (status) {
            ChannelLiveStatus.APPROVED -> Unit
            ChannelLiveStatus.PENDING -> error("চেয়ারম্যানের লাইভ অনুমোদন এখনো পেন্ডিং রয়েছে। অনুমোদনের পর লাইভ শুরু করুন।")
            ChannelLiveStatus.REVOKED -> error("চেয়ারম্যান আপনার চ্যানেলের লাইভ অনুমতি বাতিল করেছেন।")
            ChannelLiveStatus.SUSPENDED -> error("এই চ্যানেলের লাইভ অনুমতি সাময়িকভাবে স্থগিত রয়েছে।")
        }
        val effectiveLimit = requestedMaxParticipants.coerceIn(1, governance.maxGuestsLimit.coerceIn(1, 10))
        effectiveLimit
    }

    suspend fun assignLiveRole(
        actingUserId: String?,
        targetUserId: String,
        role: LiveGovernanceRole,
        broadcastId: String = "GLOBAL",
        permissions: Set<LiveDelegatedPermission>,
        isActive: Boolean = true
    ): Result<LiveRoleAssignmentEntity> = runCatching {
        val chairman = requireChairman(actingUserId)
        require(role == LiveGovernanceRole.ADMIN_MEMBER || role == LiveGovernanceRole.LIVE_MODERATOR) {
            "শুধুমাত্র Admin Member বা Live Moderator রোল নির্ধারণ করা যাবে।"
        }
        val targetUser = dao.getUserById(targetUserId) ?: error("Target user not found.")
        val id = "lrole_${targetUser.id}_${broadcastId.ifBlank { "GLOBAL" }}_${role.code}"
        val assignment = LiveRoleAssignmentEntity(
            id = id,
            userId = targetUser.id,
            userName = targetUser.displayName,
            broadcastId = broadcastId.ifBlank { "GLOBAL" },
            role = role.code,
            grantedPermissionsCsv = LiveDelegatedPermission.toCsv(permissions),
            grantedByOwnerId = chairman.id,
            isActive = isActive,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLiveRoleAssignment(assignment)
        assignment
    }

    suspend fun deleteLiveRoleAssignment(actingUserId: String?, assignmentId: String): Result<Unit> = runCatching {
        requireChairman(actingUserId)
        dao.deleteLiveRoleAssignmentById(assignmentId)
    }

    suspend fun stopLiveAdministratively(
        actingUserId: String?,
        broadcastId: String,
        reason: String
    ): Result<LiveBroadcastEntity> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        val broadcast = ctx.broadcast ?: error("Broadcast not found.")
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.STOP_ANY_LIVE_ADMIN,
                governance = ctx.governance,
                delegated = ctx.delegated
            )
        ) {
            throw SecurityException("লাইভ প্রশাসনিকভাবে বন্ধ করার অনুমতি আপনার নেই।")
        }
        val ended = broadcast.copy(
            isActive = false,
            endedAt = System.currentTimeMillis(),
            recordingStatus = "STOPPED_BY_ADMIN"
        )
        dao.upsertLiveBroadcast(ended)
        dao.getLiveParticipantsSync(broadcastId).forEach { part ->
            dao.upsertLiveParticipant(part.copy(connectionStatus = ParticipantConnectionStatus.DISCONNECTED.code))
        }
        dao.insertChannelLivePermissionAudit(
            ChannelLivePermissionAuditEntity(
                id = "lpa_${UUID.randomUUID().toString().take(8)}",
                channelId = broadcast.channelId,
                channelName = broadcast.channelName,
                action = "ADMIN_STOP_LIVE",
                previousStatus = "LIVE_ACTIVE",
                newStatus = "STOPPED",
                actorUserId = ctx.user.id,
                actorRole = ctx.role.code,
                note = reason.trim().ifBlank { "Stopped administratively" },
                timestampMs = System.currentTimeMillis()
            )
        )
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = broadcast.hostUserId.ifBlank { "ALL" },
                targetAudience = "USER",
                category = "Live Moderation",
                title = "লাইভ বন্ধ করা হয়েছে: ${broadcast.title}",
                body = reason.ifBlank { "প্রশাসনিক নীতিমালার কারণে লাইভটি বন্ধ করা হয়েছে।" }
            )
        )
        ended
    }

    suspend fun savePreLiveSettings(
        actingUserId: String?,
        settings: LivePreSettingsEntity
    ): Result<LivePreSettingsEntity> = runCatching {
        val uid = actingUserId ?: error("Sign in required.")
        val ch = dao.getChannelById(settings.channelId) ?: error("Channel not found.")
        val actor = dao.getUserById(uid) ?: error("User not found.")
        if (ch.ownerUserId != uid && !actor.isAppOwner) {
            throw SecurityException("শুধুমাত্র চ্যানেল মালিক প্রি-লাইভ সেটিংস সংরক্ষণ করতে পারবেন।")
        }
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val clean = settings.copy(
            ownerUserId = ch.ownerUserId,
            maxParticipants = settings.maxParticipants.coerceIn(1, gov.maxGuestsLimit.coerceIn(1, 10)),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLivePreSettings(clean)
        clean
    }

    suspend fun canManageGuestAction(
        actingUserId: String?,
        broadcastId: String,
        targetParticipant: LiveParticipantEntity?,
        isMicAction: Boolean
    ): Result<Unit> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        val isSelf = targetParticipant != null && (
            targetParticipant.userId == ctx.user.id ||
                (ctx.channel != null && targetParticipant.channelId == ctx.channel.id)
            )
        val action = when {
            isMicAction && isSelf -> LiveGovernanceAction.CONTROL_OWN_MIC
            isMicAction -> LiveGovernanceAction.CONTROL_OTHER_MIC
            else -> LiveGovernanceAction.INVITE_REMOVE_GUEST
        }
        val allowed = CompleteLivePermissionMatrix.isAllowed(
            role = ctx.role,
            action = action,
            governance = ctx.governance,
            delegated = ctx.delegated,
            isSelfTarget = isSelf
        )
        if (!allowed) {
            throw SecurityException(
                if (isMicAction) "মাইক্রোফোন নিয়ন্ত্রণ করার অনুমতি আপনার নেই।"
                else "গেস্ট যুক্ত বা সরানোর অনুমতি আপনার নেই।"
            )
        }
    }

    suspend fun startOrUpdateSharedMedia(
        actingUserId: String?,
        broadcastId: String,
        mediaType: LiveSharedMediaType,
        title: String,
        fileUri: String,
        mimeType: String,
        totalPages: Int = 1,
        editableParticipantIds: List<String> = emptyList()
    ): Result<LiveSharedMediaEntity> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        val broadcast = ctx.broadcast ?: error("Broadcast not found.")
        require(broadcast.isActive) { "Broadcast is not active." }
        val existing = dao.getLiveSharedMediaSync(broadcastId)
        val isEditable = ctx.selfParticipant?.id in LivePreSettingsHelper.parseCsv(existing?.editableParticipantIdsCsv.orEmpty())
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.SHARE_DOC_IMAGE_VIDEO,
                governance = ctx.governance,
                delegated = ctx.delegated,
                isEditableParticipant = isEditable
            ) || !CompleteLivePermissionMatrix.isSharedMediaTypeAllowed(
                governance = ctx.governance,
                platform = dao.getPlatformConfigSync(),
                mediaType = mediaType,
                isAppOwner = ctx.user.isAppOwner
            )
        ) {
            throw SecurityException("${mediaType.labelBn} শেয়ার করার অনুমতি আপনার নেই বা চেয়ারম্যান এই ফিচারটি বন্ধ রেখেছেন।")
        }
        val presenterPartId = ctx.selfParticipant?.id ?: "host_${ctx.user.id}"
        val nextEditable = (editableParticipantIds + presenterPartId).distinct()
        val media = LiveSharedMediaEntity(
            broadcastId = broadcastId,
            presenterParticipantId = presenterPartId,
            presenterUserId = ctx.user.id,
            mediaType = mediaType.code,
            title = title.trim().ifBlank { mediaType.labelEn },
            fileUri = fileUri.trim(),
            mimeType = mimeType.trim(),
            currentPage = 1,
            totalPages = totalPages.coerceAtLeast(1),
            zoomScale = 1.0f,
            isPlaying = mediaType == LiveSharedMediaType.VIDEO,
            playbackPositionMs = 0L,
            editableParticipantIdsCsv = LivePreSettingsHelper.joinCsv(nextEditable),
            annotationsJson = "[]",
            redoStackJson = "[]",
            isActive = mediaType != LiveSharedMediaType.NONE,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLiveSharedMedia(media)
        media
    }

    suspend fun updateSharedMediaViewport(
        actingUserId: String?,
        broadcastId: String,
        currentPage: Int? = null,
        zoomScale: Float? = null,
        isPlaying: Boolean? = null,
        playbackPositionMs: Long? = null
    ): Result<LiveSharedMediaEntity> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        val media = dao.getLiveSharedMediaSync(broadcastId) ?: error("No active shared media.")
        val isPresenter = media.presenterUserId == ctx.user.id
        val isEditable = ctx.selfParticipant?.id in LivePreSettingsHelper.parseCsv(media.editableParticipantIdsCsv)
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.ANNOTATE_SHARED_MEDIA,
                governance = ctx.governance,
                delegated = ctx.delegated,
                isPresenter = isPresenter,
                isEditableParticipant = isEditable
            ) && ctx.role != LiveGovernanceRole.CHANNEL_OWNER && ctx.role != LiveGovernanceRole.CHAIRMAN_OWNER
        ) {
            throw SecurityException("মিডিয়া নিয়ন্ত্রণ করার অনুমতি নেই।")
        }
        val next = media.copy(
            currentPage = (currentPage ?: media.currentPage).coerceIn(1, media.totalPages.coerceAtLeast(1)),
            zoomScale = (zoomScale ?: media.zoomScale).coerceIn(0.5f, 3.0f),
            isPlaying = isPlaying ?: media.isPlaying,
            playbackPositionMs = (playbackPositionMs ?: media.playbackPositionMs).coerceAtLeast(0L),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLiveSharedMedia(next)
        next
    }

    suspend fun addSharedMediaAnnotation(
        actingUserId: String?,
        broadcastId: String,
        annotation: LiveAnnotationItem
    ): Result<LiveSharedMediaEntity> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        val media = dao.getLiveSharedMediaSync(broadcastId) ?: error("No active shared media.")
        val isPresenter = media.presenterUserId == ctx.user.id
        val isEditable = ctx.selfParticipant?.id in LivePreSettingsHelper.parseCsv(media.editableParticipantIdsCsv)
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.ANNOTATE_SHARED_MEDIA,
                governance = ctx.governance,
                delegated = ctx.delegated,
                isPresenter = isPresenter,
                isEditableParticipant = isEditable
            )
        ) {
            throw SecurityException("ডকুমেন্টে লেখার বা অ্যানোটেশন করার অনুমতি আপনার নেই।")
        }
        val currentList = LiveAnnotationCodec.decode(media.annotationsJson).toMutableList()
        if (annotation.tool == LiveAnnotationTool.ERASER && annotation.points.isNotEmpty()) {
            val eraserPt = annotation.points.last()
            currentList.removeAll { item ->
                item.pageNumber == annotation.pageNumber &&
                    item.points.any { p ->
                        val dx = p.x - eraserPt.x
                        val dy = p.y - eraserPt.y
                        (dx * dx + dy * dy) <= 0.008f
                    }
            }
        } else {
            currentList.add(annotation.copy(authorUserId = ctx.user.id))
        }
        val updated = media.copy(
            annotationsJson = LiveAnnotationCodec.encode(currentList),
            redoStackJson = "[]",
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLiveSharedMedia(updated)
        updated
    }

    suspend fun undoOrRedoSharedMediaAnnotation(
        actingUserId: String?,
        broadcastId: String,
        isUndo: Boolean
    ): Result<LiveSharedMediaEntity> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        val media = dao.getLiveSharedMediaSync(broadcastId) ?: error("No active shared media.")
        val isPresenter = media.presenterUserId == ctx.user.id
        val isEditable = ctx.selfParticipant?.id in LivePreSettingsHelper.parseCsv(media.editableParticipantIdsCsv)
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.ANNOTATE_SHARED_MEDIA,
                governance = ctx.governance,
                delegated = ctx.delegated,
                isPresenter = isPresenter,
                isEditableParticipant = isEditable
            )
        ) {
            throw SecurityException("Undo/Redo করার অনুমতি নেই।")
        }
        val list = LiveAnnotationCodec.decode(media.annotationsJson).toMutableList()
        val redo = LiveAnnotationCodec.decode(media.redoStackJson).toMutableList()
        if (isUndo && list.isNotEmpty()) {
            redo.add(list.removeAt(list.lastIndex))
        } else if (!isUndo && redo.isNotEmpty()) {
            list.add(redo.removeAt(redo.lastIndex))
        }
        val updated = media.copy(
            annotationsJson = LiveAnnotationCodec.encode(list),
            redoStackJson = LiveAnnotationCodec.encode(redo),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLiveSharedMedia(updated)
        updated
    }

    suspend fun clearSharedMediaAnnotations(
        actingUserId: String?,
        broadcastId: String
    ): Result<LiveSharedMediaEntity> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        val media = dao.getLiveSharedMediaSync(broadcastId) ?: error("No active shared media.")
        val isPresenter = media.presenterUserId == ctx.user.id
        val isEditable = ctx.selfParticipant?.id in LivePreSettingsHelper.parseCsv(media.editableParticipantIdsCsv)
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.ANNOTATE_SHARED_MEDIA,
                governance = ctx.governance,
                delegated = ctx.delegated,
                isPresenter = isPresenter,
                isEditableParticipant = isEditable
            )
        ) {
            throw SecurityException("অ্যানোটেশন মুছে ফেলার অনুমতি নেই।")
        }
        val updated = media.copy(
            annotationsJson = "[]",
            redoStackJson = "[]",
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLiveSharedMedia(updated)
        updated
    }

    suspend fun updateSharedMediaEditableParticipants(
        actingUserId: String?,
        broadcastId: String,
        participantIds: List<String>
    ): Result<LiveSharedMediaEntity> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        val media = dao.getLiveSharedMediaSync(broadcastId) ?: error("No active shared media.")
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.UPDATE_DOC_EDIT_PERMISSION,
                governance = ctx.governance,
                delegated = ctx.delegated
            )
        ) {
            throw SecurityException("শুধুমাত্র Host বা অনুমোদিত মডারেটর এডিট অনুমতি পরিবর্তন করতে পারবেন।")
        }
        val updated = media.copy(
            editableParticipantIdsCsv = LivePreSettingsHelper.joinCsv(participantIds),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLiveSharedMedia(updated)
        updated
    }

    suspend fun stopSharedMedia(
        actingUserId: String?,
        broadcastId: String
    ): Result<LiveSharedMediaEntity> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        val media = dao.getLiveSharedMediaSync(broadcastId) ?: error("No active shared media.")
        val isPresenter = media.presenterUserId == ctx.user.id
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.REMOVE_SHARED_MEDIA,
                governance = ctx.governance,
                delegated = ctx.delegated,
                isPresenter = isPresenter
            )
        ) {
            throw SecurityException("শুধুমাত্র উপস্থাপক বা Host শেয়ারকৃত ফাইল সরাতে পারবেন।")
        }
        val stopped = media.copy(
            mediaType = LiveSharedMediaType.NONE.code,
            isActive = false,
            isPlaying = false,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLiveSharedMedia(stopped)
        stopped
    }

    suspend fun validateCanSendLiveChat(
        broadcastId: String,
        senderUserId: String,
        text: String = ""
    ): Result<Unit> = runCatching {
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val platform = dao.getPlatformConfigSync()
        val sender = dao.getUserById(senderUserId)
        val isOwner = sender?.isAppOwner == true
        val broadcast = dao.getLiveBroadcastById(broadcastId)
        val chatAllowedByGovernance = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
            gov, platform, LiveManagementFeatureKey.LIVE_CHAT, isOwner
        )
        if (!chatAllowedByGovernance || (broadcast != null && !broadcast.chatEnabled && !isOwner)) {
            error("এই লাইভে চ্যাট সাময়িকভাবে বন্ধ রাখা হয়েছে।")
        }
        val blocked = dao.getLiveChatModerationSync(broadcastId, senderUserId)
        if (blocked != null) {
            throw SecurityException("মডারেটর আপনাকে এই লাইভ চ্যাট থেকে ব্লক করেছেন।")
        }
        if (text.isNotBlank() && CompleteLivePermissionMatrix.isAdultContentFilterActive(gov, platform)) {
            if (ContentAndSecurityScanner.isInappropriateLiveChat(text)) {
                throw SecurityException("অ্যাডাল্ট কনটেন্ট ও অশ্লীল ভাষার ফিল্টার সক্রিয় থাকায় এই মন্তব্য পাঠানো যাবে না।")
            }
        }
    }

    suspend fun reportLiveChatMessage(
        actingUserId: String?,
        chatId: String,
        reason: String
    ): Result<Unit> = runCatching {
        val uid = actingUserId ?: error("Sign in to report messages.")
        val actor = dao.getUserById(uid)
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        if (!CompleteLivePermissionMatrix.isReportControlAllowed(gov, dao.getPlatformConfigSync(), actor?.isAppOwner == true)) {
            throw SecurityException("রিপোর্ট নিয়ন্ত্রণ ফিচারটি বর্তমানে বন্ধ রয়েছে।")
        }
        val chat = dao.getLiveChatByIdSync(chatId) ?: error("Chat message not found.")
        dao.insertLiveChat(chat.copy(reportedCount = chat.reportedCount + 1))
        dao.upsertReport(
            ReportEntity(
                id = "rep_lchat_${UUID.randomUUID().toString().take(8)}",
                targetType = "LIVE_CHAT",
                targetId = chat.id,
                targetTitle = "${chat.senderName}: ${chat.text.take(60)}",
                reporterUserId = uid,
                reason = reason.trim().ifBlank { "Inappropriate live chat message" }
            )
        )
    }

    suspend fun moderateDeleteLiveChatMessage(
        actingUserId: String?,
        broadcastId: String,
        chatId: String
    ): Result<Unit> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.MODERATE_LIVE_REPORTS_CHAT,
                governance = ctx.governance,
                delegated = ctx.delegated
            )
        ) {
            throw SecurityException("লাইভ চ্যাট মন্তব্য মুছে ফেলার অনুমতি নেই।")
        }
        val chat = dao.getLiveChatByIdSync(chatId) ?: error("Message not found.")
        dao.insertLiveChat(chat.copy(isDeleted = true))
    }

    suspend fun moderateBlockChatUser(
        actingUserId: String?,
        broadcastId: String,
        targetUserId: String,
        targetUserName: String,
        reason: String
    ): Result<Unit> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        if (!CompleteLivePermissionMatrix.isBlockUserAllowed(ctx.governance, dao.getPlatformConfigSync(), ctx.user.isAppOwner)) {
            throw SecurityException("ইউজার ব্লক ফিচারটি বর্তমানে বন্ধ রাখা হয়েছে।")
        }
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.MODERATE_LIVE_REPORTS_CHAT,
                governance = ctx.governance,
                delegated = ctx.delegated
            )
        ) {
            throw SecurityException("ইউজার ব্লক করার অনুমতি নেই।")
        }
        dao.upsertLiveChatModeration(
            LiveChatModerationEntity(
                id = "${broadcastId}_$targetUserId",
                broadcastId = broadcastId,
                blockedUserId = targetUserId,
                blockedUserName = targetUserName,
                blockedByUserId = ctx.user.id,
                reason = reason.trim().ifBlank { "Moderated by ${ctx.role.labelEn}" }
            )
        )
    }

    suspend fun unblockChatUser(
        actingUserId: String?,
        broadcastId: String,
        targetUserId: String
    ): Result<Unit> = runCatching {
        val ctx = resolveActorContext(actingUserId, broadcastId)
        if (!CompleteLivePermissionMatrix.isBlockUserAllowed(ctx.governance, dao.getPlatformConfigSync(), ctx.user.isAppOwner)) {
            throw SecurityException("ইউজার ব্লক/আনব্লক ফিচারটি বর্তমানে বন্ধ রাখা হয়েছে।")
        }
        if (!CompleteLivePermissionMatrix.isAllowed(
                role = ctx.role,
                action = LiveGovernanceAction.MODERATE_LIVE_REPORTS_CHAT,
                governance = ctx.governance,
                delegated = ctx.delegated
            )
        ) {
            throw SecurityException("ইউজার আনব্লক করার অনুমতি নেই।")
        }
        dao.deleteLiveChatModeration(broadcastId, targetUserId)
    }

    suspend fun prepareJointPublishConsentsOnJoin(
        broadcast: LiveBroadcastEntity,
        guestChannel: ChannelEntity
    ) {
        val pre = dao.getLivePreSettingsSync(broadcast.channelId)
        val preConsentedIds = LivePreSettingsHelper.parseCsv(pre?.jointPublishConsentedChannelIdsCsv.orEmpty())
        val consent = LiveJointPublishConsentEntity(
            id = "${broadcast.id}_${guestChannel.id}",
            broadcastId = broadcast.id,
            channelId = guestChannel.id,
            channelName = guestChannel.name,
            ownerUserId = guestChannel.ownerUserId,
            consentStatus = if (guestChannel.id in preConsentedIds) {
                JointPublishConsentStatus.APPROVED.code
            } else {
                JointPublishConsentStatus.PENDING.code
            },
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLiveJointPublishConsent(consent)
    }

    suspend fun respondJointPublishConsent(
        actingUserId: String?,
        broadcastId: String,
        channelId: String,
        approve: Boolean
    ): Result<LiveJointPublishConsentEntity> = runCatching {
        val uid = actingUserId ?: error("Sign in required.")
        val ch = dao.getChannelById(channelId) ?: error("Channel not found.")
        val user = dao.getUserById(uid) ?: error("User not found.")
        if (ch.ownerUserId != uid && !user.isAppOwner) {
            throw SecurityException("শুধুমাত্র সংশ্লিষ্ট চ্যানেল মালিক যৌথ লাইভ প্রকাশের সম্মতি দিতে পারবেন।")
        }
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        if (!gov.channelPublishingPermissionEnabled && !user.isAppOwner) {
            throw SecurityException("চেয়ারম্যান চ্যানেল পাবলিশিং অনুমতি বর্তমানে বন্ধ রেখেছেন।")
        }
        val id = "${broadcastId}_$channelId"
        val existing = dao.getLiveJointPublishConsentByIdSync(id)
        val next = LiveJointPublishConsentEntity(
            id = id,
            broadcastId = broadcastId,
            channelId = ch.id,
            channelName = ch.name,
            ownerUserId = ch.ownerUserId,
            consentStatus = if (approve) JointPublishConsentStatus.APPROVED.code else JointPublishConsentStatus.DECLINED.code,
            publishedVideoId = existing?.publishedVideoId.orEmpty(),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertLiveJointPublishConsent(next)

        // If the live already ended & has a published recording, publish to this consenting channel too!
        if (approve && existing?.publishedVideoId.isNullOrBlank()) {
            val job = dao.getLiveRecordingPublishJobByBroadcastSync(broadcastId)
            val broadcast = dao.getLiveBroadcastById(broadcastId)
            if (job != null && job.status == LiveRecordingPublishStatus.PUBLISHED.code && broadcast != null) {
                val vidId = "vid_joint_${UUID.randomUUID().toString().take(8)}"
                val durationSec = ((broadcast.endedAt ?: System.currentTimeMillis()) - broadcast.startedAt)
                    .div(1000L)
                    .coerceAtLeast(30L)
                val sourceVideo = dao.getVideoById(job.publishedVideoId)
                dao.upsertVideo(
                    VideoEntity(
                        id = vidId,
                        channelId = ch.id,
                        title = job.title,
                        description = job.description,
                        contentType = ContentType.LONG,
                        category = job.category,
                        tags = job.tags,
                        mediaUri = sourceVideo?.mediaUri
                            ?: job.localRecordingUri.ifBlank { "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4" },
                        thumbnailUri = job.thumbnailUri,
                        durationSeconds = durationSec,
                        isLiveRecording = true,
                        isApproved = true,
                        publishStatus = PublishStatus.PUBLISHED
                    )
                )
                dao.upsertLiveJointPublishConsent(next.copy(publishedVideoId = vidId, updatedAtMs = System.currentTimeMillis()))
                runCatching { searchEngine?.rebuildFullIndex() }
            }
        }
        next
    }

    suspend fun finalizeAndPublishEndedLiveRecording(
        broadcast: LiveBroadcastEntity,
        saveAsVideo: Boolean,
        requireOwnerApprovalForReplay: Boolean,
        simulateUploadFailure: Boolean = false
    ): LiveRecordingPublishResult {
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val shouldPublish = saveAsVideo &&
            broadcast.recordingEnabled &&
            broadcast.autoUploadEnabled &&
            gov.liveRecordingEnabled &&
            gov.autoUploadAfterLiveEnabled &&
            gov.channelPublishingPermissionEnabled

        if (!shouldPublish) {
            return LiveRecordingPublishResult(
                publishedVideoId = null,
                job = null,
                recordingStatus = if (saveAsVideo && !gov.channelPublishingPermissionEnabled) "PUBLISHING_DISABLED" else "NONE"
            )
        }

        val pre = dao.getLivePreSettingsSync(broadcast.channelId)
        val (resolvedTitle, resolvedDesc, resolvedTags) = LivePreSettingsHelper.resolveReplayMetadata(broadcast, pre)
        val resolvedThumb = broadcast.thumbnailUri.ifBlank { pre?.thumbnailUri.orEmpty() }
        val resolvedCat = broadcast.category.ifBlank { pre?.category.orEmpty() }.ifBlank { "Live" }
        val durationSec = ((System.currentTimeMillis() - broadcast.startedAt) / 1000L).coerceAtLeast(30L)
        val mediaUri = broadcast.localRecordingUri
            .takeIf { it.isNotBlank() && it != "FAIL_UPLOAD" }
            ?: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4"

        val jobId = "lpub_${broadcast.id}"
        val now = System.currentTimeMillis()
        if (simulateUploadFailure || broadcast.localRecordingUri == "FAIL_UPLOAD") {
            val failedJob = LiveRecordingPublishJobEntity(
                id = jobId,
                broadcastId = broadcast.id,
                channelId = broadcast.channelId,
                ownerUserId = broadcast.hostUserId,
                title = resolvedTitle,
                description = resolvedDesc,
                hashtags = broadcast.hashtags.ifBlank { pre?.hashtags.orEmpty() },
                tags = resolvedTags,
                thumbnailUri = resolvedThumb,
                category = resolvedCat,
                localRecordingUri = broadcast.localRecordingUri,
                status = LiveRecordingPublishStatus.FAILED_RETRY.code,
                retryCount = 1,
                errorMessage = "আপলোড নেটওয়ার্ক/স্টোরেজ এরর — পুনরায় চেষ্টা করুন",
                updatedAtMs = now
            )
            dao.upsertLiveRecordingPublishJob(failedJob)
            dao.insertNotification(
                NotificationEntity(
                    id = "notif_${UUID.randomUUID().toString().take(8)}",
                    recipientUserId = broadcast.hostUserId.ifBlank { "ALL" },
                    targetAudience = "USER",
                    category = "Live Upload Error",
                    title = "লাইভ রেকর্ডিং আপলোড ব্যর্থ: $resolvedTitle",
                    body = failedJob.errorMessage
                )
            )
            return LiveRecordingPublishResult(
                publishedVideoId = null,
                job = failedJob,
                recordingStatus = LiveRecordingPublishStatus.FAILED_RETRY.code
            )
        }

        val vidId = "vid_live_${UUID.randomUUID().toString().take(8)}"
        val publishStatus = if (requireOwnerApprovalForReplay) PublishStatus.DRAFT else PublishStatus.PUBLISHED
        dao.upsertVideo(
            VideoEntity(
                id = vidId,
                channelId = broadcast.channelId,
                title = resolvedTitle,
                description = resolvedDesc,
                contentType = ContentType.LONG,
                category = resolvedCat,
                tags = resolvedTags,
                mediaUri = mediaUri,
                thumbnailUri = resolvedThumb,
                durationSeconds = durationSec,
                isLiveRecording = true,
                isApproved = !requireOwnerApprovalForReplay,
                publishStatus = publishStatus
            )
        )

        // Publish to co-hosting channels ONLY if they explicitly gave consent
        val consents = dao.getLiveJointPublishConsentsForBroadcastSync(broadcast.id)
        consents.filter {
            it.channelId != broadcast.channelId &&
                it.consentStatus == JointPublishConsentStatus.APPROVED.code &&
                it.publishedVideoId.isBlank()
        }.forEach { consent ->
            val guestVidId = "vid_joint_${UUID.randomUUID().toString().take(8)}"
            dao.upsertVideo(
                VideoEntity(
                    id = guestVidId,
                    channelId = consent.channelId,
                    title = resolvedTitle,
                    description = resolvedDesc,
                    contentType = ContentType.LONG,
                    category = resolvedCat,
                    tags = resolvedTags,
                    mediaUri = mediaUri,
                    thumbnailUri = resolvedThumb,
                    durationSeconds = durationSec,
                    isLiveRecording = true,
                    isApproved = !requireOwnerApprovalForReplay,
                    publishStatus = publishStatus
                )
            )
            dao.upsertLiveJointPublishConsent(consent.copy(publishedVideoId = guestVidId, updatedAtMs = now))
        }

        val publishedJob = LiveRecordingPublishJobEntity(
            id = jobId,
            broadcastId = broadcast.id,
            channelId = broadcast.channelId,
            ownerUserId = broadcast.hostUserId,
            title = resolvedTitle,
            description = resolvedDesc,
            hashtags = broadcast.hashtags.ifBlank { pre?.hashtags.orEmpty() },
            tags = resolvedTags,
            thumbnailUri = resolvedThumb,
            category = resolvedCat,
            localRecordingUri = broadcast.localRecordingUri,
            cloudVideoUrl = mediaUri,
            status = LiveRecordingPublishStatus.PUBLISHED.code,
            publishedVideoId = vidId,
            updatedAtMs = now
        )
        dao.upsertLiveRecordingPublishJob(publishedJob)
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = broadcast.hostUserId.ifBlank { "ALL" },
                targetAudience = "USER",
                category = "Live Published",
                title = "লাইভ ভিডিও স্বয়ংক্রিয়ভাবে প্রকাশিত হয়েছে!",
                body = resolvedTitle
            )
        )
        return LiveRecordingPublishResult(
            publishedVideoId = vidId,
            job = publishedJob,
            recordingStatus = if (requireOwnerApprovalForReplay) "PENDING_APPROVAL" else "APPROVED_PUBLISHED"
        )
    }

    suspend fun retryFailedRecordingPublish(
        actingUserId: String?,
        jobId: String
    ): Result<LiveRecordingPublishJobEntity> = runCatching {
        val uid = actingUserId ?: error("Sign in required.")
        val job = dao.getLiveRecordingPublishJobByIdSync(jobId) ?: error("Publish job not found.")
        val user = dao.getUserById(uid) ?: error("User not found.")
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        if (!CompleteLivePermissionMatrix.isUploadRetryAllowed(gov, dao.getPlatformConfigSync(), user.isAppOwner)) {
            throw SecurityException("চেয়ারম্যান আপলোড রিট্রাই ফিচারটি বর্তমানে বন্ধ রেখেছেন।")
        }
        if (job.ownerUserId != uid && !user.isAppOwner) {
            throw SecurityException("শুধুমাত্র চ্যানেল মালিক বা ওনার রিট্রাই করতে পারবেন।")
        }
        val broadcast = dao.getLiveBroadcastById(job.broadcastId) ?: error("Broadcast not found.")
        val cleanBroadcast = broadcast.copy(
            localRecordingUri = if (broadcast.localRecordingUri == "FAIL_UPLOAD") "" else broadcast.localRecordingUri,
            autoUploadEnabled = true,
            recordingEnabled = true
        )
        dao.upsertLiveBroadcast(cleanBroadcast)
        val res = finalizeAndPublishEndedLiveRecording(
            broadcast = cleanBroadcast,
            saveAsVideo = true,
            requireOwnerApprovalForReplay = false,
            simulateUploadFailure = false
        )
        val finishedJob = res.job ?: error("Retry could not publish video.")
        dao.upsertLiveBroadcast(
            cleanBroadcast.copy(
                savedVideoId = res.publishedVideoId,
                recordingStatus = res.recordingStatus
            )
        )
        runCatching { searchEngine?.rebuildFullIndex() }
        finishedJob
    }
}

data class LiveRecordingPublishResult(
    val publishedVideoId: String?,
    val job: LiveRecordingPublishJobEntity?,
    val recordingStatus: String
)
