package com.barath.gceshostel.ui.screen

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.ManagedStudentDTO
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageUsersScreen(
    userId: String,
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: ManageUsersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var regnoInput by remember { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf<String?>(null) }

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
            Log.d("Error", it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Manage Class", style = MaterialTheme.typography.titleLarge)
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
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
            // TABS for Add Mode
            var selectedTab by remember { mutableStateOf(0) }
            val tabs = listOf("Single Add", "Bulk Add")

            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }
            
            if (selectedTab == 0) {
                // SINGLE ADD
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = regnoInput,
                            onValueChange = { regnoInput = it.uppercase() },
                            label = { Text("Enter Reg No") },
                            placeholder = { Text("e.g., 1RV21CS001") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            enabled = !uiState.isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        Button(
                            onClick = {
                                if (regnoInput.isNotBlank()) {
                                    viewModel.addStudent(userId, regnoInput.trim())
                                    regnoInput = ""
                                }
                            },
                            enabled = !uiState.isLoading && regnoInput.isNotBlank(),
                            modifier = Modifier.height(56.dp)
                        ) {
                            Icon(Icons.Default.Add, "Add", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            } else {
                // BULK ADD
                BulkAddSection(
                    isLoading = uiState.isLoading,
                    onBulkAdd = { start, end, dept, year, gender ->
                        viewModel.addBundleStudent(userId, start, end, dept, year, gender)
                    }
                )
            }
            
            // FILTERS
            Card(
                modifier = Modifier.fillMaxWidth(),
                 colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.5f)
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
                                 onClick = { viewModel.loadStudents(userId, null, null) },
                                 contentPadding = PaddingValues(horizontal = 8.dp)
                             ) {
                                 Text("Clear Filters", style = MaterialTheme.typography.labelSmall)
                             }
                         }
                     }
                     
                     var filterDeptInput by remember { mutableStateOf("") }
                     var filterYearInput by remember { mutableStateOf("") }
                     
                     Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                         OutlinedTextField(
                             value = filterDeptInput,
                             onValueChange = { filterDeptInput = it.uppercase() },
                             label = { Text("Dept") },
                             placeholder = { Text("CS") },
                             modifier = Modifier.weight(1f),
                             singleLine = true,
                             enabled = !uiState.isLoading
                         )
                         OutlinedTextField(
                             value = filterYearInput,
                             onValueChange = { filterYearInput = it },
                             label = { Text("Year") },
                             placeholder = { Text("1") },
                             modifier = Modifier.weight(1f),
                             singleLine = true,
                             enabled = !uiState.isLoading
                         )
                         Button(
                             onClick = { 
                                 val y = filterYearInput.toIntOrNull()
                                 val d = if (filterDeptInput.isBlank()) null else filterDeptInput
                                 viewModel.loadStudents(userId, d, y)
                             },
                             modifier = Modifier.align(Alignment.CenterVertically),
                             enabled = !uiState.isLoading
                         ) {
                             Text("Apply")
                         }
                     }
                     
                     // Show active filters
                     if (uiState.filterDept != null || uiState.filterYear != null) {
                         Text(
                             "Active: ${uiState.filterDept ?: "All"} - Year ${uiState.filterYear ?: "All"}",
                             style = MaterialTheme.typography.bodySmall,
                             color = MaterialTheme.colorScheme.primary,
                             modifier = Modifier.padding(top = 4.dp)
                         )
                     }
                 }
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
                        "No students yet. Add students using RegNo above.",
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
                        StudentItem(
                            student = student,
                            onDelete = { showDeleteDialog = student.id },
                            enabled = !uiState.isLoading
                        )
                    }
                }
            }
        }
    }

    showDeleteDialog?.let { regno ->
        AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("Remove Student") },
            text = { Text("Are you sure you want to remove student $regno? They will be logged out immediately.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeStudent(userId, regno)
                        showDeleteDialog = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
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
    
    // Loading overlay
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
    enabled: Boolean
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
                    Text(
                        student.id,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                }
            }

            // Delete Button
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

@Composable
fun BulkAddSection(
    isLoading: Boolean,
    onBulkAdd: (start: String, end: String, dept: String, year: Int, gender: String) -> Unit
) {
    var startReg by remember { mutableStateOf("") }
    var endReg by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("MALE") } // Default

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Bulk Add Range", style = MaterialTheme.typography.titleSmall)
            
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = startReg,
                    onValueChange = { startReg = it },
                    label = { Text("Start RegNo") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = endReg,
                    onValueChange = { endReg = it },
                    label = { Text("End RegNo") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
            
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dept,
                    onValueChange = { dept = it.uppercase() },
                    label = { Text("Dept (CS)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it },
                    label = { Text("Year (1-4)") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            }
            
             // Simple Gender Toggle for now
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Gender: ")
                RadioButton(selected = gender == "MALE", onClick = { gender = "MALE" })
                Text("Male")
                RadioButton(selected = gender == "FEMALE", onClick = { gender = "FEMALE" })
                Text("Female")
            }

            Button(
                onClick = {
                    onBulkAdd(startReg.trim(), endReg.trim(), dept.trim(), year.toIntOrNull() ?: 1, gender)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading && startReg.isNotBlank() && endReg.isNotBlank() && dept.isNotBlank() && year.isNotBlank()
            ) {
                Text("Add Bundle")
            }
        }
    }
}
