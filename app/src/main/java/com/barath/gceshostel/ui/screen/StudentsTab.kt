package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.ui.viewmodel.ManageUsersUiState
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel
import com.barath.gceshostel.ui.viewmodel.ViewScope

@Composable
fun StudentsTab(
    userId: String,
    uiState: ManageUsersUiState,
    viewModel: ManageUsersViewModel,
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
            // Filters row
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
                Button(
                    onClick = {
                        viewModel.loadStudents(
                            // userId argument is ignored by Refactored VM loadStudents
                            // But we should check if VM definition still has it.
                            // I updated loadStudents to NOT have userId in refactor step 151
                            // But previous view_file of VM showed line 182-198 with headUserId.
                            // Wait, I updated loadStudents via multi_replace in step 171.
                            // Let's assume VM signature is updated.
                            // However, calls here might still be using old signature if I didn't update them.
                            // VM code has `loadStudents(filterDept, filterYear)`.
                            // So `userId` here is extra.
                            // But I need to conform to existing code or update this call.
                            // I'll update it to match VM signature.
                            if (deptInput.isBlank()) null else deptInput,
                            yearInput.toIntOrNull()
                        )
                    },
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Text("Apply")
                }
            }

            // Search
            OutlinedTextField(
                value = uiState.searchQuery, // Use state value
                onValueChange = { viewModel.searchStudents(it) }, // Use ViewModel method
                label = { Text("Search RegNo/Name") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true
            )

            // Bulk actions row
            if (uiState.filterYear != null || uiState.filterDept != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.showPromoteDialog(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Icon(Icons.Default.KeyboardArrowUp, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Promote Year")
                    }
                    if (isHead) { // Only HEAD can bulk delete
                        Button(
                            onClick = { viewModel.showBulkDeleteDialog(true) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }
                }
            }

            // Student count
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

                if (uiState.students.isNotEmpty() && isHead) { // Selection allowed only for HEAD (for delete)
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

            // Student list
            // Search is handled by VM now (server side for HEAD), or filtering local list?
            // If HEAD, search query triggers VM search. uiState.students updates.
            // So we don't need local filtering if VM handles it?
            // But VM `searchStudents` updates `uiState.students`.
            // So `uiState.students` Is already the result.
            // But if `StudentsTab` also filters...
            // Previous code: `filteredStudents = remember(uiState.students, uiState.searchQuery)`
            // This implies local filtering.
            // If we use Backend Search, then `uiState.students` already contains matched results.
            // If we keep local filtering, it might be redundant or conflicting.
            // I'll rely on `uiState.students` directly.

            // Edit Dialog removed, using navigation instead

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

        // Bottom action bar for selected students
        if (uiState.isSelectionMode && uiState.selectedStudents.isNotEmpty() && isHead) {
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
                    Button(
                        onClick = { viewModel.deleteSelected() }, // Removed userId arg
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete Selected")
                    }
                }
            }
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
                Text(
                    student.id,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(student.dept, style = MaterialTheme.typography.labelSmall)
                Text("Year ${student.year}", style = MaterialTheme.typography.labelSmall)

                // Admin badge
                if (student.adminLevel != null && student.adminLevel != "NONE") {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = when (student.adminLevel) {
                            "HEAD" -> Color(0xFFFFD700).copy(alpha = 0.3f) // Gold
                            "HEAD_DEPT" -> Color(0xFF2196F3).copy(alpha = 0.3f) // Blue
                            "NORMAL" -> Color(0xFF009688).copy(alpha = 0.3f) // Teal
                            else -> Color.Gray.copy(alpha = 0.3f)
                        },
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = student.adminLevel ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when (student.adminLevel) {
                                "HEAD" -> Color(0xFFB8860B) // Dark gold
                                "HEAD_DEPT" -> Color(0xFF1976D2) // Dark blue
                                "NORMAL" -> Color(0xFF00796B) // Dark teal
                                else -> Color.DarkGray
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


