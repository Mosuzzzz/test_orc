package com.example.thaiocrbenchmark

import com.example.thaiocrbenchmark.domain.evaluator.AccuracyEvaluator
import com.example.thaiocrbenchmark.domain.evaluator.ErrorRateCalculator
import com.example.thaiocrbenchmark.domain.evaluator.ThaiSlipFieldExtractor
import com.example.thaiocrbenchmark.domain.model.GroundTruth
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.domain.model.OcrResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetricsTest {

    @Test
    fun testCerExactMatch() {
        val cer = ErrorRateCalculator.calculateCer("สวัสดีประเทศไทย", "สวัสดีประเทศไทย")
        assertEquals(0f, cer, 0.001f)
    }

    @Test
    fun testCerWithSubstitution() {
        val gt = "12345"
        val hyp = "12395"
        val cer = ErrorRateCalculator.calculateCer(gt, hyp)
        assertEquals(0.2f, cer, 0.001f) // 1 substitution out of 5 chars = 20%
    }

    @Test
    fun testWerExactMatch() {
        val wer = ErrorRateCalculator.calculateWer("โอนเงิน สำเร็จ จำนวน 1,500.00 บาท", "โอนเงิน สำเร็จ จำนวน 1,500.00 บาท")
        assertEquals(0f, wer, 0.001f)
    }

    @Test
    fun testThaiSlipFieldExtraction() {
        val sampleText = """
            ธนาคารกสิกรไทย
            โอนเงินสำเร็จ
            25 พ.ย. 2567 14:32 น.
            จาก นาย สมชาย ใจดี
            ธ.กสิกรไทย xxx-x-x1234-x
            ไปยัง นาย วิชัย มั่นคง
            พร้อมเพย์ 081-xxx-5678
            จำนวนเงิน (Amount): 1,500.00 บาท
            ค่าธรรมเนียม (Fee): 0.00 บาท
            เลขที่รายการ: 014329143209876543
        """.trimIndent()

        val fields = ThaiSlipFieldExtractor.extract(sampleText)

        assertEquals(1500.00, fields.amount ?: 0.0, 0.001)
        assertEquals("2024-11-25", fields.date)
        assertEquals("14:32", fields.time)
        assertEquals("นาย วิชัย มั่นคง", fields.recipientName)
        assertEquals("014329143209876543", fields.transactionId)
    }

    @Test
    fun testAccuracyEvaluator() {
        val gt = GroundTruth(
            imageName = "slip_001.jpg",
            bankName = "ธนาคารกสิกรไทย",
            senderName = "นาย สมชาย ใจดี",
            recipientName = "นาย วิชัย มั่นคง",
            amount = 1500.00,
            date = "2024-11-25",
            time = "14:32",
            transactionId = "014329143209876543",
            rawText = "โอนเงินสำเร็จ 25 พ.ย. 2567 14:32 น. จาก นาย สมชาย ใจดี ไปยัง นาย วิชัย มั่นคง จำนวนเงิน 1,500.00 บาท"
        )

        val extractedText = "โอนเงินสำเร็จ 25 พ.ย. 2567 14:32 น. จาก นาย สมชาย ใจดี ไปยัง นาย วิชัย มั่นคง จำนวนเงิน 1,500.00 บาท"
        val fields = ThaiSlipFieldExtractor.extract(extractedText)

        val result = OcrResult(
            engineType = OcrEngineType.ML_KIT,
            rawText = extractedText,
            confidence = 0.95f,
            processingTimeMs = 120L,
            peakMemoryKb = 4096L,
            isSuccess = true,
            extractedFields = fields
        )

        val metrics = AccuracyEvaluator.evaluate(result, gt)
        println("DEBUG fields: $fields")
        println("DEBUG metrics: cer=${metrics.cer}, wer=${metrics.wer}, amount=${metrics.amountAccuracy}, date=${metrics.dateAccuracy}, time=${metrics.timeAccuracy}, rec=${metrics.recipientAccuracy}, recSim=${metrics.recipientSimilarity}")

        assertEquals(0f, metrics.cer, 0.001f)
        assertEquals(0f, metrics.wer, 0.001f)
        assertTrue("Amount accuracy", metrics.amountAccuracy)
        assertTrue("Date accuracy", metrics.dateAccuracy)
        assertTrue("Time accuracy", metrics.timeAccuracy)
        assertTrue("Recipient accuracy", metrics.recipientAccuracy)

        assertEquals(120L, metrics.processingTimeMs)
        assertEquals(4096L, metrics.peakMemoryKb)
    }
}
