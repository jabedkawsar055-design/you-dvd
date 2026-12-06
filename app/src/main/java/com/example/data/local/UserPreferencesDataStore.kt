package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.AppTextScale
import com.example.model.AppThemeMode
import com.example.model.ChannelBackgroundStyle
import com.example.model.TuboxUserSettingsState
import com.example.model.VideoResolutionOption
import com.example.model.YouDvdAnimationSettingsState
import com.example.model.YouDvdAnimationStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.tuboxDataStore by preferencesDataStore(name = "tubox_preferences")

class UserPreferencesDataStore(private val context: Context) {
    private object Keys {
        val CURRENT_USER_ID = stringPreferencesKey("current_user_id")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CHANNEL_BG_STYLE = stringPreferencesKey("channel_bg_style")
        val VIDEO_RESOLUTION = stringPreferencesKey("video_resolution")
        val TEXT_SCALE = stringPreferencesKey("text_scale")
        val APP_BRIGHTNESS = floatPreferencesKey("app_brightness")

        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val MUTED_FEED = booleanPreferencesKey("muted_feed")
        val CAPTIONS_ENABLED = booleanPreferencesKey("captions_enabled")
        val ACCESSIBILITY_CONTROLS = booleanPreferencesKey("accessibility_controls")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val LIMIT_MOBILE_QUALITY = booleanPreferencesKey("limit_mobile_quality")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val SMART_DOWNLOADS = booleanPreferencesKey("smart_downloads")
        val BREAK_REMINDER_MIN = intPreferencesKey("break_reminder_min")
        val BEDTIME_REMINDER = booleanPreferencesKey("bedtime_reminder")
        val PAUSE_WATCH_HISTORY = booleanPreferencesKey("pause_watch_history")
        val PAUSE_SEARCH_HISTORY = booleanPreferencesKey("pause_search_history")
        val PRIVATE_SUBSCRIPTIONS = booleanPreferencesKey("private_subscriptions")
        val LIVE_CHAT_HOLD_FILTERED = booleanPreferencesKey("live_chat_hold_filtered")
        val LIVE_CHAT_TIMESTAMPS = booleanPreferencesKey("live_chat_timestamps")
        val FAMILY_RESTRICTED_MODE = booleanPreferencesKey("family_restricted_mode")
        val ALLOW_MESSAGE_REQUESTS = booleanPreferencesKey("allow_message_requests")
        val PAIRED_TV_CODE = stringPreferencesKey("paired_tv_code")
        val CONNECTED_APPS_CSV = stringPreferencesKey("connected_apps_csv")
        val SEARCH_HISTORY_CSV = stringPreferencesKey("search_history_csv")
        val NOT_INTERESTED_IDS_CSV = stringPreferencesKey("not_interested_ids_csv")
        val PERSONAL_PLAYLISTS_CSV = stringPreferencesKey("personal_playlists_csv")

        // YOU DVD Owner-Controlled Animation & Brand Settings
        val ANIM_OPENING_ENABLED = booleanPreferencesKey("anim_opening_enabled")
        val ANIM_ADMIN_ENABLED = booleanPreferencesKey("anim_admin_enabled")
        val ANIM_NOTIFICATION_ENABLED = booleanPreferencesKey("anim_notification_enabled")
        val ANIM_OTHER_UI_ENABLED = booleanPreferencesKey("anim_other_ui_enabled")
        val ANIM_USE_DEFAULT = booleanPreferencesKey("anim_use_default")
        val ANIM_SELECTED_KEY = stringPreferencesKey("anim_selected_key")
        val ANIM_DURATION_MS = intPreferencesKey("anim_duration_ms")
        val ANIM_CUSTOM_CSV = stringPreferencesKey("anim_custom_csv")
        val ANIM_CUSTOM_UPLOADED_URI = stringPreferencesKey("anim_custom_uploaded_uri")
        val ANIM_CUSTOM_UPLOADED_TYPE = stringPreferencesKey("anim_custom_uploaded_type")
        val ANIM_ACTIVE_LOGO_URI = stringPreferencesKey("anim_active_logo_uri")
        val ANIM_PREVIOUS_LOGO_URI = stringPreferencesKey("anim_previous_logo_uri")
        val ANIM_TARGET_OPENING = booleanPreferencesKey("anim_target_opening")
        val ANIM_TARGET_HOME_LOGO = booleanPreferencesKey("anim_target_home_logo")
        val ANIM_TARGET_NOTIFICATION = booleanPreferencesKey("anim_target_notification")
        val ANIM_TARGET_OWNER_PANEL = booleanPreferencesKey("anim_target_owner_panel")
        val LOGO_TARGET_HOME_HEADER = booleanPreferencesKey("logo_target_home_header")
        val LOGO_TARGET_OPENING_ANIM = booleanPreferencesKey("logo_target_opening_anim")
        val LOGO_TARGET_OWNER_PANEL = booleanPreferencesKey("logo_target_owner_panel")
        val LOGO_TARGET_STUDIO_LIVE = booleanPreferencesKey("logo_target_studio_live")
    }

    val currentUserId: Flow<String?> = context.tuboxDataStore.data.map { prefs ->
        prefs[Keys.CURRENT_USER_ID]?.takeIf { it.isNotBlank() }
    }

    val language: Flow<AppLanguage> = context.tuboxDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE_CODE] ?: AppLanguage.ENGLISH.code)
    }

    val themeMode: Flow<AppThemeMode> = context.tuboxDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: AppThemeMode.LIGHT.name
        runCatching { AppThemeMode.valueOf(raw) }.getOrDefault(AppThemeMode.LIGHT)
    }

    val channelBackgroundStyle: Flow<ChannelBackgroundStyle> = context.tuboxDataStore.data.map { prefs ->
        val raw = prefs[Keys.CHANNEL_BG_STYLE] ?: ChannelBackgroundStyle.DEFAULT.name
        runCatching { ChannelBackgroundStyle.valueOf(raw) }.getOrDefault(ChannelBackgroundStyle.DEFAULT)
    }

    val videoResolution: Flow<VideoResolutionOption> = context.tuboxDataStore.data.map { prefs ->
        val raw = prefs[Keys.VIDEO_RESOLUTION] ?: VideoResolutionOption.AUTO.name
        runCatching { VideoResolutionOption.valueOf(raw) }.getOrDefault(VideoResolutionOption.AUTO)
    }

    val textScale: Flow<AppTextScale> = context.tuboxDataStore.data.map { prefs ->
        val raw = prefs[Keys.TEXT_SCALE] ?: AppTextScale.MEDIUM.name
        runCatching { AppTextScale.valueOf(raw) }.getOrDefault(AppTextScale.MEDIUM)
    }

    val appBrightness: Flow<Float> = context.tuboxDataStore.data.map { prefs ->
        (prefs[Keys.APP_BRIGHTNESS] ?: 1.0f).coerceIn(0.20f, 1.00f)
    }

    val userSettings: Flow<TuboxUserSettingsState> = context.tuboxDataStore.data.map { prefs ->
        TuboxUserSettingsState(
            autoplayNextVideo = prefs[Keys.AUTOPLAY_NEXT] ?: true,
            mutedPlaybackInFeeds = prefs[Keys.MUTED_FEED] ?: false,
            captionsEnabled = prefs[Keys.CAPTIONS_ENABLED] ?: false,
            accessibilityControlsEnabled = prefs[Keys.ACCESSIBILITY_CONTROLS] ?: false,
            dataSaverEnabled = prefs[Keys.DATA_SAVER] ?: false,
            limitMobileDataQuality = prefs[Keys.LIMIT_MOBILE_QUALITY] ?: true,
            downloadOverWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: true,
            smartDownloadsEnabled = prefs[Keys.SMART_DOWNLOADS] ?: false,
            dailyBreakReminderMinutes = prefs[Keys.BREAK_REMINDER_MIN] ?: 0,
            bedtimeReminderEnabled = prefs[Keys.BEDTIME_REMINDER] ?: false,
            pauseWatchHistory = prefs[Keys.PAUSE_WATCH_HISTORY] ?: false,
            pauseSearchHistory = prefs[Keys.PAUSE_SEARCH_HISTORY] ?: false,
            privateSubscriptions = prefs[Keys.PRIVATE_SUBSCRIPTIONS] ?: false,
            liveChatHoldFilteredMessages = prefs[Keys.LIVE_CHAT_HOLD_FILTERED] ?: true,
            liveChatShowTimestamps = prefs[Keys.LIVE_CHAT_TIMESTAMPS] ?: false,
            familyRestrictedMode = prefs[Keys.FAMILY_RESTRICTED_MODE] ?: false,
            allowMessageRequests = prefs[Keys.ALLOW_MESSAGE_REQUESTS] ?: true,
            pairedTvCode = prefs[Keys.PAIRED_TV_CODE] ?: "",
            connectedAppsCsv = prefs[Keys.CONNECTED_APPS_CSV] ?: "Google Account,Android Auto",
            searchHistoryCsv = prefs[Keys.SEARCH_HISTORY_CSV] ?: "",
            notInterestedVideoIdsCsv = prefs[Keys.NOT_INTERESTED_IDS_CSV] ?: "",
            personalPlaylistsCsv = prefs[Keys.PERSONAL_PLAYLISTS_CSV] ?: ""
        )
    }

    val animationSettings: Flow<YouDvdAnimationSettingsState> = context.tuboxDataStore.data.map { prefs ->
        YouDvdAnimationSettingsState(
            openingAnimationEnabled = prefs[Keys.ANIM_OPENING_ENABLED] ?: true,
            adminPanelAnimationEnabled = prefs[Keys.ANIM_ADMIN_ENABLED] ?: true,
            notificationAnimationEnabled = prefs[Keys.ANIM_NOTIFICATION_ENABLED] ?: true,
            otherUiAnimationEnabled = prefs[Keys.ANIM_OTHER_UI_ENABLED] ?: true,
            useDefaultAnimation = prefs[Keys.ANIM_USE_DEFAULT] ?: true,
            selectedAnimationKey = prefs[Keys.ANIM_SELECTED_KEY] ?: YouDvdAnimationStyle.ENERGY_ORBIT.key,
            animationDurationMs = (prefs[Keys.ANIM_DURATION_MS] ?: 2400).coerceIn(1000, 4500),
            customAnimationsCsv = prefs[Keys.ANIM_CUSTOM_CSV] ?: "",
            customUploadedAnimationUri = prefs[Keys.ANIM_CUSTOM_UPLOADED_URI] ?: "",
            customUploadedAnimationType = prefs[Keys.ANIM_CUSTOM_UPLOADED_TYPE] ?: "IMAGE",
            activeCustomLogoUri = prefs[Keys.ANIM_ACTIVE_LOGO_URI] ?: "",
            previousCustomLogoUri = prefs[Keys.ANIM_PREVIOUS_LOGO_URI] ?: "",
            animTargetAppOpening = prefs[Keys.ANIM_TARGET_OPENING] ?: true,
            animTargetHomeHeaderLogo = prefs[Keys.ANIM_TARGET_HOME_LOGO] ?: true,
            animTargetNotification = prefs[Keys.ANIM_TARGET_NOTIFICATION] ?: true,
            animTargetOwnerPanel = prefs[Keys.ANIM_TARGET_OWNER_PANEL] ?: true,
            logoTargetHomeHeader = prefs[Keys.LOGO_TARGET_HOME_HEADER] ?: true,
            logoTargetOpeningAnimation = prefs[Keys.LOGO_TARGET_OPENING_ANIM] ?: true,
            logoTargetOwnerPanel = prefs[Keys.LOGO_TARGET_OWNER_PANEL] ?: true,
            logoTargetStudioAndLive = prefs[Keys.LOGO_TARGET_STUDIO_LIVE] ?: true
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val existing = context.tuboxDataStore.data.map { it[Keys.DEVICE_ID] }.first()
        if (!existing.isNullOrBlank()) return existing
        val generated = "dev_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        context.tuboxDataStore.edit { prefs ->
            val current = prefs[Keys.DEVICE_ID]
            if (current.isNullOrBlank()) {
                prefs[Keys.DEVICE_ID] = generated
            }
        }
        return context.tuboxDataStore.data.map { it[Keys.DEVICE_ID] }.first() ?: generated
    }

    suspend fun setCurrentUserId(userId: String?) {
        context.tuboxDataStore.edit { prefs ->
            if (userId.isNullOrBlank()) {
                prefs.remove(Keys.CURRENT_USER_ID)
            } else {
                prefs[Keys.CURRENT_USER_ID] = userId
            }
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.tuboxDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_CODE] = language.code
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.tuboxDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setChannelBackgroundStyle(style: ChannelBackgroundStyle) {
        context.tuboxDataStore.edit { prefs ->
            prefs[Keys.CHANNEL_BG_STYLE] = style.name
        }
    }

    suspend fun setVideoResolution(resolution: VideoResolutionOption) {
        context.tuboxDataStore.edit { prefs ->
            prefs[Keys.VIDEO_RESOLUTION] = resolution.name
        }
    }

    suspend fun setTextScale(scale: AppTextScale) {
        context.tuboxDataStore.edit { prefs ->
            prefs[Keys.TEXT_SCALE] = scale.name
        }
    }

    suspend fun setAppBrightness(brightness: Float) {
        context.tuboxDataStore.edit { prefs ->
            prefs[Keys.APP_BRIGHTNESS] = brightness.coerceIn(0.20f, 1.00f)
        }
    }

    suspend fun updateUserSettings(transform: (TuboxUserSettingsState) -> TuboxUserSettingsState) {
        context.tuboxDataStore.edit { prefs ->
            val current = TuboxUserSettingsState(
                autoplayNextVideo = prefs[Keys.AUTOPLAY_NEXT] ?: true,
                mutedPlaybackInFeeds = prefs[Keys.MUTED_FEED] ?: false,
                captionsEnabled = prefs[Keys.CAPTIONS_ENABLED] ?: false,
                accessibilityControlsEnabled = prefs[Keys.ACCESSIBILITY_CONTROLS] ?: false,
                dataSaverEnabled = prefs[Keys.DATA_SAVER] ?: false,
                limitMobileDataQuality = prefs[Keys.LIMIT_MOBILE_QUALITY] ?: true,
                downloadOverWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: true,
                smartDownloadsEnabled = prefs[Keys.SMART_DOWNLOADS] ?: false,
                dailyBreakReminderMinutes = prefs[Keys.BREAK_REMINDER_MIN] ?: 0,
                bedtimeReminderEnabled = prefs[Keys.BEDTIME_REMINDER] ?: false,
                pauseWatchHistory = prefs[Keys.PAUSE_WATCH_HISTORY] ?: false,
                pauseSearchHistory = prefs[Keys.PAUSE_SEARCH_HISTORY] ?: false,
                privateSubscriptions = prefs[Keys.PRIVATE_SUBSCRIPTIONS] ?: false,
                liveChatHoldFilteredMessages = prefs[Keys.LIVE_CHAT_HOLD_FILTERED] ?: true,
                liveChatShowTimestamps = prefs[Keys.LIVE_CHAT_TIMESTAMPS] ?: false,
                familyRestrictedMode = prefs[Keys.FAMILY_RESTRICTED_MODE] ?: false,
                allowMessageRequests = prefs[Keys.ALLOW_MESSAGE_REQUESTS] ?: true,
                pairedTvCode = prefs[Keys.PAIRED_TV_CODE] ?: "",
                connectedAppsCsv = prefs[Keys.CONNECTED_APPS_CSV] ?: "Google Account,Android Auto",
                searchHistoryCsv = prefs[Keys.SEARCH_HISTORY_CSV] ?: "",
                notInterestedVideoIdsCsv = prefs[Keys.NOT_INTERESTED_IDS_CSV] ?: "",
                personalPlaylistsCsv = prefs[Keys.PERSONAL_PLAYLISTS_CSV] ?: ""
            )
            val next = transform(current)
            prefs[Keys.AUTOPLAY_NEXT] = next.autoplayNextVideo
            prefs[Keys.MUTED_FEED] = next.mutedPlaybackInFeeds
            prefs[Keys.CAPTIONS_ENABLED] = next.captionsEnabled
            prefs[Keys.ACCESSIBILITY_CONTROLS] = next.accessibilityControlsEnabled
            prefs[Keys.DATA_SAVER] = next.dataSaverEnabled
            prefs[Keys.LIMIT_MOBILE_QUALITY] = next.limitMobileDataQuality
            prefs[Keys.DOWNLOAD_WIFI_ONLY] = next.downloadOverWifiOnly
            prefs[Keys.SMART_DOWNLOADS] = next.smartDownloadsEnabled
            prefs[Keys.BREAK_REMINDER_MIN] = next.dailyBreakReminderMinutes
            prefs[Keys.BEDTIME_REMINDER] = next.bedtimeReminderEnabled
            prefs[Keys.PAUSE_WATCH_HISTORY] = next.pauseWatchHistory
            prefs[Keys.PAUSE_SEARCH_HISTORY] = next.pauseSearchHistory
            prefs[Keys.PRIVATE_SUBSCRIPTIONS] = next.privateSubscriptions
            prefs[Keys.LIVE_CHAT_HOLD_FILTERED] = next.liveChatHoldFilteredMessages
            prefs[Keys.LIVE_CHAT_TIMESTAMPS] = next.liveChatShowTimestamps
            prefs[Keys.FAMILY_RESTRICTED_MODE] = next.familyRestrictedMode
            prefs[Keys.ALLOW_MESSAGE_REQUESTS] = next.allowMessageRequests
            prefs[Keys.PAIRED_TV_CODE] = next.pairedTvCode
            prefs[Keys.CONNECTED_APPS_CSV] = next.connectedAppsCsv
            prefs[Keys.SEARCH_HISTORY_CSV] = next.searchHistoryCsv
            prefs[Keys.NOT_INTERESTED_IDS_CSV] = next.notInterestedVideoIdsCsv
            prefs[Keys.PERSONAL_PLAYLISTS_CSV] = next.personalPlaylistsCsv
        }
    }

    suspend fun updateAnimationSettings(
        transform: (YouDvdAnimationSettingsState) -> YouDvdAnimationSettingsState
    ): YouDvdAnimationSettingsState {
        var result = YouDvdAnimationSettingsState()
        context.tuboxDataStore.edit { prefs ->
            val current = YouDvdAnimationSettingsState(
                openingAnimationEnabled = prefs[Keys.ANIM_OPENING_ENABLED] ?: true,
                adminPanelAnimationEnabled = prefs[Keys.ANIM_ADMIN_ENABLED] ?: true,
                notificationAnimationEnabled = prefs[Keys.ANIM_NOTIFICATION_ENABLED] ?: true,
                otherUiAnimationEnabled = prefs[Keys.ANIM_OTHER_UI_ENABLED] ?: true,
                useDefaultAnimation = prefs[Keys.ANIM_USE_DEFAULT] ?: true,
                selectedAnimationKey = prefs[Keys.ANIM_SELECTED_KEY] ?: YouDvdAnimationStyle.ENERGY_ORBIT.key,
                animationDurationMs = (prefs[Keys.ANIM_DURATION_MS] ?: 2400).coerceIn(1000, 4500),
                customAnimationsCsv = prefs[Keys.ANIM_CUSTOM_CSV] ?: "",
                customUploadedAnimationUri = prefs[Keys.ANIM_CUSTOM_UPLOADED_URI] ?: "",
                customUploadedAnimationType = prefs[Keys.ANIM_CUSTOM_UPLOADED_TYPE] ?: "IMAGE",
                activeCustomLogoUri = prefs[Keys.ANIM_ACTIVE_LOGO_URI] ?: "",
                previousCustomLogoUri = prefs[Keys.ANIM_PREVIOUS_LOGO_URI] ?: "",
                animTargetAppOpening = prefs[Keys.ANIM_TARGET_OPENING] ?: true,
                animTargetHomeHeaderLogo = prefs[Keys.ANIM_TARGET_HOME_LOGO] ?: true,
                animTargetNotification = prefs[Keys.ANIM_TARGET_NOTIFICATION] ?: true,
                animTargetOwnerPanel = prefs[Keys.ANIM_TARGET_OWNER_PANEL] ?: true,
                logoTargetHomeHeader = prefs[Keys.LOGO_TARGET_HOME_HEADER] ?: true,
                logoTargetOpeningAnimation = prefs[Keys.LOGO_TARGET_OPENING_ANIM] ?: true,
                logoTargetOwnerPanel = prefs[Keys.LOGO_TARGET_OWNER_PANEL] ?: true,
                logoTargetStudioAndLive = prefs[Keys.LOGO_TARGET_STUDIO_LIVE] ?: true
            )
            val next = transform(current).let {
                it.copy(animationDurationMs = it.animationDurationMs.coerceIn(1000, 4500))
            }
            prefs[Keys.ANIM_OPENING_ENABLED] = next.openingAnimationEnabled
            prefs[Keys.ANIM_ADMIN_ENABLED] = next.adminPanelAnimationEnabled
            prefs[Keys.ANIM_NOTIFICATION_ENABLED] = next.notificationAnimationEnabled
            prefs[Keys.ANIM_OTHER_UI_ENABLED] = next.otherUiAnimationEnabled
            prefs[Keys.ANIM_USE_DEFAULT] = next.useDefaultAnimation
            prefs[Keys.ANIM_SELECTED_KEY] = next.selectedAnimationKey
            prefs[Keys.ANIM_DURATION_MS] = next.animationDurationMs
            prefs[Keys.ANIM_CUSTOM_CSV] = next.customAnimationsCsv
            prefs[Keys.ANIM_CUSTOM_UPLOADED_URI] = next.customUploadedAnimationUri
            prefs[Keys.ANIM_CUSTOM_UPLOADED_TYPE] = next.customUploadedAnimationType
            prefs[Keys.ANIM_ACTIVE_LOGO_URI] = next.activeCustomLogoUri
            prefs[Keys.ANIM_PREVIOUS_LOGO_URI] = next.previousCustomLogoUri
            prefs[Keys.ANIM_TARGET_OPENING] = next.animTargetAppOpening
            prefs[Keys.ANIM_TARGET_HOME_LOGO] = next.animTargetHomeHeaderLogo
            prefs[Keys.ANIM_TARGET_NOTIFICATION] = next.animTargetNotification
            prefs[Keys.ANIM_TARGET_OWNER_PANEL] = next.animTargetOwnerPanel
            prefs[Keys.LOGO_TARGET_HOME_HEADER] = next.logoTargetHomeHeader
            prefs[Keys.LOGO_TARGET_OPENING_ANIM] = next.logoTargetOpeningAnimation
            prefs[Keys.LOGO_TARGET_OWNER_PANEL] = next.logoTargetOwnerPanel
            prefs[Keys.LOGO_TARGET_STUDIO_LIVE] = next.logoTargetStudioAndLive
            result = next
        }
        return result
    }
}
