package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.cloud.GoogleAuthProfile
import com.example.cloud.GoogleSignInHelper
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxRepository
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.ui.screens.MyAccountScreen
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import com.example.util.AccountIdentityValidator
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InternationalGoogleAuthRobolectricTest {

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
    fun account_identity_validator_blocks_random_fake_typo_and_malformed_emails_while_accepting_real_emails() {
        val valid1 = AccountIdentityValidator.validateEmail("  Jahid.Rahman2025@Gmail.Com  ")
        assertTrue(valid1.isValid)
        assertEquals("jahid.rahman2025@gmail.com", valid1.normalizedEmail)

        val valid2 = AccountIdentityValidator.validateEmail("creator+studio@youdvd-partner.org")
        assertTrue(valid2.isValid)
        assertEquals("creator+studio@youdvd-partner.org", valid2.normalizedEmail)

        val invalidSamples = listOf(
            "",
            "   ",
            "@gmail.com",
            "foo@bar",
            "bad email@gmail.com",
            "a..b@gmail.com",
            "user@gmial.com",
            "user@gmal.com",
            "user@yhoo.com",
            "ab@gmail.com",
            "asdf@gmail.com",
            "fake@gmail.com",
            "qwerty@yahoo.com",
            "random@mailinator.com",
            "spam@10minutemail.com"
        )
        invalidSamples.forEach { sample ->
            val res = AccountIdentityValidator.validateEmail(sample, allowInternalTestDomains = false)
            assertFalse("Expected '$sample' to be rejected", res.isValid)
        }

        // Optional empty is allowed, optional garbage is rejected
        assertTrue(AccountIdentityValidator.validateOptionalEmail("   ", allowInternalTestDomains = false).isValid)
        assertFalse(AccountIdentityValidator.validateOptionalEmail("abc@gmial.com", allowInternalTestDomains = false).isValid)
    }

    @Test
    fun google_signin_helper_official_add_and_signup_intents_are_properly_configured() {
        val addIntent = GoogleSignInHelper.buildAddGoogleAccountIntent()
        assertEquals(Settings.ACTION_ADD_ACCOUNT, addIntent.action)
        val accountTypes = addIntent.getStringArrayExtra(Settings.EXTRA_ACCOUNT_TYPES)
        assertNotNull(accountTypes)
        assertEquals(listOf("com.google"), accountTypes!!.toList())

        val signupIntent = GoogleSignInHelper.buildCreateGoogleAccountWebIntent()
        assertEquals(Intent.ACTION_VIEW, signupIntent.action)
        assertEquals("https://accounts.google.com/signup", signupIntent.dataString)
    }

    @Test
    fun firebase_google_signin_deduplicates_accounts_never_stores_password_and_preserves_channel_and_id() = runTest {
        val suffix = System.nanoTime()
        val googleId = "google_sub_$suffix"
        val firstLogin = repo.signInWithFirebaseGoogle(
            GoogleAuthProfile(
                uid = "fb_uid_$suffix",
                displayName = "Rafiq Studio",
                email = "Rafiq.Official.$suffix@gmail.com",
                photoUrl = "https://lh3.googleusercontent.com/a/rafiq",
                emailVerified = true,
                googleAccountId = googleId
            )
        ).getOrThrow()

        assertTrue(firstLogin.emailVerified)
        assertEquals(googleId, firstLogin.googleAccountId)
        assertEquals("rafiq.official.$suffix@gmail.com", firstLogin.email)
        assertEquals("", firstLogin.passwordHash)
        assertTrue(AccountIdentityValidator.isVerifiedGoogleUser(firstLogin))

        // Create channel tied to the verified user
        val channel = repo.createChannel(
            ownerUserId = firstLogin.id,
            name = "Rafiq Cinema",
            phone = "+8801712000111",
            email = firstLogin.email
        ).getOrThrow()

        // Re-authenticate with changed UID / upper-cased email but same googleAccountId: must NOT duplicate
        repo.signOut()
        val relogin = repo.signInWithFirebaseGoogle(
            GoogleAuthProfile(
                uid = "fb_uid_rotated_$suffix",
                displayName = "Rafiq Studio Updated",
                email = "RAFIQ.OFFICIAL.$suffix@GMAIL.COM",
                photoUrl = "",
                emailVerified = true,
                googleAccountId = googleId
            )
        ).getOrThrow()

        assertEquals(firstLogin.id, relogin.id)
        assertEquals(channel.id, repo.observeChannelByOwner(relogin.id).first()?.id)

        // Ensure only 1 user exists for that normalized email / Google ID
        val allMatching = db.tuboxDao().observeAllUsers().first().count {
            it.googleAccountId == googleId || it.email.equals(firstLogin.email, ignoreCase = true)
        }
        assertEquals(1, allMatching)

        // Reject invalid garbage email even if somehow passed
        val badResult = repo.signInWithFirebaseGoogle(
            GoogleAuthProfile(
                uid = "bad_uid",
                displayName = "Garbage",
                email = "asdf@gmial.com",
                photoUrl = "",
                emailVerified = true,
                googleAccountId = "bad_sub"
            )
        )
        assertTrue(badResult.isFailure)
    }

    @Test
    fun mobile_user_can_link_google_account_prevent_duplicates_and_safely_disconnect_only_with_fallback_mobile() = runTest {
        val suffix = (System.nanoTime() % 1_000_000L).toString().padStart(6, '0')

        // User A registers with mobile and creates a channel
        val mobileUser = repo.registerGeneralUserWithMobile(
            fullName = "Karim Creator",
            countryDialCode = "+880",
            mobileNumber = "01715$suffix"
        ).getOrThrow()
        val channel = repo.createChannel(
            ownerUserId = mobileUser.id,
            name = "Karim Media",
            phone = mobileUser.phoneNumber,
            email = "karim.ch.$suffix@gmail.com"
        ).getOrThrow()

        // Link verified Google account to existing mobile user
        val linkedUser = repo.linkGoogleAccountToUser(
            actingUserId = mobileUser.id,
            profile = GoogleAuthProfile(
                uid = "fb_karim_$suffix",
                displayName = "Karim Google",
                email = "karim.verified.$suffix@gmail.com",
                photoUrl = "",
                emailVerified = true,
                googleAccountId = "g_sub_karim_$suffix"
            )
        ).getOrThrow()

        assertEquals(mobileUser.id, linkedUser.id)
        assertEquals("g_sub_karim_$suffix", linkedUser.googleAccountId)
        assertEquals("karim.verified.$suffix@gmail.com", linkedUser.email)
        assertTrue(linkedUser.emailVerified)
        assertTrue(AccountIdentityValidator.hasFallbackMobileCredential(linkedUser))
        assertEquals(channel.id, repo.observeChannelByOwner(linkedUser.id).first()?.id)

        // Another user cannot link Karim's Google account (duplicate prevention)
        val userB = repo.registerGeneralUserWithMobile(
            fullName = "Other User",
            countryDialCode = "+880",
            mobileNumber = "01815$suffix"
        ).getOrThrow()
        val duplicateLinkAttempt = repo.linkGoogleAccountToUser(
            actingUserId = userB.id,
            profile = GoogleAuthProfile(
                uid = "fb_karim_$suffix",
                displayName = "Steal",
                email = "karim.verified.$suffix@gmail.com",
                photoUrl = "",
                emailVerified = true,
                googleAccountId = "g_sub_karim_$suffix"
            )
        )
        assertTrue(duplicateLinkAttempt.isFailure)

        // Disconnecting Google from Karim succeeds because fallback mobile exists AND channel stays safe
        val disconnected = repo.disconnectGoogleAccount(linkedUser.id).getOrThrow()
        assertEquals("", disconnected.googleAccountId)
        assertFalse(disconnected.emailVerified)
        assertEquals(mobileUser.phoneNumber, disconnected.phoneNumber)
        assertEquals(channel.id, repo.observeChannelByOwner(disconnected.id).first()?.id)

        // User C with Google ONLY (no mobile fallback) CANNOT disconnect Google account
        val googleOnlyUser = repo.signInWithFirebaseGoogle(
            GoogleAuthProfile(
                uid = "fb_only_$suffix",
                displayName = "Google Only",
                email = "googleonly.$suffix@gmail.com",
                photoUrl = "",
                emailVerified = true,
                googleAccountId = "g_only_sub_$suffix"
            )
        ).getOrThrow()
        assertFalse(AccountIdentityValidator.hasFallbackMobileCredential(googleOnlyUser))
        assertTrue(repo.disconnectGoogleAccount(googleOnlyUser.id).isFailure)
    }

    @Test
    fun room_migration_38_to_39_adds_google_identity_columns_without_losing_existing_users() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null) // in-memory SQLite DB
                .callback(object : SupportSQLiteOpenHelper.Callback(38) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `users` (
                                `id` TEXT NOT NULL PRIMARY KEY,
                                `displayName` TEXT NOT NULL,
                                `email` TEXT NOT NULL,
                                `phoneNumber` TEXT NOT NULL,
                                `avatarUri` TEXT NOT NULL,
                                `passwordHash` TEXT NOT NULL,
                                `isGoogleAccount` INTEGER NOT NULL,
                                `isAdmin` INTEGER NOT NULL,
                                `isAppOwner` INTEGER NOT NULL,
                                `isBlocked` INTEGER NOT NULL,
                                `createdAtMs` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `users` VALUES (
                                'legacy_user_1', 'Legacy User', 'legacy@gmail.com', '+8801700000001',
                                '', '', 1, 0, 0, 0, 1700000000000
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val sqliteDb = helper.writableDatabase
        TuboxDatabase.MIGRATION_38_39.migrate(sqliteDb)

        sqliteDb.query("SELECT id, email, googleAccountId, emailVerified, emailVerifiedAtMs FROM users WHERE id = 'legacy_user_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("legacy_user_1", c.getString(0))
            assertEquals("legacy@gmail.com", c.getString(1))
            assertEquals("", c.getString(2))
            assertEquals(0, c.getInt(3))
            assertEquals(0L, c.getLong(4))
        }
        helper.close()
    }

    @Test
    fun account_ui_validates_invalid_emails_shows_official_add_google_option_and_profile_controls() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        val suffix = System.nanoTime()
        runBlocking {
            vm.repository.signOut()
            vm.setLanguage(AppLanguage.BENGALI)
        }

        composeRule.setContent {
            TuboxTheme {
                MyAccountScreen(
                    vm = vm,
                    strings = TuboxStrings.forLanguage(AppLanguage.BENGALI),
                    onCreateChannel = {},
                    onOpenMyChannel = {},
                    onOpenAdminPanel = {},
                    onOpenHome = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Prohibited clutter must not appear; Step 1 & Step 2 must NOT expose raw email input
        composeRule.onAllNodesWithTag("reg_email_input").assertCountEquals(0)
        composeRule.onAllNodesWithTag("reg_step3_email_input").assertCountEquals(0)
        composeRule.onAllNodesWithText("শর্তাবলি", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("16:9", substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("9:16", substring = true).assertCountEquals(0)

        // Step 1 shows Mobile & Google registration options and link to Login
        composeRule.onNodeWithTag("reg_step1_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_step1_mobile_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("firebase_google_signin_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_add_create_google_btn").performScrollTo().assertIsDisplayed()

        // Switching to Login mode via Step 1 link shows official Google buttons without unverified email bypass
        composeRule.onNodeWithTag("reg_step1_login_link").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("my_account_lazy_column")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("app_signin_header_card"))
        composeRule.onNodeWithTag("login_add_create_google_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("my_account_lazy_column")
            .performScrollToNode(hasTestTag("login_form_card"))
        composeRule.onNodeWithTag("login_forgot_pin_btn").performScrollTo().assertIsDisplayed()

        // Sign in with mobile + verified Google link updates Profile UI controls cleanly
        runBlocking<Unit>(Dispatchers.IO) {
            vm.repository.registerGeneralUserWithMobile(
                fullName = "UI Profile User",
                countryDialCode = "+880",
                mobileNumber = "01799${(suffix % 1_000_000L).toString().padStart(6, '0')}"
            ).getOrThrow()
        }
        val deadline1 = System.currentTimeMillis() + 6_000L
        while (System.currentTimeMillis() < deadline1 && vm.currentUser.value == null) {
            composeRule.waitForIdle()
            Thread.sleep(50)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signed_in_profile_card").assertIsDisplayed()
        composeRule.onNodeWithTag("connect_google_account_btn").performScrollTo().assertIsDisplayed()

        // Now link verified Google account -> Switch Google & Disconnect buttons appear
        runBlocking<Unit>(Dispatchers.IO) {
            val uid = vm.currentUser.value!!.id
            vm.repository.linkGoogleAccountToUser(
                actingUserId = uid,
                profile = GoogleAuthProfile(
                    uid = "fb_ui_$suffix",
                    displayName = "UI Google Linked",
                    email = "ui.linked.$suffix@gmail.com",
                    photoUrl = "",
                    emailVerified = true,
                    googleAccountId = "g_ui_sub_$suffix"
                )
            ).getOrThrow()
        }
        val deadline2 = System.currentTimeMillis() + 6_000L
        while (System.currentTimeMillis() < deadline2 && !AccountIdentityValidator.isVerifiedGoogleUser(vm.currentUser.value)) {
            composeRule.waitForIdle()
            Thread.sleep(50)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("switch_google_account_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("disconnect_google_account_btn").performScrollTo().assertIsDisplayed()
    }
}
