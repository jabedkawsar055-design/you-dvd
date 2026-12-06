package com.example.auth

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.local.AuthGovernanceConfigEntity
import com.example.data.local.CountryAuthRuleEntity
import com.example.model.AppLanguage
import com.google.android.gms.auth.api.phone.SmsRetriever
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

enum class OtpDeliveryChannel(val id: String) {
    SMS("SMS"),
    WHATSAPP("WHATSAPP"),
    CALL("CALL"),
    EMAIL("EMAIL");

    companion object {
        fun fromId(raw: String?): OtpDeliveryChannel =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: SMS
    }
}

data class CountryChannelResolution(
    val countryIso: String,
    val primaryChannel: OtpDeliveryChannel?,
    val availableChannels: List<OtpDeliveryChannel>
) {
    fun isChannelAvailable(channel: OtpDeliveryChannel): Boolean = channel in availableChannels
}

object OtpChannelPolicyResolver {
    private fun supportsCountryCsv(csv: String, countryIso: String): Boolean {
        val cleanCsv = csv.trim()
        if (cleanCsv.isBlank() || cleanCsv.equals("ALL", ignoreCase = true)) return true
        val normalizedIso = countryIso.trim().uppercase()
        return cleanCsv.split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .any { it == "ALL" || it == normalizedIso }
    }

    fun resolveAvailableChannels(
        governance: AuthGovernanceConfigEntity,
        countryRule: CountryAuthRuleEntity?,
        countryIso: String,
        hasVerifiedEmail: Boolean,
        allowEmailInputInRegistration: Boolean = false
    ): CountryChannelResolution {
        val iso = countryIso.trim().uppercase().ifBlank { "BD" }

        val smsOk = governance.smsEnabled && (countryRule?.smsEnabled ?: true)
        val waOk = governance.whatsappEnabled &&
            supportsCountryCsv(governance.whatsappSupportedCountriesCsv, iso) &&
            (countryRule?.whatsappEnabled ?: true)
        val callOk = governance.voiceCallEnabled &&
            supportsCountryCsv(governance.callSupportedCountriesCsv, iso) &&
            (countryRule?.callEnabled ?: true)
        val emailOk = (hasVerifiedEmail || allowEmailInputInRegistration) &&
            governance.emailOtpEnabled &&
            supportsCountryCsv(governance.emailSupportedCountriesCsv, iso) &&
            (countryRule?.emailEnabled ?: true)

        val enabledSet = buildSet {
            if (smsOk) add(OtpDeliveryChannel.SMS)
            if (waOk) add(OtpDeliveryChannel.WHATSAPP)
            if (callOk) add(OtpDeliveryChannel.CALL)
            if (emailOk) add(OtpDeliveryChannel.EMAIL)
        }

        val preferredPrimary = OtpDeliveryChannel.fromId(countryRule?.primaryChannel ?: "SMS")
        val fallbackOrder = (countryRule?.fallbackOrderCsv ?: "WHATSAPP,CALL,EMAIL")
            .split(",")
            .mapNotNull { token ->
                val clean = token.trim()
                if (clean.isBlank()) null else OtpDeliveryChannel.fromId(clean)
            }

        val ordered = mutableListOf<OtpDeliveryChannel>()
        if (preferredPrimary in enabledSet) {
            ordered.add(preferredPrimary)
        } else if (OtpDeliveryChannel.SMS in enabledSet) {
            ordered.add(OtpDeliveryChannel.SMS)
        }
        fallbackOrder.forEach { ch ->
            if (ch in enabledSet && ch !in ordered) ordered.add(ch)
        }
        OtpDeliveryChannel.entries.forEach { ch ->
            if (ch in enabledSet && ch !in ordered) ordered.add(ch)
        }

        return CountryChannelResolution(
            countryIso = iso,
            primaryChannel = ordered.firstOrNull(),
            availableChannels = ordered
        )
    }

    fun maskTarget(target: String): String {
        val trimmed = target.trim()
        if (trimmed.contains("@")) {
            val parts = trimmed.split("@")
            val local = parts.getOrNull(0).orEmpty()
            val domain = parts.getOrNull(1).orEmpty()
            val prefix = local.take(2)
            return "$prefix***@$domain"
        }
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length <= 4) return "****"
        return "${trimmed.take(4)}****${digits.takeLast(4)}"
    }
}

sealed interface SmsDispatchResult {
    data class Dispatched(val providerName: String, val referenceId: String) : SmsDispatchResult
    data object GatewayNotConfigured : SmsDispatchResult
    data class Failed(val reason: String) : SmsDispatchResult
}

enum class OtpDeliveryStatus {
    SENT,
    GATEWAY_NOT_CONFIGURED,
    CHANNEL_DISABLED,
    COOLDOWN_ACTIVE,
    RATE_LIMITED,
    DAILY_LIMIT_REACHED,
    DUPLICATE_PHONE,
    DUPLICATE_EMAIL,
    INVALID_EMAIL,
    PHONE_NOT_REGISTERED,
    INVALID_PHONE,
    FAILED
}

data class OtpRequestResult(
    val status: OtpDeliveryStatus,
    val normalizedPhone: String = "",
    val channel: OtpDeliveryChannel = OtpDeliveryChannel.SMS,
    val countryIso: String = "BD",
    val challengeId: String = "",
    val resendAvailableAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    val cooldownSecondsRemaining: Int = 0,
    val detailMessage: String = ""
)

enum class MobileAuthErrorCode {
    INVALID_NAME,
    INVALID_PHONE,
    INVALID_EMAIL,
    PIN_INVALID_RULE,
    PIN_MISMATCH,
    DUPLICATE_PHONE,
    DUPLICATE_EMAIL,
    PHONE_NOT_REGISTERED,
    ACCOUNT_BLOCKED,
    INCORRECT_PIN,
    DEVICE_VERIFICATION_REQUIRED,
    OTP_MISSING_OR_FORMAT,
    OTP_NOT_REQUESTED_OR_UNCONFIGURED,
    OTP_EXPIRED,
    OTP_LOCKED,
    OTP_INVALID,
    CHANNEL_DISABLED,
    REGISTRATION_DISABLED,
    LOGIN_DISABLED,
    RECOVERY_DISABLED
}

class MobileAuthException(
    val code: MobileAuthErrorCode,
    message: String
) : IllegalStateException(message)

sealed interface GatewayProbeResult {
    data class Verified(val endpoint: String, val detail: String) : GatewayProbeResult
    data object Unconfigured : GatewayProbeResult
    data class Failed(val reason: String) : GatewayProbeResult
}

interface SmsDispatchGateway {
    fun isLiveGatewayConfigured(): Boolean

    fun isChannelGatewayConfigured(
        channel: OtpDeliveryChannel,
        endpointOverride: String = ""
    ): Boolean = when (channel) {
        OtpDeliveryChannel.SMS -> endpointOverride.trim().isNotBlank() || isLiveGatewayConfigured()
        else -> endpointOverride.trim().isNotBlank()
    }

    suspend fun probeChannelGatewayConnectivity(
        channel: OtpDeliveryChannel,
        endpointOverride: String = ""
    ): GatewayProbeResult = if (isChannelGatewayConfigured(channel, endpointOverride)) {
        GatewayProbeResult.Verified(endpointOverride.trim().ifBlank { "CONFIGURED" }, "Gateway verified")
    } else {
        GatewayProbeResult.Unconfigured
    }

    suspend fun sendVerificationSms(
        phoneNumber: String,
        code: String,
        appHashSignature: String,
        language: AppLanguage,
        purpose: String
    ): SmsDispatchResult

    suspend fun sendVerificationOtp(
        channel: OtpDeliveryChannel,
        target: String,
        countryIso: String,
        code: String,
        appHashSignature: String,
        language: AppLanguage,
        purpose: String,
        endpointOverride: String = "",
        providerName: String = "",
        templateText: String = "",
        expiryMinutes: Int = 6
    ): SmsDispatchResult {
        return if (channel == OtpDeliveryChannel.SMS) {
            sendVerificationSms(target, code, appHashSignature, language, purpose)
        } else {
            SmsDispatchResult.GatewayNotConfigured
        }
    }
}

object GatewayConfigResolver {
    private fun readBuildConfigString(fieldName: String): String {
        return runCatching {
            val field = BuildConfig::class.java.getField(fieldName)
            (field.get(null) as? String).orEmpty().trim()
        }.getOrDefault("")
    }

    fun smsGatewayUrl(): String = readBuildConfigString("YOU_DVD_SMS_GATEWAY_URL")

    fun whatsappGatewayUrl(): String = readBuildConfigString("YOU_DVD_WHATSAPP_GATEWAY_URL")

    fun callGatewayUrl(): String = readBuildConfigString("YOU_DVD_CALL_GATEWAY_URL")

    fun emailGatewayUrl(): String = readBuildConfigString("YOU_DVD_EMAIL_GATEWAY_URL")

    fun smsSenderId(): String = readBuildConfigString("YOU_DVD_SMS_SENDER_ID").ifBlank { "YOU DVD" }

    fun endpointForChannel(channel: OtpDeliveryChannel): String = when (channel) {
        OtpDeliveryChannel.SMS -> smsGatewayUrl()
        OtpDeliveryChannel.WHATSAPP -> whatsappGatewayUrl()
        OtpDeliveryChannel.CALL -> callGatewayUrl()
        OtpDeliveryChannel.EMAIL -> emailGatewayUrl()
    }

    fun isSafeGatewayUrl(rawUrl: String): Boolean {
        val clean = rawUrl.trim()
        if (clean.isBlank()) return false
        return clean.startsWith("https://", ignoreCase = true) ||
            clean.startsWith("http://127.0.0.1", ignoreCase = true) ||
            clean.startsWith("http://localhost", ignoreCase = true) ||
            clean.startsWith("http://10.0.2.2", ignoreCase = true)
    }
}

class HttpSmsDispatchGateway(
    private val gatewayUrlProvider: () -> String = { GatewayConfigResolver.smsGatewayUrl() },
    private val senderIdProvider: () -> String = { GatewayConfigResolver.smsSenderId() },
    private val channelEndpointProvider: (OtpDeliveryChannel) -> String = { ch ->
        GatewayConfigResolver.endpointForChannel(ch)
    },
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) : SmsDispatchGateway {

    override fun isLiveGatewayConfigured(): Boolean = gatewayUrlProvider().trim().isNotBlank()

    override fun isChannelGatewayConfigured(
        channel: OtpDeliveryChannel,
        endpointOverride: String
    ): Boolean {
        val resolved = resolveUrl(channel, endpointOverride)
        return GatewayConfigResolver.isSafeGatewayUrl(resolved)
    }

    private fun resolveUrl(channel: OtpDeliveryChannel, endpointOverride: String): String {
        val overrideUrl = endpointOverride.trim()
        if (overrideUrl.isNotBlank()) return overrideUrl
        val channelUrl = channelEndpointProvider(channel).trim()
        if (channelUrl.isNotBlank()) return channelUrl
        return if (channel == OtpDeliveryChannel.SMS) gatewayUrlProvider().trim() else ""
    }

    override suspend fun probeChannelGatewayConnectivity(
        channel: OtpDeliveryChannel,
        endpointOverride: String
    ): GatewayProbeResult {
        val url = resolveUrl(channel, endpointOverride)
        if (url.isBlank()) return GatewayProbeResult.Unconfigured
        if (!GatewayConfigResolver.isSafeGatewayUrl(url)) {
            return GatewayProbeResult.Failed("Unsafe gateway URL scheme; HTTPS is required.")
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("action", "health_check")
                    put("probeOnly", true)
                    put("channel", channel.id)
                    put("senderId", senderIdProvider())
                }.toString()
                val request = Request.Builder()
                    .url(url)
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        GatewayProbeResult.Failed("${channel.id} gateway probe HTTP ${response.code}: ${body.take(140)}")
                    } else {
                        val json = runCatching { JSONObject(body) }.getOrNull()
                        val configuredFlag = json?.optBoolean("configured", true) ?: true
                        val okFlag = json?.optBoolean("ok", true) ?: true
                        if (!configuredFlag || !okFlag) {
                            val msg = json?.optString("error").orEmpty().ifBlank { "${channel.id} server reported unconfigured provider" }
                            GatewayProbeResult.Failed(msg)
                        } else {
                            GatewayProbeResult.Verified(url, "HTTP ${response.code} OK")
                        }
                    }
                }
            }.getOrElse { err ->
                GatewayProbeResult.Failed(err.localizedMessage ?: "${channel.id} gateway unreachable")
            }
        }
    }

    override suspend fun sendVerificationSms(
        phoneNumber: String,
        code: String,
        appHashSignature: String,
        language: AppLanguage,
        purpose: String
    ): SmsDispatchResult {
        return sendVerificationOtp(
            channel = OtpDeliveryChannel.SMS,
            target = phoneNumber,
            countryIso = "BD",
            code = code,
            appHashSignature = appHashSignature,
            language = language,
            purpose = purpose
        )
    }

    override suspend fun sendVerificationOtp(
        channel: OtpDeliveryChannel,
        target: String,
        countryIso: String,
        code: String,
        appHashSignature: String,
        language: AppLanguage,
        purpose: String,
        endpointOverride: String,
        providerName: String,
        templateText: String,
        expiryMinutes: Int
    ): SmsDispatchResult {
        val url = resolveUrl(channel, endpointOverride)
        if (url.isBlank()) {
            return SmsDispatchResult.GatewayNotConfigured
        }
        if (!GatewayConfigResolver.isSafeGatewayUrl(url)) {
            return SmsDispatchResult.Failed("Unsafe gateway URL scheme; HTTPS is required.")
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("channel", channel.id)
                    put("phoneNumber", target)
                    put("target", target)
                    put("countryIso", countryIso)
                    put("code", code)
                    put("appHash", appHashSignature)
                    put("language", language.code)
                    put("purpose", purpose)
                    put("senderId", senderIdProvider())
                    put("providerName", providerName.ifBlank { "YOU_DVD_${channel.id}_GATEWAY" })
                    put("templateText", templateText)
                    put("expiryMinutes", expiryMinutes)
                }.toString()

                val request = Request.Builder()
                    .url(url)
                    .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        SmsDispatchResult.Failed("${channel.id} gateway HTTP ${response.code}: ${body.take(160)}")
                    } else {
                        val ref = runCatching { JSONObject(body).optString("referenceId") }.getOrDefault("")
                        SmsDispatchResult.Dispatched(
                            providerName = providerName.ifBlank { "YOU_DVD_${channel.id}_GATEWAY" },
                            referenceId = ref.ifBlank { "${channel.id.lowercase()}_${System.currentTimeMillis()}" }
                        )
                    }
                }
            }.getOrElse { err ->
                SmsDispatchResult.Failed(err.localizedMessage ?: "${channel.id} gateway network error")
            }
        }
    }
}

object SmsRetrieverHelper {
    private const val TAG = "SmsRetrieverHelper"
    private val FIVE_DIGIT_CODE_REGEX = Regex("(?<!\\d)\\d{5}(?!\\d)")

    fun extractFiveDigitCode(smsMessage: String?): String? {
        if (smsMessage.isNullOrBlank()) return null
        return FIVE_DIGIT_CODE_REGEX.find(smsMessage)?.value
    }

    fun formatSmsRetrieverBody(
        code: String,
        appHash: String,
        senderName: String = "YOU DVD"
    ): String {
        val cleanHash = appHash.trim().ifBlank { "youdvd00000" }
        return "<#> $senderName verification code: $code\n$cleanHash"
    }

    @Suppress("DEPRECATION")
    fun computeAppHashSignatures(context: Context): List<String> {
        return runCatching {
            val packageName = context.packageName
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                info.signingInfo?.apkContentsSigners?.toList().orEmpty()
            } else {
                val info = context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNATURES
                )
                info.signatures?.toList().orEmpty()
            }
            signatures.mapNotNull { sig ->
                computeHashForSignature(packageName, sig.toCharsString())
            }
        }.getOrDefault(emptyList())
    }

    fun computeHashForSignature(packageName: String, signatureHex: String): String? {
        return runCatching {
            val appInfo = "$packageName $signatureHex"
            val digest = MessageDigest.getInstance("SHA-256").digest(appInfo.toByteArray(Charsets.UTF_8))
            val truncated = digest.copyOfRange(0, 9)
            val base64 = Base64.encodeToString(truncated, Base64.NO_PADDING or Base64.NO_WRAP)
            base64.take(11)
        }.getOrNull()
    }

    fun registerSmsRetrieverReceiver(
        context: Context,
        onCodeDetected: (String) -> Unit
    ): BroadcastReceiver? {
        runCatching {
            SmsRetriever.getClient(context).startSmsRetriever()
        }.onFailure { err ->
            Log.d(TAG, "SmsRetriever client start skipped: ${err.message}")
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != SmsRetriever.SMS_RETRIEVED_ACTION) return
                val extras: Bundle = intent.extras ?: return
                val status: Status = extractStatus(extras) ?: return
                if (status.statusCode == CommonStatusCodes.SUCCESS) {
                    val message = extras.getString(SmsRetriever.EXTRA_SMS_MESSAGE)
                    val code = extractFiveDigitCode(message)
                    if (!code.isNullOrBlank()) {
                        onCodeDetected(code)
                    }
                }
            }
        }

        return runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION),
                SmsRetriever.SEND_PERMISSION,
                null,
                ContextCompat.RECEIVER_EXPORTED
            )
            receiver
        }.onFailure { err ->
            Log.w(TAG, "Failed registering SMS Retriever receiver: ${err.message}")
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun extractStatus(extras: Bundle): Status? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(SmsRetriever.EXTRA_STATUS, Status::class.java)
        } else {
            extras.getParcelable(SmsRetriever.EXTRA_STATUS)
        }
    }
}
