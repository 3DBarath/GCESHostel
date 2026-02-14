package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkDisableScreen(
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: ManageUsersViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Class, 1: Year

    // Form State
    var dept by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var isEnabled by remember { mutableStateOf(false) } // false = Disable, true = Enable
    var disableOption by remember { mutableStateOf(DisableOption.UNTIL_CHANGED) }
    var customDateIso by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }

    // Date Picker State
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis() + 86400000 // Default tomorrow
    )

    // Handle Success/Error
    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            onShowToast(it)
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
                title = { Text("Bulk User Management") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Scope Selection
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("By Class") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("By Year") }
                )
            }

            // Action Selection & Form
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    com.barath.gceshostel.ui.components.BulkDisableForm(
                        isEnabled = isEnabled,
                        onEnabledChange = { isEnabled = it },
                        disableOption = disableOption,
                        onDisableOptionChange = { disableOption = it },
                        customDateIso = customDateIso,
                        onCustomDateChange = { customDateIso = it },
                        reason = reason,
                        onReasonChange = { reason = it },
                        showDatePicker = showDatePicker,
                        onShowDatePickerChange = { showDatePicker = it }
                    )
                }
            }

            // Target Selection
            OutlinedTextField(
                value = year,
                onValueChange = { if (it.all { char -> char.isDigit() }) year = it },
                label = { Text("Year (e.g. 1, 2, 3, 4)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = dept,
                    onValueChange = { dept = it },
                    label = { Text("Department (e.g. CSE)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    val yearInt = year.toIntOrNull()
                    if (yearInt == null) {
                        onShowToast("Please enter a valid year")
                        return@Button
                    }
                    if (selectedTab == 0 && dept.isBlank()) {
                        onShowToast("Please enter a department")
                        return@Button
                    }

                    if (!isEnabled && disableOption == DisableOption.CUSTOM && customDateIso == null) {
                        onShowToast("Please select a date")
                        return@Button
                    }

                    if (selectedTab == 0) {
                        viewModel.disableClass(
                            dept = dept,
                            year = yearInt,
                            enabled = isEnabled,
                            disableOption = if (!isEnabled) disableOption else null,
                            customDate = if (!isEnabled) customDateIso else null,
                            reason = reason.ifBlank { null }
                        )
                    } else {
                        viewModel.disableYear(
                            year = yearInt,
                            enabled = isEnabled,
                            disableOption = if (!isEnabled) disableOption else null,
                            customDate = if (!isEnabled) customDateIso else null,
                            reason = reason.ifBlank { null }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.isLoading
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(if (selectedTab == 0) "Update Class Status" else "Update Year Status")
                }
            }
        }
    }
}
