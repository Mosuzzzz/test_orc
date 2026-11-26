package com.example.thaiocrbenchmark.presentation.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.thaiocrbenchmark.domain.model.BenchmarkRecord
import com.example.thaiocrbenchmark.presentation.ui.components.MetricBadge
import com.example.thaiocrbenchmark.presentation.ui.components.MetricCard
import com.example.thaiocrbenchmark.presentation.viewmodel.BenchmarkUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: BenchmarkUiState,
    onNavigateToTesting: () -> Unit,
    onNavigateToDataset: () -> Unit,
    onNavigateToComparison: () -> Unit,
    onNavigateToExport: () -> Unit,
    onNavigateToResult: (String) -> Unit
) {
    val records = uiState.records
    val successfulRecords = records.filter { it.ocrResult.isSuccess && it.metrics != null }

    val avgCer = if (successfulRecords.isNotEmpty()) {
        successfulRecords.map { it.metrics!!.cer }.average().toFloat() * 100
    } else 0f

    val avgWer = if (successfulRecords.isNotEmpty()) {
        successfulRecords.map { it.metrics!!.wer }.average().toFloat() * 100
    } else 0f

    val avgTime = if (successfulRecords.isNotEmpty()) {
        successfulRecords.map { it.ocrResult.processingTimeMs }.average().toLong()
    } else 0L

    val amountAcc = if (successfulRecords.isNotEmpty()) {
        (successfulRecords.count { it.metrics!!.amountAccuracy }.toFloat() / successfulRecords.size * 100)
    } else 0f

    val dateAcc = if (successfulRecords.isNotEmpty()) {
        (successfulRecords.count { it.metrics!!.dateAccuracy }.toFloat() / successfulRecords.size * 100)
    } else 0f

    val timeAcc = if (successfulRecords.isNotEmpty()) {
        (successfulRecords.count { it.metrics!!.timeAccuracy }.toFloat() / successfulRecords.size * 100)
    } else 0f

    val recipientAcc = if (successfulRecords.isNotEmpty()) {
        (successfulRecords.count { it.metrics!!.recipientAccuracy }.toFloat() / successfulRecords.size * 100)
    } else 0f

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // Header
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Thai Bank Slip OCR Benchmark",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Offline On-Device Performance & Accuracy Evaluation for Transfer Slips",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Summary Metric Cards Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard(
                        label = "Total Runs",
                        value = "${records.size}",
                        icon = Icons.Default.Assessment,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "Dataset Slips",
                        value = "${uiState.slips.size}",
                        icon = Icons.Default.PhotoLibrary,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard(
                        label = "Avg CER",
                        value = String.format(Locale.US, "%.1f", avgCer),
                        unit = "%",
                        icon = Icons.Default.Spellcheck,
                        color = if (avgCer < 10f) Color(0xFF16A34A) else Color(0xFFDC2626),
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "Avg WER",
                        value = String.format(Locale.US, "%.1f", avgWer),
                        unit = "%",
                        icon = Icons.Default.Translate,
                        color = if (avgWer < 20f) Color(0xFF16A34A) else Color(0xFFDC2626),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard(
                        label = "Avg Speed",
                        value = "$avgTime",
                        unit = "ms",
                        icon = Icons.Default.Speed,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "Amount Acc.",
                        value = String.format(Locale.US, "%.0f", amountAcc),
                        unit = "%",
                        icon = Icons.Default.Payments,
                        color = Color(0xFF0284C7),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Field Extraction Accuracies
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Field Extraction Accuracy Breakdown",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    FieldAccuracyRow(label = "Amount (จำนวนเงิน)", percent = amountAcc)
                    Spacer(modifier = Modifier.height(8.dp))
                    FieldAccuracyRow(label = "Date (วันที่ทำรายการ)", percent = dateAcc)
                    Spacer(modifier = Modifier.height(8.dp))
                    FieldAccuracyRow(label = "Time (เวลาทำรายการ)", percent = timeAcc)
                    Spacer(modifier = Modifier.height(8.dp))
                    FieldAccuracyRow(label = "Recipient (ชื่อผู้รับโอน)", percent = recipientAcc)
                }
            }
        }

        // OCR Engines Infrastructure
        item {
            Text(
                text = "OCR Engines Status",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EngineStatusItem(
                    name = "Google ML Kit (On-Device)",
                    provider = "Google Vision On-Device",
                    isReady = true,
                    statusText = "Ready for offline local inference"
                )
                EngineStatusItem(
                    name = "Tesseract 5 (Original)",
                    provider = "Tesseract4Android (tha+eng)",
                    isReady = true,
                    statusText = "Ready for offline local inference (tessdata_best)"
                )
                EngineStatusItem(
                    name = "Tesseract 5 (Preprocessed)",
                    provider = "Tesseract4Android + Preprocess",
                    isReady = true,
                    statusText = "Ready with Grayscale, Contrast, Denoise, Otsu"
                )
                EngineStatusItem(
                    name = "Local ONNX / MobileNet OCR",
                    provider = "ONNX Runtime Mobile",
                    isReady = false,
                    statusText = "Common interface ready (Awaiting model weights)"
                )
            }
        }

        // Quick Navigation Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onNavigateToTesting,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Run OCR")
                }
                OutlinedButton(
                    onClick = onNavigateToDataset,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Dataset")
                }
            }
        }

        // Recent Benchmark Runs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Benchmark Runs",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                if (records.isNotEmpty()) {
                    TextButton(onClick = onNavigateToComparison) {
                        Text("Compare All")
                    }
                }
            }
        }

        if (records.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No benchmarks run yet. Go to 'OCR Testing' to run the benchmark.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(records.take(5)) { record ->
                BenchmarkRecordCard(record = record, onClick = { onNavigateToResult(record.id) })
            }
        }
    }
}

@Composable
private fun FieldAccuracyRow(label: String, percent: Float) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = Modifier
                .width(100.dp)
                .height(8.dp),
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = String.format(Locale.US, "%.0f%%", percent),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.width(42.dp)
        )
    }
}

@Composable
private fun EngineStatusItem(
    name: String,
    provider: String,
    isReady: Boolean,
    statusText: String
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isReady) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (isReady) Color(0xFF16A34A) else Color(0xFF94A3B8),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(text = "$provider • $statusText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            MetricBadge(
                text = if (isReady) "READY" else "PENDING",
                containerColor = if (isReady) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                contentColor = if (isReady) Color(0xFF15803D) else Color(0xFF64748B)
            )
        }
    }
}

@Composable
fun BenchmarkRecordCard(record: BenchmarkRecord, onClick: () -> Unit) {
    val dateFormat = SimpleDateFormat("HH:mm:ss dd/MM", Locale.getDefault())
    val formattedTime = dateFormat.format(Date(record.timestamp))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = record.slipFileName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    MetricBadge(text = record.engineType.displayName)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$formattedTime • ${record.ocrResult.processingTimeMs} ms" +
                            (record.ocrResult.peakMemoryKb?.let { " • ${it / 1024} MB" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            record.metrics?.let { m ->
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "CER: " + String.format(Locale.US, "%.1f%%", m.cer * 100),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (m.cer < 0.05f) Color(0xFF16A34A) else Color(0xFFDC2626)
                        )
                    )
                    Text(
                        text = "WER: " + String.format(Locale.US, "%.1f%%", m.wer * 100),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } ?: run {
                MetricBadge(
                    text = if (record.ocrResult.isSuccess) "No GT" else "ERROR",
                    containerColor = Color(0xFFFEE2E2),
                    contentColor = Color(0xFFB91C1C)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
