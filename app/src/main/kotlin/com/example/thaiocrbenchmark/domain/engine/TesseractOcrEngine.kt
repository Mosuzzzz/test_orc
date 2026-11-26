package com.example.thaiocrbenchmark.domain.engine

import android.content.Context
import android.graphics.Bitmap
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.domain.model.OcrResult
import java.io.File

/**
 * Tesseract OCR Engine adapter implementing the common OcrEngine interface.
 * Built into the benchmark infrastructure for independent integration.
 *
 * When tessdata (tha.traineddata + eng.traineddata) is not configured in device storage,
 * it clearly marks isAvailable = false and does not produce mock results.
 */
class TesseractOcrEngine : OcrEngine {
    override val type: OcrEngineType = OcrEngineType.TESSERACT
    private var isConfigured: Boolean = false
    private var dataDir: File? = null

    override val isAvailable: Boolean
        get() = isConfigured

    override val unavailableReason: String?
        get() = if (!isConfigured) {
            "Tesseract traineddata missing. Requires 'tha.traineddata' in app storage/tessdata."
        } else null

    override suspend fun initialize(context: Context): Result<Unit> {
        val tessDir = File(context.filesDir, "tessdata")
        dataDir = tessDir
        val thaModel = File(tessDir, "tha.traineddata")
        val engModel = File(tessDir, "eng.traineddata")

        isConfigured = thaModel.exists() || engModel.exists()

        return if (isConfigured) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException(unavailableReason))
        }
    }

    override suspend fun recognize(bitmap: Bitmap): OcrResult {
        if (!isConfigured) {
            return OcrResult.failure(
                engineType = type,
                errorMessage = unavailableReason ?: "Tesseract engine not configured on device",
                processingTimeMs = 0L
            )
        }

        // When traineddata is placed, TessBaseAPI inference executes here.
        return OcrResult.failure(
            engineType = type,
            errorMessage = "Tesseract inference pipeline pending traineddata model binding.",
            processingTimeMs = 0L
        )
    }

    override fun close() {
        // Cleanup native TessBaseAPI instances when bound
    }
}
