package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.UserTimeManagementItemEntity
import com.example.localization.TimeManagementStrings
import com.example.model.*
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeManagementDashboardScreen(
    vm: TuboxViewModel,
    onBack: (() -> Unit)? = null
) {
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI
    val title = TimeManagementStrings.dashboardTitle(language)

    if (onBack != null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("tm_back_btn")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                TimeManagementDashboardContent(vm = vm, language = language, isBn = isBn)
            }
        }
    } else {
        TimeManagementDashboardContent(vm = vm, language = language, isBn = isBn)
    }
}

@Composable
fun TimeManagementDashboardContent(
    vm: TuboxViewModel,
    language: AppLanguage,
    isBn: Boolean
) {
    val enabledFeatures by vm.ownerTimeFeatures.collectAsStateWithLifecycle()
    val profile by vm.myTimeProfile.collectAsStateWithLifecycle()
    val items by vm.myTimeItems.collectAsStateWithLifecycle()
    val logs by vm.myTimeDailyLogs.collectAsStateWithLifecycle()
    val focusState by vm.focusTimerState.collectAsStateWithLifecycle()
    val watchDecision by vm.watchAccessDecision.collectAsStateWithLifecycle()
    val sevenDayReport by vm.mySevenDayTimeReport.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val isEnabled: (TimeManagementFeatureKey) -> Boolean = { enabledFeatures[it] ?: true }
    val anyEnabled = TimeManagementFeatureKey.entries.any { isEnabled(it) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editorRequest by remember { mutableStateOf<TimeItemEditorRequest?>(null) }
    var exportedJson by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val todayLog = logs.firstOrNull { it.dateKey == sevenDayReport.todayDateKey }

    if (!anyEnabled) {
        EmptyStateView(
            icon = Icons.Filled.Schedule,
            title = if (isBn) "টাইম ম্যানেজমেন্ট বর্তমানে বন্ধ আছে" else "Time Management Currently Off",
            subtitle = if (isBn) {
                "অ্যাপের মালিক সাময়িকভাবে এই সুবিধাগুলো বন্ধ রেখেছেন। আপনার সংরক্ষিত ব্যক্তিগত তথ্য সুরক্ষিত আছে।"
            } else {
                "These features are currently turned off by the YOU DVD Owner. Your saved personal data remains safely preserved."
            }
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("time_management_dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (watchDecision.allowedToPlayVideos) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("tm_hero_status_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = TimeManagementStrings.dashboardTitle(language),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    val watchText = TimeManagementStrings.formatDurationHms(watchDecision.usedWatchSecondsToday, language)
                    val statusLine = when {
                        watchDecision.overrideActive -> if (isBn) {
                            "জরুরি ছাড় চালু (বাকি ${TimeManagementStrings.formatDurationHms(watchDecision.overrideRemainingSeconds, language)})"
                        } else {
                            "Emergency override active (${TimeManagementStrings.formatDurationHms(watchDecision.overrideRemainingSeconds, language)} left)"
                        }
                        !watchDecision.allowedToPlayVideos -> TimeManagementStrings.videoBlockedTitle(
                            language,
                            watchDecision.blockReason == WatchBlockReason.SCHEDULED_QUIET_HOURS
                        )
                        profile.dailyWatchLimitMinutes > 0 -> if (isBn) {
                            "আজ দেখা হয়েছে: $watchText / ${profile.dailyWatchLimitMinutes} মিনিট"
                        } else {
                            "Watched today: $watchText / ${profile.dailyWatchLimitMinutes} min"
                        }
                        else -> if (isBn) "আজ দেখা হয়েছে: $watchText (সক্রিয় ও মুক্ত)" else "Watched today: $watchText (Active)"
                    }
                    Text(statusLine, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            val tabLabels = listOf(
                if (isBn) "সব সক্রিয়" else "All Active",
                TimeManagementStrings.categoryLabel(TimeFeatureCategory.PERSONAL_PLANNING, language),
                TimeManagementStrings.categoryLabel(TimeFeatureCategory.VIDEO_CONTROL, language),
                TimeManagementStrings.categoryLabel(TimeFeatureCategory.REPORTS_INSIGHTS, language)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabLabels.indices.toList()) { idx ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(tabLabels[idx]) },
                        modifier = Modifier.testTag("tm_tab_$idx")
                    )
                }
            }
        }

        if (selectedTab == 0 || selectedTab == 1) {
            if (isEnabled(TimeManagementFeatureKey.FOCUS_TIMER)) {
                item {
                    FocusTimerInteractiveCard(
                        vm = vm,
                        language = language,
                        isBn = isBn,
                        focusState = focusState
                    )
                }
            }

            if (isEnabled(TimeManagementFeatureKey.DAILY_ROUTINE)) {
                item {
                    PersonalItemListCard(
                        featureKey = TimeManagementFeatureKey.DAILY_ROUTINE,
                        language = language,
                        isBn = isBn,
                        icon = Icons.Filled.Today,
                        list = items.filter { it.featureKey == TimeManagementFeatureKey.DAILY_ROUTINE },
                        onAdd = { editorRequest = TimeItemEditorRequest(TimeManagementFeatureKey.DAILY_ROUTINE, TimeItemType.ROUTINE) },
                        onEdit = { editorRequest = TimeItemEditorRequest(TimeManagementFeatureKey.DAILY_ROUTINE, TimeItemType.ROUTINE, it) },
                        onToggleComplete = { id, c -> vm.toggleTimeItemCompleted(id, c) },
                        onDelete = { id -> vm.deleteTimeItem(id) }
                    )
                }
            }

            if (isEnabled(TimeManagementFeatureKey.STUDY_TIME)) {
                item {
                    PersonalItemListCard(
                        featureKey = TimeManagementFeatureKey.STUDY_TIME,
                        language = language,
                        isBn = isBn,
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        list = items.filter { it.featureKey == TimeManagementFeatureKey.STUDY_TIME },
                        onAdd = { editorRequest = TimeItemEditorRequest(TimeManagementFeatureKey.STUDY_TIME, TimeItemType.STUDY) },
                        onEdit = { editorRequest = TimeItemEditorRequest(TimeManagementFeatureKey.STUDY_TIME, TimeItemType.STUDY, it) },
                        onToggleComplete = { id, c -> vm.toggleTimeItemCompleted(id, c) },
                        onDelete = { id -> vm.deleteTimeItem(id) }
                    )
                }
            }

            if (isEnabled(TimeManagementFeatureKey.WORK_SCHEDULE)) {
                item {
                    PersonalItemListCard(
                        featureKey = TimeManagementFeatureKey.WORK_SCHEDULE,
                        language = language,
                        isBn = isBn,
                        icon = Icons.Filled.WorkOutline,
                        list = items.filter { it.featureKey == TimeManagementFeatureKey.WORK_SCHEDULE },
                        onAdd = { editorRequest = TimeItemEditorRequest(TimeManagementFeatureKey.WORK_SCHEDULE, TimeItemType.WORK) },
                        onEdit = { editorRequest = TimeItemEditorRequest(TimeManagementFeatureKey.WORK_SCHEDULE, TimeItemType.WORK, it) },
                        onToggleComplete = { id, c -> vm.toggleTimeItemCompleted(id, c) },
                        onDelete = { id -> vm.deleteTimeItem(id) }
                    )
                }
            }

            if (isEnabled(TimeManagementFeatureKey.GOAL_TRACKER)) {
                item {
                    PersonalItemListCard(
                        featureKey = TimeManagementFeatureKey.GOAL_TRACKER,
                        language = language,
                        isBn = isBn,
                        icon = Icons.Filled.Flag,
                        list = items.filter { it.featureKey == TimeManagementFeatureKey.GOAL_TRACKER },
                        onAdd = { editorRequest = TimeItemEditorRequest(TimeManagementFeatureKey.GOAL_TRACKER, TimeItemType.GOAL) },
                        onEdit = { editorRequest = TimeItemEditorRequest(TimeManagementFeatureKey.GOAL_TRACKER, TimeItemType.GOAL, it) },
                        onToggleComplete = { id, c -> vm.toggleTimeItemCompleted(id, c) },
                        onDelete = { id -> vm.deleteTimeItem(id) }
                    )
                }
            }

            if (isEnabled(TimeManagementFeatureKey.REMINDER_SYSTEM)) {
                item {
                    PersonalItemListCard(
                        featureKey = TimeManagementFeatureKey.REMINDER_SYSTEM,
                        language = language,
                        isBn = isBn,
                        icon = Icons.Filled.NotificationsActive,
                        list = items.filter { it.featureKey == TimeManagementFeatureKey.REMINDER_SYSTEM },
                        onAdd = { editorRequest = TimeItemEditorRequest(TimeManagementFeatureKey.REMINDER_SYSTEM, TimeItemType.REMINDER) },
                        onEdit = { editorRequest = TimeItemEditorRequest(TimeManagementFeatureKey.REMINDER_SYSTEM, TimeItemType.REMINDER, it) },
                        onToggleComplete = { id, c -> vm.toggleTimeItemCompleted(id, c) },
                        onDelete = { id -> vm.deleteTimeItem(id) }
                    )
                }
            }

            if (isEnabled(TimeManagementFeatureKey.BREAK_REMINDER)) {
                item {
                    BreakReminderCard(vm = vm, language = language, isBn = isBn, profile = profile, todayBreaks = todayLog?.breaksTaken ?: 0)
                }
            }

            if (isEnabled(TimeManagementFeatureKey.SLEEP_SCHEDULE)) {
                item {
                    SleepScheduleCard(vm = vm, language = language, isBn = isBn, profile = profile)
                }
            }
        }

        if (selectedTab == 0 || selectedTab == 2) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VideoWatchControlCards(
                        vm = vm,
                        language = language,
                        isBn = isBn,
                        enabledFeatures = enabledFeatures,
                        profile = profile,
                        todayLog = todayLog,
                        manualSlots = items.filter { it.itemType == TimeItemType.MANUAL_SLOT },
                        watchDecision = watchDecision,
                        onAddManualSlot = {
                            editorRequest = TimeItemEditorRequest(
                                TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE,
                                TimeItemType.MANUAL_SLOT
                            )
                        },
                        onEditItem = { item ->
                            editorRequest = TimeItemEditorRequest(
                                TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE,
                                TimeItemType.MANUAL_SLOT,
                                item
                            )
                        }
                    )
                }
            }
        }

        if (selectedTab == 0 || selectedTab == 3) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ReportsAndSevenDayHistorySection(
                        vm = vm,
                        language = language,
                        isBn = isBn,
                        enabledFeatures = enabledFeatures,
                        report = sevenDayReport,
                        onExportJsonClick = {
                            scope.launch {
                                exportedJson = vm.exportMyTimeManagementJson()
                            }
                        },
                        onRequestDeleteAll = { showDeleteConfirm = true }
                    )
                }
            }
        }
    }

    editorRequest?.let { req ->
        TimeItemEditorDialog(
            request = req,
            language = language,
            isBn = isBn,
            onDismiss = { editorRequest = null },
            onSave = { t, notes, subj, goalScope, sMin, eMin, targetMin ->
                vm.upsertUserTimeItem(
                    featureKey = req.featureKey,
                    itemType = req.itemType,
                    title = t,
                    notes = notes,
                    categoryOrSubject = subj,
                    goalScope = goalScope,
                    startMinuteOfDay = sMin,
                    endMinuteOfDay = eMin,
                    targetMinutes = targetMin,
                    existingItemId = req.existing?.id,
                    onSuccess = { editorRequest = null }
                )
            }
        )
    }

    exportedJson?.let { json ->
        TimeExportJsonDialog(
            jsonText = json,
            isBn = isBn,
            onDismiss = { exportedJson = null }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(if (isBn) "সব ব্যক্তিগত ডেটা মুছবেন?" else "Delete Personal Data?") },
            text = {
                Text(
                    if (isBn) "আপনার সব রুটিন, পড়াশোনা, কাজ, লক্ষ্য ও ৭ দিনের লগ মুছে যাবে।"
                    else "All your saved routines, study/work tasks, goals, and logs will be erased."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.clearMyTimeManagementData(includeArchive = true)
                        showDeleteConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson),
                    modifier = Modifier.testTag("tm_confirm_delete_btn")
                ) {
                    Text(if (isBn) "মুছে ফেলুন" else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(if (isBn) "না" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun FocusTimerInteractiveCard(
    vm: TuboxViewModel,
    language: AppLanguage,
    isBn: Boolean,
    focusState: FocusTimerUiState
) {
    var customFocusMin by remember { mutableStateOf("") }
    val minsLeft = focusState.remainingSeconds / 60
    val secsLeft = focusState.remainingSeconds % 60
    val clockFormatted = "%02d:%02d".format(minsLeft, secsLeft)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("tm_card_focus_timer")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Timelapse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        TimeManagementStrings.featureTitle(TimeManagementFeatureKey.FOCUS_TIMER, language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    clockFormatted,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("tm_focus_clock_text")
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(15, 25, 30, 45, 60)) { mins ->
                    FilterChip(
                        selected = focusState.plannedMinutes == mins,
                        onClick = { vm.setFocusTimerMinutes(mins) },
                        label = { Text("${mins}m") },
                        modifier = Modifier.testTag("tm_focus_preset_$mins")
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customFocusMin,
                    onValueChange = { customFocusMin = it.filter(Char::isDigit).take(3) },
                    label = { Text(if (isBn) "নিজস্ব মিনিট" else "Custom Min") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        val m = customFocusMin.toIntOrNull()?.coerceIn(1, 240) ?: 25
                        vm.setFocusTimerMinutes(m)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (isBn) "সেট" else "Apply")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (focusState.isRunning) vm.pauseFocusTimer() else vm.startOrResumeFocusTimer()
                    },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("tm_focus_start_pause_btn")
                ) {
                    Text(
                        when {
                            focusState.isRunning -> if (isBn) "বিরতি (Pause)" else "Pause"
                            focusState.isPaused -> if (isBn) "পুনরায় শুরু" else "Resume"
                            else -> if (isBn) "শুরু করুন" else "Start"
                        }
                    )
                }
                OutlinedButton(
                    onClick = { vm.resetFocusTimer() },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("tm_focus_reset_btn")
                ) {
                    Text(if (isBn) "রিসেট" else "Reset")
                }
            }
        }
    }
}

@Composable
private fun PersonalItemListCard(
    featureKey: TimeManagementFeatureKey,
    language: AppLanguage,
    isBn: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    list: List<UserTimeManagementItemEntity>,
    onAdd: () -> Unit,
    onEdit: (UserTimeManagementItemEntity) -> Unit,
    onToggleComplete: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit
) {
    val completedCount = list.count { it.isCompleted }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("tm_card_${featureKey.name.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        TimeManagementStrings.featureTitle(featureKey, language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (list.isEmpty()) TimeManagementStrings.featureSubtitle(featureKey, language)
                        else if (isBn) "সম্পন্ন: $completedCount / ${list.size}"
                        else "Completed: $completedCount / ${list.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onAdd,
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp).testTag("tm_add_${featureKey.name.lowercase()}")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBn) "যোগ" else "Add")
                }
            }

            list.forEach { item ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("tm_item_row_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.isCompleted,
                            onCheckedChange = { checked -> onToggleComplete(item.id, checked) },
                            modifier = Modifier.testTag("tm_item_check_${item.id}")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, fontWeight = FontWeight.SemiBold)
                            val meta = buildString {
                                append(TimeManagementStrings.formatMinuteOfDay(item.startMinuteOfDay))
                                append("–")
                                append(TimeManagementStrings.formatMinuteOfDay(item.endMinuteOfDay))
                                append(" • ${item.targetMinutes}m")
                                if (item.categoryOrSubject.isNotBlank()) append(" • ${item.categoryOrSubject}")
                                if (item.itemType == TimeItemType.GOAL) {
                                    append(" • ${TimeManagementStrings.goalScopeLabel(item.goalScope, language)}")
                                }
                            }
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (item.notes.isNotBlank()) {
                                Text(item.notes, style = MaterialTheme.typography.labelSmall, color = TuboxAmber)
                            }
                        }
                        IconButton(onClick = { onEdit(item) }, modifier = Modifier.testTag("tm_item_edit_${item.id}")) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = { onDelete(item.id) }, modifier = Modifier.testTag("tm_item_delete_${item.id}")) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = TuboxCrimson)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakReminderCard(
    vm: TuboxViewModel,
    language: AppLanguage,
    isBn: Boolean,
    profile: com.example.data.local.UserTimeManagementProfileEntity,
    todayBreaks: Int
) {
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("tm_card_break_reminder")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Coffee, contentDescription = null, tint = TuboxAmber)
                    Text(
                        TimeManagementStrings.featureTitle(TimeManagementFeatureKey.BREAK_REMINDER, language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    if (isBn) "আজ বিরতি: $todayBreaks বার" else "Breaks today: $todayBreaks",
                    style = MaterialTheme.typography.labelMedium,
                    color = TuboxEmerald
                )
            }
            Text(
                if (isBn) "ভিডিও বা কাজের মাঝে বিরতির রিমাইন্ডার ব্যবধান:"
                else "Break interval across video/work sessions:",
                style = MaterialTheme.typography.bodySmall
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(0, 15, 30, 45, 60, 90)) { mins ->
                    FilterChip(
                        selected = userSettings.dailyBreakReminderMinutes == mins,
                        onClick = {
                            vm.updateUserSettings { it.copy(dailyBreakReminderMinutes = mins) }
                            if (mins > 0) vm.saveUserTimeProfile { it.copy(breakWorkIntervalMinutes = mins) }
                        },
                        label = { Text(if (mins == 0) "Off" else "${mins}m") }
                    )
                }
            }
            OutlinedButton(
                onClick = { vm.logBreakTakenToday() },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp).testTag("tm_log_break_btn")
            ) {
                Text(if (isBn) "এখন বিরতি নিলাম (রেকর্ড করুন)" else "Log Break Taken Now")
            }
        }
    }
}

@Composable
private fun SleepScheduleCard(
    vm: TuboxViewModel,
    language: AppLanguage,
    isBn: Boolean,
    profile: com.example.data.local.UserTimeManagementProfileEntity
) {
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    val sleepMinutes = ((profile.sleepWakeMinuteOfDay - profile.sleepBedtimeMinuteOfDay) + 1440) % 1440
    val sleepHours = abs(sleepMinutes) / 60f

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("tm_card_sleep_schedule")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Bedtime, contentDescription = null, tint = TuboxCrimson)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        TimeManagementStrings.featureTitle(TimeManagementFeatureKey.SLEEP_SCHEDULE, language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (isBn) {
                            "ঘুম: ${TimeManagementStrings.formatMinuteOfDay(profile.sleepBedtimeMinuteOfDay)} • জাগা: ${TimeManagementStrings.formatMinuteOfDay(profile.sleepWakeMinuteOfDay)} (${"%.1f".format(sleepHours)} ঘ)"
                        } else {
                            "Bed: ${TimeManagementStrings.formatMinuteOfDay(profile.sleepBedtimeMinuteOfDay)} • Wake: ${TimeManagementStrings.formatMinuteOfDay(profile.sleepWakeMinuteOfDay)} (${"%.1f".format(sleepHours)}h)"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = userSettings.bedtimeReminderEnabled,
                    onCheckedChange = { v -> vm.updateUserSettings { it.copy(bedtimeReminderEnabled = v) } }
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val presets = listOf(
                    Triple(22 * 60, 6 * 60, "10 PM – 6 AM"),
                    Triple(23 * 60, 7 * 60, "11 PM – 7 AM"),
                    Triple(0, 8 * 60, "12 AM – 8 AM")
                )
                items(presets) { (bed, wake, label) ->
                    FilterChip(
                        selected = profile.sleepBedtimeMinuteOfDay == bed && profile.sleepWakeMinuteOfDay == wake,
                        onClick = {
                            vm.saveUserTimeProfile { it.copy(sleepBedtimeMinuteOfDay = bed, sleepWakeMinuteOfDay = wake) }
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
    }
}
