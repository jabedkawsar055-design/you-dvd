package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * বাংলা নোট:
 * YOU DVD Owner Box-এর Shorts Management, Camera, Effects, Filter, Editing,
 * Upload, Full-Screen Ad Control এবং ১০টি Advertisement Format-এর সম্পূর্ণ মাস্টার কনফিগারেশন।
 * এখানে ব্যবহৃত প্রতিটি Setting Key ব্যাকএন্ড, ডাটাবেস, AI Permission ও UI-তে অভিন্ন রাখা হয়েছে।
 */
@Entity(tableName = "shorts_system_config")
data class ShortsSystemConfigEntity(
    @PrimaryKey val id: Int = 1,

    // PART 1 & PART 6: Shorts Main Control (Master + 12 ফিচারের Green Tick / Red Cross)
    val masterEnabled: Boolean = true,
    val shortsSystemEnabled: Boolean = true,
    val shortsCameraEnabled: Boolean = true,
    val shortsUploadEnabled: Boolean = true,
    val shortsEditingEnabled: Boolean = true,
    val cameraEffectsEnabled: Boolean = true,
    val videoFiltersEnabled: Boolean = true,
    val arEffectsEnabled: Boolean = true,
    val beautyEffectsEnabled: Boolean = true,
    val audioEffectsEnabled: Boolean = true,
    val backgroundRemoveEnabled: Boolean = true,
    val noiseRemovalEnabled: Boolean = true,
    val shortsRecommendationEnabled: Boolean = true,
    val shortsViewerEnabled: Boolean = true,

    // Camera Settings (১০টি ক্যামেরা কন্ট্রোল)
    val camFrontEnabled: Boolean = true,
    val camBackEnabled: Boolean = true,
    val camSwitchEnabled: Boolean = true,
    val camFlashEnabled: Boolean = true,
    val camZoomEnabled: Boolean = true,
    val camTimerEnabled: Boolean = true,
    val camResolutionEnabled: Boolean = true,
    val camFrameRateEnabled: Boolean = true,
    val camRecordingQualityEnabled: Boolean = true,
    val camAccessEnabled: Boolean = true,

    // Filter Management (নিষ্ক্রিয় ফিল্টারগুলো CSV আকারে সংরক্ষিত)
    val disabledFiltersCsv: String = "",

    // Audio & Voice Effects
    val audioVoiceEnabled: Boolean = true,
    val audioMusicLibraryEnabled: Boolean = true,
    val audioSfxEnabled: Boolean = true,
    val audioDjRemixEnabled: Boolean = true,

    // Video Editing Control
    val editTrimEnabled: Boolean = true,
    val editCropEnabled: Boolean = true,
    val editSpeedEnabled: Boolean = true,
    val editTextOverlayEnabled: Boolean = true,

    // Shorts Upload Settings
    val uploadMaxDurationSec: Int = 180,
    val uploadMaxSizeMb: Int = 500,
    val uploadAllowedFormatsCsv: String = "mp4,mov,mkv,webm",
    val uploadRequireOwnerApproval: Boolean = false,
    val uploadAllowGalleryPick: Boolean = true,
    val uploadAllowCoverImage: Boolean = true,
    val uploadRequireCloudStorage: Boolean = false,

    // PART 3: Full Screen Shorts Video Ad Control
    val fullScreenAdAfterShortsCount: Int = 5,
    val fullScreenAdDefaultDurationSec: Int = 15,
    val fullScreenAdSkipAfterSec: Int = 5,
    val sameAdMaxRepeatPerSession: Int = 2,
    val maxAdsPerUserPerDay: Int = 20,
    val adShowStartHour: Int = 0,
    val adShowEndHour: Int = 23,
    val adAllowedCountriesCsv: String = "ALL,BD,IN,SA,AE,US,GB,MY,OTHER",
    val adAllowedChannelMode: String = "ASSIGNED_ONLY", // ASSIGNED_ONLY বা ALL_APPROVED

    // PART 5: Advertisement Format Control (১০টি আলাদা বিজ্ঞাপন ফরম্যাট)
    val fmtFullScreenVideoAd: Boolean = true,
    val fmtSkippableAd: Boolean = true,
    val fmtNonSkippableAd: Boolean = true,
    val fmtSponsoredShorts: Boolean = true,
    val fmtOverlayAd: Boolean = true,
    val fmtBottomBannerAd: Boolean = true,
    val fmtProductAd: Boolean = true,
    val fmtInteractiveAd: Boolean = true,
    val fmtAppInstallAd: Boolean = true,
    val fmtBrandPromotionAd: Boolean = true,

    // অডিট মেটাডাটা
    val updatedByOwnerId: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val isSystemActive: Boolean get() = masterEnabled && shortsSystemEnabled
    val effectiveCameraEnabled: Boolean get() = isSystemActive && shortsCameraEnabled && camAccessEnabled
    val effectiveUploadEnabled: Boolean get() = isSystemActive && shortsUploadEnabled
    val effectiveEditingEnabled: Boolean get() = isSystemActive && shortsEditingEnabled
    val effectiveEffectsEnabled: Boolean get() = isSystemActive && cameraEffectsEnabled
    val effectiveFiltersEnabled: Boolean get() = isSystemActive && videoFiltersEnabled
    val effectiveArEffectsEnabled: Boolean get() = effectiveEffectsEnabled && arEffectsEnabled
    val effectiveBeautyEffectsEnabled: Boolean get() = effectiveEffectsEnabled && beautyEffectsEnabled
    val effectiveAudioEffectsEnabled: Boolean get() = isSystemActive && audioEffectsEnabled
    val effectiveBackgroundRemoveEnabled: Boolean get() = isSystemActive && backgroundRemoveEnabled
    val effectiveNoiseRemovalEnabled: Boolean get() = isSystemActive && noiseRemovalEnabled
    val effectiveRecommendationEnabled: Boolean get() = isSystemActive && shortsRecommendationEnabled
    val effectiveViewerEnabled: Boolean get() = isSystemActive && shortsViewerEnabled

    fun disabledFilterNames(): Set<String> = disabledFiltersCsv
        .split(",")
        .map { it.trim().uppercase() }
        .filter { it.isNotEmpty() }
        .toSet()

    fun isFormatEnabled(formatCode: String): Boolean = when (formatCode.uppercase()) {
        "FULL_SCREEN_VIDEO" -> fmtFullScreenVideoAd
        "SKIPPABLE" -> fmtSkippableAd
        "NON_SKIPPABLE" -> fmtNonSkippableAd
        "SPONSORED_SHORTS" -> fmtSponsoredShorts
        "OVERLAY_AD" -> fmtOverlayAd
        "BOTTOM_BANNER" -> fmtBottomBannerAd
        "PRODUCT_AD" -> fmtProductAd
        "INTERACTIVE_AD" -> fmtInteractiveAd
        "APP_INSTALL_AD" -> fmtAppInstallAd
        "BRAND_PROMOTION" -> fmtBrandPromotionAd
        else -> true
    }

    /**
     * ৩-স্তরের গেট: Owner-এর কোনো ফিচার Red Cross (বন্ধ) থাকলে AI সহকারীও সেই ফিচার নিয়ন্ত্রণ করতে পারবে না।
     */
    fun isOwnerFeatureEnabledForSettingKey(settingKey: String): Boolean = when (settingKey) {
        "shorts_ai_system_settings" -> masterEnabled && shortsSystemEnabled
        "shorts_ai_camera_settings" -> effectiveCameraEnabled
        "shorts_ai_effects_mgmt", "shorts_ai_ad_compatibility" -> effectiveEffectsEnabled
        "shorts_ai_filter_mgmt" -> effectiveFiltersEnabled
        "shorts_ai_audio_voice" -> effectiveAudioEffectsEnabled
        "shorts_ai_video_editing" -> effectiveEditingEnabled
        "shorts_ai_upload_settings" -> effectiveUploadEnabled
        "shorts_ai_ad_review",
        "shorts_ai_ad_schedule",
        "shorts_ai_channel_fit",
        "shorts_ai_ad_publish",
        "shorts_ai_channel_assign",
        "shorts_ai_final_ad_approval" -> isSystemActive
        else -> true
    }
}

/**
 * PART 2: Advertisement Video Library
 * মালিকের নিজস্ব নির্বাচিত ও অনুমোদিত শর্টস বিজ্ঞাপন ভিডিও লাইব্রেরি।
 */
@Entity(tableName = "shorts_ad_library")
data class ShortsAdLibraryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val advertiserName: String,
    val videoUri: String,
    val thumbnailUri: String = "",
    val description: String = "",
    val category: String = "General",
    val durationSeconds: Int = 15,
    val skipAfterSeconds: Int = 5,
    val adFormatCode: String = "FULL_SCREEN_VIDEO",
    val targetCountriesCsv: String = "ALL,BD",
    val targetChannelIdsCsv: String = "",
    val startDateMs: Long = System.currentTimeMillis(),
    val endDateMs: Long = System.currentTimeMillis() + 30L * 86_400_000L,
    val status: String = "PENDING_APPROVAL", // PENDING_APPROVAL, APPROVED, PUBLISHED, PAUSED, DISABLED, ARCHIVED
    val ownerApproved: Boolean = false,
    val isPaidAd: Boolean = false,
    val paymentVerified: Boolean = true,
    val copyrightVerified: Boolean = true,
    val policyVerified: Boolean = true,
    val ctaLabel: String = "Learn More",
    val ctaUrl: String = "",
    val impressionsCount: Long = 0L,
    val skipsCount: Long = 0L,
    val clicksCount: Long = 0L,
    val completedViewsCount: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * PART 4: Channel-Wise Advertisement Assignment
 * মালিক নির্ধারিত চ্যানেল-ভিত্তিক বিজ্ঞাপন বরাদ্দ ও সময়সূচি।
 */
@Entity(tableName = "shorts_channel_ad_assignments")
data class ShortsChannelAdAssignmentEntity(
    @PrimaryKey val id: String,
    val adId: String,
    val channelId: String,
    val channelNameSnapshot: String,
    val channelCategorySnapshot: String = "",
    val channelCountrySnapshot: String = "BD",
    val placementFormatCode: String = "FULL_SCREEN_VIDEO",
    val frequencyAfterShorts: Int = 5,
    val maxDailyShows: Int = 10,
    val startDateMs: Long = System.currentTimeMillis(),
    val endDateMs: Long = System.currentTimeMillis() + 30L * 86_400_000L,
    val status: String = "ACTIVE", // ACTIVE, PAUSED, REMOVED
    val isEnabled: Boolean = true,
    val assignedByOwnerId: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Effects Studio আইটেম (Face, Beauty, Funny, 3D, AR, Background) এবং AI Compatibility তথ্য।
 */
@Entity(tableName = "shorts_effect_items")
data class ShortsEffectItemEntity(
    @PrimaryKey val id: String,
    val nameEn: String,
    val nameBn: String,
    val category: String, // FACE, BEAUTY, FUNNY, 3D, AR, BACKGROUND
    val previewCode: String,
    val isEnabled: Boolean = true,
    val aiCompatibilityChecked: Boolean = true,
    val aiCompatibilityNote: String = "Compatible with CameraX & Media3",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * PART 9: AI Recommendation & Owner Approval Queue
 * AI প্রস্তাব তৈরি করবে, কিন্তু মালিক Approve / Edit & Approve না করা পর্যন্ত কার্যকর হবে না।
 */
@Entity(tableName = "shorts_ai_recommendations")
data class ShortsAiRecommendationEntity(
    @PrimaryKey val id: String,
    val adId: String = "",
    val adName: String = "",
    val targetChannelId: String = "",
    val targetChannelName: String = "",
    val recommendedCountry: String = "BD",
    val recommendedFrequency: Int = 5,
    val recommendationType: String, // CHANNEL_FIT, AD_PAUSE, FREQUENCY_OPT, SCHEDULE_PLAN, COMPATIBILITY_CHECK, SYSTEM_SUGGESTION
    val titleBn: String,
    val titleEn: String,
    val rationaleBn: String,
    val rationaleEn: String,
    val suggestedActionPayload: String = "",
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED, EDITED_APPROVED
    val ownerEditedNote: String = "",
    val reviewedByOwnerId: String = "",
    val reviewedAtMs: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * PART 12 & PART 13: Owner & AI Assistant Security & Audit Log
 * প্রতিটি পরিবর্তনের তারিখ, সময়, পরিবর্তনকারী ও পূর্ববর্তী-নতুন মান সংরক্ষণ।
 */
@Entity(tableName = "shorts_management_audit_logs")
data class ShortsManagementAuditLogEntity(
    @PrimaryKey val id: String,
    val actorUserId: String,
    val actorRole: String, // APP_OWNER বা AI_ASSISTANT
    val sectionKey: String,
    val actionType: String,
    val targetId: String = "",
    val summaryBn: String,
    val summaryEn: String,
    val previousValue: String = "",
    val newValue: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)
