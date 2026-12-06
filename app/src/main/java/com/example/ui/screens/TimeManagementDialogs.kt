package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.UserTimeManagementItemEntity
import com.example.localization.TimeManagementStrings
import com.example.model.AppLanguage
import com.example.model.GoalScope
import com.example.model.TimeItemType
import com.example.model.TimeManagementFeatureKey

data class TimeItemEditorRequest(
    val featureKey: TimeManagementFeatureKey,
    val itemType: TimeItemType,
    val existing: UserTimeManagementItemEntity? = null
)

@Composable
fun TimeItemEditorDialog(
    request: TimeItemEditorRequest,
    language: AppLanguage,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        notes: String,
        categoryOrSubject: String,
        goalScope: GoalScope,
        startMinuteOfDay: Int,
        endMinuteOfDay: Int,
        targetMinutes: Int
    ) -> Unit
) {
    val existing = request.existing
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var subject by remember(existing) { mutableStateOf(existing?.categoryOrSubject.orEmpty()) }
    var goalScope by remember(existing) { mutableStateOf(existing?.goalScope ?: GoalScope.DAILY) }
    var startHour by remember(existing) { mutableStateOf(((existing?.startMinuteOfDay ?: 540) / 60).toString()) }
    var startMin by remember(existing) { mutableStateOf(((existing?.startMinuteOfDay ?: 540) % 60).toString().padStart(2, '0')) }
    var endHour by remember(existing) { mutableStateOf(((existing?.endMinuteOfDay ?: 600) / 60).toString()) }
    var endMin by remember(existing) { mutableStateOf(((existing?.endMinuteOfDay ?: 600) % 60).toString().padStart(2, '0')) }
    var targetMins by remember(existing) { mutableStateOf((existing?.targetMinutes ?: 30).toString()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val featureTitle = TimeManagementStrings.featureTitle(request.featureKey, language)
    val heading = if (existing == null) {
        if (isBn) "নতুন যোগ করুন — $featureTitle" else "Add — $featureTitle"
    } else {
        if (isBn) "সম্পাদনা — $featureTitle" else "Edit — $featureTitle"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(heading, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        validationError = null
                    },
                    label = {
                        Text(
                            when (request.itemType) {
                                TimeItemType.STUDY -> if (isBn) "পড়ার বিষয় / টপিক" else "Study Topic"
                                TimeItemType.WORK -> if (isBn) "কাজের নাম" else "Work Task Title"
                                TimeItemType.GOAL -> if (isBn) "লক্ষ্যের শিরোনাম" else "Goal Title"
                                TimeItemType.REMINDER -> if (isBn) "রিমাইন্ডার শিরোনাম" else "Reminder Title"
                                TimeItemType.MANUAL_SLOT -> if (isBn) "বন্ধ সময়ের নাম (যেমন: অফিস/নামাজ)" else "Schedule Label"
                                TimeItemType.ROUTINE -> if (isBn) "রুটিনের নাম (যেমন: সকালের ব্যায়াম)" else "Routine Activity"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tm_editor_title_input")
                )

                if (request.itemType == TimeItemType.STUDY || request.itemType == TimeItemType.WORK) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = {
                            Text(
                                if (request.itemType == TimeItemType.STUDY) {
                                    if (isBn) "বিষয় (Subject)" else "Subject / Course"
                                } else {
                                    if (isBn) "বিভাগ / প্রজেক্ট" else "Category / Project"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("tm_editor_subject_input")
                    )
                }

                if (request.itemType == TimeItemType.GOAL) {
                    Text(
                        text = if (isBn) "লক্ষ্যের ধরন" else "Goal Scope",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GoalScope.entries.forEach { scope ->
                            FilterChip(
                                selected = goalScope == scope,
                                onClick = { goalScope = scope },
                                label = { Text(TimeManagementStrings.goalScopeLabel(scope, language)) }
                            )
                        }
                    }
                }

                Text(
                    text = if (isBn) "শুরু ও শেষের সময় (২৪-ঘণ্টা ফরম্যাট)" else "Start & End Time (24h)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = startHour,
                        onValueChange = { startHour = it.filter(Char::isDigit).take(2) },
                        label = { Text(if (isBn) "শুরু ঘণ্টা" else "Start H") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = startMin,
                        onValueChange = { startMin = it.filter(Char::isDigit).take(2) },
                        label = { Text(if (isBn) "মিনিট" else "Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHour,
                        onValueChange = { endHour = it.filter(Char::isDigit).take(2) },
                        label = { Text(if (isBn) "শেষ ঘণ্টা" else "End H") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endMin,
                        onValueChange = { endMin = it.filter(Char::isDigit).take(2) },
                        label = { Text(if (isBn) "মিনিট" else "Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = targetMins,
                    onValueChange = { targetMins = it.filter(Char::isDigit).take(4) },
                    label = { Text(if (isBn) "লক্ষ্য সময় (মিনিট)" else "Target Duration (Minutes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tm_editor_minutes_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isBn) "ব্যক্তিগত নোট (ঐচ্ছিক)" else "Personal Notes (Optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("tm_editor_notes_input")
                )

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        validationError = if (isBn) "শিরোনাম লিখুন" else "Please enter a title"
                        return@Button
                    }
                    val sh = (startHour.toIntOrNull() ?: 9).coerceIn(0, 23)
                    val sm = (startMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val eh = (endHour.toIntOrNull() ?: 10).coerceIn(0, 23)
                    val em = (endMin.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val dur = (targetMins.toIntOrNull() ?: 30).coerceIn(1, 1440)
                    onSave(cleanTitle, notes.trim(), subject.trim(), goalScope, sh * 60 + sm, eh * 60 + em, dur)
                },
                modifier = Modifier.testTag("tm_editor_save_btn")
            ) {
                Text(if (isBn) "সংরক্ষণ করুন" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
fun TimeExportJsonDialog(
    jsonText: String,
    isBn: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isBn) "আপনার ব্যক্তিগত ডেটা এক্সপোর্ট" else "Export Personal Time Data",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (isBn) "আপনার রুটিন, লক্ষ্য, এবং ৭ দিনের লগ JSON ফরম্যাটে প্রস্তুত।"
                    else "Your personal routines, goals, and logs are ready in JSON format.",
                    style = MaterialTheme.typography.bodySmall
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = jsonText.take(1500),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "YOU DVD Personal Time Management Backup")
                        putExtra(Intent.EXTRA_TEXT, jsonText)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Export Backup"))
                    }
                },
                modifier = Modifier.testTag("tm_share_export_btn")
            ) {
                Text(if (isBn) "শেয়ার / সংরক্ষণ" else "Share / Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বন্ধ করুন" else "Close")
            }
        }
    )
}

@Composable
fun VideoPlaybackTimeBlockOverlay(
    decision: com.example.model.WatchAccessDecision,
    language: AppLanguage,
    isBn: Boolean,
    onActivateEmergencyOverride: () -> Unit,
    onOpenTimeManagement: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSchedule = decision.blockReason == com.example.model.WatchBlockReason.SCHEDULED_QUIET_HOURS
    Surface(
        color = androidx.compose.ui.graphics.Color(0xFF0E1322),
        modifier = modifier.testTag("video_playback_time_block_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Pause,
                contentDescription = null,
                tint = com.example.ui.theme.TuboxAmber,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = TimeManagementStrings.videoBlockedTitle(language, isSchedule),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = androidx.compose.ui.graphics.Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = TimeManagementStrings.videoBlockedBody(language),
                style = MaterialTheme.typography.bodyMedium,
                color = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
            )
            if (decision.dailyLimitMinutes > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isBn) {
                        "আজকের দেখা: ${TimeManagementStrings.formatDurationHms(decision.usedWatchSecondsToday, language)} / ${decision.dailyLimitMinutes} মিনিট"
                    } else {
                        "Watched today: ${TimeManagementStrings.formatDurationHms(decision.usedWatchSecondsToday, language)} / ${decision.dailyLimitMinutes} min"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = com.example.ui.theme.TuboxAmber
                )
            }
            Spacer(Modifier.height(18.dp))
            if (decision.emergencyOverrideAvailable) {
                Button(
                    onClick = onActivateEmergencyOverride,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 320.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("video_block_emergency_override_btn")
                ) {
                    Text(
                        if (isBn) "জরুরি সাময়িক ছাড় (${decision.emergencyOverrideMinutes} মি)"
                        else "Emergency Override (${decision.emergencyOverrideMinutes} min)"
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedButton(
                onClick = onOpenTimeManagement,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 320.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("video_block_open_tm_btn")
            ) {
                Text(
                    text = TimeManagementStrings.dashboardTitle(language),
                    color = androidx.compose.ui.graphics.Color.White
                )
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onBack,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("video_block_back_btn")
            ) {
                Text(
                    text = if (isBn) "ফিরে যান (হোম / সার্চ চালু আছে)" else "Go Back (Home & Search Open)",
                    color = com.example.ui.theme.TuboxLiveCyan
                )
            }
        }
    }
}

