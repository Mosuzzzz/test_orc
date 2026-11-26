package com.example.thaiocrbenchmark.presentation.ui.result

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.thaiocrbenchmark.domain.model.BenchmarkRecord
import com.example.thaiocrbenchmark.domain.model.SlipItem
import com.example.thaiocrbenchmark.presentation.ui.components.MetricBadge
import com.example.thaiocrbenchmark.presentation.ui.components.MetricCard
import com.example.thaiocrbenchmark.presentation.ui.components.StatusBadge
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultDetailScreen(
    record: BenchmarkRecord,
    slip: SlipItem?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val gt = slip?.groundTruth
    val ext = record.ocrResult.extractedFields
    val metrics = record.metrics

    val formattedTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(record.timestamp))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("OCR Benchmark Result") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Raw OCR Output", record.ocrResult.rawText))
                        Toast.makeText(context, "Copied raw OCR text to clipboard", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy Raw OCR")
                    }
                }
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
            // Header Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(90.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                        ) {
                            slip?.let {
                                AsyncImage(
                                    model = it.uriString,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = record.slipFileName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Engine: ${record.engineType.displayName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Executed: $formattedTime",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            MetricBadge(
                                text = if (record.ocrResult.isSuccess) "SUCCESS" else "FAILED",
                                containerColor = if (record.ocrResult.isSuccess) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                                contentColor = if (record.ocrResult.isSuccess) Color(0xFF15803D) else Color(0xFFB91C1C)
                            )
                        }
                    }
                }
            }

            // Key Metrics KPI Grid
            item {
                Text(
                    text = "Performance & Accuracy Measurements",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard(
                            label = "Processing Time",
                            value = "${record.ocrResult.processingTimeMs}",
                            unit = "ms",
                            icon = Icons.Default.Timer,
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            label = "Peak Memory",
                            value = record.ocrResult.peakMemoryKb?.let { "${it / 1024}" } ?: "N/A",
                            unit = if (record.ocrResult.peakMemoryKb != null) "MB" else "",
                            icon = Icons.Default.Memory,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Show detection / recognition breakdown if available (PaddleOCR)
                    if (record.ocrResult.detectionTimeMs != null || record.ocrResult.recognitionTimeMs != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard(
                                label = "Detection Time",
                                value = record.ocrResult.detectionTimeMs?.toString() ?: "N/A",
                                unit = if (record.ocrResult.detectionTimeMs != null) "ms" else "",
                                icon = Icons.Default.Search,
                                color = Color(0xFF7C3AED),
                                modifier = Modifier.weight(1f)
                            )
                            MetricCard(
                                label = "Recognition Time",
                                value = record.ocrResult.recognitionTimeMs?.toString() ?: "N/A",
                                unit = if (record.ocrResult.recognitionTimeMs != null) "ms" else "",
                                icon = Icons.Default.TextFields,
                                color = Color(0xFF0891B2),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard(
                            label = "OCR Confidence",
                            value = record.ocrResult.confidence?.let { String.format(Locale.US, "%.1f%%", it * 100) } ?: "N/A",
                            icon = Icons.Default.Verified,
                            color = Color(0xFF0284C7),
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            label = "Character Error (CER)",
                            value = metrics?.let { String.format(Locale.US, "%.2f%%", it.cer * 100) } ?: "N/A",
                            icon = Icons.Default.Spellcheck,
                            color = if ((metrics?.cer ?: 1f) < 0.1f) Color(0xFF16A34A) else Color(0xFFDC2626),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard(
                            label = "Word Error (WER)",
                            value = metrics?.let { String.format(Locale.US, "%.2f%%", it.wer * 100) } ?: "N/A",
                            icon = Icons.Default.Translate,
                            color = if ((metrics?.wer ?: 1f) < 0.2f) Color(0xFF16A34A) else Color(0xFFDC2626),
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            label = "Recipient Similarity",
                            value = metrics?.let { String.format(Locale.US, "%.1f%%", it.recipientSimilarity * 100) } ?: "N/A",
                            icon = Icons.Default.Person,
                            color = if ((metrics?.recipientSimilarity ?: 0f) > 0.8f) Color(0xFF16A34A) else Color(0xFFDC2626),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Field Accuracy Verification Matrix
            item {
                Text(
                    text = "Transaction Field Extraction Verification",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FieldComparisonRow(
                            fieldName = "Amount (จำนวนเงิน)",
                            extracted = ext.amount?.let { "${String.format(Locale.US, "%.2f", it)} ฿" } ?: "Not detected",
                            groundTruth = gt?.let { "${String.format(Locale.US, "%.2f", it.amount)} ฿" } ?: "N/A",
                            isMatch = metrics?.amountAccuracy
                        )
                        HorizontalDivider()

                        FieldComparisonRow(
                            fieldName = "Date (วันที่)",
                            extracted = ext.date ?: "Not detected",
                            groundTruth = gt?.date ?: "N/A",
                            isMatch = metrics?.dateAccuracy
                        )
                        HorizontalDivider()

                        FieldComparisonRow(
                            fieldName = "Time (เวลา)",
                            extracted = ext.time ?: "Not detected",
                            groundTruth = gt?.time ?: "N/A",
                            isMatch = metrics?.timeAccuracy
                        )
                        HorizontalDivider()

                        FieldComparisonRow(
                            fieldName = "Recipient (ผู้รับโอน)",
                            extracted = ext.recipientName ?: "Not detected",
                            groundTruth = gt?.recipientName ?: "N/A",
                            isMatch = metrics?.recipientAccuracy
                        )
                        HorizontalDivider()

                        FieldComparisonRow(
                            fieldName = "Transaction Ref No.",
                            extracted = ext.transactionId ?: "Not detected",
                            groundTruth = gt?.transactionId ?: "N/A",
                            isMatch = if (ext.transactionId != null && gt?.transactionId != null) ext.transactionId == gt.transactionId else null
                        )
                    }
                }
            }

            // Raw OCR Output
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Raw OCR Output",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${record.ocrResult.rawText.length} chars",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SelectionContainer {
                        Text(
                            text = if (record.ocrResult.rawText.isNotBlank()) record.ocrResult.rawText else "[Empty text / Recognition failed]",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Ground Truth Raw Text (if available)
            gt?.let {
                item {
                    Text(
                        text = "Verified Ground Truth Reference",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer {
                            Text(
                                text = it.rawText,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldComparisonRow(
    fieldName: String,
    extracted: String,
    groundTruth: String,
    isMatch: Boolean?
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = fieldName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            isMatch?.let {
                StatusBadge(isMatch = it)
            } ?: run {
                MetricBadge(text = "UNVERIFIED")
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "OCR Output:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = extracted, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Ground Truth:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = groundTruth, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
            }
        }
    }
}
