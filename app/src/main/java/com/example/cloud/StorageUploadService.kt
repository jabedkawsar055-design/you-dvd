package com.example.cloud

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class StorageUploadOutcome(
    val success: Boolean,
    val downloadUrl: String = "",
    val objectPath: String = "",
    val httpCode: Int = 0,
    val statusCodeName: String = "UNCONFIGURED",
    val messageBn: String,
    val messageEn: String
)

private class ProgressBytesRequestBody(
    private val bytes: ByteArray,
    private val contentType: MediaType,
    private val onProgress: (percent: Int, uploadedBytes: Long, totalBytes: Long) -> Unit
) : RequestBody() {
    override fun contentType(): MediaType = contentType
    override fun contentLength(): Long = bytes.size.toLong()

    override fun writeTo(sink: BufferedSink) {
        val total = bytes.size.toLong().coerceAtLeast(1L)
        val chunkSize = 16 * 1024
        var offset = 0
        while (offset < bytes.size) {
            val count = minOf(chunkSize, bytes.size - offset)
            sink.write(bytes, offset, count)
            offset += count
            val pct = ((offset.toLong() * 100L) / total).toInt().coerceIn(0, 100)
            onProgress(pct, offset.toLong(), total)
        }
    }
}

/**
 * Uploads user media to Firebase Storage REST API against the provisioned project's
 * bucket (`google_storage_bucket` in google-services.json) using Firebase Auth ID token,
 * streaming chunked upload progress callbacks (0%..100%).
 */
class StorageUploadService(
    private val context: Context,
    private val signInHelper: GoogleSignInHelper,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    fun configuredBucketName(): String {
        val resId = context.resources.getIdentifier("google_storage_bucket", "string", context.packageName)
        return if (resId != 0) context.getString(resId) else ""
    }

    suspend fun uploadBytes(
        objectPath: String,
        contentType: String,
        bytes: ByteArray,
        onProgress: (percent: Int, uploadedBytes: Long, totalBytes: Long) -> Unit = { _, _, _ -> }
    ): StorageUploadOutcome = withContext(Dispatchers.IO) {
        val bucket = configuredBucketName()
        if (bucket.isBlank()) {
            return@withContext StorageUploadOutcome(
                success = false,
                statusCodeName = "UNCONFIGURED",
                messageBn = "Firebase Storage bucket কনফিগার করা নেই (google-services.json অনুপস্থিত)।",
                messageEn = "Firebase Storage bucket is not configured (Firebase setup required)."
            )
        }
        val idToken = signInHelper.fetchFreshIdToken()
        if (idToken.isNullOrBlank()) {
            return@withContext StorageUploadOutcome(
                success = false,
                statusCodeName = "AUTH_REQUIRED",
                messageBn = "ক্লাউড ভিডিও আপলোড করতে আগে Google Sign-In করুন (Firebase Auth টোকেন প্রয়োজন)।",
                messageEn = "Google Sign-In is required before uploading files to Firebase Storage."
            )
        }

        val encodedPath = URLEncoder.encode(objectPath.trimStart('/'), "UTF-8")
        val url = "https://firebasestorage.googleapis.com/v0/b/$bucket/o?uploadType=media&name=$encodedPath"
        try {
            val requestBody = ProgressBytesRequestBody(bytes, contentType.toMediaType(), onProgress)
            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .header("Authorization", "Firebase $idToken")
                .header("Content-Type", contentType)
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val json = JSONObject(body)
                    val token = json.optString("downloadTokens")
                    val dlUrl = if (token.isNotBlank()) {
                        "https://firebasestorage.googleapis.com/v0/b/$bucket/o/$encodedPath?alt=media&token=$token"
                    } else {
                        "https://firebasestorage.googleapis.com/v0/b/$bucket/o/$encodedPath?alt=media"
                    }
                    onProgress(100, bytes.size.toLong(), bytes.size.toLong())
                    StorageUploadOutcome(
                        success = true,
                        downloadUrl = dlUrl,
                        objectPath = objectPath,
                        httpCode = resp.code,
                        statusCodeName = "CONNECTED",
                        messageBn = "Firebase Storage-এ ফাইল সফলভাবে আপলোড হয়েছে।",
                        messageEn = "Uploaded successfully to Firebase Storage."
                    )
                } else {
                    Log.w("StorageUpload", "Storage upload HTTP ${resp.code}: $body")
                    val reasonBn = when (resp.code) {
                        403 -> "Firebase Console-এ Storage Rules বা Storage bucket সক্রিয় না থাকায় অনুমতি মেলেনি (HTTP 403)।"
                        404 -> "Firebase Console-এ Storage (Bucket: $bucket) এখনো চালু/তৈরি করা হয়নি (HTTP 404)।"
                        else -> "Storage আপলোড ব্যর্থ হয়েছে (HTTP ${resp.code})।"
                    }
                    StorageUploadOutcome(
                        success = false,
                        objectPath = objectPath,
                        httpCode = resp.code,
                        statusCodeName = if (resp.code == 404 || resp.code == 403) "SETUP_REQUIRED" else "ERROR",
                        messageBn = reasonBn,
                        messageEn = "Storage upload failed with HTTP ${resp.code}: $body"
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("StorageUpload", "Network error during Storage upload", e)
            StorageUploadOutcome(
                success = false,
                objectPath = objectPath,
                statusCodeName = "NETWORK_ERROR",
                messageBn = "নেটওয়ার্ক ত্রুটি: ${e.message ?: "Storage সার্ভারের সাথে সংযোগ হয়নি"}",
                messageEn = "Network error: ${e.message}"
            )
        }
    }

    suspend fun uploadContentUri(
        objectPath: String,
        uriString: String,
        fallbackMime: String = "video/mp4",
        onProgress: (percent: Int, uploadedBytes: Long, totalBytes: Long) -> Unit = { _, _, _ -> }
    ): StorageUploadOutcome = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext StorageUploadOutcome(
                success = false,
                statusCodeName = "INVALID_URI",
                messageBn = "ভুল মিডিয়া লিংক।",
                messageEn = "Invalid media URI"
            )
        val mime = context.contentResolver.getType(uri) ?: fallbackMime
        val bytes = runCatching {
            val stream: InputStream? = if (uri.scheme == "file" || uri.scheme.isNullOrBlank()) {
                File(uri.path ?: "").inputStream()
            } else {
                context.contentResolver.openInputStream(uri)
            }
            stream?.use { it.readBytes() }
        }.getOrNull() ?: return@withContext StorageUploadOutcome(
            success = false,
            statusCodeName = "READ_FAILED",
            messageBn = "স্থানীয় ফাইল পড়া যায়নি।",
            messageEn = "Could not read local file bytes."
        )
        uploadBytes(objectPath = objectPath, contentType = mime, bytes = bytes, onProgress = onProgress)
    }
}
