package com.example.ai

import com.example.data.local.AiSettingPermissionEntity
import com.example.data.local.PlatformConfigEntity

data class OwnerSettingDescriptor(
    val key: String,
    val titleBn: String,
    val titleEn: String,
    val descriptionBn: String,
    val descriptionEn: String,
    val category: String,
    val controlType: String = "BOOLEAN_TOGGLE",
    val defaultRequiresApproval: Boolean = false,
    val aliases: List<String> = emptyList(),
    val readValue: (PlatformConfigEntity) -> String,
    val isBooleanEnabled: ((PlatformConfigEntity) -> Boolean)? = null,
    val applyBoolean: ((PlatformConfigEntity, Boolean) -> PlatformConfigEntity)? = null,
    val applyNumber: ((PlatformConfigEntity, Int) -> PlatformConfigEntity)? = null
)

object OwnerSettingRegistry {
    val descriptors: List<OwnerSettingDescriptor> = listOf(
        OwnerSettingDescriptor(
            key = "nidVerificationEnabled",
            titleBn = "চ্যানেল ও এনআইডি ভেরিফিকেশন",
            titleEn = "NID & Channel Verification",
            descriptionBn = "চালু থাকলে নতুন চ্যানেল তৈরির সময় NID নম্বর, সামনের ও পেছনের ছবি এবং সেলফি বাধ্যতামূলক হয়।",
            descriptionEn = "Requires NID card number, front/back photos, and live selfie when creating a channel.",
            category = "VERIFICATION",
            defaultRequiresApproval = false,
            aliases = listOf("nid", "verification", "চ্যানেল ভেরিফিকেশন", "এনআইডি", "ভেরিফিকেশন"),
            readValue = { if (it.nidVerificationEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.nidVerificationEnabled },
            applyBoolean = { cfg, v -> cfg.copy(nidVerificationEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "copyrightAutoCheckEnabled",
            titleBn = "কপিরাইট স্বয়ংক্রিয় যাচাই",
            titleEn = "Copyright Auto-Verification",
            descriptionBn = "আপলোড করা ভিডিও ও অডিওতে কপিরাইট মিল এবং দাবি স্বয়ংক্রিয়ভাবে যাচাই করে।",
            descriptionEn = "Automatically checks uploaded audio/video metadata and claims for potential copyright matches.",
            category = "SECURITY",
            defaultRequiresApproval = false,
            aliases = listOf("copyright", "কপিরাইট", "কপিরাইট যাচাই"),
            readValue = { if (it.copyrightAutoCheckEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.copyrightAutoCheckEnabled },
            applyBoolean = { cfg, v -> cfg.copy(copyrightAutoCheckEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "uploadSecurityScanEnabled",
            titleBn = "ভাইরাস ও ফাইল নিরাপত্তা স্ক্যান",
            titleEn = "Upload Security & Malware Scan",
            descriptionBn = "আপলোড করা ফাইল ও লিংক ক্ষতিকর কোড, ভাইরাস বা সন্দেহজনক এক্সটেনশনের জন্য স্ক্যান করে।",
            descriptionEn = "Scans uploaded files and links for malware extensions, phishing URLs, and unsafe payloads.",
            category = "SECURITY",
            defaultRequiresApproval = false,
            aliases = listOf("security", "virus", "malware", "ভাইরাস", "নিরাপত্তা স্ক্যান", "ফাইল স্ক্যান"),
            readValue = { if (it.uploadSecurityScanEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.uploadSecurityScanEnabled },
            applyBoolean = { cfg, v -> cfg.copy(uploadSecurityScanEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "autoHoldAbusiveUploads",
            titleBn = "অশ্লীল/আপত্তিকর ভিডিও আপলোড আটকানো",
            titleEn = "Auto-Hold Obscene or Abusive Uploads",
            descriptionBn = "ভিডিওতে অশ্লীলতা, গালিগালাজ, হুমকি বা সহিংসতা পাওয়া গেলে আপলোডের সাথে সাথে প্রকাশ আটকে রাখে।",
            descriptionEn = "Automatically holds uploaded videos detected with obscenity, profanity, threats, or violence.",
            category = "SECURITY",
            defaultRequiresApproval = false,
            aliases = listOf("obscenity", "অশ্লীলতা", "আপলোড আটকে রাখো", "গালিগালাজ", "auto hold"),
            readValue = { if (it.autoHoldAbusiveUploads) "ON" else "OFF" },
            isBooleanEnabled = { it.autoHoldAbusiveUploads },
            applyBoolean = { cfg, v -> cfg.copy(autoHoldAbusiveUploads = v) }
        ),
        OwnerSettingDescriptor(
            key = "guestWatchingEnabled",
            titleBn = "গেস্ট ভিডিও দেখা",
            titleEn = "Guest Video Watching",
            descriptionBn = "সাইন-ইন ছাড়া সাধারণ দর্শকদের ভিডিও দেখার অনুমতি নিয়ন্ত্রণ করে।",
            descriptionEn = "Allows visitors to watch public videos without signing in.",
            category = "FEATURES",
            aliases = listOf("guest", "গেস্ট", "অতিথি ভিডিও দেখা"),
            readValue = { if (it.guestWatchingEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.guestWatchingEnabled },
            applyBoolean = { cfg, v -> cfg.copy(guestWatchingEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "shortsEnabled",
            titleBn = "শর্টস ভিডিও ফিড",
            titleEn = "Shorts Feed & Upload",
            descriptionBn = "অ্যাপের শর্টস ট্যাব ও শর্টস ভিডিও আপলোড চালু বা বন্ধ করে।",
            descriptionEn = "Controls visibility and uploading of vertical Shorts videos across the app.",
            category = "FEATURES",
            aliases = listOf("shorts", "শর্টস", "শর্ট ভিডিও"),
            readValue = { if (it.shortsEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.shortsEnabled },
            applyBoolean = { cfg, v -> cfg.copy(shortsEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "liveStreamingEnabled",
            titleBn = "লাইভ স্ট্রিমিং (মাস্টার)",
            titleEn = "Live Streaming (Master)",
            descriptionBn = "ক্রিয়েটরদের লাইভ সম্প্রচার এবং লাইভ দেখার মাস্টার ফিচার চালু বা বন্ধ করে।",
            descriptionEn = "Master toggle for live broadcasting and viewing across YOU DVD.",
            category = "FEATURES",
            aliases = listOf("live", "লাইভ", "লাইভ স্ট্রিমিং"),
            readValue = { if (it.liveStreamingEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.liveStreamingEnabled },
            applyBoolean = { cfg, v -> cfg.copy(liveStreamingEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "singleLiveEnabled",
            titleBn = "একক লাইভ স্ট্রিমিং (Single Live)",
            titleEn = "Single Live Streaming",
            descriptionBn = "একক (১ জন) লাইভ স্ট্রিমিং আলাদাভাবে চালু বা বন্ধ করে। Multi-Guest বন্ধ থাকলেও এটি কাজ করে।",
            descriptionEn = "Independently enables or disables 1-person Single Live streaming.",
            category = "FEATURES",
            aliases = listOf("single live", "একক লাইভ", "solo live"),
            readValue = { if (it.singleLiveEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.singleLiveEnabled },
            applyBoolean = { cfg, v -> cfg.copy(singleLiveEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "multiGuestLiveEnabled",
            titleBn = "মাল্টি-গেস্ট লাইভ (Multi-Guest Live)",
            titleEn = "Multi-Guest Live Streaming",
            descriptionBn = "সর্বোচ্চ ১০ জন অংশগ্রহণকারী ও চ্যানেল ইনভাইটসহ যৌথ লাইভ আলাদাভাবে চালু বা বন্ধ করে।",
            descriptionEn = "Independently enables or disables Multi-Guest Live (up to 10 participants & channel invites).",
            category = "FEATURES",
            aliases = listOf("multi guest", "multi-guest", "মাল্টি গেস্ট", "যৌথ লাইভ"),
            readValue = { if (it.multiGuestLiveEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.multiGuestLiveEnabled },
            applyBoolean = { cfg, v -> cfg.copy(multiGuestLiveEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "homeLiveFeedEnabled",
            titleBn = "হোম লং ফিডে লাইভ ভিডিও কার্ড",
            titleEn = "Home Live Video Feed",
            descriptionBn = "হোম পেজের লং ভিডিও ফিডের মাঝে সক্রিয় লাইভ ভিডিও কার্ড দেখানো চালু বা বন্ধ করে।",
            descriptionEn = "Enables or disables interleaving active Live Video Cards inside the Home Long Video Feed.",
            category = "FEATURES",
            aliases = listOf("home live", "live feed", "হোম লাইভ"),
            readValue = { if (it.homeLiveFeedEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.homeLiveFeedEnabled },
            applyBoolean = { cfg, v -> cfg.copy(homeLiveFeedEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "homeLiveFeedApprovalRequired",
            titleBn = "হোম ফিডে লাইভ প্রকাশের অনুমতি (Owner Approval)",
            titleEn = "Require Owner Approval for Home Live Feed",
            descriptionBn = "চালু থাকলে ওনারের অনুমোদন ছাড়া কোনো লাইভ ভিডিও হোম পেজের লং ফিডে প্রদর্শিত হবে না।",
            descriptionEn = "When ON, active broadcasts require Owner approval before appearing in the Home Long Video Feed.",
            category = "FEATURES",
            aliases = listOf("live approval", "home live approval", "লাইভ অনুমতি"),
            readValue = { if (it.homeLiveFeedApprovalRequired) "ON" else "OFF" },
            isBooleanEnabled = { it.homeLiveFeedApprovalRequired },
            applyBoolean = { cfg, v -> cfg.copy(homeLiveFeedApprovalRequired = v) }
        ),
        OwnerSettingDescriptor(
            key = "downloadsEnabled",
            titleBn = "অফলাইন ডাউনলোড",
            titleEn = "Offline Downloads",
            descriptionBn = "ব্যবহারকারীরা অফলাইনে ভিডিও ডাউনলোড করতে পারবে কিনা তা নিয়ন্ত্রণ করে।",
            descriptionEn = "Allows or restricts offline video downloading for signed-in users.",
            category = "FEATURES",
            aliases = listOf("download", "downloads", "ডাউনলোড", "অফলাইন ডাউনলোড"),
            readValue = { if (it.downloadsEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.downloadsEnabled },
            applyBoolean = { cfg, v -> cfg.copy(downloadsEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "commentsEnabled",
            titleBn = "গ্লোবাল কমেন্ট সেকশন",
            titleEn = "Global Comments",
            descriptionBn = "সব ভিডিওতে মন্তব্য (কমেন্ট) করার সুবিধা চালু বা বন্ধ করে।",
            descriptionEn = "Enables or disables commenting across all videos on the platform.",
            category = "FEATURES",
            aliases = listOf("comment", "comments", "কমেন্ট", "মন্তব্য"),
            readValue = { if (it.commentsEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.commentsEnabled },
            applyBoolean = { cfg, v -> cfg.copy(commentsEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "internationalPaymentsEnabled",
            titleBn = "ইন্টারন্যাশনাল পেমেন্ট",
            titleEn = "International Payments",
            descriptionBn = "আন্তর্জাতিক পেমেন্ট ও উত্তোলন পদ্ধতি চালু বা বন্ধ রাখে।",
            descriptionEn = "Controls international payout/payment method availability.",
            category = "MONETIZATION",
            defaultRequiresApproval = true,
            aliases = listOf("international", "ইন্টারন্যাশনাল পেমেন্ট", "বিদেশি পেমেন্ট"),
            readValue = { if (it.internationalPaymentsEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.internationalPaymentsEnabled },
            applyBoolean = { cfg, v -> cfg.copy(internationalPaymentsEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "faceVerificationEnabled",
            titleBn = "ফেস ভেরিফিকেশন",
            titleEn = "Face Verification",
            descriptionBn = "ভবিষ্যতের ফেস আইডি যাচাই ব্যবস্থা চালু বা বন্ধ করে।",
            descriptionEn = "Controls optional biometric face verification checks.",
            category = "VERIFICATION",
            aliases = listOf("face", "ফেস ভেরিফিকেশন"),
            readValue = { if (it.faceVerificationEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.faceVerificationEnabled },
            applyBoolean = { cfg, v -> cfg.copy(faceVerificationEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "ownerCallEnabled",
            titleBn = "সরাসরি ফোন কল ও হটলাইন",
            titleEn = "Direct Call & Hotline",
            descriptionBn = "ওনার প্যানেল ও সাপোর্টে সরাসরি ফোন কল সুবিধা চালু বা বন্ধ করে।",
            descriptionEn = "Enables or disables in-app direct call and hotline dialing.",
            category = "FEATURES",
            aliases = listOf("call", "hotline", "ফোন কল", "কল", "হটলাইন"),
            readValue = { if (it.ownerCallEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.ownerCallEnabled },
            applyBoolean = { cfg, v -> cfg.copy(ownerCallEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "adSkipSeconds",
            titleBn = "বিজ্ঞাপন স্কিপ সময় (সেকেন্ড)",
            titleEn = "Ad Skip Duration (Seconds)",
            descriptionBn = "ভিডিও বিজ্ঞাপন কত সেকেন্ড পর স্কিপ করা যাবে তা নির্ধারণ করে।",
            descriptionEn = "Sets how many seconds before a viewer can skip pre-roll ads.",
            category = "MONETIZATION",
            controlType = "NUMBER",
            aliases = listOf("ad skip", "বিজ্ঞাপন", "অ্যাড স্কিপ"),
            readValue = { "${it.adSkipSeconds}s" },
            applyNumber = { cfg, n -> cfg.copy(adSkipSeconds = n.coerceIn(1, 30)) }
        ),
        OwnerSettingDescriptor(
            key = "maxUploadSizeMb",
            titleBn = "সর্বোচ্চ আপলোড সাইজ (MB)",
            titleEn = "Max Upload Size (MB)",
            descriptionBn = "ক্রিয়েটররা সর্বোচ্চ কত মেগাবাইট পর্যন্ত ভিডিও আপলোড করতে পারবেন তা নির্ধারণ করে।",
            descriptionEn = "Sets the maximum allowed video file size in megabytes.",
            category = "FEATURES",
            controlType = "NUMBER",
            aliases = listOf("max upload", "আপলোড সাইজ"),
            readValue = { "${it.maxUploadSizeMb} MB" },
            applyNumber = { cfg, n -> cfg.copy(maxUploadSizeMb = n.coerceIn(10, 10240)) }
        ),
        OwnerSettingDescriptor(
            key = "minWithdrawalBdt",
            titleBn = "সর্বনিম্ন টাকা উত্তোলন (BDT)",
            titleEn = "Minimum Withdrawal (BDT)",
            descriptionBn = "ক্রিয়েটররা সর্বনিম্ন কত টাকা হলে উত্তোলনের আবেদন করতে পারবেন তা নির্ধারণ করে।",
            descriptionEn = "Sets the minimum BDT balance required to request a payout.",
            category = "MONETIZATION",
            controlType = "NUMBER",
            defaultRequiresApproval = true,
            aliases = listOf("withdrawal", "উত্তোলন", "মিনিমাম টাকা"),
            readValue = { "৳${it.minWithdrawalBdt.toInt()}" },
            applyNumber = { cfg, n -> cfg.copy(minWithdrawalBdt = n.coerceAtLeast(100).toDouble()) }
        ),
        OwnerSettingDescriptor(
            key = "measurementWindowMonths",
            titleBn = "মনিটাইজেশন সময়সীমা (মাস)",
            titleEn = "Monetization Watch Window (Months)",
            descriptionBn = "মনিটাইজেশনের জন্য কত মাসের ওয়াচ-আওয়ার হিসাব করা হবে তা নির্ধারণ করে।",
            descriptionEn = "Sets the rolling window in months used to measure valid watch hours.",
            category = "MONETIZATION",
            controlType = "NUMBER",
            aliases = listOf("window", "months", "সময়সীমা", "মাস"),
            readValue = { "${it.measurementWindowMonths} mo" },
            applyNumber = { cfg, n -> cfg.copy(measurementWindowMonths = n.coerceIn(1, 36)) }
        ),
        OwnerSettingDescriptor(
            key = "videoUploadsEnabled",
            titleBn = "ভিডিও ফিচার ও আপলোড",
            titleEn = "Video Feature & Uploads",
            descriptionBn = "দীর্ঘ ভিডিও আপলোড এবং ভিডিও ফিচার চালু বা বন্ধ করে।",
            descriptionEn = "Master switch for long video uploads and video publishing.",
            category = "FEATURES",
            aliases = listOf("video", "ভিডিও", "ভিডিও আপলোড"),
            readValue = { if (it.videoUploadsEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.videoUploadsEnabled },
            applyBoolean = { cfg, v -> cfg.copy(videoUploadsEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "storyEnabled",
            titleBn = "স্টোরি ফিচার (Story)",
            titleEn = "Story Feature (Text/Photo Only)",
            descriptionBn = "হোমপেজের স্টোরি সেকশন ও ছবি/টেক্সট স্টোরি তৈরি চালু বা বন্ধ করে।",
            descriptionEn = "Controls Story shelf and Text/Photo Story creation.",
            category = "FEATURES",
            aliases = listOf("story", "স্টোরি"),
            readValue = { if (it.storyEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.storyEnabled },
            applyBoolean = { cfg, v -> cfg.copy(storyEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "postEnabled",
            titleBn = "কমিউনিটি পোস্ট (Post)",
            titleEn = "Community Posts",
            descriptionBn = "ক্রিয়েটরদের কমিউনিটি পোস্ট ও পোল তৈরি চালু বা বন্ধ করে।",
            descriptionEn = "Controls creating and viewing community posts.",
            category = "FEATURES",
            aliases = listOf("post", "পোস্ট", "কমিউনিটি পোস্ট"),
            readValue = { if (it.postEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.postEnabled },
            applyBoolean = { cfg, v -> cfg.copy(postEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "searchEnabled",
            titleBn = "সার্চ সিস্টেম (Search)",
            titleEn = "Public Search System",
            descriptionBn = "অ্যাপের হোমপেজ সার্চ বার ও সার্চ ফলাফল চালু বা বন্ধ করে।",
            descriptionEn = "Master toggle for app search box and public results.",
            category = "FEATURES",
            aliases = listOf("search", "সার্চ"),
            readValue = { if (it.searchEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.searchEnabled },
            applyBoolean = { cfg, v -> cfg.copy(searchEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "adsEnabled",
            titleBn = "বিজ্ঞাপন ও হোমপেজ প্রোমো (Ads)",
            titleEn = "Advertisement & Home Promos",
            descriptionBn = "হোমপেজ ও ভিডিওতে মালিকের বিজ্ঞাপন ও প্রোমোশন প্রদর্শন চালু বা বন্ধ করে।",
            descriptionEn = "Master switch for homepage promo banners and video advertisements.",
            category = "MONETIZATION",
            aliases = listOf("ads", "advertisement", "বিজ্ঞাপন", "অ্যাড", "প্রোমো"),
            readValue = { if (it.adsEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.adsEnabled },
            applyBoolean = { cfg, v -> cfg.copy(adsEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "cloudSyncEnabled",
            titleBn = "ক্লাউড সিঙ্ক (Cloud Sync)",
            titleEn = "Cloud Sync (Firebase)",
            descriptionBn = "Firebase Firestore ক্লাউড সিঙ্ক সক্রিয় বা সাময়িক বন্ধ করে।",
            descriptionEn = "Enables or pauses Cloud Firestore synchronization.",
            category = "CLOUD",
            aliases = listOf("cloud", "ক্লাউড"),
            readValue = { if (it.cloudSyncEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.cloudSyncEnabled },
            applyBoolean = { cfg, v -> cfg.copy(cloudSyncEnabled = v) }
        ),
        OwnerSettingDescriptor(
            key = "searchEngineEnabled",
            titleBn = "সার্চ ইঞ্জিন ও ইনডেক্সিং",
            titleEn = "Search Indexing Engine",
            descriptionBn = "স্বয়ংক্রিয় সার্চ ইনডেক্স আপডেট ও র‍্যাংকিং ইঞ্জিন চালু বা বন্ধ করে।",
            descriptionEn = "Controls search index updates and ranking engine.",
            category = "CLOUD",
            aliases = listOf("search engine", "সার্চ ইঞ্জিন"),
            readValue = { if (it.searchEngineEnabled) "ON" else "OFF" },
            isBooleanEnabled = { it.searchEngineEnabled },
            applyBoolean = { cfg, v -> cfg.copy(searchEngineEnabled = v) }
        )
    )

    fun findByKeyOrAlias(query: String): OwnerSettingDescriptor? {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return null
        return descriptors.firstOrNull { d ->
            d.key.equals(clean, ignoreCase = true) ||
                d.titleEn.equals(clean, ignoreCase = true) ||
                d.titleBn.equals(clean, ignoreCase = true) ||
                d.aliases.any { alias -> clean.contains(alias.lowercase()) }
        }
    }

    fun defaultPermissionEntities(config: PlatformConfigEntity): List<AiSettingPermissionEntity> =
        descriptors.map { d ->
            AiSettingPermissionEntity(
                settingKey = d.key,
                titleBn = d.titleBn,
                titleEn = d.titleEn,
                descriptionBn = d.descriptionBn,
                descriptionEn = d.descriptionEn,
                category = d.category,
                controlType = d.controlType,
                currentValueText = d.readValue(config),
                aiAllowedToControl = true,
                requiresOwnerApproval = d.defaultRequiresApproval,
                isRegisteredCustom = false
            )
        }

    fun buildCatalogSnapshot(
        config: PlatformConfigEntity,
        permissions: List<AiSettingPermissionEntity>
    ): String {
        val permMap = permissions.associateBy { it.settingKey }
        val lines = mutableListOf<String>()
        descriptors.forEach { d ->
            val p = permMap[d.key]
            val value = d.readValue(config)
            val allowed = p?.aiAllowedToControl ?: true
            val approval = p?.requiresOwnerApproval ?: d.defaultRequiresApproval
            lines += "- ${d.key} (${d.titleBn} / ${d.titleEn}): বর্তমান=$value | AI অনুমতি=${if (allowed) "YES" else "NO"} | মালিক অনুমোদন=${if (approval) "REQUIRED" else "AUTO"} | কাজ: ${d.descriptionBn}"
        }
        permissions.filter { it.isRegisteredCustom }.forEach { custom ->
            lines += "- ${custom.settingKey} (${custom.titleBn} / ${custom.titleEn}): বর্তমান=${custom.currentValueText} | AI অনুমতি=${if (custom.aiAllowedToControl) "YES" else "NO"} | কাজ: ${custom.descriptionBn}"
        }
        return lines.joinToString("\n")
    }

    val ownerAiDashboardPermissions: List<AiSettingPermissionEntity> = listOf(
        // 7 Advertising AI Permissions
        AiSettingPermissionEntity("ai_ad_management", "বিজ্ঞাপন ব্যবস্থাপনা", "Ad Management", "বিজ্ঞাপন চালু/বন্ধ ও ধরন পরিচালনা করতে পারবে।", "Allows AI to assist with ad settings & status.", "AI_ADS", "AI_PERMISSION", "চালু", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("ai_ad_verify", "বিজ্ঞাপন যাচাই", "Ad Verification", "নতুন বিজ্ঞাপনের মিডিয়া ও পেমেন্ট যাচাইয়ে সহায়তা করবে।", "Allows AI to run ad media/payment checks.", "AI_ADS", "AI_PERMISSION", "চালু", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("ai_ad_publish", "বিজ্ঞাপন প্রকাশ", "Ad Publishing", "বিজ্ঞাপন প্রকাশ বা লাইভ লঞ্চ করার অনুমতি।", "Allows AI to prepare or queue ad publishing.", "AI_ADS", "AI_PERMISSION", "বন্ধ", aiAllowedToControl = false, requiresOwnerApproval = true),
        AiSettingPermissionEntity("ai_ad_rotation", "বিজ্ঞাপন রোটেশন", "Ad Rotation", "একাধিক বিজ্ঞাপনের পর্যায়ক্রমিক রোটেশন পরিচালনা।", "Allows AI to manage ad rotation order.", "AI_ADS", "AI_PERMISSION", "চালু", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("ai_ad_schedule", "বিজ্ঞাপন সময়সূচি", "Ad Schedule", "বিজ্ঞাপনের শুরু ও শেষের সময়সূচি নির্ধারণ।", "Allows AI to assist with ad schedules.", "AI_ADS", "AI_PERMISSION", "চালু", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("ai_ad_report", "বিজ্ঞাপন রিপোর্ট", "Ad Reports", "বিজ্ঞাপনের ইমপ্রেশন, স্কিপ ও সমাপ্তি রিপোর্ট তৈরি।", "Allows AI to generate ad performance reports.", "AI_ADS", "AI_PERMISSION", "বন্ধ", aiAllowedToControl = false, requiresOwnerApproval = false),
        AiSettingPermissionEntity("ai_ad_revenue", "বিজ্ঞাপন আয় বিশ্লেষণ", "Ad Revenue Analytics", "দৈনিক/সাপ্তাহিক/মাসিক ও কোম্পানি-ভিত্তিক আয় বিশ্লেষণ।", "Allows AI to analyze verified ad revenue.", "AI_ADS", "AI_PERMISSION", "চালু", aiAllowedToControl = true, requiresOwnerApproval = false),

        // 8 Audience AI Permissions
        AiSettingPermissionEntity("ai_audience_analytics", "দর্শক বিশ্লেষণ", "Audience Analytics", "মোট দর্শক, সক্রিয় দর্শক, দেখার সময় ও ধরে রাখার হার বিশ্লেষণ।", "Allows AI to analyze audience watch patterns.", "AI_AUDIENCE", "AI_PERMISSION", "চালু", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("ai_channel_analytics", "চ্যানেল বিশ্লেষণ", "Channel Analytics", "চ্যানেলের সাবস্ক্রাইবার, ভিউ ও ওয়াচ-টাইম বিশ্লেষণ।", "Allows AI to inspect channel analytics.", "AI_AUDIENCE", "AI_PERMISSION", "চালু", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("ai_video_analytics", "ভিডিও বিশ্লেষণ", "Video Analytics", "ভিডিওর ভিউ, লাইক, শেয়ার ও রিটেনশন বিশ্লেষণ।", "Allows AI to inspect video-level analytics.", "AI_AUDIENCE", "AI_PERMISSION", "বন্ধ", aiAllowedToControl = false, requiresOwnerApproval = false),
        AiSettingPermissionEntity("ai_trending_check", "ট্রেন্ডিং ভিডিও পরীক্ষা", "Trending Check", "বর্তমান ট্রেন্ডিং ভিডিও ও চ্যানেল শনাক্তকরণ।", "Allows AI to inspect trending videos & channels.", "AI_AUDIENCE", "AI_PERMISSION", "চালু", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("ai_smart_promo", "স্মার্ট ভিডিও প্রচার", "Smart Video Promotion", "দর্শকের আগ্রহ অনুযায়ী স্মার্ট ভিডিও প্রচার সাজেশন।", "Allows AI to manage smart promotion insights.", "AI_AUDIENCE", "AI_PERMISSION", "চালু", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("ai_creator_promo", "নতুন ও ছোট চ্যানেল প্রচার", "New & Small Creator Promo", "নতুন ক্রিয়েটর ও ছোট চ্যানেল প্রচারের নিয়ম পরিচালনা।", "Allows AI to inspect & assist creator promotion.", "AI_AUDIENCE", "AI_PERMISSION", "চালু", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("ai_analytics_report", "রিপোর্ট তৈরি", "Analytics Report", "দর্শক, চ্যানেল ও ভিডিওর সার্বিক বিশ্লেষণ রিপোর্ট তৈরি।", "Allows AI to compile full analytics reports.", "AI_AUDIENCE", "AI_PERMISSION", "বন্ধ", aiAllowedToControl = false, requiresOwnerApproval = false),
        AiSettingPermissionEntity("ai_smart_suggestion", "স্মার্ট সাজেশন", "Smart Suggestions", "ক্রিয়েটর ও বিজ্ঞাপনের জন্য স্মার্ট এআই সুপারিশ।", "Allows AI to generate growth & promotion suggestions.", "AI_AUDIENCE", "AI_PERMISSION", "বন্ধ", aiAllowedToControl = false, requiresOwnerApproval = false)
    )

    val shortsMoreMenuPermissions: List<AiSettingPermissionEntity> = listOf(
        AiSettingPermissionEntity("shorts_opt_save", "Save to YOU DVD (Shorts)", "Save to YOU DVD (Shorts)", "শর্টস মেনুতে ভিডিও সেভ অপশন চালু বা বন্ধ করে।", "Controls Save to YOU DVD option in Shorts More Menu.", "SHORTS_MENU", "BOOLEAN_TOGGLE", "ON", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("shorts_opt_download", "Download to Phone (Shorts)", "Download to Phone (Shorts)", "শর্টস মেনুতে ফোন ডাউনলোড অপশন চালু বা বন্ধ করে।", "Controls Download to Phone option in Shorts More Menu.", "SHORTS_MENU", "BOOLEAN_TOGGLE", "ON", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("shorts_opt_playlist", "Add to Playlist (Shorts)", "Add to Playlist (Shorts)", "শর্টস মেনুতে প্লেলিস্টে যোগ করার অপশন নিয়ন্ত্রণ করে।", "Controls Add to Playlist option in Shorts More Menu.", "SHORTS_MENU", "BOOLEAN_TOGGLE", "ON", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("shorts_opt_report", "Report Video (Shorts)", "Report Video (Shorts)", "শর্টস মেনুতে ভিডিও রিপোর্ট অপশন নিয়ন্ত্রণ করে।", "Controls Report Video option in Shorts More Menu.", "SHORTS_MENU", "BOOLEAN_TOGGLE", "ON", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("shorts_opt_not_interested", "Not Interested (Shorts)", "Not Interested (Shorts)", "শর্টস মেনুতে আগ্রহী নই (Not Interested) অপশন নিয়ন্ত্রণ করে।", "Controls Not Interested option in Shorts More Menu.", "SHORTS_MENU", "BOOLEAN_TOGGLE", "ON", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("shorts_opt_video_info", "Video Information (Shorts)", "Video Information (Shorts)", "শর্টস মেনুতে ভিডিও তথ্য দেখার অপশন নিয়ন্ত্রণ করে।", "Controls Video Information option in Shorts More Menu.", "SHORTS_MENU", "BOOLEAN_TOGGLE", "ON", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("shorts_opt_auto_dub_badge", "Auto-Dubbed Label (Shorts)", "Auto-Dubbed Label (Shorts)", "শর্টস প্লেয়ারে Auto-Dubbed লেবেল প্রদর্শন নিয়ন্ত্রণ করে।", "Controls Auto-Dubbed badge visibility on Shorts.", "SHORTS_MENU", "BOOLEAN_TOGGLE", "ON", aiAllowedToControl = true, requiresOwnerApproval = false)
    )

    // PART 7 & PART 8: Granular AI Assistant Permissions for Shorts Management & Ads
    // ডিফল্ট নিয়ম: Shorts/Camera/Effects/Filters/Ad Review = Green Tick (✓);
    // Ad Publish, Channel Assignment, Ad Delete, Payment Approval, Final Ad Approval = Red Cross (✕)
    val shortsAiControlPermissions: List<AiSettingPermissionEntity> = listOf(
        AiSettingPermissionEntity("shorts_ai_system_settings", "Shorts System Settings Control", "Shorts System Settings Control", "মালিকের অনুমতি থাকলে শর্টস প্রধান নিয়ন্ত্রণ সেটিংস পরিচালনা করবে।", "Manage Shorts main system settings when enabled by Owner.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_camera_settings", "Camera Settings Control", "Camera Settings Control", "ফ্রন্ট/ব্যাক ক্যামেরা, ফ্ল্যাশ, জুম ও টাইমার সেটিংস পরিচালনা।", "Manage Shorts camera settings when enabled.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_effects_mgmt", "Effects Management", "Effects Management", "Effects Studio আইটেম চালু/বন্ধ ও বিশ্লেষণ।", "Manage Effects Studio items.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_filter_mgmt", "Filter Management", "Filter Management", "কালার ফিল্টার তালিকা ও অবস্থা ব্যবস্থাপনা।", "Manage color filters availability.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_audio_voice", "Audio & Voice Control", "Audio & Voice Control", "অডিও, মিউজিক ও ভয়েস ইফেক্টস সেটিংস পরিচালনা।", "Manage Audio & Voice settings.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_video_editing", "Video Editing Control", "Video Editing Control", "ট্রিম, ক্রপ, স্পিড ও টেক্সট এডিটিং টুল নিয়ন্ত্রণ।", "Manage video editing controls.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_upload_settings", "Upload Settings Control", "Upload Settings Control", "শর্টস আপলোড ফরম্যাট, সাইজ ও সময়সীমা নিয়ন্ত্রণ।", "Manage upload size, duration and format limits.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_ad_review", "Advertisement Review & Library Analysis", "Advertisement Review & Library Analysis", "বিজ্ঞাপন ভিডিও লাইব্রেরি যাচাই ও স্কিপ/ইমপ্রেশন বিশ্লেষণ।", "Analyze Ad Library & flag high-skip or quality issues.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("shorts_ai_ad_compatibility", "New Effect & Ad Compatibility Check", "New Effect & Ad Compatibility Check", "নতুন ইফেক্ট বা বিজ্ঞাপন সিস্টেমের সাথে সামঞ্জস্যপূর্ণ কিনা পরীক্ষা।", "Check compatibility of new effects & ad creatives.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("shorts_ai_ad_schedule", "Advertisement Schedule Optimization", "Advertisement Schedule Optimization", "বিজ্ঞাপন দেখানোর সময় ও বিরতি (Frequency) বিশ্লেষণ ও প্রস্তাব।", "Analyze and propose Shorts ad schedule & frequency.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_analytics_report", "Shorts Analytics & Ad Report", "Shorts Analytics & Ad Report", "মোট শর্টস, ভিউ, ইমপ্রেশন, স্কিপ ও CTR রিপোর্ট তৈরি।", "Compile Shorts & Ad Analytics performance reports.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = false),
        AiSettingPermissionEntity("shorts_ai_channel_fit", "Channel-Fit Ad Suggestion", "Channel-Fit Ad Suggestion", "কোন বিজ্ঞাপন কোন চ্যানেলে ও দেশে ভালো চলবে তার AI প্রস্তাব তৈরি।", "Generate channel-fit & country-fit ad proposals.", "SHORTS_AI", "AI_PERMISSION", "✓", aiAllowedToControl = true, requiresOwnerApproval = false),
        // Restricted by default (RED CROSS ✕)
        AiSettingPermissionEntity("shorts_ai_ad_publish", "Ad Publish Control", "Ad Publish Control", "বিজ্ঞাপন প্রকাশ/লাইভ করার AI অনুমতি (ডিফল্ট বন্ধ)।", "Allow AI to queue ad publishing (OFF by default).", "SHORTS_AI", "AI_PERMISSION", "✕", aiAllowedToControl = false, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_channel_assign", "Channel Ad Assignment Execution", "Channel Ad Assignment Execution", "চ্যানেলে সরাসরি বিজ্ঞাপন বরাদ্দ করার AI অনুমতি (ডিফল্ট বন্ধ)।", "Allow AI to assign ads to channels (OFF by default).", "SHORTS_AI", "AI_PERMISSION", "✕", aiAllowedToControl = false, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_ad_delete", "Ad Delete / Archive Control", "Ad Delete / Archive Control", "বিজ্ঞাপন আর্কাইভ বা মুছে ফেলার AI অনুমতি (ডিফল্ট বন্ধ)।", "Allow AI to archive/delete ads (OFF by default).", "SHORTS_AI", "AI_PERMISSION", "✕", aiAllowedToControl = false, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_payment_approval", "Paid Ad Payment Approval", "Paid Ad Payment Approval", "পেইড বিজ্ঞাপনের পেমেন্ট অনুমোদন করার AI অনুমতি (ডিফল্ট বন্ধ)।", "Allow AI to approve ad payments (OFF by default).", "SHORTS_AI", "AI_PERMISSION", "✕", aiAllowedToControl = false, requiresOwnerApproval = true),
        AiSettingPermissionEntity("shorts_ai_final_ad_approval", "Final Ad Approval Authority", "Final Ad Approval Authority", "বিজ্ঞাপনের চূড়ান্ত অনুমোদনের AI অনুমতি (ডিফল্ট বন্ধ)।", "Allow AI final ad approval (OFF by default).", "SHORTS_AI", "AI_PERMISSION", "✕", aiAllowedToControl = false, requiresOwnerApproval = true)
    )
}

