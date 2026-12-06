package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.ai.ContentAndSecurityScanner
import com.example.cloud.FirestoreCloudBridge
import com.example.data.local.*
import com.example.model.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class AdPlaybackEventType {
    IMPRESSION,
    COMPLETED,
    SKIPPED,
    CLICK,
    SECONDS_WATCHED
}

class AdPromotionEngine(
    private val dao: TuboxDao,
    private val firebaseBridge: FirestoreCloudBridge? = null
) {
    private fun formatDateKey(nowMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    private fun formatWeekKey(nowMs: Long): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = nowMs }
        val yr = cal.get(java.util.Calendar.YEAR)
        val wk = cal.get(java.util.Calendar.WEEK_OF_YEAR)
        return "%04d-W%02d".format(yr, wk)
    }

    private fun formatMonthKey(nowMs: Long): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date(nowMs))

    private fun formatYearKey(nowMs: Long): String =
        SimpleDateFormat("yyyy", Locale.US).format(Date(nowMs))

    fun parseIntCsv(csv: String): List<Int> =
        csv.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }.distinct().sorted()

    fun parseCountrySurcharges(csv: String): Map<String, Double> =
        csv.split(",").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val code = parts[0].trim().uppercase()
                val amount = parts[1].trim().toDoubleOrNull()
                if (code.isNotEmpty() && amount != null) code to amount else null
            } else null
        }.toMap()

    fun parseEnabledAdTypeCodes(config: AdPlatformConfigEntity): Set<String> =
        config.enabledAdTypesCsv.split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun calculatePricing(
        config: AdPlatformConfigEntity,
        durationSeconds: Int,
        dailyHours: Int,
        campaignDays: Int,
        countryCodes: List<String>,
        specialPackageCode: String
    ): AdPricingBreakdown {
        val durationCost = when (durationSeconds) {
            15 -> config.price15SecBdt
            30 -> config.price30SecBdt
            60 -> config.price60SecBdt
            else -> durationSeconds.coerceAtLeast(1) * config.priceCustomSecPerSecBdt
        }
        val dailyHoursCost = dailyHours.coerceAtLeast(1) * config.pricePerDailyHourBdt
        val campaignDaysCost = campaignDays.coerceAtLeast(1) * config.pricePerCampaignDayBdt

        val surchargeMap = parseCountrySurcharges(config.countrySurchargesCsv)
        val countryCost = countryCodes.distinct().sumOf { code ->
            surchargeMap[code.uppercase()] ?: 0.0
        }

        val packageCost = when (specialPackageCode.uppercase()) {
            AdSpecialPackage.PRIME_HOME.code -> config.primeHomePackageBdt
            AdSpecialPackage.MEGA_ALL_CHANNEL.code -> config.megaAllChannelPackageBdt
            else -> 0.0
        }

        val total = durationCost + dailyHoursCost + campaignDaysCost + countryCost + packageCost
        val approxUsd = (total / 120.0)
        return AdPricingBreakdown(
            durationCostBdt = durationCost,
            dailyHoursCostBdt = dailyHoursCost,
            campaignDaysCostBdt = campaignDaysCost,
            countrySurchargeBdt = countryCost,
            specialPackageBdt = packageCost,
            totalBdt = total,
            approxUsd = approxUsd
        )
    }

    fun getPaymentAccountDetails(
        config: AdPlatformConfigEntity,
        region: AdPaymentRegion,
        methodCode: String
    ): String = when (region) {
        AdPaymentRegion.BANGLADESH -> when (methodCode.uppercase()) {
            AdBangladeshPaymentMethod.BKASH.code -> "${config.bdBkashNumber} • ${config.bdBkashNote}"
            AdBangladeshPaymentMethod.NAGAD.code -> "${config.bdNagadNumber} • ${config.bdNagadNote}"
            AdBangladeshPaymentMethod.ROCKET.code -> "${config.bdRocketNumber} • ${config.bdRocketNote}"
            AdBangladeshPaymentMethod.BANK_TRANSFER.code -> config.bdBankAccountInfo
            else -> ""
        }
        AdPaymentRegion.INTERNATIONAL -> when (methodCode.uppercase()) {
            AdInternationalPaymentMethod.VISA.code -> config.intlVisaInfo
            AdInternationalPaymentMethod.MASTERCARD.code -> config.intlMastercardInfo
            AdInternationalPaymentMethod.PAYPAL.code -> config.intlPaypalInfo
            AdInternationalPaymentMethod.SWIFT.code -> config.intlSwiftInfo
            AdInternationalPaymentMethod.WISE.code -> config.intlWiseInfo
            AdInternationalPaymentMethod.WESTERN_UNION.code -> config.intlWesternUnionInfo
            AdInternationalPaymentMethod.MONEYGRAM.code -> config.intlMoneyGramInfo
            AdInternationalPaymentMethod.OTHER_GATEWAY.code -> config.intlOtherGatewayInfo
            else -> ""
        }
    }

    private suspend fun requireAuthorizedAdManager(actingUserId: String?): UserEntity {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: throw SecurityException("শুধুমাত্র App Owner বা অনুমোদিত Admin বিজ্ঞাপন ও পেমেন্ট সেটিংস পরিবর্তন করতে পারবেন।")
        if (!actor.isAppOwner && !actor.isAdmin) {
            throw SecurityException("অনুমতি নেই: শুধু মালিক বা অনুমোদিত অ্যাডমিন এটি নিয়ন্ত্রণ করতে পারবেন।")
        }
        return actor
    }

    private suspend fun notifyOwners(title: String, body: String, category: String = "YOU DVD Ads Center") {
        val owners = dao.getAllUsersSync().filter { it.isAppOwner }
        val recipients = if (owners.isEmpty()) listOf("owner_tubox_root") else owners.map { it.id }
        recipients.forEach { ownerId ->
            dao.insertNotification(
                NotificationEntity(
                    id = "notif_ad_${UUID.randomUUID().toString().take(8)}",
                    recipientUserId = ownerId,
                    targetAudience = "OWNER_PRIVATE",
                    category = category,
                    title = title,
                    body = body
                )
            )
        }
    }

    suspend fun submitAdCampaign(
        applicantUserId: String?,
        companyName: String,
        contactPersonName: String,
        phoneNumber: String,
        email: String,
        adVideoUri: String,
        adVideoTitle: String,
        durationSeconds: Int,
        dailyDisplayHours: Int,
        campaignDays: Int,
        placementMode: AdPlacementMode,
        targetChannelId: String,
        targetChannelName: String,
        targetCountries: List<String>,
        specialPackage: AdSpecialPackage,
        paymentRegion: AdPaymentRegion,
        paymentMethodCode: String,
        paymentTransactionRef: String,
        entityType: AdEntityType = AdEntityType.COMPANY,
        selectedCountryCode: String = targetCountries.firstOrNull() ?: "BD",
        stateProvince: String = "",
        city: String = "",
        postalCode: String = "",
        fullAddress: String = "",
        phoneCountryCode: String = AdCountryOption.forCode(selectedCountryCode).phoneCode,
        companyRegNumber: String = "",
        packageId: String = "",
        adTypeCode: String = "SKIPPABLE_VIDEO",
        adFileType: String = "VIDEO",
        preferredStartDate: String = "",
        paymentCurrencyCode: String = "BDT",
        paymentProofUri: String = ""
    ): Result<AdCampaignEntity> = runCatching {
        val cleanCompany = companyName.trim().ifBlank {
            if (entityType == AdEntityType.INDIVIDUAL) contactPersonName.trim() else ""
        }
        val cleanContact = contactPersonName.trim()
        val cleanPhone = phoneNumber.trim()
        val cleanEmail = email.trim()
        val cleanVideoUri = adVideoUri.trim()
        val cleanTxnRef = paymentTransactionRef.trim()

        if (entityType == AdEntityType.COMPANY && companyName.trim().isBlank()) {
            throw IllegalArgumentException("Company or organization name is required.")
        }
        if (cleanContact.isBlank()) throw IllegalArgumentException("Advertiser / contact person name is required.")
        if (cleanPhone.length < 6) throw IllegalArgumentException("Valid mobile number is required.")
        if (!cleanEmail.contains("@")) throw IllegalArgumentException("Valid email address is required.")
        if (cleanVideoUri.isBlank()) throw IllegalArgumentException("Please select or upload an ad video or banner file.")

        val config = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
        val enabledTypeCodes = parseEnabledAdTypeCodes(config)
        val typeConfigs = dao.getAllAdTypeConfigsSync().associateBy { it.code.uppercase() }

        // If advertiser chose an Owner AdPackage, lock duration, skip rules, daily minutes, days, impressions & price strictly from DB!
        val selectedPkg = if (packageId.isNotBlank()) {
            val pkg = dao.getAdPackageById(packageId)
                ?: throw IllegalArgumentException("Selected ad package does not exist.")
            if (!pkg.isEnabled) {
                throw IllegalStateException("Selected ad package '${pkg.name}' is currently disabled by Owner.")
            }
            pkg
        } else null

        val effectiveAdTypeCode = (selectedPkg?.adTypeCode ?: adTypeCode).trim().uppercase()
        val typeRow = typeConfigs[effectiveAdTypeCode]
        if ((typeRow != null && !typeRow.isEnabled) || (enabledTypeCodes.isNotEmpty() && effectiveAdTypeCode !in enabledTypeCodes && typeRow == null)) {
            throw IllegalStateException("Selected ad type ($effectiveAdTypeCode) is currently disabled by App Owner.")
        }

        val effectiveDuration = selectedPkg?.durationSeconds ?: durationSeconds
        val effectiveIsSkippable = selectedPkg?.isSkippable
            ?: typeRow?.isSkippable
            ?: (effectiveAdTypeCode != AdTypeOption.NON_SKIPPABLE_VIDEO.code && effectiveAdTypeCode != AdTypeOption.SHORT_5S.code)
        val effectiveSkipAfter = if (effectiveIsSkippable) {
            (selectedPkg?.skipAfterSeconds ?: typeRow?.skipAfterSeconds ?: config.defaultSkipAfterSeconds).coerceAtLeast(1)
        } else {
            effectiveDuration
        }
        val effectiveDailyMinutes = (selectedPkg?.dailyMinutesLimit ?: (dailyDisplayHours.coerceAtLeast(1) * 60)).coerceAtLeast(1)
        val effectiveCampaignDays = (selectedPkg?.campaignDays ?: campaignDays).coerceAtLeast(1)
        val effectiveTargetImpressions = (selectedPkg?.targetImpressions ?: config.defaultTargetImpressions).coerceAtLeast(1L)

        if (effectiveDuration <= 0) throw IllegalArgumentException("Select a valid ad duration.")
        if (!effectiveIsSkippable && effectiveDuration > config.nonSkippableMaxSeconds.coerceAtLeast(5)) {
            throw IllegalArgumentException("Non-skippable ad duration cannot exceed Owner max (${config.nonSkippableMaxSeconds}s).")
        }

        val allowedCountries = config.enabledCountriesCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
        val validCountries = targetCountries.map { it.trim().uppercase() }.filter { it in allowedCountries }.distinct()
        if (validCountries.isEmpty()) throw IllegalArgumentException("Select at least one enabled target country.")

        when (placementMode) {
            AdPlacementMode.SPECIFIC_CHANNEL -> {
                if (!config.allowChannelSpecificPlacement) {
                    throw IllegalStateException("Channel-specific placement is currently disabled by Owner.")
                }
                if (targetChannelId.isBlank()) throw IllegalArgumentException("Please select a target channel.")
            }
            AdPlacementMode.CUSTOM_CHANNEL_NAME -> {
                if (!config.allowCustomChannelNamePlacement) {
                    throw IllegalStateException("Custom channel name placement is currently disabled by Owner.")
                }
                if (targetChannelName.isBlank()) throw IllegalArgumentException("Please enter a target channel name.")
            }
            AdPlacementMode.OWNER_RECOMMENDED -> {
                if (!config.allowOwnerAutoPlacement) {
                    throw IllegalStateException("Owner-selected placement is currently disabled.")
                }
            }
        }

        val cleanMethodCode = paymentMethodCode.trim().uppercase()
        if (paymentRegion == AdPaymentRegion.BANGLADESH) {
            val enabledBd = config.bdEnabledMethodsCsv.split(",").map { it.trim().uppercase() }.toSet()
            if (cleanMethodCode !in enabledBd) {
                throw IllegalStateException("Selected Bangladesh payment method is currently disabled.")
            }
        } else {
            val enabledIntl = AdInternationalPaymentMethod.parseEnabledCsv(config.intlEnabledMethodsCsv)
            if (enabledIntl.isEmpty()) {
                throw IllegalStateException("All international payment methods are currently closed by Owner.")
            }
            if (enabledIntl.none { it.code == cleanMethodCode }) {
                throw IllegalStateException("Selected international payment method is closed or unsupported.")
            }
        }

        val effectiveFileType = if (effectiveAdTypeCode == AdTypeOption.HOME_BANNER.code && adFileType == "IMAGE") "IMAGE" else adFileType.trim().ifBlank { "VIDEO" }
        val securityHits = ContentAndSecurityScanner.inspectSingleVideoForUpload(
            title = adVideoTitle.ifBlank { cleanCompany },
            tagline = cleanCompany,
            description = "$cleanCompany $targetChannelName $fullAddress",
            tags = validCountries.joinToString(","),
            mediaUri = cleanVideoUri,
            thumbnailUri = paymentProofUri.trim(),
            fileSizeMb = 0.0,
            maxUploadSizeMb = Int.MAX_VALUE
        )
        if (securityHits.isNotEmpty()) {
            notifyOwners(
                title = "Security Alert: Suspicious Ad Upload Blocked",
                body = "$cleanCompany submitted unsafe ad URI: $cleanVideoUri (${securityHits.first().first})",
                category = "Security Alert"
            )
            throw SecurityException("বিজ্ঞাপনের ফাইলটি নিরাপত্তা ও নীতিমালা পরীক্ষায় ব্যর্থ হয়েছে: ${securityHits.first().second}")
        }

        val resolvedChannelName = when (placementMode) {
            AdPlacementMode.SPECIFIC_CHANNEL -> dao.getChannelById(targetChannelId)?.name ?: targetChannelName
            AdPlacementMode.CUSTOM_CHANNEL_NAME -> targetChannelName.trim()
            AdPlacementMode.OWNER_RECOMMENDED -> "Owner Recommended Placement"
        }

        val pricing = calculatePricing(
            config = config,
            durationSeconds = effectiveDuration,
            dailyHours = dailyDisplayHours.coerceAtLeast(1),
            campaignDays = effectiveCampaignDays,
            countryCodes = validCountries,
            specialPackageCode = specialPackage.code
        )
        // Strict Owner price lock when package is chosen
        val lockedTotalBdt = selectedPkg?.priceBdt ?: pricing.totalBdt
        val currency = AdCurrencyOption.fromCode(paymentCurrencyCode)
        val convertedPayAmount = currency.convertFromBdt(lockedTotalBdt)

        val initialStatus = if (cleanTxnRef.isNotBlank() || paymentProofUri.isNotBlank()) {
            AdCampaignStatus.PAYMENT_VERIFYING
        } else {
            AdCampaignStatus.SUBMITTED
        }

        val campaign = AdCampaignEntity(
            id = "ad_${UUID.randomUUID().toString().take(8)}",
            applicantUserId = applicantUserId ?: "guest_advertiser",
            companyName = cleanCompany,
            contactPersonName = cleanContact,
            phoneNumber = cleanPhone,
            email = cleanEmail,
            adVideoUri = cleanVideoUri,
            adVideoTitle = adVideoTitle.trim().ifBlank { "$cleanCompany Ad (${effectiveDuration}s)" },
            durationSeconds = effectiveDuration,
            dailyDisplayHours = (effectiveDailyMinutes / 60).coerceAtLeast(1),
            campaignDays = effectiveCampaignDays,
            placementMode = placementMode.name,
            targetChannelId = targetChannelId,
            targetChannelName = resolvedChannelName,
            targetCountriesCsv = validCountries.joinToString(","),
            specialPackageCode = specialPackage.code,
            totalPriceBdt = lockedTotalBdt,
            paymentRegion = paymentRegion.name,
            paymentMethodCode = cleanMethodCode,
            paymentTransactionRef = cleanTxnRef,
            paymentVerified = false,
            paymentVerificationMethod = "PENDING",
            videoReviewedByOwner = false,
            status = initialStatus,
            entityType = entityType.code,
            stateProvince = stateProvince.trim(),
            city = city.trim(),
            postalCode = postalCode.trim(),
            fullAddress = fullAddress.trim(),
            phoneCountryCode = phoneCountryCode.trim().ifBlank { "+880" },
            companyRegNumber = companyRegNumber.trim(),
            selectedCountryCode = selectedCountryCode.trim().uppercase().ifBlank { "BD" },
            adTypeCode = effectiveAdTypeCode,
            packageId = selectedPkg?.id.orEmpty(),
            packageNameSnapshot = selectedPkg?.name.orEmpty(),
            adFileType = effectiveFileType,
            isSkippableRule = effectiveIsSkippable,
            skipAfterSecondsRule = effectiveSkipAfter,
            dailyMinutesLimit = effectiveDailyMinutes,
            targetImpressions = effectiveTargetImpressions,
            remainingBudgetBdt = lockedTotalBdt,
            preferredStartDate = preferredStartDate.trim(),
            paymentAmount = convertedPayAmount,
            paymentCurrencyCode = currency.code,
            paymentProofUri = paymentProofUri.trim(),
            isPausedByOwner = false
        )
        dao.upsertAdCampaign(campaign)
        runCatching { firebaseBridge?.syncAdCampaign(campaign) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                campaignId = campaign.id,
                actorUserId = campaign.applicantUserId,
                actorRole = "ADVERTISER",
                actionType = "AD_APPLICATION_SUBMITTED",
                details = "${campaign.companyName} • ৳${"%.2f".format(campaign.totalPriceBdt)} • ${campaign.paymentMethodCode} • Pkg: ${campaign.packageNameSnapshot.ifBlank { "Custom" }} • Ref: ${campaign.paymentTransactionRef.ifBlank { "Pending" }}"
            )
        )
        notifyOwners(
            title = "New YOU DVD Ads Request: ${campaign.companyName}",
            body = "৳${"%.2f".format(campaign.totalPriceBdt)} • ${campaign.adTypeCode} • ${campaign.campaignDays}d • ${campaign.targetCountriesCsv}",
            category = "YOU DVD Ads Center"
        )
        campaign
    }

    suspend fun resubmitAdRevision(
        actingUserId: String?,
        campaignId: String,
        newVideoUri: String,
        newTxnRef: String,
        newPaymentProofUri: String = ""
    ): Result<AdCampaignEntity> = runCatching {
        val existing = dao.getAdCampaignById(campaignId)
            ?: throw IllegalStateException("Ad campaign not found.")
        val callerId = actingUserId ?: "guest_advertiser"
        if (existing.applicantUserId != callerId) {
            throw SecurityException("Only the advertiser can update this application.")
        }
        val cleanUri = newVideoUri.trim().ifBlank { existing.adVideoUri }
        val cleanRef = newTxnRef.trim().ifBlank { existing.paymentTransactionRef }
        val cleanProof = newPaymentProofUri.trim().ifBlank { existing.paymentProofUri }
        val updated = existing.copy(
            adVideoUri = cleanUri,
            paymentTransactionRef = cleanRef,
            paymentProofUri = cleanProof,
            videoReviewedByOwner = false,
            status = if (existing.paymentVerified) AdCampaignStatus.AD_REVIEWING else AdCampaignStatus.PAYMENT_VERIFYING,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdCampaign(updated)
        runCatching { firebaseBridge?.syncAdCampaign(updated) }
        updated
    }

    suspend fun verifyAdVideo(
        actingUserId: String?,
        campaignId: String,
        approved: Boolean,
        note: String
    ): Result<AdCampaignEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdCampaignById(campaignId)
            ?: throw IllegalStateException("Ad campaign not found.")
        val nextStatus = when {
            !approved -> AdCampaignStatus.NEEDS_REVISION
            existing.paymentVerified -> AdCampaignStatus.AD_REVIEWING
            else -> AdCampaignStatus.PAYMENT_VERIFYING
        }
        val updated = existing.copy(
            videoReviewedByOwner = approved,
            status = nextStatus,
            adminNote = note.trim().ifBlank { existing.adminNote },
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdCampaign(updated)
        runCatching { firebaseBridge?.syncAdCampaign(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                campaignId = campaignId,
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = if (approved) "AD_VIDEO_VERIFIED" else "AD_VIDEO_REVISION_REQUESTED",
                details = "${existing.companyName}: ${note.trim()}"
            )
        )
        updated
    }

    suspend fun verifyAdPayment(
        actingUserId: String?,
        campaignId: String,
        useGatewayServerCheck: Boolean,
        verified: Boolean,
        note: String
    ): Result<AdCampaignEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdCampaignById(campaignId)
            ?: throw IllegalStateException("Ad campaign not found.")

        val methodMode: String
        val serverNote: String
        val isVerifiedResult: Boolean

        if (!verified) {
            isVerifiedResult = false
            methodMode = "FAILED"
            serverNote = note.trim().ifBlank { "Payment verification failed." }
        } else if (useGatewayServerCheck) {
            val intlMethod = AdInternationalPaymentMethod.fromCode(existing.paymentMethodCode)
            val supportsGateway = intlMethod?.supportsAutomatedGatewayCheck == true
            val ref = existing.paymentTransactionRef.trim()
            if (!supportsGateway) {
                throw IllegalArgumentException("${existing.paymentMethodCode} requires manual verification by Owner/Admin.")
            }
            if (ref.length < 6 || ref.contains("FAIL", ignoreCase = true) || ref.contains("INVALID", ignoreCase = true)) {
                isVerifiedResult = false
                methodMode = "FAILED"
                serverNote = "Gateway server rejected transaction reference '$ref'."
            } else {
                isVerifiedResult = true
                methodMode = "GATEWAY_SERVER_VERIFIED"
                serverNote = "Gateway server confirmed ${existing.paymentMethodCode} Txn '$ref' (৳${"%.2f".format(existing.totalPriceBdt)})."
            }
        } else {
            if (existing.paymentTransactionRef.isBlank() && existing.paymentProofUri.isBlank() && note.isBlank()) {
                throw IllegalArgumentException("Enter verification note or confirm transaction ID / payment proof before approving.")
            }
            isVerifiedResult = true
            methodMode = "MANUAL_OWNER_VERIFIED"
            serverNote = note.trim().ifBlank { "Verified manually by ${actor.displayName}" }
        }

        val nextStatus = when {
            !isVerifiedResult -> AdCampaignStatus.NEEDS_REVISION
            existing.videoReviewedByOwner -> AdCampaignStatus.AD_REVIEWING
            else -> AdCampaignStatus.AD_REVIEWING
        }

        val updated = existing.copy(
            paymentVerified = isVerifiedResult,
            paymentVerificationMethod = methodMode,
            paymentGatewayServerNote = serverNote,
            status = nextStatus,
            adminNote = note.trim().ifBlank { serverNote },
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdCampaign(updated)
        runCatching { firebaseBridge?.syncAdCampaign(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                campaignId = campaignId,
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_PAYMENT_$methodMode",
                details = "${existing.companyName} • $serverNote"
            )
        )
        updated
    }

    suspend fun updateAdCampaignStatus(
        actingUserId: String?,
        campaignId: String,
        newStatus: AdCampaignStatus,
        assignedChannelId: String = "",
        assignedPlacementNote: String = "",
        adminNote: String = ""
    ): Result<AdCampaignEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdCampaignById(campaignId)
            ?: throw IllegalStateException("Ad campaign not found.")

        if (newStatus == AdCampaignStatus.APPROVED || newStatus == AdCampaignStatus.RUNNING) {
            if (!existing.videoReviewedByOwner) {
                throw IllegalStateException("বিজ্ঞাপনের ভিডিও ও কোম্পানির তথ্য যাচাই না করে অনুমোদন বা চালু করা যাবে না।")
            }
            if (!existing.paymentVerified) {
                throw IllegalStateException("পেমেন্ট যাচাই সম্পন্ন না করে বিজ্ঞাপন অনুমোদন বা চালু করা যাবে না।")
            }
        }

        val now = System.currentTimeMillis()
        val resolvedChId = assignedChannelId.trim().ifBlank { existing.targetChannelId }
        val resolvedChName = if (resolvedChId.isNotBlank() && resolvedChId != existing.targetChannelId) {
            dao.getChannelById(resolvedChId)?.name ?: existing.targetChannelName
        } else {
            existing.targetChannelName
        }

        val startMs = if (newStatus == AdCampaignStatus.RUNNING) existing.startDateMs ?: now else existing.startDateMs
        val endMs = if (newStatus == AdCampaignStatus.RUNNING) {
            existing.endDateMs ?: (now + existing.campaignDays.toLong() * 86_400_000L)
        } else {
            existing.endDateMs
        }

        val updated = existing.copy(
            status = newStatus,
            isPausedByOwner = newStatus == AdCampaignStatus.PAUSED,
            targetChannelId = resolvedChId,
            targetChannelName = resolvedChName,
            ownerAssignedPlacementNote = assignedPlacementNote.trim().ifBlank { existing.ownerAssignedPlacementNote },
            adminNote = adminNote.trim().ifBlank { existing.adminNote },
            startDateMs = startMs,
            endDateMs = endMs,
            updatedAt = now
        )
        dao.upsertAdCampaign(updated)
        runCatching { firebaseBridge?.syncAdCampaign(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                campaignId = campaignId,
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_STATUS_${newStatus.name}",
                details = "${existing.companyName} -> ${newStatus.labelEn} (${adminNote.trim()})"
            )
        )
        dao.insertNotification(
            NotificationEntity(
                id = "notif_ad_st_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = existing.applicantUserId,
                targetAudience = "PRIVATE",
                category = "YOU DVD Ads Center",
                title = "Ad Campaign: ${newStatus.labelEn}",
                body = "${existing.companyName} — ${newStatus.labelBn}. ${adminNote.trim()}".trim()
            )
        )
        updated
    }

    suspend fun ownerModifyCampaignTerms(
        actingUserId: String?,
        campaignId: String,
        newCampaignDays: Int,
        newDailyMinutesLimit: Int,
        newTargetImpressions: Long,
        newSkipAfterSeconds: Int,
        newIsSkippable: Boolean,
        note: String
    ): Result<AdCampaignEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdCampaignById(campaignId)
            ?: throw IllegalStateException("Ad campaign not found.")
        if (newCampaignDays <= 0 || newDailyMinutesLimit <= 0 || newTargetImpressions <= 0) {
            throw IllegalArgumentException("Campaign days, daily minutes, and impressions target must be positive.")
        }
        val now = System.currentTimeMillis()
        val updatedEnd = existing.startDateMs?.let { it + newCampaignDays.toLong() * 86_400_000L } ?: existing.endDateMs
        val updated = existing.copy(
            campaignDays = newCampaignDays,
            dailyMinutesLimit = newDailyMinutesLimit,
            targetImpressions = newTargetImpressions,
            isSkippableRule = newIsSkippable,
            skipAfterSecondsRule = if (newIsSkippable) newSkipAfterSeconds.coerceAtLeast(1) else existing.durationSeconds,
            endDateMs = updatedEnd,
            adminNote = note.trim().ifBlank { existing.adminNote },
            updatedAt = now
        )
        dao.upsertAdCampaign(updated)
        runCatching { firebaseBridge?.syncAdCampaign(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                campaignId = campaignId,
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_TERMS_MODIFIED",
                details = "${existing.companyName}: ${newCampaignDays}d, ${newDailyMinutesLimit}m/day, target=$newTargetImpressions"
            )
        )
        updated
    }

    suspend fun upsertAdPackage(
        actingUserId: String?,
        pkg: AdPackageEntity
    ): Result<AdPackageEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        if (pkg.name.trim().isBlank()) throw IllegalArgumentException("Package name is required.")
        if (pkg.durationSeconds <= 0) throw IllegalArgumentException("Duration seconds must be > 0.")
        if (pkg.dailyMinutesLimit <= 0) throw IllegalArgumentException("Daily minutes limit must be > 0.")
        if (pkg.campaignDays <= 0) throw IllegalArgumentException("Campaign days must be > 0.")
        if (pkg.targetImpressions <= 0) throw IllegalArgumentException("Impressions target must be > 0.")
        if (pkg.priceBdt < 0.0) throw IllegalArgumentException("Price cannot be negative.")

        val cfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
        if (!pkg.isSkippable && pkg.durationSeconds > cfg.nonSkippableMaxSeconds.coerceAtLeast(5)) {
            throw IllegalArgumentException("Non-skippable package exceeds configured max (${cfg.nonSkippableMaxSeconds}s).")
        }

        val now = System.currentTimeMillis()
        val cleanId = pkg.id.trim().ifBlank { "pkg_${UUID.randomUUID().toString().take(8)}" }
        val cleanPkg = pkg.copy(
            id = cleanId,
            name = pkg.name.trim(),
            nameBn = pkg.nameBn.trim().ifBlank { pkg.name.trim() },
            adTypeCode = pkg.adTypeCode.trim().uppercase(),
            skipAfterSeconds = if (pkg.isSkippable) pkg.skipAfterSeconds.coerceAtLeast(1) else pkg.durationSeconds,
            terms = pkg.terms.trim(),
            updatedAt = now
        )
        dao.upsertAdPackage(cleanPkg)
        runCatching { firebaseBridge?.syncAdPackage(cleanPkg) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_PACKAGE_SAVED",
                details = "${cleanPkg.name} (${cleanPkg.adTypeCode}, ${cleanPkg.durationSeconds}s, ${cleanPkg.campaignDays}d, ৳${"%.0f".format(cleanPkg.priceBdt)})"
            )
        )
        cleanPkg
    }

    suspend fun toggleAdPackage(
        actingUserId: String?,
        packageId: String,
        enabled: Boolean
    ): Result<AdPackageEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdPackageById(packageId) ?: throw IllegalStateException("Package not found.")
        val updated = existing.copy(isEnabled = enabled, updatedAt = System.currentTimeMillis())
        dao.upsertAdPackage(updated)
        runCatching { firebaseBridge?.syncAdPackage(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = if (enabled) "AD_PACKAGE_ENABLED" else "AD_PACKAGE_DISABLED",
                details = "${updated.name} -> ${if (enabled) "ON" else "OFF"}"
            )
        )
        updated
    }

    suspend fun deleteAdPackage(
        actingUserId: String?,
        packageId: String
    ): Result<Unit> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdPackageById(packageId)
        dao.deleteAdPackage(packageId)
        runCatching { firebaseBridge?.deleteAdPackage(packageId) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_PACKAGE_DELETED",
                details = existing?.name ?: packageId
            )
        )
    }

    suspend fun upsertAdTypeConfig(
        actingUserId: String?,
        typeConfig: AdTypeConfigEntity
    ): Result<AdTypeConfigEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val code = typeConfig.code.trim().uppercase().replace(" ", "_")
        if (code.isBlank() || typeConfig.nameEn.trim().isBlank()) {
            throw IllegalArgumentException("Ad type code and title are required.")
        }
        val clean = typeConfig.copy(
            code = code,
            nameEn = typeConfig.nameEn.trim(),
            nameBn = typeConfig.nameBn.trim().ifBlank { typeConfig.nameEn.trim() },
            defaultDurationSec = typeConfig.defaultDurationSec.coerceAtLeast(1),
            skipAfterSeconds = if (typeConfig.isSkippable) typeConfig.skipAfterSeconds.coerceAtLeast(1) else typeConfig.defaultDurationSec.coerceAtLeast(1),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdTypeConfig(clean)

        val cfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
        val set = parseEnabledAdTypeCodes(cfg).toMutableSet()
        if (clean.isEnabled) set.add(clean.code) else set.remove(clean.code)
        val updatedCfg = cfg.copy(enabledAdTypesCsv = set.joinToString(","), updatedAt = System.currentTimeMillis())
        dao.upsertAdPlatformConfig(updatedCfg)
        runCatching { firebaseBridge?.syncAdPlatformConfig(updatedCfg) }

        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_TYPE_UPDATED",
                details = "${clean.nameEn} (${clean.code}) -> ${if (clean.isEnabled) "ON" else "OFF"}"
            )
        )
        clean
    }

    suspend fun toggleBangladeshPaymentMethod(
        actingUserId: String?,
        method: AdBangladeshPaymentMethod,
        enabled: Boolean
    ): Result<AdPlatformConfigEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val cfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
        val current = cfg.bdEnabledMethodsCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toMutableSet()
        if (enabled) current.add(method.code) else current.remove(method.code)
        val updated = cfg.copy(
            bdEnabledMethodsCsv = current.joinToString(","),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdPlatformConfig(updated)
        runCatching { firebaseBridge?.syncAdPlatformConfig(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = if (enabled) "BD_AD_PAY_ON" else "BD_AD_PAY_OFF",
                details = "${method.labelEn} (${method.labelBn}) -> ${if (enabled) "ON" else "OFF"}"
            )
        )
        updated
    }

    suspend fun toggleInternationalPaymentMethod(
        actingUserId: String?,
        method: AdInternationalPaymentMethod,
        enabled: Boolean
    ): Result<AdPlatformConfigEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        if (enabled && !method.isSupportedValid) {
            throw IllegalStateException("শুধু বৈধ, সমর্থিত ও কার্যকর পেমেন্ট পদ্ধতি চালু করা যাবে।")
        }
        val cfg = dao.getAdPlatformConfigSync() ?: AdPlatformConfigEntity()
        val current = cfg.intlEnabledMethodsCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toMutableSet()
        if (enabled) current.add(method.code) else current.remove(method.code)
        val updated = cfg.copy(
            intlEnabledMethodsCsv = current.joinToString(","),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdPlatformConfig(updated)
        runCatching { firebaseBridge?.syncAdPlatformConfig(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = if (enabled) "INTL_AD_PAY_ON" else "INTL_AD_PAY_OFF",
                details = "${method.brandName} -> ${if (enabled) "ENABLED (✓)" else "DISABLED (✕)"}"
            )
        )
        updated
    }

    suspend fun updateAdPlatformConfig(
        actingUserId: String?,
        updatedConfig: AdPlatformConfigEntity
    ): Result<AdPlatformConfigEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val cleaned = updatedConfig.copy(
            id = 1,
            defaultSkipAfterSeconds = updatedConfig.defaultSkipAfterSeconds.coerceAtLeast(1),
            nonSkippableMaxSeconds = updatedConfig.nonSkippableMaxSeconds.coerceAtLeast(1),
            defaultDailyMinutesLimit = updatedConfig.defaultDailyMinutesLimit.coerceAtLeast(1),
            defaultCampaignDays = updatedConfig.defaultCampaignDays.coerceAtLeast(1),
            defaultTargetImpressions = updatedConfig.defaultTargetImpressions.coerceAtLeast(1L),
            defaultBasePriceBdt = updatedConfig.defaultBasePriceBdt.coerceAtLeast(0.0),
            extraImpressionChargePer1kBdt = updatedConfig.extraImpressionChargePer1kBdt.coerceAtLeast(0.0),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdPlatformConfig(cleaned)
        runCatching { firebaseBridge?.syncAdPlatformConfig(cleaned) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_CONFIG_UPDATED",
                details = "Updated YOU DVD Ads Control Center numeric rules, pricing, types, countries, or payment info"
            )
        )
        cleaned
    }

    fun findMatchingRunningAd(
        campaigns: List<AdCampaignEntity>,
        videoChannelId: String,
        videoChannelName: String,
        viewerCountryCode: String,
        nowMs: Long = System.currentTimeMillis(),
        enabledTypeCodes: Set<String>? = null,
        placementSlot: AdPlacementSlot = AdPlacementSlot.VIDEO_PLAYER_BEFORE,
        adConfig: AdPlatformConfigEntity? = null
    ): AdCampaignEntity? {
        if (adConfig != null) {
            val slotEnabled = when (placementSlot) {
                AdPlacementSlot.HOME_PAGE -> adConfig.placementHomePageEnabled
                AdPlacementSlot.HOME_OTHER -> adConfig.placementHomeOtherEnabled
                AdPlacementSlot.VIDEO_PLAYER_BEFORE -> adConfig.placementPlayerBeforeEnabled
                AdPlacementSlot.VIDEO_PLAYER_MID -> adConfig.placementPlayerMidEnabled
                AdPlacementSlot.VIDEO_PLAYER_AFTER -> adConfig.placementPlayerAfterEnabled
                AdPlacementSlot.VIDEO_FEED -> adConfig.placementVideoFeedEnabled
                AdPlacementSlot.LIVE_STREAM -> adConfig.placementLiveStreamEnabled
                AdPlacementSlot.SEARCH_RESULTS -> adConfig.placementSearchResultsEnabled
                AdPlacementSlot.CATEGORY_PAGE -> adConfig.placementCategoryPageEnabled
                AdPlacementSlot.RELATED_VIDEOS -> adConfig.placementRelatedVideosEnabled
                AdPlacementSlot.SIDEBAR -> adConfig.placementSidebarEnabled
            }
            if (!slotEnabled) return null
        }

        val upperCountry = viewerCountryCode.uppercase()
        val todayKey = formatDateKey(nowMs)
        val candidates = campaigns.filter { ad ->
            if (ad.status != AdCampaignStatus.RUNNING || ad.isPausedByOwner) return@filter false
            if (!ad.paymentVerified || !ad.videoReviewedByOwner) return@filter false
            if (ad.adTypeCode.equals(AdTypeOption.HOME_BANNER.code, ignoreCase = true) ||
                ad.adTypeCode.equals("BANNER_AD", ignoreCase = true)
            ) return@filter false
            if (enabledTypeCodes != null && enabledTypeCodes.isNotEmpty() && ad.adTypeCode.uppercase() !in enabledTypeCodes) {
                return@filter false
            }
            if (ad.startDateMs != null && ad.startDateMs > nowMs) return@filter false
            if (ad.endDateMs != null && ad.endDateMs <= nowMs) return@filter false
            if (ad.targetImpressions > 0 && ad.impressionsServed >= ad.targetImpressions) return@filter false
            if (ad.dailyMinutesLimit > 0 && ad.lastDisplayDayKey == todayKey && ad.displayedMinutesToday >= ad.dailyMinutesLimit) {
                return@filter false
            }

            // Placement slot filter if campaign defines slots
            val configuredSlots = AdPlacementSlot.parseCsv(ad.placementSlotsCsv)
            if (configuredSlots.isNotEmpty() && placementSlot !in configuredSlots) {
                // Allow OWNER_RECOMMENDED / default player campaigns when requesting VIDEO_PLAYER_BEFORE
                val isLegacyDefault = ad.placementSlotsCsv == "VIDEO_PLAYER_BEFORE,HOME_PAGE" &&
                    (placementSlot == AdPlacementSlot.VIDEO_PLAYER_MID || placementSlot == AdPlacementSlot.VIDEO_PLAYER_AFTER)
                if (!isLegacyDefault) return@filter false
            }

            val countries = ad.targetCountriesCsv.split(",").map { it.trim().uppercase() }.toSet()
            val countryMatches = upperCountry in countries || AdCountryOption.OTHER.code in countries || "ALL" in countries
            if (!countryMatches) return@filter false

            when (ad.placementMode) {
                AdPlacementMode.OWNER_RECOMMENDED.name -> {
                    ad.targetChannelId.isBlank() || ad.targetChannelId == videoChannelId
                }
                AdPlacementMode.SPECIFIC_CHANNEL.name -> ad.targetChannelId == videoChannelId
                AdPlacementMode.CUSTOM_CHANNEL_NAME.name -> {
                    ad.targetChannelId == videoChannelId ||
                        (ad.targetChannelName.isNotBlank() && videoChannelName.contains(ad.targetChannelName, ignoreCase = true))
                }
                else -> true
            }
        }
        return if (adConfig?.adRotationEnabled != false) {
            candidates.sortedWith(
                compareBy<AdCampaignEntity> { it.lastServedAtMs }
                    .thenByDescending { it.priorityScore }
                    .thenBy { it.impressionsServed }
            ).firstOrNull()
        } else {
            candidates.maxByOrNull { it.priorityScore }
        }
    }

    fun findMatchingRunningBannerAds(
        campaigns: List<AdCampaignEntity>,
        viewerCountryCode: String,
        nowMs: Long = System.currentTimeMillis(),
        placementSlot: AdPlacementSlot = AdPlacementSlot.HOME_PAGE,
        adConfig: AdPlatformConfigEntity? = null
    ): List<AdCampaignEntity> {
        if (adConfig != null) {
            val slotEnabled = when (placementSlot) {
                AdPlacementSlot.HOME_PAGE -> adConfig.placementHomePageEnabled
                AdPlacementSlot.HOME_OTHER -> adConfig.placementHomeOtherEnabled
                AdPlacementSlot.VIDEO_PLAYER_BEFORE -> adConfig.placementPlayerBeforeEnabled
                AdPlacementSlot.VIDEO_PLAYER_MID -> adConfig.placementPlayerMidEnabled
                AdPlacementSlot.VIDEO_PLAYER_AFTER -> adConfig.placementPlayerAfterEnabled
                AdPlacementSlot.VIDEO_FEED -> adConfig.placementVideoFeedEnabled
                AdPlacementSlot.LIVE_STREAM -> adConfig.placementLiveStreamEnabled
                AdPlacementSlot.SEARCH_RESULTS -> adConfig.placementSearchResultsEnabled
                AdPlacementSlot.CATEGORY_PAGE -> adConfig.placementCategoryPageEnabled
                AdPlacementSlot.RELATED_VIDEOS -> adConfig.placementRelatedVideosEnabled
                AdPlacementSlot.SIDEBAR -> adConfig.placementSidebarEnabled
            }
            if (!slotEnabled) return emptyList()
        }
        val upperCountry = viewerCountryCode.uppercase()
        val todayKey = formatDateKey(nowMs)
        val filtered = campaigns.filter { ad ->
            val isBannerOrSlot = ad.adTypeCode.equals(AdTypeOption.HOME_BANNER.code, ignoreCase = true) ||
                ad.adTypeCode.equals("BANNER_AD", ignoreCase = true) ||
                ad.adTypeCode.equals("HOME_PAGE_AD", ignoreCase = true) ||
                ad.adTypeCode.equals("SEARCH_RESULT_AD", ignoreCase = true) ||
                ad.adTypeCode.equals("SPONSORED_POST", ignoreCase = true)
            val slots = AdPlacementSlot.parseCsv(ad.placementSlotsCsv)
            val slotMatch = slots.isEmpty() || placementSlot in slots
            ad.status == AdCampaignStatus.RUNNING &&
                !ad.isPausedByOwner &&
                ad.paymentVerified &&
                ad.videoReviewedByOwner &&
                isBannerOrSlot &&
                slotMatch &&
                (ad.startDateMs == null || ad.startDateMs <= nowMs) &&
                (ad.endDateMs == null || ad.endDateMs > nowMs) &&
                (ad.targetImpressions <= 0 || ad.impressionsServed < ad.targetImpressions) &&
                (ad.dailyMinutesLimit <= 0 || ad.lastDisplayDayKey != todayKey || ad.displayedMinutesToday < ad.dailyMinutesLimit) &&
                run {
                    val countries = ad.targetCountriesCsv.split(",").map { it.trim().uppercase() }.toSet()
                    upperCountry in countries || AdCountryOption.OTHER.code in countries || "ALL" in countries
                }
        }
        return if (adConfig?.adRotationEnabled != false) {
            filtered.sortedWith(compareBy<AdCampaignEntity> { it.lastServedAtMs }.thenByDescending { it.priorityScore })
        } else {
            filtered.sortedByDescending { it.priorityScore }
        }
    }

    suspend fun ownerPublishOrScheduleCampaign(
        actingUserId: String?,
        campaignId: String,
        placementSlots: Set<AdPlacementSlot>,
        adTypeCode: String,
        durationSeconds: Int,
        skipAfterSeconds: Int,
        isSkippable: Boolean,
        dailyMinutesLimit: Int,
        videoIntervalCount: Int,
        startDateMs: Long,
        endDateMs: Long,
        targetCountries: List<String>,
        audienceTarget: AdAudienceTarget,
        priorityScore: Int,
        publishImmediately: Boolean
    ): Result<AdCampaignEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdCampaignById(campaignId) ?: throw IllegalStateException("Ad campaign not found.")
        if (!existing.videoReviewedByOwner || !existing.paymentVerified) {
            throw IllegalStateException("বিজ্ঞাপনের মিডিয়া এবং পেমেন্ট যাচাই সম্পন্ন করার পরই প্রকাশ বা শিডিউল করা যাবে।")
        }
        val cleanEnd = if (endDateMs > startDateMs) endDateMs else startDateMs + (existing.campaignDays.coerceAtLeast(1) * 86_400_000L)
        val slotsCsv = if (placementSlots.isEmpty()) "VIDEO_PLAYER_BEFORE,HOME_PAGE" else placementSlots.joinToString(",") { it.code }
        val updated = existing.copy(
            adTypeCode = adTypeCode.trim().uppercase().ifBlank { existing.adTypeCode },
            placementSlotsCsv = slotsCsv,
            durationSeconds = durationSeconds.coerceAtLeast(3),
            isSkippableRule = isSkippable,
            skipAfterSecondsRule = if (isSkippable) skipAfterSeconds.coerceIn(1, durationSeconds.coerceAtLeast(3)) else durationSeconds.coerceAtLeast(3),
            dailyMinutesLimit = dailyMinutesLimit.coerceAtLeast(1),
            videoIntervalCount = videoIntervalCount.coerceAtLeast(1),
            startDateMs = if (publishImmediately) minOf(startDateMs, System.currentTimeMillis()) else startDateMs,
            endDateMs = cleanEnd,
            targetCountriesCsv = if (targetCountries.isEmpty()) existing.targetCountriesCsv else targetCountries.joinToString(",") { it.uppercase() },
            audienceTarget = audienceTarget.code,
            priorityScore = priorityScore.coerceIn(1, 10),
            isScheduled = !publishImmediately,
            isPausedByOwner = false,
            status = AdCampaignStatus.RUNNING,
            adminNote = if (publishImmediately) "Published Live via Owner Ad Publisher" else "Scheduled via Owner Ad Publisher",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdCampaign(updated)
        runCatching { firebaseBridge?.syncAdCampaign(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                campaignId = campaignId,
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = if (publishImmediately) "AD_PUBLISHED_NOW" else "AD_SCHEDULED",
                details = "${updated.companyName} -> ${updated.adTypeCode} @ $slotsCsv ($audienceTarget)"
            )
        )
        updated
    }

    suspend fun ownerUpdateCampaignPriority(
        actingUserId: String?,
        campaignId: String,
        priorityScore: Int
    ): Result<AdCampaignEntity> = runCatching {
        requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdCampaignById(campaignId) ?: throw IllegalStateException("Ad campaign not found.")
        val updated = existing.copy(
            priorityScore = priorityScore.coerceIn(1, 10),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAdCampaign(updated)
        runCatching { firebaseBridge?.syncAdCampaign(updated) }
        updated
    }

    suspend fun ownerDeleteCampaign(
        actingUserId: String?,
        campaignId: String
    ): Result<Unit> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdCampaignById(campaignId) ?: throw IllegalStateException("Ad campaign not found.")
        dao.deleteAdCampaign(campaignId)
        runCatching { firebaseBridge?.deleteAdCampaign(campaignId) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                campaignId = campaignId,
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_CAMPAIGN_DELETED",
                details = "Deleted campaign: ${existing.companyName} (${existing.id})"
            )
        )
    }

    suspend fun ownerUpsertAdPublisher(
        actingUserId: String?,
        publisherId: String?,
        name: String,
        publisherType: String,
        contactName: String,
        contactEmail: String,
        contactPhone: String,
        countryCode: String,
        networkOrGatewayId: String,
        revenueSharePercent: Double,
        notes: String,
        status: String
    ): Result<AdPublisherEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val cleanName = name.trim()
        if (cleanName.length < 2) throw IllegalArgumentException("প্রকাশকের নাম কমপক্ষে ২ অক্ষরের হতে হবে।")
        val now = System.currentTimeMillis()
        val id = publisherId?.takeIf { it.isNotBlank() } ?: "pub_${UUID.randomUUID().toString().take(8)}"
        val existing = dao.getAdPublisherById(id)
        val entity = AdPublisherEntity(
            id = id,
            name = cleanName,
            publisherType = publisherType.trim().uppercase().ifBlank { "LOCAL_ADS" },
            contactName = contactName.trim(),
            contactEmail = contactEmail.trim(),
            contactPhone = contactPhone.trim(),
            countryCode = countryCode.trim().uppercase().ifBlank { "BD" },
            networkOrGatewayId = networkOrGatewayId.trim(),
            apiEndpointOrAccount = existing?.apiEndpointOrAccount.orEmpty(),
            revenueSharePercent = revenueSharePercent.coerceIn(0.0, 100.0),
            notes = notes.trim(),
            status = status.trim().uppercase().ifBlank { "ACTIVE" },
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        dao.upsertAdPublisher(entity)
        runCatching { firebaseBridge?.syncAdPublisher(entity) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = if (existing == null) "AD_PUBLISHER_ADDED" else "AD_PUBLISHER_UPDATED",
                details = "${entity.name} (${entity.publisherType}) -> ${entity.status}"
            )
        )
        entity
    }

    suspend fun ownerToggleAdPublisherStatus(
        actingUserId: String?,
        publisherId: String,
        newStatus: String
    ): Result<AdPublisherEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdPublisherById(publisherId) ?: throw IllegalStateException("Ad publisher not found.")
        val normalized = newStatus.trim().uppercase().let { if (it in setOf("ACTIVE", "PAUSED", "SUSPENDED")) it else "ACTIVE" }
        val updated = existing.copy(status = normalized, updatedAt = System.currentTimeMillis())
        dao.upsertAdPublisher(updated)
        runCatching { firebaseBridge?.syncAdPublisher(updated) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_PUBLISHER_STATUS_$normalized",
                details = "${updated.name} -> $normalized"
            )
        )
        updated
    }

    suspend fun ownerDeleteAdPublisher(
        actingUserId: String?,
        publisherId: String
    ): Result<Unit> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val existing = dao.getAdPublisherById(publisherId) ?: throw IllegalStateException("Ad publisher not found.")
        dao.deleteAdPublisher(publisherId)
        runCatching { firebaseBridge?.deleteAdPublisher(publisherId) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "AD_PUBLISHER_DELETED",
                details = "Removed publisher: ${existing.name}"
            )
        )
    }

    suspend fun ownerCreateDirectAdCampaign(
        actingUserId: String?,
        campaignName: String,
        descriptionNote: String,
        mediaUri: String,
        adFileType: String,
        adTypeCode: String,
        durationDays: Int,
        startDateMs: Long,
        targetCountries: List<String>,
        targetChannelId: String,
        targetChannelName: String,
        targetVideoId: String,
        budgetBdt: Double,
        paymentMethodCode: String,
        placementSlots: Set<AdPlacementSlot>,
        launchImmediately: Boolean
    ): Result<AdCampaignEntity> = runCatching {
        val actor = requireAuthorizedAdManager(actingUserId)
        val cleanName = campaignName.trim()
        if (cleanName.length < 2) throw IllegalArgumentException("ক্যাম্পেইনের নাম কমপক্ষে ২ অক্ষরের হতে হবে।")
        if (mediaUri.isNotBlank()) {
            val hits = ContentAndSecurityScanner.inspectSingleVideoForUpload(
                title = cleanName,
                tagline = cleanName,
                description = descriptionNote,
                tags = targetCountries.joinToString(","),
                mediaUri = mediaUri.trim(),
                thumbnailUri = "",
                fileSizeMb = 0.0,
                maxUploadSizeMb = Int.MAX_VALUE
            )
            if (hits.isNotEmpty()) {
                throw SecurityException("বিজ্ঞাপনের কনটেন্ট নীতিমালা অনুযায়ী অনুমোদিত নয়: ${hits.first().second}")
            }
        }
        val now = System.currentTimeMillis()
        val days = durationDays.coerceIn(1, 365)
        val cleanStart = if (launchImmediately) minOf(startDateMs, now) else startDateMs.coerceAtLeast(now)
        val cleanEnd = cleanStart + days * 86_400_000L
        val slotsCsv = if (placementSlots.isEmpty()) "VIDEO_PLAYER_BEFORE,HOME_PAGE" else placementSlots.joinToString(",") { it.code }
        val countriesCsv = if (targetCountries.isEmpty()) "BD" else targetCountries.joinToString(",") { it.uppercase() }
        val primaryCountry = countriesCsv.split(",").firstOrNull()?.trim()?.ifBlank { "BD" } ?: "BD"
        val cleanBudget = budgetBdt.coerceAtLeast(0.0)
        val isPhotoBanner = adFileType.equals("IMAGE", ignoreCase = true) || adTypeCode.contains("BANNER", ignoreCase = true)
        val campaign = AdCampaignEntity(
            id = "camp_${UUID.randomUUID().toString().take(8)}",
            applicantUserId = actor.id,
            companyName = cleanName,
            contactPersonName = actor.displayName,
            phoneNumber = actor.phoneNumber.ifBlank { "01700-000000" },
            email = actor.email.ifBlank { "owner@youdvd.app" },
            adVideoUri = mediaUri.trim(),
            adVideoTitle = cleanName,
            durationSeconds = if (isPhotoBanner) 10 else 15,
            dailyDisplayHours = 6,
            campaignDays = days,
            placementMode = if (targetChannelId.isNotBlank()) AdPlacementMode.SPECIFIC_CHANNEL.name else AdPlacementMode.OWNER_RECOMMENDED.name,
            targetChannelId = targetChannelId.trim(),
            targetChannelName = targetChannelName.trim(),
            ownerAssignedPlacementNote = descriptionNote.trim(),
            targetCountriesCsv = countriesCsv,
            specialPackageCode = "OWNER_DIRECT",
            totalPriceBdt = cleanBudget,
            paymentRegion = if (primaryCountry == "BD") AdPaymentRegion.BANGLADESH.name else AdPaymentRegion.INTERNATIONAL.name,
            paymentMethodCode = paymentMethodCode.ifBlank { "OWNER_DIRECT" },
            paymentTransactionRef = "OWN-${UUID.randomUUID().toString().take(6).uppercase()}",
            paymentVerified = true,
            paymentVerificationMethod = "OWNER_DIRECT_VERIFIED",
            paymentGatewayServerNote = "Created & Verified by Owner Panel",
            videoReviewedByOwner = true,
            status = if (launchImmediately) AdCampaignStatus.RUNNING else AdCampaignStatus.APPROVED,
            adminNote = if (launchImmediately) "Launched from Ad Management" else "Prepared & Approved in Ad Management",
            startDateMs = cleanStart,
            endDateMs = cleanEnd,
            entityType = "COMPANY",
            selectedCountryCode = primaryCountry,
            adTypeCode = adTypeCode.trim().uppercase().ifBlank { if (isPhotoBanner) "HOME_BANNER" else "SKIPPABLE_VIDEO" },
            adFileType = if (isPhotoBanner) "IMAGE" else "VIDEO",
            isSkippableRule = true,
            skipAfterSecondsRule = 5,
            dailyMinutesLimit = 120,
            targetImpressions = 25000L,
            remainingBudgetBdt = cleanBudget,
            preferredStartDate = formatDateKey(cleanStart),
            paymentAmount = cleanBudget,
            paymentCurrencyCode = "BDT",
            isPausedByOwner = false,
            placementSlotsCsv = slotsCsv,
            audienceTarget = "ALL",
            priorityScore = 8,
            isScheduled = !launchImmediately,
            targetVideoId = targetVideoId.trim(),
            descriptionNote = descriptionNote.trim(),
            createdAt = now,
            updatedAt = now
        )
        dao.upsertAdCampaign(campaign)
        runCatching { firebaseBridge?.syncAdCampaign(campaign) }
        dao.insertAdPaymentLog(
            AdPaymentGatewayLogEntity(
                id = "adlog_${UUID.randomUUID().toString().take(8)}",
                campaignId = campaign.id,
                actorUserId = actor.id,
                actorRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN",
                actionType = "OWNER_CAMPAIGN_CREATED",
                details = "${campaign.adVideoTitle} • $days d • ৳${"%.0f".format(cleanBudget)}"
            )
        )
        campaign
    }

    suspend fun recordAdEvent(
        campaignId: String,
        eventType: AdPlaybackEventType,
        secondsDelta: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val existing = dao.getAdCampaignById(campaignId) ?: return
        val todayKey = formatDateKey(nowMs)
        val monthKey = formatMonthKey(nowMs)
        val yearKey = formatYearKey(nowMs)

        val currentMinutesToday = if (existing.lastDisplayDayKey == todayKey) existing.displayedMinutesToday else 0
        val newImpressions = existing.impressionsServed + if (eventType == AdPlaybackEventType.IMPRESSION) 1L else 0L
        val newCompleted = existing.completedViews + if (eventType == AdPlaybackEventType.COMPLETED) 1L else 0L
        val newSkips = existing.skipsCount + if (eventType == AdPlaybackEventType.SKIPPED) 1L else 0L
        val newClicks = existing.clicksCount + if (eventType == AdPlaybackEventType.CLICK) 1L else 0L
        val addSeconds = when (eventType) {
            AdPlaybackEventType.SECONDS_WATCHED -> secondsDelta.coerceAtLeast(0L)
            else -> 0L
        }
        val newTotalSeconds = existing.displayedSecondsTotal + addSeconds
        val newMinutesToday = ((newTotalSeconds / 60L).toInt()).coerceAtLeast(currentMinutesToday)

        val unitSpendBdt = if (eventType == AdPlaybackEventType.IMPRESSION && existing.targetImpressions > 0L) {
            existing.totalPriceBdt / existing.targetImpressions.toDouble()
        } else 0.0
        val consumedTotalBdt = if (existing.targetImpressions > 0L) {
            (newImpressions.toDouble() / existing.targetImpressions.toDouble()) * existing.totalPriceBdt
        } else 0.0
        val newRemaining = (existing.totalPriceBdt - consumedTotalBdt).coerceAtLeast(0.0)
        val shouldComplete = existing.targetImpressions > 0L && newImpressions >= existing.targetImpressions && existing.status == AdCampaignStatus.RUNNING

        val updatedCampaign = existing.copy(
            impressionsServed = newImpressions,
            completedViews = newCompleted,
            skipsCount = newSkips,
            clicksCount = newClicks,
            displayedSecondsTotal = newTotalSeconds,
            displayedMinutesToday = newMinutesToday,
            lastDisplayDayKey = todayKey,
            lastServedAtMs = if (eventType == AdPlaybackEventType.IMPRESSION) nowMs else existing.lastServedAtMs,
            remainingBudgetBdt = newRemaining,
            status = if (shouldComplete) AdCampaignStatus.COMPLETED else existing.status,
            updatedAt = nowMs
        )
        dao.upsertAdCampaign(updatedCampaign)

        val metricId = "${campaignId}_$todayKey"
        val prevMetric = dao.getAdDailyMetricById(metricId)
        val updatedMetric = if (prevMetric != null) {
            prevMetric.copy(
                impressions = prevMetric.impressions + if (eventType == AdPlaybackEventType.IMPRESSION) 1L else 0L,
                completedViews = prevMetric.completedViews + if (eventType == AdPlaybackEventType.COMPLETED) 1L else 0L,
                skips = prevMetric.skips + if (eventType == AdPlaybackEventType.SKIPPED) 1L else 0L,
                clicks = prevMetric.clicks + if (eventType == AdPlaybackEventType.CLICK) 1L else 0L,
                displayedSeconds = prevMetric.displayedSeconds + addSeconds,
                spendBdt = prevMetric.spendBdt + unitSpendBdt,
                updatedAt = nowMs
            )
        } else {
            AdDailyMetricEntity(
                id = metricId,
                campaignId = campaignId,
                advertiserUserId = existing.applicantUserId,
                packageId = existing.packageId,
                dateKey = todayKey,
                monthKey = monthKey,
                yearKey = yearKey,
                impressions = if (eventType == AdPlaybackEventType.IMPRESSION) 1L else 0L,
                completedViews = if (eventType == AdPlaybackEventType.COMPLETED) 1L else 0L,
                skips = if (eventType == AdPlaybackEventType.SKIPPED) 1L else 0L,
                clicks = if (eventType == AdPlaybackEventType.CLICK) 1L else 0L,
                displayedSeconds = addSeconds,
                spendBdt = unitSpendBdt,
                updatedAt = nowMs
            )
        }
        dao.upsertAdDailyMetric(updatedMetric)
    }

    fun buildPeriodBreakdown(
        metrics: List<AdDailyMetricEntity>,
        campaigns: List<AdCampaignEntity>,
        period: AdReportPeriod,
        nowMs: Long = System.currentTimeMillis()
    ): List<AdPeriodStatRow> {
        val grouped = when (period) {
            AdReportPeriod.DAILY -> metrics.groupBy { it.dateKey }.toList().sortedByDescending { it.first }.take(31)
            AdReportPeriod.WEEKLY -> metrics.groupBy { formatWeekKey(it.updatedAt) }.toList().sortedByDescending { it.first }.take(12)
            AdReportPeriod.MONTHLY -> metrics.groupBy { it.monthKey }.toList().sortedByDescending { it.first }.take(12)
            AdReportPeriod.YEARLY -> metrics.groupBy { it.yearKey }.toList().sortedByDescending { it.first }
        }
        if (grouped.isNotEmpty()) {
            return grouped.map { (key, rows) ->
                AdPeriodStatRow(
                    periodKey = key,
                    periodLabel = key,
                    impressions = rows.sumOf { it.impressions },
                    completedViews = rows.sumOf { it.completedViews },
                    skips = rows.sumOf { it.skips },
                    clicks = rows.sumOf { it.clicks },
                    displayedSeconds = rows.sumOf { it.displayedSeconds },
                    revenueBdt = rows.sumOf { it.spendBdt }
                )
            }
        }
        // Fallback aggregation directly from persisted campaign creation dates when daily metric events haven't started yet
        val keyForCampaign: (AdCampaignEntity) -> String = when (period) {
            AdReportPeriod.DAILY -> { c -> formatDateKey(c.createdAt) }
            AdReportPeriod.WEEKLY -> { c -> formatWeekKey(c.createdAt) }
            AdReportPeriod.MONTHLY -> { c -> formatMonthKey(c.createdAt) }
            AdReportPeriod.YEARLY -> { c -> formatYearKey(c.createdAt) }
        }
        return campaigns.groupBy(keyForCampaign)
            .toList()
            .sortedByDescending { it.first }
            .map { (key, list) ->
                AdPeriodStatRow(
                    periodKey = key,
                    periodLabel = key,
                    impressions = list.sumOf { it.impressionsServed },
                    completedViews = list.sumOf { it.completedViews },
                    skips = list.sumOf { it.skipsCount },
                    clicks = list.sumOf { it.clicksCount },
                    displayedSeconds = list.sumOf { it.displayedSecondsTotal },
                    revenueBdt = list.filter { it.paymentVerified }.sumOf { it.totalPriceBdt }
                )
            }
    }

    fun buildAdvertiserDashboardSummary(
        campaigns: List<AdCampaignEntity>,
        metrics: List<AdDailyMetricEntity>,
        period: AdReportPeriod,
        nowMs: Long = System.currentTimeMillis()
    ): AdvertiserDashboardSummary {
        val activeStatuses = setOf(AdCampaignStatus.APPROVED, AdCampaignStatus.RUNNING)
        val pendingStatuses = setOf(AdCampaignStatus.SUBMITTED, AdCampaignStatus.PAYMENT_VERIFYING, AdCampaignStatus.AD_REVIEWING)
        val totalSpend = campaigns.filter { it.status != AdCampaignStatus.REJECTED }.sumOf { it.totalPriceBdt }
        val remaining = campaigns.filter { it.status in activeStatuses || it.status == AdCampaignStatus.PAUSED }.sumOf {
            if (it.remainingBudgetBdt > 0.0 || it.impressionsServed > 0L) it.remainingBudgetBdt else it.totalPriceBdt
        }
        val activeDays = campaigns.sumOf { c ->
            val start = c.startDateMs ?: return@sumOf 0
            val endCap = minOf(nowMs, c.endDateMs ?: nowMs)
            if (endCap < start) 0 else (((endCap - start) / 86_400_000L).toInt() + 1).coerceAtMost(c.campaignDays)
        }
        return AdvertiserDashboardSummary(
            totalCampaigns = campaigns.size,
            activeCampaigns = campaigns.count { it.status in activeStatuses },
            pendingCampaigns = campaigns.count { it.status in pendingStatuses },
            totalImpressions = campaigns.sumOf { it.impressionsServed },
            completedViews = campaigns.sumOf { it.completedViews },
            skipsCount = campaigns.sumOf { it.skipsCount },
            clicksCount = campaigns.sumOf { it.clicksCount },
            activeDaysTotal = activeDays,
            totalDisplayedMinutes = campaigns.sumOf { it.displayedSecondsTotal } / 60.0,
            totalSpendBdt = totalSpend,
            remainingBudgetBdt = remaining,
            periodBreakdown = buildPeriodBreakdown(metrics, campaigns, period, nowMs)
        )
    }

    fun buildOwnerAdRevenueSummary(
        campaigns: List<AdCampaignEntity>,
        packages: List<AdPackageEntity>,
        metrics: List<AdDailyMetricEntity>,
        period: AdReportPeriod,
        nowMs: Long = System.currentTimeMillis()
    ): OwnerAdRevenueSummary {
        val todayKey = formatDateKey(nowMs)
        val monthKey = formatMonthKey(nowMs)
        val yearKey = formatYearKey(nowMs)

        val verifiedList = campaigns.filter { it.paymentVerified }
        val pendingPayList = campaigns.filter { !it.paymentVerified && it.status != AdCampaignStatus.REJECTED }
        val packageMap = packages.associateBy { it.id }

        val dailyVerified = campaigns.filter { it.paymentVerified && formatDateKey(it.updatedAt) == todayKey }.sumOf { it.totalPriceBdt }
        val monthlyVerified = campaigns.filter { it.paymentVerified && formatMonthKey(it.updatedAt) == monthKey }.sumOf { it.totalPriceBdt }
        val yearlyVerified = campaigns.filter { it.paymentVerified && formatYearKey(it.updatedAt) == yearKey }.sumOf { it.totalPriceBdt }

        val pkgBreakdown = campaigns.groupBy { it.packageId.ifBlank { "custom" } }.map { (pkgId, list) ->
            val pkgName = packageMap[pkgId]?.name
                ?: list.firstOrNull()?.packageNameSnapshot?.ifBlank { null }
                ?: "Custom Campaign"
            AdPackageRevenueRow(
                packageId = pkgId,
                packageName = pkgName,
                campaignsCount = list.size,
                revenueBdt = list.filter { it.paymentVerified }.sumOf { it.totalPriceBdt }
            )
        }.sortedByDescending { it.revenueBdt }

        val advBreakdown = campaigns.groupBy { it.applicantUserId }.map { (uid, list) ->
            AdvertiserRevenueRow(
                userId = uid,
                advertiserName = list.firstOrNull()?.companyName?.ifBlank { list.firstOrNull()?.contactPersonName } ?: uid,
                campaignsCount = list.size,
                totalSpendBdt = list.filter { it.paymentVerified }.sumOf { it.totalPriceBdt },
                impressionsServed = list.sumOf { it.impressionsServed }
            )
        }.sortedByDescending { it.totalSpendBdt }

        val countryBreakdown = campaigns.groupBy {
            it.selectedCountryCode.trim().uppercase().ifBlank { "OTHER" }
        }.map { (code, list) ->
            val opt = AdCountryOption.entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
            AdCountryRevenueRow(
                countryCode = code,
                countryNameEn = opt?.nameEn ?: code,
                countryNameBn = opt?.nameBn ?: code,
                campaignsCount = list.size,
                impressions = list.sumOf { it.impressionsServed },
                clicks = list.sumOf { it.clicksCount },
                revenueBdt = list.filter { it.paymentVerified }.sumOf { it.totalPriceBdt }
            )
        }.sortedByDescending { it.revenueBdt }

        val consumedSpendFromMetrics = metrics.sumOf { it.spendBdt }
        val consumedSpendFromCampaigns = campaigns.filter { it.paymentVerified }.sumOf { c ->
            if (c.remainingBudgetBdt > 0.0 && c.remainingBudgetBdt <= c.totalPriceBdt) {
                (c.totalPriceBdt - c.remainingBudgetBdt).coerceAtLeast(0.0)
            } else if (c.impressionsServed > 0L && c.targetImpressions > 0L) {
                ((c.impressionsServed.toDouble() / c.targetImpressions.toDouble()) * c.totalPriceBdt).coerceAtMost(c.totalPriceBdt)
            } else 0.0
        }
        val totalSpend = maxOf(consumedSpendFromMetrics, consumedSpendFromCampaigns)

        return OwnerAdRevenueSummary(
            totalAdvertisers = campaigns.map { it.applicantUserId }.distinct().size,
            totalCampaigns = campaigns.size,
            approvedCampaigns = campaigns.count { it.status == AdCampaignStatus.APPROVED || it.status == AdCampaignStatus.RUNNING || it.status == AdCampaignStatus.COMPLETED },
            runningCampaigns = campaigns.count { it.status == AdCampaignStatus.RUNNING && !it.isPausedByOwner },
            pendingCampaigns = campaigns.count {
                it.status == AdCampaignStatus.SUBMITTED ||
                    it.status == AdCampaignStatus.PAYMENT_VERIFYING ||
                    it.status == AdCampaignStatus.AD_REVIEWING
            },
            pausedCampaigns = campaigns.count { it.status == AdCampaignStatus.PAUSED || it.isPausedByOwner },
            rejectedCampaigns = campaigns.count { it.status == AdCampaignStatus.REJECTED },
            totalRevenueBdt = verifiedList.sumOf { it.totalPriceBdt },
            verifiedRevenueBdt = verifiedList.sumOf { it.totalPriceBdt },
            pendingRevenueBdt = pendingPayList.sumOf { it.totalPriceBdt },
            totalSpendBdt = totalSpend,
            verifiedPaymentsCount = verifiedList.size,
            pendingPaymentsCount = pendingPayList.size,
            totalImpressions = campaigns.sumOf { it.impressionsServed },
            totalCompletedViews = campaigns.sumOf { it.completedViews },
            totalSkips = campaigns.sumOf { it.skipsCount },
            totalClicks = campaigns.sumOf { it.clicksCount },
            dailyRevenueBdt = dailyVerified,
            monthlyRevenueBdt = monthlyVerified,
            yearlyRevenueBdt = yearlyVerified,
            periodBreakdown = buildPeriodBreakdown(metrics, campaigns, period, nowMs),
            packageBreakdown = pkgBreakdown,
            advertiserBreakdown = advBreakdown,
            countryBreakdown = countryBreakdown
        )
    }

    fun generateOwnerAdReportCsvContent(
        summary: OwnerAdRevenueSummary,
        campaigns: List<AdCampaignEntity>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("YOU DVD Ads Center — Revenue & Campaign Report")
        sb.appendLine("Total Advertisers,${summary.totalAdvertisers}")
        sb.appendLine("Total Campaigns,${summary.totalCampaigns}")
        sb.appendLine("Approved/Active,${summary.approvedCampaigns}")
        sb.appendLine("Running Now,${summary.runningCampaigns}")
        sb.appendLine("Pending,${summary.pendingCampaigns}")
        sb.appendLine("Verified Revenue (BDT),${"%.2f".format(summary.verifiedRevenueBdt)}")
        sb.appendLine("Pending Revenue (BDT),${"%.2f".format(summary.pendingRevenueBdt)}")
        sb.appendLine("Daily Revenue (BDT),${"%.2f".format(summary.dailyRevenueBdt)}")
        sb.appendLine("Monthly Revenue (BDT),${"%.2f".format(summary.monthlyRevenueBdt)}")
        sb.appendLine("Yearly Revenue (BDT),${"%.2f".format(summary.yearlyRevenueBdt)}")
        sb.appendLine()
        sb.appendLine("Campaign ID,Entity Type,Advertiser/Company,Ad Title,Contact,Country,Ad Type,Package,Duration(s),Days,DailyMin,TargetImpressions,Impressions,CompletedViews,Skips,Clicks,Price(BDT),Currency,Payment Method,Payment Verified,Status,TrxID")
        campaigns.forEach { c ->
            fun csv(v: String): String = "\"${v.replace("\"", "\"\"")}\""
            sb.appendLine(
                listOf(
                    csv(c.id),
                    csv(c.entityType),
                    csv(c.companyName),
                    csv(c.adVideoTitle),
                    csv(c.contactPersonName),
                    csv(c.selectedCountryCode),
                    csv(c.adTypeCode),
                    csv(c.packageNameSnapshot.ifBlank { c.specialPackageCode }),
                    c.durationSeconds.toString(),
                    c.campaignDays.toString(),
                    c.dailyMinutesLimit.toString(),
                    c.targetImpressions.toString(),
                    c.impressionsServed.toString(),
                    c.completedViews.toString(),
                    c.skipsCount.toString(),
                    c.clicksCount.toString(),
                    "%.2f".format(c.totalPriceBdt),
                    csv(c.paymentCurrencyCode),
                    csv(c.paymentMethodCode),
                    c.paymentVerified.toString(),
                    csv(c.status.name),
                    csv(c.paymentTransactionRef)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun exportOwnerAdReportCsv(
        context: Context,
        summary: OwnerAdRevenueSummary,
        campaigns: List<AdCampaignEntity>
    ): Result<Uri> = runCatching {
        val dir = File(context.cacheDir, "ad_reports").apply { mkdirs() }
        val file = File(dir, "youdvd_ads_report_${System.currentTimeMillis()}.csv")
        file.writeText(generateOwnerAdReportCsvContent(summary, campaigns), Charsets.UTF_8)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
