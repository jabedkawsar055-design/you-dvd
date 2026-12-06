package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AiActionLogEntity
import com.example.data.local.AiChatMessageEntity
import com.example.ui.components.MetricStatCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerChatGptAiHub(
    vm: TuboxViewModel,
    isBn: Boolean
) {
    val aiConfig by vm.aiConfig.collectAsStateWithLifecycle()
    val keyStatus by vm.aiApiKeyStatus.collectAsStateWithLifecycle()
    val aiBusy by vm.aiBusy.collectAsStateWithLifecycle()
    val chatMessages by vm.aiChatMessages.collectAsStateWithLifecycle()
    val actionLogs by vm.aiActionLogs.collectAsStateWithLifecycle()
    val reportSummary by vm.aiReportSummary.collectAsStateWithLifecycle()
    val permissions by vm.aiSettingPermissions.collectAsStateWithLifecycle()
    val findings by vm.aiFindings.collectAsStateWithLifecycle()
    val platformConfig by vm.platformConfig.collectAsStateWithLifecycle()

    var subTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_chatgpt_ai_hub"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // AI Status Banner
        Card(
            colors = CardDefaults.cardColors(
                containerColor = when {
                    !aiConfig.aiAssistantActive -> TuboxCrimson.copy(alpha = 0.12f)
                    aiConfig.apiConnectionEnabled && keyStatus.hasKey -> TuboxEmerald.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                }
            ),
            border = BorderStroke(
                1.dp,
                when {
                    !aiConfig.aiAssistantActive -> TuboxCrimson
                    aiConfig.apiConnectionEnabled && keyStatus.hasKey -> TuboxEmerald
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                }
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SmartToy,
                    contentDescription = "ChatGPT AI",
                    tint = when {
                        !aiConfig.aiAssistantActive -> TuboxCrimson
                        aiConfig.apiConnectionEnabled && keyStatus.hasKey -> TuboxEmerald
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "ChatGPT AI সম্পূর্ণ পরিচালনা ব্যবস্থা" else "ChatGPT AI Owner Control System",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = aiConfig.lastStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (aiBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = when {
                                !aiConfig.aiAssistantActive -> if (isBn) "বন্ধ" else "PAUSED"
                                aiConfig.apiConnectionEnabled && keyStatus.hasKey -> "LIVE API"
                                else -> if (isBn) "স্ট্যান্ডবাই" else "STANDBY"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Sub-navigation Pills
        val subTabs = listOf(
            if (isBn) "বাংলা নির্দেশ চ্যাট" else "AI Chat",
            if (isBn) "সংযোগ ও অনুমতি" else "API & Permissions",
            if (isBn) "স্ক্যান ও অনুমোদন" else "Scans & Approvals",
            if (isBn) "AI রিপোর্ট" else "AI Reports"
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(subTabs.size) { index ->
                FilterChip(
                    selected = subTab == index,
                    onClick = { subTab = index },
                    label = {
                        val badge = if (index == 2 && reportSummary.pendingApprovalsCount > 0) {
                            " (${reportSummary.pendingApprovalsCount})"
                        } else ""
                        Text("${subTabs[index]}$badge")
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("ai_subtab_$index")
                )
            }
        }

        when (subTab) {
            0 -> OwnerAiChatSection(
                vm = vm,
                isBn = isBn,
                aiBusy = aiBusy,
                chatMessages = chatMessages,
                actionLogs = actionLogs
            )

            1 -> OwnerAiConnectionAndPermissionsSection(
                vm = vm,
                isBn = isBn,
                aiConfig = aiConfig,
                keyStatus = keyStatus,
                platformConfig = platformConfig,
                permissions = permissions
            )

            2 -> OwnerAiModerationAndApprovalsSection(
                vm = vm,
                isBn = isBn,
                findings = findings,
                actionLogs = actionLogs
            )

            3 -> OwnerAiReportsSection(
                isBn = isBn,
                summary = reportSummary,
                logs = actionLogs
            )
        }
    }
}

@Composable
private fun OwnerAiChatSection(
    vm: TuboxViewModel,
    isBn: Boolean,
    aiBusy: Boolean,
    chatMessages: List<AiChatMessageEntity>,
    actionLogs: List<AiActionLogEntity>
) {
    var commandInput by remember { mutableStateOf("") }
    val pendingLogMap = remember(actionLogs) { actionLogs.associateBy { it.id } }

    val quickCommands = listOf(
        "সব ভিডিও পরীক্ষা করো",
        "ভিডিওতে অশ্লীলতা থাকলে আপলোড আটকে রাখো",
        "চ্যানেল ভেরিফিকেশন চালু করো",
        "কপিরাইট যাচাই চালু করো",
        "অভিযোগগুলো পরীক্ষা করো",
        "কোন সেটিং চালু বা বন্ধ আছে দেখাও",
        "আজকের সব কার্যক্রমের রিপোর্ট দাও"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (isBn) "দ্রুত বাংলা নির্দেশ (ট্যাপ করুন):" else "Quick Bengali Commands:",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(quickCommands) { suggestion ->
                AssistChip(
                    onClick = { vm.ownerSendAiCommand(suggestion) },
                    label = { Text(suggestion, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("ai_quick_cmd_${suggestion.hashCode()}")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = { commandInput = it },
                label = { Text(if (isBn) "বাংলা বা ইংরেজিতে AI-কে নির্দেশ লিখুন..." else "Write Owner AI instruction...") },
                placeholder = { Text("যেমন: সব ভিডিও পরীক্ষা করো") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_command_input"),
                maxLines = 3
            )
            Button(
                onClick = {
                    val cmd = commandInput.trim()
                    if (cmd.isNotBlank()) {
                        vm.ownerSendAiCommand(cmd) { commandInput = "" }
                    }
                },
                enabled = !aiBusy && commandInput.isNotBlank(),
                modifier = Modifier
                    .defaultMinSize(minWidth = 56.dp, minHeight = 52.dp)
                    .testTag("ai_send_command_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = if (isBn) "পাঠান" else "Send")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isBn) "AI নির্দেশনা ও কার্যক্রমের চ্যাট (${chatMessages.size})" else "AI Command History (${chatMessages.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            if (chatMessages.isNotEmpty()) {
                TextButton(onClick = { vm.ownerClearAiChat() }) {
                    Text(if (isBn) "চ্যাট পরিষ্কার" else "Clear Chat")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (chatMessages.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "ChatGPT AI Owner Panel প্রস্তুত",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "উপরে বাংলায় যেকোনো নির্দেশ লিখুন বা দ্রুত নির্দেশ চিপে ট্যাপ করুন। অনুমতি অনুযায়ী AI সেটিংস পরিবর্তন, ভিডিও/কপিরাইট/চ্যানেল/ইউজার/ভাইরাস/অভিযোগ পরীক্ষা ও রিপোর্ট তৈরি করবে।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(chatMessages.reversed(), key = { it.id }) { msg ->
                    val isOwner = msg.sender == "OWNER"
                    val linkedLog = msg.relatedActionLogId.takeIf { it.isNotBlank() }?.let { pendingLogMap[it] }
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isOwner) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isOwner) "অ্যাপ মালিক (আপনি)" else "TUBOX ChatGPT AI",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOwner) MaterialTheme.colorScheme.primary else TuboxEmerald
                                )
                                Text(
                                    text = when (msg.executionMode) {
                                        "OPENAI_LIVE" -> "OpenAI Live"
                                        "PENDING_APPROVAL" -> "অনুমোদন অপেক্ষমাণ"
                                        "PAUSED" -> "বন্ধ"
                                        else -> "লোকাল ইঞ্জিন"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = msg.message,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (linkedLog?.status == "PENDING_OWNER_APPROVAL") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { vm.ownerApproveAiAction(linkedLog.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald, contentColor = Color.White),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(if (isBn) "অনুমোদন দিন" else "Approve")
                                    }
                                    OutlinedButton(
                                        onClick = { vm.ownerRejectAiAction(linkedLog.id) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(if (isBn) "বাতিল করুন" else "Reject")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerAiReportsSection(
    isBn: Boolean,
    summary: com.example.model.AiReportSummary,
    logs: List<AiActionLogEntity>
) {
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(
                text = if (isBn) "AI কার্যক্রমের সার্বিক রিপোর্ট" else "AI Operations Report",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard(
                    title = if (isBn) "মোট AI কাজ" else "Total Actions",
                    value = "${summary.totalActionsExecuted}",
                    icon = Icons.Filled.AutoAwesome,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = if (isBn) "ভিডিও পরীক্ষা" else "Videos Checked",
                    value = "${summary.videosScannedCount}",
                    icon = Icons.Filled.VideoLibrary,
                    accentColor = TuboxViolet,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard(
                    title = if (isBn) "অভিযোগ যাচাই" else "Reports Checked",
                    value = "${summary.reportsReviewedCount}",
                    icon = Icons.Filled.Flag,
                    accentColor = TuboxAmber,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = if (isBn) "চ্যানেল ভেরিফিকেশন" else "Channels Audited",
                    value = "${summary.channelsAuditedCount}",
                    icon = Icons.Filled.VerifiedUser,
                    accentColor = TuboxEmerald,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard(
                    title = if (isBn) "সেটিংস পরিবর্তন" else "Settings Changed",
                    value = "${summary.settingsChangedCount}",
                    icon = Icons.Filled.Tune,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    title = if (isBn) "সমস্যা শনাক্ত" else "Issues Detected",
                    value = "${summary.issuesDetectedCount}",
                    icon = Icons.Filled.Warning,
                    accentColor = TuboxCrimson,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = TuboxAmber.copy(alpha = 0.14f)),
                border = BorderStroke(1.dp, TuboxAmber)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isBn) "মালিকের অনুমোদন অপেক্ষমাণ কাজ" else "Pending Owner Approvals",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${summary.pendingApprovalsCount}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TuboxAmber
                    )
                }
            }
        }
        item {
            Text(
                text = if (isBn) "AI-এর সব পরিবর্তনের ইতিহাস (${logs.size})" else "AI Action History (${logs.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (logs.isEmpty()) {
            item {
                Text(
                    text = if (isBn) "এখনও কোনো AI কার্যক্রম পরিচালিত হয়নি।" else "No AI action logs yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(logs, key = { it.id }) { log ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${log.actionDomain} • ${log.actionType}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = log.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = when (log.status) {
                                    "EXECUTED", "APPROVED_AND_EXECUTED" -> TuboxEmerald
                                    "PENDING_OWNER_APPROVAL" -> TuboxAmber
                                    else -> TuboxCrimson
                                }
                            )
                        }
                        Text(log.summaryBn, style = MaterialTheme.typography.bodyMedium)
                        if (log.settingKeyChanged.isNotBlank()) {
                            Text(
                                text = "সেটিং: ${log.settingKeyChanged} (${log.previousValue} → ${log.newValue})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${fmt.format(Date(log.createdAt))} • অনুরোধ: ${log.requestedByRole}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
