package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.AdPromotionUiStrings
import com.example.model.AdCountryOption
import com.example.model.AdEntityType
import com.example.model.AppLanguage
import com.example.ui.theme.TuboxCrimson

@Composable
internal fun AdsCenterAdvertiserPage(
    language: AppLanguage,
    adStrings: AdPromotionUiStrings,
    entityType: AdEntityType,
    onSelectEntityType: (AdEntityType) -> Unit,
    enabledCountries: List<AdCountryOption>,
    customCountries: List<String>,
    selectedCountry: AdCountryOption,
    customCountryLabel: String,
    onSelectBuiltInCountry: (AdCountryOption) -> Unit,
    onSelectCustomCountry: (String) -> Unit,
    companyName: String,
    onCompanyNameChange: (String) -> Unit,
    regNumber: String,
    onRegNumberChange: (String) -> Unit,
    contactName: String,
    onContactNameChange: (String) -> Unit,
    stateProvince: String,
    onStateProvinceChange: (String) -> Unit,
    postalCode: String,
    onPostalCodeChange: (String) -> Unit,
    city: String,
    onCityChange: (String) -> Unit,
    fullAddress: String,
    onFullAddressChange: (String) -> Unit,
    phoneCountryCode: String,
    onPhoneCountryCodeChange: (String) -> Unit,
    phoneNumber: String,
    onPhoneNumberChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    validationError: String?,
    onCompleteRegistrationClick: () -> Unit
) {
    var countryDropdownExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 820.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("ads_page_2_advertiser"),
            contentPadding = PaddingValues(horizontal = if (isWide) 24.dp else 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(
                    modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdsSectionBannerHeader(
                        icon = Icons.Filled.Person,
                        title = adStrings.entityTypeTitle
                    )

                    AdsWhiteSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdEntityType.entries.forEach { et ->
                                val selected = entityType == et
                                val shape = RoundedCornerShape(14.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clip(shape)
                                        .then(
                                            if (selected) {
                                                Modifier.background(AdsPurpleGradient)
                                            } else {
                                                Modifier
                                                    .background(Color.White)
                                                    .border(1.2.dp, AdsCenterPalette.CardBorder, shape)
                                            }
                                        )
                                        .clickable { onSelectEntityType(et) }
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                        .testTag("ad_entity_type_${et.code}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (et == AdEntityType.INDIVIDUAL) Icons.Filled.Person else Icons.Filled.Business,
                                            contentDescription = null,
                                            tint = if (selected) Color.White else AdsCenterPalette.RoyalPurple,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = et.label(language),
                                            color = if (selected) Color.White else AdsCenterPalette.TextPrimary,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AdsSectionBannerHeader(
                        icon = Icons.Filled.LocationOn,
                        title = adStrings.advertiserPersonalInfoTitle
                    )

                    AdsWhiteSectionCard {
                        Text(
                            text = adStrings.countryPickerLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AdsCenterPalette.TextPrimary
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedCard(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, AdsCenterPalette.CardBorder),
                                colors = CardDefaults.outlinedCardColors(containerColor = AdsCenterPalette.SoftSurface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { countryDropdownExpanded = true }
                                    .testTag("ad_country_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = if (customCountryLabel.isBlank()) selectedCountry.flagEmoji() else "🌐",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (customCountryLabel.isNotBlank()) customCountryLabel else selectedCountry.displayName(language),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = AdsCenterPalette.TextPrimary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = AdsCenterPalette.RoyalPurple
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = countryDropdownExpanded,
                                onDismissRequest = { countryDropdownExpanded = false }
                            ) {
                                enabledCountries.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text("${c.flagEmoji()} ${c.displayName(language)} (${c.phoneCode})") },
                                        onClick = {
                                            onSelectBuiltInCountry(c)
                                            countryDropdownExpanded = false
                                        }
                                    )
                                }
                                customCountries.forEach { customC ->
                                    DropdownMenuItem(
                                        text = { Text("🌐 $customC") },
                                        onClick = {
                                            onSelectCustomCountry(customC)
                                            countryDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(enabledCountries, key = { "country_form_${it.code}" }) { c ->
                                AdsSelectablePillChip(
                                    selected = selectedCountry == c && customCountryLabel.isBlank(),
                                    label = "${c.displayName(language)} (${c.phoneCode})",
                                    leadingBadge = c.flagEmoji(),
                                    onClick = { onSelectBuiltInCountry(c) },
                                    modifier = Modifier.testTag("ad_country_picker_${c.code}")
                                )
                            }
                            items(customCountries) { customC ->
                                AdsSelectablePillChip(
                                    selected = customCountryLabel == customC,
                                    label = customC,
                                    onClick = { onSelectCustomCountry(customC) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = companyName,
                            onValueChange = onCompanyNameChange,
                            label = {
                                Text(
                                    if (entityType == AdEntityType.COMPANY) "${adStrings.companyNameLabel} *"
                                    else "${adStrings.companyNameLabel} (${adStrings.optionalTag})"
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.Apartment, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_company_name_input")
                        )

                        OutlinedTextField(
                            value = regNumber,
                            onValueChange = onRegNumberChange,
                            label = { Text(adStrings.regNumberLabel) },
                            leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_reg_no_input")
                        )

                        OutlinedTextField(
                            value = contactName,
                            onValueChange = onContactNameChange,
                            label = { Text(adStrings.contactNameLabel) },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_contact_name_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = stateProvince,
                                onValueChange = onStateProvinceChange,
                                label = { Text(selectedCountry.stateLabel(language)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("ad_state_input")
                            )
                            OutlinedTextField(
                                value = postalCode,
                                onValueChange = onPostalCodeChange,
                                label = { Text(selectedCountry.postalLabel(language)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("ad_postal_input")
                            )
                        }

                        OutlinedTextField(
                            value = city,
                            onValueChange = onCityChange,
                            label = { Text(adStrings.cityLabel) },
                            leadingIcon = { Icon(Icons.Filled.LocationCity, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_city_input")
                        )

                        OutlinedTextField(
                            value = fullAddress,
                            onValueChange = onFullAddressChange,
                            label = { Text(adStrings.addressLabel) },
                            leadingIcon = { Icon(Icons.Filled.Home, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_address_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = phoneCountryCode,
                                onValueChange = onPhoneCountryCodeChange,
                                label = { Text(adStrings.phoneCodeLabel) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.width(96.dp).testTag("ad_phone_code_input")
                            )
                            OutlinedTextField(
                                value = phoneNumber,
                                onValueChange = onPhoneNumberChange,
                                label = { Text(adStrings.mobileLabel) },
                                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("ad_phone_input")
                            )
                        }

                        OutlinedTextField(
                            value = email,
                            onValueChange = onEmailChange,
                            label = { Text(adStrings.emailLabel) },
                            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null, tint = AdsCenterPalette.RoyalPurple) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("ad_email_input")
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AdsCenterPalette.HeroLavender.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, AdsCenterPalette.CardBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = AdsCenterPalette.RoyalPurple,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = adStrings.verificationTrustNote,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = AdsCenterPalette.TextPrimary
                            )
                        }
                    }

                    if (!validationError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = TuboxCrimson.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, TuboxCrimson),
                            modifier = Modifier.testTag("ad_page2_error_banner")
                        ) {
                            Text(
                                text = validationError,
                                color = TuboxCrimson,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    AdsPurpleGradientCtaButton(
                        text = adStrings.completeRegistrationCta,
                        icon = Icons.Filled.CheckCircle,
                        onClick = onCompleteRegistrationClick,
                        modifier = Modifier.testTag("ad_page2_complete_cta")
                    )
                }
            }
        }
    }
}
