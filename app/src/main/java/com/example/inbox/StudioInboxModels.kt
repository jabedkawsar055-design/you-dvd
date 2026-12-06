package com.example.inbox

import com.example.data.local.StudioInboxMessageEntity

enum class StudioInboxCategoryBucket(
    val code: String,
    val labelBn: String,
    val labelEn: String
) {
    ALL("ALL", "সকল বার্তা", "All Messages"),
    WARNING("WARNING", "সতর্কবার্তা", "Warnings"),
    INFO("INFO", "তথ্য বার্তা", "Information"),
    IMPORTANT("IMPORTANT", "গুরুত্বপূর্ণ", "Important");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    companion object {
        fun fromCode(code: String): StudioInboxCategoryBucket =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: ALL
    }
}

enum class StudioInboxMessageType(
    val code: String,
    val defaultBucket: StudioInboxCategoryBucket,
    val defaultFixTarget: StudioInboxFixTarget,
    val titleBn: String,
    val titleEn: String
) {
    GENERAL_INFO(
        code = "GENERAL_INFO",
        defaultBucket = StudioInboxCategoryBucket.INFO,
        defaultFixTarget = StudioInboxFixTarget.HELP_CENTER,
        titleBn = "সাধারণ তথ্য ও ঘোষণা",
        titleEn = "General Info & Announcements"
    ),
    INACTIVITY_WARNING(
        code = "INACTIVITY_WARNING",
        defaultBucket = StudioInboxCategoryBucket.WARNING,
        defaultFixTarget = StudioInboxFixTarget.CHANNEL_REACTIVATE,
        titleBn = "চ্যানেল নিষ্ক্রিয়তা সতর্কবার্তা",
        titleEn = "Channel Inactivity Warning"
    ),
    CHANNEL_ISSUE(
        code = "CHANNEL_ISSUE",
        defaultBucket = StudioInboxCategoryBucket.WARNING,
        defaultFixTarget = StudioInboxFixTarget.CHANNEL_SETTINGS,
        titleBn = "চ্যানেলের সমস্যা ও সমাধান",
        titleEn = "Channel Issues & Fixes"
    ),
    VIDEO_UPLOAD_GUIDE(
        code = "VIDEO_UPLOAD_GUIDE",
        defaultBucket = StudioInboxCategoryBucket.WARNING,
        defaultFixTarget = StudioInboxFixTarget.VIDEO_UPLOAD,
        titleBn = "ভিডিও আপলোডের সমস্যা ও গাইডলাইন",
        titleEn = "Video Upload Issues & Guidelines"
    ),
    COPYRIGHT_POLICY_WARNING(
        code = "COPYRIGHT_POLICY_WARNING",
        defaultBucket = StudioInboxCategoryBucket.WARNING,
        defaultFixTarget = StudioInboxFixTarget.COPYRIGHT_VIDEO,
        titleBn = "কপিরাইট ও নীতিমালা সতর্কতা",
        titleEn = "Copyright & Policy Warning"
    ),
    CHANNEL_SETTINGS_GUIDE(
        code = "CHANNEL_SETTINGS_GUIDE",
        defaultBucket = StudioInboxCategoryBucket.INFO,
        defaultFixTarget = StudioInboxFixTarget.CHANNEL_SETTINGS,
        titleBn = "চ্যানেল সেটিংস সংশোধনের নির্দেশনা",
        titleEn = "Channel Settings Guidance"
    ),
    PAYMENT_INFO(
        code = "PAYMENT_INFO",
        defaultBucket = StudioInboxCategoryBucket.INFO,
        defaultFixTarget = StudioInboxFixTarget.PAYMENT_DETAILS,
        titleBn = "পেমেন্ট ও লেনদেন সংক্রান্ত তথ্য",
        titleEn = "Payment & Transaction Info"
    ),
    FEATURE_UPDATE(
        code = "FEATURE_UPDATE",
        defaultBucket = StudioInboxCategoryBucket.INFO,
        defaultFixTarget = StudioInboxFixTarget.VIDEO_UPLOAD,
        titleBn = "নতুন ফিচার ও অ্যাপ আপডেট",
        titleEn = "New Features & App Updates"
    ),
    IMPORTANT_ANNOUNCEMENT(
        code = "IMPORTANT_ANNOUNCEMENT",
        defaultBucket = StudioInboxCategoryBucket.IMPORTANT,
        defaultFixTarget = StudioInboxFixTarget.HELP_CENTER,
        titleBn = "গুরুত্বপূর্ণ নোটিশ ও বিশেষ সুবিধা",
        titleEn = "Important Notice & Updates"
    );

    fun label(isBn: Boolean): String = if (isBn) titleBn else titleEn

    companion object {
        fun fromCode(code: String): StudioInboxMessageType =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: GENERAL_INFO
    }
}

enum class StudioInboxFixTarget(
    val code: String,
    val labelBn: String,
    val labelEn: String
) {
    NONE("NONE", "কোনো অ্যাকশন নেই", "No Action"),
    CHANNEL_SETTINGS("CHANNEL_SETTINGS", "চ্যানেল সেটিংস খুলুন", "Open Channel Settings"),
    VIDEO_UPLOAD("VIDEO_UPLOAD", "ভিডিও আপলোড পেজে যান", "Go to Video Upload"),
    COPYRIGHT_VIDEO("COPYRIGHT_VIDEO", "কপিরাইট ও ভিডিও দেখুন", "Review Video & Copyright"),
    PAYMENT_DETAILS("PAYMENT_DETAILS", "পেমেন্ট সেটিংস দেখুন", "Open Payment Details"),
    CHANNEL_REACTIVATE("CHANNEL_REACTIVATE", "চ্যানেল সক্রিয় করুন", "Reactivate Channel"),
    HELP_CENTER("HELP_CENTER", "সহায়তা পোর্টালে যান", "Open Help Portal");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    companion object {
        fun fromCode(code: String): StudioInboxFixTarget =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class StudioInboxTargetAudience(
    val code: String,
    val labelBn: String,
    val labelEn: String
) {
    SINGLE_OWNER("SINGLE_OWNER", "নির্দিষ্ট একজন চ্যানেল মালিক", "Single Channel Owner"),
    ALL_CHANNEL_OWNERS("ALL_CHANNEL_OWNERS", "সকল চ্যানেল মালিক", "All Channel Owners"),
    INACTIVE_CHANNELS_ONLY("INACTIVE_CHANNELS_ONLY", "শুধুমাত্র নিষ্ক্রিয় চ্যানেল", "Inactive Channels Only"),
    MONETIZED_CHANNELS("MONETIZED_CHANNELS", "শুধুমাত্র মনিটাইজড চ্যানেল", "Monetized Channels Only"),
    UNVERIFIED_CHANNELS("UNVERIFIED_CHANNELS", "অ-যাচাইকৃত (Unverified) চ্যানেল", "Unverified Channels Only");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn
}

enum class StudioInboxDateRangeFilter(
    val code: String,
    val labelBn: String,
    val labelEn: String,
    val windowMs: Long?
) {
    ALL_TIME("ALL_TIME", "সব সময়", "All Time", null),
    LAST_7_DAYS("LAST_7_DAYS", "গত ৭ দিন", "Last 7 Days", 7L * 86_400_000L),
    LAST_30_DAYS("LAST_30_DAYS", "গত ৩০ দিন", "Last 30 Days", 30L * 86_400_000L),
    LAST_90_DAYS("LAST_90_DAYS", "গত ৯০ দিন", "Last 90 Days", 90L * 86_400_000L);

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn
}

data class StudioInboxFilterCounts(
    val all: Int = 0,
    val warning: Int = 0,
    val info: Int = 0,
    val important: Int = 0,
    val unread: Int = 0,
    val archived: Int = 0
)

data class StudioInboxTelemetrySummary(
    val totalSent: Int = 0,
    val delivered: Int = 0,
    val read: Int = 0,
    val unread: Int = 0,
    val failedOrPending: Int = 0
)

data class StudioInboxSyncResult(
    val success: Boolean,
    val syncedCount: Int,
    val message: String
)

interface StudioInboxCloudRelayAdapter {
    suspend fun syncInboxMessage(message: StudioInboxMessageEntity): Result<Unit>
    suspend fun syncReadState(messageId: String, isRead: Boolean, readAtMs: Long): Result<Unit>
}
