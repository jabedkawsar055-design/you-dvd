package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.*
import com.example.model.ChannelVerificationStatus
import com.example.model.MonetizationStatus
import com.example.model.ReportStatus
import com.example.model.WithdrawalStatus
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerPlatformControlHub(
    vm: TuboxViewModel,
    isBn: Boolean
) {
    val reports by vm.allReports.collectAsStateWithLifecycle()
    val aiFindings by vm.aiFindings.collectAsStateWithLifecycle()
    val notifications by vm.myNotifications.collectAsStateWithLifecycle()
    val videos by vm.allVideos.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val verifications by vm.allChannelVerifications.collectAsStateWithLifecycle()
    val withdrawals by vm.allWithdrawals.collectAsStateWithLifecycle()
    val verificationControls by vm.channelVerificationControls.collectAsStateWithLifecycle()
    val platformConfig by vm.platformConfig.collectAsStateWithLifecycle()

    val openFindings = remember(aiFindings) {
        aiFindings.filter { it.resolutionStatus == "OPEN" }
            .sortedBy { if (it.severity == "CRITICAL") 0 else if (it.severity == "HIGH") 1 else 2 }
    }
    val openReports = remember(reports) { reports.filter { it.status == ReportStatus.OPEN } }
    val riskAlerts = remember(notifications) {
        notifications.filter { n ->
            val cat = n.category.lowercase()
            cat.contains("security") || cat.contains("legal") || cat.contains("copyright") ||
                cat.contains("risk") || cat.contains("alert") || cat.contains("finance") ||
                cat.contains("config")
        }.take(15)
    }
    val pendingVerifications = remember(verifications) {
        verifications.filter { it.status == ChannelVerificationStatus.PENDING }
    }
    val pendingWithdrawals = remember(withdrawals) {
        withdrawals.filter { it.status == WithdrawalStatus.PENDING || it.status == WithdrawalStatus.APPROVED }
    }

    var selectedFilter by remember { mutableIntStateOf(0) }
    val filterTabs = listOf(
        Triple(0, if (isBn) "ঝুঁকি ও অ্যালার্ট (${openFindings.size + openReports.size})" else "Alerts & Risks (${openFindings.size + openReports.size})", "owner_hub_filter_alerts"),
        Triple(1, if (isBn) "ভিডিও ও কপিরাইট (${videos.size})" else "Videos & Copyright (${videos.size})", "owner_hub_filter_videos"),
        Triple(2, if (isBn) "চ্যানেল ও KYC (${pendingVerifications.size})" else "Channels & KYC (${pendingVerifications.size})", "owner_hub_filter_channels"),
        Triple(3, if (isBn) "মনিটাইজেশন ও উত্তোলন (${pendingWithdrawals.size})" else "Monetization & Payouts (${pendingWithdrawals.size})", "owner_hub_filter_finance")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_platform_control_hub"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filterTabs, key = { it.first }) { (idx, label, tag) ->
                FilterChip(
                    selected = selectedFilter == idx,
                    onClick = { selectedFilter = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag(tag)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedFilter) {
                0 -> {
                    item {
                        OwnerRiskSummaryBanner(
                            openFindingsCount = openFindings.size,
                            openReportsCount = openReports.size,
                            unreadAlertsCount = riskAlerts.count { !it.isRead },
                            isBn = isBn
                        )
                    }

                    if (openFindings.isEmpty() && openReports.isEmpty() && riskAlerts.isEmpty()) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (isBn) "সবকিছু নিরাপদ আছে" else "All Clear — No Active Risks",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TuboxEmerald
                                    )
                                    Text(
                                        text = if (isBn) "এই মুহূর্তে কোনো অমীমাংসিত নিরাপত্তা, কপিরাইট বা আইনি ঝুঁকি নেই।" else "No open security, copyright, or legal risk alerts right now.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    if (openFindings.isNotEmpty()) {
                        item {
                            Text(
                                text = if (isBn) "নিরাপত্তা ও আইনি ঝুঁকি (${openFindings.size})" else "Security & Legal Risk Findings (${openFindings.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(openFindings, key = { "hub_find_${it.id}" }) { finding ->
                            OwnerFindingRiskCard(finding = finding, isBn = isBn, vm = vm)
                        }
                    }

                    if (openReports.isNotEmpty()) {
                        item {
                            Text(
                                text = if (isBn) "অমীমাংসিত রিপোর্ট ও কপিরাইট (${openReports.size})" else "Open Reports & Copyright Claims (${openReports.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(openReports, key = { "hub_rep_${it.id}" }) { rep ->
                            OwnerReportActionCard(report = rep, isBn = isBn, vm = vm)
                        }
                    }

                    if (riskAlerts.isNotEmpty()) {
                        item {
                            Text(
                                text = if (isBn) "সাম্প্রতিক ওনার অ্যালার্ট ও অডিট (${riskAlerts.size})" else "Recent Owner Alerts & Audits (${riskAlerts.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(riskAlerts, key = { "hub_notif_${it.id}" }) { notif ->
                            OwnerAlertNotificationCard(notif = notif, isBn = isBn, onMarkRead = { vm.markNotificationRead(notif.id) })
                        }
                    }
                }

                1 -> {
                    item {
                        Text(
                            text = if (isBn) "ভিডিও মডারেশন ও কপিরাইট স্ট্রাইক (${videos.size})" else "Videos & Copyright Strikes (${videos.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(videos, key = { "hub_vid_${it.id}" }) { v ->
                        OwnerVideoControlCard(video = v, isBn = isBn, vm = vm)
                    }
                }

                2 -> {
                    item {
                        OwnerVerificationControlsCard(
                            vm = vm,
                            controls = verificationControls,
                            isBn = isBn,
                            nidVerificationEnabled = platformConfig.nidVerificationEnabled,
                            onToggleNidVerification = { vm.ownerSetNidVerification(it) }
                        )
                    }
                    item {
                        Text(
                            text = if (isBn) "চ্যানেল ভেরিফিকেশন আবেদন (${verifications.size})" else "Channel KYC Verifications (${verifications.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(verifications, key = { "hub_ver_${it.id}" }) { ver ->
                        OwnerVerificationCard(
                            ver = ver,
                            approvalAndRejectionEnabled = verificationControls.approvalAndRejectionEnabled,
                            isBn = isBn,
                            vm = vm
                        )
                    }

                    item {
                        Text(
                            text = if (isBn) "সব চ্যানেল পরিচালনা (${channels.size})" else "All Channels Control (${channels.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(channels, key = { "hub_ch_${it.id}" }) { ch ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${ch.channelType.displayName} • ${ch.subscriberCount} subs • Verified: ${ch.isVerified}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = ch.isApproved,
                                    onCheckedChange = { vm.adminSetChannelApproved(ch.id, it) },
                                    modifier = Modifier.testTag("owner_channel_approve_switch_${ch.id}")
                                )
                            }
                        }
                    }
                }

                3 -> {
                    val monChannels = channels.filter {
                        it.monetizationStatus == MonetizationStatus.PENDING_REVIEW ||
                            it.monetizationStatus == MonetizationStatus.APPROVED
                    }
                    item {
                        Text(
                            text = if (isBn) "মনিটাইজেশন ও আবেদন (${monChannels.size})" else "Monetization Control (${monChannels.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(monChannels, key = { "hub_mon_${it.id}" }) { ch ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${ch.name} — ${ch.monetizationStatus.label}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Subs: ${ch.subscriberCount} • Earned: ৳${"%.2f".format(ch.totalEarningsBdt)}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (ch.monetizationStatus != MonetizationStatus.APPROVED) {
                                        Button(
                                            onClick = { vm.adminReviewMonetization(ch.id, true, "Approved by App Owner") },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) { Text(if (isBn) "অনুমোদন" else "Approve") }
                                    }
                                    OutlinedButton(
                                        onClick = { vm.adminReviewMonetization(ch.id, false, "Suspended/Rejected by App Owner") },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) { Text(if (isBn) "বাতিল/স্থগিত" else "Reject/Pause") }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = if (isBn) "টাকা উত্তোলনের অনুরোধ (${withdrawals.size})" else "Withdrawal Requests (${withdrawals.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(withdrawals, key = { "hub_wd_${it.id}" }) { wd ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${wd.channelName} • ৳${"%.2f".format(wd.amountBdt)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${wd.accountDisplay} • ${wd.status.label}", style = MaterialTheme.typography.bodySmall)
                                if (wd.status == WithdrawalStatus.PENDING || wd.status == WithdrawalStatus.APPROVED) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (wd.status == WithdrawalStatus.PENDING) {
                                            FilledTonalButton(
                                                onClick = { vm.adminProcessWithdrawal(wd.id, WithdrawalStatus.APPROVED, "Approved by App Owner") },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                            ) { Text(if (isBn) "অনুমোদন" else "Approve") }
                                        }
                                        Button(
                                            onClick = { vm.adminProcessWithdrawal(wd.id, WithdrawalStatus.PAID_CONFIRMED, "Paid & settled by App Owner") },
                                            colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald, contentColor = Color.White),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) { Text(if (isBn) "পেইড নিশ্চিত" else "Confirm Paid") }
                                        OutlinedButton(
                                            onClick = { vm.adminProcessWithdrawal(wd.id, WithdrawalStatus.REJECTED, "Rejected & refunded by App Owner") },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) { Text(if (isBn) "বাতিল" else "Reject") }
                                    }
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
private fun OwnerRiskSummaryBanner(
    openFindingsCount: Int,
    openReportsCount: Int,
    unreadAlertsCount: Int,
    isBn: Boolean
) {
    val hasCritical = openFindingsCount > 0 || openReportsCount > 0
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (hasCritical) TuboxCrimson.copy(alpha = 0.08f) else TuboxEmerald.copy(alpha = 0.08f)
        ),
        border = BorderStroke(1.dp, if (hasCritical) TuboxCrimson else TuboxEmerald),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (hasCritical) Icons.Filled.GppMaybe else Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = if (hasCritical) TuboxCrimson else TuboxEmerald
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isBn) "YouTube-স্তরের পূর্ণাঙ্গ ওনার কন্ট্রোল ও ঝুঁকি মনিটর" else "Full Platform Control & Legal/Security Radar",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isBn) {
                        "ঝুঁকি: $openFindingsCount • রিপোর্ট: $openReportsCount • অপঠিত অ্যালার্ট: $unreadAlertsCount"
                    } else {
                        "Open Risks: $openFindingsCount • Open Reports: $openReportsCount • Unread Alerts: $unreadAlertsCount"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OwnerFindingRiskCard(
    finding: AiModerationFindingEntity,
    isBn: Boolean,
    vm: TuboxViewModel
) {
    val borderColor = when (finding.severity) {
        "CRITICAL" -> TuboxCrimson
        "HIGH" -> TuboxAmber
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "[${finding.severity}] ${finding.categoryLabel}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (finding.severity == "CRITICAL") TuboxCrimson else TuboxAmber
            )
            Text(finding.targetTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(finding.evidenceSummary, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.ownerTakeActionOnFinding(finding) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("hub_finding_action_${finding.id}")
                ) {
                    Text(if (isBn) "ব্যবস্থা নিন" else "Take Action")
                }
                OutlinedButton(
                    onClick = { vm.ownerDismissFinding(finding.id) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("hub_finding_dismiss_${finding.id}")
                ) {
                    Text(if (isBn) "উপেক্ষা করুন" else "Dismiss")
                }
            }
        }
    }
}

@Composable
private fun OwnerReportActionCard(
    report: ReportEntity,
    isBn: Boolean,
    vm: TuboxViewModel
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, if (report.isCopyrightClaim) TuboxCrimson else TuboxAmber)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "${if (report.isCopyrightClaim) "[COPYRIGHT] " else ""}${report.targetTitle}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text("Reason: ${report.reason}", style = MaterialTheme.typography.bodySmall)
            if (report.copyrightOwnerProof.isNotBlank()) {
                Text("Proof: ${report.copyrightOwnerProof}", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.adminResolveReport(report, ReportStatus.RESOLVED, "Content taken down by App Owner") },
                    colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("hub_report_takedown_${report.id}")
                ) {
                    Text(if (isBn) "বন্ধ করুন" else "Take Down")
                }
                OutlinedButton(
                    onClick = { vm.adminResolveReport(report, ReportStatus.DISMISSED, "Dismissed by App Owner") },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("hub_report_dismiss_${report.id}")
                ) {
                    Text(if (isBn) "বাতিল" else "Dismiss")
                }
            }
        }
    }
}

@Composable
private fun OwnerAlertNotificationCard(
    notif: NotificationEntity,
    isBn: Boolean,
    onMarkRead: () -> Unit
) {
    val timeLabel = remember(notif.createdAt) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(notif.createdAt))
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (!notif.isRead) TuboxAmber.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(notif.category, style = MaterialTheme.typography.labelSmall, color = TuboxAmber, fontWeight = FontWeight.Bold)
                Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(notif.body, style = MaterialTheme.typography.bodySmall)
            if (!notif.isRead) {
                TextButton(onClick = onMarkRead, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(if (isBn) "পঠিত হিসেবে চিহ্নিত" else "Mark as Read")
                }
            }
        }
    }
}

@Composable
private fun OwnerVideoControlCard(
    video: VideoEntity,
    isBn: Boolean,
    vm: TuboxViewModel
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(video.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = "${video.category} • ${video.views} views • ${if (video.isApproved) "Approved" else "Held"} • ${if (video.isCopyrightFlagged) "Copyright Strike" else "Clear"}",
                style = MaterialTheme.typography.bodySmall,
                color = if (video.isCopyrightFlagged || !video.isApproved) TuboxCrimson else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { vm.adminModerateVideo(video.id, !video.isApproved, video.isCopyrightFlagged) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("hub_vid_approve_${video.id}")
                ) {
                    Text(if (video.isApproved) (if (isBn) "স্থগিত" else "Hold") else (if (isBn) "অনুমোদন" else "Approve"))
                }
                OutlinedButton(
                    onClick = {
                        val nextFlag = !video.isCopyrightFlagged
                        val nextApproved = if (nextFlag) false else video.isApproved
                        vm.adminModerateVideo(video.id, nextApproved, nextFlag)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("hub_vid_strike_${video.id}")
                ) {
                    Text(if (video.isCopyrightFlagged) (if (isBn) "স্ট্রাইক তুলুন" else "Clear Strike") else (if (isBn) "কপিরাইট স্ট্রাইক" else "Copyright Strike"))
                }
            }
        }
    }
}

@Composable
private fun OwnerVerificationCard(
    ver: ChannelVerificationEntity,
    approvalAndRejectionEnabled: Boolean,
    isBn: Boolean,
    vm: TuboxViewModel
) {
    var showRejectDialog by remember { mutableStateOf(false) }
    var rejectReason by remember { mutableStateOf("") }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${ver.channelName} (${ver.ownerFullName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val docId = ver.nidCardNumber.ifBlank { ver.passportOrAltIdNumber }.ifBlank { "-" }
            Text("${ver.documentType}: $docId • ${ver.countryName} (${ver.countryCode})", style = MaterialTheme.typography.bodySmall)
            if (ver.dateOfBirth.isNotBlank() || ver.nationality.isNotBlank()) {
                Text("DOB: ${ver.dateOfBirth.ifBlank { "-" }} • Nationality: ${ver.nationality.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
            }
            val structuredAddr = listOf(
                ver.divisionOrState,
                ver.districtOrCity,
                ver.thanaOrLocalArea,
                ver.postOffice,
                ver.postalCode,
                ver.villageStreetAddress
            ).filter { it.isNotBlank() }.joinToString(", ")
            if (structuredAddr.isNotBlank()) {
                Text("Address: $structuredAddr", style = MaterialTheme.typography.bodySmall)
            }
            val docs = buildList {
                if (ver.nidFrontImageUri.isNotBlank()) add("Front ID")
                if (ver.nidBackImageUri.isNotBlank()) add("Back ID")
                if (ver.passportOrAltIdImageUri.isNotBlank()) add("Alt/Passport")
                if (ver.selfieImageUri.isNotBlank()) add("Selfie")
            }
            if (docs.isNotEmpty()) {
                Text("Docs: ${docs.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall, color = TuboxEmerald)
            }
            if (ver.liveFaceVerified || ver.faceMatchScorePercent > 0) {
                Text(
                    "Face Check: ${if (ver.liveFaceVerified) "Live OK" else "Pending"} • Match: ${ver.faceMatchScorePercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ver.faceMatchVerified) TuboxEmerald else TuboxAmber
                )
            }
            if (ver.correctionRequested) {
                Text(
                    "Correction Appeal: ${ver.correctionRequestNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuboxAmber,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "Status: ${ver.status.label}",
                style = MaterialTheme.typography.labelSmall,
                color = when (ver.status) {
                    ChannelVerificationStatus.VERIFIED -> TuboxEmerald
                    ChannelVerificationStatus.REJECTED -> TuboxCrimson
                    else -> TuboxAmber
                }
            )
            if (approvalAndRejectionEnabled && ver.status != ChannelVerificationStatus.VERIFIED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.adminReviewChannelVerification(ver.channelId, true, "Verified by App Owner") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("hub_ver_approve_${ver.channelId}")
                    ) { Text(if (isBn) "ভেরিফাই করুন" else "Approve Verified") }
                    OutlinedButton(
                        onClick = { showRejectDialog = true },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("hub_ver_reject_${ver.channelId}")
                    ) { Text(if (isBn) "বাতিল" else "Reject") }
                }
            }
        }
    }

    if (showRejectDialog) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text(if (isBn) "প্রত্যাখ্যানের কারণ লিখুন" else "Rejection Reason") },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it },
                    label = { Text(if (isBn) "কারণ (স্রষ্টা দেখতে পাবেন)" else "Reason shown to creator") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("hub_ver_reject_reason_input_${ver.channelId}")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.adminReviewChannelVerification(
                            ver.channelId,
                            false,
                            rejectReason.trim().ifBlank { "তথ্য বা ছবি অস্পষ্ট — পুনরায় সঠিক নথি জমা দিন।" }
                        )
                        rejectReason = ""
                        showRejectDialog = false
                    },
                    modifier = Modifier.testTag("hub_ver_confirm_reject_${ver.channelId}")
                ) { Text(if (isBn) "নিশ্চিত করুন" else "Confirm Reject") }
            },
            dismissButton = {
                TextButton(onClick = { showRejectDialog = false }) { Text(if (isBn) "বন্ধ" else "Cancel") }
            }
        )
    }
}
