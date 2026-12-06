package com.example

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.animation.CountryAnimationResolver
import com.example.animation.ResolvedOpeningAnimation
import com.example.cloud.configureAppCheck
import com.example.live.CompleteLivePermissionMatrix
import com.example.live.LiveFeatureGate
import com.example.live.LiveManagementFeatureKey
import com.example.localization.LiveAndHomeLocalization
import com.example.localization.TuboxStrings
import com.example.model.AppLanguage
import com.example.model.TuboxRoute
import com.example.model.YouDvdAnimationSettingsState
import com.example.model.YouTubeSettingSection
import com.example.security.OwnerSecretTapDetector
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.CountryEventAnimationOverlay
import com.example.ui.components.CustomUploadedAnimationOverlay
import com.example.ui.components.HomeBottomNavEntry
import com.example.ui.components.LocalYouDvdCustomLogoUri
import com.example.ui.components.LocalYouDvdStudioLogoEnabled
import com.example.ui.components.TuboxBrandMark
import com.example.ui.components.YouDvdBottomNavBar
import com.example.ui.components.YouDvdLogoAnimationOverlay
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.screens.*
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.ui.theme.BrandDeepBlack
import com.example.ui.theme.BrandNeonCyan
import com.example.ui.theme.BrandVibrantPurple
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxTheme
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val vm: TuboxViewModel = viewModel()
            val language by vm.language.collectAsStateWithLifecycle()
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()
            val textScale by vm.textScale.collectAsStateWithLifecycle()
            val appBrightness by vm.appBrightness.collectAsStateWithLifecycle()
            val animSettingsForLogo by vm.animationSettings.collectAsStateWithLifecycle(initialValue = YouDvdAnimationSettingsState())
            val countryEventsForLogo by vm.countryAnimationEvents.collectAsStateWithLifecycle()
            val viewerCountryForLogo by vm.viewerCountryCode.collectAsStateWithLifecycle()
            var scheduleTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

            LaunchedEffect(countryEventsForLogo) {
                while (true) {
                    val now = System.currentTimeMillis()
                    scheduleTickMs = now
                    val nextBoundary = CountryAnimationResolver.nextScheduleBoundaryMs(countryEventsForLogo, now)
                    val waitMs = if (nextBoundary != null) {
                        (nextBoundary - now).coerceIn(1_000L, 30_000L)
                    } else {
                        30_000L
                    }
                    kotlinx.coroutines.delay(waitMs)
                }
            }

            val effectiveBrandLogo = remember(
                viewerCountryForLogo,
                countryEventsForLogo,
                scheduleTickMs,
                animSettingsForLogo
            ) {
                CountryAnimationResolver.resolveEffectiveBrandLogo(
                    viewerCountryCode = viewerCountryForLogo,
                    events = countryEventsForLogo,
                    nowMs = scheduleTickMs,
                    settings = animSettingsForLogo
                )
            }

            LaunchedEffect(appBrightness) {
                val attrs = window.attributes
                attrs.screenBrightness = appBrightness.coerceIn(0.15f, 1.0f)
                window.attributes = attrs
            }

            val baseDensity = LocalDensity.current
            val scaledDensity = remember(baseDensity, textScale) {
                Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale * textScale.scaleFactor
                )
            }
            val layoutDir = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDir,
                LocalDensity provides scaledDensity,
                LocalYouDvdCustomLogoUri provides effectiveBrandLogo.activeLogoUri,
                LocalYouDvdStudioLogoEnabled provides animSettingsForLogo.logoTargetStudioAndLive
            ) {
                TuboxTheme(themeMode = themeMode) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        TuboxAppShell(vm = vm, scheduleTickMs = scheduleTickMs)
                        if (appBrightness < 0.99f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = ((1f - appBrightness) * 0.72f).coerceIn(0f, 0.62f)))
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class DrawerNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TuboxAppShell(
    vm: TuboxViewModel,
    scheduleTickMs: Long = System.currentTimeMillis(),
    secretTapClockMs: () -> Long = { SystemClock.uptimeMillis() }
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val language by vm.language.collectAsStateWithLifecycle()
    val strings = remember(language) { TuboxStrings.forLanguage(language) }
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val notifications by vm.myNotifications.collectAsStateWithLifecycle()
    val platformConfig by vm.platformConfig.collectAsStateWithLifecycle()
    val userSettings by vm.userSettings.collectAsStateWithLifecycle()
    val animationSettings by vm.animationSettings.collectAsStateWithLifecycle(initialValue = null)
    val countryAnimationEvents by vm.countryAnimationEvents.collectAsStateWithLifecycle()
    val viewerCountryCode by vm.viewerCountryCode.collectAsStateWithLifecycle()
    var openingAnimationDone by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(animationSettings) {
        val cfg = animationSettings
        if (cfg != null && (!cfg.openingAnimationEnabled || !cfg.animTargetAppOpening)) {
            openingAnimationDone = true
        }
    }

    val unreadCount = remember(notifications) { notifications.count { !it.isRead } }
    val animateNotificationBell = (animationSettings?.notificationAnimationEnabled == true) &&
        (animationSettings?.animTargetNotification == true) &&
        unreadCount > 0
    val notifBellScale = if (animateNotificationBell) {
        val notifTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "notif_bell_pulse")
        notifTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.14f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(950),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
            ),
            label = "notif_scale"
        ).value
    } else {
        1.0f
    }
    var inboxInitialPartnerId by remember { mutableStateOf<String?>(null) }
    var pendingShortDraftId by remember { mutableStateOf<String?>(null) }

    var showBreakReminderDialog by remember { mutableStateOf(false) }
    var breakTimerTick by remember { mutableIntStateOf(0) }
    var showBedtimeReminderDialog by remember { mutableStateOf(false) }
    var bedtimeDismissedThisSession by remember { mutableStateOf(false) }

    LaunchedEffect(userSettings.dailyBreakReminderMinutes, breakTimerTick) {
        val mins = userSettings.dailyBreakReminderMinutes
        if (mins > 0) {
            kotlinx.coroutines.delay(mins * 60_000L)
            showBreakReminderDialog = true
        }
    }

    LaunchedEffect(userSettings.bedtimeReminderEnabled) {
        if (!userSettings.bedtimeReminderEnabled) {
            showBedtimeReminderDialog = false
            return@LaunchedEffect
        }
        while (userSettings.bedtimeReminderEnabled && !bedtimeDismissedThisSession) {
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            if (hour >= 23 || hour < 5) {
                showBedtimeReminderDialog = true
                break
            }
            kotlinx.coroutines.delay(60_000L)
        }
    }

    LaunchedEffect(Unit) {
        vm.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000L)
            vm.recordScreenTimeHeartbeat(30L)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: TuboxRoute.HOME.route

    fun navigateTo(route: String) {
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            launchSingleTop = true
        }
    }

    val ownerSecretTapDetector = remember(navController, secretTapClockMs) {
        OwnerSecretTapDetector(
            clockMs = secretTapClockMs,
            onTriggered = {
                val activeRoute = navController.currentBackStackEntry?.destination?.route ?: TuboxRoute.HOME.route
                if (activeRoute == TuboxRoute.HOME.route) {
                    navigateTo(TuboxRoute.TUBOX_OWNER.route)
                }
            }
        )
    }

    val isBn = language == AppLanguage.BENGALI
    val homeStrings = remember(language) { LiveAndHomeLocalization.forLanguage(language) }
    val liveGov by vm.liveGovernanceConfig.collectAsStateWithLifecycle()
    val isAppOwner = currentUser?.isAppOwner == true
    val shortsAllowed = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        liveGov, platformConfig, LiveManagementFeatureKey.SHORT_VIDEO_SECTION, isAppOwner
    )
    val masterLiveAllowed = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        liveGov, platformConfig, LiveManagementFeatureKey.MASTER_LIVE, isAppOwner
    )
    val multiLiveAllowed = CompleteLivePermissionMatrix.isFeatureAllowedForActor(
        liveGov, platformConfig, LiveManagementFeatureKey.MULTI_GUEST_LIVE, isAppOwner
    )
    val anyLiveEnabled = masterLiveAllowed && (platformConfig.singleLiveEnabled || multiLiveAllowed || isAppOwner)

    val primaryBottomNav = buildList {
        add(HomeBottomNavEntry(TuboxRoute.HOME.route, strings.home))
        if (shortsAllowed) {
            add(HomeBottomNavEntry(TuboxRoute.SHORTS.route, strings.shortsTab))
        }
        add(HomeBottomNavEntry(TuboxRoute.VIDEO_UPLOAD.route, strings.uploadTab))
        add(HomeBottomNavEntry(TuboxRoute.SUBSCRIPTIONS.route, strings.subscriptionsTab))
        add(HomeBottomNavEntry(TuboxRoute.MY_CHANNEL.route, "My Channel"))
    }

    val browseDrawerItems = buildList {
        add(DrawerNavItem(TuboxRoute.LONG_VIDEOS.route, strings.longVideos, Icons.Filled.OndemandVideo))
        if (anyLiveEnabled) {
            add(DrawerNavItem(TuboxRoute.LIVE.route, strings.live, Icons.Filled.Podcasts))
        }
        add(DrawerNavItem(TuboxRoute.LIBRARY.route, homeStrings.navLibrary, Icons.Filled.VideoLibrary))
        add(DrawerNavItem(TuboxRoute.INBOX.route, strings.inbox, Icons.Filled.Inbox))
        if (platformConfig.adsEnabled) {
            add(DrawerNavItem(TuboxRoute.AD_PROMOTION.route, strings.adPromotion, Icons.Filled.Campaign))
        }
        add(DrawerNavItem(TuboxRoute.CREATOR_STUDIO.route, strings.creatorStudio, Icons.Filled.Dashboard))
    }

    val accountDrawerItems = buildList {
        add(DrawerNavItem(TuboxRoute.MY_ACCOUNT.route, strings.myAccount, Icons.Filled.AccountCircle))
        if (currentUser != null && myChannel == null) {
            add(DrawerNavItem(TuboxRoute.CHANNEL_CREATE.route, strings.createChannel, Icons.Filled.AddBox))
        }
        // Only show channel management features to users who have created a channel
        if (myChannel != null) {
            add(DrawerNavItem(TuboxRoute.CHANNEL_SETTINGS.route, strings.myChannel, Icons.Filled.VerifiedUser))
            add(DrawerNavItem(TuboxRoute.CHANNEL_PAYMENT_SETTINGS.route, strings.creatorPayment, Icons.Filled.Payments))
            add(DrawerNavItem(TuboxRoute.MONETIZATION.route, strings.monetization, Icons.Filled.MonetizationOn))
        }
        if (currentUser?.isAdmin == true) {
            add(DrawerNavItem(TuboxRoute.ADMIN_PANEL.route, strings.adminPanel, Icons.Filled.AdminPanelSettings))
        }
    }

    val isHomeScreen = currentRoute == TuboxRoute.HOME.route
    val secretQuietToken by ownerSecretTapDetector.quietWaitToken.collectAsStateWithLifecycle()
    LaunchedEffect(secretQuietToken, isHomeScreen) {
        if (secretQuietToken > 0L && isHomeScreen) {
            kotlinx.coroutines.delay(ownerSecretTapDetector.quietPeriodAfterFinalTapMs)
            if (isHomeScreen) {
                ownerSecretTapDetector.confirmQuietPeriodCompleted(secretQuietToken)
            }
        }
    }
    LaunchedEffect(isHomeScreen) {
        if (!isHomeScreen) {
            ownerSecretTapDetector.reset()
        }
    }
    val showBottomNavBar = currentRoute == TuboxRoute.HOME.route ||
        currentRoute == TuboxRoute.SUBSCRIPTIONS.route ||
        currentRoute == TuboxRoute.MY_CHANNEL.route ||
        currentRoute == TuboxRoute.LONG_VIDEOS.route ||
        currentRoute == TuboxRoute.LIBRARY.route ||
        currentRoute.startsWith("channel_page")
    val isWatchScreen = currentRoute.startsWith("watch_video") ||
        currentRoute.startsWith("settings_section") ||
        currentRoute == TuboxRoute.TIME_MANAGEMENT.route
    val isShortsScreen = currentRoute == TuboxRoute.SHORTS.route
    val isSearchScreen = currentRoute == TuboxRoute.SEARCH.route
    val isShortCreatorScreen = currentRoute == TuboxRoute.SHORT_CREATOR.route

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = isHomeScreen,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .testTag("drawer_brand_logo")
                    ) {
                        TuboxBrandMark()
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    browseDrawerItems.forEach { item ->
                        NavigationDrawerItem(
                            icon = {
                                Icon(
                                    item.icon,
                                    contentDescription = null
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationDrawerItemDefaults.colors(),
                            selected = currentRoute == item.route,
                            onClick = {
                                if (item.route == TuboxRoute.INBOX.route) inboxInitialPartnerId = null
                                if (item.route == TuboxRoute.SHORTS.route) vm.openShortSession(null)
                                navigateTo(item.route)
                            },
                            modifier = Modifier
                                .padding(NavigationDrawerItemDefaults.ItemPadding)
                                .testTag("drawer_item_${item.route}")
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    accountDrawerItems.forEach { item ->
                        NavigationDrawerItem(
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label) },
                            selected = currentRoute == item.route,
                            onClick = { navigateTo(item.route) },
                            modifier = Modifier
                                .padding(NavigationDrawerItemDefaults.ItemPadding)
                                .testTag("drawer_item_${item.route}")
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text(strings.settings, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        selected = currentRoute == TuboxRoute.SETTINGS.route,
                        onClick = { navigateTo(TuboxRoute.SETTINGS.route) },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_item_${TuboxRoute.SETTINGS.route}")
                    )
                }
            }
        }
    ) {
        val pageTitle = when {
            currentRoute == TuboxRoute.SHORTS.route -> strings.shortVideos
            currentRoute == TuboxRoute.LONG_VIDEOS.route -> strings.longVideos
            currentRoute == TuboxRoute.LIVE.route -> strings.live
            currentRoute == TuboxRoute.SUBSCRIPTIONS.route -> strings.subscriptions
            currentRoute == TuboxRoute.LIBRARY.route -> homeStrings.navLibrary
            currentRoute == TuboxRoute.INBOX.route -> strings.inbox
            currentRoute == TuboxRoute.MY_ACCOUNT.route -> strings.myAccount
            currentRoute == TuboxRoute.CHANNEL_CREATE.route -> strings.createChannel
            currentRoute == TuboxRoute.CHANNEL_SETTINGS.route -> strings.myChannel
            currentRoute == TuboxRoute.CHANNEL_PAYMENT_SETTINGS.route -> strings.creatorPayment
            currentRoute == TuboxRoute.MY_CHANNEL.route || currentRoute.startsWith("channel_page") -> strings.myChannelTab
            currentRoute == TuboxRoute.VIDEO_UPLOAD.route || currentRoute == TuboxRoute.STUDIO_VIDEO_UPLOAD.route -> strings.uploadVideo
            currentRoute == TuboxRoute.AD_PROMOTION.route -> strings.adPromotion
            currentRoute == TuboxRoute.CREATOR_STUDIO.route -> strings.creatorStudio
            currentRoute.startsWith("video_analytics") -> if (isBn) "ভিডিও অ্যানালিটিক্স" else "Video Analytics"
            currentRoute == TuboxRoute.MONETIZATION.route -> strings.monetization
            currentRoute == TuboxRoute.WITHDRAW_MONEY.route -> strings.creatorPayment
            currentRoute == TuboxRoute.TUBOX_OWNER.route -> if (isBn) "সতর্কতা" else "Warning"
            currentRoute == TuboxRoute.NOTIFICATIONS.route -> strings.notifications
            currentRoute == TuboxRoute.SETTINGS.route -> strings.settings
            currentRoute == TuboxRoute.ADMIN_PANEL.route -> strings.adminPanel
            else -> strings.appName
        }

        val isMonetizationScreen = currentRoute == TuboxRoute.MONETIZATION.route
        val isStudioLongUploadScreen = currentRoute == TuboxRoute.STUDIO_VIDEO_UPLOAD.route && platformConfig.videoUploadsEnabled
        val isAdPromotionScreen = currentRoute == TuboxRoute.AD_PROMOTION.route && platformConfig.adsEnabled

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = if (isShortsScreen || isSearchScreen || isShortCreatorScreen || isMonetizationScreen || isStudioLongUploadScreen || isAdPromotionScreen) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
            topBar = {
                if (!isWatchScreen && !isShortsScreen && !isSearchScreen && !isShortCreatorScreen && !isMonetizationScreen && !isStudioLongUploadScreen && !isAdPromotionScreen) {
                    if (isHomeScreen) {
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_compact_header")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 1200.dp)
                                ) {
                                    if (platformConfig.homeDateBannerEnabled) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 54.dp, end = 12.dp, top = 4.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            HomeDayDateHeaderBox(
                                                config = platformConfig,
                                                isBn = isBn
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .padding(horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("open_drawer_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Menu,
                                            contentDescription = stringResource(id = R.string.cd_menu_drawer),
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 2.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        TuboxBrandMark(
                                            compact = true,
                                            onDarkHeader = false,
                                            showLogo = animationSettings?.logoTargetHomeHeader ?: true,
                                            animateLogo = (animationSettings?.otherUiAnimationEnabled == true) &&
                                                (animationSettings?.animTargetHomeHeaderLogo == true),
                                            modifier = Modifier
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    if (isHomeScreen) {
                                                        ownerSecretTapDetector.registerTap()
                                                    }
                                                }
                                                .testTag("topbar_brand_icon_btn")
                                        )
                                    }
                                    IconButton(
                                        onClick = { navigateTo(TuboxRoute.SEARCH.route) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("topbar_search_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = stringResource(id = R.string.cd_search_videos),
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    IconButton(
                                        onClick = { navigateTo(TuboxRoute.NOTIFICATIONS.route) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("topbar_notifications_btn")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (unreadCount > 0) {
                                                    Badge(containerColor = TuboxCrimson, contentColor = Color.White) {
                                                        Text("$unreadCount")
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Notifications,
                                                contentDescription = stringResource(id = R.string.cd_notifications),
                                                tint = if (animateNotificationBell) TuboxCrimson else MaterialTheme.colorScheme.onBackground,
                                                modifier = Modifier.graphicsLayer {
                                                    scaleX = notifBellScale
                                                    scaleY = notifBellScale
                                                }
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { navigateTo(TuboxRoute.SETTINGS.route) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("topbar_settings_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = strings.settings,
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    }
                                }
                            }
                        }
                    } else {
                        TopAppBar(
                            title = {
                                Text(
                                    text = pageTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = {
                                        if (!navController.popBackStack()) {
                                            navigateTo(TuboxRoute.HOME.route)
                                        }
                                    },
                                    modifier = Modifier.testTag("topbar_back_btn")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(id = R.string.cd_back_navigation)
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { navigateTo(TuboxRoute.NOTIFICATIONS.route) },
                                    modifier = Modifier.testTag("topbar_notifications_btn")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadCount > 0) {
                                                Badge { Text("$unreadCount") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Filled.Notifications,
                                            contentDescription = stringResource(id = R.string.cd_notifications)
                                        )
                                    }
                                }
                                if (currentUser != null) {
                                    IconButton(
                                        onClick = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                                        modifier = Modifier.testTag("topbar_account_btn")
                                    ) {
                                        val u = currentUser!!
                                        val initialName = u.displayName.trim().ifBlank { u.email.trim() }.ifBlank { u.phoneNumber }
                                        ChannelAvatar(
                                            name = initialName,
                                            avatarUri = u.avatarUri,
                                            size = 32.dp
                                        )
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { navigateTo(TuboxRoute.MY_ACCOUNT.route) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                            .testTag("topbar_account_btn"),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Visibility,
                                            contentDescription = strings.registrationTopLabel,
                                            modifier = Modifier.size(20.dp),
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = strings.registrationTopLabel,
                                            fontSize = 10.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            },
            bottomBar = {
                if (showBottomNavBar) {
                    YouDvdBottomNavBar(
                        items = primaryBottomNav,
                        currentRoute = currentRoute,
                        currentUser = currentUser,
                        myChannel = myChannel,
                        onNavigate = { route ->
                            if (route == TuboxRoute.SHORTS.route) vm.openShortSession(null)
                            navigateTo(route)
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = TuboxRoute.HOME.route
                ) {
                    composable(TuboxRoute.HOME.route) {
                        HomeScreen(
                            vm = vm,
                            strings = strings,
                            onWatchVideo = { vidId -> navigateTo(TuboxRoute.watchVideo(vidId)) },
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                            onOpenShorts = {
                                vm.openShortSession(null)
                                navigateTo(TuboxRoute.SHORTS.route)
                            },
                            onOpenShortVideo = { vidId ->
                                vm.openShortSession(vidId)
                                navigateTo(TuboxRoute.SHORTS.route)
                            },
                            onOpenChannel = { chId -> navigateTo(TuboxRoute.channelPage(chId)) },
                            onOpenSettings = { navigateTo(TuboxRoute.SETTINGS.route) },
                            onOpenLiveRoom = { roomId ->
                                vm.selectLiveRoom(roomId)
                                navigateTo(TuboxRoute.LIVE.route)
                            },
                            onOpenMyChannel = { navigateTo(TuboxRoute.MY_CHANNEL.route) },
                            onOpenAnalytics = { navigateTo(TuboxRoute.CREATOR_STUDIO.route) },
                            onOpenHelp = { navigateTo(TuboxRoute.settingsSection(YouTubeSettingSection.HELP)) },
                            onOpenLongVideos = { navigateTo(TuboxRoute.LONG_VIDEOS.route) }
                        )
                    }
                    composable(TuboxRoute.SEARCH.route) {
                        SearchScreen(
                            vm = vm,
                            strings = strings,
                            onBack = {
                                if (!navController.popBackStack()) {
                                    navigateTo(TuboxRoute.HOME.route)
                                }
                            },
                            onWatchVideo = { vidId -> navigateTo(TuboxRoute.watchVideo(vidId)) },
                            onOpenShorts = {
                                vm.openShortSession(null)
                                navigateTo(TuboxRoute.SHORTS.route)
                            },
                            onOpenShortVideo = { vidId ->
                                vm.openShortSession(vidId)
                                navigateTo(TuboxRoute.SHORTS.route)
                            },
                            onOpenChannel = { chId -> navigateTo(TuboxRoute.channelPage(chId)) }
                        )
                    }
                    composable(TuboxRoute.SHORTS.route) {
                        if (!shortsAllowed) {
                            MasterFeatureDisabledNotice(
                                titleBn = "শর্টস ফিচার বন্ধ আছে",
                                titleEn = "Shorts Disabled",
                                detailBn = "অ্যাপের মালিক Live Management / মাস্টার কন্ট্রোল থেকে Shorts সাময়িকভাবে বন্ধ বা পরীক্ষাধীন রেখেছেন।",
                                onBackHome = { navigateTo(TuboxRoute.HOME.route) }
                            )
                        } else {
                            ShortVideosScreen(
                                vm = vm,
                                strings = strings,
                                onOpenVideoDetail = { vidId -> navigateTo(TuboxRoute.watchVideo(vidId)) },
                                onBackToHome = {
                                    if (!navController.popBackStack()) {
                                        navigateTo(TuboxRoute.HOME.route)
                                    }
                                },
                                onOpenChannel = { chId -> navigateTo(TuboxRoute.channelPage(chId)) },
                                onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                                onOpenRemixUpload = {
                                    if (!shortsAllowed) {
                                        vm.notifySignInRequired(
                                            if (isBn) "শর্টস ফিচার সাময়িকভাবে বন্ধ আছে।"
                                            else "Shorts creation is currently disabled."
                                        )
                                    } else {
                                        pendingShortDraftId = null
                                        navigateTo(TuboxRoute.SHORT_CREATOR.route)
                                    }
                                },
                                onOpenTimeManagement = {
                                    navigateTo(TuboxRoute.TIME_MANAGEMENT.route)
                                }
                            )
                        }
                    }
                    composable(TuboxRoute.LONG_VIDEOS.route) {
                        LongVideosScreen(
                            vm = vm,
                            strings = strings,
                            onWatchVideo = { vidId -> navigateTo(TuboxRoute.watchVideo(vidId)) },
                            onOpenChannel = { chId -> navigateTo(TuboxRoute.channelPage(chId)) },
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                            onOpenSettings = { navigateTo(TuboxRoute.SETTINGS.route) }
                        )
                    }
                    composable(TuboxRoute.LIVE.route) {
                        if (!anyLiveEnabled) {
                            MasterFeatureDisabledNotice(
                                titleBn = "লাইভ স্ট্রিমিং বন্ধ আছে",
                                titleEn = "Live Streaming Disabled",
                                detailBn = "অ্যাপের মালিক মাস্টার কন্ট্রোল থেকে Live ফিচারটি বন্ধ রেখেছেন।",
                                onBackHome = { navigateTo(TuboxRoute.HOME.route) }
                            )
                        } else {
                            LiveStreamingScreen(
                                vm = vm,
                                strings = strings,
                                onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                                onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) }
                            )
                        }
                    }
                    composable(TuboxRoute.SUBSCRIPTIONS.route) {
                        SubscriptionsScreen(
                            vm = vm,
                            strings = strings,
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                            onMessageChannelOwner = { ownerId ->
                                inboxInitialPartnerId = ownerId
                                navigateTo(TuboxRoute.INBOX.route)
                            },
                            onOpenChannel = { chId -> navigateTo(TuboxRoute.channelPage(chId)) },
                            onWatchLive = { roomId ->
                                vm.selectLiveRoom(roomId)
                                navigateTo(TuboxRoute.LIVE.route)
                            }
                        )
                    }
                    composable(TuboxRoute.LIBRARY.route) {
                        LibraryScreen(
                            vm = vm,
                            strings = strings,
                            onWatchVideo = { vidId -> navigateTo(TuboxRoute.watchVideo(vidId)) },
                            onOpenShortVideo = { vidId ->
                                vm.openShortSession(vidId)
                                navigateTo(TuboxRoute.SHORTS.route)
                            },
                            onOpenLongVideos = { navigateTo(TuboxRoute.LONG_VIDEOS.route) },
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) }
                        )
                    }
                    composable(TuboxRoute.INBOX.route) {
                        InboxScreen(
                            vm = vm,
                            strings = strings,
                            initialRecipientUserId = inboxInitialPartnerId,
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) }
                        )
                    }
                    composable(TuboxRoute.MY_ACCOUNT.route) {
                        MyAccountScreen(
                            vm = vm,
                            strings = strings,
                            onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) },
                            onOpenMyChannel = { navigateTo(TuboxRoute.MY_CHANNEL.route) },
                            onOpenAdminPanel = { navigateTo(TuboxRoute.ADMIN_PANEL.route) },
                            onWatchVideo = { vidId -> navigateTo(TuboxRoute.watchVideo(vidId)) },
                            onOpenHome = { navigateTo(TuboxRoute.HOME.route) }
                        )
                    }
                    composable(TuboxRoute.CHANNEL_CREATE.route) {
                        ChannelCreateScreen(
                            vm = vm,
                            strings = strings,
                            onChannelCreated = { navigateTo(TuboxRoute.MY_CHANNEL.route) },
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) }
                        )
                    }
                    composable(TuboxRoute.CHANNEL_SETTINGS.route) {
                        ChannelSettingsVerificationScreen(
                            vm = vm,
                            strings = strings,
                            onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) },
                            onOpenChannelPage = { navigateTo(TuboxRoute.MY_CHANNEL.route) },
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                            onOpenPaymentSettings = { navigateTo(TuboxRoute.CHANNEL_PAYMENT_SETTINGS.route) }
                        )
                    }
                    composable(TuboxRoute.CHANNEL_PAYMENT_SETTINGS.route) {
                        ChannelPaymentSettingsScreen(
                            vm = vm,
                            strings = strings,
                            onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) },
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) }
                        )
                    }
                    composable(TuboxRoute.MY_CHANNEL.route) {
                        ChannelPageScreen(
                            channelId = null,
                            vm = vm,
                            strings = strings,
                            onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) },
                            onUploadVideo = { navigateTo(TuboxRoute.STUDIO_VIDEO_UPLOAD.route) },
                            onOpenStudio = { navigateTo(TuboxRoute.CREATOR_STUDIO.route) },
                            onWatchVideo = { vidId -> navigateTo(TuboxRoute.watchVideo(vidId)) },
                            onOpenShortVideo = { vidId ->
                                vm.openShortSession(vidId)
                                navigateTo(TuboxRoute.SHORTS.route)
                            },
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                            onMessageCreator = { ownerId ->
                                inboxInitialPartnerId = ownerId
                                navigateTo(TuboxRoute.INBOX.route)
                            },
                            onOpenChannelSettings = { navigateTo(TuboxRoute.CHANNEL_SETTINGS.route) },
                            onOpenPaymentSettings = { navigateTo(TuboxRoute.CHANNEL_PAYMENT_SETTINGS.route) },
                            onOpenLive = { roomId ->
                                vm.selectLiveRoom(roomId)
                                navigateTo(TuboxRoute.LIVE.route)
                            },
                            onOpenMonetization = { navigateTo(TuboxRoute.MONETIZATION.route) }
                        )
                    }
                    composable(
                        route = TuboxRoute.CHANNEL_PAGE.route,
                        arguments = listOf(navArgument("channelId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val chId = backStackEntry.arguments?.getString("channelId").orEmpty()
                        ChannelPageScreen(
                            channelId = chId,
                            vm = vm,
                            strings = strings,
                            onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) },
                            onUploadVideo = { navigateTo(TuboxRoute.STUDIO_VIDEO_UPLOAD.route) },
                            onOpenStudio = { navigateTo(TuboxRoute.CREATOR_STUDIO.route) },
                            onWatchVideo = { vidId -> navigateTo(TuboxRoute.watchVideo(vidId)) },
                            onOpenShortVideo = { vidId ->
                                vm.openShortSession(vidId)
                                navigateTo(TuboxRoute.SHORTS.route)
                            },
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                            onMessageCreator = { ownerId ->
                                inboxInitialPartnerId = ownerId
                                navigateTo(TuboxRoute.INBOX.route)
                            },
                            onOpenChannelSettings = { navigateTo(TuboxRoute.CHANNEL_SETTINGS.route) },
                            onOpenPaymentSettings = { navigateTo(TuboxRoute.CHANNEL_PAYMENT_SETTINGS.route) },
                            onOpenLive = { roomId ->
                                vm.selectLiveRoom(roomId)
                                navigateTo(TuboxRoute.LIVE.route)
                            },
                            onOpenMonetization = { navigateTo(TuboxRoute.MONETIZATION.route) }
                        )
                    }
                    composable(TuboxRoute.VIDEO_UPLOAD.route) {
                        if (!platformConfig.videoUploadsEnabled && !platformConfig.shortsEnabled && !anyLiveEnabled) {
                            MasterFeatureDisabledNotice(
                                titleBn = "তৈরি ও আপলোড বন্ধ আছে",
                                titleEn = "Creation Disabled",
                                detailBn = "অ্যাপের মালিক মাস্টার কন্ট্রোল থেকে ভিডিও, শর্টস ও লাইভ আপলোড সাময়িকভাবে বন্ধ রেখেছেন।",
                                onBackHome = { navigateTo(TuboxRoute.HOME.route) }
                            )
                        } else {
                            PlusCreationHubScreen(
                                vm = vm,
                                strings = strings,
                                onOpenShortCreator = { draftId ->
                                    pendingShortDraftId = draftId
                                    navigateTo(TuboxRoute.SHORT_CREATOR.route)
                                },
                                onOpenLiveStreaming = { navigateTo(TuboxRoute.LIVE.route) },
                                onLongUploaded = { navigateTo(TuboxRoute.MY_CHANNEL.route) },
                                onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) }
                            )
                        }
                    }
                    composable(TuboxRoute.SHORT_CREATOR.route) {
                        if (!platformConfig.shortsEnabled) {
                            MasterFeatureDisabledNotice(
                                titleBn = "শর্টস তৈরি বন্ধ আছে",
                                titleEn = "Shorts Creation Disabled",
                                detailBn = "অ্যাপের মালিক মাস্টার কন্ট্রোল থেকে Shorts সাময়িকভাবে বন্ধ রেখেছেন।",
                                onBackHome = { navigateTo(TuboxRoute.HOME.route) }
                            )
                        } else {
                            ShortVideoCreatorScreen(
                                vm = vm,
                                initialDraftId = pendingShortDraftId,
                                onCloseCreator = {
                                    pendingShortDraftId = null
                                    if (!navController.popBackStack()) {
                                        navigateTo(TuboxRoute.HOME.route)
                                    }
                                },
                                onPublishedNavigateToShorts = {
                                    pendingShortDraftId = null
                                    vm.openShortSession(null)
                                    navigateTo(TuboxRoute.SHORTS.route)
                                },
                                onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                                onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) }
                            )
                        }
                    }
                    composable(TuboxRoute.STUDIO_VIDEO_UPLOAD.route) {
                        if (!platformConfig.videoUploadsEnabled) {
                            MasterFeatureDisabledNotice(
                                titleBn = "ভিডিও আপলোড বন্ধ আছে",
                                titleEn = "Video Upload Disabled",
                                detailBn = "অ্যাপের মালিক মাস্টার কন্ট্রোল থেকে লং ভিডিও আপলোড সাময়িকভাবে বন্ধ রেখেছেন।",
                                onBackHome = { navigateTo(TuboxRoute.HOME.route) }
                            )
                        } else {
                            VideoUploadScreen(
                                vm = vm,
                                strings = strings,
                                onUploaded = { navigateTo(TuboxRoute.MY_CHANNEL.route) },
                                onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) },
                                allowShortUpload = false,
                                studioContext = true,
                                longOnlyStrict = true,
                                onBackClick = { navController.popBackStack() },
                                onHomeClick = { navigateTo(TuboxRoute.HOME.route) }
                            )
                        }
                    }
                    composable(TuboxRoute.AD_PROMOTION.route) {
                        if (!platformConfig.adsEnabled) {
                            MasterFeatureDisabledNotice(
                                titleBn = "বিজ্ঞাপন ফিচার বন্ধ আছে",
                                titleEn = "Advertisement Disabled",
                                detailBn = "অ্যাপের মালিক মাস্টার কন্ট্রোল থেকে বিজ্ঞাপন প্রচার ব্যবস্থা বন্ধ রেখেছেন।",
                                onBackHome = { navigateTo(TuboxRoute.HOME.route) }
                            )
                        } else {
                            AdPromotionScreen(
                                vm = vm,
                                strings = strings,
                                onBack = {
                                    if (!navController.popBackStack()) {
                                        navigateTo(TuboxRoute.HOME.route)
                                    }
                                }
                            )
                        }
                    }
                    composable(TuboxRoute.CREATOR_STUDIO.route) {
                        CreatorStudioScreen(
                            vm = vm,
                            strings = strings,
                            onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) },
                            onUploadVideo = { navigateTo(TuboxRoute.STUDIO_VIDEO_UPLOAD.route) },
                            onOpenVideoAnalytics = { vidId -> navigateTo(TuboxRoute.videoAnalytics(vidId)) },
                            onOpenMonetization = { navigateTo(TuboxRoute.MONETIZATION.route) },
                            onOpenInbox = { navigateTo(TuboxRoute.INBOX.route) },
                            onOpenLive = { navigateTo(TuboxRoute.LIVE.route) },
                            onWatchVideo = { vidId -> navigateTo(TuboxRoute.watchVideo(vidId)) },
                            onOpenWithdraw = { navigateTo(TuboxRoute.CHANNEL_PAYMENT_SETTINGS.route) }
                        )
                    }
                    composable(
                        route = TuboxRoute.VIDEO_ANALYTICS.route,
                        arguments = listOf(navArgument("videoId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val vidId = backStackEntry.arguments?.getString("videoId").orEmpty()
                        VideoAnalyticsScreen(videoId = vidId, vm = vm)
                    }
                    composable(TuboxRoute.MONETIZATION.route) {
                        MonetizationScreen(
                            vm = vm,
                            strings = strings,
                            onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(TuboxRoute.WITHDRAW_MONEY.route) {
                        WithdrawMoneyScreen(
                            vm = vm,
                            strings = strings,
                            onCreateChannel = { navigateTo(TuboxRoute.CHANNEL_CREATE.route) },
                            onOpenPaymentSettings = { navigateTo(TuboxRoute.CHANNEL_PAYMENT_SETTINGS.route) },
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) }
                        )
                    }
                    composable(TuboxRoute.TUBOX_OWNER.route) {
                        TuboxOwnerScreen(vm = vm, strings = strings)
                    }
                    composable(TuboxRoute.NOTIFICATIONS.route) {
                        NotificationsScreen(vm = vm, strings = strings)
                    }
                    composable(TuboxRoute.SETTINGS.route) {
                        SettingsScreen(
                            vm = vm,
                            strings = strings,
                            onOpenSettingSection = { sec -> navigateTo(TuboxRoute.settingsSection(sec)) },
                            onOpenChannelVerification = {
                                if (myChannel != null) {
                                    navigateTo(TuboxRoute.CHANNEL_SETTINGS.route)
                                } else {
                                    navigateTo(TuboxRoute.CHANNEL_CREATE.route)
                                }
                            }
                        )
                    }
                    composable(
                        route = TuboxRoute.SETTINGS_SECTION.route,
                        arguments = listOf(navArgument("section") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val secName = backStackEntry.arguments?.getString("section").orEmpty()
                        val section = runCatching { YouTubeSettingSection.valueOf(secName) }
                            .getOrDefault(YouTubeSettingSection.GENERAL)
                        YouTubeSettingsDetailScreen(
                            section = section,
                            vm = vm,
                            strings = strings,
                            onBack = { navController.popBackStack() },
                            onOpenAccount = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                            onOpenNotifications = { navigateTo(TuboxRoute.NOTIFICATIONS.route) },
                            onOpenInbox = { navigateTo(TuboxRoute.INBOX.route) },
                            onWatchVideo = { vidId -> navigateTo(TuboxRoute.watchVideo(vidId)) },
                            onSearchQuery = { q ->
                                vm.updateSearchRequest { it.copy(query = q) }
                                navigateTo(TuboxRoute.SEARCH.route)
                            }
                        )
                    }
                    composable(TuboxRoute.ADMIN_PANEL.route) {
                        AdminPanelScreen(vm = vm, strings = strings)
                    }
                    composable(TuboxRoute.TIME_MANAGEMENT.route) {
                        TimeManagementDashboardScreen(
                            vm = vm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = TuboxRoute.WATCH_VIDEO.route,
                        arguments = listOf(navArgument("videoId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val vidId = backStackEntry.arguments?.getString("videoId").orEmpty()
                        VideoWatchScreen(
                            videoId = vidId,
                            vm = vm,
                            strings = strings,
                            onBack = { navController.popBackStack() },
                            onOpenSignIn = { navigateTo(TuboxRoute.MY_ACCOUNT.route) },
                            onMessageCreator = { ownerId ->
                                inboxInitialPartnerId = ownerId
                                navigateTo(TuboxRoute.INBOX.route)
                            },
                            onOpenChannel = { chId -> navigateTo(TuboxRoute.channelPage(chId)) },
                            onOpenTimeManagement = { navigateTo(TuboxRoute.TIME_MANAGEMENT.route) }
                        )
                    }
                }
            }
        }
    }

    if (showBreakReminderDialog) {
        AlertDialog(
            onDismissRequest = {
                showBreakReminderDialog = false
                breakTimerTick++
            },
            icon = { Icon(Icons.Filled.Schedule, contentDescription = null, tint = TuboxAmber) },
            title = { Text(if (isBn) "বিরতি নেওয়ার সময়" else "Time to Take a Break") },
            text = {
                Text(
                    if (isBn) {
                        "আপনি টানা ${userSettings.dailyBreakReminderMinutes} মিনিট ধরে ভিডিও দেখছেন। চোখের বিশ্রামের জন্য একটু বিরতি নিন।"
                    } else {
                        "You have been watching for ${userSettings.dailyBreakReminderMinutes} minutes. Consider resting your eyes."
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    showBreakReminderDialog = false
                    breakTimerTick++
                }) {
                    Text(if (isBn) "রিমাইন্ডার রিসেট" else "Reset Timer")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBreakReminderDialog = false
                }) {
                    Text(if (isBn) "বন্ধ করুন" else "Dismiss")
                }
            }
        )
    }

    if (showBedtimeReminderDialog) {
        AlertDialog(
            onDismissRequest = {
                showBedtimeReminderDialog = false
                bedtimeDismissedThisSession = true
            },
            icon = { Icon(Icons.Filled.Bedtime, contentDescription = null, tint = TuboxCrimson) },
            title = { Text(if (isBn) "ঘুমানোর সময় হয়েছে" else "Bedtime Reminder") },
            text = {
                Text(
                    if (isBn) {
                        "এখন গভীর রাত। আপনার টাইম ম্যানেজমেন্ট সেটিংস অনুযায়ী ভিডিও দেখা থামিয়ে ঘুমানোর পরামর্শ দেওয়া হচ্ছে।"
                    } else {
                        "It is late at night. Your Bedtime Reminder suggests pausing playback for rest."
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    showBedtimeReminderDialog = false
                    bedtimeDismissedThisSession = true
                }) {
                    Text(if (isBn) "ঠিক আছে" else "Got It")
                }
            }
        )
    }

    val activeAnimSettings = animationSettings
    if (!openingAnimationDone) {
        if (activeAnimSettings == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BrandDeepBlack),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    BrandLogoImage(
                        contentDescription = stringResource(id = R.string.cd_tubox_logo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(26.dp))
                    )
                    CircularProgressIndicator(
                        color = BrandNeonCyan,
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.5.dp
                    )
                }
            }
        } else if (activeAnimSettings.openingAnimationEnabled && activeAnimSettings.animTargetAppOpening) {
            val resolvedOpening = remember(
                viewerCountryCode,
                countryAnimationEvents,
                scheduleTickMs,
                activeAnimSettings
            ) {
                CountryAnimationResolver.resolveActiveOpeningAnimation(
                    viewerCountryCode = viewerCountryCode,
                    events = countryAnimationEvents,
                    nowMs = scheduleTickMs,
                    settings = activeAnimSettings
                )
            }
            when (resolvedOpening) {
                is ResolvedOpeningAnimation.CountryEventAnimation -> {
                    CountryEventAnimationOverlay(
                        event = resolvedOpening.event,
                        durationMs = resolvedOpening.durationMs,
                        isBn = isBn,
                        onFinished = { openingAnimationDone = true }
                    )
                }
                is ResolvedOpeningAnimation.CustomUploadedAnimation -> {
                    CustomUploadedAnimationOverlay(
                        mediaUri = resolvedOpening.mediaUri,
                        mediaType = resolvedOpening.mediaType,
                        durationMs = resolvedOpening.durationMs,
                        customLogoUri = resolvedOpening.customLogoUri,
                        showLogoEmblem = activeAnimSettings.logoTargetOpeningAnimation,
                        isBn = isBn,
                        onFinished = { openingAnimationDone = true }
                    )
                }
                is ResolvedOpeningAnimation.StandardLogoAnimation -> {
                    YouDvdLogoAnimationOverlay(
                        style = resolvedOpening.style,
                        durationMs = resolvedOpening.durationMs,
                        customLogoUri = resolvedOpening.customLogoUri,
                        showLogoEmblem = activeAnimSettings.logoTargetOpeningAnimation,
                        onFinished = { openingAnimationDone = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun MasterFeatureDisabledNotice(
    titleBn: String,
    titleEn: String,
    detailBn: String,
    onBackHome: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = titleEn,
            tint = TuboxCrimson,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(titleBn, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(detailBn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onBackHome,
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("feature_disabled_home_btn")
        ) {
            Text("হোমে ফিরে যান")
        }
    }
}

