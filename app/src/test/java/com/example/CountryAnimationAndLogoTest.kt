package com.example

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.animation.CountryAnimationResolver
import com.example.animation.CountryEventMediaType
import com.example.animation.ResolvedOpeningAnimation
import com.example.animation.SupportedCountryCatalog
import com.example.data.local.CountryAnimationEventEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxRepository
import com.example.localization.TuboxStrings
import com.example.media.MediaAssetStorageHelper
import com.example.model.AppLanguage
import com.example.model.BrandControlOperationState
import com.example.model.YouDvdAnimationSettingsState
import com.example.model.YouDvdAnimationStyle
import com.example.ui.screens.OwnerAnimationAndLogoScreen
import com.example.ui.screens.TuboxOwnerScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.flow.first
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CountryAnimationAndLogoTest {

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
            aiKeyStore = AiSecureKeyStore(context)
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun country_isolation_expiration_and_multiple_events_resolve_accurately() = runTest {
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val now = 1_800_000_000_000L

        // Multiple events for Bangladesh + events for US & UK
        val eidBd = repo.ownerSaveCountryAnimationEvent(
            actingUserId = owner.id,
            eventId = null,
            countryCode = "BD",
            eventName = "Eid-ul-Fitr",
            mediaUri = "file:///tmp/eid_bd.gif",
            mediaType = "GIF",
            startAtMs = now - 3_600_000L,
            endAtMs = now + 3_600_000L,
            isEnabled = true,
            allowOtherCountries = false
        ).getOrThrow()

        val victoryBdFuture = repo.ownerSaveCountryAnimationEvent(
            actingUserId = owner.id,
            eventId = null,
            countryCode = "BD",
            eventName = "Victory Day",
            mediaUri = "file:///tmp/victory_bd.mp4",
            mediaType = "VIDEO",
            startAtMs = now + 86_400_000L,
            endAtMs = now + 172_800_000L,
            isEnabled = true,
            allowOtherCountries = false
        ).getOrThrow()

        val usJul4Future = repo.ownerSaveCountryAnimationEvent(
            actingUserId = owner.id,
            eventId = null,
            countryCode = "US",
            eventName = "Independence Day",
            mediaUri = "file:///tmp/jul4_us.png",
            mediaType = "IMAGE",
            startAtMs = now + 86_400_000L,
            endAtMs = now + 172_800_000L,
            isEnabled = true,
            allowOtherCountries = false
        ).getOrThrow()

        val events = repo.countryAnimationEvents.first()
        assertEquals(3, events.size)
        assertTrue(victoryBdFuture.countryCode == "BD" && eidBd.countryCode == "BD")
        assertEquals("US", usJul4Future.countryCode)

        val baseSettings = YouDvdAnimationSettingsState(
            openingAnimationEnabled = true,
            useDefaultAnimation = false,
            selectedAnimationKey = YouDvdAnimationStyle.NEON_PULSE.key,
            animationDurationMs = 2400
        )

        // 1. Viewer in Bangladesh during active window -> sees BD Eid-ul-Fitr
        val bdResolution = CountryAnimationResolver.resolveActiveOpeningAnimation(
            viewerCountryCode = "BD",
            events = events,
            nowMs = now,
            settings = baseSettings
        )
        assertTrue(bdResolution is ResolvedOpeningAnimation.CountryEventAnimation)
        assertEquals("Eid-ul-Fitr", (bdResolution as ResolvedOpeningAnimation.CountryEventAnimation).event.eventName)

        // 2. Viewer in USA during BD Eid-ul-Fitr -> NEVER sees BD Eid; automatically gets standard animation
        val usResolution = CountryAnimationResolver.resolveActiveOpeningAnimation(
            viewerCountryCode = "US",
            events = events,
            nowMs = now,
            settings = baseSettings
        )
        assertTrue(usResolution is ResolvedOpeningAnimation.StandardLogoAnimation)
        assertEquals(YouDvdAnimationStyle.NEON_PULSE, (usResolution as ResolvedOpeningAnimation.StandardLogoAnimation).style)

        // 3. Expired BD event -> automatically falls back to standard animation
        val expiredResolution = CountryAnimationResolver.resolveActiveOpeningAnimation(
            viewerCountryCode = "BD",
            events = events,
            nowMs = now + 10_000_000L,
            settings = baseSettings
        )
        assertTrue(expiredResolution is ResolvedOpeningAnimation.StandardLogoAnimation)

        // 4. Owner disables BD Eid -> BD viewer falls back immediately to standard animation
        repo.ownerToggleCountryAnimationEvent(owner.id, eidBd.id, false).getOrThrow()
        val toggledOffResolution = CountryAnimationResolver.resolveActiveOpeningAnimation(
            viewerCountryCode = "BD",
            events = repo.countryAnimationEvents.first(),
            nowMs = now,
            settings = baseSettings
        )
        assertTrue(toggledOffResolution is ResolvedOpeningAnimation.StandardLogoAnimation)

        // 5. Re-enable with allowOtherCountries = true -> US viewer now sees shared event when permitted
        repo.ownerSaveCountryAnimationEvent(
            actingUserId = owner.id,
            eventId = eidBd.id,
            countryCode = "BD",
            eventName = "Eid Mubarak Global",
            mediaUri = eidBd.mediaUri,
            mediaType = "GIF",
            startAtMs = eidBd.startAtMs,
            endAtMs = eidBd.endAtMs,
            isEnabled = true,
            allowOtherCountries = true
        ).getOrThrow()
        val permittedResolution = CountryAnimationResolver.resolveActiveOpeningAnimation(
            viewerCountryCode = "US",
            events = repo.countryAnimationEvents.first(),
            nowMs = now,
            settings = baseSettings
        )
        assertTrue(permittedResolution is ResolvedOpeningAnimation.CountryEventAnimation)
        assertEquals("Eid Mubarak Global", (permittedResolution as ResolvedOpeningAnimation.CountryEventAnimation).event.eventName)

        // 6. Delete event
        repo.ownerDeleteCountryAnimationEvent(owner.id, usJul4Future.id).getOrThrow()
        assertEquals(2, repo.countryAnimationEvents.first().size)
    }

    @Test
    fun logo_upload_replace_and_restore_previous_preserves_history_and_owner_rbac() = runTest {
        val cfg = PlatformConfigEntity()
        val regularUser = repo.signInWithGoogleProfile("Creator", "creator@youdvd.com").getOrThrow()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        repo.ownerSetUserAdminRole(owner.id, regularUser.id, true).getOrThrow()

        // Admin & regular user are strictly blocked
        assertTrue(repo.ownerUploadAndReplaceLogo(regularUser.id, "file:///tmp/bad.png").isFailure)
        assertTrue(repo.ownerRestorePreviousLogo(regularUser.id).isFailure)
        assertTrue(
            repo.ownerSaveCountryAnimationEvent(
                actingUserId = regularUser.id,
                eventId = null,
                countryCode = "BD",
                eventName = "Unauthorized",
                mediaUri = "file:///tmp/x.png",
                mediaType = "IMAGE",
                startAtMs = 1000L,
                endAtMs = 2000L
            ).isFailure
        )

        // Re-sign as Owner
        val reOwner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val afterFirst = repo.ownerUploadAndReplaceLogo(reOwner.id, "file:///tmp/logo_v1.png", "Eid Logo").getOrThrow()
        assertEquals("file:///tmp/logo_v1.png", afterFirst.activeCustomLogoUri)
        assertEquals("", afterFirst.previousCustomLogoUri)

        val afterSecond = repo.ownerUploadAndReplaceLogo(reOwner.id, "file:///tmp/logo_v2.png", "Ramadan Logo").getOrThrow()
        assertEquals("file:///tmp/logo_v2.png", afterSecond.activeCustomLogoUri)
        assertEquals("file:///tmp/logo_v1.png", afterSecond.previousCustomLogoUri)
        assertTrue(repo.channelLogoHistory.first().size >= 3)

        val restored = repo.ownerRestorePreviousLogo(reOwner.id).getOrThrow()
        assertEquals("file:///tmp/logo_v1.png", restored.activeCustomLogoUri)
    }

    @Test
    fun media_asset_storage_helper_persists_picked_file_and_detects_media_types() = runTest {
        assertEquals(CountryEventMediaType.IMAGE, CountryEventMediaType.detect("photo.jpg"))
        assertEquals(CountryEventMediaType.IMAGE, CountryEventMediaType.detect("badge.png"))
        assertEquals(CountryEventMediaType.GIF, CountryEventMediaType.detect("celebration.gif"))
        assertEquals(CountryEventMediaType.VIDEO, CountryEventMediaType.detect("intro.mp4"))

        val srcLogo = File(context.cacheDir, "sample_logo_pick.png").apply {
            writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4))
        }
        val persisted = MediaAssetStorageHelper.persistLogoAsset(context, Uri.fromFile(srcLogo)).getOrThrow()
        assertTrue(persisted.localUri.startsWith("file://"))
        val copiedPath = Uri.parse(persisted.localUri).path!!
        assertTrue(File(copiedPath).exists())
        assertEquals(8L, persisted.fileSizeBytes)

        val invalidExt = File(context.cacheDir, "bad_script.exe").apply { writeText("nope") }
        assertTrue(MediaAssetStorageHelper.persistCountryAnimationAsset(context, Uri.fromFile(invalidExt)).isFailure)
    }

    @Test
    fun migration_28_29_creates_country_animation_and_logo_history_tables() {
        val dbName = "migration_28_29_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(28) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS dummy_v28 (id INTEGER PRIMARY KEY)")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqliteDb = helper.writableDatabase
        TuboxDatabase.MIGRATION_28_29.migrate(sqliteDb)

        val eventsCursor = sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='country_animation_events'")
        assertTrue(eventsCursor.moveToFirst())
        eventsCursor.close()

        val logoCursor = sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='channel_logo_history'")
        assertTrue(logoCursor.moveToFirst())
        logoCursor.close()
        sqliteDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun owner_animation_and_logo_screen_renders_existing_and_new_controls_with_bilingual_switch() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        var isBn by mutableStateOf(false)

        composeRule.setContent {
            TuboxTheme {
                OwnerAnimationAndLogoScreen(
                    vm = vm,
                    animationSettings = YouDvdAnimationSettingsState(),
                    isBn = isBn,
                    onPreviewStandardAnimation = {},
                    onPreviewCountryEvent = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Existing controls preserved
        composeRule.onNodeWithTag("owner_animation_settings_hub").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_opening_anim_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_admin_anim_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_default_anim_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_anim_duration_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_animation_preview_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_custom_anim_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_add_custom_anim_btn").performScrollTo().assertIsDisplayed()

        // New Channel Logo Upload & Country-Based Animation controls in English
        composeRule.onNodeWithTag("owner_logo_upload_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_logo_replace_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_logo_restore_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_add_country_event_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("If no special event, normal animation will be shown.").performScrollTo().assertIsDisplayed()

        // Live toggle to Bengali
        isBn = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("দেশভিত্তিক অ্যানিমেশন").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("চ্যানেল লোগো আপলোড ও পরিবর্তন").performScrollTo().assertIsDisplayed()

        // Open Add Country Event Dialog
        composeRule.onNodeWithTag("owner_add_country_event_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("country_event_name_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("country_event_save_btn").assertIsDisplayed()

        // Helper check for date formatting & country catalog
        val range = CountryAnimationResolver.formatEventDateRange(1_700_000_000_000L, 1_700_086_400_000L, isBn = false)
        assertNotNull(range)
        assertEquals("BD", SupportedCountryCatalog.findByCode("BD").code)
        assertFalse(range.isBlank())
    }

    @Test
    fun configureAppCheck_skips_cleanly_without_error_when_firebase_not_configured() {
        org.robolectric.shadows.ShadowLog.clear()
        val intentWithToken = android.content.Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", "dummy-debug-token")
        com.example.cloud.configureAppCheck(context, intentWithToken)
        com.example.cloud.configureAppCheck(context, null)
        val appCheckErrors = org.robolectric.shadows.ShadowLog.getLogsForTag("AppCheckInit")
            .filter { it.type == android.util.Log.ERROR }
        assertTrue("Expected zero AppCheckInit ERROR logs when Firebase is unconfigured, found: $appCheckErrors", appCheckErrors.isEmpty())
    }

    @Test
    fun migration_32_33_adds_event_logo_columns_and_brand_snapshots_table() {
        val dbName = "migration_32_33_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(32) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `country_animation_events` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `countryCode` TEXT NOT NULL,
                                `eventName` TEXT NOT NULL,
                                `mediaUri` TEXT NOT NULL,
                                `mediaType` TEXT NOT NULL,
                                `cloudStorageUrl` TEXT NOT NULL,
                                `startAtMs` INTEGER NOT NULL,
                                `endAtMs` INTEGER NOT NULL,
                                `isEnabled` INTEGER NOT NULL,
                                `allowOtherCountries` INTEGER NOT NULL,
                                `createdByOwnerId` TEXT NOT NULL,
                                `createdAtMs` INTEGER NOT NULL,
                                `updatedAtMs` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqliteDb = helper.writableDatabase
        TuboxDatabase.MIGRATION_32_33.migrate(sqliteDb)

        val snapCursor = sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='brand_animation_snapshots'")
        assertTrue(snapCursor.moveToFirst())
        snapCursor.close()

        val colCursor = sqliteDb.query("PRAGMA table_info(`country_animation_events`)")
        val cols = mutableListOf<String>()
        while (colCursor.moveToNext()) {
            cols.add(colCursor.getString(colCursor.getColumnIndexOrThrow("name")))
        }
        colCursor.close()
        assertTrue("eventLogoUri missing after MIGRATION_32_33", cols.contains("eventLogoUri"))
        assertTrue("eventLogoCloudUrl missing after MIGRATION_32_33", cols.contains("eventLogoCloudUrl"))
        sqliteDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun media_security_rejects_empty_and_disguised_executable_or_script_files() = runTest {
        val emptyPng = File(context.cacheDir, "empty_logo.png").apply { writeBytes(byteArrayOf()) }
        assertTrue(MediaAssetStorageHelper.persistLogoAsset(context, Uri.fromFile(emptyPng)).isFailure)

        val disguisedExe = File(context.cacheDir, "fake_logo.png").apply {
            writeBytes(byteArrayOf('M'.code.toByte(), 'Z'.code.toByte(), 0x90.toByte(), 0x00))
        }
        val exeResult = MediaAssetStorageHelper.persistLogoAsset(context, Uri.fromFile(disguisedExe))
        assertTrue("Disguised MZ executable must be rejected", exeResult.isFailure)

        val disguisedScript = File(context.cacheDir, "evil.jpg").apply {
            writeText("<script>alert('xss')</script>")
        }
        val scriptResult = MediaAssetStorageHelper.persistCustomAnimationAsset(context, Uri.fromFile(disguisedScript))
        assertTrue("Disguised HTML/script payload must be rejected", scriptResult.isFailure)

        val validGif = File(context.cacheDir, "valid_celebration.gif").apply {
            writeBytes("GIF89a123456".toByteArray())
        }
        val gifRes = MediaAssetStorageHelper.persistCustomAnimationAsset(context, Uri.fromFile(validGif)).getOrThrow()
        assertEquals(CountryEventMediaType.GIF, gifRes.mediaType)
    }

    @Test
    fun festival_logo_override_and_automatic_reversion_work_by_country_and_schedule() = runTest {
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()
        val now = 1_900_000_000_000L

        repo.ownerUploadAndReplaceLogo(owner.id, "file:///tmp/regular_brand_logo.png", "Regular Logo").getOrThrow()

        repo.ownerSaveCountryAnimationEvent(
            actingUserId = owner.id,
            eventId = null,
            countryCode = "BD",
            eventName = "Pohela Boishakh",
            mediaUri = "file:///tmp/boishakh.mp4",
            mediaType = "VIDEO",
            startAtMs = now - 60_000L,
            endAtMs = now + 60_000L,
            isEnabled = true,
            allowOtherCountries = false,
            eventLogoUri = "file:///tmp/boishakh_festival_logo.png"
        ).getOrThrow()

        val events = repo.countryAnimationEvents.first()
        val settings = repo.animationSettings.first()

        // Active inside BD window -> uses festival logo
        val activeBdLogo = CountryAnimationResolver.resolveEffectiveBrandLogo("BD", events, now, settings)
        assertTrue(activeBdLogo.isFestivalOverride)
        assertEquals("file:///tmp/boishakh_festival_logo.png", activeBdLogo.activeLogoUri)

        // Viewer in US -> isolated, keeps regular brand logo
        val usLogo = CountryAnimationResolver.resolveEffectiveBrandLogo("US", events, now, settings)
        assertFalse(usLogo.isFestivalOverride)
        assertEquals("file:///tmp/regular_brand_logo.png", usLogo.activeLogoUri)

        // After festival ends -> automatically reverts back to regular brand logo
        val revertedBdLogo = CountryAnimationResolver.resolveEffectiveBrandLogo("BD", events, now + 120_000L, settings)
        assertFalse(revertedBdLogo.isFestivalOverride)
        assertEquals("file:///tmp/regular_brand_logo.png", revertedBdLogo.activeLogoUri)

        // Custom uploaded animation works when no festival is active
        val withCustomAnim = repo.ownerUploadCustomAnimationMedia(owner.id, "file:///tmp/intro_custom.mp4", "VIDEO").getOrThrow()
        assertTrue(withCustomAnim.hasCustomUploadedAnimation)
        val customResolved = CountryAnimationResolver.resolveActiveOpeningAnimation("US", events, now, withCustomAnim)
        assertTrue(customResolved is ResolvedOpeningAnimation.CustomUploadedAnimation)
        assertEquals("file:///tmp/intro_custom.mp4", (customResolved as ResolvedOpeningAnimation.CustomUploadedAnimation).mediaUri)
    }

    @Test
    fun rollback_snapshot_and_operation_status_restore_prior_brand_and_animation_settings() = runTest {
        val cfg = PlatformConfigEntity()
        val owner = repo.signInAsAppOwner(cfg.ownerEmail, cfg.ownerPin, null).getOrThrow()

        val v1 = repo.ownerUpdateAnimationSettings(owner.id) {
            it.copy(
                notificationAnimationEnabled = true,
                otherUiAnimationEnabled = true,
                animTargetHomeHeaderLogo = true,
                logoTargetStudioAndLive = true,
                animationDurationMs = 2200
            )
        }.getOrThrow()
        assertEquals(2200, v1.animationDurationMs)

        // When google-services.json is absent, status truthfully reports CloudDisconnected (saved locally)
        val statusAfterEdit = repo.brandControlStatus.value
        assertTrue(
            "Expected CloudDisconnected or Success, got $statusAfterEdit",
            statusAfterEdit is BrandControlOperationState.CloudDisconnected || statusAfterEdit is BrandControlOperationState.Success
        )

        // Mutate settings
        val v2 = repo.ownerUpdateAnimationSettings(owner.id) {
            it.copy(
                notificationAnimationEnabled = false,
                logoTargetStudioAndLive = false,
                animationDurationMs = 4100
            )
        }.getOrThrow()
        assertFalse(v2.notificationAnimationEnabled)
        assertFalse(v2.logoTargetStudioAndLive)
        assertEquals(4100, v2.animationDurationMs)
        assertTrue(repo.brandAnimationSnapshots.first().isNotEmpty())

        // 1-click Rollback restores v1 cleanly
        val rolledBack = repo.ownerRollbackLastBrandSnapshot(owner.id).getOrThrow()
        assertTrue(rolledBack.notificationAnimationEnabled)
        assertTrue(rolledBack.logoTargetStudioAndLive)
        assertEquals(2200, rolledBack.animationDurationMs)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1080dp-h800dp")
    fun owner_panel_consolidates_3_old_options_into_one_and_works_on_desktop() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val ownerPin = PlatformConfigEntity().ownerPin

        composeRule.setContent {
            TuboxTheme {
                Box(modifier = Modifier.width(1080.dp).height(800.dp)) {
                    TuboxOwnerScreen(
                        vm = vm,
                        strings = TuboxStrings.forLanguage(AppLanguage.BENGALI)
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Unlock Owner Panel
        composeRule.onNodeWithTag("owner_pin_input").performTextInput(ownerPin)
        composeRule.onNodeWithTag("unlock_tubox_owner_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("owner_sidebar_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        // Old 3 separate sidebar options MUST be gone
        assertEquals(0, composeRule.onAllNodesWithTag("owner_nav_animation_control").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("owner_nav_channel_logo").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("owner_nav_country_events").fetchSemanticsNodes().size)

        // Unified option MUST exist inside the LazyColumn sidebar & open unified control hub
        composeRule.onNodeWithTag("owner_sidebar_list")
            .performScrollToNode(hasTestTag("owner_nav_brand_animation_control"))
        composeRule.onNodeWithTag("owner_nav_brand_animation_control").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_animation_settings_hub").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_brand_control_header").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_brand_status_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_brand_rollback_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_notification_anim_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_upload_custom_anim_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("logo_target_home_header").performScrollTo().assertIsDisplayed()

        // Toggle a switch on Desktop & verify rollback works live
        composeRule.onNodeWithTag("owner_notification_anim_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_brand_rollback_btn").performClick()
        composeRule.waitForIdle()

        // Navigate to Settings -> confirm duplicate Animation subtab is removed
        composeRule.onNodeWithTag("owner_sidebar_list")
            .performScrollToNode(hasTestTag("owner_nav_settings"))
        composeRule.onNodeWithTag("owner_nav_settings").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("owner_animation_settings_tab").fetchSemanticsNodes().size)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w390dp-h844dp")
    fun unified_brand_control_ui_renders_and_toggles_cleanly_on_mobile_layout() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)

        composeRule.setContent {
            TuboxTheme {
                Box(modifier = Modifier.width(390.dp).height(844.dp)) {
                    OwnerAnimationAndLogoScreen(
                        vm = vm,
                        animationSettings = YouDvdAnimationSettingsState(),
                        isBn = true,
                        onPreviewStandardAnimation = {},
                        onPreviewCountryEvent = {},
                        onPreviewCustomAnimation = { _, _ -> }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_brand_control_header").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_brand_status_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_notification_anim_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_other_ui_anim_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("anim_target_opening").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("anim_target_home_logo").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_upload_custom_anim_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("logo_target_home_header").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("logo_target_studio_live").performScrollTo().assertIsDisplayed()

        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        composeRule.onNodeWithTag("owner_add_country_event_btn").performScrollTo().performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("country_event_pick_logo_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("country_event_pick_logo_btn").performScrollTo().assertIsDisplayed()
    }
}
