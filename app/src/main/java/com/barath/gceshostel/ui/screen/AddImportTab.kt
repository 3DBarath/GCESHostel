package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel

@Composable
fun AddImportTab(
    userId: String,
    isLoading: Boolean,
    viewModel: ManageUsersViewModel,
    isHead: Boolean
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
                            viewModel.addStudent(regnoInput.trim()) // Removed userId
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

        // Bulk add - HEAD ONLY
        if (isHead) {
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
                                    startReg.trim(), // Removed userId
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
}
