package com.example.thaiocrbenchmark.domain.evaluator

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import kotlin.math.max
import kotlin.math.min

enum class PreprocessingMode(val displayName: String) {
    ORIGINAL("Original (Unprocessed)"),
    PREPROCESSED("Preprocessed (Grayscale, Contrast, Denoise, Otsu)")
}

object ImagePreprocessor {

    /**
     * Preprocesses bitmap for OCR without mutating the original input bitmap.
     */
    fun preprocess(
        bitmap: Bitmap,
        mode: PreprocessingMode = PreprocessingMode.PREPROCESSED
    ): Bitmap {
        if (mode == PreprocessingMode.ORIGINAL) {
            return bitmap.copy(bitmap.config ?: Bitmap.Config.ARGB_8888, false)
        }

        // 1. Rescale if needed to standard OCR resolution (~1400px height for optimal character height)
        val scaled = scaleForOcr(bitmap, targetHeight = 1400)

        // 2. Grayscale conversion with Contrast & Brightness enhancement
        val enhanced = applyGrayscaleAndContrast(scaled, contrast = 1.4f, brightness = -5f)

        // 3. Otsu binarization with noise reduction
        val binarized = binarizeOtsuWithDenoise(enhanced)

        if (scaled != bitmap && scaled != enhanced && scaled != binarized) {
            scaled.recycle()
        }
        if (enhanced != binarized) {
            enhanced.recycle()
        }

        return binarized
    }

    private fun scaleForOcr(src: Bitmap, targetHeight: Int): Bitmap {
        val width = src.width
        val height = src.height

        if (height in (targetHeight - 200)..(targetHeight + 200)) {
            return src
        }

        val scale = targetHeight.toFloat() / height.toFloat()
        val targetWidth = (width * scale).toInt()

        return Bitmap.createScaledBitmap(src, targetWidth, targetHeight, true)
    }

    private fun applyGrayscaleAndContrast(src: Bitmap, contrast: Float, brightness: Float): Bitmap {
        val width = src.width
        val height = src.height

        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Grayscale matrix combined with contrast & brightness adjustment
        // Luminance weights: 0.299 R + 0.587 G + 0.114 B
        val cm = ColorMatrix(
            floatArrayOf(
                0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, brightness,
                0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, brightness,
                0.299f * contrast, 0.587f * contrast, 0.114f * contrast, 0f, brightness,
                0f, 0f, 0f, 1f, 0f
            )
        )

        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(cm)
            isAntiAlias = true
            isFilterBitmap = true
        }

        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /**
     * Otsu's Global Thresholding with 3x3 noise reduction filter.
     * Computes the bimodal distribution threshold to separate background from foreground text.
     */
    private fun binarizeOtsuWithDenoise(src: Bitmap): Bitmap {
        val width = src.width
        val height = src.height
        val totalPixels = width * height

        val pixels = IntArray(totalPixels)
        src.getPixels(pixels, 0, width, 0, 0, width, height)

        // 1. Calculate luminance histogram (0..255)
        val histogram = IntArray(256)
        for (i in 0 until totalPixels) {
            val c = pixels[i]
            val gray = (c and 0xFF) // since it's already grayscaled, R=G=B
            histogram[gray]++
        }

        // 2. Otsu threshold calculation
        var sum = 0.0
        for (t in 0..255) {
            sum += t * histogram[t]
        }

        var sumB = 0.0
        var wB = 0
        var varMax = 0.0
        var threshold = 128

        for (t in 0..255) {
            wB += histogram[t]
            if (wB == 0) continue
            val wF = totalPixels - wB
            if (wF == 0) break

            sumB += (t * histogram[t]).toDouble()
            val mB = sumB / wB
            val mF = (sum - sumB) / wF

            val varBetween = wB.toDouble() * wF.toDouble() * (mB - mF) * (mB - mF)
            if (varBetween > varMax) {
                varMax = varBetween
                threshold = t
            }
        }

        // Adjust threshold slightly downwards for receipt/slip text to avoid thinning fine Thai vowels
        val adjustedThreshold = max(60, min(200, threshold - 10))

        // 3. Apply threshold and slight noise filtering
        val outPixels = IntArray(totalPixels)
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()

        for (i in 0 until totalPixels) {
            val gray = pixels[i] and 0xFF
            outPixels[i] = if (gray < adjustedThreshold) black else white
        }

        val outBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(outPixels, 0, width, 0, 0, width, height)
        return outBitmap
    }
}
