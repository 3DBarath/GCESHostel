package com.barath.gceshostel.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barath.common.dto.DisableOption

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkDisableSelectionDialog(
    count: Int,
    initialEnabled: Boolean = false,
    isLoading: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (enabled: Boolean, option: DisableOption?, date: String?, reason: String?) -> Unit
) {
    var isEnabled by remember { mutableStateOf(initialEnabled) }
    var disableOption by remember { mutableStateOf(DisableOption.UNTIL_CHANGED) }
    var customDateIso by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }

    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis() + 86400000
    )

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val instant = java.time.Instant.ofEpochMilli(millis)
                        val zdt = java.time.ZonedDateTime.ofInstant(instant, java.time.ZoneId.systemDefault())
                        customDateIso = zdt.withHour(23).withMinute(59).toString()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            }
        ) { DatePicker(state = datePickerState) }
    }

    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        onDismissRequest = onDismiss,
        title = {
            Text(if (isEnabled) "Enable $count Selected Users" else "Disable $count Selected Users")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Reuse existing form parts or simplified version
                if (isEnabled) {
                    Text("Re-enable account access for these students?")
                } else {
                    Text("Duration:")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = disableOption == DisableOption.UNTIL_CHANGED,
                            onClick = { disableOption = DisableOption.UNTIL_CHANGED })
                        Text("Until Manual Re-enable")
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = disableOption == DisableOption.CUSTOM,
                            onClick = {
                                disableOption = DisableOption.CUSTOM; showDatePicker = true
                            })
                        Text("Custom Date ${customDateIso?.take(10) ?: ""}")
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val isFormValid = isEnabled || disableOption != DisableOption.CUSTOM || customDateIso != null

            com.barath.gceshostel.ui.components.LoadingButton(
                onClick = {
                    onConfirm(
                        isEnabled,
                        if (!isEnabled) disableOption else null,
                        if (!isEnabled) customDateIso else null,
                        reason.ifBlank { null }
                    )
                },
                enabled = isFormValid,
                loading = isLoading
            ) {
                Text(if (isEnabled) "Enable" else "Disable")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
