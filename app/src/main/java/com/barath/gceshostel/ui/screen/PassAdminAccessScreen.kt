package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.barath.gceshostel.ui.viewmodel.TransferAdminViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassAdminAccessScreen(
    onNavigateBack: () -> Unit,
    onTransferComplete: () -> Unit,
    viewModel: TransferAdminViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var targetRegNo by remember { mutableStateOf(TextFieldValue("")) }
    var confirmText by remember { mutableStateOf(TextFieldValue("")) }
    var showWarningDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.transferSuccess) {
        if (uiState.transferSuccess) {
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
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
            // Warning Card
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

            // Requirements Card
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

            // Target User Input
            OutlinedTextField(
                value = targetRegNo,
                onValueChange = { targetRegNo = it },
                label = { Text("Target User Registration Number") },
                placeholder = { Text("e.g., 6GB21CS001") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading,
                singleLine = true,
                isError = uiState.targetIdError != null,
                supportingText = {
                    uiState.targetIdError?.let {
                        Text(it)
                    }
                }
            )

            // Confirmation Text Input
            OutlinedTextField(
                value = confirmText,
                onValueChange = { confirmText = it },
                label = { Text("Type: TRANSFER ADMIN ACCESS") },
                placeholder = { Text("TRANSFER ADMIN ACCESS") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading,
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (confirmText.text == "TRANSFER ADMIN ACCESS")
                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            )

            // Error Message
            uiState.error?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.weight(1f))

            // Transfer Button
            Button(
                onClick = { showWarningDialog = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading &&
                        targetRegNo.text.isNotBlank() &&
                        confirmText.text == "TRANSFER ADMIN ACCESS",
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onError
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (uiState.isLoading) "Transferring..." else "Transfer Admin Access",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // Final confirmation dialog
    if (showWarningDialog) {
        AlertDialog(
            onDismissRequest = { showWarningDialog = false },
            icon = { Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Final Confirmation") },
            text = {
                Text(
                    "Are you ABSOLUTELY SURE you want to transfer HEAD privileges to ${targetRegNo.text}?\n\n" +
                            "You will be demoted to NONE and logged out immediately."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWarningDialog = false
                        viewModel.transferAdminAccess(
                            targetUserId = targetRegNo.text,
                            confirmation = confirmText.text
                        )
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("YES, TRANSFER", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWarningDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
