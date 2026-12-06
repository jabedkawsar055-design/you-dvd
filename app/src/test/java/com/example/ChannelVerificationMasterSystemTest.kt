package com.example

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelVerificationControlConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxRepository
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.model.ChannelType
import com.example.model.ChannelVerificationStatus
import com.example.ui.screens.ChannelPageScreen
import com.example.ui.screens.ChannelSettingsVerificationScreen
import com.example.ui.screens.OwnerVerificationControlsCard
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import com.example.util.GeoAddressCatalog
import com.example.util.VerificationSecureVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChannelVerificationMasterSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun migration_36_37_upgrades_schema_and_preserves_existing_data() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_36_37_test_${System.nanoTime()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(36) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS channels (
                                id TEXT NOT NULL PRIMARY KEY,
                                ownerUserId TEXT NOT NULL,
                                name TEXT NOT NULL,
                                bannerUri TEXT NOT NULL DEFAULT ''
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS channel_verifications (
                                id TEXT NOT NULL PRIMARY KEY,
                                channelId TEXT NOT NULL,
                                ownerUserId TEXT NOT NULL,
                                channelName TEXT NOT NULL,
                                ownerFullName TEXT NOT NULL,
                                nidCardNumber TEXT NOT NULL,
                                countryName TEXT NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("INSERT INTO channels (id, ownerUserId, name, bannerUri) VALUES ('ch1', 'u1', 'Legacy TV', 'content://banner.jpg')")
                        db.execSQL("INSERT INTO channel_verifications (id, channelId, ownerUserId, channelName, ownerFullName, nidCardNumber, countryName) VALUES ('ver_ch1', 'ch1', 'u1', 'Legacy TV', 'Hasan', '1234567890', 'Bangladesh')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        val sqliteDb = helper.writableDatabase
        TuboxDatabase.MIGRATION_36_37.migrate(sqliteDb)

        val chCursor = sqliteDb.query("SELECT name, bannerScale, bannerOffsetX, bannerOffsetY FROM channels WHERE id = 'ch1'")
        assertTrue(chCursor.moveToFirst())
        assertEquals("Legacy TV", chCursor.getString(0))
        assertEquals(1.0f, chCursor.getFloat(1), 0.01f)
        chCursor.close()

        val verCursor = sqliteDb.query("SELECT ownerFullName, countryCode, documentType FROM channel_verifications WHERE id = 'ver_ch1'")
        assertTrue(verCursor.moveToFirst())
        assertEquals("Hasan", verCursor.getString(0))
        assertEquals("BD", verCursor.getString(1))
        assertEquals("NID", verCursor.getString(2))
        verCursor.close()

        val ctrlCursor = sqliteDb.query("SELECT personalIdentityEnabled, verifiedBadgeEnabled FROM channel_verification_controls WHERE id = 1")
        assertTrue(ctrlCursor.moveToFirst())
        assertEquals(1, ctrlCursor.getInt(0))
        assertEquals(1, ctrlCursor.getInt(1))
        ctrlCursor.close()

        sqliteDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun geo_database_seeds_all_countries_bd_64_districts_singapore_rules_and_search() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = UserPreferencesDataStore(context)
            val repo = TuboxRepository(db.tuboxDao(), prefs, aiKeyStore = AiSecureKeyStore(context), appContext = context)
            repo.ensureGeoSeededIfNeeded()

            val countries = repo.geoCountries.first()
            assertTrue("Should contain >200 world countries, found ${countries.size}", countries.size >= 200)

            // Bangladesh: 8 Divisions, 64 Districts, Dhanmondi -> Dhanmondi PO -> 1209
            val bdDivs = repo.getGeoDivisions("BD")
            assertEquals(8, bdDivs.size)

            val allBdDistricts = bdDivs.flatMap { div -> repo.getGeoDistricts("BD", div.id) }
            assertEquals(64, allBdDistricts.size)

            val dhakaDiv = bdDivs.first { it.nameEn.contains("Dhaka") }
            val dhakaDistricts = repo.getGeoDistricts("BD", dhakaDiv.id)
            assertEquals(13, dhakaDistricts.size)
            val dhakaDist = dhakaDistricts.first { it.nameEn == "Dhaka" }
            val dhakaThanas = repo.getGeoThanas("BD", dhakaDist.id)
            val dhanmondi = dhakaThanas.first { it.nameEn == "Dhanmondi" }
            val dhanmondiPosts = repo.getGeoPostOffices("BD", dhanmondi.id)
            assertEquals("1209", dhanmondiPosts.first().postalCode)

            // Singapore: skips divisions & thanas
            val sgProfile = GeoAddressCatalog.findCountry("SG")
            assertFalse(sgProfile.hasDivisions)
            assertFalse(sgProfile.hasThana)
            assertFalse(sgProfile.hasPostOffice)
            val sgAreas = repo.getGeoDistricts("SG", "")
            assertTrue(sgAreas.isNotEmpty())

            // USA: marks no single NID system
            val usProfile = GeoAddressCatalog.findCountry("US")
            assertFalse(usProfile.hasNidSystem)
            assertTrue(usProfile.acceptedDocTypesCsv.contains("PASSPORT"))

            // Country Search
            val searchBd = GeoAddressCatalog.searchCountries("বাংলাদেশ")
            assertTrue(searchBd.any { it.isoCode == "BD" })
        } finally {
            db.close()
        }
    }

    @Test
    fun aes_gcm_vault_rbac_mandatory_consents_duplicate_detection_and_29_controls_work() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, TuboxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = UserPreferencesDataStore(context)
            val repo = TuboxRepository(db.tuboxDao(), prefs, aiKeyStore = AiSecureKeyStore(context), appContext = context)
            val vault = VerificationSecureVault(context)

            val owner = repo.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
            val creator1 = repo.signInWithGoogleProfile("Jahid", "jahid_${System.nanoTime()}@gmail.com").getOrThrow()
            val creator2 = repo.signInWithGoogleProfile("Kamal", "kamal_${System.nanoTime()}@gmail.com").getOrThrow()
            val intruder = repo.signInWithGoogleProfile("Stranger", "stranger_${System.nanoTime()}@gmail.com").getOrThrow()

            val ch1 = repo.createChannel(
                ownerUserId = creator1.id,
                name = "Dhaka Vision Studio",
                phone = "+8801712345678",
                email = "jahid@gmail.com",
                category = "Entertainment",
                channelType = ChannelType.CREATOR
            ).getOrThrow()

            val ch2 = repo.createChannel(
                ownerUserId = creator2.id,
                name = "Kamal Cinema",
                phone = "+8801812345678",
                email = "kamal@gmail.com",
                category = "Movie & Drama",
                channelType = ChannelType.CREATOR
            ).getOrThrow()

            // 1. Non-owner cannot change 29 verification controls
            val deniedControls = repo.ownerUpdateVerificationControls(
                actingUserId = creator1.id,
                controls = ChannelVerificationControlConfigEntity(id = 1, genderEnabled = false)
            )
            assertTrue(deniedControls.isFailure)

            // 2. Owner cannot bypass mandatory security rules (items 24-26 always stay ON)
            val updatedControls = repo.ownerUpdateVerificationControls(
                actingUserId = owner.id,
                controls = ChannelVerificationControlConfigEntity(
                    id = 1,
                    genderEnabled = false,
                    identityConsentEnabled = false,
                    dataStorageConsentEnabled = false,
                    duplicateIdDetectionEnabled = false
                )
            ).getOrThrow()
            assertFalse(updatedControls.genderEnabled)
            assertTrue(updatedControls.identityConsentEnabled)
            assertTrue(updatedControls.dataStorageConsentEnabled)
            assertTrue(updatedControls.duplicateIdDetectionEnabled)

            // 3. Missing mandatory consents must fail
            val noConsent = repo.submitChannelVerification(
                channelId = ch1.id,
                ownerUserId = creator1.id,
                channelName = ch1.name,
                ownerFullName = "Md Jahid Rahman",
                nidCardNumber = "1234567890123",
                nidFrontImageUri = "content://id/front1.jpg",
                selfieImageUri = "content://selfie/jahid.jpg",
                countryName = "বাংলাদেশ",
                divisionCity = "ঢাকা বিভাগ, ঢাকা",
                thanaPostVillage = "ধানমন্ডি, 1209",
                phone = "+8801712345678",
                email = "jahid@gmail.com",
                dateOfBirth = "01-01-1990",
                nationality = "বাংলাদেশী",
                countryCode = "BD",
                divisionOrState = "ঢাকা বিভাগ",
                districtOrCity = "ঢাকা",
                thanaOrLocalArea = "ধানমন্ডি",
                postOffice = "ধানমন্ডি",
                postalCode = "1209",
                villageStreetAddress = "House #12, Road 3",
                consentSubmitOwnId = false,
                consentVerifyIdentity = true,
                consentSecureStorage = true,
                isEnhancedV2Form = true
            )
            assertTrue(noConsent.isFailure)

            // 4. Valid V2 submission encrypts into AES-GCM vault & enforces RBAC
            val submitted1 = repo.submitChannelVerification(
                channelId = ch1.id,
                ownerUserId = creator1.id,
                channelName = ch1.name,
                ownerFullName = "Md Jahid Rahman",
                nidCardNumber = "1234567890123",
                nidFrontImageUri = "content://id/front1.jpg",
                nidBackImageUri = "content://id/back1.jpg",
                selfieImageUri = "content://selfie/jahid.jpg",
                countryName = "বাংলাদেশ",
                divisionCity = "ঢাকা বিভাগ, ঢাকা",
                thanaPostVillage = "ধানমন্ডি, 1209",
                phone = "+8801712345678",
                email = "jahid@gmail.com",
                dateOfBirth = "01-01-1990",
                nationality = "বাংলাদেশী",
                countryCode = "BD",
                divisionOrState = "ঢাকা বিভাগ",
                districtOrCity = "ঢাকা",
                thanaOrLocalArea = "ধানমন্ডি",
                postOffice = "ধানমন্ডি",
                postalCode = "1209",
                villageStreetAddress = "House #12, Road 3",
                consentSubmitOwnId = true,
                consentVerifyIdentity = true,
                consentSecureStorage = true,
                isEnhancedV2Form = true
            ).getOrThrow()

            val rawCipher = vault.readCipherPreview(submitted1.encryptedVaultRef)
            assertTrue(rawCipher.isNotBlank())
            assertNotEquals("1234567890123", rawCipher)

            // Intruder blocked by RBAC
            val intruderAccess = repo.getAuthorizedVerificationSnapshot(ch1.id, intruder.id)
            assertTrue(intruderAccess.isFailure)
            assertTrue(intruderAccess.exceptionOrNull() is SecurityException)

            // Owner & creator allowed
            val ownerSnapshot = repo.getAuthorizedVerificationSnapshot(ch1.id, owner.id).getOrThrow()
            assertEquals("1234567890123", ownerSnapshot.nidCardNumber)

            // 5. Duplicate NID triggers CRITICAL finding & Owner Security Alert
            repo.submitChannelVerification(
                channelId = ch2.id,
                ownerUserId = creator2.id,
                channelName = ch2.name,
                ownerFullName = "Kamal Mia",
                nidCardNumber = "1234567890123",
                nidFrontImageUri = "content://id/front2.jpg",
                selfieImageUri = "content://selfie/kamal.jpg",
                countryName = "বাংলাদেশ",
                divisionCity = "ঢাকা বিভাগ, ঢাকা",
                thanaPostVillage = "মিরপুর",
                phone = "+8801812345678",
                email = "kamal@gmail.com",
                dateOfBirth = "05-05-1992",
                nationality = "বাংলাদেশী",
                countryCode = "BD",
                divisionOrState = "ঢাকা বিভাগ",
                districtOrCity = "ঢাকা",
                thanaOrLocalArea = "মিরপুর",
                postOffice = "মিরপুর-১০",
                postalCode = "1216",
                villageStreetAddress = "Road 4",
                consentSubmitOwnId = true,
                consentVerifyIdentity = true,
                consentSecureStorage = true,
                isEnhancedV2Form = true
            ).getOrThrow()

            val findings = repo.aiFindings.first()
            assertTrue(findings.any { it.targetId == ch2.id && it.severity == "CRITICAL" })

            // 6. Rejection -> Reason stored -> Correction Appeal -> Approval -> Verified badge
            repo.adminReviewChannelVerification(
                channelId = ch1.id,
                approved = false,
                note = "NID ছবি ঝাপসা, স্পষ্ট ছবি দিন।",
                actingUserId = owner.id
            ).getOrThrow()
            val afterReject = db.tuboxDao().getChannelVerification(ch1.id)!!
            assertEquals(ChannelVerificationStatus.REJECTED, afterReject.status)
            assertEquals("NID ছবি ঝাপসা, স্পষ্ট ছবি দিন।", afterReject.rejectionReason)

            val appeal = repo.requestVerificationInfoCorrection(
                channelId = ch1.id,
                ownerUserId = creator1.id,
                correctionNote = "আমার জন্মতারিখ 02-02-1990 হবে।"
            ).getOrThrow()
            assertTrue(appeal.correctionRequested)

            repo.adminReviewChannelVerification(
                channelId = ch1.id,
                approved = true,
                note = "Verified OK",
                actingUserId = owner.id
            ).getOrThrow()
            val approvedCh = db.tuboxDao().getChannelById(ch1.id)!!
            assertTrue(approvedCh.isVerified)
            assertEquals(100, db.tuboxDao().getChannelVerification(ch1.id)!!.verificationProgressPercent)

            // 7. Data Erasure scrubs encrypted vault and NID numbers
            repo.eraseSensitiveVerificationData(ch1.id, creator1.id).getOrThrow()
            val purged = db.tuboxDao().getChannelVerification(ch1.id)!!
            assertEquals("", purged.nidCardNumber)
            assertEquals("", purged.selfieImageUri)
            assertTrue(purged.dataPurgedAtMs > 0L)
        } finally {
            db.close()
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp")
    fun channel_home_banner_removes_youdvd_text_shows_camera_editor_and_verified_banner_on_mobile() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()

        runBlocking(Dispatchers.IO) {
            val owner = vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
            vm.repository.ownerUpdateVerificationControls(
                owner.id,
                ChannelVerificationControlConfigEntity(id = 1, verifiedBadgeEnabled = true)
            )
            val creator = vm.repository.signInWithGoogleProfile("DhakaCreator", "dhaka_creator_$suffix@gmail.com").getOrThrow()
            val dao = TuboxDatabase.getInstance(app).tuboxDao()
            dao.upsertChannel(
                ChannelEntity(
                    id = "ch_banner_mob_$suffix",
                    ownerUserId = creator.id,
                    name = "Dhaka Vision Studio",
                    handle = "@dhakavision",
                    description = "Original Bangla series",
                    phone = "+8801712345678",
                    email = creator.email,
                    category = "Entertainment",
                    channelType = ChannelType.CREATOR,
                    bannerUri = "content://tubox.test/custom_banner.jpg",
                    isVerified = true,
                    verificationStatus = ChannelVerificationStatus.VERIFIED
                )
            )
        }

        composeRule.setContent {
            TuboxTheme {
                ChannelPageScreen(
                    channelId = null,
                    vm = vm,
                    strings = TuboxStrings.forLanguage(AppLanguage.BENGALI),
                    onCreateChannel = {},
                    onOpenStudio = {},
                    onWatchVideo = {},
                    onOpenSignIn = {},
                    onMessageCreator = {}
                )
            }
        }
        composeRule.waitForIdle()

        // No "YOU DVD" banner branding or "Create • Share • Grow" in the hero banner area
        composeRule.onNodeWithTag("channel_hero_banner_card").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_channel_banner_btn").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Create • Share • Grow").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("channel_verified_success_banner").assertIsDisplayed()

        // Open banner editor dialog and verify Gallery, Computer, Crop, Position, Preview, Save, Remove controls
        composeRule.onNodeWithTag("edit_channel_banner_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("channel_banner_editor_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("banner_pick_gallery_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("banner_pick_computer_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("banner_mode_crop_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("banner_mode_position_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("banner_mode_preview_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("banner_save_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("banner_remove_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h768dp")
    fun verification_form_and_owner_29_controls_render_and_react_dynamically_on_tablet_desktop() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()
        var ownerId = ""

        runBlocking(Dispatchers.IO) {
            val owner = vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
            ownerId = owner.id
            vm.repository.ownerUpdateVerificationControls(ownerId, ChannelVerificationControlConfigEntity(id = 1))
            val creator = vm.repository.signInWithGoogleProfile("DesktopCreator", "desk_creator_$suffix@gmail.com").getOrThrow()
            val dao = TuboxDatabase.getInstance(app).tuboxDao()
            dao.upsertChannel(
                ChannelEntity(
                    id = "ch_ver_tab_$suffix",
                    ownerUserId = creator.id,
                    name = "Desktop Studio",
                    phone = "+8801712345678",
                    email = creator.email,
                    category = "Tech",
                    channelType = ChannelType.CREATOR
                )
            )
        }

        val showOwnerControls = androidx.compose.runtime.mutableStateOf(false)
        composeRule.setContent {
            TuboxTheme {
                if (!showOwnerControls.value) {
                    ChannelSettingsVerificationScreen(
                        vm = vm,
                        strings = TuboxStrings.forLanguage(AppLanguage.BENGALI),
                        onCreateChannel = {},
                        onOpenChannelPage = {},
                        onOpenSignIn = {}
                    )
                } else {
                    val liveControls by vm.channelVerificationControls.collectAsStateWithLifecycle()
                    androidx.compose.foundation.layout.Column(
                        modifier = androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())
                    ) {
                        OwnerVerificationControlsCard(
                            vm = vm,
                            controls = liveControls,
                            isBn = true,
                            nidVerificationEnabled = false,
                            onToggleNidVerification = { vm.ownerSetNidVerification(it) }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("channel_verification_form").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_verification_form")
            .performScrollToNode(hasTestTag("verify_dob_input"))
        composeRule.onNodeWithTag("verify_dob_input").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_verification_form")
            .performScrollToNode(hasTestTag("verify_gender_male"))
        composeRule.onNodeWithTag("verify_gender_male").assertIsDisplayed()

        // Owner disables gender toggle -> field hides dynamically on user form!
        runBlocking(Dispatchers.IO) {
            val cur = vm.repository.channelVerificationControls.first()
            vm.repository.ownerUpdateVerificationControls(ownerId, cur.copy(genderEnabled = false))
        }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("verify_gender_male").fetchSemanticsNodes().size)

        // Owner re-enables gender toggle -> field returns cleanly!
        runBlocking(Dispatchers.IO) {
            val cur = vm.repository.channelVerificationControls.first()
            vm.repository.ownerUpdateVerificationControls(ownerId, cur.copy(genderEnabled = true))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("channel_verification_form")
            .performScrollToNode(hasTestTag("verify_gender_male"))
        composeRule.onNodeWithTag("verify_gender_male").assertIsDisplayed()

        // Switch active user back to App Owner & show Owner 29-toggle panel on Tablet/Desktop width
        runBlocking(Dispatchers.IO) {
            vm.repository.signInAsAppOwner("jabedkawsar055@gmail.com", "dulal1525", null).getOrThrow()
        }
        composeRule.runOnUiThread { showOwnerControls.value = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_verification_controls_card").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_ver_ctrl_personal_identity").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_ver_ctrl_country_address").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_ver_ctrl_verified_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_ver_ctrl_alt_number").performScrollTo().performClick()
        composeRule.waitForIdle()

        runBlocking(Dispatchers.IO) {
            assertFalse(vm.repository.channelVerificationControls.first().alternateContactEnabled)
        }
    }
}
