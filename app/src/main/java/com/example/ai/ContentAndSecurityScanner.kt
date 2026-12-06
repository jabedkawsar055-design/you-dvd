package com.example.ai

import com.example.data.local.*
import com.example.model.ChannelVerificationStatus
import com.example.model.ReportStatus
import java.util.UUID

data class DomainScanOutcome(
    val scannedCount: Int,
    val issuesCount: Int,
    val findings: List<AiModerationFindingEntity>,
    val summaryBn: String,
    val summaryEn: String,
    val detailsText: String
)

/**
 * Automated content, copyright, channel, user, security/virus, and complaint analyzer.
 * Works locally without external dependency and feeds structured evidence to both Owner Panel and OpenAI API.
 */
object ContentAndSecurityScanner {

    private val obscenityPatterns = listOf(
        "porn", "xxx", "nude", "nudity", "nsfw", "sex video", "adult 18+", "erotic",
        "অশ্লীল", "নগ্ন", "যৌন", "পর্ন", "১৮+"
    )
    private val profanityPatterns = listOf(
        "bastard", "bitch", "fuck", "shit", "slang", "motherfucker",
        "গালি", "নোংরা কথা", "কুত্তা", "শালার", "হারামি"
    )
    private val threatHarassmentPatterns = listOf(
        "kill you", "murder", "rape", "blackmail", "extort", "revenge leak", "doxx", "harass",
        "মেরে ফেলব", "হুমকি", "হয়রানি", "ব্ল্যাকমেইল", "প্রতিশোধ", "খুন"
    )
    private val violenceDangerousPatterns = listOf(
        "bomb making", "terror attack", "suicide guide", "self harm", "beheading", "mass shooting", "weapon craft",
        "সহিংসতা", "বোমা বানানো", "আত্মহত্যা", "অস্ত্র", "রক্তপাত", "ভয়ংকর হামলা"
    )
    private val dangerousFileExtensions = listOf(
        ".exe", ".apk", ".bat", ".cmd", ".sh", ".dex", ".jar", ".vbs", ".scr", ".msi", ".ps1"
    )
    private val maliciousLinkOrPayloadPatterns = listOf(
        "<script", "javascript:", "data:text/html", "../", "..\\",
        "phish", "malware", "trojan", "ransomware", "steal-pass", "bit.ly/free-cash",
        "hack-tool", "keylogger", "ভাইরাস", "ম্যালওয়্যার", "ফিশিং"
    )

    fun isInappropriateLiveChat(text: String): Boolean {
        val clean = text.trim().lowercase()
        if (clean.isBlank()) return false
        return obscenityPatterns.any { clean.contains(it) } ||
            profanityPatterns.any { clean.contains(it) } ||
            threatHarassmentPatterns.any { clean.contains(it) } ||
            violenceDangerousPatterns.any { clean.contains(it) } ||
            maliciousLinkOrPayloadPatterns.any { clean.contains(it) }
    }

    fun inspectSingleVideoForUpload(
        title: String,
        tagline: String,
        description: String,
        tags: String,
        mediaUri: String,
        thumbnailUri: String,
        fileSizeMb: Double,
        maxUploadSizeMb: Int
    ): List<Pair<String, String>> {
        val issues = mutableListOf<Pair<String, String>>() // category -> detail
        val combinedText = "$title $tagline $description $tags".lowercase()

        if (obscenityPatterns.any { combinedText.contains(it) }) {
            issues += "অশ্লীলতা / প্রাপ্তবয়স্ক কনটেন্ট" to "ভিডিওর শিরোনাম বা বিবরণে অশ্লীল/নগ্নতার সংকেত পাওয়া গেছে।"
        }
        if (profanityPatterns.any { combinedText.contains(it) }) {
            issues += "গালিগালাজ ও আপত্তিকর ভাষা" to "ভিডিওতে গালিগালাজ বা অশালীন ভাষা শনাক্ত হয়েছে।"
        }
        if (threatHarassmentPatterns.any { combinedText.contains(it) }) {
            issues += "হুমকি, হয়রানি ও প্রতিহিংসা" to "হুমকি বা হয়রানিমূলক বক্তব্য শনাক্ত হয়েছে।"
        }
        if (violenceDangerousPatterns.any { combinedText.contains(it) }) {
            issues += "সহিংসতা ও বিপজ্জনক কর্মকাণ্ড" to "সহিংস বা বিপজ্জনক কর্মকাণ্ডের নির্দেশনা শনাক্ত হয়েছে।"
        }

        val securityIssues = scanTextAndUriSecurity(mediaUri, thumbnailUri, combinedText)
        securityIssues.forEach { sec ->
            issues += "ভাইরাস / নিরাপত্তা ঝুঁকি" to sec
        }
        if (fileSizeMb > maxUploadSizeMb.toDouble()) {
            issues += "অতিরিক্ত ফাইল সাইজ" to "অনুমোদিত সর্বোচ্চ আপলোড সীমা (${maxUploadSizeMb} MB) অতিক্রম করেছে (${fileSizeMb.toInt()} MB)।"
        }
        return issues
    }

    fun scanAllVideos(
        videos: List<VideoEntity>,
        comments: List<CommentEntity>,
        maxUploadSizeMb: Int
    ): DomainScanOutcome {
        val findings = mutableListOf<AiModerationFindingEntity>()
        val commentsByVideo = comments.groupBy { it.videoId }

        videos.forEach { video ->
            val videoComments = commentsByVideo[video.id].orEmpty().joinToString(" ") { it.text }
            val text = "${video.title} ${video.tagline} ${video.description} ${video.tags} $videoComments".lowercase()
            val matchedCategories = mutableListOf<String>()

            if (obscenityPatterns.any { text.contains(it) }) matchedCategories += "অশ্লীলতা"
            if (profanityPatterns.any { text.contains(it) }) matchedCategories += "গালিগালাজ ও আপত্তিকর ভাষা"
            if (threatHarassmentPatterns.any { text.contains(it) }) matchedCategories += "হুমকি ও হয়রানি"
            if (violenceDangerousPatterns.any { text.contains(it) }) matchedCategories += "সহিংসতা ও বিপজ্জনক কর্মকাণ্ড"

            val secRisks = scanTextAndUriSecurity(video.mediaUri, video.thumbnailUri, text)
            if (secRisks.isNotEmpty()) matchedCategories += "নিরাপত্তা/ক্ষতিকর লিংক"

            if (matchedCategories.isNotEmpty()) {
                val isCritical = matchedCategories.any {
                    it.contains("অশ্লীলতা") || it.contains("সহিংসতা") || it.contains("হুমকি") || it.contains("নিরাপত্তা")
                }
                findings += AiModerationFindingEntity(
                    id = "find_vid_${video.id}",
                    domain = "VIDEO_CONTENT",
                    targetId = video.id,
                    targetTitle = video.title,
                    severity = if (isCritical) "CRITICAL" else "HIGH",
                    categoryLabel = matchedCategories.joinToString(", "),
                    evidenceSummary = "বিষয়বস্তু বিশ্লেষণ (${video.category}, ${video.contentType.name}): ${matchedCategories.joinToString(" + ")} শনাক্ত।",
                    recommendedAction = if (video.isApproved) "ভিডিওটি সাময়িকভাবে আটকে রাখুন (Hold Video)" else "ইতিমধ্যেই নিষ্ক্রিয় করা আছে"
                )
            }
        }

        val summaryBn = if (findings.isEmpty()) {
            "মোট ${videos.size}টি ভিডিও পরীক্ষা করা হয়েছে। অশ্লীলতা, গালিগালাজ, হুমকি বা সহিংসতার কোনো সমস্যা পাওয়া যায়নি।"
        } else {
            "মোট ${videos.size}টি ভিডিও পরীক্ষা করে ${findings.size}টি ভিডিওতে নীতিমালা ভঙ্গ বা ঝুঁকি শনাক্ত হয়েছে।"
        }
        val summaryEn = "Scanned ${videos.size} videos; detected ${findings.size} content/safety issues."
        val details = buildString {
            appendLine(summaryBn)
            findings.forEachIndexed { idx, f ->
                appendLine("${idx + 1}. [${f.severity}] ${f.targetTitle} — ${f.categoryLabel}: ${f.evidenceSummary}")
            }
        }
        return DomainScanOutcome(videos.size, findings.size, findings, summaryBn, summaryEn, details)
    }

    fun scanCopyright(
        videos: List<VideoEntity>,
        reports: List<ReportEntity>
    ): DomainScanOutcome {
        val findings = mutableListOf<AiModerationFindingEntity>()

        // 1. Check duplicate or near-duplicate media URIs / normalized titles across different channels
        val byNormalizedUri = videos
            .filter { it.mediaUri.isNotBlank() }
            .groupBy { it.mediaUri.trim().lowercase() }
        byNormalizedUri.values.filter { group -> group.map { it.channelId }.distinct().size > 1 }.forEach { dupGroup ->
            val original = dupGroup.minByOrNull { it.createdAt } ?: dupGroup.first()
            dupGroup.filter { it.id != original.id }.forEach { copyVid ->
                findings += AiModerationFindingEntity(
                    id = "find_cr_uri_${copyVid.id}",
                    domain = "COPYRIGHT",
                    targetId = copyVid.id,
                    targetTitle = copyVid.title,
                    severity = "HIGH",
                    categoryLabel = "ভিডিও ও অডিও মিল (Duplicate Media)",
                    evidenceSummary = "মূল ভিডিও '${original.title}' (Channel ${original.channelId}) এর মিডিয়া উৎসের সাথে সরাসরি মিল পাওয়া গেছে।",
                    recommendedAction = "কপিরাইট ফ্ল্যাগ যুক্ত করে মালিকের সিদ্ধান্তের জন্য পাঠান"
                )
            }
        }

        val byNormalizedTitle = videos
            .filter { it.title.trim().length >= 8 }
            .groupBy { it.title.trim().lowercase().replace(Regex("[^a-z0-9\\u0980-\\u09FF]"), "") }
        byNormalizedTitle.values.filter { group -> group.map { it.channelId }.distinct().size > 1 }.forEach { dupGroup ->
            val original = dupGroup.minByOrNull { it.createdAt } ?: dupGroup.first()
            dupGroup.filter { it.id != original.id }.forEach { copyVid ->
                if (findings.none { it.targetId == copyVid.id }) {
                    findings += AiModerationFindingEntity(
                        id = "find_cr_title_${copyVid.id}",
                        domain = "COPYRIGHT",
                        targetId = copyVid.id,
                        targetTitle = copyVid.title,
                        severity = "MEDIUM",
                        categoryLabel = "সম্ভাব্য কপিরাইট শিরোনাম/বিষয়বস্তু মিল",
                        evidenceSummary = "অন্য চ্যানেলের '${original.title}' এর সাথে শিরোনাম ও মেটাডেটার উচ্চ মিল রয়েছে।",
                        recommendedAction = "প্রমাণসহ কপিরাইট যাচাই করুন"
                    )
                }
            }
        }

        // 2. Check existing flagged videos & open copyright claim reports
        videos.filter { it.isCopyrightFlagged }.forEach { v ->
            if (findings.none { it.targetId == v.id }) {
                findings += AiModerationFindingEntity(
                    id = "find_cr_flag_${v.id}",
                    domain = "COPYRIGHT",
                    targetId = v.id,
                    targetTitle = v.title,
                    severity = "HIGH",
                    categoryLabel = "কপিরাইট ফ্ল্যাগযুক্ত ভিডিও",
                    evidenceSummary = "ভিডিওটিতে পূর্বেই কপিরাইট ফ্ল্যাগ শনাক্ত করা আছে।",
                    recommendedAction = "মালিকের চূড়ান্ত সিদ্ধান্ত প্রয়োজন"
                )
            }
        }

        reports.filter { it.isCopyrightClaim && it.status == ReportStatus.OPEN }.forEach { rep ->
            findings += AiModerationFindingEntity(
                id = "find_cr_rep_${rep.id}",
                domain = "COPYRIGHT",
                targetId = rep.targetId,
                targetTitle = rep.targetTitle,
                severity = if (rep.copyrightOwnerProof.isNotBlank()) "CRITICAL" else "HIGH",
                categoryLabel = "কপিরাইট অভিযোগ (Claim)",
                evidenceSummary = "কারণ: ${rep.reason} | প্রমাণ: ${rep.copyrightOwnerProof.ifBlank { "প্রমাণ সংযুক্ত হয়নি" }}",
                recommendedAction = "প্রমাণ যাচাই করে মালিকের কাছে সিদ্ধান্ত পাঠান"
            )
        }

        val summaryBn = if (findings.isEmpty()) {
            "${videos.size}টি ভিডিও ও ${reports.count { it.isCopyrightClaim }}টি কপিরাইট দাবি যাচাই করা হয়েছে — নতুন কোনো কপিরাইট লঙ্ঘন পাওয়া যায়নি।"
        } else {
            "${videos.size}টি ভিডিও ও কপিরাইট অভিযোগ পরীক্ষা করে ${findings.size}টি সম্ভাব্য কপিরাইট লঙ্ঘন/মিল শনাক্ত হয়েছে।"
        }
        val summaryEn = "Copyright audit inspected ${videos.size} videos & copyright claims; found ${findings.size} matches."
        val details = buildString {
            appendLine(summaryBn)
            findings.forEachIndexed { idx, f ->
                appendLine("${idx + 1}. [${f.severity}] ${f.targetTitle} — ${f.evidenceSummary}")
            }
        }
        return DomainScanOutcome(videos.size, findings.size, findings, summaryBn, summaryEn, details)
    }

    fun auditChannels(
        channels: List<ChannelEntity>,
        verifications: List<ChannelVerificationEntity>,
        reports: List<ReportEntity>
    ): DomainScanOutcome {
        val findings = mutableListOf<AiModerationFindingEntity>()
        val verByChannel = verifications.associateBy { it.channelId }
        val nidDuplicateMap = verifications.filter { it.nidCardNumber.isNotBlank() }.groupBy { it.nidCardNumber.trim() }

        verifications.filter { it.status == ChannelVerificationStatus.PENDING }.forEach { ver ->
            val hasFront = ver.nidFrontImageUri.isNotBlank()
            val hasBack = ver.nidBackImageUri.isNotBlank()
            val hasSelfie = ver.selfieImageUri.isNotBlank()
            val duplicateNid = (nidDuplicateMap[ver.nidCardNumber.trim()]?.size ?: 0) > 1
            val missingDocs = buildList {
                if (ver.nidCardNumber.length < 6) add("সঠিক NID নম্বর")
                if (!hasFront) add("NID সামনের ছবি")
                if (!hasBack) add("NID পেছনের ছবি")
                if (!hasSelfie) add("সেলফি")
            }
            val severity = when {
                duplicateNid -> "CRITICAL"
                missingDocs.isNotEmpty() -> "HIGH"
                else -> "LOW"
            }
            findings += AiModerationFindingEntity(
                id = "find_ch_ver_${ver.channelId}",
                domain = "CHANNEL",
                targetId = ver.channelId,
                targetTitle = "${ver.channelName} (${ver.ownerFullName})",
                severity = severity,
                categoryLabel = if (duplicateNid) "ডুপ্লিকেট NID সন্দেহ" else "অপেক্ষমাণ চ্যানেল ভেরিফিকেশন",
                evidenceSummary = when {
                    duplicateNid -> "একই NID (${ver.nidCardNumber}) একাধিক চ্যানেলে ব্যবহৃত হয়েছে।"
                    missingDocs.isNotEmpty() -> "তথ্য অসম্পূর্ণ: ${missingDocs.joinToString(", ")} অনুপস্থিত।"
                    else -> "সকল কাগজপত্র ও NID (${ver.nidCardNumber}) সম্পূর্ণ আছে — অনুমোদনের জন্য প্রস্তুত।"
                },
                recommendedAction = if (duplicateNid || missingDocs.isNotEmpty()) "যাচাই বাতিল বা সংশোধন চান" else "ভেরিফিকেশন অনুমোদন করুন"
            )
        }

        channels.forEach { ch ->
            val chReports = reports.filter { it.targetId == ch.id && it.status == ReportStatus.OPEN }
            val text = "${ch.name} ${ch.description}".lowercase()
            val policyFlag = obscenityPatterns.any { text.contains(it) } || threatHarassmentPatterns.any { text.contains(it) }
            if (chReports.isNotEmpty() || policyFlag) {
                findings += AiModerationFindingEntity(
                    id = "find_ch_risk_${ch.id}",
                    domain = "CHANNEL",
                    targetId = ch.id,
                    targetTitle = ch.name,
                    severity = if (policyFlag) "HIGH" else "MEDIUM",
                    categoryLabel = "চ্যানেল নিরাপত্তা ও অভিযোগ পর্যালোচনা",
                    evidenceSummary = "খোলা অভিযোগ: ${chReports.size}টি | নীতিমালা সতর্কতা: ${if (policyFlag) "হ্যাঁ" else "না"}",
                    recommendedAction = "চ্যানেলটি পর্যালোচনা করুন (মালিকের অনুমোদন প্রয়োজন)"
                )
            }
        }

        val pendingCount = verifications.count { it.status == ChannelVerificationStatus.PENDING }
        val summaryBn = "${channels.size}টি চ্যানেল ও $pendingCount টি ভেরিফিকেশন আবেদন পরীক্ষা করা হয়েছে (${findings.size}টি পর্যালোচনা নোট)।"
        val summaryEn = "Audited ${channels.size} channels and $pendingCount pending verifications (${findings.size} notes)."
        val details = buildString {
            appendLine(summaryBn)
            findings.forEachIndexed { i, f ->
                appendLine("${i + 1}. [${f.severity}] ${f.targetTitle} — ${f.evidenceSummary}")
            }
        }
        return DomainScanOutcome(channels.size + pendingCount, findings.size, findings, summaryBn, summaryEn, details)
    }

    fun auditUsers(
        users: List<UserEntity>,
        reports: List<ReportEntity>,
        videos: List<VideoEntity>,
        channels: List<ChannelEntity>
    ): DomainScanOutcome {
        val findings = mutableListOf<AiModerationFindingEntity>()
        val channelByOwner = channels.associateBy { it.ownerUserId }

        users.filter { !it.isAppOwner && !it.isAdmin }.forEach { user ->
            val ownedChannel = channelByOwner[user.id]
            val userReports = reports.filter {
                it.status == ReportStatus.OPEN && (it.targetId == user.id || it.targetId == ownedChannel?.id)
            }
            val suspiciousName = obscenityPatterns.any { user.displayName.lowercase().contains(it) } ||
                user.displayName.lowercase().contains("spam") ||
                user.displayName.lowercase().contains("fake")
            val disabledVideos = ownedChannel?.let { ch -> videos.count { it.channelId == ch.id && !it.isApproved } } ?: 0

            if (userReports.isNotEmpty() || suspiciousName || disabledVideos >= 2) {
                findings += AiModerationFindingEntity(
                    id = "find_usr_${user.id}",
                    domain = "USER",
                    targetId = user.id,
                    targetTitle = "${user.displayName} (${user.email.ifBlank { user.phoneNumber }})",
                    severity = if (userReports.size >= 2 || disabledVideos >= 2) "HIGH" else "MEDIUM",
                    categoryLabel = "সন্দেহজনক ব্যবহারকারী / স্প্যাম অডিট",
                    evidenceSummary = "অভিযোগ: ${userReports.size}টি | নিষ্ক্রিয় ভিডিও: $disabledVideos টি | নাম সতর্কতা: ${if (suspiciousName) "হ্যাঁ" else "না"}",
                    recommendedAction = "সতর্কবার্তা দিন অথবা মালিকের অনুমোদনে ব্লক করুন"
                )
            }
        }

        val summaryBn = if (findings.isEmpty()) {
            "${users.size}জন ব্যবহারকারী যাচাই করা হয়েছে — কোনো স্প্যাম বা সন্দেহজনক কার্যক্রম পাওয়া যায়নি।"
        } else {
            "${users.size}জন ব্যবহারকারীর কার্যক্রম পরীক্ষা করে ${findings.size}টি সন্দেহজনক অ্যাকাউন্ট শনাক্ত হয়েছে।"
        }
        val summaryEn = "Audited ${users.size} users; flagged ${findings.size} suspicious accounts."
        val details = buildString {
            appendLine(summaryBn)
            findings.forEachIndexed { idx, f ->
                appendLine("${idx + 1}. [${f.severity}] ${f.targetTitle} — ${f.evidenceSummary}")
            }
        }
        return DomainScanOutcome(users.size, findings.size, findings, summaryBn, summaryEn, details)
    }

    fun scanSecurityAndMalware(
        videos: List<VideoEntity>,
        channels: List<ChannelEntity>,
        maxUploadSizeMb: Int
    ): DomainScanOutcome {
        val findings = mutableListOf<AiModerationFindingEntity>()

        videos.forEach { v ->
            val combined = "${v.title} ${v.description} ${v.tags}".lowercase()
            val risks = scanTextAndUriSecurity(v.mediaUri, v.thumbnailUri, combined)
            if (risks.isNotEmpty()) {
                findings += AiModerationFindingEntity(
                    id = "find_sec_vid_${v.id}",
                    domain = "SECURITY_MALWARE",
                    targetId = v.id,
                    targetTitle = v.title,
                    severity = "CRITICAL",
                    categoryLabel = "ভাইরাস / ক্ষতিকর ফাইল বা লিংক",
                    evidenceSummary = risks.joinToString(" | "),
                    recommendedAction = "তাৎক্ষণিকভাবে ফাইল/ভিডিও আটকে রেখে Owner-কে সতর্ক করুন"
                )
            }
        }

        channels.forEach { ch ->
            val links = "${ch.linksCsv} ${ch.businessCollabBox} ${ch.avatarUri} ${ch.bannerUri}".lowercase()
            val risks = scanTextAndUriSecurity(links, "", links)
            if (risks.isNotEmpty()) {
                findings += AiModerationFindingEntity(
                    id = "find_sec_ch_${ch.id}",
                    domain = "SECURITY_MALWARE",
                    targetId = ch.id,
                    targetTitle = ch.name,
                    severity = "HIGH",
                    categoryLabel = "চ্যানেল লিংক নিরাপত্তা ঝুঁকি",
                    evidenceSummary = risks.joinToString(" | "),
                    recommendedAction = "সন্দেহজনক লিংক সরান ও Owner-কে জানান"
                )
            }
        }

        val summaryBn = if (findings.isEmpty()) {
            "নিরাপত্তা ও ভাইরাস স্ক্যানার ${videos.size}টি ভিডিও এবং ${channels.size}টি চ্যানেল পরীক্ষা করেছে — কোনো ক্ষতিকর ফাইল বা লিংক পাওয়া যায়নি।"
        } else {
            "নিরাপত্তা স্ক্যানারে ${findings.size}টি ক্ষতিকর ফাইল/লিংক শনাক্ত হয়েছে! অবিলম্বে মালিকের দৃষ্টি আকর্ষণ করা হচ্ছে।"
        }
        val summaryEn = "Security scanner checked ${videos.size} videos and ${channels.size} channels; detected ${findings.size} threats."
        val details = buildString {
            appendLine(summaryBn)
            findings.forEachIndexed { idx, f ->
                appendLine("${idx + 1}. [${f.severity}] ${f.targetTitle} — ${f.evidenceSummary}")
            }
        }
        return DomainScanOutcome(videos.size + channels.size, findings.size, findings, summaryBn, summaryEn, details)
    }

    fun inspectReports(reports: List<ReportEntity>): DomainScanOutcome {
        val openReports = reports.filter { it.status == ReportStatus.OPEN }
        val findings = openReports.map { rep ->
            val text = "${rep.reason} ${rep.copyrightOwnerProof}".lowercase()
            val severe = rep.isCopyrightClaim ||
                obscenityPatterns.any { text.contains(it) } ||
                threatHarassmentPatterns.any { text.contains(it) } ||
                violenceDangerousPatterns.any { text.contains(it) }
            AiModerationFindingEntity(
                id = "find_rep_${rep.id}",
                domain = "REPORT",
                targetId = rep.id,
                targetTitle = rep.targetTitle,
                severity = if (severe) "HIGH" else "MEDIUM",
                categoryLabel = if (rep.isCopyrightClaim) "কপিরাইট অভিযোগ" else "ইউজার অভিযোগ (${rep.targetType})",
                evidenceSummary = "অভিযোগ: ${rep.reason}${if (rep.copyrightOwnerProof.isNotBlank()) " | প্রমাণ: ${rep.copyrightOwnerProof}" else ""}",
                recommendedAction = if (severe) "তদন্ত সাপেক্ষে কনটেন্ট নামিয়ে নেওয়ার সুপারিশ (মালিকের অনুমোদন)" else "পর্যালোচনা করে সমাধান করুন"
            )
        }
        val summaryBn = if (openReports.isEmpty()) {
            "মোট ${reports.size}টি অভিযোগ পরীক্ষা করা হয়েছে — কোনো অনিষ্পন্ন (Open) অভিযোগ নেই।"
        } else {
            "মোট ${reports.size}টি অভিযোগের মধ্যে ${openReports.size}টি খোলা অভিযোগ ও প্রমাণ বিশ্লেষণ করা হয়েছে এবং ফলাফল Owner Panel-এ পাঠানো হয়েছে।"
        }
        val summaryEn = "Inspected ${reports.size} reports (${openReports.size} open)."
        val details = buildString {
            appendLine(summaryBn)
            findings.forEachIndexed { idx, f ->
                appendLine("${idx + 1}. [${f.severity}] ${f.targetTitle} — ${f.evidenceSummary}")
            }
        }
        return DomainScanOutcome(reports.size, findings.size, findings, summaryBn, summaryEn, details)
    }

    private fun scanTextAndUriSecurity(
        mediaUri: String,
        thumbnailUri: String,
        combinedTextLower: String
    ): List<String> {
        val issues = mutableListOf<String>()
        val uriLower = "$mediaUri $thumbnailUri".lowercase()
        dangerousFileExtensions.firstOrNull { ext -> uriLower.contains(ext) }?.let { ext ->
            issues += "ক্ষতিকর বা এক্সিকিউটেবল ফাইল এক্সটেনশন ($ext) শনাক্ত হয়েছে"
        }
        maliciousLinkOrPayloadPatterns.firstOrNull { pat -> uriLower.contains(pat) || combinedTextLower.contains(pat) }?.let { pat ->
            issues += "সন্দেহজনক স্ক্রিপ্ট/ফিশিং লিংক প্যাটার্ন ('$pat') শনাক্ত হয়েছে"
        }
        return issues
    }
}
