package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.OtpDeliveryChannel
import com.example.auth.PinSecurityHasher
import com.example.auth.PinValidationError
import com.example.auth.SmsRetrieverHelper
import com.example.data.local.UserEntity
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.model.AppTextScale
import com.example.model.AppThemeMode
import com.example.model.ChannelBackgroundStyle
import com.example.model.VideoResolutionOption
import com.example.model.YouTubeSettingSection
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GoogleLogoBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import com.example.util.AccountIdentityValidator
import com.example.util.CountryDialCodeCatalog
import com.example.util.CountryDialCodeEntry
import kotlin.math.roundToInt

@Composable
fun MyAccountScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onCreateChannel: () -> Unit,
    onOpenMyChannel: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onWatchVideo: (String) -> Unit = {},
    onOpenHome: () -> Unit = {}
) {
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val users by vm.allUsers.collectAsStateWithLifecycle()
    val savedVideos by vm.mySavedVideos.collectAsStateWithLifecycle()
    val downloadedVideos by vm.myDownloadedVideos.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val allVideos by vm.allVideos.collectAsStateWithLifecycle()
    val videoMap = remember(allVideos) { allVideos.associateBy { it.id } }

    val language by vm.language.collectAsStateWithLifecycle()
    val reg = strings.registration
    val isBn = language == AppLanguage.BENGALI
    val isSigningInWithGoogle by vm.isSigningInWithGoogle.collectAsStateWithLifecycle()
    val showNoGoogleAccountDialog by vm.showNoGoogleAccountDialog.collectAsStateWithLifecycle()
    val googleFeedbackMessage by vm.googleAuthFeedbackMessage.collectAsStateWithLifecycle()
    val mobileOtpUiState by vm.mobileOtpUiState.collectAsStateWithLifecycle()
    val mobileLoginChallengeState by vm.mobileLoginChallengeState.collectAsStateWithLifecycle()
    val authWelcomeEvent by vm.authWelcomeEvent.collectAsStateWithLifecycle()
    val authGovernance by vm.authGovernanceConfig.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activityContext = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    val detectedLoginCountry = remember(context, authGovernance.internationalCountryCodeEnabled) {
        if (authGovernance.internationalCountryCodeEnabled) {
            CountryDialCodeCatalog.detectDefaultEntry(context)
        } else {
            CountryDialCodeCatalog.findByIso("BD") ?: CountryDialCodeCatalog.detectDefaultEntry(context)
        }
    }

    var selectedAuthMode by remember { mutableStateOf("REGISTRATION") } // "REGISTRATION" or "LOGIN"
    var showRegistrationStep5 by remember { mutableStateOf(false) }
    var completedRegUser by remember { mutableStateOf<UserEntity?>(null) }

    LaunchedEffect(currentUser?.id) {
        if (currentUser == null) {
            showRegistrationStep5 = false
            completedRegUser = null
        }
    }

    LaunchedEffect(
        detectedLoginCountry.isoCode,
        selectedAuthMode,
        authGovernance.internationalCountryCodeEnabled,
        authGovernance.smsEnabled,
        authGovernance.whatsappEnabled,
        authGovernance.voiceCallEnabled,
        authGovernance.emailOtpEnabled
    ) {
        val targetIso = if (authGovernance.internationalCountryCodeEnabled) detectedLoginCountry.isoCode else "BD"
        vm.refreshOtpChannelsForCountry(
            countryIso = targetIso,
            hasVerifiedEmail = false,
            allowEmailInputInRegistration = (selectedAuthMode == "REGISTRATION")
        )
    }

    DisposableEffect(lifecycleOwner, activityContext) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && activityContext != null) {
                vm.onAppResumedCheckPendingGoogleSignIn(activityContext)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context) {
        val receiver = SmsRetrieverHelper.registerSmsRetrieverReceiver(context) { detectedCode ->
            vm.onSmsRetrieverCodeDetected(detectedCode)
        }
        onDispose {
            if (receiver != null) {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
    }

    var loginDialCode by remember(detectedLoginCountry) { mutableStateOf(detectedLoginCountry.dialCode) }
    var loginCountryIso by remember(detectedLoginCountry) { mutableStateOf(detectedLoginCountry.isoCode) }
    var showLoginCountryPicker by remember { mutableStateOf(false) }
    var loginMobileNumber by remember { mutableStateOf("") }
    var loginMobilePassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }
    var deviceChallengeOtpInput by remember { mutableStateOf("") }
    var showDisconnectGoogleDialog by remember { mutableStateOf(false) }
    var showPinRecoveryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(authGovernance.internationalCountryCodeEnabled) {
        if (!authGovernance.internationalCountryCodeEnabled) {
            loginDialCode = "+880"
            loginCountryIso = "BD"
        }
    }

    LaunchedEffect(mobileOtpUiState.autoDetectedCode, mobileLoginChallengeState.required) {
        if (mobileLoginChallengeState.required && mobileOtpUiState.autoDetectedCode.length == 5) {
            deviceChallengeOtpInput = mobileOtpUiState.autoDetectedCode
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("my_account_lazy_column"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(strings.myAccount, style = MaterialTheme.typography.headlineMedium)
        }

        if (!showRegistrationStep5) {
            authWelcomeEvent?.let { welcome ->
                item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.6.dp, Color(0xFF4ADE80)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_welcome_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFF22C55E), Color(0xFF15803D), Color(0xFF064E3B))
                                )
                            )
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF0A1230),
                            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
                            shadowElevation = 6.dp
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.youdvd_logo),
                                contentDescription = "YOU DVD",
                                modifier = Modifier
                                    .size(54.dp)
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Fit
                            )
                        }
                        Text(
                            text = reg.welcomeTitle,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${reg.welcomeSubtitle} • ${welcome.displayName}",
                            color = Color(0xFFDCFCE7),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${reg.permanentIdPrefix}: ${welcome.permanentId}",
                            color = Color(0xFFBBF7D0),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    vm.dismissAuthWelcomeEvent()
                                    onOpenHome()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF15803D)
                                ),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("auth_use_app_now_btn")
                            ) {
                                Text(
                                    text = reg.welcomeUseNowBtn,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            TextButton(
                                onClick = { vm.dismissAuthWelcomeEvent() },
                                colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                            ) {
                                Text(reg.closeButton)
                            }
                        }
                    }
                }
            }
        }
        }

        if (currentUser == null || (showRegistrationStep5 && selectedAuthMode == "REGISTRATION")) {
            if (currentUser == null && selectedAuthMode == "LOGIN") {
                // App Sign-In Box Header for existing Login mode (Verified Google Account Sign-In)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_signin_header_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.youdvd_logo),
                                contentDescription = stringResource(id = R.string.cd_tubox_logo),
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Fit
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.AccountCircle,
                                        contentDescription = null,
                                        tint = TuboxCrimson,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = reg.appSignInTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = reg.appSignInSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider()
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (authGovernance.googleLoginEnabled) {
                                Button(
                                    onClick = {
                                        activityContext?.let { vm.signInWithGoogleCredential(it) }
                                    },
                                    enabled = !isSigningInWithGoogle && activityContext != null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("firebase_google_signin_btn"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF1F1F1F)
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    if (isSigningInWithGoogle) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(reg.verifyingGoogleLabel)
                                    } else {
                                        GoogleLogoBadge(size = 22.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            reg.signInWithGoogleBtn,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { vm.launchAddGoogleAccountOnDevice(context) },
                                    enabled = !isSigningInWithGoogle && activityContext != null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("login_add_create_google_btn")
                                ) {
                                    GoogleLogoBadge(size = 18.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(reg.addOrCreateGoogleBtn)
                                }
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_google_disabled_notice")
                                ) {
                                    Text(
                                        text = reg.loginDisabledNotice,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            Text(
                                text = reg.smartSecureBody,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Side-by-Side Dual Boxes: Login (লগইন) & Registration (রেজিস্ট্রেশন)
            if (currentUser == null) {
                item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isLoginSelected = selectedAuthMode == "LOGIN"
                    OutlinedCard(
                        onClick = { selectedAuthMode = "LOGIN" },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 88.dp)
                            .testTag("login_box"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (isLoginSelected) 2.dp else 1.dp,
                            color = if (isLoginSelected) TuboxCrimson else MaterialTheme.colorScheme.outline
                        ),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (isLoginSelected) {
                                TuboxCrimson.copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Login,
                                contentDescription = strings.loginBoxTitle,
                                tint = TuboxCrimson,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = strings.loginBoxTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = reg.loginBoxSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val isRegSelected = selectedAuthMode == "REGISTRATION"
                    OutlinedCard(
                        onClick = { selectedAuthMode = "REGISTRATION" },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 88.dp)
                            .testTag("registration_box"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            width = if (isRegSelected) 2.dp else 1.dp,
                            color = if (isRegSelected) TuboxViolet else MaterialTheme.colorScheme.outline
                        ),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (isRegSelected) {
                                TuboxViolet.copy(alpha = 0.09f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.PersonAdd,
                                contentDescription = strings.registrationBoxTitle,
                                tint = TuboxViolet,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = strings.registrationBoxTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = reg.registrationBoxSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                }
            }

            if (currentUser == null && selectedAuthMode == "LOGIN") {
                item {
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_form_card"),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.5.dp, TuboxCrimson.copy(alpha = 0.55f)),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = TuboxCrimson)
                                Text(
                                    text = reg.signInDualTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = "${reg.signInMobileDesc} • ${reg.signInGoogleDesc}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (!authGovernance.mobilePinLoginEnabled) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_mobile_disabled_notice")
                                ) {
                                    Text(
                                        text = reg.loginDisabledNotice,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            } else {
                                val matchedLoginCountry = remember(loginDialCode, loginCountryIso) {
                                    CountryDialCodeCatalog.findByIso(loginCountryIso)
                                        ?: CountryDialCodeCatalog.findByDialCode(loginDialCode)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            if (authGovernance.internationalCountryCodeEnabled) {
                                                showLoginCountryPicker = true
                                            }
                                        },
                                        enabled = authGovernance.internationalCountryCodeEnabled,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 54.dp)
                                            .testTag("login_country_code_btn"),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp)
                                    ) {
                                        Text(
                                            text = if (authGovernance.internationalCountryCodeEnabled) {
                                                "${matchedLoginCountry?.flagEmoji ?: "\uD83C\uDF0D"} $loginDialCode"
                                            } else {
                                                "\uD83C\uDDE7\uD83C\uDDE9 +880"
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedTextField(
                                        value = loginMobileNumber,
                                        onValueChange = { loginMobileNumber = it },
                                        label = { Text(reg.mobileWithCodeLabel) },
                                        placeholder = { Text("01712345678") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Phone,
                                                contentDescription = null
                                            )
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("login_identifier_input"),
                                        singleLine = true
                                    )
                                }
                                if (loginMobileNumber.contains("@")) {
                                    Surface(
                                        color = TuboxAmber.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = reg.googleCardSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = loginMobilePassword,
                                        onValueChange = { loginMobilePassword = it },
                                        label = { Text(reg.pinOrPasswordLabel) },
                                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = { showLoginPassword = !showLoginPassword },
                                                modifier = Modifier.testTag("login_password_eye_btn")
                                            ) {
                                                Icon(
                                                    imageVector = if (showLoginPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                    contentDescription = if (showLoginPassword) reg.hidePinCd else reg.showPinCd
                                                )
                                            }
                                        },
                                        visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("login_mobile_password_input"),
                                        singleLine = true
                                    )
                                }
                                if (authGovernance.pinRecoveryEnabled) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = {
                                                vm.clearMobileOtpStatus()
                                                showPinRecoveryDialog = true
                                            },
                                            modifier = Modifier.testTag("login_forgot_pin_btn")
                                        ) {
                                            Text(reg.forgotPinButton)
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        val trimmed = loginMobileNumber.trim()
                                        if (trimmed.contains("@")) {
                                            if (authGovernance.googleLoginEnabled) {
                                                activityContext?.let { vm.signInWithGoogleCredential(it) }
                                            }
                                        } else {
                                            vm.loginWithMobilePassword(
                                                phoneNumber = trimmed,
                                                password = loginMobilePassword,
                                                dialCode = loginDialCode,
                                                countryIso = loginCountryIso
                                            )
                                        }
                                    },
                                    enabled = !loginMobileNumber.contains("@") || authGovernance.googleLoginEnabled,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("login_submit_btn"),
                                    colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White)
                                ) {
                                    Text(
                                        text = if (loginMobileNumber.contains("@")) {
                                            reg.signInWithGoogleBtn
                                        } else {
                                            reg.loginButton
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (mobileLoginChallengeState.required) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color(0xFF0A143A),
                                    border = BorderStroke(1.5.dp, Color(0xFF38BDF8)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_device_otp_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Security,
                                                contentDescription = null,
                                                tint = Color(0xFF38BDF8)
                                            )
                                            Column {
                                                Text(
                                                    text = reg.deviceChallengeTitle,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp
                                                )
                                                Text(
                                                    text = reg.deviceChallengeSubtitle,
                                                    color = Color(0xFFBAE6FD),
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }

                                        if (mobileLoginChallengeState.availableChannels.isNotEmpty()) {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                items(mobileLoginChallengeState.availableChannels, key = { it.id }) { ch ->
                                                    val label = when (ch) {
                                                        OtpDeliveryChannel.SMS -> reg.channelSmsTitle
                                                        OtpDeliveryChannel.WHATSAPP -> reg.channelWhatsappTitle
                                                        OtpDeliveryChannel.CALL -> reg.channelCallTitle
                                                        OtpDeliveryChannel.EMAIL -> reg.channelEmailTitle
                                                    }
                                                    FilterChip(
                                                        selected = mobileLoginChallengeState.selectedChannel == ch,
                                                        onClick = { vm.selectMobileSignInChallengeChannel(ch) },
                                                        label = { Text(label) },
                                                        modifier = Modifier.testTag("login_challenge_channel_${ch.id}")
                                                    )
                                                }
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = { vm.requestMobileSignInDeviceOtp() },
                                            enabled = !mobileLoginChallengeState.isSendingOtp,
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            border = BorderStroke(1.dp, Color(0xFF7DD3FC)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("login_device_otp_send_btn")
                                        ) {
                                            if (mobileLoginChallengeState.isSendingOtp) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = Color.White
                                                )
                                                Spacer(Modifier.width(8.dp))
                                            }
                                            Text(
                                                if (mobileLoginChallengeState.otpSent) reg.resendOtpButton else reg.sendOtpButton
                                            )
                                        }

                                        OutlinedTextField(
                                            value = deviceChallengeOtpInput,
                                            onValueChange = {
                                                deviceChallengeOtpInput = it.filter { ch -> ch.isDigit() }.take(5)
                                            },
                                            label = { Text(reg.otpSectionTitle) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedLabelColor = Color(0xFF7DD3FC),
                                                unfocusedLabelColor = Color(0xFF94A3B8)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("login_device_otp_input")
                                        )

                                        mobileLoginChallengeState.statusMessage?.let { msg ->
                                            Text(
                                                text = msg,
                                                color = if (mobileLoginChallengeState.isError) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { vm.verifyMobileSignInDeviceOtp(deviceChallengeOtpInput) },
                                                enabled = !mobileLoginChallengeState.isVerifying && deviceChallengeOtpInput.length == 5,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFF22C55E),
                                                    contentColor = Color.White
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("login_device_otp_verify_btn")
                                            ) {
                                                Text(reg.deviceChallengeVerifyBtn, fontWeight = FontWeight.Bold)
                                            }
                                            TextButton(
                                                onClick = {
                                                    deviceChallengeOtpInput = ""
                                                    vm.cancelMobileSignInChallenge()
                                                },
                                                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFCBD5E1)),
                                                modifier = Modifier.testTag("login_device_otp_cancel_btn")
                                            ) {
                                                Text(reg.closeButton)
                                            }
                                        }
                                    }
                                }
                            }

                            val verifiedGoogleAccounts = users.filter {
                                !it.isBlocked && !it.isAdmin && !it.isAppOwner && AccountIdentityValidator.isVerifiedGoogleUser(it)
                            }
                            if (verifiedGoogleAccounts.isNotEmpty()) {
                                HorizontalDivider()
                                Text(
                                    reg.verifiedGoogleChipHint,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                verifiedGoogleAccounts.forEach { acc ->
                                    OutlinedCard(
                                        onClick = { activityContext?.let { vm.signInWithGoogleCredential(it) } },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            ChannelAvatar(
                                                name = acc.displayName.ifBlank { acc.email },
                                                avatarUri = acc.avatarUri,
                                                size = 34.dp
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(acc.displayName, style = MaterialTheme.typography.labelLarge)
                                                Text(acc.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            GoogleLogoBadge(size = 22.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    val savedGoogleAccounts = users.filter {
                        it.email.isNotBlank() && !it.isBlocked && !it.isAdmin && !it.isAppOwner
                    }
                    YouDvdRegistrationMockupCard(
                        language = language,
                        strings = strings,
                        otpUiState = mobileOtpUiState,
                        governance = authGovernance,
                        isSigningInWithGoogle = isSigningInWithGoogle,
                        googleSignInAvailable = activityContext != null,
                        savedGoogleAccounts = savedGoogleAccounts,
                        googleFeedbackMessage = googleFeedbackMessage,
                        completedRegisteredUser = if (showRegistrationStep5) completedRegUser else null,
                        onOpenHome = onOpenHome,
                        onOpenLoginTab = {
                            showRegistrationStep5 = false
                            selectedAuthMode = "LOGIN"
                        },
                        onValidateStep2 = { fullName, dialCode, mobile, pin, confirmPin, onValidated, onFailure ->
                            vm.validateMobileRegistrationStep2(
                                fullName = fullName,
                                countryDialCode = dialCode,
                                mobileNumber = mobile,
                                pinCode = pin,
                                confirmPinCode = confirmPin,
                                onValidated = onValidated,
                                onFailure = onFailure
                            )
                        },
                        onRequestOtp = { dialCode, mobile, channel, iso, verifiedEmail, onDispatched ->
                            vm.requestMobileOtp(
                                countryDialCode = dialCode,
                                mobileNumber = mobile,
                                purpose = "REGISTER",
                                channel = channel,
                                countryIso = iso,
                                verifiedEmail = verifiedEmail,
                                onDispatched = onDispatched
                            )
                        },
                        onSubmitMobileOtpRegistration = { fullName, dialCode, mobile, pin, confirmPin, otp, emailForOtp, onSuccess ->
                            vm.registerGeneralUserWithMobileOtp(
                                fullName = fullName,
                                countryDialCode = dialCode,
                                mobileNumber = mobile,
                                pinCode = pin,
                                confirmPinCode = confirmPin,
                                otpCode = otp,
                                emailForEmailOtp = emailForOtp,
                                onSuccess = { user ->
                                    completedRegUser = user
                                    showRegistrationStep5 = true
                                    onSuccess(user)
                                }
                            )
                        },
                        onGoogleCredentialRegister = {
                            activityContext?.let { vm.signInWithGoogleCredential(it) }
                        },
                        onOpenAddOrCreateGoogleAccount = {
                            vm.launchAddGoogleAccountOnDevice(context)
                        },
                        onSelectOtpChannel = { ch ->
                            vm.selectOtpDeliveryChannel(ch)
                        },
                        onCountryChanged = { iso ->
                            vm.refreshOtpChannelsForCountry(
                                countryIso = iso,
                                hasVerifiedEmail = false,
                                allowEmailInputInRegistration = true
                            )
                        },
                        onStep5StartNow = {
                            showRegistrationStep5 = false
                            completedRegUser = null
                            vm.dismissAuthWelcomeEvent()
                            onOpenHome()
                        }
                    )
                }
            }

            if (currentUser == null) {
                item {
                    OutlinedButton(
                        onClick = { vm.signInDemoAdmin() },
                        modifier = Modifier.fillMaxWidth().testTag("admin_quick_signin_btn")
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign In as Platform Admin (admin@tubox.international)")
                    }
                }
            }
        } else {
            val u = currentUser!!
            val isVerifiedGoogle = AccountIdentityValidator.isVerifiedGoogleUser(u)
            val hasMobileFallback = AccountIdentityValidator.hasFallbackMobileCredential(u)
            val avatarSource = u.displayName.trim().ifBlank { u.email.trim() }.ifBlank { u.phoneNumber }
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().testTag("signed_in_profile_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ChannelAvatar(name = avatarSource, avatarUri = u.avatarUri, size = 56.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(u.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    if (isVerifiedGoogle) {
                                        GoogleLogoBadge(size = 18.dp)
                                    }
                                }
                                if (u.email.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(u.email, style = MaterialTheme.typography.bodyMedium)
                                        if (isVerifiedGoogle) {
                                            Icon(
                                                imageVector = Icons.Filled.Verified,
                                                contentDescription = "Verified Email",
                                                tint = TuboxEmerald,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                if (u.phoneNumber.isNotBlank()) {
                                    Text(u.phoneNumber, style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    text = buildString {
                                        append(if (isBn) "অ্যাকাউন্ট আইডি: ${u.id}" else "YOU DVD ID: ${u.id}")
                                        if (isVerifiedGoogle) {
                                            append(if (isBn) " • Google যাচাইকৃত" else " • Google Verified")
                                        } else {
                                            append(" • ${u.authProvider}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isVerifiedGoogle) TuboxEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!isVerifiedGoogle) {
                                Button(
                                    onClick = {
                                        activityContext?.let {
                                            vm.signInWithGoogleCredential(it, linkToCurrentMobileUser = true)
                                        }
                                    },
                                    enabled = !isSigningInWithGoogle && activityContext != null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("connect_google_account_btn")
                                ) {
                                    GoogleLogoBadge(size = 18.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isBn) "Google অ্যাকাউন্ট যুক্ত করুন" else "Connect Google Account",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { activityContext?.let { vm.signInWithGoogleCredential(it) } },
                                    enabled = !isSigningInWithGoogle && activityContext != null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("switch_google_account_btn")
                                ) {
                                    GoogleLogoBadge(size = 18.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isBn) "Google পরিবর্তন" else "Switch Google",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showDisconnectGoogleDialog = true },
                                    enabled = !isSigningInWithGoogle,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("disconnect_google_account_btn")
                                ) {
                                    Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isBn) "বিচ্ছিন্ন করুন" else "Disconnect",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                if (myChannel == null) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (isBn) "আলাদাভাবে চ্যানেল তৈরি করুন" else "Ready to Become a Creator?",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (isBn) {
                                    "সাধারণ অ্যাকাউন্ট দিয়ে আপনি ভিডিও দেখতে পারবেন। চ্যানেল পেজ, YOU DVD Studio, আপলোড, লাইক ও কমেন্টের জন্য আলাদাভাবে চ্যানেল তৈরি করুন।"
                                } else {
                                    "General accounts can watch videos freely. Create your channel separately to unlock Channel Page, YOU DVD Studio, uploads, likes, and comments."
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = onCreateChannel, modifier = Modifier.testTag("account_create_channel_btn")) {
                                Text(strings.createChannel)
                            }
                        }
                    }
                } else {
                    Button(onClick = onOpenMyChannel, modifier = Modifier.fillMaxWidth()) {
                        Text("${strings.myChannelTab}: ${myChannel!!.name}")
                    }
                }
            }

            if (u.isAdmin) {
                item {
                    Button(
                        onClick = onOpenAdminPanel,
                        modifier = Modifier.fillMaxWidth().testTag("open_admin_panel_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = TuboxViolet)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.adminPanel)
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { vm.signOut() },
                    modifier = Modifier.fillMaxWidth().testTag("sign_out_btn")
                ) {
                    Icon(Icons.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.signOut)
                }
            }

            if (showDisconnectGoogleDialog) {
                item {
                    AlertDialog(
                        onDismissRequest = { showDisconnectGoogleDialog = false },
                        title = {
                            Text(
                                text = if (isBn) "Google সংযোগ বিচ্ছিন্ন করবেন?" else "Disconnect Google Account?",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Text(
                                text = if (hasMobileFallback) {
                                    if (isBn) {
                                        "আপনার চ্যানেল, ভিডিও এবং সব ডেটা নিরাপদ থাকবে। সংযোগ বিচ্ছিন্ন করলে মোবাইল নম্বর দিয়ে সাইন-ইন সচল থাকবে।"
                                    } else {
                                        "Your channel, videos, and data will remain safe. You can continue signing in with your linked mobile number."
                                    }
                                } else {
                                    if (isBn) {
                                        "আপনার অ্যাকাউন্টে বিকল্প মোবাইল নম্বর যুক্ত নেই। চ্যানেল ও ডেটা সুরক্ষার জন্য Google সংযোগ বিচ্ছিন্ন করা যাবে না — চাইলে অন্য Google অ্যাকাউন্টে পরিবর্তন করুন।"
                                    } else {
                                        "No fallback mobile number is linked. To protect your channel and data, add a mobile number or switch Google account instead."
                                    }
                                }
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showDisconnectGoogleDialog = false
                                    vm.disconnectGoogleAccount()
                                },
                                enabled = hasMobileFallback
                            ) {
                                Text(if (isBn) "বিচ্ছিন্ন করুন" else "Disconnect")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDisconnectGoogleDialog = false }) {
                                Text(if (isBn) "বাতিল" else "Cancel")
                            }
                        }
                    )
                }
            }
        }

        if (showNoGoogleAccountDialog) {
            item {
                AlertDialog(
                    onDismissRequest = { vm.dismissNoGoogleAccountDialog() },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GoogleLogoBadge(size = 26.dp)
                            Text(
                                text = if (isBn) "Google অ্যাকাউন্ট যোগ বা তৈরি করুন" else "Add or Create Google Account",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isBn) {
                                    "এই ডিভাইসে এখনো কোনো Google অ্যাকাউন্ট সক্রিয় নেই। Google-এর অফিসিয়াল পেজে গিয়ে আপনার বিদ্যমান Gmail যোগ করুন অথবা নতুন একটি Google অ্যাকাউন্ট তৈরি করুন। শেষ করে YOU DVD-এ ফিরে এলে স্বয়ংক্রিয়ভাবে সাইন-ইন সম্পন্ন হবে।"
                                } else {
                                    "No Google account is signed in on this device. Open Google's official account screen to add an existing Gmail or create a new Google account. Return to YOU DVD when done to continue automatically."
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = { vm.launchAddGoogleAccountOnDevice(context) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("dialog_add_device_google_btn")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBn) "ডিভাইসে Google অ্যাকাউন্ট যোগ করুন" else "Add Google Account to Device")
                            }
                            OutlinedButton(
                                onClick = { vm.launchOfficialGoogleCreateWeb(context) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("dialog_create_google_web_btn")
                            ) {
                                GoogleLogoBadge(size = 18.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBn) "নতুন Google অ্যাকাউন্ট তৈরি করুন" else "Create New Google Account")
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { vm.dismissNoGoogleAccountDialog() }) {
                            Text(reg.closeButton)
                        }
                    }
                )
            }
        }

        if (showPinRecoveryDialog) {
            item {
                val detectedDial = remember(context, authGovernance.internationalCountryCodeEnabled) {
                    if (authGovernance.internationalCountryCodeEnabled) {
                        CountryDialCodeCatalog.detectDefaultEntry(context).dialCode
                    } else {
                        "+880"
                    }
                }
                var recoveryDialCode by remember(detectedDial) { mutableStateOf(detectedDial) }
                var recoveryPhone by remember { mutableStateOf(loginMobileNumber.filter { !it.isWhitespace() }) }
                var recoveryOtp by remember { mutableStateOf("") }
                var recoveryNewPin by remember { mutableStateOf("") }
                var recoveryConfirmPin by remember { mutableStateOf("") }
                var recoveryLocalError by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(mobileOtpUiState.autoDetectedCode) {
                    if (mobileOtpUiState.autoDetectedCode.length == 5) {
                        recoveryOtp = mobileOtpUiState.autoDetectedCode
                    }
                }

                AlertDialog(
                    onDismissRequest = { showPinRecoveryDialog = false },
                    title = {
                        Text(
                            text = reg.resetPinTitle,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = if (authGovernance.internationalCountryCodeEnabled) recoveryDialCode else "+880",
                                    onValueChange = {
                                        if (authGovernance.internationalCountryCodeEnabled) {
                                            recoveryDialCode = CountryDialCodeCatalog.sanitizeDialCodeInput(it)
                                        }
                                    },
                                    enabled = authGovernance.internationalCountryCodeEnabled,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .width(86.dp)
                                        .testTag("recovery_country_code_input")
                                )
                                OutlinedTextField(
                                    value = recoveryPhone,
                                    onValueChange = {
                                        recoveryPhone = it
                                        recoveryLocalError = null
                                    },
                                    label = { Text(reg.mobileNumberHint) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("recovery_phone_input")
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    recoveryLocalError = null
                                    vm.requestMobileOtp(
                                        countryDialCode = recoveryDialCode,
                                        mobileNumber = recoveryPhone,
                                        purpose = "RECOVERY"
                                    )
                                },
                                enabled = !mobileOtpUiState.isSendingOtp && mobileOtpUiState.resendCooldownSeconds <= 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("recovery_send_otp_btn")
                            ) {
                                Text(
                                    text = when {
                                        mobileOtpUiState.resendCooldownSeconds > 0 ->
                                            String.format(reg.resendCooldownFormat, mobileOtpUiState.resendCooldownSeconds)
                                        mobileOtpUiState.otpSent -> reg.resendOtpButton
                                        else -> reg.sendOtpButton
                                    }
                                )
                            }

                            OutlinedTextField(
                                value = recoveryOtp,
                                onValueChange = {
                                    recoveryOtp = it.filter { ch -> ch.isDigit() }.take(5)
                                    recoveryLocalError = null
                                },
                                label = { Text(reg.otpSectionTitle) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_otp_input")
                            )

                            OutlinedTextField(
                                value = recoveryNewPin,
                                onValueChange = {
                                    recoveryNewPin = it.filter { ch -> ch.isDigit() }.take(6)
                                    recoveryLocalError = null
                                },
                                label = { Text(reg.newPinHint) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_new_pin_input")
                            )

                            OutlinedTextField(
                                value = recoveryConfirmPin,
                                onValueChange = {
                                    recoveryConfirmPin = it.filter { ch -> ch.isDigit() }.take(6)
                                    recoveryLocalError = null
                                },
                                label = { Text(reg.confirmPinHint) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_confirm_pin_input")
                            )

                            val recStatus = recoveryLocalError ?: mobileOtpUiState.statusMessage
                            if (!recStatus.isNullOrBlank()) {
                                Text(
                                    text = recStatus,
                                    color = if (recoveryLocalError != null || mobileOtpUiState.isError) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        TuboxEmerald
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val pinCheck = PinSecurityHasher.validateNewNumericPin(recoveryNewPin, recoveryConfirmPin)
                                if (pinCheck != PinValidationError.NONE) {
                                    recoveryLocalError = if (pinCheck == PinValidationError.MISMATCH) reg.pinMismatchError else reg.pinLengthRuleError
                                } else if (recoveryOtp.length != 5) {
                                    recoveryLocalError = reg.otpMissingCodeError
                                } else {
                                    recoveryLocalError = null
                                    vm.recoverMobilePinWithOtp(
                                        countryDialCode = recoveryDialCode,
                                        mobileNumber = recoveryPhone,
                                        otpCode = recoveryOtp,
                                        newPinCode = recoveryNewPin,
                                        confirmPinCode = recoveryConfirmPin,
                                        onSuccess = { showPinRecoveryDialog = false }
                                    )
                                }
                            },
                            modifier = Modifier.testTag("recovery_submit_btn")
                        ) {
                            Text(reg.resetPinSubmitBtn)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showPinRecoveryDialog = false }) {
                            Text(reg.closeButton)
                        }
                    }
                )
            }
        }

        if (showLoginCountryPicker) {
            item {
                var query by remember { mutableStateOf("") }
                val filtered = remember(query) { CountryDialCodeCatalog.search(query) }
                AlertDialog(
                    onDismissRequest = { showLoginCountryPicker = false },
                    title = { Text(reg.selectCountryTitle, fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text(reg.searchCountryHint) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(filtered, key = { it.isoCode }) { entry: CountryDialCodeEntry ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                loginDialCode = entry.dialCode
                                                loginCountryIso = entry.isoCode
                                                showLoginCountryPicker = false
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${entry.flagEmoji} ${entry.localizedName(language.code)}", modifier = Modifier.weight(1f))
                                        Text(entry.dialCode, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showLoginCountryPicker = false }) { Text(reg.closeButton) }
                    }
                )
            }
        }

        if (savedVideos.isNotEmpty() || (config.downloadsEnabled && downloadedVideos.isNotEmpty())) {
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Saved & Downloaded Library", style = MaterialTheme.typography.titleLarge)
            }
        }

        if (savedVideos.isNotEmpty()) {
            item {
                Text("Saved Videos (${savedVideos.size})", style = MaterialTheme.typography.titleMedium, color = TuboxAmber)
            }
            items(savedVideos, key = { "saved_${it.id}" }) { sv ->
                val v = videoMap[sv.videoId]
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { if (v != null) onWatchVideo(v.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = TuboxAmber)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(v?.title ?: "Video ${sv.videoId}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(v?.category ?: "Saved", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.toggleSaveVideo(sv.videoId) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove saved video")
                        }
                    }
                }
            }
        }

        if (config.downloadsEnabled && downloadedVideos.isNotEmpty()) {
            item {
                Text("Downloaded Videos (${downloadedVideos.size})", style = MaterialTheme.typography.titleMedium, color = TuboxEmerald)
            }
            items(downloadedVideos, key = { "dl_${it.id}" }) { dl ->
                val v = videoMap[dl.videoId]
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onWatchVideo(dl.videoId) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DownloadDone, contentDescription = null, tint = TuboxEmerald)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(v?.title ?: "Video ${dl.videoId}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${dl.resolutionLabel} • Offline ready", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.removeDownload(dl.videoId) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete download", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings
) {
    val context = LocalContext.current
    val notifications by vm.myNotifications.collectAsStateWithLifecycle()

    var hasNotifPerm by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotifPerm = granted
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.notifications, style = MaterialTheme.typography.headlineMedium)
                if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    FilledTonalButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text("Enable Push")
                    }
                }
            }
        }

        if (notifications.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Filled.NotificationsNone,
                    title = "All Caught Up",
                    subtitle = "Monetization updates, payment confirmations, and platform announcements appear here."
                )
            }
        } else {
            items(notifications, key = { it.id }) { n ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.markNotificationRead(n.id) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (n.isRead) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(n.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                            if (!n.isRead) {
                                Text("UNREAD", style = MaterialTheme.typography.labelSmall, color = TuboxCrimson, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(n.title, style = MaterialTheme.typography.titleMedium)
                        Text(n.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private enum class SettingExpandableTab {
    LANGUAGE,
    PAGE_COLOR,
    RESOLUTION,
    THEME,
    TEXT_SIZE,
    BRIGHTNESS
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onOpenSettingSection: (YouTubeSettingSection) -> Unit = {},
    onOpenChannelVerification: () -> Unit = {}
) {
    val currentLanguage by vm.language.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val channelBgStyle by vm.channelBackgroundStyle.collectAsStateWithLifecycle()
    val videoRes by vm.videoResolution.collectAsStateWithLifecycle()
    val textScale by vm.textScale.collectAsStateWithLifecycle()
    val appBrightness by vm.appBrightness.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val isBn = currentLanguage == AppLanguage.BENGALI

    val enabledCodes = remember(config.enabledLanguagesCsv) {
        config.enabledLanguagesCsv.split(",").map { it.trim() }.toSet()
    }
    val availableLanguages = remember(enabledCodes) {
        AppLanguage.entries.filter { it.code in enabledCodes }
    }

    var activeTab by remember { mutableStateOf<SettingExpandableTab?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(strings.settings, style = MaterialTheme.typography.headlineMedium)
        }

        // 1. ভাষা পরিবর্তন (Single-line row -> opens Language tab)
        if (availableLanguages.isNotEmpty()) {
            item {
                SingleLineExpandableSettingCard(
                    icon = Icons.Filled.Language,
                    iconTint = TuboxCrimson,
                    title = strings.changeLanguage,
                    currentValue = currentLanguage.nativeName,
                    expanded = activeTab == SettingExpandableTab.LANGUAGE,
                    rowTestTag = "setting_language_row",
                    onToggle = {
                        activeTab = if (activeTab == SettingExpandableTab.LANGUAGE) null else SettingExpandableTab.LANGUAGE
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Arabic and Urdu automatically enable Right-to-Left (RTL) layout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        availableLanguages.forEach { lang ->
                            val selected = currentLanguage == lang
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        vm.setLanguage(lang)
                                        activeTab = null
                                    }
                                    .testTag("lang_option_${lang.code}"),
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = {
                                            vm.setLanguage(lang)
                                            activeTab = null
                                        }
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "${lang.nativeName} (${lang.englishName})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (lang.isRtl) {
                                        Text("RTL", style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. চ্যানেল পেজের রং (৭টি অপশন — আগের ৩টি + নতুন ৪টি)
        item {
            SingleLineExpandableSettingCard(
                icon = Icons.Filled.Palette,
                iconTint = TuboxAmber,
                title = strings.channelPageColor,
                currentValue = channelBgStyle.displayLabel(isBn),
                expanded = activeTab == SettingExpandableTab.PAGE_COLOR,
                rowTestTag = "setting_channel_bg_row",
                onToggle = {
                    activeTab = if (activeTab == SettingExpandableTab.PAGE_COLOR) null else SettingExpandableTab.PAGE_COLOR
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChannelBackgroundStyle.entries.forEach { style ->
                        val selected = channelBgStyle == style
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.setChannelBackgroundStyle(style)
                                    activeTab = null
                                }
                                .testTag("setting_channel_bg_${style.name.lowercase()}"),
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = {
                                        vm.setChannelBackgroundStyle(style)
                                        activeTab = null
                                    }
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(style.colorHex))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(style.displayLabel(isBn), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // 3. ভিডিও রেজুলেশন (Single-line row -> opens Video Resolution tab)
        item {
            SingleLineExpandableSettingCard(
                icon = Icons.Filled.Hd,
                iconTint = TuboxEmerald,
                title = strings.videoResolutionTitle,
                currentValue = videoRes.label,
                expanded = activeTab == SettingExpandableTab.RESOLUTION,
                rowTestTag = "setting_resolution_row",
                onToggle = {
                    activeTab = if (activeTab == SettingExpandableTab.RESOLUTION) null else SettingExpandableTab.RESOLUTION
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    VideoResolutionOption.entries.forEach { res ->
                        val selected = videoRes == res
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.setVideoResolution(res)
                                    activeTab = null
                                }
                                .testTag("setting_resolution_${res.name.lowercase()}"),
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = {
                                        vm.setVideoResolution(res)
                                        activeTab = null
                                    }
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(res.label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // 4. থিম কালার (৬টি থিম কালার)
        item {
            SingleLineExpandableSettingCard(
                icon = Icons.Filled.ColorLens,
                iconTint = TuboxViolet,
                title = strings.theme,
                currentValue = themeMode.displayLabel(isBn),
                expanded = activeTab == SettingExpandableTab.THEME,
                rowTestTag = "setting_theme_row",
                onToggle = {
                    activeTab = if (activeTab == SettingExpandableTab.THEME) null else SettingExpandableTab.THEME
                }
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = {
                                vm.setThemeMode(mode)
                                activeTab = null
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(mode.swatchHex))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                            },
                            label = { Text(mode.displayLabel(isBn)) },
                            modifier = Modifier.testTag("setting_theme_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 5. সম্পূর্ণ অ্যাপের লেখার আকার (ছোট / মাঝারি / বড়)
        item {
            SingleLineExpandableSettingCard(
                icon = Icons.Filled.FormatSize,
                iconTint = TuboxLiveCyan,
                title = strings.textSizeTitle,
                currentValue = textScale.displayLabel(isBn),
                expanded = activeTab == SettingExpandableTab.TEXT_SIZE,
                rowTestTag = "setting_text_size_row",
                onToggle = {
                    activeTab = if (activeTab == SettingExpandableTab.TEXT_SIZE) null else SettingExpandableTab.TEXT_SIZE
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "সম্পূর্ণ অ্যাপের সব লেখার আকার নির্বাচন করুন:" else "Choose text size for the entire app:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppTextScale.entries.forEach { scale ->
                            FilterChip(
                                selected = textScale == scale,
                                onClick = {
                                    vm.setTextScale(scale)
                                    activeTab = null
                                },
                                label = { Text(scale.displayLabel(isBn)) },
                                modifier = Modifier.testTag("setting_text_size_${scale.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // 6. অ্যাপের লাইট / ব্রাইটনেস কমানো-বাড়ানো
        item {
            val percent = (appBrightness * 100f).roundToInt()
            SingleLineExpandableSettingCard(
                icon = Icons.Filled.Brightness6,
                iconTint = TuboxAmber,
                title = strings.appBrightnessTitle,
                currentValue = "$percent%",
                expanded = activeTab == SettingExpandableTab.BRIGHTNESS,
                rowTestTag = "setting_brightness_row",
                onToggle = {
                    activeTab = if (activeTab == SettingExpandableTab.BRIGHTNESS) null else SettingExpandableTab.BRIGHTNESS
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = { vm.setAppBrightness((appBrightness - 0.1f).coerceIn(0.20f, 1.0f)) },
                            modifier = Modifier.testTag("brightness_decrease_btn")
                        ) {
                            Icon(
                                Icons.Filled.BrightnessLow,
                                contentDescription = if (isBn) "আলো কমান" else "Decrease brightness"
                            )
                        }
                        Slider(
                            value = appBrightness,
                            onValueChange = { vm.setAppBrightness(it) },
                            valueRange = 0.20f..1.00f,
                            modifier = Modifier.weight(1f).testTag("brightness_slider")
                        )
                        IconButton(
                            onClick = { vm.setAppBrightness((appBrightness + 0.1f).coerceIn(0.20f, 1.0f)) },
                            modifier = Modifier.testTag("brightness_increase_btn")
                        ) {
                            Icon(
                                Icons.Filled.BrightnessHigh,
                                contentDescription = if (isBn) "আলো বাড়ান" else "Increase brightness"
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBn) "বর্তমান ব্রাইটনেস: $percent%" else "Current brightness: $percent%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { vm.setAppBrightness(1.0f) },
                            modifier = Modifier.testTag("brightness_reset_btn")
                        ) {
                            Text(if (isBn) "১০০% করুন" else "Reset 100%")
                        }
                    }
                }
            }
        }

        // Face Verification Status (hidden when Owner turns Face Verification OFF)
        if (config.faceVerificationEnabled) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Face, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "ফেস ভেরিফিকেশন (ক্রিয়েটর নিরাপত্তা)" else "Face Verification (Creator Security)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            val statusText = when {
                                myChannel == null -> if (isBn) "চ্যানেল তৈরি করলে লাইভ সেলফি আবশ্যক হবে" else "Live selfie required when verifying a channel"
                                myChannel!!.isVerified -> if (isBn) "যাচাইকৃত (Verified)" else "Verified"
                                else -> if (isBn) "চ্যানেল ভেরিফিকেশনে সেলফি জমা দিন (${myChannel!!.verificationStatus.label})" else "Selfie required (${myChannel!!.verificationStatus.label})"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenChannelVerification,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("settings_face_verify_action_btn")
                        ) {
                            Text(if (myChannel == null) (if (isBn) "তৈরি" else "Create") else (if (isBn) "যাচাই" else "Verify"))
                        }
                    }
                }
            }
        }

        // Cloud Infrastructure Transparency Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Cloud & Production Infrastructure", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "• Active now: Room SQLite persistence, DataStore preferences, Media3 ExoPlayer, CameraX Live Preview, Photo Picker, and local NotificationChannel.\n" +
                            "• Production Cloud Expansion: Provision Firebase Auth (Google + Phone OTP), Cloud Firestore, Cloud Storage, FCM Push, Cloud Transcoder/CDN, and bKash/Nagad/SSLCommerz/Stripe webhooks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // All YouTube-style Settings Sections (filtered by Owner feature controls)
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isBn) "সব ইউটিউব-স্টাইল সেটিংস ও প্রাইভেসি" else "Account, History, Playback & Support",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        val visibleSections = YouTubeSettingSection.entries.filter {
            (it != YouTubeSettingSection.DOWNLOADS || config.downloadsEnabled) &&
                (it != YouTubeSettingSection.LIVE_CHAT || com.example.live.LiveFeatureGate.isAnyLiveEnabled(config))
        }
        items(visibleSections) { section ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenSettingSection(section) }
                    .testTag("settings_hub_item_${section.name.lowercase()}"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(iconForYouTubeSection(section), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(section.label(isBn), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SingleLineExpandableSettingCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    currentValue: String,
    expanded: Boolean,
    rowTestTag: String,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag(rowTestTag),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = currentValue,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                    HorizontalDivider(modifier = Modifier.padding(bottom = 10.dp))
                    content()
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onWatchVideo: (String) -> Unit,
    onOpenShortVideo: (String) -> Unit = onWatchVideo,
    onOpenLongVideos: () -> Unit = {},
    onOpenSignIn: () -> Unit = {}
) {
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val allVideos by vm.allVideos.collectAsStateWithLifecycle()
    val allChannels by vm.allChannels.collectAsStateWithLifecycle()
    val allPlaylists by vm.allPlaylists.collectAsStateWithLifecycle()
    val savedVideos by vm.mySavedVideos.collectAsStateWithLifecycle()
    val downloadedVideos by vm.myDownloadedVideos.collectAsStateWithLifecycle()
    val watchHistory by vm.myWatchHistory.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI

    val videoMap = remember(allVideos) { allVideos.associateBy { it.id } }
    val channelMap = remember(allChannels) { allChannels.associateBy { it.id } }

    var selectedFilter by remember { mutableStateOf(0) } // 0=All, 1=History, 2=Saved, 3=Downloads, 4=Playlists

    val historyVideos = remember(watchHistory, videoMap) {
        watchHistory
            .sortedByDescending { it.timestamp }
            .distinctBy { it.videoId }
            .mapNotNull { videoMap[it.videoId] }
    }
    val savedItems = remember(savedVideos, videoMap) {
        savedVideos
            .sortedByDescending { it.savedAt }
            .mapNotNull { sv -> videoMap[sv.videoId]?.let { sv to it } }
    }
    val downloadItems = remember(downloadedVideos, videoMap) {
        downloadedVideos
            .sortedByDescending { it.downloadedAt }
            .mapNotNull { dv -> videoMap[dv.videoId]?.let { dv to it } }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_screen_root"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "লাইব্রেরি" else "Library",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) "হিস্টোরি, সংরক্ষিত ভিডিও, ডাউনলোড ও প্লেলিস্ট" else "Watch history, saved videos, downloads & playlists",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onOpenLongVideos,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Filled.OndemandVideo, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.longVideos, maxLines = 1)
                }
            }
        }

        if (currentUser == null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = TuboxCrimson, modifier = Modifier.size(34.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "আপনার ব্যক্তিগত লাইব্রেরি সিঙ্ক করুন" else "Sync your personal Library",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isBn) "হিস্টোরি, সেভড ও ডাউনলোড দেখতে সাইন ইন করুন" else "Sign in to access saved videos, downloads, and watch history",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenSignIn,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(strings.signIn)
                        }
                    }
                }
            }
        }

        item {
            val filters = buildList {
                add(0 to if (isBn) "সব" else "All")
                add(1 to if (isBn) "হিস্টোরি (${historyVideos.size})" else "History (${historyVideos.size})")
                add(2 to if (isBn) "সংরক্ষিত (${savedItems.size})" else "Saved (${savedItems.size})")
                if (config.downloadsEnabled) {
                    add(3 to if (isBn) "ডাউনলোড (${downloadItems.size})" else "Downloads (${downloadItems.size})")
                }
                add(4 to if (isBn) "প্লেলিস্ট (${allPlaylists.size})" else "Playlists (${allPlaylists.size})")
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { (idx, label) ->
                    FilterChip(
                        selected = selectedFilter == idx,
                        onClick = { selectedFilter = idx },
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }

        if (selectedFilter == 0 || selectedFilter == 1) {
            item {
                Text(
                    text = if (isBn) "সম্প্রতি দেখা (History)" else "Watch History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (historyVideos.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.History,
                        title = if (isBn) "কোনো দেখার হিস্টোরি নেই" else "No Watch History",
                        subtitle = if (isBn) "আপনি যে ভিডিওগুলো দেখবেন সেগুলো এখানে দেখা যাবে।" else "Videos you watch will appear here."
                    )
                }
            } else {
                items(if (selectedFilter == 0) historyVideos.take(5) else historyVideos, key = { "lib_hist_${it.id}" }) { vid ->
                    LibraryVideoRowCard(
                        title = vid.title,
                        subtitle = "${channelMap[vid.channelId]?.name ?: "YOU DVD"} • ${vid.category}",
                        thumbnailUri = vid.thumbnailUri,
                        badgeText = if (vid.contentType == com.example.model.ContentType.SHORT) "Shorts" else "Video",
                        onClick = {
                            if (vid.contentType == com.example.model.ContentType.SHORT) onOpenShortVideo(vid.id)
                            else onWatchVideo(vid.id)
                        }
                    )
                }
            }
        }

        if (selectedFilter == 0 || selectedFilter == 2) {
            item {
                Text(
                    text = if (isBn) "সংরক্ষিত ভিডিও (Saved)" else "Saved Videos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (savedItems.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.BookmarkBorder,
                        title = if (isBn) "কোনো সংরক্ষিত ভিডিও নেই" else "No Saved Videos",
                        subtitle = if (isBn) "পরে দেখার জন্য ভিডিওতে Save চাপুন।" else "Tap Save on any video to keep it here."
                    )
                }
            } else {
                items(if (selectedFilter == 0) savedItems.take(5) else savedItems, key = { "lib_saved_${it.first.id}" }) { (_, vid) ->
                    LibraryVideoRowCard(
                        title = vid.title,
                        subtitle = "${channelMap[vid.channelId]?.name ?: "YOU DVD"} • ${vid.category}",
                        thumbnailUri = vid.thumbnailUri,
                        badgeText = if (isBn) "সংরক্ষিত" else "Saved",
                        onClick = {
                            if (vid.contentType == com.example.model.ContentType.SHORT) onOpenShortVideo(vid.id)
                            else onWatchVideo(vid.id)
                        }
                    )
                }
            }
        }

        if (config.downloadsEnabled && (selectedFilter == 0 || selectedFilter == 3)) {
            item {
                Text(
                    text = if (isBn) "অফলাইন ডাউনলোড" else "Offline Downloads",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (downloadItems.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.Download,
                        title = if (isBn) "কোনো ডাউনলোড নেই" else "No Downloads Yet",
                        subtitle = if (isBn) "অফলাইনে দেখার জন্য ভিডিও ডাউনলোড করুন।" else "Downloaded videos are listed here for offline access."
                    )
                }
            } else {
                items(if (selectedFilter == 0) downloadItems.take(5) else downloadItems, key = { "lib_dl_${it.first.id}" }) { (dl, vid) ->
                    LibraryVideoRowCard(
                        title = vid.title,
                        subtitle = "${channelMap[vid.channelId]?.name ?: "YOU DVD"} • ${dl.resolutionLabel}",
                        thumbnailUri = vid.thumbnailUri,
                        badgeText = dl.resolutionLabel,
                        onClick = { onWatchVideo(vid.id) }
                    )
                }
            }
        }

        if (selectedFilter == 0 || selectedFilter == 4) {
            item {
                Text(
                    text = if (isBn) "প্লেলিস্টসমূহ" else "Playlists",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (allPlaylists.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.PlaylistPlay,
                        title = if (isBn) "কোনো প্লেলিস্ট নেই" else "No Playlists",
                        subtitle = if (isBn) "চ্যানেল প্লেলিস্টগুলো এখানে দেখানো হবে।" else "Channel playlists appear here."
                    )
                }
            } else {
                items(if (selectedFilter == 0) allPlaylists.take(5) else allPlaylists, key = { "lib_pl_${it.id}" }) { pl ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(TuboxViolet.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.PlaylistPlay, contentDescription = null, tint = TuboxViolet)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    channelMap[pl.channelId]?.name ?: "YOU DVD",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryVideoRowCard(
    title: String,
    subtitle: String,
    thumbnailUri: String,
    badgeText: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF14182D))
            ) {
                if (thumbnailUri.isNotBlank()) {
                    coil.compose.AsyncImage(
                        model = thumbnailUri,
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Filled.PlayCircle,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.align(Alignment.Center).size(26.dp)
                    )
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
