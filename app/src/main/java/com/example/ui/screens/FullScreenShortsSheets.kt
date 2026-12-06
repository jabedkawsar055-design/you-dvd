package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.localization.TuboxUiStrings
import com.example.model.TuboxUserSettingsState
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.BrandNeonCyan
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsCommentsSheet(
    short: VideoEntity,
    comments: List<CommentEntity>,
    commentsEnabled: Boolean,
    isSignedIn: Boolean,
    isBn: Boolean,
    strings: TuboxUiStrings,
    onPostComment: (String, () -> Unit) -> Unit,
    onRequireSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF14141B),
        contentColor = Color.White,
        modifier = Modifier.testTag("shorts_comments_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "কমেন্টস (${comments.size})" else "Comments (${comments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close Comments", tint = Color.White)
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            if (!commentsEnabled) {
                Text(
                    text = if (isBn) "অ্যাপ মালিক কমেন্ট সেকশন সাময়িকভাবে বন্ধ রেখেছেন।"
                    else "Comments are currently turned off by YOU DVD Owner.",
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                if (comments.isEmpty()) {
                    Text(
                        text = if (isBn) "এখনও কোনো কমেন্ট নেই। প্রথম কমেন্ট করুন!"
                        else "No comments yet. Be the first to comment!",
                        color = Color.White.copy(alpha = 0.68f),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(comments, key = { it.id }) { comment ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                ChannelAvatar(
                                    name = comment.authorName,
                                    avatarUri = "",
                                    size = 32.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${comment.authorName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = comment.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = {
                            Text(
                                if (isBn) "কমেন্ট লিখুন..." else "Add a comment...",
                                color = Color.White.copy(alpha = 0.55f)
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = TuboxCrimson,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shorts_comment_input")
                    )
                    IconButton(
                        onClick = {
                            if (!isSignedIn) {
                                onRequireSignIn()
                            } else if (draft.isNotBlank()) {
                                val textToSend = draft.trim()
                                onPostComment(textToSend) { draft = "" }
                            }
                        },
                        modifier = Modifier.testTag("shorts_comment_send_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = strings.comment,
                            tint = if (draft.isNotBlank()) TuboxCrimson else Color.White.copy(alpha = 0.5f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsMoreOptionsSheet(
    isSaved: Boolean,
    isDownloaded: Boolean,
    allowSave: Boolean,
    allowDownload: Boolean,
    allowPlaylist: Boolean,
    allowReport: Boolean,
    allowNotInterested: Boolean,
    allowVideoInfo: Boolean,
    isBn: Boolean,
    onSaveToYouDvd: () -> Unit,
    onDownloadToPhone: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onReportVideo: () -> Unit,
    onNotInterested: () -> Unit,
    onVideoInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF14141B),
        contentColor = Color.White,
        modifier = Modifier.testTag("shorts_more_options_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
        ) {
            Text(
                text = if (isBn) "শর্টস অপশন (YOU DVD)" else "Shorts Options",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            if (allowSave) {
                ShortsMenuActionRow(
                    icon = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    tint = if (isSaved) BrandNeonCyan else Color.White,
                    title = if (isBn) (if (isSaved) "YOU DVD থেকে সেভ সরান" else "YOU DVD-তে সেভ করুন")
                    else (if (isSaved) "Saved to YOU DVD (Remove)" else "Save to YOU DVD"),
                    subtitle = if (isBn) "আপনার ব্যক্তিগত লাইব্রেরিতে সংরক্ষণ করুন" else "Keep inside your YOU DVD saved collection",
                    tag = "shorts_menu_save",
                    onClick = {
                        onDismiss()
                        onSaveToYouDvd()
                    }
                )
            }
            if (allowDownload) {
                ShortsMenuActionRow(
                    icon = if (isDownloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                    tint = if (isDownloaded) TuboxEmerald else Color.White,
                    title = if (isBn) (if (isDownloaded) "ফোনে ডাউনলোড করা আছে" else "ফোনে ডাউনলোড করুন")
                    else (if (isDownloaded) "Downloaded to Phone" else "Download to Phone"),
                    subtitle = if (isBn) "অফলাইনে দেখার জন্য সংরক্ষণ করুন" else "Save offline according to quality settings",
                    tag = "shorts_menu_download",
                    onClick = {
                        onDismiss()
                        onDownloadToPhone()
                    }
                )
            }
            if (allowPlaylist) {
                ShortsMenuActionRow(
                    icon = Icons.Filled.PlaylistAdd,
                    title = if (isBn) "প্লেলিস্টে যোগ করুন" else "Add to Playlist",
                    subtitle = if (isBn) "আপনার পছন্দের প্লেলিস্টে সাজিয়ে রাখুন" else "Save into a channel or personal playlist",
                    tag = "shorts_menu_playlist",
                    onClick = {
                        onDismiss()
                        onAddToPlaylist()
                    }
                )
            }
            if (allowReport) {
                ShortsMenuActionRow(
                    icon = Icons.Filled.Flag,
                    tint = Color(0xFFFF6B6B),
                    title = if (isBn) "ভিডিও রিপোর্ট করুন" else "Report Video",
                    subtitle = if (isBn) "কপিরাইট বা নীতিমালা ভঙ্গ জানালে রিভিউ হবে" else "Submit policy or copyright concern to moderation",
                    tag = "shorts_menu_report",
                    onClick = {
                        onDismiss()
                        onReportVideo()
                    }
                )
            }
            if (allowNotInterested) {
                ShortsMenuActionRow(
                    icon = Icons.Filled.ThumbDownOffAlt,
                    title = if (isBn) "আগ্রহী নই (Not Interested)" else "Not Interested",
                    subtitle = if (isBn) "এই শর্টসটি ফিড থেকে সরিয়ে কম দেখানো হবে" else "Hide from feed and show fewer similar Shorts",
                    tag = "shorts_menu_not_interested",
                    onClick = {
                        onDismiss()
                        onNotInterested()
                    }
                )
            }
            if (allowVideoInfo) {
                ShortsMenuActionRow(
                    icon = Icons.Filled.Info,
                    title = if (isBn) "ভিডিও তথ্য (Video Information)" else "Video Information",
                    subtitle = if (isBn) "ভিউ, ভাষা, রেজোলিউশন ও চ্যানেল বিবরণ দেখুন" else "View metadata, stats, tags, and language details",
                    tag = "shorts_menu_info",
                    onClick = {
                        onDismiss()
                        onVideoInfo()
                    }
                )
            }
            if (!allowSave && !allowDownload && !allowPlaylist && !allowReport && !allowNotInterested && !allowVideoInfo) {
                Text(
                    text = if (isBn) "ওনার প্যানেল থেকে সব মেনু অপশন বর্তমানে বন্ধ রাখা হয়েছে।"
                    else "All menu options are currently disabled by the Owner Panel.",
                    color = Color.White.copy(alpha = 0.65f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ShortsMenuActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsPlaylistPickerSheet(
    short: VideoEntity,
    channelPlaylists: List<PlaylistEntity>,
    userSettings: TuboxUserSettingsState,
    hasChannel: Boolean,
    isBn: Boolean,
    onSelectChannelPlaylist: (PlaylistEntity) -> Unit,
    onSelectPersonalPlaylist: (String) -> Unit,
    onCreateChannelPlaylist: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newTitle by remember { mutableStateOf("") }
    val personalLists = remember(userSettings.personalPlaylistsCsv) {
        val existing = userSettings.personalPlaylists()
        if (existing.none { it.first.equals("Watch Later", ignoreCase = true) }) {
            listOf("Watch Later" to emptyList<String>()) + existing
        } else {
            existing
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF14141B),
        contentColor = Color.White,
        modifier = Modifier.testTag("shorts_playlist_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isBn) "প্লেলিস্টে সংরক্ষণ করুন" else "Add to Playlist",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            personalLists.forEach { (title, ids) ->
                val alreadyIn = short.id in ids
                Surface(
                    onClick = {
                        onSelectPersonalPlaylist(title)
                        onDismiss()
                    },
                    color = Color(0xFF1E1E28),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("shorts_personal_playlist_${title.lowercase().replace(" ", "_")}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            if (alreadyIn) Icons.Filled.PlaylistAddCheck else Icons.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = if (alreadyIn) TuboxEmerald else Color.White
                        )
                        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${ids.size}", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (hasChannel && channelPlaylists.isNotEmpty()) {
                Text(
                    text = if (isBn) "চ্যানেল প্লেলিস্ট" else "Channel Playlists",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.72f)
                )
                channelPlaylists.forEach { pl ->
                    Surface(
                        onClick = {
                            onSelectChannelPlaylist(pl)
                            onDismiss()
                        },
                        color = Color(0xFF1E1E28),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = TuboxAmber)
                            Text(pl.title, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    placeholder = {
                        Text(
                            if (isBn) "নতুন প্লেলিস্টের নাম..." else "New playlist name...",
                            color = Color.White.copy(alpha = 0.55f)
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = TuboxCrimson,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.weight(1f).testTag("shorts_new_playlist_input")
                )
                Button(
                    onClick = {
                        val clean = newTitle.trim()
                        if (clean.isNotEmpty()) {
                            if (hasChannel) onCreateChannelPlaylist(clean) else onSelectPersonalPlaylist(clean)
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("shorts_create_playlist_btn")
                ) {
                    Text(if (isBn) "তৈরি" else "Create")
                }
            }
        }
    }
}

@Composable
fun ShortsReportDialog(
    short: VideoEntity,
    isBn: Boolean,
    onSubmit: (reason: String, isCopyright: Boolean, proof: String) -> Unit,
    onDismiss: () -> Unit
) {
    val reasons = listOf(
        "Spam or misleading content",
        "Copyright infringement / stolen clip",
        "Harassment, hate, or harmful content",
        "Violent or graphic content"
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var isCopyright by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171720),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        icon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = TuboxCrimson) },
        title = { Text(if (isBn) "ভিডিও রিপোর্ট করুন" else "Report Short Video") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = short.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedReason = reason
                                isCopyright = reason.contains("Copyright", ignoreCase = true)
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedReason == reason,
                            onClick = {
                                selectedReason = reason
                                isCopyright = reason.contains("Copyright", ignoreCase = true)
                            }
                        )
                        Text(reason, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isBn) "অতিরিক্ত তথ্য (ঐচ্ছিক)" else "Additional details (optional)") },
                    modifier = Modifier.fillMaxWidth().testTag("shorts_report_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedReason, isCopyright, notes.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White),
                modifier = Modifier.testTag("shorts_report_submit_btn")
            ) {
                Text(if (isBn) "জমা দিন" else "Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বাতিল" else "Cancel", color = Color.White.copy(alpha = 0.8f))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortsVideoInfoSheet(
    short: VideoEntity,
    channel: ChannelEntity?,
    isBn: Boolean,
    onDismiss: () -> Unit
) {
    val dateLabel = remember(short.createdAt) {
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(short.createdAt))
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF14141B),
        contentColor = Color.White,
        modifier = Modifier.testTag("shorts_video_info_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isBn) "ভিডিও তথ্য" else "Video Information",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Text(short.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White)
            if (short.description.isNotBlank()) {
                Text(short.description, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoBadgeBox(if (isBn) "ভিউ" else "Views", formatCompactCount(short.views), Modifier.weight(1f))
                InfoBadgeBox(if (isBn) "লাইক" else "Likes", formatCompactCount(short.likes), Modifier.weight(1f))
                InfoBadgeBox(if (isBn) "শেয়ার" else "Shares", formatCompactCount(short.shares), Modifier.weight(1f))
            }
            Surface(color = Color(0xFF1D1D28), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoLine(if (isBn) "চ্যানেল" else "Channel", channel?.name ?: "YOU DVD Creator")
                    InfoLine(if (isBn) "ক্যাটাগরি" else "Category", short.category)
                    InfoLine(if (isBn) "ভাষা" else "Language", short.videoLanguage)
                    InfoLine(if (isBn) "প্রকাশের তারিখ" else "Published", short.releaseDate.ifBlank { dateLabel })
                    InfoLine(if (isBn) "অনুপাত ও কোয়ালিটি" else "Format", "${short.aspectRatio} • ${if (short.isHd) "HD" else "SD"}")
                    InfoLine(if (isBn) "রিমিক্স অনুমতি" else "Remix Allowed", if (short.allowRemix) "Yes" else "Off")
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun InfoBadgeBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFF1D1D28),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.64f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
fun ShortsRemixDialog(
    short: VideoEntity,
    isBn: Boolean,
    onSelectRemixAction: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF171720),
        titleContentColor = Color.White,
        textContentColor = Color.White,
        icon = { Icon(Icons.Filled.Loop, contentDescription = null, tint = TuboxCrimson) },
        title = { Text(if (isBn) "শর্ট ভিডিও রিমিক্স করুন" else "Remix Short Video") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isBn) "\"${short.title}\" দিয়ে নতুন রিমিক্স তৈরি করুন:"
                    else "Create a remix using \"${short.title}\":",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onSelectRemixAction()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "এই সাউন্ড দিয়ে শর্ট বানান" else "Use this Sound")
                }
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onSelectRemixAction()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.VideoCall, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "ডুয়েট / রিমিক্স ভিডিও আপলোড" else "Collab / Remix Video")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বাতিল" else "Close", color = Color.White)
            }
        }
    )
}
