package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.PlatformConfigEntity
import com.example.ui.theme.BrandVibrantPurple
import com.example.ui.theme.TuboxEmerald
import com.example.ui.theme.TuboxViolet
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun HomeFeedArrangementControlCard(
    vm: TuboxViewModel,
    config: PlatformConfigEntity,
    isBn: Boolean,
    canEdit: Boolean,
    modifier: Modifier = Modifier
) {
    var enabled by remember(config.homeFeedArrangementEnabled) {
        mutableStateOf(config.homeFeedArrangementEnabled)
    }
    var shortsCountText by remember(config.homeFeedShortsCount) {
        mutableStateOf(config.homeFeedShortsCount.coerceIn(1, 15).toString())
    }
    var longsCountText by remember(config.homeFeedLongsCount) {
        mutableStateOf(config.homeFeedLongsCount.coerceIn(1, 15).toString())
    }
    var repeatEnabled by remember(config.homeFeedRepeatEnabled) {
        mutableStateOf(config.homeFeedRepeatEnabled)
    }

    val parsedShorts = shortsCountText.toIntOrNull()?.coerceIn(1, 15) ?: config.homeFeedShortsCount.coerceIn(1, 15)
    val parsedLongs = longsCountText.toIntOrNull()?.coerceIn(1, 15) ?: config.homeFeedLongsCount.coerceIn(1, 15)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, BrandVibrantPurple.copy(alpha = 0.28f)),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_feed_arrangement_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = BrandVibrantPurple.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ViewAgenda,
                        contentDescription = null,
                        tint = BrandVibrantPurple,
                        modifier = Modifier.padding(8.dp).size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "হোম ফিড বিন্যাস (Home Feed Arrangement)" else "Home Feed Arrangement",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) {
                            "সাধারণ ব্যবহারকারীর হোম পেজে শর্টস ও লং ভিডিও দেখানোর ধারা নির্ধারণ করুন"
                        } else {
                            "Configure repeating Shorts and Long video block counts on the General User Home Page"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = BrandVibrantPurple.copy(alpha = 0.10f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = null,
                        tint = TuboxViolet,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (!enabled) {
                            if (isBn) "স্ট্যান্ডার্ড বিন্যাস চালু (উপরে শর্টস, নিচে লং ভিডিও)" else "Standard Layout (Single Shorts strip + Long feed)"
                        } else if (repeatEnabled) {
                            if (isBn) {
                                "চলমান ধারা: $parsedShorts টি শর্ট -> $parsedLongs টি লং -> $parsedShorts টি শর্ট -> $parsedLongs টি লং (ক্রমাগত)"
                            } else {
                                "Active Cycle: $parsedShorts Shorts -> $parsedLongs Long -> $parsedShorts Shorts -> $parsedLongs Long"
                            }
                        } else {
                            if (isBn) {
                                "একবার বিন্যাস: $parsedShorts টি শর্ট -> সব লং ভিডিও"
                            } else {
                                "Single Block: $parsedShorts Shorts -> All Long Videos"
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("home_feed_arrangement_preview_text")
                    )
                }
            }

            if (canEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "কাস্টম ফিড বিন্যাস চালু রাখুন" else "Enable Feed Arrangement",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isBn) "বন্ধ করলে হোমের প্রচলিত লেআউট প্রদর্শিত হবে" else "Turn off to use the single-strip Home feed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = {
                            enabled = it
                            vm.ownerUpdateHomeFeedArrangement(
                                enabled = it,
                                shortsCount = parsedShorts,
                                longsCount = parsedLongs,
                                repeatEnabled = repeatEnabled
                            )
                        },
                        modifier = Modifier.testTag("home_feed_arrangement_enable_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "ক্রমাগত পুনরাবৃত্তি (Repeat Cycle)" else "Continuous Repeat Pattern",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isBn) "নিচে স্ক্রল করলেও শর্টস-লং ধারাটি চলতেই থাকবে" else "Repeats Shorts and Long blocks continuously on scroll",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = repeatEnabled,
                        enabled = enabled,
                        onCheckedChange = {
                            repeatEnabled = it
                            vm.ownerUpdateHomeFeedArrangement(
                                enabled = enabled,
                                shortsCount = parsedShorts,
                                longsCount = parsedLongs,
                                repeatEnabled = it
                            )
                        },
                        modifier = Modifier.testTag("home_feed_arrangement_repeat_switch")
                    )
                }

                HorizontalDivider()

                Text(
                    text = if (isBn) "প্রতি ব্লকে শর্ট ভিডিওর সংখ্যা (১–১৫):" else "Shorts per Block (1–15):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            val next = (parsedShorts - 1).coerceAtLeast(1)
                            shortsCountText = next.toString()
                        },
                        enabled = enabled && parsedShorts > 1,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_feed_shorts_dec_btn")
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease Shorts Count")
                    }
                    OutlinedTextField(
                        value = shortsCountText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            shortsCountText = digits
                        },
                        enabled = enabled,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text(if (isBn) "শর্ট সংখ্যা" else "Shorts") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_feed_shorts_count_input")
                    )
                    FilledTonalIconButton(
                        onClick = {
                            val next = (parsedShorts + 1).coerceAtMost(15)
                            shortsCountText = next.toString()
                        },
                        enabled = enabled && parsedShorts < 15,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_feed_shorts_inc_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase Shorts Count")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(2, 3, 4, 5, 6)) { preset ->
                        FilterChip(
                            selected = parsedShorts == preset,
                            enabled = enabled,
                            onClick = { shortsCountText = preset.toString() },
                            label = { Text(if (isBn) "$preset টি শর্ট" else "$preset Shorts") },
                            modifier = Modifier.testTag("home_feed_shorts_chip_$preset")
                        )
                    }
                }

                Text(
                    text = if (isBn) "প্রতি ব্লকে লং ভিডিওর সংখ্যা (১–১৫):" else "Long Videos per Block (1–15):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            val next = (parsedLongs - 1).coerceAtLeast(1)
                            longsCountText = next.toString()
                        },
                        enabled = enabled && parsedLongs > 1,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_feed_longs_dec_btn")
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease Long Video Count")
                    }
                    OutlinedTextField(
                        value = longsCountText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            longsCountText = digits
                        },
                        enabled = enabled,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text(if (isBn) "লং সংখ্যা" else "Long Videos") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_feed_longs_count_input")
                    )
                    FilledTonalIconButton(
                        onClick = {
                            val next = (parsedLongs + 1).coerceAtMost(15)
                            longsCountText = next.toString()
                        },
                        enabled = enabled && parsedLongs < 15,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_feed_longs_inc_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase Long Video Count")
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(1, 2, 3, 4, 5)) { preset ->
                        FilterChip(
                            selected = parsedLongs == preset,
                            enabled = enabled,
                            onClick = { longsCountText = preset.toString() },
                            label = { Text(if (isBn) "$preset টি লং" else "$preset Long") },
                            modifier = Modifier.testTag("home_feed_longs_chip_$preset")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val sCount = shortsCountText.toIntOrNull()?.coerceIn(1, 15) ?: 3
                            val lCount = longsCountText.toIntOrNull()?.coerceIn(1, 15) ?: 2
                            shortsCountText = sCount.toString()
                            longsCountText = lCount.toString()
                            vm.ownerUpdateHomeFeedArrangement(
                                enabled = enabled,
                                shortsCount = sCount,
                                longsCount = lCount,
                                repeatEnabled = repeatEnabled
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandVibrantPurple),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("home_feed_arrangement_save_btn")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "বিন্যাস সেভ করুন" else "Save Arrangement")
                    }
                    OutlinedButton(
                        onClick = {
                            enabled = true
                            repeatEnabled = true
                            shortsCountText = "3"
                            longsCountText = "2"
                            vm.ownerUpdateHomeFeedArrangement(
                                enabled = true,
                                shortsCount = 3,
                                longsCount = 2,
                                repeatEnabled = true
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("home_feed_arrangement_reset_btn")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("3 / 2")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = TuboxEmerald.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (isBn) "শর্টস প্রতি ব্লক" else "Shorts / Block",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${config.homeFeedShortsCount}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = BrandVibrantPurple.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (isBn) "লং প্রতি ব্লক" else "Longs / Block",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${config.homeFeedLongsCount}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = if (isBn) {
                        "এই গ্লোবাল হোম ফিড বিন্যাসটি অ্যাপ মালিক (App Owner) দ্বারা পরিচালিত ও সংরক্ষিত।"
                    } else {
                        "Global Home Feed Arrangement is managed by the App Owner and synced across the Home feed."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
