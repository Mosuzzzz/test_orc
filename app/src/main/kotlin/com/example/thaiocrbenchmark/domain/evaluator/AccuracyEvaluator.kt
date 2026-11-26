package com.example.thaiocrbenchmark.domain.evaluator

import com.example.thaiocrbenchmark.domain.model.BenchmarkMetrics
import com.example.thaiocrbenchmark.domain.model.GroundTruth
import com.example.thaiocrbenchmark.domain.model.OcrResult
import kotlin.math.abs

object AccuracyEvaluator {

    fun evaluate(result: OcrResult, groundTruth: GroundTruth): BenchmarkMetrics {
        val cer = ErrorRateCalculator.calculateCer(groundTruth.rawText, result.rawText)
        val wer = ErrorRateCalculator.calculateWer(groundTruth.rawText, result.rawText)

        val extracted = result.extractedFields

        val amountAcc = extracted.amount?.let { extAmt ->
            abs(extAmt - groundTruth.amount) < 0.01
        } ?: false

        val dateAcc = extracted.date?.let { extDate ->
            extDate == groundTruth.date
        } ?: false

        val timeAcc = extracted.time?.let { extTime ->
            extTime == groundTruth.time
        } ?: false

        val recipientSimilarity = extracted.recipientName?.let { extName ->
            ErrorRateCalculator.calculateSimilarity(groundTruth.recipientName, extName)
        } ?: 0f

        val recipientAcc = recipientSimilarity >= 0.8f

        return BenchmarkMetrics(
            cer = cer,
            wer = wer,
            amountAccuracy = amountAcc,
            dateAccuracy = dateAcc,
            timeAccuracy = timeAcc,
            recipientAccuracy = recipientAcc,
            recipientSimilarity = recipientSimilarity,
            processingTimeMs = result.processingTimeMs,
            peakMemoryKb = result.peakMemoryKb,
            confidence = result.confidence,
            detectionTimeMs = result.detectionTimeMs,
            recognitionTimeMs = result.recognitionTimeMs
        )
    }
}
