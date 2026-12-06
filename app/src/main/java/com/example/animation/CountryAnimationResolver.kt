package com.example.animation

import android.content.Context
import android.telephony.TelephonyManager
import com.example.data.local.CountryAnimationEventEntity
import com.example.model.YouDvdAnimationSettingsState
import com.example.model.YouDvdAnimationStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class SupportedCountrySpec(
    val code: String,
    val nameEn: String,
    val nameBn: String,
    val flagEmoji: String
) {
    fun displayName(isBn: Boolean): String = if (isBn) nameBn else nameEn
}

object SupportedCountryCatalog {
    val countries: List<SupportedCountrySpec> = listOf(
        SupportedCountrySpec("BD", "Bangladesh", "বাংলাদেশ", "\uD83C\uDDE7\uD83C\uDDE9"),
        SupportedCountrySpec("US", "USA", "যুক্তরাষ্ট্র", "\uD83C\uDDFA\uD83C\uDDF8"),
        SupportedCountrySpec("GB", "UK", "যুক্তরাজ্য", "\uD83C\uDDEC\uD83C\uDDE7"),
        SupportedCountrySpec("IN", "India", "ভারত", "\uD83C\uDDEE\uD83C\uDDF3"),
        SupportedCountrySpec("SA", "Saudi Arabia", "সৌদি আরব", "\uD83C\uDDF8\uD83C\uDDE6"),
        SupportedCountrySpec("AE", "UAE", "সংযুক্ত আরব আমিরাত", "\uD83C\uDDE6\uD83C\uDDEA"),
        SupportedCountrySpec("MY", "Malaysia", "মালয়েশিয়া", "\uD83C\uDDF2\uD83C\uDDFE"),
        SupportedCountrySpec("CA", "Canada", "কানাডা", "\uD83C\uDDE8\uD83C\uDDE6"),
        SupportedCountrySpec("AU", "Australia", "অস্ট্রেলিয়া", "\uD83C\uDDE6\uD83C\uDDFA"),
        SupportedCountrySpec("OTHERS", "Others", "অন্যান্য দেশ", "\uD83C\uDF10")
    )

    fun findByCode(code: String?): SupportedCountrySpec {
        val normalized = normalizeCountryCode(code)
        return countries.firstOrNull { it.code.equals(normalized, ignoreCase = true) }
            ?: countries.last()
    }

    fun normalizeCountryCode(raw: String?): String {
        val clean = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
        if (clean.isBlank()) return "OTHERS"
        if (clean == "UK") return "GB"
        if (clean == "GLOBAL" || clean == "OTHER" || clean == "ALL") return "OTHERS"
        return clean
    }
}

data class CountryFestivalPreset(
    val id: String,
    val countryCode: String,
    val eventNameEn: String,
    val eventNameBn: String,
    val defaultDaysSpan: Int = 3
)

object CountryFestivalCatalog {
    val presets: List<CountryFestivalPreset> = listOf(
        CountryFestivalPreset("eid_bd", "BD", "Eid-ul-Fitr", "ঈদুল ফিতর", 3),
        CountryFestivalPreset("ind_bd", "BD", "Independence Day (26 Mar)", "স্বাধীনতা দিবস (২৬ মার্চ)", 1),
        CountryFestivalPreset("vic_bd", "BD", "Victory Day (16 Dec)", "বিজয় দিবস (১৬ ডিসেম্বর)", 1),
        CountryFestivalPreset("jul4_us", "US", "Independence Day (04 Jul)", "স্বাধীনতা দিবস (৪ জুলাই)", 1),
        CountryFestivalPreset("xmas_uk", "GB", "Christmas", "ক্রিসমাস / বড়দিন", 3),
        CountryFestivalPreset("new_year_all", "OTHERS", "New Year", "নববর্ষ / নিউ ইয়ার", 2)
    )
}

enum class CountryEventMediaType(val code: String, val badgeLabel: String) {
    IMAGE("IMAGE", "IMG"),
    GIF("GIF", "GIF"),
    VIDEO("VIDEO", "MP4");

    companion object {
        fun detect(uriOrPath: String, mimeType: String? = null): CountryEventMediaType {
            val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
            val cleanUri = uriOrPath.substringBefore('?').lowercase(Locale.ROOT)
            return when {
                mime.contains("video") || cleanUri.endsWith(".mp4") || cleanUri.endsWith(".mov") || cleanUri.endsWith(".webm") -> VIDEO
                mime.contains("gif") || cleanUri.endsWith(".gif") -> GIF
                else -> IMAGE
            }
        }

        fun fromCode(code: String): CountryEventMediaType =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: IMAGE
    }
}

sealed interface ResolvedOpeningAnimation {
    val durationMs: Int

    data class CountryEventAnimation(
        val event: CountryAnimationEventEntity,
        override val durationMs: Int
    ) : ResolvedOpeningAnimation

    data class CustomUploadedAnimation(
        val mediaUri: String,
        val mediaType: CountryEventMediaType,
        override val durationMs: Int,
        val customLogoUri: String
    ) : ResolvedOpeningAnimation

    data class StandardLogoAnimation(
        val style: YouDvdAnimationStyle,
        override val durationMs: Int,
        val customLogoUri: String
    ) : ResolvedOpeningAnimation
}

data class ResolvedBrandLogo(
    val activeLogoUri: String,
    val isFestivalOverride: Boolean,
    val festivalEventName: String = "",
    val festivalCountryCode: String = "",
    val expiresAtMs: Long = 0L
)

object CountryAnimationResolver {

    /**
     * Detects viewer ISO-3166 alpha-2 country code cleanly using Telephony network/SIM country
     * with Locale fallback (no location permission required).
     */
    fun detectViewerCountryCode(context: Context, overrideCountryCode: String? = null): String {
        if (!overrideCountryCode.isNullOrBlank()) {
            return SupportedCountryCatalog.normalizeCountryCode(overrideCountryCode)
        }
        val telephonyCode = runCatching {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val network = tm?.networkCountryIso?.trim().orEmpty()
            val sim = tm?.simCountryIso?.trim().orEmpty()
            network.ifBlank { sim }
        }.getOrDefault("")
        if (telephonyCode.length == 2) {
            return SupportedCountryCatalog.normalizeCountryCode(telephonyCode)
        }
        val localeCountry = Locale.getDefault().country.trim()
        if (localeCountry.length == 2) {
            return SupportedCountryCatalog.normalizeCountryCode(localeCountry)
        }
        return "OTHERS"
    }

    /**
     * Finds the highest-priority currently active event for [viewerCountryCode] at [nowMs].
     * Strictly enforces country isolation: an event targeting country X will NEVER apply to
     * country Y unless [CountryAnimationEventEntity.allowOtherCountries] is true or countryCode == "OTHERS".
     */
    fun findBestActiveEventForCountry(
        viewerCountryCode: String,
        events: List<CountryAnimationEventEntity>,
        nowMs: Long,
        requireAnimationMedia: Boolean = false
    ): CountryAnimationEventEntity? {
        val viewerIso = SupportedCountryCatalog.normalizeCountryCode(viewerCountryCode)
        val activeAtNow = events.filter { event ->
            event.isEnabled &&
                (!requireAnimationMedia || event.mediaUri.isNotBlank()) &&
                nowMs in event.startAtMs..event.endAtMs
        }

        val exactMatch = activeAtNow
            .filter { SupportedCountryCatalog.normalizeCountryCode(it.countryCode) == viewerIso }
            .sortedWith(
                compareBy<CountryAnimationEventEntity> { (it.endAtMs - it.startAtMs).coerceAtLeast(0L) }
                    .thenByDescending { it.updatedAtMs }
            )
            .firstOrNull()

        if (exactMatch != null) return exactMatch

        return activeAtNow
            .filter {
                it.allowOtherCountries ||
                    SupportedCountryCatalog.normalizeCountryCode(it.countryCode) == "OTHERS"
            }
            .sortedWith(
                compareBy<CountryAnimationEventEntity> {
                    if (SupportedCountryCatalog.normalizeCountryCode(it.countryCode) == "OTHERS") 0 else 1
                }.thenByDescending { it.updatedAtMs }
            )
            .firstOrNull()
    }

    /**
     * Resolves which opening animation should play for [viewerCountryCode] at [nowMs].
     */
    fun resolveActiveOpeningAnimation(
        viewerCountryCode: String,
        events: List<CountryAnimationEventEntity>,
        nowMs: Long,
        settings: YouDvdAnimationSettingsState
    ): ResolvedOpeningAnimation {
        val activeEvent = findBestActiveEventForCountry(
            viewerCountryCode = viewerCountryCode,
            events = events,
            nowMs = nowMs,
            requireAnimationMedia = true
        )
        if (activeEvent != null) {
            return ResolvedOpeningAnimation.CountryEventAnimation(
                event = activeEvent,
                durationMs = settings.animationDurationMs
            )
        }

        val effectiveLogo = resolveEffectiveBrandLogo(
            viewerCountryCode = viewerCountryCode,
            events = events,
            nowMs = nowMs,
            settings = settings
        ).activeLogoUri

        if (settings.hasCustomUploadedAnimation) {
            return ResolvedOpeningAnimation.CustomUploadedAnimation(
                mediaUri = settings.customUploadedAnimationUri,
                mediaType = CountryEventMediaType.fromCode(settings.customUploadedAnimationType),
                durationMs = settings.animationDurationMs,
                customLogoUri = effectiveLogo
            )
        }

        return ResolvedOpeningAnimation.StandardLogoAnimation(
            style = settings.activeStyle,
            durationMs = settings.animationDurationMs,
            customLogoUri = effectiveLogo
        )
    }

    /**
     * Resolves the effective brand logo for [viewerCountryCode] at [nowMs].
     * When a scheduled country festival has a festival logo and is currently active, returns it;
     * when the festival expires or is turned off, automatically reverts to [settings.activeCustomLogoUri].
     */
    fun resolveEffectiveBrandLogo(
        viewerCountryCode: String,
        events: List<CountryAnimationEventEntity>,
        nowMs: Long,
        settings: YouDvdAnimationSettingsState
    ): ResolvedBrandLogo {
        val activeEventWithLogo = findBestActiveEventForCountry(
            viewerCountryCode = viewerCountryCode,
            events = events.filter { it.eventLogoUri.isNotBlank() },
            nowMs = nowMs,
            requireAnimationMedia = false
        )
        return if (activeEventWithLogo != null) {
            ResolvedBrandLogo(
                activeLogoUri = activeEventWithLogo.eventLogoUri,
                isFestivalOverride = true,
                festivalEventName = activeEventWithLogo.eventName,
                festivalCountryCode = activeEventWithLogo.countryCode,
                expiresAtMs = activeEventWithLogo.endAtMs
            )
        } else {
            ResolvedBrandLogo(
                activeLogoUri = settings.activeCustomLogoUri,
                isFestivalOverride = false
            )
        }
    }

    /**
     * Computes the earliest upcoming schedule boundary (startAtMs or endAtMs + 1) after [nowMs]
     * so UI/Repository schedulers automatically re-evaluate on festival transition.
     */
    fun nextScheduleBoundaryMs(
        events: List<CountryAnimationEventEntity>,
        nowMs: Long
    ): Long? {
        return events.filter { it.isEnabled }
            .flatMap { listOf(it.startAtMs, it.endAtMs + 1L) }
            .filter { it > nowMs }
            .minOrNull()
    }

    fun formatDateTimeInput(epochMs: Long): Pair<String, String> {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
        val dt = Date(epochMs)
        return dateFmt.format(dt) to timeFmt.format(dt)
    }

    fun parseDateTimeInputToEpochMs(
        dateStr: String,
        timeStr: String,
        defaultSecond: Int = 0
    ): Long? {
        val cleanDate = dateStr.trim()
        val cleanTime = timeStr.trim().ifBlank { if (defaultSecond >= 59) "23:59" else "00:00" }
        val dateParts = cleanDate.split("-")
        val timeParts = cleanTime.split(":")
        if (dateParts.size != 3 || timeParts.size < 2) return null
        val y = dateParts[0].toIntOrNull() ?: return null
        val m = dateParts[1].toIntOrNull() ?: return null
        val d = dateParts[2].toIntOrNull() ?: return null
        val hh = timeParts[0].toIntOrNull() ?: return null
        val mm = timeParts[1].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31 || hh !in 0..23 || mm !in 0..59) return null
        return Calendar.getInstance(TimeZone.getDefault()).apply {
            isLenient = false
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, d)
            set(Calendar.HOUR_OF_DAY, hh)
            set(Calendar.MINUTE, mm)
            set(Calendar.SECOND, defaultSecond.coerceIn(0, 59))
            set(Calendar.MILLISECOND, if (defaultSecond >= 59) 999 else 0)
        }.runCatching { timeInMillis }.getOrNull()
    }

    fun formatEventDateRange(startAtMs: Long, endAtMs: Long, isBn: Boolean): String {
        val locale = if (isBn) Locale("bn", "BD") else Locale.US
        val dayFmt = SimpleDateFormat("dd MMM", locale)
        val fullFmt = SimpleDateFormat("dd MMM HH:mm", locale)
        val startCal = Calendar.getInstance().apply { timeInMillis = startAtMs }
        val endCal = Calendar.getInstance().apply { timeInMillis = endAtMs }
        val sameDay = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
            startCal.get(Calendar.DAY_OF_YEAR) == endCal.get(Calendar.DAY_OF_YEAR)
        return if (sameDay) {
            dayFmt.format(Date(startAtMs))
        } else if (startCal.get(Calendar.MONTH) == endCal.get(Calendar.MONTH) &&
            startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR)
        ) {
            val startDay = SimpleDateFormat("dd", locale).format(Date(startAtMs))
            val endDayMonth = SimpleDateFormat("dd MMM", locale).format(Date(endAtMs))
            "$startDay–$endDayMonth"
        } else {
            "${fullFmt.format(Date(startAtMs))} – ${fullFmt.format(Date(endAtMs))}"
        }
    }
}
