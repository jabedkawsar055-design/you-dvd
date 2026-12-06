package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.activity.ActivityTimeRange
import com.example.activity.OwnerActivityEngine
import com.example.activity.ReportFormatOption
import com.example.ai.AiSecureKeyStore
import com.example.cloud.GoogleAuthProfile
import com.example.data.local.ChannelEntity
import com.example.data.local.ImmutableAccountChannelBaselineEntity
import com.example.data.local.OwnerActivityEventEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserEntity
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxRepository
import com.example.localization.OwnerActivityStrings
import com.example.model.AppLanguage
import com.example.ui.screens.OwnerAccountChannelDeviceActivityScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OwnerAccountChannelDeviceActivityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var repo: TuboxRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TuboxRepository(
            dao = db.tuboxDao(),
            prefs = UserPreferencesDataStore(context),
            aiKeyStore = AiSecureKeyStore(context),
            appContext = context
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun timeWindow_kpis_and_multi_login_deduplication_are_strictly_accurate() = runTest {
        val dao = db.tuboxDao()
        dao.upsertAuthGovernanceConfig(com.example.data.local.AuthGovernanceConfigEntity(id = 1, requireOtpOnNewDeviceSignIn = false))
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()

        // 1. Register 1 mobile user + 1 google user right now (Today)
        val mobileUser = repo.registerWithMobilePassword(
            fullName = "Rahim Uddin",
            phoneNumber = "+8801711002233",
            password = "9482",
            confirmPassword = "9482"
        ).getOrThrow()

        val googleUser = repo.signInWithFirebaseGoogle(
            GoogleAuthProfile(
                uid = "g_uid_101",
                displayName = "Sumaiya Akter",
                email = "sumaiya.test@gmail.com",
                photoUrl = ""
            )
        ).getOrThrow()

        // Multiple sign-ins by the SAME mobile user must NEVER inflate newRegistrations or totalAccounts
        repo.loginWithMobilePassword("+8801711002233", "9482").getOrThrow()
        repo.loginWithMobilePassword("+8801711002233", "9482").getOrThrow()

        // 2. Seed historical records: 1 user + channel 10 days ago, 1 user + channel 22 days ago
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val oldUser10d = UserEntity(
            id = "u_hist_10d",
            displayName = "Old Creator 10d",
            phoneNumber = "+8801811001010",
            authProvider = "MOBILE_OTP",
            createdAt = now - 10L * dayMs
        )
        val oldUser22d = UserEntity(
            id = "u_hist_22d",
            displayName = "Old Creator 22d",
            email = "old22@gmail.com",
            googleAccountId = "g_old_22",
            authProvider = "GOOGLE",
            createdAt = now - 22L * dayMs
        )
        dao.upsertUser(oldUser10d)
        dao.upsertUser(oldUser22d)
        dao.upsertChannel(
            ChannelEntity(
                id = "ch_hist_10d",
                ownerUserId = oldUser10d.id,
                name = "History Vision 10D",
                handle = "@Hist10",
                phone = oldUser10d.phoneNumber,
                email = "hist10@youdvd.com",
                category = "General",
                channelType = com.example.model.ChannelType.CREATOR,
                location = "Bangladesh",
                createdAt = now - 10L * dayMs,
                isVerified = true
            )
        )
        dao.upsertChannel(
            ChannelEntity(
                id = "ch_hist_22d",
                ownerUserId = oldUser22d.id,
                name = "Legacy Studio 22D",
                handle = "@Leg22",
                phone = "",
                email = oldUser22d.email,
                category = "General",
                channelType = com.example.model.ChannelType.CREATOR,
                location = "India",
                createdAt = now - 22L * dayMs,
                isVerified = false
            )
        )

        val users = dao.getAllUsersSync()
        val channels = dao.getAllChannelsSync()
        val events = dao.getAllOwnerActivityEventsSync()
        val sessions = dao.getAllDeviceSessionsSync()

        // Check TODAY (1d)
        val stateToday = OwnerActivityEngine.buildDashboardState(
            users = users,
            channels = channels,
            verifications = emptyList(),
            appDevices = emptyList(),
            deviceSessions = sessions,
            baselines = dao.getAllImmutableBaselinesSync(),
            changeHistory = emptyList(),
            activityEvents = events,
            savedReports = emptyList(),
            selectedRange = ActivityTimeRange.TODAY,
            nowMs = now
        )
        assertEquals(5, stateToday.totalAccounts) // owner + mobileUser + googleUser + 2 hist
        assertEquals(3, stateToday.periodMetrics.newRegistrations) // owner + mobileUser + googleUser (NOT +2 extra logins!)
        assertEquals(1, stateToday.periodMetrics.mobileRegistrations)
        assertEquals(1, stateToday.periodMetrics.googleRegistrations)
        assertTrue(
            "Multiple sign-ins must be summed accurately without duplicating accounts",
            stateToday.periodMetrics.totalSignIns >= 5 // owner + mob reg + google + 2 repeat logins
        )

        // Check 15 DAYS vs 30 DAYS
        val state15d = OwnerActivityEngine.buildDashboardState(
            users = users,
            channels = channels,
            verifications = emptyList(),
            appDevices = emptyList(),
            deviceSessions = sessions,
            baselines = emptyList(),
            changeHistory = emptyList(),
            activityEvents = events,
            savedReports = emptyList(),
            selectedRange = ActivityTimeRange.DAYS_15,
            nowMs = now
        )
        assertEquals(4, state15d.periodMetrics.newRegistrations)
        assertEquals(1, state15d.periodMetrics.newChannels)

        val state30d = OwnerActivityEngine.buildDashboardState(
            users = users,
            channels = channels,
            verifications = emptyList(),
            appDevices = emptyList(),
            deviceSessions = sessions,
            baselines = emptyList(),
            changeHistory = emptyList(),
            activityEvents = events,
            savedReports = emptyList(),
            selectedRange = ActivityTimeRange.DAYS_30,
            nowMs = now
        )
        assertEquals(5, state30d.periodMetrics.newRegistrations)
        assertEquals(2, state30d.periodMetrics.newChannels)
        assertEquals(1, state30d.verifiedChannels)
    }

    @Test
    fun channel_search_real_fields_and_time_window_filter_without_fake_data() = runTest {
        val dao = db.tuboxDao()
        val dayMs = 86_400_000L

        val owner = repo.registerWithMobilePassword(
            fullName = "Karim Mia",
            phoneNumber = "+8801700998877",
            password = "5511",
            confirmPassword = "5511"
        ).getOrThrow()

        // Create channel then clear optional location/email in DB to ensure missing fields are NOT invented
        val ch = repo.createChannel(
            ownerUserId = owner.id,
            name = "Padma Cineplex",
            phone = "+8801700998877",
            email = "padma@youdvd.com"
        ).getOrThrow()
        dao.upsertChannel(ch.copy(email = "", location = ""))
        val now = System.currentTimeMillis()

        // Older channel outside 7d
        dao.upsertChannel(
            ChannelEntity(
                id = "ch_old_outside",
                ownerUserId = owner.id,
                name = "Old Archive TV",
                handle = "@OldArch",
                phone = owner.phoneNumber,
                email = "",
                category = "General",
                channelType = com.example.model.ChannelType.CREATOR,
                location = "Malaysia",
                createdAt = now - 12L * dayMs
            )
        )

        val state = OwnerActivityEngine.buildDashboardState(
            users = dao.getAllUsersSync(),
            channels = dao.getAllChannelsSync(),
            verifications = emptyList(),
            appDevices = emptyList(),
            deviceSessions = dao.getAllDeviceSessionsSync(),
            baselines = emptyList(),
            changeHistory = emptyList(),
            activityEvents = emptyList(),
            savedReports = emptyList(),
            selectedRange = ActivityTimeRange.DAYS_7,
            nowMs = now
        )

        val padmaRow = state.channels.first { it.channelId == ch.id }
        assertEquals("", padmaRow.email)
        assertEquals("", padmaRow.country)
        assertEquals("", padmaRow.division)
        assertEquals("", padmaRow.city)
        assertEquals("", padmaRow.fullAddress)

        // Search + 7d time filter finds Padma Cineplex by name/ID/mobile, excludes 12d old channel
        val byName = OwnerActivityEngine.filterChannels(state.channels, "Padma", ActivityTimeRange.DAYS_7, now)
        assertEquals(1, byName.size)
        assertEquals(ch.id, byName.first().channelId)

        val byId = OwnerActivityEngine.filterChannels(state.channels, ch.id, ActivityTimeRange.DAYS_7, now)
        assertEquals(1, byId.size)

        val excludedByWindow = OwnerActivityEngine.filterChannels(state.channels, "Old Archive", ActivityTimeRange.DAYS_7, now)
        assertTrue(excludedByWindow.isEmpty())

        val includedIn15d = OwnerActivityEngine.filterChannels(state.channels, "Old Archive", ActivityTimeRange.DAYS_15, now)
        assertEquals(1, includedIn15d.size)
    }

    @Test
    fun credentials_pin_otp_hash_never_appear_in_details_baselines_csv_or_pdf() = runTest {
        val dao = db.tuboxDao()
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()

        val secretPin = "948271"
        val user = repo.registerWithMobilePassword(
            fullName = "Security Audit User",
            phoneNumber = "+8801911223344",
            password = secretPin,
            confirmPassword = secretPin
        ).getOrThrow()

        val savedUser = dao.getUserById(user.id)!!
        assertTrue("Password hash must be stored hashed in UserEntity", savedUser.passwordHash.isNotBlank())

        val state = OwnerActivityEngine.buildDashboardState(
            users = dao.getAllUsersSync(),
            channels = dao.getAllChannelsSync(),
            verifications = emptyList(),
            appDevices = emptyList(),
            deviceSessions = dao.getAllDeviceSessionsSync(),
            baselines = dao.getAllImmutableBaselinesSync(),
            changeHistory = dao.getAllRecordChangeHistorySync(),
            activityEvents = dao.getAllOwnerActivityEventsSync(),
            savedReports = emptyList(),
            selectedRange = ActivityTimeRange.TODAY
        )

        val accountRow = state.accounts.first { it.userId == user.id }
        val rowDump = accountRow.toString()
        assertFalse(rowDump.contains(secretPin))
        assertFalse(rowDump.contains(savedUser.passwordHash))

        val baseline = state.baselines.first { it.baselineId == "acc_${user.id}" }
        assertFalse(baseline.toString().contains(secretPin))
        assertFalse(baseline.toString().contains(savedUser.passwordHash))

        val csv = OwnerActivityEngine.buildReportCsv(state, ActivityTimeRange.TODAY, AppLanguage.ENGLISH)
        assertFalse("CSV must NEVER expose PIN", csv.contains(secretPin))
        assertFalse("CSV must NEVER expose passwordHash", csv.contains(savedUser.passwordHash))

        val savedReport = repo.ownerGenerateAndSaveActivityReport(
            actingUserId = owner.id,
            context = context,
            range = ActivityTimeRange.TODAY,
            format = ReportFormatOption.BOTH,
            language = AppLanguage.ENGLISH
        ).getOrThrow()
        val pdfBytes = File(savedReport.pdfFilePath).readBytes().decodeToString()
        assertFalse("PDF must NEVER expose PIN", pdfBytes.contains(secretPin))
        assertFalse("PDF must NEVER expose passwordHash", pdfBytes.contains(savedUser.passwordHash))
    }

    @Test
    fun multi_account_per_device_sessions_and_owner_only_termination_with_heartbeat_persistence() = runTest {
        val dao = db.tuboxDao()
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()

        val userA = repo.signInWithGoogleProfile("Creator Alpha", "alpha.multi@gmail.com").getOrThrow()
        val chA = repo.createChannel(userA.id, "Alpha Tube", "+8801711555111", "alpha.multi@gmail.com").getOrThrow()
        val userB = repo.signInWithGoogleProfile("Viewer Beta", "beta.multi@gmail.com").getOrThrow()

        val sessions = dao.getAllDeviceSessionsSync()
        val sessionA = sessions.firstOrNull { it.userId == userA.id }
        val sessionB = sessions.firstOrNull { it.userId == userB.id }
        assertNotNull("Session A on shared device must be tracked separately", sessionA)
        assertNotNull("Session B on shared device must be tracked separately", sessionB)
        assertEquals(sessionA!!.deviceId, sessionB!!.deviceId)
        assertEquals(chA.id, sessionA.channelId)
        assertEquals("Alpha Tube", sessionA.channelName)

        // Non-owner must be rejected with SecurityException
        val nonOwnerEnd = repo.ownerEndDeviceSession(userA.id, sessionA.sessionId)
        assertTrue(nonOwnerEnd.isFailure)
        assertTrue(nonOwnerEnd.exceptionOrNull() is SecurityException)

        // Owner terminates ONLY Session A
        repo.ownerEndDeviceSession(owner.id, sessionA.sessionId).getOrThrow()
        val afterEndA = dao.getDeviceSessionById(sessionA.sessionId)!!
        val afterEndB = dao.getDeviceSessionById(sessionB.sessionId)!!
        assertFalse(afterEndA.isSessionActive)
        assertTrue(afterEndA.endedByOwnerAtMs > 0L)
        assertTrue("Other account session on same device remains active", afterEndB.isSessionActive)

        // Passive heartbeat must NOT auto-reactivate an Owner-ended session
        repo.registerOrHeartbeatDevice(
            deviceId = sessionA.deviceId,
            deviceName = sessionA.deviceModel,
            osVersion = sessionA.osVersion,
            actingUserId = userA.id
        )
        val afterHeartbeatA = dao.getDeviceSessionById(sessionA.sessionId)!!
        assertFalse("Passive heartbeat must keep Owner-ended session inactive", afterHeartbeatA.isSessionActive)

        // Verify activity log recorded DEVICE_SESSION_ENDED
        val events = dao.getAllOwnerActivityEventsSync()
        assertTrue(events.any { it.eventType == "DEVICE_SESSION_ENDED" && it.userId == userA.id })

        // Owner can reactivate session explicitly
        repo.ownerReactivateDeviceSession(owner.id, sessionA.sessionId, sessionA.deviceId).getOrThrow()
        assertTrue(dao.getDeviceSessionById(sessionA.sessionId)!!.isSessionActive)
    }

    @Test
    fun immutable_baselines_preserve_original_values_and_track_subsequent_edits() = runTest {
        val dao = db.tuboxDao()
        val creator = repo.registerWithMobilePassword(
            fullName = "Original Owner Name",
            phoneNumber = "+8801722334455",
            password = "3344",
            confirmPassword = "3344"
        ).getOrThrow()

        val channel = repo.createChannel(
            ownerUserId = creator.id,
            name = "Original Channel Name",
            phone = "+8801722334455",
            email = "orig@youdvd.com"
        ).getOrThrow()

        val initialBaseline = dao.getAllImmutableBaselinesSync().first { it.baselineId == "ch_${channel.id}" }
        assertEquals("Original Channel Name", initialBaseline.channelName)
        assertEquals("orig@youdvd.com", initialBaseline.email)

        // Edit channel profile
        repo.updateChannelProfile(
            channelId = channel.id,
            name = "Renamed Channel TV",
            handle = "@RenamedTV",
            description = "Updated description",
            category = "News",
            location = "United Kingdom",
            avatarUri = "",
            bannerUri = ""
        ).getOrThrow()

        // Submit KYC twice to test verification change diffs
        repo.submitChannelVerification(
            channelId = channel.id,
            ownerUserId = creator.id,
            channelName = "Renamed Channel TV",
            ownerFullName = "Original Owner Name",
            nidCardNumber = "NID-99887766",
            nidFrontImageUri = "front.jpg",
            countryName = "United Kingdom",
            divisionCity = "London",
            thanaPostVillage = "Camden",
            divisionOrState = "England",
            districtOrCity = "London",
            thanaOrLocalArea = "Camden"
        ).getOrThrow()

        repo.submitChannelVerification(
            channelId = channel.id,
            ownerUserId = creator.id,
            channelName = "Renamed Channel TV",
            ownerFullName = "Updated Legal Name",
            nidCardNumber = "NID-99887766",
            nidFrontImageUri = "front.jpg",
            countryName = "Canada",
            divisionCity = "Toronto",
            thanaPostVillage = "Downtown",
            divisionOrState = "Ontario",
            districtOrCity = "Toronto",
            thanaOrLocalArea = "Downtown"
        ).getOrThrow()

        // Immutable baseline MUST STILL hold ORIGINAL values
        val baselineAfterEdits = dao.getAllImmutableBaselinesSync().first { it.baselineId == "ch_${channel.id}" }
        assertEquals("Original Channel Name", baselineAfterEdits.channelName)
        assertEquals("orig@youdvd.com", baselineAfterEdits.email)
        assertEquals("Bangladesh", baselineAfterEdits.countryName)

        // Change history must record the diffs
        val history = dao.getAllRecordChangeHistorySync().filter { it.channelId == channel.id }
        assertTrue(history.any { it.fieldName == "channelName" && it.oldValue == "Original Channel Name" && it.newValue == "Renamed Channel TV" })
        assertTrue(history.any { it.fieldName == "countryName" && it.oldValue == "United Kingdom" && it.newValue == "Canada" })
    }

    @Test
    fun pdf_and_csv_reports_persist_on_disk_and_in_room_with_fileprovider_uri() = runTest {
        val dao = db.tuboxDao()
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val user = repo.signInWithGoogleProfile("Report Creator", "report@youdvd.com").getOrThrow()
        repo.createChannel(user.id, "Report Studio", "+8801711777888", "report@youdvd.com").getOrThrow()

        val saved = repo.ownerGenerateAndSaveActivityReport(
            actingUserId = owner.id,
            context = context,
            range = ActivityTimeRange.DAYS_7,
            format = ReportFormatOption.BOTH,
            language = AppLanguage.BENGALI
        ).getOrThrow()

        val pdfFile = File(saved.pdfFilePath)
        val csvFile = File(saved.csvFilePath)
        assertTrue("PDF report file must exist on disk", pdfFile.exists() && pdfFile.length() > 100L)
        assertTrue("CSV report file must exist on disk", csvFile.exists() && csvFile.length() > 50L)

        val pdfHeader = pdfFile.inputStream().use { it.readNBytes(4).decodeToString() }
        assertEquals("%PDF", pdfHeader)

        val csvText = csvFile.readText(Charsets.UTF_8)
        assertTrue(csvText.contains("অ্যাকাউন্ট, চ্যানেল ও ডিভাইস কার্যক্রম"))
        assertTrue(csvText.contains("Report Studio"))

        val storedList = dao.getAllSavedActivityReportsSync()
        assertTrue(storedList.any { it.reportId == saved.reportId })

        val uri = OwnerActivityEngine.getShareUriForFile(context, saved.pdfFilePath)
        assertNotNull("FileProvider share URI must be generated without storage permission", uri)
        assertTrue(uri.toString().contains("fileprovider"))
    }

    @Test
    fun single_language_switching_and_no_monetization_in_saved_records_ui_test() {
        // 1. Strict single-language purity assertion
        val bn = OwnerActivityStrings.forLanguage(AppLanguage.BENGALI)
        val en = OwnerActivityStrings.forLanguage(AppLanguage.ENGLISH)
        val bengaliRegex = Regex("[\\u0980-\\u09FF]")
        assertFalse("English UI pack must contain zero Bengali characters", bengaliRegex.containsMatchIn(en.toString()))
        assertTrue("Bengali title must match spec", bn.sectionTitle == "অ্যাকাউন্ট, চ্যানেল ও ডিভাইস কার্যক্রম")
        assertTrue("English title must match spec", en.sectionTitle == "Account, Channel & Device Activity")

        // 2. Compose UI integration using ViewModel
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            val cfg = PlatformConfigEntity()
            vm.repository.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
            val creator = vm.repository.signInWithGoogleProfile("UI Test User", "uitest@youdvd.com").getOrThrow()
            vm.repository.createChannel(creator.id, "UI Test Channel", "+8801711444555", "uitest@youdvd.com").getOrThrow()
        }

        var currentLang by mutableStateOf(AppLanguage.BENGALI)
        composeRule.setContent {
            TuboxTheme {
                OwnerAccountChannelDeviceActivityScreen(
                    vm = vm,
                    language = currentLang
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 8000L) {
            ShadowLooper.idleMainLooper()
            vm.ownerActivityDashboardState.value.channels.any { it.channelName == "UI Test Channel" } &&
                composeRule.onAllNodesWithText("অ্যাকাউন্ট, চ্যানেল ও ডিভাইস কার্যক্রম").fetchSemanticsNodes().isNotEmpty()
        }

        // Bengali mode check
        composeRule.onNodeWithText("অ্যাকাউন্ট, চ্যানেল ও ডিভাইস কার্যক্রম").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_total_accounts").assertIsDisplayed()
        composeRule.onNodeWithTag("kpi_active_devices").assertIsDisplayed()

        // Navigate to Saved Immutable Records via top nav strip and verify zero monetization approval/payment buttons
        composeRule.onNodeWithTag("activity_nav_strip").performScrollToNode(hasTestTag("activity_nav_saved_records"))
        composeRule.onNodeWithTag("activity_nav_saved_records").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("activity_saved_records_subscreen").assertIsDisplayed()
        composeRule.onNodeWithText(bn.originalBaselineBadge, substring = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("মনিটাইজেশন", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Monetization", substring = true).fetchSemanticsNodes().isEmpty())

        // Navigate back to dashboard and switch language to English
        composeRule.onNodeWithTag("activity_subscreen_back_btn").performClick()
        composeRule.waitForIdle()
        currentLang = AppLanguage.ENGLISH
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Account, Channel & Device Activity").assertIsDisplayed()
        composeRule.onNodeWithText("Total Accounts").assertIsDisplayed()
        assertTrue(
            "English dashboard must not leave stale Bengali heading",
            composeRule.onAllNodesWithText("অ্যাকাউন্ট, চ্যানেল ও ডিভাইস কার্যক্রম").fetchSemanticsNodes().isEmpty()
        )
    }
}
