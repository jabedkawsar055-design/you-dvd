package com.example.model

enum class AdCampaignStatus(
    val labelEn: String,
    val labelBn: String,
    val labelHi: String
) {
    SUBMITTED("Application Submitted", "আবেদন জমা হয়েছে", "आवेदन जमा हुआ"),
    PAYMENT_VERIFYING("Payment Verifying", "পেমেন্ট যাচাই চলছে", "भुगतान सत्यापन जारी"),
    AD_REVIEWING("Ad Under Review", "বিজ্ঞাপন পর্যালোচনা চলছে", "विज्ञापन समीक्षा जारी"),
    APPROVED("Approved", "অনুমোদিত", "स्वीकृत"),
    RUNNING("Ad Running", "বিজ্ঞাপন চলছে", "विज्ञापन चल रहा है"),
    PAUSED("Paused by Owner", "মালিক দ্বারা বিরতি", "मालिक द्वारा रोका गया"),
    COMPLETED("Ad Completed", "বিজ্ঞাপন সম্পন্ন", "विज्ञापन पूर्ण"),
    REJECTED("Rejected", "বাতিল", "अस्वीकृत"),
    NEEDS_REVISION("Revision Required", "সংশোধন প্রয়োজন", "संशोधन आवश्यक");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.HINDI -> labelHi
        AppLanguage.URDU -> when (this) {
            SUBMITTED -> "درخواست جمع ہو گئی"
            PAYMENT_VERIFYING -> "ادائیگی کی تصدیق جاری ہے"
            AD_REVIEWING -> "اشتہار کا جائزہ جاری ہے"
            APPROVED -> "منظور شدہ"
            RUNNING -> "اشتہار جاری ہے"
            PAUSED -> "مالک کی طرف سے روکا گیا"
            COMPLETED -> "اشتہار مکمل ہو گیا"
            REJECTED -> "مسترد شدہ"
            NEEDS_REVISION -> "ترمیم درکار ہے"
        }
        AppLanguage.ARABIC -> when (this) {
            SUBMITTED -> "تم تقديم الطلب"
            PAYMENT_VERIFYING -> "جاري التحقق من الدفع"
            AD_REVIEWING -> "الإعلان قيد المراجعة"
            APPROVED -> "معتمد"
            RUNNING -> "الإعلان قيد التشغيل"
            PAUSED -> "متوقف مؤقتاً"
            COMPLETED -> "اكتمل الإعلان"
            REJECTED -> "مرفوض"
            NEEDS_REVISION -> "يتطلب تعديلاً"
        }
        AppLanguage.SPANISH -> when (this) {
            SUBMITTED -> "Solicitud enviada"
            PAYMENT_VERIFYING -> "Verificando pago"
            AD_REVIEWING -> "Anuncio en revisión"
            APPROVED -> "Aprobado"
            RUNNING -> "Anuncio activo"
            PAUSED -> "Pausado"
            COMPLETED -> "Completado"
            REJECTED -> "Rechazado"
            NEEDS_REVISION -> "Requiere revisión"
        }
        AppLanguage.FRENCH -> when (this) {
            SUBMITTED -> "Demande soumise"
            PAYMENT_VERIFYING -> "Vérification du paiement"
            AD_REVIEWING -> "Annonce en révision"
            APPROVED -> "Approuvée"
            RUNNING -> "Annonce active"
            PAUSED -> "En pause"
            COMPLETED -> "Terminée"
            REJECTED -> "Rejetée"
            NEEDS_REVISION -> "Révision requise"
        }
        AppLanguage.GERMAN -> when (this) {
            SUBMITTED -> "Antrag eingereicht"
            PAYMENT_VERIFYING -> "Zahlung wird geprüft"
            AD_REVIEWING -> "Anzeige in Prüfung"
            APPROVED -> "Genehmigt"
            RUNNING -> "Anzeige aktiv"
            PAUSED -> "Pausiert"
            COMPLETED -> "Abgeschlossen"
            REJECTED -> "Abgelehnt"
            NEEDS_REVISION -> "Überarbeitung nötig"
        }
        AppLanguage.CHINESE -> when (this) {
            SUBMITTED -> "已提交申请"
            PAYMENT_VERIFYING -> "正在核实付款"
            AD_REVIEWING -> "广告审核中"
            APPROVED -> "已批准"
            RUNNING -> "广告投放中"
            PAUSED -> "已暂停"
            COMPLETED -> "已完成"
            REJECTED -> "已拒绝"
            NEEDS_REVISION -> "需要修改"
        }
        AppLanguage.JAPANESE -> when (this) {
            SUBMITTED -> "申請済み"
            PAYMENT_VERIFYING -> "お支払い確認中"
            AD_REVIEWING -> "広告審査中"
            APPROVED -> "承認済み"
            RUNNING -> "配信中"
            PAUSED -> "一時停止"
            COMPLETED -> "完了"
            REJECTED -> "却下"
            NEEDS_REVISION -> "修正が必要"
        }
        AppLanguage.KOREAN -> when (this) {
            SUBMITTED -> "신청 접수됨"
            PAYMENT_VERIFYING -> "결제 확인 중"
            AD_REVIEWING -> "광고 검토 중"
            APPROVED -> "승인됨"
            RUNNING -> "광고 게재 중"
            PAUSED -> "일시 중지됨"
            COMPLETED -> "완료됨"
            REJECTED -> "거절됨"
            NEEDS_REVISION -> "수정 필요"
        }
        AppLanguage.TURKISH -> when (this) {
            SUBMITTED -> "Başvuru Gönderildi"
            PAYMENT_VERIFYING -> "Ödeme Doğrulanıyor"
            AD_REVIEWING -> "Reklam İnceleniyor"
            APPROVED -> "Onaylandı"
            RUNNING -> "Reklam Yayında"
            PAUSED -> "Duraklatıldı"
            COMPLETED -> "Tamamlandı"
            REJECTED -> "Reddedildi"
            NEEDS_REVISION -> "Düzeltme Gerekli"
        }
        AppLanguage.INDONESIAN -> when (this) {
            SUBMITTED -> "Pengajuan Terkirim"
            PAYMENT_VERIFYING -> "Memverifikasi Pembayaran"
            AD_REVIEWING -> "Iklan Ditinjau"
            APPROVED -> "Disetujui"
            RUNNING -> "Iklan Berjalan"
            PAUSED -> "Dijeda"
            COMPLETED -> "Selesai"
            REJECTED -> "Ditolak"
            NEEDS_REVISION -> "Perlu Revisi"
        }
        AppLanguage.PORTUGUESE -> when (this) {
            SUBMITTED -> "Solicitação enviada"
            PAYMENT_VERIFYING -> "Verificando pagamento"
            AD_REVIEWING -> "Anúncio em análise"
            APPROVED -> "Aprovado"
            RUNNING -> "Anúncio ativo"
            PAUSED -> "Pausado"
            COMPLETED -> "Concluído"
            REJECTED -> "Rejeitado"
            NEEDS_REVISION -> "Revisão necessária"
        }
        AppLanguage.RUSSIAN -> when (this) {
            SUBMITTED -> "Заявка отправлена"
            PAYMENT_VERIFYING -> "Проверка оплаты"
            AD_REVIEWING -> "На проверке"
            APPROVED -> "Одобрено"
            RUNNING -> "Активна"
            PAUSED -> "Приостановлена"
            COMPLETED -> "Завершена"
            REJECTED -> "Отклонена"
            NEEDS_REVISION -> "Нужна правка"
        }
        AppLanguage.ENGLISH -> labelEn
    }
}

enum class AdEntityType(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    INDIVIDUAL("INDIVIDUAL", "Individual", "ব্যক্তি"),
    COMPANY("COMPANY", "Company", "কোম্পানি");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.URDU -> if (this == INDIVIDUAL) "انفرادی" else "کمپنی"
        AppLanguage.HINDI -> if (this == INDIVIDUAL) "व्यक्ति" else "कंपनी"
        AppLanguage.ARABIC -> if (this == INDIVIDUAL) "فرد" else "شركة"
        AppLanguage.SPANISH -> if (this == INDIVIDUAL) "Persona" else "Empresa"
        AppLanguage.FRENCH -> if (this == INDIVIDUAL) "Particulier" else "Entreprise"
        AppLanguage.GERMAN -> if (this == INDIVIDUAL) "Privatperson" else "Unternehmen"
        AppLanguage.CHINESE -> if (this == INDIVIDUAL) "个人" else "公司"
        AppLanguage.JAPANESE -> if (this == INDIVIDUAL) "個人" else "法人・企業"
        AppLanguage.KOREAN -> if (this == INDIVIDUAL) "개인" else "기업/회사"
        AppLanguage.TURKISH -> if (this == INDIVIDUAL) "Bireysel" else "Şirket"
        AppLanguage.INDONESIAN -> if (this == INDIVIDUAL) "Perorangan" else "Perusahaan"
        AppLanguage.PORTUGUESE -> if (this == INDIVIDUAL) "Pessoa Física" else "Empresa"
        AppLanguage.RUSSIAN -> if (this == INDIVIDUAL) "Частное лицо" else "Компания"
        AppLanguage.ENGLISH -> labelEn
    }

    companion object {
        fun fromCode(code: String): AdEntityType =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: COMPANY
    }
}

enum class AdTypeOption(
    val code: String,
    val labelEn: String,
    val labelBn: String,
    val defaultDurationSec: Int,
    val defaultSkippable: Boolean
) {
    SKIPPABLE_VIDEO("SKIPPABLE_VIDEO", "Skippable Video Ad", "স্কিপেবল ভিডিও বিজ্ঞাপন", 15, true),
    NON_SKIPPABLE_VIDEO("NON_SKIPPABLE_VIDEO", "Non-Skippable Video Ad", "নন-স্কিপেবল ভিডিও বিজ্ঞাপন", 15, false),
    SHORT_5S("SHORT_5S", "5-Second Ad", "৫ সেকেন্ডের বিজ্ঞাপন", 5, false),
    STANDARD_15S("STANDARD_15S", "15-Second Ad", "১৫ সেকেন্ডের বিজ্ঞাপন", 15, true),
    EXTENDED_30S("EXTENDED_30S", "30-Second Ad", "৩০ সেকেন্ডের বিজ্ঞাপন", 30, true),
    HOME_BANNER("HOME_BANNER", "Homepage Banner Ad", "হোমপেজ ব্যানার বিজ্ঞাপন", 15, true);

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.URDU -> when (this) {
            SKIPPABLE_VIDEO -> "اسکیپ ایبل ویڈیو اشتہار"
            NON_SKIPPABLE_VIDEO -> "نان اسکیپ ایبل ویڈیو اشتہار"
            SHORT_5S -> "5 سیکنڈ کا اشتہار"
            STANDARD_15S -> "15 سیکنڈ کا اشتہار"
            EXTENDED_30S -> "30 سیکنڈ کا اشتہار"
            HOME_BANNER -> "ہوم پیج بینر اشتہار"
        }
        AppLanguage.HINDI -> when (this) {
            SKIPPABLE_VIDEO -> "स्किपेबल वीडियो विज्ञापन"
            NON_SKIPPABLE_VIDEO -> "नॉन-स्किपेबल वीडियो विज्ञापन"
            SHORT_5S -> "5 सेकंड का विज्ञापन"
            STANDARD_15S -> "15 सेकंड का विज्ञापन"
            EXTENDED_30S -> "30 सेकंड का विज्ञापन"
            HOME_BANNER -> "होमपेज बैनर विज्ञापन"
        }
        AppLanguage.ARABIC -> when (this) {
            SKIPPABLE_VIDEO -> "إعلان فيديو قابل للتخطي"
            NON_SKIPPABLE_VIDEO -> "إعلان فيديو غير قابل للتخطي"
            SHORT_5S -> "إعلان 5 ثوانٍ"
            STANDARD_15S -> "إعلان 15 ثانية"
            EXTENDED_30S -> "إعلان 30 ثانية"
            HOME_BANNER -> "إعلان بانر الصفحة الرئيسية"
        }
        AppLanguage.SPANISH -> when (this) {
            SKIPPABLE_VIDEO -> "Anuncio de video saltable"
            NON_SKIPPABLE_VIDEO -> "Anuncio de video no saltable"
            SHORT_5S -> "Anuncio de 5 seg."
            STANDARD_15S -> "Anuncio de 15 seg."
            EXTENDED_30S -> "Anuncio de 30 seg."
            HOME_BANNER -> "Banner de inicio"
        }
        AppLanguage.FRENCH -> when (this) {
            SKIPPABLE_VIDEO -> "Vidéo désactivable"
            NON_SKIPPABLE_VIDEO -> "Vidéo non désactivable"
            SHORT_5S -> "Annonce 5 sec."
            STANDARD_15S -> "Annonce 15 sec."
            EXTENDED_30S -> "Annonce 30 sec."
            HOME_BANNER -> "Bannière d'accueil"
        }
        AppLanguage.GERMAN -> when (this) {
            SKIPPABLE_VIDEO -> "Überspringbare Videoanzeige"
            NON_SKIPPABLE_VIDEO -> "Nicht überspringbare Videoanzeige"
            SHORT_5S -> "5-Sekunden-Anzeige"
            STANDARD_15S -> "15-Sekunden-Anzeige"
            EXTENDED_30S -> "30-Sekunden-Anzeige"
            HOME_BANNER -> "Startseiten-Banner"
        }
        AppLanguage.CHINESE -> when (this) {
            SKIPPABLE_VIDEO -> "可跳过视频广告"
            NON_SKIPPABLE_VIDEO -> "不可跳过视频广告"
            SHORT_5S -> "5秒短广告"
            STANDARD_15S -> "15秒标准广告"
            EXTENDED_30S -> "30秒长广告"
            HOME_BANNER -> "首页横幅广告"
        }
        AppLanguage.JAPANESE -> when (this) {
            SKIPPABLE_VIDEO -> "スキップ可能動画広告"
            NON_SKIPPABLE_VIDEO -> "スキップ不可動画広告"
            SHORT_5S -> "5秒広告"
            STANDARD_15S -> "15秒広告"
            EXTENDED_30S -> "30秒広告"
            HOME_BANNER -> "ホームバナー広告"
        }
        AppLanguage.KOREAN -> when (this) {
            SKIPPABLE_VIDEO -> "건너뛸 수 있는 동영상 광고"
            NON_SKIPPABLE_VIDEO -> "건너뛸 수 없는 동영상 광고"
            SHORT_5S -> "5초 광고"
            STANDARD_15S -> "15초 광고"
            EXTENDED_30S -> "30초 광고"
            HOME_BANNER -> "홈 배너 광고"
        }
        AppLanguage.TURKISH -> when (this) {
            SKIPPABLE_VIDEO -> "Atlanabilir Video Reklam"
            NON_SKIPPABLE_VIDEO -> "Atlanamayan Video Reklam"
            SHORT_5S -> "5 Saniyelik Reklam"
            STANDARD_15S -> "15 Saniyelik Reklam"
            EXTENDED_30S -> "30 Saniyelik Reklam"
            HOME_BANNER -> "Ana Sayfa Banner Reklamı"
        }
        AppLanguage.INDONESIAN -> when (this) {
            SKIPPABLE_VIDEO -> "Iklan Video Dapat Dilewati"
            NON_SKIPPABLE_VIDEO -> "Iklan Video Tidak Dapat Dilewati"
            SHORT_5S -> "Iklan 5 Detik"
            STANDARD_15S -> "Iklan 15 Detik"
            EXTENDED_30S -> "Iklan 30 Detik"
            HOME_BANNER -> "Iklan Banner Beranda"
        }
        AppLanguage.PORTUGUESE -> when (this) {
            SKIPPABLE_VIDEO -> "Vídeo pulável"
            NON_SKIPPABLE_VIDEO -> "Vídeo não pulável"
            SHORT_5S -> "Anúncio de 5 seg"
            STANDARD_15S -> "Anúncio de 15 seg"
            EXTENDED_30S -> "Anúncio de 30 seg"
            HOME_BANNER -> "Banner inicial"
        }
        AppLanguage.RUSSIAN -> when (this) {
            SKIPPABLE_VIDEO -> "Пропускаемая видеореклама"
            NON_SKIPPABLE_VIDEO -> "Непропускаемая видеореклама"
            SHORT_5S -> "Реклама 5 сек."
            STANDARD_15S -> "Реклама 15 сек."
            EXTENDED_30S -> "Реклама 30 сек."
            HOME_BANNER -> "Баннер на главной"
        }
        AppLanguage.ENGLISH -> labelEn
    }

    companion object {
        fun fromCode(code: String): AdTypeOption? =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
    }
}

enum class AdCurrencyOption(
    val code: String,
    val symbol: String,
    val bdtPerUnit: Double
) {
    BDT("BDT", "৳", 1.0),
    USD("USD", "$", 120.0),
    EUR("EUR", "€", 130.0),
    GBP("GBP", "£", 152.0),
    INR("INR", "₹", 1.45),
    SAR("SAR", "﷼", 32.0),
    AED("AED", "د.إ", 32.7),
    MYR("MYR", "RM", 27.0);

    fun convertFromBdt(bdt: Double): Double = bdt / bdtPerUnit

    fun formatFromBdt(bdt: Double): String = "$symbol${"%.2f".format(convertFromBdt(bdt))} ($code)"

    companion object {
        fun fromCode(code: String): AdCurrencyOption =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: BDT
    }
}

enum class AdReportPeriod(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    DAILY("DAILY", "Daily", "দৈনিক"),
    WEEKLY("WEEKLY", "Weekly", "সাপ্তাহিক"),
    MONTHLY("MONTHLY", "Monthly", "মাসিক"),
    YEARLY("YEARLY", "Yearly", "বার্ষিক");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.URDU -> when (this) { DAILY -> "روزانہ"; WEEKLY -> "ہفتہ وار"; MONTHLY -> "ماہانہ"; YEARLY -> "سالانہ" }
        AppLanguage.HINDI -> when (this) { DAILY -> "दैनिक"; WEEKLY -> "साप्ताहिक"; MONTHLY -> "मासिक"; YEARLY -> "वार्षिक" }
        AppLanguage.ARABIC -> when (this) { DAILY -> "يومي"; WEEKLY -> "أسبوعي"; MONTHLY -> "شهري"; YEARLY -> "سنوي" }
        AppLanguage.SPANISH -> when (this) { DAILY -> "Diario"; WEEKLY -> "Semanal"; MONTHLY -> "Mensual"; YEARLY -> "Anual" }
        AppLanguage.FRENCH -> when (this) { DAILY -> "Quotidien"; WEEKLY -> "Hebdomadaire"; MONTHLY -> "Mensuel"; YEARLY -> "Annuel" }
        AppLanguage.GERMAN -> when (this) { DAILY -> "Täglich"; WEEKLY -> "Wöchentlich"; MONTHLY -> "Monatlich"; YEARLY -> "Jährlich" }
        AppLanguage.CHINESE -> when (this) { DAILY -> "每日"; WEEKLY -> "每周"; MONTHLY -> "每月"; YEARLY -> "每年" }
        AppLanguage.JAPANESE -> when (this) { DAILY -> "日次"; WEEKLY -> "週次"; MONTHLY -> "月次"; YEARLY -> "年次" }
        AppLanguage.KOREAN -> when (this) { DAILY -> "일간"; WEEKLY -> "주간"; MONTHLY -> "월간"; YEARLY -> "연간" }
        AppLanguage.TURKISH -> when (this) { DAILY -> "Günlük"; WEEKLY -> "Haftalık"; MONTHLY -> "Aylık"; YEARLY -> "Yıllık" }
        AppLanguage.INDONESIAN -> when (this) { DAILY -> "Harian"; WEEKLY -> "Mingguan"; MONTHLY -> "Bulanan"; YEARLY -> "Tahunan" }
        AppLanguage.PORTUGUESE -> when (this) { DAILY -> "Diário"; WEEKLY -> "Semanal"; MONTHLY -> "Mensal"; YEARLY -> "Anual" }
        AppLanguage.RUSSIAN -> when (this) { DAILY -> "Ежедневно"; WEEKLY -> "Еженедельно"; MONTHLY -> "Ежемесячно"; YEARLY -> "Ежегодно" }
        AppLanguage.ENGLISH -> labelEn
    }
}

enum class AdPlacementMode(
    val labelEn: String,
    val labelBn: String,
    val labelHi: String
) {
    SPECIFIC_CHANNEL(
        "Select a Specific Channel",
        "নির্দিষ্ট একটি চ্যানেল নির্বাচন করুন",
        "एक विशिष्ट चैनल चुनें"
    ),
    CUSTOM_CHANNEL_NAME(
        "Enter Channel Name",
        "চ্যানেলের নাম লিখুন",
        "चैनल का नाम लिखें"
    ),
    OWNER_RECOMMENDED(
        "Let App Owner Choose Channel / Ad Spot",
        "মালিক স্বয়ংক্রিয়ভাবে নির্বাচন করবেন",
        "मालिक उपयुक्त चैनल स्वतः चुनेंगे"
    );

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.HINDI -> labelHi
        AppLanguage.URDU -> when (this) {
            SPECIFIC_CHANNEL -> "مخصوص چینل منتخب کریں"
            CUSTOM_CHANNEL_NAME -> "چینل کا نام درج کریں"
            OWNER_RECOMMENDED -> "مالک خودکار طور پر منتخب کریں گے"
        }
        AppLanguage.ARABIC -> when (this) {
            SPECIFIC_CHANNEL -> "اختر قناة محددة"
            CUSTOM_CHANNEL_NAME -> "أدخل اسم القناة"
            OWNER_RECOMMENDED -> "يختار المالك تلقائياً"
        }
        AppLanguage.SPANISH -> when (this) {
            SPECIFIC_CHANNEL -> "Seleccionar un canal específico"
            CUSTOM_CHANNEL_NAME -> "Escribir nombre del canal"
            OWNER_RECOMMENDED -> "Selección automática del propietario"
        }
        AppLanguage.FRENCH -> when (this) {
            SPECIFIC_CHANNEL -> "Choisir une chaîne spécifique"
            CUSTOM_CHANNEL_NAME -> "Entrer le nom de la chaîne"
            OWNER_RECOMMENDED -> "Choix automatique du propriétaire"
        }
        AppLanguage.GERMAN -> when (this) {
            SPECIFIC_CHANNEL -> "Bestimmten Kanal wählen"
            CUSTOM_CHANNEL_NAME -> "Kanalnamen eingeben"
            OWNER_RECOMMENDED -> "Automatische Auswahl durch Eigentümer"
        }
        AppLanguage.CHINESE -> when (this) {
            SPECIFIC_CHANNEL -> "选择特定频道"
            CUSTOM_CHANNEL_NAME -> "输入频道名称"
            OWNER_RECOMMENDED -> "由所有者自动选择"
        }
        AppLanguage.JAPANESE -> when (this) {
            SPECIFIC_CHANNEL -> "特定のチャンネルを選択"
            CUSTOM_CHANNEL_NAME -> "チャンネル名を入力"
            OWNER_RECOMMENDED -> "オーナーが自動選択"
        }
        AppLanguage.KOREAN -> when (this) {
            SPECIFIC_CHANNEL -> "특정 채널 선택"
            CUSTOM_CHANNEL_NAME -> "채널 이름 입력"
            OWNER_RECOMMENDED -> "소유자가 자동 선택"
        }
        AppLanguage.TURKISH -> when (this) {
            SPECIFIC_CHANNEL -> "Belirli Bir Kanal Seçin"
            CUSTOM_CHANNEL_NAME -> "Kanal Adı Girin"
            OWNER_RECOMMENDED -> "Sahip Otomatik Seçsin"
        }
        AppLanguage.INDONESIAN -> when (this) {
            SPECIFIC_CHANNEL -> "Pilih Saluran Tertentu"
            CUSTOM_CHANNEL_NAME -> "Masukkan Nama Saluran"
            OWNER_RECOMMENDED -> "Dipilih Otomatis oleh Pemilik"
        }
        AppLanguage.PORTUGUESE -> when (this) {
            SPECIFIC_CHANNEL -> "Selecionar um canal específico"
            CUSTOM_CHANNEL_NAME -> "Digitar nome do canal"
            OWNER_RECOMMENDED -> "Escolha automática do proprietário"
        }
        AppLanguage.RUSSIAN -> when (this) {
            SPECIFIC_CHANNEL -> "Выбрать конкретный канал"
            CUSTOM_CHANNEL_NAME -> "Ввести название канала"
            OWNER_RECOMMENDED -> "Автовыбор владельца"
        }
        AppLanguage.ENGLISH -> labelEn
    }
}

enum class AdCountryOption(
    val code: String,
    val nameEn: String,
    val nameBn: String,
    val nameHi: String,
    val phoneCode: String,
    val defaultCurrencyCode: String,
    val stateLabelEn: String,
    val stateLabelBn: String,
    val postalLabelEn: String,
    val postalLabelBn: String
) {
    BD(
        code = "BD",
        nameEn = "Bangladesh",
        nameBn = "বাংলাদেশ",
        nameHi = "बांग्लादेश",
        phoneCode = "+880",
        defaultCurrencyCode = "BDT",
        stateLabelEn = "Division / District",
        stateLabelBn = "বিভাগ / জেলা",
        postalLabelEn = "Post Code",
        postalLabelBn = "পোস্ট কোড"
    ),
    IN(
        code = "IN",
        nameEn = "India",
        nameBn = "ভারত",
        nameHi = "भारत",
        phoneCode = "+91",
        defaultCurrencyCode = "INR",
        stateLabelEn = "State / Union Territory",
        stateLabelBn = "রাজ্য / প্রদেশ",
        postalLabelEn = "PIN Code",
        postalLabelBn = "পিন কোড"
    ),
    SA(
        code = "SA",
        nameEn = "Saudi Arabia",
        nameBn = "সৌদি আরব",
        nameHi = "सऊदी अरब",
        phoneCode = "+966",
        defaultCurrencyCode = "SAR",
        stateLabelEn = "Province / Region",
        stateLabelBn = "প্রদেশ / অঞ্চল",
        postalLabelEn = "Postal Code",
        postalLabelBn = "পোস্টাল কোড"
    ),
    AE(
        code = "AE",
        nameEn = "United Arab Emirates",
        nameBn = "সংযুক্ত আরব আমিরাত",
        nameHi = "संयुक्त अरब अमीरात",
        phoneCode = "+971",
        defaultCurrencyCode = "AED",
        stateLabelEn = "Emirate / State",
        stateLabelBn = "আমিরাত / প্রদেশ",
        postalLabelEn = "PO Box / Postal Code",
        postalLabelBn = "পিও বক্স / পোস্টাল কোড"
    ),
    US(
        code = "US",
        nameEn = "United States",
        nameBn = "যুক্তরাষ্ট্র",
        nameHi = "अमेरिका",
        phoneCode = "+1",
        defaultCurrencyCode = "USD",
        stateLabelEn = "State",
        stateLabelBn = "স্টেট / প্রদেশ",
        postalLabelEn = "ZIP Code",
        postalLabelBn = "জিপ কোড"
    ),
    GB(
        code = "GB",
        nameEn = "United Kingdom",
        nameBn = "যুক্তরাজ্য",
        nameHi = "यूनाइटेड किंगडम",
        phoneCode = "+44",
        defaultCurrencyCode = "GBP",
        stateLabelEn = "County / Region",
        stateLabelBn = "কাউন্টি / অঞ্চল",
        postalLabelEn = "Postcode",
        postalLabelBn = "পোস্টকোড"
    ),
    MY(
        code = "MY",
        nameEn = "Malaysia",
        nameBn = "মালয়েশিয়া",
        nameHi = "मलेशिया",
        phoneCode = "+60",
        defaultCurrencyCode = "MYR",
        stateLabelEn = "State",
        stateLabelBn = "রাজ্য / প্রদেশ",
        postalLabelEn = "Postcode",
        postalLabelBn = "পোস্টকোড"
    ),
    OTHER(
        code = "OTHER",
        nameEn = "Other Countries",
        nameBn = "অন্যান্য দেশ",
        nameHi = "अन्य देश",
        phoneCode = "+",
        defaultCurrencyCode = "USD",
        stateLabelEn = "State / Province",
        stateLabelBn = "রাজ্য / প্রদেশ",
        postalLabelEn = "Postal Code",
        postalLabelBn = "পোস্টাল কোড"
    );

    fun flagEmoji(): String = when (this) {
        BD -> "🇧🇩"
        IN -> "🇮🇳"
        SA -> "🇸🇦"
        AE -> "🇦🇪"
        US -> "🇺🇸"
        GB -> "🇬🇧"
        MY -> "🇲🇾"
        OTHER -> "🌍"
    }

    fun displayName(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> nameBn
        AppLanguage.HINDI -> nameHi
        AppLanguage.URDU -> when (this) {
            BD -> "بنگلہ دیش"; IN -> "بھارت"; SA -> "سعودی عرب"; AE -> "متحدہ عرب امارات"
            US -> "امریکہ"; GB -> "برطانیہ"; MY -> "ملائیشیا"; OTHER -> "دیگر ممالک"
        }
        AppLanguage.ARABIC -> when (this) {
            BD -> "بنغلاديش"; IN -> "الهند"; SA -> "السعودية"; AE -> "الإمارات"
            US -> "الولايات المتحدة"; GB -> "المملكة المتحدة"; MY -> "ماليزيا"; OTHER -> "دول أخرى"
        }
        AppLanguage.SPANISH -> when (this) {
            BD -> "Bangladés"; IN -> "India"; SA -> "Arabia Saudita"; AE -> "Emiratos Árabes"
            US -> "Estados Unidos"; GB -> "Reino Unido"; MY -> "Malasia"; OTHER -> "Otros países"
        }
        AppLanguage.FRENCH -> when (this) {
            BD -> "Bangladesh"; IN -> "Inde"; SA -> "Arabie Saoudite"; AE -> "Émirats Arabes Unis"
            US -> "États-Unis"; GB -> "Royaume-Uni"; MY -> "Malaisie"; OTHER -> "Autres pays"
        }
        AppLanguage.GERMAN -> when (this) {
            BD -> "Bangladesch"; IN -> "Indien"; SA -> "Saudi-Arabien"; AE -> "Ver. Arab. Emirate"
            US -> "Vereinigte Staaten"; GB -> "Vereinigtes Königreich"; MY -> "Malaysia"; OTHER -> "Andere Länder"
        }
        AppLanguage.CHINESE -> when (this) {
            BD -> "孟加拉国"; IN -> "印度"; SA -> "沙特阿拉伯"; AE -> "阿联酋"
            US -> "美国"; GB -> "英国"; MY -> "马来西亚"; OTHER -> "其他国家"
        }
        AppLanguage.JAPANESE -> when (this) {
            BD -> "バングラデシュ"; IN -> "インド"; SA -> "サウジアラビア"; AE -> "アラブ首長国連邦"
            US -> "アメリカ"; GB -> "イギリス"; MY -> "マレーシア"; OTHER -> "その他の国"
        }
        AppLanguage.KOREAN -> when (this) {
            BD -> "방글라데시"; IN -> "인도"; SA -> "사우디아라비아"; AE -> "아랍에미리트"
            US -> "미국"; GB -> "영국"; MY -> "말레이시아"; OTHER -> "기타 국가"
        }
        AppLanguage.TURKISH -> when (this) {
            BD -> "Bangladeş"; IN -> "Hindistan"; SA -> "Suudi Arabistan"; AE -> "BAE"
            US -> "ABD"; GB -> "Birleşik Krallık"; MY -> "Malezya"; OTHER -> "Diğer Ülkeler"
        }
        AppLanguage.INDONESIAN -> when (this) {
            BD -> "Bangladesh"; IN -> "India"; SA -> "Arab Saudi"; AE -> "UEA"
            US -> "Amerika Serikat"; GB -> "Inggris"; MY -> "Malaysia"; OTHER -> "Negara Lain"
        }
        AppLanguage.PORTUGUESE -> when (this) {
            BD -> "Bangladesh"; IN -> "Índia"; SA -> "Arábia Saudita"; AE -> "Emirados Árabes"
            US -> "Estados Unidos"; GB -> "Reino Unido"; MY -> "Malásia"; OTHER -> "Outros Países"
        }
        AppLanguage.RUSSIAN -> when (this) {
            BD -> "Бангладеш"; IN -> "Индия"; SA -> "Саудовская Аравия"; AE -> "ОАЭ"
            US -> "США"; GB -> "Великобритания"; MY -> "Малайзия"; OTHER -> "Другие страны"
        }
        AppLanguage.ENGLISH -> nameEn
    }

    fun stateLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> stateLabelBn
        AppLanguage.URDU -> "صوبہ / ریاست / ڈویژن"
        AppLanguage.HINDI -> "राज्य / प्रभाग"
        AppLanguage.ARABIC -> "الولاية / المنطقة"
        AppLanguage.SPANISH -> "Estado / Provincia"
        AppLanguage.FRENCH -> "État / Province"
        AppLanguage.GERMAN -> "Bundesland / Region"
        AppLanguage.CHINESE -> "省 / 州"
        AppLanguage.JAPANESE -> "都道府県 / 州"
        AppLanguage.KOREAN -> "주 / 도"
        AppLanguage.TURKISH -> "İl / Eyalet"
        AppLanguage.INDONESIAN -> "Provinsi / Negara Bagian"
        AppLanguage.PORTUGUESE -> "Estado / Província"
        AppLanguage.RUSSIAN -> "Штат / Область"
        AppLanguage.ENGLISH -> stateLabelEn
    }

    fun postalLabel(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> postalLabelBn
        AppLanguage.URDU -> "پوسٹل کوڈ"
        AppLanguage.HINDI -> "पिन / पोस्टल कोड"
        AppLanguage.ARABIC -> "الرمز البريدي"
        AppLanguage.SPANISH -> "Código Postal"
        AppLanguage.FRENCH -> "Code Postal"
        AppLanguage.GERMAN -> "Postleitzahl"
        AppLanguage.CHINESE -> "邮政编码"
        AppLanguage.JAPANESE -> "郵便番号"
        AppLanguage.KOREAN -> "우편번호"
        AppLanguage.TURKISH -> "Posta Kodu"
        AppLanguage.INDONESIAN -> "Kode Pos"
        AppLanguage.PORTUGUESE -> "CEP / Código Postal"
        AppLanguage.RUSSIAN -> "Почтовый индекс"
        AppLanguage.ENGLISH -> postalLabelEn
    }

    companion object {
        fun forCode(code: String): AdCountryOption =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: OTHER

        fun fromLanguage(lang: AppLanguage): String = when (lang) {
            AppLanguage.BENGALI -> BD.code
            AppLanguage.HINDI -> IN.code
            AppLanguage.ARABIC -> SA.code
            AppLanguage.ENGLISH -> US.code
            else -> OTHER.code
        }

        fun parseCsv(csv: String): List<AdCountryOption> =
            csv.split(",").mapNotNull { token ->
                entries.firstOrNull { it.code.equals(token.trim(), ignoreCase = true) }
            }.distinct()
    }
}

enum class AdPaymentRegion(
    val labelEn: String,
    val labelBn: String,
    val labelHi: String
) {
    BANGLADESH("Bangladesh Payment", "বাংলাদেশ পেমেন্ট", "बांग्लादेश भुगतान"),
    INTERNATIONAL("International Payment", "আন্তর্জাতিক পেমেন্ট", "अंतर्राष्ट्रीय भुगतान");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.HINDI -> labelHi
        AppLanguage.URDU -> if (this == BANGLADESH) "بنگلہ دیش ادائیگی" else "بین الاقوامی ادائیگی"
        AppLanguage.ARABIC -> if (this == BANGLADESH) "دفع بنغلاديش" else "الدفع الدولي"
        AppLanguage.SPANISH -> if (this == BANGLADESH) "Pago Bangladés" else "Pago Internacional"
        AppLanguage.FRENCH -> if (this == BANGLADESH) "Paiement Bangladesh" else "Paiement International"
        AppLanguage.GERMAN -> if (this == BANGLADESH) "Bangladesch-Zahlung" else "Internationale Zahlung"
        AppLanguage.CHINESE -> if (this == BANGLADESH) "孟加拉支付" else "国际支付"
        AppLanguage.JAPANESE -> if (this == BANGLADESH) "バングラデシュ決済" else "国際決済"
        AppLanguage.KOREAN -> if (this == BANGLADESH) "방글라데시 결제" else "해외 결제"
        AppLanguage.TURKISH -> if (this == BANGLADESH) "Bangladeş Ödeme" else "Uluslararası Ödeme"
        AppLanguage.INDONESIAN -> if (this == BANGLADESH) "Pembayaran Bangladesh" else "Pembayaran Internasional"
        AppLanguage.PORTUGUESE -> if (this == BANGLADESH) "Pagamento Bangladesh" else "Pagamento Internacional"
        AppLanguage.RUSSIAN -> if (this == BANGLADESH) "Оплата Бангладеш" else "Международная оплата"
        AppLanguage.ENGLISH -> labelEn
    }
}

enum class AdBangladeshPaymentMethod(
    val code: String,
    val labelEn: String,
    val labelBn: String,
    val labelHi: String
) {
    BKASH("BKASH", "bKash", "বিকাশ", "बिकाश"),
    NAGAD("NAGAD", "Nagad", "নগদ", "नगद"),
    ROCKET("ROCKET", "Rocket", "রকেট", "रॉकेट"),
    BANK_TRANSFER("BANK_TRANSFER", "Bank Transfer", "ব্যাংক ট্রান্সফার", "बैंक ट्रांसफर");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.HINDI -> labelHi
        AppLanguage.URDU -> when (this) { BKASH -> "بکاش"; NAGAD -> "نقد"; ROCKET -> "راکٹ"; BANK_TRANSFER -> "بینک ٹرانسفر" }
        AppLanguage.ARABIC -> when (this) { BKASH -> "بي كاش"; NAGAD -> "نقد"; ROCKET -> "روكيت"; BANK_TRANSFER -> "تحويل بنكي" }
        AppLanguage.SPANISH -> if (this == BANK_TRANSFER) "Transferencia bancaria" else labelEn
        AppLanguage.FRENCH -> if (this == BANK_TRANSFER) "Virement bancaire" else labelEn
        AppLanguage.GERMAN -> if (this == BANK_TRANSFER) "Banküberweisung" else labelEn
        AppLanguage.CHINESE -> if (this == BANK_TRANSFER) "银行转账" else labelEn
        AppLanguage.JAPANESE -> when (this) { BANK_TRANSFER -> "銀行振込"; else -> labelEn }
        AppLanguage.KOREAN -> if (this == BANK_TRANSFER) "계좌이체" else labelEn
        AppLanguage.TURKISH -> if (this == BANK_TRANSFER) "Banka Havalesi" else labelEn
        AppLanguage.INDONESIAN -> if (this == BANK_TRANSFER) "Transfer Bank" else labelEn
        AppLanguage.PORTUGUESE -> if (this == BANK_TRANSFER) "Transferência Bancária" else labelEn
        AppLanguage.RUSSIAN -> if (this == BANK_TRANSFER) "Банковский перевод" else labelEn
        AppLanguage.ENGLISH -> labelEn
    }
}

enum class AdInternationalPaymentMethod(
    val code: String,
    val brandName: String,
    val isSupportedValid: Boolean = true,
    val supportsAutomatedGatewayCheck: Boolean = false
) {
    VISA("VISA", "Visa", true, true),
    MASTERCARD("MASTERCARD", "Mastercard", true, true),
    PAYPAL("PAYPAL", "PayPal", true, true),
    SWIFT("SWIFT", "SWIFT International Bank Transfer", true, false),
    WISE("WISE", "Wise", true, true),
    WESTERN_UNION("WESTERN_UNION", "Western Union", true, false),
    MONEYGRAM("MONEYGRAM", "MoneyGram", true, false),
    OTHER_GATEWAY("OTHER_GATEWAY", "Other Approved International Gateway", true, true);

    companion object {
        fun fromCode(code: String): AdInternationalPaymentMethod? =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }

        fun parseEnabledCsv(csv: String): List<AdInternationalPaymentMethod> {
            val tokens = csv.split(",").map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
            return entries.filter { it.isSupportedValid && it.code in tokens }
        }
    }
}

enum class AdSpecialPackage(
    val code: String,
    val labelEn: String,
    val labelBn: String,
    val labelHi: String
) {
    NONE("NONE", "Standard Campaign", "স্ট্যান্ডার্ড প্রচার", "मानक अभियान"),
    PRIME_HOME("PRIME_HOME", "Prime Video Spotlight", "প্রাইম ভিডিও স্পটলাইট", "प्राइम वीडियो स्पॉटलाइट"),
    MEGA_ALL_CHANNEL("MEGA_ALL_CHANNEL", "Mega All-Channel Boost", "মেগা অল-চ্যানেল বুস্ট", "मेगा ऑल-चैनल बूस्ट");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> labelBn
        AppLanguage.HINDI -> labelHi
        AppLanguage.URDU -> when (this) {
            NONE -> "معیاری مہم"; PRIME_HOME -> "پرائم ویڈیو اسپاٹ لائٹ"; MEGA_ALL_CHANNEL -> "میگا آل چینل بوسٹ"
        }
        AppLanguage.ARABIC -> when (this) {
            NONE -> "حملة قياسية"; PRIME_HOME -> "إبراز الفيديو الرئيسي"; MEGA_ALL_CHANNEL -> "تعزيز جميع القنوات"
        }
        AppLanguage.SPANISH -> when (this) {
            NONE -> "Campaña estándar"; PRIME_HOME -> "Video destacado Prime"; MEGA_ALL_CHANNEL -> "Impulso multicanal Mega"
        }
        AppLanguage.FRENCH -> when (this) {
            NONE -> "Campagne standard"; PRIME_HOME -> "Mise en avant Prime"; MEGA_ALL_CHANNEL -> "Boost tous canaux Mega"
        }
        AppLanguage.GERMAN -> when (this) {
            NONE -> "Standard-Kampagne"; PRIME_HOME -> "Prime Video-Spotlight"; MEGA_ALL_CHANNEL -> "Mega-Alle-Kanäle-Boost"
        }
        AppLanguage.CHINESE -> when (this) {
            NONE -> "标准推广"; PRIME_HOME -> "精选视频推荐"; MEGA_ALL_CHANNEL -> "全频道超级推广"
        }
        AppLanguage.JAPANESE -> when (this) {
            NONE -> "標準キャンペーン"; PRIME_HOME -> "プライム動画スポットライト"; MEGA_ALL_CHANNEL -> "メガ全チャンネルブースト"
        }
        AppLanguage.KOREAN -> when (this) {
            NONE -> "일반 캠페인"; PRIME_HOME -> "프라임 비디오 스포트라이트"; MEGA_ALL_CHANNEL -> "메가 전체 채널 부스트"
        }
        AppLanguage.TURKISH -> when (this) {
            NONE -> "Standart Kampanya"; PRIME_HOME -> "Prime Video Vitrini"; MEGA_ALL_CHANNEL -> "Mega Tüm Kanal Desteği"
        }
        AppLanguage.INDONESIAN -> when (this) {
            NONE -> "Kampanye Standar"; PRIME_HOME -> "Sorotan Video Utama"; MEGA_ALL_CHANNEL -> "Boost Semua Saluran Mega"
        }
        AppLanguage.PORTUGUESE -> when (this) {
            NONE -> "Campanha Padrão"; PRIME_HOME -> "Destaque Prime Vídeo"; MEGA_ALL_CHANNEL -> "Impulso Mega Todos Canais"
        }
        AppLanguage.RUSSIAN -> when (this) {
            NONE -> "Стандартная кампания"; PRIME_HOME -> "Видео в топе Prime"; MEGA_ALL_CHANNEL -> "Мега-буст всех каналов"
        }
        AppLanguage.ENGLISH -> labelEn
    }
}

data class AdPricingBreakdown(
    val durationCostBdt: Double,
    val dailyHoursCostBdt: Double,
    val campaignDaysCostBdt: Double,
    val countrySurchargeBdt: Double,
    val specialPackageBdt: Double,
    val totalBdt: Double,
    val approxUsd: Double
)

data class AdPeriodStatRow(
    val periodKey: String,
    val periodLabel: String,
    val impressions: Long,
    val completedViews: Long,
    val skips: Long,
    val clicks: Long,
    val displayedSeconds: Long,
    val revenueBdt: Double
)

data class AdvertiserDashboardSummary(
    val totalCampaigns: Int = 0,
    val activeCampaigns: Int = 0,
    val pendingCampaigns: Int = 0,
    val totalImpressions: Long = 0L,
    val completedViews: Long = 0L,
    val skipsCount: Long = 0L,
    val clicksCount: Long = 0L,
    val activeDaysTotal: Int = 0,
    val totalDisplayedMinutes: Double = 0.0,
    val totalSpendBdt: Double = 0.0,
    val remainingBudgetBdt: Double = 0.0,
    val periodBreakdown: List<AdPeriodStatRow> = emptyList()
)

data class AdPackageRevenueRow(
    val packageId: String,
    val packageName: String,
    val campaignsCount: Int,
    val revenueBdt: Double
)

data class AdvertiserRevenueRow(
    val userId: String,
    val advertiserName: String,
    val campaignsCount: Int,
    val totalSpendBdt: Double,
    val impressionsServed: Long
)

data class AdCountryRevenueRow(
    val countryCode: String,
    val countryNameEn: String,
    val countryNameBn: String,
    val campaignsCount: Int,
    val impressions: Long,
    val clicks: Long,
    val revenueBdt: Double
)

data class OwnerAdRevenueSummary(
    val totalAdvertisers: Int = 0,
    val totalCampaigns: Int = 0,
    val approvedCampaigns: Int = 0,
    val runningCampaigns: Int = 0,
    val pendingCampaigns: Int = 0,
    val pausedCampaigns: Int = 0,
    val rejectedCampaigns: Int = 0,
    val totalRevenueBdt: Double = 0.0,
    val verifiedRevenueBdt: Double = 0.0,
    val pendingRevenueBdt: Double = 0.0,
    val totalSpendBdt: Double = 0.0,
    val verifiedPaymentsCount: Int = 0,
    val pendingPaymentsCount: Int = 0,
    val totalImpressions: Long = 0L,
    val totalCompletedViews: Long = 0L,
    val totalSkips: Long = 0L,
    val totalClicks: Long = 0L,
    val dailyRevenueBdt: Double = 0.0,
    val monthlyRevenueBdt: Double = 0.0,
    val yearlyRevenueBdt: Double = 0.0,
    val periodBreakdown: List<AdPeriodStatRow> = emptyList(),
    val packageBreakdown: List<AdPackageRevenueRow> = emptyList(),
    val advertiserBreakdown: List<AdvertiserRevenueRow> = emptyList(),
    val countryBreakdown: List<AdCountryRevenueRow> = emptyList()
)

enum class AdPlacementSlot(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    HOME_PAGE("HOME_PAGE", "Home Page (Top Banner)", "হোম পেজ (উপরের ব্যানার)"),
    HOME_OTHER("HOME_OTHER", "Home Page (Feed Slots)", "হোম পেজ (অন্যান্য স্থান)"),
    VIDEO_PLAYER_BEFORE("VIDEO_PLAYER_BEFORE", "Video Player (Pre-Roll)", "ভিডিও প্লেয়ার (শুরুর আগে)"),
    VIDEO_PLAYER_MID("VIDEO_PLAYER_MID", "Video Player (Mid-Roll)", "ভিডিও প্লেয়ার (মাঝখানে)"),
    VIDEO_PLAYER_AFTER("VIDEO_PLAYER_AFTER", "Video Player (Post-Roll)", "ভিডিও প্লেয়ার (শেষে)"),
    VIDEO_FEED("VIDEO_FEED", "Short Video Feed", "শর্ট ভিডিও ফিড"),
    LIVE_STREAM("LIVE_STREAM", "Live Stream Ads", "লাইভ স্ট্রিমের বিজ্ঞাপন"),
    SEARCH_RESULTS("SEARCH_RESULTS", "Search Results", "সার্চ ফলাফল"),
    CATEGORY_PAGE("CATEGORY_PAGE", "Category Page", "ক্যাটাগরি পেজ"),
    RELATED_VIDEOS("RELATED_VIDEOS", "Related Videos", "সম্পর্কিত ভিডিও"),
    SIDEBAR("SIDEBAR", "Sidebar & Sponsored Strip", "সাইডবার ও অনুমোদিত স্থান");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    companion object {
        fun parseCsv(csv: String): Set<AdPlacementSlot> =
            csv.split(",")
                .mapNotNull { token -> entries.firstOrNull { it.code.equals(token.trim(), ignoreCase = true) } }
                .toSet()
    }
}

enum class AdPlacementDeviceScope(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    ALL_DEVICES("ALL_DEVICES", "All Devices (Mobile, Tablet, TV)", "সকল ডিভাইস (মোবাইল, ট্যাব, টিভি)"),
    MOBILE_ONLY("MOBILE_ONLY", "By Mobile Device Only", "মোবাইল ডিভাইস অনুযায়ী"),
    TABLET_TV("TABLET_TV", "Tablet & Smart TV Only", "ট্যাবলেট ও স্মার্ট টিভি");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    companion object {
        fun fromCode(code: String): AdPlacementDeviceScope =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: ALL_DEVICES
    }
}

enum class AdPublisherStatus(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    ACTIVE("ACTIVE", "Active", "সক্রিয়"),
    PAUSED("PAUSED", "Paused", "বিরতি"),
    SUSPENDED("SUSPENDED", "Suspended", "স্থগিত");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    companion object {
        fun fromCode(code: String): AdPublisherStatus =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

enum class AdPublisherType(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    GOOGLE_ADS("GOOGLE_ADS", "Google Ads", "গুগল অ্যাডস"),
    FACEBOOK_ADS("FACEBOOK_ADS", "Facebook Ads", "ফেসবুক অ্যাডস"),
    YOUTUBE_ADS("YOUTUBE_ADS", "YouTube Ads", "ইউটিউব অ্যাডস"),
    LOCAL_ADS("LOCAL_ADS", "Local Ads", "লোকাল অ্যাডস"),
    DIRECT_ADVERTISER("DIRECT_ADVERTISER", "Direct Advertiser / Agency", "সরাসরি বিজ্ঞাপনদাতা / এজেন্সি");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    companion object {
        fun fromCode(code: String): AdPublisherType =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: LOCAL_ADS
    }
}

enum class AdAudienceTarget(
    val code: String,
    val labelEn: String,
    val labelBn: String
) {
    ALL("ALL", "All Audiences", "সকল দর্শক"),
    KIDS("KIDS", "Kids & Family", "শিশু ও পরিবার"),
    YOUTH("YOUTH", "Youth (18-30)", "তরুণ দর্শক (১৮-৩০)"),
    ADULTS("ADULTS", "Adults (30+)", "প্রাপ্তবয়স্ক (৩০+)");

    fun label(isBn: Boolean): String = if (isBn) labelBn else labelEn

    companion object {
        fun fromCode(code: String): AdAudienceTarget =
            entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: ALL
    }
}

data class AdTypeDashboardSpec(
    val code: String,
    val nameEn: String,
    val nameBn: String,
    val defaultDurationSec: Int,
    val isSkippable: Boolean,
    val skipAfterSeconds: Int
)

object StandardAdTypesCatalog {
    val all13: List<AdTypeDashboardSpec> = listOf(
        AdTypeDashboardSpec("SKIPPABLE_VIDEO", "Skippable Video Ad", "স্কিপ বিজ্ঞাপন (Skip Ad)", 15, true, 5),
        AdTypeDashboardSpec("FIXED_DURATION", "Fixed Duration Ad", "নির্দিষ্ট সময়ের বিজ্ঞাপন", 15, false, 15),
        AdTypeDashboardSpec("NON_SKIPPABLE_VIDEO", "Non-Skippable Ad", "নন-স্কিপ বিজ্ঞাপন", 15, false, 15),
        AdTypeDashboardSpec("BANNER_AD", "Banner Ad", "ব্যানার বিজ্ঞাপন", 15, true, 5),
        AdTypeDashboardSpec("VIDEO_PRE_ROLL", "Video Pre-Roll", "ভিডিও প্রী-রোল", 15, true, 5),
        AdTypeDashboardSpec("VIDEO_MID_ROLL", "Video Mid-Roll", "ভিডিও মিড-রোল", 15, true, 5),
        AdTypeDashboardSpec("VIDEO_POST_ROLL", "Video Post-Roll", "ভিডিও পোস্ট-রোল", 15, true, 5),
        AdTypeDashboardSpec("SPONSORED_VIDEO", "Sponsored Video", "স্পন্সরড ভিডিও", 30, true, 5),
        AdTypeDashboardSpec("SPONSORED_POST", "Sponsored Post", "স্পন্সরড পোস্ট", 15, true, 5),
        AdTypeDashboardSpec("HOME_PAGE_AD", "Home Page Ad", "হোম পেজ বিজ্ঞাপন", 15, true, 5),
        AdTypeDashboardSpec("SEARCH_RESULT_AD", "Search Result Ad", "সার্চ রেজাল্ট বিজ্ঞাপন", 15, true, 5),
        AdTypeDashboardSpec("VIDEO_FEED_AD", "Video Feed Ad", "ভিডিও ফিড বিজ্ঞাপন", 15, true, 5),
        AdTypeDashboardSpec("CATEGORY_BASED_AD", "Category Based Ad", "ক্যাটাগরি ভিত্তিক বিজ্ঞাপন", 15, true, 5)
    )
}

enum class OwnerAnalyticsRange(val code: String, val labelEn: String, val labelBn: String) {
    HOURS_24("24H", "24H", "২৪ ঘণ্টা"),
    DAYS_7("7D", "7D", "৭ দিন"),
    DAYS_30("30D", "30D", "৩০ দিন"),
    WEEKLY("WEEKLY", "Weekly", "সাপ্তাহিক"),
    MONTHLY("MONTHLY", "Monthly", "মাসিক")
}

data class ViewTimeSeriesPoint(
    val label: String,
    val views: Long,
    val watchSeconds: Long
)

data class CategoryInterestSlice(
    val categoryName: String,
    val categoryNameBn: String,
    val views: Long,
    val watchSeconds: Long,
    val percentage: Float,
    val colorHex: Long
)

data class ChannelAnalyticsRow(
    val channelId: String,
    val channelName: String,
    val avatarUri: String,
    val category: String,
    val subscribers: Long,
    val totalViews: Long,
    val recentViews: Long,
    val watchHours: Double,
    val earningsBdt: Double,
    val videoCount: Int,
    val createdAt: Long,
    val isTrending: Boolean,
    val isFeatured: Boolean,
    val isPromotionStopped: Boolean
)

data class VideoAnalyticsRow(
    val videoId: String,
    val title: String,
    val channelId: String,
    val channelName: String,
    val thumbnailUri: String,
    val category: String,
    val views: Long,
    val likes: Long,
    val shares: Long,
    val completedViews: Long,
    val watchHours: Double,
    val retentionPercent: Float,
    val recentViews: Long,
    val createdAt: Long,
    val isTrending: Boolean,
    val isFeatured: Boolean,
    val isPromotionStopped: Boolean
)

data class CompanyRevenueRow(
    val companyName: String,
    val campaignsCount: Int,
    val verifiedRevenueBdt: Double,
    val pendingRevenueBdt: Double,
    val impressions: Long,
    val completionRatePercent: Float,
    val skipRatePercent: Float
)

data class OwnerIntelligenceSnapshot(
    val totalApplications: Int = 0,
    val approvedAds: Int = 0,
    val runningAds: Int = 0,
    val totalAdRevenueBdt: Double = 0.0,
    val dailyAdRevenueBdt: Double = 0.0,
    val weeklyAdRevenueBdt: Double = 0.0,
    val monthlyAdRevenueBdt: Double = 0.0,
    val adSkipRatePercent: Float = 0f,
    val adCompletionRatePercent: Float = 0f,
    val adCtrPercent: Float = 0f,
    val totalAdImpressions: Long = 0L,
    val validAdViews: Long = 0L,
    val totalVideoViews: Long = 0L,
    val activeViewersCount: Int = 0,
    val avgWatchTimeSeconds: Long = 0L,
    val avgRetentionPercent: Float = 0f,
    val timeSeries: List<ViewTimeSeriesPoint> = emptyList(),
    val categoryInterests: List<CategoryInterestSlice> = emptyList(),
    val popularChannels: List<ChannelAnalyticsRow> = emptyList(),
    val trendingChannels: List<ChannelAnalyticsRow> = emptyList(),
    val popularVideos: List<VideoAnalyticsRow> = emptyList(),
    val mostLikedVideos: List<VideoAnalyticsRow> = emptyList(),
    val mostSharedVideos: List<VideoAnalyticsRow> = emptyList(),
    val trendingVideos: List<VideoAnalyticsRow> = emptyList(),
    val smartPromotedVideos: List<VideoAnalyticsRow> = emptyList(),
    val newCreatorChannels: List<ChannelAnalyticsRow> = emptyList(),
    val smallChannels: List<ChannelAnalyticsRow> = emptyList(),
    val growingChannels: List<ChannelAnalyticsRow> = emptyList(),
    val companyRevenues: List<CompanyRevenueRow> = emptyList()
)

