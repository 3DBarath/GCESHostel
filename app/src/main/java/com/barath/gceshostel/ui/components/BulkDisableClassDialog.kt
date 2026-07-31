package com.barath.gceshostel.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.ui.util.InputValidator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkDisableClassDialog(
    initialDept: String? = null,
    initialYear: Int? = null,
    availableDepartments: List<String> = emptyList(),
    isLoading: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (dept: String, year: Int, enabled: Boolean, option: DisableOption?, date: String?, reason: String?) -> Unit
) {
    var dept by remember { mutableStateOf(initialDept ?: "") }
    var year by remember { mutableStateOf(initialYear?.toString() ?: "") }
    var isEnabled by remember { mutableStateOf(false) }
    var disableOption by remember { mutableStateOf(DisableOption.UNTIL_CHANGED) }
    var customDateIso by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }


    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis() + 86400000
    )

    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        onDismissRequest = onDismiss,
        title = {
            Text("Bulk Class Management")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BulkDisableForm(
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

                var deptExpanded by remember { mutableStateOf(false) }
                val depts = availableDepartments.ifEmpty { listOf("CSE", "CIVIL", "MECH", "ECE", "EEE") }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { deptExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
                    ) {
                        Text(if (dept.isNotEmpty()) "$dept Department" else "Select Department")
                        Spacer(Modifier.weight(1f))
                        Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(
                        expanded = deptExpanded,
                        onDismissRequest = { deptExpanded = false }
                    ) {
                        depts.forEach { d ->
                            DropdownMenuItem(
                                text = { Text(d) },
                                onClick = {
                                    dept = d
                                    deptExpanded = false
                                }
                            )
                        }
                    }
                }

                val yearValidation =
                    if (year.isNotBlank()) InputValidator.validateYear(year) else InputValidator.ValidationResult.Valid
                val isYearError =
                    year.isNotBlank() && yearValidation is InputValidator.ValidationResult.Invalid

                OutlinedTextField(
                    value = year,
                    onValueChange = { if (it.all { char -> char.isDigit() }) year = it },
                    label = { Text("Year") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = isYearError,
                    supportingText = {
                        if (isYearError) {
                            Text(
                                yearValidation.reason,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                )
            }
        },
        confirmButton = {
            val isFormValid = dept.isNotBlank() &&
                    year.isNotBlank() &&
                    InputValidator.validateDept(dept) is InputValidator.ValidationResult.Valid &&
                    InputValidator.validateYear(year) is InputValidator.ValidationResult.Valid &&
                    (isEnabled || disableOption != DisableOption.CUSTOM || customDateIso != null)

            com.barath.gceshostel.ui.components.LoadingButton(
                onClick = {
                    val yearInt = year.toIntOrNull() ?: return@LoadingButton
                    onConfirm(
                        dept,
                        yearInt,
                        isEnabled,
                        if (!isEnabled) disableOption else null,
                        if (!isEnabled) customDateIso else null,
                        reason.ifBlank { null }
                    )
                },
                enabled = isFormValid,
                loading = isLoading
            ) {
                Text("Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
