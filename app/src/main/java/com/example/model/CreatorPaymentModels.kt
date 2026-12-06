package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class InternationalPaymentGateway(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val shortBadge: String,
    val brandHex: Long,
    val supportedCountryCodes: Set<String>,
    val descriptionBn: String,
    val requiresApiConfig: Boolean = true
) {
    INTL_SWIFT(
        id = "intl_swift",
        nameEn = "International Bank Transfer (SWIFT)",
        nameBn = "আন্তর্জাতিক ব্যাংক ট্রান্সফার (SWIFT)",
        shortBadge = "SWIFT",
        brandHex = 0xFF1E3A8A,
        supportedCountryCodes = setOf("ALL"),
        descriptionBn = "IBAN ও SWIFT/BIC কোডের মাধ্যমে আন্তর্জাতিক ব্যাংক ট্রান্সফার",
        requiresApiConfig = true
    ),
    INTL_PAYPAL(
        id = "intl_paypal",
        nameEn = "PayPal",
        nameBn = "পেপ্যাল (PayPal)",
        shortBadge = "PP",
        brandHex = 0xFF003087,
        supportedCountryCodes = setOf("US", "GB", "CA", "AU", "DE", "FR", "ES", "JP", "SG", "AE", "IN", "MY", "OTHER"),
        descriptionBn = "আন্তর্জাতিক PayPal ইমেইল অ্যাকাউন্ট (বাংলাদেশে সরাসরি প্রযোজ্য নয়)",
        requiresApiConfig = true
    ),
    INTL_PAYONEER(
        id = "intl_payoneer",
        nameEn = "Payoneer",
        nameBn = "পেওনিয়ার (Payoneer)",
        shortBadge = "PYR",
        brandHex = 0xFFFF4800,
        supportedCountryCodes = setOf("ALL"),
        descriptionBn = "Payoneer গ্লোবাল অ্যাকাউন্ট ইমেইল বা কাস্টমার আইডি",
        requiresApiConfig = true
    ),
    INTL_WISE(
        id = "intl_wise",
        nameEn = "Wise",
        nameBn = "ওয়াইজ (Wise)",
        shortBadge = "WISE",
        brandHex = 0xFF163300,
        supportedCountryCodes = setOf("ALL"),
        descriptionBn = "Wise মাল্টি-কারেন্সি অ্যাকাউন্ট ইমেইল",
        requiresApiConfig = true
    ),
    INTL_OTHER_APPROVED(
        id = "intl_other_approved",
        nameEn = "Other Approved Payment Methods",
        nameBn = "অন্যান্য অনুমোদিত পেমেন্ট মাধ্যম",
        shortBadge = "GLB",
        brandHex = 0xFF4C1D95,
        supportedCountryCodes = setOf("ALL"),
        descriptionBn = "অ্যাপ মালিক অনুমোদিত অন্যান্য বৈশ্বিক গেটওয়ে",
        requiresApiConfig = true
    );

    fun isAvailableInCountry(countryCode: String): Boolean {
        val norm = countryCode.trim().uppercase(Locale.US)
        return "ALL" in supportedCountryCodes || norm in supportedCountryCodes
    }

    val fullDisplayLabel: String get() = "$nameEn ($nameBn)"

    companion object {
        fun findById(id: String): InternationalPaymentGateway? =
            entries.firstOrNull { it.id == id }
    }
}

enum class CreatorCountryOption(
    val code: String,
    val nameEn: String,
    val nameBn: String
) {
    BANGLADESH("BD", "Bangladesh", "বাংলাদেশ"),
    UNITED_STATES("US", "United States", "যুক্তরাষ্ট্র"),
    UNITED_KINGDOM("GB", "United Kingdom", "যুক্তরাজ্য"),
    SAUDI_ARABIA("SA", "Saudi Arabia", "সৌদি আরব"),
    UAE("AE", "United Arab Emirates", "সংযুক্ত আরব আমিরাত"),
    INDIA("IN", "India", "ভারত"),
    MALAYSIA("MY", "Malaysia", "মালয়েশিয়া"),
    SINGAPORE("SG", "Singapore", "সিঙ্গাপুর"),
    CANADA("CA", "Canada", "কানাডা"),
    GERMANY("DE", "Germany", "জার্মানি"),
    AUSTRALIA("AU", "Australia", "অস্ট্রেলিয়া"),
    OTHER("OTHER", "Other Country", "অন্যান্য দেশ");

    val displayLabel: String get() = "$nameEn ($nameBn)"

    companion object {
        fun fromCode(code: String): CreatorCountryOption =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: BANGLADESH
    }
}

enum class MonthlyPayoutDay(
    val dayOfMonth: Int,
    val labelBn: String,
    val labelEn: String
) {
    DAY_5(5, "মাসের ৫ তারিখ", "5th of Month"),
    DAY_10(10, "মাসের ১০ তারিখ", "10th of Month"),
    DAY_15(15, "মাসের ১৫ তারিখ", "15th of Month"),
    DAY_20(20, "মাসের ২০ তারিখ", "20th of Month"),
    DAY_25(25, "মাসের ২৫ তারিখ", "25th of Month"),
    LAST_DAY(0, "মাসের শেষ দিন", "Last Day of Month");

    fun computeNextPaymentDate(nowMs: Long = System.currentTimeMillis()): Pair<String, Long> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        fun targetCalFor(year: Int, month: Int): Calendar {
            val c = Calendar.getInstance()
            c.set(Calendar.YEAR, year)
            c.set(Calendar.MONTH, month)
            val maxDay = c.getActualMaximum(Calendar.DAY_OF_MONTH)
            val targetDay = if (this@MonthlyPayoutDay == LAST_DAY) maxDay else dayOfMonth.coerceAtMost(maxDay)
            c.set(Calendar.DAY_OF_MONTH, targetDay)
            c.set(Calendar.HOUR_OF_DAY, 12)
            c.set(Calendar.MINUTE, 0)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            return c
        }
        var candidate = targetCalFor(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
        if (candidate.timeInMillis <= nowMs) {
            val nextMonth = cal.clone() as Calendar
            nextMonth.add(Calendar.MONTH, 1)
            candidate = targetCalFor(nextMonth.get(Calendar.YEAR), nextMonth.get(Calendar.MONTH))
        }
        val formatted = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(candidate.time)
        return formatted to candidate.timeInMillis
    }
}

enum class CreatorPayoutStatus(
    val labelEn: String,
    val labelBn: String
) {
    PENDING("Pending", "অপেক্ষমাণ"),
    UNDER_REVIEW("Under Review", "যাচাই চলছে"),
    APPROVED("Approved", "অনুমোদিত"),
    PAID("Paid", "পেমেন্ট সম্পন্ন"),
    FAILED("Failed", "পেমেন্ট ব্যর্থ"),
    REJECTED("Rejected", "বাতিল");

    val bilingualLabel: String get() = "$labelEn – $labelBn"
}

enum class PaymentComplaintStatus(
    val labelEn: String,
    val labelBn: String
) {
    OPEN("Open", "খোলা"),
    UNDER_REVIEW("Under Review", "যাচাই চলছে"),
    RESOLVED("Resolved", "সমাধান হয়েছে"),
    REJECTED("Rejected", "বাতিল");

    val bilingualLabel: String get() = "$labelEn – $labelBn"
}

data class CreatorIncomeDashboard(
    val channelId: String = "",
    val channelName: String = "",
    val isMonetized: Boolean = false,
    val monetizationStatus: MonetizationStatus = MonetizationStatus.NOT_APPLIED,
    val totalIncomeBdt: Double = 0.0,
    val todayIncomeBdt: Double = 0.0,
    val yesterdayIncomeBdt: Double = 0.0,
    val currentMonthIncomeBdt: Double = 0.0,
    val lastMonthIncomeBdt: Double = 0.0,
    val approvedIncomeBdt: Double = 0.0,
    val pendingPayoutBdt: Double = 0.0,
    val alreadyPaidBdt: Double = 0.0,
    val estimatedNextPaymentDateLabel: String = "",
    val minPayoutThresholdBdt: Double = 5000.0
)

data class PerVideoIncomeItem(
    val videoId: String,
    val title: String,
    val contentType: ContentType,
    val isLiveRecording: Boolean,
    val views: Long,
    val watchTimeSeconds: Long,
    val earnedBdt: Double
)

data class DailyIncomePoint(
    val dayKey: String,
    val label: String,
    val earnedBdt: Double,
    val watchSeconds: Long
)

data class MonthlyIncomePoint(
    val monthKey: String,
    val label: String,
    val earnedBdt: Double,
    val paidBdt: Double
)

data class CreatorIncomeDetailsReport(
    val regularVideoIncomeBdt: Double = 0.0,
    val shortsIncomeBdt: Double = 0.0,
    val adsIncomeBdt: Double = 0.0,
    val liveIncomeBdt: Double = 0.0,
    val perVideoBreakdown: List<PerVideoIncomeItem> = emptyList(),
    val dailyBreakdown: List<DailyIncomePoint> = emptyList(),
    val monthlyBreakdown: List<MonthlyIncomePoint> = emptyList(),
    val previousMonthLabel: String = "",
    val previousMonthIncomeBdt: Double = 0.0,
    val previousMonthPaidBdt: Double = 0.0
)

data class OwnerPaymentOverview(
    val totalCreators: Int = 0,
    val monetizedChannelsCount: Int = 0,
    val totalCreatorIncomeBdt: Double = 0.0,
    val currentMonthTotalIncomeBdt: Double = 0.0,
    val totalPayableBdt: Double = 0.0,
    val alreadyPaidBdt: Double = 0.0,
    val pendingDuesBdt: Double = 0.0,
    val nextMonthlyPayoutEstimateBdt: Double = 0.0,
    val openComplaintsCount: Int = 0,
    val pendingVerificationsCount: Int = 0,
    val pendingChangeRequestsCount: Int = 0
)

data class CreatorPayoutSummaryRow(
    val channelId: String,
    val ownerUserId: String,
    val channelName: String,
    val ownerName: String,
    val isMonetized: Boolean,
    val totalIncomeBdt: Double,
    val currentMonthIncomeBdt: Double,
    val previousMonthIncomeBdt: Double,
    val approvedIncomeBdt: Double,
    val pendingDuesBdt: Double,
    val alreadyPaidBdt: Double,
    val selectedMethodLabel: String,
    val accountVerificationStatus: PaymentAccountVerificationStatus?,
    val hasPendingAccountChange: Boolean,
    val latestPayoutStatus: CreatorPayoutStatus?,
    val latestBillingMonthKey: String
)
