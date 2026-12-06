package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.AdCampaignStatus
import com.example.model.AudienceType
import com.example.model.BangladeshPaymentCatalog
import com.example.model.ChannelType
import com.example.model.ChannelVerificationStatus
import com.example.model.CommentPolicy
import com.example.model.ContentType
import com.example.model.CreatorPayoutStatus
import com.example.model.MonetizationStatus
import com.example.model.MonthlyPayoutDay
import com.example.model.PaymentAccountVerificationStatus
import com.example.model.PaymentComplaintStatus
import com.example.model.PaymentMethodType
import com.example.model.PublishStatus
import com.example.model.ReportStatus
import com.example.model.VideoFilterPreset
import com.example.model.WithdrawalStatus

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val email: String = "",
    val phoneNumber: String = "",
    val passwordHash: String = "",
    val authProvider: String = "GOOGLE_LOCAL",
    val avatarUri: String = "",
    val googleAccountId: String = "",
    val emailVerified: Boolean = false,
    val emailVerifiedAtMs: Long = 0L,
    val isAdmin: Boolean = false,
    val isAppOwner: Boolean = false,
    val isBlocked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "channels")
data class ChannelEntity(
    @PrimaryKey val id: String,
    val ownerUserId: String,
    val name: String,
    val handle: String = "",
    val phone: String,
    val email: String,
    val category: String,
    val channelType: ChannelType,
    val description: String = "",
    val linksCsv: String = "",
    val location: String = "Bangladesh",
    val featuredVideoId: String = "",
    val businessCollabBox: String = "",
    val businessContactEmail: String = "",
    val avatarUri: String = "",
    val bannerUri: String = "",
    val bannerScale: Float = 1f,
    val bannerOffsetX: Float = 0f,
    val bannerOffsetY: Float = 0f,
    val isApproved: Boolean = true,
    val isVerified: Boolean = false,
    val verificationStatus: ChannelVerificationStatus = ChannelVerificationStatus.NOT_SUBMITTED,
    val nidNumber: String = "",
    val nidFrontImageUri: String = "",
    val nidBackImageUri: String = "",
    val selfieImageUri: String = "",
    val subscriberCount: Int = 0,
    val monetizationStatus: MonetizationStatus = MonetizationStatus.NOT_APPLIED,
    val monetizationAppliedAt: Long? = null,
    val balanceBdt: Double = 0.0,
    val totalEarningsBdt: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    // Inactive Channel Management tracking
    val lastOwnerActivityAtMs: Long = createdAt,
    val lastOwnerActivityType: String = "CHANNEL_ACTIVE",
    val inactivityTier: String = "ACTIVE",
    val isChannelInactiveSuspended: Boolean = false,
    val recoveryGraceEndsAtMs: Long = 0L,
    val lastNotifiedTier: String = "",
    val lastNotifiedAtMs: Long = 0L,
    val backupVerifiedBeforeDelete: Boolean = false,
    val financialSettledBeforeDelete: Boolean = false,
    val deletionNoticeSentAtMs: Long = 0L,
    val permanentlyDeletedAtMs: Long = 0L
)

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val title: String,
    val tagline: String = "",
    val description: String,
    val contentType: ContentType,
    val category: String,
    val tags: String = "",
    val mediaUri: String,
    val thumbnailUri: String = "",
    val posterUri: String = "",
    val releaseDate: String = "",
    val aspectRatio: String = "16:9",
    val fileSizeMb: Double = 0.0,
    val durationSeconds: Long = 120L,
    val trimStartSeconds: Long = 0L,
    val trimEndSeconds: Long = 0L,
    val filterPreset: VideoFilterPreset = VideoFilterPreset.ORIGINAL,
    val muteAudio: Boolean = false,
    val audienceType: AudienceType = AudienceType.GENERAL,
    val isAiGenerated: Boolean = false,
    val publishStatus: PublishStatus = PublishStatus.PUBLISHED,
    val scheduledPublishAt: Long? = null,
    val playlistId: String = "",
    val videoLanguage: String = "English",
    val recordingLocation: String = "",
    val hasPaidPromotion: Boolean = false,
    val commentPolicy: CommentPolicy = CommentPolicy.ALLOW_ALL,
    val allowRemix: Boolean = true,
    val isPremiere: Boolean = false,
    val views: Long = 0L,
    val likes: Long = 0L,
    val shares: Long = 0L,
    val watchTimeSeconds: Long = 0L,
    val completedViews: Long = 0L,
    val earningsBdt: Double = 0.0,
    val isApproved: Boolean = true,
    val isCopyrightFlagged: Boolean = false,
    val isLiveRecording: Boolean = false,
    val isHd: Boolean = true,
    val hasSubtitles: Boolean = false,
    val cameraToolsUsedCsv: String = "",
    val format: String = "mp4",
    val resolutionLabel: String = "1080p",
    val isDisabled: Boolean = false,
    val isArchived: Boolean = false,
    val isPopularProtected: Boolean = false,
    val textOverlaySpec: String = "",
    val cutSegmentSpec: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_events")
data class WatchEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoId: String,
    val channelId: String,
    val viewerUserId: String,
    val watchedSeconds: Long,
    val completed: Boolean,
    val earnedBdt: Double,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val subscriberUserId: String,
    val channelId: String,
    val isActive: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val subscribedAt: Long = System.currentTimeMillis(),
    val unsubscribedAt: Long? = null
)

@Entity(tableName = "video_likes")
data class VideoLikeEntity(
    @PrimaryKey val id: String,
    val videoId: String,
    val userId: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "comments")
data class CommentEntity(
    @PrimaryKey val id: String,
    val videoId: String,
    val authorUserId: String,
    val authorName: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val threadId: String,
    val senderUserId: String,
    val recipientUserId: String,
    val senderName: String,
    val recipientName: String,
    val text: String,
    val imageUri: String = "",
    val isRequest: Boolean = false,
    val isAccepted: Boolean = true,
    val isBlocked: Boolean = false,
    val isReported: Boolean = false,
    val isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_broadcasts")
data class LiveBroadcastEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val channelName: String,
    val title: String,
    val category: String,
    val isActive: Boolean = true,
    val viewerCount: Int = 1,
    val peakViewers: Int = 1,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
    val savedVideoId: String? = null,
    val liveMode: String = "SINGLE", // SINGLE or MULTI_GUEST
    val maxParticipants: Int = 1, // 1..10 including Host
    val hostUserId: String = "",
    val participantChannelIdsCsv: String = "",
    val sfuRoomToken: String = "",
    val screenSharingParticipantId: String = "",
    val recordingEnabled: Boolean = true,
    val recordingStatus: String = "NONE", // NONE, RECORDING, PENDING_APPROVAL, APPROVED_PUBLISHED
    val resolutionLabel: String = "720p HD",
    val bitrateKbps: Int = 2500,
    val isApprovedForHomeFeed: Boolean = true,
    val thumbnailUri: String = "",
    val description: String = "",
    val hashtags: String = "",
    val tags: String = "",
    val chatEnabled: Boolean = true,
    val voiceInputEnabled: Boolean = true,
    val autoUploadEnabled: Boolean = true,
    val localRecordingUri: String = ""
)

@Entity(tableName = "live_participants")
data class LiveParticipantEntity(
    @PrimaryKey val id: String,
    val broadcastId: String,
    val channelId: String,
    val userId: String,
    val channelName: String,
    val channelAvatar: String = "",
    val role: String = "GUEST", // HOST or GUEST
    val isMicOn: Boolean = true,
    val isCameraOn: Boolean = true,
    val isScreenSharing: Boolean = false,
    val connectionStatus: String = "CONNECTED", // CONNECTING, CONNECTED, RECONNECTING, DISCONNECTED
    val streamQualityLayer: String = "HD_720P",
    val joinedAtMs: Long = System.currentTimeMillis(),
    val lastHeartbeatMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_invitations")
data class LiveInvitationEntity(
    @PrimaryKey val id: String,
    val broadcastId: String,
    val hostChannelId: String,
    val hostChannelName: String,
    val invitedChannelId: String,
    val invitedChannelOwnerUserId: String,
    val invitedChannelName: String,
    val invitedChannelAvatar: String = "",
    val status: String = "PENDING", // PENDING, ACCEPTED, DECLINED, REMOVED, EXPIRED
    val createdAtMs: Long = System.currentTimeMillis(),
    val respondedAtMs: Long? = null
)

@Entity(tableName = "live_channel_distributions")
data class LiveChannelDistributionEntity(
    @PrimaryKey val id: String,
    val broadcastId: String,
    val channelId: String,
    val isHost: Boolean = false,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_signaling_events")
data class LiveSignalingMessageEntity(
    @PrimaryKey val id: String,
    val broadcastId: String,
    val fromParticipantId: String,
    val toParticipantId: String = "ALL",
    val signalType: String = "HEARTBEAT", // OFFER, ANSWER, ICE, SFU_TRACK_UPDATE, HEARTBEAT, RECONNECT
    val payloadJson: String = "{}",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_chat")
data class LiveChatEntity(
    @PrimaryKey val id: String,
    val broadcastId: String,
    val senderUserId: String,
    val senderName: String,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val reportedCount: Int = 0
)

@Entity(tableName = "payment_accounts")
data class PaymentAccountEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val methodType: PaymentMethodType,
    val accountTitle: String,
    val accountNumberOrIban: String,
    val bankOrBranchName: String = "",
    val ownerUserId: String = "",
    val channelOwnerName: String = "",
    val channelName: String = "",
    val providerId: String = "",
    val providerDisplayName: String = "",
    val isBankAccount: Boolean = false,
    val mfsAccountMode: String = "",
    val bankAccountType: String = "",
    val branchName: String = "",
    val districtName: String = "",
    val routingNumber: String = "",
    val contactMobileNumber: String = "",
    val region: String = "BD", // BD or INTL
    val countryName: String = "Bangladesh",
    val swiftBic: String = "",
    val additionalBankInfo: String = "",
    val verificationStatus: PaymentAccountVerificationStatus = PaymentAccountVerificationStatus.PENDING_VERIFICATION,
    val adminNote: String = "",
    val reviewedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val hasPendingChange: Boolean = false,
    val pendingProviderId: String = "",
    val pendingProviderDisplayName: String = "",
    val pendingAccountTitle: String = "",
    val pendingAccountNumberOrIban: String = "",
    val pendingAccountMeta: String = "",
    val pendingChangeNote: String = "",
    val changeRequestedAt: Long? = null
)

@Entity(tableName = "payment_audit_logs")
data class PaymentAuditLogEntity(
    @PrimaryKey val id: String,
    val channelId: String = "",
    val actorUserId: String,
    val actorRole: String,
    val actionType: String,
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "withdrawals")
data class WithdrawalEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val channelName: String,
    val paymentAccountId: String,
    val methodType: PaymentMethodType,
    val accountDisplay: String,
    val amountBdt: Double,
    val status: WithdrawalStatus = WithdrawalStatus.PENDING,
    val adminNote: String = "",
    val requestedAt: Long = System.currentTimeMillis(),
    val processedAt: Long? = null
)

@Entity(tableName = "payment_system_config")
data class PaymentSystemConfigEntity(
    @PrimaryKey val id: Int = 1,
    val monthlyPayoutScheduleDay: MonthlyPayoutDay = MonthlyPayoutDay.DAY_10,
    val minPayoutBdt: Double = 5000.0,
    val enabledIntlMethodsCsv: String = "",
    val intlApiConfiguredCsv: String = "",
    val intlOwnerApprovedCsv: String = "",
    val intlConfigSummaryNote: String = "",
    val autoPrepareMonthlyBatches: Boolean = false,
    val ownerPaymentHelpNoteBn: String = "পেমেন্ট বা অ্যাকাউন্ট সংক্রান্ত সাহায্যের জন্য অফিসিয়াল সাপোর্ট নম্বরে যোগাযোগ করুন অথবা অভিযোগ ফর্ম জমা দিন।",
    val updatedByOwnerId: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "creator_payout_transactions")
data class CreatorPayoutTransactionEntity(
    @PrimaryKey val id: String,
    val creatorChannelId: String,
    val ownerUserId: String,
    val channelName: String,
    val ownerName: String,
    val billingMonthKey: String, // YYYY-MM
    val amountBdt: Double,
    val paymentAccountId: String,
    val methodDisplayName: String,
    val accountNumberOrMasked: String,
    val region: String = "BD",
    val status: CreatorPayoutStatus = CreatorPayoutStatus.PENDING,
    val transactionId: String = "",
    val receiptImageUri: String = "",
    val receiptNote: String = "",
    val adminNote: String = "",
    val isManualTransfer: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedByUserId: String = "",
    val updatedByRole: String = ""
)

@Entity(tableName = "payment_complaints")
data class PaymentComplaintEntity(
    @PrimaryKey val id: String,
    val creatorChannelId: String,
    val ownerUserId: String,
    val channelName: String,
    val relatedPayoutId: String = "",
    val billingMonthKey: String = "",
    val subject: String,
    val details: String,
    val proofImageUri: String = "",
    val status: PaymentComplaintStatus = PaymentComplaintStatus.OPEN,
    val ownerReply: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val resolvedByOwnerId: String = ""
)

@Entity(tableName = "support_messages")
data class SupportMessageEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val senderUserId: String,
    val senderRole: String,
    val message: String,
    val attachmentNote: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "reports")
data class ReportEntity(
    @PrimaryKey val id: String,
    val targetType: String,
    val targetId: String,
    val targetTitle: String,
    val reporterUserId: String,
    val reason: String,
    val isCopyrightClaim: Boolean = false,
    val copyrightOwnerProof: String = "",
    val status: ReportStatus = ReportStatus.OPEN,
    val adminResolution: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val recipientUserId: String,
    val targetAudience: String,
    val category: String,
    val title: String,
    val body: String,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "platform_config")
data class PlatformConfigEntity(
    @PrimaryKey val id: Int = 1,
    val minSubscribersForMonetization: Int = 1000,
    val minWatchHoursForMonetization: Int = 3000,
    val measurementWindowMonths: Int = 12,
    val minWithdrawalBdt: Double = 5000.0,
    val internationalPaymentsEnabled: Boolean = false,
    val faceVerificationEnabled: Boolean = false,
    val nidVerificationEnabled: Boolean = false,
    val maxUploadSizeMb: Int = 2048,
    val enabledLanguagesCsv: String = "bn,en,ur,hi,ar,es,fr,de,zh,ja,ko,tr,id,pt,ru",
    val enabledCategoriesCsv: String = "Movie & Drama,Entertainment,Music,Tech,Gaming,Education,News,Sports,Cooking,Business,Vlogs",
    val ownerEmail: String = "jabedkawsar055@gmail.com",
    val ownerPin: String = "dulal1525",
    val ownerSupportPhone: String = "+8801700000001",
    val ownerCallEnabled: Boolean = true,
    val guestWatchingEnabled: Boolean = true,
    val shortsEnabled: Boolean = true,
    val liveStreamingEnabled: Boolean = true,
    val singleLiveEnabled: Boolean = true,
    val multiGuestLiveEnabled: Boolean = true,
    val downloadsEnabled: Boolean = true,
    val commentsEnabled: Boolean = true,
    val adSkipSeconds: Int = 5,
    val enabledMfsCsv: String = BangladeshPaymentCatalog.defaultEnabledMfsCsv,
    val enabledBanksCsv: String = BangladeshPaymentCatalog.defaultEnabledBanksCsv,
    val copyrightAutoCheckEnabled: Boolean = true,
    val uploadSecurityScanEnabled: Boolean = true,
    val autoHoldAbusiveUploads: Boolean = false,
    val videoUploadsEnabled: Boolean = true,
    val storyEnabled: Boolean = true,
    val postEnabled: Boolean = true,
    val searchEnabled: Boolean = true,
    val adsEnabled: Boolean = true,
    val cloudSyncEnabled: Boolean = true,
    val databaseEnabled: Boolean = true,
    val searchEngineEnabled: Boolean = true,
    val aiAssistantFeatureEnabled: Boolean = true,
    val homeDateBannerEnabled: Boolean = true,
    val homeDateTextBn: String = "",
    val homeDateTextEn: String = "",
    val homeDateDisplayMode: String = "AUTO_SWITCH",
    val homeDateAutoSwitchEnabled: Boolean = true,
    val homeDateBnDurationSeconds: Int = 5,
    val homeDateEnDurationSeconds: Int = 5,
    val newsPromotionEnabled: Boolean = true,
    val homeLiveFeedEnabled: Boolean = true,
    val homeLiveFeedFrequency: Int = 2,
    val homeLiveFeedMaxCards: Int = 5,
    val homeLiveFeedPlacementMode: String = "INTERLEAVED",
    val homeLiveFeedApprovalRequired: Boolean = false,
    val homeFeedArrangementEnabled: Boolean = true,
    val homeFeedShortsCount: Int = 3,
    val homeFeedLongsCount: Int = 2,
    val homeFeedRepeatEnabled: Boolean = true
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val title: String,
    val description: String = "",
    val visibility: PublishStatus = PublishStatus.PUBLISHED,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "community_posts")
data class CommunityPostEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val authorUserId: String,
    val text: String,
    val imageUri: String = "",
    val pollOptionA: String = "",
    val pollOptionB: String = "",
    val votesA: Int = 0,
    val votesB: Int = 0,
    val likesCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "community_votes")
data class CommunityVoteEntity(
    @PrimaryKey val id: String,
    val postId: String,
    val userId: String,
    val optionIndex: Int
)

@Entity(tableName = "saved_videos")
data class SavedVideoEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val videoId: String,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloaded_videos")
data class DownloadedVideoEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val videoId: String,
    val localFilePath: String,
    val resolutionLabel: String,
    val fileSizeBytes: Long = 0L,
    val downloadedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "channel_verifications")
data class ChannelVerificationEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val ownerUserId: String,
    val channelName: String,
    val ownerFullName: String,
    val nidCardNumber: String,
    val nidFrontImageUri: String = "",
    val nidBackImageUri: String = "",
    val selfieImageUri: String = "",
    val countryName: String,
    val divisionCity: String = "",
    val thanaPostVillage: String = "",
    val fullBiodata: String = "",
    val status: ChannelVerificationStatus = ChannelVerificationStatus.PENDING,
    val adminNote: String = "",
    val submittedAt: Long = System.currentTimeMillis(),
    val reviewedAt: Long? = null,
    // Extended KYC & Country Cascading Fields
    val dateOfBirth: String = "",
    val nationality: String = "",
    val gender: String = "",
    val mobileNumber: String = "",
    val emailAddress: String = "",
    val alternatePhone: String = "",
    val contactVerifiedStatus: String = "MOBILE_PROVIDED", // UNVERIFIED, MOBILE_PROVIDED, CONTACT_CONFIRMED
    val documentType: String = "NID", // NID, PASSPORT, NATIONAL_ID, DRIVERS_LICENSE, RESIDENCE_PERMIT
    val passportOrAltIdNumber: String = "",
    val passportOrAltIdImageUri: String = "",
    val documentExpiryDate: String = "",
    val liveFaceVerified: Boolean = false,
    val liveFaceNote: String = "",
    val faceMatchVerified: Boolean = false,
    val faceMatchScorePercent: Int = 0,
    val countryCode: String = "BD",
    val divisionOrState: String = "",
    val districtOrCity: String = "",
    val thanaOrLocalArea: String = "",
    val postOffice: String = "",
    val postalCode: String = "",
    val villageStreetAddress: String = "",
    val consentSubmitOwnId: Boolean = false,
    val consentVerifyIdentity: Boolean = false,
    val consentSecureStorage: Boolean = false,
    val documentFingerprintHash: String = "",
    val encryptedVaultRef: String = "",
    val correctionRequested: Boolean = false,
    val correctionRequestNote: String = "",
    val rejectionReason: String = "",
    val verificationProgressPercent: Int = 0,
    val dataRetentionAccepted: Boolean = false,
    val dataPurgedAtMs: Long = 0L
)

@Entity(tableName = "app_devices")
data class AppDeviceEntity(
    @PrimaryKey val deviceId: String,
    val deviceName: String,
    val osVersion: String,
    val activeUserId: String? = null,
    val activeUserName: String = "Guest",
    val activeUserEmail: String = "",
    val isActive: Boolean = true,
    val firstSeenAt: Long = System.currentTimeMillis(),
    val lastActiveAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_management_config")
data class AiManagementConfigEntity(
    @PrimaryKey val id: Int = 1,
    val apiConnectionEnabled: Boolean = false,
    val aiAssistantActive: Boolean = true,
    val selectedModel: String = "gpt-4o-mini",
    val connectionStatus: String = "STANDBY",
    val lastStatusMessage: String = "স্ট্যান্ডবাই মোড — ভবিষ্যতে OpenAI API Key দিয়ে সংযোগ চালু করা যাবে",
    val lastCheckedAt: Long? = null,
    val requireOwnerApprovalForCritical: Boolean = true,
    val allowAdminObservation: Boolean = true,
    val allowAdminDelegatedTasks: Boolean = false,
    val permManageSettings: Boolean = true,
    val permModerationVideo: Boolean = true,
    val permCopyrightControl: Boolean = true,
    val permChannelManagement: Boolean = true,
    val permUserManagement: Boolean = true,
    val permSecurityVirusScan: Boolean = true,
    val permReportHandling: Boolean = true,
    val permCheckAppStatus: Boolean = true,
    val permCheckCloudStatus: Boolean = true,
    val permViewDatabaseStatus: Boolean = true,
    val permCheckSearchStatus: Boolean = true,
    val permEditSearchConfig: Boolean = true,
    val permRunSearchReindex: Boolean = true,
    val permEditSafeCloudDb: Boolean = true,
    val permAnalyzeErrorLogs: Boolean = true,
    val permManageAds: Boolean = true,
    val permToggleAppFeatures: Boolean = true
)

@Entity(tableName = "ai_setting_permissions")
data class AiSettingPermissionEntity(
    @PrimaryKey val settingKey: String,
    val titleBn: String,
    val titleEn: String,
    val descriptionBn: String,
    val descriptionEn: String,
    val category: String,
    val controlType: String = "BOOLEAN_TOGGLE",
    val currentValueText: String = "",
    val aiAllowedToControl: Boolean = true,
    val requiresOwnerApproval: Boolean = false,
    val isRegisteredCustom: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_action_logs")
data class AiActionLogEntity(
    @PrimaryKey val id: String,
    val commandPrompt: String,
    val actionDomain: String,
    val actionType: String,
    val targetId: String = "",
    val targetName: String = "",
    val summaryBn: String,
    val summaryEn: String,
    val detailsReport: String = "",
    val itemsScannedCount: Int = 0,
    val issuesDetectedCount: Int = 0,
    val status: String = "EXECUTED",
    val settingKeyChanged: String = "",
    val previousValue: String = "",
    val newValue: String = "",
    val requestedByRole: String = "APP_OWNER",
    val createdAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null
)

@Entity(tableName = "ai_chat_messages")
data class AiChatMessageEntity(
    @PrimaryKey val id: String,
    val sender: String,
    val message: String,
    val executionMode: String = "LOCAL_POLICY_ENGINE",
    val relatedActionLogId: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_moderation_findings")
data class AiModerationFindingEntity(
    @PrimaryKey val id: String,
    val domain: String,
    val targetId: String,
    val targetTitle: String,
    val severity: String,
    val categoryLabel: String,
    val evidenceSummary: String,
    val recommendedAction: String,
    val resolutionStatus: String = "OPEN",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_owner_instructions")
data class AiOwnerInstructionEntity(
    @PrimaryKey val id: String,
    val ownerUserId: String,
    val instructionText: String,
    val parsedActionKey: String,
    val targetEntityId: String = "",
    val targetParamsCsv: String = "",
    val isStandingRule: Boolean = false,
    val requiresOwnerApproval: Boolean = false,
    val status: String = "QUEUED",
    val aiResponseText: String = "",
    val isSamplePlaceholderResponse: Boolean = true,
    val executionReport: String = "",
    val recoveredFromRestart: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ad_platform_config")
data class AdPlatformConfigEntity(
    @PrimaryKey val id: Int = 1,
    val durationOptionsCsv: String = "5,15,30,60",
    val dailyHoursOptionsCsv: String = "1,3,6,12,24",
    val campaignDaysOptionsCsv: String = "3,7,15,30,90,365",
    val enabledCountriesCsv: String = "BD,IN,SA,AE,US,GB,MY,OTHER",
    val allowChannelSpecificPlacement: Boolean = true,
    val allowCustomChannelNamePlacement: Boolean = true,
    val allowOwnerAutoPlacement: Boolean = true,
    val price15SecBdt: Double = 500.0,
    val price30SecBdt: Double = 900.0,
    val price60SecBdt: Double = 1500.0,
    val priceCustomSecPerSecBdt: Double = 30.0,
    val pricePerDailyHourBdt: Double = 120.0,
    val pricePerCampaignDayBdt: Double = 250.0,
    val countrySurchargesCsv: String = "BD:0,IN:300,SA:500,AE:500,US:700,GB:700,MY:350,OTHER:400",
    val primeHomePackageBdt: Double = 1200.0,
    val megaAllChannelPackageBdt: Double = 2500.0,
    val bdEnabledMethodsCsv: String = "BKASH,NAGAD,ROCKET,BANK_TRANSFER",
    val bdBkashNumber: String = "01700-000001",
    val bdBkashNote: String = "bKash Merchant Payment / Send Money",
    val bdNagadNumber: String = "01800-000002",
    val bdNagadNote: String = "Nagad Merchant Payment",
    val bdRocketNumber: String = "01900-000003",
    val bdRocketNote: String = "Rocket Bill Pay / Send Money",
    val bdBankAccountInfo: String = "Dutch-Bangla Bank • A/C: 101-120-0044551 • Routing: 090261726 • Branch: Banani, Dhaka",
    val intlEnabledMethodsCsv: String = "VISA,MASTERCARD,PAYPAL,SWIFT,WISE,WESTERN_UNION,MONEYGRAM,OTHER_GATEWAY",
    val intlVisaInfo: String = "Visa 3D Secure Card Gateway (Gateway Server Verified)",
    val intlMastercardInfo: String = "Mastercard Global Card Gateway (Gateway Server Verified)",
    val intlPaypalInfo: String = "PayPal Merchant ID: payments@tubox.international",
    val intlSwiftInfo: String = "SWIFT: DBBLBDDH • A/C: 101-120-0044551 • YOU DVD Media Ltd, Dhaka",
    val intlWiseInfo: String = "Wise Multi-Currency Business: wise@tubox.international",
    val intlWesternUnionInfo: String = "Western Union Receiver: Jabed Kawsar • Dhaka, Bangladesh",
    val intlMoneyGramInfo: String = "MoneyGram Receiver: Jabed Kawsar • Dhaka, Bangladesh",
    val intlOtherGatewayInfo: String = "Authorized International Gateway: Payoneer / Global Checkout",
    val defaultSkipAfterSeconds: Int = 5,
    val nonSkippableMaxSeconds: Int = 15,
    val defaultDailyMinutesLimit: Int = 60,
    val defaultCampaignDays: Int = 7,
    val defaultTargetImpressions: Long = 10000L,
    val defaultBasePriceBdt: Double = 500.0,
    val extraImpressionChargePer1kBdt: Double = 50.0,
    val enabledAdTypesCsv: String = "SKIPPABLE_VIDEO,FIXED_DURATION,NON_SKIPPABLE_VIDEO,BANNER_AD,VIDEO_PRE_ROLL,VIDEO_MID_ROLL,VIDEO_POST_ROLL,SPONSORED_VIDEO,SPONSORED_POST,HOME_PAGE_AD,SEARCH_RESULT_AD,VIDEO_FEED_AD,CATEGORY_BASED_AD,SHORT_5S,STANDARD_15S,EXTENDED_30S,HOME_BANNER",
    val bannerAdBasePriceBdt: Double = 800.0,
    val customCountriesCsv: String = "",
    val enabledCurrenciesCsv: String = "BDT,USD,EUR,GBP,INR,SAR,AED,MYR",
    val placementHomePageEnabled: Boolean = true,
    val placementPlayerBeforeEnabled: Boolean = true,
    val placementPlayerMidEnabled: Boolean = false,
    val placementPlayerAfterEnabled: Boolean = true,
    val placementSearchResultsEnabled: Boolean = true,
    val placementVideoFeedEnabled: Boolean = true,
    val placementCategoryPageEnabled: Boolean = true,
    val placementRelatedVideosEnabled: Boolean = true,
    val placementHomeOtherEnabled: Boolean = true,
    val placementLiveStreamEnabled: Boolean = true,
    val placementSidebarEnabled: Boolean = true,
    val placementDeviceScope: String = "ALL_DEVICES",
    val adRotationEnabled: Boolean = true,
    val defaultVideoIntervalVideos: Int = 3,
    val smartPromotionEnabled: Boolean = true,
    val newCreatorPromotionEnabled: Boolean = true,
    val smallChannelPromotionEnabled: Boolean = true,
    val growingChannelPromotionEnabled: Boolean = true,
    val qualityVideoPromotionEnabled: Boolean = true,
    val smallChannelMaxSubsThreshold: Int = 1000,
    val newCreatorDaysThreshold: Int = 30,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ad_publishers")
data class AdPublisherEntity(
    @PrimaryKey val id: String,
    val name: String,
    val publisherType: String = "LOCAL_ADS",
    val contactName: String = "",
    val contactEmail: String = "",
    val contactPhone: String = "",
    val countryCode: String = "BD",
    val networkOrGatewayId: String = "",
    val apiEndpointOrAccount: String = "",
    val revenueSharePercent: Double = 70.0,
    val notes: String = "",
    val status: String = "ACTIVE",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ad_campaigns")
data class AdCampaignEntity(
    @PrimaryKey val id: String,
    val applicantUserId: String,
    val companyName: String,
    val contactPersonName: String,
    val phoneNumber: String,
    val email: String,
    val adVideoUri: String,
    val adVideoTitle: String = "",
    val durationSeconds: Int,
    val dailyDisplayHours: Int,
    val campaignDays: Int,
    val placementMode: String,
    val targetChannelId: String = "",
    val targetChannelName: String = "",
    val ownerAssignedPlacementNote: String = "",
    val targetCountriesCsv: String,
    val specialPackageCode: String = "NONE",
    val totalPriceBdt: Double,
    val paymentRegion: String,
    val paymentMethodCode: String,
    val paymentTransactionRef: String = "",
    val paymentVerified: Boolean = false,
    val paymentVerificationMethod: String = "PENDING",
    val paymentGatewayServerNote: String = "",
    val videoReviewedByOwner: Boolean = false,
    val status: AdCampaignStatus = AdCampaignStatus.SUBMITTED,
    val adminNote: String = "",
    val startDateMs: Long? = null,
    val endDateMs: Long? = null,
    val impressionsServed: Long = 0L,
    val entityType: String = "COMPANY",
    val stateProvince: String = "",
    val city: String = "",
    val postalCode: String = "",
    val fullAddress: String = "",
    val phoneCountryCode: String = "+880",
    val companyRegNumber: String = "",
    val selectedCountryCode: String = "BD",
    val adTypeCode: String = "SKIPPABLE_VIDEO",
    val packageId: String = "",
    val packageNameSnapshot: String = "",
    val adFileType: String = "VIDEO",
    val isSkippableRule: Boolean = true,
    val skipAfterSecondsRule: Int = 5,
    val dailyMinutesLimit: Int = 60,
    val displayedMinutesToday: Int = 0,
    val lastDisplayDayKey: String = "",
    val targetImpressions: Long = 10000L,
    val completedViews: Long = 0L,
    val skipsCount: Long = 0L,
    val clicksCount: Long = 0L,
    val displayedSecondsTotal: Long = 0L,
    val remainingBudgetBdt: Double = 0.0,
    val preferredStartDate: String = "",
    val paymentAmount: Double = 0.0,
    val paymentCurrencyCode: String = "BDT",
    val paymentProofUri: String = "",
    val isPausedByOwner: Boolean = false,
    val placementSlotsCsv: String = "VIDEO_PLAYER_BEFORE,HOME_PAGE",
    val audienceTarget: String = "ALL",
    val videoIntervalCount: Int = 3,
    val priorityScore: Int = 5,
    val isScheduled: Boolean = false,
    val lastServedAtMs: Long = 0L,
    val targetVideoId: String = "",
    val descriptionNote: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "promotion_controls")
data class PromotionControlEntity(
    @PrimaryKey val targetKey: String, // "VIDEO:<id>" or "CHANNEL:<id>"
    val targetType: String, // "VIDEO" or "CHANNEL"
    val targetId: String,
    val isFeatured: Boolean = false,
    val isPromotionStopped: Boolean = false,
    val promotionCategory: String = "SMART",
    val priorityBoost: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ad_packages")
data class AdPackageEntity(
    @PrimaryKey val id: String,
    val name: String,
    val nameBn: String,
    val adTypeCode: String = "SKIPPABLE_VIDEO",
    val durationSeconds: Int = 15,
    val isSkippable: Boolean = true,
    val skipAfterSeconds: Int = 5,
    val dailyMinutesLimit: Int = 60,
    val campaignDays: Int = 7,
    val targetImpressions: Long = 10000L,
    val priceBdt: Double = 1500.0,
    val extraChargePer1kBdt: Double = 50.0,
    val terms: String = "",
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ad_type_configs")
data class AdTypeConfigEntity(
    @PrimaryKey val code: String,
    val nameEn: String,
    val nameBn: String,
    val defaultDurationSec: Int = 15,
    val isSkippable: Boolean = true,
    val skipAfterSeconds: Int = 5,
    val isEnabled: Boolean = true,
    val isCustom: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ad_daily_metrics")
data class AdDailyMetricEntity(
    @PrimaryKey val id: String,
    val campaignId: String,
    val advertiserUserId: String,
    val packageId: String = "",
    val dateKey: String,
    val monthKey: String,
    val yearKey: String,
    val impressions: Long = 0L,
    val completedViews: Long = 0L,
    val skips: Long = 0L,
    val clicks: Long = 0L,
    val displayedSeconds: Long = 0L,
    val spendBdt: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ad_payment_logs")
data class AdPaymentGatewayLogEntity(
    @PrimaryKey val id: String,
    val campaignId: String = "",
    val actorUserId: String,
    val actorRole: String,
    val actionType: String,
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "studio_global_config")
data class StudioGlobalConfigEntity(
    @PrimaryKey val id: Int = 1,
    val masterStudioEnabled: Boolean = true,
    val disabledFeaturesCsv: String = "",
    val updatedByOwnerId: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "channel_studio_overrides")
data class ChannelStudioOverrideEntity(
    @PrimaryKey val channelId: String,
    val studioEnabledOverride: Boolean? = null,
    val enabledOverridesCsv: String = "",
    val disabledOverridesCsv: String = "",
    val updatedByOwnerId: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "channel_studio_settings")
data class ChannelStudioSettingsEntity(
    @PrimaryKey val channelId: String,
    val defaultAudience: AudienceType = AudienceType.GENERAL,
    val countryOfResidence: String = "Bangladesh",
    val permissionsCsv: String = "",
    val clipsEnabled: Boolean = true,
    val censorAutoCaptionsEnabled: Boolean = true,
    val defaultCommentPolicy: CommentPolicy = CommentPolicy.ALLOW_ALL,
    val aiGeneratedDisclosureDefault: Boolean = false,
    val paidPromotionDefault: Boolean = false,
    val currencyCode: String = "BDT",
    val brandPartnerAccessEnabled: Boolean = false,
    val brandPartnerContactEmail: String = "",
    val appearanceMode: String = "DEVICE",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "stories")
data class StoryEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val ownerUserId: String,
    val channelName: String,
    val avatarUri: String = "",
    val storyType: String = "TEXT", // Strictly TEXT or PHOTO (never SHORT video)
    val caption: String,
    val mediaUri: String = "",
    val backgroundColorHex: Long = 0xFF1E293B,
    val expiresAtMs: Long = System.currentTimeMillis() + 86_400_000L,
    val isPublic: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "home_promo_ads")
data class HomePromoAdEntity(
    @PrimaryKey val id: String,
    val mediaUri: String = "",
    val mediaType: String = "IMAGE", // IMAGE or VIDEO
    val title: String,
    val description: String = "",
    val targetLink: String,
    val ctaType: String = "VISIT", // WATCH, INSTALL, VISIT
    val placementPosition: String = "TOP", // TOP, AFTER_SHORTS, MID_FEED, BOTTOM
    val isEnabled: Boolean = true,
    val startAtMs: Long = System.currentTimeMillis() - 60_000L,
    val endAtMs: Long = System.currentTimeMillis() + 30L * 86_400_000L,
    val impressions: Long = 0L,
    val clicks: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_system_config")
data class SearchSystemConfigEntity(
    @PrimaryKey val id: Int = 1,
    val masterSearchEnabled: Boolean = true,
    val catAllEnabled: Boolean = true,
    val catVideosEnabled: Boolean = true,
    val catShortsEnabled: Boolean = true,
    val catChannelsEnabled: Boolean = true,
    val catLiveEnabled: Boolean = true,
    val catPlaylistsEnabled: Boolean = true,
    val catPostsEnabled: Boolean = true,
    val catHashtagsEnabled: Boolean = true,
    val filterRelevanceEnabled: Boolean = true,
    val filterPopularityEnabled: Boolean = true,
    val filterLatestEnabled: Boolean = true,
    val filterDateEnabled: Boolean = true,
    val filterDurationEnabled: Boolean = true,
    val filterLiveEnabled: Boolean = true,
    val filterHdEnabled: Boolean = true,
    val filterSubtitlesEnabled: Boolean = true,
    val weightRelevance: Float = 0.55f,
    val weightPopularity: Float = 0.25f,
    val weightRecency: Float = 0.20f,
    val lastIndexedAt: Long = 0L,
    val indexedItemCount: Int = 0,
    val lastIndexingStatus: String = "IDLE",
    val lastErrorMessage: String = "",
    val externalEngineMode: String = "LOCAL_AND_FIRESTORE",
    val externalHostOrAppId: String = "",
    val externalIndexName: String = "tubox_search_index"
)

@Entity(tableName = "search_index_entries")
data class SearchIndexEntryEntity(
    @PrimaryKey val docId: String,
    val entityType: String, // VIDEO, SHORT, CHANNEL, LIVE, PLAYLIST, POST, HASHTAG
    val entityId: String,
    val channelId: String,
    val ownerUserId: String = "",
    val title: String,
    val description: String = "",
    val channelName: String = "",
    val category: String = "",
    val tagsCsv: String = "",
    val hashtagsCsv: String = "",
    val normalizedSearchText: String = "",
    val thumbnailUri: String = "",
    val viewCount: Long = 0L,
    val durationSeconds: Long = 0L,
    val isLive: Boolean = false,
    val isHd: Boolean = true,
    val hasSubtitles: Boolean = false,
    val isPubliclyVisible: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cloud_activity_logs")
data class CloudActivityLogEntity(
    @PrimaryKey val id: String,
    val serviceName: String,
    val operation: String,
    val status: String, // SUCCESS, WARNING, ERROR, UNCONFIGURED
    val messageBn: String,
    val messageEn: String = "",
    val details: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "news_promotions")
data class NewsPromotionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val details: String = "",
    val category: String = "IMPORTANT_NOTICE", // NATIONAL_DAY, INTERNATIONAL_NEWS, COMPANY_NOTICE, INSTITUTION_NOTICE, SPECIAL_EVENT, IMPORTANT_NOTICE
    val isEnabled: Boolean = true,
    val createdByOwnerId: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "short_video_drafts")
data class ShortDraftEntity(
    @PrimaryKey val id: String,
    val ownerUserId: String,
    val title: String = "",
    val description: String = "",
    val hashtags: String = "",
    val category: String = "Entertainment",
    val audienceType: AudienceType = AudienceType.GENERAL,
    val publishStatus: PublishStatus = PublishStatus.PUBLISHED,
    val commentPolicy: CommentPolicy = CommentPolicy.ALLOW_ALL,
    val coverImageUri: String = "",
    val exportedVideoUri: String = "",
    val durationSeconds: Long = 0L,
    val projectJson: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "simple_video_config")
data class SimpleVideoConfigEntity(
    @PrimaryKey val id: Int = 1,
    // Main Controls (Master + 12 Feature Switches)
    val masterEnabled: Boolean = true,
    val simpleVideoSystemEnabled: Boolean = true,
    val videoUploadEnabled: Boolean = true,
    val videoPlayerEnabled: Boolean = true,
    val videoQualityEnabled: Boolean = true,
    val videoThumbnailEnabled: Boolean = true,
    val videoDescriptionEnabled: Boolean = true,
    val videoCategoryEnabled: Boolean = true,
    val likeEnabled: Boolean = true,
    val commentEnabled: Boolean = true,
    val shareEnabled: Boolean = true,
    val saveEnabled: Boolean = true,
    val reportEnabled: Boolean = true,
    // Simple Video Upload Validation & Storage Rules
    val validateFormat: Boolean = true,
    val validateSize: Boolean = true,
    val validateDuration: Boolean = true,
    val validateResolution: Boolean = true,
    val allowedFormatsCsv: String = "mp4,mkv,mov,webm,3gp",
    val maxSizeMb: Int = 2048,
    val maxDurationSeconds: Long = 10_800L,
    val minWidthPx: Int = 240,
    val minHeightPx: Int = 240,
    val cloudUploadRequired: Boolean = false,
    // Video Player Settings
    val playerPlayPauseEnabled: Boolean = true,
    val playerFullScreenEnabled: Boolean = true,
    val playerVolumeEnabled: Boolean = true,
    val playerQualitySelectionEnabled: Boolean = true,
    val playerProgressBarEnabled: Boolean = true,
    val playerPlaybackSpeedEnabled: Boolean = true,
    val playerAutoPlayEnabled: Boolean = true,
    val playerCaptionEnabled: Boolean = true,
    // Viewer Interaction Settings
    val interactionLikeEnabled: Boolean = true,
    val interactionCommentEnabled: Boolean = true,
    val interactionShareEnabled: Boolean = true,
    val interactionSaveEnabled: Boolean = true,
    val interactionReportEnabled: Boolean = true,
    // Video Visibility Control
    val visibilityPublicEnabled: Boolean = true,
    val visibilityPrivateEnabled: Boolean = true,
    val visibilityUnlistedEnabled: Boolean = true,
    val ownerApprovalRequired: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val isSystemActive: Boolean get() = masterEnabled && simpleVideoSystemEnabled
    val effectiveUploadEnabled: Boolean get() = isSystemActive && videoUploadEnabled
    val effectivePlayerEnabled: Boolean get() = isSystemActive && videoPlayerEnabled
    val effectiveQualityEnabled: Boolean get() = effectivePlayerEnabled && videoQualityEnabled && playerQualitySelectionEnabled
    val effectiveThumbnailEnabled: Boolean get() = isSystemActive && videoThumbnailEnabled
    val effectiveDescriptionEnabled: Boolean get() = isSystemActive && videoDescriptionEnabled
    val effectiveCategoryEnabled: Boolean get() = isSystemActive && videoCategoryEnabled
    val effectiveLikeEnabled: Boolean get() = isSystemActive && likeEnabled && interactionLikeEnabled
    val effectiveCommentEnabled: Boolean get() = isSystemActive && commentEnabled && interactionCommentEnabled
    val effectiveShareEnabled: Boolean get() = isSystemActive && shareEnabled && interactionShareEnabled
    val effectiveSaveEnabled: Boolean get() = isSystemActive && saveEnabled && interactionSaveEnabled
    val effectiveReportEnabled: Boolean get() = isSystemActive && reportEnabled && interactionReportEnabled

    fun allowedPublishStatuses(): List<PublishStatus> = buildList {
        if (visibilityPublicEnabled) add(PublishStatus.PUBLISHED)
        if (visibilityPrivateEnabled) add(PublishStatus.DRAFT)
        if (visibilityUnlistedEnabled) add(PublishStatus.UNLISTED)
    }
}

@Entity(tableName = "video_categories")
data class VideoCategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "country_animation_events")
data class CountryAnimationEventEntity(
    @PrimaryKey val id: String,
    val countryCode: String,
    val countryNameEn: String,
    val countryNameBn: String,
    val eventName: String,
    val mediaUri: String,
    val mediaType: String = "IMAGE", // IMAGE, GIF, VIDEO
    val eventLogoUri: String = "",
    val eventLogoCloudUrl: String = "",
    val startAtMs: Long,
    val endAtMs: Long,
    val isEnabled: Boolean = true,
    val allowOtherCountries: Boolean = false,
    val cloudStorageUrl: String = "",
    val createdByOwnerId: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "channel_logo_history")
data class ChannelLogoHistoryEntity(
    @PrimaryKey val id: String,
    val logoUri: String, // "" means official default R.drawable.youdvd_logo
    val label: String,
    val isActive: Boolean = false,
    val cloudStorageUrl: String = "",
    val updatedByOwnerId: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "brand_animation_snapshots")
data class BrandAnimationSnapshotEntity(
    @PrimaryKey val id: String,
    val actionLabel: String,
    val openingAnimationEnabled: Boolean,
    val adminPanelAnimationEnabled: Boolean,
    val notificationAnimationEnabled: Boolean,
    val otherUiAnimationEnabled: Boolean,
    val useDefaultAnimation: Boolean,
    val selectedAnimationKey: String,
    val animationDurationMs: Int,
    val customAnimationsCsv: String,
    val customUploadedAnimationUri: String,
    val customUploadedAnimationType: String,
    val activeCustomLogoUri: String,
    val previousCustomLogoUri: String,
    val animTargetAppOpening: Boolean,
    val animTargetHomeHeaderLogo: Boolean,
    val animTargetNotification: Boolean,
    val animTargetOwnerPanel: Boolean,
    val logoTargetHomeHeader: Boolean,
    val logoTargetOpeningAnimation: Boolean,
    val logoTargetOwnerPanel: Boolean,
    val logoTargetStudioAndLive: Boolean,
    val createdByOwnerId: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "inactive_channel_policies")
data class InactiveChannelPolicyEntity(
    @PrimaryKey val id: Int = 1,
    val tier1MinDays: Int = 180, // 6 months - 1 year (Warning)
    val tier2MinDays: Int = 365, // 1 year - 18 months (Observation)
    val tier3MinDays: Int = 548, // 18 months - 2 years (Final Warning)
    val tier4MinDays: Int = 730, // 2 years completed (Pending Review)
    val recoveryGraceDays: Int = 30,
    val popularVideoMinViews: Long = 10_000L,
    val popularVideoMinWatchHours: Long = 100L,
    val popularVideoRecentDaysWindow: Int = 30,
    val popularVideoMinRecentViews: Long = 50L,
    val preservePopularVideosOnChannelClose: Boolean = true,
    val autoDailyScanEnabled: Boolean = true,
    val autoSendNotificationsEnabled: Boolean = true,
    val autoEmailEnabled: Boolean = true,
    val activeServerProvider: String = "FIREBASE_CLOUD_ADAPTER", // FIREBASE_CLOUD_ADAPTER, GOOGLE_CLOUD_RUN_REST, CUSTOM_CLOUD_SERVER
    val serverEndpointUrl: String = "",
    val serverAutoRetryEnabled: Boolean = true,
    val lastScanAtMs: Long = 0L,
    val lastScanStatus: String = "NEVER_RUN", // SUCCESS, PARTIAL_OFFLINE_QUEUED, FAILED, NEVER_RUN
    val lastScanErrorMessage: String = "",
    val totalJobsSucceeded: Int = 0,
    val totalJobsFailed: Int = 0,
    val totalChannelsDeleted: Int = 0,
    val totalStorageFreedMb: Double = 0.0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "inactive_channel_message_logs")
data class InactiveChannelMessageLogEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val channelName: String,
    val ownerUserId: String,
    val ownerName: String,
    val ownerEmail: String,
    val tierCode: String,
    val messageType: String, // WARNING, FINAL_NOTICE, CLOSURE_NOTICE
    val languageCode: String, // bn, en
    val subject: String,
    val body: String,
    val sentViaAppNotification: Boolean = true,
    val sentViaEmail: Boolean = true,
    val deliveryStatus: String = "DELIVERED", // SENT, DELIVERED, FAILED, PENDING_RETRY
    val failureReason: String = "",
    val isAutomated: Boolean = false,
    val sentByOwnerId: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val deliveredAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "inactive_channel_job_queue")
data class InactiveChannelJobQueueEntity(
    @PrimaryKey val id: String,
    val jobType: String, // DAILY_SCAN, TIER_NOTIFY, CLOUD_SYNC, SAFE_DELETE_STORAGE
    val targetChannelId: String = "",
    val tierCode: String = "",
    val status: String = "PENDING", // PENDING, COMPLETED, FAILED_RETRYABLE
    val attemptCount: Int = 0,
    val lastError: String = "",
    val serverProvider: String = "FIREBASE_CLOUD_ADAPTER",
    val scheduledAtMs: Long = System.currentTimeMillis(),
    val completedAtMs: Long = 0L
)

@Entity(tableName = "deleted_channel_audits")
data class DeletedChannelAuditEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val channelName: String,
    val ownerUserId: String,
    val ownerName: String,
    val deletedVideoCount: Int = 0,
    val preservedPopularVideoCount: Int = 0,
    val freedStorageMb: Double = 0.0,
    val backupSnapshotJson: String = "",
    val approvedByOwnerId: String = "",
    val deletedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "studio_inbox_messages")
data class StudioInboxMessageEntity(
    @PrimaryKey val id: String,
    val idempotencyKey: String,
    val recipientOwnerUserId: String,
    val recipientChannelId: String,
    val recipientChannelName: String = "",
    val recipientEmail: String = "",
    val senderUserId: String = "owner_tubox_root",
    val senderNameBn: String = "YOU DVD কর্তৃপক্ষ",
    val senderNameEn: String = "YOU DVD Authority",
    val senderVerified: Boolean = true,
    val categoryBucket: String = "INFO", // WARNING, INFO, IMPORTANT
    val messageType: String = "GENERAL_INFO", // 9 StudioInboxMessageType codes
    val titleBn: String,
    val titleEn: String,
    val summaryBn: String = "",
    val summaryEn: String = "",
    val bodyBn: String,
    val bodyEn: String,
    val problemNameBn: String = "",
    val problemNameEn: String = "",
    val problemDetailsBn: String = "",
    val problemDetailsEn: String = "",
    val probableCauseBn: String = "",
    val probableCauseEn: String = "",
    val solutionStepsBn: String = "",
    val solutionStepsEn: String = "",
    val resolutionDeadlineBn: String = "",
    val resolutionDeadlineEn: String = "",
    val consequenceIfUnresolvedBn: String = "",
    val consequenceIfUnresolvedEn: String = "",
    val fixActionTarget: String = "NONE", // StudioInboxFixTarget
    val fixTargetEntityId: String = "",
    val isRead: Boolean = false,
    val readAtMs: Long = 0L,
    val isImportant: Boolean = false,
    val isArchived: Boolean = false,
    val isLockedFromDeletion: Boolean = false,
    val isAutomated: Boolean = false,
    val deliveryStatus: String = "DELIVERED", // SENT, DELIVERED, FAILED, PENDING_RETRY
    val syncStatus: String = "SYNCED", // SYNCED, PENDING_SYNC, FAILED_SYNC
    val failureReason: String = "",
    val retentionDays: Int = 180,
    val expiresAtMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "studio_inbox_config")
data class StudioInboxConfigEntity(
    @PrimaryKey val id: Int = 1,
    val defaultRetentionDays: Int = 180,
    val autoDeleteExpiredEnabled: Boolean = true,
    val cloudSyncEnabled: Boolean = true,
    val pushAlertOnImportantEnabled: Boolean = true,
    val updatedByOwnerId: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "studio_inbox_owner_states")
data class StudioInboxOwnerStateEntity(
    @PrimaryKey val ownerUserId: String,
    val lastViewedAtMs: Long = 0L,
    val lastSyncedAtMs: Long = 0L
)

@Entity(tableName = "live_governance_config")
data class LiveGovernanceConfigEntity(
    @PrimaryKey val id: Int = 1,
    val liveStreamingEnabled: Boolean = true,
    val multiGuestLiveEnabled: Boolean = true,
    val requireExplicitChannelLiveApproval: Boolean = false,
    val maxGuestsLimit: Int = 10,
    val docImageVideoSharingEnabled: Boolean = true,
    val docEditingPermissionEnabled: Boolean = true,
    val micControlEnabled: Boolean = true,
    val voiceInputEnabled: Boolean = true,
    val defaultVoiceLanguageCode: String = "bn-BD",
    val liveChatEnabled: Boolean = true,
    val liveChatModerationEnabled: Boolean = true,
    val liveRecordingEnabled: Boolean = true,
    val autoUploadAfterLiveEnabled: Boolean = true,
    val channelPublishingPermissionEnabled: Boolean = true,
    val adminPermissionControlEnabled: Boolean = true,
    val moderatorPermissionControlEnabled: Boolean = true,
    val documentSharingEnabled: Boolean = true,
    val imageSharingEnabled: Boolean = true,
    val videoSharingEnabled: Boolean = true,
    val voiceLanguageEnabled: Boolean = true,
    val cameraControlEnabled: Boolean = true,
    val uploadRetryEnabled: Boolean = true,
    val blockUserEnabled: Boolean = true,
    val reportControlEnabled: Boolean = true,
    val adultContentFilterEnabled: Boolean = true,
    val channelApprovalEnabled: Boolean = true,
    val guestInvitationEnabled: Boolean = true,
    val liveBannerEnabled: Boolean = true,
    val liveRecommendationEnabled: Boolean = true,
    val featureStatesJson: String = "{}",
    val lastStatusCheckJson: String = "[]",
    val lastStatusCheckedAtMs: Long = 0L,
    val updatedByOwnerId: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "channel_live_permissions")
data class ChannelLivePermissionEntity(
    @PrimaryKey val channelId: String,
    val ownerUserId: String,
    val channelName: String,
    val status: String = "APPROVED", // APPROVED, PENDING, REVOKED, SUSPENDED
    val approvedByOwnerId: String = "",
    val reasonNote: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "channel_live_permission_audits")
data class ChannelLivePermissionAuditEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val channelName: String,
    val action: String, // REQUEST, APPROVE, REVOKE, SUSPEND, ADMIN_STOP_LIVE
    val previousStatus: String,
    val newStatus: String,
    val actorUserId: String,
    val actorRole: String,
    val note: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_role_assignments")
data class LiveRoleAssignmentEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val userName: String,
    val broadcastId: String = "GLOBAL", // GLOBAL or specific broadcastId
    val role: String, // ADMIN_MEMBER, LIVE_MODERATOR
    val grantedPermissionsCsv: String = "",
    val grantedByOwnerId: String = "",
    val isActive: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_pre_settings")
data class LivePreSettingsEntity(
    @PrimaryKey val channelId: String,
    val ownerUserId: String,
    val thumbnailUri: String = "",
    val title: String = "",
    val description: String = "",
    val hashtags: String = "",
    val tags: String = "",
    val category: String = "Tech",
    val cameraTested: Boolean = false,
    val micTested: Boolean = false,
    val voiceLanguageCode: String = "bn-BD",
    val maxParticipants: Int = 10,
    val selectedGuestChannelIdsCsv: String = "",
    val liveChatEnabled: Boolean = true,
    val viewerCommentsAllowed: Boolean = true,
    val autoPublishAfterLive: Boolean = true,
    val jointPublishConsentedChannelIdsCsv: String = "",
    val resolutionLabel: String = "720p HD",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_shared_media")
data class LiveSharedMediaEntity(
    @PrimaryKey val broadcastId: String,
    val presenterParticipantId: String = "",
    val presenterUserId: String = "",
    val mediaType: String = "NONE", // NONE, DOCUMENT, IMAGE, VIDEO
    val title: String = "",
    val fileUri: String = "",
    val mimeType: String = "",
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val zoomScale: Float = 1.0f,
    val isPlaying: Boolean = false,
    val playbackPositionMs: Long = 0L,
    val editableParticipantIdsCsv: String = "",
    val annotationsJson: String = "[]",
    val redoStackJson: String = "[]",
    val isActive: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_chat_moderation")
data class LiveChatModerationEntity(
    @PrimaryKey val id: String,
    val broadcastId: String,
    val blockedUserId: String,
    val blockedUserName: String,
    val blockedByUserId: String,
    val reason: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_recording_publish_jobs")
data class LiveRecordingPublishJobEntity(
    @PrimaryKey val id: String,
    val broadcastId: String,
    val channelId: String,
    val ownerUserId: String,
    val title: String,
    val description: String = "",
    val hashtags: String = "",
    val tags: String = "",
    val thumbnailUri: String = "",
    val category: String = "Live",
    val localRecordingUri: String = "",
    val cloudVideoUrl: String = "",
    val status: String = "PROCESSING", // RECORDING, PROCESSING, UPLOADING, PUBLISHED, FAILED_RETRY
    val retryCount: Int = 0,
    val errorMessage: String = "",
    val publishedVideoId: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_joint_publish_consents")
data class LiveJointPublishConsentEntity(
    @PrimaryKey val id: String,
    val broadcastId: String,
    val channelId: String,
    val channelName: String,
    val ownerUserId: String,
    val consentStatus: String = "PENDING", // PENDING, APPROVED, DECLINED
    val publishedVideoId: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "live_feature_change_logs")
data class LiveFeatureChangeLogEntity(
    @PrimaryKey val id: String,
    val featureKey: String,
    val featureTitleBn: String,
    val featureTitleEn: String,
    val previousState: String,
    val newState: String,
    val actionType: String = "SAVE_SETTINGS", // SAVE_SETTINGS, RESET_DEFAULT, CHECK_STATUS
    val note: String = "",
    val changedByOwnerId: String = "",
    val changedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "monetization_config")
data class MonetizationConfigEntity(
    @PrimaryKey val id: Int = 1,
    val subscribersEnabled: Boolean = true,
    val requiredSubscribers: Int = 1000,
    val longWatchTimeEnabled: Boolean = true,
    val requiredLongWatchValue: Int = 3000,
    val longWatchUnit: String = "HOURS", // HOURS, MINUTES
    val shortViewsEnabled: Boolean = true,
    val requiredShortViews: Long = 500_000L,
    val liveEligibilityEnabled: Boolean = true,
    val requiredLiveDurationValue: Int = 30,
    val liveDurationUnit: String = "MINUTES", // MINUTES, HOURS
    val liveMinViewersEnabled: Boolean = false,
    val requiredLiveMinViewers: Int = 5,
    val liveMinBroadcastsEnabled: Boolean = false,
    val requiredLiveMinBroadcasts: Int = 1,
    val timeWindowEnabled: Boolean = true,
    val timeWindowValue: Int = 12,
    val timeWindowUnit: String = "MONTHS", // DAYS, MONTHS
    val levelsEnabled: Boolean = true,
    val requireManualOwnerApproval: Boolean = true,
    val updatedByOwnerId: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "monetization_levels")
data class MonetizationLevelEntity(
    @PrimaryKey val id: String,
    val nameBn: String,
    val nameEn: String,
    val benefitsBn: String = "",
    val benefitsEn: String = "",
    val sortOrder: Int = 1,
    val isEnabled: Boolean = true,
    val subscribersEnabled: Boolean = true,
    val requiredSubscribers: Int = 1000,
    val longWatchTimeEnabled: Boolean = true,
    val requiredLongWatchValue: Int = 800,
    val longWatchUnit: String = "HOURS", // HOURS, MINUTES
    val shortViewsEnabled: Boolean = false,
    val requiredShortViews: Long = 100_000L,
    val liveEligibilityEnabled: Boolean = false,
    val requiredLiveDurationValue: Int = 30,
    val liveDurationUnit: String = "MINUTES", // MINUTES, HOURS
    val liveMinViewersEnabled: Boolean = false,
    val requiredLiveMinViewers: Int = 5,
    val revenueSharePercent: Int = 55,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "monetization_applications")
data class MonetizationApplicationEntity(
    @PrimaryKey val id: String,
    val channelId: String,
    val ownerUserId: String,
    val channelName: String,
    val appliedLevelId: String = "",
    val appliedLevelName: String = "",
    val subscribersSnapshot: Int = 0,
    val longWatchMinutesSnapshot: Double = 0.0,
    val shortValidViewsSnapshot: Long = 0L,
    val liveDurationMinutesSnapshot: Double = 0.0,
    val liveMaxPeakViewersSnapshot: Int = 0,
    val eligibilitySnapshotJson: String = "{}",
    val applicantNote: String = "",
    val status: String = "PENDING_REVIEW", // PENDING_REVIEW, APPROVED, REJECTED
    val ownerReviewNote: String = "",
    val reviewedByOwnerId: String = "",
    val appliedAtMs: Long = System.currentTimeMillis(),
    val reviewedAtMs: Long = 0L
)

@Entity(tableName = "channel_verification_controls")
data class ChannelVerificationControlConfigEntity(
    @PrimaryKey val id: Int = 1,
    val personalIdentityEnabled: Boolean = true,
    val dateOfBirthEnabled: Boolean = true,
    val countrySelectionEnabled: Boolean = true,
    val nationalityEnabled: Boolean = true,
    val genderEnabled: Boolean = true,
    val mobileNumberEnabled: Boolean = true,
    val emailEnabled: Boolean = true,
    val nidNumberEnabled: Boolean = true,
    val idFrontPhotoEnabled: Boolean = true,
    val idBackPhotoEnabled: Boolean = true,
    val passportOrAltIdEnabled: Boolean = true,
    val documentExpiryEnabled: Boolean = true,
    val selfieEnabled: Boolean = true,
    val liveFaceCheckEnabled: Boolean = true,
    val faceMatchCheckEnabled: Boolean = true,
    val countryAddressEnabled: Boolean = true,
    val divisionStateEnabled: Boolean = true,
    val districtCityEnabled: Boolean = true,
    val thanaLocalAreaEnabled: Boolean = true,
    val postOfficeEnabled: Boolean = true,
    val postalCodeEnabled: Boolean = true,
    val villageFullAddressEnabled: Boolean = true,
    val alternateContactEnabled: Boolean = true,
    val identityConsentEnabled: Boolean = true,
    val dataStorageConsentEnabled: Boolean = true,
    val duplicateIdDetectionEnabled: Boolean = true,
    val infoCorrectionAppealEnabled: Boolean = true,
    val approvalAndRejectionEnabled: Boolean = true,
    val verifiedBadgeEnabled: Boolean = true,
    val updatedByOwnerId: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "geo_countries")
data class GeoCountryEntity(
    @PrimaryKey val isoCode: String,
    val nameEn: String,
    val nameBn: String,
    val flagEmoji: String,
    val dialCode: String,
    val nationalityEn: String,
    val nationalityBn: String,
    val hasDivisions: Boolean = true,
    val hasDistricts: Boolean = true,
    val hasThana: Boolean = true,
    val hasPostOffice: Boolean = true,
    val hasPostalCode: Boolean = true,
    val divisionLabelBn: String,
    val divisionLabelEn: String,
    val districtLabelBn: String,
    val districtLabelEn: String,
    val thanaLabelBn: String,
    val thanaLabelEn: String,
    val postOfficeLabelBn: String,
    val postOfficeLabelEn: String,
    val postalCodeLabelBn: String,
    val postalCodeLabelEn: String,
    val hasNidSystem: Boolean = true,
    val acceptedDocTypesCsv: String = "NID,PASSPORT",
    val idGuidanceBn: String = "",
    val idGuidanceEn: String = ""
)

@Entity(tableName = "geo_admin_units")
data class GeoAdminUnitEntity(
    @PrimaryKey val id: String,
    val countryIso: String,
    val levelType: String, // DIVISION, DISTRICT, THANA, POST_OFFICE
    val parentId: String = "",
    val nameEn: String,
    val nameBn: String,
    val postalCode: String = ""
)

@Entity(tableName = "otp_challenges")
data class OtpChallengeEntity(
    @PrimaryKey val challengeId: String,
    val phoneNumber: String,
    val purpose: String = "REGISTER", // REGISTER, RECOVERY, DEVICE_CHALLENGE
    val channel: String = "SMS", // SMS, WHATSAPP, CALL, EMAIL
    val countryIso: String = "BD",
    val codeHash: String,
    val expiresAtMs: Long,
    val resendAvailableAtMs: Long,
    val attemptCount: Int = 0,
    val maxAttempts: Int = 5,
    val isLocked: Boolean = false,
    val isVerified: Boolean = false,
    val verifiedAtMs: Long = 0L,
    val deliveryMode: String = "UNCONFIGURED", // GATEWAY_DISPATCHED, GATEWAY_UNCONFIGURED, GATEWAY_FAILED
    val providerRefId: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "auth_governance_config")
data class AuthGovernanceConfigEntity(
    @PrimaryKey val id: Int = 1,
    // 1. Registration & Sign-In Mode Controls
    val mobileRegistrationEnabled: Boolean = true,
    val googleRegistrationEnabled: Boolean = true,
    val internationalCountryCodeEnabled: Boolean = false,
    val mobilePinLoginEnabled: Boolean = true,
    val googleLoginEnabled: Boolean = true,
    val pinRecoveryEnabled: Boolean = true,
    // Mandatory Security Locks (non-disableable)
    val fiveDigitOtpRequired: Boolean = true,
    val pinSecurityRequired: Boolean = true,
    val duplicatePreventionRequired: Boolean = true,
    val registrationReportsLogsEnabled: Boolean = false,
    // 2. SMS & OTP Settings (default OFF until Owner verifies live gateway)
    val smsEnabled: Boolean = false,
    val smsProviderName: String = "TWILIO", // TWILIO, FIREBASE_FUNCTIONS, CUSTOM_HTTPS
    val smsGatewayEndpoint: String = "",
    val smsGatewayVerified: Boolean = false,
    val smsGatewayVerifiedAtMs: Long = 0L,
    val smsSenderId: String = "YOU DVD",
    val otpLength: Int = 5,
    val otpExpiryMinutes: Int = 6,
    val resendCooldownSeconds: Int = 60,
    val dailyOtpLimitPerNumber: Int = 10,
    val smsUnitCostUsd: Double = 0.045,
    // 3. WhatsApp Business Settings
    val whatsappEnabled: Boolean = false,
    val whatsappProviderName: String = "WHATSAPP_CLOUD_API",
    val whatsappBusinessEndpoint: String = "",
    val whatsappGatewayVerified: Boolean = false,
    val whatsappGatewayVerifiedAtMs: Long = 0L,
    val whatsappTemplateName: String = "youdvd_otp_auth",
    val whatsappTemplateBody: String = "Your YOU DVD 5-digit code is {{1}}. Valid for {{2}} minutes.",
    val whatsappSupportedCountriesCsv: String = "BD,IN,SA,AE,MY,SG,GB,US,PK,ID",
    val whatsappUnitCostUsd: Double = 0.015,
    // 4. Automated Voice Call Settings
    val voiceCallEnabled: Boolean = false,
    val callProviderName: String = "TWILIO_VOICE",
    val callGatewayEndpoint: String = "",
    val callGatewayVerified: Boolean = false,
    val callGatewayVerifiedAtMs: Long = 0L,
    val voiceCodeScriptTemplate: String = "Welcome to YOU DVD. Your 5-digit verification code is {{1}}. Repeat: {{1}}.",
    val callSupportedCountriesCsv: String = "BD,IN,US,GB,CA,AU,SA,AE",
    val callCooldownSeconds: Int = 90,
    val callUnitCostUsd: Double = 0.060,
    // 5. Email Verification OTP Settings
    val emailOtpEnabled: Boolean = false,
    val emailProviderName: String = "SMTP_RELAY_FUNCTION",
    val emailGatewayEndpoint: String = "",
    val emailGatewayVerified: Boolean = false,
    val emailGatewayVerifiedAtMs: Long = 0L,
    val emailSubjectTemplate: String = "YOU DVD 5-Digit Verification Code",
    val emailBodyTemplate: String = "Your YOU DVD verification code is {{1}}. Valid for {{2}} minutes.",
    val emailOtpExpiryMinutes: Int = 6,
    val emailSupportedCountriesCsv: String = "ALL",
    val emailUnitCostUsd: Double = 0.002,
    // Security & New-Device Guard
    val requireOtpOnNewDeviceSignIn: Boolean = true,
    val suspiciousAttemptThreshold: Int = 2,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "auth_country_rules")
data class CountryAuthRuleEntity(
    @PrimaryKey val countryIso: String,
    val smsEnabled: Boolean = true,
    val whatsappEnabled: Boolean = false,
    val callEnabled: Boolean = false,
    val emailEnabled: Boolean = false,
    val primaryChannel: String = "SMS", // SMS, WHATSAPP, CALL, EMAIL
    val fallbackOrderCsv: String = "WHATSAPP,CALL,EMAIL",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "auth_otp_delivery_logs")
data class AuthOtpDeliveryLogEntity(
    @PrimaryKey val logId: String,
    val countryIso: String,
    val phoneOrTargetMasked: String,
    val channel: String, // SMS, WHATSAPP, CALL, EMAIL
    val purpose: String, // REGISTER, RECOVERY, DEVICE_CHALLENGE, OWNER_TEST
    val status: String, // SENT, FAILED, UNCONFIGURED, VERIFIED
    val unitCostUsd: Double = 0.0,
    val providerName: String = "",
    val providerRefId: String = "",
    val errorDetail: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "trusted_auth_devices")
data class TrustedAuthDeviceEntity(
    @PrimaryKey val trustKey: String, // "${userId}__${deviceId}"
    val userId: String,
    val deviceId: String,
    val deviceLabel: String,
    val isTrusted: Boolean = true,
    val failedPinAttempts: Int = 0,
    val lastSignedInAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "device_sessions")
data class DeviceSessionEntity(
    @PrimaryKey val sessionId: String, // "${deviceId}__${userId}"
    val deviceId: String,
    val deviceType: String = "ANDROID_PHONE", // ANDROID_PHONE, IPHONE, WINDOWS_PC, MAC, ANDROID_TV, OTHER
    val deviceModel: String = "",
    val osVersion: String = "",
    val userId: String,
    val userName: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val lastSignInAtMs: Long = System.currentTimeMillis(),
    val lastActiveAtMs: Long = System.currentTimeMillis(),
    val isSessionActive: Boolean = true,
    val endedByOwnerAtMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "immutable_account_channel_baselines")
data class ImmutableAccountChannelBaselineEntity(
    @PrimaryKey val baselineId: String, // "acc_${userId}" or "ch_${channelId}"
    val recordType: String, // ACCOUNT or CHANNEL
    val userId: String,
    val channelId: String = "",
    val fullName: String = "",
    val authProvider: String = "",
    val countryDialCode: String = "",
    val mobileNumber: String = "",
    val email: String = "",
    val googleAccountId: String = "",
    val channelName: String = "",
    val channelHandle: String = "",
    val countryName: String = "",
    val divisionOrState: String = "",
    val cityOrDistrict: String = "",
    val thanaOrArea: String = "",
    val villageOrStreet: String = "",
    val fullAddress: String = "",
    val verificationDocType: String = "",
    val capturedAtMs: Long = System.currentTimeMillis(),
    val sourceLabel: String = "ORIGINAL_CAPTURE"
)

@Entity(tableName = "record_change_history")
data class RecordChangeHistoryEntity(
    @PrimaryKey val changeId: String,
    val recordType: String, // ACCOUNT, CHANNEL, VERIFICATION
    val targetId: String,
    val userId: String,
    val channelId: String = "",
    val fieldName: String,
    val oldValue: String,
    val newValue: String,
    val changedByUserId: String,
    val changedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "owner_activity_events")
data class OwnerActivityEventEntity(
    @PrimaryKey val eventId: String,
    val eventType: String, // ACCOUNT_CREATED, SIGN_IN, CHANNEL_CREATED, CHANNEL_EDITED, DEVICE_CONNECTED, DEVICE_SESSION_ENDED, REPORT_GENERATED
    val userId: String = "",
    val userName: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val deviceId: String = "",
    val deviceLabel: String = "",
    val countryName: String = "",
    val titleBn: String,
    val titleEn: String,
    val detailsBn: String,
    val detailsEn: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_activity_reports")
data class SavedActivityReportEntity(
    @PrimaryKey val reportId: String,
    val rangeCode: String, // TODAY, DAYS_7, DAYS_15, DAYS_30
    val formatCode: String, // PDF, CSV, BOTH
    val languageCode: String, // bn, en
    val pdfFilePath: String = "",
    val csvFilePath: String = "",
    val totalAccountsSnapshot: Int = 0,
    val activeAccountsSnapshot: Int = 0,
    val totalChannelsSnapshot: Int = 0,
    val verifiedChannelsSnapshot: Int = 0,
    val activeDevicesSnapshot: Int = 0,
    val newRegistrationsSnapshot: Int = 0,
    val newChannelsSnapshot: Int = 0,
    val totalSignInsSnapshot: Int = 0,
    val summaryTextBn: String = "",
    val summaryTextEn: String = "",
    val generatedByOwnerId: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)



