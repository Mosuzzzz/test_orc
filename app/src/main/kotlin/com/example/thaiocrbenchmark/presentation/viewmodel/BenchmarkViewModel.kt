package com.example.thaiocrbenchmark.presentation.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.thaiocrbenchmark.ThaiOcrBenchmarkApp
import com.example.thaiocrbenchmark.data.export.CsvExporter
import com.example.thaiocrbenchmark.domain.engine.OcrEngine
import com.example.thaiocrbenchmark.domain.evaluator.AccuracyEvaluator
import com.example.thaiocrbenchmark.domain.model.BenchmarkRecord
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.domain.model.SlipItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class BenchmarkUiState(
    val slips: List<SlipItem> = emptyList(),
    val records: List<BenchmarkRecord> = emptyList(),
    val selectedEngineType: OcrEngineType = OcrEngineType.ML_KIT,
    val selectedSlipId: String? = null,
    val isProcessing: Boolean = false,
    val progressCurrent: Int = 0,
    val progressTotal: Int = 0,
    val statusMessage: String? = null,
    val lastRunRecordId: String? = null,
    val toastMessage: String? = null
)

class BenchmarkViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ThaiOcrBenchmarkApp
    private val repository = app.repository
    private val engineRegistry = app.engineRegistry

    private val _selectedEngineType = MutableStateFlow(OcrEngineType.ML_KIT)
    private val _selectedSlipId = MutableStateFlow<String?>(null)
    private val _isProcessing = MutableStateFlow(false)
    private val _progressCurrent = MutableStateFlow(0)
    private val _progressTotal = MutableStateFlow(0)
    private val _statusMessage = MutableStateFlow<String?>(null)
    private val _lastRunRecordId = MutableStateFlow<String?>(null)
    private val _toastMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BenchmarkUiState> = combine(
        repository.slips,
        repository.records,
        _selectedEngineType,
        _selectedSlipId,
        _isProcessing,
        _progressCurrent,
        _progressTotal,
        _statusMessage,
        _lastRunRecordId,
        _toastMessage
    ) { params ->
        @Suppress("UNCHECKED_CAST")
        val slips = params[0] as List<SlipItem>
        @Suppress("UNCHECKED_CAST")
        val records = params[1] as List<BenchmarkRecord>
        val engineType = params[2] as OcrEngineType
        val slipId = params[3] as String?
        val processing = params[4] as Boolean
        val pCur = params[5] as Int
        val pTot = params[6] as Int
        val status = params[7] as String?
        val lastRecId = params[8] as String?
        val toast = params[9] as String?

        BenchmarkUiState(
            slips = slips,
            records = records,
            selectedEngineType = engineType,
            selectedSlipId = slipId ?: slips.firstOrNull()?.id,
            isProcessing = processing,
            progressCurrent = pCur,
            progressTotal = pTot,
            statusMessage = status,
            lastRunRecordId = lastRecId,
            toastMessage = toast
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        BenchmarkUiState()
    )

    fun getEngines(): List<OcrEngine> {
        return engineRegistry.getAllEngines()
    }

    fun selectEngine(type: OcrEngineType) {
        _selectedEngineType.value = type
    }

    fun selectSlip(slipId: String?) {
        _selectedSlipId.value = slipId
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun loadBundledDataset() {
        viewModelScope.launch {
            _statusMessage.value = "Loading bundled benchmark dataset..."
            val result = repository.loadBundledBenchmarkDataset(getApplication())
            result.onSuccess { count ->
                _toastMessage.value = "Loaded $count benchmark slip samples with ground truth"
            }.onFailure { err ->
                _toastMessage.value = "Failed to load dataset: ${err.message}"
            }
            _statusMessage.value = null
        }
    }

    fun importGalleryImages(uris: List<Uri>) {
        viewModelScope.launch {
            _statusMessage.value = "Importing ${uris.size} image(s)..."
            var count = 0
            for (uri in uris) {
                val res = repository.importImageFromGallery(getApplication(), uri)
                if (res.isSuccess) count++
            }
            _toastMessage.value = "Imported $count image(s) from Gallery"
            _statusMessage.value = null
        }
    }

    fun deleteSlip(slipId: String) {
        viewModelScope.launch {
            repository.deleteSlip(slipId)
            _toastMessage.value = "Removed slip from dataset"
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _toastMessage.value = "Benchmark history cleared"
        }
    }

    fun runOcrOnSingleSlip(slip: SlipItem, engineType: OcrEngineType) {
        viewModelScope.launch {
            _isProcessing.value = true
            _progressCurrent.value = 1
            _progressTotal.value = 1
            _statusMessage.value = "Running ${engineType.displayName} on ${slip.fileName}..."

            try {
                val record = executeOcrOnSlip(slip, engineType)
                repository.saveRecord(record)
                _lastRunRecordId.value = record.id
                _toastMessage.value = "Benchmark complete: ${record.slipFileName}"
            } catch (e: Exception) {
                _toastMessage.value = "OCR execution failed: ${e.message}"
            } finally {
                _isProcessing.value = false
                _statusMessage.value = null
            }
        }
    }

    fun runBenchmarkOnAllSlips(engineType: OcrEngineType) {
        val slips = uiState.value.slips
        if (slips.isEmpty()) {
            _toastMessage.value = "Dataset is empty. Load or add slips first."
            return
        }

        viewModelScope.launch {
            _isProcessing.value = true
            _progressTotal.value = slips.size
            var lastId: String? = null

            for (i in slips.indices) {
                val slip = slips[i]
                _progressCurrent.value = i + 1
                _statusMessage.value = "Benchmarking ${slip.fileName} (${i + 1}/${slips.size}) on ${engineType.displayName}..."

                try {
                    val record = executeOcrOnSlip(slip, engineType)
                    repository.saveRecord(record)
                    lastId = record.id
                } catch (e: Exception) {
                    // Record failure
                }
            }

            _lastRunRecordId.value = lastId
            _isProcessing.value = false
            _statusMessage.value = null
            _toastMessage.value = "Benchmark completed for ${slips.size} image(s)"
        }
    }

    private suspend fun executeOcrOnSlip(slip: SlipItem, engineType: OcrEngineType): BenchmarkRecord = withContext(Dispatchers.IO) {
        val engine = engineRegistry.getEngine(engineType)
        val bitmap = loadBitmap(slip.uriString)
            ?: throw IllegalStateException("Could not decode image at ${slip.uriString}")

        val ocrResult = engine.recognize(bitmap)
        val metrics = slip.groundTruth?.let { gt ->
            AccuracyEvaluator.evaluate(ocrResult, gt)
        }

        BenchmarkRecord(
            id = UUID.randomUUID().toString(),
            slipId = slip.id,
            slipFileName = slip.fileName,
            engineType = engineType,
            timestamp = System.currentTimeMillis(),
            ocrResult = ocrResult,
            metrics = metrics
        )
    }

    private fun loadBitmap(uriString: String): Bitmap? {
        return try {
            val context = getApplication<Application>()
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                BitmapFactory.decodeFile(uri.path)
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    fun exportToCsv(): File {
        val records = uiState.value.records
        val slipsMap = uiState.value.slips.associateBy { it.id }
        return CsvExporter.exportToFile(getApplication(), records, slipsMap)
    }
}
