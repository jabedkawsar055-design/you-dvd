package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.activity.*
import com.example.localization.OwnerActivityStrings
import com.example.model.AppLanguage
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

@Composable
fun OwnerAccountChannelDeviceActivityScreen(
    vm: TuboxViewModel,
    language: AppLanguage,
    onOpenSettingsSection: () -> Unit = {}
) {
    val state by vm.ownerActivityDashboardState.collectAsStateWithLifecycle()
    val strings = remember(language) { OwnerActivityStrings.forLanguage(language) }

    var activeDest by remember { mutableStateOf(ActivitySubDestination.DASHBOARD) }
    var accountNewOnly by remember { mutableStateOf(false) }
    var accountActiveOnly by remember { mutableStateOf(false) }
    var channelFilterMode by remember { mutableStateOf("ALL") }
    var channelInitialSearch by remember { mutableStateOf("") }
    var devicesActiveOnly by remember { mutableStateOf(false) }

    var inspectedAccount by remember { mutableStateOf<AccountActivityRow?>(null) }
    var inspectedChannel by remember { mutableStateOf<ChannelActivityRow?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OwnerNavyBg)
            .testTag("owner_activity_root")
    ) {
        // Internal Activity Center Top Navigation Strip
        ActivitySectionNavStrip(
            activeDest = activeDest,
            strings = strings,
            onSelectDest = { dest ->
                accountNewOnly = false
                accountActiveOnly = false
                channelFilterMode = "ALL"
                devicesActiveOnly = false
                activeDest = dest
            },
            onOpenSettings = onOpenSettingsSection
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeDest) {
                ActivitySubDestination.DASHBOARD -> ActivityDashboardMainContent(
                    vm = vm,
                    state = state,
                    strings = strings,
                    onOpenTotalAccounts = {
                        accountNewOnly = false
                        accountActiveOnly = false
                        activeDest = ActivitySubDestination.ACCOUNTS_LIST
                    },
                    onOpenActiveAccounts = {
                        accountNewOnly = false
                        accountActiveOnly = true
                        activeDest = ActivitySubDestination.ACCOUNTS_LIST
                    },
                    onOpenNewRegistrations = {
                        accountNewOnly = true
                        accountActiveOnly = false
                        activeDest = ActivitySubDestination.NEW_REGISTRATIONS
                    },
                    onOpenTotalChannels = {
                        channelFilterMode = "ALL"
                        channelInitialSearch = ""
                        activeDest = ActivitySubDestination.CHANNELS_LIST
                    },
                    onOpenVerifiedChannels = {
                        channelFilterMode = "VERIFIED"
                        channelInitialSearch = ""
                        activeDest = ActivitySubDestination.CHANNELS_LIST
                    },
                    onOpenPeriodChannels = {
                        channelFilterMode = "PERIOD"
                        channelInitialSearch = ""
                        activeDest = ActivitySubDestination.CHANNELS_LIST
                    },
                    onOpenActiveDevices = {
                        devicesActiveOnly = true
                        activeDest = ActivitySubDestination.DEVICES_LIST
                    },
                    onOpenAllDevices = {
                        devicesActiveOnly = false
                        activeDest = ActivitySubDestination.DEVICES_LIST
                    },
                    onOpenSearch = { q ->
                        channelFilterMode = "ALL"
                        channelInitialSearch = q
                        activeDest = ActivitySubDestination.SEARCH
                    },
                    onOpenHistory = { activeDest = ActivitySubDestination.ACTIVITY_HISTORY },
                    onOpenSavedRecords = { activeDest = ActivitySubDestination.SAVED_RECORDS },
                    onOpenReports = { activeDest = ActivitySubDestination.REPORTS },
                    onInspectChannel = { ch -> inspectedChannel = ch }
                )

                ActivitySubDestination.ACCOUNTS_LIST -> AccountsListSubScreen(
                    state = state,
                    strings = strings,
                    onlyNewInPeriod = false,
                    onlyActiveDefault = accountActiveOnly,
                    onBack = { activeDest = ActivitySubDestination.DASHBOARD },
                    onSelectAccount = { acc -> inspectedAccount = acc }
                )

                ActivitySubDestination.NEW_REGISTRATIONS -> AccountsListSubScreen(
                    state = state,
                    strings = strings,
                    onlyNewInPeriod = true,
                    onlyActiveDefault = false,
                    onBack = { activeDest = ActivitySubDestination.DASHBOARD },
                    onSelectAccount = { acc -> inspectedAccount = acc }
                )

                ActivitySubDestination.CHANNELS_LIST,
                ActivitySubDestination.SEARCH -> ChannelsListAndSearchSubScreen(
                    state = state,
                    strings = strings,
                    initialFilter = channelFilterMode,
                    initialQuery = channelInitialSearch,
                    onBack = { activeDest = ActivitySubDestination.DASHBOARD },
                    onInspectChannel = { ch -> inspectedChannel = ch }
                )

                ActivitySubDestination.DEVICES_LIST -> DevicesManagementSubScreen(
                    vm = vm,
                    state = state,
                    strings = strings,
                    onlyActiveDefault = devicesActiveOnly,
                    onBack = { activeDest = ActivitySubDestination.DASHBOARD }
                )

                ActivitySubDestination.SAVED_RECORDS -> SavedImmutableRecordsSubScreen(
                    state = state,
                    strings = strings,
                    onBack = { activeDest = ActivitySubDestination.DASHBOARD }
                )

                ActivitySubDestination.ACTIVITY_HISTORY -> ActivityHistorySubScreen(
                    state = state,
                    strings = strings,
                    onBack = { activeDest = ActivitySubDestination.DASHBOARD }
                )

                ActivitySubDestination.REPORTS -> ReportsAndArchiveSubScreen(
                    vm = vm,
                    state = state,
                    strings = strings,
                    onBack = { activeDest = ActivitySubDestination.DASHBOARD }
                )
            }
        }
    }

    inspectedAccount?.let { acc ->
        AccountFullDetailsDialog(
            account = acc,
            strings = strings,
            onDismiss = { inspectedAccount = null }
        )
    }
    inspectedChannel?.let { ch ->
        ChannelFullDetailsDialog(
            channel = ch,
            strings = strings,
            onDismiss = { inspectedChannel = null }
        )
    }
}

@Composable
private fun ActivitySectionNavStrip(
    activeDest: ActivitySubDestination,
    strings: OwnerActivityStrings,
    onSelectDest: (ActivitySubDestination) -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(color = OwnerNavyTopBar, border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.5f))) {
        LazyRow(
            modifier = Modifier.testTag("activity_nav_strip"),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val navItems = listOf(
                Triple(ActivitySubDestination.DASHBOARD, strings.navDashboard, Icons.Filled.Home),
                Triple(ActivitySubDestination.ACCOUNTS_LIST, strings.navAccountList, Icons.Filled.Person),
                Triple(ActivitySubDestination.CHANNELS_LIST, strings.navChannelList, Icons.Filled.Tv),
                Triple(ActivitySubDestination.DEVICES_LIST, strings.navDeviceList, Icons.Filled.PhoneAndroid),
                Triple(ActivitySubDestination.SEARCH, strings.navSearch, Icons.Filled.Search),
                Triple(ActivitySubDestination.ACTIVITY_HISTORY, strings.navActivityHistory, Icons.Filled.BarChart),
                Triple(ActivitySubDestination.REPORTS, strings.navReportDownload, Icons.Filled.Description),
                Triple(ActivitySubDestination.SAVED_RECORDS, strings.navSavedRecords, Icons.Filled.VerifiedUser)
            )
            items(navItems) { (dest, label, icon) ->
                val isSelected = activeDest == dest ||
                    (dest == ActivitySubDestination.ACCOUNTS_LIST && activeDest == ActivitySubDestination.NEW_REGISTRATIONS)
                Surface(
                    color = if (isSelected) OwnerBlueNeon else OwnerNavyCard,
                    border = BorderStroke(1.dp, if (isSelected) OwnerCyanNeon else OwnerBorderBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clickable { onSelectDest(dest) }
                        .testTag("activity_nav_${dest.name.lowercase(Locale.US)}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(15.dp))
                        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            item {
                Surface(
                    color = OwnerNavyCard,
                    border = BorderStroke(1.dp, OwnerBorderBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable(onClick = onOpenSettings)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = strings.navSettings, tint = OwnerTextMuted, modifier = Modifier.size(15.dp))
                        Text(strings.navSettings, color = OwnerTextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityDashboardMainContent(
    vm: TuboxViewModel,
    state: OwnerActivityDashboardState,
    strings: OwnerActivityStrings,
    onOpenTotalAccounts: () -> Unit,
    onOpenActiveAccounts: () -> Unit,
    onOpenNewRegistrations: () -> Unit,
    onOpenTotalChannels: () -> Unit,
    onOpenVerifiedChannels: () -> Unit,
    onOpenPeriodChannels: () -> Unit,
    onOpenActiveDevices: () -> Unit,
    onOpenAllDevices: () -> Unit,
    onOpenSearch: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSavedRecords: () -> Unit,
    onOpenReports: () -> Unit,
    onInspectChannel: (ChannelActivityRow) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var currentPage by remember { mutableIntStateOf(1) }

    val tableChannels = remember(state.channelsInPeriod, state.channels, searchQuery) {
        val source = if (state.channelsInPeriod.isNotEmpty() || searchQuery.isNotBlank()) {
            if (searchQuery.isNotBlank()) state.channels else state.channelsInPeriod
        } else {
            state.channels
        }
        OwnerActivityEngine.filterChannels(source, searchQuery, null, state.generatedAtMs)
    }
    val pageSize = 5
    val totalPages = maxOf(1, ceil(tableChannels.size / pageSize.toDouble()).toInt())
    val safePage = currentPage.coerceIn(1, totalPages)
    val pageRows = remember(tableChannels, safePage) {
        val from = (safePage - 1) * pageSize
        tableChannels.drop(from).take(pageSize)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 820.dp
        val isMedium = maxWidth >= 540.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("activity_dashboard_scroll"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Cosmic Hero Banner matching mockup
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, OwnerCyanNeon.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF0E1B42), Color(0xFF1A1B52), Color(0xFF0E2954))
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(color = OwnerCyanNeon.copy(alpha = 0.16f), shape = CircleShape) {
                            Icon(Icons.Filled.Settings, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.padding(10.dp).size(26.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.sectionTitle,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2
                            )
                            Text(
                                text = strings.subtitleTagline,
                                color = Color(0xFFFFD54F),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(color = OwnerGreenActive, shape = RoundedCornerShape(50)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text(strings.activeBadge, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2. Five Interactive KPI Gradient Boxes
            item {
                val kpiList = listOf(
                    KpiCardSpec(
                        tag = "kpi_total_accounts",
                        count = state.totalAccounts,
                        label = strings.totalAccounts,
                        icon = Icons.Filled.Groups,
                        brush = Brush.linearGradient(listOf(Color(0xFF0099FF), Color(0xFF1D4ED8))),
                        onClick = onOpenTotalAccounts
                    ),
                    KpiCardSpec(
                        tag = "kpi_active_accounts",
                        count = state.activeAccounts,
                        label = strings.activeAccounts,
                        icon = Icons.Filled.HowToReg,
                        brush = Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF047857))),
                        onClick = onOpenActiveAccounts
                    ),
                    KpiCardSpec(
                        tag = "kpi_total_channels",
                        count = state.totalChannels,
                        label = strings.totalChannels,
                        icon = Icons.Filled.LiveTv,
                        brush = Brush.linearGradient(listOf(Color(0xFFA855F7), Color(0xFF6D28D9))),
                        onClick = onOpenTotalChannels
                    ),
                    KpiCardSpec(
                        tag = "kpi_verified_channels",
                        count = state.verifiedChannels,
                        label = strings.verifiedChannels,
                        icon = Icons.Filled.VerifiedUser,
                        brush = Brush.linearGradient(listOf(Color(0xFF22C55E), Color(0xFF059669))),
                        onClick = onOpenVerifiedChannels
                    ),
                    KpiCardSpec(
                        tag = "kpi_active_devices",
                        count = state.activeDevices,
                        label = strings.activeDevices,
                        icon = Icons.Filled.Smartphone,
                        brush = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFD97706))),
                        onClick = onOpenActiveDevices
                    )
                )
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        kpiList.forEach { item ->
                            KpiGradientBox(spec = item, modifier = Modifier.weight(1f))
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        kpiList.chunked(if (isMedium) 3 else 2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { item ->
                                    KpiGradientBox(spec = item, modifier = Modifier.weight(1f))
                                }
                                if (row.size < (if (isMedium) 3 else 2)) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // 3. Time-Range Filter Pill Strip + Crisp White Metric Summary Box
            item {
                Surface(
                    color = Color(0xFF0D1B45),
                    border = BorderStroke(1.dp, OwnerBorderBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(ActivityTimeRange.entries) { range ->
                            val selected = state.selectedRange == range
                            Surface(
                                color = if (selected) OwnerBlueNeon else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                border = if (selected) BorderStroke(1.dp, OwnerCyanNeon) else null,
                                modifier = Modifier
                                    .clickable {
                                        currentPage = 1
                                        vm.setActivityRange(range)
                                    }
                                    .testTag("time_filter_${range.code.lowercase(Locale.US)}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.CalendarToday, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text(strings.rangeLabel(range), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                val pm = state.periodMetrics
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OwnerCyanNeon.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            PeriodSummaryCell(
                                icon = Icons.Filled.PersonAdd,
                                iconTint = Color(0xFF2563EB),
                                label = strings.newRegistrations,
                                valueText = "${pm.newRegistrations} ${strings.personsUnit}",
                                tag = "period_new_registrations_btn",
                                onClick = onOpenNewRegistrations,
                                modifier = Modifier.weight(1f)
                            )
                            PeriodSummaryCell(
                                icon = Icons.Filled.SmartDisplay,
                                iconTint = Color(0xFFDC2626),
                                label = strings.newChannels,
                                valueText = "${pm.newChannels} ${strings.itemsUnit}",
                                tag = "period_new_channels_btn",
                                onClick = onOpenPeriodChannels,
                                modifier = Modifier.weight(1f)
                            )
                            PeriodSummaryCell(
                                icon = Icons.Filled.CheckCircle,
                                iconTint = Color(0xFF16A34A),
                                label = strings.verifiedInPeriod,
                                valueText = "${pm.verifiedChannelsInPeriod} ${strings.itemsUnit}",
                                tag = "period_verified_channels_btn",
                                onClick = onOpenVerifiedChannels,
                                modifier = Modifier.weight(1f)
                            )
                            PeriodSummaryCell(
                                icon = Icons.Filled.Visibility,
                                iconTint = Color(0xFF7C3AED),
                                label = strings.totalSignIns,
                                valueText = "${pm.totalSignIns} ${strings.timesUnit}",
                                tag = "period_total_signins_btn",
                                onClick = onOpenHistory,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = Color(0xFFE2E8F0))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${strings.mobileRegistrations}: ${pm.mobileRegistrations}", color = Color(0xFF334155), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text("${strings.googleRegistrations}: ${pm.googleRegistrations}", color = Color(0xFF334155), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text("${strings.activeAccountsInPeriod}: ${pm.activeAccountsInPeriod}", color = Color(0xFF334155), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text("${strings.activeDevicesInPeriod}: ${pm.activeDevicesInPeriod}", color = Color(0xFF334155), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // 4. Search Bar + View Details Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp)
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = Color(0xFF2563EB))
                            TextField(
                                value = searchQuery,
                                onValueChange = {
                                    searchQuery = it
                                    currentPage = 1
                                },
                                placeholder = { Text(strings.searchPlaceholder, fontSize = 12.sp, color = Color(0xFF64748B), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedTextColor = Color(0xFF0F172A),
                                    unfocusedTextColor = Color(0xFF0F172A),
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                modifier = Modifier.weight(1f).testTag("dashboard_channel_search_input")
                            )
                            Button(
                                onClick = { onOpenSearch(searchQuery) },
                                colors = ButtonDefaults.buttonColors(containerColor = OwnerBlueNeon),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.padding(4.dp).testTag("dashboard_search_submit_btn")
                            ) {
                                Text(strings.searchAction, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { onOpenSearch(searchQuery) },
                        border = BorderStroke(1.dp, OwnerCyanNeon.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFEFF6FF)),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(strings.viewFullDetailsBtn, color = Color(0xFF1E3A8A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 5. Recent Channels Table with Pagination & Eye Details Action
            item {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OwnerPurpleNeon.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().testTag("recent_channels_table_card")
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.horizontalGradient(listOf(Color(0xFF4C1D95), Color(0xFF2563EB))))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Tv, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text(
                                    "${strings.recentChannelsTitle} (${strings.rangeLabel(state.selectedRange)})",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Surface(color = Color.White.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                                Text(
                                    "${strings.totalLabel}: ${tableChannels.size} ${strings.itemsUnit}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Table content horizontally scrollable for phone compatibility
                        Column(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                            Row(
                                modifier = Modifier
                                    .background(Color(0xFFF1F5F9))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TableHeaderText(strings.colIndex, 34.dp)
                                TableHeaderText(strings.colChannelName, 140.dp)
                                TableHeaderText(strings.colChannelId, 110.dp)
                                TableHeaderText(strings.colOwnerName, 120.dp)
                                TableHeaderText(strings.colCountryAddress, 130.dp)
                                TableHeaderText(strings.colCreatedDate, 120.dp)
                                TableHeaderText(strings.colVerification, 80.dp)
                                TableHeaderText(strings.colAction, 64.dp)
                            }
                            HorizontalDivider(color = Color(0xFFE2E8F0))

                            if (pageRows.isEmpty()) {
                                Text(
                                    strings.noResultsFound,
                                    color = Color(0xFF64748B),
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(16.dp)
                                )
                            } else {
                                pageRows.forEachIndexed { idx, row ->
                                    val rowNumber = (safePage - 1) * pageSize + idx + 1
                                    Row(
                                        modifier = Modifier
                                            .clickable { onInspectChannel(row) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TableCellText("$rowNumber", 34.dp, Color(0xFF475569))
                                        TableCellText(row.channelName, 140.dp, Color(0xFF0F172A), bold = true)
                                        TableCellText(row.channelId, 110.dp, Color(0xFF1D4ED8))
                                        TableCellText(row.ownerName.ifBlank { strings.notProvidedText }, 120.dp, Color(0xFF1E293B))
                                        TableCellText(
                                            row.fullAddress.ifBlank { row.country.ifBlank { strings.notProvidedText } },
                                            130.dp,
                                            Color(0xFF475569)
                                        )
                                        TableCellText(formatActivityTimestamp(row.createdAtMs), 120.dp, Color(0xFF475569))
                                        Box(modifier = Modifier.width(80.dp)) {
                                            Text(
                                                text = if (row.isVerified) "✓ ${strings.yesLabel}" else "✕ ${strings.noLabel}",
                                                color = if (row.isVerified) Color(0xFF15803D) else Color(0xFFDC2626),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Box(modifier = Modifier.width(64.dp), contentAlignment = Alignment.Center) {
                                            Surface(
                                                color = Color(0xFF2563EB),
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clickable { onInspectChannel(row) }
                                                    .testTag("table_view_channel_${row.channelId}")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.Filled.Visibility, contentDescription = strings.viewDetailsAction, tint = Color.White, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                    HorizontalDivider(color = Color(0xFFF1F5F9))
                                }
                            }
                        }

                        // Pagination Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PaginationTextBtn(strings.pageFirst, enabled = safePage > 1) { currentPage = 1 }
                            PaginationTextBtn(strings.pagePrevious, enabled = safePage > 1) { currentPage = (safePage - 1).coerceAtLeast(1) }
                            (1..minOf(totalPages, 5)).forEach { page ->
                                Surface(
                                    color = if (page == safePage) Color(0xFF2563EB) else Color(0xFFF1F5F9),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .padding(horizontal = 2.dp)
                                        .clickable { currentPage = page }
                                ) {
                                    Text(
                                        "$page",
                                        color = if (page == safePage) Color.White else Color(0xFF334155),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            PaginationTextBtn(strings.pageNext, enabled = safePage < totalPages) { currentPage = (safePage + 1).coerceAtMost(totalPages) }
                            PaginationTextBtn(strings.pageLast, enabled = safePage < totalPages) { currentPage = totalPages }
                        }
                    }
                }
            }

            // 6. Bottom 3 Panels (Devices List / Quick Actions / Core Records Saved)
            item {
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        DevicesPreviewPanel(state, strings, onOpenAllDevices, Modifier.weight(1f))
                        QuickActionsPanel(strings, onOpenTotalAccounts, onOpenTotalChannels, { onOpenSearch("") }, onOpenReports, Modifier.weight(1f))
                        CoreSavedRecordsPanel(strings, onOpenSavedRecords, Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DevicesPreviewPanel(state, strings, onOpenAllDevices, Modifier.fillMaxWidth())
                        QuickActionsPanel(strings, onOpenTotalAccounts, onOpenTotalChannels, { onOpenSearch("") }, onOpenReports, Modifier.fillMaxWidth())
                        CoreSavedRecordsPanel(strings, onOpenSavedRecords, Modifier.fillMaxWidth())
                    }
                }
            }

            // 7. Cosmic Footer Strip
            item {
                val nowStr = remember(state.generatedAtMs) {
                    SimpleDateFormat("dd-MM-yyyy | hh:mm a", Locale.US).format(Date(state.generatedAtMs))
                }
                Surface(
                    color = OwnerNavyCard,
                    border = BorderStroke(1.dp, OwnerBorderBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Public, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(16.dp))
                        Text(strings.footerLeftTagline, color = OwnerTextPrimary, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(nowStr, color = OwnerTextMuted, fontSize = 10.sp)
                        Surface(color = OwnerPurpleNeon, shape = RoundedCornerShape(50)) {
                            Text(strings.footerRightBadge, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

private data class KpiCardSpec(
    val tag: String,
    val count: Int,
    val label: String,
    val icon: ImageVector,
    val brush: Brush,
    val onClick: () -> Unit
)

@Composable
private fun KpiGradientBox(spec: KpiCardSpec, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
        modifier = modifier
            .clickable(onClick = spec.onClick)
            .testTag(spec.tag)
    ) {
        Column(
            modifier = Modifier
                .background(spec.brush)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(spec.icon, contentDescription = spec.label, tint = Color.White, modifier = Modifier.size(22.dp))
            Text("${spec.count}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(spec.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun PeriodSummaryCell(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    valueText: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(6.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(22.dp))
        Text(label, color = Color(0xFF334155), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(valueText, color = Color(0xFF0F172A), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun TableHeaderText(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        color = Color(0xFF1E293B),
        fontSize = 11.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.width(width).padding(end = 6.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun TableCellText(text: String, width: androidx.compose.ui.unit.Dp, color: Color, bold: Boolean = false) {
    Text(
        text = text,
        color = color,
        fontSize = 11.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier.width(width).padding(end = 6.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun PaginationTextBtn(label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
        modifier = Modifier.defaultMinSize(minHeight = 32.dp)
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DevicesPreviewPanel(
    state: OwnerActivityDashboardState,
    strings: OwnerActivityStrings,
    onSeeAllDevices: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, Color(0xFF10B981)),
        modifier = modifier
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xFF059669), Color(0xFF10B981))))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(strings.deviceListTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val previewList = state.deviceSessions.take(2)
                if (previewList.isEmpty()) {
                    Text(strings.noResultsFound, color = Color(0xFF64748B), fontSize = 11.sp)
                } else {
                    previewList.forEach { d ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.Devices, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(d.deviceModel.ifBlank { strings.deviceTypeName(d.deviceType) }, color = Color(0xFF0F172A), fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                Text("${d.osVersion} • ${d.userName}", color = Color(0xFF475569), fontSize = 10.sp, maxLines = 1)
                            }
                            Surface(color = if (d.isSessionActive) Color(0xFF16A34A) else Color(0xFFDC2626), shape = RoundedCornerShape(50)) {
                                Text(
                                    if (d.isSessionActive) strings.deviceOnLabel else strings.deviceOffLabel,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
                Button(
                    onClick = onSeeAllDevices,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                    modifier = Modifier.fillMaxWidth().testTag("see_all_devices_btn")
                ) {
                    Text(strings.seeAllDevicesBtn, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun QuickActionsPanel(
    strings: OwnerActivityStrings,
    onViewAccounts: () -> Unit,
    onViewChannels: () -> Unit,
    onSearch: () -> Unit,
    onDownloadReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
        modifier = modifier
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xFFD97706), Color(0xFFF59E0B))))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.FlashOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(strings.quickActionsTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickActionTile(strings.viewTotalAccountsBtn, Icons.Filled.Groups, Color(0xFF2563EB), onViewAccounts, "quick_accounts_btn", Modifier.weight(1f))
                    QuickActionTile(strings.viewTotalChannelsBtn, Icons.Filled.Tv, Color(0xFF7C3AED), onViewChannels, "quick_channels_btn", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    QuickActionTile(strings.searchBtn, Icons.Filled.Search, Color(0xFF16A34A), onSearch, "quick_search_btn", Modifier.weight(1f))
                    QuickActionTile(strings.downloadReportBtn, Icons.Filled.Download, Color(0xFFEA580C), onDownloadReport, "quick_report_btn", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = tint.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
            Text(label, color = Color(0xFF0F172A), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CoreSavedRecordsPanel(
    strings: OwnerActivityStrings,
    onOpenSavedRecords: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFFECFDF5),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, Color(0xFF06B6D4)),
        modifier = modifier
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xFF0891B2), Color(0xFF06B6D4))))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(strings.coreRecordsTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(
                    strings.regInfoSavedItem,
                    strings.channelInfoSavedItem,
                    strings.deviceLogSavedItem,
                    strings.historySavedItem,
                    strings.readyForVerificationItem
                ).forEach { line ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(15.dp))
                        Text(line, color = Color(0xFF064E3B), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onOpenSavedRecords,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0891B2)),
                    modifier = Modifier.fillMaxWidth().testTag("open_saved_records_btn")
                ) {
                    Text(strings.openSavedRecordsBtn, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
