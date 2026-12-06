package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import com.example.data.local.*
import com.example.model.*
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.theme.TuboxLiveCyan
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerMonthlyPayoutsTab(
    vm: TuboxViewModel,
    platformConfig: PlatformConfigEntity,
    paymentSystemConfig: PaymentSystemConfigEntity,
    creatorRows: List<CreatorPayoutSummaryRow>,
    payouts: List<CreatorPayoutTransactionEntity>
) {
    var selectedDay by remember(paymentSystemConfig) { mutableStateOf(paymentSystemConfig.monthlyPayoutScheduleDay) }
    var minPayoutInput by remember(paymentSystemConfig, platformConfig) {
        mutableStateOf(maxOf(paymentSystemConfig.minPayoutBdt, platformConfig.minWithdrawalBdt).toInt().toString())
    }
    var supportPhoneInput by remember(platformConfig) { mutableStateOf(platformConfig.ownerSupportPhone) }
    var helpNoteInput by remember(paymentSystemConfig) { mutableStateOf(paymentSystemConfig.ownerPaymentHelpNoteBn) }

    var billingMonthInput by remember {
        mutableStateOf(vm.repository.creatorPaymentEngine.calculator.currentMonthKey())
    }
    var statusFilter by remember { mutableStateOf<CreatorPayoutStatus?>(null) }

    var markPaidTarget by remember { mutableStateOf<CreatorPayoutTransactionEntity?>(null) }
    var failOrRejectTarget by remember { mutableStateOf<Pair<CreatorPayoutTransactionEntity, CreatorPayoutStatus>?>(null) }

    val filteredPayouts = remember(payouts, statusFilter) {
        if (statusFilter == null) payouts else payouts.filter { it.status == statusFilter }
    }

    val eligibleEstimateCount = remember(creatorRows, minPayoutInput) {
        val threshold = minPayoutInput.toDoubleOrNull() ?: 5000.0
        creatorRows.count {
            it.isMonetized &&
                it.pendingDuesBdt >= threshold &&
                it.accountVerificationStatus == PaymentAccountVerificationStatus.APPROVED
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("owner_monthly_payouts_tab"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Schedule & Admin Contact Config Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("মাসিক পেমেন্ট সময়সূচি ও অ্যাডমিন যোগাযোগ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MonthlyPayoutDay.entries) { day ->
                            FilterChip(
                                selected = selectedDay == day,
                                onClick = { selectedDay = day },
                                label = { Text(day.labelBn) },
                                modifier = Modifier.testTag("owner_schedule_day_${day.name.lowercase()}")
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minPayoutInput,
                            onValueChange = { minPayoutInput = it.filter { c -> c.isDigit() } },
                            label = { Text("ন্যূনতম পেমেন্ট (BDT)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_min_payout_input")
                        )
                        OutlinedTextField(
                            value = supportPhoneInput,
                            onValueChange = { supportPhoneInput = it },
                            label = { Text("অ্যাডমিন যোগাযোগ নম্বর") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1.2f).testTag("owner_payment_support_phone_input")
                        )
                    }
                    OutlinedTextField(
                        value = helpNoteInput,
                        onValueChange = { helpNoteInput = it },
                        label = { Text("ক্রিয়েটর পেমেন্ট সহায়তা নোট") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            vm.ownerUpdatePaymentSystemConfig(
                                scheduleDay = selectedDay,
                                minPayoutBdt = minPayoutInput.toDoubleOrNull() ?: 5000.0,
                                supportPhone = supportPhoneInput,
                                helpNoteBn = helpNoteInput
                            )
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("owner_save_payment_config_btn")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("পেমেন্ট সময়সূচি ও কন্টাক্ট সেভ করুন")
                    }
                }
            }
        }

        // Prepare Monthly Payout Batch Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = TuboxEmerald.copy(alpha = 0.08f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("মাসিক পেমেন্ট ব্যাচ প্রস্তুত (Monthly Payout Batch)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TuboxEmerald)
                    Text(
                        "নির্বাচিত মাসের জন্য মনিটাইজড, ন্যূনতম সীমা অতিক্রমকারী এবং অনুমোদিত ও চালু অ্যাকাউন্টধারী চ্যানেলগুলোর পেমেন্ট প্রস্তুত করুন। একই মাসে ডুপ্লিকেট পেমেন্ট স্বয়ংক্রিয়ভাবে ব্লক থাকবে।",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = billingMonthInput,
                            onValueChange = { billingMonthInput = it },
                            label = { Text("বিলিং মাস (YYYY-MM)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_billing_month_input")
                        )
                        Button(
                            onClick = { vm.ownerPrepareMonthlyPayouts(billingMonthInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald),
                            modifier = Modifier.defaultMinSize(minHeight = 52.dp).testTag("owner_prepare_monthly_payouts_btn")
                        ) {
                            Text("ব্যাচ প্রস্তুত ($eligibleEstimateCount)")
                        }
                    }
                }
            }
        }

        // Payout Status Filter + Report Summary
        item {
            val totalPaidSelected = filteredPayouts.filter { it.status == CreatorPayoutStatus.PAID }.sumOf { it.amountBdt }
            val totalPendingSelected = filteredPayouts.filter { it.status != CreatorPayoutStatus.PAID && it.status != CreatorPayoutStatus.REJECTED }.sumOf { it.amountBdt }
            Text("মাসিক পেমেন্ট রিপোর্ট ও লেনদেন (${filteredPayouts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Paid মোট: ৳${"%.2f".format(totalPaidSelected)} • চলমান/বকেয়া: ৳${"%.2f".format(totalPendingSelected)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("সব (${payouts.size})") }
                    )
                }
                items(CreatorPayoutStatus.entries) { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st.labelEn) }
                    )
                }
            }
        }

        if (filteredPayouts.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Text("এই ফিল্টারে কোনো মাসিক পেমেন্ট লেনদেন নেই।", modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            items(filteredPayouts, key = { it.id }) { payout ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("owner_payout_card_${payout.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${payout.channelName} • ${payout.billingMonthKey}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("মালিক: ${payout.ownerName} • ৳${"%.2f".format(payout.amountBdt)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                            PayoutStatusPill(status = payout.status)
                        }
                        Text("${payout.methodDisplayName} (${payout.accountNumberOrMasked})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (payout.transactionId.isNotBlank()) {
                            Text("TxID: ${payout.transactionId}", style = MaterialTheme.typography.labelMedium, color = TuboxEmerald)
                        }
                        if (payout.adminNote.isNotBlank()) {
                            Text("নোট: ${payout.adminNote}", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                        }

                        if (payout.status != CreatorPayoutStatus.PAID && payout.status != CreatorPayoutStatus.REJECTED) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (payout.status == CreatorPayoutStatus.PENDING) {
                                    item {
                                        FilledTonalButton(
                                            onClick = { vm.ownerUpdatePayoutStatus(payout.id, CreatorPayoutStatus.UNDER_REVIEW, adminNote = "Owner যাচাই শুরু করেছেন") },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) { Text("Under Review") }
                                    }
                                }
                                if (payout.status == CreatorPayoutStatus.PENDING || payout.status == CreatorPayoutStatus.UNDER_REVIEW || payout.status == CreatorPayoutStatus.FAILED) {
                                    item {
                                        FilledTonalButton(
                                            onClick = { vm.ownerUpdatePayoutStatus(payout.id, CreatorPayoutStatus.APPROVED, adminNote = "Owner কর্তৃক অনুমোদিত") },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_approve_payout_${payout.id}")
                                        ) { Text("Approve") }
                                    }
                                }
                                item {
                                    Button(
                                        onClick = { markPaidTarget = payout },
                                        colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald),
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_mark_paid_btn_${payout.id}")
                                    ) { Text("Mark Paid") }
                                }
                                item {
                                    OutlinedButton(
                                        onClick = { failOrRejectTarget = payout to CreatorPayoutStatus.FAILED },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) { Text("Failed") }
                                }
                                item {
                                    OutlinedButton(
                                        onClick = { failOrRejectTarget = payout to CreatorPayoutStatus.REJECTED },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_reject_payout_${payout.id}")
                                    ) { Text("Reject") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Mark Paid Modal (Mandatory Transaction ID + Receipt/Proof)
    markPaidTarget?.let { payout ->
        var txId by remember { mutableStateOf("") }
        var receiptNote by remember { mutableStateOf("") }
        var receiptUri by remember { mutableStateOf("") }
        val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) receiptUri = uri.toString()
        }

        AlertDialog(
            onDismissRequest = { markPaidTarget = null },
            title = { Text("পেমেন্ট সম্পন্ন নিশ্চিত করুন (Mark Paid)", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${payout.channelName} (${payout.billingMonthKey}) • ৳${"%.2f".format(payout.amountBdt)}", fontWeight = FontWeight.Bold)
                    Text("মাধ্যম: ${payout.methodDisplayName} (${payout.accountNumberOrMasked})", style = MaterialTheme.typography.bodySmall)
                    if (payout.region == "INTL") {
                        Text(
                            "দ্রষ্টব্য: ম্যানুয়াল ট্রান্সফার করার পর প্রকৃত Transaction ID ও রসিদ আপলোড করুন।",
                            style = MaterialTheme.typography.labelSmall,
                            color = TuboxAmber
                        )
                    }
                    OutlinedTextField(
                        value = txId,
                        onValueChange = { txId = it },
                        label = { Text("Transaction ID / UTR / Bank Ref *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("owner_mark_paid_tx_input")
                    )
                    OutlinedTextField(
                        value = receiptNote,
                        onValueChange = { receiptNote = it },
                        label = { Text("রসিদ / পেমেন্ট প্রমাণ নোট *") },
                        modifier = Modifier.fillMaxWidth().testTag("owner_mark_paid_receipt_note_input")
                    )
                    OutlinedButton(
                        onClick = {
                            receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (receiptUri.isBlank()) "রসিদের ছবি সংযুক্ত করুন (ঐচ্ছিক)" else "রসিদ ছবি সংযুক্ত ✓")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerUpdatePayoutStatus(
                            payoutId = payout.id,
                            newStatus = CreatorPayoutStatus.PAID,
                            transactionId = txId,
                            receiptImageUri = receiptUri,
                            receiptNote = receiptNote,
                            adminNote = "Owner কর্তৃক পরিশোধিত"
                        ) { markPaidTarget = null }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_confirm_paid_btn")
                ) { Text("Paid নিশ্চিত করুন") }
            },
            dismissButton = { TextButton(onClick = { markPaidTarget = null }) { Text("বাতিল") } }
        )
    }

    // Mark Failed / Rejected Dialog
    failOrRejectTarget?.let { (payout, targetStatus) ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { failOrRejectTarget = null },
            title = { Text(if (targetStatus == CreatorPayoutStatus.REJECTED) "পেমেন্ট বাতিল (Reject & Refund)" else "পেমেন্ট ব্যর্থ (Mark Failed)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (targetStatus == CreatorPayoutStatus.REJECTED) {
                            "বাতিল করলে ৳${"%.2f".format(payout.amountBdt)} পুনরায় চ্যানেলের ব্যালেন্সে ফেরত যাবে।"
                        } else {
                            "ব্যর্থতার কারণ উল্লেখ করুন (যেমন: ব্যাংক নেটওয়ার্ক ত্রুটি)।"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("কারণ / মন্তব্য") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerUpdatePayoutStatus(
                            payoutId = payout.id,
                            newStatus = targetStatus,
                            adminNote = reason.ifBlank { targetStatus.bilingualLabel }
                        ) { failOrRejectTarget = null }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) { Text("নিশ্চিত করুন") }
            },
            dismissButton = { TextButton(onClick = { failOrRejectTarget = null }) { Text("বাতিল") } }
        )
    }
}

@Composable
fun OwnerReviewsComplaintsAndLogsTab(
    vm: TuboxViewModel,
    accounts: List<PaymentAccountEntity>,
    complaints: List<PaymentComplaintEntity>,
    auditLogs: List<PaymentAuditLogEntity>
) {
    val pendingChanges = remember(accounts) { accounts.filter { it.hasPendingChange } }
    var replyingComplaint by remember { mutableStateOf<PaymentComplaintEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("owner_reviews_complaints_tab"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (pendingChanges.isNotEmpty()) {
            item {
                Text("অ্যাকাউন্ট পরিবর্তনের আবেদন (${pendingChanges.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TuboxAmber)
            }
            items(pendingChanges, key = { "chg_${it.id}" }) { acc ->
                Card(colors = CardDefaults.cardColors(containerColor = TuboxAmber.copy(alpha = 0.08f))) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${acc.channelName} • পরিবর্তন অনুরোধ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("বর্তমান: ${acc.providerDisplayName} (${acc.accountNumberOrIban})", style = MaterialTheme.typography.bodySmall)
                        Text("নতুন প্রস্তাবিত: ${acc.pendingProviderDisplayName} (${acc.pendingAccountNumberOrIban}) • নাম: ${acc.pendingAccountTitle}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        if (acc.pendingChangeNote.isNotBlank()) {
                            Text("কারণ: ${acc.pendingChangeNote}", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { vm.ownerReviewAccountChangeRequest(acc.id, approved = true, note = "Owner কর্তৃক পরিবর্তন অনুমোদিত") },
                                colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_approve_change_${acc.id}")
                            ) { Text("অনুমোদন দিন") }
                            OutlinedButton(
                                onClick = { vm.ownerReviewAccountChangeRequest(acc.id, approved = false, note = "পরিবর্তনের তথ্য সঠিক নয়") },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) { Text("বাতিল") }
                        }
                    }
                }
            }
        }

        item {
            Text("পেমেন্ট অ্যাকাউন্ট যাচাই (${accounts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(accounts, key = { "acc_${it.id}" }) { acc ->
            val dateStr = remember(acc.createdAt) { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(acc.createdAt)) }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${acc.channelName.ifBlank { acc.channelId }} • ${acc.providerDisplayName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        VerificationStatusPill(status = acc.verificationStatus)
                    }
                    Text("মালিক: ${acc.accountTitle} • নম্বর/IBAN: ${acc.accountNumberOrIban} • $dateStr", style = MaterialTheme.typography.bodySmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilledTonalButton(
                                onClick = { vm.adminReviewPaymentAccount(acc.id, PaymentAccountVerificationStatus.UNDER_REVIEW, "Owner যাচাই করছেন") },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) { Text("Under Review") }
                        }
                        item {
                            Button(
                                onClick = { vm.adminReviewPaymentAccount(acc.id, PaymentAccountVerificationStatus.APPROVED, "Owner কর্তৃক অনুমোদিত") },
                                colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_pay_acc_approve_${acc.id}")
                            ) { Text("Approve") }
                        }
                        item {
                            OutlinedButton(
                                onClick = { vm.adminReviewPaymentAccount(acc.id, PaymentAccountVerificationStatus.REJECTED, "তথ্য সঠিক না থাকায় বাতিল") },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) { Text("Reject") }
                        }
                    }
                }
            }
        }

        item {
            Text("ক্রিয়েটর পেমেন্ট অভিযোগ (${complaints.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(complaints, key = { "cmp_${it.id}" }) { cmp ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${cmp.channelName} • ${cmp.subject}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        ComplaintStatusPill(status = cmp.status)
                    }
                    Text(cmp.details, style = MaterialTheme.typography.bodySmall)
                    if (cmp.proofImageUri.isNotBlank()) {
                        Text("সংযুক্ত প্রমাণ: ${cmp.proofImageUri}", style = MaterialTheme.typography.labelSmall, color = TuboxLiveCyan)
                    }
                    if (cmp.ownerReply.isNotBlank()) {
                        Text("আপনার উত্তর: ${cmp.ownerReply}", style = MaterialTheme.typography.labelSmall, color = TuboxEmerald)
                    }
                    FilledTonalButton(
                        onClick = { replyingComplaint = cmp },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_reply_complaint_btn_${cmp.id}")
                    ) {
                        Text("উত্তর ও স্ট্যাটাস আপডেট")
                    }
                }
            }
        }

        item {
            Text("পেমেন্ট ও নিরাপত্তা অডিট লগ (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(auditLogs.take(25), key = { "log_${it.id}" }) { log ->
            PaymentAuditLogCard(log = log)
        }
    }

    replyingComplaint?.let { cmp ->
        var chosenStatus by remember { mutableStateOf(cmp.status) }
        var replyText by remember { mutableStateOf(cmp.ownerReply) }
        AlertDialog(
            onDismissRequest = { replyingComplaint = null },
            title = { Text("অভিযোগ পর্যালোচনা — ${cmp.channelName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(cmp.subject, fontWeight = FontWeight.SemiBold)
                    Text(cmp.details, style = MaterialTheme.typography.bodySmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PaymentComplaintStatus.entries) { st ->
                            FilterChip(
                                selected = chosenStatus == st,
                                onClick = { chosenStatus = st },
                                label = { Text(st.labelEn) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        label = { Text("Owner উত্তর / সমাধান নোট") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("owner_complaint_reply_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerUpdateComplaintStatus(cmp.id, chosenStatus, replyText) {
                            replyingComplaint = null
                        }
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_save_complaint_btn")
                ) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { replyingComplaint = null }) { Text("বাতিল") } }
        )
    }
}
