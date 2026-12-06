package com.example.inbox

import com.example.data.local.ChannelEntity
import com.example.data.local.StudioInboxMessageEntity
import com.example.inactive.InactivityDuration
import com.example.inactive.InactivityTierCode
import com.example.localization.InactiveChannelLocalization
import com.example.model.MonetizationStatus
import java.util.UUID

data class StudioProblemSolvingTemplate(
    val titleBn: String,
    val titleEn: String,
    val summaryBn: String,
    val summaryEn: String,
    val bodyBn: String,
    val bodyEn: String,
    val problemNameBn: String,
    val problemNameEn: String,
    val problemDetailsBn: String,
    val problemDetailsEn: String,
    val probableCauseBn: String,
    val probableCauseEn: String,
    val solutionStepsBn: String,
    val solutionStepsEn: String,
    val resolutionDeadlineBn: String,
    val resolutionDeadlineEn: String,
    val consequenceIfUnresolvedBn: String,
    val consequenceIfUnresolvedEn: String,
    val fixActionTarget: StudioInboxFixTarget
)

object StudioInboxEngine {

    fun computeCounts(messages: List<StudioInboxMessageEntity>): StudioInboxFilterCounts {
        val active = messages.filter { !it.isArchived }
        return StudioInboxFilterCounts(
            all = active.size,
            warning = active.count { it.categoryBucket == StudioInboxCategoryBucket.WARNING.code },
            info = active.count { it.categoryBucket == StudioInboxCategoryBucket.INFO.code },
            important = active.count { it.categoryBucket == StudioInboxCategoryBucket.IMPORTANT.code || it.isImportant },
            unread = active.count { !it.isRead },
            archived = messages.count { it.isArchived }
        )
    }

    fun computeTelemetry(messages: List<StudioInboxMessageEntity>): StudioInboxTelemetrySummary {
        return StudioInboxTelemetrySummary(
            totalSent = messages.size,
            delivered = messages.count { it.deliveryStatus == "DELIVERED" },
            read = messages.count { it.isRead },
            unread = messages.count { !it.isRead },
            failedOrPending = messages.count {
                it.deliveryStatus == "FAILED" || it.deliveryStatus == "PENDING_RETRY" || it.syncStatus != "SYNCED"
            }
        )
    }

    fun filterMessages(
        messages: List<StudioInboxMessageEntity>,
        bucket: StudioInboxCategoryBucket,
        messageTypeFilter: StudioInboxMessageType?,
        searchQuery: String,
        unreadOnly: Boolean,
        showArchived: Boolean,
        dateRange: StudioInboxDateRangeFilter,
        nowMs: Long = System.currentTimeMillis()
    ): List<StudioInboxMessageEntity> {
        val q = searchQuery.trim().lowercase()
        val windowMs = dateRange.windowMs
        return messages.filter { msg ->
            val archiveMatch = if (showArchived) msg.isArchived else !msg.isArchived
            val bucketMatch = when (bucket) {
                StudioInboxCategoryBucket.ALL -> true
                StudioInboxCategoryBucket.WARNING -> msg.categoryBucket == StudioInboxCategoryBucket.WARNING.code
                StudioInboxCategoryBucket.INFO -> msg.categoryBucket == StudioInboxCategoryBucket.INFO.code
                StudioInboxCategoryBucket.IMPORTANT -> msg.categoryBucket == StudioInboxCategoryBucket.IMPORTANT.code || msg.isImportant
            }
            val typeMatch = messageTypeFilter == null || msg.messageType == messageTypeFilter.code
            val unreadMatch = !unreadOnly || !msg.isRead
            val dateMatch = windowMs == null || (nowMs - msg.createdAtMs) <= windowMs
            val searchMatch = q.isEmpty() || listOf(
                msg.titleBn,
                msg.titleEn,
                msg.summaryBn,
                msg.summaryEn,
                msg.bodyBn,
                msg.bodyEn,
                msg.senderNameBn,
                msg.senderNameEn,
                msg.problemNameBn,
                msg.problemNameEn
            ).any { it.lowercase().contains(q) }
            archiveMatch && bucketMatch && typeMatch && unreadMatch && dateMatch && searchMatch
        }.sortedByDescending { it.createdAtMs }
    }

    fun resolveChannelsForAudience(
        audience: StudioInboxTargetAudience,
        singleChannelId: String?,
        allChannels: List<ChannelEntity>
    ): List<ChannelEntity> {
        return when (audience) {
            StudioInboxTargetAudience.SINGLE_OWNER ->
                allChannels.filter { it.id == singleChannelId }
            StudioInboxTargetAudience.ALL_CHANNEL_OWNERS ->
                allChannels.filter { it.permanentlyDeletedAtMs == 0L }
            StudioInboxTargetAudience.INACTIVE_CHANNELS_ONLY ->
                allChannels.filter {
                    it.permanentlyDeletedAtMs == 0L &&
                        (InactivityTierCode.severityRank(it.inactivityTier) >= 1 || it.isChannelInactiveSuspended)
                }
            StudioInboxTargetAudience.MONETIZED_CHANNELS ->
                allChannels.filter {
                    it.permanentlyDeletedAtMs == 0L && it.monetizationStatus == MonetizationStatus.APPROVED
                }
            StudioInboxTargetAudience.UNVERIFIED_CHANNELS ->
                allChannels.filter {
                    it.permanentlyDeletedAtMs == 0L && it.verificationStatus != com.example.model.ChannelVerificationStatus.VERIFIED
                }
        }
    }

    fun templateForType(type: StudioInboxMessageType): StudioProblemSolvingTemplate {
        return when (type) {
            StudioInboxMessageType.INACTIVITY_WARNING -> StudioProblemSolvingTemplate(
                titleBn = "চ্যানেলে নিষ্ক্রিয়তা সতর্কতা",
                titleEn = "Channel Inactivity Warning",
                summaryBn = "দীর্ঘদিন কোনো কার্যক্রম না থাকায় সতর্কবার্তা",
                summaryEn = "Warning issued due to extended inactivity",
                bodyBn = "প্রিয় চ্যানেল মালিক,\nআপনার চ্যানেলটি দীর্ঘ সময় ধরে কোনো কার্যক্রম চালাচ্ছে না। তাই এটি এখন সতর্কতার তালিকায় রয়েছে।",
                bodyEn = "Dear Channel Owner,\nYour channel has shown no creator activity for an extended period and is now on the inactivity warning list.",
                problemNameBn = "চ্যানেল নিষ্ক্রিয়তা সতর্কতা",
                problemNameEn = "Channel Inactivity Alert",
                problemDetailsBn = "আপনার চ্যানেলে দীর্ঘদিন নতুন ভিডিও আপলোড, লগইন বা কমিউনিটি কার্যক্রম রেকর্ড হয়নি।",
                problemDetailsEn = "No video uploads, logins, or community interactions were recorded on your channel for an extended window.",
                probableCauseBn = "দীর্ঘদিন Studio-তে লগইন না করা বা নতুন কনটেন্ট প্রকাশ না করা।",
                probableCauseEn = "Extended absence from YOU DVD Studio or no recent uploads.",
                solutionStepsBn = "নতুন ভিডিও আপলোড করুন\nচ্যানেল সেটিংস আপডেট করুন\nকমেন্টের উত্তর দিন\nনিয়মিত অ্যাক্টিভ থাকুন",
                solutionStepsEn = "Upload a new video or Short\nReview and update Channel Settings\nReply to viewer comments\nStay regularly active in Studio",
                resolutionDeadlineBn = "আগামী ৩০ দিনের মধ্যে",
                resolutionDeadlineEn = "Within the next 30 days",
                consequenceIfUnresolvedBn = "যদি আগামী ৩০ দিনের মধ্যে আপনার চ্যানেলে কোন কার্যক্রম (ভিডিও আপলোড, সাড়া বা অন্য কোনো অ্যাক্টিভিটি) না দেখা যায়, তাহলে আপনার চ্যানেলটি সাময়িকভাবে বন্ধ করা হতে পারে।",
                consequenceIfUnresolvedEn = "If no activity (video upload, comment reply, or login) occurs within the next 30 days, your channel may be temporarily suspended.",
                fixActionTarget = StudioInboxFixTarget.CHANNEL_REACTIVATE
            )

            StudioInboxMessageType.COPYRIGHT_POLICY_WARNING -> StudioProblemSolvingTemplate(
                titleBn = "কপিরাইট ও নীতিমালা সতর্কতা",
                titleEn = "Copyright & Policy Warning",
                summaryBn = "ভিডিও কপিরাইট ও কমিউনিটি নীতিমালা পর্যালোচনা",
                summaryEn = "Review video copyright and community compliance",
                bodyBn = "প্রিয় চ্যানেল মালিক,\nআপনার প্রকাশিত একটি ভিডিওতে কপিরাইট বা প্ল্যাটফর্ম নীতিমালা সংক্রান্ত পর্যবেক্ষণ পাওয়া গেছে।",
                bodyEn = "Dear Channel Owner,\nA copyright or platform policy observation was flagged on one of your channel videos.",
                problemNameBn = "কপিরাইট বা নীতিমালা লঙ্ঘন ঝুঁকি",
                problemNameEn = "Copyright or Policy Compliance Risk",
                problemDetailsBn = "তৃতীয় পক্ষের অডিও/ভিডিও ক্লিপ ব্যবহার বা অনুমোদনবিহীন কনটেন্ট শনাক্ত হয়েছে।",
                problemDetailsEn = "Third-party audio/video material or unverified content usage was flagged.",
                probableCauseBn = "মালিকানাধীন নয় এমন মিউজিক, ক্লিপ বা ট্রেডমার্কযুক্ত উপাদান ব্যবহার।",
                probableCauseEn = "Use of copyrighted music, video clips, or trademarked media without license.",
                solutionStepsBn = "সংশ্লিষ্ট ভিডিওর বিবরণ ও মেটাডেটা যাচাই করুন\nকপিরাইটযুক্ত অংশ ট্রিম বা মিউট করুন\nনিজস্ব মৌলিক কনটেন্ট প্রকাশ করুন",
                solutionStepsEn = "Inspect the flagged video metadata & claim details\nTrim or mute copyrighted audio/video segments\nEnsure future uploads use original or licensed media",
                resolutionDeadlineBn = "৭ দিনের মধ্যে সংশোধন করুন",
                resolutionDeadlineEn = "Resolve within 7 days",
                consequenceIfUnresolvedBn = "সমাধান না করলে ভিডিওটির মনিটাইজেশন বন্ধ বা চ্যানেলে স্ট্রাইক আসতে পারে।",
                consequenceIfUnresolvedEn = "Unresolved claims may disable monetization on the video or result in a channel strike.",
                fixActionTarget = StudioInboxFixTarget.COPYRIGHT_VIDEO
            )

            StudioInboxMessageType.VIDEO_UPLOAD_GUIDE -> StudioProblemSolvingTemplate(
                titleBn = "ভিডিও আপলোডের সমস্যা ও গাইডলাইন",
                titleEn = "Video Upload Issue & Guidelines",
                summaryBn = "ভিডিও ফরম্যাট, রেজোলিউশন ও থাম্বনেইল নির্দেশনা",
                summaryEn = "Format, resolution, and thumbnail guidance",
                bodyBn = "প্রিয় চ্যানেল মালিক,\nআপনার সাম্প্রতিক ভিডিও আপলোডে রেজোলিউশন বা মেটাডেটা মানসম্মত করার পরামর্শ দেওয়া হচ্ছে।",
                bodyEn = "Dear Channel Owner,\nWe recommend optimizing format, resolution, and metadata for your recent video upload.",
                problemNameBn = "ভিডিও আপলোড অপ্টিমাইজেশন প্রয়োজন",
                problemNameEn = "Video Upload Optimization Required",
                problemDetailsBn = "ভিডিও ফাইল সাইজ, কোডেক (MP4/H.264) অথবা থাম্বনেইল অনুপস্থিত থাকায় ভিউ ও সার্চ র‍্যাংকিং কম হতে পারে।",
                problemDetailsEn = "Missing thumbnail or non-standard bitrate/aspect ratio may reduce search visibility.",
                probableCauseBn = "অসম্পূর্ণ টাইটেল/ট্যাগ বা স্ট্যান্ডার্ড ফরম্যাট ব্যবহার না করা।",
                probableCauseEn = "Missing tags, custom thumbnail, or standard MP4 H.264 encoding.",
                solutionStepsBn = "MP4/1080p ফরম্যাটে ভিডিও এক্সপোর্ট করুন\nস্পষ্ট বাংলা/ইংরেজি শিরোনাম ও ক্যাটাগরি দিন\nআকর্ষণীয় কাস্টম থাম্বনেইল যুক্ত করুন",
                solutionStepsEn = "Export video in MP4 (720p/1080p)\nAdd clear title, description & category\nAttach a sharp custom thumbnail before publishing",
                resolutionDeadlineBn = "পরবর্তী আপলোডের আগে",
                resolutionDeadlineEn = "Before your next upload",
                consequenceIfUnresolvedBn = "সঠিক মেটাডেটা ছাড়া ভিডিও হোম ফিড ও সার্চ রেজাল্টে কম পৌঁছাবে।",
                consequenceIfUnresolvedEn = "Videos without complete metadata receive lower discovery reach.",
                fixActionTarget = StudioInboxFixTarget.VIDEO_UPLOAD
            )

            StudioInboxMessageType.CHANNEL_ISSUE -> StudioProblemSolvingTemplate(
                titleBn = "চ্যানেলের সমস্যা ও সমাধান",
                titleEn = "Channel Health Issue & Fix",
                summaryBn = "চ্যানেল ভেরিফিকেশন ও প্রোফাইল সম্পূর্ণকরণ",
                summaryEn = "Channel verification and profile completion required",
                bodyBn = "প্রিয় চ্যানেল মালিক,\nআপনার চ্যানেলের প্রোফাইল ও নিরাপত্তা তথ্য যাচাই সম্পন্ন করা জরুরি।",
                bodyEn = "Dear Channel Owner,\nPlease complete your channel verification and security contact profile.",
                problemNameBn = "চ্যানেল ভেরিফিকেশন অসম্পূর্ণ",
                problemNameEn = "Channel Verification Incomplete",
                problemDetailsBn = "প্রোফাইল বিবরণ, যোগাযোগ ইমেইল বা NID ভেরিফিকেশন তথ্য অসম্পূর্ণ রয়েছে।",
                problemDetailsEn = "Required channel contact details or identity verification documents are incomplete.",
                probableCauseBn = "চ্যানেল খোলার সময় ভেরিফিকেশন ধাপ অসম্পূর্ণ থাকা।",
                probableCauseEn = "Verification form was skipped or left incomplete during setup.",
                solutionStepsBn = "চ্যানেল সেটিংস পেজে প্রবেশ করুন\nসঠিক ইমেইল, ফোন ও ঠিকানা আপডেট করুন\nভেরিফিকেশন তথ্য জমা দিন",
                solutionStepsEn = "Open Channel Settings\nVerify contact email, phone, and country\nSubmit required verification documents",
                resolutionDeadlineBn = "১৪ দিনের মধ্যে",
                resolutionDeadlineEn = "Within 14 days",
                consequenceIfUnresolvedBn = "অসম্পূর্ণ প্রোফাইলের কারণে মনিটাইজেশন ও ভেরিফায়েড ব্যাজ আবেদন আটকে থাকতে পারে।",
                consequenceIfUnresolvedEn = "Incomplete profiles may pause monetization review and verified badge eligibility.",
                fixActionTarget = StudioInboxFixTarget.CHANNEL_SETTINGS
            )

            StudioInboxMessageType.CHANNEL_SETTINGS_GUIDE -> StudioProblemSolvingTemplate(
                titleBn = "চ্যানেল সেটিংস সংশোধনের নির্দেশনা",
                titleEn = "Channel Settings Guidance",
                summaryBn = "অডিয়েন্স, কমেন্ট ও কারেন্সি সেটিংস হালনাগাদ",
                summaryEn = "Update audience, comments, and currency preferences",
                bodyBn = "প্রিয় চ্যানেল মালিক,\nচ্যানেলের সঠিক পারফরম্যান্স ও ব্র্যান্ড সেফটির জন্য আপনার Studio Channel Settings পর্যালোচনা করুন।",
                bodyEn = "Dear Channel Owner,\nReview your Studio Channel Settings to optimize audience safety and currency reporting.",
                problemNameBn = "সেটিংস হালনাগাদ নির্দেশনা",
                problemNameEn = "Recommended Settings Review",
                problemDetailsBn = "ডিফল্ট অডিয়েন্স পলিসি, কমেন্ট মডারেটর এবং ব্র্যান্ড পার্টনার ইমেইল আপডেট করা প্রয়োজন।",
                problemDetailsEn = "Default audience setting, comment moderation, and partner contact email can be improved.",
                probableCauseBn = "ডিফল্ট সেটিংস এখনো কাস্টমাইজ করা হয়নি।",
                probableCauseEn = "Default studio preferences have not been customized yet.",
                solutionStepsBn = "চ্যানেল সেটিংস খুলুন\nAudience ও Comment Policy নির্ধারণ করুন\nব্র্যান্ড পার্টনার ইমেইল ও মুদ্রা (BDT/USD) সংরক্ষণ করুন",
                solutionStepsEn = "Open Channel Settings\nConfirm Audience & Comment Policy\nSave Brand Partner contact email & Studio currency",
                resolutionDeadlineBn = "সুবিধামতো সময়ের মধ্যে",
                resolutionDeadlineEn = "At your convenience",
                consequenceIfUnresolvedBn = "সঠিক সেটিংস না থাকলে বিজ্ঞাপন ও ব্র্যান্ড পার্টনারশিপ সুযোগ কম হতে পারে।",
                consequenceIfUnresolvedEn = "Suboptimal settings may limit brand inquiry and audience targeting accuracy.",
                fixActionTarget = StudioInboxFixTarget.CHANNEL_SETTINGS
            )

            StudioInboxMessageType.PAYMENT_INFO -> StudioProblemSolvingTemplate(
                titleBn = "পেমেন্ট ও লেনদেন সংক্রান্ত তথ্য",
                titleEn = "Payment & Payout Information",
                summaryBn = "পেমেন্ট অ্যাকাউন্ট যাচাই ও মাসিক পেআউট তথ্য",
                summaryEn = "Payout account verification and monthly schedule",
                bodyBn = "প্রিয় চ্যানেল মালিক,\nআপনার চ্যানেলের আয় ও পেমেন্ট অ্যাকাউন্ট সংক্রান্ত গুরুত্বপূর্ণ তথ্য এখানে দেওয়া হলো।",
                bodyEn = "Dear Channel Owner,\nHere is an important update regarding your creator earnings and payout account setup.",
                problemNameBn = "পেমেন্ট অ্যাকাউন্ট তথ্য যাচাই",
                problemNameEn = "Payout Account Verification Check",
                problemDetailsBn = "মাসিক স্বয়ংক্রিয় পেমেন্ট পাওয়ার জন্য যাচাইকৃত bKash/Nagad/Bank অথবা আন্তর্জাতিক গেটওয়ে যুক্ত থাকতে হবে।",
                problemDetailsEn = "A verified bKash/Nagad/Bank or approved payout account is required for monthly payouts.",
                probableCauseBn = "পেমেন্ট অ্যাকাউন্ট যুক্ত না থাকা অথবা পরিবর্তন অনুরোধ পেন্ডিং থাকা।",
                probableCauseEn = "Missing payout method or pending verification review.",
                solutionStepsBn = "TUBOX Creator Payment সেটিংস খুলুন\nসঠিক অ্যাকাউন্ট নম্বর ও রাউটিং তথ্য যাচাই করুন\nস্ট্যাটাস Verified হয়েছে কিনা দেখুন",
                solutionStepsEn = "Open TUBOX Creator Payment settings\nVerify your account number and holder details\nConfirm verification status is Approved",
                resolutionDeadlineBn = "মাসিক পেমেন্ট তারিখের আগে",
                resolutionDeadlineEn = "Before the monthly payout date",
                consequenceIfUnresolvedBn = "যাচাইকৃত পেমেন্ট অ্যাকাউন্ট না থাকলে মাসিক পেআউট পরবর্তী চক্রে স্থগিত থাকবে।",
                consequenceIfUnresolvedEn = "Unverified payout accounts are held until the next monthly settlement cycle.",
                fixActionTarget = StudioInboxFixTarget.PAYMENT_DETAILS
            )

            StudioInboxMessageType.FEATURE_UPDATE -> StudioProblemSolvingTemplate(
                titleBn = "নতুন আপডেট: উন্নত ফিচার",
                titleEn = "New Update: Enhanced Studio Features",
                summaryBn = "YOU DVD Studio-তে নতুন টুলস ও পারফরম্যান্স উন্নতি",
                summaryEn = "New creator tools and analytics upgrades in YOU DVD Studio",
                bodyBn = "প্রিয় চ্যানেল মালিক,\nYOU DVD Studio-তে নতুন স্মার্ট অ্যানালিটিক্স, রিল এডিটর এবং দ্রুত আপলোড টুলস যুক্ত করা হয়েছে।",
                bodyEn = "Dear Channel Owner,\nNew smart analytics, faster video publishing, and upgraded studio controls are now live.",
                problemNameBn = "নতুন স্টুডিও ফিচার সক্রিয়করণ",
                problemNameEn = "Explore New Creator Studio Features",
                problemDetailsBn = "আপনি এখন আরও দ্রুত থাম্বনেইল, ক্যাপশন এবং র‍্যাংকিং রিপোর্ট ব্যবহার করতে পারবেন।",
                problemDetailsEn = "You can now leverage enhanced ranking metrics, captions, and quick publishing tools.",
                probableCauseBn = "প্ল্যাটফর্মের সাম্প্রতিক ভার্সন আপগ্রেড।",
                probableCauseEn = "Latest YOU DVD platform feature rollout.",
                solutionStepsBn = "Studio Dashboard ও Upload পেজ ভিজিট করুন\nনতুন থাম্বনেইল ও ট্যাগ টুলস ব্যবহার করুন\nআপনার পরবর্তী ভিডিও প্রকাশ করুন",
                solutionStepsEn = "Visit Studio Dashboard & Upload page\nTry the upgraded metadata & thumbnail controls\nPublish your next engaging video",
                resolutionDeadlineBn = "ঐচ্ছিক — আজই ব্যবহার শুরু করুন",
                resolutionDeadlineEn = "Optional — Available immediately",
                consequenceIfUnresolvedBn = "নতুন ফিচার ব্যবহার না করলে অতিরিক্ত অ্যানালিটিক্স সুবিধা মিস হতে পারে।",
                consequenceIfUnresolvedEn = "Explore these tools anytime to maximize audience retention.",
                fixActionTarget = StudioInboxFixTarget.VIDEO_UPLOAD
            )

            StudioInboxMessageType.IMPORTANT_ANNOUNCEMENT -> StudioProblemSolvingTemplate(
                titleBn = "বিশেষ সুবিধা: প্রিমিয়াম বোনাস ও গুরুত্বপূর্ণ ঘোষণা",
                titleEn = "Special Benefit: Premium Bonus & Important Notice",
                summaryBn = "ক্রিয়েটর বোনাস প্রোগ্রাম ও বিশেষ নিরাপত্তা নির্দেশনা",
                summaryEn = "Creator reward bonus and important platform announcement",
                bodyBn = "প্রিয় চ্যানেল মালিক,\nYOU DVD কর্তৃপক্ষের পক্ষ থেকে আপনার চ্যানেলের জন্য একটি বিশেষ ঘোষণা ও বোনাস সুযোগ নির্ধারণ করা হয়েছে।",
                bodyEn = "Dear Channel Owner,\nYOU DVD Authority has published an important announcement and bonus opportunity for your channel.",
                problemNameBn = "গুরুত্বপূর্ণ চ্যানেল ঘোষণা ও নিরাপত্তা যাচাই",
                problemNameEn = "Important Channel Announcement & Security Check",
                problemDetailsBn = "নিয়মিত মানসম্মত কনটেন্ট প্রকাশ ও টু-স্টেপ নিরাপত্তা নিশ্চিত করলে আপনার চ্যানেল অগ্রাধিকার পাবে।",
                problemDetailsEn = "Consistent quality publishing and verified contact details qualify your channel for priority creator benefits.",
                probableCauseBn = "YOU DVD ক্রিয়েটর প্রোগ্রামের নতুন মাইলফলক ও নীতিমালা।",
                probableCauseEn = "New YOU DVD Creator Program milestone and policy announcement.",
                solutionStepsBn = "ঘোষণার নির্দেশনা মনোযোগ দিয়ে পড়ুন\nচ্যানেল সেটিংস ও যোগাযোগ তথ্য যাচাই রাখুন\nপ্রয়োজনে সহায়তা পোর্টালে যোগাযোগ করুন",
                solutionStepsEn = "Read all announcement terms carefully\nKeep channel verification & contact info up to date\nContact Help Portal if you have questions",
                resolutionDeadlineBn = "৩০ দিনের মধ্যে",
                resolutionDeadlineEn = "Within 30 days",
                consequenceIfUnresolvedBn = "নির্ধারিত শর্ত পূরণ না করলে বিশেষ বোনাস অফার মেয়াদোত্তীর্ণ হতে পারে।",
                consequenceIfUnresolvedEn = "Promotional creator benefits may expire if eligibility steps are not completed.",
                fixActionTarget = StudioInboxFixTarget.HELP_CENTER
            )

            StudioInboxMessageType.GENERAL_INFO -> StudioProblemSolvingTemplate(
                titleBn = "নতুন নীতিমালা ও সাধারণ তথ্য আপডেট",
                titleEn = "Policy & General Information Update",
                summaryBn = "প্ল্যাটফর্ম ব্যবহারের সাধারণ নির্দেশিকা",
                summaryEn = "General platform policy and studio guidelines",
                bodyBn = "প্রিয় চ্যানেল মালিক,\nYOU DVD প্ল্যাটফর্মের স্বচ্ছতা ও মান বজায় রাখতে আমাদের হালনাগাদ নীতিমালা জেনে নিন।",
                bodyEn = "Dear Channel Owner,\nPlease review our updated community and creator studio guidelines for YOU DVD.",
                problemNameBn = "নীতিমালা ও স্টুডিও নির্দেশিকা পর্যালোচনা",
                problemNameEn = "Review Updated Studio Guidelines",
                problemDetailsBn = "কনটেন্ট মান, কমেন্ট নিরাপত্তা এবং বিজ্ঞাপন নির্দেশিকার কিছু অংশ আপডেট হয়েছে।",
                problemDetailsEn = "Sections covering content quality, comment safety, and ad standards have been updated.",
                probableCauseBn = "প্ল্যাটফর্মের নিয়মিত নীতিমালা হালনাগাদ।",
                probableCauseEn = "Routine platform policy update.",
                solutionStepsBn = "সম্পূর্ণ নির্দেশনা পড়ুন\nচ্যানেলের ভিডিও ও কমেন্ট সেটিংস মিলিয়ে দেখুন\nপ্রশ্ন থাকলে সহায়তা পোর্টাল ব্যবহার করুন",
                solutionStepsEn = "Read the complete notice\nVerify your video and comment policy settings\nUse the Help Portal for any clarifications",
                resolutionDeadlineBn = "চলমান নির্দেশিকা",
                resolutionDeadlineEn = "Ongoing policy",
                consequenceIfUnresolvedBn = "নীতিমালা অনুসরণ না করলে কনটেন্টের রিচ সীমিত হতে পারে।",
                consequenceIfUnresolvedEn = "Non-compliance with guidelines may limit content reach.",
                fixActionTarget = StudioInboxFixTarget.HELP_CENTER
            )
        }
    }

    fun buildAutomatedInactivityInboxMessage(
        channel: ChannelEntity,
        ownerEmail: String,
        tierCode: String,
        duration: InactivityDuration,
        graceDays: Int,
        nowMs: Long,
        retentionDays: Int
    ): StudioInboxMessageEntity {
        val exactBn = duration.formatLocalized(InactiveChannelLocalization.get(true))
        val exactEn = duration.formatLocalized(InactiveChannelLocalization.get(false))
        val isFinalOrClosure = tierCode == InactivityTierCode.TIER_3_FINAL_WARNING || tierCode == InactivityTierCode.TIER_4_REVIEW
        val bucket = if (tierCode == InactivityTierCode.TIER_4_REVIEW) {
            StudioInboxCategoryBucket.IMPORTANT.code
        } else {
            StudioInboxCategoryBucket.WARNING.code
        }
        val titleBn = when (tierCode) {
            InactivityTierCode.TIER_4_REVIEW -> "জরুরি নোটিশ: চ্যানেল ২ বছর পূর্ণ — পুনরায় সক্রিয় করুন"
            InactivityTierCode.TIER_3_FINAL_WARNING -> "চূড়ান্ত সতর্কতা: দীর্ঘদিন নিষ্ক্রিয় চ্যানেল ($exactBn)"
            InactivityTierCode.TIER_2_OBSERVATION -> "চ্যানেল নিষ্ক্রিয়তা পর্যবেক্ষণ ($exactBn)"
            else -> "চ্যানেলে নিষ্ক্রিয়তা সতর্কতা"
        }
        val titleEn = when (tierCode) {
            InactivityTierCode.TIER_4_REVIEW -> "Urgent Notice: 2 Years Inactive — Reactivate Channel"
            InactivityTierCode.TIER_3_FINAL_WARNING -> "Final Warning: Channel Inactive ($exactEn)"
            InactivityTierCode.TIER_2_OBSERVATION -> "Inactivity Observation Notice ($exactEn)"
            else -> "Channel Inactivity Warning"
        }
        val bodyBn = "প্রিয় চ্যানেল মালিক,\nআপনার '${channel.name}' চ্যানেলটি $exactBn ধরে কোনো কার্যক্রম চালাচ্ছে না। তাই এটি এখন নিষ্ক্রিয় সতর্কতার তালিকায় রয়েছে।"
        val bodyEn = "Dear Channel Owner,\nYour channel '${channel.name}' has been inactive for $exactEn and is currently flagged under inactivity monitoring."
        val consequenceBn = when (tierCode) {
            InactivityTierCode.TIER_4_REVIEW ->
                "নির্ধারিত $graceDays দিনের গ্রেস পিরিয়ডের মধ্যে কার্যক্রম শুরু না করলে, আপনার চ্যানেল ও অ-জনপ্রিয় ভিডিও স্থায়ীভাবে মুছে ফেলা হতে পারে।"
            else ->
                "যদি আগামী $graceDays দিনের মধ্যে আপনার চ্যানেলে কোনো কার্যক্রম (ভিডিও আপলোড, সাড়া বা লগইন) না দেখা যায়, তাহলে আপনার চ্যানেলটি সাময়িকভাবে বন্ধ করা হতে পারে।"
        }
        val consequenceEn = when (tierCode) {
            InactivityTierCode.TIER_4_REVIEW ->
                "If no activity resumes within the $graceDays-day grace window, your channel and non-popular videos may be permanently closed."
            else ->
                "If no activity (video upload, comment reply, or login) occurs within the next $graceDays days, your channel may be temporarily suspended."
        }

        val idempKey = "auto_inactive_${channel.id}_${tierCode}"
        val expiresAt = if (retentionDays > 0) nowMs + retentionDays.toLong() * 86_400_000L else 0L

        return StudioInboxMessageEntity(
            id = "sinbox_${UUID.randomUUID().toString().take(10)}",
            idempotencyKey = idempKey,
            recipientOwnerUserId = channel.ownerUserId,
            recipientChannelId = channel.id,
            recipientChannelName = channel.name,
            recipientEmail = ownerEmail,
            senderUserId = "owner_tubox_root",
            senderNameBn = "YOU DVD কর্তৃপক্ষ",
            senderNameEn = "YOU DVD Authority",
            senderVerified = true,
            categoryBucket = bucket,
            messageType = StudioInboxMessageType.INACTIVITY_WARNING.code,
            titleBn = titleBn,
            titleEn = titleEn,
            summaryBn = "নিষ্ক্রিয় সময়: $exactBn • দ্রুত ব্যবস্থা নিন",
            summaryEn = "Inactive: $exactEn • Action required",
            bodyBn = bodyBn,
            bodyEn = bodyEn,
            problemNameBn = "চ্যানেল নিষ্ক্রিয়তা ($exactBn)",
            problemNameEn = "Channel Inactivity ($exactEn)",
            problemDetailsBn = "আপনার '${channel.name}' চ্যানেলটি সর্বশেষ কার্যক্রম থেকে $exactBn ধরে নিষ্ক্রিয় অবস্থায় রয়েছে।",
            problemDetailsEn = "Your channel '${channel.name}' has had no owner activity for $exactEn.",
            probableCauseBn = "দীর্ঘদিন Studio লগইন, ভিডিও আপলোড বা কমেন্ট উত্তর না দেওয়া।",
            probableCauseEn = "No creator login, upload, or comment activity over an extended period.",
            solutionStepsBn = "নতুন ভিডিও আপলোড করুন\nচ্যানেল সেটিংস আপডেট করুন\nকমেন্টের উত্তর দিন\nনিয়মিত অ্যাক্টিভ থাকুন",
            solutionStepsEn = "Upload a new video or Short\nUpdate Channel Settings\nReply to viewer comments\nStay active in YOU DVD Studio",
            resolutionDeadlineBn = "আগামী $graceDays দিনের মধ্যে",
            resolutionDeadlineEn = "Within the next $graceDays days",
            consequenceIfUnresolvedBn = consequenceBn,
            consequenceIfUnresolvedEn = consequenceEn,
            fixActionTarget = StudioInboxFixTarget.CHANNEL_REACTIVATE.code,
            fixTargetEntityId = channel.id,
            isRead = false,
            isImportant = isFinalOrClosure,
            isArchived = false,
            isLockedFromDeletion = true,
            isAutomated = true,
            deliveryStatus = "DELIVERED",
            syncStatus = "SYNCED",
            retentionDays = retentionDays,
            expiresAtMs = expiresAt,
            createdAtMs = nowMs,
            updatedAtMs = nowMs
        )
    }

    fun buildChannelReactivatedInboxMessage(
        channel: ChannelEntity,
        ownerEmail: String,
        activityType: String,
        nowMs: Long,
        retentionDays: Int
    ): StudioInboxMessageEntity {
        val expiresAt = if (retentionDays > 0) nowMs + retentionDays.toLong() * 86_400_000L else 0L
        return StudioInboxMessageEntity(
            id = "sinbox_${UUID.randomUUID().toString().take(10)}",
            idempotencyKey = "reactivated_${channel.id}_${nowMs / 60_000L}",
            recipientOwnerUserId = channel.ownerUserId,
            recipientChannelId = channel.id,
            recipientChannelName = channel.name,
            recipientEmail = ownerEmail,
            senderUserId = "owner_tubox_root",
            senderNameBn = "YOU DVD সাপোর্ট টিম",
            senderNameEn = "YOU DVD Support Team",
            senderVerified = true,
            categoryBucket = StudioInboxCategoryBucket.INFO.code,
            messageType = StudioInboxMessageType.GENERAL_INFO.code,
            titleBn = "চ্যানেল সক্রিয় হয়েছে",
            titleEn = "Channel Reactivated Successfully",
            summaryBn = "পূর্ববর্তী নিষ্ক্রিয়তা সতর্কতা স্বয়ংক্রিয়ভাবে বন্ধ হয়েছে",
            summaryEn = "Inactivity warnings stopped automatically",
            bodyBn = "অভিনন্দন! আপনার '${channel.name}' চ্যানেলটি ($activityType) কার্যক্রমের মাধ্যমে পুনরায় সক্রিয় হয়েছে। ভবিষ্যতে সকল স্বয়ংক্রিয় নিষ্ক্রিয়তা সতর্কতা বন্ধ করা হয়েছে।",
            bodyEn = "Congratulations! Your channel '${channel.name}' has been reactivated via $activityType. All pending inactivity warnings have been halted automatically.",
            problemNameBn = "চ্যানেল সফলভাবে পুনরুদ্ধার সম্পন্ন",
            problemNameEn = "Channel Recovery Complete",
            problemDetailsBn = "আপনার চ্যানেলটি এখন স্বাভাবিক সক্রিয় অবস্থায় ফিরে এসেছে।",
            problemDetailsEn = "Your channel is now restored to normal active status.",
            probableCauseBn = "চ্যানেল মালিকের নতুন কার্যক্রম শনাক্ত হয়েছে।",
            probableCauseEn = "Owner activity verified on your channel.",
            solutionStepsBn = "নিয়মিত ভিডিও আপলোড বজায় রাখুন\nদর্শকদের কমেন্টে সাড়া দিন\nচ্যানেল অ্যানালিটিক্স পর্যবেক্ষণ করুন",
            solutionStepsEn = "Maintain a regular upload cadence\nEngage with viewer comments\nMonitor growth in Studio Analytics",
            resolutionDeadlineBn = "সম্পন্ন",
            resolutionDeadlineEn = "Completed",
            consequenceIfUnresolvedBn = "",
            consequenceIfUnresolvedEn = "",
            fixActionTarget = StudioInboxFixTarget.VIDEO_UPLOAD.code,
            fixTargetEntityId = channel.id,
            isRead = false,
            isImportant = false,
            isArchived = false,
            isLockedFromDeletion = false,
            isAutomated = true,
            deliveryStatus = "DELIVERED",
            syncStatus = "SYNCED",
            retentionDays = retentionDays,
            expiresAtMs = expiresAt,
            createdAtMs = nowMs,
            updatedAtMs = nowMs
        )
    }
}
