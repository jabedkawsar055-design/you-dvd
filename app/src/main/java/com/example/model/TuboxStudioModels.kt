package com.example.model

enum class StudioFeatureKey(
    val key: String,
    val titleEn: String,
    val titleBn: String,
    val isSettingsSubFeature: Boolean = false
) {
    DASHBOARD("DASHBOARD", "Dashboard", "ড্যাশবোর্ড", false),
    CONTENT("CONTENT", "Content", "কনটেন্ট", false),
    ANALYTICS("ANALYTICS", "Analytics", "অ্যানালিটিক্স", false),
    COMMUNITY("COMMUNITY", "Community", "কমিউনিটি", false),
    EARN("EARN", "Earn", "আয় (Earn)", false),
    CHANNEL_SETTINGS("CHANNEL_SETTINGS", "Channel Settings", "চ্যানেল সেটিংস", false),
    AUDIENCE("AUDIENCE", "Audience", "অডিয়েন্স", true),
    COUNTRY_OF_RESIDENCE("COUNTRY_OF_RESIDENCE", "Country of Residence", "বসবাসের দেশ", true),
    PERMISSIONS("PERMISSIONS", "Permissions", "অনুমতিসমূহ (Permissions)", true),
    CLIPS("CLIPS", "Clips", "ক্লিপস (Clips)", true),
    CENSOR_AUTO_CAPTIONS("CENSOR_AUTO_CAPTIONS", "Censor Auto-Captions", "অটো-ক্যাপশন সেন্সর", true),
    CONTENT_CONTROLS("CONTENT_CONTROLS", "Content Controls", "কনটেন্ট কন্ট্রোলস", true),
    CURRENCY("CURRENCY", "Currency", "মুদ্রা (Currency)", true),
    BRAND_PARTNER_ACCESS("BRAND_PARTNER_ACCESS", "Brand Partner Access", "ব্র্যান্ড পার্টনার অ্যাক্সেস", true),
    APPEARANCE("APPEARANCE", "Appearance", "অ্যাপিয়ারেন্স (থিম)", true);

    fun label(isBn: Boolean): String = if (isBn) "$titleBn ($titleEn)" else titleEn

    companion object {
        fun fromKey(raw: String): StudioFeatureKey? =
            entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) }

        fun parseCsv(csv: String): Set<StudioFeatureKey> =
            csv.split(",")
                .mapNotNull { fromKey(it) }
                .toSet()

        fun toCsv(keys: Set<StudioFeatureKey>): String =
            entries.filter { it in keys }.joinToString(",") { it.key }
    }
}

enum class StudioCurrency(
    val code: String,
    val symbol: String,
    val labelEn: String,
    val labelBn: String,
    val bdtPerUnit: Double
) {
    BDT("BDT", "৳", "Bangladeshi Taka (BDT)", "বাংলাদেশি টাকা (BDT)", 1.0),
    USD("USD", "$", "US Dollar (USD)", "মার্কিন ডলার (USD)", 120.0),
    EUR("EUR", "€", "Euro (EUR)", "ইউরো (EUR)", 130.0),
    GBP("GBP", "£", "British Pound (GBP)", "ব্রিটিশ পাউন্ড (GBP)", 152.0),
    INR("INR", "₹", "Indian Rupee (INR)", "ভারতীয় রুপি (INR)", 1.42),
    SAR("SAR", "﷼", "Saudi Riyal (SAR)", "সৌদি রিয়াল (SAR)", 32.0);

    fun formatFromBdt(amountBdt: Double): String {
        val converted = if (bdtPerUnit <= 0.0) amountBdt else amountBdt / bdtPerUnit
        return "$symbol${"%.2f".format(converted)}"
    }

    fun label(isBn: Boolean): String = if (isBn) "$labelBn • $symbol" else "$labelEn • $symbol"

    companion object {
        fun fromCode(code: String): StudioCurrency =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: BDT
    }
}

enum class StudioAppearanceMode(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    LIGHT("LIGHT", "Light Mode", "লাইট মোড"),
    DARK("DARK", "Dark Mode", "ডার্ক মোড"),
    DEVICE("DEVICE", "Device Theme", "ডিভাইস থিম");

    fun label(isBn: Boolean): String = if (isBn) "$labelBn ($labelEn)" else labelEn

    companion object {
        fun fromCode(code: String): StudioAppearanceMode =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: DEVICE
    }
}

data class StudioPermissionMember(
    val email: String,
    val role: String // Manager, Editor, Viewer
) {
    companion object {
        fun parseList(csv: String): List<StudioPermissionMember> =
            csv.split(";")
                .mapNotNull { entry ->
                    val parts = entry.split("|")
                    val mail = parts.getOrNull(0)?.trim().orEmpty()
                    val role = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "Editor" }
                    if (mail.isBlank()) null else StudioPermissionMember(mail, role)
                }

        fun serializeList(members: List<StudioPermissionMember>): String =
            members.distinctBy { it.email.lowercase() }
                .joinToString(";") { "${it.email.trim()}|${it.role.trim()}" }
    }
}

data class StudioEffectiveAccess(
    val masterStudioEnabled: Boolean,
    val channelStudioEnabled: Boolean,
    val globalEnabledFeatures: Set<StudioFeatureKey>,
    val effectiveFeatureStates: Map<StudioFeatureKey, Boolean>
) {
    fun isEnabled(feature: StudioFeatureKey): Boolean =
        channelStudioEnabled && (effectiveFeatureStates[feature] == true)
}

object StudioAccessResolver {
    fun resolve(
        masterStudioEnabled: Boolean,
        globalDisabledFeaturesCsv: String,
        channelStudioOverride: Boolean? = null,
        channelEnabledOverridesCsv: String = "",
        channelDisabledOverridesCsv: String = ""
    ): StudioEffectiveAccess {
        val globalDisabled = StudioFeatureKey.parseCsv(globalDisabledFeaturesCsv)
        val globalEnabled = StudioFeatureKey.entries.filter { it !in globalDisabled }.toSet()

        val channelEnabledOv = StudioFeatureKey.parseCsv(channelEnabledOverridesCsv)
        val channelDisabledOv = StudioFeatureKey.parseCsv(channelDisabledOverridesCsv)

        // Section 7 precedence:
        // Global Master OFF -> Studio OFF for all channels.
        // Global Master ON -> Channel override (if false) turns off only that channel.
        val channelMasterActive = masterStudioEnabled && (channelStudioOverride != false)

        val effectiveMap = StudioFeatureKey.entries.associateWith { feature ->
            if (!channelMasterActive) {
                false
            } else if (feature !in globalEnabled) {
                // Global OFF => always OFF for all channels
                false
            } else {
                // Global ON => follow individual channel permission if specified, else ON
                when {
                    feature in channelDisabledOv -> false
                    feature in channelEnabledOv -> true
                    else -> true
                }
            }
        }

        return StudioEffectiveAccess(
            masterStudioEnabled = masterStudioEnabled,
            channelStudioEnabled = channelMasterActive,
            globalEnabledFeatures = globalEnabled,
            effectiveFeatureStates = effectiveMap
        )
    }
}

data class StudioDashboardSnapshot(
    val channelId: String,
    val viewsLast28Days: Long,
    val watchTimeHoursLast28Days: Double,
    val revenueLast28DaysBdt: Double,
    val totalViews: Long,
    val totalWatchTimeHours: Double,
    val latestVideoId: String? = null,
    val latestVideoTitle: String? = null,
    val latestVideoThumbnailUri: String = "",
    val latestVideoPublishedAt: Long = 0L,
    val latestVideoDurationSeconds: Long = 0L,
    val latestVideoViews: Long = 0L,
    val latestVideoLikes: Long = 0L,
    val latestVideoComments: Int = 0,
    val latestVideoRankInChannel: Int = 0,
    val latestVideoTotalInChannel: Int = 0,
    val latestVideoAvgPercentageViewed: Double = 0.0,
    val latestVideoAvgViewDurationSeconds: Double = 0.0
)
