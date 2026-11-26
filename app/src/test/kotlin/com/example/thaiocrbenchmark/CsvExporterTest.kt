package com.example.thaiocrbenchmark

import com.example.thaiocrbenchmark.data.export.CsvExporter
import com.example.thaiocrbenchmark.domain.evaluator.AccuracyEvaluator
import com.example.thaiocrbenchmark.domain.model.*
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {

    @Test
    fun testCsvGenerationContainsAllRequiredFields() {
        val gt = GroundTruth(
            imageName = "slip_001.jpg",
            bankName = "ธนาคารกสิกรไทย",
            senderName = "นาย สมชาย ใจดี",
            recipientName = "นาย วิชัย มั่นคง",
            amount = 1500.00,
            date = "2024-11-25",
            time = "14:32",
            transactionId = "014329143209876543",
            rawText = "โอนเงินสำเร็จ"
        )

        val slip = SlipItem(
            id = "slip_1",
            fileName = "slip_001.jpg",
            uriString = "file:///dummy/slip_001.jpg",
            groundTruth = gt
        )

        val ocrResult = OcrResult(
            engineType = OcrEngineType.ML_KIT,
            rawText = "โอนเงินสำเร็จ",
            confidence = 0.98f,
            processingTimeMs = 85L,
            peakMemoryKb = 2048L,
            isSuccess = true,
            extractedFields = SlipFields(
                amount = 1500.00,
                date = "2024-11-25",
                time = "14:32",
                recipientName = "นาย วิชัย มั่นคง"
            )
        )

        val metrics = AccuracyEvaluator.evaluate(ocrResult, gt)

        val record = BenchmarkRecord(
            id = "rec_001",
            slipId = slip.id,
            slipFileName = slip.fileName,
            engineType = OcrEngineType.ML_KIT,
            ocrResult = ocrResult,
            metrics = metrics
        )

        val csvString = CsvExporter.generateCsvString(
            listOf(record),
            mapOf(slip.id to slip)
        )

        assertTrue(csvString.contains("record_id,timestamp,engine_id"))
        assertTrue(csvString.contains("slip_001.jpg"))
        assertTrue(csvString.contains("ml_kit"))
        assertTrue(csvString.contains("1500.0"))
        assertTrue(csvString.contains("85"))
        assertTrue(csvString.contains("2048"))
        assertTrue(csvString.contains("0.9800"))
        assertTrue(csvString.contains("MATCH"))
    }
}
