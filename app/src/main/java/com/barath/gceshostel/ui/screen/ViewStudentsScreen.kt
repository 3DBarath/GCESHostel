package com.barath.gceshostel.ui.screen

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewStudentsScreen(
    userId: String,
    onNavigateBack: () -> Unit,
    onNavigateToAdd: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: StudentDirectoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf<ManagedStudentDTO?>(null) }

    LaunchedEffect(userId) {
        viewModel.loadStudents()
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
            Log.d("Error", it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("View Students", style = MaterialTheme.typography.titleLarge)
                        Text(
                            uiState.classInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            val showAddOption = uiState.userRole == "DEV_ADMIN" || uiState.userRole == "STAFF"
            if (showAddOption) {
                FloatingActionButton(
                    onClick = onNavigateToAdd,
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Icon(Icons.Default.Add, "Add Student")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Filters (HEAD Only)", style = MaterialTheme.typography.labelSmall)
                        if (uiState.filterDept != null || uiState.filterYear != null) {
                            TextButton(
                                onClick = { viewModel.updateFilters(null, null) },
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("Clear Filters", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    var filterDeptInput by remember { mutableStateOf("") }
                    var filterYearInput by remember { mutableStateOf("") }
                    val focusManager = LocalFocusManager.current

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = filterDeptInput,
                            onValueChange = { filterDeptInput = it.uppercase() },
                            label = { Text("Dept") },
                            placeholder = { Text("CS") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            enabled = !uiState.isLoading,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) })
                        )
                        OutlinedTextField(
                            value = filterYearInput,
                            onValueChange = { filterYearInput = it },
                            label = { Text("Year") },
                            placeholder = { Text("1") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            enabled = !uiState.isLoading,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                focusManager.clearFocus()
                                val y = filterYearInput.toIntOrNull()
                                val d = if (filterDeptInput.isBlank()) null else filterDeptInput
                                viewModel.updateFilters(d, y)
                            })
                        )
                        LoadingButton(
                            onClick = {
                                val y = filterYearInput.toIntOrNull()
                                val d = if (filterDeptInput.isBlank()) null else filterDeptInput
                                viewModel.updateFilters(d, y)
                            },
                            modifier = Modifier.align(Alignment.CenterVertically),
                            enabled = !uiState.isLoading,
                            loading = uiState.isLoading
                        ) {
                            Text("Apply")
                        }
                    }


                    }
                }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = uiState.filterVerified == null,
                    onClick = {
                        viewModel.updateFilters(
                            uiState.filterDept,
                            uiState.filterYear,
                            null
                        )
                    },
                    label = { Text("All") }
                )
                FilterChip(
                    selected = uiState.filterVerified == true,
                    onClick = {
                        viewModel.updateFilters(
                            uiState.filterDept,
                            uiState.filterYear,
                            true
                        )
                    },
                    label = { Text("Confirmed") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
                FilterChip(
                    selected = uiState.filterVerified == false,
                    onClick = {
                        viewModel.updateFilters(
                            uiState.filterDept,
                            uiState.filterYear,
                            false
                        )
                    },
                    label = { Text("Pending") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Students (${uiState.students.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (uiState.students.isEmpty() && !uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No students found. Use the + button to add students.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        items = uiState.students,
                        key = { it.id }
                    ) { student ->
                        val showDeleteOption = uiState.userRole == "DEV_ADMIN" || uiState.userRole == "STAFF"
                        StudentItem(
                            student = student,
                            onDelete = remember(student.id) { { showDeleteDialog = student } },
                            enabled = !uiState.isLoading,
                            showDeleteOption = showDeleteOption
                        )
                    }
                }
            }
        }
    }

    showDeleteDialog?.let { targetStudent ->
        val displayIdentifier = com.barath.gceshostel.ui.util.formatDisplayId(targetStudent.registerNumber, targetStudent.name).ifEmpty { targetStudent.name }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("Remove Student") },
            text = { Text("Are you sure you want to remove student $displayIdentifier? They will be logged out immediately.") },
            confirmButton = {
                LoadingButton(
                    onClick = {
                        viewModel.removeStudent(targetStudent.id)
                        showDeleteDialog = null
                    },
                    loading = uiState.isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = null }) {
                    Text("Cancel")
                }
            }
        )
    }


    if (uiState.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun StudentItem(
    student: ManagedStudentDTO,
    onDelete: () -> Unit,
    enabled: Boolean,
    showDeleteOption: Boolean = true
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            RoundedCornerShape(8.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column {
                    val displayId = com.barath.gceshostel.ui.util.formatDisplayId(student.registerNumber, student.id)
                    if (displayId.isNotBlank()) {
                        Text(
                            displayId,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (student.isProfileComplete) student.name else "(Pending Name)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (student.isProfileComplete)
                                MaterialTheme.colorScheme.onSurfaceVariant
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            fontStyle = if (!student.isProfileComplete)
                                androidx.compose.ui.text.font.FontStyle.Italic
                            else
                                androidx.compose.ui.text.font.FontStyle.Normal
                        )


                        val level = AdminLevel.fromString(student.adminLevel ?: "")
                        if (level != AdminLevel.NONE) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = when (level) {
                                    AdminLevel.HEAD, AdminLevel.DEV_ADMIN -> MaterialTheme.colorScheme.tertiaryContainer
                                    AdminLevel.HEAD_DEPT -> MaterialTheme.colorScheme.primaryContainer
                                    AdminLevel.NORMAL -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = level.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when (level) {
                                        AdminLevel.HEAD, AdminLevel.DEV_ADMIN -> MaterialTheme.colorScheme.onTertiaryContainer
                                        AdminLevel.HEAD_DEPT -> MaterialTheme.colorScheme.onPrimaryContainer
                                        AdminLevel.NORMAL -> MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (student.attendance) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (student.isVerified) 
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            else 
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp, 
                                if (student.isVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text(
                                text = if (student.isVerified) "✓ CONFIRMED" else "⚠ PENDING",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (student.isVerified) 
                                    MaterialTheme.colorScheme.onPrimaryContainer 
                                else 
                                    MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            "Off-duty",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                }
            }


            if (showDeleteOption) {
                IconButton(
                    onClick = onDelete,
                    enabled = enabled
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
