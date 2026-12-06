package com.example.live

import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelLivePermissionEntity
import com.example.data.local.LiveBroadcastEntity
import com.example.data.local.LiveGovernanceConfigEntity
import com.example.data.local.LiveParticipantEntity
import com.example.data.local.LivePreSettingsEntity
import com.example.data.local.LiveRoleAssignmentEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.UserEntity
import org.json.JSONArray
import org.json.JSONObject

enum class LiveGovernanceRole(val code: String, val labelBn: String, val labelEn: String) {
    CHAIRMAN_OWNER("CHAIRMAN_OWNER", "চেয়ারম্যান / ওনার", "Chairman / Owner"),
    ADMIN_MEMBER("ADMIN_MEMBER", "অ্যাডমিন সদস্য", "Admin Member"),
    LIVE_MODERATOR("LIVE_MODERATOR", "লাইভ মডারেটর", "Live Moderator"),
    CHANNEL_OWNER("CHANNEL_OWNER", "চ্যানেল মালিক", "Channel Owner"),
    GUEST_MEMBER("GUEST_MEMBER", "অতিথি সদস্য", "Guest Member"),
    VIEWER("VIEWER", "দর্শক / সদস্য", "Member / Viewer");

    companion object {
        fun fromCode(raw: String): LiveGovernanceRole =
            entries.firstOrNull { it.code.equals(raw.trim(), ignoreCase = true) } ?: VIEWER
    }
}

enum class LiveDelegatedPermission(val code: String, val labelBn: String, val labelEn: String) {
    MODERATE_CHAT("MODERATE_CHAT", "চ্যাট ও রিপোর্ট মডারেট", "Moderate Chat & Reports"),
    MANAGE_GUESTS("MANAGE_GUESTS", "গেস্ট যুক্ত/রিমুভ", "Manage Room Guests"),
    MANAGE_MICS("MANAGE_MICS", "মাইক অন/অফ নিয়ন্ত্রণ", "Control Participant Mics"),
    MANAGE_SHARED_MEDIA("MANAGE_SHARED_MEDIA", "ডকুমেন্ট/ছবি/ভিডিও অনুমতি", "Manage Shared Media Permissions"),
    STOP_ANY_LIVE("STOP_ANY_LIVE", "প্রশাসনিকভাবে লাইভ বন্ধ", "Administratively Stop Live"),
    VIEW_REPORTS("VIEW_REPORTS", "রিপোর্ট ও মনিটরিং দেখা", "Monitor Reports & Status");

    companion object {
        fun fromCsv(csv: String): Set<LiveDelegatedPermission> = csv
            .split(",")
            .mapNotNull { token ->
                val clean = token.trim()
                entries.firstOrNull { it.code.equals(clean, ignoreCase = true) }
            }
            .toSet()

        fun toCsv(perms: Collection<LiveDelegatedPermission>): String =
            perms.distinct().joinToString(",") { it.code }
    }
}

enum class LiveGovernanceAction {
    APPROVE_REVOKE_CHANNEL_LIVE,
    CONFIGURE_OWNER_LIVE_POLICY,
    ASSIGN_ADMIN_MOD_PERMISSIONS,
    STOP_ANY_LIVE_ADMIN,
    MODERATE_LIVE_REPORTS_CHAT,
    START_LIVE_BROADCAST,
    INVITE_REMOVE_GUEST,
    CONTROL_OWN_MIC,
    CONTROL_OTHER_MIC,
    SHARE_DOC_IMAGE_VIDEO,
    ANNOTATE_SHARED_MEDIA,
    REMOVE_SHARED_MEDIA,
    UPDATE_DOC_EDIT_PERMISSION,
    SEND_CHAT,
    USE_VOICE_INPUT,
    PUBLISH_OWN_RECORDING,
    CONSENT_JOINT_PUBLISH
}

enum class ChannelLiveStatus(val code: String, val labelBn: String, val labelEn: String) {
    APPROVED("APPROVED", "অনুমোদিত", "Approved"),
    PENDING("PENDING", "অপেক্ষমাণ", "Pending"),
    REVOKED("REVOKED", "বাতিলকৃত", "Revoked"),
    SUSPENDED("SUSPENDED", "সাময়িক স্থগিত", "Suspended");

    companion object {
        fun fromCode(raw: String?): ChannelLiveStatus =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class LiveSharedMediaType(val code: String, val labelBn: String, val labelEn: String) {
    NONE("NONE", "কিছু নেই", "None"),
    DOCUMENT("DOCUMENT", "ডকুমেন্ট", "Document"),
    IMAGE("IMAGE", "ছবি", "Image"),
    VIDEO("VIDEO", "ভিডিও", "Video");

    companion object {
        fun fromCode(raw: String?): LiveSharedMediaType =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class LiveAnnotationTool(val code: String, val labelBn: String, val labelEn: String) {
    POINTER("POINTER", "পয়েন্টার", "Pointer"),
    PEN("PEN", "পেন", "Pen"),
    HIGHLIGHTER("HIGHLIGHTER", "হাইলাইটার", "Highlighter"),
    UNDERLINE("UNDERLINE", "আন্ডারলাইন", "Underline"),
    CIRCLE("CIRCLE", "সার্কেল", "Circle"),
    ARROW("ARROW", "অ্যারো", "Arrow"),
    TEXT("TEXT", "টেক্সট", "Text"),
    ERASER("ERASER", "ইরেজার", "Eraser");

    companion object {
        fun fromCode(raw: String?): LiveAnnotationTool =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: POINTER
    }
}

enum class LiveRecordingPublishStatus(val code: String, val labelBn: String, val labelEn: String) {
    NONE("NONE", "রেকর্ডিং নেই", "No Recording"),
    RECORDING("RECORDING", "রেকর্ডিং চলছে", "Recording"),
    PROCESSING("PROCESSING", "প্রসেসিং হচ্ছে...", "Processing..."),
    UPLOADING("UPLOADING", "আপলোড হচ্ছে...", "Uploading..."),
    PUBLISHED("PUBLISHED", "পাবলিশ সম্পন্ন", "Published"),
    FAILED_RETRY("FAILED_RETRY", "আপলোড ব্যর্থ — রিট্রাই করুন", "Upload Failed — Retry");

    companion object {
        fun fromCode(raw: String?): LiveRecordingPublishStatus =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class JointPublishConsentStatus(val code: String, val labelBn: String, val labelEn: String) {
    PENDING("PENDING", "সম্মতি অপেক্ষমাণ", "Consent Pending"),
    APPROVED("APPROVED", "সম্মতি অনুমোদিত", "Approved"),
    DECLINED("DECLINED", "প্রত্যাখ্যাত", "Declined");

    companion object {
        fun fromCode(raw: String?): JointPublishConsentStatus =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

data class LiveAnnotationPoint(
    val x: Float,
    val y: Float
)

data class LiveAnnotationItem(
    val id: String,
    val pageNumber: Int = 1,
    val tool: LiveAnnotationTool,
    val colorHex: Long,
    val strokeWidthDp: Float,
    val points: List<LiveAnnotationPoint>,
    val text: String = "",
    val authorUserId: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

object LiveAnnotationCodec {
    fun encode(items: List<LiveAnnotationItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("page", item.pageNumber)
            obj.put("tool", item.tool.code)
            obj.put("color", item.colorHex)
            obj.put("width", item.strokeWidthDp.toDouble())
            obj.put("text", item.text)
            obj.put("author", item.authorUserId)
            obj.put("ts", item.createdAtMs)
            val pts = JSONArray()
            item.points.forEach { pt ->
                val pObj = JSONObject()
                pObj.put("x", pt.x.toDouble())
                pObj.put("y", pt.y.toDouble())
                pts.put(pObj)
            }
            obj.put("pts", pts)
            array.put(obj)
        }
        return array.toString()
    }

    fun decode(rawJson: String): List<LiveAnnotationItem> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val ptsArr = obj.optJSONArray("pts") ?: JSONArray()
                    val points = buildList {
                        for (j in 0 until ptsArr.length()) {
                            val pObj = ptsArr.optJSONObject(j) ?: continue
                            add(
                                LiveAnnotationPoint(
                                    x = pObj.optDouble("x", 0.0).toFloat().coerceIn(0f, 1f),
                                    y = pObj.optDouble("y", 0.0).toFloat().coerceIn(0f, 1f)
                                )
                            )
                        }
                    }
                    add(
                        LiveAnnotationItem(
                            id = obj.optString("id", "ann_$i"),
                            pageNumber = obj.optInt("page", 1).coerceAtLeast(1),
                            tool = LiveAnnotationTool.fromCode(obj.optString("tool")),
                            colorHex = obj.optLong("color", 0xFFEF4444),
                            strokeWidthDp = obj.optDouble("width", 4.0).toFloat(),
                            points = points,
                            text = obj.optString("text", ""),
                            authorUserId = obj.optString("author", ""),
                            createdAtMs = obj.optLong("ts", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

data class LiveVoiceLanguageOption(
    val bcp47Code: String,
    val labelBn: String,
    val labelEn: String
)

object LiveVoiceLanguageCatalog {
    val supported = listOf(
        LiveVoiceLanguageOption("bn-BD", "বাংলা (BD)", "Bengali (BD)"),
        LiveVoiceLanguageOption("en-US", "English (US)", "English (US)"),
        LiveVoiceLanguageOption("hi-IN", "हिन्दी (IN)", "Hindi (IN)"),
        LiveVoiceLanguageOption("ur-PK", "اردو (PK)", "Urdu (PK)"),
        LiveVoiceLanguageOption("ar-SA", "العربية (SA)", "Arabic (SA)"),
        LiveVoiceLanguageOption("es-ES", "Español", "Spanish"),
        LiveVoiceLanguageOption("fr-FR", "Français", "French")
    )

    fun resolveLabel(code: String, isBn: Boolean): String {
        val found = supported.firstOrNull { it.bcp47Code.equals(code, ignoreCase = true) }
        return if (found != null) {
            if (isBn) found.labelBn else found.labelEn
        } else {
            code.ifBlank { "bn-BD" }
        }
    }
}

object CompleteLivePermissionMatrix {

    fun resolveEffectiveRole(
        user: UserEntity?,
        channel: ChannelEntity?,
        broadcast: LiveBroadcastEntity?,
        participant: LiveParticipantEntity?,
        assignments: List<LiveRoleAssignmentEntity>
    ): LiveGovernanceRole {
        if (user == null) return LiveGovernanceRole.VIEWER
        if (user.isAppOwner) return LiveGovernanceRole.CHAIRMAN_OWNER
        val activeAssignments = assignments.filter {
            it.userId == user.id &&
                it.isActive &&
                (it.broadcastId == "GLOBAL" || broadcast == null || it.broadcastId == broadcast.id)
        }
        val isRoomHost = broadcast != null && (
            broadcast.hostUserId == user.id ||
                (channel != null && channel.id == broadcast.channelId)
            )
        if (isRoomHost) return LiveGovernanceRole.CHANNEL_OWNER
        if (user.isAdmin || activeAssignments.any { it.role == LiveGovernanceRole.ADMIN_MEMBER.code }) {
            return LiveGovernanceRole.ADMIN_MEMBER
        }
        if (activeAssignments.any { it.role == LiveGovernanceRole.LIVE_MODERATOR.code }) {
            return LiveGovernanceRole.LIVE_MODERATOR
        }
        if (participant != null && participant.userId == user.id) {
            return if (participant.role == LiveParticipantRole.HOST.code) {
                LiveGovernanceRole.CHANNEL_OWNER
            } else {
                LiveGovernanceRole.GUEST_MEMBER
            }
        }
        if (channel != null && channel.ownerUserId == user.id) {
            return LiveGovernanceRole.CHANNEL_OWNER
        }
        return LiveGovernanceRole.VIEWER
    }

    fun resolveGrantedDelegatedPermissions(
        user: UserEntity?,
        broadcastId: String?,
        assignments: List<LiveRoleAssignmentEntity>,
        governance: LiveGovernanceConfigEntity
    ): Set<LiveDelegatedPermission> {
        if (user == null) return emptySet()
        if (user.isAppOwner) return LiveDelegatedPermission.entries.toSet()

        val matching = assignments.filter {
            it.userId == user.id &&
                it.isActive &&
                (it.broadcastId == "GLOBAL" || (broadcastId != null && it.broadcastId == broadcastId))
        }
        val fromAssignments = matching.flatMap { LiveDelegatedPermission.fromCsv(it.grantedPermissionsCsv) }.toSet()
        if (fromAssignments.isNotEmpty()) {
            return fromAssignments.filter { perm ->
                when (perm) {
                    LiveDelegatedPermission.MODERATE_CHAT -> governance.liveChatModerationEnabled
                    LiveDelegatedPermission.MANAGE_MICS -> governance.micControlEnabled
                    LiveDelegatedPermission.MANAGE_SHARED_MEDIA -> governance.docImageVideoSharingEnabled
                    else -> true
                }
            }.toSet()
        }
        // Standard Admin default delegated permissions when Admin permission control is ON
        if (user.isAdmin && governance.adminPermissionControlEnabled) {
            return buildSet {
                if (governance.liveChatModerationEnabled) add(LiveDelegatedPermission.MODERATE_CHAT)
                add(LiveDelegatedPermission.VIEW_REPORTS)
            }
        }
        return emptySet()
    }

    fun isAllowed(
        role: LiveGovernanceRole,
        action: LiveGovernanceAction,
        governance: LiveGovernanceConfigEntity,
        delegated: Set<LiveDelegatedPermission> = emptySet(),
        isSelfTarget: Boolean = false,
        isPresenter: Boolean = false,
        isEditableParticipant: Boolean = false,
        hasChannelLiveApproval: Boolean = false
    ): Boolean {
        return when (action) {
            LiveGovernanceAction.APPROVE_REVOKE_CHANNEL_LIVE,
            LiveGovernanceAction.CONFIGURE_OWNER_LIVE_POLICY,
            LiveGovernanceAction.ASSIGN_ADMIN_MOD_PERMISSIONS -> role == LiveGovernanceRole.CHAIRMAN_OWNER

            LiveGovernanceAction.STOP_ANY_LIVE_ADMIN -> when (role) {
                LiveGovernanceRole.CHAIRMAN_OWNER -> true
                LiveGovernanceRole.ADMIN_MEMBER ->
                    governance.adminPermissionControlEnabled && LiveDelegatedPermission.STOP_ANY_LIVE in delegated
                else -> false
            }

            LiveGovernanceAction.MODERATE_LIVE_REPORTS_CHAT -> {
                if (!governance.liveChatModerationEnabled && role != LiveGovernanceRole.CHAIRMAN_OWNER) {
                    false
                } else {
                    when (role) {
                        LiveGovernanceRole.CHAIRMAN_OWNER,
                        LiveGovernanceRole.CHANNEL_OWNER -> true
                        LiveGovernanceRole.ADMIN_MEMBER ->
                            governance.adminPermissionControlEnabled && LiveDelegatedPermission.MODERATE_CHAT in delegated
                        LiveGovernanceRole.LIVE_MODERATOR ->
                            governance.moderatorPermissionControlEnabled && LiveDelegatedPermission.MODERATE_CHAT in delegated
                        LiveGovernanceRole.GUEST_MEMBER,
                        LiveGovernanceRole.VIEWER -> false
                    }
                }
            }

            LiveGovernanceAction.START_LIVE_BROADCAST ->
                role in setOf(LiveGovernanceRole.CHAIRMAN_OWNER, LiveGovernanceRole.CHANNEL_OWNER) && hasChannelLiveApproval

            LiveGovernanceAction.INVITE_REMOVE_GUEST -> {
                val inviteFeatureAllowed = isSelfTarget || LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance,
                    null,
                    LiveManagementFeatureKey.GUEST_PERMISSION,
                    role == LiveGovernanceRole.CHAIRMAN_OWNER
                )
                if (!inviteFeatureAllowed) false
                else when (role) {
                    LiveGovernanceRole.CHAIRMAN_OWNER,
                    LiveGovernanceRole.CHANNEL_OWNER -> true
                    LiveGovernanceRole.LIVE_MODERATOR ->
                        governance.moderatorPermissionControlEnabled && LiveDelegatedPermission.MANAGE_GUESTS in delegated
                    LiveGovernanceRole.ADMIN_MEMBER ->
                        governance.adminPermissionControlEnabled && LiveDelegatedPermission.MANAGE_GUESTS in delegated
                    LiveGovernanceRole.GUEST_MEMBER -> isSelfTarget
                    LiveGovernanceRole.VIEWER -> false
                }
            }

            LiveGovernanceAction.CONTROL_OWN_MIC ->
                LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance,
                    null,
                    LiveManagementFeatureKey.MIC_CONTROL,
                    role == LiveGovernanceRole.CHAIRMAN_OWNER
                ) && (isSelfTarget || role == LiveGovernanceRole.CHAIRMAN_OWNER)

            LiveGovernanceAction.CONTROL_OTHER_MIC -> {
                val micOk = LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance,
                    null,
                    LiveManagementFeatureKey.MIC_CONTROL,
                    role == LiveGovernanceRole.CHAIRMAN_OWNER
                )
                if (!micOk) false
                else when (role) {
                    LiveGovernanceRole.CHAIRMAN_OWNER,
                    LiveGovernanceRole.CHANNEL_OWNER -> true
                    LiveGovernanceRole.LIVE_MODERATOR ->
                        governance.moderatorPermissionControlEnabled && LiveDelegatedPermission.MANAGE_MICS in delegated
                    LiveGovernanceRole.ADMIN_MEMBER ->
                        governance.adminPermissionControlEnabled && LiveDelegatedPermission.MANAGE_MICS in delegated
                    LiveGovernanceRole.GUEST_MEMBER,
                    LiveGovernanceRole.VIEWER -> isSelfTarget
                }
            }

            LiveGovernanceAction.SHARE_DOC_IMAGE_VIDEO -> {
                val isOwner = role == LiveGovernanceRole.CHAIRMAN_OWNER
                val anyMediaEnabled = LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance, null, LiveManagementFeatureKey.DOCUMENT_SHARING, isOwner
                ) || LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance, null, LiveManagementFeatureKey.IMAGE_SHARING, isOwner
                ) || LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance, null, LiveManagementFeatureKey.VIDEO_SHARING, isOwner
                )
                if (!governance.docImageVideoSharingEnabled && !anyMediaEnabled) false
                else if (!anyMediaEnabled) false
                else when (role) {
                    LiveGovernanceRole.CHAIRMAN_OWNER,
                    LiveGovernanceRole.CHANNEL_OWNER -> true
                    LiveGovernanceRole.LIVE_MODERATOR ->
                        governance.moderatorPermissionControlEnabled && LiveDelegatedPermission.MANAGE_SHARED_MEDIA in delegated
                    LiveGovernanceRole.ADMIN_MEMBER ->
                        governance.adminPermissionControlEnabled && LiveDelegatedPermission.MANAGE_SHARED_MEDIA in delegated
                    LiveGovernanceRole.GUEST_MEMBER -> isEditableParticipant
                    LiveGovernanceRole.VIEWER -> false
                }
            }

            LiveGovernanceAction.ANNOTATE_SHARED_MEDIA -> {
                val isOwner = role == LiveGovernanceRole.CHAIRMAN_OWNER
                val editAllowed = LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance, null, LiveManagementFeatureKey.DOCUMENT_EDITING, isOwner
                )
                val sharingAllowed = governance.docImageVideoSharingEnabled || isOwner
                if (!sharingAllowed || !editAllowed) false
                else when (role) {
                    LiveGovernanceRole.CHAIRMAN_OWNER,
                    LiveGovernanceRole.CHANNEL_OWNER -> true
                    LiveGovernanceRole.LIVE_MODERATOR ->
                        isPresenter || (governance.moderatorPermissionControlEnabled && LiveDelegatedPermission.MANAGE_SHARED_MEDIA in delegated)
                    LiveGovernanceRole.GUEST_MEMBER -> isPresenter || isEditableParticipant
                    LiveGovernanceRole.ADMIN_MEMBER ->
                        governance.adminPermissionControlEnabled && LiveDelegatedPermission.MANAGE_SHARED_MEDIA in delegated
                    LiveGovernanceRole.VIEWER -> false
                }
            }

            LiveGovernanceAction.REMOVE_SHARED_MEDIA -> when (role) {
                LiveGovernanceRole.CHAIRMAN_OWNER,
                LiveGovernanceRole.CHANNEL_OWNER -> true
                LiveGovernanceRole.LIVE_MODERATOR ->
                    isPresenter || (governance.moderatorPermissionControlEnabled && LiveDelegatedPermission.MANAGE_SHARED_MEDIA in delegated)
                LiveGovernanceRole.ADMIN_MEMBER ->
                    governance.adminPermissionControlEnabled && LiveDelegatedPermission.MANAGE_SHARED_MEDIA in delegated
                LiveGovernanceRole.GUEST_MEMBER -> isPresenter
                LiveGovernanceRole.VIEWER -> false
            }

            LiveGovernanceAction.UPDATE_DOC_EDIT_PERMISSION -> when (role) {
                LiveGovernanceRole.CHAIRMAN_OWNER,
                LiveGovernanceRole.CHANNEL_OWNER -> true
                LiveGovernanceRole.LIVE_MODERATOR ->
                    governance.moderatorPermissionControlEnabled && LiveDelegatedPermission.MANAGE_SHARED_MEDIA in delegated
                else -> false
            }

            LiveGovernanceAction.SEND_CHAT -> LiveFeatureStatusCodec.isFeatureAllowedForActor(
                governance, null, LiveManagementFeatureKey.LIVE_CHAT, role == LiveGovernanceRole.CHAIRMAN_OWNER
            )

            LiveGovernanceAction.USE_VOICE_INPUT -> {
                val isOwner = role == LiveGovernanceRole.CHAIRMAN_OWNER
                LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance, null, LiveManagementFeatureKey.LIVE_CHAT, isOwner
                ) && LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance, null, LiveManagementFeatureKey.VOICE_INPUT, isOwner
                )
            }

            LiveGovernanceAction.PUBLISH_OWN_RECORDING ->
                LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance, null, LiveManagementFeatureKey.CHANNEL_PUBLISH, role == LiveGovernanceRole.CHAIRMAN_OWNER
                ) && (role == LiveGovernanceRole.CHANNEL_OWNER || role == LiveGovernanceRole.CHAIRMAN_OWNER)

            LiveGovernanceAction.CONSENT_JOINT_PUBLISH ->
                LiveFeatureStatusCodec.isFeatureAllowedForActor(
                    governance, null, LiveManagementFeatureKey.CHANNEL_PUBLISH, role == LiveGovernanceRole.CHAIRMAN_OWNER
                ) && role in setOf(
                    LiveGovernanceRole.CHANNEL_OWNER,
                    LiveGovernanceRole.GUEST_MEMBER,
                    LiveGovernanceRole.CHAIRMAN_OWNER
                )
        }
    }

    fun isFeatureAllowedForActor(
        governance: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity?,
        key: LiveManagementFeatureKey,
        isAppOwner: Boolean = false
    ): Boolean = LiveFeatureStatusCodec.isFeatureAllowedForActor(governance, platform, key, isAppOwner)

    fun isSharedMediaTypeAllowed(
        governance: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity? = null,
        mediaType: LiveSharedMediaType,
        isAppOwner: Boolean = false
    ): Boolean {
        val key = when (mediaType) {
            LiveSharedMediaType.DOCUMENT -> LiveManagementFeatureKey.DOCUMENT_SHARING
            LiveSharedMediaType.IMAGE -> LiveManagementFeatureKey.IMAGE_SHARING
            LiveSharedMediaType.VIDEO -> LiveManagementFeatureKey.VIDEO_SHARING
            LiveSharedMediaType.NONE -> return true
        }
        return LiveFeatureStatusCodec.isFeatureAllowedForActor(governance, platform, key, isAppOwner)
    }

    fun isCameraControlAllowed(
        governance: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity? = null,
        isAppOwner: Boolean = false
    ): Boolean = LiveFeatureStatusCodec.isFeatureAllowedForActor(
        governance, platform, LiveManagementFeatureKey.CAMERA_CONTROL, isAppOwner
    )

    fun isVoiceLanguageAllowed(
        governance: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity? = null,
        isAppOwner: Boolean = false
    ): Boolean = LiveFeatureStatusCodec.isFeatureAllowedForActor(
        governance, platform, LiveManagementFeatureKey.VOICE_LANGUAGE, isAppOwner
    )

    fun isUploadRetryAllowed(
        governance: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity? = null,
        isAppOwner: Boolean = false
    ): Boolean = LiveFeatureStatusCodec.isFeatureAllowedForActor(
        governance, platform, LiveManagementFeatureKey.UPLOAD_RETRY, isAppOwner
    )

    fun isBlockUserAllowed(
        governance: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity? = null,
        isAppOwner: Boolean = false
    ): Boolean = LiveFeatureStatusCodec.isFeatureAllowedForActor(
        governance, platform, LiveManagementFeatureKey.BLOCK_USER, isAppOwner
    )

    fun isReportControlAllowed(
        governance: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity? = null,
        isAppOwner: Boolean = false
    ): Boolean = LiveFeatureStatusCodec.isFeatureAllowedForActor(
        governance, platform, LiveManagementFeatureKey.REPORT_CONTROL, isAppOwner
    )

    fun isAdultContentFilterActive(
        governance: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity? = null
    ): Boolean = LiveFeatureStatusCodec.statusOf(
        governance, platform, LiveManagementFeatureKey.ADULT_CONTENT_FILTER
    ) != LiveFeatureStatus.OFF

    fun isGuestInvitationAllowed(
        governance: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity? = null,
        isAppOwner: Boolean = false
    ): Boolean = LiveFeatureStatusCodec.isFeatureAllowedForActor(
        governance, platform, LiveManagementFeatureKey.GUEST_PERMISSION, isAppOwner
    )

    fun isChannelApprovalFeatureActive(
        governance: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity? = null,
        isAppOwner: Boolean = false
    ): Boolean = LiveFeatureStatusCodec.isFeatureAllowedForActor(
        governance, platform, LiveManagementFeatureKey.CHANNEL_APPROVAL, isAppOwner
    )

    fun effectiveChannelLiveStatus(
        channel: ChannelEntity?,
        permission: ChannelLivePermissionEntity?,
        governance: LiveGovernanceConfigEntity
    ): ChannelLiveStatus {
        if (channel == null || !channel.isApproved || channel.isChannelInactiveSuspended) {
            return ChannelLiveStatus.SUSPENDED
        }
        if (permission != null) {
            return ChannelLiveStatus.fromCode(permission.status)
        }
        return if (governance.requireExplicitChannelLiveApproval) {
            ChannelLiveStatus.PENDING
        } else {
            ChannelLiveStatus.APPROVED
        }
    }
}

object LivePreSettingsHelper {
    fun parseCsv(csv: String): List<String> =
        csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun joinCsv(ids: Collection<String>): String =
        ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")

    fun buildDefaultPreSettings(channel: ChannelEntity, ownerUserId: String): LivePreSettingsEntity =
        LivePreSettingsEntity(
            channelId = channel.id,
            ownerUserId = ownerUserId,
            title = "${channel.name} Live",
            category = channel.category.ifBlank { "Tech" }
        )

    fun resolveReplayMetadata(
        broadcast: LiveBroadcastEntity,
        preSettings: LivePreSettingsEntity?
    ): Triple<String, String, String> {
        val title = broadcast.title.ifBlank { preSettings?.title.orEmpty() }.ifBlank { "${broadcast.channelName} Live Replay" }
        val descParts = buildList {
            val baseDesc = broadcast.description.ifBlank { preSettings?.description.orEmpty() }.trim()
            if (baseDesc.isNotBlank()) add(baseDesc)
            val hashtags = broadcast.hashtags.ifBlank { preSettings?.hashtags.orEmpty() }.trim()
            if (hashtags.isNotBlank()) add(hashtags)
            if (isEmpty()) add("Saved live broadcast from ${broadcast.channelName}. Peak viewers: ${broadcast.peakViewers}.")
        }
        val tags = listOf(
            broadcast.tags.ifBlank { preSettings?.tags.orEmpty() },
            broadcast.hashtags.ifBlank { preSettings?.hashtags.orEmpty() },
            "live,replay"
        )
            .flatMap { it.split(",", " ") }
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
        return Triple(title, descParts.joinToString("\n\n"), tags)
    }
}
