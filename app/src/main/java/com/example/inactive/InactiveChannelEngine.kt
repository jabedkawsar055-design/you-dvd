package com.example.inactive

import android.content.Context
import android.util.Log
import com.example.cloud.FirestoreCloudBridge
import com.example.data.local.*
import com.example.localization.InactiveChannelStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.max

object InactivityTierCode {
    const val ACTIVE = "ACTIVE"
    const val REACTIVATED = "REACTIVATED"
    const val TIER_1_WARNING = "TIER_1_WARNING"           // 6m - 1y
    const val TIER_2_OBSERVATION = "TIER_2_OBSERVATION"   // 1y - 18m
    const val TIER_3_FINAL_WARNING = "TIER_3_FINAL_WARNING" // 18m - 2y
    const val TIER_4_REVIEW = "TIER_4_REVIEW"             // 2y+
    const val SUSPENDED_KEEP_POPULAR = "SUSPENDED_KEEP_POPULAR"
    const val DELETED = "DELETED"

    fun severityRank(tier: String): Int = when (tier) {
        TIER_1_WARNING -> 1
        TIER_2_OBSERVATION -> 2
        TIER_3_FINAL_WARNING -> 3
        TIER_4_REVIEW -> 4
        SUSPENDED_KEEP_POPULAR -> 5
        DELETED -> 6
        else -> 0
    }
}

data class InactivityDuration(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Int
) {
    fun formatLocalized(strings: InactiveChannelStrings): String {
        val parts = buildList {
            if (years > 0) add("$years ${strings.yearUnit}")
            if (months > 0 || years > 0) add("$months ${strings.monthUnit}")
            add("$days ${strings.dayUnit}")
        }
        return parts.joinToString(" ")
    }
}

data class PopularVideoAssessment(
    val popularVideos: List<VideoEntity>,
    val nonPopularVideos: List<VideoEntity>
) {
    val totalPopularViews: Long get() = popularVideos.sumOf { it.views }
    val nonPopularStorageMb: Double get() = nonPopularVideos.sumOf { InactiveChannelEngine.estimateVideoStorageMb(it) }
    val popularStorageMb: Double get() = popularVideos.sumOf { InactiveChannelEngine.estimateVideoStorageMb(it) }
}

data class ChannelInactivitySnapshot(
    val channel: ChannelEntity,
    val ownerName: String,
    val ownerEmail: String,
    val duration: InactivityDuration,
    val computedTier: String,
    val videoCount: Int,
    val popularProtectedCount: Int,
    val totalStorageMb: Double,
    val pendingWithdrawalCount: Int
)

data class InactiveDashboardMetrics(
    val totalChannels: Int,
    val inactiveChannels: Int,
    val oneToTwoYearsCount: Int,
    val twoYearsCompletedCount: Int,
    val tier1WarningCount: Int,
    val tier2ObservationCount: Int,
    val tier3FinalWarningCount: Int,
    val reactivatedCount: Int,
    val pendingReviewCount: Int,
    val deletedChannelsCount: Int,
    val totalStorageFreedMb: Double
)

data class ServerDispatchResult(
    val success: Boolean,
    val provider: String,
    val remoteConnected: Boolean,
    val message: String,
    val retryable: Boolean = false
)

interface InactiveChannelCloudServerAdapter {
    val providerKey: String
    suspend fun syncPolicyAndReport(
        policy: InactiveChannelPolicyEntity,
        metrics: InactiveDashboardMetrics,
        snapshots: List<ChannelInactivitySnapshot>
    ): ServerDispatchResult

    suspend fun dispatchMessageRecord(log: InactiveChannelMessageLogEntity): ServerDispatchResult

    suspend fun recordDeletionAudit(audit: DeletedChannelAuditEntity): ServerDispatchResult
}

class FirebaseInactiveServerAdapter(
    private val context: Context,
    private val bridge: FirestoreCloudBridge
) : InactiveChannelCloudServerAdapter {
    override val providerKey: String = "FIREBASE_CLOUD_ADAPTER"

    override suspend fun syncPolicyAndReport(
        policy: InactiveChannelPolicyEntity,
        metrics: InactiveDashboardMetrics,
        snapshots: List<ChannelInactivitySnapshot>
    ): ServerDispatchResult {
        val health = bridge.probeHealth()
        if (!health.firebaseAppInitialized) {
            return ServerDispatchResult(
                success = false,
                provider = providerKey,
                remoteConnected = false,
                message = "Firebase App not initialized (google-services.json absent); queued in local Room job queue.",
                retryable = true
            )
        }
        val res = bridge.syncInactiveChannelSummary(policy, metrics, snapshots.take(20))
        return if (res.isSuccess) {
            ServerDispatchResult(
                success = true,
                provider = providerKey,
                remoteConnected = true,
                message = "Synced to Cloud Firestore DB (${bridge.getDatabaseId()})"
            )
        } else {
            ServerDispatchResult(
                success = false,
                provider = providerKey,
                remoteConnected = health.firestoreConnected,
                message = res.exceptionOrNull()?.message ?: "Firestore sync deferred",
                retryable = true
            )
        }
    }

    override suspend fun dispatchMessageRecord(log: InactiveChannelMessageLogEntity): ServerDispatchResult {
        val health = bridge.probeHealth()
        if (!health.firebaseAppInitialized) {
            return ServerDispatchResult(
                success = false,
                provider = providerKey,
                remoteConnected = false,
                message = "Local Notification delivered; Cloud email relay deferred until Firebase/SMTP server is provisioned.",
                retryable = true
            )
        }
        val res = bridge.syncInactiveMessageLog(log)
        return if (res.isSuccess) {
            ServerDispatchResult(true, providerKey, true, "Synced message dispatch to Firestore")
        } else {
            ServerDispatchResult(false, providerKey, health.firestoreConnected, res.exceptionOrNull()?.message ?: "Sync failed", true)
        }
    }

    override suspend fun recordDeletionAudit(audit: DeletedChannelAuditEntity): ServerDispatchResult {
        val health = bridge.probeHealth()
        if (!health.firebaseAppInitialized) {
            return ServerDispatchResult(
                success = false,
                provider = providerKey,
                remoteConnected = false,
                message = "Audit stored locally in Room; Cloud sync queued for retry.",
                retryable = true
            )
        }
        val res = bridge.syncDeletedChannelAudit(audit)
        return if (res.isSuccess) {
            ServerDispatchResult(true, providerKey, true, "Deletion audit archived in Firestore")
        } else {
            ServerDispatchResult(false, providerKey, health.firestoreConnected, res.exceptionOrNull()?.message ?: "Audit sync error", true)
        }
    }
}

/**
 * Provider-agnostic HTTPS REST / Webhook adapter compatible with Google Cloud Run, AWS Lambda,
 * DigitalOcean, VPS Node/Go/Python microservices, or custom self-hosted backends.
 */
class RestWebhookCloudServerAdapter(
    override val providerKey: String,
    private val endpointUrl: String,
    private val client: OkHttpClient = defaultClient
) : InactiveChannelCloudServerAdapter {

    override suspend fun syncPolicyAndReport(
        policy: InactiveChannelPolicyEntity,
        metrics: InactiveDashboardMetrics,
        snapshots: List<ChannelInactivitySnapshot>
    ): ServerDispatchResult {
        val payload = JSONObject().apply {
            put("event", "INACTIVE_CHANNEL_DAILY_SCAN")
            put("provider", providerKey)
            put("timestampMs", System.currentTimeMillis())
            put("totalChannels", metrics.totalChannels)
            put("inactiveChannels", metrics.inactiveChannels)
            put("tier1WarningCount", metrics.tier1WarningCount)
            put("tier2ObservationCount", metrics.tier2ObservationCount)
            put("tier3FinalWarningCount", metrics.tier3FinalWarningCount)
            put("twoYearsCompletedCount", metrics.twoYearsCompletedCount)
            put("deletedChannelsCount", metrics.deletedChannelsCount)
            put("totalStorageFreedMb", metrics.totalStorageFreedMb)
            val arr = JSONArray()
            snapshots.take(50).forEach { snap ->
                arr.put(JSONObject().apply {
                    put("channelId", snap.channel.id)
                    put("channelName", snap.channel.name)
                    put("tier", snap.computedTier)
                    put("inactiveDays", snap.duration.totalDays)
                    put("storageMb", snap.totalStorageMb)
                })
            }
            put("channels", arr)
        }
        return postJson(payload)
    }

    override suspend fun dispatchMessageRecord(log: InactiveChannelMessageLogEntity): ServerDispatchResult {
        val payload = JSONObject().apply {
            put("event", "INACTIVE_CHANNEL_MESSAGE_DISPATCH")
            put("logId", log.id)
            put("channelId", log.channelId)
            put("ownerEmail", log.ownerEmail)
            put("messageType", log.messageType)
            put("languageCode", log.languageCode)
            put("subject", log.subject)
            put("body", log.body)
            put("sentViaEmail", log.sentViaEmail)
            put("sentViaAppNotification", log.sentViaAppNotification)
        }
        return postJson(payload)
    }

    override suspend fun recordDeletionAudit(audit: DeletedChannelAuditEntity): ServerDispatchResult {
        val payload = JSONObject().apply {
            put("event", "INACTIVE_CHANNEL_DELETION_AUDIT")
            put("auditId", audit.id)
            put("channelId", audit.channelId)
            put("channelName", audit.channelName)
            put("deletedVideoCount", audit.deletedVideoCount)
            put("preservedPopularVideoCount", audit.preservedPopularVideoCount)
            put("freedStorageMb", audit.freedStorageMb)
            put("approvedByOwnerId", audit.approvedByOwnerId)
            put("deletedAtMs", audit.deletedAtMs)
        }
        return postJson(payload)
    }

    private suspend fun postJson(bodyObj: JSONObject): ServerDispatchResult = withContext(Dispatchers.IO) {
        val url = endpointUrl.trim()
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            return@withContext ServerDispatchResult(
                success = false,
                provider = providerKey,
                remoteConnected = false,
                message = "REST endpoint URL not configured for $providerKey; stored in retry queue.",
                retryable = true
            )
        }
        try {
            val reqBody = bodyObj.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder().url(url).post(reqBody).build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    ServerDispatchResult(
                        success = true,
                        provider = providerKey,
                        remoteConnected = true,
                        message = "HTTP ${resp.code} acknowledged by $providerKey"
                    )
                } else {
                    ServerDispatchResult(
                        success = false,
                        provider = providerKey,
                        remoteConnected = true,
                        message = "Server returned HTTP ${resp.code}",
                        retryable = resp.code >= 500 || resp.code == 429
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("InactiveServerAdapter", "REST dispatch failed ($url): ${e.message}")
            ServerDispatchResult(
                success = false,
                provider = providerKey,
                remoteConnected = false,
                message = e.message ?: "Network error",
                retryable = true
            )
        }
    }

    companion object {
        private val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
        }
    }
}

object InactiveChannelEngine {

    fun createServerAdapter(
        context: Context,
        bridge: FirestoreCloudBridge,
        policy: InactiveChannelPolicyEntity
    ): InactiveChannelCloudServerAdapter {
        return when (policy.activeServerProvider) {
            "GOOGLE_CLOUD_RUN_REST", "CUSTOM_CLOUD_SERVER" ->
                RestWebhookCloudServerAdapter(
                    providerKey = policy.activeServerProvider,
                    endpointUrl = policy.serverEndpointUrl
                )
            else -> FirebaseInactiveServerAdapter(context, bridge)
        }
    }

    fun computeExactInactivityDuration(
        lastActivityMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): InactivityDuration {
        if (lastActivityMs <= 0L || nowMs <= lastActivityMs) {
            return InactivityDuration(0, 0, 0, 0)
        }
        val totalDays = TimeUnit.MILLISECONDS.toDays(nowMs - lastActivityMs).toInt().coerceAtLeast(0)
        val utc = TimeZone.getTimeZone("UTC")
        val start = Calendar.getInstance(utc).apply {
            timeInMillis = lastActivityMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = Calendar.getInstance(utc).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        var years = end.get(Calendar.YEAR) - start.get(Calendar.YEAR)
        var months = end.get(Calendar.MONTH) - start.get(Calendar.MONTH)
        var days = end.get(Calendar.DAY_OF_MONTH) - start.get(Calendar.DAY_OF_MONTH)

        if (days < 0) {
            months -= 1
            val prevMonth = (end.clone() as Calendar).apply {
                add(Calendar.MONTH, -1)
            }
            days += prevMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
        if (months < 0) {
            years -= 1
            months += 12
        }
        return InactivityDuration(
            years = max(0, years),
            months = max(0, months),
            days = max(0, days),
            totalDays = totalDays
        )
    }

    fun classifyTierForDays(
        totalDays: Int,
        currentChannel: ChannelEntity,
        policy: InactiveChannelPolicyEntity
    ): String {
        if (currentChannel.permanentlyDeletedAtMs > 0L || currentChannel.inactivityTier == InactivityTierCode.DELETED) {
            return InactivityTierCode.DELETED
        }
        if (currentChannel.isChannelInactiveSuspended || currentChannel.inactivityTier == InactivityTierCode.SUSPENDED_KEEP_POPULAR) {
            return InactivityTierCode.SUSPENDED_KEEP_POPULAR
        }
        val t1 = policy.tier1MinDays.coerceAtLeast(1)
        val t2 = policy.tier2MinDays.coerceAtLeast(t1 + 1)
        val t3 = policy.tier3MinDays.coerceAtLeast(t2 + 1)
        val t4 = policy.tier4MinDays.coerceAtLeast(t3 + 1)

        return when {
            totalDays >= t4 -> InactivityTierCode.TIER_4_REVIEW
            totalDays >= t3 -> InactivityTierCode.TIER_3_FINAL_WARNING
            totalDays >= t2 -> InactivityTierCode.TIER_2_OBSERVATION
            totalDays >= t1 -> InactivityTierCode.TIER_1_WARNING
            currentChannel.inactivityTier == InactivityTierCode.REACTIVATED -> InactivityTierCode.REACTIVATED
            else -> InactivityTierCode.ACTIVE
        }
    }

    fun estimateVideoStorageMb(video: VideoEntity): Double {
        if (video.fileSizeMb > 0.0) return video.fileSizeMb
        return (video.durationSeconds.coerceAtLeast(5L) * 0.28)
    }

    fun formatStorageMb(mb: Double): String {
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.1f GB", mb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f MB", mb)
        }
    }

    fun assessPopularVideos(
        videos: List<VideoEntity>,
        policy: InactiveChannelPolicyEntity,
        nowMs: Long = System.currentTimeMillis()
    ): PopularVideoAssessment {
        val recentCutoffMs = nowMs - policy.popularVideoRecentDaysWindow.coerceAtLeast(1) * 86_400_000L
        val popular = mutableListOf<VideoEntity>()
        val nonPopular = mutableListOf<VideoEntity>()
        videos.forEach { vid ->
            val watchHours = vid.watchTimeSeconds / 3600L
            val isPopularByStats = vid.views >= policy.popularVideoMinViews ||
                watchHours >= policy.popularVideoMinWatchHours ||
                (vid.createdAt >= recentCutoffMs && vid.views >= policy.popularVideoMinRecentViews)
            if (vid.isPopularProtected || isPopularByStats) {
                popular += vid
            } else {
                nonPopular += vid
            }
        }
        return PopularVideoAssessment(popular, nonPopular)
    }

    fun buildChannelSnapshot(
        channel: ChannelEntity,
        ownerUser: UserEntity?,
        channelVideos: List<VideoEntity>,
        pendingWithdrawalCount: Int,
        policy: InactiveChannelPolicyEntity,
        nowMs: Long = System.currentTimeMillis()
    ): ChannelInactivitySnapshot {
        val lastActivity = channel.lastOwnerActivityAtMs.takeIf { it > 0L } ?: channel.createdAt
        val duration = computeExactInactivityDuration(lastActivity, nowMs)
        val tier = classifyTierForDays(duration.totalDays, channel, policy)
        val popular = assessPopularVideos(channelVideos, policy, nowMs)
        val totalStorageMb = channelVideos.sumOf { estimateVideoStorageMb(it) }
        return ChannelInactivitySnapshot(
            channel = channel,
            ownerName = ownerUser?.displayName?.ifBlank { channel.name } ?: channel.name,
            ownerEmail = ownerUser?.email?.ifBlank { channel.email } ?: channel.email,
            duration = duration,
            computedTier = tier,
            videoCount = channelVideos.size,
            popularProtectedCount = popular.popularVideos.size,
            totalStorageMb = totalStorageMb,
            pendingWithdrawalCount = pendingWithdrawalCount
        )
    }

    fun buildDashboardMetrics(
        snapshots: List<ChannelInactivitySnapshot>,
        policy: InactiveChannelPolicyEntity,
        deletedAuditsCount: Int
    ): InactiveDashboardMetrics {
        val activeOrSuspended = snapshots.filter { it.computedTier != InactivityTierCode.DELETED }
        val t1 = activeOrSuspended.count { it.computedTier == InactivityTierCode.TIER_1_WARNING }
        val t2 = activeOrSuspended.count { it.computedTier == InactivityTierCode.TIER_2_OBSERVATION }
        val t3 = activeOrSuspended.count { it.computedTier == InactivityTierCode.TIER_3_FINAL_WARNING }
        val t4 = activeOrSuspended.count { it.computedTier == InactivityTierCode.TIER_4_REVIEW }
        val suspended = activeOrSuspended.count { it.computedTier == InactivityTierCode.SUSPENDED_KEEP_POPULAR }
        val reactivated = activeOrSuspended.count { it.computedTier == InactivityTierCode.REACTIVATED }
        val inactiveTotal = t1 + t2 + t3 + t4 + suspended
        val oneToTwoYrs = t2 + t3
        return InactiveDashboardMetrics(
            totalChannels = activeOrSuspended.size,
            inactiveChannels = inactiveTotal,
            oneToTwoYearsCount = oneToTwoYrs,
            twoYearsCompletedCount = t4,
            tier1WarningCount = t1,
            tier2ObservationCount = t2,
            tier3FinalWarningCount = t3,
            reactivatedCount = reactivated,
            pendingReviewCount = t4,
            deletedChannelsCount = max(policy.totalChannelsDeleted, deletedAuditsCount),
            totalStorageFreedMb = policy.totalStorageFreedMb
        )
    }

    fun buildBackupSnapshotJson(
        channel: ChannelEntity,
        ownerUser: UserEntity?,
        videos: List<VideoEntity>,
        assessment: PopularVideoAssessment,
        approvedByOwnerId: String,
        deletedAtMs: Long
    ): String {
        return JSONObject().apply {
            put("channelId", channel.id)
            put("channelName", channel.name)
            put("handle", channel.handle)
            put("ownerUserId", channel.ownerUserId)
            put("ownerEmail", ownerUser?.email ?: channel.email)
            put("subscriberCount", channel.subscriberCount)
            put("balanceBdt", channel.balanceBdt)
            put("totalEarningsBdt", channel.totalEarningsBdt)
            put("totalVideosAtClosure", videos.size)
            put("preservedPopularVideos", JSONArray(assessment.popularVideos.map { it.id }))
            put("deletedNonPopularVideos", JSONArray(assessment.nonPopularVideos.map { it.id }))
            put("freedStorageMb", assessment.nonPopularStorageMb)
            put("approvedByOwnerId", approvedByOwnerId)
            put("deletedAtMs", deletedAtMs)
        }.toString()
    }

    fun shouldSendAutomatedTierNotice(
        channel: ChannelEntity,
        computedTier: String
    ): Boolean {
        val rank = InactivityTierCode.severityRank(computedTier)
        if (rank !in 1..4) return false
        val notifiedRank = InactivityTierCode.severityRank(channel.lastNotifiedTier)
        return rank > notifiedRank
    }
}
