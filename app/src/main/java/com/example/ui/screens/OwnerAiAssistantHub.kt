package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AiOwnerInstructionEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OwnerAiAssistantHub(
    vm: TuboxViewModel,
    isBn: Boolean
) {
    val context = LocalContext.current
    val aiConfig by vm.aiConfig.collectAsStateWithLifecycle()
    val aiBusy by vm.aiBusy.collectAsStateWithLifecycle()
    val instructions by vm.ownerAiInstructions.collectAsStateWithLifecycle()

    var commandText by remember { mutableStateOf("") }
    var isStandingRule by remember { mutableStateOf(false) }
    var isListeningVoice by remember { mutableStateOf(false) }
    var voiceStatusNote by remember { mutableStateOf("") }
    var editingInstruction by remember { mutableStateOf<AiOwnerInstructionEntity?>(null) }
    var editDraftText by remember { mutableStateOf("") }

    val speechRecognizer = remember {
        runCatching {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else null
        }.getOrNull()
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningVoice = true
                voiceStatusNote = if (isBn) "শুনছি... বাংলায় বলুন" else "Listening..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListeningVoice = false
            }
            override fun onError(error: Int) {
                isListeningVoice = false
                voiceStatusNote = if (isBn) "ভয়েস বোঝা যায়নি — আবার চেষ্টা করুন অথবা লিখে দিন।" else "Voice recognition error ($error)."
            }
            override fun onResults(results: Bundle?) {
                isListeningVoice = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    commandText = spoken
                    voiceStatusNote = if (isBn) "ভয়েস ইনপুট যুক্ত হয়েছে" else "Voice captured"
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun startBengaliVoiceInput() {
        val rec = speechRecognizer
        if (rec == null) {
            voiceStatusNote = if (isBn) "এই ডিভাইসে ভয়েস স্পিচ সার্ভিস পাওয়া যায়নি — অনুগ্রহ করে বাংলায় লিখুন।" else "Speech recognition unavailable on this device."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isBn) "bn-BD" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        runCatching { rec.startListening(intent) }.onFailure {
            isListeningVoice = false
            voiceStatusNote = if (isBn) "মাইক্রোফোন শুরু করা যায়নি।" else "Could not start voice input."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startBengaliVoiceInput()
        } else {
            voiceStatusNote = if (isBn) "ভয়েস নির্দেশনার জন্য মাইক্রোফোন অনুমতি প্রয়োজন।" else "Microphone permission denied."
        }
    }

    val quickExamples = listOf(
        "অ্যাপ স্ট্যাটাস দেখাও",
        "ক্লাউড ও Firestore স্ট্যাটাস দেখাও",
        "ডাটাবেজ স্ট্যাটাস দেখাও",
        "সার্চ ইনডেক্স রি-ইনডেক্স করো",
        "এরর লগ বিশ্লেষণ করো",
        "হোমপেজ প্রোমো দেখাও",
        "সব আন্তর্জাতিক পেমেন্ট বন্ধ করো",
        "বিকাশ পেমেন্ট চালু করো",
        "নতুন বিজ্ঞাপনের আবেদনগুলো দেখাও"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_ai_assistant_hub"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Required Firebase placeholder notice banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = TuboxAmber.copy(alpha = 0.12f)),
                border = BorderStroke(1.dp, TuboxAmber.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("ai_assistant_firebase_notice")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = TuboxAmber)
                    Text(
                        text = if (isBn) vm.aiGatewayNoticeBn else vm.aiGatewayNoticeEn,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. YOU DVD AI Assistant Status + Master Controls
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (aiConfig.aiAssistantActive) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    } else {
                        TuboxCrimson.copy(alpha = 0.12f)
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    if (aiConfig.aiAssistantActive) MaterialTheme.colorScheme.primary else TuboxCrimson
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "YOU DVD AI Assistant",
                            tint = if (aiConfig.aiAssistantActive) MaterialTheme.colorScheme.primary else TuboxCrimson,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "YOU DVD AI Assistant (AI সহকারী)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (aiConfig.aiAssistantActive) {
                                    if (isBn) "সক্রিয় • শুধু মালিকের অনুমতিতে কাজ করে" else "Active • Owner-authorized only"
                                } else {
                                    if (isBn) "সাময়িকভাবে বন্ধ (Paused)" else "Paused by Owner"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (aiConfig.aiAssistantActive) TuboxEmerald else TuboxCrimson
                            )
                        }
                        if (aiBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                vm.ownerUpdateAiConfig(aiConfig.copy(aiAssistantActive = !aiConfig.aiAssistantActive))
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (aiConfig.aiAssistantActive) TuboxCrimson else TuboxEmerald,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_assistant_master_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (aiConfig.aiAssistantActive) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (aiConfig.aiAssistantActive) {
                                    if (isBn) "AI সাময়িক বন্ধ" else "Pause AI"
                                } else {
                                    if (isBn) "AI চালু করুন" else "Resume AI"
                                }
                            )
                        }

                        FilledTonalButton(
                            onClick = { vm.recoverIncompleteOwnerAiInstructions() },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_assistant_recover_btn")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "কাজ পুনরুদ্ধার" else "Recover Tasks")
                        }
                    }
                }
            }
        }

        // 3. Command Composer: Bengali Text + Voice Mic + Send
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isBn) "বাংলায় লিখে বা মুখে নির্দেশ দিন" else "Write or Speak Instruction",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickExamples) { sample ->
                            SuggestionChip(
                                onClick = { commandText = sample },
                                label = { Text(sample, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        label = { Text(if (isBn) "আপনার নির্দেশনা লিখুন..." else "Type instruction...") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_assistant_input")
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "স্থায়ী নির্দেশনা হিসেবে সংরক্ষণ (Standing Rule)" else "Save as Standing Rule",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (isBn) "রিস্টার্ট বা সংযোগ ফিরে এলেও অনুমোদিত নিয়ম সক্রিয় থাকে" else "Remains active across restarts",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isStandingRule,
                            onCheckedChange = { isStandingRule = it },
                            modifier = Modifier.testTag("ai_assistant_standing_switch")
                        )
                    }

                    if (voiceStatusNote.isNotBlank()) {
                        Text(
                            text = voiceStatusNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isListeningVoice) TuboxEmerald else MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalIconButton(
                            onClick = {
                                if (isListeningVoice) {
                                    runCatching { speechRecognizer?.stopListening() }
                                    isListeningVoice = false
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startBengaliVoiceInput()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("ai_assistant_voice_btn")
                        ) {
                            Icon(
                                imageVector = if (isListeningVoice) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = if (isBn) "ভয়েস নির্দেশনা" else "Voice Input",
                                tint = if (isListeningVoice) TuboxCrimson else MaterialTheme.colorScheme.primary
                            )
                        }

                        Button(
                            onClick = {
                                val prompt = commandText.trim()
                                if (prompt.isNotBlank()) {
                                    vm.submitOwnerAiAssistantInstruction(
                                        instructionText = prompt,
                                        isStandingRule = isStandingRule,
                                        onDone = { commandText = "" }
                                    )
                                }
                            },
                            enabled = commandText.isNotBlank() && !aiBusy,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("ai_assistant_send_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "নির্দেশনা পাঠান" else "Send Instruction")
                        }
                    }
                }
            }
        }

        // 4. Instructions, Responses & History
        item {
            Text(
                text = if (isBn) "নির্দেশনা, উত্তর ও কাজের ইতিহাস (${instructions.size})" else "Instructions & History (${instructions.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (instructions.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Text(
                        text = if (isBn) {
                            "এখনো কোনো নির্দেশনা দেওয়া হয়নি। উপরের বক্সে বাংলায় লিখে বা মাইক্রোফোনে বলে প্রথম নির্দেশনা দিন।"
                        } else {
                            "No instructions yet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(instructions, key = { it.id }) { inst ->
                OwnerAiInstructionCard(
                    inst = inst,
                    isBn = isBn,
                    onApprove = { vm.approveOwnerAiAssistantInstruction(inst.id) },
                    onEdit = {
                        editingInstruction = inst
                        editDraftText = inst.instructionText
                    },
                    onTogglePause = {
                        if (inst.status == "PAUSED") vm.resumeOwnerAiAssistantInstruction(inst.id)
                        else vm.pauseOwnerAiAssistantInstruction(inst.id)
                    },
                    onCancel = { vm.cancelOwnerAiAssistantInstruction(inst.id) }
                )
            }
        }
    }

    editingInstruction?.let { target ->
        AlertDialog(
            onDismissRequest = { editingInstruction = null },
            title = { Text(if (isBn) "পূর্বের নির্দেশনা সংশোধন" else "Edit Instruction") },
            text = {
                OutlinedTextField(
                    value = editDraftText,
                    onValueChange = { editDraftText = it },
                    label = { Text(if (isBn) "সংশোধিত নির্দেশনা" else "Updated instruction") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("ai_edit_dialog_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.editOwnerAiAssistantInstruction(target.id, editDraftText)
                        editingInstruction = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(if (isBn) "সংরক্ষণ করুন" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingInstruction = null }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun OwnerAiInstructionCard(
    inst: AiOwnerInstructionEntity,
    isBn: Boolean,
    onApprove: () -> Unit,
    onEdit: () -> Unit,
    onTogglePause: () -> Unit,
    onCancel: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
    val statusColor = when (inst.status) {
        "COMPLETED", "ACTIVE_STANDING" -> TuboxEmerald
        "PENDING_OWNER_APPROVAL", "NEEDS_CLARIFICATION" -> TuboxAmber
        "PAUSED", "CANCELLED", "FAILED" -> TuboxCrimson
        else -> MaterialTheme.colorScheme.primary
    }
    val statusLabel = when (inst.status) {
        "PENDING_OWNER_APPROVAL" -> if (isBn) "অনুমোদন অপেক্ষমাণ" else "Pending Approval"
        "ACTIVE_STANDING" -> if (isBn) "সক্রিয় স্থায়ী নির্দেশ" else "Active Standing Rule"
        "COMPLETED" -> if (isBn) "সম্পন্ন" else "Completed"
        "PAUSED" -> if (isBn) "বিরতিতে (Paused)" else "Paused"
        "CANCELLED" -> if (isBn) "বাতিল" else "Cancelled"
        "NEEDS_CLARIFICATION" -> if (isBn) "প্রশ্ন / ব্যাখ্যা প্রয়োজন" else "Clarification Needed"
        else -> inst.status
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("ai_instruction_card_${inst.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusLabel,
                    color = statusColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = fmt.format(Date(inst.updatedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "🗣️ ${inst.instructionText}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (inst.aiResponseText.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = inst.aiResponseText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (inst.executionReport.isNotBlank()) {
                Text(
                    text = "📋 ${inst.executionReport}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (inst.status != "CANCELLED") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (inst.status == "PENDING_OWNER_APPROVAL") {
                        item {
                            Button(
                                onClick = onApprove,
                                colors = ButtonDefaults.buttonColors(containerColor = TuboxEmerald, contentColor = Color.White),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_inst_approve_${inst.id}")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "অনুমোদন দিন" else "Approve")
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onEdit,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_inst_edit_${inst.id}")
                        ) {
                            Text(if (isBn) "সংশোধন" else "Edit")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onTogglePause,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_inst_pause_resume_${inst.id}")
                        ) {
                            Text(
                                if (inst.status == "PAUSED") (if (isBn) "চালু করুন" else "Resume")
                                else (if (isBn) "বিরতি" else "Pause")
                            )
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_inst_cancel_${inst.id}")
                        ) {
                            Text(if (isBn) "বাতিল" else "Cancel", color = TuboxCrimson)
                        }
                    }
                }
            }
        }
    }
}
