package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.ShortCreatorLocalization
import com.example.localization.TuboxUiStrings
import com.example.ui.components.HubCreationEmblemType
import com.example.ui.components.TuboxBrandMark
import com.example.ui.components.YouDvdCreationTypeEmblem
import com.example.ui.theme.BrandDeepBlack
import com.example.ui.theme.BrandElectricBlue
import com.example.ui.theme.BrandNeonCyan
import com.example.ui.theme.BrandNeonMagenta
import com.example.ui.theme.BrandSilverMuted
import com.example.ui.theme.BrandSilverWhite
import com.example.ui.theme.BrandVibrantPurple
import com.example.ui.viewmodel.TuboxViewModel

/**
 * Home Page Plus (+) Entry Hub:
 * Strictly displays the 3 separate creation flows:
 * 1. Long Video
 * 2. Short Video -> opens Full-Screen Vertical Creator Studio immediately
 * 3. Live Streaming
 */
@Composable
fun PlusCreationHubScreen(
    vm: TuboxViewModel,
    strings: TuboxUiStrings,
    onOpenShortCreator: (draftId: String?) -> Unit,
    onOpenLiveStreaming: () -> Unit,
    onLongUploaded: () -> Unit,
    onCreateChannel: () -> Unit
) {
    val language by vm.language.collectAsStateWithLifecycle()
    val s = remember(language) { ShortCreatorLocalization.forLanguage(language) }
    val config by vm.platformConfig.collectAsStateWithLifecycle()
    val simpleConfig by vm.simpleVideoConfig.collectAsStateWithLifecycle()
    val drafts by vm.myShortDrafts.collectAsStateWithLifecycle()

    var showLongVideoWizard by remember { mutableStateOf(false) }

    if (showLongVideoWizard) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(tonalElevation = 2.dp, color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = { showLongVideoWizard = false },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("← ${s.hubTitle}")
                    }
                    Text(
                        text = s.longVideoOption,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                SimpleVideoUploadScreen(
                    vm = vm,
                    strings = strings,
                    onUploaded = onLongUploaded,
                    onCreateChannel = onCreateChannel
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        BrandDeepBlack,
                        Color(0xFF100824),
                        BrandDeepBlack
                    )
                )
            ),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TuboxBrandMark(compact = false)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = s.hubTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = BrandSilverWhite
                )
                Text(
                    text = s.hubSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrandSilverMuted
                )
            }
        }

        // Option 1: Simple / Long Video
        if (config.videoUploadsEnabled && simpleConfig.effectiveUploadEnabled) {
            item {
                CreationHubOptionCard(
                    title = s.longVideoOption,
                    subtitle = s.longVideoDesc,
                    emblemType = HubCreationEmblemType.LONG_VIDEO,
                    accentBrush = Brush.linearGradient(listOf(BrandElectricBlue, BrandNeonCyan)),
                    testTag = "plus_hub_long_video_btn",
                    onClick = { showLongVideoWizard = true }
                )
            }
        }

        // Option 2: Short Video (Immediately opens full-screen Vertical Short Creator Studio)
        if (config.shortsEnabled) {
            item {
                CreationHubOptionCard(
                    title = s.shortVideoOption,
                    subtitle = s.shortVideoDesc,
                    emblemType = HubCreationEmblemType.SHORT_VIDEO,
                    accentBrush = Brush.linearGradient(listOf(BrandVibrantPurple, BrandNeonMagenta)),
                    testTag = "plus_hub_short_video_btn",
                    onClick = { onOpenShortCreator(null) }
                )
            }
        }

        // Option 3: Live Streaming
        if (com.example.live.LiveFeatureGate.isAnyLiveEnabled(config)) {
            item {
                CreationHubOptionCard(
                    title = s.liveOption,
                    subtitle = s.liveDesc,
                    emblemType = HubCreationEmblemType.LIVE_STREAM,
                    accentBrush = Brush.linearGradient(listOf(BrandNeonCyan, BrandElectricBlue)),
                    testTag = "plus_hub_live_btn",
                    onClick = onOpenLiveStreaming
                )
            }
        }

        // Quick Shortcut to Saved Short Drafts
        if (drafts.isNotEmpty() && config.shortsEnabled) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF161329),
                    border = BorderStroke(1.dp, BrandVibrantPurple.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenShortCreator(drafts.first().id) }
                        .testTag("plus_hub_drafts_shortcut")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Drafts,
                            contentDescription = s.draftsTitle,
                            tint = BrandNeonMagenta
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${s.draftsTitle} (${drafts.size})",
                                color = BrandSilverWhite,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = drafts.first().title.ifBlank { s.reopenDraftBtn },
                                color = BrandSilverMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = BrandNeonCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreationHubOptionCard(
    title: String,
    subtitle: String,
    emblemType: HubCreationEmblemType,
    accentBrush: Brush,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF141126),
        border = BorderStroke(1.5.dp, accentBrush),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 94.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            YouDvdCreationTypeEmblem(type = emblemType)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    color = BrandSilverWhite,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = BrandSilverMuted,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = title,
                tint = BrandSilverWhite
            )
        }
    }
}
