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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.EndpointMetricSummary
import com.barath.common.dto.MetricSummary
import com.barath.common.dto.MonitorResponse
import com.barath.common.dto.SystemStatusResponse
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
    val serverHealthMap by viewModel.serverHealthMap.collectAsStateWithLifecycle()
    val isChecking by viewModel.isCheckingHealth.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val monitorResponse by viewModel.monitorResponse.collectAsStateWithLifecycle()
    val isLoadingMetrics by viewModel.isLoadingMetrics.collectAsStateWithLifecycle()
    val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()
    
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { 3 })
    
    val tabs = listOf(
        "Telemetry" to Icons.Default.Analytics,
        "Endpoints" to Icons.Default.Dns,
        "Operations" to Icons.Default.SettingsSuggest
    )

    LaunchedEffect(Unit) {
        if (serverHealthMap.isEmpty()) {
            viewModel.checkAllServers()
        }
        viewModel.fetchMonitorMetrics()
        viewModel.fetchSystemStatus()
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
                        IconButton(onClick = {
                            when (pagerState.currentPage) {
                                0 -> viewModel.checkAllServers()
                                1 -> viewModel.fetchMonitorMetrics()
                            }
                        }) {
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

                if (isChecking || uiState is DeveloperConsoleUiState.Loading || isLoadingMetrics) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding)) {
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
                    0 -> TelemetryTab(
                        healthMap = serverHealthMap,
                        isChecking = isChecking,
                        systemStatus = systemStatus
                    )
                    1 -> EndpointsTab(
                        monitorResponse = monitorResponse,
                        isLoading = isLoadingMetrics,
                        onRefresh = { viewModel.fetchMonitorMetrics() }
                    )
                    2 -> OperationsTab(viewModel, systemStatus)
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// TAB 1: TELEMETRY (Enhanced with System Status)
// ═══════════════════════════════════════════════════════════════

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TelemetryTab(
    healthMap: Map<String, ServerHealthStatus>,
    isChecking: Boolean,
    systemStatus: SystemStatusResponse?
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LatencySummaryCard(healthMap)
        }

        // System Status Card
        if (systemStatus != null) {
            item {
                SystemStatusCard(systemStatus)
            }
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

        items(healthMap.toList(), key = { it.first }) { (url, status) ->
            MetricNodeItem(url, status)
        }
    }
}

@Composable
private fun SystemStatusCard(status: SystemStatusResponse) {
    val isLocked = status.isAppLocked
    val color = if (isLocked) MaterialTheme.colorScheme.error else Color(0xFF4CAF50)
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.05f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).background(color.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "System is ${if (isLocked) "LOCKED" else "ACTIVE"}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = color
                )
                if (isLocked && status.lockMessage != null) {
                    Text(
                        status.lockMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// TAB 2: ENDPOINT METRICS (NEW)
// ═══════════════════════════════════════════════════════════════

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EndpointsTab(
    monitorResponse: MonitorResponse?,
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    if (isLoading && monitorResponse == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("Loading metrics...", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    if (monitorResponse == null) {
        Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.MonitorHeart, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(16.dp))
                Text("No metrics data available", color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Refresh")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MetricsSummaryCard(monitorResponse.summary, monitorResponse.serverTime)
        }

        val endpoints = monitorResponse.endpoints
        if (endpoints.isNotEmpty()) {
            stickyHeader {
                Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Endpoints (${endpoints.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        }
                    }
                }
            }

            items(endpoints, key = { it.endpoint }) { metric ->
                EndpointMetricItem(metric)
            }
        } else {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text("No endpoint metrics recorded yet", color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
private fun MetricsSummaryCard(summary: MetricSummary?, serverTime: String) {
    ElevatedCard(
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.MonitorHeart,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "ENDPOINT METRICS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                    )
                    if (serverTime.isNotEmpty()) {
                        Text(
                            serverTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            if (summary != null) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MetricStat("Endpoints", summary.totalEndpoints.toString(), Color(0xFF5C6BC0))
                    MetricStat("Total Calls", formatCount(summary.totalCalls), Color(0xFF26A69A))
                    MetricStat("Avg Time", "${summary.overallAvgTimeMillis.toInt()}ms", Color(0xFFFF7043))
                    MetricStat("Errors", summary.totalErrors.toString(), 
                        if (summary.totalErrors > 0) MaterialTheme.colorScheme.error else Color(0xFF66BB6A))
                }
            }
        }
    }
}

@Composable
private fun MetricStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = color
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f)
        )
    }
}

@Composable
private fun EndpointMetricItem(metric: EndpointMetricSummary) {
    val errorRate = if (metric.invocationCount > 0) {
        (metric.errorCount.toFloat() / metric.invocationCount.toFloat()) * 100f
    } else 0f
    
    val healthColor = when {
        errorRate > 20f || metric.avgTimeMillis > 2000 -> MaterialTheme.colorScheme.error
        errorRate > 5f || metric.avgTimeMillis > 1000 -> Color(0xFFFFC107)
        else -> Color(0xFF4CAF50)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Endpoint name
                Column(Modifier.weight(1f)) {
                    Text(
                        metric.endpoint.substringAfterLast("."),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        metric.endpoint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                
                // Error rate badge
                if (errorRate > 0f) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = healthColor.copy(alpha = 0.15f)
                    ) {
                        Text(
                            "${"%.1f".format(errorRate)}% err",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = healthColor
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Metric rows
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        formatCount(metric.invocationCount),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Calls", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${metric.avgTimeMillis.toInt()}ms",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = if (metric.avgTimeMillis > 1000) Color(0xFFFF7043) else Color(0xFF66BB6A)
                    )
                    Text("Avg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${metric.maxTimeMillis.toInt()}ms",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color(0xFFFF7043)
                    )
                    Text("Max", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        metric.errorCount.toString(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = if (metric.errorCount > 0) MaterialTheme.colorScheme.error else Color(0xFF66BB6A)
                    )
                    Text("Errors", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Invocation bar
            if (metric.invocationCount > 0) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, CircleShape)
                ) {
                    val cap = 1000f
                    val width = (metric.invocationCount.toFloat() / cap).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier.fillMaxWidth(width).fillMaxHeight()
                            .background(healthColor, CircleShape)
                    )
                }
            }
        }
    }
}

private fun formatCount(count: Long): String {
    return when {
        count >= 1_000_000 -> "${"%.1f".format(count / 1_000_000.0)}M"
        count >= 1_000 -> "${"%.1f".format(count / 1_000.0)}K"
        else -> count.toString()
    }
}

// ═══════════════════════════════════════════════════════════════
// TAB 3: OPERATIONS (Enhanced)
// ═══════════════════════════════════════════════════════════════

@Composable
private fun OperationsTab(
    viewModel: DeveloperConsoleViewModel,
    systemStatus: SystemStatusResponse?
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // -- Database Operations Section --
        Text(
            "Database Operations",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OperationCard(
            title = "Database Snapshot",
            description = "Triggers an immediate snapshot of the current system state for auditing and backups.",
            icon = Icons.Default.CameraAlt,
            color = Color(0xFF673AB7),
            onAction = { viewModel.triggerSnapshot() }
        )

        OperationCard(
            title = "Reset Metrics",
            description = "Clears all accumulated endpoint performance metrics from the monitoring system.",
            icon = Icons.Default.DeleteSweep,
            color = Color(0xFFE91E63),
            onAction = { viewModel.resetMonitorMetrics() }
        )

        // -- System Control Section --
        Text(
            "System Control",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )

        // System Lock/Unlock Card
        SystemLockCard(
            isLocked = systemStatus?.isAppLocked == true,
            lockMessage = systemStatus?.lockMessage,
            onToggleLock = { locked -> viewModel.updateSystemLock(locked, if (locked) "System is under maintenance. Please try again later." else null) },
            onRefreshStatus = { viewModel.fetchSystemStatus() }
        )

        OperationCard(
            title = "Refresh Endpoint Metrics",
            description = "Fetch the latest endpoint performance data from the monitoring server.",
            icon = Icons.Default.Refresh,
            color = Color(0xFF2196F3),
            onAction = { viewModel.fetchMonitorMetrics() }
        )

        // -- Push Notifications Section --
        Text(
            "Push Reminders",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        Spacer(Modifier.height(16.dp))

        // -- Warning --
        Text(
            "Technical Warning",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold
        )
        Text(
            "These operations execute directly on the production environment. Ensure you have verified the current system load before triggering mass notifications or system-wide changes.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SystemLockCard(
    isLocked: Boolean,
    lockMessage: String?,
    onToggleLock: (Boolean) -> Unit,
    onRefreshStatus: () -> Unit
) {
    val color = if (isLocked) MaterialTheme.colorScheme.error else Color(0xFF4CAF50)
    val icon = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen
    val statusText = if (isLocked) "System is LOCKED" else "System is ACTIVE"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.05f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.15f))
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).background(color.copy(alpha = 0.1f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("System Lock", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        statusText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                    if (isLocked && lockMessage != null) {
                        Text(
                            lockMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onRefreshStatus) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh status", modifier = Modifier.size(20.dp))
                }
            }
            
            Spacer(Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isLocked) {
                    Button(
                        onClick = { onToggleLock(false) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Unlock System", maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = { onToggleLock(true) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lock System", maxLines = 1)
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// SHARED COMPONENTS
// ═══════════════════════════════════════════════════════════════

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
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    url.substringAfter("https://").substringBefore("/").uppercase(),
                    fontWeight = FontWeight.Black,
                    fontSize = 13.sp,
                    letterSpacing = 0.5.sp,
                    color = if (latency > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                
                Text(
                    if (latency > 0) "${latency}ms" else if (status is ServerHealthStatus.Checking) "..." else "DOWN",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = color
                )
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape)
            ) {
                if (latency > 0) {
                    val progress = (latency.toFloat() / 1000f).coerceIn(0.1f, 1f)
                    Box(modifier = Modifier.fillMaxWidth(progress).fillMaxHeight().background(color, CircleShape))
                }
            }

            if (latency > 0) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                Spacer(Modifier.height(8.dp))
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Code,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Build Version: $version",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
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
