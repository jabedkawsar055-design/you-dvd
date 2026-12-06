package com.example.ui.screens

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.ContentAndSecurityScanner
import com.example.data.local.ChannelEntity
import com.example.data.local.LiveBroadcastEntity
import com.example.data.local.LiveChatEntity
import com.example.data.local.LiveGovernanceConfigEntity
import com.example.data.local.LiveSharedMediaEntity
import com.example.live.ChannelLiveStatus
import com.example.live.CompleteLivePermissionMatrix
import com.example.live.LiveManagementFeatureKey
import com.example.live.LiveSharedMediaType
import com.example.live.LiveVoiceLanguageCatalog
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.LocalYouDvdStudioLogoEnabled
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PanelPurple = Color(0xFF6D1BFA)
private val PanelPurpleLight = Color(0xFFF3EEFF)
private val PanelPurpleDeep = Color(0xFF4C0EC7)
private val PanelGreen = Color(0xFF10B981)
private val PanelRed = Color(0xFFEF4444)

@Composable
fun LivePurpleTopBar(
    title: String,
    isLiveActive: Boolean,
    viewerCount: Long,
    participantCount: Int,
    pendingRequestsCount: Int,
    isFullscreen: Boolean,
    liveBannerEnabled: Boolean = true,
    onSearchRoomsClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleFullscreen: () -> Unit
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(0xFFE5DEFF)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().testTag("live_purple_top_bar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (LocalYouDvdStudioLogoEnabled.current) {
                BrandLogoImage(
                    contentDescription = stringResource(id = R.string.cd_tubox_logo),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(7.dp))
                )
            }
            Text("YOU DVD", color = PanelPurple, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1)
            if (liveBannerEnabled) {
                Surface(
                    color = if (isLiveActive) PanelPurple else Color(0xFF64748B),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Sensors, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                        Text("Live", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
            Surface(color = Color(0xFF1E1B4B), shape = RoundedCornerShape(20.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    Text(formatCountCompact(viewerCount), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
            Surface(
                color = PanelPurple,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(Icons.Filled.Group, contentDescription = "Participants", tint = Color(0xFF1E1B4B), modifier = Modifier.size(15.dp))
                Text("$participantCount", color = Color(0xFF1E1B4B), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            IconButton(onClick = onSearchRoomsClick, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Search, contentDescription = "Search", tint = Color(0xFF1E1B4B), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onNotificationsClick, modifier = Modifier.size(32.dp)) {
                BadgedBox(badge = {
                    if (pendingRequestsCount > 0) {
                        Badge(containerColor = PanelRed) { Text("$pendingRequestsCount", color = Color.White, fontSize = 9.sp) }
                    }
                }) {
                    Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = Color(0xFF1E1B4B), modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(32.dp).testTag("live_topbar_settings_btn")) {
                Icon(Icons.Filled.Settings, contentDescription = "Live Settings", tint = Color(0xFF1E1B4B), modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                    contentDescription = "Fullscreen",
                    tint = Color(0xFF1E1B4B),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun LiveControlsRightCard(
    governance: LiveGovernanceConfigEntity,
    activeRoom: LiveBroadcastEntity?,
    canShareMedia: Boolean,
    canToggleRoomFlags: Boolean,
    selfMicOn: Boolean,
    isBn: Boolean,
    isAppOwner: Boolean = false,
    onPickDocument: () -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onToggleChat: (Boolean) -> Unit,
    onToggleVoiceInput: (Boolean) -> Unit,
    onToggleMultiGuest: (Boolean) -> Unit,
    onToggleMicControl: () -> Unit,
    onToggleRecording: (Boolean) -> Unit,
    onToggleAutoUpload: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val docAllowed = CompleteLivePermissionMatrix.isSharedMediaTypeAllowed(governance, null, LiveSharedMediaType.DOCUMENT, isAppOwner)
    val imgAllowed = CompleteLivePermissionMatrix.isSharedMediaTypeAllowed(governance, null, LiveSharedMediaType.IMAGE, isAppOwner)
    val vidAllowed = CompleteLivePermissionMatrix.isSharedMediaTypeAllowed(governance, null, LiveSharedMediaType.VIDEO, isAppOwner)
    val chatGovOn = CompleteLivePermissionMatrix.isFeatureAllowedForActor(governance, null, LiveManagementFeatureKey.LIVE_CHAT, isAppOwner)
    val voiceGovOn = CompleteLivePermissionMatrix.isFeatureAllowedForActor(governance, null, LiveManagementFeatureKey.VOICE_INPUT, isAppOwner)
    val multiGovOn = CompleteLivePermissionMatrix.isFeatureAllowedForActor(governance, null, LiveManagementFeatureKey.MULTI_GUEST_LIVE, isAppOwner)
    val micGovOn = CompleteLivePermissionMatrix.isFeatureAllowedForActor(governance, null, LiveManagementFeatureKey.MIC_CONTROL, isAppOwner)
    val recGovOn = CompleteLivePermissionMatrix.isFeatureAllowedForActor(governance, null, LiveManagementFeatureKey.LIVE_RECORDING, isAppOwner)
    val autoGovOn = CompleteLivePermissionMatrix.isFeatureAllowedForActor(governance, null, LiveManagementFeatureKey.AUTO_UPLOAD, isAppOwner)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5DEFF)),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth().testTag("live_controls_right_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(PanelPurple, PanelPurpleDeep)))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Settings, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(
                    text = "Live Controls",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // 3 Share Buttons: Document, Image, Video (independently gated)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiveMediaActionTile(
                        icon = Icons.Filled.Description,
                        label = if (isBn) "ডকুমেন্ট" else "Document",
                        enabled = canShareMedia && docAllowed,
                        onClick = onPickDocument,
                        modifier = Modifier.weight(1f).testTag("live_ctrl_share_doc")
                    )
                    LiveMediaActionTile(
                        icon = Icons.Filled.Image,
                        label = if (isBn) "ছবি" else "Image",
                        enabled = canShareMedia && imgAllowed,
                        onClick = onPickImage,
                        modifier = Modifier.weight(1f).testTag("live_ctrl_share_image")
                    )
                    LiveMediaActionTile(
                        icon = Icons.Filled.OndemandVideo,
                        label = if (isBn) "ভিডিও" else "Video",
                        enabled = canShareMedia && vidAllowed,
                        onClick = onPickVideo,
                        modifier = Modifier.weight(1f).testTag("live_ctrl_share_video")
                    )
                }

                // 6 Green Pill Switches matching screenshot
                LiveControlSwitchRow(
                    icon = Icons.Filled.ChatBubble,
                    label = if (isBn) "চ্যাট চালু" else "Chat On",
                    checked = (activeRoom?.chatEnabled ?: true) && chatGovOn,
                    enabled = canToggleRoomFlags && chatGovOn,
                    onCheckedChange = onToggleChat,
                    testTag = "live_switch_chat"
                )
                LiveControlSwitchRow(
                    icon = Icons.Filled.Mic,
                    label = if (isBn) "ভয়েস ইনপুট" else "Voice Input",
                    checked = (activeRoom?.voiceInputEnabled ?: true) && voiceGovOn,
                    enabled = canToggleRoomFlags && voiceGovOn,
                    onCheckedChange = onToggleVoiceInput,
                    testTag = "live_switch_voice"
                )
                LiveControlSwitchRow(
                    icon = Icons.Filled.Groups,
                    label = if (isBn) "মাল্টি-গেস্ট লাইভ" else "Multi-Guest Live",
                    checked = (activeRoom?.maxParticipants ?: 10) > 1 && multiGovOn,
                    enabled = canToggleRoomFlags && multiGovOn,
                    onCheckedChange = onToggleMultiGuest,
                    testTag = "live_switch_multi_guest"
                )
                LiveControlSwitchRow(
                    icon = Icons.Filled.SettingsVoice,
                    label = if (isBn) "মাইক নিয়ন্ত্রণ" else "Mic Control",
                    checked = selfMicOn && micGovOn,
                    enabled = micGovOn,
                    onCheckedChange = { onToggleMicControl() },
                    testTag = "live_switch_mic_ctrl"
                )
                LiveControlSwitchRow(
                    icon = Icons.Filled.FiberManualRecord,
                    iconTint = PanelRed,
                    label = if (isBn) "রেকর্ডিং চালু" else "Recording On",
                    checked = (activeRoom?.recordingEnabled ?: true) && recGovOn,
                    enabled = canToggleRoomFlags && recGovOn,
                    onCheckedChange = onToggleRecording,
                    testTag = "live_switch_recording"
                )
                LiveControlSwitchRow(
                    icon = Icons.Filled.CloudUpload,
                    label = if (isBn) "স্বয়ংক্রিয় আপলোড" else "Auto Upload",
                    checked = (activeRoom?.autoUploadEnabled ?: true) && autoGovOn,
                    enabled = canToggleRoomFlags && autoGovOn,
                    onCheckedChange = onToggleAutoUpload,
                    testTag = "live_switch_auto_upload"
                )
            }
        }
    }
}

@Composable
private fun LiveMediaActionTile(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) PanelPurpleLight else Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, if (enabled) PanelPurple.copy(alpha = 0.28f) else Color(0xFFE2E8F0)),
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) PanelPurple else Color(0xFF94A3B8),
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) Color(0xFF1E1B4B) else Color(0xFF94A3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiveControlSwitchRow(
    icon: ImageVector,
    iconTint: Color = PanelPurple,
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            color = Color(0xFF1E293B),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PanelGreen,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFCBD5E1)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun LiveChatPanelWithVoice(
    liveChat: List<LiveChatEntity>,
    holdFilteredChat: Boolean,
    showChatTimestamps: Boolean,
    chatInput: String,
    onChatInputChange: (String) -> Unit,
    onSendChat: () -> Unit,
    voiceInputAllowed: Boolean,
    voiceLanguageCode: String,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    isSignedIn: Boolean,
    canModerateChat: Boolean,
    reportControlEnabled: Boolean = true,
    blockUserEnabled: Boolean = true,
    voiceLanguageEnabled: Boolean = true,
    isBn: Boolean,
    onReportMessage: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onBlockUser: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val visibleChat = remember(liveChat, holdFilteredChat) {
        if (!holdFilteredChat) liveChat
        else liveChat.filterNot { ContentAndSecurityScanner.isInappropriateLiveChat(it.text) }
    }
    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    var showEmojiBar by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var voiceStatusHint by remember { mutableStateOf<String?>(null) }

    val activitySpeechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        if (spoken.isNotBlank()) {
            onChatInputChange(if (chatInput.isBlank()) spoken else "$chatInput $spoken")
            voiceStatusHint = null
        }
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(speechRecognizer) {
        onDispose { speechRecognizer?.destroy() }
    }

    fun triggerVoiceRecognition() {
        if (!voiceInputAllowed) {
            voiceStatusHint = if (isBn) "ভয়েস ইনপুট বন্ধ আছে" else "Voice input disabled"
            return
        }
        if (!hasMicPermission) {
            onRequestMicPermission()
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLanguageCode.ifBlank { "bn-BD" })
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (isBn) "কথা বলুন..." else "Speak your live message...")
        }
        if (speechRecognizer != null) {
            speechRecognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    voiceStatusHint = if (isBn) "শোনা হচ্ছে (${LiveVoiceLanguageCatalog.resolveLabel(voiceLanguageCode, isBn)})..." else "Listening..."
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { isListening = false }
                override fun onError(error: Int) {
                    isListening = false
                    voiceStatusHint = null
                    runCatching { activitySpeechLauncher.launch(intent) }
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    voiceStatusHint = null
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) {
                        onChatInputChange(if (chatInput.isBlank()) text else "$chatInput $text")
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!partial.isNullOrBlank()) voiceStatusHint = partial
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            runCatching { speechRecognizer.startListening(intent) }.onFailure {
                isListening = false
                runCatching { activitySpeechLauncher.launch(intent) }
            }
        } else {
            runCatching { activitySpeechLauncher.launch(intent) }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5DEFF)),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth().heightIn(min = 250.dp, max = 300.dp).testTag("live_chat_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(PanelPurple, PanelPurpleDeep)))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.ChatBubble, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                Text(
                    text = "Live Chat (${visibleChat.size})",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                if (voiceLanguageEnabled) {
                    Text(
                        text = LiveVoiceLanguageCatalog.resolveLabel(voiceLanguageCode, isBn),
                        color = Color(0xFFE9D5FF),
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (visibleChat.isEmpty()) {
                    item {
                        Text(
                            text = if (isBn) "প্রথম মন্তব্য লিখুন বা মাইকে কথা বলুন..." else "Write a message or tap mic to speak...",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                    }
                } else {
                    items(visibleChat, key = { it.id }) { msg ->
                        var showMenu by remember { mutableStateOf(false) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ChannelAvatar(name = msg.senderName, avatarUri = "", size = 24.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(msg.senderName, color = PanelPurple, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    if (showChatTimestamps) {
                                        Text(timeFmt.format(Date(msg.timestamp)), color = Color(0xFF94A3B8), fontSize = 9.sp)
                                    }
                                }
                                Text(msg.text, color = Color(0xFF0F172A), fontSize = 12.sp)
                            }
                            if (reportControlEnabled || canModerateChat) {
                                Box {
                                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Filled.MoreVert, contentDescription = "Chat Options", tint = Color(0xFF94A3B8), modifier = Modifier.size(15.dp))
                                    }
                                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                        if (reportControlEnabled) {
                                            DropdownMenuItem(
                                                text = { Text(if (isBn) "রিপোর্ট করুন" else "Report") },
                                                onClick = {
                                                    showMenu = false
                                                    onReportMessage(msg.id)
                                                }
                                            )
                                        }
                                        if (canModerateChat) {
                                            DropdownMenuItem(
                                                text = { Text(if (isBn) "মন্তব্য মুছুন" else "Delete Message") },
                                                onClick = {
                                                    showMenu = false
                                                    onDeleteMessage(msg.id)
                                                }
                                            )
                                            if (blockUserEnabled) {
                                                DropdownMenuItem(
                                                    text = { Text(if (isBn) "ইউজার ব্লক করুন" else "Block User", color = PanelRed) },
                                                    onClick = {
                                                        showMenu = false
                                                        onBlockUser(msg.senderUserId, msg.senderName)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            voiceStatusHint?.let { hint ->
                Text(
                    text = hint,
                    color = PanelPurple,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
            }

            if (showEmojiBar) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf("❤️", "👏", "🔥", "👍", "🎉").forEach { e ->
                        Text(e, fontSize = 16.sp, modifier = Modifier.clickable { onChatInputChange(chatInput + e) })
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                IconButton(
                    onClick = ::triggerVoiceRecognition,
                    enabled = voiceInputAllowed,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isListening) PanelRed else if (voiceInputAllowed) PanelPurpleLight else Color(0xFFF1F5F9))
                        .testTag("live_voice_mic_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = stringResource(id = R.string.cd_voice_input_mic),
                        tint = if (isListening) Color.White else if (voiceInputAllowed) PanelPurple else Color(0xFF94A3B8),
                        modifier = Modifier.size(18.dp)
                    )
                }
                OutlinedTextField(
                    value = chatInput,
                    onValueChange = onChatInputChange,
                    placeholder = {
                        Text(
                            text = if (isSignedIn) (if (isBn) "মেসেজ লিখুন..." else "Write message...") else "Sign in...",
                            fontSize = 11.sp
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f).testTag("live_chat_input")
                )
                IconButton(onClick = { showEmojiBar = !showEmojiBar }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.EmojiEmotions, contentDescription = "Emoji", tint = PanelPurple, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onSendChat,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(PanelPurple)
                        .testTag("live_chat_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
fun LiveMediaPreviewSwitcherCard(
    sharedMedia: LiveSharedMediaEntity?,
    canShareMedia: Boolean,
    canShareDocument: Boolean = canShareMedia,
    canShareImage: Boolean = canShareMedia,
    canShareVideo: Boolean = canShareMedia,
    isBn: Boolean,
    onPickDocument: () -> Unit,
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onTogglePlayPause: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember(sharedMedia?.mediaType) {
        mutableStateOf(
            when (LiveSharedMediaType.fromCode(sharedMedia?.mediaType)) {
                LiveSharedMediaType.IMAGE -> LiveSharedMediaType.IMAGE
                LiveSharedMediaType.DOCUMENT -> LiveSharedMediaType.DOCUMENT
                else -> LiveSharedMediaType.VIDEO
            }
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5DEFF)),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth().heightIn(min = 250.dp, max = 300.dp).testTag("live_media_preview_card")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple(LiveSharedMediaType.VIDEO, Icons.Filled.OndemandVideo, "Video"),
                    Triple(LiveSharedMediaType.IMAGE, Icons.Filled.Image, "Image"),
                    Triple(LiveSharedMediaType.DOCUMENT, Icons.Filled.Description, "Document")
                ).forEach { (tab, icon, label) ->
                    val selected = selectedTab == tab
                    Surface(
                        color = if (selected) PanelPurple else PanelPurpleLight,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedTab = tab }
                            .testTag("live_preview_tab_${tab.code}")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(icon, contentDescription = label, tint = if (selected) Color.White else PanelPurple, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(label, color = if (selected) Color.White else PanelPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0F172A)),
                contentAlignment = Alignment.Center
            ) {
                when (selectedTab) {
                    LiveSharedMediaType.VIDEO -> {
                        val videoUri = if (sharedMedia?.isActive == true && sharedMedia.mediaType == LiveSharedMediaType.VIDEO.code) {
                            sharedMedia.fileUri
                        } else {
                            "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4"
                        }
                        TuboxMedia3Player(
                            mediaUri = videoUri,
                            modifier = Modifier.fillMaxSize(),
                            autoPlay = sharedMedia?.isPlaying == true && sharedMedia.mediaType == LiveSharedMediaType.VIDEO.code
                        )
                    }
                    LiveSharedMediaType.IMAGE -> {
                        if (sharedMedia?.isActive == true && sharedMedia.mediaType == LiveSharedMediaType.IMAGE.code && sharedMedia.fileUri.isNotBlank()) {
                            AsyncImage(
                                model = sharedMedia.fileUri,
                                contentDescription = sharedMedia.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                                Text(if (isBn) "শেয়ার করা ছবি এখানে দেখাবে" else "Shared image preview", color = Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                    LiveSharedMediaType.DOCUMENT -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = Color(0xFFDDD6FE), modifier = Modifier.size(34.dp))
                            Text(
                                text = if (sharedMedia?.isActive == true && sharedMedia.mediaType == LiveSharedMediaType.DOCUMENT.code) {
                                    "${sharedMedia.title} (${sharedMedia.currentPage}/${sharedMedia.totalPages})"
                                } else if (isBn) {
                                    "PDF / DOC শেয়ার করুন"
                                } else {
                                    "Share PDF / DOC slide"
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    LiveSharedMediaType.NONE -> Unit
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (sharedMedia?.isActive == true && selectedTab == LiveSharedMediaType.VIDEO) {
                    TextButton(
                        onClick = { onTogglePlayPause(!sharedMedia.isPlaying) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(if (sharedMedia.isPlaying) "Pause" else "Play", fontSize = 11.sp)
                    }
                } else {
                    Text(
                        text = if (isBn) "লাইভ মিডিয়া প্লেয়ার" else "Live Media Preview",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }
                val tabShareAllowed = when (selectedTab) {
                    LiveSharedMediaType.DOCUMENT -> canShareDocument
                    LiveSharedMediaType.IMAGE -> canShareImage
                    LiveSharedMediaType.VIDEO -> canShareVideo
                    LiveSharedMediaType.NONE -> false
                }
                if (tabShareAllowed) {
                    Button(
                        onClick = {
                            when (selectedTab) {
                                LiveSharedMediaType.DOCUMENT -> onPickDocument()
                                LiveSharedMediaType.IMAGE -> onPickImage()
                                LiveSharedMediaType.VIDEO, LiveSharedMediaType.NONE -> onPickVideo()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PanelPurple),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 32.dp)
                    ) {
                        Text(if (isBn) "শেয়ার করুন" else "Share", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun LiveChannelPanelCard(
    myChannel: ChannelEntity?,
    activeRoom: LiveBroadcastEntity?,
    pendingRequestsCount: Int,
    uploadAfterLive: Boolean,
    isBn: Boolean,
    onStartLiveOrInvite: () -> Unit,
    onOpenLiveSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onToggleUploadAfterLive: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5DEFF)),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth().heightIn(min = 250.dp, max = 300.dp).testTag("live_channel_panel_card")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(PanelPurple, PanelPurpleDeep)))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFFFBBF24), modifier = Modifier.size(16.dp))
                Text("Channel Panel", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChannelAvatar(name = myChannel?.name ?: "My Channel", avatarUri = myChannel?.avatarUri.orEmpty(), size = 38.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(myChannel?.name ?: (if (isBn) "আমার চ্যানেল" else "My Channel"), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(PanelGreen))
                            Text(if (activeRoom?.isActive == true) "Live Online" else "Online", fontSize = 10.sp, color = PanelGreen, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Button(
                    onClick = onStartLiveOrInvite,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PanelPurple),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 40.dp).testTag("live_channel_start_btn")
                ) {
                    Icon(Icons.Filled.Sensors, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (activeRoom?.isActive == true) (if (isBn) "অতিথি ইনভাইট" else "Invite Guests") else "Start Live",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenLiveSettings).padding(vertical = 2.dp).testTag("live_channel_settings_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, tint = PanelPurple, modifier = Modifier.size(16.dp))
                    Text("Live Settings", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1E293B))
                }

                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenPermissions).padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null, tint = PanelPurple, modifier = Modifier.size(16.dp))
                    Text("Permission Request ($pendingRequestsCount)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1E293B), modifier = Modifier.weight(1f))
                    if (pendingRequestsCount > 0) {
                        Badge(containerColor = PanelRed) { Text("$pendingRequestsCount", color = Color.White, fontSize = 9.sp) }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Upload, contentDescription = null, tint = PanelPurple, modifier = Modifier.size(16.dp))
                        Text("Upload After Live", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1E293B))
                    }
                    Switch(
                        checked = uploadAfterLive,
                        onCheckedChange = onToggleUploadAfterLive,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PanelGreen)
                    )
                }
            }
        }
    }
}

@Composable
fun LivePermissionsSummaryCard(
    channelStatus: ChannelLiveStatus,
    isBn: Boolean,
    onOpenPermissionsDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE5DEFF)),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth().heightIn(min = 250.dp, max = 300.dp).testTag("live_permissions_summary_card")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(PanelPurple, PanelPurpleDeep)))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Groups, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text("Permissions & Members", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val approved = channelStatus == ChannelLiveStatus.APPROVED
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = if (approved) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (approved) PanelGreen else PanelRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when (channelStatus) {
                            ChannelLiveStatus.APPROVED -> if (isBn) "আপনার চ্যানেল লাইভের জন্য অনুমোদিত" else "Your channel is approved for Live"
                            ChannelLiveStatus.PENDING -> if (isBn) "চেয়ারম্যান অনুমোদন অপেক্ষমাণ" else "Pending Chairman approval"
                            ChannelLiveStatus.REVOKED -> if (isBn) "চ্যানেল লাইভ অনুমতি বাতিল" else "Live permission revoked"
                            ChannelLiveStatus.SUSPENDED -> if (isBn) "লাইভ অনুমতি সাময়িক স্থগিত" else "Live permission suspended"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (approved) Color(0xFF065F46) else PanelRed
                    )
                }

                val perks = if (isBn) {
                    listOf(
                        "নিজস্ব চ্যানেল থেকে লাইভ",
                        "লাইভ শেষে ভিডিও আপলোড",
                        "ডকুমেন্ট/ছবি/ভিডিও দেখানো",
                        "অতিথি নির্ধারণ ও পরিচালনা",
                        "মাইক ও চ্যাট নিয়ন্ত্রণ"
                    )
                } else {
                    listOf(
                        "Go Live from your channel",
                        "Auto-publish replay video",
                        "Present Docs, Images & Videos",
                        "Manage 1–10 guests & roles",
                        "Mic & Live Chat moderation"
                    )
                }
                perks.forEach { perk ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = PanelGreen, modifier = Modifier.size(13.dp))
                        Text(perk, fontSize = 11.sp, color = Color(0xFF334155), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onOpenPermissionsDialog,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PanelPurple),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 36.dp).testTag("live_permissions_more_btn")
                ) {
                    Text(if (isBn) "আরও সেটিংস দেখুন →" else "View More Settings →", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun LiveBottomStatusBar(
    isLiveActive: Boolean,
    isHost: Boolean,
    elapsedSec: Long,
    isHealthOk: Boolean,
    isBn: Boolean,
    onCheckHealthClick: () -> Unit,
    onEndOrLeaveClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("live_bottom_status_bar"),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(PanelPurple, PanelPurpleDeep)), RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Text(
                text = if (isLiveActive) {
                    if (isBn) "লাইভ এখন চলছে... সকলের সহযোগিতায় সুন্দর একটি লাইভ অনুষ্ঠান করুন"
                    else "Live broadcast running smoothly..."
                } else {
                    if (isBn) "নতুন লাইভ শুরু করতে Start Live চাপুন বা সক্রিয় রুম দেখুন"
                    else "Ready to go live — configure settings or start broadcasting"
                },
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(color = Color(0xFF1E1B4B), shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (isLiveActive) PanelRed else Color.Gray))
                    Text("REC %02d:%02d:%02d".format(elapsedSec / 3600, (elapsedSec % 3600) / 60, elapsedSec % 60), color = Color.White, fontFamily = MonoFontFamily, fontSize = 10.sp)
                }
            }
            Surface(
                color = if (isHealthOk) PanelGreen else Color(0xFFF59E0B),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.clickable(onClick = onCheckHealthClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Text(if (isBn) "সব ঠিক আছে" else "All Good", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (isLiveActive) {
                Button(
                    onClick = onEndOrLeaveClick,
                    colors = ButtonDefaults.buttonColors(containerColor = PanelRed),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 34.dp).testTag("live_bottom_end_btn")
                ) {
                    Text(
                        text = if (isHost) (if (isBn) "লাইভ শেষ করুন" else "End Live") else (if (isBn) "বের হন" else "Leave"),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun formatCountCompact(count: Long): String = when {
    count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
    count >= 1_000 -> "%.1fK".format(count / 1_000.0)
    else -> count.toString()
}
