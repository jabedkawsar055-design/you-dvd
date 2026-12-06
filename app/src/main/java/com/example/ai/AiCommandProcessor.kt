package com.example.ai

import com.example.cloud.FirestoreCloudBridge
import com.example.data.local.*
import com.example.model.ChannelVerificationStatus
import com.example.model.ReportStatus
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class AiCommandProcessor(
    private val dao: TuboxDao,
    private val keyStore: AiSecureKeyStore,
    private val openAiClient: OpenAiOwnerClient = OpenAiOwnerClient(),
    private val firebaseBridge: FirestoreCloudBridge? = null
) {
    private var lastReferencedSettingKey: String? = null

    private suspend fun saveAuditLog(log: AiActionLogEntity) {
        dao.upsertAiActionLog(log)
        val cfg = dao.getPlatformConfigSync()
        if (cfg?.cloudSyncEnabled != false) {
            try {
                firebaseBridge?.syncAiActionLog(log)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    suspend fun ensureSettingPermissionsInitialized() {
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val existing = dao.getAiSettingPermissionsSync().associateBy { it.settingKey }
        val defaults = OwnerSettingRegistry.defaultPermissionEntities(cfg)
        val merged = defaults.map { def ->
            val prev = existing[def.settingKey]
            if (prev != null) {
                def.copy(
                    aiAllowedToControl = prev.aiAllowedToControl,
                    requiresOwnerApproval = prev.requiresOwnerApproval,
                    updatedAt = prev.updatedAt
                )
            } else {
                def
            }
        }
        dao.upsertAiSettingPermissions(merged)
    }

    suspend fun processOwnerCommand(
        actingUserId: String,
        commandText: String
    ): Result<AiChatMessageEntity> {
        val actor = dao.getUserById(actingUserId)
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("শুধুমাত্র অনুমোদিত App Owner AI পরিচালনা করতে পারবেন।"))
        }
        val cleanCmd = commandText.trim()
        if (cleanCmd.isBlank()) {
            return Result.failure(IllegalArgumentException("অনুগ্রহ করে নির্দেশ লিখুন।"))
        }

        ensureSettingPermissionsInitialized()
        val aiCfg = dao.getAiConfigSync() ?: AiManagementConfigEntity()

        // Record Owner's message
        val ownerMsg = AiChatMessageEntity(
            id = "aimsg_${UUID.randomUUID().toString().take(8)}",
            sender = "OWNER",
            message = cleanCmd,
            executionMode = if (aiCfg.apiConnectionEnabled) "OPENAI_LIVE" else "LOCAL_POLICY_ENGINE"
        )
        dao.insertAiChatMessage(ownerMsg)

        // Check Owner Master AI Kill-Switch (Requirement #10)
        if (!aiCfg.aiAssistantActive) {
            val pausedReply = "অ্যাপ মালিক কর্তৃক AI কার্যক্রম বর্তমানে বন্ধ রাখা হয়েছে। পুনরায় চালু করতে 'সংযোগ ও অনুমতি' থেকে AI কার্যক্রম সুইচটি ON করুন।"
            val log = AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = cleanCmd,
                actionDomain = "CONNECTION",
                actionType = "AI_PAUSED",
                summaryBn = pausedReply,
                summaryEn = "AI operations are currently paused by the App Owner.",
                status = "BLOCKED_NO_PERMISSION"
            )
            saveAuditLog(log)
            val replyMsg = AiChatMessageEntity(
                id = "aimsg_${UUID.randomUUID().toString().take(8)}",
                sender = "AI",
                message = pausedReply,
                executionMode = "PAUSED",
                relatedActionLogId = log.id
            )
            dao.insertAiChatMessage(replyMsg)
            return Result.success(replyMsg)
        }

        val apiKey = keyStore.readDecryptedKeyInternal()
        if (aiCfg.apiConnectionEnabled && !apiKey.isNullOrBlank()) {
            val openAiOutcome = runWithOpenAiToolLoop(cleanCmd, aiCfg, apiKey)
            if (openAiOutcome != null) {
                return Result.success(openAiOutcome)
            }
        }

        // Local deterministic policy engine (handles offline/standby or network fallback cleanly)
        val localOutcome = executeLocalBengaliCommand(cleanCmd, aiCfg)
        return Result.success(localOutcome)
    }

    private suspend fun runWithOpenAiToolLoop(
        command: String,
        aiCfg: AiManagementConfigEntity,
        apiKey: String
    ): AiChatMessageEntity? {
        val platformCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val perms = dao.getAiSettingPermissionsSync()
        val systemPrompt = """
            You are the YOU DVD Owner Panel Operations AI Controller.
            Always reply clearly in Bengali (unless the Owner writes purely in English).
            NEVER hallucinate changes — always call the provided tools to inspect settings, toggle settings, run scans, or prepare reports.
            If a tool returns BLOCKED or PENDING_OWNER_APPROVAL, clearly inform the Owner.
            Current Settings & Permissions Snapshot:
            ${OwnerSettingRegistry.buildCatalogSnapshot(platformCfg, perms)}
        """.trimIndent()

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            put(JSONObject().put("role", "user").put("content", command))
        }
        val tools = openAiClient.buildOwnerToolsSchema()
        var lastActionLogId = ""

        repeat(4) {
            when (val turn = openAiClient.requestCompletion(apiKey, aiCfg.selectedModel, messages, tools)) {
                is OpenAiTurnResult.FinalAnswer -> {
                    dao.upsertAiConfig(
                        aiCfg.copy(
                            connectionStatus = "CONNECTED",
                            lastCheckedAt = System.currentTimeMillis(),
                            lastStatusMessage = "OpenAI (${aiCfg.selectedModel}) সংযুক্ত ও সক্রিয়"
                        )
                    )
                    val msg = AiChatMessageEntity(
                        id = "aimsg_${UUID.randomUUID().toString().take(8)}",
                        sender = "AI",
                        message = turn.text,
                        executionMode = "OPENAI_LIVE",
                        relatedActionLogId = lastActionLogId
                    )
                    dao.insertAiChatMessage(msg)
                    return msg
                }

                is OpenAiTurnResult.ToolCallsRequested -> {
                    messages.put(turn.assistantMessageJson)
                    for (call in turn.toolCalls) {
                        val toolResult = executeToolCall(command, call.name, call.argumentsJson, aiCfg)
                        if (toolResult.second.isNotBlank()) lastActionLogId = toolResult.second
                        messages.put(
                            JSONObject().apply {
                                put("role", "tool")
                                put("tool_call_id", call.id)
                                put("content", toolResult.first)
                            }
                        )
                    }
                }

                is OpenAiTurnResult.Error -> {
                    dao.upsertAiConfig(
                        aiCfg.copy(
                            connectionStatus = if (turn.httpCode == 401) "AUTH_ERROR" else "STANDBY",
                            lastCheckedAt = System.currentTimeMillis(),
                            lastStatusMessage = turn.reasonBn
                        )
                    )
                    // Fall back to local engine and note why
                    val fallback = executeLocalBengaliCommand(command, aiCfg, prefixNote = "${turn.reasonBn}\nলোকাল ইঞ্জিন থেকে সম্পন্ন করা হয়েছে:\n\n")
                    return fallback
                }
            }
        }
        return null
    }

    private suspend fun executeToolCall(
        originalCommand: String,
        toolName: String,
        args: JSONObject,
        aiCfg: AiManagementConfigEntity
    ): Pair<String, String> {
        return when (toolName) {
            "inspect_owner_settings" -> {
                val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                val perms = dao.getAiSettingPermissionsSync()
                OwnerSettingRegistry.buildCatalogSnapshot(cfg, perms) to ""
            }
            "set_owner_boolean_setting" -> {
                val key = args.optString("settingKey")
                val enabled = args.optBoolean("enabled", true)
                val log = applyBooleanSettingWithPermissions(originalCommand, key, enabled, aiCfg)
                "${log.status}: ${log.summaryBn}" to log.id
            }
            "scan_all_videos" -> {
                val log = runDomainScan(originalCommand, "VIDEO_CONTENT", aiCfg)
                log.detailsReport to log.id
            }
            "scan_copyright_claims" -> {
                val log = runDomainScan(originalCommand, "COPYRIGHT", aiCfg)
                log.detailsReport to log.id
            }
            "audit_channels_and_verifications" -> {
                val log = runDomainScan(originalCommand, "CHANNEL", aiCfg)
                log.detailsReport to log.id
            }
            "audit_users_activity" -> {
                val log = runDomainScan(originalCommand, "USER", aiCfg)
                log.detailsReport to log.id
            }
            "scan_security_and_malware" -> {
                val log = runDomainScan(originalCommand, "SECURITY_MALWARE", aiCfg)
                log.detailsReport to log.id
            }
            "inspect_all_reports" -> {
                val log = runDomainScan(originalCommand, "REPORT", aiCfg)
                log.detailsReport to log.id
            }
            "generate_ai_activity_report" -> {
                val (reportText, logId) = buildDailyActivityReport(originalCommand)
                reportText to logId
            }
            else -> "Unknown tool: $toolName" to ""
        }
    }

    private suspend fun executeLocalBengaliCommand(
        command: String,
        aiCfg: AiManagementConfigEntity,
        prefixNote: String = ""
    ): AiChatMessageEntity {
        val lower = command.lowercase()
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val perms = dao.getAiSettingPermissionsSync()

        // 1. Inspect settings status (which ON / which OFF / what each does)
        val asksSettingsStatus = (lower.contains("কোন সেটিং") || lower.contains("সেটিংস") || lower.contains("setting")) &&
            (lower.contains("চালু") || lower.contains("বন্ধ") || lower.contains("কাজ") || lower.contains("দেখাও") || lower.contains("status") || lower.contains("which"))
        if (asksSettingsStatus && !lower.contains("করো") && !lower.contains("turn ") && !lower.contains("enable ") && !lower.contains("disable ")) {
            val enabledList = OwnerSettingRegistry.descriptors.filter { it.isBooleanEnabled?.invoke(cfg) == true }
            val disabledList = OwnerSettingRegistry.descriptors.filter { it.isBooleanEnabled?.invoke(cfg) == false }
            val text = buildString {
                append(prefixNote)
                appendLine("✅ চালু থাকা সেটিংস (${enabledList.size}টি):")
                enabledList.forEach { appendLine("• ${it.titleBn} (${it.key}) — ${it.descriptionBn}") }
                appendLine()
                appendLine("⛔ বন্ধ থাকা সেটিংস (${disabledList.size}টি):")
                disabledList.forEach { appendLine("• ${it.titleBn} (${it.key}) — ${it.descriptionBn}") }
                val custom = perms.filter { it.isRegisteredCustom }
                if (custom.isNotEmpty()) {
                    appendLine()
                    appendLine("🧩 নতুন/কাস্টম সেটিংস (${custom.size}টি):")
                    custom.forEach { appendLine("• ${it.titleBn} (${it.settingKey}) = ${it.currentValueText} — ${it.descriptionBn}") }
                }
            }.trim()
            val log = AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = command,
                actionDomain = "SETTINGS",
                actionType = "INSPECT_SETTINGS",
                summaryBn = "Owner Panel-এর সব সেটিংস তালিকা ও অবস্থা প্রদান করা হয়েছে।",
                summaryEn = "Listed all Owner Panel settings and states.",
                detailsReport = text,
                itemsScannedCount = OwnerSettingRegistry.descriptors.size,
                status = "EXECUTED"
            )
            saveAuditLog(log)
            val msg = AiChatMessageEntity(
                id = "aimsg_${UUID.randomUUID().toString().take(8)}",
                sender = "AI",
                message = text,
                executionMode = "LOCAL_POLICY_ENGINE",
                relatedActionLogId = log.id
            )
            dao.insertAiChatMessage(msg)
            return msg
        }

        // 2. Daily comprehensive report
        if (lower.contains("রিপোর্ট") || lower.contains("report") || lower.contains("আজকের সব কার্যক্রম")) {
            val (reportText, logId) = buildDailyActivityReport(command)
            val msg = AiChatMessageEntity(
                id = "aimsg_${UUID.randomUUID().toString().take(8)}",
                sender = "AI",
                message = prefixNote + reportText,
                executionMode = "LOCAL_POLICY_ENGINE",
                relatedActionLogId = logId
            )
            dao.insertAiChatMessage(msg)
            return msg
        }

        // 3. Specific setting commands (examples in prompt + all Owner toggles)
        val isTurnOnIntent = lower.contains("চালু") || lower.contains("অন") || lower.contains("enable") || lower.contains("turn on") || lower.contains("আটকে রাখো")
        val isTurnOffIntent = lower.contains("বন্ধ") || lower.contains("অফ") || lower.contains("disable") || lower.contains("turn off")

        // Check special phrase: "ভিডিওতে অশ্লীলতা থাকলে আপলোড আটকে রাখো"
        if ((lower.contains("অশ্লীল") || lower.contains("obscenity")) && (lower.contains("আটকে") || lower.contains("hold") || lower.contains("বন্ধ রাখো"))) {
            val log = applyBooleanSettingWithPermissions(command, "autoHoldAbusiveUploads", true, aiCfg)
            return emitMsgFromLog(prefixNote, log)
        }

        // Check contextual "এই সেটিংটি বন্ধ করো / চালু করো"
        val matchedDescriptor = OwnerSettingRegistry.findByKeyOrAlias(command)
            ?: if ((lower.contains("এই সেটিং") || lower.contains("this setting")) && lastReferencedSettingKey != null) {
                OwnerSettingRegistry.descriptors.firstOrNull { it.key == lastReferencedSettingKey }
            } else null

        if (matchedDescriptor != null && (isTurnOnIntent || isTurnOffIntent) && matchedDescriptor.applyBoolean != null) {
            val desired = if (isTurnOffIntent && !lower.contains("আটকে")) false else true
            val log = applyBooleanSettingWithPermissions(command, matchedDescriptor.key, desired, aiCfg)
            return emitMsgFromLog(prefixNote, log)
        }

        val matchedCustom = perms.firstOrNull { p ->
            p.isRegisteredCustom && (
                lower.contains(p.settingKey.lowercase()) ||
                    lower.contains(p.titleBn.lowercase()) ||
                    lower.contains(p.titleEn.lowercase())
                )
        }
        if (matchedCustom != null && (isTurnOnIntent || isTurnOffIntent)) {
            val desired = if (isTurnOffIntent && !lower.contains("আটকে")) false else true
            val log = applyBooleanSettingWithPermissions(command, matchedCustom.settingKey, desired, aiCfg)
            return emitMsgFromLog(prefixNote, log)
        }

        // 4. Domain scans
        if (lower.contains("সব ভিডিও") || lower.contains("ভিডিও পরীক্ষা") || lower.contains("অশ্লীল") || lower.contains("গালি") || lower.contains("সহিংস") || lower.contains("scan video")) {
            val log = runDomainScan(command, "VIDEO_CONTENT", aiCfg)
            return emitMsgFromLog(prefixNote, log, includeDetails = true)
        }
        if (lower.contains("কপিরাইট") || lower.contains("copyright")) {
            val log = runDomainScan(command, "COPYRIGHT", aiCfg)
            return emitMsgFromLog(prefixNote, log, includeDetails = true)
        }
        if (lower.contains("অভিযোগ") || lower.contains("রিপোর্ট") || lower.contains("report") || lower.contains("complaint")) {
            val log = runDomainScan(command, "REPORT", aiCfg)
            return emitMsgFromLog(prefixNote, log, includeDetails = true)
        }
        if (lower.contains("চ্যানেল") || lower.contains("ভেরিফিকেশন") || lower.contains("channel")) {
            val log = runDomainScan(command, "CHANNEL", aiCfg)
            return emitMsgFromLog(prefixNote, log, includeDetails = true)
        }
        if (lower.contains("ব্যবহারকারী") || lower.contains("ইউজার") || lower.contains("স্প্যাম") || lower.contains("user")) {
            val log = runDomainScan(command, "USER", aiCfg)
            return emitMsgFromLog(prefixNote, log, includeDetails = true)
        }
        if (lower.contains("ভাইরাস") || lower.contains("নিরাপত্তা") || lower.contains("ফাইল") || lower.contains("লিংক") || lower.contains("security") || lower.contains("virus")) {
            val log = runDomainScan(command, "SECURITY_MALWARE", aiCfg)
            return emitMsgFromLog(prefixNote, log, includeDetails = true)
        }

        // Default full platform multi-domain health summary + instructions
        val helpText = buildString {
            append(prefixNote)
            appendLine("আমি আপনার নির্দেশটি পেয়েছি। YOU DVD Owner Panel-এর সাথে সংযুক্ত সিস্টেমে আমি নিচের কাজগুলো সরাসরি সম্পন্ন করতে পারি:")
            appendLine("• সব ভিডিও পরীক্ষা করো (অশ্লীলতা, গালি, হুমকি ও সহিংসতা)")
            appendLine("• ভিডিওতে অশ্লীলতা থাকলে আপলোড আটকে রাখো")
            appendLine("• চ্যানেল ভেরিফিকেশন চালু করো / বন্ধ করো")
            appendLine("• কপিরাইট যাচাই চালু করো / কপিরাইট পরীক্ষা করো")
            appendLine("• অভিযোগগুলো পরীক্ষা করো")
            appendLine("• কোন সেটিং চালু বা বন্ধ আছে দেখাও")
            appendLine("• আজকের সব কার্যক্রমের রিপোর্ট দাও")
        }.trim()
        val msg = AiChatMessageEntity(
            id = "aimsg_${UUID.randomUUID().toString().take(8)}",
            sender = "AI",
            message = helpText,
            executionMode = "LOCAL_POLICY_ENGINE"
        )
        dao.insertAiChatMessage(msg)
        return msg
    }

    private suspend fun emitMsgFromLog(
        prefixNote: String,
        log: AiActionLogEntity,
        includeDetails: Boolean = false
    ): AiChatMessageEntity {
        val mode = when (log.status) {
            "PENDING_OWNER_APPROVAL" -> "PENDING_APPROVAL"
            else -> "LOCAL_POLICY_ENGINE"
        }
        val body = buildString {
            append(prefixNote)
            append(log.summaryBn)
            if (includeDetails && log.detailsReport.isNotBlank() && log.detailsReport != log.summaryBn) {
                appendLine()
                appendLine()
                append(log.detailsReport.trim())
            }
            if (log.status == "PENDING_OWNER_APPROVAL") {
                appendLine()
                append("⏳ অনুমোদন প্রয়োজন: নিচের 'অনুমোদন দিন' বাটনে চাপ দিলে পরিবর্তনটি কার্যকর হবে।")
            }
        }
        val msg = AiChatMessageEntity(
            id = "aimsg_${UUID.randomUUID().toString().take(8)}",
            sender = "AI",
            message = body,
            executionMode = mode,
            relatedActionLogId = log.id
        )
        dao.insertAiChatMessage(msg)
        return msg
    }

    suspend fun applyBooleanSettingWithPermissions(
        commandPrompt: String,
        settingKey: String,
        enable: Boolean,
        aiCfg: AiManagementConfigEntity
    ): AiActionLogEntity {
        ensureSettingPermissionsInitialized()
        val descriptor = OwnerSettingRegistry.descriptors.firstOrNull { it.key == settingKey }
        if (descriptor == null) {
            val customPerm = dao.getAiSettingPermission(settingKey)?.takeIf { it.isRegisteredCustom }
            if (customPerm == null) {
                val log = AiActionLogEntity(
                    id = "ailog_${UUID.randomUUID().toString().take(8)}",
                    commandPrompt = commandPrompt,
                    actionDomain = "SETTINGS",
                    actionType = "UNKNOWN_SETTING",
                    summaryBn = "অজানা সেটিং '$settingKey' পাওয়া যায়নি।",
                    summaryEn = "Unknown setting '$settingKey'.",
                    status = "FAILED"
                )
                saveAuditLog(log)
                return log
            }
            return applyCustomBooleanSetting(commandPrompt, customPerm, enable, aiCfg)
        }
        if (descriptor.applyBoolean == null) {
            val log = AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = commandPrompt,
                actionDomain = "SETTINGS",
                actionType = "NUMBER_SETTING_UNSUPPORTED",
                summaryBn = "'${descriptor.titleBn}' একটি সংখ্যা-ভিত্তিক সেটিং (Owner Panel থেকে মান পরিবর্তন করুন)।",
                summaryEn = "'${descriptor.titleEn}' is numeric.",
                status = "FAILED"
            )
            saveAuditLog(log)
            return log
        }

        lastReferencedSettingKey = descriptor.key
        val perm = dao.getAiSettingPermission(descriptor.key)
        if (!aiCfg.permManageSettings || (perm != null && !perm.aiAllowedToControl)) {
            val log = AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = commandPrompt,
                actionDomain = "SETTINGS",
                actionType = "TOGGLE_SETTING",
                targetId = descriptor.key,
                targetName = descriptor.titleBn,
                summaryBn = "অনুমতি নেই: মালিক '${descriptor.titleBn}' সেটিংটি AI-কে নিয়ন্ত্রণ করার অনুমতি দেননি।",
                summaryEn = "Permission denied for '${descriptor.titleEn}'.",
                status = "BLOCKED_NO_PERMISSION"
            )
            saveAuditLog(log)
            return log
        }

        val currentCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val prevVal = descriptor.readValue(currentCfg)
        val newVal = if (enable) "ON" else "OFF"

        val needsApproval = (perm?.requiresOwnerApproval ?: descriptor.defaultRequiresApproval) ||
            (aiCfg.requireOwnerApprovalForCritical && descriptor.defaultRequiresApproval)

        if (needsApproval) {
            val log = AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = commandPrompt,
                actionDomain = "SETTINGS",
                actionType = "TOGGLE_SETTING",
                targetId = descriptor.key,
                targetName = descriptor.titleBn,
                summaryBn = "'${descriptor.titleBn}' সেটিংটি $prevVal থেকে $newVal করার জন্য মালিকের অনুমোদন অপেক্ষমাণ।",
                summaryEn = "Pending Owner approval to change '${descriptor.titleEn}' from $prevVal to $newVal.",
                settingKeyChanged = descriptor.key,
                previousValue = prevVal,
                newValue = newVal,
                status = "PENDING_OWNER_APPROVAL"
            )
            saveAuditLog(log)
            return log
        }

        val updatedCfg = descriptor.applyBoolean.invoke(currentCfg, enable)
        dao.upsertPlatformConfig(updatedCfg)
        if (updatedCfg.cloudSyncEnabled) {
            try {
                firebaseBridge?.syncPlatformConfig(updatedCfg)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        dao.upsertAiSettingPermission(
            (perm ?: OwnerSettingRegistry.defaultPermissionEntities(updatedCfg).first { it.settingKey == descriptor.key })
                .copy(currentValueText = newVal, updatedAt = System.currentTimeMillis())
        )

        val log = AiActionLogEntity(
            id = "ailog_${UUID.randomUUID().toString().take(8)}",
            commandPrompt = commandPrompt,
            actionDomain = "SETTINGS",
            actionType = "TOGGLE_SETTING",
            targetId = descriptor.key,
            targetName = descriptor.titleBn,
            summaryBn = "✅ '${descriptor.titleBn}' সেটিংটি সফলভাবে $newVal করা হয়েছে (আগে ছিল: $prevVal)।",
            summaryEn = "'${descriptor.titleEn}' updated to $newVal (was $prevVal).",
            settingKeyChanged = descriptor.key,
            previousValue = prevVal,
            newValue = newVal,
            status = "EXECUTED",
            resolvedAt = System.currentTimeMillis()
        )
        saveAuditLog(log)
        return log
    }

    private suspend fun applyCustomBooleanSetting(
        commandPrompt: String,
        customPerm: AiSettingPermissionEntity,
        enable: Boolean,
        aiCfg: AiManagementConfigEntity
    ): AiActionLogEntity {
        lastReferencedSettingKey = customPerm.settingKey
        if (!aiCfg.permManageSettings || !customPerm.aiAllowedToControl) {
            val log = AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = commandPrompt,
                actionDomain = "SETTINGS",
                actionType = "TOGGLE_SETTING",
                targetId = customPerm.settingKey,
                targetName = customPerm.titleBn,
                summaryBn = "অনুমতি নেই: মালিক '${customPerm.titleBn}' সেটিংটি AI-কে নিয়ন্ত্রণ করার অনুমতি দেননি।",
                summaryEn = "Permission denied for custom setting '${customPerm.titleEn}'.",
                status = "BLOCKED_NO_PERMISSION"
            )
            saveAuditLog(log)
            return log
        }
        val prevVal = customPerm.currentValueText.ifBlank { "OFF" }
        val newVal = if (enable) "ON" else "OFF"
        if (customPerm.requiresOwnerApproval) {
            val log = AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = commandPrompt,
                actionDomain = "SETTINGS",
                actionType = "TOGGLE_SETTING",
                targetId = customPerm.settingKey,
                targetName = customPerm.titleBn,
                summaryBn = "'${customPerm.titleBn}' কাস্টম সেটিংটি $prevVal থেকে $newVal করার জন্য মালিকের অনুমোদন অপেক্ষমাণ।",
                summaryEn = "Pending Owner approval to change '${customPerm.titleEn}' from $prevVal to $newVal.",
                settingKeyChanged = customPerm.settingKey,
                previousValue = prevVal,
                newValue = newVal,
                status = "PENDING_OWNER_APPROVAL"
            )
            saveAuditLog(log)
            return log
        }
        dao.upsertAiSettingPermission(
            customPerm.copy(currentValueText = newVal, updatedAt = System.currentTimeMillis())
        )
        val log = AiActionLogEntity(
            id = "ailog_${UUID.randomUUID().toString().take(8)}",
            commandPrompt = commandPrompt,
            actionDomain = "SETTINGS",
            actionType = "TOGGLE_SETTING",
            targetId = customPerm.settingKey,
            targetName = customPerm.titleBn,
            summaryBn = "✅ '${customPerm.titleBn}' কাস্টম সেটিংটি সফলভাবে $newVal করা হয়েছে (আগে ছিল: $prevVal)।",
            summaryEn = "Custom setting '${customPerm.titleEn}' updated to $newVal.",
            settingKeyChanged = customPerm.settingKey,
            previousValue = prevVal,
            newValue = newVal,
            status = "EXECUTED",
            resolvedAt = System.currentTimeMillis()
        )
        saveAuditLog(log)
        return log
    }

    suspend fun runDomainScan(
        commandPrompt: String,
        domain: String,
        aiCfg: AiManagementConfigEntity
    ): AiActionLogEntity {
        if (!aiCfg.aiAssistantActive) {
            val paused = AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = commandPrompt,
                actionDomain = domain,
                actionType = "SCAN_$domain",
                summaryBn = "মালিক কর্তৃক AI কার্যক্রম বন্ধ থাকায় স্ক্যান সম্পন্ন করা হয়নি।",
                summaryEn = "AI operations are paused by the Owner.",
                status = "BLOCKED_NO_PERMISSION"
            )
            saveAuditLog(paused)
            return paused
        }

        val hasPermission = when (domain) {
            "VIDEO_CONTENT" -> aiCfg.permModerationVideo
            "COPYRIGHT" -> aiCfg.permCopyrightControl
            "CHANNEL" -> aiCfg.permChannelManagement
            "USER" -> aiCfg.permUserManagement
            "SECURITY_MALWARE" -> aiCfg.permSecurityVirusScan
            "REPORT" -> aiCfg.permReportHandling
            else -> true
        }
        if (!hasPermission) {
            val denied = AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = commandPrompt,
                actionDomain = domain,
                actionType = "SCAN_$domain",
                summaryBn = "অনুমতি বন্ধ: এই বিভাগের ($domain) কাজ করার অনুমতি Owner Panel থেকে বন্ধ করা আছে।",
                summaryEn = "Permission disabled for domain $domain.",
                status = "BLOCKED_NO_PERMISSION"
            )
            saveAuditLog(denied)
            return denied
        }

        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val videos = dao.getAllVideosSync()
        val comments = dao.getAllCommentsSync()
        val reports = dao.getAllReportsSync()
        val channels = dao.getAllChannelsSync()
        val verifications = dao.getAllChannelVerificationsSync()
        val users = dao.getAllUsersSync()

        val outcome = when (domain) {
            "VIDEO_CONTENT" -> ContentAndSecurityScanner.scanAllVideos(videos, comments, cfg.maxUploadSizeMb)
            "COPYRIGHT" -> ContentAndSecurityScanner.scanCopyright(videos, reports)
            "CHANNEL" -> ContentAndSecurityScanner.auditChannels(channels, verifications, reports)
            "USER" -> ContentAndSecurityScanner.auditUsers(users, reports, videos, channels)
            "SECURITY_MALWARE" -> ContentAndSecurityScanner.scanSecurityAndMalware(videos, channels, cfg.maxUploadSizeMb)
            "REPORT" -> ContentAndSecurityScanner.inspectReports(reports)
            else -> ContentAndSecurityScanner.inspectReports(reports)
        }

        if (outcome.findings.isNotEmpty()) {
            dao.upsertAiFindings(outcome.findings)
        }

        val actionType = when (domain) {
            "VIDEO_CONTENT" -> "SCAN_VIDEOS"
            "COPYRIGHT" -> "SCAN_COPYRIGHT"
            "CHANNEL" -> "AUDIT_CHANNELS"
            "USER" -> "AUDIT_USERS"
            "SECURITY_MALWARE" -> "SCAN_SECURITY"
            "REPORT" -> "INSPECT_REPORTS"
            else -> "SCAN_$domain"
        }

        val log = AiActionLogEntity(
            id = "ailog_${UUID.randomUUID().toString().take(8)}",
            commandPrompt = commandPrompt,
            actionDomain = domain,
            actionType = actionType,
            summaryBn = outcome.summaryBn,
            summaryEn = outcome.summaryEn,
            detailsReport = outcome.detailsText,
            itemsScannedCount = outcome.scannedCount,
            issuesDetectedCount = outcome.issuesCount,
            status = "EXECUTED",
            resolvedAt = System.currentTimeMillis()
        )
        saveAuditLog(log)
        return log
    }

    suspend fun requestCriticalFindingAction(
        actingUserId: String,
        finding: AiModerationFindingEntity
    ): Result<AiActionLogEntity> {
        val actor = dao.getUserById(actingUserId)
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("শুধুমাত্র App Owner এই সিদ্ধান্ত নিতে পারবেন।"))
        }
        val aiCfg = dao.getAiConfigSync() ?: AiManagementConfigEntity()
        val actionType = when (finding.domain) {
            "VIDEO_CONTENT", "SECURITY_MALWARE" -> "HOLD_VIDEO"
            "COPYRIGHT" -> "FLAG_COPYRIGHT_VIDEO"
            "CHANNEL" -> if (finding.id.startsWith("find_ch_ver_")) "APPROVE_CHANNEL_VERIFICATION" else "SUSPEND_CHANNEL"
            "USER" -> "BLOCK_USER"
            "REPORT" -> "RESOLVE_REPORT"
            else -> "TAKE_ACTION"
        }
        val log = AiActionLogEntity(
            id = "ailog_${UUID.randomUUID().toString().take(8)}",
            commandPrompt = "Finding action: ${finding.targetTitle}",
            actionDomain = finding.domain,
            actionType = actionType,
            targetId = finding.targetId,
            targetName = finding.targetTitle,
            summaryBn = "'${finding.targetTitle}' এর বিরুদ্ধে ব্যবস্থা (${finding.recommendedAction}) নিতে মালিকের অনুমোদন অপেক্ষমাণ।",
            summaryEn = "Pending Owner approval: ${finding.recommendedAction} on ${finding.targetTitle}",
            detailsReport = finding.evidenceSummary,
            issuesDetectedCount = 1,
            status = if (aiCfg.requireOwnerApprovalForCritical) "PENDING_OWNER_APPROVAL" else "APPROVED_AND_EXECUTED"
        )
        if (!aiCfg.requireOwnerApprovalForCritical) {
            executeApprovedTargetAction(log)
            val done = log.copy(resolvedAt = System.currentTimeMillis())
            saveAuditLog(done)
            dao.upsertAiFinding(finding.copy(resolutionStatus = "RESOLVED_HELD"))
            return Result.success(done)
        }
        saveAuditLog(log)
        dao.upsertAiFinding(finding.copy(resolutionStatus = "PENDING_APPROVAL"))
        return Result.success(log)
    }

    suspend fun approveActionLog(actingUserId: String, logId: String): Result<AiActionLogEntity> {
        val actor = dao.getUserById(actingUserId)
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("শুধুমাত্র App Owner অনুমোদন দিতে পারবেন।"))
        }
        val log = dao.getAiActionLogById(logId)
            ?: return Result.failure(IllegalStateException("অনুমোদন লগ পাওয়া যায়নি।"))
        if (log.status != "PENDING_OWNER_APPROVAL") {
            return Result.success(log)
        }
        executeApprovedTargetAction(log)
        val completed = log.copy(
            status = "APPROVED_AND_EXECUTED",
            resolvedAt = System.currentTimeMillis()
        )
        saveAuditLog(completed)
        return Result.success(completed)
    }

    suspend fun rejectActionLog(actingUserId: String, logId: String): Result<AiActionLogEntity> {
        val actor = dao.getUserById(actingUserId)
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("শুধুমাত্র App Owner বাতিল করতে পারবেন।"))
        }
        val log = dao.getAiActionLogById(logId)
            ?: return Result.failure(IllegalStateException("লগ পাওয়া যায়নি।"))
        val rejected = log.copy(
            status = "REJECTED_BY_OWNER",
            resolvedAt = System.currentTimeMillis()
        )
        saveAuditLog(rejected)
        return Result.success(rejected)
    }

    private suspend fun syncVideoToCloudIfEnabled(videoId: String) {
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (!cfg.cloudSyncEnabled || firebaseBridge == null) return
        val vid = dao.getVideoById(videoId) ?: return
        val ch = dao.getChannelById(vid.channelId)
        try {
            firebaseBridge.syncVideoAndIndex(vid, ch?.name.orEmpty(), emptyList(), "")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private suspend fun executeApprovedTargetAction(log: AiActionLogEntity) {
        val cloudOn = (dao.getPlatformConfigSync() ?: PlatformConfigEntity()).cloudSyncEnabled
        when (log.actionType) {
            "TOGGLE_SETTING" -> {
                val desc = OwnerSettingRegistry.descriptors.firstOrNull { it.key == log.settingKeyChanged }
                val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                if (desc?.applyBoolean != null) {
                    val targetState = log.newValue.equals("ON", ignoreCase = true)
                    val updated = desc.applyBoolean.invoke(cfg, targetState)
                    dao.upsertPlatformConfig(updated)
                    if (updated.cloudSyncEnabled) {
                        try {
                            firebaseBridge?.syncPlatformConfig(updated)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                    dao.getAiSettingPermission(desc.key)?.let { perm ->
                        dao.upsertAiSettingPermission(perm.copy(currentValueText = log.newValue, updatedAt = System.currentTimeMillis()))
                    }
                } else {
                    dao.getAiSettingPermission(log.settingKeyChanged)?.takeIf { it.isRegisteredCustom }?.let { custom ->
                        dao.upsertAiSettingPermission(
                            custom.copy(currentValueText = log.newValue, updatedAt = System.currentTimeMillis())
                        )
                    }
                }
            }
            "HOLD_VIDEO" -> {
                dao.moderateVideo(log.targetId, approved = false, flagged = false)
                syncVideoToCloudIfEnabled(log.targetId)
            }
            "FLAG_COPYRIGHT_VIDEO" -> {
                dao.moderateVideo(log.targetId, approved = false, flagged = true)
                syncVideoToCloudIfEnabled(log.targetId)
            }
            "BLOCK_USER" -> {
                dao.setUserBlocked(log.targetId, true)
            }
            "SUSPEND_CHANNEL" -> {
                dao.getChannelById(log.targetId)?.let { ch ->
                    val updatedCh = ch.copy(isApproved = false)
                    dao.updateChannel(updatedCh)
                    if (cloudOn) {
                        try {
                            firebaseBridge?.syncChannel(updatedCh)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            "APPROVE_CHANNEL_VERIFICATION" -> {
                val ver = dao.getChannelVerification(log.targetId)
                if (ver != null) {
                    dao.upsertChannelVerification(ver.copy(status = ChannelVerificationStatus.VERIFIED, adminNote = "Approved via Owner AI", reviewedAt = System.currentTimeMillis()))
                }
                dao.getChannelById(log.targetId)?.let { ch ->
                    val updatedCh = ch.copy(isVerified = true, verificationStatus = ChannelVerificationStatus.VERIFIED)
                    dao.updateChannel(updatedCh)
                    if (cloudOn) {
                        try {
                            firebaseBridge?.syncChannel(updatedCh)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            "RESOLVE_REPORT" -> {
                dao.getAllReportsSync().firstOrNull { it.id == log.targetId }?.let { rep ->
                    dao.upsertReport(rep.copy(status = ReportStatus.RESOLVED, adminResolution = "Resolved via Owner AI approval"))
                    if (rep.targetType == "VIDEO") {
                        dao.moderateVideo(rep.targetId, approved = false, flagged = rep.isCopyrightClaim)
                        syncVideoToCloudIfEnabled(rep.targetId)
                    }
                }
            }
        }
    }

    private suspend fun buildDailyActivityReport(commandPrompt: String): Pair<String, String> {
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val videos = dao.getAllVideosSync()
        val reports = dao.getAllReportsSync()
        val verifications = dao.getAllChannelVerificationsSync()
        val existingLogs = dao.getAiActionLogsSync()
        val executedCount = existingLogs.count { it.status == "EXECUTED" || it.status == "APPROVED_AND_EXECUTED" }
        val videosScanned = existingLogs.filter { it.actionType == "SCAN_VIDEOS" }.sumOf { it.itemsScannedCount }
        val reportsChecked = existingLogs.filter { it.actionType == "INSPECT_REPORTS" }.sumOf { it.itemsScannedCount }
        val channelsChecked = existingLogs.filter { it.actionType == "AUDIT_CHANNELS" }.sumOf { it.itemsScannedCount }
        val settingsChanged = existingLogs.count { it.settingKeyChanged.isNotBlank() && (it.status == "EXECUTED" || it.status == "APPROVED_AND_EXECUTED") }
        val issuesDetected = existingLogs.sumOf { it.issuesDetectedCount }
        val pendingApprovals = existingLogs.count { it.status == "PENDING_OWNER_APPROVAL" }

        val summaryText = buildString {
            appendLine("📊 YOU DVD Owner AI দৈনিক কার্যক্রম রিপোর্ট")
            appendLine("• মোট AI কাজ সম্পন্ন: $executedCount টি (অনুমোদন অপেক্ষমাণ: $pendingApprovals টি)")
            appendLine("• ভিডিও পরীক্ষা: $videosScanned টি | অভিযোগ যাচাই: $reportsChecked টি | চ্যানেল ভেরিফিকেশন পরীক্ষা: $channelsChecked টি")
            appendLine("• সেটিংস পরিবর্তন: $settingsChanged টি | শনাক্তকৃত সমস্যা: $issuesDetected টি")
            appendLine("• প্ল্যাটফর্ম অবস্থা — মোট ভিডিও: ${videos.size} (সক্রিয়: ${videos.count { it.isApproved }}), খোলা অভিযোগ: ${reports.count { it.status == ReportStatus.OPEN }}, অপেক্ষমাণ ভেরিফিকেশন: ${verifications.count { it.status == ChannelVerificationStatus.PENDING }}")
            append("• নিরাপত্তা সেটিংস — NID ভেরিফিকেশন: ${if (cfg.nidVerificationEnabled) "ON" else "OFF"}, কপিরাইট যাচাই: ${if (cfg.copyrightAutoCheckEnabled) "ON" else "OFF"}, অশ্লীল আপলোড আটকানো: ${if (cfg.autoHoldAbusiveUploads) "ON" else "OFF"}, ফাইল স্ক্যান: ${if (cfg.uploadSecurityScanEnabled) "ON" else "OFF"}")
        }.trim()

        val log = AiActionLogEntity(
            id = "ailog_${UUID.randomUUID().toString().take(8)}",
            commandPrompt = commandPrompt,
            actionDomain = "REPORT",
            actionType = "DAILY_REPORT",
            summaryBn = "আজকের সব কার্যক্রম ও প্ল্যাটফর্মের অবস্থার রিপোর্ট তৈরি করা হয়েছে।",
            summaryEn = "Generated daily Owner Panel & AI activity report.",
            detailsReport = summaryText,
            status = "EXECUTED",
            resolvedAt = System.currentTimeMillis()
        )
        saveAuditLog(log)
        return summaryText to log.id
    }
}
