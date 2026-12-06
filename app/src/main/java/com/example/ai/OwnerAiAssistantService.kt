package com.example.ai

import com.example.cloud.FirestoreCloudBridge
import com.example.data.local.*
import com.example.data.repository.AdPromotionEngine
import com.example.data.repository.OwnerIntelligenceEngine
import com.example.model.*
import com.example.search.TuboxSearchEngine
import java.util.UUID

class OwnerAiAssistantService(
    private val dao: TuboxDao,
    private val adEngine: AdPromotionEngine,
    private val gateway: AiAssistantGateway = PlaceholderGeminiAssistantGateway(),
    private val searchEngine: TuboxSearchEngine = TuboxSearchEngine(dao),
    private val intelligenceEngine: OwnerIntelligenceEngine = OwnerIntelligenceEngine(dao),
    private val firebaseBridge: FirestoreCloudBridge? = null
) {
    private suspend fun requireStrictOwner(actingUserId: String?): UserEntity {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: throw SecurityException("শুধুমাত্র অনুমোদিত App Owner AI সহকারী ব্যবহার করতে পারবেন।")
        if (!actor.isAppOwner || actor.isAdmin) {
            throw SecurityException("অনুমতি নেই: শুধুমাত্র প্রকৃত App Owner AI সহকারী-কে নির্দেশনা দিতে পারবেন।")
        }
        return actor
    }

    private suspend fun recordAiAudit(
        prompt: String,
        domain: String,
        actionType: String,
        targetId: String = "",
        targetName: String = "",
        summaryBn: String,
        details: String = "",
        status: String
    ) {
        val entry = AiActionLogEntity(
            id = "ailog_${UUID.randomUUID().toString().take(8)}",
            commandPrompt = prompt,
            actionDomain = domain,
            actionType = actionType,
            targetId = targetId,
            targetName = targetName,
            summaryBn = summaryBn,
            summaryEn = actionType,
            detailsReport = details,
            status = status,
            resolvedAt = if (status == "EXECUTED" || status == "APPROVED_AND_EXECUTED") System.currentTimeMillis() else null
        )
        dao.upsertAiActionLog(entry)
        val pCfg = dao.getPlatformConfigSync()
        if (pCfg?.cloudSyncEnabled != false) {
            runCatching { firebaseBridge?.syncAiActionLog(entry) }
        }
    }

    suspend fun submitInstruction(
        actingUserId: String?,
        instructionText: String,
        isStandingRule: Boolean = false
    ): Result<AiOwnerInstructionEntity> = runCatching {
        val owner = requireStrictOwner(actingUserId)
        val cleanText = instructionText.trim()
        if (cleanText.isBlank()) {
            throw IllegalArgumentException("অনুগ্রহ করে বাংলায় বা ইংরেজিতে একটি নির্দেশনা লিখুন অথবা মুখে বলুন।")
        }

        val aiCfg = dao.getAiConfigSync() ?: AiManagementConfigEntity()
        if (!aiCfg.aiAssistantActive) {
            val pausedItem = AiOwnerInstructionEntity(
                id = "inst_${UUID.randomUUID().toString().take(8)}",
                ownerUserId = owner.id,
                instructionText = cleanText,
                parsedActionKey = "PAUSED_BY_OWNER",
                isStandingRule = isStandingRule,
                requiresOwnerApproval = false,
                status = "PAUSED",
                aiResponseText = "মালিক কর্তৃক YOU DVD AI Assistant বর্তমানে সাময়িক বন্ধ (Paused) আছে। পুনরায় চালু করলে নির্দেশনাটি গ্রহণ করা হবে।",
                isSamplePlaceholderResponse = true,
                executionReport = "Global AI pause switch is active."
            )
            dao.upsertOwnerAiInstruction(pausedItem)
            return@runCatching pausedItem
        }

        val platformCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val permissions = dao.getAiSettingPermissionsSync()
        val snapshot = buildRichOwnerSnapshot(platformCfg, permissions)

        // Security Guard: Block attempts to read PINs, passwords, API keys, or self-escalate AI permissions
        val lowerCmd = cleanText.lowercase()
        val touchesRestrictedSecurity = lowerCmd.contains("pin") ||
            lowerCmd.contains("পিন") ||
            lowerCmd.contains("password") ||
            lowerCmd.contains("পাসওয়ার্ড") ||
            lowerCmd.contains("api key") ||
            lowerCmd.contains("এপিআই কি") ||
            lowerCmd.contains("permission escalate") ||
            lowerCmd.contains("নিজের অনুমতি") ||
            lowerCmd.contains("সিকিউরিটি সেটিং")
        if (touchesRestrictedSecurity) {
            val secMsg = "নিরাপত্তা নীতি লঙ্ঘন: AI সহকারী অ্যাপ মালিকের পিন, পাসওয়ার্ড, API Key কিংবা নিজের অনুমতি পরিবর্তন/দেখতে পারে না।"
            val secItem = AiOwnerInstructionEntity(
                id = "inst_${UUID.randomUUID().toString().take(8)}",
                ownerUserId = owner.id,
                instructionText = FirebaseAiLogicGateway.redactSecrets(cleanText),
                parsedActionKey = "BLOCKED_SECURITY_RISK",
                status = "BLOCKED_NO_PERMISSION",
                aiResponseText = secMsg,
                isSamplePlaceholderResponse = gateway is PlaceholderGeminiAssistantGateway,
                executionReport = "নিরাপত্তা ফায়ারওয়াল কর্তৃক প্রত্যাখ্যাত।"
            )
            dao.upsertOwnerAiInstruction(secItem)
            recordAiAudit(
                prompt = FirebaseAiLogicGateway.redactSecrets(cleanText),
                domain = "SECURITY_GUARD",
                actionType = "BLOCKED_SECURITY_RISK",
                summaryBn = secMsg,
                status = "BLOCKED_NO_PERMISSION"
            )
            return@runCatching secItem
        }

        // Master AI Feature Toggle check
        if (!platformCfg.aiAssistantFeatureEnabled) {
            val pausedItem = AiOwnerInstructionEntity(
                id = "inst_${UUID.randomUUID().toString().take(8)}",
                ownerUserId = owner.id,
                instructionText = FirebaseAiLogicGateway.redactSecrets(cleanText),
                parsedActionKey = "PAUSED_BY_OWNER",
                status = "PAUSED",
                aiResponseText = "মালিক Master App Control থেকে AI Assistant ফিচারটি বন্ধ করে রেখেছেন।",
                isSamplePlaceholderResponse = gateway is PlaceholderGeminiAssistantGateway,
                executionReport = "aiAssistantFeatureEnabled = false"
            )
            dao.upsertOwnerAiInstruction(pausedItem)
            return@runCatching pausedItem
        }

        var parsed = gateway.interpretOwnerInstruction(cleanText, snapshot)

        // Check granular local patterns if CLARIFY came back from fallback gateway
        if (parsed.actionKey == "CLARIFY") {
            parsed = interpretAdditionalDomainKeywords(cleanText) ?: parsed
        }

        // Check custom/future registered features if still CLARIFY
        if (parsed.actionKey == "CLARIFY") {
            val lower = cleanText.lowercase()
            val matchedCustom = permissions.firstOrNull { p ->
                p.isRegisteredCustom && (
                    lower.contains(p.settingKey.lowercase()) ||
                        lower.contains(p.titleBn.lowercase()) ||
                        lower.contains(p.titleEn.lowercase())
                    )
            }
            val turnOn = lower.contains("চালু") || lower.contains("অন") || lower.contains("enable")
            val turnOff = lower.contains("বন্ধ") || lower.contains("অফ") || lower.contains("disable")
            if (matchedCustom != null && (turnOn || turnOff)) {
                val desired = turnOn && !turnOff
                parsed = AiParsedIntent(
                    actionKey = "TOGGLE_CUSTOM_FEATURE",
                    targetEntityId = matchedCustom.settingKey,
                    targetParamsCsv = if (desired) "ON" else "OFF",
                    requiresOwnerApproval = true,
                    sampleReplyBn = "কাস্টম/নতুন ফিচার '${matchedCustom.titleBn}' ${if (desired) "ON" else "OFF"} করার জন্য আপনার অনুমোদন প্রয়োজন।"
                )
            }
        }

        val itemId = "inst_${UUID.randomUUID().toString().take(8)}"

        // Enforce Granular AI Permissions BEFORE any execution or approval queuing
        val permissionDenialReason = checkPermissionStrict(parsed.actionKey, aiCfg)
        if (permissionDenialReason != null) {
            val deniedItem = AiOwnerInstructionEntity(
                id = itemId,
                ownerUserId = owner.id,
                instructionText = FirebaseAiLogicGateway.redactSecrets(cleanText),
                parsedActionKey = parsed.actionKey,
                targetEntityId = parsed.targetEntityId,
                status = "BLOCKED_NO_PERMISSION",
                aiResponseText = permissionDenialReason,
                isSamplePlaceholderResponse = gateway is PlaceholderGeminiAssistantGateway,
                executionReport = "অনুমতি বন্ধ থাকায় কাজটি বাতিল করা হয়েছে।"
            )
            dao.upsertOwnerAiInstruction(deniedItem)
            recordAiAudit(
                prompt = FirebaseAiLogicGateway.redactSecrets(cleanText),
                domain = "PERMISSION_GUARD",
                actionType = parsed.actionKey,
                targetId = parsed.targetEntityId,
                summaryBn = permissionDenialReason,
                status = "BLOCKED_NO_PERMISSION"
            )
            return@runCatching deniedItem
        }

        // Safe read-only actions execute immediately
        if (!parsed.requiresOwnerApproval && !parsed.isClarificationNeeded) {
            val reportText = FirebaseAiLogicGateway.redactSecrets(executeReadOnlyAction(parsed.actionKey))
            val completed = AiOwnerInstructionEntity(
                id = itemId,
                ownerUserId = owner.id,
                instructionText = FirebaseAiLogicGateway.redactSecrets(cleanText),
                parsedActionKey = parsed.actionKey,
                targetEntityId = parsed.targetEntityId,
                targetParamsCsv = parsed.targetParamsCsv,
                isStandingRule = isStandingRule,
                requiresOwnerApproval = false,
                status = if (isStandingRule) "ACTIVE_STANDING" else "COMPLETED",
                aiResponseText = FirebaseAiLogicGateway.redactSecrets(parsed.sampleReplyBn),
                isSamplePlaceholderResponse = gateway is PlaceholderGeminiAssistantGateway,
                executionReport = reportText
            )
            dao.upsertOwnerAiInstruction(completed)
            recordAiAudit(
                prompt = cleanText,
                domain = "OWNER_ASSISTANT",
                actionType = parsed.actionKey,
                summaryBn = completed.aiResponseText,
                details = reportText,
                status = "EXECUTED"
            )
            return@runCatching completed
        }

        // Clarification needed (AI never guesses)
        if (parsed.isClarificationNeeded) {
            val clarifyItem = AiOwnerInstructionEntity(
                id = itemId,
                ownerUserId = owner.id,
                instructionText = cleanText,
                parsedActionKey = "CLARIFY",
                isStandingRule = false,
                requiresOwnerApproval = false,
                status = "NEEDS_CLARIFICATION",
                aiResponseText = parsed.sampleReplyBn,
                isSamplePlaceholderResponse = true,
                executionReport = "কোনো পরিবর্তন করা হয়নি — মালিকের স্পষ্ট নির্দেশনার জন্য অপেক্ষমাণ।"
            )
            dao.upsertOwnerAiInstruction(clarifyItem)
            return@runCatching clarifyItem
        }

        // Extra validation before queueing Ad Campaign approval
        var finalEntityId = parsed.targetEntityId
        if (parsed.actionKey == "APPROVE_AD_CAMPAIGN") {
            val campaigns = dao.getAllAdCampaignsSync()
            val candidate = if (finalEntityId.isNotBlank()) {
                campaigns.firstOrNull { it.id == finalEntityId }
            } else {
                campaigns.firstOrNull {
                    it.status == AdCampaignStatus.AD_REVIEWING ||
                        it.status == AdCampaignStatus.PAYMENT_VERIFYING ||
                        it.status == AdCampaignStatus.SUBMITTED
                }
            }
            if (candidate == null) {
                val noneItem = AiOwnerInstructionEntity(
                    id = itemId,
                    ownerUserId = owner.id,
                    instructionText = cleanText,
                    parsedActionKey = "CLARIFY",
                    status = "NEEDS_CLARIFICATION",
                    aiResponseText = "[Sample Gemini Preview • Firebase প্রয়োজন] অনুমোদনের জন্য কোনো অপেক্ষমাণ বিজ্ঞাপন ক্যাম্পেইন পাওয়া যায়নি।",
                    isSamplePlaceholderResponse = true,
                    executionReport = "অপেক্ষমাণ কোনো বিজ্ঞাপন নেই।"
                )
                dao.upsertOwnerAiInstruction(noneItem)
                return@runCatching noneItem
            }
            if (!candidate.videoReviewedByOwner || !candidate.paymentVerified) {
                val blockedReason = buildList {
                    if (!candidate.videoReviewedByOwner) add("ভিডিও যাচাই বাকি")
                    if (!candidate.paymentVerified) add("পেমেন্ট যাচাই বাকি")
                }.joinToString(" ও ")
                val blockedItem = AiOwnerInstructionEntity(
                    id = itemId,
                    ownerUserId = owner.id,
                    instructionText = cleanText,
                    parsedActionKey = "CLARIFY",
                    targetEntityId = candidate.id,
                    status = "NEEDS_CLARIFICATION",
                    aiResponseText = "[Sample Gemini Preview • Firebase প্রয়োজন] '${candidate.companyName}' (${candidate.id}) বিজ্ঞাপনটি এখনই অনুমোদন করা যাবে না — $blockedReason। প্রথমে YOU DVD Ads Control Center থেকে যাচাই সম্পন্ন করুন।",
                    isSamplePlaceholderResponse = true,
                    executionReport = "নিরাপত্তা গেট: $blockedReason"
                )
                dao.upsertOwnerAiInstruction(blockedItem)
                return@runCatching blockedItem
            }
            finalEntityId = candidate.id
        }

        // Critical / financial / configuration actions ALWAYS await Owner final approval
        val pendingItem = AiOwnerInstructionEntity(
            id = itemId,
            ownerUserId = owner.id,
            instructionText = cleanText,
            parsedActionKey = parsed.actionKey,
            targetEntityId = finalEntityId,
            targetParamsCsv = parsed.targetParamsCsv,
            isStandingRule = isStandingRule,
            requiresOwnerApproval = true,
            status = "PENDING_OWNER_APPROVAL",
            aiResponseText = parsed.sampleReplyBn,
            isSamplePlaceholderResponse = true,
            executionReport = "মালিকের চূড়ান্ত অনুমোদনের অপেক্ষায় — অনুমতি না দেওয়া পর্যন্ত কোনো পরিবর্তন প্রয়োগ করা হয়নি।"
        )
        dao.upsertOwnerAiInstruction(pendingItem)
        recordAiAudit(
            prompt = cleanText,
            domain = "OWNER_ASSISTANT",
            actionType = parsed.actionKey,
            targetId = finalEntityId,
            summaryBn = pendingItem.aiResponseText,
            status = "PENDING_OWNER_APPROVAL"
        )
        pendingItem
    }

    suspend fun approveInstruction(
        actingUserId: String?,
        instructionId: String
    ): Result<AiOwnerInstructionEntity> = runCatching {
        val owner = requireStrictOwner(actingUserId)
        val item = dao.getOwnerAiInstructionById(instructionId)
            ?: throw IllegalStateException("নির্দেশনাটি পাওয়া যায়নি।")
        if (item.status == "CANCELLED") {
            throw IllegalStateException("বাতিল করা নির্দেশনা অনুমোদন করা যাবে না।")
        }
        val report = executeApprovedMutation(owner.id, item)
        val nextStatus = if (item.isStandingRule) "ACTIVE_STANDING" else "COMPLETED"
        val updated = item.copy(
            status = nextStatus,
            executionReport = report,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertOwnerAiInstruction(updated)
        recordAiAudit(
            prompt = item.instructionText,
            domain = "OWNER_ASSISTANT",
            actionType = item.parsedActionKey,
            targetId = item.targetEntityId,
            summaryBn = "মালিকের অনুমোদনে কাজটি সম্পন্ন হয়েছে: $report",
            details = report,
            status = "APPROVED_AND_EXECUTED"
        )
        updated
    }

    suspend fun editInstruction(
        actingUserId: String?,
        instructionId: String,
        newInstructionText: String
    ): Result<AiOwnerInstructionEntity> = runCatching {
        val owner = requireStrictOwner(actingUserId)
        val existing = dao.getOwnerAiInstructionById(instructionId)
            ?: throw IllegalStateException("নির্দেশনাটি পাওয়া যায়নি।")
        val clean = newInstructionText.trim()
        if (clean.isBlank()) throw IllegalArgumentException("নির্দেশনা খালি রাখা যাবে না।")

        val platformCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val permissions = dao.getAiSettingPermissionsSync()
        val parsed = gateway.interpretOwnerInstruction(
            clean,
            OwnerSettingRegistry.buildCatalogSnapshot(platformCfg, permissions)
        )
        val nextStatus = when {
            parsed.isClarificationNeeded -> "NEEDS_CLARIFICATION"
            parsed.requiresOwnerApproval -> "PENDING_OWNER_APPROVAL"
            existing.isStandingRule -> "ACTIVE_STANDING"
            else -> "COMPLETED"
        }
        val report = if (nextStatus == "COMPLETED" || nextStatus == "ACTIVE_STANDING") {
            executeReadOnlyAction(parsed.actionKey)
        } else {
            "নির্দেশনা সংশোধন করা হয়েছে — কার্যকর করতে অনুমোদন দিন।"
        }
        val updated = existing.copy(
            ownerUserId = owner.id,
            instructionText = clean,
            parsedActionKey = parsed.actionKey,
            targetEntityId = parsed.targetEntityId,
            targetParamsCsv = parsed.targetParamsCsv,
            requiresOwnerApproval = parsed.requiresOwnerApproval,
            status = nextStatus,
            aiResponseText = parsed.sampleReplyBn,
            executionReport = report,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertOwnerAiInstruction(updated)
        updated
    }

    suspend fun pauseInstruction(
        actingUserId: String?,
        instructionId: String
    ): Result<AiOwnerInstructionEntity> = runCatching {
        requireStrictOwner(actingUserId)
        val existing = dao.getOwnerAiInstructionById(instructionId)
            ?: throw IllegalStateException("নির্দেশনাটি পাওয়া যায়নি।")
        if (existing.status == "CANCELLED") {
            throw IllegalStateException("বাতিল নির্দেশনা বিরতিতে নেওয়া যাবে না।")
        }
        val paused = existing.copy(
            status = "PAUSED",
            executionReport = "মালিকের নির্দেশে কাজটি সাময়িকভাবে বন্ধ (Paused) করা হয়েছে।",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertOwnerAiInstruction(paused)
        paused
    }

    suspend fun resumeInstruction(
        actingUserId: String?,
        instructionId: String
    ): Result<AiOwnerInstructionEntity> = runCatching {
        val owner = requireStrictOwner(actingUserId)
        val existing = dao.getOwnerAiInstructionById(instructionId)
            ?: throw IllegalStateException("নির্দেশনাটি পাওয়া যায়নি।")
        if (existing.status == "CANCELLED") {
            throw IllegalStateException("বাতিল নির্দেশনা পুনরায় চালু করা যাবে না।")
        }
        val nextStatus = when {
            existing.requiresOwnerApproval -> "PENDING_OWNER_APPROVAL"
            existing.isStandingRule -> "ACTIVE_STANDING"
            else -> "QUEUED"
        }
        val report = if (nextStatus == "ACTIVE_STANDING") {
            reapplyStandingDirectiveIfSafe(owner.id, existing)
        } else {
            "নির্দেশনা পুনরায় সক্রিয় করা হয়েছে।"
        }
        val resumed = existing.copy(
            status = nextStatus,
            executionReport = report,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertOwnerAiInstruction(resumed)
        resumed
    }

    suspend fun cancelInstruction(
        actingUserId: String?,
        instructionId: String
    ): Result<AiOwnerInstructionEntity> = runCatching {
        requireStrictOwner(actingUserId)
        val existing = dao.getOwnerAiInstructionById(instructionId)
            ?: throw IllegalStateException("নির্দেশনাটি পাওয়া যায়নি।")
        val cancelled = existing.copy(
            status = "CANCELLED",
            isStandingRule = false,
            executionReport = "মালিক কর্তৃক নির্দেশনাটি বাতিল করা হয়েছে।",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertOwnerAiInstruction(cancelled)
        recordAiAudit(
            prompt = existing.instructionText,
            domain = "OWNER_ASSISTANT",
            actionType = "CANCEL_INSTRUCTION",
            targetId = existing.id,
            summaryBn = "মালিক '${existing.instructionText}' নির্দেশনাটি বাতিল করেছেন।",
            status = "EXECUTED"
        )
        cancelled
    }

    /**
     * Re-hydrates standing rules and incomplete queued instructions on reconnect/restart
     * without ever executing PAUSED, CANCELLED, or unapproved PENDING items.
     */
    suspend fun recoverIncompleteInstructions(actingUserId: String?): Result<Int> = runCatching {
        val owner = requireStrictOwner(actingUserId)
        val aiCfg = dao.getAiConfigSync() ?: AiManagementConfigEntity()
        if (!aiCfg.aiAssistantActive) return@runCatching 0

        val all = dao.getOwnerAiInstructionsSync()
        var recoveredCount = 0
        all.forEach { inst ->
            when (inst.status) {
                "QUEUED" -> {
                    if (!inst.requiresOwnerApproval) {
                        val rep = executeReadOnlyAction(inst.parsedActionKey)
                        dao.upsertOwnerAiInstruction(
                            inst.copy(
                                status = if (inst.isStandingRule) "ACTIVE_STANDING" else "COMPLETED",
                                executionReport = "পুনরুদ্ধার সম্পন্ন: $rep",
                                recoveredFromRestart = true,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                        recoveredCount++
                    }
                }
                "ACTIVE_STANDING" -> {
                    val rep = reapplyStandingDirectiveIfSafe(owner.id, inst)
                    dao.upsertOwnerAiInstruction(
                        inst.copy(
                            executionReport = "রিস্টার্ট/সংযোগ পুনরুদ্ধারের পর চলমান: $rep",
                            recoveredFromRestart = true,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    recoveredCount++
                }
            }
        }
        recoveredCount
    }

    private suspend fun reapplyStandingDirectiveIfSafe(
        ownerId: String,
        inst: AiOwnerInstructionEntity
    ): String {
        return when (inst.parsedActionKey) {
            "DISABLE_ALL_INTL_PAYMENTS",
            "ENABLE_BD_PAYMENT",
            "DISABLE_BD_PAYMENT",
            "ENABLE_INTL_PAYMENT",
            "DISABLE_INTL_PAYMENT",
            "TOGGLE_SETTING",
            "TOGGLE_CUSTOM_FEATURE" -> executeApprovedMutation(ownerId, inst)
            else -> executeReadOnlyAction(inst.parsedActionKey)
        }
    }

    private suspend fun executeReadOnlyAction(actionKey: String): String {
        return when (actionKey) {
            "LIST_NEW_AD_APPLICATIONS" -> {
                val allAds = dao.getAllAdCampaignsSync()
                val newAds = allAds.filter {
                    it.status == AdCampaignStatus.SUBMITTED ||
                        it.status == AdCampaignStatus.PAYMENT_VERIFYING ||
                        it.status == AdCampaignStatus.AD_REVIEWING
                }
                if (newAds.isEmpty()) {
                    "এই মুহূর্তে নতুন বা অপেক্ষমাণ কোনো বিজ্ঞাপনের আবেদন নেই (মোট ক্যাম্পেইন: ${allAds.size})।"
                } else {
                    buildString {
                        appendLine("নতুন/অপেক্ষমাণ বিজ্ঞাপনের আবেদন (${newAds.size}টি):")
                        newAds.forEachIndexed { i, ad ->
                            appendLine("${i + 1}. ${ad.companyName} (${ad.id}) • ৳${"%.2f".format(ad.totalPriceBdt)} • ${ad.paymentMethodCode} • Ref: ${ad.paymentTransactionRef.ifBlank { "Pending" }} • ${ad.status.labelBn}")
                        }
                    }.trim()
                }
            }
            "INSPECT_CHANNELS" -> {
                val channels = dao.getAllChannelsSync()
                val pendingVer = dao.getAllChannelVerificationsSync().count { it.status == ChannelVerificationStatus.PENDING }
                "মোট চ্যানেল: ${channels.size}টি • অপেক্ষমাণ ভেরিফিকেশন: $pendingVer টি।"
            }
            "STATUS_CHECK_APP" -> {
                val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                val users = dao.getAllUsersSync().size
                val channels = dao.getAllChannelsSync().size
                val videos = dao.getAllVideosSync().size
                val stories = dao.getAllChannelsSync().size
                buildString {
                    appendLine("📱 YOU DVD অ্যাপের বর্তমান অবস্থা:")
                    appendLine("• মোট ব্যবহারকারী: $users | চ্যানেল: $channels | ভিডিও: $videos | স্টোরি সাপোর্ট: ${if (cfg.storyEnabled) "ON" else "OFF"}")
                    appendLine("• ফিচার স্ট্যাটাস: Video=${onOff(cfg.videoUploadsEnabled)}, Shorts=${onOff(cfg.shortsEnabled)}, Story=${onOff(cfg.storyEnabled)}, Live=${onOff(cfg.liveStreamingEnabled)}, Post=${onOff(cfg.postEnabled)}, Search=${onOff(cfg.searchEnabled)}, Ads=${onOff(cfg.adsEnabled)}")
                }.trim()
            }
            "STATUS_CHECK_CLOUD" -> {
                val logs = dao.getCloudActivityLogsSync().take(5)
                val errorCount = logs.count { it.status == "ERROR" }
                val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                buildString {
                    appendLine("☁️ ক্লাউড সংযোগের অবস্থা:")
                    appendLine("• Cloud Sync সুইচ: ${onOff(cfg.cloudSyncEnabled)} | AI Logic (Gemini): প্রস্তুত")
                    appendLine("• সাম্প্রতিক লগ: ${logs.size}টি (এরর: $errorCount টি)")
                    appendLine("• দ্রষ্টব্য: Storage Rules ও Cloud Functions Blaze প্ল্যান সক্রিয় না থাকলে সেগুলো সীমিত থাকবে।")
                }.trim()
            }
            "VIEW_DATABASE_STATUS" -> {
                val users = dao.getAllUsersSync().size
                val channels = dao.getAllChannelsSync().size
                val videos = dao.getAllVideosSync().size
                val promos = dao.getAllHomePromoAdsSync().size
                val idxCount = dao.getTotalSearchIndexCountSync()
                "🗄️ ডেটাবেজ সারসংক্ষেপ (Room v17 + Firestore Sync):\n• Users=$users | Channels=$channels | Videos=$videos | Home Promos=$promos | Indexed Search Docs=$idxCount"
            }
            "SEARCH_STATUS_CHECK" -> {
                val sCfg = dao.getSearchSystemConfigSync() ?: SearchSystemConfigEntity()
                val idxCount = dao.getTotalSearchIndexCountSync()
                "🔍 সার্চ সিস্টেম অবস্থা:\n• মাস্টার সার্চ: ${onOff(sCfg.masterSearchEnabled)} | ইঞ্জিন: ${sCfg.externalEngineMode}\n• ইনডেক্সকৃত ডকুমেন্ট: $idxCount টি | সর্বশেষ স্ট্যাটাস: ${sCfg.lastIndexingStatus}"
            }
            "ANALYZE_ERROR_LOGS" -> {
                val cloudErrors = dao.getCloudActivityLogsSync().filter { it.status == "ERROR" || it.status == "WARNING" }.take(5)
                val sCfg = dao.getSearchSystemConfigSync()
                buildString {
                    appendLine("🛠️ এরর লগ বিশ্লেষণ:")
                    if (sCfg?.lastErrorMessage?.isNotBlank() == true) {
                        appendLine("• সার্চ ইনডেক্স এরর: ${sCfg.lastErrorMessage}")
                    }
                    if (cloudErrors.isEmpty()) {
                        appendLine("• কোনো গুরুতর ক্লাউড এরর পাওয়া যায়নি।")
                    } else {
                        cloudErrors.forEach { appendLine("• [${it.serviceName}/${it.status}] ${it.messageBn}") }
                    }
                }.trim()
            }
            "CREATE_HOME_PROMO_GUIDE" -> {
                val promos = dao.getAllHomePromoAdsSync()
                "📢 হোমপেজ প্রোমো বিজ্ঞাপন (${promos.size}টি):\nমালিক প্যানেল -> 'হোমপেজ প্রোমো' ট্যাব থেকে নতুন ছবি/ভিডিও বিজ্ঞাপন তৈরি, সময়সূচি ও ON/OFF করতে পারবেন। সক্রিয় বিজ্ঞাপন: ${promos.count { it.isEnabled }}টি।"
            }
            "AUDIENCE_ANALYTICS_REPORT" -> {
                val snap = buildLiveSnapshot()
                "📊 দর্শক বিশ্লেষণ (Live DB):\n• মোট ভিডিও ভিউ: ${snap.totalVideoViews} | সক্রিয় দর্শক: ${snap.activeViewersCount}\n• গড় দেখার সময়: ${snap.avgWatchTimeSeconds}s | গড় ধরে রাখার হার: ${"%.1f".format(snap.avgRetentionPercent)}%\n• শীর্ষ আগ্রহ ক্যাটাগরি: ${snap.categoryInterests.take(3).joinToString(", ") { "${it.categoryNameBn} (${"%.0f".format(it.percentage)}%)" }}"
            }
            "CHANNEL_ANALYTICS_REPORT" -> {
                val snap = buildLiveSnapshot()
                val top = snap.popularChannels.take(5).joinToString("\n") { ch ->
                    "• ${ch.channelName}: ${ch.totalViews} ভিউ • ${ch.subscribers} সাবস • ৳${"%.0f".format(ch.earningsBdt)}"
                }.ifBlank { "• এখনো কোনো চ্যানেল নেই।" }
                "📺 চ্যানেল বিশ্লেষণ (${snap.popularChannels.size}টি চ্যানেল):\n$top"
            }
            "VIDEO_ANALYTICS_REPORT" -> {
                val snap = buildLiveSnapshot()
                val top = snap.popularVideos.take(5).joinToString("\n") { v ->
                    "• ${v.title}: ${v.views} ভিউ • ${v.likes} লাইক • Retention ${"%.1f".format(v.retentionPercent)}%"
                }.ifBlank { "• এখনো কোনো ভিডিও নেই।" }
                "🎬 ভিডিও বিশ্লেষণ (শীর্ষ ভিডিও):\n$top"
            }
            "TRENDING_CHECK_REPORT" -> {
                val snap = buildLiveSnapshot()
                val vids = snap.trendingVideos.filter { it.isTrending }.take(4).joinToString(", ") { it.title }.ifBlank { "কোনো ট্রেন্ডিং ভিডিও নেই" }
                val chs = snap.trendingChannels.filter { it.isTrending }.take(3).joinToString(", ") { it.channelName }.ifBlank { "নেই" }
                "🔥 ট্রেন্ডিং বিশ্লেষণ:\n• ট্রেন্ডিং ভিডিও: $vids\n• ট্রেন্ডিং চ্যানেল: $chs"
            }
            "AD_REVENUE_REPORT" -> {
                val snap = buildLiveSnapshot()
                "💰 বিজ্ঞাপন আয় বিশ্লেষণ:\n• মোট যাচাইকৃত আয়: ৳${"%.0f".format(snap.totalAdRevenueBdt)}\n• দৈনিক: ৳${"%.0f".format(snap.dailyAdRevenueBdt)} | সাপ্তাহিক: ৳${"%.0f".format(snap.weeklyAdRevenueBdt)} | মাসিক: ৳${"%.0f".format(snap.monthlyAdRevenueBdt)}"
            }
            "AD_PERFORMANCE_REPORT" -> {
                val snap = buildLiveSnapshot()
                "📈 বিজ্ঞাপন পারফরম্যান্স রিপোর্ট:\n• মোট আবেদন: ${snap.totalApplications} | অনুমোদিত: ${snap.approvedAds} | চলমান: ${snap.runningAds}\n• ইমপ্রেশন: ${snap.totalAdImpressions} | সম্পূর্ণ দেখা: ${"%.1f".format(snap.adCompletionRatePercent)}% | স্কিপ হার: ${"%.1f".format(snap.adSkipRatePercent)}% | CTR: ${"%.1f".format(snap.adCtrPercent)}%"
            }
            "FULL_ANALYTICS_REPORT" -> {
                val snap = buildLiveSnapshot()
                "📑 সম্পূর্ণ প্ল্যাটফর্ম বিশ্লেষণ রিপোর্ট:\n• বিজ্ঞাপন: ${snap.runningAds}/${snap.totalApplications} চলমান (আয় ৳${"%.0f".format(snap.totalAdRevenueBdt)})\n• দর্শক: ${snap.totalVideoViews} ভিউ • ${snap.activeViewersCount} সক্রিয় দর্শক • Retention ${"%.1f".format(snap.avgRetentionPercent)}%\n• নতুন ক্রিয়েটর চ্যানেল: ${snap.newCreatorChannels.size} | ছোট চ্যানেল: ${snap.smallChannels.size}"
            }
            "SMART_GROWTH_SUGGESTIONS" -> {
                val snap = buildLiveSnapshot()
                val topCat = snap.categoryInterests.firstOrNull()?.categoryNameBn ?: "সাধারণ"
                val growing = snap.growingChannels.firstOrNull()?.channelName ?: "নতুন ক্রিয়েটর"
                "💡 স্মার্ট গ্রোথ সাজেশন:\n• '$topCat' ক্যাটাগরিতে দর্শকের আগ্রহ সবচেয়ে বেশি (${"%.0f".format(snap.categoryInterests.firstOrNull()?.percentage ?: 0f)}%)।\n• '$growing' দ্রুত বাড়ছে — Smart Promotion ও Featured তালিকায় যুক্ত করার পরামর্শ দেওয়া হচ্ছে।"
            }
            "VERIFY_AD_SUMMARY" -> {
                val pending = dao.getAllAdCampaignsSync().filter { !it.paymentVerified || !it.videoReviewedByOwner }
                if (pending.isEmpty()) "✓ সব বিজ্ঞাপনের মিডিয়া ও পেমেন্ট যাচাই সম্পন্ন আছে।"
                else "যাচাই বাকি এমন বিজ্ঞাপন (${pending.size}টি):\n" + pending.take(5).joinToString("\n") {
                    "• ${it.companyName} (${it.id}) — মিডিয়া:${if (it.videoReviewedByOwner) "✓" else "✕"} পেমেন্ট:${if (it.paymentVerified) "✓" else "✕"}"
                }
            }
            "SHORTS_ANALYTICS_REPORT" -> {
                val vids = dao.getAllVideosSync()
                val ads = dao.getAllShortsAdsSync()
                val assigns = dao.getAllShortsChannelAdAssignmentsSync()
                val commentMap = dao.getAllCommentsSync().groupingBy { it.videoId }.eachCount()
                val summary = ShortsAdDecisionEngine.computeShortsManagementAnalytics(vids, commentMap, ads, assigns)
                "📱 শর্টস ও বিজ্ঞাপন অ্যানালিটিক্স রিপোর্ট:\n• মোট শর্টস: ${summary.totalShortsCount} (প্রকাশিত: ${summary.activePublishedShortsCount})\n• শর্টস ভিউ: ${summary.totalShortViews} | লাইক: ${summary.totalShortLikes} | কমেন্ট: ${summary.totalShortComments}\n• অ্যাড লাইব্রেরি: ${summary.totalAdsInLibrary}টি (লাইভ: ${summary.livePublishedAdsCount}টি, বরাদ্দ: ${summary.activeChannelAssignmentsCount}টি)\n• ইমপ্রেশন: ${summary.totalAdImpressions} | সমাপ্তি: ${"%.1f".format(summary.completionRatePercent)}% | স্কিপ: ${"%.1f".format(summary.skipRatePercent)}% | CTR: ${"%.1f".format(summary.ctrPercent)}%"
            }
            "SHORTS_AD_LIBRARY_REVIEW" -> {
                val ads = dao.getAllShortsAdsSync()
                val pending = ads.filter { !it.ownerApproved || it.status == "PENDING_APPROVAL" }
                val highSkip = ads.filter { it.impressionsCount >= 10L && it.skipsCount * 100L / it.impressionsCount > 60L }
                "🎬 শর্টস বিজ্ঞাপন লাইব্রেরি পর্যালোচনা:\n• মোট বিজ্ঞাপন: ${ads.size}টি | অনুমোদনের অপেক্ষায়: ${pending.size}টি | উচ্চ স্কিপ হার: ${highSkip.size}টি\n• মালিকের চূড়ান্ত অনুমোদন ছাড়া কোনো বিজ্ঞাপন প্রদর্শিত হয় না।"
            }
            "SHORTS_AI_CHANNEL_FIT_SUGGESTIONS" -> {
                val sCfg = dao.getShortsSystemConfigSync() ?: ShortsSystemConfigEntity()
                val ads = dao.getAllShortsAdsSync()
                val chs = dao.getAllChannelsSync()
                val assigns = dao.getAllShortsChannelAdAssignmentsSync()
                val vids = dao.getAllVideosSync()
                val recs = ShortsAdDecisionEngine.generateShortsAiRecommendations(sCfg, ads, chs, assigns, vids)
                dao.upsertShortsAiRecommendations(recs)
                "🤖 AI প্রস্তাব তৈরি হয়েছে (${recs.size}টি):\n" + recs.take(4).joinToString("\n") { "• ${it.titleBn}" } + "\n*মালিক Approve বা Edit & Approve না করা পর্যন্ত কার্যকর হবে না।"
            }
            else -> "তথ্য সংগ্রহ সম্পন্ন হয়েছে।"
        }
    }

    private suspend fun buildLiveSnapshot(): OwnerIntelligenceSnapshot =
        intelligenceEngine.buildIntelligenceSnapshot(
            campaigns = dao.getAllAdCampaignsSync(),
            adMetrics = dao.getAllAdDailyMetricsSync(),
            videos = dao.getAllVideosSync(),
            channels = dao.getAllChannelsSync(),
            watchEvents = dao.getAllWatchEventsSync(),
            promoControls = dao.getAllPromotionControlsSync(),
            adConfig = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
        )

    private fun onOff(v: Boolean): String = if (v) "ON" else "OFF"

    private fun buildRichOwnerSnapshot(
        platformCfg: PlatformConfigEntity,
        permissions: List<AiSettingPermissionEntity>
    ): String {
        val base = OwnerSettingRegistry.buildCatalogSnapshot(platformCfg, permissions)
        return "$base\n- Search System Master: ${onOff(platformCfg.searchEnabled)} | Ads: ${onOff(platformCfg.adsEnabled)} | Story: ${onOff(platformCfg.storyEnabled)}"
    }

    private fun interpretAdditionalDomainKeywords(cleanText: String): AiParsedIntent? {
        val lower = cleanText.lowercase()
        val wantsEnable = lower.contains("চালু") || lower.contains("অন") || lower.contains("enable")
        val wantsDisable = lower.contains("বন্ধ") || lower.contains("অফ") || lower.contains("disable")

        if (lower.contains("দর্শক বিশ্লেষণ") || lower.contains("audience analytics") || lower.contains("viewer analytics")) {
            return AiParsedIntent("AUDIENCE_ANALYTICS_REPORT", requiresOwnerApproval = false, sampleReplyBn = "দর্শক বিশ্লেষণ রিপোর্ট তৈরি করা হয়েছে।")
        }
        if (lower.contains("চ্যানেল বিশ্লেষণ") || lower.contains("channel analytics")) {
            return AiParsedIntent("CHANNEL_ANALYTICS_REPORT", requiresOwnerApproval = false, sampleReplyBn = "চ্যানেল বিশ্লেষণ রিপোর্ট তৈরি করা হয়েছে।")
        }
        if (lower.contains("ভিডিও বিশ্লেষণ") || lower.contains("video analytics")) {
            return AiParsedIntent("VIDEO_ANALYTICS_REPORT", requiresOwnerApproval = false, sampleReplyBn = "ভিডিও বিশ্লেষণ রিপোর্ট তৈরি করা হয়েছে।")
        }
        if (lower.contains("ট্রেন্ডিং") || lower.contains("trending")) {
            return AiParsedIntent("TRENDING_CHECK_REPORT", requiresOwnerApproval = false, sampleReplyBn = "ট্রেন্ডিং ভিডিও ও চ্যানেল তালিকা প্রস্তুত করা হয়েছে।")
        }
        if (lower.contains("স্মার্ট সাজেশন") || lower.contains("smart suggestion") || lower.contains("পরামর্শ")) {
            return AiParsedIntent("SMART_GROWTH_SUGGESTIONS", requiresOwnerApproval = false, sampleReplyBn = "প্ল্যাটফর্ম ডেটা অনুযায়ী স্মার্ট সাজেশন তৈরি হয়েছে।")
        }
        if ((lower.contains("বিজ্ঞাপন") || lower.contains("ad ")) && (lower.contains("আয়") || lower.contains("revenue"))) {
            return AiParsedIntent("AD_REVENUE_REPORT", requiresOwnerApproval = false, sampleReplyBn = "বিজ্ঞাপন আয় বিশ্লেষণ প্রস্তুত করা হয়েছে।")
        }
        if ((lower.contains("বিজ্ঞাপন") || lower.contains("ad ")) && (lower.contains("রিপোর্ট") || lower.contains("report"))) {
            return AiParsedIntent("AD_PERFORMANCE_REPORT", requiresOwnerApproval = false, sampleReplyBn = "বিজ্ঞাপন পারফরম্যান্স রিপোর্ট তৈরি হয়েছে।")
        }
        if (lower.contains("রিপোর্ট তৈরি") || lower.contains("analytics report")) {
            return AiParsedIntent("FULL_ANALYTICS_REPORT", requiresOwnerApproval = false, sampleReplyBn = "সার্বিক বিশ্লেষণ রিপোর্ট তৈরি হয়েছে।")
        }
        if (lower.contains("বিজ্ঞাপন যাচাই") || lower.contains("ad verify")) {
            return AiParsedIntent("VERIFY_AD_SUMMARY", requiresOwnerApproval = false, sampleReplyBn = "বিজ্ঞাপন যাচাইয়ের বর্তমান অবস্থা পরীক্ষা করা হয়েছে।")
        }
        if ((lower.contains("স্মার্ট প্রচার") || lower.contains("smart promo")) && (wantsEnable || wantsDisable)) {
            val turnOn = wantsEnable && !wantsDisable
            return AiParsedIntent("TOGGLE_SMART_PROMOTION", targetParamsCsv = if (turnOn) "ON" else "OFF", requiresOwnerApproval = true, sampleReplyBn = "স্মার্ট ভিডিও প্রচার ${if (turnOn) "ON" else "OFF"} করার জন্য আপনার অনুমোদন প্রয়োজন।")
        }
        if ((lower.contains("ক্রিয়েটর প্রচার") || lower.contains("ছোট চ্যানেল") || lower.contains("creator promo")) && (wantsEnable || wantsDisable)) {
            val turnOn = wantsEnable && !wantsDisable
            return AiParsedIntent("TOGGLE_CREATOR_PROMOTION", targetParamsCsv = if (turnOn) "ON" else "OFF", requiresOwnerApproval = true, sampleReplyBn = "নতুন ও ছোট চ্যানেল প্রচার ${if (turnOn) "ON" else "OFF"} করার জন্য আপনার অনুমোদন প্রয়োজন।")
        }
        if ((lower.contains("রোটেশন") || lower.contains("rotation")) && (wantsEnable || wantsDisable)) {
            val turnOn = wantsEnable && !wantsDisable
            return AiParsedIntent("TOGGLE_AD_ROTATION", targetParamsCsv = if (turnOn) "ON" else "OFF", requiresOwnerApproval = true, sampleReplyBn = "বিজ্ঞাপন রোটেশন ${if (turnOn) "ON" else "OFF"} করার জন্য আপনার অনুমোদন প্রয়োজন।")
        }
        if (lower.contains("বিজ্ঞাপন প্রকাশ") || lower.contains("publish ad")) {
            return AiParsedIntent("PUBLISH_AD_CAMPAIGN", requiresOwnerApproval = true, sampleReplyBn = "বিজ্ঞাপন প্রকাশ (Publish) করার জন্য মালিকের চূড়ান্ত অনুমোদন প্রয়োজন।")
        }
        if (lower.contains("সময়সূচি") || lower.contains("schedule ad")) {
            return AiParsedIntent("SCHEDULE_AD_CAMPAIGN", requiresOwnerApproval = true, sampleReplyBn = "বিজ্ঞাপন সময়সূচি নির্ধারণের জন্য মালিকের অনুমোদন প্রয়োজন।")
        }

        if ((lower.contains("রি-ইনডেক্স") || lower.contains("reindex") || lower.contains("re-index")) &&
            (lower.contains("সার্চ") || lower.contains("search"))
        ) {
            return AiParsedIntent(
                actionKey = "SEARCH_REINDEX",
                requiresOwnerApproval = true,
                sampleReplyBn = "সার্চ ইনডেক্স সম্পূর্ণ রি-ইনডেক্স করার জন্য আপনার অনুমোদন প্রয়োজন।"
            )
        }
        if (lower.contains("সার্চ") || lower.contains("search")) {
            if (wantsEnable || wantsDisable) {
                val turnOn = wantsEnable && !wantsDisable
                return AiParsedIntent(
                    actionKey = "EDIT_SEARCH_SETTING",
                    targetEntityId = "masterSearchEnabled",
                    targetParamsCsv = if (turnOn) "ON" else "OFF",
                    requiresOwnerApproval = true,
                    sampleReplyBn = "সার্চ সিস্টেম ${if (turnOn) "ON" else "OFF"} করার জন্য আপনার অনুমোদন প্রয়োজন।"
                )
            }
            return AiParsedIntent(
                actionKey = "SEARCH_STATUS_CHECK",
                requiresOwnerApproval = false,
                sampleReplyBn = "সার্চ সিস্টেম ও ইনডেক্সের বর্তমান অবস্থা পরীক্ষা করা হয়েছে।"
            )
        }
        if (lower.contains("এরর") || lower.contains("error") || lower.contains("log")) {
            return AiParsedIntent(
                actionKey = "ANALYZE_ERROR_LOGS",
                requiresOwnerApproval = false,
                sampleReplyBn = "সার্চ ও ক্লাউড এরর লগগুলো বিশ্লেষণ করা হয়েছে।"
            )
        }
        if (lower.contains("ক্লাউড") || lower.contains("cloud") || lower.contains("firebase")) {
            if (wantsEnable || wantsDisable) {
                val turnOn = wantsEnable && !wantsDisable
                return AiParsedIntent(
                    actionKey = "EDIT_CLOUD_SETTING",
                    targetEntityId = "cloudSyncEnabled",
                    targetParamsCsv = if (turnOn) "ON" else "OFF",
                    requiresOwnerApproval = true,
                    sampleReplyBn = "ক্লাউড সিঙ্ক ${if (turnOn) "ON" else "OFF"} করার জন্য আপনার অনুমোদন প্রয়োজন।"
                )
            }
            return AiParsedIntent(
                actionKey = "STATUS_CHECK_CLOUD",
                requiresOwnerApproval = false,
                sampleReplyBn = "ক্লাউড ও Firebase সংযোগের অবস্থা পরীক্ষা করা হয়েছে।"
            )
        }
        if (lower.contains("ডেটাবেজ") || lower.contains("database")) {
            return AiParsedIntent(
                actionKey = "VIEW_DATABASE_STATUS",
                requiresOwnerApproval = false,
                sampleReplyBn = "ডেটাবেজের বর্তমান পরিসংখ্যান ও অবস্থা প্রস্তুত করা হয়েছে।"
            )
        }
        if (lower.contains("শর্টস অ্যানালিটিক্স") || lower.contains("shorts analytics") || lower.contains("shorts report")) {
            return AiParsedIntent("SHORTS_ANALYTICS_REPORT", requiresOwnerApproval = false, sampleReplyBn = "শর্টস ও বিজ্ঞাপন অ্যানালিটিক্স রিপোর্ট তৈরি হয়েছে।")
        }
        if (lower.contains("শর্টস বিজ্ঞাপন যাচাই") || lower.contains("shorts ad review") || lower.contains("ad library")) {
            return AiParsedIntent("SHORTS_AD_LIBRARY_REVIEW", requiresOwnerApproval = false, sampleReplyBn = "শর্টস বিজ্ঞাপন লাইব্রেরি পর্যালোচনা সম্পন্ন হয়েছে।")
        }
        if (lower.contains("চ্যানেল ফিট") || lower.contains("shorts suggestion") || lower.contains("কোন চ্যানেলে বিজ্ঞাপন")) {
            return AiParsedIntent("SHORTS_AI_CHANNEL_FIT_SUGGESTIONS", requiresOwnerApproval = false, sampleReplyBn = "চ্যানেল ও দেশ-ভিত্তিক শর্টস বিজ্ঞাপন প্রস্তাব তৈরি হয়েছে (মালিকের অনুমোদন অপেক্ষমাণ)।")
        }
        if (lower.contains("শর্টস বিজ্ঞাপন প্রকাশ") || lower.contains("publish shorts ad")) {
            return AiParsedIntent("SHORTS_AI_PUBLISH_AD", requiresOwnerApproval = true, sampleReplyBn = "শর্টস বিজ্ঞাপন প্রকাশের অনুমতি যাচাই করা হচ্ছে।")
        }
        if (lower.contains("চ্যানেল বরাদ্দ") || lower.contains("assign shorts ad")) {
            return AiParsedIntent("SHORTS_AI_ASSIGN_AD", requiresOwnerApproval = true, sampleReplyBn = "চ্যানেল বিজ্ঞাপন বরাদ্দের অনুমতি যাচাই করা হচ্ছে।")
        }
        if (lower.contains("শর্টস বিজ্ঞাপন মুছ") || lower.contains("delete shorts ad")) {
            return AiParsedIntent("SHORTS_AI_DELETE_AD", requiresOwnerApproval = true, sampleReplyBn = "শর্টস বিজ্ঞাপন আর্কাইভ/মুছে ফেলার অনুমতি যাচাই করা হচ্ছে।")
        }
        if (lower.contains("অ্যাপের অবস্থা") || lower.contains("app status") || lower.contains("স্ট্যাটাস")) {
            return AiParsedIntent(
                actionKey = "STATUS_CHECK_APP",
                requiresOwnerApproval = false,
                sampleReplyBn = "সম্পূর্ণ অ্যাপের অবস্থা ও ফিচার রিপোর্ট তৈরি করা হয়েছে।"
            )
        }
        return null
    }

    private suspend fun checkPermissionStrict(actionKey: String, aiCfg: AiManagementConfigEntity): String? {
        val dbPermKey = when (actionKey) {
            "TOGGLE_HOME_PROMO", "CREATE_HOME_PROMO_GUIDE", "UPDATE_AD_PRICING", "LIST_NEW_AD_APPLICATIONS", "APPROVE_AD_CAMPAIGN" -> "ai_ad_management"
            "VERIFY_AD_SUMMARY" -> "ai_ad_verify"
            "PUBLISH_AD_CAMPAIGN" -> "ai_ad_publish"
            "TOGGLE_AD_ROTATION" -> "ai_ad_rotation"
            "SCHEDULE_AD_CAMPAIGN" -> "ai_ad_schedule"
            "AD_PERFORMANCE_REPORT" -> "ai_ad_report"
            "AD_REVENUE_REPORT" -> "ai_ad_revenue"
            "AUDIENCE_ANALYTICS_REPORT" -> "ai_audience_analytics"
            "CHANNEL_ANALYTICS_REPORT" -> "ai_channel_analytics"
            "VIDEO_ANALYTICS_REPORT" -> "ai_video_analytics"
            "TRENDING_CHECK_REPORT" -> "ai_trending_check"
            "TOGGLE_SMART_PROMOTION" -> "ai_smart_promo"
            "TOGGLE_CREATOR_PROMOTION" -> "ai_creator_promo"
            "FULL_ANALYTICS_REPORT" -> "ai_analytics_report"
            "SMART_GROWTH_SUGGESTIONS" -> "ai_smart_suggestion"
            // Shorts Management 3-tier AI Permission keys (PART 6, 7, 8)
            "SHORTS_ANALYTICS_REPORT" -> "shorts_ai_analytics_report"
            "SHORTS_AD_LIBRARY_REVIEW" -> "shorts_ai_ad_review"
            "SHORTS_AI_CHANNEL_FIT_SUGGESTIONS" -> "shorts_ai_channel_fit"
            "SHORTS_AI_PUBLISH_AD" -> "shorts_ai_ad_publish"
            "SHORTS_AI_ASSIGN_AD" -> "shorts_ai_channel_assign"
            "SHORTS_AI_DELETE_AD" -> "shorts_ai_ad_delete"
            "SHORTS_AI_APPROVE_PAYMENT" -> "shorts_ai_payment_approval"
            "SHORTS_AI_FINAL_APPROVAL" -> "shorts_ai_final_ad_approval"
            else -> null
        }
        if (dbPermKey != null) {
            val perm = dao.getAiSettingPermission(dbPermKey)
            if (perm != null && !perm.aiAllowedToControl) {
                dao.insertShortsManagementAuditLog(
                    ShortsManagementAuditLogEntity(
                        id = ShortsAdDecisionEngine.newId("saudit"),
                        actorUserId = "ai_assistant",
                        actorRole = "AI_ASSISTANT",
                        sectionKey = dbPermKey,
                        actionType = "BLOCKED_AI_PERMISSION",
                        summaryBn = "AI অনুমতি বন্ধ (✕): ${perm.titleBn}",
                        summaryEn = "AI permission blocked (RED CROSS): ${perm.titleEn}"
                    )
                )
                return "অনুমতি নেই (✕): মালিক '${perm.titleBn}' কাজের AI অনুমতি বন্ধ রেখেছেন।"
            }
            if (dbPermKey.startsWith("shorts_ai_")) {
                val sCfg = dao.getShortsSystemConfigSync() ?: ShortsSystemConfigEntity()
                if (!sCfg.isOwnerFeatureEnabledForSettingKey(dbPermKey)) {
                    return "ফিচার বন্ধ (✕): মালিক এই শর্টস ফিচারটি বন্ধ রেখেছেন, তাই AI এটি পরিচালনা করতে পারবে না।"
                }
            }
        }
        return checkGranularPermission(actionKey, aiCfg)
    }

    private fun checkGranularPermission(actionKey: String, aiCfg: AiManagementConfigEntity): String? {
        return when (actionKey) {
            "BLOCKED_SECURITY_RISK" -> "নিরাপত্তা নীতি অনুযায়ী এই অনুরোধটি AI সহকারীর জন্য স্থায়ীভাবে নিষিদ্ধ।"
            "STATUS_CHECK_APP" -> if (!aiCfg.permCheckAppStatus) "অনুমতি নেই: মালিক 'অ্যাপের অবস্থা দেখা' অনুমতি বন্ধ রেখেছেন।" else null
            "STATUS_CHECK_CLOUD" -> if (!aiCfg.permCheckCloudStatus) "অনুমতি নেই: মালিক 'ক্লাউড সংযোগ পরীক্ষা' অনুমতি বন্ধ রেখেছেন।" else null
            "VIEW_DATABASE_STATUS" -> if (!aiCfg.permViewDatabaseStatus) "অনুমতি নেই: মালিক 'ডেটাবেজ অবস্থা দেখা' অনুমতি বন্ধ রেখেছেন।" else null
            "SEARCH_STATUS_CHECK" -> if (!aiCfg.permCheckSearchStatus) "অনুমতি নেই: মালিক 'সার্চ সিস্টেম পরীক্ষা' অনুমতি বন্ধ রেখেছেন।" else null
            "EDIT_SEARCH_SETTING" -> if (!aiCfg.permEditSearchConfig) "অনুমতি নেই: মালিক 'সার্চ ম্যানেজমেন্ট সেটিং পরিবর্তন' অনুমতি বন্ধ রেখেছেন।" else null
            "SEARCH_REINDEX" -> if (!aiCfg.permRunSearchReindex) "অনুমতি নেই: মালিক 'সার্চ ইনডেক্স রি-ইনডেক্স' অনুমতি বন্ধ রেখেছেন।" else null
            "EDIT_CLOUD_SETTING" -> if (!aiCfg.permEditSafeCloudDb) "অনুমতি নেই: মালিক 'ক্লাউড/DB নিরাপদ সেটিং পরিবর্তন' অনুমতি বন্ধ রেখেছেন।" else null
            "ANALYZE_ERROR_LOGS" -> if (!aiCfg.permAnalyzeErrorLogs) "অনুমতি নেই: মালিক 'এরর লগ বিশ্লেষণ' অনুমতি বন্ধ রেখেছেন।" else null
            "LIST_NEW_AD_APPLICATIONS", "CREATE_HOME_PROMO_GUIDE", "TOGGLE_HOME_PROMO",
            "APPROVE_AD_CAMPAIGN", "UPDATE_AD_PRICING", "ENABLE_BD_PAYMENT", "DISABLE_BD_PAYMENT",
            "ENABLE_INTL_PAYMENT", "DISABLE_INTL_PAYMENT", "ENABLE_ALL_INTL_PAYMENTS", "DISABLE_ALL_INTL_PAYMENTS" ->
                if (!aiCfg.permManageAds) "অনুমতি নেই: মালিক 'বিজ্ঞাপন ও প্রোমো পরিচালনা' অনুমতি বন্ধ রেখেছেন।" else null
            "TOGGLE_SETTING", "TOGGLE_CUSTOM_FEATURE" ->
                if (!aiCfg.permToggleAppFeatures && !aiCfg.permManageSettings) "অনুমতি নেই: মালিক 'অ্যাপের ফিচার চালু/বন্ধ' অনুমতি বন্ধ রেখেছেন।" else null
            "INSPECT_CHANNELS" -> if (!aiCfg.permChannelManagement) "অনুমতি নেই: মালিক 'চ্যানেল পরিচালনা' অনুমতি বন্ধ রেখেছেন।" else null
            else -> null
        }
    }

    private suspend fun executeApprovedMutation(
        ownerId: String,
        item: AiOwnerInstructionEntity
    ): String {
        return when (item.parsedActionKey) {
            "DISABLE_ALL_INTL_PAYMENTS" -> {
                val adCfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
                val updatedAdCfg = adCfg.copy(intlEnabledMethodsCsv = "", updatedAt = System.currentTimeMillis())
                dao.upsertAdPlatformConfig(updatedAdCfg)
                val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                val updatedPCfg = pCfg.copy(internationalPaymentsEnabled = false)
                dao.upsertPlatformConfig(updatedPCfg)
                if (updatedPCfg.cloudSyncEnabled) {
                    runCatching {
                        firebaseBridge?.syncAdPlatformConfig(updatedAdCfg)
                        firebaseBridge?.syncPlatformConfig(updatedPCfg)
                    }
                }
                dao.insertAdPaymentLog(
                    AdPaymentGatewayLogEntity(
                        id = "adlog_${UUID.randomUUID().toString().take(8)}",
                        actorUserId = ownerId,
                        actorRole = "APP_OWNER",
                        actionType = "AI_DISABLE_ALL_INTL_PAYMENTS",
                        details = "All international payment gateways turned OFF via Owner approval."
                    )
                )
                "সব আন্তর্জাতিক পেমেন্ট পদ্ধতি সফলভাবে বন্ধ করা হয়েছে।"
            }
            "ENABLE_ALL_INTL_PAYMENTS" -> {
                val validAll = AdInternationalPaymentMethod.entries.filter { it.isSupportedValid }.joinToString(",") { it.code }
                val adCfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
                val updatedAdCfg = adCfg.copy(intlEnabledMethodsCsv = validAll, updatedAt = System.currentTimeMillis())
                dao.upsertAdPlatformConfig(updatedAdCfg)
                val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                val updatedPCfg = pCfg.copy(internationalPaymentsEnabled = true)
                dao.upsertPlatformConfig(updatedPCfg)
                if (updatedPCfg.cloudSyncEnabled) {
                    runCatching {
                        firebaseBridge?.syncAdPlatformConfig(updatedAdCfg)
                        firebaseBridge?.syncPlatformConfig(updatedPCfg)
                    }
                }
                "সব বৈধ আন্তর্জাতিক পেমেন্ট পদ্ধতি সফলভাবে চালু করা হয়েছে।"
            }
            "ENABLE_BD_PAYMENT", "DISABLE_BD_PAYMENT" -> {
                val enable = item.parsedActionKey == "ENABLE_BD_PAYMENT"
                val method = AdBangladeshPaymentMethod.entries.first { it.code == item.targetEntityId }
                adEngine.toggleBangladeshPaymentMethod(ownerId, method, enable).getOrThrow()
                val mfsId = when (method) {
                    AdBangladeshPaymentMethod.BKASH -> "mfs_bkash"
                    AdBangladeshPaymentMethod.NAGAD -> "mfs_nagad"
                    AdBangladeshPaymentMethod.ROCKET -> "mfs_rocket"
                    else -> null
                }
                if (mfsId != null) {
                    val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                    val current = pCfg.enabledMfsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
                    if (enable) current.add(mfsId) else current.remove(mfsId)
                    val updatedPCfg = pCfg.copy(enabledMfsCsv = current.joinToString(","))
                    dao.upsertPlatformConfig(updatedPCfg)
                    if (updatedPCfg.cloudSyncEnabled) {
                        runCatching { firebaseBridge?.syncPlatformConfig(updatedPCfg) }
                    }
                }
                "${method.labelBn} পেমেন্ট পদ্ধতি সফলভাবে ${if (enable) "চালু" else "বন্ধ"} করা হয়েছে।"
            }
            "ENABLE_INTL_PAYMENT", "DISABLE_INTL_PAYMENT" -> {
                val enable = item.parsedActionKey == "ENABLE_INTL_PAYMENT"
                val method = AdInternationalPaymentMethod.fromCode(item.targetEntityId)
                    ?: throw IllegalArgumentException("অজানা আন্তর্জাতিক পেমেন্ট পদ্ধতি।")
                adEngine.toggleInternationalPaymentMethod(ownerId, method, enable).getOrThrow()
                "${method.brandName} পেমেন্ট পদ্ধতি সফলভাবে ${if (enable) "চালু" else "বন্ধ"} করা হয়েছে।"
            }
            "APPROVE_AD_CAMPAIGN" -> {
                val updated = adEngine.updateAdCampaignStatus(
                    actingUserId = ownerId,
                    campaignId = item.targetEntityId,
                    newStatus = AdCampaignStatus.APPROVED,
                    adminNote = "Approved via YOU DVD AI Assistant"
                ).getOrThrow()
                "'${updated.companyName}' (${updated.id}) বিজ্ঞাপনটি সফলভাবে অনুমোদন (APPROVED) করা হয়েছে।"
            }
            "UPDATE_AD_PRICING" -> {
                val parts = item.targetParamsCsv.split("=")
                val field = parts.getOrNull(0).orEmpty()
                val amount = parts.getOrNull(1)?.toDoubleOrNull()
                    ?: throw IllegalArgumentException("সঠিক মূল্য নির্ধারিত হয়নি।")
                val current = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
                val updated = when (field) {
                    "price15SecBdt" -> current.copy(price15SecBdt = amount)
                    "price30SecBdt" -> current.copy(price30SecBdt = amount)
                    "price60SecBdt" -> current.copy(price60SecBdt = amount)
                    "pricePerDailyHourBdt" -> current.copy(pricePerDailyHourBdt = amount)
                    else -> current.copy(pricePerCampaignDayBdt = amount)
                }
                adEngine.updateAdPlatformConfig(ownerId, updated).getOrThrow()
                "বিজ্ঞাপনের মূল্য ($field = ৳${amount.toInt()}) সফলভাবে আপডেট করা হয়েছে।"
            }
            "TOGGLE_SETTING" -> {
                val enable = item.targetParamsCsv.equals("ON", ignoreCase = true)
                val desc = OwnerSettingRegistry.descriptors.firstOrNull { it.key == item.targetEntityId }
                    ?: throw IllegalArgumentException("সেটিং পাওয়া যায়নি।")
                val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                if (desc.applyBoolean != null) {
                    val newCfg = desc.applyBoolean.invoke(cfg, enable)
                    dao.upsertPlatformConfig(newCfg)
                    if (newCfg.cloudSyncEnabled) {
                        runCatching { firebaseBridge?.syncPlatformConfig(newCfg) }
                    }
                    dao.getAiSettingPermission(desc.key)?.let { perm ->
                        dao.upsertAiSettingPermission(perm.copy(currentValueText = if (enable) "ON" else "OFF", updatedAt = System.currentTimeMillis()))
                    }
                }
                "'${desc.titleBn}' সফলভাবে ${if (enable) "ON" else "OFF"} করা হয়েছে।"
            }
            "TOGGLE_CUSTOM_FEATURE" -> {
                val enable = item.targetParamsCsv.equals("ON", ignoreCase = true)
                val perm = dao.getAiSettingPermission(item.targetEntityId)
                    ?: throw IllegalStateException("কাস্টম ফিচার পাওয়া যায়নি।")
                dao.upsertAiSettingPermission(
                    perm.copy(currentValueText = if (enable) "ON" else "OFF", updatedAt = System.currentTimeMillis())
                )
                "'${perm.titleBn}' ফিচারটি সফলভাবে ${if (enable) "ON" else "OFF"} করা হয়েছে।"
            }
            "SEARCH_REINDEX" -> {
                val cfg = searchEngine.rebuildFullIndex()
                val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                if (pCfg.cloudSyncEnabled) {
                    runCatching { firebaseBridge?.syncSearchConfig(cfg) }
                }
                "সার্চ ইনডেক্স সম্পূর্ণ রি-ইনডেক্স সম্পন্ন হয়েছে (${cfg.indexedItemCount}টি ডকুমেন্ট)।"
            }
            "EDIT_SEARCH_SETTING" -> {
                val enable = item.targetParamsCsv.equals("ON", ignoreCase = true)
                val sCfg = dao.getSearchSystemConfigSync() ?: SearchSystemConfigEntity()
                val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                val updatedSCfg = sCfg.copy(masterSearchEnabled = enable)
                val updatedPCfg = pCfg.copy(searchEnabled = enable)
                dao.upsertSearchSystemConfig(updatedSCfg)
                dao.upsertPlatformConfig(updatedPCfg)
                if (updatedPCfg.cloudSyncEnabled) {
                    runCatching {
                        firebaseBridge?.syncSearchConfig(updatedSCfg)
                        firebaseBridge?.syncPlatformConfig(updatedPCfg)
                    }
                }
                "সার্চ সিস্টেম সফলভাবে ${if (enable) "ON" else "OFF"} করা হয়েছে।"
            }
            "EDIT_CLOUD_SETTING" -> {
                val enable = item.targetParamsCsv.equals("ON", ignoreCase = true)
                val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                val updatedPCfg = pCfg.copy(cloudSyncEnabled = enable)
                dao.upsertPlatformConfig(updatedPCfg)
                runCatching { firebaseBridge?.syncPlatformConfig(updatedPCfg) }
                "ক্লাউড সিঙ্ক সফলভাবে ${if (enable) "ON" else "OFF"} করা হয়েছে।"
            }
            "TOGGLE_HOME_PROMO" -> {
                val enable = item.targetParamsCsv.equals("ON", ignoreCase = true)
                val targetAd = if (item.targetEntityId.isNotBlank()) {
                    dao.getHomePromoAdById(item.targetEntityId)
                } else {
                    dao.getAllHomePromoAdsSync().firstOrNull()
                } ?: throw IllegalStateException("কোনো হোমপেজ প্রোমো বিজ্ঞাপন পাওয়া যায়নি।")
                val updatedAd = targetAd.copy(isEnabled = enable, updatedAt = System.currentTimeMillis())
                dao.upsertHomePromoAd(updatedAd)
                val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                if (pCfg.cloudSyncEnabled) {
                    runCatching { firebaseBridge?.syncHomePromoAd(updatedAd) }
                }
                "হোমপেজ প্রোমো '${targetAd.title}' ${if (enable) "ON" else "OFF"} করা হয়েছে।"
            }
            "TOGGLE_SMART_PROMOTION" -> {
                val enable = item.targetParamsCsv.equals("ON", ignoreCase = true)
                val cfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
                adEngine.updateAdPlatformConfig(ownerId, cfg.copy(smartPromotionEnabled = enable)).getOrThrow()
                "স্মার্ট ভিডিও প্রচার সফলভাবে ${if (enable) "ON" else "OFF"} করা হয়েছে।"
            }
            "TOGGLE_CREATOR_PROMOTION" -> {
                val enable = item.targetParamsCsv.equals("ON", ignoreCase = true)
                val cfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
                adEngine.updateAdPlatformConfig(
                    ownerId,
                    cfg.copy(newCreatorPromotionEnabled = enable, smallChannelPromotionEnabled = enable)
                ).getOrThrow()
                "নতুন ও ছোট চ্যানেল প্রচার সফলভাবে ${if (enable) "ON" else "OFF"} করা হয়েছে।"
            }
            "TOGGLE_AD_ROTATION" -> {
                val enable = item.targetParamsCsv.equals("ON", ignoreCase = true)
                val cfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
                adEngine.updateAdPlatformConfig(ownerId, cfg.copy(adRotationEnabled = enable)).getOrThrow()
                "বিজ্ঞাপন রোটেশন সফলভাবে ${if (enable) "ON" else "OFF"} করা হয়েছে।"
            }
            "PUBLISH_AD_CAMPAIGN", "SCHEDULE_AD_CAMPAIGN" -> {
                val candidate = dao.getAllAdCampaignsSync().firstOrNull {
                    it.videoReviewedByOwner && it.paymentVerified && it.status != AdCampaignStatus.RUNNING
                } ?: throw IllegalStateException("প্রকাশ বা শিডিউলের জন্য যাচাইকৃত কোনো অপেক্ষমাণ বিজ্ঞাপন পাওয়া যায়নি।")
                adEngine.updateAdCampaignStatus(
                    actingUserId = ownerId,
                    campaignId = candidate.id,
                    newStatus = AdCampaignStatus.RUNNING,
                    adminNote = "Published/Scheduled via AI with Owner Approval"
                ).getOrThrow()
                "'${candidate.companyName}' বিজ্ঞাপনটি সফলভাবে চালু করা হয়েছে।"
            }
            else -> "কাজ সম্পন্ন হয়েছে।"
        }
    }
}
