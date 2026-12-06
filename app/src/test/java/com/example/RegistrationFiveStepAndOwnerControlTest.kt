package com.example

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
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
import com.example.auth.GatewayProbeResult
import com.example.auth.HttpSmsDispatchGateway
import com.example.auth.MobileAuthErrorCode
import com.example.auth.MobileAuthException
import com.example.auth.OtpDeliveryChannel
import com.example.auth.OtpDeliveryStatus
import com.example.auth.SmsDispatchGateway
import com.example.auth.SmsDispatchResult
import com.example.cloud.GoogleAuthProfile
import com.example.data.local.AuthGovernanceConfigEntity
import com.example.data.local.CountryAuthRuleEntity
import com.example.data.local.PlatformConfigEntity
import com.example.data.local.TuboxDatabase
import com.example.data.local.UserEntity
import com.example.data.local.UserPreferencesDataStore
import com.example.data.repository.TuboxRepository
import com.example.localization.RegistrationLocalization
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.ui.screens.OwnerRegistrationAuthScreen
import com.example.ui.screens.YouDvdRegistrationMockupCard
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.MobileOtpUiState
import com.example.ui.viewmodel.TuboxViewModel
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class RegistrationFiveStepAndOwnerControlTest {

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
    fun migration_42_43_defaults_optional_controls_off_and_locks_mandatory_security_on() = runTest {
        val dbName = "migration_42_43_verify.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(42) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS auth_governance_config (
                                id INTEGER NOT NULL PRIMARY KEY,
                                smsEnabled INTEGER NOT NULL,
                                whatsappEnabled INTEGER NOT NULL,
                                voiceCallEnabled INTEGER NOT NULL,
                                emailOtpEnabled INTEGER NOT NULL,
                                whatsappSupportedCountriesCsv TEXT NOT NULL,
                                callSupportedCountriesCsv TEXT NOT NULL,
                                emailSupportedCountriesCsv TEXT NOT NULL,
                                smsProviderName TEXT NOT NULL,
                                whatsappProviderName TEXT NOT NULL,
                                callProviderName TEXT NOT NULL,
                                emailProviderName TEXT NOT NULL,
                                smsGatewayEndpoint TEXT NOT NULL,
                                whatsappBusinessEndpoint TEXT NOT NULL,
                                callGatewayEndpoint TEXT NOT NULL,
                                emailGatewayEndpoint TEXT NOT NULL,
                                otpLength INTEGER NOT NULL,
                                otpExpiryMinutes INTEGER NOT NULL,
                                resendCooldownSeconds INTEGER NOT NULL,
                                callCooldownSeconds INTEGER NOT NULL,
                                emailOtpExpiryMinutes INTEGER NOT NULL,
                                dailyOtpLimitPerNumber INTEGER NOT NULL,
                                requireOtpOnNewDeviceSignIn INTEGER NOT NULL,
                                suspiciousAttemptThreshold INTEGER NOT NULL,
                                smsUnitCostUsd REAL NOT NULL,
                                whatsappUnitCostUsd REAL NOT NULL,
                                callUnitCostUsd REAL NOT NULL,
                                emailUnitCostUsd REAL NOT NULL,
                                whatsappTemplateBody TEXT NOT NULL,
                                voiceCodeScriptTemplate TEXT NOT NULL,
                                emailSubjectTemplate TEXT NOT NULL,
                                emailBodyTemplate TEXT NOT NULL,
                                updatedAtMs INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO auth_governance_config VALUES (
                                1, 0, 0, 0, 0,
                                'BD', 'BD', 'ALL',
                                'Twilio', 'Meta', 'TwilioVoice', 'SMTP',
                                '', '', '', '',
                                5, 5, 60, 60, 10, 5, 1, 3,
                                0.04, 0.02, 0.06, 0.005,
                                'Code {CODE}', 'Code {CODE}', 'YOU DVD', 'Code {CODE}', 0
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqlite = helper.writableDatabase
        TuboxDatabase.MIGRATION_42_43.migrate(sqlite)

        sqlite.query("SELECT * FROM auth_governance_config WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("smsEnabled")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("whatsappEnabled")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("voiceCallEnabled")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("emailOtpEnabled")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("smsGatewayVerified")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("internationalCountryCodeEnabled")))
            assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("registrationReportsLogsEnabled")))
            assertEquals(1, cursor.getInt(cursor.getColumnIndexOrThrow("mobileRegistrationEnabled")))
            assertEquals(1, cursor.getInt(cursor.getColumnIndexOrThrow("googleRegistrationEnabled")))
            assertEquals(1, cursor.getInt(cursor.getColumnIndexOrThrow("fiveDigitOtpRequired")))
            assertEquals(1, cursor.getInt(cursor.getColumnIndexOrThrow("pinSecurityRequired")))
            assertEquals(1, cursor.getInt(cursor.getColumnIndexOrThrow("duplicatePreventionRequired")))
        }
        helper.close()
        context.deleteDatabase(dbName)

        val owner = repo.signInAsAppOwner(PlatformConfigEntity().ownerEmail, PlatformConfigEntity().ownerPin, null).getOrThrow()
        // Owner attempting to turn OFF mandatory security locks MUST be sanitized back to true
        val sanitized = repo.updateAuthGovernanceConfig(
            actingUserId = owner.id,
            updatedConfig = AuthGovernanceConfigEntity(
                id = 1,
                fiveDigitOtpRequired = false,
                pinSecurityRequired = false,
                duplicatePreventionRequired = false,
                otpLength = 3
            )
        ).getOrThrow()
        assertTrue(sanitized.fiveDigitOtpRequired)
        assertTrue(sanitized.pinSecurityRequired)
        assertTrue(sanitized.duplicatePreventionRequired)
        assertEquals(5, sanitized.otpLength)
    }

    @Test
    fun live_http_gateway_probe_verifies_real_endpoint_and_blocks_503_or_unreachable() = runTest {
        val owner = repo.signInAsAppOwner(PlatformConfigEntity().ownerEmail, PlatformConfigEntity().ownerPin, null).getOrThrow()
        repo.smsDispatchGateway = HttpSmsDispatchGateway()

        val statusCode = AtomicInteger(503)
        val responseJson = AtomicReference("""{"ok":false,"configured":false,"error":"Provider key missing"}""")
        val lastBodySeen = AtomicReference("")

        val server = ServerSocket(0)
        val port = server.localPort
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                runCatching {
                    socket.use { client ->
                        val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                        var contentLength = 0
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.lowercase().startsWith("content-length:")) {
                                contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                            }
                        }
                        if (contentLength > 0) {
                            val buf = CharArray(contentLength)
                            reader.read(buf, 0, contentLength)
                            lastBodySeen.set(String(buf))
                        }
                        val code = statusCode.get()
                        val bodyBytes = responseJson.get().toByteArray(Charsets.UTF_8)
                        val reason = if (code == 200) "OK" else "Service Unavailable"
                        val httpResponse =
                            "HTTP/1.1 $code $reason\r\n" +
                                "Content-Type: application/json\r\n" +
                                "Content-Length: ${bodyBytes.size}\r\n" +
                                "Connection: close\r\n\r\n"
                        client.getOutputStream().write(httpResponse.toByteArray(Charsets.UTF_8))
                        client.getOutputStream().write(bodyBytes)
                        client.getOutputStream().flush()
                    }
                }
            }
        }

        try {
            val endpoint = "http://127.0.0.1:$port/otp"

            // 1. Blank endpoint -> unconfigured failure, SMS stays OFF
            val blankToggle = repo.ownerVerifyAndToggleOtpChannel(
                actingUserId = owner.id,
                channel = OtpDeliveryChannel.SMS,
                targetEnabled = true,
                endpointOverride = "",
                providerName = "Twilio"
            )
            assertTrue(blankToggle.isFailure)
            assertFalse(db.tuboxDao().getAuthGovernanceConfigSync()!!.smsEnabled)

            // 2. HTTP 503 endpoint -> probe fails, SMS stays OFF and unverified
            val failedToggle = repo.ownerVerifyAndToggleOtpChannel(
                actingUserId = owner.id,
                channel = OtpDeliveryChannel.SMS,
                targetEnabled = true,
                endpointOverride = endpoint,
                providerName = "Twilio"
            )
            assertTrue(failedToggle.isFailure)
            val afterFail = db.tuboxDao().getAuthGovernanceConfigSync()!!
            assertFalse(afterFail.smsEnabled)
            assertFalse(afterFail.smsGatewayVerified)
            assertTrue(lastBodySeen.get().contains("health_check"))

            // 3. HTTP 200 {"ok":true,"configured":true} -> probe verifies and enables SMS
            statusCode.set(200)
            responseJson.set("""{"ok":true,"configured":true}""")
            val probeResult = repo.probeOtpChannelGateway(owner.id, OtpDeliveryChannel.SMS, endpoint).getOrThrow()
            assertTrue(probeResult is GatewayProbeResult.Verified)

            val enabledCfg = repo.ownerVerifyAndToggleOtpChannel(
                actingUserId = owner.id,
                channel = OtpDeliveryChannel.SMS,
                targetEnabled = true,
                endpointOverride = endpoint,
                providerName = "Twilio"
            ).getOrThrow()
            assertTrue(enabledCfg.smsEnabled)
            assertTrue(enabledCfg.smsGatewayVerified)
            assertTrue(enabledCfg.smsGatewayVerifiedAtMs > 0L)
        } finally {
            runCatching { server.close() }
            executor.shutdownNow()
        }
    }

    @Test
    fun five_step_registration_with_email_otp_and_locked_bd_dial_code_creates_only_user() = runTest {
        val owner = repo.signInAsAppOwner(PlatformConfigEntity().ownerEmail, PlatformConfigEntity().ownerPin, null).getOrThrow()
        var dispatchedCode = ""
        var dispatchedTarget = ""
        repo.smsDispatchGateway = object : SmsDispatchGateway {
            override fun isLiveGatewayConfigured(): Boolean = true
            override fun isChannelGatewayConfigured(channel: OtpDeliveryChannel, endpointOverride: String): Boolean =
                channel == OtpDeliveryChannel.EMAIL
            override suspend fun probeChannelGatewayConnectivity(channel: OtpDeliveryChannel, endpointOverride: String): GatewayProbeResult =
                if (channel == OtpDeliveryChannel.EMAIL) GatewayProbeResult.Verified("https://mail.youdvd.test/otp", "OK")
                else GatewayProbeResult.Unconfigured
            override suspend fun sendVerificationSms(phoneNumber: String, code: String, appHashSignature: String, language: AppLanguage, purpose: String): SmsDispatchResult =
                SmsDispatchResult.GatewayNotConfigured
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
                dispatchedCode = code
                dispatchedTarget = target
                return SmsDispatchResult.Dispatched("SMTP_RELAY", "mail_ref_555")
            }
        }

        // Seed an existing user email to check duplicate email prevention
        db.tuboxDao().upsertUser(
            UserEntity(
                id = "usr_existing_mail",
                displayName = "Existing User",
                email = "taken.user@gmail.com",
                phoneNumber = "+8801711111111"
            )
        )

        val gov = repo.updateAuthGovernanceConfig(
            actingUserId = owner.id,
            updatedConfig = AuthGovernanceConfigEntity(
                id = 1,
                emailOtpEnabled = true,
                emailGatewayEndpoint = "https://mail.youdvd.test/otp",
                emailGatewayVerified = true,
                emailSupportedCountriesCsv = "ALL",
                internationalCountryCodeEnabled = false // BD +880 locked
            )
        ).getOrThrow()
        repo.upsertCountryAuthRule(
            actingUserId = owner.id,
            rule = CountryAuthRuleEntity(
                countryIso = "BD",
                smsEnabled = false,
                whatsappEnabled = false,
                callEnabled = false,
                emailEnabled = true,
                primaryChannel = "EMAIL"
            )
        ).getOrThrow()

        var otpUiState by mutableStateOf(
            MobileOtpUiState(
                availableChannels = listOf(OtpDeliveryChannel.EMAIL),
                selectedChannel = OtpDeliveryChannel.EMAIL,
                selectedCountryIso = "BD"
            )
        )
        var completedUser by mutableStateOf<UserEntity?>(null)
        var openedHome = false

        composeRule.setContent {
            TuboxTheme {
                Box(modifier = Modifier.width(420.dp).height(760.dp)) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        YouDvdRegistrationMockupCard(
                            language = AppLanguage.ENGLISH,
                            strings = TuboxStrings.forLanguage(AppLanguage.ENGLISH),
                            otpUiState = otpUiState,
                            governance = gov,
                            isSigningInWithGoogle = false,
                            googleSignInAvailable = true,
                            savedGoogleAccounts = emptyList(),
                            completedRegisteredUser = completedUser,
                            onOpenHome = { openedHome = true },
                            onValidateStep2 = { fullName, dialCode, mobile, pin, confirmPin, onValidated, onFailure ->
                                runBlocking(Dispatchers.IO) {
                                    repo.validateMobileRegistrationStep2(fullName, dialCode, mobile, pin, confirmPin)
                                }.onSuccess { onValidated(it) }.onFailure { onFailure(it.message ?: "Validation failed") }
                            },
                            onRequestOtp = { dialCode, mobile, channel, iso, email, onDispatched ->
                                val req = runBlocking(Dispatchers.IO) {
                                    repo.requestMobileOtp(
                                        countryDialCode = dialCode,
                                        mobileNumber = mobile,
                                        purpose = "REGISTER",
                                        language = AppLanguage.ENGLISH,
                                        channel = channel,
                                        countryIso = iso,
                                        verifiedEmail = email
                                    )
                                }
                                if (req.status == OtpDeliveryStatus.SENT) {
                                    otpUiState = otpUiState.copy(
                                        selectedChannel = channel,
                                        otpSent = true,
                                        statusMessage = "Sent",
                                        isError = false,
                                        expiresAtMs = req.expiresAtMs
                                    )
                                    onDispatched()
                                } else {
                                    otpUiState = otpUiState.copy(
                                        otpSent = false,
                                        isError = true,
                                        statusMessage = req.detailMessage.ifBlank { req.status.name }
                                    )
                                }
                            },
                            onSubmitMobileOtpRegistration = { fullName, dialCode, mobile, pin, confirmPin, otpCode, emailForEmailOtp, onSuccess ->
                                val res = runBlocking(Dispatchers.IO) {
                                    repo.registerGeneralUserWithMobileOtp(
                                        fullName = fullName,
                                        countryDialCode = dialCode,
                                        mobileNumber = mobile,
                                        pinCode = pin,
                                        confirmPinCode = confirmPin,
                                        otpCode = otpCode,
                                        countryIso = "BD",
                                        emailForEmailOtp = emailForEmailOtp
                                    )
                                }
                                res.onSuccess { created ->
                                    completedUser = created
                                    onSuccess(created)
                                }.onFailure { err ->
                                    otpUiState = otpUiState.copy(
                                        isError = true,
                                        statusMessage = err.message ?: "Invalid code"
                                    )
                                }
                            },
                            onGoogleCredentialRegister = {},
                            onSelectOtpChannel = { ch -> otpUiState = otpUiState.copy(selectedChannel = ch) },
                            onStep5StartNow = { openedHome = true }
                        )
                    }
                }
            }
        }

        // Step 1: Select Mobile Registration
        composeRule.onNodeWithTag("reg_step1_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_step1_mobile_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Step 2: International dial code MUST be locked (+880) with no OTP or Email input yet
        composeRule.onNodeWithTag("reg_step2_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_locked_country_badge").assertIsDisplayed()
        composeRule.onAllNodesWithTag("reg_country_picker_btn").assertCountEquals(0)
        composeRule.onAllNodesWithTag("reg_otp_input").assertCountEquals(0)
        composeRule.onAllNodesWithTag("reg_step3_email_input").assertCountEquals(0)

        composeRule.onNodeWithTag("reg_name_input").performScrollTo().performTextInput("Tahmid Hasan")
        composeRule.onNodeWithTag("reg_phone_input").performScrollTo().performTextInput("01712998877")
        composeRule.onNodeWithTag("reg_pin_input").performScrollTo().performTextInput("48217")
        composeRule.onNodeWithTag("reg_confirm_pin_input").performScrollTo().performTextInput("48217")
        composeRule.onNodeWithTag("reg_step2_next_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Step 3: Only Email channel is visible; test invalid + duplicate email validation before valid Gmail
        composeRule.onNodeWithTag("reg_step3_card").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_channel_card_EMAIL").assertIsDisplayed()
        composeRule.onAllNodesWithTag("reg_channel_card_SMS").assertCountEquals(0)

        val invalidRes = repo.requestMobileOtp(
            countryDialCode = "+880",
            mobileNumber = "01712998877",
            purpose = "REGISTER",
            channel = OtpDeliveryChannel.EMAIL,
            countryIso = "BD",
            verifiedEmail = "not-an-email"
        )
        assertEquals(OtpDeliveryStatus.INVALID_EMAIL, invalidRes.status)

        val dupRes = repo.requestMobileOtp(
            countryDialCode = "+880",
            mobileNumber = "01712998877",
            purpose = "REGISTER",
            channel = OtpDeliveryChannel.EMAIL,
            countryIso = "BD",
            verifiedEmail = "taken.user@gmail.com"
        )
        assertEquals(OtpDeliveryStatus.DUPLICATE_EMAIL, dupRes.status)

        composeRule.onNodeWithTag("reg_step3_email_input").performScrollTo().performTextInput("tahmid.youdvd@gmail.com")
        composeRule.onNodeWithTag("reg_send_otp_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(5, dispatchedCode.length)
        assertEquals("tahmid.youdvd@gmail.com", dispatchedTarget)

        // Step 4: Verify wrong OTP fails, then valid 5-digit OTP advances to Step 5
        composeRule.onNodeWithTag("reg_otp_section").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_otp_box_0").assertIsDisplayed()
        composeRule.onNodeWithTag("reg_otp_box_4").assertIsDisplayed()

        val wrongRes = repo.registerGeneralUserWithMobileOtp(
            fullName = "Tahmid Hasan",
            countryDialCode = "+880",
            mobileNumber = "01712998877",
            pinCode = "48217",
            confirmPinCode = "48217",
            otpCode = if (dispatchedCode == "00000") "99999" else "00000",
            countryIso = "BD",
            emailForEmailOtp = "tahmid.youdvd@gmail.com"
        )
        assertTrue(wrongRes.isFailure)

        composeRule.onNodeWithTag("reg_otp_input").performTextInput(dispatchedCode)
        composeRule.onNodeWithTag("reg_complete_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Step 5: Celebration card + verified user created with NO auto-channel
        composeRule.onNodeWithTag("reg_step5_done_card").assertIsDisplayed()
        val created = completedUser
        assertNotNull(created)
        assertTrue(created!!.emailVerified)
        assertEquals("tahmid.youdvd@gmail.com", created.email)
        assertEquals("+8801712998877", created.phoneNumber)
        assertNull("Account registration must NEVER create a channel", db.tuboxDao().getChannelByOwner(created.id))

        composeRule.onNodeWithTag("reg_step5_start_btn").performScrollTo().performClick()
        assertTrue(openedHome)
    }

    @Test
    fun owner_switches_disable_auth_flows_and_render_14_controls_bilingually() {
        runBlocking(Dispatchers.IO) {
            val owner = repo.signInAsAppOwner(PlatformConfigEntity().ownerEmail, PlatformConfigEntity().ownerPin, null).getOrThrow()

            // Seed existing mobile & Google users
            val mobileUser = UserEntity(
                id = "usr_mob_lock",
                displayName = "Mobile Locked",
                phoneNumber = "+8801711223344",
                passwordHash = com.example.auth.PinSecurityHasher.hashSecret("1357")
            )
            val googleUser = UserEntity(
                id = "usr_g_lock",
                displayName = "Google Locked",
                email = "google.lock@gmail.com",
                googleAccountId = "gid_lock_1",
                emailVerified = true
            )
            db.tuboxDao().upsertUser(mobileUser)
            db.tuboxDao().upsertUser(googleUser)

            // Owner turns OFF mobile registration, google registration, mobile login, google login, and PIN recovery
            repo.updateAuthGovernanceConfig(
                actingUserId = owner.id,
                updatedConfig = AuthGovernanceConfigEntity(
                    id = 1,
                    mobileRegistrationEnabled = false,
                    googleRegistrationEnabled = false,
                    mobilePinLoginEnabled = false,
                    googleLoginEnabled = false,
                    pinRecoveryEnabled = false,
                    registrationReportsLogsEnabled = false
                )
            ).getOrThrow()

            val mobRegErr = repo.validateMobileRegistrationStep2("Test User", "+880", "01715556677", "2468", "2468")
            assertTrue(mobRegErr.isFailure)
            assertEquals(MobileAuthErrorCode.REGISTRATION_DISABLED, (mobRegErr.exceptionOrNull() as MobileAuthException).code)

            val googleRegErr = repo.signInWithFirebaseGoogle(
                GoogleAuthProfile(uid = "new_gid", displayName = "New Google", email = "new.google@gmail.com", photoUrl = "", emailVerified = true)
            )
            assertTrue(googleRegErr.isFailure)
            assertEquals(MobileAuthErrorCode.REGISTRATION_DISABLED, (googleRegErr.exceptionOrNull() as MobileAuthException).code)

            val mobLoginErr = repo.loginWithMobilePassword("+8801711223344", "1357")
            assertTrue(mobLoginErr.isFailure)
            assertEquals(MobileAuthErrorCode.LOGIN_DISABLED, (mobLoginErr.exceptionOrNull() as MobileAuthException).code)

            val googleLoginErr = repo.signInWithFirebaseGoogle(
                GoogleAuthProfile(uid = "usr_g_lock", googleAccountId = "gid_lock_1", displayName = "Google Locked", email = "google.lock@gmail.com", photoUrl = "", emailVerified = true)
            )
            assertTrue(googleLoginErr.isFailure)
            assertEquals(MobileAuthErrorCode.LOGIN_DISABLED, (googleLoginErr.exceptionOrNull() as MobileAuthException).code)

            val recoveryErr = repo.recoverMobilePinWithOtp("+880", "01711223344", "12345", "9876", "9876")
            assertTrue(recoveryErr.isFailure)
            assertEquals(MobileAuthErrorCode.RECOVERY_DISABLED, (recoveryErr.exceptionOrNull() as MobileAuthException).code)
        }

        // Verify OwnerRegistrationAuthScreen renders all 14 switches + bilingual toggle + gated report tab
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = TuboxViewModel(app)
        runBlocking(Dispatchers.IO) {
            val vmOwner = vm.repository.signInAsAppOwner(PlatformConfigEntity().ownerEmail, PlatformConfigEntity().ownerPin, null).getOrThrow()
            vm.repository.updateAuthGovernanceConfig(
                actingUserId = vmOwner.id,
                updatedConfig = AuthGovernanceConfigEntity(id = 1, registrationReportsLogsEnabled = false)
            ).getOrThrow()
        }
        var currentLang by mutableStateOf(AppLanguage.BENGALI)
        composeRule.setContent {
            TuboxTheme {
                Box(modifier = Modifier.width(840.dp).height(760.dp)) {
                    OwnerRegistrationAuthScreen(
                        vm = vm,
                        reg = RegistrationLocalization.forLanguage(currentLang),
                        language = currentLang
                    )
                }
            }
        }
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        composeRule.onNodeWithTag("owner_registration_auth_screen").assertIsDisplayed()
        composeRule.onNodeWithText("অ্যাকাউন্ট নিবন্ধন ও সাইন-ইন নিয়ন্ত্রণ").assertIsDisplayed()

        // Verify presence of all 14 control switch tags (scroll LazyColumn cleanly)
        listOf(
            "owner_toggle_mobile_reg",
            "owner_toggle_google_reg",
            "owner_toggle_intl_country_code",
            "owner_toggle_mobile_login",
            "owner_toggle_google_login",
            "owner_toggle_pin_recovery",
            "owner_toggle_sms",
            "owner_toggle_whatsapp",
            "owner_toggle_email",
            "owner_toggle_call",
            "owner_toggle_five_digit_otp",
            "owner_toggle_pin_security",
            "owner_toggle_duplicate_prevention",
            "owner_toggle_reports_logs"
        ).forEach { tag ->
            composeRule.onNodeWithTag("owner_all_controls_list")
                .performScrollToNode(hasTestTag(tag))
            composeRule.onNodeWithTag(tag).assertExists()
        }

        // Open Reports & Logs tab while control #14 is OFF -> gated notice displayed
        composeRule.onNodeWithTag("owner_auth_subtabs_list")
            .performScrollToNode(hasTestTag("owner_auth_subtab_6"))
        composeRule.onNodeWithTag("owner_auth_subtab_6").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("প্রতিবেদন ও লগ বর্তমানে বন্ধ আছে", substring = true).assertIsDisplayed()

        // Switch Owner Panel language to English -> strictly English headings
        currentLang = AppLanguage.ENGLISH
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Account Registration & Sign-In Control").assertIsDisplayed()
        composeRule.onNodeWithText("Registration Reports & Logs are currently OFF", substring = true).assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("অ্যাকাউন্ট নিবন্ধন ও সাইন-ইন নিয়ন্ত্রণ").fetchSemanticsNodes().isEmpty())
    }
}
