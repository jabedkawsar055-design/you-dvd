package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TuboxDao {
    // Users
    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeUser(userId: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) AND email != '' LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE googleAccountId = :googleAccountId AND googleAccountId != '' LIMIT 1")
    suspend fun getUserByGoogleAccountId(googleAccountId: String): UserEntity?

    @Query("SELECT * FROM users WHERE phoneNumber = :phone AND phoneNumber != '' LIMIT 1")
    suspend fun getUserByPhone(phone: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Query("UPDATE users SET isBlocked = :blocked WHERE id = :userId")
    suspend fun setUserBlocked(userId: String, blocked: Boolean)

    @Query("UPDATE users SET isAdmin = :isAdmin WHERE id = :userId")
    suspend fun setUserAdmin(userId: String, isAdmin: Boolean)

    // Channels
    @Query("SELECT * FROM channels ORDER BY subscriberCount DESC")
    fun observeAllChannels(): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels")
    suspend fun getAllChannelsSync(): List<ChannelEntity>

    @Query("SELECT * FROM channels WHERE ownerUserId = :userId LIMIT 1")
    fun observeChannelByOwner(userId: String): Flow<ChannelEntity?>

    @Query("SELECT * FROM channels WHERE ownerUserId = :userId LIMIT 1")
    suspend fun getChannelByOwner(userId: String): ChannelEntity?

    @Query("SELECT * FROM channels WHERE id = :channelId LIMIT 1")
    fun observeChannel(channelId: String): Flow<ChannelEntity?>

    @Query("SELECT * FROM channels WHERE id = :channelId LIMIT 1")
    suspend fun getChannelById(channelId: String): ChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannel(channel: ChannelEntity)

    @Update
    suspend fun updateChannel(channel: ChannelEntity)

    @Query("UPDATE channels SET subscriberCount = MAX(0, subscriberCount + :delta) WHERE id = :channelId")
    suspend fun adjustSubscriberCount(channelId: String, delta: Int)

    @Query("UPDATE channels SET balanceBdt = balanceBdt + :earnedBdt, totalEarningsBdt = totalEarningsBdt + :earnedBdt WHERE id = :channelId")
    suspend fun addChannelEarnings(channelId: String, earnedBdt: Double)

    @Query("UPDATE channels SET balanceBdt = MAX(0.0, balanceBdt - :amountBdt) WHERE id = :channelId")
    suspend fun deductChannelBalance(channelId: String, amountBdt: Double)

    @Query("UPDATE channels SET balanceBdt = balanceBdt + :amountBdt WHERE id = :channelId")
    suspend fun refundChannelBalanceOnly(channelId: String, amountBdt: Double)

    // Videos
    @Query("SELECT * FROM videos ORDER BY createdAt DESC")
    fun observeAllVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE channelId = :channelId ORDER BY createdAt DESC")
    fun observeChannelVideos(channelId: String): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE channelId = :channelId")
    suspend fun getChannelVideosSync(channelId: String): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE id = :videoId LIMIT 1")
    fun observeVideo(videoId: String): Flow<VideoEntity?>

    @Query("SELECT * FROM videos WHERE id = :videoId LIMIT 1")
    suspend fun getVideoById(videoId: String): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideo(video: VideoEntity)

    @Query("DELETE FROM videos WHERE id = :videoId")
    suspend fun deleteVideo(videoId: String)

    @Query("UPDATE videos SET views = views + 1 WHERE id = :videoId")
    suspend fun incrementVideoViews(videoId: String)

    @Query("UPDATE videos SET likes = MAX(0, likes + :delta) WHERE id = :videoId")
    suspend fun adjustVideoLikes(videoId: String, delta: Long)

    @Query("UPDATE videos SET shares = shares + 1 WHERE id = :videoId")
    suspend fun incrementVideoShares(videoId: String)

    @Query("UPDATE videos SET watchTimeSeconds = watchTimeSeconds + :seconds, completedViews = completedViews + :completedInc, earningsBdt = earningsBdt + :earnedBdt WHERE id = :videoId")
    suspend fun recordVideoWatchMetrics(videoId: String, seconds: Long, completedInc: Long, earnedBdt: Double)

    @Query("UPDATE videos SET isApproved = :approved, isCopyrightFlagged = :flagged WHERE id = :videoId")
    suspend fun moderateVideo(videoId: String, approved: Boolean, flagged: Boolean)

    @Query("UPDATE videos SET isDisabled = :disabled WHERE id = :videoId")
    suspend fun setVideoDisabled(videoId: String, disabled: Boolean)

    @Query("UPDATE videos SET isArchived = :archived WHERE id = :videoId")
    suspend fun setVideoArchived(videoId: String, archived: Boolean)

    @Query("UPDATE videos SET isApproved = :approved WHERE id = :videoId")
    suspend fun setVideoApproved(videoId: String, approved: Boolean)

    @Query("UPDATE videos SET publishStatus = 'PUBLISHED', scheduledPublishAt = NULL WHERE id = :videoId")
    suspend fun publishVideoNow(videoId: String)

    @Query("UPDATE videos SET title = :title, tagline = :tagline, description = :description, publishStatus = :publishStatus, playlistId = :playlistId WHERE id = :videoId")
    suspend fun updateVideoDetails(
        videoId: String,
        title: String,
        tagline: String,
        description: String,
        publishStatus: com.example.model.PublishStatus,
        playlistId: String
    )

    // Watch events
    @Insert
    suspend fun insertWatchEvent(event: WatchEventEntity)

    @Query("SELECT * FROM watch_events WHERE channelId = :channelId AND timestamp >= :fromTs AND timestamp <= :toTs")
    suspend fun getWatchEventsInRange(channelId: String, fromTs: Long, toTs: Long): List<WatchEventEntity>

    @Query("SELECT * FROM watch_events WHERE channelId = :channelId ORDER BY timestamp DESC")
    fun observeChannelWatchEvents(channelId: String): Flow<List<WatchEventEntity>>

    @Query("SELECT * FROM watch_events WHERE viewerUserId = :userId ORDER BY timestamp DESC")
    fun observeUserWatchHistory(userId: String): Flow<List<WatchEventEntity>>

    @Query("DELETE FROM watch_events WHERE viewerUserId = :userId")
    suspend fun clearUserWatchHistory(userId: String)

    // Subscriptions
    @Query("SELECT * FROM subscriptions WHERE subscriberUserId = :userId AND isActive = 1")
    fun observeUserSubscriptions(userId: String): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions WHERE subscriberUserId = :userId AND channelId = :channelId LIMIT 1")
    suspend fun getSubscription(userId: String, channelId: String): SubscriptionEntity?

    @Query("SELECT * FROM subscriptions WHERE channelId = :channelId")
    suspend fun getChannelSubscriptionHistory(channelId: String): List<SubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubscription(sub: SubscriptionEntity)

    // Likes & Comments
    @Query("SELECT * FROM video_likes WHERE videoId = :videoId AND userId = :userId LIMIT 1")
    fun observeUserVideoLike(videoId: String, userId: String): Flow<VideoLikeEntity?>

    @Query("SELECT * FROM video_likes WHERE videoId = :videoId AND userId = :userId LIMIT 1")
    suspend fun getUserVideoLike(videoId: String, userId: String): VideoLikeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideoLike(like: VideoLikeEntity)

    @Query("DELETE FROM video_likes WHERE id = :likeId")
    suspend fun deleteVideoLike(likeId: String)

    @Query("SELECT videoId FROM video_likes WHERE userId = :userId")
    fun observeUserLikedVideoIds(userId: String): Flow<List<String>>

    @Query("SELECT * FROM comments WHERE videoId = :videoId ORDER BY timestamp DESC")
    fun observeVideoComments(videoId: String): Flow<List<CommentEntity>>

    @Query("SELECT c.* FROM comments c INNER JOIN videos v ON c.videoId = v.id WHERE v.channelId = :channelId ORDER BY c.timestamp DESC")
    fun observeChannelComments(channelId: String): Flow<List<CommentEntity>>

    @Query("SELECT COUNT(*) FROM comments WHERE videoId = :videoId")
    suspend fun getCommentCountSync(videoId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: CommentEntity)

    @Query("DELETE FROM comments WHERE id = :commentId")
    suspend fun deleteComment(commentId: String)

    // Messages
    @Query("SELECT * FROM messages WHERE senderUserId = :userId OR recipientUserId = :userId ORDER BY timestamp DESC")
    fun observeUserMessages(userId: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: MessageEntity)

    @Query("UPDATE messages SET isAccepted = 1, isRequest = 0 WHERE threadId = :threadId")
    suspend fun acceptMessageRequest(threadId: String)

    @Query("UPDATE messages SET isBlocked = 1 WHERE threadId = :threadId")
    suspend fun blockMessageThread(threadId: String)

    @Query("UPDATE messages SET isReported = 1 WHERE threadId = :threadId")
    suspend fun reportMessageThread(threadId: String)

    @Query("UPDATE messages SET isRead = 1 WHERE threadId = :threadId AND recipientUserId = :userId")
    suspend fun markThreadRead(threadId: String, userId: String)

    // Live Broadcasts & Multi-Guest Live System
    @Query("SELECT * FROM live_broadcasts ORDER BY isActive DESC, startedAt DESC")
    fun observeAllLiveBroadcasts(): Flow<List<LiveBroadcastEntity>>

    @Query("SELECT * FROM live_broadcasts WHERE id = :broadcastId LIMIT 1")
    suspend fun getLiveBroadcastById(broadcastId: String): LiveBroadcastEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveBroadcast(broadcast: LiveBroadcastEntity)

    @Query("SELECT * FROM live_participants ORDER BY joinedAtMs ASC")
    fun observeAllLiveParticipants(): Flow<List<LiveParticipantEntity>>

    @Query("SELECT * FROM live_participants WHERE broadcastId = :broadcastId ORDER BY joinedAtMs ASC")
    fun observeLiveParticipants(broadcastId: String): Flow<List<LiveParticipantEntity>>

    @Query("SELECT * FROM live_participants WHERE broadcastId = :broadcastId ORDER BY joinedAtMs ASC")
    suspend fun getLiveParticipantsSync(broadcastId: String): List<LiveParticipantEntity>

    @Query("SELECT * FROM live_participants WHERE id = :participantId LIMIT 1")
    suspend fun getLiveParticipantById(participantId: String): LiveParticipantEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveParticipant(participant: LiveParticipantEntity)

    @Query("DELETE FROM live_participants WHERE id = :participantId")
    suspend fun deleteLiveParticipant(participantId: String)

    @Query("SELECT * FROM live_invitations ORDER BY createdAtMs DESC")
    fun observeAllLiveInvitations(): Flow<List<LiveInvitationEntity>>

    @Query("SELECT * FROM live_invitations WHERE broadcastId = :broadcastId ORDER BY createdAtMs DESC")
    suspend fun getLiveInvitationsForBroadcastSync(broadcastId: String): List<LiveInvitationEntity>

    @Query("SELECT * FROM live_invitations WHERE id = :invitationId LIMIT 1")
    suspend fun getLiveInvitationById(invitationId: String): LiveInvitationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveInvitation(invitation: LiveInvitationEntity)

    @Query("SELECT * FROM live_channel_distributions ORDER BY addedAtMs ASC")
    fun observeAllLiveDistributions(): Flow<List<LiveChannelDistributionEntity>>

    @Query("SELECT * FROM live_channel_distributions")
    suspend fun getAllLiveDistributionsSync(): List<LiveChannelDistributionEntity>

    @Query("SELECT * FROM live_channel_distributions WHERE broadcastId = :broadcastId")
    suspend fun getLiveDistributionsForBroadcastSync(broadcastId: String): List<LiveChannelDistributionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveDistribution(distribution: LiveChannelDistributionEntity)

    @Query("DELETE FROM live_channel_distributions WHERE broadcastId = :broadcastId AND channelId = :channelId")
    suspend fun deleteLiveDistribution(broadcastId: String, channelId: String)

    @Query("SELECT * FROM live_signaling_events WHERE broadcastId = :broadcastId ORDER BY createdAtMs DESC LIMIT 100")
    fun observeLiveSignalingEvents(broadcastId: String): Flow<List<LiveSignalingMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiveSignalingEvent(event: LiveSignalingMessageEntity)

    @Query("SELECT * FROM live_chat WHERE broadcastId = :broadcastId AND isDeleted = 0 ORDER BY timestamp ASC")
    fun observeLiveChat(broadcastId: String): Flow<List<LiveChatEntity>>

    @Query("SELECT * FROM live_chat WHERE id = :chatId LIMIT 1")
    suspend fun getLiveChatByIdSync(chatId: String): LiveChatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiveChat(chat: LiveChatEntity)

    // Payment Accounts & Withdrawals
    @Query("SELECT * FROM payment_accounts WHERE channelId = :channelId ORDER BY createdAt DESC")
    fun observePaymentAccounts(channelId: String): Flow<List<PaymentAccountEntity>>

    @Query("SELECT * FROM payment_accounts ORDER BY createdAt DESC")
    fun observeAllPaymentAccounts(): Flow<List<PaymentAccountEntity>>

    @Query("SELECT * FROM payment_accounts WHERE id = :accountId LIMIT 1")
    suspend fun getPaymentAccountById(accountId: String): PaymentAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaymentAccount(account: PaymentAccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentAuditLog(log: PaymentAuditLogEntity)

    @Query("SELECT * FROM payment_audit_logs ORDER BY timestamp DESC")
    fun observePaymentAuditLogs(): Flow<List<PaymentAuditLogEntity>>

    @Query("SELECT * FROM withdrawals ORDER BY requestedAt DESC")
    fun observeAllWithdrawals(): Flow<List<WithdrawalEntity>>

    @Query("SELECT * FROM withdrawals WHERE channelId = :channelId ORDER BY requestedAt DESC")
    fun observeChannelWithdrawals(channelId: String): Flow<List<WithdrawalEntity>>

    @Query("SELECT * FROM withdrawals WHERE id = :withdrawalId LIMIT 1")
    suspend fun getWithdrawalById(withdrawalId: String): WithdrawalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWithdrawal(withdrawal: WithdrawalEntity)

    // Support Chat
    @Query("SELECT * FROM support_messages WHERE channelId = :channelId ORDER BY timestamp ASC")
    fun observeSupportMessages(channelId: String): Flow<List<SupportMessageEntity>>

    @Query("SELECT * FROM support_messages ORDER BY timestamp DESC")
    fun observeAllSupportMessages(): Flow<List<SupportMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupportMessage(message: SupportMessageEntity)

    // Reports & Copyright
    @Query("SELECT * FROM reports ORDER BY createdAt DESC")
    fun observeAllReports(): Flow<List<ReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReport(report: ReportEntity)

    // Notifications
    @Query("SELECT * FROM notifications WHERE recipientUserId = :userId OR recipientUserId = 'ALL' ORDER BY createdAt DESC")
    fun observeUserNotifications(userId: String): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :notificationId")
    suspend fun markNotificationRead(notificationId: String)

    // Platform Config
    @Query("SELECT * FROM platform_config WHERE id = 1 LIMIT 1")
    fun observePlatformConfig(): Flow<PlatformConfigEntity?>

    @Query("SELECT * FROM platform_config WHERE id = 1 LIMIT 1")
    suspend fun getPlatformConfigSync(): PlatformConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlatformConfig(config: PlatformConfigEntity)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE channelId = :channelId ORDER BY createdAt DESC")
    fun observeChannelPlaylists(channelId: String): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylistById(playlistId: String): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("UPDATE videos SET playlistId = :playlistId WHERE id = :videoId")
    suspend fun assignVideoToPlaylist(videoId: String, playlistId: String)

    // Community Posts & Polls
    @Query("SELECT * FROM community_posts WHERE channelId = :channelId ORDER BY createdAt DESC")
    fun observeChannelCommunityPosts(channelId: String): Flow<List<CommunityPostEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommunityPost(post: CommunityPostEntity)

    @Query("UPDATE community_posts SET likesCount = likesCount + 1 WHERE id = :postId")
    suspend fun likeCommunityPost(postId: String)

    @Query("SELECT * FROM community_votes WHERE postId = :postId AND userId = :userId LIMIT 1")
    suspend fun getCommunityVote(postId: String, userId: String): CommunityVoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommunityVote(vote: CommunityVoteEntity)

    @Query("UPDATE community_posts SET votesA = votesA + 1 WHERE id = :postId")
    suspend fun incrementPollVoteA(postId: String)

    @Query("UPDATE community_posts SET votesB = votesB + 1 WHERE id = :postId")
    suspend fun incrementPollVoteB(postId: String)

    // Saved & Downloaded Videos
    @Query("SELECT * FROM saved_videos WHERE userId = :userId ORDER BY savedAt DESC")
    fun observeUserSavedVideos(userId: String): Flow<List<SavedVideoEntity>>

    @Query("SELECT * FROM saved_videos WHERE userId = :userId AND videoId = :videoId LIMIT 1")
    suspend fun getSavedVideo(userId: String, videoId: String): SavedVideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedVideo(saved: SavedVideoEntity)

    @Query("DELETE FROM saved_videos WHERE id = :id")
    suspend fun deleteSavedVideo(id: String)

    @Query("SELECT * FROM downloaded_videos WHERE userId = :userId ORDER BY downloadedAt DESC")
    fun observeUserDownloads(userId: String): Flow<List<DownloadedVideoEntity>>

    @Query("SELECT * FROM downloaded_videos WHERE userId = :userId AND videoId = :videoId LIMIT 1")
    suspend fun getDownloadedVideo(userId: String, videoId: String): DownloadedVideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownloadedVideo(download: DownloadedVideoEntity)

    @Query("DELETE FROM downloaded_videos WHERE id = :id")
    suspend fun deleteDownloadedVideo(id: String)

    // Channel Verifications
    @Query("SELECT * FROM channel_verifications WHERE channelId = :channelId LIMIT 1")
    fun observeChannelVerification(channelId: String): Flow<ChannelVerificationEntity?>

    @Query("SELECT * FROM channel_verifications ORDER BY submittedAt DESC")
    fun observeAllChannelVerifications(): Flow<List<ChannelVerificationEntity>>

    @Query("SELECT * FROM channel_verifications WHERE channelId = :channelId LIMIT 1")
    suspend fun getChannelVerification(channelId: String): ChannelVerificationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelVerification(verification: ChannelVerificationEntity)

    // Devices operating the app
    @Query("SELECT * FROM app_devices ORDER BY lastActiveAt DESC")
    fun observeAllDevices(): Flow<List<AppDeviceEntity>>

    @Query("SELECT * FROM app_devices WHERE deviceId = :deviceId LIMIT 1")
    suspend fun getDeviceById(deviceId: String): AppDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(device: AppDeviceEntity)

    @Query("UPDATE app_devices SET isActive = :isActive, lastActiveAt = :now WHERE deviceId = :deviceId")
    suspend fun setDeviceActive(deviceId: String, isActive: Boolean, now: Long = System.currentTimeMillis())

    // Sync helpers for AI scanners
    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    suspend fun getAllUsersSync(): List<UserEntity>

    @Query("SELECT * FROM videos ORDER BY createdAt DESC")
    suspend fun getAllVideosSync(): List<VideoEntity>

    @Query("SELECT * FROM reports ORDER BY createdAt DESC")
    suspend fun getAllReportsSync(): List<ReportEntity>

    @Query("SELECT * FROM channel_verifications ORDER BY submittedAt DESC")
    suspend fun getAllChannelVerificationsSync(): List<ChannelVerificationEntity>

    @Query("SELECT * FROM comments ORDER BY timestamp DESC")
    suspend fun getAllCommentsSync(): List<CommentEntity>

    // ChatGPT AI Owner Management Config
    @Query("SELECT * FROM ai_management_config WHERE id = 1 LIMIT 1")
    fun observeAiConfig(): Flow<AiManagementConfigEntity?>

    @Query("SELECT * FROM ai_management_config WHERE id = 1 LIMIT 1")
    suspend fun getAiConfigSync(): AiManagementConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiConfig(config: AiManagementConfigEntity)

    // AI Per-Setting Permissions & Future Registry
    @Query("SELECT * FROM ai_setting_permissions ORDER BY category ASC, settingKey ASC")
    fun observeAiSettingPermissions(): Flow<List<AiSettingPermissionEntity>>

    @Query("SELECT * FROM ai_setting_permissions ORDER BY category ASC, settingKey ASC")
    suspend fun getAiSettingPermissionsSync(): List<AiSettingPermissionEntity>

    @Query("SELECT * FROM ai_setting_permissions WHERE settingKey = :settingKey LIMIT 1")
    suspend fun getAiSettingPermission(settingKey: String): AiSettingPermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiSettingPermission(permission: AiSettingPermissionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiSettingPermissions(permissions: List<AiSettingPermissionEntity>)

    // AI Action Logs & Approvals
    @Query("SELECT * FROM ai_action_logs ORDER BY createdAt DESC")
    fun observeAiActionLogs(): Flow<List<AiActionLogEntity>>

    @Query("SELECT * FROM ai_action_logs ORDER BY createdAt DESC")
    suspend fun getAiActionLogsSync(): List<AiActionLogEntity>

    @Query("SELECT * FROM ai_action_logs WHERE id = :id LIMIT 1")
    suspend fun getAiActionLogById(id: String): AiActionLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiActionLog(log: AiActionLogEntity)

    // AI Chat Box Messages
    @Query("SELECT * FROM ai_chat_messages ORDER BY timestamp ASC")
    fun observeAiChatMessages(): Flow<List<AiChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiChatMessage(message: AiChatMessageEntity)

    @Query("DELETE FROM ai_chat_messages")
    suspend fun clearAiChatMessages()

    // AI Moderation, Copyright, User, Channel, Security & Report Findings
    @Query("SELECT * FROM ai_moderation_findings ORDER BY createdAt DESC")
    fun observeAiFindings(): Flow<List<AiModerationFindingEntity>>

    @Query("SELECT * FROM ai_moderation_findings WHERE id = :id LIMIT 1")
    suspend fun getAiFindingById(id: String): AiModerationFindingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiFinding(finding: AiModerationFindingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAiFindings(findings: List<AiModerationFindingEntity>)

    // Ad Promotion & Advertising Management
    @Query("SELECT * FROM ad_platform_config WHERE id = 1 LIMIT 1")
    fun observeAdPlatformConfig(): Flow<AdPlatformConfigEntity?>

    @Query("SELECT * FROM ad_platform_config WHERE id = 1 LIMIT 1")
    suspend fun getAdPlatformConfigSync(): AdPlatformConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdPlatformConfig(config: AdPlatformConfigEntity)

    @Query("SELECT * FROM ad_campaigns ORDER BY createdAt DESC")
    fun observeAllAdCampaigns(): Flow<List<AdCampaignEntity>>

    @Query("SELECT * FROM ad_campaigns ORDER BY createdAt DESC")
    suspend fun getAllAdCampaignsSync(): List<AdCampaignEntity>

    @Query("SELECT * FROM ad_campaigns WHERE applicantUserId = :userId ORDER BY createdAt DESC")
    fun observeUserAdCampaigns(userId: String): Flow<List<AdCampaignEntity>>

    @Query("SELECT * FROM ad_campaigns WHERE id = :campaignId LIMIT 1")
    suspend fun getAdCampaignById(campaignId: String): AdCampaignEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdCampaign(campaign: AdCampaignEntity)

    @Query("SELECT * FROM ad_publishers ORDER BY createdAt DESC")
    fun observeAllAdPublishers(): Flow<List<AdPublisherEntity>>

    @Query("SELECT * FROM ad_publishers ORDER BY createdAt DESC")
    suspend fun getAllAdPublishersSync(): List<AdPublisherEntity>

    @Query("SELECT * FROM ad_publishers WHERE id = :publisherId LIMIT 1")
    suspend fun getAdPublisherById(publisherId: String): AdPublisherEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdPublisher(publisher: AdPublisherEntity)

    @Query("DELETE FROM ad_publishers WHERE id = :publisherId")
    suspend fun deleteAdPublisher(publisherId: String)

    @Query("UPDATE ad_campaigns SET impressionsServed = impressionsServed + 1, updatedAt = :now WHERE id = :campaignId")
    suspend fun incrementAdCampaignImpression(campaignId: String, now: Long = System.currentTimeMillis())

    @Query("SELECT * FROM ad_packages ORDER BY sortOrder ASC, priceBdt ASC")
    fun observeAllAdPackages(): Flow<List<AdPackageEntity>>

    @Query("SELECT * FROM ad_packages WHERE isEnabled = 1 ORDER BY sortOrder ASC, priceBdt ASC")
    fun observeEnabledAdPackages(): Flow<List<AdPackageEntity>>

    @Query("SELECT * FROM ad_packages ORDER BY sortOrder ASC, priceBdt ASC")
    suspend fun getAllAdPackagesSync(): List<AdPackageEntity>

    @Query("SELECT * FROM ad_packages WHERE id = :packageId LIMIT 1")
    suspend fun getAdPackageById(packageId: String): AdPackageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdPackage(pkg: AdPackageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdPackages(packages: List<AdPackageEntity>)

    @Query("DELETE FROM ad_packages WHERE id = :packageId")
    suspend fun deleteAdPackage(packageId: String)

    @Query("SELECT * FROM ad_type_configs ORDER BY isCustom ASC, defaultDurationSec ASC")
    fun observeAllAdTypeConfigs(): Flow<List<AdTypeConfigEntity>>

    @Query("SELECT * FROM ad_type_configs ORDER BY isCustom ASC, defaultDurationSec ASC")
    suspend fun getAllAdTypeConfigsSync(): List<AdTypeConfigEntity>

    @Query("SELECT * FROM ad_type_configs WHERE code = :code LIMIT 1")
    suspend fun getAdTypeConfigByCode(code: String): AdTypeConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdTypeConfig(typeConfig: AdTypeConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdTypeConfigs(typeConfigs: List<AdTypeConfigEntity>)

    @Query("SELECT * FROM ad_daily_metrics ORDER BY dateKey DESC")
    fun observeAllAdDailyMetrics(): Flow<List<AdDailyMetricEntity>>

    @Query("SELECT * FROM ad_daily_metrics WHERE advertiserUserId = :userId ORDER BY dateKey DESC")
    fun observeAdvertiserAdDailyMetrics(userId: String): Flow<List<AdDailyMetricEntity>>

    @Query("SELECT * FROM ad_daily_metrics WHERE campaignId = :campaignId ORDER BY dateKey DESC")
    fun observeCampaignDailyMetrics(campaignId: String): Flow<List<AdDailyMetricEntity>>

    @Query("SELECT * FROM ad_daily_metrics ORDER BY dateKey DESC")
    suspend fun getAllAdDailyMetricsSync(): List<AdDailyMetricEntity>

    @Query("SELECT * FROM ad_daily_metrics WHERE id = :id LIMIT 1")
    suspend fun getAdDailyMetricById(id: String): AdDailyMetricEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdDailyMetric(metric: AdDailyMetricEntity)

    @Query("SELECT * FROM ad_payment_logs ORDER BY timestamp DESC")
    fun observeAdPaymentLogs(): Flow<List<AdPaymentGatewayLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdPaymentLog(log: AdPaymentGatewayLogEntity)

    // Owner AI Assistant Persistent Instructions & Job Recovery
    @Query("SELECT * FROM ai_owner_instructions ORDER BY updatedAt DESC")
    fun observeOwnerAiInstructions(): Flow<List<AiOwnerInstructionEntity>>

    @Query("SELECT * FROM ai_owner_instructions ORDER BY updatedAt DESC")
    suspend fun getOwnerAiInstructionsSync(): List<AiOwnerInstructionEntity>

    @Query("SELECT * FROM ai_owner_instructions WHERE id = :id LIMIT 1")
    suspend fun getOwnerAiInstructionById(id: String): AiOwnerInstructionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOwnerAiInstruction(instruction: AiOwnerInstructionEntity)

    // TUBOX Studio & Owner Control System
    @Query("SELECT * FROM studio_global_config WHERE id = 1 LIMIT 1")
    fun observeStudioGlobalConfig(): Flow<StudioGlobalConfigEntity?>

    @Query("SELECT * FROM studio_global_config WHERE id = 1 LIMIT 1")
    suspend fun getStudioGlobalConfigSync(): StudioGlobalConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudioGlobalConfig(config: StudioGlobalConfigEntity)

    @Query("SELECT * FROM channel_studio_overrides ORDER BY updatedAt DESC")
    fun observeAllChannelStudioOverrides(): Flow<List<ChannelStudioOverrideEntity>>

    @Query("SELECT * FROM channel_studio_overrides WHERE channelId = :channelId LIMIT 1")
    fun observeChannelStudioOverride(channelId: String): Flow<ChannelStudioOverrideEntity?>

    @Query("SELECT * FROM channel_studio_overrides WHERE channelId = :channelId LIMIT 1")
    suspend fun getChannelStudioOverrideSync(channelId: String): ChannelStudioOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelStudioOverride(overrideEntity: ChannelStudioOverrideEntity)

    @Query("SELECT * FROM channel_studio_settings WHERE channelId = :channelId LIMIT 1")
    fun observeChannelStudioSettings(channelId: String): Flow<ChannelStudioSettingsEntity?>

    @Query("SELECT * FROM channel_studio_settings WHERE channelId = :channelId LIMIT 1")
    suspend fun getChannelStudioSettingsSync(channelId: String): ChannelStudioSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelStudioSettings(settings: ChannelStudioSettingsEntity)

    // Stories (strictly separated from Shorts)
    @Query("SELECT * FROM stories WHERE isPublic = 1 AND expiresAtMs > :nowMs ORDER BY createdAt DESC")
    fun observeActiveStories(nowMs: Long = System.currentTimeMillis()): Flow<List<StoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStory(story: StoryEntity)

    @Query("DELETE FROM stories WHERE id = :storyId")
    suspend fun deleteStory(storyId: String)

    // Homepage Owner Promo Ads
    @Query("SELECT * FROM home_promo_ads ORDER BY updatedAt DESC")
    fun observeAllHomePromoAds(): Flow<List<HomePromoAdEntity>>

    @Query("SELECT * FROM home_promo_ads ORDER BY updatedAt DESC")
    suspend fun getAllHomePromoAdsSync(): List<HomePromoAdEntity>

    @Query("SELECT * FROM home_promo_ads WHERE id = :adId LIMIT 1")
    suspend fun getHomePromoAdById(adId: String): HomePromoAdEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHomePromoAd(ad: HomePromoAdEntity)

    @Query("DELETE FROM home_promo_ads WHERE id = :adId")
    suspend fun deleteHomePromoAd(adId: String)

    @Query("UPDATE home_promo_ads SET impressions = impressions + 1 WHERE id = :adId")
    suspend fun incrementHomePromoImpression(adId: String)

    @Query("UPDATE home_promo_ads SET clicks = clicks + 1 WHERE id = :adId")
    suspend fun incrementHomePromoClick(adId: String)

    // Search System Config & Search Index
    @Query("SELECT * FROM search_system_config WHERE id = 1 LIMIT 1")
    fun observeSearchSystemConfig(): Flow<SearchSystemConfigEntity?>

    @Query("SELECT * FROM search_system_config WHERE id = 1 LIMIT 1")
    suspend fun getSearchSystemConfigSync(): SearchSystemConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchSystemConfig(config: SearchSystemConfigEntity)

    @Query("SELECT * FROM search_index_entries ORDER BY updatedAt DESC")
    fun observeSearchIndexEntries(): Flow<List<SearchIndexEntryEntity>>

    @Query("SELECT * FROM search_index_entries WHERE isPubliclyVisible = 1 ORDER BY createdAt DESC")
    suspend fun getPublicSearchIndexSync(): List<SearchIndexEntryEntity>

    @Query("SELECT COUNT(*) FROM search_index_entries")
    suspend fun getTotalSearchIndexCountSync(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchIndexEntries(entries: List<SearchIndexEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchIndexEntry(entry: SearchIndexEntryEntity)

    @Query("DELETE FROM search_index_entries")
    suspend fun clearSearchIndex()

    @Query("DELETE FROM search_index_entries WHERE docId = :docId")
    suspend fun deleteSearchIndexEntry(docId: String)

    // Sync helpers for search indexing
    @Query("SELECT * FROM playlists")
    suspend fun getAllPlaylistsSync(): List<PlaylistEntity>

    @Query("SELECT * FROM community_posts ORDER BY createdAt DESC")
    suspend fun getAllCommunityPostsSync(): List<CommunityPostEntity>

    @Query("SELECT * FROM live_broadcasts ORDER BY startedAt DESC")
    suspend fun getAllLiveBroadcastsSync(): List<LiveBroadcastEntity>

    // Cloud Activity & Diagnostics Logs
    @Query("SELECT * FROM cloud_activity_logs ORDER BY timestamp DESC")
    fun observeCloudActivityLogs(): Flow<List<CloudActivityLogEntity>>

    @Query("SELECT * FROM cloud_activity_logs ORDER BY timestamp DESC")
    suspend fun getCloudActivityLogsSync(): List<CloudActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCloudActivityLog(log: CloudActivityLogEntity)

    // Creator Income & Payment Management System
    @Query("SELECT * FROM payment_system_config WHERE id = 1 LIMIT 1")
    fun observePaymentSystemConfig(): Flow<PaymentSystemConfigEntity?>

    @Query("SELECT * FROM payment_system_config WHERE id = 1 LIMIT 1")
    suspend fun getPaymentSystemConfigSync(): PaymentSystemConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaymentSystemConfig(config: PaymentSystemConfigEntity)

    @Query("SELECT * FROM payment_accounts WHERE channelId = :channelId ORDER BY createdAt DESC")
    suspend fun getChannelPaymentAccountsSync(channelId: String): List<PaymentAccountEntity>

    @Query("SELECT * FROM payment_accounts ORDER BY createdAt DESC")
    suspend fun getAllPaymentAccountsSync(): List<PaymentAccountEntity>

    @Query("SELECT * FROM watch_events WHERE channelId = :channelId ORDER BY timestamp DESC")
    suspend fun getChannelWatchEventsSync(channelId: String): List<WatchEventEntity>

    @Query("SELECT * FROM creator_payout_transactions ORDER BY createdAt DESC")
    fun observeAllCreatorPayouts(): Flow<List<CreatorPayoutTransactionEntity>>

    @Query("SELECT * FROM creator_payout_transactions ORDER BY createdAt DESC")
    suspend fun getAllCreatorPayoutsSync(): List<CreatorPayoutTransactionEntity>

    @Query("SELECT * FROM creator_payout_transactions WHERE creatorChannelId = :channelId ORDER BY billingMonthKey DESC, createdAt DESC")
    fun observeChannelPayouts(channelId: String): Flow<List<CreatorPayoutTransactionEntity>>

    @Query("SELECT * FROM creator_payout_transactions WHERE creatorChannelId = :channelId ORDER BY billingMonthKey DESC, createdAt DESC")
    suspend fun getChannelPayoutsSync(channelId: String): List<CreatorPayoutTransactionEntity>

    @Query("SELECT * FROM creator_payout_transactions WHERE creatorChannelId = :channelId AND billingMonthKey = :billingMonthKey")
    suspend fun getPayoutsForChannelAndMonth(channelId: String, billingMonthKey: String): List<CreatorPayoutTransactionEntity>

    @Query("SELECT * FROM creator_payout_transactions WHERE id = :payoutId LIMIT 1")
    suspend fun getCreatorPayoutById(payoutId: String): CreatorPayoutTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCreatorPayout(payout: CreatorPayoutTransactionEntity)

    @Query("SELECT * FROM payment_complaints ORDER BY createdAt DESC")
    fun observeAllPaymentComplaints(): Flow<List<PaymentComplaintEntity>>

    @Query("SELECT * FROM payment_complaints ORDER BY createdAt DESC")
    suspend fun getAllPaymentComplaintsSync(): List<PaymentComplaintEntity>

    @Query("SELECT * FROM payment_complaints WHERE creatorChannelId = :channelId ORDER BY createdAt DESC")
    fun observeChannelPaymentComplaints(channelId: String): Flow<List<PaymentComplaintEntity>>

    @Query("SELECT * FROM payment_complaints WHERE id = :complaintId LIMIT 1")
    suspend fun getPaymentComplaintById(complaintId: String): PaymentComplaintEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaymentComplaint(complaint: PaymentComplaintEntity)

    // Owner Intelligence & Promotion Controls
    @Query("SELECT * FROM watch_events ORDER BY timestamp DESC")
    fun observeAllWatchEvents(): Flow<List<WatchEventEntity>>

    @Query("SELECT * FROM watch_events ORDER BY timestamp DESC")
    suspend fun getAllWatchEventsSync(): List<WatchEventEntity>

    @Query("SELECT * FROM notifications ORDER BY createdAt DESC LIMIT 50")
    fun observeRecentOwnerNotifications(): Flow<List<NotificationEntity>>

    @Query("DELETE FROM ad_campaigns WHERE id = :campaignId")
    suspend fun deleteAdCampaign(campaignId: String)

    @Query("SELECT * FROM promotion_controls ORDER BY updatedAt DESC")
    fun observeAllPromotionControls(): Flow<List<PromotionControlEntity>>

    @Query("SELECT * FROM promotion_controls ORDER BY updatedAt DESC")
    suspend fun getAllPromotionControlsSync(): List<PromotionControlEntity>

    @Query("SELECT * FROM promotion_controls WHERE targetKey = :targetKey LIMIT 1")
    suspend fun getPromotionControlByKey(targetKey: String): PromotionControlEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPromotionControl(control: PromotionControlEntity)

    @Query("DELETE FROM promotion_controls WHERE targetKey = :targetKey")
    suspend fun deletePromotionControl(targetKey: String)

    // Owner News Promotion
    @Query("SELECT * FROM news_promotions ORDER BY updatedAtMs DESC, createdAtMs DESC")
    fun observeAllNewsPromotions(): Flow<List<NewsPromotionEntity>>

    @Query("SELECT * FROM news_promotions WHERE isEnabled = 1 ORDER BY updatedAtMs DESC, createdAtMs DESC")
    fun observeActiveNewsPromotions(): Flow<List<NewsPromotionEntity>>

    @Query("SELECT * FROM news_promotions ORDER BY updatedAtMs DESC, createdAtMs DESC")
    suspend fun getAllNewsPromotionsSync(): List<NewsPromotionEntity>

    @Query("SELECT * FROM news_promotions WHERE id = :newsId LIMIT 1")
    suspend fun getNewsPromotionByIdSync(newsId: String): NewsPromotionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNewsPromotion(news: NewsPromotionEntity)

    @Query("DELETE FROM news_promotions WHERE id = :newsId")
    suspend fun deleteNewsPromotionById(newsId: String)

    // Short Video Drafts
    @Query("SELECT * FROM short_video_drafts WHERE ownerUserId = :userId ORDER BY updatedAtMs DESC")
    fun observeUserShortDrafts(userId: String): Flow<List<ShortDraftEntity>>

    @Query("SELECT * FROM short_video_drafts ORDER BY updatedAtMs DESC")
    fun observeAllShortDrafts(): Flow<List<ShortDraftEntity>>

    @Query("SELECT * FROM short_video_drafts WHERE id = :draftId LIMIT 1")
    suspend fun getShortDraftById(draftId: String): ShortDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortDraft(draft: ShortDraftEntity)

    @Query("DELETE FROM short_video_drafts WHERE id = :draftId")
    suspend fun deleteShortDraftById(draftId: String)

    // Simple Video Management Config & Categories
    @Query("SELECT * FROM simple_video_config WHERE id = 1 LIMIT 1")
    fun observeSimpleVideoConfig(): Flow<SimpleVideoConfigEntity?>

    @Query("SELECT * FROM simple_video_config WHERE id = 1 LIMIT 1")
    suspend fun getSimpleVideoConfigSync(): SimpleVideoConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSimpleVideoConfig(config: SimpleVideoConfigEntity)

    @Query("SELECT * FROM video_categories ORDER BY sortOrder ASC, createdAtMs ASC")
    fun observeAllVideoCategories(): Flow<List<VideoCategoryEntity>>

    @Query("SELECT * FROM video_categories ORDER BY sortOrder ASC, createdAtMs ASC")
    suspend fun getAllVideoCategoriesSync(): List<VideoCategoryEntity>

    @Query("SELECT * FROM video_categories WHERE id = :categoryId LIMIT 1")
    suspend fun getVideoCategoryById(categoryId: String): VideoCategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoCategory(category: VideoCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideoCategories(categories: List<VideoCategoryEntity>)

    // Advanced Shorts Management, Advertisement Control & AI Assistant
    @Query("SELECT videoId FROM comments")
    fun observeAllCommentVideoIds(): Flow<List<String>>

    @Query("SELECT * FROM shorts_system_config WHERE id = 1 LIMIT 1")
    fun observeShortsSystemConfig(): Flow<ShortsSystemConfigEntity?>

    @Query("SELECT * FROM shorts_system_config WHERE id = 1 LIMIT 1")
    suspend fun getShortsSystemConfigSync(): ShortsSystemConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortsSystemConfig(config: ShortsSystemConfigEntity)

    @Query("SELECT * FROM shorts_ad_library ORDER BY updatedAtMs DESC, createdAtMs DESC")
    fun observeAllShortsAds(): Flow<List<ShortsAdLibraryEntity>>

    @Query("SELECT * FROM shorts_ad_library ORDER BY updatedAtMs DESC, createdAtMs DESC")
    suspend fun getAllShortsAdsSync(): List<ShortsAdLibraryEntity>

    @Query("SELECT * FROM shorts_ad_library WHERE id = :adId LIMIT 1")
    suspend fun getShortsAdByIdSync(adId: String): ShortsAdLibraryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortsAd(ad: ShortsAdLibraryEntity)

    @Query("UPDATE shorts_ad_library SET impressionsCount = impressionsCount + 1 WHERE id = :adId")
    suspend fun incrementShortsAdImpression(adId: String)

    @Query("UPDATE shorts_ad_library SET skipsCount = skipsCount + 1 WHERE id = :adId")
    suspend fun incrementShortsAdSkip(adId: String)

    @Query("UPDATE shorts_ad_library SET clicksCount = clicksCount + 1 WHERE id = :adId")
    suspend fun incrementShortsAdClick(adId: String)

    @Query("UPDATE shorts_ad_library SET completedViewsCount = completedViewsCount + 1 WHERE id = :adId")
    suspend fun incrementShortsAdCompletedView(adId: String)

    @Query("SELECT * FROM shorts_channel_ad_assignments ORDER BY updatedAtMs DESC, createdAtMs DESC")
    fun observeAllShortsChannelAdAssignments(): Flow<List<ShortsChannelAdAssignmentEntity>>

    @Query("SELECT * FROM shorts_channel_ad_assignments ORDER BY updatedAtMs DESC, createdAtMs DESC")
    suspend fun getAllShortsChannelAdAssignmentsSync(): List<ShortsChannelAdAssignmentEntity>

    @Query("SELECT * FROM shorts_channel_ad_assignments WHERE id = :assignmentId LIMIT 1")
    suspend fun getShortsChannelAdAssignmentByIdSync(assignmentId: String): ShortsChannelAdAssignmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortsChannelAdAssignment(assignment: ShortsChannelAdAssignmentEntity)

    @Query("DELETE FROM shorts_channel_ad_assignments WHERE id = :assignmentId")
    suspend fun deleteShortsChannelAdAssignmentById(assignmentId: String)

    @Query("SELECT * FROM shorts_effect_items ORDER BY createdAtMs ASC")
    fun observeAllShortsEffectItems(): Flow<List<ShortsEffectItemEntity>>

    @Query("SELECT * FROM shorts_effect_items ORDER BY createdAtMs ASC")
    suspend fun getAllShortsEffectItemsSync(): List<ShortsEffectItemEntity>

    @Query("SELECT * FROM shorts_effect_items WHERE id = :effectId LIMIT 1")
    suspend fun getShortsEffectItemByIdSync(effectId: String): ShortsEffectItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortsEffectItem(effect: ShortsEffectItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortsEffectItems(effects: List<ShortsEffectItemEntity>)

    @Query("SELECT * FROM shorts_ai_recommendations ORDER BY createdAtMs DESC")
    fun observeAllShortsAiRecommendations(): Flow<List<ShortsAiRecommendationEntity>>

    @Query("SELECT * FROM shorts_ai_recommendations ORDER BY createdAtMs DESC")
    suspend fun getAllShortsAiRecommendationsSync(): List<ShortsAiRecommendationEntity>

    @Query("SELECT * FROM shorts_ai_recommendations WHERE id = :recId LIMIT 1")
    suspend fun getShortsAiRecommendationByIdSync(recId: String): ShortsAiRecommendationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortsAiRecommendation(rec: ShortsAiRecommendationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShortsAiRecommendations(recs: List<ShortsAiRecommendationEntity>)

    @Query("SELECT * FROM shorts_management_audit_logs ORDER BY timestampMs DESC LIMIT 200")
    fun observeShortsManagementAuditLogs(): Flow<List<ShortsManagementAuditLogEntity>>

    @Query("SELECT * FROM shorts_management_audit_logs ORDER BY timestampMs DESC LIMIT 200")
    suspend fun getShortsManagementAuditLogsSync(): List<ShortsManagementAuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortsManagementAuditLog(log: ShortsManagementAuditLogEntity)

    // Country-Based Animation & Brand Logo Management
    @Query("SELECT * FROM country_animation_events ORDER BY startAtMs ASC, updatedAtMs DESC")
    fun observeAllCountryAnimationEvents(): Flow<List<CountryAnimationEventEntity>>

    @Query("SELECT * FROM country_animation_events ORDER BY startAtMs ASC, updatedAtMs DESC")
    suspend fun getAllCountryAnimationEventsSync(): List<CountryAnimationEventEntity>

    @Query("SELECT * FROM country_animation_events WHERE id = :eventId LIMIT 1")
    suspend fun getCountryAnimationEventByIdSync(eventId: String): CountryAnimationEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCountryAnimationEvent(event: CountryAnimationEventEntity)

    @Query("DELETE FROM country_animation_events WHERE id = :eventId")
    suspend fun deleteCountryAnimationEventById(eventId: String)

    @Query("SELECT * FROM channel_logo_history ORDER BY createdAtMs DESC")
    fun observeChannelLogoHistory(): Flow<List<ChannelLogoHistoryEntity>>

    @Query("SELECT * FROM channel_logo_history ORDER BY createdAtMs DESC")
    suspend fun getChannelLogoHistorySync(): List<ChannelLogoHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelLogoHistory(entry: ChannelLogoHistoryEntity)

    @Query("UPDATE channel_logo_history SET isActive = 0")
    suspend fun deactivateAllChannelLogos()

    @Query("SELECT * FROM brand_animation_snapshots ORDER BY createdAtMs DESC LIMIT 20")
    fun observeBrandAnimationSnapshots(): Flow<List<BrandAnimationSnapshotEntity>>

    @Query("SELECT * FROM brand_animation_snapshots ORDER BY createdAtMs DESC LIMIT 20")
    suspend fun getBrandAnimationSnapshotsSync(): List<BrandAnimationSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBrandAnimationSnapshot(snapshot: BrandAnimationSnapshotEntity)

    @Query("DELETE FROM brand_animation_snapshots WHERE id = :snapshotId")
    suspend fun deleteBrandAnimationSnapshotById(snapshotId: String)

    // Inactive Channel Management System
    @Query("DELETE FROM channels WHERE id = :channelId")
    suspend fun deleteChannelById(channelId: String)

    @Query("DELETE FROM videos WHERE channelId = :channelId AND isPopularProtected = 0")
    suspend fun deleteNonPopularVideosForChannel(channelId: String)

    @Query("DELETE FROM videos WHERE channelId = :channelId")
    suspend fun deleteAllVideosForChannel(channelId: String)

    @Query("UPDATE videos SET isPopularProtected = :protected WHERE id = :videoId")
    suspend fun markVideoPopularProtected(videoId: String, protected: Boolean)

    @Query("SELECT COUNT(*) FROM withdrawals WHERE channelId = :channelId AND status = 'PENDING'")
    suspend fun getPendingWithdrawalCountForChannelSync(channelId: String): Int

    @Query("SELECT * FROM inactive_channel_policies WHERE id = 1 LIMIT 1")
    fun observeInactiveChannelPolicy(): Flow<InactiveChannelPolicyEntity?>

    @Query("SELECT * FROM inactive_channel_policies WHERE id = 1 LIMIT 1")
    suspend fun getInactiveChannelPolicySync(): InactiveChannelPolicyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInactiveChannelPolicy(policy: InactiveChannelPolicyEntity)

    @Query("SELECT * FROM inactive_channel_message_logs ORDER BY createdAtMs DESC LIMIT 500")
    fun observeInactiveChannelMessageLogs(): Flow<List<InactiveChannelMessageLogEntity>>

    @Query("SELECT * FROM inactive_channel_message_logs ORDER BY createdAtMs DESC LIMIT 500")
    suspend fun getInactiveChannelMessageLogsSync(): List<InactiveChannelMessageLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInactiveChannelMessageLog(log: InactiveChannelMessageLogEntity)

    @Query("DELETE FROM inactive_channel_message_logs WHERE id = :logId")
    suspend fun deleteInactiveChannelMessageLogById(logId: String)

    @Query("SELECT * FROM inactive_channel_job_queue ORDER BY scheduledAtMs DESC LIMIT 500")
    fun observeInactiveChannelJobs(): Flow<List<InactiveChannelJobQueueEntity>>

    @Query("SELECT * FROM inactive_channel_job_queue ORDER BY scheduledAtMs DESC LIMIT 500")
    suspend fun getInactiveChannelJobsSync(): List<InactiveChannelJobQueueEntity>

    @Query("SELECT * FROM inactive_channel_job_queue WHERE id = :jobId LIMIT 1")
    suspend fun getInactiveChannelJobByIdSync(jobId: String): InactiveChannelJobQueueEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInactiveChannelJob(job: InactiveChannelJobQueueEntity)

    @Query("DELETE FROM inactive_channel_job_queue WHERE id = :jobId")
    suspend fun deleteInactiveChannelJobById(jobId: String)

    @Query("SELECT * FROM deleted_channel_audits ORDER BY deletedAtMs DESC LIMIT 200")
    fun observeDeletedChannelAudits(): Flow<List<DeletedChannelAuditEntity>>

    @Query("SELECT * FROM deleted_channel_audits ORDER BY deletedAtMs DESC LIMIT 200")
    suspend fun getDeletedChannelAuditsSync(): List<DeletedChannelAuditEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletedChannelAudit(audit: DeletedChannelAuditEntity)

    @Query("DELETE FROM deleted_channel_audits WHERE id = :auditId")
    suspend fun deleteDeletedChannelAuditById(auditId: String)

    // Channel Owner Studio Smart Email Inbox
    @Query("SELECT * FROM studio_inbox_messages WHERE recipientOwnerUserId = :ownerUserId ORDER BY createdAtMs DESC")
    fun observeStudioInboxMessagesForOwner(ownerUserId: String): Flow<List<StudioInboxMessageEntity>>

    @Query("SELECT * FROM studio_inbox_messages WHERE recipientOwnerUserId = :ownerUserId ORDER BY createdAtMs DESC")
    suspend fun getStudioInboxMessagesForOwnerSync(ownerUserId: String): List<StudioInboxMessageEntity>

    @Query("SELECT * FROM studio_inbox_messages ORDER BY createdAtMs DESC LIMIT 500")
    fun observeAllStudioInboxMessages(): Flow<List<StudioInboxMessageEntity>>

    @Query("SELECT * FROM studio_inbox_messages ORDER BY createdAtMs DESC LIMIT 500")
    suspend fun getAllStudioInboxMessagesSync(): List<StudioInboxMessageEntity>

    @Query("SELECT * FROM studio_inbox_messages WHERE id = :messageId LIMIT 1")
    suspend fun getStudioInboxMessageByIdSync(messageId: String): StudioInboxMessageEntity?

    @Query("SELECT * FROM studio_inbox_messages WHERE idempotencyKey = :idempotencyKey LIMIT 1")
    suspend fun getStudioInboxMessageByIdempotencyKeySync(idempotencyKey: String): StudioInboxMessageEntity?

    @Query("SELECT * FROM studio_inbox_messages WHERE syncStatus != 'SYNCED' OR deliveryStatus = 'PENDING_RETRY' ORDER BY createdAtMs ASC")
    suspend fun getPendingSyncStudioInboxMessagesSync(): List<StudioInboxMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudioInboxMessage(message: StudioInboxMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudioInboxMessages(messages: List<StudioInboxMessageEntity>)

    @Query("DELETE FROM studio_inbox_messages WHERE id = :messageId")
    suspend fun deleteStudioInboxMessageById(messageId: String)

    @Query("DELETE FROM studio_inbox_messages WHERE expiresAtMs > 0 AND expiresAtMs <= :nowMs AND isImportant = 0 AND isLockedFromDeletion = 0")
    suspend fun deleteExpiredStudioInboxMessages(nowMs: Long): Int

    @Query("SELECT * FROM studio_inbox_config WHERE id = 1 LIMIT 1")
    fun observeStudioInboxConfig(): Flow<StudioInboxConfigEntity?>

    @Query("SELECT * FROM studio_inbox_config WHERE id = 1 LIMIT 1")
    suspend fun getStudioInboxConfigSync(): StudioInboxConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudioInboxConfig(config: StudioInboxConfigEntity)

    @Query("SELECT * FROM studio_inbox_owner_states WHERE ownerUserId = :ownerUserId LIMIT 1")
    fun observeStudioInboxOwnerState(ownerUserId: String): Flow<StudioInboxOwnerStateEntity?>

    @Query("SELECT * FROM studio_inbox_owner_states WHERE ownerUserId = :ownerUserId LIMIT 1")
    suspend fun getStudioInboxOwnerStateSync(ownerUserId: String): StudioInboxOwnerStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudioInboxOwnerState(state: StudioInboxOwnerStateEntity)

    // Complete Live Governance & Interactive Broadcast System
    @Query("SELECT * FROM live_governance_config WHERE id = 1 LIMIT 1")
    fun observeLiveGovernanceConfig(): Flow<LiveGovernanceConfigEntity?>

    @Query("SELECT * FROM live_governance_config WHERE id = 1 LIMIT 1")
    suspend fun getLiveGovernanceConfigSync(): LiveGovernanceConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveGovernanceConfig(config: LiveGovernanceConfigEntity)

    @Query("SELECT * FROM channel_live_permissions ORDER BY updatedAtMs DESC")
    fun observeAllChannelLivePermissions(): Flow<List<ChannelLivePermissionEntity>>

    @Query("SELECT * FROM channel_live_permissions")
    suspend fun getAllChannelLivePermissionsSync(): List<ChannelLivePermissionEntity>

    @Query("SELECT * FROM channel_live_permissions WHERE channelId = :channelId LIMIT 1")
    suspend fun getChannelLivePermissionSync(channelId: String): ChannelLivePermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelLivePermission(permission: ChannelLivePermissionEntity)

    @Query("SELECT * FROM channel_live_permission_audits ORDER BY timestampMs DESC LIMIT 300")
    fun observeChannelLivePermissionAudits(): Flow<List<ChannelLivePermissionAuditEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannelLivePermissionAudit(audit: ChannelLivePermissionAuditEntity)

    @Query("SELECT * FROM live_role_assignments ORDER BY updatedAtMs DESC")
    fun observeAllLiveRoleAssignments(): Flow<List<LiveRoleAssignmentEntity>>

    @Query("SELECT * FROM live_role_assignments")
    suspend fun getAllLiveRoleAssignmentsSync(): List<LiveRoleAssignmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveRoleAssignment(assignment: LiveRoleAssignmentEntity)

    @Query("DELETE FROM live_role_assignments WHERE id = :id")
    suspend fun deleteLiveRoleAssignmentById(id: String)

    @Query("SELECT * FROM live_pre_settings WHERE channelId = :channelId LIMIT 1")
    fun observeLivePreSettings(channelId: String): Flow<LivePreSettingsEntity?>

    @Query("SELECT * FROM live_pre_settings WHERE channelId = :channelId LIMIT 1")
    suspend fun getLivePreSettingsSync(channelId: String): LivePreSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLivePreSettings(settings: LivePreSettingsEntity)

    @Query("SELECT * FROM live_shared_media ORDER BY updatedAtMs DESC")
    fun observeAllLiveSharedMedia(): Flow<List<LiveSharedMediaEntity>>

    @Query("SELECT * FROM live_shared_media WHERE broadcastId = :broadcastId LIMIT 1")
    fun observeLiveSharedMediaForBroadcast(broadcastId: String): Flow<LiveSharedMediaEntity?>

    @Query("SELECT * FROM live_shared_media WHERE broadcastId = :broadcastId LIMIT 1")
    suspend fun getLiveSharedMediaSync(broadcastId: String): LiveSharedMediaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveSharedMedia(media: LiveSharedMediaEntity)

    @Query("SELECT * FROM live_chat_moderation WHERE broadcastId = :broadcastId ORDER BY createdAtMs DESC")
    fun observeLiveChatModeration(broadcastId: String): Flow<List<LiveChatModerationEntity>>

    @Query("SELECT * FROM live_chat_moderation WHERE broadcastId = :broadcastId AND blockedUserId = :userId LIMIT 1")
    suspend fun getLiveChatModerationSync(broadcastId: String, userId: String): LiveChatModerationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveChatModeration(mod: LiveChatModerationEntity)

    @Query("DELETE FROM live_chat_moderation WHERE broadcastId = :broadcastId AND blockedUserId = :userId")
    suspend fun deleteLiveChatModeration(broadcastId: String, userId: String)

    @Query("SELECT * FROM live_recording_publish_jobs ORDER BY updatedAtMs DESC")
    fun observeAllLiveRecordingPublishJobs(): Flow<List<LiveRecordingPublishJobEntity>>

    @Query("SELECT * FROM live_recording_publish_jobs WHERE id = :jobId LIMIT 1")
    suspend fun getLiveRecordingPublishJobByIdSync(jobId: String): LiveRecordingPublishJobEntity?

    @Query("SELECT * FROM live_recording_publish_jobs WHERE broadcastId = :broadcastId LIMIT 1")
    suspend fun getLiveRecordingPublishJobByBroadcastSync(broadcastId: String): LiveRecordingPublishJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveRecordingPublishJob(job: LiveRecordingPublishJobEntity)

    @Query("SELECT * FROM live_joint_publish_consents ORDER BY updatedAtMs DESC")
    fun observeAllLiveJointPublishConsents(): Flow<List<LiveJointPublishConsentEntity>>

    @Query("SELECT * FROM live_joint_publish_consents WHERE broadcastId = :broadcastId")
    suspend fun getLiveJointPublishConsentsForBroadcastSync(broadcastId: String): List<LiveJointPublishConsentEntity>

    @Query("SELECT * FROM live_joint_publish_consents WHERE id = :id LIMIT 1")
    suspend fun getLiveJointPublishConsentByIdSync(id: String): LiveJointPublishConsentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiveJointPublishConsent(consent: LiveJointPublishConsentEntity)

    @Query("SELECT * FROM live_feature_change_logs ORDER BY changedAtMs DESC LIMIT 120")
    fun observeLiveFeatureChangeLogs(): Flow<List<LiveFeatureChangeLogEntity>>

    @Query("SELECT * FROM live_feature_change_logs ORDER BY changedAtMs DESC")
    suspend fun getLiveFeatureChangeLogsSync(): List<LiveFeatureChangeLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiveFeatureChangeLog(log: LiveFeatureChangeLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiveFeatureChangeLogs(logs: List<LiveFeatureChangeLogEntity>)

    // Complete Monetization System (Owner Config, Levels, Applications, Valid Activity Metrics)
    @Query("SELECT * FROM watch_events WHERE channelId = :channelId ORDER BY timestamp DESC")
    suspend fun getWatchEventsForChannelSync(channelId: String): List<WatchEventEntity>

    @Query("SELECT * FROM live_broadcasts WHERE channelId = :channelId ORDER BY startedAt DESC")
    suspend fun getLiveBroadcastsForChannelSync(channelId: String): List<LiveBroadcastEntity>

    @Query("SELECT * FROM monetization_config WHERE id = 1 LIMIT 1")
    fun observeMonetizationConfig(): Flow<MonetizationConfigEntity?>

    @Query("SELECT * FROM monetization_config WHERE id = 1 LIMIT 1")
    suspend fun getMonetizationConfigSync(): MonetizationConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonetizationConfig(config: MonetizationConfigEntity)

    @Query("SELECT * FROM monetization_levels ORDER BY sortOrder ASC, createdAtMs ASC")
    fun observeAllMonetizationLevels(): Flow<List<MonetizationLevelEntity>>

    @Query("SELECT * FROM monetization_levels ORDER BY sortOrder ASC, createdAtMs ASC")
    suspend fun getAllMonetizationLevelsSync(): List<MonetizationLevelEntity>

    @Query("SELECT * FROM monetization_levels WHERE id = :levelId LIMIT 1")
    suspend fun getMonetizationLevelByIdSync(levelId: String): MonetizationLevelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonetizationLevel(level: MonetizationLevelEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonetizationLevels(levels: List<MonetizationLevelEntity>)

    @Query("DELETE FROM monetization_levels WHERE id = :levelId")
    suspend fun deleteMonetizationLevelById(levelId: String)

    @Query("SELECT * FROM monetization_applications ORDER BY appliedAtMs DESC")
    fun observeAllMonetizationApplications(): Flow<List<MonetizationApplicationEntity>>

    @Query("SELECT * FROM monetization_applications WHERE channelId = :channelId ORDER BY appliedAtMs DESC")
    fun observeMonetizationApplicationsForChannel(channelId: String): Flow<List<MonetizationApplicationEntity>>

    @Query("SELECT * FROM monetization_applications ORDER BY appliedAtMs DESC")
    suspend fun getAllMonetizationApplicationsSync(): List<MonetizationApplicationEntity>

    @Query("SELECT * FROM monetization_applications WHERE channelId = :channelId ORDER BY appliedAtMs DESC")
    suspend fun getMonetizationApplicationsForChannelSync(channelId: String): List<MonetizationApplicationEntity>

    @Query("SELECT * FROM monetization_applications WHERE id = :applicationId LIMIT 1")
    suspend fun getMonetizationApplicationByIdSync(applicationId: String): MonetizationApplicationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonetizationApplication(application: MonetizationApplicationEntity)

    // Channel Verification 29-Toggle Owner Controls & Offline Geo Administrative Database
    @Query("SELECT * FROM channel_verification_controls WHERE id = 1 LIMIT 1")
    fun observeVerificationControls(): Flow<ChannelVerificationControlConfigEntity?>

    @Query("SELECT * FROM channel_verification_controls WHERE id = 1 LIMIT 1")
    suspend fun getVerificationControlsSync(): ChannelVerificationControlConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVerificationControls(config: ChannelVerificationControlConfigEntity)

    @Query("SELECT * FROM geo_countries ORDER BY nameEn ASC")
    fun observeGeoCountries(): Flow<List<GeoCountryEntity>>

    @Query("SELECT * FROM geo_countries ORDER BY nameEn ASC")
    suspend fun getAllGeoCountriesSync(): List<GeoCountryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGeoCountries(countries: List<GeoCountryEntity>)

    @Query("SELECT COUNT(*) FROM geo_admin_units")
    suspend fun getGeoAdminUnitsCount(): Int

    @Query("SELECT * FROM geo_admin_units WHERE countryIso = :countryIso AND levelType = :levelType AND parentId = :parentId ORDER BY nameEn ASC")
    suspend fun getGeoAdminUnitsSync(countryIso: String, levelType: String, parentId: String): List<GeoAdminUnitEntity>

    @Query("SELECT * FROM geo_admin_units WHERE countryIso = :countryIso ORDER BY nameEn ASC")
    suspend fun getAllGeoUnitsForCountrySync(countryIso: String): List<GeoAdminUnitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGeoAdminUnits(units: List<GeoAdminUnitEntity>)

    // Mobile 5-Digit OTP Challenges & Abuse Prevention
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOtpChallenge(challenge: OtpChallengeEntity)

    @Query("SELECT * FROM otp_challenges WHERE phoneNumber = :phoneNumber AND purpose = :purpose ORDER BY createdAtMs DESC LIMIT 1")
    suspend fun getLatestOtpChallenge(phoneNumber: String, purpose: String): OtpChallengeEntity?

    @Query("SELECT COUNT(*) FROM otp_challenges WHERE phoneNumber = :phoneNumber AND createdAtMs >= :sinceMs")
    suspend fun countOtpRequestsSince(phoneNumber: String, sinceMs: Long): Int

    @Query("DELETE FROM otp_challenges WHERE phoneNumber = :phoneNumber AND purpose = :purpose AND challengeId != :keepChallengeId")
    suspend fun deletePreviousChallengesForPhone(phoneNumber: String, purpose: String, keepChallengeId: String)

    @Query("DELETE FROM otp_challenges WHERE expiresAtMs < :cutoffMs")
    suspend fun pruneExpiredOtpChallenges(cutoffMs: Long)

    @Query("SELECT COUNT(*) FROM otp_challenges WHERE phoneNumber = :phoneNumber AND createdAtMs >= :startOfDayMs")
    suspend fun countOtpRequestsToday(phoneNumber: String, startOfDayMs: Long): Int

    // Owner Auth & Verification Governance Configuration
    @Query("SELECT * FROM auth_governance_config WHERE id = 1 LIMIT 1")
    fun observeAuthGovernanceConfig(): Flow<AuthGovernanceConfigEntity?>

    @Query("SELECT * FROM auth_governance_config WHERE id = 1 LIMIT 1")
    suspend fun getAuthGovernanceConfigSync(): AuthGovernanceConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAuthGovernanceConfig(config: AuthGovernanceConfigEntity)

    // Country-by-Country OTP Delivery Rules
    @Query("SELECT * FROM auth_country_rules ORDER BY countryIso ASC")
    fun observeAllCountryAuthRules(): Flow<List<CountryAuthRuleEntity>>

    @Query("SELECT * FROM auth_country_rules ORDER BY countryIso ASC")
    suspend fun getAllCountryAuthRulesSync(): List<CountryAuthRuleEntity>

    @Query("SELECT * FROM auth_country_rules WHERE countryIso = :countryIso LIMIT 1")
    suspend fun getCountryAuthRuleSync(countryIso: String): CountryAuthRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCountryAuthRule(rule: CountryAuthRuleEntity)

    // Real Server/Gateway OTP Delivery & Cost Telemetry Logs (Never fabricated)
    @Query("SELECT * FROM auth_otp_delivery_logs ORDER BY createdAtMs DESC LIMIT 500")
    fun observeAllAuthOtpDeliveryLogs(): Flow<List<AuthOtpDeliveryLogEntity>>

    @Query("SELECT * FROM auth_otp_delivery_logs ORDER BY createdAtMs DESC")
    suspend fun getAllAuthOtpDeliveryLogsSync(): List<AuthOtpDeliveryLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuthOtpDeliveryLog(log: AuthOtpDeliveryLogEntity)

    // Trusted Sign-In Devices & Suspicious Activity Guard
    @Query("SELECT * FROM trusted_auth_devices WHERE userId = :userId AND deviceId = :deviceId LIMIT 1")
    suspend fun getTrustedDeviceSync(userId: String, deviceId: String): TrustedAuthDeviceEntity?

    @Query("SELECT * FROM trusted_auth_devices WHERE userId = :userId")
    suspend fun getTrustedDevicesForUserSync(userId: String): List<TrustedAuthDeviceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrustedDevice(device: TrustedAuthDeviceEntity)

    // Multi-Account Device Sessions
    @Query("SELECT * FROM device_sessions ORDER BY lastActiveAtMs DESC")
    fun observeAllDeviceSessions(): Flow<List<DeviceSessionEntity>>

    @Query("SELECT * FROM device_sessions ORDER BY lastActiveAtMs DESC")
    suspend fun getAllDeviceSessionsSync(): List<DeviceSessionEntity>

    @Query("SELECT * FROM device_sessions WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getDeviceSessionById(sessionId: String): DeviceSessionEntity?

    @Query("SELECT * FROM device_sessions WHERE deviceId = :deviceId")
    suspend fun getDeviceSessionsByDeviceId(deviceId: String): List<DeviceSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceSession(session: DeviceSessionEntity)

    @Query("UPDATE device_sessions SET isSessionActive = :active, endedByOwnerAtMs = :endedAtMs WHERE sessionId = :sessionId")
    suspend fun setDeviceSessionActive(sessionId: String, active: Boolean, endedAtMs: Long)

    @Query("UPDATE device_sessions SET isSessionActive = 0, endedByOwnerAtMs = :endedAtMs WHERE deviceId = :deviceId AND isSessionActive = 1")
    suspend fun endAllSessionsForDevice(deviceId: String, endedAtMs: Long)

    // Immutable Account & Channel Baseline Records (IGNORE ensures existing original baselines are never overwritten)
    @Query("SELECT * FROM immutable_account_channel_baselines ORDER BY capturedAtMs DESC")
    fun observeAllImmutableBaselines(): Flow<List<ImmutableAccountChannelBaselineEntity>>

    @Query("SELECT * FROM immutable_account_channel_baselines ORDER BY capturedAtMs DESC")
    suspend fun getAllImmutableBaselinesSync(): List<ImmutableAccountChannelBaselineEntity>

    @Query("SELECT * FROM immutable_account_channel_baselines WHERE baselineId = :baselineId LIMIT 1")
    suspend fun getImmutableBaselineById(baselineId: String): ImmutableAccountChannelBaselineEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImmutableBaselineIfAbsent(baseline: ImmutableAccountChannelBaselineEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImmutableBaselinesIfAbsent(baselines: List<ImmutableAccountChannelBaselineEntity>)

    // Append-only Field Change History (tracks later edits without mutating baseline)
    @Query("SELECT * FROM record_change_history ORDER BY changedAtMs DESC LIMIT 500")
    fun observeRecordChangeHistory(): Flow<List<RecordChangeHistoryEntity>>

    @Query("SELECT * FROM record_change_history ORDER BY changedAtMs DESC")
    suspend fun getAllRecordChangeHistorySync(): List<RecordChangeHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecordChange(change: RecordChangeHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecordChanges(changes: List<RecordChangeHistoryEntity>)

    // Owner Activity History Events
    @Query("SELECT * FROM owner_activity_events ORDER BY timestampMs DESC LIMIT 1000")
    fun observeOwnerActivityEvents(): Flow<List<OwnerActivityEventEntity>>

    @Query("SELECT * FROM owner_activity_events ORDER BY timestampMs DESC")
    suspend fun getAllOwnerActivityEventsSync(): List<OwnerActivityEventEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOwnerActivityEvent(event: OwnerActivityEventEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOwnerActivityEvents(events: List<OwnerActivityEventEntity>)

    // Saved Generated Reports
    @Query("SELECT * FROM saved_activity_reports ORDER BY createdAtMs DESC LIMIT 200")
    fun observeSavedActivityReports(): Flow<List<SavedActivityReportEntity>>

    @Query("SELECT * FROM saved_activity_reports ORDER BY createdAtMs DESC")
    suspend fun getAllSavedActivityReportsSync(): List<SavedActivityReportEntity>

    @Query("SELECT * FROM saved_activity_reports WHERE reportId = :reportId LIMIT 1")
    suspend fun getSavedActivityReportById(reportId: String): SavedActivityReportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedActivityReport(report: SavedActivityReportEntity)
}
