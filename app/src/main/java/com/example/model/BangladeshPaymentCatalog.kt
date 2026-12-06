package com.example.model

enum class BangladeshMfsProvider(
    val id: String,
    val nameBn: String,
    val nameEn: String,
    val brandHex: Long,
    val accentHex: Long,
    val shortBadge: String,
    val defaultEnabled: Boolean = true
) {
    BKASH(
        id = "mfs_bkash",
        nameBn = "বিকাশ",
        nameEn = "bKash",
        brandHex = 0xFFE2136E,
        accentHex = 0xFFFFFFFF,
        shortBadge = "bK",
        defaultEnabled = true
    ),
    ROCKET(
        id = "mfs_rocket",
        nameBn = "রকেট",
        nameEn = "Rocket",
        brandHex = 0xFF8C3494,
        accentHex = 0xFFFFFFFF,
        shortBadge = "R",
        defaultEnabled = true
    ),
    NAGAD(
        id = "mfs_nagad",
        nameBn = "নগদ",
        nameEn = "Nagad",
        brandHex = 0xFFED1C24,
        accentHex = 0xFFF7941D,
        shortBadge = "নগদ",
        defaultEnabled = true
    ),
    UPAY(
        id = "mfs_upay",
        nameBn = "উপায়",
        nameEn = "upay",
        brandHex = 0xFF003B73,
        accentHex = 0xFFFFD100,
        shortBadge = "উপায়",
        defaultEnabled = false
    );

    val fullDisplayLabel: String get() = "$nameBn – $nameEn"
}

enum class BankCategory(
    val titleBn: String,
    val titleEn: String
) {
    STATE_OWNED_COMMERCIAL("সরকারি বাণিজ্যিক ব্যাংক", "State-Owned Commercial Banks"),
    SPECIALIZED("বিশেষায়িত ব্যাংক", "Specialized Banks"),
    PRIVATE_AND_ISLAMIC("বেসরকারি ও ইসলামী ব্যাংক", "Private & Islami Commercial Banks"),
    FOREIGN_COMMERCIAL("বিদেশি বাণিজ্যিক ব্যাংক", "Foreign Commercial Banks")
}

data class BangladeshBankInfo(
    val id: String,
    val nameBn: String,
    val nameEn: String,
    val category: BankCategory,
    val shortCode: String,
    val statusNoteBn: String = "",
    val defaultEnabled: Boolean = false,
    val isPrimaryTwelve: Boolean = false,
    val badgeColorHex: Long = 0xFF1E3A8A
) {
    val fullDisplayLabel: String get() = "$nameBn ($nameEn)"
}

enum class MfsAccountMode(val labelBn: String) {
    PERSONAL("Personal"),
    AGENT("Agent"),
    MERCHANT("Merchant")
}

enum class BankAccountCategoryType(val labelBn: String) {
    SAVINGS("Savings / সঞ্চয়ী"),
    CURRENT("Current / চলতি")
}

enum class PaymentAccountVerificationStatus(
    val labelBn: String,
    val labelEn: String
) {
    PENDING_VERIFICATION("অপেক্ষমাণ", "Pending"),
    UNDER_REVIEW("যাচাই চলছে", "Under Review"),
    APPROVED("অনুমোদিত", "Approved"),
    REJECTED("বাতিল", "Rejected");

    val bilingualLabel: String get() = "$labelEn – $labelBn"
}

object BangladeshPaymentCatalog {
    val mfsProviders: List<BangladeshMfsProvider> = BangladeshMfsProvider.entries

    val primaryMfsProviders: List<BangladeshMfsProvider> = listOf(
        BangladeshMfsProvider.BKASH,
        BangladeshMfsProvider.ROCKET,
        BangladeshMfsProvider.NAGAD
    )

    // Aligned with Bangladesh Bank's latest scheduled bank framework:
    // Closed or merged banks (EXIM, First Security Islami, Social Islami, Union, Global Islami)
    // are consolidated under সম্মিলিত ইসলামী ব্যাংক পিএলসি (Sammilito Islami Bank PLC)
    // rather than being listed separately as new standalone banks.
    val scheduledBanks: List<BangladeshBankInfo> = listOf(
        // ১. সরকারি বাণিজ্যিক ব্যাংক (Primary 4 + Extended)
        BangladeshBankInfo("bank_sonali", "সোনালী ব্যাংক", "Sonali Bank PLC", BankCategory.STATE_OWNED_COMMERCIAL, "SB", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF0F5132),
        BangladeshBankInfo("bank_janata", "জনতা ব্যাংক", "Janata Bank PLC", BankCategory.STATE_OWNED_COMMERCIAL, "JB", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF14532D),
        BangladeshBankInfo("bank_agrani", "অগ্রণী ব্যাংক", "Agrani Bank PLC", BankCategory.STATE_OWNED_COMMERCIAL, "AB", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF166534),
        BangladeshBankInfo("bank_rupali", "রূপালী ব্যাংক", "Rupali Bank PLC", BankCategory.STATE_OWNED_COMMERCIAL, "RB", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF0D9488),
        BangladeshBankInfo("bank_basic", "বেসিক ব্যাংক লিমিটেড", "BASIC Bank Limited", BankCategory.STATE_OWNED_COMMERCIAL, "BSC"),
        BangladeshBankInfo("bank_bdbl", "বাংলাদেশ ডেভেলপমেন্ট ব্যাংক পিএলসি", "Bangladesh Development Bank PLC", BankCategory.STATE_OWNED_COMMERCIAL, "BDBL"),
        BangladeshBankInfo(
            id = "bank_sammilito_islami",
            nameBn = "সম্মিলিত ইসলামী ব্যাংক পিএলসি",
            nameEn = "Sammilito Islami Bank PLC",
            category = BankCategory.STATE_OWNED_COMMERCIAL,
            shortCode = "SIB",
            statusNoteBn = "একীভূত ৫টি ইসলামী ব্যাংকের সম্মিলিত তফসিলি প্রতিষ্ঠান"
        ),

        // ২. বিশেষায়িত ব্যাংক
        BangladeshBankInfo("bank_bkb", "বাংলাদেশ কৃষি ব্যাংক", "Bangladesh Krishi Bank", BankCategory.SPECIALIZED, "BKB", statusNoteBn = "তফসিলি বিশেষায়িত ব্যাংক", defaultEnabled = true),
        BangladeshBankInfo("bank_rakub", "রাজশাহী কৃষি উন্নয়ন ব্যাংক", "Rajshahi Krishi Unnayan Bank", BankCategory.SPECIALIZED, "RAKUB", statusNoteBn = "তফসিলি বিশেষায়িত ব্যাংক"),
        BangladeshBankInfo("bank_pkb", "প্রবাসী কল্যাণ ব্যাংক", "Probashi Kallyan Bank", BankCategory.SPECIALIZED, "PKB", statusNoteBn = "তফসিলি বিশেষায়িত ব্যাংক"),
        BangladeshBankInfo("bank_karmasangsthan", "কর্মসংস্থান ব্যাংক", "Karmasangsthan Bank", BankCategory.SPECIALIZED, "KB", statusNoteBn = "বিশেষায়িত উন্নয়ন ব্যাংক"),
        BangladeshBankInfo("bank_palli_sanchay", "পল্লী সঞ্চয় ব্যাংক", "Palli Sanchay Bank", BankCategory.SPECIALIZED, "PSB", statusNoteBn = "বিশেষায়িত উন্নয়ন ব্যাংক"),
        BangladeshBankInfo("bank_ansar_vdp", "আনসার-ভিডিপি উন্নয়ন ব্যাংক", "Ansar-VDP Unnayan Bank", BankCategory.SPECIALIZED, "AVB", statusNoteBn = "বিশেষায়িত উন্নয়ন ব্যাংক"),

        // ৩. বেসরকারি ও ইসলামী ব্যাংক (Primary 8 + Extended)
        BangladeshBankInfo("bank_dbbl", "ডাচ্-বাংলা ব্যাংক", "Dutch-Bangla Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "DBBL", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF0B4F6C),
        BangladeshBankInfo("bank_brac", "ব্র্যাক ব্যাংক", "BRAC Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "BRAC", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF1D4ED8),
        BangladeshBankInfo("bank_ibbl", "ইসলামী ব্যাংক বাংলাদেশ", "Islami Bank Bangladesh PLC", BankCategory.PRIVATE_AND_ISLAMIC, "IBBL", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF047857),
        BangladeshBankInfo("bank_city", "দ্য সিটি ব্যাংক", "The City Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "CITY", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFFB91C1C),
        BangladeshBankInfo("bank_ebl", "ইস্টার্ন ব্যাংক", "Eastern Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "EBL", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF0369A1),
        BangladeshBankInfo("bank_prime", "প্রাইম ব্যাংক", "Prime Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "PBL", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF4338CA),
        BangladeshBankInfo("bank_pubali", "পূবালী ব্যাংক", "Pubali Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "PUB", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF0F766E),
        BangladeshBankInfo("bank_asia", "ব্যাংক এশিয়া", "Bank Asia PLC", BankCategory.PRIVATE_AND_ISLAMIC, "BA", defaultEnabled = true, isPrimaryTwelve = true, badgeColorHex = 0xFF0E7490),
        BangladeshBankInfo("bank_aibl", "আল-আরাফাহ ইসলামী ব্যাংক পিএলসি", "Al-Arafah Islami Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "AIBL"),
        BangladeshBankInfo("bank_sjibl", "শাহজালাল ইসলামী ব্যাংক পিএলসি", "Shahjalal Islami Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "SJIBL"),
        BangladeshBankInfo("bank_standard", "স্ট্যান্ডার্ড ব্যাংক পিএলসি", "Standard Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "SBL"),
        BangladeshBankInfo("bank_ucb", "ইউসিবি ব্যাংক পিএলসি", "United Commercial Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "UCB"),
        BangladeshBankInfo("bank_ific", "আইএফআইসি ব্যাংক পিএলসি", "IFIC Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "IFIC"),
        BangladeshBankInfo("bank_ab", "এবি ব্যাংক পিএলসি", "AB Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "AB"),
        BangladeshBankInfo("bank_nbl", "ন্যাশনাল ব্যাংক পিএলসি", "National Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "NBL"),
        BangladeshBankInfo("bank_mtb", "মিউচুয়াল ট্রাস্ট ব্যাংক পিএলসি", "Mutual Trust Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "MTB"),
        BangladeshBankInfo("bank_dhaka", "ঢাকা ব্যাংক পিএলসি", "Dhaka Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "DBL"),
        BangladeshBankInfo("bank_mercantile", "মার্কেন্টাইল ব্যাংক পিএলসি", "Mercantile Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "MBL"),
        BangladeshBankInfo("bank_trust", "ট্রাস্ট ব্যাংক পিএলসি", "Trust Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "TBL"),
        BangladeshBankInfo("bank_jamuna", "যমুনা ব্যাংক পিএলসি", "Jamuna Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "JBL"),
        BangladeshBankInfo("bank_meghna", "মেঘনা ব্যাংক পিএলসি", "Meghna Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "MGBL"),
        BangladeshBankInfo("bank_midland", "মিডল্যান্ড ব্যাংক পিএলসি", "Midland Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "MDB"),
        BangladeshBankInfo("bank_ncc", "এনসিসি ব্যাংক পিএলসি", "NCC Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "NCC"),
        BangladeshBankInfo("bank_one", "ওয়ান ব্যাংক পিএলসি", "ONE Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "ONE"),
        BangladeshBankInfo("bank_uttara", "উত্তরা ব্যাংক পিএলসি", "Uttara Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "UBL"),
        BangladeshBankInfo("bank_southeast", "সাউথইস্ট ব্যাংক পিএলসি", "Southeast Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "SEBL"),
        BangladeshBankInfo("bank_premier", "প্রিমিয়ার ব্যাংক পিএলসি", "Premier Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "PRBL"),
        BangladeshBankInfo("bank_nrb", "এনআরবি ব্যাংক পিএলসি", "NRB Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "NRB"),
        BangladeshBankInfo("bank_nrbc", "এনআরবিসি ব্যাংক পিএলসি", "NRBC Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "NRBC"),
        BangladeshBankInfo("bank_sbac", "এসবিএসি ব্যাংক পিএলসি", "SBAC Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "SBAC"),
        BangladeshBankInfo("bank_bcbl", "বাংলাদেশ কমার্স ব্যাংক লিমিটেড", "Bangladesh Commerce Bank Ltd", BankCategory.PRIVATE_AND_ISLAMIC, "BCBL"),
        BangladeshBankInfo("bank_padma", "পদ্মা ব্যাংক পিএলসি", "Padma Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "PADMA"),
        BangladeshBankInfo("bank_modhumoti", "মধুমতি ব্যাংক পিএলসি", "Modhumoti Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "MDBL"),
        BangladeshBankInfo("bank_citizens", "সিটিজেন্স ব্যাংক পিএলসি", "Citizens Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "CTZ"),
        BangladeshBankInfo("bank_community", "কমিউনিটি ব্যাংক বাংলাদেশ পিএলসি", "Community Bank Bangladesh PLC", BankCategory.PRIVATE_AND_ISLAMIC, "CBBL"),
        BangladeshBankInfo("bank_shimanto", "সীমান্ত ব্যাংক পিএলসি", "Shimanto Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "SMBL"),
        BangladeshBankInfo("bank_bengal", "বেঙ্গল কমার্শিয়াল ব্যাংক পিএলসি", "Bengal Commercial Bank PLC", BankCategory.PRIVATE_AND_ISLAMIC, "BGCB"),

        // ৪. বিদেশি বাণিজ্যিক ব্যাংক
        BangladeshBankInfo("bank_scb", "স্ট্যান্ডার্ড চার্টার্ড ব্যাংক", "Standard Chartered Bank", BankCategory.FOREIGN_COMMERCIAL, "SCB", defaultEnabled = true),
        BangladeshBankInfo("bank_hsbc", "এইচএসবিসি", "HSBC Bangladesh", BankCategory.FOREIGN_COMMERCIAL, "HSBC", defaultEnabled = true),
        BangladeshBankInfo("bank_sbi", "স্টেট ব্যাংক অব ইন্ডিয়া", "State Bank of India", BankCategory.FOREIGN_COMMERCIAL, "SBI"),
        BangladeshBankInfo("bank_citibank_na", "সিটি ব্যাংক এন.এ.", "Citibank N.A.", BankCategory.FOREIGN_COMMERCIAL, "CITI"),
        BangladeshBankInfo("bank_alfalah", "ব্যাংক আল-ফালাহ", "Bank Alfalah Limited", BankCategory.FOREIGN_COMMERCIAL, "BAL"),
        BangladeshBankInfo("bank_cbc", "কমার্শিয়াল ব্যাংক অব সিলন", "Commercial Bank of Ceylon PLC", BankCategory.FOREIGN_COMMERCIAL, "CBC"),
        BangladeshBankInfo("bank_hbl", "হাবিব ব্যাংক", "Habib Bank Limited", BankCategory.FOREIGN_COMMERCIAL, "HBL"),
        BangladeshBankInfo("bank_nbp", "ন্যাশনাল ব্যাংক অব পাকিস্তান", "National Bank of Pakistan", BankCategory.FOREIGN_COMMERCIAL, "NBP"),
        BangladeshBankInfo("bank_woori", "উরি ব্যাংক", "Woori Bank", BankCategory.FOREIGN_COMMERCIAL, "WOORI")
    )

    val primaryTwelveBanks: List<BangladeshBankInfo> =
        scheduledBanks.filter { it.isPrimaryTwelve }

    val defaultEnabledMfsCsv: String =
        mfsProviders.filter { it.defaultEnabled }.joinToString(",") { it.id }

    val defaultEnabledBanksCsv: String =
        scheduledBanks.filter { it.defaultEnabled }.joinToString(",") { it.id }

    fun parseEnabledSet(csv: String): Set<String> =
        csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun isMfsEnabled(providerId: String, enabledMfsCsv: String): Boolean =
        providerId in parseEnabledSet(enabledMfsCsv)

    fun isBankEnabled(bankId: String, enabledBanksCsv: String): Boolean =
        bankId in parseEnabledSet(enabledBanksCsv)

    fun findMfs(providerId: String): BangladeshMfsProvider? =
        mfsProviders.firstOrNull { it.id == providerId }

    fun findBank(bankId: String): BangladeshBankInfo? =
        scheduledBanks.firstOrNull { it.id == bankId }
}
