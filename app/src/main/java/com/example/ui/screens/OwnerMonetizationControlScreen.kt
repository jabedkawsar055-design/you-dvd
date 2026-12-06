package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.MonetizationApplicationEntity
import com.example.data.local.MonetizationConfigEntity
import com.example.data.local.MonetizationLevelEntity
import com.example.model.MonetizationStatus
import com.example.monetization.MonetizationTimeUnit
import com.example.monetization.MonetizationWindowUnit
import com.example.ui.viewmodel.TuboxViewModel

private val MonetPurpleDark = Color(0xFF4311B8)
private val MonetPurpleBright = Color(0xFF7B21FA)
private val MonetGreenBg = Color(0xFFEAFBF0)
private val MonetGreenBorder = Color(0xFFBCEFD0)
private val MonetGreenAccent = Color(0xFF16A34A)
private val MonetBlueBg = Color(0xFFECF4FF)
private val MonetBlueBorder = Color(0xFFBFDBFE)
private val MonetBlueAccent = Color(0xFF1D6FF2)
private val MonetPinkBg = Color(0xFFFFF0F3)
private val MonetPinkBorder = Color(0xFFFECDD3)
private val MonetRedAccent = Color(0xFFEF4444)
private val MonetLavenderBg = Color(0xFFF6F0FF)
private val MonetLavenderBorder = Color(0xFFDDD6FE)
private val MonetLiveAccent = Color(0xFFD92672)
private val MonetCyanBg = Color(0xFFECFAFE)
private val MonetCyanBorder = Color(0xFFBAE6FD)
private val MonetTealAccent = Color(0xFF0D9488)
private val MonetAmberBg = Color(0xFFFFF7E6)
private val MonetAmberBorder = Color(0xFFFDE68A)
private val MonetAmberAccent = Color(0xFFF59E0B)

@Composable
fun OwnerMonetizationControlScreen(
    vm: TuboxViewModel,
    isBn: Boolean
) {
    val savedConfig by vm.monetizationConfig.collectAsStateWithLifecycle()
    val levels by vm.monetizationLevels.collectAsStateWithLifecycle()
    val applications by vm.monetizationApplications.collectAsStateWithLifecycle()
    val channels by vm.allChannels.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Settings, 1 = Applications Review
    var showManageLevelsDialog by remember { mutableStateOf(false) }

    // Editable state synced from savedConfig
    var subsEnabled by remember(savedConfig) { mutableStateOf(savedConfig.subscribersEnabled) }
    var subsReqStr by remember(savedConfig) { mutableStateOf(savedConfig.requiredSubscribers.toString()) }

    var longEnabled by remember(savedConfig) { mutableStateOf(savedConfig.longWatchTimeEnabled) }
    var longReqStr by remember(savedConfig) { mutableStateOf(savedConfig.requiredLongWatchValue.toString()) }
    var longUnit by remember(savedConfig) { mutableStateOf(savedConfig.longWatchUnit) }

    var shortEnabled by remember(savedConfig) { mutableStateOf(savedConfig.shortViewsEnabled) }
    var shortReqStr by remember(savedConfig) { mutableStateOf(savedConfig.requiredShortViews.toString()) }

    var liveEnabled by remember(savedConfig) { mutableStateOf(savedConfig.liveEligibilityEnabled) }
    var liveReqStr by remember(savedConfig) { mutableStateOf(savedConfig.requiredLiveDurationValue.toString()) }
    var liveUnit by remember(savedConfig) { mutableStateOf(savedConfig.liveDurationUnit) }
    var liveMinViewersEnabled by remember(savedConfig) { mutableStateOf(savedConfig.liveMinViewersEnabled) }
    var liveMinViewersStr by remember(savedConfig) { mutableStateOf(savedConfig.requiredLiveMinViewers.toString()) }

    var windowEnabled by remember(savedConfig) { mutableStateOf(savedConfig.timeWindowEnabled) }
    var windowValStr by remember(savedConfig) { mutableStateOf(savedConfig.timeWindowValue.toString()) }
    var windowUnit by remember(savedConfig) { mutableStateOf(savedConfig.timeWindowUnit) }

    var levelsEnabled by remember(savedConfig) { mutableStateOf(savedConfig.levelsEnabled) }
    var justSavedBanner by remember { mutableStateOf(false) }

    val pendingCount = remember(applications, channels) {
        val appPending = applications.count { it.status == "PENDING_REVIEW" }
        val appChanIds = applications.filter { it.status == "PENDING_REVIEW" }.map { it.channelId }.toSet()
        val extraChannels = channels.count { it.monetizationStatus == MonetizationStatus.PENDING_REVIEW && it.id !in appChanIds }
        appPending + extraChannels
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7F7FC))
            .testTag("owner_monetization_screen")
    ) {
        val isWide = maxWidth >= 840.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Royal Header matching reference right panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(MonetPurpleDark, MonetPurpleBright)))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Owner Panel Settings",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Owner Panel",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp
                        )
                    }
                    Surface(
                        color = Color(0xFF15A34A),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color(0xFF86EFAC))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = null,
                                tint = Color(0xFFFDE047),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isBn) "মালিক" else "Owner",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // Tab Strip: Settings vs Application Queue
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (isBn) "যোগ্যতা ও সেটিংস" else "Eligibility Rules", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("owner_monet_tab_settings")
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    leadingIcon = { Icon(Icons.Filled.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = {
                        Text(
                            text = if (isBn) "আবেদন পর্যালোচনা ($pendingCount)" else "Applications ($pendingCount)",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("owner_monet_tab_applications")
                )
            }

            if (activeTab == 0) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                        .testTag("owner_monet_settings_list"),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        // Purple Gradient Header Banner matching screenshot
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 980.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.horizontalGradient(listOf(MonetPurpleDark, MonetPurpleBright)))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFACC15),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = if (isBn) "মনিটাইজেশন সেটিংস" else "Monetization Settings",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 18.sp
                                    )
                                }
                                Text(
                                    text = if (isBn) "যোগ্যতা নির্ধারণ ও নিয়ন্ত্রণ কেন্দ্র" else "Eligibility Rules & Control Center",
                                    color = Color(0xFFE9D5FF),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // Cards Grid or Stack
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 980.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            @Composable
                            fun subsCard(mod: Modifier) {
                                OwnerMonetRuleCard(
                                    modifier = mod,
                                    bgColor = MonetGreenBg,
                                    borderColor = MonetGreenBorder,
                                    iconBg = MonetGreenAccent,
                                    icon = Icons.Filled.Groups,
                                    title = if (isBn) "সাবস্ক্রাইবার যোগ্যতা" else "Subscriber Eligibility",
                                    subtitle = if (isBn) "চ্যানেলের জন্য প্রয়োজনীয় সাবস্ক্রাইবার সংখ্যা নির্ধারণ করুন।" else "Set required subscriber count for channels.",
                                    enabled = subsEnabled,
                                    onToggle = { subsEnabled = it },
                                    switchTag = "owner_monet_sub_switch",
                                    isBn = isBn
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isBn) "সংখ্যা:" else "Count:",
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF1F2937),
                                            fontSize = 13.sp
                                        )
                                        OwnerNumericBox(
                                            value = subsReqStr,
                                            onValueChange = { subsReqStr = it.filter(Char::isDigit) },
                                            enabled = subsEnabled,
                                            tag = "owner_monet_sub_input",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            @Composable
                            fun longWatchCard(mod: Modifier) {
                                OwnerMonetRuleCard(
                                    modifier = mod,
                                    bgColor = MonetBlueBg,
                                    borderColor = MonetBlueBorder,
                                    iconBg = MonetBlueAccent,
                                    icon = Icons.Filled.PlayArrow,
                                    title = if (isBn) "লং ভিডিও ওয়াচ টাইম" else "Long Video Watch Time",
                                    subtitle = if (isBn) "প্রয়োজনীয় ওয়াচ টাইম নির্ধারণ করুন।" else "Set required valid Long Video watch time.",
                                    enabled = longEnabled,
                                    onToggle = { longEnabled = it },
                                    switchTag = "owner_monet_long_switch",
                                    isBn = isBn
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isBn) "সময়:" else "Time:",
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF1F2937),
                                            fontSize = 13.sp
                                        )
                                        OwnerNumericBox(
                                            value = longReqStr,
                                            onValueChange = { longReqStr = it.filter(Char::isDigit) },
                                            enabled = longEnabled,
                                            tag = "owner_monet_long_input",
                                            modifier = Modifier.weight(1f)
                                        )
                                        OwnerUnitDropdown(
                                            selectedUnitCode = longUnit,
                                            options = listOf(
                                                MonetizationTimeUnit.HOURS.code to (if (isBn) "ঘণ্টা" else "Hours"),
                                                MonetizationTimeUnit.MINUTES.code to (if (isBn) "মিনিট" else "Minutes")
                                            ),
                                            enabled = longEnabled,
                                            containerColor = MonetBlueAccent,
                                            tag = "owner_monet_long_unit_btn",
                                            onSelect = { longUnit = it }
                                        )
                                    }
                                }
                            }

                            @Composable
                            fun shortsCard(mod: Modifier) {
                                OwnerMonetRuleCard(
                                    modifier = mod,
                                    bgColor = MonetPinkBg,
                                    borderColor = MonetPinkBorder,
                                    iconBg = MonetRedAccent,
                                    icon = Icons.Filled.SlowMotionVideo,
                                    title = if (isBn) "শর্ট ভিডিও ভিউ" else "Short Video Views",
                                    subtitle = if (isBn) "প্রয়োজনীয় শর্ট ভিডিও ভিউ নির্ধারণ করুন।" else "Set required valid Shorts views.",
                                    enabled = shortEnabled,
                                    onToggle = { shortEnabled = it },
                                    switchTag = "owner_monet_short_switch",
                                    isBn = isBn
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isBn) "সংখ্যা:" else "Views:",
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF1F2937),
                                            fontSize = 13.sp
                                        )
                                        OwnerNumericBox(
                                            value = shortReqStr,
                                            onValueChange = { shortReqStr = it.filter(Char::isDigit) },
                                            enabled = shortEnabled,
                                            tag = "owner_monet_short_input",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            @Composable
                            fun liveCard(mod: Modifier) {
                                OwnerMonetRuleCard(
                                    modifier = mod,
                                    bgColor = MonetLavenderBg,
                                    borderColor = MonetLavenderBorder,
                                    iconBg = MonetLiveAccent,
                                    icon = Icons.Filled.Sensors,
                                    title = if (isBn) "লাইভ যোগ্যতা" else "Live Eligibility",
                                    subtitle = if (isBn) "প্রয়োজনীয় লাইভ সময় নির্ধারণ করুন।" else "Set required live broadcast duration.",
                                    enabled = liveEnabled,
                                    onToggle = { liveEnabled = it },
                                    switchTag = "owner_monet_live_switch",
                                    isBn = isBn
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (isBn) "সময়:" else "Duration:",
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF1F2937),
                                                fontSize = 13.sp
                                            )
                                            OwnerNumericBox(
                                                value = liveReqStr,
                                                onValueChange = { liveReqStr = it.filter(Char::isDigit) },
                                                enabled = liveEnabled,
                                                tag = "owner_monet_live_input",
                                                modifier = Modifier.weight(1f)
                                            )
                                            OwnerUnitDropdown(
                                                selectedUnitCode = liveUnit,
                                                options = listOf(
                                                    MonetizationTimeUnit.MINUTES.code to (if (isBn) "মিনিট" else "Minutes"),
                                                    MonetizationTimeUnit.HOURS.code to (if (isBn) "ঘণ্টা" else "Hours")
                                                ),
                                                enabled = liveEnabled,
                                                containerColor = MonetBlueAccent,
                                                tag = "owner_monet_live_unit_btn",
                                                onSelect = { liveUnit = it }
                                            )
                                        }
                                        // Optional Live Audience Viewer Requirement
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Checkbox(
                                                checked = liveMinViewersEnabled,
                                                onCheckedChange = { liveMinViewersEnabled = it },
                                                enabled = liveEnabled,
                                                modifier = Modifier.testTag("owner_monet_live_viewers_switch")
                                            )
                                            Text(
                                                text = if (isBn) "সর্বনিম্ন দর্শক:" else "Min Viewers:",
                                                fontSize = 12.sp,
                                                color = Color(0xFF374151)
                                            )
                                            OwnerNumericBox(
                                                value = liveMinViewersStr,
                                                onValueChange = { liveMinViewersStr = it.filter(Char::isDigit) },
                                                enabled = liveEnabled && liveMinViewersEnabled,
                                                tag = "owner_monet_live_viewers_input",
                                                modifier = Modifier.width(88.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            @Composable
                            fun windowCard(mod: Modifier) {
                                OwnerMonetRuleCard(
                                    modifier = mod,
                                    bgColor = MonetCyanBg,
                                    borderColor = MonetCyanBorder,
                                    iconBg = MonetTealAccent,
                                    icon = Icons.Filled.CalendarMonth,
                                    title = if (isBn) "যোগ্যতার সময়সীমা" else "Eligibility Time Window",
                                    subtitle = if (isBn) "এই সময়ের মধ্যে যোগ্যতা পূরণ করতে হবে।" else "Metrics must be achieved within this period.",
                                    enabled = windowEnabled,
                                    onToggle = { windowEnabled = it },
                                    switchTag = "owner_monet_window_switch",
                                    isBn = isBn
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isBn) "সময়কাল:" else "Period:",
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF1F2937),
                                            fontSize = 13.sp
                                        )
                                        OwnerNumericBox(
                                            value = windowValStr,
                                            onValueChange = { windowValStr = it.filter(Char::isDigit) },
                                            enabled = windowEnabled,
                                            tag = "owner_monet_window_input",
                                            modifier = Modifier.weight(1f)
                                        )
                                        OwnerUnitDropdown(
                                            selectedUnitCode = windowUnit,
                                            options = listOf(
                                                MonetizationWindowUnit.MONTHS.code to (if (isBn) "মাস" else "Months"),
                                                MonetizationWindowUnit.DAYS.code to (if (isBn) "দিন" else "Days")
                                            ),
                                            enabled = windowEnabled,
                                            containerColor = MonetTealAccent,
                                            tag = "owner_monet_window_unit_btn",
                                            onSelect = { windowUnit = it }
                                        )
                                    }
                                }
                            }

                            @Composable
                            fun levelsCard(mod: Modifier) {
                                OwnerMonetRuleCard(
                                    modifier = mod,
                                    bgColor = MonetAmberBg,
                                    borderColor = MonetAmberBorder,
                                    iconBg = MonetAmberAccent,
                                    icon = Icons.Filled.Layers,
                                    title = if (isBn) "মনিটাইজেশন লেভেল" else "Monetization Levels",
                                    subtitle = if (isBn) "একাধিক লেভেল তৈরি করুন (ঐচ্ছিক) • সক্রিয়: ${levels.count { it.isEnabled }}"
                                    else "Create multiple levels (Optional) • Active: ${levels.count { it.isEnabled }}",
                                    enabled = levelsEnabled,
                                    onToggle = { levelsEnabled = it },
                                    switchTag = "owner_monet_levels_switch",
                                    isBn = isBn
                                ) {
                                    Button(
                                        onClick = { showManageLevelsDialog = true },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFF59E0B),
                                            contentColor = Color(0xFF1F1600)
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 44.dp)
                                            .testTag("owner_monet_manage_levels_btn")
                                    ) {
                                        Text(
                                            text = if (isBn) "লেভেল সেটিংস পরিচালনা করুন" else "Manage Level Settings",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                                    }
                                }
                            }

                            if (isWide) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    subsCard(Modifier.weight(1f))
                                    longWatchCard(Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    shortsCard(Modifier.weight(1f))
                                    liveCard(Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    windowCard(Modifier.weight(1f))
                                    levelsCard(Modifier.weight(1f))
                                }
                            } else {
                                subsCard(Modifier.fillMaxWidth())
                                longWatchCard(Modifier.fillMaxWidth())
                                shortsCard(Modifier.fillMaxWidth())
                                liveCard(Modifier.fillMaxWidth())
                                windowCard(Modifier.fillMaxWidth())
                                levelsCard(Modifier.fillMaxWidth())
                            }
                        }
                    }

                    // Green Primary Save Settings Button
                    item {
                        Button(
                            onClick = {
                                val nextConfig = savedConfig.copy(
                                    subscribersEnabled = subsEnabled,
                                    requiredSubscribers = subsReqStr.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                    longWatchTimeEnabled = longEnabled,
                                    requiredLongWatchValue = longReqStr.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                    longWatchUnit = longUnit,
                                    shortViewsEnabled = shortEnabled,
                                    requiredShortViews = shortReqStr.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                                    liveEligibilityEnabled = liveEnabled,
                                    requiredLiveDurationValue = liveReqStr.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                    liveDurationUnit = liveUnit,
                                    liveMinViewersEnabled = liveMinViewersEnabled,
                                    requiredLiveMinViewers = liveMinViewersStr.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                                    timeWindowEnabled = windowEnabled,
                                    timeWindowValue = (windowValStr.toIntOrNull() ?: 12).coerceAtLeast(1),
                                    timeWindowUnit = windowUnit,
                                    levelsEnabled = levelsEnabled
                                )
                                vm.ownerSaveMonetizationConfig(nextConfig) { ok ->
                                    justSavedBanner = ok
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF16A34A),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 980.dp)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("owner_monet_save_btn")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isBn) "সেটিংস সংরক্ষণ করুন" else "Save Settings",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    if (justSavedBanner) {
                        item {
                            Surface(
                                color = Color(0xFFDCFCE7),
                                border = BorderStroke(1.dp, MonetGreenAccent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().widthIn(max = 980.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MonetGreenAccent)
                                    Text(
                                        text = if (isBn) "সফলভাবে সংরক্ষিত — চ্যানেল মালিকদের মনিটাইজেশন পেজ তাৎক্ষণিক আপডেট হয়েছে।"
                                        else "Saved — Channel Monetization pages updated immediately.",
                                        color = Color(0xFF14532D),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Info Banner
                    item {
                        Surface(
                            color = Color(0xFFE6F0FF),
                            border = BorderStroke(1.dp, MonetBlueBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 980.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(MonetBlueAccent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Info, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = if (isBn) "আপনার সেটিংস অনুযায়ী ব্যবহারকারীরা মনিটাইজেশন পেজে সঠিক তথ্য দেখতে পাবেন।"
                                    else "Users will see accurate real-time requirements on their Monetization page according to your settings.",
                                    color = Color(0xFF1E3A8A),
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            } else {
                // Applications Queue Tab
                OwnerMonetizationApplicationsList(
                    applications = applications,
                    channels = channels,
                    isBn = isBn,
                    onApproveApp = { appId, note -> vm.ownerReviewMonetizationApplication(appId, true, note) },
                    onRejectApp = { appId, note -> vm.ownerReviewMonetizationApplication(appId, false, note) },
                    onApproveLegacyChannel = { chId, note -> vm.adminReviewMonetization(chId, true, note) },
                    onRejectLegacyChannel = { chId, note -> vm.adminReviewMonetization(chId, false, note) }
                )
            }
        }
    }

    if (showManageLevelsDialog) {
        OwnerManageLevelsDialog(
            levels = levels,
            isBn = isBn,
            onDismiss = { showManageLevelsDialog = false },
            onSaveLevel = { lvl, onDone -> vm.ownerUpsertMonetizationLevel(lvl, onDone) },
            onToggleLevel = { id, enabled -> vm.ownerToggleMonetizationLevel(id, enabled) },
            onDeleteLevel = { id -> vm.ownerDeleteMonetizationLevel(id) }
        )
    }
}

@Composable
private fun OwnerMonetRuleCard(
    modifier: Modifier = Modifier,
    bgColor: Color,
    borderColor: Color,
    iconBg: Color,
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    switchTag: String,
    isBn: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = if (enabled) bgColor else Color(0xFFF3F4F6),
        border = BorderStroke(1.2.dp, if (enabled) borderColor else Color(0xFFD1D5DB)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (enabled) iconBg.copy(alpha = 0.16f) else Color(0xFFE5E7EB)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (enabled) iconBg else Color(0xFF9CA3AF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                        Text(
                            text = title,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = Color(0xFF111827),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = Color(0xFF4B5563)
                        )
                    }
                    Surface(
                        color = if (enabled) MonetGreenAccent else Color(0xFFDC2626),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clickable { onToggle(!enabled) }
                            .testTag(switchTag)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (enabled) (if (isBn) "চালু" else "ON") else (if (isBn) "বন্ধ" else "OFF"),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                }
                content()
            }
        }
    }
}

@Composable
private fun OwnerNumericBox(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    tag: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            disabledContainerColor = Color(0xFFE5E7EB),
            focusedTextColor = Color(0xFF111827),
            unfocusedTextColor = Color(0xFF111827),
            focusedBorderColor = MonetPurpleBright,
            unfocusedBorderColor = Color(0xFFCBD5E1)
        ),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .testTag(tag)
    )
}

@Composable
private fun OwnerUnitDropdown(
    selectedUnitCode: String,
    options: List<Pair<String, String>>,
    enabled: Boolean,
    containerColor: Color,
    tag: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first.equals(selectedUnitCode, ignoreCase = true) }?.second ?: options.first().second

    Box {
        Button(
            onClick = { if (enabled) expanded = true },
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = Color.White
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .defaultMinSize(minHeight = 44.dp)
                .testTag(tag)
        ) {
            Text(selectedLabel, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (code, label) ->
                DropdownMenuItem(
                    text = { Text(label, fontWeight = if (code == selectedUnitCode) FontWeight.Bold else FontWeight.Normal) },
                    onClick = {
                        onSelect(code)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun OwnerManageLevelsDialog(
    levels: List<MonetizationLevelEntity>,
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSaveLevel: (MonetizationLevelEntity, (Boolean) -> Unit) -> Unit,
    onToggleLevel: (String, Boolean) -> Unit,
    onDeleteLevel: (String) -> Unit
) {
    var editingLevel by remember { mutableStateOf<MonetizationLevelEntity?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = Color(0xFF111827),
        textContentColor = Color(0xFF1F2937),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isBn) "মনিটাইজেশন লেভেল পরিচালনা" else "Manage Monetization Levels",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        editingLevel = MonetizationLevelEntity(
                            id = "",
                            nameBn = "",
                            nameEn = "",
                            benefitsBn = "",
                            benefitsEn = "",
                            sortOrder = levels.size + 1
                        )
                    },
                    modifier = Modifier.testTag("owner_add_level_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBn) "নতুন লেভেল" else "Add Level", fontSize = 12.sp)
                }
            }
        },
        text = {
            if (editingLevel != null) {
                LevelEditorForm(
                    initial = editingLevel!!,
                    isBn = isBn,
                    onCancel = { editingLevel = null },
                    onSave = { updated ->
                        onSaveLevel(updated) { ok ->
                            if (ok) editingLevel = null
                        }
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (levels.isEmpty()) {
                        item {
                            Text(
                                text = if (isBn) "এখনো কোনো লেভেল তৈরি করা হয়নি। 'নতুন লেভেল' বাটনে চাপুন।"
                                else "No levels created yet. Tap 'Add Level' to create one.",
                                color = Color(0xFF6B7280),
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        items(levels, key = { it.id }) { lvl ->
                            Surface(
                                color = if (lvl.isEnabled) MonetAmberBg else Color(0xFFF3F4F6),
                                border = BorderStroke(1.dp, if (lvl.isEnabled) MonetAmberBorder else Color(0xFFD1D5DB)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isBn) lvl.nameBn else lvl.nameEn,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = Color(0xFF111827)
                                            )
                                            Text(
                                                text = "${if (isBn) "আয় ভাগ" else "Share"}: ${lvl.revenueSharePercent}%",
                                                fontSize = 12.sp,
                                                color = MonetGreenAccent,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Switch(
                                            checked = lvl.isEnabled,
                                            onCheckedChange = { onToggleLevel(lvl.id, it) },
                                            modifier = Modifier.testTag("owner_level_switch_${lvl.id}")
                                        )
                                    }
                                    val summaryLine = buildList {
                                        if (lvl.subscribersEnabled) add("Subs ${lvl.requiredSubscribers}")
                                        if (lvl.longWatchTimeEnabled) add("Long ${lvl.requiredLongWatchValue} ${lvl.longWatchUnit.lowercase()}")
                                        if (lvl.shortViewsEnabled) add("Shorts ${lvl.requiredShortViews}")
                                        if (lvl.liveEligibilityEnabled) add("Live ${lvl.requiredLiveDurationValue} ${lvl.liveDurationUnit.lowercase()}")
                                    }.joinToString(" • ")
                                    Text(summaryLine, fontSize = 11.sp, color = Color(0xFF4B5563))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { editingLevel = lvl },
                                            modifier = Modifier.weight(1f).testTag("owner_edit_level_${lvl.id}")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isBn) "সম্পাদনা" else "Edit", fontSize = 12.sp)
                                        }
                                        OutlinedButton(
                                            onClick = { onDeleteLevel(lvl.id) },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MonetRedAccent),
                                            modifier = Modifier.weight(1f).testTag("owner_delete_level_${lvl.id}")
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isBn) "মুছুন" else "Delete", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isBn) "বন্ধ করুন" else "Close")
            }
        }
    )
}

@Composable
private fun LevelEditorForm(
    initial: MonetizationLevelEntity,
    isBn: Boolean,
    onCancel: () -> Unit,
    onSave: (MonetizationLevelEntity) -> Unit
) {
    var nameBn by remember { mutableStateOf(initial.nameBn) }
    var nameEn by remember { mutableStateOf(initial.nameEn) }
    var benefitsBn by remember { mutableStateOf(initial.benefitsBn) }
    var benefitsEn by remember { mutableStateOf(initial.benefitsEn) }
    var shareStr by remember { mutableStateOf(initial.revenueSharePercent.toString()) }
    var orderStr by remember { mutableStateOf(initial.sortOrder.toString()) }

    var subsOn by remember { mutableStateOf(initial.subscribersEnabled) }
    var subsStr by remember { mutableStateOf(initial.requiredSubscribers.toString()) }
    var longOn by remember { mutableStateOf(initial.longWatchTimeEnabled) }
    var longStr by remember { mutableStateOf(initial.requiredLongWatchValue.toString()) }
    var longUnit by remember { mutableStateOf(initial.longWatchUnit) }
    var shortOn by remember { mutableStateOf(initial.shortViewsEnabled) }
    var shortStr by remember { mutableStateOf(initial.requiredShortViews.toString()) }
    var liveOn by remember { mutableStateOf(initial.liveEligibilityEnabled) }
    var liveStr by remember { mutableStateOf(initial.requiredLiveDurationValue.toString()) }
    var liveUnit by remember { mutableStateOf(initial.liveDurationUnit) }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            OutlinedTextField(
                value = nameBn,
                onValueChange = { nameBn = it },
                label = { Text(if (isBn) "লেভেলের নাম (বাংলা)" else "Level Name (Bengali)") },
                modifier = Modifier.fillMaxWidth().testTag("level_editor_name_bn"),
                singleLine = true
            )
        }
        item {
            OutlinedTextField(
                value = nameEn,
                onValueChange = { nameEn = it },
                label = { Text(if (isBn) "লেভেলের নাম (ইংরেজি)" else "Level Name (English)") },
                modifier = Modifier.fillMaxWidth().testTag("level_editor_name_en"),
                singleLine = true
            )
        }
        item {
            OutlinedTextField(
                value = benefitsBn,
                onValueChange = { benefitsBn = it },
                label = { Text(if (isBn) "সুবিধা সমূহ (বাংলা)" else "Benefits (Bengali)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2
            )
        }
        item {
            OutlinedTextField(
                value = benefitsEn,
                onValueChange = { benefitsEn = it },
                label = { Text(if (isBn) "সুবিধা সমূহ (ইংরেজি)" else "Benefits (English)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = shareStr,
                    onValueChange = { shareStr = it.filter(Char::isDigit) },
                    label = { Text(if (isBn) "আয় ভাগ %" else "Rev Share %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("level_editor_share_input"),
                    singleLine = true
                )
                OutlinedTextField(
                    value = orderStr,
                    onValueChange = { orderStr = it.filter(Char::isDigit) },
                    label = { Text(if (isBn) "ক্রম" else "Order") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Checkbox(checked = subsOn, onCheckedChange = { subsOn = it })
                OutlinedTextField(
                    value = subsStr,
                    onValueChange = { subsStr = it.filter(Char::isDigit) },
                    enabled = subsOn,
                    label = { Text(if (isBn) "সাবস্ক্রাইবার" else "Subscribers") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Checkbox(checked = longOn, onCheckedChange = { longOn = it })
                OutlinedTextField(
                    value = longStr,
                    onValueChange = { longStr = it.filter(Char::isDigit) },
                    enabled = longOn,
                    label = { Text(if (isBn) "লং ওয়াচ টাইম" else "Long Watch") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OwnerUnitDropdown(
                    selectedUnitCode = longUnit,
                    options = listOf(
                        MonetizationTimeUnit.HOURS.code to (if (isBn) "ঘণ্টা" else "Hrs"),
                        MonetizationTimeUnit.MINUTES.code to (if (isBn) "মিনিট" else "Min")
                    ),
                    enabled = longOn,
                    containerColor = MonetBlueAccent,
                    tag = "level_editor_long_unit",
                    onSelect = { longUnit = it }
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Checkbox(checked = shortOn, onCheckedChange = { shortOn = it })
                OutlinedTextField(
                    value = shortStr,
                    onValueChange = { shortStr = it.filter(Char::isDigit) },
                    enabled = shortOn,
                    label = { Text(if (isBn) "শর্টস ভিউ" else "Shorts Views") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Checkbox(checked = liveOn, onCheckedChange = { liveOn = it })
                OutlinedTextField(
                    value = liveStr,
                    onValueChange = { liveStr = it.filter(Char::isDigit) },
                    enabled = liveOn,
                    label = { Text(if (isBn) "লাইভ সময়" else "Live Time") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OwnerUnitDropdown(
                    selectedUnitCode = liveUnit,
                    options = listOf(
                        MonetizationTimeUnit.MINUTES.code to (if (isBn) "মিনিট" else "Min"),
                        MonetizationTimeUnit.HOURS.code to (if (isBn) "ঘণ্টা" else "Hrs")
                    ),
                    enabled = liveOn,
                    containerColor = MonetLiveAccent,
                    tag = "level_editor_live_unit",
                    onSelect = { liveUnit = it }
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
                Button(
                    onClick = {
                        onSave(
                            initial.copy(
                                nameBn = nameBn,
                                nameEn = nameEn,
                                benefitsBn = benefitsBn,
                                benefitsEn = benefitsEn,
                                revenueSharePercent = shareStr.toIntOrNull() ?: 55,
                                sortOrder = orderStr.toIntOrNull() ?: 1,
                                subscribersEnabled = subsOn,
                                requiredSubscribers = subsStr.toIntOrNull() ?: 0,
                                longWatchTimeEnabled = longOn,
                                requiredLongWatchValue = longStr.toIntOrNull() ?: 0,
                                longWatchUnit = longUnit,
                                shortViewsEnabled = shortOn,
                                requiredShortViews = shortStr.toLongOrNull() ?: 0L,
                                liveEligibilityEnabled = liveOn,
                                requiredLiveDurationValue = liveStr.toIntOrNull() ?: 0,
                                liveDurationUnit = liveUnit
                            )
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("level_editor_save_btn")
                ) {
                    Text(if (isBn) "সংরক্ষণ" else "Save")
                }
            }
        }
    }
}

@Composable
private fun OwnerMonetizationApplicationsList(
    applications: List<MonetizationApplicationEntity>,
    channels: List<com.example.data.local.ChannelEntity>,
    isBn: Boolean,
    onApproveApp: (String, String) -> Unit,
    onRejectApp: (String, String) -> Unit,
    onApproveLegacyChannel: (String, String) -> Unit,
    onRejectLegacyChannel: (String, String) -> Unit
) {
    val appChannelIds = remember(applications) {
        applications.filter { it.status == "PENDING_REVIEW" }.map { it.channelId }.toSet()
    }
    val legacyPendingChannels = remember(channels, appChannelIds) {
        channels.filter { it.monetizationStatus == MonetizationStatus.PENDING_REVIEW && it.id !in appChannelIds }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (applications.isEmpty() && legacyPendingChannels.isEmpty()) {
            item {
                Surface(
                    color = Color.White,
                    border = BorderStroke(1.dp, MonetBlueBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Inbox, contentDescription = null, tint = MonetPurpleBright, modifier = Modifier.size(40.dp))
                        Text(
                            text = if (isBn) "কোনো মনিটাইজেশন আবেদন নেই" else "No Monetization Applications Yet",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111827)
                        )
                    }
                }
            }
        } else {
            items(applications, key = { it.id }) { app ->
                var noteInput by remember(app.id) { mutableStateOf(app.ownerReviewNote) }
                val statusColor = when (app.status) {
                    "APPROVED" -> MonetGreenAccent
                    "REJECTED" -> MonetRedAccent
                    else -> MonetAmberAccent
                }
                Surface(
                    color = Color.White,
                    border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("owner_monet_app_card_${app.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.channelName, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = Color(0xFF111827))
                                if (app.appliedLevelName.isNotBlank()) {
                                    Text(
                                        text = "${if (isBn) "লেভেল" else "Level"}: ${app.appliedLevelName}",
                                        fontSize = 12.sp,
                                        color = MonetPurpleBright,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Surface(color = statusColor.copy(alpha = 0.14f), shape = RoundedCornerShape(50)) {
                                Text(
                                    text = app.status,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isBn) {
                                "সাবস্ক্রাইবার: ${app.subscribersSnapshot} • লং ওয়াচ: ${"%.1f".format(app.longWatchMinutesSnapshot / 60.0)} ঘণ্টা • শর্টস ভিউ: ${app.shortValidViewsSnapshot} • লাইভ: ${"%.1f".format(app.liveDurationMinutesSnapshot)} মিনিট (দর্শক: ${app.liveMaxPeakViewersSnapshot})"
                            } else {
                                "Subs: ${app.subscribersSnapshot} • Long Watch: ${"%.1f".format(app.longWatchMinutesSnapshot / 60.0)} hrs • Shorts: ${app.shortValidViewsSnapshot} • Live: ${"%.1f".format(app.liveDurationMinutesSnapshot)} min (Peak: ${app.liveMaxPeakViewersSnapshot})"
                            },
                            fontSize = 12.sp,
                            color = Color(0xFF374151)
                        )
                        if (app.applicantNote.isNotBlank()) {
                            Text(
                                text = "${if (isBn) "আবেদনকারীর নোট" else "Applicant Note"}: ${app.applicantNote}",
                                fontSize = 12.sp,
                                color = Color(0xFF4B5563)
                            )
                        }
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            label = { Text(if (isBn) "মালিকের মন্তব্য (ঐচ্ছিক)" else "Owner Review Note (Optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onApproveApp(app.id, noteInput.ifBlank { "Verified & approved by App Owner." }) },
                                colors = ButtonDefaults.buttonColors(containerColor = MonetGreenAccent, contentColor = Color.White),
                                modifier = Modifier.weight(1f).testTag("owner_monet_approve_app_${app.id}")
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "অনুমোদন" else "Approve", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onRejectApp(app.id, noteInput.ifBlank { "Eligibility review failed." }) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MonetRedAccent),
                                border = BorderStroke(1.dp, MonetRedAccent),
                                modifier = Modifier.weight(1f).testTag("owner_monet_reject_app_${app.id}")
                            ) {
                                Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isBn) "প্রত্যাখ্যান" else "Reject", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            items(legacyPendingChannels, key = { it.id }) { ch ->
                Surface(
                    color = Color.White,
                    border = BorderStroke(1.dp, MonetAmberAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${ch.name} (${ch.handle})", fontWeight = FontWeight.Bold, color = Color(0xFF111827))
                        Text("Subscribers: ${ch.subscriberCount}", fontSize = 12.sp, color = Color(0xFF374151))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApproveLegacyChannel(ch.id, "Approved by App Owner") },
                                colors = ButtonDefaults.buttonColors(containerColor = MonetGreenAccent, contentColor = Color.White),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (isBn) "অনুমোদন" else "Approve") }
                            OutlinedButton(
                                onClick = { onRejectLegacyChannel(ch.id, "Rejected by App Owner") },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MonetRedAccent),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (isBn) "প্রত্যাখ্যান" else "Reject") }
                        }
                    }
                }
            }
        }
    }
}
