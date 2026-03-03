package com.barath.gceshostel.ui.screen

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.ui.viewmodel.StudentAdjustmentViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStudentScreen(
    userId: String,
    onNavigateBack: () -> Unit,
    onShowToast: (String) -> Unit,
    viewModel: StudentAdjustmentViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var regnoInput by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    val isMale = uiState.userGender == "MALE"
    val focusManager = LocalFocusManager.current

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
                title = { Text("Add Student") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isMale) {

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
            }
            if (selectedTab == 0) {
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

                        val isHead = uiState.userRole == "HEAD" || uiState.userRole == "DEV_ADMIN"

                        val regValidation =
                            if (regnoInput.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateRegNo(
                                regnoInput
                            ) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                        val isRegError =
                            (regnoInput.isNotBlank() && regValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.regNoError != null

                        OutlinedTextField(
                            value = regnoInput,
                            onValueChange = { regnoInput = it.uppercase() },
                            label = { Text("Registration Number") },
                            placeholder = { Text("e.g., 23CS501") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            enabled = !uiState.isLoading,
                            keyboardOptions = KeyboardOptions(
                                imeAction = if (isHead) ImeAction.Next else ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Next) },
                                onDone = { focusManager.clearFocus() }
                            ),
                            isError = isRegError,
                            supportingText = {
                                if (isRegError) {
                                    val errorMsg = uiState.regNoError
                                        ?: (regValidation as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason
                                        ?: ""
                                    Text(errorMsg, color = MaterialTheme.colorScheme.error)
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            )
                        )


                        var deptInput by remember { mutableStateOf("") }
                        var yearInput by remember { mutableStateOf("") }
                        val genderInput = uiState.userGender

                        if (isHead) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val deptVal =
                                    if (deptInput.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateDept(
                                        deptInput
                                    ) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                                val isDeptError =
                                    (deptInput.isNotBlank() && deptVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.deptError != null

                                OutlinedTextField(
                                    value = deptInput,
                                    onValueChange = { deptInput = it.uppercase() },
                                    label = { Text("Dept") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                                    isError = isDeptError,
                                    supportingText = {
                                        if (isDeptError) {
                                            val errorMsg = uiState.deptError
                                                ?: (deptVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason
                                                ?: ""
                                            Text(errorMsg, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                )

                                val yearVal =
                                    if (yearInput.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateYear(
                                        yearInput
                                    ) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                                val isYearError =
                                    (yearInput.isNotBlank() && yearVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.yearError != null

                                OutlinedTextField(
                                    value = yearInput,
                                    onValueChange = { yearInput = it },
                                    label = { Text("Year") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    placeholder = { Text("1-4") },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                    isError = isYearError,
                                    supportingText = {
                                        if (isYearError) {
                                            val errorMsg = uiState.yearError
                                                ?: (yearVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason
                                                ?: ""
                                            Text(errorMsg, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                )
                            }

                        } else {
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
                                        viewModel.addSingleStudentWithDetails(
                                            regnoInput.trim(),
                                            deptInput.trim(),
                                            y,
                                            genderInput
                                        )
                                    } else {
                                        viewModel.addSkeletonUser(regnoInput.trim())
                                    }
                                    regnoInput = ""
                                }
                            },
                            enabled = !uiState.isLoading &&
                                    com.barath.gceshostel.ui.util.InputValidator.validateRegNo(regnoInput) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid &&
                                    (!isHead || (
                                            com.barath.gceshostel.ui.util.InputValidator.validateDept(deptInput) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid &&
                                                    com.barath.gceshostel.ui.util.InputValidator.validateYear(yearInput) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                                            )),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, "Add", modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Add Student")
                        }
                    }
                }
            } else {
                AddStudentBulkSection(
                    uiState = uiState,
                    isLoading = uiState.isLoading,
                    onBulkAdd = { start: String, end: String, dept: String, year: Int, gender: String ->
                        viewModel.addBundleStudent(start, end, dept, year, gender)
                    }
                )
            }
        }
    }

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
    uiState: com.barath.gceshostel.ui.viewmodel.StudentAdjustmentUiState,
    isLoading: Boolean,
    onBulkAdd: (start: String, end: String, dept: String, year: Int, gender: String) -> Unit
) {
    var startReg by remember { mutableStateOf("") }
    var endReg by remember { mutableStateOf("") }
    var dept by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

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
                val startVal =
                    if (startReg.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateRegNo(startReg) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                val isStartError =
                    (startReg.isNotBlank() && startVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.startRegError != null

                OutlinedTextField(
                    value = startReg,
                    onValueChange = { startReg = it.uppercase() },
                    label = { Text("Start RegNo") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    isError = isStartError,
                    supportingText = {
                        if (isStartError) {
                            val errorMsg = uiState.startRegError
                                ?: (startVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason
                                ?: ""
                            Text(errorMsg, color = MaterialTheme.colorScheme.error)
                        }
                    }
                )

                val endVal =
                    if (endReg.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateRegNo(endReg) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                val isEndError =
                    (endReg.isNotBlank() && endVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.endRegError != null

                OutlinedTextField(
                    value = endReg,
                    onValueChange = { endReg = it.uppercase() },
                    label = { Text("End RegNo") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    isError = isEndError,
                    supportingText = {
                        if (isEndError) {
                            val errorMsg = uiState.endRegError
                                ?: (endVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason
                                ?: ""
                            Text(errorMsg, color = MaterialTheme.colorScheme.error)
                        }
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val deptVal =
                    if (dept.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateDept(dept) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                val isDeptError =
                    (dept.isNotBlank() && deptVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.deptError != null

                OutlinedTextField(
                    value = dept,
                    onValueChange = { dept = it.uppercase() },
                    label = { Text("Dept") },
                    placeholder = { Text("CS") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    isError = isDeptError,
                    supportingText = {
                        if (isDeptError) {
                            val errorMsg = uiState.deptError
                                ?: (deptVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason
                                ?: ""
                            Text(errorMsg, color = MaterialTheme.colorScheme.error)
                        }
                    }
                )

                val yearVal =
                    if (year.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateYear(year) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                val isYearError =
                    (year.isNotBlank() && yearVal is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid) || uiState.yearError != null

                OutlinedTextField(
                    value = year,
                    onValueChange = { year = it },
                    label = { Text("Year") },
                    placeholder = { Text("1-4") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    isError = isYearError,
                    supportingText = {
                        if (isYearError) {
                            val errorMsg = uiState.yearError
                                ?: (yearVal as? com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid)?.reason
                                ?: ""
                            Text(errorMsg, color = MaterialTheme.colorScheme.error)
                        }
                    }
                )
            }


            val isStartValid =
                com.barath.gceshostel.ui.util.InputValidator.validateRegNo(startReg) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
            val isEndValid =
                com.barath.gceshostel.ui.util.InputValidator.validateRegNo(endReg) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
            val isDeptValid =
                com.barath.gceshostel.ui.util.InputValidator.validateDept(dept) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
            val isYearValid =
                com.barath.gceshostel.ui.util.InputValidator.validateYear(year) is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid

            Button(
                onClick = {
                    val safeYear = year.toIntOrNull() ?: 1
                    onBulkAdd(startReg.trim(), endReg.trim(), dept.trim(), safeYear, "MALE")
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading && isStartValid && isEndValid && isDeptValid && isYearValid
            ) {
                Text("Add Bundle")
            }
        }
    }
}
