package com.example.thaiocrbenchmark.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.thaiocrbenchmark.domain.model.BenchmarkMetrics
import com.example.thaiocrbenchmark.domain.model.BenchmarkRecord
import com.example.thaiocrbenchmark.domain.model.GroundTruth
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.domain.model.OcrResult
import com.example.thaiocrbenchmark.domain.model.SlipFields
import com.example.thaiocrbenchmark.domain.model.SlipItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BenchmarkDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    companion object {
        private const val DATABASE_NAME = "thai_ocr_benchmark.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_SLIPS = "slips"
        private const val TABLE_RECORDS = "benchmark_records"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_SLIPS (
                id TEXT PRIMARY KEY,
                file_name TEXT NOT NULL,
                uri_string TEXT NOT NULL,
                date_added INTEGER NOT NULL,
                gt_bank TEXT,
                gt_sender TEXT,
                gt_recipient TEXT,
                gt_amount REAL,
                gt_date TEXT,
                gt_time TEXT,
                gt_ref_no TEXT,
                gt_raw_text TEXT
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_RECORDS (
                id TEXT PRIMARY KEY,
                slip_id TEXT NOT NULL,
                slip_file_name TEXT NOT NULL,
                engine_type TEXT NOT NULL,
                timestamp INTEGER NOT NULL,
                is_success INTEGER NOT NULL,
                error_message TEXT,
                raw_text TEXT NOT NULL,
                confidence REAL,
                processing_time_ms INTEGER NOT NULL,
                peak_memory_kb INTEGER,
                ext_amount REAL,
                ext_date TEXT,
                ext_time TEXT,
                ext_recipient TEXT,
                ext_bank TEXT,
                ext_ref_no TEXT,
                cer REAL,
                wer REAL,
                amount_acc INTEGER,
                date_acc INTEGER,
                time_acc INTEGER,
                recipient_acc INTEGER,
                recipient_similarity REAL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_RECORDS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SLIPS")
        onCreate(db)
    }

    // ---------------- Slip Operations ----------------

    suspend fun insertSlip(slip: SlipItem) = withContext(Dispatchers.IO) {
        writableDatabase.use { db ->
            val values = ContentValues().apply {
                put("id", slip.id)
                put("file_name", slip.fileName)
                put("uri_string", slip.uriString)
                put("date_added", slip.dateAdded)
                slip.groundTruth?.let { gt ->
                    put("gt_bank", gt.bankName)
                    put("gt_sender", gt.senderName)
                    put("gt_recipient", gt.recipientName)
                    put("gt_amount", gt.amount)
                    put("gt_date", gt.date)
                    put("gt_time", gt.time)
                    put("gt_ref_no", gt.transactionId)
                    put("gt_raw_text", gt.rawText)
                }
            }
            db.insertWithOnConflict(TABLE_SLIPS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    suspend fun getAllSlips(): List<SlipItem> = withContext(Dispatchers.IO) {
        val list = mutableListOf<SlipItem>()
        readableDatabase.rawQuery("SELECT * FROM $TABLE_SLIPS ORDER BY date_added ASC", null).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursorToSlip(cursor))
            }
        }
        list
    }

    suspend fun getSlipById(id: String): SlipItem? = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT * FROM $TABLE_SLIPS WHERE id = ?", arrayOf(id)).use { cursor ->
            if (cursor.moveToNext()) {
                cursorToSlip(cursor)
            } else null
        }
    }

    suspend fun deleteSlip(id: String) = withContext(Dispatchers.IO) {
        writableDatabase.use { db ->
            db.delete(TABLE_SLIPS, "id = ?", arrayOf(id))
            db.delete(TABLE_RECORDS, "slip_id = ?", arrayOf(id))
        }
    }

    private fun cursorToSlip(cursor: Cursor): SlipItem {
        val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
        val fileName = cursor.getString(cursor.getColumnIndexOrThrow("file_name"))
        val uriString = cursor.getString(cursor.getColumnIndexOrThrow("uri_string"))
        val dateAdded = cursor.getLong(cursor.getColumnIndexOrThrow("date_added"))

        val gtRawText = cursor.getString(cursor.getColumnIndexOrThrow("gt_raw_text"))
        val groundTruth = if (!gtRawText.isNullOrEmpty()) {
            GroundTruth(
                imageName = fileName,
                bankName = cursor.getString(cursor.getColumnIndexOrThrow("gt_bank")) ?: "",
                senderName = cursor.getString(cursor.getColumnIndexOrThrow("gt_sender")) ?: "",
                recipientName = cursor.getString(cursor.getColumnIndexOrThrow("gt_recipient")) ?: "",
                amount = cursor.getDouble(cursor.getColumnIndexOrThrow("gt_amount")),
                date = cursor.getString(cursor.getColumnIndexOrThrow("gt_date")) ?: "",
                time = cursor.getString(cursor.getColumnIndexOrThrow("gt_time")) ?: "",
                transactionId = cursor.getString(cursor.getColumnIndexOrThrow("gt_ref_no")) ?: "",
                rawText = gtRawText
            )
        } else null

        return SlipItem(
            id = id,
            fileName = fileName,
            uriString = uriString,
            dateAdded = dateAdded,
            groundTruth = groundTruth
        )
    }

    // ---------------- Benchmark Record Operations ----------------

    suspend fun insertBenchmarkRecord(record: BenchmarkRecord) = withContext(Dispatchers.IO) {
        writableDatabase.use { db ->
            val values = ContentValues().apply {
                put("id", record.id)
                put("slip_id", record.slipId)
                put("slip_file_name", record.slipFileName)
                put("engine_type", record.engineType.id)
                put("timestamp", record.timestamp)
                put("is_success", if (record.ocrResult.isSuccess) 1 else 0)
                put("error_message", record.ocrResult.errorMessage)
                put("raw_text", record.ocrResult.rawText)
                record.ocrResult.confidence?.let { put("confidence", it) }
                put("processing_time_ms", record.ocrResult.processingTimeMs)
                record.ocrResult.peakMemoryKb?.let { put("peak_memory_kb", it) }

                val ext = record.ocrResult.extractedFields
                ext.amount?.let { put("ext_amount", it) }
                put("ext_date", ext.date)
                put("ext_time", ext.time)
                put("ext_recipient", ext.recipientName)
                put("ext_bank", ext.bankName)
                put("ext_ref_no", ext.transactionId)

                record.metrics?.let { m ->
                    put("cer", m.cer)
                    put("wer", m.wer)
                    put("amount_acc", if (m.amountAccuracy) 1 else 0)
                    put("date_acc", if (m.dateAccuracy) 1 else 0)
                    put("time_acc", if (m.timeAccuracy) 1 else 0)
                    put("recipient_acc", if (m.recipientAccuracy) 1 else 0)
                    put("recipient_similarity", m.recipientSimilarity)
                }
            }
            db.insertWithOnConflict(TABLE_RECORDS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    suspend fun getAllBenchmarkRecords(): List<BenchmarkRecord> = withContext(Dispatchers.IO) {
        val list = mutableListOf<BenchmarkRecord>()
        readableDatabase.rawQuery("SELECT * FROM $TABLE_RECORDS ORDER BY timestamp DESC", null).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursorToRecord(cursor))
            }
        }
        list
    }

    suspend fun getBenchmarkRecordsForSlip(slipId: String): List<BenchmarkRecord> = withContext(Dispatchers.IO) {
        val list = mutableListOf<BenchmarkRecord>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_RECORDS WHERE slip_id = ? ORDER BY timestamp DESC",
            arrayOf(slipId)
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursorToRecord(cursor))
            }
        }
        list
    }

    suspend fun clearAllRecords() = withContext(Dispatchers.IO) {
        writableDatabase.use { db ->
            db.delete(TABLE_RECORDS, null, null)
        }
    }

    private fun cursorToRecord(cursor: Cursor): BenchmarkRecord {
        val id = cursor.getString(cursor.getColumnIndexOrThrow("id"))
        val slipId = cursor.getString(cursor.getColumnIndexOrThrow("slip_id"))
        val slipFileName = cursor.getString(cursor.getColumnIndexOrThrow("slip_file_name"))
        val engineTypeId = cursor.getString(cursor.getColumnIndexOrThrow("engine_type"))
        val engineType = OcrEngineType.fromId(engineTypeId)
        val timestamp = cursor.getLong(cursor.getColumnIndexOrThrow("timestamp"))
        val isSuccess = cursor.getInt(cursor.getColumnIndexOrThrow("is_success")) == 1
        val errorMessage = cursor.getString(cursor.getColumnIndexOrThrow("error_message"))
        val rawText = cursor.getString(cursor.getColumnIndexOrThrow("raw_text")) ?: ""

        val confCol = cursor.getColumnIndexOrThrow("confidence")
        val confidence = if (!cursor.isNull(confCol)) cursor.getFloat(confCol) else null

        val processingTimeMs = cursor.getLong(cursor.getColumnIndexOrThrow("processing_time_ms"))
        val memCol = cursor.getColumnIndexOrThrow("peak_memory_kb")
        val peakMemoryKb = if (!cursor.isNull(memCol)) cursor.getLong(memCol) else null

        val extAmountCol = cursor.getColumnIndexOrThrow("ext_amount")
        val extAmount = if (!cursor.isNull(extAmountCol)) cursor.getDouble(extAmountCol) else null
        val extDate = cursor.getString(cursor.getColumnIndexOrThrow("ext_date"))
        val extTime = cursor.getString(cursor.getColumnIndexOrThrow("ext_time"))
        val extRecipient = cursor.getString(cursor.getColumnIndexOrThrow("ext_recipient"))
        val extBank = cursor.getString(cursor.getColumnIndexOrThrow("ext_bank"))
        val extRefNo = cursor.getString(cursor.getColumnIndexOrThrow("ext_ref_no"))

        val extracted = SlipFields(
            amount = extAmount,
            date = extDate,
            time = extTime,
            recipientName = extRecipient,
            bankName = extBank,
            transactionId = extRefNo
        )

        val ocrResult = OcrResult(
            engineType = engineType,
            rawText = rawText,
            confidence = confidence,
            processingTimeMs = processingTimeMs,
            peakMemoryKb = peakMemoryKb,
            isSuccess = isSuccess,
            errorMessage = errorMessage,
            extractedFields = extracted
        )

        val cerCol = cursor.getColumnIndexOrThrow("cer")
        val metrics = if (!cursor.isNull(cerCol)) {
            val cer = cursor.getFloat(cerCol)
            val wer = cursor.getFloat(cursor.getColumnIndexOrThrow("wer"))
            val amountAcc = cursor.getInt(cursor.getColumnIndexOrThrow("amount_acc")) == 1
            val dateAcc = cursor.getInt(cursor.getColumnIndexOrThrow("date_acc")) == 1
            val timeAcc = cursor.getInt(cursor.getColumnIndexOrThrow("time_acc")) == 1
            val recAcc = cursor.getInt(cursor.getColumnIndexOrThrow("recipient_acc")) == 1
            val recSim = cursor.getFloat(cursor.getColumnIndexOrThrow("recipient_similarity"))

            BenchmarkMetrics(
                cer = cer,
                wer = wer,
                amountAccuracy = amountAcc,
                dateAccuracy = dateAcc,
                timeAccuracy = timeAcc,
                recipientAccuracy = recAcc,
                recipientSimilarity = recSim,
                processingTimeMs = processingTimeMs,
                peakMemoryKb = peakMemoryKb,
                confidence = confidence
            )
        } else null

        return BenchmarkRecord(
            id = id,
            slipId = slipId,
            slipFileName = slipFileName,
            engineType = engineType,
            timestamp = timestamp,
            ocrResult = ocrResult,
            metrics = metrics
        )
    }
}
