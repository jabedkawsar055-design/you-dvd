package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.localization.TuboxUiStrings
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun SubscriptionsScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onOpenSignIn: () -> Unit,
    onMessageChannelOwner: (String) -> Unit,
    onOpenChannel: (String) -> Unit = {},
    onWatchLive: (String) -> Unit = {}
) {
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val subs by vm.mySubscriptions.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val liveGov by vm.liveGovernanceConfig.collectAsStateWithLifecycle()
    val activeJointLives by vm.activeJointLiveCards.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == com.example.model.AppLanguage.BENGALI
    val isAppOwner = currentUser?.isAppOwner == true

    if (currentUser == null) {
        EmptyStateView(
            icon = Icons.Filled.Subscriptions,
            title = "Sign In to View Subscriptions",
            subtitle = "Follow creators, get live alerts, and manage subscriber notifications.",
            actionLabel = strings.signIn,
            onAction = onOpenSignIn
        )
        return
    }

    val channelMap = remember(channels) { channels.associateBy { it.id } }
    val subbedIds = remember(subs) { subs.map { it.channelId }.toSet() }
    val masterLiveAllowed = com.example.live.CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        liveGov, config, com.example.live.LiveManagementFeatureKey.MASTER_LIVE, isAppOwner
    )
    val subbedLives = remember(activeJointLives, subbedIds, masterLiveAllowed) {
        if (!masterLiveAllowed) emptyList()
        else com.example.live.LiveDistributionPlanner.filterForSubscribedChannels(activeJointLives, subbedIds)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.subscriptions, style = MaterialTheme.typography.headlineMedium)
            Text(
                "Subscribed channels & creator popularity",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (userSettings.privateSubscriptions) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Private Mode Active: Your subscriptions are hidden from other users.",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        if (subbedLives.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Filled.Sensors,
                        contentDescription = null,
                        tint = com.example.ui.theme.TuboxCrimson,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isBn) "সাবস্ক্রাইবড চ্যানেল এখন লাইভে" else "Subscribed Channels Live Now",
                        style = MaterialTheme.typography.titleMedium,
                        color = com.example.ui.theme.TuboxCrimson
                    )
                }
            }
            items(subbedLives, key = { "sub_live_${it.broadcast.id}" }) { jointCard ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            vm.joinLiveViewer(jointCard.broadcast.id)
                            onWatchLive(jointCard.broadcast.id)
                        }
                        .testTag("subs_live_card_${jointCard.broadcast.id}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = com.example.ui.theme.TuboxCrimson,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "LIVE",
                                color = androidx.compose.ui.graphics.Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = jointCard.broadcast.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1
                            )
                            Text(
                                text = "${jointCard.formattedParticipatingChannelsLabel(isBn)} • ${jointCard.participantCount} ${if (isBn) "জন" else "People"} • ${jointCard.broadcast.viewerCount} ${if (isBn) "দর্শক" else "watching"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = {
                                vm.joinLiveViewer(jointCard.broadcast.id)
                                onWatchLive(jointCard.broadcast.id)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.TuboxCrimson)
                        ) {
                            Text(if (isBn) "দেখুন" else "Watch")
                        }
                    }
                }
            }
        }

        if (subs.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Filled.Subscriptions,
                    title = "No Subscriptions Yet",
                    subtitle = "Tap Subscribe beside any channel name on Home or Watch screens."
                )
            }
        } else {
            items(subs, key = { it.id }) { sub ->
                val ch = channelMap[sub.channelId] ?: return@items
                Card(
                    modifier = Modifier.clickable { onOpenChannel(ch.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChannelAvatar(name = ch.name, avatarUri = ch.avatarUri, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${formatCompactCount(ch.subscriberCount.toLong())} ${strings.subscribersLabel} • ${ch.category}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { vm.toggleSubscriptionNotifications(ch.id) }) {
                            Icon(
                                if (sub.notificationsEnabled) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                                contentDescription = "Toggle subscriber notifications",
                                tint = if (sub.notificationsEnabled) TuboxAmber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onMessageChannelOwner(ch.ownerUserId) }) {
                            Icon(Icons.Filled.Mail, contentDescription = "Message channel")
                        }
                        TextButton(onClick = { vm.toggleSubscription(ch.id) }) {
                            Text(strings.unsubscribe)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InboxScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    initialRecipientUserId: String? = null,
    onOpenSignIn: () -> Unit
) {
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val messages by vm.myMessages.collectAsStateWithLifecycle()
    val users by vm.allUsers.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()

    if (currentUser == null) {
        EmptyStateView(
            icon = Icons.Filled.Inbox,
            title = "Sign In to Open Inbox",
            subtitle = "Communicate privately with creators, subscribers, and peers with spam & block protection.",
            actionLabel = strings.signIn,
            onAction = onOpenSignIn
        )
        return
    }

    val me = currentUser!!
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    var activePartnerId by remember(initialRecipientUserId) { mutableStateOf(initialRecipientUserId) }
    var showRequestsOnly by remember { mutableStateOf(false) }
    var showComposePicker by remember { mutableStateOf(false) }
    val allowMessageRequests = userSettings.allowMessageRequests

    val threads = remember(messages, me.id, showRequestsOnly, allowMessageRequests) {
        messages
            .filter { !it.isBlocked }
            .groupBy { it.threadId }
            .values
            .map { threadMsgs -> threadMsgs.maxByOrNull { it.timestamp }!! }
            .filter { latest ->
                if (!allowMessageRequests && latest.isRequest && !latest.isAccepted && latest.recipientUserId == me.id) {
                    false
                } else if (showRequestsOnly) {
                    latest.isRequest && latest.recipientUserId == me.id
                } else {
                    !latest.isRequest || latest.senderUserId == me.id || latest.isAccepted
                }
            }
    }

    if (activePartnerId != null) {
        val partnerId = activePartnerId!!
        val threadId = listOf(me.id, partnerId).sorted().joinToString("_")
        val partnerName = users.firstOrNull { it.id == partnerId }?.displayName
            ?: channels.firstOrNull { it.ownerUserId == partnerId }?.name
            ?: "YOU DVD User"
        val threadMsgs = remember(messages, threadId) {
            messages.filter { it.threadId == threadId }.sortedBy { it.timestamp }
        }
        val isPendingRequest = threadMsgs.any { it.isRequest && !it.isAccepted && it.recipientUserId == me.id }

        var msgText by remember { mutableStateOf("") }
        var pickedImageUri by remember { mutableStateOf("") }
        val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { pickedImageUri = it.toString() }
        }

        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { activePartnerId = null }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back to Inbox")
                    }
                    Text(partnerName, style = MaterialTheme.typography.titleLarge)
                }
                Row {
                    IconButton(onClick = { vm.blockMessageThread(threadId); activePartnerId = null }) {
                        Icon(Icons.Filled.Block, contentDescription = "Block user")
                    }
                    IconButton(onClick = { vm.reportMessageThread(threadId) }) {
                        Icon(Icons.Filled.Flag, contentDescription = "Report spam")
                    }
                }
            }

            if (isPendingRequest) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Message Request", style = MaterialTheme.typography.labelLarge)
                        Button(onClick = { vm.acceptMessageRequest(threadId) }) {
                            Text("Accept")
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(threadMsgs, key = { it.id }) { m ->
                    val isMine = m.senderUserId == me.id
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
                            ),
                            modifier = Modifier.widthIn(max = 290.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                if (m.imageUri.isNotBlank()) {
                                    AsyncImage(
                                        model = m.imageUri,
                                        contentDescription = "Shared image",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(150.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                                if (m.text.isNotBlank()) {
                                    Text(m.text, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }

            if (pickedImageUri.isNotBlank()) {
                Text("Image attached", style = MaterialTheme.typography.labelSmall, color = TuboxEmerald)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = {
                    imgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Icon(Icons.Filled.Image, contentDescription = "Attach image")
                }
                OutlinedTextField(
                    value = msgText,
                    onValueChange = { msgText = it },
                    modifier = Modifier.weight(1f).testTag("inbox_message_input"),
                    placeholder = { Text("Write a private message...") },
                    singleLine = true
                )
                IconButton(
                    onClick = {
                        vm.sendMessage(partnerId, msgText, pickedImageUri) {
                            msgText = ""
                            pickedImageUri = ""
                        }
                    },
                    modifier = Modifier.testTag("inbox_send_btn")
                ) {
                    Icon(Icons.Filled.Send, contentDescription = "Send message")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.inbox, style = MaterialTheme.typography.headlineMedium)
                Button(onClick = { showComposePicker = true }) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Chat")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = !showRequestsOnly, onClick = { showRequestsOnly = false }, label = { Text("Inbox") })
                FilterChip(selected = showRequestsOnly, onClick = { showRequestsOnly = true }, label = { Text("Requests") })
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Requests", style = MaterialTheme.typography.labelSmall)
                    Switch(
                        checked = allowMessageRequests,
                        onCheckedChange = { enabled ->
                            vm.updateUserSettings { it.copy(allowMessageRequests = enabled) }
                        }
                    )
                }
            }
        }

        if (threads.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Filled.Forum,
                    title = when {
                        showRequestsOnly && !allowMessageRequests -> "Message Requests Paused"
                        showRequestsOnly -> "No Message Requests"
                        else -> "Inbox Empty"
                    },
                    subtitle = if (showRequestsOnly && !allowMessageRequests) {
                        "Turn on Requests toggle above to view message requests from non-subscribers."
                    } else {
                        "Start a private conversation with any creator or subscriber."
                    }
                )
            }
        } else {
            items(threads, key = { it.id }) { m ->
                val partnerId = if (m.senderUserId == me.id) m.recipientUserId else m.senderUserId
                val partnerName = if (m.senderUserId == me.id) m.recipientName else m.senderName
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { activePartnerId = partnerId },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ChannelAvatar(name = partnerName, avatarUri = "", size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(partnerName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                m.text.ifBlank { "Image attachment" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (showComposePicker) {
        val otherUsers = users.filter { it.id != me.id && !it.isBlocked }
        AlertDialog(
            onDismissRequest = { showComposePicker = false },
            title = { Text("Message Creator or User") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    otherUsers.forEach { u ->
                        OutlinedCard(
                            onClick = {
                                showComposePicker = false
                                activePartnerId = u.id
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(u.displayName, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showComposePicker = false }) { Text("Close") }
            }
        )
    }
}
