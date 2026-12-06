package com.example.localization

import com.example.model.AppLanguage

/**
 * বাংলা নোট:
 * PART 10 ও PART 11 অনুযায়ী Owner Box-এর Shorts Management, Advertisement Control
 * এবং AI Assistant Control-এর জন্য সম্পূর্ণ UTF-8 দ্বিভাষিক (বাংলা ও English) অনুবাদ কী (Translation Key)।
 */
enum class ShortsMgmtSectionKey(
    val id: String,
    val titleBn: String,
    val titleEn: String,
    val subtitleBn: String,
    val subtitleEn: String
) {
    MAIN_CONTROL("shorts_main_control", "শর্টস প্রধান নিয়ন্ত্রণ", "Shorts Main Control", "মাস্টার সুইচ ও ১২টি কোর ফিচার", "Master switch & 12 core features"),
    CAMERA_SETTINGS("shorts_camera_settings", "শর্টস ক্যামেরা সেটিংস", "Shorts Camera Settings", "ফ্রন্ট/ব্যাক, ফ্ল্যাশ, জুম, টাইমার ও রেজোলিউশন", "Front/Back, flash, zoom, timer & resolution"),
    EFFECTS_STUDIO("shorts_effects_studio", "ইফেক্টস স্টুডিও", "Effects Studio", "বিউটি, ফানি, নিয়ন, ৩ডি, এআর ও ব্যাকগ্রাউন্ড", "Beauty, Funny, Neon, 3D, AR & Background"),
    FILTER_MANAGEMENT("shorts_filter_mgmt", "ফিল্টার ব্যবস্থাপনা", "Filter Management", "কালার ফিল্টার চালু/বন্ধ ও প্রিভিউ", "Color filters ON/OFF & preview"),
    AUDIO_VOICE("shorts_audio_voice", "অডিও ও ভয়েস ইফেক্টস", "Audio & Voice Effects", "ভয়েসওভার, মিউজিক, সাউন্ড ও ডিজে কন্ট্রোল", "Voiceover, Music, SFX & DJ control"),
    VIDEO_EDITING("shorts_video_editing", "ভিডিও এডিটিং নিয়ন্ত্রণ", "Video Editing Control", "ট্রিম, ক্রপ, স্পিড ও টেক্সট ওভারলে", "Trim, Crop, Speed & Text overlay"),
    UPLOAD_SETTINGS("shorts_upload_settings", "শর্টস আপলোড সেটিংস", "Shorts Upload Settings", "সময়সীমা, সাইজ, ফরম্যাট ও অনুমোদন নিয়ম", "Duration, size, format & approval rules"),
    AD_CONTROL_AND_FORMATS("shorts_ad_control", "শর্টস বিজ্ঞাপন ও ফরম্যাট", "Shorts Ad Control & Formats", "ফুল স্ক্রিন বিজ্ঞাপন নিয়ম ও ১০টি ফরম্যাট", "Full screen ad cadence & 10 formats"),
    AD_VIDEO_LIBRARY("shorts_ad_library", "বিজ্ঞাপন ভিডিও লাইব্রেরি", "Advertisement Video Library", "বিজ্ঞাপন আপলোড, প্রিভিউ, অনুমোদন ও প্রকাশ", "Upload, preview, approve & publish ads"),
    CHANNEL_AD_ASSIGNMENT("shorts_channel_assign", "চ্যানেল বিজ্ঞাপন বরাদ্দ", "Channel Ad Assignment", "নির্দিষ্ট চ্যানেলে বিজ্ঞাপন বরাদ্দ ও সূচি", "Assign ads to specific channels & rules"),
    AD_SCHEDULE("shorts_ad_schedule", "বিজ্ঞাপন সময়সূচি", "Advertisement Schedule", "শুরু-শেষ তারিখ, ঘণ্টা ও বিরতি ব্যবস্থাপনা", "Start/end dates, active hours & intervals"),
    SHORTS_ANALYTICS("shorts_analytics", "শর্টস ও বিজ্ঞাপন অ্যানালিটিক্স", "Shorts & Ad Analytics", "মোট শর্টস, ভিউ, ইমপ্রেশন, স্কিপ ও সমাপ্তি", "Total Shorts, views, impressions & skips"),
    AI_ASSISTANT_CONTROL("shorts_ai_control", "AI সহকারী নিয়ন্ত্রণ", "AI Assistant Control", "১৮টি AI সুবিধা, অনুমতি ও সুপারিশ অনুমোদন", "18 AI tasks, permissions & approvals"),
    LANGUAGE_SETTINGS("shorts_language_settings", "ভাষা ও অডিট সেটিংস", "Language & Audit Settings", "বাংলা / English পরিবর্তন ও অডিট লগ", "Switch Bangla / English & view audit logs");

    fun title(isBn: Boolean): String = if (isBn) titleBn else titleEn
    fun subtitle(isBn: Boolean): String = if (isBn) subtitleBn else subtitleEn
}

data class OwnerShortsUiStrings(
    val isBn: Boolean,
    val ownerPanelTitle: String,
    val ownerBreadcrumb: String,
    val shortsMgmtTitle: String,
    val shortsMgmtSubtitle: String,
    val backLabel: String,
    val activeBadge: String,
    val offBadge: String,
    val greenTickLabel: String,
    val redCrossLabel: String,
    val masterSwitchLabel: String,
    val saveBtn: String,
    val addNewBtn: String,
    val editBtn: String,
    val previewBtn: String,
    val approveBtn: String,
    val publishBtn: String,
    val pauseBtn: String,
    val resumeBtn: String,
    val disableBtn: String,
    val enableBtn: String,
    val archiveBtn: String,
    val restoreBtn: String,
    val rejectBtn: String,
    val editAndApproveBtn: String,
    val cancelBtn: String,
    val searchHint: String,
    val allFilterLabel: String,
    val activityLogTitle: String,
    val noDataFound: String,
    val languageSwitchTitle: String,
    val languageBangla: String,
    val languageEnglish: String,
    val ownerApprovalGateMsg: String,
    val aiBlockedMsg: String,
    val cloudStorageTitle: String,
    val securityAuditTitle: String
)

object OwnerShortsLocalization {
    fun forLanguage(language: AppLanguage): OwnerShortsUiStrings {
        val isBn = language == AppLanguage.BENGALI
        return if (isBn) {
            OwnerShortsUiStrings(
                isBn = true,
                ownerPanelTitle = "YOU DVD ওনার বক্স",
                ownerBreadcrumb = "ওনার বক্স → সকল অ্যাপ সেটিংস → শর্টস ম্যানেজমেন্ট",
                shortsMgmtTitle = "অ্যাডভান্সড শর্টস ম্যানেজমেন্ট",
                shortsMgmtSubtitle = "সম্পূর্ণ মালিক-নিয়ন্ত্রিত শর্টস, বিজ্ঞাপন ও AI সিস্টেম",
                backLabel = "ফিরে যান",
                activeBadge = "চালু",
                offBadge = "বন্ধ",
                greenTickLabel = "অনুমোদিত (✓)",
                redCrossLabel = "বন্ধ / অননুমোদিত (✕)",
                masterSwitchLabel = "মাস্টার সুইচ",
                saveBtn = "সংরক্ষণ করুন",
                addNewBtn = "নতুন যোগ করুন",
                editBtn = "সম্পাদনা",
                previewBtn = "প্রিভিউ",
                approveBtn = "অনুমোদন",
                publishBtn = "প্রকাশ করুন",
                pauseBtn = "বিরতি",
                resumeBtn = "চালু করুন",
                disableBtn = "নিষ্ক্রিয়",
                enableBtn = "সক্রিয়",
                archiveBtn = "আর্কাইভ",
                restoreBtn = "পুনরুদ্ধার",
                rejectBtn = "বাতিল",
                editAndApproveBtn = "সম্পাদনা ও অনুমোদন",
                cancelBtn = "বাতিল করুন",
                searchHint = "নাম, চ্যানেল বা আইডি খুঁজুন...",
                allFilterLabel = "সবগুলো",
                activityLogTitle = "কার্যক্রম ও অডিট লগ",
                noDataFound = "কোনো তথ্য পাওয়া যায়নি",
                languageSwitchTitle = "ওনার বক্স ভাষা নির্বাচন করুন",
                languageBangla = "বাংলা (Bangla)",
                languageEnglish = "English",
                ownerApprovalGateMsg = "মালিকের অনুমোদন ছাড়া কোনো বিজ্ঞাপন বা AI সিদ্ধান্ত কার্যকর হবে না।",
                aiBlockedMsg = "AI অনুমতি বন্ধ (✕) — মালিক চালু না করা পর্যন্ত এই কাজ নিষিদ্ধ।",
                cloudStorageTitle = "ক্লাউড স্টোরেজ ও ডাটাবেজ সিঙ্ক",
                securityAuditTitle = "নিরাপত্তা, কপিরাইট ও মালিক অনুমোদন লগ"
            )
        } else {
            OwnerShortsUiStrings(
                isBn = false,
                ownerPanelTitle = "YOU DVD Owner Box",
                ownerBreadcrumb = "Owner Box → All App Settings → Shorts Management",
                shortsMgmtTitle = "Advanced Shorts Management",
                shortsMgmtSubtitle = "Owner-Controlled Shorts, Advertisements & AI System",
                backLabel = "Back",
                activeBadge = "ACTIVE",
                offBadge = "OFF",
                greenTickLabel = "ENABLED / APPROVED (✓)",
                redCrossLabel = "DISABLED / NOT APPROVED (✕)",
                masterSwitchLabel = "Master Switch",
                saveBtn = "Save Settings",
                addNewBtn = "Add New",
                editBtn = "Edit",
                previewBtn = "Preview",
                approveBtn = "Approve",
                publishBtn = "Publish",
                pauseBtn = "Pause",
                resumeBtn = "Resume",
                disableBtn = "Disable",
                enableBtn = "Enable",
                archiveBtn = "Archive",
                restoreBtn = "Restore",
                rejectBtn = "Reject",
                editAndApproveBtn = "Edit & Approve",
                cancelBtn = "Cancel",
                searchHint = "Search by name, channel or ID...",
                allFilterLabel = "All",
                activityLogTitle = "Activity & Audit Log",
                noDataFound = "No records found",
                languageSwitchTitle = "Select Owner Box Language",
                languageBangla = "বাংলা (Bangla)",
                languageEnglish = "English",
                ownerApprovalGateMsg = "No advertisement or AI recommendation activates without Owner approval.",
                aiBlockedMsg = "AI permission is RED CROSS (✕) — blocked at backend until Owner enables it.",
                cloudStorageTitle = "Cloud Storage & Database Sync",
                securityAuditTitle = "Security, Copyright & Owner Audit Log"
            )
        }
    }

    val adFormatCatalog: List<Triple<String, String, String>> = listOf(
        Triple("FULL_SCREEN_VIDEO", "ফুল স্ক্রিন ভিডিও বিজ্ঞাপন", "Full Screen Video Advertisement"),
        Triple("SKIPPABLE", "স্কিপযোগ্য বিজ্ঞাপন (Skippable)", "Skippable Advertisement"),
        Triple("NON_SKIPPABLE", "নন-স্কিপেবল বিজ্ঞাপন", "Non-Skippable Advertisement"),
        Triple("SPONSORED_SHORTS", "স্পন্সর্ড শর্টস", "Sponsored Shorts"),
        Triple("OVERLAY_AD", "ওভারলে বিজ্ঞাপন", "Overlay Advertisement"),
        Triple("BOTTOM_BANNER", "নিচের ব্যানার বিজ্ঞাপন", "Bottom Banner Advertisement"),
        Triple("PRODUCT_AD", "পণ্য বিজ্ঞাপন (Product Ad)", "Product Advertisement"),
        Triple("INTERACTIVE_AD", "ইন্টারঅ্যাক্টিভ বিজ্ঞাপন", "Interactive Advertisement"),
        Triple("APP_INSTALL_AD", "অ্যাপ ইনস্টল বিজ্ঞাপন", "App Install Advertisement"),
        Triple("BRAND_PROMOTION", "ব্র্যান্ড প্রচার বিজ্ঞাপন", "Brand Promotion Advertisement")
    )

    fun formatLabel(code: String, isBn: Boolean): String {
        val found = adFormatCatalog.firstOrNull { it.first.equals(code, ignoreCase = true) }
        return if (found != null) (if (isBn) found.second else found.third) else code
    }

    fun adStatusLabel(status: String, isBn: Boolean): String = when (status.uppercase()) {
        "PENDING_APPROVAL" -> if (isBn) "অনুমোদনের অপেক্ষায়" else "Pending Approval"
        "APPROVED" -> if (isBn) "অনুমোদিত" else "Approved"
        "PUBLISHED" -> if (isBn) "প্রকাশিত (চলমান)" else "Published (Live)"
        "PAUSED" -> if (isBn) "বিরতিতে" else "Paused"
        "DISABLED" -> if (isBn) "নিষ্ক্রিয়" else "Disabled"
        "ARCHIVED" -> if (isBn) "আর্কাইভড" else "Archived"
        else -> status
    }
}
