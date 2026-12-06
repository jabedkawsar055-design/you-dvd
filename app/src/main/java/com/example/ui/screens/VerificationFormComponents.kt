package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelVerificationControlConfigEntity
import com.example.data.local.ChannelVerificationEntity
import com.example.data.local.GeoCountryEntity
import com.example.model.ChannelVerificationStatus
import com.example.ui.components.ChannelAvatar
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.theme.TuboxLiveCyan
import com.example.util.AccountIdentityValidator

@Composable
fun VerificationStatusProgressCard(
    channel: ChannelEntity,
    existingVerification: ChannelVerificationEntity?,
    controls: ChannelVerificationControlConfigEntity,
    isBn: Boolean,
    onOpenChannelPage: () -> Unit,
    onRequestCorrection: (String) -> Unit,
    onEraseSensitiveData: () -> Unit
) {
    var showCorrectionDialog by remember { mutableStateOf(false) }
    var correctionNoteInput by remember { mutableStateOf("") }
    var showEraseConfirmDialog by remember { mutableStateOf(false) }

    val statusColor = when (channel.verificationStatus) {
        ChannelVerificationStatus.VERIFIED -> TuboxEmerald
        ChannelVerificationStatus.PENDING -> TuboxAmber
        ChannelVerificationStatus.REJECTED -> TuboxCrimson
        ChannelVerificationStatus.NOT_SUBMITTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val progressPct = when (channel.verificationStatus) {
        ChannelVerificationStatus.VERIFIED -> 100
        ChannelVerificationStatus.NOT_SUBMITTED -> 15
        else -> existingVerification?.verificationProgressPercent?.coerceIn(10, 100) ?: 60
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.testTag("verification_status_progress_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChannelAvatar(name = channel.name, avatarUri = channel.avatarUri, size = 56.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (controls.verifiedBadgeEnabled &&
                            (channel.isVerified || channel.verificationStatus == ChannelVerificationStatus.VERIFIED)
                        ) {
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = "Verified Channel",
                                tint = TuboxLiveCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "${channel.handle.ifBlank { "@" + channel.name.lowercase().replace(" ", "") }} • ${channel.subscriberCount} followers",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isBn) "যাচাইকরণ অগ্রগতি" else "Verification Progress",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$progressPct%",
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { progressPct / 100f },
                    color = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .testTag("verification_progress_bar")
                )
            }

            Surface(
                color = statusColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when (channel.verificationStatus) {
                            ChannelVerificationStatus.VERIFIED -> Icons.Filled.VerifiedUser
                            ChannelVerificationStatus.PENDING -> Icons.Filled.HourglassTop
                            ChannelVerificationStatus.REJECTED -> Icons.Filled.ErrorOutline
                            ChannelVerificationStatus.NOT_SUBMITTED -> Icons.Filled.Shield
                        },
                        contentDescription = null,
                        tint = statusColor
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isBn) "ভেরিফিকেশন অবস্থা: ${channel.verificationStatus.label}" else "Status: ${channel.verificationStatus.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold
                        )
                        val rejection = existingVerification?.rejectionReason.orEmpty()
                        if (channel.verificationStatus == ChannelVerificationStatus.REJECTED && rejection.isNotBlank()) {
                            Text(
                                text = if (isBn) "প্রত্যাখ্যানের কারণ: $rejection" else "Rejection Reason: $rejection",
                                style = MaterialTheme.typography.bodySmall,
                                color = TuboxCrimson,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        val note = existingVerification?.adminNote.orEmpty()
                        if (note.isNotBlank() && note != rejection) {
                            Text(
                                text = if (isBn) "নোট: $note" else "Admin Note: $note",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (existingVerification?.correctionRequested == true) {
                            Text(
                                text = if (isBn) "সংশোধন আবেদন পাঠানো হয়েছে: ${existingVerification.correctionRequestNote}"
                                else "Correction Appeal Sent: ${existingVerification.correctionRequestNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TuboxAmber
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenChannelPage,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("open_public_channel_page_btn")
                ) {
                    Icon(Icons.Filled.Tv, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "চ্যানেল পেজ" else "Channel Page")
                }
                if (controls.infoCorrectionAppealEnabled && existingVerification != null) {
                    FilledTonalButton(
                        onClick = { showCorrectionDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("request_verification_correction_btn")
                    ) {
                        Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "তথ্য সংশোধন" else "Correction")
                    }
                }
            }

            if (existingVerification != null && existingVerification.dataPurgedAtMs == 0L) {
                OutlinedButton(
                    onClick = { showEraseConfirmDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TuboxCrimson),
                    border = BorderStroke(1.dp, TuboxCrimson.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("erase_sensitive_kyc_btn")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "সংবেদনশীল পরিচয় নথি নিরাপদে মুছুন" else "Erase Sensitive KYC Files")
                }
            }
        }
    }

    if (showCorrectionDialog) {
        AlertDialog(
            onDismissRequest = { showCorrectionDialog = false },
            title = { Text(if (isBn) "তথ্য সংশোধনের আবেদন" else "Information Correction Appeal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "কোন তথ্য সংশোধন করতে চান এবং কেন, তা স্পষ্টভাবে লিখুন:" else "Describe which KYC field needs correction and why:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = correctionNoteInput,
                        onValueChange = { correctionNoteInput = it },
                        label = { Text(if (isBn) "সংশোধনের বিবরণ" else "Correction Details") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("correction_appeal_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRequestCorrection(correctionNoteInput)
                        correctionNoteInput = ""
                        showCorrectionDialog = false
                    },
                    modifier = Modifier.testTag("submit_correction_appeal_btn")
                ) { Text(if (isBn) "পাঠান" else "Submit") }
            },
            dismissButton = {
                TextButton(onClick = { showCorrectionDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    if (showEraseConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showEraseConfirmDialog = false },
            title = { Text(if (isBn) "সংবেদনশীল নথি মুছবেন?" else "Erase Sensitive KYC Data?") },
            text = {
                Text(
                    if (isBn) "এতে আপনার NID/পাসপোর্ট নম্বর, ছবি, সেলফি এবং এনক্রিপ্টেড ভল্ট তথ্য স্থায়ীভাবে মুছে ফেলা হবে।"
                    else "This permanently scrubs stored NID/passport numbers, photos, selfie, and AES-GCM vault entries."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEraseSensitiveData()
                        showEraseConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_erase_kyc_btn")
                ) { Text(if (isBn) "স্থায়ীভাবে মুছুন" else "Erase Permanently") }
            },
            dismissButton = {
                TextButton(onClick = { showEraseConfirmDialog = false }) {
                    Text(if (isBn) "ফিরে যান" else "Cancel")
                }
            }
        )
    }
}

@Composable
fun VerificationIdentityFieldsSection(
    controls: ChannelVerificationControlConfigEntity,
    selectedCountry: GeoCountryEntity,
    channelName: String,
    onChannelNameChange: (String) -> Unit,
    ownerFullName: String,
    onOwnerFullNameChange: (String) -> Unit,
    dateOfBirth: String,
    onDateOfBirthChange: (String) -> Unit,
    nationality: String,
    onNationalityChange: (String) -> Unit,
    gender: String,
    onGenderChange: (String) -> Unit,
    phone: String,
    onPhoneChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    alternatePhone: String,
    onAlternatePhoneChange: (String) -> Unit,
    channelCategory: String,
    availableCategories: List<String>,
    onCategoryChange: (String) -> Unit,
    channelDescription: String,
    onDescriptionChange: (String) -> Unit,
    isBn: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = channelName,
            onValueChange = onChannelNameChange,
            label = { Text(if (isBn) "চ্যানেলের নাম *" else "Channel Name *") },
            leadingIcon = { Icon(Icons.Filled.Tv, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("verify_channel_name_input")
        )

        if (controls.personalIdentityEnabled) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                    Text(
                        text = "1",
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = if (isBn) "ব্যক্তিগত পরিচয়" else "Personal Identity",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedTextField(
                value = ownerFullName,
                onValueChange = onOwnerFullNameChange,
                label = { Text(if (isBn) "সম্পূর্ণ নাম *" else "Full Name *") },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_owner_name_input")
            )

            if (controls.dateOfBirthEnabled) {
                OutlinedTextField(
                    value = dateOfBirth,
                    onValueChange = onDateOfBirthChange,
                    label = { Text(if (isBn) "জন্মতারিখ (DD-MM-YYYY) *" else "Date of Birth *") },
                    placeholder = { Text("01-01-1990") },
                    leadingIcon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_dob_input")
                )
            }

            if (controls.nationalityEnabled) {
                OutlinedTextField(
                    value = nationality,
                    onValueChange = onNationalityChange,
                    label = { Text(if (isBn) "জাতীয়তা *" else "Nationality *") },
                    placeholder = { Text(if (isBn) selectedCountry.nationalityBn else selectedCountry.nationalityEn) },
                    leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_nationality_input")
                )
            }

            if (controls.genderEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isBn) "লিঙ্গ (ঐচ্ছিক)" else "Gender (Optional)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "পুরুষ" to "Male",
                            "নারী" to "Female",
                            "অন্যান্য" to "Other"
                        ).forEach { (bnLabel, enLabel) ->
                            val value = if (isBn) bnLabel else enLabel
                            FilterChip(
                                selected = gender == bnLabel || gender == enLabel,
                                onClick = { onGenderChange(value) },
                                label = { Text(value) },
                                modifier = Modifier.testTag("verify_gender_${enLabel.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        if (controls.mobileNumberEnabled) {
            OutlinedTextField(
                value = phone,
                onValueChange = onPhoneChange,
                label = { Text(if (isBn) "মোবাইল নম্বর (${selectedCountry.dialCode}) *" else "Mobile Number (${selectedCountry.dialCode}) *") },
                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_channel_phone_input")
            )
        }

        if (controls.emailEnabled) {
            val emailCheck = remember(email) {
                if (email.isBlank()) null
                else AccountIdentityValidator.validateEmail(email, allowInternalTestDomains = false)
            }
            val emailError = emailCheck != null && !emailCheck.isValid
            OutlinedTextField(
                value = email,
                onValueChange = onEmailChange,
                label = { Text(if (isBn) "Gmail / ইমেইল *" else "Gmail / Email *") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                isError = emailError,
                supportingText = if (emailError) {
                    { Text(if (isBn) emailCheck?.errorMessageBn.orEmpty() else emailCheck?.errorMessageEn.orEmpty()) }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_channel_email_input")
            )
        }

        if (controls.alternateContactEnabled) {
            OutlinedTextField(
                value = alternatePhone,
                onValueChange = onAlternatePhoneChange,
                label = { Text(if (isBn) "বিকল্প যোগাযোগ নম্বর (ঐচ্ছিক)" else "Alternate Contact Number (Optional)") },
                leadingIcon = { Icon(Icons.Filled.ContactPhone, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_alt_phone_input")
            )
        }

        if (controls.mobileNumberEnabled || controls.emailEnabled) {
            val validEmailReady = AccountIdentityValidator.validateEmail(email, allowInternalTestDomains = false).isValid
            val confirmed = phone.isNotBlank() && validEmailReady
            Surface(
                color = if (confirmed) TuboxEmerald.copy(alpha = 0.12f) else TuboxAmber.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (confirmed) Icons.Filled.CheckCircle else Icons.Filled.Pending,
                        contentDescription = null,
                        tint = if (confirmed) TuboxEmerald else TuboxAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (confirmed) {
                            if (isBn) "যোগাযোগ তথ্য যাচাই অবস্থা: মোবাইল ও ইমেইল প্রস্তুত" else "Contact Status: Mobile & Email Ready"
                        } else {
                            if (isBn) "যোগাযোগ তথ্য যাচাই অবস্থা: মোবাইল ও বৈধ ইমেইল দিন" else "Contact Status: Enter mobile & valid email"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (confirmed) TuboxEmerald else TuboxAmber
                    )
                }
            }
        }

        Text(
            text = if (isBn) "চ্যানেলের ক্যাটাগরি" else "Channel Category",
            style = MaterialTheme.typography.labelLarge
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(availableCategories) { cat ->
                FilterChip(
                    selected = channelCategory == cat,
                    onClick = { onCategoryChange(cat) },
                    label = { Text(cat) }
                )
            }
        }

        OutlinedTextField(
            value = channelDescription,
            onValueChange = onDescriptionChange,
            label = { Text(if (isBn) "চ্যানেলের বিবরণ / তথ্য" else "Channel Bio / Description") },
            leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("verify_channel_description_input")
        )
    }
}

@Composable
fun VerificationDocumentsSection(
    controls: ChannelVerificationControlConfigEntity,
    selectedCountry: GeoCountryEntity,
    faceVerificationRequired: Boolean,
    documentType: String,
    onDocumentTypeChange: (String) -> Unit,
    nidCardNumber: String,
    onNidCardNumberChange: (String) -> Unit,
    passportOrAltIdNumber: String,
    onPassportOrAltIdNumberChange: (String) -> Unit,
    documentExpiryDate: String,
    onDocumentExpiryDateChange: (String) -> Unit,
    nidFrontImageUri: String,
    nidBackImageUri: String,
    passportOrAltIdImageUri: String,
    selfieImageUri: String,
    liveFaceVerified: Boolean,
    faceMatchVerified: Boolean,
    faceMatchScorePercent: Int,
    faceSummaryText: String,
    isBn: Boolean,
    onTakeSlot: (String) -> Unit,
    onPickSlot: (String) -> Unit,
    onRunFaceCheck: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                Text(
                    text = "2",
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
            Text(
                text = if (isBn) "জাতীয় পরিচয়পত্র ও সরকারি ডকুমেন্ট" else "National ID & Government Documents",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Country-specific ID guidance
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().testTag("country_id_guidance_banner")
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = if (isBn) selectedCountry.idGuidanceBn else selectedCountry.idGuidanceEn,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Document Type Chips
        val availableDocTypes = remember(selectedCountry, controls.nidNumberEnabled, controls.passportOrAltIdEnabled) {
            val base = selectedCountry.acceptedDocTypesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val filtered = base.filter { code ->
                if (code == "NID") controls.nidNumberEnabled else controls.passportOrAltIdEnabled || controls.nidNumberEnabled
            }
            filtered.ifEmpty { listOf("PASSPORT") }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(availableDocTypes) { docCode ->
                val label = when (docCode) {
                    "NID" -> if (isBn) "NID কার্ড" else "NID Card"
                    "PASSPORT" -> if (isBn) "পাসপোর্ট" else "Passport"
                    "NATIONAL_ID" -> if (isBn) "National ID" else "National ID"
                    "DRIVERS_LICENSE" -> if (isBn) "ড্রাইভিং লাইসেন্স" else "Driver's License"
                    "RESIDENCE_PERMIT" -> if (isBn) "রেসিডেন্স পারমিট" else "Residence Permit"
                    else -> docCode
                }
                FilterChip(
                    selected = documentType == docCode,
                    onClick = { onDocumentTypeChange(docCode) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("doc_type_chip_${docCode.lowercase()}")
                )
            }
        }

        if (documentType == "NID" && controls.nidNumberEnabled) {
            OutlinedTextField(
                value = nidCardNumber,
                onValueChange = onNidCardNumberChange,
                label = { Text(if (isBn) "NID নম্বর *" else "NID Number *") },
                placeholder = { Text("1995XXXXXXXXX") },
                leadingIcon = { Icon(Icons.Filled.CreditCard, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_nid_number_input")
            )
        } else if (controls.passportOrAltIdEnabled) {
            OutlinedTextField(
                value = passportOrAltIdNumber,
                onValueChange = onPassportOrAltIdNumberChange,
                label = { Text(if (isBn) "পাসপোর্ট / সরকারি ডকুমেন্ট নম্বর *" else "Passport / Gov ID Number *") },
                leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_passport_alt_id_input")
            )
        }

        if (controls.documentExpiryEnabled) {
            OutlinedTextField(
                value = documentExpiryDate,
                onValueChange = onDocumentExpiryDateChange,
                label = {
                    Text(
                        if (isBn) "মেয়াদ শেষের তারিখ (প্রযোজ্য হলে)" else "Document Expiry Date (If applicable)"
                    )
                },
                placeholder = { Text("31-12-2032") },
                leadingIcon = { Icon(Icons.Filled.Event, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_doc_expiry_input")
            )
        }

        if (controls.idFrontPhotoEnabled) {
            KycPhotoUploadCard(
                title = if (isBn) "পরিচয়পত্রের সামনের ছবি" else "ID Card Front Photo",
                imageUri = nidFrontImageUri,
                boxTag = "verify_nid_photo_box",
                cameraBtnTag = "capture_nid_camera_btn",
                galleryBtnTag = "select_nid_gallery_btn",
                isBn = isBn,
                onTakePhoto = { onTakeSlot("FRONT") },
                onPickGallery = { onPickSlot("FRONT") }
            )
        }

        if (controls.idBackPhotoEnabled) {
            KycPhotoUploadCard(
                title = if (isBn) "পরিচয়পত্রের পেছনের ছবি" else "ID Card Back Photo",
                imageUri = nidBackImageUri,
                boxTag = "verify_nid_back_photo_box",
                cameraBtnTag = "capture_nid_back_camera_btn",
                galleryBtnTag = "select_nid_back_gallery_btn",
                isBn = isBn,
                onTakePhoto = { onTakeSlot("BACK") },
                onPickGallery = { onPickSlot("BACK") }
            )
        }

        if (controls.passportOrAltIdEnabled && documentType != "NID") {
            KycPhotoUploadCard(
                title = if (isBn) "পাসপোর্ট / বিকল্প ডকুমেন্টের ছবি" else "Passport / Alt ID Photo",
                imageUri = passportOrAltIdImageUri,
                boxTag = "verify_alt_id_photo_box",
                cameraBtnTag = "capture_alt_id_camera_btn",
                galleryBtnTag = "select_alt_id_gallery_btn",
                isBn = isBn,
                onTakePhoto = { onTakeSlot("ALT_ID") },
                onPickGallery = { onPickSlot("ALT_ID") }
            )
        }

        if (controls.selfieEnabled || faceVerificationRequired) {
            if (faceVerificationRequired) {
                Surface(
                    color = TuboxEmerald.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("face_verification_required_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Face, contentDescription = null, tint = TuboxEmerald)
                        Text(
                            text = if (isBn) "ফেস ভেরিফিকেশন চালু আছে: ভেরিফিকেশন জমা দিতে লাইভ সেলফি বাধ্যতামূলক।"
                            else "Face Verification ON: Live Selfie is required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TuboxEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            KycPhotoUploadCard(
                title = if (isBn) "চ্যানেল মালিকের সেলফি ছবি *" else "Channel Owner Live Selfie *",
                imageUri = selfieImageUri,
                boxTag = "verify_selfie_photo_box",
                cameraBtnTag = "capture_selfie_camera_btn",
                galleryBtnTag = "select_selfie_gallery_btn",
                isBn = isBn,
                onTakePhoto = { onTakeSlot("SELFIE") },
                onPickGallery = { onPickSlot("SELFIE") }
            )
        }

        if (controls.liveFaceCheckEnabled || controls.faceMatchCheckEnabled) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("face_match_check_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "লাইভ ফেস ও মুখের মিল যাচাই" else "Live Face & ID Face Match",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (faceSummaryText.isNotBlank()) faceSummaryText
                                else if (isBn) "সেলফি ও আইডি ছবির মুখের মিল পরীক্ষা করতে ক্লিক করুন।"
                                else "Tap to run local live face & ID match check.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (faceMatchVerified) TuboxEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (faceMatchScorePercent > 0) {
                            Surface(
                                color = if (faceMatchVerified) TuboxEmerald.copy(alpha = 0.15f) else TuboxAmber.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "$faceMatchScorePercent%",
                                    color = if (faceMatchVerified) TuboxEmerald else TuboxAmber,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    FilledTonalButton(
                        onClick = onRunFaceCheck,
                        enabled = selfieImageUri.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("run_face_match_check_btn")
                    ) {
                        Icon(
                            imageVector = if (liveFaceVerified && faceMatchVerified) Icons.Filled.Verified else Icons.Filled.FaceRetouchingNatural,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "লাইভ ফেস ও মিল পরীক্ষা করুন" else "Verify Live Face & ID Match")
                    }
                }
            }
        }
    }
}

@Composable
fun VerificationSecurityConsentSection(
    consentOwnId: Boolean,
    onConsentOwnIdChange: (Boolean) -> Unit,
    consentVerifyIdentity: Boolean,
    onConsentVerifyIdentityChange: (Boolean) -> Unit,
    consentSecureStorage: Boolean,
    onConsentSecureStorageChange: (Boolean) -> Unit,
    isBn: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("verification_security_consent_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (isBn) "৪. নিরাপত্তা, গোপনীয়তা ও বাধ্যতামূলক সম্মতি" else "4. Security, Privacy & Mandatory Consent",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (isBn) {
                        "সব KYC নথি AES-256-GCM এনক্রিপশনে সুরক্ষিত রাখা হবে। শুধুমাত্র চ্যানেল মালিক ও App Owner অ্যাক্সেস করতে পারবেন। তথ্য সংরক্ষণের মেয়াদ শেষে বা অনুরোধে মুছে ফেলা যাবে।"
                    } else {
                        "All KYC files are protected with AES-256-GCM encryption at rest. Accessible only to the Channel Owner and App Owner."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        ConsentCheckRow(
            checked = consentOwnId,
            onCheckedChange = onConsentOwnIdChange,
            label = if (isBn) "আমি নিশ্চিত করছি যে প্রদত্ত পরিচয়পত্র ও তথ্য সম্পূর্ণ আমার নিজস্ব ও সঠিক।"
            else "I confirm the submitted government ID and details belong strictly to me.",
            tag = "consent_own_id_checkbox"
        )
        ConsentCheckRow(
            checked = consentVerifyIdentity,
            onCheckedChange = onConsentVerifyIdentityChange,
            label = if (isBn) "আমি চ্যানেলের মালিকানা ও পরিচয় যাচাইকরণের জন্য YOU DVD কর্তৃপক্ষকে সম্মতি দিচ্ছি।"
            else "I consent to YOU DVD verifying my identity and channel ownership.",
            tag = "consent_verify_identity_checkbox"
        )
        ConsentCheckRow(
            checked = consentSecureStorage,
            onCheckedChange = onConsentSecureStorageChange,
            label = if (isBn) "আমি ডাটা রিটেনশন নীতি ও এনক্রিপ্টেড নিরাপদ তথ্য সংরক্ষণে সম্মতি দিচ্ছি।"
            else "I accept the data retention policy and encrypted secure storage of my KYC documents.",
            tag = "consent_secure_storage_checkbox"
        )
    }
}

@Composable
private fun ConsentCheckRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
    }
}
