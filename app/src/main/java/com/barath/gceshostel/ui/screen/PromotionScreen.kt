package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromotionScreen(
    onNavigateBack: () -> Unit,
    viewModel: ManageUsersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Local state for immediate "Quick Scope" logic
    var targetDept by remember { mutableStateOf("") }
    var isGlobal by remember { mutableStateOf(false) }

    // Logic: If user is HEAD, show "Scope" options.
    // If user is HEAD_DEPT, they are restricted to their own Dept (logic should be in VM/Repo, but UI can reflect it).
    // For now we trust VM to handle HEAD_DEPT restriction, but for HEAD we offer choices.

    val batches = listOf(
        PromotionBatch(1, 2, "1st Year", "2nd Year"),
        PromotionBatch(2, 3, "2nd Year", "3rd Year"),
        PromotionBatch(3, 4, "3rd Year", "4th Year"),
        PromotionBatch(4, 5, "4th Year", "Alumni / Graduate")
    )

    var showConfirmation by remember { mutableStateOf<PromotionBatch?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }
    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Annual Promotion") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.School, null, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(16.dp))
                            Text(
                                "One-Click batch promotion.",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Text(
                            "Select target scope before promoting:",
                            style = MaterialTheme.typography.labelLarge
                        )

                        // Scope Controls
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = targetDept.isBlank(),
                                onClick = { targetDept = "" },
                                label = { Text("All Departments (Global)") },
                                leadingIcon = { if (targetDept.isBlank()) Icon(Icons.Default.Check, null) }
                            )
                            Spacer(Modifier.width(8.dp))
                            // Simple Input for specific dept for now
                            OutlinedTextField(
                                value = targetDept,
                                onValueChange = { targetDept = it.uppercase() },
                                label = { Text("Specific Dept") },
                                placeholder = { Text("e.g. CS") },
                                modifier = Modifier.width(150.dp),
                                singleLine = true
                            )
                        }
                    }
                }
            }

            items(batches) { batch ->
                PromotionCard(
                    batch = batch,
                    targetDept = targetDept,
                    isLoading = uiState.isLoading,
                    onPromote = { showConfirmation = batch }
                )
            }
        }
    }

    if (showConfirmation != null) {
        val batch = showConfirmation!!
        val scopeText = if (targetDept.isBlank()) "ALL DEPARTMENTS" else "DEPT: $targetDept"

        AlertDialog(
            onDismissRequest = { showConfirmation = null },
            icon = { Icon(Icons.Default.TrendingUp, null) },
            title = { Text("Promote ${batch.label}?") },
            text = {
                Text("Are you sure you want to promote ALL students from ${batch.label} to ${batch.nextLabel}?\n\nScope: $scopeText")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val deptToSend = if (targetDept.isBlank()) null else targetDept
                        viewModel.promoteYear(batch.fromYear, batch.toYear, deptToSend)
                        showConfirmation = null
                    }
                ) {
                    Text("Confirm Promotion")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmation = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

data class PromotionBatch(
    val fromYear: Int,
    val toYear: Int,
    val label: String,
    val nextLabel: String
)

@Composable
fun PromotionCard(
    batch: PromotionBatch,
    targetDept: String,
    isLoading: Boolean,
    onPromote: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(batch.label, style = MaterialTheme.typography.titleLarge)
                Text(
                    "to ${batch.nextLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (targetDept.isNotBlank()) {
                    Text(
                        "Scope: $targetDept",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Button(
                onClick = onPromote,
                enabled = !isLoading
            ) {
                Text("Promote")
            }
        }
    }
}
