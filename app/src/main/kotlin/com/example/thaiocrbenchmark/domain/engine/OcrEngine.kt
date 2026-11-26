package com.example.thaiocrbenchmark.domain.engine

import android.content.Context
import android.graphics.Bitmap
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.domain.model.OcrResult

/**
 * Common OCR engine interface allowing each engine to be integrated independently.
 * Conforms to requirements:
 * - Standalone offline execution
 * - Common interface
 * - Clear distinction between unavailable metrics and actual measurements
 */
interface OcrEngine {
    val type: OcrEngineType
    val isAvailable: Boolean
    val unavailableReason: String?

    suspend fun initialize(context: Context): Result<Unit>
    suspend fun recognize(bitmap: Bitmap): OcrResult
    fun close()
}
