package com.example.cloud

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class ExternalSearchProvider {
    LOCAL_AND_FIRESTORE,
    ALGOLIA,
    TYPESENSE
}

data class ExternalSearchCredentials(
    val provider: ExternalSearchProvider = ExternalSearchProvider.LOCAL_AND_FIRESTORE,
    val appIdOrHost: String = "",
    val apiKey: String = "",
    val indexName: String = "tubox_search_index"
)

data class ExternalSearchStatus(
    val configured: Boolean,
    val provider: ExternalSearchProvider,
    val statusTextBn: String,
    val statusTextEn: String
)

/**
 * Optional external search engine client supporting Algolia REST and Typesense REST APIs
 * when Owner provides credentials in Owner Panel -> Search Management.
 * Safely reports UNCONFIGURED when external credentials are not supplied so search uses
 * TUBOX's built-in Room + Cloud Firestore search_index engine.
 */
class ExternalSearchEngineClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    fun evaluateStatus(creds: ExternalSearchCredentials): ExternalSearchStatus = when (creds.provider) {
        ExternalSearchProvider.LOCAL_AND_FIRESTORE -> ExternalSearchStatus(
            configured = true,
            provider = creds.provider,
            statusTextBn = "বিল্ট-ইন Room + Firestore সার্চ ইঞ্জিন সক্রিয় (Algolia/Typesense ঐচ্ছিক)",
            statusTextEn = "Built-in Room + Firestore search index active (Algolia/Typesense optional)"
        )
        ExternalSearchProvider.ALGOLIA -> {
            val ok = creds.appIdOrHost.isNotBlank() && creds.apiKey.isNotBlank()
            ExternalSearchStatus(
                configured = ok,
                provider = creds.provider,
                statusTextBn = if (ok) "Algolia ক্লাউড সার্চ কনফিগার করা হয়েছে (${creds.indexName})"
                else "Algolia Application ID ও Admin/Search Key দেওয়া হয়নি (অসংযুক্ত)",
                statusTextEn = if (ok) "Algolia configured (${creds.indexName})" else "Algolia credentials missing"
            )
        }
        ExternalSearchProvider.TYPESENSE -> {
            val ok = creds.appIdOrHost.isNotBlank() && creds.apiKey.isNotBlank()
            ExternalSearchStatus(
                configured = ok,
                provider = creds.provider,
                statusTextBn = if (ok) "Typesense সার্ভার কনফিগার করা হয়েছে (${creds.indexName})"
                else "Typesense Host URL ও API Key দেওয়া হয়নি (অসংযুক্ত)",
                statusTextEn = if (ok) "Typesense configured (${creds.indexName})" else "Typesense credentials missing"
            )
        }
    }

    suspend fun pushDocuments(
        creds: ExternalSearchCredentials,
        docs: List<Map<String, Any>>
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (creds.provider == ExternalSearchProvider.LOCAL_AND_FIRESTORE) {
            return@withContext Result.success(docs.size)
        }
        if (creds.appIdOrHost.isBlank() || creds.apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("External search credentials are missing."))
        }
        try {
            when (creds.provider) {
                ExternalSearchProvider.ALGOLIA -> {
                    val requests = JSONArray()
                    docs.forEach { doc ->
                        val bodyJson = JSONObject()
                        doc.forEach { (k, v) -> bodyJson.put(k, v) }
                        requests.put(
                            JSONObject()
                                .put("action", "updateObject")
                                .put("body", bodyJson)
                        )
                    }
                    val payload = JSONObject().put("requests", requests).toString()
                    val url = "https://${creds.appIdOrHost.trim()}-dsn.algolia.net/1/indexes/${creds.indexName}/batch"
                    val req = Request.Builder()
                        .url(url)
                        .post(payload.toRequestBody("application/json".toMediaType()))
                        .header("X-Algolia-Application-Id", creds.appIdOrHost.trim())
                        .header("X-Algolia-API-Key", creds.apiKey.trim())
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            return@withContext Result.failure(IllegalStateException("Algolia HTTP ${resp.code}: ${resp.body?.string().orEmpty()}"))
                        }
                    }
                    Result.success(docs.size)
                }
                ExternalSearchProvider.TYPESENSE -> {
                    val jsonl = docs.joinToString("\n") { map ->
                        JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }.toString()
                    }
                    val baseUrl = creds.appIdOrHost.trim().trimEnd('/')
                    val url = "$baseUrl/collections/${creds.indexName}/documents/import?action=upsert"
                    val req = Request.Builder()
                        .url(url)
                        .post(jsonl.toRequestBody("text/plain".toMediaType()))
                        .header("X-TYPESENSE-API-KEY", creds.apiKey.trim())
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            return@withContext Result.failure(IllegalStateException("Typesense HTTP ${resp.code}: ${resp.body?.string().orEmpty()}"))
                        }
                    }
                    Result.success(docs.size)
                }
                ExternalSearchProvider.LOCAL_AND_FIRESTORE -> Result.success(docs.size)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
