package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelLivePermissionEntity
import com.example.data.local.LiveBroadcastEntity
import com.example.data.local.LiveChatModerationEntity
import com.example.data.local.LiveGovernanceConfigEntity
import com.example.data.local.LiveJointPublishConsentEntity
import com.example.data.local.LiveParticipantEntity
import com.example.data.local.LivePreSettingsEntity
import com.example.data.local.LiveRecordingPublishJobEntity
import com.example.data.local.LiveSharedMediaEntity
import com.example.live.ChannelLiveStatus
import com.example.live.JointPublishConsentStatus
import com.example.live.LiveParticipantRole
import com.example.live.LivePreSettingsHelper
import com.example.live.LiveRecordingPublishStatus
import com.example.live.LiveVoiceLanguageCatalog
import com.example.ui.components.CameraLivePreview

private val SetupPurple = Color(0xFF6D1BFA)
private val SetupGreen = Color(0xFF10B981)
private val SetupRed = Color(0xFFEF4444)

@Composable
fun LivePreSettingsDialog(
    myChannel: ChannelEntity,
    currentPre: LivePreSettingsEntity?,
    governance: LiveGovernanceConfigEntity,
    hasCamPerm: Boolean,
    hasMicPerm: Boolean,
    isBn: Boolean,
    isAppOwner: Boolean = false,
    onRequestCamMicPerm: () -> Unit,
    onSave: (LivePreSettingsEntity) -> Unit,
    onStartLiveWithSaved: (LivePreSettingsEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(currentPre, myChannel.id) { mutableStateOf(currentPre?.title ?: "${myChannel.name} Live") }
    var description by remember(currentPre) { mutableStateOf(currentPre?.description ?: "") }
    var hashtags by remember(currentPre) { mutableStateOf(currentPre?.hashtags ?: "#YOUDVD #Live") }
    var tags by remember(currentPre) { mutableStateOf(currentPre?.tags ?: "live,discussion") }
    var category by remember(currentPre, myChannel.id) { mutableStateOf(currentPre?.category ?: myChannel.category.ifBlank { "Tech" }) }
    var thumbnailUri by remember(currentPre) { mutableStateOf(currentPre?.thumbnailUri ?: "") }
    val voiceLangAllowed = com.example.live.CompleteLivePermissionMatrix.isVoiceLanguageAllowed(governance, null, isAppOwner)
    var voiceLang by remember(currentPre, governance.defaultVoiceLanguageCode) {
        mutableStateOf(
            currentPre?.voiceLanguageCode?.takeIf { it.isNotBlank() }
                ?: governance.defaultVoiceLanguageCode.ifBlank { "bn-BD" }
        )
    }
    var maxParticipants by remember(currentPre, governance.maxGuestsLimit) {
        mutableIntStateOf((currentPre?.maxParticipants ?: governance.maxGuestsLimit).coerceIn(1, governance.maxGuestsLimit.coerceIn(1, 10)))
    }
    var liveChatEnabled by remember(currentPre) { mutableStateOf(currentPre?.liveChatEnabled ?: true) }
    var autoPublish by remember(currentPre) { mutableStateOf(currentPre?.autoPublishAfterLive ?: true) }
    var showCamTest by remember { mutableStateOf(false) }

    val thumbPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) thumbnailUri = uri.toString()
    }

    fun buildEntity() = LivePreSettingsEntity(
        channelId = myChannel.id,
        ownerUserId = myChannel.ownerUserId,
        title = title.trim(),
        description = description.trim(),
        hashtags = hashtags.trim(),
        tags = tags.trim(),
        category = category.trim().ifBlank { "Tech" },
        thumbnailUri = thumbnailUri,
        maxParticipants = maxParticipants,
        voiceLanguageCode = voiceLang,
        liveChatEnabled = liveChatEnabled,
        autoPublishAfterLive = autoPublish,
        updatedAtMs = System.currentTimeMillis()
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Tune, contentDescription = null, tint = SetupPurple)
                Text(
                    text = if (isBn) "প্রি-লাইভ ও ভিডিও সেটিংস" else "Pre-Live & Video Setup",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(
                        color = Color(0xFFF3EEFF),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (isBn) "ক্যামেরা ও মাইক্রোফোন প্রি-ফ্লাইট টেস্ট" else "Camera & Mic Pre-Flight Test",
                                fontWeight = FontWeight.Bold,
                                color = SetupPurple,
                                fontSize = 12.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                AssistChip(
                                    onClick = onRequestCamMicPerm,
                                    label = { Text(if (hasCamPerm) "Camera ✔" else "Allow Cam", fontSize = 11.sp) }
                                )
                                AssistChip(
                                    onClick = onRequestCamMicPerm,
                                    label = { Text(if (hasMicPerm) "Mic ✔" else "Allow Mic", fontSize = 11.sp) }
                                )
                                TextButton(onClick = {
                                    if (!hasCamPerm) onRequestCamMicPerm() else showCamTest = !showCamTest
                                }) {
                                    Text(if (showCamTest) "Hide Preview" else if (isBn) "ক্যামেরা টেস্ট" else "Test Cam", fontSize = 11.sp)
                                }
                            }
                            if (showCamTest && hasCamPerm) {
                                Box(modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(8.dp))) {
                                    CameraLivePreview(modifier = Modifier.fillMaxSize(), useFrontCamera = true)
                                }
                            }
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (thumbnailUri.isNotBlank()) {
                            AsyncImage(
                                model = thumbnailUri,
                                contentDescription = "Live Thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp, 42.dp).clip(RoundedCornerShape(8.dp))
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("prelive_pick_thumbnail_btn")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "থাম্বনেইল নির্বাচন" else "Pick Thumbnail", fontSize = 12.sp)
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isBn) "লাইভ/ভিডিও শিরোনাম" else "Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("prelive_title_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(if (isBn) "বিবরণ (Description)" else "Description") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("prelive_desc_input")
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = hashtags,
                            onValueChange = { hashtags = it },
                            label = { Text(if (isBn) "হ্যাশট্যাগ" else "Hashtags") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("prelive_hashtags_input")
                        )
                        OutlinedTextField(
                            value = tags,
                            onValueChange = { tags = it },
                            label = { Text(if (isBn) "ট্যাগ" else "Tags") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("prelive_tags_input")
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text(if (isBn) "ক্যাটাগরি" else "Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text(
                        text = if (isBn) "ভয়েস ইনপুট ভাষা" else "Voice Input Language",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    if (!voiceLangAllowed) {
                        Text(
                            text = if (isBn) "ভাষা পরিবর্তন মালিক দ্বারা সীমাবদ্ধ (ডিফল্ট: ${governance.defaultVoiceLanguageCode})" else "Language selection restricted by Owner",
                            fontSize = 11.sp,
                            color = SetupRed
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LiveVoiceLanguageCatalog.supported, key = { it.bcp47Code }) { opt ->
                            FilterChip(
                                selected = voiceLang == opt.bcp47Code,
                                enabled = voiceLangAllowed,
                                onClick = { voiceLang = opt.bcp47Code },
                                label = { Text(if (isBn) opt.labelBn else opt.labelEn, fontSize = 11.sp) }
                            )
                        }
                    }
                }
                item {
                    val maxAllowed = governance.maxGuestsLimit.coerceIn(1, 10)
                    Text(
                        text = if (isBn) "সর্বোচ্চ গেস্ট/অংশগ্রহণকারী: $maxParticipants / $maxAllowed জন" else "Guest Limit: $maxParticipants / $maxAllowed",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                    if (maxAllowed > 1) {
                        Slider(
                            value = maxParticipants.toFloat(),
                            onValueChange = { maxParticipants = it.toInt().coerceIn(1, maxAllowed) },
                            valueRange = 1f..maxAllowed.toFloat(),
                            steps = (maxAllowed - 2).coerceAtLeast(0)
                        )
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isBn) "লাইভ চ্যাট চালু" else "Enable Live Chat", modifier = Modifier.weight(1f), fontSize = 13.sp)
                        Switch(checked = liveChatEnabled, onCheckedChange = { liveChatEnabled = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isBn) "লাইভ শেষে অটো-পাবলিশ" else "Auto-Publish After Live", modifier = Modifier.weight(1f), fontSize = 13.sp)
                        Switch(checked = autoPublish, onCheckedChange = { autoPublish = it })
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onSave(buildEntity()) },
                    modifier = Modifier.testTag("prelive_save_btn")
                ) {
                    Text(if (isBn) "সংরক্ষণ" else "Save")
                }
                Button(
                    onClick = { onStartLiveWithSaved(buildEntity()) },
                    colors = ButtonDefaults.buttonColors(containerColor = SetupPurple),
                    modifier = Modifier.testTag("prelive_save_and_go_live_btn")
                ) {
                    Text(if (isBn) "Start Live" else "Go Live", color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বন্ধ করুন" else "Close") }
        }
    )
}

@Composable
fun LivePermissionsAndMembersDialog(
    myChannel: ChannelEntity?,
    channelPermission: ChannelLivePermissionEntity?,
    effectiveStatus: ChannelLiveStatus,
    activeBroadcast: LiveBroadcastEntity?,
    participants: List<LiveParticipantEntity>,
    sharedMedia: LiveSharedMediaEntity?,
    jointConsents: List<LiveJointPublishConsentEntity>,
    blockedChatUsers: List<LiveChatModerationEntity>,
    latestPublishJob: LiveRecordingPublishJobEntity?,
    isHostOrModerator: Boolean,
    canBlockUser: Boolean = true,
    canRetryUpload: Boolean = true,
    canRequestChannelApproval: Boolean = true,
    isBn: Boolean,
    onRequestLiveApproval: (String) -> Unit,
    onToggleParticipantMic: (String) -> Unit,
    onRemoveGuest: (String) -> Unit,
    onUpdateEditableParticipants: (List<String>) -> Unit,
    onRespondJointConsent: (String, Boolean) -> Unit,
    onUnblockChatUser: (String) -> Unit,
    onRetryFailedUpload: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val editableSet = remember(sharedMedia?.editableParticipantIdsCsv) {
        LivePreSettingsHelper.parseCsv(sharedMedia?.editableParticipantIdsCsv.orEmpty()).toMutableStateList()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isBn) "Permissions, Members ও আপলোড অবস্থা" else "Permissions, Members & Upload Status",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    val badgeColor = when (effectiveStatus) {
                        ChannelLiveStatus.APPROVED -> SetupGreen
                        ChannelLiveStatus.PENDING -> Color(0xFFF59E0B)
                        ChannelLiveStatus.REVOKED,
                        ChannelLiveStatus.SUSPENDED -> SetupRed
                    }
                    Surface(
                        color = badgeColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, badgeColor),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "${if (isBn) "লাইভ স্ট্যাটাস" else "Live Status"}: ${if (isBn) effectiveStatus.labelBn else effectiveStatus.labelEn}",
                                color = badgeColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            if (channelPermission?.reasonNote?.isNotBlank() == true) {
                                Text(channelPermission.reasonNote, fontSize = 11.sp, color = Color(0xFF475569))
                            }
                            if (myChannel != null && effectiveStatus != ChannelLiveStatus.APPROVED && canRequestChannelApproval) {
                                Button(
                                    onClick = { onRequestLiveApproval(myChannel.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = SetupPurple),
                                    modifier = Modifier.testTag("request_chairman_live_approval_btn")
                                ) {
                                    Text(if (isBn) "চেয়ারম্যান অনুমোদনের আবেদন করুন" else "Request Chairman Approval", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                if (latestPublishJob != null) {
                    item {
                        val jobStatus = LiveRecordingPublishStatus.fromCode(latestPublishJob.status)
                        Surface(
                            color = if (jobStatus == LiveRecordingPublishStatus.FAILED_RETRY) SetupRed.copy(alpha = 0.1f) else Color(0xFFF3EEFF),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("live_publish_job_status_card")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${if (isBn) "সর্বশেষ রেকর্ডিং অবস্থা" else "Last Recording Status"}: ${if (isBn) jobStatus.labelBn else jobStatus.labelEn}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (jobStatus == LiveRecordingPublishStatus.FAILED_RETRY) SetupRed else SetupPurple
                                )
                                Text(latestPublishJob.title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (jobStatus == LiveRecordingPublishStatus.FAILED_RETRY) {
                                    if (canRetryUpload) {
                                        Button(
                                            onClick = { onRetryFailedUpload(latestPublishJob.id) },
                                            colors = ButtonDefaults.buttonColors(containerColor = SetupRed),
                                            modifier = Modifier.testTag("retry_failed_live_upload_btn")
                                        ) {
                                            Text(if (isBn) "পুনরায় আপলোড করুন (Retry)" else "Retry Upload", color = Color.White, fontSize = 12.sp)
                                        }
                                    } else {
                                        Text(
                                            text = if (isBn) "আপলোড রিট্রাই ফিচারটি বর্তমানে বন্ধ রয়েছে।" else "Upload retry disabled by Owner.",
                                            color = SetupRed,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeBroadcast != null) {
                    item {
                        Text(
                            text = if (isBn) "অংশগ্রহণকারী ও ডকুমেন্ট এডিট অনুমতি (${participants.size})" else "Participants & Doc Edit Access (${participants.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    items(participants, key = { it.id }) { p ->
                        val isHostTile = p.role == LiveParticipantRole.HOST.code
                        val canEditDoc = p.id in editableSet || isHostTile
                        Surface(
                            color = Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.channelName, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(if (isHostTile) "Host" else "Guest", fontSize = 10.sp, color = Color(0xFF64748B))
                                }
                                if (isHostOrModerator && sharedMedia?.isActive == true && !isHostTile) {
                                    FilterChip(
                                        selected = canEditDoc,
                                        onClick = {
                                            if (p.id in editableSet) editableSet.remove(p.id) else editableSet.add(p.id)
                                            onUpdateEditableParticipants(editableSet.toList())
                                        },
                                        label = { Text(if (isBn) "এডিট" else "Edit", fontSize = 10.sp) }
                                    )
                                }
                                if (isHostOrModerator) {
                                    IconButton(onClick = { onToggleParticipantMic(p.id) }, modifier = Modifier.size(32.dp)) {
                                        Icon(
                                            imageVector = if (p.isMicOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                                            contentDescription = "Toggle Mic",
                                            tint = if (p.isMicOn) SetupGreen else SetupRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (!isHostTile) {
                                        IconButton(onClick = { onRemoveGuest(p.id) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Filled.PersonRemove, contentDescription = "Remove", tint = SetupRed, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (jointConsents.isNotEmpty()) {
                    item {
                        Text(
                            text = if (isBn) "যৌথ লাইভ ভিডিও প্রকাশ সম্মতি (Joint Live Consent)" else "Joint Live Publish Consents",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    items(jointConsents, key = { it.id }) { consent ->
                        val st = JointPublishConsentStatus.fromCode(consent.consentStatus)
                        val isMyChannelConsent = myChannel?.id == consent.channelId
                        Surface(color = Color(0xFFF3EEFF), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(consent.channelName, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(if (isBn) st.labelBn else st.labelEn, fontSize = 11.sp, color = SetupPurple)
                                }
                                if (isMyChannelConsent) {
                                    Switch(
                                        checked = st == JointPublishConsentStatus.APPROVED,
                                        onCheckedChange = { approve -> onRespondJointConsent(consent.channelId, approve) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (blockedChatUsers.isNotEmpty()) {
                    item {
                        Text(
                            text = if (isBn) "ব্লক করা চ্যাট ইউজার (${blockedChatUsers.size})" else "Blocked Chat Users",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                    items(blockedChatUsers, key = { it.id }) { blk ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(blk.blockedUserName, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            if (isHostOrModerator && canBlockUser) {
                                TextButton(onClick = { onUnblockChatUser(blk.blockedUserId) }) {
                                    Text(if (isBn) "আনব্লক" else "Unblock", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বন্ধ করুন" else "Close") }
        }
    )
}
