package com.example.localization

import java.util.Locale

data class InactiveChannelStrings(
    val languageCode: String,
    val languageDisplayName: String,
    val pageTitle: String,
    val pageSubtitle: String,
    val totalChannelsLabel: String,
    val inactiveChannelsLabel: String,
    val oneToTwoYearsLabel: String,
    val twoYearsCompletedLabel: String,
    val warningBannerTitle: String,
    val warningBannerBody: String,
    val sendMessageAllListedBtn: String,
    val bucket6mTo1y: String,
    val bucket1yTo18m: String,
    val bucket18mTo2y: String,
    val bucket2yPlus: String,
    val filterAllInactive: String,
    val filterReactivated: String,
    val colIndex: String,
    val colChannelName: String,
    val colOwnerName: String,
    val colLastActivity: String,
    val colInactiveDuration: String,
    val colVideos: String,
    val colStorage: String,
    val colStatus: String,
    val colActions: String,
    val statusActive: String,
    val statusReactivated: String,
    val statusWarning: String,
    val statusObservation: String,
    val statusFinalWarning: String,
    val statusPendingReview: String,
    val statusSuspended: String,
    val statusDeleted: String,
    val sendMessageRowBtn: String,
    val viewDetailsBtn: String,
    val messagePanelTitle: String,
    val messageTypeLabel: String,
    val messageTypeWarning: String,
    val messageTypeFinalNotice: String,
    val messageTypeClosureNotice: String,
    val messageSubjectLabel: String,
    val messageBodyLabel: String,
    val channelAppNotificationToggle: String,
    val channelEmailToggle: String,
    val summaryPanelTitle: String,
    val totalRecipientsLabel: String,
    val messageLanguageLabel: String,
    val sendTimeLabel: String,
    val sendTimeNowValue: String,
    val sendMessageNowBtn: String,
    val infoFooterNotice: String,
    val yearUnit: String,
    val monthUnit: String,
    val dayUnit: String,
    val personUnit: String,
    val metricsAndServerHeader: String,
    val serverStatusTitle: String,
    val runScanNowBtn: String,
    val retryPendingJobsBtn: String,
    val settingsThresholdsBtn: String,
    val popularVideosProtectedLabel: String,
    val reviewAndDeleteTitle: String,
    val reactivateChannelBtn: String,
    val suspendKeepPopularBtn: String,
    val permanentDeleteBtn: String,
    val defaultSubjectWarning: String,
    val defaultBodyWarning: String,
    val defaultSubjectFinalNotice: String,
    val defaultBodyFinalNotice: String,
    val defaultSubjectClosureNotice: String,
    val defaultBodyClosureNotice: String
)

object InactiveChannelLocalization {

    private val bnStrings = InactiveChannelStrings(
        languageCode = "bn",
        languageDisplayName = "বাংলা",
        pageTitle = "নিষ্ক্রিয় চ্যানেল ব্যবস্থাপনা",
        pageSubtitle = "সার্ভার সুরক্ষা • সঠিক ব্যবহার • সুশৃঙ্খল প্ল্যাটফর্ম",
        totalChannelsLabel = "মোট চ্যানেল",
        inactiveChannelsLabel = "নিষ্ক্রিয় চ্যানেল",
        oneToTwoYearsLabel = "১-২ বছর নিষ্ক্রিয়",
        twoYearsCompletedLabel = "২ বছর পূর্ণ",
        warningBannerTitle = "দীর্ঘদিন নিষ্ক্রিয় থাকলে চ্যানেল বন্ধ করে দেওয়া হবে!",
        warningBannerBody = "আপনার চ্যানেলটি ২ বছর ধরে কোনো কার্যক্রম চালাচ্ছে না। নির্ধারিত সময়ের মধ্যে কার্যক্রম শুরু না করলে, আপনার চ্যানেল ও সকল ভিডিও স্থায়ীভাবে মুছে ফেলা হবে।",
        sendMessageAllListedBtn = "বার্তা পাঠান\n(সকল তালিকায়)",
        bucket6mTo1y = "৬ মাস – ১ বছর\n(সতর্কতা)",
        bucket1yTo18m = "১ বছর – ১৮ মাস\n(পর্যবেক্ষণ)",
        bucket18mTo2y = "১৮ মাস – ২ বছর\n(চূড়ান্ত সতর্কতা)",
        bucket2yPlus = "২ বছর পূর্ণ\n(পর্যালোচনার অপেক্ষায়)",
        filterAllInactive = "সকল নিষ্ক্রিয়",
        filterReactivated = "পুনরায় সক্রিয়",
        colIndex = "#",
        colChannelName = "চ্যানেলের নাম",
        colOwnerName = "মালিকের নাম",
        colLastActivity = "শেষ কার্যক্রম",
        colInactiveDuration = "নিষ্ক্রিয় সময়",
        colVideos = "ভিডিও",
        colStorage = "স্টোরেজ",
        colStatus = "অবস্থা",
        colActions = "করণীয়",
        statusActive = "সক্রিয়",
        statusReactivated = "পুনরায় সক্রিয়",
        statusWarning = "সতর্কতা",
        statusObservation = "পর্যবেক্ষণ",
        statusFinalWarning = "চূড়ান্ত সতর্কতা",
        statusPendingReview = "২ বছর পূর্ণ",
        statusSuspended = "বন্ধ (জনপ্রিয় ভিডিও সংরক্ষিত)",
        statusDeleted = "স্থায়ীভাবে মুছে ফেলা হয়েছে",
        sendMessageRowBtn = "বার্তা পাঠান",
        viewDetailsBtn = "বিস্তারিত দেখুন",
        messagePanelTitle = "বার্তা পাঠানোর প্যানেল",
        messageTypeLabel = "বার্তার ধরন:",
        messageTypeWarning = "সতর্কতা বার্তা",
        messageTypeFinalNotice = "চূড়ান্ত নোটিশ",
        messageTypeClosureNotice = "চ্যানেল বন্ধের ঘোষণা",
        messageSubjectLabel = "বার্তার শিরোনাম:",
        messageBodyLabel = "বার্তার বিষয়বস্তু:",
        channelAppNotificationToggle = "অ্যাপ নোটিফিকেশন",
        channelEmailToggle = "ইমেইল পাঠান",
        summaryPanelTitle = "বার্তা পাঠানোর সংক্ষিপ্ত তথ্য",
        totalRecipientsLabel = "মোট প্রাপক:",
        messageLanguageLabel = "বার্তার ভাষা:",
        sendTimeLabel = "পাঠানোর সময়:",
        sendTimeNowValue = "এখনই",
        sendMessageNowBtn = "বার্তা পাঠান এখনই",
        infoFooterNotice = "বার্তা পাঠানোর পর সকল চ্যানেল মালিকের কাছে নোটিফিকেশন ও ইমেইল পাঠানো হবে।",
        yearUnit = "বছর",
        monthUnit = "মাস",
        dayUnit = "দিন",
        personUnit = "জন",
        metricsAndServerHeader = "১০টি লাইভ পরিসংখ্যান ও সার্ভার ব্যবস্থাপনা",
        serverStatusTitle = "সার্ভার ও স্বয়ংক্রিয় পর্যবেক্ষণ অবস্থা",
        runScanNowBtn = "এখনই স্ক্যান চালান",
        retryPendingJobsBtn = "বাকি কাজ পুনরায় চালান",
        settingsThresholdsBtn = "সময়সীমা ও নীতিমালা",
        popularVideosProtectedLabel = "জনপ্রিয় ভিডিও সংরক্ষিত",
        reviewAndDeleteTitle = "পর্যালোচনা ও নিরাপদ চ্যানেল ব্যবস্থাপনা",
        reactivateChannelBtn = "পুনরায় সক্রিয় করুন",
        suspendKeepPopularBtn = "চ্যানেল বন্ধ (জনপ্রিয় ভিডিও রাখুন)",
        permanentDeleteBtn = "স্থায়ীভাবে ডিলিট (সুরক্ষিত)",
        defaultSubjectWarning = "আপনার চ্যানেলটি দীর্ঘদিন বন্ধ রয়েছে – জরুরি নোটিশ",
        defaultBodyWarning = "প্রিয় চ্যানেল মালিক,\nআপনার চ্যানেলটি ২ বছর ধরে কোনো কার্যক্রম চালাচ্ছে না।\nনির্ধারিত সময়ের মধ্যে পুনরায় কার্যক্রম শুরু না করলে, আপনার চ্যানেল ও সকল ভিডিও স্থায়ীভাবে মুছে ফেলা হবে।\nদয়া করে দ্রুত লগইন করে চ্যানেলটি সক্রিয় করুন।",
        defaultSubjectFinalNotice = "চূড়ান্ত সতর্কতা: নিষ্ক্রিয় চ্যানেল বন্ধের আগে সময়সীমা",
        defaultBodyFinalNotice = "প্রিয় চ্যানেল মালিক,\nআপনার চ্যানেলটি চূড়ান্ত নিষ্ক্রিয় পর্যালোচনায় প্রবেশ করেছে। গ্রেস পিরিয়ড শেষ হওয়ার আগে লগইন বা ভিডিও আপলোড করলে চ্যানেলটি স্বয়ংক্রিয়ভাবে পুনরায় সক্রিয় হবে। জনপ্রিয় ভিডিওসমূহ সংরক্ষণ করা থাকবে।",
        defaultSubjectClosureNotice = "চ্যানেল বন্ধের ঘোষণা — চূড়ান্ত পর্যালোচনা",
        defaultBodyClosureNotice = "প্রিয় চ্যানেল মালিক,\nদীর্ঘদিন নিষ্ক্রিয় থাকার কারণে চ্যানেল বন্ধের চূড়ান্ত প্রক্রিয়া শুরু হয়েছে। জনপ্রিয় ভিডিওগুলো সংরক্ষণ নীতিমালা অনুযায়ী সুরক্ষিত থাকবে। পুনরুদ্ধারের জন্য অবিলম্বে আপনার অ্যাকাউন্টে লগইন করুন।"
    )

    private val enStrings = InactiveChannelStrings(
        languageCode = "en",
        languageDisplayName = "English",
        pageTitle = "Inactive Channel Management",
        pageSubtitle = "Server Protection • Fair Usage • Clean Platform",
        totalChannelsLabel = "Total Channels",
        inactiveChannelsLabel = "Inactive Channels",
        oneToTwoYearsLabel = "1–2 Yrs Inactive",
        twoYearsCompletedLabel = "2 Years Completed",
        warningBannerTitle = "Long-term inactive channels will be closed!",
        warningBannerBody = "Your channel has been inactive for up to 2 years. Unless activity resumes within the grace window, your channel and non-popular videos will be permanently removed.",
        sendMessageAllListedBtn = "Send Message\n(All Listed)",
        bucket6mTo1y = "6 Mo – 1 Yr\n(Warning)",
        bucket1yTo18m = "1 Yr – 18 Mo\n(Observation)",
        bucket18mTo2y = "18 Mo – 2 Yr\n(Final Warning)",
        bucket2yPlus = "2 Years Done\n(Pending Review)",
        filterAllInactive = "All Inactive",
        filterReactivated = "Reactivated",
        colIndex = "#",
        colChannelName = "Channel Name",
        colOwnerName = "Owner Name",
        colLastActivity = "Last Activity",
        colInactiveDuration = "Inactive Time",
        colVideos = "Videos",
        colStorage = "Storage",
        colStatus = "Status",
        colActions = "Actions",
        statusActive = "Active",
        statusReactivated = "Reactivated",
        statusWarning = "Warning",
        statusObservation = "Observation",
        statusFinalWarning = "Final Warning",
        statusPendingReview = "2 Yrs Completed",
        statusSuspended = "Closed (Popular Kept)",
        statusDeleted = "Permanently Deleted",
        sendMessageRowBtn = "Send Message",
        viewDetailsBtn = "View Details",
        messagePanelTitle = "Message Dispatch Panel",
        messageTypeLabel = "Message Type:",
        messageTypeWarning = "Warning Message",
        messageTypeFinalNotice = "Final Notice",
        messageTypeClosureNotice = "Closure Notice",
        messageSubjectLabel = "Message Subject:",
        messageBodyLabel = "Message Body:",
        channelAppNotificationToggle = "App Notification",
        channelEmailToggle = "Email Dispatch",
        summaryPanelTitle = "Dispatch Summary",
        totalRecipientsLabel = "Total Recipients:",
        messageLanguageLabel = "Message Language:",
        sendTimeLabel = "Send Timing:",
        sendTimeNowValue = "Immediately",
        sendMessageNowBtn = "Send Message Now",
        infoFooterNotice = "After sending, both App Notification and Email dispatch are queued/recorded for every recipient owner.",
        yearUnit = "yr",
        monthUnit = "mo",
        dayUnit = "d",
        personUnit = "owners",
        metricsAndServerHeader = "10 Live Owner Metrics & Server Control",
        serverStatusTitle = "Server & Automated Monitoring Status",
        runScanNowBtn = "Run Scan Now",
        retryPendingJobsBtn = "Retry Pending Jobs",
        settingsThresholdsBtn = "Thresholds & Policy",
        popularVideosProtectedLabel = "Popular Videos Protected",
        reviewAndDeleteTitle = "Review & Safe Deletion Flow",
        reactivateChannelBtn = "Reactivate Channel",
        suspendKeepPopularBtn = "Close Channel (Keep Popular)",
        permanentDeleteBtn = "Permanent Delete (Safe)",
        defaultSubjectWarning = "Your channel has been inactive for a long time – Urgent Notice",
        defaultBodyWarning = "Dear Channel Owner,\nYour channel has shown no activity for an extended period.\nIf activity is not resumed within the notice period, your channel and non-popular videos will be scheduled for closure.\nPlease log in soon to keep your channel active.",
        defaultSubjectFinalNotice = "Final Warning: Grace Window Before Channel Closure",
        defaultBodyFinalNotice = "Dear Channel Owner,\nYour channel is now in final inactivity review. Logging in or uploading content before the grace period expires will automatically reactivate your channel. Popular videos remain protected.",
        defaultSubjectClosureNotice = "Channel Closure Announcement — Final Review",
        defaultBodyClosureNotice = "Dear Channel Owner,\nDue to prolonged inactivity, your channel has entered final closure processing. Eligible popular videos remain protected under platform preservation policy."
    )

    private val customRegistry = mutableMapOf<String, InactiveChannelStrings>(
        "bn" to bnStrings,
        "en" to enStrings
    )

    fun registerLocale(languageCode: String, bundle: InactiveChannelStrings) {
        customRegistry[languageCode.lowercase(Locale.ROOT)] = bundle
    }

    fun get(languageCode: String): InactiveChannelStrings {
        val code = languageCode.lowercase(Locale.ROOT)
        return customRegistry[code] ?: if (code.startsWith("bn")) bnStrings else enStrings
    }

    fun get(isBn: Boolean): InactiveChannelStrings = if (isBn) bnStrings else enStrings

    fun availableLanguages(): List<Pair<String, String>> =
        customRegistry.values.map { it.languageCode to it.languageDisplayName }

    fun tierDisplayLabel(tierCode: String, strings: InactiveChannelStrings): String = when (tierCode) {
        "TIER_1_WARNING" -> strings.statusWarning
        "TIER_2_OBSERVATION" -> strings.statusObservation
        "TIER_3_FINAL_WARNING" -> strings.statusFinalWarning
        "TIER_4_REVIEW" -> strings.statusPendingReview
        "SUSPENDED_KEEP_POPULAR" -> strings.statusSuspended
        "DELETED" -> strings.statusDeleted
        "REACTIVATED" -> strings.statusReactivated
        else -> strings.statusActive
    }

    fun defaultMessageTemplate(messageType: String, strings: InactiveChannelStrings): Pair<String, String> =
        when (messageType) {
            "FINAL_NOTICE" -> strings.defaultSubjectFinalNotice to strings.defaultBodyFinalNotice
            "CLOSURE_NOTICE" -> strings.defaultSubjectClosureNotice to strings.defaultBodyClosureNotice
            else -> strings.defaultSubjectWarning to strings.defaultBodyWarning
        }
}
