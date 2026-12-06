package com.example.data.repository

import com.example.cloud.FirestoreCloudBridge
import com.example.data.local.*
import com.example.model.*
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

data class MonthlyBatchPrepareResult(
    val billingMonthKey: String,
    val createdPayouts: List<CreatorPayoutTransactionEntity>,
    val skippedDuplicateCount: Int,
    val skippedIneligibleCount: Int
)

class CreatorPaymentEngine(
    private val dao: TuboxDao,
    private val notifier: TuboxNotificationHelper? = null,
    private val firebaseBridge: FirestoreCloudBridge? = null
) {
    val calculator = CreatorIncomeCalculator(dao)

    private val sensitiveCredentialPattern = Regex(
        """\b(bank\s*pin|atm\s*pin|m[\s-]?pin|t[\s-]?pin|banking\s*password|internet\s*banking\s*password|otp\s*code|one[\s-]?time[\s-]?password)\b""",
        RegexOption.IGNORE_CASE
    )

    private fun rejectSensitiveInputs(vararg fields: String) {
        if (fields.any { sensitiveCredentialPattern.containsMatchIn(it) }) {
            throw SecurityException("নিরাপত্তা নীতি: কোনো ব্যাংক PIN, ব্যাংকিং পাসওয়ার্ড বা OTP কখনোই সংগ্রহ বা সংরক্ষণ করা যাবে না।")
        }
    }

    suspend fun requireStrictAppOwner(actingUserId: String?): UserEntity {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: throw SecurityException("অস্বীকৃত অ্যাক্সেস: App Owner অনুমোদন প্রয়োজন।")
        if (!actor.isAppOwner || actor.isAdmin) {
            throw SecurityException("অনুমতি নেই: শুধুমাত্র App Owner পেমেন্ট সিস্টেম, মেথড ও পেমেন্ট স্ট্যাটাস পরিবর্তন করতে পারবেন।")
        }
        return actor
    }

    private suspend fun auditLog(
        channelId: String = "",
        actorUserId: String,
        actorRole: String,
        actionType: String,
        details: String
    ) {
        val log = PaymentAuditLogEntity(
            id = "pal_${UUID.randomUUID().toString().take(8)}",
            channelId = channelId,
            actorUserId = actorUserId,
            actorRole = actorRole,
            actionType = actionType,
            details = details
        )
        dao.insertPaymentAuditLog(log)
        firebaseBridge?.syncPaymentAuditLog(log)
    }

    private suspend fun notifyUser(
        recipientUserId: String,
        category: String,
        title: String,
        body: String
    ) {
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = recipientUserId,
                targetAudience = "PRIVATE",
                category = category,
                title = title,
                body = body
            )
        )
        notifier?.showLocalPush(title, body)
    }

    suspend fun getOrInitPaymentSystemConfig(): PaymentSystemConfigEntity {
        return dao.getPaymentSystemConfigSync() ?: PaymentSystemConfigEntity(id = 1).also {
            dao.upsertPaymentSystemConfig(it)
        }
    }

    fun isAccountMethodCurrentlyEnabled(
        account: PaymentAccountEntity,
        platformConfig: PlatformConfigEntity,
        paymentSystemConfig: PaymentSystemConfigEntity
    ): Boolean {
        val pid = account.providerId
        return when {
            pid.startsWith("mfs_") ->
                BangladeshPaymentCatalog.isMfsEnabled(pid, platformConfig.enabledMfsCsv)
            pid.startsWith("bank_") ->
                BangladeshPaymentCatalog.isBankEnabled(pid, platformConfig.enabledBanksCsv)
            pid.startsWith("intl_") ->
                platformConfig.internationalPaymentsEnabled &&
                    pid in BangladeshPaymentCatalog.parseEnabledSet(paymentSystemConfig.enabledIntlMethodsCsv)
            account.methodType == PaymentMethodType.BKASH ->
                BangladeshPaymentCatalog.isMfsEnabled("mfs_bkash", platformConfig.enabledMfsCsv)
            account.methodType == PaymentMethodType.ROCKET ->
                BangladeshPaymentCatalog.isMfsEnabled("mfs_rocket", platformConfig.enabledMfsCsv)
            account.methodType == PaymentMethodType.NAGAD ->
                BangladeshPaymentCatalog.isMfsEnabled("mfs_nagad", platformConfig.enabledMfsCsv)
            account.methodType == PaymentMethodType.UPAY ->
                BangladeshPaymentCatalog.isMfsEnabled("mfs_upay", platformConfig.enabledMfsCsv)
            else -> false
        }
    }

    // ==================== Method, Schedule & International API Controls (Owner-Only) ====================

    suspend fun ownerToggleIntlMethod(
        actingUserId: String?,
        gatewayId: String,
        enabled: Boolean
    ): Result<PaymentSystemConfigEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val gateway = InternationalPaymentGateway.findById(gatewayId)
            ?: throw IllegalArgumentException("অজানা আন্তর্জাতিক পেমেন্ট মাধ্যম।")
        val sysCfg = getOrInitPaymentSystemConfig()
        val platCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()

        val set = BangladeshPaymentCatalog.parseEnabledSet(sysCfg.enabledIntlMethodsCsv).toMutableSet()
        if (enabled) set.add(gateway.id) else set.remove(gateway.id)
        val orderedCsv = InternationalPaymentGateway.entries
            .filter { it.id in set }
            .joinToString(",") { it.id }

        val updatedSys = sysCfg.copy(
            enabledIntlMethodsCsv = orderedCsv,
            updatedByOwnerId = owner.id,
            updatedAt = System.currentTimeMillis()
        )
        val updatedPlat = platCfg.copy(internationalPaymentsEnabled = set.isNotEmpty())
        dao.upsertPaymentSystemConfig(updatedSys)
        dao.upsertPlatformConfig(updatedPlat)
        firebaseBridge?.syncPaymentSystemConfig(updatedSys)

        auditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            actionType = if (enabled) "OWNER_ENABLE_INTL" else "OWNER_DISABLE_INTL",
            details = "${gateway.fullDisplayLabel} ${if (enabled) "চালু করা হয়েছে" else "বন্ধ করা হয়েছে"}"
        )
        updatedSys
    }

    suspend fun ownerConfigureIntlGateway(
        actingUserId: String?,
        gatewayId: String,
        apiConfigured: Boolean,
        ownerApproved: Boolean,
        summaryNote: String = ""
    ): Result<PaymentSystemConfigEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val gateway = InternationalPaymentGateway.findById(gatewayId)
            ?: throw IllegalArgumentException("অজানা আন্তর্জাতিক পেমেন্ট গেটওয়ে।")
        rejectSensitiveInputs(summaryNote)
        val sysCfg = getOrInitPaymentSystemConfig()
        val apiSet = BangladeshPaymentCatalog.parseEnabledSet(sysCfg.intlApiConfiguredCsv).toMutableSet()
        val approvedSet = BangladeshPaymentCatalog.parseEnabledSet(sysCfg.intlOwnerApprovedCsv).toMutableSet()
        if (apiConfigured) apiSet.add(gateway.id) else apiSet.remove(gateway.id)
        if (ownerApproved) approvedSet.add(gateway.id) else approvedSet.remove(gateway.id)

        val updated = sysCfg.copy(
            intlApiConfiguredCsv = InternationalPaymentGateway.entries.filter { it.id in apiSet }.joinToString(",") { it.id },
            intlOwnerApprovedCsv = InternationalPaymentGateway.entries.filter { it.id in approvedSet }.joinToString(",") { it.id },
            intlConfigSummaryNote = summaryNote.trim().ifBlank { sysCfg.intlConfigSummaryNote },
            updatedByOwnerId = owner.id,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertPaymentSystemConfig(updated)
        firebaseBridge?.syncPaymentSystemConfig(updated)
        auditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            actionType = "OWNER_CONFIGURE_INTL_API",
            details = "${gateway.nameEn} • API Configured=$apiConfigured, Owner Approved=$ownerApproved"
        )
        updated
    }

    suspend fun ownerUpdatePaymentSystemConfig(
        actingUserId: String?,
        scheduleDay: MonthlyPayoutDay,
        minPayoutBdt: Double,
        supportPhone: String,
        helpNoteBn: String
    ): Result<PaymentSystemConfigEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        if (minPayoutBdt < 500.0) {
            throw IllegalArgumentException("ন্যূনতম পেমেন্ট সীমা কমপক্ষে ৫০০ টাকা হতে হবে।")
        }
        val cleanPhone = supportPhone.trim()
        if (cleanPhone.length < 6) {
            throw IllegalArgumentException("সঠিক অ্যাডমিন যোগাযোগ নম্বর দিন।")
        }
        val sysCfg = getOrInitPaymentSystemConfig()
        val platCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val updatedSys = sysCfg.copy(
            monthlyPayoutScheduleDay = scheduleDay,
            minPayoutBdt = minPayoutBdt,
            ownerPaymentHelpNoteBn = helpNoteBn.trim().ifBlank { sysCfg.ownerPaymentHelpNoteBn },
            updatedByOwnerId = owner.id,
            updatedAt = System.currentTimeMillis()
        )
        val updatedPlat = platCfg.copy(
            minWithdrawalBdt = minPayoutBdt,
            ownerSupportPhone = cleanPhone
        )
        dao.upsertPaymentSystemConfig(updatedSys)
        dao.upsertPlatformConfig(updatedPlat)
        firebaseBridge?.syncPaymentSystemConfig(updatedSys)
        auditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            actionType = "OWNER_UPDATE_PAYMENT_CONFIG",
            details = "Schedule=${scheduleDay.labelEn}, Min=৳${minPayoutBdt.toInt()}, Contact=$cleanPhone"
        )
        updatedSys
    }

    // ==================== International Account & Account Change Submission (Creator) ====================

    suspend fun submitInternationalPaymentAccount(
        channelId: String,
        ownerUserId: String,
        channelOwnerName: String,
        channelName: String,
        countryCode: String,
        gatewayId: String,
        accountHolderName: String,
        accountNumberOrEmailOrIban: String,
        bankOrProviderDetail: String,
        swiftBic: String = "",
        contactNumber: String = ""
    ): Result<PaymentAccountEntity> = runCatching {
        val channel = dao.getChannelById(channelId)
            ?: throw IllegalStateException("চ্যানেল পাওয়া যায়নি।")
        if (channel.ownerUserId != ownerUserId) {
            throw SecurityException("শুধুমাত্র নিজস্ব চ্যানেলের জন্য পেমেন্ট অ্যাকাউন্ট জমা দেওয়া যাবে।")
        }
        val gateway = InternationalPaymentGateway.findById(gatewayId)
            ?: throw IllegalArgumentException("বৈধ আন্তর্জাতিক পেমেন্ট পদ্ধতি নির্বাচন করুন।")
        val sysCfg = getOrInitPaymentSystemConfig()
        val platCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val enabledIntl = BangladeshPaymentCatalog.parseEnabledSet(sysCfg.enabledIntlMethodsCsv)
        if (!platCfg.internationalPaymentsEnabled || gateway.id !in enabledIntl) {
            throw IllegalStateException("${gateway.nameEn} বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।")
        }
        val country = CreatorCountryOption.fromCode(countryCode)
        if (!gateway.isAvailableInCountry(country.code)) {
            throw IllegalArgumentException("${gateway.nameEn} নির্বাচিত দেশ (${country.nameEn})-এ প্রযোজ্য নয়।")
        }
        rejectSensitiveInputs(accountHolderName, accountNumberOrEmailOrIban, bankOrProviderDetail, swiftBic)

        val cleanOwner = channelOwnerName.trim()
        val cleanChannel = channelName.trim()
        val cleanHolder = accountHolderName.trim()
        val cleanAcc = accountNumberOrEmailOrIban.trim()
        val cleanSwift = swiftBic.trim().uppercase(Locale.US)
        val cleanDetail = bankOrProviderDetail.trim()
        if (cleanOwner.isBlank() || cleanChannel.isBlank() || cleanHolder.isBlank()) {
            throw IllegalArgumentException("নাম ও চ্যানেলের তথ্য সঠিকভাবে দিন।")
        }
        if (cleanAcc.length < 5) {
            throw IllegalArgumentException("সঠিক অ্যাকাউন্ট নম্বর / IBAN / ইমেইল দিন।")
        }
        if (gateway == InternationalPaymentGateway.INTL_SWIFT && cleanSwift.length < 8) {
            throw IllegalArgumentException("SWIFT ট্রান্সফারের জন্য কমপক্ষে ৮ অক্ষরের SWIFT/BIC কোড দিন।")
        }

        val mappedType = when (gateway) {
            InternationalPaymentGateway.INTL_SWIFT -> PaymentMethodType.INTL_BANK
            InternationalPaymentGateway.INTL_OTHER_APPROVED -> PaymentMethodType.INTL_OTHER
            else -> PaymentMethodType.INTL_GATEWAY
        }
        val account = PaymentAccountEntity(
            id = "pay_${UUID.randomUUID().toString().take(8)}",
            channelId = channel.id,
            methodType = mappedType,
            accountTitle = cleanHolder,
            accountNumberOrIban = cleanAcc,
            bankOrBranchName = cleanDetail.ifBlank { gateway.nameEn },
            ownerUserId = ownerUserId,
            channelOwnerName = cleanOwner,
            channelName = cleanChannel,
            providerId = gateway.id,
            providerDisplayName = gateway.fullDisplayLabel,
            isBankAccount = gateway == InternationalPaymentGateway.INTL_SWIFT,
            contactMobileNumber = contactNumber.trim(),
            region = "INTL",
            countryName = country.nameEn,
            swiftBic = cleanSwift,
            additionalBankInfo = cleanDetail,
            verificationStatus = PaymentAccountVerificationStatus.PENDING_VERIFICATION
        )
        dao.upsertPaymentAccount(account)
        firebaseBridge?.syncPaymentAccount(account)
        auditLog(
            channelId = channel.id,
            actorUserId = ownerUserId,
            actorRole = "CHANNEL_OWNER",
            actionType = "INTL_ACCOUNT_SUBMITTED",
            details = "${gateway.nameEn} (${country.nameEn}) • $cleanAcc জমা দেওয়া হয়েছে"
        )
        account
    }

    suspend fun submitPaymentAccountChangeRequest(
        channelId: String,
        ownerUserId: String,
        existingAccountId: String,
        newProviderId: String,
        newAccountTitle: String,
        newAccountNumberOrIban: String,
        newAccountMeta: String,
        changeNote: String = ""
    ): Result<PaymentAccountEntity> = runCatching {
        val channel = dao.getChannelById(channelId)
            ?: throw IllegalStateException("চ্যানেল পাওয়া যায়নি।")
        if (channel.ownerUserId != ownerUserId) {
            throw SecurityException("অন্য চ্যানেলের পেমেন্ট অ্যাকাউন্ট পরিবর্তন করার অনুমতি নেই।")
        }
        val existing = dao.getPaymentAccountById(existingAccountId)
            ?: throw IllegalStateException("বিদ্যমান পেমেন্ট অ্যাকাউন্ট পাওয়া যায়নি।")
        if (existing.channelId != channel.id) {
            throw SecurityException("অ্যাকাউন্ট এই চ্যানেলের সাথে সম্পর্কিত নয়।")
        }
        rejectSensitiveInputs(newAccountTitle, newAccountNumberOrIban, newAccountMeta, changeNote)

        val sysCfg = getOrInitPaymentSystemConfig()
        val platCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val resolvedProviderLabel = resolveAndValidateEnabledProvider(newProviderId, platCfg, sysCfg)

        val cleanTitle = newAccountTitle.trim()
        val cleanNumber = newAccountNumberOrIban.trim()
        if (cleanTitle.isBlank() || cleanNumber.length < 5) {
            throw IllegalArgumentException("নতুন অ্যাকাউন্টের নাম এবং সঠিক অ্যাকাউন্ট নম্বর/ইমেইল দিন।")
        }

        val updated = existing.copy(
            hasPendingChange = true,
            pendingProviderId = newProviderId,
            pendingProviderDisplayName = resolvedProviderLabel,
            pendingAccountTitle = cleanTitle,
            pendingAccountNumberOrIban = cleanNumber,
            pendingAccountMeta = newAccountMeta.trim(),
            pendingChangeNote = changeNote.trim(),
            changeRequestedAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertPaymentAccount(updated)
        firebaseBridge?.syncPaymentAccount(updated)
        auditLog(
            channelId = channel.id,
            actorUserId = ownerUserId,
            actorRole = "CHANNEL_OWNER",
            actionType = "ACCOUNT_CHANGE_REQUESTED",
            details = "${existing.providerDisplayName} -> $resolvedProviderLabel ($cleanNumber) পরিবর্তনের আবেদন"
        )
        updated
    }

    private fun resolveAndValidateEnabledProvider(
        providerId: String,
        platCfg: PlatformConfigEntity,
        sysCfg: PaymentSystemConfigEntity
    ): String {
        BangladeshPaymentCatalog.findMfs(providerId)?.let { mfs ->
            if (!BangladeshPaymentCatalog.isMfsEnabled(mfs.id, platCfg.enabledMfsCsv)) {
                throw IllegalStateException("${mfs.nameEn} বর্তমানে বন্ধ রাখা হয়েছে।")
            }
            return mfs.fullDisplayLabel
        }
        BangladeshPaymentCatalog.findBank(providerId)?.let { bank ->
            if (!BangladeshPaymentCatalog.isBankEnabled(bank.id, platCfg.enabledBanksCsv)) {
                throw IllegalStateException("${bank.nameEn} বর্তমানে বন্ধ রাখা হয়েছে।")
            }
            return bank.fullDisplayLabel
        }
        InternationalPaymentGateway.findById(providerId)?.let { intl ->
            val enabledSet = BangladeshPaymentCatalog.parseEnabledSet(sysCfg.enabledIntlMethodsCsv)
            if (!platCfg.internationalPaymentsEnabled || intl.id !in enabledSet) {
                throw IllegalStateException("${intl.nameEn} বর্তমানে বন্ধ রাখা হয়েছে।")
            }
            return intl.fullDisplayLabel
        }
        throw IllegalArgumentException("বৈধ এবং সক্রিয় পেমেন্ট পদ্ধতি নির্বাচন করুন।")
    }

    // ==================== Owner-Only Account Verification & Change Review ====================

    suspend fun ownerReviewPaymentAccount(
        actingUserId: String?,
        accountId: String,
        status: PaymentAccountVerificationStatus,
        note: String = ""
    ): Result<PaymentAccountEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val existing = dao.getPaymentAccountById(accountId)
            ?: throw IllegalStateException("পেমেন্ট অ্যাকাউন্ট পাওয়া যায়নি।")
        val updated = existing.copy(
            verificationStatus = status,
            adminNote = note.trim(),
            reviewedAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertPaymentAccount(updated)
        firebaseBridge?.syncPaymentAccount(updated)
        dao.getChannelById(existing.channelId)?.let { ch ->
            notifyUser(
                recipientUserId = ch.ownerUserId,
                category = "Payment",
                title = "পেমেন্ট অ্যাকাউন্ট: ${status.labelBn}",
                body = "${existing.providerDisplayName} (${existing.accountNumberOrIban}) — ${status.bilingualLabel}. ${note.trim()}".trim()
            )
        }
        auditLog(
            channelId = existing.channelId,
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            actionType = "OWNER_VERIFY_ACCOUNT_${status.name}",
            details = "${existing.providerDisplayName} (${existing.accountNumberOrIban}) -> ${status.bilingualLabel} ${note.trim()}"
        )
        updated
    }

    suspend fun ownerReviewAccountChangeRequest(
        actingUserId: String?,
        accountId: String,
        approved: Boolean,
        note: String = ""
    ): Result<PaymentAccountEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val existing = dao.getPaymentAccountById(accountId)
            ?: throw IllegalStateException("পেমেন্ট অ্যাকাউন্ট পাওয়া যায়নি।")
        if (!existing.hasPendingChange) {
            throw IllegalStateException("এই অ্যাকাউন্টে কোনো পরিবর্তনের আবেদন অপেক্ষমাণ নেই।")
        }
        val updated = if (approved) {
            val newPid = existing.pendingProviderId
            val newMethodType = mapProviderIdToMethodType(newPid, existing.methodType)
            existing.copy(
                methodType = newMethodType,
                providerId = newPid,
                providerDisplayName = existing.pendingProviderDisplayName,
                accountTitle = existing.pendingAccountTitle,
                accountNumberOrIban = existing.pendingAccountNumberOrIban,
                bankOrBranchName = existing.pendingAccountMeta.ifBlank { existing.pendingProviderDisplayName },
                isBankAccount = newPid.startsWith("bank_") || newPid == InternationalPaymentGateway.INTL_SWIFT.id,
                region = if (newPid.startsWith("intl_")) "INTL" else "BD",
                verificationStatus = PaymentAccountVerificationStatus.APPROVED,
                hasPendingChange = false,
                pendingProviderId = "",
                pendingProviderDisplayName = "",
                pendingAccountTitle = "",
                pendingAccountNumberOrIban = "",
                pendingAccountMeta = "",
                pendingChangeNote = "",
                changeRequestedAt = null,
                adminNote = note.trim().ifBlank { "অ্যাকাউন্ট পরিবর্তন অনুমোদিত হয়েছে" },
                reviewedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        } else {
            existing.copy(
                hasPendingChange = false,
                pendingProviderId = "",
                pendingProviderDisplayName = "",
                pendingAccountTitle = "",
                pendingAccountNumberOrIban = "",
                pendingAccountMeta = "",
                pendingChangeNote = "",
                changeRequestedAt = null,
                adminNote = note.trim().ifBlank { "অ্যাকাউন্ট পরিবর্তনের আবেদন বাতিল করা হয়েছে" },
                updatedAt = System.currentTimeMillis()
            )
        }
        dao.upsertPaymentAccount(updated)
        firebaseBridge?.syncPaymentAccount(updated)
        dao.getChannelById(existing.channelId)?.let { ch ->
            notifyUser(
                recipientUserId = ch.ownerUserId,
                category = "Payment",
                title = if (approved) "পেমেন্ট অ্যাকাউন্ট পরিবর্তন অনুমোদিত" else "পেমেন্ট অ্যাকাউন্ট পরিবর্তন বাতিল",
                body = "${updated.providerDisplayName} (${updated.accountNumberOrIban}) ${note.trim()}".trim()
            )
        }
        auditLog(
            channelId = existing.channelId,
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            actionType = if (approved) "OWNER_APPROVE_ACCOUNT_CHANGE" else "OWNER_REJECT_ACCOUNT_CHANGE",
            details = "${existing.accountNumberOrIban} -> ${if (approved) "অনুমোদিত" else "বাতিল"} ${note.trim()}"
        )
        updated
    }

    private fun mapProviderIdToMethodType(providerId: String, fallback: PaymentMethodType): PaymentMethodType = when {
        providerId == "mfs_bkash" -> PaymentMethodType.BKASH
        providerId == "mfs_nagad" -> PaymentMethodType.NAGAD
        providerId == "mfs_rocket" -> PaymentMethodType.ROCKET
        providerId == "mfs_upay" -> PaymentMethodType.UPAY
        providerId.startsWith("bank_") -> PaymentMethodType.BD_BANK
        providerId == InternationalPaymentGateway.INTL_SWIFT.id -> PaymentMethodType.INTL_BANK
        providerId == InternationalPaymentGateway.INTL_OTHER_APPROVED.id -> PaymentMethodType.INTL_OTHER
        providerId.startsWith("intl_") -> PaymentMethodType.INTL_GATEWAY
        else -> fallback
    }

    // ==================== Monthly Payout Batch & Status Lifecycle (Owner-Only) ====================

    suspend fun ownerPrepareMonthlyPayouts(
        actingUserId: String?,
        billingMonthKey: String = calculator.currentMonthKey()
    ): Result<MonthlyBatchPrepareResult> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val cleanMonth = billingMonthKey.trim()
        if (!Regex("""^\d{4}-\d{2}$""").matches(cleanMonth)) {
            throw IllegalArgumentException("সঠিক মাস ফরম্যাট ব্যবহার করুন (যেমন: 2026-04)।")
        }
        val sysCfg = getOrInitPaymentSystemConfig()
        val platCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val threshold = maxOf(sysCfg.minPayoutBdt, platCfg.minWithdrawalBdt)

        val channels = dao.getAllChannelsSync()
        val usersById = dao.getAllUsersSync().associateBy { it.id }
        val accountsByChannel = dao.getAllPaymentAccountsSync().groupBy { it.channelId }

        val created = mutableListOf<CreatorPayoutTransactionEntity>()
        var skippedDuplicate = 0
        var skippedIneligible = 0

        for (ch in channels) {
            val existingForMonth = dao.getPayoutsForChannelAndMonth(ch.id, cleanMonth)
            val hasActiveOrPaid = existingForMonth.any { it.status != CreatorPayoutStatus.REJECTED }
            if (hasActiveOrPaid) {
                skippedDuplicate++
                continue
            }
            if (ch.monetizationStatus != MonetizationStatus.APPROVED || ch.balanceBdt < threshold) {
                skippedIneligible++
                continue
            }
            val chAccounts = accountsByChannel[ch.id].orEmpty()
            val eligibleAccount = chAccounts.firstOrNull { acc ->
                acc.verificationStatus == PaymentAccountVerificationStatus.APPROVED &&
                    isAccountMethodCurrentlyEnabled(acc, platCfg, sysCfg)
            }
            if (eligibleAccount == null) {
                skippedIneligible++
                continue
            }

            val amount = (ch.balanceBdt * 100.0).roundToInt() / 100.0
            dao.deductChannelBalance(ch.id, amount)
            val ownerName = usersById[ch.ownerUserId]?.displayName ?: eligibleAccount.channelOwnerName.ifBlank { "Creator" }
            val payout = CreatorPayoutTransactionEntity(
                id = "paytx_${UUID.randomUUID().toString().take(8)}",
                creatorChannelId = ch.id,
                ownerUserId = ch.ownerUserId,
                channelName = ch.name,
                ownerName = ownerName,
                billingMonthKey = cleanMonth,
                amountBdt = amount,
                paymentAccountId = eligibleAccount.id,
                methodDisplayName = eligibleAccount.providerDisplayName.ifBlank { eligibleAccount.methodType.displayName },
                accountNumberOrMasked = eligibleAccount.accountNumberOrIban,
                region = eligibleAccount.region,
                status = CreatorPayoutStatus.PENDING,
                adminNote = "মাসিক পেমেন্ট ব্যাচ প্রস্তুত ($cleanMonth)",
                isManualTransfer = true,
                updatedByUserId = owner.id,
                updatedByRole = "APP_OWNER"
            )
            dao.upsertCreatorPayout(payout)
            firebaseBridge?.syncCreatorPayout(payout)
            created.add(payout)

            notifyUser(
                recipientUserId = ch.ownerUserId,
                category = "Payment",
                title = "মাসিক পেমেন্ট প্রস্তুত ($cleanMonth)",
                body = "BDT ${"%.2f".format(amount)} (${payout.methodDisplayName}) পেমেন্ট প্রক্রিয়ার জন্য তালিকাভুক্ত হয়েছে।"
            )
            auditLog(
                channelId = ch.id,
                actorUserId = owner.id,
                actorRole = "APP_OWNER",
                actionType = "PAYOUT_BATCH_CREATED",
                details = "${ch.name} ($cleanMonth) • ৳${"%.2f".format(amount)} -> Pending"
            )
        }

        MonthlyBatchPrepareResult(
            billingMonthKey = cleanMonth,
            createdPayouts = created,
            skippedDuplicateCount = skippedDuplicate,
            skippedIneligibleCount = skippedIneligible
        )
    }

    suspend fun ownerUpdatePayoutStatus(
        actingUserId: String?,
        payoutId: String,
        newStatus: CreatorPayoutStatus,
        transactionId: String = "",
        receiptImageUri: String = "",
        receiptNote: String = "",
        adminNote: String = "",
        executeViaAutomatedApi: Boolean = false
    ): Result<CreatorPayoutTransactionEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val existing = dao.getCreatorPayoutById(payoutId)
            ?: throw IllegalStateException("পেমেন্ট লেনদেন পাওয়া যায়নি।")

        if (existing.status == CreatorPayoutStatus.PAID && newStatus != CreatorPayoutStatus.PAID) {
            throw IllegalStateException("ইতিমধ্যে সম্পন্ন (Paid) হওয়া পেমেন্টের অবস্থা পরিবর্তন করা যাবে না।")
        }

        val cleanTxId = transactionId.trim()
        val cleanReceiptUri = receiptImageUri.trim()
        val cleanReceiptNote = receiptNote.trim()
        val cleanAdminNote = adminNote.trim()
        rejectSensitiveInputs(cleanTxId, cleanReceiptNote, cleanAdminNote)

        if (newStatus == CreatorPayoutStatus.PAID) {
            if (cleanTxId.isBlank()) {
                throw IllegalArgumentException("পেমেন্ট সম্পন্ন (Paid) করতে Transaction ID বাধ্যতামূলক।")
            }
            if (cleanReceiptUri.isBlank() && cleanReceiptNote.isBlank()) {
                throw IllegalArgumentException("পেমেন্ট সম্পন্ন (Paid) করতে রসিদ/প্রমাণপত্র বা পেমেন্ট নোট বাধ্যতামূলক।")
            }
            val sameMonthPayouts = dao.getPayoutsForChannelAndMonth(existing.creatorChannelId, existing.billingMonthKey)
            if (sameMonthPayouts.any { it.id != existing.id && it.status == CreatorPayoutStatus.PAID }) {
                throw IllegalStateException("ডুপ্লিকেট সুরক্ষা: ${existing.channelName}-এর ${existing.billingMonthKey} মাসের পেমেন্ট ইতিমধ্যে Paid হয়েছে।")
            }
            if (executeViaAutomatedApi && existing.region == "INTL") {
                val account = dao.getPaymentAccountById(existing.paymentAccountId)
                val sysCfg = getOrInitPaymentSystemConfig()
                val configured = BangladeshPaymentCatalog.parseEnabledSet(sysCfg.intlApiConfiguredCsv)
                val approved = BangladeshPaymentCatalog.parseEnabledSet(sysCfg.intlOwnerApprovedCsv)
                val pid = account?.providerId.orEmpty()
                if (pid !in configured || pid !in approved) {
                    throw IllegalStateException("আন্তর্জাতিক পেমেন্ট গেটওয়ে API এখনো কনফিগার ও Owner অনুমোদিত হয়নি — ম্যানুয়াল ট্রান্সফার ও প্রমাণপত্র ব্যবহার করুন।")
                }
            }
        }

        if (newStatus == CreatorPayoutStatus.REJECTED && existing.status != CreatorPayoutStatus.REJECTED) {
            dao.refundChannelBalanceOnly(existing.creatorChannelId, existing.amountBdt)
        }

        val updated = existing.copy(
            status = newStatus,
            transactionId = cleanTxId.ifBlank { existing.transactionId },
            receiptImageUri = cleanReceiptUri.ifBlank { existing.receiptImageUri },
            receiptNote = cleanReceiptNote.ifBlank { existing.receiptNote },
            adminNote = cleanAdminNote.ifBlank { existing.adminNote },
            isManualTransfer = !executeViaAutomatedApi,
            updatedAt = System.currentTimeMillis(),
            updatedByUserId = owner.id,
            updatedByRole = "APP_OWNER"
        )
        dao.upsertCreatorPayout(updated)
        firebaseBridge?.syncCreatorPayout(updated)

        notifyUser(
            recipientUserId = existing.ownerUserId,
            category = "Payment",
            title = "পেমেন্ট আপডেট: ${newStatus.bilingualLabel}",
            body = "${existing.billingMonthKey} • BDT ${"%.2f".format(existing.amountBdt)}${if (updated.transactionId.isNotBlank()) " • TxID: ${updated.transactionId}" else ""}"
        )
        auditLog(
            channelId = existing.creatorChannelId,
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            actionType = "PAYOUT_STATUS_${newStatus.name}",
            details = "${existing.channelName} (${existing.billingMonthKey}) • ৳${"%.2f".format(existing.amountBdt)} -> ${newStatus.bilingualLabel} ${if (updated.transactionId.isNotBlank()) "TxID=${updated.transactionId}" else ""}"
        )
        updated
    }

    // ==================== Payment Complaints (Creator Submit + Owner Resolve) ====================

    suspend fun submitPaymentComplaint(
        channelId: String,
        ownerUserId: String,
        relatedPayoutId: String = "",
        billingMonthKey: String = "",
        subject: String,
        details: String,
        proofImageUri: String = ""
    ): Result<PaymentComplaintEntity> = runCatching {
        val channel = dao.getChannelById(channelId)
            ?: throw IllegalStateException("চ্যানেল পাওয়া যায়নি।")
        if (channel.ownerUserId != ownerUserId) {
            throw SecurityException("শুধুমাত্র নিজস্ব চ্যানেলের জন্য পেমেন্ট অভিযোগ জমা দেওয়া যাবে।")
        }
        val cleanSubject = subject.trim()
        val cleanDetails = details.trim()
        if (cleanSubject.isBlank() || cleanDetails.isBlank()) {
            throw IllegalArgumentException("অভিযোগের বিষয় এবং বিস্তারিত বিবরণ লিখুন।")
        }
        rejectSensitiveInputs(cleanSubject, cleanDetails)
        if (relatedPayoutId.isNotBlank()) {
            val payout = dao.getCreatorPayoutById(relatedPayoutId)
            if (payout != null && payout.creatorChannelId != channel.id) {
                throw SecurityException("নির্বাচিত পেমেন্ট এই চ্যানেলের সাথে সম্পর্কিত নয়।")
            }
        }

        val complaint = PaymentComplaintEntity(
            id = "cmp_${UUID.randomUUID().toString().take(8)}",
            creatorChannelId = channel.id,
            ownerUserId = ownerUserId,
            channelName = channel.name,
            relatedPayoutId = relatedPayoutId.trim(),
            billingMonthKey = billingMonthKey.trim(),
            subject = cleanSubject,
            details = cleanDetails,
            proofImageUri = proofImageUri.trim(),
            status = PaymentComplaintStatus.OPEN
        )
        dao.upsertPaymentComplaint(complaint)
        firebaseBridge?.syncPaymentComplaint(complaint)

        val ownerIds = dao.getAllUsersSync().filter { it.isAppOwner }.map { it.id }.ifEmpty { listOf("owner_tubox_root") }
        ownerIds.forEach { oid ->
            notifyUser(
                recipientUserId = oid,
                category = "Payment Complaint",
                title = "নতুন পেমেন্ট অভিযোগ: ${channel.name}",
                body = cleanSubject
            )
        }
        auditLog(
            channelId = channel.id,
            actorUserId = ownerUserId,
            actorRole = "CHANNEL_OWNER",
            actionType = "PAYMENT_COMPLAINT_SUBMITTED",
            details = "$cleanSubject (${billingMonthKey.ifBlank { "সাধারণ" }})"
        )
        complaint
    }

    suspend fun ownerUpdateComplaintStatus(
        actingUserId: String?,
        complaintId: String,
        newStatus: PaymentComplaintStatus,
        ownerReply: String
    ): Result<PaymentComplaintEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val existing = dao.getPaymentComplaintById(complaintId)
            ?: throw IllegalStateException("পেমেন্ট অভিযোগ পাওয়া যায়নি।")
        val updated = existing.copy(
            status = newStatus,
            ownerReply = ownerReply.trim(),
            resolvedByOwnerId = owner.id,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertPaymentComplaint(updated)
        firebaseBridge?.syncPaymentComplaint(updated)
        notifyUser(
            recipientUserId = existing.ownerUserId,
            category = "Payment Complaint",
            title = "অভিযোগ আপডেট: ${newStatus.bilingualLabel}",
            body = ownerReply.trim().ifBlank { existing.subject }
        )
        auditLog(
            channelId = existing.creatorChannelId,
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            actionType = "OWNER_COMPLAINT_${newStatus.name}",
            details = "${existing.channelName}: ${existing.subject} -> ${newStatus.bilingualLabel}"
        )
        updated
    }
}
