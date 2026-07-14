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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.ui.common.UiState
import com.barath.gceshostel.ui.components.ExpressiveScaffold
import com.barath.gceshostel.ui.viewmodel.BulkActionViewModel
import com.barath.gceshostel.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkDisableScreen(
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: BulkActionViewModel = hiltViewModel(),
    mainViewModel: MainViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemStatus by mainViewModel.systemStatus.collectAsStateWithLifecycle()
    val user by mainViewModel.user.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    var isAllDepartments by remember { mutableStateOf(false) }

    var dept by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var isEnabled by remember { mutableStateOf(false) }
    var disableOption by remember { mutableStateOf(DisableOption.UNTIL_CHANGED) }
    var customDateIso by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }
    
    var isAppLocked by remember { mutableStateOf(false) }
    var lockMessage by remember { mutableStateOf("") }
    
    LaunchedEffect(systemStatus) {
        systemStatus?.let {
            isAppLocked = it.isAppLocked
            lockMessage = it.lockMessage ?: ""
        }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis() + 86400000
    )


    LaunchedEffect(uiState) {
        when (uiState) {
            is UiState.Success -> {
                onShowToast((uiState as UiState.Success).data)
                onNavigateBack()
            }
            is UiState.Error -> {
                onShowToast((uiState as UiState.Error).message)
            }
            else -> {}
        }
    }

    ExpressiveScaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bulk User Management") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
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
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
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

            OutlinedTextField(
                value = year,
                onValueChange = { if (it.all { char -> char.isDigit() }) year = it },
                label = { Text("Year") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Checkbox(
                    checked = isAllDepartments,
                    onCheckedChange = { isAllDepartments = it }
                )
                Text(
                    text = "All Departments",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            if (!isAllDepartments) {
                OutlinedTextField(
                    value = dept,
                    onValueChange = { dept = it },
                    label = { Text("Department") },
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
                    if (!isAllDepartments && dept.isBlank()) {
                        onShowToast("Please enter a department")
                        return@Button
                    }

                    if (!isEnabled && disableOption == DisableOption.CUSTOM && customDateIso == null) {
                        onShowToast("Please select a date")
                        return@Button
                    }

                    if (!isAllDepartments) {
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
                enabled = uiState !is UiState.Loading
            ) {
                if (uiState is UiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(if (!isAllDepartments) "Update Class Status" else "Update Year Status")
                }
            }

            if ((user as? com.barath.common.data.Student)?.admin_level?.name == "DEV_ADMIN") {
                Spacer(Modifier.height(24.dp))
                HorizontalDivider()
                Spacer(Modifier.height(16.dp))
                
                Text(
                    text = "Global App Lock (DEV_ADMIN ONLY)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.error
                )

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isAppLocked) "App is LOCKED" else "App is UNLOCKED",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Switch(
                                checked = isAppLocked,
                                onCheckedChange = { isAppLocked = it }
                            )
                        }
                        
                        Spacer(Modifier.height(16.dp))
                        
                        OutlinedTextField(
                            value = lockMessage,
                            onValueChange = { lockMessage = it },
                            label = { Text("Lock Message") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3
                        )
                        
                        Spacer(Modifier.height(16.dp))

                        Button(
                            onClick = {
                                viewModel.updateSystemLock(isAppLocked, lockMessage.ifBlank { null })
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = uiState !is UiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            if (uiState is UiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.onError
                                )
                            } else {
                                Text("Apply Global Lock Settings")
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
