package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.auth.OtpDeliveryChannel
import com.example.auth.PinSecurityHasher
import com.example.auth.PinValidationError
import com.example.data.local.AuthGovernanceConfigEntity
import com.example.data.local.UserEntity
import com.example.localization.RegistrationUiStrings
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.GoogleLogoBadge
import com.example.ui.viewmodel.MobileOtpUiState
import com.example.util.AccountIdentityValidator
import com.example.util.CountryDialCodeCatalog
import com.example.util.CountryDialCodeEntry
import kotlinx.coroutines.delay

@Composable
fun YouDvdRegistrationMockupCard(
    language: AppLanguage,
    strings: TuboxUiStrings,
    otpUiState: MobileOtpUiState,
    governance: AuthGovernanceConfigEntity = AuthGovernanceConfigEntity(id = 1),
    isSigningInWithGoogle: Boolean,
    googleSignInAvailable: Boolean,
    savedGoogleAccounts: List<UserEntity>,
    googleFeedbackMessage: String? = null,
    completedRegisteredUser: UserEntity? = null,
    onOpenHome: () -> Unit,
    onOpenLoginTab: () -> Unit = {},
    onValidateStep2: (
        fullName: String,
        countryDialCode: String,
        mobileNumber: String,
        pinCode: String,
        confirmPinCode: String,
        onValidated: (normalizedPhone: String) -> Unit,
        onFailure: (String) -> Unit
    ) -> Unit = { fullName, dialCode, mobile, pin, confirmPin, onValidated, onFailure ->
        val reg = strings.registration
        val localErr = validateStep2Local(fullName, dialCode, mobile, pin, confirmPin, reg)
        if (localErr != null) {
            onFailure(localErr)
        } else {
            val normalized = CountryDialCodeCatalog.combinePhoneWithDialCode(dialCode, mobile)
            if (normalized.count { it.isDigit() } < 7) onFailure(reg.invalidPhoneError) else onValidated(normalized)
        }
    },
    onRequestOtp: (
        countryDialCode: String,
        mobileNumber: String,
        channel: OtpDeliveryChannel,
        countryIso: String,
        verifiedEmail: String,
        onDispatched: () -> Unit
    ) -> Unit,
    onSubmitMobileOtpRegistration: (
        fullName: String,
        countryDialCode: String,
        mobileNumber: String,
        pinCode: String,
        confirmPinCode: String,
        otpCode: String,
        emailForEmailOtp: String,
        onSuccess: (UserEntity) -> Unit
    ) -> Unit,
    onGoogleCredentialRegister: () -> Unit,
    onOpenAddOrCreateGoogleAccount: () -> Unit = {},
    onSelectOtpChannel: (OtpDeliveryChannel) -> Unit = {},
    onCountryChanged: (String) -> Unit = {},
    onStep5StartNow: () -> Unit = onOpenHome
) {
    val context = LocalContext.current
    val reg = strings.registration
    val detectedCountry = remember(context, governance.internationalCountryCodeEnabled) {
        if (governance.internationalCountryCodeEnabled) {
            CountryDialCodeCatalog.detectDefaultEntry(context)
        } else {
            CountryDialCodeCatalog.findByIso("BD") ?: CountryDialCodeCatalog.detectDefaultEntry(context)
        }
    }

    var currentStep by remember { mutableIntStateOf(if (completedRegisteredUser != null) 5 else 1) }
    var regFullName by remember { mutableStateOf("") }
    var countryDialCode by remember { mutableStateOf(detectedCountry.dialCode) }
    var selectedCountryIso by remember { mutableStateOf(detectedCountry.isoCode) }
    var showCountryPickerDialog by remember { mutableStateOf(false) }
    var regMobilePhone by remember { mutableStateOf("") }
    var regPin by remember { mutableStateOf("") }
    var regConfirmPin by remember { mutableStateOf("") }
    var showRegPin by remember { mutableStateOf(false) }
    var showRegConfirmPin by remember { mutableStateOf(false) }
    var step3Email by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var localValidationError by remember { mutableStateOf<String?>(null) }
    var completedUserState by remember(completedRegisteredUser) { mutableStateOf(completedRegisteredUser) }

    LaunchedEffect(completedRegisteredUser) {
        if (completedRegisteredUser != null) {
            completedUserState = completedRegisteredUser
            currentStep = 5
        }
    }

    LaunchedEffect(governance.internationalCountryCodeEnabled) {
        if (!governance.internationalCountryCodeEnabled) {
            countryDialCode = "+880"
            selectedCountryIso = "BD"
        }
    }

    LaunchedEffect(otpUiState.autoDetectedCode) {
        if (otpUiState.autoDetectedCode.length == 5) {
            otpCode = otpUiState.autoDetectedCode
            localValidationError = null
        }
    }

    val matchedCountry by remember(countryDialCode, selectedCountryIso, governance.internationalCountryCodeEnabled) {
        derivedStateOf {
            if (!governance.internationalCountryCodeEnabled) {
                CountryDialCodeCatalog.findByIso("BD")
            } else {
                val byIso = CountryDialCodeCatalog.findByIso(selectedCountryIso)
                if (byIso != null && byIso.dialCode == CountryDialCodeCatalog.normalizeDialCodeOrNull(countryDialCode)) {
                    byIso
                } else {
                    CountryDialCodeCatalog.findByDialCode(countryDialCode)
                }
            }
        }
    }

    LaunchedEffect(matchedCountry?.isoCode, selectedCountryIso, governance.internationalCountryCodeEnabled, governance.smsEnabled, governance.whatsappEnabled, governance.voiceCallEnabled, governance.emailOtpEnabled) {
        val resolvedIso = if (!governance.internationalCountryCodeEnabled) {
            "BD"
        } else {
            matchedCountry?.isoCode?.takeIf { it.isNotBlank() }
                ?: selectedCountryIso.takeIf { it.isNotBlank() }
                ?: "BD"
        }
        onCountryChanged(resolvedIso)
    }

    val cosmicBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF040A24),
            Color(0xFF0B1C5A),
            Color(0xFF281066),
            Color(0xFF0A1D5E)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("registration_form_card"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = Color.Transparent,
            shadowElevation = 10.dp,
            border = BorderStroke(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.45f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cosmicBrush)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF0EA5E9).copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(size.width * 0.2f, size.height * 0.12f),
                            radius = size.minDimension * 0.52f
                        ),
                        radius = size.minDimension * 0.52f,
                        center = Offset(size.width * 0.2f, size.height * 0.12f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFA855F7).copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(size.width * 0.84f, size.height * 0.28f),
                            radius = size.minDimension * 0.48f
                        ),
                        radius = size.minDimension * 0.48f,
                        center = Offset(size.width * 0.84f, size.height * 0.28f)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RegistrationTopBrandHeader(
                        tagline = reg.brandTagline,
                        homeContentDescription = strings.home,
                        onOpenHome = onOpenHome
                    )

                    RegistrationFiveStepProgressIndicator(
                        currentStep = currentStep,
                        reg = reg
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                    ) {
                        when (currentStep) {
                            1 -> RegistrationStep1MethodCard(
                                reg = reg,
                                governance = governance,
                                isSigningInWithGoogle = isSigningInWithGoogle,
                                googleSignInAvailable = googleSignInAvailable,
                                savedGoogleAccounts = savedGoogleAccounts,
                                googleFeedbackMessage = googleFeedbackMessage,
                                onChooseMobile = {
                                    localValidationError = null
                                    currentStep = 2
                                },
                                onChooseGoogle = onGoogleCredentialRegister,
                                onAddOrCreateGoogle = onOpenAddOrCreateGoogleAccount,
                                onOpenLoginTab = onOpenLoginTab
                            )

                            2 -> RegistrationStep2DetailsCard(
                                reg = reg,
                                governance = governance,
                                matchedCountry = matchedCountry,
                                countryDialCode = countryDialCode,
                                onCountryDialCodeChange = { updated ->
                                    if (governance.internationalCountryCodeEnabled) {
                                        val sanitized = CountryDialCodeCatalog.sanitizeDialCodeInput(updated)
                                        countryDialCode = sanitized
                                        selectedCountryIso = CountryDialCodeCatalog.findByDialCode(sanitized)?.isoCode.orEmpty()
                                        localValidationError = null
                                    }
                                },
                                onOpenCountryPicker = {
                                    if (governance.internationalCountryCodeEnabled) {
                                        showCountryPickerDialog = true
                                    }
                                },
                                fullName = regFullName,
                                onFullNameChange = {
                                    regFullName = it
                                    localValidationError = null
                                },
                                mobileNumber = regMobilePhone,
                                onMobileNumberChange = {
                                    regMobilePhone = it
                                    localValidationError = null
                                },
                                pin = regPin,
                                onPinChange = {
                                    regPin = it.filter { ch -> ch.isDigit() }.take(6)
                                    localValidationError = null
                                },
                                showPin = showRegPin,
                                onToggleShowPin = { showRegPin = !showRegPin },
                                confirmPin = regConfirmPin,
                                onConfirmPinChange = {
                                    regConfirmPin = it.filter { ch -> ch.isDigit() }.take(6)
                                    localValidationError = null
                                },
                                showConfirmPin = showRegConfirmPin,
                                onToggleShowConfirmPin = { showRegConfirmPin = !showRegConfirmPin },
                                errorMessage = localValidationError ?: if (otpUiState.isError) otpUiState.statusMessage else null,
                                onBack = {
                                    localValidationError = null
                                    currentStep = 1
                                },
                                onNextStep = {
                                    localValidationError = null
                                    onValidateStep2(
                                        regFullName,
                                        countryDialCode,
                                        regMobilePhone,
                                        regPin,
                                        regConfirmPin,
                                        { _ ->
                                            localValidationError = null
                                            currentStep = 3
                                        },
                                        { errMsg ->
                                            localValidationError = errMsg
                                        }
                                    )
                                }
                            )

                            3 -> RegistrationStep3ChannelSelectionCard(
                                reg = reg,
                                otpUiState = otpUiState,
                                emailInput = step3Email,
                                onEmailInputChange = {
                                    step3Email = it
                                    localValidationError = null
                                },
                                localErrorMessage = localValidationError,
                                onSelectChannel = { channel ->
                                    localValidationError = null
                                    onSelectOtpChannel(channel)
                                },
                                onBack = {
                                    localValidationError = null
                                    currentStep = 2
                                },
                                onSendOtp = {
                                    val chosen = otpUiState.selectedChannel
                                    if (otpUiState.availableChannels.isEmpty()) {
                                        localValidationError = reg.noOtpGatewayReadyNotice
                                    } else if (chosen == OtpDeliveryChannel.EMAIL && !AccountIdentityValidator.validateEmail(step3Email, allowInternalTestDomains = false).isValid) {
                                        localValidationError = reg.invalidEmailError
                                    } else {
                                        localValidationError = null
                                        otpCode = ""
                                        val cleanIso = selectedCountryIso.ifBlank { matchedCountry?.isoCode ?: "BD" }
                                        onRequestOtp(
                                            countryDialCode,
                                            regMobilePhone,
                                            chosen,
                                            cleanIso,
                                            if (chosen == OtpDeliveryChannel.EMAIL) step3Email.trim() else ""
                                        ) {
                                            currentStep = 4
                                        }
                                    }
                                }
                            )

                            4 -> RegistrationStep4OtpVerificationCard(
                                reg = reg,
                                otpUiState = otpUiState,
                                destinationDisplay = if (otpUiState.selectedChannel == OtpDeliveryChannel.EMAIL) {
                                    maskEmailForDisplay(step3Email)
                                } else {
                                    maskPhoneForDisplay(countryDialCode, regMobilePhone)
                                },
                                otpCode = otpCode,
                                onOtpCodeChange = { updated ->
                                    otpCode = updated.filter { it.isDigit() }.take(5)
                                    localValidationError = null
                                },
                                localErrorMessage = localValidationError,
                                onBack = {
                                    localValidationError = null
                                    currentStep = 3
                                },
                                onVerifyAndComplete = {
                                    val cleanOtp = otpCode.filter { it.isDigit() }
                                    if (cleanOtp.length != 5) {
                                        localValidationError = reg.otpMissingCodeError
                                    } else {
                                        localValidationError = null
                                        val emailArg = if (otpUiState.selectedChannel == OtpDeliveryChannel.EMAIL) {
                                            step3Email.trim()
                                        } else {
                                            ""
                                        }
                                        onSubmitMobileOtpRegistration(
                                            regFullName,
                                            countryDialCode,
                                            regMobilePhone,
                                            regPin,
                                            regConfirmPin,
                                            cleanOtp,
                                            emailArg
                                        ) { createdUser ->
                                            completedUserState = createdUser
                                            currentStep = 5
                                        }
                                    }
                                },
                                onResendOtp = {
                                    localValidationError = null
                                    val chosen = otpUiState.selectedChannel
                                    val cleanIso = selectedCountryIso.ifBlank { matchedCountry?.isoCode ?: "BD" }
                                    onRequestOtp(
                                        countryDialCode,
                                        regMobilePhone,
                                        chosen,
                                        cleanIso,
                                        if (chosen == OtpDeliveryChannel.EMAIL) step3Email.trim() else ""
                                    ) {}
                                }
                            )

                            else -> RegistrationStep5SuccessCard(
                                reg = reg,
                                createdUser = completedUserState,
                                fallbackName = regFullName,
                                onStartNow = onStep5StartNow
                            )
                        }
                    }

                    GlobalPlatformFooterRow(footerText = reg.globalPlatformFooter)
                }
            }
        }
    }

    if (showCountryPickerDialog && governance.internationalCountryCodeEnabled) {
        CountryDialCodePickerDialog(
            language = language,
            reg = reg,
            selectedDialCode = countryDialCode,
            onDismiss = { showCountryPickerDialog = false },
            onSelectCountry = { entry ->
                countryDialCode = entry.dialCode
                selectedCountryIso = entry.isoCode
                localValidationError = null
                showCountryPickerDialog = false
            }
        )
    }
}

private fun validateStep2Local(
    fullName: String,
    dialCode: String,
    mobileNumber: String,
    pin: String,
    confirmPin: String,
    reg: RegistrationUiStrings
): String? {
    if (fullName.trim().length < 2) return reg.invalidNameError
    val digits = mobileNumber.filter { it.isDigit() }
    if (dialCode.trim().isBlank() || digits.length < 6) return reg.invalidPhoneError
    val pinCheck = PinSecurityHasher.validateNewNumericPin(pin, confirmPin)
    if (pinCheck != PinValidationError.NONE) {
        return if (pinCheck == PinValidationError.MISMATCH) reg.pinMismatchError else reg.pinLengthRuleError
    }
    return null
}

private fun maskPhoneForDisplay(dialCode: String, mobile: String): String {
    val digits = mobile.filter { it.isDigit() }
    val tail = if (digits.length >= 4) digits.takeLast(4) else digits
    return "${dialCode.trim()} ••••$tail"
}

private fun maskEmailForDisplay(email: String): String {
    val clean = email.trim()
    val atIdx = clean.indexOf('@')
    if (atIdx <= 1) return clean
    val local = clean.substring(0, atIdx)
    val domain = clean.substring(atIdx)
    return "${local.take(2)}***$domain"
}

@Composable
private fun RegistrationTopBrandHeader(
    tagline: String,
    homeContentDescription: String,
    onOpenHome: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0A1230),
            border = BorderStroke(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.78f)),
            shadowElevation = 6.dp
        ) {
            Image(
                painter = painterResource(id = R.drawable.youdvd_logo),
                contentDescription = stringResource(id = R.string.cd_tubox_logo),
                modifier = Modifier
                    .size(52.dp)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Fit
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "YOU DVD",
                style = TextStyle(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFFFFFFFF), Color(0xFFFFE066), Color(0xFFFACC15))
                    ),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 0.8.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = tagline,
                color = Color(0xFFE0F2FE),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF9333EA), Color(0xFF6366F1))))
                .border(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.85f), CircleShape)
                .clickable { onOpenHome() }
                .testTag("reg_home_btn"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Home,
                contentDescription = homeContentDescription,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun RegistrationFiveStepProgressIndicator(
    currentStep: Int,
    reg: RegistrationUiStrings
) {
    val labels = listOf(
        1 to reg.step1NavLabel,
        2 to reg.step2NavLabel,
        3 to reg.step3NavLabel,
        4 to reg.step4NavLabel,
        5 to reg.step5NavLabel
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("reg_step_progress_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEach { (stepNum, label) ->
            val isCompleted = stepNum < currentStep
            val isActive = stepNum == currentStep
            val pillBrush = when {
                isCompleted -> Brush.horizontalGradient(listOf(Color(0xFF15803D), Color(0xFF22C55E)))
                isActive -> Brush.horizontalGradient(
                    when (stepNum) {
                        1 -> listOf(Color(0xFF15803D), Color(0xFF22C55E))
                        2 -> listOf(Color(0xFF1D4ED8), Color(0xFF0EA5E9))
                        3 -> listOf(Color(0xFF7C3AED), Color(0xFFA855F7))
                        4 -> listOf(Color(0xFF16A34A), Color(0xFF22C55E))
                        else -> listOf(Color(0xFF9333EA), Color(0xFF6366F1))
                    }
                )
                else -> Brush.horizontalGradient(listOf(Color(0xFF1E293B), Color(0xFF334155)))
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                border = BorderStroke(
                    width = if (isActive) 1.5.dp else 1.dp,
                    color = if (isActive) Color.White else Color(0xFF475569).copy(alpha = 0.65f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("reg_step_pill_$stepNum")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pillBrush)
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isCompleted) "✓ $label" else label,
                        color = if (isActive || isCompleted) Color.White else Color(0xFFCBD5E1),
                        fontSize = 10.5.sp,
                        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RegistrationStep1MethodCard(
    reg: RegistrationUiStrings,
    governance: AuthGovernanceConfigEntity,
    isSigningInWithGoogle: Boolean,
    googleSignInAvailable: Boolean,
    savedGoogleAccounts: List<UserEntity>,
    googleFeedbackMessage: String?,
    onChooseMobile: () -> Unit,
    onChooseGoogle: () -> Unit,
    onAddOrCreateGoogle: () -> Unit,
    onOpenLoginTab: () -> Unit
) {
    val verifiedGoogleAccounts = remember(savedGoogleAccounts) {
        savedGoogleAccounts.filter { AccountIdentityValidator.isVerifiedGoogleUser(it) }
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF07113A),
        border = BorderStroke(1.4.dp, Color(0xFF38BDF8).copy(alpha = 0.65f)),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reg_step1_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF0E1B4D),
                border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
                shadowElevation = 6.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.youdvd_logo),
                    contentDescription = stringResource(id = R.string.cd_tubox_logo),
                    modifier = Modifier
                        .size(72.dp)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Fit
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = reg.stepSelectMethodTitle,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = reg.step2Body,
                    color = Color(0xFFBAE6FD),
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center
                )
            }

            if (governance.mobileRegistrationEnabled) {
                Surface(
                    onClick = onChooseMobile,
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.2.dp, Color(0xFF93C5FD)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .testTag("reg_step1_mobile_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(Color(0xFF2563EB), Color(0xFF1D4ED8))))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhoneAndroid,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = reg.stepMobileRegBtn,
                            color = Color.White,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (governance.googleRegistrationEnabled) {
                Button(
                    onClick = onChooseGoogle,
                    enabled = !isSigningInWithGoogle && googleSignInAvailable,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0F172A),
                        disabledContainerColor = Color.White.copy(alpha = 0.85f)
                    ),
                    border = BorderStroke(1.2.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .testTag("firebase_google_signin_btn")
                ) {
                    if (isSigningInWithGoogle) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(reg.verifyingGoogleLabel, fontWeight = FontWeight.Bold)
                    } else {
                        GoogleLogoBadge(size = 24.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = reg.registerWithGoogleBtn,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (verifiedGoogleAccounts.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0E1B4D).copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_picker_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = reg.verifiedGoogleChipHint,
                                color = Color(0xFFBAE6FD),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            verifiedGoogleAccounts.take(2).forEach { acc ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !isSigningInWithGoogle && googleSignInAvailable) {
                                            onChooseGoogle()
                                        }
                                        .defaultMinSize(minHeight = 48.dp)
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ChannelAvatar(
                                        name = acc.displayName.ifBlank { acc.email },
                                        avatarUri = acc.avatarUri,
                                        size = 30.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(acc.displayName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(acc.email, color = Color(0xFFCBD5E1), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Filled.Verified, contentDescription = null, tint = Color(0xFF4ADE80), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                TextButton(
                    onClick = onAddOrCreateGoogle,
                    enabled = !isSigningInWithGoogle && googleSignInAvailable,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF93C5FD)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("reg_add_create_google_btn")
                ) {
                    Text(reg.addOrCreateGoogleBtn, fontSize = 12.5.sp)
                }
            }

            if (!governance.mobileRegistrationEnabled && !governance.googleRegistrationEnabled) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF7F1D1D).copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_registration_disabled_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = Color(0xFFFECACA))
                        Text(reg.registrationDisabledNotice, color = Color.White, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (!googleFeedbackMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF60A5FA)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_google_feedback_banner")
                ) {
                    Text(
                        text = googleFeedbackMessage,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            HorizontalDivider(color = Color(0xFF38BDF8).copy(alpha = 0.25f))

            TextButton(
                onClick = onOpenLoginTab,
                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFBAE6FD)),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("reg_step1_login_link")
            ) {
                Text(
                    text = "${reg.alreadyHaveAccountPrompt} ${reg.loginHereAction}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun RegistrationStep2DetailsCard(
    reg: RegistrationUiStrings,
    governance: AuthGovernanceConfigEntity,
    matchedCountry: CountryDialCodeEntry?,
    countryDialCode: String,
    onCountryDialCodeChange: (String) -> Unit,
    onOpenCountryPicker: () -> Unit,
    fullName: String,
    onFullNameChange: (String) -> Unit,
    mobileNumber: String,
    onMobileNumberChange: (String) -> Unit,
    pin: String,
    onPinChange: (String) -> Unit,
    showPin: Boolean,
    onToggleShowPin: () -> Unit,
    confirmPin: String,
    onConfirmPinChange: (String) -> Unit,
    showConfirmPin: Boolean,
    onToggleShowConfirmPin: () -> Unit,
    errorMessage: String?,
    onBack: () -> Unit,
    onNextStep: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, Color(0xFF7DD3FC)),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reg_step2_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reg_step2_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = reg.closeButton, tint = Color(0xFF0F172A))
                }
                Text(
                    text = reg.step2DetailsHeader,
                    color = Color(0xFF0F172A),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFDBEAFE)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = Color(0xFF1D63FF), modifier = Modifier.size(24.dp))
                }
            }

            // 1. Full Name
            Text(text = reg.fullNameHint, color = Color(0xFF334155), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            RegistrationLightInputField(
                value = fullName,
                onValueChange = onFullNameChange,
                placeholder = reg.fullNameHint,
                leadingIcon = Icons.Filled.PersonOutline,
                keyboardType = KeyboardType.Text,
                fieldModifier = Modifier.testTag("reg_name_input")
            )

            // 2. Country Dial Code + Mobile Number
            Text(text = reg.mobileNumberHint, color = Color(0xFF334155), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.2.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (governance.internationalCountryCodeEnabled) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFE2E8F0))
                                    .clickable { onOpenCountryPicker() }
                                    .defaultMinSize(minHeight = 44.dp)
                                    .padding(horizontal = 8.dp)
                                    .testTag("reg_country_picker_btn"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = matchedCountry?.flagEmoji ?: "\uD83C\uDF0D", fontSize = 18.sp)
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = reg.selectCountryTitle, tint = Color(0xFF1E293B), modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Box(modifier = Modifier.width(56.dp), contentAlignment = Alignment.CenterStart) {
                                BasicTextField(
                                    value = countryDialCode,
                                    onValueChange = onCountryDialCodeChange,
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color(0xFF0F172A), fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                    cursorBrush = SolidColor(Color(0xFF1D63FF)),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("reg_country_code_input")
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFE2E8F0))
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("reg_locked_country_badge"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("\uD83C\uDDE7\uD83C\uDDE9", fontSize = 16.sp)
                                Text("+880", color = Color(0xFF0F172A), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.width(1.dp).height(26.dp).background(Color(0xFFCBD5E1)))
                        Spacer(Modifier.width(10.dp))

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (mobileNumber.isEmpty()) {
                                Text(reg.mobileNumberHint, color = Color(0xFF64748B), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            BasicTextField(
                                value = mobileNumber,
                                onValueChange = onMobileNumberChange,
                                singleLine = true,
                                textStyle = TextStyle(color = Color(0xFF0F172A), fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                cursorBrush = SolidColor(Color(0xFF1D63FF)),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reg_phone_input")
                            )
                        }
                    }
                }
            }

            // 3. New PIN
            Text(text = reg.newPinHint, color = Color(0xFF334155), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            RegistrationLightInputField(
                value = pin,
                onValueChange = onPinChange,
                placeholder = reg.newPinHint,
                leadingIcon = Icons.Filled.Lock,
                keyboardType = KeyboardType.NumberPassword,
                visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                trailingAction = {
                    IconButton(
                        onClick = onToggleShowPin,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reg_pin_eye_btn")
                    ) {
                        Icon(
                            imageVector = if (showPin) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = if (showPin) reg.hidePinCd else reg.showPinCd,
                            tint = Color(0xFF334155)
                        )
                    }
                },
                fieldModifier = Modifier.testTag("reg_pin_input")
            )
            if (pin.isNotEmpty() && pin.length !in 4..6) {
                Text(reg.pinLengthRuleError, color = Color(0xFFDC2626), fontSize = 11.5.sp)
            }

            // 4. Confirm PIN
            Text(text = reg.confirmPinHint, color = Color(0xFF334155), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            RegistrationLightInputField(
                value = confirmPin,
                onValueChange = onConfirmPinChange,
                placeholder = reg.confirmPinHint,
                leadingIcon = Icons.Filled.Lock,
                keyboardType = KeyboardType.NumberPassword,
                visualTransformation = if (showConfirmPin) VisualTransformation.None else PasswordVisualTransformation(),
                trailingAction = {
                    IconButton(
                        onClick = onToggleShowConfirmPin,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reg_confirm_pin_eye_btn")
                    ) {
                        Icon(
                            imageVector = if (showConfirmPin) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = if (showConfirmPin) reg.hidePinCd else reg.showPinCd,
                            tint = Color(0xFF334155)
                        )
                    }
                },
                fieldModifier = Modifier.testTag("reg_confirm_pin_input")
            )
            if (confirmPin.isNotEmpty() && pin != confirmPin) {
                Text(reg.pinMismatchError, color = Color(0xFFDC2626), fontSize = 11.5.sp)
            }

            if (!errorMessage.isNullOrBlank()) {
                StepInlineAlertBanner(message = errorMessage, isError = true, tag = "reg_step2_error_banner")
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onNextStep,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D63FF), contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("reg_step2_next_btn")
            ) {
                Text(reg.nextStepButton, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun RegistrationStep3ChannelSelectionCard(
    reg: RegistrationUiStrings,
    otpUiState: MobileOtpUiState,
    emailInput: String,
    onEmailInputChange: (String) -> Unit,
    localErrorMessage: String?,
    onSelectChannel: (OtpDeliveryChannel) -> Unit,
    onBack: () -> Unit,
    onSendOtp: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, Color(0xFFC084FC)),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reg_step3_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reg_step3_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = reg.closeButton, tint = Color(0xFF0F172A))
                }
                Text(
                    text = reg.step3MethodHeader,
                    color = Color(0xFF0F172A),
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = reg.step3MethodQuestion,
                color = Color(0xFF334155),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            if (otpUiState.availableChannels.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.2.dp, Color(0xFFF87171)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_no_channel_ready_notice")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(24.dp))
                        Text(
                            text = reg.noOtpGatewayReadyNotice,
                            color = Color(0xFF7F1D1D),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                // 2x2 Grid showing ONLY Owner-enabled & gateway-verified channels
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_otp_channel_selector"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    otpUiState.availableChannels.chunked(2).forEach { rowChannels ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowChannels.forEach { channel ->
                                val isSelected = otpUiState.selectedChannel == channel
                                val (tintColor, iconVec, titleText) = when (channel) {
                                    OtpDeliveryChannel.SMS -> Triple(Color(0xFF1D63FF), Icons.Filled.Sms, reg.channelSmsTitle)
                                    OtpDeliveryChannel.WHATSAPP -> Triple(Color(0xFF16A34A), Icons.Filled.Chat, reg.channelWhatsappTitle)
                                    OtpDeliveryChannel.EMAIL -> Triple(Color(0xFFEA4335), Icons.Filled.Email, reg.gmailChannelTitle)
                                    OtpDeliveryChannel.CALL -> Triple(Color(0xFF0284C7), Icons.Filled.PhoneInTalk, reg.channelCallTitle)
                                }
                                Surface(
                                    onClick = { onSelectChannel(channel) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) Color(0xFFF5F3FF) else Color(0xFFF8FAFC),
                                    border = BorderStroke(
                                        width = if (isSelected) 2.2.dp else 1.2.dp,
                                        color = if (isSelected) Color(0xFF7C3AED) else Color(0xFFCBD5E1)
                                    ),
                                    shadowElevation = if (isSelected) 5.dp else 1.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 98.dp)
                                        .testTag("reg_channel_card_${channel.id}")
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFF7C3AED),
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .align(Alignment.TopEnd)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(tintColor.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = iconVec,
                                                    contentDescription = titleText,
                                                    tint = tintColor,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            }
                                            Text(
                                                text = titleText,
                                                color = Color(0xFF0F172A),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowChannels.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = otpUiState.selectedChannel == OtpDeliveryChannel.EMAIL &&
                    OtpDeliveryChannel.EMAIL in otpUiState.availableChannels
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = reg.emailOtpInputHint,
                        color = Color(0xFF334155),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    RegistrationLightInputField(
                        value = emailInput,
                        onValueChange = onEmailInputChange,
                        placeholder = "name@gmail.com",
                        leadingIcon = Icons.Filled.Email,
                        keyboardType = KeyboardType.Email,
                        fieldModifier = Modifier.testTag("reg_step3_email_input")
                    )
                }
            }

            val activeError = localErrorMessage ?: if (otpUiState.isError) otpUiState.statusMessage else null
            if (!activeError.isNullOrBlank()) {
                StepInlineAlertBanner(message = activeError, isError = true, tag = "reg_otp_status_banner")
            }

            val purpleSendBrush = Brush.horizontalGradient(listOf(Color(0xFF7C3AED), Color(0xFF9333EA)))
            val canSend = otpUiState.availableChannels.isNotEmpty() && !otpUiState.isSendingOtp && otpUiState.resendCooldownSeconds <= 0
            Surface(
                onClick = onSendOtp,
                enabled = canSend,
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                shadowElevation = if (canSend) 6.dp else 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("reg_send_otp_btn")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (canSend) purpleSendBrush else Brush.horizontalGradient(listOf(Color(0xFF94A3B8), Color(0xFF94A3B8))))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (otpUiState.isSendingOtp) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = if (otpUiState.resendCooldownSeconds > 0) {
                            String.format(reg.resendCooldownFormat, otpUiState.resendCooldownSeconds)
                        } else {
                            reg.sendOtpButtonArrow
                        },
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun RegistrationStep4OtpVerificationCard(
    reg: RegistrationUiStrings,
    otpUiState: MobileOtpUiState,
    destinationDisplay: String,
    otpCode: String,
    onOtpCodeChange: (String) -> Unit,
    localErrorMessage: String?,
    onBack: () -> Unit,
    onVerifyAndComplete: () -> Unit,
    onResendOtp: () -> Unit
) {
    var remainingSeconds by remember(otpUiState.expiresAtMs) {
        mutableIntStateOf(((otpUiState.expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L).toInt())
    }
    LaunchedEffect(otpUiState.expiresAtMs) {
        while (otpUiState.expiresAtMs > 0L) {
            val sec = ((otpUiState.expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L).toInt()
            remainingSeconds = sec
            if (sec <= 0) break
            delay(1000L)
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, Color(0xFF22C55E)),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reg_otp_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reg_step4_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = reg.closeButton, tint = Color(0xFF0F172A))
                }
                Spacer(Modifier.weight(1f))
                if (remainingSeconds > 0) {
                    val mins = remainingSeconds / 60
                    val secs = remainingSeconds % 60
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFEFF6FF),
                        border = BorderStroke(1.dp, Color(0xFF93C5FD))
                    ) {
                        Text(
                            text = "${reg.otpExpiresInLabel}: ${String.format("%02d:%02d", mins, secs)}",
                            color = Color(0xFF1D4ED8),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDBEAFE)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = Color(0xFF1D63FF), modifier = Modifier.size(34.dp))
            }

            Text(
                text = reg.step4OtpHeader,
                color = Color(0xFF0F172A),
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "${reg.step4OtpSubtitle}\n$destinationDisplay",
                color = Color(0xFF475569),
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            // 5 Square OTP Digit Boxes + transparent accessible BasicTextField overlay
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (index in 0 until 5) {
                            val digitChar = otpCode.getOrNull(index)?.toString().orEmpty()
                            val isActiveSlot = otpCode.length == index || (otpCode.length == 5 && index == 4)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(
                                    width = if (isActiveSlot) 2.2.dp else 1.2.dp,
                                    color = if (isActiveSlot) Color(0xFF1D63FF) else Color(0xFFCBD5E1)
                                ),
                                modifier = Modifier
                                    .size(width = 48.dp, height = 52.dp)
                                    .testTag("reg_otp_box_$index")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = digitChar,
                                        color = Color(0xFF0F172A),
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    BasicTextField(
                        value = otpCode,
                        onValueChange = onOtpCodeChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                        cursorBrush = SolidColor(Color.Transparent),
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.02f)
                            .testTag("reg_otp_input")
                    )
                }
            }

            val bannerMsg = localErrorMessage ?: otpUiState.statusMessage
            val isErr = localErrorMessage != null || otpUiState.isError
            if (!bannerMsg.isNullOrBlank()) {
                StepInlineAlertBanner(message = bannerMsg, isError = isErr, tag = "reg_otp_status_banner")
            }

            val greenVerifyBrush = Brush.horizontalGradient(listOf(Color(0xFF15803D), Color(0xFF22C55E)))
            Surface(
                onClick = onVerifyAndComplete,
                enabled = !otpUiState.isSubmitting,
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("reg_complete_btn")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(greenVerifyBrush)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (otpUiState.isSubmitting) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(reg.verifyAndContinueBtn, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }

            val cooldown = otpUiState.resendCooldownSeconds
            TextButton(
                onClick = onResendOtp,
                enabled = !otpUiState.isSendingOtp && cooldown <= 0,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("reg_resend_otp_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (cooldown > 0) String.format(reg.resendCooldownFormat, cooldown) else reg.resendCodeAction,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun RegistrationStep5SuccessCard(
    reg: RegistrationUiStrings,
    createdUser: UserEntity?,
    fallbackName: String,
    onStartNow: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.8.dp, Color(0xFF22C55E)),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reg_step5_done_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val dots = listOf(
                        Triple(0.18f, 0.22f, Color(0xFF38BDF8)),
                        Triple(0.84f, 0.20f, Color(0xFFF59E0B)),
                        Triple(0.12f, 0.65f, Color(0xFFA855F7)),
                        Triple(0.88f, 0.68f, Color(0xFF22C55E)),
                        Triple(0.50f, 0.08f, Color(0xFFEF4444)),
                        Triple(0.28f, 0.86f, Color(0xFF2563EB)),
                        Triple(0.75f, 0.85f, Color(0xFFEC4899))
                    )
                    dots.forEach { (fx, fy, c) ->
                        drawCircle(color = c, radius = 5.dp.toPx(), center = Offset(size.width * fx, size.height * fy))
                    }
                }
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF16A34A), Color(0xFF22C55E))))
                        .border(3.dp, Color(0xFFDCFCE7), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = reg.congratsHeadline,
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            Text(
                text = reg.congratsHeadline,
                color = Color(0xFF0F172A),
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center
            )
            Text(
                text = reg.congratsAccountCreatedBody,
                color = Color(0xFF334155),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )

            val shownName = createdUser?.displayName?.ifBlank { fallbackName } ?: fallbackName
            if (shownName.isNotBlank()) {
                Text(
                    text = shownName,
                    color = Color(0xFF1D4ED8),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            createdUser?.id?.takeIf { it.isNotBlank() }?.let { permId ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, Color(0xFF4ADE80))
                ) {
                    Text(
                        text = "${reg.permanentIdPrefix}: $permId",
                        color = Color(0xFF15803D),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Text(
                text = reg.channelOwnerSeparateNotice,
                color = Color(0xFF64748B),
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(4.dp))

            val startBrush = Brush.horizontalGradient(listOf(Color(0xFF7C3AED), Color(0xFF9333EA)))
            Surface(
                onClick = onStartNow,
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("reg_step5_start_btn")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(startBrush)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(reg.startNowButton, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun StepInlineAlertBanner(
    message: String,
    isError: Boolean,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isError) Color(0xFFFEF2F2) else Color(0xFFF0FDF4),
        border = BorderStroke(1.dp, if (isError) Color(0xFFF87171) else Color(0xFF4ADE80)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = if (isError) Color(0xFFDC2626) else Color(0xFF16A34A),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                color = if (isError) Color(0xFF7F1D1D) else Color(0xFF14532D),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun RegistrationLightInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    keyboardType: KeyboardType,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingAction: (@Composable () -> Unit)? = null,
    fieldModifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.2.dp, Color(0xFFCBD5E1)),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 12.dp,
                    end = if (trailingAction != null) 4.dp else 12.dp,
                    top = 4.dp,
                    bottom = 4.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(leadingIcon, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 42.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = Color(0xFF64748B),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(color = Color(0xFF0F172A), fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    visualTransformation = visualTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    cursorBrush = SolidColor(Color(0xFF1D63FF)),
                    modifier = fieldModifier.fillMaxWidth()
                )
            }
            if (trailingAction != null) {
                trailingAction()
            }
        }
    }
}

@Composable
private fun GlobalPlatformFooterRow(footerText: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("reg_global_footer"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Language, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = footerText,
            color = Color(0xFFE0E7FF),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CountryDialCodePickerDialog(
    language: AppLanguage,
    reg: RegistrationUiStrings,
    selectedDialCode: String,
    onDismiss: () -> Unit,
    onSelectCountry: (CountryDialCodeEntry) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredCountries = remember(searchQuery) {
        CountryDialCodeCatalog.search(searchQuery)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = reg.selectCountryTitle, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(reg.searchCountryHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("country_picker_search_input")
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredCountries, key = { it.isoCode }) { entry ->
                        val isCurrent = CountryDialCodeCatalog.normalizeDialCodeOrNull(selectedDialCode) == entry.dialCode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCountry(entry) }
                                .testTag("country_item_${entry.isoCode}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(entry.flagEmoji, fontSize = 20.sp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.localizedName(language.code),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (language == AppLanguage.ENGLISH) entry.isoCode else "${entry.nameEn} (${entry.isoCode})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = entry.dialCode,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(reg.closeButton)
            }
        }
    )
}
