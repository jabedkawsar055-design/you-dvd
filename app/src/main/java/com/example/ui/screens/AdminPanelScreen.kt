package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import com.example.localization.TuboxUiStrings
import com.example.model.ChannelVerificationStatus
import com.example.model.MonetizationStatus
import com.example.model.PaymentAccountVerificationStatus
import com.example.model.ReportStatus
import com.example.model.WithdrawalStatus
import com.example.model.YouDvdAnimationSettingsState
import com.example.ui.components.AdminSettingAnimationGate
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MetricStatCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminPanelScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings
) {
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    if (currentUser?.isAdmin != true) {
        EmptyStateView(
            icon = Icons.Filled.Security,
            title = "Authorized Admin Access Only",
            subtitle = "Sign in with an authorized YOU DVD administrator account to access platform controls."
        )
        return
    }

    val stats by vm.platformStats.collectAsStateWithLifecycle()
    val users by vm.allUsers.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val videos by vm.allVideos.collectAsStateWithLifecycle()
    val reports by vm.allReports.collectAsStateWithLifecycle()
    val withdrawals by vm.allWithdrawals.collectAsStateWithLifecycle()
    val allPaymentAccounts by vm.allPaymentAccounts.collectAsStateWithLifecycle()
    val paymentAuditLogs by vm.paymentAuditLogs.collectAsStateWithLifecycle()
    val supportMessages by vm.allSupportMessages.collectAsStateWithLifecycle()
    val verifications by vm.allChannelVerifications.collectAsStateWithLifecycle()
    val verificationControls by vm.channelVerificationControls.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val aiConfig by vm.aiConfig.collectAsStateWithLifecycle()
    val aiFindings by vm.aiFindings.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val animationSettings by vm.animationSettings.collectAsStateWithLifecycle(initialValue = YouDvdAnimationSettingsState())
    val isBn = language == com.example.model.AppLanguage.BENGALI

    var tab by remember { mutableIntStateOf(0) } // 0=Stats, 1=Moderation, 2=Finance, 3=Config & Alerts, 4=Ad Promotion Management

    AdminSettingAnimationGate(
        triggerKey = tab,
        enabled = animationSettings.adminPanelAnimationEnabled,
        style = animationSettings.activeStyle,
        durationMs = animationSettings.adminTransitionDurationMs
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Text(strings.adminPanel, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Overview") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Moderation") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Monetization & Payouts") })
                Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Config & Alerts") })
                Tab(
                    selected = tab == 4,
                    onClick = { tab = 4 },
                    text = { Text(if (isBn) "YOU DVD Ads Control Center" else "Ads Control Center") },
                    modifier = Modifier.testTag("admin_ad_management_tab")
                )
            }
            Spacer(Modifier.height(12.dp))

            when (tab) {
            0 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricStatCard("Total Users", "${stats.totalUsers}", icon = Icons.Filled.People, modifier = Modifier.weight(1f))
                            MetricStatCard("Channels", "${stats.totalChannels}", icon = Icons.Filled.Tv, accentColor = TuboxViolet, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricStatCard("Videos", "${stats.totalVideos}", icon = Icons.Filled.VideoLibrary, modifier = Modifier.weight(1f))
                            MetricStatCard("Platform Views", "${stats.totalViews}", icon = Icons.Filled.Visibility, accentColor = TuboxLiveCyan, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricStatCard("Creator Earnings", "৳${"%.2f".format(stats.totalEarningsBdt)}", icon = Icons.Filled.Payments, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
                            MetricStatCard("Open Reports", "${stats.openReports}", icon = Icons.Filled.Flag, accentColor = TuboxAmber, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            MetricStatCard("Monetization Queue", "${stats.pendingMonetization}", icon = Icons.Filled.VerifiedUser, modifier = Modifier.weight(1f))
                            MetricStatCard("Pending Withdrawals", "${stats.pendingWithdrawals}", icon = Icons.Filled.AccountBalance, accentColor = TuboxAmber, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (aiConfig.allowAdminObservation) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                                modifier = Modifier.testTag("admin_ai_observation_card")
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "AI পর্যবেক্ষণ ও নিরাপত্তা সহায়তা (Owner-নিয়ন্ত্রিত)",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (aiConfig.aiAssistantActive) {
                                            "AI সক্রিয়ভাবে মডারেশন পর্যবেক্ষণ করছে • শনাক্তকৃত সমস্যা: ${aiFindings.count { it.resolutionStatus == "OPEN" }}"
                                        } else {
                                            "AI কার্যক্রম বর্তমানে App Owner দ্বারা বন্ধ রাখা হয়েছে।"
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (aiConfig.allowAdminDelegatedTasks && aiConfig.aiAssistantActive) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilledTonalButton(onClick = { vm.adminRunDelegatedAiScan("REPORT") }) {
                                                Text("AI রিপোর্ট পরীক্ষা")
                                            }
                                            FilledTonalButton(onClick = { vm.adminRunDelegatedAiScan("VIDEO_CONTENT") }) {
                                                Text("AI ভিডিও পরীক্ষা")
                                            }
                                        }
                                    }
                                    aiFindings.filter { it.resolutionStatus == "OPEN" }.take(3).forEach { f ->
                                        Text(
                                            text = "• [${f.severity}] ${f.targetTitle}: ${f.categoryLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (f.severity == "CRITICAL") TuboxCrimson else TuboxAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item { Text("Reports & Copyright Claims (${reports.size})", style = MaterialTheme.typography.titleLarge) }
                    items(reports, key = { it.id }) { rep ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${if (rep.isCopyrightClaim) "[COPYRIGHT] " else ""}${rep.targetTitle}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text("Reason: ${rep.reason}", style = MaterialTheme.typography.bodyMedium)
                                if (rep.copyrightOwnerProof.isNotBlank()) {
                                    Text("Proof: ${rep.copyrightOwnerProof}", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                                }
                                Text("Status: ${rep.status.label}", style = MaterialTheme.typography.labelSmall)
                                if (rep.status == ReportStatus.OPEN) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { vm.adminResolveReport(rep, ReportStatus.RESOLVED, "Content disabled by admin") }) {
                                            Text("Take Down")
                                        }
                                        OutlinedButton(onClick = { vm.adminResolveReport(rep, ReportStatus.DISMISSED, "No violation found") }) {
                                            Text("Dismiss")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Text("Channel Verifications (${verifications.size})", style = MaterialTheme.typography.titleLarge) }
                    items(verifications, key = { it.id }) { ver ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${ver.channelName} (${ver.ownerFullName})", style = MaterialTheme.typography.titleMedium)
                                Text("${ver.documentType}: ${ver.nidCardNumber} • Country: ${ver.countryName}", style = MaterialTheme.typography.bodyMedium)
                                val docsList = buildList {
                                    if (ver.nidFrontImageUri.isNotBlank()) add("Front ID")
                                    if (ver.nidBackImageUri.isNotBlank()) add("Back ID")
                                    if (ver.passportOrAltIdImageUri.isNotBlank()) add("Passport/Alt")
                                    if (ver.selfieImageUri.isNotBlank()) add("Selfie")
                                }
                                if (docsList.isNotEmpty()) {
                                    Text(
                                        "KYC Docs: ${docsList.joinToString(" • ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TuboxEmerald
                                    )
                                }
                                if (ver.faceMatchScorePercent > 0) {
                                    Text("Face Match: ${ver.faceMatchScorePercent}%", style = MaterialTheme.typography.labelSmall, color = TuboxEmerald)
                                }
                                if (ver.divisionCity.isNotBlank()) {
                                    Text("Division & City: ${ver.divisionCity}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (ver.thanaPostVillage.isNotBlank()) {
                                    Text("Local Address: ${ver.thanaPostVillage}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (ver.correctionRequested) {
                                    Text("Correction Appeal: ${ver.correctionRequestNote}", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                                }
                                if (ver.fullBiodata.isNotBlank()) {
                                    Text("Biodata: ${ver.fullBiodata}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    "Status: ${ver.status.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (ver.status) {
                                        ChannelVerificationStatus.VERIFIED -> TuboxEmerald
                                        ChannelVerificationStatus.REJECTED -> TuboxCrimson
                                        else -> TuboxAmber
                                    }
                                )
                                if (verificationControls.approvalAndRejectionEnabled) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (ver.status != ChannelVerificationStatus.VERIFIED) {
                                            Button(onClick = {
                                                vm.adminReviewChannelVerification(
                                                    channelId = ver.channelId,
                                                    approved = true,
                                                    note = "Identity & NID verified by YOU DVD Admin."
                                                )
                                            }) {
                                                Text("Approve Verified")
                                            }
                                        }
                                        OutlinedButton(onClick = {
                                            vm.adminReviewChannelVerification(
                                                channelId = ver.channelId,
                                                approved = false,
                                                note = "Verification documents require correction."
                                            )
                                        }) {
                                            Text("Reject")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Text("Channels (${channels.size})", style = MaterialTheme.typography.titleLarge) }
                    items(channels, key = { it.id }) { ch ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${ch.channelType.displayName} • ${ch.subscriberCount} subs • Approved: ${ch.isApproved}", style = MaterialTheme.typography.bodyMedium)
                                }
                                Switch(
                                    checked = ch.isApproved,
                                    onCheckedChange = { vm.adminSetChannelApproved(ch.id, it) }
                                )
                            }
                        }
                    }

                    item { Text("Videos (${videos.size})", style = MaterialTheme.typography.titleLarge) }
                    items(videos, key = { it.id }) { v ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(v.title, style = MaterialTheme.typography.titleMedium)
                                    Text("Approved: ${v.isApproved} • Copyright Flag: ${v.isCopyrightFlagged}", style = MaterialTheme.typography.bodyMedium)
                                }
                                TextButton(onClick = { vm.adminModerateVideo(v.id, !v.isApproved, v.isCopyrightFlagged) }) {
                                    Text(if (v.isApproved) "Disable" else "Approve")
                                }
                            }
                        }
                    }

                    item { Text("Users (${users.size})", style = MaterialTheme.typography.titleLarge) }
                    items(users, key = { it.id }) { u ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(u.email.ifBlank { u.phoneNumber }, style = MaterialTheme.typography.bodyMedium)
                                    if (u.isAppOwner) {
                                        Text(
                                            text = "APP OWNER • Protected",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TuboxAmber,
                                            modifier = Modifier.testTag("admin_user_owner_badge_${u.id}")
                                        )
                                    } else if (u.isAdmin) {
                                        Text(
                                            text = "ADMIN • Owner Managed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TuboxEmerald
                                        )
                                    }
                                }
                                val canBlock = !u.isAppOwner && (!u.isAdmin || currentUser?.isAppOwner == true)
                                if (canBlock) {
                                    TextButton(
                                        onClick = { vm.adminSetUserBlocked(u.id, !u.isBlocked) },
                                        modifier = Modifier.testTag("admin_block_user_${u.id}")
                                    ) {
                                        Text(if (u.isBlocked) "Unblock" else "Block")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                var adminReplyChannelId by remember { mutableStateOf("") }
                var adminReplyText by remember { mutableStateOf("") }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = TuboxAmber.copy(alpha = 0.12f)),
                            modifier = Modifier.fillMaxWidth().testTag("admin_monetization_owner_only_notice")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = TuboxAmber)
                                Text(
                                    text = "Monetization rules, levels, and channel approvals are exclusively managed by the App Owner.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    item { Text("Monetization Applications (Read-Only)", style = MaterialTheme.typography.titleLarge) }
                    val pendingChannels = channels.filter {
                        it.monetizationStatus == MonetizationStatus.PENDING_REVIEW || it.monetizationStatus == MonetizationStatus.APPROVED
                    }
                    items(pendingChannels, key = { it.id }) { ch ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${ch.name} — ${ch.monetizationStatus.label}", style = MaterialTheme.typography.titleMedium)
                                Text("Subscribers: ${ch.subscriberCount} • Total Earned: ৳${"%.2f".format(ch.totalEarningsBdt)}", style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    AssistChip(
                                        onClick = {},
                                        enabled = false,
                                        label = { Text("Owner Review Only") },
                                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    )
                                    TextButton(onClick = { adminReplyChannelId = ch.id }) {
                                        Text("Reply")
                                    }
                                }
                            }
                        }
                    }

                    if (adminReplyChannelId.isNotBlank()) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Support Reply to Channel $adminReplyChannelId", style = MaterialTheme.typography.titleMedium)
                                    OutlinedTextField(value = adminReplyText, onValueChange = { adminReplyText = it }, label = { Text("Reply Message") })
                                    Button(onClick = {
                                        vm.sendSupportMessage(adminReplyChannelId, "ADMIN", adminReplyText, "") {
                                            adminReplyText = ""
                                            adminReplyChannelId = ""
                                        }
                                    }) {
                                        Text("Send Admin Reply")
                                    }
                                }
                            }
                        }
                    }

                    item { Text("Support Conversations (${supportMessages.size})", style = MaterialTheme.typography.titleLarge) }
                    items(supportMessages.take(8), key = { it.id }) { sm ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${sm.senderRole} • Channel ${sm.channelId}", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                                Text(sm.message, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = TuboxAmber.copy(alpha = 0.12f)),
                            modifier = Modifier.fillMaxWidth().testTag("admin_payment_owner_only_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "শুধুমাত্র App Owner নিয়ন্ত্রিত",
                                        tint = TuboxAmber
                                    )
                                    Text(
                                        text = "ক্রিয়েটর পেমেন্ট ও অ্যাকাউন্ট সম্পূর্ণভাবে App Owner-এর নিয়ন্ত্রণে",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TuboxAmber
                                    )
                                }
                                Text(
                                    text = "শুধুমাত্র App Owner পেমেন্ট অ্যাকাউন্ট অনুমোদন, পরিবর্তন অনুরোধ, পেমেন্ট মাধ্যম চালু/বন্ধ, মাসিক পেমেন্ট তৈরি ও পরিশোধ এবং পেমেন্ট অভিযোগ সমাধান করতে পারবেন। অ্যাডমিনরা শুধুমাত্র মনিটাইজেশন আবেদন ও সাপোর্ট মেসেজ দেখতে পারবেন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "মোট জমা অ্যাকাউন্ট: ${allPaymentAccounts.size} • অনুমোদিত: ${allPaymentAccounts.count { it.verificationStatus == PaymentAccountVerificationStatus.APPROVED }} • লিগ্যাসি অনুরোধ: ${withdrawals.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            3 -> {
                var minSubsStr by remember(config) { mutableStateOf(config.minSubscribersForMonetization.toString()) }
                var minHoursStr by remember(config) { mutableStateOf(config.minWatchHoursForMonetization.toString()) }
                var windowMonthsStr by remember(config) { mutableStateOf(config.measurementWindowMonths.toString()) }
                var minWdStr by remember(config) { mutableStateOf(config.minWithdrawalBdt.toInt().toString()) }
                var catsStr by remember(config) { mutableStateOf(config.enabledCategoriesCsv) }
                var langsStr by remember(config) { mutableStateOf(config.enabledLanguagesCsv) }
                var intlEnabled by remember(config) { mutableStateOf(config.internationalPaymentsEnabled) }
                var faceEnabled by remember(config) { mutableStateOf(config.faceVerificationEnabled) }

                var notifAudience by remember { mutableStateOf("ALL") }
                var notifCategory by remember { mutableStateOf("Announcement") }
                var notifTitle by remember { mutableStateOf("") }
                var notifBody by remember { mutableStateOf("") }
                var selectedChannelIds by remember { mutableStateOf(setOf<String>()) }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = TuboxAmber.copy(alpha = 0.08f)),
                            modifier = Modifier.testTag("admin_owner_locked_policies_card")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = TuboxAmber, modifier = Modifier.size(18.dp))
                                    Text("Owner-Locked Master Policies", style = MaterialTheme.typography.titleSmall, color = TuboxAmber)
                                }
                                Text(
                                    text = "NID Verification (${if (config.nidVerificationEnabled) "ON" else "OFF"}), Creator Payment Gateways, Monthly Payout Schedule, Min Payout Threshold, International Payments, Owner PIN, and AI API Keys are exclusively controlled by App Owner.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Platform & Monetization Settings", style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = minSubsStr,
                                        onValueChange = {},
                                        enabled = false,
                                        readOnly = true,
                                        label = { Text("Min Subs (Owner)") },
                                        modifier = Modifier.weight(1f).testTag("admin_readonly_min_subs"),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = minHoursStr,
                                        onValueChange = {},
                                        enabled = false,
                                        readOnly = true,
                                        label = { Text("Min Watch Hrs (Owner)") },
                                        modifier = Modifier.weight(1f).testTag("admin_readonly_min_hours"),
                                        singleLine = true
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = windowMonthsStr,
                                        onValueChange = {},
                                        enabled = false,
                                        readOnly = true,
                                        label = { Text("Window Months (Owner)") },
                                        modifier = Modifier.weight(1f).testTag("admin_readonly_window_months"),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = minWdStr,
                                        onValueChange = {},
                                        enabled = false,
                                        readOnly = true,
                                        label = { Text("Min Payout BDT (Owner)") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }
                                val panelCategories = listOf(
                                    "Movie & Drama",
                                    "Entertainment",
                                    "Music",
                                    "Tech",
                                    "Gaming",
                                    "Education",
                                    "News",
                                    "Sports",
                                    "Cooking",
                                    "Business",
                                    "Vlogs"
                                )
                                val activeAdminCats = catsStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                Text(
                                    "Panel Categories (মুভি অ্যান্ড ড্রামা সহ):",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(panelCategories) { cat ->
                                        val isIncluded = activeAdminCats.any { it.equals(cat, ignoreCase = true) }
                                        FilterChip(
                                            selected = isIncluded,
                                            onClick = {
                                                val updated = if (isIncluded) {
                                                    activeAdminCats.filterNot { it.equals(cat, ignoreCase = true) }
                                                } else {
                                                    listOf(cat) + activeAdminCats
                                                }
                                                catsStr = updated.distinct().joinToString(",")
                                            },
                                            label = { Text(cat) },
                                            modifier = Modifier.testTag("admin_panel_cat_${cat.lowercase().replace(" ", "_")}")
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = catsStr,
                                    onValueChange = { catsStr = it },
                                    label = { Text("Panel & Channel Categories (CSV)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = langsStr,
                                    onValueChange = { langsStr = it },
                                    label = { Text("Enabled Language Codes (CSV)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("International Payments (Owner Controlled)", modifier = Modifier.weight(1f))
                                    Switch(checked = intlEnabled, onCheckedChange = null, enabled = false)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Enable Future Face Verification", modifier = Modifier.weight(1f))
                                    Switch(checked = faceEnabled, onCheckedChange = { faceEnabled = it })
                                }
                                Button(
                                    onClick = {
                                        vm.adminUpdatePlatformConfig(
                                            config.copy(
                                                minSubscribersForMonetization = minSubsStr.toIntOrNull() ?: 1000,
                                                minWatchHoursForMonetization = minHoursStr.toIntOrNull() ?: 3000,
                                                measurementWindowMonths = windowMonthsStr.toIntOrNull() ?: 12,
                                                minWithdrawalBdt = minWdStr.toDoubleOrNull() ?: 5000.0,
                                                enabledCategoriesCsv = catsStr,
                                                enabledLanguagesCsv = langsStr,
                                                internationalPaymentsEnabled = intlEnabled,
                                                faceVerificationEnabled = faceEnabled
                                            )
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("save_admin_config_btn")
                                ) {
                                    Text("Save Platform Rules")
                                }
                            }
                        }
                    }

                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Admin Notification Dispatcher", style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("ALL", "CREATOR", "BUSINESS", "SELECTED").forEach { aud ->
                                        FilterChip(
                                            selected = notifAudience == aud,
                                            onClick = { notifAudience = aud },
                                            label = { Text(aud) }
                                        )
                                    }
                                }
                                if (notifAudience == "SELECTED") {
                                    channels.forEach { ch ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = ch.id in selectedChannelIds,
                                                onCheckedChange = { checked ->
                                                    selectedChannelIds = if (checked) selectedChannelIds + ch.id else selectedChannelIds - ch.id
                                                }
                                            )
                                            Text(ch.name)
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("Announcement", "Monetization", "Payment", "App Update").forEach { cat ->
                                        FilterChip(selected = notifCategory == cat, onClick = { notifCategory = cat }, label = { Text(cat) })
                                    }
                                }
                                OutlinedTextField(value = notifTitle, onValueChange = { notifTitle = it }, label = { Text("Notification Title") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = notifBody, onValueChange = { notifBody = it }, label = { Text("Message Body") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                                Button(
                                    onClick = {
                                        vm.adminSendNotification(notifAudience, selectedChannelIds, notifCategory, notifTitle, notifBody) {
                                            notifTitle = ""
                                            notifBody = ""
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("send_admin_notification_btn")
                                ) {
                                    Text("Send Notification")
                                }
                            }
                        }
                    }
                }
            }

            4 -> {
                OwnerAdManagementHub(vm = vm, isBn = isBn)
            }
        }
    }
    }
}
