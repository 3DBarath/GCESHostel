package com.barath.gceshostel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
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
    val tokens = LocalHostelTokens.current
    val focusManager = LocalFocusManager.current
    var dept by rememberSaveable { mutableStateOf(initialDept ?: "") }
    var year by rememberSaveable { mutableStateOf(initialYear?.toString() ?: "") }
    var isEnabled by rememberSaveable { mutableStateOf(false) }
    var disableOption by rememberSaveable { mutableStateOf(DisableOption.UNTIL_CHANGED) }
    var customDateIso by rememberSaveable { mutableStateOf<String?>(null) }
    var reason by rememberSaveable { mutableStateOf("") }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        containerColor = tokens.cardSurface,
        shape = ShapeBentoTile,
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Bulk Class Management",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.headingInk
            )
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

                var deptExpanded by rememberSaveable { mutableStateOf(false) }
                val depts = availableDepartments.ifEmpty { listOf("CSE", "CIVIL", "MECH", "ECE", "EEE") }

                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { deptExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("bulk_class_dept_selector"),
                        shape = ShapeInnerSlot,
                        color = tokens.tonalWellFill,
                        border = BorderStroke(1.dp, tokens.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (dept.isNotEmpty()) "$dept Department" else "Select Department",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (dept.isNotEmpty()) tokens.headingInk else tokens.subtitleInk
                            )
                            Spacer(Modifier.weight(1f))
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = "Select department",
                                tint = tokens.brandPrimary
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = deptExpanded,
                        onDismissRequest = { deptExpanded = false },
                        modifier = Modifier.background(tokens.cardSurface)
                    ) {
                        depts.forEach { d ->
                            DropdownMenuItem(
                                text = { Text(d, color = tokens.headingInk) },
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bulk_class_year_input")
                        .semantics {
                            if (isYearError) error(yearValidation.reason)
                        },
                    shape = ShapeInnerSlot,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tokens.brandPrimary,
                        unfocusedBorderColor = tokens.cardBorder,
                        focusedLabelColor = tokens.brandPrimary,
                        unfocusedLabelColor = tokens.subtitleInk,
                        focusedTextColor = tokens.headingInk,
                        unfocusedTextColor = tokens.headingInk,
                        cursorColor = tokens.brandPrimary
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    ),
                    isError = isYearError,
                    supportingText = {
                        if (isYearError) {
                            Text(
                                text = yearValidation.reason,
                                color = tokens.errorSoftInk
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

            LoadingButton(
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
                loading = isLoading,
                shape = ShapePill,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("bulk_class_confirm_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.brandPrimary,
                    contentColor = tokens.onBrandPrimary
                )
            ) {
                Text(if (isEnabled) "Enable class" else "Disable class")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel", color = tokens.subtitleInk)
            }
        }
    )
}
