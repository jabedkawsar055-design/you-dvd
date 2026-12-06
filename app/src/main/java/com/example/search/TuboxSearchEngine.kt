package com.example.search

import com.example.ai.cleanDescription
import com.example.data.local.*
import com.example.model.*
import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln

/**
 * Full-stack local + cloud-mirrored Search Engine for TUBOX.
 * Handles Bengali and English tokenization, hashtag extraction, strict visibility
 * enforcement (Private/Draft/Unapproved/Blocked excluded), Owner search rules,
 * real filtering (Date, Duration, Live, HD, Subtitles), and multi-factor ranking.
 */
class TuboxSearchEngine(private val dao: TuboxDao) {

    fun extractHashtagsCsv(vararg texts: String): String {
        val tags = linkedSetOf<String>()
        val regex = Regex("#([\\p{L}\\p{N}_\\u0980-\\u09FF]{2,40})")
        texts.forEach { text ->
            regex.findAll(text).forEach { m ->
                tags += "#${m.groupValues[1].lowercase(Locale.ROOT)}"
            }
        }
        return tags.joinToString(",")
    }

    fun tokenize(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return text
            .lowercase(Locale.ROOT)
            .split(Regex("[\\s,.;:!?/|()\\[\\]{}\"'`~]+"))
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
            .take(60)
    }

    suspend fun rebuildFullIndex(nowMs: Long = System.currentTimeMillis()): SearchSystemConfigEntity {
        val existingCfg = dao.getSearchSystemConfigSync() ?: SearchSystemConfigEntity(id = 1)
        return try {
            val users = dao.getAllUsersSync().associateBy { it.id }
            val channels = dao.getAllChannelsSync()
            val channelMap = channels.associateBy { it.id }
            val videos = dao.getAllVideosSync()
            val playlists = dao.getAllPlaylistsSync()
            val posts = dao.getAllCommunityPostsSync()
            val lives = dao.getAllLiveBroadcastsSync()
            val liveDistributions = dao.getAllLiveDistributionsSync().groupBy { it.broadcastId }

            val entries = mutableListOf<SearchIndexEntryEntity>()
            val hashtagAggregator = linkedMapOf<String, MutableList<SearchIndexEntryEntity>>()

            // 1. Index Channels
            channels.forEach { ch ->
                val owner = users[ch.ownerUserId]
                val isPublic = ch.isApproved && owner?.isBlocked != true
                val normalized = "${ch.name} ${ch.handle} ${ch.category} ${ch.description} ${ch.location}"
                    .lowercase(Locale.ROOT)
                entries += SearchIndexEntryEntity(
                    docId = "channel_${ch.id}",
                    entityType = "CHANNEL",
                    entityId = ch.id,
                    channelId = ch.id,
                    ownerUserId = ch.ownerUserId,
                    title = ch.name,
                    description = ch.description.ifBlank { "${ch.category} • ${ch.location}" },
                    channelName = ch.handle.ifBlank { ch.name },
                    category = ch.category,
                    tagsCsv = "${ch.handle},${ch.location}",
                    hashtagsCsv = extractHashtagsCsv(ch.description),
                    normalizedSearchText = normalized,
                    thumbnailUri = ch.avatarUri,
                    viewCount = ch.subscriberCount.toLong(),
                    durationSeconds = 0L,
                    isLive = false,
                    isHd = true,
                    hasSubtitles = false,
                    isPubliclyVisible = isPublic,
                    createdAt = ch.createdAt,
                    updatedAt = nowMs
                )
            }

            // 2. Index Videos & Shorts (Draft / Unlisted / Scheduled / Unapproved / Disabled / Archived / Copyright-flagged NEVER publicly searchable)
            val simpleCfg = dao.getSimpleVideoConfigSync() ?: SimpleVideoConfigEntity(id = 1)
            videos.forEach { vid ->
                val ch = channelMap[vid.channelId]
                val owner = ch?.let { users[it.ownerUserId] }
                val isPublic = vid.publishStatus == PublishStatus.PUBLISHED &&
                    vid.isApproved &&
                    !vid.isDisabled &&
                    !vid.isArchived &&
                    !vid.isCopyrightFlagged &&
                    (vid.contentType != ContentType.LONG || simpleCfg.isSystemActive) &&
                    (ch == null || ch.isApproved) &&
                    owner?.isBlocked != true
                val hashtags = extractHashtagsCsv(vid.title, vid.description, vid.tags)
                val channelName = ch?.name.orEmpty()
                val entityType = if (vid.contentType == ContentType.SHORT) "SHORT" else "VIDEO"
                val normalized = "${vid.title} ${vid.tagline} ${vid.description} $channelName ${vid.category} ${vid.tags} $hashtags"
                    .lowercase(Locale.ROOT)
                val entry = SearchIndexEntryEntity(
                    docId = "video_${vid.id}",
                    entityType = entityType,
                    entityId = vid.id,
                    channelId = vid.channelId,
                    ownerUserId = ch?.ownerUserId ?: "system",
                    title = vid.title,
                    description = vid.description.ifBlank { vid.tagline },
                    channelName = channelName,
                    category = vid.category,
                    tagsCsv = vid.tags,
                    hashtagsCsv = hashtags,
                    normalizedSearchText = normalized,
                    thumbnailUri = vid.thumbnailUri.ifBlank { ch?.avatarUri.orEmpty() },
                    viewCount = vid.views,
                    durationSeconds = vid.durationSeconds,
                    isLive = vid.isLiveRecording,
                    isHd = vid.isHd,
                    hasSubtitles = vid.hasSubtitles,
                    isPubliclyVisible = isPublic,
                    createdAt = vid.createdAt,
                    updatedAt = nowMs
                )
                entries += entry
                if (isPublic && hashtags.isNotBlank()) {
                    hashtags.split(",").filter { it.isNotBlank() }.forEach { tag ->
                        hashtagAggregator.getOrPut(tag) { mutableListOf() }.add(entry)
                    }
                }
            }

            // 3. Index Playlists
            playlists.forEach { pl ->
                val ch = channelMap[pl.channelId]
                val owner = ch?.let { users[it.ownerUserId] }
                val isPublic = pl.visibility == PublishStatus.PUBLISHED &&
                    (ch == null || ch.isApproved) &&
                    owner?.isBlocked != true
                val chName = ch?.name.orEmpty()
                val cleanPlaylistDesc = pl.cleanDescription()
                entries += SearchIndexEntryEntity(
                    docId = "playlist_${pl.id}",
                    entityType = "PLAYLIST",
                    entityId = pl.id,
                    channelId = pl.channelId,
                    ownerUserId = ch?.ownerUserId ?: "system",
                    title = pl.title,
                    description = cleanPlaylistDesc,
                    channelName = chName,
                    category = ch?.category ?: "Playlist",
                    tagsCsv = "playlist",
                    hashtagsCsv = extractHashtagsCsv(pl.title, cleanPlaylistDesc),
                    normalizedSearchText = "${pl.title} $cleanPlaylistDesc $chName playlist".lowercase(Locale.ROOT),
                    thumbnailUri = ch?.avatarUri.orEmpty(),
                    viewCount = 0L,
                    durationSeconds = 0L,
                    isLive = false,
                    isHd = true,
                    hasSubtitles = false,
                    isPubliclyVisible = isPublic,
                    createdAt = pl.createdAt,
                    updatedAt = nowMs
                )
            }

            // 4. Index Community Posts
            posts.forEach { post ->
                val ch = channelMap[post.channelId]
                val owner = users[post.authorUserId]
                val isPublic = (ch == null || ch.isApproved) && owner?.isBlocked != true
                val chName = ch?.name.orEmpty()
                val hashtags = extractHashtagsCsv(post.text)
                val entry = SearchIndexEntryEntity(
                    docId = "post_${post.id}",
                    entityType = "POST",
                    entityId = post.id,
                    channelId = post.channelId,
                    ownerUserId = post.authorUserId,
                    title = post.text.take(90),
                    description = post.text,
                    channelName = chName,
                    category = "Community",
                    tagsCsv = "post,community",
                    hashtagsCsv = hashtags,
                    normalizedSearchText = "${post.text} $chName $hashtags".lowercase(Locale.ROOT),
                    thumbnailUri = post.imageUri.ifBlank { ch?.avatarUri.orEmpty() },
                    viewCount = post.likesCount.toLong(),
                    durationSeconds = 0L,
                    isLive = false,
                    isHd = false,
                    hasSubtitles = false,
                    isPubliclyVisible = isPublic,
                    createdAt = post.createdAt,
                    updatedAt = nowMs
                )
                entries += entry
                if (isPublic && hashtags.isNotBlank()) {
                    hashtags.split(",").filter { it.isNotBlank() }.forEach { tag ->
                        hashtagAggregator.getOrPut(tag) { mutableListOf() }.add(entry)
                    }
                }
            }

            // 5. Index Live Streams (single entry per live broadcast, searchable by ALL participating channel names)
            val platformCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
            lives.forEach { live ->
                val ch = channelMap[live.channelId]
                val owner = ch?.let { users[it.ownerUserId] }
                val isMulti = live.liveMode.equals("MULTI_GUEST", ignoreCase = true) || live.maxParticipants > 1
                val liveAllowed = platformCfg.liveStreamingEnabled &&
                    (if (isMulti) platformCfg.multiGuestLiveEnabled else platformCfg.singleLiveEnabled)
                val distChannelIds = buildSet {
                    add(live.channelId)
                    liveDistributions[live.id]?.forEach { add(it.channelId) }
                    live.participantChannelIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
                }
                val participatingNames = distChannelIds.mapNotNull { channelMap[it]?.name }.ifEmpty { listOf(live.channelName) }.distinct()
                val joinedChannelNames = participatingNames.joinToString(", ")
                val isPublic = live.isActive && liveAllowed && (ch == null || ch.isApproved) && owner?.isBlocked != true
                entries += SearchIndexEntryEntity(
                    docId = "live_${live.id}",
                    entityType = "LIVE",
                    entityId = live.id,
                    channelId = live.channelId,
                    ownerUserId = ch?.ownerUserId ?: "system",
                    title = live.title,
                    description = "LIVE NOW • $joinedChannelNames (${live.viewerCount} watching)",
                    channelName = joinedChannelNames,
                    category = live.category,
                    tagsCsv = "live,stream,${live.category},${if (isMulti) "multi_guest" else "single"}",
                    hashtagsCsv = extractHashtagsCsv(live.title),
                    normalizedSearchText = "${live.title} $joinedChannelNames ${live.category} live".lowercase(Locale.ROOT),
                    thumbnailUri = ch?.avatarUri.orEmpty(),
                    viewCount = live.viewerCount.toLong(),
                    durationSeconds = 0L,
                    isLive = live.isActive,
                    isHd = true,
                    hasSubtitles = false,
                    isPubliclyVisible = isPublic,
                    createdAt = live.startedAt,
                    updatedAt = nowMs
                )
            }

            // 6. Synthesize Hashtag Aggregator Entries
            hashtagAggregator.forEach { (tag, items) ->
                val totalViews = items.sumOf { it.viewCount }
                entries += SearchIndexEntryEntity(
                    docId = "hashtag_${tag.removePrefix("#")}",
                    entityType = "HASHTAG",
                    entityId = tag,
                    channelId = items.firstOrNull()?.channelId.orEmpty(),
                    ownerUserId = "system",
                    title = tag,
                    description = "${items.size}টি পাবলিক কনটেন্ট • $tag",
                    channelName = "YOU DVD Hashtag Topic",
                    category = "Hashtag",
                    tagsCsv = tag,
                    hashtagsCsv = tag,
                    normalizedSearchText = "$tag ${tag.removePrefix("#")}".lowercase(Locale.ROOT),
                    thumbnailUri = items.firstOrNull()?.thumbnailUri.orEmpty(),
                    viewCount = totalViews,
                    durationSeconds = 0L,
                    isLive = false,
                    isHd = false,
                    hasSubtitles = false,
                    isPubliclyVisible = true,
                    createdAt = nowMs,
                    updatedAt = nowMs
                )
            }

            dao.clearSearchIndex()
            if (entries.isNotEmpty()) {
                dao.upsertSearchIndexEntries(entries)
            }

            val publicCount = entries.count { it.isPubliclyVisible }
            val updatedCfg = existingCfg.copy(
                lastIndexedAt = nowMs,
                indexedItemCount = publicCount,
                lastIndexingStatus = "INDEXED_OK",
                lastErrorMessage = ""
            )
            dao.upsertSearchSystemConfig(updatedCfg)
            updatedCfg
        } catch (e: Exception) {
            val failedCfg = existingCfg.copy(
                lastIndexingStatus = "INDEX_ERROR",
                lastErrorMessage = e.message ?: "Unknown indexing error"
            )
            dao.upsertSearchSystemConfig(failedCfg)
            failedCfg
        }
    }

    suspend fun search(
        request: SearchQueryRequest,
        nowMs: Long = System.currentTimeMillis()
    ): List<SearchResultItem> {
        val platformCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val searchCfg = dao.getSearchSystemConfigSync() ?: SearchSystemConfigEntity()
        if (!platformCfg.searchEnabled || !platformCfg.searchEngineEnabled || !searchCfg.masterSearchEnabled) {
            return emptyList()
        }

        // Auto-populate index if empty
        if (dao.getTotalSearchIndexCountSync() == 0) {
            rebuildFullIndex(nowMs)
        }

        val effectiveTab = if (isCategoryEnabled(searchCfg, request.categoryTab)) {
            request.categoryTab
        } else {
            return emptyList()
        }

        val cleanQuery = request.query.trim().lowercase(Locale.ROOT)
        val queryTokens = cleanQuery.split(Regex("\\s+")).filter { it.isNotBlank() }

        val publicEntries = dao.getPublicSearchIndexSync()

        // Step 1: Category + Owner toggle gating + Real Filters
        val filtered = publicEntries.filter { entry ->
            if (!entry.isPubliclyVisible) return@filter false

            // Respect per-entity Owner search category toggles even in ALL tab
            val entityTab = when (entry.entityType) {
                "VIDEO" -> SearchCategoryTab.VIDEOS
                "SHORT" -> SearchCategoryTab.SHORTS
                "CHANNEL" -> SearchCategoryTab.CHANNELS
                "LIVE" -> SearchCategoryTab.LIVE
                "PLAYLIST" -> SearchCategoryTab.PLAYLISTS
                "POST" -> SearchCategoryTab.POSTS
                "HASHTAG" -> SearchCategoryTab.HASHTAGS
                else -> SearchCategoryTab.ALL
            }
            if (!isCategoryEnabled(searchCfg, entityTab)) return@filter false

            if (effectiveTab != SearchCategoryTab.ALL) {
                if (effectiveTab == SearchCategoryTab.HASHTAGS) {
                    val hasHashtag = entry.entityType == "HASHTAG" ||
                        entry.hashtagsCsv.isNotBlank() ||
                        (cleanQuery.startsWith("#") && entry.normalizedSearchText.contains(cleanQuery))
                    if (!hasHashtag) return@filter false
                } else if (entry.entityType !in effectiveTab.entityTypes) {
                    return@filter false
                }
            }

            // Date filter (enforced only if Owner enabled filterDateEnabled)
            if (searchCfg.filterDateEnabled && request.dateFilter.windowMs != null) {
                if (nowMs - entry.createdAt > request.dateFilter.windowMs) return@filter false
            }

            // Duration filter (enforced only if Owner enabled filterDurationEnabled)
            if (searchCfg.filterDurationEnabled && request.durationFilter != SearchDurationFilter.ANY) {
                if (entry.entityType != "VIDEO" && entry.entityType != "SHORT") return@filter false
                when (request.durationFilter) {
                    SearchDurationFilter.SHORT -> if (entry.durationSeconds >= 240L) return@filter false
                    SearchDurationFilter.MEDIUM -> if (entry.durationSeconds < 240L || entry.durationSeconds > 1200L) return@filter false
                    SearchDurationFilter.LONG -> if (entry.durationSeconds <= 1200L) return@filter false
                    SearchDurationFilter.ANY -> Unit
                }
            }

            // Live / HD / Subtitles real attribute filters
            if (searchCfg.filterLiveEnabled && request.onlyLive && !entry.isLive) return@filter false
            if (searchCfg.filterHdEnabled && request.onlyHd && !entry.isHd) return@filter false
            if (searchCfg.filterSubtitlesEnabled && request.onlyWithSubtitles && !entry.hasSubtitles) return@filter false

            // Query matching (supports Bengali & English substrings, multi-word AND/prefix match, and hashtags)
            if (cleanQuery.isBlank()) {
                true
            } else {
                val hashtagQuery = cleanQuery.startsWith("#")
                if (hashtagQuery) {
                    entry.hashtagsCsv.lowercase(Locale.ROOT).contains(cleanQuery) ||
                        entry.normalizedSearchText.contains(cleanQuery)
                } else {
                    queryTokens.all { tok -> entry.normalizedSearchText.contains(tok) } ||
                        entry.normalizedSearchText.contains(cleanQuery)
                }
            }
        }

        // Step 2: Multi-factor Scoring
        val sumWeights = (searchCfg.weightRelevance + searchCfg.weightPopularity + searchCfg.weightRecency).coerceAtLeast(0.01f)
        val wRel = searchCfg.weightRelevance / sumWeights
        val wPop = searchCfg.weightPopularity / sumWeights
        val wRec = searchCfg.weightRecency / sumWeights

        val maxLogView = filtered.maxOfOrNull { ln((it.viewCount.coerceAtLeast(0L) + 1L).toDouble()) }?.coerceAtLeast(1.0) ?: 1.0

        val scored = filtered.map { entry ->
            val relScore = computeTextRelevance(entry, cleanQuery, queryTokens)
            val popScore = ln((entry.viewCount.coerceAtLeast(0L) + 1L).toDouble()) / maxLogView
            val ageDays = ((nowMs - entry.createdAt).coerceAtLeast(0L)).toDouble() / 86_400_000.0
            val recScore = exp(-ageDays / 14.0)

            val combined = wRel * relScore + wPop * popScore + wRec * recScore
            SearchResultItem(
                docId = entry.docId,
                entityType = entry.entityType,
                entityId = entry.entityId,
                channelId = entry.channelId,
                title = entry.title,
                description = entry.description,
                channelName = entry.channelName,
                category = entry.category,
                hashtagsCsv = entry.hashtagsCsv,
                thumbnailUri = entry.thumbnailUri,
                viewCount = entry.viewCount,
                durationSeconds = entry.durationSeconds,
                isLive = entry.isLive,
                isHd = entry.isHd,
                hasSubtitles = entry.hasSubtitles,
                createdAt = entry.createdAt,
                score = combined
            )
        }

        // Step 3: Sort choice respected per Owner filter toggles
        val effectiveSort = when (request.sortBy) {
            SearchSortOption.POPULARITY -> if (searchCfg.filterPopularityEnabled) SearchSortOption.POPULARITY else SearchSortOption.RELEVANCE
            SearchSortOption.LATEST -> if (searchCfg.filterLatestEnabled) SearchSortOption.LATEST else SearchSortOption.RELEVANCE
            SearchSortOption.RELEVANCE -> SearchSortOption.RELEVANCE
        }

        return when (effectiveSort) {
            SearchSortOption.POPULARITY -> scored.sortedWith(compareByDescending<SearchResultItem> { it.viewCount }.thenByDescending { it.score })
            SearchSortOption.LATEST -> scored.sortedWith(compareByDescending<SearchResultItem> { it.createdAt }.thenByDescending { it.score })
            SearchSortOption.RELEVANCE -> scored.sortedWith(compareByDescending<SearchResultItem> { it.score }.thenByDescending { it.viewCount })
        }
    }

    private fun computeTextRelevance(
        entry: SearchIndexEntryEntity,
        cleanQuery: String,
        queryTokens: List<String>
    ): Double {
        if (cleanQuery.isBlank()) return 0.5
        val titleLower = entry.title.lowercase(Locale.ROOT)
        val tagsLower = "${entry.tagsCsv} ${entry.hashtagsCsv}".lowercase(Locale.ROOT)
        val channelLower = entry.channelName.lowercase(Locale.ROOT)
        val catLower = entry.category.lowercase(Locale.ROOT)
        val descLower = entry.description.lowercase(Locale.ROOT)

        var points = 0.0
        var maxPossible = 0.0

        // Exact phrase bonus
        if (titleLower == cleanQuery) points += 8.0
        else if (titleLower.contains(cleanQuery)) points += 4.5
        maxPossible += 8.0

        for (tok in queryTokens) {
            maxPossible += 6.0
            when {
                titleLower.contains(tok) -> points += 5.0
                tagsLower.contains(tok) -> points += 4.0
                channelLower.contains(tok) -> points += 3.2
                catLower.contains(tok) -> points += 2.2
                descLower.contains(tok) -> points += 1.2
            }
        }
        return (points / maxPossible.coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
    }

    fun isCategoryEnabled(cfg: SearchSystemConfigEntity, tab: SearchCategoryTab): Boolean {
        if (!cfg.masterSearchEnabled) return false
        return when (tab) {
            SearchCategoryTab.ALL -> cfg.catAllEnabled
            SearchCategoryTab.VIDEOS -> cfg.catVideosEnabled
            SearchCategoryTab.SHORTS -> cfg.catShortsEnabled
            SearchCategoryTab.CHANNELS -> cfg.catChannelsEnabled
            SearchCategoryTab.LIVE -> cfg.catLiveEnabled
            SearchCategoryTab.PLAYLISTS -> cfg.catPlaylistsEnabled
            SearchCategoryTab.POSTS -> cfg.catPostsEnabled
            SearchCategoryTab.HASHTAGS -> cfg.catHashtagsEnabled
        }
    }
}
