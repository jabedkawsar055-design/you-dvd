package com.example.util

import com.example.data.local.GeoAdminUnitEntity
import com.example.data.local.GeoCountryEntity
import java.util.Locale

data class CountryGeoProfile(
    val isoCode: String,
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
    val divisionLabelBn: String = "বিভাগ / রাজ্য",
    val divisionLabelEn: String = "Division / State",
    val districtLabelBn: String = "জেলা / শহর",
    val districtLabelEn: String = "District / City",
    val thanaLabelBn: String = "থানা / স্থানীয় এলাকা",
    val thanaLabelEn: String = "Thana / Local Area",
    val postOfficeLabelBn: String = "পোস্ট অফিস",
    val postOfficeLabelEn: String = "Post Office",
    val postalCodeLabelBn: String = "পোস্টাল কোড",
    val postalCodeLabelEn: String = "Postal Code",
    val hasNidSystem: Boolean = true,
    val acceptedDocTypesCsv: String = "NID,PASSPORT,DRIVERS_LICENSE",
    val idGuidanceBn: String = "জাতীয় পরিচয়পত্র (NID), পাসপোর্ট বা ড্রাইভিং লাইসেন্স গ্রহণযোগ্য।",
    val idGuidanceEn: String = "National ID (NID), Passport, or Driver's License accepted."
)

/**
 * Provides all world ISO-3166 countries with Bengali & English labels, dial codes, nationalities,
 * country-specific government ID rules, and rich offline/Room-seeded hierarchical administrative units.
 */
object GeoAddressCatalog {

    private val priorityIsoOrder = listOf(
        "BD", "IN", "US", "GB", "SA", "AE", "MY", "SG", "PK", "QA", "KW", "OM", "BH", "CA", "AU", "DE", "JP"
    )

    private val extraDialCodes = mapOf(
        "AF" to "+93", "AL" to "+355", "DZ" to "+213", "AT" to "+43", "AZ" to "+994",
        "BE" to "+32", "BG" to "+359", "KH" to "+855", "CL" to "+56", "CO" to "+57",
        "HR" to "+385", "CZ" to "+420", "FI" to "+358", "GR" to "+30", "HK" to "+852",
        "HU" to "+36", "IS" to "+354", "IR" to "+98", "IQ" to "+964", "IL" to "+972",
        "JO" to "+962", "KZ" to "+7", "KE" to "+254", "LB" to "+961", "LY" to "+218",
        "MA" to "+212", "MM" to "+95", "NZ" to "+64", "PE" to "+51", "RO" to "+40",
        "RS" to "+381", "SK" to "+421", "SI" to "+386", "SD" to "+249", "SY" to "+963",
        "TW" to "+886", "TZ" to "+255", "TN" to "+216", "UA" to "+380", "UZ" to "+998",
        "YE" to "+967", "ZW" to "+263"
    )

    private val extraBengaliNames = mapOf(
        "AF" to "আফগানিস্তান", "AT" to "অস্ট্রিয়া", "BE" to "বেলজিয়াম", "CL" to "চিলি",
        "CO" to "কলম্বিয়া", "CZ" to "চেক প্রজাতন্ত্র", "FI" to "ফিনল্যান্ড", "GR" to "গ্রিস",
        "HK" to "হংকং", "HU" to "হাঙ্গেরি", "IR" to "ইরান", "IQ" to "ইরাক",
        "JO" to "জর্ডান", "KE" to "কেনিয়া", "LB" to "লেবানন", "MA" to "মরক্কো",
        "MM" to "মিয়ানমার", "PE" to "পেরু", "RO" to "রোমানিয়া", "TW" to "তাইওয়ান",
        "UA" to "ইউক্রেন", "UZ" to "উজবেকিস্তান", "YE" to "ইয়েমেন"
    )

    private val countryNationalities = mapOf(
        "BD" to ("Bangladeshi" to "বাংলাদেশী"),
        "IN" to ("Indian" to "ভারতীয়"),
        "US" to ("American" to "মার্কিন"),
        "GB" to ("British" to "ব্রিটিশ"),
        "SA" to ("Saudi Arabian" to "সৌদি আরবীয়"),
        "AE" to ("Emirati" to "আমিরাতি"),
        "MY" to ("Malaysian" to "মালয়েশিয়ান"),
        "SG" to ("Singaporean" to "সিঙ্গাপুরি"),
        "PK" to ("Pakistani" to "পাকিস্তানি"),
        "CA" to ("Canadian" to "কানাডিয়ান"),
        "AU" to ("Australian" to "অস্ট্রেলিয়ান"),
        "DE" to ("German" to "জার্মান"),
        "JP" to ("Japanese" to "জাপানি"),
        "QA" to ("Qatari" to "কাতারি"),
        "KW" to ("Kuwaiti" to "কুয়েতি")
    )

    private fun isoToFlagEmoji(iso: String): String {
        val clean = iso.trim().uppercase()
        if (clean.length != 2) return "\uD83C\uDF10"
        val first = Character.codePointAt(clean, 0) - 'A'.code + 0x1F1E6
        val second = Character.codePointAt(clean, 1) - 'A'.code + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    val allCountries: List<CountryGeoProfile> by lazy {
        val dialMap = CountryDialCodeCatalog.entries.associateBy { it.isoCode }
        val bnLocale = Locale.forLanguageTag("bn")
        val enLocale = Locale.ENGLISH
        val isoCodes = Locale.getISOCountries().toList().sortedWith(
            compareBy<String>(
                { code -> priorityIsoOrder.indexOf(code).let { if (it == -1) Int.MAX_VALUE else it } },
                { code -> Locale("", code).getDisplayCountry(enLocale) }
            )
        )
        isoCodes.map { iso ->
            val dialEntry = dialMap[iso]
            val loc = Locale("", iso)
            val nameEn = dialEntry?.nameEn ?: loc.getDisplayCountry(enLocale).ifBlank { iso }
            val bnDisplay = loc.getDisplayCountry(bnLocale)
            val nameBn = dialEntry?.nameBn
                ?: extraBengaliNames[iso]
                ?: bnDisplay.takeIf { it.isNotBlank() && it != iso }
                ?: nameEn
            val flag = dialEntry?.flagEmoji ?: isoToFlagEmoji(iso)
            val dial = dialEntry?.dialCode ?: extraDialCodes[iso] ?: "+1"
            val natPair = countryNationalities[iso] ?: (nameEn to nameBn)

            buildCountryProfile(
                iso = iso,
                nameEn = nameEn,
                nameBn = nameBn,
                flag = flag,
                dial = dial,
                natEn = natPair.first,
                natBn = natPair.second
            )
        }
    }

    private fun buildCountryProfile(
        iso: String,
        nameEn: String,
        nameBn: String,
        flag: String,
        dial: String,
        natEn: String,
        natBn: String
    ): CountryGeoProfile {
        return when (iso) {
            "BD" -> CountryGeoProfile(
                isoCode = iso, nameEn = nameEn, nameBn = nameBn, flagEmoji = flag, dialCode = dial,
                nationalityEn = natEn, nationalityBn = natBn,
                hasDivisions = true, hasDistricts = true, hasThana = true, hasPostOffice = true, hasPostalCode = true,
                divisionLabelBn = "বিভাগ", divisionLabelEn = "Division",
                districtLabelBn = "জেলা / শহর", districtLabelEn = "District / City",
                thanaLabelBn = "থানা / উপজেলা", thanaLabelEn = "Thana / Upazila",
                postOfficeLabelBn = "পোস্ট অফিস", postOfficeLabelEn = "Post Office",
                postalCodeLabelBn = "পোস্টাল কোড", postalCodeLabelEn = "Postal Code",
                hasNidSystem = true,
                acceptedDocTypesCsv = "NID,PASSPORT,DRIVERS_LICENSE",
                idGuidanceBn = "বাংলাদেশ: জাতীয় পরিচয়পত্র (NID / Smart Card) অথবা পাসপোর্ট গ্রহণযোগ্য।",
                idGuidanceEn = "Bangladesh: National ID (NID / Smart Card) or Passport accepted."
            )
            "IN" -> CountryGeoProfile(
                isoCode = iso, nameEn = nameEn, nameBn = nameBn, flagEmoji = flag, dialCode = dial,
                nationalityEn = natEn, nationalityBn = natBn,
                divisionLabelBn = "রাজ্য / কেন্দ্রশাসিত অঞ্চল", divisionLabelEn = "State / UT",
                districtLabelBn = "জেলা / শহর", districtLabelEn = "District / City",
                thanaLabelBn = "তহসিল / ব্লক / থানা", thanaLabelEn = "Tehsil / Block",
                postOfficeLabelBn = "পোস্ট অফিস", postOfficeLabelEn = "Post Office",
                postalCodeLabelBn = "পিন কোড (PIN)", postalCodeLabelEn = "PIN Code",
                hasNidSystem = true,
                acceptedDocTypesCsv = "NATIONAL_ID,PASSPORT,DRIVERS_LICENSE",
                idGuidanceBn = "ভারত: আধার / ন্যাশনাল আইডি, পাসপোর্ট বা ড্রাইভিং লাইসেন্স দিন।",
                idGuidanceEn = "India: Aadhaar / National ID, Passport, or Driving Licence accepted."
            )
            "US" -> CountryGeoProfile(
                isoCode = iso, nameEn = nameEn, nameBn = nameBn, flagEmoji = flag, dialCode = dial,
                nationalityEn = natEn, nationalityBn = natBn,
                divisionLabelBn = "রাজ্য (State)", divisionLabelEn = "State",
                districtLabelBn = "কাউন্টি / শহর", districtLabelEn = "City / County",
                thanaLabelBn = "বরো / স্থানীয় এলাকা", thanaLabelEn = "District / Borough",
                postOfficeLabelBn = "পোস্ট অফিস / জোন", postOfficeLabelEn = "Postal Station",
                postalCodeLabelBn = "জিপ কোড (ZIP)", postalCodeLabelEn = "ZIP Code",
                hasNidSystem = false,
                acceptedDocTypesCsv = "PASSPORT,DRIVERS_LICENSE,NATIONAL_ID",
                idGuidanceBn = "যুক্তরাষ্ট্র: আলাদা NID নেই — পাসপোর্ট, ড্রাইভিং লাইসেন্স বা State ID গ্রহণযোগ্য।",
                idGuidanceEn = "USA: No single NID — Passport, Driver's License, or State ID accepted."
            )
            "GB" -> CountryGeoProfile(
                isoCode = iso, nameEn = nameEn, nameBn = nameBn, flagEmoji = flag, dialCode = dial,
                nationalityEn = natEn, nationalityBn = natBn,
                divisionLabelBn = "দেশ / অঞ্চল", divisionLabelEn = "Nation / Region",
                districtLabelBn = "কাউন্টি / শহর", districtLabelEn = "County / City",
                thanaLabelBn = "বরো / কাউন্সিল", thanaLabelEn = "Borough / Council",
                postOfficeLabelBn = "ডেলিভারি অফিস", postOfficeLabelEn = "Post Town",
                postalCodeLabelBn = "পোস্টকোড", postalCodeLabelEn = "Postcode",
                hasNidSystem = false,
                acceptedDocTypesCsv = "PASSPORT,DRIVERS_LICENSE,RESIDENCE_PERMIT",
                idGuidanceBn = "যুক্তরাজ্য: NID প্রযোজ্য নয় — পাসপোর্ট, ড্রাইভিং লাইসেন্স বা BRP গ্রহণযোগ্য।",
                idGuidanceEn = "UK: No national NID card — Passport, Driving Licence, or BRP accepted."
            )
            "SG" -> CountryGeoProfile(
                isoCode = iso, nameEn = nameEn, nameBn = nameBn, flagEmoji = flag, dialCode = dial,
                nationalityEn = natEn, nationalityBn = natBn,
                hasDivisions = false, hasDistricts = true, hasThana = false, hasPostOffice = false, hasPostalCode = true,
                districtLabelBn = "প্ল্যানিং এলাকা / জেলা", districtLabelEn = "Planning Area / District",
                postalCodeLabelBn = "পোস্টাল কোড (৬ সংখ্যা)", postalCodeLabelEn = "Postal Code",
                hasNidSystem = true,
                acceptedDocTypesCsv = "NATIONAL_ID,PASSPORT,RESIDENCE_PERMIT",
                idGuidanceBn = "সিঙ্গাপুর: বিভাগ/থানা প্রযোজ্য নয়। NRIC/FIN বা পাসপোর্ট ব্যবহার করুন।",
                idGuidanceEn = "Singapore: Division/Thana skipped. NRIC/FIN or Passport accepted."
            )
            "AE" -> CountryGeoProfile(
                isoCode = iso, nameEn = nameEn, nameBn = nameBn, flagEmoji = flag, dialCode = dial,
                nationalityEn = natEn, nationalityBn = natBn,
                hasDivisions = true, hasDistricts = true, hasThana = true, hasPostOffice = false, hasPostalCode = true,
                divisionLabelBn = "আমিরাত (Emirate)", divisionLabelEn = "Emirate",
                districtLabelBn = "শহর (City)", districtLabelEn = "City",
                thanaLabelBn = "এলাকা / কমিউনিটি", thanaLabelEn = "District / Area",
                postalCodeLabelBn = "পি.ও. বক্স / কোড", postalCodeLabelEn = "P.O. Box / Code",
                hasNidSystem = true,
                acceptedDocTypesCsv = "NATIONAL_ID,PASSPORT",
                idGuidanceBn = "আমিরাত: Emirates ID বা পাসপোর্ট গ্রহণযোগ্য।",
                idGuidanceEn = "UAE: Emirates ID or Passport accepted."
            )
            "SA" -> CountryGeoProfile(
                isoCode = iso, nameEn = nameEn, nameBn = nameBn, flagEmoji = flag, dialCode = dial,
                nationalityEn = natEn, nationalityBn = natBn,
                divisionLabelBn = "প্রদেশ / অঞ্চল", divisionLabelEn = "Province / Region",
                districtLabelBn = "শহর / গভর্নরেট", districtLabelEn = "City / Governorate",
                thanaLabelBn = "ডিস্ট্রিক্ট / পাড়া", thanaLabelEn = "District / Neighborhood",
                postOfficeLabelBn = "পোস্ট অফিস", postOfficeLabelEn = "Postal Branch",
                postalCodeLabelBn = "পোস্টাল কোড", postalCodeLabelEn = "Postal Code",
                hasNidSystem = true,
                acceptedDocTypesCsv = "NATIONAL_ID,PASSPORT,RESIDENCE_PERMIT",
                idGuidanceBn = "সৌদি আরব: National ID / Iqama বা পাসপোর্ট গ্রহণযোগ্য।",
                idGuidanceEn = "Saudi Arabia: National ID / Iqama or Passport accepted."
            )
            else -> CountryGeoProfile(
                isoCode = iso, nameEn = nameEn, nameBn = nameBn, flagEmoji = flag, dialCode = dial,
                nationalityEn = natEn, nationalityBn = natBn,
                hasNidSystem = true,
                acceptedDocTypesCsv = "NID,PASSPORT,NATIONAL_ID,DRIVERS_LICENSE",
                idGuidanceBn = "আপনার দেশের জাতীয় পরিচয়পত্র (NID/National ID), পাসপোর্ট বা ড্রাইভিং লাইসেন্স ব্যবহার করুন।",
                idGuidanceEn = "Use your country's National ID, Passport, or Driver's License."
            )
        }
    }

    fun findCountry(nameOrIso: String): CountryGeoProfile {
        val clean = nameOrIso.trim()
        if (clean.isBlank()) return allCountries.first()
        return allCountries.firstOrNull {
            it.isoCode.equals(clean, ignoreCase = true) ||
                it.nameEn.equals(clean, ignoreCase = true) ||
                it.nameBn.equals(clean, ignoreCase = true) ||
                clean.contains(it.nameEn, ignoreCase = true) ||
                clean.contains(it.nameBn, ignoreCase = true)
        } ?: allCountries.first()
    }

    fun searchCountries(query: String): List<CountryGeoProfile> {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return allCountries
        return allCountries.filter {
            it.nameEn.lowercase().contains(clean) ||
                it.nameBn.lowercase().contains(clean) ||
                it.isoCode.lowercase().contains(clean) ||
                it.dialCode.lowercase().contains(clean)
        }
    }

    fun toRoomCountryEntities(): List<GeoCountryEntity> = allCountries.map {
        GeoCountryEntity(
            isoCode = it.isoCode,
            nameEn = it.nameEn,
            nameBn = it.nameBn,
            flagEmoji = it.flagEmoji,
            dialCode = it.dialCode,
            nationalityEn = it.nationalityEn,
            nationalityBn = it.nationalityBn,
            hasDivisions = it.hasDivisions,
            hasDistricts = it.hasDistricts,
            hasThana = it.hasThana,
            hasPostOffice = it.hasPostOffice,
            hasPostalCode = it.hasPostalCode,
            divisionLabelBn = it.divisionLabelBn,
            divisionLabelEn = it.divisionLabelEn,
            districtLabelBn = it.districtLabelBn,
            districtLabelEn = it.districtLabelEn,
            thanaLabelBn = it.thanaLabelBn,
            thanaLabelEn = it.thanaLabelEn,
            postOfficeLabelBn = it.postOfficeLabelBn,
            postOfficeLabelEn = it.postOfficeLabelEn,
            postalCodeLabelBn = it.postalCodeLabelBn,
            postalCodeLabelEn = it.postalCodeLabelEn,
            hasNidSystem = it.hasNidSystem,
            acceptedDocTypesCsv = it.acceptedDocTypesCsv,
            idGuidanceBn = it.idGuidanceBn,
            idGuidanceEn = it.idGuidanceEn
        )
    }

    fun buildSeedAdminUnits(): List<GeoAdminUnitEntity> {
        val out = mutableListOf<GeoAdminUnitEntity>()
        fun addDiv(iso: String, id: String, en: String, bn: String) {
            out += GeoAdminUnitEntity(id = id, countryIso = iso, levelType = "DIVISION", parentId = "", nameEn = en, nameBn = bn)
        }
        fun addDist(iso: String, divId: String, id: String, en: String, bn: String) {
            out += GeoAdminUnitEntity(id = id, countryIso = iso, levelType = "DISTRICT", parentId = divId, nameEn = en, nameBn = bn)
        }
        fun addThana(iso: String, distId: String, id: String, en: String, bn: String) {
            out += GeoAdminUnitEntity(id = id, countryIso = iso, levelType = "THANA", parentId = distId, nameEn = en, nameBn = bn)
        }
        fun addPost(iso: String, thanaId: String, id: String, en: String, bn: String, postal: String) {
            out += GeoAdminUnitEntity(id = id, countryIso = iso, levelType = "POST_OFFICE", parentId = thanaId, nameEn = en, nameBn = bn, postalCode = postal)
        }

        // ==================== BANGLADESH (All 8 Divisions + All 64 Districts + Key Thanas & Post Offices) ====================
        val bdDivs = listOf(
            Triple("bd_div_dhaka", "Dhaka Division", "ঢাকা বিভাগ"),
            Triple("bd_div_chattogram", "Chattogram Division", "চট্টগ্রাম বিভাগ"),
            Triple("bd_div_rajshahi", "Rajshahi Division", "রাজশাহী বিভাগ"),
            Triple("bd_div_khulna", "Khulna Division", "খুলনা বিভাগ"),
            Triple("bd_div_sylhet", "Sylhet Division", "সিলেট বিভাগ"),
            Triple("bd_div_barishal", "Barishal Division", "বরিশাল বিভাগ"),
            Triple("bd_div_rangpur", "Rangpur Division", "রংপুর বিভাগ"),
            Triple("bd_div_mymensingh", "Mymensingh Division", "ময়মনসিংহ বিভাগ")
        )
        bdDivs.forEach { (id, en, bn) -> addDiv("BD", id, en, bn) }

        val bdDistrictsByDiv = mapOf(
            "bd_div_dhaka" to listOf(
                Triple("bd_dist_dhaka", "Dhaka", "ঢাকা"),
                Triple("bd_dist_gazipur", "Gazipur", "গাজীপুর"),
                Triple("bd_dist_narayanganj", "Narayanganj", "নারায়ণগঞ্জ"),
                Triple("bd_dist_tangail", "Tangail", "টাঙ্গাইল"),
                Triple("bd_dist_kishoreganj", "Kishoreganj", "কিশোরগঞ্জ"),
                Triple("bd_dist_manikganj", "Manikganj", "মানিকগঞ্জ"),
                Triple("bd_dist_munshiganj", "Munshiganj", "মুন্সীগঞ্জ"),
                Triple("bd_dist_narsingdi", "Narsingdi", "নরসিংদী"),
                Triple("bd_dist_faridpur", "Faridpur", "ফরিদপুর"),
                Triple("bd_dist_gopalganj", "Gopalganj", "গোপালগঞ্জ"),
                Triple("bd_dist_madaripur", "Madaripur", "মাদারীপুর"),
                Triple("bd_dist_rajbari", "Rajbari", "রাজবাড়ী"),
                Triple("bd_dist_shariatpur", "Shariatpur", "শরীয়তপুর")
            ),
            "bd_div_chattogram" to listOf(
                Triple("bd_dist_chattogram", "Chattogram", "চট্টগ্রাম"),
                Triple("bd_dist_coxsbazar", "Cox's Bazar", "কক্সবাজার"),
                Triple("bd_dist_cumilla", "Cumilla", "কুমিল্লা"),
                Triple("bd_dist_feni", "Feni", "ফেনী"),
                Triple("bd_dist_brahmanbaria", "Brahmanbaria", "ব্রাহ্মণবাড়িয়া"),
                Triple("bd_dist_chandpur", "Chandpur", "চাঁদপুর"),
                Triple("bd_dist_lakshmipur", "Lakshmipur", "লক্ষ্মীপুর"),
                Triple("bd_dist_noakhali", "Noakhali", "নোয়াখালী"),
                Triple("bd_dist_rangamati", "Rangamati", "রাঙ্গামাটি"),
                Triple("bd_dist_bandarban", "Bandarban", "বান্দরবান"),
                Triple("bd_dist_khagrachhari", "Khagrachhari", "খাগড়াছড়ি")
            ),
            "bd_div_rajshahi" to listOf(
                Triple("bd_dist_rajshahi", "Rajshahi", "রাজশাহী"),
                Triple("bd_dist_bogura", "Bogura", "বগুড়া"),
                Triple("bd_dist_pabna", "Pabna", "পাবনা"),
                Triple("bd_dist_sirajganj", "Sirajganj", "সিরাজগঞ্জ"),
                Triple("bd_dist_natore", "Natore", "নাটোর"),
                Triple("bd_dist_naogaon", "Naogaon", "নওগাঁ"),
                Triple("bd_dist_chapainawabganj", "Chapainawabganj", "চাঁপাইনবাবগঞ্জ"),
                Triple("bd_dist_joypurhat", "Joypurhat", "জয়পুরহাট")
            ),
            "bd_div_khulna" to listOf(
                Triple("bd_dist_khulna", "Khulna", "খুলনা"),
                Triple("bd_dist_jashore", "Jashore", "যশোর"),
                Triple("bd_dist_satkhira", "Satkhira", "সাতক্ষীরা"),
                Triple("bd_dist_bagerhat", "Bagerhat", "বাগেরহাট"),
                Triple("bd_dist_kushtia", "Kushtia", "কুষ্টিয়া"),
                Triple("bd_dist_jhenaidah", "Jhenaidah", "ঝিনাইদহ"),
                Triple("bd_dist_chuadanga", "Chuadanga", "চুয়াডাঙ্গা"),
                Triple("bd_dist_meherpur", "Meherpur", "মেহেরপুর"),
                Triple("bd_dist_magura", "Magura", "মাগুরা"),
                Triple("bd_dist_narail", "Narail", "নড়াইল")
            ),
            "bd_div_sylhet" to listOf(
                Triple("bd_dist_sylhet", "Sylhet", "সিলেট"),
                Triple("bd_dist_moulvibazar", "Moulvibazar", "মৌলভীবাজার"),
                Triple("bd_dist_habiganj", "Habiganj", "হবিগঞ্জ"),
                Triple("bd_dist_sunamganj", "Sunamganj", "সুনামগঞ্জ")
            ),
            "bd_div_barishal" to listOf(
                Triple("bd_dist_barishal", "Barishal", "বরিশাল"),
                Triple("bd_dist_patuakhali", "Patuakhali", "পটুয়াখালী"),
                Triple("bd_dist_bhola", "Bhola", "ভোলা"),
                Triple("bd_dist_pirojpur", "Pirojpur", "পিরোজপুর"),
                Triple("bd_dist_barguna", "Barguna", "বরগুনা"),
                Triple("bd_dist_jhalokati", "Jhalokati", "ঝালকাঠি")
            ),
            "bd_div_rangpur" to listOf(
                Triple("bd_dist_rangpur", "Rangpur", "রংপুর"),
                Triple("bd_dist_dinajpur", "Dinajpur", "দিনাজপুর"),
                Triple("bd_dist_bog_kurigram", "Kurigram", "কুড়িগ্রাম"),
                Triple("bd_dist_gaibandha", "Gaibandha", "গাইবান্ধা"),
                Triple("bd_dist_nilphamari", "Nilphamari", "নীলফামারী"),
                Triple("bd_dist_lalmonirhat", "Lalmonirhat", "লালমনিরহাট"),
                Triple("bd_dist_thakurgaon", "Thakurgaon", "ঠাকুরগাঁও"),
                Triple("bd_dist_panchagarh", "Panchagarh", "পঞ্চগড়")
            ),
            "bd_div_mymensingh" to listOf(
                Triple("bd_dist_mymensingh", "Mymensingh", "ময়মনসিংহ"),
                Triple("bd_dist_jamalpur", "Jamalpur", "জামালপুর"),
                Triple("bd_dist_netrokona", "Netrokona", "নেত্রকোনা"),
                Triple("bd_dist_sherpur", "Sherpur", "শেরপুর")
            )
        )
        bdDistrictsByDiv.forEach { (divId, districts) ->
            districts.forEach { (id, en, bn) -> addDist("BD", divId, id, en, bn) }
        }

        // Rich Thanas & Post Offices with accurate Postal Codes for Bangladesh
        val bdThanasAndPosts = listOf(
            // Dhaka District
            Triple("bd_dist_dhaka", "bd_th_dhanmondi", "Dhanmondi" to "ধানমন্ডি") to listOf(
                Triple("bd_po_dhanmondi", "Dhanmondi" to "ধানমন্ডি", "1209"),
                Triple("bd_po_zigatola", "Jigatola" to "জিগাতলা", "1209")
            ),
            Triple("bd_dist_dhaka", "bd_th_mirpur", "Mirpur" to "মিরপুর") to listOf(
                Triple("bd_po_mirpur_10", "Mirpur-10" to "মিরপুর-১০", "1216"),
                Triple("bd_po_mirpur_1", "Mirpur-1" to "মিরপুর-১", "1216")
            ),
            Triple("bd_dist_dhaka", "bd_th_uttara", "Uttara" to "উত্তরা") to listOf(
                Triple("bd_po_uttara_sec7", "Uttara Model Town" to "উত্তরা মডেল টাউন", "1230"),
                Triple("bd_po_airport_dhk", "Dhaka Airport" to "ঢাকা বিমানবন্দর", "1229")
            ),
            Triple("bd_dist_dhaka", "bd_th_gulshan", "Gulshan" to "গুলশান") to listOf(
                Triple("bd_po_gulshan", "Gulshan" to "গুলশান", "1212"),
                Triple("bd_po_banani", "Banani" to "বনানী", "1213")
            ),
            Triple("bd_dist_dhaka", "bd_th_mohammadpur", "Mohammadpur" to "মোহাম্মদপুর") to listOf(
                Triple("bd_po_mohammadpur", "Mohammadpur" to "মোহাম্মদপুর", "1207")
            ),
            Triple("bd_dist_dhaka", "bd_th_motijheel", "Motijheel" to "মতিঝিল") to listOf(
                Triple("bd_po_dhaka_gpo", "Dhaka GPO" to "ঢাকা জিপিও", "1000")
            ),
            Triple("bd_dist_dhaka", "bd_th_savar", "Savar" to "সাভার") to listOf(
                Triple("bd_po_savar", "Savar" to "সাভার", "1340"),
                Triple("bd_po_ashulia", "Ashulia" to "আশুলিয়া", "1341")
            ),
            Triple("bd_dist_dhaka", "bd_th_keraniganj", "Keraniganj" to "কেরানীগঞ্জ") to listOf(
                Triple("bd_po_keraniganj", "Keraniganj" to "কেরানীগঞ্জ", "1310")
            ),
            // Gazipur & Narayanganj
            Triple("bd_dist_gazipur", "bd_th_gazipur_sadar", "Gazipur Sadar" to "গাজীপুর সদর") to listOf(
                Triple("bd_po_gazipur", "Gazipur Head Post" to "গাজীপুর সদর", "1700"),
                Triple("bd_po_tongi", "Tongi" to "টঙ্গী", "1710")
            ),
            Triple("bd_dist_narayanganj", "bd_th_narayanganj_sadar", "Narayanganj Sadar" to "নারায়ণগঞ্জ সদর") to listOf(
                Triple("bd_po_narayanganj", "Narayanganj Sadar" to "নারায়ণগঞ্জ সদর", "1400")
            ),
            // Chattogram Division
            Triple("bd_dist_chattogram", "bd_th_ctg_kotwali", "Kotwali" to "কোতোয়ালি") to listOf(
                Triple("bd_po_ctg_gpo", "Chattogram GPO" to "চট্টগ্রাম জিপিও", "4000")
            ),
            Triple("bd_dist_chattogram", "bd_th_ctg_doublemooring", "Double Mooring / Agrabad" to "ডাবল মুরিং / আগ্রাবাদ") to listOf(
                Triple("bd_po_agrabad", "Agrabad" to "আগ্রাবাদ", "4100")
            ),
            Triple("bd_dist_chattogram", "bd_th_ctg_pahartali", "Pahartali" to "পাহাড়তলী") to listOf(
                Triple("bd_po_pahartali", "Pahartali" to "পাহাড়তলী", "4202")
            ),
            Triple("bd_dist_coxsbazar", "bd_th_cox_sadar", "Cox's Bazar Sadar" to "কক্সবাজার সদর") to listOf(
                Triple("bd_po_cox_sadar", "Cox's Bazar Sadar" to "কক্সবাজার সদর", "4700")
            ),
            Triple("bd_dist_cumilla", "bd_th_cumilla_sadar", "Adarsha Sadar" to "আদর্শ সদর") to listOf(
                Triple("bd_po_cumilla", "Cumilla Sadar" to "কুমিল্লা সদর", "3500")
            ),
            // Rajshahi Division
            Triple("bd_dist_rajshahi", "bd_th_raj_boalia", "Boalia" to "বোয়ালিয়া") to listOf(
                Triple("bd_po_raj_gpo", "Rajshahi GPO" to "রাজশাহী জিপিও", "6000")
            ),
            Triple("bd_dist_rajshahi", "bd_th_raj_motihar", "Motihar" to "মতিহার") to listOf(
                Triple("bd_po_raj_univ", "Rajshahi University" to "রাজশাহী বিশ্ববিদ্যালয়", "6205")
            ),
            Triple("bd_dist_bogura", "bd_th_bogura_sadar", "Bogura Sadar" to "বগুড়া সদর") to listOf(
                Triple("bd_po_bogura", "Bogura Head Post" to "বগুড়া সদর", "5800")
            ),
            // Khulna Division
            Triple("bd_dist_khulna", "bd_th_khl_sadar", "Khulna Sadar" to "খুলনা সদর") to listOf(
                Triple("bd_po_khl_gpo", "Khulna GPO" to "খুলনা জিপিও", "9000"),
                Triple("bd_po_sonadanga", "Sonadanga" to "সোনাডাঙ্গা", "9100")
            ),
            Triple("bd_dist_jashore", "bd_th_jashore_sadar", "Jashore Sadar" to "যশোর সদর") to listOf(
                Triple("bd_po_jashore", "Jashore Sadar" to "যশোর সদর", "7400")
            ),
            // Sylhet Division
            Triple("bd_dist_sylhet", "bd_th_syl_sadar", "Sylhet Sadar" to "সিলেট সদর") to listOf(
                Triple("bd_po_syl_gpo", "Sylhet GPO / Zindabazar" to "সিলেট জিপিও / জিন্দাবাজার", "3100"),
                Triple("bd_po_amberkhana", "Amberkhana" to "আম্বরখানা", "3100")
            ),
            Triple("bd_dist_sylhet", "bd_th_syl_beanibazar", "Beanibazar" to "বিয়ানীবাজার") to listOf(
                Triple("bd_po_beanibazar", "Beanibazar" to "বিয়ানীবাজার", "3170")
            ),
            // Barishal Division
            Triple("bd_dist_barishal", "bd_th_bar_sadar", "Barishal Sadar" to "বরিশাল সদর") to listOf(
                Triple("bd_po_bar_gpo", "Barishal GPO" to "বরিশাল জিপিও", "8200")
            ),
            // Rangpur Division
            Triple("bd_dist_rangpur", "bd_th_rng_sadar", "Rangpur Sadar" to "রংপুর সদর") to listOf(
                Triple("bd_po_rng_gpo", "Rangpur Head Post" to "রংপুর সদর", "5400")
            ),
            // Mymensingh Division
            Triple("bd_dist_mymensingh", "bd_th_mym_sadar", "Mymensingh Sadar" to "ময়মনসিংহ সদর") to listOf(
                Triple("bd_po_mym_gpo", "Mymensingh Head Post" to "ময়মনসিংহ সদর", "2200")
            )
        )
        bdThanasAndPosts.forEach { (thanaTuple, posts) ->
            val (distId, thanaId, namePair) = thanaTuple
            addThana("BD", distId, thanaId, namePair.first, namePair.second)
            posts.forEach { (poId, poNames, postal) ->
                addPost("BD", thanaId, poId, poNames.first, poNames.second, postal)
            }
        }
        // Ensure every remaining BD district has at least a Sadar Thana + Head Post Office seed so cascading never dead-ends
        val seededDistrictIds = bdThanasAndPosts.map { it.first.first }.toSet()
        bdDistrictsByDiv.values.flatten().forEach { (distId, en, bn) ->
            if (distId !in seededDistrictIds) {
                val thId = "${distId}_sadar_th"
                addThana("BD", distId, thId, "$en Sadar", "$bn সদর")
                addPost("BD", thId, "${distId}_sadar_po", "$en Head Post Office", "$bn প্রধান ডাকঘর", "")
            }
        }

        // ==================== INDIA ====================
        addDiv("IN", "in_wb", "West Bengal", "পশ্চিমবঙ্গ")
        addDiv("IN", "in_mh", "Maharashtra", "মহারাষ্ট্র")
        addDiv("IN", "in_dl", "Delhi", "দিল্লি")
        addDiv("IN", "in_ka", "Karnataka", "কর্ণাটক")
        addDiv("IN", "in_tn", "Tamil Nadu", "তামিলনাড়ু")

        addDist("IN", "in_wb", "in_wb_kolkata", "Kolkata", "কলকাতা")
        addDist("IN", "in_wb", "in_wb_howrah", "Howrah", "হাওড়া")
        addDist("IN", "in_mh", "in_mh_mumbai", "Mumbai", "মুম্বাই")
        addDist("IN", "in_dl", "in_dl_newdelhi", "New Delhi", "নয়াদিল্লি")
        addDist("IN", "in_ka", "in_ka_bengaluru", "Bengaluru", "বেঙ্গালুরু")
        addDist("IN", "in_tn", "in_tn_chennai", "Chennai", "চেন্নাই")

        addThana("IN", "in_wb_kolkata", "in_th_parkst", "Park Street / Central", "পার্ক স্ট্রিট")
        addPost("IN", "in_th_parkst", "in_po_kol_gpo", "Kolkata GPO", "কলকাতা জিপিও", "700001")
        addThana("IN", "in_wb_kolkata", "in_th_saltlake", "Bidhannagar (Salt Lake)", "সল্টলেক")
        addPost("IN", "in_th_saltlake", "in_po_saltlake", "Sech Bhawan PO", "সেচ ভবন পোস্ট অফিস", "700091")
        addThana("IN", "in_mh_mumbai", "in_th_andheri", "Andheri West", "আন্ধেরি ওয়েস্ট")
        addPost("IN", "in_th_andheri", "in_po_andheri", "Andheri PO", "আন্ধেরি পোস্ট অফিস", "400053")
        addThana("IN", "in_dl_newdelhi", "in_th_connaught", "Connaught Place", "কনট প্লেস")
        addPost("IN", "in_th_connaught", "in_po_nd_gpo", "New Delhi GPO", "নয়াদিল্লি জিপিও", "110001")

        // ==================== UNITED STATES ====================
        addDiv("US", "us_ny", "New York", "নিউ ইয়র্ক")
        addDiv("US", "us_ca", "California", "ক্যালিফোর্নিয়া")
        addDiv("US", "us_tx", "Texas", "টেক্সাস")
        addDiv("US", "us_fl", "Florida", "ফ্লোরিডা")

        addDist("US", "us_ny", "us_ny_nyc", "New York City", "নিউ ইয়র্ক সিটি")
        addDist("US", "us_ny", "us_ny_buffalo", "Buffalo", "বাফেলো")
        addDist("US", "us_ca", "us_ca_la", "Los Angeles", "লস অ্যাঞ্জেলেস")
        addDist("US", "us_ca", "us_ca_sf", "San Francisco", "সান ফ্রান্সিসকো")
        addDist("US", "us_tx", "us_tx_houston", "Houston", "হিউস্টন")
        addDist("US", "us_fl", "us_fl_miami", "Miami", "মিয়ামি")

        addThana("US", "us_ny_nyc", "us_th_queens", "Queens Borough", "কুইন্স")
        addPost("US", "us_th_queens", "us_po_jackson", "Jackson Heights Station", "জ্যাকসন হাইটস", "11372")
        addThana("US", "us_ny_nyc", "us_th_manhattan", "Manhattan", "ম্যানহাটন")
        addPost("US", "us_th_manhattan", "us_po_midtown", "Midtown Station", "মিডটাউন", "10001")
        addThana("US", "us_ca_la", "us_th_hollywood", "Hollywood", "হলিউড")
        addPost("US", "us_th_hollywood", "us_po_hollywood", "Hollywood Station", "হলিউড স্টেশন", "90028")

        // ==================== UNITED KINGDOM ====================
        addDiv("GB", "gb_eng", "England", "ইংল্যান্ড")
        addDiv("GB", "gb_sct", "Scotland", "স্কটল্যান্ড")
        addDiv("GB", "gb_wls", "Wales", "ওয়েলস")

        addDist("GB", "gb_eng", "gb_lon", "London", "লন্ডন")
        addDist("GB", "gb_eng", "gb_man", "Manchester", "ম্যানচেস্টার")
        addDist("GB", "gb_eng", "gb_bhm", "Birmingham", "বার্মিংহাম")
        addDist("GB", "gb_sct", "gb_edi", "Edinburgh", "এডিনবরা")

        addThana("GB", "gb_lon", "gb_th_tower", "Tower Hamlets", "টাওয়ার হ্যামলেটস")
        addPost("GB", "gb_th_tower", "gb_po_whitechapel", "Whitechapel / East London", "হোয়াইটচ্যাপেল", "E1 1AA")
        addThana("GB", "gb_lon", "gb_th_westminster", "Westminster", "ওয়েস্টমিনস্টার")
        addPost("GB", "gb_th_westminster", "gb_po_west", "Central London", "সেন্ট্রাল লন্ডন", "SW1A 1AA")

        // ==================== SAUDI ARABIA & UAE & SINGAPORE ====================
        addDiv("SA", "sa_ryd", "Riyadh Province", "রিয়াদ প্রদেশ")
        addDiv("SA", "sa_mkh", "Makkah Province", "মক্কা প্রদেশ")
        addDiv("SA", "sa_est", "Eastern Province", "পূর্ব প্রদেশ")
        addDist("SA", "sa_ryd", "sa_ryd_city", "Riyadh", "রিয়াদ")
        addDist("SA", "sa_mkh", "sa_jed_city", "Jeddah", "জেদ্দা")
        addDist("SA", "sa_mkh", "sa_mkh_city", "Makkah", "মক্কা")
        addThana("SA", "sa_ryd_city", "sa_th_olaya", "Al Olaya District", "আল ওলাইয়া")
        addPost("SA", "sa_th_olaya", "sa_po_ryd_main", "Riyadh Central", "রিয়াদ সেন্ট্রাল", "11564")
        addThana("SA", "sa_jed_city", "sa_th_balad", "Al Balad District", "আল বালাদ")
        addPost("SA", "sa_th_balad", "sa_po_jed_main", "Jeddah Central", "জেদ্দা সেন্ট্রাল", "21442")

        addDiv("AE", "ae_dxb", "Dubai", "দুবাই")
        addDiv("AE", "ae_auh", "Abu Dhabi", "আবুধাবি")
        addDiv("AE", "ae_shj", "Sharjah", "শারজাহ")
        addDist("AE", "ae_dxb", "ae_dxb_city", "Dubai City", "দুবাই সিটি")
        addDist("AE", "ae_auh", "ae_auh_city", "Abu Dhabi City", "আবুধাবি সিটি")
        addThana("AE", "ae_dxb_city", "ae_th_deira", "Deira", "দেইরা")
        addThana("AE", "ae_dxb_city", "ae_th_burdubai", "Bur Dubai", "বার দুবাই")

        // Singapore has no Divisions or Thanas — direct District/Planning Area -> Postal Code
        addDist("SG", "", "sg_central", "Central Area / Orchard", "সেন্ট্রাল / অর্চার্ড")
        addDist("SG", "", "sg_tampines", "Tampines", "ট্যাম্পাইনেস")
        addDist("SG", "", "sg_jurong", "Jurong East", "জুরং ইস্ট")

        // Malaysia, Canada, Australia, Pakistan, Germany, Japan
        addDiv("MY", "my_kl", "Kuala Lumpur", "কুয়ালালামপুর")
        addDiv("MY", "my_sel", "Selangor", "সেলাঙ্গর")
        addDist("MY", "my_kl", "my_kl_city", "Kuala Lumpur City", "কুয়ালালামপুর সিটি")
        addThana("MY", "my_kl_city", "my_th_bukit", "Bukit Bintang", "বুকিত বিনতাং")
        addPost("MY", "my_th_bukit", "my_po_kl_main", "KL Sentral Post", "কেএল সেন্ট্রাল", "50470")

        addDiv("CA", "ca_on", "Ontario", "অন্টারিও")
        addDiv("CA", "ca_bc", "British Columbia", "ব্রিটিশ কলাম্বিয়া")
        addDist("CA", "ca_on", "ca_on_toronto", "Toronto", "টরন্টো")
        addThana("CA", "ca_on_toronto", "ca_th_scarborough", "Scarborough", "স্কারবোরো")
        addPost("CA", "ca_th_scarborough", "ca_po_m1b", "Scarborough East", "স্কারবোরো ইস্ট", "M1B 3C6")

        addDiv("AU", "au_nsw", "New South Wales", "নিউ সাউথ ওয়েলস")
        addDiv("AU", "au_vic", "Victoria", "ভিক্টোরিয়া")
        addDist("AU", "au_nsw", "au_nsw_sydney", "Sydney", "সিডনি")
        addThana("AU", "au_nsw_sydney", "au_th_parramatta", "Parramatta", "প্যারামাটা")
        addPost("AU", "au_th_parramatta", "au_po_2150", "Parramatta Post", "প্যারামাটা পোস্ট", "2150")

        addDiv("PK", "pk_pb", "Punjab", "পাঞ্জাব")
        addDiv("PK", "pk_sd", "Sindh", "সিন্ধু")
        addDist("PK", "pk_pb", "pk_pb_lahore", "Lahore", "লাহোর")
        addDist("PK", "pk_sd", "pk_sd_karachi", "Karachi", "করাচি")
        addThana("PK", "pk_pb_lahore", "pk_th_gulberg", "Gulberg", "গুলবার্গ")
        addPost("PK", "pk_th_gulberg", "pk_po_54660", "Gulberg GPO", "গুলবার্গ জিপিও", "54660")

        return out
    }
}
