package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.AdCampaignStatus
import com.example.model.AudienceType
import com.example.model.BangladeshPaymentCatalog
import com.example.model.ChannelType
import com.example.model.ChannelVerificationStatus
import com.example.model.CommentPolicy
import com.example.model.ContentType
import com.example.model.CreatorPayoutStatus
import com.example.model.GoalScope
import com.example.model.MonetizationStatus
import com.example.model.MonthlyPayoutDay
import com.example.model.PaymentAccountVerificationStatus
import com.example.model.PaymentComplaintStatus
import com.example.model.PaymentMethodType
import com.example.model.PublishStatus
import com.example.model.ReportStatus
import com.example.model.TimeItemType
import com.example.model.TimeManagementFeatureKey
import com.example.model.VideoFilterPreset
import com.example.model.WithdrawalStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TuboxTypeConverters {
    @TypeConverter fun fromContentType(v: ContentType): String = v.name
    @TypeConverter fun toContentType(v: String): ContentType = ContentType.valueOf(v)

    @TypeConverter fun fromChannelType(v: ChannelType): String = v.name
    @TypeConverter fun toChannelType(v: String): ChannelType = ChannelType.valueOf(v)

    @TypeConverter fun fromMonetizationStatus(v: MonetizationStatus): String = v.name
    @TypeConverter fun toMonetizationStatus(v: String): MonetizationStatus = MonetizationStatus.valueOf(v)

    @TypeConverter fun fromPaymentMethodType(v: PaymentMethodType): String = v.name
    @TypeConverter fun toPaymentMethodType(v: String): PaymentMethodType = PaymentMethodType.valueOf(v)

    @TypeConverter fun fromWithdrawalStatus(v: WithdrawalStatus): String = v.name
    @TypeConverter fun toWithdrawalStatus(v: String): WithdrawalStatus = WithdrawalStatus.valueOf(v)

    @TypeConverter fun fromReportStatus(v: ReportStatus): String = v.name
    @TypeConverter fun toReportStatus(v: String): ReportStatus = ReportStatus.valueOf(v)

    @TypeConverter fun fromAudienceType(v: AudienceType): String = v.name
    @TypeConverter fun toAudienceType(v: String): AudienceType = AudienceType.valueOf(v)

    @TypeConverter fun fromPublishStatus(v: PublishStatus): String = v.name
    @TypeConverter fun toPublishStatus(v: String): PublishStatus = PublishStatus.valueOf(v)

    @TypeConverter fun fromVideoFilterPreset(v: VideoFilterPreset): String = v.name
    @TypeConverter fun toVideoFilterPreset(v: String): VideoFilterPreset = VideoFilterPreset.valueOf(v)

    @TypeConverter fun fromCommentPolicy(v: CommentPolicy): String = v.name
    @TypeConverter fun toCommentPolicy(v: String): CommentPolicy = CommentPolicy.valueOf(v)

    @TypeConverter fun fromChannelVerificationStatus(v: ChannelVerificationStatus): String = v.name
    @TypeConverter fun toChannelVerificationStatus(v: String): ChannelVerificationStatus = ChannelVerificationStatus.valueOf(v)

    @TypeConverter fun fromPaymentAccountVerificationStatus(v: PaymentAccountVerificationStatus): String = v.name
    @TypeConverter fun toPaymentAccountVerificationStatus(v: String): PaymentAccountVerificationStatus =
        runCatching { PaymentAccountVerificationStatus.valueOf(v) }
            .getOrDefault(PaymentAccountVerificationStatus.PENDING_VERIFICATION)

    @TypeConverter fun fromAdCampaignStatus(v: AdCampaignStatus): String = v.name
    @TypeConverter fun toAdCampaignStatus(v: String): AdCampaignStatus =
        runCatching { AdCampaignStatus.valueOf(v) }
            .getOrDefault(AdCampaignStatus.SUBMITTED)

    @TypeConverter fun fromMonthlyPayoutDay(v: MonthlyPayoutDay): String = v.name
    @TypeConverter fun toMonthlyPayoutDay(v: String): MonthlyPayoutDay =
        runCatching { MonthlyPayoutDay.valueOf(v) }
            .getOrDefault(MonthlyPayoutDay.DAY_10)

    @TypeConverter fun fromCreatorPayoutStatus(v: CreatorPayoutStatus): String = v.name
    @TypeConverter fun toCreatorPayoutStatus(v: String): CreatorPayoutStatus =
        runCatching { CreatorPayoutStatus.valueOf(v) }
            .getOrDefault(CreatorPayoutStatus.PENDING)

    @TypeConverter fun fromPaymentComplaintStatus(v: PaymentComplaintStatus): String = v.name
    @TypeConverter fun toPaymentComplaintStatus(v: String): PaymentComplaintStatus =
        runCatching { PaymentComplaintStatus.valueOf(v) }
            .getOrDefault(PaymentComplaintStatus.OPEN)

    @TypeConverter fun fromTimeManagementFeatureKey(v: TimeManagementFeatureKey): String = v.name
    @TypeConverter fun toTimeManagementFeatureKey(v: String): TimeManagementFeatureKey =
        runCatching { TimeManagementFeatureKey.valueOf(v) }
            .getOrDefault(TimeManagementFeatureKey.DAILY_ROUTINE)

    @TypeConverter fun fromTimeItemType(v: TimeItemType): String = v.name
    @TypeConverter fun toTimeItemType(v: String): TimeItemType =
        runCatching { TimeItemType.valueOf(v) }
            .getOrDefault(TimeItemType.ROUTINE)

    @TypeConverter fun fromGoalScope(v: GoalScope): String = v.name
    @TypeConverter fun toGoalScope(v: String): GoalScope =
        runCatching { GoalScope.valueOf(v) }
            .getOrDefault(GoalScope.DAILY)
}

@Database(
    entities = [
        UserEntity::class,
        ChannelEntity::class,
        VideoEntity::class,
        WatchEventEntity::class,
        SubscriptionEntity::class,
        VideoLikeEntity::class,
        CommentEntity::class,
        MessageEntity::class,
        LiveBroadcastEntity::class,
        LiveParticipantEntity::class,
        LiveInvitationEntity::class,
        LiveChannelDistributionEntity::class,
        LiveSignalingMessageEntity::class,
        LiveChatEntity::class,
        PaymentAccountEntity::class,
        WithdrawalEntity::class,
        PaymentSystemConfigEntity::class,
        CreatorPayoutTransactionEntity::class,
        PaymentComplaintEntity::class,
        SupportMessageEntity::class,
        ReportEntity::class,
        NotificationEntity::class,
        PlatformConfigEntity::class,
        PlaylistEntity::class,
        CommunityPostEntity::class,
        CommunityVoteEntity::class,
        SavedVideoEntity::class,
        DownloadedVideoEntity::class,
        ChannelVerificationEntity::class,
        PaymentAuditLogEntity::class,
        AppDeviceEntity::class,
        AiManagementConfigEntity::class,
        AiSettingPermissionEntity::class,
        AiActionLogEntity::class,
        AiChatMessageEntity::class,
        AiModerationFindingEntity::class,
        AiOwnerInstructionEntity::class,
        AdPlatformConfigEntity::class,
        AdPublisherEntity::class,
        AdCampaignEntity::class,
        AdPackageEntity::class,
        AdTypeConfigEntity::class,
        AdDailyMetricEntity::class,
        AdPaymentGatewayLogEntity::class,
        StudioGlobalConfigEntity::class,
        ChannelStudioOverrideEntity::class,
        ChannelStudioSettingsEntity::class,
        StoryEntity::class,
        HomePromoAdEntity::class,
        SearchSystemConfigEntity::class,
        SearchIndexEntryEntity::class,
        CloudActivityLogEntity::class,
        PromotionControlEntity::class,
        OwnerTimeFeatureConfigEntity::class,
        UserTimeManagementProfileEntity::class,
        UserTimeManagementItemEntity::class,
        UserDailyTimeLogEntity::class,
        UserFocusSessionEntity::class,
        NewsPromotionEntity::class,
        ShortDraftEntity::class,
        SimpleVideoConfigEntity::class,
        VideoCategoryEntity::class,
        ShortsSystemConfigEntity::class,
        ShortsAdLibraryEntity::class,
        ShortsChannelAdAssignmentEntity::class,
        ShortsEffectItemEntity::class,
        ShortsAiRecommendationEntity::class,
        ShortsManagementAuditLogEntity::class,
        CountryAnimationEventEntity::class,
        ChannelLogoHistoryEntity::class,
        BrandAnimationSnapshotEntity::class,
        InactiveChannelPolicyEntity::class,
        InactiveChannelMessageLogEntity::class,
        InactiveChannelJobQueueEntity::class,
        DeletedChannelAuditEntity::class,
        StudioInboxMessageEntity::class,
        StudioInboxConfigEntity::class,
        StudioInboxOwnerStateEntity::class,
        LiveGovernanceConfigEntity::class,
        ChannelLivePermissionEntity::class,
        ChannelLivePermissionAuditEntity::class,
        LiveRoleAssignmentEntity::class,
        LivePreSettingsEntity::class,
        LiveSharedMediaEntity::class,
        LiveChatModerationEntity::class,
        LiveRecordingPublishJobEntity::class,
        LiveJointPublishConsentEntity::class,
        LiveFeatureChangeLogEntity::class,
        MonetizationConfigEntity::class,
        MonetizationLevelEntity::class,
        MonetizationApplicationEntity::class,
        ChannelVerificationControlConfigEntity::class,
        GeoCountryEntity::class,
        GeoAdminUnitEntity::class,
        OtpChallengeEntity::class,
        AuthGovernanceConfigEntity::class,
        CountryAuthRuleEntity::class,
        AuthOtpDeliveryLogEntity::class,
        TrustedAuthDeviceEntity::class,
        DeviceSessionEntity::class,
        ImmutableAccountChannelBaselineEntity::class,
        RecordChangeHistoryEntity::class,
        OwnerActivityEventEntity::class,
        SavedActivityReportEntity::class
    ],
    version = 44,
    exportSchema = false
)
@TypeConverters(TuboxTypeConverters::class)
abstract class TuboxDatabase : RoomDatabase() {
    abstract fun tuboxDao(): TuboxDao
    abstract fun timeManagementDao(): TimeManagementDao

    companion object {
        @Volatile
        private var INSTANCE: TuboxDatabase? = null

        val MIGRATION_18_19 = object : androidx.room.migration.Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN defaultSkipAfterSeconds INTEGER NOT NULL DEFAULT 5")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN nonSkippableMaxSeconds INTEGER NOT NULL DEFAULT 15")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN defaultDailyMinutesLimit INTEGER NOT NULL DEFAULT 60")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN defaultCampaignDays INTEGER NOT NULL DEFAULT 7")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN defaultTargetImpressions INTEGER NOT NULL DEFAULT 10000")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN defaultBasePriceBdt REAL NOT NULL DEFAULT 500.0")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN extraImpressionChargePer1kBdt REAL NOT NULL DEFAULT 50.0")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN enabledAdTypesCsv TEXT NOT NULL DEFAULT 'SKIPPABLE_VIDEO,NON_SKIPPABLE_VIDEO,SHORT_5S,STANDARD_15S,EXTENDED_30S,HOME_BANNER'")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN bannerAdBasePriceBdt REAL NOT NULL DEFAULT 800.0")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN customCountriesCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN enabledCurrenciesCsv TEXT NOT NULL DEFAULT 'BDT,USD,EUR,GBP,INR,SAR,AED,MYR'")

                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN entityType TEXT NOT NULL DEFAULT 'COMPANY'")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN stateProvince TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN city TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN postalCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN fullAddress TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN phoneCountryCode TEXT NOT NULL DEFAULT '+880'")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN companyRegNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN selectedCountryCode TEXT NOT NULL DEFAULT 'BD'")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN adTypeCode TEXT NOT NULL DEFAULT 'SKIPPABLE_VIDEO'")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN packageId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN packageNameSnapshot TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN adFileType TEXT NOT NULL DEFAULT 'VIDEO'")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN isSkippableRule INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN skipAfterSecondsRule INTEGER NOT NULL DEFAULT 5")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN dailyMinutesLimit INTEGER NOT NULL DEFAULT 60")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN displayedMinutesToday INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN lastDisplayDayKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN targetImpressions INTEGER NOT NULL DEFAULT 10000")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN completedViews INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN skipsCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN clicksCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN displayedSecondsTotal INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN remainingBudgetBdt REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN preferredStartDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN paymentAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN paymentCurrencyCode TEXT NOT NULL DEFAULT 'BDT'")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN paymentProofUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN isPausedByOwner INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ad_packages` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `nameBn` TEXT NOT NULL,
                        `adTypeCode` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `isSkippable` INTEGER NOT NULL,
                        `skipAfterSeconds` INTEGER NOT NULL,
                        `dailyMinutesLimit` INTEGER NOT NULL,
                        `campaignDays` INTEGER NOT NULL,
                        `targetImpressions` INTEGER NOT NULL,
                        `priceBdt` REAL NOT NULL,
                        `extraChargePer1kBdt` REAL NOT NULL,
                        `terms` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ad_type_configs` (
                        `code` TEXT NOT NULL,
                        `nameEn` TEXT NOT NULL,
                        `nameBn` TEXT NOT NULL,
                        `defaultDurationSec` INTEGER NOT NULL,
                        `isSkippable` INTEGER NOT NULL,
                        `skipAfterSeconds` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`code`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ad_daily_metrics` (
                        `id` TEXT NOT NULL,
                        `campaignId` TEXT NOT NULL,
                        `advertiserUserId` TEXT NOT NULL,
                        `packageId` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `monthKey` TEXT NOT NULL,
                        `yearKey` TEXT NOT NULL,
                        `impressions` INTEGER NOT NULL,
                        `completedViews` INTEGER NOT NULL,
                        `skips` INTEGER NOT NULL,
                        `clicks` INTEGER NOT NULL,
                        `displayedSeconds` INTEGER NOT NULL,
                        `spendBdt` REAL NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_19_20 = object : androidx.room.migration.Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementHomePageEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementPlayerBeforeEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementPlayerMidEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementPlayerAfterEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementSearchResultsEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementVideoFeedEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementCategoryPageEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementRelatedVideosEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN adRotationEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN defaultVideoIntervalVideos INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN smartPromotionEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN newCreatorPromotionEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN smallChannelPromotionEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN growingChannelPromotionEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN qualityVideoPromotionEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN smallChannelMaxSubsThreshold INTEGER NOT NULL DEFAULT 1000")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN newCreatorDaysThreshold INTEGER NOT NULL DEFAULT 30")

                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN placementSlotsCsv TEXT NOT NULL DEFAULT 'VIDEO_PLAYER_BEFORE,HOME_PAGE'")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN audienceTarget TEXT NOT NULL DEFAULT 'ALL'")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN videoIntervalCount INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN priorityScore INTEGER NOT NULL DEFAULT 5")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN isScheduled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN lastServedAtMs INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `promotion_controls` (
                        `targetKey` TEXT NOT NULL,
                        `targetType` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `isFeatured` INTEGER NOT NULL,
                        `isPromotionStopped` INTEGER NOT NULL,
                        `promotionCategory` TEXT NOT NULL,
                        `priorityBoost` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`targetKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_20_21 = object : androidx.room.migration.Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeDateBannerEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeDateTextBn TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeDateTextEn TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeDateDisplayMode TEXT NOT NULL DEFAULT 'AUTO_SWITCH'")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeDateAutoSwitchEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeDateBnDurationSeconds INTEGER NOT NULL DEFAULT 5")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeDateEnDurationSeconds INTEGER NOT NULL DEFAULT 5")
            }
        }

        val MIGRATION_21_22 = object : androidx.room.migration.Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `owner_time_feature_config` (
                        `id` INTEGER NOT NULL,
                        `featureStatesCsv` TEXT NOT NULL,
                        `updatedByOwnerId` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_time_management_profiles` (
                        `userId` TEXT NOT NULL,
                        `dailyWatchLimitMinutes` INTEGER NOT NULL,
                        `warningBeforeLimitMinutes` INTEGER NOT NULL,
                        `focusDefaultMinutes` INTEGER NOT NULL,
                        `breakWorkIntervalMinutes` INTEGER NOT NULL,
                        `breakStudyIntervalMinutes` INTEGER NOT NULL,
                        `sleepBedtimeMinuteOfDay` INTEGER NOT NULL,
                        `sleepWakeMinuteOfDay` INTEGER NOT NULL,
                        `sleepReminderLeadMinutes` INTEGER NOT NULL,
                        `manualScheduleEnabled` INTEGER NOT NULL,
                        `manualBlockedStartMinute` INTEGER NOT NULL,
                        `manualBlockedEndMinute` INTEGER NOT NULL,
                        `manualAllowedDaysCsv` TEXT NOT NULL,
                        `autoTimeManagementEnabled` INTEGER NOT NULL,
                        `emergencyOverrideDurationMinutes` INTEGER NOT NULL,
                        `overrideExpiresAtMs` INTEGER NOT NULL,
                        `overrideUsedCountToday` INTEGER NOT NULL,
                        `overrideDayKey` TEXT NOT NULL,
                        `personalArchiveConsentEnabled` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_time_management_items` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `featureKey` TEXT NOT NULL,
                        `itemType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `categoryOrSubject` TEXT NOT NULL,
                        `goalScope` TEXT NOT NULL,
                        `startMinuteOfDay` INTEGER NOT NULL,
                        `endMinuteOfDay` INTEGER NOT NULL,
                        `targetMinutes` INTEGER NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `daysOfWeekCsv` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_daily_time_logs` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `videoWatchSeconds` INTEGER NOT NULL,
                        `shortWatchSeconds` INTEGER NOT NULL,
                        `longWatchSeconds` INTEGER NOT NULL,
                        `screenTimeSeconds` INTEGER NOT NULL,
                        `focusMinutesCompleted` INTEGER NOT NULL,
                        `studyMinutesLogged` INTEGER NOT NULL,
                        `workMinutesLogged` INTEGER NOT NULL,
                        `sleepMinutesLogged` INTEGER NOT NULL,
                        `breaksTaken` INTEGER NOT NULL,
                        `routinesCompleted` INTEGER NOT NULL,
                        `goalsCompleted` INTEGER NOT NULL,
                        `remindersTriggered` INTEGER NOT NULL,
                        `warningShownToday` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_focus_sessions` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `dateKey` TEXT NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `plannedMinutes` INTEGER NOT NULL,
                        `actualSeconds` INTEGER NOT NULL,
                        `completed` INTEGER NOT NULL,
                        `startedAtMs` INTEGER NOT NULL,
                        `endedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_22_23 = object : androidx.room.migration.Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE platform_config ADD COLUMN newsPromotionEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `news_promotions` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `details` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `createdByOwnerId` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_23_24 = object : androidx.room.migration.Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `short_video_drafts` (
                        `id` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `hashtags` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `audienceType` TEXT NOT NULL,
                        `publishStatus` TEXT NOT NULL,
                        `commentPolicy` TEXT NOT NULL,
                        `coverImageUri` TEXT NOT NULL,
                        `exportedVideoUri` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `projectJson` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_24_25 = object : androidx.room.migration.Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN format TEXT NOT NULL DEFAULT 'mp4'")
                db.execSQL("ALTER TABLE videos ADD COLUMN resolutionLabel TEXT NOT NULL DEFAULT '1080p'")
                db.execSQL("ALTER TABLE videos ADD COLUMN isDisabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE videos ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `simple_video_config` (
                        `id` INTEGER NOT NULL,
                        `masterEnabled` INTEGER NOT NULL,
                        `simpleVideoSystemEnabled` INTEGER NOT NULL,
                        `videoUploadEnabled` INTEGER NOT NULL,
                        `videoPlayerEnabled` INTEGER NOT NULL,
                        `videoQualityEnabled` INTEGER NOT NULL,
                        `videoThumbnailEnabled` INTEGER NOT NULL,
                        `videoDescriptionEnabled` INTEGER NOT NULL,
                        `videoCategoryEnabled` INTEGER NOT NULL,
                        `likeEnabled` INTEGER NOT NULL,
                        `commentEnabled` INTEGER NOT NULL,
                        `shareEnabled` INTEGER NOT NULL,
                        `saveEnabled` INTEGER NOT NULL,
                        `reportEnabled` INTEGER NOT NULL,
                        `validateFormat` INTEGER NOT NULL,
                        `validateSize` INTEGER NOT NULL,
                        `validateDuration` INTEGER NOT NULL,
                        `validateResolution` INTEGER NOT NULL,
                        `allowedFormatsCsv` TEXT NOT NULL,
                        `maxSizeMb` INTEGER NOT NULL,
                        `maxDurationSeconds` INTEGER NOT NULL,
                        `minWidthPx` INTEGER NOT NULL,
                        `minHeightPx` INTEGER NOT NULL,
                        `cloudUploadRequired` INTEGER NOT NULL,
                        `playerPlayPauseEnabled` INTEGER NOT NULL,
                        `playerFullScreenEnabled` INTEGER NOT NULL,
                        `playerVolumeEnabled` INTEGER NOT NULL,
                        `playerQualitySelectionEnabled` INTEGER NOT NULL,
                        `playerProgressBarEnabled` INTEGER NOT NULL,
                        `playerPlaybackSpeedEnabled` INTEGER NOT NULL,
                        `playerAutoPlayEnabled` INTEGER NOT NULL,
                        `playerCaptionEnabled` INTEGER NOT NULL,
                        `interactionLikeEnabled` INTEGER NOT NULL,
                        `interactionCommentEnabled` INTEGER NOT NULL,
                        `interactionShareEnabled` INTEGER NOT NULL,
                        `interactionSaveEnabled` INTEGER NOT NULL,
                        `interactionReportEnabled` INTEGER NOT NULL,
                        `visibilityPublicEnabled` INTEGER NOT NULL,
                        `visibilityPrivateEnabled` INTEGER NOT NULL,
                        `visibilityUnlistedEnabled` INTEGER NOT NULL,
                        `ownerApprovalRequired` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `video_categories` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_25_26 = object : androidx.room.migration.Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shorts_system_config` (
                        `id` INTEGER NOT NULL,
                        `masterEnabled` INTEGER NOT NULL,
                        `shortsSystemEnabled` INTEGER NOT NULL,
                        `shortsCameraEnabled` INTEGER NOT NULL,
                        `shortsUploadEnabled` INTEGER NOT NULL,
                        `shortsEditingEnabled` INTEGER NOT NULL,
                        `cameraEffectsEnabled` INTEGER NOT NULL,
                        `videoFiltersEnabled` INTEGER NOT NULL,
                        `arEffectsEnabled` INTEGER NOT NULL,
                        `beautyEffectsEnabled` INTEGER NOT NULL,
                        `audioEffectsEnabled` INTEGER NOT NULL,
                        `backgroundRemoveEnabled` INTEGER NOT NULL,
                        `noiseRemovalEnabled` INTEGER NOT NULL,
                        `shortsRecommendationEnabled` INTEGER NOT NULL,
                        `shortsViewerEnabled` INTEGER NOT NULL,
                        `camFrontEnabled` INTEGER NOT NULL,
                        `camBackEnabled` INTEGER NOT NULL,
                        `camSwitchEnabled` INTEGER NOT NULL,
                        `camFlashEnabled` INTEGER NOT NULL,
                        `camZoomEnabled` INTEGER NOT NULL,
                        `camTimerEnabled` INTEGER NOT NULL,
                        `camResolutionEnabled` INTEGER NOT NULL,
                        `camFrameRateEnabled` INTEGER NOT NULL,
                        `camRecordingQualityEnabled` INTEGER NOT NULL,
                        `camAccessEnabled` INTEGER NOT NULL,
                        `disabledFiltersCsv` TEXT NOT NULL,
                        `audioVoiceEnabled` INTEGER NOT NULL,
                        `audioMusicLibraryEnabled` INTEGER NOT NULL,
                        `audioSfxEnabled` INTEGER NOT NULL,
                        `audioDjRemixEnabled` INTEGER NOT NULL,
                        `editTrimEnabled` INTEGER NOT NULL,
                        `editCropEnabled` INTEGER NOT NULL,
                        `editSpeedEnabled` INTEGER NOT NULL,
                        `editTextOverlayEnabled` INTEGER NOT NULL,
                        `uploadMaxDurationSec` INTEGER NOT NULL,
                        `uploadMaxSizeMb` INTEGER NOT NULL,
                        `uploadAllowedFormatsCsv` TEXT NOT NULL,
                        `uploadRequireOwnerApproval` INTEGER NOT NULL,
                        `uploadAllowGalleryPick` INTEGER NOT NULL,
                        `uploadAllowCoverImage` INTEGER NOT NULL,
                        `uploadRequireCloudStorage` INTEGER NOT NULL,
                        `fullScreenAdAfterShortsCount` INTEGER NOT NULL,
                        `fullScreenAdDefaultDurationSec` INTEGER NOT NULL,
                        `fullScreenAdSkipAfterSec` INTEGER NOT NULL,
                        `sameAdMaxRepeatPerSession` INTEGER NOT NULL,
                        `maxAdsPerUserPerDay` INTEGER NOT NULL,
                        `adShowStartHour` INTEGER NOT NULL,
                        `adShowEndHour` INTEGER NOT NULL,
                        `adAllowedCountriesCsv` TEXT NOT NULL,
                        `adAllowedChannelMode` TEXT NOT NULL,
                        `fmtFullScreenVideoAd` INTEGER NOT NULL,
                        `fmtSkippableAd` INTEGER NOT NULL,
                        `fmtNonSkippableAd` INTEGER NOT NULL,
                        `fmtSponsoredShorts` INTEGER NOT NULL,
                        `fmtOverlayAd` INTEGER NOT NULL,
                        `fmtBottomBannerAd` INTEGER NOT NULL,
                        `fmtProductAd` INTEGER NOT NULL,
                        `fmtInteractiveAd` INTEGER NOT NULL,
                        `fmtAppInstallAd` INTEGER NOT NULL,
                        `fmtBrandPromotionAd` INTEGER NOT NULL,
                        `updatedByOwnerId` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shorts_ad_library` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `advertiserName` TEXT NOT NULL,
                        `videoUri` TEXT NOT NULL,
                        `thumbnailUri` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `skipAfterSeconds` INTEGER NOT NULL,
                        `adFormatCode` TEXT NOT NULL,
                        `targetCountriesCsv` TEXT NOT NULL,
                        `targetChannelIdsCsv` TEXT NOT NULL,
                        `startDateMs` INTEGER NOT NULL,
                        `endDateMs` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `ownerApproved` INTEGER NOT NULL,
                        `isPaidAd` INTEGER NOT NULL,
                        `paymentVerified` INTEGER NOT NULL,
                        `copyrightVerified` INTEGER NOT NULL,
                        `policyVerified` INTEGER NOT NULL,
                        `ctaLabel` TEXT NOT NULL,
                        `ctaUrl` TEXT NOT NULL,
                        `impressionsCount` INTEGER NOT NULL,
                        `skipsCount` INTEGER NOT NULL,
                        `clicksCount` INTEGER NOT NULL,
                        `completedViewsCount` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shorts_channel_ad_assignments` (
                        `id` TEXT NOT NULL,
                        `adId` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `channelNameSnapshot` TEXT NOT NULL,
                        `channelCategorySnapshot` TEXT NOT NULL,
                        `channelCountrySnapshot` TEXT NOT NULL,
                        `placementFormatCode` TEXT NOT NULL,
                        `frequencyAfterShorts` INTEGER NOT NULL,
                        `maxDailyShows` INTEGER NOT NULL,
                        `startDateMs` INTEGER NOT NULL,
                        `endDateMs` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `assignedByOwnerId` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shorts_effect_items` (
                        `id` TEXT NOT NULL,
                        `nameEn` TEXT NOT NULL,
                        `nameBn` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `previewCode` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `aiCompatibilityChecked` INTEGER NOT NULL,
                        `aiCompatibilityNote` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shorts_ai_recommendations` (
                        `id` TEXT NOT NULL,
                        `adId` TEXT NOT NULL,
                        `adName` TEXT NOT NULL,
                        `targetChannelId` TEXT NOT NULL,
                        `targetChannelName` TEXT NOT NULL,
                        `recommendedCountry` TEXT NOT NULL,
                        `recommendedFrequency` INTEGER NOT NULL,
                        `recommendationType` TEXT NOT NULL,
                        `titleBn` TEXT NOT NULL,
                        `titleEn` TEXT NOT NULL,
                        `rationaleBn` TEXT NOT NULL,
                        `rationaleEn` TEXT NOT NULL,
                        `suggestedActionPayload` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `ownerEditedNote` TEXT NOT NULL,
                        `reviewedByOwnerId` TEXT NOT NULL,
                        `reviewedAtMs` INTEGER,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shorts_management_audit_logs` (
                        `id` TEXT NOT NULL,
                        `actorUserId` TEXT NOT NULL,
                        `actorRole` TEXT NOT NULL,
                        `sectionKey` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `summaryBn` TEXT NOT NULL,
                        `summaryEn` TEXT NOT NULL,
                        `previousValue` TEXT NOT NULL,
                        `newValue` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_26_27 = object : androidx.room.migration.Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE platform_config ADD COLUMN singleLiveEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN multiGuestLiveEnabled INTEGER NOT NULL DEFAULT 1")

                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN liveMode TEXT NOT NULL DEFAULT 'SINGLE'")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN maxParticipants INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN hostUserId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN participantChannelIdsCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN sfuRoomToken TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN screenSharingParticipantId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN recordingEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN recordingStatus TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN resolutionLabel TEXT NOT NULL DEFAULT '720p HD'")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN bitrateKbps INTEGER NOT NULL DEFAULT 2500")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_participants` (
                        `id` TEXT NOT NULL,
                        `broadcastId` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `channelAvatar` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `isMicOn` INTEGER NOT NULL,
                        `isCameraOn` INTEGER NOT NULL,
                        `isScreenSharing` INTEGER NOT NULL,
                        `connectionStatus` TEXT NOT NULL,
                        `streamQualityLayer` TEXT NOT NULL,
                        `joinedAtMs` INTEGER NOT NULL,
                        `lastHeartbeatMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_invitations` (
                        `id` TEXT NOT NULL,
                        `broadcastId` TEXT NOT NULL,
                        `hostChannelId` TEXT NOT NULL,
                        `hostChannelName` TEXT NOT NULL,
                        `invitedChannelId` TEXT NOT NULL,
                        `invitedChannelOwnerUserId` TEXT NOT NULL,
                        `invitedChannelName` TEXT NOT NULL,
                        `invitedChannelAvatar` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `respondedAtMs` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_channel_distributions` (
                        `id` TEXT NOT NULL,
                        `broadcastId` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `isHost` INTEGER NOT NULL,
                        `addedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_signaling_events` (
                        `id` TEXT NOT NULL,
                        `broadcastId` TEXT NOT NULL,
                        `fromParticipantId` TEXT NOT NULL,
                        `toParticipantId` TEXT NOT NULL,
                        `signalType` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_27_28 = object : androidx.room.migration.Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeLiveFeedEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeLiveFeedFrequency INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeLiveFeedMaxCards INTEGER NOT NULL DEFAULT 5")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeLiveFeedPlacementMode TEXT NOT NULL DEFAULT 'INTERLEAVED'")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeLiveFeedApprovalRequired INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN isApprovedForHomeFeed INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_28_29 = object : androidx.room.migration.Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `country_animation_events` (
                        `id` TEXT NOT NULL,
                        `countryCode` TEXT NOT NULL,
                        `countryNameEn` TEXT NOT NULL,
                        `countryNameBn` TEXT NOT NULL,
                        `eventName` TEXT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `startAtMs` INTEGER NOT NULL,
                        `endAtMs` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `allowOtherCountries` INTEGER NOT NULL,
                        `cloudStorageUrl` TEXT NOT NULL,
                        `createdByOwnerId` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `channel_logo_history` (
                        `id` TEXT NOT NULL,
                        `logoUri` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `cloudStorageUrl` TEXT NOT NULL,
                        `updatedByOwnerId` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_29_30 = object : androidx.room.migration.Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE channels ADD COLUMN lastOwnerActivityAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE channels SET lastOwnerActivityAtMs = createdAt WHERE lastOwnerActivityAtMs = 0")
                db.execSQL("ALTER TABLE channels ADD COLUMN lastOwnerActivityType TEXT NOT NULL DEFAULT 'CHANNEL_ACTIVE'")
                db.execSQL("ALTER TABLE channels ADD COLUMN inactivityTier TEXT NOT NULL DEFAULT 'ACTIVE'")
                db.execSQL("ALTER TABLE channels ADD COLUMN isChannelInactiveSuspended INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channels ADD COLUMN recoveryGraceEndsAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channels ADD COLUMN lastNotifiedTier TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channels ADD COLUMN lastNotifiedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channels ADD COLUMN backupVerifiedBeforeDelete INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channels ADD COLUMN financialSettledBeforeDelete INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channels ADD COLUMN deletionNoticeSentAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channels ADD COLUMN permanentlyDeletedAtMs INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE videos ADD COLUMN isPopularProtected INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `inactive_channel_policies` (
                        `id` INTEGER NOT NULL,
                        `tier1MinDays` INTEGER NOT NULL,
                        `tier2MinDays` INTEGER NOT NULL,
                        `tier3MinDays` INTEGER NOT NULL,
                        `tier4MinDays` INTEGER NOT NULL,
                        `recoveryGraceDays` INTEGER NOT NULL,
                        `popularVideoMinViews` INTEGER NOT NULL,
                        `popularVideoMinWatchHours` INTEGER NOT NULL,
                        `popularVideoRecentDaysWindow` INTEGER NOT NULL,
                        `popularVideoMinRecentViews` INTEGER NOT NULL,
                        `preservePopularVideosOnChannelClose` INTEGER NOT NULL,
                        `autoDailyScanEnabled` INTEGER NOT NULL,
                        `autoSendNotificationsEnabled` INTEGER NOT NULL,
                        `autoEmailEnabled` INTEGER NOT NULL,
                        `activeServerProvider` TEXT NOT NULL,
                        `serverEndpointUrl` TEXT NOT NULL,
                        `serverAutoRetryEnabled` INTEGER NOT NULL,
                        `lastScanAtMs` INTEGER NOT NULL,
                        `lastScanStatus` TEXT NOT NULL,
                        `lastScanErrorMessage` TEXT NOT NULL,
                        `totalJobsSucceeded` INTEGER NOT NULL,
                        `totalJobsFailed` INTEGER NOT NULL,
                        `totalChannelsDeleted` INTEGER NOT NULL,
                        `totalStorageFreedMb` REAL NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `inactive_channel_message_logs` (
                        `id` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `ownerName` TEXT NOT NULL,
                        `ownerEmail` TEXT NOT NULL,
                        `tierCode` TEXT NOT NULL,
                        `messageType` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `sentViaAppNotification` INTEGER NOT NULL,
                        `sentViaEmail` INTEGER NOT NULL,
                        `deliveryStatus` TEXT NOT NULL,
                        `failureReason` TEXT NOT NULL,
                        `isAutomated` INTEGER NOT NULL,
                        `sentByOwnerId` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `deliveredAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `inactive_channel_job_queue` (
                        `id` TEXT NOT NULL,
                        `jobType` TEXT NOT NULL,
                        `targetChannelId` TEXT NOT NULL,
                        `tierCode` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `attemptCount` INTEGER NOT NULL,
                        `lastError` TEXT NOT NULL,
                        `serverProvider` TEXT NOT NULL,
                        `scheduledAtMs` INTEGER NOT NULL,
                        `completedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `deleted_channel_audits` (
                        `id` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `ownerName` TEXT NOT NULL,
                        `deletedVideoCount` INTEGER NOT NULL,
                        `preservedPopularVideoCount` INTEGER NOT NULL,
                        `freedStorageMb` REAL NOT NULL,
                        `backupSnapshotJson` TEXT NOT NULL,
                        `approvedByOwnerId` TEXT NOT NULL,
                        `deletedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_30_31 = object : androidx.room.migration.Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `studio_inbox_messages` (
                        `id` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `recipientOwnerUserId` TEXT NOT NULL,
                        `recipientChannelId` TEXT NOT NULL,
                        `recipientChannelName` TEXT NOT NULL,
                        `recipientEmail` TEXT NOT NULL,
                        `senderUserId` TEXT NOT NULL,
                        `senderNameBn` TEXT NOT NULL,
                        `senderNameEn` TEXT NOT NULL,
                        `senderVerified` INTEGER NOT NULL,
                        `categoryBucket` TEXT NOT NULL,
                        `messageType` TEXT NOT NULL,
                        `titleBn` TEXT NOT NULL,
                        `titleEn` TEXT NOT NULL,
                        `summaryBn` TEXT NOT NULL,
                        `summaryEn` TEXT NOT NULL,
                        `bodyBn` TEXT NOT NULL,
                        `bodyEn` TEXT NOT NULL,
                        `problemNameBn` TEXT NOT NULL,
                        `problemNameEn` TEXT NOT NULL,
                        `problemDetailsBn` TEXT NOT NULL,
                        `problemDetailsEn` TEXT NOT NULL,
                        `probableCauseBn` TEXT NOT NULL,
                        `probableCauseEn` TEXT NOT NULL,
                        `solutionStepsBn` TEXT NOT NULL,
                        `solutionStepsEn` TEXT NOT NULL,
                        `resolutionDeadlineBn` TEXT NOT NULL,
                        `resolutionDeadlineEn` TEXT NOT NULL,
                        `consequenceIfUnresolvedBn` TEXT NOT NULL,
                        `consequenceIfUnresolvedEn` TEXT NOT NULL,
                        `fixActionTarget` TEXT NOT NULL,
                        `fixTargetEntityId` TEXT NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        `readAtMs` INTEGER NOT NULL,
                        `isImportant` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `isLockedFromDeletion` INTEGER NOT NULL,
                        `isAutomated` INTEGER NOT NULL,
                        `deliveryStatus` TEXT NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `failureReason` TEXT NOT NULL,
                        `retentionDays` INTEGER NOT NULL,
                        `expiresAtMs` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_studio_inbox_owner_created` ON `studio_inbox_messages` (`recipientOwnerUserId`, `createdAtMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_studio_inbox_idemp` ON `studio_inbox_messages` (`idempotencyKey`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `studio_inbox_config` (
                        `id` INTEGER NOT NULL,
                        `defaultRetentionDays` INTEGER NOT NULL,
                        `autoDeleteExpiredEnabled` INTEGER NOT NULL,
                        `cloudSyncEnabled` INTEGER NOT NULL,
                        `pushAlertOnImportantEnabled` INTEGER NOT NULL,
                        `updatedByOwnerId` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `studio_inbox_owner_states` (
                        `ownerUserId` TEXT NOT NULL,
                        `lastViewedAtMs` INTEGER NOT NULL,
                        `lastSyncedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`ownerUserId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_31_32 = object : androidx.room.migration.Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN thumbnailUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN description TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN hashtags TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN chatEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN voiceInputEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN autoUploadEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_broadcasts ADD COLUMN localRecordingUri TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE live_chat ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE live_chat ADD COLUMN reportedCount INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_governance_config` (
                        `id` INTEGER NOT NULL,
                        `liveStreamingEnabled` INTEGER NOT NULL,
                        `multiGuestLiveEnabled` INTEGER NOT NULL,
                        `requireExplicitChannelLiveApproval` INTEGER NOT NULL,
                        `maxGuestsLimit` INTEGER NOT NULL,
                        `docImageVideoSharingEnabled` INTEGER NOT NULL,
                        `docEditingPermissionEnabled` INTEGER NOT NULL,
                        `micControlEnabled` INTEGER NOT NULL,
                        `voiceInputEnabled` INTEGER NOT NULL,
                        `defaultVoiceLanguageCode` TEXT NOT NULL,
                        `liveChatEnabled` INTEGER NOT NULL,
                        `liveChatModerationEnabled` INTEGER NOT NULL,
                        `liveRecordingEnabled` INTEGER NOT NULL,
                        `autoUploadAfterLiveEnabled` INTEGER NOT NULL,
                        `channelPublishingPermissionEnabled` INTEGER NOT NULL,
                        `adminPermissionControlEnabled` INTEGER NOT NULL,
                        `moderatorPermissionControlEnabled` INTEGER NOT NULL,
                        `updatedByOwnerId` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `channel_live_permissions` (
                        `channelId` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `approvedByOwnerId` TEXT NOT NULL,
                        `reasonNote` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`channelId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `channel_live_permission_audits` (
                        `id` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `previousStatus` TEXT NOT NULL,
                        `newStatus` TEXT NOT NULL,
                        `actorUserId` TEXT NOT NULL,
                        `actorRole` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_role_assignments` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `userName` TEXT NOT NULL,
                        `broadcastId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `grantedPermissionsCsv` TEXT NOT NULL,
                        `grantedByOwnerId` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_pre_settings` (
                        `channelId` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `thumbnailUri` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `hashtags` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `cameraTested` INTEGER NOT NULL,
                        `micTested` INTEGER NOT NULL,
                        `voiceLanguageCode` TEXT NOT NULL,
                        `maxParticipants` INTEGER NOT NULL,
                        `selectedGuestChannelIdsCsv` TEXT NOT NULL,
                        `liveChatEnabled` INTEGER NOT NULL,
                        `viewerCommentsAllowed` INTEGER NOT NULL,
                        `autoPublishAfterLive` INTEGER NOT NULL,
                        `jointPublishConsentedChannelIdsCsv` TEXT NOT NULL,
                        `resolutionLabel` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`channelId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_shared_media` (
                        `broadcastId` TEXT NOT NULL,
                        `presenterParticipantId` TEXT NOT NULL,
                        `presenterUserId` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `fileUri` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `currentPage` INTEGER NOT NULL,
                        `totalPages` INTEGER NOT NULL,
                        `zoomScale` REAL NOT NULL,
                        `isPlaying` INTEGER NOT NULL,
                        `playbackPositionMs` INTEGER NOT NULL,
                        `editableParticipantIdsCsv` TEXT NOT NULL,
                        `annotationsJson` TEXT NOT NULL,
                        `redoStackJson` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`broadcastId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_chat_moderation` (
                        `id` TEXT NOT NULL,
                        `broadcastId` TEXT NOT NULL,
                        `blockedUserId` TEXT NOT NULL,
                        `blockedUserName` TEXT NOT NULL,
                        `blockedByUserId` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_recording_publish_jobs` (
                        `id` TEXT NOT NULL,
                        `broadcastId` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `hashtags` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `thumbnailUri` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `localRecordingUri` TEXT NOT NULL,
                        `cloudVideoUrl` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        `errorMessage` TEXT NOT NULL,
                        `publishedVideoId` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_joint_publish_consents` (
                        `id` TEXT NOT NULL,
                        `broadcastId` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `consentStatus` TEXT NOT NULL,
                        `publishedVideoId` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_32_33 = object : androidx.room.migration.Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE country_animation_events ADD COLUMN eventLogoUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE country_animation_events ADD COLUMN eventLogoCloudUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `brand_animation_snapshots` (
                        `id` TEXT NOT NULL,
                        `actionLabel` TEXT NOT NULL,
                        `openingAnimationEnabled` INTEGER NOT NULL,
                        `adminPanelAnimationEnabled` INTEGER NOT NULL,
                        `notificationAnimationEnabled` INTEGER NOT NULL,
                        `otherUiAnimationEnabled` INTEGER NOT NULL,
                        `useDefaultAnimation` INTEGER NOT NULL,
                        `selectedAnimationKey` TEXT NOT NULL,
                        `animationDurationMs` INTEGER NOT NULL,
                        `customAnimationsCsv` TEXT NOT NULL,
                        `customUploadedAnimationUri` TEXT NOT NULL,
                        `customUploadedAnimationType` TEXT NOT NULL,
                        `activeCustomLogoUri` TEXT NOT NULL,
                        `previousCustomLogoUri` TEXT NOT NULL,
                        `animTargetAppOpening` INTEGER NOT NULL,
                        `animTargetHomeHeaderLogo` INTEGER NOT NULL,
                        `animTargetNotification` INTEGER NOT NULL,
                        `animTargetOwnerPanel` INTEGER NOT NULL,
                        `logoTargetHomeHeader` INTEGER NOT NULL,
                        `logoTargetOpeningAnimation` INTEGER NOT NULL,
                        `logoTargetOwnerPanel` INTEGER NOT NULL,
                        `logoTargetStudioAndLive` INTEGER NOT NULL,
                        `createdByOwnerId` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_33_34 = object : androidx.room.migration.Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN documentSharingEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN imageSharingEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN videoSharingEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN voiceLanguageEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN cameraControlEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN uploadRetryEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN blockUserEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN reportControlEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN adultContentFilterEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN channelApprovalEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN guestInvitationEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN liveBannerEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN liveRecommendationEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN featureStatesJson TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN lastStatusCheckJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE live_governance_config ADD COLUMN lastStatusCheckedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_feature_change_logs` (
                        `id` TEXT NOT NULL,
                        `featureKey` TEXT NOT NULL,
                        `featureTitleBn` TEXT NOT NULL,
                        `featureTitleEn` TEXT NOT NULL,
                        `previousState` TEXT NOT NULL,
                        `newState` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `changedByOwnerId` TEXT NOT NULL,
                        `changedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_34_35 = object : androidx.room.migration.Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `monetization_config` (
                        `id` INTEGER NOT NULL,
                        `subscribersEnabled` INTEGER NOT NULL,
                        `requiredSubscribers` INTEGER NOT NULL,
                        `longWatchTimeEnabled` INTEGER NOT NULL,
                        `requiredLongWatchValue` INTEGER NOT NULL,
                        `longWatchUnit` TEXT NOT NULL,
                        `shortViewsEnabled` INTEGER NOT NULL,
                        `requiredShortViews` INTEGER NOT NULL,
                        `liveEligibilityEnabled` INTEGER NOT NULL,
                        `requiredLiveDurationValue` INTEGER NOT NULL,
                        `liveDurationUnit` TEXT NOT NULL,
                        `liveMinViewersEnabled` INTEGER NOT NULL,
                        `requiredLiveMinViewers` INTEGER NOT NULL,
                        `liveMinBroadcastsEnabled` INTEGER NOT NULL,
                        `requiredLiveMinBroadcasts` INTEGER NOT NULL,
                        `timeWindowEnabled` INTEGER NOT NULL,
                        `timeWindowValue` INTEGER NOT NULL,
                        `timeWindowUnit` TEXT NOT NULL,
                        `levelsEnabled` INTEGER NOT NULL,
                        `requireManualOwnerApproval` INTEGER NOT NULL,
                        `updatedByOwnerId` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `monetization_levels` (
                        `id` TEXT NOT NULL,
                        `nameBn` TEXT NOT NULL,
                        `nameEn` TEXT NOT NULL,
                        `benefitsBn` TEXT NOT NULL,
                        `benefitsEn` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `subscribersEnabled` INTEGER NOT NULL,
                        `requiredSubscribers` INTEGER NOT NULL,
                        `longWatchTimeEnabled` INTEGER NOT NULL,
                        `requiredLongWatchValue` INTEGER NOT NULL,
                        `longWatchUnit` TEXT NOT NULL,
                        `shortViewsEnabled` INTEGER NOT NULL,
                        `requiredShortViews` INTEGER NOT NULL,
                        `liveEligibilityEnabled` INTEGER NOT NULL,
                        `requiredLiveDurationValue` INTEGER NOT NULL,
                        `liveDurationUnit` TEXT NOT NULL,
                        `liveMinViewersEnabled` INTEGER NOT NULL,
                        `requiredLiveMinViewers` INTEGER NOT NULL,
                        `revenueSharePercent` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `monetization_applications` (
                        `id` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `appliedLevelId` TEXT NOT NULL,
                        `appliedLevelName` TEXT NOT NULL,
                        `subscribersSnapshot` INTEGER NOT NULL,
                        `longWatchMinutesSnapshot` REAL NOT NULL,
                        `shortValidViewsSnapshot` INTEGER NOT NULL,
                        `liveDurationMinutesSnapshot` REAL NOT NULL,
                        `liveMaxPeakViewersSnapshot` INTEGER NOT NULL,
                        `eligibilitySnapshotJson` TEXT NOT NULL,
                        `applicantNote` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `ownerReviewNote` TEXT NOT NULL,
                        `reviewedByOwnerId` TEXT NOT NULL,
                        `appliedAtMs` INTEGER NOT NULL,
                        `reviewedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `monetization_config` (
                        `id`, `subscribersEnabled`, `requiredSubscribers`, `longWatchTimeEnabled`,
                        `requiredLongWatchValue`, `longWatchUnit`, `shortViewsEnabled`, `requiredShortViews`,
                        `liveEligibilityEnabled`, `requiredLiveDurationValue`, `liveDurationUnit`,
                        `liveMinViewersEnabled`, `requiredLiveMinViewers`, `liveMinBroadcastsEnabled`,
                        `requiredLiveMinBroadcasts`, `timeWindowEnabled`, `timeWindowValue`, `timeWindowUnit`,
                        `levelsEnabled`, `requireManualOwnerApproval`, `updatedByOwnerId`, `updatedAtMs`
                    ) VALUES (
                        1, 1, 10000, 1, 800, 'HOURS', 1, 5000000, 1, 30, 'MINUTES',
                        0, 5, 0, 1, 1, 12, 'MONTHS', 1, 1, '', $now
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_35_36 = object : androidx.room.migration.Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeFeedArrangementEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeFeedShortsCount INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeFeedLongsCount INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE platform_config ADD COLUMN homeFeedRepeatEnabled INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_36_37 = object : androidx.room.migration.Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE channels ADD COLUMN bannerScale REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE channels ADD COLUMN bannerOffsetX REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE channels ADD COLUMN bannerOffsetY REAL NOT NULL DEFAULT 0.0")

                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN dateOfBirth TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN nationality TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN gender TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN mobileNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN emailAddress TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN alternatePhone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN contactVerifiedStatus TEXT NOT NULL DEFAULT 'MOBILE_PROVIDED'")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN documentType TEXT NOT NULL DEFAULT 'NID'")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN passportOrAltIdNumber TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN passportOrAltIdImageUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN documentExpiryDate TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN liveFaceVerified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN liveFaceNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN faceMatchVerified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN faceMatchScorePercent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN countryCode TEXT NOT NULL DEFAULT 'BD'")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN divisionOrState TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN districtOrCity TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN thanaOrLocalArea TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN postOffice TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN postalCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN villageStreetAddress TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN consentSubmitOwnId INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN consentVerifyIdentity INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN consentSecureStorage INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN documentFingerprintHash TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN encryptedVaultRef TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN correctionRequested INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN correctionRequestNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN rejectionReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN verificationProgressPercent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN dataRetentionAccepted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE channel_verifications ADD COLUMN dataPurgedAtMs INTEGER NOT NULL DEFAULT 0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `channel_verification_controls` (
                        `id` INTEGER NOT NULL,
                        `personalIdentityEnabled` INTEGER NOT NULL,
                        `dateOfBirthEnabled` INTEGER NOT NULL,
                        `countrySelectionEnabled` INTEGER NOT NULL,
                        `nationalityEnabled` INTEGER NOT NULL,
                        `genderEnabled` INTEGER NOT NULL,
                        `mobileNumberEnabled` INTEGER NOT NULL,
                        `emailEnabled` INTEGER NOT NULL,
                        `nidNumberEnabled` INTEGER NOT NULL,
                        `idFrontPhotoEnabled` INTEGER NOT NULL,
                        `idBackPhotoEnabled` INTEGER NOT NULL,
                        `passportOrAltIdEnabled` INTEGER NOT NULL,
                        `documentExpiryEnabled` INTEGER NOT NULL,
                        `selfieEnabled` INTEGER NOT NULL,
                        `liveFaceCheckEnabled` INTEGER NOT NULL,
                        `faceMatchCheckEnabled` INTEGER NOT NULL,
                        `countryAddressEnabled` INTEGER NOT NULL,
                        `divisionStateEnabled` INTEGER NOT NULL,
                        `districtCityEnabled` INTEGER NOT NULL,
                        `thanaLocalAreaEnabled` INTEGER NOT NULL,
                        `postOfficeEnabled` INTEGER NOT NULL,
                        `postalCodeEnabled` INTEGER NOT NULL,
                        `villageFullAddressEnabled` INTEGER NOT NULL,
                        `alternateContactEnabled` INTEGER NOT NULL,
                        `identityConsentEnabled` INTEGER NOT NULL,
                        `dataStorageConsentEnabled` INTEGER NOT NULL,
                        `duplicateIdDetectionEnabled` INTEGER NOT NULL,
                        `infoCorrectionAppealEnabled` INTEGER NOT NULL,
                        `approvalAndRejectionEnabled` INTEGER NOT NULL,
                        `verifiedBadgeEnabled` INTEGER NOT NULL,
                        `updatedByOwnerId` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                val now = System.currentTimeMillis()
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `channel_verification_controls` (
                        `id`, `personalIdentityEnabled`, `dateOfBirthEnabled`, `countrySelectionEnabled`,
                        `nationalityEnabled`, `genderEnabled`, `mobileNumberEnabled`, `emailEnabled`,
                        `nidNumberEnabled`, `idFrontPhotoEnabled`, `idBackPhotoEnabled`, `passportOrAltIdEnabled`,
                        `documentExpiryEnabled`, `selfieEnabled`, `liveFaceCheckEnabled`, `faceMatchCheckEnabled`,
                        `countryAddressEnabled`, `divisionStateEnabled`, `districtCityEnabled`, `thanaLocalAreaEnabled`,
                        `postOfficeEnabled`, `postalCodeEnabled`, `villageFullAddressEnabled`, `alternateContactEnabled`,
                        `identityConsentEnabled`, `dataStorageConsentEnabled`, `duplicateIdDetectionEnabled`,
                        `infoCorrectionAppealEnabled`, `approvalAndRejectionEnabled`, `verifiedBadgeEnabled`,
                        `updatedByOwnerId`, `updatedAtMs`
                    ) VALUES (
                        1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, '', $now
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `geo_countries` (
                        `isoCode` TEXT NOT NULL,
                        `nameEn` TEXT NOT NULL,
                        `nameBn` TEXT NOT NULL,
                        `flagEmoji` TEXT NOT NULL,
                        `dialCode` TEXT NOT NULL,
                        `nationalityEn` TEXT NOT NULL,
                        `nationalityBn` TEXT NOT NULL,
                        `hasDivisions` INTEGER NOT NULL,
                        `hasDistricts` INTEGER NOT NULL,
                        `hasThana` INTEGER NOT NULL,
                        `hasPostOffice` INTEGER NOT NULL,
                        `hasPostalCode` INTEGER NOT NULL,
                        `divisionLabelBn` TEXT NOT NULL,
                        `divisionLabelEn` TEXT NOT NULL,
                        `districtLabelBn` TEXT NOT NULL,
                        `districtLabelEn` TEXT NOT NULL,
                        `thanaLabelBn` TEXT NOT NULL,
                        `thanaLabelEn` TEXT NOT NULL,
                        `postOfficeLabelBn` TEXT NOT NULL,
                        `postOfficeLabelEn` TEXT NOT NULL,
                        `postalCodeLabelBn` TEXT NOT NULL,
                        `postalCodeLabelEn` TEXT NOT NULL,
                        `hasNidSystem` INTEGER NOT NULL,
                        `acceptedDocTypesCsv` TEXT NOT NULL,
                        `idGuidanceBn` TEXT NOT NULL,
                        `idGuidanceEn` TEXT NOT NULL,
                        PRIMARY KEY(`isoCode`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `geo_admin_units` (
                        `id` TEXT NOT NULL,
                        `countryIso` TEXT NOT NULL,
                        `levelType` TEXT NOT NULL,
                        `parentId` TEXT NOT NULL,
                        `nameEn` TEXT NOT NULL,
                        `nameBn` TEXT NOT NULL,
                        `postalCode` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_37_38 = object : androidx.room.migration.Migration(37, 38) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN textOverlaySpec TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE videos ADD COLUMN cutSegmentSpec TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_38_39 = object : androidx.room.migration.Migration(38, 39) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN googleAccountId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE users ADD COLUMN emailVerified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE users ADD COLUMN emailVerifiedAtMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_39_40 = object : androidx.room.migration.Migration(39, 40) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `otp_challenges` (
                        `challengeId` TEXT NOT NULL,
                        `phoneNumber` TEXT NOT NULL,
                        `purpose` TEXT NOT NULL,
                        `codeHash` TEXT NOT NULL,
                        `expiresAtMs` INTEGER NOT NULL,
                        `resendAvailableAtMs` INTEGER NOT NULL,
                        `attemptCount` INTEGER NOT NULL,
                        `maxAttempts` INTEGER NOT NULL,
                        `isLocked` INTEGER NOT NULL,
                        `isVerified` INTEGER NOT NULL,
                        `verifiedAtMs` INTEGER NOT NULL,
                        `deliveryMode` TEXT NOT NULL,
                        `providerRefId` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`challengeId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_40_41 = object : androidx.room.migration.Migration(40, 41) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE otp_challenges ADD COLUMN channel TEXT NOT NULL DEFAULT 'SMS'")
                db.execSQL("ALTER TABLE otp_challenges ADD COLUMN countryIso TEXT NOT NULL DEFAULT 'BD'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `auth_governance_config` (
                        `id` INTEGER NOT NULL,
                        `smsEnabled` INTEGER NOT NULL,
                        `smsProviderName` TEXT NOT NULL,
                        `smsGatewayEndpoint` TEXT NOT NULL,
                        `smsSenderId` TEXT NOT NULL,
                        `otpLength` INTEGER NOT NULL,
                        `otpExpiryMinutes` INTEGER NOT NULL,
                        `resendCooldownSeconds` INTEGER NOT NULL,
                        `dailyOtpLimitPerNumber` INTEGER NOT NULL,
                        `smsUnitCostUsd` REAL NOT NULL,
                        `whatsappEnabled` INTEGER NOT NULL,
                        `whatsappProviderName` TEXT NOT NULL,
                        `whatsappBusinessEndpoint` TEXT NOT NULL,
                        `whatsappTemplateName` TEXT NOT NULL,
                        `whatsappTemplateBody` TEXT NOT NULL,
                        `whatsappSupportedCountriesCsv` TEXT NOT NULL,
                        `whatsappUnitCostUsd` REAL NOT NULL,
                        `voiceCallEnabled` INTEGER NOT NULL,
                        `callProviderName` TEXT NOT NULL,
                        `callGatewayEndpoint` TEXT NOT NULL,
                        `voiceCodeScriptTemplate` TEXT NOT NULL,
                        `callSupportedCountriesCsv` TEXT NOT NULL,
                        `callCooldownSeconds` INTEGER NOT NULL,
                        `callUnitCostUsd` REAL NOT NULL,
                        `emailOtpEnabled` INTEGER NOT NULL,
                        `emailProviderName` TEXT NOT NULL,
                        `emailGatewayEndpoint` TEXT NOT NULL,
                        `emailSubjectTemplate` TEXT NOT NULL,
                        `emailBodyTemplate` TEXT NOT NULL,
                        `emailOtpExpiryMinutes` INTEGER NOT NULL,
                        `emailSupportedCountriesCsv` TEXT NOT NULL,
                        `emailUnitCostUsd` REAL NOT NULL,
                        `requireOtpOnNewDeviceSignIn` INTEGER NOT NULL,
                        `suspiciousAttemptThreshold` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `auth_country_rules` (
                        `countryIso` TEXT NOT NULL,
                        `smsEnabled` INTEGER NOT NULL,
                        `whatsappEnabled` INTEGER NOT NULL,
                        `callEnabled` INTEGER NOT NULL,
                        `emailEnabled` INTEGER NOT NULL,
                        `primaryChannel` TEXT NOT NULL,
                        `fallbackOrderCsv` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`countryIso`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `auth_otp_delivery_logs` (
                        `logId` TEXT NOT NULL,
                        `countryIso` TEXT NOT NULL,
                        `phoneOrTargetMasked` TEXT NOT NULL,
                        `channel` TEXT NOT NULL,
                        `purpose` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `unitCostUsd` REAL NOT NULL,
                        `providerName` TEXT NOT NULL,
                        `providerRefId` TEXT NOT NULL,
                        `errorDetail` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`logId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trusted_auth_devices` (
                        `trustKey` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deviceLabel` TEXT NOT NULL,
                        `isTrusted` INTEGER NOT NULL,
                        `failedPinAttempts` INTEGER NOT NULL,
                        `lastSignedInAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`trustKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_41_42 = object : androidx.room.migration.Migration(41, 42) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `device_sessions` (
                        `sessionId` TEXT NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deviceType` TEXT NOT NULL,
                        `deviceModel` TEXT NOT NULL,
                        `osVersion` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `userName` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `lastSignInAtMs` INTEGER NOT NULL,
                        `lastActiveAtMs` INTEGER NOT NULL,
                        `isSessionActive` INTEGER NOT NULL,
                        `endedByOwnerAtMs` INTEGER NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`sessionId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `immutable_account_channel_baselines` (
                        `baselineId` TEXT NOT NULL,
                        `recordType` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `fullName` TEXT NOT NULL,
                        `authProvider` TEXT NOT NULL,
                        `countryDialCode` TEXT NOT NULL,
                        `mobileNumber` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `googleAccountId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `channelHandle` TEXT NOT NULL,
                        `countryName` TEXT NOT NULL,
                        `divisionOrState` TEXT NOT NULL,
                        `cityOrDistrict` TEXT NOT NULL,
                        `thanaOrArea` TEXT NOT NULL,
                        `villageOrStreet` TEXT NOT NULL,
                        `fullAddress` TEXT NOT NULL,
                        `verificationDocType` TEXT NOT NULL,
                        `capturedAtMs` INTEGER NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        PRIMARY KEY(`baselineId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `record_change_history` (
                        `changeId` TEXT NOT NULL,
                        `recordType` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `fieldName` TEXT NOT NULL,
                        `oldValue` TEXT NOT NULL,
                        `newValue` TEXT NOT NULL,
                        `changedByUserId` TEXT NOT NULL,
                        `changedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`changeId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `owner_activity_events` (
                        `eventId` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `userName` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `channelName` TEXT NOT NULL,
                        `deviceId` TEXT NOT NULL,
                        `deviceLabel` TEXT NOT NULL,
                        `countryName` TEXT NOT NULL,
                        `titleBn` TEXT NOT NULL,
                        `titleEn` TEXT NOT NULL,
                        `detailsBn` TEXT NOT NULL,
                        `detailsEn` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        PRIMARY KEY(`eventId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_activity_reports` (
                        `reportId` TEXT NOT NULL,
                        `rangeCode` TEXT NOT NULL,
                        `formatCode` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL,
                        `pdfFilePath` TEXT NOT NULL,
                        `csvFilePath` TEXT NOT NULL,
                        `totalAccountsSnapshot` Int NOT NULL DEFAULT 0,
                        `activeAccountsSnapshot` INTEGER NOT NULL,
                        `totalChannelsSnapshot` INTEGER NOT NULL,
                        `verifiedChannelsSnapshot` INTEGER NOT NULL,
                        `activeDevicesSnapshot` INTEGER NOT NULL,
                        `newRegistrationsSnapshot` INTEGER NOT NULL,
                        `newChannelsSnapshot` INTEGER NOT NULL,
                        `totalSignInsSnapshot` INTEGER NOT NULL,
                        `summaryTextBn` TEXT NOT NULL,
                        `summaryTextEn` TEXT NOT NULL,
                        `generatedByOwnerId` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`reportId`)
                    )
                    """.trimIndent().replace("`totalAccountsSnapshot` Int NOT NULL DEFAULT 0", "`totalAccountsSnapshot` INTEGER NOT NULL")
                )
            }
        }

        val MIGRATION_42_43 = object : androidx.room.migration.Migration(42, 43) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN smsGatewayVerified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN smsGatewayVerifiedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN whatsappGatewayVerified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN whatsappGatewayVerifiedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN callGatewayVerified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN callGatewayVerifiedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN emailGatewayVerified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN emailGatewayVerifiedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN mobileRegistrationEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN googleRegistrationEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN internationalCountryCodeEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN fiveDigitOtpRequired INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN pinSecurityRequired INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN pinRecoveryEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN mobilePinLoginEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN googleLoginEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN duplicatePreventionRequired INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE auth_governance_config ADD COLUMN registrationReportsLogsEnabled INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_43_44 = object : androidx.room.migration.Migration(43, 44) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementHomeOtherEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementLiveStreamEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementSidebarEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE ad_platform_config ADD COLUMN placementDeviceScope TEXT NOT NULL DEFAULT 'ALL_DEVICES'")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN targetVideoId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE ad_campaigns ADD COLUMN descriptionNote TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ad_publishers` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `publisherType` TEXT NOT NULL,
                        `contactName` TEXT NOT NULL,
                        `contactEmail` TEXT NOT NULL,
                        `contactPhone` TEXT NOT NULL,
                        `countryCode` TEXT NOT NULL,
                        `networkOrGatewayId` TEXT NOT NULL,
                        `apiEndpointOrAccount` TEXT NOT NULL,
                        `revenueSharePercent` REAL NOT NULL,
                        `notes` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        suspend fun ensureDefaultAdPublishersData(dao: TuboxDao) {
            if (dao.getAllAdPublishersSync().isEmpty()) {
                val now = System.currentTimeMillis()
                listOf(
                    AdPublisherEntity(
                        id = "pub_google_ads",
                        name = "Google Ads",
                        publisherType = "GOOGLE_ADS",
                        contactName = "Google Ad Manager",
                        countryCode = "GLOBAL",
                        networkOrGatewayId = "GAM-YOUDVD-01",
                        revenueSharePercent = 68.0,
                        status = "ACTIVE",
                        createdAt = now - 4000L,
                        updatedAt = now - 4000L
                    ),
                    AdPublisherEntity(
                        id = "pub_facebook_ads",
                        name = "Facebook Ads",
                        publisherType = "FACEBOOK_ADS",
                        contactName = "Meta Audience Network",
                        countryCode = "GLOBAL",
                        networkOrGatewayId = "META-YOUDVD-02",
                        revenueSharePercent = 70.0,
                        status = "ACTIVE",
                        createdAt = now - 3000L,
                        updatedAt = now - 3000L
                    ),
                    AdPublisherEntity(
                        id = "pub_youtube_ads",
                        name = "YouTube Ads",
                        publisherType = "YOUTUBE_ADS",
                        contactName = "YouTube Partner Network",
                        countryCode = "GLOBAL",
                        networkOrGatewayId = "YT-YOUDVD-03",
                        revenueSharePercent = 65.0,
                        status = "ACTIVE",
                        createdAt = now - 2000L,
                        updatedAt = now - 2000L
                    ),
                    AdPublisherEntity(
                        id = "pub_local_ads",
                        name = "Local Ads",
                        publisherType = "LOCAL_ADS",
                        contactName = "YOU DVD Direct Network",
                        countryCode = "BD",
                        networkOrGatewayId = "YOUDVD-LOCAL-04",
                        revenueSharePercent = 100.0,
                        status = "ACTIVE",
                        createdAt = now - 1000L,
                        updatedAt = now - 1000L
                    )
                ).forEach { dao.upsertAdPublisher(it) }
            }
        }

        suspend fun ensureDefaultAuthGovernanceData(dao: TuboxDao) {
            if (dao.getAuthGovernanceConfigSync() == null) {
                dao.upsertAuthGovernanceConfig(AuthGovernanceConfigEntity(id = 1))
            }
            if (dao.getAllCountryAuthRulesSync().isEmpty()) {
                val now = System.currentTimeMillis()
                listOf("BD", "IN", "US", "GB", "SA", "AE", "MY", "PK", "ID", "SG").forEach { iso ->
                    dao.upsertCountryAuthRule(
                        CountryAuthRuleEntity(
                            countryIso = iso,
                            smsEnabled = true,
                            whatsappEnabled = false,
                            callEnabled = false,
                            emailEnabled = false,
                            primaryChannel = "SMS",
                            fallbackOrderCsv = "WHATSAPP,CALL,EMAIL",
                            updatedAtMs = now
                        )
                    )
                }
            }
        }

        suspend fun ensureDefaultVerificationControlsAndGeo(dao: TuboxDao) {
            if (dao.getVerificationControlsSync() == null) {
                dao.upsertVerificationControls(ChannelVerificationControlConfigEntity(id = 1))
            }
            if (dao.getAllGeoCountriesSync().isEmpty()) {
                dao.upsertGeoCountries(com.example.util.GeoAddressCatalog.toRoomCountryEntities())
            }
            if (dao.getGeoAdminUnitsCount() == 0) {
                dao.upsertGeoAdminUnits(com.example.util.GeoAddressCatalog.buildSeedAdminUnits())
            }
        }

        fun getInstance(context: Context): TuboxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): TuboxDatabase {
            return Room.databaseBuilder(
                context,
                TuboxDatabase::class.java,
                "tubox_platform.db"
            )
                .addMigrations(MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39, MIGRATION_39_40, MIGRATION_40_41, MIGRATION_41_42, MIGRATION_42_43, MIGRATION_43_44)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            val instance = getInstance(context)
                            seedInitialCatalog(instance.tuboxDao())
                            ensureDefaultTimeFeatureConfig(instance.timeManagementDao())
                            ensureDefaultSimpleVideoData(instance.tuboxDao())
                            ensureDefaultShortsManagementData(instance.tuboxDao())
                            ensureDefaultInactiveChannelPolicy(instance.tuboxDao())
                            ensureDefaultStudioInboxData(instance.tuboxDao())
                            ensureDefaultLiveGovernanceData(instance.tuboxDao())
                            ensureDefaultMonetizationData(instance.tuboxDao(), seedStarterLevels = true)
                            ensureDefaultVerificationControlsAndGeo(instance.tuboxDao())
                            ensureDefaultAuthGovernanceData(instance.tuboxDao())
                            ensureDefaultAdPublishersData(instance.tuboxDao())
                            ensureActivityBaselineBackfill(instance.tuboxDao())
                        }
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            val instance = getInstance(context)
                            val dao = instance.tuboxDao()
                            ensureDefaultAdPublishersData(dao)
                            val cfg = dao.getPlatformConfigSync()
                            if (cfg != null) {
                                var updated = cfg
                                var changed = false
                                if (updated.ownerPin == "2026" || updated.ownerPin.isBlank()) {
                                    updated = updated.copy(ownerPin = "dulal1525")
                                    changed = true
                                }
                                if (changed) {
                                    dao.upsertPlatformConfig(updated)
                                }
                            }
                            if (dao.getStudioGlobalConfigSync() == null) {
                                dao.upsertStudioGlobalConfig(StudioGlobalConfigEntity(id = 1))
                            }
                            if (dao.getSearchSystemConfigSync() == null) {
                                dao.upsertSearchSystemConfig(SearchSystemConfigEntity(id = 1))
                            }
                            if (dao.getPaymentSystemConfigSync() == null) {
                                dao.upsertPaymentSystemConfig(PaymentSystemConfigEntity(id = 1))
                            }
                            if (dao.getAdPlatformConfigSync() == null) {
                                dao.upsertAdPlatformConfig(AdPlatformConfigEntity(id = 1))
                            }
                            ensureDefaultAdsCenterCatalog(dao)
                            ensureDefaultTimeFeatureConfig(instance.timeManagementDao())
                            ensureDefaultSimpleVideoData(dao)
                            ensureDefaultShortsManagementData(dao)
                            ensureDefaultInactiveChannelPolicy(dao)
                            ensureDefaultStudioInboxData(dao)
                            ensureDefaultLiveGovernanceData(dao)
                            ensureDefaultMonetizationData(dao, seedStarterLevels = false)
                            ensureDefaultVerificationControlsAndGeo(dao)
                            ensureDefaultAuthGovernanceData(dao)
                            ensureActivityBaselineBackfill(dao)
                        }
                    }
                })
                .build()
        }

        suspend fun ensureActivityBaselineBackfill(dao: TuboxDao) {
            val users = dao.getAllUsersSync()
            val channels = dao.getAllChannelsSync()
            val verificationsByChannel = dao.getAllChannelVerificationsSync().associateBy { it.channelId }
            val baselinesToInsert = mutableListOf<ImmutableAccountChannelBaselineEntity>()
            val eventsToInsert = mutableListOf<OwnerActivityEventEntity>()

            users.forEach { u ->
                val dialCode = extractDialCodeForBaseline(u.phoneNumber)
                baselinesToInsert += ImmutableAccountChannelBaselineEntity(
                    baselineId = "acc_${u.id}",
                    recordType = "ACCOUNT",
                    userId = u.id,
                    fullName = u.displayName,
                    authProvider = u.authProvider,
                    countryDialCode = dialCode,
                    mobileNumber = u.phoneNumber,
                    email = u.email,
                    googleAccountId = u.googleAccountId,
                    capturedAtMs = u.createdAt,
                    sourceLabel = "BACKFILLED_ORIGINAL"
                )
                eventsToInsert += OwnerActivityEventEntity(
                    eventId = "evt_acc_created_${u.id}",
                    eventType = "ACCOUNT_CREATED",
                    userId = u.id,
                    userName = u.displayName,
                    titleBn = "নতুন অ্যাকাউন্ট নিবন্ধন: ${u.displayName}",
                    titleEn = "New Account Registered: ${u.displayName}",
                    detailsBn = "পদ্ধতি: ${u.authProvider} | আইডি: ${u.id}",
                    detailsEn = "Method: ${u.authProvider} | ID: ${u.id}",
                    timestampMs = u.createdAt
                )
            }

            val userMap = users.associateBy { it.id }
            channels.forEach { ch ->
                val ver = verificationsByChannel[ch.id]
                val owner = userMap[ch.ownerUserId]
                val country = ver?.countryName?.ifBlank { ch.location } ?: ch.location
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
                baselinesToInsert += ImmutableAccountChannelBaselineEntity(
                    baselineId = "ch_${ch.id}",
                    recordType = "CHANNEL",
                    userId = ch.ownerUserId,
                    channelId = ch.id,
                    fullName = ver?.ownerFullName?.ifBlank { owner?.displayName.orEmpty() } ?: owner?.displayName.orEmpty(),
                    countryDialCode = extractDialCodeForBaseline(owner?.phoneNumber.orEmpty().ifBlank { ch.phone }),
                    mobileNumber = ch.phone.ifBlank { owner?.phoneNumber.orEmpty() },
                    email = ch.email.ifBlank { owner?.email.orEmpty() },
                    channelName = ch.name,
                    channelHandle = ch.handle,
                    countryName = country,
                    divisionOrState = div,
                    cityOrDistrict = city,
                    thanaOrArea = thana,
                    villageOrStreet = village,
                    fullAddress = fullAddr,
                    verificationDocType = ver?.documentType.orEmpty(),
                    capturedAtMs = ch.createdAt,
                    sourceLabel = "BACKFILLED_ORIGINAL"
                )
                eventsToInsert += OwnerActivityEventEntity(
                    eventId = "evt_ch_created_${ch.id}",
                    eventType = "CHANNEL_CREATED",
                    userId = ch.ownerUserId,
                    userName = owner?.displayName.orEmpty(),
                    channelId = ch.id,
                    channelName = ch.name,
                    countryName = country,
                    titleBn = "নতুন চ্যানেল তৈরি: ${ch.name}",
                    titleEn = "New Channel Created: ${ch.name}",
                    detailsBn = "চ্যানেল আইডি: ${ch.id} | মালিক: ${owner?.displayName ?: ch.ownerUserId}",
                    detailsEn = "Channel ID: ${ch.id} | Owner: ${owner?.displayName ?: ch.ownerUserId}",
                    timestampMs = ch.createdAt
                )
            }

            if (baselinesToInsert.isNotEmpty()) {
                dao.insertImmutableBaselinesIfAbsent(baselinesToInsert)
            }
            if (eventsToInsert.isNotEmpty()) {
                dao.insertOwnerActivityEvents(eventsToInsert)
            }
        }

        private fun extractDialCodeForBaseline(phone: String): String {
            val clean = phone.trim()
            if (!clean.startsWith("+")) return ""
            val digitsAfterPlus = clean.drop(1).takeWhile { it.isDigit() }
            return when {
                digitsAfterPlus.startsWith("880") -> "+880"
                digitsAfterPlus.startsWith("966") -> "+966"
                digitsAfterPlus.startsWith("971") -> "+971"
                digitsAfterPlus.startsWith("91") -> "+91"
                digitsAfterPlus.startsWith("92") -> "+92"
                digitsAfterPlus.startsWith("60") -> "+60"
                digitsAfterPlus.startsWith("65") -> "+65"
                digitsAfterPlus.startsWith("44") -> "+44"
                digitsAfterPlus.startsWith("1") -> "+1"
                digitsAfterPlus.length >= 2 -> "+${digitsAfterPlus.take(3)}"
                else -> ""
            }
        }

        suspend fun ensureDefaultMonetizationData(dao: TuboxDao, seedStarterLevels: Boolean = true) {
            val existingCfg = dao.getMonetizationConfigSync()
            if (existingCfg == null) {
                val pCfg = dao.getPlatformConfigSync() ?: PlatformConfigEntity()
                dao.upsertMonetizationConfig(
                    MonetizationConfigEntity(
                        id = 1,
                        subscribersEnabled = true,
                        requiredSubscribers = pCfg.minSubscribersForMonetization.coerceAtLeast(0),
                        longWatchTimeEnabled = true,
                        requiredLongWatchValue = pCfg.minWatchHoursForMonetization.coerceAtLeast(0),
                        longWatchUnit = "HOURS",
                        shortViewsEnabled = true,
                        requiredShortViews = 500_000L,
                        liveEligibilityEnabled = true,
                        requiredLiveDurationValue = 30,
                        liveDurationUnit = "MINUTES",
                        liveMinViewersEnabled = false,
                        requiredLiveMinViewers = 5,
                        liveMinBroadcastsEnabled = false,
                        requiredLiveMinBroadcasts = 1,
                        timeWindowEnabled = true,
                        timeWindowValue = pCfg.measurementWindowMonths.coerceAtLeast(1),
                        timeWindowUnit = "MONTHS",
                        levelsEnabled = true,
                        requireManualOwnerApproval = true
                    )
                )
            }
            if (seedStarterLevels && dao.getAllMonetizationLevelsSync().isEmpty()) {
                val now = System.currentTimeMillis()
                dao.upsertMonetizationLevels(
                    listOf(
                        MonetizationLevelEntity(
                            id = "lvl_silver_partner",
                            nameBn = "লেভেল ১ • স্টার্টার পার্টনার",
                            nameEn = "Level 1 • Starter Partner",
                            benefitsBn = "ফ্যান মেম্বারশিপ, সুপার চ্যাট ও বেসিক বিজ্ঞাপন আয় (৪৫%)",
                            benefitsEn = "Fan memberships, Super Chat & Starter Ad Revenue (45%)",
                            sortOrder = 1,
                            isEnabled = true,
                            subscribersEnabled = true,
                            requiredSubscribers = 500,
                            longWatchTimeEnabled = true,
                            requiredLongWatchValue = 400,
                            longWatchUnit = "HOURS",
                            shortViewsEnabled = true,
                            requiredShortViews = 100_000L,
                            liveEligibilityEnabled = true,
                            requiredLiveDurationValue = 15,
                            liveDurationUnit = "MINUTES",
                            liveMinViewersEnabled = false,
                            requiredLiveMinViewers = 3,
                            revenueSharePercent = 45,
                            createdAtMs = now,
                            updatedAtMs = now
                        ),
                        MonetizationLevelEntity(
                            id = "lvl_gold_partner",
                            nameBn = "লেভেল ২ • প্রো পার্টনার",
                            nameEn = "Level 2 • Pro Partner",
                            benefitsBn = "পূর্ণ ভিডিও ও শর্টস বিজ্ঞাপন আয়, স্পনসর ড্যাশবোর্ড ও অগ্রাধিকার পেমেন্ট (৫৫%)",
                            benefitsEn = "Full Video & Shorts Ad Revenue, Brand Deals & Priority Payouts (55%)",
                            sortOrder = 2,
                            isEnabled = true,
                            subscribersEnabled = true,
                            requiredSubscribers = 1000,
                            longWatchTimeEnabled = true,
                            requiredLongWatchValue = 800,
                            longWatchUnit = "HOURS",
                            shortViewsEnabled = true,
                            requiredShortViews = 500_000L,
                            liveEligibilityEnabled = true,
                            requiredLiveDurationValue = 30,
                            liveDurationUnit = "MINUTES",
                            liveMinViewersEnabled = false,
                            requiredLiveMinViewers = 5,
                            revenueSharePercent = 55,
                            createdAtMs = now,
                            updatedAtMs = now
                        )
                    )
                )
            }
        }

        suspend fun ensureDefaultLiveGovernanceData(dao: TuboxDao) {
            if (dao.getLiveGovernanceConfigSync() == null) {
                dao.upsertLiveGovernanceConfig(LiveGovernanceConfigEntity(id = 1))
            }
            val existingPerms = dao.getAllChannelLivePermissionsSync().associateBy { it.channelId }
            val now = System.currentTimeMillis()
            dao.getAllChannelsSync().forEach { ch ->
                if (ch.id !in existingPerms && ch.isApproved && !ch.isChannelInactiveSuspended) {
                    dao.upsertChannelLivePermission(
                        ChannelLivePermissionEntity(
                            channelId = ch.id,
                            ownerUserId = ch.ownerUserId,
                            channelName = ch.name,
                            status = "APPROVED",
                            approvedByOwnerId = "owner_tubox_root",
                            reasonNote = "Default active channel live approval",
                            updatedAtMs = now
                        )
                    )
                }
            }
        }

        suspend fun ensureDefaultStudioInboxData(dao: TuboxDao) {
            if (dao.getStudioInboxConfigSync() == null) {
                dao.upsertStudioInboxConfig(StudioInboxConfigEntity(id = 1))
            }
            if (dao.getAllStudioInboxMessagesSync().isEmpty()) {
                val dhakaChannel = dao.getChannelById("ch_dhaka_cinema") ?: return
                val now = System.currentTimeMillis()
                val dayMs = 86_400_000L
                val seedMsgs = listOf(
                    StudioInboxMessageEntity(
                        id = "sinbox_seed_inactivity_1",
                        idempotencyKey = "seed_dhaka_inactivity",
                        recipientOwnerUserId = dhakaChannel.ownerUserId,
                        recipientChannelId = dhakaChannel.id,
                        recipientChannelName = dhakaChannel.name,
                        recipientEmail = dhakaChannel.email,
                        senderNameBn = "YOU DVD কর্তৃপক্ষ",
                        senderNameEn = "YOU DVD Authority",
                        senderVerified = true,
                        categoryBucket = "WARNING",
                        messageType = "INACTIVITY_WARNING",
                        titleBn = "চ্যানেলে নিষ্ক্রিয়তা সতর্কতা",
                        titleEn = "Channel Inactivity Warning",
                        summaryBn = "নিয়মিত অ্যাক্টিভ না থাকলে সতর্কতা",
                        summaryEn = "Activity notice for your channel",
                        bodyBn = "প্রিয় চ্যানেল মালিক,\nআপনার চ্যানেলটি ১২ মাস ধরে কোনো কার্যক্রম চালাচ্ছে না। তাই এটি এখন সতর্কতার তালিকায় রয়েছে।",
                        bodyEn = "Dear Channel Owner,\nYour channel has shown reduced activity. Please keep your channel active to avoid suspension.",
                        problemNameBn = "চ্যানেল নিষ্ক্রিয়তা সতর্কতা",
                        problemNameEn = "Channel Inactivity Warning",
                        problemDetailsBn = "নিয়মিত ভিডিও আপলোড ও কমেন্ট উত্তর না দিলে চ্যানেল সতর্কতার তালিকায় যুক্ত হয়।",
                        problemDetailsEn = "Extended absence from uploads or creator responses places the channel in warning review.",
                        probableCauseBn = "দীর্ঘদিন নতুন ভিডিও আপলোড বা Studio লগইন না করা।",
                        probableCauseEn = "No recent upload or Studio activity.",
                        solutionStepsBn = "নতুন ভিডিও আপলোড করুন\nচ্যানেল সেটিংস আপডেট করুন\nকমেন্টের উত্তর দিন\nনিয়মিত অ্যাক্টিভ থাকুন",
                        solutionStepsEn = "Upload a new video\nUpdate Channel Settings\nReply to viewer comments\nStay active regularly",
                        resolutionDeadlineBn = "আগামী ৩০ দিনের মধ্যে",
                        resolutionDeadlineEn = "Within 30 days",
                        consequenceIfUnresolvedBn = "যদি আগামী ৩০ দিনের মধ্যে আপনার চ্যানেলে কোন কার্যক্রম (ভিডিও আপলোড, সাড়া বা অন্য কোনো অ্যাক্টিভিটি) না দেখা যায়, তাহলে আপনার চ্যানেলটি সাময়িকভাবে বন্ধ করা হতে পারে।",
                        consequenceIfUnresolvedEn = "If no activity occurs within 30 days, your channel may be temporarily suspended.",
                        fixActionTarget = "CHANNEL_REACTIVATE",
                        fixTargetEntityId = dhakaChannel.id,
                        isRead = false,
                        isImportant = true,
                        isLockedFromDeletion = true,
                        createdAtMs = now - 3_600_000L,
                        updatedAtMs = now - 3_600_000L
                    ),
                    StudioInboxMessageEntity(
                        id = "sinbox_seed_update_2",
                        idempotencyKey = "seed_dhaka_feature_update",
                        recipientOwnerUserId = dhakaChannel.ownerUserId,
                        recipientChannelId = dhakaChannel.id,
                        recipientChannelName = dhakaChannel.name,
                        recipientEmail = dhakaChannel.email,
                        senderNameBn = "YOU DVD Studio",
                        senderNameEn = "YOU DVD Studio",
                        senderVerified = true,
                        categoryBucket = "INFO",
                        messageType = "FEATURE_UPDATE",
                        titleBn = "নতুন আপডেট: উন্নত ফিচার",
                        titleEn = "New Update: Enhanced Studio Features",
                        summaryBn = "উন্নত অ্যানালিটিক্স ও স্মার্ট ইনবক্স চালু হয়েছে",
                        summaryEn = "Upgraded analytics and Smart Inbox launched",
                        bodyBn = "প্রিয় চ্যানেল মালিক,\nYOU DVD Studio-তে নতুন উন্নত অ্যানালিটিক্স, স্মার্ট সমস্যা সমাধান গাইড ও দ্রুত আপলোড ফিচার যুক্ত হয়েছে।",
                        bodyEn = "Dear Channel Owner,\nNew enhanced analytics, Smart Problem Solving Inbox, and faster uploads are now live.",
                        problemNameBn = "নতুন ফিচার পরিচিতি",
                        problemNameEn = "New Studio Tools Available",
                        problemDetailsBn = "নতুন র‍্যাংকিং চার্ট ও দ্রুত আপলোড ওয়ার্কফ্লো ব্যবহার করে চ্যানেল গ্রোথ বাড়ান।",
                        problemDetailsEn = "Use ranking insights and upgraded upload workflow to grow your channel.",
                        probableCauseBn = "নতুন প্ল্যাটফর্ম আপডেট রিলিজ।",
                        probableCauseEn = "Platform upgrade rollout.",
                        solutionStepsBn = "ভিডিও আপলোড পেজ ভিজিট করুন\nঅ্যানালিটিক্সে দর্শক ধরে রাখার হার দেখুন",
                        solutionStepsEn = "Open Video Upload\nCheck audience retention in Analytics",
                        resolutionDeadlineBn = "যেকোনো সময়",
                        resolutionDeadlineEn = "Anytime",
                        fixActionTarget = "VIDEO_UPLOAD",
                        isRead = false,
                        createdAtMs = now - dayMs,
                        updatedAtMs = now - dayMs
                    ),
                    StudioInboxMessageEntity(
                        id = "sinbox_seed_bonus_3",
                        idempotencyKey = "seed_dhaka_important_bonus",
                        recipientOwnerUserId = dhakaChannel.ownerUserId,
                        recipientChannelId = dhakaChannel.id,
                        recipientChannelName = dhakaChannel.name,
                        recipientEmail = dhakaChannel.email,
                        senderNameBn = "YOU DVD কর্তৃপক্ষ",
                        senderNameEn = "YOU DVD Authority",
                        senderVerified = true,
                        categoryBucket = "IMPORTANT",
                        messageType = "IMPORTANT_ANNOUNCEMENT",
                        titleBn = "বিশেষ সুবিধা: প্রিমিয়াম বোনাস ও পেমেন্ট তথ্য",
                        titleEn = "Special Benefit: Premium Creator Bonus",
                        summaryBn = "পেমেন্ট অ্যাকাউন্ট যাচাই ও ক্রিয়েটর বোনাস প্রোগ্রাম",
                        summaryEn = "Verify payout account for creator bonus",
                        bodyBn = "প্রিয় চ্যানেল মালিক,\nআপনার চ্যানেলটি প্রিমিয়াম ক্রিয়েটর বোনাসের জন্য নির্বাচিত হয়েছে। মাসিক পেমেন্ট পেতে আপনার পেমেন্ট তথ্য যাচাই করুন।",
                        bodyEn = "Dear Channel Owner,\nYour channel is eligible for Creator Bonus payouts. Verify your payout account details.",
                        problemNameBn = "পেমেন্ট তথ্য যাচাইকরণ",
                        problemNameEn = "Payout Account Verification",
                        problemDetailsBn = "সক্রিয় bKash, Nagad বা ব্যাংক অ্যাকাউন্ট যাচাই করা না থাকলে বোনাস প্রক্রিয়া বিলম্বিত হতে পারে।",
                        problemDetailsEn = "Bonus settlement requires an approved payout account.",
                        probableCauseBn = "মাসিক পেআউট ভেরিফিকেশন পেন্ডিং।",
                        probableCauseEn = "Pending payout account confirmation.",
                        solutionStepsBn = "টুবক্স পেমেন্ট পেজ খুলুন\nব্যাংক বা মোবাইল ব্যাংকিং নম্বর যাচাই করুন",
                        solutionStepsEn = "Open TUBOX Payment\nVerify your MFS or Bank account",
                        resolutionDeadlineBn = "মাসের ১০ তারিখের আগে",
                        resolutionDeadlineEn = "Before the 10th of the month",
                        consequenceIfUnresolvedBn = "অ্যাকাউন্ট যাচাই না হলে পেমেন্ট পরবর্তী মাসে স্থানান্তরিত হবে।",
                        consequenceIfUnresolvedEn = "Unverified payouts roll over to the next billing cycle.",
                        fixActionTarget = "PAYMENT_DETAILS",
                        isRead = true,
                        readAtMs = now - dayMs,
                        isImportant = true,
                        isLockedFromDeletion = true,
                        createdAtMs = now - 2L * dayMs,
                        updatedAtMs = now - 2L * dayMs
                    )
                )
                dao.upsertStudioInboxMessages(seedMsgs)
            }
        }

        suspend fun ensureDefaultInactiveChannelPolicy(dao: TuboxDao) {
            if (dao.getInactiveChannelPolicySync() == null) {
                dao.upsertInactiveChannelPolicy(InactiveChannelPolicyEntity(id = 1))
            }
        }

        suspend fun ensureDefaultShortsManagementData(dao: TuboxDao) {
            if (dao.getShortsSystemConfigSync() == null) {
                dao.upsertShortsSystemConfig(ShortsSystemConfigEntity(id = 1))
            }
            if (dao.getAllShortsEffectItemsSync().isEmpty()) {
                val now = System.currentTimeMillis()
                dao.upsertShortsEffectItems(
                    listOf(
                        ShortsEffectItemEntity("eff_beauty_glow", "Beauty Glow", "বিউটি গ্লো", "BEAUTY", "BEAUTY_GLOW", true, true, "Compatible with CameraX & Portrait Retouch", now, now),
                        ShortsEffectItemEntity("eff_funny_dog", "Funny Dog", "ফানি ডগ", "FUNNY", "FUNNY_DOG", true, true, "Compatible with Face Landmark AR", now, now),
                        ShortsEffectItemEntity("eff_neon_effect", "Neon Effect", "নিয়ন ইফেক্ট", "FACE", "NEON_GLOW", true, true, "Compatible with Real-Time Edge Glow", now, now),
                        ShortsEffectItemEntity("eff_butterfly_ar", "Butterfly AR", "বাটারফ্লাই এআর", "AR", "BUTTERFLY_AR", true, true, "Compatible with CameraX 30/60fps", now, now),
                        ShortsEffectItemEntity("eff_galaxy_effect", "Galaxy Effect", "গ্যালাক্সি ইফেক্ট", "3D", "GALAXY_3D", true, true, "Compatible with 3D Particle Overlay", now, now),
                        ShortsEffectItemEntity("eff_fire_frame", "Fire Frame", "ফায়ার ফ্রেম", "3D", "FIRE_FRAME", true, true, "Compatible with Frame Shader", now, now),
                        ShortsEffectItemEntity("eff_heart_effect", "Heart Effect", "হার্ট ইফেক্ট", "BEAUTY", "HEART_SPARKLE", true, true, "Compatible with Particle Overlay", now, now),
                        ShortsEffectItemEntity("eff_snow_effect", "Snow Effect", "স্নো ইফেক্ট", "BACKGROUND", "SNOW_BG", true, true, "Compatible with Background Segmentation", now, now)
                    )
                )
            }
            val existingPerms = dao.getAiSettingPermissionsSync().associateBy { it.settingKey }
            val missingShortsPerms = com.example.ai.OwnerSettingRegistry.shortsAiControlPermissions.filter {
                it.settingKey !in existingPerms
            }
            if (missingShortsPerms.isNotEmpty()) {
                dao.upsertAiSettingPermissions(missingShortsPerms)
            }
        }

        suspend fun ensureDefaultSimpleVideoData(dao: TuboxDao) {
            if (dao.getSimpleVideoConfigSync() == null) {
                dao.upsertSimpleVideoConfig(SimpleVideoConfigEntity(id = 1))
            }
            if (dao.getAllVideoCategoriesSync().isEmpty()) {
                val cfgCsv = dao.getPlatformConfigSync()?.enabledCategoriesCsv
                    ?: PlatformConfigEntity().enabledCategoriesCsv
                val names = cfgCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    .ifEmpty { listOf("Movie & Drama", "Entertainment", "Music", "Tech", "Gaming", "Education", "News", "Sports", "Cooking", "Business", "Vlogs") }
                val now = System.currentTimeMillis()
                dao.upsertVideoCategories(
                    names.mapIndexed { idx, name ->
                        VideoCategoryEntity(
                            id = "cat_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}_${idx}",
                            name = name,
                            isActive = true,
                            sortOrder = idx,
                            createdAtMs = now,
                            updatedAtMs = now
                        )
                    }
                )
            }
        }

        suspend fun ensureDefaultTimeFeatureConfig(tmDao: TimeManagementDao) {
            if (tmDao.getOwnerFeatureConfigSync() == null) {
                tmDao.upsertOwnerFeatureConfig(OwnerTimeFeatureConfigEntity(id = 1))
            }
        }

        suspend fun ensureDefaultAdsCenterCatalog(dao: TuboxDao) {
            val existingTypes = dao.getAllAdTypeConfigsSync().associateBy { it.code }
            val default13 = com.example.model.StandardAdTypesCatalog.all13.map { spec ->
                AdTypeConfigEntity(
                    code = spec.code,
                    nameEn = spec.nameEn,
                    nameBn = spec.nameBn,
                    defaultDurationSec = spec.defaultDurationSec,
                    isSkippable = spec.isSkippable,
                    skipAfterSeconds = spec.skipAfterSeconds,
                    isEnabled = spec.code != "BANNER_AD" && spec.code != "VIDEO_MID_ROLL",
                    isCustom = false
                )
            } + listOf(
                AdTypeConfigEntity("SHORT_5S", "5-Second Ad", "৫ সেকেন্ডের বিজ্ঞাপন", 5, false, 5, true, false),
                AdTypeConfigEntity("STANDARD_15S", "15-Second Ad", "১৫ সেকেন্ডের বিজ্ঞাপন", 15, true, 5, true, false),
                AdTypeConfigEntity("EXTENDED_30S", "30-Second Ad", "৩০ সেকেন্ডের বিজ্ঞাপন", 30, true, 5, true, false),
                AdTypeConfigEntity("HOME_BANNER", "Homepage Banner Ad", "হোমপেজ ব্যানার বিজ্ঞাপন", 15, true, 5, true, false)
            )
            val missingTypes = default13.filter { it.code !in existingTypes }
            if (missingTypes.isNotEmpty()) {
                dao.upsertAdTypeConfigs(missingTypes)
            }

            // Ensure all 15 Advertising AI & Audience AI permissions + Shorts More Menu permissions exist without overwriting Owner choices
            val existingPerms = dao.getAiSettingPermissionsSync().associateBy { it.settingKey }
            val missingPerms = (
                com.example.ai.OwnerSettingRegistry.ownerAiDashboardPermissions +
                    com.example.ai.OwnerSettingRegistry.shortsMoreMenuPermissions
                ).filter {
                it.settingKey !in existingPerms
            }
            if (missingPerms.isNotEmpty()) {
                dao.upsertAiSettingPermissions(missingPerms)
            }

            if (dao.getAllAdPackagesSync().isEmpty()) {
                dao.upsertAdPackages(
                    listOf(
                        AdPackageEntity(
                            id = "pkg_quick_5s",
                            name = "Quick 5s Awareness",
                            nameBn = "দ্রুত ৫ সেকেন্ড প্যাকেজ",
                            adTypeCode = "SHORT_5S",
                            durationSeconds = 5,
                            isSkippable = false,
                            skipAfterSeconds = 5,
                            dailyMinutesLimit = 30,
                            campaignDays = 7,
                            targetImpressions = 10000L,
                            priceBdt = 1200.0,
                            extraChargePer1kBdt = 40.0,
                            terms = "5s Non-skippable pre-roll • 30 min/day • 10,000 Impressions target.",
                            isEnabled = true,
                            sortOrder = 1
                        ),
                        AdPackageEntity(
                            id = "pkg_std_15s_skip",
                            name = "Standard 15s Skippable",
                            nameBn = "স্ট্যান্ডার্ড ১৫ সেকেন্ড স্কিপেবল",
                            adTypeCode = "SKIPPABLE_VIDEO",
                            durationSeconds = 15,
                            isSkippable = true,
                            skipAfterSeconds = 5,
                            dailyMinutesLimit = 60,
                            campaignDays = 7,
                            targetImpressions = 25000L,
                            priceBdt = 2500.0,
                            extraChargePer1kBdt = 50.0,
                            terms = "Skippable after 5s • 60 min/day • 25,000 Impressions target.",
                            isEnabled = true,
                            sortOrder = 2
                        ),
                        AdPackageEntity(
                            id = "pkg_non_skip_15s",
                            name = "15s Non-Skippable Brand Blast",
                            nameBn = "১৫ সেকেন্ড নন-স্কিপেবল বুস্ট",
                            adTypeCode = "NON_SKIPPABLE_VIDEO",
                            durationSeconds = 15,
                            isSkippable = false,
                            skipAfterSeconds = 15,
                            dailyMinutesLimit = 90,
                            campaignDays = 15,
                            targetImpressions = 50000L,
                            priceBdt = 5500.0,
                            extraChargePer1kBdt = 75.0,
                            terms = "Full 15s non-skippable exposure • 90 min/day • 50,000 Impressions.",
                            isEnabled = true,
                            sortOrder = 3
                        ),
                        AdPackageEntity(
                            id = "pkg_pro_30s_monthly",
                            name = "Monthly 30s Cinema Promo",
                            nameBn = "মাসিক ৩০ সেকেন্ড প্রোমো",
                            adTypeCode = "EXTENDED_30S",
                            durationSeconds = 30,
                            isSkippable = true,
                            skipAfterSeconds = 5,
                            dailyMinutesLimit = 180,
                            campaignDays = 30,
                            targetImpressions = 150000L,
                            priceBdt = 12000.0,
                            extraChargePer1kBdt = 60.0,
                            terms = "30s video, skippable after 5s • 30 days • 150,000 Impressions.",
                            isEnabled = true,
                            sortOrder = 4
                        ),
                        AdPackageEntity(
                            id = "pkg_home_banner_7d",
                            name = "Homepage Banner Spotlight",
                            nameBn = "হোমপেজ ব্যানার স্পটলাইট",
                            adTypeCode = "HOME_BANNER",
                            durationSeconds = 15,
                            isSkippable = true,
                            skipAfterSeconds = 5,
                            dailyMinutesLimit = 240,
                            campaignDays = 7,
                            targetImpressions = 40000L,
                            priceBdt = 3200.0,
                            extraChargePer1kBdt = 45.0,
                            terms = "Featured banner on YOU DVD Home Feed • 7 days • 40,000 Impressions.",
                            isEnabled = true,
                            sortOrder = 5
                        )
                    )
                )
            }
        }

        private suspend fun seedInitialCatalog(dao: TuboxDao) {
            dao.upsertPlatformConfig(PlatformConfigEntity(id = 1))
            dao.upsertAiConfig(AiManagementConfigEntity(id = 1))
            dao.upsertAdPlatformConfig(AdPlatformConfigEntity(id = 1))
            dao.upsertStudioGlobalConfig(StudioGlobalConfigEntity(id = 1))
            dao.upsertSearchSystemConfig(SearchSystemConfigEntity(id = 1))
            dao.upsertPaymentSystemConfig(PaymentSystemConfigEntity(id = 1))
            ensureDefaultAdsCenterCatalog(dao)

            val ownerUser = UserEntity(
                id = "owner_tubox_root",
                displayName = "YOU DVD App Owner",
                email = "jabedkawsar055@gmail.com",
                phoneNumber = "+8801700000001",
                authProvider = "OWNER_MASTER",
                isAdmin = false,
                isAppOwner = true
            )
            val adminUser = UserEntity(
                id = "admin_tubox_root",
                displayName = "YOU DVD Platform Admin",
                email = "admin@tubox.international",
                phoneNumber = "+8801700000002",
                authProvider = "ADMIN_LOCAL",
                isAdmin = true,
                isAppOwner = false
            )
            val creatorDhaka = UserEntity(
                id = "user_dhaka_cinema",
                displayName = "Dhaka Vision Studio",
                email = "studio@dhakavision.bd",
                phoneNumber = "+8801811223344",
                authProvider = "GOOGLE_LOCAL"
            )
            val creatorTech = UserEntity(
                id = "user_global_tech",
                displayName = "Global Tech Pulse",
                email = "hello@techpulse.io",
                phoneNumber = "+8801911223344",
                authProvider = "GOOGLE_LOCAL"
            )
            dao.upsertUser(ownerUser)
            dao.upsertUser(adminUser)
            dao.upsertUser(creatorDhaka)
            dao.upsertUser(creatorTech)

            val now = System.currentTimeMillis()
            val chCinema = ChannelEntity(
                id = "ch_dhaka_cinema",
                ownerUserId = creatorDhaka.id,
                name = "Dhaka Vision Studio",
                handle = "@dhakavision",
                phone = "+8801811223344",
                email = "studio@dhakavision.bd",
                category = "Entertainment",
                channelType = ChannelType.BUSINESS,
                description = "Bangladeshi & international short films, creator series, and cinema reels.",
                linksCsv = "dhakavision.bd, facebook.com/dhakavision",
                location = "Dhaka, Bangladesh",
                featuredVideoId = "vid_movie_monsoon",
                businessCollabBox = "For brand sponsorships, product placements, and PR parcel shipping (Dhaka Studio Office, Banani Road 11), email our business desk.",
                businessContactEmail = "brands@dhakavision.bd",
                subscriberCount = 1280,
                monetizationStatus = MonetizationStatus.APPROVED,
                balanceBdt = 6400.0,
                totalEarningsBdt = 12800.0,
                createdAt = now - 86_400_000L * 45
            )
            val chTech = ChannelEntity(
                id = "ch_tech_pulse",
                ownerUserId = creatorTech.id,
                name = "Global Tech Pulse",
                handle = "@globaltechpulse",
                phone = "+8801911223344",
                email = "hello@techpulse.io",
                category = "Tech",
                channelType = ChannelType.CREATOR,
                description = "Mobile engineering, product teardowns, and creator economy insights.",
                linksCsv = "techpulse.io, github.com/techpulse",
                location = "International",
                featuredVideoId = "vid_long_creator_economy",
                subscriberCount = 840,
                monetizationStatus = MonetizationStatus.NOT_APPLIED,
                createdAt = now - 86_400_000L * 20
            )
            dao.upsertChannel(chCinema)
            dao.upsertChannel(chTech)

            dao.upsertPlaylist(
                PlaylistEntity(
                    id = "pl_dhaka_originals",
                    channelId = chCinema.id,
                    title = "YOU DVD Originals & Creator Series",
                    description = "Curated full-length documentaries and travel series."
                )
            )
            dao.upsertPlaylist(
                PlaylistEntity(
                    id = "pl_tech_rigs",
                    channelId = chTech.id,
                    title = "Creator Gear & Studio Guides",
                    description = "Step-by-step camera and lighting guides."
                )
            )

            val sampleVideos = listOf(
                VideoEntity(
                    id = "vid_movie_monsoon",
                    channelId = chCinema.id,
                    title = "Monsoon Horizon — Chittagong Travel Documentary",
                    description = "Full-length documentary filmed across Dhaka and Chittagong hill tracts.",
                    contentType = ContentType.LONG,
                    category = "Entertainment",
                    tags = "bangladesh,documentary,travel,4k",
                    mediaUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                    aspectRatio = "16:9",
                    fileSizeMb = 158.0,
                    durationSeconds = 596L,
                    playlistId = "pl_dhaka_originals",
                    recordingLocation = "Dhaka, Bangladesh",
                    views = 42,
                    likes = 9,
                    shares = 3,
                    watchTimeSeconds = 11200L,
                    completedViews = 18,
                    earningsBdt = 84.0,
                    createdAt = now - 86_400_000L * 10
                ),
                VideoEntity(
                    id = "vid_drama_midnight",
                    channelId = chCinema.id,
                    title = "Midnight Ferry (Episode 1) — River Port Stories",
                    description = "An original river-port documentary series produced for YOU DVD International.",
                    contentType = ContentType.LONG,
                    category = "Vlogs",
                    tags = "vlog,series,bangladesh,story",
                    mediaUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
                    aspectRatio = "16:9",
                    fileSizeMb = 194.5,
                    durationSeconds = 653L,
                    views = 29,
                    likes = 6,
                    shares = 2,
                    watchTimeSeconds = 7400L,
                    completedViews = 11,
                    earningsBdt = 55.5,
                    createdAt = now - 86_400_000L * 5
                ),
                VideoEntity(
                    id = "vid_long_creator_economy",
                    channelId = chTech.id,
                    title = "Building a Creator Studio in South Asia: Full Guide",
                    description = "Cameras, lighting, sound design, and monetization workflows for independent creators.",
                    contentType = ContentType.LONG,
                    category = "Tech",
                    tags = "creator,studio,production,tech",
                    mediaUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                    durationSeconds = 315L,
                    views = 31,
                    likes = 7,
                    shares = 4,
                    watchTimeSeconds = 5100L,
                    completedViews = 14,
                    earningsBdt = 38.25,
                    createdAt = now - 86_400_000L * 3
                ),
                VideoEntity(
                    id = "vid_short_dhaka_lights",
                    channelId = chCinema.id,
                    title = "Dhaka Neon Rain — 60s Vertical Reel",
                    description = "Shot on mobile at Hatirjheel in 4K vertical cinema mode.",
                    contentType = ContentType.SHORT,
                    category = "Entertainment",
                    tags = "shorts,dhaka,reel,vertical",
                    mediaUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                    aspectRatio = "9:16",
                    fileSizeMb = 24.0,
                    durationSeconds = 45L,
                    views = 54,
                    likes = 12,
                    shares = 5,
                    watchTimeSeconds = 1890L,
                    completedViews = 36,
                    earningsBdt = 14.18,
                    createdAt = now - 86_400_000L * 2
                ),
                VideoEntity(
                    id = "vid_short_mobile_rig",
                    channelId = chTech.id,
                    title = "Pocket Gimbal Setup in 30 Seconds",
                    description = "Quick rig walkthrough for smooth mobile Shorts filming.",
                    contentType = ContentType.SHORT,
                    category = "Tech",
                    tags = "shorts,gimbal,mobile,gear",
                    mediaUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoy.mp4",
                    aspectRatio = "9:16",
                    fileSizeMb = 18.2,
                    durationSeconds = 30L,
                    views = 38,
                    likes = 8,
                    shares = 2,
                    watchTimeSeconds = 990L,
                    completedViews = 28,
                    earningsBdt = 7.42,
                    createdAt = now - 86_400_000L
                )
            )
            sampleVideos.forEach { dao.upsertVideo(it) }

            dao.insertCommunityPost(
                CommunityPostEntity(
                    id = "post_dhaka_1",
                    channelId = chCinema.id,
                    authorUserId = creatorDhaka.id,
                    text = "Midnight Ferry Episode 2 is in post-production! Which filming location do you want next?",
                    pollOptionA = "Sylhet Tea Gardens",
                    pollOptionB = "Sundarbans River Port",
                    votesA = 14,
                    votesB = 19,
                    likesCount = 24,
                    createdAt = now - 86_400_000L
                )
            )
            dao.insertCommunityPost(
                CommunityPostEntity(
                    id = "post_tech_1",
                    channelId = chTech.id,
                    authorUserId = creatorTech.id,
                    text = "Welcome to Global Tech Pulse! Drop your studio gear questions for Friday's Q&A.",
                    likesCount = 11,
                    createdAt = now - 43_200_000L
                )
            )

            dao.insertNotification(
                NotificationEntity(
                    id = "notif_welcome_tubox",
                    recipientUserId = "ALL",
                    targetAudience = "ALL",
                    category = "Platform Notice",
                    title = "Welcome to YOU DVD International",
                    body = "Watch Shorts and Long Videos freely of any duration. Create a Creator or Business channel to upload, stream live, and track real monetization progress.",
                    createdAt = now - 3_600_000L
                )
            )

            // Seed lightweight Photo/Text Stories (strictly separate from Shorts)
            dao.upsertStory(
                StoryEntity(
                    id = "story_dhaka_1",
                    channelId = chCinema.id,
                    ownerUserId = creatorDhaka.id,
                    channelName = chCinema.name,
                    storyType = "TEXT",
                    caption = "ঢাকায় নতুন ডকুমেন্টারি শুটিং চলছে! (Story Updates Only — Shorts নয়)",
                    backgroundColorHex = 0xFF7C3AED,
                    expiresAtMs = now + 86_400_000L * 7,
                    createdAt = now - 1_800_000L
                )
            )
            dao.upsertStory(
                StoryEntity(
                    id = "story_tech_1",
                    channelId = chTech.id,
                    ownerUserId = creatorTech.id,
                    channelName = chTech.name,
                    storyType = "TEXT",
                    caption = "Studio Lighting Checklist • Behind the Scenes!",
                    backgroundColorHex = 0xFF0F766E,
                    expiresAtMs = now + 86_400_000L * 7,
                    createdAt = now - 900_000L
                )
            )
        }
    }
}
