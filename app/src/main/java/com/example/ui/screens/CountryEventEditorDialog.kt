package com.example.ui.screens

import android.app.DatePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.animation.CountryAnimationResolver
import com.example.animation.CountryEventMediaType
import com.example.animation.CountryFestivalCatalog
import com.example.animation.SupportedCountryCatalog
import com.example.data.local.CountryAnimationEventEntity
import com.example.media.MediaAssetStorageHelper
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@Composable
fun CountryEventEditorDialog(
    initialEvent: CountryAnimationEventEntity?,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        eventId: String?,
        countryCode: String,
        eventName: String,
        mediaUri: String,
        mediaType: String,
        startAtMs: Long,
        endAtMs: Long,
        isEnabled: Boolean,
        allowOtherCountries: Boolean,
        eventLogoUri: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = remember { System.currentTimeMillis() }

    val initialStartPair = remember(initialEvent) {
        CountryAnimationResolver.formatDateTimeInput(initialEvent?.startAtMs ?: now)
    }
    val initialEndPair = remember(initialEvent) {
        CountryAnimationResolver.formatDateTimeInput(initialEvent?.endAtMs ?: (now + 3L * 86_400_000L))
    }

    var selectedCountryCode by remember(initialEvent) {
        mutableStateOf(initialEvent?.countryCode ?: "BD")
    }
    var eventName by remember(initialEvent) {
        mutableStateOf(initialEvent?.eventName ?: "")
    }
    var mediaUri by remember(initialEvent) {
        mutableStateOf(initialEvent?.mediaUri ?: "")
    }
    var mediaType by remember(initialEvent) {
        mutableStateOf(initialEvent?.mediaType ?: CountryEventMediaType.IMAGE.code)
    }
    var eventLogoUri by remember(initialEvent) {
        mutableStateOf(initialEvent?.eventLogoUri ?: "")
    }
    var startDateText by remember(initialEvent) { mutableStateOf(initialStartPair.first) }
    var startTimeText by remember(initialEvent) { mutableStateOf("00:00") }
    var endDateText by remember(initialEvent) { mutableStateOf(initialEndPair.first) }
    var endTimeText by remember(initialEvent) { mutableStateOf("23:59") }
    var isEnabled by remember(initialEvent) { mutableStateOf(initialEvent?.isEnabled ?: true) }
    var allowOtherCountries by remember(initialEvent) { mutableStateOf(initialEvent?.allowOtherCountries ?: false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var isPickingFile by remember { mutableStateOf(false) }
    var isPickingLogo by remember { mutableStateOf(false) }

    LaunchedEffect(initialEvent) {
        if (initialEvent != null) {
            startTimeText = initialStartPair.second
            endTimeText = initialEndPair.second
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            isPickingFile = true
            validationError = null
            scope.launch {
                MediaAssetStorageHelper.persistCountryAnimationAsset(context, pickedUri)
                    .onSuccess { asset ->
                        mediaUri = asset.localUri
                        mediaType = asset.mediaType.code
                    }
                    .onFailure { err ->
                        validationError = err.message ?: if (isBn) "ফাইল আপলোড ব্যর্থ হয়েছে" else "Failed to load selected file"
                    }
                isPickingFile = false
            }
        }
    }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            isPickingLogo = true
            validationError = null
            scope.launch {
                MediaAssetStorageHelper.persistLogoAsset(context, pickedUri)
                    .onSuccess { asset ->
                        eventLogoUri = asset.localUri
                    }
                    .onFailure { err ->
                        validationError = err.message ?: if (isBn) "লোগো আপলোড ব্যর্থ হয়েছে" else "Failed to load festival logo"
                    }
                isPickingLogo = false
            }
        }
    }

    fun openCalendarPicker(isStart: Boolean) {
        val currentText = if (isStart) startDateText else endDateText
        val cal = Calendar.getInstance()
        val parts = currentText.split("-")
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()
            if (y != null && m != null && d != null) {
                cal.set(y, m - 1, d)
            }
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val formatted = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                if (isStart) startDateText = formatted else endDateText = formatted
                validationError = null
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 520.dp),
        containerColor = OwnerNavyCard,
        titleContentColor = OwnerTextPrimary,
        textContentColor = OwnerTextPrimary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Public, contentDescription = null, tint = OwnerCyanNeon)
                Text(
                    text = if (initialEvent == null) {
                        if (isBn) "নতুন দেশভিত্তিক অ্যানিমেশন যোগ করুন" else "Add Country Animation Event"
                    } else {
                        if (isBn) "দেশভিত্তিক অ্যানিমেশন সম্পাদনা" else "Edit Country Animation Event"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isBn) "দ্রুত উৎসব টেমপ্লেট:" else "Quick Festival Templates:",
                    color = OwnerTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CountryFestivalCatalog.presets) { preset ->
                        val country = SupportedCountryCatalog.findByCode(preset.countryCode)
                        SuggestionChip(
                            onClick = {
                                selectedCountryCode = preset.countryCode
                                eventName = if (isBn) preset.eventNameBn else preset.eventNameEn
                                val startNow = System.currentTimeMillis()
                                val endAt = startNow + preset.defaultDaysSpan * 86_400_000L
                                startDateText = CountryAnimationResolver.formatDateTimeInput(startNow).first
                                endDateText = CountryAnimationResolver.formatDateTimeInput(endAt).first
                                validationError = null
                            },
                            label = {
                                Text(
                                    "${country.flagEmoji} ${if (isBn) preset.eventNameBn else preset.eventNameEn}",
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }

                Text(
                    text = if (isBn) "দেশ নির্বাচন করুন" else "Select Country",
                    color = OwnerTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SupportedCountryCatalog.countries) { spec ->
                        val selected = selectedCountryCode.equals(spec.code, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCountryCode = spec.code; validationError = null },
                            label = { Text("${spec.flagEmoji} ${spec.displayName(isBn)}", fontSize = 11.sp) },
                            modifier = Modifier.testTag("country_chip_${spec.code}")
                        )
                    }
                }

                OutlinedTextField(
                    value = eventName,
                    onValueChange = { eventName = it; validationError = null },
                    label = { Text(if (isBn) "বিশেষ দিন / ইভেন্টের নাম" else "Special Day / Event Name") },
                    placeholder = { Text(if (isBn) "যেমন: ঈদুল ফিতর, স্বাধীনতা দিবস" else "e.g. Eid-ul-Fitr, Independence Day") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("country_event_name_input")
                )

                Surface(
                    color = OwnerNavyCardInner,
                    border = BorderStroke(1.dp, OwnerBorderBlue),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isBn) "অ্যানিমেশন ফাইল (JPG, PNG, GIF, MP4)" else "Animation File (JPG, PNG, GIF, MP4)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = OwnerTextPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp, 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BrandDeepBlack),
                                contentAlignment = Alignment.Center
                            ) {
                                if (mediaUri.isNotBlank()) {
                                    AsyncImage(
                                        model = mediaUri,
                                        contentDescription = eventName,
                                        placeholder = painterResource(id = R.drawable.youdvd_logo),
                                        error = painterResource(id = R.drawable.youdvd_logo),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Filled.Movie, contentDescription = null, tint = OwnerCyanNeon)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(
                                    onClick = {
                                        mediaPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    enabled = !isPickingFile,
                                    colors = ButtonDefaults.buttonColors(containerColor = OwnerPurpleNeon, contentColor = Color.White),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("country_event_pick_media_btn")
                                ) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isPickingFile) {
                                            if (isBn) "প্রস্তুত হচ্ছে..." else "Loading..."
                                        } else {
                                            if (isBn) "ফাইল আপলোড" else "Upload File"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    CountryEventMediaType.entries.forEach { t ->
                                        FilterChip(
                                            selected = mediaType == t.code,
                                            onClick = { mediaType = t.code },
                                            label = { Text(t.badgeLabel, fontSize = 10.sp) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Optional Festival Brand Logo Override
                Surface(
                    color = OwnerNavyCardInner,
                    border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BrandDeepBlack),
                                contentAlignment = Alignment.Center
                            ) {
                                if (eventLogoUri.isNotBlank()) {
                                    AsyncImage(
                                        model = eventLogoUri,
                                        contentDescription = if (isBn) "ইভেন্ট লোগো" else "Festival logo",
                                        placeholder = painterResource(id = R.drawable.youdvd_logo),
                                        error = painterResource(id = R.drawable.youdvd_logo),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = OwnerGoldCrown, modifier = Modifier.size(22.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) "উৎসব লোগো (ঐচ্ছিক)" else "Festival Logo (Optional)",
                                    color = OwnerTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = if (isBn) "সময় শেষ হলে স্বয়ংক্রিয়ভাবে সাধারণ লোগো ফিরে আসবে।" else "Auto-reverts to regular logo when festival ends.",
                                    color = OwnerTextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    logoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isPickingLogo,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("country_event_pick_logo_btn")
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (eventLogoUri.isBlank()) {
                                        if (isBn) "উৎসব লোগো আপলোড" else "Upload Festival Logo"
                                    } else {
                                        if (isBn) "উৎসব লোগো বদলান" else "Change Festival Logo"
                                    },
                                    fontSize = 11.sp
                                )
                            }
                            if (eventLogoUri.isNotBlank()) {
                                IconButton(
                                    onClick = { eventLogoUri = "" },
                                    modifier = Modifier.size(48.dp).testTag("country_event_clear_logo_btn")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = if (isBn) "লোগো সরান" else "Clear logo", tint = OwnerRedOff, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Start Date & Time
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = startDateText,
                        onValueChange = { startDateText = it; validationError = null },
                        label = { Text(if (isBn) "শুরুর তারিখ" else "Start Date") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { openCalendarPicker(isStart = true) }) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = "Pick Start Date", tint = OwnerCyanNeon, modifier = Modifier.size(18.dp))
                            }
                        },
                        modifier = Modifier.weight(1.35f).testTag("country_event_start_date_input")
                    )
                    OutlinedTextField(
                        value = startTimeText,
                        onValueChange = { startTimeText = it; validationError = null },
                        label = { Text(if (isBn) "সময়" else "Time") },
                        placeholder = { Text("00:00") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f).testTag("country_event_start_time_input")
                    )
                }

                // End Date & Time
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = endDateText,
                        onValueChange = { endDateText = it; validationError = null },
                        label = { Text(if (isBn) "শেষ তারিখ" else "End Date") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = { openCalendarPicker(isStart = false) }) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = "Pick End Date", tint = OwnerCyanNeon, modifier = Modifier.size(18.dp))
                            }
                        },
                        modifier = Modifier.weight(1.35f).testTag("country_event_end_date_input")
                    )
                    OutlinedTextField(
                        value = endTimeText,
                        onValueChange = { endTimeText = it; validationError = null },
                        label = { Text(if (isBn) "সময়" else "Time") },
                        placeholder = { Text("23:59") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f).testTag("country_event_end_time_input")
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isBn) "ইভেন্ট চালু রাখুন" else "Enable Country Event",
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { isEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = OwnerGreenActive)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "অন্য দেশেও দেখানোর অনুমতি" else "Allow in Other Countries",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (isBn) "বন্ধ থাকলে শুধু নির্বাচিত দেশের দর্শকরাই দেখবেন।" else "When OFF, only viewers in the selected country see this.",
                            fontSize = 10.sp,
                            color = OwnerTextMuted
                        )
                    }
                    Switch(
                        checked = allowOtherCountries,
                        onCheckedChange = { allowOtherCountries = it },
                        modifier = Modifier.testTag("country_event_allow_other_switch")
                    )
                }

                validationError?.let { err ->
                    Text(err, color = OwnerRedOff, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val startMs = CountryAnimationResolver.parseDateTimeInputToEpochMs(startDateText, startTimeText, defaultSecond = 0)
                    val endMs = CountryAnimationResolver.parseDateTimeInputToEpochMs(endDateText, endTimeText, defaultSecond = 59)
                    when {
                        eventName.trim().length < 2 -> {
                            validationError = if (isBn) "বিশেষ দিনের নাম লিখুন (কমপক্ষে ২ অক্ষর)" else "Enter event name (at least 2 characters)"
                        }
                        mediaUri.isBlank() -> {
                            validationError = if (isBn) "অ্যানিমেশন ফাইল (JPG, PNG, GIF, MP4) আপলোড করুন" else "Please upload an animation file (JPG, PNG, GIF, MP4)"
                        }
                        startMs == null || endMs == null -> {
                            validationError = if (isBn) "সঠিক তারিখ (YYYY-MM-DD) ও সময় (HH:mm) লিখুন" else "Enter valid dates (YYYY-MM-DD) and times (HH:mm)"
                        }
                        endMs < startMs -> {
                            validationError = if (isBn) "শেষ তারিখ ও সময় শুরুর সময়ের পরে হতে হবে" else "End date/time must be after start date/time"
                        }
                        else -> {
                            onSave(
                                initialEvent?.id,
                                selectedCountryCode,
                                eventName.trim(),
                                mediaUri,
                                mediaType,
                                startMs,
                                endMs,
                                isEnabled,
                                allowOtherCountries,
                                eventLogoUri
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = OwnerGreenActive, contentColor = Color.White),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("country_event_save_btn")
            ) {
                Text(if (isBn) "সংরক্ষণ করুন" else "Save Event", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(if (isBn) "বাতিল" else "Cancel", color = OwnerTextMuted)
            }
        }
    )
}
