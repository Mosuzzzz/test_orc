package com.example.thaiocrbenchmark

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.thaiocrbenchmark.data.local.BenchmarkDatabaseHelper
import com.example.thaiocrbenchmark.data.repository.BenchmarkRepository
import com.example.thaiocrbenchmark.domain.engine.MlKitOcrEngine
import com.example.thaiocrbenchmark.domain.engine.TesseractOcrEngine
import com.example.thaiocrbenchmark.domain.evaluator.AccuracyEvaluator
import com.example.thaiocrbenchmark.domain.evaluator.PreprocessingMode
import com.example.thaiocrbenchmark.domain.model.BenchmarkRecord
import com.example.thaiocrbenchmark.domain.model.GroundTruth
import com.example.thaiocrbenchmark.domain.model.SlipItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class TesseractBenchmarkTest {

    @Test
    fun benchmarkTesseractThaiOnDataset() = runBlocking {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        val dbHelper = BenchmarkDatabaseHelper(appContext)
        val repository = BenchmarkRepository(dbHelper)

        // 1. Initialize Tesseract Engines (Original and Preprocessed)
        val tesseractOriginal = TesseractOcrEngine(PreprocessingMode.ORIGINAL)
        val tesseractPreprocessed = TesseractOcrEngine(PreprocessingMode.PREPROCESSED)
        val mlKit = MlKitOcrEngine()

        val initOrigResult = tesseractOriginal.initialize(appContext)
        val initPrepResult = tesseractPreprocessed.initialize(appContext)
        val initMlKitResult = mlKit.initialize(appContext)

        assertTrue("Tesseract (Original) init failed: ${initOrigResult.exceptionOrNull()?.message}", initOrigResult.isSuccess)
        assertTrue("Tesseract (Preprocessed) init failed: ${initPrepResult.exceptionOrNull()?.message}", initPrepResult.isSuccess)
        assertTrue("ML Kit init failed: ${initMlKitResult.exceptionOrNull()?.message}", initMlKitResult.isSuccess)

        // 2. Load ground truth from assets
        val groundTruths = mutableMapOf<String, GroundTruth>()
        appContext.assets.open("benchmark/ground_truth/ground_truth.csv").use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                reader.readLine() // skip header
                var line: String? = reader.readLine()
                while (line != null) {
                    val tokens = parseCsvLine(line)
                    if (tokens.size >= 9) {
                        val gt = GroundTruth(
                            imageName = tokens[0],
                            bankName = tokens[1],
                            senderName = tokens[2],
                            recipientName = tokens[3],
                            amount = tokens[4].toDoubleOrNull() ?: 0.0,
                            date = tokens[5],
                            time = tokens[6],
                            transactionId = tokens[7],
                            rawText = tokens[8]
                        )
                        groundTruths[gt.imageName] = gt
                    }
                    line = reader.readLine()
                }
            }
        }

        val testImages = listOf("slip_001.jpg", "slip_002.jpg", "slip_003.jpg")
        val engines = listOf(tesseractOriginal, tesseractPreprocessed, mlKit)

        println("\n=========================================================================")
        println("                     TESSERACT 5 THAI OCR BENCHMARK                      ")
        println("=========================================================================\n")

        for (imgName in testImages) {
            val gt = groundTruths[imgName]
            assertNotNull("Ground truth missing for $imgName", gt)

            val bitmap = appContext.assets.open("benchmark/images/$imgName").use {
                BitmapFactory.decodeStream(it)
            }
            assertNotNull("Could not decode bitmap for $imgName", bitmap)

            val slipItem = SlipItem(
                id = "bench_$imgName",
                fileName = imgName,
                uriString = "asset:///benchmark/images/$imgName",
                groundTruth = gt
            )
            repository.addSlip(slipItem)

            println("-------------------------------------------------------------------------")
            println("Image: $imgName | Bank: ${gt!!.bankName} | Expected Amount: ${gt.amount}")
            println("-------------------------------------------------------------------------")

            for (engine in engines) {
                val ocrResult = engine.recognize(bitmap)
                val metrics = AccuracyEvaluator.evaluate(ocrResult, gt)

                val record = BenchmarkRecord(
                    id = UUID.randomUUID().toString(),
                    slipId = slipItem.id,
                    slipFileName = imgName,
                    engineType = engine.type,
                    ocrResult = ocrResult,
                    metrics = metrics
                )
                repository.saveRecord(record)

                println("Engine: [${engine.type.displayName}]")
                println("  Status: ${if (ocrResult.isSuccess) "SUCCESS" else "FAILURE"}")
                println("  Inference Time: ${ocrResult.processingTimeMs} ms")
                println("  Confidence: ${ocrResult.confidence?.let { "%.2f%%".format(it * 100) } ?: "N/A"}")
                println("  Peak Memory: ${ocrResult.peakMemoryKb?.let { "$it KB" } ?: "N/A"}")
                println("  CER (Character Error Rate): ${"%.2f%%".format(metrics.cer * 100)}")
                println("  WER (Word Error Rate): ${"%.2f%%".format(metrics.wer * 100)}")
                println("  Amount Accuracy: ${if (metrics.amountAccuracy) "MATCH" else "MISMATCH"} (Ext: ${ocrResult.extractedFields.amount}, GT: ${gt.amount})")
                println("  Date Accuracy:   ${if (metrics.dateAccuracy) "MATCH" else "MISMATCH"} (Ext: ${ocrResult.extractedFields.date}, GT: ${gt.date})")
                println("  Time Accuracy:   ${if (metrics.timeAccuracy) "MATCH" else "MISMATCH"} (Ext: ${ocrResult.extractedFields.time}, GT: ${gt.time})")
                println("  Recipient Acc:   ${if (metrics.recipientAccuracy) "MATCH" else "MISMATCH"} (Ext: ${ocrResult.extractedFields.recipientName}, GT: ${gt.recipientName})")
                println("  Raw OCR Text Preview (first 100 chars):")
                val preview = ocrResult.rawText.replace("\n", " ").take(100)
                println("    \"$preview...\"")
                println()
            }
        }

        println("=========================================================================")
        println("                 BENCHMARK COMPLETED - ALL RESULTS SAVED                 ")
        println("=========================================================================\n")

        tesseractOriginal.close()
        tesseractPreprocessed.close()
        mlKit.close()
    }

    private fun parseCsvLine(line: String): List<String> {
        val tokens = mutableListOf<String>()
        var inQuotes = false
        val sb = StringBuilder()
        for (ch in line) {
            if (ch == '\"') {
                inQuotes = !inQuotes
            } else if (ch == ',' && !inQuotes) {
                tokens.add(sb.toString().trim())
                sb.clear()
            } else {
                sb.append(ch)
            }
        }
        tokens.add(sb.toString().trim())
        return tokens
    }
}
