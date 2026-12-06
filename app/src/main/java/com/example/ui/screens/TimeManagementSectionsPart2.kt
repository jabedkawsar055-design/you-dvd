package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.UserDailyTimeLogEntity
import com.example.data.local.UserTimeManagementItemEntity
import com.example.data.local.UserTimeManagementProfileEntity
import com.example.localization.TimeManagementStrings
import com.example.model.*
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel

@Composable
fun VideoWatchControlCards(
    vm: TuboxViewModel,
    language: AppLanguage,
    isBn: Boolean,
    enabledFeatures: Map<TimeManagementFeatureKey, Boolean>,
    profile: UserTimeManagementProfileEntity,
    todayLog: UserDailyTimeLogEntity?,
    manualSlots: List<UserTimeManagementItemEntity>,
    watchDecision: WatchAccessDecision,
    onAddManualSlot: () -> Unit,
    onEditItem: (UserTimeManagementItemEntity) -> Unit
) {
    val isEnabled: (TimeManagementFeatureKey) -> Boolean = { enabledFeatures[it] ?: true }
    var customLimitInput by remember(profile.dailyWatchLimitMinutes) {
        mutableStateOf(if (profile.dailyWatchLimitMinutes > 0) profile.dailyWatchLimitMinutes.toString() else "")
    }
    var customOverrideInput by remember(profile.emergencyOverrideDurationMinutes) {
        mutableStateOf(profile.emergencyOverrideDurationMinutes.toString())
    }
    var manualStartHour by remember(profile.manualBlockedStartMinute) {
        mutableStateOf((profile.manualBlockedStartMinute / 60).toString())
    }
    var manualEndHour by remember(profile.manualBlockedEndMinute) {
        mutableStateOf((profile.manualBlockedEndMinute / 60).toString())
    }

    if (isEnabled(TimeManagementFeatureKey.DAILY_WATCH_LIMIT)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("tm_card_daily_watch_limit")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = TuboxCrimson)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            TimeManagementStrings.featureTitle(TimeManagementFeatureKey.DAILY_WATCH_LIMIT, language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (profile.dailyWatchLimitMinutes == 0) {
                                if (isBn) "বর্তমান সীমা: কোনো সীমা নেই (অবারিত)" else "Current limit: Unlimited"
                            } else {
                                if (isBn) {
                                    "দৈনিক সীমা: ${profile.dailyWatchLimitMinutes} মিনিট • আজ দেখা হয়েছে: ${TimeManagementStrings.formatDurationHms(watchDecision.usedWatchSecondsToday, language)}"
                                } else {
                                    "Daily cap: ${profile.dailyWatchLimitMinutes} min • Watched today: ${TimeManagementStrings.formatDurationHms(watchDecision.usedWatchSecondsToday, language)}"
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0, 15, 30, 60, 90, 120)) { mins ->
                        FilterChip(
                            selected = profile.dailyWatchLimitMinutes == mins,
                            onClick = { vm.saveUserTimeProfile { it.copy(dailyWatchLimitMinutes = mins) } },
                            label = { Text(if (mins == 0) (if (isBn) "সীমা নেই" else "No Limit") else "${mins}m") },
                            modifier = Modifier.testTag("tm_watch_limit_chip_$mins")
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customLimitInput,
                        onValueChange = { customLimitInput = it.filter(Char::isDigit).take(4) },
                        label = { Text(if (isBn) "নিজস্ব মিনিট" else "Custom Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tm_custom_watch_limit_input")
                    )
                    Button(
                        onClick = {
                            val parsed = customLimitInput.toIntOrNull()?.coerceIn(1, 1440) ?: 60
                            vm.saveUserTimeProfile { it.copy(dailyWatchLimitMinutes = parsed) }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("tm_apply_custom_watch_limit_btn")
                    ) {
                        Text(if (isBn) "সেট করুন" else "Set")
                    }
                }
            }
        }
    }

    if (isEnabled(TimeManagementFeatureKey.SCREEN_TIME_TRACKING)) {
        val screenSec = todayLog?.screenTimeSeconds ?: 0L
        val videoSec = todayLog?.videoWatchSeconds ?: 0L
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("tm_card_screen_time")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        TimeManagementStrings.featureTitle(TimeManagementFeatureKey.SCREEN_TIME_TRACKING, language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(if (isBn) "আজকের স্ক্রিন টাইম" else "App Screen Time", style = MaterialTheme.typography.labelSmall)
                            Text(TimeManagementStrings.formatDurationHms(screenSec, language), fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(if (isBn) "আজকের ভিডিও দেখা" else "Video Watch Today", style = MaterialTheme.typography.labelSmall)
                            Text(TimeManagementStrings.formatDurationHms(videoSec, language), fontWeight = FontWeight.Bold, color = TuboxCrimson)
                        }
                    }
                }
            }
        }
    }

    if (isEnabled(TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("tm_card_manual_schedule")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.EventBusy, contentDescription = null, tint = TuboxAmber)
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            TimeManagementStrings.featureTitle(TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE, language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBn) {
                                "বন্ধ সময়: ${TimeManagementStrings.formatMinuteOfDay(profile.manualBlockedStartMinute)} – ${TimeManagementStrings.formatMinuteOfDay(profile.manualBlockedEndMinute)}"
                            } else {
                                "Quiet/Blocked window: ${TimeManagementStrings.formatMinuteOfDay(profile.manualBlockedStartMinute)} – ${TimeManagementStrings.formatMinuteOfDay(profile.manualBlockedEndMinute)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = profile.manualScheduleEnabled,
                        onCheckedChange = { v -> vm.saveUserTimeProfile { it.copy(manualScheduleEnabled = v) } },
                        modifier = Modifier.testTag("tm_manual_schedule_switch")
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualStartHour,
                        onValueChange = { manualStartHour = it.filter(Char::isDigit).take(2) },
                        label = { Text(if (isBn) "বন্ধ শুরু (0-23)" else "Block Start H") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = manualEndHour,
                        onValueChange = { manualEndHour = it.filter(Char::isDigit).take(2) },
                        label = { Text(if (isBn) "বন্ধ শেষ (0-23)" else "Block End H") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val sh = (manualStartHour.toIntOrNull() ?: 22).coerceIn(0, 23)
                            val eh = (manualEndHour.toIntOrNull() ?: 6).coerceIn(0, 23)
                            vm.saveUserTimeProfile {
                                it.copy(
                                    manualScheduleEnabled = true,
                                    manualBlockedStartMinute = sh * 60,
                                    manualBlockedEndMinute = eh * 60
                                )
                            }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(if (isBn) "আপডেট" else "Apply")
                    }
                }

                manualSlots.forEach { slot ->
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Switch(
                                checked = slot.isEnabled,
                                onCheckedChange = { vm.toggleTimeItemEnabled(slot.id, it) }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(slot.title, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${TimeManagementStrings.formatMinuteOfDay(slot.startMinuteOfDay)} – ${TimeManagementStrings.formatMinuteOfDay(slot.endMinuteOfDay)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(onClick = { onEditItem(slot) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit")
                            }
                            IconButton(onClick = { vm.deleteTimeItem(slot.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = TuboxCrimson)
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onAddManualSlot,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp).testTag("tm_add_manual_slot_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "কাস্টম ভিডিও বন্ধ সময় যোগ করুন" else "Add Custom Quiet Video Slot")
                }
            }
        }
    }

    val anyAutoFeatureOn = isEnabled(TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT) ||
        isEnabled(TimeManagementFeatureKey.AUTOMATIC_WARNING) ||
        isEnabled(TimeManagementFeatureKey.AUTOMATIC_VIDEO_BLOCKING) ||
        isEnabled(TimeManagementFeatureKey.AUTOMATIC_UNBLOCKING)

    if (anyAutoFeatureOn) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("tm_card_automation")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isBn) "স্বয়ংক্রিয় নিয়ন্ত্রণ ও সতর্কবার্তা" else "Automation, Warning & Blocking",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (isEnabled(TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(TimeManagementStrings.featureTitle(TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT, language), fontWeight = FontWeight.SemiBold)
                            Text(TimeManagementStrings.featureSubtitle(TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT, language), style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = profile.autoTimeManagementEnabled,
                            onCheckedChange = { v -> vm.saveUserTimeProfile { it.copy(autoTimeManagementEnabled = v) } }
                        )
                    }
                }
                if (isEnabled(TimeManagementFeatureKey.AUTOMATIC_WARNING)) {
                    Text(
                        "${TimeManagementStrings.featureTitle(TimeManagementFeatureKey.AUTOMATIC_WARNING, language)}: ${profile.warningBeforeLimitMinutes} min before cutoff",
                        style = MaterialTheme.typography.bodySmall
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(3, 5, 10, 15)) { lead ->
                            FilterChip(
                                selected = profile.warningBeforeLimitMinutes == lead,
                                onClick = { vm.saveUserTimeProfile { it.copy(warningBeforeLimitMinutes = lead) } },
                                label = { Text("${lead}m") }
                            )
                        }
                    }
                }
                if (isEnabled(TimeManagementFeatureKey.AUTOMATIC_VIDEO_BLOCKING)) {
                    Text(
                        "• ${TimeManagementStrings.featureTitle(TimeManagementFeatureKey.AUTOMATIC_VIDEO_BLOCKING, language)}: " +
                            if (isBn) "সক্রিয় (শুধুমাত্র ভিডিও বন্ধ হবে, অন্যান্য সব অংশ খোলা থাকবে)" else "Active (Video-Only pause)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TuboxEmerald
                    )
                }
                if (isEnabled(TimeManagementFeatureKey.AUTOMATIC_UNBLOCKING)) {
                    Text(
                        "• ${TimeManagementStrings.featureTitle(TimeManagementFeatureKey.AUTOMATIC_UNBLOCKING, language)}: " +
                            if (isBn) "সক্রিয় (সময় শেষে স্বয়ংক্রিয়ভাবে চালু হবে)" else "Active (Auto-resumes after window/midnight)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TuboxEmerald
                    )
                }
            }
        }
    }

    if (isEnabled(TimeManagementFeatureKey.EMERGENCY_OVERRIDE)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("tm_card_emergency_override")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = TuboxAmber)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            TimeManagementStrings.featureTitle(TimeManagementFeatureKey.EMERGENCY_OVERRIDE, language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (watchDecision.overrideActive) {
                                if (isBn) "জরুরি ছাড় চালু আছে (বাকি ${TimeManagementStrings.formatDurationHms(watchDecision.overrideRemainingSeconds, language)})"
                                else "Override active (${TimeManagementStrings.formatDurationHms(watchDecision.overrideRemainingSeconds, language)} left)"
                            } else {
                                TimeManagementStrings.featureSubtitle(TimeManagementFeatureKey.EMERGENCY_OVERRIDE, language)
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customOverrideInput,
                        onValueChange = { customOverrideInput = it.filter(Char::isDigit).take(2) },
                        label = { Text(if (isBn) "ছাড়ের মিনিট" else "Override Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val mins = (customOverrideInput.toIntOrNull() ?: 10).coerceIn(1, 60)
                            vm.activateEmergencyOverride(mins)
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("tm_activate_override_btn")
                    ) {
                        Text(if (isBn) "জরুরি ছাড় চালু" else "Activate")
                    }
                }
            }
        }
    }
}

@Composable
fun ReportsAndSevenDayHistorySection(
    vm: TuboxViewModel,
    language: AppLanguage,
    isBn: Boolean,
    enabledFeatures: Map<TimeManagementFeatureKey, Boolean>,
    report: SevenDayDashboardReport,
    onExportJsonClick: () -> Unit,
    onRequestDeleteAll: () -> Unit
) {
    val isEnabled: (TimeManagementFeatureKey) -> Boolean = { enabledFeatures[it] ?: true }

    if (isEnabled(TimeManagementFeatureKey.PROGRESS_REPORT) || isEnabled(TimeManagementFeatureKey.DAILY_USAGE_REPORT)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("tm_card_reports_summary")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isBn) "৭ দিনের অগ্রগতি ও ব্যবহার সারাংশ" else "7-Day Progress & Usage Overview",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (isEnabled(TimeManagementFeatureKey.PROGRESS_REPORT)) {
                    Text(
                        if (isBn) "সামগ্রিক কাজ ও লক্ষ্য পূরণ: ${report.overallProgressPercent}%"
                        else "Overall Task & Goal Progress: ${report.overallProgressPercent}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TuboxEmerald,
                        fontWeight = FontWeight.SemiBold
                    )
                    LinearProgressIndicator(
                        progress = { (report.overallProgressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    Text(
                        if (isBn) {
                            "রুটিন সম্পন্ন: ${report.totalRoutinesCompleted7d} • লক্ষ্য: ${report.totalGoalsCompleted7d} • ফোকাস: ${report.totalFocusMinutes7d} মি • পড়া: ${report.totalStudyMinutes7d} মি • কাজ: ${report.totalWorkMinutes7d} মি"
                        } else {
                            "Routines: ${report.totalRoutinesCompleted7d} • Goals: ${report.totalGoalsCompleted7d} • Focus: ${report.totalFocusMinutes7d}m • Study: ${report.totalStudyMinutes7d}m • Work: ${report.totalWorkMinutes7d}m"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (isEnabled(TimeManagementFeatureKey.DAILY_USAGE_REPORT)) {
                    Text(
                        if (isBn) {
                            "৭ দিনের ভিডিও দেখা: ${TimeManagementStrings.formatDurationHms(report.totalVideoWatchSeconds7d, language)} • মোট স্ক্রিন টাইম: ${TimeManagementStrings.formatDurationHms(report.totalScreenTimeSeconds7d, language)}"
                        } else {
                            "7-Day Video Watch: ${TimeManagementStrings.formatDurationHms(report.totalVideoWatchSeconds7d, language)} • Screen Time: ${TimeManagementStrings.formatDurationHms(report.totalScreenTimeSeconds7d, language)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("tm_card_seven_day_history")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "৭ দিনের রোলিং ইতিহাস (স্বয়ংক্রিয় পরিষ্কার)" else "7-Day Rolling Personal History",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) "আজসহ সর্বশেষ ৭ দিনের তথ্য সংরক্ষিত থাকে; ৮ম দিনে ১ম দিনের তথ্য সক্রিয় তালিকা থেকে মুছে যায়।"
                        else "Stores strictly the last 7 days; on day 8, day-1 drops from active history automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            report.days.forEachIndexed { idx, day ->
                val dayLabel = when (idx) {
                    0 -> if (isBn) "আজ (${day.dateKey})" else "Today (${day.dateKey})"
                    1 -> if (isBn) "গতকাল (${day.dateKey})" else "Yesterday (${day.dateKey})"
                    else -> day.dateKey
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(dayLabel, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                            Text(
                                "${day.completionPercent}% (${day.completedItemsForDay}/${day.totalPlannedItemsForDay})",
                                style = MaterialTheme.typography.labelMedium,
                                color = TuboxEmerald
                            )
                        }
                        Text(
                            if (isBn) {
                                "ভিডিও: ${TimeManagementStrings.formatDurationHms(day.videoWatchSeconds, language)} • স্ক্রিন: ${TimeManagementStrings.formatDurationHms(day.screenTimeSeconds, language)} • ফোকাস: ${day.focusMinutesCompleted}মি • পড়া: ${day.studyMinutesLogged}মি"
                            } else {
                                "Video: ${TimeManagementStrings.formatDurationHms(day.videoWatchSeconds, language)} • Screen: ${TimeManagementStrings.formatDurationHms(day.screenTimeSeconds, language)} • Focus: ${day.focusMinutesCompleted}m • Study: ${day.studyMinutesLogged}m"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            HorizontalDivider()

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (isBn) "৭ দিনের পর ব্যক্তিগত আর্কাইভে সংরক্ষণ করুন" else "Personal Archive Consent (>7 Days)",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        if (isBn) "চালু থাকলে ৭ দিনের পুরনো রেকর্ড ব্যক্তিগত আর্কাইভে থাকবে (বর্তমানে ${report.archivedDaysCount} দিন)।"
                        else "If ON, records older than 7 days move to your private archive (${report.archivedDaysCount} archived days).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = report.personalArchiveConsentEnabled,
                    onCheckedChange = { vm.setPersonalArchiveConsent(it) },
                    modifier = Modifier.testTag("tm_archive_consent_switch")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onExportJsonClick,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 46.dp).testTag("tm_export_json_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "এক্সপোর্ট" else "Export JSON")
                }
                OutlinedButton(
                    onClick = onRequestDeleteAll,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 46.dp).testTag("tm_delete_all_data_btn")
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = TuboxCrimson)
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "ডেটা মুছুন" else "Delete Data", color = TuboxCrimson)
                }
            }
        }
    }
}
