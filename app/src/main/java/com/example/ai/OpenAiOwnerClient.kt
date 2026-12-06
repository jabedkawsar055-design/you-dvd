package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class OpenAiToolCallRequest(
    val id: String,
    val name: String,
    val argumentsJson: JSONObject
)

sealed class OpenAiTurnResult {
    data class FinalAnswer(val text: String) : OpenAiTurnResult()
    data class ToolCallsRequested(
        val assistantMessageJson: JSONObject,
        val toolCalls: List<OpenAiToolCallRequest>
    ) : OpenAiTurnResult()
    data class Error(val reasonBn: String, val httpCode: Int = 0) : OpenAiTurnResult()
}

/**
 * Real OpenAI Chat Completions + Tool Calling REST client over OkHttp.
 * Ready for future/live activation whenever the App Owner supplies an OpenAI API key and turns connection ON.
 */
class OpenAiOwnerClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        private const val MODELS_URL = "https://api.openai.com/v1/models"
        private const val CHAT_URL = "https://api.openai.com/v1/chat/completions"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    suspend fun verifyConnection(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(MODELS_URL)
                .header("Authorization", "Bearer $apiKey")
                .get()
                .build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val msg = when (resp.code) {
                        401 -> "API Key সঠিক নয় (HTTP 401 Unauthorized)।"
                        429 -> "OpenAI কোটা বা রেট লিমিট পূর্ণ (HTTP 429)।"
                        else -> "OpenAI সংযোগ ব্যর্থ (HTTP ${resp.code})।"
                    }
                    throw IllegalStateException(msg)
                }
                "OpenAI API সংযোগ সফলভাবে যাচাই হয়েছে (HTTP ${resp.code})।"
            }
        }
    }

    suspend fun requestCompletion(
        apiKey: String,
        model: String,
        messagesArray: JSONArray,
        toolsArray: JSONArray
    ): OpenAiTurnResult = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("model", model.ifBlank { "gpt-4o-mini" })
                put("messages", messagesArray)
                put("tools", toolsArray)
                put("tool_choice", "auto")
                put("temperature", 0.2)
            }
            val request = Request.Builder()
                .url(CHAT_URL)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errDetail = runCatching {
                        JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("")
                    return@use OpenAiTurnResult.Error(
                        reasonBn = when (resp.code) {
                            401 -> "OpenAI API Key সঠিক নয় (401)।"
                            429 -> "OpenAI API কোটা বা রেট লিমিট শেষ (429)।"
                            else -> "OpenAI API ত্রুটি (${resp.code}): ${errDetail.ifBlank { "সংযোগ ব্যর্থ" }}"
                        },
                        httpCode = resp.code
                    )
                }

                val root = JSONObject(rawBody)
                val choiceMsg = root.getJSONArray("choices").getJSONObject(0).getJSONObject("message")
                val toolCallsJson = choiceMsg.optJSONArray("tool_calls")
                if (toolCallsJson != null && toolCallsJson.length() > 0) {
                    val parsedCalls = mutableListOf<OpenAiToolCallRequest>()
                    for (i in 0 until toolCallsJson.length()) {
                        val tc = toolCallsJson.getJSONObject(i)
                        val fn = tc.getJSONObject("function")
                        val argsStr = fn.optString("arguments", "{}")
                        val argsObj = runCatching { JSONObject(argsStr) }.getOrDefault(JSONObject())
                        parsedCalls += OpenAiToolCallRequest(
                            id = tc.optString("id"),
                            name = fn.optString("name"),
                            argumentsJson = argsObj
                        )
                    }
                    OpenAiTurnResult.ToolCallsRequested(choiceMsg, parsedCalls)
                } else {
                    val text = choiceMsg.optString("content").ifBlank { "কাজ সম্পন্ন হয়েছে।" }
                    OpenAiTurnResult.FinalAnswer(text)
                }
            }
        }.getOrElse { err ->
            OpenAiTurnResult.Error("ইন্টারনেট বা OpenAI API সংযোগ পাওয়া যায়নি: ${err.message ?: "নেটওয়ার্ক ত্রুটি"}")
        }
    }

    fun buildOwnerToolsSchema(): JSONArray {
        val tools = JSONArray()
        tools.put(
            toolDef(
                name = "inspect_owner_settings",
                description = "Read all current YOU DVD Owner Panel settings (which settings are ON/OFF, numbers, descriptions, and AI permissions).",
                properties = JSONObject()
            )
        )
        tools.put(
            toolDef(
                name = "set_owner_boolean_setting",
                description = "Turn a YOU DVD Owner Panel boolean setting ON or OFF (subject to Owner permission & approval checks).",
                properties = JSONObject().apply {
                    put("settingKey", JSONObject().apply {
                        put("type", "string")
                        put("description", "Exact setting key such as nidVerificationEnabled, shortsEnabled, liveStreamingEnabled, downloadsEnabled, commentsEnabled, guestWatchingEnabled, internationalPaymentsEnabled, faceVerificationEnabled, ownerCallEnabled, copyrightAutoCheckEnabled, uploadSecurityScanEnabled, autoHoldAbusiveUploads.")
                    })
                    put("enabled", JSONObject().apply {
                        put("type", "boolean")
                        put("description", "true to turn ON, false to turn OFF")
                    })
                },
                required = listOf("settingKey", "enabled")
            )
        )
        tools.put(
            toolDef(
                name = "scan_all_videos",
                description = "Scan all videos & comments for obscenity, profanity, threats, harassment, violence, and safety threats.",
                properties = JSONObject()
            )
        )
        tools.put(
            toolDef(
                name = "scan_copyright_claims",
                description = "Audit all videos and copyright claims for audio/video matching and copyright violations.",
                properties = JSONObject()
            )
        )
        tools.put(
            toolDef(
                name = "audit_channels_and_verifications",
                description = "Inspect channel verification submissions, NID/photo evidence, and suspicious channels.",
                properties = JSONObject()
            )
        )
        tools.put(
            toolDef(
                name = "audit_users_activity",
                description = "Inspect users for spam, fake activity, reports, and suspicious behavior.",
                properties = JSONObject()
            )
        )
        tools.put(
            toolDef(
                name = "scan_security_and_malware",
                description = "Run file/link/virus security scanner across uploaded videos and channels.",
                properties = JSONObject()
            )
        )
        tools.put(
            toolDef(
                name = "inspect_all_reports",
                description = "Examine all user complaints and reports with evidence and prepare owner decisions.",
                properties = JSONObject()
            )
        )
        tools.put(
            toolDef(
                name = "generate_ai_activity_report",
                description = "Generate today's comprehensive AI activity & Owner Panel governance report.",
                properties = JSONObject()
            )
        )
        return tools
    }

    private fun toolDef(
        name: String,
        description: String,
        properties: JSONObject,
        required: List<String> = emptyList()
    ): JSONObject {
        val params = JSONObject().apply {
            put("type", "object")
            put("properties", properties)
            if (required.isNotEmpty()) {
                put("required", JSONArray(required))
            }
        }
        val fn = JSONObject().apply {
            put("name", name)
            put("description", description)
            put("parameters", params)
        }
        return JSONObject().apply {
            put("type", "function")
            put("function", fn)
        }
    }
}
