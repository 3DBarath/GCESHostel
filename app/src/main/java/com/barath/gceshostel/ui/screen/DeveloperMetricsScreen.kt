package com.barath.gceshostel.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.EndpointMetricSummary
import com.barath.common.dto.MetricSummary
import com.barath.common.dto.MonitorResponse
import com.barath.common.dto.SystemStatusResponse
import com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus
import com.barath.gceshostel.ui.components.HostelCircleIconButton
import com.barath.gceshostel.ui.components.HostelSubScreenScaffold
import com.barath.gceshostel.ui.components.SectionTitle
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleUiState
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleViewModel
import kotlinx.coroutines.launch

private val DEV_METRICS_TABS = listOf(
    "Telemetry" to Icons.Rounded.Analytics,
    "Endpoints" to Icons.Rounded.Dns,
    "Operations" to Icons.Rounded.SettingsSuggest
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DeveloperMetricsScreen(
    onNavigateBack: () -> Unit,
    viewModel: DeveloperConsoleViewModel = hiltViewModel()
) {
    val tokens = LocalHostelTokens.current
    val serverHealthMap by viewModel.serverHealthMap.collectAsStateWithLifecycle()
    val isChecking by viewModel.isCheckingHealth.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val monitorResponse by viewModel.monitorResponse.collectAsStateWithLifecycle()
    val isLoadingMetrics by viewModel.isLoadingMetrics.collectAsStateWithLifecycle()
    val systemStatus by viewModel.systemStatus.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { 3 })

    LaunchedEffect(Unit) {
        if (serverHealthMap.isEmpty()) {
            viewModel.checkAllServers()
        }
        viewModel.fetchMonitorMetrics()
        viewModel.fetchSystemStatus()
    }

    HostelSubScreenScaffold(
        title = "System Analytics",
        onNavBack = onNavigateBack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        actions = {
            HostelCircleIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Refresh metrics",
                onClick = {
                    when (pagerState.currentPage) {
                        0 -> viewModel.checkAllServers()
                        1 -> viewModel.fetchMonitorMetrics()
                        else -> viewModel.fetchSystemStatus()
                    }
                },
                modifier = Modifier
                    .padding(end = 4.dp)
                    .testTag("dev_metrics_refresh_button")
            )
        },
        headerExtension = {
            PrimaryTabRow(
                selectedTabIndex = pagerState.currentPage,
                modifier = Modifier.widthIn(max = 760.dp),
                containerColor = Color.Transparent,
                contentColor = tokens.brandPrimary,
                indicator = {
                    TabRowDefaults.PrimaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(pagerState.currentPage),
                        color = tokens.brandPrimary
                    )
                },
                divider = { HorizontalDivider(color = tokens.dividerHairline) }
            ) {
                DEV_METRICS_TABS.forEachIndexed { index, (title, icon) ->
                    val selected = pagerState.currentPage == index
                    Tab(
                        selected = selected,
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("dev_metrics_tab_${title.lowercase()}"),
                        selectedContentColor = tokens.brandPrimary,
                        unselectedContentColor = tokens.subtitleInk,
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                }
            }

            if (isChecking || uiState is DeveloperConsoleUiState.Loading || isLoadingMetrics) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = tokens.brandPrimary,
                    trackColor = tokens.tonalWellFill
                )
            }
        }
    ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(
                    visible = uiState !is DeveloperConsoleUiState.Idle && uiState !is DeveloperConsoleUiState.Loading,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        StatusToast(uiState) { viewModel.resetState() }
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top
                ) { page ->
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TelemetryTab(
    healthMap: Map<String, ServerHealthStatus>,
    isChecking: Boolean,
    systemStatus: SystemStatusResponse?
) {
    val tokens = LocalHostelTokens.current
    val healthList = remember(healthMap) { healthMap.toList() }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "latency_summary", contentType = "latency_summary") {
            LatencySummaryCard(healthMap)
        }

        if (systemStatus != null) {
            item(key = "system_status", contentType = "system_status") {
                SystemStatusCard(systemStatus)
            }
        }

        item(key = "network_nodes_title", contentType = "section_title") {
            SectionTitle(
                title = "Network Nodes",
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (healthList.isEmpty() && !isChecking) {
            item(key = "empty_telemetry", contentType = "empty_telemetry") {
                EmptyTelemetryView()
            }
        }

        items(
            items = healthList,
            key = { it.first },
            contentType = { "metric_node" }
        ) { (url, status) ->
            MetricNodeItem(url, status, modifier = Modifier.animateItem())
        }

        item(key = "telemetry_nav_spacer", contentType = "spacer") {
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun SystemStatusCard(status: SystemStatusResponse) {
    val tokens = LocalHostelTokens.current
    val isLocked = status.isAppLocked
    val bg = if (isLocked) tokens.errorSoftBg else tokens.successBg
    val fg = if (isLocked) tokens.errorSoftInk else tokens.successInk

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(ShapeInnerSlot)
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (isLocked) "System is locked" else "System is active",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
                if (isLocked && !status.lockMessage.isNullOrBlank()) {
                    Text(
                        text = status.lockMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.bodyInk
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EndpointsTab(
    monitorResponse: MonitorResponse?,
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    if (isLoading && monitorResponse == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = tokens.brandPrimary)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Loading metrics...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.subtitleInk
                )
            }
        }
        return
    }

    if (monitorResponse == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = ShapeBentoTile,
                color = tokens.cardSurface,
                border = BorderStroke(1.dp, tokens.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MonitorHeart,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = tokens.subtitleInk
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "No metrics data available",
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.bodyInk
                    )
                    Spacer(Modifier.height(14.dp))
                    FilledTonalButton(
                        onClick = onRefresh,
                        shape = ShapePill,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Refresh")
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "endpoints_summary", contentType = "endpoints_summary") {
            MetricsSummaryCard(monitorResponse.summary, monitorResponse.serverTime)
        }

        val endpoints = monitorResponse.endpoints
        if (endpoints.isNotEmpty()) {
            item(key = "endpoints_header", contentType = "endpoints_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionTitle(
                        title = "Endpoints (${endpoints.size})",
                        modifier = Modifier.weight(1f)
                    )
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = tokens.brandPrimary
                        )
                    }
                }
            }

            items(
                items = endpoints,
                key = { it.endpoint },
                contentType = { "endpoint_metric" }
            ) { metric ->
                EndpointMetricItem(metric, modifier = Modifier.animateItem())
            }
        } else {
            item(key = "empty_endpoints", contentType = "empty_endpoints") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No endpoint metrics recorded yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.subtitleInk
                    )
                }
            }
        }

        item(key = "endpoints_nav_spacer", contentType = "spacer") {
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun MetricsSummaryCard(summary: MetricSummary?, serverTime: String) {
    val tokens = LocalHostelTokens.current
    Surface(
        shape = ShapeHeroCard,
        modifier = Modifier.fillMaxWidth(),
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ShapeInnerSlot)
                        .background(tokens.brandContainerActive),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MonitorHeart,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = tokens.onBrandContainerActive
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "ENDPOINT METRICS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.brandPrimary
                    )
                    if (serverTime.isNotEmpty()) {
                        Text(
                            text = serverTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.subtitleInk
                        )
                    }
                }
            }

            if (summary != null) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricStat(
                        label = "Endpoints",
                        value = summary.totalEndpoints.toString(),
                        color = tokens.brandPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStat(
                        label = "Calls",
                        value = formatCount(summary.totalCalls),
                        color = tokens.successInk,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStat(
                        label = "Avg Time",
                        value = "${summary.overallAvgTimeMillis.toInt()}ms",
                        color = tokens.warningInk,
                        modifier = Modifier.weight(1f)
                    )
                    MetricStat(
                        label = "Errors",
                        value = summary.totalErrors.toString(),
                        color = if (summary.totalErrors > 0) tokens.errorSoftInk else tokens.successInk,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    Surface(
        modifier = modifier,
        shape = ShapeInnerSlot,
        color = tokens.tonalWellFill
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.subtitleInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EndpointMetricItem(
    metric: EndpointMetricSummary,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    val errorRate = if (metric.invocationCount > 0) {
        (metric.errorCount.toFloat() / metric.invocationCount.toFloat()) * 100f
    } else 0f

    val (healthBg, healthFg) = when {
        errorRate > 20f || metric.avgTimeMillis > 2000 -> tokens.errorSoftBg to tokens.errorSoftInk
        errorRate > 5f || metric.avgTimeMillis > 1000 -> tokens.warningBg to tokens.warningInk
        else -> tokens.successBg to tokens.successInk
    }

    val formattedName = remember(metric.endpoint) { formatEndpointName(metric.endpoint) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = formattedName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = metric.endpoint,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.subtitleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (errorRate > 0f) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = ShapePill,
                        color = healthBg
                    ) {
                        Text(
                            text = "${"%.1f".format(errorRate)}% err",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = healthFg
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatCount(metric.invocationCount),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.brandPrimary
                    )
                    Text("Calls", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${metric.avgTimeMillis.toInt()}ms",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (metric.avgTimeMillis > 1000) tokens.warningInk else tokens.successInk
                    )
                    Text("Avg", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${metric.maxTimeMillis.toInt()}ms",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.warningInk
                    )
                    Text("Max", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = metric.errorCount.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (metric.errorCount > 0) tokens.errorSoftInk else tokens.successInk
                    )
                    Text("Errors", style = MaterialTheme.typography.labelSmall, color = tokens.subtitleInk)
                }
            }

            if (metric.invocationCount > 0) {
                Spacer(Modifier.height(10.dp))
                val cap = 1000f
                val width = (metric.invocationCount.toFloat() / cap).coerceIn(0.05f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Call volume",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.subtitleInk
                    )
                    Text(
                        text = "${formatCount(metric.invocationCount)} / 1K",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.subtitleInk
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(tokens.tonalWellFill)
                        .semantics {
                            contentDescription = "Call volume ${metric.invocationCount} of 1000"
                            progressBarRangeInfo = ProgressBarRangeInfo(current = width, range = 0f..1f)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(width)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(healthFg)
                    )
                }
            }
        }
    }
}

private fun formatEndpointName(endpoint: String): String {
    val raw = endpoint.substringAfterLast(".").substringAfterLast("/")
    if (raw.isBlank()) return endpoint
    return raw
        .replace(Regex("([a-z])([A-Z])"), "$1 $2")
        .replace("_", " ")
        .replace("-", " ")
        .replaceFirstChar { it.uppercase() }
}

private fun formatCount(count: Long): String {
    return when {
        count >= 1_000_000 -> "${"%.1f".format(count / 1_000_000.0)}M"
        count >= 1_000 -> "${"%.1f".format(count / 1_000.0)}K"
        else -> count.toString()
    }
}

@Composable
private fun OperationsTab(
    viewModel: DeveloperConsoleViewModel,
    systemStatus: SystemStatusResponse?
) {
    val tokens = LocalHostelTokens.current
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .verticalScroll(scrollState)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionTitle(title = "Database Operations")

        OperationCard(
            title = "Database Snapshot",
            description = "Triggers an immediate snapshot of the current system state for auditing and backups.",
            icon = Icons.Rounded.CameraAlt,
            bgColor = tokens.brandContainerActive,
            fgColor = tokens.onBrandContainerActive,
            testTag = "dev_op_snapshot_button",
            onAction = { viewModel.triggerSnapshot() }
        )

        OperationCard(
            title = "Reset Metrics",
            description = "Clears all accumulated endpoint performance metrics from the monitoring system.",
            icon = Icons.Rounded.DeleteSweep,
            bgColor = tokens.errorSoftBg,
            fgColor = tokens.errorSoftInk,
            testTag = "dev_op_reset_metrics_button",
            onAction = { viewModel.resetMonitorMetrics() }
        )

        Spacer(Modifier.height(4.dp))
        SectionTitle(title = "System Control")

        SystemLockCard(
            isLocked = systemStatus?.isAppLocked == true,
            lockMessage = systemStatus?.lockMessage,
            onToggleLock = { locked ->
                viewModel.updateSystemLock(
                    locked,
                    if (locked) "System is under maintenance. Please try again later." else null
                )
            },
            onRefreshStatus = { viewModel.fetchSystemStatus() }
        )

        OperationCard(
            title = "Refresh Endpoint Metrics",
            description = "Fetch the latest endpoint performance data from the monitoring server.",
            icon = Icons.Rounded.Refresh,
            bgColor = tokens.tonalWellFill,
            fgColor = tokens.brandPrimary,
            testTag = "dev_op_refresh_metrics_button",
            onAction = { viewModel.fetchMonitorMetrics() }
        )

        Spacer(Modifier.height(4.dp))
        SectionTitle(title = "Push Reminders")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ReminderButton(
                index = 1,
                label = "Evening ping",
                modifier = Modifier
                    .weight(1f)
                    .testTag("dev_op_reminder_1"),
                onClick = { viewModel.triggerReminder(1) }
            )
            ReminderButton(
                index = 2,
                label = "Unverified users",
                modifier = Modifier
                    .weight(1f)
                    .testTag("dev_op_reminder_2"),
                onClick = { viewModel.triggerReminder(2) }
            )
            ReminderButton(
                index = 3,
                label = "Final reminder",
                modifier = Modifier
                    .weight(1f)
                    .testTag("dev_op_reminder_3"),
                onClick = { viewModel.triggerReminder(3) }
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = ShapeInnerSlot,
            color = tokens.errorSoftBg,
            border = BorderStroke(1.dp, tokens.errorSoftInk.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Technical Warning",
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.errorSoftInk,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "These operations execute directly on the production environment. Verify current system load before triggering mass notifications or system-wide changes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.bodyInk
                )
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SystemLockCard(
    isLocked: Boolean,
    lockMessage: String?,
    onToggleLock: (Boolean) -> Unit,
    onRefreshStatus: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    val bg = if (isLocked) tokens.errorSoftBg else tokens.successBg
    val fg = if (isLocked) tokens.errorSoftInk else tokens.successInk
    val icon = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen
    val statusText = if (isLocked) "System is LOCKED" else "System is ACTIVE"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(ShapeInnerSlot)
                        .background(bg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "System Lock",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = fg
                    )
                    if (isLocked && !lockMessage.isNullOrBlank()) {
                        Text(
                            text = lockMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.subtitleInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshStatus,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dev_op_refresh_lock_status")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh status",
                        tint = tokens.brandPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = { onToggleLock(!isLocked) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("dev_op_toggle_lock_button"),
                colors = if (isLocked) {
                    ButtonDefaults.buttonColors(
                        containerColor = tokens.brandPrimary,
                        contentColor = tokens.onBrandPrimary
                    )
                } else {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                },
                shape = ShapePill
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isLocked) "Unlock System" else "Lock System",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StatusToast(state: DeveloperConsoleUiState, onDismiss: () -> Unit) {
    val tokens = LocalHostelTokens.current
    val (bg, fg, msg) = when (state) {
        is DeveloperConsoleUiState.Success -> Triple(tokens.successBg, tokens.successInk, state.message)
        is DeveloperConsoleUiState.Error -> Triple(tokens.errorSoftBg, tokens.errorSoftInk, state.message)
        else -> Triple(tokens.tonalWellFill, tokens.brandPrimary, "")
    }

    Surface(
        color = bg,
        shape = ShapeInnerSlot,
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (state is DeveloperConsoleUiState.Success) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = fg,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dev_metrics_toast_dismiss")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss notification",
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ReminderButton(
    index: Int,
    label: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = ShapeInnerSlot,
        color = tokens.tonalWellFill,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "#$index",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = tokens.brandPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OperationCard(
    title: String,
    description: String,
    icon: ImageVector,
    bgColor: Color,
    fgColor: Color,
    testTag: String,
    onAction: () -> Unit
) {
    val tokens = LocalHostelTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(ShapeInnerSlot)
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onAction,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(bgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Trigger $title",
                        tint = fgColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LatencySummaryCard(healthMap: Map<String, ServerHealthStatus>) {
    val tokens = LocalHostelTokens.current
    val (avgLatency, bestLatency) = remember(healthMap) {
        var sum = 0L
        var count = 0
        var min = Long.MAX_VALUE
        for (status in healthMap.values) {
            if (status is ServerHealthStatus.Up) {
                sum += status.latencyMs
                count++
                if (status.latencyMs < min) min = status.latencyMs
            }
        }
        if (count > 0) (sum / count).toInt() to min else 0 to 0L
    }

    Surface(
        shape = ShapeHeroCard,
        modifier = Modifier.fillMaxWidth(),
        color = tokens.brandContainerActive,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .padding(22.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(ShapeInnerSlot)
                    .background(tokens.cardSurface.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = tokens.brandPrimary
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "NETWORK AVERAGE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.onBrandContainerActive.copy(alpha = 0.78f)
                )
                Text(
                    text = "${avgLatency}ms",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.onBrandContainerActive
                )
                Text(
                    text = "Best Node: ${bestLatency}ms",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.onBrandContainerActive.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun MetricNodeItem(
    url: String,
    status: ServerHealthStatus,
    modifier: Modifier = Modifier
) {
    val tokens = LocalHostelTokens.current
    val upStatus = status as? ServerHealthStatus.Up
    val latency = upStatus?.latencyMs ?: -1L
    val version = upStatus?.version ?: "..."

    val color = when {
        latency < 0 -> tokens.subtitleInk
        latency < 200 -> tokens.successInk
        latency < 500 -> tokens.warningInk
        else -> tokens.errorSoftInk
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val displayHost = remember(url) {
                    url.substringAfter("https://").substringBefore("/").uppercase()
                }
                Text(
                    text = displayHost,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (latency > 0) tokens.brandPrimary else tokens.headingInk,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = if (latency > 0) "${latency}ms" else if (status is ServerHealthStatus.Checking) "…" else "Offline",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            }

            Spacer(Modifier.height(10.dp))

            val progress = if (latency > 0) (latency.toFloat() / 1000f).coerceIn(0.08f, 1f) else 0f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(tokens.tonalWellFill)
                    .semantics {
                        contentDescription = if (latency > 0) "Latency ${latency}ms" else "No latency data"
                        progressBarRangeInfo = ProgressBarRangeInfo(current = progress, range = 0f..1f)
                    }
            ) {
                if (latency > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }

            if (latency > 0) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = tokens.dividerHairline)
                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Build Version: $version",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.subtitleInk
                )
            }
        }
    }
}

@Composable
private fun EmptyTelemetryView() {
    val tokens = LocalHostelTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeBentoTile,
        color = tokens.cardSurface,
        border = BorderStroke(1.dp, tokens.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = tokens.subtitleInk
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "No telemetry data yet",
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.subtitleInk
            )
        }
    }
}
