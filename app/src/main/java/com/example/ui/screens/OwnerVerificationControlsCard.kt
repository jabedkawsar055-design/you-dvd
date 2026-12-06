package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelVerificationControlConfigEntity
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel

private data class VerControlItem(
    val key: String,
    val labelBn: String,
    val labelEn: String,
    val checked: Boolean,
    val mandatoryLocked: Boolean = false,
    val updater: (ChannelVerificationControlConfigEntity, Boolean) -> ChannelVerificationControlConfigEntity
)

@Composable
fun OwnerVerificationControlsCard(
    vm: TuboxViewModel,
    controls: ChannelVerificationControlConfigEntity,
    isBn: Boolean,
    nidVerificationEnabled: Boolean? = null,
    onToggleNidVerification: ((Boolean) -> Unit)? = null
) {
    val items = remember(controls) {
        listOf(
            VerControlItem("personal_identity", "ব্যক্তিগত পরিচয়", "Personal Identity", controls.personalIdentityEnabled) { c, v -> c.copy(personalIdentityEnabled = v) },
            VerControlItem("dob", "জন্মতারিখ", "Date of Birth", controls.dateOfBirthEnabled) { c, v -> c.copy(dateOfBirthEnabled = v) },
            VerControlItem("country_select", "দেশ নির্বাচন", "Country Selection", controls.countrySelectionEnabled) { c, v -> c.copy(countrySelectionEnabled = v) },
            VerControlItem("nationality", "জাতীয়তা", "Nationality", controls.nationalityEnabled) { c, v -> c.copy(nationalityEnabled = v) },
            VerControlItem("gender", "লিঙ্গ", "Gender", controls.genderEnabled) { c, v -> c.copy(genderEnabled = v) },
            VerControlItem("mobile", "মোবাইল নম্বর", "Mobile Number", controls.mobileNumberEnabled) { c, v -> c.copy(mobileNumberEnabled = v) },
            VerControlItem("email", "Gmail / ইমেইল", "Gmail / Email", controls.emailEnabled) { c, v -> c.copy(emailEnabled = v) },
            VerControlItem("nid_number", "NID নম্বর", "NID Number", controls.nidNumberEnabled) { c, v -> c.copy(nidNumberEnabled = v) },
            VerControlItem("id_front", "সামনের ছবি", "Front Photo", controls.idFrontPhotoEnabled) { c, v -> c.copy(idFrontPhotoEnabled = v) },
            VerControlItem("id_back", "পেছনের ছবি", "Back Photo", controls.idBackPhotoEnabled) { c, v -> c.copy(idBackPhotoEnabled = v) },
            VerControlItem("passport_alt", "পাসপোর্ট/বিকল্প ডকুমেন্ট", "Passport / Alt Doc", controls.passportOrAltIdEnabled) { c, v -> c.copy(passportOrAltIdEnabled = v) },
            VerControlItem("doc_expiry", "মেয়াদ শেষের তারিখ", "Expiry Date", controls.documentExpiryEnabled) { c, v -> c.copy(documentExpiryEnabled = v) },
            VerControlItem("selfie", "সেলফি", "Selfie", controls.selfieEnabled) { c, v -> c.copy(selfieEnabled = v) },
            VerControlItem("live_face", "লাইভ ফেস যাচাই", "Live Face Check", controls.liveFaceCheckEnabled) { c, v -> c.copy(liveFaceCheckEnabled = v) },
            VerControlItem("face_match", "মুখের মিল যাচাই", "Face Match Check", controls.faceMatchCheckEnabled) { c, v -> c.copy(faceMatchCheckEnabled = v) },
            VerControlItem("country_address", "দেশভিত্তিক ঠিকানা", "Country Address", controls.countryAddressEnabled) { c, v -> c.copy(countryAddressEnabled = v) },
            VerControlItem("division_state", "বিভাগ / রাজ্য", "Division / State", controls.divisionStateEnabled) { c, v -> c.copy(divisionStateEnabled = v) },
            VerControlItem("district_city", "জেলা / শহর", "District / City", controls.districtCityEnabled) { c, v -> c.copy(districtCityEnabled = v) },
            VerControlItem("thana_area", "থানা / এলাকা", "Thana / Area", controls.thanaLocalAreaEnabled) { c, v -> c.copy(thanaLocalAreaEnabled = v) },
            VerControlItem("post_office", "পোস্ট অফিস", "Post Office", controls.postOfficeEnabled) { c, v -> c.copy(postOfficeEnabled = v) },
            VerControlItem("postal_code", "পোস্টাল কোড", "Postal Code", controls.postalCodeEnabled) { c, v -> c.copy(postalCodeEnabled = v) },
            VerControlItem("village_address", "গ্রাম / ঠিকানা", "Village / Address", controls.villageFullAddressEnabled) { c, v -> c.copy(villageFullAddressEnabled = v) },
            VerControlItem("alt_number", "বিকল্প নম্বর", "Alternate Number", controls.alternateContactEnabled) { c, v -> c.copy(alternateContactEnabled = v) },
            VerControlItem("identity_consent", "পরিচয় সম্মতি", "Identity Consent", controls.identityConsentEnabled, mandatoryLocked = true) { c, v -> c.copy(identityConsentEnabled = v) },
            VerControlItem("data_storage", "তথ্য সংরক্ষণ", "Data Storage", controls.dataStorageConsentEnabled, mandatoryLocked = true) { c, v -> c.copy(dataStorageConsentEnabled = v) },
            VerControlItem("duplicate_detect", "ডুপ্লিকেট শনাক্ত", "Duplicate Detect", controls.duplicateIdDetectionEnabled, mandatoryLocked = true) { c, v -> c.copy(duplicateIdDetectionEnabled = v) },
            VerControlItem("info_correction", "তথ্য সংশোধন", "Info Correction", controls.infoCorrectionAppealEnabled) { c, v -> c.copy(infoCorrectionAppealEnabled = v) },
            VerControlItem("approval_rejection", "আবেদন অনুমোদন", "Approval / Reject", controls.approvalAndRejectionEnabled) { c, v -> c.copy(approvalAndRejectionEnabled = v) },
            VerControlItem("verified_badge", "Verified ব্যাজ", "Verified Badge", controls.verifiedBadgeEnabled) { c, v -> c.copy(verifiedBadgeEnabled = v) }
        )
    }

    val enabledCount = items.count { it.checked }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_verification_controls_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "চ্যানেল ভেরিফিকেশন সেটিংস" else "Channel Verification Settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (isBn) {
                            "২৯টি ভেরিফিকেশন ফিচার নিয়ন্ত্রণ ($enabledCount/২৯ চালু) • বাধ্যতামূলক নিরাপত্তা লকড"
                        } else {
                            "29 Verification Controls ($enabledCount/29 ON) • Mandatory Security Locked"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (nidVerificationEnabled != null && onToggleNidVerification != null) {
                Surface(
                    color = if (nidVerificationEnabled) TuboxEmerald.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.Badge,
                            contentDescription = null,
                            tint = if (nidVerificationEnabled) TuboxEmerald else MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "নতুন চ্যানেলে NID বাধ্যতামূলক" else "NID Verification Required on Create",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (nidVerificationEnabled) {
                                    if (isBn) "ON: নতুন চ্যানেল তৈরিতে NID ও সেলফি বাধ্যতামূলক।" else "ON: NID & selfie required."
                                } else {
                                    if (isBn) "OFF: শুধু নাম, মোবাইল ও জিমেইল।" else "OFF: Basic form only."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = nidVerificationEnabled,
                            onCheckedChange = onToggleNidVerification,
                            modifier = Modifier.testTag("owner_nid_verification_switch")
                        )
                    }
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val twoColumns = maxWidth >= 340.dp
                if (twoColumns) {
                    val leftCol = items.take(15)
                    val rightCol = items.drop(15)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            leftCol.forEach { item ->
                                OwnerVerToggleRow(
                                    item = item,
                                    isBn = isBn,
                                    onToggle = { nextVal ->
                                        vm.ownerUpdateVerificationControls(item.updater(controls, nextVal))
                                    }
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rightCol.forEach { item ->
                                OwnerVerToggleRow(
                                    item = item,
                                    isBn = isBn,
                                    onToggle = { nextVal ->
                                        vm.ownerUpdateVerificationControls(item.updater(controls, nextVal))
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items.forEach { item ->
                            OwnerVerToggleRow(
                                item = item,
                                isBn = isBn,
                                onToggle = { nextVal ->
                                    vm.ownerUpdateVerificationControls(item.updater(controls, nextVal))
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerVerToggleRow(
    item: VerControlItem,
    isBn: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val label = if (isBn) item.labelBn else item.labelEn
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.checked) TuboxEmerald.copy(alpha = 0.25f) else TuboxCrimson.copy(alpha = 0.25f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.mandatoryLocked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Mandatory Security",
                            tint = TuboxAmber,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = if (isBn) "বাধ্যতামূলক" else "Mandatory",
                            style = MaterialTheme.typography.labelSmall,
                            color = TuboxAmber
                        )
                    }
                }
            }

            // Custom Green ✓ / Red ✕ pill switch matching mockup with 48dp accessible hit area
            val trackColor = if (item.checked) TuboxEmerald else TuboxCrimson
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .semantics {
                        contentDescription = "$label ${if (item.checked) "ON" else "OFF"}"
                    }
                    .clickable(
                        enabled = !item.mandatoryLocked,
                        role = Role.Switch
                    ) {
                        onToggle(!item.checked)
                    }
                    .testTag("owner_ver_ctrl_${item.key}"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .width(46.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(50))
                        .background(trackColor)
                        .border(1.dp, trackColor, RoundedCornerShape(50))
                        .padding(horizontal = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (item.checked) Arrangement.SpaceBetween else Arrangement.SpaceBetween
                ) {
                    if (item.checked) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
