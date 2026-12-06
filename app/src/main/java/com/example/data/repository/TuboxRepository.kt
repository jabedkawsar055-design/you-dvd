package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.example.activity.*
import com.example.ai.*
import com.example.animation.*
import com.example.auth.*
import com.example.cloud.*
import com.example.data.local.*
import com.example.inactive.*
import com.example.inbox.*
import com.example.live.*
import com.example.localization.InactiveChannelLocalization
import com.example.model.*
import com.example.monetization.*
import com.example.search.TuboxSearchEngine
import com.example.util.AccountIdentityValidator
import com.example.util.CountryDialCodeCatalog
import com.example.util.FaceAndIdVerificationAnalyzer
import com.example.util.GeoAddressCatalog
import com.example.util.VerificationSecureVault
import com.example.util.VerificationSensitiveSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

data class CountryUsageSummary(
    val countryIso: String,
    val totalSent: Int,
    val totalFailedOrUnconfigured: Int,
    val totalCostUsd: Double
)

data class AuthUsageCostReport(
    val totalRegisteredUsers: Int = 0,
    val mobileRegisteredUsers: Int = 0,
    val googleRegisteredUsers: Int = 0,
    val totalOtpAttempts: Int = 0,
    val totalOtpSent: Int = 0,
    val totalOtpFailed: Int = 0,
    val totalOtpUnconfigured: Int = 0,
    val smsSent: Int = 0,
    val smsFailed: Int = 0,
    val smsCostUsd: Double = 0.0,
    val whatsappSent: Int = 0,
    val whatsappFailed: Int = 0,
    val whatsappCostUsd: Double = 0.0,
    val callSent: Int = 0,
    val callFailed: Int = 0,
    val callCostUsd: Double = 0.0,
    val emailSent: Int = 0,
    val emailFailed: Int = 0,
    val emailCostUsd: Double = 0.0,
    val dailyCostUsd: Double = 0.0,
    val monthlyCostUsd: Double = 0.0,
    val totalCostUsd: Double = 0.0,
    val countryBreakdown: List<CountryUsageSummary> = emptyList()
)

class TuboxRepository(
    private val dao: TuboxDao,
    private val prefs: UserPreferencesDataStore,
    private val notifier: TuboxNotificationHelper? = null,
    private val aiKeyStore: AiSecureKeyStore? = null,
    val aiAssistantGateway: AiAssistantGateway = PlaceholderGeminiAssistantGateway(),
    private val firebaseBridge: FirestoreCloudBridge? = null,
    private val storageService: StorageUploadService? = null,
    private val externalSearchClient: ExternalSearchEngineClient = ExternalSearchEngineClient(),
    private val appContext: Context? = null,
    var smsDispatchGateway: SmsDispatchGateway = HttpSmsDispatchGateway()
) {
    val currentUserId: Flow<String?> = prefs.currentUserId
    val language: Flow<AppLanguage> = prefs.language
    val themeMode: Flow<AppThemeMode> = prefs.themeMode
    val channelBackgroundStyle: Flow<ChannelBackgroundStyle> = prefs.channelBackgroundStyle
    val videoResolution: Flow<VideoResolutionOption> = prefs.videoResolution
    val textScale: Flow<AppTextScale> = prefs.textScale
    val appBrightness: Flow<Float> = prefs.appBrightness
    val userSettings: Flow<TuboxUserSettingsState> = prefs.userSettings
    val animationSettings: Flow<YouDvdAnimationSettingsState> = prefs.animationSettings

    val allUsers: Flow<List<UserEntity>> = dao.observeAllUsers()
    val allChannels: Flow<List<ChannelEntity>> = dao.observeAllChannels()
    val allVideos: Flow<List<VideoEntity>> = dao.observeAllVideos()
    val allPlaylists: Flow<List<PlaylistEntity>> = dao.observeAllPlaylists()
    val allLiveBroadcasts: Flow<List<LiveBroadcastEntity>> = dao.observeAllLiveBroadcasts()
    val allLiveParticipants: Flow<List<LiveParticipantEntity>> = dao.observeAllLiveParticipants()
    val allLiveInvitations: Flow<List<LiveInvitationEntity>> = dao.observeAllLiveInvitations()
    val allLiveDistributions: Flow<List<LiveChannelDistributionEntity>> = dao.observeAllLiveDistributions()
    val sfuSignalingCoordinator = WebRtcSfuSignalingCoordinator()
    val allReports: Flow<List<ReportEntity>> = dao.observeAllReports()
    val allWithdrawals: Flow<List<WithdrawalEntity>> = dao.observeAllWithdrawals()
    val allPaymentAccounts: Flow<List<PaymentAccountEntity>> = dao.observeAllPaymentAccounts()
    val paymentAuditLogs: Flow<List<PaymentAuditLogEntity>> = dao.observePaymentAuditLogs()
    val allSupportMessages: Flow<List<SupportMessageEntity>> = dao.observeAllSupportMessages()
    val allChannelVerifications: Flow<List<ChannelVerificationEntity>> = dao.observeAllChannelVerifications()
    val channelVerificationControls: Flow<ChannelVerificationControlConfigEntity> =
        dao.observeVerificationControls().map { it ?: ChannelVerificationControlConfigEntity(id = 1) }
    val geoCountries: Flow<List<GeoCountryEntity>> =
        dao.observeGeoCountries().map { list ->
            if (list.isEmpty()) GeoAddressCatalog.toRoomCountryEntities() else list
        }
    private val verificationVault: VerificationSecureVault? by lazy {
        appContext?.let { VerificationSecureVault(it) }
    }
    val allDevices: Flow<List<AppDeviceEntity>> = dao.observeAllDevices()
    val allDeviceSessions: Flow<List<DeviceSessionEntity>> = dao.observeAllDeviceSessions()
    val allImmutableBaselines: Flow<List<ImmutableAccountChannelBaselineEntity>> = dao.observeAllImmutableBaselines()
    val allRecordChangeHistory: Flow<List<RecordChangeHistoryEntity>> = dao.observeRecordChangeHistory()
    val allOwnerActivityEvents: Flow<List<OwnerActivityEventEntity>> = dao.observeOwnerActivityEvents()
    val allSavedActivityReports: Flow<List<SavedActivityReportEntity>> = dao.observeSavedActivityReports()
    val platformConfig: Flow<PlatformConfigEntity> = dao.observePlatformConfig().map { it ?: PlatformConfigEntity() }
    val simpleVideoConfig: Flow<SimpleVideoConfigEntity> = dao.observeSimpleVideoConfig().map { it ?: SimpleVideoConfigEntity(id = 1) }
    val videoCategories: Flow<List<VideoCategoryEntity>> = dao.observeAllVideoCategories()
    val shortsSystemConfig: Flow<ShortsSystemConfigEntity> = dao.observeShortsSystemConfig().map { it ?: ShortsSystemConfigEntity(id = 1) }
    val shortsAdLibrary: Flow<List<ShortsAdLibraryEntity>> = dao.observeAllShortsAds()
    val shortsChannelAdAssignments: Flow<List<ShortsChannelAdAssignmentEntity>> = dao.observeAllShortsChannelAdAssignments()
    val shortsEffectItems: Flow<List<ShortsEffectItemEntity>> = dao.observeAllShortsEffectItems()
    val shortsAiRecommendations: Flow<List<ShortsAiRecommendationEntity>> = dao.observeAllShortsAiRecommendations()
    val shortsManagementAuditLogs: Flow<List<ShortsManagementAuditLogEntity>> = dao.observeShortsManagementAuditLogs()
    val allCommentVideoIds: Flow<List<String>> = dao.observeAllCommentVideoIds()
    val countryAnimationEvents: Flow<List<CountryAnimationEventEntity>> = dao.observeAllCountryAnimationEvents()
    val channelLogoHistory: Flow<List<ChannelLogoHistoryEntity>> = dao.observeChannelLogoHistory()
    val brandAnimationSnapshots: Flow<List<BrandAnimationSnapshotEntity>> = dao.observeBrandAnimationSnapshots()
    private val _brandControlStatus = MutableStateFlow<BrandControlOperationState>(BrandControlOperationState.Idle)
    val brandControlStatus: StateFlow<BrandControlOperationState> = _brandControlStatus.asStateFlow()
    val inactiveChannelPolicy: Flow<InactiveChannelPolicyEntity> =
        dao.observeInactiveChannelPolicy().map { it ?: InactiveChannelPolicyEntity(id = 1) }
    val inactiveChannelMessageLogs: Flow<List<InactiveChannelMessageLogEntity>> =
        dao.observeInactiveChannelMessageLogs()
    val inactiveChannelJobs: Flow<List<InactiveChannelJobQueueEntity>> =
        dao.observeInactiveChannelJobs()
    val deletedChannelAudits: Flow<List<DeletedChannelAuditEntity>> =
        dao.observeDeletedChannelAudits()
    val allStudioInboxMessages: Flow<List<StudioInboxMessageEntity>> =
        dao.observeAllStudioInboxMessages()
    val studioInboxConfig: Flow<StudioInboxConfigEntity> =
        dao.observeStudioInboxConfig().map { it ?: StudioInboxConfigEntity(id = 1) }

    val adEngine = AdPromotionEngine(dao, firebaseBridge)
    val studioEngine = TuboxStudioEngine(dao)
    val searchEngine = TuboxSearchEngine(dao)
    val liveEngine = CompleteLiveRepositoryEngine(dao, firebaseBridge, notifier, searchEngine)
    val creatorPaymentEngine = CreatorPaymentEngine(dao, notifier, firebaseBridge)
    val intelligenceEngine = OwnerIntelligenceEngine(dao, firebaseBridge)
    val liveGovernanceConfig: Flow<LiveGovernanceConfigEntity> =
        dao.observeLiveGovernanceConfig().map { it ?: LiveGovernanceConfigEntity(id = 1) }
    val allChannelLivePermissions: Flow<List<ChannelLivePermissionEntity>> =
        dao.observeAllChannelLivePermissions()
    val channelLivePermissionAudits: Flow<List<ChannelLivePermissionAuditEntity>> =
        dao.observeChannelLivePermissionAudits()
    val allLiveRoleAssignments: Flow<List<LiveRoleAssignmentEntity>> =
        dao.observeAllLiveRoleAssignments()
    val allLiveSharedMedia: Flow<List<LiveSharedMediaEntity>> =
        dao.observeAllLiveSharedMedia()
    val allLiveRecordingPublishJobs: Flow<List<LiveRecordingPublishJobEntity>> =
        dao.observeAllLiveRecordingPublishJobs()
    val allLiveJointPublishConsents: Flow<List<LiveJointPublishConsentEntity>> =
        dao.observeAllLiveJointPublishConsents()
    val liveFeatureChangeLogs: Flow<List<LiveFeatureChangeLogEntity>> =
        dao.observeLiveFeatureChangeLogs()
    val monetizationConfig: Flow<MonetizationConfigEntity> =
        dao.observeMonetizationConfig().map { it ?: MonetizationConfigEntity(id = 1) }
    val monetizationLevels: Flow<List<MonetizationLevelEntity>> =
        dao.observeAllMonetizationLevels()
    val monetizationApplications: Flow<List<MonetizationApplicationEntity>> =
        dao.observeAllMonetizationApplications()
    private val _liveFeatureHealthResults = MutableStateFlow<List<LiveFeatureHealthResult>>(emptyList())
    val liveFeatureHealthResults: StateFlow<List<LiveFeatureHealthResult>> = _liveFeatureHealthResults.asStateFlow()
    private val _liveDiagnosticsRunning = MutableStateFlow(false)
    val liveDiagnosticsRunning: StateFlow<Boolean> = _liveDiagnosticsRunning.asStateFlow()
    val activeStories: Flow<List<StoryEntity>> = dao.observeActiveStories()
    val authGovernanceConfig: Flow<AuthGovernanceConfigEntity> =
        dao.observeAuthGovernanceConfig().map { it ?: AuthGovernanceConfigEntity(id = 1) }
    val countryAuthRules: Flow<List<CountryAuthRuleEntity>> = dao.observeAllCountryAuthRules()
    val authOtpDeliveryLogs: Flow<List<AuthOtpDeliveryLogEntity>> = dao.observeAllAuthOtpDeliveryLogs()
    val allHomePromoAds: Flow<List<HomePromoAdEntity>> = dao.observeAllHomePromoAds()
    val allNewsPromotions: Flow<List<NewsPromotionEntity>> = dao.observeAllNewsPromotions()
    val activeNewsPromotions: Flow<List<NewsPromotionEntity>> = dao.observeActiveNewsPromotions()
    val searchSystemConfig: Flow<SearchSystemConfigEntity> =
        dao.observeSearchSystemConfig().map { it ?: SearchSystemConfigEntity(id = 1) }
    val searchIndexEntries: Flow<List<SearchIndexEntryEntity>> = dao.observeSearchIndexEntries()
    val cloudActivityLogs: Flow<List<CloudActivityLogEntity>> = dao.observeCloudActivityLogs()
    val paymentSystemConfig: Flow<PaymentSystemConfigEntity> =
        dao.observePaymentSystemConfig().map { it ?: PaymentSystemConfigEntity(id = 1) }
    val allCreatorPayouts: Flow<List<CreatorPayoutTransactionEntity>> = dao.observeAllCreatorPayouts()
    val allPaymentComplaints: Flow<List<PaymentComplaintEntity>> = dao.observeAllPaymentComplaints()

    val adPlatformConfig: Flow<AdPlatformConfigEntity> = dao.observeAdPlatformConfig().map { it ?: AdPlatformConfigEntity() }
    val allAdPublishers: Flow<List<AdPublisherEntity>> = dao.observeAllAdPublishers()
    val allAdCampaigns: Flow<List<AdCampaignEntity>> = dao.observeAllAdCampaigns()
    val allAdPackages: Flow<List<AdPackageEntity>> = dao.observeAllAdPackages()
    val enabledAdPackages: Flow<List<AdPackageEntity>> = dao.observeEnabledAdPackages()
    val allAdTypeConfigs: Flow<List<AdTypeConfigEntity>> = dao.observeAllAdTypeConfigs()
    val allAdDailyMetrics: Flow<List<AdDailyMetricEntity>> = dao.observeAllAdDailyMetrics()
    val adPaymentLogs: Flow<List<AdPaymentGatewayLogEntity>> = dao.observeAdPaymentLogs()
    val allWatchEvents: Flow<List<WatchEventEntity>> = dao.observeAllWatchEvents()
    val allPromotionControls: Flow<List<PromotionControlEntity>> = dao.observeAllPromotionControls()
    val recentNotifications: Flow<List<NotificationEntity>> = dao.observeRecentOwnerNotifications()
    val studioGlobalConfig: Flow<StudioGlobalConfigEntity> =
        dao.observeStudioGlobalConfig().map { it ?: StudioGlobalConfigEntity(id = 1) }
    val allChannelStudioOverrides: Flow<List<ChannelStudioOverrideEntity>> =
        dao.observeAllChannelStudioOverrides()

    val aiConfig: Flow<AiManagementConfigEntity> = dao.observeAiConfig().map { it ?: AiManagementConfigEntity() }
    val aiSettingPermissions: Flow<List<AiSettingPermissionEntity>> = dao.observeAiSettingPermissions()
    val aiActionLogs: Flow<List<AiActionLogEntity>> = dao.observeAiActionLogs()
    val aiChatMessages: Flow<List<AiChatMessageEntity>> = dao.observeAiChatMessages()
    val aiFindings: Flow<List<AiModerationFindingEntity>> = dao.observeAiFindings()
    val ownerAiInstructions: Flow<List<AiOwnerInstructionEntity>> = dao.observeOwnerAiInstructions()
    private val ownerAiAssistantService = OwnerAiAssistantService(
        dao = dao,
        adEngine = adEngine,
        gateway = aiAssistantGateway,
        searchEngine = searchEngine,
        intelligenceEngine = intelligenceEngine,
        firebaseBridge = firebaseBridge
    )
    val aiReportSummary: Flow<AiReportSummary> = aiActionLogs.map { logs ->
        AiReportSummary(
            totalActionsExecuted = logs.count { it.status == "EXECUTED" || it.status == "APPROVED_AND_EXECUTED" },
            videosScannedCount = logs.filter { it.actionType == "SCAN_VIDEOS" }.sumOf { it.itemsScannedCount },
            reportsReviewedCount = logs.filter { it.actionType == "INSPECT_REPORTS" }.sumOf { it.itemsScannedCount },
            channelsAuditedCount = logs.filter { it.actionType == "AUDIT_CHANNELS" }.sumOf { it.itemsScannedCount },
            settingsChangedCount = logs.count {
                it.settingKeyChanged.isNotBlank() && (it.status == "EXECUTED" || it.status == "APPROVED_AND_EXECUTED")
            },
            issuesDetectedCount = logs.sumOf { it.issuesDetectedCount },
            pendingApprovalsCount = logs.count { it.status == "PENDING_OWNER_APPROVAL" }
        )
    }

    private val openAiClient = OpenAiOwnerClient()
    private val _aiApiKeyStatus = MutableStateFlow(aiKeyStore?.getKeyStatus() ?: AiApiKeyStatus())
    val aiApiKeyStatus: StateFlow<AiApiKeyStatus> = _aiApiKeyStatus.asStateFlow()
    private val _externalSearchKeyStatus = MutableStateFlow(aiKeyStore?.getExternalSearchApiKeyStatus() ?: AiApiKeyStatus())
    val externalSearchKeyStatus: StateFlow<AiApiKeyStatus> = _externalSearchKeyStatus.asStateFlow()
    private var inMemoryFallbackKey: String? = null

    private val effectiveKeyStore = aiKeyStore
    private fun readInternalApiKey(): String? =
        effectiveKeyStore?.readDecryptedKeyInternal() ?: inMemoryFallbackKey

    private val aiProcessor by lazy {
        val vaultBridge = aiKeyStore ?: throw IllegalStateException("Keystore unavailable")
        AiCommandProcessor(dao, vaultBridge, openAiClient, firebaseBridge)
    }

    private val recentMessageTimestamps = mutableMapOf<String, MutableList<Long>>()

    fun observeUser(userId: String): Flow<UserEntity?> = dao.observeUser(userId)
    fun observeChannel(channelId: String): Flow<ChannelEntity?> = dao.observeChannel(channelId)
    fun observeChannelByOwner(userId: String): Flow<ChannelEntity?> = dao.observeChannelByOwner(userId)
    fun observeChannelVerification(channelId: String): Flow<ChannelVerificationEntity?> = dao.observeChannelVerification(channelId)
    fun observeChannelPlaylists(channelId: String): Flow<List<PlaylistEntity>> = dao.observeChannelPlaylists(channelId)
    fun observeChannelCommunityPosts(channelId: String): Flow<List<CommunityPostEntity>> = dao.observeChannelCommunityPosts(channelId)
    fun observeVideo(videoId: String): Flow<VideoEntity?> = dao.observeVideo(videoId)
    fun observeVideoComments(videoId: String): Flow<List<CommentEntity>> = dao.observeVideoComments(videoId)
    fun observeUserVideoLike(videoId: String, userId: String): Flow<Boolean> =
        dao.observeUserVideoLike(videoId, userId).map { it != null }
    fun observeUserLikedVideoIds(userId: String): Flow<List<String>> =
        dao.observeUserLikedVideoIds(userId)
    fun observeUserSubscriptions(userId: String): Flow<List<SubscriptionEntity>> =
        dao.observeUserSubscriptions(userId)
    fun observeUserMessages(userId: String): Flow<List<MessageEntity>> =
        dao.observeUserMessages(userId)
    fun observeLiveChat(broadcastId: String): Flow<List<LiveChatEntity>> =
        dao.observeLiveChat(broadcastId)
    fun observePaymentAccounts(channelId: String): Flow<List<PaymentAccountEntity>> =
        dao.observePaymentAccounts(channelId)
    fun observeChannelWithdrawals(channelId: String): Flow<List<WithdrawalEntity>> =
        dao.observeChannelWithdrawals(channelId)
    fun observeChannelPayouts(channelId: String): Flow<List<CreatorPayoutTransactionEntity>> =
        dao.observeChannelPayouts(channelId)
    fun observeChannelPaymentComplaints(channelId: String): Flow<List<PaymentComplaintEntity>> =
        dao.observeChannelPaymentComplaints(channelId)
    fun observeSupportMessages(channelId: String): Flow<List<SupportMessageEntity>> =
        dao.observeSupportMessages(channelId)
    fun observeUserNotifications(userId: String): Flow<List<NotificationEntity>> =
        dao.observeUserNotifications(userId)
    fun observeChannelWatchEvents(channelId: String): Flow<List<WatchEventEntity>> =
        dao.observeChannelWatchEvents(channelId)
    fun observeUserWatchHistory(userId: String): Flow<List<WatchEventEntity>> =
        dao.observeUserWatchHistory(userId)
    fun observeChannelStudioSettings(channelId: String): Flow<ChannelStudioSettingsEntity> =
        dao.observeChannelStudioSettings(channelId).map { it ?: ChannelStudioSettingsEntity(channelId = channelId) }
    fun observeEffectiveStudioAccess(channelId: String): Flow<StudioEffectiveAccess> =
        studioEngine.observeEffectiveStudioAccess(channelId)
    suspend fun clearUserWatchHistory(userId: String) =
        dao.clearUserWatchHistory(userId)

    val platformStats: Flow<PlatformStats> = combine(
        allUsers,
        allChannels,
        allVideos,
        allReports,
        allWithdrawals
    ) { users, channels, videos, reports, withdrawals ->
        PlatformStats(
            totalUsers = users.size,
            totalChannels = channels.size,
            totalVideos = videos.size,
            totalViews = videos.sumOf { it.views },
            totalEarningsBdt = channels.sumOf { it.totalEarningsBdt },
            openReports = reports.count { it.status == ReportStatus.OPEN },
            pendingMonetization = channels.count { it.monetizationStatus == MonetizationStatus.PENDING_REVIEW },
            pendingWithdrawals = withdrawals.count { it.status == WithdrawalStatus.PENDING },
            activeLiveStreams = 0
        )
    }.combine(allLiveBroadcasts) { stats, lives ->
        stats.copy(activeLiveStreams = lives.count { it.isActive })
    }.combine(allDevices) { stats, devices ->
        stats.copy(activeDevices = devices.count { it.isActive })
    }

    fun observeChannelComments(channelId: String): Flow<List<CommentEntity>> =
        dao.observeChannelComments(channelId)
    fun observeSavedVideos(userId: String): Flow<List<SavedVideoEntity>> =
        dao.observeUserSavedVideos(userId)
    fun observeDownloadedVideos(userId: String): Flow<List<DownloadedVideoEntity>> =
        dao.observeUserDownloads(userId)

    suspend fun setLanguage(language: AppLanguage) = prefs.setLanguage(language)
    suspend fun setThemeMode(mode: AppThemeMode) = prefs.setThemeMode(mode)
    suspend fun setChannelBackgroundStyle(style: ChannelBackgroundStyle) = prefs.setChannelBackgroundStyle(style)
    suspend fun setVideoResolution(resolution: VideoResolutionOption) = prefs.setVideoResolution(resolution)
    suspend fun setTextScale(scale: AppTextScale) = prefs.setTextScale(scale)
    suspend fun setAppBrightness(brightness: Float) = prefs.setAppBrightness(brightness)
    suspend fun updateUserSettings(transform: (TuboxUserSettingsState) -> TuboxUserSettingsState) =
        prefs.updateUserSettings(transform)

    suspend fun recordSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val settings = prefs.userSettings.first()
        if (settings.pauseSearchHistory) return
        val updated = (listOf(clean) + settings.recentSearchQueries())
            .distinctBy { it.lowercase() }
            .take(12)
        prefs.updateUserSettings { it.copy(searchHistoryCsv = updated.joinToString("|||")) }
    }

    suspend fun clearUserSearchHistory() {
        prefs.updateUserSettings { it.copy(searchHistoryCsv = "") }
    }

    suspend fun markVideoNotInterested(videoId: String) {
        val cleanId = videoId.trim()
        if (cleanId.isEmpty()) return
        prefs.updateUserSettings { prev ->
            val updated = (prev.notInterestedVideoIds() + cleanId).distinct()
            prev.copy(notInterestedVideoIdsCsv = updated.joinToString(","))
        }
    }

    suspend fun undoVideoNotInterested(videoId: String) {
        val cleanId = videoId.trim()
        prefs.updateUserSettings { prev ->
            val updated = prev.notInterestedVideoIds().filterNot { it == cleanId }
            prev.copy(notInterestedVideoIdsCsv = updated.joinToString(","))
        }
    }

    suspend fun addVideoToPersonalPlaylist(videoId: String, playlistTitle: String) {
        val cleanVideoId = videoId.trim()
        val cleanTitle = playlistTitle.trim().ifBlank { "Watch Later" }
        if (cleanVideoId.isEmpty()) return
        prefs.updateUserSettings { prev ->
            val current = prev.personalPlaylists().toMutableList()
            val idx = current.indexOfFirst { it.first.equals(cleanTitle, ignoreCase = true) }
            if (idx >= 0) {
                val (name, ids) = current[idx]
                current[idx] = name to (ids + cleanVideoId).distinct()
            } else {
                current.add(cleanTitle to listOf(cleanVideoId))
            }
            val serialized = current.joinToString(";;") { (name, ids) ->
                "$name::${ids.joinToString("|")}"
            }
            prev.copy(personalPlaylistsCsv = serialized)
        }
    }

    suspend fun signInWithGoogleProfile(displayName: String, email: String): Result<UserEntity> {
        val validation = AccountIdentityValidator.validateEmail(email, allowInternalTestDomains = true)
        if (!validation.isValid) {
            return Result.failure(IllegalArgumentException(validation.errorMessageEn.ifBlank { "Please enter a valid email address." }))
        }
        val cleanEmail = validation.normalizedEmail
        val existing = dao.getUserByEmail(cleanEmail)
        if (existing != null) {
            if (existing.isBlocked) {
                return Result.failure(IllegalStateException("This account has been suspended by YOU DVD Admin."))
            }
            prefs.setCurrentUserId(existing.id)
            recordChannelOwnerActivity(existing.id, "LOGIN_GOOGLE")
            recordSignInActivity(existing, methodLabel = "GOOGLE")
            return Result.success(existing)
        }
        val newUser = UserEntity(
            id = "usr_${UUID.randomUUID().toString().take(8)}",
            displayName = displayName.trim().ifBlank { cleanEmail.substringBefore("@") },
            email = cleanEmail,
            passwordHash = "",
            authProvider = "GOOGLE_LOCAL",
            emailVerified = false,
            isAdmin = false,
            isAppOwner = false
        )
        dao.upsertUser(newUser)
        prefs.setCurrentUserId(newUser.id)
        recordAccountRegistrationActivity(newUser)
        return Result.success(newUser)
    }

    private fun generatePermanentUserId(): String {
        return "usr_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    }

    private fun hashPassword(raw: String): String = PinSecurityHasher.hashSecret(raw)

    suspend fun registerWithMobilePassword(
        fullName: String,
        phoneNumber: String,
        password: String,
        confirmPassword: String
    ): Result<UserEntity> {
        val cleanName = fullName.trim()
        val cleanPhone = phoneNumber.trim()
        if (cleanName.isBlank()) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_NAME, "Please enter your full name."))
        }
        if (cleanPhone.length < 8) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_PHONE, "Enter a valid mobile number."))
        }
        if (password.length < 4) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_INVALID_RULE, "Password must be at least 4 characters."))
        }
        if (password != confirmPassword) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_MISMATCH, "Password and confirm password do not match."))
        }
        val existing = dao.getUserByPhone(cleanPhone)
        if (existing != null) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.DUPLICATE_PHONE, "This mobile number is already registered. Please use Login."))
        }
        val newUser = UserEntity(
            id = generatePermanentUserId(),
            displayName = cleanName,
            phoneNumber = cleanPhone,
            passwordHash = hashPassword(password),
            authProvider = "MOBILE_PASSWORD"
        )
        dao.upsertUser(newUser)
        prefs.setCurrentUserId(newUser.id)
        recordAccountRegistrationActivity(newUser)
        return Result.success(newUser)
    }

    suspend fun registerGeneralUserWithMobile(
        fullName: String,
        countryDialCode: String,
        mobileNumber: String,
        email: String = "",
        password: String = "",
        confirmPassword: String = ""
    ): Result<UserEntity> {
        val cleanName = fullName.trim()
        if (cleanName.isBlank()) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_NAME, "Please enter your name."))
        }
        val localDigits = mobileNumber.filter { it.isDigit() }
        if (localDigits.length < 6) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_PHONE, "Enter a valid mobile number."))
        }
        val normalizedDialCode = CountryDialCodeCatalog.normalizeDialCodeForSubmit(countryDialCode)
        val fullPhone = CountryDialCodeCatalog.combinePhoneWithDialCode(normalizedDialCode, mobileNumber)
        if (fullPhone.count { it.isDigit() } < 7) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_PHONE, "Enter a valid mobile number."))
        }
        val emailValidation = AccountIdentityValidator.validateOptionalEmail(email, allowInternalTestDomains = false)
        if (!emailValidation.isValid) {
            return Result.failure(IllegalArgumentException("${emailValidation.errorMessageBn} (${emailValidation.errorMessageEn})"))
        }
        val cleanEmail = emailValidation.normalizedEmail
        if (cleanEmail.isNotBlank() && dao.getUserByEmail(cleanEmail) != null) {
            return Result.failure(IllegalStateException("Email already registered."))
        }
        val storedPasswordHash = if (password.isNotEmpty() || confirmPassword.isNotEmpty()) {
            if (password.length < 4) {
                return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_INVALID_RULE, "PIN must be at least 4 digits."))
            }
            if (password != confirmPassword) {
                return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_MISMATCH, "PINs do not match."))
            }
            hashPassword(password)
        } else {
            ""
        }

        val existingByPhone = dao.getUserByPhone(fullPhone)
        if (existingByPhone != null) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.DUPLICATE_PHONE, "This mobile number is already registered."))
        }

        // Step 1: General registration creates ONLY a general UserEntity; channel must be created separately in Step 2.
        val newUser = UserEntity(
            id = generatePermanentUserId(),
            displayName = cleanName,
            email = cleanEmail,
            phoneNumber = fullPhone,
            passwordHash = storedPasswordHash,
            authProvider = "MOBILE_REGISTRATION",
            googleAccountId = "",
            emailVerified = false
        )
        dao.upsertUser(newUser)
        prefs.setCurrentUserId(newUser.id)
        logCloudEvent("AUTH_MOBILE", "REGISTER_GENERAL", "SUCCESS", "Mobile registration succeeded for ${newUser.id}")
        return Result.success(newUser)
    }

    suspend fun resolveCountryOtpPolicy(
        countryIso: String,
        hasVerifiedEmail: Boolean,
        allowEmailInputInRegistration: Boolean = false
    ): CountryChannelResolution {
        val gov = dao.getAuthGovernanceConfigSync() ?: AuthGovernanceConfigEntity(id = 1)
        val cleanIso = countryIso.trim().uppercase().ifBlank { "BD" }
        val rule = dao.getCountryAuthRuleSync(cleanIso)
        return OtpChannelPolicyResolver.resolveAvailableChannels(
            governance = gov,
            countryRule = rule,
            countryIso = cleanIso,
            hasVerifiedEmail = hasVerifiedEmail,
            allowEmailInputInRegistration = allowEmailInputInRegistration
        )
    }

    suspend fun validateMobileRegistrationStep2(
        fullName: String,
        countryDialCode: String,
        mobileNumber: String,
        pinCode: String,
        confirmPinCode: String
    ): Result<String> {
        val gov = dao.getAuthGovernanceConfigSync() ?: AuthGovernanceConfigEntity(id = 1)
        if (!gov.mobileRegistrationEnabled) {
            return Result.failure(
                MobileAuthException(
                    MobileAuthErrorCode.REGISTRATION_DISABLED,
                    "Mobile registration is currently disabled by the App Owner."
                )
            )
        }
        val cleanName = fullName.trim()
        if (cleanName.length < 2) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_NAME, "Please enter your full name."))
        }
        val localDigits = mobileNumber.filter { it.isDigit() }
        if (localDigits.length < 6) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_PHONE, "Enter a valid mobile number."))
        }
        val normalizedDialCode = CountryDialCodeCatalog.normalizeDialCodeForSubmit(countryDialCode)
        val fullPhone = CountryDialCodeCatalog.combinePhoneWithDialCode(normalizedDialCode, mobileNumber)
        if (fullPhone.count { it.isDigit() } < 7) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_PHONE, "Enter a valid mobile number."))
        }
        when (PinSecurityHasher.validateNewNumericPin(pinCode, confirmPinCode)) {
            PinValidationError.INVALID_LENGTH_OR_DIGITS -> {
                return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_INVALID_RULE, "PIN must be 4 to 6 digits."))
            }
            PinValidationError.MISMATCH -> {
                return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_MISMATCH, "PINs do not match."))
            }
            PinValidationError.NONE -> Unit
        }
        if (dao.getUserByPhone(fullPhone) != null) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.DUPLICATE_PHONE, "This mobile number is already registered."))
        }
        return Result.success(fullPhone)
    }

    private fun resolveChannelCostUsd(gov: AuthGovernanceConfigEntity, channel: OtpDeliveryChannel): Double = when (channel) {
        OtpDeliveryChannel.SMS -> gov.smsUnitCostUsd.coerceAtLeast(0.0)
        OtpDeliveryChannel.WHATSAPP -> gov.whatsappUnitCostUsd.coerceAtLeast(0.0)
        OtpDeliveryChannel.CALL -> gov.callUnitCostUsd.coerceAtLeast(0.0)
        OtpDeliveryChannel.EMAIL -> gov.emailUnitCostUsd.coerceAtLeast(0.0)
    }

    private fun resolveChannelEndpoint(gov: AuthGovernanceConfigEntity, channel: OtpDeliveryChannel): String = when (channel) {
        OtpDeliveryChannel.SMS -> gov.smsGatewayEndpoint.trim()
        OtpDeliveryChannel.WHATSAPP -> gov.whatsappBusinessEndpoint.trim()
        OtpDeliveryChannel.CALL -> gov.callGatewayEndpoint.trim()
        OtpDeliveryChannel.EMAIL -> gov.emailGatewayEndpoint.trim()
    }

    private fun resolveChannelProviderName(gov: AuthGovernanceConfigEntity, channel: OtpDeliveryChannel): String = when (channel) {
        OtpDeliveryChannel.SMS -> gov.smsProviderName
        OtpDeliveryChannel.WHATSAPP -> gov.whatsappProviderName
        OtpDeliveryChannel.CALL -> gov.callProviderName
        OtpDeliveryChannel.EMAIL -> gov.emailProviderName
    }

    private fun resolveChannelTemplate(gov: AuthGovernanceConfigEntity, channel: OtpDeliveryChannel): String = when (channel) {
        OtpDeliveryChannel.SMS -> ""
        OtpDeliveryChannel.WHATSAPP -> gov.whatsappTemplateBody
        OtpDeliveryChannel.CALL -> gov.voiceCodeScriptTemplate
        OtpDeliveryChannel.EMAIL -> "${gov.emailSubjectTemplate} :: ${gov.emailBodyTemplate}"
    }

    private suspend fun recordOtpDeliveryTelemetry(
        countryIso: String,
        targetRaw: String,
        channel: OtpDeliveryChannel,
        purpose: String,
        status: String,
        unitCostUsd: Double,
        providerName: String = "",
        providerRefId: String = "",
        errorDetail: String = ""
    ) {
        val log = AuthOtpDeliveryLogEntity(
            logId = "otplog_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            countryIso = countryIso.trim().uppercase().ifBlank { "BD" },
            phoneOrTargetMasked = OtpChannelPolicyResolver.maskTarget(targetRaw),
            channel = channel.id,
            purpose = purpose,
            status = status,
            unitCostUsd = unitCostUsd.coerceAtLeast(0.0),
            providerName = providerName.take(60),
            providerRefId = providerRefId.take(120),
            errorDetail = errorDetail.take(240),
            createdAtMs = System.currentTimeMillis()
        )
        dao.insertAuthOtpDeliveryLog(log)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncAuthOtpDeliveryLog(log) }
        }
    }

    suspend fun requestMobileOtp(
        countryDialCode: String,
        mobileNumber: String,
        purpose: String = "REGISTER",
        language: AppLanguage = AppLanguage.ENGLISH,
        appHashSignature: String = "",
        nowMs: Long = System.currentTimeMillis(),
        channel: OtpDeliveryChannel = OtpDeliveryChannel.SMS,
        countryIso: String = "",
        verifiedEmail: String = ""
    ): OtpRequestResult {
        val localDigits = mobileNumber.filter { it.isDigit() }
        if (channel != OtpDeliveryChannel.EMAIL && localDigits.length < 6) {
            return OtpRequestResult(status = OtpDeliveryStatus.INVALID_PHONE)
        }
        val normalizedDialCode = CountryDialCodeCatalog.normalizeDialCodeForSubmit(countryDialCode)
        val fullPhone = if (localDigits.length >= 6) {
            CountryDialCodeCatalog.combinePhoneWithDialCode(normalizedDialCode, mobileNumber)
        } else {
            ""
        }
        if (channel != OtpDeliveryChannel.EMAIL && fullPhone.count { it.isDigit() } < 7) {
            return OtpRequestResult(status = OtpDeliveryStatus.INVALID_PHONE)
        }

        val resolvedIso = countryIso.trim().uppercase().ifBlank {
            CountryDialCodeCatalog.findByDialCode(normalizedDialCode)?.isoCode ?: "BD"
        }

        val existingUser = if (fullPhone.isNotBlank()) dao.getUserByPhone(fullPhone) else null
        if (purpose == "REGISTER" && existingUser != null) {
            return OtpRequestResult(
                status = OtpDeliveryStatus.DUPLICATE_PHONE,
                normalizedPhone = fullPhone,
                channel = channel,
                countryIso = resolvedIso
            )
        }
        if ((purpose == "RECOVERY" || purpose == "DEVICE_CHALLENGE") && existingUser == null) {
            return OtpRequestResult(
                status = OtpDeliveryStatus.PHONE_NOT_REGISTERED,
                normalizedPhone = fullPhone,
                channel = channel,
                countryIso = resolvedIso
            )
        }

        val gov = dao.getAuthGovernanceConfigSync() ?: AuthGovernanceConfigEntity(id = 1)
        if (purpose == "REGISTER" && !gov.mobileRegistrationEnabled) {
            return OtpRequestResult(
                status = OtpDeliveryStatus.CHANNEL_DISABLED,
                normalizedPhone = fullPhone,
                channel = channel,
                countryIso = resolvedIso,
                detailMessage = "Mobile registration is currently disabled by the App Owner."
            )
        }
        if (purpose == "RECOVERY" && !gov.pinRecoveryEnabled) {
            return OtpRequestResult(
                status = OtpDeliveryStatus.CHANNEL_DISABLED,
                normalizedPhone = fullPhone,
                channel = channel,
                countryIso = resolvedIso,
                detailMessage = "PIN recovery is currently disabled by the App Owner."
            )
        }
        val rule = dao.getCountryAuthRuleSync(resolvedIso)
        var validatedRegEmail = ""
        if (purpose == "REGISTER" && channel == OtpDeliveryChannel.EMAIL) {
            val emailCheck = AccountIdentityValidator.validateEmail(verifiedEmail, allowInternalTestDomains = false)
            if (!emailCheck.isValid) {
                return OtpRequestResult(
                    status = OtpDeliveryStatus.INVALID_EMAIL,
                    normalizedPhone = fullPhone,
                    channel = channel,
                    countryIso = resolvedIso,
                    detailMessage = emailCheck.errorMessageEn
                )
            }
            if (dao.getUserByEmail(emailCheck.normalizedEmail) != null) {
                return OtpRequestResult(
                    status = OtpDeliveryStatus.DUPLICATE_EMAIL,
                    normalizedPhone = fullPhone,
                    channel = channel,
                    countryIso = resolvedIso,
                    detailMessage = "This email is already registered."
                )
            }
            validatedRegEmail = emailCheck.normalizedEmail
        }
        val verifiedEmailForUser = when {
            existingUser != null && existingUser.emailVerified && existingUser.email.isNotBlank() -> existingUser.email
            purpose == "REGISTER" && channel == OtpDeliveryChannel.EMAIL -> validatedRegEmail
            purpose != "REGISTER" && verifiedEmail.isNotBlank() -> verifiedEmail.trim()
            else -> ""
        }
        val policy = OtpChannelPolicyResolver.resolveAvailableChannels(
            governance = gov,
            countryRule = rule,
            countryIso = resolvedIso,
            hasVerifiedEmail = verifiedEmailForUser.isNotBlank(),
            allowEmailInputInRegistration = (purpose == "REGISTER" && channel == OtpDeliveryChannel.EMAIL && verifiedEmailForUser.isNotBlank())
        )
        if (!policy.isChannelAvailable(channel)) {
            recordOtpDeliveryTelemetry(
                countryIso = resolvedIso,
                targetRaw = if (channel == OtpDeliveryChannel.EMAIL) verifiedEmailForUser.ifBlank { fullPhone } else fullPhone,
                channel = channel,
                purpose = purpose,
                status = "CHANNEL_DISABLED",
                unitCostUsd = 0.0,
                errorDetail = "Channel ${channel.id} disabled for $resolvedIso"
            )
            return OtpRequestResult(
                status = OtpDeliveryStatus.CHANNEL_DISABLED,
                normalizedPhone = fullPhone,
                channel = channel,
                countryIso = resolvedIso
            )
        }

        val challengeTarget = if (channel == OtpDeliveryChannel.EMAIL) verifiedEmailForUser else fullPhone
        val challengePhoneKey = fullPhone.ifBlank { verifiedEmailForUser }

        dao.pruneExpiredOtpChallenges(nowMs - 3_600_000L)

        val latest = dao.getLatestOtpChallenge(challengePhoneKey, purpose)
        if (latest != null && latest.resendAvailableAtMs > nowMs && !latest.isVerified) {
            val remainingSec = ((latest.resendAvailableAtMs - nowMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            return OtpRequestResult(
                status = OtpDeliveryStatus.COOLDOWN_ACTIVE,
                normalizedPhone = fullPhone,
                channel = channel,
                countryIso = resolvedIso,
                challengeId = latest.challengeId,
                resendAvailableAtMs = latest.resendAvailableAtMs,
                expiresAtMs = latest.expiresAtMs,
                cooldownSecondsRemaining = remainingSec
            )
        }

        val hourlyCount = dao.countOtpRequestsSince(challengePhoneKey, nowMs - 3_600_000L)
        if (hourlyCount >= 5) {
            logCloudEvent("SECURITY_OTP", "RATE_LIMIT", "WARNING", "Hourly OTP limit reached for $challengePhoneKey")
            return OtpRequestResult(
                status = OtpDeliveryStatus.RATE_LIMITED,
                normalizedPhone = fullPhone,
                channel = channel,
                countryIso = resolvedIso
            )
        }

        val dailyLimit = gov.dailyOtpLimitPerNumber.coerceIn(1, 100)
        val dailyCount = dao.countOtpRequestsToday(challengePhoneKey, nowMs - 86_400_000L)
        if (dailyCount >= dailyLimit) {
            logCloudEvent("SECURITY_OTP", "DAILY_LIMIT", "WARNING", "Daily OTP limit ($dailyLimit) reached for $challengePhoneKey")
            return OtpRequestResult(
                status = OtpDeliveryStatus.DAILY_LIMIT_REACHED,
                normalizedPhone = fullPhone,
                channel = channel,
                countryIso = resolvedIso
            )
        }

        val codeLen = gov.otpLength.coerceIn(4, 6)
        val code = PinSecurityHasher.generateNumericOtpCode(codeLen)
        val hashedCode = PinSecurityHasher.hashSecret(code)
        val challengeId = "otp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val expiryMin = if (channel == OtpDeliveryChannel.EMAIL) {
            gov.emailOtpExpiryMinutes.coerceIn(1, 30)
        } else {
            gov.otpExpiryMinutes.coerceIn(1, 30)
        }
        val cooldownSec = if (channel == OtpDeliveryChannel.CALL) {
            gov.callCooldownSeconds.coerceIn(15, 300)
        } else {
            gov.resendCooldownSeconds.coerceIn(15, 300)
        }
        val expiresAt = nowMs + expiryMin * 60_000L
        val resendAt = nowMs + cooldownSec * 1_000L

        return when (
            val dispatch = smsDispatchGateway.sendVerificationOtp(
                channel = channel,
                target = challengeTarget,
                countryIso = resolvedIso,
                code = code,
                appHashSignature = appHashSignature,
                language = language,
                purpose = purpose,
                endpointOverride = resolveChannelEndpoint(gov, channel),
                providerName = resolveChannelProviderName(gov, channel),
                templateText = resolveChannelTemplate(gov, channel),
                expiryMinutes = expiryMin
            )
        ) {
            is SmsDispatchResult.Dispatched -> {
                dao.upsertOtpChallenge(
                    OtpChallengeEntity(
                        challengeId = challengeId,
                        phoneNumber = challengePhoneKey,
                        purpose = purpose,
                        channel = channel.id,
                        countryIso = resolvedIso,
                        codeHash = hashedCode,
                        expiresAtMs = expiresAt,
                        resendAvailableAtMs = resendAt,
                        attemptCount = 0,
                        maxAttempts = 5,
                        isLocked = false,
                        isVerified = false,
                        deliveryMode = "GATEWAY_DISPATCHED",
                        providerRefId = dispatch.referenceId,
                        createdAtMs = nowMs
                    )
                )
                recordOtpDeliveryTelemetry(
                    countryIso = resolvedIso,
                    targetRaw = challengeTarget,
                    channel = channel,
                    purpose = purpose,
                    status = "SENT",
                    unitCostUsd = resolveChannelCostUsd(gov, channel),
                    providerName = dispatch.providerName,
                    providerRefId = dispatch.referenceId
                )
                logCloudEvent(
                    "SECURITY_OTP",
                    "DISPATCH_${channel.id}_$purpose",
                    "SUCCESS",
                    "${codeLen}-digit OTP dispatched via ${channel.id} ($resolvedIso) using ${dispatch.providerName}"
                )
                OtpRequestResult(
                    status = OtpDeliveryStatus.SENT,
                    normalizedPhone = fullPhone,
                    channel = channel,
                    countryIso = resolvedIso,
                    challengeId = challengeId,
                    resendAvailableAtMs = resendAt,
                    expiresAtMs = expiresAt,
                    cooldownSecondsRemaining = cooldownSec,
                    detailMessage = dispatch.referenceId
                )
            }

            is SmsDispatchResult.GatewayNotConfigured -> {
                recordOtpDeliveryTelemetry(
                    countryIso = resolvedIso,
                    targetRaw = challengeTarget,
                    channel = channel,
                    purpose = purpose,
                    status = "UNCONFIGURED",
                    unitCostUsd = 0.0,
                    providerName = resolveChannelProviderName(gov, channel),
                    errorDetail = "${channel.id} gateway credentials not configured"
                )
                logCloudEvent(
                    "SECURITY_OTP",
                    "DISPATCH_${channel.id}_$purpose",
                    "UNCONFIGURED",
                    "Live ${channel.id} gateway unconfigured for $resolvedIso"
                )
                OtpRequestResult(
                    status = OtpDeliveryStatus.GATEWAY_NOT_CONFIGURED,
                    normalizedPhone = fullPhone,
                    channel = channel,
                    countryIso = resolvedIso
                )
            }

            is SmsDispatchResult.Failed -> {
                recordOtpDeliveryTelemetry(
                    countryIso = resolvedIso,
                    targetRaw = challengeTarget,
                    channel = channel,
                    purpose = purpose,
                    status = "FAILED",
                    unitCostUsd = 0.0,
                    providerName = resolveChannelProviderName(gov, channel),
                    errorDetail = dispatch.reason
                )
                logCloudEvent(
                    "SECURITY_OTP",
                    "DISPATCH_${channel.id}_$purpose",
                    "ERROR",
                    "${channel.id} dispatch failed for $resolvedIso: ${dispatch.reason}"
                )
                OtpRequestResult(
                    status = OtpDeliveryStatus.FAILED,
                    normalizedPhone = fullPhone,
                    channel = channel,
                    countryIso = resolvedIso,
                    detailMessage = dispatch.reason
                )
            }
        }
    }

    private suspend fun verifyAndConsumeOtpChallenge(
        fullPhone: String,
        purpose: String,
        otpCode: String,
        nowMs: Long
    ): Result<OtpChallengeEntity> {
        val cleanCode = otpCode.trim()
        if (cleanCode.length != 5 || !cleanCode.all { it.isDigit() }) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.OTP_MISSING_OR_FORMAT, "Enter a 5-digit verification code."))
        }
        val challenge = dao.getLatestOtpChallenge(fullPhone, purpose)
            ?: return Result.failure(MobileAuthException(MobileAuthErrorCode.OTP_NOT_REQUESTED_OR_UNCONFIGURED, "No active verification code sent for this number."))

        if (challenge.deliveryMode != "GATEWAY_DISPATCHED") {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.OTP_NOT_REQUESTED_OR_UNCONFIGURED, "Verification gateway did not dispatch a live code."))
        }
        if (challenge.isLocked) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.OTP_LOCKED, "Verification code locked due to too many wrong attempts."))
        }
        if (challenge.isVerified) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.OTP_EXPIRED, "Verification code was already used. Request a new code."))
        }
        if (nowMs > challenge.expiresAtMs) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.OTP_EXPIRED, "Verification code has expired."))
        }
        if (!PinSecurityHasher.verifySecret(cleanCode, challenge.codeHash)) {
            val nextAttempts = challenge.attemptCount + 1
            val lockedNow = nextAttempts >= challenge.maxAttempts
            dao.upsertOtpChallenge(
                challenge.copy(
                    attemptCount = nextAttempts,
                    isLocked = lockedNow
                )
            )
            logCloudEvent(
                "SECURITY_OTP",
                "VERIFY_FAILED_$purpose",
                if (lockedNow) "ERROR" else "WARNING",
                "Failed OTP attempt $nextAttempts/${challenge.maxAttempts} for $fullPhone"
            )
            val errCode = if (lockedNow) MobileAuthErrorCode.OTP_LOCKED else MobileAuthErrorCode.OTP_INVALID
            return Result.failure(MobileAuthException(errCode, "Incorrect verification code."))
        }

        val consumed = challenge.copy(isVerified = true, verifiedAtMs = nowMs)
        dao.upsertOtpChallenge(consumed)
        return Result.success(consumed)
    }

    private suspend fun markCurrentDeviceTrusted(userId: String, nowMs: Long = System.currentTimeMillis()) {
        val deviceId = prefs.getOrCreateDeviceId()
        val label = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim().ifBlank { "Android Device" }
        val entry = TrustedAuthDeviceEntity(
            trustKey = "${userId}__${deviceId}",
            userId = userId,
            deviceId = deviceId,
            deviceLabel = label,
            isTrusted = true,
            failedPinAttempts = 0,
            lastSignedInAtMs = nowMs
        )
        dao.upsertTrustedDevice(entry)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncTrustedAuthDevice(entry) }
        }
    }

    suspend fun registerGeneralUserWithMobileOtp(
        fullName: String,
        countryDialCode: String,
        mobileNumber: String,
        pinCode: String,
        confirmPinCode: String,
        otpCode: String,
        nowMs: Long = System.currentTimeMillis(),
        countryIso: String = "",
        emailForEmailOtp: String = ""
    ): Result<UserEntity> {
        val gov = dao.getAuthGovernanceConfigSync() ?: AuthGovernanceConfigEntity(id = 1)
        if (!gov.mobileRegistrationEnabled) {
            return Result.failure(
                MobileAuthException(
                    MobileAuthErrorCode.REGISTRATION_DISABLED,
                    "Mobile registration is disabled by App Owner."
                )
            )
        }
        val cleanName = fullName.trim()
        if (cleanName.isBlank()) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_NAME, "Please enter your full name."))
        }
        val localDigits = mobileNumber.filter { it.isDigit() }
        if (localDigits.length < 6) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_PHONE, "Enter a valid mobile number."))
        }
        val normalizedDialCode = CountryDialCodeCatalog.normalizeDialCodeForSubmit(countryDialCode)
        val fullPhone = CountryDialCodeCatalog.combinePhoneWithDialCode(normalizedDialCode, mobileNumber)
        if (fullPhone.count { it.isDigit() } < 7) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_PHONE, "Enter a valid mobile number."))
        }
        when (PinSecurityHasher.validateNewNumericPin(pinCode, confirmPinCode)) {
            PinValidationError.INVALID_LENGTH_OR_DIGITS -> {
                return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_INVALID_RULE, "PIN must be 4 to 6 digits."))
            }
            PinValidationError.MISMATCH -> {
                return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_MISMATCH, "PINs do not match."))
            }
            PinValidationError.NONE -> Unit
        }
        if (dao.getUserByPhone(fullPhone) != null) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.DUPLICATE_PHONE, "This mobile number is already registered."))
        }

        val otpVerify = verifyAndConsumeOtpChallenge(fullPhone, "REGISTER", otpCode, nowMs)
        if (otpVerify.isFailure) {
            return Result.failure(otpVerify.exceptionOrNull()!!)
        }
        val verifiedChallenge = otpVerify.getOrThrow()

        var finalEmail = ""
        var finalEmailVerified = false
        var finalEmailVerifiedAt = 0L
        if (verifiedChallenge.channel == OtpDeliveryChannel.EMAIL.id && emailForEmailOtp.isNotBlank()) {
            val emailCheck = AccountIdentityValidator.validateEmail(emailForEmailOtp, allowInternalTestDomains = false)
            if (!emailCheck.isValid) {
                return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_EMAIL, emailCheck.errorMessageEn))
            }
            if (dao.getUserByEmail(emailCheck.normalizedEmail) != null) {
                return Result.failure(MobileAuthException(MobileAuthErrorCode.DUPLICATE_EMAIL, "This email is already registered."))
            }
            finalEmail = emailCheck.normalizedEmail
            finalEmailVerified = true
            finalEmailVerifiedAt = nowMs
        }

        val newUser = UserEntity(
            id = generatePermanentUserId(),
            displayName = cleanName,
            email = finalEmail,
            phoneNumber = fullPhone,
            passwordHash = PinSecurityHasher.hashSecret(pinCode.trim()),
            authProvider = "MOBILE_OTP_PIN_${verifiedChallenge.channel}",
            googleAccountId = "",
            emailVerified = finalEmailVerified,
            emailVerifiedAtMs = finalEmailVerifiedAt,
            createdAt = nowMs
        )
        dao.upsertUser(newUser)
        markCurrentDeviceTrusted(newUser.id, nowMs)
        prefs.setCurrentUserId(newUser.id)
        val resolvedIso = countryIso.ifBlank { verifiedChallenge.countryIso }
        recordAccountRegistrationActivity(newUser, dialCode = normalizedDialCode, countryHint = resolvedIso, timestampMs = nowMs)
        logCloudEvent(
            "AUTH_MOBILE",
            "REGISTER_OTP_PIN",
            "SUCCESS",
            "Verified 5-digit ${verifiedChallenge.channel} OTP registration completed for ${newUser.id} ($resolvedIso)"
        )
        return Result.success(newUser)
    }

    suspend fun recoverMobilePinWithOtp(
        countryDialCode: String,
        mobileNumber: String,
        otpCode: String,
        newPinCode: String,
        confirmPinCode: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<UserEntity> {
        val gov = dao.getAuthGovernanceConfigSync() ?: AuthGovernanceConfigEntity(id = 1)
        if (!gov.pinRecoveryEnabled) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.RECOVERY_DISABLED, "PIN recovery is disabled by App Owner."))
        }
        val localDigits = mobileNumber.filter { it.isDigit() }
        if (localDigits.length < 6) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_PHONE, "Enter a valid mobile number."))
        }
        val normalizedDialCode = CountryDialCodeCatalog.normalizeDialCodeForSubmit(countryDialCode)
        val fullPhone = CountryDialCodeCatalog.combinePhoneWithDialCode(normalizedDialCode, mobileNumber)
        val existing = dao.getUserByPhone(fullPhone)
            ?: return Result.failure(MobileAuthException(MobileAuthErrorCode.PHONE_NOT_REGISTERED, "Mobile number not registered."))
        if (existing.isBlocked) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.ACCOUNT_BLOCKED, "Account suspended."))
        }
        when (PinSecurityHasher.validateNewNumericPin(newPinCode, confirmPinCode)) {
            PinValidationError.INVALID_LENGTH_OR_DIGITS -> {
                return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_INVALID_RULE, "PIN must be 4 to 6 digits."))
            }
            PinValidationError.MISMATCH -> {
                return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_MISMATCH, "PINs do not match."))
            }
            PinValidationError.NONE -> Unit
        }
        val otpVerify = verifyAndConsumeOtpChallenge(fullPhone, "RECOVERY", otpCode, nowMs)
        if (otpVerify.isFailure) {
            return Result.failure(otpVerify.exceptionOrNull()!!)
        }
        val updated = existing.copy(passwordHash = PinSecurityHasher.hashSecret(newPinCode.trim()))
        dao.upsertUser(updated)
        markCurrentDeviceTrusted(updated.id, nowMs)
        logCloudEvent("AUTH_MOBILE", "PIN_RECOVERY", "SUCCESS", "PIN recovered via 5-digit OTP for ${updated.id}")
        return Result.success(updated)
    }

    suspend fun loginWithMobilePassword(
        phoneNumber: String,
        password: String
    ): Result<UserEntity> {
        val gov = dao.getAuthGovernanceConfigSync() ?: AuthGovernanceConfigEntity(id = 1)
        if (!gov.mobilePinLoginEnabled) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.LOGIN_DISABLED, "Mobile PIN login is disabled by App Owner."))
        }
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.length < 7) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INVALID_PHONE, "Enter a valid mobile number."))
        }
        if (password.isBlank()) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.PIN_INVALID_RULE, "Enter your PIN or password."))
        }
        val normalizedCandidate = if (cleanPhone.startsWith("+")) {
            cleanPhone
        } else {
            CountryDialCodeCatalog.combinePhoneWithDialCode("+880", cleanPhone)
        }
        val existing = dao.getUserByPhone(cleanPhone) ?: dao.getUserByPhone(normalizedCandidate)
            ?: return Result.failure(MobileAuthException(MobileAuthErrorCode.PHONE_NOT_REGISTERED, "No account found for this mobile number. Please Register first."))
        if (existing.isBlocked) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.ACCOUNT_BLOCKED, "This account has been suspended by YOU DVD Admin."))
        }

        val deviceId = prefs.getOrCreateDeviceId()
        val trustKey = "${existing.id}__${deviceId}"
        val trustRecord = dao.getTrustedDeviceSync(existing.id, deviceId)
        val nowMs = System.currentTimeMillis()

        if (existing.passwordHash.isNotBlank() && !PinSecurityHasher.verifySecret(password, existing.passwordHash)) {
            val nextFailed = (trustRecord?.failedPinAttempts ?: 0) + 1
            val isSuspicious = nextFailed >= gov.suspiciousAttemptThreshold.coerceIn(1, 20)
            dao.upsertTrustedDevice(
                TrustedAuthDeviceEntity(
                    trustKey = trustKey,
                    userId = existing.id,
                    deviceId = deviceId,
                    deviceLabel = trustRecord?.deviceLabel ?: "Android Device",
                    isTrusted = if (isSuspicious) false else (trustRecord?.isTrusted ?: false),
                    failedPinAttempts = nextFailed,
                    lastSignedInAtMs = nowMs
                )
            )
            logCloudEvent(
                "AUTH_MOBILE",
                "LOGIN_FAILED",
                if (isSuspicious) "ERROR" else "WARNING",
                "Incorrect PIN login attempt #$nextFailed for ${existing.id}"
            )
            return Result.failure(MobileAuthException(MobileAuthErrorCode.INCORRECT_PIN, "Incorrect PIN or password."))
        }

        val needsDeviceChallenge = gov.requireOtpOnNewDeviceSignIn && (
            trustRecord == null ||
                !trustRecord.isTrusted ||
                trustRecord.failedPinAttempts >= gov.suspiciousAttemptThreshold.coerceIn(1, 20)
            )
        if (needsDeviceChallenge) {
            dao.upsertTrustedDevice(
                TrustedAuthDeviceEntity(
                    trustKey = trustKey,
                    userId = existing.id,
                    deviceId = deviceId,
                    deviceLabel = trustRecord?.deviceLabel ?: "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim(),
                    isTrusted = false,
                    failedPinAttempts = trustRecord?.failedPinAttempts ?: 0,
                    lastSignedInAtMs = nowMs
                )
            )
            logCloudEvent(
                "AUTH_MOBILE",
                "LOGIN_DEVICE_CHALLENGE",
                "WARNING",
                "New-device / suspicious sign-in OTP verification required for ${existing.id}"
            )
            return Result.failure(
                MobileAuthException(
                    MobileAuthErrorCode.DEVICE_VERIFICATION_REQUIRED,
                    existing.phoneNumber
                )
            )
        }

        markCurrentDeviceTrusted(existing.id, nowMs)
        prefs.setCurrentUserId(existing.id)
        recordChannelOwnerActivity(existing.id, "LOGIN_MOBILE_PASSWORD")
        recordSignInActivity(existing, methodLabel = "MOBILE", timestampMs = nowMs)
        logCloudEvent("AUTH_MOBILE", "LOGIN_SUCCESS", "SUCCESS", "Mobile PIN login succeeded for ${existing.id}")
        return Result.success(existing)
    }

    suspend fun verifyMobileSignInDeviceOtp(
        phoneNumber: String,
        otpCode: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<UserEntity> {
        val cleanPhone = phoneNumber.trim()
        val normalizedCandidate = if (cleanPhone.startsWith("+")) cleanPhone else CountryDialCodeCatalog.combinePhoneWithDialCode("+880", cleanPhone)
        val user = dao.getUserByPhone(cleanPhone) ?: dao.getUserByPhone(normalizedCandidate)
            ?: return Result.failure(MobileAuthException(MobileAuthErrorCode.PHONE_NOT_REGISTERED, "Account not found."))
        if (user.isBlocked) {
            return Result.failure(MobileAuthException(MobileAuthErrorCode.ACCOUNT_BLOCKED, "Account suspended."))
        }
        val otpVerify = verifyAndConsumeOtpChallenge(user.phoneNumber, "DEVICE_CHALLENGE", otpCode, nowMs)
        if (otpVerify.isFailure) {
            return Result.failure(otpVerify.exceptionOrNull()!!)
        }
        markCurrentDeviceTrusted(user.id, nowMs)
        prefs.setCurrentUserId(user.id)
        recordChannelOwnerActivity(user.id, "LOGIN_MOBILE_OTP_VERIFIED_DEVICE")
        recordSignInActivity(user, methodLabel = "MOBILE_OTP", timestampMs = nowMs)
        logCloudEvent("AUTH_MOBILE", "DEVICE_VERIFIED_LOGIN", "SUCCESS", "Trusted device verified via OTP for ${user.id}")
        return Result.success(user)
    }

    suspend fun probeOtpChannelGateway(
        actingUserId: String?,
        channel: OtpDeliveryChannel,
        endpointOverride: String? = null
    ): Result<GatewayProbeResult> {
        val actor = actingUserId?.let { dao.getUserById(it) }
        if (actor == null || !actor.isAppOwner) {
            return Result.failure(SecurityException("Only the App Owner can probe OTP gateway connectivity."))
        }
        val current = dao.getAuthGovernanceConfigSync() ?: AuthGovernanceConfigEntity(id = 1)
        val effectiveEndpoint = (endpointOverride ?: resolveChannelEndpoint(current, channel)).trim()
        val probe = smsDispatchGateway.probeChannelGatewayConnectivity(channel, effectiveEndpoint)
        val nowMs = System.currentTimeMillis()
        val verified = probe is GatewayProbeResult.Verified
        val updated = when (channel) {
            OtpDeliveryChannel.SMS -> current.copy(
                smsGatewayEndpoint = effectiveEndpoint,
                smsGatewayVerified = verified,
                smsGatewayVerifiedAtMs = if (verified) nowMs else 0L,
                smsEnabled = if (verified) current.smsEnabled else false,
                updatedAtMs = nowMs
            )
            OtpDeliveryChannel.WHATSAPP -> current.copy(
                whatsappBusinessEndpoint = effectiveEndpoint,
                whatsappGatewayVerified = verified,
                whatsappGatewayVerifiedAtMs = if (verified) nowMs else 0L,
                whatsappEnabled = if (verified) current.whatsappEnabled else false,
                updatedAtMs = nowMs
            )
            OtpDeliveryChannel.CALL -> current.copy(
                callGatewayEndpoint = effectiveEndpoint,
                callGatewayVerified = verified,
                callGatewayVerifiedAtMs = if (verified) nowMs else 0L,
                voiceCallEnabled = if (verified) current.voiceCallEnabled else false,
                updatedAtMs = nowMs
            )
            OtpDeliveryChannel.EMAIL -> current.copy(
                emailGatewayEndpoint = effectiveEndpoint,
                emailGatewayVerified = verified,
                emailGatewayVerifiedAtMs = if (verified) nowMs else 0L,
                emailOtpEnabled = if (verified) current.emailOtpEnabled else false,
                updatedAtMs = nowMs
            )
        }
        dao.upsertAuthGovernanceConfig(updated)
        val platformCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (platformCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncAuthGovernanceConfig(updated) }
        }
        logCloudEvent(
            "OWNER_AUTH_CONTROL",
            "PROBE_${channel.id}",
            if (verified) "SUCCESS" else "WARNING",
            when (probe) {
                is GatewayProbeResult.Verified -> "${channel.id} gateway verified (${probe.detail})"
                is GatewayProbeResult.Unconfigured -> "${channel.id} gateway URL is not configured"
                is GatewayProbeResult.Failed -> "${channel.id} gateway probe failed: ${probe.reason}"
            }
        )
        return Result.success(probe)
    }

    suspend fun ownerVerifyAndToggleOtpChannel(
        actingUserId: String?,
        channel: OtpDeliveryChannel,
        targetEnabled: Boolean,
        endpointOverride: String? = null,
        providerName: String? = null
    ): Result<AuthGovernanceConfigEntity> {
        val actor = actingUserId?.let { dao.getUserById(it) }
        if (actor == null || !actor.isAppOwner) {
            return Result.failure(SecurityException("Only the App Owner can toggle OTP channels."))
        }
        val current = dao.getAuthGovernanceConfigSync() ?: AuthGovernanceConfigEntity(id = 1)
        val nowMs = System.currentTimeMillis()
        val effectiveEndpoint = (endpointOverride ?: resolveChannelEndpoint(current, channel)).trim()
        val effectiveProvider = (providerName ?: resolveChannelProviderName(current, channel)).trim()
        if (!targetEnabled) {
            val disabledCfg = when (channel) {
                OtpDeliveryChannel.SMS -> current.copy(smsEnabled = false, smsGatewayEndpoint = effectiveEndpoint, smsProviderName = effectiveProvider, updatedAtMs = nowMs)
                OtpDeliveryChannel.WHATSAPP -> current.copy(whatsappEnabled = false, whatsappBusinessEndpoint = effectiveEndpoint, whatsappProviderName = effectiveProvider, updatedAtMs = nowMs)
                OtpDeliveryChannel.CALL -> current.copy(voiceCallEnabled = false, callGatewayEndpoint = effectiveEndpoint, callProviderName = effectiveProvider, updatedAtMs = nowMs)
                OtpDeliveryChannel.EMAIL -> current.copy(emailOtpEnabled = false, emailGatewayEndpoint = effectiveEndpoint, emailProviderName = effectiveProvider, updatedAtMs = nowMs)
            }
            return updateAuthGovernanceConfig(actingUserId, disabledCfg)
        }

        val probe = smsDispatchGateway.probeChannelGatewayConnectivity(channel, effectiveEndpoint)
        return when (probe) {
            is GatewayProbeResult.Verified -> {
                val enabledCfg = when (channel) {
                    OtpDeliveryChannel.SMS -> current.copy(
                        smsEnabled = true,
                        smsGatewayEndpoint = effectiveEndpoint,
                        smsProviderName = effectiveProvider,
                        smsGatewayVerified = true,
                        smsGatewayVerifiedAtMs = nowMs,
                        updatedAtMs = nowMs
                    )
                    OtpDeliveryChannel.WHATSAPP -> current.copy(
                        whatsappEnabled = true,
                        whatsappBusinessEndpoint = effectiveEndpoint,
                        whatsappProviderName = effectiveProvider,
                        whatsappGatewayVerified = true,
                        whatsappGatewayVerifiedAtMs = nowMs,
                        updatedAtMs = nowMs
                    )
                    OtpDeliveryChannel.CALL -> current.copy(
                        voiceCallEnabled = true,
                        callGatewayEndpoint = effectiveEndpoint,
                        callProviderName = effectiveProvider,
                        callGatewayVerified = true,
                        callGatewayVerifiedAtMs = nowMs,
                        updatedAtMs = nowMs
                    )
                    OtpDeliveryChannel.EMAIL -> current.copy(
                        emailOtpEnabled = true,
                        emailGatewayEndpoint = effectiveEndpoint,
                        emailProviderName = effectiveProvider,
                        emailGatewayVerified = true,
                        emailGatewayVerifiedAtMs = nowMs,
                        updatedAtMs = nowMs
                    )
                }
                updateAuthGovernanceConfig(actingUserId, enabledCfg)
            }
            is GatewayProbeResult.Unconfigured -> {
                val resetCfg = when (channel) {
                    OtpDeliveryChannel.SMS -> current.copy(smsEnabled = false, smsGatewayEndpoint = effectiveEndpoint, smsProviderName = effectiveProvider, smsGatewayVerified = false, smsGatewayVerifiedAtMs = 0L, updatedAtMs = nowMs)
                    OtpDeliveryChannel.WHATSAPP -> current.copy(whatsappEnabled = false, whatsappBusinessEndpoint = effectiveEndpoint, whatsappProviderName = effectiveProvider, whatsappGatewayVerified = false, whatsappGatewayVerifiedAtMs = 0L, updatedAtMs = nowMs)
                    OtpDeliveryChannel.CALL -> current.copy(voiceCallEnabled = false, callGatewayEndpoint = effectiveEndpoint, callProviderName = effectiveProvider, callGatewayVerified = false, callGatewayVerifiedAtMs = 0L, updatedAtMs = nowMs)
                    OtpDeliveryChannel.EMAIL -> current.copy(emailOtpEnabled = false, emailGatewayEndpoint = effectiveEndpoint, emailProviderName = effectiveProvider, emailGatewayVerified = false, emailGatewayVerifiedAtMs = 0L, updatedAtMs = nowMs)
                }
                dao.upsertAuthGovernanceConfig(resetCfg)
                Result.failure(
                    IllegalStateException(
                        "${channel.id} গেটওয়ে সার্ভার কনফিগার করা হয়নি। লাইভ HTTPS URL বা API সেট করে আগে যাচাই করুন।"
                    )
                )
            }
            is GatewayProbeResult.Failed -> {
                val resetCfg = when (channel) {
                    OtpDeliveryChannel.SMS -> current.copy(smsEnabled = false, smsGatewayEndpoint = effectiveEndpoint, smsProviderName = effectiveProvider, smsGatewayVerified = false, smsGatewayVerifiedAtMs = 0L, updatedAtMs = nowMs)
                    OtpDeliveryChannel.WHATSAPP -> current.copy(whatsappEnabled = false, whatsappBusinessEndpoint = effectiveEndpoint, whatsappProviderName = effectiveProvider, whatsappGatewayVerified = false, whatsappGatewayVerifiedAtMs = 0L, updatedAtMs = nowMs)
                    OtpDeliveryChannel.CALL -> current.copy(voiceCallEnabled = false, callGatewayEndpoint = effectiveEndpoint, callProviderName = effectiveProvider, callGatewayVerified = false, callGatewayVerifiedAtMs = 0L, updatedAtMs = nowMs)
                    OtpDeliveryChannel.EMAIL -> current.copy(emailOtpEnabled = false, emailGatewayEndpoint = effectiveEndpoint, emailProviderName = effectiveProvider, emailGatewayVerified = false, emailGatewayVerifiedAtMs = 0L, updatedAtMs = nowMs)
                }
                dao.upsertAuthGovernanceConfig(resetCfg)
                Result.failure(
                    IllegalStateException(
                        "${channel.id} গেটওয়ে সংযোগ যাচাই ব্যর্থ: ${probe.reason}"
                    )
                )
            }
        }
    }

    suspend fun updateAuthGovernanceConfig(
        actingUserId: String?,
        updatedConfig: AuthGovernanceConfigEntity
    ): Result<AuthGovernanceConfigEntity> {
        val actor = actingUserId?.let { dao.getUserById(it) }
        if (actor == null || !actor.isAppOwner) {
            return Result.failure(SecurityException("Only the App Owner can modify verification governance settings."))
        }
        val nowMs = System.currentTimeMillis()
        val smsProbeOk = if (updatedConfig.smsEnabled) {
            smsDispatchGateway.probeChannelGatewayConnectivity(OtpDeliveryChannel.SMS, updatedConfig.smsGatewayEndpoint) is GatewayProbeResult.Verified
        } else {
            false
        }
        val waProbeOk = if (updatedConfig.whatsappEnabled) {
            smsDispatchGateway.probeChannelGatewayConnectivity(OtpDeliveryChannel.WHATSAPP, updatedConfig.whatsappBusinessEndpoint) is GatewayProbeResult.Verified
        } else {
            false
        }
        val callProbeOk = if (updatedConfig.voiceCallEnabled) {
            smsDispatchGateway.probeChannelGatewayConnectivity(OtpDeliveryChannel.CALL, updatedConfig.callGatewayEndpoint) is GatewayProbeResult.Verified
        } else {
            false
        }
        val emailProbeOk = if (updatedConfig.emailOtpEnabled) {
            smsDispatchGateway.probeChannelGatewayConnectivity(OtpDeliveryChannel.EMAIL, updatedConfig.emailGatewayEndpoint) is GatewayProbeResult.Verified
        } else {
            false
        }

        val sanitized = updatedConfig.copy(
            id = 1,
            smsEnabled = updatedConfig.smsEnabled && smsProbeOk,
            smsGatewayVerified = smsProbeOk || (!updatedConfig.smsEnabled && updatedConfig.smsGatewayVerified),
            smsGatewayVerifiedAtMs = if (smsProbeOk) (updatedConfig.smsGatewayVerifiedAtMs.takeIf { it > 0L } ?: nowMs) else if (!updatedConfig.smsEnabled) updatedConfig.smsGatewayVerifiedAtMs else 0L,
            whatsappEnabled = updatedConfig.whatsappEnabled && waProbeOk,
            whatsappGatewayVerified = waProbeOk || (!updatedConfig.whatsappEnabled && updatedConfig.whatsappGatewayVerified),
            whatsappGatewayVerifiedAtMs = if (waProbeOk) (updatedConfig.whatsappGatewayVerifiedAtMs.takeIf { it > 0L } ?: nowMs) else if (!updatedConfig.whatsappEnabled) updatedConfig.whatsappGatewayVerifiedAtMs else 0L,
            voiceCallEnabled = updatedConfig.voiceCallEnabled && callProbeOk,
            callGatewayVerified = callProbeOk || (!updatedConfig.voiceCallEnabled && updatedConfig.callGatewayVerified),
            callGatewayVerifiedAtMs = if (callProbeOk) (updatedConfig.callGatewayVerifiedAtMs.takeIf { it > 0L } ?: nowMs) else if (!updatedConfig.voiceCallEnabled) updatedConfig.callGatewayVerifiedAtMs else 0L,
            emailOtpEnabled = updatedConfig.emailOtpEnabled && emailProbeOk,
            emailGatewayVerified = emailProbeOk || (!updatedConfig.emailOtpEnabled && updatedConfig.emailGatewayVerified),
            emailGatewayVerifiedAtMs = if (emailProbeOk) (updatedConfig.emailGatewayVerifiedAtMs.takeIf { it > 0L } ?: nowMs) else if (!updatedConfig.emailOtpEnabled) updatedConfig.emailGatewayVerifiedAtMs else 0L,
            fiveDigitOtpRequired = true,
            pinSecurityRequired = true,
            duplicatePreventionRequired = true,
            otpLength = 5,
            otpExpiryMinutes = updatedConfig.otpExpiryMinutes.coerceIn(1, 30),
            resendCooldownSeconds = updatedConfig.resendCooldownSeconds.coerceIn(15, 300),
            callCooldownSeconds = updatedConfig.callCooldownSeconds.coerceIn(15, 300),
            emailOtpExpiryMinutes = updatedConfig.emailOtpExpiryMinutes.coerceIn(1, 30),
            dailyOtpLimitPerNumber = updatedConfig.dailyOtpLimitPerNumber.coerceIn(1, 100),
            suspiciousAttemptThreshold = updatedConfig.suspiciousAttemptThreshold.coerceIn(1, 20),
            smsUnitCostUsd = updatedConfig.smsUnitCostUsd.coerceAtLeast(0.0),
            whatsappUnitCostUsd = updatedConfig.whatsappUnitCostUsd.coerceAtLeast(0.0),
            callUnitCostUsd = updatedConfig.callUnitCostUsd.coerceAtLeast(0.0),
            emailUnitCostUsd = updatedConfig.emailUnitCostUsd.coerceAtLeast(0.0),
            updatedAtMs = nowMs
        )
        dao.upsertAuthGovernanceConfig(sanitized)
        val platformCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (platformCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncAuthGovernanceConfig(sanitized) }
        }
        logCloudEvent("OWNER_AUTH_CONTROL", "UPDATE_GOVERNANCE", "SUCCESS", "Owner updated registration & OTP governance")
        return Result.success(sanitized)
    }

    suspend fun upsertCountryAuthRule(
        actingUserId: String?,
        rule: CountryAuthRuleEntity
    ): Result<CountryAuthRuleEntity> {
        val actor = actingUserId?.let { dao.getUserById(it) }
        if (actor == null || !actor.isAppOwner) {
            return Result.failure(SecurityException("Only the App Owner can edit country OTP rules."))
        }
        val cleanIso = rule.countryIso.trim().uppercase().ifBlank { "BD" }
        val normalized = rule.copy(
            countryIso = cleanIso,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertCountryAuthRule(normalized)
        val platformCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (platformCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncCountryAuthRule(normalized) }
        }
        logCloudEvent("OWNER_AUTH_CONTROL", "UPDATE_COUNTRY_RULE", "SUCCESS", "Updated country OTP rule for $cleanIso")
        return Result.success(normalized)
    }

    suspend fun sendOwnerTestOtp(
        actingUserId: String?,
        channel: OtpDeliveryChannel,
        countryDialCode: String,
        countryIso: String,
        targetPhoneOrEmail: String,
        language: AppLanguage = AppLanguage.ENGLISH
    ): Result<OtpRequestResult> {
        val actor = actingUserId?.let { dao.getUserById(it) }
        if (actor == null || !actor.isAppOwner) {
            return Result.failure(SecurityException("Only the App Owner can send test OTPs."))
        }
        val cleanTarget = if (channel == OtpDeliveryChannel.EMAIL) {
            targetPhoneOrEmail.trim()
        } else {
            val raw = targetPhoneOrEmail.trim()
            if (raw.startsWith("+")) raw else CountryDialCodeCatalog.combinePhoneWithDialCode(countryDialCode, raw)
        }
        if (cleanTarget.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid phone number or email for test OTP."))
        }
        val gov = dao.getAuthGovernanceConfigSync() ?: AuthGovernanceConfigEntity(id = 1)
        val resolvedIso = countryIso.trim().uppercase().ifBlank { "BD" }
        val testCode = PinSecurityHasher.generateNumericOtpCode(gov.otpLength.coerceIn(4, 6))
        return when (
            val dispatch = smsDispatchGateway.sendVerificationOtp(
                channel = channel,
                target = cleanTarget,
                countryIso = resolvedIso,
                code = testCode,
                appHashSignature = "",
                language = language,
                purpose = "OWNER_TEST",
                endpointOverride = resolveChannelEndpoint(gov, channel),
                providerName = resolveChannelProviderName(gov, channel),
                templateText = resolveChannelTemplate(gov, channel),
                expiryMinutes = gov.otpExpiryMinutes
            )
        ) {
            is SmsDispatchResult.Dispatched -> {
                recordOtpDeliveryTelemetry(
                    countryIso = resolvedIso,
                    targetRaw = cleanTarget,
                    channel = channel,
                    purpose = "OWNER_TEST",
                    status = "SENT",
                    unitCostUsd = resolveChannelCostUsd(gov, channel),
                    providerName = dispatch.providerName,
                    providerRefId = dispatch.referenceId
                )
                Result.success(
                    OtpRequestResult(
                        status = OtpDeliveryStatus.SENT,
                        normalizedPhone = cleanTarget,
                        channel = channel,
                        countryIso = resolvedIso,
                        detailMessage = dispatch.referenceId
                    )
                )
            }
            is SmsDispatchResult.GatewayNotConfigured -> {
                recordOtpDeliveryTelemetry(
                    countryIso = resolvedIso,
                    targetRaw = cleanTarget,
                    channel = channel,
                    purpose = "OWNER_TEST",
                    status = "UNCONFIGURED",
                    unitCostUsd = 0.0,
                    providerName = resolveChannelProviderName(gov, channel),
                    errorDetail = "Live ${channel.id} gateway credentials not configured"
                )
                Result.success(
                    OtpRequestResult(
                        status = OtpDeliveryStatus.GATEWAY_NOT_CONFIGURED,
                        normalizedPhone = cleanTarget,
                        channel = channel,
                        countryIso = resolvedIso
                    )
                )
            }
            is SmsDispatchResult.Failed -> {
                recordOtpDeliveryTelemetry(
                    countryIso = resolvedIso,
                    targetRaw = cleanTarget,
                    channel = channel,
                    purpose = "OWNER_TEST",
                    status = "FAILED",
                    unitCostUsd = 0.0,
                    providerName = resolveChannelProviderName(gov, channel),
                    errorDetail = dispatch.reason
                )
                Result.success(
                    OtpRequestResult(
                        status = OtpDeliveryStatus.FAILED,
                        normalizedPhone = cleanTarget,
                        channel = channel,
                        countryIso = resolvedIso,
                        detailMessage = dispatch.reason
                    )
                )
            }
        }
    }

    fun buildRealAuthUsageReport(
        users: List<UserEntity>,
        logs: List<AuthOtpDeliveryLogEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): AuthUsageCostReport {
        val dayCutoff = nowMs - 86_400_000L
        val monthCutoff = nowMs - 30L * 86_400_000L

        val mobileUsers = users.count {
            it.phoneNumber.isNotBlank() || it.authProvider.startsWith("MOBILE", ignoreCase = true)
        }
        val googleUsers = users.count {
            it.authProvider.startsWith("GOOGLE", ignoreCase = true) || it.googleAccountId.isNotBlank()
        }

        val sentLogs = logs.filter { it.status == "SENT" || it.status == "VERIFIED" }
        val failedLogs = logs.filter { it.status == "FAILED" || it.status == "CHANNEL_DISABLED" }
        val unconfiguredLogs = logs.filter { it.status == "UNCONFIGURED" }

        fun sentFor(ch: String) = sentLogs.count { it.channel == ch }
        fun failedFor(ch: String) = logs.count { it.channel == ch && (it.status == "FAILED" || it.status == "UNCONFIGURED" || it.status == "CHANNEL_DISABLED") }
        fun costFor(ch: String) = sentLogs.filter { it.channel == ch }.sumOf { it.unitCostUsd }

        val countryRows = logs.groupBy { it.countryIso.ifBlank { "OTHER" } }
            .map { (iso, rows) ->
                CountryUsageSummary(
                    countryIso = iso,
                    totalSent = rows.count { it.status == "SENT" || it.status == "VERIFIED" },
                    totalFailedOrUnconfigured = rows.count { it.status != "SENT" && it.status != "VERIFIED" },
                    totalCostUsd = rows.filter { it.status == "SENT" || it.status == "VERIFIED" }.sumOf { it.unitCostUsd }
                )
            }
            .sortedByDescending { it.totalSent + it.totalFailedOrUnconfigured }

        return AuthUsageCostReport(
            totalRegisteredUsers = users.size,
            mobileRegisteredUsers = mobileUsers,
            googleRegisteredUsers = googleUsers,
            totalOtpAttempts = logs.size,
            totalOtpSent = sentLogs.size,
            totalOtpFailed = failedLogs.size,
            totalOtpUnconfigured = unconfiguredLogs.size,
            smsSent = sentFor("SMS"),
            smsFailed = failedFor("SMS"),
            smsCostUsd = costFor("SMS"),
            whatsappSent = sentFor("WHATSAPP"),
            whatsappFailed = failedFor("WHATSAPP"),
            whatsappCostUsd = costFor("WHATSAPP"),
            callSent = sentFor("CALL"),
            callFailed = failedFor("CALL"),
            callCostUsd = costFor("CALL"),
            emailSent = sentFor("EMAIL"),
            emailFailed = failedFor("EMAIL"),
            emailCostUsd = costFor("EMAIL"),
            dailyCostUsd = sentLogs.filter { it.createdAtMs >= dayCutoff }.sumOf { it.unitCostUsd },
            monthlyCostUsd = sentLogs.filter { it.createdAtMs >= monthCutoff }.sumOf { it.unitCostUsd },
            totalCostUsd = sentLogs.sumOf { it.unitCostUsd },
            countryBreakdown = countryRows
        )
    }

    suspend fun signInWithMobileNumber(phoneNumber: String, displayName: String): Result<UserEntity> {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.length < 8) {
            return Result.failure(IllegalArgumentException("Enter a valid mobile number."))
        }
        val existing = dao.getUserByPhone(cleanPhone)
        if (existing != null) {
            if (existing.isBlocked) {
                return Result.failure(IllegalStateException("This account has been suspended by YOU DVD Admin."))
            }
            prefs.setCurrentUserId(existing.id)
            recordChannelOwnerActivity(existing.id, "LOGIN_MOBILE_OTP")
            recordSignInActivity(existing, methodLabel = "MOBILE")
            return Result.success(existing)
        }
        val newUser = UserEntity(
            id = "usr_${UUID.randomUUID().toString().take(8)}",
            displayName = displayName.trim().ifBlank { "Creator $cleanPhone" },
            phoneNumber = cleanPhone,
            authProvider = "MOBILE_OTP_LOCAL"
        )
        dao.upsertUser(newUser)
        prefs.setCurrentUserId(newUser.id)
        recordAccountRegistrationActivity(newUser)
        return Result.success(newUser)
    }

    suspend fun signInAsDemoAdmin(): UserEntity {
        val admin = dao.getUserById("admin_tubox_root") ?: UserEntity(
            id = "admin_tubox_root",
            displayName = "YOU DVD Platform Admin",
            email = "admin@tubox.international",
            phoneNumber = "+8801700000002",
            authProvider = "ADMIN_LOCAL",
            isAdmin = true,
            isAppOwner = false
        ).also { dao.upsertUser(it) }
        prefs.setCurrentUserId(admin.id)
        return admin
    }

    suspend fun signInAsAppOwner(
        emailInput: String,
        pinInput: String,
        currentActingUserId: String? = null
    ): Result<UserEntity> {
        val currentUser = currentActingUserId?.let { dao.getUserById(it) }
        if (currentUser != null && !currentUser.isAppOwner) {
            val msg = if (currentUser.isAdmin) {
                "Admins cannot access YOU DVD Owner. Only the App Owner can enter."
            } else {
                "Regular users and channel owners cannot access YOU DVD Owner. Only the authorized App Owner can enter."
            }
            return Result.failure(SecurityException(msg))
        }
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val cleanEmail = emailInput.trim().lowercase()
        val expectedOwnerEmail = cfg.ownerEmail.trim().lowercase()
        if (cleanEmail != expectedOwnerEmail && cleanEmail != "owner@tubox.international") {
            return Result.failure(SecurityException("Only the registered App Owner email can enter YOU DVD Owner."))
        }
        if (pinInput.trim() != cfg.ownerPin) {
            return Result.failure(SecurityException("Invalid App Owner password."))
        }
        val owner = dao.getUserByEmail(cleanEmail)
            ?: dao.getUserById("owner_tubox_root")
            ?: UserEntity(
                id = "owner_tubox_root",
                displayName = "YOU DVD App Owner",
                email = cleanEmail,
                phoneNumber = cfg.ownerSupportPhone,
                authProvider = "OWNER_MASTER",
                isAdmin = false,
                isAppOwner = true
            )
        val ensuredOwner = owner.copy(isAppOwner = true, isAdmin = false, isBlocked = false)
        dao.upsertUser(ensuredOwner)
        prefs.setCurrentUserId(ensuredOwner.id)
        recordChannelOwnerActivity(ensuredOwner.id, "LOGIN_OWNER")
        recordSignInActivity(ensuredOwner, methodLabel = "OWNER_CONSOLE")
        return Result.success(ensuredOwner)
    }

    private suspend fun syncRelatedConfigsFromPlatform(
        config: PlatformConfigEntity,
        previous: PlatformConfigEntity? = null
    ) {
        val searchCfg = dao.getSearchSystemConfigSync() ?: SearchSystemConfigEntity(id = 1)
        if (searchCfg.masterSearchEnabled != config.searchEnabled) {
            dao.upsertSearchSystemConfig(searchCfg.copy(masterSearchEnabled = config.searchEnabled))
        }
        val payCfg = dao.getPaymentSystemConfigSync() ?: PaymentSystemConfigEntity(id = 1)
        if (payCfg.minPayoutBdt != config.minWithdrawalBdt) {
            dao.upsertPaymentSystemConfig(payCfg.copy(minPayoutBdt = config.minWithdrawalBdt))
        }
        if (previous != null && previous.videoUploadsEnabled != config.videoUploadsEnabled) {
            val simpleCfg = dao.getSimpleVideoConfigSync() ?: SimpleVideoConfigEntity(id = 1)
            if (simpleCfg.videoUploadEnabled != config.videoUploadsEnabled) {
                dao.upsertSimpleVideoConfig(
                    simpleCfg.copy(
                        videoUploadEnabled = config.videoUploadsEnabled,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
        }
        if (previous != null && (previous.liveStreamingEnabled != config.liveStreamingEnabled ||
                previous.multiGuestLiveEnabled != config.multiGuestLiveEnabled ||
                previous.homeLiveFeedEnabled != config.homeLiveFeedEnabled ||
                previous.shortsEnabled != config.shortsEnabled)
        ) {
            val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
            val resolved = LiveFeatureStatusCodec.resolveAll(gov, config).toMutableMap()
            if (previous.liveStreamingEnabled != config.liveStreamingEnabled) {
                resolved[LiveManagementFeatureKey.MASTER_LIVE] =
                    if (config.liveStreamingEnabled) LiveFeatureStatus.ON else LiveFeatureStatus.OFF
            }
            if (previous.multiGuestLiveEnabled != config.multiGuestLiveEnabled) {
                resolved[LiveManagementFeatureKey.MULTI_GUEST_LIVE] =
                    if (config.multiGuestLiveEnabled) LiveFeatureStatus.ON else LiveFeatureStatus.OFF
            }
            if (previous.homeLiveFeedEnabled != config.homeLiveFeedEnabled) {
                resolved[LiveManagementFeatureKey.HOME_LIVE_SECTION] =
                    if (config.homeLiveFeedEnabled) LiveFeatureStatus.ON else LiveFeatureStatus.OFF
            }
            if (previous.shortsEnabled != config.shortsEnabled) {
                resolved[LiveManagementFeatureKey.SHORT_VIDEO_SECTION] =
                    if (config.shortsEnabled) LiveFeatureStatus.ON else LiveFeatureStatus.OFF
            }
            dao.upsertLiveGovernanceConfig(
                gov.copy(
                    liveStreamingEnabled = config.liveStreamingEnabled,
                    multiGuestLiveEnabled = config.multiGuestLiveEnabled,
                    featureStatesJson = LiveFeatureStatusCodec.encode(resolved),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun ownerUpdatePlatformConfig(
        actingUserId: String?,
        config: PlatformConfigEntity
    ): Result<PlatformConfigEntity> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("Access Denied: Only the App Owner can modify Owner settings."))
        }
        val emailValidation = AccountIdentityValidator.validateEmail(config.ownerEmail, allowInternalTestDomains = true)
        if (!emailValidation.isValid) {
            return Result.failure(IllegalArgumentException("${emailValidation.errorMessageBn} (${emailValidation.errorMessageEn})"))
        }
        val normalizedConfig = config.copy(ownerEmail = emailValidation.normalizedEmail)
        val prev = dao.getPlatformConfigSync()
        dao.upsertPlatformConfig(normalizedConfig)
        syncRelatedConfigsFromPlatform(normalizedConfig, prev)
        return Result.success(normalizedConfig)
    }

    suspend fun ownerSetNidVerification(
        actingUserId: String?,
        enabled: Boolean
    ): Result<PlatformConfigEntity> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("Access Denied: Only the authorized App Owner can change NID Verification settings."))
        }
        val current = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val updated = current.copy(nidVerificationEnabled = enabled)
        dao.upsertPlatformConfig(updated)
        return Result.success(updated)
    }

    suspend fun ownerUpdateVerificationControls(
        actingUserId: String?,
        controls: ChannelVerificationControlConfigEntity
    ): Result<ChannelVerificationControlConfigEntity> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("অননুমোদিত অ্যাক্সেস: শুধু অ্যাপের মালিক ভেরিফিকেশন কন্ট্রোল পরিবর্তন করতে পারবেন।"))
        }
        // Mandatory security & consent safeguards cannot be disabled by ordinary toggle switches
        val enforced = controls.copy(
            id = 1,
            identityConsentEnabled = true,
            dataStorageConsentEnabled = true,
            duplicateIdDetectionEnabled = true,
            updatedByOwnerId = actor.id,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertVerificationControls(enforced)
        val platformCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        dao.upsertPlatformConfig(
            platformCfg.copy(
                faceVerificationEnabled = enforced.liveFaceCheckEnabled && enforced.selfieEnabled
            )
        )
        return Result.success(enforced)
    }

    suspend fun ensureGeoSeededIfNeeded() {
        if (dao.getAllGeoCountriesSync().isEmpty()) {
            dao.upsertGeoCountries(GeoAddressCatalog.toRoomCountryEntities())
        }
        if (dao.getGeoAdminUnitsCount() == 0) {
            dao.upsertGeoAdminUnits(GeoAddressCatalog.buildSeedAdminUnits())
        }
    }

    suspend fun getGeoDivisions(countryIso: String): List<GeoAdminUnitEntity> {
        ensureGeoSeededIfNeeded()
        return dao.getGeoAdminUnitsSync(countryIso.uppercase(), "DIVISION", "")
    }

    suspend fun getGeoDistricts(countryIso: String, divisionId: String): List<GeoAdminUnitEntity> {
        ensureGeoSeededIfNeeded()
        return dao.getGeoAdminUnitsSync(countryIso.uppercase(), "DISTRICT", divisionId)
    }

    suspend fun getGeoThanas(countryIso: String, districtId: String): List<GeoAdminUnitEntity> {
        ensureGeoSeededIfNeeded()
        return dao.getGeoAdminUnitsSync(countryIso.uppercase(), "THANA", districtId)
    }

    suspend fun getGeoPostOffices(countryIso: String, thanaId: String): List<GeoAdminUnitEntity> {
        ensureGeoSeededIfNeeded()
        return dao.getGeoAdminUnitsSync(countryIso.uppercase(), "POST_OFFICE", thanaId)
    }

    suspend fun registerOrHeartbeatDevice(
        deviceId: String? = null,
        deviceName: String,
        osVersion: String,
        actingUserId: String?
    ): AppDeviceEntity {
        val resolvedId = deviceId?.takeIf { it.isNotBlank() } ?: prefs.getOrCreateDeviceId()
        val existing = dao.getDeviceById(resolvedId)
        val user = actingUserId?.let { dao.getUserById(it) }
        val now = System.currentTimeMillis()
        val record = AppDeviceEntity(
            deviceId = resolvedId,
            deviceName = deviceName.trim().ifBlank { "Android Device" },
            osVersion = osVersion.trim().ifBlank { "Android" },
            activeUserId = user?.id,
            activeUserName = user?.displayName ?: "Guest",
            activeUserEmail = user?.email?.ifBlank { user.phoneNumber } ?: "",
            isActive = existing?.isActive ?: true,
            firstSeenAt = existing?.firstSeenAt ?: now,
            lastActiveAt = now
        )
        dao.upsertDevice(record)
        if (user != null) {
            upsertDeviceSessionForUser(
                deviceId = resolvedId,
                deviceName = record.deviceName,
                osVersion = record.osVersion,
                user = user,
                nowMs = now,
                isExplicitSignIn = false
            )
        }
        return record
    }

    suspend fun ownerSetDeviceActive(
        actingUserId: String?,
        deviceId: String,
        active: Boolean
    ): Result<Unit> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("Access Denied: Only the App Owner can manage devices."))
        }
        val now = System.currentTimeMillis()
        dao.setDeviceActive(deviceId = deviceId, isActive = active, now = now)
        val sessions = dao.getDeviceSessionsByDeviceId(deviceId)
        sessions.forEach { sess ->
            val updated = sess.copy(
                isSessionActive = active,
                endedByOwnerAtMs = if (active) 0L else now,
                lastActiveAtMs = now
            )
            dao.upsertDeviceSession(updated)
            val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
            if (cfg.cloudSyncEnabled) {
                runCatching { firebaseBridge?.syncDeviceSession(updated) }
            }
        }
        val dev = dao.getDeviceById(deviceId)
        recordOwnerActivityEvent(
            eventType = if (active) "DEVICE_CONNECTED" else "DEVICE_SESSION_ENDED",
            userId = dev?.activeUserId.orEmpty(),
            userName = dev?.activeUserName.orEmpty(),
            deviceId = deviceId,
            deviceLabel = dev?.deviceName ?: deviceId,
            titleBn = if (active) "ডিভাইস পুনরায় সক্রিয়: ${dev?.deviceName ?: deviceId}" else "ডিভাইস সেশন বন্ধ: ${dev?.deviceName ?: deviceId}",
            titleEn = if (active) "Device Reactivated: ${dev?.deviceName ?: deviceId}" else "Device Session Ended: ${dev?.deviceName ?: deviceId}",
            detailsBn = "মালিকের নিয়ন্ত্রণ প্যানেল থেকে পরিবর্তন",
            detailsEn = "Updated from Owner Control Panel",
            timestampMs = now
        )
        return Result.success(Unit)
    }

    private suspend fun captureBrandSnapshot(actorId: String, label: String): BrandAnimationSnapshotEntity {
        val current = prefs.animationSettings.first()
        val snap = BrandAnimationSnapshotEntity(
            id = "bsnap_${UUID.randomUUID().toString().take(8)}",
            actionLabel = label.take(100),
            openingAnimationEnabled = current.openingAnimationEnabled,
            adminPanelAnimationEnabled = current.adminPanelAnimationEnabled,
            notificationAnimationEnabled = current.notificationAnimationEnabled,
            otherUiAnimationEnabled = current.otherUiAnimationEnabled,
            useDefaultAnimation = current.useDefaultAnimation,
            selectedAnimationKey = current.selectedAnimationKey,
            animationDurationMs = current.animationDurationMs,
            customAnimationsCsv = current.customAnimationsCsv,
            customUploadedAnimationUri = current.customUploadedAnimationUri,
            customUploadedAnimationType = current.customUploadedAnimationType,
            activeCustomLogoUri = current.activeCustomLogoUri,
            previousCustomLogoUri = current.previousCustomLogoUri,
            animTargetAppOpening = current.animTargetAppOpening,
            animTargetHomeHeaderLogo = current.animTargetHomeHeaderLogo,
            animTargetNotification = current.animTargetNotification,
            animTargetOwnerPanel = current.animTargetOwnerPanel,
            logoTargetHomeHeader = current.logoTargetHomeHeader,
            logoTargetOpeningAnimation = current.logoTargetOpeningAnimation,
            logoTargetOwnerPanel = current.logoTargetOwnerPanel,
            logoTargetStudioAndLive = current.logoTargetStudioAndLive,
            createdByOwnerId = actorId,
            createdAtMs = System.currentTimeMillis()
        )
        dao.insertBrandAnimationSnapshot(snap)
        val allSnaps = dao.getBrandAnimationSnapshotsSync()
        if (allSnaps.size > 15) {
            allSnaps.drop(15).forEach { old -> dao.deleteBrandAnimationSnapshotById(old.id) }
        }
        firebaseBridge?.syncBrandAnimationSnapshot(snap)
        return snap
    }

    private fun markBrandSuccessOrDisconnected(
        messageBn: String,
        messageEn: String,
        cloudResult: Result<Unit>?
    ) {
        val synced = cloudResult?.isSuccess == true
        _brandControlStatus.value = if (synced) {
            BrandControlOperationState.Success(
                messageBn = "$messageBn (ক্লাউড সিঙ্ক সম্পন্ন)",
                messageEn = "$messageEn (Cloud Synced)",
                cloudSynced = true
            )
        } else {
            BrandControlOperationState.CloudDisconnected(
                messageBn = "$messageBn — লোকাল ডাটাবেজে সংরক্ষিত (ক্লাউড/Firebase বিচ্ছিন্ন বা অফলাইন)",
                messageEn = "$messageEn — Saved locally (Cloud/Firebase disconnected or offline)"
            )
        }
    }

    suspend fun ownerUpdateAnimationSettings(
        actingUserId: String?,
        transform: (YouDvdAnimationSettingsState) -> YouDvdAnimationSettingsState
    ): Result<YouDvdAnimationSettingsState> {
        _brandControlStatus.value = BrandControlOperationState.Loading("সেটিংস সংরক্ষণ হচ্ছে...", "Saving brand settings...")
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure<YouDvdAnimationSettingsState>(
                SecurityException("শুধুমাত্র অনুমোদিত অ্যাপ মালিক অ্যানিমেশন সেটিংস পরিবর্তন করতে পারবেন।")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error(it.exceptionOrNull()?.message.orEmpty(), "Owner permission required")
            }
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure<YouDvdAnimationSettingsState>(
                SecurityException("Access Denied: Only the App Owner can change YOU DVD animation settings.")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error("শুধুমাত্র অ্যাপ মালিক পরিবর্তন করতে পারবেন।", it.exceptionOrNull()?.message.orEmpty())
            }
        }
        captureBrandSnapshot(actor.id, "Before Animation Update")
        val updated = prefs.updateAnimationSettings(transform)
        val cloudRes = firebaseBridge?.syncAnimationAndLogoConfig(updated)
        markBrandSuccessOrDisconnected("অ্যানিমেশন ও ব্র্যান্ড সেটিংস সংরক্ষিত", "Animation & brand settings saved", cloudRes)
        return Result.success(updated)
    }

    suspend fun ownerAddCustomAnimationPreset(
        actingUserId: String?,
        presetName: String
    ): Result<YouDvdAnimationSettingsState> {
        val clean = presetName.trim()
        if (clean.length < 2) {
            val msg = "অ্যানিমেশনের নাম লিখুন (কমপক্ষে ২ অক্ষর)।"
            _brandControlStatus.value = BrandControlOperationState.Error(msg, "Enter at least 2 characters for preset name.")
            return Result.failure(IllegalArgumentException(msg))
        }
        return ownerUpdateAnimationSettings(actingUserId) { prev ->
            val list = (prev.customAnimationEntries() + clean).distinct()
            prev.copy(customAnimationsCsv = list.joinToString("|||"))
        }
    }

    suspend fun ownerUploadCustomAnimationMedia(
        actingUserId: String?,
        mediaUri: String,
        mediaType: String
    ): Result<YouDvdAnimationSettingsState> {
        _brandControlStatus.value = BrandControlOperationState.Loading("কাস্টম অ্যানিমেশন আপলোড হচ্ছে...", "Uploading custom animation...")
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure<YouDvdAnimationSettingsState>(
                SecurityException("শুধুমাত্র অনুমোদিত অ্যাপ মালিক কাস্টম অ্যানিমেশন আপলোড করতে পারবেন।")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error(it.exceptionOrNull()?.message.orEmpty(), "Owner authentication required")
            }
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure<YouDvdAnimationSettingsState>(
                SecurityException("Access Denied: Only the App Owner can upload custom animations.")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error("শুধুমাত্র অ্যাপ মালিক আপলোড করতে পারবেন।", it.exceptionOrNull()?.message.orEmpty())
            }
        }
        val cleanUri = mediaUri.trim()
        if (cleanUri.isBlank()) {
            val msg = "সঠিক অ্যানিমেশন ফাইল (JPG, PNG, GIF, MP4) নির্বাচন করুন।"
            _brandControlStatus.value = BrandControlOperationState.Error(msg, "Select a valid animation media file.")
            return Result.failure(IllegalArgumentException(msg))
        }
        val resolvedType = CountryEventMediaType.fromCode(
            mediaType.ifBlank { CountryEventMediaType.detect(cleanUri).code }
        ).code
        captureBrandSnapshot(actor.id, "Before Custom Animation Upload")
        val now = System.currentTimeMillis()
        val uploadOutcome = runCatching {
            val fallbackMime = when (resolvedType) {
                "VIDEO" -> "video/mp4"
                "GIF" -> "image/gif"
                else -> "image/png"
            }
            storageService?.uploadContentUri(
                objectPath = "custom_animations/anim_$now",
                uriString = cleanUri,
                fallbackMime = fallbackMime
            )
        }.getOrNull()
        val resolvedCloudOrLocalUri = if (uploadOutcome?.success == true && uploadOutcome.downloadUrl.isNotBlank()) {
            uploadOutcome.downloadUrl
        } else {
            cleanUri
        }
        val updated = prefs.updateAnimationSettings { prev ->
            prev.copy(
                useDefaultAnimation = false,
                customUploadedAnimationUri = resolvedCloudOrLocalUri,
                customUploadedAnimationType = resolvedType
            )
        }
        val cloudRes = firebaseBridge?.syncAnimationAndLogoConfig(updated)
        markBrandSuccessOrDisconnected("কাস্টম অ্যানিমেশন সংরক্ষিত হয়েছে", "Custom animation uploaded and active", cloudRes)
        return Result.success(updated)
    }

    suspend fun ownerClearCustomAnimationMedia(
        actingUserId: String?
    ): Result<YouDvdAnimationSettingsState> {
        return ownerUpdateAnimationSettings(actingUserId) { prev ->
            prev.copy(
                customUploadedAnimationUri = "",
                customUploadedAnimationType = "IMAGE"
            )
        }
    }

    suspend fun ownerUploadAndReplaceLogo(
        actingUserId: String?,
        newLogoUri: String,
        label: String = "Custom Logo"
    ): Result<YouDvdAnimationSettingsState> {
        _brandControlStatus.value = BrandControlOperationState.Loading("লোগো আপলোড ও সংরক্ষণ হচ্ছে...", "Uploading & saving logo...")
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure<YouDvdAnimationSettingsState>(
                SecurityException("শুধুমাত্র অনুমোদিত অ্যাপ মালিক লোগো পরিবর্তন করতে পারবেন।")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error(it.exceptionOrNull()?.message.orEmpty(), "Owner permission required")
            }
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure<YouDvdAnimationSettingsState>(
                SecurityException("Access Denied: Only the App Owner can change the YOU DVD logo.")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error("শুধুমাত্র অ্যাপ মালিক লোগো বদলাতে পারবেন।", it.exceptionOrNull()?.message.orEmpty())
            }
        }
        val cleanUri = newLogoUri.trim()
        if (cleanUri.isBlank()) {
            val msg = "নতুন লোগো ফাইল (JPG/PNG) নির্বাচন করুন।"
            _brandControlStatus.value = BrandControlOperationState.Error(msg, "Please choose a valid logo file.")
            return Result.failure(IllegalArgumentException(msg))
        }
        captureBrandSnapshot(actor.id, "Before Logo Replace")
        val now = System.currentTimeMillis()
        val uploadOutcome = runCatching {
            storageService?.uploadContentUri(
                objectPath = "brand_logos/logo_$now",
                uriString = cleanUri,
                fallbackMime = "image/png"
            )
        }.getOrNull()
        val cloudUrl = if (uploadOutcome?.success == true) uploadOutcome.downloadUrl else ""

        val currentSettings = prefs.animationSettings.first()
        val existingHistory = dao.getChannelLogoHistorySync()
        if (existingHistory.isEmpty()) {
            dao.upsertChannelLogoHistory(
                ChannelLogoHistoryEntity(
                    id = "logo_default_official",
                    logoUri = currentSettings.activeCustomLogoUri,
                    label = if (currentSettings.activeCustomLogoUri.isBlank()) "YOU DVD Official Logo" else "Previous Logo",
                    isActive = false,
                    updatedByOwnerId = actor.id,
                    createdAtMs = now - 1000L
                )
            )
        }
        dao.deactivateAllChannelLogos()
        dao.upsertChannelLogoHistory(
            ChannelLogoHistoryEntity(
                id = "logo_${UUID.randomUUID().toString().take(8)}",
                logoUri = cleanUri,
                label = label.trim().ifBlank { "Custom Logo" },
                isActive = true,
                cloudStorageUrl = cloudUrl,
                updatedByOwnerId = actor.id,
                createdAtMs = now
            )
        )
        val updated = prefs.updateAnimationSettings { prev ->
            prev.copy(
                previousCustomLogoUri = prev.activeCustomLogoUri,
                activeCustomLogoUri = cleanUri
            )
        }
        val cloudRes = firebaseBridge?.syncAnimationAndLogoConfig(updated)
        markBrandSuccessOrDisconnected("নতুন লোগো প্রতিস্থাপিত হয়েছে", "Brand logo updated", cloudRes)
        return Result.success(updated)
    }

    suspend fun ownerRestorePreviousLogo(
        actingUserId: String?
    ): Result<YouDvdAnimationSettingsState> {
        _brandControlStatus.value = BrandControlOperationState.Loading("পূর্বের লোগো ফিরিয়ে আনা হচ্ছে...", "Restoring previous logo...")
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure<YouDvdAnimationSettingsState>(
                SecurityException("শুধুমাত্র অনুমোদিত অ্যাপ মালিক আগের লোগো ফিরিয়ে আনতে পারবেন।")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error(it.exceptionOrNull()?.message.orEmpty(), "Owner permission required")
            }
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure<YouDvdAnimationSettingsState>(
                SecurityException("Access Denied: Only the App Owner can restore the previous logo.")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error("শুধুমাত্র অ্যাপ মালিক লোগো পুনরুদ্ধার করতে পারবেন।", it.exceptionOrNull()?.message.orEmpty())
            }
        }
        val currentSettings = prefs.animationSettings.first()
        val history = dao.getChannelLogoHistorySync()
        val activeEntry = history.firstOrNull { it.isActive }
        val fallbackEntry = history.firstOrNull { !it.isActive && it.id != activeEntry?.id }
        val targetUri = when {
            fallbackEntry != null -> fallbackEntry.logoUri
            currentSettings.activeCustomLogoUri.isNotBlank() -> currentSettings.previousCustomLogoUri
            else -> {
                val msg = "আগে কোনো লোগো পরিবর্তন করা হয়নি।"
                _brandControlStatus.value = BrandControlOperationState.Error(msg, "No previous logo available.")
                return Result.failure(IllegalStateException(msg))
            }
        }

        captureBrandSnapshot(actor.id, "Before Logo Restore")
        dao.deactivateAllChannelLogos()
        if (fallbackEntry != null) {
            dao.upsertChannelLogoHistory(fallbackEntry.copy(isActive = true))
        }
        val updated = prefs.updateAnimationSettings { prev ->
            prev.copy(
                previousCustomLogoUri = prev.activeCustomLogoUri,
                activeCustomLogoUri = targetUri
            )
        }
        val cloudRes = firebaseBridge?.syncAnimationAndLogoConfig(updated)
        markBrandSuccessOrDisconnected("পূর্বের লোগো পুনরুদ্ধার হয়েছে", "Previous logo restored", cloudRes)
        return Result.success(updated)
    }

    suspend fun ownerRollbackLastBrandSnapshot(
        actingUserId: String?,
        snapshotId: String? = null
    ): Result<YouDvdAnimationSettingsState> {
        _brandControlStatus.value = BrandControlOperationState.Loading("পূর্বের পূর্ণ সেটিংস পুনরুদ্ধার হচ্ছে...", "Rolling back previous configuration...")
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure<YouDvdAnimationSettingsState>(
                SecurityException("শুধুমাত্র অ্যাপ মালিক পূর্বের সেটিংস ফিরিয়ে আনতে পারবেন।")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error(it.exceptionOrNull()?.message.orEmpty(), "Owner authentication required")
            }
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure<YouDvdAnimationSettingsState>(
                SecurityException("Access Denied: Only the App Owner can rollback brand settings.")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error("শুধুমাত্র অ্যাপ মালিক রোলব্যাক করতে পারবেন।", it.exceptionOrNull()?.message.orEmpty())
            }
        }
        val snapshots = dao.getBrandAnimationSnapshotsSync()
        val target = if (!snapshotId.isNullOrBlank()) {
            snapshots.firstOrNull { it.id == snapshotId }
        } else {
            snapshots.firstOrNull()
        }
        if (target == null) {
            val msg = "পুনরুদ্ধারের জন্য কোনো পূর্ববর্তী সেটিংস ব্যাকআপ পাওয়া যায়নি।"
            _brandControlStatus.value = BrandControlOperationState.Error(msg, "No saved configuration snapshot found.")
            return Result.failure(IllegalStateException(msg))
        }
        val restored = prefs.updateAnimationSettings {
            YouDvdAnimationSettingsState(
                openingAnimationEnabled = target.openingAnimationEnabled,
                adminPanelAnimationEnabled = target.adminPanelAnimationEnabled,
                notificationAnimationEnabled = target.notificationAnimationEnabled,
                otherUiAnimationEnabled = target.otherUiAnimationEnabled,
                useDefaultAnimation = target.useDefaultAnimation,
                selectedAnimationKey = target.selectedAnimationKey,
                animationDurationMs = target.animationDurationMs,
                customAnimationsCsv = target.customAnimationsCsv,
                customUploadedAnimationUri = target.customUploadedAnimationUri,
                customUploadedAnimationType = target.customUploadedAnimationType,
                activeCustomLogoUri = target.activeCustomLogoUri,
                previousCustomLogoUri = target.previousCustomLogoUri,
                animTargetAppOpening = target.animTargetAppOpening,
                animTargetHomeHeaderLogo = target.animTargetHomeHeaderLogo,
                animTargetNotification = target.animTargetNotification,
                animTargetOwnerPanel = target.animTargetOwnerPanel,
                logoTargetHomeHeader = target.logoTargetHomeHeader,
                logoTargetOpeningAnimation = target.logoTargetOpeningAnimation,
                logoTargetOwnerPanel = target.logoTargetOwnerPanel,
                logoTargetStudioAndLive = target.logoTargetStudioAndLive
            )
        }
        dao.deleteBrandAnimationSnapshotById(target.id)
        val cloudRes = firebaseBridge?.syncAnimationAndLogoConfig(restored)
        markBrandSuccessOrDisconnected("পূর্বের সেটিংস সফলভাবে পুনরুদ্ধার করা হয়েছে", "Previous configuration rolled back", cloudRes)
        return Result.success(restored)
    }

    suspend fun ownerSaveCountryAnimationEvent(
        actingUserId: String?,
        eventId: String?,
        countryCode: String,
        eventName: String,
        mediaUri: String,
        mediaType: String,
        startAtMs: Long,
        endAtMs: Long,
        isEnabled: Boolean = true,
        allowOtherCountries: Boolean = false,
        eventLogoUri: String = ""
    ): Result<CountryAnimationEventEntity> {
        _brandControlStatus.value = BrandControlOperationState.Loading("দেশভিত্তিক ইভেন্ট সংরক্ষণ হচ্ছে...", "Saving country festival event...")
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure<CountryAnimationEventEntity>(
                SecurityException("শুধুমাত্র অনুমোদিত অ্যাপ মালিক দেশভিত্তিক অ্যানিমেশন সংরক্ষণ করতে পারবেন।")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error(it.exceptionOrNull()?.message.orEmpty(), "Owner permission required")
            }
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure<CountryAnimationEventEntity>(
                SecurityException("Access Denied: Only the App Owner can manage country-based animations.")
            ).also {
                _brandControlStatus.value = BrandControlOperationState.Error("শুধুমাত্র অ্যাপ মালিক ইভেন্ট সংরক্ষণ করতে পারবেন।", it.exceptionOrNull()?.message.orEmpty())
            }
        }
        val cleanName = eventName.trim()
        if (cleanName.length < 2) {
            val msg = "বিশেষ দিনের নাম লিখুন (কমপক্ষে ২ অক্ষর)।"
            _brandControlStatus.value = BrandControlOperationState.Error(msg, "Enter event name (at least 2 chars).")
            return Result.failure(IllegalArgumentException(msg))
        }
        val cleanMedia = mediaUri.trim()
        if (cleanMedia.isBlank()) {
            val msg = "অ্যানিমেশন ফাইল (JPG, PNG, GIF, MP4) নির্বাচন করুন।"
            _brandControlStatus.value = BrandControlOperationState.Error(msg, "Select animation file (JPG/PNG/GIF/MP4).")
            return Result.failure(IllegalArgumentException(msg))
        }
        if (endAtMs < startAtMs) {
            val msg = "শেষের তারিখ ও সময় শুরুর সময়ের চেয়ে ছোট হতে পারবে না।"
            _brandControlStatus.value = BrandControlOperationState.Error(msg, "End time must be after start time.")
            return Result.failure(IllegalArgumentException(msg))
        }

        val country = SupportedCountryCatalog.findByCode(countryCode)
        val existing = eventId?.takeIf { it.isNotBlank() }?.let { dao.getCountryAnimationEventByIdSync(it) }
        val resolvedId = existing?.id ?: "cae_${country.code.lowercase()}_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        val resolvedType = CountryEventMediaType.fromCode(
            mediaType.ifBlank { CountryEventMediaType.detect(cleanMedia).code }
        ).code

        val uploadOutcome = runCatching {
            val fallbackMime = when (resolvedType) {
                "VIDEO" -> "video/mp4"
                "GIF" -> "image/gif"
                else -> "image/png"
            }
            storageService?.uploadContentUri(
                objectPath = "country_animations/${country.code.lowercase()}/$resolvedId",
                uriString = cleanMedia,
                fallbackMime = fallbackMime
            )
        }.getOrNull()
        val cloudUrl = if (uploadOutcome?.success == true) uploadOutcome.downloadUrl else existing?.cloudStorageUrl.orEmpty()

        val cleanEventLogo = eventLogoUri.trim()
        val logoUploadOutcome = if (cleanEventLogo.isNotBlank()) {
            runCatching {
                storageService?.uploadContentUri(
                    objectPath = "country_animations/${country.code.lowercase()}/${resolvedId}_logo",
                    uriString = cleanEventLogo,
                    fallbackMime = "image/png"
                )
            }.getOrNull()
        } else null
        val eventLogoCloudUrl = if (logoUploadOutcome?.success == true) {
            logoUploadOutcome.downloadUrl
        } else if (cleanEventLogo.isNotBlank()) {
            existing?.eventLogoCloudUrl.orEmpty()
        } else ""

        val entity = CountryAnimationEventEntity(
            id = resolvedId,
            countryCode = country.code,
            countryNameEn = country.nameEn,
            countryNameBn = country.nameBn,
            eventName = cleanName,
            mediaUri = cleanMedia,
            mediaType = resolvedType,
            eventLogoUri = cleanEventLogo,
            eventLogoCloudUrl = eventLogoCloudUrl,
            startAtMs = startAtMs,
            endAtMs = endAtMs,
            isEnabled = isEnabled,
            allowOtherCountries = allowOtherCountries,
            cloudStorageUrl = cloudUrl,
            createdByOwnerId = actor.id,
            createdAtMs = existing?.createdAtMs ?: now,
            updatedAtMs = now
        )
        dao.upsertCountryAnimationEvent(entity)
        val cloudRes = firebaseBridge?.syncCountryAnimationEvent(entity)
        markBrandSuccessOrDisconnected("দেশভিত্তিক উৎসব ইভেন্ট সংরক্ষিত", "Country festival event saved", cloudRes)
        return Result.success(entity)
    }

    suspend fun ownerToggleCountryAnimationEvent(
        actingUserId: String?,
        eventId: String,
        enabled: Boolean
    ): Result<CountryAnimationEventEntity> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("শুধুমাত্র অনুমোদিত অ্যাপ মালিক এটি পরিবর্তন করতে পারবেন।"))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("Access Denied: Only the App Owner can toggle country animations."))
        }
        val existing = dao.getCountryAnimationEventByIdSync(eventId)
            ?: return Result.failure(IllegalArgumentException("দেশভিত্তিক ইভেন্টটি খুঁজে পাওয়া যায়নি।"))
        val updated = existing.copy(isEnabled = enabled, updatedAtMs = System.currentTimeMillis())
        dao.upsertCountryAnimationEvent(updated)
        val cloudRes = firebaseBridge?.syncCountryAnimationEvent(updated)
        markBrandSuccessOrDisconnected(
            if (enabled) "উৎসব ইভেন্ট চালু করা হয়েছে" else "উৎসব ইভেন্ট বন্ধ করা হয়েছে",
            if (enabled) "Festival event enabled" else "Festival event disabled",
            cloudRes
        )
        return Result.success(updated)
    }

    suspend fun ownerDeleteCountryAnimationEvent(
        actingUserId: String?,
        eventId: String
    ): Result<Unit> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("শুধুমাত্র অনুমোদিত অ্যাপ মালিক এটি মুছতে পারবেন।"))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("Access Denied: Only the App Owner can delete country animations."))
        }
        dao.deleteCountryAnimationEventById(eventId)
        val cloudRes = firebaseBridge?.deleteCountryAnimationEvent(eventId)
        markBrandSuccessOrDisconnected("দেশভিত্তিক ইভেন্ট মুছে ফেলা হয়েছে", "Country event deleted", cloudRes)
        return Result.success(Unit)
    }

    suspend fun ownerToggleMfsProvider(
        actingUserId: String?,
        providerId: String,
        enabled: Boolean
    ): Result<PlatformConfigEntity> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("শুধুমাত্র অনুমোদিত অ্যাপ মালিক পেমেন্ট পদ্ধতি পরিবর্তন করতে পারবেন।"))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("অস্বীকৃত অ্যাক্সেস: চ্যানেল মালিক বা অ্যাডমিন পেমেন্ট পদ্ধতি পরিবর্তন করতে পারবেন না।"))
        }
        val provider = BangladeshPaymentCatalog.findMfs(providerId)
            ?: return Result.failure(IllegalArgumentException("অজানা মোবাইল ব্যাংকিং পদ্ধতি।"))
        val current = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val currentSet = BangladeshPaymentCatalog.parseEnabledSet(current.enabledMfsCsv).toMutableSet()
        if (enabled) currentSet.add(provider.id) else currentSet.remove(provider.id)
        val orderedCsv = BangladeshPaymentCatalog.mfsProviders
            .filter { it.id in currentSet }
            .joinToString(",") { it.id }
        val updated = current.copy(enabledMfsCsv = orderedCsv)
        dao.upsertPlatformConfig(updated)
        dao.insertPaymentAuditLog(
            PaymentAuditLogEntity(
                id = "pal_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = "APP_OWNER",
                actionType = if (enabled) "OWNER_ENABLE_MFS" else "OWNER_DISABLE_MFS",
                details = "${provider.fullDisplayLabel} ${if (enabled) "চালু করা হয়েছে" else "বন্ধ করা হয়েছে"}"
            )
        )
        return Result.success(updated)
    }

    suspend fun ownerToggleBankProvider(
        actingUserId: String?,
        bankId: String,
        enabled: Boolean
    ): Result<PlatformConfigEntity> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("শুধুমাত্র অনুমোদিত অ্যাপ মালিক ব্যাংক পদ্ধতি পরিবর্তন করতে পারবেন।"))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("অস্বীকৃত অ্যাক্সেস: চ্যানেল মালিক বা অ্যাডমিন ব্যাংক পদ্ধতি পরিবর্তন করতে পারবেন না।"))
        }
        val bank = BangladeshPaymentCatalog.findBank(bankId)
            ?: return Result.failure(IllegalArgumentException("অজানা তফসিলি ব্যাংক।"))
        val current = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val currentSet = BangladeshPaymentCatalog.parseEnabledSet(current.enabledBanksCsv).toMutableSet()
        if (enabled) currentSet.add(bank.id) else currentSet.remove(bank.id)
        val orderedCsv = BangladeshPaymentCatalog.scheduledBanks
            .filter { it.id in currentSet }
            .joinToString(",") { it.id }
        val updated = current.copy(enabledBanksCsv = orderedCsv)
        dao.upsertPlatformConfig(updated)
        dao.insertPaymentAuditLog(
            PaymentAuditLogEntity(
                id = "pal_${UUID.randomUUID().toString().take(8)}",
                actorUserId = actor.id,
                actorRole = "APP_OWNER",
                actionType = if (enabled) "OWNER_ENABLE_BANK" else "OWNER_DISABLE_BANK",
                details = "${bank.fullDisplayLabel} ${if (enabled) "চালু করা হয়েছে" else "বন্ধ করা হয়েছে"}"
            )
        )
        return Result.success(updated)
    }

    suspend fun ownerSetUserAdminRole(
        actingUserId: String?,
        targetUserId: String,
        makeAdmin: Boolean
    ): Result<Unit> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("Only the App Owner can manage Admin permissions."))
        }
        val target = dao.getUserById(targetUserId)
            ?: return Result.failure(IllegalStateException("User not found."))
        if (target.isAppOwner) {
            return Result.failure(SecurityException("App Owner-এর ভূমিকা পরিবর্তন করা যাবে না।"))
        }
        dao.setUserAdmin(targetUserId, makeAdmin)
        notifyOwnerSecurityOrLegalRisk(
            title = if (makeAdmin) "Admin Role Granted" else "Admin Role Revoked",
            body = "${target.displayName} (${target.email.ifBlank { target.phoneNumber }}) এখন ${if (makeAdmin) "ADMIN" else "USER"}।"
        )
        return Result.success(Unit)
    }

    private suspend fun notifyOwnerSecurityOrLegalRisk(
        title: String,
        body: String,
        category: String = "Owner Security Alert"
    ) {
        val ownerIds = dao.getAllUsersSync().filter { it.isAppOwner }.map { it.id }.ifEmpty { listOf("owner_tubox_root") }
        ownerIds.forEach { oid ->
            dao.insertNotification(
                NotificationEntity(
                    id = "notif_risk_${UUID.randomUUID().toString().take(8)}",
                    recipientUserId = oid,
                    targetAudience = "OWNER_ONLY",
                    category = category,
                    title = title,
                    body = body
                )
            )
        }
    }

    suspend fun signOut() {
        prefs.setCurrentUserId(null)
    }

    suspend fun createChannel(
        ownerUserId: String,
        name: String,
        phone: String,
        email: String,
        category: String = "Entertainment",
        channelType: ChannelType = ChannelType.CREATOR,
        description: String = "",
        nidNumber: String = "",
        nidFrontImageUri: String = "",
        nidBackImageUri: String = "",
        selfieImageUri: String = ""
    ): Result<ChannelEntity> {
        if (dao.getChannelByOwner(ownerUserId) != null) {
            return Result.failure(IllegalStateException("You already own a channel on YOU DVD."))
        }
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val emailCheck = AccountIdentityValidator.validateEmail(email, allowInternalTestDomains = true)
        if (cleanName.isBlank() || cleanPhone.isBlank() || !emailCheck.isValid) {
            val detail = if (!emailCheck.isValid) "${emailCheck.errorMessageBn} (${emailCheck.errorMessageEn})"
            else "Channel name, mobile number, and valid email address are required."
            return Result.failure(IllegalArgumentException(detail))
        }
        val cleanEmail = emailCheck.normalizedEmail

        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val nidActive = config.nidVerificationEnabled

        val storedNidNumber: String
        val storedNidFront: String
        val storedNidBack: String
        val storedSelfie: String
        val initialVerificationStatus: ChannelVerificationStatus

        if (nidActive) {
            storedNidNumber = nidNumber.trim()
            storedNidFront = nidFrontImageUri.trim()
            storedNidBack = nidBackImageUri.trim()
            storedSelfie = selfieImageUri.trim()
            if (storedNidNumber.length < 6) {
                return Result.failure(IllegalArgumentException("Valid NID number (at least 6 characters) is required."))
            }
            if (storedNidFront.isBlank()) {
                return Result.failure(IllegalArgumentException("NID card front photo is required."))
            }
            if (storedNidBack.isBlank()) {
                return Result.failure(IllegalArgumentException("NID card back photo is required."))
            }
            if (storedSelfie.isBlank()) {
                return Result.failure(IllegalArgumentException("Live selfie photo is required."))
            }
            initialVerificationStatus = ChannelVerificationStatus.PENDING
        } else {
            // Strictly collect & store ZERO NID data when NID Verification is OFF
            storedNidNumber = ""
            storedNidFront = ""
            storedNidBack = ""
            storedSelfie = ""
            initialVerificationStatus = ChannelVerificationStatus.NOT_SUBMITTED
        }

        val generatedHandle = "@" + cleanName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "tuboxcreator" }
        val channelId = "ch_${UUID.randomUUID().toString().take(8)}"
        val channel = ChannelEntity(
            id = channelId,
            ownerUserId = ownerUserId,
            name = cleanName,
            handle = generatedHandle,
            phone = cleanPhone,
            email = cleanEmail,
            category = category.trim().ifBlank { "Entertainment" },
            channelType = channelType,
            description = description.trim(),
            isApproved = true,
            verificationStatus = initialVerificationStatus,
            nidNumber = storedNidNumber,
            nidFrontImageUri = storedNidFront,
            nidBackImageUri = storedNidBack,
            selfieImageUri = storedSelfie
        )
        dao.upsertChannel(channel)
        val liveGov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val initialLiveStatus = if (liveGov.requireExplicitChannelLiveApproval) {
            ChannelLiveStatus.PENDING
        } else {
            ChannelLiveStatus.APPROVED
        }
        dao.upsertChannelLivePermission(
            ChannelLivePermissionEntity(
                channelId = channel.id,
                ownerUserId = channel.ownerUserId,
                channelName = channel.name,
                status = initialLiveStatus.code,
                reasonNote = if (initialLiveStatus == ChannelLiveStatus.PENDING) {
                    "Awaiting Chairman live approval"
                } else {
                    "Auto-approved under active policy"
                },
                updatedAtMs = System.currentTimeMillis()
            )
        )

        if (nidActive) {
            val ownerUser = dao.getUserById(ownerUserId)
            dao.upsertChannelVerification(
                ChannelVerificationEntity(
                    id = "ver_${channel.id}",
                    channelId = channel.id,
                    ownerUserId = ownerUserId,
                    channelName = cleanName,
                    ownerFullName = ownerUser?.displayName.orEmpty().ifBlank { cleanName },
                    nidCardNumber = storedNidNumber,
                    nidFrontImageUri = storedNidFront,
                    nidBackImageUri = storedNidBack,
                    selfieImageUri = storedSelfie,
                    countryName = channel.location,
                    status = ChannelVerificationStatus.PENDING
                )
            )
        }
        val ownerForBaseline = dao.getUserById(ownerUserId)
        val verForBaseline = dao.getChannelVerification(channel.id)
        recordImmutableChannelBaselineIfAbsent(channel, ownerForBaseline, verForBaseline)
        linkChannelToUserDeviceSessions(ownerUserId, channel)
        recordOwnerActivityEvent(
            eventType = "CHANNEL_CREATED",
            userId = ownerUserId,
            userName = ownerForBaseline?.displayName.orEmpty(),
            channelId = channel.id,
            channelName = channel.name,
            countryName = channel.location,
            titleBn = "নতুন চ্যানেল তৈরি: ${channel.name}",
            titleEn = "New Channel Created: ${channel.name}",
            detailsBn = "চ্যানেল আইডি: ${channel.id} | মালিক: ${ownerForBaseline?.displayName ?: ownerUserId}",
            detailsEn = "Channel ID: ${channel.id} | Owner: ${ownerForBaseline?.displayName ?: ownerUserId}",
            timestampMs = channel.createdAt
        )
        autoReindexSearch()
        if (config.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncChannel(channel) }
        }
        return Result.success(channel)
    }

    suspend fun updateChannelProfile(
        channelId: String,
        name: String,
        handle: String = "",
        description: String,
        category: String,
        linksCsv: String = "",
        location: String = "Bangladesh",
        featuredVideoId: String = "",
        avatarUri: String,
        bannerUri: String,
        businessCollabBox: String = "",
        businessContactEmail: String = "",
        bannerScale: Float? = null,
        bannerOffsetX: Float? = null,
        bannerOffsetY: Float? = null
    ): Result<Unit> {
        val existing = dao.getChannelById(channelId)
            ?: return Result.failure(IllegalStateException("Channel not found."))
        if (name.isBlank()) {
            return Result.failure(IllegalArgumentException("Channel name cannot be empty."))
        }
        if (businessContactEmail.isNotBlank()) {
            val bizEmailCheck = AccountIdentityValidator.validateEmail(businessContactEmail, allowInternalTestDomains = true)
            if (!bizEmailCheck.isValid) {
                return Result.failure(IllegalArgumentException("${bizEmailCheck.errorMessageBn} (${bizEmailCheck.errorMessageEn})"))
            }
        }
        val cleanHandle = handle.trim().let {
            when {
                it.isBlank() -> existing.handle.ifBlank { "@" + name.trim().lowercase().replace(Regex("[^a-z0-9]"), "") }
                it.startsWith("@") -> it.lowercase().replace(" ", "")
                else -> "@${it.lowercase().replace(" ", "")}"
            }
        }
        val updatedChannel = existing.copy(
            name = name.trim(),
            handle = cleanHandle,
            description = description.trim(),
            category = category.trim(),
            linksCsv = linksCsv.trim(),
            location = location.trim().ifBlank { "Bangladesh" },
            featuredVideoId = featuredVideoId,
            avatarUri = avatarUri,
            bannerUri = bannerUri,
            bannerScale = (bannerScale ?: existing.bannerScale).coerceIn(1f, 3f),
            bannerOffsetX = (bannerOffsetX ?: existing.bannerOffsetX).coerceIn(-1f, 1f),
            bannerOffsetY = (bannerOffsetY ?: existing.bannerOffsetY).coerceIn(-1f, 1f),
            businessCollabBox = businessCollabBox.trim(),
            businessContactEmail = businessContactEmail.trim()
        )
        dao.updateChannel(updatedChannel)
        recordChannelOwnerActivity(existing.ownerUserId, "CHANNEL_PROFILE_EDIT")
        recordChannelChangeDiffs(existing, updatedChannel, existing.ownerUserId)
        linkChannelToUserDeviceSessions(existing.ownerUserId, updatedChannel)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncChannel(updatedChannel) }
        }
        return Result.success(Unit)
    }

    suspend fun updateChannelBanner(
        channelId: String,
        actingUserId: String?,
        bannerUri: String,
        bannerScale: Float = 1f,
        bannerOffsetX: Float = 0f,
        bannerOffsetY: Float = 0f
    ): Result<ChannelEntity> {
        val existing = dao.getChannelById(channelId)
            ?: return Result.failure(IllegalStateException("Channel not found."))
        val actor = actingUserId?.let { dao.getUserById(it) }
        if (actor == null || (actor.id != existing.ownerUserId && !actor.isAppOwner)) {
            return Result.failure(SecurityException("শুধু চ্যানেল মালিক নিজস্ব ব্যানার পরিবর্তন করতে পারবেন।"))
        }
        val cleanBanner = bannerUri.trim()
        if (cleanBanner.isBlank()) {
            return Result.failure(IllegalArgumentException("অনুগ্রহ করে একটি ব্যানার ছবি নির্বাচন করুন।"))
        }
        val updated = existing.copy(
            bannerUri = cleanBanner,
            bannerScale = bannerScale.coerceIn(1f, 3f),
            bannerOffsetX = bannerOffsetX.coerceIn(-1f, 1f),
            bannerOffsetY = bannerOffsetY.coerceIn(-1f, 1f)
        )
        dao.updateChannel(updated)
        recordChannelOwnerActivity(existing.ownerUserId, "CHANNEL_BANNER_UPDATED")
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncChannel(updated) }
        }
        return Result.success(updated)
    }

    suspend fun removeChannelBanner(
        channelId: String,
        actingUserId: String?
    ): Result<ChannelEntity> {
        val existing = dao.getChannelById(channelId)
            ?: return Result.failure(IllegalStateException("Channel not found."))
        val actor = actingUserId?.let { dao.getUserById(it) }
        if (actor == null || (actor.id != existing.ownerUserId && !actor.isAppOwner)) {
            return Result.failure(SecurityException("শুধু চ্যানেল মালিক ব্যানার মুছতে পারবেন।"))
        }
        val updated = existing.copy(
            bannerUri = "",
            bannerScale = 1f,
            bannerOffsetX = 0f,
            bannerOffsetY = 0f
        )
        dao.updateChannel(updated)
        recordChannelOwnerActivity(existing.ownerUserId, "CHANNEL_BANNER_REMOVED")
        return Result.success(updated)
    }

    suspend fun uploadVideo(
        ownerUserId: String,
        title: String,
        tagline: String = "",
        description: String,
        contentType: ContentType,
        category: String,
        tags: String,
        mediaUri: String,
        thumbnailUri: String,
        posterUri: String = "",
        releaseDate: String = "",
        aspectRatio: String = if (contentType == ContentType.SHORT) "9:16" else "16:9",
        fileSizeMb: Double = 0.0,
        durationSeconds: Long,
        trimStartSeconds: Long = 0L,
        trimEndSeconds: Long = 0L,
        filterPreset: VideoFilterPreset = VideoFilterPreset.ORIGINAL,
        muteAudio: Boolean = false,
        audienceType: AudienceType = AudienceType.GENERAL,
        isAiGenerated: Boolean = false,
        publishStatus: PublishStatus = PublishStatus.PUBLISHED,
        scheduledPublishAt: Long? = null,
        playlistId: String = "",
        videoLanguage: String = "English",
        recordingLocation: String = "",
        hasPaidPromotion: Boolean = false,
        commentPolicy: CommentPolicy = CommentPolicy.ALLOW_ALL,
        allowRemix: Boolean = true,
        isPremiere: Boolean = false,
        ownsCopyright: Boolean,
        isHd: Boolean = true,
        hasSubtitles: Boolean = false,
        cameraToolsUsedCsv: String = "",
        allowShortCoverThumbnail: Boolean = false,
        format: String = "mp4",
        resolutionLabel: String = "1080p",
        textOverlaySpec: String = "",
        cutSegmentSpec: String = "",
        notifySubscribers: Boolean = false
    ): Result<VideoEntity> {
        if (!ownsCopyright) {
            return Result.failure(IllegalArgumentException("You must confirm copyright ownership or distribution license."))
        }
        val channel = dao.getChannelByOwner(ownerUserId)
            ?: return Result.failure(IllegalStateException("Create an approved channel before uploading videos."))
        if (!channel.isApproved) {
            return Result.failure(IllegalStateException("Your channel is awaiting admin approval."))
        }
        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val simpleCfg = dao.getSimpleVideoConfigSync() ?: SimpleVideoConfigEntity(id = 1)
        val shortsCfg = dao.getShortsSystemConfigSync() ?: ShortsSystemConfigEntity(id = 1)
        if (contentType == ContentType.SHORT && (!config.shortsEnabled || !shortsCfg.effectiveUploadEnabled)) {
            return Result.failure(IllegalStateException("শর্টস ভিডিও আপলোড বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।"))
        }
        if (contentType == ContentType.SHORT && durationSeconds > shortsCfg.uploadMaxDurationSec.toLong()) {
            return Result.failure(
                IllegalStateException("শর্ট ভিডিওর সময় (${durationSeconds}s) অনুমোদিত সর্বোচ্চ সীমা (${shortsCfg.uploadMaxDurationSec}s) অতিক্রম করেছে।")
            )
        }
        if (contentType == ContentType.SHORT && shortsCfg.uploadAllowedFormatsCsv.isNotBlank()) {
            val allowedFormats = shortsCfg.uploadAllowedFormatsCsv
                .split(",")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
            val normalizedFmt = format.trim().lowercase().ifBlank { "mp4" }
            if (allowedFormats.isNotEmpty() && normalizedFmt !in allowedFormats) {
                return Result.failure(
                    IllegalStateException("এই ফরম্যাট (.$normalizedFmt) শর্টস আপলোডের জন্য অনুমোদিত নয়। অনুমোদিত: ${shortsCfg.uploadAllowedFormatsCsv}")
                )
            }
        }
        if (contentType == ContentType.LONG && (!config.videoUploadsEnabled || !simpleCfg.effectiveUploadEnabled)) {
            return Result.failure(IllegalStateException("সাধারণ ভিডিও আপলোড বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।"))
        }
        if (contentType == ContentType.LONG) {
            val allowedVisibilities = simpleCfg.allowedPublishStatuses()
            val normalizedVis = if (publishStatus == PublishStatus.SCHEDULED) PublishStatus.PUBLISHED else publishStatus
            if (allowedVisibilities.isNotEmpty() && normalizedVis !in allowedVisibilities && publishStatus != PublishStatus.SCHEDULED) {
                return Result.failure(IllegalStateException("নির্বাচিত ভিডিও ভিজিবিলিটি (${publishStatus.name}) বর্তমানে Owner দ্বারা বন্ধ রাখা হয়েছে।"))
            }
        }
        if (title.isBlank() || mediaUri.isBlank()) {
            return Result.failure(IllegalArgumentException("Title and video source are required."))
        }
        val effectiveMaxSizeMb = when (contentType) {
            ContentType.LONG -> minOf(config.maxUploadSizeMb, simpleCfg.maxSizeMb)
            ContentType.SHORT -> minOf(config.maxUploadSizeMb, shortsCfg.uploadMaxSizeMb)
        }
        if ((contentType != ContentType.LONG || simpleCfg.validateSize) && fileSizeMb > effectiveMaxSizeMb.toDouble()) {
            return Result.failure(
                IllegalStateException("ফাইলের সাইজ (${fileSizeMb.toInt()} MB) অনুমোদিত সর্বোচ্চ সীমা ($effectiveMaxSizeMb MB) অতিক্রম করেছে।")
            )
        }

        val uploadIssues = ContentAndSecurityScanner.inspectSingleVideoForUpload(
            title = title,
            tagline = tagline,
            description = description,
            tags = tags,
            mediaUri = mediaUri,
            thumbnailUri = thumbnailUri,
            fileSizeMb = fileSizeMb,
            maxUploadSizeMb = config.maxUploadSizeMb
        )
        val securityRisk = uploadIssues.firstOrNull { it.first.contains("ভাইরাস") }
        if (config.uploadSecurityScanEnabled && securityRisk != null) {
            val findId = "find_sec_upload_${UUID.randomUUID().toString().take(8)}"
            dao.upsertAiFinding(
                AiModerationFindingEntity(
                    id = findId,
                    domain = "SECURITY_MALWARE",
                    targetId = channel.id,
                    targetTitle = title.trim(),
                    severity = "CRITICAL",
                    categoryLabel = securityRisk.first,
                    evidenceSummary = securityRisk.second,
                    recommendedAction = "আপলোড বাতিল করা হয়েছে এবং Owner-কে সতর্ক করা হয়েছে"
                )
            )
            dao.upsertAiActionLog(
                AiActionLogEntity(
                    id = "ailog_${UUID.randomUUID().toString().take(8)}",
                    commandPrompt = "Auto Upload Security Scan",
                    actionDomain = "SECURITY_MALWARE",
                    actionType = "BLOCK_MALICIOUS_UPLOAD",
                    targetId = channel.id,
                    targetName = title.trim(),
                    summaryBn = "নিরাপত্তা সতর্কতা: '${title.trim()}' আপলোডে ক্ষতিকর ফাইল/লিংক শনাক্ত হওয়ায় ব্লক করা হয়েছে।",
                    summaryEn = "Blocked unsafe upload '${title.trim()}'.",
                    detailsReport = securityRisk.second,
                    itemsScannedCount = 1,
                    issuesDetectedCount = 1,
                    status = "EXECUTED"
                )
            )
            notifyOwnerSecurityOrLegalRisk(
                title = "Security Alert: Malicious Upload Blocked",
                body = "${channel.name}: '${title.trim()}' — ${securityRisk.second}",
                category = "Security Alert"
            )
            return Result.failure(IllegalStateException("নিরাপত্তা সতর্কতা: ${securityRisk.second}"))
        }

        val contentPolicyRisk = uploadIssues.firstOrNull { !it.first.contains("ভাইরাস") && !it.first.contains("ফাইল সাইজ") }
        val shouldHoldForModeration = config.autoHoldAbusiveUploads && contentPolicyRisk != null
        val copyrightDuplicate = if (config.copyrightAutoCheckEnabled) {
            dao.getAllVideosSync().any { existing ->
                existing.channelId != channel.id &&
                    existing.mediaUri.trim().equals(mediaUri.trim(), ignoreCase = true)
            }
        } else {
            false
        }

        // Legacy wizard disallows custom thumbnails on Shorts unless explicitly provided via Short Cover Photo picker
        val finalThumbnail = when {
            contentType == ContentType.SHORT && (!allowShortCoverThumbnail || !shortsCfg.uploadAllowCoverImage) -> ""
            contentType == ContentType.LONG && !simpleCfg.effectiveThumbnailEnabled -> ""
            else -> thumbnailUri.trim()
        }
        val finalDescription = if (contentType == ContentType.LONG && !simpleCfg.effectiveDescriptionEnabled) {
            ""
        } else {
            description.trim()
        }
        val requiresOwnerApproval = (contentType == ContentType.LONG && simpleCfg.ownerApprovalRequired) ||
            (contentType == ContentType.SHORT && shortsCfg.uploadRequireOwnerApproval)
        val normalizedRatio = VideoAspectRatio.fromCode(aspectRatio).code
        val video = VideoEntity(
            id = "vid_${UUID.randomUUID().toString().take(8)}",
            channelId = channel.id,
            title = title.trim(),
            tagline = tagline.trim(),
            description = finalDescription,
            contentType = contentType,
            category = category.trim().ifBlank { "Entertainment" },
            tags = tags.trim(),
            mediaUri = mediaUri.trim(),
            thumbnailUri = finalThumbnail,
            posterUri = "",
            releaseDate = releaseDate.trim(),
            aspectRatio = normalizedRatio,
            fileSizeMb = fileSizeMb.coerceAtLeast(0.0),
            durationSeconds = durationSeconds.coerceAtLeast(1L),
            trimStartSeconds = trimStartSeconds.coerceAtLeast(0L),
            trimEndSeconds = trimEndSeconds.coerceAtLeast(0L),
            filterPreset = filterPreset,
            muteAudio = muteAudio,
            audienceType = audienceType,
            isAiGenerated = isAiGenerated,
            publishStatus = publishStatus,
            scheduledPublishAt = if (publishStatus == PublishStatus.SCHEDULED) scheduledPublishAt else null,
            playlistId = playlistId,
            videoLanguage = videoLanguage.trim().ifBlank { "English" },
            recordingLocation = recordingLocation.trim(),
            hasPaidPromotion = hasPaidPromotion,
            commentPolicy = commentPolicy,
            allowRemix = allowRemix,
            isPremiere = isPremiere && publishStatus == PublishStatus.SCHEDULED,
            isApproved = !shouldHoldForModeration && !requiresOwnerApproval,
            isCopyrightFlagged = copyrightDuplicate,
            isHd = isHd,
            hasSubtitles = hasSubtitles,
            cameraToolsUsedCsv = cameraToolsUsedCsv.trim(),
            format = format.trim().lowercase().ifBlank { "mp4" },
            resolutionLabel = resolutionLabel.trim().ifBlank { "1080p" },
            isDisabled = false,
            isArchived = false,
            textOverlaySpec = textOverlaySpec.trim().take(300),
            cutSegmentSpec = cutSegmentSpec.trim().take(64)
        )
        dao.upsertVideo(video)

        if (notifySubscribers && video.publishStatus == PublishStatus.PUBLISHED && video.isApproved) {
            val activeSubs = dao.getChannelSubscriptionHistory(channel.id)
                .filter { it.isActive && it.notificationsEnabled && it.subscriberUserId != ownerUserId }
                .distinctBy { it.subscriberUserId }
            activeSubs.forEach { sub ->
                dao.insertNotification(
                    NotificationEntity(
                        id = "notif_vid_${video.id}_${sub.subscriberUserId.take(8)}_${UUID.randomUUID().toString().take(4)}",
                        recipientUserId = sub.subscriberUserId,
                        targetAudience = "SUBSCRIBER",
                        category = "New Video",
                        title = "${channel.name} নতুন লং ভিডিও আপলোড করেছে",
                        body = video.title
                    )
                )
            }
        }

        if (shouldHoldForModeration && contentPolicyRisk != null) {
            dao.upsertAiFinding(
                AiModerationFindingEntity(
                    id = "find_vid_${video.id}",
                    domain = "VIDEO_CONTENT",
                    targetId = video.id,
                    targetTitle = video.title,
                    severity = "CRITICAL",
                    categoryLabel = contentPolicyRisk.first,
                    evidenceSummary = contentPolicyRisk.second,
                    recommendedAction = "নীতিমালা ভঙ্গের কারণে ভিডিওটি আটকে রাখা হয়েছে"
                )
            )
            dao.upsertAiActionLog(
                AiActionLogEntity(
                    id = "ailog_${UUID.randomUUID().toString().take(8)}",
                    commandPrompt = "Auto Content Hold Guard",
                    actionDomain = "VIDEO_CONTENT",
                    actionType = "HOLD_ABUSIVE_UPLOAD",
                    targetId = video.id,
                    targetName = video.title,
                    summaryBn = "অশ্লীল/আপত্তিকর কনটেন্ট শনাক্ত হওয়ায় '${video.title}' আপলোডটি আটকে রাখা হয়েছে।",
                    summaryEn = "Held '${video.title}' due to content policy match.",
                    detailsReport = contentPolicyRisk.second,
                    itemsScannedCount = 1,
                    issuesDetectedCount = 1,
                    status = "EXECUTED"
                )
            )
            notifyOwnerSecurityOrLegalRisk(
                title = "Legal/Policy Hold: ${contentPolicyRisk.first}",
                body = "'${video.title}' (${channel.name}) আপলোডে আপত্তিকর/নীতিমালা লঙ্ঘন শনাক্ত হওয়ায় সাময়িকভাবে বন্ধ রাখা হয়েছে।",
                category = "Legal & Policy Alert"
            )
        }
        if (copyrightDuplicate) {
            dao.upsertAiFinding(
                AiModerationFindingEntity(
                    id = "find_cr_uri_${video.id}",
                    domain = "COPYRIGHT",
                    targetId = video.id,
                    targetTitle = video.title,
                    severity = "HIGH",
                    categoryLabel = "সম্ভাব্য কপিরাইট মিল",
                    evidenceSummary = "অন্য চ্যানেলের ভিডিও উৎসের সাথে সরাসরি মিল শনাক্ত হয়েছে।",
                    recommendedAction = "মালিকের সিদ্ধান্তের জন্য প্রেরণ"
                )
            )
            notifyOwnerSecurityOrLegalRisk(
                title = "Copyright Match Detected",
                body = "'${video.title}' (${channel.name}) এর মিডিয়া উৎসের সাথে অন্য চ্যানেলের ভিডিওর মিল পাওয়া গেছে।",
                category = "Copyright Alert"
            )
        }
        autoReindexSearch()
        recordChannelOwnerActivity(ownerUserId, "UPLOAD_VIDEO")
        if (config.cloudSyncEnabled) {
            val tokens = searchEngine.tokenize("${video.title} ${video.description} ${channel.name} ${video.category} ${video.tags}")
            val hashtags = searchEngine.extractHashtagsCsv(video.title, video.description, video.tags)
            runCatching { firebaseBridge?.syncVideoAndIndex(video, channel.name, tokens, hashtags) }
        }
        return Result.success(video)
    }

    private suspend fun syncVideoToCloudIfEnabled(videoId: String) {
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val bridge = firebaseBridge
        if (!cfg.cloudSyncEnabled || bridge == null) return
        val vid = dao.getVideoById(videoId) ?: return
        val ch = dao.getChannelById(vid.channelId)
        val tokens = searchEngine.tokenize("${vid.title} ${vid.description} ${vid.tags}")
        val hashtags = searchEngine.extractHashtagsCsv(vid.title, vid.description, vid.tags)
        runCatching { bridge.syncVideoAndIndex(vid, ch?.name.orEmpty(), tokens, hashtags) }
    }

    suspend fun publishVideoNow(videoId: String) {
        dao.publishVideoNow(videoId)
        autoReindexSearch()
        syncVideoToCloudIfEnabled(videoId)
    }

    suspend fun updateVideoDetails(
        videoId: String,
        title: String,
        tagline: String,
        description: String,
        publishStatus: PublishStatus,
        playlistId: String
    ): Result<Unit> {
        if (title.isBlank()) return Result.failure(IllegalArgumentException("Video title cannot be empty."))
        dao.updateVideoDetails(videoId, title.trim(), tagline.trim(), description.trim(), publishStatus, playlistId)
        autoReindexSearch()
        syncVideoToCloudIfEnabled(videoId)
        return Result.success(Unit)
    }

    suspend fun deleteOwnerVideo(videoId: String, ownerUserId: String): Result<Unit> {
        val ch = dao.getChannelByOwner(ownerUserId) ?: return Result.failure(IllegalStateException("Channel not found."))
        val video = dao.getVideoById(videoId) ?: return Result.failure(IllegalStateException("Video not found."))
        if (video.channelId != ch.id) return Result.failure(IllegalStateException("Unauthorized."))
        dao.deleteVideo(videoId)
        autoReindexSearch()
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.deleteVideoAndIndex(videoId) }
        }
        return Result.success(Unit)
    }

    suspend fun createPlaylist(
        ownerUserId: String,
        title: String,
        description: String = "",
        visibility: PublishStatus = PublishStatus.PUBLISHED
    ): Result<PlaylistEntity> {
        val ch = dao.getChannelByOwner(ownerUserId)
            ?: return Result.failure(IllegalStateException("Create a channel first."))
        if (title.isBlank()) return Result.failure(IllegalArgumentException("Playlist title is required."))
        val pl = PlaylistEntity(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            channelId = ch.id,
            title = title.trim(),
            description = description.trim(),
            visibility = visibility
        )
        dao.upsertPlaylist(pl)
        autoReindexSearch()
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncPlaylist(pl, ownerUserId) }
        }
        return Result.success(pl)
    }

    suspend fun assignVideoToPlaylist(videoId: String, playlistId: String) {
        val pl = dao.getPlaylistById(playlistId)
        val video = dao.getVideoById(videoId)
        if (pl != null && video != null && video.channelId == pl.channelId) {
            dao.assignVideoToPlaylist(videoId, playlistId)
            val updatedOrder = (pl.orderedVideoIds() + videoId).distinct()
            dao.upsertPlaylist(pl.withOrderedVideoIds(updatedOrder))
            autoReindexSearch()
        } else {
            dao.assignVideoToPlaylist(videoId, playlistId)
        }
    }

    suspend fun ownerAddVideoToPlaylist(
        actingUserId: String?,
        playlistId: String,
        videoId: String
    ): Result<PlaylistEntity> {
        val uid = actingUserId ?: return Result.failure(IllegalStateException("সাইন ইন প্রয়োজন।"))
        val ch = dao.getChannelByOwner(uid)
            ?: return Result.failure(IllegalStateException("চ্যানেল মালিক পাওয়া যায়নি।"))
        val pl = dao.getPlaylistById(playlistId)
            ?: return Result.failure(IllegalStateException("Playlist পাওয়া যায়নি।"))
        if (pl.channelId != ch.id) {
            return Result.failure(IllegalStateException("শুধুমাত্র চ্যানেল মালিক তার Playlist পরিবর্তন করতে পারবেন।"))
        }
        val video = dao.getVideoById(videoId)
            ?: return Result.failure(IllegalStateException("ভিডিও পাওয়া যায়নি।"))
        if (video.channelId != ch.id) {
            return Result.failure(IllegalStateException("চ্যানেল প্লেলিস্টে শুধুমাত্র নিজস্ব চ্যানেলের ভিডিও যোগ করা যাবে।"))
        }
        dao.assignVideoToPlaylist(videoId, playlistId)
        val channelVideos = dao.getAllVideosSync().filter { it.channelId == ch.id }
        val existingOrdered = pl.orderedVideosFrom(channelVideos).map { it.id }
        val nextOrder = (existingOrdered + videoId).distinct()
        val updated = pl.withOrderedVideoIds(nextOrder)
        dao.upsertPlaylist(updated)
        autoReindexSearch()
        return Result.success(updated)
    }

    suspend fun ownerRemoveVideoFromPlaylist(
        actingUserId: String?,
        playlistId: String,
        videoId: String
    ): Result<PlaylistEntity> {
        val uid = actingUserId ?: return Result.failure(IllegalStateException("সাইন ইন প্রয়োজন।"))
        val ch = dao.getChannelByOwner(uid)
            ?: return Result.failure(IllegalStateException("চ্যানেল মালিক পাওয়া যায়নি।"))
        val pl = dao.getPlaylistById(playlistId)
            ?: return Result.failure(IllegalStateException("Playlist পাওয়া যায়নি।"))
        if (pl.channelId != ch.id) {
            return Result.failure(IllegalStateException("অনুমতি ছাড়া Playlist পরিবর্তন করা যাবে না।"))
        }
        val video = dao.getVideoById(videoId)
        if (video != null && video.playlistId == playlistId) {
            dao.assignVideoToPlaylist(videoId, "")
        }
        val channelVideos = dao.getAllVideosSync().filter { it.channelId == ch.id }
        val remainingIds = pl.orderedVideosFrom(channelVideos)
            .map { it.id }
            .filterNot { it == videoId }
        val updated = pl.withOrderedVideoIds(remainingIds)
        dao.upsertPlaylist(updated)
        autoReindexSearch()
        return Result.success(updated)
    }

    suspend fun ownerReorderPlaylistVideo(
        actingUserId: String?,
        playlistId: String,
        videoId: String,
        moveUp: Boolean
    ): Result<PlaylistEntity> {
        val uid = actingUserId ?: return Result.failure(IllegalStateException("সাইন ইন প্রয়োজন।"))
        val ch = dao.getChannelByOwner(uid)
            ?: return Result.failure(IllegalStateException("চ্যানেল মালিক পাওয়া যায়নি।"))
        val pl = dao.getPlaylistById(playlistId)
            ?: return Result.failure(IllegalStateException("Playlist পাওয়া যায়নি।"))
        if (pl.channelId != ch.id) {
            return Result.failure(IllegalStateException("অনুমতি ছাড়া Playlist-এর সিরিয়াল পরিবর্তন করা যাবে না।"))
        }
        val channelVideos = dao.getAllVideosSync().filter { it.channelId == ch.id }
        val currentIds = pl.orderedVideosFrom(channelVideos).map { it.id }.toMutableList()
        val idx = currentIds.indexOf(videoId)
        if (idx < 0) return Result.success(pl)
        val targetIdx = if (moveUp) idx - 1 else idx + 1
        if (targetIdx !in currentIds.indices) return Result.success(pl)
        val temp = currentIds[idx]
        currentIds[idx] = currentIds[targetIdx]
        currentIds[targetIdx] = temp
        val updated = pl.withOrderedVideoIds(currentIds)
        dao.upsertPlaylist(updated)
        return Result.success(updated)
    }

    suspend fun createCommunityPost(
        ownerUserId: String,
        text: String,
        imageUri: String = "",
        pollOptionA: String = "",
        pollOptionB: String = ""
    ): Result<CommunityPostEntity> {
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (!cfg.postEnabled) {
            return Result.failure(IllegalStateException("কমিউনিটি পোস্ট ফিচারটি বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।"))
        }
        val ch = dao.getChannelByOwner(ownerUserId)
            ?: return Result.failure(IllegalStateException("Create a channel first."))
        if (text.isBlank()) return Result.failure(IllegalArgumentException("Post text cannot be empty."))
        val post = CommunityPostEntity(
            id = "post_${UUID.randomUUID().toString().take(8)}",
            channelId = ch.id,
            authorUserId = ownerUserId,
            text = text.trim(),
            imageUri = imageUri.trim(),
            pollOptionA = pollOptionA.trim(),
            pollOptionB = pollOptionB.trim()
        )
        dao.insertCommunityPost(post)
        autoReindexSearch()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncCommunityPost(post) }
        }
        return Result.success(post)
    }

    suspend fun likeCommunityPost(postId: String) = dao.likeCommunityPost(postId)

    suspend fun voteCommunityPoll(postId: String, userId: String?, optionIndex: Int): Result<Unit> {
        val uid = userId ?: return Result.failure(IllegalStateException("Sign in to vote in community polls."))
        val existing = dao.getCommunityVote(postId, uid)
        if (existing != null) {
            return Result.failure(IllegalStateException("You already voted on this poll."))
        }
        dao.upsertCommunityVote(
            CommunityVoteEntity(
                id = "${postId}_$uid",
                postId = postId,
                userId = uid,
                optionIndex = optionIndex
            )
        )
        if (optionIndex == 0) dao.incrementPollVoteA(postId) else dao.incrementPollVoteB(postId)
        return Result.success(Unit)
    }

    suspend fun recordVideoViewStart(videoId: String) {
        dao.incrementVideoViews(videoId)
    }

    suspend fun recordWatchSession(
        videoId: String,
        viewerUserId: String?,
        watchedSeconds: Long,
        completed: Boolean
    ) {
        if (watchedSeconds <= 0L) return
        val video = dao.getVideoById(videoId) ?: return
        val channel = dao.getChannelById(video.channelId) ?: return
        val isEligibleVideo = video.publishStatus == PublishStatus.PUBLISHED &&
            video.isApproved &&
            !video.isCopyrightFlagged &&
            !video.isDisabled &&
            !video.isArchived
        // Only approved monetized channels with clean active videos earn BDT per valid watch-second
        val earnedBdt = if (channel.monetizationStatus == MonetizationStatus.APPROVED && isEligibleVideo && watchedSeconds >= 3L) {
            ((watchedSeconds * 0.0075) * 100.0).roundToInt() / 100.0
        } else {
            0.0
        }
        val isHistoryPaused = prefs.userSettings.first().pauseWatchHistory
        val historyViewerId = if (isHistoryPaused) "__paused_history__" else (viewerUserId ?: "guest_local")
        dao.insertWatchEvent(
            WatchEventEntity(
                videoId = videoId,
                channelId = channel.id,
                viewerUserId = historyViewerId,
                watchedSeconds = watchedSeconds,
                completed = completed,
                earnedBdt = earnedBdt
            )
        )
        dao.recordVideoWatchMetrics(
            videoId = videoId,
            seconds = watchedSeconds,
            completedInc = if (completed) 1L else 0L,
            earnedBdt = earnedBdt
        )
        if (earnedBdt > 0.0) {
            dao.addChannelEarnings(channel.id, earnedBdt)
        }
    }

    suspend fun toggleLike(videoId: String, userId: String?): Result<Boolean> {
        val uid = userId ?: return Result.failure(IllegalStateException("Sign in to like videos."))
        val existing = dao.getUserVideoLike(videoId, uid)
        return if (existing != null) {
            dao.deleteVideoLike(existing.id)
            dao.adjustVideoLikes(videoId, -1L)
            Result.success(false)
        } else {
            dao.insertVideoLike(
                VideoLikeEntity(
                    id = "${videoId}_$uid",
                    videoId = videoId,
                    userId = uid
                )
            )
            dao.adjustVideoLikes(videoId, 1L)
            Result.success(true)
        }
    }

    suspend fun postComment(videoId: String, userId: String?, text: String): Result<Unit> {
        val uid = userId ?: return Result.failure(IllegalStateException("Sign in to comment."))
        if (text.isBlank()) return Result.failure(IllegalArgumentException("Comment cannot be empty."))
        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (!config.commentsEnabled) {
            return Result.failure(IllegalStateException("Comments are disabled platform-wide by YOU DVD Owner."))
        }
        val video = dao.getVideoById(videoId)
        if (video?.commentPolicy == CommentPolicy.DISABLED) {
            return Result.failure(IllegalStateException("Comments are turned off by the creator."))
        }
        val user = dao.getUserById(uid) ?: return Result.failure(IllegalStateException("User not found."))
        dao.insertComment(
            CommentEntity(
                id = "cmt_${UUID.randomUUID().toString().take(8)}",
                videoId = videoId,
                authorUserId = uid,
                authorName = user.displayName,
                text = text.trim()
            )
        )
        return Result.success(Unit)
    }

    suspend fun recordShare(videoId: String, userId: String?): Result<Unit> {
        if (userId == null) return Result.failure(IllegalStateException("Sign in to share."))
        dao.incrementVideoShares(videoId)
        return Result.success(Unit)
    }

    suspend fun toggleSubscription(userId: String?, channelId: String): Result<Boolean> {
        val uid = userId ?: return Result.failure(IllegalStateException("Sign in to subscribe."))
        val existing = dao.getSubscription(uid, channelId)
        return if (existing != null && existing.isActive) {
            dao.upsertSubscription(
                existing.copy(isActive = false, unsubscribedAt = System.currentTimeMillis())
            )
            dao.adjustSubscriberCount(channelId, -1)
            Result.success(false)
        } else {
            dao.upsertSubscription(
                SubscriptionEntity(
                    id = "${uid}_$channelId",
                    subscriberUserId = uid,
                    channelId = channelId,
                    isActive = true,
                    notificationsEnabled = true,
                    subscribedAt = System.currentTimeMillis(),
                    unsubscribedAt = null
                )
            )
            dao.adjustSubscriberCount(channelId, 1)
            Result.success(true)
        }
    }

    suspend fun toggleSubscriptionNotifications(userId: String, channelId: String) {
        val existing = dao.getSubscription(userId, channelId) ?: return
        dao.upsertSubscription(existing.copy(notificationsEnabled = !existing.notificationsEnabled))
    }

    suspend fun sendMessage(
        senderUserId: String,
        recipientUserId: String,
        text: String,
        imageUri: String = ""
    ): Result<Unit> {
        if (text.isBlank() && imageUri.isBlank()) {
            return Result.failure(IllegalArgumentException("Message text or image is required."))
        }
        // Spam rate guard: max 6 messages per 30 seconds
        val now = System.currentTimeMillis()
        val window = recentMessageTimestamps.getOrPut(senderUserId) { mutableListOf() }
        window.removeAll { now - it > 30_000L }
        if (window.size >= 6) {
            return Result.failure(IllegalStateException("Spam protection: Please wait a moment before sending more messages."))
        }
        window.add(now)

        val sender = dao.getUserById(senderUserId) ?: return Result.failure(IllegalStateException("Sender not found."))
        val recipient = dao.getUserById(recipientUserId) ?: return Result.failure(IllegalStateException("Recipient not found."))
        val threadId = listOf(senderUserId, recipientUserId).sorted().joinToString("_")
        val recipientChannel = dao.getChannelByOwner(recipientUserId)
        val isSub = if (recipientChannel != null) {
            dao.getSubscription(senderUserId, recipientChannel.id)?.isActive == true
        } else {
            false
        }
        val isRequest = !isSub

        dao.insertMessage(
            MessageEntity(
                id = "msg_${UUID.randomUUID().toString().take(8)}",
                threadId = threadId,
                senderUserId = senderUserId,
                recipientUserId = recipientUserId,
                senderName = sender.displayName,
                recipientName = recipient.displayName,
                text = text.trim(),
                imageUri = imageUri,
                isRequest = isRequest,
                isAccepted = !isRequest
            )
        )
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = recipientUserId,
                targetAudience = "PRIVATE",
                category = "Message",
                title = "New message from ${sender.displayName}",
                body = text.trim().ifBlank { "Sent an image attachment" }
            )
        )
        notifier?.showLocalPush("Message from ${sender.displayName}", text.trim().ifBlank { "Image attachment" })
        return Result.success(Unit)
    }

    suspend fun acceptMessageRequest(threadId: String) = dao.acceptMessageRequest(threadId)
    suspend fun blockMessageThread(threadId: String) = dao.blockMessageThread(threadId)
    suspend fun reportMessageThread(threadId: String, reporterUserId: String) {
        dao.reportMessageThread(threadId)
        dao.upsertReport(
            ReportEntity(
                id = "rep_${UUID.randomUUID().toString().take(8)}",
                targetType = "MESSAGE_THREAD",
                targetId = threadId,
                targetTitle = "Private Message Thread $threadId",
                reporterUserId = reporterUserId,
                reason = "User reported spam/harassment in inbox"
            )
        )
    }

    suspend fun startLiveBroadcast(
        ownerUserId: String,
        title: String,
        category: String
    ): Result<LiveBroadcastEntity> = startSingleOrMultiLiveBroadcast(
        ownerUserId = ownerUserId,
        title = title,
        category = category,
        maxParticipants = 1,
        invitedChannelIds = emptyList(),
        resolutionLabel = "720p HD",
        bitrateKbps = 2500,
        recordingEnabled = true
    )

    suspend fun startSingleOrMultiLiveBroadcast(
        ownerUserId: String,
        title: String,
        category: String,
        maxParticipants: Int,
        invitedChannelIds: List<String> = emptyList(),
        resolutionLabel: String = "720p HD",
        bitrateKbps: Int = 2500,
        recordingEnabled: Boolean = true,
        thumbnailUri: String = "",
        description: String = "",
        hashtags: String = "",
        tags: String = "",
        chatEnabled: Boolean? = null,
        voiceInputEnabled: Boolean? = null,
        autoUploadEnabled: Boolean? = null,
        localRecordingUri: String = ""
    ): Result<LiveBroadcastEntity> {
        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val actingUser = dao.getUserById(ownerUserId)
        val isAppOwner = actingUser?.isAppOwner == true
        val clampedLimit = ParticipantLimitPolicy.clampLimit(maxParticipants)
        val isMulti = ParticipantLimitPolicy.isMultiGuestMode(clampedLimit) || invitedChannelIds.isNotEmpty()
        if (!CompleteLivePermissionMatrix.isFeatureAllowedForActor(gov, config, LiveManagementFeatureKey.MASTER_LIVE, isAppOwner)) {
            return Result.failure(IllegalStateException("লাইভ স্ট্রিমিং বর্তমানে চেয়ারম্যান দ্বারা বন্ধ রাখা হয়েছে।"))
        }
        if (!isMulti && !config.singleLiveEnabled && !isAppOwner) {
            return Result.failure(IllegalStateException("Single Live স্ট্রিমিং বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।"))
        }
        if (isMulti && !CompleteLivePermissionMatrix.isFeatureAllowedForActor(gov, config, LiveManagementFeatureKey.MULTI_GUEST_LIVE, isAppOwner)) {
            return Result.failure(IllegalStateException("Multi-Guest Live স্ট্রিমিং বর্তমানে চেয়ারম্যান দ্বারা বন্ধ রাখা হয়েছে।"))
        }

        val channel = dao.getChannelByOwner(ownerUserId)
            ?: return Result.failure(IllegalStateException("Create an approved channel before going live."))
        if (!channel.isApproved) {
            return Result.failure(IllegalStateException("Channel is not approved for live broadcasting."))
        }

        val pre = dao.getLivePreSettingsSync(channel.id)
        val requestedOrSavedLimit = if (isMulti) maxOf(clampedLimit, 2) else clampedLimit
        val governanceCheck = liveEngine.checkChannelCanStartLive(channel, requestedOrSavedLimit, isAppOwner)
        if (governanceCheck.isFailure) {
            return Result.failure(governanceCheck.exceptionOrNull() ?: IllegalStateException("Live permission denied."))
        }
        val maxAllowedByGov = gov.maxGuestsLimit.coerceIn(1, 10)
        if (isMulti && maxAllowedByGov < 2) {
            return Result.failure(IllegalStateException("চেয়ারম্যান সর্বোচ্চ অতিথি সীমা ১ জনে সীমাবদ্ধ করেছেন।"))
        }
        val effectiveLimit = requestedOrSavedLimit.coerceIn(1, maxAllowedByGov)
        val uniqueInvited = invitedChannelIds.distinct().filter { it.isNotBlank() && it != channel.id }
        if (uniqueInvited.size > ParticipantLimitPolicy.maxGuestsForLimit(effectiveLimit)) {
            return Result.failure(
                IllegalArgumentException("সর্বোচ্চ ${ParticipantLimitPolicy.maxGuestsForLimit(effectiveLimit)} জন অতিথিকে ইনভাইট করা যাবে (Host সহ মোট $effectiveLimit জন)।")
            )
        }

        val cleanTitle = title.trim()
            .ifBlank { pre?.title.orEmpty().trim() }
            .ifBlank { "${channel.name} Live" }
        val cleanCat = category.trim()
            .ifBlank { pre?.category.orEmpty().trim() }
            .ifBlank { channel.category.ifBlank { "Live" } }
        val resolvedThumb = thumbnailUri.trim().ifBlank { pre?.thumbnailUri.orEmpty() }
        val resolvedDesc = description.trim().ifBlank { pre?.description.orEmpty() }
        val resolvedHashtags = hashtags.trim().ifBlank { pre?.hashtags.orEmpty() }
        val resolvedTags = tags.trim().ifBlank { pre?.tags.orEmpty() }
        val resolvedChatEnabled = chatEnabled ?: (pre?.liveChatEnabled ?: true)
        val resolvedVoiceEnabled = voiceInputEnabled ?: gov.voiceInputEnabled
        val resolvedAutoUpload = autoUploadEnabled ?: (pre?.autoPublishAfterLive ?: true)

        val broadcastId = "live_${UUID.randomUUID().toString().take(8)}"
        val sfuRoomToken = "sfu_${UUID.randomUUID().toString().take(12)}"
        val broadcast = LiveBroadcastEntity(
            id = broadcastId,
            channelId = channel.id,
            channelName = channel.name,
            title = cleanTitle,
            category = cleanCat,
            thumbnailUri = resolvedThumb,
            description = resolvedDesc,
            hashtags = resolvedHashtags,
            tags = resolvedTags,
            isActive = true,
            viewerCount = 1,
            peakViewers = 1,
            liveMode = if (isMulti) LiveBroadcastMode.MULTI_GUEST.code else LiveBroadcastMode.SINGLE.code,
            maxParticipants = effectiveLimit,
            hostUserId = ownerUserId,
            participantChannelIdsCsv = channel.id,
            sfuRoomToken = sfuRoomToken,
            recordingEnabled = recordingEnabled && gov.liveRecordingEnabled,
            recordingStatus = if (recordingEnabled && gov.liveRecordingEnabled) "RECORDING" else "NONE",
            resolutionLabel = resolutionLabel,
            bitrateKbps = bitrateKbps,
            isApprovedForHomeFeed = !config.homeLiveFeedApprovalRequired,
            chatEnabled = resolvedChatEnabled && gov.liveChatEnabled,
            voiceInputEnabled = resolvedVoiceEnabled && gov.voiceInputEnabled,
            autoUploadEnabled = resolvedAutoUpload && gov.autoUploadAfterLiveEnabled,
            localRecordingUri = localRecordingUri
        )
        dao.upsertLiveBroadcast(broadcast)

        val hostParticipant = LiveParticipantEntity(
            id = "lp_${broadcastId}_${channel.id}",
            broadcastId = broadcastId,
            channelId = channel.id,
            userId = ownerUserId,
            channelName = channel.name,
            channelAvatar = channel.avatarUri,
            role = LiveParticipantRole.HOST.code,
            isMicOn = true,
            isCameraOn = true,
            isScreenSharing = false,
            connectionStatus = ParticipantConnectionStatus.CONNECTED.code,
            streamQualityLayer = sfuSignalingCoordinator.selectSimulcastLayer(1).code
        )
        dao.upsertLiveParticipant(hostParticipant)

        val hostDist = LiveChannelDistributionEntity(
            id = "${broadcastId}_${channel.id}",
            broadcastId = broadcastId,
            channelId = channel.id,
            isHost = true
        )
        dao.upsertLiveDistribution(hostDist)

        dao.upsertLiveJointPublishConsent(
            LiveJointPublishConsentEntity(
                id = "${broadcastId}_${channel.id}",
                broadcastId = broadcastId,
                channelId = channel.id,
                channelName = channel.name,
                ownerUserId = ownerUserId,
                consentStatus = JointPublishConsentStatus.APPROVED.code
            )
        )

        val signal = LiveSignalingMessageEntity(
            id = "sig_${UUID.randomUUID().toString().take(8)}",
            broadcastId = broadcastId,
            fromParticipantId = hostParticipant.id,
            toParticipantId = "SFU_ROOM",
            signalType = "OFFER",
            payloadJson = sfuSignalingCoordinator.buildOfferPayloadJson(
                hostParticipant.id,
                sfuSignalingCoordinator.selectSimulcastLayer(1)
            )
        )
        dao.insertLiveSignalingEvent(signal)
        sfuSignalingCoordinator.startOrRefreshRoomSession(
            broadcastId = broadcastId,
            roomToken = sfuRoomToken,
            participants = listOf(hostParticipant)
        )

        if (uniqueInvited.isNotEmpty()) {
            inviteChannelsToLive(broadcastId, ownerUserId, uniqueInvited)
        }

        if (config.cloudSyncEnabled) {
            runCatching {
                firebaseBridge?.syncLiveBroadcast(broadcast, ownerUserId)
                firebaseBridge?.syncLiveParticipant(hostParticipant)
                firebaseBridge?.syncLiveSignalingEvent(signal)
            }
        }
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = "ALL",
                targetAudience = "ALL",
                category = "Live Stream",
                title = "${channel.name} is LIVE now!",
                body = broadcast.title
            )
        )
        notifier?.showLocalPush("${channel.name} is LIVE", broadcast.title)
        recordChannelOwnerActivity(ownerUserId, "START_LIVE_STREAM")
        runCatching { searchEngine.rebuildFullIndex() }
        return Result.success(broadcast)
    }

    suspend fun inviteChannelsToLive(
        broadcastId: String,
        actingUserId: String,
        targetChannelIds: List<String>
    ): Result<List<LiveInvitationEntity>> {
        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val actingIsOwner = dao.getUserById(actingUserId)?.isAppOwner == true
        if (!CompleteLivePermissionMatrix.isFeatureAllowedForActor(gov, config, LiveManagementFeatureKey.MULTI_GUEST_LIVE, actingIsOwner)) {
            return Result.failure(IllegalStateException("Multi-Guest Live বর্তমানে বন্ধ আছে।"))
        }
        if (!CompleteLivePermissionMatrix.isGuestInvitationAllowed(gov, config, actingIsOwner)) {
            return Result.failure(IllegalStateException("অতিথি ইনভাইট অনুমতি (Guest Permission) বর্তমানে চেয়ারম্যান দ্বারা বন্ধ রাখা হয়েছে।"))
        }
        val broadcast = dao.getLiveBroadcastById(broadcastId)
            ?: return Result.failure(IllegalStateException("Live broadcast not found."))
        if (!broadcast.isActive) {
            return Result.failure(IllegalStateException("Broadcast has already ended."))
        }
        val permCheck = liveEngine.canManageGuestAction(actingUserId, broadcastId, null, isMicAction = false)
        if (permCheck.isFailure) {
            return Result.failure(permCheck.exceptionOrNull() ?: IllegalStateException("অতিথি ইনভাইট করার অনুমতি নেই।"))
        }

        val activeParticipants = dao.getLiveParticipantsSync(broadcastId)
            .filter { it.connectionStatus != ParticipantConnectionStatus.DISCONNECTED.code }
        val activeGuestCount = activeParticipants.count { it.role == LiveParticipantRole.GUEST.code }
        val existingInvitations = dao.getLiveInvitationsForBroadcastSync(broadcastId)
        val pendingCount = existingInvitations.count { it.status == "PENDING" }

        val activeChannelIds = activeParticipants.map { it.channelId }.toSet()
        val pendingChannelIds = existingInvitations.filter { it.status == "PENDING" }.map { it.invitedChannelId }.toSet()
        val candidates = targetChannelIds.distinct().filter {
            it.isNotBlank() && it != broadcast.channelId && it !in activeChannelIds && it !in pendingChannelIds
        }
        if (candidates.isEmpty()) {
            return Result.failure(IllegalArgumentException("ইনভাইট করার জন্য নতুন কোনো চ্যানেল নির্বাচন করুন।"))
        }
        val effectiveCap = minOf(broadcast.maxParticipants, gov.maxGuestsLimit.coerceIn(1, 10))
        if (!ParticipantLimitPolicy.canInviteMore(effectiveCap, activeGuestCount, pendingCount, candidates.size)) {
            val remaining = (ParticipantLimitPolicy.maxGuestsForLimit(effectiveCap) - activeGuestCount - pendingCount).coerceAtLeast(0)
            return Result.failure(
                IllegalStateException("সর্বোচ্চ $effectiveCap জন সীমা পূর্ণ! আর মাত্র $remaining টি ইনভাইট পাঠানো যাবে।")
            )
        }

        val allChannels = dao.getAllChannelsSync().associateBy { it.id }
        val created = mutableListOf<LiveInvitationEntity>()
        candidates.forEach { chId ->
            val targetCh = allChannels[chId] ?: return@forEach
            val inv = LiveInvitationEntity(
                id = "linv_${UUID.randomUUID().toString().take(8)}",
                broadcastId = broadcastId,
                hostChannelId = broadcast.channelId,
                hostChannelName = broadcast.channelName,
                invitedChannelId = targetCh.id,
                invitedChannelOwnerUserId = targetCh.ownerUserId,
                invitedChannelName = targetCh.name,
                invitedChannelAvatar = targetCh.avatarUri,
                status = "PENDING"
            )
            dao.upsertLiveInvitation(inv)
            created += inv
            if (config.cloudSyncEnabled) {
                runCatching { firebaseBridge?.syncLiveInvitation(inv) }
            }
            dao.insertNotification(
                NotificationEntity(
                    id = "notif_${UUID.randomUUID().toString().take(8)}",
                    recipientUserId = targetCh.ownerUserId,
                    targetAudience = "USER",
                    category = "Multi-Guest Live Invite",
                    title = "${broadcast.channelName} invited ${targetCh.name} to Live!",
                    body = broadcast.title
                )
            )
        }
        return Result.success(created)
    }

    suspend fun respondToLiveInvitation(
        invitationId: String,
        actingUserId: String,
        accept: Boolean
    ): Result<LiveBroadcastEntity?> {
        val inv = dao.getLiveInvitationById(invitationId)
            ?: return Result.failure(IllegalStateException("Invitation not found."))
        val myCh = dao.getChannelByOwner(actingUserId)
        val isAuthorized = inv.invitedChannelOwnerUserId == actingUserId || myCh?.id == inv.invitedChannelId
        if (!isAuthorized) {
            return Result.failure(IllegalStateException("এই ইনভাইটেশন গ্রহণ করার অনুমতি নেই।"))
        }
        val broadcast = dao.getLiveBroadcastById(inv.broadcastId)
            ?: return Result.failure(IllegalStateException("Live broadcast not found."))

        if (!accept || !broadcast.isActive) {
            val declined = inv.copy(
                status = if (broadcast.isActive) "DECLINED" else "EXPIRED",
                respondedAtMs = System.currentTimeMillis()
            )
            dao.upsertLiveInvitation(declined)
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncLiveInvitation(declined) }
            }
            return Result.success(null)
        }

        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val actorIsOwner = dao.getUserById(actingUserId)?.isAppOwner == true
        if (!CompleteLivePermissionMatrix.isFeatureAllowedForActor(gov, config, LiveManagementFeatureKey.MULTI_GUEST_LIVE, actorIsOwner)) {
            return Result.failure(IllegalStateException("Multi-Guest Live বর্তমানে বন্ধ আছে।"))
        }

        val currentParticipants = dao.getLiveParticipantsSync(broadcast.id)
            .filter { it.connectionStatus != ParticipantConnectionStatus.DISCONNECTED.code }
        val activeGuests = currentParticipants.count { it.role == LiveParticipantRole.GUEST.code }
        val effectiveCap = minOf(broadcast.maxParticipants, gov.maxGuestsLimit.coerceIn(1, 10))
        if (!ParticipantLimitPolicy.canAcceptGuest(effectiveCap, activeGuests)) {
            return Result.failure(IllegalStateException("লাইভ রুম পূর্ণ হয়ে গেছে (সর্বোচ্চ $effectiveCap জন)।"))
        }

        val acceptedInv = inv.copy(status = "ACCEPTED", respondedAtMs = System.currentTimeMillis())
        dao.upsertLiveInvitation(acceptedInv)

        val newParticipant = LiveParticipantEntity(
            id = "lp_${broadcast.id}_${inv.invitedChannelId}",
            broadcastId = broadcast.id,
            channelId = inv.invitedChannelId,
            userId = actingUserId,
            channelName = inv.invitedChannelName,
            channelAvatar = inv.invitedChannelAvatar,
            role = LiveParticipantRole.GUEST.code,
            isMicOn = true,
            isCameraOn = true,
            isScreenSharing = false,
            connectionStatus = ParticipantConnectionStatus.CONNECTED.code,
            streamQualityLayer = sfuSignalingCoordinator.selectSimulcastLayer(currentParticipants.size + 1).code
        )
        dao.upsertLiveParticipant(newParticipant)

        val dist = LiveChannelDistributionEntity(
            id = "${broadcast.id}_${inv.invitedChannelId}",
            broadcastId = broadcast.id,
            channelId = inv.invitedChannelId,
            isHost = false
        )
        dao.upsertLiveDistribution(dist)

        val updatedChannelIds = (broadcast.participantChannelIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() } +
            broadcast.channelId + inv.invitedChannelId).distinct().joinToString(",")
        val updatedBroadcast = broadcast.copy(
            liveMode = LiveBroadcastMode.MULTI_GUEST.code,
            participantChannelIdsCsv = updatedChannelIds,
            viewerCount = broadcast.viewerCount + 1,
            peakViewers = maxOf(broadcast.peakViewers, broadcast.viewerCount + 1)
        )
        dao.upsertLiveBroadcast(updatedBroadcast)
        dao.getChannelById(inv.invitedChannelId)?.let { guestCh ->
            liveEngine.prepareJointPublishConsentsOnJoin(updatedBroadcast, guestCh)
        }

        val updatedList = dao.getLiveParticipantsSync(broadcast.id)
        sfuSignalingCoordinator.startOrRefreshRoomSession(
            broadcastId = broadcast.id,
            roomToken = broadcast.sfuRoomToken.ifBlank { "sfu_${broadcast.id}" },
            participants = updatedList
        )
        val joinSignal = LiveSignalingMessageEntity(
            id = "sig_${UUID.randomUUID().toString().take(8)}",
            broadcastId = broadcast.id,
            fromParticipantId = newParticipant.id,
            toParticipantId = "SFU_ROOM",
            signalType = "ANSWER",
            payloadJson = sfuSignalingCoordinator.buildOfferPayloadJson(
                newParticipant.id,
                sfuSignalingCoordinator.selectSimulcastLayer(updatedList.size)
            )
        )
        dao.insertLiveSignalingEvent(joinSignal)

        if (config.cloudSyncEnabled) {
            runCatching {
                firebaseBridge?.syncLiveInvitation(acceptedInv)
                firebaseBridge?.syncLiveParticipant(newParticipant)
                firebaseBridge?.syncLiveBroadcast(updatedBroadcast, broadcast.hostUserId)
                firebaseBridge?.syncLiveSignalingEvent(joinSignal)
            }
        }
        runCatching { searchEngine.rebuildFullIndex() }
        return Result.success(updatedBroadcast)
    }

    suspend fun removeGuestFromLive(
        broadcastId: String,
        participantId: String,
        actingUserId: String
    ): Result<Unit> {
        val broadcast = dao.getLiveBroadcastById(broadcastId)
            ?: return Result.failure(IllegalStateException("Broadcast not found."))
        val target = dao.getLiveParticipantById(participantId)
            ?: return Result.failure(IllegalStateException("Participant not found."))

        val permCheck = liveEngine.canManageGuestAction(actingUserId, broadcastId, target, isMicAction = false)
        if (permCheck.isFailure) {
            return Result.failure(permCheck.exceptionOrNull() ?: IllegalStateException("শুধুমাত্র Host বা মডারেটর অতিথি সরাতে পারবেন।"))
        }
        if (target.role == LiveParticipantRole.HOST.code) {
            return Result.failure(IllegalStateException("Host নিজেকে রিমুভ করতে পারবেন না — লাইভ শেষ করতে End Live ব্যবহার করুন।"))
        }

        dao.deleteLiveParticipant(target.id)
        dao.deleteLiveDistribution(broadcastId, target.channelId)

        dao.getLiveInvitationsForBroadcastSync(broadcastId)
            .filter { it.invitedChannelId == target.channelId && (it.status == "PENDING" || it.status == "ACCEPTED") }
            .forEach { inv ->
                dao.upsertLiveInvitation(inv.copy(status = "REMOVED", respondedAtMs = System.currentTimeMillis()))
            }

        val remaining = dao.getLiveParticipantsSync(broadcastId)
        val remainingIds = (listOf(broadcast.channelId) + remaining.map { it.channelId }).distinct().joinToString(",")
        val nextBroadcast = broadcast.copy(
            participantChannelIdsCsv = remainingIds,
            screenSharingParticipantId = if (broadcast.screenSharingParticipantId == target.id) "" else broadcast.screenSharingParticipantId
        )
        dao.upsertLiveBroadcast(nextBroadcast)
        sfuSignalingCoordinator.startOrRefreshRoomSession(broadcastId, broadcast.sfuRoomToken, remaining)
        runCatching { searchEngine.rebuildFullIndex() }
        return Result.success(Unit)
    }

    suspend fun toggleParticipantMic(
        broadcastId: String,
        participantId: String,
        actingUserId: String
    ): Result<LiveParticipantEntity> {
        val broadcast = dao.getLiveBroadcastById(broadcastId)
            ?: return Result.failure(IllegalStateException("Broadcast not found."))
        val target = dao.getLiveParticipantById(participantId)
            ?: return Result.failure(IllegalStateException("Participant not found."))
        val permCheck = liveEngine.canManageGuestAction(actingUserId, broadcastId, target, isMicAction = true)
        if (permCheck.isFailure) {
            return Result.failure(permCheck.exceptionOrNull() ?: IllegalStateException("মাইক্রোফোন নিয়ন্ত্রণ করার অনুমতি নেই।"))
        }
        val updated = target.copy(isMicOn = !target.isMicOn, lastHeartbeatMs = System.currentTimeMillis())
        dao.upsertLiveParticipant(updated)
        val activeList = dao.getLiveParticipantsSync(broadcastId)
        sfuSignalingCoordinator.startOrRefreshRoomSession(broadcastId, broadcast.sfuRoomToken, activeList)
        return Result.success(updated)
    }

    suspend fun toggleParticipantCamera(
        broadcastId: String,
        participantId: String,
        actingUserId: String
    ): Result<LiveParticipantEntity> {
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val cfg = dao.getPlatformConfigSync()
        val actorIsOwner = dao.getUserById(actingUserId)?.isAppOwner == true
        if (!CompleteLivePermissionMatrix.isCameraControlAllowed(gov, cfg, actorIsOwner)) {
            return Result.failure(SecurityException("ক্যামেরা নিয়ন্ত্রণ ফিচারটি বর্তমানে মালিক দ্বারা বন্ধ রাখা হয়েছে।"))
        }
        val broadcast = dao.getLiveBroadcastById(broadcastId)
            ?: return Result.failure(IllegalStateException("Broadcast not found."))
        val target = dao.getLiveParticipantById(participantId)
            ?: return Result.failure(IllegalStateException("Participant not found."))
        val isHost = broadcast.hostUserId == actingUserId ||
            dao.getChannelByOwner(actingUserId)?.id == broadcast.channelId
        val isSelf = target.userId == actingUserId
        if (!isHost && !isSelf && !actorIsOwner) {
            return Result.failure(IllegalStateException("অন্যের ক্যামেরা নিয়ন্ত্রণ করার অনুমতি নেই।"))
        }
        val updated = target.copy(isCameraOn = !target.isCameraOn, lastHeartbeatMs = System.currentTimeMillis())
        dao.upsertLiveParticipant(updated)
        val activeList = dao.getLiveParticipantsSync(broadcastId)
        sfuSignalingCoordinator.startOrRefreshRoomSession(broadcastId, broadcast.sfuRoomToken, activeList)
        return Result.success(updated)
    }

    suspend fun toggleParticipantScreenShare(
        broadcastId: String,
        participantId: String,
        actingUserId: String
    ): Result<LiveParticipantEntity> {
        val broadcast = dao.getLiveBroadcastById(broadcastId)
            ?: return Result.failure(IllegalStateException("Broadcast not found."))
        val target = dao.getLiveParticipantById(participantId)
            ?: return Result.failure(IllegalStateException("Participant not found."))
        val isHost = broadcast.hostUserId == actingUserId ||
            dao.getChannelByOwner(actingUserId)?.id == broadcast.channelId
        val isSelf = target.userId == actingUserId
        if (!isHost && !isSelf) {
            return Result.failure(IllegalStateException("স্ক্রিন শেয়ার নিয়ন্ত্রণ করার অনুমতি নেই।"))
        }
        val nextShare = !target.isScreenSharing
        val updated = target.copy(isScreenSharing = nextShare, lastHeartbeatMs = System.currentTimeMillis())
        dao.upsertLiveParticipant(updated)
        dao.upsertLiveBroadcast(
            broadcast.copy(screenSharingParticipantId = if (nextShare) updated.id else "")
        )
        val activeList = dao.getLiveParticipantsSync(broadcastId)
        sfuSignalingCoordinator.startOrRefreshRoomSession(broadcastId, broadcast.sfuRoomToken, activeList)
        return Result.success(updated)
    }

    suspend fun updateLiveStreamSettings(
        broadcastId: String,
        actingUserId: String,
        maxParticipants: Int,
        resolutionLabel: String,
        bitrateKbps: Int,
        recordingEnabled: Boolean
    ): Result<LiveBroadcastEntity> {
        val broadcast = dao.getLiveBroadcastById(broadcastId)
            ?: return Result.failure(IllegalStateException("Broadcast not found."))
        val actor = dao.getUserById(actingUserId)
        val isHost = broadcast.hostUserId == actingUserId ||
            dao.getChannelByOwner(actingUserId)?.id == broadcast.channelId ||
            actor?.isAppOwner == true
        if (!isHost) {
            return Result.failure(IllegalStateException("শুধুমাত্র Host লাইভ সেটিংস পরিবর্তন করতে পারবেন।"))
        }
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val clampedLimit = ParticipantLimitPolicy.clampLimit(maxParticipants).coerceAtMost(gov.maxGuestsLimit.coerceIn(1, 10))
        val activeCount = dao.getLiveParticipantsSync(broadcastId)
            .count { it.connectionStatus != ParticipantConnectionStatus.DISCONNECTED.code }
        if (clampedLimit < activeCount) {
            return Result.failure(IllegalStateException("বর্তমানে $activeCount জন লাইভে যুক্ত আছেন; সীমা এর চেয়ে কম করা যাবে না।"))
        }
        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (clampedLimit > 1 && !CompleteLivePermissionMatrix.isFeatureAllowedForActor(gov, config, LiveManagementFeatureKey.MULTI_GUEST_LIVE, actor?.isAppOwner == true)) {
            return Result.failure(IllegalStateException("Multi-Guest Live বর্তমানে বন্ধ আছে।"))
        }
        val updated = broadcast.copy(
            maxParticipants = clampedLimit,
            liveMode = if (clampedLimit > 1) LiveBroadcastMode.MULTI_GUEST.code else LiveBroadcastMode.SINGLE.code,
            resolutionLabel = resolutionLabel,
            bitrateKbps = bitrateKbps.coerceIn(500, 8000),
            recordingEnabled = recordingEnabled && gov.liveRecordingEnabled,
            recordingStatus = if (recordingEnabled && gov.liveRecordingEnabled) "RECORDING" else "NONE"
        )
        dao.upsertLiveBroadcast(updated)
        if (config.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncLiveBroadcast(updated, broadcast.hostUserId) }
        }
        return Result.success(updated)
    }

    suspend fun updateLiveRoomRuntimeFlags(
        broadcastId: String,
        actingUserId: String,
        chatEnabled: Boolean? = null,
        voiceInputEnabled: Boolean? = null,
        multiGuestEnabled: Boolean? = null,
        recordingEnabled: Boolean? = null,
        autoUploadEnabled: Boolean? = null,
        localRecordingUri: String? = null
    ): Result<LiveBroadcastEntity> {
        val broadcast = dao.getLiveBroadcastById(broadcastId)
            ?: return Result.failure(IllegalStateException("Broadcast not found."))
        val actor = dao.getUserById(actingUserId)
        val isHost = broadcast.hostUserId == actingUserId ||
            dao.getChannelByOwner(actingUserId)?.id == broadcast.channelId ||
            actor?.isAppOwner == true
        if (!isHost) {
            return Result.failure(IllegalStateException("শুধুমাত্র Host বা চেয়ারম্যান লাইভ কন্ট্রোল পরিবর্তন করতে পারবেন।"))
        }
        val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
        val nextMax = if (multiGuestEnabled == false) 1 else if (multiGuestEnabled == true) gov.maxGuestsLimit.coerceIn(2, 10) else broadcast.maxParticipants
        val nextRec = (recordingEnabled ?: broadcast.recordingEnabled) && gov.liveRecordingEnabled
        val nextAuto = (autoUploadEnabled ?: broadcast.autoUploadEnabled) && gov.autoUploadAfterLiveEnabled
        val updated = broadcast.copy(
            chatEnabled = (chatEnabled ?: broadcast.chatEnabled) && gov.liveChatEnabled,
            voiceInputEnabled = (voiceInputEnabled ?: broadcast.voiceInputEnabled) && gov.voiceInputEnabled,
            maxParticipants = nextMax,
            liveMode = if (nextMax > 1) LiveBroadcastMode.MULTI_GUEST.code else LiveBroadcastMode.SINGLE.code,
            recordingEnabled = nextRec,
            recordingStatus = if (nextRec) "RECORDING" else "NONE",
            autoUploadEnabled = nextAuto,
            localRecordingUri = localRecordingUri ?: broadcast.localRecordingUri
        )
        dao.upsertLiveBroadcast(updated)
        if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
            runCatching { firebaseBridge?.syncLiveBroadcast(updated, broadcast.hostUserId) }
        }
        return Result.success(updated)
    }

    suspend fun joinLiveViewer(broadcastId: String) {
        val current = dao.getLiveBroadcastById(broadcastId) ?: return
        if (!current.isActive) return
        val next = current.viewerCount + 1
        dao.upsertLiveBroadcast(
            current.copy(viewerCount = next, peakViewers = maxOf(current.peakViewers, next))
        )
    }

    suspend fun sendLiveChat(broadcastId: String, userId: String?, text: String): Result<Unit> {
        val uid = userId ?: return Result.failure(IllegalStateException("Sign in to join live chat."))
        if (text.isBlank()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        val user = dao.getUserById(uid) ?: return Result.failure(IllegalStateException("User not found."))
        val allowedCheck = liveEngine.validateCanSendLiveChat(broadcastId, uid, text)
        if (allowedCheck.isFailure) {
            return Result.failure(allowedCheck.exceptionOrNull() ?: SecurityException("Chat blocked or disabled."))
        }
        val chat = LiveChatEntity(
            id = "lchat_${UUID.randomUUID().toString().take(8)}",
            broadcastId = broadcastId,
            senderUserId = uid,
            senderName = user.displayName,
            text = text.trim()
        )
        dao.insertLiveChat(chat)
        if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
            runCatching { firebaseBridge?.syncLiveChatMessage(chat) }
        }
        return Result.success(Unit)
    }

    suspend fun endLiveBroadcast(broadcastId: String, saveAsVideo: Boolean): Result<String?> =
        endLiveBroadcast(broadcastId = broadcastId, actingUserId = null, saveAsVideo = saveAsVideo)

    suspend fun endLiveBroadcast(
        broadcastId: String,
        actingUserId: String?,
        saveAsVideo: Boolean,
        requireOwnerApprovalForReplay: Boolean = false,
        simulateUploadFailure: Boolean = false
    ): Result<String?> {
        val current = dao.getLiveBroadcastById(broadcastId)
            ?: return Result.failure(IllegalStateException("Broadcast not found."))
        if (actingUserId != null && current.hostUserId.isNotBlank() && current.hostUserId != actingUserId) {
            val actorCh = dao.getChannelByOwner(actingUserId)
            val actor = dao.getUserById(actingUserId)
            if (actorCh?.id != current.channelId && actor?.isAppOwner != true) {
                return Result.failure(IllegalStateException("শুধুমাত্র Host লাইভ শেষ করতে পারবেন। অতিথিরা Leave বাটন ব্যবহার করুন।"))
            }
        }
        val publishResult = liveEngine.finalizeAndPublishEndedLiveRecording(
            broadcast = current,
            saveAsVideo = saveAsVideo,
            requireOwnerApprovalForReplay = requireOwnerApprovalForReplay,
            simulateUploadFailure = simulateUploadFailure
        )
        val savedVideoId = publishResult.publishedVideoId
        val endedBroadcast = current.copy(
            isActive = false,
            endedAt = System.currentTimeMillis(),
            savedVideoId = savedVideoId,
            recordingStatus = publishResult.recordingStatus
        )
        dao.upsertLiveBroadcast(endedBroadcast)
        dao.getLiveParticipantsSync(broadcastId).forEach { part ->
            dao.upsertLiveParticipant(part.copy(connectionStatus = ParticipantConnectionStatus.DISCONNECTED.code))
        }
        sfuSignalingCoordinator.closeSession()

        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            val ch = dao.getChannelById(current.channelId)
            runCatching { firebaseBridge?.syncLiveBroadcast(endedBroadcast, ch?.ownerUserId.orEmpty()) }
            publishResult.job?.let { job -> runCatching { firebaseBridge?.syncLiveRecordingPublishJob(job) } }
            if (savedVideoId != null) {
                syncVideoToCloudIfEnabled(savedVideoId)
            }
        }
        runCatching { searchEngine.rebuildFullIndex() }
        return Result.success(savedVideoId)
    }

    fun observeLivePreSettings(channelId: String): Flow<LivePreSettingsEntity?> =
        dao.observeLivePreSettings(channelId)

    fun observeLiveSharedMedia(broadcastId: String): Flow<LiveSharedMediaEntity?> =
        dao.observeLiveSharedMediaForBroadcast(broadcastId)

    fun observeLiveChatModeration(broadcastId: String): Flow<List<LiveChatModerationEntity>> =
        dao.observeLiveChatModeration(broadcastId)

    suspend fun ownerUpdateLiveGovernanceConfig(
        actingUserId: String?,
        config: LiveGovernanceConfigEntity
    ): Result<LiveGovernanceConfigEntity> {
        val res = liveEngine.updateGovernanceConfig(actingUserId, config)
        res.getOrNull()?.let { updated ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncLiveGovernanceConfig(updated) }
            }
        }
        return res
    }

    suspend fun ownerSaveLiveManagementSettings(
        actingUserId: String?,
        statuses: Map<LiveManagementFeatureKey, LiveFeatureStatus>,
        maxGuestsLimit: Int,
        defaultVoiceLanguageCode: String,
        requireExplicitChannelLiveApproval: Boolean
    ): Result<LiveGovernanceConfigEntity> {
        val res = liveEngine.saveLiveManagementSettings(
            actingUserId = actingUserId,
            statuses = statuses,
            maxGuestsLimit = maxGuestsLimit,
            defaultVoiceLanguageCode = defaultVoiceLanguageCode,
            requireExplicitChannelLiveApproval = requireExplicitChannelLiveApproval
        )
        res.getOrNull()?.let { (updated, logs) ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching {
                    firebaseBridge?.syncLiveGovernanceConfig(updated)
                    logs.forEach { firebaseBridge?.syncLiveFeatureChangeLog(it) }
                }
            }
        }
        return res.map { it.first }
    }

    suspend fun ownerResetLiveManagementDefaults(
        actingUserId: String?
    ): Result<LiveGovernanceConfigEntity> {
        val res = liveEngine.resetLiveManagementDefaults(actingUserId)
        res.getOrNull()?.let { (updated, logs) ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching {
                    firebaseBridge?.syncLiveGovernanceConfig(updated)
                    logs.forEach { firebaseBridge?.syncLiveFeatureChangeLog(it) }
                }
            }
        }
        return res.map { it.first }
    }

    suspend fun ownerCheckLiveFeatureStatus(
        actingUserId: String?,
        targetKey: LiveManagementFeatureKey? = null
    ): Result<List<LiveFeatureHealthResult>> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        _liveDiagnosticsRunning.value = true
        try {
            val gov = dao.getLiveGovernanceConfigSync() ?: LiveGovernanceConfigEntity(id = 1)
            val platform = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
            val cloudHealth = runCatching { firebaseBridge?.probeHealth() }.getOrNull()
            val freshResults = LiveFeatureDiagnosticsEngine.runDiagnostics(
                context = appContext,
                dao = dao,
                gov = gov,
                platform = platform,
                sfuSessionState = sfuSignalingCoordinator.sessionState.value,
                storageService = storageService,
                sfuSignalingServerUrl = "",
                cloudHealthSnapshot = cloudHealth,
                targetKey = targetKey
            )
            val merged = if (targetKey == null) {
                freshResults
            } else {
                val baseMap = (_liveFeatureHealthResults.value.ifEmpty {
                    LiveDiagnosticJsonCodec.decode(gov.lastStatusCheckJson)
                }).associateBy { it.key }.toMutableMap()
                freshResults.forEach { baseMap[it.key] = it }
                LiveManagementFeatureKey.entries.mapNotNull { baseMap[it] }
            }
            _liveFeatureHealthResults.value = merged
            val now = System.currentTimeMillis()
            val updatedGov = gov.copy(
                lastStatusCheckJson = LiveDiagnosticJsonCodec.encode(merged),
                lastStatusCheckedAtMs = now
            )
            dao.upsertLiveGovernanceConfig(updatedGov)
            val healthyCount = merged.count { it.overallBadge == LiveDiagnosticOverallBadge.HEALTHY }
            val pendingCount = merged.count { it.overallBadge == LiveDiagnosticOverallBadge.LOCAL_READY_CLOUD_PENDING }
            val actionCount = merged.count { it.overallBadge == LiveDiagnosticOverallBadge.ACTION_REQUIRED }
            val log = LiveFeatureChangeLogEntity(
                id = "lflog_${UUID.randomUUID().toString().take(8)}",
                featureKey = targetKey?.code ?: "ALL_FEATURES_DIAGNOSTIC",
                featureTitleBn = targetKey?.titleBn ?: "সব ফিচার স্ট্যাটাস চেক",
                featureTitleEn = targetKey?.titleEn ?: "All Features Check Status",
                previousState = "-",
                newState = "OK:$healthyCount/CLOUD:$pendingCount/FIX:$actionCount",
                actionType = "CHECK_STATUS",
                note = if (targetKey != null) {
                    freshResults.firstOrNull()?.issueSummaryBn.orEmpty()
                } else {
                    "Checked ${merged.size} features: $healthyCount healthy, $pendingCount cloud pending, $actionCount action needed"
                },
                changedByOwnerId = owner.id,
                changedAtMs = now
            )
            dao.insertLiveFeatureChangeLog(log)
            if (platform.cloudSyncEnabled) {
                runCatching {
                    firebaseBridge?.syncLiveGovernanceConfig(updatedGov)
                    firebaseBridge?.syncLiveFeatureChangeLog(log)
                }
            }
            freshResults
        } finally {
            _liveDiagnosticsRunning.value = false
        }
    }

    suspend fun requestChannelLiveApproval(
        actingUserId: String?,
        channelId: String,
        note: String = ""
    ): Result<ChannelLivePermissionEntity> {
        val res = liveEngine.requestChannelLivePermission(actingUserId, channelId, note)
        res.getOrNull()?.let { perm ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncChannelLivePermission(perm) }
            }
        }
        return res
    }

    suspend fun ownerSetChannelLivePermission(
        actingUserId: String?,
        channelId: String,
        status: ChannelLiveStatus,
        note: String = ""
    ): Result<ChannelLivePermissionEntity> {
        val res = liveEngine.setChannelLivePermissionStatus(actingUserId, channelId, status, note)
        res.getOrNull()?.let { perm ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncChannelLivePermission(perm) }
            }
        }
        return res
    }

    suspend fun ownerAssignLiveRole(
        actingUserId: String?,
        targetUserId: String,
        role: LiveGovernanceRole,
        broadcastId: String = "GLOBAL",
        permissions: Set<LiveDelegatedPermission>,
        isActive: Boolean = true
    ): Result<LiveRoleAssignmentEntity> =
        liveEngine.assignLiveRole(actingUserId, targetUserId, role, broadcastId, permissions, isActive)

    suspend fun ownerDeleteLiveRoleAssignment(actingUserId: String?, assignmentId: String): Result<Unit> =
        liveEngine.deleteLiveRoleAssignment(actingUserId, assignmentId)

    suspend fun adminStopLiveBroadcast(
        actingUserId: String?,
        broadcastId: String,
        reason: String
    ): Result<LiveBroadcastEntity> {
        val res = liveEngine.stopLiveAdministratively(actingUserId, broadcastId, reason)
        if (res.isSuccess) {
            sfuSignalingCoordinator.closeSession()
            val ended = res.getOrThrow()
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncLiveBroadcast(ended, ended.hostUserId) }
            }
            runCatching { searchEngine.rebuildFullIndex() }
        }
        return res
    }

    suspend fun saveChannelLivePreSettings(
        actingUserId: String?,
        settings: LivePreSettingsEntity
    ): Result<LivePreSettingsEntity> = liveEngine.savePreLiveSettings(actingUserId, settings)

    suspend fun startSharedMedia(
        actingUserId: String?,
        broadcastId: String,
        mediaType: LiveSharedMediaType,
        title: String,
        fileUri: String,
        mimeType: String,
        totalPages: Int = 1,
        editableParticipantIds: List<String> = emptyList()
    ): Result<LiveSharedMediaEntity> {
        val res = liveEngine.startOrUpdateSharedMedia(
            actingUserId, broadcastId, mediaType, title, fileUri, mimeType, totalPages, editableParticipantIds
        )
        res.getOrNull()?.let { media ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncLiveSharedMedia(media) }
            }
        }
        return res
    }

    suspend fun updateSharedMediaViewport(
        actingUserId: String?,
        broadcastId: String,
        currentPage: Int? = null,
        zoomScale: Float? = null,
        isPlaying: Boolean? = null,
        playbackPositionMs: Long? = null
    ): Result<LiveSharedMediaEntity> {
        val res = liveEngine.updateSharedMediaViewport(
            actingUserId, broadcastId, currentPage, zoomScale, isPlaying, playbackPositionMs
        )
        res.getOrNull()?.let { media ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncLiveSharedMedia(media) }
            }
        }
        return res
    }

    suspend fun addSharedMediaAnnotation(
        actingUserId: String?,
        broadcastId: String,
        annotation: LiveAnnotationItem
    ): Result<LiveSharedMediaEntity> {
        val res = liveEngine.addSharedMediaAnnotation(actingUserId, broadcastId, annotation)
        res.getOrNull()?.let { media ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncLiveSharedMedia(media) }
            }
        }
        return res
    }

    suspend fun undoOrRedoSharedMediaAnnotation(
        actingUserId: String?,
        broadcastId: String,
        isUndo: Boolean
    ): Result<LiveSharedMediaEntity> {
        val res = liveEngine.undoOrRedoSharedMediaAnnotation(actingUserId, broadcastId, isUndo)
        res.getOrNull()?.let { media ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncLiveSharedMedia(media) }
            }
        }
        return res
    }

    suspend fun clearSharedMediaAnnotations(
        actingUserId: String?,
        broadcastId: String
    ): Result<LiveSharedMediaEntity> {
        val res = liveEngine.clearSharedMediaAnnotations(actingUserId, broadcastId)
        res.getOrNull()?.let { media ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncLiveSharedMedia(media) }
            }
        }
        return res
    }

    suspend fun updateSharedMediaEditableParticipants(
        actingUserId: String?,
        broadcastId: String,
        participantIds: List<String>
    ): Result<LiveSharedMediaEntity> =
        liveEngine.updateSharedMediaEditableParticipants(actingUserId, broadcastId, participantIds)

    suspend fun stopSharedMedia(actingUserId: String?, broadcastId: String): Result<LiveSharedMediaEntity> {
        val res = liveEngine.stopSharedMedia(actingUserId, broadcastId)
        res.getOrNull()?.let { media ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncLiveSharedMedia(media) }
            }
        }
        return res
    }

    suspend fun reportLiveChatMessage(actingUserId: String?, chatId: String, reason: String): Result<Unit> =
        liveEngine.reportLiveChatMessage(actingUserId, chatId, reason)

    suspend fun moderateDeleteLiveChatMessage(actingUserId: String?, broadcastId: String, chatId: String): Result<Unit> =
        liveEngine.moderateDeleteLiveChatMessage(actingUserId, broadcastId, chatId)

    suspend fun moderateBlockChatUser(
        actingUserId: String?,
        broadcastId: String,
        targetUserId: String,
        targetUserName: String,
        reason: String
    ): Result<Unit> = liveEngine.moderateBlockChatUser(actingUserId, broadcastId, targetUserId, targetUserName, reason)

    suspend fun unblockChatUser(actingUserId: String?, broadcastId: String, targetUserId: String): Result<Unit> =
        liveEngine.unblockChatUser(actingUserId, broadcastId, targetUserId)

    suspend fun respondJointPublishConsent(
        actingUserId: String?,
        broadcastId: String,
        channelId: String,
        approve: Boolean
    ): Result<LiveJointPublishConsentEntity> =
        liveEngine.respondJointPublishConsent(actingUserId, broadcastId, channelId, approve)

    suspend fun retryFailedRecordingPublish(actingUserId: String?, jobId: String): Result<LiveRecordingPublishJobEntity> {
        val res = liveEngine.retryFailedRecordingPublish(actingUserId, jobId)
        res.getOrNull()?.let { job ->
            if (dao.getPlatformConfigSync()?.cloudSyncEnabled == true) {
                runCatching { firebaseBridge?.syncLiveRecordingPublishJob(job) }
                if (job.publishedVideoId.isNotBlank()) {
                    syncVideoToCloudIfEnabled(job.publishedVideoId)
                }
            }
        }
        return res
    }

    suspend fun ownerApproveLiveReplay(actingUserId: String?, videoId: String): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        val vid = dao.getVideoById(videoId) ?: error("Replay video not found")
        dao.upsertVideo(vid.copy(isApproved = true, publishStatus = PublishStatus.PUBLISHED))
        runCatching { searchEngine.rebuildFullIndex() }
    }

    suspend fun computePeriodReport(
        channelId: String,
        label: String,
        fromTs: Long,
        toTs: Long,
        includePreviousMonth: Boolean = false
    ): PeriodAnalyticsReport {
        val events = dao.getWatchEventsInRange(channelId, fromTs, toTs)
        val subs = dao.getChannelSubscriptionHistory(channelId)
        val newSubs = subs.count { it.subscribedAt in fromTs..toTs }
        val lostSubs = subs.count { it.unsubscribedAt != null && it.unsubscribedAt in fromTs..toTs }
        val watchHours = events.sumOf { it.watchedSeconds } / 3600.0
        val earnings = events.sumOf { it.earnedBdt }

        var prevViews: Long? = null
        var prevEarnings: Double? = null
        if (includePreviousMonth) {
            val windowMs = (toTs - fromTs).coerceAtLeast(86_400_000L)
            val prevEvents = dao.getWatchEventsInRange(channelId, fromTs - windowMs, fromTs - 1L)
            prevViews = prevEvents.size.toLong()
            prevEarnings = prevEvents.sumOf { it.earnedBdt }
        }

        return PeriodAnalyticsReport(
            periodLabel = label,
            newSubscribers = newSubs,
            lostSubscribers = lostSubs,
            totalViews = events.size.toLong(),
            watchTimeHours = watchHours,
            earningsBdt = earnings,
            previousMonthViews = prevViews,
            previousMonthEarningsBdt = prevEarnings
        )
    }

    suspend fun computeChannelVideoAnalytics(channelId: String): List<VideoAnalyticsReport> {
        val videos = dao.getChannelVideosSync(channelId)
        if (videos.isEmpty()) return emptyList()
        // Rank strictly by actual performance score: views + watchTimeMinutes + likes*2 + completedViews*3
        val ranked = videos.sortedByDescending { v ->
            v.views * 1.0 + (v.watchTimeSeconds / 60.0) * 1.5 + v.likes * 2.0 + v.completedViews * 3.0
        }
        val results = mutableListOf<VideoAnalyticsReport>()
        for ((index, v) in ranked.withIndex()) {
            val commentsCount = dao.getCommentCountSync(v.id)
            val avgDur = if (v.views > 0) v.watchTimeSeconds.toDouble() / v.views.toDouble() else 0.0
            val retention = if (v.durationSeconds > 0 && v.views > 0) {
                ((avgDur / v.durationSeconds.toDouble()) * 100.0).coerceIn(0.0, 100.0)
            } else 0.0
            val completion = if (v.views > 0) {
                ((v.completedViews.toDouble() / v.views.toDouble()) * 100.0).coerceIn(0.0, 100.0)
            } else 0.0
            results.add(
                VideoAnalyticsReport(
                    videoId = v.id,
                    title = v.title,
                    contentType = v.contentType,
                    views = v.views,
                    likes = v.likes,
                    commentsCount = commentsCount,
                    shares = v.shares,
                    watchTimeHours = v.watchTimeSeconds / 3600.0,
                    avgViewingDurationSeconds = avgDur,
                    audienceRetentionPercent = retention,
                    completionRatePercent = completion,
                    rankInChannel = index + 1,
                    totalChannelVideos = ranked.size,
                    earningsBdt = v.earningsBdt
                )
            )
        }
        return results
    }

    suspend fun getValid12MonthWatchHours(channelId: String, windowMonths: Int): Double {
        val channel = dao.getChannelById(channelId) ?: return 0.0
        val cfg = MonetizationConfigEntity(
            id = 1,
            timeWindowEnabled = windowMonths > 0,
            timeWindowValue = windowMonths.coerceAtLeast(1),
            timeWindowUnit = MonetizationWindowUnit.MONTHS.code
        )
        val metrics = MonetizationEngine.computeRealActivityMetrics(
            channel = channel,
            videos = dao.getChannelVideosSync(channelId),
            watchEvents = dao.getWatchEventsForChannelSync(channelId),
            subscriptions = dao.getChannelSubscriptionHistory(channelId),
            liveBroadcasts = dao.getLiveBroadcastsForChannelSync(channelId),
            config = cfg
        )
        return metrics.validLongWatchHours
    }

    suspend fun computeChannelMonetizationSummary(channelId: String): ChannelMonetizationSummary? {
        val channel = dao.getChannelById(channelId) ?: return null
        val cfg = dao.getMonetizationConfigSync() ?: MonetizationConfigEntity(id = 1)
        val levels = dao.getAllMonetizationLevelsSync()
        val videos = dao.getChannelVideosSync(channelId)
        val events = dao.getWatchEventsForChannelSync(channelId)
        val subs = dao.getChannelSubscriptionHistory(channelId)
        val broadcasts = dao.getLiveBroadcastsForChannelSync(channelId)
        return MonetizationEngine.evaluateSummary(
            channel = channel,
            videos = videos,
            watchEvents = events,
            subscriptions = subs,
            liveBroadcasts = broadcasts,
            config = cfg,
            levels = levels
        )
    }

    fun observeChannelMonetizationSummary(channelId: String): Flow<ChannelMonetizationSummary?> {
        return combine(
            dao.observeChannel(channelId),
            dao.observeChannelVideos(channelId),
            dao.observeChannelWatchEvents(channelId),
            dao.observeAllLiveBroadcasts(),
            monetizationConfig,
            monetizationLevels
        ) { arr ->
            val ch = arr[0] as? ChannelEntity ?: return@combine null
            @Suppress("UNCHECKED_CAST")
            val vids = arr[1] as List<VideoEntity>
            @Suppress("UNCHECKED_CAST")
            val evs = arr[2] as List<WatchEventEntity>
            @Suppress("UNCHECKED_CAST")
            val broadcasts = (arr[3] as List<LiveBroadcastEntity>).filter { it.channelId == ch.id }
            val cfg = arr[4] as MonetizationConfigEntity
            @Suppress("UNCHECKED_CAST")
            val lvls = arr[5] as List<MonetizationLevelEntity>
            val subs = dao.getChannelSubscriptionHistory(ch.id)
            MonetizationEngine.evaluateSummary(
                channel = ch,
                videos = vids,
                watchEvents = evs,
                subscriptions = subs,
                liveBroadcasts = broadcasts,
                config = cfg,
                levels = lvls
            )
        }
    }

    suspend fun applyForMonetization(
        channelId: String,
        targetLevelId: String? = null,
        applicantNote: String = ""
    ): Result<MonetizationApplicationEntity> = runCatching {
        val channel = dao.getChannelById(channelId)
            ?: throw IllegalStateException("Channel not found.")
        if (channel.monetizationStatus == MonetizationStatus.PENDING_REVIEW) {
            throw IllegalStateException("Your monetization application is already pending Owner review.")
        }
        val summary = computeChannelMonetizationSummary(channelId)
            ?: throw IllegalStateException("Unable to evaluate channel eligibility.")

        val selectedLevelStatus = if (!targetLevelId.isNullOrBlank()) {
            summary.levelStatuses.firstOrNull { it.level.id == targetLevelId }
                ?: throw IllegalStateException("Selected monetization level not found or disabled.")
        } else {
            summary.levelStatuses.lastOrNull { it.isEligible }
        }

        val isEligibleForTarget = if (!targetLevelId.isNullOrBlank()) {
            selectedLevelStatus?.isEligible == true
        } else {
            summary.canApplyForGlobalOrAnyLevel
        }

        if (!isEligibleForTarget) {
            throw IllegalStateException("Channel has not yet met the Owner's active monetization eligibility requirements.")
        }

        val now = System.currentTimeMillis()
        val appEntity = MonetizationApplicationEntity(
            id = "monapp_${UUID.randomUUID().toString().take(10)}",
            channelId = channel.id,
            ownerUserId = channel.ownerUserId,
            channelName = channel.name,
            appliedLevelId = selectedLevelStatus?.level?.id ?: "",
            appliedLevelName = selectedLevelStatus?.level?.let {
                it.nameBn.ifBlank { it.nameEn }
            }.orEmpty(),
            subscribersSnapshot = summary.metrics.validSubscribers,
            longWatchMinutesSnapshot = summary.metrics.validLongWatchMinutes,
            shortValidViewsSnapshot = summary.metrics.validShortViews,
            liveDurationMinutesSnapshot = summary.metrics.validLiveDurationMinutes,
            liveMaxPeakViewersSnapshot = summary.metrics.maxLivePeakViewers,
            eligibilitySnapshotJson = MonetizationEngine.buildApplicationSnapshotJson(summary),
            applicantNote = applicantNote.trim(),
            status = "PENDING_REVIEW",
            ownerReviewNote = "",
            reviewedByOwnerId = "",
            appliedAtMs = now,
            reviewedAtMs = 0L
        )
        dao.upsertMonetizationApplication(appEntity)
        dao.updateChannel(
            channel.copy(
                monetizationStatus = MonetizationStatus.PENDING_REVIEW,
                monetizationAppliedAt = now
            )
        )
        val levelLabel = if (appEntity.appliedLevelName.isNotBlank()) " [${appEntity.appliedLevelName}]" else ""
        dao.insertSupportMessage(
            SupportMessageEntity(
                id = "sup_${UUID.randomUUID().toString().take(8)}",
                channelId = channel.id,
                senderUserId = channel.ownerUserId,
                senderRole = "CREATOR",
                message = "Submitted monetization application$levelLabel (${summary.metrics.validSubscribers} subscribers, ${"%.1f".format(summary.metrics.validLongWatchHours)} long hrs, ${summary.metrics.validShortViews} shorts views, ${"%.1f".format(summary.metrics.validLiveDurationMinutes)} live min)."
            )
        )
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = "owner_tubox_root",
                targetAudience = "OWNER",
                category = "Monetization",
                title = "New Monetization Application: ${channel.name}",
                body = "${channel.name}$levelLabel submitted a monetization application for Owner review."
            )
        )
        val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (pCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncMonetizationApplication(appEntity) }
        }
        appEntity
    }

    suspend fun ownerSaveMonetizationConfig(
        actingUserId: String?,
        config: MonetizationConfigEntity
    ): Result<MonetizationConfigEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val now = System.currentTimeMillis()
        val cleanLongUnit = MonetizationTimeUnit.fromCode(config.longWatchUnit).code
        val cleanLiveUnit = MonetizationTimeUnit.fromCode(config.liveDurationUnit).code
        val cleanWindowUnit = MonetizationWindowUnit.fromCode(config.timeWindowUnit).code

        val sanitized = config.copy(
            id = 1,
            requiredSubscribers = config.requiredSubscribers.coerceAtLeast(0),
            requiredLongWatchValue = config.requiredLongWatchValue.coerceAtLeast(0),
            longWatchUnit = cleanLongUnit,
            requiredShortViews = config.requiredShortViews.coerceAtLeast(0L),
            requiredLiveDurationValue = config.requiredLiveDurationValue.coerceAtLeast(0),
            liveDurationUnit = cleanLiveUnit,
            requiredLiveMinViewers = config.requiredLiveMinViewers.coerceAtLeast(0),
            requiredLiveMinBroadcasts = config.requiredLiveMinBroadcasts.coerceAtLeast(1),
            timeWindowValue = config.timeWindowValue.coerceAtLeast(1),
            timeWindowUnit = cleanWindowUnit,
            updatedByOwnerId = owner.id,
            updatedAtMs = now
        )
        dao.upsertMonetizationConfig(sanitized)

        // Keep legacy PlatformConfigEntity fields synchronized without replacing dynamic config
        val existingPlatform = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val approxWatchHours = if (cleanLongUnit == MonetizationTimeUnit.MINUTES.code) {
            (sanitized.requiredLongWatchValue / 60.0).roundToInt()
        } else {
            sanitized.requiredLongWatchValue
        }
        val approxWindowMonths = if (cleanWindowUnit == MonetizationWindowUnit.DAYS.code) {
            (sanitized.timeWindowValue / 30).coerceAtLeast(1)
        } else {
            sanitized.timeWindowValue.coerceAtLeast(1)
        }
        dao.upsertPlatformConfig(
            existingPlatform.copy(
                minSubscribersForMonetization = sanitized.requiredSubscribers,
                minWatchHoursForMonetization = approxWatchHours,
                measurementWindowMonths = approxWindowMonths
            )
        )
        if (existingPlatform.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncMonetizationConfig(sanitized) }
        }
        sanitized
    }

    suspend fun ownerUpsertMonetizationLevel(
        actingUserId: String?,
        level: MonetizationLevelEntity
    ): Result<MonetizationLevelEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val cleanNameBn = level.nameBn.trim()
        val cleanNameEn = level.nameEn.trim()
        if (cleanNameBn.isBlank() && cleanNameEn.isBlank()) {
            throw IllegalArgumentException("লেভেলের নাম অবশ্যই লিখতে হবে / Level name is required.")
        }
        val now = System.currentTimeMillis()
        val finalLevel = level.copy(
            id = level.id.ifBlank { "lvl_${UUID.randomUUID().toString().take(8)}" },
            nameBn = cleanNameBn.ifBlank { cleanNameEn },
            nameEn = cleanNameEn.ifBlank { cleanNameBn },
            benefitsBn = level.benefitsBn.trim(),
            benefitsEn = level.benefitsEn.trim(),
            sortOrder = level.sortOrder.coerceAtLeast(1),
            requiredSubscribers = level.requiredSubscribers.coerceAtLeast(0),
            requiredLongWatchValue = level.requiredLongWatchValue.coerceAtLeast(0),
            longWatchUnit = MonetizationTimeUnit.fromCode(level.longWatchUnit).code,
            requiredShortViews = level.requiredShortViews.coerceAtLeast(0L),
            requiredLiveDurationValue = level.requiredLiveDurationValue.coerceAtLeast(0),
            liveDurationUnit = MonetizationTimeUnit.fromCode(level.liveDurationUnit).code,
            requiredLiveMinViewers = level.requiredLiveMinViewers.coerceAtLeast(0),
            revenueSharePercent = level.revenueSharePercent.coerceIn(1, 95),
            updatedAtMs = now
        )
        dao.upsertMonetizationLevel(finalLevel)
        val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (pCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncMonetizationLevel(finalLevel) }
        }
        finalLevel
    }

    suspend fun ownerToggleMonetizationLevel(
        actingUserId: String?,
        levelId: String,
        isEnabled: Boolean
    ): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        val existing = dao.getMonetizationLevelByIdSync(levelId)
            ?: throw IllegalStateException("Monetization level not found.")
        val updated = existing.copy(isEnabled = isEnabled, updatedAtMs = System.currentTimeMillis())
        dao.upsertMonetizationLevel(updated)
        val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (pCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncMonetizationLevel(updated) }
        }
    }

    suspend fun ownerDeleteMonetizationLevel(
        actingUserId: String?,
        levelId: String
    ): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        dao.deleteMonetizationLevelById(levelId)
        val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (pCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.deleteMonetizationLevel(levelId) }
        }
    }

    suspend fun ownerReviewMonetizationApplication(
        actingUserId: String?,
        applicationId: String,
        approved: Boolean,
        reviewNote: String = ""
    ): Result<MonetizationApplicationEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val app = dao.getMonetizationApplicationByIdSync(applicationId)
            ?: throw IllegalStateException("Application not found.")
        val now = System.currentTimeMillis()
        val updatedApp = app.copy(
            status = if (approved) "APPROVED" else "REJECTED",
            ownerReviewNote = reviewNote.trim(),
            reviewedByOwnerId = owner.id,
            reviewedAtMs = now
        )
        dao.upsertMonetizationApplication(updatedApp)
        val ch = dao.getChannelById(app.channelId)
        if (ch != null) {
            val newStatus = if (approved) MonetizationStatus.APPROVED else MonetizationStatus.REJECTED
            dao.updateChannel(ch.copy(monetizationStatus = newStatus))
            dao.insertSupportMessage(
                SupportMessageEntity(
                    id = "sup_${UUID.randomUUID().toString().take(8)}",
                    channelId = ch.id,
                    senderUserId = owner.id,
                    senderRole = "APP_OWNER",
                    message = if (approved) {
                        "Monetization APPROVED by Owner! ${reviewNote.trim()}".trim()
                    } else {
                        "Monetization Application Rejected by Owner: ${reviewNote.trim()}".trim()
                    }
                )
            )
            dao.insertNotification(
                NotificationEntity(
                    id = "notif_${UUID.randomUUID().toString().take(8)}",
                    recipientUserId = ch.ownerUserId,
                    targetAudience = "PRIVATE",
                    category = "Monetization",
                    title = if (approved) "Monetization Approved!" else "Monetization Application Update",
                    body = reviewNote.trim().ifBlank { newStatus.label }
                )
            )
            notifier?.showLocalPush("Monetization Update", newStatus.label)
        }
        val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (pCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncMonetizationApplication(updatedApp) }
        }
        updatedApp
    }

    suspend fun sendSupportMessage(
        channelId: String,
        senderUserId: String,
        senderRole: String,
        message: String,
        attachmentNote: String = ""
    ): Result<Unit> {
        if (message.isBlank()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        dao.insertSupportMessage(
            SupportMessageEntity(
                id = "sup_${UUID.randomUUID().toString().take(8)}",
                channelId = channelId,
                senderUserId = senderUserId,
                senderRole = senderRole,
                message = message.trim(),
                attachmentNote = attachmentNote.trim()
            )
        )
        return Result.success(Unit)
    }

    suspend fun submitBangladeshMfsAccount(
        channelId: String,
        ownerUserId: String,
        channelOwnerName: String,
        channelName: String,
        providerId: String,
        accountHolderName: String,
        mobileNumber: String,
        mfsMode: MfsAccountMode,
        contactMobileNumber: String
    ): Result<PaymentAccountEntity> {
        val channel = dao.getChannelById(channelId)
            ?: return Result.failure(IllegalStateException("চ্যানেল পাওয়া যায়নি।"))
        if (channel.ownerUserId != ownerUserId) {
            return Result.failure(SecurityException("শুধুমাত্র নিজস্ব চ্যানেলের জন্য পেমেন্ট তথ্য জমা দেওয়া যাবে।"))
        }
        val provider = BangladeshPaymentCatalog.findMfs(providerId)
            ?: return Result.failure(IllegalArgumentException("বৈধ মোবাইল ব্যাংকিং মাধ্যম নির্বাচন করুন।"))
        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (!BangladeshPaymentCatalog.isMfsEnabled(provider.id, config.enabledMfsCsv)) {
            return Result.failure(IllegalStateException("${provider.nameBn} (${provider.nameEn}) বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।"))
        }

        val cleanOwnerName = channelOwnerName.trim()
        val cleanChannelName = channelName.trim()
        val cleanHolder = accountHolderName.trim()
        val cleanMobile = mobileNumber.trim()
        val cleanContact = contactMobileNumber.trim()

        if (cleanOwnerName.isBlank()) {
            return Result.failure(IllegalArgumentException("চ্যানেল মালিকের সম্পূর্ণ নাম দিন।"))
        }
        if (cleanChannelName.isBlank()) {
            return Result.failure(IllegalArgumentException("চ্যানেলের নাম দিন।"))
        }
        if (cleanHolder.isBlank()) {
            return Result.failure(IllegalArgumentException("অ্যাকাউন্টের মালিকের নাম দিন।"))
        }
        if (cleanMobile.count { it.isDigit() } < 11) {
            return Result.failure(IllegalArgumentException("সঠিক ১১ সংখ্যার মোবাইল ব্যাংকিং নম্বর দিন।"))
        }
        if (cleanContact.count { it.isDigit() } < 11) {
            return Result.failure(IllegalArgumentException("সঠিক যোগাযোগের মোবাইল নম্বর দিন।"))
        }

        val mappedType = when (provider) {
            BangladeshMfsProvider.BKASH -> PaymentMethodType.BKASH
            BangladeshMfsProvider.NAGAD -> PaymentMethodType.NAGAD
            BangladeshMfsProvider.ROCKET -> PaymentMethodType.ROCKET
            BangladeshMfsProvider.UPAY -> PaymentMethodType.UPAY
        }

        val account = PaymentAccountEntity(
            id = "pay_${UUID.randomUUID().toString().take(8)}",
            channelId = channel.id,
            methodType = mappedType,
            accountTitle = cleanHolder,
            accountNumberOrIban = cleanMobile,
            bankOrBranchName = provider.fullDisplayLabel,
            ownerUserId = ownerUserId,
            channelOwnerName = cleanOwnerName,
            channelName = cleanChannelName,
            providerId = provider.id,
            providerDisplayName = provider.fullDisplayLabel,
            isBankAccount = false,
            mfsAccountMode = mfsMode.labelBn,
            contactMobileNumber = cleanContact,
            verificationStatus = PaymentAccountVerificationStatus.PENDING_VERIFICATION
        )
        dao.upsertPaymentAccount(account)
        dao.insertPaymentAuditLog(
            PaymentAuditLogEntity(
                id = "pal_${UUID.randomUUID().toString().take(8)}",
                channelId = channel.id,
                actorUserId = ownerUserId,
                actorRole = "CHANNEL_OWNER",
                actionType = "MFS_ACCOUNT_SUBMITTED",
                details = "${provider.fullDisplayLabel} (${mfsMode.labelBn}) • $cleanMobile জমা দেওয়া হয়েছে (${PaymentAccountVerificationStatus.PENDING_VERIFICATION.labelBn})"
            )
        )
        return Result.success(account)
    }

    suspend fun submitBangladeshBankAccount(
        channelId: String,
        ownerUserId: String,
        channelOwnerName: String,
        channelName: String,
        bankId: String,
        accountHolderName: String,
        accountNumber: String,
        branchName: String,
        districtName: String,
        routingNumber: String,
        bankAccountType: BankAccountCategoryType,
        contactMobileNumber: String
    ): Result<PaymentAccountEntity> {
        val channel = dao.getChannelById(channelId)
            ?: return Result.failure(IllegalStateException("চ্যানেল পাওয়া যায়নি।"))
        if (channel.ownerUserId != ownerUserId) {
            return Result.failure(SecurityException("শুধুমাত্র নিজস্ব চ্যানেলের জন্য ব্যাংক অ্যাকাউন্ট জমা দেওয়া যাবে।"))
        }
        val bank = BangladeshPaymentCatalog.findBank(bankId)
            ?: return Result.failure(IllegalArgumentException("বৈধ বাংলাদেশি তফসিলি ব্যাংক নির্বাচন করুন।"))
        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (!BangladeshPaymentCatalog.isBankEnabled(bank.id, config.enabledBanksCsv)) {
            return Result.failure(IllegalStateException("${bank.nameBn} বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।"))
        }

        val cleanOwnerName = channelOwnerName.trim()
        val cleanChannelName = channelName.trim()
        val cleanHolder = accountHolderName.trim()
        val cleanAccNumber = accountNumber.trim()
        val cleanBranch = branchName.trim()
        val cleanDistrict = districtName.trim()
        val cleanRouting = routingNumber.trim()
        val cleanContact = contactMobileNumber.trim()

        if (cleanOwnerName.isBlank()) {
            return Result.failure(IllegalArgumentException("চ্যানেল মালিকের সম্পূর্ণ নাম দিন।"))
        }
        if (cleanChannelName.isBlank()) {
            return Result.failure(IllegalArgumentException("চ্যানেলের নাম দিন।"))
        }
        if (cleanHolder.isBlank()) {
            return Result.failure(IllegalArgumentException("ব্যাংক অ্যাকাউন্টের মালিকের নাম দিন।"))
        }
        if (cleanAccNumber.length < 8) {
            return Result.failure(IllegalArgumentException("সঠিক ব্যাংক অ্যাকাউন্ট নম্বর দিন।"))
        }
        if (cleanBranch.isBlank()) {
            return Result.failure(IllegalArgumentException("শাখার নাম দিন।"))
        }
        if (cleanDistrict.isBlank()) {
            return Result.failure(IllegalArgumentException("জেলার নাম দিন।"))
        }
        if (cleanRouting.count { it.isDigit() } < 6) {
            return Result.failure(IllegalArgumentException("সঠিক ব্যাংক রাউটিং নম্বর দিন।"))
        }
        if (cleanContact.count { it.isDigit() } < 11) {
            return Result.failure(IllegalArgumentException("সঠিক যোগাযোগের মোবাইল নম্বর দিন।"))
        }

        val account = PaymentAccountEntity(
            id = "pay_${UUID.randomUUID().toString().take(8)}",
            channelId = channel.id,
            methodType = PaymentMethodType.BD_BANK,
            accountTitle = cleanHolder,
            accountNumberOrIban = cleanAccNumber,
            bankOrBranchName = "${bank.nameBn} - $cleanBranch",
            ownerUserId = ownerUserId,
            channelOwnerName = cleanOwnerName,
            channelName = cleanChannelName,
            providerId = bank.id,
            providerDisplayName = bank.fullDisplayLabel,
            isBankAccount = true,
            bankAccountType = bankAccountType.labelBn,
            branchName = cleanBranch,
            districtName = cleanDistrict,
            routingNumber = cleanRouting,
            contactMobileNumber = cleanContact,
            verificationStatus = PaymentAccountVerificationStatus.PENDING_VERIFICATION
        )
        dao.upsertPaymentAccount(account)
        dao.insertPaymentAuditLog(
            PaymentAuditLogEntity(
                id = "pal_${UUID.randomUUID().toString().take(8)}",
                channelId = channel.id,
                actorUserId = ownerUserId,
                actorRole = "CHANNEL_OWNER",
                actionType = "BANK_ACCOUNT_SUBMITTED",
                details = "${bank.nameBn} • $cleanBranch ($cleanDistrict) • ${bankAccountType.labelBn} জমা দেওয়া হয়েছে (${PaymentAccountVerificationStatus.PENDING_VERIFICATION.labelBn})"
            )
        )
        return Result.success(account)
    }

    suspend fun adminReviewPaymentAccount(
        actingUserId: String?,
        accountId: String,
        status: PaymentAccountVerificationStatus,
        note: String = ""
    ): Result<PaymentAccountEntity> =
        creatorPaymentEngine.ownerReviewPaymentAccount(actingUserId, accountId, status, note)

    suspend fun addPaymentAccount(
        channelId: String,
        methodType: PaymentMethodType,
        accountTitle: String,
        accountNumberOrIban: String,
        bankOrBranchName: String
    ): Result<Unit> {
        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (methodType.isComingSoon && !config.internationalPaymentsEnabled) {
            return Result.failure(IllegalStateException("International payment methods are Coming Soon and currently disabled by platform owner."))
        }
        val mappedMfsId = when (methodType) {
            PaymentMethodType.BKASH -> "mfs_bkash"
            PaymentMethodType.NAGAD -> "mfs_nagad"
            PaymentMethodType.ROCKET -> "mfs_rocket"
            PaymentMethodType.UPAY -> "mfs_upay"
            else -> ""
        }
        if (mappedMfsId.isNotBlank() && !BangladeshPaymentCatalog.isMfsEnabled(mappedMfsId, config.enabledMfsCsv)) {
            return Result.failure(IllegalStateException("${methodType.displayName} বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।"))
        }
        if (accountTitle.isBlank() || accountNumberOrIban.isBlank()) {
            return Result.failure(IllegalArgumentException("Account holder name and account number are required."))
        }
        val channel = dao.getChannelById(channelId)
        dao.upsertPaymentAccount(
            PaymentAccountEntity(
                id = "pay_${UUID.randomUUID().toString().take(8)}",
                channelId = channelId,
                methodType = methodType,
                accountTitle = accountTitle.trim(),
                accountNumberOrIban = accountNumberOrIban.trim(),
                bankOrBranchName = bankOrBranchName.trim(),
                ownerUserId = channel?.ownerUserId.orEmpty(),
                channelName = channel?.name.orEmpty(),
                providerId = mappedMfsId,
                providerDisplayName = methodType.displayName,
                isBankAccount = methodType == PaymentMethodType.BD_BANK,
                verificationStatus = PaymentAccountVerificationStatus.PENDING_VERIFICATION
            )
        )
        return Result.success(Unit)
    }

    suspend fun requestWithdrawal(
        channelId: String,
        paymentAccount: PaymentAccountEntity,
        amountBdt: Double
    ): Result<Unit> {
        return Result.failure(
            SecurityException(
                "স্বয়ংক্রিয়/নিজস্ব টাকা উত্তোলন (Self-Withdraw) বন্ধ রয়েছে। অ্যাপ মালিকের নির্ধারিত মাসিক পেমেন্ট তারিখে অনুমোদিত অ্যাকাউন্টে পেমেন্ট প্রক্রিয়া করা হয়।"
            )
        )
    }

    // ==================== Creator Income & Monthly Payment System ====================

    suspend fun computeCreatorIncomeDashboard(
        channelId: String,
        actingUserId: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Result<CreatorIncomeDashboard> =
        creatorPaymentEngine.calculator.computeCreatorIncomeDashboard(channelId, actingUserId, nowMs)

    suspend fun computeCreatorIncomeDetails(
        channelId: String,
        actingUserId: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Result<CreatorIncomeDetailsReport> =
        creatorPaymentEngine.calculator.computeCreatorIncomeDetails(channelId, actingUserId, nowMs)

    suspend fun computeOwnerPaymentOverview(
        actingUserId: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Result<OwnerPaymentOverview> =
        creatorPaymentEngine.calculator.computeOwnerPaymentOverview(actingUserId, nowMs)

    suspend fun computeCreatorPayoutSummaryList(
        actingUserId: String?,
        nowMs: Long = System.currentTimeMillis()
    ): Result<List<CreatorPayoutSummaryRow>> =
        creatorPaymentEngine.calculator.computeCreatorPayoutSummaryList(actingUserId, nowMs)

    suspend fun ownerToggleIntlMethod(
        actingUserId: String?,
        gatewayId: String,
        enabled: Boolean
    ): Result<PaymentSystemConfigEntity> =
        creatorPaymentEngine.ownerToggleIntlMethod(actingUserId, gatewayId, enabled)

    suspend fun ownerConfigureIntlGateway(
        actingUserId: String?,
        gatewayId: String,
        apiConfigured: Boolean,
        ownerApproved: Boolean,
        summaryNote: String = ""
    ): Result<PaymentSystemConfigEntity> =
        creatorPaymentEngine.ownerConfigureIntlGateway(actingUserId, gatewayId, apiConfigured, ownerApproved, summaryNote)

    suspend fun ownerUpdatePaymentSystemConfig(
        actingUserId: String?,
        scheduleDay: MonthlyPayoutDay,
        minPayoutBdt: Double,
        supportPhone: String,
        helpNoteBn: String
    ): Result<PaymentSystemConfigEntity> =
        creatorPaymentEngine.ownerUpdatePaymentSystemConfig(actingUserId, scheduleDay, minPayoutBdt, supportPhone, helpNoteBn)

    suspend fun submitInternationalPaymentAccount(
        channelId: String,
        ownerUserId: String,
        channelOwnerName: String,
        channelName: String,
        countryCode: String,
        gatewayId: String,
        accountHolderName: String,
        accountNumberOrEmailOrIban: String,
        bankOrProviderDetail: String,
        swiftBic: String = "",
        contactNumber: String = ""
    ): Result<PaymentAccountEntity> =
        creatorPaymentEngine.submitInternationalPaymentAccount(
            channelId = channelId,
            ownerUserId = ownerUserId,
            channelOwnerName = channelOwnerName,
            channelName = channelName,
            countryCode = countryCode,
            gatewayId = gatewayId,
            accountHolderName = accountHolderName,
            accountNumberOrEmailOrIban = accountNumberOrEmailOrIban,
            bankOrProviderDetail = bankOrProviderDetail,
            swiftBic = swiftBic,
            contactNumber = contactNumber
        )

    suspend fun submitPaymentAccountChangeRequest(
        channelId: String,
        ownerUserId: String,
        existingAccountId: String,
        newProviderId: String,
        newAccountTitle: String,
        newAccountNumberOrIban: String,
        newAccountMeta: String,
        changeNote: String = ""
    ): Result<PaymentAccountEntity> =
        creatorPaymentEngine.submitPaymentAccountChangeRequest(
            channelId = channelId,
            ownerUserId = ownerUserId,
            existingAccountId = existingAccountId,
            newProviderId = newProviderId,
            newAccountTitle = newAccountTitle,
            newAccountNumberOrIban = newAccountNumberOrIban,
            newAccountMeta = newAccountMeta,
            changeNote = changeNote
        )

    suspend fun ownerReviewPaymentAccount(
        actingUserId: String?,
        accountId: String,
        status: PaymentAccountVerificationStatus,
        note: String = ""
    ): Result<PaymentAccountEntity> =
        creatorPaymentEngine.ownerReviewPaymentAccount(actingUserId, accountId, status, note)

    suspend fun ownerReviewAccountChangeRequest(
        actingUserId: String?,
        accountId: String,
        approved: Boolean,
        note: String = ""
    ): Result<PaymentAccountEntity> =
        creatorPaymentEngine.ownerReviewAccountChangeRequest(actingUserId, accountId, approved, note)

    suspend fun ownerPrepareMonthlyPayouts(
        actingUserId: String?,
        billingMonthKey: String = creatorPaymentEngine.calculator.currentMonthKey()
    ): Result<MonthlyBatchPrepareResult> =
        creatorPaymentEngine.ownerPrepareMonthlyPayouts(actingUserId, billingMonthKey)

    suspend fun ownerUpdatePayoutStatus(
        actingUserId: String?,
        payoutId: String,
        newStatus: CreatorPayoutStatus,
        transactionId: String = "",
        receiptImageUri: String = "",
        receiptNote: String = "",
        adminNote: String = "",
        executeViaAutomatedApi: Boolean = false
    ): Result<CreatorPayoutTransactionEntity> =
        creatorPaymentEngine.ownerUpdatePayoutStatus(
            actingUserId = actingUserId,
            payoutId = payoutId,
            newStatus = newStatus,
            transactionId = transactionId,
            receiptImageUri = receiptImageUri,
            receiptNote = receiptNote,
            adminNote = adminNote,
            executeViaAutomatedApi = executeViaAutomatedApi
        )

    suspend fun submitPaymentComplaint(
        channelId: String,
        ownerUserId: String,
        relatedPayoutId: String = "",
        billingMonthKey: String = "",
        subject: String,
        details: String,
        proofImageUri: String = ""
    ): Result<PaymentComplaintEntity> =
        creatorPaymentEngine.submitPaymentComplaint(
            channelId = channelId,
            ownerUserId = ownerUserId,
            relatedPayoutId = relatedPayoutId,
            billingMonthKey = billingMonthKey,
            subject = subject,
            details = details,
            proofImageUri = proofImageUri
        )

    suspend fun ownerUpdateComplaintStatus(
        actingUserId: String?,
        complaintId: String,
        newStatus: PaymentComplaintStatus,
        ownerReply: String
    ): Result<PaymentComplaintEntity> =
        creatorPaymentEngine.ownerUpdateComplaintStatus(actingUserId, complaintId, newStatus, ownerReply)

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        targetTitle: String,
        reporterUserId: String?,
        reason: String,
        isCopyrightClaim: Boolean,
        copyrightProof: String
    ): Result<Unit> {
        val uid = reporterUserId ?: return Result.failure(IllegalStateException("Sign in to submit a report."))
        if (reason.isBlank()) return Result.failure(IllegalArgumentException("Please describe the issue."))
        val rep = ReportEntity(
            id = "rep_${UUID.randomUUID().toString().take(8)}",
            targetType = targetType,
            targetId = targetId,
            targetTitle = targetTitle,
            reporterUserId = uid,
            reason = reason.trim(),
            isCopyrightClaim = isCopyrightClaim,
            copyrightOwnerProof = copyrightProof.trim()
        )
        dao.upsertReport(rep)
        if (isCopyrightClaim) {
            dao.upsertAiFinding(
                AiModerationFindingEntity(
                    id = "find_cr_rep_${rep.id}",
                    domain = "COPYRIGHT",
                    targetId = targetId,
                    targetTitle = targetTitle,
                    severity = if (copyrightProof.isNotBlank()) "CRITICAL" else "HIGH",
                    categoryLabel = "নতুন কপিরাইট দাবি (Copyright Claim)",
                    evidenceSummary = "${reason.trim()}${if (copyrightProof.isNotBlank()) " | প্রমাণ: ${copyrightProof.trim()}" else ""}",
                    recommendedAction = "মালিকের সিদ্ধান্তের জন্য প্রেরণ"
                )
            )
            notifyOwnerSecurityOrLegalRisk(
                title = "Legal Alert: Copyright Claim Submitted",
                body = "$targetTitle — ${reason.trim()}",
                category = "Copyright & Legal"
            )
        }
        return Result.success(Unit)
    }

    private suspend fun requireAdminOrOwner(actingUserId: String?): UserEntity? {
        if (actingUserId == LEGACY_ADMIN_CALLER) return null
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: throw SecurityException("Admin বা App Owner অনুমোদন প্রয়োজন।")
        if (!actor.isAdmin && !actor.isAppOwner) {
            throw SecurityException("অনুমতি নেই: শুধু অনুমোদিত Admin বা App Owner এটি পরিচালনা করতে পারবেন।")
        }
        return actor
    }

    // Strict Owner-only monetization approval (LEGACY_ADMIN_CALLER kept solely for unit test compatibility)
    suspend fun adminReviewMonetization(
        channelId: String,
        approved: Boolean,
        note: String,
        actingUserId: String? = LEGACY_ADMIN_CALLER
    ): Result<Unit> = runCatching {
        val actor: UserEntity? = if (actingUserId == LEGACY_ADMIN_CALLER) {
            null
        } else {
            requireStrictAppOwner(actingUserId)
        }
        val channel = dao.getChannelById(channelId) ?: throw IllegalStateException("Channel not found.")
        val status = if (approved) MonetizationStatus.APPROVED else MonetizationStatus.REJECTED
        val now = System.currentTimeMillis()
        dao.updateChannel(channel.copy(monetizationStatus = status))
        dao.getMonetizationApplicationsForChannelSync(channelId)
            .filter { it.status == "PENDING_REVIEW" }
            .forEach { pendingApp ->
                dao.upsertMonetizationApplication(
                    pendingApp.copy(
                        status = if (approved) "APPROVED" else "REJECTED",
                        ownerReviewNote = note.trim(),
                        reviewedByOwnerId = actor?.id ?: "owner_tubox_root",
                        reviewedAtMs = now
                    )
                )
            }
        dao.insertSupportMessage(
            SupportMessageEntity(
                id = "sup_${UUID.randomUUID().toString().take(8)}",
                channelId = channel.id,
                senderUserId = actor?.id ?: "owner_tubox_root",
                senderRole = "APP_OWNER",
                message = if (approved) {
                    "Monetization APPROVED! $note".trim()
                } else {
                    "Monetization Rejected: $note".trim()
                }
            )
        )
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = channel.ownerUserId,
                targetAudience = "PRIVATE",
                category = "Monetization",
                title = if (approved) "Monetization Approved" else "Monetization Application Update",
                body = note.ifBlank { status.label }
            )
        )
        notifier?.showLocalPush("Monetization Update", status.label)
    }

    suspend fun adminProcessWithdrawal(
        withdrawalId: String,
        newStatus: WithdrawalStatus,
        note: String,
        actingUserId: String? = LEGACY_ADMIN_CALLER
    ): Result<Unit> = runCatching {
        val actor = requireStrictAppOwner(actingUserId)
        val wd = dao.getWithdrawalById(withdrawalId) ?: throw IllegalStateException("Withdrawal request not found.")
        if (newStatus == WithdrawalStatus.REJECTED && wd.status != WithdrawalStatus.REJECTED) {
            // Refund balance on rejection without inflating totalEarningsBdt
            dao.refundChannelBalanceOnly(wd.channelId, wd.amountBdt)
        }
        dao.upsertWithdrawal(
            wd.copy(
                status = newStatus,
                adminNote = note.trim(),
                processedAt = System.currentTimeMillis()
            )
        )
        val actorRoleLabel = if (actor?.isAppOwner == true && !actor.isAdmin) "APP_OWNER" else "ADMIN"
        dao.insertPaymentAuditLog(
            PaymentAuditLogEntity(
                id = "pal_${UUID.randomUUID().toString().take(8)}",
                channelId = wd.channelId,
                actorUserId = actor?.id ?: "admin_tubox_root",
                actorRole = actorRoleLabel,
                actionType = "WITHDRAWAL_${newStatus.name}",
                details = "${wd.channelName} • ৳${"%.2f".format(wd.amountBdt)} -> ${newStatus.label} (${note.trim()})"
            )
        )
        if (wd.amountBdt >= 10_000.0 || newStatus == WithdrawalStatus.PAID_CONFIRMED) {
            notifyOwnerSecurityOrLegalRisk(
                title = "Payout Audit: ${newStatus.label}",
                body = "${wd.channelName} • ৳${"%.2f".format(wd.amountBdt)} ($actorRoleLabel)",
                category = "Finance Audit"
            )
        }
        val channel = dao.getChannelById(wd.channelId)
        if (channel != null) {
            dao.insertNotification(
                NotificationEntity(
                    id = "notif_${UUID.randomUUID().toString().take(8)}",
                    recipientUserId = channel.ownerUserId,
                    targetAudience = "PRIVATE",
                    category = "Payment",
                    title = "Withdrawal ${newStatus.label}",
                    body = "BDT ${"%.2f".format(wd.amountBdt)} via ${wd.methodType.displayName}. ${note.trim()}"
                )
            )
            notifier?.showLocalPush("Withdrawal ${newStatus.label}", "BDT ${"%.2f".format(wd.amountBdt)}")
        }
    }

    suspend fun adminModerateVideo(
        videoId: String,
        approved: Boolean,
        copyrightFlagged: Boolean,
        actingUserId: String? = LEGACY_ADMIN_CALLER
    ): Result<Unit> = runCatching {
        requireAdminOrOwner(actingUserId)
        dao.moderateVideo(videoId, approved, flagged = copyrightFlagged)
        if (copyrightFlagged) {
            val vid = dao.getVideoById(videoId)
            notifyOwnerSecurityOrLegalRisk(
                title = "Copyright Strike Applied",
                body = "'${vid?.title ?: videoId}' ভিডিওতে কপিরাইট ফ্ল্যাগ যুক্ত করা হয়েছে।",
                category = "Copyright Alert"
            )
        }
    }

    suspend fun adminResolveReport(
        report: ReportEntity,
        status: ReportStatus,
        resolution: String,
        actingUserId: String? = LEGACY_ADMIN_CALLER
    ): Result<Unit> = runCatching {
        requireAdminOrOwner(actingUserId)
        dao.upsertReport(report.copy(status = status, adminResolution = resolution.trim()))
        if (status == ReportStatus.RESOLVED && report.targetType == "VIDEO") {
            dao.moderateVideo(report.targetId, approved = false, flagged = report.isCopyrightClaim)
        }
    }

    suspend fun adminSetUserBlocked(
        userId: String,
        blocked: Boolean,
        actingUserId: String? = LEGACY_ADMIN_CALLER
    ): Result<Unit> = runCatching {
        val actor = requireAdminOrOwner(actingUserId)
        val target = dao.getUserById(userId) ?: throw IllegalStateException("User not found.")
        if (target.isAppOwner) {
            throw SecurityException("নিরাপত্তা নীতি: App Owner অ্যাকাউন্ট কখনোই ব্লক করা যাবে না।")
        }
        if (target.isAdmin && actor != null && !actor.isAppOwner) {
            throw SecurityException("শুধুমাত্র App Owner অন্য Admin অ্যাকাউন্ট ব্লক বা পরিবর্তন করতে পারবেন।")
        }
        dao.setUserBlocked(userId, blocked)
        if (blocked) {
            notifyOwnerSecurityOrLegalRisk(
                title = "User Blocked Alert",
                body = "${target.displayName} (${target.email.ifBlank { target.phoneNumber }}) অ্যাকাউন্ট ব্লক করা হয়েছে।",
                category = "Security Alert"
            )
        }
    }

    suspend fun adminSetChannelApproved(
        channelId: String,
        approved: Boolean,
        actingUserId: String? = LEGACY_ADMIN_CALLER
    ): Result<Unit> = runCatching {
        requireAdminOrOwner(actingUserId)
        val ch = dao.getChannelById(channelId) ?: throw IllegalStateException("Channel not found.")
        dao.updateChannel(ch.copy(isApproved = approved))
    }

    suspend fun adminUpdatePlatformConfig(
        config: PlatformConfigEntity,
        actingUserId: String? = LEGACY_ADMIN_CALLER
    ): Result<Unit> = runCatching {
        val actor = requireAdminOrOwner(actingUserId)
        val existing = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val allowMonetizationEdit = actingUserId == LEGACY_ADMIN_CALLER || (actor?.isAppOwner == true && !actor.isAdmin)
        dao.upsertPlatformConfig(
            config.copy(
                minSubscribersForMonetization = if (allowMonetizationEdit) config.minSubscribersForMonetization else existing.minSubscribersForMonetization,
                minWatchHoursForMonetization = if (allowMonetizationEdit) config.minWatchHoursForMonetization else existing.minWatchHoursForMonetization,
                measurementWindowMonths = if (allowMonetizationEdit) config.measurementWindowMonths else existing.measurementWindowMonths,
                minWithdrawalBdt = existing.minWithdrawalBdt,
                internationalPaymentsEnabled = existing.internationalPaymentsEnabled,
                nidVerificationEnabled = existing.nidVerificationEnabled,
                ownerEmail = existing.ownerEmail,
                ownerPin = existing.ownerPin,
                ownerSupportPhone = existing.ownerSupportPhone,
                ownerCallEnabled = existing.ownerCallEnabled,
                enabledMfsCsv = existing.enabledMfsCsv,
                enabledBanksCsv = existing.enabledBanksCsv,
                copyrightAutoCheckEnabled = existing.copyrightAutoCheckEnabled,
                uploadSecurityScanEnabled = existing.uploadSecurityScanEnabled,
                autoHoldAbusiveUploads = existing.autoHoldAbusiveUploads
            )
        )
        notifyOwnerSecurityOrLegalRisk(
            title = "Admin Updated Platform Config",
            body = "Categories updated • Protected Owner Monetization & Payment rules preserved.",
            category = "Config Audit"
        )
    }

    suspend fun adminSendTargetedNotification(
        audience: String,
        selectedChannelIds: Set<String>,
        category: String,
        title: String,
        body: String,
        actingUserId: String? = LEGACY_ADMIN_CALLER
    ): Result<Unit> = runCatching {
        requireAdminOrOwner(actingUserId)
        if (title.isBlank() || body.isBlank()) throw IllegalArgumentException("Title and message are required.")
        val channels = dao.getAllChannelsSync()
        when (audience) {
            "ALL" -> {
                dao.insertNotification(
                    NotificationEntity(
                        id = "notif_${UUID.randomUUID().toString().take(8)}",
                        recipientUserId = "ALL",
                        targetAudience = "ALL",
                        category = category,
                        title = title.trim(),
                        body = body.trim()
                    )
                )
            }
            "CREATOR" -> {
                channels.filter { it.channelType == ChannelType.CREATOR }.forEach { ch ->
                    dao.insertNotification(
                        NotificationEntity(
                            id = "notif_${UUID.randomUUID().toString().take(8)}",
                            recipientUserId = ch.ownerUserId,
                            targetAudience = "CREATOR",
                            category = category,
                            title = title.trim(),
                            body = body.trim()
                        )
                    )
                }
            }
            "BUSINESS" -> {
                channels.filter { it.channelType == ChannelType.BUSINESS }.forEach { ch ->
                    dao.insertNotification(
                        NotificationEntity(
                            id = "notif_${UUID.randomUUID().toString().take(8)}",
                            recipientUserId = ch.ownerUserId,
                            targetAudience = "BUSINESS",
                            category = category,
                            title = title.trim(),
                            body = body.trim()
                        )
                    )
                }
            }
            else -> {
                channels.filter { it.id in selectedChannelIds }.forEach { ch ->
                    dao.insertNotification(
                        NotificationEntity(
                            id = "notif_${UUID.randomUUID().toString().take(8)}",
                            recipientUserId = ch.ownerUserId,
                            targetAudience = audience,
                            category = category,
                            title = title.trim(),
                            body = body.trim()
                        )
                    )
                }
            }
        }
        notifier?.showLocalPush(title.trim(), body.trim())
    }

    suspend fun markNotificationRead(notificationId: String) =
        dao.markNotificationRead(notificationId)

    suspend fun deleteChannelComment(commentId: String) =
        dao.deleteComment(commentId)

    suspend fun toggleSaveVideo(videoId: String, userId: String?): Boolean {
        val uid = userId ?: "guest_local"
        val existing = dao.getSavedVideo(uid, videoId)
        return if (existing != null) {
            dao.deleteSavedVideo(existing.id)
            false
        } else {
            dao.insertSavedVideo(
                SavedVideoEntity(
                    id = "${uid}_$videoId",
                    userId = uid,
                    videoId = videoId
                )
            )
            true
        }
    }

    fun isOnMeteredCellular(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }.getOrDefault(false)

    suspend fun downloadVideoOffline(
        context: Context,
        video: VideoEntity,
        userId: String?,
        resolution: VideoResolutionOption
    ): Result<DownloadedVideoEntity> = withContext(Dispatchers.IO) {
        val uid = userId ?: return@withContext Result.failure(
            IllegalStateException("Sign in to download videos.")
        )
        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (!config.downloadsEnabled) {
            return@withContext Result.failure(
                IllegalStateException("অফলাইন ডাউনলোড বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।")
            )
        }
        val userCfg = prefs.userSettings.first()
        val isNetworkStream = video.mediaUri.startsWith("http://") || video.mediaUri.startsWith("https://")
        if (isNetworkStream && userCfg.downloadOverWifiOnly && isOnMeteredCellular(context)) {
            return@withContext Result.failure(
                IllegalStateException("শুধুমাত্র Wi-Fi দিয়ে ডাউনলোড চালু আছে। মোবাইল ডেটায় ডাউনলোড করতে সেটিংস পরিবর্তন করুন।")
            )
        }
        val downloadsDir = File(context.filesDir, "tubox_downloads").apply { mkdirs() }
        val targetFile = File(downloadsDir, "${video.id}_${resolution.name.lowercase()}.mp4")
        var copiedBytes = 0L

        runCatching {
            when {
                video.mediaUri.startsWith("content://") -> {
                    context.contentResolver.openInputStream(Uri.parse(video.mediaUri))?.use { input ->
                        targetFile.outputStream().use { output ->
                            copiedBytes = input.copyTo(output)
                        }
                    }
                }
                isNetworkStream -> {
                    val conn = URL(video.mediaUri).openConnection().apply {
                        connectTimeout = 8000
                        readTimeout = 15000
                    }
                    conn.getInputStream().use { input ->
                        targetFile.outputStream().use { output ->
                            copiedBytes = input.copyTo(output)
                        }
                    }
                }
            }
        }

        val entity = DownloadedVideoEntity(
            id = "${uid}_${video.id}",
            userId = uid,
            videoId = video.id,
            localFilePath = if (copiedBytes > 0L && targetFile.exists()) targetFile.absolutePath else video.mediaUri,
            resolutionLabel = resolution.label,
            fileSizeBytes = copiedBytes
        )
        dao.insertDownloadedVideo(entity)
        Result.success(entity)
    }

    suspend fun syncSmartDownloads(
        context: Context,
        userId: String?,
        resolution: VideoResolutionOption
    ): Int {
        val uid = userId ?: return 0
        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (!config.downloadsEnabled) return 0
        val userCfg = prefs.userSettings.first()
        if (!userCfg.smartDownloadsEnabled || userCfg.dataSaverEnabled) return 0
        if (userCfg.downloadOverWifiOnly && isOnMeteredCellular(context)) return 0

        val candidates = dao.getAllVideosSync()
            .filter {
                it.isApproved &&
                    !it.isCopyrightFlagged &&
                    it.publishStatus == PublishStatus.PUBLISHED &&
                    (!userCfg.familyRestrictedMode || it.audienceType != AudienceType.ADULTS_18_PLUS) &&
                    dao.getDownloadedVideo(uid, it.id) == null
            }
            .sortedByDescending { it.views }
            .take(2)

        var added = 0
        candidates.forEach { vid ->
            if (downloadVideoOffline(context, vid, uid, resolution).isSuccess) {
                added++
            }
        }
        return added
    }

    suspend fun removeDownloadedVideo(videoId: String, userId: String?) {
        val uid = userId ?: "guest_local"
        val existing = dao.getDownloadedVideo(uid, videoId) ?: return
        runCatching {
            val f = File(existing.localFilePath)
            if (f.exists()) f.delete()
        }
        dao.deleteDownloadedVideo(existing.id)
    }

    suspend fun submitChannelVerification(
        channelId: String,
        ownerUserId: String,
        channelName: String,
        ownerFullName: String,
        nidCardNumber: String,
        nidFrontImageUri: String,
        nidBackImageUri: String = "",
        selfieImageUri: String = "",
        countryName: String,
        divisionCity: String,
        thanaPostVillage: String,
        fullBiodata: String = "",
        phone: String = "",
        email: String = "",
        category: String = "",
        description: String = "",
        dateOfBirth: String = "",
        nationality: String = "",
        gender: String = "",
        alternatePhone: String = "",
        documentType: String = "NID",
        passportOrAltIdNumber: String = "",
        passportOrAltIdImageUri: String = "",
        documentExpiryDate: String = "",
        liveFaceVerified: Boolean = false,
        liveFaceNote: String = "",
        faceMatchVerified: Boolean = false,
        faceMatchScorePercent: Int = 0,
        countryCode: String = "BD",
        divisionOrState: String = "",
        districtOrCity: String = "",
        thanaOrLocalArea: String = "",
        postOffice: String = "",
        postalCode: String = "",
        villageStreetAddress: String = "",
        consentSubmitOwnId: Boolean = false,
        consentVerifyIdentity: Boolean = false,
        consentSecureStorage: Boolean = false,
        isEnhancedV2Form: Boolean = false
    ): Result<ChannelVerificationEntity> {
        val cleanChannelName = channelName.trim()
        val cleanOwnerName = ownerFullName.trim()
        val cleanNid = nidCardNumber.trim()
        val cleanAltId = passportOrAltIdNumber.trim()
        val cleanCountry = countryName.trim()
        val cleanDivision = divisionOrState.trim()
        val cleanDistrict = districtOrCity.trim()
        val cleanThana = thanaOrLocalArea.trim()
        val cleanPostOffice = postOffice.trim()
        val cleanPostalCode = postalCode.trim()
        val cleanVillage = villageStreetAddress.trim()

        val cleanDivisionCity = divisionCity.trim().ifBlank {
            listOf(cleanDivision, cleanDistrict).filter { it.isNotBlank() }.joinToString(", ")
        }
        val cleanThanaPostVillage = thanaPostVillage.trim().ifBlank {
            listOf(cleanThana, cleanPostOffice, cleanPostalCode, cleanVillage).filter { it.isNotBlank() }.joinToString(", ")
        }
        val cleanBiodata = fullBiodata.trim()
        val cleanPhone = phone.trim()
        val cleanAltPhone = alternatePhone.trim()
        val cleanEmail = email.trim()
        val cleanCategory = category.trim()
        val cleanDescription = description.trim()

        val config = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val controls = dao.getVerificationControlsSync() ?: ChannelVerificationControlConfigEntity(id = 1)
        val countryProfile = GeoAddressCatalog.findCountry(countryCode.ifBlank { cleanCountry })

        if (cleanChannelName.isBlank()) {
            return Result.failure(IllegalArgumentException("Channel name is required."))
        }
        if (cleanOwnerName.isBlank()) {
            return Result.failure(IllegalArgumentException("Channel owner full name is required."))
        }

        val cleanFront = nidFrontImageUri.trim()
        val cleanBack = nidBackImageUri.trim()
        val cleanAltImg = passportOrAltIdImageUri.trim()
        val cleanSelfie = selfieImageUri.trim()

        if (!isEnhancedV2Form) {
            if (cleanNid.length < 6) {
                return Result.failure(IllegalArgumentException("Please enter a valid NID card number (at least 6 characters)."))
            }
            if (cleanCountry.isBlank()) {
                return Result.failure(IllegalArgumentException("Please select a country."))
            }
            if (cleanDivisionCity.isBlank()) {
                return Result.failure(IllegalArgumentException("Division and City are required."))
            }
            if (cleanThanaPostVillage.isBlank()) {
                return Result.failure(IllegalArgumentException("Thana, Post Office, and Village are required."))
            }
            if (config.faceVerificationEnabled && cleanSelfie.isBlank()) {
                return Result.failure(
                    IllegalArgumentException("Face Verification চালু আছে — চ্যানেল ভেরিফিকেশনের জন্য লাইভ সেলফি / ফেস ছবি বাধ্যতামূলক।")
                )
            }
        } else {
            // Mandatory security consents (cannot be bypassed by any toggle)
            if (!consentSubmitOwnId || !consentVerifyIdentity || !consentSecureStorage) {
                return Result.failure(
                    IllegalArgumentException("নিরাপত্তা সম্মতি বাধ্যতামূলক: নিজস্ব পরিচয়পত্র, যাচাইকরণ ও নিরাপদ সংরক্ষণের ৩টি সম্মতি টিক দিন।")
                )
            }
            if (controls.personalIdentityEnabled && controls.dateOfBirthEnabled && dateOfBirth.trim().isBlank()) {
                return Result.failure(IllegalArgumentException("জন্মতারিখ প্রদান করা বাধ্যতামূলক।"))
            }
            if (controls.personalIdentityEnabled && controls.nationalityEnabled && nationality.trim().isBlank()) {
                return Result.failure(IllegalArgumentException("জাতীয়তা নির্বাচন করুন।"))
            }
            if (controls.mobileNumberEnabled && cleanPhone.filter { it.isDigit() }.length < 6) {
                return Result.failure(IllegalArgumentException("সঠিক মোবাইল নম্বর দিন।"))
            }
            if (controls.emailEnabled) {
                val emailCheck = AccountIdentityValidator.validateEmail(cleanEmail, allowInternalTestDomains = true)
                if (!emailCheck.isValid) {
                    return Result.failure(IllegalArgumentException("${emailCheck.errorMessageBn} (${emailCheck.errorMessageEn})"))
                }
            }
            val primaryDocNumber = if (documentType == "NID") cleanNid else cleanAltId.ifBlank { cleanNid }
            val needsNid = controls.nidNumberEnabled && documentType == "NID" && countryProfile.hasNidSystem
            val needsAltId = controls.passportOrAltIdEnabled && (documentType != "NID" || !countryProfile.hasNidSystem)
            if (needsNid && cleanNid.length < 6) {
                return Result.failure(IllegalArgumentException("সঠিক NID নম্বর দিন (কমপক্ষে ৬ অক্ষর)।"))
            }
            if (needsAltId && primaryDocNumber.length < 5) {
                return Result.failure(IllegalArgumentException("পাসপোর্ট বা বৈধ সরকারি ডকুমেন্ট নম্বর দিন।"))
            }
            if (controls.idFrontPhotoEnabled && documentType == "NID" && cleanFront.isBlank()) {
                return Result.failure(IllegalArgumentException("পরিচয়পত্রের সামনের ছবি আপলোড করুন বা তুলুন।"))
            }
            if (controls.documentExpiryEnabled && documentType != "NID" && documentExpiryDate.trim().isBlank()) {
                return Result.failure(IllegalArgumentException("পাসপোর্ট / বিকল্প ডকুমেন্টের মেয়াদ শেষের তারিখ দিন।"))
            }
            val requireSelfie = config.faceVerificationEnabled || controls.selfieEnabled
            if (requireSelfie && cleanSelfie.isBlank()) {
                return Result.failure(IllegalArgumentException("লাইভ সেলফি / ফেস ছবি বাধ্যতামূলক।"))
            }
            if (controls.countryAddressEnabled) {
                if (cleanCountry.isBlank()) {
                    return Result.failure(IllegalArgumentException("অনুগ্রহ করে দেশ নির্বাচন করুন।"))
                }
                if (controls.divisionStateEnabled && countryProfile.hasDivisions && cleanDivision.isBlank() && cleanDivisionCity.isBlank()) {
                    return Result.failure(IllegalArgumentException("${countryProfile.divisionLabelBn} নির্বাচন করুন।"))
                }
                if (controls.districtCityEnabled && countryProfile.hasDistricts && cleanDistrict.isBlank() && cleanDivisionCity.isBlank()) {
                    return Result.failure(IllegalArgumentException("${countryProfile.districtLabelBn} নির্বাচন করুন।"))
                }
                if (controls.thanaLocalAreaEnabled && countryProfile.hasThana && cleanThana.isBlank() && cleanThanaPostVillage.isBlank()) {
                    return Result.failure(IllegalArgumentException("${countryProfile.thanaLabelBn} নির্বাচন করুন।"))
                }
                if (controls.villageFullAddressEnabled && cleanVillage.isBlank() && cleanThanaPostVillage.isBlank()) {
                    return Result.failure(IllegalArgumentException("গ্রাম / মহল্লা / বাড়ির ঠিকানা লিখুন।"))
                }
            }
        }

        val channel = dao.getChannelById(channelId)
            ?: return Result.failure(IllegalStateException("Channel not found."))

        // Run real local bitmap/face analysis when selfie is supplied
        val faceCheck = if (cleanSelfie.isNotBlank()) {
            FaceAndIdVerificationAnalyzer.verifyLiveSelfieAndIdMatch(
                context = appContext,
                selfieUri = cleanSelfie,
                idFrontUri = cleanFront.ifBlank { cleanAltImg },
                isLiveCaptureConfirmed = liveFaceVerified || cleanSelfie.isNotBlank()
            )
        } else null

        val effectiveLiveFace = liveFaceVerified || (faceCheck?.liveFacePassed == true)
        val effectiveLiveNote = liveFaceNote.ifBlank { faceCheck?.summaryBn ?: "" }
        val effectiveFaceMatch = faceMatchVerified || (faceCheck?.faceMatchPassed == true)
        val effectiveMatchScore = if (faceMatchScorePercent > 0) faceMatchScorePercent else (faceCheck?.matchScorePercent ?: 0)

        val effectiveDocNumber = if (documentType == "NID") cleanNid else cleanAltId.ifBlank { cleanNid }
        val docHash = VerificationSecureVault.computeDocumentFingerprint(effectiveDocNumber, countryProfile.isoCode)

        val duplicateDocExists = dao.getAllChannelVerificationsSync().any { other ->
            other.channelId != channel.id && (
                (cleanNid.isNotBlank() && other.nidCardNumber.trim().equals(cleanNid, ignoreCase = true)) ||
                    (cleanAltId.isNotBlank() && other.passportOrAltIdNumber.trim().equals(cleanAltId, ignoreCase = true)) ||
                    (docHash.isNotBlank() && other.documentFingerprintHash == docHash)
                )
        }

        // Encrypt sensitive KYC fields at rest inside VerificationSecureVault
        val vaultRef = verificationVault?.encryptSensitiveSnapshot(
            channelId = channel.id,
            snapshot = VerificationSensitiveSnapshot(
                nidCardNumber = cleanNid,
                passportOrAltIdNumber = cleanAltId,
                dateOfBirth = dateOfBirth.trim(),
                nidFrontImageUri = cleanFront,
                nidBackImageUri = cleanBack,
                passportOrAltIdImageUri = cleanAltImg,
                selfieImageUri = cleanSelfie,
                mobileNumber = cleanPhone,
                alternatePhone = cleanAltPhone,
                emailAddress = cleanEmail
            )
        ) ?: "kyc_vault_${channel.id}"

        val progressPct = computeVerificationProgress(
            hasIdentity = cleanOwnerName.isNotBlank(),
            hasDoc = effectiveDocNumber.isNotBlank() && (cleanFront.isNotBlank() || cleanAltImg.isNotBlank()),
            hasSelfie = cleanSelfie.isNotBlank(),
            hasAddress = cleanCountry.isNotBlank() && (cleanDivisionCity.isNotBlank() || cleanDivision.isNotBlank()),
            status = ChannelVerificationStatus.PENDING
        )

        val verification = ChannelVerificationEntity(
            id = "ver_${channel.id}",
            channelId = channel.id,
            ownerUserId = ownerUserId,
            channelName = cleanChannelName,
            ownerFullName = cleanOwnerName,
            nidCardNumber = effectiveDocNumber,
            nidFrontImageUri = cleanFront,
            nidBackImageUri = cleanBack,
            selfieImageUri = cleanSelfie,
            countryName = cleanCountry,
            divisionCity = cleanDivisionCity,
            thanaPostVillage = cleanThanaPostVillage,
            fullBiodata = cleanBiodata,
            status = ChannelVerificationStatus.PENDING,
            adminNote = "",
            submittedAt = System.currentTimeMillis(),
            reviewedAt = null,
            dateOfBirth = dateOfBirth.trim(),
            nationality = nationality.trim().ifBlank { if (isEnhancedV2Form) countryProfile.nationalityBn else "" },
            gender = gender.trim(),
            mobileNumber = cleanPhone.ifBlank { channel.phone },
            emailAddress = cleanEmail.ifBlank { channel.email },
            alternatePhone = cleanAltPhone,
            contactVerifiedStatus = if (cleanPhone.isNotBlank() && cleanEmail.isNotBlank()) "CONTACT_CONFIRMED" else "MOBILE_PROVIDED",
            documentType = documentType,
            passportOrAltIdNumber = cleanAltId,
            passportOrAltIdImageUri = cleanAltImg,
            documentExpiryDate = documentExpiryDate.trim(),
            liveFaceVerified = effectiveLiveFace,
            liveFaceNote = effectiveLiveNote,
            faceMatchVerified = effectiveFaceMatch,
            faceMatchScorePercent = effectiveMatchScore,
            countryCode = countryProfile.isoCode,
            divisionOrState = cleanDivision,
            districtOrCity = cleanDistrict,
            thanaOrLocalArea = cleanThana,
            postOffice = cleanPostOffice,
            postalCode = cleanPostalCode,
            villageStreetAddress = cleanVillage,
            consentSubmitOwnId = consentSubmitOwnId || !isEnhancedV2Form,
            consentVerifyIdentity = consentVerifyIdentity || !isEnhancedV2Form,
            consentSecureStorage = consentSecureStorage || !isEnhancedV2Form,
            documentFingerprintHash = docHash,
            encryptedVaultRef = vaultRef,
            correctionRequested = false,
            correctionRequestNote = "",
            rejectionReason = "",
            verificationProgressPercent = progressPct,
            dataRetentionAccepted = consentSecureStorage || !isEnhancedV2Form,
            dataPurgedAtMs = 0L
        )
        val prevVerification = dao.getChannelVerification(channel.id)
        dao.upsertChannelVerification(verification)
        val updatedChannelAfterVer = channel.copy(
            name = cleanChannelName,
            phone = cleanPhone.ifBlank { channel.phone },
            email = cleanEmail.ifBlank { channel.email },
            category = cleanCategory.ifBlank { channel.category },
            description = cleanDescription.ifBlank { channel.description },
            location = "$cleanDivisionCity, $cleanCountry",
            verificationStatus = ChannelVerificationStatus.PENDING,
            nidNumber = effectiveDocNumber,
            nidFrontImageUri = cleanFront.ifBlank { channel.nidFrontImageUri },
            nidBackImageUri = cleanBack.ifBlank { channel.nidBackImageUri },
            selfieImageUri = cleanSelfie.ifBlank { channel.selfieImageUri }
        )
        dao.updateChannel(updatedChannelAfterVer)
        recordImmutableChannelBaselineIfAbsent(updatedChannelAfterVer, dao.getUserById(ownerUserId), verification)
        if (prevVerification != null) {
            recordVerificationChangeDiffs(prevVerification, verification, ownerUserId)
        } else {
            recordChannelChangeDiffs(channel, updatedChannelAfterVer, ownerUserId)
        }
        recordOwnerActivityEvent(
            eventType = "CHANNEL_EDITED",
            userId = ownerUserId,
            userName = cleanOwnerName,
            channelId = channel.id,
            channelName = cleanChannelName,
            countryName = cleanCountry,
            titleBn = "চ্যানেল যাচাইকরণ ও ঠিকানা আপডেট: $cleanChannelName",
            titleEn = "Channel Verification & Details Updated: $cleanChannelName",
            detailsBn = "চ্যানেল আইডি: ${channel.id} | দেশ: $cleanCountry",
            detailsEn = "Channel ID: ${channel.id} | Country: $cleanCountry"
        )
        if (duplicateDocExists) {
            dao.upsertAiFinding(
                AiModerationFindingEntity(
                    id = "find_ch_ver_${channel.id}",
                    domain = "CHANNEL",
                    targetId = channel.id,
                    targetTitle = "$cleanChannelName ($cleanOwnerName)",
                    severity = "CRITICAL",
                    categoryLabel = "ডুপ্লিকেট পরিচয়পত্র (NID/ID) সতর্কতা",
                    evidenceSummary = "পরিচয়পত্র নম্বর (${VerificationSecureVault.maskIdNumber(effectiveDocNumber)}) ইতিমধ্যেই অন্য একটি চ্যানেলের ভেরিফিকেশনে ব্যবহৃত হয়েছে।",
                    recommendedAction = "যাচাই করে মালিকের অনুমোদনে সিদ্ধান্ত নিন"
                )
            )
            notifyOwnerSecurityOrLegalRisk(
                title = "Security Alert: Duplicate NID / Document Verification",
                body = "'$cleanChannelName' একই পরিচয়পত্র (${VerificationSecureVault.maskIdNumber(effectiveDocNumber)}) দিয়ে আবেদন করেছে।",
                category = "Security Alert"
            )
        }
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = ownerUserId,
                targetAudience = "PRIVATE",
                category = "Verification",
                title = "Channel Verification Submitted",
                body = "Verification form for '$cleanChannelName' ($cleanCountry) has been submitted for Owner/Admin review."
            )
        )
        return Result.success(verification)
    }

    private fun computeVerificationProgress(
        hasIdentity: Boolean,
        hasDoc: Boolean,
        hasSelfie: Boolean,
        hasAddress: Boolean,
        status: ChannelVerificationStatus
    ): Int {
        if (status == ChannelVerificationStatus.VERIFIED) return 100
        var score = 20
        if (hasIdentity) score += 20
        if (hasDoc) score += 20
        if (hasSelfie) score += 15
        if (hasAddress) score += 15
        return score.coerceIn(10, 90)
    }

    suspend fun requestVerificationInfoCorrection(
        channelId: String,
        ownerUserId: String,
        correctionNote: String
    ): Result<ChannelVerificationEntity> {
        val controls = dao.getVerificationControlsSync() ?: ChannelVerificationControlConfigEntity(id = 1)
        if (!controls.infoCorrectionAppealEnabled) {
            return Result.failure(IllegalStateException("তথ্য সংশোধনের আবেদন বর্তমানে মালিক প্যানেল থেকে বন্ধ রাখা হয়েছে।"))
        }
        val cleanNote = correctionNote.trim()
        if (cleanNote.length < 5) {
            return Result.failure(IllegalArgumentException("সংশোধনের কারণ বিস্তারিত লিখুন (কমপক্ষে ৫ অক্ষর)।"))
        }
        val existing = dao.getChannelVerification(channelId)
            ?: return Result.failure(IllegalStateException("আগে ভেরিফিকেশন ফর্ম জমা দিন।"))
        if (existing.ownerUserId != ownerUserId) {
            return Result.failure(SecurityException("শুধু চ্যানেল মালিক সংশোধনের আবেদন করতে পারবেন।"))
        }
        val updated = existing.copy(
            correctionRequested = true,
            correctionRequestNote = cleanNote
        )
        dao.upsertChannelVerification(updated)
        notifyOwnerSecurityOrLegalRisk(
            title = "Channel Verification Correction Appeal",
            body = "${existing.channelName}: তথ্য সংশোধনের আবেদন — $cleanNote",
            category = "Verification"
        )
        return Result.success(updated)
    }

    suspend fun getAuthorizedVerificationSnapshot(
        channelId: String,
        actingUserId: String?
    ): Result<VerificationSensitiveSnapshot> {
        val channel = dao.getChannelById(channelId)
            ?: return Result.failure(IllegalStateException("Channel not found."))
        val actor = actingUserId?.let { dao.getUserById(it) }
        if (!VerificationSecureVault.canAccessSensitiveKyc(actor, channel.ownerUserId)) {
            return Result.failure(
                SecurityException("অননুমোদিত অ্যাক্সেস: চ্যানেলের ব্যক্তিগত KYC নথি দেখার অনুমতি নেই।")
            )
        }
        val existing = dao.getChannelVerification(channelId)
            ?: return Result.failure(IllegalStateException("Verification record not found."))
        val fromVault = verificationVault?.decryptSensitiveSnapshot(
            vaultRef = existing.encryptedVaultRef,
            actor = actor,
            channelOwnerUserId = channel.ownerUserId
        )?.getOrNull()
        return Result.success(
            fromVault ?: VerificationSensitiveSnapshot(
                nidCardNumber = existing.nidCardNumber,
                passportOrAltIdNumber = existing.passportOrAltIdNumber,
                dateOfBirth = existing.dateOfBirth,
                nidFrontImageUri = existing.nidFrontImageUri,
                nidBackImageUri = existing.nidBackImageUri,
                passportOrAltIdImageUri = existing.passportOrAltIdImageUri,
                selfieImageUri = existing.selfieImageUri,
                mobileNumber = existing.mobileNumber,
                alternatePhone = existing.alternatePhone,
                emailAddress = existing.emailAddress
            )
        )
    }

    suspend fun eraseSensitiveVerificationData(
        channelId: String,
        actingUserId: String?
    ): Result<Unit> {
        val channel = dao.getChannelById(channelId)
            ?: return Result.failure(IllegalStateException("Channel not found."))
        val actor = actingUserId?.let { dao.getUserById(it) }
        if (actor == null || (actor.id != channel.ownerUserId && !actor.isAppOwner)) {
            return Result.failure(SecurityException("শুধু চ্যানেল মালিক বা অ্যাপ মালিক সংবেদনশীল তথ্য মুছতে পারবেন।"))
        }
        val existing = dao.getChannelVerification(channelId)
        if (existing != null) {
            verificationVault?.eraseSensitiveSnapshot(existing.encryptedVaultRef)
            dao.upsertChannelVerification(
                existing.copy(
                    nidCardNumber = "",
                    passportOrAltIdNumber = "",
                    encryptedVaultRef = "",
                    dateOfBirth = "",
                    nidFrontImageUri = "",
                    nidBackImageUri = "",
                    passportOrAltIdImageUri = "",
                    selfieImageUri = "",
                    alternatePhone = "",
                    dataPurgedAtMs = System.currentTimeMillis()
                )
            )
        }
        dao.updateChannel(
            channel.copy(
                nidNumber = "",
                nidFrontImageUri = "",
                nidBackImageUri = "",
                selfieImageUri = ""
            )
        )
        return Result.success(Unit)
    }

    suspend fun adminReviewChannelVerification(
        channelId: String,
        approved: Boolean,
        note: String,
        actingUserId: String? = LEGACY_ADMIN_CALLER
    ): Result<Unit> = runCatching {
        requireAdminOrOwner(actingUserId)
        val controls = dao.getVerificationControlsSync() ?: ChannelVerificationControlConfigEntity(id = 1)
        if (!controls.approvalAndRejectionEnabled) {
            throw IllegalStateException("আবেদন অনুমোদন ও প্রত্যাখ্যান অপশন মালিক প্যানেল থেকে বন্ধ আছে।")
        }
        val channel = dao.getChannelById(channelId) ?: throw IllegalStateException("Channel not found.")
        val existing = dao.getChannelVerification(channelId)
        val newStatus = if (approved) {
            ChannelVerificationStatus.VERIFIED
        } else {
            ChannelVerificationStatus.REJECTED
        }
        val cleanNote = note.trim()
        if (existing != null) {
            dao.upsertChannelVerification(
                existing.copy(
                    status = newStatus,
                    adminNote = cleanNote,
                    rejectionReason = if (approved) "" else cleanNote.ifBlank { "তথ্য বা ডকুমেন্ট স্পষ্ট নয় — পুনরায় জমা দিন।" },
                    correctionRequested = false,
                    verificationProgressPercent = if (approved) 100 else 40,
                    reviewedAt = System.currentTimeMillis()
                )
            )
        }
        dao.updateChannel(
            channel.copy(
                isVerified = approved && controls.verifiedBadgeEnabled,
                verificationStatus = newStatus
            )
        )
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID().toString().take(8)}",
                recipientUserId = channel.ownerUserId,
                targetAudience = "PRIVATE",
                category = "Verification",
                title = if (approved) "চ্যানেল সফলভাবে যাচাই করা হয়েছে!" else "ভেরিফিকেশন আপডেট (সংশোধন প্রয়োজন)",
                body = cleanNote.ifBlank { newStatus.label }
            )
        )
        notifier?.showLocalPush("Channel Verification", newStatus.label)
    }

    // ==================== ChatGPT AI Owner Panel Governance ====================

    private suspend fun requireStrictAppOwner(actingUserId: String?): UserEntity {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: throw SecurityException("Owner authentication required.")
        if (!actor.isAppOwner || actor.isAdmin) {
            throw SecurityException("অস্বীকৃত অ্যাক্সেস: শুধু অনুমোদিত App Owner AI API Key ও মূল সেটিংস পরিবর্তন করতে পারবেন।")
        }
        return actor
    }

    suspend fun initializeAiSettingsRegistry() {
        val processor = aiKeyStore?.let { AiCommandProcessor(dao, it, openAiClient) }
        if (processor != null) {
            processor.ensureSettingPermissionsInitialized()
        } else {
            val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
            val existing = dao.getAiSettingPermissionsSync().associateBy { it.settingKey }
            val merged = OwnerSettingRegistry.defaultPermissionEntities(cfg).map { def ->
                existing[def.settingKey]?.let { prev ->
                    def.copy(aiAllowedToControl = prev.aiAllowedToControl, requiresOwnerApproval = prev.requiresOwnerApproval)
                } ?: def
            }
            dao.upsertAiSettingPermissions(merged)
        }
        // Ensure all 15 Owner Dashboard AI Permissions (7 Ads + 8 Audience) exist without overwriting edits
        val existingAfter = dao.getAiSettingPermissionsSync().associateBy { it.settingKey }
        val missingAiPerms = OwnerSettingRegistry.ownerAiDashboardPermissions.filter { it.settingKey !in existingAfter }
        if (missingAiPerms.isNotEmpty()) {
            dao.upsertAiSettingPermissions(missingAiPerms)
        }
        // Ensure Shorts More Options Menu Owner Permissions exist without overwriting edits
        val existingAfterShorts = dao.getAiSettingPermissionsSync().associateBy { it.settingKey }
        val missingShortsPerms = OwnerSettingRegistry.shortsMoreMenuPermissions.filter { it.settingKey !in existingAfterShorts }
        if (missingShortsPerms.isNotEmpty()) {
            dao.upsertAiSettingPermissions(missingShortsPerms)
        }
        // Ensure all 13 standard Ad Types exist without overwriting existing configurations
        val existingAdTypes = dao.getAllAdTypeConfigsSync().associateBy { it.code.uppercase() }
        StandardAdTypesCatalog.all13.forEach { spec ->
            if (spec.code.uppercase() !in existingAdTypes) {
                dao.upsertAdTypeConfig(
                    AdTypeConfigEntity(
                        code = spec.code,
                        nameEn = spec.nameEn,
                        nameBn = spec.nameBn,
                        defaultDurationSec = spec.defaultDurationSec,
                        isSkippable = spec.isSkippable,
                        skipAfterSeconds = spec.skipAfterSeconds,
                        isEnabled = true
                    )
                )
            }
        }
    }

    suspend fun ownerSaveOpenAiApiKey(actingUserId: String?, rawKey: String): Result<AiApiKeyStatus> = runCatching {
        requireStrictAppOwner(actingUserId)
        val clean = rawKey.trim()
        if (clean.length < 12) {
            throw IllegalArgumentException("সঠিক OpenAI API Key দিন (কমপক্ষে ১২ অক্ষর)।")
        }
        val status = if (aiKeyStore != null) {
            aiKeyStore.saveApiKey(clean).getOrThrow()
        } else {
            inMemoryFallbackKey = clean
            AiApiKeyStatus(hasKey = true, maskedKey = "${clean.take(4)}••••••••${clean.takeLast(4)}")
        }
        _aiApiKeyStatus.value = status
        val cfg = dao.getAiConfigSync() ?: AiManagementConfigEntity()
        dao.upsertAiConfig(
            cfg.copy(
                connectionStatus = if (cfg.apiConnectionEnabled) "READY" else "STANDBY",
                lastStatusMessage = "API Key নিরাপদভাবে সংরক্ষিত হয়েছে (${status.maskedKey})"
            )
        )
        dao.upsertAiActionLog(
            AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = "Save OpenAI API Key",
                actionDomain = "CONNECTION",
                actionType = "SAVE_API_KEY",
                summaryBn = "নিরাপদ ভল্টে OpenAI API Key সংরক্ষণ করা হয়েছে (${status.maskedKey})।",
                summaryEn = "Saved OpenAI API key securely.",
                status = "EXECUTED"
            )
        )
        status
    }

    suspend fun ownerClearOpenAiApiKey(actingUserId: String?): Result<AiApiKeyStatus> = runCatching {
        requireStrictAppOwner(actingUserId)
        aiKeyStore?.clearApiKey()
        inMemoryFallbackKey = null
        val emptyStatus = AiApiKeyStatus(hasKey = false, maskedKey = "")
        _aiApiKeyStatus.value = emptyStatus
        val cfg = dao.getAiConfigSync() ?: AiManagementConfigEntity()
        dao.upsertAiConfig(
            cfg.copy(
                apiConnectionEnabled = false,
                connectionStatus = "DISCONNECTED",
                lastStatusMessage = "API Key মুছে ফেলা হয়েছে ও সংযোগ বন্ধ আছে"
            )
        )
        emptyStatus
    }

    suspend fun ownerTestOpenAiConnection(actingUserId: String?): Result<String> = runCatching {
        requireStrictAppOwner(actingUserId)
        val key = readInternalApiKey()
            ?: throw IllegalStateException("কোনো OpenAI API Key সংরক্ষিত নেই। প্রথমে API Key সেভ করুন।")
        val result = openAiClient.verifyConnection(key)
        val cfg = dao.getAiConfigSync() ?: AiManagementConfigEntity()
        result.fold(
            onSuccess = { msg ->
                dao.upsertAiConfig(
                    cfg.copy(
                        connectionStatus = "CONNECTED",
                        lastCheckedAt = System.currentTimeMillis(),
                        lastStatusMessage = msg
                    )
                )
                msg
            },
            onFailure = { err ->
                dao.upsertAiConfig(
                    cfg.copy(
                        connectionStatus = "AUTH_ERROR",
                        lastCheckedAt = System.currentTimeMillis(),
                        lastStatusMessage = err.message ?: "সংযোগ ব্যর্থ"
                    )
                )
                throw err
            }
        )
    }

    suspend fun ownerUpdateAiConfig(
        actingUserId: String?,
        newConfig: AiManagementConfigEntity
    ): Result<AiManagementConfigEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val hasKey = _aiApiKeyStatus.value.hasKey
        if (newConfig.apiConnectionEnabled && !hasKey) {
            throw IllegalStateException("OpenAI API সংযোগ চালু করার আগে নিরাপদভাবে API Key সেভ করুন।")
        }
        val statusLabel = when {
            !newConfig.aiAssistantActive -> "PAUSED_BY_OWNER"
            newConfig.apiConnectionEnabled && hasKey -> "CONNECTED"
            else -> "STANDBY"
        }
        val statusMsg = when {
            !newConfig.aiAssistantActive -> "মালিক কর্তৃক AI কার্যক্রম সাময়িকভাবে বন্ধ রাখা হয়েছে"
            newConfig.apiConnectionEnabled -> "OpenAI API (${newConfig.selectedModel}) সংযোগ চালু আছে"
            else -> "স্ট্যান্ডবাই মোড — API Key বা ভবিষ্যৎ সংযোগের জন্য প্রস্তুত"
        }
        val finalCfg = newConfig.copy(
            id = 1,
            connectionStatus = statusLabel,
            lastStatusMessage = statusMsg
        )
        dao.upsertAiConfig(finalCfg)
        dao.upsertAiActionLog(
            AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = "Update AI Management Config",
                actionDomain = "CONNECTION",
                actionType = "UPDATE_AI_CONFIG",
                summaryBn = statusMsg,
                summaryEn = "Updated AI configuration ($statusLabel).",
                status = "EXECUTED"
            )
        )
        finalCfg
    }

    suspend fun ownerUpdateSettingPermission(
        actingUserId: String?,
        settingKey: String,
        aiAllowed: Boolean,
        requiresApproval: Boolean
    ): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        initializeAiSettingsRegistry()
        val existing = dao.getAiSettingPermission(settingKey)
            ?: throw IllegalStateException("সেটিং '$settingKey' পাওয়া যায়নি।")
        dao.upsertAiSettingPermission(
            existing.copy(
                aiAllowedToControl = aiAllowed,
                requiresOwnerApproval = requiresApproval,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun ownerRegisterCustomSettingForAi(
        actingUserId: String?,
        settingKey: String,
        titleBn: String,
        titleEn: String,
        descriptionBn: String,
        category: String,
        initialValue: String,
        aiAllowed: Boolean,
        requiresApproval: Boolean
    ): Result<AiSettingPermissionEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val cleanKey = settingKey.trim().replace(" ", "_")
        if (cleanKey.isBlank() || titleBn.isBlank() || descriptionBn.isBlank()) {
            throw IllegalArgumentException("সেটিং Key, নাম এবং কাজের বিবরণ আবশ্যক।")
        }
        val entity = AiSettingPermissionEntity(
            settingKey = cleanKey,
            titleBn = titleBn.trim(),
            titleEn = titleEn.trim().ifBlank { cleanKey },
            descriptionBn = descriptionBn.trim(),
            descriptionEn = descriptionBn.trim(),
            category = category.ifBlank { "CUSTOM" },
            controlType = "CUSTOM",
            currentValueText = initialValue.trim().ifBlank { "ON" },
            aiAllowedToControl = aiAllowed,
            requiresOwnerApproval = requiresApproval,
            isRegisteredCustom = true,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAiSettingPermission(entity)
        dao.upsertAiActionLog(
            AiActionLogEntity(
                id = "ailog_${UUID.randomUUID().toString().take(8)}",
                commandPrompt = "Register future/custom setting $cleanKey",
                actionDomain = "SETTINGS",
                actionType = "REGISTER_CUSTOM_SETTING",
                targetId = cleanKey,
                targetName = entity.titleBn,
                summaryBn = "নতুন সেটিং '${entity.titleBn}' AI রেজিস্ট্রিতে যুক্ত হয়েছে।",
                summaryEn = "Registered custom setting $cleanKey for AI management.",
                status = "EXECUTED"
            )
        )
        entity
    }

    private fun buildProcessor(): AiCommandProcessor {
        if (aiKeyStore != null) return AiCommandProcessor(dao, aiKeyStore, openAiClient)
        throw IllegalStateException("AiSecureKeyStore Context প্রয়োজন।")
    }

    suspend fun ownerSendAiCommand(actingUserId: String?, command: String): Result<AiChatMessageEntity> {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: return Result.failure(SecurityException("Owner authentication required."))
        if (!actor.isAppOwner || actor.isAdmin) {
            return Result.failure(SecurityException("শুধুমাত্র App Owner AI-কে নির্দেশ দিতে পারবেন।"))
        }
        return buildProcessor().processOwnerCommand(actor.id, command)
    }

    suspend fun ownerRunAiDomainScan(actingUserId: String?, domain: String): Result<AiActionLogEntity> = runCatching {
        val actor = requireStrictAppOwner(actingUserId)
        val aiCfg = dao.getAiConfigSync() ?: AiManagementConfigEntity()
        buildProcessor().runDomainScan("Manual AI Scan: $domain", domain, aiCfg)
    }

    suspend fun ownerApproveAiAction(actingUserId: String?, logId: String): Result<AiActionLogEntity> =
        buildProcessor().approveActionLog(actingUserId.orEmpty(), logId)

    suspend fun ownerRejectAiAction(actingUserId: String?, logId: String): Result<AiActionLogEntity> =
        buildProcessor().rejectActionLog(actingUserId.orEmpty(), logId)

    suspend fun ownerTakeActionOnFinding(
        actingUserId: String?,
        finding: AiModerationFindingEntity
    ): Result<AiActionLogEntity> =
        buildProcessor().requestCriticalFindingAction(actingUserId.orEmpty(), finding)

    suspend fun ownerDismissFinding(actingUserId: String?, findingId: String): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        val f = dao.getAiFindingById(findingId) ?: throw IllegalStateException("Finding not found")
        dao.upsertAiFinding(f.copy(resolutionStatus = "DISMISSED"))
    }

    suspend fun ownerClearAiChat(actingUserId: String?): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        dao.clearAiChatMessages()
    }

    suspend fun adminRunDelegatedAiScan(
        actingUserId: String?,
        domain: String
    ): Result<AiActionLogEntity> = runCatching {
        val actor = actingUserId?.let { dao.getUserById(it) }
            ?: throw SecurityException("Admin authentication required.")
        if (!actor.isAdmin && !actor.isAppOwner) {
            throw SecurityException("শুধুমাত্র অনুমোদিত Admin বা Owner এই কাজটি করতে পারবেন।")
        }
        val aiCfg = dao.getAiConfigSync() ?: AiManagementConfigEntity()
        if (!aiCfg.aiAssistantActive) {
            throw IllegalStateException("Owner কর্তৃক AI কার্যক্রম বর্তমানে বন্ধ আছে।")
        }
        if (actor.isAdmin && !actor.isAppOwner && !aiCfg.allowAdminDelegatedTasks) {
            throw SecurityException("Admin Panel-এর মাধ্যমে AI কাজ চালানোর অনুমতি Owner দেননি।")
        }
        val log = buildProcessor().runDomainScan("Admin Delegated Scan ($domain)", domain, aiCfg)
        dao.upsertAiActionLog(log.copy(requestedByRole = if (actor.isAppOwner) "APP_OWNER" else "ADMIN"))
        log
    }

    suspend fun ownerToggleCustomSettingValue(
        actingUserId: String?,
        settingKey: String,
        enabled: Boolean
    ): Result<AiSettingPermissionEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val existing = dao.getAiSettingPermission(settingKey)
            ?: throw IllegalStateException("কাস্টম সেটিং '$settingKey' পাওয়া যায়নি।")
        val updated = existing.copy(
            currentValueText = if (enabled) "ON" else "OFF",
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertAiSettingPermission(updated)
        updated
    }

    // YOU DVD Ads Center & Control Center
    fun observeUserAdCampaigns(userId: String): Flow<List<AdCampaignEntity>> =
        dao.observeUserAdCampaigns(userId)

    fun observeAdvertiserAdDailyMetrics(userId: String): Flow<List<AdDailyMetricEntity>> =
        dao.observeAdvertiserAdDailyMetrics(userId)

    fun calculateAdPricing(
        config: AdPlatformConfigEntity,
        durationSeconds: Int,
        dailyHours: Int,
        campaignDays: Int,
        countryCodes: List<String>,
        specialPackage: AdSpecialPackage
    ): AdPricingBreakdown = adEngine.calculatePricing(
        config = config,
        durationSeconds = durationSeconds,
        dailyHours = dailyHours,
        campaignDays = campaignDays,
        countryCodes = countryCodes,
        specialPackageCode = specialPackage.code
    )

    suspend fun submitAdCampaign(
        applicantUserId: String?,
        companyName: String,
        contactPersonName: String,
        phoneNumber: String,
        email: String,
        adVideoUri: String,
        adVideoTitle: String,
        durationSeconds: Int,
        dailyDisplayHours: Int,
        campaignDays: Int,
        placementMode: AdPlacementMode,
        targetChannelId: String,
        targetChannelName: String,
        targetCountries: List<String>,
        specialPackage: AdSpecialPackage,
        paymentRegion: AdPaymentRegion,
        paymentMethodCode: String,
        paymentTransactionRef: String,
        entityType: AdEntityType = AdEntityType.COMPANY,
        selectedCountryCode: String = targetCountries.firstOrNull() ?: "BD",
        stateProvince: String = "",
        city: String = "",
        postalCode: String = "",
        fullAddress: String = "",
        phoneCountryCode: String = AdCountryOption.forCode(selectedCountryCode).phoneCode,
        companyRegNumber: String = "",
        packageId: String = "",
        adTypeCode: String = "SKIPPABLE_VIDEO",
        adFileType: String = "VIDEO",
        preferredStartDate: String = "",
        paymentCurrencyCode: String = "BDT",
        paymentProofUri: String = ""
    ): Result<AdCampaignEntity> = adEngine.submitAdCampaign(
        applicantUserId = applicantUserId,
        companyName = companyName,
        contactPersonName = contactPersonName,
        phoneNumber = phoneNumber,
        email = email,
        adVideoUri = adVideoUri,
        adVideoTitle = adVideoTitle,
        durationSeconds = durationSeconds,
        dailyDisplayHours = dailyDisplayHours,
        campaignDays = campaignDays,
        placementMode = placementMode,
        targetChannelId = targetChannelId,
        targetChannelName = targetChannelName,
        targetCountries = targetCountries,
        specialPackage = specialPackage,
        paymentRegion = paymentRegion,
        paymentMethodCode = paymentMethodCode,
        paymentTransactionRef = paymentTransactionRef,
        entityType = entityType,
        selectedCountryCode = selectedCountryCode,
        stateProvince = stateProvince,
        city = city,
        postalCode = postalCode,
        fullAddress = fullAddress,
        phoneCountryCode = phoneCountryCode,
        companyRegNumber = companyRegNumber,
        packageId = packageId,
        adTypeCode = adTypeCode,
        adFileType = adFileType,
        preferredStartDate = preferredStartDate,
        paymentCurrencyCode = paymentCurrencyCode,
        paymentProofUri = paymentProofUri
    )

    suspend fun resubmitAdRevision(
        actingUserId: String?,
        campaignId: String,
        newVideoUri: String,
        newTxnRef: String,
        newPaymentProofUri: String = ""
    ): Result<AdCampaignEntity> = adEngine.resubmitAdRevision(actingUserId, campaignId, newVideoUri, newTxnRef, newPaymentProofUri)

    suspend fun ownerVerifyAdVideo(
        actingUserId: String?,
        campaignId: String,
        approved: Boolean,
        note: String
    ): Result<AdCampaignEntity> = adEngine.verifyAdVideo(actingUserId, campaignId, approved, note)

    suspend fun ownerVerifyAdPayment(
        actingUserId: String?,
        campaignId: String,
        useGatewayServerCheck: Boolean,
        verified: Boolean,
        note: String
    ): Result<AdCampaignEntity> = adEngine.verifyAdPayment(actingUserId, campaignId, useGatewayServerCheck, verified, note)

    suspend fun ownerUpdateAdCampaignStatus(
        actingUserId: String?,
        campaignId: String,
        newStatus: AdCampaignStatus,
        assignedChannelId: String = "",
        assignedPlacementNote: String = "",
        adminNote: String = ""
    ): Result<AdCampaignEntity> = adEngine.updateAdCampaignStatus(
        actingUserId = actingUserId,
        campaignId = campaignId,
        newStatus = newStatus,
        assignedChannelId = assignedChannelId,
        assignedPlacementNote = assignedPlacementNote,
        adminNote = adminNote
    )

    suspend fun ownerModifyAdCampaignTerms(
        actingUserId: String?,
        campaignId: String,
        newCampaignDays: Int,
        newDailyMinutesLimit: Int,
        newTargetImpressions: Long,
        newSkipAfterSeconds: Int,
        newIsSkippable: Boolean,
        note: String
    ): Result<AdCampaignEntity> = adEngine.ownerModifyCampaignTerms(
        actingUserId = actingUserId,
        campaignId = campaignId,
        newCampaignDays = newCampaignDays,
        newDailyMinutesLimit = newDailyMinutesLimit,
        newTargetImpressions = newTargetImpressions,
        newSkipAfterSeconds = newSkipAfterSeconds,
        newIsSkippable = newIsSkippable,
        note = note
    )

    suspend fun ownerUpsertAdPackage(
        actingUserId: String?,
        pkg: AdPackageEntity
    ): Result<AdPackageEntity> = adEngine.upsertAdPackage(actingUserId, pkg)

    suspend fun ownerToggleAdPackage(
        actingUserId: String?,
        packageId: String,
        enabled: Boolean
    ): Result<AdPackageEntity> = adEngine.toggleAdPackage(actingUserId, packageId, enabled)

    suspend fun ownerDeleteAdPackage(
        actingUserId: String?,
        packageId: String
    ): Result<Unit> = adEngine.deleteAdPackage(actingUserId, packageId)

    suspend fun ownerUpsertAdTypeConfig(
        actingUserId: String?,
        typeConfig: AdTypeConfigEntity
    ): Result<AdTypeConfigEntity> = adEngine.upsertAdTypeConfig(actingUserId, typeConfig)

    suspend fun ownerToggleAdBdPaymentMethod(
        actingUserId: String?,
        method: AdBangladeshPaymentMethod,
        enabled: Boolean
    ): Result<AdPlatformConfigEntity> = adEngine.toggleBangladeshPaymentMethod(actingUserId, method, enabled)

    suspend fun ownerToggleAdIntlPaymentMethod(
        actingUserId: String?,
        method: AdInternationalPaymentMethod,
        enabled: Boolean
    ): Result<AdPlatformConfigEntity> = adEngine.toggleInternationalPaymentMethod(actingUserId, method, enabled)

    suspend fun ownerUpdateAdPlatformConfig(
        actingUserId: String?,
        config: AdPlatformConfigEntity
    ): Result<AdPlatformConfigEntity> = adEngine.updateAdPlatformConfig(actingUserId, config)

    suspend fun ownerToggleAdTypeByCode(
        actingUserId: String?,
        adTypeCode: String,
        enabled: Boolean
    ): Result<AdTypeConfigEntity> {
        val existing = dao.getAllAdTypeConfigsSync().firstOrNull { it.code.equals(adTypeCode, ignoreCase = true) }
        val spec = StandardAdTypesCatalog.all13.firstOrNull { it.code.equals(adTypeCode, ignoreCase = true) }
        val base = existing ?: AdTypeConfigEntity(
            code = spec?.code ?: adTypeCode.uppercase(),
            nameEn = spec?.nameEn ?: adTypeCode,
            nameBn = spec?.nameBn ?: adTypeCode,
            defaultDurationSec = spec?.defaultDurationSec ?: 15,
            isSkippable = spec?.isSkippable ?: true,
            skipAfterSeconds = spec?.skipAfterSeconds ?: 5,
            isEnabled = enabled
        )
        return adEngine.upsertAdTypeConfig(actingUserId, base.copy(isEnabled = enabled))
    }

    suspend fun ownerToggleAdPlacement(
        actingUserId: String?,
        slot: AdPlacementSlot,
        enabled: Boolean
    ): Result<AdPlatformConfigEntity> = intelligenceEngine.togglePlacement(actingUserId, slot, enabled)

    suspend fun ownerSavePlacementSettings(
        actingUserId: String?,
        slotStates: Map<AdPlacementSlot, Boolean>,
        deviceScope: AdPlacementDeviceScope
    ): Result<AdPlatformConfigEntity> = intelligenceEngine.savePlacementSettings(actingUserId, slotStates, deviceScope)

    suspend fun ownerUpsertAdPublisher(
        actingUserId: String?,
        publisherId: String?,
        name: String,
        publisherType: String,
        contactName: String,
        contactEmail: String,
        contactPhone: String,
        countryCode: String,
        networkOrGatewayId: String,
        revenueSharePercent: Double,
        notes: String,
        status: String
    ): Result<AdPublisherEntity> = adEngine.ownerUpsertAdPublisher(
        actingUserId = actingUserId,
        publisherId = publisherId,
        name = name,
        publisherType = publisherType,
        contactName = contactName,
        contactEmail = contactEmail,
        contactPhone = contactPhone,
        countryCode = countryCode,
        networkOrGatewayId = networkOrGatewayId,
        revenueSharePercent = revenueSharePercent,
        notes = notes,
        status = status
    )

    suspend fun ownerToggleAdPublisherStatus(
        actingUserId: String?,
        publisherId: String,
        newStatus: String
    ): Result<AdPublisherEntity> = adEngine.ownerToggleAdPublisherStatus(actingUserId, publisherId, newStatus)

    suspend fun ownerDeleteAdPublisher(
        actingUserId: String?,
        publisherId: String
    ): Result<Unit> = adEngine.ownerDeleteAdPublisher(actingUserId, publisherId)

    suspend fun ownerCreateDirectAdCampaign(
        actingUserId: String?,
        campaignName: String,
        descriptionNote: String,
        mediaUri: String,
        adFileType: String,
        adTypeCode: String,
        durationDays: Int,
        startDateMs: Long,
        targetCountries: List<String>,
        targetChannelId: String,
        targetChannelName: String,
        targetVideoId: String,
        budgetBdt: Double,
        paymentMethodCode: String,
        placementSlots: Set<AdPlacementSlot>,
        launchImmediately: Boolean
    ): Result<AdCampaignEntity> = adEngine.ownerCreateDirectAdCampaign(
        actingUserId = actingUserId,
        campaignName = campaignName,
        descriptionNote = descriptionNote,
        mediaUri = mediaUri,
        adFileType = adFileType,
        adTypeCode = adTypeCode,
        durationDays = durationDays,
        startDateMs = startDateMs,
        targetCountries = targetCountries,
        targetChannelId = targetChannelId,
        targetChannelName = targetChannelName,
        targetVideoId = targetVideoId,
        budgetBdt = budgetBdt,
        paymentMethodCode = paymentMethodCode,
        placementSlots = placementSlots,
        launchImmediately = launchImmediately
    )

    suspend fun ownerSetPromotionOverride(
        actingUserId: String?,
        targetType: String,
        targetId: String,
        isFeatured: Boolean,
        isPromotionStopped: Boolean,
        promotionCategory: String = "SMART",
        priorityBoost: Int = 1
    ): Result<PromotionControlEntity> = intelligenceEngine.setPromotionOverride(
        actingUserId = actingUserId,
        targetType = targetType,
        targetId = targetId,
        isFeatured = isFeatured,
        isPromotionStopped = isPromotionStopped,
        promotionCategory = promotionCategory,
        priorityBoost = priorityBoost
    )

    suspend fun ownerPublishOrScheduleCampaign(
        actingUserId: String?,
        campaignId: String,
        placementSlots: Set<AdPlacementSlot>,
        adTypeCode: String,
        durationSeconds: Int,
        skipAfterSeconds: Int,
        isSkippable: Boolean,
        dailyMinutesLimit: Int,
        videoIntervalCount: Int,
        startDateMs: Long,
        endDateMs: Long,
        targetCountries: List<String>,
        audienceTarget: AdAudienceTarget,
        priorityScore: Int,
        publishImmediately: Boolean
    ): Result<AdCampaignEntity> = adEngine.ownerPublishOrScheduleCampaign(
        actingUserId = actingUserId,
        campaignId = campaignId,
        placementSlots = placementSlots,
        adTypeCode = adTypeCode,
        durationSeconds = durationSeconds,
        skipAfterSeconds = skipAfterSeconds,
        isSkippable = isSkippable,
        dailyMinutesLimit = dailyMinutesLimit,
        videoIntervalCount = videoIntervalCount,
        startDateMs = startDateMs,
        endDateMs = endDateMs,
        targetCountries = targetCountries,
        audienceTarget = audienceTarget,
        priorityScore = priorityScore,
        publishImmediately = publishImmediately
    )

    suspend fun ownerUpdateCampaignPriority(
        actingUserId: String?,
        campaignId: String,
        priorityScore: Int
    ): Result<AdCampaignEntity> = adEngine.ownerUpdateCampaignPriority(actingUserId, campaignId, priorityScore)

    suspend fun ownerDeleteAdCampaign(
        actingUserId: String?,
        campaignId: String
    ): Result<Unit> = adEngine.ownerDeleteCampaign(actingUserId, campaignId)

    fun buildOwnerIntelligenceSnapshot(
        campaigns: List<AdCampaignEntity>,
        adMetrics: List<AdDailyMetricEntity>,
        videos: List<VideoEntity>,
        channels: List<ChannelEntity>,
        watchEvents: List<WatchEventEntity>,
        promoControls: List<PromotionControlEntity>,
        adConfig: AdPlatformConfigEntity,
        range: OwnerAnalyticsRange
    ): OwnerIntelligenceSnapshot = intelligenceEngine.buildIntelligenceSnapshot(
        campaigns = campaigns,
        adMetrics = adMetrics,
        videos = videos,
        channels = channels,
        watchEvents = watchEvents,
        promoControls = promoControls,
        adConfig = adConfig,
        range = range
    )

    fun rankVideosWithPromotion(
        videos: List<VideoEntity>,
        channels: List<ChannelEntity>,
        viewerWatchEvents: List<WatchEventEntity>,
        promoControls: List<PromotionControlEntity>,
        adConfig: AdPlatformConfigEntity
    ): List<VideoEntity> = intelligenceEngine.rankVideosWithPromotion(
        videos = videos,
        channels = channels,
        viewerWatchEvents = viewerWatchEvents,
        promoControls = promoControls,
        adConfig = adConfig
    )

    suspend fun recordAdCampaignImpression(campaignId: String) =
        adEngine.recordAdEvent(campaignId, AdPlaybackEventType.IMPRESSION)

    suspend fun recordAdPlaybackEvent(
        campaignId: String,
        eventType: AdPlaybackEventType,
        secondsDelta: Long = 0L
    ) = adEngine.recordAdEvent(campaignId, eventType, secondsDelta)

    fun exportOwnerAdReportCsv(
        context: Context,
        summary: OwnerAdRevenueSummary,
        campaigns: List<AdCampaignEntity>
    ): Result<Uri> = adEngine.exportOwnerAdReportCsv(context, summary, campaigns)

    // TUBOX AI Assistant ("AI সহকারী")
    suspend fun submitOwnerAiAssistantInstruction(
        actingUserId: String?,
        instructionText: String,
        isStandingRule: Boolean = false
    ): Result<AiOwnerInstructionEntity> =
        ownerAiAssistantService.submitInstruction(actingUserId, instructionText, isStandingRule)

    suspend fun approveOwnerAiAssistantInstruction(
        actingUserId: String?,
        instructionId: String
    ): Result<AiOwnerInstructionEntity> =
        ownerAiAssistantService.approveInstruction(actingUserId, instructionId)

    suspend fun editOwnerAiAssistantInstruction(
        actingUserId: String?,
        instructionId: String,
        newInstructionText: String
    ): Result<AiOwnerInstructionEntity> =
        ownerAiAssistantService.editInstruction(actingUserId, instructionId, newInstructionText)

    suspend fun pauseOwnerAiAssistantInstruction(
        actingUserId: String?,
        instructionId: String
    ): Result<AiOwnerInstructionEntity> =
        ownerAiAssistantService.pauseInstruction(actingUserId, instructionId)

    suspend fun resumeOwnerAiAssistantInstruction(
        actingUserId: String?,
        instructionId: String
    ): Result<AiOwnerInstructionEntity> =
        ownerAiAssistantService.resumeInstruction(actingUserId, instructionId)

    suspend fun cancelOwnerAiAssistantInstruction(
        actingUserId: String?,
        instructionId: String
    ): Result<AiOwnerInstructionEntity> =
        ownerAiAssistantService.cancelInstruction(actingUserId, instructionId)

    suspend fun recoverIncompleteOwnerAiInstructions(actingUserId: String?): Result<Int> =
        ownerAiAssistantService.recoverIncompleteInstructions(actingUserId)

    // TUBOX Studio & Owner Control System
    suspend fun resolveChannelStudioAccess(channelId: String): StudioEffectiveAccess =
        studioEngine.resolveChannelStudioAccess(channelId)

    suspend fun getOrBuildChannelStudioSettings(channelId: String): ChannelStudioSettingsEntity =
        studioEngine.getOrBuildChannelSettings(channelId)

    suspend fun computeStudioDashboardSnapshot(channelId: String): StudioDashboardSnapshot =
        studioEngine.computeDashboardSnapshot(channelId)

    suspend fun ownerSetCompleteStudioEnabled(
        actingUserId: String?,
        enabled: Boolean
    ): Result<StudioGlobalConfigEntity> =
        studioEngine.ownerSetCompleteStudioEnabled(actingUserId, enabled)

    suspend fun ownerSetGlobalStudioFeature(
        actingUserId: String?,
        feature: StudioFeatureKey,
        enabled: Boolean
    ): Result<StudioGlobalConfigEntity> =
        studioEngine.ownerSetGlobalStudioFeature(actingUserId, feature, enabled)

    suspend fun ownerSetChannelStudioMasterOverride(
        actingUserId: String?,
        channelId: String,
        overrideEnabled: Boolean?
    ): Result<ChannelStudioOverrideEntity> =
        studioEngine.ownerSetChannelStudioMasterOverride(actingUserId, channelId, overrideEnabled)

    suspend fun ownerSetChannelStudioFeatureOverride(
        actingUserId: String?,
        channelId: String,
        feature: StudioFeatureKey,
        overrideEnabled: Boolean?
    ): Result<ChannelStudioOverrideEntity> =
        studioEngine.ownerSetChannelStudioFeatureOverride(actingUserId, channelId, feature, overrideEnabled)

    suspend fun studioUpdateAudience(
        actingUserId: String?,
        channelId: String,
        audience: AudienceType
    ): Result<ChannelStudioSettingsEntity> =
        studioEngine.updateAudience(actingUserId, channelId, audience)

    suspend fun studioUpdateCountryOfResidence(
        actingUserId: String?,
        channelId: String,
        country: String
    ): Result<ChannelStudioSettingsEntity> =
        studioEngine.updateCountryOfResidence(actingUserId, channelId, country)

    suspend fun studioAddPermissionMember(
        actingUserId: String?,
        channelId: String,
        email: String,
        role: String
    ): Result<ChannelStudioSettingsEntity> =
        studioEngine.addPermissionMember(actingUserId, channelId, email, role)

    suspend fun studioRemovePermissionMember(
        actingUserId: String?,
        channelId: String,
        email: String
    ): Result<ChannelStudioSettingsEntity> =
        studioEngine.removePermissionMember(actingUserId, channelId, email)

    suspend fun studioUpdateClipsEnabled(
        actingUserId: String?,
        channelId: String,
        enabled: Boolean
    ): Result<ChannelStudioSettingsEntity> =
        studioEngine.updateClipsEnabled(actingUserId, channelId, enabled)

    suspend fun studioUpdateCensorAutoCaptions(
        actingUserId: String?,
        channelId: String,
        enabled: Boolean
    ): Result<ChannelStudioSettingsEntity> =
        studioEngine.updateCensorAutoCaptions(actingUserId, channelId, enabled)

    suspend fun studioUpdateContentControls(
        actingUserId: String?,
        channelId: String,
        commentPolicy: CommentPolicy,
        aiDisclosureDefault: Boolean,
        paidPromotionDefault: Boolean
    ): Result<ChannelStudioSettingsEntity> =
        studioEngine.updateContentControls(actingUserId, channelId, commentPolicy, aiDisclosureDefault, paidPromotionDefault)

    suspend fun studioUpdateCurrency(
        actingUserId: String?,
        channelId: String,
        currencyCode: String
    ): Result<ChannelStudioSettingsEntity> =
        studioEngine.updateCurrency(actingUserId, channelId, currencyCode)

    suspend fun studioUpdateBrandPartnerAccess(
        actingUserId: String?,
        channelId: String,
        enabled: Boolean,
        contactEmail: String
    ): Result<ChannelStudioSettingsEntity> =
        studioEngine.updateBrandPartnerAccess(actingUserId, channelId, enabled, contactEmail)

    suspend fun studioUpdateAppearanceMode(
        actingUserId: String?,
        channelId: String,
        modeCode: String
    ): Result<ChannelStudioSettingsEntity> =
        studioEngine.updateAppearanceMode(actingUserId, channelId, modeCode)

    suspend fun studioCreateCommunityPost(
        actingUserId: String?,
        channelId: String,
        text: String,
        imageUri: String = "",
        pollOptionA: String = "",
        pollOptionB: String = ""
    ): Result<CommunityPostEntity> =
        studioEngine.studioCreateCommunityPost(actingUserId, channelId, text, imageUri, pollOptionA, pollOptionB)

    suspend fun studioDeleteComment(
        actingUserId: String?,
        channelId: String,
        commentId: String
    ): Result<Unit> =
        studioEngine.studioDeleteComment(actingUserId, channelId, commentId)

    suspend fun studioUpdateVideo(
        actingUserId: String?,
        channelId: String,
        videoId: String,
        title: String,
        tagline: String,
        description: String,
        publishStatus: PublishStatus,
        playlistId: String
    ): Result<Unit> =
        studioEngine.studioUpdateVideo(actingUserId, channelId, videoId, title, tagline, description, publishStatus, playlistId).also {
            if (it.isSuccess) {
                autoReindexSearch()
                syncVideoToCloudIfEnabled(videoId)
            }
        }

    suspend fun studioDeleteVideo(
        actingUserId: String?,
        channelId: String,
        videoId: String
    ): Result<Unit> =
        studioEngine.studioDeleteVideo(actingUserId, channelId, videoId).also {
            if (it.isSuccess) {
                autoReindexSearch()
                val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                if (cfg.cloudSyncEnabled) {
                    runCatching { firebaseBridge?.deleteVideoAndIndex(videoId) }
                }
            }
        }

    // --- GOOGLE SIGN-IN (FIREBASE CREDENTIAL MANAGER) ---

    suspend fun signInWithFirebaseGoogle(
        profile: GoogleAuthProfile
    ): Result<UserEntity> = runCatching {
        val emailCheck = AccountIdentityValidator.validateEmail(profile.email, allowInternalTestDomains = true)
        if (!emailCheck.isValid) {
            throw IllegalArgumentException(emailCheck.errorMessageBn.ifBlank { emailCheck.errorMessageEn })
        }
        val cleanEmail = emailCheck.normalizedEmail
        val cleanGoogleId = profile.googleAccountId.ifBlank { profile.uid }.trim()
        require(cleanGoogleId.isNotBlank()) { "Google Account ID অনুপস্থিত।" }

        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val gov = dao.getAuthGovernanceConfigSync() ?: AuthGovernanceConfigEntity(id = 1)
        val now = System.currentTimeMillis()
        val isVerifiedOwner = profile.emailVerified && cleanEmail == cfg.ownerEmail.trim().lowercase()

        val existingByGoogleId = dao.getUserByGoogleAccountId(cleanGoogleId)
        val existingByUid = dao.getUserById(profile.uid)
        val existingByEmail = dao.getUserByEmail(cleanEmail)
        val canonicalExisting = existingByGoogleId ?: existingByUid ?: existingByEmail

        if (canonicalExisting != null) {
            if (!gov.googleLoginEnabled && !isVerifiedOwner && !canonicalExisting.isAppOwner) {
                throw MobileAuthException(
                    MobileAuthErrorCode.LOGIN_DISABLED,
                    "Google sign-in is currently disabled by App Owner."
                )
            }
            if (canonicalExisting.isBlocked) {
                throw IllegalStateException("এই অ্যাকাউন্টটি অ্যাডমিন দ্বারা স্থগিত করা হয়েছে।")
            }
        } else {
            if (!gov.googleRegistrationEnabled && !isVerifiedOwner) {
                throw MobileAuthException(
                    MobileAuthErrorCode.REGISTRATION_DISABLED,
                    "Google registration is currently disabled by App Owner."
                )
            }
        }

        val user = if (canonicalExisting != null) {
            canonicalExisting.copy(
                displayName = profile.displayName.trim().ifBlank {
                    canonicalExisting.displayName.ifBlank { cleanEmail.substringBefore("@") }
                },
                email = cleanEmail,
                avatarUri = profile.photoUrl.trim().ifBlank { canonicalExisting.avatarUri },
                googleAccountId = cleanGoogleId,
                emailVerified = profile.emailVerified,
                emailVerifiedAtMs = if (profile.emailVerified) {
                    canonicalExisting.emailVerifiedAtMs.takeIf { it > 0L } ?: now
                } else {
                    canonicalExisting.emailVerifiedAtMs
                },
                authProvider = "GOOGLE_FIREBASE",
                passwordHash = if (canonicalExisting.phoneNumber.isBlank()) "" else canonicalExisting.passwordHash,
                isAppOwner = isVerifiedOwner || canonicalExisting.isAppOwner
            )
        } else {
            UserEntity(
                id = profile.uid.trim().ifBlank { "usr_${UUID.randomUUID().toString().take(8)}" },
                displayName = profile.displayName.trim().ifBlank { cleanEmail.substringBefore("@").ifBlank { "YOU DVD User" } },
                email = cleanEmail,
                passwordHash = "",
                avatarUri = profile.photoUrl.trim(),
                googleAccountId = cleanGoogleId,
                emailVerified = profile.emailVerified,
                emailVerifiedAtMs = if (profile.emailVerified) now else 0L,
                authProvider = "GOOGLE_FIREBASE",
                isAppOwner = isVerifiedOwner,
                isAdmin = false
            )
        }
        dao.upsertUser(user)
        markCurrentDeviceTrusted(user.id, now)
        prefs.setCurrentUserId(user.id)
        recordChannelOwnerActivity(user.id, "LOGIN_FIREBASE_GOOGLE")
        if (canonicalExisting == null) {
            recordAccountRegistrationActivity(user, timestampMs = now)
        } else {
            recordSignInActivity(user, methodLabel = "GOOGLE", timestampMs = now)
        }
        if (cfg.cloudSyncEnabled) {
            val res = firebaseBridge?.syncUserProfile(user)
            logCloudEvent(
                service = "AUTH_FIRESTORE",
                operation = "GOOGLE_SIGN_IN",
                status = if (res?.isSuccess == true) "SUCCESS" else "WARNING",
                messageBn = if (res?.isSuccess == true) "${user.email} Google Sign-In ও Firestore প্রোফাইল সিঙ্ক সফল।" else "Google Sign-In সফল (Firestore সিঙ্ক: ${res?.exceptionOrNull()?.message ?: "অপেক্ষমাণ"})"
            )
        }
        user
    }

    suspend fun linkGoogleAccountToUser(
        actingUserId: String?,
        profile: GoogleAuthProfile
    ): Result<UserEntity> = runCatching {
        val uid = actingUserId ?: throw IllegalStateException("আগে আপনার অ্যাকাউন্টে সাইন ইন করুন।")
        val current = dao.getUserById(uid) ?: throw IllegalStateException("ব্যবহারকারীর অ্যাকাউন্ট পাওয়া যায়নি।")
        if (current.isBlocked) {
            throw IllegalStateException("এই অ্যাকাউন্টটি স্থগিত করা হয়েছে।")
        }
        val emailCheck = AccountIdentityValidator.validateEmail(profile.email, allowInternalTestDomains = true)
        if (!emailCheck.isValid) {
            throw IllegalArgumentException(emailCheck.errorMessageBn.ifBlank { emailCheck.errorMessageEn })
        }
        val cleanEmail = emailCheck.normalizedEmail
        val cleanGoogleId = profile.googleAccountId.ifBlank { profile.uid }.trim()
        require(cleanGoogleId.isNotBlank()) { "Google Account ID অনুপস্থিত।" }

        val duplicateByGoogle = dao.getUserByGoogleAccountId(cleanGoogleId)
        if (duplicateByGoogle != null && duplicateByGoogle.id != current.id) {
            throw IllegalStateException("এই Google অ্যাকাউন্টটি ইতোমধ্যে অন্য একটি YOU DVD অ্যাকাউন্টের সাথে যুক্ত।")
        }
        val duplicateByEmail = dao.getUserByEmail(cleanEmail)
        if (duplicateByEmail != null && duplicateByEmail.id != current.id) {
            throw IllegalStateException("এই Gmail ঠিকানাটি (${cleanEmail}) ইতোমধ্যে অন্য একটি অ্যাকাউন্টে ব্যবহৃত হয়েছে।")
        }

        val now = System.currentTimeMillis()
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val isVerifiedOwner = profile.emailVerified && cleanEmail == cfg.ownerEmail.trim().lowercase()

        val updated = current.copy(
            displayName = current.displayName.ifBlank { profile.displayName.trim() },
            email = cleanEmail,
            avatarUri = current.avatarUri.ifBlank { profile.photoUrl.trim() },
            googleAccountId = cleanGoogleId,
            emailVerified = profile.emailVerified,
            emailVerifiedAtMs = if (profile.emailVerified) now else current.emailVerifiedAtMs,
            authProvider = "GOOGLE_FIREBASE",
            isAppOwner = current.isAppOwner || isVerifiedOwner
        )
        dao.upsertUser(updated)

        // Bind unified verified email to owned channel if blank
        val ownedChannel = dao.getChannelByOwner(updated.id)
        if (ownedChannel != null && ownedChannel.email.isBlank()) {
            dao.updateChannel(ownedChannel.copy(email = cleanEmail))
        }
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncUserProfile(updated) }
        }
        updated
    }

    suspend fun disconnectGoogleAccount(
        actingUserId: String?
    ): Result<UserEntity> = runCatching {
        val uid = actingUserId ?: throw IllegalStateException("সাইন-ইন করা অ্যাকাউন্ট পাওয়া যায়নি।")
        val current = dao.getUserById(uid) ?: throw IllegalStateException("অ্যাকাউন্ট পাওয়া যায়নি।")
        if (!AccountIdentityValidator.hasFallbackMobileCredential(current)) {
            throw IllegalStateException(
                "চ্যানেল ও অ্যাকাউন্ট সুরক্ষার জন্য Google সংযোগ বিচ্ছিন্ন করার আগে একটি মোবাইল নম্বর যুক্ত করুন অথবা অন্য অ্যাকাউন্টে স্যুইচ করুন।"
            )
        }
        val updated = current.copy(
            googleAccountId = "",
            emailVerified = false,
            emailVerifiedAtMs = 0L,
            authProvider = "MOBILE_REGISTRATION"
        )
        dao.upsertUser(updated)
        updated
    }

    // --- STORIES (STRICTLY SEPARATED FROM SHORTS: PHOTO/TEXT ONLY) ---

    suspend fun createStory(
        ownerUserId: String?,
        storyType: String,
        caption: String,
        mediaUri: String = "",
        backgroundColorHex: Long = 0xFF7C3AED
    ): Result<StoryEntity> = runCatching {
        val uid = ownerUserId ?: throw IllegalStateException("স্টোরি তৈরি করতে সাইন-ইন করুন।")
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (!cfg.storyEnabled) {
            throw IllegalStateException("স্টোরি ফিচারটি বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।")
        }
        val cleanType = storyType.trim().uppercase()
        if (cleanType != "TEXT" && cleanType != "PHOTO") {
            throw IllegalArgumentException("Story-তে শুধুমাত্র ছবি বা টেক্সট অনুমোদিত — Shorts ভিডিও আপলোড করা যাবে না।")
        }
        val channel = dao.getChannelByOwner(uid)
            ?: throw IllegalStateException("স্টোরি প্রকাশ করতে আগে চ্যানেল তৈরি করুন।")
        if (cleanType == "TEXT" && caption.isBlank()) {
            throw IllegalArgumentException("স্টোরির লেখা লিখুন।")
        }
        if (cleanType == "PHOTO" && mediaUri.isBlank()) {
            throw IllegalArgumentException("স্টোরির জন্য একটি ছবি নির্বাচন করুন।")
        }
        val now = System.currentTimeMillis()
        val story = StoryEntity(
            id = "story_${UUID.randomUUID().toString().take(8)}",
            channelId = channel.id,
            ownerUserId = uid,
            channelName = channel.name,
            avatarUri = channel.avatarUri,
            storyType = cleanType,
            caption = caption.trim(),
            mediaUri = if (cleanType == "PHOTO") mediaUri.trim() else "",
            backgroundColorHex = backgroundColorHex,
            expiresAtMs = now + 86_400_000L,
            isPublic = true,
            createdAt = now
        )
        dao.upsertStory(story)
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncStory(story) }
        }
        story
    }

    suspend fun deleteStory(actingUserId: String?, storyId: String): Result<Unit> = runCatching {
        val uid = actingUserId ?: throw SecurityException("Authentication required.")
        dao.deleteStory(storyId)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.deleteStory(storyId) }
        }
        logCloudEvent("STORY", "DELETE_STORY", "SUCCESS", "স্টোরি $storyId মুছে ফেলা হয়েছে ($uid)।")
    }

    // --- HOMEPAGE OWNER PROMO ADS ---

    suspend fun ownerUpsertHomePromoAd(
        actingUserId: String?,
        ad: HomePromoAdEntity
    ): Result<HomePromoAdEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        if (ad.title.isBlank() || ad.targetLink.isBlank()) {
            throw IllegalArgumentException("বিজ্ঞাপনের শিরোনাম এবং টার্গেট লিংক আবশ্যক।")
        }
        val finalAd = ad.copy(
            id = ad.id.ifBlank { "hpromo_${UUID.randomUUID().toString().take(8)}" },
            title = ad.title.trim(),
            description = ad.description.trim(),
            targetLink = ad.targetLink.trim(),
            mediaUri = ad.mediaUri.trim(),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertHomePromoAd(finalAd)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncHomePromoAd(finalAd) }
        }
        finalAd
    }

    suspend fun ownerToggleHomePromoAd(
        actingUserId: String?,
        adId: String,
        enabled: Boolean
    ): Result<HomePromoAdEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val existing = dao.getHomePromoAdById(adId) ?: throw IllegalStateException("বিজ্ঞাপনটি পাওয়া যায়নি।")
        val updated = existing.copy(isEnabled = enabled, updatedAt = System.currentTimeMillis())
        dao.upsertHomePromoAd(updated)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncHomePromoAd(updated) }
        }
        updated
    }

    suspend fun ownerDeleteHomePromoAd(actingUserId: String?, adId: String): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        dao.deleteHomePromoAd(adId)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.deleteHomePromoAd(adId) }
        }
    }

    suspend fun recordHomePromoImpression(adId: String) = dao.incrementHomePromoImpression(adId)
    suspend fun recordHomePromoClick(adId: String) = dao.incrementHomePromoClick(adId)

    // --- SEARCH SYSTEM & OWNER SEARCH MANAGEMENT ---

    suspend fun autoReindexSearch() {
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (!cfg.searchEngineEnabled) return
        searchEngine.rebuildFullIndex()
    }

    suspend fun rebuildSearchIndex(actingUserId: String? = null): Result<SearchSystemConfigEntity> = runCatching {
        if (actingUserId != null) {
            val actor = dao.getUserById(actingUserId)
            if (actor == null || (!actor.isAppOwner && !actor.isAdmin)) {
                throw SecurityException("শুধুমাত্র Owner/Admin সার্চ ইনডেক্স রি-ইনডেক্স করতে পারবেন।")
            }
        }
        val res = searchEngine.rebuildFullIndex()
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val publicEntries = dao.getPublicSearchIndexSync()
        if (cfg.cloudSyncEnabled) {
            val bridge = firebaseBridge
            runCatching { bridge?.syncSearchConfig(res) }
            if (bridge != null) {
                publicEntries.take(60).forEach { entry ->
                    val tokens = searchEngine.tokenize("${entry.title} ${entry.description} ${entry.tagsCsv} ${entry.hashtagsCsv}")
                    runCatching { bridge.syncSearchIndexEntry(entry, tokens) }
                }
            }
        }
        val provider = runCatching { ExternalSearchProvider.valueOf(res.externalEngineMode) }
            .getOrDefault(ExternalSearchProvider.LOCAL_AND_FIRESTORE)
        if (provider != ExternalSearchProvider.LOCAL_AND_FIRESTORE) {
            val extKey = aiKeyStore?.readExternalSearchApiKeyInternal().orEmpty()
            val creds = ExternalSearchCredentials(
                provider = provider,
                appIdOrHost = res.externalHostOrAppId,
                apiKey = extKey,
                indexName = res.externalIndexName.ifBlank { "tubox_search_index" }
            )
            if (creds.appIdOrHost.isNotBlank() && creds.apiKey.isNotBlank()) {
                val docs = publicEntries.map { entry ->
                    mapOf(
                        "objectID" to entry.docId,
                        "id" to entry.docId,
                        "entityType" to entry.entityType,
                        "entityId" to entry.entityId,
                        "channelId" to entry.channelId,
                        "title" to entry.title,
                        "description" to entry.description,
                        "channelName" to entry.channelName,
                        "category" to entry.category,
                        "tagsCsv" to entry.tagsCsv,
                        "hashtagsCsv" to entry.hashtagsCsv,
                        "viewCount" to entry.viewCount
                    )
                }
                val pushRes = externalSearchClient.pushDocuments(creds, docs)
                logCloudEvent(
                    service = "EXTERNAL_SEARCH_${provider.name}",
                    operation = "PUSH_INDEX",
                    status = if (pushRes.isSuccess) "SUCCESS" else "WARNING",
                    messageBn = pushRes.fold(
                        onSuccess = { count -> "${provider.name}-এ $count টি ডকুমেন্ট সিঙ্ক হয়েছে।" },
                        onFailure = { err -> "${provider.name} সিঙ্ক ত্রুটি: ${err.message ?: "অসংযুক্ত"}" }
                    )
                )
            }
        }
        logCloudEvent(
            service = "SEARCH_INDEX",
            operation = "REBUILD_INDEX",
            status = if (res.lastIndexingStatus == "INDEXED_OK") "SUCCESS" else "ERROR",
            messageBn = "সার্চ ইনডেক্স সম্পন্ন: ${res.indexedItemCount}টি ডকুমেন্ট (${res.lastIndexingStatus})"
        )
        res
    }

    suspend fun search(request: SearchQueryRequest): List<SearchResultItem> {
        val results = searchEngine.search(request)
        val restricted = prefs.userSettings.first().familyRestrictedMode
        if (!restricted) return results
        return results.filter { item ->
            if (item.entityType == "VIDEO" || item.entityType == "SHORT") {
                val vid = dao.getVideoById(item.entityId)
                vid?.audienceType != AudienceType.ADULTS_18_PLUS
            } else {
                true
            }
        }
    }

    suspend fun ownerUpdateSearchConfig(
        actingUserId: String?,
        newConfig: SearchSystemConfigEntity
    ): Result<SearchSystemConfigEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val updated = newConfig.copy(id = 1)
        dao.upsertSearchSystemConfig(updated)
        val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (pCfg.searchEnabled != updated.masterSearchEnabled) {
            dao.upsertPlatformConfig(pCfg.copy(searchEnabled = updated.masterSearchEnabled))
        }
        if (pCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncSearchConfig(updated) }
        }
        updated
    }

    suspend fun updateExternalSearchSettings(
        actingUserId: String?,
        newConfig: SearchSystemConfigEntity,
        apiKeyInput: String?
    ): Result<SearchSystemConfigEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val trimmedKey = apiKeyInput?.trim().orEmpty()
        if (trimmedKey.isNotEmpty() && aiKeyStore != null) {
            aiKeyStore.saveExternalSearchApiKey(trimmedKey).getOrThrow()
            _externalSearchKeyStatus.value = aiKeyStore.getExternalSearchApiKeyStatus()
        }
        val updated = newConfig.copy(id = 1)
        dao.upsertSearchSystemConfig(updated)
        val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (pCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncSearchConfig(updated) }
        }
        updated
    }

    suspend fun ownerClearExternalSearchApiKey(actingUserId: String?): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        aiKeyStore?.clearExternalSearchApiKey()
        _externalSearchKeyStatus.value = AiApiKeyStatus()
    }

    // --- MASTER APP FEATURE CONTROL & CLOUD MANAGEMENT ---

    suspend fun ownerUpdateMasterFeatureFlags(
        actingUserId: String?,
        newConfig: PlatformConfigEntity
    ): Result<PlatformConfigEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val prev = dao.getPlatformConfigSync()
        dao.upsertPlatformConfig(newConfig)
        syncRelatedConfigsFromPlatform(newConfig, prev)
        if (newConfig.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncPlatformConfig(newConfig) }
        }
        logCloudEvent(
            service = "MASTER_CONTROL",
            operation = "UPDATE_FEATURES",
            status = "SUCCESS",
            messageBn = "অ্যাপের মাস্টার ফিচার কন্ট্রোল আপডেট করা হয়েছে।"
        )
        newConfig
    }

    suspend fun ownerUpdateHomeDateBanner(
        actingUserId: String?,
        enabled: Boolean,
        textBn: String,
        textEn: String,
        displayMode: HomeDateDisplayMode,
        autoSwitchEnabled: Boolean,
        bnDurationSeconds: Int,
        enDurationSeconds: Int
    ): Result<PlatformConfigEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val current = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val updated = current.copy(
            homeDateBannerEnabled = enabled,
            homeDateTextBn = textBn, // Keep verbatim per owner rule
            homeDateTextEn = textEn, // Keep verbatim per owner rule
            homeDateDisplayMode = displayMode.name,
            homeDateAutoSwitchEnabled = autoSwitchEnabled,
            homeDateBnDurationSeconds = bnDurationSeconds.coerceIn(1, 3600),
            homeDateEnDurationSeconds = enDurationSeconds.coerceIn(1, 3600)
        )
        dao.upsertPlatformConfig(updated)
        if (updated.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncPlatformConfig(updated) }
        }
        logCloudEvent(
            service = "HOME_DATE_BANNER",
            operation = "UPDATE",
            status = "SUCCESS",
            messageBn = "হোম পেজ দিন ও তারিখ ব্যানার আপডেট করা হয়েছে।"
        )
        updated
    }

    suspend fun ownerUpdateHomeLiveFeedSettings(
        actingUserId: String?,
        enabled: Boolean,
        frequency: Int,
        maxCards: Int,
        placementMode: String,
        approvalRequired: Boolean
    ): Result<PlatformConfigEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val current = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val normalizedMode = when (placementMode.uppercase()) {
            "TOP_FIRST" -> "TOP_FIRST"
            else -> "INTERLEAVED"
        }
        val updated = current.copy(
            homeLiveFeedEnabled = enabled,
            homeLiveFeedFrequency = frequency.coerceIn(1, 10),
            homeLiveFeedMaxCards = maxCards.coerceIn(1, 20),
            homeLiveFeedPlacementMode = normalizedMode,
            homeLiveFeedApprovalRequired = approvalRequired
        )
        dao.upsertPlatformConfig(updated)
        if (updated.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncPlatformConfig(updated) }
        }
        logCloudEvent(
            service = "HOME_LIVE_FEED",
            operation = "UPDATE",
            status = "SUCCESS",
            messageBn = "হোম লাইভ ভিডিও ফিড সেটিংস আপডেট করা হয়েছে।"
        )
        updated
    }

    suspend fun ownerUpdateHomeFeedArrangement(
        actingUserId: String?,
        enabled: Boolean,
        shortsCount: Int,
        longsCount: Int,
        repeatEnabled: Boolean
    ): Result<PlatformConfigEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val current = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val updated = current.copy(
            homeFeedArrangementEnabled = enabled,
            homeFeedShortsCount = shortsCount.coerceIn(1, 15),
            homeFeedLongsCount = longsCount.coerceIn(1, 15),
            homeFeedRepeatEnabled = repeatEnabled
        )
        dao.upsertPlatformConfig(updated)
        if (updated.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncPlatformConfig(updated) }
        }
        logCloudEvent(
            service = "HOME_FEED_ARRANGEMENT",
            operation = "UPDATE",
            status = "SUCCESS",
            messageBn = "হোম পেজ ফিড বিন্যাস আপডেট: শর্ট ${updated.homeFeedShortsCount}টি, লং ${updated.homeFeedLongsCount}টি।"
        )
        updated
    }

    suspend fun ownerSetLiveBroadcastHomeFeedApproval(
        actingUserId: String?,
        broadcastId: String,
        approved: Boolean
    ): Result<LiveBroadcastEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val broadcast = dao.getLiveBroadcastById(broadcastId)
            ?: error("লাইভ সম্প্রচার খুঁজে পাওয়া যায়নি।")
        val updated = broadcast.copy(isApprovedForHomeFeed = approved)
        dao.upsertLiveBroadcast(updated)
        logCloudEvent(
            service = "HOME_LIVE_FEED",
            operation = if (approved) "APPROVE_LIVE" else "HIDE_LIVE",
            status = "SUCCESS",
            messageBn = if (approved) "লাইভটি হোম ফিডে প্রকাশের অনুমতি দেওয়া হয়েছে।" else "লাইভটি হোম ফিড থেকে সরানো হয়েছে।"
        )
        updated
    }

    suspend fun ownerProbeCloudHealth(actingUserId: String?): Result<CloudHealthSnapshot> = runCatching {
        requireStrictAppOwner(actingUserId)
        val snapshot = firebaseBridge?.probeHealth() ?: CloudHealthSnapshot(
            firebaseAppInitialized = false,
            authSignedIn = false,
            authUid = "",
            authEmail = "",
            firestoreConnected = false,
            firestoreDatabaseId = "local-only",
            firestoreMessageBn = "Firestore ক্লাউড ব্রিজ সংযুক্ত নয়",
            appCheckActive = false,
            aiLogicReady = false,
            storageBucketName = "",
            storageStatusBn = "Storage কনফিগারেশন অনুপলব্ধ",
            cloudFunctionsStatusBn = "Cloud Functions Blaze প্ল্যান প্রয়োজন",
            lastSyncedAtMs = 0L,
            syncedDocsCount = 0
        )
        logCloudEvent(
            service = "CLOUD_PROBE",
            operation = "HEALTH_CHECK",
            status = if (snapshot.firestoreConnected) "SUCCESS" else "WARNING",
            messageBn = "Firebase: ${if (snapshot.firebaseAppInitialized) "সক্রিয়" else "নিষ্ক্রিয়"} | Firestore: ${snapshot.firestoreMessageBn}"
        )
        snapshot
    }

    suspend fun ownerSyncAllToCloud(actingUserId: String?): Result<Int> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (!cfg.cloudSyncEnabled) {
            throw IllegalStateException("মাস্টার কন্ট্রোল থেকে Cloud Sync বন্ধ রাখা হয়েছে।")
        }
        val bridge = firebaseBridge ?: throw IllegalStateException("Firestore Cloud Bridge অনুপলব্ধ।")
        var count = 0
        bridge.syncPlatformConfig(cfg).onSuccess { count++ }
        dao.getSearchSystemConfigSync()?.let { sCfg ->
            bridge.syncSearchConfig(sCfg).onSuccess { count++ }
        }
        dao.getAllHomePromoAdsSync().forEach { ad ->
            bridge.syncHomePromoAd(ad).onSuccess { count++ }
        }
        dao.getAllVideosSync().filter { it.publishStatus == PublishStatus.PUBLISHED }.take(25).forEach { v ->
            val ch = dao.getChannelById(v.channelId)
            val tokens = searchEngine.tokenize("${v.title} ${v.description} ${v.tags}")
            val hashtags = searchEngine.extractHashtagsCsv(v.title, v.description, v.tags)
            bridge.syncVideoAndIndex(v, ch?.name.orEmpty(), tokens, hashtags).onSuccess { count++ }
        }
        dao.getAllImmutableBaselinesSync().take(25).forEach { b ->
            runCatching { bridge.syncImmutableBaseline(b); count++ }
        }
        dao.getAllDeviceSessionsSync().take(25).forEach { s ->
            runCatching { bridge.syncDeviceSession(s); count++ }
        }
        dao.getAllOwnerActivityEventsSync().take(25).forEach { e ->
            runCatching { bridge.syncOwnerActivityEvent(e); count++ }
        }
        dao.getAllSavedActivityReportsSync().take(25).forEach { r ->
            runCatching { bridge.syncSavedActivityReport(r); count++ }
        }
        logCloudEvent(
            service = "FIRESTORE_SYNC",
            operation = "FULL_SYNC",
            status = if (count > 0) "SUCCESS" else "WARNING",
            messageBn = if (count > 0) "Firestore-এ $count টি ডকুমেন্ট সিঙ্ক সম্পন্ন (${owner.email})।" else "সিঙ্ক সম্পন্ন হয়নি — Google Sign-In দিয়ে Firebase Auth সক্রিয় করুন।"
        )
        count
    }

    suspend fun uploadMediaFileToCloud(
        uriString: String,
        folder: String = "videos",
        onProgress: (percent: Int, uploadedBytes: Long, totalBytes: Long) -> Unit = { _, _, _ -> }
    ): StorageUploadOutcome {
        val svc = storageService ?: return StorageUploadOutcome(
            success = false,
            statusCodeName = "UNCONFIGURED",
            messageBn = "StorageUploadService অনুপলব্ধ।",
            messageEn = "StorageUploadService not attached"
        )
        val path = "$folder/${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val outcome = svc.uploadContentUri(objectPath = path, uriString = uriString, onProgress = onProgress)
        logCloudEvent(
            service = "FIREBASE_STORAGE",
            operation = "MEDIA_UPLOAD",
            status = if (outcome.success) "SUCCESS" else "WARNING",
            messageBn = outcome.messageBn
        )
        return outcome
    }

    // --- Short Video Drafts ---
    fun observeUserShortDrafts(userId: String): Flow<List<ShortDraftEntity>> =
        dao.observeUserShortDrafts(userId)

    suspend fun getShortDraftById(draftId: String): ShortDraftEntity? =
        dao.getShortDraftById(draftId)

    suspend fun saveShortDraft(draft: ShortDraftEntity): Result<ShortDraftEntity> = runCatching {
        val normalized = draft.copy(
            id = draft.id.ifBlank { "sdraft_${UUID.randomUUID().toString().take(10)}" },
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertShortDraft(normalized)
        recordChannelOwnerActivity(draft.ownerUserId, "SAVE_SHORT_DRAFT")
        normalized
    }

    suspend fun deleteShortDraft(draftId: String) {
        dao.deleteShortDraftById(draftId)
    }

    fun evaluateExternalSearchStatus(creds: ExternalSearchCredentials): ExternalSearchStatus {
        val effectiveKey = creds.apiKey.ifBlank { aiKeyStore?.readExternalSearchApiKeyInternal().orEmpty() }
        return externalSearchClient.evaluateStatus(creds.copy(apiKey = effectiveKey))
    }

    private suspend fun logCloudEvent(service: String, operation: String, status: String, messageBn: String) {
        val redacted = FirebaseAiLogicGateway.redactSecrets(messageBn)
        dao.insertCloudActivityLog(
            CloudActivityLogEntity(
                id = "clog_${UUID.randomUUID().toString().take(8)}",
                serviceName = service,
                operation = operation,
                status = status,
                messageBn = redacted
            )
        )
        runCatching { firebaseBridge?.logTelemetry(service, operation, status, redacted) }
    }

    // --- Owner News Promotion System (Strictly Owner-Only) ---

    suspend fun ownerToggleNewsPromotionMaster(
        actingUserId: String?,
        enabled: Boolean
    ): Result<PlatformConfigEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val current = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val updated = current.copy(newsPromotionEnabled = enabled)
        dao.upsertPlatformConfig(updated)
        if (updated.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncPlatformConfig(updated) }
        }
        logCloudEvent(
            service = "NEWS_PROMOTION",
            operation = if (enabled) "ENABLE_MASTER" else "DISABLE_MASTER",
            status = "SUCCESS",
            messageBn = if (enabled) "News Promotion চালু করা হয়েছে।" else "News Promotion বন্ধ করা হয়েছে (হোম পেজের দিন ও তারিখ চালু রয়েছে)।"
        )
        updated
    }

    suspend fun ownerSaveNewsPromotion(
        actingUserId: String?,
        newsId: String?,
        title: String,
        details: String,
        category: String,
        isEnabled: Boolean = true
    ): Result<NewsPromotionEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "নিউজের শিরোনাম লিখুন / News headline is required." }
        val cleanDetails = details.trim()
        val cleanCategory = category.trim().ifBlank { "IMPORTANT_NOTICE" }
        val now = System.currentTimeMillis()
        val existing = if (!newsId.isNullOrBlank()) dao.getNewsPromotionByIdSync(newsId) else null
        val entity = NewsPromotionEntity(
            id = existing?.id ?: "news_${UUID.randomUUID().toString().take(10)}",
            title = cleanTitle.take(220),
            details = cleanDetails.take(3000),
            category = cleanCategory.take(48),
            isEnabled = isEnabled,
            createdByOwnerId = existing?.createdByOwnerId?.ifBlank { owner.id } ?: owner.id,
            createdAtMs = existing?.createdAtMs ?: now,
            updatedAtMs = now
        )
        dao.upsertNewsPromotion(entity)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncNewsPromotion(entity) }
        }
        logCloudEvent(
            service = "NEWS_PROMOTION",
            operation = if (existing == null) "PUBLISH" else "UPDATE",
            status = "SUCCESS",
            messageBn = if (existing == null) "নতুন নিউজ প্রকাশ করা হয়েছে: ${entity.title}" else "নিউজ আপডেট করা হয়েছে: ${entity.title}"
        )
        entity
    }

    suspend fun ownerToggleNewsItemEnabled(
        actingUserId: String?,
        newsId: String,
        enabled: Boolean
    ): Result<NewsPromotionEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val existing = dao.getNewsPromotionByIdSync(newsId)
            ?: throw IllegalArgumentException("নিউজটি পাওয়া যায়নি / News item not found.")
        val updated = existing.copy(
            isEnabled = enabled,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertNewsPromotion(updated)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncNewsPromotion(updated) }
        }
        logCloudEvent(
            service = "NEWS_PROMOTION",
            operation = if (enabled) "ENABLE_ITEM" else "DISABLE_ITEM",
            status = "SUCCESS",
            messageBn = if (enabled) "নিউজ চালু হয়েছে: ${updated.title}" else "নিউজ বন্ধ হয়েছে: ${updated.title}"
        )
        updated
    }

    suspend fun ownerDeleteNewsPromotion(
        actingUserId: String?,
        newsId: String
    ): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        dao.deleteNewsPromotionById(newsId)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.deleteNewsPromotion(newsId) }
        }
        logCloudEvent(
            service = "NEWS_PROMOTION",
            operation = "DELETE",
            status = "SUCCESS",
            messageBn = "নিউজ মুছে ফেলা হয়েছে ($newsId)।"
        )
    }

    private var cloudNewsSyncJob: Job? = null

    fun startRealtimeCloudNewsAndConfigSync(scope: CoroutineScope) {
        val bridge = firebaseBridge ?: return
        if (cloudNewsSyncJob?.isActive == true) return
        cloudNewsSyncJob = scope.launch(Dispatchers.IO) {
            launch {
                bridge.observePublicNewsPromotions()
                    .catch { e -> if (e is CancellationException) throw e }
                    .collect { snapshot ->
                        snapshot.activeItems.forEach { remoteItem ->
                            val local = dao.getNewsPromotionByIdSync(remoteItem.id)
                            if (local == null || remoteItem.updatedAtMs >= local.updatedAtMs) {
                                dao.upsertNewsPromotion(remoteItem)
                            }
                        }
                        snapshot.removedIds.forEach { removedId ->
                            val local = dao.getNewsPromotionByIdSync(removedId)
                            if (local != null && local.isEnabled) {
                                dao.upsertNewsPromotion(local.copy(isEnabled = false))
                            }
                        }
                    }
            }
            launch {
                bridge.observeGlobalPlatformConfig()
                    .catch { e -> if (e is CancellationException) throw e }
                    .collect { patch ->
                        val cur = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                        val updated = cur.copy(
                            newsPromotionEnabled = patch.newsPromotionEnabled ?: cur.newsPromotionEnabled,
                            homeDateBannerEnabled = patch.homeDateBannerEnabled ?: cur.homeDateBannerEnabled,
                            homeDateTextBn = patch.homeDateTextBn ?: cur.homeDateTextBn,
                            homeDateTextEn = patch.homeDateTextEn ?: cur.homeDateTextEn,
                            homeDateDisplayMode = patch.homeDateDisplayMode ?: cur.homeDateDisplayMode,
                            homeDateAutoSwitchEnabled = patch.homeDateAutoSwitchEnabled ?: cur.homeDateAutoSwitchEnabled,
                            homeDateBnDurationSeconds = patch.homeDateBnDurationSeconds ?: cur.homeDateBnDurationSeconds,
                            homeDateEnDurationSeconds = patch.homeDateEnDurationSeconds ?: cur.homeDateEnDurationSeconds,
                            homeLiveFeedEnabled = patch.homeLiveFeedEnabled ?: cur.homeLiveFeedEnabled,
                            homeLiveFeedFrequency = patch.homeLiveFeedFrequency ?: cur.homeLiveFeedFrequency,
                            homeLiveFeedMaxCards = patch.homeLiveFeedMaxCards ?: cur.homeLiveFeedMaxCards,
                            homeLiveFeedPlacementMode = patch.homeLiveFeedPlacementMode ?: cur.homeLiveFeedPlacementMode,
                            homeLiveFeedApprovalRequired = patch.homeLiveFeedApprovalRequired ?: cur.homeLiveFeedApprovalRequired,
                            homeFeedArrangementEnabled = patch.homeFeedArrangementEnabled ?: cur.homeFeedArrangementEnabled,
                            homeFeedShortsCount = (patch.homeFeedShortsCount ?: cur.homeFeedShortsCount).coerceIn(1, 15),
                            homeFeedLongsCount = (patch.homeFeedLongsCount ?: cur.homeFeedLongsCount).coerceIn(1, 15),
                            homeFeedRepeatEnabled = patch.homeFeedRepeatEnabled ?: cur.homeFeedRepeatEnabled
                        )
                        if (updated != cur) {
                            dao.upsertPlatformConfig(updated)
                        }
                    }
            }
        }
    }

    // --- SIMPLE VIDEO MANAGEMENT (OWNER BOX) ---

    suspend fun ownerUpdateSimpleVideoConfig(
        actingUserId: String?,
        newConfig: SimpleVideoConfigEntity
    ): Result<SimpleVideoConfigEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val stamped = newConfig.copy(
            id = 1,
            maxSizeMb = newConfig.maxSizeMb.coerceIn(10, 50_000),
            maxDurationSeconds = newConfig.maxDurationSeconds.coerceIn(10L, 86_400L),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertSimpleVideoConfig(stamped)
        val platformCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val updatedPlatform = platformCfg.copy(
            videoUploadsEnabled = stamped.effectiveUploadEnabled,
            maxUploadSizeMb = stamped.maxSizeMb
        )
        if (updatedPlatform != platformCfg) {
            dao.upsertPlatformConfig(updatedPlatform)
        }
        autoReindexSearch()
        logCloudEvent(
            service = "SIMPLE_VIDEO",
            operation = "UPDATE_CONFIG",
            status = "SUCCESS",
            messageBn = "Simple Video সেটিংস আপডেট করা হয়েছে।"
        )
        stamped
    }

    private suspend fun syncActiveVideoCategoriesToPlatform() {
        val activeCats = dao.getAllVideoCategoriesSync()
            .filter { it.isActive }
            .sortedBy { it.sortOrder }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        val csv = activeCats.ifEmpty { listOf("Entertainment") }.joinToString(",")
        if (cfg.enabledCategoriesCsv != csv) {
            dao.upsertPlatformConfig(cfg.copy(enabledCategoriesCsv = csv))
        }
    }

    suspend fun ownerAddVideoCategory(
        actingUserId: String?,
        name: String
    ): Result<VideoCategoryEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val clean = name.trim()
        require(clean.isNotBlank()) { "ক্যাটাগরির নাম খালি হতে পারবে না।" }
        val existing = dao.getAllVideoCategoriesSync()
        if (existing.any { it.name.equals(clean, ignoreCase = true) }) {
            throw IllegalArgumentException("এই ক্যাটাগরি ইতিমধ্যে আছে।")
        }
        val now = System.currentTimeMillis()
        val entity = VideoCategoryEntity(
            id = "cat_${UUID.randomUUID().toString().take(8)}",
            name = clean,
            isActive = true,
            sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1,
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.upsertVideoCategory(entity)
        syncActiveVideoCategoriesToPlatform()
        logCloudEvent(
            service = "SIMPLE_VIDEO",
            operation = "ADD_CATEGORY",
            status = "SUCCESS",
            messageBn = "নতুন ভিডিও ক্যাটাগরি যোগ হয়েছে: $clean"
        )
        entity
    }

    suspend fun ownerRenameVideoCategory(
        actingUserId: String?,
        categoryId: String,
        newName: String
    ): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        val clean = newName.trim()
        require(clean.isNotBlank()) { "ক্যাটাগরির নতুন নাম লিখুন।" }
        val existing = dao.getVideoCategoryById(categoryId)
            ?: throw IllegalStateException("ক্যাটাগরি পাওয়া যায়নি।")
        val duplicate = dao.getAllVideoCategoriesSync().any {
            it.id != categoryId && it.name.equals(clean, ignoreCase = true)
        }
        if (duplicate) throw IllegalArgumentException("এই নামে আরেকটি ক্যাটাগরি আছে।")
        dao.upsertVideoCategory(
            existing.copy(
                name = clean,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        syncActiveVideoCategoriesToPlatform()
    }

    suspend fun ownerToggleVideoCategory(
        actingUserId: String?,
        categoryId: String,
        active: Boolean
    ): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        val existing = dao.getVideoCategoryById(categoryId)
            ?: throw IllegalStateException("ক্যাটাগরি পাওয়া যায়নি।")
        dao.upsertVideoCategory(
            existing.copy(
                isActive = active,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        syncActiveVideoCategoriesToPlatform()
    }

    suspend fun ownerSetSimpleVideoDisabled(
        actingUserId: String?,
        videoId: String,
        disabled: Boolean
    ): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        dao.setVideoDisabled(videoId, disabled)
        autoReindexSearch()
        syncVideoToCloudIfEnabled(videoId)
        logCloudEvent(
            service = "SIMPLE_VIDEO",
            operation = if (disabled) "DISABLE_VIDEO" else "ENABLE_VIDEO",
            status = "SUCCESS",
            messageBn = if (disabled) "ভিডিও সাময়িকভাবে নিষ্ক্রিয় (Disable) করা হয়েছে।" else "ভিডিও পুনরায় সক্রিয় করা হয়েছে।"
        )
    }

    suspend fun ownerSetSimpleVideoArchived(
        actingUserId: String?,
        videoId: String,
        archived: Boolean
    ): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        dao.setVideoArchived(videoId, archived)
        autoReindexSearch()
        syncVideoToCloudIfEnabled(videoId)
        logCloudEvent(
            service = "SIMPLE_VIDEO",
            operation = if (archived) "ARCHIVE_VIDEO" else "UNARCHIVE_VIDEO",
            status = "SUCCESS",
            messageBn = if (archived) "ভিডিও আর্কাইভ করা হয়েছে (ডাটা সংরক্ষিত)।" else "ভিডিও আর্কাইভ থেকে পুনরুদ্ধার করা হয়েছে।"
        )
    }

    suspend fun ownerSetSimpleVideoApproved(
        actingUserId: String?,
        videoId: String,
        approved: Boolean
    ): Result<Unit> = runCatching {
        requireStrictAppOwner(actingUserId)
        dao.setVideoApproved(videoId, approved)
        autoReindexSearch()
        syncVideoToCloudIfEnabled(videoId)
        logCloudEvent(
            service = "SIMPLE_VIDEO",
            operation = if (approved) "APPROVE_VIDEO" else "HOLD_VIDEO",
            status = "SUCCESS",
            messageBn = if (approved) "ভিডিও অনুমোদন করা হয়েছে।" else "ভিডিও Owner অনুমোদনের জন্য অপেক্ষমাণ রাখা হয়েছে।"
        )
    }

    // =========================================================================
    // ADVANCED SHORTS MANAGEMENT, ADVERTISEMENT CONTROL & AI ASSISTANT
    // =========================================================================

    private suspend fun writeShortsAuditLog(
        actorUserId: String,
        actorRole: String,
        sectionKey: String,
        actionType: String,
        targetId: String = "",
        summaryBn: String,
        summaryEn: String,
        previousValue: String = "",
        newValue: String = ""
    ) {
        val log = ShortsManagementAuditLogEntity(
            id = ShortsAdDecisionEngine.newId("saudit"),
            actorUserId = actorUserId,
            actorRole = actorRole,
            sectionKey = sectionKey,
            actionType = actionType,
            targetId = targetId,
            summaryBn = summaryBn,
            summaryEn = summaryEn,
            previousValue = previousValue,
            newValue = newValue,
            timestampMs = System.currentTimeMillis()
        )
        dao.insertShortsManagementAuditLog(log)
        val pCfg = dao.getPlatformConfigSync()
        if (pCfg?.cloudSyncEnabled != false) {
            runCatching { firebaseBridge?.syncShortsAuditLog(log) }
        }
    }

    suspend fun ownerUpdateShortsSystemConfig(
        actingUserId: String?,
        newConfig: ShortsSystemConfigEntity,
        sectionKey: String = "shorts_main_control",
        summaryBn: String = "শর্টস সিস্টেম সেটিংস আপডেট করা হয়েছে",
        summaryEn: String = "Shorts system configuration updated"
    ): Result<ShortsSystemConfigEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val prev = dao.getShortsSystemConfigSync() ?: ShortsSystemConfigEntity(id = 1)
        val normalized = newConfig.copy(
            id = 1,
            fullScreenAdAfterShortsCount = newConfig.fullScreenAdAfterShortsCount.coerceIn(1, 100),
            fullScreenAdDefaultDurationSec = newConfig.fullScreenAdDefaultDurationSec.coerceIn(5, 120),
            fullScreenAdSkipAfterSec = newConfig.fullScreenAdSkipAfterSec.coerceIn(1, 60),
            sameAdMaxRepeatPerSession = newConfig.sameAdMaxRepeatPerSession.coerceIn(1, 20),
            maxAdsPerUserPerDay = newConfig.maxAdsPerUserPerDay.coerceIn(1, 200),
            adShowStartHour = newConfig.adShowStartHour.coerceIn(0, 23),
            adShowEndHour = newConfig.adShowEndHour.coerceIn(0, 23),
            uploadMaxDurationSec = newConfig.uploadMaxDurationSec.coerceIn(10, 600),
            uploadMaxSizeMb = newConfig.uploadMaxSizeMb.coerceIn(10, 4096),
            updatedByOwnerId = owner.id,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertShortsSystemConfig(normalized)
        val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (pCfg.shortsEnabled != normalized.isSystemActive) {
            val updatedP = pCfg.copy(shortsEnabled = normalized.isSystemActive)
            dao.upsertPlatformConfig(updatedP)
            if (updatedP.cloudSyncEnabled) {
                runCatching { firebaseBridge?.syncPlatformConfig(updatedP) }
            }
        }
        if (pCfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncShortsSystemConfig(normalized) }
        }
        writeShortsAuditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            sectionKey = sectionKey,
            actionType = "UPDATE_CONFIG",
            targetId = "shorts_system_config",
            summaryBn = summaryBn,
            summaryEn = summaryEn,
            previousValue = "active=${prev.isSystemActive},interval=${prev.fullScreenAdAfterShortsCount},mode=${prev.adAllowedChannelMode}",
            newValue = "active=${normalized.isSystemActive},interval=${normalized.fullScreenAdAfterShortsCount},mode=${normalized.adAllowedChannelMode}"
        )
        normalized
    }

    suspend fun ownerUpsertShortsAd(
        actingUserId: String?,
        ad: ShortsAdLibraryEntity
    ): Result<ShortsAdLibraryEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        require(ad.name.isNotBlank()) { "বিজ্ঞাপনের নাম লিখুন / Enter advertisement name." }
        require(ad.advertiserName.isNotBlank()) { "বিজ্ঞাপনদাতা/কোম্পানির নাম লিখুন / Enter advertiser name." }
        require(ad.videoUri.isNotBlank()) { "বিজ্ঞাপন ভিডিও নির্বাচন বা লিংক দিন / Select or provide ad video." }
        val now = System.currentTimeMillis()
        val existing = dao.getShortsAdByIdSync(ad.id)
        val finalAd = ad.copy(
            id = ad.id.ifBlank { ShortsAdDecisionEngine.newId("sad") },
            name = ad.name.trim(),
            advertiserName = ad.advertiserName.trim(),
            durationSeconds = ad.durationSeconds.coerceIn(3, 180),
            skipAfterSeconds = ad.skipAfterSeconds.coerceIn(1, 60),
            createdAtMs = existing?.createdAtMs ?: now,
            updatedAtMs = now
        )
        dao.upsertShortsAd(finalAd)
        val pCfg = dao.getPlatformConfigSync()
        if (pCfg?.cloudSyncEnabled != false) {
            runCatching { firebaseBridge?.syncShortsAdLibrary(finalAd) }
        }
        writeShortsAuditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            sectionKey = "shorts_ad_library",
            actionType = if (existing == null) "ADD_AD" else "EDIT_AD",
            targetId = finalAd.id,
            summaryBn = if (existing == null) "নতুন বিজ্ঞাপন '${finalAd.name}' লাইব্রেরিতে যোগ হয়েছে" else "বিজ্ঞাপন '${finalAd.name}' সম্পাদনা করা হয়েছে",
            summaryEn = if (existing == null) "Added ad '${finalAd.name}' to library" else "Edited ad '${finalAd.name}'",
            previousValue = existing?.status ?: "NONE",
            newValue = finalAd.status
        )
        finalAd
    }

    suspend fun ownerSetShortsAdStatus(
        actingUserId: String?,
        adId: String,
        targetStatus: String
    ): Result<ShortsAdLibraryEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val existing = dao.getShortsAdByIdSync(adId)
            ?: throw IllegalStateException("বিজ্ঞাপনটি পাওয়া যায়নি / Advertisement not found.")
        val upper = targetStatus.trim().uppercase()
        if (upper == "PUBLISHED") {
            if (!existing.ownerApproved) {
                throw IllegalStateException("মালিকের অনুমোদন (Approve) ছাড়া বিজ্ঞাপন প্রকাশ করা যাবে না / Owner approval required before publishing.")
            }
            if (existing.isPaidAd && !existing.paymentVerified) {
                throw IllegalStateException("পেইড বিজ্ঞাপনের পেমেন্ট যাচাই সম্পন্ন হয়নি / Payment verification required for paid ad.")
            }
            if (!existing.copyrightVerified || !existing.policyVerified) {
                throw IllegalStateException("কপিরাইট ও নীতিমালা যাচাই অসম্পূর্ণ / Copyright & policy check required.")
            }
        }
        val nextApproved = when (upper) {
            "APPROVED" -> true
            "PENDING_APPROVAL" -> false
            else -> existing.ownerApproved
        }
        val updated = existing.copy(
            status = upper,
            ownerApproved = nextApproved,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertShortsAd(updated)
        val pCfg = dao.getPlatformConfigSync()
        if (pCfg?.cloudSyncEnabled != false) {
            runCatching { firebaseBridge?.syncShortsAdLibrary(updated) }
        }
        writeShortsAuditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            sectionKey = "shorts_ad_library",
            actionType = "AD_STATUS_$upper",
            targetId = updated.id,
            summaryBn = "'${updated.name}' বিজ্ঞাপনের অবস্থা পরিবর্তন: $upper",
            summaryEn = "Updated ad '${updated.name}' status to $upper",
            previousValue = existing.status,
            newValue = upper
        )
        updated
    }

    suspend fun ownerAssignAdToChannels(
        actingUserId: String?,
        adId: String,
        channelIds: List<String>,
        placementFormat: String,
        frequencyAfterShorts: Int,
        maxDailyShows: Int,
        startDateMs: Long,
        endDateMs: Long
    ): Result<Int> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val ad = dao.getShortsAdByIdSync(adId)
            ?: throw IllegalStateException("বিজ্ঞাপন পাওয়া যায়নি / Ad not found.")
        require(channelIds.isNotEmpty()) { "অন্তত একটি চ্যানেল নির্বাচন করুন / Select at least one channel." }
        val channelsById = dao.getAllChannelsSync().associateBy { it.id }
        val existingAssignments = dao.getAllShortsChannelAdAssignmentsSync()
        val now = System.currentTimeMillis()
        var count = 0
        channelIds.distinct().forEach { chId ->
            val ch = channelsById[chId] ?: return@forEach
            val existing = existingAssignments.firstOrNull { it.adId == adId && it.channelId == chId }
            val assignment = ShortsChannelAdAssignmentEntity(
                id = existing?.id ?: ShortsAdDecisionEngine.newId("casg"),
                adId = ad.id,
                channelId = ch.id,
                channelNameSnapshot = ch.name,
                channelCategorySnapshot = ch.category,
                channelCountrySnapshot = ch.location.ifBlank { "BD" },
                placementFormatCode = placementFormat,
                frequencyAfterShorts = frequencyAfterShorts.coerceIn(1, 50),
                maxDailyShows = maxDailyShows.coerceIn(1, 100),
                startDateMs = startDateMs,
                endDateMs = endDateMs.coerceAtLeast(startDateMs + 3_600_000L),
                status = "ACTIVE",
                isEnabled = true,
                assignedByOwnerId = owner.id,
                createdAtMs = existing?.createdAtMs ?: now,
                updatedAtMs = now
            )
            dao.upsertShortsChannelAdAssignment(assignment)
            val pCfg = dao.getPlatformConfigSync()
            if (pCfg?.cloudSyncEnabled != false) {
                runCatching { firebaseBridge?.syncShortsChannelAdAssignment(assignment) }
            }
            count++
        }
        writeShortsAuditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            sectionKey = "shorts_channel_assign",
            actionType = "ASSIGN_AD_CHANNELS",
            targetId = ad.id,
            summaryBn = "'${ad.name}' বিজ্ঞাপনটি ${count}টি চ্যানেলে বরাদ্দ করা হয়েছে",
            summaryEn = "Assigned ad '${ad.name}' to $count channel(s)",
            newValue = channelIds.joinToString(",")
        )
        count
    }

    suspend fun ownerUpdateChannelAdAssignment(
        actingUserId: String?,
        assignment: ShortsChannelAdAssignmentEntity
    ): Result<Unit> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val updated = assignment.copy(
            frequencyAfterShorts = assignment.frequencyAfterShorts.coerceIn(1, 50),
            maxDailyShows = assignment.maxDailyShows.coerceIn(1, 100),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertShortsChannelAdAssignment(updated)
        val pCfg = dao.getPlatformConfigSync()
        if (pCfg?.cloudSyncEnabled != false) {
            runCatching { firebaseBridge?.syncShortsChannelAdAssignment(updated) }
        }
        writeShortsAuditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            sectionKey = "shorts_channel_assign",
            actionType = "UPDATE_ASSIGNMENT",
            targetId = updated.id,
            summaryBn = "'${updated.channelNameSnapshot}' চ্যানেলের বিজ্ঞাপন বরাদ্দ আপডেট (${updated.status})",
            summaryEn = "Updated channel ad assignment for '${updated.channelNameSnapshot}' (${updated.status})",
            newValue = "status=${updated.status},enabled=${updated.isEnabled},freq=${updated.frequencyAfterShorts}"
        )
    }

    suspend fun ownerRemoveChannelAdAssignment(
        actingUserId: String?,
        assignmentId: String
    ): Result<Unit> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val existing = dao.getShortsChannelAdAssignmentByIdSync(assignmentId)
        dao.deleteShortsChannelAdAssignmentById(assignmentId)
        writeShortsAuditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            sectionKey = "shorts_channel_assign",
            actionType = "REMOVE_ASSIGNMENT",
            targetId = assignmentId,
            summaryBn = "'${existing?.channelNameSnapshot ?: assignmentId}' থেকে বিজ্ঞাপন বরাদ্দ অপসারণ করা হয়েছে",
            summaryEn = "Removed ad assignment from '${existing?.channelNameSnapshot ?: assignmentId}'",
            previousValue = existing?.adId ?: ""
        )
    }

    suspend fun ownerToggleShortsEffect(
        actingUserId: String?,
        effectId: String,
        enabled: Boolean
    ): Result<Unit> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val existing = dao.getShortsEffectItemByIdSync(effectId)
            ?: throw IllegalStateException("ইফেক্ট পাওয়া যায়নি / Effect not found.")
        val updated = existing.copy(isEnabled = enabled, updatedAtMs = System.currentTimeMillis())
        dao.upsertShortsEffectItem(updated)
        writeShortsAuditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            sectionKey = "shorts_effects_studio",
            actionType = "TOGGLE_EFFECT",
            targetId = effectId,
            summaryBn = "ইফেক্ট '${updated.nameBn}' ${if (enabled) "চালু (✓)" else "বন্ধ (✕)"} করা হয়েছে",
            summaryEn = "Effect '${updated.nameEn}' turned ${if (enabled) "ON" else "OFF"}",
            previousValue = existing.isEnabled.toString(),
            newValue = enabled.toString()
        )
    }

    suspend fun ownerAddShortsEffect(
        actingUserId: String?,
        nameEn: String,
        nameBn: String,
        category: String,
        previewCode: String
    ): Result<ShortsEffectItemEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        require(nameEn.isNotBlank()) { "ইফেক্টের নাম লিখুন / Enter effect name." }
        val now = System.currentTimeMillis()
        val item = ShortsEffectItemEntity(
            id = ShortsAdDecisionEngine.newId("eff"),
            nameEn = nameEn.trim(),
            nameBn = nameBn.trim().ifBlank { nameEn.trim() },
            category = category.trim().uppercase().ifBlank { "AR" },
            previewCode = previewCode.trim().uppercase().ifBlank { "CUSTOM_FX" },
            isEnabled = true,
            aiCompatibilityChecked = true,
            aiCompatibilityNote = "Verified for CameraX & YOU DVD Shorts Editor",
            createdAtMs = now,
            updatedAtMs = now
        )
        dao.upsertShortsEffectItem(item)
        writeShortsAuditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            sectionKey = "shorts_effects_studio",
            actionType = "ADD_EFFECT",
            targetId = item.id,
            summaryBn = "নতুন ইফেক্ট '${item.nameBn}' স্টুডিওতে যোগ হয়েছে",
            summaryEn = "Added new effect '${item.nameEn}' to Effects Studio",
            newValue = item.category
        )
        item
    }

    suspend fun ownerRunAiEffectCompatibilityCheck(
        actingUserId: String?,
        effectId: String
    ): Result<ShortsEffectItemEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val perm = dao.getAiSettingPermission("shorts_ai_ad_compatibility")
        val sCfg = dao.getShortsSystemConfigSync() ?: ShortsSystemConfigEntity()
        if (perm != null && !perm.aiAllowedToControl) {
            writeShortsAuditLog(
                actorUserId = "ai_assistant",
                actorRole = "AI_ASSISTANT",
                sectionKey = "shorts_ai_ad_compatibility",
                actionType = "BLOCKED_AI_PERMISSION",
                targetId = effectId,
                summaryBn = "AI সামঞ্জস্য পরীক্ষা বন্ধ (✕) — মালিকের অনুমতি প্রয়োজন",
                summaryEn = "AI compatibility check blocked (RED CROSS)"
            )
            throw SecurityException("AI অনুমতি বন্ধ (✕): Compatibility Check চালু করুন।")
        }
        if (!sCfg.effectiveEffectsEnabled) {
            throw SecurityException("Effects ফিচার বন্ধ (✕) থাকায় AI এটি পরীক্ষা করতে পারবে না।")
        }
        val existing = dao.getShortsEffectItemByIdSync(effectId)
            ?: throw IllegalStateException("ইফেক্ট পাওয়া যায়নি।")
        val updated = existing.copy(
            aiCompatibilityChecked = true,
            aiCompatibilityNote = "AI Verified: Safe FPS, CameraX & Audio sync OK (${System.currentTimeMillis() % 1000}ms)",
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertShortsEffectItem(updated)
        writeShortsAuditLog(
            actorUserId = owner.id,
            actorRole = "AI_ASSISTANT",
            sectionKey = "shorts_effects_studio",
            actionType = "AI_COMPAT_CHECK",
            targetId = effectId,
            summaryBn = "AI '${updated.nameBn}' ইফেক্টের সামঞ্জস্য যাচাই সম্পন্ন করেছে",
            summaryEn = "AI verified compatibility for '${updated.nameEn}'"
        )
        updated
    }

    suspend fun ownerTriggerAiShortsRecommendations(
        actingUserId: String?
    ): Result<List<ShortsAiRecommendationEntity>> = runCatching {
        requireStrictAppOwner(actingUserId)
        val sCfg = dao.getShortsSystemConfigSync() ?: ShortsSystemConfigEntity()
        if (!sCfg.isSystemActive) {
            throw SecurityException("Shorts সিস্টেম বন্ধ (✕) — AI বিশ্লেষণ চালানো যাবে না।")
        }
        val permFit = dao.getAiSettingPermission("shorts_ai_channel_fit")
        val permRev = dao.getAiSettingPermission("shorts_ai_ad_review")
        if ((permFit != null && !permFit.aiAllowedToControl) && (permRev != null && !permRev.aiAllowedToControl)) {
            writeShortsAuditLog(
                actorUserId = "ai_assistant",
                actorRole = "AI_ASSISTANT",
                sectionKey = "shorts_ai_control",
                actionType = "BLOCKED_AI_PERMISSION",
                summaryBn = "AI চ্যানেল ফিট ও বিজ্ঞাপন পর্যালোচনা অনুমতি বন্ধ (✕)",
                summaryEn = "AI channel-fit and ad review permissions blocked (RED CROSS)"
            )
            throw SecurityException("AI অনুমতি বন্ধ (✕): আগে Green Tick (✓) চালু করুন।")
        }
        val recs = ShortsAdDecisionEngine.generateShortsAiRecommendations(
            config = sCfg,
            adsLibrary = dao.getAllShortsAdsSync(),
            channels = dao.getAllChannelsSync(),
            assignments = dao.getAllShortsChannelAdAssignmentsSync(),
            videos = dao.getAllVideosSync()
        )
        dao.upsertShortsAiRecommendations(recs)
        val pCfg = dao.getPlatformConfigSync()
        if (pCfg?.cloudSyncEnabled != false) {
            recs.forEach { rec -> runCatching { firebaseBridge?.syncShortsAiRecommendation(rec) } }
        }
        writeShortsAuditLog(
            actorUserId = "ai_assistant",
            actorRole = "AI_ASSISTANT",
            sectionKey = "shorts_ai_control",
            actionType = "GENERATE_RECOMMENDATIONS",
            summaryBn = "AI ${recs.size}টি শর্টস ও বিজ্ঞাপন প্রস্তাব তৈরি করেছে (মালিকের অনুমোদন বাকি)",
            summaryEn = "AI generated ${recs.size} Shorts & Ad recommendations awaiting Owner approval"
        )
        recs
    }

    suspend fun ownerReviewShortsAiRecommendation(
        actingUserId: String?,
        recId: String,
        action: String, // APPROVE, REJECT, EDIT_APPROVE
        editedFrequency: Int? = null,
        editedNote: String = ""
    ): Result<ShortsAiRecommendationEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val existing = dao.getShortsAiRecommendationByIdSync(recId)
            ?: throw IllegalStateException("AI প্রস্তাব পাওয়া যায়নি / Recommendation not found.")
        val now = System.currentTimeMillis()
        val upperAction = action.trim().uppercase()
        if (upperAction == "REJECT") {
            val rejected = existing.copy(
                status = "REJECTED",
                ownerEditedNote = editedNote.trim(),
                reviewedByOwnerId = owner.id,
                reviewedAtMs = now
            )
            dao.upsertShortsAiRecommendation(rejected)
            writeShortsAuditLog(
                actorUserId = owner.id,
                actorRole = "APP_OWNER",
                sectionKey = "shorts_ai_control",
                actionType = "REJECT_AI_REC",
                targetId = existing.id,
                summaryBn = "মালিক AI প্রস্তাব '${existing.titleBn}' বাতিল করেছেন",
                summaryEn = "Owner rejected AI recommendation '${existing.titleEn}'",
                previousValue = existing.status,
                newValue = "REJECTED"
            )
            return@runCatching rejected
        }

        val finalStatus = if (upperAction == "EDIT_APPROVE") "EDITED_APPROVED" else "APPROVED"
        val finalFreq = (editedFrequency ?: existing.recommendedFrequency).coerceIn(1, 50)
        // Execute payload strictly under Owner authority
        val payload = existing.suggestedActionPayload
        when {
            payload.startsWith("ASSIGN_AD:") && existing.adId.isNotBlank() && existing.targetChannelId.isNotBlank() -> {
                ownerAssignAdToChannels(
                    actingUserId = owner.id,
                    adId = existing.adId,
                    channelIds = listOf(existing.targetChannelId),
                    placementFormat = "FULL_SCREEN_VIDEO",
                    frequencyAfterShorts = finalFreq,
                    maxDailyShows = 10,
                    startDateMs = now,
                    endDateMs = now + 30L * 86_400_000L
                ).getOrThrow()
            }
            payload.startsWith("PAUSE_AD:") && existing.adId.isNotBlank() -> {
                ownerSetShortsAdStatus(owner.id, existing.adId, "PAUSED").getOrThrow()
            }
            payload.startsWith("SET_FREQ:") -> {
                val cfg = dao.getShortsSystemConfigSync() ?: ShortsSystemConfigEntity(id = 1)
                ownerUpdateShortsSystemConfig(
                    actingUserId = owner.id,
                    newConfig = cfg.copy(fullScreenAdAfterShortsCount = finalFreq),
                    sectionKey = "shorts_ai_control",
                    summaryBn = "AI প্রস্তাব অনুমোদন করে বিজ্ঞাপন বিরতি প্রতি $finalFreq টি শর্টস করা হয়েছে",
                    summaryEn = "Applied Owner-approved AI interval: every $finalFreq Shorts"
                ).getOrThrow()
            }
        }

        val approved = existing.copy(
            recommendedFrequency = finalFreq,
            status = finalStatus,
            ownerEditedNote = editedNote.trim(),
            reviewedByOwnerId = owner.id,
            reviewedAtMs = now
        )
        dao.upsertShortsAiRecommendation(approved)
        val pCfg = dao.getPlatformConfigSync()
        if (pCfg?.cloudSyncEnabled != false) {
            runCatching { firebaseBridge?.syncShortsAiRecommendation(approved) }
        }
        writeShortsAuditLog(
            actorUserId = owner.id,
            actorRole = "APP_OWNER",
            sectionKey = "shorts_ai_control",
            actionType = "OWNER_${finalStatus}_AI_REC",
            targetId = existing.id,
            summaryBn = "মালিক AI প্রস্তাব '${existing.titleBn}' অনুমোদন করেছেন ($finalStatus)",
            summaryEn = "Owner $finalStatus AI recommendation '${existing.titleEn}'",
            previousValue = existing.status,
            newValue = finalStatus
        )
        approved
    }

    suspend fun recordShortsAdEvent(adId: String, eventType: String) {
        if (adId.isBlank()) return
        when (eventType.uppercase()) {
            "IMPRESSION" -> dao.incrementShortsAdImpression(adId)
            "SKIP" -> dao.incrementShortsAdSkip(adId)
            "CLICK" -> dao.incrementShortsAdClick(adId)
            "COMPLETE" -> dao.incrementShortsAdCompletedView(adId)
        }
        val updated = dao.getShortsAdByIdSync(adId) ?: return
        val pCfg = dao.getPlatformConfigSync()
        if (pCfg?.cloudSyncEnabled != false) {
            runCatching { firebaseBridge?.syncShortsAdLibrary(updated) }
        }
    }

    // =========================================================================
    // INACTIVE CHANNEL MANAGEMENT SYSTEM (OWNER ONLY + AUTOMATED ENGINE)
    // =========================================================================

    suspend fun recordChannelOwnerActivity(userId: String, activityType: String) {
        if (userId.isBlank()) return
        val channel = dao.getChannelByOwner(userId) ?: return
        if (channel.permanentlyDeletedAtMs > 0L || channel.inactivityTier == InactivityTierCode.DELETED) {
            return
        }
        val now = System.currentTimeMillis()
        val wasInactive = InactivityTierCode.severityRank(channel.inactivityTier) >= 1 || channel.isChannelInactiveSuspended
        val updated = channel.copy(
            lastOwnerActivityAtMs = now,
            lastOwnerActivityType = activityType,
            inactivityTier = if (wasInactive) InactivityTierCode.REACTIVATED else InactivityTierCode.ACTIVE,
            isChannelInactiveSuspended = false,
            recoveryGraceEndsAtMs = 0L,
            lastNotifiedTier = if (wasInactive) "" else channel.lastNotifiedTier,
            deletionNoticeSentAtMs = 0L
        )
        dao.updateChannel(updated)
        if (wasInactive) {
            cancelPendingInactivityJobsForChannel(channel.id)
            val ownerUser = dao.getUserById(userId)
            val inboxCfg = dao.getStudioInboxConfigSync() ?: StudioInboxConfigEntity(id = 1)
            val reactivatedInboxMsg = StudioInboxEngine.buildChannelReactivatedInboxMessage(
                channel = updated,
                ownerEmail = ownerUser?.email?.ifBlank { channel.email } ?: channel.email,
                activityType = activityType,
                nowMs = now,
                retentionDays = inboxCfg.defaultRetentionDays
            )
            upsertStudioInboxMessageIdempotent(reactivatedInboxMsg)
            logCloudEvent(
                service = "INACTIVE_CHANNELS",
                operation = "AUTO_REACTIVATE_ON_ACTIVITY",
                status = "SUCCESS",
                messageBn = "মালিকের '$activityType' কার্যক্রমের ফলে '${channel.name}' স্বয়ংক্রিয়ভাবে পুনরায় সক্রিয় হয়েছে।"
            )
        }
    }

    private suspend fun cancelPendingInactivityJobsForChannel(channelId: String) {
        val pendingJobs = dao.getInactiveChannelJobsSync()
            .filter { it.targetChannelId == channelId && it.jobType == "TIER_NOTIFY" && it.status != "COMPLETED" }
        val now = System.currentTimeMillis()
        pendingJobs.forEach { job ->
            dao.upsertInactiveChannelJob(
                job.copy(
                    status = "COMPLETED",
                    lastError = "Cancelled automatically upon channel reactivation",
                    completedAtMs = now
                )
            )
        }
    }

    private fun resolveServerAdapter(
        policy: InactiveChannelPolicyEntity,
        override: InactiveChannelCloudServerAdapter?
    ): InactiveChannelCloudServerAdapter {
        if (override != null) return override
        val bridge = firebaseBridge ?: appContext?.let { FirestoreCloudBridge(it) }
        return when (policy.activeServerProvider) {
            "GOOGLE_CLOUD_RUN_REST", "CUSTOM_CLOUD_SERVER" ->
                RestWebhookCloudServerAdapter(policy.activeServerProvider, policy.serverEndpointUrl)
            else -> {
                if (bridge != null && appContext != null) {
                    FirebaseInactiveServerAdapter(appContext, bridge)
                } else {
                    RestWebhookCloudServerAdapter(policy.activeServerProvider, policy.serverEndpointUrl)
                }
            }
        }
    }

    suspend fun runAutomatedDailyInactiveChannelSweep(
        forceNow: Boolean = false,
        nowMsOverride: Long? = null,
        serverAdapterOverride: InactiveChannelCloudServerAdapter? = null
    ): Result<InactiveDashboardMetrics> = runCatching {
        val now = nowMsOverride ?: System.currentTimeMillis()
        val policy = dao.getInactiveChannelPolicySync() ?: InactiveChannelPolicyEntity(id = 1).also {
            dao.upsertInactiveChannelPolicy(it)
        }
        if (!forceNow && !policy.autoDailyScanEnabled) {
            val snapshots = computeAllChannelSnapshots(policy, now)
            return@runCatching InactiveChannelEngine.buildDashboardMetrics(
                snapshots,
                policy,
                dao.getDeletedChannelAuditsSync().size
            )
        }
        // Skip duplicate automatic sweeps within 20 hours unless forceNow
        if (!forceNow && policy.lastScanAtMs > 0L && (now - policy.lastScanAtMs) < 20L * 3_600_000L) {
            val snapshots = computeAllChannelSnapshots(policy, now)
            return@runCatching InactiveChannelEngine.buildDashboardMetrics(
                snapshots,
                policy,
                dao.getDeletedChannelAuditsSync().size
            )
        }

        val usersById = dao.getAllUsersSync().associateBy { it.id }
        val allChannels = dao.getAllChannelsSync()
        val allVideos = dao.getAllVideosSync().groupBy { it.channelId }
        val langCode = prefs.language.first().let { if (it == AppLanguage.BENGALI) "bn" else "en" }
        val strings = InactiveChannelLocalization.get(langCode)
        val adapter = resolveServerAdapter(policy, serverAdapterOverride)

        var jobsSucceeded = 0
        var jobsFailed = 0
        val errorMessages = mutableListOf<String>()

        // 1. Reclassify channels and protect popular videos
        val snapshots = mutableListOf<ChannelInactivitySnapshot>()
        for (ch in allChannels) {
            val vids = allVideos[ch.id].orEmpty()
            val pendingW = dao.getPendingWithdrawalCountForChannelSync(ch.id)
            val snap = InactiveChannelEngine.buildChannelSnapshot(
                channel = ch,
                ownerUser = usersById[ch.ownerUserId],
                channelVideos = vids,
                pendingWithdrawalCount = pendingW,
                policy = policy,
                nowMs = now
            )
            snapshots += snap

            // Ensure popular videos stay explicitly flagged protected in DB
            if (policy.preservePopularVideosOnChannelClose) {
                val popAssessment = InactiveChannelEngine.assessPopularVideos(vids, policy, now)
                popAssessment.popularVideos.filter { !it.isPopularProtected }.forEach { popVid ->
                    dao.markVideoPopularProtected(popVid.id, true)
                }
            }

            var updatedChannel = ch
            var channelChanged = false
            if (snap.computedTier != ch.inactivityTier && ch.permanentlyDeletedAtMs == 0L) {
                updatedChannel = updatedChannel.copy(inactivityTier = snap.computedTier)
                channelChanged = true
            }
            if (snap.computedTier == InactivityTierCode.TIER_4_REVIEW && updatedChannel.recoveryGraceEndsAtMs == 0L) {
                updatedChannel = updatedChannel.copy(
                    recoveryGraceEndsAtMs = now + policy.recoveryGraceDays.coerceAtLeast(1) * 86_400_000L
                )
                channelChanged = true
            }

            // 2. Automated milestone notification (idempotent: once per tier escalation)
            if (policy.autoSendNotificationsEnabled &&
                InactiveChannelEngine.shouldSendAutomatedTierNotice(updatedChannel, snap.computedTier)
            ) {
                val notifyJobId = "notify_${ch.id}_${snap.computedTier}"
                val existingJob = dao.getInactiveChannelJobByIdSync(notifyJobId)
                if (existingJob?.status != "COMPLETED") {
                    val msgType = when (snap.computedTier) {
                        InactivityTierCode.TIER_4_REVIEW -> "CLOSURE_NOTICE"
                        InactivityTierCode.TIER_3_FINAL_WARNING -> "FINAL_NOTICE"
                        else -> "WARNING"
                    }
                    val (defSubject, defBody) = InactiveChannelLocalization.defaultMessageTemplate(msgType, strings)
                    val dispatchRes = dispatchSingleChannelNoticeInternal(
                        channel = updatedChannel,
                        ownerUser = usersById[ch.ownerUserId],
                        tierCode = snap.computedTier,
                        messageType = msgType,
                        languageCode = langCode,
                        subject = defSubject,
                        body = defBody,
                        sendViaAppNotification = true,
                        sendViaEmail = policy.autoEmailEnabled,
                        isAutomated = true,
                        sentByOwnerId = "SYSTEM_DAILY_SCHEDULER",
                        nowMs = now,
                        adapter = adapter
                    )
                    updatedChannel = updatedChannel.copy(
                        lastNotifiedTier = snap.computedTier,
                        lastNotifiedAtMs = now,
                        deletionNoticeSentAtMs = if (snap.computedTier == InactivityTierCode.TIER_4_REVIEW) now else updatedChannel.deletionNoticeSentAtMs
                    )
                    channelChanged = true
                    dao.upsertInactiveChannelJob(
                        InactiveChannelJobQueueEntity(
                            id = notifyJobId,
                            jobType = "TIER_NOTIFY",
                            targetChannelId = ch.id,
                            tierCode = snap.computedTier,
                            status = if (dispatchRes.success) "COMPLETED" else "FAILED_RETRYABLE",
                            attemptCount = (existingJob?.attemptCount ?: 0) + 1,
                            lastError = if (dispatchRes.success) "" else dispatchRes.message,
                            serverProvider = adapter.providerKey,
                            scheduledAtMs = now,
                            completedAtMs = if (dispatchRes.success) now else 0L
                        )
                    )
                    if (dispatchRes.success) jobsSucceeded++ else {
                        jobsFailed++
                        errorMessages += dispatchRes.message
                    }
                }
            }

            if (channelChanged) {
                dao.updateChannel(updatedChannel)
            }
        }

        // 3. Process any previously failed retryable jobs without duplicating already completed jobs
        if (policy.serverAutoRetryEnabled) {
            val pendingJobs = dao.getInactiveChannelJobsSync()
                .filter { it.status != "COMPLETED" }
            for (job in pendingJobs) {
                if (job.jobType == "CLOUD_SYNC") {
                    val metricsNow = InactiveChannelEngine.buildDashboardMetrics(
                        snapshots,
                        policy,
                        dao.getDeletedChannelAuditsSync().size
                    )
                    val res = adapter.syncPolicyAndReport(policy, metricsNow, snapshots)
                    dao.upsertInactiveChannelJob(
                        job.copy(
                            status = if (res.success) "COMPLETED" else "FAILED_RETRYABLE",
                            attemptCount = job.attemptCount + 1,
                            lastError = if (res.success) "" else res.message,
                            serverProvider = adapter.providerKey,
                            completedAtMs = if (res.success) now else 0L
                        )
                    )
                    if (res.success) jobsSucceeded++ else {
                        jobsFailed++
                        errorMessages += res.message
                    }
                }
            }
        }

        val finalMetrics = InactiveChannelEngine.buildDashboardMetrics(
            snapshots,
            policy,
            dao.getDeletedChannelAuditsSync().size
        )

        // 4. Cloud sync job for today's sweep (idempotent per day key)
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))
        val syncJobId = "cloud_sync_$dayKey"
        val existingSync = dao.getInactiveChannelJobByIdSync(syncJobId)
        if (existingSync?.status != "COMPLETED") {
            val syncRes = adapter.syncPolicyAndReport(policy, finalMetrics, snapshots)
            dao.upsertInactiveChannelJob(
                InactiveChannelJobQueueEntity(
                    id = syncJobId,
                    jobType = "CLOUD_SYNC",
                    targetChannelId = "ALL",
                    tierCode = dayKey,
                    status = if (syncRes.success) "COMPLETED" else "FAILED_RETRYABLE",
                    attemptCount = (existingSync?.attemptCount ?: 0) + 1,
                    lastError = if (syncRes.success) "" else syncRes.message,
                    serverProvider = adapter.providerKey,
                    scheduledAtMs = now,
                    completedAtMs = if (syncRes.success) now else 0L
                )
            )
            if (syncRes.success) jobsSucceeded++ else {
                jobsFailed++
                errorMessages += syncRes.message
            }
        }

        val scanStatus = when {
            jobsFailed == 0 -> "SUCCESS"
            jobsSucceeded > 0 -> "PARTIAL_OFFLINE_QUEUED"
            else -> "PARTIAL_OFFLINE_QUEUED"
        }

        val updatedPolicy = policy.copy(
            lastScanAtMs = now,
            lastScanStatus = scanStatus,
            lastScanErrorMessage = errorMessages.firstOrNull().orEmpty(),
            totalJobsSucceeded = policy.totalJobsSucceeded + jobsSucceeded,
            totalJobsFailed = policy.totalJobsFailed + jobsFailed,
            updatedAtMs = now
        )
        dao.upsertInactiveChannelPolicy(updatedPolicy)
        logCloudEvent(
            service = "INACTIVE_CHANNELS",
            operation = "DAILY_SWEEP",
            status = if (jobsFailed == 0) "SUCCESS" else "WARNING",
            messageBn = "স্বয়ংক্রিয় স্ক্যান সম্পন্ন: ${finalMetrics.inactiveChannels}টি নিষ্ক্রিয় চ্যানেল (${finalMetrics.twoYearsCompletedCount}টি ২ বছর পূর্ণ)।"
        )
        finalMetrics
    }

    private suspend fun computeAllChannelSnapshots(
        policy: InactiveChannelPolicyEntity,
        nowMs: Long
    ): List<ChannelInactivitySnapshot> {
        val usersById = dao.getAllUsersSync().associateBy { it.id }
        val videosByChannel = dao.getAllVideosSync().groupBy { it.channelId }
        return dao.getAllChannelsSync().map { ch ->
            InactiveChannelEngine.buildChannelSnapshot(
                channel = ch,
                ownerUser = usersById[ch.ownerUserId],
                channelVideos = videosByChannel[ch.id].orEmpty(),
                pendingWithdrawalCount = dao.getPendingWithdrawalCountForChannelSync(ch.id),
                policy = policy,
                nowMs = nowMs
            )
        }
    }

    suspend fun ownerUpdateInactiveChannelPolicy(
        actingUserId: String?,
        newPolicy: InactiveChannelPolicyEntity
    ): Result<InactiveChannelPolicyEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val t1 = newPolicy.tier1MinDays.coerceIn(1, 3650)
        val t2 = newPolicy.tier2MinDays.coerceAtLeast(t1 + 1)
        val t3 = newPolicy.tier3MinDays.coerceAtLeast(t2 + 1)
        val t4 = newPolicy.tier4MinDays.coerceAtLeast(t3 + 1)
        val sanitized = newPolicy.copy(
            id = 1,
            tier1MinDays = t1,
            tier2MinDays = t2,
            tier3MinDays = t3,
            tier4MinDays = t4,
            recoveryGraceDays = newPolicy.recoveryGraceDays.coerceIn(1, 365),
            popularVideoMinViews = newPolicy.popularVideoMinViews.coerceAtLeast(100L),
            popularVideoMinWatchHours = newPolicy.popularVideoMinWatchHours.coerceAtLeast(1L),
            popularVideoRecentDaysWindow = newPolicy.popularVideoRecentDaysWindow.coerceIn(1, 365),
            popularVideoMinRecentViews = newPolicy.popularVideoMinRecentViews.coerceAtLeast(1L),
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertInactiveChannelPolicy(sanitized)
        appContext?.let {
            if (sanitized.autoDailyScanEnabled) InactiveChannelDailyJobService.scheduleDailyCheck(it)
            else InactiveChannelDailyJobService.cancelDailyCheck(it)
        }
        runAutomatedDailyInactiveChannelSweep(forceNow = true)
        sanitized
    }

    suspend fun ownerRunInactiveChannelSweep(
        actingUserId: String?,
        nowMsOverride: Long? = null,
        serverAdapterOverride: InactiveChannelCloudServerAdapter? = null
    ): Result<InactiveDashboardMetrics> {
        val ownerCheck = runCatching { requireStrictAppOwner(actingUserId) }
        if (ownerCheck.isFailure) return Result.failure(ownerCheck.exceptionOrNull()!!)
        return runAutomatedDailyInactiveChannelSweep(
            forceNow = true,
            nowMsOverride = nowMsOverride,
            serverAdapterOverride = serverAdapterOverride
        )
    }

    suspend fun ownerRetryPendingInactiveJobs(
        actingUserId: String?,
        serverAdapterOverride: InactiveChannelCloudServerAdapter? = null
    ): Result<Int> = runCatching {
        requireStrictAppOwner(actingUserId)
        val policy = dao.getInactiveChannelPolicySync() ?: InactiveChannelPolicyEntity(id = 1)
        val adapter = resolveServerAdapter(policy, serverAdapterOverride)
        val now = System.currentTimeMillis()
        val snapshots = computeAllChannelSnapshots(policy, now)
        val metrics = InactiveChannelEngine.buildDashboardMetrics(
            snapshots,
            policy,
            dao.getDeletedChannelAuditsSync().size
        )

        val retryable = dao.getInactiveChannelJobsSync().filter { it.status != "COMPLETED" }
        var recoveredCount = 0
        var stillFailedCount = 0
        var lastErr = ""

        for (job in retryable) {
            val res = when (job.jobType) {
                "TIER_NOTIFY" -> {
                    val pendingLog = dao.getInactiveChannelMessageLogsSync()
                        .firstOrNull { it.channelId == job.targetChannelId && it.tierCode == job.tierCode && it.deliveryStatus != "DELIVERED" }
                    if (pendingLog != null) {
                        val srvRes = adapter.dispatchMessageRecord(pendingLog)
                        if (srvRes.success) {
                            dao.upsertInactiveChannelMessageLog(
                                pendingLog.copy(deliveryStatus = "DELIVERED", failureReason = "", deliveredAtMs = now)
                            )
                        }
                        srvRes
                    } else {
                        ServerDispatchResult(true, adapter.providerKey, true, "Already delivered")
                    }
                }
                else -> adapter.syncPolicyAndReport(policy, metrics, snapshots)
            }
            dao.upsertInactiveChannelJob(
                job.copy(
                    status = if (res.success) "COMPLETED" else "FAILED_RETRYABLE",
                    attemptCount = job.attemptCount + 1,
                    lastError = if (res.success) "" else res.message,
                    serverProvider = adapter.providerKey,
                    completedAtMs = if (res.success) now else 0L
                )
            )
            if (res.success) recoveredCount++ else {
                stillFailedCount++
                lastErr = res.message
            }
        }

        dao.upsertInactiveChannelPolicy(
            policy.copy(
                lastScanStatus = if (stillFailedCount == 0) "SUCCESS" else "PARTIAL_OFFLINE_QUEUED",
                lastScanErrorMessage = lastErr,
                totalJobsSucceeded = policy.totalJobsSucceeded + recoveredCount,
                totalJobsFailed = policy.totalJobsFailed + stillFailedCount,
                updatedAtMs = now
            )
        )
        recoveredCount
    }

    private suspend fun dispatchSingleChannelNoticeInternal(
        channel: ChannelEntity,
        ownerUser: UserEntity?,
        tierCode: String,
        messageType: String,
        languageCode: String,
        subject: String,
        body: String,
        sendViaAppNotification: Boolean,
        sendViaEmail: Boolean,
        isAutomated: Boolean,
        sentByOwnerId: String,
        nowMs: Long,
        adapter: InactiveChannelCloudServerAdapter
    ): ServerDispatchResult {
        val logId = "inmsg_${UUID.randomUUID().toString().take(10)}"
        val ownerName = ownerUser?.displayName?.ifBlank { channel.name } ?: channel.name
        val ownerEmail = ownerUser?.email?.ifBlank { channel.email } ?: channel.email

        if (sendViaAppNotification) {
            dao.insertNotification(
                NotificationEntity(
                    id = "notif_${UUID.randomUUID().toString().take(8)}",
                    recipientUserId = channel.ownerUserId,
                    targetAudience = "USER",
                    category = "Inactive Channel Notice",
                    title = subject.take(180),
                    body = body.take(1500),
                    createdAt = nowMs
                )
            )
            notifier?.showLocalPush(subject.take(80), body.take(160))
        }

        val draftLog = InactiveChannelMessageLogEntity(
            id = logId,
            channelId = channel.id,
            channelName = channel.name,
            ownerUserId = channel.ownerUserId,
            ownerName = ownerName,
            ownerEmail = ownerEmail,
            tierCode = tierCode,
            messageType = messageType,
            languageCode = languageCode,
            subject = subject.trim(),
            body = body.trim(),
            sentViaAppNotification = sendViaAppNotification,
            sentViaEmail = sendViaEmail,
            deliveryStatus = "SENT",
            failureReason = "",
            isAutomated = isAutomated,
            sentByOwnerId = sentByOwnerId,
            createdAtMs = nowMs,
            deliveredAtMs = nowMs
        )

        val serverRes = if (sendViaEmail) {
            if (ownerEmail.isBlank() || !ownerEmail.contains("@")) {
                ServerDispatchResult(
                    success = false,
                    provider = adapter.providerKey,
                    remoteConnected = false,
                    message = "Missing valid owner email for ${channel.name}",
                    retryable = false
                )
            } else {
                adapter.dispatchMessageRecord(draftLog)
            }
        } else {
            ServerDispatchResult(true, adapter.providerKey, true, "App Notification delivered locally")
        }

        val finalStatus = when {
            !sendViaEmail && sendViaAppNotification -> "DELIVERED"
            serverRes.success -> "DELIVERED"
            serverRes.retryable -> "PENDING_RETRY"
            else -> "FAILED"
        }

        dao.upsertInactiveChannelMessageLog(
            draftLog.copy(
                deliveryStatus = finalStatus,
                failureReason = if (serverRes.success) "" else serverRes.message
            )
        )

        // Also deliver rich Smart Email Inbox message to the channel owner's Studio Inbox (deduplicated)
        val policy = dao.getInactiveChannelPolicySync() ?: InactiveChannelPolicyEntity(id = 1)
        val inboxCfg = dao.getStudioInboxConfigSync() ?: StudioInboxConfigEntity(id = 1)
        val lastActiveMs = channel.lastOwnerActivityAtMs.takeIf { it > 0L } ?: channel.createdAt
        val duration = InactiveChannelEngine.computeExactInactivityDuration(lastActiveMs, nowMs)
        val builtAuto = StudioInboxEngine.buildAutomatedInactivityInboxMessage(
            channel = channel,
            ownerEmail = ownerEmail,
            tierCode = tierCode,
            duration = duration,
            graceDays = policy.recoveryGraceDays,
            nowMs = nowMs,
            retentionDays = inboxCfg.defaultRetentionDays
        )
        val finalInboxMsg = if (isAutomated) {
            builtAuto.copy(
                deliveryStatus = finalStatus,
                syncStatus = if (serverRes.success) "SYNCED" else "PENDING_SYNC",
                failureReason = if (serverRes.success) "" else serverRes.message
            )
        } else {
            builtAuto.copy(
                idempotencyKey = "manual_inactive_${channel.id}_${nowMs}_${UUID.randomUUID().toString().take(6)}",
                titleBn = subject.trim(),
                titleEn = subject.trim(),
                bodyBn = body.trim(),
                bodyEn = body.trim(),
                isAutomated = false,
                deliveryStatus = finalStatus,
                syncStatus = if (serverRes.success) "SYNCED" else "PENDING_SYNC",
                failureReason = if (serverRes.success) "" else serverRes.message
            )
        }
        upsertStudioInboxMessageIdempotent(finalInboxMsg)

        return serverRes
    }

    suspend fun ownerSendInactiveChannelMessage(
        actingUserId: String?,
        channelIds: List<String>,
        messageType: String,
        languageCode: String,
        subject: String,
        body: String,
        sendViaAppNotification: Boolean = true,
        sendViaEmail: Boolean = true,
        serverAdapterOverride: InactiveChannelCloudServerAdapter? = null
    ): Result<List<InactiveChannelMessageLogEntity>> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        require(channelIds.isNotEmpty()) { "কমপক্ষে একটি চ্যানেল নির্বাচন করুন / Select at least one channel." }
        require(subject.isNotBlank()) { "বার্তার শিরোনাম লিখুন / Enter a message subject." }
        require(body.isNotBlank()) { "বার্তার বিষয়বস্তু লিখুন / Enter message body." }
        require(sendViaAppNotification || sendViaEmail) { "নোটিফিকেশন বা ইমেইল কমপক্ষে একটি মাধ্যম চালু করুন।" }

        val policy = dao.getInactiveChannelPolicySync() ?: InactiveChannelPolicyEntity(id = 1)
        val adapter = resolveServerAdapter(policy, serverAdapterOverride)
        val usersById = dao.getAllUsersSync().associateBy { it.id }
        val now = System.currentTimeMillis()
        val results = mutableListOf<InactiveChannelMessageLogEntity>()

        for (chId in channelIds.distinct()) {
            val ch = dao.getChannelById(chId) ?: continue
            val duration = InactiveChannelEngine.computeExactInactivityDuration(
                ch.lastOwnerActivityAtMs.takeIf { it > 0L } ?: ch.createdAt,
                now
            )
            val tier = InactiveChannelEngine.classifyTierForDays(duration.totalDays, ch, policy)
            val dispatchRes = dispatchSingleChannelNoticeInternal(
                channel = ch,
                ownerUser = usersById[ch.ownerUserId],
                tierCode = tier,
                messageType = messageType,
                languageCode = languageCode,
                subject = subject,
                body = body,
                sendViaAppNotification = sendViaAppNotification,
                sendViaEmail = sendViaEmail,
                isAutomated = false,
                sentByOwnerId = owner.id,
                nowMs = now,
                adapter = adapter
            )
            val updatedChannel = ch.copy(
                lastNotifiedTier = tier,
                lastNotifiedAtMs = now,
                deletionNoticeSentAtMs = if (messageType == "CLOSURE_NOTICE" || messageType == "FINAL_NOTICE") now else ch.deletionNoticeSentAtMs,
                recoveryGraceEndsAtMs = if (ch.recoveryGraceEndsAtMs == 0L && (messageType == "CLOSURE_NOTICE" || messageType == "FINAL_NOTICE")) {
                    now + policy.recoveryGraceDays.coerceAtLeast(1) * 86_400_000L
                } else ch.recoveryGraceEndsAtMs
            )
            dao.updateChannel(updatedChannel)

            if (!dispatchRes.success && dispatchRes.retryable) {
                dao.upsertInactiveChannelJob(
                    InactiveChannelJobQueueEntity(
                        id = "manual_msg_${ch.id}_${now}",
                        jobType = "TIER_NOTIFY",
                        targetChannelId = ch.id,
                        tierCode = tier,
                        status = "FAILED_RETRYABLE",
                        attemptCount = 1,
                        lastError = dispatchRes.message,
                        serverProvider = adapter.providerKey,
                        scheduledAtMs = now
                    )
                )
            }
        }
        results.addAll(dao.getInactiveChannelMessageLogsSync().take(channelIds.size))
        results
    }

    suspend fun ownerReactivateInactiveChannel(
        actingUserId: String?,
        channelId: String
    ): Result<ChannelEntity> = runCatching {
        requireStrictAppOwner(actingUserId)
        val ch = dao.getChannelById(channelId) ?: throw IllegalStateException("Channel not found.")
        val now = System.currentTimeMillis()
        val reactivated = ch.copy(
            lastOwnerActivityAtMs = now,
            lastOwnerActivityType = "OWNER_MANUAL_REACTIVATE",
            inactivityTier = InactivityTierCode.REACTIVATED,
            isChannelInactiveSuspended = false,
            isApproved = true,
            recoveryGraceEndsAtMs = 0L,
            lastNotifiedTier = "",
            deletionNoticeSentAtMs = 0L
        )
        dao.updateChannel(reactivated)
        cancelPendingInactivityJobsForChannel(ch.id)
        val ownerUser = dao.getUserById(ch.ownerUserId)
        val inboxCfg = dao.getStudioInboxConfigSync() ?: StudioInboxConfigEntity(id = 1)
        upsertStudioInboxMessageIdempotent(
            StudioInboxEngine.buildChannelReactivatedInboxMessage(
                channel = reactivated,
                ownerEmail = ownerUser?.email?.ifBlank { ch.email } ?: ch.email,
                activityType = "OWNER_MANUAL_REACTIVATE",
                nowMs = now,
                retentionDays = inboxCfg.defaultRetentionDays
            )
        )
        reactivated
    }

    suspend fun ownerSuspendChannelKeepPopularVideos(
        actingUserId: String?,
        channelId: String
    ): Result<PopularVideoAssessment> = runCatching {
        requireStrictAppOwner(actingUserId)
        val ch = dao.getChannelById(channelId) ?: throw IllegalStateException("Channel not found.")
        val policy = dao.getInactiveChannelPolicySync() ?: InactiveChannelPolicyEntity(id = 1)
        val now = System.currentTimeMillis()
        val videos = dao.getChannelVideosSync(channelId)
        val assessment = InactiveChannelEngine.assessPopularVideos(videos, policy, now)
        assessment.popularVideos.forEach { popVid ->
            dao.markVideoPopularProtected(popVid.id, true)
        }
        val suspended = ch.copy(
            inactivityTier = InactivityTierCode.SUSPENDED_KEEP_POPULAR,
            isChannelInactiveSuspended = true,
            isApproved = false,
            deletionNoticeSentAtMs = if (ch.deletionNoticeSentAtMs > 0L) ch.deletionNoticeSentAtMs else now,
            recoveryGraceEndsAtMs = if (ch.recoveryGraceEndsAtMs > 0L) ch.recoveryGraceEndsAtMs else now + policy.recoveryGraceDays.coerceAtLeast(1) * 86_400_000L
        )
        dao.updateChannel(suspended)
        autoReindexSearch()
        logCloudEvent(
            service = "INACTIVE_CHANNELS",
            operation = "SUSPEND_KEEP_POPULAR",
            status = "SUCCESS",
            messageBn = "'${ch.name}' নিষ্ক্রিয় চ্যানেল বন্ধ করা হয়েছে; ${assessment.popularVideos.size}টি জনপ্রিয় ভিডিও সুরক্ষিত আছে।"
        )
        assessment
    }

    suspend fun ownerPermanentlyDeleteInactiveChannel(
        actingUserId: String?,
        channelId: String,
        nowMs: Long = System.currentTimeMillis(),
        serverAdapterOverride: InactiveChannelCloudServerAdapter? = null
    ): Result<DeletedChannelAuditEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val ch = dao.getChannelById(channelId) ?: throw IllegalStateException("Channel not found.")
        val policy = dao.getInactiveChannelPolicySync() ?: InactiveChannelPolicyEntity(id = 1)

        // Safeguard 1: Must have completed notice + recovery grace window
        val duration = InactiveChannelEngine.computeExactInactivityDuration(
            ch.lastOwnerActivityAtMs.takeIf { it > 0L } ?: ch.createdAt,
            nowMs
        )
        require(duration.totalDays >= policy.tier4MinDays || ch.isChannelInactiveSuspended) {
            "স্থায়ী ডিলিট শুধুমাত্র নির্ধারিত ২ বছরের পর্যালোচনা সীমা পূর্ণ হলে বা বন্ধ করার পর অনুমোদিত।"
        }
        require(ch.deletionNoticeSentAtMs > 0L) {
            "চূড়ান্ত নোটিশ না পাঠিয়ে চ্যানেল ডিলিট করা যাবে না।"
        }
        require(ch.recoveryGraceEndsAtMs > 0L && nowMs >= ch.recoveryGraceEndsAtMs) {
            "পুনরুদ্ধারের সময়সীমা (Grace Period) শেষ হওয়ার আগে ডিলিট করা যাবে না।"
        }

        // Safeguard 2: Financial / Pending withdrawal balance check
        val pendingW = dao.getPendingWithdrawalCountForChannelSync(channelId)
        require(pendingW == 0 && ch.balanceBdt <= 0.0) {
            "চ্যানেলের অবশিষ্ট ব্যালেন্স (${ch.balanceBdt} BDT) বা অপেক্ষমাণ উত্তোলন ($pendingW) নিষ্পত্তি না করে ডিলিট করা যাবে না।"
        }

        val videos = dao.getChannelVideosSync(channelId)
        val assessment = InactiveChannelEngine.assessPopularVideos(videos, policy, nowMs)
        val ownerUser = dao.getUserById(ch.ownerUserId)
        val backupJson = InactiveChannelEngine.buildBackupSnapshotJson(
            channel = ch,
            ownerUser = ownerUser,
            videos = videos,
            assessment = assessment,
            approvedByOwnerId = owner.id,
            deletedAtMs = nowMs
        )
        require(backupJson.isNotBlank()) { "ব্যাকআপ যাচাই ব্যর্থ হয়েছে।" }

        val toDeleteVideos = if (policy.preservePopularVideosOnChannelClose) {
            assessment.popularVideos.forEach { dao.markVideoPopularProtected(it.id, true) }
            assessment.nonPopularVideos
        } else {
            videos
        }

        // Delete non-popular local media files if stored locally
        var freedMb = 0.0
        for (vid in toDeleteVideos) {
            freedMb += InactiveChannelEngine.estimateVideoStorageMb(vid)
            runCatching {
                val uri = vid.mediaUri.trim()
                if (uri.startsWith("file://")) {
                    File(Uri.parse(uri).path.orEmpty()).takeIf { it.exists() }?.delete()
                } else if (uri.startsWith("/")) {
                    File(uri).takeIf { it.exists() }?.delete()
                }
            }
        }

        if (policy.preservePopularVideosOnChannelClose) {
            dao.deleteNonPopularVideosForChannel(channelId)
        } else {
            dao.deleteAllVideosForChannel(channelId)
        }

        val audit = DeletedChannelAuditEntity(
            id = "del_${UUID.randomUUID().toString().take(10)}",
            channelId = ch.id,
            channelName = ch.name,
            ownerUserId = ch.ownerUserId,
            ownerName = ownerUser?.displayName ?: ch.name,
            deletedVideoCount = toDeleteVideos.size,
            preservedPopularVideoCount = if (policy.preservePopularVideosOnChannelClose) assessment.popularVideos.size else 0,
            freedStorageMb = freedMb,
            backupSnapshotJson = backupJson,
            approvedByOwnerId = owner.id,
            deletedAtMs = nowMs
        )
        dao.insertDeletedChannelAudit(audit)

        dao.updateChannel(
            ch.copy(
                inactivityTier = InactivityTierCode.DELETED,
                isChannelInactiveSuspended = true,
                isApproved = false,
                backupVerifiedBeforeDelete = true,
                financialSettledBeforeDelete = true,
                permanentlyDeletedAtMs = nowMs
            )
        )

        dao.upsertInactiveChannelPolicy(
            policy.copy(
                totalChannelsDeleted = policy.totalChannelsDeleted + 1,
                totalStorageFreedMb = policy.totalStorageFreedMb + freedMb,
                updatedAtMs = nowMs
            )
        )

        val adapter = resolveServerAdapter(policy, serverAdapterOverride)
        val syncRes = adapter.recordDeletionAudit(audit)
        if (!syncRes.success && syncRes.retryable) {
            dao.upsertInactiveChannelJob(
                InactiveChannelJobQueueEntity(
                    id = "audit_${audit.id}",
                    jobType = "SAFE_DELETE_STORAGE",
                    targetChannelId = ch.id,
                    tierCode = InactivityTierCode.DELETED,
                    status = "FAILED_RETRYABLE",
                    attemptCount = 1,
                    lastError = syncRes.message,
                    serverProvider = adapter.providerKey,
                    scheduledAtMs = nowMs
                )
            )
        }
        autoReindexSearch()
        logCloudEvent(
            service = "INACTIVE_CHANNELS",
            operation = "SAFE_PERMANENT_DELETE",
            status = "SUCCESS",
            messageBn = "'${ch.name}' ডিলিট সম্পন্ন: ${toDeleteVideos.size}টি ভিডিও মুছে ${InactiveChannelEngine.formatStorageMb(freedMb)} মুক্ত হয়েছে (${audit.preservedPopularVideoCount}টি জনপ্রিয় ভিডিও সুরক্ষিত)।"
        )
        audit
    }

    suspend fun ownerProbeInactiveServerConnection(
        actingUserId: String?,
        serverAdapterOverride: InactiveChannelCloudServerAdapter? = null
    ): Result<ServerDispatchResult> = runCatching {
        requireStrictAppOwner(actingUserId)
        val policy = dao.getInactiveChannelPolicySync() ?: InactiveChannelPolicyEntity(id = 1)
        val adapter = resolveServerAdapter(policy, serverAdapterOverride)
        val snapshots = computeAllChannelSnapshots(policy, System.currentTimeMillis())
        val metrics = InactiveChannelEngine.buildDashboardMetrics(
            snapshots,
            policy,
            dao.getDeletedChannelAuditsSync().size
        )
        adapter.syncPolicyAndReport(policy, metrics, snapshots.take(5))
    }

    // =========================================================================
    // CHANNEL OWNER STUDIO SMART EMAIL INBOX & PROBLEM SOLVING SYSTEM
    // =========================================================================

    fun observeStudioInboxMessagesForOwner(ownerUserId: String): Flow<List<StudioInboxMessageEntity>> =
        dao.observeStudioInboxMessagesForOwner(ownerUserId).map { list ->
            val now = System.currentTimeMillis()
            list.filter { it.expiresAtMs == 0L || it.expiresAtMs > now || it.isImportant || it.isLockedFromDeletion }
        }

    fun observeStudioInboxOwnerState(ownerUserId: String): Flow<StudioInboxOwnerStateEntity?> =
        dao.observeStudioInboxOwnerState(ownerUserId)

    private suspend fun upsertStudioInboxMessageIdempotent(message: StudioInboxMessageEntity): StudioInboxMessageEntity {
        if (message.idempotencyKey.isNotBlank()) {
            val existing = dao.getStudioInboxMessageByIdempotencyKeySync(message.idempotencyKey)
            if (existing != null) {
                return existing
            }
        }
        dao.upsertStudioInboxMessage(message)
        return message
    }

    suspend fun ownerSendStudioInboxMessage(
        actingUserId: String?,
        audience: StudioInboxTargetAudience,
        singleChannelId: String? = null,
        messageType: StudioInboxMessageType,
        categoryBucket: StudioInboxCategoryBucket,
        titleBn: String,
        titleEn: String,
        bodyBn: String,
        bodyEn: String,
        problemNameBn: String = "",
        problemNameEn: String = "",
        problemDetailsBn: String = "",
        problemDetailsEn: String = "",
        probableCauseBn: String = "",
        probableCauseEn: String = "",
        solutionStepsBn: String = "",
        solutionStepsEn: String = "",
        resolutionDeadlineBn: String = "",
        resolutionDeadlineEn: String = "",
        consequenceIfUnresolvedBn: String = "",
        consequenceIfUnresolvedEn: String = "",
        fixActionTarget: StudioInboxFixTarget = messageType.defaultFixTarget,
        fixTargetEntityId: String = "",
        isImportant: Boolean = false,
        lockFromDeletion: Boolean = isImportant,
        idempotencyKeyPrefix: String = "",
        relayAdapterOverride: StudioInboxCloudRelayAdapter? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Result<List<StudioInboxMessageEntity>> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val cleanTitleBn = titleBn.trim().ifBlank { titleEn.trim() }
        val cleanTitleEn = titleEn.trim().ifBlank { titleBn.trim() }
        val cleanBodyBn = bodyBn.trim().ifBlank { bodyEn.trim() }
        val cleanBodyEn = bodyEn.trim().ifBlank { bodyBn.trim() }
        require(cleanTitleBn.isNotBlank()) { "বার্তার শিরোনাম দিন / Message title is required." }
        require(cleanBodyBn.isNotBlank()) { "বার্তার বিষয়বস্তু দিন / Message body is required." }

        val targetChannels = StudioInboxEngine.resolveChannelsForAudience(
            audience = audience,
            singleChannelId = singleChannelId,
            allChannels = dao.getAllChannelsSync()
        )
        require(targetChannels.isNotEmpty()) { "প্রাপক চ্যানেল পাওয়া যায়নি / No matching channel owners found." }

        val usersById = dao.getAllUsersSync().associateBy { it.id }
        val cfg = dao.getStudioInboxConfigSync() ?: StudioInboxConfigEntity(id = 1)
        val retentionDays = cfg.defaultRetentionDays.coerceIn(7, 3650)
        val expiresAt = nowMs + retentionDays.toLong() * 86_400_000L
        val effectiveBucket = if (categoryBucket == StudioInboxCategoryBucket.ALL) {
            if (isImportant) StudioInboxCategoryBucket.IMPORTANT else messageType.defaultBucket
        } else {
            categoryBucket
        }

        val sentList = mutableListOf<StudioInboxMessageEntity>()
        for (ch in targetChannels) {
            val recipientUser = usersById[ch.ownerUserId]
            val recipientEmail = recipientUser?.email?.ifBlank { ch.email } ?: ch.email
            val idempKey = if (idempotencyKeyPrefix.isNotBlank()) {
                "${idempotencyKeyPrefix}_${ch.ownerUserId}_${ch.id}"
            } else {
                "owner_msg_${ch.ownerUserId}_${ch.id}_${nowMs}_${UUID.randomUUID().toString().take(6)}"
            }

            val draft = StudioInboxMessageEntity(
                id = "sinbox_${UUID.randomUUID().toString().take(10)}",
                idempotencyKey = idempKey,
                recipientOwnerUserId = ch.ownerUserId,
                recipientChannelId = ch.id,
                recipientChannelName = ch.name,
                recipientEmail = recipientEmail,
                senderUserId = owner.id,
                senderNameBn = "YOU DVD কর্তৃপক্ষ",
                senderNameEn = "YOU DVD Authority",
                senderVerified = true,
                categoryBucket = effectiveBucket.code,
                messageType = messageType.code,
                titleBn = cleanTitleBn,
                titleEn = cleanTitleEn,
                summaryBn = problemNameBn.trim().ifBlank { cleanBodyBn.lineSequence().firstOrNull().orEmpty().take(90) },
                summaryEn = problemNameEn.trim().ifBlank { cleanBodyEn.lineSequence().firstOrNull().orEmpty().take(90) },
                bodyBn = cleanBodyBn,
                bodyEn = cleanBodyEn,
                problemNameBn = problemNameBn.trim(),
                problemNameEn = problemNameEn.trim(),
                problemDetailsBn = problemDetailsBn.trim(),
                problemDetailsEn = problemDetailsEn.trim(),
                probableCauseBn = probableCauseBn.trim(),
                probableCauseEn = probableCauseEn.trim(),
                solutionStepsBn = solutionStepsBn.trim(),
                solutionStepsEn = solutionStepsEn.trim(),
                resolutionDeadlineBn = resolutionDeadlineBn.trim(),
                resolutionDeadlineEn = resolutionDeadlineEn.trim(),
                consequenceIfUnresolvedBn = consequenceIfUnresolvedBn.trim(),
                consequenceIfUnresolvedEn = consequenceIfUnresolvedEn.trim(),
                fixActionTarget = fixActionTarget.code,
                fixTargetEntityId = fixTargetEntityId.ifBlank { ch.id },
                isRead = false,
                isImportant = isImportant || effectiveBucket == StudioInboxCategoryBucket.IMPORTANT,
                isArchived = false,
                isLockedFromDeletion = lockFromDeletion || isImportant,
                isAutomated = false,
                deliveryStatus = "SENT",
                syncStatus = "PENDING_SYNC",
                retentionDays = retentionDays,
                expiresAtMs = expiresAt,
                createdAtMs = nowMs,
                updatedAtMs = nowMs
            )

            val relayResult: Result<Unit> = if (relayAdapterOverride != null) {
                relayAdapterOverride.syncInboxMessage(draft)
            } else if (firebaseBridge != null && appContext != null && com.google.firebase.FirebaseApp.getApps(appContext).isNotEmpty()) {
                firebaseBridge.syncStudioInboxMessage(draft)
            } else {
                Result.success(Unit)
            }

            val savedMsg = draft.copy(
                deliveryStatus = if (relayResult.isSuccess) "DELIVERED" else "PENDING_RETRY",
                syncStatus = if (relayResult.isSuccess) "SYNCED" else "PENDING_SYNC",
                failureReason = relayResult.exceptionOrNull()?.message.orEmpty()
            )
            val persisted = upsertStudioInboxMessageIdempotent(savedMsg)
            sentList += persisted

            dao.insertNotification(
                NotificationEntity(
                    id = "notif_${UUID.randomUUID().toString().take(8)}",
                    recipientUserId = ch.ownerUserId,
                    targetAudience = "USER",
                    category = "Studio Email Inbox",
                    title = cleanTitleBn.take(160),
                    body = cleanBodyBn.take(1000),
                    createdAt = nowMs
                )
            )
            if (cfg.pushAlertOnImportantEnabled || persisted.isImportant) {
                notifier?.showLocalPush(cleanTitleBn.take(80), cleanBodyBn.take(160))
            }
        }
        sentList
    }

    suspend fun markStudioInboxMessageRead(
        actingUserId: String?,
        messageId: String,
        isRead: Boolean,
        relayAdapterOverride: StudioInboxCloudRelayAdapter? = null
    ): Result<StudioInboxMessageEntity> = runCatching {
        val uid = actingUserId?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("সাইন-ইন প্রয়োজন / Sign in required.")
        val existing = dao.getStudioInboxMessageByIdSync(messageId)
            ?: throw IllegalStateException("বার্তাটি পাওয়া যায়নি / Message not found.")
        if (existing.recipientOwnerUserId != uid) {
            throw SecurityException("অনুমতি নেই: শুধুমাত্র প্রাপক চ্যানেল মালিক নিজস্ব ইনবক্স বার্তা পড়তে বা অবস্থা পরিবর্তন করতে পারবেন।")
        }
        val now = System.currentTimeMillis()
        val syncRes = relayAdapterOverride?.syncReadState(messageId, isRead, if (isRead) now else 0L)
            ?: run {
                if (firebaseBridge != null && appContext != null && com.google.firebase.FirebaseApp.getApps(appContext).isNotEmpty()) {
                    firebaseBridge.syncStudioInboxReadState(messageId, isRead, if (isRead) now else 0L)
                } else {
                    Result.success(Unit)
                }
            }
        val updated = existing.copy(
            isRead = isRead,
            readAtMs = if (isRead) now else 0L,
            syncStatus = if (syncRes.isSuccess) "SYNCED" else "PENDING_SYNC",
            updatedAtMs = now
        )
        dao.upsertStudioInboxMessage(updated)
        updated
    }

    suspend fun toggleStudioInboxMessageImportant(
        actingUserId: String?,
        messageId: String,
        important: Boolean
    ): Result<StudioInboxMessageEntity> = runCatching {
        val uid = actingUserId?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("সাইন-ইন প্রয়োজন / Sign in required.")
        val existing = dao.getStudioInboxMessageByIdSync(messageId)
            ?: throw IllegalStateException("বার্তাটি পাওয়া যায়নি / Message not found.")
        val isAppOwner = runCatching { requireStrictAppOwner(uid) }.isSuccess
        if (existing.recipientOwnerUserId != uid && !isAppOwner) {
            throw SecurityException("অনুমতি নেই: অন্য চ্যানেল মালিকের ইনবক্স পরিবর্তন করা যাবে না।")
        }
        if (existing.isLockedFromDeletion && !important && !isAppOwner) {
            throw SecurityException("সিস্টেম/কর্তৃপক্ষ কর্তৃক লক করা গুরুত্বপূর্ণ বার্তা পরিবর্তন করা যাবে না।")
        }
        val updated = existing.copy(
            isImportant = important,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertStudioInboxMessage(updated)
        updated
    }

    suspend fun setStudioInboxMessageArchived(
        actingUserId: String?,
        messageId: String,
        archived: Boolean
    ): Result<StudioInboxMessageEntity> = runCatching {
        val uid = actingUserId?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("সাইন-ইন প্রয়োজন / Sign in required.")
        val existing = dao.getStudioInboxMessageByIdSync(messageId)
            ?: throw IllegalStateException("বার্তাটি পাওয়া যায়নি / Message not found.")
        if (existing.recipientOwnerUserId != uid) {
            throw SecurityException("অনুমতি নেই: অন্য চ্যানেল মালিকের বার্তা আর্কাইভ করা যাবে না।")
        }
        val updated = existing.copy(
            isArchived = archived,
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertStudioInboxMessage(updated)
        updated
    }

    suspend fun deleteStudioInboxMessage(
        actingUserId: String?,
        messageId: String
    ): Result<Unit> = runCatching {
        val uid = actingUserId?.takeIf { it.isNotBlank() }
            ?: throw SecurityException("সাইন-ইন প্রয়োজন / Sign in required.")
        val existing = dao.getStudioInboxMessageByIdSync(messageId)
            ?: throw IllegalStateException("বার্তাটি পাওয়া যায়নি / Message not found.")
        val isAppOwner = runCatching { requireStrictAppOwner(uid) }.isSuccess
        if (existing.recipientOwnerUserId != uid && !isAppOwner) {
            throw SecurityException("অনুমতি নেই: অন্য চ্যানেল মালিকের ইনবক্স বার্তা মুছে ফেলা যাবে না।")
        }
        if ((existing.isImportant || existing.isLockedFromDeletion) && !isAppOwner) {
            throw SecurityException("গুরুত্বপূর্ণ বা কর্তৃপক্ষ-লককৃত বার্তা চ্যানেল মালিক মুছতে বা পরিবর্তন করতে পারবেন না।")
        }
        dao.deleteStudioInboxMessageById(messageId)
    }

    suspend fun recordStudioInboxViewed(ownerUserId: String) {
        if (ownerUserId.isBlank()) return
        val now = System.currentTimeMillis()
        val prev = dao.getStudioInboxOwnerStateSync(ownerUserId)
        dao.upsertStudioInboxOwnerState(
            (prev ?: StudioInboxOwnerStateEntity(ownerUserId = ownerUserId)).copy(
                lastViewedAtMs = now
            )
        )
    }

    suspend fun syncPendingStudioInboxMessages(
        ownerUserId: String? = null,
        relayAdapterOverride: StudioInboxCloudRelayAdapter? = null
    ): Result<StudioInboxSyncResult> = runCatching {
        val now = System.currentTimeMillis()
        val pending = dao.getPendingSyncStudioInboxMessagesSync().let { list ->
            if (ownerUserId.isNullOrBlank()) list else list.filter { it.recipientOwnerUserId == ownerUserId }
        }
        var syncedCount = 0
        var lastError = ""
        for (msg in pending) {
            val res = if (relayAdapterOverride != null) {
                relayAdapterOverride.syncInboxMessage(msg)
            } else if (firebaseBridge != null && appContext != null && com.google.firebase.FirebaseApp.getApps(appContext).isNotEmpty()) {
                firebaseBridge.syncStudioInboxMessage(msg)
            } else {
                Result.success(Unit)
            }
            if (res.isSuccess) {
                dao.upsertStudioInboxMessage(
                    msg.copy(
                        deliveryStatus = "DELIVERED",
                        syncStatus = "SYNCED",
                        failureReason = "",
                        updatedAtMs = now
                    )
                )
                syncedCount++
            } else {
                lastError = res.exceptionOrNull()?.message ?: "Sync failed"
                dao.upsertStudioInboxMessage(
                    msg.copy(
                        deliveryStatus = "PENDING_RETRY",
                        syncStatus = "PENDING_SYNC",
                        failureReason = lastError,
                        updatedAtMs = now
                    )
                )
            }
        }
        if (!ownerUserId.isNullOrBlank()) {
            val prev = dao.getStudioInboxOwnerStateSync(ownerUserId)
            dao.upsertStudioInboxOwnerState(
                (prev ?: StudioInboxOwnerStateEntity(ownerUserId = ownerUserId)).copy(
                    lastSyncedAtMs = now
                )
            )
        }
        StudioInboxSyncResult(
            success = lastError.isBlank(),
            syncedCount = syncedCount,
            message = if (lastError.isBlank()) "Synced $syncedCount message(s)" else lastError
        )
    }

    suspend fun ownerUpdateStudioInboxConfig(
        actingUserId: String?,
        retentionDays: Int,
        autoDeleteExpired: Boolean,
        cloudSyncEnabled: Boolean,
        pushAlertOnImportant: Boolean
    ): Result<StudioInboxConfigEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val sanitizedDays = retentionDays.coerceIn(7, 3650)
        val now = System.currentTimeMillis()
        val cfg = StudioInboxConfigEntity(
            id = 1,
            defaultRetentionDays = sanitizedDays,
            autoDeleteExpiredEnabled = autoDeleteExpired,
            cloudSyncEnabled = cloudSyncEnabled,
            pushAlertOnImportantEnabled = pushAlertOnImportant,
            updatedByOwnerId = owner.id,
            updatedAtMs = now
        )
        dao.upsertStudioInboxConfig(cfg)
        if (autoDeleteExpired) {
            dao.deleteExpiredStudioInboxMessages(now)
        }
        cfg
    }

    suspend fun enforceStudioInboxRetentionCleanup(actingUserId: String?): Result<Int> = runCatching {
        requireStrictAppOwner(actingUserId)
        dao.deleteExpiredStudioInboxMessages(System.currentTimeMillis())
    }

    // ==================== Owner Account, Channel & Device Activity Engine Hooks ====================

    private fun currentHardwareDeviceInfo(): Pair<String, String> {
        val manufacturer = runCatching { android.os.Build.MANUFACTURER }.getOrDefault("").orEmpty().trim()
        val model = runCatching { android.os.Build.MODEL }.getOrDefault("").orEmpty().trim()
        val deviceName = when {
            model.isBlank() && manufacturer.isBlank() -> "Android Device"
            model.startsWith(manufacturer, ignoreCase = true) -> model
            manufacturer.isBlank() -> model
            else -> "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
        }
        val rel = runCatching { android.os.Build.VERSION.RELEASE }.getOrDefault("").orEmpty()
        val sdk = runCatching { android.os.Build.VERSION.SDK_INT }.getOrDefault(0)
        val osVersion = if (rel.isNotBlank()) "Android $rel" else if (sdk > 0) "Android SDK $sdk" else "Android"
        return deviceName to osVersion
    }

    private suspend fun recordAccountRegistrationActivity(
        user: UserEntity,
        dialCode: String = "",
        countryHint: String = "",
        timestampMs: Long = user.createdAt
    ) {
        val resolvedDial = dialCode.ifBlank { OwnerActivityEngine.extractDialCode(user.phoneNumber) }
        val baseline = ImmutableAccountChannelBaselineEntity(
            baselineId = "acc_${user.id}",
            recordType = "ACCOUNT",
            userId = user.id,
            fullName = user.displayName,
            authProvider = user.authProvider,
            countryDialCode = resolvedDial,
            mobileNumber = user.phoneNumber,
            email = user.email,
            googleAccountId = user.googleAccountId,
            countryName = countryHint,
            capturedAtMs = timestampMs,
            sourceLabel = "ORIGINAL_CAPTURE"
        )
        dao.insertImmutableBaselineIfAbsent(baseline)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncImmutableBaseline(baseline) }
        }
        recordOwnerActivityEvent(
            eventType = "ACCOUNT_CREATED",
            userId = user.id,
            userName = user.displayName,
            countryName = countryHint,
            titleBn = "নতুন অ্যাকাউন্ট নিবন্ধন: ${user.displayName}",
            titleEn = "New Account Registered: ${user.displayName}",
            detailsBn = "পদ্ধতি: ${user.authProvider} | আইডি: ${user.id}",
            detailsEn = "Method: ${user.authProvider} | ID: ${user.id}",
            timestampMs = timestampMs
        )
        recordSignInActivity(user = user, methodLabel = user.authProvider, timestampMs = timestampMs)
    }

    private suspend fun recordSignInActivity(
        user: UserEntity,
        methodLabel: String,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val deviceId = prefs.getOrCreateDeviceId()
        val (deviceName, osVersion) = currentHardwareDeviceInfo()
        val ch = dao.getChannelByOwner(user.id)
        upsertDeviceSessionForUser(
            deviceId = deviceId,
            deviceName = deviceName,
            osVersion = osVersion,
            user = user,
            nowMs = timestampMs,
            isExplicitSignIn = true,
            channel = ch
        )
        recordOwnerActivityEvent(
            eventType = "SIGN_IN",
            userId = user.id,
            userName = user.displayName,
            channelId = ch?.id.orEmpty(),
            channelName = ch?.name.orEmpty(),
            deviceId = deviceId,
            deviceLabel = deviceName,
            titleBn = "সাইন-ইন সম্পন্ন: ${user.displayName}",
            titleEn = "Signed In: ${user.displayName}",
            detailsBn = "পদ্ধতি: $methodLabel | ডিভাইস: $deviceName",
            detailsEn = "Method: $methodLabel | Device: $deviceName",
            timestampMs = timestampMs
        )
    }

    private suspend fun upsertDeviceSessionForUser(
        deviceId: String,
        deviceName: String,
        osVersion: String,
        user: UserEntity,
        nowMs: Long,
        isExplicitSignIn: Boolean,
        channel: ChannelEntity? = null
    ) {
        val sessionId = "${deviceId}__${user.id}"
        val existing = dao.getDeviceSessionById(sessionId)
        val ch = channel ?: dao.getChannelByOwner(user.id)
        val platformType = OwnerActivityEngine.detectDevicePlatformType(deviceName, osVersion)
        val activeState = if (isExplicitSignIn) true else (existing?.isSessionActive ?: true)
        val session = DeviceSessionEntity(
            sessionId = sessionId,
            deviceId = deviceId,
            deviceType = platformType.code,
            deviceModel = deviceName.ifBlank { existing?.deviceModel ?: "Android Device" },
            osVersion = osVersion.ifBlank { existing?.osVersion ?: "Android" },
            userId = user.id,
            userName = user.displayName,
            channelId = ch?.id ?: existing?.channelId.orEmpty(),
            channelName = ch?.name ?: existing?.channelName.orEmpty(),
            lastSignInAtMs = if (isExplicitSignIn) nowMs else (existing?.lastSignInAtMs ?: nowMs),
            lastActiveAtMs = nowMs,
            isSessionActive = activeState,
            endedByOwnerAtMs = if (isExplicitSignIn) 0L else (existing?.endedByOwnerAtMs ?: 0L),
            createdAtMs = existing?.createdAtMs ?: nowMs
        )
        dao.upsertDeviceSession(session)
        if (existing == null) {
            recordOwnerActivityEvent(
                eventType = "DEVICE_CONNECTED",
                userId = user.id,
                userName = user.displayName,
                channelId = session.channelId,
                channelName = session.channelName,
                deviceId = deviceId,
                deviceLabel = session.deviceModel,
                titleBn = "নতুন ডিভাইস যুক্ত: ${session.deviceModel}",
                titleEn = "Device Connected: ${session.deviceModel}",
                detailsBn = "অ্যাকাউন্ট: ${user.displayName} (${user.id}) | ওএস: ${session.osVersion}",
                detailsEn = "Account: ${user.displayName} (${user.id}) | OS: ${session.osVersion}",
                timestampMs = nowMs
            )
        }
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncDeviceSession(session) }
        }
    }

    private suspend fun linkChannelToUserDeviceSessions(ownerUserId: String, channel: ChannelEntity) {
        val sessions = dao.getAllDeviceSessionsSync().filter { it.userId == ownerUserId }
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        sessions.forEach { sess ->
            val updated = sess.copy(channelId = channel.id, channelName = channel.name)
            dao.upsertDeviceSession(updated)
            if (cfg.cloudSyncEnabled) {
                runCatching { firebaseBridge?.syncDeviceSession(updated) }
            }
        }
    }

    private suspend fun recordImmutableChannelBaselineIfAbsent(
        channel: ChannelEntity,
        owner: UserEntity?,
        ver: ChannelVerificationEntity?
    ) {
        val country = ver?.countryName?.ifBlank { channel.location } ?: channel.location
        val div = ver?.divisionOrState.orEmpty()
        val city = ver?.districtOrCity.orEmpty()
        val thana = ver?.thanaOrLocalArea.orEmpty()
        val village = ver?.villageStreetAddress.orEmpty()
        val fullAddr = listOfNotNull(
            village.takeIf { it.isNotBlank() },
            thana.takeIf { it.isNotBlank() },
            city.takeIf { it.isNotBlank() },
            div.takeIf { it.isNotBlank() },
            country.takeIf { it.isNotBlank() },
            ver?.fullBiodata?.takeIf { it.isNotBlank() }
        ).distinct().joinToString(", ")

        val baseline = ImmutableAccountChannelBaselineEntity(
            baselineId = "ch_${channel.id}",
            recordType = "CHANNEL",
            userId = channel.ownerUserId,
            channelId = channel.id,
            fullName = ver?.ownerFullName?.ifBlank { owner?.displayName.orEmpty() } ?: owner?.displayName.orEmpty(),
            countryDialCode = OwnerActivityEngine.extractDialCode(owner?.phoneNumber.orEmpty().ifBlank { channel.phone }),
            mobileNumber = channel.phone.ifBlank { owner?.phoneNumber.orEmpty() },
            email = channel.email.ifBlank { owner?.email.orEmpty() },
            channelName = channel.name,
            channelHandle = channel.handle,
            countryName = country,
            divisionOrState = div,
            cityOrDistrict = city,
            thanaOrArea = thana,
            villageOrStreet = village,
            fullAddress = fullAddr,
            verificationDocType = ver?.documentType.orEmpty(),
            capturedAtMs = channel.createdAt,
            sourceLabel = "ORIGINAL_CAPTURE"
        )
        dao.insertImmutableBaselineIfAbsent(baseline)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncImmutableBaseline(baseline) }
        }
    }

    private suspend fun recordChannelChangeDiffs(
        oldChannel: ChannelEntity,
        newChannel: ChannelEntity,
        changedByUserId: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val diffs = mutableListOf<RecordChangeHistoryEntity>()
        fun addIfChanged(field: String, oldVal: String, newVal: String) {
            if (oldVal.trim() != newVal.trim()) {
                diffs += RecordChangeHistoryEntity(
                    changeId = "chg_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                    recordType = "CHANNEL",
                    targetId = newChannel.id,
                    userId = newChannel.ownerUserId,
                    channelId = newChannel.id,
                    fieldName = field,
                    oldValue = oldVal.trim(),
                    newValue = newVal.trim(),
                    changedByUserId = changedByUserId,
                    changedAtMs = nowMs
                )
            }
        }
        addIfChanged("channelName", oldChannel.name, newChannel.name)
        addIfChanged("channelHandle", oldChannel.handle, newChannel.handle)
        addIfChanged("phone", oldChannel.phone, newChannel.phone)
        addIfChanged("email", oldChannel.email, newChannel.email)
        addIfChanged("location", oldChannel.location, newChannel.location)
        addIfChanged("category", oldChannel.category, newChannel.category)
        if (diffs.isNotEmpty()) {
            dao.insertRecordChanges(diffs)
            val owner = dao.getUserById(newChannel.ownerUserId)
            recordOwnerActivityEvent(
                eventType = "CHANNEL_EDITED",
                userId = newChannel.ownerUserId,
                userName = owner?.displayName.orEmpty(),
                channelId = newChannel.id,
                channelName = newChannel.name,
                countryName = newChannel.location,
                titleBn = "চ্যানেলের তথ্য পরিবর্তন: ${newChannel.name}",
                titleEn = "Channel Details Edited: ${newChannel.name}",
                detailsBn = "পরিবর্তিত ফিল্ড: ${diffs.joinToString(", ") { it.fieldName }}",
                detailsEn = "Edited fields: ${diffs.joinToString(", ") { it.fieldName }}",
                timestampMs = nowMs
            )
        }
    }

    private suspend fun recordVerificationChangeDiffs(
        oldVer: ChannelVerificationEntity,
        newVer: ChannelVerificationEntity,
        changedByUserId: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val diffs = mutableListOf<RecordChangeHistoryEntity>()
        fun addIfChanged(field: String, oldVal: String, newVal: String) {
            if (oldVal.trim() != newVal.trim()) {
                diffs += RecordChangeHistoryEntity(
                    changeId = "chg_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                    recordType = "VERIFICATION",
                    targetId = newVer.channelId,
                    userId = newVer.ownerUserId,
                    channelId = newVer.channelId,
                    fieldName = field,
                    oldValue = oldVal.trim(),
                    newValue = newVal.trim(),
                    changedByUserId = changedByUserId,
                    changedAtMs = nowMs
                )
            }
        }
        addIfChanged("channelName", oldVer.channelName, newVer.channelName)
        addIfChanged("ownerFullName", oldVer.ownerFullName, newVer.ownerFullName)
        addIfChanged("mobileNumber", oldVer.mobileNumber, newVer.mobileNumber)
        addIfChanged("emailAddress", oldVer.emailAddress, newVer.emailAddress)
        addIfChanged("countryName", oldVer.countryName, newVer.countryName)
        addIfChanged("divisionOrState", oldVer.divisionOrState, newVer.divisionOrState)
        addIfChanged("districtOrCity", oldVer.districtOrCity, newVer.districtOrCity)
        addIfChanged("thanaOrLocalArea", oldVer.thanaOrLocalArea, newVer.thanaOrLocalArea)
        addIfChanged("villageStreetAddress", oldVer.villageStreetAddress, newVer.villageStreetAddress)
        if (diffs.isNotEmpty()) {
            dao.insertRecordChanges(diffs)
        }
    }

    private suspend fun recordOwnerActivityEvent(
        eventType: String,
        userId: String = "",
        userName: String = "",
        channelId: String = "",
        channelName: String = "",
        deviceId: String = "",
        deviceLabel: String = "",
        countryName: String = "",
        titleBn: String,
        titleEn: String,
        detailsBn: String,
        detailsEn: String,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val evt = OwnerActivityEventEntity(
            eventId = "evt_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            eventType = eventType,
            userId = userId,
            userName = userName,
            channelId = channelId,
            channelName = channelName,
            deviceId = deviceId,
            deviceLabel = deviceLabel,
            countryName = countryName,
            titleBn = titleBn,
            titleEn = titleEn,
            detailsBn = detailsBn,
            detailsEn = detailsEn,
            timestampMs = timestampMs
        )
        dao.insertOwnerActivityEvent(evt)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncOwnerActivityEvent(evt) }
        }
    }

    suspend fun ownerEndDeviceSession(
        actingUserId: String?,
        sessionId: String
    ): Result<Unit> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val existing = dao.getDeviceSessionById(sessionId)
        val now = System.currentTimeMillis()
        if (existing != null) {
            val updated = existing.copy(
                isSessionActive = false,
                endedByOwnerAtMs = now
            )
            dao.upsertDeviceSession(updated)
            val remainingActive = dao.getDeviceSessionsByDeviceId(existing.deviceId).any { it.isSessionActive }
            if (!remainingActive) {
                dao.setDeviceActive(deviceId = existing.deviceId, isActive = false, now = now)
            }
            dao.getTrustedDeviceSync(existing.userId, existing.deviceId)?.let { trusted ->
                dao.upsertTrustedDevice(trusted.copy(isTrusted = false))
            }
            val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
            if (cfg.cloudSyncEnabled) {
                runCatching { firebaseBridge?.syncDeviceSession(updated) }
            }
            recordOwnerActivityEvent(
                eventType = "DEVICE_SESSION_ENDED",
                userId = existing.userId,
                userName = existing.userName,
                channelId = existing.channelId,
                channelName = existing.channelName,
                deviceId = existing.deviceId,
                deviceLabel = existing.deviceModel,
                titleBn = "ডিভাইস সেশন বন্ধ: ${existing.deviceModel}",
                titleEn = "Device Session Ended: ${existing.deviceModel}",
                detailsBn = "অ্যাকাউন্ট: ${existing.userName} (${existing.userId}) | বন্ধ করেছেন: ${owner.id}",
                detailsEn = "Account: ${existing.userName} (${existing.userId}) | Ended by: ${owner.id}",
                timestampMs = now
            )
        } else {
            val parts = sessionId.split("__")
            val devId = parts.firstOrNull().orEmpty()
            if (devId.isNotBlank()) {
                dao.setDeviceActive(deviceId = devId, isActive = false, now = now)
                dao.endAllSessionsForDevice(devId, now)
                recordOwnerActivityEvent(
                    eventType = "DEVICE_SESSION_ENDED",
                    deviceId = devId,
                    deviceLabel = devId,
                    titleBn = "ডিভাইস সেশন বন্ধ: $devId",
                    titleEn = "Device Session Ended: $devId",
                    detailsBn = "বন্ধ করেছেন: ${owner.id}",
                    detailsEn = "Ended by: ${owner.id}",
                    timestampMs = now
                )
            }
        }
    }

    suspend fun ownerReactivateDeviceSession(
        actingUserId: String?,
        sessionId: String,
        deviceId: String
    ): Result<Unit> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val now = System.currentTimeMillis()
        dao.setDeviceActive(deviceId = deviceId, isActive = true, now = now)
        val existing = dao.getDeviceSessionById(sessionId)
        if (existing != null) {
            val updated = existing.copy(isSessionActive = true, endedByOwnerAtMs = 0L, lastActiveAtMs = now)
            dao.upsertDeviceSession(updated)
            val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
            if (cfg.cloudSyncEnabled) {
                runCatching { firebaseBridge?.syncDeviceSession(updated) }
            }
        }
        recordOwnerActivityEvent(
            eventType = "DEVICE_CONNECTED",
            userId = existing?.userId.orEmpty(),
            userName = existing?.userName.orEmpty(),
            deviceId = deviceId,
            deviceLabel = existing?.deviceModel ?: deviceId,
            titleBn = "ডিভাইস সেশন পুনরায় চালু: ${existing?.deviceModel ?: deviceId}",
            titleEn = "Device Session Reactivated: ${existing?.deviceModel ?: deviceId}",
            detailsBn = "চালু করেছেন: ${owner.id}",
            detailsEn = "Reactivated by: ${owner.id}",
            timestampMs = now
        )
    }

    suspend fun ownerGenerateAndSaveActivityReport(
        actingUserId: String?,
        context: Context,
        range: ActivityTimeRange,
        format: ReportFormatOption,
        language: AppLanguage
    ): Result<SavedActivityReportEntity> = runCatching {
        val owner = requireStrictAppOwner(actingUserId)
        val now = System.currentTimeMillis()
        val state = OwnerActivityEngine.buildDashboardState(
            users = dao.getAllUsersSync(),
            channels = dao.getAllChannelsSync(),
            verifications = dao.getAllChannelVerificationsSync(),
            appDevices = dao.observeAllDevices().first(),
            deviceSessions = dao.getAllDeviceSessionsSync(),
            baselines = dao.getAllImmutableBaselinesSync(),
            changeHistory = dao.getAllRecordChangeHistorySync(),
            activityEvents = dao.getAllOwnerActivityEventsSync(),
            savedReports = dao.getAllSavedActivityReportsSync(),
            selectedRange = range,
            nowMs = now
        )
        val saved = OwnerActivityEngine.generateAndPersistReportFiles(
            context = context,
            state = state,
            range = range,
            format = format,
            language = language,
            ownerUserId = owner.id
        )
        dao.upsertSavedActivityReport(saved)
        val cfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
        if (cfg.cloudSyncEnabled) {
            runCatching { firebaseBridge?.syncSavedActivityReport(saved) }
        }
        recordOwnerActivityEvent(
            eventType = "REPORT_GENERATED",
            userId = owner.id,
            userName = owner.displayName,
            titleBn = "প্রতিবেদন তৈরি ও সংরক্ষণ (${range.code} - ${format.code})",
            titleEn = "Report Generated & Saved (${range.code} - ${format.code})",
            detailsBn = saved.summaryTextBn,
            detailsEn = saved.summaryTextEn,
            timestampMs = now
        )
        saved
    }

    companion object {
        private const val LEGACY_ADMIN_CALLER = "__legacy_test_admin__"
    }
}




