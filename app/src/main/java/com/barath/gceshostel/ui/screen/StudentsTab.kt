package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.common.data.AdminLevel
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.ui.components.BulkDisableClassDialog
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryUiState
import com.barath.gceshostel.ui.viewmodel.StudentDirectoryViewModel
import com.barath.gceshostel.ui.viewmodel.ViewScope

@Composable
fun StudentsTab(
    userId: String,
    uiState: StudentDirectoryUiState,
    viewModel: StudentDirectoryViewModel,
    isHead: Boolean,
    onEditStudent: (String) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                var deptInput by remember { mutableStateOf("") }
                var yearInput by remember { mutableStateOf("") }

                OutlinedTextField(
                    value = deptInput,
                    onValueChange = { deptInput = it.uppercase() },
                    label = { Text("Dept") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = yearInput,
                    onValueChange = { yearInput = it },
                    label = { Text("Year") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                LoadingButton(
                    onClick = {
                        viewModel.updateFilters(
                            if (deptInput.isBlank()) null else deptInput,
                            yearInput.toIntOrNull()
                        )
                    },
                    modifier = Modifier.align(Alignment.CenterVertically),
                    loading = uiState.isLoading
                ) {
                    Text("Apply")
                }
            }


            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = { viewModel.onSearchQueryChanged(it) },
                label = { Text("Search RegNo/Name") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true
            )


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
                if (isHead) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (uiState.viewScope == ViewScope.GLOBAL) "My Hostel" else "My Class",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Switch(
                            checked = uiState.viewScope == ViewScope.GLOBAL,
                            onCheckedChange = { isGlobal ->
                                viewModel.setScope(if (isGlobal) ViewScope.GLOBAL else ViewScope.MY_CLASS)
                            },
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }

                if (uiState.students.isNotEmpty() && isHead) {
                    TextButton(onClick = {
                        if (uiState.isSelectionMode) {
                            viewModel.clearSelection()
                        } else {
                            viewModel.selectAll()
                        }
                    }) {
                        Text(if (uiState.isSelectionMode) "Clear" else "Select All")
                    }
                }
            }


            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(
                    items = uiState.students,
                    key = { it.id }
                ) { student ->
                    StudentItemWithCheckbox(
                        student = student,
                        isSelected = uiState.selectedStudents.contains(student.id),
                        onToggleSelection = {
                            if (isHead) viewModel.toggleStudentSelection(student.id)
                        },
                        onEdit = if (isHead) {
                            { onEditStudent(student.id) }
                        } else null
                    )
                }
            }
        }


        val showDeleteOption = uiState.userRole == "DEV_ADMIN" || uiState.userRole == "STAFF"
        if (uiState.isSelectionMode && uiState.selectedStudents.isNotEmpty() && isHead && showDeleteOption) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${uiState.selectedStudents.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    com.barath.gceshostel.ui.components.LoadingButton(
                        onClick = { viewModel.deleteSelected() },
                        loading = uiState.isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete Selected")
                    }
                }
            }
        }


        if (uiState.showBulkDisableClassDialog) {
            BulkDisableClassDialog(
                initialDept = uiState.filterDept,
                initialYear = uiState.filterYear,
                isLoading = uiState.isLoading,
                onDismiss = { viewModel.showBulkDisableClassDialog(false) },
                onConfirm = { dept, year, enabled, option, date, reason ->
                    viewModel.disableClass(dept, year, enabled, option, date, reason)
                    viewModel.showBulkDisableClassDialog(false)
                }
            )
        }
    }
}

@Composable
private fun StudentItemWithCheckbox(
    student: ManagedStudentDTO,
    isSelected: Boolean,
    onToggleSelection: () -> Unit,
    onEdit: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelection() }
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            ) {
                Text(
                    student.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium
                )
                val displayId = com.barath.gceshostel.ui.util.formatDisplayId(student.registerNumber, student.id)
                if (displayId.isNotBlank()) {
                    Text(
                        displayId,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(student.dept, style = MaterialTheme.typography.labelSmall)
                Text("Year ${student.year}", style = MaterialTheme.typography.labelSmall)


                val level = AdminLevel.fromString(student.adminLevel ?: "")
                if (level != AdminLevel.NONE) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = when (level) {
                            AdminLevel.HEAD, AdminLevel.DEV_ADMIN -> MaterialTheme.colorScheme.tertiaryContainer
                            AdminLevel.HEAD_DEPT -> MaterialTheme.colorScheme.primaryContainer
                            AdminLevel.NORMAL -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.padding(vertical = 2.dp)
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

                if (!student.isProfileComplete) {
                    Text(
                        "Incomplete",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (onEdit != null) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Edit, "Edit", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}


