package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.activity.*
import com.example.ai.*
import com.example.animation.CountryAnimationResolver
import com.example.animation.SupportedCountryCatalog
import com.example.auth.*
import com.google.firebase.FirebaseApp
import com.example.cloud.CloudHealthSnapshot
import com.example.cloud.ExternalSearchCredentials
import com.example.cloud.ExternalSearchStatus
import com.example.cloud.FirestoreCloudBridge
import com.example.cloud.GoogleAccountLaunchMode
import com.example.cloud.GoogleSignInHelper
import com.example.cloud.GoogleSignInOutcome
import com.example.cloud.StorageUploadOutcome
import com.example.cloud.StorageUploadService
import com.example.data.local.*
import com.example.data.repository.AdPlaybackEventType
import com.example.data.repository.MonthlyBatchPrepareResult
import com.example.data.repository.TimeManagementRepository
import com.example.data.repository.TuboxNotificationHelper
import com.example.data.repository.TuboxRepository
import com.example.inactive.*
import com.example.inbox.*
import com.example.live.*
import com.example.localization.InactiveChannelLocalization
import com.example.localization.OwnerActivityStrings
import com.example.localization.TimeManagementStrings
import com.example.localization.TuboxStrings
import com.example.model.*
import com.example.monetization.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class MobileOtpUiState(
    val isSendingOtp: Boolean = false,
    val isSubmitting: Boolean = false,
    val otpSent: Boolean = false,
    val isGatewayUnconfigured: Boolean = false,
    val normalizedPhone: String = "",
    val selectedChannel: OtpDeliveryChannel = OtpDeliveryChannel.SMS,
    val selectedCountryIso: String = "BD",
    val availableChannels: List<OtpDeliveryChannel> = listOf(OtpDeliveryChannel.SMS),
    val primaryChannel: OtpDeliveryChannel? = OtpDeliveryChannel.SMS,
    val resendCooldownSeconds: Int = 0,
    val expiresAtMs: Long = 0L,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val autoDetectedCode: String = ""
)

data class MobileLoginChallengeState(
    val required: Boolean = false,
    val normalizedPhone: String = "",
    val countryIso: String = "BD",
    val dialCode: String = "+880",
    val selectedChannel: OtpDeliveryChannel = OtpDeliveryChannel.SMS,
    val availableChannels: List<OtpDeliveryChannel> = listOf(OtpDeliveryChannel.SMS),
    val isSendingOtp: Boolean = false,
    val otpSent: Boolean = false,
    val isVerifying: Boolean = false,
    val resendCooldownSeconds: Int = 0,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

data class AuthWelcomeEvent(
    val displayName: String,
    val permanentId: String,
    val methodLabel: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class TuboxViewModel(application: Application) : AndroidViewModel(application) {
    private val db = TuboxDatabase.getInstance(application)
    private val prefs = UserPreferencesDataStore(application)
    private val notifier = TuboxNotificationHelper(application)
    private val aiKeyStore = AiSecureKeyStore(application)
    private val googleSignInHelper = GoogleSignInHelper(application)
    private val firebaseBridge = FirestoreCloudBridge(application)
    private val storageService = StorageUploadService(application, googleSignInHelper)
    private val isFirebaseConfigured = runCatching {
        FirebaseApp.getApps(application).isNotEmpty()
    }.getOrDefault(false)
    val repository = TuboxRepository(
        dao = db.tuboxDao(),
        prefs = prefs,
        notifier = notifier,
        aiKeyStore = aiKeyStore,
        aiAssistantGateway = if (isFirebaseConfigured) FirebaseAiLogicGateway() else PlaceholderGeminiAssistantGateway(),
        firebaseBridge = firebaseBridge,
        storageService = storageService,
        appContext = application
    )
    val timeManagementRepository = TimeManagementRepository(
        tmDao = db.timeManagementDao(),
        tuboxDao = db.tuboxDao(),
        notifier = notifier,
        firebaseBridge = firebaseBridge
    )

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    val language: StateFlow<AppLanguage> = repository.language
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppLanguage.ENGLISH)

    val themeMode: StateFlow<AppThemeMode> = repository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.LIGHT)

    val channelBackgroundStyle: StateFlow<ChannelBackgroundStyle> = repository.channelBackgroundStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChannelBackgroundStyle.DEFAULT)

    val videoResolution: StateFlow<VideoResolutionOption> = repository.videoResolution
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VideoResolutionOption.AUTO)

    val textScale: StateFlow<AppTextScale> = repository.textScale
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppTextScale.MEDIUM)

    val appBrightness: StateFlow<Float> = repository.appBrightness
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val userSettings: StateFlow<TuboxUserSettingsState> = repository.userSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TuboxUserSettingsState())

    val animationSettings: Flow<YouDvdAnimationSettingsState> = repository.animationSettings

    val countryAnimationEvents: StateFlow<List<CountryAnimationEventEntity>> = repository.countryAnimationEvents
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val channelLogoHistory: StateFlow<List<ChannelLogoHistoryEntity>> = repository.channelLogoHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val brandAnimationSnapshots: StateFlow<List<BrandAnimationSnapshotEntity>> = repository.brandAnimationSnapshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val brandControlStatus: StateFlow<BrandControlOperationState> = repository.brandControlStatus

    private val _brandStatusErrorOverride = MutableStateFlow<BrandControlOperationState?>(null)
    val effectiveBrandControlStatus: StateFlow<BrandControlOperationState> =
        combine(brandControlStatus, _brandStatusErrorOverride) { repoState, overrideState ->
            overrideState ?: repoState
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BrandControlOperationState.Idle)

    private val _viewerCountryCode = MutableStateFlow(CountryAnimationResolver.detectViewerCountryCode(application))
    val viewerCountryCode: StateFlow<String> = _viewerCountryCode.asStateFlow()

    val platformConfig: StateFlow<PlatformConfigEntity> = repository.platformConfig
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlatformConfigEntity())

    val simpleVideoConfig: StateFlow<SimpleVideoConfigEntity> = repository.simpleVideoConfig
        .stateIn(viewModelScope, SharingStarted.Eagerly, SimpleVideoConfigEntity(id = 1))

    val videoCategories: StateFlow<List<VideoCategoryEntity>> = repository.videoCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeVideoCategories: StateFlow<List<VideoCategoryEntity>> = videoCategories
        .map { cats -> cats.filter { it.isActive } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortsSystemConfig: StateFlow<ShortsSystemConfigEntity> = repository.shortsSystemConfig
        .stateIn(viewModelScope, SharingStarted.Eagerly, ShortsSystemConfigEntity(id = 1))

    val shortsAdLibrary: StateFlow<List<ShortsAdLibraryEntity>> = repository.shortsAdLibrary
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortsChannelAdAssignments: StateFlow<List<ShortsChannelAdAssignmentEntity>> = repository.shortsChannelAdAssignments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortsEffectItems: StateFlow<List<ShortsEffectItemEntity>> = repository.shortsEffectItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortsAiRecommendations: StateFlow<List<ShortsAiRecommendationEntity>> = repository.shortsAiRecommendations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortsManagementAuditLogs: StateFlow<List<ShortsManagementAuditLogEntity>> = repository.shortsManagementAuditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentUserId: StateFlow<String?> = repository.currentUserId
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val currentUser: StateFlow<UserEntity?> = currentUserId.flatMapLatest { uid ->
        if (uid == null) flowOf(null) else repository.observeUser(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val myChannel: StateFlow<ChannelEntity?> = currentUserId.flatMapLatest { uid ->
        if (uid == null) flowOf(null) else repository.observeChannelByOwner(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allVideos: StateFlow<List<VideoEntity>> = repository.allVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allChannels: StateFlow<List<ChannelEntity>> = repository.allChannels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortsManagementAnalytics: StateFlow<ShortsManagementAnalyticsSummary> = combine(
        allVideos,
        repository.allCommentVideoIds,
        shortsAdLibrary,
        shortsChannelAdAssignments
    ) { videos, commentVideoIds, ads, assignments ->
        val commentMap = commentVideoIds.groupingBy { it }.eachCount()
        ShortsAdDecisionEngine.computeShortsManagementAnalytics(videos, commentMap, ads, assignments)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ShortsManagementAnalyticsSummary())

    val allPlaylists: StateFlow<List<PlaylistEntity>> = repository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allUsers: StateFlow<List<UserEntity>> = repository.allUsers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inactiveChannelPolicy: StateFlow<InactiveChannelPolicyEntity> = repository.inactiveChannelPolicy
        .stateIn(viewModelScope, SharingStarted.Eagerly, InactiveChannelPolicyEntity(id = 1))

    val inactiveChannelMessageLogs: StateFlow<List<InactiveChannelMessageLogEntity>> = repository.inactiveChannelMessageLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inactiveChannelJobs: StateFlow<List<InactiveChannelJobQueueEntity>> = repository.inactiveChannelJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deletedChannelAudits: StateFlow<List<DeletedChannelAuditEntity>> = repository.deletedChannelAudits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _inactiveServerProbeStatus = MutableStateFlow<ServerDispatchResult?>(null)
    val inactiveServerProbeStatus: StateFlow<ServerDispatchResult?> = _inactiveServerProbeStatus.asStateFlow()

    val channelInactivitySnapshots: StateFlow<List<ChannelInactivitySnapshot>> = combine(
        allChannels,
        allUsers,
        allVideos,
        repository.allWithdrawals,
        inactiveChannelPolicy
    ) { channels, users, videos, withdrawals, policy ->
        val usersMap = users.associateBy { it.id }
        val videosMap = videos.groupBy { it.channelId }
        val pendingWMap = withdrawals
            .filter { it.status == WithdrawalStatus.PENDING }
            .groupingBy { it.channelId }
            .eachCount()
        channels.map { ch ->
            InactiveChannelEngine.buildChannelSnapshot(
                channel = ch,
                ownerUser = usersMap[ch.ownerUserId],
                channelVideos = videosMap[ch.id].orEmpty(),
                pendingWithdrawalCount = pendingWMap[ch.id] ?: 0,
                policy = policy
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inactiveDashboardMetrics: StateFlow<InactiveDashboardMetrics> = combine(
        channelInactivitySnapshots,
        inactiveChannelPolicy,
        deletedChannelAudits
    ) { snapshots, policy, audits ->
        InactiveChannelEngine.buildDashboardMetrics(snapshots, policy, audits.size)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        InactiveDashboardMetrics(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.0)
    )

    val allStudioInboxMessages: StateFlow<List<StudioInboxMessageEntity>> = repository.allStudioInboxMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studioInboxConfig: StateFlow<StudioInboxConfigEntity> = repository.studioInboxConfig
        .stateIn(viewModelScope, SharingStarted.Eagerly, StudioInboxConfigEntity(id = 1))

    val myStudioInboxMessages: StateFlow<List<StudioInboxMessageEntity>> = currentUserId.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) flowOf(emptyList()) else repository.observeStudioInboxMessagesForOwner(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myStudioInboxOwnerState: StateFlow<StudioInboxOwnerStateEntity?> = currentUserId.flatMapLatest { uid ->
        if (uid.isNullOrBlank()) flowOf(null) else repository.observeStudioInboxOwnerState(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val studioInboxCounts: StateFlow<StudioInboxFilterCounts> = myStudioInboxMessages
        .map { StudioInboxEngine.computeCounts(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioInboxFilterCounts())

    val studioInboxUnreadCount: StateFlow<Int> = studioInboxCounts
        .map { it.unread }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    init {
        InactiveChannelDailyJobService.scheduleDailyCheck(application)
        viewModelScope.launch {
            runCatching { repository.runAutomatedDailyInactiveChannelSweep(forceNow = false) }
        }
    }

    val liveBroadcasts: StateFlow<List<LiveBroadcastEntity>> = repository.allLiveBroadcasts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLiveParticipants: StateFlow<List<LiveParticipantEntity>> = repository.allLiveParticipants
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLiveInvitations: StateFlow<List<LiveInvitationEntity>> = repository.allLiveInvitations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLiveDistributions: StateFlow<List<LiveChannelDistributionEntity>> = repository.allLiveDistributions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sfuSessionState: StateFlow<SfuSessionState> = repository.sfuSignalingCoordinator.sessionState

    private val _selectedLiveRoomId = MutableStateFlow<String?>(null)
    val selectedLiveRoomId: StateFlow<String?> = _selectedLiveRoomId.asStateFlow()

    val liveGovernanceConfig: StateFlow<LiveGovernanceConfigEntity> = repository.liveGovernanceConfig
        .stateIn(viewModelScope, SharingStarted.Eagerly, LiveGovernanceConfigEntity(id = 1))

    val allChannelLivePermissions: StateFlow<List<ChannelLivePermissionEntity>> = repository.allChannelLivePermissions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val channelLivePermissionAudits: StateFlow<List<ChannelLivePermissionAuditEntity>> = repository.channelLivePermissionAudits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLiveRoleAssignments: StateFlow<List<LiveRoleAssignmentEntity>> = repository.allLiveRoleAssignments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLiveSharedMedia: StateFlow<List<LiveSharedMediaEntity>> = repository.allLiveSharedMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLiveRecordingPublishJobs: StateFlow<List<LiveRecordingPublishJobEntity>> = repository.allLiveRecordingPublishJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLiveJointPublishConsents: StateFlow<List<LiveJointPublishConsentEntity>> = repository.allLiveJointPublishConsents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveFeatureChangeLogs: StateFlow<List<LiveFeatureChangeLogEntity>> = repository.liveFeatureChangeLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveDiagnosticsRunning: StateFlow<Boolean> = repository.liveDiagnosticsRunning

    val liveFeatureHealthResults: StateFlow<List<LiveFeatureHealthResult>> = combine(
        repository.liveFeatureHealthResults,
        liveGovernanceConfig
    ) { inMemory, gov ->
        inMemory.ifEmpty { LiveDiagnosticJsonCodec.decode(gov.lastStatusCheckJson) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myLivePreSettings: StateFlow<LivePreSettingsEntity?> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(null) else repository.observeLivePreSettings(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeJointLiveCards: StateFlow<List<JointLiveCardModel>> = combine(
        liveBroadcasts,
        allLiveDistributions,
        allLiveParticipants,
        allChannels,
        platformConfig
    ) { broadcasts, dists, parts, channels, cfg ->
        LiveDistributionPlanner.buildActiveJointLiveCards(broadcasts, dists, parts, channels, cfg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myPendingLiveInvitations: StateFlow<List<LiveInvitationEntity>> = combine(
        allLiveInvitations,
        currentUserId,
        myChannel
    ) { invitations, uid, ch ->
        if (uid == null) emptyList()
        else invitations.filter {
            it.status == "PENDING" &&
                (it.invitedChannelOwnerUserId == uid || (ch != null && it.invitedChannelId == ch.id))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allNewsPromotions: StateFlow<List<NewsPromotionEntity>> = repository.allNewsPromotions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeNewsPromotions: StateFlow<List<NewsPromotionEntity>> = repository.activeNewsPromotions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val mySubscriptions: StateFlow<List<SubscriptionEntity>> = currentUserId.flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList()) else repository.observeUserSubscriptions(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myLikedVideoIds: StateFlow<List<String>> = currentUserId.flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList()) else repository.observeUserLikedVideoIds(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedShortSessionVideoId = MutableStateFlow<String?>(null)
    val selectedShortSessionVideoId: StateFlow<String?> = _selectedShortSessionVideoId.asStateFlow()

    val myMessages: StateFlow<List<MessageEntity>> = currentUserId.flatMapLatest { uid ->
        if (uid == null) flowOf(emptyList()) else repository.observeUserMessages(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myNotifications: StateFlow<List<NotificationEntity>> = currentUserId.flatMapLatest { uid ->
        repository.observeUserNotifications(uid ?: "ALL")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNotificationCount: StateFlow<Int> = myNotifications
        .map { items -> items.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val myPaymentAccounts: StateFlow<List<PaymentAccountEntity>> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(emptyList()) else repository.observePaymentAccounts(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myWithdrawals: StateFlow<List<WithdrawalEntity>> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(emptyList()) else repository.observeChannelWithdrawals(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paymentSystemConfig: StateFlow<PaymentSystemConfigEntity> = repository.paymentSystemConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PaymentSystemConfigEntity(id = 1))

    val myCreatorPayouts: StateFlow<List<CreatorPayoutTransactionEntity>> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(emptyList()) else repository.observeChannelPayouts(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myPaymentComplaints: StateFlow<List<PaymentComplaintEntity>> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(emptyList()) else repository.observeChannelPaymentComplaints(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCreatorPayouts: StateFlow<List<CreatorPayoutTransactionEntity>> = repository.allCreatorPayouts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPaymentComplaints: StateFlow<List<PaymentComplaintEntity>> = repository.allPaymentComplaints
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _creatorIncomeDashboard = MutableStateFlow<CreatorIncomeDashboard?>(null)
    val creatorIncomeDashboard: StateFlow<CreatorIncomeDashboard?> = _creatorIncomeDashboard.asStateFlow()

    private val _creatorIncomeDetails = MutableStateFlow<CreatorIncomeDetailsReport?>(null)
    val creatorIncomeDetails: StateFlow<CreatorIncomeDetailsReport?> = _creatorIncomeDetails.asStateFlow()

    private val _ownerPaymentOverview = MutableStateFlow<OwnerPaymentOverview?>(null)
    val ownerPaymentOverview: StateFlow<OwnerPaymentOverview?> = _ownerPaymentOverview.asStateFlow()

    private val _creatorPayoutSummaryList = MutableStateFlow<List<CreatorPayoutSummaryRow>>(emptyList())
    val creatorPayoutSummaryList: StateFlow<List<CreatorPayoutSummaryRow>> = _creatorPayoutSummaryList.asStateFlow()

    val mySupportMessages: StateFlow<List<SupportMessageEntity>> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(emptyList()) else repository.observeSupportMessages(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myChannelComments: StateFlow<List<CommentEntity>> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(emptyList()) else repository.observeChannelComments(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mySavedVideos: StateFlow<List<SavedVideoEntity>> = currentUserId.flatMapLatest { uid ->
        repository.observeSavedVideos(uid ?: "guest_local")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myDownloadedVideos: StateFlow<List<DownloadedVideoEntity>> = currentUserId.flatMapLatest { uid ->
        repository.observeDownloadedVideos(uid ?: "guest_local")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myWatchHistory: StateFlow<List<WatchEventEntity>> = currentUserId.flatMapLatest { uid ->
        repository.observeUserWatchHistory(uid ?: "guest_local")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myChannelVerification: StateFlow<ChannelVerificationEntity?> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(null) else repository.observeChannelVerification(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allChannelVerifications: StateFlow<List<ChannelVerificationEntity>> = repository.allChannelVerifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val channelVerificationControls: StateFlow<ChannelVerificationControlConfigEntity> =
        repository.channelVerificationControls
            .stateIn(viewModelScope, SharingStarted.Eagerly, ChannelVerificationControlConfigEntity(id = 1))

    val geoCountries: StateFlow<List<GeoCountryEntity>> = repository.geoCountries
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.example.util.GeoAddressCatalog.toRoomCountryEntities())

    val allWithdrawals: StateFlow<List<WithdrawalEntity>> = repository.allWithdrawals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPaymentAccounts: StateFlow<List<PaymentAccountEntity>> = repository.allPaymentAccounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paymentAuditLogs: StateFlow<List<PaymentAuditLogEntity>> = repository.paymentAuditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReports: StateFlow<List<ReportEntity>> = repository.allReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSupportMessages: StateFlow<List<SupportMessageEntity>> = repository.allSupportMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDevices: StateFlow<List<AppDeviceEntity>> = repository.allDevices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedActivityRange = MutableStateFlow(ActivityTimeRange.TODAY)
    val selectedActivityRange: StateFlow<ActivityTimeRange> = _selectedActivityRange.asStateFlow()

    val ownerActivityDashboardState: StateFlow<OwnerActivityDashboardState> = combine(
        combine(
            allUsers,
            allChannels,
            allChannelVerifications,
            allDevices,
            repository.allDeviceSessions
        ) { users, channels, verifications, devices, sessions ->
            ActivityCoreInputs(users, channels, verifications, devices, sessions)
        },
        combine(
            repository.allImmutableBaselines,
            repository.allRecordChangeHistory,
            repository.allOwnerActivityEvents,
            repository.allSavedActivityReports,
            _selectedActivityRange
        ) { baselines, changes, events, reports, range ->
            ActivityLogInputs(baselines, changes, events, reports, range)
        }
    ) { core, logs ->
        OwnerActivityEngine.buildDashboardState(
            users = core.users,
            channels = core.channels,
            verifications = core.verifications,
            appDevices = core.devices,
            deviceSessions = core.sessions,
            baselines = logs.baselines,
            changeHistory = logs.changes,
            activityEvents = logs.events,
            savedReports = logs.reports,
            selectedRange = logs.range
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OwnerActivityDashboardState())

    private data class ActivityCoreInputs(
        val users: List<UserEntity>,
        val channels: List<ChannelEntity>,
        val verifications: List<ChannelVerificationEntity>,
        val devices: List<AppDeviceEntity>,
        val sessions: List<DeviceSessionEntity>
    )

    private data class ActivityLogInputs(
        val baselines: List<ImmutableAccountChannelBaselineEntity>,
        val changes: List<RecordChangeHistoryEntity>,
        val events: List<OwnerActivityEventEntity>,
        val reports: List<SavedActivityReportEntity>,
        val range: ActivityTimeRange
    )

    val aiConfig: StateFlow<AiManagementConfigEntity> = repository.aiConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiManagementConfigEntity())

    val aiApiKeyStatus: StateFlow<AiApiKeyStatus> = repository.aiApiKeyStatus
    val externalSearchKeyStatus: StateFlow<AiApiKeyStatus> = repository.externalSearchKeyStatus

    val aiSettingPermissions: StateFlow<List<AiSettingPermissionEntity>> = repository.aiSettingPermissions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiActionLogs: StateFlow<List<AiActionLogEntity>> = repository.aiActionLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiChatMessages: StateFlow<List<AiChatMessageEntity>> = repository.aiChatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiFindings: StateFlow<List<AiModerationFindingEntity>> = repository.aiFindings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ownerAiInstructions: StateFlow<List<AiOwnerInstructionEntity>> = repository.ownerAiInstructions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aiReportSummary: StateFlow<AiReportSummary> = repository.aiReportSummary
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiReportSummary())

    val studioGlobalConfig: StateFlow<StudioGlobalConfigEntity> = repository.studioGlobalConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudioGlobalConfigEntity(id = 1))

    val allChannelStudioOverrides: StateFlow<List<ChannelStudioOverrideEntity>> = repository.allChannelStudioOverrides
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myChannelStudioSettings: StateFlow<ChannelStudioSettingsEntity?> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(null) else repository.observeChannelStudioSettings(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val myEffectiveStudioAccess: StateFlow<StudioEffectiveAccess> = myChannel.flatMapLatest { ch ->
        if (ch == null) {
            studioGlobalConfig.map { g ->
                StudioAccessResolver.resolve(g.masterStudioEnabled, g.disabledFeaturesCsv)
            }
        } else {
            repository.observeEffectiveStudioAccess(ch.id)
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        StudioAccessResolver.resolve(masterStudioEnabled = true, globalDisabledFeaturesCsv = "")
    )

    val myChannelCommunityPosts: StateFlow<List<CommunityPostEntity>> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(emptyList()) else repository.observeChannelCommunityPosts(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myPlaylists: StateFlow<List<PlaylistEntity>> = myChannel.flatMapLatest { ch ->
        if (ch == null) flowOf(emptyList()) else repository.observeChannelPlaylists(ch.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _studioDashboardSnapshot = MutableStateFlow<StudioDashboardSnapshot?>(null)
    val studioDashboardSnapshot: StateFlow<StudioDashboardSnapshot?> = _studioDashboardSnapshot.asStateFlow()

    val adPlatformConfig: StateFlow<AdPlatformConfigEntity> = repository.adPlatformConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdPlatformConfigEntity())

    val allAdPublishers: StateFlow<List<AdPublisherEntity>> = repository.allAdPublishers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAdCampaigns: StateFlow<List<AdCampaignEntity>> = repository.allAdCampaigns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myAdCampaigns: StateFlow<List<AdCampaignEntity>> = currentUserId.flatMapLatest { uid ->
        repository.observeUserAdCampaigns(uid ?: "guest_advertiser")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAdPackages: StateFlow<List<AdPackageEntity>> = repository.allAdPackages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val enabledAdPackages: StateFlow<List<AdPackageEntity>> = repository.enabledAdPackages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAdTypeConfigs: StateFlow<List<AdTypeConfigEntity>> = repository.allAdTypeConfigs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAdDailyMetrics: StateFlow<List<AdDailyMetricEntity>> = repository.allAdDailyMetrics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myAdDailyMetrics: StateFlow<List<AdDailyMetricEntity>> = currentUserId.flatMapLatest { uid ->
        repository.observeAdvertiserAdDailyMetrics(uid ?: "guest_advertiser")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adPaymentLogs: StateFlow<List<AdPaymentGatewayLogEntity>> = repository.adPaymentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allWatchEvents: StateFlow<List<WatchEventEntity>> = repository.allWatchEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val simpleVideoAnalytics: StateFlow<SimpleVideoAnalyticsSummary> = combine(
        allVideos,
        allWatchEvents
    ) { videos, events ->
        computeSimpleVideoAnalytics(videos = videos, watchEvents = events)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SimpleVideoAnalyticsSummary())

    private val _simpleUploadProgress = MutableStateFlow(SimpleVideoUploadProgressState())
    val simpleUploadProgress: StateFlow<SimpleVideoUploadProgressState> = _simpleUploadProgress.asStateFlow()

    private val _studioLongUploadProgress = MutableStateFlow(StudioLongUploadProgressState())
    val studioLongUploadProgress: StateFlow<StudioLongUploadProgressState> = _studioLongUploadProgress.asStateFlow()

    val allPromotionControls: StateFlow<List<PromotionControlEntity>> = repository.allPromotionControls
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentNotifications: StateFlow<List<NotificationEntity>> = repository.recentNotifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedAnalyticsRange = MutableStateFlow(OwnerAnalyticsRange.DAYS_30)
    val selectedAnalyticsRange: StateFlow<OwnerAnalyticsRange> = _selectedAnalyticsRange.asStateFlow()

    val intelligenceSnapshot: StateFlow<OwnerIntelligenceSnapshot> = combine(
        combine(allAdCampaigns, allAdDailyMetrics, allVideos, allChannels) { campaigns, metrics, videos, channels ->
            QuadData(campaigns, metrics, videos, channels)
        },
        combine(allWatchEvents, allPromotionControls, adPlatformConfig, selectedAnalyticsRange) { events, promos, adCfg, range ->
            QuadConfig(events, promos, adCfg, range)
        }
    ) { data, cfg ->
        repository.buildOwnerIntelligenceSnapshot(
            campaigns = data.campaigns,
            adMetrics = data.metrics,
            videos = data.videos,
            channels = data.channels,
            watchEvents = cfg.events,
            promoControls = cfg.promos,
            adConfig = cfg.adCfg,
            range = cfg.range
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OwnerIntelligenceSnapshot())

    private data class QuadData(
        val campaigns: List<AdCampaignEntity>,
        val metrics: List<AdDailyMetricEntity>,
        val videos: List<VideoEntity>,
        val channels: List<ChannelEntity>
    )

    private data class QuadConfig(
        val events: List<WatchEventEntity>,
        val promos: List<PromotionControlEntity>,
        val adCfg: AdPlatformConfigEntity,
        val range: OwnerAnalyticsRange
    )

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    val activeStories: StateFlow<List<StoryEntity>> = repository.activeStories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHomePromoAds: StateFlow<List<HomePromoAdEntity>> = repository.allHomePromoAds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchSystemConfig: StateFlow<SearchSystemConfigEntity> = repository.searchSystemConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchSystemConfigEntity(id = 1))

    val searchIndexEntries: StateFlow<List<SearchIndexEntryEntity>> = repository.searchIndexEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudActivityLogs: StateFlow<List<CloudActivityLogEntity>> = repository.cloudActivityLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeSearchRequest = MutableStateFlow(SearchQueryRequest())
    val activeSearchRequest: StateFlow<SearchQueryRequest> = _activeSearchRequest.asStateFlow()

    private val _searchResults = MutableStateFlow<List<SearchResultItem>>(emptyList())
    val searchResults: StateFlow<List<SearchResultItem>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _cloudHealthSnapshot = MutableStateFlow<CloudHealthSnapshot?>(null)
    val cloudHealthSnapshot: StateFlow<CloudHealthSnapshot?> = _cloudHealthSnapshot.asStateFlow()

    private val _isSigningInWithGoogle = MutableStateFlow(false)
    val isSigningInWithGoogle: StateFlow<Boolean> = _isSigningInWithGoogle.asStateFlow()

    private val _showNoGoogleAccountDialog = MutableStateFlow(false)
    val showNoGoogleAccountDialog: StateFlow<Boolean> = _showNoGoogleAccountDialog.asStateFlow()

    private val _pendingAutoResumeGoogleSignIn = MutableStateFlow(false)
    val pendingAutoResumeGoogleSignIn: StateFlow<Boolean> = _pendingAutoResumeGoogleSignIn.asStateFlow()

    private val _pendingGoogleLinkMode = MutableStateFlow(false)

    private val _googleAuthFeedbackMessage = MutableStateFlow<String?>(null)
    val googleAuthFeedbackMessage: StateFlow<String?> = _googleAuthFeedbackMessage.asStateFlow()

    private val _mobileOtpUiState = MutableStateFlow(MobileOtpUiState())
    val mobileOtpUiState: StateFlow<MobileOtpUiState> = _mobileOtpUiState.asStateFlow()
    private var otpCooldownJob: Job? = null

    private val _mobileLoginChallengeState = MutableStateFlow(MobileLoginChallengeState())
    val mobileLoginChallengeState: StateFlow<MobileLoginChallengeState> = _mobileLoginChallengeState.asStateFlow()

    private val _authWelcomeEvent = MutableStateFlow<AuthWelcomeEvent?>(null)
    val authWelcomeEvent: StateFlow<AuthWelcomeEvent?> = _authWelcomeEvent.asStateFlow()

    val authGovernanceConfig: StateFlow<AuthGovernanceConfigEntity> = repository.authGovernanceConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuthGovernanceConfigEntity(id = 1))

    val countryAuthRules: StateFlow<List<CountryAuthRuleEntity>> = repository.countryAuthRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val authOtpDeliveryLogs: StateFlow<List<AuthOtpDeliveryLogEntity>> = repository.authOtpDeliveryLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val authUsageCostReport: StateFlow<com.example.data.repository.AuthUsageCostReport> = combine(
        allUsers,
        authOtpDeliveryLogs
    ) { users, logs ->
        repository.buildRealAuthUsageReport(users, logs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.example.data.repository.AuthUsageCostReport())

    private val _isUploadingMediaToCloud = MutableStateFlow(false)
    val isUploadingMediaToCloud: StateFlow<Boolean> = _isUploadingMediaToCloud.asStateFlow()

    private val _shortUploadProgress = MutableStateFlow<ShortUploadProgressState>(ShortUploadProgressState.Idle)
    val shortUploadProgress: StateFlow<ShortUploadProgressState> = _shortUploadProgress.asStateFlow()

    private val shortUploadLock = java.util.concurrent.atomic.AtomicBoolean(false)

    val myShortDrafts: StateFlow<List<ShortDraftEntity>> = currentUserId.flatMapLatest { uid ->
        repository.observeUserShortDrafts(uid ?: "guest_local_draft")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val platformStats: StateFlow<PlatformStats> = repository.platformStats
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            PlatformStats(0, 0, 0, 0L, 0.0, 0, 0, 0, 0, 0)
        )

    // Personal Time Management & Owner Feature ON/OFF StateFlows
    val ownerTimeFeatures: StateFlow<Map<TimeManagementFeatureKey, Boolean>> =
        timeManagementRepository.ownerFeatureMap
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TimeManagementFeatureKey.defaultAllEnabledMap())

    val myTimeProfile: StateFlow<UserTimeManagementProfileEntity> = currentUserId.flatMapLatest { uid ->
        timeManagementRepository.observeUserProfile(uid ?: "guest_local")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserTimeManagementProfileEntity(userId = "guest_local"))

    val myTimeItems: StateFlow<List<UserTimeManagementItemEntity>> = currentUserId.flatMapLatest { uid ->
        timeManagementRepository.observeUserItems(uid ?: "guest_local")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myTimeDailyLogs: StateFlow<List<UserDailyTimeLogEntity>> = currentUserId.flatMapLatest { uid ->
        timeManagementRepository.observeActiveDailyLogs(uid ?: "guest_local")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myArchivedTimeLogs: StateFlow<List<UserDailyTimeLogEntity>> = currentUserId.flatMapLatest { uid ->
        timeManagementRepository.observeArchivedDailyLogs(uid ?: "guest_local")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myFocusSessions: StateFlow<List<UserFocusSessionEntity>> = currentUserId.flatMapLatest { uid ->
        timeManagementRepository.observeFocusSessions(uid ?: "guest_local")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mySevenDayTimeReport: StateFlow<SevenDayDashboardReport> = currentUserId.flatMapLatest { uid ->
        timeManagementRepository.observeSevenDayReport(uid ?: "guest_local")
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SevenDayDashboardReport(
            userId = "guest_local",
            todayDateKey = com.example.ai.TimeManagementEngine.epochDayToDateKey(
                com.example.ai.TimeManagementEngine.epochDayFromTimestampMs(System.currentTimeMillis())
            ),
            todayEpochDay = com.example.ai.TimeManagementEngine.epochDayFromTimestampMs(System.currentTimeMillis()),
            days = emptyList(),
            archivedDaysCount = 0,
            personalArchiveConsentEnabled = false,
            totalVideoWatchSeconds7d = 0L,
            totalScreenTimeSeconds7d = 0L,
            totalFocusMinutes7d = 0,
            totalStudyMinutes7d = 0,
            totalWorkMinutes7d = 0,
            totalRoutinesCompleted7d = 0,
            totalGoalsCompleted7d = 0,
            overallProgressPercent = 0
        )
    )

    private val _timeClockTickMs = MutableStateFlow(System.currentTimeMillis())
    private var focusTickerJob: Job? = null
    private val _focusTimerState = MutableStateFlow(FocusTimerUiState())
    val focusTimerState: StateFlow<FocusTimerUiState> = _focusTimerState.asStateFlow()

    val watchAccessDecision: StateFlow<WatchAccessDecision> = combine(
        ownerTimeFeatures,
        myTimeProfile,
        myTimeDailyLogs,
        myTimeItems,
        _timeClockTickMs
    ) { features, profile, logs, items, nowMs ->
        val todayKey = com.example.ai.TimeManagementEngine.epochDayToDateKey(
            com.example.ai.TimeManagementEngine.epochDayFromTimestampMs(nowMs)
        )
        val todayLog = logs.firstOrNull { it.dateKey == todayKey }
        val manualSlots = items.filter { it.itemType == TimeItemType.MANUAL_SLOT }
        com.example.ai.TimeManagementEngine.evaluateVideoAccess(
            ownerFeatures = features,
            profile = profile,
            todayLog = todayLog,
            manualBlockSlots = manualSlots,
            nowMs = nowMs
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WatchAccessDecision())

    init {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                _timeClockTickMs.value = System.currentTimeMillis()
            }
        }
        viewModelScope.launch {
            currentUserId.collectLatest { uid ->
                timeManagementRepository.enforceSevenDayRollingRetention(uid ?: "guest_local")
            }
        }
    }

    // Creator Analytics State
    private val _dailyReport = MutableStateFlow<PeriodAnalyticsReport?>(null)
    val dailyReport: StateFlow<PeriodAnalyticsReport?> = _dailyReport.asStateFlow()

    private val _weeklyReport = MutableStateFlow<PeriodAnalyticsReport?>(null)
    val weeklyReport: StateFlow<PeriodAnalyticsReport?> = _weeklyReport.asStateFlow()

    private val _monthlyReport = MutableStateFlow<PeriodAnalyticsReport?>(null)
    val monthlyReport: StateFlow<PeriodAnalyticsReport?> = _monthlyReport.asStateFlow()

    private val _customReport = MutableStateFlow<PeriodAnalyticsReport?>(null)
    val customReport: StateFlow<PeriodAnalyticsReport?> = _customReport.asStateFlow()

    private val _channelVideoAnalytics = MutableStateFlow<List<VideoAnalyticsReport>>(emptyList())
    val channelVideoAnalytics: StateFlow<List<VideoAnalyticsReport>> = _channelVideoAnalytics.asStateFlow()

    private val _validWatchHours = MutableStateFlow(0.0)
    val validWatchHours: StateFlow<Double> = _validWatchHours.asStateFlow()

    val monetizationConfig: StateFlow<MonetizationConfigEntity> =
        repository.monetizationConfig.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonetizationConfigEntity(id = 1))

    val monetizationLevels: StateFlow<List<MonetizationLevelEntity>> =
        repository.monetizationLevels.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monetizationApplications: StateFlow<List<MonetizationApplicationEntity>> =
        repository.monetizationApplications.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myChannelMonetizationSummary: StateFlow<ChannelMonetizationSummary?> =
        myChannel.flatMapLatest { ch ->
            if (ch == null) flowOf(null)
            else repository.observeChannelMonetizationSummary(ch.id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            myChannel.collectLatest { channel ->
                if (channel != null) {
                    refreshChannelAnalytics(channel.id)
                    refreshCreatorPaymentCenter(channel.id)
                } else {
                    _creatorIncomeDashboard.value = null
                    _creatorIncomeDetails.value = null
                }
            }
        }
        viewModelScope.launch {
            currentUser.collectLatest { user ->
                if (user != null && user.isAppOwner && !user.isAdmin) {
                    refreshOwnerPaymentCenter()
                }
            }
        }
        viewModelScope.launch {
            currentUserId.collectLatest { uid ->
                val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
                val model = Build.MODEL?.trim().orEmpty()
                val deviceName = when {
                    model.isBlank() && manufacturer.isBlank() -> "Android Device"
                    model.startsWith(manufacturer, ignoreCase = true) -> model
                    manufacturer.isBlank() -> model
                    else -> "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
                }
                val osVersion = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}"
                repository.registerOrHeartbeatDevice(
                    deviceName = deviceName,
                    osVersion = osVersion,
                    actingUserId = uid
                )
            }
        }
        viewModelScope.launch {
            repository.initializeAiSettingsRegistry()
            repository.autoReindexSearch()
            repository.startRealtimeCloudNewsAndConfigSync(viewModelScope)
        }
    }

    fun refreshChannelAnalytics(channelId: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val dayMs = 86_400_000L
            _dailyReport.value = repository.computePeriodReport(channelId, "Today (24h)", now - dayMs, now)
            _weeklyReport.value = repository.computePeriodReport(channelId, "Last 7 Days", now - dayMs * 7, now)
            _monthlyReport.value = repository.computePeriodReport(
                channelId,
                "Last 30 Days",
                now - dayMs * 30,
                now,
                includePreviousMonth = true
            )
            _channelVideoAnalytics.value = repository.computeChannelVideoAnalytics(channelId)
            val window = platformConfig.value.measurementWindowMonths
            _validWatchHours.value = repository.getValid12MonthWatchHours(channelId, window)
        }
    }

    fun loadCustomRangeReport(channelId: String, daysBackStart: Int, daysBackEnd: Int) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val dayMs = 86_400_000L
            val from = now - daysBackStart.toLong() * dayMs
            val to = now - daysBackEnd.toLong() * dayMs
            _customReport.value = repository.computePeriodReport(
                channelId,
                "Last $daysBackStart to $daysBackEnd days ago",
                minOf(from, to),
                maxOf(from, to)
            )
        }
    }

    private fun emitMessage(msg: String) {
        _toastMessages.tryEmit(msg)
    }

    fun notifySignInRequired(reason: String = "Please sign in to like, comment, share, or download videos.") {
        emitMessage(reason)
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.setLanguage(language)
            emitMessage("Language updated to ${language.englishName}")
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setChannelBackgroundStyle(style: ChannelBackgroundStyle) {
        viewModelScope.launch {
            repository.setChannelBackgroundStyle(style)
            emitMessage("Channel background: ${style.label}")
        }
    }

    fun setVideoResolution(resolution: VideoResolutionOption) {
        viewModelScope.launch {
            repository.setVideoResolution(resolution)
            emitMessage("Video resolution set to ${resolution.label}")
        }
    }

    fun setTextScale(scale: AppTextScale) {
        viewModelScope.launch {
            repository.setTextScale(scale)
        }
    }

    fun setAppBrightness(brightness: Float) {
        viewModelScope.launch {
            repository.setAppBrightness(brightness)
        }
    }

    fun updateUserSettings(transform: (TuboxUserSettingsState) -> TuboxUserSettingsState) {
        viewModelScope.launch {
            var enabledSmart = false
            repository.updateUserSettings { prev ->
                val next = transform(prev)
                enabledSmart = !prev.smartDownloadsEnabled && next.smartDownloadsEnabled
                next
            }
            if (enabledSmart) {
                triggerSmartDownloads()
            }
        }
    }

    fun clearMyWatchHistory() {
        viewModelScope.launch {
            repository.clearUserWatchHistory(currentUserId.value ?: "guest_local")
            emitMessage("Watch history cleared.")
        }
    }

    fun recordSearchQuery(query: String) {
        viewModelScope.launch {
            repository.recordSearchQuery(query)
        }
    }

    fun clearMySearchHistory() {
        viewModelScope.launch {
            repository.clearUserSearchHistory()
            emitMessage("Search history cleared.")
        }
    }

    fun triggerSmartDownloads() {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            val savedCount = repository.syncSmartDownloads(getApplication(), uid, videoResolution.value)
            if (savedCount > 0) {
                emitMessage("Smart Downloads: saved $savedCount recommended videos for offline playback.")
            }
        }
    }

    fun signInAsAppOwner(
        email: String,
        pin: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.signInAsAppOwner(email, pin, currentUserId.value)
                .onSuccess {
                    emitMessage("Unlocked YOU DVD Owner (${it.displayName})")
                    onSuccess()
                }
                .onFailure {
                    val errMsg = it.message ?: "Owner access denied"
                    emitMessage(errMsg)
                    onError(errMsg)
                }
        }
    }

    fun ownerUpdatePlatformConfig(config: PlatformConfigEntity) {
        viewModelScope.launch {
            repository.ownerUpdatePlatformConfig(currentUserId.value, config)
                .onSuccess {
                    myChannel.value?.id?.let { refreshChannelAnalytics(it) }
                    emitMessage("All Owner & Call Settings saved!")
                }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerUpdateHomeLiveFeedSettings(
        enabled: Boolean,
        frequency: Int,
        maxCards: Int,
        placementMode: String,
        approvalRequired: Boolean
    ) {
        viewModelScope.launch {
            repository.ownerUpdateHomeLiveFeedSettings(
                actingUserId = currentUserId.value,
                enabled = enabled,
                frequency = frequency,
                maxCards = maxCards,
                placementMode = placementMode,
                approvalRequired = approvalRequired
            )
                .onSuccess { emitMessage("হোম লাইভ ভিডিও ফিড সেটিংস সংরক্ষিত হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerUpdateHomeFeedArrangement(
        enabled: Boolean,
        shortsCount: Int,
        longsCount: Int,
        repeatEnabled: Boolean
    ) {
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerUpdateHomeFeedArrangement(
                actingUserId = currentUserId.value,
                enabled = enabled,
                shortsCount = shortsCount,
                longsCount = longsCount,
                repeatEnabled = repeatEnabled
            )
                .onSuccess {
                    emitMessage(
                        if (isBn) {
                            "হোম ফিড বিন্যাস সংরক্ষিত হয়েছে (${it.homeFeedShortsCount} শর্টস + ${it.homeFeedLongsCount} লং)।"
                        } else {
                            "Home Feed Arrangement saved (${it.homeFeedShortsCount} Shorts + ${it.homeFeedLongsCount} Long)."
                        }
                    )
                }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerSetLiveHomeFeedApproval(broadcastId: String, approved: Boolean) {
        viewModelScope.launch {
            repository.ownerSetLiveBroadcastHomeFeedApproval(currentUserId.value, broadcastId, approved)
                .onSuccess {
                    emitMessage(
                        if (approved) "লাইভটি হোম ফিডে প্রকাশের অনুমতি দেওয়া হয়েছে।"
                        else "লাইভটি হোম ফিড থেকে লুকানো হয়েছে।"
                    )
                }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerReportBrandValidationError(messageBn: String, messageEn: String) {
        _brandStatusErrorOverride.value = BrandControlOperationState.Error(messageBn, messageEn)
        emitMessage(if (language.value == AppLanguage.BENGALI) messageBn else messageEn)
    }

    fun ownerUploadCustomAnimationMedia(mediaUri: String, mediaType: String) {
        _brandStatusErrorOverride.value = null
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerUploadCustomAnimationMedia(currentUserId.value, mediaUri, mediaType)
                .onSuccess {
                    emitMessage(
                        if (isBn) "কাস্টম অ্যানিমেশন ফাইল সফলভাবে সংরক্ষিত হয়েছে।"
                        else "Custom animation file uploaded and applied."
                    )
                }
                .onFailure {
                    emitMessage(it.message ?: if (isBn) "কাস্টম অ্যানিমেশন আপলোড ব্যর্থ হয়েছে।" else "Failed to upload custom animation.")
                }
        }
    }

    fun ownerClearCustomAnimationMedia() {
        _brandStatusErrorOverride.value = null
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerClearCustomAnimationMedia(currentUserId.value)
                .onSuccess {
                    emitMessage(if (isBn) "কাস্টম অ্যানিমেশন সরানো হয়েছে।" else "Custom animation media cleared.")
                }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerRollbackLastBrandSnapshot(snapshotId: String? = null) {
        _brandStatusErrorOverride.value = null
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerRollbackLastBrandSnapshot(currentUserId.value, snapshotId)
                .onSuccess {
                    emitMessage(
                        if (isBn) "পূর্বের অ্যানিমেশন ও ব্র্যান্ড সেটিংস পুনরুদ্ধার করা হয়েছে।"
                        else "Previous brand & animation configuration restored."
                    )
                }
                .onFailure {
                    emitMessage(it.message ?: if (isBn) "রোলব্যাক করা যায়নি।" else "Unable to rollback settings.")
                }
        }
    }

    fun ownerUpdateAnimationSettings(
        transform: (YouDvdAnimationSettingsState) -> YouDvdAnimationSettingsState
    ) {
        _brandStatusErrorOverride.value = null
        viewModelScope.launch {
            repository.ownerUpdateAnimationSettings(currentUserId.value, transform)
                .onSuccess { emitMessage("YOU DVD অ্যানিমেশন ও ব্র্যান্ড সেটিংস সংরক্ষিত হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerAddCustomAnimationPreset(presetName: String) {
        _brandStatusErrorOverride.value = null
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerAddCustomAnimationPreset(currentUserId.value, presetName)
                .onSuccess {
                    emitMessage(if (isBn) "নতুন অ্যানিমেশন প্রিসেট যুক্ত হয়েছে।" else "Custom animation preset added.")
                }
                .onFailure {
                    emitMessage(it.message ?: if (isBn) "অ্যানিমেশন প্রিসেট যুক্ত করা যায়নি।" else "Failed to add preset.")
                }
        }
    }

    fun ownerUploadAndReplaceLogo(newLogoUri: String, label: String = "Custom Logo") {
        _brandStatusErrorOverride.value = null
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerUploadAndReplaceLogo(currentUserId.value, newLogoUri, label)
                .onSuccess {
                    emitMessage(
                        if (isBn) "নতুন লোগো সফলভাবে প্রতিস্থাপিত ও সংরক্ষিত হয়েছে।"
                        else "Brand logo replaced and saved successfully."
                    )
                }
                .onFailure {
                    emitMessage(it.message ?: if (isBn) "লোগো পরিবর্তন করা যায়নি।" else "Unable to replace logo.")
                }
        }
    }

    fun ownerRestorePreviousLogo() {
        _brandStatusErrorOverride.value = null
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerRestorePreviousLogo(currentUserId.value)
                .onSuccess {
                    emitMessage(
                        if (isBn) "পূর্বের লোগো সফলভাবে পুনরুদ্ধার করা হয়েছে।"
                        else "Previous brand logo restored successfully."
                    )
                }
                .onFailure {
                    emitMessage(it.message ?: if (isBn) "পূর্বের লোগো পাওয়া যায়নি।" else "No previous logo to restore.")
                }
        }
    }

    fun ownerSaveCountryAnimationEvent(
        eventId: String?,
        countryCode: String,
        eventName: String,
        mediaUri: String,
        mediaType: String,
        startAtMs: Long,
        endAtMs: Long,
        isEnabled: Boolean = true,
        allowOtherCountries: Boolean = false,
        eventLogoUri: String = "",
        onSaved: () -> Unit = {}
    ) {
        _brandStatusErrorOverride.value = null
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerSaveCountryAnimationEvent(
                actingUserId = currentUserId.value,
                eventId = eventId,
                countryCode = countryCode,
                eventName = eventName,
                mediaUri = mediaUri,
                mediaType = mediaType,
                startAtMs = startAtMs,
                endAtMs = endAtMs,
                isEnabled = isEnabled,
                allowOtherCountries = allowOtherCountries,
                eventLogoUri = eventLogoUri
            ).onSuccess {
                emitMessage(
                    if (isBn) "দেশভিত্তিক উৎসব ইভেন্ট সংরক্ষিত হয়েছে।"
                    else "Country festival event saved."
                )
                onSaved()
            }.onFailure {
                emitMessage(it.message ?: if (isBn) "ইভেন্ট সংরক্ষণ ব্যর্থ হয়েছে।" else "Failed to save country event.")
            }
        }
    }

    fun ownerToggleCountryAnimationEvent(eventId: String, enabled: Boolean) {
        _brandStatusErrorOverride.value = null
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerToggleCountryAnimationEvent(currentUserId.value, eventId, enabled)
                .onSuccess {
                    emitMessage(
                        if (isBn) {
                            if (enabled) "দেশভিত্তিক অ্যানিমেশন চালু করা হয়েছে।" else "দেশভিত্তিক অ্যানিমেশন বন্ধ করা হয়েছে।"
                        } else {
                            if (enabled) "Country animation enabled." else "Country animation disabled."
                        }
                    )
                }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerDeleteCountryAnimationEvent(eventId: String) {
        _brandStatusErrorOverride.value = null
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerDeleteCountryAnimationEvent(currentUserId.value, eventId)
                .onSuccess {
                    emitMessage(if (isBn) "দেশভিত্তিক ইভেন্ট মুছে ফেলা হয়েছে।" else "Country event deleted.")
                }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun setPreviewViewerCountryOverride(countryCode: String?) {
        _viewerCountryCode.value = if (countryCode.isNullOrBlank()) {
            CountryAnimationResolver.detectViewerCountryCode(getApplication())
        } else {
            SupportedCountryCatalog.normalizeCountryCode(countryCode)
        }
    }

    fun ownerSetNidVerification(enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerSetNidVerification(currentUserId.value, enabled)
                .onSuccess {
                    emitMessage(
                        if (enabled) "NID Verification ON — Create Channel form now requires NID & Selfie."
                        else "NID Verification OFF — Create Channel form uses minimal fields only."
                    )
                }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerSetUserAdminRole(targetUserId: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            repository.ownerSetUserAdminRole(currentUserId.value, targetUserId, makeAdmin)
                .onSuccess { emitMessage(if (makeAdmin) "Promoted to Admin" else "Admin role removed") }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerSetDeviceActive(deviceId: String, active: Boolean) {
        viewModelScope.launch {
            repository.ownerSetDeviceActive(currentUserId.value, deviceId, active)
                .onSuccess {
                    emitMessage(if (active) "Device marked active" else "Device marked inactive")
                }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun setActivityRange(range: ActivityTimeRange) {
        _selectedActivityRange.value = range
    }

    fun ownerEndDeviceSession(sessionId: String) {
        viewModelScope.launch {
            val strings = OwnerActivityStrings.forLanguage(language.value)
            repository.ownerEndDeviceSession(currentUserId.value, sessionId)
                .onSuccess { emitMessage(strings.sessionEndedToast) }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerReactivateDeviceSession(sessionId: String, deviceId: String) {
        viewModelScope.launch {
            val isBn = language.value == AppLanguage.BENGALI
            repository.ownerReactivateDeviceSession(currentUserId.value, sessionId, deviceId)
                .onSuccess { emitMessage(if (isBn) "ডিভাইস সেশন পুনরায় সক্রিয় হয়েছে" else "Device session reactivated") }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerGenerateActivityReport(
        context: Context,
        range: ActivityTimeRange,
        format: ReportFormatOption,
        onSaved: (SavedActivityReportEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val lang = language.value
            val strings = OwnerActivityStrings.forLanguage(lang)
            repository.ownerGenerateAndSaveActivityReport(
                actingUserId = currentUserId.value,
                context = context,
                range = range,
                format = format,
                language = lang
            ).onSuccess { saved ->
                emitMessage(strings.reportSavedToast)
                onSaved(saved)
            }.onFailure { err ->
                emitMessage(err.message ?: "Report generation failed")
            }
        }
    }

    fun ownerSaveOpenAiApiKey(rawKey: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.ownerSaveOpenAiApiKey(currentUserId.value, rawKey)
                .onSuccess {
                    emitMessage("OpenAI API Key নিরাপদভাবে সংরক্ষিত হয়েছে।")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: "API Key সংরক্ষণ করা যায়নি।") }
        }
    }

    fun ownerClearOpenAiApiKey() {
        viewModelScope.launch {
            repository.ownerClearOpenAiApiKey(currentUserId.value)
                .onSuccess { emitMessage("OpenAI API Key মুছে ফেলা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    fun ownerTestOpenAiConnection() {
        viewModelScope.launch {
            _aiBusy.value = true
            repository.ownerTestOpenAiConnection(currentUserId.value)
                .onSuccess { msg -> emitMessage(msg) }
                .onFailure { err -> emitMessage(err.message ?: "OpenAI সংযোগ পরীক্ষা ব্যর্থ হয়েছে।") }
            _aiBusy.value = false
        }
    }

    fun ownerUpdateAiConfig(config: AiManagementConfigEntity) {
        viewModelScope.launch {
            repository.ownerUpdateAiConfig(currentUserId.value, config)
                .onSuccess { updated -> emitMessage(updated.lastStatusMessage) }
                .onFailure { emitMessage(it.message ?: "AI সেটিংস পরিবর্তন করা যায়নি।") }
        }
    }

    fun ownerUpdateSettingPermission(settingKey: String, aiAllowed: Boolean, requiresApproval: Boolean) {
        viewModelScope.launch {
            repository.ownerUpdateSettingPermission(currentUserId.value, settingKey, aiAllowed, requiresApproval)
                .onFailure { emitMessage(it.message ?: "Permission error") }
        }
    }

    fun ownerToggleCustomSettingValue(settingKey: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleCustomSettingValue(currentUserId.value, settingKey, enabled)
                .onSuccess { updated ->
                    emitMessage("${updated.titleBn}: ${updated.currentValueText}")
                }
                .onFailure { emitMessage(it.message ?: "কাস্টম সেটিং পরিবর্তন করা যায়নি।") }
        }
    }

    fun ownerRegisterCustomSettingForAi(
        settingKey: String,
        titleBn: String,
        titleEn: String,
        descriptionBn: String,
        category: String,
        initialValue: String,
        aiAllowed: Boolean,
        requiresApproval: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.ownerRegisterCustomSettingForAi(
                currentUserId.value,
                settingKey,
                titleBn,
                titleEn,
                descriptionBn,
                category,
                initialValue,
                aiAllowed,
                requiresApproval
            )
                .onSuccess {
                    emitMessage("নতুন সেটিং '${it.titleBn}' AI ব্যবস্থাপনায় যুক্ত হয়েছে।")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "সেটিং যুক্ত করা যায়নি।") }
        }
    }

    fun ownerSendAiCommand(command: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _aiBusy.value = true
            repository.ownerSendAiCommand(currentUserId.value, command)
                .onSuccess { onDone() }
                .onFailure { emitMessage(it.message ?: "AI নির্দেশ প্রক্রিয়া ব্যর্থ হয়েছে।") }
            _aiBusy.value = false
        }
    }

    fun ownerRunAiDomainScan(domain: String) {
        viewModelScope.launch {
            _aiBusy.value = true
            repository.ownerRunAiDomainScan(currentUserId.value, domain)
                .onSuccess { log -> emitMessage(log.summaryBn) }
                .onFailure { emitMessage(it.message ?: "স্ক্যান ব্যর্থ হয়েছে।") }
            _aiBusy.value = false
        }
    }

    fun ownerApproveAiAction(logId: String) {
        viewModelScope.launch {
            repository.ownerApproveAiAction(currentUserId.value, logId)
                .onSuccess { emitMessage("অনুমোদন দেওয়া হয়েছে এবং কাজ সম্পন্ন হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "অনুমোদন ব্যর্থ হয়েছে।") }
        }
    }

    fun ownerRejectAiAction(logId: String) {
        viewModelScope.launch {
            repository.ownerRejectAiAction(currentUserId.value, logId)
                .onSuccess { emitMessage("অনুরোধ বাতিল করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "বাতিল ব্যর্থ হয়েছে।") }
        }
    }

    fun ownerTakeActionOnFinding(finding: AiModerationFindingEntity) {
        viewModelScope.launch {
            repository.ownerTakeActionOnFinding(currentUserId.value, finding)
                .onSuccess { log -> emitMessage(log.summaryBn) }
                .onFailure { emitMessage(it.message ?: "অ্যাকশন ব্যর্থ হয়েছে।") }
        }
    }

    fun ownerDismissFinding(findingId: String) {
        viewModelScope.launch {
            repository.ownerDismissFinding(currentUserId.value, findingId)
                .onSuccess { emitMessage("সতর্কতা নোট বাতিল করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Error") }
        }
    }

    fun ownerClearAiChat() {
        viewModelScope.launch {
            repository.ownerClearAiChat(currentUserId.value)
                .onSuccess { emitMessage("AI চ্যাট ইতিহাস পরিষ্কার করা হয়েছে।") }
        }
    }

    fun adminRunDelegatedAiScan(domain: String) {
        viewModelScope.launch {
            _aiBusy.value = true
            repository.adminRunDelegatedAiScan(currentUserId.value, domain)
                .onSuccess { log -> emitMessage(log.summaryBn) }
                .onFailure { emitMessage(it.message ?: "Admin AI কাজের অনুমতি নেই।") }
            _aiBusy.value = false
        }
    }

    fun ownerToggleMfsProvider(providerId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleMfsProvider(currentUserId.value, providerId, enabled)
                .onSuccess {
                    val label = BangladeshPaymentCatalog.findMfs(providerId)?.fullDisplayLabel ?: providerId
                    emitMessage(if (enabled) "✅ $label চালু করা হয়েছে" else "❌ $label বন্ধ করা হয়েছে")
                    refreshOwnerPaymentCenter()
                }
                .onFailure { emitMessage(it.message ?: "শুধুমাত্র অ্যাপ মালিক এটি পরিবর্তন করতে পারবেন।") }
        }
    }

    fun ownerToggleBankProvider(bankId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleBankProvider(currentUserId.value, bankId, enabled)
                .onSuccess {
                    val label = BangladeshPaymentCatalog.findBank(bankId)?.nameBn ?: bankId
                    emitMessage(if (enabled) "✅ $label চালু করা হয়েছে" else "❌ $label বন্ধ করা হয়েছে")
                    refreshOwnerPaymentCenter()
                }
                .onFailure { emitMessage(it.message ?: "শুধুমাত্র অ্যাপ মালিক এটি পরিবর্তন করতে পারবেন।") }
        }
    }

    fun refreshCreatorPaymentCenter(channelId: String? = myChannel.value?.id) {
        val chId = channelId ?: return
        val uid = currentUserId.value
        viewModelScope.launch {
            repository.computeCreatorIncomeDashboard(chId, uid).onSuccess {
                _creatorIncomeDashboard.value = it
            }
            repository.computeCreatorIncomeDetails(chId, uid).onSuccess {
                _creatorIncomeDetails.value = it
            }
        }
    }

    fun refreshOwnerPaymentCenter() {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.computeOwnerPaymentOverview(uid).onSuccess {
                _ownerPaymentOverview.value = it
            }
            repository.computeCreatorPayoutSummaryList(uid).onSuccess {
                _creatorPayoutSummaryList.value = it
            }
        }
    }

    fun ownerToggleIntlMethod(gatewayId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleIntlMethod(currentUserId.value, gatewayId, enabled)
                .onSuccess {
                    val label = InternationalPaymentGateway.findById(gatewayId)?.nameEn ?: gatewayId
                    emitMessage(if (enabled) "✅ $label চালু করা হয়েছে" else "❌ $label বন্ধ করা হয়েছে")
                    refreshOwnerPaymentCenter()
                }
                .onFailure { emitMessage(it.message ?: "শুধুমাত্র অ্যাপ মালিক এটি পরিবর্তন করতে পারবেন।") }
        }
    }

    fun ownerConfigureIntlGateway(
        gatewayId: String,
        apiConfigured: Boolean,
        ownerApproved: Boolean,
        summaryNote: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.ownerConfigureIntlGateway(currentUserId.value, gatewayId, apiConfigured, ownerApproved, summaryNote)
                .onSuccess {
                    emitMessage("আন্তর্জাতিক গেটওয়ে কনফিগারেশন আপডেট হয়েছে।")
                    refreshOwnerPaymentCenter()
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "কনফিগারেশন ব্যর্থ") }
        }
    }

    fun ownerUpdatePaymentSystemConfig(
        scheduleDay: MonthlyPayoutDay,
        minPayoutBdt: Double,
        supportPhone: String,
        helpNoteBn: String
    ) {
        viewModelScope.launch {
            repository.ownerUpdatePaymentSystemConfig(
                currentUserId.value,
                scheduleDay,
                minPayoutBdt,
                supportPhone,
                helpNoteBn
            ).onSuccess {
                emitMessage("মাসিক পেমেন্ট সময়সূচি ও সাপোর্ট তথ্য সংরক্ষিত হয়েছে।")
                refreshOwnerPaymentCenter()
                refreshCreatorPaymentCenter()
            }.onFailure { emitMessage(it.message ?: "সংরক্ষণ ব্যর্থ") }
        }
    }

    fun submitInternationalPaymentAccount(
        channelOwnerName: String,
        channelName: String,
        countryCode: String,
        gatewayId: String,
        accountHolderName: String,
        accountNumberOrEmailOrIban: String,
        bankOrProviderDetail: String,
        swiftBic: String = "",
        contactNumber: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val uid = currentUserId.value ?: run { emitMessage("আগে সাইন ইন করুন।"); return }
        val chId = myChannel.value?.id ?: run { emitMessage("আগে একটি চ্যানেল তৈরি করুন।"); return }
        viewModelScope.launch {
            repository.submitInternationalPaymentAccount(
                channelId = chId,
                ownerUserId = uid,
                channelOwnerName = channelOwnerName,
                channelName = channelName,
                countryCode = countryCode,
                gatewayId = gatewayId,
                accountHolderName = accountHolderName,
                accountNumberOrEmailOrIban = accountNumberOrEmailOrIban,
                bankOrProviderDetail = bankOrProviderDetail,
                swiftBic = swiftBic,
                contactNumber = contactNumber
            ).onSuccess {
                emitMessage("${it.providerDisplayName} জমা হয়েছে — Owner যাচাই অপেক্ষমাণ।")
                refreshCreatorPaymentCenter(chId)
                onSuccess()
            }.onFailure {
                emitMessage(it.message ?: "আন্তর্জাতিক পেমেন্ট অ্যাকাউন্ট জমা ব্যর্থ হয়েছে।")
            }
        }
    }

    fun submitPaymentAccountChangeRequest(
        existingAccountId: String,
        newProviderId: String,
        newAccountTitle: String,
        newAccountNumberOrIban: String,
        newAccountMeta: String,
        changeNote: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val uid = currentUserId.value ?: run { emitMessage("আগে সাইন ইন করুন।"); return }
        val chId = myChannel.value?.id ?: run { emitMessage("আগে একটি চ্যানেল তৈরি করুন।"); return }
        viewModelScope.launch {
            repository.submitPaymentAccountChangeRequest(
                channelId = chId,
                ownerUserId = uid,
                existingAccountId = existingAccountId,
                newProviderId = newProviderId,
                newAccountTitle = newAccountTitle,
                newAccountNumberOrIban = newAccountNumberOrIban,
                newAccountMeta = newAccountMeta,
                changeNote = changeNote
            ).onSuccess {
                emitMessage("পেমেন্ট অ্যাকাউন্ট পরিবর্তনের আবেদন Owner-এর অনুমোদনের জন্য পাঠানো হয়েছে।")
                refreshCreatorPaymentCenter(chId)
                onSuccess()
            }.onFailure { emitMessage(it.message ?: "পরিবর্তন আবেদন ব্যর্থ হয়েছে।") }
        }
    }

    fun ownerReviewAccountChangeRequest(accountId: String, approved: Boolean, note: String = "") {
        viewModelScope.launch {
            repository.ownerReviewAccountChangeRequest(currentUserId.value, accountId, approved, note)
                .onSuccess {
                    emitMessage(if (approved) "✅ অ্যাকাউন্ট পরিবর্তন অনুমোদিত হয়েছে" else "❌ অ্যাকাউন্ট পরিবর্তন বাতিল হয়েছে")
                    refreshOwnerPaymentCenter()
                }
                .onFailure { emitMessage(it.message ?: "অনুমোদন ব্যর্থ") }
        }
    }

    fun ownerPrepareMonthlyPayouts(
        billingMonthKey: String,
        onPrepared: (MonthlyBatchPrepareResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.ownerPrepareMonthlyPayouts(currentUserId.value, billingMonthKey)
                .onSuccess { res ->
                    emitMessage("${res.billingMonthKey}: ${res.createdPayouts.size}টি পেমেন্ট প্রস্তুত (ডুপ্লিকেট বাদ: ${res.skippedDuplicateCount})")
                    refreshOwnerPaymentCenter()
                    refreshCreatorPaymentCenter()
                    onPrepared(res)
                }
                .onFailure { emitMessage(it.message ?: "মাসিক পেমেন্ট ব্যাচ প্রস্তুত ব্যর্থ হয়েছে") }
        }
    }

    fun ownerUpdatePayoutStatus(
        payoutId: String,
        newStatus: CreatorPayoutStatus,
        transactionId: String = "",
        receiptImageUri: String = "",
        receiptNote: String = "",
        adminNote: String = "",
        executeViaAutomatedApi: Boolean = false,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.ownerUpdatePayoutStatus(
                actingUserId = currentUserId.value,
                payoutId = payoutId,
                newStatus = newStatus,
                transactionId = transactionId,
                receiptImageUri = receiptImageUri,
                receiptNote = receiptNote,
                adminNote = adminNote,
                executeViaAutomatedApi = executeViaAutomatedApi
            ).onSuccess {
                emitMessage("পেমেন্ট অবস্থা: ${it.status.bilingualLabel}")
                refreshOwnerPaymentCenter()
                refreshCreatorPaymentCenter()
                onDone()
            }.onFailure { emitMessage(it.message ?: "পেমেন্ট অবস্থা আপডেট ব্যর্থ") }
        }
    }

    fun submitPaymentComplaint(
        relatedPayoutId: String = "",
        billingMonthKey: String = "",
        subject: String,
        details: String,
        proofImageUri: String = "",
        onSubmitted: () -> Unit = {}
    ) {
        val uid = currentUserId.value ?: run { emitMessage("আগে সাইন ইন করুন।"); return }
        val chId = myChannel.value?.id ?: run { emitMessage("আগে একটি চ্যানেল তৈরি করুন।"); return }
        viewModelScope.launch {
            repository.submitPaymentComplaint(
                channelId = chId,
                ownerUserId = uid,
                relatedPayoutId = relatedPayoutId,
                billingMonthKey = billingMonthKey,
                subject = subject,
                details = details,
                proofImageUri = proofImageUri
            ).onSuccess {
                emitMessage("পেমেন্ট অভিযোগ সফলভাবে পাঠানো হয়েছে।")
                onSubmitted()
            }.onFailure { emitMessage(it.message ?: "অভিযোগ জমা ব্যর্থ হয়েছে।") }
        }
    }

    fun ownerUpdateComplaintStatus(
        complaintId: String,
        newStatus: PaymentComplaintStatus,
        ownerReply: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.ownerUpdateComplaintStatus(currentUserId.value, complaintId, newStatus, ownerReply)
                .onSuccess {
                    emitMessage("অভিযোগ আপডেট হয়েছে: ${it.status.bilingualLabel}")
                    refreshOwnerPaymentCenter()
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "অভিযোগ আপডেট ব্যর্থ") }
        }
    }

    fun signInGoogle(displayName: String, email: String) {
        viewModelScope.launch {
            repository.signInWithGoogleProfile(displayName, email)
                .onSuccess { emitMessage("Signed in as ${it.displayName}") }
                .onFailure { emitMessage(it.message ?: "Sign-in failed") }
        }
    }

    fun registerWithMobilePassword(
        fullName: String,
        phoneNumber: String,
        password: String,
        confirmPassword: String
    ) {
        viewModelScope.launch {
            repository.registerWithMobilePassword(fullName, phoneNumber, password, confirmPassword)
                .onSuccess { emitMessage("Registered & signed in as ${it.displayName}") }
                .onFailure { emitMessage(it.message ?: "Registration failed") }
        }
    }

    fun setSmsDispatchGatewayForTesting(gateway: SmsDispatchGateway) {
        repository.smsDispatchGateway = gateway
    }

    fun clearMobileOtpStatus() {
        _mobileOtpUiState.update { it.copy(statusMessage = null, isError = false, autoDetectedCode = "") }
    }

    fun onSmsRetrieverCodeDetected(code: String) {
        val clean = code.filter { it.isDigit() }.take(5)
        if (clean.length != 5) return
        val regStrings = TuboxStrings.forLanguage(language.value).registration
        _mobileOtpUiState.update {
            it.copy(
                autoDetectedCode = clean,
                statusMessage = regStrings.otpAutoFilledNotice,
                isError = false
            )
        }
    }

    private fun startOtpCooldownCountdown(initialSeconds: Int) {
        otpCooldownJob?.cancel()
        if (initialSeconds <= 0) return
        otpCooldownJob = viewModelScope.launch {
            var remaining = initialSeconds
            while (remaining > 0) {
                _mobileOtpUiState.update { it.copy(resendCooldownSeconds = remaining) }
                delay(1_000L)
                remaining -= 1
            }
            _mobileOtpUiState.update { it.copy(resendCooldownSeconds = 0) }
        }
    }

    private fun mapAuthFailureMessage(err: Throwable?, reg: com.example.localization.RegistrationUiStrings): String {
        val authErr = err as? MobileAuthException
        return when (authErr?.code) {
            MobileAuthErrorCode.INVALID_NAME -> reg.invalidNameError
            MobileAuthErrorCode.INVALID_PHONE -> reg.invalidPhoneError
            MobileAuthErrorCode.PIN_INVALID_RULE -> reg.pinLengthRuleError
            MobileAuthErrorCode.PIN_MISMATCH -> reg.pinMismatchError
            MobileAuthErrorCode.DUPLICATE_PHONE -> reg.duplicatePhoneError
            MobileAuthErrorCode.CHANNEL_DISABLED -> reg.channelDisabledError
            MobileAuthErrorCode.DEVICE_VERIFICATION_REQUIRED -> reg.deviceChallengeSubtitle
            MobileAuthErrorCode.OTP_MISSING_OR_FORMAT -> reg.otpMissingCodeError
            MobileAuthErrorCode.OTP_NOT_REQUESTED_OR_UNCONFIGURED -> reg.otpGatewayNotConfiguredNotice
            MobileAuthErrorCode.OTP_EXPIRED -> reg.otpExpiredError
            MobileAuthErrorCode.OTP_LOCKED -> reg.otpLockedError
            MobileAuthErrorCode.OTP_INVALID -> reg.otpInvalidError
            MobileAuthErrorCode.INVALID_EMAIL -> reg.invalidEmailError
            MobileAuthErrorCode.DUPLICATE_EMAIL -> reg.duplicateEmailError
            MobileAuthErrorCode.REGISTRATION_DISABLED -> reg.registrationDisabledNotice
            MobileAuthErrorCode.LOGIN_DISABLED -> reg.loginDisabledNotice
            MobileAuthErrorCode.RECOVERY_DISABLED -> reg.recoveryDisabledNotice
            else -> err?.message ?: reg.otpInvalidError
        }
    }

    fun refreshOtpChannelsForCountry(
        countryIso: String,
        hasVerifiedEmail: Boolean = false,
        allowEmailInputInRegistration: Boolean = false
    ) {
        val cleanIso = countryIso.trim().uppercase().ifBlank { "BD" }
        viewModelScope.launch {
            val policy = repository.resolveCountryOtpPolicy(
                cleanIso,
                hasVerifiedEmail = hasVerifiedEmail,
                allowEmailInputInRegistration = allowEmailInputInRegistration
            )
            _mobileOtpUiState.update { prev ->
                val keptChannel = if (prev.selectedChannel in policy.availableChannels) {
                    prev.selectedChannel
                } else {
                    policy.primaryChannel ?: OtpDeliveryChannel.SMS
                }
                prev.copy(
                    selectedCountryIso = cleanIso,
                    availableChannels = policy.availableChannels,
                    primaryChannel = policy.primaryChannel,
                    selectedChannel = keptChannel
                )
            }
        }
    }

    fun validateMobileRegistrationStep2(
        fullName: String,
        countryDialCode: String,
        mobileNumber: String,
        pinCode: String,
        confirmPinCode: String,
        onValidated: (normalizedPhone: String) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val reg = TuboxStrings.forLanguage(language.value).registration
        viewModelScope.launch {
            repository.validateMobileRegistrationStep2(
                fullName = fullName,
                countryDialCode = countryDialCode,
                mobileNumber = mobileNumber,
                pinCode = pinCode,
                confirmPinCode = confirmPinCode
            ).onSuccess { normalized ->
                onValidated(normalized)
            }.onFailure { err ->
                onFailure(mapAuthFailureMessage(err, reg))
            }
        }
    }

    fun selectOtpDeliveryChannel(channel: OtpDeliveryChannel) {
        _mobileOtpUiState.update { prev ->
            if (channel in prev.availableChannels || prev.availableChannels.isEmpty()) {
                prev.copy(selectedChannel = channel, statusMessage = null, isError = false)
            } else {
                prev
            }
        }
    }

    fun dismissAuthWelcomeEvent() {
        _authWelcomeEvent.value = null
    }

    fun requestMobileOtp(
        countryDialCode: String,
        mobileNumber: String,
        purpose: String = "REGISTER",
        channel: OtpDeliveryChannel? = null,
        countryIso: String? = null,
        verifiedEmail: String = "",
        onDispatched: () -> Unit = {}
    ) {
        val currentLang = language.value
        val reg = TuboxStrings.forLanguage(currentLang).registration
        val chosenChannel = channel ?: _mobileOtpUiState.value.selectedChannel
        val resolvedIso = countryIso?.takeIf { it.isNotBlank() }
            ?: _mobileOtpUiState.value.selectedCountryIso
        viewModelScope.launch {
            _mobileOtpUiState.update {
                it.copy(
                    isSendingOtp = true,
                    selectedChannel = chosenChannel,
                    selectedCountryIso = resolvedIso,
                    statusMessage = null,
                    isError = false,
                    isGatewayUnconfigured = false
                )
            }
            val appHashes = SmsRetrieverHelper.computeAppHashSignatures(getApplication())
            val primaryHash = appHashes.firstOrNull().orEmpty()
            val result = repository.requestMobileOtp(
                countryDialCode = countryDialCode,
                mobileNumber = mobileNumber,
                purpose = purpose,
                language = currentLang,
                appHashSignature = primaryHash,
                channel = chosenChannel,
                countryIso = resolvedIso,
                verifiedEmail = verifiedEmail
            )
            when (result.status) {
                OtpDeliveryStatus.SENT -> {
                    _mobileOtpUiState.update {
                        it.copy(
                            isSendingOtp = false,
                            otpSent = true,
                            isGatewayUnconfigured = false,
                            normalizedPhone = result.normalizedPhone,
                            selectedChannel = result.channel,
                            selectedCountryIso = result.countryIso,
                            resendCooldownSeconds = result.cooldownSecondsRemaining,
                            expiresAtMs = result.expiresAtMs,
                            statusMessage = reg.otpSentSuccess,
                            isError = false
                        )
                    }
                    startOtpCooldownCountdown(result.cooldownSecondsRemaining)
                    emitMessage(reg.otpSentSuccess)
                    onDispatched()
                }

                OtpDeliveryStatus.GATEWAY_NOT_CONFIGURED -> {
                    _mobileOtpUiState.update {
                        it.copy(
                            isSendingOtp = false,
                            otpSent = false,
                            isGatewayUnconfigured = true,
                            normalizedPhone = result.normalizedPhone,
                            statusMessage = reg.otpGatewayNotConfiguredNotice,
                            isError = true
                        )
                    }
                    emitMessage(reg.otpGatewayNotConfiguredNotice)
                }

                OtpDeliveryStatus.CHANNEL_DISABLED -> {
                    _mobileOtpUiState.update {
                        it.copy(
                            isSendingOtp = false,
                            otpSent = false,
                            statusMessage = reg.channelDisabledError,
                            isError = true
                        )
                    }
                    emitMessage(reg.channelDisabledError)
                }

                OtpDeliveryStatus.COOLDOWN_ACTIVE -> {
                    _mobileOtpUiState.update {
                        it.copy(
                            isSendingOtp = false,
                            resendCooldownSeconds = result.cooldownSecondsRemaining,
                            statusMessage = reg.otpCooldownWaitError,
                            isError = true
                        )
                    }
                    startOtpCooldownCountdown(result.cooldownSecondsRemaining)
                }

                OtpDeliveryStatus.RATE_LIMITED -> {
                    _mobileOtpUiState.update {
                        it.copy(isSendingOtp = false, statusMessage = reg.otpRateLimitError, isError = true)
                    }
                    emitMessage(reg.otpRateLimitError)
                }

                OtpDeliveryStatus.DAILY_LIMIT_REACHED -> {
                    _mobileOtpUiState.update {
                        it.copy(isSendingOtp = false, statusMessage = reg.otpDailyLimitError, isError = true)
                    }
                    emitMessage(reg.otpDailyLimitError)
                }

                OtpDeliveryStatus.DUPLICATE_PHONE -> {
                    _mobileOtpUiState.update {
                        it.copy(isSendingOtp = false, statusMessage = reg.duplicatePhoneError, isError = true)
                    }
                    emitMessage(reg.duplicatePhoneError)
                }

                OtpDeliveryStatus.INVALID_EMAIL -> {
                    _mobileOtpUiState.update {
                        it.copy(isSendingOtp = false, statusMessage = reg.invalidEmailError, isError = true)
                    }
                    emitMessage(reg.invalidEmailError)
                }

                OtpDeliveryStatus.DUPLICATE_EMAIL -> {
                    _mobileOtpUiState.update {
                        it.copy(isSendingOtp = false, statusMessage = reg.duplicateEmailError, isError = true)
                    }
                    emitMessage(reg.duplicateEmailError)
                }

                OtpDeliveryStatus.PHONE_NOT_REGISTERED,
                OtpDeliveryStatus.INVALID_PHONE -> {
                    _mobileOtpUiState.update {
                        it.copy(isSendingOtp = false, statusMessage = reg.invalidPhoneError, isError = true)
                    }
                    emitMessage(reg.invalidPhoneError)
                }

                OtpDeliveryStatus.FAILED -> {
                    val msg = result.detailMessage.ifBlank { reg.otpGatewayNotConfiguredNotice }
                    _mobileOtpUiState.update {
                        it.copy(isSendingOtp = false, statusMessage = msg, isError = true)
                    }
                    emitMessage(msg)
                }
            }
        }
    }

    fun registerGeneralUserWithMobileOtp(
        fullName: String,
        countryDialCode: String,
        mobileNumber: String,
        pinCode: String,
        confirmPinCode: String,
        otpCode: String,
        emailForEmailOtp: String = "",
        onSuccess: (UserEntity) -> Unit = {}
    ) {
        val reg = TuboxStrings.forLanguage(language.value).registration
        val iso = _mobileOtpUiState.value.selectedCountryIso
        viewModelScope.launch {
            _mobileOtpUiState.update { it.copy(isSubmitting = true, statusMessage = null, isError = false) }
            repository.registerGeneralUserWithMobileOtp(
                fullName = fullName,
                countryDialCode = countryDialCode,
                mobileNumber = mobileNumber,
                pinCode = pinCode,
                confirmPinCode = confirmPinCode,
                otpCode = otpCode,
                countryIso = iso,
                emailForEmailOtp = emailForEmailOtp
            )
                .onSuccess { user ->
                    otpCooldownJob?.cancel()
                    _mobileOtpUiState.value = MobileOtpUiState(selectedCountryIso = iso)
                    _authWelcomeEvent.value = AuthWelcomeEvent(
                        displayName = user.displayName,
                        permanentId = user.id,
                        methodLabel = reg.channelSmsTitle
                    )
                    val msg = "${reg.registrationSuccessBanner} (${user.displayName} • ${reg.permanentIdPrefix}: ${user.id})"
                    emitMessage(msg)
                    onSuccess(user)
                }
                .onFailure { err ->
                    val localizedMsg = mapAuthFailureMessage(err, reg)
                    _mobileOtpUiState.update {
                        it.copy(isSubmitting = false, statusMessage = localizedMsg, isError = true)
                    }
                    emitMessage(localizedMsg)
                }
        }
    }

    fun recoverMobilePinWithOtp(
        countryDialCode: String,
        mobileNumber: String,
        otpCode: String,
        newPinCode: String,
        confirmPinCode: String,
        onSuccess: () -> Unit = {}
    ) {
        val reg = TuboxStrings.forLanguage(language.value).registration
        viewModelScope.launch {
            repository.recoverMobilePinWithOtp(
                countryDialCode = countryDialCode,
                mobileNumber = mobileNumber,
                otpCode = otpCode,
                newPinCode = newPinCode,
                confirmPinCode = confirmPinCode
            )
                .onSuccess {
                    otpCooldownJob?.cancel()
                    _mobileOtpUiState.value = MobileOtpUiState()
                    emitMessage(reg.resetPinSuccess)
                    onSuccess()
                }
                .onFailure { err ->
                    val msg = mapAuthFailureMessage(err, reg)
                    _mobileOtpUiState.update { it.copy(statusMessage = msg, isError = true) }
                    emitMessage(msg)
                }
        }
    }

    fun registerGeneralUserWithMobile(
        fullName: String,
        countryDialCode: String,
        mobileNumber: String,
        email: String = "",
        password: String = "",
        confirmPassword: String = ""
    ) {
        val reg = TuboxStrings.forLanguage(language.value).registration
        viewModelScope.launch {
            repository.registerGeneralUserWithMobile(
                fullName = fullName,
                countryDialCode = countryDialCode,
                mobileNumber = mobileNumber,
                email = email,
                password = password,
                confirmPassword = confirmPassword
            )
                .onSuccess { user ->
                    _authWelcomeEvent.value = AuthWelcomeEvent(
                        displayName = user.displayName,
                        permanentId = user.id,
                        methodLabel = reg.generalUserTab
                    )
                    val msg = "${reg.registrationSuccessBanner} (${user.displayName} • ${reg.permanentIdPrefix}: ${user.id})"
                    emitMessage(msg)
                }
                .onFailure { emitMessage(mapAuthFailureMessage(it, reg)) }
        }
    }

    fun registerGeneralUserWithGoogle(displayName: String, email: String) {
        val reg = TuboxStrings.forLanguage(language.value).registration
        viewModelScope.launch {
            repository.signInWithGoogleProfile(displayName, email)
                .onSuccess { user ->
                    _authWelcomeEvent.value = AuthWelcomeEvent(
                        displayName = user.displayName,
                        permanentId = user.id,
                        methodLabel = "Google"
                    )
                    emitMessage("${reg.registrationSuccessBanner} (${user.displayName})")
                }
                .onFailure { emitMessage(mapAuthFailureMessage(it, reg)) }
        }
    }

    fun loginWithMobilePassword(
        phoneNumber: String,
        password: String,
        dialCode: String = "+880",
        countryIso: String = "BD"
    ) {
        val reg = TuboxStrings.forLanguage(language.value).registration
        val cleanDial = com.example.util.CountryDialCodeCatalog.normalizeDialCodeForSubmit(dialCode)
        val combinedPhone = if (phoneNumber.trim().startsWith("+")) {
            phoneNumber.trim()
        } else {
            com.example.util.CountryDialCodeCatalog.combinePhoneWithDialCode(cleanDial, phoneNumber)
        }
        viewModelScope.launch {
            repository.loginWithMobilePassword(combinedPhone, password)
                .onSuccess { user ->
                    _mobileLoginChallengeState.value = MobileLoginChallengeState()
                    _authWelcomeEvent.value = AuthWelcomeEvent(
                        displayName = user.displayName,
                        permanentId = user.id,
                        methodLabel = reg.loginButton
                    )
                    emitMessage("${user.displayName} (${reg.permanentIdPrefix}: ${user.id})")
                }
                .onFailure { err ->
                    val authErr = err as? MobileAuthException
                    if (authErr?.code == MobileAuthErrorCode.DEVICE_VERIFICATION_REQUIRED) {
                        val resolvedIso = countryIso.trim().uppercase().ifBlank {
                            com.example.util.CountryDialCodeCatalog.findByDialCode(cleanDial)?.isoCode ?: "BD"
                        }
                        val verifiedEmailExists = false
                        val policy = repository.resolveCountryOtpPolicy(resolvedIso, verifiedEmailExists)
                        _mobileLoginChallengeState.value = MobileLoginChallengeState(
                            required = true,
                            normalizedPhone = authErr.message.orEmpty().ifBlank { combinedPhone },
                            countryIso = resolvedIso,
                            dialCode = cleanDial,
                            selectedChannel = policy.primaryChannel ?: OtpDeliveryChannel.SMS,
                            availableChannels = policy.availableChannels,
                            statusMessage = reg.deviceChallengeSubtitle,
                            isError = false
                        )
                        emitMessage(reg.deviceChallengeTitle)
                    } else {
                        emitMessage(mapAuthFailureMessage(err, reg))
                    }
                }
        }
    }

    fun selectMobileSignInChallengeChannel(channel: OtpDeliveryChannel) {
        _mobileLoginChallengeState.update { prev ->
            if (channel in prev.availableChannels || prev.availableChannels.isEmpty()) {
                prev.copy(selectedChannel = channel, statusMessage = null, isError = false)
            } else prev
        }
    }

    fun requestMobileSignInDeviceOtp() {
        val chState = _mobileLoginChallengeState.value
        if (!chState.required || chState.normalizedPhone.isBlank()) return
        val currentLang = language.value
        val reg = TuboxStrings.forLanguage(currentLang).registration
        viewModelScope.launch {
            _mobileLoginChallengeState.update { it.copy(isSendingOtp = true, statusMessage = null, isError = false) }
            val appHashes = SmsRetrieverHelper.computeAppHashSignatures(getApplication())
            val result = repository.requestMobileOtp(
                countryDialCode = chState.dialCode,
                mobileNumber = chState.normalizedPhone.removePrefix(chState.dialCode),
                purpose = "DEVICE_CHALLENGE",
                language = currentLang,
                appHashSignature = appHashes.firstOrNull().orEmpty(),
                channel = chState.selectedChannel,
                countryIso = chState.countryIso
            )
            when (result.status) {
                OtpDeliveryStatus.SENT -> {
                    _mobileLoginChallengeState.update {
                        it.copy(
                            isSendingOtp = false,
                            otpSent = true,
                            resendCooldownSeconds = result.cooldownSecondsRemaining,
                            statusMessage = reg.otpSentSuccess,
                            isError = false
                        )
                    }
                    emitMessage(reg.otpSentSuccess)
                }
                OtpDeliveryStatus.GATEWAY_NOT_CONFIGURED -> {
                    _mobileLoginChallengeState.update {
                        it.copy(
                            isSendingOtp = false,
                            otpSent = false,
                            statusMessage = reg.otpGatewayNotConfiguredNotice,
                            isError = true
                        )
                    }
                    emitMessage(reg.otpGatewayNotConfiguredNotice)
                }
                OtpDeliveryStatus.CHANNEL_DISABLED -> {
                    _mobileLoginChallengeState.update {
                        it.copy(isSendingOtp = false, statusMessage = reg.channelDisabledError, isError = true)
                    }
                }
                OtpDeliveryStatus.DAILY_LIMIT_REACHED -> {
                    _mobileLoginChallengeState.update {
                        it.copy(isSendingOtp = false, statusMessage = reg.otpDailyLimitError, isError = true)
                    }
                }
                OtpDeliveryStatus.RATE_LIMITED -> {
                    _mobileLoginChallengeState.update {
                        it.copy(isSendingOtp = false, statusMessage = reg.otpRateLimitError, isError = true)
                    }
                }
                OtpDeliveryStatus.COOLDOWN_ACTIVE -> {
                    _mobileLoginChallengeState.update {
                        it.copy(
                            isSendingOtp = false,
                            resendCooldownSeconds = result.cooldownSecondsRemaining,
                            statusMessage = reg.otpCooldownWaitError,
                            isError = true
                        )
                    }
                }
                else -> {
                    _mobileLoginChallengeState.update {
                        it.copy(
                            isSendingOtp = false,
                            statusMessage = result.detailMessage.ifBlank { reg.otpGatewayNotConfiguredNotice },
                            isError = true
                        )
                    }
                }
            }
        }
    }

    fun verifyMobileSignInDeviceOtp(otpCode: String) {
        val chState = _mobileLoginChallengeState.value
        val reg = TuboxStrings.forLanguage(language.value).registration
        viewModelScope.launch {
            _mobileLoginChallengeState.update { it.copy(isVerifying = true, statusMessage = null, isError = false) }
            repository.verifyMobileSignInDeviceOtp(chState.normalizedPhone, otpCode)
                .onSuccess { user ->
                    _mobileLoginChallengeState.value = MobileLoginChallengeState()
                    _authWelcomeEvent.value = AuthWelcomeEvent(
                        displayName = user.displayName,
                        permanentId = user.id,
                        methodLabel = reg.loginButton
                    )
                    emitMessage("${reg.welcomeTitle} ${user.displayName} (${reg.permanentIdPrefix}: ${user.id})")
                }
                .onFailure { err ->
                    val msg = mapAuthFailureMessage(err, reg)
                    _mobileLoginChallengeState.update {
                        it.copy(isVerifying = false, statusMessage = msg, isError = true)
                    }
                    emitMessage(msg)
                }
        }
    }

    fun cancelMobileSignInChallenge() {
        _mobileLoginChallengeState.value = MobileLoginChallengeState()
    }

    fun ownerUpdateAuthGovernanceConfig(updated: AuthGovernanceConfigEntity) {
        val reg = TuboxStrings.forLanguage(language.value).registration
        viewModelScope.launch {
            repository.updateAuthGovernanceConfig(currentUserId.value, updated)
                .onSuccess {
                    emitMessage(reg.ownerSettingsSavedMsg)
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Failed to update verification governance")
                }
        }
    }

    fun ownerProbeOtpChannelGateway(
        channel: OtpDeliveryChannel,
        endpointOverride: String? = null,
        onResult: (Result<com.example.auth.GatewayProbeResult>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.probeOtpChannelGateway(currentUserId.value, channel, endpointOverride)
            res.onSuccess { probe ->
                when (probe) {
                    is com.example.auth.GatewayProbeResult.Verified -> emitMessage("${channel.id} গেটওয়ে সংযোগ যাচাই সফল (${probe.detail})")
                    is com.example.auth.GatewayProbeResult.Unconfigured -> emitMessage("${channel.id} গেটওয়ে URL সেট করা হয়নি")
                    is com.example.auth.GatewayProbeResult.Failed -> emitMessage("${channel.id} গেটওয়ে ব্যর্থ: ${probe.reason}")
                }
            }.onFailure { err ->
                emitMessage(err.message ?: "Gateway check failed")
            }
            onResult(res)
        }
    }

    fun ownerVerifyAndToggleOtpChannel(
        channel: OtpDeliveryChannel,
        targetEnabled: Boolean,
        endpointOverride: String? = null,
        providerName: String? = null,
        onResult: (Result<AuthGovernanceConfigEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.ownerVerifyAndToggleOtpChannel(
                actingUserId = currentUserId.value,
                channel = channel,
                targetEnabled = targetEnabled,
                endpointOverride = endpointOverride,
                providerName = providerName
            )
            res.onSuccess {
                val reg = TuboxStrings.forLanguage(language.value).registration
                emitMessage("${channel.id}: ${reg.ownerSettingsSavedMsg}")
            }.onFailure { err ->
                emitMessage(err.message ?: "${channel.id} গেটওয়ে যাচাই ব্যর্থ হয়েছে")
            }
            onResult(res)
        }
    }

    fun ownerUpsertCountryAuthRule(rule: CountryAuthRuleEntity) {
        val reg = TuboxStrings.forLanguage(language.value).registration
        viewModelScope.launch {
            repository.upsertCountryAuthRule(currentUserId.value, rule)
                .onSuccess {
                    emitMessage("${reg.ownerSettingsSavedMsg} (${rule.countryIso})")
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Failed to update country rule")
                }
        }
    }

    fun ownerSendTestOtp(
        channel: OtpDeliveryChannel,
        countryDialCode: String,
        countryIso: String,
        targetPhoneOrEmail: String,
        onResult: (OtpRequestResult) -> Unit = {}
    ) {
        val currentLang = language.value
        val reg = TuboxStrings.forLanguage(currentLang).registration
        viewModelScope.launch {
            repository.sendOwnerTestOtp(
                actingUserId = currentUserId.value,
                channel = channel,
                countryDialCode = countryDialCode,
                countryIso = countryIso,
                targetPhoneOrEmail = targetPhoneOrEmail,
                language = currentLang
            )
                .onSuccess { res ->
                    when (res.status) {
                        OtpDeliveryStatus.SENT -> emitMessage("${reg.otpSentSuccess} (${channel.id})")
                        OtpDeliveryStatus.GATEWAY_NOT_CONFIGURED -> emitMessage(reg.otpGatewayNotConfiguredNotice)
                        else -> emitMessage(res.detailMessage.ifBlank { reg.otpGatewayNotConfiguredNotice })
                    }
                    onResult(res)
                }
                .onFailure { err ->
                    emitMessage(err.message ?: reg.otpGatewayNotConfiguredNotice)
                }
        }
    }

    fun signInMobile(phone: String, displayName: String) {
        viewModelScope.launch {
            repository.signInWithMobileNumber(phone, displayName)
                .onSuccess { emitMessage("Signed in with $phone") }
                .onFailure { emitMessage(it.message ?: "Mobile sign-in failed") }
        }
    }

    fun signInDemoAdmin() {
        viewModelScope.launch {
            val admin = repository.signInAsDemoAdmin()
            emitMessage("Signed in as ${admin.displayName}")
        }
    }

    fun dismissNoGoogleAccountDialog() {
        _showNoGoogleAccountDialog.value = false
    }

    fun clearGoogleAuthFeedback() {
        _googleAuthFeedbackMessage.value = null
    }

    fun signInWithGoogleCredential(activity: Activity, linkToCurrentMobileUser: Boolean = false) {
        viewModelScope.launch {
            _isSigningInWithGoogle.value = true
            _googleAuthFeedbackMessage.value = null
            _pendingGoogleLinkMode.value = linkToCurrentMobileUser
            val isBn = language.value == AppLanguage.BENGALI
            try {
                when (val outcome = googleSignInHelper.signInInteractiveOutcome(activity)) {
                    is GoogleSignInOutcome.Success -> {
                        val repoResult = if (linkToCurrentMobileUser && currentUserId.value != null) {
                            repository.linkGoogleAccountToUser(currentUserId.value, outcome.profile)
                        } else {
                            repository.signInWithFirebaseGoogle(outcome.profile)
                        }
                        repoResult
                            .onSuccess { user ->
                                _pendingGoogleLinkMode.value = false
                                _showNoGoogleAccountDialog.value = false
                                val reg = TuboxStrings.forLanguage(language.value).registration
                                _authWelcomeEvent.value = AuthWelcomeEvent(
                                    displayName = user.displayName,
                                    permanentId = user.id,
                                    methodLabel = "Google"
                                )
                                val msg = if (isBn) {
                                    "Google অ্যাকাউন্ট যাচাই ও সংযুক্ত সফল: ${user.displayName} (${user.email})"
                                } else {
                                    "Google verified & connected: ${user.displayName} (${user.email})"
                                }
                                _googleAuthFeedbackMessage.value = null
                                emitMessage(msg)
                            }
                            .onFailure { err ->
                                val msg = err.message ?: if (isBn) "সাইন-ইন সম্পন্ন করা যায়নি" else "Sign-in failed"
                                _googleAuthFeedbackMessage.value = msg
                                emitMessage(msg)
                            }
                    }

                    is GoogleSignInOutcome.NoAccountOnDevice -> {
                        _showNoGoogleAccountDialog.value = true
                        val msg = if (isBn) {
                            "এই ডিভাইসে সক্রিয় Google অ্যাকাউন্ট পাওয়া যায়নি। নিচ থেকে Google অ্যাকাউন্ট যোগ বা তৈরি করুন।"
                        } else {
                            "No Google Account found on this device. Add or create an official Google Account below."
                        }
                        _googleAuthFeedbackMessage.value = msg
                    }

                    is GoogleSignInOutcome.Cancelled -> {
                        _pendingGoogleLinkMode.value = false
                        val msg = if (isBn) "Google সাইন-ইন বাতিল করা হয়েছে।" else "Google Sign-In was cancelled."
                        _googleAuthFeedbackMessage.value = msg
                        emitMessage(msg)
                    }

                    is GoogleSignInOutcome.Failure -> {
                        _pendingGoogleLinkMode.value = false
                        val msg = if (outcome.isConfigurationIssue) {
                            if (isBn) "Google OAuth কনফিগারেশন অনুপস্থিত।" else outcome.detail
                        } else {
                            outcome.detail.ifBlank {
                                if (isBn) "Google যাচাই ব্যর্থ হয়েছে। আবার চেষ্টা করুন।" else "Google verification failed. Please try again."
                            }
                        }
                        _googleAuthFeedbackMessage.value = msg
                        emitMessage(msg)
                    }
                }
            } finally {
                _isSigningInWithGoogle.value = false
            }
        }
    }

    fun launchAddGoogleAccountOnDevice(context: Context) {
        val isBn = language.value == AppLanguage.BENGALI
        _showNoGoogleAccountDialog.value = false
        val res = GoogleSignInHelper.launchAddGoogleAccountOnDevice(context)
        if (res.launched) {
            _pendingAutoResumeGoogleSignIn.value = true
            val hint = when (res.mode) {
                GoogleAccountLaunchMode.DEVICE_ADD_ACCOUNT_SETTINGS ->
                    if (isBn) "Google অ্যাকাউন্ট যোগ বা তৈরি শেষ হলে YOU DVD অ্যাপে ফিরে আসুন — স্বয়ংক্রিয়ভাবে সাইন-ইন যাচাই হবে।"
                    else "Return to YOU DVD after adding/creating your Google account to finish sign-in."
                GoogleAccountLaunchMode.OFFICIAL_GOOGLE_SIGNUP_WEB ->
                    if (isBn) "Google-এর অফিসিয়াল অ্যাকাউন্ট তৈরির পেজ খোলা হয়েছে। অ্যাকাউন্ট তৈরি করে অ্যাপে ফিরে আসুন।"
                    else "Opened Google's official account creation page. Return to YOU DVD once finished."
                GoogleAccountLaunchMode.UNAVAILABLE -> ""
            }
            if (hint.isNotBlank()) {
                _googleAuthFeedbackMessage.value = hint
                emitMessage(hint)
            }
        } else {
            val msg = if (isBn) "ডিভাইসে Google অ্যাকাউন্ট পেজ বা ব্রাউজার খোলা যায়নি।" else res.errorMessage
            _googleAuthFeedbackMessage.value = msg
            emitMessage(msg)
        }
    }

    fun launchOfficialGoogleCreateWeb(context: Context) {
        val isBn = language.value == AppLanguage.BENGALI
        _showNoGoogleAccountDialog.value = false
        val res = GoogleSignInHelper.launchOfficialGoogleCreateWeb(context)
        if (res.launched) {
            _pendingAutoResumeGoogleSignIn.value = true
            val msg = if (isBn) {
                "Google-এর অফিসিয়াল সাইনআপ পেজ খোলা হয়েছে। অ্যাকাউন্ট তৈরি শেষ করে ফিরে আসুন।"
            } else {
                "Opened official Google Sign-Up page. Return to YOU DVD after creating your account."
            }
            _googleAuthFeedbackMessage.value = msg
            emitMessage(msg)
        } else {
            val msg = if (isBn) "অফিসিয়াল Google পেজ খোলা যায়নি।" else res.errorMessage
            _googleAuthFeedbackMessage.value = msg
            emitMessage(msg)
        }
    }

    fun onAppResumedCheckPendingGoogleSignIn(activity: Activity) {
        if (!_pendingAutoResumeGoogleSignIn.value || _isSigningInWithGoogle.value) return
        _pendingAutoResumeGoogleSignIn.value = false
        val linkMode = _pendingGoogleLinkMode.value
        signInWithGoogleCredential(activity, linkToCurrentMobileUser = linkMode)
    }

    fun attemptSilentGoogleSignInIfGuest(activity: Activity) {
        if (currentUserId.value != null || _isSigningInWithGoogle.value) return
        viewModelScope.launch {
            googleSignInHelper.attemptSilentSignIn(activity).onSuccess { profile ->
                repository.signInWithFirebaseGoogle(profile)
            }
        }
    }

    fun disconnectGoogleAccount() {
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.disconnectGoogleAccount(currentUserId.value)
                .onSuccess {
                    val msg = if (isBn) {
                        "Google সংযোগ নিরাপদে বিচ্ছিন্ন হয়েছে। আপনার চ্যানেল ও সব ডেটা সুরক্ষিত আছে।"
                    } else {
                        "Google account disconnected safely. Your channel and all data remain protected."
                    }
                    emitMessage(msg)
                }
                .onFailure { err ->
                    emitMessage(err.message ?: if (isBn) "Google সংযোগ বিচ্ছিন্ন করা যায়নি।" else "Cannot disconnect Google account.")
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            googleSignInHelper.signOut {
                repository.signOut()
            }
            emitMessage("Signed out. Guest browsing active.")
        }
    }

    fun createChannel(
        name: String,
        phone: String,
        email: String,
        category: String = "Entertainment",
        type: ChannelType = ChannelType.CREATOR,
        description: String = "",
        nidNumber: String = "",
        nidFrontImageUri: String = "",
        nidBackImageUri: String = "",
        selfieImageUri: String = "",
        onCreated: () -> Unit
    ) {
        val uid = currentUserId.value ?: run {
            emitMessage("Please sign in first.")
            return
        }
        viewModelScope.launch {
            repository.createChannel(
                ownerUserId = uid,
                name = name,
                phone = phone,
                email = email,
                category = category,
                channelType = type,
                description = description,
                nidNumber = nidNumber,
                nidFrontImageUri = nidFrontImageUri,
                nidBackImageUri = nidBackImageUri,
                selfieImageUri = selfieImageUri
            )
                .onSuccess {
                    emitMessage("Channel '${it.name}' created!")
                    onCreated()
                }
                .onFailure { emitMessage(it.message ?: "Failed to create channel") }
        }
    }

    fun updateChannelProfile(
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
        bannerOffsetY: Float? = null,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            repository.updateChannelProfile(
                channelId = channelId,
                name = name,
                handle = handle,
                description = description,
                category = category,
                linksCsv = linksCsv,
                location = location,
                featuredVideoId = featuredVideoId,
                avatarUri = avatarUri,
                bannerUri = bannerUri,
                businessCollabBox = businessCollabBox,
                businessContactEmail = businessContactEmail,
                bannerScale = bannerScale,
                bannerOffsetX = bannerOffsetX,
                bannerOffsetY = bannerOffsetY
            )
                .onSuccess {
                    emitMessage("Channel customized & saved.")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Update failed") }
        }
    }

    fun updateChannelBanner(
        channelId: String,
        bannerUri: String,
        bannerScale: Float = 1f,
        bannerOffsetX: Float = 0f,
        bannerOffsetY: Float = 0f,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateChannelBanner(
                channelId = channelId,
                actingUserId = currentUserId.value,
                bannerUri = bannerUri,
                bannerScale = bannerScale,
                bannerOffsetX = bannerOffsetX,
                bannerOffsetY = bannerOffsetY
            )
                .onSuccess {
                    emitMessage("চ্যানেল ব্যানার সংরক্ষণ করা হয়েছে।")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "ব্যানার সংরক্ষণ ব্যর্থ হয়েছে") }
        }
    }

    fun removeChannelBanner(
        channelId: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.removeChannelBanner(channelId = channelId, actingUserId = currentUserId.value)
                .onSuccess {
                    emitMessage("পুরোনো ব্যানার মুছে ফেলা হয়েছে।")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "ব্যানার মোছা যায়নি") }
        }
    }

    fun uploadVideo(
        title: String,
        tagline: String,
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
        trimStartSeconds: Long,
        trimEndSeconds: Long,
        filterPreset: VideoFilterPreset,
        muteAudio: Boolean,
        audienceType: AudienceType,
        isAiGenerated: Boolean,
        publishStatus: PublishStatus,
        scheduledPublishAt: Long?,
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
        textOverlaySpec: String = "",
        cutSegmentSpec: String = "",
        notifySubscribers: Boolean = false,
        onUploaded: () -> Unit
    ) {
        val uid = currentUserId.value ?: run {
            emitMessage("Sign in required.")
            return
        }
        viewModelScope.launch {
            repository.uploadVideo(
                ownerUserId = uid,
                title = title,
                tagline = tagline,
                description = description,
                contentType = contentType,
                category = category,
                tags = tags,
                mediaUri = mediaUri,
                thumbnailUri = thumbnailUri,
                posterUri = posterUri,
                releaseDate = releaseDate,
                aspectRatio = aspectRatio,
                fileSizeMb = fileSizeMb,
                durationSeconds = durationSeconds,
                trimStartSeconds = trimStartSeconds,
                trimEndSeconds = trimEndSeconds,
                filterPreset = filterPreset,
                muteAudio = muteAudio,
                audienceType = audienceType,
                isAiGenerated = isAiGenerated,
                publishStatus = publishStatus,
                scheduledPublishAt = scheduledPublishAt,
                playlistId = playlistId,
                videoLanguage = videoLanguage,
                recordingLocation = recordingLocation,
                hasPaidPromotion = hasPaidPromotion,
                commentPolicy = commentPolicy,
                allowRemix = allowRemix,
                isPremiere = isPremiere,
                ownsCopyright = ownsCopyright,
                isHd = isHd,
                hasSubtitles = hasSubtitles,
                cameraToolsUsedCsv = cameraToolsUsedCsv,
                textOverlaySpec = textOverlaySpec,
                cutSegmentSpec = cutSegmentSpec,
                notifySubscribers = notifySubscribers
            ).onSuccess {
                myChannel.value?.id?.let { chId -> refreshChannelAnalytics(chId) }
                val msg = when (it.publishStatus) {
                    PublishStatus.PUBLISHED -> "Published '${it.title}' to YOU DVD"
                    PublishStatus.UNLISTED -> "Saved '${it.title}' as Unlisted"
                    PublishStatus.SCHEDULED -> if (it.isPremiere) "Premiere scheduled for '${it.title}'" else "Scheduled '${it.title}'"
                    PublishStatus.DRAFT -> "Saved '${it.title}' as Private Draft"
                }
                emitMessage(msg)
                onUploaded()
            }.onFailure {
                emitMessage(it.message ?: "Upload failed")
            }
        }
    }

    fun publishVideoNow(videoId: String) {
        viewModelScope.launch {
            repository.publishVideoNow(videoId)
            emitMessage("Video is now Public!")
        }
    }

    fun updateVideoDetails(
        videoId: String,
        title: String,
        tagline: String,
        description: String,
        publishStatus: PublishStatus,
        playlistId: String,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            repository.updateVideoDetails(videoId, title, tagline, description, publishStatus, playlistId)
                .onSuccess {
                    emitMessage("Video details updated.")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Update failed") }
        }
    }

    fun deleteOwnerVideo(videoId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.deleteOwnerVideo(videoId, uid)
                .onSuccess { emitMessage("Video removed from channel.") }
                .onFailure { emitMessage(it.message ?: "Delete failed") }
        }
    }

    fun createPlaylist(title: String, description: String = "", onCreated: (PlaylistEntity) -> Unit = {}) {
        val uid = currentUserId.value ?: run {
            emitMessage("Sign in required.")
            return
        }
        viewModelScope.launch {
            repository.createPlaylist(uid, title, description)
                .onSuccess {
                    emitMessage("Playlist '${it.title}' created!")
                    onCreated(it)
                }
                .onFailure { emitMessage(it.message ?: "Could not create playlist") }
        }
    }

    fun openShortSession(videoId: String?) {
        _selectedShortSessionVideoId.value = videoId
    }

    fun assignVideoToPlaylist(videoId: String, playlistId: String, playlistTitle: String = "") {
        viewModelScope.launch {
            repository.assignVideoToPlaylist(videoId, playlistId)
            val label = playlistTitle.ifBlank { "Playlist" }
            emitMessage("Added to $label")
        }
    }

    fun addVideoToOwnedPlaylist(playlistId: String, videoId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.ownerAddVideoToPlaylist(currentUserId.value, playlistId, videoId)
                .onSuccess {
                    emitMessage("Playlist-এ শর্ট/ভিডিও যুক্ত করা হয়েছে।")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Playlist আপডেট ব্যর্থ হয়েছে।") }
        }
    }

    fun removeVideoFromOwnedPlaylist(playlistId: String, videoId: String) {
        viewModelScope.launch {
            repository.ownerRemoveVideoFromPlaylist(currentUserId.value, playlistId, videoId)
                .onSuccess { emitMessage("Playlist থেকে সরানো হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "সরানো সম্ভব হয়নি।") }
        }
    }

    fun movePlaylistVideoUp(playlistId: String, videoId: String) {
        viewModelScope.launch {
            repository.ownerReorderPlaylistVideo(currentUserId.value, playlistId, videoId, moveUp = true)
                .onFailure { emitMessage(it.message ?: "সিরিয়াল পরিবর্তন ব্যর্থ হয়েছে।") }
        }
    }

    fun movePlaylistVideoDown(playlistId: String, videoId: String) {
        viewModelScope.launch {
            repository.ownerReorderPlaylistVideo(currentUserId.value, playlistId, videoId, moveUp = false)
                .onFailure { emitMessage(it.message ?: "সিরিয়াল পরিবর্তন ব্যর্থ হয়েছে।") }
        }
    }

    fun addVideoToPersonalPlaylist(videoId: String, playlistTitle: String) {
        viewModelScope.launch {
            repository.addVideoToPersonalPlaylist(videoId, playlistTitle)
            emitMessage("Added to $playlistTitle")
        }
    }

    fun markNotInterested(videoId: String) {
        viewModelScope.launch {
            repository.markVideoNotInterested(videoId)
            emitMessage("Marked as Not Interested. Showing fewer similar videos.")
        }
    }

    fun undoNotInterested(videoId: String) {
        viewModelScope.launch {
            repository.undoVideoNotInterested(videoId)
            emitMessage("Restored video to Shorts feed.")
        }
    }

    fun createCommunityPost(
        text: String,
        imageUri: String = "",
        pollOptionA: String = "",
        pollOptionB: String = "",
        onPosted: () -> Unit
    ) {
        val uid = currentUserId.value ?: run {
            emitMessage("Sign in required.")
            return
        }
        viewModelScope.launch {
            repository.createCommunityPost(uid, text, imageUri, pollOptionA, pollOptionB)
                .onSuccess {
                    emitMessage("Community post published!")
                    onPosted()
                }
                .onFailure { emitMessage(it.message ?: "Post failed") }
        }
    }

    fun likeCommunityPost(postId: String) {
        if (currentUserId.value == null) {
            emitMessage("Please sign in to like posts.")
            return
        }
        viewModelScope.launch { repository.likeCommunityPost(postId) }
    }

    fun voteCommunityPoll(postId: String, optionIndex: Int) {
        viewModelScope.launch {
            repository.voteCommunityPoll(postId, currentUserId.value, optionIndex)
                .onSuccess { emitMessage("Vote recorded!") }
                .onFailure { emitMessage(it.message ?: "Sign in to vote") }
        }
    }

    fun toggleSubscription(channelId: String) {
        viewModelScope.launch {
            repository.toggleSubscription(currentUserId.value, channelId)
                .onSuccess { subbed ->
                    emitMessage(if (subbed) "Subscribed!" else "Unsubscribed")
                    myChannel.value?.id?.let { refreshChannelAnalytics(it) }
                }
                .onFailure { emitMessage(it.message ?: "Sign in required to subscribe") }
        }
    }

    fun toggleSubscriptionNotifications(channelId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.toggleSubscriptionNotifications(uid, channelId)
        }
    }

    fun toggleLike(videoId: String) {
        viewModelScope.launch {
            val uid = currentUserId.value
            if (uid == null) {
                emitMessage(if (language.value == AppLanguage.BENGALI) "লাইক করতে সাইন ইন করুন।" else "Sign in to like videos.")
                return@launch
            }
            val channel = repository.observeChannelByOwner(uid).first()
            if (channel == null) {
                emitMessage(
                    if (language.value == AppLanguage.BENGALI) {
                        "ভিডিওতে লাইক দিতে প্রথমে আলাদাভাবে আপনার চ্যানেল তৈরি করুন।"
                    } else {
                        "Create your channel separately before liking videos."
                    }
                )
                return@launch
            }
            repository.toggleLike(videoId, uid)
                .onFailure { emitMessage(it.message ?: "Sign in to like videos") }
        }
    }

    fun postComment(videoId: String, text: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val uid = currentUserId.value
            if (uid == null) {
                emitMessage(if (language.value == AppLanguage.BENGALI) "কমেন্ট করতে সাইন ইন করুন।" else "Sign in to comment.")
                return@launch
            }
            val channel = repository.observeChannelByOwner(uid).first()
            if (channel == null) {
                emitMessage(
                    if (language.value == AppLanguage.BENGALI) {
                        "কমেন্ট করতে প্রথমে আলাদাভাবে আপনার চ্যানেল তৈরি করুন।"
                    } else {
                        "Create your channel separately before commenting."
                    }
                )
                return@launch
            }
            repository.postComment(videoId, uid, text)
                .onSuccess { onDone() }
                .onFailure { emitMessage(it.message ?: "Sign in to comment") }
        }
    }

    fun recordShare(videoId: String) {
        viewModelScope.launch {
            repository.recordShare(videoId, currentUserId.value)
                .onSuccess { emitMessage("Share recorded!") }
                .onFailure { emitMessage(it.message ?: "Sign in to share") }
        }
    }

    fun toggleSaveVideo(videoId: String) {
        val uid = currentUserId.value ?: run {
            emitMessage("Please sign in to save videos.")
            return
        }
        viewModelScope.launch {
            val saved = repository.toggleSaveVideo(videoId, uid)
            emitMessage(if (saved) "Saved to your library!" else "Removed from saved videos")
        }
    }

    fun downloadVideo(video: VideoEntity, resolution: VideoResolutionOption = videoResolution.value, onComplete: () -> Unit = {}) {
        val uid = currentUserId.value ?: run {
            emitMessage("Please sign in to download videos.")
            return
        }
        viewModelScope.launch {
            repository.downloadVideoOffline(getApplication(), video, uid, resolution)
                .onSuccess {
                    emitMessage("Downloaded '${video.title}' (${resolution.label}) for offline viewing!")
                    onComplete()
                }
                .onFailure { emitMessage(it.message ?: "Download failed") }
        }
    }

    fun removeDownload(videoId: String) {
        viewModelScope.launch {
            repository.removeDownloadedVideo(videoId, currentUserId.value)
            emitMessage("Removed from downloads")
        }
    }

    fun deleteStudioComment(commentId: String) {
        viewModelScope.launch {
            repository.deleteChannelComment(commentId)
            emitMessage("Comment removed.")
        }
    }

    fun recordVideoViewStart(videoId: String) {
        viewModelScope.launch {
            repository.recordVideoViewStart(videoId)
        }
    }

    fun recordWatchSession(videoId: String, watchedSeconds: Long, completed: Boolean) {
        viewModelScope.launch {
            repository.recordWatchSession(videoId, currentUserId.value, watchedSeconds, completed)
            val video = repository.observeVideo(videoId).firstOrNull()
            val uid = currentUserId.value ?: "guest_local"
            val updatedLog = timeManagementRepository.recordVideoWatchSeconds(
                userId = uid,
                deltaSeconds = watchedSeconds,
                isShort = video?.contentType == ContentType.SHORT
            )
            _timeClockTickMs.value = System.currentTimeMillis()

            val features = ownerTimeFeatures.value
            val profile = myTimeProfile.value
            val manualSlots = myTimeItems.value.filter { it.itemType == TimeItemType.MANUAL_SLOT }
            val decision = com.example.ai.TimeManagementEngine.evaluateVideoAccess(
                ownerFeatures = features,
                profile = profile,
                todayLog = updatedLog,
                manualBlockSlots = manualSlots,
                nowMs = _timeClockTickMs.value
            )
            if (decision.shouldShowWarning && !updatedLog.warningShownToday) {
                timeManagementRepository.markWarningShownToday(uid)
                val lang = language.value
                val remText = TimeManagementStrings.formatDurationHms(decision.remainingWatchSecondsToday, lang)
                val msg = if (lang == AppLanguage.BENGALI) {
                    "সতর্কবার্তা: আজকের ভিডিও দেখার সময় প্রায় শেষ (বাকি $remText)।"
                } else {
                    "Watch limit warning: $remText remaining today."
                }
                emitMessage(msg)
                timeManagementRepository.sendNotificationIfAllowed(
                    title = TimeManagementStrings.featureTitle(TimeManagementFeatureKey.AUTOMATIC_WARNING, lang),
                    body = msg
                )
            }
            myChannel.value?.id?.let { refreshChannelAnalytics(it) }
        }
    }

    fun sendMessage(recipientUserId: String, text: String, imageUri: String = "", onSent: () -> Unit = {}) {
        val uid = currentUserId.value ?: run {
            emitMessage("Sign in to send messages.")
            return
        }
        viewModelScope.launch {
            repository.sendMessage(uid, recipientUserId, text, imageUri)
                .onSuccess { onSent() }
                .onFailure { emitMessage(it.message ?: "Failed to send") }
        }
    }

    fun acceptMessageRequest(threadId: String) {
        viewModelScope.launch { repository.acceptMessageRequest(threadId) }
    }

    fun blockMessageThread(threadId: String) {
        viewModelScope.launch {
            repository.blockMessageThread(threadId)
            emitMessage("Conversation blocked.")
        }
    }

    fun reportMessageThread(threadId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.reportMessageThread(threadId, uid)
            emitMessage("Conversation reported to YOU DVD Admin.")
        }
    }

    fun selectLiveRoom(broadcastId: String?) {
        _selectedLiveRoomId.value = broadcastId
    }

    fun startLive(title: String, category: String, onStarted: (LiveBroadcastEntity) -> Unit) {
        startSingleOrMultiLive(
            title = title,
            category = category,
            maxParticipants = 1,
            invitedChannelIds = emptyList(),
            onStarted = onStarted
        )
    }

    fun startSingleOrMultiLive(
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
        localRecordingUri: String = "",
        onStarted: (LiveBroadcastEntity) -> Unit = {}
    ) {
        val uid = currentUserId.value ?: run {
            emitMessage("Sign in required.")
            return
        }
        viewModelScope.launch {
            repository.startSingleOrMultiLiveBroadcast(
                ownerUserId = uid,
                title = title,
                category = category,
                maxParticipants = maxParticipants,
                invitedChannelIds = invitedChannelIds,
                resolutionLabel = resolutionLabel,
                bitrateKbps = bitrateKbps,
                recordingEnabled = recordingEnabled,
                thumbnailUri = thumbnailUri,
                description = description,
                hashtags = hashtags,
                tags = tags,
                chatEnabled = chatEnabled,
                voiceInputEnabled = voiceInputEnabled,
                autoUploadEnabled = autoUploadEnabled,
                localRecordingUri = localRecordingUri
            ).onSuccess {
                _selectedLiveRoomId.value = it.id
                onStarted(it)
            }.onFailure { emitMessage(it.message ?: "Unable to start live stream") }
        }
    }

    fun inviteChannelsToLive(broadcastId: String, targetChannelIds: List<String>, onDone: () -> Unit = {}) {
        val uid = currentUserId.value ?: run {
            emitMessage("Sign in required.")
            return
        }
        viewModelScope.launch {
            repository.inviteChannelsToLive(broadcastId, uid, targetChannelIds)
                .onSuccess { list ->
                    emitMessage("${list.size} টি চ্যানেলে লাইভ ইনভাইটেশন পাঠানো হয়েছে!")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "ইনভাইট পাঠানো যায়নি") }
        }
    }

    fun respondToLiveInvitation(invitationId: String, accept: Boolean, onJoined: (LiveBroadcastEntity?) -> Unit = {}) {
        val uid = currentUserId.value ?: run {
            emitMessage("Sign in required.")
            return
        }
        viewModelScope.launch {
            repository.respondToLiveInvitation(invitationId, uid, accept)
                .onSuccess { broadcast ->
                    if (broadcast != null) {
                        _selectedLiveRoomId.value = broadcast.id
                        emitMessage("${broadcast.channelName}-এর লাইভে যুক্ত হয়েছেন!")
                    } else {
                        emitMessage("ইনভাইটেশন বাতিল করা হয়েছে।")
                    }
                    onJoined(broadcast)
                }
                .onFailure { emitMessage(it.message ?: "ইনভাইটেশন প্রক্রিয়া ব্যর্থ") }
        }
    }

    fun removeGuestFromLive(broadcastId: String, participantId: String, onDone: () -> Unit = {}) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.removeGuestFromLive(broadcastId, participantId, uid)
                .onSuccess { onDone() }
                .onFailure { emitMessage(it.message ?: "অ্যাকশন অনুমোদিত নয়") }
        }
    }

    fun toggleLiveParticipantMic(broadcastId: String, participantId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.toggleParticipantMic(broadcastId, participantId, uid)
                .onFailure { emitMessage(it.message ?: "মাইক্রোফোন পরিবর্তন ব্যর্থ") }
        }
    }

    fun toggleLiveParticipantCamera(broadcastId: String, participantId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.toggleParticipantCamera(broadcastId, participantId, uid)
                .onFailure { emitMessage(it.message ?: "ক্যামেরা পরিবর্তন ব্যর্থ") }
        }
    }

    fun toggleLiveParticipantScreenShare(broadcastId: String, participantId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.toggleParticipantScreenShare(broadcastId, participantId, uid)
                .onFailure { emitMessage(it.message ?: "স্ক্রিন শেয়ার পরিবর্তন ব্যর্থ") }
        }
    }

    fun updateLiveStreamSettings(
        broadcastId: String,
        maxParticipants: Int,
        resolutionLabel: String,
        bitrateKbps: Int,
        recordingEnabled: Boolean,
        onDone: () -> Unit = {}
    ) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.updateLiveStreamSettings(
                broadcastId = broadcastId,
                actingUserId = uid,
                maxParticipants = maxParticipants,
                resolutionLabel = resolutionLabel,
                bitrateKbps = bitrateKbps,
                recordingEnabled = recordingEnabled
            ).onSuccess {
                emitMessage("লাইভ সেটিংস আপডেট হয়েছে।")
                onDone()
            }.onFailure { emitMessage(it.message ?: "সেটিংস আপডেট ব্যর্থ") }
        }
    }

    fun updateLiveRoomRuntimeFlags(
        broadcastId: String,
        chatEnabled: Boolean? = null,
        voiceInputEnabled: Boolean? = null,
        multiGuestEnabled: Boolean? = null,
        recordingEnabled: Boolean? = null,
        autoUploadEnabled: Boolean? = null,
        localRecordingUri: String? = null
    ) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.updateLiveRoomRuntimeFlags(
                broadcastId = broadcastId,
                actingUserId = uid,
                chatEnabled = chatEnabled,
                voiceInputEnabled = voiceInputEnabled,
                multiGuestEnabled = multiGuestEnabled,
                recordingEnabled = recordingEnabled,
                autoUploadEnabled = autoUploadEnabled,
                localRecordingUri = localRecordingUri
            ).onFailure { emitMessage(it.message ?: "কন্ট্রোল পরিবর্তন ব্যর্থ") }
        }
    }

    fun joinLiveViewer(broadcastId: String) {
        _selectedLiveRoomId.value = broadcastId
        viewModelScope.launch { repository.joinLiveViewer(broadcastId) }
    }

    fun sendLiveChat(broadcastId: String, text: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.sendLiveChat(broadcastId, currentUserId.value, text)
                .onSuccess { onDone() }
                .onFailure { emitMessage(it.message ?: "Sign in to chat") }
        }
    }

    fun endLive(broadcastId: String, saveAsVideo: Boolean, onEnded: () -> Unit) {
        viewModelScope.launch {
            repository.endLiveBroadcast(broadcastId, currentUserId.value, saveAsVideo)
                .onSuccess { savedId ->
                    _selectedLiveRoomId.value = null
                    emitMessage(if (savedId != null) "লাইভ শেষ হয়েছে এবং ভিডিওতে প্রকাশিত হয়েছে!" else "লাইভ সম্প্রচার শেষ হয়েছে।")
                    onEnded()
                }
                .onFailure { emitMessage(it.message ?: "Failed to end live") }
        }
    }

    fun ownerUpdateLiveGovernanceConfig(config: LiveGovernanceConfigEntity) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.ownerUpdateLiveGovernanceConfig(uid, config)
                .onSuccess { emitMessage("চেয়ারম্যান লাইভ গভার্নেন্স সেটিংস সংরক্ষিত হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "সেটিংস সংরক্ষণ ব্যর্থ") }
        }
    }

    fun ownerSaveLiveManagementSettings(
        statuses: Map<LiveManagementFeatureKey, LiveFeatureStatus>,
        maxGuestsLimit: Int,
        defaultVoiceLanguageCode: String,
        requireExplicitChannelLiveApproval: Boolean,
        onSaved: () -> Unit = {}
    ) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.ownerSaveLiveManagementSettings(
                actingUserId = uid,
                statuses = statuses,
                maxGuestsLimit = maxGuestsLimit,
                defaultVoiceLanguageCode = defaultVoiceLanguageCode,
                requireExplicitChannelLiveApproval = requireExplicitChannelLiveApproval
            ).onSuccess {
                emitMessage("লাইভ ম্যানেজমেন্ট সেটিংস সফলভাবে সংরক্ষিত হয়েছে।")
                onSaved()
            }.onFailure {
                emitMessage(it.message ?: "সেটিংস সংরক্ষণ ব্যর্থ হয়েছে")
            }
        }
    }

    fun ownerResetLiveManagementDefaults(onReset: () -> Unit = {}) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.ownerResetLiveManagementDefaults(uid)
                .onSuccess {
                    emitMessage("সকল লাইভ ফিচার ডিফল্ট অবস্থায় (ON) রিসেট হয়েছে।")
                    onReset()
                }
                .onFailure {
                    emitMessage(it.message ?: "রিসেট করা যায়নি")
                }
        }
    }

    fun ownerCheckLiveFeatureStatus(targetKey: LiveManagementFeatureKey? = null) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.ownerCheckLiveFeatureStatus(uid, targetKey)
                .onSuccess { results ->
                    val healthy = results.count { it.overallBadge == LiveDiagnosticOverallBadge.HEALTHY }
                    val pending = results.count { it.overallBadge == LiveDiagnosticOverallBadge.LOCAL_READY_CLOUD_PENDING }
                    val action = results.count { it.overallBadge == LiveDiagnosticOverallBadge.ACTION_REQUIRED }
                    val msg = if (targetKey != null && results.isNotEmpty()) {
                        "${targetKey.titleBn}: ${results.first().overallBadge.labelBn}"
                    } else {
                        "স্ট্যাটাস চেক সম্পন্ন: $healthy সক্রিয়, $pending সার্ভার বাকি, $action অনুমতি/সমস্যা বাকি"
                    }
                    emitMessage(msg)
                }
                .onFailure {
                    emitMessage(it.message ?: "স্ট্যাটাস চেক ব্যর্থ হয়েছে")
                }
        }
    }

    fun requestChannelLiveApproval(channelId: String, note: String = "") {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.requestChannelLiveApproval(uid, channelId, note)
                .onSuccess { emitMessage("লাইভ অনুমোদনের আবেদন চেয়ারম্যানের কাছে পাঠানো হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "আবেদন পাঠানো যায়নি") }
        }
    }

    fun ownerSetChannelLivePermission(channelId: String, status: ChannelLiveStatus, note: String = "") {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.ownerSetChannelLivePermission(uid, channelId, status, note)
                .onSuccess { emitMessage("চ্যানেল লাইভ অনুমতি '${status.labelBn}' করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "অনুমতি পরিবর্তন ব্যর্থ") }
        }
    }

    fun ownerAssignLiveRole(
        targetUserId: String,
        role: LiveGovernanceRole,
        broadcastId: String = "GLOBAL",
        permissions: Set<LiveDelegatedPermission>,
        isActive: Boolean = true
    ) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.ownerAssignLiveRole(uid, targetUserId, role, broadcastId, permissions, isActive)
                .onSuccess { emitMessage("${it.userName}-কে '${role.labelBn}' অনুমতি দেওয়া হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "রোল নির্ধারণ ব্যর্থ") }
        }
    }

    fun ownerDeleteLiveRoleAssignment(assignmentId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.ownerDeleteLiveRoleAssignment(uid, assignmentId)
                .onSuccess { emitMessage("অ্যাডমিন/মডারেটর অনুমতি বাতিল করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "বাতিল ব্যর্থ") }
        }
    }

    fun adminStopLiveBroadcast(broadcastId: String, reason: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.adminStopLiveBroadcast(uid, broadcastId, reason)
                .onSuccess { emitMessage("লাইভটি প্রশাসনিকভাবে বন্ধ করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "প্রশাসনিক স্টপ ব্যর্থ") }
        }
    }

    fun saveChannelLivePreSettings(settings: LivePreSettingsEntity, onDone: () -> Unit = {}) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.saveChannelLivePreSettings(uid, settings)
                .onSuccess {
                    emitMessage("প্রি-লাইভ সেটিংস সংরক্ষিত হয়েছে।")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "সেটিংস সংরক্ষণ ব্যর্থ") }
        }
    }

    fun startSharedMedia(
        broadcastId: String,
        mediaType: LiveSharedMediaType,
        title: String,
        fileUri: String,
        mimeType: String,
        totalPages: Int = 1,
        editableParticipantIds: List<String> = emptyList()
    ) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.startSharedMedia(
                actingUserId = uid,
                broadcastId = broadcastId,
                mediaType = mediaType,
                title = title,
                fileUri = fileUri,
                mimeType = mimeType,
                totalPages = totalPages,
                editableParticipantIds = editableParticipantIds
            ).onSuccess {
                emitMessage("${mediaType.labelBn} লাইভ স্টেজে শেয়ার করা হয়েছে।")
            }.onFailure { emitMessage(it.message ?: "মিডিয়া শেয়ার ব্যর্থ") }
        }
    }

    fun updateSharedMediaViewport(
        broadcastId: String,
        currentPage: Int? = null,
        zoomScale: Float? = null,
        isPlaying: Boolean? = null,
        playbackPositionMs: Long? = null
    ) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.updateSharedMediaViewport(uid, broadcastId, currentPage, zoomScale, isPlaying, playbackPositionMs)
                .onFailure { emitMessage(it.message ?: "মিডিয়া নিয়ন্ত্রণ ব্যর্থ") }
        }
    }

    fun addSharedMediaAnnotation(broadcastId: String, annotation: LiveAnnotationItem) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.addSharedMediaAnnotation(uid, broadcastId, annotation)
                .onFailure { emitMessage(it.message ?: "অ্যানোটেশন অনুমোদিত নয়") }
        }
    }

    fun undoOrRedoSharedMediaAnnotation(broadcastId: String, isUndo: Boolean) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.undoOrRedoSharedMediaAnnotation(uid, broadcastId, isUndo)
                .onFailure { emitMessage(it.message ?: "Undo/Redo অনুমোদিত নয়") }
        }
    }

    fun clearSharedMediaAnnotations(broadcastId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.clearSharedMediaAnnotations(uid, broadcastId)
                .onFailure { emitMessage(it.message ?: "মুছে ফেলা অনুমোদিত নয়") }
        }
    }

    fun updateSharedMediaEditableParticipants(broadcastId: String, participantIds: List<String>) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.updateSharedMediaEditableParticipants(uid, broadcastId, participantIds)
                .onSuccess { emitMessage("ডকুমেন্ট এডিট অনুমতি আপডেট হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "অনুমতি আপডেট ব্যর্থ") }
        }
    }

    fun stopSharedMedia(broadcastId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.stopSharedMedia(uid, broadcastId)
                .onSuccess { emitMessage("মিডিয়া প্রদর্শন বন্ধ করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "বন্ধ করা যায়নি") }
        }
    }

    fun reportLiveChatMessage(chatId: String, reason: String = "Inappropriate chat message") {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.reportLiveChatMessage(uid, chatId, reason)
                .onSuccess { emitMessage("মন্তব্যটি রিপোর্ট করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "রিপোর্ট ব্যর্থ") }
        }
    }

    fun moderateDeleteLiveChatMessage(broadcastId: String, chatId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.moderateDeleteLiveChatMessage(uid, broadcastId, chatId)
                .onSuccess { emitMessage("মন্তব্য মুছে ফেলা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "মডারেট ব্যর্থ") }
        }
    }

    fun moderateBlockChatUser(broadcastId: String, targetUserId: String, targetUserName: String, reason: String = "Chat violation") {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.moderateBlockChatUser(uid, broadcastId, targetUserId, targetUserName, reason)
                .onSuccess { emitMessage("$targetUserName-কে চ্যাট থেকে ব্লক করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "ব্লক ব্যর্থ") }
        }
    }

    fun unblockChatUser(broadcastId: String, targetUserId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.unblockChatUser(uid, broadcastId, targetUserId)
                .onSuccess { emitMessage("ইউজার আনব্লক করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "আনব্লক ব্যর্থ") }
        }
    }

    fun respondJointPublishConsent(broadcastId: String, channelId: String, approve: Boolean) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.respondJointPublishConsent(uid, broadcastId, channelId, approve)
                .onSuccess {
                    emitMessage(
                        if (approve) "যৌথ লাইভ ভিডিও আপনার চ্যানেলে প্রকাশের সম্মতি নিশ্চিত হয়েছে।"
                        else "যৌথ লাইভ ভিডিও প্রকাশ প্রত্যাখ্যান করা হয়েছে।"
                    )
                }
                .onFailure { emitMessage(it.message ?: "সম্মতি সংরক্ষণ ব্যর্থ") }
        }
    }

    fun retryFailedRecordingPublish(jobId: String) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.retryFailedRecordingPublish(uid, jobId)
                .onSuccess { emitMessage("পুনঃচেষ্টা সফল! ভিডিও প্রকাশিত হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "পুনঃচেষ্টা ব্যর্থ হয়েছে") }
        }
    }

    fun applyForMonetization(targetLevelId: String? = null, applicantNote: String = "") {
        val chId = myChannel.value?.id ?: return
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.applyForMonetization(chId, targetLevelId, applicantNote)
                .onSuccess {
                    emitMessage(
                        if (isBn) "মনিটাইজেশন আবেদন মালিকের পর্যালোচনার জন্য জমা হয়েছে!"
                        else "Monetization application submitted for Owner review!"
                    )
                }
                .onFailure { emitMessage(it.message ?: "Not yet eligible") }
        }
    }

    fun sendSupportMessage(channelId: String, senderRole: String, message: String, attachmentNote: String, onSent: () -> Unit) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.sendSupportMessage(channelId, uid, senderRole, message, attachmentNote)
                .onSuccess { onSent() }
                .onFailure { emitMessage(it.message ?: "Failed to send") }
        }
    }

    fun addPaymentAccount(
        methodType: PaymentMethodType,
        accountTitle: String,
        accountNumber: String,
        bankOrBranch: String,
        onAdded: () -> Unit
    ) {
        val chId = myChannel.value?.id ?: return
        viewModelScope.launch {
            repository.addPaymentAccount(chId, methodType, accountTitle, accountNumber, bankOrBranch)
                .onSuccess {
                    emitMessage("${methodType.displayName} অ্যাকাউন্ট জমা হয়েছে (অ্যাডমিন যাচাই অপেক্ষমাণ)।")
                    onAdded()
                }
                .onFailure { emitMessage(it.message ?: "Invalid account") }
        }
    }

    fun submitBangladeshMfsAccount(
        channelOwnerName: String,
        channelName: String,
        providerId: String,
        accountHolderName: String,
        mobileNumber: String,
        mfsMode: MfsAccountMode,
        contactMobileNumber: String,
        onSuccess: () -> Unit = {}
    ) {
        val uid = currentUserId.value ?: run {
            emitMessage("আগে সাইন ইন করুন।")
            return
        }
        val chId = myChannel.value?.id ?: run {
            emitMessage("আগে একটি চ্যানেল তৈরি করুন।")
            return
        }
        viewModelScope.launch {
            repository.submitBangladeshMfsAccount(
                channelId = chId,
                ownerUserId = uid,
                channelOwnerName = channelOwnerName,
                channelName = channelName,
                providerId = providerId,
                accountHolderName = accountHolderName,
                mobileNumber = mobileNumber,
                mfsMode = mfsMode,
                contactMobileNumber = contactMobileNumber
            ).onSuccess {
                emitMessage("${it.providerDisplayName} অ্যাকাউন্ট জমা হয়েছে — অ্যাডমিন যাচাই অপেক্ষমাণ।")
                onSuccess()
            }.onFailure {
                emitMessage(it.message ?: "মোবাইল ব্যাংকিং তথ্য জমা ব্যর্থ হয়েছে।")
            }
        }
    }

    fun submitBangladeshBankAccount(
        channelOwnerName: String,
        channelName: String,
        bankId: String,
        accountHolderName: String,
        accountNumber: String,
        branchName: String,
        districtName: String,
        routingNumber: String,
        bankAccountType: BankAccountCategoryType,
        contactMobileNumber: String,
        onSuccess: () -> Unit = {}
    ) {
        val uid = currentUserId.value ?: run {
            emitMessage("আগে সাইন ইন করুন।")
            return
        }
        val chId = myChannel.value?.id ?: run {
            emitMessage("আগে একটি চ্যানেল তৈরি করুন।")
            return
        }
        viewModelScope.launch {
            repository.submitBangladeshBankAccount(
                channelId = chId,
                ownerUserId = uid,
                channelOwnerName = channelOwnerName,
                channelName = channelName,
                bankId = bankId,
                accountHolderName = accountHolderName,
                accountNumber = accountNumber,
                branchName = branchName,
                districtName = districtName,
                routingNumber = routingNumber,
                bankAccountType = bankAccountType,
                contactMobileNumber = contactMobileNumber
            ).onSuccess {
                emitMessage("${it.providerDisplayName} ব্যাংক অ্যাকাউন্ট জমা হয়েছে — অ্যাডমিন যাচাই অপেক্ষমাণ।")
                onSuccess()
            }.onFailure {
                emitMessage(it.message ?: "ব্যাংক অ্যাকাউন্ট তথ্য জমা ব্যর্থ হয়েছে।")
            }
        }
    }

    fun requestWithdrawal(account: PaymentAccountEntity, amountBdt: Double, onRequested: () -> Unit) {
        val chId = myChannel.value?.id ?: return
        viewModelScope.launch {
            repository.requestWithdrawal(chId, account, amountBdt)
                .onSuccess {
                    emitMessage("Withdrawal request submitted for Admin verification.")
                    onRequested()
                }
                .onFailure { emitMessage(it.message ?: "Withdrawal failed") }
        }
    }

    fun submitReport(
        targetType: String,
        targetId: String,
        targetTitle: String,
        reason: String,
        isCopyright: Boolean,
        proof: String,
        onSubmitted: () -> Unit
    ) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, targetTitle, currentUserId.value, reason, isCopyright, proof)
                .onSuccess {
                    emitMessage("Report submitted to moderation team.")
                    onSubmitted()
                }
                .onFailure { emitMessage(it.message ?: "Sign in required to report") }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    // Admin & Owner Actions
    fun adminReviewMonetization(channelId: String, approved: Boolean, note: String) {
        viewModelScope.launch {
            repository.adminReviewMonetization(channelId, approved, note, actingUserId = currentUserId.value)
                .onSuccess { emitMessage(if (approved) "Channel monetization approved." else "Application rejected.") }
                .onFailure { emitMessage(it.message ?: "Action failed") }
        }
    }

    fun adminProcessWithdrawal(withdrawalId: String, status: WithdrawalStatus, note: String) {
        viewModelScope.launch {
            repository.adminProcessWithdrawal(withdrawalId, status, note, actingUserId = currentUserId.value)
                .onSuccess { emitMessage("Withdrawal marked: ${status.label}") }
                .onFailure { emitMessage(it.message ?: "Action failed") }
        }
    }

    fun adminReviewPaymentAccount(
        accountId: String,
        status: PaymentAccountVerificationStatus,
        note: String = ""
    ) {
        viewModelScope.launch {
            repository.ownerReviewPaymentAccount(currentUserId.value, accountId, status, note)
                .onSuccess {
                    emitMessage("পেমেন্ট অ্যাকাউন্ট স্ট্যাটাস: ${status.bilingualLabel}")
                    refreshOwnerPaymentCenter()
                }
                .onFailure {
                    emitMessage(it.message ?: "স্ট্যাটাস আপডেট ব্যর্থ হয়েছে।")
                }
        }
    }

    fun adminModerateVideo(videoId: String, approved: Boolean, flagged: Boolean) {
        viewModelScope.launch {
            repository.adminModerateVideo(videoId, approved, flagged, actingUserId = currentUserId.value)
                .onSuccess { emitMessage("Video moderation updated.") }
                .onFailure { emitMessage(it.message ?: "Moderation failed") }
        }
    }

    fun adminResolveReport(report: ReportEntity, status: ReportStatus, resolution: String) {
        viewModelScope.launch {
            repository.adminResolveReport(report, status, resolution, actingUserId = currentUserId.value)
                .onSuccess { emitMessage("Report updated.") }
                .onFailure { emitMessage(it.message ?: "Report update failed") }
        }
    }

    fun adminSetUserBlocked(userId: String, blocked: Boolean) {
        viewModelScope.launch {
            repository.adminSetUserBlocked(userId, blocked, actingUserId = currentUserId.value)
                .onSuccess { emitMessage(if (blocked) "User blocked." else "User unblocked.") }
                .onFailure { emitMessage(it.message ?: "Unable to update user status") }
        }
    }

    fun adminSetChannelApproved(channelId: String, approved: Boolean) {
        viewModelScope.launch {
            repository.adminSetChannelApproved(channelId, approved, actingUserId = currentUserId.value)
                .onSuccess { emitMessage(if (approved) "Channel approved." else "Channel suspended.") }
                .onFailure { emitMessage(it.message ?: "Channel update failed") }
        }
    }

    fun adminUpdatePlatformConfig(config: PlatformConfigEntity) {
        viewModelScope.launch {
            repository.adminUpdatePlatformConfig(config, actingUserId = currentUserId.value)
                .onSuccess {
                    myChannel.value?.id?.let { refreshChannelAnalytics(it) }
                    emitMessage("Platform configuration saved.")
                }
                .onFailure { emitMessage(it.message ?: "Permission denied") }
        }
    }

    fun adminSendNotification(
        audience: String,
        selectedChannelIds: Set<String>,
        category: String,
        title: String,
        body: String,
        onSent: () -> Unit
    ) {
        viewModelScope.launch {
            repository.adminSendTargetedNotification(
                audience,
                selectedChannelIds,
                category,
                title,
                body,
                actingUserId = currentUserId.value
            ).onSuccess {
                emitMessage("Notification dispatched ($audience).")
                onSent()
            }.onFailure {
                emitMessage(it.message ?: "Failed to send notification")
            }
        }
    }

    fun ownerUpdateVerificationControls(controls: ChannelVerificationControlConfigEntity) {
        viewModelScope.launch {
            repository.ownerUpdateVerificationControls(currentUserId.value, controls)
                .onSuccess { emitMessage("ভেরিফিকেশন কন্ট্রোল আপডেট করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Control update failed") }
        }
    }

    suspend fun loadGeoDivisions(countryIso: String): List<GeoAdminUnitEntity> =
        repository.getGeoDivisions(countryIso)

    suspend fun loadGeoDistricts(countryIso: String, divisionId: String): List<GeoAdminUnitEntity> =
        repository.getGeoDistricts(countryIso, divisionId)

    suspend fun loadGeoThanas(countryIso: String, districtId: String): List<GeoAdminUnitEntity> =
        repository.getGeoThanas(countryIso, districtId)

    suspend fun loadGeoPostOffices(countryIso: String, thanaId: String): List<GeoAdminUnitEntity> =
        repository.getGeoPostOffices(countryIso, thanaId)

    fun submitChannelVerification(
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
        isEnhancedV2Form: Boolean = false,
        onSubmitted: () -> Unit = {}
    ) {
        val uid = currentUserId.value ?: run {
            emitMessage("Please sign in first.")
            return
        }
        val chId = myChannel.value?.id ?: run {
            emitMessage("Please create a channel first.")
            return
        }
        viewModelScope.launch {
            repository.submitChannelVerification(
                channelId = chId,
                ownerUserId = uid,
                channelName = channelName,
                ownerFullName = ownerFullName,
                nidCardNumber = nidCardNumber,
                nidFrontImageUri = nidFrontImageUri,
                nidBackImageUri = nidBackImageUri,
                selfieImageUri = selfieImageUri,
                countryName = countryName,
                divisionCity = divisionCity,
                thanaPostVillage = thanaPostVillage,
                fullBiodata = fullBiodata,
                phone = phone,
                email = email,
                category = category,
                description = description,
                dateOfBirth = dateOfBirth,
                nationality = nationality,
                gender = gender,
                alternatePhone = alternatePhone,
                documentType = documentType,
                passportOrAltIdNumber = passportOrAltIdNumber,
                passportOrAltIdImageUri = passportOrAltIdImageUri,
                documentExpiryDate = documentExpiryDate,
                liveFaceVerified = liveFaceVerified,
                liveFaceNote = liveFaceNote,
                faceMatchVerified = faceMatchVerified,
                faceMatchScorePercent = faceMatchScorePercent,
                countryCode = countryCode,
                divisionOrState = divisionOrState,
                districtOrCity = districtOrCity,
                thanaOrLocalArea = thanaOrLocalArea,
                postOffice = postOffice,
                postalCode = postalCode,
                villageStreetAddress = villageStreetAddress,
                consentSubmitOwnId = consentSubmitOwnId,
                consentVerifyIdentity = consentVerifyIdentity,
                consentSecureStorage = consentSecureStorage,
                isEnhancedV2Form = isEnhancedV2Form
            ).onSuccess {
                emitMessage("চ্যানেল ভেরিফিকেশন আবেদন সফলভাবে জমা হয়েছে!")
                onSubmitted()
            }.onFailure {
                emitMessage(it.message ?: "Verification submission failed")
            }
        }
    }

    fun requestVerificationCorrection(correctionNote: String, onDone: () -> Unit = {}) {
        val uid = currentUserId.value ?: return
        val chId = myChannel.value?.id ?: return
        viewModelScope.launch {
            repository.requestVerificationInfoCorrection(chId, uid, correctionNote)
                .onSuccess {
                    emitMessage("তথ্য সংশোধনের আবেদন পাঠানো হয়েছে।")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Correction request failed") }
        }
    }

    fun eraseSensitiveVerificationData(channelId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.eraseSensitiveVerificationData(channelId, currentUserId.value)
                .onSuccess {
                    emitMessage("সংবেদনশীল KYC নথি নিরাপদে মুছে ফেলা হয়েছে।")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Data erasure failed") }
        }
    }

    fun adminReviewChannelVerification(channelId: String, approved: Boolean, note: String) {
        viewModelScope.launch {
            repository.adminReviewChannelVerification(channelId, approved, note, actingUserId = currentUserId.value)
                .onSuccess { emitMessage(if (approved) "চ্যানেল ভেরিফাই সম্পন্ন হয়েছে।" else "আবেদন প্রত্যাখ্যান করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Review failed") }
        }
    }

    // YOU DVD Ads Center & Control Center
    fun submitAdCampaign(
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
        paymentProofUri: String = "",
        onSubmitted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.submitAdCampaign(
                applicantUserId = currentUserId.value,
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
            ).onSuccess {
                emitMessage("বিজ্ঞাপনের আবেদন জমা হয়েছে (${it.companyName})")
                onSubmitted()
            }.onFailure {
                emitMessage(it.message ?: "বিজ্ঞাপনের আবেদন জমা ব্যর্থ হয়েছে")
            }
        }
    }

    fun resubmitAdRevision(
        campaignId: String,
        newVideoUri: String,
        newTxnRef: String,
        newPaymentProofUri: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.resubmitAdRevision(currentUserId.value, campaignId, newVideoUri, newTxnRef, newPaymentProofUri)
                .onSuccess {
                    emitMessage("সংশোধিত আবেদন পুনরায় জমা হয়েছে")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Update failed") }
        }
    }

    fun ownerVerifyAdVideo(campaignId: String, approved: Boolean, note: String) {
        viewModelScope.launch {
            repository.ownerVerifyAdVideo(currentUserId.value, campaignId, approved, note)
                .onSuccess {
                    emitMessage(if (approved) "Ad video verified." else "Returned for revision.")
                }
                .onFailure { emitMessage(it.message ?: "Permission denied") }
        }
    }

    fun ownerVerifyAdPayment(campaignId: String, useGatewayServerCheck: Boolean, verified: Boolean, note: String) {
        viewModelScope.launch {
            repository.ownerVerifyAdPayment(currentUserId.value, campaignId, useGatewayServerCheck, verified, note)
                .onSuccess { emitMessage(it.paymentGatewayServerNote) }
                .onFailure { emitMessage(it.message ?: "Payment verification error") }
        }
    }

    fun ownerUpdateAdCampaignStatus(
        campaignId: String,
        newStatus: AdCampaignStatus,
        assignedChannelId: String = "",
        assignedPlacementNote: String = "",
        adminNote: String = ""
    ) {
        viewModelScope.launch {
            repository.ownerUpdateAdCampaignStatus(
                currentUserId.value,
                campaignId,
                newStatus,
                assignedChannelId,
                assignedPlacementNote,
                adminNote
            ).onSuccess {
                emitMessage("Ad campaign updated: ${newStatus.label(language.value)}")
            }.onFailure {
                emitMessage(it.message ?: "Status update failed")
            }
        }
    }

    fun ownerModifyAdCampaignTerms(
        campaignId: String,
        newCampaignDays: Int,
        newDailyMinutesLimit: Int,
        newTargetImpressions: Long,
        newSkipAfterSeconds: Int,
        newIsSkippable: Boolean,
        note: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.ownerModifyAdCampaignTerms(
                actingUserId = currentUserId.value,
                campaignId = campaignId,
                newCampaignDays = newCampaignDays,
                newDailyMinutesLimit = newDailyMinutesLimit,
                newTargetImpressions = newTargetImpressions,
                newSkipAfterSeconds = newSkipAfterSeconds,
                newIsSkippable = newIsSkippable,
                note = note
            ).onSuccess {
                emitMessage("Campaign rules updated by Owner.")
                onDone()
            }.onFailure { emitMessage(it.message ?: "Update failed") }
        }
    }

    fun ownerUpsertAdPackage(pkg: AdPackageEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.ownerUpsertAdPackage(currentUserId.value, pkg)
                .onSuccess {
                    emitMessage("প্যাকেজ সংরক্ষিত হয়েছে (${it.name})")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Package save failed") }
        }
    }

    fun ownerToggleAdPackage(packageId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleAdPackage(currentUserId.value, packageId, enabled)
                .onSuccess { emitMessage("${it.name}: ${if (enabled) "ON" else "OFF"}") }
                .onFailure { emitMessage(it.message ?: "Update failed") }
        }
    }

    fun ownerDeleteAdPackage(packageId: String) {
        viewModelScope.launch {
            repository.ownerDeleteAdPackage(currentUserId.value, packageId)
                .onSuccess { emitMessage("Package deleted.") }
                .onFailure { emitMessage(it.message ?: "Delete failed") }
        }
    }

    fun ownerUpsertAdTypeConfig(typeConfig: AdTypeConfigEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.ownerUpsertAdTypeConfig(currentUserId.value, typeConfig)
                .onSuccess {
                    emitMessage("${it.nameEn}: ${if (it.isEnabled) "ON" else "OFF"}")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Ad type save failed") }
        }
    }

    fun ownerToggleAdBdPaymentMethod(method: AdBangladeshPaymentMethod, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleAdBdPaymentMethod(currentUserId.value, method, enabled)
                .onSuccess {
                    emitMessage("${method.label(language.value)}: ${if (enabled) "চালু (ON)" else "বন্ধ (OFF)"}")
                }
                .onFailure { emitMessage(it.message ?: "Permission denied") }
        }
    }

    fun ownerToggleAdIntlPaymentMethod(method: AdInternationalPaymentMethod, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleAdIntlPaymentMethod(currentUserId.value, method, enabled)
                .onSuccess {
                    emitMessage("${method.brandName}: ${if (enabled) "✓ চালু (Enabled)" else "✕ বন্ধ (Disabled)"}")
                }
                .onFailure { emitMessage(it.message ?: "Permission denied") }
        }
    }

    fun ownerUpdateAdPlatformConfig(config: AdPlatformConfigEntity) {
        viewModelScope.launch {
            repository.ownerUpdateAdPlatformConfig(currentUserId.value, config)
                .onSuccess { emitMessage("YOU DVD Ads Control Center সেটিংস সংরক্ষিত হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Permission denied") }
        }
    }

    fun recordAdImpression(campaignId: String) {
        viewModelScope.launch {
            repository.recordAdPlaybackEvent(campaignId, AdPlaybackEventType.IMPRESSION)
        }
    }

    fun recordAdPlaybackEvent(campaignId: String, eventType: AdPlaybackEventType, secondsDelta: Long = 0L) {
        viewModelScope.launch {
            repository.recordAdPlaybackEvent(campaignId, eventType, secondsDelta)
        }
    }

    fun exportOwnerAdReportCsv(
        context: android.content.Context,
        summary: OwnerAdRevenueSummary,
        campaigns: List<AdCampaignEntity>,
        onReady: (android.net.Uri) -> Unit
    ) {
        repository.exportOwnerAdReportCsv(context, summary, campaigns)
            .onSuccess { uri ->
                emitMessage("রিপোর্ট CSV ফাইল তৈরি হয়েছে।")
                onReady(uri)
            }
            .onFailure { emitMessage(it.message ?: "Report export failed") }
    }

    // TUBOX AI Assistant ("AI সহকারী")
    val aiGatewayNoticeBn: String get() = repository.aiAssistantGateway.requiresFirebaseNoticeBn
    val aiGatewayNoticeEn: String get() = repository.aiAssistantGateway.requiresFirebaseNoticeEn

    fun submitOwnerAiAssistantInstruction(
        instructionText: String,
        isStandingRule: Boolean = false,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _aiBusy.value = true
            try {
                repository.submitOwnerAiAssistantInstruction(currentUserId.value, instructionText, isStandingRule)
                    .onSuccess {
                        emitMessage(it.aiResponseText.take(120))
                        onDone()
                    }
                    .onFailure { emitMessage(it.message ?: "নির্দেশনা পাঠানো যায়নি") }
            } finally {
                _aiBusy.value = false
            }
        }
    }

    fun approveOwnerAiAssistantInstruction(instructionId: String) {
        viewModelScope.launch {
            repository.approveOwnerAiAssistantInstruction(currentUserId.value, instructionId)
                .onSuccess { emitMessage("অনুমোদিত ও সম্পন্ন: ${it.executionReport}") }
                .onFailure { emitMessage(it.message ?: "অনুমোদন ব্যর্থ হয়েছে") }
        }
    }

    fun editOwnerAiAssistantInstruction(instructionId: String, newInstructionText: String) {
        viewModelScope.launch {
            repository.editOwnerAiAssistantInstruction(currentUserId.value, instructionId, newInstructionText)
                .onSuccess { emitMessage("নির্দেশনা সংশোধন করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "সংশোধন ব্যর্থ") }
        }
    }

    fun pauseOwnerAiAssistantInstruction(instructionId: String) {
        viewModelScope.launch {
            repository.pauseOwnerAiAssistantInstruction(currentUserId.value, instructionId)
                .onSuccess { emitMessage("নির্দেশনাটি বিরতিতে (Paused) নেওয়া হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "বিরতি ব্যর্থ") }
        }
    }

    fun resumeOwnerAiAssistantInstruction(instructionId: String) {
        viewModelScope.launch {
            repository.resumeOwnerAiAssistantInstruction(currentUserId.value, instructionId)
                .onSuccess { emitMessage("নির্দেশনা পুনরায় চালু হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "পুনরায় চালু ব্যর্থ") }
        }
    }

    fun cancelOwnerAiAssistantInstruction(instructionId: String) {
        viewModelScope.launch {
            repository.cancelOwnerAiAssistantInstruction(currentUserId.value, instructionId)
                .onSuccess { emitMessage("নির্দেশনা বাতিল করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "বাতিল ব্যর্থ") }
        }
    }

    fun recoverIncompleteOwnerAiInstructions() {
        viewModelScope.launch {
            repository.recoverIncompleteOwnerAiInstructions(currentUserId.value)
                .onSuccess { count ->
                    emitMessage("অসম্পন্ন/চলমান নির্দেশনা পুনরুদ্ধার সম্পন্ন ($count টি আপডেট হয়েছে)।")
                }
                .onFailure { emitMessage(it.message ?: "পুনরুদ্ধার ব্যর্থ") }
        }
    }

    // TUBOX Studio & Owner Control System
    fun refreshStudioDashboard(channelId: String) {
        viewModelScope.launch {
            _studioDashboardSnapshot.value = repository.computeStudioDashboardSnapshot(channelId)
        }
    }

    fun ownerSetCompleteStudioEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerSetCompleteStudioEnabled(currentUserId.value, enabled)
                .onSuccess {
                    emitMessage(if (enabled) "YOU DVD Studio সম্পূর্ণ চালু হয়েছে (✓)" else "YOU DVD Studio সম্পূর্ণ বন্ধ হয়েছে (✕)")
                }
                .onFailure { emitMessage(it.message ?: "Studio কন্ট্রোল আপডেট ব্যর্থ") }
        }
    }

    fun ownerSetGlobalStudioFeature(feature: StudioFeatureKey, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerSetGlobalStudioFeature(currentUserId.value, feature, enabled)
                .onSuccess {
                    val mark = if (enabled) "✓ চালু" else "✕ বন্ধ"
                    emitMessage("${feature.titleBn} (Global): $mark")
                }
                .onFailure { emitMessage(it.message ?: "গ্লোবাল ফিচার আপডেট ব্যর্থ") }
        }
    }

    fun ownerSetChannelStudioMasterOverride(channelId: String, overrideEnabled: Boolean?) {
        viewModelScope.launch {
            repository.ownerSetChannelStudioMasterOverride(currentUserId.value, channelId, overrideEnabled)
                .onSuccess {
                    val stateLabel = when (overrideEnabled) {
                        true -> "✓ চ্যানেল Studio চালু"
                        false -> "✕ চ্যানেল Studio বন্ধ"
                        null -> "গ্লোবাল নিয়ম অনুসরণ"
                    }
                    emitMessage("চ্যানেল Studio নিয়ন্ত্রণ: $stateLabel")
                }
                .onFailure { emitMessage(it.message ?: "চ্যানেল কন্ট্রোল আপডেট ব্যর্থ") }
        }
    }

    fun ownerSetChannelStudioFeatureOverride(
        channelId: String,
        feature: StudioFeatureKey,
        overrideEnabled: Boolean?
    ) {
        viewModelScope.launch {
            repository.ownerSetChannelStudioFeatureOverride(currentUserId.value, channelId, feature, overrideEnabled)
                .onSuccess {
                    val mark = when (overrideEnabled) {
                        true -> "✓ চালু"
                        false -> "✕ বন্ধ"
                        null -> "Global অনুসরণ"
                    }
                    emitMessage("${feature.titleBn}: $mark")
                }
                .onFailure { emitMessage(it.message ?: "চ্যানেল ফিচার আপডেট ব্যর্থ") }
        }
    }

    fun studioUpdateAudience(channelId: String, audience: AudienceType) {
        viewModelScope.launch {
            repository.studioUpdateAudience(currentUserId.value, channelId, audience)
                .onSuccess { emitMessage("Audience আপডেট হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Audience আপডেট করা যায়নি") }
        }
    }

    fun studioUpdateCountryOfResidence(channelId: String, country: String) {
        viewModelScope.launch {
            repository.studioUpdateCountryOfResidence(currentUserId.value, channelId, country)
                .onSuccess { emitMessage("Country of Residence সংরক্ষিত হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "দেশ সংরক্ষণ ব্যর্থ") }
        }
    }

    fun studioAddPermissionMember(channelId: String, email: String, role: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.studioAddPermissionMember(currentUserId.value, channelId, email, role)
                .onSuccess {
                    emitMessage("টিম মেম্বার যোগ হয়েছে ($role)।")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Permission যোগ করা যায়নি") }
        }
    }

    fun studioRemovePermissionMember(channelId: String, email: String) {
        viewModelScope.launch {
            repository.studioRemovePermissionMember(currentUserId.value, channelId, email)
                .onSuccess { emitMessage("টিম মেম্বার সরানো হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "সদস্য সরানো যায়নি") }
        }
    }

    fun studioUpdateClipsEnabled(channelId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.studioUpdateClipsEnabled(currentUserId.value, channelId, enabled)
                .onSuccess { emitMessage(if (enabled) "Clips চালু হয়েছে।" else "Clips বন্ধ করা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Clips আপডেট ব্যর্থ") }
        }
    }

    fun studioUpdateCensorAutoCaptions(channelId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.studioUpdateCensorAutoCaptions(currentUserId.value, channelId, enabled)
                .onSuccess { emitMessage(if (enabled) "Censor Auto-Captions চালু।" else "Censor Auto-Captions বন্ধ।") }
                .onFailure { emitMessage(it.message ?: "Auto-Captions আপডেট ব্যর্থ") }
        }
    }

    fun studioUpdateContentControls(
        channelId: String,
        commentPolicy: CommentPolicy,
        aiDisclosureDefault: Boolean,
        paidPromotionDefault: Boolean
    ) {
        viewModelScope.launch {
            repository.studioUpdateContentControls(
                currentUserId.value,
                channelId,
                commentPolicy,
                aiDisclosureDefault,
                paidPromotionDefault
            )
                .onSuccess { emitMessage("Content Controls সংরক্ষিত হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Content Controls আপডেট ব্যর্থ") }
        }
    }

    fun studioUpdateCurrency(channelId: String, currencyCode: String) {
        viewModelScope.launch {
            repository.studioUpdateCurrency(currentUserId.value, channelId, currencyCode)
                .onSuccess { emitMessage("Studio মুদ্রা $currencyCode নির্ধারিত হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "মুদ্রা পরিবর্তন ব্যর্থ") }
        }
    }

    fun studioUpdateBrandPartnerAccess(channelId: String, enabled: Boolean, contactEmail: String) {
        viewModelScope.launch {
            repository.studioUpdateBrandPartnerAccess(currentUserId.value, channelId, enabled, contactEmail)
                .onSuccess { emitMessage("Brand Partner Access সংরক্ষিত হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Brand Partner আপডেট ব্যর্থ") }
        }
    }

    fun studioUpdateAppearanceMode(channelId: String, modeCode: String) {
        viewModelScope.launch {
            repository.studioUpdateAppearanceMode(currentUserId.value, channelId, modeCode)
                .onSuccess { emitMessage("Studio Appearance আপডেট হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "থিম পরিবর্তন ব্যর্থ") }
        }
    }

    fun studioCreateCommunityPost(
        channelId: String,
        text: String,
        pollOptionA: String = "",
        pollOptionB: String = "",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.studioCreateCommunityPost(currentUserId.value, channelId, text, "", pollOptionA, pollOptionB)
                .onSuccess {
                    emitMessage("কমিউনিটি পোস্ট প্রকাশিত হয়েছে!")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "পোস্ট প্রকাশ ব্যর্থ") }
        }
    }

    fun studioDeleteComment(channelId: String, commentId: String) {
        viewModelScope.launch {
            repository.studioDeleteComment(currentUserId.value, channelId, commentId)
                .onSuccess { emitMessage("কমেন্ট মুছে ফেলা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "কমেন্ট মুছা যায়নি") }
        }
    }

    fun studioUpdateVideo(
        channelId: String,
        videoId: String,
        title: String,
        tagline: String,
        description: String,
        publishStatus: PublishStatus,
        playlistId: String
    ) {
        viewModelScope.launch {
            repository.studioUpdateVideo(
                currentUserId.value,
                channelId,
                videoId,
                title,
                tagline,
                description,
                publishStatus,
                playlistId
            )
                .onSuccess {
                    emitMessage("ভিডিও আপডেট হয়েছে।")
                    refreshStudioDashboard(channelId)
                }
                .onFailure { emitMessage(it.message ?: "ভিডিও আপডেট ব্যর্থ") }
        }
    }

    fun studioDeleteVideo(channelId: String, videoId: String) {
        viewModelScope.launch {
            repository.studioDeleteVideo(currentUserId.value, channelId, videoId)
                .onSuccess {
                    emitMessage("ভিডিও মুছে ফেলা হয়েছে।")
                    refreshStudioDashboard(channelId)
                }
                .onFailure { emitMessage(it.message ?: "ভিডিও মুছা যায়নি") }
        }
    }

    // --- STORIES (PHOTO/TEXT ONLY) ---
    fun createStory(
        storyType: String,
        caption: String,
        mediaUri: String = "",
        backgroundColorHex: Long = 0xFF7C3AED,
        onCreated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createStory(currentUserId.value, storyType, caption, mediaUri, backgroundColorHex)
                .onSuccess {
                    emitMessage("স্টোরি প্রকাশিত হয়েছে!")
                    onCreated()
                }
                .onFailure { emitMessage(it.message ?: "স্টোরি প্রকাশ করা যায়নি") }
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            repository.deleteStory(currentUserId.value, storyId)
                .onSuccess { emitMessage("স্টোরি মুছে ফেলা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "মুছা যায়নি") }
        }
    }

    // --- HOMEPAGE OWNER PROMO ADS ---
    fun ownerUpsertHomePromoAd(ad: HomePromoAdEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.ownerUpsertHomePromoAd(currentUserId.value, ad)
                .onSuccess {
                    emitMessage("হোমপেজ প্রোমো বিজ্ঞাপন সংরক্ষিত হয়েছে।")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: "সংরক্ষণ ব্যর্থ হয়েছে") }
        }
    }

    fun ownerToggleHomePromoAd(adId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleHomePromoAd(currentUserId.value, adId, enabled)
                .onSuccess {
                    emitMessage(if (enabled) "প্রোমো বিজ্ঞাপন চালু হয়েছে (ON)" else "প্রোমো বিজ্ঞাপন বন্ধ হয়েছে (OFF)")
                }
                .onFailure { emitMessage(it.message ?: "পরিবর্তন ব্যর্থ") }
        }
    }

    fun ownerDeleteHomePromoAd(adId: String) {
        viewModelScope.launch {
            repository.ownerDeleteHomePromoAd(currentUserId.value, adId)
                .onSuccess { emitMessage("হোমপেজ প্রোমো বিজ্ঞাপন মুছে ফেলা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "মুছা যায়নি") }
        }
    }

    fun recordHomePromoImpression(adId: String) {
        viewModelScope.launch { repository.recordHomePromoImpression(adId) }
    }

    fun recordHomePromoClick(adId: String) {
        viewModelScope.launch { repository.recordHomePromoClick(adId) }
    }

    // --- FULL FUNCTIONAL SEARCH SYSTEM & OWNER MANAGEMENT ---
    fun updateSearchRequest(transform: (SearchQueryRequest) -> SearchQueryRequest) {
        val next = transform(_activeSearchRequest.value)
        _activeSearchRequest.value = next
        runSearch(next)
    }

    fun runSearch(request: SearchQueryRequest = _activeSearchRequest.value) {
        viewModelScope.launch {
            _isSearching.value = true
            try {
                _activeSearchRequest.value = request
                _searchResults.value = repository.search(request)
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun clearSearch() {
        _activeSearchRequest.value = SearchQueryRequest()
        _searchResults.value = emptyList()
    }

    fun rebuildSearchIndex() {
        viewModelScope.launch {
            repository.rebuildSearchIndex(currentUserId.value)
                .onSuccess { cfg ->
                    emitMessage("সার্চ ইনডেক্স সম্পন্ন: ${cfg.indexedItemCount}টি ডকুমেন্ট।")
                    if (_activeSearchRequest.value.query.isNotBlank()) {
                        runSearch(_activeSearchRequest.value)
                    }
                }
                .onFailure { emitMessage(it.message ?: "রি-ইনডেক্স ব্যর্থ হয়েছে") }
        }
    }

    fun ownerUpdateSearchConfig(newConfig: SearchSystemConfigEntity) {
        viewModelScope.launch {
            repository.ownerUpdateSearchConfig(currentUserId.value, newConfig)
                .onSuccess {
                    emitMessage("সার্চ ম্যানেজমেন্ট সেটিংস সংরক্ষিত হয়েছে।")
                    if (_activeSearchRequest.value.query.isNotBlank()) {
                        runSearch(_activeSearchRequest.value)
                    }
                }
                .onFailure { emitMessage(it.message ?: "সংরক্ষণ ব্যর্থ") }
        }
    }

    fun ownerSaveExternalSearchConfig(
        newConfig: SearchSystemConfigEntity,
        apiKeyInput: String,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateExternalSearchSettings(currentUserId.value, newConfig, apiKeyInput)
                .onSuccess {
                    emitMessage("এক্সটার্নাল সার্চ কনফিগারেশন নিরাপদভাবে সংরক্ষিত হয়েছে।")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: "কনফিগারেশন সংরক্ষণ ব্যর্থ") }
        }
    }

    fun ownerClearExternalSearchApiKey() {
        viewModelScope.launch {
            repository.ownerClearExternalSearchApiKey(currentUserId.value)
                .onSuccess { emitMessage("এক্সটার্নাল সার্চ API Key মুছে ফেলা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Owner permission required") }
        }
    }

    // --- MASTER APP FEATURE CONTROL & CLOUD MANAGEMENT ---
    fun ownerUpdateMasterFeatureFlags(newConfig: PlatformConfigEntity) {
        viewModelScope.launch {
            repository.ownerUpdateMasterFeatureFlags(currentUserId.value, newConfig)
                .onSuccess { emitMessage("মাস্টার ফিচার কন্ট্রোল আপডেট হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "অনুমতি নেই") }
        }
    }

    fun ownerUpdateHomeDateBanner(
        enabled: Boolean,
        textBn: String,
        textEn: String,
        displayMode: HomeDateDisplayMode,
        autoSwitchEnabled: Boolean,
        bnDurationSeconds: Int,
        enDurationSeconds: Int
    ) {
        viewModelScope.launch {
            val actingId = currentUserId.value ?: repository.currentUserId.first()
            repository.ownerUpdateHomeDateBanner(
                actingUserId = actingId,
                enabled = enabled,
                textBn = textBn,
                textEn = textEn,
                displayMode = displayMode,
                autoSwitchEnabled = autoSwitchEnabled,
                bnDurationSeconds = bnDurationSeconds,
                enDurationSeconds = enDurationSeconds
            ).onSuccess {
                emitMessage("হোম পেজ দিন ও তারিখ ব্যানার সেভ ও প্রকাশ করা হয়েছে।")
            }.onFailure {
                emitMessage(it.message ?: "অনুমতি নেই")
            }
        }
    }

    fun ownerProbeCloudHealth() {
        viewModelScope.launch {
            repository.ownerProbeCloudHealth(currentUserId.value)
                .onSuccess { _cloudHealthSnapshot.value = it }
                .onFailure { emitMessage(it.message ?: "Cloud স্ট্যাটাস পরীক্ষা ব্যর্থ") }
        }
    }

    fun ownerSyncAllToCloud() {
        viewModelScope.launch {
            repository.ownerSyncAllToCloud(currentUserId.value)
                .onSuccess { count ->
                    emitMessage(
                        if (count > 0) "Firestore-এ $count টি ডকুমেন্ট সিঙ্ক হয়েছে!"
                        else "সিঙ্ক হয়নি — আগে Google Sign-In দিয়ে Owner অ্যাকাউন্ট লগইন করুন।"
                    )
                    ownerProbeCloudHealth()
                }
                .onFailure { emitMessage(it.message ?: "Cloud সিঙ্ক ব্যর্থ") }
        }
    }

    fun uploadMediaToCloud(uriString: String, folder: String = "videos", onResult: (StorageUploadOutcome) -> Unit) {
        viewModelScope.launch {
            _isUploadingMediaToCloud.value = true
            try {
                val out = repository.uploadMediaFileToCloud(uriString, folder)
                emitMessage(out.messageBn)
                onResult(out)
            } finally {
                _isUploadingMediaToCloud.value = false
            }
        }
    }

    fun evaluateExternalSearchStatus(creds: ExternalSearchCredentials): ExternalSearchStatus =
        repository.evaluateExternalSearchStatus(creds)

    // --- OWNER INTELLIGENCE, PLACEMENTS, PUBLISHER, ROTATION & PROMOTIONS ---
    fun setOwnerAnalyticsRange(range: OwnerAnalyticsRange) {
        _selectedAnalyticsRange.value = range
    }

    fun rankFeedVideos(
        videos: List<VideoEntity>,
        watchHistory: List<WatchEventEntity>,
        promos: List<PromotionControlEntity>,
        adConfig: AdPlatformConfigEntity
    ): List<VideoEntity> = repository.rankVideosWithPromotion(
        videos = videos,
        channels = allChannels.value,
        viewerWatchEvents = watchHistory,
        promoControls = promos,
        adConfig = adConfig
    )

    fun buildShortsSessionFeed(
        allVideos: List<VideoEntity>,
        channels: List<ChannelEntity>,
        playlists: List<PlaylistEntity>,
        selectedShortId: String?,
        watchHistory: List<WatchEventEntity>,
        subscribedChannelIds: Set<String>,
        likedVideoIds: Set<String>,
        notInterestedIds: Set<String>,
        familyRestrictedMode: Boolean,
        promos: List<PromotionControlEntity>,
        adConfig: AdPlatformConfigEntity
    ): List<VideoEntity> = com.example.ai.ShortsFeedEngine.buildSessionQueue(
        allVideos = allVideos,
        channels = channels,
        playlists = playlists,
        selectedShortId = selectedShortId,
        viewerWatchEvents = watchHistory,
        subscribedChannelIds = subscribedChannelIds,
        likedVideoIds = likedVideoIds,
        notInterestedIds = notInterestedIds,
        familyRestrictedMode = familyRestrictedMode,
        promoControls = promos,
        adConfig = adConfig
    )

    fun ownerToggleAdTypeByCode(code: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleAdTypeByCode(currentUserId.value, code, enabled)
                .onSuccess { emitMessage("${it.nameBn}: ${if (enabled) "চালু" else "বন্ধ"}") }
                .onFailure { emitMessage(it.message ?: "বিজ্ঞাপনের ধরন আপডেট ব্যর্থ") }
        }
    }

    fun ownerToggleAdPlacement(slot: AdPlacementSlot, enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleAdPlacement(currentUserId.value, slot, enabled)
                .onSuccess { emitMessage("${slot.label(language.value.code == "bn")}: ${if (enabled) if (language.value.code == "bn") "চালু" else "ON" else if (language.value.code == "bn") "বন্ধ" else "OFF"}") }
                .onFailure { emitMessage(it.message ?: "বিজ্ঞাপন স্থান আপডেট ব্যর্থ") }
        }
    }

    fun ownerSavePlacementSettings(
        slotStates: Map<AdPlacementSlot, Boolean>,
        deviceScope: AdPlacementDeviceScope,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val isBn = language.value.code == "bn"
            repository.ownerSavePlacementSettings(currentUserId.value, slotStates, deviceScope)
                .onSuccess {
                    emitMessage(if (isBn) "বিজ্ঞাপনের স্থান ও ডিভাইস সেটিংস সংরক্ষিত হয়েছে।" else "Ad placement & device settings saved.")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: if (isBn) "সংরক্ষণ ব্যর্থ হয়েছে" else "Save failed") }
        }
    }

    fun ownerUpsertAdPublisher(
        publisherId: String? = null,
        name: String,
        publisherType: String,
        contactName: String = "",
        contactEmail: String = "",
        contactPhone: String = "",
        countryCode: String = "BD",
        networkOrGatewayId: String = "",
        revenueSharePercent: Double = 70.0,
        notes: String = "",
        status: String = "ACTIVE",
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val isBn = language.value.code == "bn"
            repository.ownerUpsertAdPublisher(
                actingUserId = currentUserId.value,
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
            ).onSuccess {
                emitMessage(if (isBn) "প্রকাশক সংরক্ষিত হয়েছে: ${it.name}" else "Publisher saved: ${it.name}")
                onDone()
            }.onFailure { emitMessage(it.message ?: if (isBn) "প্রকাশক সংরক্ষণ ব্যর্থ" else "Publisher save failed") }
        }
    }

    fun ownerToggleAdPublisherStatus(publisherId: String, newStatus: String) {
        viewModelScope.launch {
            val isBn = language.value.code == "bn"
            repository.ownerToggleAdPublisherStatus(currentUserId.value, publisherId, newStatus)
                .onSuccess { emitMessage("${it.name}: ${AdPublisherStatus.fromCode(it.status).label(isBn)}") }
                .onFailure { emitMessage(it.message ?: "Status update failed") }
        }
    }

    fun ownerDeleteAdPublisher(publisherId: String) {
        viewModelScope.launch {
            val isBn = language.value.code == "bn"
            repository.ownerDeleteAdPublisher(currentUserId.value, publisherId)
                .onSuccess { emitMessage(if (isBn) "প্রকাশক মুছে ফেলা হয়েছে।" else "Publisher removed.") }
                .onFailure { emitMessage(it.message ?: "Delete failed") }
        }
    }

    fun ownerCreateDirectAdCampaign(
        campaignName: String,
        descriptionNote: String,
        mediaUri: String,
        adFileType: String,
        adTypeCode: String,
        durationDays: Int,
        startDateMs: Long,
        targetCountries: List<String>,
        targetChannelId: String = "",
        targetChannelName: String = "",
        targetVideoId: String = "",
        budgetBdt: Double,
        paymentMethodCode: String = "OWNER_DIRECT",
        placementSlots: Set<AdPlacementSlot> = setOf(AdPlacementSlot.HOME_PAGE, AdPlacementSlot.VIDEO_PLAYER_BEFORE),
        launchImmediately: Boolean = true,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val isBn = language.value.code == "bn"
            repository.ownerCreateDirectAdCampaign(
                actingUserId = currentUserId.value,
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
            ).onSuccess {
                emitMessage(
                    if (isBn) "নতুন বিজ্ঞাপন ক্যাম্পেইন তৈরি হয়েছে: ${it.adVideoTitle}"
                    else "Ad campaign created: ${it.adVideoTitle}"
                )
                onDone()
            }.onFailure { emitMessage(it.message ?: if (isBn) "ক্যাম্পেইন তৈরি ব্যর্থ" else "Campaign creation failed") }
        }
    }

    fun ownerSetPromotionOverride(
        targetType: String,
        targetId: String,
        isFeatured: Boolean,
        isPromotionStopped: Boolean,
        promotionCategory: String = "SMART",
        priorityBoost: Int = 1
    ) {
        viewModelScope.launch {
            repository.ownerSetPromotionOverride(
                currentUserId.value,
                targetType,
                targetId,
                isFeatured,
                isPromotionStopped,
                promotionCategory,
                priorityBoost
            ).onSuccess {
                emitMessage(
                    when {
                        isPromotionStopped -> "প্রচার বন্ধ করা হয়েছে।"
                        isFeatured -> "ফিচার্ড হিসেবে প্রচার চালু হয়েছে!"
                        else -> "প্রচার সেটিংস আপডেট হয়েছে।"
                    }
                )
            }.onFailure { emitMessage(it.message ?: "প্রচার আপডেট ব্যর্থ") }
        }
    }

    fun ownerPublishOrScheduleCampaign(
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
        publishImmediately: Boolean,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.ownerPublishOrScheduleCampaign(
                actingUserId = currentUserId.value,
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
            ).onSuccess {
                emitMessage(
                    if (publishImmediately) "বিজ্ঞাপন সফলভাবে লাইভ প্রকাশ করা হয়েছে (${it.companyName})!"
                    else "বিজ্ঞাপন সফলভাবে শিডিউল করা হয়েছে (${it.companyName})!"
                )
                onDone()
            }.onFailure { emitMessage(it.message ?: "বিজ্ঞাপন প্রকাশ ব্যর্থ") }
        }
    }

    fun ownerUpdateCampaignPriority(campaignId: String, priorityScore: Int) {
        viewModelScope.launch {
            repository.ownerUpdateCampaignPriority(currentUserId.value, campaignId, priorityScore)
                .onSuccess { emitMessage("প্রাধান্য (Priority): ${it.priorityScore}") }
                .onFailure { emitMessage(it.message ?: "Priority update failed") }
        }
    }

    fun ownerDeleteAdCampaign(campaignId: String) {
        viewModelScope.launch {
            repository.ownerDeleteAdCampaign(currentUserId.value, campaignId)
                .onSuccess { emitMessage("ক্যাম্পেইন মুছে ফেলা হয়েছে।") }
                .onFailure { emitMessage(it.message ?: "Delete failed") }
        }
    }

    // --- Personal Time Management & Owner Feature ON/OFF Actions ---

    fun ownerToggleTimeFeature(featureKey: TimeManagementFeatureKey, enabled: Boolean) {
        val actorId = currentUserId.value
        if (actorId.isNullOrBlank()) {
            emitMessage("Owner authentication required.")
            return
        }
        viewModelScope.launch {
            timeManagementRepository.ownerSetFeatureEnabled(actorId, featureKey, enabled)
                .onSuccess {
                    val label = TimeManagementStrings.featureTitle(featureKey, language.value)
                    emitMessage("$label: ${if (enabled) "ON" else "OFF"}")
                }
                .onFailure { emitMessage(it.message ?: "Owner authorization required") }
        }
    }

    fun ownerToggleAllTimeFeatures(enableAll: Boolean) {
        val actorId = currentUserId.value
        if (actorId.isNullOrBlank()) {
            emitMessage("Owner authentication required.")
            return
        }
        viewModelScope.launch {
            timeManagementRepository.ownerSetAllFeaturesEnabled(actorId, enableAll)
                .onSuccess {
                    emitMessage(
                        if (language.value == AppLanguage.BENGALI) {
                            if (enableAll) "সব Time Management সুবিধা চালু হয়েছে।" else "সব Time Management সুবিধা বন্ধ হয়েছে।"
                        } else {
                            if (enableAll) "All Time Management features enabled." else "All Time Management features disabled."
                        }
                    )
                }
                .onFailure { emitMessage(it.message ?: "Owner authorization required") }
        }
    }

    fun saveUserTimeProfile(transform: (UserTimeManagementProfileEntity) -> UserTimeManagementProfileEntity) {
        val uid = currentUserId.value ?: "guest_local"
        viewModelScope.launch {
            timeManagementRepository.updateUserProfile(uid, transform)
            _timeClockTickMs.value = System.currentTimeMillis()
        }
    }

    fun upsertUserTimeItem(
        featureKey: TimeManagementFeatureKey,
        itemType: TimeItemType,
        title: String,
        notes: String = "",
        categoryOrSubject: String = "",
        goalScope: GoalScope = GoalScope.DAILY,
        startMinuteOfDay: Int = 9 * 60,
        endMinuteOfDay: Int = 10 * 60,
        targetMinutes: Int = 30,
        daysOfWeekCsv: String = "1,2,3,4,5,6,7",
        existingItemId: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        val uid = currentUserId.value ?: "guest_local"
        viewModelScope.launch {
            timeManagementRepository.upsertUserItem(
                requestingUserId = uid,
                featureKey = featureKey,
                itemType = itemType,
                title = title,
                notes = notes,
                categoryOrSubject = categoryOrSubject,
                goalScope = goalScope,
                startMinuteOfDay = startMinuteOfDay,
                endMinuteOfDay = endMinuteOfDay,
                targetMinutes = targetMinutes,
                daysOfWeekCsv = daysOfWeekCsv,
                existingItemId = existingItemId
            ).onSuccess {
                _timeClockTickMs.value = System.currentTimeMillis()
                onSuccess()
            }.onFailure {
                emitMessage(it.message ?: "Failed to save item")
            }
        }
    }

    fun toggleTimeItemCompleted(itemId: String, completed: Boolean) {
        val uid = currentUserId.value ?: "guest_local"
        viewModelScope.launch {
            timeManagementRepository.toggleItemCompleted(uid, itemId, completed)
                .onFailure { emitMessage(it.message ?: "Update failed") }
        }
    }

    fun toggleTimeItemEnabled(itemId: String, enabled: Boolean) {
        val uid = currentUserId.value ?: "guest_local"
        viewModelScope.launch {
            timeManagementRepository.toggleItemEnabled(uid, itemId, enabled)
                .onFailure { emitMessage(it.message ?: "Update failed") }
        }
    }

    fun deleteTimeItem(itemId: String) {
        val uid = currentUserId.value ?: "guest_local"
        viewModelScope.launch {
            timeManagementRepository.deleteItem(uid, itemId)
                .onFailure { emitMessage(it.message ?: "Delete failed") }
        }
    }

    fun setFocusTimerMinutes(minutes: Int) {
        val safeMins = minutes.coerceIn(1, 240)
        focusTickerJob?.cancel()
        _focusTimerState.value = FocusTimerUiState(
            isRunning = false,
            isPaused = false,
            plannedMinutes = safeMins,
            remainingSeconds = safeMins * 60,
            startedAtMs = 0L
        )
    }

    fun startOrResumeFocusTimer() {
        val current = _focusTimerState.value
        if (current.isRunning) return
        val startMs = if (current.startedAtMs > 0L) current.startedAtMs else System.currentTimeMillis()
        _focusTimerState.value = current.copy(isRunning = true, isPaused = false, startedAtMs = startMs)
        focusTickerJob?.cancel()
        focusTickerJob = viewModelScope.launch {
            while (_focusTimerState.value.isRunning && _focusTimerState.value.remainingSeconds > 0) {
                delay(1000L)
                val cur = _focusTimerState.value
                if (!cur.isRunning) break
                val nextSec = (cur.remainingSeconds - 1).coerceAtLeast(0)
                _focusTimerState.value = cur.copy(remainingSeconds = nextSec)
                if (nextSec == 0) {
                    _focusTimerState.value = cur.copy(
                        isRunning = false,
                        isPaused = false,
                        remainingSeconds = cur.plannedMinutes * 60,
                        startedAtMs = 0L
                    )
                    val uid = currentUserId.value ?: "guest_local"
                    timeManagementRepository.recordFocusSession(
                        userId = uid,
                        plannedMinutes = cur.plannedMinutes,
                        actualSeconds = cur.plannedMinutes * 60,
                        completed = true,
                        startedAtMs = startMs
                    )
                    val lang = language.value
                    val doneMsg = if (lang == AppLanguage.BENGALI) {
                        "অভিনন্দন! ${cur.plannedMinutes} মিনিটের ফোকাস সেশন সম্পন্ন হয়েছে।"
                    } else {
                        "Focus session complete (${cur.plannedMinutes} min logged)!"
                    }
                    emitMessage(doneMsg)
                    timeManagementRepository.sendNotificationIfAllowed(
                        title = TimeManagementStrings.featureTitle(TimeManagementFeatureKey.FOCUS_TIMER, lang),
                        body = doneMsg
                    )
                    break
                }
            }
        }
    }

    fun pauseFocusTimer() {
        focusTickerJob?.cancel()
        _focusTimerState.value = _focusTimerState.value.copy(isRunning = false, isPaused = true)
    }

    fun resetFocusTimer() {
        focusTickerJob?.cancel()
        val cur = _focusTimerState.value
        val elapsedSec = (cur.plannedMinutes * 60 - cur.remainingSeconds).coerceAtLeast(0)
        if (cur.startedAtMs > 0L && elapsedSec >= 60) {
            val uid = currentUserId.value ?: "guest_local"
            viewModelScope.launch {
                timeManagementRepository.recordFocusSession(
                    userId = uid,
                    plannedMinutes = cur.plannedMinutes,
                    actualSeconds = elapsedSec,
                    completed = false,
                    startedAtMs = cur.startedAtMs
                )
            }
        }
        _focusTimerState.value = FocusTimerUiState(
            isRunning = false,
            isPaused = false,
            plannedMinutes = cur.plannedMinutes,
            remainingSeconds = cur.plannedMinutes * 60,
            startedAtMs = 0L
        )
    }

    fun logBreakTakenToday() {
        val uid = currentUserId.value ?: "guest_local"
        viewModelScope.launch {
            timeManagementRepository.logBreakTaken(uid)
            emitMessage(
                if (language.value == AppLanguage.BENGALI) "বিরতি নেওয়া রেকর্ড করা হয়েছে।"
                else "Break logged for today."
            )
        }
    }

    fun activateEmergencyOverride(extraMinutes: Int? = null) {
        val uid = currentUserId.value ?: "guest_local"
        viewModelScope.launch {
            timeManagementRepository.activateEmergencyOverride(uid, extraMinutes)
                .onSuccess { updated ->
                    _timeClockTickMs.value = System.currentTimeMillis()
                    emitMessage(
                        if (language.value == AppLanguage.BENGALI) {
                            "${updated.emergencyOverrideDurationMinutes} মিনিটের জন্য জরুরি সাময়িক ছাড় চালু হয়েছে।"
                        } else {
                            "Emergency override active for ${updated.emergencyOverrideDurationMinutes} minutes."
                        }
                    )
                }
                .onFailure { emitMessage(it.message ?: "Override unavailable") }
        }
    }

    fun recordScreenTimeHeartbeat(deltaSeconds: Long) {
        val uid = currentUserId.value ?: "guest_local"
        viewModelScope.launch {
            timeManagementRepository.recordScreenTimeSeconds(uid, deltaSeconds)
            _timeClockTickMs.value = System.currentTimeMillis()
        }
    }

    fun setPersonalArchiveConsent(enabled: Boolean, deleteOldArchiveIfRevoked: Boolean = false) {
        val uid = currentUserId.value ?: "guest_local"
        viewModelScope.launch {
            timeManagementRepository.setPersonalArchiveConsent(uid, enabled, deleteOldArchiveIfRevoked)
            emitMessage(
                if (language.value == AppLanguage.BENGALI) {
                    if (enabled) "ব্যক্তিগত আর্কাইভ অনুমতি চালু হয়েছে।" else "ব্যক্তিগত আর্কাইভ বন্ধ হয়েছে।"
                } else {
                    if (enabled) "Personal archive consent enabled." else "Personal archive consent disabled."
                }
            )
        }
    }

    fun clearMyTimeManagementData(includeArchive: Boolean = true) {
        val uid = currentUserId.value ?: "guest_local"
        viewModelScope.launch {
            timeManagementRepository.clearPersonalData(uid, includeArchive)
            emitMessage(
                if (language.value == AppLanguage.BENGALI) "আপনার ব্যক্তিগত সময় ব্যবস্থাপনা তথ্য মুছে ফেলা হয়েছে।"
                else "Your personal Time Management data has been deleted."
            )
        }
    }

    suspend fun exportMyTimeManagementJson(): String {
        val uid = currentUserId.value ?: "guest_local"
        return timeManagementRepository.exportUserJson(uid)
    }

    // --- Owner News Promotion Actions ---

    fun ownerToggleNewsPromotionMaster(enabled: Boolean) {
        viewModelScope.launch {
            val actingId = currentUserId.value ?: repository.currentUserId.first()
            repository.ownerToggleNewsPromotionMaster(actingId, enabled)
                .onSuccess {
                    val isBn = language.value == AppLanguage.BENGALI
                    emitMessage(
                        if (isBn) {
                            if (enabled) "News Promotion চালু করা হয়েছে।" else "News Promotion বন্ধ করা হয়েছে। দিন ও তারিখ চালু আছে।"
                        } else {
                            if (enabled) "News Promotion enabled." else "News Promotion disabled. Day & Date stays active."
                        }
                    )
                }
                .onFailure { emitMessage(it.message ?: "Permission denied") }
        }
    }

    fun ownerSaveNewsPromotion(
        newsId: String?,
        title: String,
        details: String,
        category: String,
        isEnabled: Boolean = true,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val actingId = currentUserId.value ?: repository.currentUserId.first()
            repository.ownerSaveNewsPromotion(
                actingUserId = actingId,
                newsId = newsId,
                title = title,
                details = details,
                category = category,
                isEnabled = isEnabled
            )
                .onSuccess { saved ->
                    val isBn = language.value == AppLanguage.BENGALI
                    emitMessage(
                        if (isBn) {
                            if (newsId.isNullOrBlank()) "নিউজ প্রকাশিত হয়েছে: ${saved.title}" else "নিউজ আপডেট হয়েছে: ${saved.title}"
                        } else {
                            if (newsId.isNullOrBlank()) "News published: ${saved.title}" else "News updated: ${saved.title}"
                        }
                    )
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: "Failed to save news") }
        }
    }

    fun ownerToggleNewsItemEnabled(newsId: String, enabled: Boolean) {
        viewModelScope.launch {
            val actingId = currentUserId.value ?: repository.currentUserId.first()
            repository.ownerToggleNewsItemEnabled(actingId, newsId, enabled)
                .onSuccess {
                    val isBn = language.value == AppLanguage.BENGALI
                    emitMessage(
                        if (isBn) {
                            if (enabled) "নিউজটি হোম পেজে চালু করা হয়েছে।" else "নিউজটি বন্ধ করা হয়েছে।"
                        } else {
                            if (enabled) "News item enabled." else "News item paused."
                        }
                    )
                }
                .onFailure { emitMessage(it.message ?: "Permission denied") }
        }
    }

    fun ownerDeleteNewsPromotion(newsId: String) {
        viewModelScope.launch {
            val actingId = currentUserId.value ?: repository.currentUserId.first()
            repository.ownerDeleteNewsPromotion(actingId, newsId)
                .onSuccess {
                    val isBn = language.value == AppLanguage.BENGALI
                    emitMessage(if (isBn) "নিউজটি মুছে ফেলা হয়েছে।" else "News deleted.")
                }
                .onFailure { emitMessage(it.message ?: "Delete failed") }
        }
    }

    // --- Short Video Creator, Drafts & Upload Progress ---
    fun resetShortUploadProgress() {
        shortUploadLock.set(false)
        _shortUploadProgress.value = ShortUploadProgressState.Idle
    }

    fun saveShortDraft(
        draft: ShortDraftEntity,
        onSaved: (ShortDraftEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val uid = currentUserId.value ?: "guest_local_draft"
            repository.saveShortDraft(draft.copy(ownerUserId = uid))
                .onSuccess { saved ->
                    val isBn = language.value == AppLanguage.BENGALI
                    emitMessage(if (isBn) "শর্ট ড্রাফট সংরক্ষিত হয়েছে।" else "Short draft saved.")
                    onSaved(saved)
                }
                .onFailure { emitMessage(it.message ?: "Failed to save draft") }
        }
    }

    fun deleteShortDraft(draftId: String) {
        viewModelScope.launch {
            repository.deleteShortDraft(draftId)
            val isBn = language.value == AppLanguage.BENGALI
            emitMessage(if (isBn) "ড্রাফট মুছে ফেলা হয়েছে।" else "Draft deleted.")
        }
    }

    fun publishShortVideo(
        title: String,
        description: String,
        hashtags: String,
        category: String,
        mediaUri: String,
        coverImageUri: String,
        durationSeconds: Long,
        aspectRatio: String,
        audienceType: AudienceType,
        publishStatus: PublishStatus,
        commentPolicy: CommentPolicy,
        ownsCopyright: Boolean,
        toolsUsedCsv: String,
        draftIdToClear: String? = null,
        attemptCloudUpload: Boolean = true,
        onPublished: (VideoEntity) -> Unit = {}
    ) {
        val isBn = language.value == AppLanguage.BENGALI
        val uid = currentUserId.value
        if (uid == null) {
            _shortUploadProgress.value = ShortUploadProgressState.Failed(
                reasonBn = "শর্ট ভিডিও পাবলিশ করতে আগে সাইন ইন করুন।",
                reasonEn = "Please sign in first to publish a Short.",
                canRetry = false
            )
            emitMessage(if (isBn) "সাইন ইন প্রয়োজন।" else "Sign in required.")
            return
        }
        if (title.isBlank()) {
            _shortUploadProgress.value = ShortUploadProgressState.Failed(
                reasonBn = "শর্ট ভিডিওর শিরোনাম লিখুন।",
                reasonEn = "Short title is required.",
                canRetry = false
            )
            return
        }
        if (!ownsCopyright) {
            _shortUploadProgress.value = ShortUploadProgressState.Failed(
                reasonBn = "কপিরাইট নিশ্চিতকরণ চেকবক্সে টিক দিন।",
                reasonEn = "Copyright confirmation is required.",
                canRetry = false
            )
            return
        }
        if (!shortUploadLock.compareAndSet(false, true)) {
            emitMessage(if (isBn) "ইতিমধ্যে একটি আপলোড চলছে — অনুগ্রহ করে অপেক্ষা করুন।" else "An upload is already in progress.")
            return
        }

        viewModelScope.launch {
            try {
                var finalMediaUri = mediaUri
                var cloudSuccess = false

                if (attemptCloudUpload && !mediaUri.startsWith("http")) {
                    _shortUploadProgress.value = ShortUploadProgressState.Uploading(percent = 2)
                    val cloudOut = repository.uploadMediaFileToCloud(
                        uriString = mediaUri,
                        folder = "shorts"
                    ) { pct, uploaded, total ->
                        _shortUploadProgress.value = ShortUploadProgressState.Uploading(
                            percent = pct,
                            uploadedBytes = uploaded,
                            totalBytes = total
                        )
                    }
                    if (cloudOut.success && cloudOut.downloadUrl.isNotBlank()) {
                        finalMediaUri = cloudOut.downloadUrl
                        cloudSuccess = true
                    } else {
                        val setupIssue = cloudOut.statusCodeName == "UNCONFIGURED" ||
                            cloudOut.statusCodeName == "SETUP_REQUIRED" ||
                            cloudOut.statusCodeName == "AUTH_REQUIRED"
                        _shortUploadProgress.value = ShortUploadProgressState.Failed(
                            reasonBn = cloudOut.messageBn,
                            reasonEn = cloudOut.messageEn,
                            isCloudSetupIssue = setupIssue,
                            canRetry = true,
                            localExportedUri = mediaUri
                        )
                        return@launch
                    }
                }

                _shortUploadProgress.value = ShortUploadProgressState.Processing(percent = 85)
                var finalCoverUri = coverImageUri
                if (attemptCloudUpload && coverImageUri.isNotBlank() && !coverImageUri.startsWith("http")) {
                    val coverOut = repository.uploadMediaFileToCloud(coverImageUri, folder = "short_covers")
                    if (coverOut.success && coverOut.downloadUrl.isNotBlank()) {
                        finalCoverUri = coverOut.downloadUrl
                    }
                }

                val combinedTags = listOf(hashtags, "shorts", "youdvd")
                    .joinToString(",")
                    .split(",", " ")
                    .map { it.trim().removePrefix("#") }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(",")

                val res = repository.uploadVideo(
                    ownerUserId = uid,
                    title = title.trim(),
                    description = buildString {
                        append(description.trim())
                        if (hashtags.isNotBlank()) {
                            if (isNotEmpty()) append("\n\n")
                            append(hashtags.trim())
                        }
                    },
                    contentType = ContentType.SHORT,
                    category = category.ifBlank { "Entertainment" },
                    tags = combinedTags,
                    mediaUri = finalMediaUri,
                    thumbnailUri = finalCoverUri,
                    aspectRatio = aspectRatio.ifBlank { "9:16" },
                    durationSeconds = durationSeconds.coerceAtLeast(1L),
                    audienceType = audienceType,
                    publishStatus = publishStatus,
                    commentPolicy = commentPolicy,
                    ownsCopyright = ownsCopyright,
                    cameraToolsUsedCsv = toolsUsedCsv,
                    allowShortCoverThumbnail = true
                )
                res.onSuccess { published ->
                    if (!draftIdToClear.isNullOrBlank()) {
                        repository.deleteShortDraft(draftIdToClear)
                    }
                    myChannel.value?.id?.let { chId -> refreshChannelAnalytics(chId) }
                    _shortUploadProgress.value = ShortUploadProgressState.Published(
                        videoId = published.id,
                        cloudUploaded = cloudSuccess
                    )
                    emitMessage(
                        if (isBn) "শর্ট ভিডিও সফলভাবে প্রকাশিত হয়েছে!" else "Short video published!"
                    )
                    onPublished(published)
                }.onFailure { err ->
                    _shortUploadProgress.value = ShortUploadProgressState.Failed(
                        reasonBn = err.message ?: "প্রকাশ করা যায়নি।",
                        reasonEn = err.message ?: "Publish failed.",
                        canRetry = true,
                        localExportedUri = mediaUri
                    )
                }
            } finally {
                shortUploadLock.set(false)
            }
        }
    }

    // --- SIMPLE VIDEO MANAGEMENT & UPLOAD SYSTEM ---

    fun resetSimpleUploadProgress() {
        _simpleUploadProgress.value = SimpleVideoUploadProgressState()
    }

    fun resetStudioLongUploadProgress() {
        _studioLongUploadProgress.value = StudioLongUploadProgressState()
    }

    fun publishStudioLongVideo(
        title: String,
        description: String,
        category: String,
        videoLanguage: String,
        tags: String,
        mediaUri: String,
        thumbnailUri: String,
        publishStatus: PublishStatus,
        format: String,
        sizeMb: Double,
        durationSeconds: Long,
        resolutionLabel: String,
        trimStartSeconds: Long,
        trimEndSeconds: Long,
        cutSegmentSpec: String,
        filterPreset: VideoFilterPreset,
        textOverlaySpec: String,
        muteAudio: Boolean,
        notifySubscribers: Boolean,
        ownsCopyright: Boolean,
        attemptCloudUpload: Boolean = true,
        onPublished: (VideoEntity) -> Unit = {}
    ) {
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            val uid = currentUserId.value ?: repository.currentUserId.first()
            if (uid == null) {
                val msg = if (isBn) "ভিডিও আপলোড করতে আগে সাইন ইন করুন।" else "Sign in required before uploading."
                _studioLongUploadProgress.value = StudioLongUploadProgressState(
                    phase = StudioLongUploadPhase.FAILED,
                    errorMessage = msg,
                    canRetry = false
                )
                emitMessage(msg)
                return@launch
            }
            val cfg = repository.simpleVideoConfig.first()
            val pCfg = repository.platformConfig.first()
            if (!pCfg.videoUploadsEnabled || !cfg.effectiveUploadEnabled) {
                val msg = if (isBn) "লং ভিডিও আপলোড বর্তমানে অ্যাপ মালিক দ্বারা বন্ধ রাখা হয়েছে।" else "Long video uploads are currently disabled by Owner."
                _studioLongUploadProgress.value = StudioLongUploadProgressState(
                    phase = StudioLongUploadPhase.FAILED,
                    errorMessage = msg,
                    canRetry = false
                )
                emitMessage(msg)
                return@launch
            }
            if (title.isBlank() || mediaUri.isBlank()) {
                val msg = if (isBn) "অনুগ্রহ করে ভিডিও নির্বাচন করুন এবং শিরোনাম লিখুন।" else "Please select a video and enter a title."
                _studioLongUploadProgress.value = StudioLongUploadProgressState(
                    phase = StudioLongUploadPhase.FAILED,
                    errorMessage = msg,
                    canRetry = false
                )
                emitMessage(msg)
                return@launch
            }
            if (!ownsCopyright) {
                val msg = if (isBn) "ভিডিও প্রকাশের আগে স্বত্ব/লাইসেন্স নিশ্চিতকরণ টিক দিন।" else "Please confirm copyright ownership before publishing."
                _studioLongUploadProgress.value = StudioLongUploadProgressState(
                    phase = StudioLongUploadPhase.FAILED,
                    errorMessage = msg,
                    canRetry = false
                )
                emitMessage(msg)
                return@launch
            }

            var resolvedMediaUri = mediaUri.trim()
            var resolvedThumbUri = thumbnailUri.trim()

            if (attemptCloudUpload && !resolvedMediaUri.startsWith("http", ignoreCase = true)) {
                _studioLongUploadProgress.value = StudioLongUploadProgressState(
                    phase = StudioLongUploadPhase.UPLOADING_VIDEO,
                    progressPercent = 2
                )
                val out = repository.uploadMediaFileToCloud(
                    uriString = resolvedMediaUri,
                    folder = "videos"
                ) { pct, uploaded, total ->
                    val scaledPct = (pct * 0.80).toInt().coerceIn(2, 82)
                    _studioLongUploadProgress.value = StudioLongUploadProgressState(
                        phase = StudioLongUploadPhase.UPLOADING_VIDEO,
                        progressPercent = scaledPct,
                        uploadedBytes = uploaded,
                        totalBytes = total
                    )
                }
                if (out.success && out.downloadUrl.isNotBlank()) {
                    resolvedMediaUri = out.downloadUrl
                } else {
                    val errText = if (isBn) out.messageBn else out.messageEn
                    _studioLongUploadProgress.value = StudioLongUploadProgressState(
                        phase = StudioLongUploadPhase.FAILED,
                        progressPercent = 0,
                        errorMessage = errText,
                        canRetry = true,
                        canSaveLocalFallback = !cfg.cloudUploadRequired
                    )
                    emitMessage(errText)
                    return@launch
                }
            } else {
                _studioLongUploadProgress.value = StudioLongUploadProgressState(
                    phase = StudioLongUploadPhase.UPLOADING_VIDEO,
                    progressPercent = 78
                )
            }

            if (attemptCloudUpload && resolvedThumbUri.isNotBlank() && !resolvedThumbUri.startsWith("http", ignoreCase = true)) {
                _studioLongUploadProgress.value = _studioLongUploadProgress.value.copy(
                    phase = StudioLongUploadPhase.UPLOADING_THUMBNAIL,
                    progressPercent = 85
                )
                val thumbOut = repository.uploadMediaFileToCloud(
                    uriString = resolvedThumbUri,
                    folder = "thumbnails"
                )
                if (thumbOut.success && thumbOut.downloadUrl.isNotBlank()) {
                    resolvedThumbUri = thumbOut.downloadUrl
                }
            }

            _studioLongUploadProgress.value = _studioLongUploadProgress.value.copy(
                phase = StudioLongUploadPhase.PROCESSING_SAVE,
                progressPercent = 94,
                cloudVideoUrl = resolvedMediaUri,
                cloudThumbnailUrl = resolvedThumbUri
            )

            repository.uploadVideo(
                ownerUserId = uid,
                title = title,
                description = description,
                contentType = ContentType.LONG,
                category = category,
                tags = tags,
                mediaUri = resolvedMediaUri,
                thumbnailUri = resolvedThumbUri,
                aspectRatio = VideoAspectRatio.RATIO_16_9.code,
                fileSizeMb = sizeMb,
                durationSeconds = durationSeconds.coerceAtLeast(1L),
                trimStartSeconds = trimStartSeconds,
                trimEndSeconds = trimEndSeconds,
                filterPreset = filterPreset,
                muteAudio = muteAudio,
                publishStatus = publishStatus,
                videoLanguage = videoLanguage,
                ownsCopyright = ownsCopyright,
                isHd = resolutionLabel in listOf("720p", "1080p", "1440p", "4K"),
                format = format,
                resolutionLabel = resolutionLabel,
                textOverlaySpec = textOverlaySpec,
                cutSegmentSpec = cutSegmentSpec,
                notifySubscribers = notifySubscribers
            ).onSuccess { published ->
                myChannel.value?.id?.let { chId -> refreshChannelAnalytics(chId) }
                _studioLongUploadProgress.value = StudioLongUploadProgressState(
                    phase = StudioLongUploadPhase.COMPLETED,
                    progressPercent = 100,
                    cloudVideoUrl = resolvedMediaUri,
                    cloudThumbnailUrl = resolvedThumbUri,
                    savedVideoId = published.id
                )
                val msg = when {
                    !published.isApproved ->
                        if (isBn) "ভিডিও সংরক্ষিত হয়েছে — Owner অনুমোদনের পর প্রকাশিত হবে।"
                        else "Uploaded! Pending Owner approval."
                    published.publishStatus == PublishStatus.PUBLISHED ->
                        if (isBn) "লং ভিডিও সফলভাবে প্রকাশিত হয়েছে!" else "Long video published successfully!"
                    published.publishStatus == PublishStatus.UNLISTED ->
                        if (isBn) "লিংকের মাধ্যমে (Unlisted) সংরক্ষিত হয়েছে।" else "Saved as Unlisted."
                    else ->
                        if (isBn) "শুধুমাত্র আপনার জন্য (Private) সংরক্ষিত হয়েছে।" else "Saved as Private."
                }
                emitMessage(msg)
                onPublished(published)
            }.onFailure { err ->
                val msg = err.message ?: if (isBn) "ভিডিও সংরক্ষণ ব্যর্থ হয়েছে।" else "Upload failed."
                _studioLongUploadProgress.value = StudioLongUploadProgressState(
                    phase = StudioLongUploadPhase.FAILED,
                    progressPercent = 0,
                    errorMessage = msg,
                    canRetry = true,
                    canSaveLocalFallback = false
                )
                emitMessage(msg)
            }
        }
    }

    fun ownerUpdateSimpleVideoConfig(newConfig: SimpleVideoConfigEntity) {
        viewModelScope.launch {
            repository.ownerUpdateSimpleVideoConfig(currentUserId.value, newConfig)
                .onSuccess {
                    emitMessage(
                        if (language.value == AppLanguage.BENGALI) "Simple Video সেটিংস সংরক্ষিত হয়েছে।"
                        else "Simple Video settings saved."
                    )
                }
                .onFailure { emitMessage(it.message ?: "Failed to update Simple Video settings.") }
        }
    }

    fun ownerAddVideoCategory(name: String) {
        viewModelScope.launch {
            repository.ownerAddVideoCategory(currentUserId.value, name)
                .onSuccess {
                    emitMessage(
                        if (language.value == AppLanguage.BENGALI) "নতুন ক্যাটাগরি যোগ হয়েছে: ${it.name}"
                        else "Category added: ${it.name}"
                    )
                }
                .onFailure { emitMessage(it.message ?: "Failed to add category.") }
        }
    }

    fun ownerRenameVideoCategory(categoryId: String, newName: String) {
        viewModelScope.launch {
            repository.ownerRenameVideoCategory(currentUserId.value, categoryId, newName)
                .onSuccess {
                    emitMessage(
                        if (language.value == AppLanguage.BENGALI) "ক্যাটাগরির নাম আপডেট হয়েছে।"
                        else "Category renamed."
                    )
                }
                .onFailure { emitMessage(it.message ?: "Failed to rename category.") }
        }
    }

    fun ownerToggleVideoCategory(categoryId: String, active: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleVideoCategory(currentUserId.value, categoryId, active)
                .onSuccess {
                    emitMessage(
                        if (language.value == AppLanguage.BENGALI) {
                            if (active) "ক্যাটাগরি চালু করা হয়েছে।" else "ক্যাটাগরি বন্ধ করা হয়েছে।"
                        } else {
                            if (active) "Category enabled." else "Category disabled."
                        }
                    )
                }
                .onFailure { emitMessage(it.message ?: "Failed to update category.") }
        }
    }

    fun ownerSetSimpleVideoDisabled(videoId: String, disabled: Boolean) {
        viewModelScope.launch {
            repository.ownerSetSimpleVideoDisabled(currentUserId.value, videoId, disabled)
                .onSuccess {
                    emitMessage(
                        if (language.value == AppLanguage.BENGALI) {
                            if (disabled) "ভিডিও নিষ্ক্রিয় (Disable) করা হয়েছে।" else "ভিডিও সক্রিয় করা হয়েছে।"
                        } else {
                            if (disabled) "Video disabled." else "Video re-enabled."
                        }
                    )
                }
                .onFailure { emitMessage(it.message ?: "Action failed.") }
        }
    }

    fun ownerSetSimpleVideoArchived(videoId: String, archived: Boolean) {
        viewModelScope.launch {
            repository.ownerSetSimpleVideoArchived(currentUserId.value, videoId, archived)
                .onSuccess {
                    emitMessage(
                        if (language.value == AppLanguage.BENGALI) {
                            if (archived) "ভিডিও আর্কাইভ করা হয়েছে।" else "আর্কাইভ থেকে পুনরুদ্ধার হয়েছে।"
                        } else {
                            if (archived) "Video archived." else "Video restored from archive."
                        }
                    )
                }
                .onFailure { emitMessage(it.message ?: "Action failed.") }
        }
    }

    fun ownerSetSimpleVideoApproved(videoId: String, approved: Boolean) {
        viewModelScope.launch {
            repository.ownerSetSimpleVideoApproved(currentUserId.value, videoId, approved)
                .onSuccess {
                    emitMessage(
                        if (language.value == AppLanguage.BENGALI) {
                            if (approved) "ভিডিও অনুমোদিত ও প্রকাশিত হয়েছে।" else "ভিডিও অপেক্ষমাণ রাখা হয়েছে।"
                        } else {
                            if (approved) "Video approved." else "Video placed on hold."
                        }
                    )
                }
                .onFailure { emitMessage(it.message ?: "Action failed.") }
        }
    }

    fun publishSimpleVideo(
        title: String,
        description: String,
        category: String,
        mediaUri: String,
        thumbnailUri: String,
        publishStatus: PublishStatus,
        format: String,
        sizeMb: Double,
        durationSeconds: Long,
        resolutionLabel: String,
        ownsCopyright: Boolean,
        attemptCloudUpload: Boolean = true,
        onPublished: (VideoEntity) -> Unit = {}
    ) {
        val uid = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        if (uid == null) {
            emitMessage(if (isBn) "ভিডিও আপলোড করতে আগে সাইন ইন করুন।" else "Sign in required.")
            return
        }
        val cfg = simpleVideoConfig.value
        if (!cfg.effectiveUploadEnabled) {
            emitMessage(
                if (isBn) "Simple Video আপলোড বর্তমানে Owner দ্বারা বন্ধ রাখা হয়েছে।"
                else "Simple Video upload is currently disabled by Owner."
            )
            return
        }
        if (title.isBlank() || mediaUri.isBlank()) {
            emitMessage(if (isBn) "ভিডিও নির্বাচন ও শিরোনাম লিখুন।" else "Select a video and enter title.")
            return
        }
        viewModelScope.launch {
            var resolvedMediaUri = mediaUri
            var resolvedThumbUri = thumbnailUri

            if (attemptCloudUpload && !mediaUri.startsWith("http")) {
                _simpleUploadProgress.value = SimpleVideoUploadProgressState(
                    isUploading = true,
                    progressPercent = 2
                )
                val out = repository.uploadMediaFileToCloud(
                    uriString = mediaUri,
                    folder = "videos"
                ) { pct, uploaded, total ->
                    _simpleUploadProgress.value = SimpleVideoUploadProgressState(
                        isUploading = true,
                        progressPercent = pct,
                        uploadedBytes = uploaded,
                        totalBytes = total
                    )
                }
                if (out.success && out.downloadUrl.isNotBlank()) {
                    resolvedMediaUri = out.downloadUrl
                    _simpleUploadProgress.value = SimpleVideoUploadProgressState(
                        isUploading = true,
                        progressPercent = 92,
                        cloudDownloadUrl = out.downloadUrl
                    )
                } else {
                    _simpleUploadProgress.value = SimpleVideoUploadProgressState(
                        isUploading = false,
                        progressPercent = 0,
                        errorMessage = if (isBn) out.messageBn else out.messageEn,
                        canRetry = true,
                        canPublishLocalFallback = !cfg.cloudUploadRequired
                    )
                    emitMessage(if (isBn) out.messageBn else out.messageEn)
                    return@launch
                }
            } else {
                _simpleUploadProgress.value = SimpleVideoUploadProgressState(
                    isUploading = true,
                    progressPercent = 85
                )
            }

            if (attemptCloudUpload && thumbnailUri.isNotBlank() && !thumbnailUri.startsWith("http")) {
                val thumbOut = repository.uploadMediaFileToCloud(thumbnailUri, folder = "thumbnails")
                if (thumbOut.success && thumbOut.downloadUrl.isNotBlank()) {
                    resolvedThumbUri = thumbOut.downloadUrl
                }
            }

            repository.uploadVideo(
                ownerUserId = uid,
                title = title,
                description = description,
                contentType = ContentType.LONG,
                category = category,
                tags = "",
                mediaUri = resolvedMediaUri,
                thumbnailUri = resolvedThumbUri,
                aspectRatio = "16:9",
                fileSizeMb = sizeMb,
                durationSeconds = durationSeconds.coerceAtLeast(1L),
                publishStatus = publishStatus,
                ownsCopyright = ownsCopyright,
                isHd = resolutionLabel in listOf("720p", "1080p", "1440p", "4K"),
                format = format,
                resolutionLabel = resolutionLabel
            ).onSuccess { published ->
                myChannel.value?.id?.let { chId -> refreshChannelAnalytics(chId) }
                _simpleUploadProgress.value = SimpleVideoUploadProgressState(
                    isUploading = false,
                    progressPercent = 100,
                    cloudDownloadUrl = resolvedMediaUri
                )
                val msg = when {
                    !published.isApproved ->
                        if (isBn) "ভিডিও আপলোড হয়েছে — Owner অনুমোদনের পর হোম পেজে দেখা যাবে।"
                        else "Uploaded! Pending Owner approval."
                    published.publishStatus == PublishStatus.PUBLISHED ->
                        if (isBn) "ভিডিও সফলভাবে প্রকাশিত হয়েছে!" else "Video published to YOU DVD!"
                    published.publishStatus == PublishStatus.UNLISTED ->
                        if (isBn) "Unlisted হিসেবে সংরক্ষিত হয়েছে।" else "Saved as Unlisted."
                    else ->
                        if (isBn) "Private হিসেবে সংরক্ষিত হয়েছে।" else "Saved as Private."
                }
                emitMessage(msg)
                onPublished(published)
            }.onFailure { err ->
                _simpleUploadProgress.value = SimpleVideoUploadProgressState(
                    isUploading = false,
                    progressPercent = 0,
                    errorMessage = err.message ?: "Upload failed",
                    canRetry = true,
                    canPublishLocalFallback = false
                )
                emitMessage(err.message ?: "Upload failed")
            }
        }
    }

    // =========================================================================
    // ADVANCED SHORTS MANAGEMENT, ADVERTISEMENT CONTROL & AI ASSISTANT
    // =========================================================================

    fun ownerUpdateShortsSystemConfig(
        newConfig: ShortsSystemConfigEntity,
        sectionKey: String = "shorts_main_control",
        summaryBn: String = "শর্টস সেটিংস আপডেট হয়েছে",
        summaryEn: String = "Shorts settings updated"
    ) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerUpdateShortsSystemConfig(actorId, newConfig, sectionKey, summaryBn, summaryEn)
                .onFailure { err -> emitMessage(err.message ?: if (isBn) "আপডেট ব্যর্থ" else "Update failed") }
        }
    }

    fun ownerUpsertShortsAd(
        ad: ShortsAdLibraryEntity,
        uploadLocalMediaToCloud: Boolean = false,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            var resolvedVideoUri = ad.videoUri
            var resolvedThumbUri = ad.thumbnailUri
            if (uploadLocalMediaToCloud && ad.videoUri.isNotBlank() && !ad.videoUri.startsWith("http")) {
                val up = repository.uploadMediaFileToCloud(ad.videoUri, folder = "shorts_ads")
                if (up.success && up.downloadUrl.isNotBlank()) {
                    resolvedVideoUri = up.downloadUrl
                }
            }
            if (uploadLocalMediaToCloud && ad.thumbnailUri.isNotBlank() && !ad.thumbnailUri.startsWith("http")) {
                val th = repository.uploadMediaFileToCloud(ad.thumbnailUri, folder = "shorts_ad_thumbs")
                if (th.success && th.downloadUrl.isNotBlank()) {
                    resolvedThumbUri = th.downloadUrl
                }
            }
            repository.ownerUpsertShortsAd(
                actingUserId = actorId,
                ad = ad.copy(videoUri = resolvedVideoUri, thumbnailUri = resolvedThumbUri)
            ).onSuccess { saved ->
                emitMessage(if (isBn) "বিজ্ঞাপন '${saved.name}' সংরক্ষিত হয়েছে" else "Ad '${saved.name}' saved")
                onComplete(true)
            }.onFailure { err ->
                emitMessage(err.message ?: "Failed to save ad")
                onComplete(false)
            }
        }
    }

    fun ownerSetShortsAdStatus(adId: String, targetStatus: String) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerSetShortsAdStatus(actorId, adId, targetStatus)
                .onSuccess { ad ->
                    emitMessage(
                        if (isBn) "'${ad.name}' অবস্থা: ${com.example.localization.OwnerShortsLocalization.adStatusLabel(ad.status, true)}"
                        else "'${ad.name}' status: ${com.example.localization.OwnerShortsLocalization.adStatusLabel(ad.status, false)}"
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Action failed") }
        }
    }

    fun ownerAssignAdToChannels(
        adId: String,
        channelIds: List<String>,
        placementFormat: String,
        frequencyAfterShorts: Int,
        maxDailyShows: Int,
        startDateMs: Long,
        endDateMs: Long,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerAssignAdToChannels(
                actingUserId = actorId,
                adId = adId,
                channelIds = channelIds,
                placementFormat = placementFormat,
                frequencyAfterShorts = frequencyAfterShorts,
                maxDailyShows = maxDailyShows,
                startDateMs = startDateMs,
                endDateMs = endDateMs
            ).onSuccess { cnt ->
                emitMessage(if (isBn) "${cnt}টি চ্যানেলে বিজ্ঞাপন বরাদ্দ সম্পন্ন হয়েছে" else "Assigned ad to $cnt channel(s)")
                onComplete(true)
            }.onFailure { err ->
                emitMessage(err.message ?: "Assignment failed")
                onComplete(false)
            }
        }
    }

    fun ownerUpdateChannelAdAssignment(assignment: ShortsChannelAdAssignmentEntity) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerUpdateChannelAdAssignment(actorId, assignment)
                .onSuccess { emitMessage(if (isBn) "বরাদ্দ আপডেট হয়েছে" else "Assignment updated") }
                .onFailure { err -> emitMessage(err.message ?: "Update failed") }
        }
    }

    fun ownerRemoveChannelAdAssignment(assignmentId: String) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerRemoveChannelAdAssignment(actorId, assignmentId)
                .onSuccess { emitMessage(if (isBn) "চ্যানেল থেকে বিজ্ঞাপন সরানো হয়েছে" else "Removed ad assignment") }
                .onFailure { err -> emitMessage(err.message ?: "Remove failed") }
        }
    }

    fun ownerToggleShortsEffect(effectId: String, enabled: Boolean) {
        val actorId = currentUserId.value
        viewModelScope.launch {
            repository.ownerToggleShortsEffect(actorId, effectId, enabled)
                .onFailure { err -> emitMessage(err.message ?: "Failed") }
        }
    }

    fun ownerAddShortsEffect(nameEn: String, nameBn: String, category: String, previewCode: String) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerAddShortsEffect(actorId, nameEn, nameBn, category, previewCode)
                .onSuccess { emitMessage(if (isBn) "নতুন ইফেক্ট যোগ হয়েছে" else "New effect added") }
                .onFailure { err -> emitMessage(err.message ?: "Failed") }
        }
    }

    fun ownerRunAiEffectCompatibilityCheck(effectId: String) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerRunAiEffectCompatibilityCheck(actorId, effectId)
                .onSuccess { fx -> emitMessage(if (isBn) "AI যাচাই সম্পন্ন: ${fx.nameBn}" else "AI verified: ${fx.nameEn}") }
                .onFailure { err -> emitMessage(err.message ?: "Blocked") }
        }
    }

    fun ownerTriggerAiShortsRecommendations() {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerTriggerAiShortsRecommendations(actorId)
                .onSuccess { recs ->
                    emitMessage(if (isBn) "AI ${recs.size}টি প্রস্তাব তৈরি করেছে (আপনার অনুমোদনের অপেক্ষায়)" else "AI created ${recs.size} proposals for Owner review")
                }
                .onFailure { err -> emitMessage(err.message ?: "AI blocked") }
        }
    }

    fun ownerReviewShortsAiRecommendation(
        recId: String,
        action: String,
        editedFrequency: Int? = null,
        editedNote: String = ""
    ) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerReviewShortsAiRecommendation(actorId, recId, action, editedFrequency, editedNote)
                .onSuccess { rec ->
                    emitMessage(
                        if (isBn) "AI প্রস্তাব অবস্থা: ${rec.status}"
                        else "AI recommendation ${rec.status}"
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Action failed") }
        }
    }

    fun recordShortsAdEvent(adId: String, eventType: String) {
        viewModelScope.launch {
            repository.recordShortsAdEvent(adId, eventType)
        }
    }

    // =========================================================================
    // INACTIVE CHANNEL MANAGEMENT ACTIONS (OWNER ONLY)
    // =========================================================================

    fun ownerRunInactiveChannelSweep() {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerRunInactiveChannelSweep(actorId)
                .onSuccess { m ->
                    emitMessage(
                        if (isBn) "স্ক্যান সম্পন্ন: ${m.inactiveChannels}টি নিষ্ক্রিয় চ্যানেল (${m.twoYearsCompletedCount}টি ২ বছর পূর্ণ)"
                        else "Scan complete: ${m.inactiveChannels} inactive (${m.twoYearsCompletedCount} at 2+ years)"
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Scan failed") }
        }
    }

    fun ownerUpdateInactiveChannelPolicy(policy: InactiveChannelPolicyEntity) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerUpdateInactiveChannelPolicy(actorId, policy)
                .onSuccess { emitMessage(if (isBn) "নিষ্ক্রিয় চ্যানেল নীতিমালা সংরক্ষিত হয়েছে" else "Inactive channel policy saved") }
                .onFailure { err -> emitMessage(err.message ?: "Save failed") }
        }
    }

    fun ownerRetryPendingInactiveJobs() {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerRetryPendingInactiveJobs(actorId)
                .onSuccess { count ->
                    emitMessage(if (isBn) "${count}টি অপেক্ষমাণ কাজ সম্পন্ন হয়েছে" else "Retried pending queue: $count completed")
                }
                .onFailure { err -> emitMessage(err.message ?: "Retry failed") }
        }
    }

    fun ownerSendInactiveChannelMessage(
        channelIds: List<String>,
        messageType: String,
        languageCode: String,
        subject: String,
        body: String,
        sendViaAppNotification: Boolean,
        sendViaEmail: Boolean
    ) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerSendInactiveChannelMessage(
                actingUserId = actorId,
                channelIds = channelIds,
                messageType = messageType,
                languageCode = languageCode,
                subject = subject,
                body = body,
                sendViaAppNotification = sendViaAppNotification,
                sendViaEmail = sendViaEmail
            ).onSuccess { logs ->
                val delivered = logs.count { it.deliveryStatus == "DELIVERED" }
                val pending = logs.count { it.deliveryStatus == "PENDING_RETRY" }
                emitMessage(
                    if (isBn) "${logs.size} জন মালিককে বার্তা পাঠানো হয়েছে (সফল: $delivered, পেন্ডিং: $pending)"
                    else "Dispatched to ${logs.size} owner(s) (Delivered: $delivered, Pending: $pending)"
                )
            }.onFailure { err ->
                emitMessage(err.message ?: "Message dispatch failed")
            }
        }
    }

    fun ownerReactivateInactiveChannel(channelId: String) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerReactivateInactiveChannel(actorId, channelId)
                .onSuccess { ch ->
                    emitMessage(if (isBn) "'${ch.name}' পুনরায় সক্রিয় করা হয়েছে" else "Reactivated '${ch.name}'")
                }
                .onFailure { err -> emitMessage(err.message ?: "Reactivation failed") }
        }
    }

    fun ownerSuspendChannelKeepPopularVideos(channelId: String) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerSuspendChannelKeepPopularVideos(actorId, channelId)
                .onSuccess { assessment ->
                    emitMessage(
                        if (isBn) "চ্যানেল বন্ধ হয়েছে • ${assessment.popularVideos.size}টি জনপ্রিয় ভিডিও সুরক্ষিত রাখা হয়েছে"
                        else "Channel closed • ${assessment.popularVideos.size} popular video(s) preserved"
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Action failed") }
        }
    }

    fun ownerPermanentlyDeleteInactiveChannel(channelId: String) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerPermanentlyDeleteInactiveChannel(actorId, channelId)
                .onSuccess { audit ->
                    emitMessage(
                        if (isBn) "'${audit.channelName}' স্থায়ীভাবে ডিলিট সম্পন্ন (${InactiveChannelEngine.formatStorageMb(audit.freedStorageMb)} মুক্ত, ${audit.preservedPopularVideoCount}টি জনপ্রিয় ভিডিও সংরক্ষিত)"
                        else "Deleted '${audit.channelName}' (${InactiveChannelEngine.formatStorageMb(audit.freedStorageMb)} freed, ${audit.preservedPopularVideoCount} popular preserved)"
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Deletion blocked") }
        }
    }

    fun ownerProbeInactiveServerConnection() {
        val actorId = currentUserId.value
        viewModelScope.launch {
            repository.ownerProbeInactiveServerConnection(actorId)
                .onSuccess { res ->
                    _inactiveServerProbeStatus.value = res
                    emitMessage(res.message)
                }
                .onFailure { err -> emitMessage(err.message ?: "Probe failed") }
        }
    }

    // =========================================================================
    // CHANNEL OWNER STUDIO SMART EMAIL INBOX ACTIONS
    // =========================================================================

    fun markStudioInboxMessageRead(messageId: String, isRead: Boolean) {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.markStudioInboxMessageRead(uid, messageId, isRead)
                .onFailure { err -> emitMessage(err.message ?: "Update failed") }
        }
    }

    fun toggleStudioInboxMessageImportant(messageId: String, important: Boolean) {
        val uid = currentUserId.value ?: return
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.toggleStudioInboxMessageImportant(uid, messageId, important)
                .onSuccess {
                    emitMessage(
                        if (isBn) {
                            if (important) "বার্তাটি গুরুত্বপূর্ণ হিসেবে চিহ্নিত হয়েছে" else "গুরুত্বপূর্ণ চিহ্ন সরানো হয়েছে"
                        } else {
                            if (important) "Marked as important" else "Removed from important"
                        }
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Action blocked") }
        }
    }

    fun setStudioInboxMessageArchived(messageId: String, archived: Boolean) {
        val uid = currentUserId.value ?: return
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.setStudioInboxMessageArchived(uid, messageId, archived)
                .onSuccess {
                    emitMessage(
                        if (isBn) {
                            if (archived) "বার্তা আর্কাইভ করা হয়েছে" else "আর্কাইভ থেকে ইনবক্সে ফেরত আনা হয়েছে"
                        } else {
                            if (archived) "Message archived" else "Moved back to inbox"
                        }
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Archive failed") }
        }
    }

    fun deleteStudioInboxMessage(messageId: String) {
        val uid = currentUserId.value ?: return
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.deleteStudioInboxMessage(uid, messageId)
                .onSuccess {
                    emitMessage(if (isBn) "বার্তাটি মুছে ফেলা হয়েছে" else "Message deleted")
                }
                .onFailure { err -> emitMessage(err.message ?: "Delete blocked") }
        }
    }

    fun recordStudioInboxViewed() {
        val uid = currentUserId.value ?: return
        viewModelScope.launch {
            repository.recordStudioInboxViewed(uid)
        }
    }

    fun syncMyStudioInbox() {
        val uid = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            if (!uid.isNullOrBlank()) {
                repository.recordStudioInboxViewed(uid)
            }
            repository.syncPendingStudioInboxMessages(ownerUserId = uid)
                .onSuccess { res ->
                    emitMessage(
                        if (isBn) "ইনবক্স রিফ্রেশ ও সিঙ্ক সম্পন্ন (${res.syncedCount}টি আপডেট)"
                        else "Inbox refreshed & synced (${res.syncedCount} updated)"
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Refresh failed") }
        }
    }

    fun reactivateChannelFromInbox(onDone: () -> Unit = {}) {
        val uid = currentUserId.value
        val chId = myChannel.value?.id
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            if (chId != null) {
                repository.recordChannelOwnerActivity(chId, "INBOX_PROBLEM_FIX_REACTIVATE")
                myChannel.value?.let { refreshStudioDashboard(it.id) }
            }
            if (!uid.isNullOrBlank()) {
                repository.recordStudioInboxViewed(uid)
            }
            emitMessage(
                if (isBn) "চ্যানেল সক্রিয় কার্যক্রম রেকর্ড হয়েছে! সতর্কতা বন্ধ করা হয়েছে।"
                else "Channel activity recorded! Inactivity warnings cleared."
            )
            onDone()
        }
    }

    fun ownerSendStudioInboxMessage(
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
        onComplete: (Boolean) -> Unit = {}
    ) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerSendStudioInboxMessage(
                actingUserId = actorId,
                audience = audience,
                singleChannelId = singleChannelId,
                messageType = messageType,
                categoryBucket = categoryBucket,
                titleBn = titleBn,
                titleEn = titleEn,
                bodyBn = bodyBn,
                bodyEn = bodyEn,
                problemNameBn = problemNameBn,
                problemNameEn = problemNameEn,
                problemDetailsBn = problemDetailsBn,
                problemDetailsEn = problemDetailsEn,
                probableCauseBn = probableCauseBn,
                probableCauseEn = probableCauseEn,
                solutionStepsBn = solutionStepsBn,
                solutionStepsEn = solutionStepsEn,
                resolutionDeadlineBn = resolutionDeadlineBn,
                resolutionDeadlineEn = resolutionDeadlineEn,
                consequenceIfUnresolvedBn = consequenceIfUnresolvedBn,
                consequenceIfUnresolvedEn = consequenceIfUnresolvedEn,
                fixActionTarget = fixActionTarget,
                fixTargetEntityId = fixTargetEntityId,
                isImportant = isImportant,
                lockFromDeletion = lockFromDeletion
            ).onSuccess { sent ->
                val delivered = sent.count { it.deliveryStatus == "DELIVERED" }
                emitMessage(
                    if (isBn) "${sent.size} জন চ্যানেল মালিককে ইনবক্স বার্তা পাঠানো হয়েছে (ডেলিভার্ড: $delivered)"
                    else "Dispatched Studio Inbox message to ${sent.size} owner(s) ($delivered delivered)"
                )
                onComplete(true)
            }.onFailure { err ->
                emitMessage(err.message ?: "Dispatch failed")
                onComplete(false)
            }
        }
    }

    fun ownerUpdateStudioInboxConfig(
        retentionDays: Int,
        autoDeleteExpired: Boolean,
        cloudSyncEnabled: Boolean,
        pushAlertOnImportant: Boolean
    ) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerUpdateStudioInboxConfig(
                actingUserId = actorId,
                retentionDays = retentionDays,
                autoDeleteExpired = autoDeleteExpired,
                cloudSyncEnabled = cloudSyncEnabled,
                pushAlertOnImportant = pushAlertOnImportant
            ).onSuccess {
                emitMessage(if (isBn) "ইনবক্স রিটেনশন ও কনফিগারেশন সংরক্ষিত হয়েছে" else "Studio Inbox retention & config saved")
            }.onFailure { err ->
                emitMessage(err.message ?: "Save failed")
            }
        }
    }

    fun ownerRunStudioInboxRetentionCleanup() {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.enforceStudioInboxRetentionCleanup(actorId)
                .onSuccess { deletedCount ->
                    emitMessage(
                        if (isBn) "মেয়াদোত্তীর্ণ $deletedCount টি পুরোনো বার্তা পরিষ্কার হয়েছে"
                        else "Cleaned up $deletedCount expired inbox message(s)"
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Cleanup failed") }
        }
    }

    fun ownerSyncAllPendingStudioInbox() {
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.syncPendingStudioInboxMessages(ownerUserId = null)
                .onSuccess { res ->
                    emitMessage(
                        if (isBn) "অপেক্ষমাণ ${res.syncedCount} টি বার্তা সিঙ্ক সম্পন্ন"
                        else "Synced ${res.syncedCount} pending message(s)"
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Sync failed") }
        }
    }

    // Complete Monetization System — Owner Control Center Actions
    fun ownerSaveMonetizationConfig(
        config: MonetizationConfigEntity,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerSaveMonetizationConfig(actorId, config)
                .onSuccess {
                    emitMessage(
                        if (isBn) "মনিটাইজেশন সেটিংস সফলভাবে সংরক্ষণ করা হয়েছে"
                        else "Monetization settings saved successfully"
                    )
                    onComplete(true)
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Save failed")
                    onComplete(false)
                }
        }
    }

    fun ownerUpsertMonetizationLevel(
        level: MonetizationLevelEntity,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerUpsertMonetizationLevel(actorId, level)
                .onSuccess { saved ->
                    emitMessage(
                        if (isBn) "লেভেল সংরক্ষিত: ${saved.nameBn}"
                        else "Saved level: ${saved.nameEn}"
                    )
                    onComplete(true)
                }
                .onFailure { err ->
                    emitMessage(err.message ?: "Failed to save level")
                    onComplete(false)
                }
        }
    }

    fun ownerToggleMonetizationLevel(levelId: String, isEnabled: Boolean) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerToggleMonetizationLevel(actorId, levelId, isEnabled)
                .onSuccess {
                    emitMessage(
                        if (isBn) (if (isEnabled) "লেভেল চালু করা হয়েছে" else "লেভেল বন্ধ করা হয়েছে")
                        else (if (isEnabled) "Level enabled" else "Level disabled")
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Toggle failed") }
        }
    }

    fun ownerDeleteMonetizationLevel(levelId: String) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerDeleteMonetizationLevel(actorId, levelId)
                .onSuccess {
                    emitMessage(if (isBn) "লেভেল মুছে ফেলা হয়েছে" else "Monetization level deleted")
                }
                .onFailure { err -> emitMessage(err.message ?: "Delete failed") }
        }
    }

    fun ownerReviewMonetizationApplication(
        applicationId: String,
        approved: Boolean,
        reviewNote: String = ""
    ) {
        val actorId = currentUserId.value
        val isBn = language.value == AppLanguage.BENGALI
        viewModelScope.launch {
            repository.ownerReviewMonetizationApplication(actorId, applicationId, approved, reviewNote)
                .onSuccess {
                    emitMessage(
                        if (isBn) (if (approved) "আবেদন অনুমোদিত হয়েছে" else "আবেদন প্রত্যাখ্যান করা হয়েছে")
                        else (if (approved) "Application approved" else "Application rejected")
                    )
                }
                .onFailure { err -> emitMessage(err.message ?: "Review failed") }
        }
    }
}



