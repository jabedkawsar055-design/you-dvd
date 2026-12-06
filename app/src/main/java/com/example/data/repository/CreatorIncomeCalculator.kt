package com.example.data.repository

import com.example.data.local.*
import com.example.model.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class CreatorIncomeCalculator(
    private val dao: TuboxDao
) {
    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    fun currentMonthKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun previousMonthKey(nowMs: Long = System.currentTimeMillis()): Pair<String, String> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.MONTH, -1)
        }
        val key = String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        val label = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
        return key to label
    }

    private fun startOfDayMs(nowMs: Long, dayOffset: Int): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    private fun monthRangeMs(nowMs: Long, monthOffset: Int): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.MONTH, monthOffset)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    private fun verifiedAdsRevenueForChannel(
        channelId: String,
        isMonetized: Boolean,
        allAds: List<AdCampaignEntity>
    ): List<Pair<AdCampaignEntity, Double>> {
        if (!isMonetized) return emptyList()
        return allAds
            .filter {
                it.targetChannelId == channelId &&
                    it.paymentVerified &&
                    (it.status == AdCampaignStatus.APPROVED ||
                        it.status == AdCampaignStatus.RUNNING ||
                        it.status == AdCampaignStatus.COMPLETED)
            }
            .map { ad ->
                // 55% creator revenue share on channel-targeted verified ad campaigns
                ad to round2(ad.totalPriceBdt * 0.55)
            }
    }

    suspend fun computeCreatorIncomeDashboard(
        channelId: String,
        actingUserId: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Result<CreatorIncomeDashboard> {
        val channel = dao.getChannelById(channelId)
            ?: return Result.failure(IllegalStateException("চ্যানেল পাওয়া যায়নি।"))
        val actor = actingUserId?.let { dao.getUserById(it) }
        val isOwnerRole = actor != null && actor.isAppOwner && !actor.isAdmin
        if (channel.ownerUserId != actingUserId && !isOwnerRole) {
            return Result.failure(SecurityException("অন্য চ্যানেলের আয় বা পেমেন্ট তথ্য দেখার অনুমতি নেই।"))
        }

        val sysConfig = dao.getPaymentSystemConfigSync() ?: PaymentSystemConfigEntity()
        val platformConfig = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val threshold = maxOf(sysConfig.minPayoutBdt, platformConfig.minWithdrawalBdt)

        val watchEvents = dao.getChannelWatchEventsSync(channel.id)
        val adsShares = verifiedAdsRevenueForChannel(
            channel.id,
            channel.monetizationStatus == MonetizationStatus.APPROVED,
            dao.getAllAdCampaignsSync()
        )
        val payouts = dao.getChannelPayoutsSync(channel.id)

        val (todayStart, todayEnd) = startOfDayMs(nowMs, 0)
        val (yestStart, yestEnd) = startOfDayMs(nowMs, -1)
        val (curMonthStart, curMonthEnd) = monthRangeMs(nowMs, 0)
        val (lastMonthStart, lastMonthEnd) = monthRangeMs(nowMs, -1)

        val todayWatch = watchEvents.filter { it.timestamp in todayStart..todayEnd }.sumOf { it.earnedBdt }
        val yestWatch = watchEvents.filter { it.timestamp in yestStart..yestEnd }.sumOf { it.earnedBdt }
        val curMonthWatch = watchEvents.filter { it.timestamp in curMonthStart..curMonthEnd }.sumOf { it.earnedBdt }
        val lastMonthWatch = watchEvents.filter { it.timestamp in lastMonthStart..lastMonthEnd }.sumOf { it.earnedBdt }

        val todayAds = adsShares.filter { it.first.createdAt in todayStart..todayEnd }.sumOf { it.second }
        val yestAds = adsShares.filter { it.first.createdAt in yestStart..yestEnd }.sumOf { it.second }
        val curMonthAds = adsShares.filter { it.first.createdAt in curMonthStart..curMonthEnd }.sumOf { it.second }
        val lastMonthAds = adsShares.filter { it.first.createdAt in lastMonthStart..lastMonthEnd }.sumOf { it.second }

        val adsTotal = adsShares.sumOf { it.second }
        val totalIncome = round2(maxOf(channel.totalEarningsBdt, watchEvents.sumOf { it.earnedBdt }) + adsTotal)

        val alreadyPaid = round2(payouts.filter { it.status == CreatorPayoutStatus.PAID }.sumOf { it.amountBdt })
        val pendingPayout = round2(
            payouts.filter {
                it.status == CreatorPayoutStatus.PENDING ||
                    it.status == CreatorPayoutStatus.UNDER_REVIEW ||
                    it.status == CreatorPayoutStatus.APPROVED
            }.sumOf { it.amountBdt }
        )
        val approvedIncome = round2(channel.balanceBdt + pendingPayout + alreadyPaid)
        val (nextDateLabel, _) = sysConfig.monthlyPayoutScheduleDay.computeNextPaymentDate(nowMs)

        return Result.success(
            CreatorIncomeDashboard(
                channelId = channel.id,
                channelName = channel.name,
                isMonetized = channel.monetizationStatus == MonetizationStatus.APPROVED,
                monetizationStatus = channel.monetizationStatus,
                totalIncomeBdt = totalIncome,
                todayIncomeBdt = round2(todayWatch + todayAds),
                yesterdayIncomeBdt = round2(yestWatch + yestAds),
                currentMonthIncomeBdt = round2(curMonthWatch + curMonthAds),
                lastMonthIncomeBdt = round2(lastMonthWatch + lastMonthAds),
                approvedIncomeBdt = approvedIncome,
                pendingPayoutBdt = round2(channel.balanceBdt + pendingPayout),
                alreadyPaidBdt = alreadyPaid,
                estimatedNextPaymentDateLabel = nextDateLabel,
                minPayoutThresholdBdt = threshold
            )
        )
    }

    suspend fun computeCreatorIncomeDetails(
        channelId: String,
        actingUserId: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Result<CreatorIncomeDetailsReport> {
        val channel = dao.getChannelById(channelId)
            ?: return Result.failure(IllegalStateException("চ্যানেল পাওয়া যায়নি।"))
        val actor = actingUserId?.let { dao.getUserById(it) }
        val isOwnerRole = actor != null && actor.isAppOwner && !actor.isAdmin
        if (channel.ownerUserId != actingUserId && !isOwnerRole) {
            return Result.failure(SecurityException("অন্য চ্যানেলের আয়ের বিবরণ দেখার অনুমতি নেই।"))
        }

        val videos = dao.getChannelVideosSync(channel.id)
        val watchEvents = dao.getChannelWatchEventsSync(channel.id)
        val payouts = dao.getChannelPayoutsSync(channel.id)
        val adsShares = verifiedAdsRevenueForChannel(
            channel.id,
            channel.monetizationStatus == MonetizationStatus.APPROVED,
            dao.getAllAdCampaignsSync()
        )

        val liveIncome = round2(videos.filter { it.isLiveRecording }.sumOf { it.earningsBdt })
        val shortsIncome = round2(videos.filter { !it.isLiveRecording && it.contentType == ContentType.SHORT }.sumOf { it.earningsBdt })
        val regularVideoIncome = round2(videos.filter { !it.isLiveRecording && it.contentType == ContentType.LONG }.sumOf { it.earningsBdt })
        val adsIncome = round2(adsShares.sumOf { it.second })

        val perVideo = videos
            .sortedByDescending { it.earningsBdt }
            .map { v ->
                PerVideoIncomeItem(
                    videoId = v.id,
                    title = v.title,
                    contentType = v.contentType,
                    isLiveRecording = v.isLiveRecording,
                    views = v.views,
                    watchTimeSeconds = v.watchTimeSeconds,
                    earnedBdt = round2(v.earningsBdt)
                )
            }

        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayLabelFmt = SimpleDateFormat("dd MMM", Locale.getDefault())
        val dailyList = (0..6).reversed().map { offset ->
            val (start, end) = startOfDayMs(nowMs, -offset)
            val eventsInDay = watchEvents.filter { it.timestamp in start..end }
            val adsInDay = adsShares.filter { it.first.createdAt in start..end }.sumOf { it.second }
            val d = Date(start)
            DailyIncomePoint(
                dayKey = dayFmt.format(d),
                label = dayLabelFmt.format(d),
                earnedBdt = round2(eventsInDay.sumOf { it.earnedBdt } + adsInDay),
                watchSeconds = eventsInDay.sumOf { it.watchedSeconds }
            )
        }

        val monthKeyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val monthLabelFmt = SimpleDateFormat("MMM yy", Locale.getDefault())
        val monthlyList = (0..5).reversed().map { offset ->
            val (start, end) = monthRangeMs(nowMs, -offset)
            val key = monthKeyFmt.format(Date(start))
            val eventsInMonth = watchEvents.filter { it.timestamp in start..end }.sumOf { it.earnedBdt }
            val adsInMonth = adsShares.filter { it.first.createdAt in start..end }.sumOf { it.second }
            val paidInMonth = payouts.filter { it.billingMonthKey == key && it.status == CreatorPayoutStatus.PAID }.sumOf { it.amountBdt }
            MonthlyIncomePoint(
                monthKey = key,
                label = monthLabelFmt.format(Date(start)),
                earnedBdt = round2(eventsInMonth + adsInMonth),
                paidBdt = round2(paidInMonth)
            )
        }

        val (prevKey, prevLabel) = previousMonthKey(nowMs)
        val (prevStart, prevEnd) = monthRangeMs(nowMs, -1)
        val prevIncome = round2(
            watchEvents.filter { it.timestamp in prevStart..prevEnd }.sumOf { it.earnedBdt } +
                adsShares.filter { it.first.createdAt in prevStart..prevEnd }.sumOf { it.second }
        )
        val prevPaid = round2(
            payouts.filter { it.billingMonthKey == prevKey && it.status == CreatorPayoutStatus.PAID }.sumOf { it.amountBdt }
        )

        return Result.success(
            CreatorIncomeDetailsReport(
                regularVideoIncomeBdt = regularVideoIncome,
                shortsIncomeBdt = shortsIncome,
                adsIncomeBdt = adsIncome,
                liveIncomeBdt = liveIncome,
                perVideoBreakdown = perVideo,
                dailyBreakdown = dailyList,
                monthlyBreakdown = monthlyList,
                previousMonthLabel = prevLabel,
                previousMonthIncomeBdt = prevIncome,
                previousMonthPaidBdt = prevPaid
            )
        )
    }

    suspend fun computeOwnerPaymentOverview(
        actingUserId: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Result<OwnerPaymentOverview> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("শুধুমাত্র App Owner পেমেন্ট ওভারভিউ দেখতে পারবেন।"))
        }

        val channels = dao.getAllChannelsSync()
        val accounts = dao.getAllPaymentAccountsSync()
        val payouts = dao.getAllCreatorPayoutsSync()
        val complaints = dao.getAllPaymentComplaintsSync()
        val sysCfg = dao.getPaymentSystemConfigSync() ?: PaymentSystemConfigEntity()
        val threshold = sysCfg.minPayoutBdt
        val (curMonthStart, curMonthEnd) = monthRangeMs(nowMs, 0)
        val allAds = dao.getAllAdCampaignsSync()

        var curMonthIncomeTotal = 0.0
        var totalCreatorIncome = 0.0
        var nextPayoutEstimate = 0.0

        val approvedChannelIds = accounts
            .filter { it.verificationStatus == PaymentAccountVerificationStatus.APPROVED }
            .map { it.channelId }
            .toSet()

        for (ch in channels) {
            val isMonetized = ch.monetizationStatus == MonetizationStatus.APPROVED
            val adsSum = verifiedAdsRevenueForChannel(ch.id, isMonetized, allAds).sumOf { it.second }
            val events = dao.getChannelWatchEventsSync(ch.id)
            totalCreatorIncome += maxOf(ch.totalEarningsBdt, events.sumOf { it.earnedBdt }) + adsSum
            curMonthIncomeTotal += events.filter { it.timestamp in curMonthStart..curMonthEnd }.sumOf { it.earnedBdt }
            curMonthIncomeTotal += verifiedAdsRevenueForChannel(ch.id, isMonetized, allAds)
                .filter { it.first.createdAt in curMonthStart..curMonthEnd }
                .sumOf { it.second }
            if (isMonetized && ch.balanceBdt >= threshold && ch.id in approvedChannelIds) {
                nextPayoutEstimate += ch.balanceBdt
            }
        }

        val alreadyPaid = payouts.filter { it.status == CreatorPayoutStatus.PAID }.sumOf { it.amountBdt }
        val activePayoutQueue = payouts.filter {
            it.status == CreatorPayoutStatus.PENDING ||
                it.status == CreatorPayoutStatus.UNDER_REVIEW ||
                it.status == CreatorPayoutStatus.APPROVED
        }.sumOf { it.amountBdt }
        val totalUnpaidBalances = channels.sumOf { it.balanceBdt }

        return Result.success(
            OwnerPaymentOverview(
                totalCreators = channels.size,
                monetizedChannelsCount = channels.count { it.monetizationStatus == MonetizationStatus.APPROVED },
                totalCreatorIncomeBdt = round2(totalCreatorIncome),
                currentMonthTotalIncomeBdt = round2(curMonthIncomeTotal),
                totalPayableBdt = round2(totalUnpaidBalances + activePayoutQueue),
                alreadyPaidBdt = round2(alreadyPaid),
                pendingDuesBdt = round2(activePayoutQueue + totalUnpaidBalances),
                nextMonthlyPayoutEstimateBdt = round2(nextPayoutEstimate),
                openComplaintsCount = complaints.count {
                    it.status == PaymentComplaintStatus.OPEN || it.status == PaymentComplaintStatus.UNDER_REVIEW
                },
                pendingVerificationsCount = accounts.count {
                    it.verificationStatus == PaymentAccountVerificationStatus.PENDING_VERIFICATION ||
                        it.verificationStatus == PaymentAccountVerificationStatus.UNDER_REVIEW
                },
                pendingChangeRequestsCount = accounts.count { it.hasPendingChange }
            )
        )
    }

    suspend fun computeCreatorPayoutSummaryList(
        actingUserId: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Result<List<CreatorPayoutSummaryRow>> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("শুধুমাত্র App Owner ক্রিয়েটর পেমেন্ট তালিকা দেখতে পারবেন।"))
        }

        val channels = dao.getAllChannelsSync()
        val users = dao.getAllUsersSync().associateBy { it.id }
        val accountsByChannel = dao.getAllPaymentAccountsSync().groupBy { it.channelId }
        val payoutsByChannel = dao.getAllCreatorPayoutsSync().groupBy { it.creatorChannelId }
        val allAds = dao.getAllAdCampaignsSync()

        val (curStart, curEnd) = monthRangeMs(nowMs, 0)
        val (prevStart, prevEnd) = monthRangeMs(nowMs, -1)

        val rows = channels.map { ch ->
            val ownerUser = users[ch.ownerUserId]
            val isMonetized = ch.monetizationStatus == MonetizationStatus.APPROVED
            val events = dao.getChannelWatchEventsSync(ch.id)
            val ads = verifiedAdsRevenueForChannel(ch.id, isMonetized, allAds)

            val totalInc = round2(maxOf(ch.totalEarningsBdt, events.sumOf { it.earnedBdt }) + ads.sumOf { it.second })
            val curMonthInc = round2(
                events.filter { it.timestamp in curStart..curEnd }.sumOf { it.earnedBdt } +
                    ads.filter { it.first.createdAt in curStart..curEnd }.sumOf { it.second }
            )
            val prevMonthInc = round2(
                events.filter { it.timestamp in prevStart..prevEnd }.sumOf { it.earnedBdt } +
                    ads.filter { it.first.createdAt in prevStart..prevEnd }.sumOf { it.second }
            )

            val chAccounts = accountsByChannel[ch.id].orEmpty()
            val primaryAccount = chAccounts.firstOrNull { it.verificationStatus == PaymentAccountVerificationStatus.APPROVED }
                ?: chAccounts.firstOrNull()

            val chPayouts = payoutsByChannel[ch.id].orEmpty()
            val paidSum = round2(chPayouts.filter { it.status == CreatorPayoutStatus.PAID }.sumOf { it.amountBdt })
            val activeQueueSum = round2(
                chPayouts.filter {
                    it.status == CreatorPayoutStatus.PENDING ||
                        it.status == CreatorPayoutStatus.UNDER_REVIEW ||
                        it.status == CreatorPayoutStatus.APPROVED
                }.sumOf { it.amountBdt }
            )
            val latestPayout = chPayouts.firstOrNull()

            CreatorPayoutSummaryRow(
                channelId = ch.id,
                ownerUserId = ch.ownerUserId,
                channelName = ch.name,
                ownerName = ownerUser?.displayName ?: primaryAccount?.channelOwnerName ?: "Creator",
                isMonetized = isMonetized,
                totalIncomeBdt = totalInc,
                currentMonthIncomeBdt = curMonthInc,
                previousMonthIncomeBdt = prevMonthInc,
                approvedIncomeBdt = round2(ch.balanceBdt + activeQueueSum + paidSum),
                pendingDuesBdt = round2(ch.balanceBdt + activeQueueSum),
                alreadyPaidBdt = paidSum,
                selectedMethodLabel = primaryAccount?.providerDisplayName?.ifBlank { primaryAccount.methodType.displayName } ?: "সেট করা হয়নি",
                accountVerificationStatus = primaryAccount?.verificationStatus,
                hasPendingAccountChange = chAccounts.any { it.hasPendingChange },
                latestPayoutStatus = latestPayout?.status,
                latestBillingMonthKey = latestPayout?.billingMonthKey.orEmpty()
            )
        }
        return Result.success(rows)
    }
}
