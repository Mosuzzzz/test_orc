package com.example.thaiocrbenchmark.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.thaiocrbenchmark.domain.model.BenchmarkRecord
import com.example.thaiocrbenchmark.domain.model.SlipItem
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExporter {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    fun generateCsvString(
        records: List<BenchmarkRecord>,
        slipsMap: Map<String, SlipItem>
    ): String {
        val sb = StringBuilder()
        // Header
        sb.append(
            listOf(
                "record_id",
                "timestamp",
                "engine_id",
                "engine_name",
                "slip_file",
                "status",
                "processing_time_ms",
                "peak_memory_kb",
                "confidence",
                "cer_percent",
                "wer_percent",
                "amount_accuracy",
                "extracted_amount",
                "gt_amount",
                "date_accuracy",
                "extracted_date",
                "gt_date",
                "time_accuracy",
                "extracted_time",
                "gt_time",
                "recipient_accuracy",
                "recipient_similarity_percent",
                "extracted_recipient",
                "gt_recipient",
                "error_message",
                "raw_ocr_text",
                "detection_time_ms",
                "recognition_time_ms"
            ).joinToString(",")
        ).append("\n")

        for (r in records) {
            val slip = slipsMap[r.slipId]
            val gt = slip?.groundTruth
            val ext = r.ocrResult.extractedFields
            val m = r.metrics

            val formattedTime = dateFormat.format(Date(r.timestamp))
            val memoryDisplay = r.ocrResult.peakMemoryKb?.toString() ?: "N/A"
            val confDisplay = r.ocrResult.confidence?.let { String.format(Locale.US, "%.4f", it) } ?: "N/A"
            val cerDisplay = m?.let { String.format(Locale.US, "%.2f", it.cer * 100) } ?: "N/A"
            val werDisplay = m?.let { String.format(Locale.US, "%.2f", it.wer * 100) } ?: "N/A"
            val amountAcc = m?.let { if (it.amountAccuracy) "MATCH" else "MISMATCH" } ?: "N/A"
            val dateAcc = m?.let { if (it.dateAccuracy) "MATCH" else "MISMATCH" } ?: "N/A"
            val timeAcc = m?.let { if (it.timeAccuracy) "MATCH" else "MISMATCH" } ?: "N/A"
            val recAcc = m?.let { if (it.recipientAccuracy) "MATCH" else "MISMATCH" } ?: "N/A"
            val recSim = m?.let { String.format(Locale.US, "%.2f", it.recipientSimilarity * 100) } ?: "N/A"

            val row = listOf(
                escapeCsv(r.id),
                escapeCsv(formattedTime),
                escapeCsv(r.engineType.id),
                escapeCsv(r.engineType.displayName),
                escapeCsv(r.slipFileName),
                if (r.ocrResult.isSuccess) "SUCCESS" else "FAILURE",
                r.ocrResult.processingTimeMs.toString(),
                escapeCsv(memoryDisplay),
                escapeCsv(confDisplay),
                escapeCsv(cerDisplay),
                escapeCsv(werDisplay),
                escapeCsv(amountAcc),
                escapeCsv(ext.amount?.toString() ?: ""),
                escapeCsv(gt?.amount?.toString() ?: ""),
                escapeCsv(dateAcc),
                escapeCsv(ext.date ?: ""),
                escapeCsv(gt?.date ?: ""),
                escapeCsv(timeAcc),
                escapeCsv(ext.time ?: ""),
                escapeCsv(gt?.time ?: ""),
                escapeCsv(recAcc),
                escapeCsv(recSim),
                escapeCsv(ext.recipientName ?: ""),
                escapeCsv(gt?.recipientName ?: ""),
                escapeCsv(r.ocrResult.errorMessage ?: ""),
                escapeCsv(r.ocrResult.rawText),
                r.ocrResult.detectionTimeMs?.toString() ?: "N/A",
                r.ocrResult.recognitionTimeMs?.toString() ?: "N/A"
            )
            sb.append(row.joinToString(",")).append("\n")
        }

        return sb.toString()
    }

    fun exportToFile(
        context: Context,
        records: List<BenchmarkRecord>,
        slipsMap: Map<String, SlipItem>
    ): File {
        val exportDir = File(context.cacheDir, "exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val file = File(exportDir, "benchmark_results_$timeStamp.csv")

        val csvContent = generateCsvString(records, slipsMap)
        FileWriter(file).use { writer ->
            writer.write(csvContent)
        }

        return file
    }

    fun createShareIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Thai OCR Benchmark Results")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun escapeCsv(value: String): String {
        return if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }
}
