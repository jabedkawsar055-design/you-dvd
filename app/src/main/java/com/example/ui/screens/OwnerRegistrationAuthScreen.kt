package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.GatewayProbeResult
import com.example.auth.OtpChannelPolicyResolver
import com.example.auth.OtpDeliveryChannel
import com.example.auth.OtpDeliveryStatus
import com.example.data.local.AuthGovernanceConfigEntity
import com.example.data.local.AuthOtpDeliveryLogEntity
import com.example.data.local.CountryAuthRuleEntity
import com.example.data.repository.AuthUsageCostReport
import com.example.localization.RegistrationUiStrings
import com.example.model.AppLanguage
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import com.example.util.CountryDialCodeCatalog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class OwnerAuthSubTabItem(
    val index: Int,
    val title: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun OwnerRegistrationAuthScreen(
    vm: TuboxViewModel,
    reg: RegistrationUiStrings,
    language: AppLanguage
) {
    val isBn = language == AppLanguage.BENGALI
    val governance by vm.authGovernanceConfig.collectAsStateWithLifecycle()
    val countryRules by vm.countryAuthRules.collectAsStateWithLifecycle()
    val deliveryLogs by vm.authOtpDeliveryLogs.collectAsStateWithLifecycle()
    val usageReport by vm.authUsageCostReport.collectAsStateWithLifecycle()

    var selectedSubTab by remember { mutableIntStateOf(0) }
    var draft by remember(governance) { mutableStateOf(governance) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }
    var saveIsError by remember { mutableStateOf(false) }

    val subTabs = remember(isBn, reg) {
        listOf(
            OwnerAuthSubTabItem(0, if (isBn) "সব নিয়ন্ত্রণ (১৪টি)" else "All Controls (14)", Icons.Filled.Tune, OwnerCyanNeon),
            OwnerAuthSubTabItem(1, if (isBn) "SMS ও OTP সেটিংস" else "SMS & OTP Settings", Icons.Filled.Sms, Color(0xFF38BDF8)),
            OwnerAuthSubTabItem(2, if (isBn) "হোয়াটসঅ্যাপ সেটিংস" else "WhatsApp Settings", Icons.Filled.Chat, OwnerGreenActive),
            OwnerAuthSubTabItem(3, if (isBn) "ফোন কল সেটিংস" else "Voice Call Settings", Icons.Filled.Call, Color(0xFFFB923C)),
            OwnerAuthSubTabItem(4, if (isBn) "ইমেইল সেটিংস" else "Email Settings", Icons.Filled.Email, Color(0xFFE879F9)),
            OwnerAuthSubTabItem(5, if (isBn) "দেশভিত্তিক কোড ও নিয়ম" else "Country Rules", Icons.Filled.Public, Color(0xFFFACC15)),
            OwnerAuthSubTabItem(6, if (isBn) "নিবন্ধন প্রতিবেদন ও লগ" else "Reports & Logs", Icons.Filled.Assessment, OwnerGreenActive)
        )
    }

    val verifyAndToggleChannel: (OtpDeliveryChannel, Boolean) -> Unit = { channel, targetOn ->
        val endpoint = when (channel) {
            OtpDeliveryChannel.SMS -> draft.smsGatewayEndpoint
            OtpDeliveryChannel.WHATSAPP -> draft.whatsappBusinessEndpoint
            OtpDeliveryChannel.CALL -> draft.callGatewayEndpoint
            OtpDeliveryChannel.EMAIL -> draft.emailGatewayEndpoint
        }
        val provider = when (channel) {
            OtpDeliveryChannel.SMS -> draft.smsProviderName
            OtpDeliveryChannel.WHATSAPP -> draft.whatsappProviderName
            OtpDeliveryChannel.CALL -> draft.callProviderName
            OtpDeliveryChannel.EMAIL -> draft.emailProviderName
        }
        vm.ownerVerifyAndToggleOtpChannel(
            channel = channel,
            targetEnabled = targetOn,
            endpointOverride = endpoint,
            providerName = provider
        ) { res ->
            res.onSuccess { updated ->
                draft = updated
                saveIsError = false
                saveFeedback = if (isBn) {
                    "${channel.id} সেটিংস সংরক্ষিত ও আপডেট হয়েছে।"
                } else {
                    "${channel.id} setting updated and saved."
                }
            }.onFailure { err ->
                saveIsError = true
                saveFeedback = err.message ?: if (isBn) {
                    "${channel.id} চালু করার আগে কার্যকর গেটওয়ে সংযোগ যাচাই করুন।"
                } else {
                    "Verify a live ${channel.id} gateway before enabling."
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OwnerNavyBg)
            .padding(12.dp)
            .testTag("owner_registration_auth_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Cosmic Owner Control Panel Header
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Transparent,
            border = BorderStroke(1.2.dp, OwnerPurpleNeon.copy(alpha = 0.75f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF0F172A))
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = OwnerCyanNeon,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "অ্যাকাউন্ট নিবন্ধন ও সাইন-ইন নিয়ন্ত্রণ" else "Account Registration & Sign-In Control",
                        color = OwnerTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isBn) {
                            "সব নিবন্ধন, লগইন, যাচাইকরণ মাধ্যম (SMS/WhatsApp/Email/Call), পিন ও নিরাপত্তা মালিকের নিয়ন্ত্রণে"
                        } else {
                            "Full Owner governance for Registration, Login, Verified OTP Gateways, PIN & Anti-Duplicate Security"
                        },
                        color = OwnerTextMuted,
                        fontSize = 11.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        saveFeedback?.let { msg ->
            val bannerColor = if (saveIsError) OwnerRedOff else OwnerGreenActive
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bannerColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, bannerColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (saveIsError) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = bannerColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(msg, color = OwnerTextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { saveFeedback = null }) {
                        Text(if (isBn) "বন্ধ করুন" else "Close")
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 640.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = OwnerNavySidebar,
                        border = BorderStroke(1.dp, OwnerBorderBlue),
                        modifier = Modifier
                            .width(210.dp)
                            .fillMaxHeight()
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("owner_auth_subtabs_list")
                        ) {
                            itemsIndexed(subTabs, key = { _, it -> it.index }) { _, tab ->
                                val selected = selectedSubTab == tab.index
                                Surface(
                                    onClick = { selectedSubTab = tab.index },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) tab.accent.copy(alpha = 0.22f) else Color.Transparent,
                                    border = if (selected) BorderStroke(1.dp, tab.accent) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 46.dp)
                                        .testTag("owner_auth_subtab_${tab.index}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(tab.icon, contentDescription = tab.title, tint = tab.accent, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = tab.title,
                                            color = if (selected) Color.White else OwnerTextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        OwnerAuthSubSectionBody(
                            selectedSubTab = selectedSubTab,
                            vm = vm,
                            reg = reg,
                            language = language,
                            isBn = isBn,
                            draft = draft,
                            onDraftChange = { draft = it },
                            onToggleGatewayChannel = verifyAndToggleChannel,
                            onLockedAttempt = { lockMsg ->
                                saveIsError = true
                                saveFeedback = lockMsg
                            },
                            countryRules = countryRules,
                            deliveryLogs = deliveryLogs,
                            usageReport = usageReport,
                            onSaveConfig = {
                                vm.ownerUpdateAuthGovernanceConfig(draft)
                                saveIsError = false
                                saveFeedback = if (isBn) {
                                    "নিবন্ধন ও যাচাইকরণ সেটিংস সফলভাবে সংরক্ষিত হয়েছে।"
                                } else {
                                    "Account registration & sign-in settings saved."
                                }
                            }
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("owner_auth_subtabs_list")
                    ) {
                        itemsIndexed(subTabs, key = { _, it -> it.index }) { _, tab ->
                            FilterChip(
                                selected = selectedSubTab == tab.index,
                                onClick = { selectedSubTab = tab.index },
                                leadingIcon = {
                                    Icon(tab.icon, contentDescription = null, tint = tab.accent, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(tab.title, maxLines = 1) },
                                modifier = Modifier.testTag("owner_auth_subtab_${tab.index}")
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        OwnerAuthSubSectionBody(
                            selectedSubTab = selectedSubTab,
                            vm = vm,
                            reg = reg,
                            language = language,
                            isBn = isBn,
                            draft = draft,
                            onDraftChange = { draft = it },
                            onToggleGatewayChannel = verifyAndToggleChannel,
                            onLockedAttempt = { lockMsg ->
                                saveIsError = true
                                saveFeedback = lockMsg
                            },
                            countryRules = countryRules,
                            deliveryLogs = deliveryLogs,
                            usageReport = usageReport,
                            onSaveConfig = {
                                vm.ownerUpdateAuthGovernanceConfig(draft)
                                saveIsError = false
                                saveFeedback = if (isBn) {
                                    "নিবন্ধন ও যাচাইকরণ সেটিংস সফলভাবে সংরক্ষিত হয়েছে।"
                                } else {
                                    "Account registration & sign-in settings saved."
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerAuthSubSectionBody(
    selectedSubTab: Int,
    vm: TuboxViewModel,
    reg: RegistrationUiStrings,
    language: AppLanguage,
    isBn: Boolean,
    draft: AuthGovernanceConfigEntity,
    onDraftChange: (AuthGovernanceConfigEntity) -> Unit,
    onToggleGatewayChannel: (OtpDeliveryChannel, Boolean) -> Unit,
    onLockedAttempt: (String) -> Unit,
    countryRules: List<CountryAuthRuleEntity>,
    deliveryLogs: List<AuthOtpDeliveryLogEntity>,
    usageReport: AuthUsageCostReport,
    onSaveConfig: () -> Unit
) {
    when (selectedSubTab) {
        0 -> OwnerAllAuthControlsTab(isBn, draft, onDraftChange, onToggleGatewayChannel, onLockedAttempt, onSaveConfig)
        1 -> OwnerSmsOtpSettingsTab(vm, reg, isBn, draft, onDraftChange, onToggleGatewayChannel, usageReport, onSaveConfig)
        2 -> OwnerWhatsappOtpSettingsTab(vm, reg, isBn, draft, onDraftChange, onToggleGatewayChannel, usageReport, onSaveConfig)
        3 -> OwnerCallOtpSettingsTab(vm, reg, isBn, draft, onDraftChange, onToggleGatewayChannel, usageReport, onSaveConfig)
        4 -> OwnerEmailOtpSettingsTab(vm, reg, isBn, draft, onDraftChange, onToggleGatewayChannel, usageReport, onSaveConfig)
        5 -> OwnerCountryRulesTab(vm, reg, language, isBn, draft, countryRules)
        else -> OwnerAuthUsageReportsTab(isBn, draft, onDraftChange, onSaveConfig, usageReport, deliveryLogs)
    }
}

@Composable
private fun OwnerAllAuthControlsTab(
    isBn: Boolean,
    draft: AuthGovernanceConfigEntity,
    onDraftChange: (AuthGovernanceConfigEntity) -> Unit,
    onToggleGatewayChannel: (OtpDeliveryChannel, Boolean) -> Unit,
    onLockedAttempt: (String) -> Unit,
    onSaveConfig: () -> Unit
) {
    val lockedMsg = if (isBn) {
        "এটি বাধ্যতামূলক নিরাপত্তা সুরক্ষা — কোনোভাবেই বন্ধ করা যাবে না।"
    } else {
        "Mandatory security protection cannot be disabled."
    }
    LazyColumn(
        modifier = Modifier.testTag("owner_all_controls_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            OwnerAuthSectionCard(
                title = if (isBn) "নিবন্ধন ও লগইন পদ্ধতি নিয়ন্ত্রণ" else "Registration & Sign-In Methods",
                accent = OwnerCyanNeon
            ) {
                OwnerAuthSwitchRow(
                    title = if (isBn) "১. মোবাইল নম্বর দিয়ে নিবন্ধন" else "1. Registration via Mobile Number",
                    subtitle = if (isBn) "নতুন ব্যবহারকারীরা মোবাইল নম্বর ও পিন দিয়ে অ্যাকাউন্ট খুলতে পারবে" else "Allow new users to register with mobile number and PIN",
                    checked = draft.mobileRegistrationEnabled,
                    tag = "owner_toggle_mobile_reg",
                    isBn = isBn,
                    onCheckedChange = { onDraftChange(draft.copy(mobileRegistrationEnabled = it)) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "২. Google Account দিয়ে নিবন্ধন" else "2. Registration via Google Account",
                    subtitle = if (isBn) "ডিভাইসের যাচাইকৃত Google অ্যাকাউন্ট দিয়ে দ্রুত নিবন্ধন" else "Allow new registration using device CredentialManager Google Account",
                    checked = draft.googleRegistrationEnabled,
                    tag = "owner_toggle_google_reg",
                    isBn = isBn,
                    onCheckedChange = { onDraftChange(draft.copy(googleRegistrationEnabled = it)) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "৩. আন্তর্জাতিক দেশের কোড নির্বাচন" else "3. International Country Code Picker",
                    subtitle = if (isBn) "বন্ধ থাকলে ডিফল্ট দেশের কোড (+880) ব্যবহার হবে; চালু থাকলে যেকোনো দেশ নির্বাচন করা যাবে" else "When OFF, uses default dial code; when ON, shows global country picker",
                    checked = draft.internationalCountryCodeEnabled,
                    tag = "owner_toggle_intl_country_code",
                    isBn = isBn,
                    onCheckedChange = { onDraftChange(draft.copy(internationalCountryCodeEnabled = it)) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "১১. মোবাইল PIN দিয়ে লগইন" else "11. Login with Mobile PIN",
                    checked = draft.mobilePinLoginEnabled,
                    tag = "owner_toggle_mobile_login",
                    isBn = isBn,
                    onCheckedChange = { onDraftChange(draft.copy(mobilePinLoginEnabled = it)) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "১২. Google দিয়ে লগইন" else "12. Login with Google",
                    checked = draft.googleLoginEnabled,
                    tag = "owner_toggle_google_login",
                    isBn = isBn,
                    onCheckedChange = { onDraftChange(draft.copy(googleLoginEnabled = it)) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "১০. PIN পুনরুদ্ধার" else "10. PIN Recovery (Reset via OTP)",
                    checked = draft.pinRecoveryEnabled,
                    tag = "owner_toggle_pin_recovery",
                    isBn = isBn,
                    onCheckedChange = { onDraftChange(draft.copy(pinRecoveryEnabled = it)) }
                )
            }
        }

        item {
            OwnerAuthSectionCard(
                title = if (isBn) "যাচাইকরণ মাধ্যম (গেটওয়ে যাচাই বাধ্যতামূলক)" else "OTP Delivery Channels (Verified Gateway Required)",
                accent = OwnerGreenActive
            ) {
                Text(
                    text = if (isBn) {
                        "সতর্কতা: SMS, হোয়াটসঅ্যাপ, ইমেইল বা ফোন কল চালু করতে কার্যকর HTTPS গেটওয়ে সার্ভার যাচাই সফল হওয়া বাধ্যতামূলক।"
                    } else {
                        "Notice: Enabling SMS, WhatsApp, Email, or Voice Call requires a verified live HTTPS gateway endpoint."
                    },
                    color = OwnerTextMuted,
                    fontSize = 11.5.sp
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "৪. মোবাইল SMS যাচাইকরণ" else "4. Mobile SMS Verification",
                    subtitle = gatewayStatusLabel(isBn, draft.smsGatewayVerified, draft.smsGatewayEndpoint),
                    checked = draft.smsEnabled,
                    tag = "owner_toggle_sms",
                    isBn = isBn,
                    onCheckedChange = { onToggleGatewayChannel(OtpDeliveryChannel.SMS, it) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "৫. হোয়াটসঅ্যাপ যাচাইকরণ" else "5. WhatsApp Verification",
                    subtitle = gatewayStatusLabel(isBn, draft.whatsappGatewayVerified, draft.whatsappBusinessEndpoint),
                    checked = draft.whatsappEnabled,
                    tag = "owner_toggle_whatsapp",
                    isBn = isBn,
                    onCheckedChange = { onToggleGatewayChannel(OtpDeliveryChannel.WHATSAPP, it) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "৬. ইমেইল যাচাইকরণ (Gmail / Email)" else "6. Email Verification (Gmail / Email)",
                    subtitle = gatewayStatusLabel(isBn, draft.emailGatewayVerified, draft.emailGatewayEndpoint),
                    checked = draft.emailOtpEnabled,
                    tag = "owner_toggle_email",
                    isBn = isBn,
                    onCheckedChange = { onToggleGatewayChannel(OtpDeliveryChannel.EMAIL, it) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "৭. ফোন কল যাচাইকরণ" else "7. Phone Call Verification",
                    subtitle = gatewayStatusLabel(isBn, draft.callGatewayVerified, draft.callGatewayEndpoint),
                    checked = draft.voiceCallEnabled,
                    tag = "owner_toggle_call",
                    isBn = isBn,
                    onCheckedChange = { onToggleGatewayChannel(OtpDeliveryChannel.CALL, it) }
                )
            }
        }

        item {
            OwnerAuthSectionCard(
                title = if (isBn) "বাধ্যতামূলক নিরাপত্তা ও প্রতিবেদন নিয়ন্ত্রণ" else "Mandatory Security & Reporting Controls",
                accent = Color(0xFFFACC15)
            ) {
                OwnerAuthSwitchRow(
                    title = if (isBn) "৮. পাঁচ সংখ্যার OTP" else "8. 5-Digit OTP Verification",
                    subtitle = if (isBn) "বাধ্যতামূলক নিরাপত্তা: সর্বদা চালু থাকে" else "Mandatory security: always enforced",
                    checked = true,
                    locked = true,
                    tag = "owner_toggle_five_digit_otp",
                    isBn = isBn,
                    onCheckedChange = { onLockedAttempt(lockedMsg) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "৯. PIN তৈরি ও নিরাপত্তা" else "9. PIN Creation & Security",
                    subtitle = if (isBn) "বাধ্যতামূলক নিরাপত্তা: এনক্রিপ্টেড হ্যাশ সহ পিন" else "Mandatory security: salted PBKDF2 PIN hash",
                    checked = true,
                    locked = true,
                    tag = "owner_toggle_pin_security",
                    isBn = isBn,
                    onCheckedChange = { onLockedAttempt(lockedMsg) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "১৩. একই পরিচয়ে ডুপ্লিকেট অ্যাকাউন্ট প্রতিরোধ" else "13. Duplicate Account Prevention",
                    subtitle = if (isBn) "বাধ্যতামূলক নিরাপত্তা: একই নম্বর/গুগল/ইমেইল ব্লক করে" else "Mandatory security: blocks duplicate phone/Google/email",
                    checked = true,
                    locked = true,
                    tag = "owner_toggle_duplicate_prevention",
                    isBn = isBn,
                    onCheckedChange = { onLockedAttempt(lockedMsg) }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "১৪. নিবন্ধন প্রতিবেদন ও লগ" else "14. Registration Reports & Logs",
                    subtitle = if (isBn) "চালু থাকলে প্রতিবেদন ট্যাবে বিস্তারিত OTP ও নিবন্ধন লগ দেখাবে" else "Shows live OTP telemetry and registration logs when ON",
                    checked = draft.registrationReportsLogsEnabled,
                    tag = "owner_toggle_reports_logs",
                    isBn = isBn,
                    onCheckedChange = { onDraftChange(draft.copy(registrationReportsLogsEnabled = it)) }
                )
                HorizontalDivider(color = OwnerBorderBlue)
                OwnerAuthSwitchRow(
                    title = if (isBn) "নতুন ডিভাইস / সন্দেহজনক সাইন-ইনে বাধ্যতামূলক OTP" else "Require 5-Digit OTP on New Device Sign-In",
                    checked = draft.requireOtpOnNewDeviceSignIn,
                    tag = "owner_toggle_new_device_otp",
                    isBn = isBn,
                    onCheckedChange = { onDraftChange(draft.copy(requireOtpOnNewDeviceSignIn = it)) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerAuthIntField(
                        label = if (isBn) "OTP মেয়াদ (মিনিট)" else "Expiry (min)",
                        value = draft.otpExpiryMinutes,
                        modifier = Modifier.weight(1f),
                        tag = "owner_otp_expiry_input",
                        onValueChange = { v -> onDraftChange(draft.copy(otpExpiryMinutes = v.coerceIn(1, 30))) }
                    )
                    OwnerAuthIntField(
                        label = if (isBn) "রিসেন্ড বিরতি (সেকেন্ড)" else "Cooldown (sec)",
                        value = draft.resendCooldownSeconds,
                        modifier = Modifier.weight(1f),
                        tag = "owner_otp_cooldown_input",
                        onValueChange = { v -> onDraftChange(draft.copy(resendCooldownSeconds = v.coerceIn(15, 300))) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerAuthIntField(
                        label = if (isBn) "দৈনিক সীমা (প্রতি নম্বর)" else "Daily Limit / Number",
                        value = draft.dailyOtpLimitPerNumber,
                        modifier = Modifier.weight(1f),
                        tag = "owner_otp_daily_limit_input",
                        onValueChange = { v -> onDraftChange(draft.copy(dailyOtpLimitPerNumber = v.coerceIn(1, 50))) }
                    )
                    OwnerAuthIntField(
                        label = if (isBn) "ভুল PIN সীমা (সতর্কতা)" else "Suspicious PIN Threshold",
                        value = draft.suspiciousAttemptThreshold,
                        modifier = Modifier.weight(1f),
                        tag = "owner_suspicious_threshold_input",
                        onValueChange = { v -> onDraftChange(draft.copy(suspiciousAttemptThreshold = v.coerceIn(1, 10))) }
                    )
                }
                OwnerSaveButton(
                    label = if (isBn) "সেটিংস সংরক্ষণ করুন" else "Save Settings",
                    onClick = onSaveConfig
                )
            }
        }
        item {
            OwnerAuthSectionCard(
                title = if (isBn) "নিরাপত্তা ও সার্ভার গোপন চাবি নির্দেশনা" else "Server Secrets Policy",
                accent = OwnerGreenActive
            ) {
                Text(
                    text = if (isBn) {
                        "Twilio Auth Token, WhatsApp Cloud Token ও SMTP পাসওয়ার্ড শুধুমাত্র সার্ভার-সাইড Firebase Secrets / .env ফাইলে নিরাপদ থাকে — অ্যাপ UI বা ডেটাবেজে কখনো সংরক্ষণ হয় না।"
                    } else {
                        "Gateway tokens (Twilio, WhatsApp Cloud, SMTP passwords) remain strictly server-side in Cloud Functions Secrets / .env and are never stored in Firestore or client state."
                    },
                    color = OwnerTextMuted,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun OwnerSmsOtpSettingsTab(
    vm: TuboxViewModel,
    reg: RegistrationUiStrings,
    isBn: Boolean,
    draft: AuthGovernanceConfigEntity,
    onDraftChange: (AuthGovernanceConfigEntity) -> Unit,
    onToggleGatewayChannel: (OtpDeliveryChannel, Boolean) -> Unit,
    report: AuthUsageCostReport,
    onSaveConfig: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            OwnerAuthSectionCard(title = if (isBn) "SMS ও OTP সেটিংস" else "SMS & OTP Settings", accent = Color(0xFF38BDF8)) {
                OwnerGatewayProbeRow(
                    vm = vm,
                    isBn = isBn,
                    channel = OtpDeliveryChannel.SMS,
                    endpoint = draft.smsGatewayEndpoint,
                    isVerified = draft.smsGatewayVerified,
                    isEnabled = draft.smsEnabled
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "মোবাইল SMS যাচাইকরণ চালু" else "Enable Mobile SMS Verification",
                    checked = draft.smsEnabled,
                    isBn = isBn,
                    onCheckedChange = { onToggleGatewayChannel(OtpDeliveryChannel.SMS, it) }
                )
                OutlinedTextField(
                    value = draft.smsProviderName,
                    onValueChange = { onDraftChange(draft.copy(smsProviderName = it)) },
                    label = { Text(if (isBn) "প্রোভাইডার (যেমন: TWILIO / FIREBASE_FUNCTIONS)" else "Provider Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.smsGatewayEndpoint,
                    onValueChange = { onDraftChange(draft.copy(smsGatewayEndpoint = it)) },
                    label = { Text(if (isBn) "সার্ভার HTTPS রিলে URL (টোকেন নয়)" else "HTTPS Relay Endpoint URL (no secret)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("owner_sms_endpoint_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.smsSenderId,
                        onValueChange = { onDraftChange(draft.copy(smsSenderId = it)) },
                        label = { Text(if (isBn) "সেন্ডার আইডি" else "Sender ID") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OwnerAuthDoubleField(
                        label = if (isBn) "প্রতি SMS খরচ ($)" else "Unit Cost ($)",
                        value = draft.smsUnitCostUsd,
                        modifier = Modifier.weight(1f),
                        onValueChange = { onDraftChange(draft.copy(smsUnitCostUsd = it)) }
                    )
                }
                Text(
                    text = if (isBn) {
                        "প্রেরিত: ${report.smsSent} • ব্যর্থ/কনফিগারহীন: ${report.smsFailed} • মোট আনুমানিক খরচ: $${formatUsd(report.smsCostUsd)}"
                    } else {
                        "Sent: ${report.smsSent} • Failed: ${report.smsFailed} • Total Cost: $${formatUsd(report.smsCostUsd)}"
                    },
                    color = OwnerCyanNeon,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OwnerSaveButton(label = if (isBn) "সেটিংস সংরক্ষণ করুন" else "Save Settings", onClick = onSaveConfig)
            }
        }
        item {
            OwnerTestOtpDispatchCard(
                vm = vm,
                reg = reg,
                isBn = isBn,
                channel = OtpDeliveryChannel.SMS,
                defaultPlaceholder = "01712345678",
                isEmail = false
            )
        }
    }
}

@Composable
private fun OwnerWhatsappOtpSettingsTab(
    vm: TuboxViewModel,
    reg: RegistrationUiStrings,
    isBn: Boolean,
    draft: AuthGovernanceConfigEntity,
    onDraftChange: (AuthGovernanceConfigEntity) -> Unit,
    onToggleGatewayChannel: (OtpDeliveryChannel, Boolean) -> Unit,
    report: AuthUsageCostReport,
    onSaveConfig: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            OwnerAuthSectionCard(title = if (isBn) "হোয়াটসঅ্যাপ সেটিংস" else "WhatsApp Settings", accent = OwnerGreenActive) {
                OwnerGatewayProbeRow(
                    vm = vm,
                    isBn = isBn,
                    channel = OtpDeliveryChannel.WHATSAPP,
                    endpoint = draft.whatsappBusinessEndpoint,
                    isVerified = draft.whatsappGatewayVerified,
                    isEnabled = draft.whatsappEnabled
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "হোয়াটসঅ্যাপ যাচাইকরণ চালু" else "Enable WhatsApp Verification",
                    checked = draft.whatsappEnabled,
                    isBn = isBn,
                    onCheckedChange = { onToggleGatewayChannel(OtpDeliveryChannel.WHATSAPP, it) }
                )
                OutlinedTextField(
                    value = draft.whatsappProviderName,
                    onValueChange = { onDraftChange(draft.copy(whatsappProviderName = it)) },
                    label = { Text(if (isBn) "প্রোভাইডার" else "WhatsApp Provider") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.whatsappBusinessEndpoint,
                    onValueChange = { onDraftChange(draft.copy(whatsappBusinessEndpoint = it)) },
                    label = { Text(if (isBn) "Business API রিলে URL" else "WhatsApp Business Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("owner_whatsapp_endpoint_input")
                )
                OutlinedTextField(
                    value = draft.whatsappTemplateName,
                    onValueChange = { onDraftChange(draft.copy(whatsappTemplateName = it)) },
                    label = { Text(if (isBn) "অনুমোদিত টেমপ্লেট নাম" else "Approved Template Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.whatsappTemplateBody,
                    onValueChange = { onDraftChange(draft.copy(whatsappTemplateBody = it)) },
                    label = { Text(if (isBn) "বার্তা টেমপ্লেট ({{1}} = ৫ সংখ্যার কোড)" else "Message Template ({{1}} = 5-digit code)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.whatsappSupportedCountriesCsv,
                        onValueChange = { onDraftChange(draft.copy(whatsappSupportedCountriesCsv = it)) },
                        label = { Text(if (isBn) "সমর্থিত দেশ (ISO বা ALL)" else "Supported Countries CSV") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OwnerAuthDoubleField(
                        label = if (isBn) "প্রতি মেসেজ ($)" else "Unit Cost ($)",
                        value = draft.whatsappUnitCostUsd,
                        modifier = Modifier.weight(1f),
                        onValueChange = { onDraftChange(draft.copy(whatsappUnitCostUsd = it)) }
                    )
                }
                Text(
                    text = if (isBn) {
                        "প্রেরিত: ${report.whatsappSent} • ব্যর্থ: ${report.whatsappFailed} • খরচ: $${formatUsd(report.whatsappCostUsd)}"
                    } else {
                        "Sent: ${report.whatsappSent} • Failed: ${report.whatsappFailed} • Cost: $${formatUsd(report.whatsappCostUsd)}"
                    },
                    color = OwnerGreenActive,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OwnerSaveButton(label = if (isBn) "সেটিংস সংরক্ষণ করুন" else "Save Settings", onClick = onSaveConfig)
            }
        }
        item {
            OwnerTestOtpDispatchCard(
                vm = vm,
                reg = reg,
                isBn = isBn,
                channel = OtpDeliveryChannel.WHATSAPP,
                defaultPlaceholder = "01712345678",
                isEmail = false
            )
        }
    }
}

@Composable
private fun OwnerCallOtpSettingsTab(
    vm: TuboxViewModel,
    reg: RegistrationUiStrings,
    isBn: Boolean,
    draft: AuthGovernanceConfigEntity,
    onDraftChange: (AuthGovernanceConfigEntity) -> Unit,
    onToggleGatewayChannel: (OtpDeliveryChannel, Boolean) -> Unit,
    report: AuthUsageCostReport,
    onSaveConfig: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            OwnerAuthSectionCard(title = if (isBn) "ফোন কল সেটিংস" else "Voice Call Settings", accent = Color(0xFFFB923C)) {
                OwnerGatewayProbeRow(
                    vm = vm,
                    isBn = isBn,
                    channel = OtpDeliveryChannel.CALL,
                    endpoint = draft.callGatewayEndpoint,
                    isVerified = draft.callGatewayVerified,
                    isEnabled = draft.voiceCallEnabled
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "ফোন কল যাচাইকরণ চালু" else "Enable Voice Call Verification",
                    checked = draft.voiceCallEnabled,
                    isBn = isBn,
                    onCheckedChange = { onToggleGatewayChannel(OtpDeliveryChannel.CALL, it) }
                )
                OutlinedTextField(
                    value = draft.callProviderName,
                    onValueChange = { onDraftChange(draft.copy(callProviderName = it)) },
                    label = { Text(if (isBn) "ভয়েস কল প্রোভাইডার" else "Voice Provider") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.callGatewayEndpoint,
                    onValueChange = { onDraftChange(draft.copy(callGatewayEndpoint = it)) },
                    label = { Text(if (isBn) "ভয়েস কল API রিলে URL" else "Voice Gateway Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("owner_call_endpoint_input")
                )
                OutlinedTextField(
                    value = draft.voiceCodeScriptTemplate,
                    onValueChange = { onDraftChange(draft.copy(voiceCodeScriptTemplate = it)) },
                    label = { Text(if (isBn) "কলের ভয়েস স্ক্রিপ্ট ({{1}} = ৫ সংখ্যা)" else "Spoken Script ({{1}} = 5 digits)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.callSupportedCountriesCsv,
                        onValueChange = { onDraftChange(draft.copy(callSupportedCountriesCsv = it)) },
                        label = { Text(if (isBn) "সমর্থিত দেশ CSV" else "Supported Countries") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OwnerAuthIntField(
                        label = if (isBn) "বিরতি (সেকেন্ড)" else "Cooldown (sec)",
                        value = draft.callCooldownSeconds,
                        modifier = Modifier.weight(0.9f),
                        onValueChange = { v -> onDraftChange(draft.copy(callCooldownSeconds = v.coerceIn(30, 600))) }
                    )
                    OwnerAuthDoubleField(
                        label = if (isBn) "কল খরচ ($)" else "Cost ($)",
                        value = draft.callUnitCostUsd,
                        modifier = Modifier.weight(0.9f),
                        onValueChange = { onDraftChange(draft.copy(callUnitCostUsd = it)) }
                    )
                }
                Text(
                    text = if (isBn) {
                        "সম্পন্ন কল: ${report.callSent} • ব্যর্থ: ${report.callFailed} • খরচ: $${formatUsd(report.callCostUsd)}"
                    } else {
                        "Calls Sent: ${report.callSent} • Failed: ${report.callFailed} • Cost: $${formatUsd(report.callCostUsd)}"
                    },
                    color = Color(0xFFFB923C),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OwnerSaveButton(label = if (isBn) "সেটিংস সংরক্ষণ করুন" else "Save Settings", onClick = onSaveConfig)
            }
        }
        item {
            OwnerTestOtpDispatchCard(
                vm = vm,
                reg = reg,
                isBn = isBn,
                channel = OtpDeliveryChannel.CALL,
                defaultPlaceholder = "01712345678",
                isEmail = false
            )
        }
    }
}

@Composable
private fun OwnerEmailOtpSettingsTab(
    vm: TuboxViewModel,
    reg: RegistrationUiStrings,
    isBn: Boolean,
    draft: AuthGovernanceConfigEntity,
    onDraftChange: (AuthGovernanceConfigEntity) -> Unit,
    onToggleGatewayChannel: (OtpDeliveryChannel, Boolean) -> Unit,
    report: AuthUsageCostReport,
    onSaveConfig: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            OwnerAuthSectionCard(title = if (isBn) "ইমেইল সেটিংস" else "Email Settings", accent = Color(0xFFE879F9)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = OwnerPurpleNeon.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, OwnerPurpleNeon.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBn) {
                            "নিবন্ধন নীতি: ২য় ধাপে মোবাইল/পিন দেওয়ার পর ৩য় ধাপে জিমেইল/ইমেইল নির্বাচন করলেই কেবল ইমেইল ঠিকানা চাওয়া হবে।"
                        } else {
                            "Registration Policy: Email is only requested in Step 3 if the user selects Gmail / Email verification."
                        },
                        color = OwnerTextPrimary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OwnerGatewayProbeRow(
                    vm = vm,
                    isBn = isBn,
                    channel = OtpDeliveryChannel.EMAIL,
                    endpoint = draft.emailGatewayEndpoint,
                    isVerified = draft.emailGatewayVerified,
                    isEnabled = draft.emailOtpEnabled
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "ইমেইল যাচাইকরণ চালু" else "Enable Email Verification",
                    checked = draft.emailOtpEnabled,
                    isBn = isBn,
                    onCheckedChange = { onToggleGatewayChannel(OtpDeliveryChannel.EMAIL, it) }
                )
                OutlinedTextField(
                    value = draft.emailProviderName,
                    onValueChange = { onDraftChange(draft.copy(emailProviderName = it)) },
                    label = { Text(if (isBn) "ইমেইল প্রোভাইডার" else "Email Provider") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.emailGatewayEndpoint,
                    onValueChange = { onDraftChange(draft.copy(emailGatewayEndpoint = it)) },
                    label = { Text(if (isBn) "SMTP / রিলে API URL" else "Email Relay Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("owner_email_endpoint_input")
                )
                OutlinedTextField(
                    value = draft.emailSubjectTemplate,
                    onValueChange = { onDraftChange(draft.copy(emailSubjectTemplate = it)) },
                    label = { Text(if (isBn) "ইমেইলের বিষয় (Subject)" else "Email Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.emailBodyTemplate,
                    onValueChange = { onDraftChange(draft.copy(emailBodyTemplate = it)) },
                    label = { Text(if (isBn) "ইমেইলের বডি টেমপ্লেট" else "Email Body Template") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerAuthIntField(
                        label = if (isBn) "মেয়াদ (মিনিট)" else "Expiry (min)",
                        value = draft.emailOtpExpiryMinutes,
                        modifier = Modifier.weight(1f),
                        onValueChange = { v -> onDraftChange(draft.copy(emailOtpExpiryMinutes = v.coerceIn(1, 30))) }
                    )
                    OwnerAuthDoubleField(
                        label = if (isBn) "প্রতি ইমেইল ($)" else "Unit Cost ($)",
                        value = draft.emailUnitCostUsd,
                        modifier = Modifier.weight(1f),
                        onValueChange = { onDraftChange(draft.copy(emailUnitCostUsd = it)) }
                    )
                }
                Text(
                    text = if (isBn) {
                        "প্রেরিত: ${report.emailSent} • ব্যর্থ: ${report.emailFailed} • খরচ: $${formatUsd(report.emailCostUsd)}"
                    } else {
                        "Sent: ${report.emailSent} • Failed: ${report.emailFailed} • Cost: $${formatUsd(report.emailCostUsd)}"
                    },
                    color = Color(0xFFE879F9),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OwnerSaveButton(label = if (isBn) "সেটিংস সংরক্ষণ করুন" else "Save Settings", onClick = onSaveConfig)
            }
        }
        item {
            OwnerTestOtpDispatchCard(
                vm = vm,
                reg = reg,
                isBn = isBn,
                channel = OtpDeliveryChannel.EMAIL,
                defaultPlaceholder = "verified-user@gmail.com",
                isEmail = true
            )
        }
    }
}

@Composable
private fun OwnerCountryRulesTab(
    vm: TuboxViewModel,
    reg: RegistrationUiStrings,
    language: AppLanguage,
    isBn: Boolean,
    governance: AuthGovernanceConfigEntity,
    countryRules: List<CountryAuthRuleEntity>
) {
    val countries = remember { CountryDialCodeCatalog.entries }
    var selectedCountryIso by remember { mutableStateOf("BD") }
    var searchQuery by remember { mutableStateOf("") }

    val existingRule = remember(countryRules, selectedCountryIso) {
        countryRules.firstOrNull { it.countryIso.equals(selectedCountryIso, ignoreCase = true) }
    }
    var smsOn by remember(existingRule, selectedCountryIso) { mutableStateOf(existingRule?.smsEnabled ?: true) }
    var waOn by remember(existingRule, selectedCountryIso) { mutableStateOf(existingRule?.whatsappEnabled ?: false) }
    var callOn by remember(existingRule, selectedCountryIso) { mutableStateOf(existingRule?.callEnabled ?: false) }
    var emailOn by remember(existingRule, selectedCountryIso) { mutableStateOf(existingRule?.emailEnabled ?: false) }
    var primaryChannel by remember(existingRule, selectedCountryIso) {
        mutableStateOf(OtpDeliveryChannel.fromId(existingRule?.primaryChannel ?: "SMS"))
    }
    var fallbackOrderCsv by remember(existingRule, selectedCountryIso) {
        mutableStateOf(existingRule?.fallbackOrderCsv ?: "WHATSAPP,CALL,EMAIL")
    }

    val draftRule = CountryAuthRuleEntity(
        countryIso = selectedCountryIso,
        smsEnabled = smsOn,
        whatsappEnabled = waOn,
        callEnabled = callOn,
        emailEnabled = emailOn,
        primaryChannel = primaryChannel.id,
        fallbackOrderCsv = fallbackOrderCsv
    )
    val previewPolicy = remember(governance, draftRule, selectedCountryIso) {
        OtpChannelPolicyResolver.resolveAvailableChannels(
            governance = governance,
            countryRule = draftRule,
            countryIso = selectedCountryIso,
            hasVerifiedEmail = true
        )
    }

    val filteredCountries = remember(searchQuery, countries) {
        if (searchQuery.isBlank()) countries else CountryDialCodeCatalog.search(searchQuery)
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            OwnerAuthSectionCard(title = reg.ownerTabCountries, accent = Color(0xFFFACC15)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(reg.searchCountryHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filteredCountries, key = { it.isoCode }) { entry ->
                        val isSelected = entry.isoCode.equals(selectedCountryIso, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCountryIso = entry.isoCode },
                            label = { Text("${entry.flagEmoji} ${entry.isoCode} (${entry.dialCode})") },
                            modifier = Modifier.testTag("owner_country_chip_${entry.isoCode}")
                        )
                    }
                }

                val selectedEntry = CountryDialCodeCatalog.findByIso(selectedCountryIso)
                Text(
                    text = "${selectedEntry?.flagEmoji ?: "\uD83C\uDF0D"} ${selectedEntry?.localizedName(language.code) ?: selectedCountryIso} ($selectedCountryIso)",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )

                OwnerAuthSwitchRow(
                    title = if (isBn) "এই দেশে SMS চালু" else "SMS Enabled in Country",
                    checked = smsOn,
                    onCheckedChange = { smsOn = it }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "এই দেশে WhatsApp চালু" else "WhatsApp Enabled in Country",
                    checked = waOn,
                    onCheckedChange = { waOn = it }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "এই দেশে Call চালু" else "Call Enabled in Country",
                    checked = callOn,
                    onCheckedChange = { callOn = it }
                )
                OwnerAuthSwitchRow(
                    title = if (isBn) "এই দেশে Email (যাচাইকৃত) চালু" else "Verified Email OTP Enabled in Country",
                    checked = emailOn,
                    onCheckedChange = { emailOn = it }
                )

                Text(
                    text = if (isBn) "প্রধান পদ্ধতি নির্বাচন করুন:" else "Primary Channel:",
                    color = OwnerTextMuted,
                    fontSize = 12.sp
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OtpDeliveryChannel.entries, key = { it.id }) { ch ->
                        FilterChip(
                            selected = primaryChannel == ch,
                            onClick = { primaryChannel = ch },
                            label = { Text(ch.id) }
                        )
                    }
                }

                OutlinedTextField(
                    value = fallbackOrderCsv,
                    onValueChange = { fallbackOrderCsv = it },
                    label = { Text(if (isBn) "বিকল্প ক্রম (Fallback CSV)" else "Fallback Channel Order CSV") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = OwnerNavyBg,
                    border = BorderStroke(1.dp, OwnerBorderBlue),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isBn) "ব্যবহারকারীর পর্দায় দৃশ্যমান পদ্ধতি:" else "Live User-Side Channels:",
                            color = OwnerTextMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            text = if (previewPolicy.availableChannels.isEmpty()) {
                                if (isBn) "কোনো পদ্ধতি সক্রিয় নেই (গ্লোবাল বা দেশীয়ভাবে বন্ধ)" else "None active (disabled globally or per country)"
                            } else {
                                previewPolicy.availableChannels.joinToString(" -> ") { ch ->
                                    if (ch == previewPolicy.primaryChannel) "${ch.id} (${reg.channelPrimaryBadge})" else ch.id
                                }
                            },
                            color = OwnerCyanNeon,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                Button(
                    onClick = { vm.ownerUpsertCountryAuthRule(draftRule) },
                    colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("owner_save_country_rule_btn")
                ) {
                    Text(reg.ownerSaveSettingsBtn, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun OwnerAuthUsageReportsTab(
    isBn: Boolean,
    draft: AuthGovernanceConfigEntity,
    onDraftChange: (AuthGovernanceConfigEntity) -> Unit,
    onSaveConfig: () -> Unit,
    report: AuthUsageCostReport,
    logs: List<AuthOtpDeliveryLogEntity>
) {
    val dateFormatter = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.US) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            OwnerAuthSectionCard(
                title = if (isBn) "১৪. নিবন্ধন প্রতিবেদন ও লগ" else "14. Registration Reports & Logs",
                accent = OwnerCyanNeon
            ) {
                OwnerAuthSwitchRow(
                    title = if (isBn) "নিবন্ধন প্রতিবেদন ও লগ চালু / বন্ধ" else "Registration Reports & Logs Enabled",
                    checked = draft.registrationReportsLogsEnabled,
                    isBn = isBn,
                    onCheckedChange = {
                        onDraftChange(draft.copy(registrationReportsLogsEnabled = it))
                    }
                )
                if (!draft.registrationReportsLogsEnabled) {
                    Text(
                        text = if (isBn) {
                            "প্রতিবেদন ও লগ বর্তমানে বন্ধ আছে। নিবন্ধন ও যাচাইকরণ লগ দেখতে সুইচটি চালু করে সংরক্ষণ করুন।"
                        } else {
                            "Registration Reports & Logs are currently OFF. Turn ON and save to inspect full metrics and OTP logs."
                        },
                        color = OwnerTextMuted,
                        fontSize = 12.sp
                    )
                }
                OwnerSaveButton(label = if (isBn) "সংরক্ষণ করুন" else "Save", onClick = onSaveConfig)
            }
        }
        if (draft.registrationReportsLogsEnabled) {
        item {
            OwnerAuthSectionCard(
                title = if (isBn) "নিবন্ধন ও যাচাইকরণ সারসংক্ষেপ (১০০% বাস্তব ডেটা)" else "Real Registration & Verification Metrics",
                accent = OwnerGreenActive
            ) {
                if (report.totalOtpAttempts == 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OwnerCyanNeon.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, OwnerCyanNeon.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isBn) {
                                "কোনো বাস্তব OTP পাঠানো না হলে এখানে সব সংখ্যা ও খরচ শূন্য (0) দেখাবে — কোনো ভুয়া বা অনুমানভিত্তিক ডেটা দেখানো হয় না।"
                            } else {
                                "Real telemetry only: metrics stay 0 until genuine OTP dispatches occur."
                            },
                            color = OwnerTextPrimary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerAuthKpiTile(
                        label = if (isBn) "মোট নিবন্ধিত" else "Total Users",
                        value = "${report.totalRegisteredUsers}",
                        accent = OwnerCyanNeon,
                        modifier = Modifier.weight(1f)
                    )
                    OwnerAuthKpiTile(
                        label = if (isBn) "মোবাইল" else "Mobile",
                        value = "${report.mobileRegisteredUsers}",
                        accent = OwnerGreenActive,
                        modifier = Modifier.weight(1f)
                    )
                    OwnerAuthKpiTile(
                        label = "Google",
                        value = "${report.googleRegisteredUsers}",
                        accent = Color(0xFF60A5FA),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerAuthKpiTile(
                        label = if (isBn) "সফল OTP" else "OTP Sent",
                        value = "${report.totalOtpSent}",
                        accent = OwnerGreenActive,
                        modifier = Modifier.weight(1f)
                    )
                    OwnerAuthKpiTile(
                        label = if (isBn) "ব্যর্থ / বন্ধ" else "Failed",
                        value = "${report.totalOtpFailed + report.totalOtpUnconfigured}",
                        accent = OwnerRedOff,
                        modifier = Modifier.weight(1f)
                    )
                    OwnerAuthKpiTile(
                        label = if (isBn) "মোট খরচ ($)" else "Total Cost ($)",
                        value = "$${formatUsd(report.totalCostUsd)}",
                        accent = Color(0xFFFACC15),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OwnerAuthKpiTile(
                        label = if (isBn) "আজকের খরচ" else "Daily Cost",
                        value = "$${formatUsd(report.dailyCostUsd)}",
                        accent = OwnerCyanNeon,
                        modifier = Modifier.weight(1f)
                    )
                    OwnerAuthKpiTile(
                        label = if (isBn) "৩০ দিনের খরচ" else "30d Cost",
                        value = "$${formatUsd(report.monthlyCostUsd)}",
                        accent = OwnerPurpleNeon,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            OwnerAuthSectionCard(
                title = if (isBn) "পদ্ধতি অনুযায়ী ব্যবহার ও খরচ" else "Channel Breakdown",
                accent = OwnerCyanNeon
            ) {
                ChannelMetricRow("SMS", report.smsSent, report.smsFailed, report.smsCostUsd, Color(0xFF38BDF8))
                ChannelMetricRow("WhatsApp", report.whatsappSent, report.whatsappFailed, report.whatsappCostUsd, OwnerGreenActive)
                ChannelMetricRow("Call", report.callSent, report.callFailed, report.callCostUsd, Color(0xFFFB923C))
                ChannelMetricRow("Email", report.emailSent, report.emailFailed, report.emailCostUsd, Color(0xFFE879F9))
            }
        }

        if (report.countryBreakdown.isNotEmpty()) {
            item {
                OwnerAuthSectionCard(
                    title = if (isBn) "দেশভিত্তিক প্রতিবেদন" else "Per-Country Usage & Cost",
                    accent = Color(0xFFFACC15)
                ) {
                    report.countryBreakdown.forEach { c ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(c.countryIso, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(
                                text = "Sent: ${c.totalSent} • Fail: ${c.totalFailedOrUnconfigured} • $${formatUsd(c.totalCostUsd)}",
                                color = OwnerTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        item {
            OwnerAuthSectionCard(
                title = if (isBn) "সাম্প্রতিক OTP লগ (${logs.size})" else "Recent OTP Logs (${logs.size})",
                accent = OwnerBorderBlue
            ) {
                if (logs.isEmpty()) {
                    Text(
                        text = if (isBn) "এখনো কোনো OTP লগ রেকর্ড হয়নি।" else "No OTP delivery logs recorded yet.",
                        color = OwnerTextMuted,
                        fontSize = 12.sp
                    )
                } else {
                    logs.take(25).forEach { log ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = OwnerNavyCardInner,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${log.channel} • ${log.countryIso} • ${log.phoneOrTargetMasked}",
                                        color = OwnerTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                    Text(
                                        text = log.status,
                                        color = if (log.status == "SENT") OwnerGreenActive else OwnerRedOff,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = "${log.purpose} • ${log.providerName} • $${formatUsd(log.unitCostUsd)} • ${dateFormatter.format(Date(log.createdAtMs))}",
                                    color = OwnerTextMuted,
                                    fontSize = 10.5.sp
                                )
                                if (log.errorDetail.isNotBlank()) {
                                    Text(log.errorDetail, color = Color(0xFFFCA5A5), fontSize = 10.5.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        } // end if (draft.registrationReportsLogsEnabled)
    }
}

@Composable
private fun OwnerTestOtpDispatchCard(
    vm: TuboxViewModel,
    reg: RegistrationUiStrings,
    isBn: Boolean,
    channel: OtpDeliveryChannel,
    defaultPlaceholder: String,
    isEmail: Boolean
) {
    var dialCode by remember { mutableStateOf("+880") }
    var target by remember { mutableStateOf("") }
    var lastTestResult by remember { mutableStateOf<String?>(null) }

    OwnerAuthSectionCard(
        title = if (isBn) "টেস্ট OTP পাঠিয়ে যাচাই করুন (${channel.id})" else "Send Test OTP (${channel.id})",
        accent = OwnerCyanNeon
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isEmail) {
                OutlinedTextField(
                    value = dialCode,
                    onValueChange = { dialCode = CountryDialCodeCatalog.sanitizeDialCodeInput(it) },
                    label = { Text(if (isBn) "কোড" else "Code") },
                    singleLine = true,
                    modifier = Modifier.width(96.dp)
                )
            }
            OutlinedTextField(
                value = target,
                onValueChange = { target = it },
                label = {
                    Text(if (isEmail) (if (isBn) "টেস্ট ইমেইল" else "Test Email") else reg.mobileNumberHint)
                },
                placeholder = { Text(defaultPlaceholder) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (isEmail) KeyboardType.Email else KeyboardType.Phone
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("owner_test_otp_target_input")
            )
        }
        Button(
            onClick = {
                val iso = CountryDialCodeCatalog.findByDialCode(dialCode)?.isoCode ?: "BD"
                vm.ownerSendTestOtp(
                    channel = channel,
                    countryDialCode = dialCode,
                    countryIso = iso,
                    targetPhoneOrEmail = target
                ) { res ->
                    lastTestResult = when (res.status) {
                        OtpDeliveryStatus.SENT -> reg.otpSentSuccess
                        OtpDeliveryStatus.GATEWAY_NOT_CONFIGURED -> reg.otpGatewayNotConfiguredNotice
                        else -> res.detailMessage.ifBlank { res.status.name }
                    }
                }
            },
            enabled = target.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = OwnerCyanNeon, contentColor = Color(0xFF001424)),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("owner_test_otp_send_btn_${channel.id}")
        ) {
            Text(
                text = if (isBn) "টেস্ট OTP পাঠান (${channel.id})" else "Send Test ${channel.id} OTP",
                fontWeight = FontWeight.ExtraBold
            )
        }
        lastTestResult?.let { msg ->
            Text(msg, color = OwnerTextPrimary, fontSize = 11.5.sp)
        }
    }
}

@Composable
private fun OwnerAuthSectionCard(
    title: String,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = OwnerNavyCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            content()
        }
    }
}

private fun gatewayStatusLabel(isBn: Boolean, verified: Boolean, endpoint: String): String {
    return when {
        verified -> if (isBn) "গেটওয়ে যাচাইকৃত" else "Gateway Verified"
        endpoint.isNotBlank() -> if (isBn) "URL আছে — সংযোগ যাচাই প্রয়োজন" else "URL entered — connectivity check needed"
        else -> if (isBn) "গেটওয়ে URL কনফিগার করা হয়নি" else "Gateway URL not configured"
    }
}

@Composable
private fun OwnerGatewayProbeRow(
    vm: TuboxViewModel,
    isBn: Boolean,
    channel: OtpDeliveryChannel,
    endpoint: String,
    isVerified: Boolean,
    isEnabled: Boolean
) {
    var probing by remember { mutableStateOf(false) }
    var probeDetail by remember { mutableStateOf<String?>(null) }

    val badgeColor = when {
        isVerified && isEnabled -> OwnerGreenActive
        isVerified -> OwnerCyanNeon
        else -> OwnerRedOff
    }
    val badgeText = when {
        isVerified && isEnabled -> if (isBn) "যাচাইকৃত ও চালু" else "Verified & ON"
        isVerified -> if (isBn) "যাচাইকৃত (বন্ধ)" else "Verified (OFF)"
        else -> if (isBn) "অযাচাইকৃত / বন্ধ" else "Unverified / OFF"
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = OwnerNavyCardInner,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "${channel.id} গেটওয়ে স্ট্যাটাস" else "${channel.id} Gateway Status",
                    color = OwnerTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, badgeColor)
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Button(
                onClick = {
                    probing = true
                    probeDetail = null
                    vm.ownerProbeOtpChannelGateway(channel, endpoint) { res ->
                        probing = false
                        probeDetail = res.fold(
                            onSuccess = { probe ->
                                when (probe) {
                                    is GatewayProbeResult.Verified ->
                                        if (isBn) "সফল: ${probe.detail}" else "Verified: ${probe.detail}"
                                    is GatewayProbeResult.Unconfigured ->
                                        if (isBn) "URL ফাঁকা — HTTPS গেটওয়ে দিন।" else "Missing HTTPS gateway URL."
                                    is GatewayProbeResult.Failed ->
                                        if (isBn) "ব্যর্থ: ${probe.reason}" else "Failed: ${probe.reason}"
                                }
                            },
                            onFailure = { err ->
                                if (isBn) "ব্যর্থ: ${err.message.orEmpty()}" else "Failed: ${err.message.orEmpty()}"
                            }
                        )
                    }
                },
                enabled = !probing,
                colors = ButtonDefaults.buttonColors(containerColor = OwnerCyanNeon, contentColor = Color(0xFF001424)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .testTag("owner_probe_gateway_btn_${channel.id}")
            ) {
                if (probing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF001424))
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = if (isBn) "গেটওয়ে সংযোগ যাচাই ও পরীক্ষা করুন" else "Verify Gateway Connectivity",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
            probeDetail?.let { msg ->
                Text(msg, color = OwnerTextPrimary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun OwnerAuthSwitchRow(
    title: String,
    checked: Boolean,
    tag: String = "",
    subtitle: String = "",
    locked: Boolean = false,
    isBn: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val pillColor = if (checked) OwnerGreenActive else OwnerRedOff
    val pillLabel = when {
        locked -> if (isBn) "সুরক্ষিত (ON)" else "Locked ON"
        checked -> if (isBn) "চালু (ON)" else "ON"
        else -> if (isBn) "বন্ধ (OFF)" else "OFF"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (locked) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = Color(0xFFFACC15),
                modifier = Modifier.size(16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = OwnerTextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = OwnerTextMuted, fontSize = 10.5.sp)
            }
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = pillColor.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, pillColor.copy(alpha = 0.7f))
        ) {
            Text(
                text = pillLabel,
                color = pillColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = OwnerGreenActive,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = OwnerRedOff.copy(alpha = 0.75f),
                uncheckedBorderColor = OwnerRedOff
            ),
            modifier = if (tag.isNotBlank()) Modifier.testTag(tag) else Modifier
        )
    }
}

@Composable
private fun OwnerAuthIntField(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    tag: String = "",
    onValueChange: (Int) -> Unit
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }
            text = digits
            digits.toIntOrNull()?.let(onValueChange)
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.let { if (tag.isNotBlank()) it.testTag(tag) else it }
    )
}

@Composable
private fun OwnerAuthDoubleField(
    label: String,
    value: Double,
    modifier: Modifier = Modifier,
    onValueChange: (Double) -> Unit
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val clean = raw.filter { it.isDigit() || it == '.' }
            text = clean
            clean.toDoubleOrNull()?.let(onValueChange)
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

@Composable
private fun OwnerSaveButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive, contentColor = Color.White),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag("owner_auth_save_btn")
    ) {
        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun OwnerAuthKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = OwnerNavyCardInner,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = OwnerTextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1)
        }
    }
}

@Composable
private fun ChannelMetricRow(
    channelName: String,
    sent: Int,
    failed: Int,
    costUsd: Double,
    accent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(channelName, color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(
            text = "Sent: $sent  •  Failed: $failed  •  $${formatUsd(costUsd)}",
            color = OwnerTextPrimary,
            fontSize = 12.sp
        )
    }
}

private fun formatUsd(amount: Double): String = String.format(Locale.US, "%.3f", amount)
