package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.barath.gceshostel.BuildConfig
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleUiState
import com.barath.gceshostel.ui.viewmodel.DeveloperConsoleViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperConsoleScreen(
    onNavigateBack: () -> Unit,
    viewModel: DeveloperConsoleViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var minVersionInput by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Update Minimum Required App Version",
                style = MaterialTheme.typography.titleLarge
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
