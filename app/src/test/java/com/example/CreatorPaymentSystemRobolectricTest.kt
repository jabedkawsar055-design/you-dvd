package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.*
import com.example.data.repository.TuboxRepository
import com.example.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CreatorPaymentSystemRobolectricTest {
    private lateinit var db: TuboxDatabase
    private lateinit var repo: TuboxRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TuboxRepository(
            db.tuboxDao(),
            UserPreferencesDataStore(context),
            aiKeyStore = AiSecureKeyStore(context)
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun mfs_and_12_primary_banks_and_intl_country_gating_work_accurately() = runTest {
        val cfg = repo.platformConfig.first()
        // Default MFS: bKash, Rocket, Nagad ON; upay OFF
        assertTrue(BangladeshPaymentCatalog.isMfsEnabled("mfs_bkash", cfg.enabledMfsCsv))
        assertTrue(BangladeshPaymentCatalog.isMfsEnabled("mfs_rocket", cfg.enabledMfsCsv))
        assertTrue(BangladeshPaymentCatalog.isMfsEnabled("mfs_nagad", cfg.enabledMfsCsv))
        assertFalse(BangladeshPaymentCatalog.isMfsEnabled("mfs_upay", cfg.enabledMfsCsv))

        // All 12 Primary BD Banks enabled by default
        assertEquals(12, BangladeshPaymentCatalog.primaryTwelveBanks.size)
        BangladeshPaymentCatalog.primaryTwelveBanks.forEach { bank ->
            assertTrue("${bank.id} should be enabled by default", BangladeshPaymentCatalog.isBankEnabled(bank.id, cfg.enabledBanksCsv))
        }

        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        val creator = repo.signInWithGoogleProfile("Mina Creator", "mina@tubox.app").getOrThrow()
        val channel = repo.createChannel(
            ownerUserId = creator.id,
            name = "Mina Studio",
            phone = "+8801712345678",
            email = "mina@tubox.app"
        ).getOrThrow()

        // Enable International SWIFT + PayPal as App Owner
        repo.ownerToggleIntlMethod(owner.id, InternationalPaymentGateway.INTL_SWIFT.id, true).getOrThrow()
        repo.ownerToggleIntlMethod(owner.id, InternationalPaymentGateway.INTL_PAYPAL.id, true).getOrThrow()

        // PayPal is NOT available in Bangladesh -> must fail
        val paypalInBd = repo.submitInternationalPaymentAccount(
            channelId = channel.id,
            ownerUserId = creator.id,
            channelOwnerName = "Mina Akter",
            channelName = channel.name,
            countryCode = "BD",
            gatewayId = InternationalPaymentGateway.INTL_PAYPAL.id,
            accountHolderName = "Mina Akter",
            accountNumberOrEmailOrIban = "mina@paypal.com",
            bankOrProviderDetail = "PayPal"
        )
        assertTrue(paypalInBd.isFailure)

        // PayPal IS available in US -> succeeds
        val paypalInUs = repo.submitInternationalPaymentAccount(
            channelId = channel.id,
            ownerUserId = creator.id,
            channelOwnerName = "Mina Akter",
            channelName = channel.name,
            countryCode = "US",
            gatewayId = InternationalPaymentGateway.INTL_PAYPAL.id,
            accountHolderName = "Mina Akter",
            accountNumberOrEmailOrIban = "mina.us@paypal.com",
            bankOrProviderDetail = "PayPal US"
        ).getOrThrow()
        assertEquals("INTL", paypalInUs.region)
        assertEquals("United States", paypalInUs.countryName)

        // SWIFT IS available in Bangladesh -> succeeds
        val swiftInBd = repo.submitInternationalPaymentAccount(
            channelId = channel.id,
            ownerUserId = creator.id,
            channelOwnerName = "Mina Akter",
            channelName = channel.name,
            countryCode = "BD",
            gatewayId = InternationalPaymentGateway.INTL_SWIFT.id,
            accountHolderName = "Mina Akter",
            accountNumberOrEmailOrIban = "123456789012",
            bankOrProviderDetail = "BRAC Bank PLC, Gulshan",
            swiftBic = "BRAKBDDH"
        ).getOrThrow()
        assertEquals("BRAKBDDH", swiftInBd.swiftBic)
    }

    @Test
    fun creator_income_calculation_sources_and_cross_creator_isolation() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        val creatorA = repo.signInWithGoogleProfile("Creator A", "creatora@tubox.app").getOrThrow()
        val creatorB = repo.signInWithGoogleProfile("Creator B", "creatorb@tubox.app").getOrThrow()

        val chA = repo.createChannel(creatorA.id, "Alpha Tube", "+8801711111111", "creatora@tubox.app").getOrThrow()
        repo.adminReviewMonetization(chA.id, approved = true, note = "Approved", actingUserId = owner.id).getOrThrow()

        val longVid = repo.uploadVideo(
            ownerUserId = creatorA.id,
            title = "Long Tech Review",
            description = "Detailed",
            contentType = ContentType.LONG,
            category = "Tech",
            tags = "tech",
            mediaUri = "content://long.mp4",
            thumbnailUri = "",
            durationSeconds = 300L,
            ownsCopyright = true
        ).getOrThrow()
        val shortVid = repo.uploadVideo(
            ownerUserId = creatorA.id,
            title = "Quick Tip Short",
            description = "Short",
            contentType = ContentType.SHORT,
            category = "Tech",
            tags = "short",
            mediaUri = "content://short.mp4",
            thumbnailUri = "",
            durationSeconds = 40L,
            ownsCopyright = true
        ).getOrThrow()

        val liveVid = VideoEntity(
            id = "vid_live_a",
            channelId = chA.id,
            title = "Live Stream Q&A",
            description = "Live",
            contentType = ContentType.LONG,
            category = "Tech",
            mediaUri = "content://live.mp4",
            isLiveRecording = true,
            durationSeconds = 600L,
            isApproved = true
        )
        db.tuboxDao().upsertVideo(liveVid)

        // Record real watch sessions
        repo.recordWatchSession(longVid.id, viewerUserId = "viewer_1", watchedSeconds = 600L, completed = true)
        repo.recordWatchSession(shortVid.id, viewerUserId = "viewer_2", watchedSeconds = 300L, completed = true)
        repo.recordWatchSession(liveVid.id, viewerUserId = "viewer_3", watchedSeconds = 600L, completed = true)

        // Add verified channel-targeted ad campaign (creator receives 55% of 2,000 BDT = 1,100 BDT)
        db.tuboxDao().upsertAdCampaign(
            AdCampaignEntity(
                id = "ad_verified_a",
                applicantUserId = "adv_1",
                companyName = "Brand X Ltd",
                contactPersonName = "Brand X",
                phoneNumber = "01700000000",
                email = "brand@x.com",
                adVideoUri = "content://ad_promo.mp4",
                adVideoTitle = "Tech Promo",
                durationSeconds = 15,
                dailyDisplayHours = 8,
                campaignDays = 7,
                placementMode = "CHANNEL_TARGETED",
                targetChannelId = chA.id,
                targetChannelName = chA.name,
                targetCountriesCsv = "BD",
                totalPriceBdt = 2000.0,
                paymentRegion = "BD",
                paymentMethodCode = "mfs_bkash",
                paymentVerified = true,
                status = AdCampaignStatus.RUNNING
            )
        )

        val dash = repo.computeCreatorIncomeDashboard(chA.id, creatorA.id).getOrThrow()
        assertTrue(dash.isMonetized)
        assertTrue(dash.totalIncomeBdt > 1100.0)
        assertTrue(dash.todayIncomeBdt > 1100.0)
        assertTrue(dash.currentMonthIncomeBdt > 1100.0)

        val details = repo.computeCreatorIncomeDetails(chA.id, creatorA.id).getOrThrow()
        assertTrue(details.regularVideoIncomeBdt > 0.0)
        assertTrue(details.shortsIncomeBdt > 0.0)
        assertTrue(details.liveIncomeBdt > 0.0)
        assertEquals(1100.0, details.adsIncomeBdt, 0.01)
        assertEquals(3, details.perVideoBreakdown.size)
        assertEquals(7, details.dailyBreakdown.size)
        assertEquals(6, details.monthlyBreakdown.size)

        // Cross-creator isolation: Creator B CANNOT inspect Creator A's dashboard or details
        assertTrue(repo.computeCreatorIncomeDashboard(chA.id, creatorB.id).isFailure)
        assertTrue(repo.computeCreatorIncomeDetails(chA.id, creatorB.id).isFailure)
    }

    @Test
    fun monthly_payout_lifecycle_duplicate_protection_and_rejection_refund_without_double_count() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        val creator = repo.signInWithGoogleProfile("Karim", "karim@tubox.app").getOrThrow()
        val ch = repo.createChannel(creator.id, "Karim News", "+8801811111111", "karim@tubox.app").getOrThrow()
        repo.adminReviewMonetization(ch.id, approved = true, note = "Monetized", actingUserId = owner.id).getOrThrow()

        // Seed 6,500 BDT earnings
        db.tuboxDao().addChannelEarnings(ch.id, 6500.0)

        val bkash = repo.submitBangladeshMfsAccount(
            channelId = ch.id,
            ownerUserId = creator.id,
            channelOwnerName = "Karim",
            channelName = ch.name,
            providerId = "mfs_bkash",
            accountHolderName = "Karim",
            mobileNumber = "01811111111",
            mfsMode = MfsAccountMode.PERSONAL,
            contactMobileNumber = "01811111111"
        ).getOrThrow()
        repo.ownerReviewPaymentAccount(owner.id, bkash.id, PaymentAccountVerificationStatus.APPROVED, "OK").getOrThrow()

        // Self-withdrawal strictly blocked
        assertTrue(repo.requestWithdrawal(ch.id, bkash, 5500.0).isFailure)

        // Configure monthly schedule = DAY_15, threshold = 5,000
        val updatedSysCfg = repo.ownerUpdatePaymentSystemConfig(
            actingUserId = owner.id,
            scheduleDay = MonthlyPayoutDay.DAY_15,
            minPayoutBdt = 5000.0,
            supportPhone = "+8801700998877",
            helpNoteBn = "প্রতি মাসের ১৫ তারিখে পেমেন্ট"
        ).getOrThrow()
        assertEquals(MonthlyPayoutDay.DAY_15, updatedSysCfg.monthlyPayoutScheduleDay)

        // Prepare batch for 2026-04
        val batch1 = repo.ownerPrepareMonthlyPayouts(owner.id, "2026-04").getOrThrow()
        assertEquals(1, batch1.createdPayouts.size)
        val payout = batch1.createdPayouts.first()
        assertEquals(CreatorPayoutStatus.PENDING, payout.status)
        assertEquals(6500.0, payout.amountBdt, 0.01)

        // Channel balance deducted, totalEarnings unchanged
        val afterPrepCh = db.tuboxDao().getChannelById(ch.id)!!
        assertEquals(0.0, afterPrepCh.balanceBdt, 0.01)
        assertEquals(6500.0, afterPrepCh.totalEarningsBdt, 0.01)

        // Duplicate batch for same month must NOT create duplicate payout
        val batchDup = repo.ownerPrepareMonthlyPayouts(owner.id, "2026-04").getOrThrow()
        assertEquals(0, batchDup.createdPayouts.size)
        assertEquals(1, batchDup.skippedDuplicateCount)

        // Transition: PENDING -> UNDER_REVIEW -> APPROVED
        repo.ownerUpdatePayoutStatus(owner.id, payout.id, CreatorPayoutStatus.UNDER_REVIEW, adminNote = "Checking").getOrThrow()
        repo.ownerUpdatePayoutStatus(owner.id, payout.id, CreatorPayoutStatus.APPROVED, adminNote = "Ready").getOrThrow()

        // Marking PAID without Transaction ID or Receipt must FAIL
        assertTrue(
            repo.ownerUpdatePayoutStatus(
                actingUserId = owner.id,
                payoutId = payout.id,
                newStatus = CreatorPayoutStatus.PAID,
                transactionId = "",
                receiptNote = "Paid"
            ).isFailure
        )
        assertTrue(
            repo.ownerUpdatePayoutStatus(
                actingUserId = owner.id,
                payoutId = payout.id,
                newStatus = CreatorPayoutStatus.PAID,
                transactionId = "TXN998877",
                receiptImageUri = "",
                receiptNote = ""
            ).isFailure
        )

        // Valid PAID with Transaction ID + Receipt note succeeds
        val paid = repo.ownerUpdatePayoutStatus(
            actingUserId = owner.id,
            payoutId = payout.id,
            newStatus = CreatorPayoutStatus.PAID,
            transactionId = "TXN998877",
            receiptNote = "bKash manual payout receipt #441"
        ).getOrThrow()
        assertEquals(CreatorPayoutStatus.PAID, paid.status)
        assertEquals("TXN998877", paid.transactionId)

        // Prepare next month after adding 5,200 BDT, then REJECT it -> refund balance ONLY (no double-counting totalEarnings)
        db.tuboxDao().addChannelEarnings(ch.id, 5200.0)
        val batchMay = repo.ownerPrepareMonthlyPayouts(owner.id, "2026-05").getOrThrow()
        val mayPayout = batchMay.createdPayouts.single()
        repo.ownerUpdatePayoutStatus(
            actingUserId = owner.id,
            payoutId = mayPayout.id,
            newStatus = CreatorPayoutStatus.REJECTED,
            adminNote = "Account limit reached"
        ).getOrThrow()

        val afterRejectCh = db.tuboxDao().getChannelById(ch.id)!!
        assertEquals(5200.0, afterRejectCh.balanceBdt, 0.01)
        assertEquals(11700.0, afterRejectCh.totalEarningsBdt, 0.01) // 6500 + 5200 (never inflated by refund!)
    }

    @Test
    fun account_change_requests_sensitive_input_rejection_intl_api_gating_and_admin_blocking() = runTest {
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        val admin = repo.signInAsDemoAdmin()
        val creator = repo.signInWithGoogleProfile("Tania", "tania@tubox.app").getOrThrow()
        val ch = repo.createChannel(creator.id, "Tania Vlogs", "+8801911111111", "tania@tubox.app").getOrThrow()
        repo.adminReviewMonetization(ch.id, approved = true, note = "OK", actingUserId = owner.id).getOrThrow()
        db.tuboxDao().addChannelEarnings(ch.id, 7000.0)

        val bkash = repo.submitBangladeshMfsAccount(
            channelId = ch.id,
            ownerUserId = creator.id,
            channelOwnerName = "Tania",
            channelName = ch.name,
            providerId = "mfs_bkash",
            accountHolderName = "Tania",
            mobileNumber = "01911111111",
            mfsMode = MfsAccountMode.PERSONAL,
            contactMobileNumber = "01911111111"
        ).getOrThrow()
        repo.ownerReviewPaymentAccount(owner.id, bkash.id, PaymentAccountVerificationStatus.APPROVED, "Verified").getOrThrow()

        // Sensitive Bank PIN / Password / OTP rejection
        assertTrue(
            repo.submitPaymentAccountChangeRequest(
                channelId = ch.id,
                ownerUserId = creator.id,
                existingAccountId = bkash.id,
                newProviderId = "mfs_nagad",
                newAccountTitle = "Tania",
                newAccountNumberOrIban = "01711111111",
                newAccountMeta = "Personal",
                changeNote = "My bank PIN 1234"
            ).isFailure
        )

        // Creator submits change request -> original APPROVED account MUST stay intact until Owner approves
        val pendingChange = repo.submitPaymentAccountChangeRequest(
            channelId = ch.id,
            ownerUserId = creator.id,
            existingAccountId = bkash.id,
            newProviderId = "mfs_nagad",
            newAccountTitle = "Tania Begum",
            newAccountNumberOrIban = "01799999999",
            newAccountMeta = "Personal",
            changeNote = "Switched to Nagad"
        ).getOrThrow()
        assertTrue(pendingChange.hasPendingChange)
        assertEquals("01911111111", pendingChange.accountNumberOrIban)
        assertEquals(PaymentAccountVerificationStatus.APPROVED, pendingChange.verificationStatus)

        // Admin CANNOT approve account changes, configure Intl API, prepare batch, or resolve complaints
        assertTrue(repo.ownerReviewAccountChangeRequest(admin.id, bkash.id, true).isFailure)
        assertTrue(repo.ownerToggleIntlMethod(admin.id, InternationalPaymentGateway.INTL_WISE.id, true).isFailure)
        assertTrue(repo.ownerConfigureIntlGateway(admin.id, InternationalPaymentGateway.INTL_WISE.id, true, true).isFailure)
        assertTrue(repo.ownerUpdatePaymentSystemConfig(admin.id, MonthlyPayoutDay.DAY_20, 5000.0, "+8801700000000", "").isFailure)
        assertTrue(repo.ownerPrepareMonthlyPayouts(admin.id, "2026-04").isFailure)
        assertTrue(repo.computeOwnerPaymentOverview(admin.id).isFailure)

        // Owner approves account change -> active account swaps cleanly
        val changed = repo.ownerReviewAccountChangeRequest(owner.id, bkash.id, true, "Switched").getOrThrow()
        assertFalse(changed.hasPendingChange)
        assertEquals("mfs_nagad", changed.providerId)
        assertEquals("01799999999", changed.accountNumberOrIban)

        // Automated Intl API payout blocked unless API configured & Owner approved
        repo.ownerToggleIntlMethod(owner.id, InternationalPaymentGateway.INTL_WISE.id, true).getOrThrow()
        val wise = repo.submitInternationalPaymentAccount(
            channelId = ch.id,
            ownerUserId = creator.id,
            channelOwnerName = "Tania",
            channelName = ch.name,
            countryCode = "GB",
            gatewayId = InternationalPaymentGateway.INTL_WISE.id,
            accountHolderName = "Tania",
            accountNumberOrEmailOrIban = "tania@wise.com",
            bankOrProviderDetail = "Wise UK"
        ).getOrThrow()
        repo.ownerReviewPaymentAccount(owner.id, wise.id, PaymentAccountVerificationStatus.APPROVED, "OK").getOrThrow()
        // Disable nagad briefly so batch picks Wise
        repo.ownerToggleMfsProvider(owner.id, "mfs_nagad", false).getOrThrow()
        val wiseBatch = repo.ownerPrepareMonthlyPayouts(owner.id, "2026-06").getOrThrow()
        val wisePayout = wiseBatch.createdPayouts.single()
        assertTrue(
            repo.ownerUpdatePayoutStatus(
                actingUserId = owner.id,
                payoutId = wisePayout.id,
                newStatus = CreatorPayoutStatus.PAID,
                transactionId = "WISE-AUTO-1",
                receiptNote = "Auto",
                executeViaAutomatedApi = true
            ).isFailure
        )
        // Configure & approve Wise API -> automated flag allowed
        repo.ownerConfigureIntlGateway(owner.id, InternationalPaymentGateway.INTL_WISE.id, apiConfigured = true, ownerApproved = true).getOrThrow()
        val wisePaid = repo.ownerUpdatePayoutStatus(
            actingUserId = owner.id,
            payoutId = wisePayout.id,
            newStatus = CreatorPayoutStatus.PAID,
            transactionId = "WISE-AUTO-1",
            receiptNote = "Wise settlement",
            executeViaAutomatedApi = true
        ).getOrThrow()
        assertEquals(CreatorPayoutStatus.PAID, wisePaid.status)

        // Creator submits payment complaint -> Admin blocked -> Owner resolves
        val complaint = repo.submitPaymentComplaint(
            channelId = ch.id,
            ownerUserId = creator.id,
            relatedPayoutId = wisePaid.id,
            billingMonthKey = "2026-06",
            subject = "Delayed bank credit",
            details = "Checking arrival timeline"
        ).getOrThrow()
        assertTrue(repo.ownerUpdateComplaintStatus(admin.id, complaint.id, PaymentComplaintStatus.RESOLVED, "Admin blocked").isFailure)
        val resolved = repo.ownerUpdateComplaintStatus(owner.id, complaint.id, PaymentComplaintStatus.RESOLVED, "Confirmed settled").getOrThrow()
        assertEquals(PaymentComplaintStatus.RESOLVED, resolved.status)
    }
}
