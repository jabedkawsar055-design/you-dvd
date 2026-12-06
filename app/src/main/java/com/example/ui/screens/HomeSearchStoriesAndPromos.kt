package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.HomePromoAdEntity
import com.example.data.local.SearchSystemConfigEntity
import com.example.data.local.StoryEntity
import com.example.model.*
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.TuboxMedia3Player
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.TuboxAmber
import com.example.ui.theme.TuboxCrimson
import com.example.ui.theme.TuboxEmerald
import com.example.ui.theme.TuboxViolet
import com.example.ui.viewmodel.TuboxViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val storyBgColors = listOf(0xFF7C3AEDL, 0xFFDC2626L, 0xFF059669L, 0xFF2563EBL, 0xFFD97706L)

@Composable
fun HomeStoriesShelf(
    stories: List<StoryEntity>,
    hasChannel: Boolean,
    isSignedIn: Boolean,
    isBn: Boolean,
    vm: TuboxViewModel,
    onOpenSignIn: () -> Unit
) {
    var showCreateStoryDialog by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<StoryEntity?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.AutoStories, contentDescription = null, tint = TuboxCrimson)
                Text(
                    text = if (isBn) "স্টোরি (ছবি ও টেক্সট)" else "Stories (Photo & Text)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (isBn) "শুধুমাত্র স্টোরি" else "Photo/Text Only",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(74.dp)
                        .clickable {
                            if (!isSignedIn) {
                                vm.notifySignInRequired(if (isBn) "স্টোরি যোগ করতে সাইন ইন করুন।" else "Sign in to post a Story.")
                                onOpenSignIn()
                            } else if (!hasChannel) {
                                vm.notifySignInRequired(if (isBn) "স্টোরি প্রকাশ করতে আগে একটি চ্যানেল খুলুন।" else "Create a channel first to post Stories.")
                            } else {
                                showCreateStoryDialog = true
                            }
                        }
                        .testTag("home_add_story_btn")
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(2.dp, TuboxCrimson, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Add Story", tint = TuboxCrimson)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isBn) "নতুন স্টোরি" else "Add Story",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            items(stories, key = { it.id }) { story ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(74.dp)
                        .clickable { viewingStory = story }
                        .testTag("story_item_${story.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .border(
                                width = 2.5.dp,
                                brush = Brush.linearGradient(listOf(TuboxCrimson, TuboxViolet, TuboxAmber)),
                                shape = CircleShape
                            )
                            .padding(3.dp)
                            .clip(CircleShape)
                            .background(Color(story.backgroundColorHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (story.storyType == "PHOTO" && story.mediaUri.isNotBlank()) {
                            AsyncImage(
                                model = story.mediaUri,
                                contentDescription = story.caption,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                text = story.caption.take(12),
                                color = Color.White,
                                fontSize = 10.sp,
                                maxLines = 2,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = story.channelName,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showCreateStoryDialog) {
        CreateStoryDialog(
            isBn = isBn,
            onDismiss = { showCreateStoryDialog = false },
            onSubmit = { type, caption, mediaUri, bgHex ->
                vm.createStory(type, caption, mediaUri, bgHex) {
                    showCreateStoryDialog = false
                }
            }
        )
    }

    viewingStory?.let { st ->
        AlertDialog(
            onDismissRequest = { viewingStory = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChannelAvatar(name = st.channelName, avatarUri = st.avatarUri, size = 30.dp)
                    Column {
                        Text(st.channelName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (st.storyType == "PHOTO") "Photo Story" else "Text Story",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (st.storyType == "PHOTO" && st.mediaUri.isNotBlank()) {
                        AsyncImage(
                            model = st.mediaUri,
                            contentDescription = st.caption,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(st.backgroundColorHex))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = st.caption,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (st.storyType == "PHOTO" && st.caption.isNotBlank()) {
                        Text(st.caption, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingStory = null }) { Text(if (isBn) "বন্ধ করুন" else "Close") }
            }
        )
    }
}

@Composable
private fun CreateStoryDialog(
    isBn: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (type: String, caption: String, mediaUri: String, bgHex: Long) -> Unit
) {
    // Strictly TEXT or PHOTO only — NO Short video upload option!
    var storyType by remember { mutableStateOf("TEXT") }
    var caption by remember { mutableStateOf("") }
    var mediaUri by remember { mutableStateOf("") }
    var selectedBg by remember { mutableLongStateOf(storyBgColors.first()) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { mediaUri = it.toString() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isBn) "নতুন স্টোরি তৈরি (ছবি বা টেক্সট)" else "Create Story (Photo or Text)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isBn) "স্টোরিতে শুধুমাত্র ছবি বা টেক্সট শেয়ার করা যাবে। শর্টস ভিডিওর জন্য নিচের '+' বাটন ব্যবহার করুন।" else "Stories support Photo or Text only. Use '+' -> Short for Short videos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = storyType == "TEXT",
                        onClick = { storyType = "TEXT" },
                        leadingIcon = { Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isBn) "টেক্সট" else "Text") },
                        modifier = Modifier.testTag("story_type_text_chip")
                    )
                    FilterChip(
                        selected = storyType == "PHOTO",
                        onClick = { storyType = "PHOTO" },
                        leadingIcon = { Icon(Icons.Filled.Photo, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (isBn) "ছবি (Photo)" else "Photo") },
                        modifier = Modifier.testTag("story_type_photo_chip")
                    )
                }

                if (storyType == "PHOTO") {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("story_pick_photo_btn")
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (mediaUri.isBlank()) "গ্যালারি থেকে ছবি বেছে নিন *" else "ছবি নির্বাচিত হয়েছে")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        storyBgColors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selectedBg == hex) 3.dp else 1.dp,
                                        color = if (selectedBg == hex) Color.White else Color.Gray,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedBg = hex }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text(if (storyType == "TEXT") "স্টোরির লেখা *" else "ছবির ক্যাপশন (ঐচ্ছিক)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_caption_input"),
                    minLines = 2
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(storyType, caption, mediaUri, selectedBg) },
                enabled = (storyType == "TEXT" && caption.isNotBlank()) || (storyType == "PHOTO" && mediaUri.isNotBlank()),
                modifier = Modifier.testTag("story_submit_btn")
            ) {
                Text(if (isBn) "স্টোরি দিন" else "Share Story")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isBn) "বাতিল" else "Cancel") }
        }
    )
}

@Composable
fun HomePromoPlacementSlot(
    ads: List<HomePromoAdEntity>,
    placement: PromoPlacement,
    adsEnabled: Boolean,
    isBn: Boolean,
    vm: TuboxViewModel,
    onWatchVideo: (String) -> Unit
) {
    if (!adsEnabled) return
    val now = System.currentTimeMillis()
    val matching = remember(ads, placement, now) {
        ads.filter { ad ->
            ad.isEnabled &&
                ad.placementPosition == placement.name &&
                now in ad.startAtMs..ad.endAtMs
        }
    }
    if (matching.isEmpty()) return

    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        matching.forEach { ad ->
            LaunchedEffect(ad.id) {
                vm.recordHomePromoImpression(ad.id)
            }
            val cta = runCatching { PromoCtaType.valueOf(ad.ctaType) }.getOrDefault(PromoCtaType.VISIT)
            OutlinedCard(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, TuboxAmber.copy(alpha = 0.7f)),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_promo_card_${ad.id}")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = TuboxAmber.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isBn) "Sponsored • প্রোমোশন" else "Sponsored • Promotion",
                                style = MaterialTheme.typography.labelSmall,
                                color = TuboxAmber,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "${formatCompactCount(ad.impressions)} views",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (ad.mediaUri.isNotBlank()) {
                        if (ad.mediaType == "VIDEO") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                TuboxMedia3Player(
                                    mediaUri = ad.mediaUri,
                                    modifier = Modifier.fillMaxSize(),
                                    autoPlay = false,
                                    useController = true,
                                    muteAudio = true
                                )
                            }
                        } else {
                            AsyncImage(
                                model = ad.mediaUri,
                                contentDescription = ad.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(155.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }

                    Text(ad.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (ad.description.isNotBlank()) {
                        Text(
                            text = ad.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            vm.recordHomePromoClick(ad.id)
                            val link = ad.targetLink.trim()
                            if (link.startsWith("vid_")) {
                                onWatchVideo(link)
                            } else if (link.startsWith("http://") || link.startsWith("https://")) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                                }
                            } else {
                                vm.notifySignInRequired("Promo target opened: $link")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("home_promo_cta_${ad.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = TuboxCrimson, contentColor = Color.White)
                    ) {
                        Text(if (isBn) cta.labelBn else cta.labelEn, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun HomeSearchEnginePanel(
    request: SearchQueryRequest,
    results: List<SearchResultItem>,
    isSearching: Boolean,
    searchConfig: SearchSystemConfigEntity,
    isBn: Boolean,
    vm: TuboxViewModel,
    onWatchVideo: (String) -> Unit,
    onOpenShorts: () -> Unit,
    onOpenShortVideo: (String) -> Unit = { onOpenShorts() },
    onOpenChannel: (String) -> Unit
) {
    val allowedTabs = remember(searchConfig) {
        SearchCategoryTab.entries.filter { tab ->
            when (tab) {
                SearchCategoryTab.ALL -> true
                SearchCategoryTab.VIDEOS -> searchConfig.catVideosEnabled
                SearchCategoryTab.SHORTS -> searchConfig.catShortsEnabled
                SearchCategoryTab.CHANNELS -> searchConfig.catChannelsEnabled
                SearchCategoryTab.LIVE -> searchConfig.catLiveEnabled
                SearchCategoryTab.PLAYLISTS -> searchConfig.catPlaylistsEnabled
                SearchCategoryTab.POSTS -> searchConfig.catPostsEnabled
                SearchCategoryTab.HASHTAGS -> searchConfig.catHashtagsEnabled
            }
        }
    }

    var showFiltersRow by remember { mutableStateOf(true) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val platformConfig by vm.platformConfig.collectAsStateWithLifecycle()
    val adPlatformConfig by vm.adPlatformConfig.collectAsStateWithLifecycle()
    val allAdCampaigns by vm.allAdCampaigns.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val searchSponsoredAd = remember(allAdCampaigns, adPlatformConfig, platformConfig.adsEnabled, language) {
        if (!platformConfig.adsEnabled || !adPlatformConfig.placementSearchResultsEnabled) null
        else vm.repository.adEngine.findMatchingRunningBannerAds(
            campaigns = allAdCampaigns,
            viewerCountryCode = AdCountryOption.fromLanguage(language),
            placementSlot = AdPlacementSlot.SEARCH_RESULTS,
            adConfig = adPlatformConfig
        ).firstOrNull()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 8 Category Tabs controlled dynamically by Owner Search Management
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(allowedTabs) { tab ->
                FilterChip(
                    selected = request.categoryTab == tab,
                    onClick = { vm.updateSearchRequest { it.copy(categoryTab = tab) } },
                    label = { Text(if (isBn) tab.labelBn else tab.labelEn) },
                    modifier = Modifier.testTag("search_tab_${tab.name.lowercase()}")
                )
            }
        }

        // Toggle & 8 Working Filters Row controlled by Owner Search Management
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isBn) "সার্চ ফলাফল (${results.size})" else "Search Results (${results.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                onClick = { showFiltersRow = !showFiltersRow },
                modifier = Modifier.testTag("search_toggle_filters_btn")
            ) {
                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBn) "ফিল্টার ও সাজানো" else "Filters & Sort")
            }
        }

        if (showFiltersRow) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (searchConfig.filterRelevanceEnabled) {
                    item {
                        FilterChip(
                            selected = request.sortBy == SearchSortOption.RELEVANCE,
                            onClick = { vm.updateSearchRequest { it.copy(sortBy = SearchSortOption.RELEVANCE) } },
                            label = { Text(if (isBn) "প্রাসঙ্গিকতা" else "Relevance") },
                            modifier = Modifier.testTag("search_filter_relevance")
                        )
                    }
                }
                if (searchConfig.filterPopularityEnabled) {
                    item {
                        FilterChip(
                            selected = request.sortBy == SearchSortOption.POPULARITY,
                            onClick = { vm.updateSearchRequest { it.copy(sortBy = SearchSortOption.POPULARITY) } },
                            label = { Text(if (isBn) "জনপ্রিয়তা" else "Popularity") },
                            modifier = Modifier.testTag("search_filter_popularity")
                        )
                    }
                }
                if (searchConfig.filterLatestEnabled) {
                    item {
                        FilterChip(
                            selected = request.sortBy == SearchSortOption.LATEST,
                            onClick = { vm.updateSearchRequest { it.copy(sortBy = SearchSortOption.LATEST) } },
                            label = { Text(if (isBn) "সর্বশেষ" else "Latest") },
                            modifier = Modifier.testTag("search_filter_latest")
                        )
                    }
                }
                if (searchConfig.filterDateEnabled) {
                    items(SearchDateFilter.entries.filter { it != SearchDateFilter.ANYTIME }) { df ->
                        FilterChip(
                            selected = request.dateFilter == df,
                            onClick = {
                                val next = if (request.dateFilter == df) SearchDateFilter.ANYTIME else df
                                vm.updateSearchRequest { it.copy(dateFilter = next) }
                            },
                            label = { Text(if (isBn) df.labelBn else df.labelEn) },
                            modifier = Modifier.testTag("search_date_${df.name.lowercase()}")
                        )
                    }
                }
                if (searchConfig.filterDurationEnabled) {
                    items(SearchDurationFilter.entries.filter { it != SearchDurationFilter.ANY }) { dur ->
                        FilterChip(
                            selected = request.durationFilter == dur,
                            onClick = {
                                val next = if (request.durationFilter == dur) SearchDurationFilter.ANY else dur
                                vm.updateSearchRequest { it.copy(durationFilter = next) }
                            },
                            label = { Text(if (isBn) dur.labelBn else dur.labelEn) },
                            modifier = Modifier.testTag("search_dur_${dur.name.lowercase()}")
                        )
                    }
                }
                if (searchConfig.filterLiveEnabled) {
                    item {
                        FilterChip(
                            selected = request.onlyLive,
                            onClick = { vm.updateSearchRequest { it.copy(onlyLive = !it.onlyLive) } },
                            label = { Text("Live") },
                            modifier = Modifier.testTag("search_filter_live")
                        )
                    }
                }
                if (searchConfig.filterHdEnabled) {
                    item {
                        FilterChip(
                            selected = request.onlyHd,
                            onClick = { vm.updateSearchRequest { it.copy(onlyHd = !it.onlyHd) } },
                            label = { Text("HD") },
                            modifier = Modifier.testTag("search_filter_hd")
                        )
                    }
                }
                if (searchConfig.filterSubtitlesEnabled) {
                    item {
                        FilterChip(
                            selected = request.onlyWithSubtitles,
                            onClick = { vm.updateSearchRequest { it.copy(onlyWithSubtitles = !it.onlyWithSubtitles) } },
                            label = { Text("Subtitles (CC)") },
                            modifier = Modifier.testTag("search_filter_subtitles")
                        )
                    }
                }
            }
        }

        if (isSearching) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (searchSponsoredAd != null) {
            LaunchedEffect(searchSponsoredAd.id) { vm.recordAdImpression(searchSponsoredAd.id) }
            OutlinedCard(
                onClick = {
                    vm.recordAdPlaybackEvent(searchSponsoredAd.id, com.example.data.repository.AdPlaybackEventType.CLICK)
                    if (searchSponsoredAd.targetChannelId.isNotBlank()) onOpenChannel(searchSponsoredAd.targetChannelId)
                },
                border = BorderStroke(1.dp, TuboxAmber.copy(alpha = 0.6f)),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth().testTag("search_sponsored_ad_${searchSponsoredAd.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "Sponsored • সার্চ বিজ্ঞাপন" else "Sponsored Search Result",
                            style = MaterialTheme.typography.labelSmall,
                            color = TuboxAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = searchSponsoredAd.adVideoTitle.ifBlank { searchSponsoredAd.companyName },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = searchSponsoredAd.companyName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Filled.OpenInNew, contentDescription = null, tint = TuboxCrimson)
                }
            }
        }

        if (results.isEmpty() && !isSearching) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.SearchOff, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isBn) "কোনো ফলাফল পাওয়া যায়নি" else "No matching public results",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) "অন্য শব্দ, বাংলা বা ইংরেজি কিওয়ার্ড অথবা ফিল্টার পরিবর্তন করে দেখুন।" else "Try another Bengali/English keyword, #hashtag, or clear filters.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            results.forEach { item ->
                Card(
                    onClick = {
                        vm.recordSearchQuery(request.query)
                        when (item.entityType) {
                            "VIDEO" -> onWatchVideo(item.entityId)
                            "SHORT" -> onOpenShortVideo(item.entityId)
                            "CHANNEL", "PLAYLIST", "POST", "LIVE" -> {
                                if (item.channelId.isNotBlank()) onOpenChannel(item.channelId)
                            }
                            "HASHTAG" -> vm.updateSearchRequest { it.copy(query = item.title, categoryTab = SearchCategoryTab.ALL) }
                        }
                    },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_result_${item.entityType.lowercase()}_${item.docId}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(108.dp)
                                .height(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.thumbnailUri.isNotBlank()) {
                                AsyncImage(
                                    model = item.thumbnailUri,
                                    contentDescription = item.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    imageVector = when (item.entityType) {
                                        "CHANNEL" -> Icons.Filled.AccountCircle
                                        "LIVE" -> Icons.Filled.Sensors
                                        "PLAYLIST" -> Icons.Filled.PlaylistPlay
                                        "POST" -> Icons.Filled.Forum
                                        "HASHTAG" -> Icons.Filled.Tag
                                        else -> Icons.Filled.PlayCircle
                                    },
                                    contentDescription = item.entityType,
                                    tint = TuboxCrimson,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = item.entityType,
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.channelName} • ${formatCompactCount(item.viewCount)} ${if (isBn) "ভিউ" else "views"} • ${dateFmt.format(Date(item.createdAt))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TuboxEmerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (item.isHd) {
                                    Text("HD", style = MaterialTheme.typography.labelSmall, color = TuboxAmber, fontWeight = FontWeight.Bold)
                                }
                                if (item.hasSubtitles) {
                                    Text("CC", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                if (item.isLive) {
                                    Text("LIVE", style = MaterialTheme.typography.labelSmall, color = TuboxCrimson, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
