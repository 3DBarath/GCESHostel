package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun AdminView(
    userId: String,
    uiState: com.barath.gceshostel.ui.viewmodel.ManageUsersUiState,
    viewModel: ManageUsersViewModel
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Segmented control tabs
        TabRow(
            selectedTabIndex = uiState.selectedTab,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(
                selected = uiState.selectedTab == 0,
                onClick = { viewModel.setTab(0) },
                text = { Text("Add / Import") }
            )
            Tab(
                selected = uiState.selectedTab == 1,
                onClick = { viewModel.setTab(1) },
                text = { Text("Students") }
            )
        }

        // Tab content
        when (uiState.selectedTab) {
            0 -> AddImportTab(
                userId = userId,
                isLoading = uiState.isLoading,
                viewModel = viewModel
            )

            1 -> StudentsTab(
                userId = userId,
                uiState = uiState,
                viewModel = viewModel
            )
        }
    }
}

@Composable
private fun StudentView(uiState: com.barath.gceshostel.ui.viewmodel.ManageUsersUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            "My Classmates",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // Simple list
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(16.dp)
        ) {
            items(
                items = uiState.students,
                key = { it.id }  // Stable key for better performance
            ) { student ->
                StudentItemSimple(student)
            }
        }
    }
}

@Composable
private fun StudentItemSimple(student: ManagedStudentDTO) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    student.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    student.id,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(student.dept, style = MaterialTheme.typography.labelSmall)
                Text("Year ${student.year}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun StudentsTab(
    userId: String,
    uiState: com.barath.gceshostel.ui.viewmodel.ManageUsersUiState,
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

@Composable
private fun AddImportTab(
    userId: String,
    isLoading: Boolean,
    viewModel: ManageUsersViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                "Add Students",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Single add
        item {
            var regnoInput by remember { mutableStateOf("") }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Add Single Student",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = regnoInput,
                        onValueChange = { regnoInput = it.uppercase() },
                        label = { Text("Register Number") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            viewModel.addStudent(userId, regnoInput.trim())
                            regnoInput = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoading && regnoInput.isNotBlank()
                    ) {
                        Text("Add Student")
                    }
                }
            }
        }

        // Bulk add
        item {
            var startReg by remember { mutableStateOf("") }
            var endReg by remember { mutableStateOf("") }
            var dept by remember { mutableStateOf("") }
            var year by remember { mutableStateOf("") }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bulk Add Range", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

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
                            label = { Text("Dept") },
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

                    // Gender info display (read-only)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Gender: ${if (uiState.userGender == "MALE") "Male" else "Female"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "(from your profile)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = {
                            viewModel.addBundleStudent(
                                userId,
                                startReg.trim(),
                                endReg.trim(),
                                dept.trim(),
                                year.toIntOrNull() ?: 1,
                                uiState.userGender // Use gender from user profile
                            )
                            startReg = ""
                            endReg = ""
                            dept = ""
                            year = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoading && startReg.isNotBlank() && endReg.isNotBlank() && dept.isNotBlank() && year.isNotBlank()
                    ) {
                        Text("Add Bulk")
                    }
                }
            }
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
