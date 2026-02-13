package com.barath.gceshostel.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barath.common.dto.DisableOption
import java.time.Instant
import java.time.ZoneId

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isEnabled,
                        onClick = { isEnabled = false },
                        label = { Text("Disable") },
                        leadingIcon = { if (!isEnabled) Icon(Icons.Default.Block, null) else null }
                    )
                    FilterChip(
                        selected = isEnabled,
                        onClick = { isEnabled = true },
                        label = { Text("Enable") },
                        leadingIcon = { if (isEnabled) Icon(Icons.Default.CheckCircle, null) else null }
                    )
                }

                OutlinedTextField(
                    value = dept,
                    onValueChange = { dept = it.uppercase() },
                    label = { Text("Department") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = year,
                    onValueChange = { if (it.all { char -> char.isDigit() }) year = it },
                    label = { Text("Year") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                if (!isEnabled) {
                    Text("Duration:", style = MaterialTheme.typography.labelLarge)
                    
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = disableOption == DisableOption.UNTIL_CHANGED,
                                onClick = { disableOption = DisableOption.UNTIL_CHANGED }
                            )
                            Text("Indefinitely", style = MaterialTheme.typography.bodyMedium)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = disableOption == DisableOption.CUSTOM,
                                onClick = {
                                    disableOption = DisableOption.CUSTOM
                                    showDatePicker = true
                                }
                            )
                            Text("Custom Date", style = MaterialTheme.typography.bodyMedium)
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val yearInt = year.toIntOrNull()
                    if (dept.isBlank() || yearInt == null) {
                        return@TextButton // Validation handled by disabling button? Or toast? 
                        // Toast needs callback. For now just no-op.
                    }
                     if (!isEnabled && disableOption == DisableOption.CUSTOM && customDateIso == null) {
                        return@TextButton
                    }
                    onConfirm(
                        dept,
                        yearInt,
                        isEnabled,
                        if (!isEnabled) disableOption else null,
                        if (!isEnabled) customDateIso else null,
                        reason.ifBlank { null }
                    )
                }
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
