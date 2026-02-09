package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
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
fun EditStudentScreen(
    studentId: String, // Changed from regNo to studentId for reliable updates
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: ManageUsersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Local state for form - initialized from student
    var year by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var isInitialized by remember { mutableStateOf(false) }

    val student = remember(uiState.students, studentId) {
        uiState.students.find { it.id == studentId }
    }

    // Initialize state once when student is found
    LaunchedEffect(student) {
        if (student != null && !isInitialized) {
            year = student.year.toString()
            dept = student.dept
            gender = student.gender
            isInitialized = true
        } else if (student == null && uiState.students.isNotEmpty() && !uiState.isLoading) {
            // Only show error if list is loaded (and not currently loading) but student not found
            onShowToast("Student not found.")
            onNavigateBack()
        }
    }

    // Fetch data if list is empty (e.g. deep link or fresh VM)
    LaunchedEffect(Unit) {
        if (uiState.students.isEmpty()) {
            viewModel.searchStudents(studentId)
        }
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            onShowToast("Updated successfully")
            viewModel.clearMessages()
            onNavigateBack()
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
                title = { Text(if (student != null) "Edit ${student.id}" else "Edit Student") },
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
        if (isInitialized) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = year,
                            onValueChange = { year = it },
                            label = { Text("Year") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = dept,
                            onValueChange = { dept = it.uppercase() },
                            label = { Text("Department") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        // Gender Selection
                        Text(
                            "Gender",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val genders = listOf("MALE", "FEMALE")
                            genders.forEach { option ->
                                val selected = gender == option
                                FilterChip(
                                    selected = selected,
                                    onClick = { gender = option },
                                    label = { Text(option.lowercase().replaceFirstChar { it.uppercase() }) },
                                    leadingIcon = {
                                        if (selected) {
                                            Icon(Icons.Default.VerifiedUser, null, Modifier.size(16.dp))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Validation Logic
                        val isYearValid = year.toIntOrNull() in 1..5
                        val isDeptValid = dept.isNotBlank() && dept.length in 2..10

                        if (!isYearValid && year.isNotBlank()) {
                            Text(
                                "Year must be between 1 and 5",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        // Role Selection (Only for HEAD)
                        val isHead = uiState.userRole == "HEAD"
                        var selectedRole by remember { mutableStateOf("NONE") }

                        // Initialize role when student loads
                        LaunchedEffect(student) {
                            if (student != null) {
                                selectedRole = student.adminLevel ?: "NONE"
                            }
                        }

                        if (isHead) {
                            Text(
                                "Role Management",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = null
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    val roles = listOf("NONE", "HEAD_DEPT", "NORMAL")
                                    roles.forEach { role ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            RadioButton(
                                                selected = selectedRole == role,
                                                onClick = { selectedRole = role }
                                            )
                                            Text(
                                                text = when (role) {
                                                    "NONE" -> "Student (None)"
                                                    "HEAD_DEPT" -> "Dept Rep (HEAD_DEPT)"
                                                    "NORMAL" -> "Normal"
                                                    else -> role
                                                },
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                // Double check validation
                                val safeYear = year.toIntOrNull()
                                if (safeYear == null || safeYear !in 1..5) {
                                    onShowToast("Invalid Year: Must be 1-5")
                                    return@Button
                                }
                                if (dept.isBlank()) {
                                    onShowToast("Department cannot be empty")
                                    return@Button
                                }

                                // Update Details
                                viewModel.updateStudent(
                                    targetId = studentId,
                                    newYear = safeYear,
                                    newDept = dept.trim(),
                                    newGender = gender
                                )

                                // Update Role if changed and user is HEAD
                                if (isHead && student != null && selectedRole != student.adminLevel) {
                                    try {
                                        val enumRole = com.barath.common.data.AdminLevel.valueOf(selectedRole)
                                        // Chain it: We launch this in parallel or ideally, VM should handle this atomic-ish
                                        viewModel.updateUserRole(studentId, enumRole)
                                    } catch (e: Exception) {
                                        onShowToast("Invalid Role Selected")
                                    }
                                }
                            },
                            enabled = !uiState.isLoading && isYearValid && isDeptValid,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Saving...")
                            } else {
                                Icon(Icons.Default.Save, "Save", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Save Changes")
                            }
                        }
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }
}
