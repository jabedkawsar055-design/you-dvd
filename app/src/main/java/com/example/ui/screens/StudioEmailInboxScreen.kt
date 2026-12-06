package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.StudioInboxMessageEntity
import com.example.data.local.StudioInboxOwnerStateEntity
import com.example.data.local.UserEntity
import com.example.inbox.*
import com.example.model.AppLanguage
import com.example.ui.components.ChannelAvatar
import com.example.ui.viewmodel.TuboxViewModel
import kotlinx.coroutines.launch

@Composable
fun StudioEmailInboxScreen(
    vm: TuboxViewModel,
    onBack: () -> Unit,
    onOpenSignIn: () -> Unit,
    onCreateChannel: () -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenUpload: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenPayment: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onFixProblem: (StudioInboxFixTarget, String) -> Unit
) {
    val language by vm.language.collectAsStateWithLifecycle()
    val isBn = language == AppLanguage.BENGALI
    val currentUser by vm.currentUser.collectAsStateWithLifecycle()
    val myChannel by vm.myChannel.collectAsStateWithLifecycle()
    val messages by vm.myStudioInboxMessages.collectAsStateWithLifecycle()
    val ownerState by vm.myStudioInboxOwnerState.collectAsStateWithLifecycle()
    val counts by vm.studioInboxCounts.collectAsStateWithLifecycle()
    val notificationUnread by vm.unreadNotificationCount.collectAsStateWithLifecycle()

    LaunchedEffect(currentUser?.id) {
        if (!currentUser?.id.isNullOrBlank()) {
            vm.recordStudioInboxViewed()
        }
    }

    StudioEmailInboxContent(
        currentUser = currentUser,
        myChannel = myChannel,
        messages = messages,
        counts = counts,
        ownerState = ownerState,
        notificationUnreadCount = notificationUnread,
        isBn = isBn,
        onToggleLanguage = {
            vm.setLanguage(if (isBn) AppLanguage.ENGLISH else AppLanguage.BENGALI)
        },
        onRefresh = { vm.syncMyStudioInbox() },
        onMarkRead = { id, read -> vm.markStudioInboxMessageRead(id, read) },
        onToggleImportant = { id, imp -> vm.toggleStudioInboxMessageImportant(id, imp) },
        onToggleArchived = { id, arch -> vm.setStudioInboxMessageArchived(id, arch) },
        onDeleteMessage = { id -> vm.deleteStudioInboxMessage(id) },
        onBack = onBack,
        onOpenSignIn = onOpenSignIn,
        onCreateChannel = onCreateChannel,
        onOpenDashboard = onOpenDashboard,
        onOpenAnalytics = onOpenAnalytics,
        onOpenUpload = onOpenUpload,
        onOpenNotifications = onOpenNotifications,
        onOpenPayment = onOpenPayment,
        onOpenChannelSettings = onOpenChannelSettings,
        onOpenHelp = onOpenHelp,
        onLogout = {
            vm.signOut()
            onBack()
        },
        onFixProblem = onFixProblem
    )
}

@Composable
fun StudioEmailInboxContent(
    currentUser: UserEntity?,
    myChannel: ChannelEntity?,
    messages: List<StudioInboxMessageEntity>,
    counts: StudioInboxFilterCounts,
    ownerState: StudioInboxOwnerStateEntity?,
    notificationUnreadCount: Int,
    isBn: Boolean,
    onToggleLanguage: () -> Unit,
    onRefresh: () -> Unit,
    onMarkRead: (String, Boolean) -> Unit,
    onToggleImportant: (String, Boolean) -> Unit,
    onToggleArchived: (String, Boolean) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onBack: () -> Unit,
    onOpenSignIn: () -> Unit,
    onCreateChannel: () -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenUpload: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenPayment: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onLogout: () -> Unit,
    onFixProblem: (StudioInboxFixTarget, String) -> Unit
) {
    val strings = remember(isBn) { StudioInboxLocalization.get(isBn) }
    var selectedBucket by remember { mutableStateOf(StudioInboxCategoryBucket.ALL) }
    var selectedTypeFilter by remember { mutableStateOf<StudioInboxMessageType?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var unreadOnly by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }
    var dateRangeFilter by remember { mutableStateOf(StudioInboxDateRangeFilter.ALL_TIME) }
    var selectedMessageId by remember { mutableStateOf<String?>(null) }

    var showTypeMenu by remember { mutableStateOf(false) }
    var showDateMenu by remember { mutableStateOf(false) }

    val filteredMessages = remember(
        messages,
        selectedBucket,
        selectedTypeFilter,
        searchQuery,
        unreadOnly,
        showArchived,
        dateRangeFilter
    ) {
        StudioInboxEngine.filterMessages(
            messages = messages,
            bucket = selectedBucket,
            messageTypeFilter = selectedTypeFilter,
            searchQuery = searchQuery,
            unreadOnly = unreadOnly,
            showArchived = showArchived,
            dateRange = dateRangeFilter
        )
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(InboxBgSurface)
            .testTag("studio_email_inbox_screen")
    ) {
        val isWide = maxWidth >= 840.dp

        val selectedMessage = remember(filteredMessages, messages, selectedMessageId, isWide) {
            val found = filteredMessages.firstOrNull { it.id == selectedMessageId }
                ?: messages.firstOrNull { it.id == selectedMessageId }
            if (found != null) found else if (isWide) filteredMessages.firstOrNull() else null
        }

        val showMobileDetail = !isWide && selectedMessage != null

        if (showMobileDetail) {
            BackHandler {
                selectedMessageId = null
            }
        }

        val selectAndRead: (StudioInboxMessageEntity) -> Unit = { msg ->
            selectedMessageId = msg.id
            if (!msg.isRead) {
                onMarkRead(msg.id, true)
            }
        }

        val mainContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(InboxBgSurface)
            ) {
                StudioInboxTopHeader(
                    strings = strings,
                    isBn = isBn,
                    showMenuButton = !isWide,
                    unreadNotifications = notificationUnreadCount,
                    userName = currentUser?.displayName ?: myChannel?.name ?: "Creator",
                    avatarUri = myChannel?.avatarUri?.ifBlank { currentUser?.avatarUri.orEmpty() } ?: currentUser?.avatarUri.orEmpty(),
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onOpenNotifications = onOpenNotifications,
                    onToggleLanguage = onToggleLanguage
                )

                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (isWide) {
                        StudioInboxLeftSidebar(
                            strings = strings,
                            unreadCount = counts.unread,
                            onOpenDashboard = onOpenDashboard,
                            onOpenAnalytics = onOpenAnalytics,
                            onOpenUpload = onOpenUpload,
                            onOpenNotifications = onOpenNotifications,
                            onOpenPayment = onOpenPayment,
                            onOpenChannelSettings = onOpenChannelSettings,
                            onOpenHelp = onOpenHelp,
                            onLogout = onLogout,
                            modifier = Modifier
                                .width(214.dp)
                                .fillMaxHeight()
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (currentUser == null) {
                            StudioInboxAuthPromptCard(
                                isBn = isBn,
                                onOpenSignIn = onOpenSignIn
                            )
                        } else {
                            // Purple Banner Header
                            StudioInboxBannerHeader(
                                strings = strings,
                                onRefresh = onRefresh
                            )

                            // 4 Category Filter Cards matching mockup
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StudioFilterBucketCard(
                                    label = strings.allMessagesLabel,
                                    count = counts.all,
                                    icon = Icons.Filled.Email,
                                    selected = selectedBucket == StudioInboxCategoryBucket.ALL,
                                    accentColor = InboxBlueInfo,
                                    pastelBg = Color(0xFFEBF3FF),
                                    onClick = { selectedBucket = StudioInboxCategoryBucket.ALL },
                                    modifier = Modifier.weight(1f).testTag("inbox_filter_all")
                                )
                                StudioFilterBucketCard(
                                    label = strings.warningsLabel,
                                    count = counts.warning,
                                    icon = Icons.Filled.Warning,
                                    selected = selectedBucket == StudioInboxCategoryBucket.WARNING,
                                    accentColor = InboxRedAlert,
                                    pastelBg = Color(0xFFFFE5E8),
                                    onClick = { selectedBucket = StudioInboxCategoryBucket.WARNING },
                                    modifier = Modifier.weight(1f).testTag("inbox_filter_warning")
                                )
                                StudioFilterBucketCard(
                                    label = strings.informationLabel,
                                    count = counts.info,
                                    icon = Icons.Filled.Info,
                                    selected = selectedBucket == StudioInboxCategoryBucket.INFO,
                                    accentColor = Color(0xFF1D4ED8),
                                    pastelBg = Color(0xFFE0ECFF),
                                    onClick = { selectedBucket = StudioInboxCategoryBucket.INFO },
                                    modifier = Modifier.weight(1f).testTag("inbox_filter_info")
                                )
                                StudioFilterBucketCard(
                                    label = strings.importantLabel,
                                    count = counts.important,
                                    icon = Icons.Filled.Star,
                                    selected = selectedBucket == StudioInboxCategoryBucket.IMPORTANT,
                                    accentColor = Color(0xFF7E22CE),
                                    pastelBg = Color(0xFFF3E8FF),
                                    onClick = { selectedBucket = StudioInboxCategoryBucket.IMPORTANT },
                                    modifier = Modifier.weight(1f).testTag("inbox_filter_important")
                                )
                            }

                            // Search & Filter Strip
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text(strings.searchPlaceholder, fontSize = 12.sp) },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Filled.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = InboxCardWhite,
                                        unfocusedContainerColor = InboxCardWhite
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("studio_inbox_search_input")
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = unreadOnly,
                                        onClick = { unreadOnly = !unreadOnly },
                                        label = { Text("${strings.unreadOnlyChip} (${counts.unread})", fontSize = 11.sp) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.MarkEmailUnread, contentDescription = null, modifier = Modifier.size(15.dp))
                                        },
                                        modifier = Modifier.testTag("inbox_chip_unread_only")
                                    )
                                    FilterChip(
                                        selected = showArchived,
                                        onClick = { showArchived = !showArchived },
                                        label = { Text("${strings.archivedChip} (${counts.archived})", fontSize = 11.sp) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(15.dp))
                                        },
                                        modifier = Modifier.testTag("inbox_chip_archived")
                                    )
                                    Box {
                                        FilterChip(
                                            selected = dateRangeFilter != StudioInboxDateRangeFilter.ALL_TIME,
                                            onClick = { showDateMenu = true },
                                            label = { Text(dateRangeFilter.label(isBn), fontSize = 11.sp) },
                                            leadingIcon = {
                                                Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(15.dp))
                                            },
                                            modifier = Modifier.testTag("inbox_chip_date_range")
                                        )
                                        DropdownMenu(expanded = showDateMenu, onDismissRequest = { showDateMenu = false }) {
                                            StudioInboxDateRangeFilter.entries.forEach { range ->
                                                DropdownMenuItem(
                                                    text = { Text(range.label(isBn)) },
                                                    onClick = {
                                                        dateRangeFilter = range
                                                        showDateMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Box {
                                        FilterChip(
                                            selected = selectedTypeFilter != null,
                                            onClick = { showTypeMenu = true },
                                            label = {
                                                Text(
                                                    selectedTypeFilter?.label(isBn) ?: strings.allTypesChip,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(15.dp))
                                            },
                                            modifier = Modifier.testTag("inbox_chip_message_type")
                                        )
                                        DropdownMenu(expanded = showTypeMenu, onDismissRequest = { showTypeMenu = false }) {
                                            DropdownMenuItem(
                                                text = { Text(strings.allTypesChip) },
                                                onClick = {
                                                    selectedTypeFilter = null
                                                    showTypeMenu = false
                                                }
                                            )
                                            StudioInboxMessageType.entries.forEach { type ->
                                                DropdownMenuItem(
                                                    text = { Text(type.label(isBn)) },
                                                    onClick = {
                                                        selectedTypeFilter = type
                                                        showTypeMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    if (myChannel == null) {
                                        AssistChip(
                                            onClick = onCreateChannel,
                                            label = { Text(if (isBn) "চ্যানেল খুলুন" else "Create Channel", fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }

                            // Master-Detail Responsive Body
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                if (isWide) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        StudioInboxListPane(
                                            messages = filteredMessages,
                                            selectedId = selectedMessage?.id,
                                            strings = strings,
                                            isBn = isBn,
                                            onSelectMessage = selectAndRead,
                                            modifier = Modifier
                                                .weight(0.45f)
                                                .fillMaxHeight()
                                                .testTag("studio_inbox_master_list")
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(0.55f)
                                                .fillMaxHeight()
                                                .verticalScroll(rememberScrollState())
                                                .testTag("studio_inbox_detail_pane")
                                        ) {
                                            StudioMessageDetailCard(
                                                message = selectedMessage,
                                                strings = strings,
                                                isBn = isBn,
                                                showBackButton = false,
                                                onBackToList = {},
                                                onToggleRead = { m, r -> onMarkRead(m.id, r) },
                                                onToggleImportant = { m, imp -> onToggleImportant(m.id, imp) },
                                                onToggleArchived = { m, arch -> onToggleArchived(m.id, arch) },
                                                onDelete = { m ->
                                                    onDeleteMessage(m.id)
                                                    if (selectedMessageId == m.id) selectedMessageId = null
                                                },
                                                onFixProblem = onFixProblem
                                            )
                                        }
                                    }
                                } else if (showMobileDetail && selectedMessage != null) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .testTag("studio_inbox_detail_pane")
                                    ) {
                                        StudioMessageDetailCard(
                                            message = selectedMessage,
                                            strings = strings,
                                            isBn = isBn,
                                            showBackButton = true,
                                            onBackToList = { selectedMessageId = null },
                                            onToggleRead = { m, r -> onMarkRead(m.id, r) },
                                            onToggleImportant = { m, imp -> onToggleImportant(m.id, imp) },
                                            onToggleArchived = { m, arch -> onToggleArchived(m.id, arch) },
                                            onDelete = { m ->
                                                onDeleteMessage(m.id)
                                                selectedMessageId = null
                                            },
                                            onFixProblem = onFixProblem
                                        )
                                    }
                                } else {
                                    StudioInboxListPane(
                                        messages = filteredMessages,
                                        selectedId = selectedMessageId,
                                        strings = strings,
                                        isBn = isBn,
                                        onSelectMessage = selectAndRead,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .testTag("studio_inbox_master_list")
                                    )
                                }
                            }

                            // Bottom Help Portal Strip
                            Surface(
                                color = Color(0xFFEDF2FF),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFFC7D7FE))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lightbulb,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.helpStripTitle,
                                            color = Color(0xFF1E3A8A),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = strings.helpStripSubtitle,
                                            color = InboxTextDark,
                                            fontSize = 11.sp,
                                            maxLines = 2
                                        )
                                    }
                                    Button(
                                        onClick = onOpenHelp,
                                        colors = ButtonDefaults.buttonColors(containerColor = InboxPurpleStart, contentColor = Color.White),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("studio_inbox_get_help_btn")
                                    ) {
                                        Text(strings.getHelpBtn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            // Footer Stats + Green Go Back Button
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = Color(0xFFECF3FF),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("studio_inbox_footer_stats")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(InboxGreenAction),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                        }
                                        val lastViewedStr = StudioInboxLocalization.formatTimestamp(ownerState?.lastViewedAtMs ?: 0L)
                                        Text(
                                            text = "${strings.footerTotalMessages}: ${counts.all} | ${strings.footerUnread}: ${counts.unread} | ${strings.footerLastViewed}: $lastViewedStr",
                                            color = InboxTextDark,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Button(
                                    onClick = onBack,
                                    colors = ButtonDefaults.buttonColors(containerColor = InboxGreenAction, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("studio_inbox_go_back_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.goBackBtn, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isWide) {
            mainContent()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = InboxSidebarNavy,
                        modifier = Modifier.width(248.dp)
                    ) {
                        StudioInboxLeftSidebar(
                            strings = strings,
                            unreadCount = counts.unread,
                            onOpenDashboard = { scope.launch { drawerState.close() }; onOpenDashboard() },
                            onOpenAnalytics = { scope.launch { drawerState.close() }; onOpenAnalytics() },
                            onOpenUpload = { scope.launch { drawerState.close() }; onOpenUpload() },
                            onOpenNotifications = { scope.launch { drawerState.close() }; onOpenNotifications() },
                            onOpenPayment = { scope.launch { drawerState.close() }; onOpenPayment() },
                            onOpenChannelSettings = { scope.launch { drawerState.close() }; onOpenChannelSettings() },
                            onOpenHelp = { scope.launch { drawerState.close() }; onOpenHelp() },
                            onLogout = { scope.launch { drawerState.close() }; onLogout() },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                },
                content = mainContent
            )
        }
    }
}

@Composable
private fun StudioInboxTopHeader(
    strings: StudioInboxStrings,
    isBn: Boolean,
    showMenuButton: Boolean,
    unreadNotifications: Int,
    userName: String,
    avatarUri: String,
    onOpenDrawer: () -> Unit,
    onOpenNotifications: () -> Unit,
    onToggleLanguage: () -> Unit
) {
    Surface(
        color = InboxTopBarNavy,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showMenuButton) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("studio_inbox_drawer_btn")
                ) {
                    Icon(Icons.Filled.Menu, contentDescription = "Menu", tint = Color.White)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Image(
                    painter = painterResource(id = R.drawable.youdvd_logo),
                    contentDescription = stringResource(id = R.string.cd_tubox_logo),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Column {
                    Text("YOU DVD", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1)
                    Text(strings.studioLogoTag, color = Color(0xFFFACC15), fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                }
            }

            Surface(
                color = InboxPurplePill.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, Color(0xFF9E77FF)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(
                        text = strings.studioHeaderPillTitle,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.studioHeaderPillSubtitle,
                        color = Color(0xFFE9D5FF),
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            IconButton(
                onClick = onOpenNotifications,
                modifier = Modifier.size(48.dp)
            ) {
                BadgedBox(
                    badge = {
                        if (unreadNotifications > 0) {
                            Badge(containerColor = InboxRedAlert, contentColor = Color.White) {
                                Text("$unreadNotifications", fontSize = 9.sp)
                            }
                        }
                    }
                ) {
                    Icon(Icons.Filled.Notifications, contentDescription = strings.sidebarNotifications, tint = Color.White)
                }
            }

            Surface(
                color = Color(0xFF1D266B),
                border = BorderStroke(1.dp, Color(0xFF4C5FD5)),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onToggleLanguage)
                    .testTag("studio_inbox_lang_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.Language, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Text(
                        text = if (isBn) "বাংলা ▼" else "EN ▼",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            ChannelAvatar(name = userName, avatarUri = avatarUri, size = 34.dp)
        }
    }
}

@Composable
private fun StudioInboxLeftSidebar(
    strings: StudioInboxStrings,
    unreadCount: Int,
    onOpenDashboard: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenUpload: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenPayment: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = InboxSidebarNavy,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SidebarNavRow(Icons.Filled.Home, strings.sidebarDashboard, active = false, onClick = onOpenDashboard)
                SidebarNavRow(Icons.Filled.BarChart, strings.sidebarAnalytics, active = false, onClick = onOpenAnalytics)
                SidebarNavRow(Icons.Filled.SmartDisplay, strings.sidebarUpload, active = false, onClick = onOpenUpload)
                SidebarNavRow(
                    icon = Icons.Filled.Email,
                    label = strings.sidebarEmailInbox,
                    active = true,
                    badgeCount = unreadCount,
                    onClick = {},
                    modifier = Modifier.testTag("studio_sidebar_email_inbox")
                )
                SidebarNavRow(Icons.Filled.Notifications, strings.sidebarNotifications, active = false, onClick = onOpenNotifications)
                SidebarNavRow(Icons.Filled.AccountBalanceWallet, strings.sidebarPayment, active = false, onClick = onOpenPayment)
                SidebarNavRow(Icons.Filled.Shield, strings.sidebarSettings, active = false, onClick = onOpenChannelSettings)
                SidebarNavRow(Icons.Filled.Star, strings.sidebarHelp, active = false, onClick = onOpenHelp)
                SidebarNavRow(Icons.AutoMirrored.Filled.Logout, strings.sidebarLogout, active = false, onClick = onLogout)
            }

            // Bottom "YOU DVD Grow Together" card matching mockup
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        width = 1.5.dp,
                        brush = Brush.horizontalGradient(listOf(Color(0xFF9333EA), Color(0xFFEC4899))),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .background(Color(0xFF1A1E5A))
                    .padding(vertical = 12.dp, horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(24.dp))
                    Text("YOU DVD", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(strings.sidebarGrowTogether, color = Color(0xFFFACC15), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun SidebarNavRow(
    icon: ImageVector,
    label: String,
    active: Boolean,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgBrush = if (active) {
        Brush.horizontalGradient(listOf(Color(0xFF7B26E8), Color(0xFFA82DF5)))
    } else {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgBrush)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color(0xFFFACC15) else Color.White,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 22.dp)
                    .clip(CircleShape)
                    .background(InboxRedAlert)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("$badgeCount", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StudioInboxBannerHeader(
    strings: StudioInboxStrings,
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.horizontalGradient(listOf(InboxPurpleStart, InboxPurpleEnd)))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Email,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.bannerTitle,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = strings.bannerSubtitle,
                    color = Color(0xFFE9D5FF),
                    fontSize = 12.sp,
                    maxLines = 2
                )
            }
            OutlinedButton(
                onClick = onRefresh,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("studio_inbox_refresh_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.refreshBtn, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StudioFilterBucketCard(
    label: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    accentColor: Color,
    pastelBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) accentColor else pastelBg
    val textColor = if (selected) Color.White else accentColor
    val borderColor = if (selected) accentColor else accentColor.copy(alpha = 0.35f)

    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, borderColor),
        shadowElevation = if (selected) 3.dp else 0.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = textColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    color = if (selected) Color.White else InboxTextDark,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "($count)",
                    color = textColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun StudioInboxListPane(
    messages: List<StudioInboxMessageEntity>,
    selectedId: String?,
    strings: StudioInboxStrings,
    isBn: Boolean,
    onSelectMessage: (StudioInboxMessageEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = InboxCardWhite,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, InboxBorderLight),
        modifier = modifier
    ) {
        if (messages.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Filled.Inbox, contentDescription = null, tint = InboxPurpleStart, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(8.dp))
                Text(strings.emptyInboxTitle, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = InboxTextDark)
                Spacer(Modifier.height(4.dp))
                Text(strings.emptyInboxSubtitle, fontSize = 12.sp, color = InboxTextMuted)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(messages, key = { it.id }) { msg ->
                    StudioMessageListItemCard(
                        message = msg,
                        selected = msg.id == selectedId,
                        isBn = isBn,
                        onClick = { onSelectMessage(msg) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioInboxAuthPromptCard(
    isBn: Boolean,
    onOpenSignIn: () -> Unit
) {
    Surface(
        color = InboxCardWhite,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, InboxBorderLight),
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
            .testTag("studio_inbox_signin_prompt")
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Filled.LockPerson, contentDescription = null, tint = InboxPurpleStart, modifier = Modifier.size(48.dp))
            Text(
                text = if (isBn) "Studio ইমেইল ইনবক্স দেখতে সাইন-ইন করুন" else "Sign in to view Studio Email Inbox",
                color = InboxTextDark,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Text(
                text = if (isBn) "নিরাপত্তার জন্য প্রতিটি চ্যানেল মালিক কেবল নিজস্ব বার্তাই দেখতে পারবেন।"
                else "For strict account privacy, each channel owner can only access their own messages.",
                color = InboxTextMuted,
                fontSize = 13.sp
            )
            Button(
                onClick = onOpenSignIn,
                colors = ButtonDefaults.buttonColors(containerColor = InboxPurpleStart, contentColor = Color.White),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(if (isBn) "সাইন ইন করুন" else "Sign In", fontWeight = FontWeight.Bold)
            }
        }
    }
}
