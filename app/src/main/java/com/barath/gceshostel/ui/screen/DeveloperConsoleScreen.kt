package com.barath.gceshostel.ui.screen

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.SyncStatusCard
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleUiState
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionControlScreen(
    onNavigateBack: () -> Unit,
    viewModel: DeveloperConsoleViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var minVersionInput by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("App Distribution", fontWeight = FontWeight.Black) },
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
                .padding(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Version Comparison Card
            ElevatedCard(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                )
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VersionBadge(label = "INSTALLED", version = BuildConfig.VERSION_NAME, color = MaterialTheme.colorScheme.primary)
                        Icon(Icons.Default.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.outlineVariant)
                        VersionBadge(
                            label = "TARGET",
                            version = if (minVersionInput.isBlank()) "—" else minVersionInput,
                            color = if (minVersionInput.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.tertiary
                        )
                    }

                    Spacer(Modifier.height(20.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Spacer(Modifier.height(16.dp))
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Safety Check: Changes affect all users immediately.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Input Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Update Target Version", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
                OutlinedTextField(
                    value = minVersionInput,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() || it == '.' }) {
                            minVersionInput = input
                            inputError = null
                        }
                    },
                    placeholder = { Text("e.g. 1.1.0") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    isError = inputError != null,
                    supportingText = { if (inputError != null) Text(inputError!!) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                    ),
                    trailingIcon = {
                        if (minVersionInput.isNotEmpty()) {
                            IconButton(onClick = { minVersionInput = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    }
                )
            }

            LoadingButton(
                onClick = {
                    val error = validateVersion(minVersionInput, BuildConfig.VERSION_NAME)
                    if (error != null) {
                        inputError = error
                    } else {
                        viewModel.updateAppMinVersion(minVersionInput)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(60.dp),
                enabled = minVersionInput.isNotBlank(),
                loading = uiState is DeveloperConsoleUiState.Loading,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Push Update to Server", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }

            // Status Messages
            AnimatedVisibility(
                visible = uiState !is DeveloperConsoleUiState.Idle && uiState !is DeveloperConsoleUiState.Loading,
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut()
            ) {
                StatusAlert(uiState)
            }
        }
    }
}

@Composable
private fun VersionBadge(label: String, version: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = color.copy(alpha = 0.6f))
        Text(version, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
private fun StatusAlert(state: DeveloperConsoleUiState) {
    val (message, color, icon) = when (state) {
        is DeveloperConsoleUiState.Success -> Triple(state.message, MaterialTheme.colorScheme.primary, Icons.Default.CheckCircle)
        is DeveloperConsoleUiState.Error -> Triple(state.message, MaterialTheme.colorScheme.error, Icons.Default.Error)
        else -> Triple("", Color.Transparent, Icons.Default.Info)
    }

    Surface(
        color = color.copy(alpha = 0.08f),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color)
            Spacer(Modifier.width(16.dp))
            Text(message, color = color, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerEnvironmentScreen(
    onNavigateBack: () -> Unit,
    viewModel: DeveloperConsoleViewModel = hiltViewModel()
) {
    val manualServerUrl by viewModel.manualServerUrl.collectAsStateWithLifecycle()
    val disabledServers by viewModel.disabledServers.collectAsStateWithLifecycle()
    val serverHealthMap by viewModel.serverHealthMap.collectAsStateWithLifecycle()
    val isCheckingHealth by viewModel.isCheckingHealth.collectAsStateWithLifecycle()
    val allServers = viewModel.allServers
    val scrollState = rememberScrollState()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isLoadingSync by viewModel.isLoadingSync.collectAsStateWithLifecycle()
    val isTriggeringSync by viewModel.isTriggeringSync.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.checkAllServers()
        viewModel.fetchSyncStatus()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Environment Manager", fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val infiniteTransition = rememberInfiniteTransition(label = "sync")
                    val rotation by infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1000, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "rotation"
                    )
                    
                    IconButton(onClick = { viewModel.checkAllServers() }) {
                        Icon(
                            Icons.Default.Sync, 
                            contentDescription = "Sync Health",
                            modifier = if (isCheckingHealth) Modifier.rotate(rotation) else Modifier
                        )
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // High Level Summary
            HealthSummaryHeader(serverHealthMap, allServers)

            // DB Sync internal cron dashboard
            SyncStatusCard(
                syncStatus = syncStatus,
                isLoading = isLoadingSync,
                isTriggering = isTriggeringSync,
                onRefresh = { viewModel.fetchSyncStatus(full = true) },
                onTrigger = { viewModel.triggerSync() },
                onRepair = { viewModel.repairSync() },
                onHardSync = { dir -> viewModel.hardSync(dir) }
            )

            // Unified Active Dropdown
            ActiveEnvironmentDropdown(
                manualUrl = manualServerUrl,
                allServers = allServers,
                onSelectNode = { viewModel.selectServer(it) }
            )

            Spacer(Modifier.height(8.dp))
            
            Text(
                "Health & Deployment Pool",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 4.dp)
            )

            // Manual Servers List (Streamlined)
            allServers.forEach { url ->
                ServerInventoryItem(
                    url = url,
                    isActive = manualServerUrl == url,
                    isEnabled = !disabledServers.contains(url),
                    health = serverHealthMap[url] ?: ServerHealthStatus.Checking,
                    onTogglePool = { viewModel.toggleServerAllowed(url, it) }
                )
            }
            
            Spacer(Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveEnvironmentDropdown(
    manualUrl: String?,
    allServers: List<String>,
    onSelectNode: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    
    val brush = Brush.linearGradient(
        colors = if (manualUrl == null) 
            listOf(Color(0xFF6200EE), Color(0xFF9162E4)) 
        else 
            listOf(MaterialTheme.colorScheme.secondary, Color(0xFF607D8B))
    )

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        Card(
            modifier = Modifier.menuAnchor(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(brush)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "CURRENTLY BROADCASTING TO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Text(
                        manualUrl ?: "Automatic Failover Pool",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.White
                )
            }
        }

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
        ) {
            DropdownMenuItem(
                text = { Text("Automatic Failover (Recommended)", fontWeight = FontWeight.Bold) },
                onClick = {
                    onSelectNode(null)
                    expanded = false
                },
                leadingIcon = { Icon(Icons.Default.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
            )
            
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            
            allServers.forEach { url ->
                DropdownMenuItem(
                    text = { Text(url) },
                    onClick = {
                        onSelectNode(url)
                        expanded = false
                    },
                    leadingIcon = { Icon(Icons.Default.Dns, contentDescription = null) },
                    trailingIcon = if (manualUrl == url) {
                        { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun HealthSummaryHeader(
    healthMap: Map<String, ServerHealthStatus>,
    allServers: List<String>
) {
    val onlineCount = healthMap.values.count { it is ServerHealthStatus.Up }
    val totalCount = allServers.size
    val isChecking = healthMap.values.any { it is ServerHealthStatus.Checking }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (onlineCount == totalCount && !isChecking) 
                Color(0xFF1B5E20).copy(alpha = 0.05f) 
            else 
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(18.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    if (isChecking) "SYNCING NODES..." else if (onlineCount == totalCount) "SYSTEM OPTIMAL" else "ENVIRONMENT DEGRADED",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = if (onlineCount == totalCount && !isChecking) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "$onlineCount of $totalCount Nodes Online",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            StatusPulse(isChecking = isChecking, allOnline = onlineCount == totalCount)
        }
    }
}

@Composable
private fun StatusPulse(isChecking: Boolean, allOnline: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Box(
        modifier = Modifier
            .size(10.dp)
            .background(
                color = when {
                    isChecking -> MaterialTheme.colorScheme.primary
                    allOnline -> Color(0xFF4CAF50)
                    else -> MaterialTheme.colorScheme.error
                }.copy(alpha = if (isChecking) alpha else 1f),
                shape = CircleShape
            )
    )
}

@Composable
fun ServerInventoryItem(
    url: String,
    isActive: Boolean,
    isEnabled: Boolean,
    health: ServerHealthStatus,
    onTogglePool: (Boolean) -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.surfaceColorAtElevation(8.dp) else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    url.substringAfter("https://").substringBefore("/").uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(health)
                    if (isActive) {
                        Spacer(Modifier.width(8.dp))
                        Text("ACTIVE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    }
                    if (!isEnabled) {
                        Spacer(Modifier.width(8.dp))
                        Text("MUTED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
            
            Switch(
                checked = isEnabled,
                onCheckedChange = onTogglePool,
                modifier = Modifier.scale(0.75f)
            )
        }
    }
}

@Composable
private fun StatusChip(health: ServerHealthStatus) {
    val (color, text) = when (health) {
        is ServerHealthStatus.Up -> Color(0xFF4CAF50) to "Online"
        is ServerHealthStatus.Down -> MaterialTheme.colorScheme.error to "Offline"
        is ServerHealthStatus.Checking -> MaterialTheme.colorScheme.outline to "Syncing"
    }

    Surface(
        color = color.copy(alpha = 0.08f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
            Text(
                text.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = color,
                fontSize = 9.sp
            )
            if (health is ServerHealthStatus.Up) {
                health.version?.let { version ->
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(1.dp, 8.dp).background(color.copy(alpha = 0.3f)))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        version,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = color.copy(alpha = 0.8f)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(1.dp, 8.dp).background(color.copy(alpha = 0.3f)))
                Spacer(Modifier.width(6.dp))
                Text(
                    "${health.latencyMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 8.sp,
                    color = color.copy(alpha = 0.7f)
                )
            }
        }
    }
}

private fun validateVersion(input: String, current: String): String? {
    if (input.isBlank()) return "Version cannot be empty"
    
    val inputParts = input.split(".").mapNotNull { it.toIntOrNull() }
    val currentParts = current.split(".").mapNotNull { it.toIntOrNull() }
    
    if (inputParts.isEmpty()) return "Invalid version format"

    val maxLength = maxOf(inputParts.size, currentParts.size)
    for (i in 0 until maxLength) {
        val inPart = inputParts.getOrElse(i) { 0 }
        val curPart = currentParts.getOrElse(i) { 0 }
        
        if (inPart > curPart) {
            return "Version cannot be higher than installed version ($current)"
        } else if (inPart < curPart) {
            return null // Safe
        }
    }
    
    return null // Versions are equal, which is safe
}
