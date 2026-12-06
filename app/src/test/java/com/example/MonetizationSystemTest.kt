package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.*
import com.example.data.repository.TuboxRepository
import com.example.localization.MonetizationLocalization
import com.example.localization.TuboxStrings
import com.example.model.*
import com.example.monetization.MonetizationConditionType
import com.example.monetization.MonetizationTimeUnit
import com.example.monetization.MonetizationWindowUnit
import com.example.ui.screens.MonetizationScreen
import com.example.ui.screens.OwnerMonetizationControlScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MonetizationSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var prefs: UserPreferencesDataStore
    private lateinit var repo: TuboxRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = UserPreferencesDataStore(context)
        repo = TuboxRepository(
            dao = db.tuboxDao(),
            prefs = prefs,
            aiKeyStore = AiSecureKeyStore(context),
            appContext = context
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun migration_34_to_35_creates_monetization_tables_and_config_seed() {
        val dbName = "migration_34_35_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(34) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `platform_config` (`id` INTEGER NOT NULL PRIMARY KEY)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val sdb = helper.writableDatabase
            TuboxDatabase.MIGRATION_34_35.migrate(sdb)

            listOf("monetization_config", "monetization_levels", "monetization_applications").forEach { table ->
                sdb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'").use { c ->
                    assertTrue("Missing table $table after MIGRATION_34_35", c.moveToFirst())
                }
            }
            sdb.query("SELECT requiredSubscribers, requiredLongWatchValue, longWatchUnit FROM monetization_config WHERE id = 1").use { c ->
                assertTrue("Expected default row in monetization_config", c.moveToFirst())
                assertEquals(10000, c.getInt(0))
                assertEquals(800, c.getInt(1))
                assertEquals("HOURS", c.getString(2))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun owner_only_rbac_blocks_admin_and_regular_users_across_monetization_apis() = runTest {
        val dao = db.tuboxDao()
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        val admin = UserEntity(
            id = "admin_user_1",
            displayName = "Mod Admin",
            email = "admin@youdvd.app",
            isAdmin = true,
            isAppOwner = false
        )
        val creator = UserEntity(
            id = "creator_user_1",
            displayName = "Creator One",
            email = "creator1@youdvd.app",
            isAdmin = false,
            isAppOwner = false
        )
        dao.upsertUser(admin)
        dao.upsertUser(creator)

        val channel = repo.createChannel(
            ownerUserId = creator.id,
            name = "Creator One TV",
            phone = "+8801700000001",
            email = creator.email
        ).getOrThrow()
        dao.updateChannel(channel.copy(monetizationStatus = MonetizationStatus.PENDING_REVIEW))

        val customConfig = MonetizationConfigEntity(
            id = 1,
            requiredSubscribers = 5000,
            requiredLongWatchValue = 400
        )
        val level = MonetizationLevelEntity(
            id = "lvl_custom",
            nameBn = "কাস্টম",
            nameEn = "Custom Tier",
            requiredSubscribers = 2500
        )

        // Regular user and Admin MUST be blocked
        listOf(creator.id, admin.id, null).forEach { unauthorizedId ->
            assertTrue(repo.ownerSaveMonetizationConfig(unauthorizedId, customConfig).isFailure)
            assertTrue(repo.ownerUpsertMonetizationLevel(unauthorizedId, level).isFailure)
            assertTrue(repo.ownerToggleMonetizationLevel(unauthorizedId, level.id, false).isFailure)
            assertTrue(repo.ownerDeleteMonetizationLevel(unauthorizedId, level.id).isFailure)
            assertTrue(repo.adminReviewMonetization(channel.id, true, "Hack", actingUserId = unauthorizedId).isFailure)
        }

        // Admin calling adminUpdatePlatformConfig CANNOT change monetization thresholds
        val beforePlatform = repo.platformConfig.first()
        repo.adminUpdatePlatformConfig(
            config = beforePlatform.copy(
                minSubscribersForMonetization = 1,
                minWatchHoursForMonetization = 1,
                measurementWindowMonths = 99
            ),
            actingUserId = admin.id
        ).getOrThrow()
        val afterAdminUpdate = repo.platformConfig.first()
        assertEquals(beforePlatform.minSubscribersForMonetization, afterAdminUpdate.minSubscribersForMonetization)
        assertEquals(beforePlatform.minWatchHoursForMonetization, afterAdminUpdate.minWatchHoursForMonetization)
        assertEquals(beforePlatform.measurementWindowMonths, afterAdminUpdate.measurementWindowMonths)

        // App Owner succeeds cleanly and payout/MFS gateway config remains untouched
        repo.ownerSaveMonetizationConfig(owner.id, customConfig).getOrThrow()
        assertEquals(5000, repo.monetizationConfig.first().requiredSubscribers)
        assertEquals(beforePlatform.enabledMfsCsv, repo.platformConfig.first().enabledMfsCsv)
        assertEquals(beforePlatform.enabledBanksCsv, repo.platformConfig.first().enabledBanksCsv)
    }

    @Test
    fun dynamic_rule_toggles_units_and_time_window_affect_summary_immediately() = runTest {
        val dao = db.tuboxDao()
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        val creator = repo.signInWithGoogleProfile("Creator Dynamic", "dyn@youdvd.app").getOrThrow()
        val channel = repo.createChannel(creator.id, "Dynamic TV", "+8801711111111", creator.email).getOrThrow()

        // Seed 1,500 subscribers + 90 minutes of approved Long watch time
        dao.updateChannel(channel.copy(subscriberCount = 1500))
        dao.upsertVideo(
            VideoEntity(
                id = "vid_dyn_long",
                channelId = channel.id,
                title = "Long Tutorial",
                description = "Detailed lesson",
                contentType = ContentType.LONG,
                category = "Education",
                mediaUri = "https://example.com/dyn.mp4",
                videoLanguage = "Bengali",
                durationSeconds = 5400L,
                watchTimeSeconds = 5400L, // 90 minutes = 1.5 hours
                publishStatus = PublishStatus.PUBLISHED,
                isApproved = true
            )
        )

        // Owner enables ONLY Subscribers (1000) and Long Watch Time in MINUTES (60 min), disables Short & Live, 30 DAYS window
        repo.ownerSaveMonetizationConfig(
            actingUserId = owner.id,
            config = MonetizationConfigEntity(
                id = 1,
                subscribersEnabled = true,
                requiredSubscribers = 1000,
                longWatchTimeEnabled = true,
                requiredLongWatchValue = 60,
                longWatchUnit = MonetizationTimeUnit.MINUTES.code,
                shortViewsEnabled = false,
                liveEligibilityEnabled = false,
                liveMinViewersEnabled = false,
                timeWindowEnabled = true,
                timeWindowValue = 30,
                timeWindowUnit = MonetizationWindowUnit.DAYS.code,
                levelsEnabled = false
            )
        ).getOrThrow()

        val summaryMinutes = repo.computeChannelMonetizationSummary(channel.id)
        assertNotNull(summaryMinutes)
        assertEquals(2, summaryMinutes!!.enabledConditions.size)
        assertNull(summaryMinutes.conditionFor(MonetizationConditionType.SHORT_VIEWS))
        assertNull(summaryMinutes.conditionFor(MonetizationConditionType.LIVE_DURATION))
        val longCondMin = summaryMinutes.conditionFor(MonetizationConditionType.LONG_WATCH_TIME)!!
        assertEquals(MonetizationTimeUnit.MINUTES.code, longCondMin.unitCode)
        assertEquals(90.0, longCondMin.currentValue, 0.01)
        assertTrue(longCondMin.isMet)
        assertTrue(summaryMinutes.allGlobalConditionsMet)
        assertTrue(summaryMinutes.canApplyForGlobalOrAnyLevel)

        // Switch Long Watch unit to HOURS (10 hrs required) -> 1.5 hrs < 10 hrs => not met
        repo.ownerSaveMonetizationConfig(
            actingUserId = owner.id,
            config = repo.monetizationConfig.first().copy(
                requiredLongWatchValue = 10,
                longWatchUnit = MonetizationTimeUnit.HOURS.code
            )
        ).getOrThrow()

        val summaryHours = repo.computeChannelMonetizationSummary(channel.id)!!
        val longCondHr = summaryHours.conditionFor(MonetizationConditionType.LONG_WATCH_TIME)!!
        assertEquals(MonetizationTimeUnit.HOURS.code, longCondHr.unitCode)
        assertEquals(1.5, longCondHr.currentValue, 0.01)
        assertFalse(longCondHr.isMet)
        assertFalse(summaryHours.allGlobalConditionsMet)
    }

    @Test
    fun real_activity_metrics_and_anti_spam_filter_exclude_invalid_and_protect_revenue_until_approved() = runTest {
        val dao = db.tuboxDao()
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        val creator = repo.signInWithGoogleProfile("AntiSpam Creator", "antispam@youdvd.app").getOrThrow()
        val channel = repo.createChannel(creator.id, "Clean Channel", "+8801800000001", creator.email).getOrThrow()
        val now = System.currentTimeMillis()

        // Valid Long Video (20 min watched via legitimate events)
        dao.upsertVideo(
            VideoEntity(
                id = "v_valid_long",
                channelId = channel.id,
                title = "Valid Long",
                description = "Original video",
                contentType = ContentType.LONG,
                category = "Tech",
                mediaUri = "https://example.com/v1.mp4",
                videoLanguage = "English",
                durationSeconds = 1800L,
                publishStatus = PublishStatus.PUBLISHED,
                isApproved = true,
                createdAt = now - 86_400_000L
            )
        )
        // Copyright-flagged Long Video (must be EXCLUDED)
        dao.upsertVideo(
            VideoEntity(
                id = "v_copyright_long",
                channelId = channel.id,
                title = "Stolen Movie",
                description = "Copyrighted",
                contentType = ContentType.LONG,
                category = "Movie",
                mediaUri = "https://example.com/v2.mp4",
                videoLanguage = "English",
                durationSeconds = 7200L,
                watchTimeSeconds = 360_000L,
                publishStatus = PublishStatus.PUBLISHED,
                isApproved = true,
                isCopyrightFlagged = true,
                createdAt = now - 86_400_000L
            )
        )
        // Unapproved / Draft Short (must be EXCLUDED)
        dao.upsertVideo(
            VideoEntity(
                id = "v_unapproved_short",
                channelId = channel.id,
                title = "Unapproved Short",
                description = "Draft",
                contentType = ContentType.SHORT,
                category = "Entertainment",
                mediaUri = "https://example.com/s_draft.mp4",
                videoLanguage = "Bengali",
                views = 999_999L,
                publishStatus = PublishStatus.DRAFT,
                isApproved = false
            )
        )
        // Valid Approved Short (2 valid views)
        dao.upsertVideo(
            VideoEntity(
                id = "v_valid_short",
                channelId = channel.id,
                title = "Valid Short",
                description = "Original short",
                contentType = ContentType.SHORT,
                category = "Music",
                mediaUri = "https://example.com/s1.mp4",
                videoLanguage = "Bengali",
                durationSeconds = 30L,
                publishStatus = PublishStatus.PUBLISHED,
                isApproved = true,
                createdAt = now - 86_400_000L
            )
        )

        // Watch events: valid, <3s bounce, __paused_history__, out-of-window (20 days ago under 7-day rule)
        dao.insertWatchEvent(WatchEventEntity(videoId = "v_valid_long", channelId = channel.id, viewerUserId = "u1", watchedSeconds = 1200L, completed = false, earnedBdt = 0.0, timestamp = now - 3600_000L))
        dao.insertWatchEvent(WatchEventEntity(videoId = "v_valid_long", channelId = channel.id, viewerUserId = "u2", watchedSeconds = 2L, completed = false, earnedBdt = 0.0, timestamp = now - 3000_000L)) // bounce <3s
        dao.insertWatchEvent(WatchEventEntity(videoId = "v_valid_long", channelId = channel.id, viewerUserId = "__paused_history__", watchedSeconds = 5000L, completed = true, earnedBdt = 0.0, timestamp = now - 2000_000L)) // paused
        dao.insertWatchEvent(WatchEventEntity(videoId = "v_valid_long", channelId = channel.id, viewerUserId = "u3", watchedSeconds = 3600L, completed = true, earnedBdt = 0.0, timestamp = now - (20L * 86_400_000L))) // outside 7d window
        dao.insertWatchEvent(WatchEventEntity(videoId = "v_copyright_long", channelId = channel.id, viewerUserId = "u4", watchedSeconds = 3600L, completed = true, earnedBdt = 0.0, timestamp = now - 1000_000L)) // flagged video

        // 2 valid short views from distinct viewers, 1 <3s spam ping
        dao.insertWatchEvent(WatchEventEntity(videoId = "v_valid_short", channelId = channel.id, viewerUserId = "s1", watchedSeconds = 15L, completed = true, earnedBdt = 0.0, timestamp = now - 1000_000L))
        dao.insertWatchEvent(WatchEventEntity(videoId = "v_valid_short", channelId = channel.id, viewerUserId = "s2", watchedSeconds = 10L, completed = false, earnedBdt = 0.0, timestamp = now - 900_000L))
        dao.insertWatchEvent(WatchEventEntity(videoId = "v_valid_short", channelId = channel.id, viewerUserId = "s3", watchedSeconds = 1L, completed = false, earnedBdt = 0.0, timestamp = now - 800_000L))

        // Valid Live broadcast inside 7d window (40 minutes, 25 peak viewers) + expired one (30 days ago)
        dao.upsertLiveBroadcast(
            LiveBroadcastEntity(
                id = "live_in_win",
                channelId = channel.id,
                channelName = channel.name,
                hostUserId = creator.id,
                title = "Valid Live",
                category = "Tech",
                isActive = false,
                viewerCount = 12,
                peakViewers = 25,
                startedAt = now - 3_600_000L,
                endedAt = now - 1_200_000L // 40 min duration
            )
        )
        dao.upsertLiveBroadcast(
            LiveBroadcastEntity(
                id = "live_out_win",
                channelId = channel.id,
                channelName = channel.name,
                hostUserId = creator.id,
                title = "Old Live",
                category = "Tech",
                isActive = false,
                viewerCount = 10,
                peakViewers = 100,
                startedAt = now - (30L * 86_400_000L) - 3_600_000L,
                endedAt = now - (30L * 86_400_000L)
            )
        )

        repo.ownerSaveMonetizationConfig(
            actingUserId = owner.id,
            config = MonetizationConfigEntity(
                id = 1,
                subscribersEnabled = true,
                requiredSubscribers = 100,
                longWatchTimeEnabled = true,
                requiredLongWatchValue = 15,
                longWatchUnit = MonetizationTimeUnit.MINUTES.code,
                shortViewsEnabled = true,
                requiredShortViews = 2,
                liveEligibilityEnabled = true,
                requiredLiveDurationValue = 30,
                liveDurationUnit = MonetizationTimeUnit.MINUTES.code,
                liveMinViewersEnabled = true,
                requiredLiveMinViewers = 10,
                timeWindowEnabled = true,
                timeWindowValue = 7,
                timeWindowUnit = MonetizationWindowUnit.DAYS.code
            )
        ).getOrThrow()

        val summary = repo.computeChannelMonetizationSummary(channel.id)!!
        assertEquals(20.0, summary.metrics.validLongWatchMinutes, 0.01) // ONLY 1200s = 20m counted!
        assertEquals(2L, summary.metrics.validShortViews) // ONLY s1 + s2 counted!
        assertEquals(40.0, summary.metrics.validLiveDurationMinutes, 0.5) // ONLY live_in_win counted!
        assertEquals(25, summary.metrics.maxLivePeakViewers) // 100 from expired live excluded!
        assertTrue(summary.metrics.excludedInvalidVideosCount >= 2)
        assertTrue(summary.metrics.excludedSpamWatchEventsCount >= 4)

        // Revenue must NEVER accrue before Owner approves monetization!
        repo.recordWatchSession("v_valid_long", "u_rev_1", 120L, true)
        val chBeforeApproval = dao.getChannelById(channel.id)!!
        assertEquals(MonetizationStatus.NOT_APPLIED, chBeforeApproval.monetizationStatus)
        assertEquals(0.0, chBeforeApproval.totalEarningsBdt, 0.001)
    }

    @Test
    fun multi_level_crud_qualification_and_owner_approval_workflow() = runTest {
        val dao = db.tuboxDao()
        val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        val creator = repo.signInWithGoogleProfile("Level Creator", "lvl@youdvd.app").getOrThrow()
        val channel = repo.createChannel(creator.id, "Partner Channel", "+8801900000001", creator.email).getOrThrow()

        // Create a Bronze Level & edit it & verify CRUD
        val bronze = MonetizationLevelEntity(
            id = "lvl_bronze_test",
            nameBn = "ব্রোঞ্জ",
            nameEn = "Bronze Starter",
            benefitsBn = "সুপার চ্যাট",
            benefitsEn = "Super Chat",
            sortOrder = 0,
            isEnabled = true,
            subscribersEnabled = true,
            requiredSubscribers = 500,
            longWatchTimeEnabled = false,
            shortViewsEnabled = false,
            liveEligibilityEnabled = false,
            revenueSharePercent = 50
        )
        repo.ownerUpsertMonetizationLevel(owner.id, bronze).getOrThrow()
        assertTrue(repo.monetizationLevels.first().any { it.id == "lvl_bronze_test" })

        // Toggle OFF -> excluded from summary levelStatuses
        repo.ownerToggleMonetizationLevel(owner.id, "lvl_bronze_test", false).getOrThrow()
        dao.updateChannel(channel.copy(subscriberCount = 600))
        val summaryDisabled = repo.computeChannelMonetizationSummary(channel.id)!!
        assertFalse(summaryDisabled.levelStatuses.any { it.level.id == "lvl_bronze_test" })

        // Toggle ON -> qualifies for Bronze Starter even if global 10,000 is not met!
        repo.ownerToggleMonetizationLevel(owner.id, "lvl_bronze_test", true).getOrThrow()
        val summaryEnabled = repo.computeChannelMonetizationSummary(channel.id)!!
        val bronzeStatus = summaryEnabled.levelStatuses.first { it.level.id == "lvl_bronze_test" }
        assertTrue(bronzeStatus.isEligible)
        assertTrue(summaryEnabled.canApplyForGlobalOrAnyLevel)

        // Creator applies -> PENDING_REVIEW (never auto-approved!)
        val app = repo.applyForMonetization(channel.id, targetLevelId = "lvl_bronze_test", applicantNote = "Ready!").getOrThrow()
        assertEquals("PENDING_REVIEW", app.status)
        assertEquals("lvl_bronze_test", app.appliedLevelId)
        assertEquals(MonetizationStatus.PENDING_REVIEW, dao.getChannelById(channel.id)!!.monetizationStatus)

        // Owner rejects -> REJECTED -> creator can reapply -> Owner approves -> APPROVED
        repo.ownerReviewMonetizationApplication(owner.id, app.id, approved = false, reviewNote = "Check banner").getOrThrow()
        assertEquals(MonetizationStatus.REJECTED, dao.getChannelById(channel.id)!!.monetizationStatus)

        val reapp = repo.applyForMonetization(channel.id, targetLevelId = "lvl_bronze_test", applicantNote = "Fixed").getOrThrow()
        repo.ownerReviewMonetizationApplication(owner.id, reapp.id, approved = true, reviewNote = "Welcome!").getOrThrow()
        assertEquals(MonetizationStatus.APPROVED, dao.getChannelById(channel.id)!!.monetizationStatus)

        // Earnings now accrue after approval
        dao.upsertVideo(
            VideoEntity(
                id = "v_earn_after",
                channelId = channel.id,
                title = "Monetized Video",
                description = "Earns ad revenue",
                contentType = ContentType.LONG,
                category = "Tech",
                mediaUri = "https://example.com/earn.mp4",
                videoLanguage = "Bengali",
                durationSeconds = 600L,
                publishStatus = PublishStatus.PUBLISHED,
                isApproved = true
            )
        )
        repo.recordWatchSession("v_earn_after", "viewer_earn_1", 120L, true)
        assertTrue(dao.getChannelById(channel.id)!!.totalEarningsBdt > 0.0)

        // Delete test level
        repo.ownerDeleteMonetizationLevel(owner.id, "lvl_bronze_test").getOrThrow()
        assertFalse(repo.monetizationLevels.first().any { it.id == "lvl_bronze_test" })
    }

    @Test
    fun monetization_localization_supports_all_15_app_languages() {
        assertEquals(15, AppLanguage.entries.size)
        val headerTitles = mutableSetOf<String>()
        AppLanguage.entries.forEach { lang ->
            val s = MonetizationLocalization.forLanguage(lang)
            assertTrue("Missing headerTitle for ${lang.name}", s.headerTitle.isNotBlank())
            assertTrue("Missing infoBanner for ${lang.name}", s.infoBanner.isNotBlank())
            assertTrue("Missing applyButtonLabel for ${lang.name}", s.applyButtonLabel.isNotBlank())
            assertTrue("Missing hoursUnit for ${lang.name}", s.hoursUnit.isNotBlank())
            assertTrue("Missing minutesUnit for ${lang.name}", s.minutesUnit.isNotBlank())
            assertTrue("Missing windowLabel for ${lang.name}", s.windowLabel(true, 12, "MONTHS").contains("12"))
            assertTrue("Missing subscribersRemainingFormat for ${lang.name}", s.subscribersRemainingFormat("4,150").contains("4,150"))
            headerTitles.add(s.headerTitle)
        }
        assertTrue("Expected distinct localized titles across languages", headerTitles.size >= 13)
    }

    @Test
    fun compose_ui_owner_panel_and_creator_page_render_responsively_and_reflect_dynamic_rules() = runTest {
        val app = context.applicationContext as Application
        val vm = TuboxViewModel(app)
        val liveRepo = vm.repository
        val owner = liveRepo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        val creator = liveRepo.signInWithGoogleProfile("UI Creator", "uicreator@youdvd.app").getOrThrow()
        liveRepo.createChannel(creator.id, "UI Channel", "+8801611111111", creator.email).getOrThrow()
        liveRepo.setLanguage(AppLanguage.BENGALI)

        // 1. Render OwnerMonetizationControlScreen on Tablet (1000.dp) in Bengali, then toggle to MonetizationScreen on Mobile (400.dp)
        val showOwnerScreenState = androidx.compose.runtime.mutableStateOf(true)
        composeRule.setContent {
            TuboxTheme {
                CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                    if (showOwnerScreenState.value) {
                        Box(modifier = Modifier.width(1000.dp)) {
                            OwnerMonetizationControlScreen(vm = vm, isBn = true)
                        }
                    } else {
                        Box(modifier = Modifier.width(400.dp)) {
                            MonetizationScreen(
                                vm = vm,
                                strings = TuboxStrings.forLanguage(AppLanguage.BENGALI),
                                onCreateChannel = {},
                                onBack = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_monetization_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_monet_settings_list").performScrollToNode(hasTestTag("owner_monet_manage_levels_btn"))
        composeRule.onNodeWithTag("owner_monet_manage_levels_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_monet_settings_list").performScrollToNode(hasTestTag("owner_monet_save_btn"))
        composeRule.onNodeWithTag("owner_monet_save_btn").assertIsDisplayed()

        // 2. Owner disables Short Views and Live Eligibility, enables Subscribers (500) + Long Watch (120 Minutes)
        liveRepo.ownerSaveMonetizationConfig(
            actingUserId = owner.id,
            config = MonetizationConfigEntity(
                id = 1,
                subscribersEnabled = true,
                requiredSubscribers = 500,
                longWatchTimeEnabled = true,
                requiredLongWatchValue = 120,
                longWatchUnit = MonetizationTimeUnit.MINUTES.code,
                shortViewsEnabled = false,
                liveEligibilityEnabled = false,
                timeWindowEnabled = true,
                timeWindowValue = 90,
                timeWindowUnit = MonetizationWindowUnit.DAYS.code,
                levelsEnabled = true
            )
        ).getOrThrow()

        // Switch active session to creator so MonetizationScreen loads creator's channel
        UserPreferencesDataStore(app).setCurrentUserId(creator.id)

        // 3. Switch composable view to MonetizationScreen on Mobile width (400.dp) in Bengali -> verify Short & Live cards are HIDDEN
        showOwnerScreenState.value = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("monetization_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("monetization_header_title").assertTextContains("মনিটাইজেশন")
        composeRule.onNodeWithTag("monetization_list").performScrollToNode(hasTestTag("monet_card_subscribers"))
        composeRule.onNodeWithTag("monet_card_subscribers").assertIsDisplayed()
        composeRule.onNodeWithTag("monetization_list").performScrollToNode(hasTestTag("monet_card_video"))
        composeRule.onNodeWithTag("monet_card_video").assertIsDisplayed()
        composeRule.onNodeWithTag("monet_cond_long_watch").assertIsDisplayed()
        composeRule.onNodeWithTag("monet_cond_short_views").assertDoesNotExist()
        composeRule.onNodeWithTag("monet_card_live").assertDoesNotExist()

        // Apply CTA must stay disabled until requirements are met
        composeRule.onNodeWithTag("monetization_list").performScrollToNode(hasTestTag("apply_monetization_btn"))
        composeRule.onNodeWithTag("apply_monetization_btn").assertIsNotEnabled()

        // 4. Switch app language to Arabic and verify header updates dynamically without changing numeric threshold (90 days)
        liveRepo.setLanguage(AppLanguage.ARABIC)
        composeRule.waitForIdle()
        val arStrings = MonetizationLocalization.forLanguage(AppLanguage.ARABIC)
        composeRule.onNodeWithTag("monetization_list").performScrollToNode(hasTestTag("monetization_header_title"))
        composeRule.onNodeWithTag("monetization_header_title").assertTextContains(arStrings.headerTitle)
        composeRule.onNodeWithTag("monetization_list").performScrollToNode(hasTestTag("monetization_window_badge"))
        composeRule.onNodeWithTag("monetization_window_badge").assertTextContains("90", substring = true)
    }

    @Test
    fun compose_ui_monetization_screen_renders_on_tablet_width() = runTest {
        val app = context.applicationContext as Application
        val vm = TuboxViewModel(app)
        val liveRepo = vm.repository
        val creator = liveRepo.signInWithGoogleProfile("Tablet Creator", "tablet@youdvd.app").getOrThrow()
        liveRepo.createChannel(creator.id, "Tablet TV", "+8801511111111", creator.email).getOrThrow()
        UserPreferencesDataStore(app).setCurrentUserId(creator.id)
        liveRepo.setLanguage(AppLanguage.ENGLISH)

        composeRule.setContent {
            TuboxTheme {
                CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                    Box(modifier = Modifier.width(1000.dp)) {
                        MonetizationScreen(
                            vm = vm,
                            strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH),
                            onCreateChannel = {},
                            onBack = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("monetization_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("monetization_header_title").assertTextContains("Monetization")
        composeRule.onNodeWithTag("monet_card_subscribers").assertIsDisplayed()
        composeRule.onNodeWithTag("monetization_list").performScrollToNode(hasTestTag("monetization_levels_section"))
        composeRule.onNodeWithTag("monetization_levels_section").assertIsDisplayed()
    }
}
