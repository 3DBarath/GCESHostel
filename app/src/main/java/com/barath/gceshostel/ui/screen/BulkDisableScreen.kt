package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.ui.viewmodel.ManageUsersViewModel
import java.time.Instant
import java.time.ZoneId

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

            // Action Selection
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Action", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !isEnabled,
                            onClick = { isEnabled = false },
                            label = { Text("Disable Users") },
                            leadingIcon = { if (!isEnabled) Icon(Icons.Default.Block, null) else null }
                        )
                        FilterChip(
                            selected = isEnabled,
                            onClick = { isEnabled = true },
                            label = { Text("Enable Users") },
                            leadingIcon = { if (isEnabled) Icon(Icons.Default.CheckCircle, null) else null }
                        )
                    }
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

            // Disable Options (Only if disabling)
            if (!isEnabled) {
                Text("Disable Duration", style = MaterialTheme.typography.titleMedium)

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = disableOption == DisableOption.UNTIL_CHANGED,
                            onClick = { disableOption = DisableOption.UNTIL_CHANGED }
                        )
                        Text("Indefinitely (Until Enabled)")
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = disableOption == DisableOption.CUSTOM,
                            onClick = {
                                disableOption = DisableOption.CUSTOM
                                showDatePicker = true
                            }
                        )
                        Text("Custom Date")
                    }

                    if (disableOption == DisableOption.CUSTOM && customDateIso != null) {
                        Text(
                            "Selected: ${customDateIso?.take(10)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Reason (Optional)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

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

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
                if (customDateIso == null) disableOption = DisableOption.UNTIL_CHANGED
            },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val instant = Instant.ofEpochMilli(millis)
                        val zdt = java.time.ZonedDateTime.ofInstant(instant, ZoneId.systemDefault())
                        val endOfDay = zdt.withHour(23).withMinute(59).withSecond(59)
                        customDateIso = endOfDay.toLocalDateTime().toString()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDatePicker = false
                    if (customDateIso == null) disableOption = DisableOption.UNTIL_CHANGED
                }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
