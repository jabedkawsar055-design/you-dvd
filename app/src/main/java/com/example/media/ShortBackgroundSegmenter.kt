package com.example.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.example.model.ShortBackgroundMode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min

/**
 * Real person-segmentation & background remove/replace engine powered by ML Kit Selfie Segmentation.
 */
object ShortBackgroundSegmenter {
    private val segmenter: Segmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        Segmentation.getClient(options)
    }

    suspend fun processFrameWithBackground(
        foregroundBitmap: Bitmap,
        mode: ShortBackgroundMode,
        customBackgroundBitmap: Bitmap? = null
    ): Bitmap = withContext(Dispatchers.Default) {
        if (mode == ShortBackgroundMode.OFF) return@withContext foregroundBitmap

        val maskData = runSegmentation(foregroundBitmap)
            ?: return@withContext foregroundBitmap

        val w = foregroundBitmap.width
        val h = foregroundBitmap.height
        val maskW = maskData.first
        val maskH = maskData.second
        val confidences = maskData.third

        val fgPixels = IntArray(w * h)
        foregroundBitmap.getPixels(fgPixels, 0, w, 0, 0, w, h)

        val bgBitmap = buildBackgroundBitmap(w, h, foregroundBitmap, mode, customBackgroundBitmap)
        val bgPixels = IntArray(w * h)
        bgBitmap.getPixels(bgPixels, 0, w, 0, 0, w, h)

        val outPixels = IntArray(w * h)
        for (y in 0 until h) {
            val my = ((y.toFloat() / h) * maskH).toInt().coerceIn(0, maskH - 1)
            for (x in 0 until w) {
                val mx = ((x.toFloat() / w) * maskW).toInt().coerceIn(0, maskW - 1)
                val conf = confidences[my * maskW + mx].coerceIn(0f, 1f)
                // Soft edge feather around confidence 0.45..0.75
                val alpha = ((conf - 0.35f) / 0.40f).coerceIn(0f, 1f)
                val idx = y * w + x
                val fg = fgPixels[idx]
                val bg = bgPixels[idx]
                if (mode == ShortBackgroundMode.REMOVE_TRANSPARENT) {
                    val a = (alpha * 255f).toInt().coerceIn(0, 255)
                    outPixels[idx] = (a shl 24) or (fg and 0x00FFFFFF)
                } else {
                    outPixels[idx] = blendArgb(bg, fg, alpha)
                }
            }
        }

        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, w, 0, 0, w, h)
        }
    }

    private suspend fun runSegmentation(bitmap: Bitmap): Triple<Int, Int, FloatArray>? =
        suspendCancellableCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            segmenter.process(image)
                .addOnSuccessListener { mask ->
                    val mw = mask.width
                    val mh = mask.height
                    val buf: ByteBuffer = mask.buffer
                    buf.rewind()
                    val floats = FloatArray(mw * mh)
                    for (i in floats.indices) {
                        floats[i] = buf.float
                    }
                    if (cont.isActive) cont.resume(Triple(mw, mh, floats))
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }

    private fun buildBackgroundBitmap(
        width: Int,
        height: Int,
        src: Bitmap,
        mode: ShortBackgroundMode,
        customBg: Bitmap?
    ): Bitmap {
        if (mode == ShortBackgroundMode.CUSTOM_IMAGE && customBg != null) {
            return Bitmap.createScaledBitmap(customBg, width, height, true)
        }
        if (mode == ShortBackgroundMode.BLUR) {
            val tiny = Bitmap.createScaledBitmap(src, max(16, width / 16), max(16, height / 16), true)
            return Bitmap.createScaledBitmap(tiny, width, height, true)
        }
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = when (mode) {
            ShortBackgroundMode.STUDIO_PURPLE -> intArrayOf(0xFF2D0D5C.toInt(), 0xFF8B2CFF.toInt(), 0xFF0A0A14.toInt())
            ShortBackgroundMode.NEON_CYBER -> intArrayOf(0xFF002D40.toInt(), 0xFF8B2CFF.toInt(), 0xFFE024FF.toInt())
            ShortBackgroundMode.ELECTRIC_BLUE -> intArrayOf(0xFF071738.toInt(), 0xFF2563FF.toInt(), 0xFF00E5FF.toInt())
            else -> intArrayOf(0xFF05050A.toInt(), 0xFF05050A.toInt())
        }
        paint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            colors, null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        return out
    }

    private fun blendArgb(bg: Int, fg: Int, alpha: Float): Int {
        val inv = 1f - alpha
        val r = ((Color.red(fg) * alpha) + (Color.red(bg) * inv)).toInt().coerceIn(0, 255)
        val g = ((Color.green(fg) * alpha) + (Color.green(bg) * inv)).toInt().coerceIn(0, 255)
        val b = ((Color.blue(fg) * alpha) + (Color.blue(bg) * inv)).toInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }
}
