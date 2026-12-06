package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.example.data.local.AdPlatformConfigEntity
import com.example.data.local.AdTypeConfigEntity
import com.example.model.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun OwnerAdPricingAndTargetingSection(
    adConfig: AdPlatformConfigEntity,
    adTypes: List<AdTypeConfigEntity> = emptyList(),
    isBn: Boolean,
    vm: TuboxViewModel
) {
    // 8 Dedicated Owner Numeric Rule Inputs
    var skipDelaySec by remember(adConfig) { mutableStateOf(adConfig.defaultSkipAfterSeconds.toString()) }
    var nonSkipMaxSec by remember(adConfig) { mutableStateOf(adConfig.nonSkippableMaxSeconds.toString()) }
    var dailyMinutesLimit by remember(adConfig) { mutableStateOf(adConfig.defaultDailyMinutesLimit.toString()) }
    var defaultCampaignDays by remember(adConfig) { mutableStateOf(adConfig.defaultCampaignDays.toString()) }
    var defaultTargetImpressions by remember(adConfig) { mutableStateOf(adConfig.defaultTargetImpressions.toString()) }
    var defaultBasePrice by remember(adConfig) { mutableStateOf(adConfig.defaultBasePriceBdt.toInt().toString()) }
    var bannerBasePrice by remember(adConfig) { mutableStateOf(adConfig.bannerAdBasePriceBdt.toInt().toString()) }
    var extraCharge1k by remember(adConfig) { mutableStateOf(adConfig.extraImpressionChargePer1kBdt.toInt().toString()) }

    // Detailed Pricing Tiers & CSV Schedules
    var p15 by remember(adConfig) { mutableStateOf(adConfig.price15SecBdt.toInt().toString()) }
    var p30 by remember(adConfig) { mutableStateOf(adConfig.price30SecBdt.toInt().toString()) }
    var p60 by remember(adConfig) { mutableStateOf(adConfig.price60SecBdt.toInt().toString()) }
    var pCustom by remember(adConfig) { mutableStateOf(adConfig.priceCustomSecPerSecBdt.toInt().toString()) }
    var pHour by remember(adConfig) { mutableStateOf(adConfig.pricePerDailyHourBdt.toInt().toString()) }
    var pDay by remember(adConfig) { mutableStateOf(adConfig.pricePerCampaignDayBdt.toInt().toString()) }
    var pPrime by remember(adConfig) { mutableStateOf(adConfig.primeHomePackageBdt.toInt().toString()) }
    var pMega by remember(adConfig) { mutableStateOf(adConfig.megaAllChannelPackageBdt.toInt().toString()) }
    var durCsv by remember(adConfig) { mutableStateOf(adConfig.durationOptionsCsv) }
    var hrsCsv by remember(adConfig) { mutableStateOf(adConfig.dailyHoursOptionsCsv) }
    var daysCsv by remember(adConfig) { mutableStateOf(adConfig.campaignDaysOptionsCsv) }
    var countrySurcharges by remember(adConfig) { mutableStateOf(adConfig.countrySurchargesCsv) }
    var customCountriesCsv by remember(adConfig) { mutableStateOf(adConfig.customCountriesCsv) }
    var newCustomCountry by remember { mutableStateOf("") }
    var enabledCountries by remember(adConfig) {
        mutableStateOf(adConfig.enabledCountriesCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet())
    }
    var enabledCurrencies by remember(adConfig) {
        mutableStateOf(adConfig.enabledCurrenciesCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet())
    }
    var allowSpecific by remember(adConfig) { mutableStateOf(adConfig.allowChannelSpecificPlacement) }
    var allowCustom by remember(adConfig) { mutableStateOf(adConfig.allowCustomChannelNamePlacement) }
    var allowOwnerAuto by remember(adConfig) { mutableStateOf(adConfig.allowOwnerAutoPlacement) }

    var showAddAdTypeDialog by remember { mutableStateOf(false) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Card 1: 8 Core Numeric Rules
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "১. সংখ্যাসূচক নিয়ম ও সীমা (Numeric Rules)" else "1. Owner Numeric Rules & Caps",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = skipDelaySec,
                            onValueChange = { skipDelaySec = it.filter(Char::isDigit) },
                            label = { Text(if (isBn) "স্কিপ সময় (সে.)" else "Skip Delay (s)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_num_skip_delay")
                        )
                        OutlinedTextField(
                            value = nonSkipMaxSec,
                            onValueChange = { nonSkipMaxSec = it.filter(Char::isDigit) },
                            label = { Text(if (isBn) "নন-স্কিপ সর্বোচ্চ (সে.)" else "Non-Skip Max (s)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_num_nonskip_max")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dailyMinutesLimit,
                            onValueChange = { dailyMinutesLimit = it.filter(Char::isDigit) },
                            label = { Text(if (isBn) "দৈনিক প্রদর্শন (মিনিট)" else "Daily Limit (min)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_num_daily_min")
                        )
                        OutlinedTextField(
                            value = defaultCampaignDays,
                            onValueChange = { defaultCampaignDays = it.filter(Char::isDigit) },
                            label = { Text(if (isBn) "ক্যাম্পেইন দিন" else "Default Days") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_num_campaign_days")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = defaultTargetImpressions,
                            onValueChange = { defaultTargetImpressions = it.filter(Char::isDigit) },
                            label = { Text(if (isBn) "লক্ষ্য ইমপ্রেশন" else "Target Impressions") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_num_target_imp")
                        )
                        OutlinedTextField(
                            value = extraCharge1k,
                            onValueChange = { extraCharge1k = it.filter(Char::isDigit) },
                            label = { Text(if (isBn) "অতিরিক্ত/১০০০ ইম্প (৳)" else "Extra / 1k Imp (৳)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_num_extra_1k")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = defaultBasePrice,
                            onValueChange = { defaultBasePrice = it.filter(Char::isDigit) },
                            label = { Text(if (isBn) "মূল ভিডিও মূল্য (৳)" else "Base Video Price (৳)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_num_base_price")
                        )
                        OutlinedTextField(
                            value = bannerBasePrice,
                            onValueChange = { bannerBasePrice = it.filter(Char::isDigit) },
                            label = { Text(if (isBn) "হোমপেজ ব্যানার (৳)" else "Banner Price (৳)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("owner_num_banner_price")
                        )
                    }
                }
            }
        }

        // Card 2: Ad Types ON/OFF + Add Custom Ad Type
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBn) "২. বিজ্ঞাপনের ধরন (ON/OFF ও কাস্টম)" else "2. Ad Types Control (ON/OFF + Custom)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { showAddAdTypeDialog = true },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("owner_add_custom_ad_type_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "নতুন ধরন" else "Add Type")
                        }
                    }

                    adTypes.forEach { t ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(if (isBn) t.nameBn else t.nameEn, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${t.code} • ${t.defaultDurationSec}s • ${if (t.isSkippable) "Skip@${t.skipAfterSeconds}s" else "Non-Skippable"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = t.isEnabled,
                                    onCheckedChange = { checked ->
                                        vm.ownerUpsertAdTypeConfig(t.copy(isEnabled = checked))
                                    },
                                    modifier = Modifier.testTag("owner_ad_type_switch_${t.code}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Card 3: Legacy Tier Pricing
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "৩. কাস্টম সময় ও দৈর্ঘ্যভিত্তিক মূল্য (BDT)" else "3. Tiered Ad Pricing Rules (BDT)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = p15, onValueChange = { p15 = it.filter(Char::isDigit) }, label = { Text("15s Price") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = p30, onValueChange = { p30 = it.filter(Char::isDigit) }, label = { Text("30s Price") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = p60, onValueChange = { p60 = it.filter(Char::isDigit) }, label = { Text("60s Price") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = pCustom, onValueChange = { pCustom = it.filter(Char::isDigit) }, label = { Text("Custom/sec") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = pHour, onValueChange = { pHour = it.filter(Char::isDigit) }, label = { Text("Per Hr/Day") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = pDay, onValueChange = { pDay = it.filter(Char::isDigit) }, label = { Text("Per Day") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = pPrime, onValueChange = { pPrime = it.filter(Char::isDigit) }, label = { Text("Prime Pkg") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = pMega, onValueChange = { pMega = it.filter(Char::isDigit) }, label = { Text("Mega Pkg") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(
                        value = countrySurcharges,
                        onValueChange = { countrySurcharges = it },
                        label = { Text(if (isBn) "দেশভিত্তিক মূল্য (CODE:BDT)" else "Country Surcharges (CODE:BDT)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Card 4: Durations, Countries, Currencies & Placement Controls
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "৪. সময়, দেশ, মুদ্রা ও চ্যানেল নিয়ন্ত্রণ" else "4. Duration, Country, Currency & Placement",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(value = durCsv, onValueChange = { durCsv = it }, label = { Text("Durations Sec (CSV)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hrsCsv, onValueChange = { hrsCsv = it }, label = { Text("Daily Hours (CSV)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = daysCsv, onValueChange = { daysCsv = it }, label = { Text("Campaign Days (CSV)") }, modifier = Modifier.fillMaxWidth())

                    Text(if (isBn) "চালু দেশসমূহ:" else "Enabled Countries:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AdCountryOption.entries, key = { it.code }) { c ->
                            val selected = c.code in enabledCountries
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    enabledCountries = if (selected) enabledCountries - c.code else enabledCountries + c.code
                                },
                                label = { Text(if (isBn) c.nameBn else c.nameEn) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newCustomCountry,
                            onValueChange = { newCustomCountry = it },
                            label = { Text(if (isBn) "নতুন দেশ যোগ করুন" else "Add Custom Country") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                val trimmed = newCustomCountry.trim()
                                if (trimmed.isNotEmpty()) {
                                    val list = customCountriesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
                                    list.add(trimmed)
                                    customCountriesCsv = list.joinToString(",")
                                    newCustomCountry = ""
                                }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(if (isBn) "যোগ" else "Add")
                        }
                    }
                    if (customCountriesCsv.isNotBlank()) {
                        Text(
                            text = "${if (isBn) "কাস্টম দেশ:" else "Custom:"} $customCountriesCsv",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(if (isBn) "চালু মুদ্রা (Currencies):" else "Enabled Currencies:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AdCurrencyOption.entries, key = { it.code }) { curr ->
                            val selected = curr.code in enabledCurrencies
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    enabledCurrencies = if (selected && enabledCurrencies.size > 1) {
                                        enabledCurrencies - curr.code
                                    } else {
                                        enabledCurrencies + curr.code
                                    }
                                },
                                label = { Text("${curr.symbol} ${curr.code}") }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isBn) "নির্দিষ্ট চ্যানেল নির্বাচন" else "Allow Specific Channel Selection", modifier = Modifier.weight(1f))
                        Switch(checked = allowSpecific, onCheckedChange = { allowSpecific = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isBn) "চ্যানেলের নাম লিখে আবেদন" else "Allow Custom Channel Name", modifier = Modifier.weight(1f))
                        Switch(checked = allowCustom, onCheckedChange = { allowCustom = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isBn) "মালিক চ্যানেল/স্থান নির্বাচন করবেন" else "Allow Owner Spot Selection", modifier = Modifier.weight(1f))
                        Switch(checked = allowOwnerAuto, onCheckedChange = { allowOwnerAuto = it })
                    }

                    Button(
                        onClick = {
                            vm.ownerUpdateAdPlatformConfig(
                                adConfig.copy(
                                    defaultSkipAfterSeconds = skipDelaySec.toIntOrNull() ?: adConfig.defaultSkipAfterSeconds,
                                    nonSkippableMaxSeconds = nonSkipMaxSec.toIntOrNull() ?: adConfig.nonSkippableMaxSeconds,
                                    defaultDailyMinutesLimit = dailyMinutesLimit.toIntOrNull() ?: adConfig.defaultDailyMinutesLimit,
                                    defaultCampaignDays = defaultCampaignDays.toIntOrNull() ?: adConfig.defaultCampaignDays,
                                    defaultTargetImpressions = defaultTargetImpressions.toLongOrNull() ?: adConfig.defaultTargetImpressions,
                                    defaultBasePriceBdt = defaultBasePrice.toDoubleOrNull() ?: adConfig.defaultBasePriceBdt,
                                    bannerAdBasePriceBdt = bannerBasePrice.toDoubleOrNull() ?: adConfig.bannerAdBasePriceBdt,
                                    extraImpressionChargePer1kBdt = extraCharge1k.toDoubleOrNull() ?: adConfig.extraImpressionChargePer1kBdt,
                                    price15SecBdt = p15.toDoubleOrNull() ?: adConfig.price15SecBdt,
                                    price30SecBdt = p30.toDoubleOrNull() ?: adConfig.price30SecBdt,
                                    price60SecBdt = p60.toDoubleOrNull() ?: adConfig.price60SecBdt,
                                    priceCustomSecPerSecBdt = pCustom.toDoubleOrNull() ?: adConfig.priceCustomSecPerSecBdt,
                                    pricePerDailyHourBdt = pHour.toDoubleOrNull() ?: adConfig.pricePerDailyHourBdt,
                                    pricePerCampaignDayBdt = pDay.toDoubleOrNull() ?: adConfig.pricePerCampaignDayBdt,
                                    primeHomePackageBdt = pPrime.toDoubleOrNull() ?: adConfig.primeHomePackageBdt,
                                    megaAllChannelPackageBdt = pMega.toDoubleOrNull() ?: adConfig.megaAllChannelPackageBdt,
                                    durationOptionsCsv = durCsv,
                                    dailyHoursOptionsCsv = hrsCsv,
                                    campaignDaysOptionsCsv = daysCsv,
                                    countrySurchargesCsv = countrySurcharges,
                                    enabledCountriesCsv = enabledCountries.joinToString(","),
                                    customCountriesCsv = customCountriesCsv,
                                    enabledCurrenciesCsv = enabledCurrencies.joinToString(","),
                                    allowChannelSpecificPlacement = allowSpecific,
                                    allowCustomChannelNamePlacement = allowCustom,
                                    allowOwnerAutoPlacement = allowOwnerAuto
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("owner_save_ad_pricing_btn")
                    ) {
                        Text(if (isBn) "সকল নিয়ম ও মূল্য সেভ করুন" else "Save All Rules & Pricing")
                    }
                }
            }
        }
    }

    if (showAddAdTypeDialog) {
        var newCode by remember { mutableStateOf("") }
        var newNameEn by remember { mutableStateOf("") }
        var newNameBn by remember { mutableStateOf("") }
        var newDur by remember { mutableStateOf("20") }
        var newSkippable by remember { mutableStateOf(true) }
        var newSkipAfter by remember { mutableStateOf("5") }

        AlertDialog(
            onDismissRequest = { showAddAdTypeDialog = false },
            title = { Text(if (isBn) "নতুন কাস্টম বিজ্ঞাপনের ধরন" else "Add Custom Ad Type") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newCode, onValueChange = { newCode = it }, label = { Text("Code (e.g. MID_ROLL_20S)") }, singleLine = true, modifier = Modifier.testTag("custom_ad_type_code"))
                    OutlinedTextField(value = newNameEn, onValueChange = { newNameEn = it }, label = { Text("Title (English)") }, singleLine = true, modifier = Modifier.testTag("custom_ad_type_name"))
                    OutlinedTextField(value = newNameBn, onValueChange = { newNameBn = it }, label = { Text("শিরোনাম (বাংলা)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = newDur, onValueChange = { newDur = it.filter(Char::isDigit) }, label = { Text("Duration (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = newSkipAfter, onValueChange = { newSkipAfter = it.filter(Char::isDigit) }, label = { Text("Skip Delay (s)") }, singleLine = true, enabled = newSkippable, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isBn) "স্কিপযোগ্য" else "Skippable", modifier = Modifier.weight(1f))
                        Switch(checked = newSkippable, onCheckedChange = { newSkippable = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerUpsertAdTypeConfig(
                            AdTypeConfigEntity(
                                code = newCode,
                                nameEn = newNameEn,
                                nameBn = newNameBn,
                                defaultDurationSec = newDur.toIntOrNull() ?: 20,
                                isSkippable = newSkippable,
                                skipAfterSeconds = newSkipAfter.toIntOrNull() ?: 5,
                                isEnabled = true,
                                isCustom = true
                            )
                        ) { showAddAdTypeDialog = false }
                    },
                    modifier = Modifier.testTag("custom_ad_type_save_btn")
                ) {
                    Text(if (isBn) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddAdTypeDialog = false }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }
}

@Composable
fun OwnerAdPaymentGatewaysSection(
    adConfig: AdPlatformConfigEntity,
    isBn: Boolean,
    vm: TuboxViewModel
) {
    val enabledBd = remember(adConfig.bdEnabledMethodsCsv) {
        adConfig.bdEnabledMethodsCsv.split(",").map { it.trim().uppercase() }.toSet()
    }
    val enabledIntl = remember(adConfig.intlEnabledMethodsCsv) {
        adConfig.intlEnabledMethodsCsv.split(",").map { it.trim().uppercase() }.toSet()
    }

    var bkashNum by remember(adConfig) { mutableStateOf(adConfig.bdBkashNumber) }
    var nagadNum by remember(adConfig) { mutableStateOf(adConfig.bdNagadNumber) }
    var rocketNum by remember(adConfig) { mutableStateOf(adConfig.bdRocketNumber) }
    var bdBankInfo by remember(adConfig) { mutableStateOf(adConfig.bdBankAccountInfo) }
    var paypalInfo by remember(adConfig) { mutableStateOf(adConfig.intlPaypalInfo) }
    var swiftInfo by remember(adConfig) { mutableStateOf(adConfig.intlSwiftInfo) }
    var wiseInfo by remember(adConfig) { mutableStateOf(adConfig.intlWiseInfo) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "বাংলাদেশের পেমেন্ট পদ্ধতি ও নম্বর" else "Bangladesh Ad Payment Methods",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    AdBangladeshPaymentMethod.entries.forEach { method ->
                        val isOn = method.code in enabledBd
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isBn) method.labelBn else method.labelEn, modifier = Modifier.weight(1f))
                            Switch(
                                checked = isOn,
                                onCheckedChange = { vm.ownerToggleAdBdPaymentMethod(method, it) },
                                modifier = Modifier.testTag("owner_bd_ad_pay_switch_${method.code}")
                            )
                        }
                    }
                    OutlinedTextField(value = bkashNum, onValueChange = { bkashNum = it }, label = { Text("bKash Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = nagadNum, onValueChange = { nagadNum = it }, label = { Text("Nagad Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = rocketNum, onValueChange = { rocketNum = it }, label = { Text("Rocket Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = bdBankInfo, onValueChange = { bdBankInfo = it }, label = { Text("Bangladesh Bank Account Info") }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isBn) "আন্তর্জাতিক পেমেন্ট নিয়ন্ত্রণ (সবুজ টিক = চালু, লাল ক্রস = বন্ধ)" else "International Ad Payment Controls",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    AdInternationalPaymentMethod.entries.forEach { method ->
                        val isOn = method.code in enabledIntl
                        Surface(
                            color = if (isOn) TuboxEmerald.copy(alpha = 0.08f) else TuboxCrimson.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, if (isOn) TuboxEmerald.copy(alpha = 0.45f) else TuboxCrimson.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(method.brandName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (isOn) (if (isBn) "চালু — বিদেশি বিজ্ঞাপনদাতারা দেখবে" else "Enabled") else (if (isBn) "বন্ধ — তালিকা থেকে লুকানো আছে" else "Disabled (Hidden)"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOn) TuboxEmerald else TuboxCrimson
                                    )
                                }
                                IconButton(
                                    onClick = { vm.ownerToggleAdIntlPaymentMethod(method, true) },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("intl_enable_${method.code}")
                                ) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = "Enable ${method.brandName}",
                                        tint = if (isOn) TuboxEmerald else MaterialTheme.colorScheme.outline
                                    )
                                }
                                IconButton(
                                    onClick = { vm.ownerToggleAdIntlPaymentMethod(method, false) },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).testTag("intl_disable_${method.code}")
                                ) {
                                    Icon(
                                        Icons.Filled.Cancel,
                                        contentDescription = "Disable ${method.brandName}",
                                        tint = if (!isOn) TuboxCrimson else MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    OutlinedTextField(value = paypalInfo, onValueChange = { paypalInfo = it }, label = { Text("PayPal Account / Info") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = swiftInfo, onValueChange = { swiftInfo = it }, label = { Text("SWIFT International Bank Info") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = wiseInfo, onValueChange = { wiseInfo = it }, label = { Text("Wise Account Info") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

                    Button(
                        onClick = {
                            vm.ownerUpdateAdPlatformConfig(
                                adConfig.copy(
                                    bdBkashNumber = bkashNum.trim(),
                                    bdNagadNumber = nagadNum.trim(),
                                    bdRocketNumber = rocketNum.trim(),
                                    bdBankAccountInfo = bdBankInfo.trim(),
                                    intlPaypalInfo = paypalInfo.trim(),
                                    intlSwiftInfo = swiftInfo.trim(),
                                    intlWiseInfo = wiseInfo.trim()
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("owner_save_ad_payment_accounts_btn")
                    ) {
                        Text(if (isBn) "পেমেন্ট অ্যাকাউন্ট তথ্য সেভ করুন" else "Save Payment Account Info")
                    }
                }
            }
        }
    }
}
