package com.example.model

import org.json.JSONArray
import org.json.JSONObject

data class ShortClipSegment(
    val id: String,
    val uri: String,
    val sourceType: String = "CAMERA", // "CAMERA" or "GALLERY"
    val durationMs: Long = 5_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val speed: Float = 1.0f,
    val recordedOrder: Int = 0
) {
    val trimmedDurationMs: Long
        get() = ((trimEndMs - trimStartMs).coerceAtLeast(500L) / speed.coerceIn(0.5f, 2.0f)).toLong().coerceAtLeast(300L)
}

data class ShortCutRange(
    val startMs: Long = 0L,
    val endMs: Long = 0L
) {
    val isActive: Boolean
        get() = endMs > startMs + 300L
}

enum class ShortCropAspect(val code: String, val ratioFloat: Float, val labelEn: String, val labelBn: String) {
    RATIO_9_16("9:16", 9f / 16f, "9:16 Vertical", "৯:১৬ শর্ট"),
    RATIO_1_1("1:1", 1f, "1:1 Square", "১:১ বর্গ"),
    RATIO_4_5("4:5", 4f / 5f, "4:5 Portrait", "৪:৫ পোর্ট্রেট"),
    RATIO_16_9("16:9", 16f / 9f, "16:9 Wide", "১৬:৯ ওয়াইড")
}

enum class ShortColorFilter(val labelEn: String, val labelBn: String) {
    ORIGINAL("Original", "অরিজিনাল"),
    NEON_PURPLE("Purple Neon", "পার্পল নিয়ন"),
    CYBER_CYAN("Cyber Cyan", "সাইবার সায়ান"),
    MAGENTA_GLOW("Magenta Glow", "ম্যাজেন্টা গ্লো"),
    CINEMA("Cinema", "সিনেমা"),
    VIVID("Vivid", "ভিভিড"),
    WARM("Warm", "ওয়ার্ম"),
    MONO("Mono B&W", "সাদা-কালো")
}

enum class ShortVisualEffect(val labelEn: String, val labelBn: String) {
    NONE("None", "কিছু না"),
    NEON_FRAME("Neon Frame", "নিয়ন ফ্রেম"),
    VIGNETTE("Vignette", "ভিনিয়েট"),
    SOFT_GLOW("Soft Glow", "সফট গ্লো"),
    RETRO_SCAN("Film Reel", "ফিল্ম রিল")
}

enum class ShortBackgroundMode(val labelEn: String, val labelBn: String) {
    OFF("Original BG", "মূল ব্যাকগ্রাউন্ড"),
    REMOVE_TRANSPARENT("Remove BG", "ব্যাকগ্রাউন্ড রিমুভ"),
    BLUR("Blur BG", "ব্লার ব্যাকগ্রাউন্ড"),
    STUDIO_PURPLE("Studio Purple", "স্টুডিও বেগুনি"),
    NEON_CYBER("Neon Cyber", "নিয়ন সাইবার"),
    ELECTRIC_BLUE("Electric Blue", "ইলেকট্রিক ব্লু"),
    CUSTOM_IMAGE("Custom Photo", "কাস্টম ছবি")
}

data class ShortTextOverlay(
    val id: String,
    val text: String,
    val colorHex: Long = 0xFFF2F5FF,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.28f,
    val scale: Float = 1.0f
)

data class ShortStickerOverlay(
    val id: String,
    val symbol: String,
    val label: String,
    val xFraction: Float = 0.72f,
    val yFraction: Float = 0.45f,
    val scale: Float = 1.0f
)

data class ShortCaptionCue(
    val id: String,
    val text: String,
    val startMs: Long,
    val endMs: Long
)

data class ShortAudioTrackSpec(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val bpm: Int,
    val durationMs: Long,
    val category: String, // "MUSIC" or "SFX"
    val generatorKind: String
)

data class ShortEditProjectState(
    val draftId: String = "",
    val clips: List<ShortClipSegment> = emptyList(),
    val cutRange: ShortCutRange = ShortCutRange(),
    val cropAspect: ShortCropAspect = ShortCropAspect.RATIO_9_16,
    val rotationDegrees: Int = 0, // 0, 90, 180, 270
    val globalSpeed: Float = 1.0f,
    val selectedMusicId: String = "",
    val selectedMusicUri: String = "",
    val selectedMusicTitle: String = "",
    val selectedSfxIds: List<String> = emptyList(),
    val selectedSfxUris: List<String> = emptyList(),
    val voiceoverUri: String = "",
    val originalVolume: Float = 1.0f,
    val musicVolume: Float = 0.65f,
    val voiceoverVolume: Float = 1.0f,
    val sfxVolume: Float = 0.85f,
    val originalMuted: Boolean = false,
    val noiseReductionEnabled: Boolean = false,
    val backgroundMode: ShortBackgroundMode = ShortBackgroundMode.OFF,
    val customBgImageUri: String = "",
    val colorFilter: ShortColorFilter = ShortColorFilter.ORIGINAL,
    val visualEffect: ShortVisualEffect = ShortVisualEffect.NONE,
    val brightness: Float = 0.0f, // -0.4f .. +0.4f
    val contrast: Float = 1.0f,   // 0.6f .. 1.6f
    val textOverlays: List<ShortTextOverlay> = emptyList(),
    val stickerOverlays: List<ShortStickerOverlay> = emptyList(),
    val captions: List<ShortCaptionCue> = emptyList(),
    val durationLimitSec: Int = 60,
    val cameraResolution: String = "1080p",
    val cameraFps: Int = 30,
    val gridEnabled: Boolean = false,
    val stabilizationEnabled: Boolean = true
) {
    fun toJsonString(): String {
        val root = JSONObject()
        root.put("draftId", draftId)
        root.put("cropAspect", cropAspect.name)
        root.put("rotationDegrees", rotationDegrees)
        root.put("globalSpeed", globalSpeed.toDouble())
        root.put("selectedMusicId", selectedMusicId)
        root.put("selectedMusicUri", selectedMusicUri)
        root.put("selectedMusicTitle", selectedMusicTitle)
        root.put("voiceoverUri", voiceoverUri)
        root.put("originalVolume", originalVolume.toDouble())
        root.put("musicVolume", musicVolume.toDouble())
        root.put("voiceoverVolume", voiceoverVolume.toDouble())
        root.put("sfxVolume", sfxVolume.toDouble())
        root.put("originalMuted", originalMuted)
        root.put("noiseReductionEnabled", noiseReductionEnabled)
        root.put("backgroundMode", backgroundMode.name)
        root.put("customBgImageUri", customBgImageUri)
        root.put("colorFilter", colorFilter.name)
        root.put("visualEffect", visualEffect.name)
        root.put("brightness", brightness.toDouble())
        root.put("contrast", contrast.toDouble())
        root.put("durationLimitSec", durationLimitSec)
        root.put("cameraResolution", cameraResolution)
        root.put("cameraFps", cameraFps)
        root.put("gridEnabled", gridEnabled)
        root.put("stabilizationEnabled", stabilizationEnabled)
        root.put("cutStartMs", cutRange.startMs)
        root.put("cutEndMs", cutRange.endMs)

        val clipsArr = JSONArray()
        clips.forEach { c ->
            clipsArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("uri", c.uri)
                    put("sourceType", c.sourceType)
                    put("durationMs", c.durationMs)
                    put("trimStartMs", c.trimStartMs)
                    put("trimEndMs", c.trimEndMs)
                    put("speed", c.speed.toDouble())
                    put("recordedOrder", c.recordedOrder)
                }
            )
        }
        root.put("clips", clipsArr)

        root.put("selectedSfxIds", JSONArray(selectedSfxIds))
        root.put("selectedSfxUris", JSONArray(selectedSfxUris))

        val textsArr = JSONArray()
        textOverlays.forEach { t ->
            textsArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("text", t.text)
                    put("colorHex", t.colorHex)
                    put("xFraction", t.xFraction.toDouble())
                    put("yFraction", t.yFraction.toDouble())
                    put("scale", t.scale.toDouble())
                }
            )
        }
        root.put("textOverlays", textsArr)

        val stickersArr = JSONArray()
        stickerOverlays.forEach { s ->
            stickersArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("symbol", s.symbol)
                    put("label", s.label)
                    put("xFraction", s.xFraction.toDouble())
                    put("yFraction", s.yFraction.toDouble())
                    put("scale", s.scale.toDouble())
                }
            )
        }
        root.put("stickerOverlays", stickersArr)

        val captionsArr = JSONArray()
        captions.forEach { cap ->
            captionsArr.put(
                JSONObject().apply {
                    put("id", cap.id)
                    put("text", cap.text)
                    put("startMs", cap.startMs)
                    put("endMs", cap.endMs)
                }
            )
        }
        root.put("captions", captionsArr)
        return root.toString()
    }

    companion object {
        fun fromJsonString(raw: String): ShortEditProjectState {
            if (raw.isBlank()) return ShortEditProjectState()
            return runCatching {
                val root = JSONObject(raw)
                val clipsList = mutableListOf<ShortClipSegment>()
                val clipsArr = root.optJSONArray("clips") ?: JSONArray()
                for (i in 0 until clipsArr.length()) {
                    val o = clipsArr.getJSONObject(i)
                    clipsList.add(
                        ShortClipSegment(
                            id = o.optString("id"),
                            uri = o.optString("uri"),
                            sourceType = o.optString("sourceType", "CAMERA"),
                            durationMs = o.optLong("durationMs", 5000L),
                            trimStartMs = o.optLong("trimStartMs", 0L),
                            trimEndMs = o.optLong("trimEndMs", 5000L),
                            speed = o.optDouble("speed", 1.0).toFloat(),
                            recordedOrder = o.optInt("recordedOrder", i)
                        )
                    )
                }

                val sfxIds = mutableListOf<String>()
                val sfxIdsArr = root.optJSONArray("selectedSfxIds") ?: JSONArray()
                for (i in 0 until sfxIdsArr.length()) sfxIds.add(sfxIdsArr.optString(i))

                val sfxUris = mutableListOf<String>()
                val sfxUrisArr = root.optJSONArray("selectedSfxUris") ?: JSONArray()
                for (i in 0 until sfxUrisArr.length()) sfxUris.add(sfxUrisArr.optString(i))

                val textList = mutableListOf<ShortTextOverlay>()
                val textsArr = root.optJSONArray("textOverlays") ?: JSONArray()
                for (i in 0 until textsArr.length()) {
                    val o = textsArr.getJSONObject(i)
                    textList.add(
                        ShortTextOverlay(
                            id = o.optString("id"),
                            text = o.optString("text"),
                            colorHex = o.optLong("colorHex", 0xFFF2F5FF),
                            xFraction = o.optDouble("xFraction", 0.5).toFloat(),
                            yFraction = o.optDouble("yFraction", 0.28).toFloat(),
                            scale = o.optDouble("scale", 1.0).toFloat()
                        )
                    )
                }

                val stickerList = mutableListOf<ShortStickerOverlay>()
                val stickersArr = root.optJSONArray("stickerOverlays") ?: JSONArray()
                for (i in 0 until stickersArr.length()) {
                    val o = stickersArr.getJSONObject(i)
                    stickerList.add(
                        ShortStickerOverlay(
                            id = o.optString("id"),
                            symbol = o.optString("symbol"),
                            label = o.optString("label"),
                            xFraction = o.optDouble("xFraction", 0.72).toFloat(),
                            yFraction = o.optDouble("yFraction", 0.45).toFloat(),
                            scale = o.optDouble("scale", 1.0).toFloat()
                        )
                    )
                }

                val captionList = mutableListOf<ShortCaptionCue>()
                val captionsArr = root.optJSONArray("captions") ?: JSONArray()
                for (i in 0 until captionsArr.length()) {
                    val o = captionsArr.getJSONObject(i)
                    captionList.add(
                        ShortCaptionCue(
                            id = o.optString("id"),
                            text = o.optString("text"),
                            startMs = o.optLong("startMs", 0L),
                            endMs = o.optLong("endMs", 3000L)
                        )
                    )
                }

                ShortEditProjectState(
                    draftId = root.optString("draftId"),
                    clips = clipsList,
                    cutRange = ShortCutRange(
                        startMs = root.optLong("cutStartMs", 0L),
                        endMs = root.optLong("cutEndMs", 0L)
                    ),
                    cropAspect = runCatching { ShortCropAspect.valueOf(root.optString("cropAspect")) }.getOrDefault(ShortCropAspect.RATIO_9_16),
                    rotationDegrees = root.optInt("rotationDegrees", 0),
                    globalSpeed = root.optDouble("globalSpeed", 1.0).toFloat(),
                    selectedMusicId = root.optString("selectedMusicId"),
                    selectedMusicUri = root.optString("selectedMusicUri"),
                    selectedMusicTitle = root.optString("selectedMusicTitle"),
                    selectedSfxIds = sfxIds,
                    selectedSfxUris = sfxUris,
                    voiceoverUri = root.optString("voiceoverUri"),
                    originalVolume = root.optDouble("originalVolume", 1.0).toFloat(),
                    musicVolume = root.optDouble("musicVolume", 0.65).toFloat(),
                    voiceoverVolume = root.optDouble("voiceoverVolume", 1.0).toFloat(),
                    sfxVolume = root.optDouble("sfxVolume", 0.85).toFloat(),
                    originalMuted = root.optBoolean("originalMuted", false),
                    noiseReductionEnabled = root.optBoolean("noiseReductionEnabled", false),
                    backgroundMode = runCatching { ShortBackgroundMode.valueOf(root.optString("backgroundMode")) }.getOrDefault(ShortBackgroundMode.OFF),
                    customBgImageUri = root.optString("customBgImageUri"),
                    colorFilter = runCatching { ShortColorFilter.valueOf(root.optString("colorFilter")) }.getOrDefault(ShortColorFilter.ORIGINAL),
                    visualEffect = runCatching { ShortVisualEffect.valueOf(root.optString("visualEffect")) }.getOrDefault(ShortVisualEffect.NONE),
                    brightness = root.optDouble("brightness", 0.0).toFloat(),
                    contrast = root.optDouble("contrast", 1.0).toFloat(),
                    textOverlays = textList,
                    stickerOverlays = stickerList,
                    captions = captionList,
                    durationLimitSec = root.optInt("durationLimitSec", 60),
                    cameraResolution = root.optString("cameraResolution", "1080p"),
                    cameraFps = root.optInt("cameraFps", 30),
                    gridEnabled = root.optBoolean("gridEnabled", false),
                    stabilizationEnabled = root.optBoolean("stabilizationEnabled", true)
                )
            }.getOrDefault(ShortEditProjectState())
        }
    }
}

sealed interface ShortUploadProgressState {
    data object Idle : ShortUploadProgressState
    data class Exporting(val percent: Int) : ShortUploadProgressState
    data class Uploading(val percent: Int, val uploadedBytes: Long = 0L, val totalBytes: Long = 0L) : ShortUploadProgressState
    data class Processing(val percent: Int) : ShortUploadProgressState
    data class Published(val videoId: String, val cloudUploaded: Boolean) : ShortUploadProgressState
    data class Failed(
        val reasonBn: String,
        val reasonEn: String,
        val isCloudSetupIssue: Boolean = false,
        val canRetry: Boolean = true,
        val localExportedUri: String = ""
    ) : ShortUploadProgressState
}
