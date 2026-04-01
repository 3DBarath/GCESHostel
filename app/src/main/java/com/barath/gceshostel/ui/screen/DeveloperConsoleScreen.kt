package com.barath.gceshostel.ui.screen

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
                title = { Text("Version Control") },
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Current Installed Version: ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Setting the server's min-version higher than your installed version will lock you out of the app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                    )
                }
            }

            OutlinedTextField(
                value = minVersionInput,
                onValueChange = {
                    minVersionInput = it
                    inputError = null
                },
                label = { Text("New Minimum Version") },
                placeholder = { Text("e.g. 1.0.5") },
                modifier = Modifier.fillMaxWidth(),
                isError = inputError != null,
                supportingText = { if (inputError != null) Text(inputError!!) }
            )

            Button(
                onClick = {
                    val error = validateVersion(minVersionInput, BuildConfig.VERSION_NAME)
                    if (error != null) {
                        inputError = error
                    } else {
                        viewModel.updateAppMinVersion(minVersionInput)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                enabled = uiState !is DeveloperConsoleUiState.Loading && minVersionInput.isNotBlank(),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (uiState is DeveloperConsoleUiState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("Push Update to Server")
                }
            }

            // Display result state
            AnimatedVisibility(
                visible = uiState !is DeveloperConsoleUiState.Idle && uiState !is DeveloperConsoleUiState.Loading,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val (message, color) = when (val state = uiState) {
                    is DeveloperConsoleUiState.Success -> state.message to MaterialTheme.colorScheme.primary
                    is DeveloperConsoleUiState.Error -> state.message to MaterialTheme.colorScheme.error
                    else -> "" to Color.Transparent
                }
                
                Surface(
                    color = color.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        message,
                        color = color,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Server Environment") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.checkAllServers() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Check Health")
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
            // Automatic Failover Section
            AutomaticFailoverHeader(
                isActive = manualServerUrl == null,
                onSelect = { viewModel.selectServer(null) }
            )

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Text(
                "Available Servers",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            allServers.forEach { url ->
                ServerCard(
                    url = url,
                    isSelected = manualServerUrl == url,
                    isEnabledInPool = !disabledServers.contains(url),
                    health = serverHealthMap[url] ?: ServerHealthStatus.Up,
                    onSelect = { viewModel.selectServer(url) },
                    onTogglePool = { viewModel.toggleServerAllowed(url, it) }
                )
            }
        }
    }
}

@Composable
private fun AutomaticFailoverHeader(
    isActive: Boolean,
    onSelect: () -> Unit
) {
    ElevatedCard(
        onClick = onSelect,
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(20.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Dns,
                    contentDescription = null,
                    tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Automatic Failover",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Balance requests across healthy servers automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isActive) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "Active",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun ServerCard(
    url: String,
    isSelected: Boolean,
    isEnabledInPool: Boolean,
    health: ServerHealthStatus,
    onSelect: () -> Unit,
    onTogglePool: (Boolean) -> Unit
) {
    OutlinedCard(
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = if (isSelected) 
            androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) 
        else 
            androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        url.replace("https://", "").replace("/", "").uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                
                HealthIndicator(health)
            }
            
            Spacer(Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = isEnabledInPool,
                        onCheckedChange = onTogglePool,
                        thumbContent = if (isEnabledInPool) {
                            { Icon(Icons.Default.CheckCircle, null, Modifier.size(SwitchDefaults.IconSize)) }
                        } else null
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "In Load Balancer",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                
                if (isSelected) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            "ACTIVE",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                } else {
                    TextButton(onClick = onSelect) {
                        Text("Switch to Manual")
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthIndicator(health: ServerHealthStatus) {
    val (color, text) = when (health) {
        is ServerHealthStatus.Up -> Color(0xFF4CAF50) to "Online"
        is ServerHealthStatus.Down -> MaterialTheme.colorScheme.error to "Offline"
        is ServerHealthStatus.Checking -> MaterialTheme.colorScheme.outline to "Checking"
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        if (health is ServerHealthStatus.Checking) {
            CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp)
        } else {
            Box(Modifier.size(8.dp).background(color, CircleShape))
        }
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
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
