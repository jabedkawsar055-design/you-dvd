package com.example.ai

import com.example.model.AdBangladeshPaymentMethod
import com.example.model.AdInternationalPaymentMethod

data class AiParsedIntent(
    val actionKey: String,
    val targetEntityId: String = "",
    val targetParamsCsv: String = "",
    val requiresOwnerApproval: Boolean = false,
    val isClarificationNeeded: Boolean = false,
    val sampleReplyBn: String
)

interface AiAssistantGateway {
    val gatewayLabel: String
    val requiresFirebaseNoticeBn: String
    val requiresFirebaseNoticeEn: String

    suspend fun interpretOwnerInstruction(
        instructionText: String,
        platformSummarySnapshot: String
    ): AiParsedIntent
}

/**
 * Firebase setup was declined by the user, so all Gemini AI calls are routed
 * through this interface using a clearly labeled placeholder/sample implementation
 * paired with TUBOX's deterministic local policy parser (no embedded API keys or direct REST calls).
 */
class PlaceholderGeminiAssistantGateway : AiAssistantGateway {
    override val gatewayLabel: String = "Sample Gemini Gateway (Firebase Required)"
    override val requiresFirebaseNoticeBn: String =
        "বিজ্ঞপ্তি: লাইভ Google Gemini AI ও ক্লাউড ডেটাবেজ সিঙ্ক চালু করতে Firebase প্রয়োজন। বর্তমানে AI সহকারী নমুনা (Placeholder) উত্তর ও স্থানীয় নিরাপদ ইঞ্জিনের মাধ্যমে কাজ করছে।"
    override val requiresFirebaseNoticeEn: String =
        "Notice: Live Gemini AI and Cloud Firestore sync require Firebase. Currently showing labeled sample AI responses backed by local Owner controls."

    private fun normalizeDigits(input: String): String {
        val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = bnDigits.indexOf(ch)
            sb.append(if (idx >= 0) ('0' + idx) else ch)
        }
        return sb.toString()
    }

    override suspend fun interpretOwnerInstruction(
        instructionText: String,
        platformSummarySnapshot: String
    ): AiParsedIntent {
        val raw = normalizeDigits(instructionText.trim())
        val lower = raw.lowercase()
        val sampleTag = "[Sample Gemini Preview • Firebase প্রয়োজন]"

        // 1. Disable all international payments
        if ((lower.contains("আন্তর্জাতিক") || lower.contains("international")) &&
            (lower.contains("পেমেন্ট") || lower.contains("payment")) &&
            (lower.contains("বন্ধ") || lower.contains("disable") || lower.contains("off"))
        ) {
            return AiParsedIntent(
                actionKey = "DISABLE_ALL_INTL_PAYMENTS",
                targetEntityId = "ALL_INTL",
                requiresOwnerApproval = true,
                sampleReplyBn = "$sampleTag সব আন্তর্জাতিক পেমেন্ট পদ্ধতি (Visa, Mastercard, PayPal, SWIFT, Wise, Western Union, MoneyGram ইত্যাদি) বন্ধ করার জন্য আপনার চূড়ান্ত অনুমোদন প্রয়োজন। অনুমোদন দিলে এগুলো সাথে সাথে বন্ধ হয়ে যাবে।"
            )
        }

        // 2. Enable all international payments
        if ((lower.contains("আন্তর্জাতিক") || lower.contains("international")) &&
            (lower.contains("পেমেন্ট") || lower.contains("payment")) &&
            (lower.contains("চালু") || lower.contains("enable") || lower.contains("on"))
        ) {
            return AiParsedIntent(
                actionKey = "ENABLE_ALL_INTL_PAYMENTS",
                targetEntityId = "ALL_INTL",
                requiresOwnerApproval = true,
                sampleReplyBn = "$sampleTag সব বৈধ আন্তর্জাতিক পেমেন্ট মাধ্যম চালু করার আগে আপনার চূড়ান্ত অনুমোদন প্রয়োজন।"
            )
        }

        // 3. Specific Bangladesh payment toggle (e.g., বিকাশ পেমেন্ট চালু করো / নগদ বন্ধ করো)
        val matchedBdMethod = when {
            lower.contains("বিকাশ") || lower.contains("bkash") -> AdBangladeshPaymentMethod.BKASH
            lower.contains("নগদ") || lower.contains("nagad") -> AdBangladeshPaymentMethod.NAGAD
            lower.contains("রকেট") || lower.contains("rocket") -> AdBangladeshPaymentMethod.ROCKET
            lower.contains("ব্যাংক") || lower.contains("bank") -> AdBangladeshPaymentMethod.BANK_TRANSFER
            else -> null
        }
        val isEnable = lower.contains("চালু") || lower.contains("অন") || lower.contains("enable") || lower.contains("on")
        val isDisable = lower.contains("বন্ধ") || lower.contains("অফ") || lower.contains("disable") || lower.contains("off")

        if (matchedBdMethod != null && (isEnable || isDisable)) {
            val turnOn = isEnable && !isDisable
            return AiParsedIntent(
                actionKey = if (turnOn) "ENABLE_BD_PAYMENT" else "DISABLE_BD_PAYMENT",
                targetEntityId = matchedBdMethod.code,
                requiresOwnerApproval = true,
                sampleReplyBn = "$sampleTag ${matchedBdMethod.labelBn} (${matchedBdMethod.labelEn}) পেমেন্ট পদ্ধতি ${if (turnOn) "চালু" else "বন্ধ"} করার জন্য আপনার চূড়ান্ত অনুমোদন অপেক্ষমাণ রয়েছে।"
            )
        }

        // 4. Specific International payment toggle (Visa, Mastercard, PayPal, SWIFT, Wise...)
        val matchedIntl = AdInternationalPaymentMethod.entries.firstOrNull { method ->
            lower.contains(method.code.lowercase()) || lower.contains(method.brandName.lowercase())
        }
        if (matchedIntl != null && (isEnable || isDisable)) {
            val turnOn = isEnable && !isDisable
            return AiParsedIntent(
                actionKey = if (turnOn) "ENABLE_INTL_PAYMENT" else "DISABLE_INTL_PAYMENT",
                targetEntityId = matchedIntl.code,
                requiresOwnerApproval = true,
                sampleReplyBn = "$sampleTag ${matchedIntl.brandName} পেমেন্ট পদ্ধতি ${if (turnOn) "চালু" else "বন্ধ"} করার জন্য আপনার অনুমোদন প্রয়োজন।"
            )
        }

        // 5. Show new ad campaign applications
        if ((lower.contains("বিজ্ঞাপন") || lower.contains("অ্যাড") || lower.contains("ad")) &&
            (lower.contains("আবেদন") || lower.contains("দেখাও") || lower.contains("নতুন") || lower.contains("list") || lower.contains("show"))
        ) {
            return AiParsedIntent(
                actionKey = "LIST_NEW_AD_APPLICATIONS",
                requiresOwnerApproval = false,
                sampleReplyBn = "$sampleTag নতুন ও যাচাইাধীন বিজ্ঞাপনের আবেদনগুলো নিচের রিপোর্টে তালিকাভুক্ত করা হয়েছে।"
            )
        }

        // 6. Approve specific/latest ad campaign
        if ((lower.contains("বিজ্ঞাপন") || lower.contains("অ্যাড") || lower.contains("ad")) &&
            (lower.contains("অনুমোদন") || lower.contains("চালু") || lower.contains("approve") || lower.contains("launch"))
        ) {
            val idMatch = Regex("ad_[a-zA-Z0-9_-]+").find(raw)?.value.orEmpty()
            return AiParsedIntent(
                actionKey = "APPROVE_AD_CAMPAIGN",
                targetEntityId = idMatch,
                requiresOwnerApproval = true,
                sampleReplyBn = "$sampleTag বিজ্ঞাপন অনুমোদনের আগে ভিডিও ও পেমেন্ট যাচাই সম্পন্ন আছে কিনা পরীক্ষা করে আপনার চূড়ান্ত অনুমোদনের জন্য পাঠানো হয়েছে।"
            )
        }

        // 7. Change Ad pricing ("বিজ্ঞাপনের মূল্য পরিবর্তন করো ...")
        if ((lower.contains("বিজ্ঞাপন") || lower.contains("অ্যাড") || lower.contains("ad")) &&
            (lower.contains("মূল্য") || lower.contains("দাম") || lower.contains("রেট") || lower.contains("price"))
        ) {
            val numbers = Regex("\\d+").findAll(raw).map { it.value.toInt() }.toList()
            val priceAmount = when {
                numbers.size >= 2 && (numbers[0] == 15 || numbers[0] == 30 || numbers[0] == 60) -> numbers[1]
                numbers.isNotEmpty() -> numbers.last()
                else -> null
            }
            if (priceAmount == null || priceAmount <= 0) {
                return AiParsedIntent(
                    actionKey = "CLARIFY",
                    isClarificationNeeded = true,
                    sampleReplyBn = "$sampleTag আপনি বিজ্ঞাপনের কোন প্যাকেজ বা সময়ের মূল্য কত টাকা (BDT) করতে চান? যেমন লিখুন: '১৫ সেকেন্ডের বিজ্ঞাপনের মূল্য ৭০০ টাকা করো' অথবা 'প্রতি দিনের মূল্য ৩০০ টাকা করো'।"
                )
            }
            val tierKey = when {
                lower.contains("১৫") || lower.contains("15") -> "price15SecBdt"
                lower.contains("৩০") || lower.contains("30") -> "price30SecBdt"
                lower.contains("৬০") || lower.contains("60") -> "price60SecBdt"
                lower.contains("ঘণ্টা") || lower.contains("hour") -> "pricePerDailyHourBdt"
                else -> "pricePerCampaignDayBdt"
            }
            return AiParsedIntent(
                actionKey = "UPDATE_AD_PRICING",
                targetEntityId = tierKey,
                targetParamsCsv = "$tierKey=$priceAmount",
                requiresOwnerApproval = true,
                sampleReplyBn = "$sampleTag বিজ্ঞাপনের মূল্য ($tierKey = ৳$priceAmount) পরিবর্তনের জন্য আপনার চূড়ান্ত অনুমোদন প্রয়োজন।"
            )
        }

        // 8. Inspect channels & verifications
        if ((lower.contains("চ্যানেল") || lower.contains("channel")) &&
            (lower.contains("দেখাও") || lower.contains("তালিকা") || lower.contains("ভেরিফিকেশন") || lower.contains("status") || lower.contains("list"))
        ) {
            return AiParsedIntent(
                actionKey = "INSPECT_CHANNELS",
                requiresOwnerApproval = false,
                sampleReplyBn = "$sampleTag চ্যানেল ও ভেরিফিকেশনের বর্তমান তথ্য নিচের রিপোর্টে প্রস্তুত করা হয়েছে।"
            )
        }

        // 9. Match any registered Owner Panel setting (including future custom features)
        val matchedSetting = OwnerSettingRegistry.findByKeyOrAlias(raw)
        if (matchedSetting != null && (isEnable || isDisable)) {
            val turnOn = isEnable && !isDisable
            return AiParsedIntent(
                actionKey = "TOGGLE_SETTING",
                targetEntityId = matchedSetting.key,
                targetParamsCsv = if (turnOn) "ON" else "OFF",
                requiresOwnerApproval = true,
                sampleReplyBn = "$sampleTag '${matchedSetting.titleBn}' সেটিংটি ${if (turnOn) "ON" else "OFF"} করার জন্য আপনার অনুমোদন প্রয়োজন।"
            )
        }

        // 10. Custom / Future Feature or Ambiguous Request -> Ask Owner clearly instead of guessing
        return AiParsedIntent(
            actionKey = "CLARIFY",
            isClarificationNeeded = true,
            sampleReplyBn = "$sampleTag আমি আপনার নির্দেশটি পুরোপুরি নিশ্চিত হতে পারিনি। অনুগ্রহ করে আরও স্পষ্টভাবে লিখুন বা বলুন — যেমন:\n• সব আন্তর্জাতিক পেমেন্ট বন্ধ করো\n• বিকাশ পেমেন্ট চালু করো\n• নতুন বিজ্ঞাপনের আবেদনগুলো দেখাও\n• বিজ্ঞাপনের মূল্য পরিবর্তন করো (টাকার পরিমাণসহ)\n• এই বিজ্ঞাপনটি অনুমোদন করো"
        )
    }
}
