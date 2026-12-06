package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.*
import com.example.inactive.*
import com.example.localization.InactiveChannelLocalization
import com.example.localization.InactiveChannelStrings
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val IcBgSurface = Color(0xFFF4F6FC)
private val IcCardWhite = Color(0xFFFFFFFF)
private val IcTextDark = Color(0xFF1E293B)
private val IcTextMuted = Color(0xFF64748B)
private val IcPurplePrimary = Color(0xFF5D35E8)
private val IcPurpleGradientStart = Color(0xFF4F2CD9)
private val IcPurpleGradientEnd = Color(0xFF7B4AF5)
private val IcGreenVibrant = Color(0xFF1CC05B)
private val IcCrimsonRed = Color(0xFFE52538)
private val IcBlueAction = Color(0xFF1A7DF0)
private val IcAmberText = Color(0xFFB45309)

@Composable
fun OwnerInactiveChannelsScreen(
    vm: TuboxViewModel,
    isBn: Boolean
) {
    val strings = remember(isBn) { InactiveChannelLocalization.get(isBn) }
    val policy by vm.inactiveChannelPolicy.collectAsStateWithLifecycle()
    val snapshots by vm.channelInactivitySnapshots.collectAsStateWithLifecycle()
    val metrics by vm.inactiveDashboardMetrics.collectAsStateWithLifecycle()
    val messageLogs by vm.inactiveChannelMessageLogs.collectAsStateWithLifecycle()
    val jobs by vm.inactiveChannelJobs.collectAsStateWithLifecycle()
    val deletedAudits by vm.deletedChannelAudits.collectAsStateWithLifecycle()
    val allVideos by vm.allVideos.collectAsStateWithLifecycle()
    val serverProbe by vm.inactiveServerProbeStatus.collectAsStateWithLifecycle()

    var selectedBucketFilter by remember { mutableStateOf("ALL_INACTIVE") }
    var selectedTargetChannelId by remember { mutableStateOf<String?>(null) }
    var messageType by remember { mutableStateOf("WARNING") }
    var msgSubject by remember(isBn, messageType) {
        mutableStateOf(InactiveChannelLocalization.defaultMessageTemplate(messageType, strings).first)
    }
    var msgBody by remember(isBn, messageType) {
        mutableStateOf(InactiveChannelLocalization.defaultMessageTemplate(messageType, strings).second)
    }
    var sendViaAppNotification by remember { mutableStateOf(true) }
    var sendViaEmail by remember { mutableStateOf(policy.autoEmailEnabled) }

    var inspectSnapshot by remember { mutableStateOf<ChannelInactivitySnapshot?>(null) }
    var showPolicyDialog by remember { mutableStateOf(false) }

    val filteredSnapshots = remember(snapshots, selectedBucketFilter) {
        val visible = snapshots.filter { it.computedTier != InactivityTierCode.DELETED }
        when (selectedBucketFilter) {
            InactivityTierCode.TIER_1_WARNING -> visible.filter { it.computedTier == InactivityTierCode.TIER_1_WARNING }
            InactivityTierCode.TIER_2_OBSERVATION -> visible.filter { it.computedTier == InactivityTierCode.TIER_2_OBSERVATION }
            InactivityTierCode.TIER_3_FINAL_WARNING -> visible.filter { it.computedTier == InactivityTierCode.TIER_3_FINAL_WARNING }
            InactivityTierCode.TIER_4_REVIEW -> visible.filter {
                it.computedTier == InactivityTierCode.TIER_4_REVIEW || it.computedTier == InactivityTierCode.SUSPENDED_KEEP_POPULAR
            }
            InactivityTierCode.REACTIVATED -> visible.filter { it.computedTier == InactivityTierCode.REACTIVATED }
            else -> visible.filter {
                it.computedTier != InactivityTierCode.ACTIVE
            }.ifEmpty { visible }
        }.sortedByDescending { it.duration.totalDays }
    }

    val targetChannelIds = remember(selectedTargetChannelId, filteredSnapshots) {
        val single = selectedTargetChannelId
        if (!single.isNullOrBlank()) listOf(single)
        else filteredSnapshots.map { it.channel.id }
    }

    val totalSentCount = messageLogs.size
    val totalDeliveredCount = messageLogs.count { it.deliveryStatus == "DELIVERED" }
    val totalFailedOrPendingCount = messageLogs.count {
        it.deliveryStatus == "FAILED" || it.deliveryStatus == "PENDING_RETRY"
    }
    val pendingJobsCount = jobs.count { it.status != "COMPLETED" }

    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val timeFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(IcBgSurface)
            .testTag("owner_inactive_channels_screen")
    ) {
        val isWide = maxWidth >= 820.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("inactive_main_lazy_column"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Royal Purple Header Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(listOf(IcPurpleGradientStart, IcPurpleGradientEnd)))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF14C36A)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = strings.pageTitle,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.pageTitle,
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("inactive_page_title")
                            )
                            Text(
                                text = strings.pageSubtitle,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { showPolicyDialog = true },
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("inactive_open_policy_btn")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                if (isWide) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.settingsThresholdsBtn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Button(
                                onClick = { vm.ownerRunInactiveChannelSweep() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF14C36A), contentColor = Color.White),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("inactive_run_scan_btn")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = strings.runScanNowBtn, modifier = Modifier.size(16.dp))
                                if (isWide) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.runScanNowBtn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Top 4 Gradient Metric Cards
            item {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InactiveGradientStatCard(
                            title = strings.totalChannelsLabel,
                            value = "${metrics.totalChannels}",
                            icon = Icons.Filled.Groups,
                            colors = listOf(Color(0xFF1E92FC), Color(0xFF0B62D6)),
                            modifier = Modifier.weight(1f).testTag("inactive_stat_total_channels")
                        )
                        InactiveGradientStatCard(
                            title = strings.inactiveChannelsLabel,
                            value = "${metrics.inactiveChannels}",
                            icon = Icons.Filled.PauseCircle,
                            colors = listOf(Color(0xFF25C963), Color(0xFF0E9442)),
                            modifier = Modifier.weight(1f).testTag("inactive_stat_inactive_channels")
                        )
                        InactiveGradientStatCard(
                            title = strings.oneToTwoYearsLabel,
                            value = "${metrics.oneToTwoYearsCount}",
                            icon = Icons.Filled.DateRange,
                            colors = listOf(Color(0xFFFFAC1C), Color(0xFFEA7D07)),
                            modifier = Modifier.weight(1f).testTag("inactive_stat_one_to_two_years")
                        )
                        InactiveGradientStatCard(
                            title = strings.twoYearsCompletedLabel,
                            value = "${metrics.twoYearsCompletedCount}",
                            icon = Icons.Filled.DeleteSweep,
                            colors = listOf(Color(0xFFFA2E41), Color(0xFFC80C1F)),
                            modifier = Modifier.weight(1f).testTag("inactive_stat_two_years")
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InactiveGradientStatCard(
                                title = strings.totalChannelsLabel,
                                value = "${metrics.totalChannels}",
                                icon = Icons.Filled.Groups,
                                colors = listOf(Color(0xFF1E92FC), Color(0xFF0B62D6)),
                                modifier = Modifier.weight(1f).testTag("inactive_stat_total_channels")
                            )
                            InactiveGradientStatCard(
                                title = strings.inactiveChannelsLabel,
                                value = "${metrics.inactiveChannels}",
                                icon = Icons.Filled.PauseCircle,
                                colors = listOf(Color(0xFF25C963), Color(0xFF0E9442)),
                                modifier = Modifier.weight(1f).testTag("inactive_stat_inactive_channels")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InactiveGradientStatCard(
                                title = strings.oneToTwoYearsLabel,
                                value = "${metrics.oneToTwoYearsCount}",
                                icon = Icons.Filled.DateRange,
                                colors = listOf(Color(0xFFFFAC1C), Color(0xFFEA7D07)),
                                modifier = Modifier.weight(1f).testTag("inactive_stat_one_to_two_years")
                            )
                            InactiveGradientStatCard(
                                title = strings.twoYearsCompletedLabel,
                                value = "${metrics.twoYearsCompletedCount}",
                                icon = Icons.Filled.DeleteSweep,
                                colors = listOf(Color(0xFFFA2E41), Color(0xFFC80C1F)),
                                modifier = Modifier.weight(1f).testTag("inactive_stat_two_years")
                            )
                        }
                    }
                }
            }

            // Extra Section 10 Live Metrics Bar
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("inactive_10_metrics_strip")
                ) {
                    val chips = listOf(
                        (if (isBn) "৬ মাস–১ বছর" else "6m–1y") to "${metrics.tier1WarningCount}",
                        (if (isBn) "১ বছর–১৮ মাস" else "1y–18m") to "${metrics.tier2ObservationCount}",
                        (if (isBn) "১৮ মাস–২ বছর" else "18m–2y") to "${metrics.tier3FinalWarningCount}",
                        (if (isBn) "পুনরায় সক্রিয়" else "Reactivated") to "${metrics.reactivatedCount}",
                        (if (isBn) "পর্যালোচনার অপেক্ষায়" else "Pending Review") to "${metrics.pendingReviewCount}",
                        (if (isBn) "ডিলিটকৃত চ্যানেল" else "Deleted") to "${metrics.deletedChannelsCount}",
                        (if (isBn) "মুক্ত স্টোরেজ" else "Freed Storage") to InactiveChannelEngine.formatStorageMb(metrics.totalStorageFreedMb)
                    )
                    items(chips) { (label, count) ->
                        Surface(
                            color = IcCardWhite,
                            border = BorderStroke(1.dp, Color(0xFFD8DDF2)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(label, color = IcTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                Text(count, color = IcPurplePrimary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }

            // 3. Warm Amber-Cream Warning Strip with Bulk Send Button
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, Color(0xFFF5B747)),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFFFF5D1), Color(0xFFFDE6AF))))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(IcCrimsonRed),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.PriorityHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = strings.warningBannerTitle,
                                color = Color(0xFFC81427),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = strings.warningBannerBody,
                                color = Color(0xFF334155),
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                        Button(
                            onClick = {
                                selectedTargetChannelId = null
                                val targets = filteredSnapshots.map { it.channel.id }
                                vm.ownerSendInactiveChannelMessage(
                                    channelIds = targets,
                                    messageType = messageType,
                                    languageCode = strings.languageCode,
                                    subject = msgSubject,
                                    body = msgBody,
                                    sendViaAppNotification = sendViaAppNotification,
                                    sendViaEmail = sendViaEmail
                                )
                            },
                            enabled = filteredSnapshots.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = IcCrimsonRed, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("inactive_bulk_send_all_btn")
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.sendMessageAllListedBtn, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 4. Time-Bucket Pill Tabs
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        BucketPillTab(
                            label = strings.filterAllInactive,
                            count = metrics.inactiveChannels,
                            selected = selectedBucketFilter == "ALL_INACTIVE",
                            bgColor = Color(0xFFEEF2FF),
                            accentColor = IcPurplePrimary,
                            icon = Icons.Filled.FilterList,
                            testTag = "inactive_bucket_all",
                            onClick = { selectedBucketFilter = "ALL_INACTIVE" }
                        )
                    }
                    item {
                        BucketPillTab(
                            label = strings.bucket6mTo1y,
                            count = metrics.tier1WarningCount,
                            selected = selectedBucketFilter == InactivityTierCode.TIER_1_WARNING,
                            bgColor = Color(0xFFFEF3C7),
                            accentColor = Color(0xFFB45309),
                            icon = Icons.Filled.Schedule,
                            testTag = "inactive_bucket_6m_1y",
                            onClick = { selectedBucketFilter = InactivityTierCode.TIER_1_WARNING }
                        )
                    }
                    item {
                        BucketPillTab(
                            label = strings.bucket1yTo18m,
                            count = metrics.tier2ObservationCount,
                            selected = selectedBucketFilter == InactivityTierCode.TIER_2_OBSERVATION,
                            bgColor = Color(0xFFE0E7FF),
                            accentColor = Color(0xFF3730A3),
                            icon = Icons.Filled.Visibility,
                            testTag = "inactive_bucket_1y_18m",
                            onClick = { selectedBucketFilter = InactivityTierCode.TIER_2_OBSERVATION }
                        )
                    }
                    item {
                        BucketPillTab(
                            label = strings.bucket18mTo2y,
                            count = metrics.tier3FinalWarningCount,
                            selected = selectedBucketFilter == InactivityTierCode.TIER_3_FINAL_WARNING,
                            bgColor = Color(0xFFFFE4E6),
                            accentColor = IcCrimsonRed,
                            icon = Icons.Filled.ErrorOutline,
                            testTag = "inactive_bucket_18m_2y",
                            onClick = { selectedBucketFilter = InactivityTierCode.TIER_3_FINAL_WARNING }
                        )
                    }
                    item {
                        BucketPillTab(
                            label = strings.bucket2yPlus,
                            count = metrics.twoYearsCompletedCount,
                            selected = selectedBucketFilter == InactivityTierCode.TIER_4_REVIEW,
                            bgColor = Color(0xFFEDE9FE),
                            accentColor = Color(0xFF6D28D9),
                            icon = Icons.Filled.DeleteOutline,
                            testTag = "inactive_bucket_2y_plus",
                            onClick = { selectedBucketFilter = InactivityTierCode.TIER_4_REVIEW }
                        )
                    }
                    item {
                        BucketPillTab(
                            label = strings.filterReactivated,
                            count = metrics.reactivatedCount,
                            selected = selectedBucketFilter == InactivityTierCode.REACTIVATED,
                            bgColor = Color(0xFFDCFCE7),
                            accentColor = Color(0xFF15803D),
                            icon = Icons.Filled.CheckCircle,
                            testTag = "inactive_bucket_reactivated",
                            onClick = { selectedBucketFilter = InactivityTierCode.REACTIVATED }
                        )
                    }
                }
            }

            // 5. Purple-Header Channel Table
            item {
                Surface(
                    color = IcCardWhite,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFD8DDF2)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val tableScroll = rememberScrollState()
                    Column(modifier = Modifier.horizontalScroll(tableScroll)) {
                        // Header
                        Row(
                            modifier = Modifier
                                .background(Brush.horizontalGradient(listOf(IcPurpleGradientStart, IcPurpleGradientEnd)))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TableHeaderCell(strings.colIndex, 34.dp)
                            TableHeaderCell(strings.colChannelName, 155.dp)
                            TableHeaderCell(strings.colOwnerName, 125.dp)
                            TableHeaderCell(strings.colLastActivity, 95.dp)
                            TableHeaderCell(strings.colInactiveDuration, 130.dp)
                            TableHeaderCell(strings.colVideos, 78.dp)
                            TableHeaderCell(strings.colStorage, 82.dp)
                            TableHeaderCell(strings.colStatus, 118.dp)
                            TableHeaderCell(strings.colActions, 200.dp)
                        }

                        if (filteredSnapshots.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .width(980.dp)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isBn) "এই ক্যাটাগরিতে কোনো নিষ্ক্রিয় চ্যানেল নেই।" else "No channels match this inactivity filter.",
                                    color = IcTextMuted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            filteredSnapshots.forEachIndexed { idx, snap ->
                                val isRowSelected = selectedTargetChannelId == snap.channel.id
                                Row(
                                    modifier = Modifier
                                        .background(
                                            when {
                                                isRowSelected -> Color(0xFFEDE9FE)
                                                idx % 2 == 0 -> Color.White
                                                else -> Color(0xFFF8FAFF)
                                            }
                                        )
                                        .clickable {
                                            selectedTargetChannelId = if (isRowSelected) null else snap.channel.id
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("inactive_row_${snap.channel.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${idx + 1}", color = IcTextDark, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(34.dp))
                                    Row(modifier = Modifier.width(155.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier.size(28.dp).clip(CircleShape).background(IcPurplePrimary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = snap.channel.name.take(1).uppercase(),
                                                color = IcPurplePrimary,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Text(
                                            text = snap.channel.name,
                                            color = IcTextDark,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(snap.ownerName, color = IcTextDark, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(125.dp))
                                    Text(
                                        text = dateFmt.format(Date(snap.channel.lastOwnerActivityAtMs.takeIf { it > 0L } ?: snap.channel.createdAt)),
                                        color = IcTextMuted,
                                        fontSize = 12.sp,
                                        modifier = Modifier.width(95.dp)
                                    )
                                    Text(
                                        text = snap.duration.formatLocalized(strings),
                                        color = IcTextDark,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.width(130.dp)
                                    )
                                    Column(modifier = Modifier.width(78.dp)) {
                                        Text("${snap.videoCount}", color = IcTextDark, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        if (snap.popularProtectedCount > 0) {
                                            Text(
                                                text = "★ ${snap.popularProtectedCount}",
                                                color = Color(0xFF0E9442),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Text(
                                        text = InactiveChannelEngine.formatStorageMb(snap.totalStorageMb),
                                        color = IcTextDark,
                                        fontSize = 12.sp,
                                        modifier = Modifier.width(82.dp)
                                    )
                                    Box(modifier = Modifier.width(118.dp)) {
                                        TierStatusBadge(snap.computedTier, strings)
                                    }
                                    Row(
                                        modifier = Modifier.width(200.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                selectedTargetChannelId = snap.channel.id
                                                vm.ownerSendInactiveChannelMessage(
                                                    channelIds = listOf(snap.channel.id),
                                                    messageType = messageType,
                                                    languageCode = strings.languageCode,
                                                    subject = msgSubject,
                                                    body = msgBody,
                                                    sendViaAppNotification = sendViaAppNotification,
                                                    sendViaEmail = sendViaEmail
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = IcBlueAction, contentColor = Color.White),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("inactive_row_msg_${snap.channel.id}")
                                        ) {
                                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.sendMessageRowBtn, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { inspectSnapshot = snap },
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, IcPurplePrimary),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("inactive_row_details_${snap.channel.id}")
                                        ) {
                                            Text(strings.viewDetailsBtn, fontSize = 11.sp, color = IcPurplePrimary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                HorizontalDivider(color = Color(0xFFE5E9F5))
                            }
                        }
                    }
                }
            }

            // 6. Dual Message Dispatch Panel + Mint Green Summary Panel
            item {
                val msgPanel: @Composable (Modifier) -> Unit = { mod ->
                    Surface(
                        color = IcCardWhite,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, Color(0xFFC7D2FE)),
                        modifier = mod
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Email, contentDescription = null, tint = IcBlueAction)
                                Text(strings.messagePanelTitle, color = Color(0xFF2E1E8F), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(strings.messageTypeLabel, color = IcTextDark, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(
                                    "WARNING" to strings.messageTypeWarning,
                                    "FINAL_NOTICE" to strings.messageTypeFinalNotice,
                                    "CLOSURE_NOTICE" to strings.messageTypeClosureNotice
                                ).forEach { (code, label) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { messageType = code }
                                            .padding(end = 6.dp)
                                            .testTag("inactive_msg_type_$code")
                                    ) {
                                        RadioButton(
                                            selected = messageType == code,
                                            onClick = { messageType = code },
                                            colors = RadioButtonDefaults.colors(selectedColor = IcBlueAction)
                                        )
                                        Text(label, color = IcTextDark, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = msgSubject,
                                onValueChange = { msgSubject = it },
                                label = { Text(strings.messageSubjectLabel) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = IcTextDark,
                                    unfocusedTextColor = IcTextDark
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("inactive_msg_subject_input")
                            )
                            OutlinedTextField(
                                value = msgBody,
                                onValueChange = { msgBody = it },
                                label = { Text(strings.messageBodyLabel) },
                                minLines = 4,
                                maxLines = 6,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = IcTextDark,
                                    unfocusedTextColor = IcTextDark
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("inactive_msg_body_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilterChip(
                                    selected = sendViaAppNotification,
                                    onClick = { sendViaAppNotification = !sendViaAppNotification },
                                    label = { Text(strings.channelAppNotificationToggle) },
                                    leadingIcon = { Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.testTag("inactive_toggle_app_notif")
                                )
                                FilterChip(
                                    selected = sendViaEmail,
                                    onClick = { sendViaEmail = !sendViaEmail },
                                    label = { Text(strings.channelEmailToggle) },
                                    leadingIcon = { Icon(Icons.Filled.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.testTag("inactive_toggle_email")
                                )
                            }
                        }
                    }
                }

                val summaryPanel: @Composable (Modifier) -> Unit = { mod ->
                    Surface(
                        color = Color(0xFFEEFCF3),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, Color(0xFF6EE7B7)),
                        modifier = mod
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = IcGreenVibrant)
                                Text(strings.summaryPanelTitle, color = Color(0xFF065F46), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            SummaryCheckLine("${strings.totalRecipientsLabel} ${targetChannelIds.size} ${strings.personUnit}")
                            SummaryCheckLine("${strings.messageLanguageLabel} ${strings.languageDisplayName}")
                            SummaryCheckLine("${strings.sendTimeLabel} ${strings.sendTimeNowValue}")
                            selectedTargetChannelId?.let { singleId ->
                                val chName = filteredSnapshots.firstOrNull { it.channel.id == singleId }?.channel?.name ?: singleId
                                SummaryCheckLine((if (isBn) "লক্ষ্য চ্যানেল: " else "Target: ") + chName)
                            }
                            HorizontalDivider(color = Color(0xFFA7F3D0))
                            Text(
                                text = if (isBn) "পাঠানো: $totalSentCount • সফল: $totalDeliveredCount • পেন্ডিং/ব্যর্থ: $totalFailedOrPendingCount"
                                else "Sent: $totalSentCount • Delivered: $totalDeliveredCount • Pending/Failed: $totalFailedOrPendingCount",
                                color = Color(0xFF065F46),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("inactive_message_telemetry")
                            )
                            Button(
                                onClick = {
                                    vm.ownerSendInactiveChannelMessage(
                                        channelIds = targetChannelIds,
                                        messageType = messageType,
                                        languageCode = strings.languageCode,
                                        subject = msgSubject,
                                        body = msgBody,
                                        sendViaAppNotification = sendViaAppNotification,
                                        sendViaEmail = sendViaEmail
                                    )
                                },
                                enabled = targetChannelIds.isNotEmpty() && msgSubject.isNotBlank() && msgBody.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = IcGreenVibrant, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("inactive_send_now_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.sendMessageNowBtn, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        msgPanel(Modifier.weight(0.62f))
                        summaryPanel(Modifier.weight(0.38f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        msgPanel(Modifier.fillMaxWidth())
                        summaryPanel(Modifier.fillMaxWidth())
                    }
                }
            }

            // 7. Info Footer Strip
            item {
                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = IcBlueAction, modifier = Modifier.size(18.dp))
                        Text(strings.infoFooterNotice, color = Color(0xFF1E3A8A), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // 8. Server Management & Automated Monitoring Card
            item {
                Surface(
                    color = IcCardWhite,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFD8DDF2)),
                    modifier = Modifier.fillMaxWidth().testTag("inactive_server_status_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Dns, contentDescription = null, tint = IcPurplePrimary)
                                Text(strings.serverStatusTitle, color = IcTextDark, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(
                                text = policy.activeServerProvider,
                                color = IcPurplePrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val lastScanStr = if (policy.lastScanAtMs > 0L) timeFmt.format(Date(policy.lastScanAtMs)) else (if (isBn) "এখনো চলেনি" else "Never")
                        Text(
                            text = if (isBn) {
                                "দৈনিক স্বয়ংক্রিয় স্ক্যান: ${if (policy.autoDailyScanEnabled) "চালু (ON)" else "বন্ধ"} • সর্বশেষ স্ক্যান: $lastScanStr (${policy.lastScanStatus})"
                            } else {
                                "Daily Auto Scan: ${if (policy.autoDailyScanEnabled) "ON" else "OFF"} • Last Scan: $lastScanStr (${policy.lastScanStatus})"
                            },
                            color = IcTextDark,
                            fontSize = 12.sp
                        )
                        Text(
                            text = if (isBn) {
                                "সফল কাজ: ${policy.totalJobsSucceeded} • ব্যর্থ/পেন্ডিং কাজ: ${policy.totalJobsFailed} (কিউতে বাকি: $pendingJobsCount)"
                            } else {
                                "Succeeded Jobs: ${policy.totalJobsSucceeded} • Failed/Queued Jobs: ${policy.totalJobsFailed} (Pending: $pendingJobsCount)"
                            },
                            color = IcTextMuted,
                            fontSize = 12.sp
                        )
                        val warningMsg = serverProbe?.message?.takeIf { !serverProbe!!.success }
                            ?: policy.lastScanErrorMessage.takeIf { it.isNotBlank() }
                        if (!warningMsg.isNullOrBlank()) {
                            Surface(color = Color(0xFFFFF7ED), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, Color(0xFFFDBA74))) {
                                Text(
                                    text = "Server Note: $warningMsg",
                                    color = Color(0xFF9A3412),
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { vm.ownerProbeInactiveServerConnection() },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("inactive_probe_server_btn")
                            ) {
                                Text(if (isBn) "সার্ভার পরীক্ষা" else "Probe Server", fontSize = 12.sp, color = IcPurplePrimary)
                            }
                            Button(
                                onClick = { vm.ownerRetryPendingInactiveJobs() },
                                enabled = pendingJobsCount > 0 || policy.totalJobsFailed > 0,
                                colors = ButtonDefaults.buttonColors(containerColor = IcPurplePrimary, contentColor = Color.White),
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("inactive_retry_jobs_btn")
                            ) {
                                Text(strings.retryPendingJobsBtn, fontSize = 12.sp)
                            }
                        }
                        if (deletedAudits.isNotEmpty()) {
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                            Text(
                                text = if (isBn) "সাম্প্রতিক স্থায়ীভাবে ডিলিটকৃত চ্যানেল (${deletedAudits.size}):" else "Recent Safely Deleted Channels (${deletedAudits.size}):",
                                color = IcTextDark,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            deletedAudits.take(3).forEach { audit ->
                                Text(
                                    text = "• ${audit.channelName}: -${audit.deletedVideoCount} videos (${InactiveChannelEngine.formatStorageMb(audit.freedStorageMb)} freed, ★ ${audit.preservedPopularVideoCount} popular kept)",
                                    color = IcTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Channel Inspection & Safe Review/Deletion Dialog
    inspectSnapshot?.let { snap ->
        val channelVideos = remember(snap.channel.id, allVideos) {
            allVideos.filter { it.channelId == snap.channel.id }
        }
        val popularAssessment = remember(channelVideos, policy) {
            InactiveChannelEngine.assessPopularVideos(channelVideos, policy)
        }
        val graceRemainingMs = (snap.channel.recoveryGraceEndsAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
        val canSafelyDelete = (snap.duration.totalDays >= policy.tier4MinDays || snap.channel.isChannelInactiveSuspended) &&
            snap.channel.deletionNoticeSentAtMs > 0L &&
            snap.channel.recoveryGraceEndsAtMs > 0L &&
            graceRemainingMs == 0L &&
            snap.pendingWithdrawalCount == 0 &&
            snap.channel.balanceBdt <= 0.0

        AlertDialog(
            onDismissRequest = { inspectSnapshot = null },
            title = { Text("${strings.reviewAndDeleteTitle}: ${snap.channel.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("${strings.colOwnerName}: ${snap.ownerName} (${snap.ownerEmail})", fontSize = 12.sp)
                    Text("${strings.colInactiveDuration}: ${snap.duration.formatLocalized(strings)} (${snap.duration.totalDays} days)", fontSize = 12.sp)
                    Text("${strings.colStatus}: ${InactiveChannelLocalization.tierDisplayLabel(snap.computedTier, strings)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${strings.popularVideosProtectedLabel}: ${popularAssessment.popularVideos.size}/${channelVideos.size} (${InactiveChannelEngine.formatStorageMb(popularAssessment.nonPopularStorageMb)} non-popular)",
                        fontSize = 12.sp,
                        color = Color(0xFF15803D)
                    )
                    Text(
                        text = "Balance: ৳${snap.channel.balanceBdt} • Pending Withdrawals: ${snap.pendingWithdrawalCount} • Grace Remaining: ${(graceRemainingMs / 86_400_000L)}d",
                        fontSize = 12.sp
                    )
                    if (popularAssessment.popularVideos.isNotEmpty()) {
                        HorizontalDivider()
                        Text(if (isBn) "সুরক্ষিত জনপ্রিয় ভিডিও:" else "Protected Popular Videos:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        popularAssessment.popularVideos.take(4).forEach { pv ->
                            Text("★ ${pv.title} (${pv.views} views)", fontSize = 11.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            vm.ownerReactivateInactiveChannel(snap.channel.id)
                            inspectSnapshot = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IcGreenVibrant, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("inactive_dialog_reactivate_btn")
                    ) {
                        Text(strings.reactivateChannelBtn)
                    }
                    OutlinedButton(
                        onClick = {
                            vm.ownerSuspendChannelKeepPopularVideos(snap.channel.id)
                            inspectSnapshot = null
                        },
                        modifier = Modifier.fillMaxWidth().testTag("inactive_dialog_suspend_keep_popular_btn")
                    ) {
                        Text(strings.suspendKeepPopularBtn)
                    }
                    Button(
                        onClick = {
                            vm.ownerPermanentlyDeleteInactiveChannel(snap.channel.id)
                            inspectSnapshot = null
                        },
                        enabled = canSafelyDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = IcCrimsonRed, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("inactive_dialog_permanent_delete_btn")
                    ) {
                        Text(strings.permanentDeleteBtn)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectSnapshot = null }) {
                    Text(if (isBn) "বন্ধ করুন" else "Close")
                }
            }
        )
    }

    // Thresholds & Server Configuration Dialog
    if (showPolicyDialog) {
        var t1 by remember { mutableStateOf(policy.tier1MinDays.toString()) }
        var t2 by remember { mutableStateOf(policy.tier2MinDays.toString()) }
        var t3 by remember { mutableStateOf(policy.tier3MinDays.toString()) }
        var t4 by remember { mutableStateOf(policy.tier4MinDays.toString()) }
        var grace by remember { mutableStateOf(policy.recoveryGraceDays.toString()) }
        var minViews by remember { mutableStateOf(policy.popularVideoMinViews.toString()) }
        var preservePop by remember { mutableStateOf(policy.preservePopularVideosOnChannelClose) }
        var autoScan by remember { mutableStateOf(policy.autoDailyScanEnabled) }
        var autoNotif by remember { mutableStateOf(policy.autoSendNotificationsEnabled) }
        var serverProvider by remember { mutableStateOf(policy.activeServerProvider) }
        var endpointUrl by remember { mutableStateOf(policy.serverEndpointUrl) }

        AlertDialog(
            onDismissRequest = { showPolicyDialog = false },
            title = { Text(strings.settingsThresholdsBtn, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = t1, onValueChange = { t1 = it }, label = { Text("Tier 1 Days (6m-1y)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = t2, onValueChange = { t2 = it }, label = { Text("Tier 2 Days (1y-18m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = t3, onValueChange = { t3 = it }, label = { Text("Tier 3 Days (18m-2y)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = t4, onValueChange = { t4 = it }, label = { Text("Tier 4 Days (2y Review)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = grace, onValueChange = { grace = it }, label = { Text("Recovery Grace Days") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = minViews, onValueChange = { minViews = it }, label = { Text("Popular Video Min Views") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Preserve Popular Videos", fontSize = 12.sp)
                        Switch(checked = preservePop, onCheckedChange = { preservePop = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Daily Auto Scan", fontSize = 12.sp)
                        Switch(checked = autoScan, onCheckedChange = { autoScan = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto Tier Notifications", fontSize = 12.sp)
                        Switch(checked = autoNotif, onCheckedChange = { autoNotif = it })
                    }
                    Text("Cloud Server Provider:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    listOf("FIREBASE_CLOUD_ADAPTER", "GOOGLE_CLOUD_RUN_REST", "CUSTOM_CLOUD_SERVER").forEach { mode ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { serverProvider = mode }) {
                            RadioButton(selected = serverProvider == mode, onClick = { serverProvider = mode })
                            Text(mode, fontSize = 11.sp)
                        }
                    }
                    if (serverProvider != "FIREBASE_CLOUD_ADAPTER") {
                        OutlinedTextField(
                            value = endpointUrl,
                            onValueChange = { endpointUrl = it },
                            label = { Text("REST Webhook Endpoint URL") },
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerUpdateInactiveChannelPolicy(
                            policy.copy(
                                tier1MinDays = t1.toIntOrNull() ?: policy.tier1MinDays,
                                tier2MinDays = t2.toIntOrNull() ?: policy.tier2MinDays,
                                tier3MinDays = t3.toIntOrNull() ?: policy.tier3MinDays,
                                tier4MinDays = t4.toIntOrNull() ?: policy.tier4MinDays,
                                recoveryGraceDays = grace.toIntOrNull() ?: policy.recoveryGraceDays,
                                popularVideoMinViews = minViews.toLongOrNull() ?: policy.popularVideoMinViews,
                                preservePopularVideosOnChannelClose = preservePop,
                                autoDailyScanEnabled = autoScan,
                                autoSendNotificationsEnabled = autoNotif,
                                activeServerProvider = serverProvider,
                                serverEndpointUrl = endpointUrl.trim()
                            )
                        )
                        showPolicyDialog = false
                    },
                    modifier = Modifier.testTag("inactive_save_policy_btn")
                ) {
                    Text(if (isBn) "সংরক্ষণ করুন" else "Save Policy")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPolicyDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun InactiveGradientStatCard(
    title: String,
    value: String,
    icon: ImageVector,
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(colors))
            .padding(vertical = 12.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(title, color = Color.White.copy(alpha = 0.94f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun BucketPillTab(
    label: String,
    count: Int,
    selected: Boolean,
    bgColor: Color,
    accentColor: Color,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accentColor else accentColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
            Text(label, color = Color(0xFF1E293B), fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp)
            Text("$count", color = accentColor, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.width(width),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun TierStatusBadge(tier: String, strings: InactiveChannelStrings) {
    val bgColor = when (tier) {
        InactivityTierCode.TIER_1_WARNING -> Color(0xFFF59E0B)
        InactivityTierCode.TIER_2_OBSERVATION -> Color(0xFFF97316)
        InactivityTierCode.TIER_3_FINAL_WARNING -> IcCrimsonRed
        InactivityTierCode.TIER_4_REVIEW -> Color(0xFF7C3AED)
        InactivityTierCode.SUSPENDED_KEEP_POPULAR -> Color(0xFF475569)
        InactivityTierCode.REACTIVATED -> IcGreenVibrant
        else -> IcBlueAction
    }
    Surface(color = bgColor, shape = RoundedCornerShape(50)) {
        Text(
            text = InactiveChannelLocalization.tierDisplayLabel(tier, strings),
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SummaryCheckLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = IcGreenVibrant, modifier = Modifier.size(16.dp))
        Text(text, color = IcTextDark, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
