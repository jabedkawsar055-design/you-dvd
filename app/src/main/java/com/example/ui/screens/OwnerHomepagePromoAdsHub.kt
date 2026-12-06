package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import com.example.data.local.HomePromoAdEntity
import com.example.model.PromoCtaType
import com.example.model.PromoPlacement
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun OwnerHomepagePromoAdsHub(
    vm: TuboxViewModel,
    isBn: Boolean
) {
    val promos by vm.allHomePromoAds.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var mediaType by remember { mutableStateOf("IMAGE") } // "IMAGE" or "VIDEO"
    var mediaUri by remember { mutableStateOf("") }
    var targetLink by remember { mutableStateOf("") }
    var selectedCta by remember { mutableStateOf(PromoCtaType.VISIT) }
    var selectedPlacement by remember { mutableStateOf(PromoPlacement.TOP) }
    var scheduleDaysStr by remember { mutableStateOf("7") }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { mediaUri = it.toString() }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = TuboxCrimson)
                        Text(
                            text = if (isBn) "হোমপেজ প্রোমোশন বিজ্ঞাপন তৈরি করুন" else "Create Homepage Promotion Ad",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isBn) "বিজ্ঞাপনের শিরোনাম *" else "Promo Title *") },
                        modifier = Modifier.fillMaxWidth().testTag("promo_title_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(if (isBn) "বিজ্ঞাপনের বিবরণ" else "Description") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    OutlinedTextField(
                        value = targetLink,
                        onValueChange = { targetLink = it },
                        label = { Text(if (isBn) "টার্গেট লিংক / ভিডিও ID *" else "Target URL or Video ID *") },
                        placeholder = { Text("https://example.com অথবা vid_sample_01") },
                        modifier = Modifier.fillMaxWidth().testTag("promo_target_link_input"),
                        singleLine = true
                    )

                    Text(if (isBn) "মিডিয়া ধরন (ছবি বা ভিডিও)" else "Media Type", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("IMAGE", "VIDEO").forEach { mt ->
                            FilterChip(
                                selected = mediaType == mt,
                                onClick = { mediaType = mt },
                                label = { Text(mt) }
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val visualType = if (mediaType == "VIDEO") {
                                    ActivityResultContracts.PickVisualMedia.VideoOnly
                                } else {
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                }
                                mediaPicker.launch(PickVisualMediaRequest(visualType))
                            }
                        ) {
                            Text(if (mediaUri.isBlank()) "ফাইল বেছে নিন" else "মিডিয়া নির্বাচিত")
                        }
                    }
                    OutlinedTextField(
                        value = mediaUri,
                        onValueChange = { mediaUri = it },
                        label = { Text("Media URL (ঐচ্ছিক)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Text("CTA Button", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PromoCtaType.entries.forEach { cta ->
                            FilterChip(
                                selected = selectedCta == cta,
                                onClick = { selectedCta = cta },
                                label = { Text(cta.labelEn) }
                            )
                        }
                    }

                    Text("Placement", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PromoPlacement.entries) { pl ->
                            FilterChip(
                                selected = selectedPlacement == pl,
                                onClick = { selectedPlacement = pl },
                                label = { Text(pl.name) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = scheduleDaysStr,
                        onValueChange = { scheduleDaysStr = it.filter { c -> c.isDigit() } },
                        label = { Text(if (isBn) "প্রচার সময়সীমা (দিন)" else "Schedule Duration (Days)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Button(
                        onClick = {
                            val now = System.currentTimeMillis()
                            val days = (scheduleDaysStr.toLongOrNull() ?: 7L).coerceIn(1L, 365L)
                            vm.ownerUpsertHomePromoAd(
                                HomePromoAdEntity(
                                    id = "",
                                    title = title,
                                    description = description,
                                    mediaType = mediaType,
                                    mediaUri = mediaUri,
                                    targetLink = targetLink,
                                    ctaType = selectedCta.name,
                                    placementPosition = selectedPlacement.name,
                                    isEnabled = true,
                                    startAtMs = now,
                                    endAtMs = now + days * 86_400_000L
                                )
                            ) {
                                title = ""
                                description = ""
                                targetLink = ""
                                mediaUri = ""
                            }
                        },
                        enabled = title.isNotBlank() && targetLink.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("promo_create_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "হোমপেজ প্রোমো প্রকাশ করুন" else "Publish Homepage Promo Ad")
                    }
                }
            }
        }

        item {
            Text(
                text = if (isBn) "সক্রিয় ও নির্ধারিত হোমপেজ প্রোমোসমূহ (${promos.size})" else "All Homepage Promo Ads (${promos.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(promos, key = { it.id }) { ad ->
            val ctr = if (ad.impressions > 0L) (ad.clicks * 100.0 / ad.impressions) else 0.0
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ad.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${ad.placementPosition} • ${ad.ctaType} • ${ad.mediaType}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TuboxAmber
                            )
                        }
                        Switch(
                            checked = ad.isEnabled,
                            onCheckedChange = { vm.ownerToggleHomePromoAd(ad.id, it) }
                        )
                    }
                    Text(
                        text = "Impressions: ${ad.impressions} • Clicks: ${ad.clicks} • CTR: ${"%.1f".format(ctr)}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = TuboxEmerald
                    )
                    Text(
                        text = "Target: ${ad.targetLink}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { vm.ownerDeleteHomePromoAd(ad.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = TuboxCrimson, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "মুছুন" else "Delete", color = TuboxCrimson)
                        }
                    }
                }
            }
        }
    }
}
