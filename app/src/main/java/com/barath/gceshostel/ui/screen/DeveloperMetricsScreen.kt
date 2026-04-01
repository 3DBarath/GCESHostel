package com.barath.gceshostel.ui.screen

import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleUiState
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DeveloperMetricsScreen(
    onNavigateBack: () -> Unit,
    viewModel: DeveloperConsoleViewModel = hiltViewModel()
) {
    val serverHealthMap by viewModel.serverHealthMap.collectAsState()
    val isChecking by viewModel.isCheckingHealth.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { 3 })
    
    val tabs = listOf(
        "Telemetry" to Icons.Default.Analytics,
        "Operations" to Icons.Default.SettingsSuggest,
        "System" to Icons.Default.Dns
    )

    LaunchedEffect(Unit) {
        if (serverHealthMap.isEmpty()) {
            viewModel.checkAllServers()
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("System Analytics", fontWeight = FontWeight.Black) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.checkAllServers() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                    }
                )
                
                TabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                ) {
                    tabs.forEachIndexed { index, (title, icon) ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            text = { Text(title, style = MaterialTheme.typography.labelLarge) },
                            icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) }
                        )
                    }
                }

                if (isChecking || uiState is DeveloperConsoleUiState.Loading) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
            // Status Snackbar-like Alert for results
            AnimatedVisibility(
                visible = uiState !is DeveloperConsoleUiState.Idle && uiState !is DeveloperConsoleUiState.Loading,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                StatusToast(uiState) { viewModel.resetState() }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.Top
            ) { page ->
                when (page) {
                    0 -> TelemetryTab(serverHealthMap, isChecking)
                    1 -> OperationsTab(viewModel)
                    2 -> SystemTab()
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TelemetryTab(healthMap: Map<String, ServerHealthStatus>, isChecking: Boolean) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LatencySummaryCard(healthMap)
        }

        stickyHeader {
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
                Text(
                    "Network Nodes",
                    modifier = Modifier.padding(vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        if (healthMap.isEmpty() && !isChecking) {
            item {
                EmptyTelemetryView()
            }
        }

        items(healthMap.toList()) { (url, status) ->
            MetricNodeItem(url, status)
        }
    }
}

@Composable
private fun OperationsTab(viewModel: DeveloperConsoleViewModel) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OperationCard(
            title = "Database Snapshot",
            description = "Triggers an immediate snapshot of the current system state for auditing and backups.",
            icon = Icons.Default.CameraAlt,
            color = Color(0xFF673AB7),
            onAction = { viewModel.triggerSnapshot() }
        )

        Text(
            "Push Reminders",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ReminderButton(
                index = 1,
                label = "Eve Ping",
                modifier = Modifier.weight(1f),
                onClick = { viewModel.triggerReminder(1) }
            )
            ReminderButton(
                index = 2,
                label = "Unverified",
                modifier = Modifier.weight(1f),
                onClick = { viewModel.triggerReminder(2) }
            )
            ReminderButton(
                index = 3,
                label = "Final",
                modifier = Modifier.weight(1f),
                onClick = { viewModel.triggerReminder(3) }
            )
        }
        
        Spacer(Modifier.height(24.dp))
        
        Text(
             "Technical Warning",
             style = MaterialTheme.typography.labelSmall,
             color = MaterialTheme.colorScheme.error,
             fontWeight = FontWeight.Bold
        )
        Text(
            "These operations execute directly on the production environment. Ensure you have verified the current system load before triggering mass notifications.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SystemTab() {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BuildInfoCard()
        
        OutlinedCard(shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(16.dp).fillMaxWidth()) {
                Text("App Metadata", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                MetadataRow("OS Version", android.os.Build.VERSION.RELEASE)
                MetadataRow("API Level", android.os.Build.VERSION.SDK_INT.toString())
                MetadataRow("Manufacturer", android.os.Build.MANUFACTURER)
                MetadataRow("Hardware", android.os.Build.HARDWARE)
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatusToast(state: DeveloperConsoleUiState, onDismiss: () -> Unit) {
    val (color, msg) = when (state) {
        is DeveloperConsoleUiState.Success -> MaterialTheme.colorScheme.primary to state.message
        is DeveloperConsoleUiState.Error -> MaterialTheme.colorScheme.error to state.message
        else -> MaterialTheme.colorScheme.secondary to ""
    }

    Surface(
        color = color.copy(alpha = 0.1f),
        modifier = Modifier.fillMaxWidth(),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (state is DeveloperConsoleUiState.Success) Icons.Default.CheckCircle else Icons.Default.Error,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(msg, style = MaterialTheme.typography.bodySmall, color = color, modifier = Modifier.weight(1f))
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = color, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ReminderButton(index: Int, label: String, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(8.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("#$index", style = MaterialTheme.typography.labelSmall)
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OperationCard(title: String, description: String, icon: ImageVector, color: Color, onAction: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.05f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.1f))
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).background(color.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onAction) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Trigger", tint = color)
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
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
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
                    "NETWORK AVERAGE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                )
                Text(
                    "${avgLatency}ms",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    "Best Node: ${bestLatency}ms",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun MetricNodeItem(url: String, status: ServerHealthStatus) {
    val upStatus = status as? ServerHealthStatus.Up
    val latency = upStatus?.latencyMs ?: -1L
    val version = upStatus?.version ?: "..."
    
    val color = when {
        latency < 0 -> MaterialTheme.colorScheme.outline
        latency < 200 -> Color(0xFF4CAF50)
        latency < 500 -> Color(0xFFFFC107)
        else -> MaterialTheme.colorScheme.error
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        url.substringAfter("https://").substringBefore("/").uppercase(),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(Modifier.width(12.dp))
                    if (latency > 0) {
                        Surface(
                            color = color.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                version,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Progress Bar
                Box(
                    modifier = Modifier.fillMaxWidth(0.9f).height(6.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape)
                ) {
                    if (latency > 0) {
                        val progress = (latency.toFloat() / 1000f).coerceIn(0.1f, 1f)
                        Box(modifier = Modifier.fillMaxWidth(progress).fillMaxHeight().background(color, CircleShape))
                    }
                }
            }

            Text(
                if (latency > 0) "${latency}ms" else if (status is ServerHealthStatus.Checking) "..." else "DOWN",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = color
            )
        }
    }
}

@Composable
private fun BuildInfoCard() {
    OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Environment Info", fontWeight = FontWeight.Bold)
                Text("Target SDK: 35 | Build Type: Debug", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun EmptyTelemetryView() {
    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(16.dp))
            Text("No telemetry data yet", color = MaterialTheme.colorScheme.outline)
        }
    }
}
