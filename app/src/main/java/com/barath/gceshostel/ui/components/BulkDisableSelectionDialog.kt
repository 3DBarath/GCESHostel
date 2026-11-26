package com.barath.gceshostel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkDisableSelectionDialog(
    count: Int,
    initialEnabled: Boolean = false,
    isLoading: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (enabled: Boolean, option: DisableOption?, date: String?, reason: String?) -> Unit
) {
    val tokens = LocalHostelTokens.current
    val focusManager = LocalFocusManager.current
    var isEnabled by rememberSaveable { mutableStateOf(initialEnabled) }
    var disableOption by rememberSaveable { mutableStateOf(DisableOption.UNTIL_CHANGED) }
    var customDateIso by rememberSaveable { mutableStateOf<String?>(null) }
    var reason by rememberSaveable { mutableStateOf("") }

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = System.currentTimeMillis() + 86400000
    )

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val instant = Instant.ofEpochMilli(millis)
                            val zdt = ZonedDateTime.ofInstant(instant, ZoneId.systemDefault())
                            customDateIso = zdt.withHour(23).withMinute(59).toString()
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Apply date", color = tokens.brandPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel", color = tokens.subtitleInk)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        containerColor = tokens.cardSurface,
        shape = ShapeBentoTile,
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEnabled) "Enable $count Selected Users" else "Disable $count Selected Users",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isEnabled) {
                    Text(
                        text = "Re-enable account access for these students?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.bodyInk
                    )
                } else {
                    Text(
                        text = "Duration",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.subtitleInk
                    )

                    val manualSelected = disableOption == DisableOption.UNTIL_CHANGED
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeInnerSlot)
                            .minimumInteractiveComponentSize()
                            .clickable { disableOption = DisableOption.UNTIL_CHANGED },
                        shape = ShapeInnerSlot,
                        color = if (manualSelected) tokens.brandContainerActive else tokens.tonalWellFill,
                        border = BorderStroke(
                            1.dp,
                            if (manualSelected) tokens.brandPrimary else tokens.cardBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = manualSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = tokens.brandPrimary,
                                    unselectedColor = tokens.subtitleInk
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Until Manual Re-enable",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (manualSelected) tokens.onBrandContainerActive else tokens.headingInk
                            )
                        }
                    }

                    val customSelected = disableOption == DisableOption.CUSTOM
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeInnerSlot)
                            .minimumInteractiveComponentSize()
                            .clickable {
                                disableOption = DisableOption.CUSTOM
                                showDatePicker = true
                            },
                        shape = ShapeInnerSlot,
                        color = if (customSelected) tokens.brandContainerActive else tokens.tonalWellFill,
                        border = BorderStroke(
                            1.dp,
                            if (customSelected) tokens.brandPrimary else tokens.cardBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = customSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = tokens.brandPrimary,
                                    unselectedColor = tokens.subtitleInk
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (customDateIso != null) "Until ${customDateIso!!.take(10)}" else "Custom Date",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (customSelected) tokens.onBrandContainerActive else tokens.headingInk,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = if (customSelected) tokens.brandPrimary else tokens.subtitleInk,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeInnerSlot,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tokens.brandPrimary,
                        unfocusedBorderColor = tokens.cardBorder,
                        focusedLabelColor = tokens.brandPrimary,
                        unfocusedLabelColor = tokens.subtitleInk,
                        focusedTextColor = tokens.headingInk,
                        unfocusedTextColor = tokens.headingInk,
                        cursorColor = tokens.brandPrimary
                    )
                )
            }
        },
        confirmButton = {
            val isFormValid = isEnabled || disableOption != DisableOption.CUSTOM || customDateIso != null

            LoadingButton(
                onClick = {
                    onConfirm(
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
                    .testTag("bulk_selection_confirm_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isEnabled) tokens.brandPrimary else MaterialTheme.colorScheme.error,
                    contentColor = if (isEnabled) tokens.onBrandPrimary else MaterialTheme.colorScheme.onError
                )
            ) {
                Text(if (isEnabled) "Enable" else "Disable", fontWeight = FontWeight.Bold)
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
