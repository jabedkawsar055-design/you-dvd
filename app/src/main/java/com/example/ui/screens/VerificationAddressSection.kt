package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelVerificationControlConfigEntity
import com.example.data.local.GeoAdminUnitEntity
import com.example.data.local.GeoCountryEntity
import com.example.ui.viewmodel.TuboxViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerificationAddressSection(
    vm: TuboxViewModel,
    controls: ChannelVerificationControlConfigEntity,
    geoCountries: List<GeoCountryEntity>,
    selectedCountry: GeoCountryEntity,
    divisionOrState: String,
    districtOrCity: String,
    thanaOrLocalArea: String,
    postOffice: String,
    postalCode: String,
    villageStreetAddress: String,
    isBn: Boolean,
    onCountrySelected: (GeoCountryEntity) -> Unit,
    onDivisionChanged: (String) -> Unit,
    onDistrictChanged: (String) -> Unit,
    onThanaChanged: (String) -> Unit,
    onPostOfficeChanged: (name: String, autoPostal: String) -> Unit,
    onPostalCodeChanged: (String) -> Unit,
    onVillageChanged: (String) -> Unit
) {
    var showCountrySearchDialog by remember { mutableStateOf(false) }
    var showDistrictSearchDialog by remember { mutableStateOf(false) }

    val divisions by produceState(
        initialValue = emptyList<GeoAdminUnitEntity>(),
        key1 = selectedCountry.isoCode
    ) {
        value = if (selectedCountry.hasDivisions) vm.loadGeoDivisions(selectedCountry.isoCode) else emptyList()
    }
    val matchedDivision = remember(divisions, divisionOrState) {
        divisions.firstOrNull {
            it.nameBn.equals(divisionOrState, ignoreCase = true) ||
                it.nameEn.equals(divisionOrState, ignoreCase = true)
        }
    }

    val districts by produceState(
        initialValue = emptyList<GeoAdminUnitEntity>(),
        key1 = selectedCountry.isoCode,
        key2 = selectedCountry.hasDivisions,
        key3 = matchedDivision?.id
    ) {
        value = when {
            !selectedCountry.hasDistricts -> emptyList()
            !selectedCountry.hasDivisions -> vm.loadGeoDistricts(selectedCountry.isoCode, "")
            matchedDivision != null -> vm.loadGeoDistricts(selectedCountry.isoCode, matchedDivision.id)
            else -> emptyList()
        }
    }
    val matchedDistrict = remember(districts, districtOrCity) {
        districts.firstOrNull {
            it.nameBn.equals(districtOrCity, ignoreCase = true) ||
                it.nameEn.equals(districtOrCity, ignoreCase = true)
        }
    }

    val thanas by produceState(
        initialValue = emptyList<GeoAdminUnitEntity>(),
        key1 = selectedCountry.isoCode,
        key2 = selectedCountry.hasThana,
        key3 = matchedDistrict?.id
    ) {
        value = if (selectedCountry.hasThana && matchedDistrict != null) {
            vm.loadGeoThanas(selectedCountry.isoCode, matchedDistrict.id)
        } else {
            emptyList()
        }
    }
    val matchedThana = remember(thanas, thanaOrLocalArea) {
        thanas.firstOrNull {
            it.nameBn.equals(thanaOrLocalArea, ignoreCase = true) ||
                it.nameEn.equals(thanaOrLocalArea, ignoreCase = true)
        }
    }

    val postOffices by produceState(
        initialValue = emptyList<GeoAdminUnitEntity>(),
        key1 = selectedCountry.isoCode,
        key2 = selectedCountry.hasPostOffice,
        key3 = matchedThana?.id
    ) {
        value = if (selectedCountry.hasPostOffice && matchedThana != null) {
            vm.loadGeoPostOffices(selectedCountry.isoCode, matchedThana.id)
        } else {
            emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("verify_address_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = "3",
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
            Text(
                text = if (isBn) "দেশভিত্তিক ঠিকানা নির্বাচন ব্যবস্থা" else "Country-Based Cascading Address",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Step 1: Country picker (only show here if countrySelectionEnabled or part of address)
        if (controls.countrySelectionEnabled || controls.countryAddressEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCountrySearchDialog = true }
                    .testTag("verify_country_dropdown")
            ) {
                OutlinedTextField(
                    value = "${selectedCountry.flagEmoji} ${if (isBn) selectedCountry.nameBn else selectedCountry.nameEn} (${selectedCountry.dialCode})",
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    label = {
                        Text(
                            if (isBn) "ধাপ ১: দেশ নির্বাচন করুন (${geoCountries.size}টি দেশ) *"
                            else "Step 1: Select Country (${geoCountries.size} Countries) *"
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
                    trailingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search Country") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Step 2: Division / State (hidden if country does not have divisions OR Owner turned it OFF)
        if (controls.divisionStateEnabled && selectedCountry.hasDivisions) {
            val divLabel = if (isBn) "ধাপ ২: ${selectedCountry.divisionLabelBn} *" else "Step 2: ${selectedCountry.divisionLabelEn} *"
            var divExpanded by remember { mutableStateOf(false) }
            var divCustomMode by remember(selectedCountry.isoCode) { mutableStateOf(false) }

            if (divisions.isNotEmpty() && !divCustomMode) {
                ExposedDropdownMenuBox(
                    expanded = divExpanded,
                    onExpandedChange = { divExpanded = !divExpanded }
                ) {
                    OutlinedTextField(
                        value = divisionOrState,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(divLabel) },
                        placeholder = { Text(if (isBn) "বিভাগ / রাজ্য বেছে নিন" else "Select Division / State") },
                        leadingIcon = { Icon(Icons.Filled.Apartment, contentDescription = null) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = divExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                            .testTag("verify_division_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = divExpanded,
                        onDismissRequest = { divExpanded = false }
                    ) {
                        divisions.forEach { div ->
                            val label = if (isBn) div.nameBn else div.nameEn
                            DropdownMenuItem(
                                text = { Text("$label (${div.nameEn})") },
                                onClick = {
                                    onDivisionChanged(label)
                                    divExpanded = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (isBn) "অন্যান্য / নিজে লিখুন..." else "Other / Enter manually...") },
                            onClick = {
                                divCustomMode = true
                                onDivisionChanged("")
                                divExpanded = false
                            }
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = divisionOrState,
                    onValueChange = { onDivisionChanged(it) },
                    label = { Text(divLabel) },
                    placeholder = {
                        Text(
                            if (divisions.isEmpty()) {
                                if (isBn) "এই দেশের ${selectedCountry.divisionLabelBn} লিখুন" else "Enter ${selectedCountry.divisionLabelEn}"
                            } else {
                                if (isBn) "${selectedCountry.divisionLabelBn} লিখুন" else "Enter ${selectedCountry.divisionLabelEn}"
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Apartment, contentDescription = null) },
                    trailingIcon = if (divisions.isNotEmpty()) {
                        {
                            TextButton(onClick = { divCustomMode = false }) {
                                Text(if (isBn) "তালিকা" else "List")
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_division_manual_input")
                )
            }
        }

        // Step 3: District / City (filtered by division + searchable!)
        if (controls.districtCityEnabled && selectedCountry.hasDistricts) {
            val distLabel = if (isBn) "ধাপ ৩: ${selectedCountry.districtLabelBn} *" else "Step 3: ${selectedCountry.districtLabelEn} *"
            var distCustomMode by remember(selectedCountry.isoCode, divisionOrState) { mutableStateOf(false) }

            if (districts.isNotEmpty() && !distCustomMode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDistrictSearchDialog = true }
                        .testTag("verify_district_dropdown")
                ) {
                    OutlinedTextField(
                        value = districtOrCity,
                        onValueChange = {},
                        readOnly = true,
                        enabled = false,
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        label = { Text(distLabel) },
                        placeholder = { Text(if (isBn) "${selectedCountry.districtLabelBn} খুঁজুন বা বেছে নিন" else "Search & select ${selectedCountry.districtLabelEn}") },
                        leadingIcon = { Icon(Icons.Filled.LocationCity, contentDescription = null) },
                        trailingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search District") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                OutlinedTextField(
                    value = districtOrCity,
                    onValueChange = { onDistrictChanged(it) },
                    label = { Text(distLabel) },
                    placeholder = {
                        Text(
                            if (selectedCountry.hasDivisions && divisionOrState.isBlank()) {
                                if (isBn) "প্রথমে ${selectedCountry.divisionLabelBn} বেছে নিন অথবা নিজে লিখুন" else "Select ${selectedCountry.divisionLabelEn} first or type"
                            } else {
                                if (isBn) "${selectedCountry.districtLabelBn} লিখুন" else "Enter ${selectedCountry.districtLabelEn}"
                            }
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.LocationCity, contentDescription = null) },
                    trailingIcon = if (districts.isNotEmpty()) {
                        {
                            TextButton(onClick = { distCustomMode = false }) {
                                Text(if (isBn) "তালিকা" else "List")
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_district_manual_input")
                )
            }

            if (showDistrictSearchDialog) {
                AdminUnitSearchDialog(
                    title = if (isBn) "${selectedCountry.districtLabelBn} খুঁজুন" else "Search ${selectedCountry.districtLabelEn}",
                    units = districts,
                    isBn = isBn,
                    onSelect = { unit ->
                        onDistrictChanged(if (isBn) unit.nameBn else unit.nameEn)
                        showDistrictSearchDialog = false
                    },
                    onManualEntry = {
                        distCustomMode = true
                        showDistrictSearchDialog = false
                    },
                    onDismiss = { showDistrictSearchDialog = false }
                )
            }
        }

        // Step 4: Thana / Upazila / Local Area
        if (controls.thanaLocalAreaEnabled && selectedCountry.hasThana) {
            val thanaLabel = if (isBn) "ধাপ ৪: ${selectedCountry.thanaLabelBn} *" else "Step 4: ${selectedCountry.thanaLabelEn} *"
            var thanaExpanded by remember { mutableStateOf(false) }
            var thanaCustomMode by remember(districtOrCity) { mutableStateOf(false) }

            if (thanas.isNotEmpty() && !thanaCustomMode) {
                ExposedDropdownMenuBox(
                    expanded = thanaExpanded,
                    onExpandedChange = { thanaExpanded = !thanaExpanded }
                ) {
                    OutlinedTextField(
                        value = thanaOrLocalArea,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(thanaLabel) },
                        placeholder = { Text(if (isBn) "${selectedCountry.thanaLabelBn} বেছে নিন" else "Select ${selectedCountry.thanaLabelEn}") },
                        leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = thanaExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                            .testTag("verify_thana_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = thanaExpanded,
                        onDismissRequest = { thanaExpanded = false }
                    ) {
                        thanas.forEach { th ->
                            val label = if (isBn) th.nameBn else th.nameEn
                            DropdownMenuItem(
                                text = { Text("$label (${th.nameEn})") },
                                onClick = {
                                    onThanaChanged(label)
                                    thanaExpanded = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (isBn) "অন্যান্য / নিজে লিখুন..." else "Other / Enter manually...") },
                            onClick = {
                                thanaCustomMode = true
                                onThanaChanged("")
                                thanaExpanded = false
                            }
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = thanaOrLocalArea,
                    onValueChange = { onThanaChanged(it) },
                    label = { Text(thanaLabel) },
                    placeholder = { Text(if (isBn) "${selectedCountry.thanaLabelBn} লিখুন" else "Enter ${selectedCountry.thanaLabelEn}") },
                    leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null) },
                    trailingIcon = if (thanas.isNotEmpty()) {
                        {
                            TextButton(onClick = { thanaCustomMode = false }) {
                                Text(if (isBn) "তালিকা" else "List")
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_thana_manual_input")
                )
            }
        }

        // Step 5: Post Office + Auto-filled Postal Code
        if (controls.postOfficeEnabled && selectedCountry.hasPostOffice) {
            val poLabel = if (isBn) "ধাপ ৫: ${selectedCountry.postOfficeLabelBn}" else "Step 5: ${selectedCountry.postOfficeLabelEn}"
            var poExpanded by remember { mutableStateOf(false) }
            var poCustomMode by remember(thanaOrLocalArea) { mutableStateOf(false) }

            if (postOffices.isNotEmpty() && !poCustomMode) {
                ExposedDropdownMenuBox(
                    expanded = poExpanded,
                    onExpandedChange = { poExpanded = !poExpanded }
                ) {
                    OutlinedTextField(
                        value = postOffice,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(poLabel) },
                        placeholder = { Text(if (isBn) "পোস্ট অফিস বেছে নিন" else "Select Post Office") },
                        leadingIcon = { Icon(Icons.Filled.LocalPostOffice, contentDescription = null) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = poExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                            .testTag("verify_post_office_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = poExpanded,
                        onDismissRequest = { poExpanded = false }
                    ) {
                        postOffices.forEach { po ->
                            val label = if (isBn) po.nameBn else po.nameEn
                            val codeSuffix = if (po.postalCode.isNotBlank()) " — ${po.postalCode}" else ""
                            DropdownMenuItem(
                                text = { Text("$label$codeSuffix") },
                                onClick = {
                                    onPostOfficeChanged(label, po.postalCode)
                                    poExpanded = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (isBn) "অন্যান্য / নিজে লিখুন..." else "Other / Enter manually...") },
                            onClick = {
                                poCustomMode = true
                                onPostOfficeChanged("", "")
                                poExpanded = false
                            }
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = postOffice,
                    onValueChange = { onPostOfficeChanged(it, postalCode) },
                    label = { Text(poLabel) },
                    placeholder = { Text(if (isBn) "${selectedCountry.postOfficeLabelBn} লিখুন" else "Enter ${selectedCountry.postOfficeLabelEn}") },
                    leadingIcon = { Icon(Icons.Filled.LocalPostOffice, contentDescription = null) },
                    trailingIcon = if (postOffices.isNotEmpty()) {
                        {
                            TextButton(onClick = { poCustomMode = false }) {
                                Text(if (isBn) "তালিকা" else "List")
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_post_office_manual_input")
                )
            }
        }

        if (controls.postalCodeEnabled && selectedCountry.hasPostalCode) {
            OutlinedTextField(
                value = postalCode,
                onValueChange = { onPostalCodeChanged(it) },
                label = {
                    Text(if (isBn) selectedCountry.postalCodeLabelBn else selectedCountry.postalCodeLabelEn)
                },
                placeholder = { Text("e.g. 1209") },
                leadingIcon = { Icon(Icons.Filled.Tag, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_postal_code_input")
            )
        }

        // Step 6: Village / Street / House
        if (controls.villageFullAddressEnabled) {
            OutlinedTextField(
                value = villageStreetAddress,
                onValueChange = { onVillageChanged(it) },
                label = {
                    Text(if (isBn) "গ্রাম / মহল্লা / রাস্তা / বাড়ির ঠিকানা *" else "Village / Street / House Address *")
                },
                placeholder = {
                    Text(if (isBn) "যেমন: বাসা #১২, রোড নং ৩, ধানমন্ডি, ঢাকা" else "e.g. House #12, Road 3")
                },
                leadingIcon = { Icon(Icons.Filled.Home, contentDescription = null) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_village_address_input")
            )
        }

        if (divisions.isEmpty() && selectedCountry.hasDivisions) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isBn) {
                            "${selectedCountry.nameBn}-এর জন্য স্থানীয় বিভাগ/জেলা তালিকা অফলাইনে সীমিত—তাই সরাসরি ম্যানুয়াল ইনপুট চালু আছে।"
                        } else {
                            "Offline sub-division seed for ${selectedCountry.nameEn} is partial; manual entry is enabled cleanly."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }

    if (showCountrySearchDialog) {
        CountrySearchPickerDialog(
            countries = geoCountries,
            selectedIso = selectedCountry.isoCode,
            isBn = isBn,
            onSelect = { country ->
                onCountrySelected(country)
                showCountrySearchDialog = false
            },
            onDismiss = { showCountrySearchDialog = false }
        )
    }
}

@Composable
private fun CountrySearchPickerDialog(
    countries: List<GeoCountryEntity>,
    selectedIso: String,
    isBn: Boolean,
    onSelect: (GeoCountryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(countries, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) countries
        else countries.filter {
            it.nameEn.lowercase().contains(q) ||
                it.nameBn.lowercase().contains(q) ||
                it.isoCode.lowercase().contains(q) ||
                it.dialCode.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isBn) "দেশ নির্বাচন করুন (${countries.size}টি দেশ)" else "Select Country (${countries.size})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isBn) "দেশের নাম বা কোড লিখুন..." else "Search country or code...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("country_picker_search_input")
                )
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.isoCode }) { c ->
                        val isSelected = c.isoCode == selectedIso
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onSelect(c) }
                                .testTag("country_item_${c.isoCode}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(c.flagEmoji, style = MaterialTheme.typography.titleMedium)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isBn) c.nameBn else c.nameEn,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Text(
                                        text = "${c.nameEn} • ${c.isoCode} (${c.dialCode})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বন্ধ করুন" else "Close")
            }
        }
    )
}

@Composable
private fun AdminUnitSearchDialog(
    title: String,
    units: List<GeoAdminUnitEntity>,
    isBn: Boolean,
    onSelect: (GeoAdminUnitEntity) -> Unit,
    onManualEntry: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(units, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) units
        else units.filter {
            it.nameEn.lowercase().contains(q) || it.nameBn.lowercase().contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isBn) "নাম দিয়ে খুঁজুন..." else "Search by name...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("district_picker_search_input")
                )
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.id }) { unit ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onSelect(unit) }
                                .testTag("admin_unit_${unit.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(if (isBn) unit.nameBn else unit.nameEn, style = MaterialTheme.typography.bodyLarge)
                                    Text(unit.nameEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Filled.ChevronRight, contentDescription = null)
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onManualEntry) {
                Text(if (isBn) "নিজে লিখুন" else "Manual Entry")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বন্ধ করুন" else "Close")
            }
        }
    )
}
