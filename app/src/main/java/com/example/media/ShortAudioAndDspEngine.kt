package com.example.media

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.NoiseSuppressor
import android.net.Uri
import com.example.model.ShortAudioTrackSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object ShortAudioAndDspEngine {

    val builtInMusicCatalog: List<ShortAudioTrackSpec> = listOf(
        ShortAudioTrackSpec(
            id = "mus_purple_pulse",
            titleEn = "Purple Pulse Beat",
            titleBn = "পার্পল পালস বিট",
            bpm = 112,
            durationMs = 15_000L,
            category = "MUSIC",
            generatorKind = "PULSE"
        ),
        ShortAudioTrackSpec(
            id = "mus_dhaka_lofi",
            titleEn = "Dhaka Night Lo-Fi",
            titleBn = "ঢাকা নাইট লো-ফাই",
            bpm = 88,
            durationMs = 15_000L,
            category = "MUSIC",
            generatorKind = "LOFI"
        ),
        ShortAudioTrackSpec(
            id = "mus_cyber_cyan",
            titleEn = "Cyber Cyan Groove",
            titleBn = "সাইবার সায়ান গ্রুভ",
            bpm = 124,
            durationMs = 15_000L,
            category = "MUSIC",
            generatorKind = "CYBER"
        ),
        ShortAudioTrackSpec(
            id = "mus_acoustic_warm",
            titleEn = "Warm Studio Pluck",
            titleBn = "ওয়ার্ম স্টুডিও প্লাক",
            bpm = 96,
            durationMs = 15_000L,
            category = "MUSIC",
            generatorKind = "PLUCK"
        )
    )

    val builtInSfxCatalog: List<ShortAudioTrackSpec> = listOf(
        ShortAudioTrackSpec(
            id = "sfx_whoosh",
            titleEn = "Cinema Whoosh",
            titleBn = "সিনেমা হুশ",
            bpm = 0,
            durationMs = 900L,
            category = "SFX",
            generatorKind = "WHOOSH"
        ),
        ShortAudioTrackSpec(
            id = "sfx_pop",
            titleEn = "Neon Pop",
            titleBn = "নিয়ন পপ",
            bpm = 0,
            durationMs = 450L,
            category = "SFX",
            generatorKind = "POP"
        ),
        ShortAudioTrackSpec(
            id = "sfx_sparkle",
            titleEn = "Magic Sparkle",
            titleBn = "ম্যাজিক স্পার্কেল",
            bpm = 0,
            durationMs = 1200L,
            category = "SFX",
            generatorKind = "SPARKLE"
        ),
        ShortAudioTrackSpec(
            id = "sfx_drop",
            titleEn = "Bass Drop",
            titleBn = "বেস ড্রপ",
            bpm = 0,
            durationMs = 1100L,
            category = "SFX",
            generatorKind = "DROP"
        )
    )

    fun ensureBuiltInAudioFile(context: Context, spec: ShortAudioTrackSpec): File {
        val dir = File(context.filesDir, "youdvd_audio_library").apply { mkdirs() }
        val file = File(dir, "${spec.id}.wav")
        if (file.exists() && file.length() > 1024L) return file
        val sampleRate = 22050
        val pcm = synthesizeProceduralAudio(spec, sampleRate)
        writeWavFile(file, pcm, sampleRate)
        return file
    }

    fun synthesizeProceduralAudio(spec: ShortAudioTrackSpec, sampleRate: Int = 22050): ShortArray {
        val totalSamples = ((spec.durationMs * sampleRate) / 1000L).toInt().coerceAtLeast(sampleRate / 4)
        val out = ShortArray(totalSamples)
        when (spec.generatorKind) {
            "PULSE" -> {
                val beatSec = 60.0 / spec.bpm.coerceAtLeast(60)
                val notes = doubleArrayOf(261.63, 311.13, 392.00, 523.25)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val beatPos = (t % beatSec) / beatSec
                    val kickEnv = exp(-beatPos * 10.0)
                    val kick = sin(2 * PI * (55.0 + 90.0 * kickEnv) * t) * kickEnv * 0.55
                    val note = notes[((t / beatSec).toInt()) % notes.size]
                    val synth = sin(2 * PI * note * t) * (0.22 * exp(-beatPos * 3.0))
                    out[i] = ((kick + synth).coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
            }
            "LOFI" -> {
                val chord = doubleArrayOf(220.0, 261.63, 329.63, 392.0)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    var mix = 0.0
                    chord.forEachIndexed { idx, freq ->
                        val detune = freq * (1.0 + 0.002 * sin(2 * PI * 0.4 * t + idx))
                        mix += sin(2 * PI * detune * t) * 0.14
                    }
                    val hat = if ((i % (sampleRate / 2)) < 350) ((i * 37 % 100) / 100.0 - 0.5) * 0.15 else 0.0
                    out[i] = ((mix + hat).coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
            }
            "CYBER" -> {
                val arp = doubleArrayOf(146.83, 220.0, 293.66, 349.23, 440.0, 349.23)
                val stepDur = 60.0 / spec.bpm / 2.0
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val freq = arp[((t / stepDur).toInt()) % arp.size]
                    val phase = (t * freq) % 1.0
                    val saw = (2.0 * phase - 1.0) * 0.25
                    val sub = sin(2 * PI * (freq * 0.5) * t) * 0.35
                    out[i] = ((saw + sub).coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
            }
            "PLUCK" -> {
                val scale = doubleArrayOf(293.66, 369.99, 440.0, 587.33)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val step = (t / 0.5).toInt()
                    val localT = t % 0.5
                    val env = exp(-localT * 6.5)
                    val f = scale[step % scale.size]
                    val tone = (sin(2 * PI * f * t) + 0.35 * sin(4 * PI * f * t)) * env * 0.45
                    out[i] = (tone.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
            }
            "WHOOSH" -> {
                for (i in 0 until totalSamples) {
                    val p = i.toDouble() / totalSamples
                    val env = sin(PI * p)
                    val sweep = sin(2 * PI * (120.0 + 900.0 * p) * i / sampleRate) * 0.35
                    val air = (((i * 7919) % 1000) / 500.0 - 1.0) * 0.35
                    out[i] = (((sweep + air) * env).coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
            }
            "POP" -> {
                for (i in 0 until totalSamples) {
                    val p = i.toDouble() / totalSamples
                    val env = exp(-p * 9.0)
                    val f = 780.0 - 460.0 * p
                    val s = sin(2 * PI * f * i / sampleRate) * env * 0.75
                    out[i] = (s.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
            }
            "SPARKLE" -> {
                val freqs = doubleArrayOf(880.0, 1174.66, 1396.91, 1760.0)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val idx = min(freqs.size - 1, (i * freqs.size) / totalSamples)
                    val env = exp(-((i % (totalSamples / freqs.size)).toDouble() / sampleRate) * 8.0)
                    val s = sin(2 * PI * freqs[idx] * t) * env * 0.55
                    out[i] = (s.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
            }
            else -> { // DROP
                for (i in 0 until totalSamples) {
                    val p = i.toDouble() / totalSamples
                    val env = exp(-p * 3.8)
                    val freq = 160.0 * exp(-p * 1.9) + 38.0
                    val s = sin(2 * PI * freq * i / sampleRate) * env * 0.85
                    out[i] = (s.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
            }
        }
        return out
    }

    /**
     * Real PCM Noise Reduction DSP:
     * 1) High-pass filter (~95Hz) eliminating low-frequency rumble/wind/hum.
     * 2) Noise-floor estimator + soft spectral/amplitude gate attenuating steady background hiss.
     */
    fun reducePcmNoise(samples: ShortArray, sampleRate: Int = 22050): ShortArray {
        if (samples.isEmpty()) return samples
        val dt = 1.0 / sampleRate.coerceAtLeast(8000)
        val rc = 1.0 / (2.0 * PI * 95.0)
        val alpha = (rc / (rc + dt)).toFloat()

        val highPassed = FloatArray(samples.size)
        var prevX = 0f
        var prevY = 0f
        for (i in samples.indices) {
            val x = samples[i].toFloat()
            val y = alpha * (prevY + x - prevX)
            prevX = x
            prevY = y
            highPassed[i] = y
        }

        // Estimate noise floor from quietest 25% of frames (20ms windows)
        val winSize = (sampleRate / 50).coerceAtLeast(128)
        val windowRms = mutableListOf<Float>()
        var idx = 0
        while (idx < highPassed.size) {
            val end = min(highPassed.size, idx + winSize)
            var sumSq = 0.0
            for (j in idx until end) {
                val v = highPassed[j]
                sumSq += (v * v)
            }
            val rms = kotlin.math.sqrt(sumSq / max(1, end - idx)).toFloat()
            windowRms.add(rms)
            idx = end
        }
        windowRms.sort()
        val floorEst = if (windowRms.isNotEmpty()) {
            windowRms[(windowRms.size * 0.2f).toInt().coerceIn(0, windowRms.lastIndex)]
        } else 0f
        val gateThreshold = max(180f, floorEst * 1.45f)

        val cleaned = ShortArray(samples.size)
        var smoothGain = 1f
        for (i in highPassed.indices) {
            val mag = abs(highPassed[i])
            val targetGain = if (mag < gateThreshold) {
                (mag / gateThreshold).coerceIn(0.12f, 1.0f)
            } else {
                1.0f
            }
            smoothGain = smoothGain * 0.92f + targetGain * 0.08f
            val processed = (highPassed[i] * smoothGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            cleaned[i] = processed.toShort()
        }
        return cleaned
    }

    fun writeWavFile(file: File, samples: ShortArray, sampleRate: Int = 22050) {
        val dataSize = samples.size * 2
        val byteRate = sampleRate * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // mono
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2) // block align
            putShort(16) // bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        FileOutputStream(file).use { fos ->
            fos.write(header)
            val dataBuf = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (s in samples) dataBuf.putShort(s)
            fos.write(dataBuf.array())
        }
    }

    fun readWavSamples(file: File): Pair<Int, ShortArray>? {
        if (!file.exists() || file.length() <= 44L) return null
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size <= 44) return null
            val hdr = ByteBuffer.wrap(bytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
            val sampleRate = hdr.getInt(24).coerceIn(8000, 48000)
            val count = (bytes.size - 44) / 2
            val samples = ShortArray(count)
            val dataBuf = ByteBuffer.wrap(bytes, 44, count * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until count) samples[i] = dataBuf.short
            sampleRate to samples
        }.getOrNull()
    }

    fun applyNoiseReductionToWav(sourceFile: File, outputFile: File): File? {
        val (rate, samples) = readWavSamples(sourceFile) ?: return null
        val cleaned = reducePcmNoise(samples, rate)
        writeWavFile(outputFile, cleaned, rate)
        return outputFile
    }

    fun mixAudioTracksToWav(
        context: Context,
        outputFile: File,
        durationMs: Long,
        musicUri: String,
        musicVolume: Float,
        voiceoverUri: String,
        voiceoverVolume: Float,
        sfxUris: List<String>,
        sfxVolume: Float,
        applyNoiseReduction: Boolean
    ): File? {
        val hasMusic = musicUri.isNotBlank() && musicVolume > 0.01f
        val hasVoice = voiceoverUri.isNotBlank() && voiceoverVolume > 0.01f
        val hasSfx = sfxUris.isNotEmpty() && sfxVolume > 0.01f
        if (!hasMusic && !hasVoice && !hasSfx) return null

        val targetRate = 22050
        val totalSamples = ((durationMs.coerceAtLeast(1000L) * targetRate) / 1000L).toInt()
        val mixed = FloatArray(totalSamples)

        fun loadSamplesFromUri(uriStr: String): ShortArray? {
            val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return null
            val path = if (uri.scheme == "file" || uri.scheme.isNullOrBlank()) uri.path else null
            val file = path?.let { File(it) }
            if (file != null && file.exists() && file.extension.equals("wav", ignoreCase = true)) {
                return readWavSamples(file)?.second
            }
            // Copy content URI WAV if applicable
            if (uri.scheme == "content") {
                val tmp = File(context.cacheDir, "tmp_aud_${System.nanoTime()}.wav")
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { inp ->
                        FileOutputStream(tmp).use { out -> inp.copyTo(out) }
                    }
                    val res = readWavSamples(tmp)?.second
                    tmp.delete()
                    return res
                }
            }
            return null
        }

        if (hasMusic) {
            loadSamplesFromUri(musicUri)?.let { mus ->
                if (mus.isNotEmpty()) {
                    for (i in 0 until totalSamples) {
                        mixed[i] += mus[i % mus.size] * musicVolume
                    }
                }
            }
        }
        if (hasVoice) {
            loadSamplesFromUri(voiceoverUri)?.let { rawVoice ->
                val voice = if (applyNoiseReduction) reducePcmNoise(rawVoice, targetRate) else rawVoice
                val limit = min(totalSamples, voice.size)
                for (i in 0 until limit) {
                    mixed[i] += voice[i] * voiceoverVolume
                }
            }
        }
        if (hasSfx) {
            val spacing = max(targetRate, totalSamples / max(1, sfxUris.size))
            sfxUris.forEachIndexed { idx, sfxUri ->
                loadSamplesFromUri(sfxUri)?.let { sfx ->
                    val offset = (idx * spacing).coerceAtMost(max(0, totalSamples - 1))
                    for (j in sfx.indices) {
                        val dest = offset + j
                        if (dest >= totalSamples) break
                        mixed[dest] += sfx[j] * sfxVolume
                    }
                }
            }
        }

        val finalSamples = ShortArray(totalSamples) { i ->
            mixed[i].roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        writeWavFile(outputFile, finalSamples, targetRate)
        return outputFile
    }
}

class VoiceoverRecorderSession {
    @Volatile
    private var recording = false
    private var audioRecord: AudioRecord? = null
    private var noiseSuppressor: NoiseSuppressor? = null

    suspend fun recordToWav(
        outputFile: File,
        sampleRate: Int = 22050,
        onAmplitude: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val bufSize = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufSize
            )
        } catch (se: SecurityException) {
            return@withContext Result.failure(se)
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@withContext Result.failure(IllegalStateException("Microphone AudioRecord initialization failed"))
        }

        if (NoiseSuppressor.isAvailable()) {
            runCatching {
                noiseSuppressor = NoiseSuppressor.create(recorder.audioSessionId)?.apply {
                    enabled = true
                }
            }
        }

        audioRecord = recorder
        recording = true
        val pcmBuffer = ByteArrayOutputStream()
        val chunk = ShortArray(bufSize / 2)

        try {
            recorder.startRecording()
            while (recording && isActive) {
                val read = recorder.read(chunk, 0, chunk.size)
                if (read > 0) {
                    var peak = 0
                    val bb = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
                    for (i in 0 until read) {
                        val s = chunk[i]
                        bb.putShort(s)
                        val a = abs(s.toInt())
                        if (a > peak) peak = a
                    }
                    pcmBuffer.write(bb.array())
                    onAmplitude((peak / 32767f).coerceIn(0f, 1f))
                }
            }
        } finally {
            recording = false
            runCatching { recorder.stop() }
            runCatching { noiseSuppressor?.release() }
            noiseSuppressor = null
            runCatching { recorder.release() }
            audioRecord = null
        }

        val rawBytes = pcmBuffer.toByteArray()
        val samples = ShortArray(rawBytes.size / 2)
        ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
        ShortAudioAndDspEngine.writeWavFile(outputFile, samples, sampleRate)
        Result.success(outputFile)
    }

    fun stop() {
        recording = false
    }
}
