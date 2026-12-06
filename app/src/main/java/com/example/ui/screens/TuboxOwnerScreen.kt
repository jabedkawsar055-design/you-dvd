package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.animation.CountryEventMediaType
import com.example.data.local.CountryAnimationEventEntity
import com.example.localization.TuboxUiStrings
import com.example.model.*
import com.example.ui.components.AdminSettingAnimationGate
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.CountryEventAnimationOverlay
import com.example.ui.components.CustomUploadedAnimationOverlay
import com.example.ui.components.YouDvdLogoAnimationOverlay
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.launch

private data class OwnerSidebarNavItem(
    val index: Int,
    val titleEn: String,
    val titleBn: String,
    val icon: ImageVector,
    val testTag: String = ""
)

private val ownerSidebarItems = listOf(
    OwnerSidebarNavItem(0, "Dashboard", "ড্যাশবোর্ড", Icons.Filled.Home, "owner_nav_dashboard"),
    OwnerSidebarNavItem(1, "Ad Management", "বিজ্ঞাপন ব্যবস্থাপনা", Icons.Filled.Campaign, "owner_ad_management_tab"),
    OwnerSidebarNavItem(2, "Audience Analytics", "দর্শক বিশ্লেষণ", Icons.Filled.Analytics, "owner_nav_audience"),
    OwnerSidebarNavItem(3, "Channel Analytics", "চ্যানেল বিশ্লেষণ", Icons.Filled.Tv, "owner_nav_channel"),
    OwnerSidebarNavItem(20, "Inactive Channels", "নিষ্ক্রিয় চ্যানেল ব্যবস্থাপনা", Icons.Filled.HourglassBottom, "owner_inactive_channels_tab"),
    OwnerSidebarNavItem(21, "Live Governance", "লাইভ অনুমোদন ও নিয়ন্ত্রণ", Icons.Filled.Podcasts, "owner_live_governance_tab"),
    OwnerSidebarNavItem(4, "Video Analytics", "ভিডিও বিশ্লেষণ", Icons.Filled.PlayCircleOutline, "owner_nav_video"),
    OwnerSidebarNavItem(5, "Smart Promotion", "স্মার্ট প্রচার", Icons.Filled.AutoFixHigh, "owner_nav_smart_promo"),
    OwnerSidebarNavItem(6, "Creator Promotion", "ক্রিয়েটর প্রচার", Icons.Filled.PersonSearch, "owner_nav_creator_promo"),
    OwnerSidebarNavItem(7, "AI Assistant", "AI সহকারী", Icons.Filled.Psychology, "owner_ai_assistant_tab"),
    OwnerSidebarNavItem(12, "Revenue & Earnings", "আয় ও উপার্জন", Icons.Filled.Payments, "owner_payment_settings_tab"),
    OwnerSidebarNavItem(22, "Monetization Settings", "মনিটাইজেশন সেটিংস", Icons.Filled.MonetizationOn, "owner_nav_monetization_settings"),
    OwnerSidebarNavItem(13, "Settings", "সেটিংস", Icons.Filled.Settings, "owner_nav_settings"),
    OwnerSidebarNavItem(17, "YOU DVD Animation & Brand Control", "YOU DVD অ্যানিমেশন ও ব্র্যান্ড কন্ট্রোল", Icons.Filled.AutoAwesome, "owner_nav_brand_animation_control"),
    OwnerSidebarNavItem(14, "Time Management", "টাইম ম্যানেজমেন্ট", Icons.Filled.Schedule, "owner_time_management_tab"),
    OwnerSidebarNavItem(15, "News Promotion", "নিউজ প্রমোশন", Icons.Filled.Newspaper, "owner_news_promotion_tab"),
    OwnerSidebarNavItem(23, "Account Registration & Sign-In Control", "অ্যাকাউন্ট নিবন্ধন ও সাইন-ইন নিয়ন্ত্রণ", Icons.Filled.VerifiedUser, "owner_nav_registration_auth"),
    OwnerSidebarNavItem(24, "Account, Channel & Device Activity", "অ্যাকাউন্ট, চ্যানেল ও ডিভাইস কার্যক্রম", Icons.Filled.DevicesOther, "owner_nav_activity_center"),
    OwnerSidebarNavItem(16, "Logout", "লগআউট", Icons.AutoMirrored.Filled.Logout, "owner_nav_logout")
)

private val OwnerPanelDarkColorScheme = darkColorScheme(
    primary = OwnerCyanNeon,
    onPrimary = Color(0xFF001424),
    primaryContainer = Color(0xFF152652),
    onPrimaryContainer = OwnerTextPrimary,
    secondary = OwnerPurpleNeon,
    onSecondary = Color.White,
    background = OwnerNavyBg,
    onBackground = OwnerTextPrimary,
    surface = OwnerNavyBg,
    onSurface = OwnerTextPrimary,
    surfaceContainer = OwnerNavyCard,
    surfaceContainerHigh = OwnerNavyCardInner,
    surfaceVariant = OwnerNavyCardInner,
    onSurfaceVariant = OwnerTextMuted,
    outlineVariant = OwnerBorderBlue,
    error = OwnerRedOff
)

@Composable
fun TuboxOwnerScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings
) {
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI

    // Strict Guard: Standard Admins CANNOT enter YOU DVD Owner under any circumstance
    if (currentUser != null && currentUser!!.isAdmin && !currentUser!!.isAppOwner) {
        Box(
            modifier = Modifier.fillMaxSize().padding(20.dp).testTag("owner_admin_blocked_view"),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                    Text(if (isBn) "অ্যাডমিন প্রবেশ নিষিদ্ধ" else "Access Denied for Admins", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TuboxCrimson)
                    Text(
                        text = if (isBn) "কেউ টাচ করবেন না — চ্যানেলের সমস্যা হতে পারে। এই সংরক্ষিত অংশে অ্যাডমিন প্রবেশ করতে পারবেন না।"
                        else "Do not touch — may cause channel issues. Admins cannot access this restricted area.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TuboxCrimson
                    )
                    OutlinedButton(onClick = { vm.signOut() }, modifier = Modifier.testTag("owner_gate_signout_admin_btn")) {
                        Text(if (isBn) "অ্যাডমিন থেকে সাইন আউট করুন" else "Sign Out Admin Session")
                    }
                }
            }
        }
        return
    }

    // Strict Guard: Regular users & channel owners CANNOT access Owner Box/Panel
    if (currentUser != null && !currentUser!!.isAppOwner) {
        Box(
            modifier = Modifier.fillMaxSize().padding(20.dp).testTag("owner_non_owner_blocked_view"),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = TuboxCrimson, modifier = Modifier.size(48.dp))
                    Text(
                        text = if (isBn) "প্রবেশ অনুমোদিত নয়" else "Access Denied",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = TuboxCrimson
                    )
                    Text(
                        text = if (isBn) "সাধারণ ব্যবহারকারী বা চ্যানেল মালিক Owner Panel ব্যবহার করতে পারবেন না। শুধুমাত্র প্রকৃত অ্যাপ মালিক নিরাপদ যাচাইয়ের মাধ্যমে প্রবেশ করতে পারবেন।"
                        else "Regular users and channel owners cannot access Owner Panel. Only the authorized App Owner can enter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TuboxCrimson
                    )
                }
            }
        }
        return
    }

    var sessionUnlocked by remember { mutableStateOf(false) }
    val isOwnerUnlocked = sessionUnlocked && currentUser?.isAppOwner == true
    var pinInput by remember { mutableStateOf("") }
    var showOwnerPassword by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    if (!isOwnerUnlocked) {
        Box(
            modifier = Modifier.fillMaxSize().padding(20.dp).testTag("owner_unlock_gate"),
            contentAlignment = Alignment.Center
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = TuboxCrimson.copy(alpha = 0.08f)),
                border = BorderStroke(1.5.dp, TuboxCrimson),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BrandLogoImage(
                            contentDescription = stringResource(id = R.string.cd_tubox_logo),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "কেউ টাচ করবেন না চ্যানেলের সমস্যা হতে পারে" else "Do not touch — may cause channel issues",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TuboxCrimson
                            )
                            Text(
                                text = if (isBn) "শুধুমাত্র সঠিক পাসওয়ার্ড দিয়ে এই লক খোলা যাবে।" else "Only the authorized password can unlock this section.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TuboxCrimson.copy(alpha = 0.85f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it; localError = null },
                        label = { Text(if (isBn) "পাসওয়ার্ড" else "Password") },
                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = TuboxCrimson) },
                        trailingIcon = {
                            IconButton(onClick = { showOwnerPassword = !showOwnerPassword }, modifier = Modifier.testTag("owner_pin_visibility_toggle")) {
                                Icon(if (showOwnerPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = "Toggle password", tint = TuboxCrimson)
                            }
                        },
                        visualTransformation = if (showOwnerPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        isError = localError != null,
                        modifier = Modifier.fillMaxWidth().testTag("owner_pin_input")
                    )
                    localError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = TuboxCrimson, fontWeight = FontWeight.Medium)
                    }
                    Button(
                        onClick = {
                            if (pinInput.isBlank()) {
                                localError = if (isBn) "অনুগ্রহ করে পাসওয়ার্ড দিন" else "Please enter the password"
                            } else {
                                localError = null
                                vm.signInAsAppOwner(
                                    email = config.ownerEmail,
                                    pin = pinInput,
                                    onSuccess = { sessionUnlocked = true; localError = null; pinInput = "" },
                                    onError = { errMsg ->
                                        sessionUnlocked = false
                                        localError = if (isBn && errMsg.contains("password", ignoreCase = true)) "ভুল পাসওয়ার্ড! সঠিক পাসওয়ার্ড দিন।" else errMsg
                                    }
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("unlock_tubox_owner_btn")
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isBn) "লক খুলুন" else "Unlock", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    val stats by vm.platformStats.collectAsStateWithLifecycle()
    val users by vm.allUsers.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()
    val devices by vm.allDevices.collectAsStateWithLifecycle()
    val aiFindings by vm.aiFindings.collectAsStateWithLifecycle()
    val aiConfig by vm.aiConfig.collectAsStateWithLifecycle()
    val aiPermissions by vm.aiSettingPermissions.collectAsStateWithLifecycle()
    val aiActionLogs by vm.aiActionLogs.collectAsStateWithLifecycle()
    val aiKeyStatus by vm.aiApiKeyStatus.collectAsStateWithLifecycle()
    val allReports by vm.allReports.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val channelBgStyle by vm.channelBackgroundStyle.collectAsStateWithLifecycle()
    val videoRes by vm.videoResolution.collectAsStateWithLifecycle()
    val studioGlobalConfig by vm.studioGlobalConfig.collectAsStateWithLifecycle()
    val animationSettings by vm.animationSettings.collectAsStateWithLifecycle(initialValue = YouDvdAnimationSettingsState())
    val adPlatformConfig by vm.adPlatformConfig.collectAsStateWithLifecycle()
    val adTypeConfigs by vm.allAdTypeConfigs.collectAsStateWithLifecycle()
    val allAdPublishers by vm.allAdPublishers.collectAsStateWithLifecycle()
    val allAdCampaigns by vm.allAdCampaigns.collectAsStateWithLifecycle()
    val allAdPackages by vm.allAdPackages.collectAsStateWithLifecycle()
    val allAdMetrics by vm.allAdDailyMetrics.collectAsStateWithLifecycle()
    val allVideos by vm.allVideos.collectAsStateWithLifecycle()
    val adPaymentLogs by vm.adPaymentLogs.collectAsStateWithLifecycle()
    val recentNotifications by vm.recentNotifications.collectAsStateWithLifecycle()
    val selectedRange by vm.selectedAnalyticsRange.collectAsStateWithLifecycle()
    val intelligenceSnapshot by vm.intelligenceSnapshot.collectAsStateWithLifecycle()
    val allNewsPromotions by vm.allNewsPromotions.collectAsStateWithLifecycle()

    var showTuboxStudioControl by remember { mutableStateOf(false) }
    var previewAnimationStyle by remember { mutableStateOf<YouDvdAnimationStyle?>(null) }
    var previewCountryEvent by remember { mutableStateOf<CountryAnimationEventEntity?>(null) }
    var previewCustomAnimation by remember { mutableStateOf<Pair<String, CountryEventMediaType>?>(null) }
    var selectedSection by remember { mutableIntStateOf(0) }
    var activeAdMgmtPage by remember { mutableStateOf(AdMgmtSubPage.MENU) }
    var settingsSubTab by remember { mutableIntStateOf(0) }
    var settingsVideoNavLevel by remember { mutableIntStateOf(0) } // 0=normal settings, 1=Video Management, 2=Simple Video
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    if (showTuboxStudioControl) {
        OwnerTuboxStudioControlScreen(vm = vm, channels = channels, isBn = isBn, onBack = { showTuboxStudioControl = false })
        return
    }

    if (selectedSection == 1 && activeAdMgmtPage != AdMgmtSubPage.MENU) {
        MaterialTheme(colorScheme = OwnerPanelDarkColorScheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            OwnerUnifiedAdManagementFullScreenHost(
                page = activeAdMgmtPage,
                vm = vm,
                platformConfig = config,
                adConfig = adPlatformConfig,
                adTypeConfigs = adTypeConfigs,
                publishers = allAdPublishers,
                campaigns = allAdCampaigns,
                packages = allAdPackages,
                metrics = allAdMetrics,
                channels = channels,
                videos = allVideos,
                paymentLogs = adPaymentLogs,
                snapshot = intelligenceSnapshot,
                isBn = isBn,
                onNavigatePage = { activeAdMgmtPage = it },
                onBackToMenu = { activeAdMgmtPage = AdMgmtSubPage.MENU }
            )
        }
        return
    }

    val openRiskCount = remember(aiFindings, allReports) {
        aiFindings.count { it.resolutionStatus == "OPEN" } + allReports.count { it.status == ReportStatus.OPEN }
    }
    val unreadNotifCount = remember(recentNotifications) {
        recentNotifications.count { !it.isRead }.takeIf { it > 0 } ?: recentNotifications.size
    }

    MaterialTheme(colorScheme = OwnerPanelDarkColorScheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(OwnerNavyBg)
                .testTag("tubox_owner_console")
        ) {
            val isWideScreen = maxWidth >= 840.dp
            var desktopSidebarOpen by remember { mutableStateOf(true) }
            val drawerState = rememberDrawerState(DrawerValue.Closed)
            val scope = rememberCoroutineScope()

            fun handleSelectSection(idx: Int) {
                when (idx) {
                    16 -> showLogoutDialog = true
                    1 -> {
                        selectedSection = 1
                        activeAdMgmtPage = AdMgmtSubPage.MENU
                    }
                    8 -> {
                        selectedSection = 1
                        activeAdMgmtPage = AdMgmtSubPage.PLACEMENT
                    }
                    9 -> {
                        selectedSection = 1
                        activeAdMgmtPage = AdMgmtSubPage.PUBLISHER
                    }
                    10 -> {
                        selectedSection = 1
                        activeAdMgmtPage = AdMgmtSubPage.CAMPAIGN
                    }
                    11 -> {
                        selectedSection = 1
                        activeAdMgmtPage = AdMgmtSubPage.REPORTS
                    }
                    else -> {
                        selectedSection = idx
                        activeAdMgmtPage = AdMgmtSubPage.MENU
                    }
                }
                if (!isWideScreen) scope.launch { drawerState.close() }
            }

            val mainDashboardContent: @Composable () -> Unit = {
                Column(modifier = Modifier.fillMaxSize().background(OwnerNavyBg)) {
                    OwnerTopNavigationBar(
                        unreadCount = unreadNotifCount,
                        ownerName = currentUser?.displayName ?: "Admin",
                        showOwnerLogo = animationSettings.logoTargetOwnerPanel,
                        isBn = isBn,
                        onToggleLanguage = {
                            vm.setLanguage(if (isBn) AppLanguage.ENGLISH else AppLanguage.BENGALI)
                        },
                        onToggleSidebar = {
                            if (isWideScreen) desktopSidebarOpen = !desktopSidebarOpen
                            else scope.launch { if (drawerState.isOpen) drawerState.close() else drawerState.open() }
                        },
                        onNotificationsClick = { showNotificationsSheet = true },
                        onLockClick = {
                            sessionUnlocked = false
                            pinInput = ""
                            localError = null
                        }
                    )
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (isWideScreen) {
                            AnimatedVisibility(visible = desktopSidebarOpen) {
                                OwnerSidebarPanel(
                                    selectedSection = selectedSection,
                                    isBn = isBn,
                                    onSelect = ::handleSelectSection,
                                    modifier = Modifier.width(232.dp).fillMaxHeight()
                                )
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            AdminSettingAnimationGate(
                                triggerKey = selectedSection,
                                enabled = animationSettings.adminPanelAnimationEnabled &&
                                    animationSettings.animTargetOwnerPanel &&
                                    previewAnimationStyle == null &&
                                    previewCountryEvent == null &&
                                    previewCustomAnimation == null,
                                style = animationSettings.activeStyle,
                                durationMs = animationSettings.adminTransitionDurationMs
                            ) {
                                when (selectedSection) {
                                    0 -> OwnerIntelligenceDashboardView(
                                        vm = vm,
                                        snapshot = intelligenceSnapshot,
                                        platformConfig = config,
                                        adConfig = adPlatformConfig,
                                        adTypeConfigs = adTypeConfigs,
                                        campaigns = allAdCampaigns,
                                        aiPermissions = aiPermissions,
                                        notifications = recentNotifications,
                                        selectedRange = selectedRange,
                                        isBn = isBn,
                                        onNavigateSection = ::handleSelectSection
                                    )
                                    1 -> OwnerAdManagementMenuView(
                                        isBn = isBn,
                                        onToggleLanguage = {
                                            vm.setLanguage(if (isBn) AppLanguage.ENGLISH else AppLanguage.BENGALI)
                                        },
                                        onOpenPage = { subPage -> activeAdMgmtPage = subPage }
                                    )
                                    2 -> OwnerAudienceAnalyticsSection(vm, intelligenceSnapshot, selectedRange, isBn)
                                    3 -> OwnerChannelAnalyticsSection(vm, intelligenceSnapshot, isBn)
                                    4 -> OwnerVideoAnalyticsSection(vm, intelligenceSnapshot, isBn)
                                    5 -> OwnerSmartPromotionSection(vm, intelligenceSnapshot, adPlatformConfig, isBn)
                                    6 -> OwnerCreatorPromotionSection(vm, intelligenceSnapshot, adPlatformConfig, isBn)
                                    7 -> OwnerAiIntegratedSection(vm, isBn, aiConfig, aiPermissions, aiFindings, aiActionLogs, aiKeyStatus, config)
                                    12 -> OwnerRevenueAndEarningsSection(vm, intelligenceSnapshot, isBn)
                                    13 -> Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                        if (settingsVideoNavLevel == 3) {
                                            OwnerShortsManagementScreen(
                                                vm = vm,
                                                isBn = isBn,
                                                onBack = { settingsVideoNavLevel = 0 }
                                            )
                                        } else if (settingsVideoNavLevel == 2) {
                                            OwnerSimpleVideoManagementScreen(
                                                vm = vm,
                                                isBn = isBn,
                                                onBack = { settingsVideoNavLevel = 1 }
                                            )
                                        } else if (settingsVideoNavLevel == 1) {
                                            OwnerVideoManagementHubScreen(
                                                vm = vm,
                                                isBn = isBn,
                                                onBack = { settingsVideoNavLevel = 0 },
                                                onOpenSimpleVideo = { settingsVideoNavLevel = 2 },
                                                onOpenShortsNotice = {
                                                    settingsVideoNavLevel = 3
                                                }
                                            )
                                        } else {
                                            val subTabs = listOf(
                                                Triple(0, if (isBn) "সব সেটিংস" else "All Settings", ""),
                                                Triple(10, if (isBn) "শর্টস ম্যানেজমেন্ট" else "Shorts Management", "owner_shorts_management_tab"),
                                                Triple(9, if (isBn) "ভিডিও ম্যানেজমেন্ট" else "Video Management", "owner_video_management_tab"),
                                                Triple(8, if (isBn) "দিন ও তারিখ" else "Day & Date", "owner_date_settings_tab"),
                                                Triple(1, if (isBn) "কল ডেস্ক" else "Call Desk", ""),
                                                Triple(2, if (isBn) "অ্যাডমিন" else "Governance", ""),
                                                Triple(3, if (isBn) "প্ল্যাটফর্ম ($openRiskCount)" else "Risk ($openRiskCount)", "owner_platform_control_tab"),
                                                Triple(4, if (isBn) "সার্চ" else "Search", "owner_search_mgmt_tab"),
                                                Triple(5, if (isBn) "ক্লাউড ও DB" else "Cloud & DB", "owner_cloud_db_tab"),
                                                Triple(6, if (isBn) "হোম প্রোমো" else "Home Promos", "owner_home_promos_tab")
                                            )
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                itemsIndexed(subTabs) { _, item ->
                                                    FilterChip(
                                                        selected = settingsSubTab == item.first,
                                                        onClick = {
                                                            when (item.first) {
                                                                10 -> settingsVideoNavLevel = 3
                                                                9 -> settingsVideoNavLevel = 1
                                                                else -> settingsSubTab = item.first
                                                            }
                                                        },
                                                        label = { Text(item.second) },
                                                        modifier = if (item.third.isNotBlank()) Modifier.testTag(item.third) else Modifier
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(8.dp))
                                            Box(modifier = Modifier.weight(1f)) {
                                                when (settingsSubTab) {
                                                    1 -> OwnerCallAndContactSubTab(vm, config, channels, isBn)
                                                    2 -> OwnerAdminGovernanceSubTab(vm, stats, users, devices)
                                                    3 -> OwnerPlatformControlHub(vm = vm, isBn = isBn)
                                                    4 -> OwnerSearchManagementHub(vm = vm, isBn = isBn)
                                                    5 -> OwnerCloudDatabaseHub(vm = vm, isBn = isBn)
                                                    6 -> OwnerHomepagePromoAdsHub(vm = vm, isBn = isBn)
                                                    8 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                        item {
                                                            OwnerHomeDateBannerControlCard(vm = vm, config = config, isBn = isBn)
                                                        }
                                                    }
                                                    else -> OwnerAllAppSettingsSubTab(
                                                        vm = vm,
                                                        config = config,
                                                        studioGlobalConfig = studioGlobalConfig,
                                                        users = users,
                                                        channels = channels,
                                                        devices = devices,
                                                        language = language,
                                                        themeMode = themeMode,
                                                        channelBgStyle = channelBgStyle,
                                                        videoRes = videoRes,
                                                        isBn = isBn,
                                                        onOpenVideoManagement = { settingsVideoNavLevel = 1 },
                                                        onOpenShortsManagement = { settingsVideoNavLevel = 3 },
                                                        onOpenStudioControl = { showTuboxStudioControl = true },
                                                        onOpenActivityCenter = { selectedSection = 24 }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    17 -> OwnerAnimationAndLogoScreen(
                                        vm = vm,
                                        animationSettings = animationSettings,
                                        isBn = isBn,
                                        onPreviewStandardAnimation = { previewAnimationStyle = it },
                                        onPreviewCountryEvent = { previewCountryEvent = it },
                                        onPreviewCustomAnimation = { uri, type -> previewCustomAnimation = uri to type }
                                    )
                                    14 -> OwnerTimeManagementSection(vm = vm, language = language, isBn = isBn)
                                    15 -> OwnerNewsPromotionSection(
                                        vm = vm,
                                        config = config,
                                        newsList = allNewsPromotions,
                                        isBn = isBn
                                    )
                                    20 -> OwnerInactiveChannelsScreen(
                                        vm = vm,
                                        isBn = isBn
                                    )
                                    21 -> OwnerLiveGovernanceScreen(
                                        vm = vm,
                                        isBn = isBn
                                    )
                                    22 -> OwnerMonetizationControlScreen(
                                        vm = vm,
                                        isBn = isBn
                                    )
                                    23 -> OwnerRegistrationAuthScreen(
                                        vm = vm,
                                        reg = strings.registration,
                                        language = language
                                    )
                                    24 -> OwnerAccountChannelDeviceActivityScreen(
                                        vm = vm,
                                        language = language,
                                        onOpenSettingsSection = { selectedSection = 13 }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isWideScreen) {
                mainDashboardContent()
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(drawerContainerColor = OwnerNavySidebar, modifier = Modifier.width(248.dp)) {
                            OwnerSidebarPanel(selectedSection = selectedSection, isBn = isBn, onSelect = ::handleSelectSection, modifier = Modifier.fillMaxSize())
                        }
                    },
                    content = mainDashboardContent
                )
            }

            previewAnimationStyle?.let { previewStyle ->
                YouDvdLogoAnimationOverlay(
                    style = previewStyle,
                    durationMs = animationSettings.animationDurationMs,
                    customLogoUri = animationSettings.activeCustomLogoUri,
                    showLogoEmblem = animationSettings.logoTargetOpeningAnimation,
                    onFinished = { previewAnimationStyle = null }
                )
            }
            previewCountryEvent?.let { evt ->
                CountryEventAnimationOverlay(
                    event = evt,
                    durationMs = animationSettings.animationDurationMs,
                    isBn = isBn,
                    onFinished = { previewCountryEvent = null }
                )
            }
            previewCustomAnimation?.let { (uri, mediaType) ->
                CustomUploadedAnimationOverlay(
                    mediaUri = uri,
                    mediaType = mediaType,
                    durationMs = animationSettings.animationDurationMs,
                    customLogoUri = animationSettings.activeCustomLogoUri,
                    showLogoEmblem = animationSettings.logoTargetOpeningAnimation,
                    isBn = isBn,
                    onFinished = { previewCustomAnimation = null }
                )
            }
        }
    }

    if (showNotificationsSheet) {
        AlertDialog(
            onDismissRequest = { showNotificationsSheet = false },
            title = { Text(if (isBn) "সাম্প্রতিক নোটিফিকেশন (${recentNotifications.size})" else "Recent Notifications") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (recentNotifications.isEmpty()) {
                        item { Text(if (isBn) "কোনো নোটিফিকেশন নেই" else "No recent notifications") }
                    } else {
                        itemsIndexed(recentNotifications) { _, notif ->
                            Surface(color = OwnerNavyCardInner, shape = RoundedCornerShape(8.dp)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                    Text(notif.title, color = OwnerTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(notif.body, color = OwnerTextMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNotificationsSheet = false }) { Text(if (isBn) "বন্ধ করুন" else "Close") } }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(if (isBn) "ওনার প্যানেল লগআউট / লক" else "Lock or Logout Owner Panel") },
            text = { Text(if (isBn) "ওনার সেশন লক করবেন নাকি সম্পূর্ণ সাইন আউট করবেন?" else "Lock Owner Panel or sign out completely?") },
            confirmButton = {
                Button(onClick = {
                    showLogoutDialog = false
                    sessionUnlocked = false
                    pinInput = ""
                }) { Text(if (isBn) "লক করুন" else "Lock Panel") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    sessionUnlocked = false
                    vm.signOut()
                }) { Text(if (isBn) "সাইন আউট" else "Sign Out", color = OwnerRedOff) }
            }
        )
    }
}

@Composable
private fun OwnerTopNavigationBar(
    unreadCount: Int,
    ownerName: String,
    showOwnerLogo: Boolean,
    isBn: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleSidebar: () -> Unit,
    onNotificationsClick: () -> Unit,
    onLockClick: () -> Unit
) {
    Surface(color = OwnerNavyTopBar, border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.6f))) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showOwnerLogo) {
                    BrandLogoImage(
                        contentDescription = "YOU DVD",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                    )
                }
                Column {
                    Text("YOU DVD", color = OwnerTextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1)
                    Text(if (isBn) "ওনার বক্স" else "Owner Box", color = OwnerTextMuted, fontSize = 9.sp, maxLines = 1)
                }
            }
            IconButton(onClick = onToggleSidebar, modifier = Modifier.minimumInteractiveComponentSize().testTag("owner_sidebar_toggle_btn")) {
                Icon(Icons.Filled.Menu, contentDescription = "Toggle Sidebar", tint = OwnerTextPrimary)
            }
            Surface(
                color = OwnerPurpleNeon.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, OwnerPurpleNeon),
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = OwnerGoldCrown, modifier = Modifier.size(14.dp))
                    Text(if (isBn) "ওনার প্যানেল" else "Owner Panel", color = OwnerTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            Surface(
                color = OwnerNavyCard,
                border = BorderStroke(1.dp, OwnerCyanNeon.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .clickable(onClick = onToggleLanguage)
                    .testTag("owner_topbar_lang_toggle_btn")
            ) {
                Text(
                    text = if (isBn) "বাংলা" else "EN",
                    color = OwnerCyanNeon,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
            IconButton(onClick = onNotificationsClick, modifier = Modifier.minimumInteractiveComponentSize()) {
                BadgedBox(badge = { if (unreadCount > 0) Badge(containerColor = OwnerRedOff) { Text("$unreadCount", color = Color.White, fontSize = 9.sp) } }) {
                    Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = OwnerTextPrimary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(ownerName, color = OwnerTextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(if (isBn) "● সুপার ওনার" else "● Super Owner", color = OwnerGreenActive, fontSize = 9.sp, maxLines = 1)
            }
            IconButton(onClick = onLockClick, modifier = Modifier.minimumInteractiveComponentSize().testTag("lock_tubox_owner_btn")) {
                Icon(Icons.Filled.Lock, contentDescription = "Lock", tint = OwnerCyanNeon)
            }
        }
    }
}

@Composable
private fun OwnerSidebarPanel(
    selectedSection: Int,
    isBn: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(color = OwnerNavySidebar, border = BorderStroke(1.dp, OwnerBorderBlue.copy(alpha = 0.45f)), modifier = modifier) {
        LazyColumn(
            modifier = Modifier.testTag("owner_sidebar_list"),
            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(ownerSidebarItems, key = { _, it -> it.index }) { _, item ->
                val selected = selectedSection == item.index
                val rowMod = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .let { if (selected) it.background(OwnerSidebarActiveBrush) else it }
                    .clickable { onSelect(item.index) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .let { if (item.testTag.isNotBlank()) it.testTag(item.testTag) else it }
                Row(modifier = rowMod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = if (isBn) item.titleBn else item.titleEn,
                        tint = if (item.index == 16) OwnerRedOff else if (selected) Color.White else OwnerCyanNeon,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isBn) item.titleBn else item.titleEn,
                        color = if (selected) Color.White else OwnerTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
