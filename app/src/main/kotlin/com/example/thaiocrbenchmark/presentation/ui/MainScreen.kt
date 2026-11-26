package com.example.thaiocrbenchmark.presentation.ui

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.presentation.ui.comparison.ComparisonScreen
import com.example.thaiocrbenchmark.presentation.ui.dataset.DatasetScreen
import com.example.thaiocrbenchmark.presentation.ui.export.ExportScreen
import com.example.thaiocrbenchmark.presentation.ui.home.HomeScreen
import com.example.thaiocrbenchmark.presentation.ui.result.ResultDetailScreen
import com.example.thaiocrbenchmark.presentation.ui.testing.TestingScreen
import com.example.thaiocrbenchmark.presentation.viewmodel.BenchmarkViewModel

enum class BenchmarkTab(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Dashboard),
    DATASET("Dataset", Icons.Default.PhotoLibrary),
    TESTING("Test OCR", Icons.Default.PlayCircle),
    COMPARISON("Compare", Icons.Default.CompareArrows),
    EXPORT("Export", Icons.Default.FileDownload)
}

@Composable
fun MainScreen(viewModel: BenchmarkViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val engines = remember { viewModel.getEngines() }
    val context = LocalContext.current

    var currentTab by remember { mutableStateOf(BenchmarkTab.HOME) }
    var viewingRecordId by remember { mutableStateOf<String?>(null) }

    // Toast feedback
    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    // Detail Screen overlay
    if (viewingRecordId != null) {
        val record = uiState.records.firstOrNull { it.id == viewingRecordId }
        val slip = record?.let { r -> uiState.slips.firstOrNull { it.id == r.slipId } }

        if (record != null) {
            ResultDetailScreen(
                record = record,
                slip = slip,
                onBack = { viewingRecordId = null }
            )
            return
        } else {
            viewingRecordId = null
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                BenchmarkTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Surface(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                BenchmarkTab.HOME -> HomeScreen(
                    uiState = uiState,
                    onNavigateToTesting = { currentTab = BenchmarkTab.TESTING },
                    onNavigateToDataset = { currentTab = BenchmarkTab.DATASET },
                    onNavigateToComparison = { currentTab = BenchmarkTab.COMPARISON },
                    onNavigateToExport = { currentTab = BenchmarkTab.EXPORT },
                    onNavigateToResult = { recordId -> viewingRecordId = recordId }
                )
                BenchmarkTab.DATASET -> DatasetScreen(
                    uiState = uiState,
                    onImportGallery = { uris -> viewModel.importGalleryImages(uris) },
                    onLoadBundledDataset = { viewModel.loadBundledDataset() },
                    onDeleteSlip = { slipId -> viewModel.deleteSlip(slipId) }
                )
                BenchmarkTab.TESTING -> TestingScreen(
                    uiState = uiState,
                    engines = engines,
                    onSelectEngine = { type: OcrEngineType -> viewModel.selectEngine(type) },
                    onSelectSlip = { slipId -> viewModel.selectSlip(slipId) },
                    onRunSingleSlip = { slip, engineType -> viewModel.runOcrOnSingleSlip(slip, engineType) },
                    onRunAllSlips = { engineType -> viewModel.runBenchmarkOnAllSlips(engineType) },
                    onNavigateToResult = { recordId -> viewingRecordId = recordId }
                )
                BenchmarkTab.COMPARISON -> ComparisonScreen(
                    uiState = uiState,
                    onNavigateToResult = { recordId -> viewingRecordId = recordId }
                )
                BenchmarkTab.EXPORT -> ExportScreen(
                    uiState = uiState,
                    onExportCsv = { viewModel.exportToCsv() },
                    onClearHistory = { viewModel.clearHistory() }
                )
            }
        }
    }
}
