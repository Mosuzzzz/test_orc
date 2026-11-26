package com.example.thaiocrbenchmark.domain.engine

import android.content.Context
import android.graphics.Bitmap
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.domain.model.OcrResult
import java.io.File

/**
 * Local ONNX / MobileNet OCR Engine adapter implementing the common OcrEngine interface.
 * Built into the benchmark infrastructure for independent integration.
 *
 * When the ONNX mobile model weights (e.g. thai_mobile_ocr.onnx) are not configured,
 * it clearly marks isAvailable = false and does not produce mock results.
 */
class LocalOnnxOcrEngine : OcrEngine {
    override val type: OcrEngineType = OcrEngineType.LOCAL_ONNX
    private var isConfigured: Boolean = false

    override val isAvailable: Boolean
        get() = isConfigured

    override val unavailableReason: String?
        get() = if (!isConfigured) {
            "ONNX model missing. Requires 'models/thai_ocr.onnx' in app assets or storage."
        } else null

    override suspend fun initialize(context: Context): Result<Unit> {
        val modelFile = File(context.filesDir, "models/thai_ocr.onnx")
        val hasAsset = try {
            context.assets.list("models")?.contains("thai_ocr.onnx") == true
        } catch (e: Exception) {
            false
        }

        isConfigured = modelFile.exists() || hasAsset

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
                errorMessage = unavailableReason ?: "ONNX OCR model not configured on device",
                processingTimeMs = 0L
            )
        }

        return OcrResult.failure(
            engineType = type,
            errorMessage = "ONNX inference pipeline pending model weight deployment.",
            processingTimeMs = 0L
        )
    }

    override fun close() {
        // Cleanup OrtEnvironment and OrtSession when bound
    }
}
