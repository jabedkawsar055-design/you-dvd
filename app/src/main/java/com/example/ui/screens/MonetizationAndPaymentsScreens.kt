package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.MonetizationLocalization
import com.example.localization.MonetizationUiStrings
import com.example.localization.TuboxUiStrings
import com.example.model.AppLanguage
import com.example.model.MonetizationStatus
import com.example.monetization.ChannelMonetizationSummary
import com.example.monetization.ConditionProgressItem
import com.example.monetization.LevelEligibilityStatus
import com.example.monetization.MonetizationConditionType
import com.example.monetization.MonetizationEngine
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.EmptyStateView
import com.example.ui.theme.*
import com.example.ui.viewmodel.TuboxViewModel
import java.util.Locale

private val MonPagePurpleDark = Color(0xFF3E0EB3)
private val MonPagePurpleBright = Color(0xFF771FFB)
private val MonPageBg = Color(0xFFF6F7FC)
private val MonPageLavender = Color(0xFFF0E9FF)
private val MonPageLavenderBorder = Color(0xFFDDD6FE)
private val MonPageMintBg = Color(0xFFE5FAEC)
private val MonPageMintBorder = Color(0xFFB5EECA)
private val MonPageGreen = Color(0xFF16A34A)
private val MonPageBluePill = Color(0xFFDDEAFF)
private val MonPageBlue = Color(0xFF1D6FF2)
private val MonPagePurplePill = Color(0xFFF1E3FF)
private val MonPagePurpleAccent = Color(0xFF7E22CE)
private val MonPageAmberPill = Color(0xFFFEEDBA)
private val MonPageAmber = Color(0xFFF59E0B)
private val MonPageLiveRed = Color(0xFFE11D48)

@Composable
fun MonetizationScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onCreateChannel: () -> Unit,
    onBack: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val language by vm.language.collectAsStateWithLifecycle()
    val mStrings = remember(language) { MonetizationLocalization.forLanguage(language) }
    val channel by vm.myChannel.collectAsStateWithLifecycle()
    val config by vm.monetizationConfig.collectAsStateWithLifecycle()
    val levels by vm.monetizationLevels.collectAsStateWithLifecycle()
    val summaryState by vm.myChannelMonetizationSummary.collectAsStateWithLifecycle()
    val supportMessages by vm.mySupportMessages.collectAsStateWithLifecycle()
    val applications by vm.monetizationApplications.collectAsStateWithLifecycle()

    var showHelpDialog by remember { mutableStateOf(false) }

    if (channel == null) {
        Column(modifier = Modifier.fillMaxSize().background(MonPageBg)) {
            MonetizationTopHeader(
                mStrings = mStrings,
                onBack = onBack,
                onHelp = { showHelpDialog = true }
            )
            EmptyStateView(
                icon = Icons.Filled.MonetizationOn,
                title = mStrings.channelRequiredTitle,
                subtitle = mStrings.channelRequiredSubtitle,
                actionLabel = strings.createChannel,
                onAction = onCreateChannel
            )
        }
        if (showHelpDialog) {
            MonetizationHelpDialog(mStrings = mStrings, onDismiss = { showHelpDialog = false })
        }
        return
    }

    val ch = channel!!
    val summary = summaryState ?: remember(ch, config, levels) {
        MonetizationEngine.evaluateSummary(
            channel = ch,
            videos = emptyList(),
            watchEvents = emptyList(),
            subscriptions = emptyList(),
            liveBroadcasts = emptyList(),
            config = config,
            levels = levels
        )
    }

    val latestApp = remember(applications, ch.id) {
        applications.firstOrNull { it.channelId == ch.id }
    }

    val subCondition = summary.conditionFor(MonetizationConditionType.SUBSCRIBERS)
    val longCondition = summary.conditionFor(MonetizationConditionType.LONG_WATCH_TIME)
    val shortCondition = summary.conditionFor(MonetizationConditionType.SHORT_VIEWS)
    val liveDurationCondition = summary.conditionFor(MonetizationConditionType.LIVE_DURATION)
    val liveViewersCondition = summary.conditionFor(MonetizationConditionType.LIVE_VIEWERS)

    var supportText by remember { mutableStateOf("") }
    var docNote by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MonPageBg)
            .testTag("monetization_screen")
    ) {
        MonetizationTopHeader(
            mStrings = mStrings,
            onBack = onBack,
            onHelp = { showHelpDialog = true }
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 840.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("monetization_list"),
                contentPadding = PaddingValues(horizontal = if (isWide) 24.dp else 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Crown Purple Pill Banner
                item {
                    Box(modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Brush.horizontalGradient(listOf(MonPagePurpleDark, MonPagePurpleBright)))
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = null,
                                    tint = Color(0xFFFACC15),
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = mStrings.headerTitle,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 21.sp,
                                    modifier = Modifier.testTag("monetization_header_title")
                                )
                            }
                        }
                    }
                }

                // Soft Lavender Info Card + Time Window Pill
                item {
                    Surface(
                        color = MonPageLavender,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MonPageLavenderBorder),
                        modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0A66FF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = mStrings.infoBanner,
                                    color = Color(0xFF1E1B4B),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.testTag("monetization_info_banner")
                                )
                                Surface(
                                    color = Color.White.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, MonPageLavenderBorder)
                                ) {
                                    Text(
                                        text = mStrings.windowLabel(
                                            summary.config.timeWindowEnabled,
                                            summary.config.timeWindowValue,
                                            summary.config.timeWindowUnit
                                        ),
                                        color = MonPagePurpleDark,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 3.dp)
                                            .testTag("monetization_window_badge")
                                    )
                                }
                            }
                        }
                    }
                }

                // Empty Notice if Owner disabled all conditions & levels
                if (!summary.hasAnyEnabledCondition && (!summary.config.levelsEnabled || summary.levelStatuses.isEmpty())) {
                    item {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()
                        ) {
                            Text(
                                text = mStrings.noRequirementsEnabledNotice,
                                color = Color(0xFF475569),
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }

                // 1. Subscriber Eligibility Card
                if (subCondition != null) {
                    item {
                        Box(modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()) {
                            SubscriberEligibilityCard(
                                condition = subCondition,
                                mStrings = mStrings,
                                language = language
                            )
                        }
                    }
                }

                // 2. Video Eligibility Card (Long Watch Time + Short Valid Views)
                if (longCondition != null || shortCondition != null) {
                    item {
                        Box(modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()) {
                            VideoEligibilityCard(
                                longCondition = longCondition,
                                shortCondition = shortCondition,
                                mStrings = mStrings,
                                language = language
                            )
                        }
                    }
                }

                // 3. Live Eligibility Card (Live Duration + optional Min Peak Viewers)
                if (liveDurationCondition != null) {
                    item {
                        Box(modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()) {
                            LiveEligibilityCard(
                                durationCondition = liveDurationCondition,
                                viewersCondition = liveViewersCondition,
                                mStrings = mStrings,
                                language = language
                            )
                        }
                    }
                }

                // 4. Monetization Levels (if enabled by Owner)
                if (summary.config.levelsEnabled && summary.levelStatuses.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 920.dp)
                                .fillMaxWidth()
                                .testTag("monetization_levels_section"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = mStrings.levelsSectionTitle,
                                color = MonPagePurpleDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            val chunked = summary.levelStatuses.chunked(if (isWide) 2 else 1)
                            chunked.forEach { rowLevels ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowLevels.forEach { lvlStatus ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            MonetizationLevelCreatorCard(
                                                status = lvlStatus,
                                                mStrings = mStrings,
                                                language = language,
                                                channelStatus = ch.monetizationStatus,
                                                onApplyForLevel = {
                                                    vm.applyForMonetization(targetLevelId = lvlStatus.level.id)
                                                }
                                            )
                                        }
                                    }
                                    if (isWide && rowLevels.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Readiness Trophy Banner + Application Status & Apply CTA
                item {
                    Box(modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()) {
                        MonetizationReadinessFooterCard(
                            channelStatus = ch.monetizationStatus,
                            summary = summary,
                            reviewNote = latestApp?.ownerReviewNote.orEmpty(),
                            mStrings = mStrings,
                            onApply = {
                                val topEligibleLevel = summary.levelStatuses.firstOrNull { it.isEligible }?.level?.id
                                vm.applyForMonetization(targetLevelId = topEligibleLevel)
                            }
                        )
                    }
                }

                // 6. Support Chat Section (Preserved & Localized)
                item {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = mStrings.supportChatTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color(0xFF1E1B4B)
                            )
                            Text(
                                text = mStrings.supportChatSubtitle,
                                fontSize = 12.sp,
                                color = Color(0xFF64748B)
                            )
                            OutlinedTextField(
                                value = supportText,
                                onValueChange = { supportText = it },
                                label = { Text(mStrings.supportMessagePlaceholder) },
                                modifier = Modifier.fillMaxWidth().testTag("monet_support_msg_input"),
                                minLines = 2
                            )
                            OutlinedTextField(
                                value = docNote,
                                onValueChange = { docNote = it },
                                label = { Text(mStrings.supportDocPlaceholder) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    vm.sendSupportMessage(ch.id, "CREATOR", supportText, docNote) {
                                        supportText = ""
                                        docNote = ""
                                    }
                                },
                                enabled = supportText.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = MonPagePurpleDark),
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(mStrings.sendSupportBtn, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (supportMessages.isNotEmpty()) {
                    items(supportMessages, key = { it.id }) { msg ->
                        val isAdmin = msg.senderRole == "ADMIN"
                        Surface(
                            color = if (isAdmin) MonPageLavender else Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (isAdmin) MonPageLavenderBorder else Color(0xFFE2E8F0)),
                            modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (isAdmin) "YOU DVD" else ch.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isAdmin) MonPagePurpleDark else MonPageGreen
                                )
                                Text(msg.message, fontSize = 13.sp, color = Color(0xFF1E293B))
                                if (msg.attachmentNote.isNotBlank()) {
                                    Text(msg.attachmentNote, fontSize = 11.sp, color = MonPageAmber)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHelpDialog) {
        MonetizationHelpDialog(mStrings = mStrings, onDismiss = { showHelpDialog = false })
    }
}

@Composable
private fun MonetizationTopHeader(
    mStrings: MonetizationUiStrings,
    onBack: () -> Unit,
    onHelp: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(MonPagePurpleDark, MonPagePurpleBright)))
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("monetization_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = mStrings.backCd,
                    tint = Color.White
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BrandLogoImage(
                    contentDescription = "YOU DVD",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Text(
                    text = "YOU DVD",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    letterSpacing = 0.6.sp
                )
            }
            IconButton(
                onClick = onHelp,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("monetization_help_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = mStrings.helpCd,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun MonetizationHelpDialog(
    mStrings: MonetizationUiStrings,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(mStrings.helpDialogTitle, fontWeight = FontWeight.Bold) },
        text = { Text(mStrings.helpDialogBody) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(mStrings.okLabel, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun SubscriberEligibilityCard(
    condition: ConditionProgressItem,
    mStrings: MonetizationUiStrings,
    language: AppLanguage
) {
    val reqText = MonetizationLocalization.formatCount(condition.requiredValue, language, 0)
    val curText = MonetizationLocalization.formatCount(condition.currentValue, language, 0)
    val remText = MonetizationLocalization.formatCount(condition.remainingValue, language, 0)

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().testTag("monet_card_subscribers")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.width(102.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MonPageMintBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        tint = MonPageGreen,
                        modifier = Modifier.size(40.dp)
                    )
                }
                Text(
                    text = mStrings.subscriberEligibilityTitle,
                    color = Color(0xFF1E293B),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Center
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Color(0xFFE2E8F0))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConditionStatusBadge(isMet = condition.isMet, activeColor = MonPageGreen)
                    Text(
                        text = mStrings.subscriberCountLabel,
                        color = Color(0xFF1E293B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Surface(
                    color = MonPageMintBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MonPageMintBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = reqText,
                        color = Color(0xFF065F46),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp)
                    )
                }

                Text(
                    text = "${mStrings.currentPrefix} $curText / $reqText",
                    color = Color(0xFF334155),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    modifier = Modifier.testTag("monet_subs_current_text")
                )

                LinearProgressIndicator(
                    progress = { condition.progressFraction },
                    modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50)),
                    color = MonPageGreen,
                    trackColor = Color(0xFFE2E8F0)
                )

                Surface(
                    color = MonPageMintBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MonPageMintBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MonPageGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (condition.isMet) mStrings.completedLabel else mStrings.subscribersRemainingFormat(remText),
                            color = Color(0xFF14532D),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoEligibilityCard(
    longCondition: ConditionProgressItem?,
    shortCondition: ConditionProgressItem?,
    mStrings: MonetizationUiStrings,
    language: AppLanguage
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().testTag("monet_card_video")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.width(102.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFECEF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayCircleFilled,
                        contentDescription = null,
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(42.dp)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-6).dp, y = (-6).dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MonPageBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = mStrings.videoEligibilityTitle,
                    color = Color(0xFF1E293B),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Center
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Color(0xFFE2E8F0))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (longCondition != null) {
                    val unitText = mStrings.unitLabel(longCondition.unitCode)
                    val reqText = formatFlexibleMetric(longCondition.requiredValue, language, preferDecimal = false)
                    val curText = formatFlexibleMetric(longCondition.currentValue, language, preferDecimal = longCondition.currentValue < 10.0)
                    val remText = formatFlexibleMetric(longCondition.remainingValue, language, preferDecimal = longCondition.remainingValue < 10.0)

                    Column(
                        modifier = Modifier.fillMaxWidth().testTag("monet_cond_long_watch"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ConditionStatusBadge(isMet = longCondition.isMet, activeColor = MonPageGreen)
                            Text(
                                text = mStrings.longVideoWatchTimeLabel,
                                color = Color(0xFF1E293B),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Surface(
                            color = MonPageBluePill,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "$reqText $unitText",
                                color = Color(0xFF1E3A8A),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 5.dp, horizontal = 8.dp)
                            )
                        }
                        Text(
                            text = "${mStrings.currentPrefix} $curText $unitText / $reqText $unitText",
                            color = Color(0xFF334155),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        LinearProgressIndicator(
                            progress = { longCondition.progressFraction },
                            modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50)),
                            color = MonPageBlue,
                            trackColor = Color(0xFFE2E8F0)
                        )
                        Text(
                            text = if (longCondition.isMet) mStrings.completedLabel
                            else "${mStrings.moreNeededPrefix} $remText $unitText ${mStrings.moreNeededSuffix}",
                            color = if (longCondition.isMet) MonPageGreen else Color(0xFF475569),
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    }
                }

                if (longCondition != null && shortCondition != null) {
                    HorizontalDivider(color = Color(0xFFE2E8F0))
                }

                if (shortCondition != null) {
                    val reqText = MonetizationLocalization.formatCompactViews(shortCondition.requiredValue, language)
                    val curText = MonetizationLocalization.formatCompactViews(shortCondition.currentValue, language)

                    Column(
                        modifier = Modifier.fillMaxWidth().testTag("monet_cond_short_views"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ConditionStatusBadge(isMet = shortCondition.isMet, activeColor = MonPageGreen)
                            Text(
                                text = mStrings.shortVideoValidViewsLabel,
                                color = Color(0xFF1E293B),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Surface(
                            color = MonPagePurplePill,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFDDD6FE)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = reqText,
                                color = Color(0xFF4C1D95),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 5.dp, horizontal = 8.dp)
                            )
                        }
                        Text(
                            text = "${mStrings.currentPrefix} $curText / $reqText",
                            color = Color(0xFF334155),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        LinearProgressIndicator(
                            progress = { shortCondition.progressFraction },
                            modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50)),
                            color = MonPagePurpleAccent,
                            trackColor = Color(0xFFE2E8F0)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveEligibilityCard(
    durationCondition: ConditionProgressItem,
    viewersCondition: ConditionProgressItem?,
    mStrings: MonetizationUiStrings,
    language: AppLanguage
) {
    val unitText = mStrings.unitLabel(durationCondition.unitCode)
    val reqText = formatFlexibleMetric(durationCondition.requiredValue, language, preferDecimal = false)
    val curText = formatFlexibleMetric(durationCondition.currentValue, language, preferDecimal = durationCondition.currentValue < 10.0)

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().testTag("monet_card_live")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.width(102.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFF0F5)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Sensors,
                            contentDescription = null,
                            tint = MonPageLiveRed,
                            modifier = Modifier.size(32.dp)
                        )
                        Surface(color = MonPageLiveRed, shape = RoundedCornerShape(4.dp)) {
                            Text(
                                text = "LIVE",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = mStrings.liveEligibilityTitle,
                    color = Color(0xFF1E293B),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Center
                )
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Color(0xFFE2E8F0))
            )

            Column(
                modifier = Modifier.weight(1f).testTag("monet_cond_live_duration"),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConditionStatusBadge(isMet = durationCondition.isMet, activeColor = MonPageGreen)
                    Text(
                        text = mStrings.requiredLiveDurationLabel,
                        color = Color(0xFF1E293B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                Surface(
                    color = MonPageAmberPill,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$reqText $unitText",
                        color = Color(0xFF78350F),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 5.dp, horizontal = 8.dp)
                    )
                }

                Text(
                    text = "${mStrings.currentPrefix} $curText $unitText / $reqText $unitText",
                    color = Color(0xFF334155),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )

                LinearProgressIndicator(
                    progress = { durationCondition.progressFraction },
                    modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50)),
                    color = MonPageAmber,
                    trackColor = Color(0xFFE2E8F0)
                )

                if (viewersCondition != null) {
                    val curV = MonetizationLocalization.formatCount(viewersCondition.currentValue, language, 0)
                    val reqV = MonetizationLocalization.formatCount(viewersCondition.requiredValue, language, 0)
                    HorizontalDivider(color = Color(0xFFE2E8F0))
                    Column(
                        modifier = Modifier.fillMaxWidth().testTag("monet_cond_live_viewers"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${mStrings.liveMinViewersLabel}: $curV / $reqV ${mStrings.viewersUnit}",
                            color = Color(0xFF334155),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        LinearProgressIndicator(
                            progress = { viewersCondition.progressFraction },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                            color = MonPageLiveRed,
                            trackColor = Color(0xFFE2E8F0)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonetizationLevelCreatorCard(
    status: LevelEligibilityStatus,
    mStrings: MonetizationUiStrings,
    language: AppLanguage,
    channelStatus: MonetizationStatus,
    onApplyForLevel: () -> Unit
) {
    val lvl = status.level
    val levelName = if (language == AppLanguage.BENGALI) lvl.nameBn.ifBlank { lvl.nameEn } else lvl.nameEn.ifBlank { lvl.nameBn }
    val desc = if (language == AppLanguage.BENGALI) lvl.benefitsBn.ifBlank { lvl.benefitsEn } else lvl.benefitsEn.ifBlank { lvl.benefitsBn }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (status.isEligible) 1.5.dp else 1.dp,
            color = if (status.isEligible) MonPageGreen else Color(0xFFE2E8F0)
        ),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().testTag("monet_level_card_${lvl.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        tint = if (status.isEligible) MonPageGreen else MonPageAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = levelName,
                        color = Color(0xFF1E1B4B),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = if (status.isEligible) MonPageMintBg else MonPageLavender,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (status.isEligible) mStrings.levelQualifiedBadge else mStrings.levelInProgressBadge,
                        color = if (status.isEligible) MonPageGreen else MonPagePurpleDark,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "${mStrings.revenueSharePrefix} ${lvl.revenueSharePercent}%",
                color = MonPagePurpleDark,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )

            if (desc.isNotBlank()) {
                Text(desc, color = Color(0xFF475569), fontSize = 12.sp)
            }

            status.conditions.forEach { cond ->
                val condLabel = when (cond.type) {
                    MonetizationConditionType.SUBSCRIBERS -> mStrings.subscriberCountLabel
                    MonetizationConditionType.LONG_WATCH_TIME -> mStrings.longVideoWatchTimeLabel
                    MonetizationConditionType.SHORT_VIEWS -> mStrings.shortVideoValidViewsLabel
                    MonetizationConditionType.LIVE_DURATION -> mStrings.requiredLiveDurationLabel
                    MonetizationConditionType.LIVE_VIEWERS -> mStrings.liveMinViewersLabel
                }
                val curStr = when (cond.type) {
                    MonetizationConditionType.SHORT_VIEWS -> MonetizationLocalization.formatCompactViews(cond.currentValue, language)
                    MonetizationConditionType.SUBSCRIBERS, MonetizationConditionType.LIVE_VIEWERS ->
                        MonetizationLocalization.formatCount(cond.currentValue, language, 0)
                    else -> "${formatFlexibleMetric(cond.currentValue, language, preferDecimal = cond.currentValue < 10.0)} ${mStrings.unitLabel(cond.unitCode)}"
                }
                val reqStr = when (cond.type) {
                    MonetizationConditionType.SHORT_VIEWS -> MonetizationLocalization.formatCompactViews(cond.requiredValue, language)
                    MonetizationConditionType.SUBSCRIBERS, MonetizationConditionType.LIVE_VIEWERS ->
                        MonetizationLocalization.formatCount(cond.requiredValue, language, 0)
                    else -> "${formatFlexibleMetric(cond.requiredValue, language, preferDecimal = false)} ${mStrings.unitLabel(cond.unitCode)}"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(condLabel, color = Color(0xFF475569), fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(
                        text = "$curStr / $reqStr",
                        color = if (cond.isMet) MonPageGreen else Color(0xFF1E293B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            LinearProgressIndicator(
                progress = { status.progressFraction },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                color = if (status.isEligible) MonPageGreen else MonPagePurpleBright,
                trackColor = Color(0xFFE2E8F0)
            )

            if (channelStatus == MonetizationStatus.NOT_APPLIED || channelStatus == MonetizationStatus.REJECTED) {
                Button(
                    onClick = onApplyForLevel,
                    enabled = status.isEligible,
                    colors = ButtonDefaults.buttonColors(containerColor = MonPagePurpleDark),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("apply_level_btn_${lvl.id}")
                ) {
                    Text(mStrings.applyForLevelLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun MonetizationReadinessFooterCard(
    channelStatus: MonetizationStatus,
    summary: ChannelMonetizationSummary,
    reviewNote: String,
    mStrings: MonetizationUiStrings,
    onApply: () -> Unit
) {
    val bannerBg = when (channelStatus) {
        MonetizationStatus.APPROVED -> MonPageMintBg
        MonetizationStatus.REJECTED -> Color(0xFFFFF1F2)
        else -> MonPageLavender
    }
    val bannerBorder = when (channelStatus) {
        MonetizationStatus.APPROVED -> MonPageMintBorder
        MonetizationStatus.REJECTED -> Color(0xFFFECDD3)
        else -> MonPageLavenderBorder
    }
    val bannerText = when (channelStatus) {
        MonetizationStatus.APPROVED -> mStrings.statusApproved
        MonetizationStatus.PENDING_REVIEW -> mStrings.statusPendingReview
        MonetizationStatus.REJECTED -> mStrings.statusRejected
        MonetizationStatus.NOT_APPLIED ->
            if (summary.canApplyForGlobalOrAnyLevel) mStrings.readyBannerEligible else mStrings.readyBannerInProgress
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = bannerBg,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, bannerBorder),
            modifier = Modifier.fillMaxWidth().testTag("monetization_status_banner")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = when (channelStatus) {
                        MonetizationStatus.APPROVED -> Icons.Filled.Verified
                        MonetizationStatus.PENDING_REVIEW -> Icons.Filled.HourglassTop
                        MonetizationStatus.REJECTED -> Icons.Filled.ErrorOutline
                        MonetizationStatus.NOT_APPLIED -> Icons.Filled.EmojiEvents
                    },
                    contentDescription = null,
                    tint = when (channelStatus) {
                        MonetizationStatus.APPROVED -> MonPageGreen
                        MonetizationStatus.REJECTED -> MonPageLiveRed
                        else -> MonPagePurpleDark
                    },
                    modifier = Modifier.size(34.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = bannerText,
                        color = Color(0xFF1E1B4B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    if (reviewNote.isNotBlank()) {
                        Text(
                            text = reviewNote,
                            color = Color(0xFF475569),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        if (channelStatus == MonetizationStatus.NOT_APPLIED || channelStatus == MonetizationStatus.REJECTED) {
            Button(
                onClick = onApply,
                enabled = summary.canApplyForGlobalOrAnyLevel,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MonPageGreen,
                    disabledContainerColor = Color(0xFFCBD5E1)
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("apply_monetization_btn")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = mStrings.applyButtonLabel,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
private fun ConditionStatusBadge(
    isMet: Boolean,
    activeColor: Color
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (isMet) activeColor else activeColor.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isMet) Icons.Filled.Check else Icons.Filled.Check,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp)
        )
    }
}

private fun formatFlexibleMetric(
    value: Double,
    language: AppLanguage,
    preferDecimal: Boolean
): String {
    if (!preferDecimal || value % 1.0 == 0.0) {
        return MonetizationLocalization.formatCount(value, language, 0)
    }
    return String.format(Locale.US, "%.1f", value)
}

/**
 * Legacy route wrapper: self-withdrawal is permanently disabled.
 * Routes directly to the TUBOX Creator Payment monthly auto-schedule hub.
 */
@Composable
fun WithdrawMoneyScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onCreateChannel: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenPaymentSettings: () -> Unit = {},
    onOpenSignIn: () -> Unit = {}
) {
    CreatorPaymentHubScreen(
        vm = vm,
        strings = strings,
        onCreateChannel = onCreateChannel,
        onOpenSignIn = onOpenSignIn
    )
}
