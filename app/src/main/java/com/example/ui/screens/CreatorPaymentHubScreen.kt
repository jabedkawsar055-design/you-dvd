package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.*
import com.example.localization.TuboxUiStrings
import com.example.model.*
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MetricStatCard
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxEmerald
import com.example.ui.theme.TuboxLiveCyan
import com.example.ui.theme.TuboxViolet
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CreatorPaymentHubScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onCreateChannel: () -> Unit,
    onOpenSignIn: () -> Unit
) {
    val context = LocalContext.current
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val platformConfig by vm.platformConfig.collectAsStateWithLifecycle()
    val paymentSystemConfig by vm.paymentSystemConfig.collectAsStateWithLifecycle()
    val accounts by vm.myPaymentAccounts.collectAsStateWithLifecycle()
    val payouts by vm.myCreatorPayouts.collectAsStateWithLifecycle()
    val complaints by vm.myPaymentComplaints.collectAsStateWithLifecycle()
    val dashboard by vm.creatorIncomeDashboard.collectAsStateWithLifecycle()
    val details by vm.creatorIncomeDetails.collectAsStateWithLifecycle()

    if (currentUser == null) {
        EmptyStateView(
            icon = Icons.Filled.Person,
            title = "সাইন ইন প্রয়োজন",
            subtitle = "YOU DVD Creator Payment ব্যবহার করতে আগে সাইন ইন করুন।",
            actionLabel = strings.signIn,
            onAction = onOpenSignIn
        )
        return
    }

    if (myChannel == null) {
        EmptyStateView(
            icon = Icons.Filled.Tv,
            title = "আগে চ্যানেল তৈরি করুন",
            subtitle = "আয়, পেমেন্ট অ্যাকাউন্ট এবং মাসিক পেমেন্ট দেখতে আপনার একটি নিজস্ব চ্যানেল থাকতে হবে।",
            actionLabel = strings.createChannel,
            onAction = onCreateChannel
        )
        return
    }

    val channel = myChannel!!
    val user = currentUser!!
    LaunchedEffect(channel.id, user.id) {
        vm.refreshCreatorPaymentCenter(channel.id)
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Income, 1=Account, 2=History, 3=Complaints

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("tubox_creator_payment_hub")
        ) {
            // Header + Admin Contact & Monthly Payout Banner
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "YOU DVD Creator Payment",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${channel.name} • মাসিক অটো-শিডিউল পেমেন্ট (${paymentSystemConfig.monthlyPayoutScheduleDay.labelBn})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { vm.refreshCreatorPaymentCenter(channel.id) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "আয়ের তথ্য রিফ্রেশ করুন")
                    }
                }

                AdminSupportContactBanner(
                    phone = platformConfig.ownerSupportPhone,
                    helpNote = paymentSystemConfig.ownerPaymentHelpNoteBn,
                    callEnabled = platformConfig.ownerCallEnabled,
                    onCall = {
                        val tel = platformConfig.ownerSupportPhone.trim()
                        if (tel.isNotBlank()) {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel")))
                        }
                    }
                )
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("আয় ও রিপোর্ট") },
                    modifier = Modifier.testTag("creator_tab_income")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("অ্যাকাউন্ট") },
                    modifier = Modifier.testTag("creator_tab_account")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("হিস্টোরি (${payouts.size})") },
                    modifier = Modifier.testTag("creator_tab_history")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("অভিযোগ (${complaints.size})") },
                    modifier = Modifier.testTag("creator_tab_complaints")
                )
            }

            when (selectedTab) {
                0 -> CreatorIncomeAndDetailsTab(
                    channel = channel,
                    dashboard = dashboard,
                    details = details,
                    scheduleDay = paymentSystemConfig.monthlyPayoutScheduleDay,
                    minPayoutBdt = maxOf(paymentSystemConfig.minPayoutBdt, platformConfig.minWithdrawalBdt)
                )
                1 -> CreatorPaymentAccountTab(
                    vm = vm,
                    user = user,
                    channel = channel,
                    platformConfig = platformConfig,
                    paymentSystemConfig = paymentSystemConfig,
                    accounts = accounts
                )
                2 -> CreatorPaymentHistoryTab(payouts = payouts)
                3 -> CreatorPaymentComplaintsTab(
                    vm = vm,
                    payouts = payouts,
                    complaints = complaints
                )
            }
        }
    }
}

@Composable
private fun AdminSupportContactBanner(
    phone: String,
    helpNote: String,
    callEnabled: Boolean,
    onCall: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("creator_admin_contact_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Filled.SupportAgent, contentDescription = "অ্যাডমিন যোগাযোগ", tint = TuboxEmerald)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "অ্যাডমিন যোগাযোগ (Admin Contact): $phone",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = helpNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (callEnabled && phone.isNotBlank()) {
                FilledTonalButton(
                    onClick = onCall,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("creator_call_admin_btn")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = "অ্যাডমিনকে কল করুন", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("কল")
                }
            }
        }
    }
}

@Composable
private fun CreatorIncomeAndDetailsTab(
    channel: ChannelEntity,
    dashboard: CreatorIncomeDashboard?,
    details: CreatorIncomeDetailsReport?,
    scheduleDay: MonthlyPayoutDay,
    minPayoutBdt: Double
) {
    val dash = dashboard ?: CreatorIncomeDashboard(
        channelId = channel.id,
        channelName = channel.name,
        isMonetized = channel.monetizationStatus == MonetizationStatus.APPROVED,
        monetizationStatus = channel.monetizationStatus,
        totalIncomeBdt = channel.totalEarningsBdt,
        pendingPayoutBdt = channel.balanceBdt,
        estimatedNextPaymentDateLabel = scheduleDay.computeNextPaymentDate().first,
        minPayoutThresholdBdt = minPayoutBdt
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("creator_income_dashboard_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = TuboxEmerald.copy(alpha = 0.10f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "মাসিক পেমেন্ট সময়সূচি (Monthly Auto Schedule Only)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TuboxEmerald
                    )
                    Text(
                        text = "সম্ভাব্য পরবর্তী পেমেন্ট: ${dash.estimatedNextPaymentDateLabel} (${scheduleDay.labelBn}) • ন্যূনতম সীমা: ৳${minPayoutBdt.toInt()}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "চ্যানেলের নিজের টাকা উত্তোলন (Self-Withdraw) বন্ধ — অনুমোদিত অ্যাকাউন্টে Owner কর্তৃক মাসিক পেমেন্ট পাঠানো হয়।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 9 Core Dashboard Metrics
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("মোট আয় (Total)", "৳${"%.2f".format(dash.totalIncomeBdt)}", icon = Icons.Filled.AccountBalanceWallet, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
                MetricStatCard("আজকের আয় (Today)", "৳${"%.2f".format(dash.todayIncomeBdt)}", icon = Icons.Filled.Today, accentColor = TuboxLiveCyan, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("গতকালের আয় (Yesterday)", "৳${"%.2f".format(dash.yesterdayIncomeBdt)}", icon = Icons.Filled.History, accentColor = TuboxViolet, modifier = Modifier.weight(1f))
                MetricStatCard("চলতি মাস (This Month)", "৳${"%.2f".format(dash.currentMonthIncomeBdt)}", icon = Icons.Filled.CalendarMonth, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("গত মাস (Last Month)", "৳${"%.2f".format(dash.lastMonthIncomeBdt)}", icon = Icons.Filled.DateRange, accentColor = TuboxAmber, modifier = Modifier.weight(1f))
                MetricStatCard("অনুমোদিত আয় (Approved)", "৳${"%.2f".format(dash.approvedIncomeBdt)}", icon = Icons.Filled.Verified, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("অপেক্ষমাণ পেমেন্ট (Pending)", "৳${"%.2f".format(dash.pendingPayoutBdt)}", icon = Icons.Filled.Schedule, accentColor = TuboxAmber, modifier = Modifier.weight(1f))
                MetricStatCard("পরিশোধিত (Already Paid)", "৳${"%.2f".format(dash.alreadyPaidBdt)}", icon = Icons.Filled.Paid, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
            }
        }

        // Revenue Sources Breakdown
        if (details != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("আয়ের উৎস বিভাজন (Income Sources)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IncomeSourceRow("নিয়মিত ভিডিও (Regular Videos)", details.regularVideoIncomeBdt)
                        IncomeSourceRow("শর্টস ভিডিও (Shorts)", details.shortsIncomeBdt)
                        IncomeSourceRow("বিজ্ঞাপন আয় (Verified Ads Share)", details.adsIncomeBdt)
                        IncomeSourceRow("লাইভ স্ট্রিমিং (Live Streams)", details.liveIncomeBdt)
                        HorizontalDivider()
                        Text(
                            text = "গত মাসের রিপোর্ট (${details.previousMonthLabel}): অর্জিত ৳${"%.2f".format(details.previousMonthIncomeBdt)} • পরিশোধিত ৳${"%.2f".format(details.previousMonthPaidBdt)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Daily & Monthly Reports
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("দৈনিক আয় (গত ৭ দিন)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        details.dailyBreakdown.forEach { d ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(d.label, style = MaterialTheme.typography.bodySmall)
                                Text("৳${"%.2f".format(d.earnedBdt)} (${d.watchSeconds}s)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("মাসিক রিপোর্ট (গত ৬ মাস)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        details.monthlyBreakdown.forEach { m ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(m.label, style = MaterialTheme.typography.bodySmall)
                                Text("আয়: ৳${"%.2f".format(m.earnedBdt)} • Paid: ৳${"%.2f".format(m.paidBdt)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Per-Video Income Breakdown
            item {
                Text("ভিডিও-ভিত্তিক আয় (Per-Video Breakdown: ${details.perVideoBreakdown.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (details.perVideoBreakdown.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Text("এখনও কোনো ভিডিওর ওয়াচ আয় রেকর্ড হয়নি।", modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                items(details.perVideoBreakdown, key = { it.videoId }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val kind = when {
                                    item.isLiveRecording -> "Live"
                                    item.contentType == ContentType.SHORT -> "Shorts"
                                    else -> "Video"
                                }
                                Text("$kind • ${item.views} views • ${item.watchTimeSeconds}s watch", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("৳${"%.2f".format(item.earnedBdt)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TuboxEmerald)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomeSourceRow(label: String, amountBdt: Double) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text("৳${"%.2f".format(amountBdt)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = TuboxEmerald)
    }
}

@Composable
private fun CreatorPaymentHistoryTab(payouts: List<CreatorPayoutTransactionEntity>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("creator_payment_history_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (payouts.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Text(
                        text = "এখনও কোনো মাসিক পেমেন্ট লেনদেন তৈরি হয়নি। নির্ধারিত মাসিক পেমেন্ট তারিখে যোগ্য ব্যালেন্স পেমেন্ট তালিকায় যুক্ত হবে।",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(payouts, key = { it.id }) { payout ->
                val dateStr = remember(payout.updatedAt) {
                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(payout.updatedAt))
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("creator_payout_row_${payout.id}")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("মাস: ${payout.billingMonthKey} • ৳${"%.2f".format(payout.amountBdt)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            PayoutStatusPill(status = payout.status)
                        }
                        Text("${payout.methodDisplayName} (${payout.accountNumberOrMasked})", style = MaterialTheme.typography.bodyMedium)
                        Text("তারিখ: $dateStr", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (payout.transactionId.isNotBlank()) {
                            Text("Transaction ID: ${payout.transactionId}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = TuboxEmerald)
                        }
                        if (payout.receiptNote.isNotBlank() || payout.receiptImageUri.isNotBlank()) {
                            Surface(color = TuboxEmerald.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = "রসিদ/প্রমাণপত্র: ${payout.receiptNote.ifBlank { payout.receiptImageUri }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TuboxEmerald,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                        if (payout.adminNote.isNotBlank()) {
                            Text("নোট: ${payout.adminNote}", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorPaymentComplaintsTab(
    vm: TuboxViewModel,
    payouts: List<CreatorPayoutTransactionEntity>,
    complaints: List<PaymentComplaintEntity>
) {
    var selectedPayout by remember { mutableStateOf<CreatorPayoutTransactionEntity?>(null) }
    var payoutMenuExpanded by remember { mutableStateOf(false) }
    var monthInput by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var proofImageUri by remember { mutableStateOf("") }

    val proofPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) proofImageUri = uri.toString()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("creator_payment_complaints_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("পেমেন্ট অভিযোগ বা সহায়তা ফর্ম (Payment Complaint)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (payouts.isNotEmpty()) {
                        Box {
                            OutlinedButton(
                                onClick = { payoutMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(
                                    selectedPayout?.let { "${it.billingMonthKey} • ৳${"%.2f".format(it.amountBdt)} (${it.status.labelEn})" }
                                        ?: "সংশ্লিষ্ট পেমেন্ট নির্বাচন করুন (ঐচ্ছিক)",
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(expanded = payoutMenuExpanded, onDismissRequest = { payoutMenuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("নির্দিষ্ট পেমেন্ট নয় (সাধারণ অভিযোগ)") },
                                    onClick = { selectedPayout = null; payoutMenuExpanded = false }
                                )
                                payouts.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text("${p.billingMonthKey} • ৳${"%.2f".format(p.amountBdt)} (${p.status.labelEn})") },
                                        onClick = {
                                            selectedPayout = p
                                            monthInput = p.billingMonthKey
                                            payoutMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = monthInput,
                        onValueChange = { monthInput = it },
                        label = { Text("মাস (যেমন: 2026-04)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("complaint_month_input")
                    )
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("অভিযোগের বিষয় *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("complaint_subject_input")
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("বিস্তারিত বিবরণ *") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("complaint_details_input")
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                proofPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("complaint_pick_photo_btn")
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = "প্রমাণ ছবি সংযুক্ত করুন", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (proofImageUri.isBlank()) "প্রমাণ ছবি (ঐচ্ছিক)" else "ছবি যুক্ত হয়েছে ✓")
                        }
                        if (proofImageUri.isNotBlank()) {
                            TextButton(onClick = { proofImageUri = "" }) { Text("মুছুন") }
                        }
                    }
                    Button(
                        onClick = {
                            vm.submitPaymentComplaint(
                                relatedPayoutId = selectedPayout?.id.orEmpty(),
                                billingMonthKey = monthInput,
                                subject = subject,
                                details = details,
                                proofImageUri = proofImageUri,
                                onSubmitted = {
                                    subject = ""
                                    details = ""
                                    proofImageUri = ""
                                    selectedPayout = null
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("creator_submit_complaint_btn")
                    ) {
                        Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("অভিযোগ জমা দিন")
                    }
                }
            }
        }

        item {
            Text("আমার জমা দেওয়া অভিযোগ (${complaints.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(complaints, key = { it.id }) { cmp ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(cmp.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        ComplaintStatusPill(status = cmp.status)
                    }
                    if (cmp.billingMonthKey.isNotBlank()) {
                        Text("মাস: ${cmp.billingMonthKey}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(cmp.details, style = MaterialTheme.typography.bodySmall)
                    if (cmp.proofImageUri.isNotBlank()) {
                        Text("প্রমাণ ছবি সংযুক্ত: ${cmp.proofImageUri.take(48)}", style = MaterialTheme.typography.labelSmall, color = TuboxLiveCyan)
                    }
                    if (cmp.ownerReply.isNotBlank()) {
                        Surface(color = TuboxEmerald.copy(alpha = 0.12f), shape = RoundedCornerShape(8.dp)) {
                            Text("Owner উত্তর: ${cmp.ownerReply}", style = MaterialTheme.typography.bodySmall, color = TuboxEmerald, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            }
        }
    }
}
