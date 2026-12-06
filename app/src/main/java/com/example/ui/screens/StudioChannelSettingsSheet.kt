package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.example.data.local.ChannelStudioSettingsEntity
import com.example.model.AudienceType
import com.example.model.CommentPolicy
import com.example.model.StudioAppearanceMode
import com.example.model.StudioCurrency
import com.example.model.StudioEffectiveAccess
import com.example.model.StudioFeatureKey
import com.example.model.StudioPermissionMember
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudioChannelSettingsSheet(
    channel: ChannelEntity,
    settings: ChannelStudioSettingsEntity,
    access: StudioEffectiveAccess,
    isBn: Boolean,
    vm: TuboxViewModel,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val settingsMasterAllowed = access.isEnabled(StudioFeatureKey.CHANNEL_SETTINGS)
    var countryInput by remember(settings.countryOfResidence) { mutableStateOf(settings.countryOfResidence) }
    var memberEmail by remember { mutableStateOf("") }
    var memberRole by remember { mutableStateOf("Editor") }
    var brandPartnerEmail by remember(settings.brandPartnerContactEmail, channel.businessContactEmail) {
        mutableStateOf(settings.brandPartnerContactEmail.ifBlank { channel.businessContactEmail.ifBlank { channel.email } })
    }
    var aiDisclosureDefault by remember(settings.aiGeneratedDisclosureDefault) {
        mutableStateOf(settings.aiGeneratedDisclosureDefault)
    }
    var paidPromoDefault by remember(settings.paidPromotionDefault) {
        mutableStateOf(settings.paidPromotionDefault)
    }
    var selectedCommentPolicy by remember(settings.defaultCommentPolicy) {
        mutableStateOf(settings.defaultCommentPolicy)
    }

    val members = remember(settings.permissionsCsv) {
        StudioPermissionMember.parseList(settings.permissionsCsv)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isBn) "চ্যানেল সেটিংস (Studio Settings)" else "Channel Settings",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("studio_settings_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isBn) "পেছনে যান" else "Back"
                        )
                    }
                }
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("studio_channel_settings_screen")
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!settingsMasterAllowed) {
                item {
                    StudioLockedFeatureBanner(
                        title = if (isBn) "চ্যানেল সেটিংস বর্তমানে বন্ধ আছে" else "Channel Settings Disabled",
                        subtitle = if (isBn) {
                            "অ্যাপ মালিক এই মুহূর্তে Channel Settings বন্ধ রেখেছেন। আপনার সংরক্ষিত সেটিংস অক্ষত আছে এবং পুনরায় চালু করলে দেখা যাবে।"
                        } else {
                            "The App Owner has temporarily disabled Channel Settings. All saved preferences remain safely preserved."
                        }
                    )
                }
                return@LazyColumn
            }

            // 1. Audience
            item {
                if (access.isEnabled(StudioFeatureKey.AUDIENCE)) {
                    StudioSettingCard(
                        icon = Icons.Filled.Groups,
                        title = if (isBn) "অডিয়েন্স (Audience)" else "Audience",
                        subtitle = if (isBn) "নতুন আপলোডের ডিফল্ট দর্শক নির্ধারণ করুন" else "Set default audience classification for uploads"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AudienceType.entries.forEach { aud ->
                                FilterChip(
                                    selected = settings.defaultAudience == aud,
                                    onClick = { vm.studioUpdateAudience(channel.id, aud) },
                                    label = { Text(aud.displayName) },
                                    modifier = Modifier.testTag("setting_audience_${aud.name.lowercase()}")
                                )
                            }
                        }
                    }
                } else {
                    StudioLockedSubSettingRow(StudioFeatureKey.AUDIENCE.label(isBn))
                }
            }

            // 2. Country of Residence
            item {
                if (access.isEnabled(StudioFeatureKey.COUNTRY_OF_RESIDENCE)) {
                    StudioSettingCard(
                        icon = Icons.Filled.Public,
                        title = if (isBn) "বসবাসের দেশ (Country of Residence)" else "Country of Residence",
                        subtitle = if (isBn) "চ্যানেলের মূল দেশ নির্বাচন বা লিখুন" else "Set your primary country or territory"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Bangladesh", "India", "Saudi Arabia", "UAE", "United Kingdom", "United States").forEach { preset ->
                                FilterChip(
                                    selected = countryInput.equals(preset, ignoreCase = true),
                                    onClick = {
                                        countryInput = preset
                                        vm.studioUpdateCountryOfResidence(channel.id, preset)
                                    },
                                    label = { Text(preset) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = countryInput,
                                onValueChange = { countryInput = it },
                                label = { Text(if (isBn) "দেশের নাম" else "Country name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("setting_country_input")
                            )
                            Button(
                                onClick = { vm.studioUpdateCountryOfResidence(channel.id, countryInput) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("setting_country_save_btn")
                            ) {
                                Text(if (isBn) "সংরক্ষণ" else "Save")
                            }
                        }
                    }
                } else {
                    StudioLockedSubSettingRow(StudioFeatureKey.COUNTRY_OF_RESIDENCE.label(isBn))
                }
            }

            // 3. Permissions
            item {
                if (access.isEnabled(StudioFeatureKey.PERMISSIONS)) {
                    StudioSettingCard(
                        icon = Icons.Filled.ManageAccounts,
                        title = if (isBn) "অনুমতিসমূহ (Permissions)" else "Permissions",
                        subtitle = if (isBn) "চ্যানেল পরিচালনার জন্য টিম মেম্বার (Manager / Editor / Viewer) যোগ করুন" else "Invite collaborators with specific roles"
                    ) {
                        OutlinedTextField(
                            value = memberEmail,
                            onValueChange = { memberEmail = it },
                            label = { Text(if (isBn) "টিম মেম্বারের ইমেইল" else "Collaborator email") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setting_perm_email_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("Manager", "Editor", "Viewer").forEach { roleOption ->
                                FilterChip(
                                    selected = memberRole == roleOption,
                                    onClick = { memberRole = roleOption },
                                    label = { Text(roleOption) }
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Button(
                                onClick = {
                                    vm.studioAddPermissionMember(channel.id, memberEmail, memberRole) {
                                        memberEmail = ""
                                    }
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("setting_perm_add_btn")
                            ) {
                                Text(if (isBn) "যোগ করুন" else "Invite")
                            }
                        }
                        if (members.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider()
                            Spacer(Modifier.height(8.dp))
                            members.forEach { member ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(member.email, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(member.role, style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                                    }
                                    IconButton(
                                        onClick = { vm.studioRemovePermissionMember(channel.id, member.email) },
                                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = if (isBn) "সদস্য সরান" else "Remove member",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    StudioLockedSubSettingRow(StudioFeatureKey.PERMISSIONS.label(isBn))
                }
            }

            // 4. Clips ON/OFF
            item {
                if (access.isEnabled(StudioFeatureKey.CLIPS)) {
                    StudioSettingSwitchCard(
                        icon = Icons.Filled.ContentCut,
                        title = if (isBn) "ক্লিপস (Clips)" else "Clips",
                        subtitle = if (isBn) "দর্শকদের আপনার ভিডিওর ছোট ক্লিপ তৈরি ও শেয়ার করার অনুমতি দিন" else "Allow viewers to clip parts of your videos",
                        checked = settings.clipsEnabled,
                        testTag = "setting_clips_switch",
                        onCheckedChange = { vm.studioUpdateClipsEnabled(channel.id, it) }
                    )
                } else {
                    StudioLockedSubSettingRow(StudioFeatureKey.CLIPS.label(isBn))
                }
            }

            // 5. Censor Auto-Captions ON/OFF
            item {
                if (access.isEnabled(StudioFeatureKey.CENSOR_AUTO_CAPTIONS)) {
                    StudioSettingSwitchCard(
                        icon = Icons.Filled.ClosedCaption,
                        title = if (isBn) "অটো-ক্যাপশন সেন্সর (Censor Auto-Captions)" else "Censor Auto-Captions",
                        subtitle = if (isBn) "স্বয়ংক্রিয় ক্যাপশন থেকে অনুপযুক্ত শব্দ লুকিয়ে রাখুন" else "Mask potentially inappropriate words in auto-generated captions",
                        checked = settings.censorAutoCaptionsEnabled,
                        testTag = "setting_captions_switch",
                        onCheckedChange = { vm.studioUpdateCensorAutoCaptions(channel.id, it) }
                    )
                } else {
                    StudioLockedSubSettingRow(StudioFeatureKey.CENSOR_AUTO_CAPTIONS.label(isBn))
                }
            }

            // 6. Content Controls
            item {
                if (access.isEnabled(StudioFeatureKey.CONTENT_CONTROLS)) {
                    StudioSettingCard(
                        icon = Icons.Filled.Tune,
                        title = if (isBn) "কনটেন্ট কন্ট্রোলস (Content Controls)" else "Content Controls",
                        subtitle = if (isBn) "মন্তব্য নীতি, AI ডিসক্লোজার ও পেইড প্রমোশন ডিফল্ট" else "Comment defaults, AI content label, and paid promotion"
                    ) {
                        Text(
                            text = if (isBn) "ডিফল্ট কমেন্ট নীতি:" else "Default Comment Policy:",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CommentPolicy.entries.forEach { policy ->
                                FilterChip(
                                    selected = selectedCommentPolicy == policy,
                                    onClick = { selectedCommentPolicy = policy },
                                    label = { Text(policy.displayName) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isBn) "AI জেনারেটেড কনটেন্ট ডিসক্লোজার (ডিফল্ট)" else "AI Altered Content Disclosure Default",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = aiDisclosureDefault,
                                onCheckedChange = { aiDisclosureDefault = it }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isBn) "পেইড প্রমোশন লেবেল (ডিফল্ট)" else "Paid Promotion Label Default",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = paidPromoDefault,
                                onCheckedChange = { paidPromoDefault = it }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                vm.studioUpdateContentControls(
                                    channelId = channel.id,
                                    commentPolicy = selectedCommentPolicy,
                                    aiDisclosureDefault = aiDisclosureDefault,
                                    paidPromotionDefault = paidPromoDefault
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("setting_content_controls_save_btn")
                        ) {
                            Text(if (isBn) "Content Controls সংরক্ষণ করুন" else "Save Content Controls")
                        }
                    }
                } else {
                    StudioLockedSubSettingRow(StudioFeatureKey.CONTENT_CONTROLS.label(isBn))
                }
            }

            // 7. Currency
            item {
                if (access.isEnabled(StudioFeatureKey.CURRENCY)) {
                    StudioSettingCard(
                        icon = Icons.Filled.CurrencyExchange,
                        title = if (isBn) "মুদ্রা (Currency)" else "Currency",
                        subtitle = if (isBn) "Studio ড্যাশবোর্ড, অ্যানালিটিক্স ও Earn-এ মুদ্রা প্রদর্শন" else "Choose display currency across YOU DVD Studio"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StudioCurrency.entries.forEach { curr ->
                                FilterChip(
                                    selected = settings.currencyCode.equals(curr.code, ignoreCase = true),
                                    onClick = { vm.studioUpdateCurrency(channel.id, curr.code) },
                                    label = { Text("${curr.code} (${curr.symbol})") },
                                    modifier = Modifier.testTag("setting_currency_${curr.code.lowercase()}")
                                )
                            }
                        }
                    }
                } else {
                    StudioLockedSubSettingRow(StudioFeatureKey.CURRENCY.label(isBn))
                }
            }

            // 8. Brand Partner Access
            item {
                if (access.isEnabled(StudioFeatureKey.BRAND_PARTNER_ACCESS)) {
                    var partnerEnabled by remember(settings.brandPartnerAccessEnabled) {
                        mutableStateOf(settings.brandPartnerAccessEnabled)
                    }
                    StudioSettingCard(
                        icon = Icons.Filled.Handshake,
                        title = if (isBn) "ব্র্যান্ড পার্টনার অ্যাক্সেস (Brand Partner Access)" else "Brand Partner Access",
                        subtitle = if (isBn) "স্পন্সর ও বিজ্ঞাপন পার্টনারদের জন্য চ্যানেল অ্যাক্সেস ও যোগাযোগ" else "Enable BrandConnect sponsorships and business contact"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isBn) "ব্র্যান্ড পার্টনারশিপ চালু রাখুন" else "Enable Brand Partner Connect",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = partnerEnabled,
                                onCheckedChange = { partnerEnabled = it },
                                modifier = Modifier.testTag("setting_brand_partner_switch")
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = brandPartnerEmail,
                            onValueChange = { brandPartnerEmail = it },
                            label = { Text(if (isBn) "বিজনেস / পার্টনার ইমেইল" else "Brand contact email") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setting_brand_partner_email")
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                vm.studioUpdateBrandPartnerAccess(channel.id, partnerEnabled, brandPartnerEmail)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("setting_brand_partner_save_btn")
                        ) {
                            Text(if (isBn) "Brand Partner সংরক্ষণ করুন" else "Save Brand Partner")
                        }
                    }
                } else {
                    StudioLockedSubSettingRow(StudioFeatureKey.BRAND_PARTNER_ACCESS.label(isBn))
                }
            }

            // 9. Appearance (Light / Dark / Device)
            item {
                if (access.isEnabled(StudioFeatureKey.APPEARANCE)) {
                    StudioSettingCard(
                        icon = Icons.Filled.Palette,
                        title = if (isBn) "অ্যাপিয়ারেন্স (Appearance)" else "Appearance",
                        subtitle = if (isBn) "Studio থিম নির্ধারণ করুন (Light / Dark / Device)" else "Choose Light Mode, Dark Mode, or Device Theme"
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StudioAppearanceMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.appearanceMode.equals(mode.code, ignoreCase = true),
                                    onClick = { vm.studioUpdateAppearanceMode(channel.id, mode.code) },
                                    label = { Text(mode.label(isBn)) },
                                    modifier = Modifier.testTag("setting_appearance_${mode.code.lowercase()}")
                                )
                            }
                        }
                    }
                } else {
                    StudioLockedSubSettingRow(StudioFeatureKey.APPEARANCE.label(isBn))
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun StudioSettingCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(imageVector = icon, contentDescription = null, tint = TuboxCrimson)
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(4.dp))
            content()
        }
    }
}

@Composable
private fun StudioSettingSwitchCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) TuboxEmerald else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun StudioLockedSubSettingRow(featureTitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFFD32F2F))
            Text(
                text = "$featureTitle — অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে (✕)",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun StudioLockedFeatureBanner(
    title: String,
    subtitle: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Block,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(34.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
