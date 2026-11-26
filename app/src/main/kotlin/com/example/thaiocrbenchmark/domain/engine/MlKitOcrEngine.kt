package com.example.thaiocrbenchmark.domain.engine

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import com.example.thaiocrbenchmark.domain.evaluator.ThaiSlipFieldExtractor
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.domain.model.OcrResult
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MlKitOcrEngine : OcrEngine {
    override val type: OcrEngineType = OcrEngineType.ML_KIT
    override val isAvailable: Boolean = true
    override val unavailableReason: String? = null

    private var recognizer: TextRecognizer? = null

    override suspend fun initialize(context: Context): Result<Unit> {
        return try {
            if (recognizer == null) {
                recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun recognize(bitmap: Bitmap): OcrResult {
        val client = recognizer ?: TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).also {
            recognizer = it
        }

        // Measure memory usage before inference
        val runtime = Runtime.getRuntime()
        runtime.gc()
        val memBefore = runtime.totalMemory() - runtime.freeMemory()

        val startTime = SystemClock.elapsedRealtime()

        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val visionText: Text = client.process(image).awaitTask()
            val elapsed = SystemClock.elapsedRealtime() - startTime

            val memAfter = runtime.totalMemory() - runtime.freeMemory()
            val memDeltaKb = if (memAfter > memBefore) (memAfter - memBefore) / 1024 else null

            val rawText = visionText.text

            // ML Kit default options: confidence is only reported if available on symbols/elements.
            // If unavailable, we strictly report null rather than mock values.
            var confSum = 0f
            var confCount = 0
            val blocks = visionText.textBlocks
            for (i in 0 until blocks.size) {
                val block = blocks[i]
                val lines = block.lines
                for (j in 0 until lines.size) {
                    val line = lines[j]
                    val elements = line.elements
                    for (k in 0 until elements.size) {
                        val element = elements[k]
                        element.confidence?.let {
                            confSum += it
                            confCount++
                        }
                    }
                }
            }
            val avgConfidence = if (confCount > 0) (confSum / confCount) else null

            val extracted = ThaiSlipFieldExtractor.extract(rawText)

            OcrResult(
                engineType = type,
                rawText = rawText,
                confidence = avgConfidence,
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
                errorMessage = e.message ?: "ML Kit recognition error",
                processingTimeMs = elapsed
            )
        }
    }

    override fun close() {
        recognizer?.close()
        recognizer = null
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            cont.resume(result)
        }
        addOnFailureListener { exception ->
            cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }
}
