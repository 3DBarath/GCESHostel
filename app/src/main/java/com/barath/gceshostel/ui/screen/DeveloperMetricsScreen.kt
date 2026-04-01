package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperMetricsScreen(
    onNavigateBack: () -> Unit,
    viewModel: DeveloperConsoleViewModel = hiltViewModel()
) {
    val serverHealthMap by viewModel.serverHealthMap.collectAsState()
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("System Analytics", fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Summary Card
            LatencySummaryCard(serverHealthMap)

            // Detailed Node Metrics
            Text("Node Latencies", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)

            serverHealthMap.forEach { (url, status) ->
                MetricNodeItem(url, status)
            }
            
            // Build Info
            BuildInfoCard()
        }
    }
}

@Composable
private fun LatencySummaryCard(healthMap: Map<String, ServerHealthStatus>) {
    val latencies = healthMap.values.filterIsInstance<ServerHealthStatus.Up>().map { it.latencyMs }
    val avgLatency = if (latencies.isNotEmpty()) latencies.average().toInt() else 0
    val bestLatency = if (latencies.isNotEmpty()) latencies.minOrNull() ?: 0 else 0

    ElevatedCard(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(20.dp))
            Column {
                Text("NETWORK AVG", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                Text("${avgLatency}ms", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                Text("Best: ${bestLatency}ms", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
private fun MetricNodeItem(url: String, status: ServerHealthStatus) {
    val latency = (status as? ServerHealthStatus.Up)?.latencyMs ?: -1L
    val color = when {
        latency < 0 -> MaterialTheme.colorScheme.outline
        latency < 200 -> Color(0xFF4CAF50)
        latency < 500 -> Color(0xFFFFC107)
        else -> MaterialTheme.colorScheme.error
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(url.substringAfter("https://").substringBefore("/"), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Latency Bar
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp))
                ) {
                    if (latency > 0) {
                        val progress = (latency.toFloat() / 1000f).coerceIn(0.1f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .background(color, RoundedCornerShape(4.dp))
                        )
                    }
                }
                
                Spacer(Modifier.width(16.dp))
                
                Text(
                    if (latency > 0) "${latency}ms" else "N/A",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            }
        }
    }
}

@Composable
private fun BuildInfoCard() {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Environment Debug Info", fontWeight = FontWeight.Bold)
                Text("Target SDK: 35 | Model: ${android.os.Build.MODEL}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
