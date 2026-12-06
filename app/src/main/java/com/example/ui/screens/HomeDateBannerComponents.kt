package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NewsPromotionEntity
import com.example.data.local.PlatformConfigEntity
import com.example.model.HomeDateDisplayMode
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HomeDateBannerResolution(
    val bnText: String,
    val enText: String,
    val canCycleBoth: Boolean,
    val singleFixedText: String,
    val bnDurationMs: Long,
    val enDurationMs: Long
)

private fun toBengaliDigits(input: String): String {
    val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    return buildString(input.length) {
        for (ch in input) {
            if (ch in '0'..'9') append(bnDigits[ch - '0']) else append(ch)
        }
    }
}

fun formatDefaultBanglaDateBanner(nowMs: Long = System.currentTimeMillis()): String {
    val fmt = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("bn-BD"))
    return toBengaliDigits(fmt.format(Date(nowMs)))
}

fun formatDefaultEnglishDateBanner(nowMs: Long = System.currentTimeMillis()): String {
    val fmt = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH)
    return fmt.format(Date(nowMs))
}

fun resolveHomeDateBannerContent(
    config: PlatformConfigEntity,
    nowMs: Long = System.currentTimeMillis()
): HomeDateBannerResolution {
    val hasOwnerBn = config.homeDateTextBn.isNotEmpty()
    val hasOwnerEn = config.homeDateTextEn.isNotEmpty()

    // Fallback to device date ONLY when both owner fields are empty.
    // Whenever the Owner provides text, preserve exact characters verbatim (no trim/format changes).
    val bnText = if (!hasOwnerBn && !hasOwnerEn) formatDefaultBanglaDateBanner(nowMs) else config.homeDateTextBn
    val enText = if (!hasOwnerBn && !hasOwnerEn) formatDefaultEnglishDateBanner(nowMs) else config.homeDateTextEn

    val mode = HomeDateDisplayMode.fromRaw(config.homeDateDisplayMode)
    val bnDurationMs = config.homeDateBnDurationSeconds.coerceIn(1, 3600) * 1000L
    val enDurationMs = config.homeDateEnDurationSeconds.coerceIn(1, 3600) * 1000L

    val canCycleBoth = mode == HomeDateDisplayMode.AUTO_SWITCH &&
        config.homeDateAutoSwitchEnabled &&
        bnText.isNotEmpty() &&
        enText.isNotEmpty()

    val singleFixedText = when (mode) {
        HomeDateDisplayMode.BENGALI_ONLY -> bnText.ifEmpty { enText }
        HomeDateDisplayMode.ENGLISH_ONLY -> enText.ifEmpty { bnText }
        HomeDateDisplayMode.AUTO_SWITCH -> bnText.ifEmpty { enText }
    }

    return HomeDateBannerResolution(
        bnText = bnText,
        enText = enText,
        canCycleBoth = canCycleBoth,
        singleFixedText = singleFixedText,
        bnDurationMs = bnDurationMs,
        enDurationMs = enDurationMs
    )
}

fun buildCombinedNewsHeadline(newsItems: List<NewsPromotionEntity>): String {
    return newsItems
        .filter { it.isEnabled && it.title.isNotBlank() }
        .joinToString(separator = "   •   ") { it.title.trim() }
}

@Composable
private fun rememberHomeDateDisplayedText(config: PlatformConfigEntity): String {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val resolved = remember(
        config.homeDateTextBn,
        config.homeDateTextEn,
        config.homeDateDisplayMode,
        config.homeDateAutoSwitchEnabled,
        config.homeDateBnDurationSeconds,
        config.homeDateEnDurationSeconds,
        nowMs
    ) {
        resolveHomeDateBannerContent(config, nowMs)
    }

    var showBangla by remember(resolved) { mutableStateOf(true) }

    LaunchedEffect(resolved) {
        if (resolved.canCycleBoth) {
            showBangla = true
            while (true) {
                kotlinx.coroutines.delay(resolved.bnDurationMs)
                showBangla = false
                kotlinx.coroutines.delay(resolved.enDurationMs)
                showBangla = true
            }
        }
    }

    return if (resolved.canCycleBoth) {
        if (showBangla) resolved.bnText else resolved.enText
    } else {
        resolved.singleFixedText
    }
}

@Composable
fun HomeDayDateHeaderBox(
    config: PlatformConfigEntity,
    isBn: Boolean,
    modifier: Modifier = Modifier
) {
    if (!config.homeDateBannerEnabled) return
    val displayedText = rememberHomeDateDisplayedText(config)
    if (displayedText.isEmpty()) return

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bannerGradient = remember(isDark) {
        if (isDark) {
            Brush.horizontalGradient(
                colors = listOf(Color(0xFF2B1746), Color(0xFF3E1838), Color(0xFF281542))
            )
        } else {
            Brush.horizontalGradient(
                colors = listOf(Color(0xFFF3E8FF), Color(0xFFFDE7F3), Color(0xFFF5E6FF))
            )
        }
    }
    val borderColor = if (isDark) Color(0xFF9333EA).copy(alpha = 0.55f) else Color(0xFFE1BDFD)
    val iconTintColor = if (isDark) Color(0xFFF0ABFC) else Color(0xFF7E22CE)
    val dateTextColor = if (isDark) Color(0xFFF5F3FF) else Color(0xFF3B0764)

    Surface(
        modifier = modifier
            .widthIn(max = 270.dp)
            .testTag("home_day_date_banner"),
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .background(bannerGradient)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CalendarMonth,
                contentDescription = if (isBn) "আজকের দিন ও তারিখ" else "Day and date",
                tint = iconTintColor,
                modifier = Modifier.size(13.dp)
            )
            AnimatedContent(
                targetState = displayedText,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "home_header_date_text_transition"
            ) { textValue ->
                Text(
                    text = textValue,
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = dateTextColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("home_day_date_text")
                )
            }
        }
    }
}

@Composable
fun HomeNewsPortalBox(
    config: PlatformConfigEntity,
    isBn: Boolean,
    newsItems: List<NewsPromotionEntity>,
    onNewsClick: ((NewsPromotionEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val activeNews = remember(newsItems, config.newsPromotionEnabled) {
        if (config.newsPromotionEnabled) newsItems.filter { it.isEnabled && it.title.isNotBlank() } else emptyList()
    }
    val combinedHeadline = remember(activeNews) { buildCombinedNewsHeadline(activeNews) }
    if (!config.newsPromotionEnabled || combinedHeadline.isEmpty()) return

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bannerGradient = remember(isDark) {
        if (isDark) {
            Brush.horizontalGradient(
                colors = listOf(Color(0xFF2B1746), Color(0xFF3E1838), Color(0xFF281542))
            )
        } else {
            Brush.horizontalGradient(
                colors = listOf(Color(0xFFF3E8FF), Color(0xFFFDE7F3), Color(0xFFF5E6FF))
            )
        }
    }
    val borderColor = if (isDark) Color(0xFF9333EA).copy(alpha = 0.55f) else Color(0xFFE1BDFD)
    val iconTintColor = if (isDark) Color(0xFFF0ABFC) else Color(0xFF7E22CE)
    val newsTextColor = if (isDark) Color(0xFFF9A8D4) else Color(0xFF9D174D)
    val dividerColor = if (isDark) Color(0xFFF472B6).copy(alpha = 0.35f) else Color(0xFFD8B4FE)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_news_portal_box"),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bannerGradient)
                .let { mod ->
                    if (onNewsClick != null && activeNews.isNotEmpty()) {
                        mod.clickable { onNewsClick(activeNews.first()) }
                    } else mod
                }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Newspaper,
                contentDescription = if (isBn) "নিউজ পোর্টাল" else "News Portal",
                tint = iconTintColor,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier
                    .size(width = 22.dp, height = 16.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFDC2626)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(dividerColor)
            )
            NewsTickerRightToLeft(
                text = combinedHeadline,
                textColor = newsTextColor,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Filled.KeyboardDoubleArrowRight,
                contentDescription = null,
                tint = iconTintColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun HomeDayDateBanner(
    config: PlatformConfigEntity,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    newsItems: List<NewsPromotionEntity> = emptyList(),
    onNewsClick: ((NewsPromotionEntity) -> Unit)? = null
) {
    if (!config.homeDateBannerEnabled) return
    val displayedText = rememberHomeDateDisplayedText(config)
    if (displayedText.isEmpty()) return

    val activeNews = remember(newsItems, config.newsPromotionEnabled) {
        if (config.newsPromotionEnabled) newsItems.filter { it.isEnabled && it.title.isNotBlank() } else emptyList()
    }
    val combinedHeadline = remember(activeNews) { buildCombinedNewsHeadline(activeNews) }
    val showNewsTicker = config.newsPromotionEnabled && combinedHeadline.isNotEmpty()

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bannerGradient = remember(isDark) {
        if (isDark) {
            Brush.horizontalGradient(
                colors = listOf(Color(0xFF2B1746), Color(0xFF3E1838), Color(0xFF281542))
            )
        } else {
            Brush.horizontalGradient(
                colors = listOf(Color(0xFFF3E8FF), Color(0xFFFDE7F3), Color(0xFFF5E6FF))
            )
        }
    }
    val borderColor = if (isDark) Color(0xFF9333EA).copy(alpha = 0.55f) else Color(0xFFE1BDFD)
    val iconBgColor = if (isDark) Color(0xFF8B3DFF).copy(alpha = 0.28f) else Color(0xFFEBD4FF)
    val iconTintColor = if (isDark) Color(0xFFF0ABFC) else Color(0xFF7E22CE)
    val dateTextColor = if (isDark) Color(0xFFF5F3FF) else Color(0xFF3B0764)
    val newsTextColor = if (isDark) Color(0xFFF9A8D4) else Color(0xFF9D174D)
    val dividerColor = if (isDark) Color(0xFFF472B6).copy(alpha = 0.35f) else Color(0xFFD8B4FE)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_day_date_banner"),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bannerGradient)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = if (isBn) "আজকের দিন ও তারিখ" else "Day and date",
                    tint = iconTintColor,
                    modifier = Modifier.size(17.dp)
                )
            }

            AnimatedContent(
                targetState = displayedText,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(if (showNewsTicker) 0.46f else 1f),
                label = "home_date_banner_text_transition"
            ) { textValue ->
                Text(
                    text = textValue,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = dateTextColor,
                    maxLines = if (showNewsTicker) 2 else 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("home_day_date_text")
                )
            }

            if (showNewsTicker) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(dividerColor)
                )

                Row(
                    modifier = Modifier
                        .weight(0.54f)
                        .clip(RoundedCornerShape(8.dp))
                        .let { mod ->
                            if (onNewsClick != null && activeNews.isNotEmpty()) {
                                mod.clickable { onNewsClick(activeNews.first()) }
                            } else mod
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(newsTextColor)
                    )
                    NewsTickerRightToLeft(
                        text = combinedHeadline,
                        textColor = newsTextColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsTickerRightToLeft(
    text: String,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val velocityPxPerSec = with(density) { 42.dp.toPx() }
    val preferredGapPx = with(density) { 36.dp.toPx() }
    var textWidthPx by remember(text) { mutableIntStateOf(0) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds(),
        contentAlignment = Alignment.CenterStart
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val gapPx = minOf(preferredGapPx, (containerWidthPx * 0.35f).coerceAtLeast(16f))
        val stepPx = (textWidthPx.toFloat() + gapPx).coerceAtLeast(1f)
        val progressState = if (textWidthPx > 0) {
            val durationMs = ((stepPx / velocityPxPerSec) * 1000f).toInt().coerceIn(2000, 120_000)
            val infiniteTransition = rememberInfiniteTransition(label = "news_ticker_transition")
            infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = durationMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "news_ticker_progress"
            )
        } else {
            remember { mutableFloatStateOf(0f) }
        }

        // Copy A carries the stable testTag and stays within visible viewport bounds at every frame
        Text(
            text = text,
            color = textColor,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { result ->
                if (result.size.width != textWidthPx) {
                    textWidthPx = result.size.width
                }
            },
            modifier = Modifier
                .graphicsLayer {
                    if (textWidthPx > 0) {
                        val phase = (progressState.value * stepPx) % stepPx
                        val swapped = phase >= textWidthPx.toFloat()
                        translationX = if (swapped) stepPx - phase else -phase
                    }
                }
                .testTag("home_news_headline_marquee")
        )

        if (textWidthPx > 0) {
            Text(
                text = text,
                color = textColor,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.graphicsLayer {
                    val phase = (progressState.value * stepPx) % stepPx
                    val swapped = phase >= textWidthPx.toFloat()
                    translationX = if (swapped) -phase else stepPx - phase
                }
            )
        }
    }
}

@Composable
fun OwnerHomeDateBannerControlCard(
    vm: TuboxViewModel,
    config: PlatformConfigEntity,
    isBn: Boolean
) {
    var enabled by remember(config) { mutableStateOf(config.homeDateBannerEnabled) }
    var textBn by remember(config) { mutableStateOf(config.homeDateTextBn) }
    var textEn by remember(config) { mutableStateOf(config.homeDateTextEn) }
    var displayMode by remember(config) { mutableStateOf(HomeDateDisplayMode.fromRaw(config.homeDateDisplayMode)) }
    var autoSwitchEnabled by remember(config) { mutableStateOf(config.homeDateAutoSwitchEnabled) }
    var bnDurationStr by remember(config) { mutableStateOf(config.homeDateBnDurationSeconds.toString()) }
    var enDurationStr by remember(config) { mutableStateOf(config.homeDateEnDurationSeconds.toString()) }

    val draftConfig = config.copy(
        homeDateBannerEnabled = enabled,
        homeDateTextBn = textBn,
        homeDateTextEn = textEn,
        homeDateDisplayMode = displayMode.name,
        homeDateAutoSwitchEnabled = autoSwitchEnabled,
        homeDateBnDurationSeconds = bnDurationStr.toIntOrNull()?.coerceIn(1, 3600) ?: 5,
        homeDateEnDurationSeconds = enDurationStr.toIntOrNull()?.coerceIn(1, 3600) ?: 5
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_home_date_control_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isBn) "হোম পেজ দিন, তারিখ ও বার্তা সেটিংস" else "Home Page Day, Date & Notice Settings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) {
                            "আপনি ঠিক যেভাবে লিখবেন, দর্শকদের হোম পেজে হুবহু সেভাবেই দেখা যাবে (কোনো বানান বা ফরম্যাট পরিবর্তন হবে না)।"
                        } else {
                            "Owner text is published verbatim to viewers without any auto-formatting or spelling changes."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isBn) "হোম পেজে দিন ও তারিখ চালু" else "Show Day & Date Banner on Home",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    modifier = Modifier.testTag("owner_date_banner_enabled_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isBn) "স্বয়ংক্রিয় বাংলা ↔ ইংরেজি পরিবর্তন" else "Auto-Switch Bangla ↔ English",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = autoSwitchEnabled,
                    onCheckedChange = { autoSwitchEnabled = it },
                    modifier = Modifier.testTag("owner_date_auto_switch")
                )
            }

            Text(
                text = if (isBn) "প্রদর্শনের ধরন (Display Mode)" else "Display Mode",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = displayMode == HomeDateDisplayMode.AUTO_SWITCH,
                    onClick = { displayMode = HomeDateDisplayMode.AUTO_SWITCH },
                    label = { Text(if (isBn) "অটো (বাংলা↔EN)" else "Auto (BN↔EN)") },
                    modifier = Modifier.testTag("owner_date_mode_auto")
                )
                FilterChip(
                    selected = displayMode == HomeDateDisplayMode.BENGALI_ONLY,
                    onClick = { displayMode = HomeDateDisplayMode.BENGALI_ONLY },
                    label = { Text(if (isBn) "শুধু বাংলা" else "Bangla Only") },
                    modifier = Modifier.testTag("owner_date_mode_bn")
                )
                FilterChip(
                    selected = displayMode == HomeDateDisplayMode.ENGLISH_ONLY,
                    onClick = { displayMode = HomeDateDisplayMode.ENGLISH_ONLY },
                    label = { Text(if (isBn) "শুধু ইংরেজি" else "English Only") },
                    modifier = Modifier.testTag("owner_date_mode_en")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = bnDurationStr,
                    onValueChange = { bnDurationStr = it.filter(Char::isDigit) },
                    label = { Text(if (isBn) "বাংলা সময় (সেকেন্ড)" else "Bangla Duration (sec)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("owner_date_bn_duration_input")
                )
                OutlinedTextField(
                    value = enDurationStr,
                    onValueChange = { enDurationStr = it.filter(Char::isDigit) },
                    label = { Text(if (isBn) "ইংরেজি সময় (সেকেন্ড)" else "English Duration (sec)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("owner_date_en_duration_input")
                )
            }

            OutlinedTextField(
                value = textBn,
                onValueChange = { textBn = it },
                label = { Text(if (isBn) "বাংলা বার, তারিখ, মাস, বছর বা ঘোষণা" else "Bangla Day, Date, Year or Notice") },
                placeholder = { Text("উদা: বুধবার, ২২ এপ্রিল ২০২৬ • স্বাগতম YOU DVD") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_date_bn_input")
            )

            OutlinedTextField(
                value = textEn,
                onValueChange = { textEn = it },
                label = { Text(if (isBn) "ইংরেজি বার, তারিখ, মাস, বছর বা ঘোষণা" else "English Day, Date, Year or Notice") },
                placeholder = { Text("e.g. Wednesday, 22 April 2026 • Welcome to YOU DVD") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_date_en_input")
            )

            if (enabled) {
                Text(
                    text = if (isBn) "হোম পেজ লাইভ প্রিভিউ:" else "Home Live Preview:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HomeDayDateBanner(config = draftConfig, isBn = isBn)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        vm.ownerUpdateHomeDateBanner(
                            enabled = enabled,
                            textBn = textBn,
                            textEn = textEn,
                            displayMode = displayMode,
                            autoSwitchEnabled = autoSwitchEnabled,
                            bnDurationSeconds = bnDurationStr.toIntOrNull()?.coerceIn(1, 3600) ?: 5,
                            enDurationSeconds = enDurationStr.toIntOrNull()?.coerceIn(1, 3600) ?: 5
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("owner_date_save_btn")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBn) "সেভ ও প্রকাশ করুন" else "Save & Publish")
                }

                OutlinedButton(
                    onClick = {
                        textBn = ""
                        textEn = ""
                        vm.ownerUpdateHomeDateBanner(
                            enabled = enabled,
                            textBn = "",
                            textEn = "",
                            displayMode = displayMode,
                            autoSwitchEnabled = autoSwitchEnabled,
                            bnDurationSeconds = bnDurationStr.toIntOrNull()?.coerceIn(1, 3600) ?: 5,
                            enDurationSeconds = enDurationStr.toIntOrNull()?.coerceIn(1, 3600) ?: 5
                        )
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("owner_date_clear_btn")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isBn) "রিসেট" else "Reset")
                }
            }
        }
    }
}
