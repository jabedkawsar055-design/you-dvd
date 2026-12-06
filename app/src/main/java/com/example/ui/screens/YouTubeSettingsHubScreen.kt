package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.model.AppTextScale
import com.example.model.AppThemeMode
import com.example.model.VideoResolutionOption
import com.example.model.YouTubeSettingSection
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GoogleLogoBadge
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel
import com.example.util.AccountIdentityValidator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private tailrec fun Context.findSettingsActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findSettingsActivity()
    else -> null
}

fun iconForYouTubeSection(section: YouTubeSettingSection): ImageVector = when (section) {
    YouTubeSettingSection.GENERAL -> Icons.Filled.Tune
    YouTubeSettingSection.SWITCH_MANAGE_ACCOUNT -> Icons.Filled.ManageAccounts
    YouTubeSettingSection.FAMILY_CENTER -> Icons.Filled.FamilyRestroom
    YouTubeSettingSection.TIME_MANAGEMENT -> Icons.Filled.Schedule
    YouTubeSettingSection.NOTIFICATIONS -> Icons.Filled.Notifications
    YouTubeSettingSection.YOUR_DATA -> Icons.Filled.Shield
    YouTubeSettingSection.MANAGE_HISTORY -> Icons.Filled.History
    YouTubeSettingSection.PRIVACY -> Icons.Filled.Lock
    YouTubeSettingSection.CONNECTED_APPS -> Icons.Filled.Extension
    YouTubeSettingSection.PLAYBACK -> Icons.Filled.PlayCircle
    YouTubeSettingSection.DOWNLOADS -> Icons.Filled.Download
    YouTubeSettingSection.DATA_SAVER -> Icons.Filled.DataSaverOn
    YouTubeSettingSection.LIVE_CHAT -> Icons.Filled.Chat
    YouTubeSettingSection.ACCESSIBILITY -> Icons.Filled.AccessibilityNew
    YouTubeSettingSection.WATCH_ON_TV -> Icons.Filled.CastConnected
    YouTubeSettingSection.HELP -> Icons.AutoMirrored.Filled.Help
    YouTubeSettingSection.TERMS_OF_SERVICE -> Icons.Filled.Gavel
    YouTubeSettingSection.ABOUT -> Icons.Filled.Info
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeSettingsDetailScreen(
    section: YouTubeSettingSection,
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenInbox: () -> Unit,
    onWatchVideo: (String) -> Unit,
    onSearchQuery: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val watchHistory by vm.myWatchHistory.collectAsStateWithLifecycle()
    val downloadedVideos by vm.myDownloadedVideos.collectAsStateWithLifecycle()
    val savedVideos by vm.mySavedVideos.collectAsStateWithLifecycle()
    val allVideos by vm.allVideos.collectAsStateWithLifecycle()
    val videoMap = remember(allVideos) { allVideos.associateBy { it.id } }
    val searchQueries = remember(userSettings.searchHistoryCsv) { userSettings.recentSearchQueries() }
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val videoRes by vm.videoResolution.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val textScale by vm.textScale.collectAsStateWithLifecycle()
    val appBrightness by vm.appBrightness.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(section.label(isBn)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("yt_setting_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (section == YouTubeSettingSection.TIME_MANAGEMENT) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .testTag("yt_setting_screen_time_management")
            ) {
                TimeManagementDashboardContent(vm = vm, language = language, isBn = isBn)
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("yt_setting_screen_${section.name.lowercase()}"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (section) {
                YouTubeSettingSection.GENERAL -> {
                    item {
                        SettingToggleCard(
                            title = if (isBn) "অ্যাপ থিম ও ভাষা" else "Appearance & Language",
                            subtitle = "${themeMode.displayLabel(isBn)} • ${language.nativeName}",
                            content = {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(AppThemeMode.entries) { mode ->
                                        FilterChip(
                                            selected = themeMode == mode,
                                            onClick = { vm.setThemeMode(mode) },
                                            leadingIcon = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(mode.swatchHex))
                                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                                )
                                            },
                                            label = { Text(mode.displayLabel(isBn)) }
                                        )
                                    }
                                }
                                val enabledCodes = remember(config.enabledLanguagesCsv) {
                                    config.enabledLanguagesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                                }
                                val enabledLanguages = remember(enabledCodes) {
                                    AppLanguage.entries.filter { it.code in enabledCodes }
                                }
                                if (enabledLanguages.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(enabledLanguages) { lang ->
                                            FilterChip(
                                                selected = language == lang,
                                                onClick = { vm.setLanguage(lang) },
                                                label = { Text(lang.nativeName) }
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    }
                    item {
                        SettingToggleCard(
                            title = if (isBn) "অ্যাপের লেখার আকার" else "App Text Size",
                            subtitle = textScale.displayLabel(isBn),
                            content = {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AppTextScale.entries.forEach { scale ->
                                        FilterChip(
                                            selected = textScale == scale,
                                            onClick = { vm.setTextScale(scale) },
                                            label = { Text(scale.displayLabel(isBn)) }
                                        )
                                    }
                                }
                            }
                        )
                    }
                    item {
                        val pct = (appBrightness * 100f).roundToInt()
                        SettingToggleCard(
                            title = if (isBn) "অ্যাপের লাইট ব্রাইটনেস" else "App Light Brightness",
                            subtitle = "$pct%",
                            content = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.BrightnessLow, contentDescription = null)
                                    Slider(
                                        value = appBrightness,
                                        onValueChange = { vm.setAppBrightness(it) },
                                        valueRange = 0.20f..1.00f,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(Icons.Filled.BrightnessHigh, contentDescription = null)
                                }
                            }
                        )
                    }
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "ডেটা সেভার সহ প্লে" else "Limit Mobile Data Usage",
                            subtitle = if (isBn) "মোবাইল ডেটায় কম ডেটা ব্যবহার করে ভিডিও চালান" else "Automatically reduce bandwidth on cellular networks",
                            checked = userSettings.limitMobileDataQuality,
                            onCheckedChange = { v -> vm.updateUserSettings { it.copy(limitMobileDataQuality = v) } }
                        )
                    }
                }

                YouTubeSettingSection.SWITCH_MANAGE_ACCOUNT -> {
                    item {
                        val activity = remember(context) { context.findSettingsActivity() }
                        val isVerifiedGoogle = AccountIdentityValidator.isVerifiedGoogleUser(currentUser)
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (isVerifiedGoogle) {
                                        GoogleLogoBadge(size = 28.dp)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                currentUser?.displayName ?: if (isBn) "গেস্ট সেশন (সাইন ইন নেই)" else "Guest Session",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (isVerifiedGoogle) {
                                                Icon(
                                                    Icons.Filled.Verified,
                                                    contentDescription = if (isBn) "Google যাচাইকৃত" else "Google Verified",
                                                    tint = TuboxEmerald,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            currentUser?.email?.ifBlank { currentUser?.phoneNumber }
                                                ?: if (isBn) "অ্যাকাউন্ট যোগ বা পরিবর্তন করতে নিচের বাটনে ট্যাপ করুন" else "Sign in or switch accounts below",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (currentUser != null) {
                                            Text(
                                                "YOU DVD ID: ${currentUser!!.id}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (myChannel != null) {
                                    Text("Active Channel: ${myChannel!!.name}", color = TuboxEmerald, style = MaterialTheme.typography.labelLarge)
                                }
                                OutlinedButton(
                                    onClick = {
                                        activity?.let { act ->
                                            val linkMode = currentUser != null && !isVerifiedGoogle
                                            vm.signInWithGoogleCredential(act, linkToCurrentMobileUser = linkMode)
                                        }
                                    },
                                    enabled = activity != null,
                                    modifier = Modifier.fillMaxWidth().testTag("settings_google_switch_btn")
                                ) {
                                    GoogleLogoBadge(size = 18.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        when {
                                            currentUser == null -> if (isBn) "Google দিয়ে সাইন ইন করুন" else "Continue with Google"
                                            !isVerifiedGoogle -> if (isBn) "Google অ্যাকাউন্ট সংযুক্ত করুন" else "Connect Google Account"
                                            else -> if (isBn) "Google অ্যাকাউন্ট পরিবর্তন করুন" else "Switch Google Account"
                                        }
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onOpenAccount, modifier = Modifier.weight(1f)) {
                                        Text(if (isBn) "অ্যাকাউন্ট পরিচালনা" else "Switch / Manage Account")
                                    }
                                    if (currentUser != null) {
                                        OutlinedButton(onClick = { vm.signOut() }) {
                                            Text(strings.signOut)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                YouTubeSettingSection.FAMILY_CENTER -> {
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "ফ্যামিলি রেস্ট্রিক্টেড মোড" else "Family Center Restricted Mode",
                            subtitle = if (isBn) "শিশু ও পরিবারের জন্য অনুপযুক্ত বা ১৮+ ভিডিও লুকিয়ে রাখুন" else "Hide mature (18+) videos across Home, Shorts, and Search feeds",
                            checked = userSettings.familyRestrictedMode,
                            onCheckedChange = { v -> vm.updateUserSettings { it.copy(familyRestrictedMode = v) } }
                        )
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (isBn) "অভিভাবক তত্ত্বাবধান" else "Parental Supervision", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (isBn) {
                                        "আপলোড করার সময় Made for Kids নির্ধারণ করলে এবং ফ্যামিলি রেস্ট্রিক্টেড মোড চালু রাখলে নিরাপদ ভিডিও অভিজ্ঞতা নিশ্চিত হয়।"
                                    } else {
                                        "Combine Restricted Mode with Time Management daily reminders for supervised family viewing."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                YouTubeSettingSection.TIME_MANAGEMENT -> { /* Handled above outside LazyColumn */ }

                YouTubeSettingSection.NOTIFICATIONS -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(if (isBn) "চ্যানেল ও সিস্টেম নোটিফিকেশন" else "Channel & System Notifications", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (isBn) "আপনার সব সাবস্ক্রাইব করা চ্যানেল ও অ্যাডমিন নোটিফিকেশন ইনবক্স দেখুন।" else "View all subscription updates, monetization alerts, and system notifications.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Button(onClick = onOpenNotifications, modifier = Modifier.fillMaxWidth()) {
                                    Text(strings.notifications)
                                }
                            }
                        }
                    }
                }

                YouTubeSettingSection.YOUR_DATA -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (isBn) "YOU DVD-এ আপনার ডেটার সারাংশ" else "Your Data in YOU DVD Overview", style = MaterialTheme.typography.titleMedium)
                                Text("Watch History Sessions: ${watchHistory.size}")
                                Text("Recent Search Queries: ${searchQueries.size}")
                                Text("Saved Library Videos: ${savedVideos.size}")
                                if (config.downloadsEnabled) {
                                    Text("Offline Downloads: ${downloadedVideos.size}")
                                }
                                Text("Watch History Paused: ${userSettings.pauseWatchHistory}")
                                Text("Search History Paused: ${userSettings.pauseSearchHistory}")
                            }
                        }
                    }
                }

                YouTubeSettingSection.MANAGE_HISTORY -> {
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "ওয়াচ হিস্টোরি পজ করুন" else "Pause Watch History",
                            subtitle = if (isBn) "নতুন দেখা ভিডিও হিস্টোরিতে সংরক্ষিত হবে না" else "Stop recording newly watched videos",
                            checked = userSettings.pauseWatchHistory,
                            onCheckedChange = { v -> vm.updateUserSettings { it.copy(pauseWatchHistory = v) } }
                        )
                    }
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "সার্চ হিস্টোরি পজ করুন" else "Pause Search History",
                            subtitle = if (isBn) "নতুন সার্চ তথ্য সেভ হবে না" else "Stop recording search queries",
                            checked = userSettings.pauseSearchHistory,
                            onCheckedChange = { v -> vm.updateUserSettings { it.copy(pauseSearchHistory = v) } }
                        )
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { vm.clearMyWatchHistory() },
                                modifier = Modifier.fillMaxWidth().testTag("clear_watch_history_btn")
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBn) "সব ওয়াচ হিস্টোরি মুছে ফেলুন (${watchHistory.size})" else "Clear All Watch History (${watchHistory.size})")
                            }
                            OutlinedButton(
                                onClick = { vm.clearMySearchHistory() },
                                modifier = Modifier.fillMaxWidth().testTag("clear_search_history_btn")
                            ) {
                                Icon(Icons.Filled.SearchOff, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (isBn) "সব সার্চ হিস্টোরি মুছে ফেলুন (${searchQueries.size})" else "Clear All Search History (${searchQueries.size})")
                            }
                        }
                    }
                    if (searchQueries.isNotEmpty()) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        if (isBn) "সাম্প্রতিক সার্চ হিস্টোরি" else "Recent Search History",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(searchQueries) { q ->
                                            AssistChip(onClick = { onSearchQuery(q) }, label = { Text(q) })
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (watchHistory.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Filled.History,
                                title = if (isBn) "কোনো ওয়াচ হিস্টোরি নেই" else "No Watch History Yet",
                                subtitle = if (isBn) "ভিডিও দেখলে এখানে তারিখসহ তালিকা দেখা যাবে।" else "Videos you watch will appear here."
                            )
                        }
                    } else {
                        items(watchHistory, key = { it.id }) { we ->
                            val vid = videoMap[we.videoId]
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (vid != null) onWatchVideo(vid.id)
                                },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.PlayCircleOutline, contentDescription = null, tint = TuboxCrimson)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(vid?.title ?: "Video ${we.videoId}", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Watched ${we.watchedSeconds}s • ${SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(we.timestamp))}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                YouTubeSettingSection.PRIVACY -> {
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "আমার সব সাবস্ক্রিপশন প্রাইভেট রাখুন" else "Keep All My Subscriptions Private",
                            subtitle = if (isBn) "অন্যরা আপনার সাবস্ক্রাইব করা চ্যানেল তালিকা দেখতে পারবে না" else "Others will not see which channels you subscribe to",
                            checked = userSettings.privateSubscriptions,
                            onCheckedChange = { v -> vm.updateUserSettings { it.copy(privateSubscriptions = v) } }
                        )
                    }
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "ওয়াচ হিস্টোরি পজ করুন" else "Pause Watch History",
                            subtitle = if (isBn) "দেখা ভিডিওর রেকর্ড বন্ধ রাখুন" else "Prevent saving watched videos",
                            checked = userSettings.pauseWatchHistory,
                            onCheckedChange = { v -> vm.updateUserSettings { it.copy(pauseWatchHistory = v) } }
                        )
                    }
                }

                YouTubeSettingSection.CONNECTED_APPS -> {
                    val catalog = listOf("Google Account", "Android Auto", "Smart TV Cast", "Creator Studio Companion", "Fitness Watch")
                    val activeSet = userSettings.connectedAppsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    items(catalog) { appName ->
                        val connected = appName in activeSet
                        SettingSwitchRowCard(
                            title = appName,
                            subtitle = if (connected) "Connected & synced" else "Disconnected",
                            checked = connected,
                            onCheckedChange = { enable ->
                                val next = if (enable) activeSet + appName else activeSet - appName
                                vm.updateUserSettings { it.copy(connectedAppsCsv = next.joinToString(",")) }
                            }
                        )
                    }
                }

                YouTubeSettingSection.PLAYBACK -> {
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "অটোপ্লে পরবর্তী ভিডিও" else "Autoplay Next Video",
                            subtitle = if (isBn) "ভিডিও শেষে স্বয়ংক্রিয়ভাবে পরবর্তী ভিডিও চলবে" else "Automatically start the next recommended video",
                            checked = userSettings.autoplayNextVideo,
                            onCheckedChange = { v -> vm.updateUserSettings { it.copy(autoplayNextVideo = v) } }
                        )
                    }
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "ফিডে মিউট প্লেব্যাক" else "Playback in Feeds (Muted)",
                            subtitle = if (isBn) "হোম ফিডে স্ক্রল করার সময় প্রিভিউ মিউট রাখুন" else "Preview videos silently while scrolling feeds",
                            checked = userSettings.mutedPlaybackInFeeds,
                            onCheckedChange = { v -> vm.updateUserSettings { it.copy(mutedPlaybackInFeeds = v) } }
                        )
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(strings.videoResolutionTitle, style = MaterialTheme.typography.titleMedium)
                                VideoResolutionOption.entries.forEach { res ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { vm.setVideoResolution(res) }.padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = videoRes == res, onClick = { vm.setVideoResolution(res) })
                                        Spacer(Modifier.width(6.dp))
                                        Text(res.label)
                                    }
                                }
                            }
                        }
                    }
                }

                YouTubeSettingSection.DOWNLOADS -> {
                    if (!config.downloadsEnabled) {
                        item {
                            EmptyStateView(
                                icon = Icons.Filled.Download,
                                title = if (isBn) "ডাউনলোড বর্তমানে বন্ধ" else "Offline Downloads Disabled",
                                subtitle = if (isBn) "অ্যাপ মালিক বর্তমানে অফলাইন ডাউনলোড অপশনটি বন্ধ রেখেছেন।" else "Offline Downloads have been turned off by the App Owner."
                            )
                        }
                    } else {
                        item {
                            SettingSwitchRowCard(
                                title = if (isBn) "শুধুমাত্র Wi-Fi দিয়ে ডাউনলোড" else "Download over Wi-Fi only",
                                subtitle = if (isBn) "মোবাইল ডেটা বাঁচাতে শুধুমাত্র Wi-Fi তে ডাউনলোড করুন" else "Prevent mobile data downloads",
                                checked = userSettings.downloadOverWifiOnly,
                                onCheckedChange = { v -> vm.updateUserSettings { it.copy(downloadOverWifiOnly = v) } }
                            )
                        }
                        item {
                            SettingSwitchRowCard(
                                title = if (isBn) "স্মার্ট ডাউনলোড" else "Smart Downloads",
                                subtitle = if (userSettings.dataSaverEnabled) {
                                    if (isBn) "ডেটা সেভার চালু থাকায় স্মার্ট ডাউনলোড পজ করা আছে" else "Paused while Data Saver Mode is active"
                                } else {
                                    if (isBn) "প্রস্তাবিত ভিডিও স্বয়ংক্রিয়ভাবে অফলাইনে সেভ করুন" else "Automatically save recommended videos over Wi-Fi"
                                },
                                checked = userSettings.smartDownloadsEnabled,
                                onCheckedChange = { v -> vm.updateUserSettings { it.copy(smartDownloadsEnabled = v) } }
                            )
                        }
                        item {
                            Text("Offline Downloads (${downloadedVideos.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        items(downloadedVideos, key = { it.id }) { dl ->
                            val vid = videoMap[dl.videoId]
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onWatchVideo(dl.videoId) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.DownloadDone, contentDescription = null, tint = TuboxEmerald)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(vid?.title ?: dl.videoId, style = MaterialTheme.typography.titleSmall)
                                        Text(dl.resolutionLabel, style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = { vm.removeDownload(dl.videoId) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove Download")
                                    }
                                }
                            }
                        }
                    }
                }

                YouTubeSettingSection.DATA_SAVER -> {
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "ডেটা সেভার মোড" else "Data Saver Mode",
                            subtitle = if (isBn) "স্বয়ংক্রিয়ভাবে ভিডিওর মান কমিয়ে মোবাইল ডেটা সাশ্রয় করে" else "Automatically reduces video quality and pauses Smart Downloads on mobile data",
                            checked = userSettings.dataSaverEnabled,
                            onCheckedChange = { v ->
                                vm.updateUserSettings { it.copy(dataSaverEnabled = v, limitMobileDataQuality = v) }
                                if (v) vm.setVideoResolution(VideoResolutionOption.P360)
                            }
                        )
                    }
                }

                YouTubeSettingSection.LIVE_CHAT -> {
                    if (!com.example.live.LiveFeatureGate.isAnyLiveEnabled(config)) {
                        item {
                            EmptyStateView(
                                icon = Icons.Filled.Chat,
                                title = if (isBn) "লাইভ চ্যাট বর্তমানে বন্ধ" else "Live Chat Disabled",
                                subtitle = if (isBn) "অ্যাপ মালিক বর্তমানে লাইভ স্ট্রিমিং ও লাইভ চ্যাট বন্ধ রেখেছেন।" else "Live Streaming and Live Chat have been turned off by the App Owner."
                            )
                        }
                    } else {
                        item {
                            SettingSwitchRowCard(
                                title = if (isBn) "ক্ষতিকর লাইভ মেসেজ ফিল্টার করুন" else "Hold Potentially Inappropriate Chat Messages",
                                subtitle = if (isBn) "লাইভ স্ট্রিমে অবাঞ্ছিত কমেন্ট স্বয়ংক্রিয়ভাবে আটকে রাখবে" else "Filter spam and offensive live chat messages",
                                checked = userSettings.liveChatHoldFilteredMessages,
                                onCheckedChange = { v -> vm.updateUserSettings { it.copy(liveChatHoldFilteredMessages = v) } }
                            )
                        }
                        item {
                            SettingSwitchRowCard(
                                title = if (isBn) "চ্যাটে সময় দেখান (Timestamps)" else "Show Timestamps in Live Chat",
                                subtitle = if (isBn) "প্রতিটি লাইভ মেসেজের পাশে সময় দেখাবে" else "Display exact clock timestamp next to live chat messages",
                                checked = userSettings.liveChatShowTimestamps,
                                onCheckedChange = { v -> vm.updateUserSettings { it.copy(liveChatShowTimestamps = v) } }
                            )
                        }
                    }
                }

                YouTubeSettingSection.ACCESSIBILITY -> {
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "অ্যাক্সেসিবিলিটি প্লেয়ার কন্ট্রোল" else "Accessibility Player Controls",
                            subtitle = if (isBn) "ভিডিও প্লেয়ারে বড় প্লে/পজ/স্কিপ বাটন সবসময় দৃশ্যমান রাখুন" else "Keep oversized accessible playback buttons visible",
                            checked = userSettings.accessibilityControlsEnabled,
                            onCheckedChange = { v -> vm.updateUserSettings { it.copy(accessibilityControlsEnabled = v) } }
                        )
                    }
                    item {
                        SettingSwitchRowCard(
                            title = if (isBn) "ক্যাপশন / সাবটাইটেল চালু" else "Captions Always On",
                            subtitle = if (isBn) "ভিডিও চালানোর সময় স্বয়ংক্রিয়ভাবে ক্যাপশন চালু রাখুন" else "Automatically show closed captions when available",
                            checked = userSettings.captionsEnabled,
                            onCheckedChange = { v -> vm.updateUserSettings { it.copy(captionsEnabled = v) } }
                        )
                    }
                }

                YouTubeSettingSection.WATCH_ON_TV -> {
                    item {
                        var tvCodeInput by remember(userSettings.pairedTvCode) { mutableStateOf(userSettings.pairedTvCode) }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(if (isBn) "টিভি কোডের মাধ্যমে যুক্ত করুন" else "Link with TV Code", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (userSettings.pairedTvCode.isNotBlank()) "Connected to TV: ${userSettings.pairedTvCode}"
                                    else "Enter the code shown on your Smart TV YOU DVD app.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (userSettings.pairedTvCode.isNotBlank()) TuboxEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = tvCodeInput,
                                    onValueChange = { tvCodeInput = it },
                                    label = { Text("TV Link Code") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { vm.updateUserSettings { it.copy(pairedTvCode = tvCodeInput.trim()) } },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (isBn) "টিভি যুক্ত করুন" else "Link TV")
                                    }
                                    if (userSettings.pairedTvCode.isNotBlank()) {
                                        OutlinedButton(onClick = { vm.updateUserSettings { it.copy(pairedTvCode = "") } }) {
                                            Text("Unlink")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                YouTubeSettingSection.HELP -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(if (isBn) "সাহায্য ও সাপোর্ট ডেস্ক" else "Help & Support Desk", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "• Watch Shorts & Long Videos freely (Ad skippable after ${config.adSkipSeconds}s).\n" +
                                        "• Use YOU DVD Studio to inspect Analytics, Comments & Earnings.\n" +
                                        "• Submit NID & Address verification under My Channel Settings.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Button(onClick = onOpenInbox, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Filled.Mail, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isBn) "মেসেজ ইনবক্সে যান" else "Open Support Inbox")
                                }
                                if (config.ownerCallEnabled && config.ownerSupportPhone.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${config.ownerSupportPhone}")))
                                            }.onFailure {
                                                vm.notifySignInRequired("Dialer app unavailable on this device.")
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Filled.Call, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (isBn) "সাপোর্ট নম্বরে কল করুন (${config.ownerSupportPhone})" else "Call Support Hotline (${config.ownerSupportPhone})")
                                    }
                                }
                            }
                        }
                    }
                }

                YouTubeSettingSection.TERMS_OF_SERVICE -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("YOU DVD Terms of Service", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "1. Content & Copyright: Creators must upload original content or hold full distribution rights.\n" +
                                        "2. Community Safety: Harassment, copyright infringement, and deceptive metadata are prohibited.\n" +
                                        "3. Monetization & Creator Payment: Channels meeting eligibility thresholds (${config.minSubscribersForMonetization} subscribers & ${config.minWatchHoursForMonetization} watch hours) may apply for monetization and receive monthly automated payouts from ৳${config.minWithdrawalBdt.toInt()} minimum once verified payout accounts are approved by the App Owner.\n" +
                                        "4. Account Privacy: User data is handled strictly in accordance with YOU DVD Privacy controls.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }

                YouTubeSettingSection.ABOUT -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("YOU DVD International Video Platform", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("Version 1.0 • Build Production Engine")
                                Text("Supported Languages: ${AppLanguage.entries.size} global languages with RTL support.")
                                Text("Video Formats: 9:16 Vertical Shorts & 16:9 Unlimited-Duration Long Videos.")
                                Text("Support Contact: ${config.ownerEmail}")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRowCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(10.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun SettingToggleCard(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}
