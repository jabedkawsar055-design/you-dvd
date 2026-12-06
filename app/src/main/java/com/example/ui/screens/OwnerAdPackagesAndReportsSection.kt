package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.model.*
import com.example.ui.components.MetricStatCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun OwnerAdPackagesManagerSection(
    packages: List<AdPackageEntity>,
    adTypes: List<AdTypeConfigEntity>,
    isBn: Boolean,
    vm: TuboxViewModel
) {
    var editingPkg by remember { mutableStateOf<AdPackageEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_ad_packages_section")
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "বিজ্ঞাপন প্যাকেজ সমূহ (${packages.size})" else "Owner Ad Packages (${packages.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = {
                        editingPkg = AdPackageEntity(
                            id = "",
                            name = "",
                            nameBn = "",
                            adTypeCode = adTypes.firstOrNull()?.code ?: "SKIPPABLE_VIDEO",
                            durationSeconds = 15,
                            isSkippable = true,
                            skipAfterSeconds = 5,
                            dailyMinutesLimit = 60,
                            campaignDays = 7,
                            targetImpressions = 10000L,
                            priceBdt = 1500.0,
                            extraChargePer1kBdt = 50.0,
                            terms = "Standard YOU DVD Ads Center terms apply.",
                            isEnabled = true
                        )
                        showEditor = true
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("owner_create_ad_package_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "নতুন প্যাকেজ" else "New Package")
                }
            }
        }

        items(packages, key = { it.id }) { pkg ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(
                    1.dp,
                    if (pkg.isEnabled) TuboxEmerald.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("owner_pkg_card_${pkg.id}")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pkg.name} (${pkg.nameBn})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${pkg.adTypeCode} • ${pkg.durationSeconds}s • ${if (pkg.isSkippable) "Skip@${pkg.skipAfterSeconds}s" else "Non-Skippable"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Switch(
                            checked = pkg.isEnabled,
                            onCheckedChange = { vm.ownerToggleAdPackage(pkg.id, it) },
                            modifier = Modifier.testTag("owner_pkg_switch_${pkg.id}")
                        )
                    }
                    Text(
                        text = "${pkg.dailyMinutesLimit}m/day • ${pkg.campaignDays} days • Target: ${pkg.targetImpressions} imp • ৳${"%.0f".format(pkg.priceBdt)} (+৳${"%.0f".format(pkg.extraChargePer1kBdt)}/1k)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (pkg.terms.isNotBlank()) {
                        Text(pkg.terms, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                editingPkg = pkg
                                showEditor = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("owner_edit_pkg_${pkg.id}")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "সম্পাদনা" else "Edit")
                        }
                        OutlinedButton(
                            onClick = { vm.ownerDeleteAdPackage(pkg.id) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("owner_delete_pkg_${pkg.id}")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = TuboxCrimson)
                        }
                    }
                }
            }
        }
    }

    if (showEditor && editingPkg != null) {
        val base = editingPkg!!
        var name by remember(base.id) { mutableStateOf(base.name) }
        var nameBn by remember(base.id) { mutableStateOf(base.nameBn) }
        var adTypeCode by remember(base.id) { mutableStateOf(base.adTypeCode) }
        var durationStr by remember(base.id) { mutableStateOf(base.durationSeconds.toString()) }
        var isSkippable by remember(base.id) { mutableStateOf(base.isSkippable) }
        var skipStr by remember(base.id) { mutableStateOf(base.skipAfterSeconds.toString()) }
        var dailyMinStr by remember(base.id) { mutableStateOf(base.dailyMinutesLimit.toString()) }
        var daysStr by remember(base.id) { mutableStateOf(base.campaignDays.toString()) }
        var targetImpStr by remember(base.id) { mutableStateOf(base.targetImpressions.toString()) }
        var priceStr by remember(base.id) { mutableStateOf(base.priceBdt.toInt().toString()) }
        var extraStr by remember(base.id) { mutableStateOf(base.extraChargePer1kBdt.toInt().toString()) }
        var terms by remember(base.id) { mutableStateOf(base.terms) }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (base.id.isBlank()) (if (isBn) "নতুন প্যাকেজ তৈরি" else "Create Ad Package") else (if (isBn) "প্যাকেজ আপডেট" else "Edit Ad Package")) },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 420.dp)
                ) {
                    item {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Package Name (EN) *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("pkg_editor_name"))
                    }
                    item {
                        OutlinedTextField(value = nameBn, onValueChange = { nameBn = it }, label = { Text("প্যাকেজের নাম (বাংলা)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Text(if (isBn) "বিজ্ঞাপনের ধরন:" else "Ad Type:", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(adTypes, key = { it.code }) { t ->
                                FilterChip(
                                    selected = adTypeCode == t.code,
                                    onClick = { adTypeCode = t.code },
                                    label = { Text(if (isBn) t.nameBn else t.nameEn) }
                                )
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = durationStr, onValueChange = { durationStr = it.filter(Char::isDigit) }, label = { Text("Length (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = skipStr, onValueChange = { skipStr = it.filter(Char::isDigit) }, label = { Text("Skip Delay (s)") }, singleLine = true, modifier = Modifier.weight(1f), enabled = isSkippable)
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isBn) "স্কিপযোগ্য (Skippable)" else "Skippable Ad", modifier = Modifier.weight(1f))
                            Switch(checked = isSkippable, onCheckedChange = { isSkippable = it })
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = dailyMinStr, onValueChange = { dailyMinStr = it.filter(Char::isDigit) }, label = { Text("Daily Min Limit") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = daysStr, onValueChange = { daysStr = it.filter(Char::isDigit) }, label = { Text("Total Days") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = targetImpStr, onValueChange = { targetImpStr = it.filter(Char::isDigit) }, label = { Text("Impressions Target") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = priceStr, onValueChange = { priceStr = it.filter(Char::isDigit) }, label = { Text("Total Price (BDT)") }, singleLine = true, modifier = Modifier.weight(1f).testTag("pkg_editor_price"))
                        }
                    }
                    item {
                        OutlinedTextField(value = extraStr, onValueChange = { extraStr = it.filter(Char::isDigit) }, label = { Text("Extra Charge / 1k Imp (BDT)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        OutlinedTextField(value = terms, onValueChange = { terms = it }, label = { Text("Package Terms") }, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.ownerUpsertAdPackage(
                            base.copy(
                                name = name,
                                nameBn = nameBn,
                                adTypeCode = adTypeCode,
                                durationSeconds = durationStr.toIntOrNull() ?: 15,
                                isSkippable = isSkippable,
                                skipAfterSeconds = skipStr.toIntOrNull() ?: 5,
                                dailyMinutesLimit = dailyMinStr.toIntOrNull() ?: 60,
                                campaignDays = daysStr.toIntOrNull() ?: 7,
                                targetImpressions = targetImpStr.toLongOrNull() ?: 10000L,
                                priceBdt = priceStr.toDoubleOrNull() ?: 1500.0,
                                extraChargePer1kBdt = extraStr.toDoubleOrNull() ?: 50.0,
                                terms = terms
                            )
                        ) { showEditor = false }
                    },
                    modifier = Modifier.testTag("pkg_editor_save_btn")
                ) {
                    Text(if (isBn) "সংরক্ষণ করুন" else "Save Package")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text(if (isBn) "বাতিল" else "Cancel") }
            }
        )
    }
}

@Composable
fun OwnerAdIncomeReportsSection(
    campaigns: List<AdCampaignEntity>,
    packages: List<AdPackageEntity>,
    metrics: List<AdDailyMetricEntity>,
    isBn: Boolean,
    vm: TuboxViewModel
) {
    val context = LocalContext.current
    var reportPeriod by remember { mutableStateOf(AdReportPeriod.MONTHLY) }
    val summary = remember(campaigns, packages, metrics, reportPeriod) {
        vm.repository.adEngine.buildOwnerAdRevenueSummary(campaigns, packages, metrics, reportPeriod)
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_ad_income_reports_section")
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "বিজ্ঞাপন আয় ও সম্পূর্ণ রিপোর্ট" else "Ads Income & Reports",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = {
                        vm.exportOwnerAdReportCsv(context, summary, campaigns) { uri ->
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "YOU DVD Ads Revenue Report")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(share, if (isBn) "রিপোর্ট সংরক্ষণ / শেয়ার করুন" else "Download / Share CSV Report"))
                            }
                        }
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("owner_export_ad_csv_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "রিপোর্ট ডাউনলোড" else "Export CSV")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard(if (isBn) "মোট বিজ্ঞাপনদাতা" else "Advertisers", "${summary.totalAdvertisers}", icon = Icons.Filled.Business, modifier = Modifier.weight(1f))
                MetricStatCard(if (isBn) "মোট বিজ্ঞাপন" else "Total Ads", "${summary.totalCampaigns}", icon = Icons.Filled.Campaign, accentColor = TuboxViolet, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard(if (isBn) "যাচাইকৃত আয়" else "Verified Revenue", "৳${"%.0f".format(summary.verifiedRevenueBdt)}", icon = Icons.Filled.Paid, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
                MetricStatCard(if (isBn) "অপেক্ষমাণ পেমেন্ট" else "Pending Pay", "৳${"%.0f".format(summary.pendingRevenueBdt)}", icon = Icons.Filled.HourglassBottom, accentColor = TuboxAmber, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard(if (isBn) "দৈনিক / মাসিক আয়" else "Daily / Monthly", "৳${"%.0f".format(summary.dailyRevenueBdt)} / ৳${"%.0f".format(summary.monthlyRevenueBdt)}", icon = Icons.Filled.CalendarToday, accentColor = TuboxLiveCyan, modifier = Modifier.weight(1f))
                MetricStatCard(if (isBn) "বার্ষিক আয়" else "Yearly Revenue", "৳${"%.0f".format(summary.yearlyRevenueBdt)}", icon = Icons.Filled.TrendingUp, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricStatCard(if (isBn) "অনুমোদিত / চলমান" else "Approved / Run", "${summary.approvedCampaigns} / ${summary.runningCampaigns}", icon = Icons.Filled.Verified, accentColor = TuboxEmerald, modifier = Modifier.weight(1f))
                MetricStatCard(if (isBn) "মোট ইমপ্রেশন" else "Impressions", "${summary.totalImpressions}", icon = Icons.Filled.Visibility, accentColor = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdReportPeriod.entries.forEach { p ->
                    FilterChip(
                        selected = reportPeriod == p,
                        onClick = { reportPeriod = p },
                        label = { Text(p.label(isBn)) },
                        modifier = Modifier.testTag("owner_report_period_${p.code}")
                    )
                }
            }
        }

        if (summary.periodBreakdown.isNotEmpty()) {
            item {
                Text(
                    text = if (isBn) "${reportPeriod.label(true)} পারফরম্যান্স ও আয়" else "${reportPeriod.label(false)} Breakdown",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(summary.periodBreakdown, key = { "owner_rep_${it.periodKey}" }) { row ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(row.periodLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Imp: ${row.impressions} • Complete: ${row.completedViews} • Skips: ${row.skips}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "৳${"%.2f".format(row.revenueBdt)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TuboxEmerald
                        )
                    }
                }
            }
        }

        if (summary.packageBreakdown.isNotEmpty()) {
            item {
                Text(
                    text = if (isBn) "প্যাকেজভিত্তিক আয়" else "Revenue by Package",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(summary.packageBreakdown, key = { "pkg_rev_${it.packageId}" }) { row ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${row.packageName} (${row.campaignsCount} ads)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text("৳${"%.2f".format(row.revenueBdt)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = TuboxEmerald)
                    }
                }
            }
        }

        if (summary.advertiserBreakdown.isNotEmpty()) {
            item {
                Text(
                    text = if (isBn) "বিজ্ঞাপনদাতা ভিত্তিক তালিকা" else "Per-Advertiser Breakdown",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            items(summary.advertiserBreakdown, key = { "adv_rev_${it.userId}" }) { row ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.advertiserName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text("${row.campaignsCount} campaigns • ${row.impressionsServed} impressions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("৳${"%.2f".format(row.totalSpendBdt)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = TuboxEmerald)
                    }
                }
            }
        }
    }
}
