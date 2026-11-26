package com.example.thaiocrbenchmark.presentation.ui.comparison

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.thaiocrbenchmark.domain.model.BenchmarkRecord
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.presentation.ui.components.MetricBadge
import com.example.thaiocrbenchmark.presentation.viewmodel.BenchmarkUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComparisonScreen(
    uiState: BenchmarkUiState,
    onNavigateToResult: (String) -> Unit
) {
    val records = uiState.records

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Benchmark Engine Comparison") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            // Header summary
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Engine Evaluation Matrix",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Side-by-side comparison of accuracy, error rates, and latency across Thai bank slips.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Engine Aggregated Comparison Table
            item {
                Text(
                    text = "Aggregated Benchmark Metrics",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(scrollState)
                            .padding(14.dp)
                    ) {
                        // Header row
                        Row(modifier = Modifier.padding(bottom = 8.dp)) {
                            TableHeaderCell("Engine", 140.dp)
                            TableHeaderCell("Avg CER", 85.dp)
                            TableHeaderCell("Avg WER", 85.dp)
                            TableHeaderCell("Avg Speed", 90.dp)
                            TableHeaderCell("Peak Mem", 85.dp)
                            TableHeaderCell("Amt Acc", 85.dp)
                            TableHeaderCell("Date Acc", 85.dp)
                            TableHeaderCell("Runs", 60.dp)
                        }
                        HorizontalDivider()

                        OcrEngineType.entries.forEach { engineType ->
                            val engineRecords = records.filter { it.engineType == engineType && it.ocrResult.isSuccess && it.metrics != null }
                            val totalRuns = records.count { it.engineType == engineType }

                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TableCell(engineType.displayName, 140.dp, isBold = true)

                                if (engineRecords.isNotEmpty()) {
                                    val avgCer = engineRecords.map { it.metrics!!.cer }.average().toFloat() * 100
                                    val avgWer = engineRecords.map { it.metrics!!.wer }.average().toFloat() * 100
                                    val avgSpeed = engineRecords.map { it.ocrResult.processingTimeMs }.average().toLong()
                                    val memRecords = engineRecords.mapNotNull { it.ocrResult.peakMemoryKb }
                                    val avgMem = if (memRecords.isNotEmpty()) "${(memRecords.average() / 1024).toInt()} MB" else "N/A"
                                    val amtAcc = (engineRecords.count { it.metrics!!.amountAccuracy }.toFloat() / engineRecords.size * 100).toInt()
                                    val dateAcc = (engineRecords.count { it.metrics!!.dateAccuracy }.toFloat() / engineRecords.size * 100).toInt()

                                    TableCell(String.format(Locale.US, "%.1f%%", avgCer), 85.dp, textColor = if (avgCer < 10f) Color(0xFF16A34A) else Color(0xFFDC2626))
                                    TableCell(String.format(Locale.US, "%.1f%%", avgWer), 85.dp, textColor = if (avgWer < 20f) Color(0xFF16A34A) else Color(0xFFDC2626))
                                    TableCell("$avgSpeed ms", 90.dp)
                                    TableCell(avgMem, 85.dp)
                                    TableCell("$amtAcc%", 85.dp)
                                    TableCell("$dateAcc%", 85.dp)
                                    TableCell("$totalRuns", 60.dp)
                                } else {
                                    TableCell("Pending", 85.dp, textColor = Color(0xFF94A3B8))
                                    TableCell("Pending", 85.dp, textColor = Color(0xFF94A3B8))
                                    TableCell("Pending", 90.dp, textColor = Color(0xFF94A3B8))
                                    TableCell("Pending", 85.dp, textColor = Color(0xFF94A3B8))
                                    TableCell("Pending", 85.dp, textColor = Color(0xFF94A3B8))
                                    TableCell("Pending", 85.dp, textColor = Color(0xFF94A3B8))
                                    TableCell("$totalRuns", 60.dp)
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }

            // Breakdown by Individual Slip
            item {
                Text(
                    text = "Slip-by-Slip Comparison Breakdown",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            if (uiState.slips.isEmpty()) {
                item {
                    Text("No slips in dataset to compare.")
                }
            } else {
                items(uiState.slips, key = { it.id }) { slip ->
                    SlipComparisonCard(
                        slipFileName = slip.fileName,
                        records = records.filter { it.slipId == slip.id },
                        onNavigateToResult = onNavigateToResult
                    )
                }
            }
        }
    }
}

@Composable
private fun SlipComparisonCard(
    slipFileName: String,
    records: List<BenchmarkRecord>,
    onNavigateToResult: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = slipFileName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (records.isEmpty()) {
                Text(
                    text = "Not yet benchmarked with any engine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    records.forEach { record ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = record.engineType.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "${record.ocrResult.processingTimeMs} ms" +
                                                (record.metrics?.let { " • CER: ${String.format(Locale.US, "%.1f%%", it.cer * 100)}" } ?: "") +
                                                (record.metrics?.let { " • WER: ${String.format(Locale.US, "%.1f%%", it.wer * 100)}" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onNavigateToResult(record.id) }) {
                                    Text("View")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableHeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.width(width)
    )
}

@Composable
private fun TableCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    isBold: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = if (isBold) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor
        ),
        modifier = Modifier.width(width)
    )
}
