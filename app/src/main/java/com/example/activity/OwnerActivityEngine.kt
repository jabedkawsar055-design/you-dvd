package com.example.activity

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.AppDeviceEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelVerificationEntity
import com.example.data.local.DeviceSessionEntity
import com.example.data.local.ImmutableAccountChannelBaselineEntity
import com.example.data.local.OwnerActivityEventEntity
import com.example.data.local.RecordChangeHistoryEntity
import com.example.data.local.SavedActivityReportEntity
import com.example.data.local.UserEntity
import com.example.localization.OwnerActivityStrings
import com.example.model.AppLanguage
import com.example.model.ChannelVerificationStatus
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object OwnerActivityEngine {

    private const val DAY_MS = 86_400_000L

    fun rangeCutoffMs(range: ActivityTimeRange, nowMs: Long): Long {
        return nowMs - range.days.toLong() * DAY_MS
    }

    fun detectDevicePlatformType(modelOrName: String, osVersion: String): DevicePlatformType {
        val combined = "$modelOrName $osVersion".lowercase(Locale.US)
        return when {
            combined.contains("android tv") || combined.contains("bravia") || combined.contains("shield tv") -> DevicePlatformType.ANDROID_TV
            combined.contains("iphone") || combined.contains("ipad") || combined.contains("ios") -> DevicePlatformType.IPHONE
            combined.contains("windows") -> DevicePlatformType.WINDOWS_PC
            combined.contains("mac") || combined.contains("darwin") -> DevicePlatformType.MAC
            combined.contains("android") -> DevicePlatformType.ANDROID_PHONE
            else -> DevicePlatformType.OTHER
        }
    }

    fun extractDialCode(phone: String): String {
        val clean = phone.trim()
        if (!clean.startsWith("+")) return ""
        val digitsAfterPlus = clean.drop(1).takeWhile { it.isDigit() }
        return when {
            digitsAfterPlus.startsWith("880") -> "+880"
            digitsAfterPlus.startsWith("966") -> "+966"
            digitsAfterPlus.startsWith("971") -> "+971"
            digitsAfterPlus.startsWith("974") -> "+974"
            digitsAfterPlus.startsWith("965") -> "+965"
            digitsAfterPlus.startsWith("968") -> "+968"
            digitsAfterPlus.startsWith("973") -> "+973"
            digitsAfterPlus.startsWith("91") -> "+91"
            digitsAfterPlus.startsWith("92") -> "+92"
            digitsAfterPlus.startsWith("60") -> "+60"
            digitsAfterPlus.startsWith("65") -> "+65"
            digitsAfterPlus.startsWith("44") -> "+44"
            digitsAfterPlus.startsWith("61") -> "+61"
            digitsAfterPlus.startsWith("81") -> "+81"
            digitsAfterPlus.startsWith("82") -> "+82"
            digitsAfterPlus.startsWith("1") -> "+1"
            digitsAfterPlus.length >= 2 -> "+${digitsAfterPlus.take(3)}"
            else -> ""
        }
    }

    fun resolveRegistrationMethod(user: UserEntity): RegistrationMethodKind {
        val provider = user.authProvider.uppercase(Locale.US)
        return when {
            provider.contains("OWNER") || provider.contains("SYSTEM") -> RegistrationMethodKind.SYSTEM
            provider.contains("GOOGLE") || user.googleAccountId.isNotBlank() -> RegistrationMethodKind.GOOGLE
            provider.contains("MOBILE") || user.phoneNumber.isNotBlank() -> RegistrationMethodKind.MOBILE
            else -> RegistrationMethodKind.SYSTEM
        }
    }

    fun buildDashboardState(
        users: List<UserEntity>,
        channels: List<ChannelEntity>,
        verifications: List<ChannelVerificationEntity>,
        appDevices: List<AppDeviceEntity>,
        deviceSessions: List<DeviceSessionEntity>,
        baselines: List<ImmutableAccountChannelBaselineEntity>,
        changeHistory: List<RecordChangeHistoryEntity>,
        activityEvents: List<OwnerActivityEventEntity>,
        savedReports: List<SavedActivityReportEntity>,
        selectedRange: ActivityTimeRange,
        nowMs: Long = System.currentTimeMillis()
    ): OwnerActivityDashboardState {
        val cutoffMs = rangeCutoffMs(selectedRange, nowMs)
        val verByChannel = verifications.associateBy { it.channelId }
        val channelByOwner = channels.groupBy { it.ownerUserId }.mapValues { (_, list) ->
            list.maxByOrNull { it.createdAt }
        }
        val userById = users.associateBy { it.id }
        val appDeviceById = appDevices.associateBy { it.deviceId }

        // Merge DeviceSessions + fallback AppDevice entries that don't yet have a DeviceSessionEntity
        val mergedSessions = mergeDeviceSessions(
            appDevices = appDevices,
            sessions = deviceSessions,
            userById = userById,
            channelByOwner = channelByOwner
        )
        val sessionsByUser = mergedSessions.groupBy { it.userId }
        val signInEventsByUser = activityEvents
            .filter { it.eventType == "SIGN_IN" }
            .groupBy { it.userId }

        val accountRows = users.distinctBy { it.id }.map { user ->
            val ch = channelByOwner[user.id]
            val ver = ch?.let { verByChannel[it.id] }
            val userSessions = sessionsByUser[user.id].orEmpty()
            val lastSignIn = listOfNotNull(
                signInEventsByUser[user.id]?.maxOfOrNull { it.timestampMs },
                userSessions.maxOfOrNull { it.lastSignInAtMs },
                user.createdAt
            ).maxOrNull() ?: user.createdAt

            val country = ver?.countryName?.ifBlank { ch.location }
                ?: ch?.location?.takeIf { it.isNotBlank() }
                ?: countryFromDialCode(extractDialCode(user.phoneNumber))

            val deviceNames = userSessions.map { row ->
                if (row.deviceModel.isNotBlank()) "${row.deviceModel} (${row.osVersion})" else row.deviceId
            }.distinct()

            val isAccountActive = !user.isBlocked

            AccountActivityRow(
                userId = user.id,
                fullName = user.displayName,
                registrationMethod = resolveRegistrationMethod(user),
                authProviderRaw = user.authProvider,
                countryDialCode = extractDialCode(user.phoneNumber),
                registeredMobile = user.phoneNumber,
                email = user.email,
                googleAccountId = user.googleAccountId,
                countryName = country,
                createdAtMs = user.createdAt,
                isActiveAccount = isAccountActive,
                isBlocked = user.isBlocked,
                isAppOwner = user.isAppOwner,
                isAdmin = user.isAdmin,
                associatedDevices = deviceNames,
                hasChannel = ch != null,
                channelId = ch?.id.orEmpty(),
                channelName = ch?.name.orEmpty(),
                lastSignInAtMs = lastSignIn
            )
        }.sortedByDescending { it.createdAtMs }

        val channelRows = channels.distinctBy { it.id }.map { ch ->
            val owner = userById[ch.ownerUserId]
            val ver = verByChannel[ch.id]
            val country = ver?.countryName?.ifBlank { ch.location }?.trim()
                ?: ch.location.trim()
            val division = ver?.divisionOrState?.trim().orEmpty()
            val city = ver?.districtOrCity?.trim().orEmpty()
            val thana = ver?.thanaOrLocalArea?.trim().orEmpty()
            val village = ver?.villageStreetAddress?.trim().orEmpty()
            val fullAddress = listOfNotNull(
                village.takeIf { it.isNotBlank() },
                thana.takeIf { it.isNotBlank() },
                ver?.postOffice?.trim()?.takeIf { it.isNotBlank() },
                ver?.postalCode?.trim()?.takeIf { it.isNotBlank() },
                city.takeIf { it.isNotBlank() },
                division.takeIf { it.isNotBlank() },
                ver?.divisionCity?.trim()?.takeIf { it.isNotBlank() && division.isBlank() && city.isBlank() },
                ver?.thanaPostVillage?.trim()?.takeIf { it.isNotBlank() && thana.isBlank() && village.isBlank() },
                country.takeIf { it.isNotBlank() },
                ver?.fullBiodata?.trim()?.takeIf { it.isNotBlank() }
            ).distinct().joinToString(", ")

            val verified = ch.isVerified ||
                ch.verificationStatus == ChannelVerificationStatus.VERIFIED ||
                ver?.status == ChannelVerificationStatus.VERIFIED

            val effectiveStatus = when {
                verified -> ChannelVerificationStatus.VERIFIED
                ver != null -> ver.status
                else -> ch.verificationStatus
            }

            ChannelActivityRow(
                channelId = ch.id,
                channelName = ch.name,
                channelHandle = ch.handle,
                ownerUserId = ch.ownerUserId,
                ownerName = ver?.ownerFullName?.ifBlank { owner?.displayName.orEmpty() }
                    ?: owner?.displayName.orEmpty(),
                registeredMobile = ch.phone.ifBlank { owner?.phoneNumber.orEmpty() }
                    .ifBlank { ver?.mobileNumber.orEmpty() },
                email = ch.email.ifBlank { owner?.email.orEmpty() }
                    .ifBlank { ver?.emailAddress.orEmpty() },
                country = country,
                division = division,
                city = city,
                thana = thana,
                villageArea = village,
                fullAddress = fullAddress,
                createdAtMs = ch.createdAt,
                isVerified = verified,
                isApproved = ch.isApproved,
                verificationStatus = effectiveStatus,
                category = ch.category,
                channelType = ch.channelType,
                kycSubmitted = ver != null && effectiveStatus != ChannelVerificationStatus.NOT_SUBMITTED,
                kycDocumentType = ver?.documentType.orEmpty(),
                kycNationality = ver?.nationality.orEmpty(),
                kycDateOfBirth = ver?.dateOfBirth.orEmpty(),
                kycGender = ver?.gender.orEmpty()
            )
        }.sortedByDescending { it.createdAtMs }

        val activeDeviceIdsOverall = buildSet {
            appDevices.filter { it.isActive }.forEach { add(it.deviceId) }
            mergedSessions.filter { it.isSessionActive && it.isDeviceGloballyActive }.forEach { add(it.deviceId) }
        }

        // Strict deduplication: New registrations = distinct accounts created inside window (repeat sign-ins NEVER count)
        val newRegsInPeriod = accountRows.filter { it.createdAtMs in cutoffMs..nowMs }
        val newChannelsInPeriod = channelRows.filter { it.createdAtMs in cutoffMs..nowMs }

        val verifiedChannelsInPeriodCount = channelRows.count { row ->
            val ver = verByChannel[row.channelId]
            val verifiedTimestamp = ver?.reviewedAt ?: row.createdAtMs
            row.isVerified && verifiedTimestamp in cutoffMs..nowMs
        }

        val signInsInWindow = activityEvents.count { evt ->
            evt.eventType == "SIGN_IN" && evt.timestampMs in cutoffMs..nowMs
        }

        val activeUsersInWindow = buildSet {
            accountRows.filter { !it.isBlocked && it.createdAtMs in cutoffMs..nowMs }.forEach { add(it.userId) }
            activityEvents
                .filter { it.eventType == "SIGN_IN" && it.timestampMs in cutoffMs..nowMs && it.userId.isNotBlank() }
                .forEach { evt ->
                    if (userById[evt.userId]?.isBlocked != true) add(evt.userId)
                }
            mergedSessions
                .filter { it.isSessionActive && it.isDeviceGloballyActive && it.lastActiveAtMs in cutoffMs..nowMs }
                .forEach { sess ->
                    if (userById[sess.userId]?.isBlocked != true) add(sess.userId)
                }
        }

        val activeDevicesInWindow = buildSet {
            mergedSessions
                .filter { it.isSessionActive && it.isDeviceGloballyActive && it.lastActiveAtMs in cutoffMs..nowMs }
                .forEach { add(it.deviceId) }
            appDevices
                .filter { it.isActive && it.lastActiveAt in cutoffMs..nowMs }
                .forEach { add(it.deviceId) }
        }

        val periodSummary = PeriodMetricsSummary(
            range = selectedRange,
            newRegistrations = newRegsInPeriod.size,
            mobileRegistrations = newRegsInPeriod.count { it.registrationMethod == RegistrationMethodKind.MOBILE },
            googleRegistrations = newRegsInPeriod.count { it.registrationMethod == RegistrationMethodKind.GOOGLE },
            newChannels = newChannelsInPeriod.size,
            verifiedChannelsInPeriod = verifiedChannelsInPeriodCount,
            activeAccountsInPeriod = activeUsersInWindow.size,
            activeDevicesInPeriod = activeDevicesInWindow.size,
            totalSignIns = signInsInWindow
        )

        return OwnerActivityDashboardState(
            selectedRange = selectedRange,
            totalAccounts = accountRows.size,
            activeAccounts = accountRows.count { it.isActiveAccount },
            totalChannels = channelRows.size,
            verifiedChannels = channelRows.count { it.isVerified },
            activeDevices = activeDeviceIdsOverall.size,
            periodMetrics = periodSummary,
            accounts = accountRows,
            newRegistrationsInPeriod = newRegsInPeriod,
            channels = channelRows,
            channelsInPeriod = newChannelsInPeriod,
            deviceSessions = mergedSessions.sortedByDescending { it.lastActiveAtMs },
            baselines = baselines.sortedByDescending { it.capturedAtMs },
            changeHistory = changeHistory.sortedByDescending { it.changedAtMs },
            activityEvents = activityEvents.sortedByDescending { it.timestampMs },
            savedReports = savedReports.sortedByDescending { it.createdAtMs },
            generatedAtMs = nowMs
        )
    }

    private fun mergeDeviceSessions(
        appDevices: List<AppDeviceEntity>,
        sessions: List<DeviceSessionEntity>,
        userById: Map<String, UserEntity>,
        channelByOwner: Map<String, ChannelEntity?>
    ): List<DeviceSessionRow> {
        val appDeviceMap = appDevices.associateBy { it.deviceId }
        val result = mutableListOf<DeviceSessionRow>()
        val coveredKeys = HashSet<String>()

        sessions.forEach { sess ->
            val parent = appDeviceMap[sess.deviceId]
            val user = userById[sess.userId]
            val ch = if (sess.channelId.isNotBlank()) null else channelByOwner[sess.userId]
            val globallyActive = parent?.isActive ?: true
            coveredKeys.add(sess.sessionId)
            result += DeviceSessionRow(
                sessionId = sess.sessionId,
                deviceId = sess.deviceId,
                deviceType = DevicePlatformType.fromCode(sess.deviceType),
                deviceModel = sess.deviceModel.ifBlank { parent?.deviceName.orEmpty() },
                osVersion = sess.osVersion.ifBlank { parent?.osVersion.orEmpty() },
                userId = sess.userId,
                userName = user?.displayName?.ifBlank { sess.userName } ?: sess.userName,
                channelId = sess.channelId.ifBlank { ch?.id.orEmpty() },
                channelName = sess.channelName.ifBlank { ch?.name.orEmpty() },
                lastSignInAtMs = sess.lastSignInAtMs,
                lastActiveAtMs = sess.lastActiveAtMs,
                isSessionActive = sess.isSessionActive && globallyActive,
                isDeviceGloballyActive = globallyActive,
                endedByOwnerAtMs = sess.endedByOwnerAtMs
            )
        }

        appDevices.forEach { dev ->
            val uid = dev.activeUserId?.takeIf { it.isNotBlank() } ?: "guest_device_${dev.deviceId}"
            val sessionKey = "${dev.deviceId}__${uid}"
            if (sessionKey !in coveredKeys) {
                val user = dev.activeUserId?.let { userById[it] }
                val ch = dev.activeUserId?.let { channelByOwner[it] }
                result += DeviceSessionRow(
                    sessionId = sessionKey,
                    deviceId = dev.deviceId,
                    deviceType = detectDevicePlatformType(dev.deviceName, dev.osVersion),
                    deviceModel = dev.deviceName,
                    osVersion = dev.osVersion,
                    userId = uid,
                    userName = user?.displayName?.ifBlank { dev.activeUserName } ?: dev.activeUserName,
                    channelId = ch?.id.orEmpty(),
                    channelName = ch?.name.orEmpty(),
                    lastSignInAtMs = dev.firstSeenAt,
                    lastActiveAtMs = dev.lastActiveAt,
                    isSessionActive = dev.isActive,
                    isDeviceGloballyActive = dev.isActive,
                    endedByOwnerAtMs = 0L
                )
            }
        }
        return result
    }

    fun filterChannels(
        channels: List<ChannelActivityRow>,
        query: String,
        rangeFilter: ActivityTimeRange? = null,
        nowMs: Long = System.currentTimeMillis()
    ): List<ChannelActivityRow> {
        val trimmed = query.trim().lowercase(Locale.US)
        val cutoff = rangeFilter?.let { rangeCutoffMs(it, nowMs) }
        return channels.filter { ch ->
            val matchesTime = cutoff == null || ch.createdAtMs in cutoff..nowMs
            val matchesQuery = if (trimmed.isBlank()) {
                true
            } else {
                ch.channelName.lowercase(Locale.US).contains(trimmed) ||
                    ch.channelId.lowercase(Locale.US).contains(trimmed) ||
                    ch.ownerName.lowercase(Locale.US).contains(trimmed) ||
                    ch.ownerUserId.lowercase(Locale.US).contains(trimmed) ||
                    ch.registeredMobile.lowercase(Locale.US).contains(trimmed) ||
                    ch.country.lowercase(Locale.US).contains(trimmed) ||
                    ch.city.lowercase(Locale.US).contains(trimmed)
            }
            matchesTime && matchesQuery
        }
    }

    fun filterActivityEvents(
        events: List<OwnerActivityEventEntity>,
        query: String,
        dateFilterYyyyMmDd: String = "",
        rangeFilter: ActivityTimeRange? = null,
        nowMs: Long = System.currentTimeMillis()
    ): List<OwnerActivityEventEntity> {
        val q = query.trim().lowercase(Locale.US)
        val dFilter = dateFilterYyyyMmDd.trim()
        val cutoff = rangeFilter?.let { rangeCutoffMs(it, nowMs) }
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
        return events.filter { evt ->
            val matchesWindow = cutoff == null || evt.timestampMs in cutoff..nowMs
            val dayStr = dayFmt.format(Date(evt.timestampMs))
            val timeStr = timeFmt.format(Date(evt.timestampMs))
            val matchesDate = dFilter.isBlank() || dayStr.contains(dFilter)
            val matchesQuery = if (q.isBlank()) {
                true
            } else {
                evt.userId.lowercase(Locale.US).contains(q) ||
                    evt.channelId.lowercase(Locale.US).contains(q) ||
                    evt.userName.lowercase(Locale.US).contains(q) ||
                    evt.channelName.lowercase(Locale.US).contains(q) ||
                    evt.titleBn.lowercase(Locale.US).contains(q) ||
                    evt.titleEn.lowercase(Locale.US).contains(q) ||
                    evt.detailsBn.lowercase(Locale.US).contains(q) ||
                    evt.detailsEn.lowercase(Locale.US).contains(q) ||
                    dayStr.contains(q) ||
                    timeStr.contains(q)
            }
            matchesWindow && matchesDate && matchesQuery
        }
    }

    fun buildReportCsv(
        state: OwnerActivityDashboardState,
        range: ActivityTimeRange,
        language: AppLanguage
    ): String {
        val strings = OwnerActivityStrings.forLanguage(language)
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val cutoff = rangeCutoffMs(range, state.generatedAtMs)
        val sb = StringBuilder()

        sb.appendLine("YOU DVD - ${strings.sectionTitle}")
        sb.appendLine("${strings.reportPeriodLabel},${csvEscape(strings.rangeLabel(range))}")
        sb.appendLine("${strings.generatedAtLabel},${csvEscape(fmt.format(Date(state.generatedAtMs)))}")
        sb.appendLine()
        sb.appendLine("${strings.kpiSummaryHeader},${strings.valueLabel}")
        sb.appendLine("${csvEscape(strings.totalAccounts)},${state.totalAccounts}")
        sb.appendLine("${csvEscape(strings.activeAccounts)},${state.activeAccounts}")
        sb.appendLine("${csvEscape(strings.totalChannels)},${state.totalChannels}")
        sb.appendLine("${csvEscape(strings.verifiedChannels)},${state.verifiedChannels}")
        sb.appendLine("${csvEscape(strings.activeDevices)},${state.activeDevices}")
        sb.appendLine("${csvEscape(strings.newRegistrations)},${state.periodMetrics.newRegistrations}")
        sb.appendLine("${csvEscape(strings.mobileRegistrations)},${state.periodMetrics.mobileRegistrations}")
        sb.appendLine("${csvEscape(strings.googleRegistrations)},${state.periodMetrics.googleRegistrations}")
        sb.appendLine("${csvEscape(strings.newChannels)},${state.periodMetrics.newChannels}")
        sb.appendLine("${csvEscape(strings.totalSignIns)},${state.periodMetrics.totalSignIns}")
        sb.appendLine()

        // Accounts table (NEVER exports PIN/OTP/password hash)
        sb.appendLine("${strings.accountIdLabel},${strings.fullNameLabel},${strings.regMethodLabel},${strings.dialCodeLabel},${strings.mobileNumberLabel},${strings.googleIdentityLabel},${strings.countryLabel},${strings.statusLabel},${strings.createdDateLabel}")
        state.accounts.filter { it.createdAtMs in cutoff..state.generatedAtMs }.forEach { acc ->
            val methodStr = when (acc.registrationMethod) {
                RegistrationMethodKind.MOBILE -> strings.methodMobile
                RegistrationMethodKind.GOOGLE -> strings.methodGoogle
                RegistrationMethodKind.SYSTEM -> strings.methodSystem
            }
            val statusStr = if (acc.isBlocked) strings.statusSuspended else strings.statusActive
            sb.appendLine(
                listOf(
                    acc.userId,
                    acc.fullName,
                    methodStr,
                    acc.countryDialCode,
                    acc.registeredMobile,
                    acc.googleAccountId.ifBlank { acc.email },
                    acc.countryName,
                    statusStr,
                    fmt.format(Date(acc.createdAtMs))
                ).joinToString(",") { csvEscape(it) }
            )
        }
        sb.appendLine()

        // Channels table
        sb.appendLine("${strings.channelIdLabel},${strings.channelNameLabel},${strings.ownerNameLabel},${strings.ownerIdLabel},${strings.mobileNumberLabel},${strings.emailLabel},${strings.countryLabel},${strings.addressLabel},${strings.verificationStatusLabel},${strings.createdDateLabel}")
        state.channels.filter { it.createdAtMs in cutoff..state.generatedAtMs }.forEach { ch ->
            val verLabel = if (ch.isVerified) strings.yesLabel else strings.noLabel
            sb.appendLine(
                listOf(
                    ch.channelId,
                    ch.channelName,
                    ch.ownerName,
                    ch.ownerUserId,
                    ch.registeredMobile,
                    ch.email,
                    ch.country,
                    ch.fullAddress,
                    verLabel,
                    fmt.format(Date(ch.createdAtMs))
                ).joinToString(",") { csvEscape(it) }
            )
        }
        sb.appendLine()

        // Device Sessions table
        sb.appendLine("${strings.deviceTypeLabel},${strings.deviceModelLabel},${strings.osLabel},${strings.accountIdLabel},${strings.fullNameLabel},${strings.channelIdLabel},${strings.lastSignInLabel},${strings.lastActiveLabel},${strings.statusLabel}")
        state.deviceSessions.forEach { dev ->
            val statusLabel = if (dev.isSessionActive) strings.statusActive else strings.statusInactive
            sb.appendLine(
                listOf(
                    strings.deviceTypeName(dev.deviceType),
                    dev.deviceModel,
                    dev.osVersion,
                    dev.userId,
                    dev.userName,
                    dev.channelId,
                    fmt.format(Date(dev.lastSignInAtMs)),
                    fmt.format(Date(dev.lastActiveAtMs)),
                    statusLabel
                ).joinToString(",") { csvEscape(it) }
            )
        }
        sb.appendLine()

        // Activity History table
        sb.appendLine("${strings.dateTimeLabel},${strings.eventTypeLabel},${strings.accountIdLabel},${strings.channelIdLabel},${strings.detailsLabel}")
        state.activityEvents.filter { it.timestampMs in cutoff..state.generatedAtMs }.take(200).forEach { evt ->
            val title = if (language == AppLanguage.BENGALI) evt.titleBn else evt.titleEn
            val detail = if (language == AppLanguage.BENGALI) evt.detailsBn else evt.detailsEn
            sb.appendLine(
                listOf(
                    fmt.format(Date(evt.timestampMs)),
                    evt.eventType,
                    evt.userId,
                    evt.channelId,
                    "$title - $detail"
                ).joinToString(",") { csvEscape(it) }
            )
        }
        return sb.toString()
    }

    fun generateAndPersistReportFiles(
        context: Context,
        state: OwnerActivityDashboardState,
        range: ActivityTimeRange,
        format: ReportFormatOption,
        language: AppLanguage,
        ownerUserId: String
    ): SavedActivityReportEntity {
        val reportsDir = File(context.filesDir, "activity_reports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(state.generatedAtMs))
        val strings = OwnerActivityStrings.forLanguage(language)
        val stringsBn = OwnerActivityStrings.forLanguage(AppLanguage.BENGALI)
        val stringsEn = OwnerActivityStrings.forLanguage(AppLanguage.ENGLISH)

        var csvPath = ""
        var pdfPath = ""

        if (format == ReportFormatOption.CSV || format == ReportFormatOption.BOTH) {
            val csvFile = File(reportsDir, "youdvd_activity_${range.code.lowercase(Locale.US)}_$stamp.csv")
            csvFile.writeText(buildReportCsv(state, range, language), Charsets.UTF_8)
            csvPath = csvFile.absolutePath
        }

        if (format == ReportFormatOption.PDF || format == ReportFormatOption.BOTH) {
            val pdfFile = File(reportsDir, "youdvd_activity_${range.code.lowercase(Locale.US)}_$stamp.pdf")
            writePdfReport(pdfFile, state, range, strings)
            pdfPath = pdfFile.absolutePath
        }

        val summaryBn = "${stringsBn.rangeLabel(range)} | ${stringsBn.totalAccounts}: ${state.totalAccounts}, ${stringsBn.newRegistrations}: ${state.periodMetrics.newRegistrations}, ${stringsBn.newChannels}: ${state.periodMetrics.newChannels}, ${stringsBn.activeDevices}: ${state.activeDevices}, ${stringsBn.totalSignIns}: ${state.periodMetrics.totalSignIns}"
        val summaryEn = "${stringsEn.rangeLabel(range)} | ${stringsEn.totalAccounts}: ${state.totalAccounts}, ${stringsEn.newRegistrations}: ${state.periodMetrics.newRegistrations}, ${stringsEn.newChannels}: ${state.periodMetrics.newChannels}, ${stringsEn.activeDevices}: ${state.activeDevices}, ${stringsEn.totalSignIns}: ${state.periodMetrics.totalSignIns}"

        return SavedActivityReportEntity(
            reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            rangeCode = range.code,
            formatCode = format.code,
            languageCode = if (language == AppLanguage.BENGALI) "bn" else "en",
            pdfFilePath = pdfPath,
            csvFilePath = csvPath,
            totalAccountsSnapshot = state.totalAccounts,
            activeAccountsSnapshot = state.activeAccounts,
            totalChannelsSnapshot = state.totalChannels,
            verifiedChannelsSnapshot = state.verifiedChannels,
            activeDevicesSnapshot = state.activeDevices,
            newRegistrationsSnapshot = state.periodMetrics.newRegistrations,
            newChannelsSnapshot = state.periodMetrics.newChannels,
            totalSignInsSnapshot = state.periodMetrics.totalSignIns,
            summaryTextBn = summaryBn,
            summaryTextEn = summaryEn,
            generatedByOwnerId = ownerUserId,
            createdAtMs = state.generatedAtMs
        )
    }

    fun getShareUriForFile(context: Context, filePath: String): Uri? {
        if (filePath.isBlank()) return null
        val file = File(filePath)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    private fun writePdfReport(
        outputFile: File,
        state: OwnerActivityDashboardState,
        range: ActivityTimeRange,
        strings: OwnerActivityStrings
    ) {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val lines = buildList {
            add("YOU DVD - ${strings.sectionTitle}")
            add("${strings.reportPeriodLabel}: ${strings.rangeLabel(range)}")
            add("${strings.generatedAtLabel}: ${fmt.format(Date(state.generatedAtMs))}")
            add("------------------------------------------------------------")
            add("${strings.totalAccounts}: ${state.totalAccounts} | ${strings.activeAccounts}: ${state.activeAccounts}")
            add("${strings.totalChannels}: ${state.totalChannels} | ${strings.verifiedChannels}: ${state.verifiedChannels}")
            add("${strings.activeDevices}: ${state.activeDevices}")
            add("${strings.newRegistrations}: ${state.periodMetrics.newRegistrations} (${strings.methodMobile}: ${state.periodMetrics.mobileRegistrations}, ${strings.methodGoogle}: ${state.periodMetrics.googleRegistrations})")
            add("${strings.newChannels}: ${state.periodMetrics.newChannels} | ${strings.totalSignIns}: ${state.periodMetrics.totalSignIns}")
            add("------------------------------------------------------------")
            add(strings.recentChannelsTitle)
            state.channelsInPeriod.take(18).forEachIndexed { idx, ch ->
                add("${idx + 1}. ${ch.channelName} [${ch.channelId}] - ${ch.ownerName} (${ch.country})")
            }
            add("------------------------------------------------------------")
            add(strings.deviceListTitle)
            state.deviceSessions.take(15).forEachIndexed { idx, dev ->
                val status = if (dev.isSessionActive) strings.statusActive else strings.statusInactive
                add("${idx + 1}. ${dev.deviceModel} (${dev.osVersion}) | ${dev.userName} [${dev.userId}] | $status")
            }
            add("------------------------------------------------------------")
            add(strings.activityHistoryTitle)
            state.activityEvents.take(18).forEach { evt ->
                val title = if (strings.isBengali) evt.titleBn else evt.titleEn
                add("${fmt.format(Date(evt.timestampMs))} | $title [${evt.userId}]")
            }
        }

        val nativeOk = runCatching {
            val doc = PdfDocument()
            try {
                val pageWidth = 595
                val pageHeight = 842
                val headerPaint = Paint().apply {
                    color = Color.rgb(18, 38, 92)
                    textSize = 14f
                    isFakeBoldText = true
                    isAntiAlias = true
                }
                val bodyPaint = Paint().apply {
                    color = Color.rgb(25, 25, 35)
                    textSize = 10.5f
                    isAntiAlias = true
                }

                var pageNum = 1
                var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                var y = 42f
                lines.forEachIndexed { index, line ->
                    if (y > pageHeight - 40f) {
                        doc.finishPage(page)
                        pageNum++
                        page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                        y = 42f
                    }
                    val paint = if (index == 0) headerPaint else bodyPaint
                    page.canvas.drawText(line.take(92), 30f, y, paint)
                    y += if (index == 0) 24f else 18f
                }
                doc.finishPage(page)

                FileOutputStream(outputFile).use { out ->
                    doc.writeTo(out)
                }
            } finally {
                runCatching { doc.close() }
            }
        }.isSuccess

        if (!nativeOk || !outputFile.exists() || outputFile.length() == 0L) {
            writeFallbackPdfReport(outputFile, lines)
        }
    }

    private fun writeFallbackPdfReport(outputFile: File, lines: List<String>) {
        fun pdfEscape(raw: String): String {
            val asciiSafe = buildString {
                raw.forEach { ch ->
                    when (ch) {
                        '\\', '(', ')' -> append('\\').append(ch)
                        in '\u0020'..'\u007E' -> append(ch)
                        else -> append('?')
                    }
                }
            }
            return asciiSafe.take(92)
        }
        val contentStream = buildString {
            append("BT\n/F1 11 Tf\n36 790 Td\n15 TL\n")
            lines.take(45).forEachIndexed { idx, line ->
                val escaped = pdfEscape(line)
                if (idx == 0) append("($escaped) Tj\n") else append("T* ($escaped) Tj\n")
            }
            append("ET\n")
        }
        val streamBytes = contentStream.toByteArray(Charsets.US_ASCII)
        val objs = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n",
            "4 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n${contentStream}endstream\nendobj\n",
            "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n"
        )
        val pdf = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objs.forEach { obj ->
            offsets += pdf.toString().toByteArray(Charsets.US_ASCII).size
            pdf.append(obj)
        }
        val xrefPos = pdf.toString().toByteArray(Charsets.US_ASCII).size
        pdf.append("xref\n0 ${objs.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { off ->
            pdf.append(String.format(Locale.US, "%010d 00000 n \n", off))
        }
        pdf.append("trailer\n<< /Size ${objs.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
        outputFile.writeBytes(pdf.toString().toByteArray(Charsets.US_ASCII))
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    private fun countryFromDialCode(dialCode: String): String = when (dialCode) {
        "+880" -> "Bangladesh"
        "+91" -> "India"
        "+92" -> "Pakistan"
        "+966" -> "Saudi Arabia"
        "+971" -> "UAE"
        "+60" -> "Malaysia"
        "+65" -> "Singapore"
        "+44" -> "United Kingdom"
        "+1" -> "United States"
        else -> ""
    }
}
