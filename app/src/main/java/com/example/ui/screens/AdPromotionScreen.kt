package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.AdPromotionLocalizedStrings
import com.example.localization.TuboxUiStrings
import com.example.model.*
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun AdPromotionScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onBack: () -> Unit = {},
    initialTab: Int = 0
) {
    BackHandler(onBack = onBack)

    val language by vm.language.collectAsStateWithLifecycle()
    val adStrings = remember(language) { AdPromotionLocalizedStrings.forLanguage(language) }
    val adConfig by vm.adPlatformConfig.collectAsStateWithLifecycle()
    val enabledPackages by vm.enabledAdPackages.collectAsStateWithLifecycle()
    val allAdTypes by vm.allAdTypeConfigs.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val myCampaigns by vm.myAdCampaigns.collectAsStateWithLifecycle()
    val myDailyMetrics by vm.myAdDailyMetrics.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var selectedPackageId by remember { mutableStateOf("") }
    var reportPeriod by remember { mutableStateOf(AdReportPeriod.MONTHLY) }
    var page2ValidationError by remember { mutableStateOf<String?>(null) }
    var page3SubmitError by remember { mutableStateOf<String?>(null) }

    val enabledTypes = remember(allAdTypes) {
        allAdTypes.filter { it.isEnabled }
    }
    val lockedPackage = remember(enabledPackages, selectedPackageId) {
        enabledPackages.firstOrNull { it.id == selectedPackageId }
    }

    val durationOptions = remember(adConfig.durationOptionsCsv) {
        vm.repository.adEngine.parseIntCsv(adConfig.durationOptionsCsv).ifEmpty { listOf(5, 15, 30, 60) }
    }
    val dailyHoursOptions = remember(adConfig.dailyHoursOptionsCsv) {
        vm.repository.adEngine.parseIntCsv(adConfig.dailyHoursOptionsCsv).ifEmpty { listOf(1, 3, 6, 12, 24) }
    }
    val campaignDaysOptions = remember(adConfig.campaignDaysOptionsCsv) {
        vm.repository.adEngine.parseIntCsv(adConfig.campaignDaysOptionsCsv).ifEmpty { listOf(3, 7, 15, 30, 90) }
    }
    val enabledCountries = remember(adConfig.enabledCountriesCsv) {
        AdCountryOption.parseCsv(adConfig.enabledCountriesCsv).ifEmpty { listOf(AdCountryOption.BD) }
    }
    val customCountries = remember(adConfig.customCountriesCsv) {
        adConfig.customCountriesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }
    val enabledCurrencies = remember(adConfig.enabledCurrenciesCsv) {
        val codes = adConfig.enabledCurrenciesCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
        AdCurrencyOption.entries.filter { it.code in codes }.ifEmpty { listOf(AdCurrencyOption.BDT, AdCurrencyOption.USD) }
    }
    val enabledBdMethods = remember(adConfig.bdEnabledMethodsCsv) {
        val set = adConfig.bdEnabledMethodsCsv.split(",").map { it.trim().uppercase() }.toSet()
        AdBangladeshPaymentMethod.entries.filter { it.code in set }
    }
    val enabledIntlMethods = remember(adConfig.intlEnabledMethodsCsv) {
        AdInternationalPaymentMethod.parseEnabledCsv(adConfig.intlEnabledMethodsCsv)
    }

    var entityType by remember { mutableStateOf(AdEntityType.COMPANY) }
    var selectedCountry by remember(enabledCountries) { mutableStateOf(enabledCountries.firstOrNull() ?: AdCountryOption.BD) }
    var customCountryLabel by remember { mutableStateOf("") }
    var companyName by remember { mutableStateOf("") }
    var contactName by remember(currentUser?.displayName) { mutableStateOf(currentUser?.displayName.orEmpty()) }
    var regNumber by remember { mutableStateOf("") }
    var stateProvince by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var postalCode by remember { mutableStateOf("") }
    var fullAddress by remember { mutableStateOf("") }
    var phoneCountryCode by remember { mutableStateOf(AdCountryOption.BD.phoneCode) }
    var phoneNumber by remember(currentUser?.phoneNumber) { mutableStateOf(currentUser?.phoneNumber.orEmpty()) }
    var email by remember(currentUser?.email) { mutableStateOf(currentUser?.email.orEmpty()) }

    var selectedAdTypeCode by remember {
        mutableStateOf(AdTypeOption.SKIPPABLE_VIDEO.code)
    }
    LaunchedEffect(enabledTypes) {
        if (enabledTypes.isNotEmpty() && enabledTypes.none { it.code.equals(selectedAdTypeCode, ignoreCase = true) }) {
            selectedAdTypeCode = enabledTypes.firstOrNull { it.code.equals(AdTypeOption.SKIPPABLE_VIDEO.code, ignoreCase = true) }?.code
                ?: enabledTypes.firstOrNull { it.isSkippable }?.code
                ?: enabledTypes.first().code
        }
    }
    var adVideoUri by remember { mutableStateOf("") }
    var adVideoTitle by remember { mutableStateOf("") }
    var preferredStartDate by remember { mutableStateOf("") }
    var showVideoPreview by remember { mutableStateOf(false) }

    var selectedDuration by remember(durationOptions) { mutableIntStateOf(durationOptions.first()) }
    var selectedDailyHours by remember(dailyHoursOptions) { mutableIntStateOf(dailyHoursOptions.first()) }
    var selectedCampaignDays by remember(campaignDaysOptions) { mutableIntStateOf(campaignDaysOptions.first()) }

    val availablePlacements = remember(adConfig) {
        buildList {
            if (adConfig.allowChannelSpecificPlacement) add(AdPlacementMode.SPECIFIC_CHANNEL)
            if (adConfig.allowCustomChannelNamePlacement) add(AdPlacementMode.CUSTOM_CHANNEL_NAME)
            if (adConfig.allowOwnerAutoPlacement) add(AdPlacementMode.OWNER_RECOMMENDED)
        }.ifEmpty { listOf(AdPlacementMode.OWNER_RECOMMENDED) }
    }
    var hasUserPickedPlacement by remember { mutableStateOf(false) }
    var placementMode by remember(availablePlacements) {
        mutableStateOf(
            if (channels.isEmpty() && AdPlacementMode.OWNER_RECOMMENDED in availablePlacements) {
                AdPlacementMode.OWNER_RECOMMENDED
            } else {
                availablePlacements.first()
            }
        )
    }
    var selectedChannelId by remember { mutableStateOf(channels.firstOrNull()?.id.orEmpty()) }
    var customChannelName by remember { mutableStateOf("") }

    LaunchedEffect(channels, availablePlacements) {
        if (channels.isNotEmpty() && selectedChannelId.isBlank()) {
            selectedChannelId = channels.first().id
        }
        if (!hasUserPickedPlacement) {
            placementMode = if (channels.isEmpty() && AdPlacementMode.OWNER_RECOMMENDED in availablePlacements) {
                AdPlacementMode.OWNER_RECOMMENDED
            } else {
                availablePlacements.first()
            }
        }
    }

    var selectedCountryCodes by remember(enabledCountries) {
        mutableStateOf(listOfNotNull(enabledCountries.firstOrNull()?.code))
    }
    var specialPackage by remember { mutableStateOf(AdSpecialPackage.NONE) }

    var selectedCurrency by remember(enabledCurrencies) {
        mutableStateOf(enabledCurrencies.firstOrNull() ?: AdCurrencyOption.BDT)
    }
    var paymentRegion by remember { mutableStateOf(AdPaymentRegion.BANGLADESH) }
    var selectedPaymentMethodCode by remember(paymentRegion, enabledBdMethods, enabledIntlMethods) {
        mutableStateOf(
            if (paymentRegion == AdPaymentRegion.BANGLADESH) {
                enabledBdMethods.firstOrNull()?.code.orEmpty()
            } else {
                enabledIntlMethods.firstOrNull()?.code.orEmpty()
            }
        )
    }
    var paymentTxnRef by remember { mutableStateOf("") }
    var paymentProofUri by remember { mutableStateOf("") }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) adVideoUri = uri.toString()
    }
    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) adVideoUri = uri.toString()
    }
    val proofPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) paymentProofUri = uri.toString()
    }

    val effectiveTypeCode = lockedPackage?.adTypeCode ?: selectedAdTypeCode
    val isBannerAd = effectiveTypeCode.equals(AdTypeOption.HOME_BANNER.code, ignoreCase = true)

    val pricing = remember(
        adConfig,
        selectedDuration,
        selectedDailyHours,
        selectedCampaignDays,
        selectedCountryCodes,
        specialPackage
    ) {
        vm.repository.calculateAdPricing(
            config = adConfig,
            durationSeconds = selectedDuration,
            dailyHours = selectedDailyHours,
            campaignDays = selectedCampaignDays,
            countryCodes = selectedCountryCodes,
            specialPackage = specialPackage
        )
    }
    val dashboardSummary = remember(myCampaigns, myDailyMetrics, reportPeriod) {
        vm.repository.adEngine.buildAdvertiserDashboardSummary(myCampaigns, myDailyMetrics, reportPeriod)
    }
    val paymentAccountDetails = remember(adConfig, paymentRegion, selectedPaymentMethodCode) {
        vm.repository.adEngine.getPaymentAccountDetails(adConfig, paymentRegion, selectedPaymentMethodCode)
    }

    fun selectBuiltInCountry(c: AdCountryOption) {
        selectedCountry = c
        customCountryLabel = ""
        phoneCountryCode = c.phoneCode
        if (c.code !in selectedCountryCodes) {
            selectedCountryCodes = listOf(c.code)
        }
        val mappedCurr = AdCurrencyOption.fromCode(c.defaultCurrencyCode)
        if (mappedCurr in enabledCurrencies) selectedCurrency = mappedCurr
        paymentRegion = if (c == AdCountryOption.BD) AdPaymentRegion.BANGLADESH else AdPaymentRegion.INTERNATIONAL
        selectedPaymentMethodCode = if (paymentRegion == AdPaymentRegion.BANGLADESH) {
            enabledBdMethods.firstOrNull()?.code.orEmpty()
        } else {
            enabledIntlMethods.firstOrNull()?.code.orEmpty()
        }
    }

    fun selectCustomCountry(customC: String) {
        customCountryLabel = customC
        selectedCountry = AdCountryOption.OTHER
        phoneCountryCode = "+"
        paymentRegion = AdPaymentRegion.INTERNATIONAL
        selectedPaymentMethodCode = enabledIntlMethods.firstOrNull()?.code.orEmpty()
    }

    fun validateAdvertiserFields(): String? {
        if (entityType == AdEntityType.COMPANY && companyName.trim().isBlank()) {
            return adStrings.missingCompanyError
        }
        if (contactName.trim().isBlank()) return adStrings.missingNameError
        if (phoneNumber.trim().length < 6) return adStrings.invalidMobileError
        if (!email.trim().contains("@")) return adStrings.invalidEmailError
        return null
    }

    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AdsCenterPalette.PageLavenderBg)
                .testTag("ad_promotion_screen")
        ) {
            AdsCenterCosmicHeaderAndTabs(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                onBack = onBack,
                adStrings = adStrings,
                campaignCount = myCampaigns.size
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedTab) {
                    0 -> AdsCenterAdvertisePage(
                        language = language,
                        adStrings = adStrings,
                        durationOptions = durationOptions,
                        dailyHoursOptions = dailyHoursOptions,
                        campaignDaysOptions = campaignDaysOptions,
                        selectedDuration = selectedDuration,
                        onSelectDuration = { selectedDuration = it },
                        selectedDailyHours = selectedDailyHours,
                        onSelectDailyHours = { selectedDailyHours = it },
                        selectedCampaignDays = selectedCampaignDays,
                        onSelectCampaignDays = { selectedCampaignDays = it },
                        availablePlacements = availablePlacements,
                        placementMode = placementMode,
                        onSelectPlacementMode = {
                            hasUserPickedPlacement = true
                            placementMode = it
                        },
                        channels = channels,
                        selectedChannelId = selectedChannelId,
                        onSelectChannelId = { selectedChannelId = it },
                        customChannelName = customChannelName,
                        onCustomChannelNameChange = { customChannelName = it },
                        enabledCountries = enabledCountries,
                        selectedCountryCodes = selectedCountryCodes,
                        onToggleTargetCountry = { code ->
                            selectedCountryCodes = if (code in selectedCountryCodes) {
                                if (selectedCountryCodes.size > 1) selectedCountryCodes - code else selectedCountryCodes
                            } else {
                                selectedCountryCodes + code
                            }
                        },
                        specialPackage = specialPackage,
                        onSelectSpecialPackage = { specialPackage = it },
                        enabledCurrencies = enabledCurrencies,
                        selectedCurrency = selectedCurrency,
                        onSelectCurrency = { selectedCurrency = it },
                        enabledPackages = enabledPackages,
                        selectedPackageId = selectedPackageId,
                        lockedPackage = lockedPackage,
                        onSelectPackage = { pkg ->
                            selectedPackageId = pkg.id
                            selectedAdTypeCode = pkg.adTypeCode
                            selectedDuration = pkg.durationSeconds
                            selectedCampaignDays = pkg.campaignDays
                            selectedTab = 1
                        },
                        onClearPackage = { selectedPackageId = "" },
                        pricing = pricing,
                        onApplyNowClick = { selectedTab = 1 }
                    )

                    1 -> AdsCenterAdvertiserPage(
                        language = language,
                        adStrings = adStrings,
                        entityType = entityType,
                        onSelectEntityType = {
                            entityType = it
                            page2ValidationError = null
                        },
                        enabledCountries = enabledCountries,
                        customCountries = customCountries,
                        selectedCountry = selectedCountry,
                        customCountryLabel = customCountryLabel,
                        onSelectBuiltInCountry = ::selectBuiltInCountry,
                        onSelectCustomCountry = ::selectCustomCountry,
                        companyName = companyName,
                        onCompanyNameChange = {
                            companyName = it
                            page2ValidationError = null
                        },
                        regNumber = regNumber,
                        onRegNumberChange = { regNumber = it },
                        contactName = contactName,
                        onContactNameChange = {
                            contactName = it
                            page2ValidationError = null
                        },
                        stateProvince = stateProvince,
                        onStateProvinceChange = { stateProvince = it },
                        postalCode = postalCode,
                        onPostalCodeChange = { postalCode = it },
                        city = city,
                        onCityChange = { city = it },
                        fullAddress = fullAddress,
                        onFullAddressChange = { fullAddress = it },
                        phoneCountryCode = phoneCountryCode,
                        onPhoneCountryCodeChange = { phoneCountryCode = it },
                        phoneNumber = phoneNumber,
                        onPhoneNumberChange = {
                            phoneNumber = it
                            page2ValidationError = null
                        },
                        email = email,
                        onEmailChange = {
                            email = it
                            page2ValidationError = null
                        },
                        validationError = page2ValidationError,
                        onCompleteRegistrationClick = {
                            val err = validateAdvertiserFields()
                            if (err != null) {
                                page2ValidationError = err
                            } else {
                                page2ValidationError = null
                                selectedTab = 2
                            }
                        }
                    )

                    else -> AdsCenterUploadPromotePage(
                        language = language,
                        adStrings = adStrings,
                        adConfig = adConfig,
                        lockedPackage = lockedPackage,
                        onClearPackage = { selectedPackageId = "" },
                        enabledTypes = enabledTypes,
                        selectedAdTypeCode = selectedAdTypeCode,
                        onSelectAdType = { t ->
                            selectedAdTypeCode = t.code
                            if (t.defaultDurationSec in durationOptions) {
                                selectedDuration = t.defaultDurationSec
                            }
                        },
                        isBannerAd = isBannerAd,
                        onPickMediaClick = {
                            if (isBannerAd) {
                                bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } else {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            }
                        },
                        adVideoUri = adVideoUri,
                        onAdVideoUriChange = {
                            adVideoUri = it
                            page3SubmitError = null
                        },
                        adVideoTitle = adVideoTitle,
                        onAdVideoTitleChange = {
                            adVideoTitle = it
                            page3SubmitError = null
                        },
                        preferredStartDate = preferredStartDate,
                        onPreferredStartDateChange = { preferredStartDate = it },
                        durationOptions = durationOptions,
                        selectedDuration = selectedDuration,
                        onSelectDuration = { selectedDuration = it },
                        showVideoPreview = showVideoPreview,
                        onToggleVideoPreview = { showVideoPreview = !showVideoPreview },
                        enabledCurrencies = enabledCurrencies,
                        selectedCurrency = selectedCurrency,
                        onSelectCurrency = { selectedCurrency = it },
                        paymentRegion = paymentRegion,
                        onSelectPaymentRegion = { region ->
                            paymentRegion = region
                            selectedPaymentMethodCode = if (region == AdPaymentRegion.BANGLADESH) {
                                enabledBdMethods.firstOrNull()?.code.orEmpty()
                            } else {
                                enabledIntlMethods.firstOrNull()?.code.orEmpty()
                            }
                        },
                        enabledBdMethods = enabledBdMethods,
                        enabledIntlMethods = enabledIntlMethods,
                        selectedPaymentMethodCode = selectedPaymentMethodCode,
                        onSelectPaymentMethodCode = {
                            selectedPaymentMethodCode = it
                            page3SubmitError = null
                        },
                        paymentAccountDetails = paymentAccountDetails,
                        payableBdt = lockedPackage?.priceBdt ?: pricing.totalBdt,
                        paymentTxnRef = paymentTxnRef,
                        onPaymentTxnRefChange = { paymentTxnRef = it },
                        onPickPaymentProofClick = {
                            proofPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        paymentProofUri = paymentProofUri,
                        onPaymentProofUriChange = { paymentProofUri = it },
                        submitValidationError = page3SubmitError,
                        onSubmitClick = {
                            val advErr = validateAdvertiserFields()
                            val activeTypeObj = enabledTypes.firstOrNull { it.code.equals(effectiveTypeCode, ignoreCase = true) }
                            val willBeSkippable = lockedPackage?.isSkippable ?: activeTypeObj?.isSkippable ?: true
                            val requestedDuration = lockedPackage?.durationSeconds ?: selectedDuration
                            val maxNonSkipSec = adConfig.nonSkippableMaxSeconds.coerceAtLeast(5)
                            val mediaErr = when {
                                placementMode == AdPlacementMode.SPECIFIC_CHANNEL && selectedChannelId.isBlank() -> adStrings.selectChannelHint
                                placementMode == AdPlacementMode.CUSTOM_CHANNEL_NAME && customChannelName.isBlank() -> adStrings.writeChannelNameLabel
                                adVideoUri.isBlank() -> adStrings.missingMediaError
                                adVideoTitle.isBlank() -> adStrings.missingTitleError
                                selectedPaymentMethodCode.isBlank() -> adStrings.missingPaymentMethodError
                                !willBeSkippable && requestedDuration > maxNonSkipSec ->
                                    "${activeTypeObj?.nameBn ?: activeTypeObj?.nameEn ?: effectiveTypeCode}: max ${maxNonSkipSec}s"
                                else -> null
                            }
                            if (advErr != null) {
                                page2ValidationError = advErr
                                page3SubmitError = advErr
                                selectedTab = 1
                            } else if (mediaErr != null) {
                                page3SubmitError = mediaErr
                            } else {
                                page3SubmitError = null
                                val countryTag = if (customCountryLabel.isNotBlank()) customCountryLabel else selectedCountry.code
                                vm.submitAdCampaign(
                                    companyName = companyName,
                                    contactPersonName = contactName,
                                    phoneNumber = phoneNumber,
                                    email = email,
                                    adVideoUri = adVideoUri,
                                    adVideoTitle = adVideoTitle,
                                    durationSeconds = lockedPackage?.durationSeconds ?: selectedDuration,
                                    dailyDisplayHours = selectedDailyHours,
                                    campaignDays = lockedPackage?.campaignDays ?: selectedCampaignDays,
                                    placementMode = placementMode,
                                    targetChannelId = if (placementMode == AdPlacementMode.SPECIFIC_CHANNEL) selectedChannelId else "",
                                    targetChannelName = if (placementMode == AdPlacementMode.CUSTOM_CHANNEL_NAME) customChannelName else "",
                                    targetCountries = selectedCountryCodes,
                                    specialPackage = specialPackage,
                                    paymentRegion = paymentRegion,
                                    paymentMethodCode = selectedPaymentMethodCode,
                                    paymentTransactionRef = paymentTxnRef,
                                    entityType = entityType,
                                    selectedCountryCode = countryTag,
                                    stateProvince = stateProvince,
                                    city = city,
                                    postalCode = postalCode,
                                    fullAddress = fullAddress,
                                    phoneCountryCode = phoneCountryCode,
                                    companyRegNumber = regNumber,
                                    packageId = selectedPackageId,
                                    adTypeCode = effectiveTypeCode,
                                    adFileType = if (isBannerAd) "BANNER" else "VIDEO",
                                    preferredStartDate = preferredStartDate,
                                    paymentCurrencyCode = selectedCurrency.code,
                                    paymentProofUri = paymentProofUri,
                                    onSubmitted = {
                                        companyName = ""
                                        regNumber = ""
                                        adVideoUri = ""
                                        adVideoTitle = ""
                                        paymentTxnRef = ""
                                        paymentProofUri = ""
                                    }
                                )
                            }
                        },
                        myCampaigns = myCampaigns,
                        dashboardSummary = dashboardSummary,
                        reportPeriod = reportPeriod,
                        onSelectReportPeriod = { reportPeriod = it },
                        onResubmitCampaign = { id, uri, txn -> vm.resubmitAdRevision(id, uri, txn) }
                    )
                }
            }

            AdsCenterBottomWaveFooter()
        }
    }
}
