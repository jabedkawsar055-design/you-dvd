package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.model.*
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import com.example.util.AccountIdentityValidator

@Composable
fun CreatorPaymentAccountTab(
    vm: TuboxViewModel,
    user: UserEntity,
    channel: ChannelEntity,
    platformConfig: PlatformConfigEntity,
    paymentSystemConfig: PaymentSystemConfigEntity,
    accounts: List<PaymentAccountEntity>
) {
    var selectedCountry by remember { mutableStateOf(CreatorCountryOption.BANGLADESH) }
    var countryDropdownExpanded by remember { mutableStateOf(false) }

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

    val visibleMfsProviders = remember(enabledMfsSet) {
        BangladeshPaymentCatalog.mfsProviders.filter { it.id in enabledMfsSet }
    }
    val visibleBanks = remember(enabledBanksSet) {
        BangladeshPaymentCatalog.scheduledBanks.filter { it.id in enabledBanksSet }
    }
    val visibleIntlMethods = remember(platformConfig.internationalPaymentsEnabled, enabledIntlSet, selectedCountry) {
        if (!platformConfig.internationalPaymentsEnabled) emptyList()
        else InternationalPaymentGateway.entries.filter {
            it.id in enabledIntlSet && it.isAvailableInCountry(selectedCountry.code)
        }
    }

    var selectedBankCategory by remember { mutableStateOf<BankCategory?>(null) }
    var bankSearchQuery by remember { mutableStateOf("") }
    var activeMfsForm by remember { mutableStateOf<BangladeshMfsProvider?>(null) }
    var activeBankForm by remember { mutableStateOf<BangladeshBankInfo?>(null) }
    var activeIntlForm by remember { mutableStateOf<InternationalPaymentGateway?>(null) }
    var changeRequestTarget by remember { mutableStateOf<PaymentAccountEntity?>(null) }

    val filteredBanks = remember(visibleBanks, selectedBankCategory, bankSearchQuery) {
        visibleBanks.filter { bank ->
            val catOk = selectedBankCategory == null || bank.category == selectedBankCategory
            val q = bankSearchQuery.trim()
            val qOk = q.isBlank() ||
                bank.nameBn.contains(q, ignoreCase = true) ||
                bank.nameEn.contains(q, ignoreCase = true) ||
                bank.shortCode.contains(q, ignoreCase = true)
            catOk && qOk
        }.sortedByDescending { it.isPrimaryTwelve }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("creator_payment_account_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SecurityPolicyNoticeCard()
        }

        // Country Selector Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "দেশ / অঞ্চল নির্বাচন (Country & Region)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "শুধুমাত্র আপনার নির্বাচিত দেশ এবং অ্যাপ মালিকের চালু রাখা পেমেন্ট মাধ্যমগুলোই নিচে দেখাবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box {
                        OutlinedButton(
                            onClick = { countryDropdownExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("creator_country_selector_btn")
                        ) {
                            Icon(Icons.Filled.Public, contentDescription = "দেশ নির্বাচন", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(selectedCountry.displayLabel, modifier = Modifier.weight(1f))
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = countryDropdownExpanded,
                            onDismissRequest = { countryDropdownExpanded = false }
                        ) {
                            CreatorCountryOption.entries.forEach { country ->
                                DropdownMenuItem(
                                    text = { Text(country.displayLabel) },
                                    onClick = {
                                        selectedCountry = country
                                        countryDropdownExpanded = false
                                    },
                                    modifier = Modifier.testTag("country_option_${country.code.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        }

        if (selectedCountry == CreatorCountryOption.BANGLADESH) {
            item {
                Text(
                    text = "১. মোবাইল ব্যাংকিং (Bangladesh MFS)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (visibleMfsProviders.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Text(
                            text = "বর্তমানে অ্যাপ মালিক কর্তৃক কোনো মোবাইল ব্যাংকিং মাধ্যম চালু নেই।",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(visibleMfsProviders, key = { it.id }) { provider ->
                    Card(
                        onClick = { activeMfsForm = provider },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, TuboxEmerald.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("channel_mfs_card_${provider.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MfsBrandLogoBadge(provider = provider)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(provider.fullDisplayLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("তথ্য জমা দিতে ট্যাপ করুন", style = MaterialTheme.typography.bodySmall, color = TuboxEmerald)
                            }
                            PaymentToggleStatusBox(enabled = true, interactive = false, testTagValue = "channel_mfs_status_${provider.id}")
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "২. বাংলাদেশ ব্যাংক পেমেন্ট (চালু ব্যাংকসমূহ)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = bankSearchQuery,
                    onValueChange = { bankSearchQuery = it },
                    label = { Text("ব্যাংকের নাম খুঁজুন...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "ব্যাংক খুঁজুন") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("channel_bank_search_input")
                )
                val visibleCategories = BankCategory.entries.filter { cat -> visibleBanks.any { it.category == cat } }
                if (visibleCategories.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedBankCategory == null,
                                onClick = { selectedBankCategory = null },
                                label = { Text("সব (${visibleBanks.size})") }
                            )
                        }
                        items(visibleCategories) { cat ->
                            FilterChip(
                                selected = selectedBankCategory == cat,
                                onClick = { selectedBankCategory = cat },
                                label = { Text(cat.titleBn) }
                            )
                        }
                    }
                }
            }

            if (filteredBanks.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Text(
                            text = if (visibleBanks.isEmpty()) "বর্তমানে কোনো বাংলাদেশি ব্যাংক চালু নেই।" else "অনুসন্ধানের সাথে কোনো চালু ব্যাংক মেলেনি।",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(filteredBanks, key = { "ch_${it.id}" }) { bank ->
                    Card(
                        onClick = { activeBankForm = bank },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, TuboxEmerald.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("channel_bank_card_${bank.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BankBrandLogoBadge(bank = bank)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = bank.nameBn,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (bank.isPrimaryTwelve) {
                                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                "প্রধান",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(bank.nameEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("ব্যাংক তথ্য জমা দিতে ট্যাপ করুন", style = MaterialTheme.typography.labelSmall, color = TuboxEmerald)
                            }
                            PaymentToggleStatusBox(enabled = true, interactive = false, testTagValue = "channel_bank_status_${bank.id}")
                        }
                    }
                }
            }
        } else {
            // International Payment Section
            item {
                Text(
                    text = "আন্তর্জাতিক পেমেন্ট মাধ্যম (${selectedCountry.nameEn})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (visibleIntlMethods.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Text(
                            text = if (!platformConfig.internationalPaymentsEnabled) {
                                "আন্তর্জাতিক পেমেন্ট সিস্টেম বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।"
                            } else {
                                "${selectedCountry.nameEn}-এর জন্য বর্তমানে কোনো চালু আন্তর্জাতিক মাধ্যম পাওয়া যায়নি।"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(visibleIntlMethods, key = { it.id }) { gateway ->
                    val isApiReady = gateway.id in configuredIntlApiSet && gateway.id in approvedIntlApiSet
                    Card(
                        onClick = { activeIntlForm = gateway },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, TuboxEmerald.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("channel_intl_card_${gateway.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IntlGatewayLogoBadge(gateway = gateway)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(gateway.fullDisplayLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(gateway.descriptionBn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = if (isApiReady) "API প্রস্তুত ও অনুমোদিত" else "ম্যানুয়াল Owner পেমেন্ট মোড (স্বয়ংক্রিয় API সংযুক্ত নয়)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isApiReady) TuboxEmerald else TuboxAmber
                                )
                            }
                            PaymentToggleStatusBox(enabled = true, interactive = false, testTagValue = "channel_intl_status_${gateway.id}")
                        }
                    }
                }
            }
        }

        // Submitted Accounts Section
        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "জমা দেওয়া পেমেন্ট অ্যাকাউন্টসমূহ (${accounts.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (accounts.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Text(
                        text = "এখনও কোনো পেমেন্ট অ্যাকাউন্ট যুক্ত করা হয়নি। উপরের চালু থাকা যেকোনো মাধ্যম থেকে তথ্য জমা দিন।",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(accounts, key = { it.id }) { acc ->
                val isProviderEnabled = vm.repository.creatorPaymentEngine.isAccountMethodCurrentlyEnabled(
                    acc,
                    platformConfig,
                    paymentSystemConfig
                )
                SubmittedCreatorAccountCard(
                    account = acc,
                    isProviderEnabled = isProviderEnabled,
                    onRequestChange = { changeRequestTarget = acc }
                )
            }
        }
    }

    activeMfsForm?.let { provider ->
        MfsAccountSubmissionDialog(
            provider = provider,
            defaultOwnerName = user.displayName,
            defaultChannelName = channel.name,
            defaultContactMobile = channel.phone,
            onDismiss = { activeMfsForm = null },
            onSubmit = { ownerName, chName, holderName, mfsNumber, mode, contactMobile ->
                vm.submitBangladeshMfsAccount(
                    channelOwnerName = ownerName,
                    channelName = chName,
                    providerId = provider.id,
                    accountHolderName = holderName,
                    mobileNumber = mfsNumber,
                    mfsMode = mode,
                    contactMobileNumber = contactMobile,
                    onSuccess = {
                        activeMfsForm = null
                        vm.refreshCreatorPaymentCenter(channel.id)
                    }
                )
            }
        )
    }

    activeBankForm?.let { bank ->
        BankAccountSubmissionDialog(
            bank = bank,
            defaultOwnerName = user.displayName,
            defaultChannelName = channel.name,
            defaultContactMobile = channel.phone,
            onDismiss = { activeBankForm = null },
            onSubmit = { ownerName, chName, holderName, accNo, branch, district, routing, accType, contactMobile ->
                vm.submitBangladeshBankAccount(
                    channelOwnerName = ownerName,
                    channelName = chName,
                    bankId = bank.id,
                    accountHolderName = holderName,
                    accountNumber = accNo,
                    branchName = branch,
                    districtName = district,
                    routingNumber = routing,
                    bankAccountType = accType,
                    contactMobileNumber = contactMobile,
                    onSuccess = {
                        activeBankForm = null
                        vm.refreshCreatorPaymentCenter(channel.id)
                    }
                )
            }
        )
    }

    activeIntlForm?.let { gateway ->
        InternationalAccountSubmissionDialog(
            gateway = gateway,
            country = selectedCountry,
            defaultOwnerName = user.displayName,
            defaultChannelName = channel.name,
            defaultContact = channel.phone.ifBlank { user.phoneNumber },
            defaultGatewayEmail = user.email.ifBlank { channel.email },
            onDismiss = { activeIntlForm = null },
            onSubmit = { ownerName, chName, holder, accOrEmail, detail, swift, contact ->
                vm.submitInternationalPaymentAccount(
                    channelOwnerName = ownerName,
                    channelName = chName,
                    countryCode = selectedCountry.code,
                    gatewayId = gateway.id,
                    accountHolderName = holder,
                    accountNumberOrEmailOrIban = accOrEmail,
                    bankOrProviderDetail = detail,
                    swiftBic = swift,
                    contactNumber = contact,
                    onSuccess = { activeIntlForm = null }
                )
            }
        )
    }

    changeRequestTarget?.let { acc ->
        AccountChangeRequestDialog(
            account = acc,
            enabledMfsProviders = visibleMfsProviders,
            enabledBanks = visibleBanks,
            enabledIntlMethods = if (platformConfig.internationalPaymentsEnabled) {
                InternationalPaymentGateway.entries.filter { it.id in enabledIntlSet }
            } else emptyList(),
            onDismiss = { changeRequestTarget = null },
            onSubmit = { newPid, newTitle, newAccNo, newMeta, note ->
                vm.submitPaymentAccountChangeRequest(
                    existingAccountId = acc.id,
                    newProviderId = newPid,
                    newAccountTitle = newTitle,
                    newAccountNumberOrIban = newAccNo,
                    newAccountMeta = newMeta,
                    changeNote = note,
                    onSuccess = { changeRequestTarget = null }
                )
            }
        )
    }
}

@Composable
private fun SubmittedCreatorAccountCard(
    account: PaymentAccountEntity,
    isProviderEnabled: Boolean,
    onRequestChange: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = account.providerDisplayName.ifBlank { account.methodType.displayName },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                VerificationStatusPill(status = account.verificationStatus)
            }
            Text("অ্যাকাউন্টের মালিক: ${account.accountTitle}", style = MaterialTheme.typography.bodyMedium)
            Text("নম্বর / অ্যাকাউন্ট: ${account.accountNumberOrIban}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (account.region == "INTL") {
                Text(
                    text = "দেশ: ${account.countryName}${if (account.swiftBic.isNotBlank()) " • SWIFT: ${account.swiftBic}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (account.isBankAccount) {
                Text(
                    text = "শাখা: ${account.branchName.ifBlank { account.bankOrBranchName }} • রাউটিং: ${account.routingNumber}",
                    style = MaterialTheme.typography.bodySmall
                )
            } else if (account.mfsAccountMode.isNotBlank()) {
                Text("ধরন: ${account.mfsAccountMode}", style = MaterialTheme.typography.bodySmall)
            }
            if (account.adminNote.isNotBlank()) {
                Text("Owner মন্তব্য: ${account.adminNote}", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
            }
            if (account.hasPendingChange) {
                Surface(color = TuboxAmber.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "পরিবর্তন আবেদন অপেক্ষমাণ: ${account.pendingProviderDisplayName} • ${account.pendingAccountNumberOrIban}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TuboxAmber,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            if (!isProviderEnabled) {
                Surface(color = TuboxCrimson.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "সতর্কতা: এই পেমেন্ট মাধ্যমটি বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।",
                        style = MaterialTheme.typography.labelSmall,
                        color = TuboxCrimson,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            if (account.verificationStatus == PaymentAccountVerificationStatus.APPROVED && !account.hasPendingChange) {
                OutlinedButton(
                    onClick = onRequestChange,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("request_account_change_btn_${account.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "অ্যাকাউন্ট পরিবর্তন আবেদন", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("অ্যাকাউন্ট পরিবর্তনের আবেদন করুন")
                }
            }
        }
    }
}

@Composable
private fun InternationalAccountSubmissionDialog(
    gateway: InternationalPaymentGateway,
    country: CreatorCountryOption,
    defaultOwnerName: String,
    defaultChannelName: String,
    defaultContact: String,
    defaultGatewayEmail: String = "",
    onDismiss: () -> Unit,
    onSubmit: (
        ownerName: String,
        channelName: String,
        holderName: String,
        accountNumberOrEmailOrIban: String,
        bankOrProviderDetail: String,
        swiftBic: String,
        contact: String
    ) -> Unit
) {
    var ownerName by remember { mutableStateOf(defaultOwnerName) }
    var channelName by remember { mutableStateOf(defaultChannelName) }
    var holderName by remember { mutableStateOf(defaultOwnerName) }
    var accountOrEmailOrIban by remember {
        mutableStateOf(
            if (gateway != InternationalPaymentGateway.INTL_SWIFT &&
                AccountIdentityValidator.validateEmail(defaultGatewayEmail, allowInternalTestDomains = false).isValid
            ) {
                defaultGatewayEmail
            } else ""
        )
    }
    var bankOrProviderDetail by remember { mutableStateOf("") }
    var swiftBic by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf(defaultContact) }
    val gatewayEmailCheck = remember(accountOrEmailOrIban, gateway) {
        if (gateway != InternationalPaymentGateway.INTL_SWIFT && accountOrEmailOrIban.contains("@")) {
            AccountIdentityValidator.validateEmail(accountOrEmailOrIban, allowInternalTestDomains = false)
        } else null
    }
    val hasGatewayEmailError = gatewayEmailCheck != null && !gatewayEmailCheck.isValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IntlGatewayLogoBadge(gateway = gateway, size = 36.dp)
                Text("${gateway.nameEn} (${country.nameEn})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("চ্যানেল মালিকের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = channelName, onValueChange = { channelName = it }, label = { Text("চ্যানেলের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = holderName, onValueChange = { holderName = it }, label = { Text("অ্যাকাউন্ট হোল্ডারের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = accountOrEmailOrIban,
                    onValueChange = { accountOrEmailOrIban = it },
                    label = {
                        Text(if (gateway == InternationalPaymentGateway.INTL_SWIFT) "IBAN / ব্যাংক অ্যাকাউন্ট নম্বর *" else "${gateway.nameEn} ইমেইল বা আইডি *")
                    },
                    isError = hasGatewayEmailError,
                    supportingText = if (hasGatewayEmailError) {
                        { Text(gatewayEmailCheck?.errorMessageBn.orEmpty()) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("intl_account_input")
                )
                if (gateway == InternationalPaymentGateway.INTL_SWIFT) {
                    OutlinedTextField(
                        value = swiftBic,
                        onValueChange = { swiftBic = it },
                        label = { Text("SWIFT / BIC কোড *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("intl_swift_input")
                    )
                }
                OutlinedTextField(
                    value = bankOrProviderDetail,
                    onValueChange = { bankOrProviderDetail = it },
                    label = { Text("ব্যাংক / ব্রাঞ্চ বা গেটওয়ে নোট") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it },
                    label = { Text("যোগাযোগ নম্বর") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("নিরাপত্তা: কোনো পাসওয়ার্ড, PIN বা OTP দেবেন না।", style = MaterialTheme.typography.labelSmall, color = TuboxEmerald)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(ownerName, channelName, holderName, accountOrEmailOrIban, bankOrProviderDetail, swiftBic, contact) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("intl_submit_btn")
            ) { Text("জমা দিন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
private fun AccountChangeRequestDialog(
    account: PaymentAccountEntity,
    enabledMfsProviders: List<BangladeshMfsProvider>,
    enabledBanks: List<BangladeshBankInfo>,
    enabledIntlMethods: List<InternationalPaymentGateway>,
    onDismiss: () -> Unit,
    onSubmit: (newProviderId: String, newTitle: String, newAccNo: String, newMeta: String, note: String) -> Unit
) {
    val options = remember(enabledMfsProviders, enabledBanks, enabledIntlMethods) {
        buildList {
            enabledMfsProviders.forEach { add(it.id to it.fullDisplayLabel) }
            enabledBanks.take(15).forEach { add(it.id to it.fullDisplayLabel) }
            enabledIntlMethods.forEach { add(it.id to it.fullDisplayLabel) }
        }
    }
    var selectedOption by remember(options) { mutableStateOf(options.firstOrNull { it.first == account.providerId } ?: options.firstOrNull()) }
    var newTitle by remember { mutableStateOf(account.accountTitle) }
    var newAccNo by remember { mutableStateOf("") }
    var newMeta by remember { mutableStateOf("") }
    var changeNote by remember { mutableStateOf("") }
    var dropdownOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("অ্যাকাউন্ট পরিবর্তনের আবেদন", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Owner অনুমোদনের আগ পর্যন্ত আপনার বর্তমান অনুমোদিত অ্যাকাউন্ট (${account.accountNumberOrIban}) অপরিবর্তিত থাকবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TuboxAmber
                )
                Box {
                    OutlinedButton(onClick = { dropdownOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedOption?.second ?: "মাধ্যম নির্বাচন করুন", modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                        options.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.second) },
                                onClick = { selectedOption = opt; dropdownOpen = false }
                            )
                        }
                    }
                }
                OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("নতুন অ্যাকাউন্ট হোল্ডারের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = newAccNo, onValueChange = { newAccNo = it }, label = { Text("নতুন অ্যাকাউন্ট নম্বর / IBAN / ইমেইল *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("change_account_number_input"))
                OutlinedTextField(value = newMeta, onValueChange = { newMeta = it }, label = { Text("শাখা / রাউটিং বা অতিরিক্ত তথ্য") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = changeNote, onValueChange = { changeNote = it }, label = { Text("পরিবর্তনের কারণ") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selectedOption?.let { opt ->
                        onSubmit(opt.first, newTitle, newAccNo, newMeta, changeNote)
                    }
                },
                enabled = selectedOption != null,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("submit_account_change_btn")
            ) { Text("অনুমোদনের জন্য পাঠান") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
private fun MfsAccountSubmissionDialog(
    provider: BangladeshMfsProvider,
    defaultOwnerName: String,
    defaultChannelName: String,
    defaultContactMobile: String,
    onDismiss: () -> Unit,
    onSubmit: (
        channelOwnerName: String,
        channelName: String,
        accountHolderName: String,
        mobileNumber: String,
        mfsMode: MfsAccountMode,
        contactMobileNumber: String
    ) -> Unit
) {
    var ownerName by remember { mutableStateOf(defaultOwnerName) }
    var channelName by remember { mutableStateOf(defaultChannelName) }
    var accountHolderName by remember { mutableStateOf(defaultOwnerName) }
    var mobileNumber by remember { mutableStateOf("") }
    var mfsMode by remember { mutableStateOf(MfsAccountMode.PERSONAL) }
    var contactMobile by remember { mutableStateOf(defaultContactMobile) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MfsBrandLogoBadge(provider = provider, size = 36.dp)
                Text("${provider.nameBn} অ্যাকাউন্ট ফর্ম", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("১. চ্যানেল মালিকের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("mfs_field_owner_name"))
                OutlinedTextField(value = channelName, onValueChange = { channelName = it }, label = { Text("২. চ্যানেলের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("mfs_field_channel_name"))
                OutlinedTextField(value = provider.fullDisplayLabel, onValueChange = {}, readOnly = true, label = { Text("৩. নির্বাচিত মাধ্যম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = accountHolderName, onValueChange = { accountHolderName = it }, label = { Text("৪. অ্যাকাউন্টের মালিকের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("mfs_field_holder_name"))
                OutlinedTextField(
                    value = mobileNumber,
                    onValueChange = { mobileNumber = it },
                    label = { Text("৫. মোবাইল ব্যাংকিং নম্বর *") },
                    placeholder = { Text("01XXXXXXXXX") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mfs_field_mobile_number")
                )
                Text("৬. অ্যাকাউন্টের ধরন *", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MfsAccountMode.entries.forEach { mode ->
                        FilterChip(
                            selected = mfsMode == mode,
                            onClick = { mfsMode = mode },
                            label = { Text(mode.labelBn) },
                            modifier = Modifier.testTag("mfs_mode_${mode.name.lowercase()}")
                        )
                    }
                }
                OutlinedTextField(
                    value = contactMobile,
                    onValueChange = { contactMobile = it },
                    label = { Text("৭. যোগাযোগের মোবাইল নম্বর *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mfs_field_contact_mobile")
                )
                Text("নিরাপত্তা: কোনো PIN, OTP বা পাসওয়ার্ড দেবেন না।", style = MaterialTheme.typography.labelSmall, color = TuboxEmerald)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(ownerName, channelName, accountHolderName, mobileNumber, mfsMode, contactMobile) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("mfs_submit_btn")
            ) { Text("জমা দিন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
private fun BankAccountSubmissionDialog(
    bank: BangladeshBankInfo,
    defaultOwnerName: String,
    defaultChannelName: String,
    defaultContactMobile: String,
    onDismiss: () -> Unit,
    onSubmit: (
        channelOwnerName: String,
        channelName: String,
        accountHolderName: String,
        accountNumber: String,
        branchName: String,
        districtName: String,
        routingNumber: String,
        bankAccountType: BankAccountCategoryType,
        contactMobileNumber: String
    ) -> Unit
) {
    var ownerName by remember { mutableStateOf(defaultOwnerName) }
    var channelName by remember { mutableStateOf(defaultChannelName) }
    var accountHolderName by remember { mutableStateOf(defaultOwnerName) }
    var accountNumber by remember { mutableStateOf("") }
    var branchName by remember { mutableStateOf("") }
    var districtName by remember { mutableStateOf("") }
    var routingNumber by remember { mutableStateOf("") }
    var accountType by remember { mutableStateOf(BankAccountCategoryType.SAVINGS) }
    var contactMobile by remember { mutableStateOf(defaultContactMobile) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BankBrandLogoBadge(bank = bank, size = 36.dp)
                Text("ব্যাংক অ্যাকাউন্ট ফর্ম", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("১. চ্যানেল মালিকের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bank_field_owner_name"))
                OutlinedTextField(value = channelName, onValueChange = { channelName = it }, label = { Text("২. চ্যানেলের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bank_field_channel_name"))
                OutlinedTextField(value = bank.fullDisplayLabel, onValueChange = {}, readOnly = true, label = { Text("৩. নির্বাচিত ব্যাংক") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = accountHolderName, onValueChange = { accountHolderName = it }, label = { Text("৪. অ্যাকাউন্ট হোল্ডারের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bank_field_holder_name"))
                OutlinedTextField(value = accountNumber, onValueChange = { accountNumber = it }, label = { Text("৫. ব্যাংক অ্যাকাউন্ট নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bank_field_account_number"))
                OutlinedTextField(value = branchName, onValueChange = { branchName = it }, label = { Text("৬. শাখার নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bank_field_branch_name"))
                OutlinedTextField(value = districtName, onValueChange = { districtName = it }, label = { Text("৭. জেলার নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bank_field_district_name"))
                OutlinedTextField(value = routingNumber, onValueChange = { routingNumber = it.filter { c -> c.isDigit() } }, label = { Text("৮. রাউটিং নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bank_field_routing_number"))
                Text("৯. অ্যাকাউন্টের ধরন *", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BankAccountCategoryType.entries.forEach { cat ->
                        FilterChip(
                            selected = accountType == cat,
                            onClick = { accountType = cat },
                            label = { Text(cat.labelBn) },
                            modifier = Modifier.testTag("bank_type_${cat.name.lowercase()}")
                        )
                    }
                }
                OutlinedTextField(value = contactMobile, onValueChange = { contactMobile = it }, label = { Text("১০. যোগাযোগের মোবাইল নম্বর *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("bank_field_contact_mobile"))
                Text("নিরাপত্তা: কোনো PIN, OTP বা পাসওয়ার্ড দেবেন না।", style = MaterialTheme.typography.labelSmall, color = TuboxEmerald)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(ownerName, channelName, accountHolderName, accountNumber, branchName, districtName, routingNumber, accountType, contactMobile) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("bank_submit_btn")
            ) { Text("ব্যাংক তথ্য জমা দিন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
