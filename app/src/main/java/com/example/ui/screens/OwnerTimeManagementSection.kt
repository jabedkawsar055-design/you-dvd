package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.TimeManagementStrings
import com.example.model.AppLanguage
import com.example.model.TimeManagementFeatureKey
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

/**
 * STRICT OWNER-ONLY CONTROL PANEL:
 * Displays ONLY Feature Names and separate ON/OFF switches for Time Management features.
 * Personal user routines, tasks, schedules, and 7-day history are NEVER exposed here.
 */
@Composable
fun OwnerTimeManagementSection(
    vm: TuboxViewModel,
    language: AppLanguage,
    isBn: Boolean
) {
    val featureMap by vm.ownerTimeFeatures.collectAsStateWithLifecycle()
    val enabledCount = featureMap.values.count { it }
    val totalCount = TimeManagementFeatureKey.entries.size

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_time_management_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = OwnerNavyCard,
                border = BorderStroke(1.dp, OwnerBorderBlue),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = OwnerCyanNeon
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = TimeManagementStrings.ownerSectionTitle(language),
                                color = OwnerTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = if (isBn) "সক্রিয় ফিচার: $enabledCount / $totalCount"
                                else "Active Features: $enabledCount / $totalCount",
                                color = OwnerCyanNeon,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Surface(
                        color = OwnerNavyCardInner,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = OwnerGoldCrown,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = TimeManagementStrings.ownerPrivacyNote(language),
                                color = OwnerTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { vm.ownerToggleAllTimeFeatures(true) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("owner_tm_enable_all_btn"),
                            border = BorderStroke(1.dp, OwnerGreenActive)
                        ) {
                            Text(
                                text = if (isBn) "সব চালু (ON)" else "All ON",
                                color = OwnerGreenActive,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = { vm.ownerToggleAllTimeFeatures(false) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .testTag("owner_tm_disable_all_btn"),
                            border = BorderStroke(1.dp, OwnerRedOff)
                        ) {
                            Text(
                                text = if (isBn) "সব বন্ধ (OFF)" else "All OFF",
                                color = OwnerRedOff,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        items(TimeManagementFeatureKey.entries, key = { it.name }) { key ->
            val enabled = featureMap[key] ?: true
            val titleCurrent = TimeManagementStrings.featureTitle(key, language)
            val titleEn = TimeManagementStrings.featureTitle(key, AppLanguage.ENGLISH)
            val displayLabel = if (language == AppLanguage.ENGLISH) {
                titleEn
            } else {
                "$titleCurrent ($titleEn)"
            }

            Surface(
                color = OwnerNavyCard,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (enabled) OwnerGreenActive.copy(alpha = 0.45f) else OwnerBorderBlue.copy(alpha = 0.6f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayLabel,
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (enabled) {
                                if (isBn) "স্ট্যাটাস: চালু (ব্যবহারকারীরা দেখবেন)" else "Status: ON (Visible to Users)"
                            } else {
                                if (isBn) "স্ট্যাটাস: বন্ধ (ব্যবহারকারীর ডেটা সুরক্ষিত থাকবে)" else "Status: OFF (Hidden — User data preserved)"
                            },
                            color = if (enabled) OwnerGreenActive else OwnerRedOff,
                            fontSize = 11.sp
                        )
                    }

                    Switch(
                        checked = enabled,
                        onCheckedChange = { next -> vm.ownerToggleTimeFeature(key, next) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = OwnerGreenActive,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = OwnerRedOff.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier.testTag("owner_tm_switch_${key.name.lowercase()}")
                    )
                }
            }
        }
    }
}
