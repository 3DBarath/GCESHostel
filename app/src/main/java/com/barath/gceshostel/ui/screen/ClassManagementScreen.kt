package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.components.PolygonLoader
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel

/**
 * Redesigned Class Management Screen
 * - Admin: Two tabs (Students + Add/Import) with bulk operations
 * - Student: Simple read-only classmates list
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassManagementScreen(
    userId: String,
    userRole: String, // "HEAD", "HEAD_DEPT", or "NONE"
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: ManageUsersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isAdmin = userRole in listOf("HEAD", "HEAD_DEPT", "HEAD_HOSTEL", "MR")

    LaunchedEffect(userId) {
        viewModel.loadStudents(userId)
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            onShowToast(it)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            onShowToast(it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Class Management", style = MaterialTheme.typography.titleLarge)
                        Text(
                            uiState.classInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            if (isAdmin && uiState.selectedTab == 1 && !uiState.isSelectionMode) {
                FloatingActionButton(
                    onClick = { viewModel.setTab(0) },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Add, "Add Students")
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            if (isAdmin) {
                AdminView(
                    userId = userId,
                    uiState = uiState,
                    viewModel = viewModel
                )
            } else {
                StudentView(uiState = uiState)
            }
        }
    }

    // Dialogs
    if (uiState.showPromoteDialog) {
        PromoteYearDialog(
            onDismiss = { viewModel.showPromoteDialog(false) },
            onConfirm = { fromYear, toYear, dept ->
                viewModel.promoteYear(userId, fromYear, toYear, dept)
            }
        )
    }

    if (uiState.showBulkDeleteDialog) {
        BulkDeleteDialog(
            studentCount = uiState.students.size,
            onDismiss = { viewModel.showBulkDeleteDialog(false) },
            onConfirm = {
                viewModel.bulkDeleteByFilter(
                    userId,
                    uiState.filterYear,
                    uiState.filterDept
                )
            }
        )
    }

    // Loading overlay
    if (uiState.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            PolygonLoader(
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun PromoteYearDialog(
    onDismiss: () -> Unit,
    onConfirm: (fromYear: Int, toYear: Int, dept: String?) -> Unit
) {
    var fromYear by remember { mutableStateOf("") }
    var toYear by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Promote Students") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fromYear,
                    onValueChange = { fromYear = it },
                    label = { Text("From Year") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = toYear,
                    onValueChange = { toYear = it },
                    label = { Text("To Year") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = dept,
                    onValueChange = { dept = it.uppercase() },
                    label = { Text("Dept (optional)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        fromYear.toIntOrNull() ?: 1,
                        toYear.toIntOrNull() ?: 2,
                        if (dept.isBlank()) null else dept
                    )
                },
                enabled = fromYear.isNotBlank() && toYear.isNotBlank()
            ) {
                Text("Promote")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun BulkDeleteDialog(
    studentCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm Bulk Delete") },
        text = {
            Text("You are about to delete $studentCount students. This action cannot be undone.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Delete All")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
