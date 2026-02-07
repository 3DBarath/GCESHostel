package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.ui.viewmodel.ManageUsersUiState
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel

@Composable
fun StudentsTab(
    userId: String,
    uiState: ManageUsersUiState,
    viewModel: ManageUsersViewModel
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
                            userId,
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
                value = uiState.searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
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
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onPrimaryContainer) // Suggesting change, or stick to primary. Green was usually success. Primary is safe.
                        // Actually original was Green. Primary is Blue/Pink. Maybe Secondary (Teal/Purple) is better?
                        // Let's use Secondary for "Action".
                    ) {
                        Icon(Icons.Default.KeyboardArrowUp, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Promote Year")
                    }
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
                if (uiState.students.isNotEmpty()) {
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
            val filteredStudents = remember(uiState.students, uiState.searchQuery) {
                if (uiState.searchQuery.isBlank()) {
                    uiState.students
                } else {
                    uiState.students.filter {
                        it.id.contains(uiState.searchQuery, ignoreCase = true) ||
                                it.name.contains(uiState.searchQuery, ignoreCase = true)
                    }
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(
                    items = filteredStudents,
                    key = { it.id }  // Stable key
                ) { student ->
                    StudentItemWithCheckbox(
                        student = student,
                        isSelected = uiState.selectedStudents.contains(student.id),
                        onToggleSelection = { viewModel.toggleStudentSelection(student.id) }
                    )
                }
            }
        }

        // Bottom action bar for selected students
        if (uiState.isSelectionMode && uiState.selectedStudents.isNotEmpty()) {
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
                        onClick = { viewModel.deleteSelected(userId) },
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
    onToggleSelection: () -> Unit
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
                if (!student.isProfileComplete) {
                    Text(
                        "Incomplete",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
