package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
fun DeveloperConsoleScreen(
    onNavigateBack: () -> Unit,
    viewModel: DeveloperConsoleViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val manualServerUrl by viewModel.manualServerUrl.collectAsState()
    val disabledServers by viewModel.disabledServers.collectAsState()
    val serverHealthMap by viewModel.serverHealthMap.collectAsState()
    val allServers = viewModel.allServers
    
    var minVersionInput by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Developer Console") },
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
            Text(
                "Version Control",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Current Installed Version: ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Setting the server's min-version higher than your installed version will lock you out of the app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            OutlinedTextField(
                value = minVersionInput,
                onValueChange = { 
                    minVersionInput = it
                    inputError = null
                },
                label = { Text("New Minimum Version (e.g. 1.0.5)") },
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
                modifier = Modifier.fillMaxWidth(),
                enabled = uiState !is DeveloperConsoleUiState.Loading && minVersionInput.isNotBlank()
            ) {
                if (uiState is DeveloperConsoleUiState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("Push Update to Server")
                }
            }

            // Display result state
            when (val state = uiState) {
                is DeveloperConsoleUiState.Success -> {
                    Text(state.message, color = MaterialTheme.colorScheme.primary)
                }
                is DeveloperConsoleUiState.Error -> {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
                else -> {}
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            // --- Section: Server Management ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Server Environment",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { viewModel.checkAllServers() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Check Health")
                }
            }

            // Automatic Mode Option
            Surface(
                onClick = { viewModel.selectServer(null) },
                shape = RoundedCornerShape(12.dp),
                color = if (manualServerUrl == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = manualServerUrl == null,
                        onClick = { viewModel.selectServer(null) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Automatic Failover", fontWeight = FontWeight.Bold)
                        Text("App picks best available server automatically", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            allServers.forEach { url ->
                val isSelected = manualServerUrl == url
                val isDisabled = disabledServers.contains(url)
                val health = serverHealthMap[url] ?: ServerHealthStatus.Up

                Surface(
                    onClick = { viewModel.selectServer(url) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = !isDisabled,
                            onCheckedChange = { viewModel.toggleServerAllowed(url, it) }
                        )
                        
                        RadioButton(
                            selected = isSelected,
                            onClick = { viewModel.selectServer(url) }
                        )
                        
                        Spacer(Modifier.width(4.dp))
                        
                        Column(Modifier.weight(1f)) {
                            Text(
                                url.replace("https://", "").replace("/", ""),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1
                            )
                            Text(url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        
                        // Health Indicator
                        when (health) {
                            is ServerHealthStatus.Checking -> CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            is ServerHealthStatus.Up -> Box(Modifier.size(10.dp).background(Color(0xFF4CAF50), CircleShape))
                            is ServerHealthStatus.Down -> Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.error, CircleShape))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Validates the entered version against the current version.
 * Splits by dots and compares numerically from left to right.
 */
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

// Preview and color extensions
@Composable
private fun CircleShapeModifier() = Modifier.background(Color.Red, CircleShape)
