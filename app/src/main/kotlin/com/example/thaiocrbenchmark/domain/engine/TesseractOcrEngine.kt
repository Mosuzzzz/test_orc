package com.example.thaiocrbenchmark.domain.engine

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.example.thaiocrbenchmark.domain.evaluator.ImagePreprocessor
import com.example.thaiocrbenchmark.domain.evaluator.PreprocessingMode
import com.example.thaiocrbenchmark.domain.evaluator.ThaiSlipFieldExtractor
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.domain.model.OcrResult
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Tesseract 5 OCR Engine using Tesseract4Android native binding.
 * Supports offline Thai + English recognition, confidence reporting,
 * and dual image processing modes (Original vs Preprocessed).
 */
class TesseractOcrEngine(
    val preprocessingMode: PreprocessingMode = PreprocessingMode.ORIGINAL
) : OcrEngine {

    override val type: OcrEngineType = if (preprocessingMode == PreprocessingMode.ORIGINAL) {
        OcrEngineType.TESSERACT
    } else {
        OcrEngineType.TESSERACT_PREPROCESSED
    }

    private var tessBaseAPI: TessBaseAPI? = null
    private var isInitialized: Boolean = false
    private var initError: String? = null

    override val isAvailable: Boolean
        get() = isInitialized

    override val unavailableReason: String?
        get() = initError ?: if (!isInitialized) "Tesseract engine not yet initialized" else null

    override suspend fun initialize(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // 1. Prepare tessdata directory in app private files
            val tessDir = File(context.filesDir, "tessdata")
            if (!tessDir.exists()) {
                tessDir.mkdirs()
            }

            // 2. Extract tha.traineddata and eng.traineddata from assets if not present
            extractModelIfMissing(context, "tessdata/tha.traineddata", File(tessDir, "tha.traineddata"))
            extractModelIfMissing(context, "tessdata/eng.traineddata", File(tessDir, "eng.traineddata"))

            val thaFile = File(tessDir, "tha.traineddata")
            val engFile = File(tessDir, "eng.traineddata")

            if (!thaFile.exists() || thaFile.length() == 0L) {
                initError = "tha.traineddata model missing or empty"
                return@withContext Result.failure(IllegalStateException(initError))
            }
            if (!engFile.exists() || engFile.length() == 0L) {
                initError = "eng.traineddata model missing or empty"
                return@withContext Result.failure(IllegalStateException(initError))
            }

            // 3. Initialize TessBaseAPI instance with tha+eng models
            val tess = TessBaseAPI()
            // Tesseract expects parent directory containing the "tessdata" folder
            val dataPath = context.filesDir.absolutePath
            val success = tess.init(dataPath, "tha+eng")

            if (!success) {
                initError = "TessBaseAPI failed to initialize with tha+eng models"
                tess.recycle()
                return@withContext Result.failure(IllegalStateException(initError))
            }

            // Set page segmentation mode to automatic page segmentation
            tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO

            tessBaseAPI = tess
            isInitialized = true
            initError = null
            Result.success(Unit)
        } catch (e: Exception) {
            initError = "Tesseract init failed: ${e.message}"
            isInitialized = false
            Result.failure(e)
        }
    }

    override suspend fun recognize(bitmap: Bitmap): OcrResult = withContext(Dispatchers.Default) {
        val tess = tessBaseAPI
        if (!isInitialized || tess == null) {
            return@withContext OcrResult.failure(
                engineType = type,
                errorMessage = unavailableReason ?: "Tesseract not initialized",
                processingTimeMs = 0L
            )
        }

        // Measure memory usage before inference
        val runtime = Runtime.getRuntime()
        runtime.gc()
        val memBefore = runtime.totalMemory() - runtime.freeMemory()

        val startTime = SystemClock.elapsedRealtime()

        // Apply Image Preprocessing mode without mutating original image
        val processedBitmap = ImagePreprocessor.preprocess(bitmap, preprocessingMode)

        try {
            tess.setImage(processedBitmap)
            val rawText = tess.utF8Text ?: ""
            val confidenceInt = tess.meanConfidence() // 0 to 100
            val confidenceFloat = if (confidenceInt >= 0) confidenceInt / 100f else null

            val elapsed = SystemClock.elapsedRealtime() - startTime

            val memAfter = runtime.totalMemory() - runtime.freeMemory()
            val memDeltaKb = if (memAfter > memBefore) (memAfter - memBefore) / 1024 else null

            // Clean Leptonica memory for next image
            tess.clear()

            // Extract Thai transfer slip transaction fields
            val extracted = ThaiSlipFieldExtractor.extract(rawText)

            OcrResult(
                engineType = type,
                rawText = rawText,
                confidence = confidenceFloat,
                processingTimeMs = elapsed,
                peakMemoryKb = memDeltaKb,
                isSuccess = true,
                errorMessage = null,
                extractedFields = extracted
            )
        } catch (e: Exception) {
            val elapsed = SystemClock.elapsedRealtime() - startTime
            OcrResult.failure(
                engineType = type,
                errorMessage = e.message ?: "Tesseract recognition failed",
                processingTimeMs = elapsed
            )
        } finally {
            if (processedBitmap != bitmap) {
                processedBitmap.recycle()
            }
        }
    }

    override fun close() {
        try {
            tessBaseAPI?.recycle()
        } catch (e: Exception) {
            // ignore
        } finally {
            tessBaseAPI = null
            isInitialized = false
        }
    }

    private fun extractModelIfMissing(context: Context, assetPath: String, destFile: File) {
        if (destFile.exists() && destFile.length() > 0L) {
            return
        }

        context.assets.open(assetPath).use { input: InputStream ->
            FileOutputStream(destFile).use { output: FileOutputStream ->
                val buffer = ByteArray(32 * 1024)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        }
    }
}
