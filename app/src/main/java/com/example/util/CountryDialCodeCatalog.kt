package com.example.util

import android.content.Context
import android.os.Build
import java.util.Locale

data class CountryDialCodeEntry(
    val isoCode: String,
    val nameBn: String,
    val nameEn: String,
    val dialCode: String,
    val flagEmoji: String
) {
    fun localizedName(languageCode: String): String {
        val cleanLang = languageCode.trim().lowercase()
        if (cleanLang == "bn") return nameBn
        if (cleanLang == "en") return nameEn
        val targetLocale = Locale.forLanguageTag(cleanLang)
        val localized = Locale.Builder().setRegion(isoCode).build().getDisplayCountry(targetLocale)
        return localized.takeIf { it.isNotBlank() && !it.equals(isoCode, ignoreCase = true) } ?: nameEn
    }
}

object CountryDialCodeCatalog {
    val entries: List<CountryDialCodeEntry> = listOf(
        CountryDialCodeEntry("BD", "বাংলাদেশ", "Bangladesh", "+880", "\uD83C\uDDE7\uD83C\uDDE9"),
        CountryDialCodeEntry("IN", "ভারত", "India", "+91", "\uD83C\uDDEE\uD83C\uDDF3"),
        CountryDialCodeEntry("US", "যুক্তরাষ্ট্র", "United States", "+1", "\uD83C\uDDFA\uD83C\uDDF8"),
        CountryDialCodeEntry("GB", "যুক্তরাজ্য", "United Kingdom", "+44", "\uD83C\uDDEC\uD83C\uDDE7"),
        CountryDialCodeEntry("SA", "সৌদি আরব", "Saudi Arabia", "+966", "\uD83C\uDDF8\uD83C\uDDE6"),
        CountryDialCodeEntry("AE", "সংযুক্ত আরব আমিরাত", "United Arab Emirates", "+971", "\uD83C\uDDE6\uD83C\uDDEA"),
        CountryDialCodeEntry("MY", "মালয়েশিয়া", "Malaysia", "+60", "\uD83C\uDDF2\uD83C\uDDFE"),
        CountryDialCodeEntry("SG", "সিঙ্গাপুর", "Singapore", "+65", "\uD83C\uDDF8\uD83C\uDDEC"),
        CountryDialCodeEntry("PK", "পাকিস্তান", "Pakistan", "+92", "\uD83C\uDDF5\uD83C\uDDF0"),
        CountryDialCodeEntry("QA", "কাতার", "Qatar", "+974", "\uD83C\uDDF6\uD83C\uDDE6"),
        CountryDialCodeEntry("KW", "কুয়েত", "Kuwait", "+965", "\uD83C\uDDF0\uD83C\uDDFC"),
        CountryDialCodeEntry("OM", "ওমান", "Oman", "+968", "\uD83C\uDDF4\uD83C\uDDF2"),
        CountryDialCodeEntry("BH", "বাহরাইন", "Bahrain", "+973", "\uD83C\uDDE7\uD83C\uDDED"),
        CountryDialCodeEntry("CA", "কানাডা", "Canada", "+1", "\uD83C\uDDE8\uD83C\uDDE6"),
        CountryDialCodeEntry("AU", "অস্ট্রেলিয়া", "Australia", "+61", "\uD83C\uDDE6\uD83C\uDDFA"),
        CountryDialCodeEntry("DE", "জার্মানি", "Germany", "+49", "\uD83C\uDDE9\uD83C\uDDEA"),
        CountryDialCodeEntry("FR", "ফ্রান্স", "France", "+33", "\uD83C\uDDEB\uD83C\uDDF7"),
        CountryDialCodeEntry("IT", "ইতালি", "Italy", "+39", "\uD83C\uDDEE\uD83C\uDDF9"),
        CountryDialCodeEntry("ES", "স্পেন", "Spain", "+34", "\uD83C\uDDEA\uD83C\uDDF8"),
        CountryDialCodeEntry("NL", "নেদারল্যান্ডস", "Netherlands", "+31", "\uD83C\uDDF3\uD83C\uDDF1"),
        CountryDialCodeEntry("TR", "তুরস্ক", "Turkey", "+90", "\uD83C\uDDF9\uD83C\uDDF7"),
        CountryDialCodeEntry("JP", "জাপান", "Japan", "+81", "\uD83C\uDDEF\uD83C\uDDF5"),
        CountryDialCodeEntry("KR", "দক্ষিণ কোরিয়া", "South Korea", "+82", "\uD83C\uDDF0\uD83C\uDDF7"),
        CountryDialCodeEntry("CN", "চীন", "China", "+86", "\uD83C\uDDE8\uD83C\uDDF3"),
        CountryDialCodeEntry("TH", "থাইল্যান্ড", "Thailand", "+66", "\uD83C\uDDF9\uD83C\uDDED"),
        CountryDialCodeEntry("ID", "ইন্দোনেশিয়া", "Indonesia", "+62", "\uD83C\uDDEE\uD83C\uDDE9"),
        CountryDialCodeEntry("VN", "ভিয়েতনাম", "Vietnam", "+84", "\uD83C\uDDFB\uD83C\uDDF3"),
        CountryDialCodeEntry("PH", "ফিলিপাইন", "Philippines", "+63", "\uD83C\uDDF5\uD83C\uDDED"),
        CountryDialCodeEntry("NP", "নেপাল", "Nepal", "+977", "\uD83C\uDDF3\uD83C\uDDF5"),
        CountryDialCodeEntry("LK", "শ্রীলঙ্কা", "Sri Lanka", "+94", "\uD83C\uDDF1\uD83C\uDDF0"),
        CountryDialCodeEntry("MV", "মালদ্বীপ", "Maldives", "+960", "\uD83C\uDDF2\uD83C\uDDFB"),
        CountryDialCodeEntry("BT", "ভুটান", "Bhutan", "+975", "\uD83C\uDDE7\uD83C\uDDF9"),
        CountryDialCodeEntry("EG", "মিশর", "Egypt", "+20", "\uD83C\uDDEA\uD83C\uDDEC"),
        CountryDialCodeEntry("NG", "নাইজেরিয়া", "Nigeria", "+234", "\uD83C\uDDF3\uD83C\uDDEC"),
        CountryDialCodeEntry("ZA", "দক্ষিণ আফ্রিকা", "South Africa", "+27", "\uD83C\uDDFF\uD83C\uDDE6"),
        CountryDialCodeEntry("BR", "ব্রাজিল", "Brazil", "+55", "\uD83C\uDDE7\uD83C\uDDF7"),
        CountryDialCodeEntry("MX", "মেক্সিকো", "Mexico", "+52", "\uD83C\uDDF2\uD83C\uDDFD"),
        CountryDialCodeEntry("AR", "আর্জেন্টিনা", "Argentina", "+54", "\uD83C\uDDE6\uD83C\uDDF7"),
        CountryDialCodeEntry("RU", "রাশিয়া", "Russia", "+7", "\uD83C\uDDF7\uD83C\uDDFA"),
        CountryDialCodeEntry("CH", "সুইজারল্যান্ড", "Switzerland", "+41", "\uD83C\uDDE8\uD83C\uDDED"),
        CountryDialCodeEntry("SE", "সুইডেন", "Sweden", "+46", "\uD83C\uDDF8\uD83C\uDDEA"),
        CountryDialCodeEntry("NO", "নরওয়ে", "Norway", "+47", "\uD83C\uDDF3\uD83C\uDDF4"),
        CountryDialCodeEntry("DK", "ডেনমার্ক", "Denmark", "+45", "\uD83C\uDDE9\uD83C\uDDF0"),
        CountryDialCodeEntry("NZ", "নিউজিল্যান্ড", "New Zealand", "+64", "\uD83C\uDDF3\uD83C\uDDFF"),
        CountryDialCodeEntry("IE", "আয়ারল্যান্ড", "Ireland", "+353", "\uD83C\uDDEE\uD83C\uDDEA"),
        CountryDialCodeEntry("PT", "পর্তুগাল", "Portugal", "+351", "\uD83C\uDDF5\uD83C\uDDF9"),
        CountryDialCodeEntry("PL", "পোল্যান্ড", "Poland", "+48", "\uD83C\uDDF5\uD83C\uDDF1")
    )

    val bangladeshEntry: CountryDialCodeEntry
        get() = entries.first()

    fun findByIso(isoCode: String): CountryDialCodeEntry? {
        val clean = isoCode.trim().uppercase()
        if (clean.isBlank()) return null
        return entries.firstOrNull { it.isoCode == clean }
    }

    fun findByDialCode(rawDialCode: String): CountryDialCodeEntry? {
        val normalized = normalizeDialCodeOrNull(rawDialCode) ?: return null
        return entries.firstOrNull { it.dialCode == normalized }
    }

    @Suppress("DEPRECATION")
    fun detectDeviceLocale(context: Context? = null): Locale {
        if (context != null) {
            val config = context.resources?.configuration
            if (config != null) {
                val loc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    if (!config.locales.isEmpty) config.locales[0] else null
                } else {
                    config.locale
                }
                if (loc != null) return loc
            }
        }
        return Locale.getDefault()
    }

    fun detectDefaultEntry(
        context: Context? = null,
        explicitLocale: Locale? = null
    ): CountryDialCodeEntry {
        val locale = explicitLocale ?: detectDeviceLocale(context)
        val country = locale.country.trim().uppercase()
        findByIso(country)?.let { return it }
        if (locale.language.trim().lowercase() == "bn") {
            return bangladeshEntry
        }
        return bangladeshEntry
    }

    fun sanitizeDialCodeInput(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val digits = trimmed.filter { it.isDigit() }.take(4)
        return when {
            digits.isEmpty() && trimmed.startsWith("+") -> "+"
            digits.isEmpty() -> ""
            else -> "+$digits"
        }
    }

    fun normalizeDialCodeOrNull(raw: String): String? {
        val digits = raw.filter { it.isDigit() }.take(4)
        if (digits.isEmpty()) return null
        return "+$digits"
    }

    fun normalizeDialCodeForSubmit(raw: String, fallback: String = "+880"): String {
        return normalizeDialCodeOrNull(raw) ?: fallback
    }

    fun combinePhoneWithDialCode(dialCodeRaw: String, mobileRaw: String): String {
        val trimmedMobile = mobileRaw.trim()
        if (trimmedMobile.startsWith("+")) {
            val digits = trimmedMobile.filter { it.isDigit() }
            return if (digits.isNotEmpty()) "+$digits" else ""
        }
        val cleanDial = normalizeDialCodeForSubmit(dialCodeRaw)
        val dialDigits = cleanDial.drop(1)
        var localDigits = trimmedMobile.filter { it.isDigit() }
        if (localDigits.isEmpty()) return ""

        // Avoid double dialing code if user pasted dial code without leading '+'
        if (localDigits.startsWith(dialDigits) && localDigits.length > dialDigits.length + 6) {
            localDigits = localDigits.removePrefix(dialDigits)
        }
        // Standard E.164 normalization for Bangladesh trunk '0' (e.g. 017... -> +88017...)
        if (cleanDial == "+880" && localDigits.startsWith("0") && localDigits.length >= 10) {
            localDigits = localDigits.drop(1)
        }
        return "$cleanDial$localDigits"
    }

    fun search(query: String): List<CountryDialCodeEntry> {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return entries
        return entries.filter { entry ->
            entry.nameEn.lowercase().contains(clean) ||
                entry.nameBn.lowercase().contains(clean) ||
                entry.isoCode.lowercase().contains(clean) ||
                entry.dialCode.lowercase().contains(clean)
        }
    }
}
