package com.barath.gceshostel.ui.screen

import android.util.Log
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel
import com.barath.gceshostel.ui.viewmodel.ViewScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDirectoryScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAdd: () -> Unit,
    onNavigateToEdit: (String) -> Unit,
    viewModel: ManageUsersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Derived states
    val isHead = uiState.userRole == "HEAD"
    val selectionMode = uiState.isSelectionMode
    val selectedCount = uiState.selectedStudents.size

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            Log.d("eror", it)
            snackbarHostState.showSnackbar(it, withDismissAction = true)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it, withDismissAction = true)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadStudents()
    }

    Scaffold(
        topBar = {
            if (selectionMode) {
                ContextualTopBar(
                    count = selectedCount,
                    onClear = { viewModel.clearSelection() },
                    onSelectAll = { viewModel.selectAll() },
                    onDelete = { viewModel.showBulkDeleteDialog(true) }
                )
            } else {
                DirectoryTopBar(
                    onBack = onNavigateBack,
                    searchQuery = uiState.searchQuery,
                    onSearchChange = { viewModel.onSearchQueryChanged(it) },
                    isHead = isHead,
                    viewScope = uiState.viewScope,
                    onScopeChange = { viewModel.setScope(it) }
                )
            }
        },
        floatingActionButton = {
            if (!selectionMode) {
                FloatingActionButton(
                    onClick = onNavigateToAdd,
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.Add, "Add Student")
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Filters & Actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Filter Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var deptInput by remember(uiState.filterDept) { mutableStateOf(uiState.filterDept ?: "") }
                    var yearInput by remember(uiState.filterYear) {
                        mutableStateOf(
                            uiState.filterYear?.toString() ?: ""
                        )
                    }

                    OutlinedTextField(
                        value = deptInput,
                        onValueChange = { deptInput = it.uppercase() },
                        label = { Text("Dept") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                    )
                    OutlinedTextField(
                        value = yearInput,
                        onValueChange = { if (it.all { c -> c.isDigit() }) yearInput = it },
                        label = { Text("Year") },
                        modifier = Modifier.weight(0.7f),
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                    )
                    Button(
                        onClick = {
                            val year = yearInput.toIntOrNull()
                            val dept = if (deptInput.isBlank()) null else deptInput
                            viewModel.loadStudents(filterDept = dept, filterYear = year)
                        },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text("Apply")
                    }
                }

                // 2. Active Filter Actions (Only if filters active or items present)
                if ((uiState.filterDept != null || uiState.filterYear != null) && uiState.students.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isHead) {
                            FilledTonalButton(
                                onClick = { viewModel.showBulkDeleteDialog(true) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) {
                                Icon(Icons.Default.Delete, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete All Matches", fontSize = MaterialTheme.typography.bodySmall.fontSize)
                            }
                        }
                    }
                }
            }

            if (uiState.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (uiState.students.isEmpty()) {
                EmptyState(
                    message = if (uiState.searchQuery.isNotBlank()) "No matches found" else "No students found",
                    icon = Icons.Default.PersonOff
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.students, key = { it.id }) { student ->
                        StudentCard(
                            student = student,
                            isSelected = uiState.selectedStudents.contains(student.id),
                            inSelectionMode = selectionMode,
                            onClick = {
                                if (selectionMode) {
                                    viewModel.toggleStudentSelection(student.id)
                                } else {
                                    onNavigateToEdit(student.id)
                                }
                            },
                            onLongClick = {
                                viewModel.toggleStudentSelection(student.id)
                            }
                        )
                    }
                }
            }
        }
    }

    // Dialogs
    if (uiState.showPromoteDialog) {
        PromoteYearDialog(
            onDismiss = { viewModel.showPromoteDialog(false) },
            onConfirm = { from, to, dept -> viewModel.promoteYear(from, to, dept) },
            isHead = isHead
        )
    }

    if (uiState.showBulkDeleteDialog) {
        val deleteCount = if (selectionMode) selectedCount else uiState.students.size
        // If not selection mode, we are deleting the filtered list (potentially dangerous, showing dialog is key)
        // But requirements say "Help me promote/delete class". 
        // If filters are active, we delete/promote based on filters.

        BulkDeleteDialog(
            count = deleteCount,
            isFilterMode = !selectionMode,
            onDismiss = { viewModel.showBulkDeleteDialog(false) },
            onConfirm = {
                if (selectionMode) {
                    viewModel.deleteSelected()
                } else {
                    viewModel.bulkDeleteByFilter(uiState.filterYear, uiState.filterDept)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DirectoryTopBar(
    onBack: () -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    isHead: Boolean,
    viewScope: ViewScope,
    onScopeChange: (ViewScope) -> Unit
) {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(bottom = 8.dp)
    ) {
        TopAppBar(
            title = {
                TextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search students...") },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, "Back")
                }
            },
            actions = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, "Clear")
                    }
                }
            }
        )

        if (isHead) {
            ScopeSwitcher(
                currentScope = viewScope,
                onScopeChange = onScopeChange,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContextualTopBar(
    count: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onDelete: () -> Unit
) {
    TopAppBar(
        title = { Text("$count Selected") },
        navigationIcon = {
            IconButton(onClick = onClear) {
                Icon(Icons.Default.Close, "Close")
            }
        },
        actions = {
            IconButton(onClick = onSelectAll) {
                Icon(Icons.Default.SelectAll, "All")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

@Composable
private fun ScopeSwitcher(
    currentScope: ViewScope,
    onScopeChange: (ViewScope) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ScopeButton(
            text = "My Class",
            isSelected = currentScope == ViewScope.MY_CLASS,
            onClick = { onScopeChange(ViewScope.MY_CLASS) },
            modifier = Modifier.weight(1f)
        )
        ScopeButton(
            text = "All Hostel",
            isSelected = currentScope == ViewScope.GLOBAL,
            onClick = { onScopeChange(ViewScope.GLOBAL) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ScopeButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent
    val contentColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val elevation = if (isSelected) 2.dp else 0.dp

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        shadowElevation = elevation,
        modifier = modifier.height(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StudentCard(
    student: ManagedStudentDTO,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val containerColor = if (isSelected)
        MaterialTheme.colorScheme.primaryContainer
    else
        MaterialTheme.colorScheme.surface

    val borderColor = if (isSelected)
        MaterialTheme.colorScheme.primary
    else
        MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Avatar / Selection Checkbox
            Box(contentAlignment = Alignment.Center) {
                if (isSelected || inSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() } // Checkbox click acts like Item click in selection mode
                    )
                } else {
                    InitialsAvatar(name = student.name, id = student.id)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (student.isProfileComplete) student.name else "(Incomplete Profile)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (student.isProfileComplete) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(
                        alpha = 0.6f
                    )
                )
                Text(
                    text = student.id,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "${student.dept} ${student.year}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                if (student.adminLevel != "NONE" && student.adminLevel != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = student.adminLevel ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InitialsAvatar(name: String, id: String) {
    val displayChar = if (name.isNotBlank()) name.first().uppercaseChar() else id.firstOrNull()?.uppercaseChar() ?: '?'
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = displayChar.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

@Composable
private fun EmptyState(message: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.outline
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PromoteYearDialog(
    onDismiss: () -> Unit,
    onConfirm: (Int, Int, String?) -> Unit,
    isHead: Boolean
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
                if (isHead) {
                    OutlinedTextField(
                        value = dept,
                        onValueChange = { dept = it.uppercase() },
                        label = { Text("Dept (optional)") },
                        placeholder = { Text("Leave empty for ALL") },
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        fromYear.toIntOrNull() ?: 0,
                        toYear.toIntOrNull() ?: 0,
                        if (dept.isBlank()) null else dept
                    )
                },
                enabled = fromYear.isNotBlank() && toYear.isNotBlank()
            ) {
                Text("Promote")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun BulkDeleteDialog(
    count: Int,
    isFilterMode: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isFilterMode) "Delete Filtered Students?" else "Delete $count Students?") },
        text = {
            Text(
                if (isFilterMode)
                    "This will delete ALL students matching the current filters. ($count students). This cannot be undone."
                else
                    "This action cannot be undone. These students will be permanently removed."
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
