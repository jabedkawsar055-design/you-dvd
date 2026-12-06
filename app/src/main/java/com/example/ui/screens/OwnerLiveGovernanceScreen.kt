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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LiveGovernanceConfigEntity
import com.example.live.ChannelLiveStatus
import com.example.live.LiveDelegatedPermission
import com.example.live.LiveGovernanceRole
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import kotlin.math.roundToInt

@Composable
fun OwnerLiveGovernanceScreen(
    vm: TuboxViewModel,
    isBn: Boolean
) {
    val gov by vm.liveGovernanceConfig.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val channelPerms by vm.allChannelLivePermissions.collectAsStateWithLifecycle()
    val audits by vm.channelLivePermissionAudits.collectAsStateWithLifecycle()
    val roleAssignments by vm.allLiveRoleAssignments.collectAsStateWithLifecycle()
    val users by vm.allUsers.collectAsStateWithLifecycle()
    val broadcasts by vm.liveBroadcasts.collectAsStateWithLifecycle()

    val permsMap = remember(channelPerms) { channelPerms.associateBy { it.channelId } }
    val activeLives = remember(broadcasts) { broadcasts.filter { it.isActive } }
    var actionNote by remember { mutableStateOf("") }
    var selectedDelegateUserId by remember { mutableStateOf("") }
    var selectedDelegateRole by remember { mutableStateOf(LiveGovernanceRole.LIVE_MODERATOR) }
    val pickedPerms = remember {
        mutableStateListOf(LiveDelegatedPermission.MODERATE_CHAT, LiveDelegatedPermission.VIEW_REPORTS)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_live_governance_screen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                border = BorderStroke(1.dp, OwnerPurpleNeon),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = OwnerCyanNeon)
                        Text(
                            text = if (isBn) "চেয়ারম্যান লাইভ গভার্নেন্স ও অনুমোদন কেন্দ্র" else "Chairman Live Governance & Approval Center",
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                    Text(
                        text = if (isBn) {
                            "চ্যানেল লাইভ অনুমোদন/বাতিল/স্থগিত, সর্বোচ্চ গেস্ট সীমা, এডিট ও মাইক কন্ট্রোল এবং অ্যাডমিন/মডারেটর অনুমতি এখান থেকে নিয়ন্ত্রিত হয়।"
                        } else {
                            "Approve/revoke/suspend channels, set max guests (1..10), gate media/chat/recording controls, and delegate Admin/Moderator roles."
                        },
                        color = OwnerTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Section 10 Global ON/OFF Switches & Max Guests Limit
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                border = BorderStroke(1.dp, OwnerBorderBlue),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "সকল লাইভ ফিচার কন্ট্রোল" else "Global Live Feature Toggles",
                        color = OwnerCyanNeon,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = if (isBn) "সর্বোচ্চ গেস্ট সীমা (Host সহ): ${gov.maxGuestsLimit} জন" else "Max Guests Limit (Incl. Host): ${gov.maxGuestsLimit}",
                        color = OwnerTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = gov.maxGuestsLimit.toFloat(),
                        onValueChange = { next ->
                            vm.ownerUpdateLiveGovernanceConfig(gov.copy(maxGuestsLimit = next.roundToInt().coerceIn(1, 10)))
                        },
                        valueRange = 1f..10f,
                        steps = 8,
                        modifier = Modifier.testTag("owner_live_max_guests_slider")
                    )

                    val switches: List<Triple<String, Boolean, (LiveGovernanceConfigEntity, Boolean) -> LiveGovernanceConfigEntity>> = listOf(
                        Triple(if (isBn) "লাইভ স্ট্রিমিং" else "Live Streaming", gov.liveStreamingEnabled) { c, v -> c.copy(liveStreamingEnabled = v) },
                        Triple(if (isBn) "মাল্টি-গেস্ট লাইভ" else "Multi-Guest Live", gov.multiGuestLiveEnabled) { c, v -> c.copy(multiGuestLiveEnabled = v) },
                        Triple(if (isBn) "নতুন চ্যানেলে ম্যানুয়াল লাইভ অনুমোদন বাধ্যতামূলক" else "Require Explicit Channel Live Approval", gov.requireExplicitChannelLiveApproval) { c, v -> c.copy(requireExplicitChannelLiveApproval = v) },
                        Triple(if (isBn) "লাইভ চ্যাট" else "Live Chat", gov.liveChatEnabled) { c, v -> c.copy(liveChatEnabled = v) },
                        Triple(if (isBn) "ভয়েস ইনপুট" else "Voice Input", gov.voiceInputEnabled) { c, v -> c.copy(voiceInputEnabled = v) },
                        Triple(if (isBn) "লাইভ রেকর্ডিং" else "Live Recording", gov.liveRecordingEnabled) { c, v -> c.copy(liveRecordingEnabled = v) },
                        Triple(if (isBn) "লাইভ শেষে অটো-আপলোড" else "Auto Upload After Live", gov.autoUploadAfterLiveEnabled) { c, v -> c.copy(autoUploadAfterLiveEnabled = v) },
                        Triple(if (isBn) "ডকুমেন্ট / ছবি / ভিডিও শেয়ার" else "Document / Image / Video Sharing", gov.docImageVideoSharingEnabled) { c, v -> c.copy(docImageVideoSharingEnabled = v) },
                        Triple(if (isBn) "ডকুমেন্ট এডিটিং অনুমতি" else "Document Editing Permission", gov.docEditingPermissionEnabled) { c, v -> c.copy(docEditingPermissionEnabled = v) },
                        Triple(if (isBn) "মাইক কন্ট্রোল" else "Mic Control", gov.micControlEnabled) { c, v -> c.copy(micControlEnabled = v) },
                        Triple(if (isBn) "চ্যানেল পাবলিশিং অনুমতি" else "Channel Publishing Permission", gov.channelPublishingPermissionEnabled) { c, v -> c.copy(channelPublishingPermissionEnabled = v) },
                        Triple(if (isBn) "লাইভ চ্যাট মডারেশন" else "Live Chat Moderation", gov.liveChatModerationEnabled) { c, v -> c.copy(liveChatModerationEnabled = v) },
                        Triple(if (isBn) "অ্যাডমিন পারমিশন কন্ট্রোল" else "Admin Permission Control", gov.adminPermissionControlEnabled) { c, v -> c.copy(adminPermissionControlEnabled = v) },
                        Triple(if (isBn) "মডারেটর পারমিশন কন্ট্রোল" else "Moderator Permission Control", gov.moderatorPermissionControlEnabled) { c, v -> c.copy(moderatorPermissionControlEnabled = v) }
                    )
                    switches.forEach { (label, checked, updater) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, color = OwnerTextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Switch(
                                checked = checked,
                                onCheckedChange = { v -> vm.ownerUpdateLiveGovernanceConfig(updater(gov, v)) },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = OwnerGreenActive)
                            )
                        }
                    }
                }
            }
        }

        // Channel Live Permission Approval / Revoke / Suspend
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                border = BorderStroke(1.dp, OwnerBorderBlue),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "চ্যানেল লাইভ অনুমোদন, বাতিল ও স্থগিত (${channels.size})" else "Channel Live Approvals (${channels.size})",
                        color = OwnerCyanNeon,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    OutlinedTextField(
                        value = actionNote,
                        onValueChange = { actionNote = it },
                        label = { Text(if (isBn) "কারণ / নোট (ঐচ্ছিক)" else "Reason / Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    channels.take(15).forEach { ch ->
                        val perm = permsMap[ch.id]
                        val status = ChannelLiveStatus.fromCode(
                            perm?.status ?: if (gov.requireExplicitChannelLiveApproval) ChannelLiveStatus.PENDING.code else ChannelLiveStatus.APPROVED.code
                        )
                        Surface(color = OwnerNavyCardInner, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(ch.name, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        text = if (isBn) status.labelBn else status.labelEn,
                                        color = when (status) {
                                            ChannelLiveStatus.APPROVED -> OwnerGreenActive
                                            ChannelLiveStatus.PENDING -> Color(0xFFF59E0B)
                                            else -> OwnerRedOff
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { vm.ownerSetChannelLivePermission(ch.id, ChannelLiveStatus.APPROVED, actionNote) },
                                        colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("owner_approve_live_${ch.id}")
                                    ) { Text(if (isBn) "Approve" else "Approve", fontSize = 11.sp, color = Color.White) }
                                    Button(
                                        onClick = { vm.ownerSetChannelLivePermission(ch.id, ChannelLiveStatus.REVOKED, actionNote) },
                                        colors = ButtonDefaults.buttonColors(containerColor = OwnerRedOff),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("owner_revoke_live_${ch.id}")
                                    ) { Text(if (isBn) "Revoke" else "Revoke", fontSize = 11.sp, color = Color.White) }
                                    OutlinedButton(
                                        onClick = { vm.ownerSetChannelLivePermission(ch.id, ChannelLiveStatus.SUSPENDED, actionNote) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("owner_suspend_live_${ch.id}")
                                    ) { Text(if (isBn) "Suspend" else "Suspend", fontSize = 11.sp, color = Color(0xFFFBBF24)) }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Admin & Moderator Permission Delegation + Active Live Stop
        item {
            val eligibleUsers = users.filter { !it.isAppOwner }
            Card(
                colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                border = BorderStroke(1.dp, OwnerBorderBlue),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "অ্যাডমিন ও লাইভ মডারেটর অনুমতি বণ্টন" else "Admin & Moderator Delegation",
                        color = OwnerCyanNeon,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(eligibleUsers.take(12), key = { it.id }) { u ->
                            FilterChip(
                                selected = selectedDelegateUserId == u.id,
                                onClick = { selectedDelegateUserId = u.id },
                                label = { Text("${u.displayName} (${if (u.isAdmin) "Admin" else "User"})", fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(LiveGovernanceRole.ADMIN_MEMBER, LiveGovernanceRole.LIVE_MODERATOR).forEach { role ->
                            FilterChip(
                                selected = selectedDelegateRole == role,
                                onClick = { selectedDelegateRole = role },
                                label = { Text(if (isBn) role.labelBn else role.labelEn, fontSize = 11.sp) }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LiveDelegatedPermission.entries, key = { it.code }) { perm ->
                            val on = perm in pickedPerms
                            FilterChip(
                                selected = on,
                                onClick = { if (on) pickedPerms.remove(perm) else pickedPerms.add(perm) },
                                label = { Text(if (isBn) perm.labelBn else perm.labelEn, fontSize = 11.sp) }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (selectedDelegateUserId.isNotBlank()) {
                                vm.ownerAssignLiveRole(
                                    targetUserId = selectedDelegateUserId,
                                    role = selectedDelegateRole,
                                    permissions = pickedPerms.toSet()
                                )
                            }
                        },
                        enabled = selectedDelegateUserId.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = OwnerPurpleNeon),
                        modifier = Modifier.testTag("owner_assign_live_role_btn")
                    ) {
                        Text(if (isBn) "অনুমতি সংরক্ষণ করুন" else "Assign Live Role", color = Color.White)
                    }

                    roleAssignments.forEach { ra ->
                        Surface(color = OwnerNavyCardInner, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${ra.userName} • ${ra.role}", color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(ra.grantedPermissionsCsv, color = OwnerTextMuted, fontSize = 10.sp)
                                }
                                IconButton(onClick = { vm.ownerDeleteLiveRoleAssignment(ra.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove Role", tint = OwnerRedOff)
                                }
                            }
                        }
                    }

                    if (activeLives.isNotEmpty()) {
                        HorizontalDivider(color = OwnerBorderBlue)
                        Text(
                            text = if (isBn) "সক্রিয় লাইভ জরুরি নিয়ন্ত্রণ (${activeLives.size})" else "Active Live Emergency Stop (${activeLives.size})",
                            color = OwnerRedOff,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        activeLives.forEach { live ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${live.channelName}: ${live.title}", color = OwnerTextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Button(
                                    onClick = { vm.adminStopLiveBroadcast(live.id, actionNote.ifBlank { "Stopped by Chairman" }) },
                                    colors = ButtonDefaults.buttonColors(containerColor = OwnerRedOff),
                                    modifier = Modifier.testTag("owner_stop_live_${live.id}")
                                ) { Text(if (isBn) "Stop Live" else "Stop", fontSize = 11.sp, color = Color.White) }
                            }
                        }
                    }
                }
            }
        }

        // Audit Trail
        if (audits.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                    border = BorderStroke(1.dp, OwnerBorderBlue),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isBn) "অনুমোদন ও নীতিমালার অডিট লগ (${audits.size})" else "Live Governance Audit Log (${audits.size})",
                            color = OwnerCyanNeon,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        audits.take(10).forEach { log ->
                            Text(
                                text = "• [${log.action}] ${log.channelName}: ${log.previousStatus} → ${log.newStatus} (${log.note})",
                                color = OwnerTextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
