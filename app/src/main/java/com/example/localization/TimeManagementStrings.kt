package com.example.localization

import com.example.model.AppLanguage
import com.example.model.GoalScope
import com.example.model.TimeFeatureCategory
import com.example.model.TimeManagementFeatureKey

object TimeManagementStrings {

    fun featureTitle(key: TimeManagementFeatureKey, lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> when (key) {
            TimeManagementFeatureKey.DAILY_ROUTINE -> "দৈনিক রুটিন"
            TimeManagementFeatureKey.STUDY_TIME -> "পড়াশোনার সময়"
            TimeManagementFeatureKey.WORK_SCHEDULE -> "কাজের সময়সূচি"
            TimeManagementFeatureKey.FOCUS_TIMER -> "মনোযোগ টাইমার"
            TimeManagementFeatureKey.BREAK_REMINDER -> "বিরতির স্মরণ করানো"
            TimeManagementFeatureKey.SLEEP_SCHEDULE -> "ঘুমের সময়সূচি"
            TimeManagementFeatureKey.GOAL_TRACKER -> "লক্ষ্য পূরণের ব্যবস্থা"
            TimeManagementFeatureKey.REMINDER_SYSTEM -> "স্মরণ করানোর ব্যবস্থা"
            TimeManagementFeatureKey.DAILY_WATCH_LIMIT -> "দৈনিক ভিডিও দেখার সীমা"
            TimeManagementFeatureKey.SCREEN_TIME_TRACKING -> "স্ক্রিন টাইম ট্র্যাকিং"
            TimeManagementFeatureKey.EMERGENCY_OVERRIDE -> "জরুরি সাময়িক ছাড়"
            TimeManagementFeatureKey.PROGRESS_REPORT -> "অগ্রগতি রিপোর্ট"
            TimeManagementFeatureKey.DAILY_USAGE_REPORT -> "দৈনিক ব্যবহার রিপোর্ট"
            TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE -> "ম্যানুয়াল ভিডিও সময়সূচি"
            TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT -> "স্বয়ংক্রিয় সময় ব্যবস্থাপনা"
            TimeManagementFeatureKey.AUTOMATIC_WARNING -> "স্বয়ংক্রিয় সতর্কবার্তা"
            TimeManagementFeatureKey.AUTOMATIC_VIDEO_BLOCKING -> "স্বয়ংক্রিয় ভিডিও ব্লকিং"
            TimeManagementFeatureKey.AUTOMATIC_UNBLOCKING -> "স্বয়ংক্রিয় আনব্লকিং"
        }
        AppLanguage.HINDI -> when (key) {
            TimeManagementFeatureKey.DAILY_ROUTINE -> "दैनिक दिनचर्या"
            TimeManagementFeatureKey.STUDY_TIME -> "अध्ययन समय"
            TimeManagementFeatureKey.WORK_SCHEDULE -> "कार्य समय-सारणी"
            TimeManagementFeatureKey.FOCUS_TIMER -> "फोकस टाइमर"
            TimeManagementFeatureKey.BREAK_REMINDER -> "ब्रेक रिमाइंडर"
            TimeManagementFeatureKey.SLEEP_SCHEDULE -> "नींद का समय"
            TimeManagementFeatureKey.GOAL_TRACKER -> "लक्ष्य ट्रैकर"
            TimeManagementFeatureKey.REMINDER_SYSTEM -> "रिमाइंडर सिस्टम"
            TimeManagementFeatureKey.DAILY_WATCH_LIMIT -> "दैनिक वीडियो सीमा"
            TimeManagementFeatureKey.SCREEN_TIME_TRACKING -> "स्क्रीन टाइम ट्रैकिंग"
            TimeManagementFeatureKey.EMERGENCY_OVERRIDE -> "आपातकालीन छूट"
            TimeManagementFeatureKey.PROGRESS_REPORT -> "प्रगति रिपोर्ट"
            TimeManagementFeatureKey.DAILY_USAGE_REPORT -> "दैनिक उपयोग रिपोर्ट"
            TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE -> "मैनुअल वीडियो समय"
            TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT -> "स्वचालित समय प्रबंधन"
            TimeManagementFeatureKey.AUTOMATIC_WARNING -> "स्वचालित चेतावनी"
            TimeManagementFeatureKey.AUTOMATIC_VIDEO_BLOCKING -> "स्वचालित वीडियो ब्लॉकिंग"
            TimeManagementFeatureKey.AUTOMATIC_UNBLOCKING -> "स्वचालित अनब्लॉकिंग"
        }
        AppLanguage.URDU -> when (key) {
            TimeManagementFeatureKey.DAILY_ROUTINE -> "روزانہ کا معمول"
            TimeManagementFeatureKey.STUDY_TIME -> "مطالعے کا وقت"
            TimeManagementFeatureKey.WORK_SCHEDULE -> "کام کا شیڈول"
            TimeManagementFeatureKey.FOCUS_TIMER -> "فوکس ٹائمر"
            TimeManagementFeatureKey.BREAK_REMINDER -> "وقفے کی یاد دہانی"
            TimeManagementFeatureKey.SLEEP_SCHEDULE -> "نیند کا شیڈول"
            TimeManagementFeatureKey.GOAL_TRACKER -> "ہدف ٹریکر"
            TimeManagementFeatureKey.REMINDER_SYSTEM -> "یاد دہانی کا نظام"
            TimeManagementFeatureKey.DAILY_WATCH_LIMIT -> "روزانہ ویڈیو حد"
            TimeManagementFeatureKey.SCREEN_TIME_TRACKING -> "اسکرین ٹائم ٹریکنگ"
            TimeManagementFeatureKey.EMERGENCY_OVERRIDE -> "ہنگامی عارضی اجازت"
            TimeManagementFeatureKey.PROGRESS_REPORT -> "پیش رفت رپورٹ"
            TimeManagementFeatureKey.DAILY_USAGE_REPORT -> "روزانہ استعمال کی رپورٹ"
            TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE -> "مینوئل ویڈیو شیڈول"
            TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT -> "خودکار وقت کا انتظام"
            TimeManagementFeatureKey.AUTOMATIC_WARNING -> "خودکار انتباہ"
            TimeManagementFeatureKey.AUTOMATIC_VIDEO_BLOCKING -> "خودکار ویڈیو بلاکنگ"
            TimeManagementFeatureKey.AUTOMATIC_UNBLOCKING -> "خودکار ان بلاکنگ"
        }
        else -> when (key) {
            TimeManagementFeatureKey.DAILY_ROUTINE -> "Daily Routine"
            TimeManagementFeatureKey.STUDY_TIME -> "Study Time"
            TimeManagementFeatureKey.WORK_SCHEDULE -> "Work Schedule"
            TimeManagementFeatureKey.FOCUS_TIMER -> "Focus Timer"
            TimeManagementFeatureKey.BREAK_REMINDER -> "Break Reminder"
            TimeManagementFeatureKey.SLEEP_SCHEDULE -> "Sleep Schedule"
            TimeManagementFeatureKey.GOAL_TRACKER -> "Goal Tracker"
            TimeManagementFeatureKey.REMINDER_SYSTEM -> "Reminder System"
            TimeManagementFeatureKey.DAILY_WATCH_LIMIT -> "Daily Watch Limit"
            TimeManagementFeatureKey.SCREEN_TIME_TRACKING -> "Screen Time Tracking"
            TimeManagementFeatureKey.EMERGENCY_OVERRIDE -> "Emergency Override"
            TimeManagementFeatureKey.PROGRESS_REPORT -> "Progress Report"
            TimeManagementFeatureKey.DAILY_USAGE_REPORT -> "Daily Usage Report"
            TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE -> "Manual Time Schedule"
            TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT -> "Automatic Time Management"
            TimeManagementFeatureKey.AUTOMATIC_WARNING -> "Automatic Warning"
            TimeManagementFeatureKey.AUTOMATIC_VIDEO_BLOCKING -> "Automatic Video Blocking"
            TimeManagementFeatureKey.AUTOMATIC_UNBLOCKING -> "Automatic Unblocking"
        }
    }

    fun featureSubtitle(key: TimeManagementFeatureKey, lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> when (key) {
            TimeManagementFeatureKey.DAILY_ROUTINE -> "ঘুম থেকে ওঠা, কাজ, পড়া, বিশ্রাম ও নিজস্ব রুটিন"
            TimeManagementFeatureKey.STUDY_TIME -> "পড়াশোনার সময়, বিষয়ভিত্তিক লক্ষ্য ও নোটস"
            TimeManagementFeatureKey.WORK_SCHEDULE -> "দৈনিক কাজের তালিকা, বিরতি ও লক্ষ্য পূরণ"
            TimeManagementFeatureKey.FOCUS_TIMER -> "মনোযোগ বাড়ানোর কাউন্টডাউন টাইমার"
            TimeManagementFeatureKey.BREAK_REMINDER -> "কাজ ও ভিডিওর মাঝে বিশ্রামের সতর্কবার্তা"
            TimeManagementFeatureKey.SLEEP_SCHEDULE -> "ঘুম ও ওঠার সময় নির্ধারণ ও প্রি-স্লিপ অ্যালার্ট"
            TimeManagementFeatureKey.GOAL_TRACKER -> "দৈনিক, সাপ্তাহিক ও মাসিক লক্ষ্য ও অগ্রগতি"
            TimeManagementFeatureKey.REMINDER_SYSTEM -> "কাজ, পড়া, ঘুম ও ভিডিওর স্মরণ ব্যবস্থা"
            TimeManagementFeatureKey.DAILY_WATCH_LIMIT -> "প্রতিদিন কতক্ষণ ভিডিও দেখবেন তা ঠিক করুন"
            TimeManagementFeatureKey.SCREEN_TIME_TRACKING -> "মোট অ্যাপ ব্যবহার ও ভিডিও দেখার সময়"
            TimeManagementFeatureKey.EMERGENCY_OVERRIDE -> "জরুরি প্রয়োজনে সাময়িক ভিডিও আনলক সুবিধা"
            TimeManagementFeatureKey.PROGRESS_REPORT -> "কাজ, পড়াশোনা ও লক্ষ্য পূরণের হার দেখুন"
            TimeManagementFeatureKey.DAILY_USAGE_REPORT -> "দৈনিক ও ৭ দিনের ব্যবহারের হিসাব"
            TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE -> "ভিডিও দেখার অনুমোদিত ও বন্ধ সময়সূচি"
            TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT -> "সময়ের ভিত্তিতে স্বয়ংক্রিয় পর্যবেক্ষণ ও নিয়ন্ত্রণ"
            TimeManagementFeatureKey.AUTOMATIC_WARNING -> "সীমা পূর্ণ হওয়ার আগেই সতর্কবার্তা দেখাবে"
            TimeManagementFeatureKey.AUTOMATIC_VIDEO_BLOCKING -> "সময় শেষ হলে শুধু ভিডিও প্লেব্যাক বন্ধ করবে"
            TimeManagementFeatureKey.AUTOMATIC_UNBLOCKING -> "নির্ধারিত সময় বা নতুন দিনে ভিডিও চালু করবে"
        }
        else -> when (key) {
            TimeManagementFeatureKey.DAILY_ROUTINE -> "Wake-up, work, study, rest & custom routines"
            TimeManagementFeatureKey.STUDY_TIME -> "Study hours, subjects, reminders & personal notes"
            TimeManagementFeatureKey.WORK_SCHEDULE -> "Daily tasks, work hours, breaks & completion"
            TimeManagementFeatureKey.FOCUS_TIMER -> "Countdown timer with session tracking"
            TimeManagementFeatureKey.BREAK_REMINDER -> "Rest alerts between work, study & video sessions"
            TimeManagementFeatureKey.SLEEP_SCHEDULE -> "Bedtime, wake-up window & sleep duration"
            TimeManagementFeatureKey.GOAL_TRACKER -> "Daily, weekly & monthly personal goals"
            TimeManagementFeatureKey.REMINDER_SYSTEM -> "Smart reminders for work, study, sleep & video"
            TimeManagementFeatureKey.DAILY_WATCH_LIMIT -> "Set daily minutes cap for video playback"
            TimeManagementFeatureKey.SCREEN_TIME_TRACKING -> "Track active app & video watch time"
            TimeManagementFeatureKey.EMERGENCY_OVERRIDE -> "Temporary unlock option during blocks"
            TimeManagementFeatureKey.PROGRESS_REPORT -> "Measure task, study & goal completion"
            TimeManagementFeatureKey.DAILY_USAGE_REPORT -> "Daily & 7-day usage breakdown"
            TimeManagementFeatureKey.MANUAL_TIME_SCHEDULE -> "Allowed & quiet/blocked video hours"
            TimeManagementFeatureKey.AUTOMATIC_TIME_MANAGEMENT -> "Auto-monitor watch limits and schedules"
            TimeManagementFeatureKey.AUTOMATIC_WARNING -> "Warn before daily limit is reached"
            TimeManagementFeatureKey.AUTOMATIC_VIDEO_BLOCKING -> "Pause video playback only when limit hits"
            TimeManagementFeatureKey.AUTOMATIC_UNBLOCKING -> "Auto-restore video access when window clears"
        }
    }

    fun categoryLabel(category: TimeFeatureCategory, lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> when (category) {
            TimeFeatureCategory.PERSONAL_PLANNING -> "দৈনিক পরিকল্পনা ও কাজ"
            TimeFeatureCategory.VIDEO_CONTROL -> "ভিডিও ও স্ক্রিন সময় নিয়ন্ত্রণ"
            TimeFeatureCategory.REPORTS_INSIGHTS -> "রিপোর্ট ও ৭ দিনের ইতিহাস"
        }
        AppLanguage.HINDI -> when (category) {
            TimeFeatureCategory.PERSONAL_PLANNING -> "दैनिक योजना और कार्य"
            TimeFeatureCategory.VIDEO_CONTROL -> "वीडियो और स्क्रीन समय नियंत्रण"
            TimeFeatureCategory.REPORTS_INSIGHTS -> "रिपोर्ट और 7-दिन का इतिहास"
        }
        AppLanguage.URDU -> when (category) {
            TimeFeatureCategory.PERSONAL_PLANNING -> "روزانہ کی منصوبہ بندی"
            TimeFeatureCategory.VIDEO_CONTROL -> "ویڈیو اور اسکرین کنٹرول"
            TimeFeatureCategory.REPORTS_INSIGHTS -> "رپورٹ اور 7 دن کی ہسٹری"
        }
        else -> when (category) {
            TimeFeatureCategory.PERSONAL_PLANNING -> "Daily Planning & Focus"
            TimeFeatureCategory.VIDEO_CONTROL -> "Watch Limits & Automation"
            TimeFeatureCategory.REPORTS_INSIGHTS -> "Reports & 7-Day History"
        }
    }

    fun goalScopeLabel(scope: GoalScope, lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> when (scope) {
            GoalScope.DAILY -> "দৈনিক"
            GoalScope.WEEKLY -> "সাপ্তাহিক"
            GoalScope.MONTHLY -> "মাসিক"
        }
        AppLanguage.HINDI -> when (scope) {
            GoalScope.DAILY -> "दैनिक"
            GoalScope.WEEKLY -> "साप्ताहिक"
            GoalScope.MONTHLY -> "मासिक"
        }
        AppLanguage.URDU -> when (scope) {
            GoalScope.DAILY -> "روزانہ"
            GoalScope.WEEKLY -> "ہفتہ وار"
            GoalScope.MONTHLY -> "ماہانہ"
        }
        else -> when (scope) {
            GoalScope.DAILY -> "Daily"
            GoalScope.WEEKLY -> "Weekly"
            GoalScope.MONTHLY -> "Monthly"
        }
    }

    fun dashboardTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> "ব্যক্তিগত সময় ব্যবস্থাপনা"
        AppLanguage.HINDI -> "व्यक्तिगत समय प्रबंधन"
        AppLanguage.URDU -> "ذاتی وقت کا انتظام"
        else -> "Personal Time Management"
    }

    fun ownerSectionTitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> "Time Management — ফিচার কন্ট্রোল"
        else -> "Time Management"
    }

    fun ownerPrivacyNote(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> "এখানে শুধুমাত্র প্রতিটি সুবিধার নাম ও ON/OFF সুইচ দেখা যায়। ব্যবহারকারীদের কোনো ব্যক্তিগত রুটিন, কাজ, লক্ষ্য বা ৭ দিনের তথ্য মালিক দেখতে পারেন না।"
        else -> "Owner controls only feature availability (ON/OFF). User routines, tasks, schedules, and 7-day personal logs stay private to each user."
    }

    fun videoBlockedTitle(lang: AppLanguage, isSchedule: Boolean): String = when (lang) {
        AppLanguage.BENGALI -> if (isSchedule) "নির্ধারিত বন্ধ সময়সূচি চলছে" else "আজকের ভিডিও দেখার সময় শেষ"
        AppLanguage.HINDI -> if (isSchedule) "निर्धारित शांत समय सक्रिय है" else "दैनिक वीडियो सीमा पूरी हो गई"
        AppLanguage.URDU -> if (isSchedule) "شیڈول کے مطابق ویڈیو بند ہے" else "روزانہ ویڈیو دیکھنے کی حد مکمل ہوگئی"
        else -> if (isSchedule) "Scheduled Quiet Hours Active" else "Daily Video Watch Limit Reached"
    }

    fun videoBlockedBody(lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> "শুধুমাত্র ভিডিও প্লেব্যাক সাময়িকভাবে বন্ধ আছে। হোম, সার্চ, অ্যাকাউন্ট, ইনবক্স, নোটিফিকেশন, সেটিংস ও টাইম ম্যানেজমেন্ট সম্পূর্ণ খোলা আছে।"
        AppLanguage.HINDI -> "केवल वीडियो प्लेबैक रुका है। होम, सर्च, प्रोफाइल, इनबॉक्स, सेटिंग्स और समय प्रबंधन सामान्य रूप से उपलब्ध हैं।"
        AppLanguage.URDU -> "صرف ویڈیو پلے بیک عارضی طور پر رکا ہے۔ ہوم، سرچ، پروفائل، انباکس، سیٹنگز اور ٹائم مینجمنٹ کھلے ہیں۔"
        else -> "Only video playback is paused. Home, Search, Profile, Channel, Inbox, Notifications, Settings, and Time Management remain fully accessible."
    }

    fun formatMinutesText(minutes: Int, lang: AppLanguage): String = when (lang) {
        AppLanguage.BENGALI -> "$minutes মিনিট"
        AppLanguage.HINDI -> "$minutes मिनट"
        AppLanguage.URDU -> "$minutes منٹ"
        else -> "$minutes min"
    }

    fun formatDurationHms(seconds: Long, lang: AppLanguage): String {
        val safe = seconds.coerceAtLeast(0L)
        val hrs = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return when {
            hrs > 0L -> if (lang == AppLanguage.BENGALI) "${hrs}ঘ ${mins}মি" else "${hrs}h ${mins}m"
            mins > 0L -> if (lang == AppLanguage.BENGALI) "${mins}মি ${secs}সে" else "${mins}m ${secs}s"
            else -> if (lang == AppLanguage.BENGALI) "${secs} সেকেন্ড" else "${secs}s"
        }
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val norm = ((minuteOfDay % 1440) + 1440) % 1440
        val h24 = norm / 60
        val m = norm % 60
        val amPm = if (h24 < 12) "AM" else "PM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return "%d:%02d %s".format(h12, m, amPm)
    }
}
