package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.core.content.ContextCompat
import com.example.data.local.NewsPromotionEntity
import com.example.data.local.PlatformConfigEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NewsCategoryPreset(
    val code: String,
    val labelBn: String,
    val labelEn: String
)

enum class NewsVoiceTarget {
    TITLE,
    DETAILS
}

val newsCategoryPresets = listOf(
    NewsCategoryPreset("NATIONAL_DAY", "জাতীয় ও আন্তর্জাতিক দিবস", "National / Int'l Day"),
    NewsCategoryPreset("INTERNATIONAL_NEWS", "আন্তর্জাতিক সংবাদ", "International News"),
    NewsCategoryPreset("COMPANY_NOTICE", "কোম্পানির ঘোষণা", "Company Announcement"),
    NewsCategoryPreset("INSTITUTION_NOTICE", "প্রতিষ্ঠানের নোটিশ", "Institution Notice"),
    NewsCategoryPreset("SPECIAL_EVENT", "বিশেষ অনুষ্ঠান", "Special Event"),
    NewsCategoryPreset("IMPORTANT_NOTICE", "গুরুত্বপূর্ণ বিজ্ঞপ্তি", "Important Notice")
)

fun resolveNewsVoiceLocaleTag(selectedLangCode: String): String {
    return if (selectedLangCode.equals("bn", ignoreCase = true)) "bn-BD" else "en-US"
}

fun buildNewsSpeechIntent(
    speechLocaleTag: String,
    promptText: String
): Intent {
    return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocaleTag)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, speechLocaleTag)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(RecognizerIntent.EXTRA_PROMPT, promptText)
    }
}

fun appendVoiceTranscript(existing: String, spoken: String): String {
    val cleanSpoken = spoken.trim()
    if (cleanSpoken.isEmpty()) return existing
    val cleanExisting = existing.trimEnd()
    return if (cleanExisting.isEmpty()) cleanSpoken else "$cleanExisting $cleanSpoken"
}

@Composable
fun OwnerNewsPromotionSection(
    vm: TuboxViewModel,
    config: PlatformConfigEntity,
    newsList: List<NewsPromotionEntity>,
    isBn: Boolean
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var editingNewsId by remember { mutableStateOf<String?>(null) }
    var titleInput by remember { mutableStateOf("") }
    var detailsInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("IMPORTANT_NOTICE") }
    var itemEnabledOnSave by remember { mutableStateOf(true) }

    var voiceLangCode by remember { mutableStateOf(if (isBn) "bn" else "en") }
    var activeVoiceTarget by remember { mutableStateOf(NewsVoiceTarget.TITLE) }
    var isListeningVoice by remember { mutableStateOf(false) }
    var voiceStatusMessage by remember { mutableStateOf("") }
    var baseTitleBeforeSpeech by remember { mutableStateOf("") }
    var baseDetailsBeforeSpeech by remember { mutableStateOf("") }

    val speechRecognizer = remember {
        runCatching {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else null
        }.getOrNull()
    }

    fun applyFinalSpokenText(spoken: String) {
        if (spoken.isBlank()) return
        when (activeVoiceTarget) {
            NewsVoiceTarget.TITLE -> {
                titleInput = appendVoiceTranscript(baseTitleBeforeSpeech, spoken).take(220)
            }
            NewsVoiceTarget.DETAILS -> {
                detailsInput = appendVoiceTranscript(baseDetailsBeforeSpeech, spoken).take(3000)
            }
        }
    }

    val voiceActivityFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListeningVoice = false
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                voiceStatusMessage = ""
                applyFinalSpokenText(spoken)
            }
        }
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningVoice = true
                voiceStatusMessage = if (voiceLangCode == "bn") {
                    "মাইক্রোফোন চালু — বাংলায় বলুন..."
                } else {
                    "Microphone active — speak in English..."
                }
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListeningVoice = false
            }

            override fun onError(error: Int) {
                isListeningVoice = false
                voiceStatusMessage = if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    if (isBn) "কোনো কথা শনাক্ত হয়নি — আবার মাইক্রোফোন চাপুন বা টাইপ করুন।"
                    else "No speech recognized — tap mic to retry or type manually."
                } else {
                    if (isBn) "এই ডিভাইসে সরাসরি ভয়েস সার্ভিস চালু হয়নি — টাইপ করে এডিট করুন।"
                    else "Speech service unavailable on this device — please type manually."
                }
            }

            override fun onResults(results: Bundle?) {
                isListeningVoice = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if (spoken.isNotBlank()) {
                    voiceStatusMessage = if (isBn) "ভয়েস লেখা সম্পন্ন — প্রয়োজনে এডিট করে Publish করুন।"
                    else "Voice transcription ready — edit if needed and Publish."
                    applyFinalSpokenText(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    applyFinalSpokenText(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun startVoiceCapture() {
        baseTitleBeforeSpeech = titleInput
        baseDetailsBeforeSpeech = detailsInput
        val localeTag = resolveNewsVoiceLocaleTag(voiceLangCode)
        val prompt = if (voiceLangCode == "bn") {
            "নিউজ বলুন (বাংলা)"
        } else {
            "Speak news headline or details (English)"
        }
        val intent = buildNewsSpeechIntent(localeTag, prompt)
        val rec = speechRecognizer
        if (rec != null) {
            val started = runCatching { rec.startListening(intent) }
            if (started.isSuccess) {
                isListeningVoice = true
                voiceStatusMessage = if (voiceLangCode == "bn") {
                    "শুনছি... বাংলায় বলুন"
                } else {
                    "Listening... Speak in English"
                }
                return
            }
        }
        val fallback = runCatching { voiceActivityFallbackLauncher.launch(intent) }
        if (fallback.isFailure) {
            isListeningVoice = false
            voiceStatusMessage = if (isBn) {
                "এই ডিভাইস বা এমুলেটরে ভয়েস রেকগনিশন সার্ভিস উপলব্ধ নয়।"
            } else {
                "Voice recognition service is not available on this device/emulator."
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            isListeningVoice = false
            voiceStatusMessage = if (isBn) {
                "ভয়েস টাইপিংয়ের জন্য মাইক্রোফোন (RECORD_AUDIO) অনুমতি প্রয়োজন।"
            } else {
                "Microphone permission (RECORD_AUDIO) is required for voice typing."
            }
        }
    }

    fun onTriggerVoiceFor(target: NewsVoiceTarget) {
        if (isListeningVoice && activeVoiceTarget == target) {
            runCatching { speechRecognizer?.stopListening() }
            isListeningVoice = false
            voiceStatusMessage = ""
            return
        }
        activeVoiceTarget = target
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            startVoiceCapture()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val draftPreviewItem = remember(titleInput, detailsInput, selectedCategory, itemEnabledOnSave, newsList) {
        val trimmedTitle = titleInput.trim()
        if (trimmedTitle.isNotEmpty()) {
            listOf(
                NewsPromotionEntity(
                    id = editingNewsId ?: "preview_draft",
                    title = trimmedTitle,
                    details = detailsInput.trim(),
                    category = selectedCategory,
                    isEnabled = true
                )
            )
        } else {
            newsList.filter { it.isEnabled }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_news_promotion_section"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header + Master ON/OFF Control
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                border = BorderStroke(1.dp, OwnerBorderBlue),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = OwnerPurpleNeon.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Newspaper,
                                contentDescription = null,
                                tint = OwnerCyanNeon,
                                modifier = Modifier.padding(10.dp).size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "News Promotion",
                                color = OwnerTextPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = if (isBn) {
                                    "শুধুমাত্র Owner প্যানেল থেকে হোম পেজের দিন-তারিখ বক্সে নিউজ প্রচার ও নিয়ন্ত্রণ করুন।"
                                } else {
                                    "Owner-only News Promotion displayed inside the Home Day & Date box."
                                },
                                color = OwnerTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Surface(
                        color = OwnerNavyCardInner,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (config.newsPromotionEnabled) OwnerGreenActive.copy(alpha = 0.55f) else OwnerRedOff.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "হোম পেজে News Promotion প্রদর্শন" else "Show News on Home Day & Date Box",
                                    color = OwnerTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = if (config.newsPromotionEnabled) {
                                        if (isBn) "চালু: ডানদিকে ব্রেকিং শিরোনাম ডান→বাম চলবে" else "ON: Headline scrolls right-to-left beside Day & Date"
                                    } else {
                                        if (isBn) "বন্ধ: শুধু দিন ও তারিখ চালু থাকবে" else "OFF: Only news stops; Day & Date keeps running"
                                    },
                                    color = if (config.newsPromotionEnabled) OwnerGreenActive else OwnerTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = config.newsPromotionEnabled,
                                onCheckedChange = { vm.ownerToggleNewsPromotionMaster(it) },
                                modifier = Modifier.testTag("owner_news_master_switch")
                            )
                        }
                    }

                    if (!config.newsPromotionEnabled) {
                        Surface(
                            color = OwnerRedOff.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, OwnerRedOff.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = OwnerRedOff, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (isBn) "News Promotion বর্তমানে বন্ধ — হোম পেজে দেখাতে চালু করুন।" else "News Promotion is OFF — turn it ON to show news on Home.",
                                    color = OwnerTextPrimary,
                                    fontSize = 11.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { vm.ownerToggleNewsPromotionMaster(true) },
                                    modifier = Modifier.testTag("owner_news_quick_enable_btn")
                                ) {
                                    Text(if (isBn) "চালু করুন" else "Turn ON", color = OwnerCyanNeon, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Live Preview of Combined Home Day & Date + News Box
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                border = BorderStroke(1.dp, OwnerPurpleNeon.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isBn) "হোম পেজ লাইভ প্রিভিউ (Preview)" else "Home Box Live Preview",
                        color = OwnerCyanNeon,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    HomeDayDateBanner(
                        config = config.copy(homeDateBannerEnabled = true),
                        isBn = isBn,
                        newsItems = draftPreviewItem,
                        modifier = Modifier.testTag("owner_news_preview_banner")
                    )
                }
            }
        }

        // 3. Composer + Voice-to-Text + Category Presets
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                border = BorderStroke(1.dp, OwnerBorderBlue),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (editingNewsId != null) {
                            if (isBn) "নিউজ এডিট করুন" else "Edit News Item"
                        } else {
                            if (isBn) "নতুন নিউজ তৈরি করুন" else "Compose New Promotion News"
                        },
                        color = OwnerTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )

                    // Category Quick Chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(newsCategoryPresets, key = { it.code }) { preset ->
                            FilterChip(
                                selected = selectedCategory == preset.code,
                                onClick = { selectedCategory = preset.code },
                                label = {
                                    Text(
                                        text = if (isBn) preset.labelBn else preset.labelEn,
                                        fontSize = 11.sp
                                    )
                                },
                                modifier = Modifier.testTag("owner_news_cat_${preset.code}")
                            )
                        }
                    }

                    // Voice Language Selector (Bangla / English)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RecordVoiceOver,
                            contentDescription = null,
                            tint = OwnerCyanNeon,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isBn) "ভয়েস ভাষা:" else "Voice Language:",
                            color = OwnerTextMuted,
                            fontSize = 12.sp
                        )
                        FilterChip(
                            selected = voiceLangCode == "bn",
                            onClick = { voiceLangCode = "bn" },
                            label = { Text("বাংলা (bn-BD)", fontSize = 11.sp) },
                            modifier = Modifier.testTag("owner_news_voice_lang_bn")
                        )
                        FilterChip(
                            selected = voiceLangCode == "en",
                            onClick = { voiceLangCode = "en" },
                            label = { Text("English (en-US)", fontSize = 11.sp) },
                            modifier = Modifier.testTag("owner_news_voice_lang_en")
                        )
                    }

                    if (voiceStatusMessage.isNotBlank() || isListeningVoice) {
                        Surface(
                            color = if (isListeningVoice) OwnerPurpleNeon.copy(alpha = 0.25f) else OwnerNavyCardInner,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isListeningVoice) OwnerCyanNeon else OwnerBorderBlue),
                            modifier = Modifier.testTag("owner_news_voice_status")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isListeningVoice) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                                    contentDescription = null,
                                    tint = if (isListeningVoice) OwnerCyanNeon else OwnerTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = voiceStatusMessage,
                                    color = OwnerTextPrimary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isListeningVoice) {
                                    TextButton(onClick = {
                                        runCatching { speechRecognizer?.stopListening() }
                                        isListeningVoice = false
                                    }) {
                                        Text(if (isBn) "থামান" else "Stop", color = OwnerRedOff)
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it.take(220) },
                        label = { Text(if (isBn) "নিউজের শিরোনাম (Headline)" else "News Headline") },
                        placeholder = {
                            Text(
                                if (isBn) "উদা: ১৬ ডিসেম্বর মহান বিজয় দিবস • বিশেষ অনুষ্ঠান"
                                else "e.g. Global Summit 2026 • Breaking Announcement"
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { onTriggerVoiceFor(NewsVoiceTarget.TITLE) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("owner_news_title_mic_btn")
                            ) {
                                Icon(
                                    imageVector = if (isListeningVoice && activeVoiceTarget == NewsVoiceTarget.TITLE) {
                                        Icons.Filled.StopCircle
                                    } else {
                                        Icons.Filled.Mic
                                    },
                                    contentDescription = if (isBn) "ভয়েস দিয়ে শিরোনাম লিখুন" else "Dictate news headline",
                                    tint = if (isListeningVoice && activeVoiceTarget == NewsVoiceTarget.TITLE) OwnerRedOff else OwnerCyanNeon
                                )
                            }
                        },
                        minLines = 1,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_news_title_input")
                    )

                    OutlinedTextField(
                        value = detailsInput,
                        onValueChange = { detailsInput = it.take(3000) },
                        label = { Text(if (isBn) "বিস্তারিত তথ্য (Details)" else "Full Details") },
                        placeholder = {
                            Text(
                                if (isBn) "টাইপ করুন অথবা ডানের মাইক্রোফোনে বলে লিখুন..."
                                else "Type details or tap the microphone to dictate..."
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { onTriggerVoiceFor(NewsVoiceTarget.DETAILS) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("owner_news_details_mic_btn")
                            ) {
                                Icon(
                                    imageVector = if (isListeningVoice && activeVoiceTarget == NewsVoiceTarget.DETAILS) {
                                        Icons.Filled.StopCircle
                                    } else {
                                        Icons.Filled.Mic
                                    },
                                    contentDescription = if (isBn) "ভয়েস দিয়ে বিস্তারিত লিখুন" else "Dictate news details",
                                    tint = if (isListeningVoice && activeVoiceTarget == NewsVoiceTarget.DETAILS) OwnerRedOff else OwnerCyanNeon
                                )
                            }
                        },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_news_details_input")
                    )
                }
            }
        }

        // 3b. Enable & Publish / Clear Action Bar
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                border = BorderStroke(1.dp, OwnerBorderBlue),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isBn) "প্রকাশের সাথে সাথে চালু রাখুন" else "Enable immediately on Publish",
                            color = OwnerTextPrimary,
                            fontSize = 13.sp
                        )
                        Switch(
                            checked = itemEnabledOnSave,
                            onCheckedChange = { itemEnabledOnSave = it },
                            modifier = Modifier.testTag("owner_news_item_enabled_input_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                vm.ownerSaveNewsPromotion(
                                    newsId = editingNewsId,
                                    title = titleInput,
                                    details = detailsInput,
                                    category = selectedCategory,
                                    isEnabled = itemEnabledOnSave,
                                    onDone = {
                                        editingNewsId = null
                                        titleInput = ""
                                        detailsInput = ""
                                        itemEnabledOnSave = true
                                    }
                                )
                            },
                            enabled = titleInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OwnerCyanNeon,
                                contentColor = Color(0xFF001424)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("owner_news_publish_btn")
                        ) {
                            Icon(
                                imageVector = if (editingNewsId != null) Icons.Filled.Save else Icons.Filled.Publish,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (editingNewsId != null) {
                                    if (isBn) "আপডেট ও প্রকাশ করুন" else "Update & Publish"
                                } else {
                                    if (isBn) "প্রকাশ করুন (Publish)" else "Publish News"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                editingNewsId = null
                                titleInput = ""
                                detailsInput = ""
                                itemEnabledOnSave = true
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("owner_news_clear_btn")
                        ) {
                            Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBn) "বাতিল" else "Clear")
                        }
                    }
                }
            }
        }

        // 4. Published News List (Edit / Delete / Individual ON-OFF)
        item {
            Text(
                text = if (isBn) "প্রকাশিত নিউজ তালিকা (${newsList.size})" else "Published News Items (${newsList.size})",
                color = OwnerTextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (newsList.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                    border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = OwnerTextMuted)
                        Text(
                            text = if (isBn) "এখনও কোনো নিউজ প্রকাশ করা হয়নি। উপরের ফর্ম বা মাইক্রোফোন ব্যবহার করে প্রথম নিউজ প্রকাশ করুন।"
                            else "No news published yet. Compose or dictate your first news item above.",
                            color = OwnerTextMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        } else {
            items(newsList, key = { it.id }) { item ->
                val catLabel = newsCategoryPresets.firstOrNull { it.code == item.category }?.let {
                    if (isBn) it.labelBn else it.labelEn
                } ?: item.category
                val timeStr = remember(item.updatedAtMs) {
                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(item.updatedAtMs))
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = OwnerNavyCard),
                    border = BorderStroke(
                        1.dp,
                        if (item.isEnabled) OwnerGreenActive.copy(alpha = 0.5f) else OwnerBorderBlue.copy(alpha = 0.55f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_news_card_${item.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = OwnerPurpleNeon.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = catLabel,
                                    color = OwnerCyanNeon,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            Switch(
                                checked = item.isEnabled,
                                onCheckedChange = { vm.ownerToggleNewsItemEnabled(item.id, it) },
                                modifier = Modifier.testTag("owner_news_item_switch_${item.id}")
                            )
                        }

                        Text(
                            text = item.title,
                            color = OwnerTextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        if (item.details.isNotBlank()) {
                            Text(
                                text = item.details,
                                color = OwnerTextMuted,
                                fontSize = 12.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = timeStr,
                            color = OwnerTextMuted.copy(alpha = 0.78f),
                            fontSize = 10.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    editingNewsId = item.id
                                    titleInput = item.title
                                    detailsInput = item.details
                                    selectedCategory = item.category
                                    itemEnabledOnSave = item.isEnabled
                                    coroutineScope.launch { listState.animateScrollToItem(2) }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("owner_news_edit_${item.id}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "এডিট" else "Edit", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (editingNewsId == item.id) {
                                        editingNewsId = null
                                        titleInput = ""
                                        detailsInput = ""
                                    }
                                    vm.ownerDeleteNewsPromotion(item.id)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = OwnerRedOff),
                                border = BorderStroke(1.dp, OwnerRedOff.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("owner_news_delete_${item.id}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "ডিলিট" else "Delete", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
