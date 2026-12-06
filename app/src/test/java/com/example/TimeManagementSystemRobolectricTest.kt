package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.TimeManagementEngine
import com.example.data.local.OwnerTimeFeatureConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserEntity
import com.example.data.local.UserTimeManagementProfileEntity
import com.example.data.repository.TimeManagementRepository
import com.example.localization.TimeManagementStrings
import com.example.model.AppLanguage
import com.example.model.GoalScope
import com.example.model.TimeItemType
import com.example.model.TimeManagementFeatureKey
import com.example.model.WatchBlockReason
import com.example.ui.screens.OwnerTimeManagementSection
import com.example.ui.screens.TimeManagementDashboardScreen
import com.example.ui.screens.VideoPlaybackTimeBlockOverlay
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TimeManagementSystemRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var tmRepo: TimeManagementRepository

    private val ownerUser = UserEntity(
        id = "owner_tubox_root",
        displayName = "YOU DVD Owner",
        email = "jabedkawsar055@gmail.com",
        phoneNumber = "+8801700000001",
        authProvider = "OWNER_MASTER",
        isAdmin = false,
        isAppOwner = true
    )

    private val regularAdmin = UserEntity(
        id = "admin_tubox_root",
        displayName = "Platform Admin",
        email = "admin@youdvd.app",
        phoneNumber = "+8801700000002",
        authProvider = "ADMIN_LOCAL",
        isAdmin = true,
        isAppOwner = false
    )

    private val userA = UserEntity(
        id = "user_alpha_01",
        displayName = "User Alpha",
        email = "alpha@youdvd.app",
        phoneNumber = "+8801800000001",
        authProvider = "GOOGLE_LOCAL"
    )

    private val userB = UserEntity(
        id = "user_beta_02",
        displayName = "User Beta",
        email = "beta@youdvd.app",
        phoneNumber = "+8801800000002",
        authProvider = "GOOGLE_LOCAL"
    )

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tmRepo = TimeManagementRepository(db.timeManagementDao(), db.tuboxDao())
        runBlocking {
            db.tuboxDao().upsertUser(ownerUser)
            db.tuboxDao().upsertUser(regularAdmin)
            db.tuboxDao().upsertUser(userA)
            db.tuboxDao().upsertUser(userB)
            db.timeManagementDao().upsertOwnerFeatureConfig(OwnerTimeFeatureConfigEntity(id = 1))
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun migration_21_to_22_creates_all_time_management_tables_preserving_existing_data() {
        val dbName = "migration_21_22_test_${System.nanoTime()}.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(21) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS users (id TEXT NOT NULL PRIMARY KEY, displayName TEXT NOT NULL)")
                        db.execSQL("INSERT INTO users (id, displayName) VALUES ('u1', 'Existing User')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val sqlite = helper.writableDatabase
        TuboxDatabase.MIGRATION_21_22.migrate(sqlite)

        listOf(
            "owner_time_feature_config",
            "user_time_management_profiles",
            "user_time_management_items",
            "user_daily_time_logs",
            "user_focus_sessions"
        ).forEach { table ->
            val cursor = sqlite.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'")
            assertTrue("Missing migrated table $table", cursor.moveToFirst())
            cursor.close()
        }

        val userCursor = sqlite.query("SELECT displayName FROM users WHERE id = 'u1'")
        assertTrue(userCursor.moveToFirst())
        assertEquals("Existing User", userCursor.getString(0))
        userCursor.close()
        helper.close()
    }

    @Test
    fun owner_toggle_off_hides_feature_preserves_data_and_turn_on_restores_intact() = runBlocking {
        // User A creates a personal Daily Routine item
        val created = tmRepo.upsertUserItem(
            requestingUserId = userA.id,
            featureKey = TimeManagementFeatureKey.DAILY_ROUTINE,
            itemType = TimeItemType.ROUTINE,
            title = "Morning Fajr & Study",
            startMinuteOfDay = 5 * 60 + 30,
            endMinuteOfDay = 6 * 60 + 30,
            targetMinutes = 60
        )
        assertTrue(created.isSuccess)

        // Owner turns OFF Daily Routine
        val offResult = tmRepo.ownerSetFeatureEnabled(ownerUser.id, TimeManagementFeatureKey.DAILY_ROUTINE, false)
        assertTrue(offResult.isSuccess)
        assertFalse(tmRepo.isFeatureEnabledSync(TimeManagementFeatureKey.DAILY_ROUTINE))

        // Attempting new writes while feature is OFF is blocked, yet saved data stays intact!
        val blockedCreate = tmRepo.upsertUserItem(
            requestingUserId = userA.id,
            featureKey = TimeManagementFeatureKey.DAILY_ROUTINE,
            itemType = TimeItemType.ROUTINE,
            title = "Should Fail While Off"
        )
        assertTrue(blockedCreate.isFailure)
        val itemsWhileOff = db.timeManagementDao().getUserItemsSync(userA.id)
        assertEquals(1, itemsWhileOff.size)
        assertEquals("Morning Fajr & Study", itemsWhileOff.first().title)

        // Owner turns Daily Routine back ON -> original data restores untouched
        val onResult = tmRepo.ownerSetFeatureEnabled(ownerUser.id, TimeManagementFeatureKey.DAILY_ROUTINE, true)
        assertTrue(onResult.isSuccess)
        assertTrue(tmRepo.isFeatureEnabledSync(TimeManagementFeatureKey.DAILY_ROUTINE))
        val itemsAfterOn = db.timeManagementDao().getUserItemsSync(userA.id)
        assertEquals(1, itemsAfterOn.size)
        assertEquals("Morning Fajr & Study", itemsAfterOn.first().title)
    }

    @Test
    fun non_owner_and_admin_cannot_toggle_owner_feature_switches() = runBlocking {
        val userAttempt = tmRepo.ownerSetFeatureEnabled(userA.id, TimeManagementFeatureKey.FOCUS_TIMER, false)
        assertTrue(userAttempt.isFailure)
        assertTrue(userAttempt.exceptionOrNull() is SecurityException)

        val adminAttempt = tmRepo.ownerSetFeatureEnabled(regularAdmin.id, TimeManagementFeatureKey.FOCUS_TIMER, false)
        assertTrue(adminAttempt.isFailure)
        assertTrue(adminAttempt.exceptionOrNull() is SecurityException)

        assertTrue(tmRepo.isFeatureEnabledSync(TimeManagementFeatureKey.FOCUS_TIMER))
    }

    @Test
    fun user_crud_for_routine_study_work_goal_and_reminder_works_and_isolates_users() = runBlocking {
        val routine = tmRepo.upsertUserItem(
            requestingUserId = userA.id,
            featureKey = TimeManagementFeatureKey.DAILY_ROUTINE,
            itemType = TimeItemType.ROUTINE,
            title = "Evening Walk",
            targetMinutes = 30
        ).getOrThrow()

        val edited = tmRepo.upsertUserItem(
            requestingUserId = userA.id,
            featureKey = TimeManagementFeatureKey.DAILY_ROUTINE,
            itemType = TimeItemType.ROUTINE,
            title = "Evening Jogging",
            targetMinutes = 40,
            existingItemId = routine.id
        ).getOrThrow()
        assertEquals("Evening Jogging", edited.title)
        assertEquals(40, edited.targetMinutes)

        tmRepo.upsertUserItem(
            requestingUserId = userA.id,
            featureKey = TimeManagementFeatureKey.STUDY_TIME,
            itemType = TimeItemType.STUDY,
            title = "Physics Chapter 3",
            categoryOrSubject = "Physics",
            targetMinutes = 45
        ).getOrThrow()

        tmRepo.upsertUserItem(
            requestingUserId = userA.id,
            featureKey = TimeManagementFeatureKey.WORK_SCHEDULE,
            itemType = TimeItemType.WORK,
            title = "Sprint Design Review",
            targetMinutes = 60
        ).getOrThrow()

        tmRepo.upsertUserItem(
            requestingUserId = userA.id,
            featureKey = TimeManagementFeatureKey.GOAL_TRACKER,
            itemType = TimeItemType.GOAL,
            title = "Finish Weekly Reading",
            goalScope = GoalScope.WEEKLY,
            targetMinutes = 120
        ).getOrThrow()

        tmRepo.upsertUserItem(
            requestingUserId = userA.id,
            featureKey = TimeManagementFeatureKey.REMINDER_SYSTEM,
            itemType = TimeItemType.REMINDER,
            title = "Hydration Check",
            targetMinutes = 5
        ).getOrThrow()

        // Cross-user isolation: User B CANNOT edit or delete User A's items
        val crossEdit = tmRepo.upsertUserItem(
            requestingUserId = userB.id,
            featureKey = TimeManagementFeatureKey.DAILY_ROUTINE,
            itemType = TimeItemType.ROUTINE,
            title = "Tampered",
            existingItemId = routine.id
        )
        assertTrue(crossEdit.isFailure)
        assertTrue(crossEdit.exceptionOrNull() is SecurityException)

        val crossToggle = tmRepo.toggleItemCompleted(userB.id, routine.id, true)
        assertTrue(crossToggle.isFailure)
        assertTrue(crossToggle.exceptionOrNull() is SecurityException)

        val crossDelete = tmRepo.deleteItem(userB.id, routine.id)
        assertTrue(crossDelete.isFailure)
        assertTrue(crossDelete.exceptionOrNull() is SecurityException)

        assertEquals(0, db.timeManagementDao().getUserItemsSync(userB.id).size)
        assertEquals(5, db.timeManagementDao().getUserItemsSync(userA.id).size)

        // User A completes and then deletes routine
        tmRepo.toggleItemCompleted(userA.id, routine.id, true).getOrThrow()
        tmRepo.deleteItem(userA.id, routine.id).getOrThrow()
        assertEquals(4, db.timeManagementDao().getUserItemsSync(userA.id).size)
    }

    @Test
    fun seven_day_rolling_history_rolls_off_on_day_eight_unless_user_consents_to_archive() = runBlocking {
        val baseEpochDay = 20_000L
        val msPerDay = 86_400_000L
        val tz = TimeZone.getTimeZone("UTC")
        fun utcTs(epochDay: Long): Long = epochDay * msPerDay + 12 * 3_600_000L

        // Verify roundtrip
        assertEquals(baseEpochDay, TimeManagementEngine.epochDayFromTimestampMs(utcTs(baseEpochDay), tz))

        // Populate Days 0..6 (7 days inclusive ending at baseEpochDay + 6)
        for (offset in 0L..6L) {
            val dayEpoch = baseEpochDay + offset
            val key = TimeManagementEngine.epochDayToDateKey(dayEpoch)
            val log = tmRepo.getOrCreateDailyLog(userA.id, key, dayEpoch, nowMs = utcTs(dayEpoch))
            db.timeManagementDao().upsertDailyLog(
                log.copy(videoWatchSeconds = (offset + 1) * 600L, focusMinutesCompleted = 25)
            )
        }
        val active7 = db.timeManagementDao().getActiveDailyLogsSync(userA.id)
        assertEquals(7, active7.size)

        // Day 8 arrives (today = baseEpochDay + 7) without archive consent -> Day 1 (baseEpochDay) is removed
        val day8Epoch = baseEpochDay + 7L
        tmRepo.enforceSevenDayRollingRetention(userA.id, todayEpochDay = day8Epoch)
        val afterDay8NoArchive = db.timeManagementDao().getActiveDailyLogsSync(userA.id)
        assertEquals(6, afterDay8NoArchive.size)
        assertFalse(afterDay8NoArchive.any { it.dateEpochDay == baseEpochDay })
        assertEquals(0, db.timeManagementDao().getArchivedDailyLogsSync(userA.id).size)

        // Now User A turns ON Personal Archive Consent -> Day 9 moves Day 2 (baseEpochDay + 1) to Personal Archive
        tmRepo.setPersonalArchiveConsent(userA.id, consentEnabled = true)
        tmRepo.enforceSevenDayRollingRetention(userA.id, todayEpochDay = baseEpochDay + 8L)
        val activeAfterArchive = db.timeManagementDao().getActiveDailyLogsSync(userA.id)
        val archivedLogs = db.timeManagementDao().getArchivedDailyLogsSync(userA.id)
        assertEquals(5, activeAfterArchive.size)
        assertEquals(1, archivedLogs.size)
        assertEquals(baseEpochDay + 1L, archivedLogs.first().dateEpochDay)
    }

    @Test
    fun watch_limit_and_schedule_block_videos_override_temporarily_unlocks_and_midnight_unblocks() = runBlocking {
        val ownerMap = TimeManagementFeatureKey.defaultAllEnabledMap()
        val profile = UserTimeManagementProfileEntity(
            userId = userA.id,
            dailyWatchLimitMinutes = 30,
            warningBeforeLimitMinutes = 5,
            emergencyOverrideDurationMinutes = 10,
            manualScheduleEnabled = false
        )
        val nowMs = 1_750_000_000_000L
        val epochDay = TimeManagementEngine.epochDayFromTimestampMs(nowMs)
        val todayKey = TimeManagementEngine.epochDayToDateKey(epochDay)

        // 1. At 26 minutes -> allowed + warning triggers
        val logWarning = tmRepo.recordVideoWatchSeconds(userA.id, 26L * 60L, isShort = true, nowMs = nowMs)
        val warnDecision = TimeManagementEngine.evaluateVideoAccess(ownerMap, profile, logWarning, nowMs = nowMs)
        assertTrue(warnDecision.allowedToPlayVideos)
        assertTrue(warnDecision.shouldShowWarning)

        // 2. At 30 minutes -> blocked for DAILY_LIMIT_REACHED
        val logBlocked = tmRepo.recordVideoWatchSeconds(userA.id, 4L * 60L, isShort = false, nowMs = nowMs)
        val blockedDecision = TimeManagementEngine.evaluateVideoAccess(ownerMap, profile, logBlocked, nowMs = nowMs)
        assertFalse(blockedDecision.allowedToPlayVideos)
        assertEquals(WatchBlockReason.DAILY_LIMIT_REACHED, blockedDecision.blockReason)
        assertEquals(30L * 60L, blockedDecision.usedWatchSecondsToday)

        // 3. Emergency Override unlocks for 10 min, then re-blocks after expiry
        val overrideProfile = profile.copy(overrideExpiresAtMs = nowMs + 10 * 60_000L)
        val unlockedDecision = TimeManagementEngine.evaluateVideoAccess(ownerMap, overrideProfile, logBlocked, nowMs = nowMs + 60_000L)
        assertTrue(unlockedDecision.allowedToPlayVideos)
        assertTrue(unlockedDecision.overrideActive)

        val expiredDecision = TimeManagementEngine.evaluateVideoAccess(ownerMap, overrideProfile, logBlocked, nowMs = nowMs + 11 * 60_000L)
        assertFalse(expiredDecision.allowedToPlayVideos)
        assertFalse(expiredDecision.overrideActive)

        // 4. Next day (midnight rollover) -> Automatic Unblocking restores access (0 watch seconds)
        val nextDayMs = nowMs + 86_400_000L
        val nextDayEpoch = TimeManagementEngine.epochDayFromTimestampMs(nextDayMs)
        val nextDayKey = TimeManagementEngine.epochDayToDateKey(nextDayEpoch)
        val nextDayLog = tmRepo.getOrCreateDailyLog(userA.id, nextDayKey, nextDayEpoch, nowMs = nextDayMs)
        assertEquals(0L, nextDayLog.videoWatchSeconds)
        assertTrue(nextDayKey != todayKey)
        val nextDayDecision = TimeManagementEngine.evaluateVideoAccess(ownerMap, profile, nextDayLog, nowMs = nextDayMs)
        assertTrue(nextDayDecision.allowedToPlayVideos)

        // 5. Idempotency check on same dayKey: offline multiple heartbeats accumulate into single row
        tmRepo.recordVideoWatchSeconds(userA.id, 45L, isShort = true, nowMs = nextDayMs)
        tmRepo.recordVideoWatchSeconds(userA.id, 15L, isShort = false, nowMs = nextDayMs)
        val rows = db.timeManagementDao().getActiveDailyLogsSync(userA.id).filter { it.dateKey == nextDayKey }
        assertEquals(1, rows.size)
        assertEquals(60L, rows.first().videoWatchSeconds)
    }

    @Test
    fun owner_panel_only_exposes_feature_switches_and_hides_user_personal_data_in_ui() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)

        runBlocking<Unit> {
            // Seed secret personal routine in DB for userA
            vm.timeManagementRepository.upsertUserItem(
                requestingUserId = userA.id,
                featureKey = TimeManagementFeatureKey.DAILY_ROUTINE,
                itemType = TimeItemType.ROUTINE,
                title = "SECRET_PRIVATE_ROUTINE_XYZ"
            )
        }

        composeRule.setContent {
            TuboxTheme {
                OwnerTimeManagementSection(vm = vm, language = AppLanguage.ENGLISH, isBn = false)
            }
        }

        composeRule.onNodeWithTag("owner_time_management_section").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_tm_switch_daily_routine").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_time_management_section")
            .performScrollToNode(hasTestTag("owner_tm_switch_automatic_unblocking"))
        composeRule.onNodeWithTag("owner_tm_switch_automatic_unblocking").assertIsDisplayed()
        // Owner panel must NEVER expose any user personal routine text
        composeRule.onAllNodesWithText("SECRET_PRIVATE_ROUTINE_XYZ", substring = true).assertCountEquals(0)
    }

    @Test
    fun user_dashboard_hides_features_turned_off_by_owner_and_shows_when_turned_on() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val singletonDb = TuboxDatabase.getInstance(app)
        val vm = TuboxViewModel(app)

        runBlocking<Unit> {
            singletonDb.tuboxDao().upsertUser(ownerUser)
            TuboxDatabase.ensureDefaultTimeFeatureConfig(singletonDb.timeManagementDao())
            // Turn OFF Focus Timer & Daily Watch Limit as Owner
            vm.timeManagementRepository.ownerSetFeatureEnabled(
                actingUserId = ownerUser.id,
                featureKey = TimeManagementFeatureKey.FOCUS_TIMER,
                enabled = false
            ).getOrThrow()
            vm.timeManagementRepository.ownerSetFeatureEnabled(
                actingUserId = ownerUser.id,
                featureKey = TimeManagementFeatureKey.DAILY_WATCH_LIMIT,
                enabled = false
            ).getOrThrow()
        }

        composeRule.setContent {
            TuboxTheme {
                TimeManagementDashboardScreen(vm = vm)
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("tm_card_focus_timer").assertCountEquals(0)
        composeRule.onAllNodesWithTag("tm_card_daily_watch_limit").assertCountEquals(0)
        composeRule.onNodeWithTag("tm_card_daily_routine").assertIsDisplayed()

        // Now Owner turns Focus Timer back ON -> appears live in User Dashboard
        runBlocking<Unit> {
            vm.timeManagementRepository.ownerSetFeatureEnabled(
                actingUserId = ownerUser.id,
                featureKey = TimeManagementFeatureKey.FOCUS_TIMER,
                enabled = true
            ).getOrThrow()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tm_card_focus_timer").assertIsDisplayed()

        // Restore all features enabled for clean singleton DB state
        runBlocking<Unit> {
            vm.timeManagementRepository.ownerSetAllFeaturesEnabled(ownerUser.id, true)
        }
    }

    @Test
    fun video_block_overlay_offers_emergency_override_and_back_to_home() {
        var backClicked = false
        var overrideClicked = false
        var openTmClicked = false
        val decision = com.example.model.WatchAccessDecision(
            allowedToPlayVideos = false,
            blockReason = WatchBlockReason.DAILY_LIMIT_REACHED,
            usedWatchSecondsToday = 1800L,
            dailyLimitMinutes = 30,
            emergencyOverrideAvailable = true,
            emergencyOverrideMinutes = 10
        )

        composeRule.setContent {
            TuboxTheme {
                VideoPlaybackTimeBlockOverlay(
                    decision = decision,
                    language = AppLanguage.BENGALI,
                    isBn = true,
                    onActivateEmergencyOverride = { overrideClicked = true },
                    onOpenTimeManagement = { openTmClicked = true },
                    onBack = { backClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("video_playback_time_block_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("video_block_emergency_override_btn").performClick()
        composeRule.onNodeWithTag("video_block_open_tm_btn").performClick()
        composeRule.onNodeWithTag("video_block_back_btn").performClick()

        assertTrue(overrideClicked)
        assertTrue(openTmClicked)
        assertTrue(backClicked)
    }

    @Test
    fun multilingual_labels_render_across_bn_en_hi_ur_and_export_json_works() = runBlocking {
        listOf(AppLanguage.BENGALI, AppLanguage.ENGLISH, AppLanguage.HINDI, AppLanguage.URDU).forEach { lang ->
            TimeManagementFeatureKey.entries.forEach { key ->
                assertTrue(TimeManagementStrings.featureTitle(key, lang).isNotBlank())
                assertTrue(TimeManagementStrings.videoBlockedTitle(lang, false).isNotBlank())
            }
        }

        tmRepo.upsertUserItem(
            requestingUserId = userA.id,
            featureKey = TimeManagementFeatureKey.GOAL_TRACKER,
            itemType = TimeItemType.GOAL,
            title = "Exportable Goal",
            goalScope = GoalScope.DAILY
        ).getOrThrow()

        val json = tmRepo.exportUserJson(userA.id)
        assertNotNull(json)
        assertTrue(json.contains("Exportable Goal"))
        assertTrue(json.contains("DAILY"))
    }
}
