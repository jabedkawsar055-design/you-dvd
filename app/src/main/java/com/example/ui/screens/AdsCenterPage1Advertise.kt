package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AdPackageEntity
import com.example.data.local.ChannelEntity
import com.example.localization.AdPromotionUiStrings
import com.example.model.*

@Composable
internal fun AdsCenterAdvertisePage(
    language: AppLanguage,
    adStrings: AdPromotionUiStrings,
    durationOptions: List<Int>,
    dailyHoursOptions: List<Int>,
    campaignDaysOptions: List<Int>,
    selectedDuration: Int,
    onSelectDuration: (Int) -> Unit,
    selectedDailyHours: Int,
    onSelectDailyHours: (Int) -> Unit,
    selectedCampaignDays: Int,
    onSelectCampaignDays: (Int) -> Unit,
    availablePlacements: List<AdPlacementMode>,
    placementMode: AdPlacementMode,
    onSelectPlacementMode: (AdPlacementMode) -> Unit,
    channels: List<ChannelEntity>,
    selectedChannelId: String,
    onSelectChannelId: (String) -> Unit,
    customChannelName: String,
    onCustomChannelNameChange: (String) -> Unit,
    enabledCountries: List<AdCountryOption>,
    selectedCountryCodes: List<String>,
    onToggleTargetCountry: (String) -> Unit,
    specialPackage: AdSpecialPackage,
    onSelectSpecialPackage: (AdSpecialPackage) -> Unit,
    enabledCurrencies: List<AdCurrencyOption>,
    selectedCurrency: AdCurrencyOption,
    onSelectCurrency: (AdCurrencyOption) -> Unit,
    enabledPackages: List<AdPackageEntity>,
    selectedPackageId: String,
    lockedPackage: AdPackageEntity?,
    onSelectPackage: (AdPackageEntity) -> Unit,
    onClearPackage: () -> Unit,
    pricing: AdPricingBreakdown,
    onApplyNowClick: () -> Unit
) {
    val isBn = language == AppLanguage.BENGALI
    var showPackagesPanel by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 820.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("ads_page_1_advertise"),
            contentPadding = PaddingValues(horizontal = if (isWide) 24.dp else 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (lockedPackage != null) {
                item {
                    Box(modifier = Modifier.widthIn(max = 980.dp).fillMaxWidth()) {
                        LockedPackageNoticeBanner(
                            lockedPackage = lockedPackage,
                            isBn = isBn,
                            adStrings = adStrings,
                            onClearPackage = onClearPackage
                        )
                    }
                }
            }

            if (isWide) {
                item {
                    Row(
                        modifier = Modifier.widthIn(max = 980.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1.15f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (lockedPackage == null) {
                                DurationHoursDaysCards(
                                    adStrings = adStrings,
                                    durationOptions = durationOptions,
                                    dailyHoursOptions = dailyHoursOptions,
                                    campaignDaysOptions = campaignDaysOptions,
                                    selectedDuration = selectedDuration,
                                    onSelectDuration = onSelectDuration,
                                    selectedDailyHours = selectedDailyHours,
                                    onSelectDailyHours = onSelectDailyHours,
                                    selectedCampaignDays = selectedCampaignDays,
                                    onSelectCampaignDays = onSelectCampaignDays
                                )
                            }
                            PlacementAndCountriesCard(
                                language = language,
                                adStrings = adStrings,
                                availablePlacements = availablePlacements,
                                placementMode = placementMode,
                                onSelectPlacementMode = onSelectPlacementMode,
                                channels = channels,
                                selectedChannelId = selectedChannelId,
                                onSelectChannelId = onSelectChannelId,
                                customChannelName = customChannelName,
                                onCustomChannelNameChange = onCustomChannelNameChange,
                                enabledCountries = enabledCountries,
                                selectedCountryCodes = selectedCountryCodes,
                                onToggleTargetCountry = onToggleTargetCountry,
                                specialPackage = specialPackage,
                                onSelectSpecialPackage = onSelectSpecialPackage,
                                showSpecialBoost = lockedPackage == null
                            )
                        }
                        Column(
                            modifier = Modifier.weight(0.85f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AdPriceSummaryCard(
                                pricing = pricing,
                                adStrings = adStrings,
                                lockedPackage = lockedPackage,
                                currency = selectedCurrency,
                                isBn = isBn
                            )
                            AdsPurpleGradientCtaButton(
                                text = adStrings.applyNowCta,
                                icon = Icons.Filled.EventNote,
                                onClick = onApplyNowClick,
                                modifier = Modifier.testTag("ad_page1_apply_cta")
                            )
                            OwnerPackagesAccordionCard(
                                language = language,
                                isBn = isBn,
                                adStrings = adStrings,
                                expanded = showPackagesPanel,
                                onToggleExpand = { showPackagesPanel = !showPackagesPanel },
                                enabledCurrencies = enabledCurrencies,
                                selectedCurrency = selectedCurrency,
                                onSelectCurrency = onSelectCurrency,
                                enabledPackages = enabledPackages,
                                selectedPackageId = selectedPackageId,
                                onSelectPackage = onSelectPackage,
                                onClearPackage = onClearPackage
                            )
                        }
                    }
                }
            } else {
                if (lockedPackage == null) {
                    item {
                        DurationHoursDaysCards(
                            adStrings = adStrings,
                            durationOptions = durationOptions,
                            dailyHoursOptions = dailyHoursOptions,
                            campaignDaysOptions = campaignDaysOptions,
                            selectedDuration = selectedDuration,
                            onSelectDuration = onSelectDuration,
                            selectedDailyHours = selectedDailyHours,
                            onSelectDailyHours = onSelectDailyHours,
                            selectedCampaignDays = selectedCampaignDays,
                            onSelectCampaignDays = onSelectCampaignDays
                        )
                    }
                }

                item {
                    PlacementAndCountriesCard(
                        language = language,
                        adStrings = adStrings,
                        availablePlacements = availablePlacements,
                        placementMode = placementMode,
                        onSelectPlacementMode = onSelectPlacementMode,
                        channels = channels,
                        selectedChannelId = selectedChannelId,
                        onSelectChannelId = onSelectChannelId,
                        customChannelName = customChannelName,
                        onCustomChannelNameChange = onCustomChannelNameChange,
                        enabledCountries = enabledCountries,
                        selectedCountryCodes = selectedCountryCodes,
                        onToggleTargetCountry = onToggleTargetCountry,
                        specialPackage = specialPackage,
                        onSelectSpecialPackage = onSelectSpecialPackage,
                        showSpecialBoost = lockedPackage == null
                    )
                }

                item {
                    OwnerPackagesAccordionCard(
                        language = language,
                        isBn = isBn,
                        adStrings = adStrings,
                        expanded = showPackagesPanel,
                        onToggleExpand = { showPackagesPanel = !showPackagesPanel },
                        enabledCurrencies = enabledCurrencies,
                        selectedCurrency = selectedCurrency,
                        onSelectCurrency = onSelectCurrency,
                        enabledPackages = enabledPackages,
                        selectedPackageId = selectedPackageId,
                        onSelectPackage = onSelectPackage,
                        onClearPackage = onClearPackage
                    )
                }

                item {
                    AdPriceSummaryCard(
                        pricing = pricing,
                        adStrings = adStrings,
                        lockedPackage = lockedPackage,
                        currency = selectedCurrency,
                        isBn = isBn
                    )
                }

                item {
                    AdsPurpleGradientCtaButton(
                        text = adStrings.applyNowCta,
                        icon = Icons.Filled.EventNote,
                        onClick = onApplyNowClick,
                        modifier = Modifier.testTag("ad_page1_apply_cta")
                    )
                }
            }
        }
    }
}

@Composable
internal fun LockedPackageNoticeBanner(
    lockedPackage: AdPackageEntity,
    isBn: Boolean,
    adStrings: AdPromotionUiStrings,
    onClearPackage: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AdsCenterPalette.Emerald.copy(alpha = 0.10f)),
        border = BorderStroke(1.2.dp, AdsCenterPalette.Emerald.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = adStrings.lockedPackageLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = AdsCenterPalette.Emerald,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${if (isBn) lockedPackage.nameBn.ifBlank { lockedPackage.name } else lockedPackage.name} • ৳${"%.0f".format(lockedPackage.priceBdt)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = AdsCenterPalette.TextPrimary
                )
                Text(
                    text = "${lockedPackage.durationSeconds} ${adStrings.secondsUnit} • ${lockedPackage.dailyMinutesLimit}m • ${lockedPackage.campaignDays} ${adStrings.daysUnit} • ${lockedPackage.targetImpressions}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AdsCenterPalette.TextSecondary
                )
            }
            TextButton(
                onClick = onClearPackage,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(adStrings.clearPackageBtn, color = AdsCenterPalette.RoyalPurple, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DurationHoursDaysCards(
    adStrings: AdPromotionUiStrings,
    durationOptions: List<Int>,
    dailyHoursOptions: List<Int>,
    campaignDaysOptions: List<Int>,
    selectedDuration: Int,
    onSelectDuration: (Int) -> Unit,
    selectedDailyHours: Int,
    onSelectDailyHours: (Int) -> Unit,
    selectedCampaignDays: Int,
    onSelectCampaignDays: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AdsWhiteSectionCard(modifier = Modifier.testTag("ad_duration_card")) {
            AdsSectionCardTitleRow(Icons.Filled.Schedule, adStrings.videoDurationTitle)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(durationOptions) { sec ->
                    AdsSelectablePillChip(
                        selected = selectedDuration == sec,
                        label = "$sec ${adStrings.secondsUnit}",
                        onClick = { onSelectDuration(sec) },
                        modifier = Modifier.testTag("ad_duration_chip_$sec")
                    )
                }
            }
        }

        AdsWhiteSectionCard(modifier = Modifier.testTag("ad_daily_hours_card")) {
            AdsSectionCardTitleRow(Icons.Filled.AvTimer, adStrings.dailyHoursTitle)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dailyHoursOptions) { hrs ->
                    AdsSelectablePillChip(
                        selected = selectedDailyHours == hrs,
                        label = "$hrs ${adStrings.hoursPerDayUnit}",
                        onClick = { onSelectDailyHours(hrs) },
                        modifier = Modifier.testTag("ad_daily_hours_chip_$hrs")
                    )
                }
            }
        }

        AdsWhiteSectionCard(modifier = Modifier.testTag("ad_days_card")) {
            AdsSectionCardTitleRow(Icons.Filled.DateRange, adStrings.campaignDaysTitle)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(campaignDaysOptions) { days ->
                    AdsSelectablePillChip(
                        selected = selectedCampaignDays == days,
                        label = "$days ${adStrings.daysUnit}",
                        onClick = { onSelectCampaignDays(days) },
                        modifier = Modifier.testTag("ad_days_chip_$days")
                    )
                }
            }
        }
    }
}

@Composable
private fun PlacementAndCountriesCard(
    language: AppLanguage,
    adStrings: AdPromotionUiStrings,
    availablePlacements: List<AdPlacementMode>,
    placementMode: AdPlacementMode,
    onSelectPlacementMode: (AdPlacementMode) -> Unit,
    channels: List<ChannelEntity>,
    selectedChannelId: String,
    onSelectChannelId: (String) -> Unit,
    customChannelName: String,
    onCustomChannelNameChange: (String) -> Unit,
    enabledCountries: List<AdCountryOption>,
    selectedCountryCodes: List<String>,
    onToggleTargetCountry: (String) -> Unit,
    specialPackage: AdSpecialPackage,
    onSelectSpecialPackage: (AdSpecialPackage) -> Unit,
    showSpecialBoost: Boolean
) {
    AdsWhiteSectionCard(modifier = Modifier.testTag("ad_placement_card")) {
        Box(modifier = Modifier.fillMaxWidth()) {
            WorldMapAccentGraphic(modifier = Modifier.align(Alignment.TopEnd))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AdsSectionCardTitleRow(Icons.Filled.Public, adStrings.placementTitle)
                availablePlacements.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectPlacementMode(mode) }
                            .padding(end = 64.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = placementMode == mode,
                            onClick = { onSelectPlacementMode(mode) },
                            colors = RadioButtonDefaults.colors(selectedColor = AdsCenterPalette.RoyalPurple)
                        )
                        Text(
                            text = mode.label(language),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (placementMode == mode) FontWeight.Bold else FontWeight.Medium,
                            color = AdsCenterPalette.TextPrimary
                        )
                    }
                }
            }
        }

        if (placementMode == AdPlacementMode.SPECIFIC_CHANNEL) {
            Text(
                text = adStrings.selectChannelHint,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = AdsCenterPalette.TextPrimary
            )
            if (channels.isEmpty()) {
                Text(
                    text = adStrings.channelsEmptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = AdsCenterPalette.TextSecondary
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(channels, key = { it.id }) { ch ->
                        AdsSelectablePillChip(
                            selected = selectedChannelId == ch.id,
                            label = ch.name,
                            leadingBadge = "📺",
                            onClick = { onSelectChannelId(ch.id) },
                            modifier = Modifier.testTag("ad_channel_chip_${ch.id}")
                        )
                    }
                }
            }
        } else if (placementMode == AdPlacementMode.CUSTOM_CHANNEL_NAME) {
            OutlinedTextField(
                value = customChannelName,
                onValueChange = onCustomChannelNameChange,
                label = { Text(adStrings.writeChannelNameLabel) },
                leadingIcon = { Icon(Icons.Filled.Tv, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("ad_custom_channel_input")
            )
        }

        HorizontalDivider(color = AdsCenterPalette.CardBorder)

        Text(
            text = adStrings.countrySelectionTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = AdsCenterPalette.TextPrimary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(enabledCountries, key = { it.code }) { country ->
                val isSelected = country.code in selectedCountryCodes
                AdsSelectablePillChip(
                    selected = isSelected,
                    label = country.displayName(language),
                    leadingBadge = country.flagEmoji(),
                    onClick = { onToggleTargetCountry(country.code) },
                    modifier = Modifier.testTag("ad_country_chip_${country.code}")
                )
            }
        }

        if (showSpecialBoost) {
            HorizontalDivider(color = AdsCenterPalette.CardBorder)
            Text(
                text = adStrings.specialPackageTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = AdsCenterPalette.TextPrimary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdSpecialPackage.entries) { pkg ->
                    AdsSelectablePillChip(
                        selected = specialPackage == pkg,
                        label = pkg.label(language),
                        onClick = { onSelectSpecialPackage(pkg) },
                        modifier = Modifier.testTag("ad_special_pkg_chip_${pkg.code}")
                    )
                }
            }
        }
    }
}

@Composable
private fun WorldMapAccentGraphic(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = 88.dp, height = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(AdsCenterPalette.SoftSurface),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = size.width
            val h = size.height
            val blobColor = Color(0xFFD8B4FE).copy(alpha = 0.65f)
            drawCircle(blobColor, radius = w * 0.16f, center = Offset(w * 0.25f, h * 0.42f))
            drawCircle(blobColor, radius = w * 0.20f, center = Offset(w * 0.56f, h * 0.48f))
            drawCircle(blobColor, radius = w * 0.13f, center = Offset(w * 0.80f, h * 0.66f))
            val pinCenter = Offset(w * 0.55f, h * 0.36f)
            drawCircle(Color(0xFFEF4444), radius = 6.dp.toPx(), center = pinCenter)
            drawCircle(Color.White, radius = 2.4.dp.toPx(), center = pinCenter)
            val tail = Path().apply {
                moveTo(pinCenter.x - 4.dp.toPx(), pinCenter.y + 3.dp.toPx())
                lineTo(pinCenter.x + 4.dp.toPx(), pinCenter.y + 3.dp.toPx())
                lineTo(pinCenter.x, pinCenter.y + 11.dp.toPx())
                close()
            }
            drawPath(tail, color = Color(0xFFEF4444))
        }
    }
}

@Composable
private fun OwnerPackagesAccordionCard(
    language: AppLanguage,
    isBn: Boolean,
    adStrings: AdPromotionUiStrings,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    enabledCurrencies: List<AdCurrencyOption>,
    selectedCurrency: AdCurrencyOption,
    onSelectCurrency: (AdCurrencyOption) -> Unit,
    enabledPackages: List<AdPackageEntity>,
    selectedPackageId: String,
    onSelectPackage: (AdPackageEntity) -> Unit,
    onClearPackage: () -> Unit
) {
    AdsWhiteSectionCard(modifier = Modifier.testTag("ad_packages_section")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleExpand),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.Inventory2, contentDescription = null, tint = AdsCenterPalette.RoyalPurple)
                Text(
                    text = "${adStrings.packagesToggleTitle} (${enabledPackages.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = AdsCenterPalette.TextPrimary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = AdsCenterPalette.RoyalPurple
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(enabledCurrencies, key = { it.code }) { curr ->
                AdsSelectablePillChip(
                    selected = selectedCurrency == curr,
                    label = "${curr.symbol} ${curr.code}",
                    onClick = { onSelectCurrency(curr) },
                    modifier = Modifier.testTag("pkg_currency_chip_${curr.code}")
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = adStrings.choosePackageHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = AdsCenterPalette.TextSecondary
                )
                enabledPackages.forEach { pkg ->
                    AdPackageSelectionCard(
                        pkg = pkg,
                        isSelected = selectedPackageId == pkg.id,
                        isBn = isBn,
                        currency = selectedCurrency,
                        language = language,
                        adStrings = adStrings,
                        onSelect = { onSelectPackage(pkg) }
                    )
                }
                OutlinedButton(
                    onClick = onClearPackage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("ad_custom_campaign_btn")
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(adStrings.useCustomCampaignBtn)
                }
            }
        }
    }
}
