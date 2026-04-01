package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
    val isChecking by viewModel.isCheckingHealth.collectAsState()

    LaunchedEffect(Unit) {
        if (serverHealthMap.isEmpty()) {
            viewModel.checkAllServers()
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("System Analytics", fontWeight = FontWeight.Black) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
                if (isChecking) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            stickyHeader {
                // Background surface to prevent overlap transparency when scrolling
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        LatencySummaryCard(serverHealthMap)
                    }
                }
            }

            if (serverHealthMap.isEmpty() && !isChecking) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(48.dp), contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No telemetry data yet. Sync nodes to begin.",
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }

            item {
                Text(
                    "Node Latencies",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            items(serverHealthMap.toList()) { (url, status) ->
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    MetricNodeItem(url, status)
                }
            }

            item {
                Box(modifier = Modifier.padding(16.dp)) {
                    BuildInfoCard()
                }
            }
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
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Speed,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(20.dp))
            Column {
                Text(
                    "NETWORK AVG",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                )
                Text(
                    "${avgLatency}ms",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Best: ${bestLatency}ms",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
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
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    url.substringAfter("https://").substringBefore("/"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))

                // Slimmer Latency Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp))
                ) {
                    if (latency > 0) {
                        val progress = (latency.toFloat() / 1000f).coerceIn(0.1f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .background(color, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Text(
                if (latency > 0) "${latency}ms" else "DOWN",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = color
            )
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
