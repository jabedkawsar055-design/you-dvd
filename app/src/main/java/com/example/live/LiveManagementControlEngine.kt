package com.example.live

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.ai.ContentAndSecurityScanner
import com.example.cloud.CloudHealthSnapshot
import com.example.data.local.LiveFeatureChangeLogEntity
import com.example.data.local.LiveGovernanceConfigEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.TuboxDao
import com.example.cloud.StorageUploadService
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class LiveFeatureStatus(
    val code: String,
    val labelBn: String,
    val labelEn: String
) {
    ON("ON", "চালু", "ON"),
    OFF("OFF", "বন্ধ", "OFF"),
    TESTING("TESTING", "পরীক্ষাধীন", "TESTING");

    companion object {
        fun fromCode(raw: String?): LiveFeatureStatus =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: ON
    }
}

enum class LiveFeatureCategory(
    val code: String,
    val titleEn: String,
    val titleBn: String
) {
    LIVE_FEATURES("LIVE_FEATURES", "Live Features", "লাইভ ফিচার"),
    COMMUNICATION("COMMUNICATION", "Communication", "যোগাযোগ ও ভয়েস"),
    RECORDING_UPLOAD("RECORDING_UPLOAD", "Recording & Upload", "রেকর্ডিং ও আপলোড"),
    MODERATION_SECURITY("MODERATION_SECURITY", "Moderation & Security", "মডারেশন ও নিরাপত্তা"),
    LIVE_PERMISSIONS("LIVE_PERMISSIONS", "Live Management", "চ্যানেল ও অ্যাডমিন অনুমতি"),
    OTHER_SETTINGS("OTHER_SETTINGS", "Other Settings", "অন্যান্য সেটিংস")
}

enum class LiveManagementFeatureKey(
    val code: String,
    val category: LiveFeatureCategory,
    val titleEn: String,
    val titleBn: String,
    val descriptionBn: String,
    val requiresCloudServer: Boolean = false,
    val requiresDevicePermissions: Boolean = false,
    val isNumericOrSelector: Boolean = false
) {
    MULTI_GUEST_LIVE(
        code = "MULTI_GUEST_LIVE",
        category = LiveFeatureCategory.LIVE_FEATURES,
        titleEn = "Multi-Guest Live",
        titleBn = "মাল্টি-গেস্ট লাইভ",
        descriptionBn = "একসাথে ২ থেকে ১০ জন চ্যানেল অতিথি যুক্ত হয়ে লাইভ করার সুবিধা",
        requiresCloudServer = true,
        requiresDevicePermissions = true
    ),
    MAX_GUEST_LIMIT(
        code = "MAX_GUEST_LIMIT",
        category = LiveFeatureCategory.LIVE_FEATURES,
        titleEn = "Max Guest Limit",
        titleBn = "সর্বোচ্চ গেস্ট সীমা",
        descriptionBn = "একটি লাইভে Host সহ সর্বোচ্চ কতজন যুক্ত হতে পারবেন (১–১০)",
        isNumericOrSelector = true
    ),
    DOCUMENT_SHARING(
        code = "DOCUMENT_SHARING",
        category = LiveFeatureCategory.LIVE_FEATURES,
        titleEn = "Document Sharing",
        titleBn = "ডকুমেন্ট শেয়ার",
        descriptionBn = "লাইভ স্টেজে PDF/DOC স্লাইড ও পেজ শেয়ার করার সুবিধা",
        requiresCloudServer = true
    ),
    IMAGE_SHARING(
        code = "IMAGE_SHARING",
        category = LiveFeatureCategory.LIVE_FEATURES,
        titleEn = "Image Sharing",
        titleBn = "ছবি শেয়ার",
        descriptionBn = "লাইভ স্টেজে ছবি প্রদর্শনের সুবিধা",
        requiresCloudServer = true
    ),
    VIDEO_SHARING(
        code = "VIDEO_SHARING",
        category = LiveFeatureCategory.LIVE_FEATURES,
        titleEn = "Video Sharing",
        titleBn = "ভিডিও শেয়ার",
        descriptionBn = "লাইভ স্টেজে ভিডিও প্লে ও শেয়ার করার সুবিধা",
        requiresCloudServer = true
    ),
    DOCUMENT_EDITING(
        code = "DOCUMENT_EDITING",
        category = LiveFeatureCategory.LIVE_FEATURES,
        titleEn = "Document Editing",
        titleBn = "ডকুমেন্ট এডিটিং",
        descriptionBn = "লাইভে শেয়ারকৃত ডকুমেন্টে পেন, হাইলাইটার, টেক্সট ও ইরেজার দিয়ে অ্যানোটেশন",
        requiresCloudServer = true
    ),

    LIVE_CHAT(
        code = "LIVE_CHAT",
        category = LiveFeatureCategory.COMMUNICATION,
        titleEn = "Live Chat",
        titleBn = "লাইভ চ্যাট",
        descriptionBn = "লাইভ দর্শক ও অংশগ্রহণকারীদের রিয়েল-টাইম মেসেজ পাঠানো",
        requiresCloudServer = true
    ),
    VOICE_INPUT(
        code = "VOICE_INPUT",
        category = LiveFeatureCategory.COMMUNICATION,
        titleEn = "Voice Input",
        titleBn = "ভয়েস ইনপুট",
        descriptionBn = "মাইক্রোফোনে কথা বলে বাংলা বা ইংরেজিতে চ্যাট লেখা",
        requiresDevicePermissions = true
    ),
    VOICE_LANGUAGE(
        code = "VOICE_LANGUAGE",
        category = LiveFeatureCategory.COMMUNICATION,
        titleEn = "Language Select",
        titleBn = "ভাষা নির্বাচন (Voice)",
        descriptionBn = "ভয়েস ইনপুটের ডিফল্ট ভাষা নির্ধারণ ও নির্বাচন অনুমোদন",
        requiresDevicePermissions = true,
        isNumericOrSelector = true
    ),
    MIC_CONTROL(
        code = "MIC_CONTROL",
        category = LiveFeatureCategory.COMMUNICATION,
        titleEn = "Mic Control",
        titleBn = "মাইক নিয়ন্ত্রণ",
        descriptionBn = "হোস্ট ও অতিথিদের মাইক্রোফোন মিউট/আনমিউট নিয়ন্ত্রণ",
        requiresDevicePermissions = true
    ),
    CAMERA_CONTROL(
        code = "CAMERA_CONTROL",
        category = LiveFeatureCategory.COMMUNICATION,
        titleEn = "Camera Control",
        titleBn = "ক্যামেরা নিয়ন্ত্রণ",
        descriptionBn = "লাইভ চলাকালীন ক্যামেরা অন/অফ ও ফ্লিপ নিয়ন্ত্রণ",
        requiresDevicePermissions = true
    ),

    LIVE_RECORDING(
        code = "LIVE_RECORDING",
        category = LiveFeatureCategory.RECORDING_UPLOAD,
        titleEn = "Live Recording",
        titleBn = "লাইভ রেকর্ডিং",
        descriptionBn = "লাইভ অনুষ্ঠান রেকর্ড করে সংরক্ষণের ব্যবস্থা",
        requiresDevicePermissions = true
    ),
    AUTO_UPLOAD(
        code = "AUTO_UPLOAD",
        category = LiveFeatureCategory.RECORDING_UPLOAD,
        titleEn = "Auto Upload",
        titleBn = "স্বয়ংক্রিয় আপলোড",
        descriptionBn = "লাইভ শেষ হলে স্বয়ংক্রিয়ভাবে আপলোড প্রক্রিয়া শুরু",
        requiresCloudServer = true
    ),
    CHANNEL_PUBLISH(
        code = "CHANNEL_PUBLISH",
        category = LiveFeatureCategory.RECORDING_UPLOAD,
        titleEn = "Channel Publish",
        titleBn = "চ্যানেল পাবলিশ",
        descriptionBn = "রেকর্ডকৃত লাইভ নিজস্ব চ্যানেল ও সম্মতিপ্রাপ্ত সহ-আয়োজক চ্যানেলে প্রকাশ",
        requiresCloudServer = true
    ),
    UPLOAD_RETRY(
        code = "UPLOAD_RETRY",
        category = LiveFeatureCategory.RECORDING_UPLOAD,
        titleEn = "Upload Retry",
        titleBn = "আপলোড রিট্রাই",
        descriptionBn = "আপলোড ব্যর্থ হলে পুনরায় চেষ্টা (Retry) করে প্রকাশ করার সুবিধা",
        requiresCloudServer = true
    ),

    COMMENT_MODERATION(
        code = "COMMENT_MODERATION",
        category = LiveFeatureCategory.MODERATION_SECURITY,
        titleEn = "Comment Moderation",
        titleBn = "মন্তব্য মডারেশন",
        descriptionBn = "লাইভ চ্যাট মন্তব্য মুছে ফেলা ও মডারেটর নিয়ন্ত্রণ",
        requiresCloudServer = true
    ),
    BLOCK_USER(
        code = "BLOCK_USER",
        category = LiveFeatureCategory.MODERATION_SECURITY,
        titleEn = "Block User",
        titleBn = "ইউজার ব্লক",
        descriptionBn = "বিশৃঙ্খল ব্যবহারকারীকে লাইভ চ্যাট থেকে ব্লক ও আনব্লক করা",
        requiresCloudServer = true
    ),
    REPORT_CONTROL(
        code = "REPORT_CONTROL",
        category = LiveFeatureCategory.MODERATION_SECURITY,
        titleEn = "Report Control",
        titleBn = "রিপোর্ট নিয়ন্ত্রণ",
        descriptionBn = "লাইভ চ্যাট ও কনটেন্ট রিপোর্ট জমা নেওয়া ও পর্যালোচনা",
        requiresCloudServer = true
    ),
    ADULT_CONTENT_FILTER(
        code = "ADULT_CONTENT_FILTER",
        category = LiveFeatureCategory.MODERATION_SECURITY,
        titleEn = "Adult Content Filter",
        titleBn = "অ্যাডাল্ট কনটেন্ট ফিল্টার",
        descriptionBn = "অশ্লীল, গালিগালাজ ও ১৮+ ক্ষতিকর চ্যাট/বিষয়বস্তু স্বয়ংক্রিয়ভাবে আটকানো"
    ),

    CHANNEL_APPROVAL(
        code = "CHANNEL_APPROVAL",
        category = LiveFeatureCategory.LIVE_PERMISSIONS,
        titleEn = "Channel Approval",
        titleBn = "চ্যানেল অনুমোদন",
        descriptionBn = "চ্যানেলের লাইভ করার অনুমতি দেওয়া, বাতিল বা স্থগিত করা",
        requiresCloudServer = true
    ),
    ADMIN_PERMISSION(
        code = "ADMIN_PERMISSION",
        category = LiveFeatureCategory.LIVE_PERMISSIONS,
        titleEn = "Admin Permission",
        titleBn = "অ্যাডমিন অনুমতি",
        descriptionBn = "নির্ধারিত অ্যাডমিনদের লাইভ মডারেশন ও জরুরি স্টপ ক্ষমতা"
    ),
    MODERATOR_PERMISSION(
        code = "MODERATOR_PERMISSION",
        category = LiveFeatureCategory.LIVE_PERMISSIONS,
        titleEn = "Moderator Permission",
        titleBn = "মডারেটর অনুমতি",
        descriptionBn = "লাইভ মডারেটরদের চ্যাট, গেস্ট ও মাইক পরিচালনার ক্ষমতা"
    ),
    GUEST_PERMISSION(
        code = "GUEST_PERMISSION",
        category = LiveFeatureCategory.LIVE_PERMISSIONS,
        titleEn = "Guest Permission",
        titleBn = "অতিথি ইনভাইট অনুমতি",
        descriptionBn = "লাইভে অতিথি চ্যানেল ইনভাইট পাঠানো ও রুম গেস্ট অনুমোদন",
        requiresCloudServer = true
    ),

    MASTER_LIVE(
        code = "MASTER_LIVE",
        category = LiveFeatureCategory.OTHER_SETTINGS,
        titleEn = "Master Live Streaming",
        titleBn = "মাস্টার লাইভ স্ট্রিমিং",
        descriptionBn = "সম্পূর্ণ অ্যাপের মূল লাইভ স্ট্রিমিং সুইচ",
        requiresCloudServer = true
    ),
    LIVE_BANNER(
        code = "LIVE_BANNER",
        category = LiveFeatureCategory.OTHER_SETTINGS,
        titleEn = "Live Banner",
        titleBn = "লাইভ ব্যানার",
        descriptionBn = "লাইভ ড্যাশবোর্ড ও হোম লাইভ ব্যানার প্রদর্শন"
    ),
    HOME_LIVE_SECTION(
        code = "HOME_LIVE_SECTION",
        category = LiveFeatureCategory.OTHER_SETTINGS,
        titleEn = "Home Live Section",
        titleBn = "হোম লাইভ সেকশন",
        descriptionBn = "হোম পেজে চলমান লাইভ কার্ড প্রদর্শন"
    ),
    SHORT_VIDEO_SECTION(
        code = "SHORT_VIDEO_SECTION",
        category = LiveFeatureCategory.OTHER_SETTINGS,
        titleEn = "Short Video Section",
        titleBn = "শর্ট ভিডিও সেকশন",
        descriptionBn = "হোম পেজ ও নেভিগেশনে শর্ট ভিডিও সেকশন প্রদর্শন"
    ),
    RECOMMENDATION(
        code = "RECOMMENDATION",
        category = LiveFeatureCategory.OTHER_SETTINGS,
        titleEn = "Recommendation",
        titleBn = "লাইভ রিকমেন্ডেশন",
        descriptionBn = "দর্শকদের জন্য লাইভ ও যৌথ লাইভ সাজেস্ট করা"
    );

    companion object {
        fun fromCode(raw: String?): LiveManagementFeatureKey? =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) }
    }
}

object LiveFeatureStatusCodec {

    fun defaultStatuses(): Map<LiveManagementFeatureKey, LiveFeatureStatus> =
        LiveManagementFeatureKey.entries.associateWith { LiveFeatureStatus.ON }

    fun encode(map: Map<LiveManagementFeatureKey, LiveFeatureStatus>): String {
        val obj = JSONObject()
        LiveManagementFeatureKey.entries.forEach { key ->
            val st = map[key] ?: LiveFeatureStatus.ON
            obj.put(key.code, st.code)
        }
        return obj.toString()
    }

    fun decodeRawMap(rawJson: String): Map<LiveManagementFeatureKey, LiveFeatureStatus> {
        if (rawJson.isBlank() || rawJson == "{}") return emptyMap()
        return runCatching {
            val obj = JSONObject(rawJson)
            buildMap {
                LiveManagementFeatureKey.entries.forEach { key ->
                    if (obj.has(key.code)) {
                        put(key, LiveFeatureStatus.fromCode(obj.optString(key.code)))
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun booleanForKey(
        gov: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity?,
        key: LiveManagementFeatureKey
    ): Boolean = when (key) {
        LiveManagementFeatureKey.MULTI_GUEST_LIVE -> gov.multiGuestLiveEnabled
        LiveManagementFeatureKey.MAX_GUEST_LIMIT -> gov.maxGuestsLimit > 0
        LiveManagementFeatureKey.DOCUMENT_SHARING -> gov.documentSharingEnabled && gov.docImageVideoSharingEnabled
        LiveManagementFeatureKey.IMAGE_SHARING -> gov.imageSharingEnabled && gov.docImageVideoSharingEnabled
        LiveManagementFeatureKey.VIDEO_SHARING -> gov.videoSharingEnabled && gov.docImageVideoSharingEnabled
        LiveManagementFeatureKey.DOCUMENT_EDITING -> gov.docEditingPermissionEnabled
        LiveManagementFeatureKey.LIVE_CHAT -> gov.liveChatEnabled
        LiveManagementFeatureKey.VOICE_INPUT -> gov.voiceInputEnabled
        LiveManagementFeatureKey.VOICE_LANGUAGE -> gov.voiceLanguageEnabled
        LiveManagementFeatureKey.MIC_CONTROL -> gov.micControlEnabled
        LiveManagementFeatureKey.CAMERA_CONTROL -> gov.cameraControlEnabled
        LiveManagementFeatureKey.LIVE_RECORDING -> gov.liveRecordingEnabled
        LiveManagementFeatureKey.AUTO_UPLOAD -> gov.autoUploadAfterLiveEnabled
        LiveManagementFeatureKey.CHANNEL_PUBLISH -> gov.channelPublishingPermissionEnabled
        LiveManagementFeatureKey.UPLOAD_RETRY -> gov.uploadRetryEnabled
        LiveManagementFeatureKey.COMMENT_MODERATION -> gov.liveChatModerationEnabled
        LiveManagementFeatureKey.BLOCK_USER -> gov.blockUserEnabled
        LiveManagementFeatureKey.REPORT_CONTROL -> gov.reportControlEnabled
        LiveManagementFeatureKey.ADULT_CONTENT_FILTER -> gov.adultContentFilterEnabled
        LiveManagementFeatureKey.CHANNEL_APPROVAL -> gov.channelApprovalEnabled
        LiveManagementFeatureKey.ADMIN_PERMISSION -> gov.adminPermissionControlEnabled
        LiveManagementFeatureKey.MODERATOR_PERMISSION -> gov.moderatorPermissionControlEnabled
        LiveManagementFeatureKey.GUEST_PERMISSION -> gov.guestInvitationEnabled
        LiveManagementFeatureKey.MASTER_LIVE -> gov.liveStreamingEnabled && (platform?.liveStreamingEnabled ?: true)
        LiveManagementFeatureKey.LIVE_BANNER -> gov.liveBannerEnabled
        LiveManagementFeatureKey.HOME_LIVE_SECTION -> platform?.homeLiveFeedEnabled ?: true
        LiveManagementFeatureKey.SHORT_VIDEO_SECTION -> platform?.shortsEnabled ?: true
        LiveManagementFeatureKey.RECOMMENDATION -> gov.liveRecommendationEnabled
    }

    fun statusOf(
        gov: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity?,
        key: LiveManagementFeatureKey
    ): LiveFeatureStatus {
        val boolEnabled = booleanForKey(gov, platform, key)
        val parsed = decodeRawMap(gov.featureStatesJson)[key]
        return when (parsed) {
            LiveFeatureStatus.TESTING -> if (boolEnabled) LiveFeatureStatus.ON else LiveFeatureStatus.TESTING
            LiveFeatureStatus.OFF -> if (boolEnabled) LiveFeatureStatus.ON else LiveFeatureStatus.OFF
            LiveFeatureStatus.ON -> if (boolEnabled) LiveFeatureStatus.ON else LiveFeatureStatus.OFF
            null -> if (boolEnabled) LiveFeatureStatus.ON else LiveFeatureStatus.OFF
        }
    }

    fun resolveAll(
        gov: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity?
    ): Map<LiveManagementFeatureKey, LiveFeatureStatus> =
        LiveManagementFeatureKey.entries.associateWith { statusOf(gov, platform, it) }

    fun applyAll(
        baseGov: LiveGovernanceConfigEntity,
        basePlatform: PlatformConfigEntity,
        statuses: Map<LiveManagementFeatureKey, LiveFeatureStatus>,
        maxGuestsLimit: Int = baseGov.maxGuestsLimit,
        defaultVoiceLanguageCode: String = baseGov.defaultVoiceLanguageCode,
        requireExplicitChannelLiveApproval: Boolean = baseGov.requireExplicitChannelLiveApproval
    ): Pair<LiveGovernanceConfigEntity, PlatformConfigEntity> {
        fun activeBool(key: LiveManagementFeatureKey): Boolean =
            (statuses[key] ?: LiveFeatureStatus.ON) == LiveFeatureStatus.ON

        val docOn = activeBool(LiveManagementFeatureKey.DOCUMENT_SHARING)
        val imgOn = activeBool(LiveManagementFeatureKey.IMAGE_SHARING)
        val vidOn = activeBool(LiveManagementFeatureKey.VIDEO_SHARING)
        val masterOn = activeBool(LiveManagementFeatureKey.MASTER_LIVE)
        val multiOn = activeBool(LiveManagementFeatureKey.MULTI_GUEST_LIVE)
        val homeLiveOn = activeBool(LiveManagementFeatureKey.HOME_LIVE_SECTION)
        val shortsOn = activeBool(LiveManagementFeatureKey.SHORT_VIDEO_SECTION)
        val clampedLimit = maxGuestsLimit.coerceIn(1, 10)

        val nextGov = baseGov.copy(
            id = 1,
            liveStreamingEnabled = masterOn,
            multiGuestLiveEnabled = multiOn,
            requireExplicitChannelLiveApproval = requireExplicitChannelLiveApproval,
            maxGuestsLimit = clampedLimit,
            docImageVideoSharingEnabled = docOn || imgOn || vidOn,
            documentSharingEnabled = docOn,
            imageSharingEnabled = imgOn,
            videoSharingEnabled = vidOn,
            docEditingPermissionEnabled = activeBool(LiveManagementFeatureKey.DOCUMENT_EDITING),
            micControlEnabled = activeBool(LiveManagementFeatureKey.MIC_CONTROL),
            cameraControlEnabled = activeBool(LiveManagementFeatureKey.CAMERA_CONTROL),
            voiceInputEnabled = activeBool(LiveManagementFeatureKey.VOICE_INPUT),
            voiceLanguageEnabled = activeBool(LiveManagementFeatureKey.VOICE_LANGUAGE),
            defaultVoiceLanguageCode = defaultVoiceLanguageCode.ifBlank { "bn-BD" },
            liveChatEnabled = activeBool(LiveManagementFeatureKey.LIVE_CHAT),
            liveChatModerationEnabled = activeBool(LiveManagementFeatureKey.COMMENT_MODERATION),
            blockUserEnabled = activeBool(LiveManagementFeatureKey.BLOCK_USER),
            reportControlEnabled = activeBool(LiveManagementFeatureKey.REPORT_CONTROL),
            adultContentFilterEnabled = activeBool(LiveManagementFeatureKey.ADULT_CONTENT_FILTER),
            liveRecordingEnabled = activeBool(LiveManagementFeatureKey.LIVE_RECORDING),
            autoUploadAfterLiveEnabled = activeBool(LiveManagementFeatureKey.AUTO_UPLOAD),
            channelPublishingPermissionEnabled = activeBool(LiveManagementFeatureKey.CHANNEL_PUBLISH),
            uploadRetryEnabled = activeBool(LiveManagementFeatureKey.UPLOAD_RETRY),
            channelApprovalEnabled = activeBool(LiveManagementFeatureKey.CHANNEL_APPROVAL),
            adminPermissionControlEnabled = activeBool(LiveManagementFeatureKey.ADMIN_PERMISSION),
            moderatorPermissionControlEnabled = activeBool(LiveManagementFeatureKey.MODERATOR_PERMISSION),
            guestInvitationEnabled = activeBool(LiveManagementFeatureKey.GUEST_PERMISSION),
            liveBannerEnabled = activeBool(LiveManagementFeatureKey.LIVE_BANNER),
            liveRecommendationEnabled = activeBool(LiveManagementFeatureKey.RECOMMENDATION),
            featureStatesJson = encode(statuses)
        )
        val nextPlatform = basePlatform.copy(
            liveStreamingEnabled = masterOn,
            multiGuestLiveEnabled = if (clampedLimit <= 1) false else multiOn,
            homeLiveFeedEnabled = homeLiveOn,
            shortsEnabled = shortsOn
        )
        return nextGov to nextPlatform
    }

    fun isFeatureAllowedForActor(
        gov: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity?,
        key: LiveManagementFeatureKey,
        isAppOwner: Boolean
    ): Boolean {
        return when (statusOf(gov, platform, key)) {
            LiveFeatureStatus.ON -> true
            LiveFeatureStatus.TESTING -> isAppOwner
            LiveFeatureStatus.OFF -> false
        }
    }

    fun buildDefaultReset(
        existingGov: LiveGovernanceConfigEntity,
        existingPlatform: PlatformConfigEntity
    ): Pair<LiveGovernanceConfigEntity, PlatformConfigEntity> {
        val defaults = defaultStatuses()
        return applyAll(
            baseGov = existingGov,
            basePlatform = existingPlatform,
            statuses = defaults,
            maxGuestsLimit = 10,
            defaultVoiceLanguageCode = "bn-BD",
            requireExplicitChannelLiveApproval = false
        )
    }

    fun diffToChangeLogs(
        previousGov: LiveGovernanceConfigEntity,
        previousPlatform: PlatformConfigEntity,
        nextGov: LiveGovernanceConfigEntity,
        nextPlatform: PlatformConfigEntity,
        actorUserId: String,
        actionLabel: String = "SAVE_SETTINGS",
        nowMs: Long = System.currentTimeMillis()
    ): List<LiveFeatureChangeLogEntity> {
        val prevMap = resolveAll(previousGov, previousPlatform)
        val nextMap = resolveAll(nextGov, nextPlatform)
        val logs = mutableListOf<LiveFeatureChangeLogEntity>()

        LiveManagementFeatureKey.entries.forEach { key ->
            val oldSt = prevMap[key] ?: LiveFeatureStatus.ON
            val newSt = nextMap[key] ?: LiveFeatureStatus.ON
            if (oldSt != newSt) {
                logs += LiveFeatureChangeLogEntity(
                    id = "lflog_${UUID.randomUUID().toString().take(8)}",
                    featureKey = key.code,
                    featureTitleBn = key.titleBn,
                    featureTitleEn = key.titleEn,
                    previousState = oldSt.code,
                    newState = newSt.code,
                    actionType = actionLabel,
                    note = "${key.titleEn}: ${oldSt.code} -> ${newSt.code}",
                    changedByOwnerId = actorUserId,
                    changedAtMs = nowMs
                )
            }
        }
        if (previousGov.maxGuestsLimit != nextGov.maxGuestsLimit) {
            logs += LiveFeatureChangeLogEntity(
                id = "lflog_${UUID.randomUUID().toString().take(8)}",
                featureKey = "MAX_GUEST_LIMIT_VALUE",
                featureTitleBn = "সর্বোচ্চ গেস্ট সীমা (সংখ্যা)",
                featureTitleEn = "Max Guest Limit Value",
                previousState = "${previousGov.maxGuestsLimit}",
                newState = "${nextGov.maxGuestsLimit}",
                actionType = actionLabel,
                note = "Max Guests Limit: ${previousGov.maxGuestsLimit} -> ${nextGov.maxGuestsLimit}",
                changedByOwnerId = actorUserId,
                changedAtMs = nowMs
            )
        }
        if (previousGov.defaultVoiceLanguageCode != nextGov.defaultVoiceLanguageCode) {
            logs += LiveFeatureChangeLogEntity(
                id = "lflog_${UUID.randomUUID().toString().take(8)}",
                featureKey = "VOICE_LANGUAGE_VALUE",
                featureTitleBn = "ভয়েস ডিফল্ট ভাষা",
                featureTitleEn = "Default Voice Language",
                previousState = previousGov.defaultVoiceLanguageCode,
                newState = nextGov.defaultVoiceLanguageCode,
                actionType = actionLabel,
                note = "Voice Language: ${previousGov.defaultVoiceLanguageCode} -> ${nextGov.defaultVoiceLanguageCode}",
                changedByOwnerId = actorUserId,
                changedAtMs = nowMs
            )
        }
        if (previousGov.requireExplicitChannelLiveApproval != nextGov.requireExplicitChannelLiveApproval) {
            logs += LiveFeatureChangeLogEntity(
                id = "lflog_${UUID.randomUUID().toString().take(8)}",
                featureKey = "EXPLICIT_CHANNEL_APPROVAL",
                featureTitleBn = "চ্যানেল ম্যানুয়াল অনুমোদন নীতি",
                featureTitleEn = "Manual Channel Approval Policy",
                previousState = if (previousGov.requireExplicitChannelLiveApproval) "ON" else "OFF",
                newState = if (nextGov.requireExplicitChannelLiveApproval) "ON" else "OFF",
                actionType = actionLabel,
                note = "Require Explicit Channel Approval changed",
                changedByOwnerId = actorUserId,
                changedAtMs = nowMs
            )
        }
        return logs
    }
}

enum class LiveDiagnosticOverallBadge(
    val code: String,
    val labelBn: String,
    val labelEn: String
) {
    HEALTHY("HEALTHY", "সম্পূর্ণ সক্রিয়", "Fully Connected"),
    LOCAL_READY_CLOUD_PENDING("LOCAL_READY_CLOUD_PENDING", "লোকাল চালু • সার্ভার/API বাকি", "Local Ready • Server Pending"),
    TESTING_MODE("TESTING_MODE", "পরীক্ষাধীন (Testing)", "Under Testing"),
    DISABLED_BY_OWNER("DISABLED_BY_OWNER", "মালিক দ্বারা বন্ধ", "Disabled by Owner"),
    ACTION_REQUIRED("ACTION_REQUIRED", "সমস্যা / অনুমতি বাকি", "Action Required")
}

data class LiveFeatureHealthResult(
    val key: LiveManagementFeatureKey,
    val status: LiveFeatureStatus,
    val overallBadge: LiveDiagnosticOverallBadge,
    val featureWorksLocally: Boolean,
    val databaseConnected: Boolean,
    val serverConnected: Boolean,
    val permissionsReady: Boolean,
    val missingRequirements: List<String>,
    val issueSummaryBn: String,
    val issueSummaryEn: String,
    val checkedAtMs: Long = System.currentTimeMillis()
)

object LiveDiagnosticJsonCodec {
    fun encode(results: List<LiveFeatureHealthResult>): String {
        val arr = JSONArray()
        results.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("key", r.key.code)
                    put("status", r.status.code)
                    put("badge", r.overallBadge.code)
                    put("localOk", r.featureWorksLocally)
                    put("dbOk", r.databaseConnected)
                    put("serverOk", r.serverConnected)
                    put("permOk", r.permissionsReady)
                    put("missing", JSONArray(r.missingRequirements))
                    put("summaryBn", r.issueSummaryBn)
                    put("summaryEn", r.issueSummaryEn)
                    put("checkedAtMs", r.checkedAtMs)
                }
            )
        }
        return arr.toString()
    }

    fun decode(rawJson: String): List<LiveFeatureHealthResult> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val key = LiveManagementFeatureKey.fromCode(obj.optString("key")) ?: continue
                    val missingArr = obj.optJSONArray("missing") ?: JSONArray()
                    val missing = buildList {
                        for (j in 0 until missingArr.length()) {
                            missingArr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                    add(
                        LiveFeatureHealthResult(
                            key = key,
                            status = LiveFeatureStatus.fromCode(obj.optString("status")),
                            overallBadge = LiveDiagnosticOverallBadge.entries.firstOrNull {
                                it.code == obj.optString("badge")
                            } ?: LiveDiagnosticOverallBadge.LOCAL_READY_CLOUD_PENDING,
                            featureWorksLocally = obj.optBoolean("localOk", true),
                            databaseConnected = obj.optBoolean("dbOk", true),
                            serverConnected = obj.optBoolean("serverOk", false),
                            permissionsReady = obj.optBoolean("permOk", true),
                            missingRequirements = missing,
                            issueSummaryBn = obj.optString("summaryBn", ""),
                            issueSummaryEn = obj.optString("summaryEn", ""),
                            checkedAtMs = obj.optLong("checkedAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

object LiveFeatureDiagnosticsEngine {

    suspend fun runDiagnostics(
        context: Context?,
        dao: TuboxDao,
        gov: LiveGovernanceConfigEntity,
        platform: PlatformConfigEntity,
        sfuSessionState: SfuSessionState,
        storageService: StorageUploadService? = null,
        sfuSignalingServerUrl: String = "",
        cloudHealthSnapshot: CloudHealthSnapshot? = null,
        targetKey: LiveManagementFeatureKey? = null
    ): List<LiveFeatureHealthResult> {
        val now = System.currentTimeMillis()
        val statuses = LiveFeatureStatusCodec.resolveAll(gov, platform)

        // 1. Real Room DB connectivity check
        val dbOk = runCatching {
            dao.getLiveGovernanceConfigSync() != null || dao.getAllChannelsSync().size >= 0
        }.getOrDefault(false)

        // 2. Real Cloud / Firebase / Storage / SFU checks (NEVER fabricate true)
        val firestoreOnline = cloudHealthSnapshot?.firestoreConnected == true
        val firebaseInitialized = cloudHealthSnapshot?.firebaseAppInitialized == true
        val authSignedIn = cloudHealthSnapshot?.authSignedIn == true
        val cloudSyncAllowed = platform.cloudSyncEnabled
        val sfuServerConfigured = sfuSignalingServerUrl.startsWith("ws://") || sfuSignalingServerUrl.startsWith("wss://")
        val sfuConnected = sfuServerConfigured && sfuSessionState.signalingState == "CONNECTED"
        val storageProvisioned = firebaseInitialized && storageService != null

        // 3. Device hardware & Android permissions checks
        val hasCameraHardware = context?.packageManager?.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) ?: false
        val hasCameraPermission = context != null &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val hasMicPermission = context != null &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val speechRecognitionAvailable = context != null && runCatching {
            SpeechRecognizer.isRecognitionAvailable(context)
        }.getOrDefault(false)

        val keysToCheck = targetKey?.let { listOf(it) } ?: LiveManagementFeatureKey.entries

        return keysToCheck.map { key ->
            val st = statuses[key] ?: LiveFeatureStatus.ON
            val missing = mutableListOf<String>()

            // Local implementation verification
            val localEngineWorks = when (key) {
                LiveManagementFeatureKey.DOCUMENT_EDITING -> {
                    val sample = listOf(
                        LiveAnnotationItem(
                            id = "diag_ann",
                            tool = LiveAnnotationTool.PEN,
                            colorHex = 0xFF6D1BFA,
                            strokeWidthDp = 3f,
                            points = listOf(LiveAnnotationPoint(0.2f, 0.2f))
                        )
                    )
                    LiveAnnotationCodec.decode(LiveAnnotationCodec.encode(sample)).size == 1
                }
                LiveManagementFeatureKey.ADULT_CONTENT_FILTER -> {
                    ContentAndSecurityScanner.isInappropriateLiveChat("porn")
                }
                else -> true
            }

            if (!dbOk) {
                missing += "লোকাল Room ডেটাবেজ সংযোগ পাওয়া যায়নি"
            }

            var permOk = true
            var serverOk = true

            // Check device permissions & Android APIs honestly
            when (key) {
                LiveManagementFeatureKey.CAMERA_CONTROL,
                LiveManagementFeatureKey.MULTI_GUEST_LIVE -> {
                    if (!hasCameraHardware) {
                        permOk = false
                        missing += "ডিভাইসে ক্যামেরা হার্ডওয়্যার শনাক্ত হয়নি"
                    }
                    if (!hasCameraPermission) {
                        permOk = false
                        missing += "CAMERA রানটাইম অনুমতি বাকি"
                    }
                    if (key == LiveManagementFeatureKey.MULTI_GUEST_LIVE && !hasMicPermission) {
                        permOk = false
                        missing += "RECORD_AUDIO রানটাইম অনুমতি বাকি"
                    }
                }
                LiveManagementFeatureKey.MIC_CONTROL,
                LiveManagementFeatureKey.LIVE_RECORDING -> {
                    if (!hasMicPermission) {
                        permOk = false
                        missing += "RECORD_AUDIO (মাইক্রোফোন) রানটাইম অনুমতি বাকি"
                    }
                }
                LiveManagementFeatureKey.VOICE_INPUT,
                LiveManagementFeatureKey.VOICE_LANGUAGE -> {
                    if (!hasMicPermission) {
                        permOk = false
                        missing += "RECORD_AUDIO (মাইক্রোফোন) রানটাইম অনুমতি বাকি"
                    }
                    if (!speechRecognitionAvailable) {
                        permOk = false
                        missing += "ডিভাইসে SpeechRecognizer/Google Speech সার্ভিস পাওয়া যায়নি"
                    }
                }
                else -> Unit
            }

            // Check server/cloud/SFU requirements honestly
            if (key.requiresCloudServer) {
                when (key) {
                    LiveManagementFeatureKey.MULTI_GUEST_LIVE,
                    LiveManagementFeatureKey.MASTER_LIVE,
                    LiveManagementFeatureKey.GUEST_PERMISSION -> {
                        if (!sfuServerConfigured) {
                            serverOk = false
                            missing += "রিয়েল WebRTC SFU (wss://) মিডিয়া সার্ভার কনফিগার করা নেই"
                        } else if (!sfuConnected) {
                            serverOk = false
                            missing += "SFU WebSocket সিগন্যালিং সংযোগ নিষ্ক্রিয়"
                        }
                        if (!firestoreOnline) {
                            serverOk = false
                            missing += if (!firebaseInitialized) {
                                "Firebase (google-services.json) প্রভিশন করা হয়নি"
                            } else if (!authSignedIn) {
                                "Firebase Google Sign-In অ্যাক্টিভ নয়"
                            } else {
                                "Firestore রিয়েল-টাইম সার্ভার সংযোগ পাওয়া যায়নি"
                            }
                        }
                    }
                    LiveManagementFeatureKey.LIVE_RECORDING,
                    LiveManagementFeatureKey.AUTO_UPLOAD,
                    LiveManagementFeatureKey.CHANNEL_PUBLISH,
                    LiveManagementFeatureKey.UPLOAD_RETRY,
                    LiveManagementFeatureKey.DOCUMENT_SHARING,
                    LiveManagementFeatureKey.IMAGE_SHARING,
                    LiveManagementFeatureKey.VIDEO_SHARING -> {
                        if (!storageProvisioned || !firestoreOnline) {
                            serverOk = false
                            if (!firebaseInitialized) {
                                missing += "Firebase/Cloud Storage প্রভিশন করা হয়নি"
                            } else {
                                if (!firestoreOnline) missing += "Firestore মেটাডাটা সিঙ্ক সংযোগ নেই"
                                missing += "Cloud Storage Bucket/Rules ক্লাউড আপলোড যাচাই বাকি"
                            }
                        }
                    }
                    else -> {
                        if (!cloudSyncAllowed || !firestoreOnline) {
                            serverOk = false
                            missing += if (!cloudSyncAllowed) {
                                "Master Cloud Sync বন্ধ আছে"
                            } else if (!firebaseInitialized) {
                                "Firebase (google-services.json) প্রভিশন করা হয়নি"
                            } else {
                                "Firestore সার্ভার সংযোগ পাওয়া যায়নি"
                            }
                        }
                    }
                }
            } else {
                // Local-first controls still check Firestore config sync availability
                serverOk = cloudSyncAllowed && firestoreOnline
                if (!serverOk) {
                    missing += if (!firebaseInitialized) {
                        "ক্লাউড সিঙ্কের জন্য Firebase প্রভিশন বাকি (লোকাল Room-এ সক্রিয়)"
                    } else {
                        "Firestore সিঙ্ক সংযুক্ত নয় (লোকাল Room-এ সক্রিয়)"
                    }
                }
            }

            val badge = when {
                st == LiveFeatureStatus.OFF -> LiveDiagnosticOverallBadge.DISABLED_BY_OWNER
                st == LiveFeatureStatus.TESTING -> LiveDiagnosticOverallBadge.TESTING_MODE
                !localEngineWorks || !dbOk || !permOk -> LiveDiagnosticOverallBadge.ACTION_REQUIRED
                !serverOk -> LiveDiagnosticOverallBadge.LOCAL_READY_CLOUD_PENDING
                else -> LiveDiagnosticOverallBadge.HEALTHY
            }

            val summaryBn = when (badge) {
                LiveDiagnosticOverallBadge.HEALTHY ->
                    "লোকাল ইঞ্জিন, Room DB, অনুমতি ও ক্লাউড সার্ভার সম্পূর্ণ সংযুক্ত ও সক্রিয়।"
                LiveDiagnosticOverallBadge.DISABLED_BY_OWNER ->
                    "Owner Panel থেকে ফিচারটি বন্ধ (OFF) রাখা হয়েছে। পূর্বের কোনো ডেটা মুছে যায়নি।"
                LiveDiagnosticOverallBadge.TESTING_MODE ->
                    "ফিচারটি পরীক্ষাধীন (TESTING)। সাধারণ ইউজারদের জন্য বন্ধ; শুধু Owner টেস্ট করতে পারবেন।"
                LiveDiagnosticOverallBadge.LOCAL_READY_CLOUD_PENDING ->
                    "লোকাল অ্যাপ ও Room DB-তে কার্যকর; তবে ক্লাউড/সার্ভার সংযোগ বাকি: ${missing.joinToString("; ")}"
                LiveDiagnosticOverallBadge.ACTION_REQUIRED ->
                    "সক্রিয় করতে প্রয়োজন: ${missing.joinToString("; ")}"
            }

            val summaryEn = when (badge) {
                LiveDiagnosticOverallBadge.HEALTHY -> "Local logic, Room DB, permissions, and server connected."
                LiveDiagnosticOverallBadge.DISABLED_BY_OWNER -> "Turned OFF by Owner (data preserved)."
                LiveDiagnosticOverallBadge.TESTING_MODE -> "Under TESTING (Owner-only access; general users blocked)."
                LiveDiagnosticOverallBadge.LOCAL_READY_CLOUD_PENDING -> "Works locally on Room DB; server pending: ${missing.joinToString("; ")}"
                LiveDiagnosticOverallBadge.ACTION_REQUIRED -> "Action needed: ${missing.joinToString("; ")}"
            }

            LiveFeatureHealthResult(
                key = key,
                status = st,
                overallBadge = badge,
                featureWorksLocally = localEngineWorks,
                databaseConnected = dbOk,
                serverConnected = serverOk,
                permissionsReady = permOk,
                missingRequirements = missing,
                issueSummaryBn = summaryBn,
                issueSummaryEn = summaryEn,
                checkedAtMs = now
            )
        }
    }
}
