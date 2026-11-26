package com.example.thaiocrbenchmark.presentation.ui.dataset

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.thaiocrbenchmark.domain.model.SlipItem
import com.example.thaiocrbenchmark.presentation.ui.components.MetricBadge
import com.example.thaiocrbenchmark.presentation.viewmodel.BenchmarkUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatasetScreen(
    uiState: BenchmarkUiState,
    onImportGallery: (List<Uri>) -> Unit,
    onLoadBundledDataset: () -> Unit,
    onDeleteSlip: (String) -> Unit
) {
    var selectedSlipForDetail by remember { mutableStateOf<SlipItem?>(null) }

    // Multi-image gallery picker
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportGallery(uris)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Image Dataset & Ground Truth") },
                actions = {
                    IconButton(onClick = onLoadBundledDataset) {
                        Icon(Icons.Default.Download, contentDescription = "Load Benchmark Dataset")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { galleryLauncher.launch("image/*") },
                icon = { Icon(Icons.Default.AddPhotoAlternate, contentDescription = null) },
                text = { Text("Add Slips from Gallery") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Action banner
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Benchmark Dataset (${uiState.slips.size} Slips)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Verified transfer slips with ground-truth transaction fields",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onLoadBundledDataset,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Reset / Load 3 Slips")
                    }
                }
            }

            if (uiState.slips.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No slip images in dataset",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = onLoadBundledDataset) {
                            Text("Load Bundled Benchmark Dataset")
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 80.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.slips, key = { it.id }) { slip ->
                        SlipGridCard(
                            slip = slip,
                            onClick = { selectedSlipForDetail = slip },
                            onDelete = { onDeleteSlip(slip.id) }
                        )
                    }
                }
            }
        }
    }

    // Detail dialog
    selectedSlipForDetail?.let { slip ->
        GroundTruthDetailDialog(
            slip = slip,
            onDismiss = { selectedSlipForDetail = null },
            onDelete = {
                onDeleteSlip(slip.id)
                selectedSlipForDetail = null
            }
        )
    }
}

@Composable
private fun SlipGridCard(
    slip: SlipItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(Color(0xFFE2E8F0))
            ) {
                AsyncImage(
                    model = slip.uriString,
                    contentDescription = slip.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // GT Badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    if (slip.groundTruth != null) {
                        MetricBadge(
                            text = "GT Verified",
                            containerColor = Color(0xFFDCFCE7),
                            contentColor = Color(0xFF15803D)
                        )
                    } else {
                        MetricBadge(
                            text = "No GT",
                            containerColor = Color(0xFFFEF3C7),
                            contentColor = Color(0xFFB45309)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = slip.fileName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                slip.groundTruth?.let { gt ->
                    Text(
                        text = "${gt.bankName} • ${String.format(Locale.US, "%.2f", gt.amount)} ฿",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                } ?: run {
                    Text(
                        text = "Tap to view / set GT",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun GroundTruthDetailDialog(
    slip: SlipItem,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Slip Details & Ground Truth")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    AsyncImage(
                        model = slip.uriString,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                slip.groundTruth?.let { gt ->
                    Text("Bank: ${gt.bankName}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text("Amount: ${String.format(Locale.US, "%.2f", gt.amount)} THB", style = MaterialTheme.typography.bodyMedium)
                    Text("Date: ${gt.date}", style = MaterialTheme.typography.bodyMedium)
                    Text("Time: ${gt.time}", style = MaterialTheme.typography.bodyMedium)
                    Text("Sender: ${gt.senderName}", style = MaterialTheme.typography.bodyMedium)
                    Text("Recipient: ${gt.recipientName}", style = MaterialTheme.typography.bodyMedium)
                    Text("Ref No: ${gt.transactionId}", style = MaterialTheme.typography.bodyMedium)

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Ground Truth Text:", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Text(
                            text = gt.rawText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                } ?: run {
                    Text("No ground truth record attached to this slip.")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDelete,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Delete")
            }
        }
    )
}
