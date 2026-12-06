package com.example.model

enum class ContentType(val labelKey: String) {
    SHORT("short_videos"),
    LONG("long_videos")
}

enum class VideoAspectRatio(
    val code: String,
    val ratioFloat: Float,
    val label: String
) {
    RATIO_9_16("9:16", 9f / 16f, "9:16 (Vertical / Shorts)"),
    RATIO_16_9("16:9", 16f / 9f, "16:9 (Widescreen / Long)");

    companion object {
        fun fromCode(code: String): VideoAspectRatio =
            entries.firstOrNull { it.code == code } ?: RATIO_16_9
    }
}

enum class ChannelBackgroundStyle(
    val label: String,
    val labelBn: String,
    val colorHex: Long
) {
    DEFAULT("Default Theme", "ডিফল্ট থিম", 0xFF8B2CFF),
    WHITE("White", "সাদা", 0xFFFFFFFF),
    BLACK("Black", "কালো", 0xFF101014),
    SKY_BLUE("Sky Blue", "আকাশি নীল", 0xFFDCEEFF),
    MINT_GREEN("Mint Green", "হালকা সবুজ", 0xFFD9F7E8),
    SOFT_LAVENDER("Soft Lavender", "বেগুনি", 0xFFEDE2FF),
    WARM_GOLD("Warm Gold", "সোনালী", 0xFFFFF0C2);

    fun displayLabel(isBn: Boolean): String = if (isBn) "$labelBn ($label)" else label
}

enum class AppTextScale(
    val scaleFactor: Float,
    val labelEn: String,
    val labelBn: String
) {
    SMALL(0.86f, "Small", "ছোট"),
    MEDIUM(1.00f, "Medium", "মাঝারি"),
    LARGE(1.18f, "Large", "বড়");

    fun displayLabel(isBn: Boolean): String = if (isBn) "$labelBn ($labelEn)" else labelEn
}

enum class VideoResolutionOption(val label: String, val maxHeightPx: Int) {
    AUTO("Auto", Int.MAX_VALUE),
    P1080("1080p HD", 1080),
    P720("720p HD", 720),
    P480("480p SD", 480),
    P360("360p", 360)
}

enum class ChannelType(val displayName: String) {
    CREATOR("Creator Channel"),
    BUSINESS("Business Channel")
}

enum class ChannelVerificationStatus(val label: String) {
    NOT_SUBMITTED("Not Verified"),
    PENDING("Pending Admin Review"),
    VERIFIED("Verified Channel"),
    REJECTED("Verification Rejected")
}

enum class AudienceType(val displayName: String) {
    GENERAL("General Audience"),
    MADE_FOR_KIDS("Made for Kids"),
    ADULTS_18_PLUS("Adults Only (18+)")
}

enum class PublishStatus(val displayName: String, val youtubeDescription: String) {
    PUBLISHED("Public", "Everyone on YOU DVD can search and watch"),
    UNLISTED("Unlisted", "Anyone with the video link or playlist can watch"),
    SCHEDULED("Scheduled", "Automatically goes public at your scheduled time"),
    DRAFT("Private / Draft", "Only you can view and publish anytime")
}

enum class CommentPolicy(val displayName: String) {
    ALLOW_ALL("Allow all comments"),
    HOLD_FOR_REVIEW("Hold potentially inappropriate for review"),
    DISABLED("Disable comments")
}

enum class VideoFilterPreset(val displayName: String) {
    ORIGINAL("Original"),
    CINEMA("Cinema"),
    VIVID("Vivid"),
    WARM("Warm")
}

enum class HomeFeedFilter {
    RECOMMENDED,
    TRENDING,
    POPULAR,
    SHORTS,
    LONG
}

enum class MonetizationStatus(val label: String) {
    NOT_APPLIED("Not Applied"),
    PENDING_REVIEW("Pending Admin Review"),
    APPROVED("Approved & Monetized"),
    REJECTED("Action Required / Rejected")
}

enum class PaymentMethodType(
    val displayName: String,
    val isBangladeshLocal: Boolean,
    val isComingSoon: Boolean
) {
    BKASH("bKash", true, false),
    NAGAD("Nagad", true, false),
    ROCKET("Rocket", true, false),
    UPAY("Upay", true, false),
    BD_BANK("Bangladesh Bank Account", true, false),
    INTL_BANK("International Bank Transfer (SWIFT)", false, true),
    INTL_GATEWAY("International Payment Gateway", false, true),
    INTL_OTHER("Other Global Methods", false, true)
}

enum class WithdrawalStatus(val label: String) {
    PENDING("Pending Admin Verification"),
    APPROVED("Approved — Processing"),
    PAID_CONFIRMED("Paid & Confirmed"),
    REJECTED("Rejected")
}

enum class ReportStatus(val label: String) {
    OPEN("Open Review"),
    RESOLVED("Action Taken"),
    DISMISSED("Dismissed")
}

enum class AppThemeMode(
    val label: String,
    val labelBn: String,
    val swatchHex: Long,
    val isDark: Boolean = false
) {
    LIGHT("White", "সাদা", 0xFFFFFFFF, isDark = false),
    DARK("Dark", "কালো", 0xFF12121A, isDark = true),
    OCEAN_BLUE("Ocean Blue", "নীল", 0xFF0B66FF, isDark = false),
    EMERALD_GREEN("Emerald", "সবুজ", 0xFF059669, isDark = false),
    ROYAL_PURPLE("Purple", "বেগুনি", 0xFF7C3AED, isDark = false),
    SUNSET_GOLD("Gold", "সোনালী", 0xFFD97706, isDark = false);

    fun displayLabel(isBn: Boolean): String = if (isBn) "$labelBn ($label)" else label
}

enum class AppLanguage(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val countryEnglishName: String,
    val countryBengaliName: String,
    val isRtl: Boolean = false
) {
    BENGALI("bn", "Bengali", "বাংলা", "Bangladesh", "বাংলাদেশ"),
    ENGLISH("en", "English", "English", "United States / UK", "যুক্তরাষ্ট্র / যুক্তরাজ্য"),
    URDU("ur", "Urdu", "اردو", "Pakistan", "পাকিস্তান", isRtl = true),
    HINDI("hi", "Hindi", "हिन्दी", "India", "ভারত"),
    ARABIC("ar", "Arabic", "العربية", "Saudi Arabia", "সৌদি আরব", isRtl = true),
    SPANISH("es", "Spanish", "Español", "Spain", "স্পেন"),
    FRENCH("fr", "French", "Français", "France", "ফ্রান্স"),
    GERMAN("de", "German", "Deutsch", "Germany", "জার্মানি"),
    CHINESE("zh", "Chinese", "中文", "China", "চীন"),
    JAPANESE("ja", "Japanese", "日本語", "Japan", "জাপান"),
    KOREAN("ko", "Korean", "한국어", "South Korea", "দক্ষিণ কোরিয়া"),
    TURKISH("tr", "Turkish", "Türkçe", "Turkey", "তুরস্ক"),
    INDONESIAN("id", "Indonesian", "Bahasa Indonesia", "Indonesia", "ইন্দোনেশিয়া"),
    PORTUGUESE("pt", "Portuguese", "Português", "Brazil / Portugal", "ব্রাজিল / পর্তুগাল"),
    RUSSIAN("ru", "Russian", "Русский", "Russia", "রাশিয়া");

    fun countryDisplayLabel(isBengali: Boolean): String =
        if (isBengali) "$countryBengaliName ($countryEnglishName)" else "$countryEnglishName ($nativeName)"

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class TuboxRoute(val route: String) {
    HOME("home"),
    SEARCH("search"),
    SHORTS("shorts"),
    LONG_VIDEOS("long_videos"),
    LIVE("live"),
    SUBSCRIPTIONS("subscriptions"),
    LIBRARY("library"),
    INBOX("inbox"),
    MY_ACCOUNT("my_account"),
    MY_CHANNEL("my_channel"),
    CHANNEL_SETTINGS("channel_settings"),
    CHANNEL_PAYMENT_SETTINGS("channel_payment_settings"),
    CREATOR_STUDIO("creator_studio"),
    STUDIO_EMAIL_INBOX("studio_email_inbox"),
    TUBOX_OWNER("tubox_owner"),
    MONETIZATION("monetization"),
    WITHDRAW_MONEY("withdraw_money"),
    NOTIFICATIONS("notifications"),
    SETTINGS("settings"),
    SETTINGS_SECTION("settings_section/{section}"),
    CHANNEL_CREATE("channel_create"),
    VIDEO_UPLOAD("video_upload"),
    SHORT_CREATOR("short_creator"),
    STUDIO_VIDEO_UPLOAD("studio_video_upload"),
    AD_PROMOTION("ad_promotion"),
    ADMIN_PANEL("admin_panel"),
    TIME_MANAGEMENT("time_management"),
    CHANNEL_PAGE("channel/{channelId}"),
    WATCH_VIDEO("watch_video/{videoId}"),
    VIDEO_ANALYTICS("video_analytics/{videoId}");

    companion object {
        fun channelPage(channelId: String) = "channel/$channelId"
        fun watchVideo(videoId: String) = "watch_video/$videoId"
        fun videoAnalytics(videoId: String) = "video_analytics/$videoId"
        fun settingsSection(section: YouTubeSettingSection) = "settings_section/${section.name}"
    }
}

enum class HomeDateDisplayMode(val labelBn: String, val labelEn: String) {
    AUTO_SWITCH("স্বয়ংক্রিয় বাংলা ↔ ইংরেজি", "Auto Switch (BN ↔ EN)"),
    BENGALI_ONLY("শুধু বাংলা (স্থায়ী)", "Bangla Only (Fixed)"),
    ENGLISH_ONLY("শুধু ইংরেজি (স্থায়ী)", "English Only (Fixed)");

    companion object {
        fun fromRaw(raw: String): HomeDateDisplayMode =
            entries.firstOrNull { it.name == raw } ?: AUTO_SWITCH
    }
}

enum class YouTubeSettingSection(
    val titleEn: String,
    val titleBn: String
) {
    GENERAL("General", "সাধারণ (General)"),
    SWITCH_MANAGE_ACCOUNT("Switch / Manage Account", "অ্যাকাউন্ট পরিবর্তন ও পরিচালনা"),
    FAMILY_CENTER("Family Center", "ফ্যামিলি সেন্টার"),
    TIME_MANAGEMENT("Time Management", "টাইম ম্যানেজমেন্ট"),
    NOTIFICATIONS("Notifications", "নোটিফিকেশন"),
    YOUR_DATA("Your Data in YOU DVD", "YOU DVD-এ আপনার ডেটা"),
    MANAGE_HISTORY("Manage All History", "সব হিস্টোরি পরিচালনা"),
    PRIVACY("Privacy", "প্রাইভেসি"),
    CONNECTED_APPS("Connected Apps", "সংযুক্ত অ্যাপস"),
    PLAYBACK("Playback", "প্লেব্যাক"),
    DOWNLOADS("Downloads", "ডাউনলোড"),
    DATA_SAVER("Data Saver", "ডেটা সেভার"),
    LIVE_CHAT("Live Chat", "লাইভ চ্যাট"),
    ACCESSIBILITY("Accessibility", "অ্যাক্সেসিবিলিটি"),
    WATCH_ON_TV("Watch on TV", "টিভিতে দেখুন"),
    HELP("Help & Support", "সাহায্য (Help)"),
    TERMS_OF_SERVICE("YOU DVD Terms of Service", "YOU DVD ব্যবহারের শর্তাবলী"),
    ABOUT("About YOU DVD", "সম্পর্কে (About)");

    fun label(isBengali: Boolean): String = if (isBengali) titleBn else titleEn
}

data class TuboxUserSettingsState(
    val autoplayNextVideo: Boolean = true,
    val mutedPlaybackInFeeds: Boolean = false,
    val captionsEnabled: Boolean = false,
    val accessibilityControlsEnabled: Boolean = false,
    val dataSaverEnabled: Boolean = false,
    val limitMobileDataQuality: Boolean = true,
    val downloadOverWifiOnly: Boolean = true,
    val smartDownloadsEnabled: Boolean = false,
    val dailyBreakReminderMinutes: Int = 0,
    val bedtimeReminderEnabled: Boolean = false,
    val pauseWatchHistory: Boolean = false,
    val pauseSearchHistory: Boolean = false,
    val privateSubscriptions: Boolean = false,
    val liveChatHoldFilteredMessages: Boolean = true,
    val liveChatShowTimestamps: Boolean = false,
    val familyRestrictedMode: Boolean = false,
    val allowMessageRequests: Boolean = true,
    val pairedTvCode: String = "",
    val connectedAppsCsv: String = "Google Account,Android Auto",
    val searchHistoryCsv: String = "",
    val notInterestedVideoIdsCsv: String = "",
    val personalPlaylistsCsv: String = ""
) {
    fun recentSearchQueries(): List<String> =
        searchHistoryCsv
            .split("|||")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun notInterestedVideoIds(): Set<String> =
        notInterestedVideoIdsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun personalPlaylists(): List<Pair<String, List<String>>> =
        personalPlaylistsCsv
            .split(";;")
            .mapNotNull { entry ->
                val parts = entry.split("::", limit = 2)
                val title = parts.getOrNull(0)?.trim().orEmpty()
                if (title.isEmpty()) null
                else {
                    val ids = parts.getOrNull(1).orEmpty()
                        .split("|")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    title to ids
                }
            }
}

data class PeriodAnalyticsReport(
    val periodLabel: String,
    val newSubscribers: Int,
    val lostSubscribers: Int,
    val totalViews: Long,
    val watchTimeHours: Double,
    val earningsBdt: Double,
    val previousMonthViews: Long? = null,
    val previousMonthEarningsBdt: Double? = null
)

data class VideoAnalyticsReport(
    val videoId: String,
    val title: String,
    val contentType: ContentType,
    val views: Long,
    val likes: Long,
    val commentsCount: Int,
    val shares: Long,
    val watchTimeHours: Double,
    val avgViewingDurationSeconds: Double,
    val audienceRetentionPercent: Double,
    val completionRatePercent: Double,
    val rankInChannel: Int,
    val totalChannelVideos: Int,
    val earningsBdt: Double
)

data class PlatformStats(
    val totalUsers: Int,
    val totalChannels: Int,
    val totalVideos: Int,
    val totalViews: Long,
    val totalEarningsBdt: Double,
    val openReports: Int,
    val pendingMonetization: Int,
    val pendingWithdrawals: Int,
    val activeLiveStreams: Int,
    val activeDevices: Int = 0
)

data class AiReportSummary(
    val totalActionsExecuted: Int = 0,
    val videosScannedCount: Int = 0,
    val reportsReviewedCount: Int = 0,
    val channelsAuditedCount: Int = 0,
    val settingsChangedCount: Int = 0,
    val issuesDetectedCount: Int = 0,
    val pendingApprovalsCount: Int = 0
)

data class AiApiKeyStatus(
    val hasKey: Boolean = false,
    val maskedKey: String = ""
)

enum class SearchCategoryTab(val labelBn: String, val labelEn: String, val entityTypes: Set<String>) {
    ALL("সব ফলাফল", "All Results", setOf("VIDEO", "SHORT", "CHANNEL", "LIVE", "PLAYLIST", "POST", "HASHTAG")),
    VIDEOS("ভিডিও", "Videos", setOf("VIDEO")),
    SHORTS("শর্টস", "Shorts", setOf("SHORT")),
    CHANNELS("চ্যানেল", "Channels", setOf("CHANNEL")),
    LIVE("লাইভ", "Live", setOf("LIVE")),
    PLAYLISTS("প্লেলিস্ট", "Playlists", setOf("PLAYLIST")),
    POSTS("পোস্ট", "Posts", setOf("POST")),
    HASHTAGS("হ্যাশট্যাগ", "Hashtags", setOf("HASHTAG", "VIDEO", "SHORT", "POST"))
}

enum class SearchSortOption(val labelBn: String, val labelEn: String) {
    RELEVANCE("প্রাসঙ্গিকতা", "Relevance"),
    POPULARITY("জনপ্রিয়তা", "Popularity"),
    LATEST("সর্বশেষ", "Latest")
}

enum class SearchDateFilter(val labelBn: String, val labelEn: String, val windowMs: Long?) {
    ANYTIME("যেকোনো সময়", "Any time", null),
    TODAY("আজ", "Today", 86_400_000L),
    THIS_WEEK("এই সপ্তাহ", "This week", 7 * 86_400_000L),
    THIS_MONTH("এই মাস", "This month", 30L * 86_400_000L)
}

enum class SearchDurationFilter(val labelBn: String, val labelEn: String) {
    ANY("যেকোনো সময়কাল", "Any duration"),
    SHORT("ছোট (< ৪ মিনিট)", "Short (< 4 min)"),
    MEDIUM("মাঝারি (৪–২০ মিনিট)", "Medium (4–20 min)"),
    LONG("বড় (> ২০ মিনিট)", "Long (> 20 min)")
}

enum class PromoCtaType(val labelBn: String, val labelEn: String) {
    WATCH("Watch", "Watch"),
    INSTALL("Install", "Install"),
    VISIT("Visit", "Visit")
}

enum class PromoPlacement(val labelBn: String, val labelEn: String) {
    TOP("হোমপেজের উপরে", "Top of Home Feed"),
    AFTER_SHORTS("শর্টসের পরে", "After Shorts Carousel"),
    MID_FEED("ফিডের মাঝখানে", "Middle of Feed"),
    BOTTOM("হোমপেজের নিচে", "Bottom of Home Feed")
}

enum class AiPermissionDomain(val titleBn: String, val titleEn: String) {
    APP_STATUS_CHECK("অ্যাপের অবস্থা দেখা", "Check App Status"),
    CLOUD_STATUS_CHECK("ক্লাউড সংযোগ পরীক্ষা", "Check Cloud Connection"),
    DATABASE_VIEW("ডেটাবেজ অবস্থা দেখা", "View Database Status"),
    SEARCH_CHECK("সার্চ সিস্টেম পরীক্ষা", "Check Search System"),
    SEARCH_CONFIG_EDIT("সার্চ ম্যানেজমেন্ট সেটিং পরিবর্তন", "Edit Search Settings"),
    SEARCH_REINDEX("সার্চ ইনডেক্স রি-ইনডেক্স", "Trigger Search Re-index"),
    CLOUD_SAFE_SETTINGS("ক্লাউড/DB নিরাপদ সেটিং পরিবর্তন", "Safe Cloud/DB Settings Edit"),
    ERROR_LOG_ANALYSIS("এরর লগ বিশ্লেষণ", "Analyze Error Logs"),
    AD_MANAGEMENT("বিজ্ঞাপন ও হোম প্রোমো পরিচালনা", "Manage Ads & Home Promos"),
    APP_FEATURE_TOGGLE("অ্যাপের ফিচার চালু/বন্ধ", "Toggle App Features")
}

data class SearchQueryRequest(
    val query: String = "",
    val categoryTab: SearchCategoryTab = SearchCategoryTab.ALL,
    val sortBy: SearchSortOption = SearchSortOption.RELEVANCE,
    val dateFilter: SearchDateFilter = SearchDateFilter.ANYTIME,
    val durationFilter: SearchDurationFilter = SearchDurationFilter.ANY,
    val onlyLive: Boolean = false,
    val onlyHd: Boolean = false,
    val onlyWithSubtitles: Boolean = false
)

data class SearchResultItem(
    val docId: String,
    val entityType: String,
    val entityId: String,
    val channelId: String,
    val title: String,
    val description: String,
    val channelName: String,
    val category: String,
    val hashtagsCsv: String,
    val thumbnailUri: String,
    val viewCount: Long,
    val durationSeconds: Long,
    val isLive: Boolean,
    val isHd: Boolean,
    val hasSubtitles: Boolean,
    val createdAt: Long,
    val score: Double
)

enum class YouDvdAnimationStyle(
    val key: String,
    val titleEn: String,
    val titleBn: String,
    val descriptionEn: String,
    val descriptionBn: String
) {
    ENERGY_ORBIT(
        key = "ENERGY_ORBIT",
        titleEn = "YOU DVD Energy Orbit (Default)",
        titleBn = "YOU DVD এনার্জি অরবিট (ডিফল্ট)",
        descriptionEn = "Dark blue-black stage, tri-color light flare, spinning rings, 3D play icon with red-white orbits & uppercase YOU DVD reveal.",
        descriptionBn = "কালো ও গাঢ় নীল ব্যাকগ্রাউন্ড, নীল-লাল-বেগুনি আলোর ঝলকানি, ঘূর্ণায়মান রিং, 3D প্লে আইকন ও লাল-সাদা অরবিটসহ YOU DVD প্রকাশ।"
    ),
    NEON_PULSE(
        key = "NEON_PULSE",
        titleEn = "YOU DVD Neon Pulse",
        titleBn = "YOU DVD নিয়ন পালস",
        descriptionEn = "High-contrast blue-red neon frame burst with dynamic 3D play reveal.",
        descriptionBn = "উজ্জ্বল নীল-লাল নিয়ন ফ্রেম ও দ্রুত 3D প্লে প্রকাশ।"
    ),
    CINEMA_GLOW(
        key = "CINEMA_GLOW",
        titleEn = "YOU DVD Cinema Glow",
        titleBn = "YOU DVD সিনেমা গ্লো",
        descriptionEn = "Smooth theatrical light sweep leading into the official YOU DVD emblem.",
        descriptionBn = "মসৃণ সিনেম্যাটিক আলোর ঝলকানিসহ YOU DVD লোগো প্রকাশ।"
    );

    fun label(isBn: Boolean): String = if (isBn) titleBn else titleEn
    fun description(isBn: Boolean): String = if (isBn) descriptionBn else descriptionEn

    companion object {
        fun fromKey(raw: String): YouDvdAnimationStyle =
            entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) } ?: ENERGY_ORBIT
    }
}

data class YouDvdAnimationSettingsState(
    val openingAnimationEnabled: Boolean = true,
    val adminPanelAnimationEnabled: Boolean = true,
    val notificationAnimationEnabled: Boolean = true,
    val otherUiAnimationEnabled: Boolean = true,
    val useDefaultAnimation: Boolean = true,
    val selectedAnimationKey: String = YouDvdAnimationStyle.ENERGY_ORBIT.key,
    val animationDurationMs: Int = 2400,
    val customAnimationsCsv: String = "",
    val customUploadedAnimationUri: String = "",
    val customUploadedAnimationType: String = "IMAGE",
    val activeCustomLogoUri: String = "",
    val previousCustomLogoUri: String = "",
    val animTargetAppOpening: Boolean = true,
    val animTargetHomeHeaderLogo: Boolean = true,
    val animTargetNotification: Boolean = true,
    val animTargetOwnerPanel: Boolean = true,
    val logoTargetHomeHeader: Boolean = true,
    val logoTargetOpeningAnimation: Boolean = true,
    val logoTargetOwnerPanel: Boolean = true,
    val logoTargetStudioAndLive: Boolean = true
) {
    val activeStyle: YouDvdAnimationStyle
        get() = if (useDefaultAnimation) {
            YouDvdAnimationStyle.ENERGY_ORBIT
        } else {
            YouDvdAnimationStyle.fromKey(selectedAnimationKey)
        }

    val adminTransitionDurationMs: Int
        get() = (animationDurationMs * 0.55f).toInt().coerceIn(750, 1800)

    val hasCustomUploadedAnimation: Boolean
        get() = !useDefaultAnimation && customUploadedAnimationUri.isNotBlank()

    fun customAnimationEntries(): List<String> =
        customAnimationsCsv.split("|||")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
}

sealed interface BrandControlOperationState {
    data object Idle : BrandControlOperationState
    data class Loading(val labelBn: String, val labelEn: String) : BrandControlOperationState
    data class Success(val messageBn: String, val messageEn: String, val cloudSynced: Boolean) : BrandControlOperationState
    data class CloudDisconnected(val messageBn: String, val messageEn: String) : BrandControlOperationState
    data class Error(val messageBn: String, val messageEn: String) : BrandControlOperationState
}

