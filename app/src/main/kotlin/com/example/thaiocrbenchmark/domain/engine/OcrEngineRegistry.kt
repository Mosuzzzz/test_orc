package com.example.thaiocrbenchmark.domain.engine

import android.content.Context
import com.example.thaiocrbenchmark.domain.evaluator.PreprocessingMode
import com.example.thaiocrbenchmark.domain.model.OcrEngineType

class OcrEngineRegistry(
    private val engines: Map<OcrEngineType, OcrEngine>
) {
    fun getEngine(type: OcrEngineType): OcrEngine {
        return engines[type] ?: throw IllegalArgumentException("Engine $type not registered")
    }

    fun getAllEngines(): List<OcrEngine> {
        return OcrEngineType.entries.mapNotNull { engines[it] }
    }

    suspend fun initializeAll(context: Context) {
        engines.values.forEach { it.initialize(context) }
    }

    fun closeAll() {
        engines.values.forEach { it.close() }
    }

    companion object {
        fun defaultRegistry(): OcrEngineRegistry {
            return OcrEngineRegistry(
                mapOf(
                    OcrEngineType.ML_KIT to MlKitOcrEngine(),
                    OcrEngineType.TESSERACT to TesseractOcrEngine(PreprocessingMode.ORIGINAL),
                    OcrEngineType.TESSERACT_PREPROCESSED to TesseractOcrEngine(PreprocessingMode.PREPROCESSED),
                    OcrEngineType.LOCAL_ONNX to LocalOnnxOcrEngine(),
                    OcrEngineType.PADDLE_OCR to PaddleOcrEngine(PreprocessingMode.ORIGINAL),
                    OcrEngineType.PADDLE_OCR_PREPROCESSED to PaddleOcrEngine(PreprocessingMode.PREPROCESSED)
                )
            )
        }
    }
}
