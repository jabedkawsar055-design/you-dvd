package com.example.media

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import com.example.animation.CountryEventMediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

data class PersistedMediaAsset(
    val localUri: String,
    val mimeType: String,
    val mediaType: CountryEventMediaType,
    val fileSizeBytes: Long
)

object MediaAssetStorageHelper {
    private const val MAX_LOGO_BYTES = 15L * 1024L * 1024L
    private const val MAX_ANIMATION_BYTES = 60L * 1024L * 1024L

    private val allowedLogoExts = setOf("jpg", "jpeg", "png", "webp")
    private val allowedAnimationExts = setOf("jpg", "jpeg", "png", "webp", "gif", "mp4")

    /**
     * Copies a Photo-Picker `content://` or `file://` URI into permanent app-private storage
     * (`context.filesDir/youdvd_brand_media/<folderName>/`) so permissions never expire across restarts.
     * Requires zero broad storage permissions (Google Play Policy compliant).
     */
    suspend fun persistLogoAsset(context: Context, sourceUri: Uri): Result<PersistedMediaAsset> =
        persistPickedAsset(
            context = context,
            sourceUri = sourceUri,
            folderName = "logos",
            allowedExtensions = allowedLogoExts,
            maxBytes = MAX_LOGO_BYTES
        )

    suspend fun persistCustomAnimationAsset(context: Context, sourceUri: Uri): Result<PersistedMediaAsset> =
        persistPickedAsset(
            context = context,
            sourceUri = sourceUri,
            folderName = "custom_animations",
            allowedExtensions = allowedAnimationExts,
            maxBytes = MAX_ANIMATION_BYTES
        )

    suspend fun persistCountryAnimationAsset(context: Context, sourceUri: Uri): Result<PersistedMediaAsset> =
        persistPickedAsset(
            context = context,
            sourceUri = sourceUri,
            folderName = "country_animations",
            allowedExtensions = allowedAnimationExts,
            maxBytes = MAX_ANIMATION_BYTES
        )

    private suspend fun persistPickedAsset(
        context: Context,
        sourceUri: Uri,
        folderName: String,
        allowedExtensions: Set<String>,
        maxBytes: Long
    ): Result<PersistedMediaAsset> = withContext(Dispatchers.IO) {
        val rawUri = sourceUri.toString().trim()
        if (rawUri.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ফাইল নির্বাচিত হয়নি।"))
        }

        val mime = runCatching { context.contentResolver.getType(sourceUri) }.getOrNull().orEmpty()
        val extFromMime = if (mime.isNotBlank()) {
            MimeTypeMap.getSingleton().getExtensionFromMimeType(mime).orEmpty()
        } else ""
        val extFromUri = rawUri.substringBefore('?').substringAfterLast('.', "").lowercase(Locale.ROOT)
        val resolvedExt = extFromMime.ifBlank { extFromUri }.ifBlank { "png" }.lowercase(Locale.ROOT)

        if (resolvedExt !in allowedExtensions && !isAllowedMime(mime, allowedExtensions)) {
            return@withContext Result.failure(
                IllegalArgumentException("অসমর্থিত ফাইল ফরম্যাট ($resolvedExt)। অনুমোদিত: ${allowedExtensions.joinToString(", ").uppercase(Locale.ROOT)}")
            )
        }

        val inputStream = runCatching {
            when (sourceUri.scheme?.lowercase(Locale.ROOT)) {
                "file" -> sourceUri.path?.let { File(it) }?.takeIf { it.exists() }?.inputStream()
                else -> context.contentResolver.openInputStream(sourceUri)
            }
        }.getOrNull()

        if (inputStream == null) {
            return@withContext Result.failure(IllegalStateException("নির্বাচিত ফাইলটি পড়া যায়নি। অনুগ্রহ করে আবার নির্বাচন করুন।"))
        }

        val targetDir = File(context.filesDir, "youdvd_brand_media/$folderName").apply { mkdirs() }
        val destFile = File(targetDir, "asset_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$resolvedExt")

        try {
            var totalBytes = 0L
            val headerSample = ByteArray(16)
            var headerCaptured = 0
            inputStream.use { input ->
                destFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        if (headerCaptured < headerSample.size) {
                            val take = minOf(read, headerSample.size - headerCaptured)
                            System.arraycopy(buffer, 0, headerSample, headerCaptured, take)
                            headerCaptured += take
                        }
                        totalBytes += read
                        if (totalBytes > maxBytes) {
                            destFile.delete()
                            return@withContext Result.failure(
                                IllegalArgumentException("ফাইলের সাইজ সীমার চেয়ে বড় (সর্বোচ্চ ${maxBytes / (1024L * 1024L)} MB)।")
                            )
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (totalBytes <= 0L) {
                destFile.delete()
                return@withContext Result.failure(IllegalArgumentException("খালি (0 Byte) ফাইল অনুমোদিত নয়।"))
            }
            val headerError = validateFileSecurityAndSignature(headerSample, headerCaptured, resolvedExt)
            if (headerError != null) {
                destFile.delete()
                return@withContext Result.failure(IllegalArgumentException(headerError))
            }
            val detectedType = CountryEventMediaType.detect(destFile.absolutePath, mime)
            Result.success(
                PersistedMediaAsset(
                    localUri = Uri.fromFile(destFile).toString(),
                    mimeType = mime.ifBlank { inferMime(resolvedExt) },
                    mediaType = detectedType,
                    fileSizeBytes = totalBytes
                )
            )
        } catch (e: Exception) {
            destFile.delete()
            Result.failure(e)
        }
    }

    internal fun validateFileSecurityAndSignature(header: ByteArray, length: Int, ext: String): String? {
        if (length < 4) {
            return "ফাইলটি সম্পূর্ণ বা বৈধ মিডিয়া ফাইল নয়।"
        }
        // Block executable / script / HTML disguised uploads
        val asciiPrefix = String(header, 0, minOf(length, 16), Charsets.US_ASCII).lowercase(Locale.ROOT)
        val isExeOrElf = (header[0] == 0x4D.toByte() && header[1] == 0x5A.toByte()) || // MZ (.exe/.dll)
            (header[0] == 0x7F.toByte() && header[1] == 0x45.toByte() && header[2] == 0x4C.toByte() && header[3] == 0x46.toByte()) || // ELF
            asciiPrefix.startsWith("#!") ||
            asciiPrefix.startsWith("<script") ||
            asciiPrefix.startsWith("<html") ||
            asciiPrefix.startsWith("<!doc") ||
            asciiPrefix.startsWith("<svg")
        if (isExeOrElf) {
            return "নিরাপত্তার কারণে এক্সিকিউটেবল বা স্ক্রিপ্ট ফাইল গ্রহণযোগ্য নয়।"
        }

        val isPng = header[0] == 0x89.toByte() && header[1] == 0x50.toByte() && header[2] == 0x4E.toByte() && header[3] == 0x47.toByte()
        val isJpg = header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()
        val isGif = asciiPrefix.startsWith("gif87a") || asciiPrefix.startsWith("gif89a")
        val isWebp = length >= 12 && asciiPrefix.startsWith("riff") && asciiPrefix.substring(8, 12) == "webp"
        val isMp4 = length >= 8 && asciiPrefix.substring(4, 8) == "ftyp"
        val isKnownMediaSignature = isPng || isJpg || isGif || isWebp || isMp4

        if (!isKnownMediaSignature) {
            return "ফাইলের ভেতরের ধরন ($ext) নিরাপদ ও বৈধ মিডিয়া সিগনেচারের সাথে মিলছে না।"
        }
        return null
    }

    private fun isAllowedMime(mime: String, allowedExts: Set<String>): Boolean {
        val m = mime.lowercase(Locale.ROOT)
        if ("image/jpeg" in m || "image/jpg" in m) return "jpg" in allowedExts || "jpeg" in allowedExts
        if ("image/png" in m) return "png" in allowedExts
        if ("image/webp" in m) return "webp" in allowedExts
        if ("image/gif" in m) return "gif" in allowedExts
        if ("video/mp4" in m) return "mp4" in allowedExts
        return false
    }

    private fun inferMime(ext: String): String = when (ext.lowercase(Locale.ROOT)) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "mp4" -> "video/mp4"
        else -> "application/octet-stream"
    }
}
