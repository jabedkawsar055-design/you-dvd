package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.auth.MobileAuthErrorCode
import com.example.auth.MobileAuthException
import com.example.auth.OtpDeliveryChannel
import com.example.auth.OtpDeliveryStatus
import com.example.auth.PinSecurityHasher
import com.example.auth.PinValidationError
import com.example.auth.SmsDispatchGateway
import com.example.auth.SmsDispatchResult
import com.example.auth.SmsRetrieverHelper
import com.example.data.local.AuthGovernanceConfigEntity
import com.example.data.local.OtpChallengeEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserEntity
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxRepository
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.ui.screens.YouDvdRegistrationMockupCard
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.MobileOtpUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InternationalMobileOtpPinRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var prefs: UserPreferencesDataStore
    private lateinit var repo: TuboxRepository

    private var lastSentCode: String = ""
    private var lastSentPhone: String = ""
    private var gatewayShouldSend: Boolean = true

    private val testGateway = object : SmsDispatchGateway {
        override fun isLiveGatewayConfigured(): Boolean = gatewayShouldSend
        override fun isChannelGatewayConfigured(
            channel: OtpDeliveryChannel,
            endpointOverride: String
        ): Boolean = gatewayShouldSend

        override suspend fun sendVerificationSms(
            phoneNumber: String,
            code: String,
            appHashSignature: String,
            language: AppLanguage,
            purpose: String
        ): SmsDispatchResult {
            if (!gatewayShouldSend) return SmsDispatchResult.GatewayNotConfigured
            lastSentPhone = phoneNumber
            lastSentCode = code
            return SmsDispatchResult.Dispatched("TEST_GATEWAY", "ref_${System.nanoTime()}")
        }
    }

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
        repo.smsDispatchGateway = testGateway
        gatewayShouldSend = true
        lastSentCode = ""
        lastSentPhone = ""
    }

    @After
    fun teardown() {
        db.close()
    }

    private suspend fun enableSmsByOwner() {
        val owner = UserEntity(
            id = "usr_owner_mobile_test",
            displayName = "Owner",
            email = "owner@tubox.app",
            isAppOwner = true,
            isAdmin = true
        )
        db.tuboxDao().upsertUser(owner)
        repo.updateAuthGovernanceConfig(
            actingUserId = owner.id,
            updatedConfig = AuthGovernanceConfigEntity(id = 1, smsEnabled = true)
        ).getOrThrow()
    }

    @Test
    fun pin_hasher_salts_hashes_and_verifies_constant_time_and_numeric_pin_rules() {
        val hash1 = PinSecurityHasher.hashSecret("12345")
        val hash2 = PinSecurityHasher.hashSecret("12345")
        assertTrue(hash1.startsWith("pbkdf2_sha256$10000$"))
        assertNotEquals("Each hash must generate a unique random salt", hash1, hash2)
        assertTrue(PinSecurityHasher.verifySecret("12345", hash1))
        assertFalse(PinSecurityHasher.verifySecret("12346", hash1))

        assertEquals(PinValidationError.NONE, PinSecurityHasher.validateNewNumericPin("1234", "1234"))
        assertEquals(PinValidationError.NONE, PinSecurityHasher.validateNewNumericPin("987654", "987654"))
        assertEquals(PinValidationError.INVALID_LENGTH_OR_DIGITS, PinSecurityHasher.validateNewNumericPin("123", "123"))
        assertEquals(PinValidationError.INVALID_LENGTH_OR_DIGITS, PinSecurityHasher.validateNewNumericPin("12a4", "12a4"))
        assertEquals(PinValidationError.MISMATCH, PinSecurityHasher.validateNewNumericPin("1234", "1235"))
    }

    @Test
    fun sms_retriever_extracts_exact_5_digit_code_from_app_hash_message() {
        val sampleSms = SmsRetrieverHelper.formatSmsRetrieverBody(
            code = "74920",
            appHash = "FA+9qCX9VSu",
            senderName = "YOU DVD"
        )
        assertEquals("74920", SmsRetrieverHelper.extractFiveDigitCode(sampleSms))
        assertEquals("03819", SmsRetrieverHelper.extractFiveDigitCode("Your code is 03819. Valid for 3 minutes."))
        assertNull(SmsRetrieverHelper.extractFiveDigitCode("No code 123456 or 1234 here"))
    }

    @Test
    fun unconfigured_sms_gateway_reports_honestly_and_never_fakes_otp_success() = runTest {
        enableSmsByOwner()
        gatewayShouldSend = false
        val result = repo.requestMobileOtp(
            countryDialCode = "+880",
            mobileNumber = "01711000111",
            purpose = "REGISTER"
        )
        assertEquals(OtpDeliveryStatus.GATEWAY_NOT_CONFIGURED, result.status)
        assertNull("Unconfigured gateway must not leave active challenge", db.tuboxDao().getLatestOtpChallenge("+8801711000111", "REGISTER"))
    }

    @Test
    fun otp_registration_enforces_cooldown_expiry_lockout_duplicate_phone_and_recovery() = runTest {
        // Fresh default config disables SMS OTP until Owner explicitly enables it
        val defaultBlocked = repo.requestMobileOtp("+880", "01711000999", purpose = "REGISTER")
        assertEquals(OtpDeliveryStatus.CHANNEL_DISABLED, defaultBlocked.status)

        enableSmsByOwner()
        val suffix = (System.nanoTime() % 1_000_000L).toString().padStart(6, '0')
        val phone = "01722$suffix"

        // 1. Send initial OTP -> succeeds and sets 60s cooldown
        val req1 = repo.requestMobileOtp("+880", phone, purpose = "REGISTER")
        assertEquals(OtpDeliveryStatus.SENT, req1.status)
        assertEquals(5, lastSentCode.length)
        val generatedCode = lastSentCode

        // 2. Immediate resend blocked by 60s cooldown
        val reqCooldown = repo.requestMobileOtp("+880", phone, purpose = "REGISTER")
        assertEquals(OtpDeliveryStatus.COOLDOWN_ACTIVE, reqCooldown.status)
        assertTrue(reqCooldown.cooldownSecondsRemaining > 0)

        // 3. Invalid OTP is rejected; 5 wrong attempts lock challenge
        repeat(5) { idx ->
            val wrongRes = repo.registerGeneralUserWithMobileOtp(
                fullName = "নাবিল হাসান",
                countryDialCode = "+880",
                mobileNumber = phone,
                pinCode = "45678",
                confirmPinCode = "45678",
                otpCode = "00000"
            )
            assertTrue(wrongRes.isFailure)
            val err = wrongRes.exceptionOrNull() as? MobileAuthException
            assertNotNull(err)
            if (idx < 4) {
                assertEquals(MobileAuthErrorCode.OTP_INVALID, err?.code)
            } else {
                assertEquals(MobileAuthErrorCode.OTP_LOCKED, err?.code)
            }
        }

        // 4. Clear locked challenge so test inspects the expired challenge directly
        db.tuboxDao().deletePreviousChallengesForPhone("+8801722$suffix", "REGISTER", "__none__")
        val expiredChallenge = OtpChallengeEntity(
            challengeId = "otp_exp_$suffix",
            phoneNumber = "+8801722$suffix",
            purpose = "REGISTER",
            codeHash = PinSecurityHasher.hashSecret("54321"),
            expiresAtMs = System.currentTimeMillis() - 1_000L,
            resendAvailableAtMs = System.currentTimeMillis() - 120_000L,
            attemptCount = 0,
            maxAttempts = 5,
            isLocked = false,
            isVerified = false,
            deliveryMode = "GATEWAY_DISPATCHED",
            createdAtMs = System.currentTimeMillis() - 240_000L
        )
        db.tuboxDao().upsertOtpChallenge(expiredChallenge)
        val expiredAttempt = repo.registerGeneralUserWithMobileOtp(
            fullName = "নাবিল হাসান",
            countryDialCode = "+880",
            mobileNumber = phone,
            pinCode = "45678",
            confirmPinCode = "45678",
            otpCode = "54321"
        )
        assertEquals(MobileAuthErrorCode.OTP_EXPIRED, (expiredAttempt.exceptionOrNull() as? MobileAuthException)?.code)

        // 5. Issue fresh valid OTP and complete registration -> usr_ permanent ID, no channel created
        val validReq = repo.requestMobileOtp("+880", phone, purpose = "REGISTER")
        assertEquals(OtpDeliveryStatus.SENT, validReq.status)
        val regUser = repo.registerGeneralUserWithMobileOtp(
            fullName = "নাবিল হাসান",
            countryDialCode = "+880",
            mobileNumber = phone,
            pinCode = "45678",
            confirmPinCode = "45678",
            otpCode = lastSentCode
        ).getOrThrow()
        assertTrue(regUser.id.startsWith("usr_"))
        assertNull("Registration must not auto-create channel", repo.observeChannelByOwner(regUser.id).first())
        assertTrue(PinSecurityHasher.verifySecret("45678", regUser.passwordHash))

        // 6. Duplicate phone registration blocked cleanly
        val dupOtp = repo.requestMobileOtp("+880", phone, purpose = "REGISTER")
        assertEquals(OtpDeliveryStatus.DUPLICATE_PHONE, dupOtp.status)

        // 7. Login succeeds with PIN, fails with wrong PIN
        repo.signOut()
        assertTrue(repo.loginWithMobilePassword("+8801722$suffix", "99999").isFailure)
        val loggedIn = repo.loginWithMobilePassword("+8801722$suffix", "45678").getOrThrow()
        assertEquals(regUser.id, loggedIn.id)

        // 8. PIN Recovery with OTP updates PIN and invalidates old PIN
        repo.signOut()
        val recReq = repo.requestMobileOtp("+880", phone, purpose = "RECOVERY")
        assertEquals(OtpDeliveryStatus.SENT, recReq.status)
        repo.recoverMobilePinWithOtp(
            countryDialCode = "+880",
            mobileNumber = phone,
            otpCode = lastSentCode,
            newPinCode = "890123",
            confirmPinCode = "890123"
        ).getOrThrow()
        assertTrue(repo.loginWithMobilePassword("+8801722$suffix", "45678").isFailure)
        assertEquals(regUser.id, repo.loginWithMobilePassword("+8801722$suffix", "890123").getOrThrow().id)
        assertNotEquals(generatedCode, "")
    }

    @Test
    fun all_15_languages_provide_distinct_localized_registration_strings_and_step2_has_no_otp_or_email() {
        val seenNextLabels = mutableSetOf<String>()
        AppLanguage.entries.forEach { lang ->
            val uiStrings = TuboxStrings.forLanguage(lang)
            val reg = uiStrings.registration
            assertTrue("Tagline missing for $lang", reg.brandTagline.isNotBlank())
            assertTrue("Step 2 title missing for $lang", reg.step2DetailsHeader.isNotBlank())
            assertTrue("Next step missing for $lang", reg.nextStepButton.isNotBlank())
            assertTrue("Footer missing for $lang", reg.globalPlatformFooter.isNotBlank())
            assertTrue("Congrats missing for $lang", reg.congratsHeadline.isNotBlank())
            seenNextLabels.add(reg.nextStepButton)
        }
        assertEquals("All 15 languages should translate Next Step button", AppLanguage.entries.size, seenNextLabels.size)

        // Render 5-step Registration UI in Arabic (RTL)
        val targetLang = AppLanguage.ARABIC
        composeRule.setContent {
            TuboxTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    YouDvdRegistrationMockupCard(
                        language = targetLang,
                        strings = TuboxStrings.forLanguage(targetLang),
                        otpUiState = MobileOtpUiState(
                            availableChannels = listOf(OtpDeliveryChannel.SMS),
                            selectedChannel = OtpDeliveryChannel.SMS
                        ),
                        governance = AuthGovernanceConfigEntity(id = 1, smsEnabled = true),
                        isSigningInWithGoogle = false,
                        googleSignInAvailable = true,
                        savedGoogleAccounts = emptyList(),
                        onOpenHome = {},
                        onRequestOtp = { _, _, _, _, _, onDispatched -> onDispatched() },
                        onSubmitMobileOtpRegistration = { _, _, _, _, _, _, _, _ -> },
                        onGoogleCredentialRegister = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("registration_form_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_step1_mobile_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Step 2 must show Name, Phone, PIN, Confirm PIN ONLY — zero OTP boxes and zero email box
        composeRule.onNodeWithTag("reg_step2_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_name_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_phone_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_pin_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_confirm_pin_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_global_footer").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("reg_otp_section").assertCountEquals(0)
        composeRule.onAllNodesWithTag("reg_step3_email_input").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w1024dp-h768dp")
    fun registration_card_on_tablet_caps_width_cleanly_and_advances_step_1_to_5() {
        val lang = AppLanguage.BENGALI
        composeRule.setContent {
            TuboxTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    YouDvdRegistrationMockupCard(
                        language = lang,
                        strings = TuboxStrings.forLanguage(lang),
                        otpUiState = MobileOtpUiState(
                            availableChannels = listOf(OtpDeliveryChannel.SMS),
                            selectedChannel = OtpDeliveryChannel.SMS
                        ),
                        governance = AuthGovernanceConfigEntity(id = 1, smsEnabled = true),
                        isSigningInWithGoogle = false,
                        googleSignInAvailable = true,
                        savedGoogleAccounts = emptyList(),
                        onOpenHome = {},
                        onRequestOtp = { _, _, _, _, _, onDispatched -> onDispatched() },
                        onSubmitMobileOtpRegistration = { fullName, dialCode, mobile, _, _, _, _, onSuccess ->
                            onSuccess(
                                UserEntity(
                                    id = "usr_tablet_step5",
                                    displayName = fullName,
                                    phoneNumber = "$dialCode$mobile"
                                )
                            )
                        },
                        onGoogleCredentialRegister = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val cardBounds = composeRule.onNodeWithTag("reg_step1_card").fetchSemanticsNode().boundsInRoot
        val density = context.resources.displayMetrics.density
        assertTrue("Adaptive tablet registration card should constrain max width <= 610dp", (cardBounds.width / density) <= 610f)

        composeRule.onNodeWithTag("reg_step1_mobile_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reg_name_input").performTextInput("নাবিল হাসান")
        composeRule.onNodeWithTag("reg_phone_input").performTextInput("01712345678")
        composeRule.onNodeWithTag("reg_pin_input").performTextInput("12345")
        composeRule.onNodeWithTag("reg_confirm_pin_input").performTextInput("12345")
        composeRule.onNodeWithTag("reg_step2_next_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reg_step3_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_send_otp_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reg_otp_section").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_otp_input").performTextInput("48217")
        composeRule.onNodeWithTag("reg_complete_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reg_step5_done_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_step5_start_btn").assertIsDisplayed()
    }

    @Test
    fun room_migration_39_to_40_creates_otp_challenges_table() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(39) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqliteDb = helper.writableDatabase
        TuboxDatabase.MIGRATION_39_40.migrate(sqliteDb)
        sqliteDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='otp_challenges'").use { c ->
            assertTrue("otp_challenges table must exist after migration 39->40", c.moveToFirst())
            assertEquals("otp_challenges", c.getString(0))
        }
        helper.close()
    }
}
