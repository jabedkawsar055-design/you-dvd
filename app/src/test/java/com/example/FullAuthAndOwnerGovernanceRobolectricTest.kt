package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSecureKeyStore
import com.example.auth.MobileAuthErrorCode
import com.example.auth.MobileAuthException
import com.example.auth.OtpDeliveryChannel
import com.example.auth.OtpDeliveryStatus
import com.example.auth.SmsDispatchGateway
import com.example.auth.SmsDispatchResult
import com.example.cloud.GoogleAuthProfile
import com.example.data.local.AuthGovernanceConfigEntity
import com.example.data.local.CountryAuthRuleEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserEntity
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxRepository
import com.example.localization.RegistrationLocalization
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
class FullAuthAndOwnerGovernanceRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: TuboxDatabase
    private lateinit var prefs: UserPreferencesDataStore
    private lateinit var repo: TuboxRepository

    private var gatewayConfigured: Boolean = true
    private var lastOtpCode: String = ""
    private var lastOtpChannel: OtpDeliveryChannel = OtpDeliveryChannel.SMS
    private var lastOtpTarget: String = ""

    private val multiChannelGateway = object : SmsDispatchGateway {
        override fun isLiveGatewayConfigured(): Boolean = gatewayConfigured

        override fun isChannelGatewayConfigured(
            channel: OtpDeliveryChannel,
            endpointOverride: String
        ): Boolean = gatewayConfigured

        override suspend fun sendVerificationSms(
            phoneNumber: String,
            code: String,
            appHashSignature: String,
            language: AppLanguage,
            purpose: String
        ): SmsDispatchResult {
            return sendVerificationOtp(
                channel = OtpDeliveryChannel.SMS,
                target = phoneNumber,
                countryIso = "BD",
                code = code,
                appHashSignature = appHashSignature,
                language = language,
                purpose = purpose
            )
        }

        override suspend fun sendVerificationOtp(
            channel: OtpDeliveryChannel,
            target: String,
            countryIso: String,
            code: String,
            appHashSignature: String,
            language: AppLanguage,
            purpose: String,
            endpointOverride: String,
            providerName: String,
            templateText: String,
            expiryMinutes: Int
        ): SmsDispatchResult {
            if (!gatewayConfigured) return SmsDispatchResult.GatewayNotConfigured
            lastOtpChannel = channel
            lastOtpTarget = target
            lastOtpCode = code
            return SmsDispatchResult.Dispatched(
                providerName = "TEST_${channel.id}_GATEWAY",
                referenceId = "ref_${channel.id}_${System.nanoTime()}"
            )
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
        repo.smsDispatchGateway = multiChannelGateway
        gatewayConfigured = true
        lastOtpCode = ""
        lastOtpTarget = ""
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun owner_governance_rbac_and_country_channel_policy_control_user_otp_options() = runTest {
        val owner = UserEntity(
            id = "usr_owner_1",
            displayName = "YOU DVD Owner",
            email = "owner@tubox.app",
            isAppOwner = true,
            isAdmin = true
        )
        val regular = UserEntity(
            id = "usr_regular_1",
            displayName = "Regular User",
            email = "regular@example.com",
            isAppOwner = false,
            isAdmin = false
        )
        db.tuboxDao().upsertUser(owner)
        db.tuboxDao().upsertUser(regular)

        // Non-owner MUST be blocked
        val nonOwnerAttempt = repo.updateAuthGovernanceConfig(
            actingUserId = regular.id,
            updatedConfig = AuthGovernanceConfigEntity(id = 1, whatsappEnabled = true)
        )
        assertTrue(nonOwnerAttempt.isFailure)

        // Owner enables SMS + WhatsApp + Call + Email globally and configures SA country rule
        val updatedGov = repo.updateAuthGovernanceConfig(
            actingUserId = owner.id,
            updatedConfig = AuthGovernanceConfigEntity(
                id = 1,
                smsEnabled = true,
                whatsappEnabled = true,
                voiceCallEnabled = true,
                emailOtpEnabled = true,
                whatsappSupportedCountriesCsv = "BD,SA",
                callSupportedCountriesCsv = "SA,US",
                emailSupportedCountriesCsv = "ALL",
                dailyOtpLimitPerNumber = 3,
                smsUnitCostUsd = 0.05,
                whatsappUnitCostUsd = 0.02,
                callUnitCostUsd = 0.07,
                emailUnitCostUsd = 0.005,
                requireOtpOnNewDeviceSignIn = true,
                suspiciousAttemptThreshold = 2
            )
        ).getOrThrow()
        assertTrue(updatedGov.whatsappEnabled)

        repo.upsertCountryAuthRule(
            actingUserId = owner.id,
            rule = CountryAuthRuleEntity(
                countryIso = "SA",
                smsEnabled = true,
                whatsappEnabled = true,
                callEnabled = false, // Disabled in SA even though global call is true
                emailEnabled = true,
                primaryChannel = "WHATSAPP",
                fallbackOrderCsv = "SMS,EMAIL"
            )
        ).getOrThrow()

        // Without verified email and outside Step 3 email input: Email is not offered
        val saRegPolicy = repo.resolveCountryOtpPolicy("SA", hasVerifiedEmail = false, allowEmailInputInRegistration = false)
        assertEquals(OtpDeliveryChannel.WHATSAPP, saRegPolicy.primaryChannel)
        assertEquals(listOf(OtpDeliveryChannel.WHATSAPP, OtpDeliveryChannel.SMS), saRegPolicy.availableChannels)
        assertFalse(OtpDeliveryChannel.CALL in saRegPolicy.availableChannels)
        assertFalse(OtpDeliveryChannel.EMAIL in saRegPolicy.availableChannels)

        // Step 3 registration with Owner Email OTP enabled offers Email choice cleanly
        val saStep3Policy = repo.resolveCountryOtpPolicy("SA", hasVerifiedEmail = false, allowEmailInputInRegistration = true)
        assertTrue(OtpDeliveryChannel.EMAIL in saStep3Policy.availableChannels)

        // Disabled Call channel in SA must reject direct request cleanly
        val disabledCallRes = repo.requestMobileOtp(
            countryDialCode = "+966",
            mobileNumber = "501234567",
            purpose = "REGISTER",
            channel = OtpDeliveryChannel.CALL,
            countryIso = "SA"
        )
        assertEquals(OtpDeliveryStatus.CHANNEL_DISABLED, disabledCallRes.status)

        // Verified-email user CAN receive Email OTP in SA
        val saVerifiedPolicy = repo.resolveCountryOtpPolicy("SA", hasVerifiedEmail = true)
        assertTrue(OtpDeliveryChannel.EMAIL in saVerifiedPolicy.availableChannels)
    }

    @Test
    fun mobile_registration_new_device_challenge_suspicious_pin_and_real_cost_report() = runTest {
        val owner = UserEntity(
            id = "usr_owner_sec",
            displayName = "YOU DVD Owner",
            email = "owner@tubox.app",
            isAppOwner = true,
            isAdmin = true
        )
        db.tuboxDao().upsertUser(owner)
        repo.updateAuthGovernanceConfig(
            actingUserId = owner.id,
            updatedConfig = AuthGovernanceConfigEntity(
                id = 1,
                smsEnabled = true,
                whatsappEnabled = true,
                whatsappSupportedCountriesCsv = "BD",
                smsUnitCostUsd = 0.04,
                whatsappUnitCostUsd = 0.015,
                requireOtpOnNewDeviceSignIn = true,
                suspiciousAttemptThreshold = 2,
                dailyOtpLimitPerNumber = 10
            )
        ).getOrThrow()

        val suffix = (System.nanoTime() % 1_000_000L).toString().padStart(6, '0')
        val phone = "01811$suffix"

        // 1. Register via WhatsApp OTP -> creates permanent usr_ ID, no email, no channel, trusts registering device
        val otpRes = repo.requestMobileOtp(
            countryDialCode = "+880",
            mobileNumber = phone,
            purpose = "REGISTER",
            channel = OtpDeliveryChannel.WHATSAPP,
            countryIso = "BD"
        )
        assertEquals(OtpDeliveryStatus.SENT, otpRes.status)
        assertEquals(OtpDeliveryChannel.WHATSAPP, lastOtpChannel)
        val regUser = repo.registerGeneralUserWithMobileOtp(
            fullName = "সাইফুর রহমান",
            countryDialCode = "+880",
            mobileNumber = phone,
            pinCode = "24680",
            confirmPinCode = "24680",
            otpCode = lastOtpCode,
            countryIso = "BD"
        ).getOrThrow()
        assertTrue(regUser.id.startsWith("usr_"))
        assertEquals("", regUser.email)
        assertNull(repo.observeChannelByOwner(regUser.id).first())

        // 2. Trusted device logs in cleanly with PIN
        val trustedLogin = repo.loginWithMobilePassword(regUser.phoneNumber, "24680")
        assertTrue(trustedLogin.isSuccess)

        // 3. Simulate suspicious wrong PIN attempts reaching threshold (2) -> revokes trust & triggers DEVICE_VERIFICATION_REQUIRED
        repeat(2) {
            val badLogin = repo.loginWithMobilePassword(regUser.phoneNumber, "99999")
            assertEquals(MobileAuthErrorCode.INCORRECT_PIN, (badLogin.exceptionOrNull() as? MobileAuthException)?.code)
        }
        val challengedLogin = repo.loginWithMobilePassword(regUser.phoneNumber, "24680")
        assertEquals(
            MobileAuthErrorCode.DEVICE_VERIFICATION_REQUIRED,
            (challengedLogin.exceptionOrNull() as? MobileAuthException)?.code
        )

        // 4. Complete 5-digit Device Challenge OTP -> signs in & restores trust
        val challengeOtpReq = repo.requestMobileOtp(
            countryDialCode = "+880",
            mobileNumber = phone,
            purpose = "DEVICE_CHALLENGE",
            channel = OtpDeliveryChannel.SMS,
            countryIso = "BD"
        )
        assertEquals(OtpDeliveryStatus.SENT, challengeOtpReq.status)
        val verifiedLogin = repo.verifyMobileSignInDeviceOtp(regUser.phoneNumber, lastOtpCode).getOrThrow()
        assertEquals(regUser.id, verifiedLogin.id)

        // 5. Real telemetry report checks exact real dispatches & USD costs
        val report = repo.buildRealAuthUsageReport(
            users = repo.allUsers.first(),
            logs = repo.authOtpDeliveryLogs.first()
        )
        assertEquals(1, report.whatsappSent)
        assertEquals(1, report.smsSent)
        assertEquals(2, report.totalOtpSent)
        assertEquals(0.055, report.totalCostUsd, 0.0001)
        assertEquals(1, report.mobileRegisteredUsers)

        // 6. Verified Google credential sign-in creates verified account & reuses same permanent usr_ ID on return
        val googleProfile = GoogleAuthProfile(
            uid = "fb_uid_jahid_2026",
            googleAccountId = "sub_jahid_2026",
            displayName = "Jahid Hasan",
            email = "jahid.hasan2026@gmail.com",
            photoUrl = "",
            emailVerified = true
        )
        val g1 = repo.signInWithFirebaseGoogle(googleProfile).getOrThrow()
        assertTrue(g1.emailVerified)
        assertTrue(g1.passwordHash.isBlank())
        val g2 = repo.signInWithFirebaseGoogle(googleProfile).getOrThrow()
        assertEquals(g1.id, g2.id)
    }

    @Test
    fun all_15_languages_including_rtl_render_5_step_registration_and_channels_cleanly() {
        val sampleState = MobileOtpUiState(
            selectedCountryIso = "BD",
            primaryChannel = OtpDeliveryChannel.SMS,
            availableChannels = listOf(OtpDeliveryChannel.SMS, OtpDeliveryChannel.WHATSAPP, OtpDeliveryChannel.CALL),
            selectedChannel = OtpDeliveryChannel.SMS
        )
        // Verify every AppLanguage localization provides non-empty extended 5-step strings
        AppLanguage.entries.forEach { lang ->
            val reg = RegistrationLocalization.forLanguage(lang)
            assertTrue("Missing heroHeadline for ${lang.name}", reg.heroHeadline.isNotBlank())
            assertTrue("Missing step1NavLabel for ${lang.name}", reg.step1NavLabel.isNotBlank())
            assertTrue("Missing step3MethodQuestion for ${lang.name}", reg.step3MethodQuestion.isNotBlank())
            assertTrue("Missing congratsHeadline for ${lang.name}", reg.congratsHeadline.isNotBlank())
            assertTrue("Missing ownerTabReports for ${lang.name}", reg.ownerTabReports.isNotBlank())
        }

        // Render 5-step Registration UI in RTL Urdu on compact phone width
        val urduStrings = TuboxStrings.forLanguage(AppLanguage.URDU)
        var clickedChannel: OtpDeliveryChannel? = null
        composeRule.setContent {
            TuboxTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(modifier = Modifier.width(380.dp).height(800.dp)) {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                            YouDvdRegistrationMockupCard(
                                language = AppLanguage.URDU,
                                strings = urduStrings,
                                otpUiState = sampleState,
                                governance = AuthGovernanceConfigEntity(
                                    id = 1,
                                    smsEnabled = true,
                                    whatsappEnabled = true,
                                    voiceCallEnabled = true,
                                    internationalCountryCodeEnabled = true
                                ),
                                isSigningInWithGoogle = false,
                                googleSignInAvailable = true,
                                savedGoogleAccounts = emptyList(),
                                onOpenHome = {},
                                onRequestOtp = { _, _, _, _, _, onDispatched -> onDispatched() },
                                onSubmitMobileOtpRegistration = { _, _, _, _, _, _, _, _ -> },
                                onGoogleCredentialRegister = {},
                                onSelectOtpChannel = { clickedChannel = it }
                            )
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("reg_step_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_step1_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_step1_mobile_btn").performClick()
        composeRule.waitForIdle()

        // Step 2: Fill clean fields -> Next Step -> Step 3
        composeRule.onNodeWithTag("reg_step2_card").assertIsDisplayed()
        composeRule.onAllNodesWithTag("reg_otp_section").assertCountEquals(0)
        composeRule.onNodeWithTag("reg_name_input").performScrollTo().performTextInput("Tariq Khan")
        composeRule.onNodeWithTag("reg_phone_input").performScrollTo().performTextInput("01712345678")
        composeRule.onNodeWithTag("reg_pin_input").performScrollTo().performTextInput("12345")
        composeRule.onNodeWithTag("reg_confirm_pin_input").performScrollTo().performTextInput("12345")
        composeRule.onNodeWithTag("reg_step2_next_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Step 3: Select WhatsApp channel & confirm Email is hidden since not enabled
        composeRule.onNodeWithTag("reg_otp_channel_selector").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("reg_channel_card_WHATSAPP").performClick()
        assertEquals(OtpDeliveryChannel.WHATSAPP, clickedChannel)
        composeRule.onAllNodesWithTag("reg_channel_card_EMAIL").assertCountEquals(0)
    }
}
