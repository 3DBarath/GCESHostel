package com.barath.gceshostel.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    onDismiss: () -> Unit,
    onConfirm: (dept: String, year: Int, enabled: Boolean, option: DisableOption?, date: String?, reason: String?) -> Unit
) {
    var dept by remember { mutableStateOf(initialDept ?: "") }
    var year by remember { mutableStateOf(initialYear?.toString() ?: "") }
    var isEnabled by remember { mutableStateOf(false) } // false = Disable, true = Enable
    var disableOption by remember { mutableStateOf(DisableOption.UNTIL_CHANGED) }
    var customDateIso by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }

    // Date Picker State
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis() + 86400000 // Default tomorrow
    )

    AlertDialog(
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
                // Action Selection
                // Action Selection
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

                val deptValidation =
                    if (dept.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateDept(dept) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                val isDeptError =
                    dept.isNotBlank() && deptValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid

                OutlinedTextField(
                    value = dept,
                    onValueChange = { dept = it.uppercase() },
                    label = { Text("Department") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = isDeptError,
                    supportingText = {
                        if (isDeptError) {
                            Text(
                                (deptValidation as com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid).reason,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                )

                val yearValidation =
                    if (year.isNotBlank()) com.barath.gceshostel.ui.util.InputValidator.validateYear(year) else com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Valid
                val isYearError =
                    year.isNotBlank() && yearValidation is com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid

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
                                (yearValidation as com.barath.gceshostel.ui.util.InputValidator.ValidationResult.Invalid).reason,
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

            TextButton(
                onClick = {
                    val yearInt = year.toIntOrNull() ?: return@TextButton
                    onConfirm(
                        dept,
                        yearInt,
                        isEnabled,
                        if (!isEnabled) disableOption else null,
                        if (!isEnabled) customDateIso else null,
                        reason.ifBlank { null }
                    )
                },
                enabled = isFormValid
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
