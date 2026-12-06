package com.example.activity

import com.example.data.local.ImmutableAccountChannelBaselineEntity
import com.example.data.local.OwnerActivityEventEntity
import com.example.data.local.RecordChangeHistoryEntity
import com.example.data.local.SavedActivityReportEntity
import com.example.model.ChannelType
import com.example.model.ChannelVerificationStatus

enum class ActivityTimeRange(val code: String, val days: Int) {
    TODAY("TODAY", 1),
    DAYS_7("DAYS_7", 7),
    DAYS_15("DAYS_15", 15),
    DAYS_30("DAYS_30", 30);

    companion object {
        fun fromCode(code: String): ActivityTimeRange =
            entries.firstOrNull { it.code == code } ?: TODAY
    }
}

enum class RegistrationMethodKind {
    MOBILE,
    GOOGLE,
    SYSTEM
}

enum class DevicePlatformType(val code: String) {
    ANDROID_PHONE("ANDROID_PHONE"),
    IPHONE("IPHONE"),
    WINDOWS_PC("WINDOWS_PC"),
    MAC("MAC"),
    ANDROID_TV("ANDROID_TV"),
    OTHER("OTHER");

    companion object {
        fun fromCode(raw: String): DevicePlatformType =
            entries.firstOrNull { it.code == raw } ?: OTHER
    }
}

enum class ReportFormatOption(val code: String) {
    PDF("PDF"),
    CSV("CSV"),
    BOTH("BOTH")
}

enum class ActivitySubDestination {
    DASHBOARD,
    ACCOUNTS_LIST,
    NEW_REGISTRATIONS,
    CHANNELS_LIST,
    DEVICES_LIST,
    SEARCH,
    ACTIVITY_HISTORY,
    SAVED_RECORDS,
    REPORTS
}

data class AccountActivityRow(
    val userId: String,
    val fullName: String,
    val registrationMethod: RegistrationMethodKind,
    val authProviderRaw: String,
    val countryDialCode: String,
    val registeredMobile: String,
    val email: String,
    val googleAccountId: String,
    val countryName: String,
    val createdAtMs: Long,
    val isActiveAccount: Boolean,
    val isBlocked: Boolean,
    val isAppOwner: Boolean,
    val isAdmin: Boolean,
    val associatedDevices: List<String>,
    val hasChannel: Boolean,
    val channelId: String,
    val channelName: String,
    val lastSignInAtMs: Long
)

data class ChannelActivityRow(
    val channelId: String,
    val channelName: String,
    val channelHandle: String,
    val ownerUserId: String,
    val ownerName: String,
    val registeredMobile: String,
    val email: String,
    val country: String,
    val division: String,
    val city: String,
    val thana: String,
    val villageArea: String,
    val fullAddress: String,
    val createdAtMs: Long,
    val isVerified: Boolean,
    val isApproved: Boolean,
    val verificationStatus: ChannelVerificationStatus,
    val category: String,
    val channelType: ChannelType,
    val kycSubmitted: Boolean,
    val kycDocumentType: String,
    val kycNationality: String,
    val kycDateOfBirth: String,
    val kycGender: String
)

data class DeviceSessionRow(
    val sessionId: String,
    val deviceId: String,
    val deviceType: DevicePlatformType,
    val deviceModel: String,
    val osVersion: String,
    val userId: String,
    val userName: String,
    val channelId: String,
    val channelName: String,
    val lastSignInAtMs: Long,
    val lastActiveAtMs: Long,
    val isSessionActive: Boolean,
    val isDeviceGloballyActive: Boolean,
    val endedByOwnerAtMs: Long
)

data class PeriodMetricsSummary(
    val range: ActivityTimeRange = ActivityTimeRange.TODAY,
    val newRegistrations: Int = 0,
    val mobileRegistrations: Int = 0,
    val googleRegistrations: Int = 0,
    val newChannels: Int = 0,
    val verifiedChannelsInPeriod: Int = 0,
    val activeAccountsInPeriod: Int = 0,
    val activeDevicesInPeriod: Int = 0,
    val totalSignIns: Int = 0
)

data class OwnerActivityDashboardState(
    val selectedRange: ActivityTimeRange = ActivityTimeRange.TODAY,
    val totalAccounts: Int = 0,
    val activeAccounts: Int = 0,
    val totalChannels: Int = 0,
    val verifiedChannels: Int = 0,
    val activeDevices: Int = 0,
    val periodMetrics: PeriodMetricsSummary = PeriodMetricsSummary(),
    val accounts: List<AccountActivityRow> = emptyList(),
    val newRegistrationsInPeriod: List<AccountActivityRow> = emptyList(),
    val channels: List<ChannelActivityRow> = emptyList(),
    val channelsInPeriod: List<ChannelActivityRow> = emptyList(),
    val deviceSessions: List<DeviceSessionRow> = emptyList(),
    val baselines: List<ImmutableAccountChannelBaselineEntity> = emptyList(),
    val changeHistory: List<RecordChangeHistoryEntity> = emptyList(),
    val activityEvents: List<OwnerActivityEventEntity> = emptyList(),
    val savedReports: List<SavedActivityReportEntity> = emptyList(),
    val generatedAtMs: Long = System.currentTimeMillis()
)
