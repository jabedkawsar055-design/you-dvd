package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.*
import com.example.model.*
import com.example.ui.components.MetricStatCard
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.theme.TuboxLiveCyan
import com.example.ui.theme.TuboxViolet
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun OwnerCreatorPaymentManagementScreen(vm: TuboxViewModel) {
    val platformConfig by vm.platformConfig.collectAsStateWithLifecycle()
    val paymentSystemConfig by vm.paymentSystemConfig.collectAsStateWithLifecycle()
    val overview by vm.ownerPaymentOverview.collectAsStateWithLifecycle()
    val creatorRows by vm.creatorPayoutSummaryList.collectAsStateWithLifecycle()
    val accounts by vm.allPaymentAccounts.collectAsStateWithLifecycle()
    val payouts by vm.allCreatorPayouts.collectAsStateWithLifecycle()
    val complaints by vm.allPaymentComplaints.collectAsStateWithLifecycle()
    val auditLogs by vm.paymentAuditLogs.collectAsStateWithLifecycle()

    LaunchedEffect(accounts.size, payouts.size, complaints.size) {
        vm.refreshOwnerPaymentCenter()
    }

    var subTab by remember { mutableIntStateOf(0) } // 0=Overview, 1=Methods & API, 2=Monthly Payouts, 3=Review & Complaints

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_bd_payment_settings")
    ) {
        ScrollableTabRow(selectedTabIndex = subTab, edgePadding = 0.dp) {
            Tab(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                text = { Text("আয় ও ক্রিয়েটর (${creatorRows.size})") },
                modifier = Modifier.testTag("owner_pay_subtab_overview")
            )
            Tab(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                text = { Text("পেমেন্ট মেথড ও API") },
                modifier = Modifier.testTag("owner_pay_subtab_methods")
            )
            Tab(
                selected = subTab == 2,
                onClick = { subTab = 2 },
                text = { Text("মাসিক পেমেন্ট (${payouts.size})") },
                modifier = Modifier.testTag("owner_pay_subtab_payouts")
            )
            val pendingReviewBadge = accounts.count {
                it.hasPendingChange ||
                    it.verificationStatus == PaymentAccountVerificationStatus.PENDING_VERIFICATION ||
                    it.verificationStatus == PaymentAccountVerificationStatus.UNDER_REVIEW
            } + complaints.count { it.status == PaymentComplaintStatus.OPEN || it.status == PaymentComplaintStatus.UNDER_REVIEW }
            Tab(
                selected = subTab == 3,
                onClick = { subTab = 3 },
                text = { Text(if (pendingReviewBadge > 0) "যাচাই ও অভিযোগ ($pendingReviewBadge)" else "যাচাই ও অভিযোগ") },
                modifier = Modifier.testTag("owner_pay_subtab_reviews")
            )
        }

        when (subTab) {
            0 -> OwnerOverviewAndCreatorsTab(
                overview = overview ?: OwnerPaymentOverview(),
                creatorRows = creatorRows,
                accounts = accounts,
                payouts = payouts,
                onRefresh = { vm.refreshOwnerPaymentCenter() }
            )
            1 -> OwnerPaymentMethodsControlTab(
                vm = vm,
                platformConfig = platformConfig,
                paymentSystemConfig = paymentSystemConfig
            )
            2 -> OwnerMonthlyPayoutsTab(
                vm = vm,
                platformConfig = platformConfig,
                paymentSystemConfig = paymentSystemConfig,
                creatorRows = creatorRows,
                payouts = payouts
            )
            3 -> OwnerReviewsComplaintsAndLogsTab(
                vm = vm,
                accounts = accounts,
                complaints = complaints,
                auditLogs = auditLogs
            )
        }
    }
}

@Composable
private fun OwnerOverviewAndCreatorsTab(
    overview: OwnerPaymentOverview,
    creatorRows: List<CreatorPayoutSummaryRow>,
    accounts: List<PaymentAccountEntity>,
    payouts: List<CreatorPayoutTransactionEntity>,
    onRefresh: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedCreator by remember { mutableStateOf<CreatorPayoutSummaryRow?>(null) }

    val filteredRows = remember(creatorRows, search) {
        val q = search.trim()
        if (q.isBlank()) creatorRows
        else creatorRows.filter {
            it.channelName.contains(q, ignoreCase = true) ||
                it.ownerName.contains(q, ignoreCase = true) ||
                it.channelId.contains(q, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("owner_income_overview_tab"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("ক্রিয়েটর আয় ও পেমেন্ট ওভারভিউ", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onRefresh, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "ওভারভিউ রিফ্রেশ করুন")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("মোট ক্রিয়েটর", "${overview.totalCreators}", icon = Icons.Filled.People, modifier = Modifier.weight(1f))
                MetricStatCard("মনিটাইজড চ্যানেল", "${overview.monetizedChannelsCount}", icon = Icons.Filled.Verified, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("মোট ক্রিয়েটর আয়", "৳${"%.2f".format(overview.totalCreatorIncomeBdt)}", icon = Icons.Filled.TrendingUp, accentColor = TuboxLiveCyan, modifier = Modifier.weight(1f))
                MetricStatCard("চলতি মাসের আয়", "৳${"%.2f".format(overview.currentMonthTotalIncomeBdt)}", icon = Icons.Filled.Today, accentColor = TuboxViolet, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("মোট প্রদেয় (Payable)", "৳${"%.2f".format(overview.totalPayableBdt)}", icon = Icons.Filled.AccountBalanceWallet, accentColor = TuboxAmber, modifier = Modifier.weight(1f))
                MetricStatCard("ইতিমধ্যে পরিশোধিত", "৳${"%.2f".format(overview.alreadyPaidBdt)}", icon = Icons.Filled.Paid, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard("বকেয়া (Pending Dues)", "৳${"%.2f".format(overview.pendingDuesBdt)}", icon = Icons.Filled.Schedule, accentColor = TuboxCrimson, modifier = Modifier.weight(1f))
                MetricStatCard("আগামী মাসিক অনুমান", "৳${"%.2f".format(overview.nextMonthlyPayoutEstimateBdt)}", icon = Icons.Filled.CalendarMonth, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("ক্রিয়েটর পেমেন্ট তালিকা (${filteredRows.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("চ্যানেল বা মালিকের নাম খুঁজুন...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "ক্রিয়েটর খুঁজুন") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filteredRows, key = { it.channelId }) { row ->
            Card(
                onClick = { selectedCreator = row },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("owner_creator_row_${row.channelId}")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.channelName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("মালিক: ${row.ownerName} • ID: ${row.channelId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (row.accountVerificationStatus != null) {
                            VerificationStatusPill(status = row.accountVerificationStatus)
                        }
                    }
                    Text(
                        "মোট আয়: ৳${"%.2f".format(row.totalIncomeBdt)} • চলতি মাস: ৳${"%.2f".format(row.currentMonthIncomeBdt)} • গত মাস: ৳${"%.2f".format(row.previousMonthIncomeBdt)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "অনুমোদিত: ৳${"%.2f".format(row.approvedIncomeBdt)} • বকেয়া: ৳${"%.2f".format(row.pendingDuesBdt)} • মাধ্যম: ${row.selectedMethodLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TuboxEmerald
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        row.latestPayoutStatus?.let { st ->
                            PayoutStatusPill(status = st)
                        }
                        if (row.hasPendingAccountChange) {
                            Text("অ্যাকাউন্ট পরিবর্তন অপেক্ষমাণ", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                        }
                    }
                }
            }
        }
    }

    selectedCreator?.let { row ->
        val chAccounts = accounts.filter { it.channelId == row.channelId }
        val chPayouts = payouts.filter { it.creatorChannelId == row.channelId }
        AlertDialog(
            onDismissRequest = { selectedCreator = null },
            title = { Text("${row.channelName} — বিস্তারিত", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("মালিক: ${row.ownerName} (${row.ownerUserId})", style = MaterialTheme.typography.bodySmall)
                    Text("মোট আয়: ৳${"%.2f".format(row.totalIncomeBdt)} | বকেয়া: ৳${"%.2f".format(row.pendingDuesBdt)} | Paid: ৳${"%.2f".format(row.alreadyPaidBdt)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    HorizontalDivider()
                    Text("পেমেন্ট অ্যাকাউন্ট (${chAccounts.size}):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (chAccounts.isEmpty()) Text("কোনো অ্যাকাউন্ট জমা হয়নি।", style = MaterialTheme.typography.bodySmall)
                    chAccounts.forEach { acc ->
                        Text("• ${acc.providerDisplayName}: ${acc.accountNumberOrIban} [${acc.verificationStatus.bilingualLabel}]", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    Text("পেমেন্ট ইতিহাস (${chPayouts.size}):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (chPayouts.isEmpty()) Text("এখনও কোনো পেমেন্ট রেকর্ড নেই।", style = MaterialTheme.typography.bodySmall)
                    chPayouts.forEach { p ->
                        Text("• ${p.billingMonthKey}: ৳${"%.2f".format(p.amountBdt)} [${p.status.bilingualLabel}] ${if (p.transactionId.isNotBlank()) "Tx:${p.transactionId}" else ""}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedCreator = null }) { Text("বন্ধ করুন") } }
        )
    }
}

@Composable
private fun OwnerPaymentMethodsControlTab(
    vm: TuboxViewModel,
    platformConfig: PlatformConfigEntity,
    paymentSystemConfig: PaymentSystemConfigEntity
) {
    var selectedCategory by remember { mutableStateOf<BankCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var editingGatewayApi by remember { mutableStateOf<InternationalPaymentGateway?>(null) }

    val enabledMfsSet = remember(platformConfig.enabledMfsCsv) {
        BangladeshPaymentCatalog.parseEnabledSet(platformConfig.enabledMfsCsv)
    }
    val enabledBanksSet = remember(platformConfig.enabledBanksCsv) {
        BangladeshPaymentCatalog.parseEnabledSet(platformConfig.enabledBanksCsv)
    }
    val enabledIntlSet = remember(paymentSystemConfig.enabledIntlMethodsCsv) {
        BangladeshPaymentCatalog.parseEnabledSet(paymentSystemConfig.enabledIntlMethodsCsv)
    }
    val configuredIntlApiSet = remember(paymentSystemConfig.intlApiConfiguredCsv) {
        BangladeshPaymentCatalog.parseEnabledSet(paymentSystemConfig.intlApiConfiguredCsv)
    }
    val approvedIntlApiSet = remember(paymentSystemConfig.intlOwnerApprovedCsv) {
        BangladeshPaymentCatalog.parseEnabledSet(paymentSystemConfig.intlOwnerApprovedCsv)
    }

    val filteredBanks = remember(selectedCategory, searchQuery) {
        BangladeshPaymentCatalog.scheduledBanks.filter { bank ->
            val catOk = selectedCategory == null || bank.category == selectedCategory
            val q = searchQuery.trim()
            val queryOk = q.isBlank() ||
                bank.nameBn.contains(q, ignoreCase = true) ||
                bank.nameEn.contains(q, ignoreCase = true) ||
                bank.shortCode.contains(q, ignoreCase = true)
            catOk && queryOk
        }.sortedByDescending { it.isPrimaryTwelve }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("owner_payment_methods_tab"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Focus Section 1: Bangladesh Mobile Banking (bKash, Rocket, Nagad + upay)
        item {
            Text("১. বাংলাদেশ মোবাইল ব্যাংকিং নিয়ন্ত্রণ (MFS)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(BangladeshPaymentCatalog.mfsProviders, key = { it.id }) { provider ->
            val isOn = provider.id in enabledMfsSet
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MfsBrandLogoBadge(provider = provider)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(provider.fullDisplayLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (isOn) "চালু — ক্রিয়েটররা ব্যবহার করতে পারবেন" else "বন্ধ — ক্রিয়েটরদের থেকে সম্পূর্ণ লুকানো",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isOn) TuboxEmerald else TuboxCrimson
                        )
                    }
                    PaymentToggleStatusBox(
                        enabled = isOn,
                        interactive = true,
                        testTagValue = "owner_toggle_${provider.id}",
                        onToggle = { vm.ownerToggleMfsProvider(provider.id, !isOn) }
                    )
                }
            }
        }

        // Section 2: 12 Primary Bangladesh Banks Highlight + Full Scheduled Search
        item {
            Spacer(Modifier.height(4.dp))
            Text("২. বাংলাদেশ ব্যাংক পেমেন্ট (১২টি প্রধান ব্যাংক + তফসিলি তালিকা)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("ব্যাংকের নাম খুঁজুন...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("owner_bank_search_input")
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("সব (${BangladeshPaymentCatalog.scheduledBanks.size})") }
                    )
                }
                items(BankCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.titleBn) }
                    )
                }
            }
        }
        items(filteredBanks, key = { "owner_${it.id}" }) { bank ->
            val isOn = bank.id in enabledBanksSet
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), shape = RoundedCornerShape(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BankBrandLogoBadge(bank = bank)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(bank.nameBn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            if (bank.isPrimaryTwelve) {
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                                    Text("প্রধান ১২", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                        Text(bank.nameEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PaymentToggleStatusBox(
                        enabled = isOn,
                        interactive = true,
                        testTagValue = "owner_toggle_${bank.id}",
                        onToggle = { vm.ownerToggleBankProvider(bank.id, !isOn) }
                    )
                }
            }
        }

        // Section 3: International Payment Gateways + Honest API Config
        item {
            Spacer(Modifier.height(6.dp))
            Text("৩. আন্তর্জাতিক পেমেন্ট সিস্টেম ও API কনফিগারেশন", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = "কোনো বহিরাগত API কী সংযুক্ত না থাকলে স্বয়ংক্রিয় গেটওয়ে পেমেন্ট বন্ধ থাকবে; শুধুমাত্র Owner ম্যানুয়াল ট্রান্সফার বা API কনফিগার করার পর অনুমোদিত পেমেন্ট করা যাবে।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(InternationalPaymentGateway.entries, key = { it.id }) { gateway ->
            val isOn = platformConfig.internationalPaymentsEnabled && gateway.id in enabledIntlSet
            val apiReady = gateway.id in configuredIntlApiSet && gateway.id in approvedIntlApiSet
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, if (isOn) TuboxEmerald.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IntlGatewayLogoBadge(gateway = gateway)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(gateway.fullDisplayLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (apiReady) "API কনফিগার ও Owner অনুমোদিত" else "API সংযুক্ত নয় — ম্যানুয়াল পেমেন্ট মোড",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (apiReady) TuboxEmerald else TuboxAmber
                            )
                        }
                        PaymentToggleStatusBox(
                            enabled = isOn,
                            interactive = true,
                            testTagValue = "owner_toggle_${gateway.id}",
                            onToggle = { vm.ownerToggleIntlMethod(gateway.id, !isOn) }
                        )
                    }
                    OutlinedButton(
                        onClick = { editingGatewayApi = gateway },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_config_intl_${gateway.id}")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("API ও অনুমোদন কনফিগার করুন")
                    }
                }
            }
        }
    }

    editingGatewayApi?.let { gateway ->
        var apiConfigured by remember { mutableStateOf(gateway.id in configuredIntlApiSet) }
        var ownerApproved by remember { mutableStateOf(gateway.id in approvedIntlApiSet) }
        var summaryNote by remember { mutableStateOf(paymentSystemConfig.intlConfigSummaryNote) }

        AlertDialog(
            onDismissRequest = { editingGatewayApi = null },
            title = { Text("${gateway.nameEn} API কনফিগারেশন", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "সতর্কতা: প্রকৃত সার্ভার গেটওয়ে ক্রেডেনশিয়াল সেট করা না থাকলে এটি বন্ধ রাখুন এবং ম্যানুয়াল ব্যাংক/গেটওয়ে রসিদ দিয়ে পেমেন্ট সম্পন্ন করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TuboxAmber
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("External API Configured", modifier = Modifier.weight(1f))
                        Switch(checked = apiConfigured, onCheckedChange = { apiConfigured = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Owner Approved for Payouts", modifier = Modifier.weight(1f))
                        Switch(checked = ownerApproved, onCheckedChange = { ownerApproved = it })
                    }
                    OutlinedTextField(
                        value = summaryNote,
                        onValueChange = { summaryNote = it },
                        label = { Text("গেটওয়ে নোট (গোপন কী/পাসওয়ার্ড দেবেন না)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerConfigureIntlGateway(gateway.id, apiConfigured, ownerApproved, summaryNote) {
                            editingGatewayApi = null
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { editingGatewayApi = null }) { Text("বাতিল") } }
        )
    }
}
