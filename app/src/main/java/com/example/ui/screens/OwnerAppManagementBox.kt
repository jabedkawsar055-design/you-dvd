package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.data.local.AppDeviceEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.UserEntity
import com.example.ui.theme.TuboxEmerald
import com.example.ui.theme.TuboxViolet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerAppManagementBox(
    users: List<UserEntity>,
    channels: List<ChannelEntity>,
    devices: List<AppDeviceEntity>,
    isBn: Boolean,
    onToggleDeviceActive: (deviceId: String, active: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val signedInUsersCount = users.size
    val activeAccountsCount = users.count { !it.isBlocked }
    val regularUsersCount = users.count { !it.isAppOwner && !it.isAdmin }
    val createdChannelsCount = channels.size
    val verifiedChannelsCount = channels.count { it.isVerified }
    val activeDevicesCount = devices.count { it.isActive }
    val totalDevicesCount = devices.size

    val dateFormatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("owner_app_management_box")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Devices,
                        contentDescription = if (isBn) "অ্যাপ ম্যানেজমেন্ট" else "App Management",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(10.dp).size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "অ্যাপ ম্যানেজমেন্ট" else "অ্যাপ ম্যানেজমেন্ট (App Management)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) {
                            "মোট সাইন-ইন, চ্যানেল তৈরি ও পরিচালনাকারী ডিভাইসের তথ্য"
                        } else {
                            "Signed-in users, created channels & active devices operating the app"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = TuboxEmerald.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = if (isBn) "লাইভ" else "LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = TuboxEmerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppMgmtMetricTile(
                    title = if (isBn) "সাইন-ইন করেছে" else "Signed-In",
                    value = signedInUsersCount.toString(),
                    subtitle = if (isBn) "সাধারণ: $regularUsersCount • সক্রিয়: $activeAccountsCount" else "Users: $regularUsersCount • Active: $activeAccountsCount",
                    icon = Icons.Filled.HowToReg,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("app_mgmt_signed_in_count")
                )
                AppMgmtMetricTile(
                    title = if (isBn) "চ্যানেল তৈরি" else "Channels",
                    value = createdChannelsCount.toString(),
                    subtitle = if (isBn) "ভেরিফাইড: $verifiedChannelsCount" else "Verified: $verifiedChannelsCount",
                    icon = Icons.Filled.Tv,
                    accent = TuboxViolet,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("app_mgmt_channels_count")
                )
                AppMgmtMetricTile(
                    title = if (isBn) "ডিভাইস চালু" else "Devices",
                    value = activeDevicesCount.toString(),
                    subtitle = if (isBn) "মোট ডিভাইস: $totalDevicesCount" else "Total: $totalDevicesCount",
                    icon = Icons.Filled.PhoneAndroid,
                    accent = TuboxEmerald,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("app_mgmt_devices_count")
                )
            }

            OutlinedButton(
                onClick = { expanded = !expanded },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("app_mgmt_toggle_details_btn")
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (expanded) {
                        if (isBn) "বিস্তারিত তথ্য লুকান" else "Hide Device & Account Details"
                    } else {
                        if (isBn) "ডিভাইস ও বিস্তারিত তথ্য দেখুন (${devices.size})" else "View Devices & Details (${devices.size})"
                    }
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider()
                    Text(
                        text = if (isBn) {
                            "অ্যাপ পরিচালনাকারী ডিভাইসসমূহ ($activeDevicesCount সক্রিয় / $totalDevicesCount মোট)"
                        } else {
                            "Operating Devices ($activeDevicesCount Active / $totalDevicesCount Total)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (devices.isEmpty()) {
                        Text(
                            text = if (isBn) "এখনও কোনো ডিভাইস নিবন্ধিত হয়নি।" else "No devices recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        devices.forEach { device ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (device.isActive) TuboxEmerald.copy(alpha = 0.4f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Smartphone,
                                        contentDescription = null,
                                        tint = if (device.isActive) TuboxEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = device.deviceName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val userLabel = if (device.activeUserEmail.isNotBlank()) {
                                            "${device.activeUserName} (${device.activeUserEmail})"
                                        } else {
                                            device.activeUserName
                                        }
                                        Text(
                                            text = "${device.osVersion} • $userLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = (if (isBn) "সর্বশেষ সক্রিয়: " else "Last active: ") +
                                                dateFormatter.format(Date(device.lastActiveAt)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = device.isActive,
                                        onCheckedChange = { checked ->
                                            onToggleDeviceActive(device.deviceId, checked)
                                        },
                                        modifier = Modifier.testTag("app_mgmt_device_switch_${device.deviceId}")
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                    Text(
                        text = if (isBn) {
                            "চ্যানেল ও সাইন-ইন সারাংশ: $signedInUsersCount জন অ্যাকাউন্টধারী • $createdChannelsCount টি চ্যানেল"
                        } else {
                            "Account & Channel Summary: $signedInUsersCount signed-in users • $createdChannelsCount channels created"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AppMgmtMetricTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
