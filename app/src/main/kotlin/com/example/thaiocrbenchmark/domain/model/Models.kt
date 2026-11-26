package com.example.thaiocrbenchmark.domain.model

enum class OcrEngineType(
    val id: String,
    val displayName: String,
    val provider: String,
    val version: String
) {
    ML_KIT(
        id = "ml_kit",
        displayName = "Google ML Kit",
        provider = "Google On-Device",
        version = "16.0.1"
    ),
    TESSERACT(
        id = "tesseract",
        displayName = "Tesseract 5 (Original)",
        provider = "Tesseract4Android (tha+eng)",
        version = "5.5.1"
    ),
    TESSERACT_PREPROCESSED(
        id = "tesseract_preprocessed",
        displayName = "Tesseract 5 (Preprocessed)",
        provider = "Tesseract4Android + Preprocess",
        version = "5.5.1"
    ),
    LOCAL_ONNX(
        id = "local_onnx",
        displayName = "Local ONNX / MobileNet",
        provider = "ONNX Runtime Mobile",
        version = "1.19.0"
    ),
    PADDLE_OCR(
        id = "paddle_ocr",
        displayName = "PaddleOCR PP-OCRv5 Thai",
        provider = "PaddlePaddle / ONNX Runtime",
        version = "5.0-mobile"
    ),
    PADDLE_OCR_PREPROCESSED(
        id = "paddle_ocr_preprocessed",
        displayName = "PaddleOCR PP-OCRv5 Thai (Preprocessed)",
        provider = "PaddlePaddle / ONNX Runtime + Preprocess",
        version = "5.0-mobile"
    );

    companion object {
        fun fromId(id: String): OcrEngineType {
            return entries.firstOrNull { it.id == id } ?: ML_KIT
        }
    }
}

data class SlipFields(
    val amount: Double? = null,
    val amountRaw: String? = null,
    val date: String? = null, // Formatted YYYY-MM-DD
    val dateRaw: String? = null,
    val time: String? = null, // Formatted HH:mm
    val timeRaw: String? = null,
    val recipientName: String? = null,
    val senderName: String? = null,
    val bankName: String? = null,
    val transactionId: String? = null
)

data class OcrResult(
    val engineType: OcrEngineType,
    val rawText: String,
    val confidence: Float?, // null if not reported by engine (e.g. unavailable)
    val processingTimeMs: Long,
    val peakMemoryKb: Long?, // null if not measurable
    val isSuccess: Boolean,
    val errorMessage: String? = null,
    val extractedFields: SlipFields = SlipFields(),
    // Optional per-stage timings (populated by engines that support it, e.g. PaddleOCR)
    val detectionTimeMs: Long? = null,
    val recognitionTimeMs: Long? = null
) {
    companion object {
        fun failure(
            engineType: OcrEngineType,
            errorMessage: String,
            processingTimeMs: Long = 0L
        ): OcrResult {
            return OcrResult(
                engineType = engineType,
                rawText = "",
                confidence = null,
                processingTimeMs = processingTimeMs,
                peakMemoryKb = null,
                isSuccess = false,
                errorMessage = errorMessage,
                extractedFields = SlipFields()
            )
        }
    }
}

data class GroundTruth(
    val imageName: String,
    val bankName: String,
    val senderName: String,
    val recipientName: String,
    val amount: Double,
    val date: String, // YYYY-MM-DD
    val time: String, // HH:mm
    val transactionId: String,
    val rawText: String
)

data class BenchmarkMetrics(
    val cer: Float, // Character Error Rate (0.0 .. 1.0+)
    val wer: Float, // Word Error Rate (0.0 .. 1.0+)
    val amountAccuracy: Boolean,
    val dateAccuracy: Boolean,
    val timeAccuracy: Boolean,
    val recipientAccuracy: Boolean,
    val recipientSimilarity: Float, // 0.0 .. 1.0
    val processingTimeMs: Long,
    val peakMemoryKb: Long?,
    val confidence: Float?,
    // Optional per-stage timings (populated by PaddleOCR)
    val detectionTimeMs: Long? = null,
    val recognitionTimeMs: Long? = null
)

data class SlipItem(
    val id: String,
    val fileName: String,
    val uriString: String,
    val dateAdded: Long = System.currentTimeMillis(),
    val groundTruth: GroundTruth? = null
)

data class BenchmarkRecord(
    val id: String,
    val slipId: String,
    val slipFileName: String,
    val engineType: OcrEngineType,
    val timestamp: Long = System.currentTimeMillis(),
    val ocrResult: OcrResult,
    val metrics: BenchmarkMetrics?
)
