package com.barath.gceshostel.ui.screen

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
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
fun AddStudentScreen(
    userId: String,
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: ManageUsersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var regnoInput by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            onShowToast(it)
            viewModel.clearMessages()
            // Navigate back after successful add
            onNavigateBack()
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
                title = { Text("Add Student") },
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
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Add Individual Student",
                            style = MaterialTheme.typography.titleMedium
                        )

                        OutlinedTextField(
                            value = regnoInput,
                            onValueChange = { regnoInput = it.uppercase() },
                            label = { Text("Registration Number") },
                            placeholder = { Text("e.g., 23CS501") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            enabled = !uiState.isLoading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                        
                        // HEAD-Only Fields
                        var deptInput by remember { mutableStateOf("") }
                        var yearInput by remember { mutableStateOf("") }
                        var genderInput by remember { mutableStateOf("MALE") }
                        
                        // Check if HEAD
                        val isHead = uiState.userRole == "HEAD"
                        
                        if (isHead) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    singleLine = true,
                                    placeholder = { Text("1-4") }
                                )
                            }
                            
                             Row(
                                 Modifier.fillMaxWidth(), 
                                 verticalAlignment = Alignment.CenterVertically, 
                                 horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                               listOf("MALE", "FEMALE").forEach { option ->
                                   val selected = genderInput == option
                                   FilterChip(
                                       selected = selected,
                                       onClick = { genderInput = option },
                                       label = { Text(option) },
                                       leadingIcon = {
                                           if (selected) Icon(Icons.Default.VerifiedUser, null, Modifier.size(16.dp))
                                       }
                                   )
                               }
                            }
                        } else {
                            // Non-HEAD context info
                            Text(
                                "Adding to your class: ${uiState.classInfo}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = {
                                if (regnoInput.isNotBlank()) {
                                    if (isHead) {
                                         val y = yearInput.toIntOrNull() ?: 1
                                         viewModel.addSingleStudentWithDetails(regnoInput.trim(), deptInput.trim(), y, genderInput)
                                    } else {
                                         viewModel.addStudent(regnoInput.trim())
                                    }
                                    regnoInput = ""
                                }
                            },
                            enabled = !uiState.isLoading && regnoInput.isNotBlank() && (!isHead || (deptInput.isNotBlank() && yearInput.isNotBlank())),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, "Add", modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Add Student")
                        }
                    }
                }
            } else {
                // BULK ADD
                AddStudentBulkSection(
                    isLoading = uiState.isLoading,
                    onBulkAdd = { start: String, end: String, dept: String, year: Int, gender: String ->
                        viewModel.addBundleStudent(start, end, dept, year, gender)
                    }
                )
            }
        }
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
private fun AddStudentBulkSection(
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
                    singleLine = true,
                    enabled = !isLoading
                )
                OutlinedTextField(
                    value = endReg,
                    onValueChange = { endReg = it },
                    label = { Text("End RegNo") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !isLoading
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dept,
                    onValueChange = { dept = it.uppercase() },
                    label = { Text("Dept") },
                    placeholder = { Text("CS") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !isLoading
                )
                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it },
                    label = { Text("Year") },
                    placeholder = { Text("1-4") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !isLoading
                )
            }

            // Simple Gender Toggle for now
            Row(
                 Modifier.fillMaxWidth().height(48.dp), 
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
            
            // Validation
            val isYearValid = year.toIntOrNull() in 1..4 // Usually freshers 1-4
            val isDeptValid = dept.isNotBlank() && dept.length >= 2

            Button(
                onClick = {
                    val safeYear = year.toIntOrNull() ?: 1
                    onBulkAdd(startReg.trim(), endReg.trim(), dept.trim(), safeYear, gender)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading && startReg.isNotBlank() && endReg.isNotBlank() && isDeptValid && isYearValid
            ) {
                Text("Add Bundle")
            }
        }
    }
}
