package com.barath.gceshostel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.barath.common.dto.DisableOption
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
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
    val tokens = LocalHostelTokens.current

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Action",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = tokens.headingInk
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = !isEnabled,
                onClick = { onEnabledChange(false) },
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize(),
                shape = ShapePill,
                label = { Text("Disable Users", maxLines = 1) },
                leadingIcon = if (!isEnabled) {
                    { Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else null,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = tokens.errorSoftBg,
                    selectedLabelColor = tokens.errorSoftInk,
                    selectedLeadingIconColor = tokens.errorSoftInk
                )
            )
            FilterChip(
                selected = isEnabled,
                onClick = { onEnabledChange(true) },
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize(),
                shape = ShapePill,
                label = { Text("Enable Users", maxLines = 1) },
                leadingIcon = if (isEnabled) {
                    { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else null,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = tokens.successBg,
                    selectedLabelColor = tokens.successInk,
                    selectedLeadingIconColor = tokens.successInk
                )
            )
        }

        if (!isEnabled) {
            HorizontalDivider(color = tokens.dividerHairline)

            Text(
                text = "Disable Duration",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val indefiniteSelected = disableOption == DisableOption.UNTIL_CHANGED
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ShapeInnerSlot)
                        .minimumInteractiveComponentSize()
                        .clickable { onDisableOptionChange(DisableOption.UNTIL_CHANGED) },
                    shape = ShapeInnerSlot,
                    color = if (indefiniteSelected) tokens.brandContainerActive else tokens.tonalWellFill,
                    border = BorderStroke(
                        1.dp,
                        if (indefiniteSelected) tokens.brandPrimary else tokens.cardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = indefiniteSelected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = tokens.brandPrimary,
                                unselectedColor = tokens.subtitleInk
                            )
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Indefinitely (Until Enabled)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (indefiniteSelected) tokens.onBrandContainerActive else tokens.headingInk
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
                            onDisableOptionChange(DisableOption.CUSTOM)
                            onShowDatePickerChange(true)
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
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Custom Date",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (customSelected) tokens.onBrandContainerActive else tokens.headingInk
                            )
                            if (customSelected && customDateIso != null) {
                                Text(
                                    text = "Selected: ${customDateIso.take(10)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.brandPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = if (customSelected) tokens.brandPrimary else tokens.subtitleInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = reason,
            onValueChange = onReasonChange,
            label = { Text("Reason (Optional)") },
            modifier = Modifier.fillMaxWidth(),
            shape = ShapeInnerSlot,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = tokens.brandPrimary,
                unfocusedBorderColor = tokens.cardBorder,
                focusedLabelColor = tokens.brandPrimary,
                unfocusedLabelColor = tokens.subtitleInk,
                focusedTextColor = tokens.headingInk,
                unfocusedTextColor = tokens.headingInk,
                cursorColor = tokens.brandPrimary
            ),
            minLines = 2
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis() + 86400000
        )
        DatePickerDialog(
            onDismissRequest = {
                onShowDatePickerChange(false)
                if (customDateIso == null) onDisableOptionChange(DisableOption.UNTIL_CHANGED)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val instant = Instant.ofEpochMilli(millis)
                            val zdt = java.time.ZonedDateTime.ofInstant(instant, ZoneId.systemDefault())
                            val endOfDay = zdt.withHour(23).withMinute(59).withSecond(59)
                            onCustomDateChange(endOfDay.toLocalDateTime().toString())
                        }
                        onShowDatePickerChange(false)
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Apply date", color = tokens.brandPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onShowDatePickerChange(false)
                        if (customDateIso == null) onDisableOptionChange(DisableOption.UNTIL_CHANGED)
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel", color = tokens.subtitleInk)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
