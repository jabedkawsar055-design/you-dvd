package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.GeoCountryEntity
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.model.ChannelVerificationStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import com.example.util.FaceAndIdVerificationAnalyzer
import com.example.util.GeoAddressCatalog
import java.io.File

private fun createTempNidPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "nid_photos").apply { mkdirs() }
    val file = File(dir, "nid_capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

@Composable
fun ChannelSettingsVerificationScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onCreateChannel: () -> Unit,
    onOpenChannelPage: () -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenPaymentSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val existingVerification by vm.myChannelVerification.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val controls by vm.channelVerificationControls.collectAsStateWithLifecycle()
    val roomCountries by vm.geoCountries.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI

    if (currentUser == null) {
        EmptyStateView(
            icon = Icons.Filled.Person,
            title = if (isBn) "সাইন ইন প্রয়োজন" else "Sign In Required",
            subtitle = if (isBn) {
                "চ্যানেল সেটিংস ও ভেরিফিকেশন ফর্ম পূরণ করতে আগে সাইন ইন করুন।"
            } else {
                "Please sign in first to access My Channel Settings and submit your Channel Verification form."
            },
            actionLabel = strings.signIn,
            onAction = onOpenSignIn
        )
        return
    }

    val channel = myChannel
    if (channel == null) {
        EmptyStateView(
            icon = Icons.Filled.Tv,
            title = if (isBn) "এখনও কোনো চ্যানেল নেই" else "No Channel Created Yet",
            subtitle = if (isBn) {
                "চ্যানেল ভেরিফিকেশন ও সেটিংস ব্যবহার করতে প্রথমে একটি চ্যানেল তৈরি করুন।"
            } else {
                "Create a Creator or Business channel first to configure My Channel Settings and verify your identity."
            },
            actionLabel = strings.createChannel,
            onAction = onCreateChannel
        )
        return
    }

    val fallbackCountries = remember { GeoAddressCatalog.toRoomCountryEntities() }
    val allGeoCountries = remember(roomCountries) { roomCountries.ifEmpty { fallbackCountries } }

    var selectedCountryIso by remember(channel.id, existingVerification) {
        val savedCode = existingVerification?.countryCode?.takeIf { it.isNotBlank() }
        val resolved = savedCode ?: GeoAddressCatalog.findCountry(
            existingVerification?.countryName ?: channel.location
        ).isoCode
        mutableStateOf(resolved)
    }
    val selectedCountry: GeoCountryEntity = remember(allGeoCountries, selectedCountryIso) {
        allGeoCountries.firstOrNull { it.isoCode.equals(selectedCountryIso, ignoreCase = true) }
            ?: allGeoCountries.first()
    }

    val availableCategories = remember(config.enabledCategoriesCsv) {
        config.enabledCategoriesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            .ifEmpty { listOf("Entertainment") }
    }

    // Channel & Section 1 state
    var channelName by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.channelName ?: channel.name)
    }
    var channelPhone by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.mobileNumber?.ifBlank { channel.phone } ?: channel.phone.ifBlank { "${selectedCountry.dialCode} " })
    }
    var channelEmail by remember(channel.id, existingVerification, currentUser?.email) {
        val fallbackEmail = channel.email.ifBlank { currentUser?.email.orEmpty() }
        mutableStateOf(existingVerification?.emailAddress?.ifBlank { fallbackEmail } ?: fallbackEmail)
    }
    var alternatePhone by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.alternatePhone.orEmpty())
    }
    var channelCategory by remember(channel.id, availableCategories) {
        mutableStateOf(channel.category.takeIf { it in availableCategories } ?: availableCategories.first())
    }
    var channelDescription by remember(channel.id) {
        mutableStateOf(channel.description)
    }
    var ownerFullName by remember(currentUser?.id, existingVerification) {
        mutableStateOf(existingVerification?.ownerFullName ?: currentUser?.displayName.orEmpty())
    }
    var dateOfBirth by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.dateOfBirth.orEmpty())
    }
    var nationality by remember(channel.id, existingVerification) {
        mutableStateOf(
            existingVerification?.nationality?.ifBlank {
                if (isBn) selectedCountry.nationalityBn else selectedCountry.nationalityEn
            } ?: if (isBn) selectedCountry.nationalityBn else selectedCountry.nationalityEn
        )
    }
    var gender by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.gender.orEmpty())
    }

    // Section 2 state (Gov Docs + Face checks)
    var documentType by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.documentType?.ifBlank { "NID" } ?: "NID")
    }
    var nidCardNumber by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.nidCardNumber?.ifBlank { channel.nidNumber } ?: channel.nidNumber)
    }
    var passportOrAltIdNumber by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.passportOrAltIdNumber.orEmpty())
    }
    var documentExpiryDate by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.documentExpiryDate.orEmpty())
    }
    var nidFrontImageUri by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.nidFrontImageUri?.ifBlank { channel.nidFrontImageUri } ?: channel.nidFrontImageUri)
    }
    var nidBackImageUri by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.nidBackImageUri?.ifBlank { channel.nidBackImageUri } ?: channel.nidBackImageUri)
    }
    var passportOrAltIdImageUri by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.passportOrAltIdImageUri.orEmpty())
    }
    var selfieImageUri by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.selfieImageUri?.ifBlank { channel.selfieImageUri } ?: channel.selfieImageUri)
    }
    var liveFaceVerified by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.liveFaceVerified ?: false)
    }
    var faceMatchVerified by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.faceMatchVerified ?: false)
    }
    var faceMatchScorePercent by remember(channel.id, existingVerification) {
        mutableIntStateOf(existingVerification?.faceMatchScorePercent ?: 0)
    }
    var faceSummaryText by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.liveFaceNote.orEmpty())
    }

    // Section 3 state (Country-based Cascading Address)
    var divisionOrState by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.divisionOrState.orEmpty())
    }
    var districtOrCity by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.districtOrCity.orEmpty())
    }
    var thanaOrLocalArea by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.thanaOrLocalArea.orEmpty())
    }
    var postOffice by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.postOffice.orEmpty())
    }
    var postalCode by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.postalCode.orEmpty())
    }
    var villageStreetAddress by remember(channel.id, existingVerification) {
        mutableStateOf(
            existingVerification?.villageStreetAddress?.ifBlank {
                existingVerification?.thanaPostVillage.orEmpty()
            } ?: ""
        )
    }
    var fullBiodata by remember(existingVerification) {
        mutableStateOf(existingVerification?.fullBiodata.orEmpty())
    }

    // Section 4 mandatory consents
    var consentOwnId by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.consentSubmitOwnId ?: false)
    }
    var consentVerifyIdentity by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.consentVerifyIdentity ?: false)
    }
    var consentSecureStorage by remember(channel.id, existingVerification) {
        mutableStateOf(existingVerification?.consentSecureStorage ?: false)
    }

    var activeVerifySlot by remember { mutableStateOf("FRONT") } // FRONT, BACK, ALT_ID, SELFIE
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun assignVerifySlot(uri: String) {
        when (activeVerifySlot) {
            "BACK" -> nidBackImageUri = uri
            "ALT_ID" -> passportOrAltIdImageUri = uri
            "SELFIE" -> {
                selfieImageUri = uri
                val check = FaceAndIdVerificationAnalyzer.verifyLiveSelfieAndIdMatch(
                    context = context,
                    selfieUri = uri,
                    idFrontUri = nidFrontImageUri.ifBlank { passportOrAltIdImageUri },
                    isLiveCaptureConfirmed = true
                )
                liveFaceVerified = check.liveFacePassed
                faceMatchVerified = check.faceMatchPassed
                faceMatchScorePercent = check.matchScorePercent
                faceSummaryText = if (isBn) check.summaryBn else check.summaryEn
            }
            else -> nidFrontImageUri = uri
        }
    }

    val takeNidPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            pendingCameraUri?.let { assignVerifySlot(it.toString()) }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = createTempNidPhotoUri(context)
            pendingCameraUri = uri
            takeNidPhotoLauncher.launch(uri)
        }
    }

    val nidGalleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { assignVerifySlot(it.toString()) }
    }

    fun launchCameraForSlot(slot: String) {
        activeVerifySlot = slot
        val hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCameraPermission) {
            val uri = createTempNidPhotoUri(context)
            pendingCameraUri = uri
            takeNidPhotoLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchGalleryForSlot(slot: String) {
        activeVerifySlot = slot
        nidGalleryPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("channel_verification_form"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.myChannel,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) {
                            "চ্যানেল ভেরিফিকেশন, দেশভিত্তিক ঠিকানা ও মালিকানা যাচাইকরণ ফর্ম"
                        } else {
                            "Channel Verification, Country-Based Address & Identity Settings"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                VerificationStatusProgressCard(
                    channel = channel,
                    existingVerification = existingVerification,
                    controls = controls,
                    isBn = isBn,
                    onOpenChannelPage = onOpenChannelPage,
                    onRequestCorrection = { note -> vm.requestVerificationCorrection(note) },
                    onEraseSensitiveData = { vm.eraseSensitiveVerificationData(channel.id) }
                )
            }

            // Payment card preserved untouched
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = TuboxEmerald.copy(alpha = 0.10f)),
                    border = BorderStroke(1.dp, TuboxEmerald.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = null,
                            tint = TuboxEmerald,
                            modifier = Modifier.size(32.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "YOU DVD Creator Payment",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "রিয়েল আয়, মাসিক পেমেন্ট শিডিউল, পেমেন্ট অ্যাকাউন্ট (বাংলাদেশ ও আন্তর্জাতিক), পেমেন্ট ইতিহাস ও অভিযোগ।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenPaymentSettings,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("channel_payment_settings_btn")
                        ) {
                            Text("খুলুন")
                        }
                    }
                }
            }

            // Complete 4-Section Verification Form Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (isBn) "চ্যানেল ভেরিফিকেশন" else "Channel Verification",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Section 1: Personal Identity
                        VerificationIdentityFieldsSection(
                            controls = controls,
                            selectedCountry = selectedCountry,
                            channelName = channelName,
                            onChannelNameChange = { channelName = it },
                            ownerFullName = ownerFullName,
                            onOwnerFullNameChange = { ownerFullName = it },
                            dateOfBirth = dateOfBirth,
                            onDateOfBirthChange = { dateOfBirth = it },
                            nationality = nationality,
                            onNationalityChange = { nationality = it },
                            gender = gender,
                            onGenderChange = { gender = it },
                            phone = channelPhone,
                            onPhoneChange = { channelPhone = it },
                            email = channelEmail,
                            onEmailChange = { channelEmail = it },
                            alternatePhone = alternatePhone,
                            onAlternatePhoneChange = { alternatePhone = it },
                            channelCategory = channelCategory,
                            availableCategories = availableCategories,
                            onCategoryChange = { channelCategory = it },
                            channelDescription = channelDescription,
                            onDescriptionChange = { channelDescription = it },
                            isBn = isBn
                        )

                        HorizontalDivider()

                        // Section 2: National ID & Gov Documents + Live Face Check
                        VerificationDocumentsSection(
                            controls = controls,
                            selectedCountry = selectedCountry,
                            faceVerificationRequired = config.faceVerificationEnabled,
                            documentType = documentType,
                            onDocumentTypeChange = { documentType = it },
                            nidCardNumber = nidCardNumber,
                            onNidCardNumberChange = { nidCardNumber = it },
                            passportOrAltIdNumber = passportOrAltIdNumber,
                            onPassportOrAltIdNumberChange = { passportOrAltIdNumber = it },
                            documentExpiryDate = documentExpiryDate,
                            onDocumentExpiryDateChange = { documentExpiryDate = it },
                            nidFrontImageUri = nidFrontImageUri,
                            nidBackImageUri = nidBackImageUri,
                            passportOrAltIdImageUri = passportOrAltIdImageUri,
                            selfieImageUri = selfieImageUri,
                            liveFaceVerified = liveFaceVerified,
                            faceMatchVerified = faceMatchVerified,
                            faceMatchScorePercent = faceMatchScorePercent,
                            faceSummaryText = faceSummaryText,
                            isBn = isBn,
                            onTakeSlot = { launchCameraForSlot(it) },
                            onPickSlot = { launchGalleryForSlot(it) },
                            onRunFaceCheck = {
                                val res = FaceAndIdVerificationAnalyzer.verifyLiveSelfieAndIdMatch(
                                    context = context,
                                    selfieUri = selfieImageUri,
                                    idFrontUri = nidFrontImageUri.ifBlank { passportOrAltIdImageUri },
                                    isLiveCaptureConfirmed = true
                                )
                                liveFaceVerified = res.liveFacePassed
                                faceMatchVerified = res.faceMatchPassed
                                faceMatchScorePercent = res.matchScorePercent
                                faceSummaryText = if (isBn) res.summaryBn else res.summaryEn
                            }
                        )

                        // Section 3: Country-Based Cascading Address Picker
                        if (controls.countryAddressEnabled) {
                            HorizontalDivider()
                            VerificationAddressSection(
                                vm = vm,
                                controls = controls,
                                geoCountries = allGeoCountries,
                                selectedCountry = selectedCountry,
                                divisionOrState = divisionOrState,
                                districtOrCity = districtOrCity,
                                thanaOrLocalArea = thanaOrLocalArea,
                                postOffice = postOffice,
                                postalCode = postalCode,
                                villageStreetAddress = villageStreetAddress,
                                isBn = isBn,
                                onCountrySelected = { newCountry ->
                                    selectedCountryIso = newCountry.isoCode
                                    nationality = if (isBn) newCountry.nationalityBn else newCountry.nationalityEn
                                    val oldPrefix = selectedCountry.dialCode
                                    if (channelPhone.isBlank() || channelPhone.trim() == oldPrefix) {
                                        channelPhone = "${newCountry.dialCode} "
                                    }
                                    val firstDoc = newCountry.acceptedDocTypesCsv.split(",").firstOrNull()?.trim().orEmpty()
                                    if (firstDoc.isNotBlank()) documentType = firstDoc
                                    // Reset all downstream address fields immediately
                                    divisionOrState = ""
                                    districtOrCity = ""
                                    thanaOrLocalArea = ""
                                    postOffice = ""
                                    postalCode = ""
                                },
                                onDivisionChanged = { div ->
                                    divisionOrState = div
                                    districtOrCity = ""
                                    thanaOrLocalArea = ""
                                    postOffice = ""
                                    postalCode = ""
                                },
                                onDistrictChanged = { dist ->
                                    districtOrCity = dist
                                    thanaOrLocalArea = ""
                                    postOffice = ""
                                    postalCode = ""
                                },
                                onThanaChanged = { thana ->
                                    thanaOrLocalArea = thana
                                    postOffice = ""
                                    postalCode = ""
                                },
                                onPostOfficeChanged = { po, autoCode ->
                                    postOffice = po
                                    if (autoCode.isNotBlank()) postalCode = autoCode
                                },
                                onPostalCodeChanged = { postalCode = it },
                                onVillageChanged = { villageStreetAddress = it }
                            )
                        }

                        // Optional additional biodata
                        OutlinedTextField(
                            value = fullBiodata,
                            onValueChange = { fullBiodata = it },
                            label = { Text(if (isBn) "অতিরিক্ত তথ্য / নোট (ঐচ্ছিক)" else "Additional Biodata / Notes (Optional)") },
                            leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null) },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verify_biodata_input")
                        )

                        HorizontalDivider()

                        // Section 4: Mandatory 3 Security Consents
                        VerificationSecurityConsentSection(
                            consentOwnId = consentOwnId,
                            onConsentOwnIdChange = { consentOwnId = it },
                            consentVerifyIdentity = consentVerifyIdentity,
                            onConsentVerifyIdentityChange = { consentVerifyIdentity = it },
                            consentSecureStorage = consentSecureStorage,
                            onConsentSecureStorageChange = { consentSecureStorage = it },
                            isBn = isBn
                        )

                        val summaryDivCity = listOf(divisionOrState, districtOrCity).filter { it.isNotBlank() }.joinToString(", ")
                        val summaryThanaVillage = listOf(thanaOrLocalArea, postOffice, postalCode, villageStreetAddress)
                            .filter { it.isNotBlank() }
                            .joinToString(", ")

                        Button(
                            onClick = {
                                vm.submitChannelVerification(
                                    channelName = channelName,
                                    ownerFullName = ownerFullName,
                                    nidCardNumber = nidCardNumber,
                                    nidFrontImageUri = nidFrontImageUri,
                                    nidBackImageUri = nidBackImageUri,
                                    selfieImageUri = selfieImageUri,
                                    countryName = if (isBn) selectedCountry.nameBn else selectedCountry.nameEn,
                                    divisionCity = summaryDivCity,
                                    thanaPostVillage = summaryThanaVillage,
                                    fullBiodata = fullBiodata,
                                    phone = channelPhone,
                                    email = channelEmail,
                                    category = channelCategory,
                                    description = channelDescription,
                                    dateOfBirth = dateOfBirth,
                                    nationality = nationality,
                                    gender = gender,
                                    alternatePhone = alternatePhone,
                                    documentType = documentType,
                                    passportOrAltIdNumber = passportOrAltIdNumber,
                                    passportOrAltIdImageUri = passportOrAltIdImageUri,
                                    documentExpiryDate = documentExpiryDate,
                                    liveFaceVerified = liveFaceVerified,
                                    liveFaceNote = faceSummaryText,
                                    faceMatchVerified = faceMatchVerified,
                                    faceMatchScorePercent = faceMatchScorePercent,
                                    countryCode = selectedCountry.isoCode,
                                    divisionOrState = divisionOrState,
                                    districtOrCity = districtOrCity,
                                    thanaOrLocalArea = thanaOrLocalArea,
                                    postOffice = postOffice,
                                    postalCode = postalCode,
                                    villageStreetAddress = villageStreetAddress,
                                    consentSubmitOwnId = consentOwnId,
                                    consentVerifyIdentity = consentVerifyIdentity,
                                    consentSecureStorage = consentSecureStorage,
                                    isEnhancedV2Form = true
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 50.dp)
                                .testTag("submit_verification_btn")
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (channel.verificationStatus) {
                                    ChannelVerificationStatus.PENDING -> if (isBn) "ভেরিফিকেশন তথ্য আপডেট করুন" else "Update Verification Submission"
                                    ChannelVerificationStatus.REJECTED -> if (isBn) "সংশোধিত আবেদন পুনরায় জমা দিন" else "Re-apply Verification"
                                    ChannelVerificationStatus.VERIFIED -> if (isBn) "তথ্য পুনরায় জমা দিন" else "Resubmit Verification Details"
                                    else -> if (isBn) "ভেরিফিকেশন ফর্ম জমা দিন" else "Submit Channel Verification"
                                }
                            )
                        }
                    }
                }
            }

            item {
                HomeFeedArrangementControlCard(
                    vm = vm,
                    config = config,
                    isBn = isBn,
                    canEdit = currentUser?.isAppOwner == true
                )
            }
        }
    }
}
