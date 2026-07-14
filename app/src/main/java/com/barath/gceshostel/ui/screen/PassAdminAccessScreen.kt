package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.viewmodel.TransferAdminViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassAdminAccessScreen(
    onNavigateBack: () -> Unit,
    onTransferComplete: () -> Unit,
    viewModel: TransferAdminViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val targetIdError by viewModel.targetIdError.collectAsStateWithLifecycle()
    var targetRegNo by remember { mutableStateOf(TextFieldValue("")) }
    var confirmText by remember { mutableStateOf(TextFieldValue("")) }

    LaunchedEffect(uiState) {
        if (uiState is UiState.Success) {
            onTransferComplete()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pass Admin Access") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp)
                    )
                    Column {
                        Text(
                            "⚠️ Critical Action",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "You will lose all HEAD privileges and be demoted to NONE. The target user will become the new HEAD.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "This action is IRREVERSIBLE and you will be LOGGED OUT.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }


            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Requirements:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("✓ Target must be in your hostel (same gender)", style = MaterialTheme.typography.bodySmall)
                    Text("✓ Target cannot be an existing HEAD", style = MaterialTheme.typography.bodySmall)
                    Text("✓ Cannot transfer to yourself", style = MaterialTheme.typography.bodySmall)
                }
            }


            OutlinedTextField(
                value = targetRegNo,
                onValueChange = { 
                    targetRegNo = it
                    viewModel.clearTargetIdError()
                },
                label = { Text("Target User Registration Number") },
                placeholder = { Text("e.g., 6GB21CS001") },
                modifier = Modifier.fillMaxWidth(),
                enabled = uiState !is UiState.Loading,
                singleLine = true,
                isError = targetIdError != null,
                supportingText = {
                    targetIdError?.let {
                        Text(it)
                    }
                }
            )


            OutlinedTextField(
                value = confirmText,
                onValueChange = { confirmText = it },
                label = { Text("Type: TRANSFER ADMIN ACCESS") },
                placeholder = { Text("TRANSFER ADMIN ACCESS") },
                modifier = Modifier.fillMaxWidth(),
                enabled = uiState !is UiState.Loading,
                singleLine = true,
                isError = confirmText.text.isNotEmpty() && confirmText.text != "TRANSFER ADMIN ACCESS"
            )


            val errorMessage = (uiState as? UiState.Error)?.message
            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            Spacer(Modifier.weight(1f))


            val isLoading = uiState is UiState.Loading
            Button(
                onClick = {
                    viewModel.transferAdminAccess(
                        targetUserId = targetRegNo.text,
                        confirmation = confirmText.text
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading &&
                        targetRegNo.text.isNotBlank() &&
                        confirmText.text == "TRANSFER ADMIN ACCESS",
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onError
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (isLoading) "Transferring..." else "Transfer Admin Access",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

}
