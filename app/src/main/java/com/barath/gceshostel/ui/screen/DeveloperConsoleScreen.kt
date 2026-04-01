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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.domain.usecase.developer.ServerHealthStatus
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleUiState
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionControlScreen(
    onNavigateBack: () -> Unit,
    viewModel: DeveloperConsoleViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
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
            // Version Comparison Card
            ElevatedCard(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)
                )
            ) {
                Column(Modifier.padding(24.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VersionBadge(label = "INSTALLED", version = BuildConfig.VERSION_NAME, color = MaterialTheme.colorScheme.primary)
                        Icon(Icons.Default.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                        VersionBadge(
                            label = "TARGET",
                            version = if (minVersionInput.isBlank()) "—" else minVersionInput,
                            color = if (minVersionInput.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.tertiary
                        )
                    }

                    Spacer(Modifier.height(24.dp))
                    
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    
                    Spacer(Modifier.height(16.dp))
                    
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Safe Range Check: Only versions ≤ ${BuildConfig.VERSION_NAME} are allowed to prevent owner lockout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Input Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Update Target Version", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
                OutlinedTextField(
                    value = minVersionInput,
                    onValueChange = {
                        minVersionInput = it
                        inputError = null
                    },
                    placeholder = { Text("e.g. 1.1.0") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    isError = inputError != null,
                    supportingText = { if (inputError != null) Text(inputError!!) },
                    trailingIcon = {
                        if (minVersionInput.isNotEmpty()) {
                            IconButton(onClick = { minVersionInput = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    }
                )
            }

            Button(
                onClick = {
                    val error = validateVersion(minVersionInput, BuildConfig.VERSION_NAME)
                    if (error != null) {
                        inputError = error
                    } else {
                        viewModel.updateAppMinVersion(minVersionInput)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                enabled = uiState !is DeveloperConsoleUiState.Loading && minVersionInput.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (uiState is DeveloperConsoleUiState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 3.dp)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Push Update to Server", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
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
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, color = color.copy(alpha = 0.7f))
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
        color = color.copy(alpha = 0.1f),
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
    val manualServerUrl by viewModel.manualServerUrl.collectAsState()
    val disabledServers by viewModel.disabledServers.collectAsState()
    val serverHealthMap by viewModel.serverHealthMap.collectAsState()
    val allServers = viewModel.allServers
    val scrollState = rememberScrollState()

    LaunchedEffect(Unit) {
        viewModel.checkAllServers()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Network Dashboard", fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.checkAllServers() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Sync Health")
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

            // Current Active Environment
            ActiveEnvironmentBanner(manualServerUrl)

            Spacer(Modifier.height(8.dp))
            
            Text(
                "Environment Pool",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 4.dp)
            )

            // Automatic Option Card
            EnvironmentOptionCard(
                title = "Cloud Failover (Auto)",
                subtitle = "App determines the best healthy node dynamically",
                isActive = manualServerUrl == null,
                icon = Icons.Default.AutoMode,
                onClick = { viewModel.selectServer(null) }
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            // Manual Servers
            allServers.forEach { url ->
                ServerListItem(
                    url = url,
                    isSelected = manualServerUrl == url,
                    isEnabled = !disabledServers.contains(url),
                    health = serverHealthMap[url] ?: ServerHealthStatus.Up,
                    onSelect = { viewModel.selectServer(url) },
                    onToggleEnabled = { viewModel.toggleServerAllowed(url, it) }
                )
            }
            
            Spacer(Modifier.height(32.dp))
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

    ElevatedCard(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (onlineCount == totalCount) Color(0xFF1B5E20) else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    if (isChecking) "SCANNING NODES..." else if (onlineCount == totalCount) "SYSTEM: OPTIMAL" else "SYSTEM: DEGRADED",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = if (onlineCount == totalCount) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "$onlineCount of $totalCount Nodes Online",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (onlineCount == totalCount) Color.White else MaterialTheme.colorScheme.onSurface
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
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Box(
        modifier = Modifier
            .size(12.dp)
            .background(
                color = when {
                    isChecking -> MaterialTheme.colorScheme.primary
                    allOnline -> Color(0xFF81C784)
                    else -> MaterialTheme.colorScheme.error
                }.copy(alpha = if (isChecking) alpha else 1f),
                shape = CircleShape
            )
    )
}

@Composable
private fun ActiveEnvironmentBanner(manualUrl: String?) {
    val brush = Brush.linearGradient(
        colors = if (manualUrl == null) 
            listOf(Color(0xFF6200EE), Color(0xFFBB86FC)) 
        else 
            listOf(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(brush)
                .padding(16.dp)
        ) {
            Text(
                "ACTIVE ENDPOINT",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = Color.White.copy(alpha = 0.8f)
            )
            Text(
                manualUrl ?: "Failover Strategy Active (Load Balanced)",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun EnvironmentOptionCard(
    title: String,
    subtitle: String,
    isActive: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    OutlinedCard(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else Color.Transparent
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (isActive) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun ServerListItem(
    url: String,
    isSelected: Boolean,
    isEnabled: Boolean,
    health: ServerHealthStatus,
    onSelect: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp) else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                
                Spacer(Modifier.width(12.dp))
                
                Column(Modifier.weight(1f)) {
                    Text(
                        url.substringAfter("https://").substringBefore("/"),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip(health)
                        if (!isEnabled) {
                            Spacer(Modifier.width(8.dp))
                            Text("DISABLED IN POOL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.scale(0.8f)
                )
            }
            
            Spacer(Modifier.height(12.dp))
            
            if (!isSelected) {
                Button(
                    onClick = onSelect,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Text("Switch to this Node", fontWeight = FontWeight.Bold)
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "PRIMARY NODE ACTIVE",
                        modifier = Modifier.padding(8.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(health: ServerHealthStatus) {
    val (color, text) = when (health) {
        is ServerHealthStatus.Up -> Color(0xFF4CAF50) to "Online"
        is ServerHealthStatus.Down -> MaterialTheme.colorScheme.error to "Offline"
        is ServerHealthStatus.Checking -> MaterialTheme.colorScheme.outline to "Syncing..."
    }

    Surface(
        color = color.copy(alpha = 0.1f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text.uppercase(),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = color
        )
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
