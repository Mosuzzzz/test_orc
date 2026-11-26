package com.example.thaiocrbenchmark.presentation.ui.testing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.thaiocrbenchmark.domain.engine.OcrEngine
import com.example.thaiocrbenchmark.domain.model.OcrEngineType
import com.example.thaiocrbenchmark.domain.model.SlipItem
import com.example.thaiocrbenchmark.presentation.ui.components.MetricBadge
import com.example.thaiocrbenchmark.presentation.viewmodel.BenchmarkUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestingScreen(
    uiState: BenchmarkUiState,
    engines: List<OcrEngine>,
    onSelectEngine: (OcrEngineType) -> Unit,
    onSelectSlip: (String) -> Unit,
    onRunSingleSlip: (SlipItem, OcrEngineType) -> Unit,
    onRunAllSlips: (OcrEngineType) -> Unit,
    onNavigateToResult: (String) -> Unit
) {
    val selectedSlip = uiState.slips.firstOrNull { it.id == uiState.selectedSlipId }
        ?: uiState.slips.firstOrNull()
    val selectedEngine = engines.firstOrNull { it.type == uiState.selectedEngineType }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("OCR Testing & Benchmark Runner") }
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
            // Engine Selector Section
            item {
                Text(
                    text = "1. Select OCR Engine",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    engines.forEach { engine ->
                        val isSelected = engine.type == uiState.selectedEngineType
                        EngineSelectCard(
                            engine = engine,
                            isSelected = isSelected,
                            onSelect = { onSelectEngine(engine.type) }
                        )
                    }
                }
            }

            // Image Selector Section
            item {
                Text(
                    text = "2. Select Slip Image to Test",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.slips.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                            Text("No images in dataset. Go to Dataset tab to load slips.")
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(uiState.slips, key = { it.id }) { slip ->
                            val isChosen = slip.id == selectedSlip?.id
                            SlipThumbnailPicker(
                                slip = slip,
                                isSelected = isChosen,
                                onClick = { onSelectSlip(slip.id) }
                            )
                        }
                    }
                }
            }

            // Selected Image Preview & Ground Truth Summary
            selectedSlip?.let { slip ->
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(90.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                            ) {
                                AsyncImage(
                                    model = slip.uriString,
                                    contentDescription = slip.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = slip.fileName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                slip.groundTruth?.let { gt ->
                                    Text(
                                        text = "${gt.bankName}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "Amount: ${String.format(Locale.US, "%.2f", gt.amount)} ฿",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${gt.date} ${gt.time}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } ?: run {
                                    Text(
                                        text = "No ground truth verified",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Execution Controls
            item {
                Text(
                    text = "3. Execute Benchmark Inference",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.isProcessing) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = uiState.statusMessage ?: "Benchmarking...",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (uiState.progressTotal > 1) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { uiState.progressCurrent.toFloat() / uiState.progressTotal.toFloat() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Processing ${uiState.progressCurrent} of ${uiState.progressTotal}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                selectedSlip?.let {
                                    onRunSingleSlip(it, uiState.selectedEngineType)
                                }
                            },
                            enabled = selectedSlip != null,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Run OCR on Selected Slip (${selectedSlip?.fileName ?: "None"})")
                        }

                        OutlinedButton(
                            onClick = {
                                onRunAllSlips(uiState.selectedEngineType)
                            },
                            enabled = uiState.slips.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.FastForward, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Run Benchmark Across Entire Dataset (${uiState.slips.size} Slips)")
                        }
                    }
                }
            }

            // View Last Result Card
            uiState.lastRunRecordId?.let { lastId ->
                item {
                    val lastRecord = uiState.records.firstOrNull { it.id == lastId }
                    if (lastRecord != null) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigateToResult(lastId) }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Latest Benchmark Result",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Icon(
                                        Icons.Default.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Engine: ${lastRecord.engineType.displayName} • Slip: ${lastRecord.slipFileName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "Time: ${lastRecord.ocrResult.processingTimeMs} ms" +
                                            (lastRecord.metrics?.let { " • CER: ${String.format(Locale.US, "%.1f%%", it.cer * 100)}" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = { onNavigateToResult(lastId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Open Detailed OCR Result & Evaluation")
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
private fun EngineSelectCard(
    engine: OcrEngine,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFFE2E8F0),
                shape = RoundedCornerShape(12.dp)
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = isSelected, onClick = onSelect)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = engine.type.displayName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "v${engine.type.version}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = engine.unavailableReason ?: "Offline on-device inference ready",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (engine.isAvailable) MaterialTheme.colorScheme.onSurfaceVariant else Color(0xFFB45309)
                )
            }
            MetricBadge(
                text = if (engine.isAvailable) "READY" else "STANDALONE",
                containerColor = if (engine.isAvailable) Color(0xFFDCFCE7) else Color(0xFFFEF3C7),
                contentColor = if (engine.isAvailable) Color(0xFF15803D) else Color(0xFFB45309)
            )
        }
    }
}

@Composable
private fun SlipThumbnailPicker(
    slip: SlipItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(100.dp)
            .height(130.dp)
            .clickable(onClick = onClick)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFFCBD5E1),
                shape = RoundedCornerShape(12.dp)
            ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
            ) {
                AsyncImage(
                    model = slip.uriString,
                    contentDescription = slip.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = slip.fileName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1
                )
            }
        }
    }
}
