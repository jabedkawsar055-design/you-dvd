package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.VideoEntity
import com.example.localization.TuboxUiStrings
import com.example.model.PublishStatus

@Composable
fun CustomizeChannelDialog(
    channel: ChannelEntity,
    channelVideos: List<VideoEntity>,
    strings: TuboxUiStrings,
    availableCategories: List<String> = listOf("Movie & Drama", "Entertainment", "Music", "Tech", "Gaming", "Education", "News", "Sports", "Cooking", "Business", "Vlogs"),
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        handle: String,
        description: String,
        category: String,
        linksCsv: String,
        location: String,
        featuredVideoId: String,
        avatarUri: String,
        bannerUri: String,
        businessBox: String,
        businessEmail: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(channel.name) }
    var handle by remember { mutableStateOf(channel.handle) }
    var description by remember { mutableStateOf(channel.description) }
    var category by remember { mutableStateOf(channel.category) }
    var linksCsv by remember { mutableStateOf(channel.linksCsv) }
    var location by remember { mutableStateOf(channel.location) }
    var featuredVideoId by remember { mutableStateOf(channel.featuredVideoId) }
    var avatarUri by remember { mutableStateOf(channel.avatarUri) }
    var bannerUri by remember { mutableStateOf(channel.bannerUri) }
    var businessBox by remember { mutableStateOf(channel.businessCollabBox) }
    var businessEmail by remember { mutableStateOf(channel.businessContactEmail) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { avatarUri = it.toString() }
    }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { bannerUri = it.toString() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize Channel (YouTube Style)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Channel Name *") }, singleLine = true)
                OutlinedTextField(value = handle, onValueChange = { handle = it }, label = { Text("Handle (e.g. @mychannel)") }, singleLine = true)
                Text("Channel Category", style = MaterialTheme.typography.labelLarge)
                val categoryOptions = availableCategories
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categoryOptions) { cat ->
                        FilterChip(
                            selected = category.equals(cat, ignoreCase = true),
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Selected Category") }, singleLine = true)
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Country / Location") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Channel Description / Bio") }, minLines = 2)
                OutlinedTextField(value = linksCsv, onValueChange = { linksCsv = it }, label = { Text("External Links (comma separated)") }, singleLine = true)

                if (channelVideos.isNotEmpty()) {
                    Text("Featured Channel Trailer Video", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = featuredVideoId.isBlank(),
                                onClick = { featuredVideoId = "" },
                                label = { Text("Auto Latest") }
                            )
                        }
                        items(channelVideos.take(6)) { v ->
                            FilterChip(
                                selected = featuredVideoId == v.id,
                                onClick = { featuredVideoId = v.id },
                                label = { Text(v.title.take(18)) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = businessEmail,
                    onValueChange = { businessEmail = it },
                    label = { Text("Brand / Sponsor Contact Email") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = businessBox,
                    onValueChange = { businessBox = it },
                    label = { Text("Sponsorship & Product Shipping Box") },
                    minLines = 2
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (avatarUri.isBlank()) "Pick Logo" else "Logo Ready")
                    }
                    OutlinedButton(
                        onClick = { bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (bannerUri.isBlank()) "Pick Banner" else "Banner Ready")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    name, handle, description, category, linksCsv, location,
                    featuredVideoId, avatarUri, bannerUri, businessBox, businessEmail
                )
            }) {
                Text(strings.saveChanges)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditChannelVideoDialog(
    video: VideoEntity,
    playlists: List<PlaylistEntity>,
    onDismiss: () -> Unit,
    onSave: (title: String, tagline: String, description: String, publishStatus: PublishStatus, playlistId: String) -> Unit
) {
    var title by remember { mutableStateOf(video.title) }
    var tagline by remember { mutableStateOf(video.tagline) }
    var description by remember { mutableStateOf(video.description) }
    var status by remember { mutableStateOf(video.publishStatus) }
    var playlistId by remember { mutableStateOf(video.playlistId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Video Details") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title *") }, singleLine = true)
                OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, minLines = 2)
                Text("Visibility", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PublishStatus.entries) { ps ->
                        FilterChip(
                            selected = status == ps,
                            onClick = { status = ps },
                            label = { Text(ps.displayName) }
                        )
                    }
                }
                if (playlists.isNotEmpty()) {
                    Text("Playlist", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = playlistId.isBlank(),
                                onClick = { playlistId = "" },
                                label = { Text("None") }
                            )
                        }
                        items(playlists) { pl ->
                            FilterChip(
                                selected = playlistId == pl.id,
                                onClick = { playlistId = pl.id },
                                label = { Text(pl.title) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, tagline, description, status, playlistId) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CreateCommunityPostDialog(
    onDismiss: () -> Unit,
    onPost: (text: String, imageUri: String, pollA: String, pollB: String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf("") }
    var includePoll by remember { mutableStateOf(false) }
    var pollA by remember { mutableStateOf("") }
    var pollB by remember { mutableStateOf("") }

    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { imageUri = it.toString() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Community Post") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Share an update or ask subscribers...") },
                    minLines = 3
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        imgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Text(if (imageUri.isBlank()) "Attach Image" else "Image Added")
                    }
                    FilterChip(
                        selected = includePoll,
                        onClick = { includePoll = !includePoll },
                        label = { Text("Add Poll") }
                    )
                }
                if (includePoll) {
                    OutlinedTextField(value = pollA, onValueChange = { pollA = it }, label = { Text("Poll Option 1") }, singleLine = true)
                    OutlinedTextField(value = pollB, onValueChange = { pollB = it }, label = { Text("Poll Option 2") }, singleLine = true)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onPost(text, imageUri, if (includePoll) pollA else "", if (includePoll) pollB else "")
            }) { Text("Post") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
