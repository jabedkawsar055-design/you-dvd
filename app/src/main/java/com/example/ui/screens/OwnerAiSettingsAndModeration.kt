package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.model.AiApiKeyStatus
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun OwnerAiConnectionAndPermissionsSection(
    vm: TuboxViewModel,
    isBn: Boolean,
    aiConfig: AiManagementConfigEntity,
    keyStatus: AiApiKeyStatus,
    platformConfig: PlatformConfigEntity,
    permissions: List<AiSettingPermissionEntity>
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    var showCustomDialog by remember { mutableStateOf(false) }
    var customKey by remember { mutableStateOf("") }
    var customTitleBn by remember { mutableStateOf("") }
    var customTitleEn by remember { mutableStateOf("") }
    var customDescBn by remember { mutableStateOf("") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. OpenAI API Connection & Secure Key Vault
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isBn) "১. OpenAI / ChatGPT API সংযোগ ব্যবস্থা (শুধু Owner)" else "1. OpenAI API Connection (Owner Only)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (keyStatus.hasKey) {
                            "সংরক্ষিত API Key: ${keyStatus.maskedKey} (Android Keystore দ্বারা এনক্রিপ্টেড)"
                        } else {
                            "কোনো API Key সংরক্ষিত নেই — ভবিষ্যতে সংযুক্ত করতে নিচে Key সেভ করুন"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (keyStatus.hasKey) TuboxEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isBn) "OpenAI API সংযোগ চালু/বন্ধ" else "OpenAI API Connection", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (isBn) "বন্ধ থাকলে লোকাল ইঞ্জিনে চলবে; চালু করলে লাইভ ChatGPT API ব্যবহার হবে" else "Turn ON when live OpenAI key is configured",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = aiConfig.apiConnectionEnabled,
                            onCheckedChange = { enabled ->
                                vm.ownerUpdateAiConfig(aiConfig.copy(apiConnectionEnabled = enabled))
                            },
                            modifier = Modifier.testTag("ai_api_connection_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isBn) "AI-এর সব কার্যক্রম চালু/বন্ধ (Kill Switch)" else "AI Operations Master Switch", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (isBn) "মালিক যেকোনো সময় AI-এর কার্যক্রম বন্ধ বা চালু করতে পারবেন" else "Owner can pause all AI execution anytime",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = aiConfig.aiAssistantActive,
                            onCheckedChange = { active ->
                                vm.ownerUpdateAiConfig(aiConfig.copy(aiAssistantActive = active))
                            },
                            modifier = Modifier.testTag("ai_master_kill_switch")
                        )
                    }

                    Text("Model: ${aiConfig.selectedModel}", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini")) { modelName ->
                            FilterChip(
                                selected = aiConfig.selectedModel == modelName,
                                onClick = { vm.ownerUpdateAiConfig(aiConfig.copy(selectedModel = modelName)) },
                                label = { Text(modelName) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text(if (isBn) "নতুন OpenAI API Key লিখুন (sk-...)" else "Enter OpenAI API Key") },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showKey) "Hide API Key" else "Show API Key"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_api_key_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                vm.ownerSaveOpenAiApiKey(apiKeyInput) { apiKeyInput = "" }
                            },
                            enabled = apiKeyInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_save_key_btn")
                        ) {
                            Text(if (isBn) "নিরাপদভাবে সেভ" else "Save Key")
                        }
                        FilledTonalButton(
                            onClick = { vm.ownerTestOpenAiConnection() },
                            enabled = keyStatus.hasKey,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_test_connection_btn")
                        ) {
                            Text(if (isBn) "সংযোগ পরীক্ষা" else "Test API")
                        }
                    }
                    if (keyStatus.hasKey) {
                        OutlinedButton(
                            onClick = { vm.ownerClearOpenAiApiKey() },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "সংরক্ষিত API Key মুছুন" else "Remove Stored API Key")
                        }
                    }
                }
            }
        }

        // 2. Domain Permissions & Admin Panel Rules
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isBn) "২. AI অনুমতি নিয়ন্ত্রণ ও Admin সংযোগ" else "2. AI Domain Permissions & Admin Governance",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    AiPermSwitchRow("গুরুত্বপূর্ণ সিদ্ধান্তে Owner-এর অনুমোদন বাধ্যতামূলক", aiConfig.requireOwnerApprovalForCritical) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(requireOwnerApprovalForCritical = it))
                    }
                    AiPermSwitchRow("Owner Panel সেটিংস পরিচালনা অনুমতি", aiConfig.permManageSettings) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permManageSettings = it))
                    }
                    AiPermSwitchRow("ভিডিও অশ্লীলতা/গালি/সহিংসতা পরীক্ষা", aiConfig.permModerationVideo) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permModerationVideo = it))
                    }
                    AiPermSwitchRow("কপিরাইট যাচাই ও মিল পরীক্ষা", aiConfig.permCopyrightControl) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permCopyrightControl = it))
                    }
                    AiPermSwitchRow("চ্যানেল ভেরিফিকেশন ও নিরাপত্তা অডিট", aiConfig.permChannelManagement) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permChannelManagement = it))
                    }
                    AiPermSwitchRow("ব্যবহারকারী ও স্প্যাম পরীক্ষা", aiConfig.permUserManagement) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permUserManagement = it))
                    }
                    AiPermSwitchRow("ভাইরাস ও ক্ষতিকর ফাইল/লিংক স্ক্যান", aiConfig.permSecurityVirusScan) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permSecurityVirusScan = it))
                    }
                    AiPermSwitchRow("অভিযোগ ও রিপোর্ট পরীক্ষা", aiConfig.permReportHandling) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permReportHandling = it))
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = if (isBn) "গ্রানুলার AI সহকারী অনুমতি (অন/অফ)" else "Granular AI Assistant Permissions (ON/OFF)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = TuboxEmerald
                    )
                    AiPermSwitchRow("১. অ্যাপ স্ট্যাটাস চেক (Check App Status)", aiConfig.permCheckAppStatus) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permCheckAppStatus = it))
                    }
                    AiPermSwitchRow("২. ক্লাউড ও সার্ভার স্ট্যাটাস চেক (Check Cloud Status)", aiConfig.permCheckCloudStatus) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permCheckCloudStatus = it))
                    }
                    AiPermSwitchRow("৩. ডাটাবেজ স্ট্যাটাস দেখা (View Database Status)", aiConfig.permViewDatabaseStatus) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permViewDatabaseStatus = it))
                    }
                    AiPermSwitchRow("৪. সার্চ সিস্টেম ও ইনডেক্স পরীক্ষা (Check Search)", aiConfig.permCheckSearchStatus) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permCheckSearchStatus = it))
                    }
                    AiPermSwitchRow("৫. সার্চ সেটিংস পরিবর্তন (Edit Search Settings)", aiConfig.permEditSearchConfig) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permEditSearchConfig = it))
                    }
                    AiPermSwitchRow("৬. সার্চ রি-ইনডেক্স পরিচালনা (Run Search Re-index)", aiConfig.permRunSearchReindex) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permRunSearchReindex = it))
                    }
                    AiPermSwitchRow("৭. নিরাপদ ক্লাউড/DB সেটিং এডিট (Safe Cloud/DB Edit)", aiConfig.permEditSafeCloudDb) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permEditSafeCloudDb = it))
                    }
                    AiPermSwitchRow("৮. এরর লগ বিশ্লেষণ (Analyze Error Logs)", aiConfig.permAnalyzeErrorLogs) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permAnalyzeErrorLogs = it))
                    }
                    AiPermSwitchRow("৯. বিজ্ঞাপন ও প্রোমো পরিচালনা (Manage Home Promos/Ads)", aiConfig.permManageAds) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permManageAds = it))
                    }
                    AiPermSwitchRow("১০. অ্যাপ ফিচার অন/অফ কন্ট্রোল (Toggle App Features)", aiConfig.permToggleAppFeatures) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(permToggleAppFeatures = it))
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    AiPermSwitchRow("AI Admin Panel পর্যবেক্ষণ করতে পারবে", aiConfig.allowAdminObservation) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(allowAdminObservation = it))
                    }
                    AiPermSwitchRow("Admin অনুমোদিত নির্দিষ্ট AI স্ক্যান চালাতে পারবে", aiConfig.allowAdminDelegatedTasks) {
                        vm.ownerUpdateAiConfig(aiConfig.copy(allowAdminDelegatedTasks = it))
                    }
                    Text(
                        text = "নিরাপত্তা নীতি: পিন, পাসওয়ার্ড, API Key, ইউজার প্রাইভেট তথ্য বা নিজের পারমিশন পরিবর্তনে AI সম্পূর্ণভাবে নিষিদ্ধ। সাধারণ Admin কখনোই AI API Key বা Owner ক্ষমতা দেখতে পারবেন না।",
                        style = MaterialTheme.typography.labelSmall,
                        color = TuboxEmerald
                    )
                }
            }
        }

        // 3. Per-setting Permissions + Future Custom Setting Registration
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "৩. প্রতিটি সেটিংয়ের AI অনুমতি (${permissions.size})" else "3. Per-Setting AI Controls (${permissions.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) "নতুন বা ভবিষ্যৎ সেটিংস যুক্ত করলে AI স্বয়ংক্রিয়ভাবে তা বুঝবে" else "Register new/future settings for AI discovery",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = { showCustomDialog = true },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBn) "নতুন সেটিং" else "Add Setting")
                }
            }
        }

        items(permissions, key = { it.settingKey }) { perm ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${perm.titleBn} (${perm.settingKey})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = perm.currentValueText.ifBlank { "—" },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = perm.descriptionBn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (perm.isRegisteredCustom) {
                        val isCustomOn = perm.currentValueText.equals("ON", ignoreCase = true)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBn) "কাস্টম সেটিং স্ট্যাটাস (ON/OFF)" else "Custom Setting State (ON/OFF)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Switch(
                                checked = isCustomOn,
                                onCheckedChange = { checked ->
                                    vm.ownerToggleCustomSettingValue(perm.settingKey, checked)
                                },
                                modifier = Modifier.testTag("custom_setting_switch_${perm.settingKey}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = perm.aiAllowedToControl,
                                onCheckedChange = { allowed ->
                                    vm.ownerUpdateSettingPermission(perm.settingKey, allowed, perm.requiresOwnerApproval)
                                }
                            )
                            Text(if (isBn) "AI নিয়ন্ত্রণ পারবে" else "AI Allowed", style = MaterialTheme.typography.labelMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = perm.requiresOwnerApproval,
                                onCheckedChange = { reqApproval ->
                                    vm.ownerUpdateSettingPermission(perm.settingKey, perm.aiAllowedToControl, reqApproval)
                                }
                            )
                            Text(if (isBn) "মালিক অনুমোদন লাগবে" else "Needs Approval", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text(if (isBn) "নতুন/ভবিষ্যৎ সেটিং রেজিস্টার করুন" else "Register New Setting for AI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customKey,
                        onValueChange = { customKey = it },
                        label = { Text("Setting Key (e.g. kidsSafetyFilter)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = customTitleBn,
                        onValueChange = { customTitleBn = it },
                        label = { Text("বাংলা নাম") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = customTitleEn,
                        onValueChange = { customTitleEn = it },
                        label = { Text("English Title") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = customDescBn,
                        onValueChange = { customDescBn = it },
                        label = { Text("সেটিংয়ের কাজ ও কার্যক্রম") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerRegisterCustomSettingForAi(
                            settingKey = customKey,
                            titleBn = customTitleBn,
                            titleEn = customTitleEn,
                            descriptionBn = customDescBn,
                            category = "CUSTOM",
                            initialValue = "OFF",
                            aiAllowed = true,
                            requiresApproval = false
                        ) {
                            customKey = ""
                            customTitleBn = ""
                            customTitleEn = ""
                            customDescBn = ""
                            showCustomDialog = false
                        }
                    }
                ) {
                    Text(if (isBn) "যুক্ত করুন" else "Register")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
fun OwnerAiModerationAndApprovalsSection(
    vm: TuboxViewModel,
    isBn: Boolean,
    findings: List<AiModerationFindingEntity>,
    actionLogs: List<AiActionLogEntity>
) {
    val pendingApprovals = remember(actionLogs) {
        actionLogs.filter { it.status == "PENDING_OWNER_APPROVAL" }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(
                text = if (isBn) "সকল নিরাপত্তা ও কনটেন্ট স্ক্যানার (এক-ট্যাপে পরীক্ষা)" else "One-Tap AI Scanners",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            val scanButtons = listOf(
                Triple("VIDEO_CONTENT", "ভিডিও কনটেন্ট ও অশ্লীলতা", Icons.Filled.VideoLibrary),
                Triple("COPYRIGHT", "কপিরাইট মিল যাচাই", Icons.Filled.Copyright),
                Triple("CHANNEL", "চ্যানেল ভেরিফিকেশন", Icons.Filled.VerifiedUser),
                Triple("USER", "ব্যবহারকারী ও স্প্যাম", Icons.Filled.ManageAccounts),
                Triple("SECURITY_MALWARE", "ভাইরাস ও ফাইল স্ক্যান", Icons.Filled.Security),
                Triple("REPORT", "অভিযোগ ও রিপোর্ট", Icons.Filled.Flag)
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                scanButtons.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { (domain, label, icon) ->
                            FilledTonalButton(
                                onClick = { vm.ownerRunAiDomainScan(domain) },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("ai_scan_btn_$domain")
                            ) {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(label, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        if (pendingApprovals.isNotEmpty()) {
            item {
                Text(
                    text = if (isBn) "মালিকের অনুমোদন অপেক্ষমাণ (${pendingApprovals.size})" else "Pending Owner Approvals (${pendingApprovals.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TuboxAmber
                )
            }
            items(pendingApprovals, key = { "pend_${it.id}" }) { log ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = TuboxAmber.copy(alpha = 0.12f)),
                    border = BorderStroke(1.dp, TuboxAmber)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${log.actionDomain} • ${log.actionType}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(log.summaryBn, style = MaterialTheme.typography.bodyMedium)
                        if (log.detailsReport.isNotBlank()) {
                            Text(log.detailsReport, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { vm.ownerApproveAiAction(log.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald, contentColor = Color.White),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("approve_ai_log_${log.id}")
                            ) {
                                Text(if (isBn) "অনুমোদন দিন" else "Approve")
                            }
                            OutlinedButton(
                                onClick = { vm.ownerRejectAiAction(log.id) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("reject_ai_log_${log.id}")
                            ) {
                                Text(if (isBn) "বাতিল করুন" else "Reject")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (isBn) "শনাক্তকৃত সমস্যা ও প্রমাণ (${findings.size})" else "Detected Issues & Evidence (${findings.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (findings.isEmpty()) {
            item {
                Text(
                    text = if (isBn) "উপরের যেকোনো স্ক্যানার বাটনে চাপ দিলে ফলাফল এখানে দেখা যাবে।" else "Run any scanner above to view detailed findings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(findings, key = { it.id }) { finding ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(
                        1.dp,
                        when (finding.severity) {
                            "CRITICAL" -> TuboxCrimson
                            "HIGH" -> TuboxAmber
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "[${finding.severity}] ${finding.categoryLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (finding.severity == "CRITICAL") TuboxCrimson else TuboxAmber
                            )
                            Text(finding.resolutionStatus, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(finding.targetTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(finding.evidenceSummary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "সুপারিশ: ${finding.recommendedAction}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (finding.resolutionStatus == "OPEN") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { vm.ownerTakeActionOnFinding(finding) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(if (isBn) "ব্যবস্থা নিন" else "Take Action")
                                }
                                OutlinedButton(
                                    onClick = { vm.ownerDismissFinding(finding.id) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(if (isBn) "উপেক্ষা করুন" else "Dismiss")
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
private fun AiPermSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
