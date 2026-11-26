package com.example.thaiocrbenchmark.data.repository

import android.content.Context
import android.net.Uri
import com.example.thaiocrbenchmark.data.local.BenchmarkDatabaseHelper
import com.example.thaiocrbenchmark.domain.model.BenchmarkRecord
import com.example.thaiocrbenchmark.domain.model.GroundTruth
import com.example.thaiocrbenchmark.domain.model.SlipItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.UUID

class BenchmarkRepository(
    private val dbHelper: BenchmarkDatabaseHelper,
    private val externalScope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {

    private val _slips = MutableStateFlow<List<SlipItem>>(emptyList())
    val slips: StateFlow<List<SlipItem>> = _slips.asStateFlow()

    private val _records = MutableStateFlow<List<BenchmarkRecord>>(emptyList())
    val records: StateFlow<List<BenchmarkRecord>> = _records.asStateFlow()

    init {
        externalScope.launch {
            refresh()
        }
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        val s = dbHelper.getAllSlips()
        val r = dbHelper.getAllBenchmarkRecords()
        _slips.value = s
        _records.value = r
    }

    suspend fun addSlip(slip: SlipItem) = withContext(Dispatchers.IO) {
        dbHelper.insertSlip(slip)
        refresh()
    }

    suspend fun deleteSlip(slipId: String) = withContext(Dispatchers.IO) {
        dbHelper.deleteSlip(slipId)
        refresh()
    }

    suspend fun saveRecord(record: BenchmarkRecord) = withContext(Dispatchers.IO) {
        dbHelper.insertBenchmarkRecord(record)
        refresh()
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        dbHelper.clearAllRecords()
        refresh()
    }

    suspend fun getRecordsForSlip(slipId: String): List<BenchmarkRecord> = withContext(Dispatchers.IO) {
        dbHelper.getBenchmarkRecordsForSlip(slipId)
    }

    /**
     * Loads the bundled benchmark dataset (slip_001.jpg, slip_002.jpg, slip_003.jpg)
     * and ground_truth.csv from assets into the app's local repository.
     */
    suspend fun loadBundledBenchmarkDataset(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val benchmarkDir = File(context.filesDir, "benchmark/images")
            if (!benchmarkDir.exists()) benchmarkDir.mkdirs()

            // 1. Read ground_truth.csv from assets
            val groundTruthMap = mutableMapOf<String, GroundTruth>()
            val assetGtPath = "benchmark/ground_truth/ground_truth.csv"

            context.assets.open(assetGtPath).use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                    // Skip header
                    val header = reader.readLine()
                    var line: String? = reader.readLine()
                    while (line != null) {
                        parseCsvLine(line)?.let { gt ->
                            groundTruthMap[gt.imageName] = gt
                        }
                        line = reader.readLine()
                    }
                }
            }

            // 2. Copy images and insert slips
            var loadedCount = 0
            val imageNames = listOf("slip_001.jpg", "slip_002.jpg", "slip_003.jpg")
            for (imgName in imageNames) {
                val destFile = File(benchmarkDir, imgName)
                if (!destFile.exists()) {
                    try {
                        context.assets.open("benchmark/images/$imgName").use { input ->
                            FileOutputStream(destFile).use { output ->
                                input.copyTo(output)
                            }
                        }
                    } catch (e: Exception) {
                        // ignore if missing from asset
                    }
                }

                if (destFile.exists()) {
                    val gt = groundTruthMap[imgName]
                    val slipItem = SlipItem(
                        id = "bundled_${imgName.substringBefore(".")}",
                        fileName = imgName,
                        uriString = Uri.fromFile(destFile).toString(),
                        dateAdded = System.currentTimeMillis() + loadedCount,
                        groundTruth = gt
                    )
                    dbHelper.insertSlip(slipItem)
                    loadedCount++
                }
            }

            refresh()
            Result.success(loadedCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Imports an image picked from Gallery into local app storage
     */
    suspend fun importImageFromGallery(
        context: Context,
        uri: Uri,
        customGroundTruth: GroundTruth? = null
    ): Result<SlipItem> = withContext(Dispatchers.IO) {
        try {
            val benchmarkDir = File(context.filesDir, "benchmark/images")
            if (!benchmarkDir.exists()) benchmarkDir.mkdirs()

            val slipId = UUID.randomUUID().toString()
            val fileName = "gallery_${System.currentTimeMillis()}.jpg"
            val destFile = File(benchmarkDir, fileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(Exception("Cannot read image from URI"))

            val slipItem = SlipItem(
                id = slipId,
                fileName = fileName,
                uriString = Uri.fromFile(destFile).toString(),
                dateAdded = System.currentTimeMillis(),
                groundTruth = customGroundTruth
            )
            dbHelper.insertSlip(slipItem)
            refresh()
            Result.success(slipItem)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseCsvLine(line: String): GroundTruth? {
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

        if (tokens.size >= 9) {
            val amountVal = tokens[4].toDoubleOrNull() ?: 0.0
            return GroundTruth(
                imageName = tokens[0],
                bankName = tokens[1],
                senderName = tokens[2],
                recipientName = tokens[3],
                amount = amountVal,
                date = tokens[5],
                time = tokens[6],
                transactionId = tokens[7],
                rawText = tokens[8]
            )
        }
        return null
    }
}
