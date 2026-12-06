package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.activity.*
import com.example.data.local.ImmutableAccountChannelBaselineEntity
import com.example.data.local.OwnerActivityEventEntity
import com.example.data.local.RecordChangeHistoryEntity
import com.example.data.local.SavedActivityReportEntity
import com.example.localization.OwnerActivityStrings
import com.example.model.ChannelVerificationStatus
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatActivityTimestamp(ms: Long): String {
    if (ms <= 0L) return "—"
    return SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US).format(Date(ms))
}

@Composable
internal fun ActivitySubScreenHeader(
    title: String,
    subtitle: String,
    backLabel: String,
    onBack: () -> Unit
) {
    Surface(
        color = OwnerNavyCard,
        border = BorderStroke(1.dp, OwnerBorderBlue),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                border = BorderStroke(1.dp, OwnerCyanNeon.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.defaultMinSize(minHeight = 42.dp).testTag("activity_subscreen_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backLabel, tint = OwnerCyanNeon, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(backLabel, color = OwnerCyanNeon, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = OwnerTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, color = OwnerTextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                }
            }
        }
    }
}

@Composable
internal fun AccountsListSubScreen(
    state: OwnerActivityDashboardState,
    strings: OwnerActivityStrings,
    onlyNewInPeriod: Boolean,
    onlyActiveDefault: Boolean,
    onBack: () -> Unit,
    onSelectAccount: (AccountActivityRow) -> Unit
) {
    BackHandler(onBack = onBack)
    var filterMode by remember(onlyNewInPeriod, onlyActiveDefault) {
        mutableStateOf(
            when {
                onlyNewInPeriod -> "NEW"
                onlyActiveDefault -> "ACTIVE"
                else -> "ALL"
            }
        )
    }
    var search by remember { mutableStateOf("") }

    val list = remember(state, filterMode, search) {
        val base = when (filterMode) {
            "NEW" -> state.newRegistrationsInPeriod
            "ACTIVE" -> state.accounts.filter { it.isActiveAccount }
            else -> state.accounts
        }
        val q = search.trim().lowercase(Locale.US)
        if (q.isBlank()) base else base.filter { acc ->
            acc.fullName.lowercase(Locale.US).contains(q) ||
                acc.userId.lowercase(Locale.US).contains(q) ||
                acc.registeredMobile.lowercase(Locale.US).contains(q) ||
                acc.email.lowercase(Locale.US).contains(q) ||
                acc.channelName.lowercase(Locale.US).contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("activity_accounts_subscreen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ActivitySubScreenHeader(
                title = if (filterMode == "NEW") strings.newRegistrationsTitle else strings.navAccountList,
                subtitle = "${strings.totalLabel}: ${list.size} ${strings.personsUnit} • ${strings.securityMaskedNote}",
                backLabel = strings.backLabel,
                onBack = onBack
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = { Text("${strings.totalAccounts} (${state.totalAccounts})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == "ACTIVE",
                        onClick = { filterMode = "ACTIVE" },
                        label = { Text("${strings.activeAccounts} (${state.activeAccounts})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == "NEW",
                        onClick = { filterMode = "NEW" },
                        label = { Text("${strings.newRegistrations} (${state.periodMetrics.newRegistrations})") }
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(strings.filterByIdPlaceholder, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = OwnerCyanNeon) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("activity_accounts_search_input")
            )
        }
        if (list.isEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(strings.noResultsFound, color = OwnerTextMuted)
                }
            }
        } else {
            items(list, key = { it.userId }) { acc ->
                val methodLabel = when (acc.registrationMethod) {
                    RegistrationMethodKind.MOBILE -> strings.methodMobile
                    RegistrationMethodKind.GOOGLE -> strings.methodGoogle
                    RegistrationMethodKind.SYSTEM -> strings.methodSystem
                }
                OwnerGlowCard(
                    modifier = Modifier.fillMaxWidth().testTag("account_row_${acc.userId}"),
                    onClick = { onSelectAccount(acc) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            color = if (acc.registrationMethod == RegistrationMethodKind.GOOGLE) OwnerPurpleNeon.copy(alpha = 0.25f) else OwnerBlueNeon.copy(alpha = 0.25f),
                            shape = CircleShape
                        ) {
                            Icon(
                                imageVector = if (acc.registrationMethod == RegistrationMethodKind.GOOGLE) Icons.Filled.Email else Icons.Filled.PhoneAndroid,
                                contentDescription = methodLabel,
                                tint = OwnerCyanNeon,
                                modifier = Modifier.padding(8.dp).size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(acc.fullName.ifBlank { strings.notProvidedText }, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${strings.accountIdLabel}: ${acc.userId}", color = OwnerCyanNeon, fontSize = 11.sp)
                            Text("$methodLabel • ${acc.registeredMobile.ifBlank { acc.email.ifBlank { strings.notProvidedText } }}", color = OwnerTextMuted, fontSize = 11.sp)
                            Text("${strings.createdDateLabel}: ${formatActivityTimestamp(acc.createdAtMs)}", color = OwnerTextMuted, fontSize = 10.sp)
                        }
                        Surface(
                            color = if (acc.isBlocked) OwnerRedOff else OwnerGreenActive,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (acc.isBlocked) strings.statusSuspended else strings.statusActive,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChannelsListAndSearchSubScreen(
    state: OwnerActivityDashboardState,
    strings: OwnerActivityStrings,
    initialFilter: String,
    initialQuery: String,
    onBack: () -> Unit,
    onInspectChannel: (ChannelActivityRow) -> Unit
) {
    BackHandler(onBack = onBack)
    var filterMode by remember(initialFilter) { mutableStateOf(initialFilter) } // ALL, VERIFIED, PERIOD
    var search by remember(initialQuery) { mutableStateOf(initialQuery) }
    var searchRange by remember { mutableStateOf<ActivityTimeRange?>(null) }

    val list = remember(state, filterMode, search, searchRange) {
        val base = when (filterMode) {
            "VERIFIED" -> state.channels.filter { it.isVerified }
            "PERIOD" -> state.channelsInPeriod
            else -> state.channels
        }
        OwnerActivityEngine.filterChannels(
            channels = base,
            query = search,
            rangeFilter = searchRange,
            nowMs = state.generatedAtMs
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("activity_channels_subscreen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ActivitySubScreenHeader(
                title = strings.navChannelList,
                subtitle = "${strings.totalLabel}: ${list.size} ${strings.itemsUnit}",
                backLabel = strings.backLabel,
                onBack = onBack
            )
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(strings.searchPlaceholder, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = OwnerCyanNeon) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("activity_channels_search_input")
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = { Text("${strings.totalChannels} (${state.totalChannels})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == "VERIFIED",
                        onClick = { filterMode = "VERIFIED" },
                        label = { Text("${strings.verifiedChannels} (${state.verifiedChannels})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == "PERIOD",
                        onClick = { filterMode = "PERIOD" },
                        label = { Text("${strings.newChannels} (${state.periodMetrics.newChannels})") }
                    )
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                item {
                    Text("${strings.filterByTimeLabel}:", color = OwnerTextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                item {
                    FilterChip(
                        selected = searchRange == null,
                        onClick = { searchRange = null },
                        label = { Text(strings.allTimeLabel, fontSize = 11.sp) }
                    )
                }
                items(ActivityTimeRange.entries) { range ->
                    FilterChip(
                        selected = searchRange == range,
                        onClick = { searchRange = range },
                        label = { Text(strings.rangeLabel(range), fontSize = 11.sp) }
                    )
                }
            }
        }
        if (list.isEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(strings.noResultsFound, color = OwnerTextMuted)
                }
            }
        } else {
            items(list, key = { it.channelId }) { ch ->
                OwnerGlowCard(
                    modifier = Modifier.fillMaxWidth().testTag("channel_detail_card_${ch.channelId}"),
                    onClick = { onInspectChannel(ch) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Tv, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.channelName, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${strings.channelIdLabel}: ${ch.channelId} • ${strings.ownerNameLabel}: ${ch.ownerName.ifBlank { strings.notProvidedText }}", color = OwnerCyanNeon, fontSize = 11.sp)
                            Text("${strings.countryLabel}: ${ch.country.ifBlank { strings.notProvidedText }} • ${strings.mobileNumberLabel}: ${ch.registeredMobile.ifBlank { strings.notProvidedText }}", color = OwnerTextMuted, fontSize = 11.sp)
                            Text("${strings.createdDateLabel}: ${formatActivityTimestamp(ch.createdAtMs)}", color = OwnerTextMuted, fontSize = 10.sp)
                        }
                        IconButton(onClick = { onInspectChannel(ch) }, modifier = Modifier.testTag("inspect_channel_btn_${ch.channelId}")) {
                            Icon(Icons.Filled.Visibility, contentDescription = strings.viewDetailsAction, tint = OwnerCyanNeon)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DevicesManagementSubScreen(
    vm: TuboxViewModel,
    state: OwnerActivityDashboardState,
    strings: OwnerActivityStrings,
    onlyActiveDefault: Boolean,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var onlyActive by remember(onlyActiveDefault) { mutableStateOf(onlyActiveDefault) }
    var search by remember { mutableStateOf("") }

    val filtered = remember(state.deviceSessions, onlyActive, search) {
        val base = if (onlyActive) state.deviceSessions.filter { it.isSessionActive } else state.deviceSessions
        val q = search.trim().lowercase(Locale.US)
        if (q.isBlank()) base else base.filter { s ->
            s.deviceModel.lowercase(Locale.US).contains(q) ||
                s.osVersion.lowercase(Locale.US).contains(q) ||
                s.userName.lowercase(Locale.US).contains(q) ||
                s.userId.lowercase(Locale.US).contains(q) ||
                s.channelName.lowercase(Locale.US).contains(q) ||
                s.channelId.lowercase(Locale.US).contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("activity_devices_subscreen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ActivitySubScreenHeader(
                title = strings.deviceListTitle,
                subtitle = "${strings.multiAccountNote} • ${strings.activeDevices}: ${state.activeDevices}",
                backLabel = strings.backLabel,
                onBack = onBack
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = !onlyActive,
                        onClick = { onlyActive = false },
                        label = { Text("${strings.allDevicesLabel} (${state.deviceSessions.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = onlyActive,
                        onClick = { onlyActive = true },
                        label = { Text("${strings.activeDevicesLabel} (${state.deviceSessions.count { it.isSessionActive }})") }
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(strings.filterByIdPlaceholder, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = OwnerCyanNeon) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (filtered.isEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(strings.noResultsFound, color = OwnerTextMuted)
                }
            }
        } else {
            items(filtered, key = { it.sessionId }) { sess ->
                val icon = when (sess.deviceType) {
                    DevicePlatformType.ANDROID_PHONE -> Icons.Filled.PhoneAndroid
                    DevicePlatformType.IPHONE -> Icons.Filled.PhoneIphone
                    DevicePlatformType.WINDOWS_PC, DevicePlatformType.MAC -> Icons.Filled.Computer
                    DevicePlatformType.ANDROID_TV -> Icons.Filled.Tv
                    DevicePlatformType.OTHER -> Icons.Filled.DevicesOther
                }
                OwnerGlowCard(modifier = Modifier.fillMaxWidth().testTag("device_session_card_${sess.sessionId}")) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            color = (if (sess.isSessionActive) OwnerGreenActive else OwnerRedOff).copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = strings.deviceTypeName(sess.deviceType),
                                tint = if (sess.isSessionActive) OwnerGreenActive else OwnerRedOff,
                                modifier = Modifier.padding(10.dp).size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${sess.deviceModel.ifBlank { strings.deviceTypeName(sess.deviceType) }} (${strings.deviceTypeName(sess.deviceType)})",
                                color = OwnerTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text("${strings.osLabel}: ${sess.osVersion.ifBlank { strings.notProvidedText }}", color = OwnerCyanNeon, fontSize = 11.sp)
                            Text("${strings.fullNameLabel}: ${sess.userName.ifBlank { strings.notProvidedText }} (${sess.userId})", color = OwnerTextPrimary, fontSize = 11.sp)
                            Text(
                                "${strings.channelNameLabel}: ${sess.channelName.ifBlank { strings.notProvidedText }}${if (sess.channelId.isNotBlank()) " [${sess.channelId}]" else ""}",
                                color = OwnerTextMuted,
                                fontSize = 11.sp
                            )
                            Text("${strings.lastSignInLabel}: ${formatActivityTimestamp(sess.lastSignInAtMs)}", color = OwnerTextMuted, fontSize = 10.sp)
                            Text("${strings.lastActiveLabel}: ${formatActivityTimestamp(sess.lastActiveAtMs)}", color = OwnerTextMuted, fontSize = 10.sp)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = if (sess.isSessionActive) OwnerGreenActive else OwnerRedOff,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (sess.isSessionActive) strings.statusActive else strings.sessionEndedTag,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (sess.isSessionActive) {
                                Button(
                                    onClick = { vm.ownerEndDeviceSession(sess.sessionId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = OwnerRedOff),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 36.dp).testTag("end_session_btn_${sess.sessionId}")
                                ) {
                                    Text(strings.endSessionBtn, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { vm.ownerReactivateDeviceSession(sess.sessionId, sess.deviceId) },
                                    border = BorderStroke(1.dp, OwnerGreenActive),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 36.dp).testTag("reactivate_session_btn_${sess.sessionId}")
                                ) {
                                    Text(strings.reactivateDeviceBtn, color = OwnerGreenActive, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SavedImmutableRecordsSubScreen(
    state: OwnerActivityDashboardState,
    strings: OwnerActivityStrings,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var search by remember { mutableStateOf("") }
    val filteredBaselines = remember(state.baselines, search) {
        val q = search.trim().lowercase(Locale.US)
        if (q.isBlank()) state.baselines else state.baselines.filter { b ->
            b.userId.lowercase(Locale.US).contains(q) ||
                b.channelId.lowercase(Locale.US).contains(q) ||
                b.fullName.lowercase(Locale.US).contains(q) ||
                b.channelName.lowercase(Locale.US).contains(q) ||
                b.mobileNumber.lowercase(Locale.US).contains(q)
        }
    }
    val changesByTarget = remember(state.changeHistory) {
        state.changeHistory.groupBy { if (it.channelId.isNotBlank()) it.channelId else it.userId }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("activity_saved_records_subscreen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ActivitySubScreenHeader(
                title = strings.savedRecordsHeader,
                subtitle = strings.savedRecordsSubtitle,
                backLabel = strings.backLabel,
                onBack = onBack
            )
        }
        item {
            Surface(
                color = OwnerCyanNeon.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, OwnerCyanNeon.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = OwnerCyanNeon)
                    Text(strings.immutableNotice, color = OwnerTextPrimary, fontSize = 12.sp)
                }
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(strings.filterByIdPlaceholder, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = OwnerCyanNeon) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (filteredBaselines.isEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(strings.noResultsFound, color = OwnerTextMuted)
                }
            }
        } else {
            items(filteredBaselines, key = { it.baselineId }) { base ->
                val targetKey = if (base.recordType == "CHANNEL") base.channelId else base.userId
                val diffs = changesByTarget[targetKey].orEmpty()
                ImmutableBaselineCard(base = base, diffs = diffs, strings = strings)
            }
        }
    }
}

@Composable
private fun ImmutableBaselineCard(
    base: ImmutableAccountChannelBaselineEntity,
    diffs: List<RecordChangeHistoryEntity>,
    strings: OwnerActivityStrings
) {
    OwnerGlowCard(modifier = Modifier.fillMaxWidth().testTag("baseline_card_${base.baselineId}")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (base.recordType == "CHANNEL") "${strings.channelNameLabel}: ${base.channelName}" else "${strings.fullNameLabel}: ${base.fullName}",
                color = OwnerTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f)
            )
            Surface(color = OwnerGreenActive.copy(alpha = 0.22f), border = BorderStroke(1.dp, OwnerGreenActive), shape = RoundedCornerShape(50)) {
                Text(strings.originalBaselineBadge, color = OwnerGreenActive, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
            }
        }
        Text("${strings.accountIdLabel}: ${base.userId}${if (base.channelId.isNotBlank()) " • ${strings.channelIdLabel}: ${base.channelId}" else ""}", color = OwnerCyanNeon, fontSize = 11.sp)
        Text("${strings.mobileNumberLabel}: ${base.mobileNumber.ifBlank { strings.notProvidedText }} | ${strings.emailLabel}: ${base.email.ifBlank { strings.notProvidedText }}", color = OwnerTextMuted, fontSize = 11.sp)
        if (base.recordType == "CHANNEL") {
            Text("${strings.countryLabel}: ${base.countryName.ifBlank { strings.notProvidedText }}", color = OwnerTextMuted, fontSize = 11.sp)
            Text("${strings.addressLabel}: ${base.fullAddress.ifBlank { strings.notProvidedText }}", color = OwnerTextMuted, fontSize = 11.sp)
        }
        Text("${strings.createdDateLabel}: ${formatActivityTimestamp(base.capturedAtMs)}", color = OwnerTextMuted, fontSize = 10.sp)
        HorizontalDivider(color = OwnerBorderBlue.copy(alpha = 0.5f))
        Text(strings.changeHistoryTitle, color = OwnerCyanNeon, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        if (diffs.isEmpty()) {
            Text(strings.noChangesRecorded, color = OwnerTextMuted, fontSize = 11.sp)
        } else {
            diffs.take(8).forEach { d ->
                Surface(color = OwnerNavyCardInner, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("${d.fieldName} • ${formatActivityTimestamp(d.changedAtMs)}", color = OwnerTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("${strings.originalValueLabel}: ${d.oldValue.ifBlank { strings.notProvidedText }}", color = OwnerTextMuted, fontSize = 10.sp)
                        Text("${strings.updatedValueLabel}: ${d.newValue.ifBlank { strings.notProvidedText }}", color = OwnerCyanNeon, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ActivityHistorySubScreen(
    state: OwnerActivityDashboardState,
    strings: OwnerActivityStrings,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var idOrKeyword by remember { mutableStateOf("") }
    var dateQuery by remember { mutableStateOf("") }
    var selectedRange by remember { mutableStateOf<ActivityTimeRange?>(null) }

    val filtered = remember(state.activityEvents, idOrKeyword, dateQuery, selectedRange) {
        OwnerActivityEngine.filterActivityEvents(
            events = state.activityEvents,
            query = idOrKeyword,
            dateFilterYyyyMmDd = dateQuery,
            rangeFilter = selectedRange,
            nowMs = state.generatedAtMs
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("activity_history_subscreen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ActivitySubScreenHeader(
                title = strings.activityHistoryTitle,
                subtitle = "${strings.totalLabel}: ${filtered.size}",
                backLabel = strings.backLabel,
                onBack = onBack
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = idOrKeyword,
                    onValueChange = { idOrKeyword = it },
                    placeholder = { Text(strings.filterByIdPlaceholder, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f).testTag("history_id_search_input")
                )
                OutlinedTextField(
                    value = dateQuery,
                    onValueChange = { dateQuery = it },
                    placeholder = { Text(strings.filterByDatePlaceholder, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("history_date_search_input")
                )
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedRange == null,
                        onClick = { selectedRange = null },
                        label = { Text(strings.allTimeLabel, fontSize = 11.sp) }
                    )
                }
                items(ActivityTimeRange.entries) { r ->
                    FilterChip(
                        selected = selectedRange == r,
                        onClick = { selectedRange = r },
                        label = { Text(strings.rangeLabel(r), fontSize = 11.sp) }
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(strings.noResultsFound, color = OwnerTextMuted)
                }
            }
        } else {
            items(filtered, key = { it.eventId }) { evt ->
                ActivityEventRowCard(evt = evt, strings = strings)
            }
        }
    }
}

@Composable
private fun ActivityEventRowCard(
    evt: OwnerActivityEventEntity,
    strings: OwnerActivityStrings
) {
    val title = if (strings.isBengali) evt.titleBn else evt.titleEn
    val detail = if (strings.isBengali) evt.detailsBn else evt.detailsEn
    OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.History, contentDescription = null, tint = OwnerCyanNeon, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(detail, color = OwnerTextMuted, fontSize = 11.sp)
                Text(
                    buildString {
                        append(formatActivityTimestamp(evt.timestampMs))
                        if (evt.userId.isNotBlank()) append(" • ${strings.accountIdLabel}: ${evt.userId}")
                        if (evt.channelId.isNotBlank()) append(" • ${strings.channelIdLabel}: ${evt.channelId}")
                    },
                    color = OwnerCyanNeon,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
internal fun ReportsAndArchiveSubScreen(
    vm: TuboxViewModel,
    state: OwnerActivityDashboardState,
    strings: OwnerActivityStrings,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var reportRange by remember(state.selectedRange) { mutableStateOf(state.selectedRange) }
    var reportFormat by remember { mutableStateOf(ReportFormatOption.BOTH) }
    var previewReport by remember { mutableStateOf<SavedActivityReportEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("activity_reports_subscreen"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ActivitySubScreenHeader(
                title = strings.reportsScreenTitle,
                subtitle = "${strings.savedReportsListTitle}: ${state.savedReports.size}",
                backLabel = strings.backLabel,
                onBack = onBack
            )
        }
        item {
            OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                Text(strings.reportPeriodLabel, color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ActivityTimeRange.entries) { r ->
                        FilterChip(
                            selected = reportRange == r,
                            onClick = { reportRange = r },
                            label = { Text(strings.rangeLabel(r), fontSize = 11.sp) }
                        )
                    }
                }
                Text(strings.reportFormatLabel, color = OwnerCyanNeon, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportFormatOption.entries.forEach { fmt ->
                        FilterChip(
                            selected = reportFormat == fmt,
                            onClick = { reportFormat = fmt },
                            label = { Text(fmt.code, fontSize = 11.sp) }
                        )
                    }
                }
                Button(
                    onClick = {
                        vm.ownerGenerateActivityReport(context, reportRange, reportFormat) { saved ->
                            previewReport = saved
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OwnerBlueNeon),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("generate_activity_report_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.generateAndSaveBtn, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Text(strings.savedReportsListTitle, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        if (state.savedReports.isEmpty()) {
            item {
                OwnerGlowCard(modifier = Modifier.fillMaxWidth()) {
                    Text(strings.noResultsFound, color = OwnerTextMuted)
                }
            }
        } else {
            items(state.savedReports, key = { it.reportId }) { rep ->
                val range = ActivityTimeRange.fromCode(rep.rangeCode)
                OwnerGlowCard(modifier = Modifier.fillMaxWidth().testTag("saved_report_card_${rep.reportId}")) {
                    Text("${strings.rangeLabel(range)} • ${rep.formatCode}", color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(if (strings.isBengali) rep.summaryTextBn else rep.summaryTextEn, color = OwnerTextMuted, fontSize = 11.sp)
                    Text("${strings.generatedAtLabel}: ${formatActivityTimestamp(rep.createdAtMs)}", color = OwnerCyanNeon, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        OutlinedButton(onClick = { previewReport = rep }) {
                            Text(strings.previewReportBtn, fontSize = 11.sp)
                        }
                        if (rep.pdfFilePath.isNotBlank()) {
                            Button(
                                onClick = { shareOrOpenReportFile(context, rep.pdfFilePath, "application/pdf") },
                                colors = ButtonDefaults.buttonColors(containerColor = OwnerPurpleNeon)
                            ) {
                                Text(strings.openPdfBtn, fontSize = 11.sp, color = Color.White)
                            }
                        }
                        if (rep.csvFilePath.isNotBlank()) {
                            Button(
                                onClick = { shareOrOpenReportFile(context, rep.csvFilePath, "text/csv") },
                                colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive)
                            ) {
                                Text(strings.openCsvBtn, fontSize = 11.sp, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    previewReport?.let { rep ->
        AlertDialog(
            onDismissRequest = { previewReport = null },
            title = { Text(strings.reportsScreenTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(if (strings.isBengali) rep.summaryTextBn else rep.summaryTextEn)
                    Text("${strings.totalAccounts}: ${rep.totalAccountsSnapshot}")
                    Text("${strings.activeAccounts}: ${rep.activeAccountsSnapshot}")
                    Text("${strings.totalChannels}: ${rep.totalChannelsSnapshot}")
                    Text("${strings.verifiedChannels}: ${rep.verifiedChannelsSnapshot}")
                    Text("${strings.activeDevices}: ${rep.activeDevicesSnapshot}")
                    Text("${strings.newRegistrations}: ${rep.newRegistrationsSnapshot}")
                    Text("${strings.newChannels}: ${rep.newChannelsSnapshot}")
                    Text("${strings.totalSignIns}: ${rep.totalSignInsSnapshot}")
                    if (rep.csvFilePath.isNotBlank()) {
                        val csvPreview = runCatching { File(rep.csvFilePath).readLines().take(12).joinToString("\n") }.getOrDefault("")
                        if (csvPreview.isNotBlank()) {
                            HorizontalDivider()
                            Text(csvPreview, fontSize = 10.sp, lineHeight = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewReport = null }) { Text(strings.backLabel) }
            }
        )
    }
}

private fun shareOrOpenReportFile(context: Context, filePath: String, mimeType: String) {
    val uri = OwnerActivityEngine.getShareUriForFile(context, filePath) ?: return
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(sendIntent, filePath.substringAfterLast('/')))
    }
}

@Composable
internal fun AccountFullDetailsDialog(
    account: AccountActivityRow,
    strings: OwnerActivityStrings,
    onDismiss: () -> Unit
) {
    val methodLabel = when (account.registrationMethod) {
        RegistrationMethodKind.MOBILE -> strings.methodMobile
        RegistrationMethodKind.GOOGLE -> strings.methodGoogle
        RegistrationMethodKind.SYSTEM -> strings.methodSystem
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.ownerAccountDetailsTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState()).testTag("account_details_dialog")) {
                DetailFieldLine(strings.fullNameLabel, account.fullName.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.accountIdLabel, account.userId)
                DetailFieldLine(strings.mobileNumberLabel, account.registeredMobile.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.dialCodeLabel, account.countryDialCode.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.googleIdentityLabel, account.googleAccountId.ifBlank { account.email.ifBlank { strings.notProvidedText } })
                DetailFieldLine(strings.regMethodLabel, methodLabel)
                DetailFieldLine(strings.createdDateLabel, formatActivityTimestamp(account.createdAtMs))
                DetailFieldLine(strings.countryLabel, account.countryName.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.statusLabel, if (account.isBlocked) strings.statusSuspended else strings.statusActive)
                DetailFieldLine(strings.associatedDevicesLabel, account.associatedDevices.joinToString(", ").ifBlank { strings.notProvidedText })
                DetailFieldLine(
                    strings.channelCreatedLabel,
                    if (account.hasChannel) "${strings.yesLabel} (${account.channelName} [${account.channelId}])" else strings.noLabel
                )
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                    Text(strings.securityMaskedNote, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.backLabel) } }
    )
}

@Composable
internal fun ChannelFullDetailsDialog(
    channel: ChannelActivityRow,
    strings: OwnerActivityStrings,
    onDismiss: () -> Unit
) {
    val verText = when (channel.verificationStatus) {
        ChannelVerificationStatus.VERIFIED -> strings.statusVerified
        ChannelVerificationStatus.PENDING -> strings.statusPending
        ChannelVerificationStatus.REJECTED -> strings.statusRejected
        ChannelVerificationStatus.NOT_SUBMITTED -> strings.statusNotSubmitted
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.channelFullDetailsTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState()).testTag("channel_details_dialog")) {
                DetailFieldLine(strings.channelNameLabel, channel.channelName.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.channelIdLabel, channel.channelId)
                DetailFieldLine(strings.ownerNameLabel, channel.ownerName.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.ownerIdLabel, channel.ownerUserId)
                DetailFieldLine(strings.mobileNumberLabel, channel.registeredMobile.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.emailLabel, channel.email.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.countryLabel, channel.country.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.divisionLabel, channel.division.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.cityLabel, channel.city.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.thanaLabel, channel.thana.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.villageAreaLabel, channel.villageArea.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.addressLabel, channel.fullAddress.ifBlank { strings.notProvidedText })
                DetailFieldLine(strings.createdDateLabel, formatActivityTimestamp(channel.createdAtMs))
                DetailFieldLine(strings.verificationStatusLabel, verText)
                if (channel.kycSubmitted) {
                    HorizontalDivider()
                    Text(strings.kycDetailsTitle, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    DetailFieldLine(strings.kycDocTypeLabel, channel.kycDocumentType.ifBlank { strings.notProvidedText })
                    DetailFieldLine(strings.kycNationalityLabel, channel.kycNationality.ifBlank { strings.notProvidedText })
                    DetailFieldLine(strings.kycDobLabel, channel.kycDateOfBirth.ifBlank { strings.notProvidedText })
                    DetailFieldLine(strings.kycGenderLabel, channel.kycGender.ifBlank { strings.notProvidedText })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.backLabel) } }
    )
}

@Composable
private fun DetailFieldLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
