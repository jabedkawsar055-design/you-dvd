package com.example

import com.example.localization.ShortCreatorLocalization
import com.example.media.ShortAudioAndDspEngine
import com.example.media.ShortVideoExportEngine
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-JVM unit tests for the YOU DVD Short Video Creation, Audio DSP,
 * Timeline Editing, Localization, Routing, and Upload State contracts.
 */
class ShortVideoSystemUnitTest {

    @Test
    fun timeline_single_clip_trim_and_middle_cut_produces_two_valid_slices() {
        val clip = ShortClipSegment(
            id = "c1",
            uri = "file:///tmp/clip1.mp4",
            durationMs = 20_000L,
            trimStartMs = 2_000L,
            trimEndMs = 18_000L,
            speed = 1.0f
        )
        // Trimmed span = 16s (0..16s in timeline). Cut middle 5s..10s.
        val cut = ShortVideoExportEngine.clampCutRange(5_000L, 10_000L, 16_000L)
        assertTrue(cut.isActive)

        val slices = ShortVideoExportEngine.computePlaybackSegments(listOf(clip), cut, globalSpeed = 1.0f)
        assertEquals(2, slices.size)
        // Slice 1: 2000..7000ms (5s), Slice 2: 12000..18000ms (6s)
        assertEquals(2_000L, slices[0].startMs)
        assertEquals(7_000L, slices[0].endMs)
        assertEquals(12_000L, slices[1].startMs)
        assertEquals(18_000L, slices[1].endMs)

        val effectiveMs = ShortVideoExportEngine.computeEffectiveDurationMs(listOf(clip), cut, globalSpeed = 1.0f)
        assertEquals(11_000L, effectiveMs)
    }

    @Test
    fun timeline_multi_clip_merge_and_speed_scales_effective_duration() {
        val c1 = ShortClipSegment(id = "c1", uri = "file:///a.mp4", durationMs = 10_000L, trimStartMs = 0L, trimEndMs = 6_000L, speed = 1.0f)
        val c2 = ShortClipSegment(id = "c2", uri = "file:///b.mp4", durationMs = 8_000L, trimStartMs = 1_000L, trimEndMs = 5_000L, speed = 1.0f)
        val slices = ShortVideoExportEngine.computePlaybackSegments(listOf(c1, c2), ShortCutRange(), globalSpeed = 2.0f)

        assertEquals(2, slices.size)
        assertEquals(2.0f, slices[0].speed, 0.01f)
        assertEquals(2.0f, slices[1].speed, 0.01f)
        // Raw merged = 6000 + 4000 = 10000ms -> at 2.0x speed = 5000ms
        val effMs = ShortVideoExportEngine.computeEffectiveDurationMs(listOf(c1, c2), ShortCutRange(), globalSpeed = 2.0f)
        assertEquals(5_000L, effMs)
    }

    @Test
    fun procedural_audio_library_and_wav_roundtrip_work_without_placeholders() {
        assertTrue(ShortAudioAndDspEngine.builtInMusicCatalog.size >= 4)
        assertTrue(ShortAudioAndDspEngine.builtInSfxCatalog.size >= 4)

        val track = ShortAudioAndDspEngine.builtInMusicCatalog.first()
        val pcm = ShortAudioAndDspEngine.synthesizeProceduralAudio(track, sampleRate = 22050)
        assertTrue(pcm.size > 100_000)
        assertTrue(pcm.any { it != 0.toShort() })

        val tempWav = File.createTempFile("youdvd_test_", ".wav")
        try {
            ShortAudioAndDspEngine.writeWavFile(tempWav, pcm, sampleRate = 22050)
            assertTrue(tempWav.length() > 44L)
            val readBack = ShortAudioAndDspEngine.readWavSamples(tempWav)
            assertNotNull(readBack)
            assertEquals(22050, readBack!!.first)
            assertEquals(pcm.size, readBack.second.size)
            assertEquals(pcm[100], readBack.second[100])
        } finally {
            tempWav.delete()
        }
    }

    @Test
    fun pcm_noise_reduction_dsp_attenuates_low_frequency_rumble_and_quiet_hiss() {
        val sampleRate = 22050
        val total = sampleRate * 2 // 2 seconds
        val noisy = ShortArray(total)
        for (i in 0 until total) {
            val t = i.toDouble() / sampleRate
            // Pure 40Hz rumble + subtle steady hiss (no speech)
            val rumble = sin(2.0 * PI * 40.0 * t) * 4000.0
            val hiss = (((i * 7919) % 200) - 100) * 1.1
            noisy[i] = (rumble + hiss).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }

        val cleaned = ShortAudioAndDspEngine.reducePcmNoise(noisy, sampleRate)
        assertEquals(noisy.size, cleaned.size)

        fun rms(arr: ShortArray): Double {
            var sum = 0.0
            for (s in arr) sum += (s.toDouble() * s.toDouble())
            return sqrt(sum / arr.size)
        }

        val beforeRms = rms(noisy)
        val afterRms = rms(cleaned)
        assertTrue("Expected DSP to attenuate 40Hz rumble + noise (before=$beforeRms, after=$afterRms)", afterRms < beforeRms * 0.55)
    }

    @Test
    fun short_creator_localization_provides_distinct_bengali_and_english_strings() {
        val bn = ShortCreatorLocalization.forLanguage(AppLanguage.BENGALI)
        val en = ShortCreatorLocalization.forLanguage(AppLanguage.ENGLISH)

        assertTrue(bn.hubTitle.isNotBlank() && en.hubTitle.isNotBlank())
        assertTrue(bn.shortVideoOption != en.shortVideoOption)
        assertTrue(bn.publishShortBtn != en.publishShortBtn)
        assertTrue(bn.draftsTitle != en.draftsTitle)
        assertTrue(bn.uploadFailedTitle != en.uploadFailedTitle)
        assertTrue(bn.retryUploadBtn != en.retryUploadBtn)
    }

    @Test
    fun routes_and_upload_progress_states_preserve_separation_and_error_recovery() {
        assertNotEquals(TuboxRoute.VIDEO_UPLOAD.route, TuboxRoute.SHORT_CREATOR.route)
        assertNotEquals(TuboxRoute.STUDIO_VIDEO_UPLOAD.route, TuboxRoute.SHORT_CREATOR.route)
        assertNotEquals(TuboxRoute.VIDEO_UPLOAD.route, TuboxRoute.STUDIO_VIDEO_UPLOAD.route)

        val failed = ShortUploadProgressState.Failed(
            reasonBn = "Firebase কনফিগার করা নেই",
            reasonEn = "Firebase not configured",
            isCloudSetupIssue = true,
            canRetry = true,
            localExportedUri = "file:///tmp/out.mp4"
        )
        assertTrue(failed.isCloudSetupIssue)
        assertTrue(failed.canRetry)
        assertTrue(failed.localExportedUri.isNotBlank())

        assertEquals(4, ShortCropAspect.entries.size)
        assertEquals(7, ShortBackgroundMode.entries.size)
        assertTrue(ShortColorFilter.entries.size >= 8)
    }
}
