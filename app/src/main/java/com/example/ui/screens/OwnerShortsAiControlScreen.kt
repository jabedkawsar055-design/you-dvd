package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.OwnerSettingRegistry
import com.example.data.local.*
import com.example.localization.OwnerShortsUiStrings
import com.example.ui.theme.*

/**
 * PART 6, PART 7, PART 8, PART 9 ও PART 13:
 * AI Assistant Control — ১৮টি AI কাজের ক্ষমতা, Green Tick (✓) / Red Cross (✕) অনুমতি ম্যাট্রিক্স
 * এবং AI Recommendation Owner Approval Queue (Approve / Reject / Edit & Approve)।
 */
@Composable
fun OwnerShortsAiControlPage(
    config: ShortsSystemConfigEntity,
    aiPermissions: List<AiSettingPermissionEntity>,
    recommendations: List<ShortsAiRecommendationEntity>,
    auditLogs: List<ShortsManagementAuditLogEntity>,
    isBn: Boolean,
    strings: OwnerShortsUiStrings,
    onToggleAiPermission: (String, Boolean) -> Unit,
    onTriggerAiAnalysis: () -> Unit,
    onReviewRecommendation: (String, String, Int?, String) -> Unit
) {
    val permByKey = remember(aiPermissions) { aiPermissions.associateBy { it.settingKey } }
    val shortsAiPerms = remember(permByKey) {
        OwnerSettingRegistry.shortsAiControlPermissions.map { def -> permByKey[def.settingKey] ?: def }
    }
    var editingRec by remember { mutableStateOf<ShortsAiRecommendationEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("shorts_ai_control_page"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + Run AI Analysis CTA
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth(), borderColor = OwnerCyanNeon.copy(alpha = 0.6f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "AI শর্টস ও বিজ্ঞাপন সহকারী নিয়ন্ত্রণ" else "AI Assistant Control (Shorts & Ads)",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = strings.aiBlockedMsg,
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = onTriggerAiAnalysis,
                        colors = ButtonDefaults.buttonColors(containerColor = OwnerPurpleNeon),
                        modifier = Modifier.testTag("run_ai_shorts_analysis_btn")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isBn) "AI বিশ্লেষণ" else "Run AI", fontSize = 12.sp)
                    }
                }
            }
        }

        // PART 9: AI Recommendation & Owner Approval Queue
        item {
            Text(
                text = if (isBn) "AI প্রস্তাব ও মালিক অনুমোদন (${recommendations.size})" else "AI Recommendations & Owner Approval (${recommendations.size})",
                color = OwnerTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
        if (recommendations.isEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isBn) "এখনো কোনো AI প্রস্তাব নেই। 'AI বিশ্লেষণ' বাটনে ট্যাপ করলে শর্টস, বিজ্ঞাপন ও চ্যানেল অ্যানালিটিক্স অনুযায়ী প্রস্তাব তৈরি হবে।"
                        else "No AI recommendations yet. Tap 'Run AI' to analyze Ads Library, Channels, and Shorts.",
                        color = OwnerTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            items(recommendations, key = { it.id }) { rec ->
                val isPending = rec.status == "PENDING"
                OwnerGlowCard(
                    modifier = Modifier.fillMaxWidth().testTag("ai_rec_card_${rec.id}"),
                    borderColor = when (rec.status) {
                        "APPROVED", "EDITED_APPROVED" -> OwnerGreenActive
                        "REJECTED" -> OwnerRedOff
                        else -> OwnerCyanNeon.copy(alpha = 0.7f)
                    }
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isBn) rec.titleBn else rec.titleEn,
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = when (rec.status) {
                                "APPROVED", "EDITED_APPROVED" -> OwnerGreenActive
                                "REJECTED" -> OwnerRedOff
                                else -> OwnerBlueNeon
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(rec.status, color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                    Text(if (isBn) rec.rationaleBn else rec.rationaleEn, color = OwnerTextMuted, fontSize = 12.sp)
                    if (rec.targetChannelName.isNotBlank() || rec.adName.isNotBlank()) {
                        Text(
                            text = listOfNotNull(
                                rec.adName.takeIf { it.isNotBlank() }?.let { "Ad: $it" },
                                rec.targetChannelName.takeIf { it.isNotBlank() }?.let { "Channel: $it" },
                                "${rec.recommendedCountry} • Every ${rec.recommendedFrequency} Shorts"
                            ).joinToString(" | "),
                            color = OwnerCyanNeon,
                            fontSize = 11.sp
                        )
                    }
                    if (rec.ownerEditedNote.isNotBlank()) {
                        Text("Owner Note: ${rec.ownerEditedNote}", color = OwnerGreenActive, fontSize = 11.sp)
                    }
                    if (isPending) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onReviewRecommendation(rec.id, "APPROVE", null, "") },
                                colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive),
                                modifier = Modifier.testTag("ai_rec_approve_${rec.id}")
                            ) { Text(strings.approveBtn, fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { editingRec = rec },
                                modifier = Modifier.testTag("ai_rec_edit_approve_${rec.id}")
                            ) { Text(strings.editAndApproveBtn, fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { onReviewRecommendation(rec.id, "REJECT", null, "") },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = OwnerRedOff),
                                modifier = Modifier.testTag("ai_rec_reject_${rec.id}")
                            ) { Text(strings.rejectBtn, fontSize = 11.sp) }
                        }
                    }
                }
            }
        }

        // PART 7 & PART 8: Granular AI Permission Matrix (3-tier Green Tick / Red Cross)
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isBn) "AI অনুমতি ও ৩-স্তরের নিয়ন্ত্রণ (Green ✓ / Red ✕)" else "AI Permissions & 3-Tier Control (Green ✓ / Red ✕)",
                color = OwnerTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
        items(shortsAiPerms, key = { it.settingKey }) { perm ->
            val ownerFeatureOn = config.isOwnerFeatureEnabledForSettingKey(perm.settingKey)
            val effectiveAllowed = perm.aiAllowedToControl && ownerFeatureOn
            OwnerGlowCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (effectiveAllowed) OwnerGreenActive.copy(alpha = 0.5f) else OwnerRedOff.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OwnerAiTickBadge(allowed = effectiveAllowed)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isBn) perm.titleBn else perm.titleEn,
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = if (!ownerFeatureOn) {
                                if (isBn) "মূল ফিচার মালিক কর্তৃক বন্ধ (✕) — AI ব্যবহার নিষিদ্ধ"
                                else "Owner feature disabled (✕) — AI automatically blocked"
                            } else if (isBn) perm.descriptionBn else perm.descriptionEn,
                            color = if (!ownerFeatureOn) OwnerRedOff else OwnerTextMuted,
                            fontSize = 11.sp
                        )
                    }
                    OwnerPillSwitch(
                        checked = perm.aiAllowedToControl,
                        onCheckedChange = { onToggleAiPermission(perm.settingKey, it) },
                        onText = "✓",
                        offText = "✕",
                        tag = "ai_perm_toggle_${perm.settingKey}"
                    )
                }
            }
        }

        // Security & Blocked AI Attempt Logs
        item {
            Spacer(Modifier.height(4.dp))
            Text(strings.securityAuditTitle, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        items(auditLogs.take(15), key = { it.id }) { log ->
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${log.actorRole} • ${log.actionType}", color = OwnerCyanNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(formatRelativeTimeOwner(log.timestampMs, isBn), color = OwnerTextMuted, fontSize = 11.sp)
                }
                Text(if (isBn) log.summaryBn else log.summaryEn, color = OwnerTextPrimary, fontSize = 12.sp)
            }
        }
    }

    editingRec?.let { rec ->
        var freqText by remember(rec.id) { mutableStateOf(rec.recommendedFrequency.toString()) }
        var noteText by remember(rec.id) { mutableStateOf(rec.ownerEditedNote) }
        AlertDialog(
            onDismissRequest = { editingRec = null },
            title = { Text(strings.editAndApproveBtn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isBn) rec.titleBn else rec.titleEn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    OutlinedTextField(
                        value = freqText,
                        onValueChange = { freqText = it.filter(Char::isDigit) },
                        label = { Text(if (isBn) "প্রতি N শর্টস পর বিজ্ঞাপন" else "Frequency (Every N Shorts)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text(if (isBn) "মালিকের নোট" else "Owner Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReviewRecommendation(rec.id, "EDIT_APPROVE", freqText.toIntOrNull(), noteText)
                    editingRec = null
                }) { Text(strings.approveBtn) }
            },
            dismissButton = {
                TextButton(onClick = { editingRec = null }) { Text(strings.cancelBtn) }
            }
        )
    }
}
