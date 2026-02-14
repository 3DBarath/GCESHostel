package com.barath.gceshostel.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.barath.common.dto.DisableOption
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkDisableForm(
    isEnabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    disableOption: DisableOption,
    onDisableOptionChange: (DisableOption) -> Unit,
    customDateIso: String?,
    onCustomDateChange: (String?) -> Unit,
    reason: String,
    onReasonChange: (String) -> Unit,
    showDatePicker: Boolean,
    onShowDatePickerChange: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Action Selection
        Text("Action", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !isEnabled,
                onClick = { onEnabledChange(false) },
                label = { Text("Disable Users") },
                leadingIcon = { if (!isEnabled) Icon(Icons.Default.Block, null) else null }
            )
            FilterChip(
                selected = isEnabled,
                onClick = { onEnabledChange(true) },
                label = { Text("Enable Users") },
                leadingIcon = { if (isEnabled) Icon(Icons.Default.CheckCircle, null) else null }
            )
        }

        // Disable Options (Only if disabling)
        if (!isEnabled) {
            HorizontalDivider()
            Text("Disable Duration", style = MaterialTheme.typography.titleMedium)

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = disableOption == DisableOption.UNTIL_CHANGED,
                        onClick = { onDisableOptionChange(DisableOption.UNTIL_CHANGED) }
                    )
                    Text("Indefinitely (Until Enabled)")
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = disableOption == DisableOption.CUSTOM,
                        onClick = {
                            onDisableOptionChange(DisableOption.CUSTOM)
                            onShowDatePickerChange(true)
                        }
                    )
                    Text("Custom Date")
                }

                if (disableOption == DisableOption.CUSTOM && customDateIso != null) {
                    Text(
                        "Selected: ${customDateIso.take(10)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }
        }

        OutlinedTextField(
            value = reason,
            onValueChange = onReasonChange,
            label = { Text("Reason (Optional)") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis() + 86400000 // Default tomorrow
        )
        DatePickerDialog(
            onDismissRequest = {
                onShowDatePickerChange(false)
                if (customDateIso == null) onDisableOptionChange(DisableOption.UNTIL_CHANGED)
            },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val instant = Instant.ofEpochMilli(millis)
                        val zdt = java.time.ZonedDateTime.ofInstant(instant, ZoneId.systemDefault())
                        val endOfDay = zdt.withHour(23).withMinute(59).withSecond(59)
                        onCustomDateChange(endOfDay.toLocalDateTime().toString())
                    }
                    onShowDatePickerChange(false)
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onShowDatePickerChange(false)
                    if (customDateIso == null) onDisableOptionChange(DisableOption.UNTIL_CHANGED)
                }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
