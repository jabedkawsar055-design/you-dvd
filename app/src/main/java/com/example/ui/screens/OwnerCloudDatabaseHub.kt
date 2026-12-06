package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerCloudDatabaseHub(
    vm: TuboxViewModel,
    isBn: Boolean
) {
    val health by vm.cloudHealthSnapshot.collectAsStateWithLifecycle()
    val cloudLogs by vm.cloudActivityLogs.collectAsStateWithLifecycle()
    val users by vm.allUsers.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val videos by vm.allVideos.collectAsStateWithLifecycle()
    val stories by vm.activeStories.collectAsStateWithLifecycle()
    val promoAds by vm.allHomePromoAds.collectAsStateWithLifecycle()
    val indexEntries by vm.searchIndexEntries.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val inactivePolicy by vm.inactiveChannelPolicy.collectAsStateWithLifecycle()
    val inactiveMetrics by vm.inactiveDashboardMetrics.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.ownerProbeCloudHealth()
    }

    val timeFmt = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CloudQueue, contentDescription = null, tint = TuboxEmerald)
                        Text(
                            text = if (isBn) "ক্লাউড ও ডাটাবেজ লাইভ হেলথ" else "Cloud & Database Live Health",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val snap = health
                    if (snap == null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        CloudStatusLine("Firebase App", snap.firebaseAppInitialized, if (snap.firebaseAppInitialized) "সক্রিয়" else "অকার্যকর")
                        CloudStatusLine(
                            "Google Auth (Firebase)",
                            snap.authSignedIn,
                            if (snap.authSignedIn) "সংযুক্ত (${snap.authEmail.ifBlank { snap.authUid }})" else "সাইন-ইন বাকি (লগইন করে সিঙ্ক করুন)"
                        )
                        CloudStatusLine("Cloud Firestore DB", snap.firestoreConnected, snap.firestoreMessageBn)
                        CloudStatusLine("Firebase App Check", snap.appCheckActive, if (snap.appCheckActive) "Debug/Play Integrity সক্রিয়" else "অকার্যকর")
                        CloudStatusLine(
                            "Firebase AI Logic (Gemini)",
                            snap.aiLogicReady,
                            if (snap.aiLogicReady) "gemini-3.8-flash প্রস্তুত (Firebase AI Logic)" else "Firebase AI Logic নিষ্ক্রিয়"
                        )
                        CloudStatusLine("Video Storage Bucket", false, "${snap.storageBucketName}: ${snap.storageStatusBn}")
                        CloudStatusLine("Cloud Functions", false, snap.cloudFunctionsStatusBn)
                        CloudStatusLine("Cloud Sync Master", config.cloudSyncEnabled, if (config.cloudSyncEnabled) "ON" else "OFF (মাস্টার কন্ট্রোল থেকে)")
                        if (snap.lastSyncedAtMs > 0L) {
                            Text(
                                text = "সর্বশেষ যাচাই: ${timeFmt.format(Date(snap.lastSyncedAtMs))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TuboxEmerald
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { vm.ownerProbeCloudHealth() },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("owner_probe_cloud_btn")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "হেলথ যাচাই" else "Probe Health")
                        }
                        Button(
                            onClick = { vm.ownerSyncAllToCloud() },
                            enabled = config.cloudSyncEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("owner_sync_all_cloud_btn")
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "সব Firestore সিঙ্ক" else "Sync All to Cloud")
                        }
                    }
                }
            }
        }

        // Database Entity Metrics
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isBn) "ডাটাবেজ রেকর্ড পরিসংখ্যান (Room + Firestore)" else "Database Entity Metrics",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Users: ${users.size} • Channels: ${channels.size} • Videos/Shorts: ${videos.size}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Stories: ${stories.size} • Homepage Promos: ${promoAds.size} • Search Index Docs: ${indexEntries.size}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Inactive Channel Automation & Portable Server Status
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("cloud_hub_inactive_server_card")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isBn) "নিষ্ক্রিয় চ্যানেল স্বয়ংক্রিয় সার্ভার মনিটর" else "Inactive Channel Automation & Server Monitor",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    CloudStatusLine(
                        "Daily Auto Scan",
                        inactivePolicy.autoDailyScanEnabled,
                        if (inactivePolicy.autoDailyScanEnabled) "ON (${inactivePolicy.lastScanStatus})" else "OFF"
                    )
                    Text(
                        text = "Server Adapter: ${inactivePolicy.activeServerProvider} • Inactive: ${inactiveMetrics.inactiveChannels} • 2y Review: ${inactiveMetrics.twoYearsCompletedCount} • Jobs OK/Fail: ${inactivePolicy.totalJobsSucceeded}/${inactivePolicy.totalJobsFailed}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Cloud Activity & Error Logs
        item {
            Text(
                text = if (isBn) "ক্লাউড ও ইনডেক্স অ্যাক্টিভিটি / এরর লগ (${cloudLogs.size})" else "Cloud Activity & Error Logs (${cloudLogs.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        items(cloudLogs.take(40), key = { it.id }) { log ->
            val ok = log.status == "SUCCESS"
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${log.serviceName} • ${log.operation}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (ok) TuboxEmerald else TuboxAmber
                        )
                        Text(log.status, style = MaterialTheme.typography.labelSmall, color = if (ok) TuboxEmerald else TuboxCrimson)
                    }
                    Text(log.messageBn, style = MaterialTheme.typography.bodySmall)
                    Text(timeFmt.format(Date(log.timestamp)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun CloudStatusLine(label: String, ok: Boolean, detail: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
            contentDescription = null,
            tint = if (ok) TuboxEmerald else TuboxAmber,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
