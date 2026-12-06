package com.example.util

import com.example.data.local.UserEntity

data class EmailValidationResult(
    val isValid: Boolean,
    val normalizedEmail: String,
    val errorMessageBn: String = "",
    val errorMessageEn: String = ""
)

object AccountIdentityValidator {

    private val LOCAL_PART_REGEX = Regex("^[a-z0-9!#\$%&'*+/=?^_`{|}~-]+(\\.[a-z0-9!#\$%&'*+/=?^_`{|}~-]+)*$")
    private val LABEL_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")
    private val TLD_REGEX = Regex("^[a-z]{2,24}$")

    private val PLACEHOLDER_DOMAINS = setOf(
        "test.com",
        "test.test",
        "fake.com",
        "invalid.com",
        "localhost",
        "example.invalid",
        "temp.com",
        "mailinator.com",
        "10minutemail.com",
        "guerrillamail.com",
        "yopmail.com",
        "trashmail.com",
        "asdf.com",
        "xyz.xyz"
    )

    private val COMMON_DOMAIN_TYPOS = mapOf(
        "gmial.com" to "gmail.com",
        "gmal.com" to "gmail.com",
        "gamil.com" to "gmail.com",
        "gnail.com" to "gmail.com",
        "gmai.com" to "gmail.com",
        "gmaill.com" to "gmail.com",
        "gmail.con" to "gmail.com",
        "gmail.co" to "gmail.com",
        "yahooo.com" to "yahoo.com",
        "yaho.com" to "yahoo.com",
        "yhoo.com" to "yahoo.com",
        "outlok.com" to "outlook.com",
        "outllok.com" to "outlook.com",
        "hotmal.com" to "hotmail.com",
        "hotmial.com" to "hotmail.com"
    )

    private val PLACEHOLDER_LOCAL_PARTS = setOf(
        "fake",
        "asdf",
        "qwerty",
        "none",
        "null",
        "undefined",
        "na",
        "n/a",
        "xyz",
        "abc",
        "1234",
        "12345",
        "123456"
    )

    /**
     * Strict international email syntax, domain, and fake/garbage filter.
     * Rejects empty/whitespace strings, bare `@gmail.com`, missing TLD (`user@bar`),
     * consecutive dots (`a..b@gmail.com`), domain typos (`gmial.com`), and garbage/fake addresses.
     */
    fun validateEmail(
        raw: String,
        allowInternalTestDomains: Boolean = false
    ): EmailValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = "",
                errorMessageBn = "ইমেইল ঠিকানা খালি রাখা যাবে না।",
                errorMessageEn = "Email address cannot be blank."
            )
        }
        if (trimmed.any { it.isWhitespace() } || trimmed.length > 254) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = trimmed.lowercase(),
                errorMessageBn = "ইমেইলে স্পেস বা অকার্যকর অক্ষর রাখা যাবে না।",
                errorMessageEn = "Email address cannot contain spaces or exceed length limits."
            )
        }
        val normalized = trimmed.lowercase()
        val atParts = normalized.split("@")
        if (atParts.size != 2) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = normalized,
                errorMessageBn = "সঠিক ইমেইল ফরম্যাট দিন (যেমন: name@gmail.com)।",
                errorMessageEn = "Enter a valid email format (e.g., name@gmail.com)."
            )
        }

        val localPart = atParts[0]
        val domainPart = atParts[1]

        if (localPart.isBlank() || localPart.length > 64 || !LOCAL_PART_REGEX.matches(localPart)) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = normalized,
                errorMessageBn = "ইমেইলের নামের অংশ সঠিক নয় (যেমন: @gmail.com-এর আগে সঠিক নাম থাকতে হবে)।",
                errorMessageEn = "Invalid email username before '@'."
            )
        }

        if (domainPart.isBlank() || domainPart.length > 253 || !domainPart.contains(".")) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = normalized,
                errorMessageBn = "ইমেইলের ডোমেইন সঠিক নয় (যেমন: gmail.com বা domain.com দিন)।",
                errorMessageEn = "Email domain must include a valid domain extension (e.g., gmail.com)."
            )
        }

        val domainLabels = domainPart.split(".")
        if (domainLabels.any { it.isBlank() || !LABEL_REGEX.matches(it) }) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = normalized,
                errorMessageBn = "ইমেইল ডোমেইনে অকার্যকর ডট বা চিহ্ন আছে।",
                errorMessageEn = "Email domain contains invalid characters or consecutive dots."
            )
        }

        val tld = domainLabels.last()
        if (!TLD_REGEX.matches(tld)) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = normalized,
                errorMessageBn = "ইমেইলের ডোমেইন এক্সটেনশন (.com/.org/.net ইত্যাদি) সঠিক নয়।",
                errorMessageEn = "Invalid top-level domain extension."
            )
        }

        val typoSuggestion = COMMON_DOMAIN_TYPOS[domainPart]
        if (typoSuggestion != null) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = normalized,
                errorMessageBn = "ডোমেইন বানান ভুল হয়েছে ($domainPart) — সম্ভবত @$typoSuggestion হবে।",
                errorMessageEn = "Domain spelling looks incorrect ($domainPart). Did you mean @$typoSuggestion?"
            )
        }

        if (domainPart in PLACEHOLDER_DOMAINS) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = normalized,
                errorMessageBn = "ভুয়া বা ডিসপোজেবল ইমেইল গ্রহণযোগ্য নয়। প্রকৃত Gmail বা বৈধ ইমেইল দিন।",
                errorMessageEn = "Fake or disposable email domains are not allowed. Use a real Google or domain email."
            )
        }

        if (domainPart == "example.com" && !allowInternalTestDomains) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = normalized,
                errorMessageBn = "টেস্ট বা নমুনা ইমেইল (@example.com) ব্যবহার করা যাবে না। প্রকৃত ইমেইল দিন।",
                errorMessageEn = "Placeholder @example.com emails cannot be used. Enter a real email."
            )
        }

        if (domainPart == "gmail.com" || domainPart == "googlemail.com") {
            val bare = localPart.substringBefore("+").replace(".", "")
            val minBareLen = if (allowInternalTestDomains) 2 else 3
            if (bare.length < minBareLen || bare.all { !it.isLetterOrDigit() }) {
                return EmailValidationResult(
                    isValid = false,
                    normalizedEmail = normalized,
                    errorMessageBn = "সঠিক Google Gmail ঠিকানা দিন (অন্তত ৩ অক্ষর)।",
                    errorMessageEn = "Enter a valid Gmail address with at least 3 valid characters."
                )
            }
        }

        val strippedLocal = localPart.substringBefore("+").trim()
        if (!allowInternalTestDomains && (strippedLocal in PLACEHOLDER_LOCAL_PARTS || (localPart == "test" && domainPart.startsWith("test")))) {
            return EmailValidationResult(
                isValid = false,
                normalizedEmail = normalized,
                errorMessageBn = "ভুয়া বা অকার্যকর ইমেইল ঠিকানা গ্রহণযোগ্য নয়।",
                errorMessageEn = "Random or placeholder email addresses are rejected."
            )
        }

        return EmailValidationResult(isValid = true, normalizedEmail = normalized)
    }

    fun validateOptionalEmail(
        raw: String,
        allowInternalTestDomains: Boolean = false
    ): EmailValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            return EmailValidationResult(isValid = true, normalizedEmail = "")
        }
        return validateEmail(trimmed, allowInternalTestDomains)
    }

    fun isVerifiedGoogleUser(user: UserEntity?): Boolean {
        if (user == null) return false
        return user.authProvider == "GOOGLE_FIREBASE" &&
            user.googleAccountId.isNotBlank() &&
            user.emailVerified &&
            user.email.isNotBlank()
    }

    fun hasFallbackMobileCredential(user: UserEntity?): Boolean {
        if (user == null) return false
        return user.phoneNumber.filter { it.isDigit() }.length >= 7
    }
}
