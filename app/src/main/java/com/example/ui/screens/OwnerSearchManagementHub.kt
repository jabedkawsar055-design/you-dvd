package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.ExternalSearchCredentials
import com.example.cloud.ExternalSearchProvider
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerSearchManagementHub(
    vm: TuboxViewModel,
    isBn: Boolean
) {
    val searchConfig by vm.searchSystemConfig.collectAsStateWithLifecycle()
    val indexEntries by vm.searchIndexEntries.collectAsStateWithLifecycle()
    val extKeyStatus by vm.externalSearchKeyStatus.collectAsStateWithLifecycle()
    val timeFmt = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()) }

    var extEndpoint by remember(searchConfig.externalHostOrAppId) { mutableStateOf(searchConfig.externalHostOrAppId) }
    var extIndexName by remember(searchConfig.externalIndexName) { mutableStateOf(searchConfig.externalIndexName) }
    var extApiKey by remember { mutableStateOf("") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Master Search & Index Health
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.ManageSearch, contentDescription = null, tint = TuboxCrimson)
                        Text(
                            text = if (isBn) "সার্চ ম্যানেজমেন্ট ও ইনডেক্স হেলথ" else "Search Management & Index Health",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isBn) "অ্যাপ সার্চ চালু / বন্ধ (Master)" else "Master Search ON / OFF", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (searchConfig.masterSearchEnabled) "সার্চ চালু — হোমপেজে ফলাফল প্রদর্শিত হচ্ছে" else "সার্চ বন্ধ — হোমপেজে সার্চ নিষ্ক্রিয়",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = searchConfig.masterSearchEnabled,
                            onCheckedChange = { enabled ->
                                vm.ownerUpdateSearchConfig(searchConfig.copy(masterSearchEnabled = enabled))
                            },
                            modifier = Modifier.testTag("owner_master_search_switch")
                        )
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(if (isBn) "মোট ইনডেক্সকৃত ডকুমেন্ট" else "Indexed Documents", style = MaterialTheme.typography.labelSmall)
                            Text(
                                "${indexEntries.size} (Sync count: ${searchConfig.indexedItemCount})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TuboxEmerald
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(if (isBn) "সর্বশেষ আপডেট" else "Last Indexed", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = if (searchConfig.lastIndexedAt > 0L) timeFmt.format(Date(searchConfig.lastIndexedAt)) else "Never",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    Text(
                        text = "স্ট্যাটাস: ${searchConfig.lastIndexingStatus}${if (searchConfig.lastErrorMessage.isNotBlank()) " • Error: ${searchConfig.lastErrorMessage}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (searchConfig.lastErrorMessage.isBlank()) TuboxEmerald else TuboxCrimson
                    )

                    Button(
                        onClick = { vm.rebuildSearchIndex() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("owner_reindex_search_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "সম্পূর্ণ সার্চ ইনডেক্স রি-ইনডেক্স করুন" else "Rebuild Full Search Index Now")
                    }
                }
            }
        }

        // 2. Category Toggles (8 Categories)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isBn) "সার্চ ক্যাটাগরি নিয়ন্ত্রণ (ON/OFF)" else "Search Categories Control",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    SearchToggleRow("Videos", searchConfig.catVideosEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(catVideosEnabled = it))
                    }
                    SearchToggleRow("Shorts", searchConfig.catShortsEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(catShortsEnabled = it))
                    }
                    SearchToggleRow("Channels", searchConfig.catChannelsEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(catChannelsEnabled = it))
                    }
                    SearchToggleRow("Live", searchConfig.catLiveEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(catLiveEnabled = it))
                    }
                    SearchToggleRow("Playlists", searchConfig.catPlaylistsEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(catPlaylistsEnabled = it))
                    }
                    SearchToggleRow("Posts", searchConfig.catPostsEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(catPostsEnabled = it))
                    }
                    SearchToggleRow("Hashtags (#)", searchConfig.catHashtagsEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(catHashtagsEnabled = it))
                    }
                }
            }
        }

        // 3. Working Filter Toggles (8 Filters)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isBn) "সার্চ ফিল্টার নিয়ন্ত্রণ (ON/OFF)" else "Search Filters Control",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    SearchToggleRow("Relevance (প্রাসঙ্গিকতা)", searchConfig.filterRelevanceEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(filterRelevanceEnabled = it))
                    }
                    SearchToggleRow("Popularity (জনপ্রিয়তা)", searchConfig.filterPopularityEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(filterPopularityEnabled = it))
                    }
                    SearchToggleRow("Latest (সর্বশেষ)", searchConfig.filterLatestEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(filterLatestEnabled = it))
                    }
                    SearchToggleRow("Upload Date (আজ/সপ্তাহ/মাস)", searchConfig.filterDateEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(filterDateEnabled = it))
                    }
                    SearchToggleRow("Duration (<4m / 4-20m / >20m)", searchConfig.filterDurationEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(filterDurationEnabled = it))
                    }
                    SearchToggleRow("Live Filter", searchConfig.filterLiveEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(filterLiveEnabled = it))
                    }
                    SearchToggleRow("HD Filter", searchConfig.filterHdEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(filterHdEnabled = it))
                    }
                    SearchToggleRow("Subtitles (CC) Filter", searchConfig.filterSubtitlesEnabled) {
                        vm.ownerUpdateSearchConfig(searchConfig.copy(filterSubtitlesEnabled = it))
                    }
                }
            }
        }

        // 4. Ranking Weights & Optional Algolia / Typesense Config
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "র‍্যাংকিং গুরুত্ব ও সার্চ ইঞ্জিন প্রোভাইডার" else "Ranking Weights & Search Provider",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Relevance Weight: ${(searchConfig.weightRelevance * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = searchConfig.weightRelevance,
                        onValueChange = {
                            vm.ownerUpdateSearchConfig(searchConfig.copy(weightRelevance = it))
                        },
                        valueRange = 0.05f..1.0f
                    )
                    Text("Popularity Weight: ${(searchConfig.weightPopularity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = searchConfig.weightPopularity,
                        onValueChange = {
                            vm.ownerUpdateSearchConfig(searchConfig.copy(weightPopularity = it))
                        },
                        valueRange = 0.05f..1.0f
                    )
                    Text("Recency Weight: ${(searchConfig.weightRecency * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = searchConfig.weightRecency,
                        onValueChange = {
                            vm.ownerUpdateSearchConfig(searchConfig.copy(weightRecency = it))
                        },
                        valueRange = 0.05f..1.0f
                    )

                    HorizontalDivider()
                    Text("Search Engine Provider", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExternalSearchProvider.entries) { prov ->
                            FilterChip(
                                selected = searchConfig.externalEngineMode == prov.name,
                                onClick = {
                                    vm.ownerUpdateSearchConfig(searchConfig.copy(externalEngineMode = prov.name))
                                },
                                label = { Text(prov.name) }
                            )
                        }
                    }

                    val selectedProvider = runCatching {
                        ExternalSearchProvider.valueOf(searchConfig.externalEngineMode)
                    }.getOrDefault(ExternalSearchProvider.LOCAL_AND_FIRESTORE)
                    val extStatus = remember(selectedProvider, extEndpoint, extApiKey, extIndexName, extKeyStatus) {
                        vm.evaluateExternalSearchStatus(
                            ExternalSearchCredentials(
                                provider = selectedProvider,
                                appIdOrHost = extEndpoint,
                                apiKey = extApiKey,
                                indexName = extIndexName
                            )
                        )
                    }
                    Text(
                        text = extStatus.statusTextBn,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (extStatus.configured) TuboxEmerald else TuboxAmber
                    )
                    if (selectedProvider != ExternalSearchProvider.LOCAL_AND_FIRESTORE) {
                        if (extKeyStatus.hasKey) {
                            Text(
                                text = if (isBn) "সংরক্ষিত API Key (Keystore): ${extKeyStatus.maskedKey}" else "Saved Key (Keystore): ${extKeyStatus.maskedKey}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TuboxEmerald
                            )
                        }
                        OutlinedTextField(
                            value = extEndpoint,
                            onValueChange = { extEndpoint = it },
                            label = { Text("Algolia App ID / Typesense Host URL") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = extIndexName,
                            onValueChange = { extIndexName = it },
                            label = { Text("Index Name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = extApiKey,
                            onValueChange = { extApiKey = it },
                            label = { Text(if (extKeyStatus.hasKey) "নতুন API Key (ঐচ্ছিক)" else "Search Admin / API Key") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    vm.ownerSaveExternalSearchConfig(
                                        newConfig = searchConfig.copy(
                                            externalHostOrAppId = extEndpoint.trim(),
                                            externalIndexName = extIndexName.trim().ifBlank { "tubox_search_index" }
                                        ),
                                        apiKeyInput = extApiKey,
                                        onSaved = { extApiKey = "" }
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("owner_ext_search_save_btn")
                            ) {
                                Text(if (isBn) "কনফিগারেশন সেভ করুন" else "Save Configuration")
                            }
                            if (extKeyStatus.hasKey) {
                                TextButton(
                                    onClick = { vm.ownerClearExternalSearchApiKey() },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("owner_ext_search_clear_key_btn")
                                ) {
                                    Text(if (isBn) "Key মুছুন" else "Clear Key", color = TuboxCrimson)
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
private fun SearchToggleRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}
