package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelStudioOverrideEntity
import com.example.data.local.StudioGlobalConfigEntity
import com.example.model.StudioAccessResolver
import com.example.model.StudioFeatureKey
import com.example.model.YouDvdAnimationSettingsState
import com.example.ui.components.AdminSettingAnimationGate
import com.example.ui.components.ChannelAvatar
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxEmerald
import com.example.ui.viewmodel.TuboxViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerTuboxStudioControlScreen(
    vm: TuboxViewModel,
    channels: List<ChannelEntity>,
    isBn: Boolean,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val globalConfig by vm.studioGlobalConfig.collectAsStateWithLifecycle()
    val allOverrides by vm.allChannelStudioOverrides.collectAsStateWithLifecycle()
    val animationSettings by vm.animationSettings.collectAsStateWithLifecycle(initialValue = YouDvdAnimationSettingsState())

    var controlModeTab by remember { mutableIntStateOf(0) } // 0 = Complete + Global (15), 1 = Individual Channel
    var selectedChannelId by remember {
        mutableStateOf(channels.firstOrNull()?.id.orEmpty())
    }
    LaunchedEffect(channels) {
        if (selectedChannelId.isBlank() || channels.none { it.id == selectedChannelId }) {
            selectedChannelId = channels.firstOrNull()?.id.orEmpty()
        }
    }

    val globalDisabled = remember(globalConfig.disabledFeaturesCsv) {
        StudioFeatureKey.parseCsv(globalConfig.disabledFeaturesCsv)
    }
    val globalEnabledCount = StudioFeatureKey.entries.size - globalDisabled.size

    AdminSettingAnimationGate(
        triggerKey = controlModeTab,
        enabled = animationSettings.adminPanelAnimationEnabled,
        style = animationSettings.activeStyle,
        durationMs = animationSettings.adminTransitionDurationMs
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (isBn) "YOU DVD — সম্পূর্ণ Studio নিয়ন্ত্রণ" else "YOU DVD — Studio Owner Control",
                                fontWeight = FontWeight.Bold
                            )
                        Text(
                            text = if (isBn) {
                                "Master: ${if (globalConfig.masterStudioEnabled) "✓ চালু" else "✕ বন্ধ"} • Global: $globalEnabledCount/15 সক্রিয়"
                            } else {
                                "Master: ${if (globalConfig.masterStudioEnabled) "ON" else "OFF"} • Global: $globalEnabledCount/15 active"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (globalConfig.masterStudioEnabled) TuboxEmerald else MaterialTheme.colorScheme.error
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("owner_tubox_control_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isBn) "সব সেটিংসে ফিরুন" else "Back to All Settings"
                        )
                    }
                }
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_tubox_studio_control_screen")
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = controlModeTab) {
                Tab(
                    selected = controlModeTab == 0,
                    onClick = { controlModeTab = 0 },
                    text = {
                        Text(
                            text = if (isBn) "সম্পূর্ণ ও গ্লোবাল (১৫)" else "Master & Global (15)",
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag("owner_studio_tab_global")
                )
                Tab(
                    selected = controlModeTab == 1,
                    onClick = { controlModeTab = 1 },
                    text = {
                        Text(
                            text = if (isBn) "নির্দিষ্ট চ্যানেল (${channels.size})" else "Per Channel (${channels.size})",
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag("owner_studio_tab_channel")
                )
            }

            if (controlModeTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // গ. Complete Studio Control (Master Switch)
                    item {
                        MasterStudioControlCard(
                            masterEnabled = globalConfig.masterStudioEnabled,
                            isBn = isBn,
                            onSetMasterEnabled = { enabled ->
                                vm.ownerSetCompleteStudioEnabled(enabled)
                            }
                        )
                    }

                    // ক. Global Feature Control Header
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (isBn) "ক. গ্লোবাল ফিচার কন্ট্রোল (Global Feature Control)" else "A. Global Feature Control (All Channels)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isBn) {
                                        "এখান থেকে যেকোনো ফিচার বন্ধ (✕) করলে সকল চ্যানেলের জন্য বন্ধ হবে। পুনরায় চালু (✓) করলে চ্যানেলের পূর্বের সব ডেটা ও সেটিংস অক্ষতভাবে ফিরে আসবে।"
                                    } else {
                                        "Turning any feature OFF (✕) disables it for all channels globally. Existing channel data stays preserved."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // All 15 Studio Features with Green Check ✓ & Red Cross ✕
                    items(StudioFeatureKey.entries, key = { it.key }) { feature ->
                        val isGlobalOn = feature !in globalDisabled
                        GlobalStudioFeatureRow(
                            feature = feature,
                            isEnabled = isGlobalOn,
                            masterActive = globalConfig.masterStudioEnabled,
                            isBn = isBn,
                            onEnable = { vm.ownerSetGlobalStudioFeature(feature, true) },
                            onDisable = { vm.ownerSetGlobalStudioFeature(feature, false) }
                        )
                    }
                }
            } else {
                // খ. Individual Channel Control
                val selectedChannel = channels.firstOrNull { it.id == selectedChannelId }
                val channelOverride = allOverrides.firstOrNull { it.channelId == selectedChannelId }
                    ?: ChannelStudioOverrideEntity(channelId = selectedChannelId)
                val effectiveAccess = remember(globalConfig, channelOverride) {
                    StudioAccessResolver.resolve(
                        masterStudioEnabled = globalConfig.masterStudioEnabled,
                        globalDisabledFeaturesCsv = globalConfig.disabledFeaturesCsv,
                        channelStudioOverride = channelOverride.studioEnabledOverride,
                        channelEnabledOverridesCsv = channelOverride.enabledOverridesCsv,
                        channelDisabledOverridesCsv = channelOverride.disabledOverridesCsv
                    )
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (isBn) "খ. নির্দিষ্ট চ্যানেল নির্বাচন করুন" else "B. Select Specific Channel",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (channels.isEmpty()) {
                                    Text(
                                        text = if (isBn) "এখনো কোনো চ্যানেল তৈরি হয়নি।" else "No channels available yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    channels.forEach { ch ->
                                        val isSelected = ch.id == selectedChannelId
                                        Surface(
                                            onClick = { selectedChannelId = ch.id },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("owner_select_channel_${ch.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                ChannelAvatar(name = ch.name, avatarUri = ch.avatarUri, size = 34.dp)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(ch.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        "${ch.handle} • ${ch.subscriberCount} subs",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (isSelected) {
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (selectedChannel != null) {
                        // Channel Master Override
                        item {
                            ChannelMasterOverrideCard(
                                channel = selectedChannel,
                                globalMaster = globalConfig.masterStudioEnabled,
                                channelOverride = channelOverride.studioEnabledOverride,
                                effectiveChannelStudio = effectiveAccess.channelStudioEnabled,
                                isBn = isBn,
                                onSetOverride = { ov ->
                                    vm.ownerSetChannelStudioMasterOverride(selectedChannel.id, ov)
                                }
                            )
                        }

                        // All 15 Features for this specific channel
                        val channelEnabledSet = StudioFeatureKey.parseCsv(channelOverride.enabledOverridesCsv)
                        val channelDisabledSet = StudioFeatureKey.parseCsv(channelOverride.disabledOverridesCsv)

                        items(StudioFeatureKey.entries, key = { "${selectedChannel.id}_${it.key}" }) { feature ->
                            val isGlobalOn = feature !in globalDisabled
                            val chOverrideState: Boolean? = when {
                                feature in channelDisabledSet -> false
                                feature in channelEnabledSet -> true
                                else -> null
                            }
                            val effective = effectiveAccess.isEnabled(feature)

                            ChannelFeatureControlRow(
                                feature = feature,
                                isGlobalOn = isGlobalOn,
                                masterActive = effectiveAccess.channelStudioEnabled,
                                overrideState = chOverrideState,
                                effectiveOn = effective,
                                isBn = isBn,
                                onSetOverride = { state ->
                                    vm.ownerSetChannelStudioFeatureOverride(selectedChannel.id, feature, state)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun MasterStudioControlCard(
    masterEnabled: Boolean,
    isBn: Boolean,
    onSetMasterEnabled: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (masterEnabled) TuboxEmerald.copy(alpha = 0.13f) else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        ),
        border = BorderStroke(
            1.5.dp,
            if (masterEnabled) TuboxEmerald else MaterialTheme.colorScheme.error
        )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (masterEnabled) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                    contentDescription = null,
                    tint = if (masterEnabled) TuboxEmerald else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(30.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "গ. সম্পূর্ণ Studio কন্ট্রোল (Master Switch)" else "C. Complete Studio Control (Master Switch)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (masterEnabled) {
                            if (isBn) "বর্তমান অবস্থা: ✓ সকল চ্যানেলের জন্য YOU DVD Studio চালু আছে" else "Active: ✓ YOU DVD Studio enabled across platform"
                        } else {
                            if (isBn) "বর্তমান অবস্থা: ✕ সকল চ্যানেল মালিকের জন্য YOU DVD Studio বন্ধ আছে" else "Disabled: ✕ Complete YOU DVD Studio disabled for all channel owners"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onSetMasterEnabled(true) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (masterEnabled) TuboxEmerald else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (masterEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("owner_master_studio_on_btn")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "✓ Studio চালু" else "✓ Turn ON", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { onSetMasterEnabled(false) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!masterEnabled) Color(0xFFD32F2F) else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (!masterEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("owner_master_studio_off_btn")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "✕ Studio বন্ধ" else "✕ Turn OFF", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GlobalStudioFeatureRow(
    feature: StudioFeatureKey,
    isEnabled: Boolean,
    masterActive: Boolean,
    isBn: Boolean,
    onEnable: () -> Unit,
    onDisable: () -> Unit
) {
    val greenColor = Color(0xFF16A34A)
    val redColor = Color(0xFFDC2626)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            1.dp,
            if (isEnabled) greenColor.copy(alpha = 0.35f) else redColor.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = feature.label(isBn),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                val statusText = when {
                    !masterActive -> if (isBn) "Global: ${if (isEnabled) "✓" else "✕"} (Master Studio বন্ধ থাকায় নিষ্ক্রিয়)" else "Global ${if (isEnabled) "ON" else "OFF"} (Overridden by Master OFF)"
                    isEnabled -> if (isBn) "সব চ্যানেলের জন্য চালু (✓)" else "Enabled for all channels (✓)"
                    else -> if (isBn) "সব চ্যানেলের জন্য বন্ধ (✕)" else "Disabled for all channels (✕)"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isEnabled && masterActive) greenColor else redColor
                )
            }

            // Green Check (✓ = চালু)
            FilledIconButton(
                onClick = onEnable,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isEnabled) greenColor else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isEnabled) Color.White else greenColor
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("owner_global_${feature.key.lowercase()}_on")
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = if (isBn) "${feature.titleEn} চালু করুন" else "Enable ${feature.titleEn}"
                )
            }

            // Red Cross (✕ = বন্ধ)
            FilledIconButton(
                onClick = onDisable,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (!isEnabled) redColor else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (!isEnabled) Color.White else redColor
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("owner_global_${feature.key.lowercase()}_off")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = if (isBn) "${feature.titleEn} বন্ধ করুন" else "Disable ${feature.titleEn}"
                )
            }
        }
    }
}

@Composable
private fun ChannelMasterOverrideCard(
    channel: ChannelEntity,
    globalMaster: Boolean,
    channelOverride: Boolean?,
    effectiveChannelStudio: Boolean,
    isBn: Boolean,
    onSetOverride: (Boolean?) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isBn) "${channel.name} — চ্যানেল Studio মাস্টার কন্ট্রোল" else "${channel.name} — Channel Studio Master",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (!globalMaster) {
                    if (isBn) "সতর্কতা: সম্পূর্ণ Studio গ্লোবালি বন্ধ (✕) থাকায় এই চ্যানেলের Studio-ও বন্ধ থাকবে।" else "Notice: Master Studio is OFF globally, so this channel's Studio is blocked."
                } else {
                    if (isBn) {
                        "কার্যকর অবস্থা: ${if (effectiveChannelStudio) "✓ চালু" else "✕ বন্ধ"}"
                    } else {
                        "Effective state: ${if (effectiveChannelStudio) "✓ Enabled" else "✕ Disabled"}"
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (effectiveChannelStudio) TuboxEmerald else MaterialTheme.colorScheme.error
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = channelOverride == null,
                    onClick = { onSetOverride(null) },
                    label = { Text(if (isBn) "Global অনুসরণ" else "Follow Global") },
                    modifier = Modifier.testTag("owner_ch_master_reset")
                )
                FilterChip(
                    selected = channelOverride == true,
                    onClick = { onSetOverride(true) },
                    label = { Text(if (isBn) "✓ চালু" else "✓ Enable") },
                    modifier = Modifier.testTag("owner_ch_master_on")
                )
                FilterChip(
                    selected = channelOverride == false,
                    onClick = { onSetOverride(false) },
                    label = { Text(if (isBn) "✕ বন্ধ" else "✕ Disable") },
                    modifier = Modifier.testTag("owner_ch_master_off")
                )
            }
        }
    }
}

@Composable
private fun ChannelFeatureControlRow(
    feature: StudioFeatureKey,
    isGlobalOn: Boolean,
    masterActive: Boolean,
    overrideState: Boolean?,
    effectiveOn: Boolean,
    isBn: Boolean,
    onSetOverride: (Boolean?) -> Unit
) {
    val greenColor = Color(0xFF16A34A)
    val redColor = Color(0xFFDC2626)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            1.dp,
            if (effectiveOn) greenColor.copy(alpha = 0.35f) else redColor.copy(alpha = 0.45f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(feature.label(isBn), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val note = when {
                        !masterActive -> if (isBn) "✕ চ্যানেল/মাস্টার Studio বন্ধ" else "✕ Overridden by Master OFF"
                        !isGlobalOn -> if (isBn) "✕ Global থেকে বন্ধ (চ্যানেল ওভাররাইড প্রযোজ্য নয়)" else "✕ Disabled Globally (overrides channel)"
                        effectiveOn -> if (isBn) "✓ এই চ্যানেলে কার্যকর ও চালু" else "✓ Effective ON for this channel"
                        else -> if (isBn) "✕ এই চ্যানেলের জন্য বন্ধ" else "✕ Effective OFF for this channel"
                    }
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (effectiveOn) greenColor else redColor
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledIconButton(
                        onClick = { onSetOverride(true) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (overrideState == true) greenColor else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (overrideState == true) Color.White else greenColor
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("owner_ch_${feature.key.lowercase()}_on")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = "Enable for channel")
                    }

                    FilledIconButton(
                        onClick = { onSetOverride(false) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (overrideState == false) redColor else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (overrideState == false) Color.White else redColor
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("owner_ch_${feature.key.lowercase()}_off")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Disable for channel")
                    }

                    if (overrideState != null) {
                        TextButton(
                            onClick = { onSetOverride(null) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("owner_ch_${feature.key.lowercase()}_reset")
                        ) {
                            Text(if (isBn) "রিসেট" else "Reset", color = TuboxAmber)
                        }
                    }
                }
            }
        }
    }
}
