package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.ui.theme.BrandCyanAccessible
import com.example.ui.theme.BrandElectricBlue
import com.example.ui.theme.TuboxCrimson
import com.example.ui.viewmodel.TuboxViewModel
import java.util.Locale

private val WhiteSearchColorScheme = lightColorScheme(
    primary = Color(0xFF7B1FF2),
    onPrimary = Color.White,
    secondary = BrandElectricBlue,
    onSecondary = Color.White,
    tertiary = BrandCyanAccessible,
    onTertiary = Color.White,
    background = Color.White,
    onBackground = Color(0xFF090912),
    surface = Color.White,
    onSurface = Color(0xFF090912),
    surfaceVariant = Color(0xFFEEF0FA),
    onSurfaceVariant = Color(0xFF494E6B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFCFF),
    surfaceContainer = Color(0xFFEEF0FA),
    surfaceContainerHigh = Color(0xFFE4E7F6),
    surfaceContainerHighest = Color(0xFFDADDF0),
    outlineVariant = Color(0xFFCBCFE6)
)

@Composable
fun SearchScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onBack: () -> Unit,
    onWatchVideo: (String) -> Unit,
    onOpenShorts: () -> Unit,
    onOpenShortVideo: (String) -> Unit,
    onOpenChannel: (String) -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val searchConfig by vm.searchSystemConfig.collectAsStateWithLifecycle()
    val activeSearchReq by vm.activeSearchRequest.collectAsStateWithLifecycle()
    val searchResults by vm.searchResults.collectAsStateWithLifecycle()
    val isSearching by vm.isSearching.collectAsStateWithLifecycle()
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()

    val isBn = language == AppLanguage.BENGALI
    val searchFeatureActive = config.searchEnabled && config.searchEngineEnabled && searchConfig.masterSearchEnabled
    val searchQuery = activeSearchReq.query
    val recentSearches = remember(userSettings) { userSettings.recentSearchQueries().take(12) }

    var isListeningVoice by remember { mutableStateOf(false) }
    var voiceStatusMessage by remember { mutableStateOf("") }

    val speechRecognizer = remember {
        runCatching {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else null
        }.getOrNull()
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
                vm.updateSearchRequest { it.copy(query = spoken) }
                vm.recordSearchQuery(spoken)
            }
        }
    }

    fun buildVoiceIntent(): Intent {
        val speechLocale = when (language) {
            AppLanguage.BENGALI -> "bn-BD"
            AppLanguage.ENGLISH -> Locale.getDefault().toLanguageTag()
            else -> language.code
        }
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocale)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceSearchPrompt)
        }
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListeningVoice = true
                voiceStatusMessage = if (isBn) "শুনছি... এখন বলুন" else "Listening... Speak now"
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListeningVoice = false
            }
            override fun onError(error: Int) {
                isListeningVoice = false
                if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    voiceStatusMessage = if (isBn) {
                        "ভয়েস সার্চ কাজ করেনি — আবার চেষ্টা করুন অথবা লিখে সার্চ করুন।"
                    } else {
                        "Voice search unavailable — please try again or type your query."
                    }
                } else {
                    voiceStatusMessage = if (isBn) "কোনো কথা শোনা যায়নি — আবার মাইক্রোফোন চাপুন।" else "Didn't catch that — tap mic to retry."
                }
            }
            override fun onResults(results: Bundle?) {
                isListeningVoice = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if (spoken.isNotBlank()) {
                    voiceStatusMessage = ""
                    vm.updateSearchRequest { it.copy(query = spoken) }
                    vm.recordSearchQuery(spoken)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    vm.updateSearchRequest { it.copy(query = partial) }
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun startVoiceRecognition() {
        keyboardController?.hide()
        val intent = buildVoiceIntent()
        val rec = speechRecognizer
        if (rec != null) {
            val started = runCatching { rec.startListening(intent) }
            if (started.isSuccess) {
                isListeningVoice = true
                voiceStatusMessage = if (isBn) "শুনছি... এখন বলুন" else "Listening... Speak now"
                return
            }
        }
        val launchedFallback = runCatching {
            voiceActivityFallbackLauncher.launch(intent)
        }
        if (launchedFallback.isFailure) {
            isListeningVoice = false
            voiceStatusMessage = if (isBn) {
                "এই ডিভাইসে ভয়েস সার্চ উপলব্ধ নয়।"
            } else {
                "Voice search is not supported on this device."
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecognition()
        } else {
            isListeningVoice = false
            voiceStatusMessage = if (isBn) {
                "ভয়েস সার্চের জন্য মাইক্রোফোন অনুমতি প্রয়োজন।"
            } else {
                "Microphone permission is required for voice search."
            }
        }
    }

    fun onMicClicked() {
        if (isListeningVoice) {
            runCatching { speechRecognizer?.stopListening() }
            isListeningVoice = false
            return
        }
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            startVoiceRecognition()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    BackHandler {
        runCatching { speechRecognizer?.cancel() }
        onBack()
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    MaterialTheme(colorScheme = WhiteSearchColorScheme) {
        Surface(
            color = Color.White,
            contentColor = Color(0xFF0F0F14),
            modifier = Modifier
                .fillMaxSize()
                .testTag("search_page_root")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // YouTube-Style Top Search Header Bar
                Surface(
                    color = Color.White,
                    tonalElevation = 0.dp,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                runCatching { speechRecognizer?.cancel() }
                                onBack()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("search_page_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(id = R.string.cd_back_navigation),
                                tint = Color(0xFF0F0F14)
                            )
                        }

                        // Rounded Pill Search Box: Text input on the left, Voice Mic icon on the right
                        Surface(
                            color = Color(0xFFF2F3F7),
                            shape = RoundedCornerShape(26.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isListeningVoice) TuboxCrimson else Color(0xFFE0E2EA)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = strings.searchHint,
                                            color = Color(0xFF6B7280),
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { next ->
                                            voiceStatusMessage = ""
                                            if (next.isEmpty()) {
                                                vm.clearSearch()
                                            } else {
                                                vm.updateSearchRequest { it.copy(query = next) }
                                            }
                                        },
                                        singleLine = true,
                                        enabled = searchFeatureActive,
                                        textStyle = TextStyle(
                                            color = Color(0xFF0F0F14),
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Normal
                                        ),
                                        cursorBrush = SolidColor(TuboxCrimson),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(
                                            onSearch = {
                                                if (searchQuery.isNotBlank()) {
                                                    vm.recordSearchQuery(searchQuery)
                                                    vm.updateSearchRequest { it.copy(query = searchQuery) }
                                                }
                                                keyboardController?.hide()
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(focusRequester)
                                            .testTag("search_page_input")
                                    )
                                }

                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { vm.clearSearch() },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("search_page_clear_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = if (isBn) "মুছুন" else "Clear",
                                            tint = Color(0xFF525866),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isListeningVoice) TuboxCrimson.copy(alpha = 0.14f)
                                            else Color(0xFFE6E8EE)
                                        )
                                        .clickable(enabled = searchFeatureActive) { onMicClicked() }
                                        .testTag("search_page_mic_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isListeningVoice) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                                        contentDescription = strings.voiceSearchPrompt,
                                        tint = if (isListeningVoice) TuboxCrimson else Color(0xFF0F0F14),
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Voice Listening / Error Feedback Banner
                if (isListeningVoice || voiceStatusMessage.isNotBlank()) {
                    Surface(
                        color = if (isListeningVoice) TuboxCrimson.copy(alpha = 0.08f) else Color(0xFFF3F4F8),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_voice_listening_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isListeningVoice) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                                contentDescription = null,
                                tint = if (isListeningVoice) TuboxCrimson else Color(0xFF525866),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = voiceStatusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF0F0F14),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            if (isListeningVoice) {
                                TextButton(
                                    onClick = {
                                        runCatching { speechRecognizer?.stopListening() }
                                        isListeningVoice = false
                                    },
                                    modifier = Modifier.testTag("search_voice_stop_btn")
                                ) {
                                    Text(if (isBn) "থামান" else "Stop", color = TuboxCrimson)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFFECEEF2))

                // Body: Disabled Notice, Suggestions/Recent History, or Search Results
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.White)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!searchFeatureActive) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF4F5F8)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_disabled_notice")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.SearchOff, contentDescription = null, tint = Color(0xFF525866))
                                Text(
                                    text = if (isBn) {
                                        "সার্চ ব্যবস্থা বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।"
                                    } else {
                                        "Search is currently disabled by App Owner."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF374151)
                                )
                            }
                        }
                    } else if (searchQuery.isBlank()) {
                        if (!userSettings.pauseSearchHistory && recentSearches.isNotEmpty()) {
                            Text(
                                text = if (isBn) "সাম্প্রতিক সার্চ" else "Recent searches",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF525866),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            recentSearches.forEach { histQuery ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            vm.updateSearchRequest { it.copy(query = histQuery) }
                                            vm.recordSearchQuery(histQuery)
                                            keyboardController?.hide()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                        .testTag("search_history_item_$histQuery"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = null,
                                        tint = Color(0xFF525866),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = histQuery,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color(0xFF0F0F14),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            vm.updateSearchRequest { it.copy(query = histQuery) }
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.NorthWest,
                                            contentDescription = if (isBn) "বক্সে বসান" else "Fill search box",
                                            tint = Color(0xFF525866),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp, horizontal = 16.dp)
                                    .testTag("search_empty_prompt"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFF2F3F7)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = TuboxCrimson,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Text(
                                    text = if (isBn) "YOU DVD-এ সার্চ করুন" else "Search YOU DVD",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F0F14)
                                )
                                Text(
                                    text = if (isBn) {
                                        "ভিডিও, শর্টস, চ্যানেল বা হ্যাশট্যাগ খুঁজে পেতে উপরে লিখুন অথবা ডানপাশের মাইক্রোফোনে চাপুন।"
                                    } else {
                                        "Type above or tap the microphone icon on the right to search videos, Shorts, channels, or hashtags."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF525866)
                                )
                            }
                        }
                    } else {
                        HomeSearchEnginePanel(
                            request = activeSearchReq,
                            results = searchResults,
                            isSearching = isSearching,
                            searchConfig = searchConfig,
                            isBn = isBn,
                            vm = vm,
                            onWatchVideo = { vidId ->
                                keyboardController?.hide()
                                onWatchVideo(vidId)
                            },
                            onOpenShorts = {
                                keyboardController?.hide()
                                onOpenShorts()
                            },
                            onOpenShortVideo = { vidId ->
                                keyboardController?.hide()
                                onOpenShortVideo(vidId)
                            },
                            onOpenChannel = { chId ->
                                keyboardController?.hide()
                                onOpenChannel(chId)
                            }
                        )
                    }
                }
            }
        }
    }
}
