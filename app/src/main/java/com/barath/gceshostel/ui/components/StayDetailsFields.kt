package com.barath.gceshostel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.domain.model.AdmissionInput
import com.barath.gceshostel.domain.model.ExitInput
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Values are the server's API codes (StudentLifecycleService AdmissionCategory / ExitReason). */
val ADMISSION_CATEGORIES = listOf(
    "NEW" to "New admission",
    "LATERAL" to "Lateral entry",
    "TRANSFER" to "Transfer admission",
    "REJOIN" to "Hostel rejoining",
    "OTHER" to "Other"
)

val EXIT_REASONS = listOf(
    "VACATED" to "Vacated the hostel",
    "TRANSFERRED" to "Transferred to another institution",
    "DISCONTINUED" to "Discontinued the course",
    "GRADUATED" to "Completed the course",
    "OTHER" to "Other"
)

private val DISPLAY = DateTimeFormatter.ofPattern("d MMM yyyy")

/** Same limit as the server: a joining date or last day up to four years back (one full course). */
private const val STAY_MAX_YEARS_BACK = 4L

/** Joining category, first day in the hostel and an optional note. */
@Composable
fun AdmissionDetailsFields(value: AdmissionInput, onChange: (AdmissionInput) -> Unit, modifier: Modifier = Modifier) {
    val today = LocalDate.now()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OptionSelector(
            label = "Hostel admission",
            placeholder = "Choose admission type (optional)",
            options = ADMISSION_CATEGORIES,
            selected = value.category,
            onSelect = { onChange(value.copy(category = it)) },
            tag = "admission_category"
        )
        DateSelector(
            label = "First day in the hostel",
            placeholder = "Choose joining date (optional)",
            selected = value.joinedOn,
            min = today.minusYears(STAY_MAX_YEARS_BACK),
            max = today.plusDays(31),
            onSelect = { onChange(value.copy(joinedOn = it)) },
            tag = "admission_joined_on"
        )
        NoteField(value.note, { onChange(value.copy(note = it)) }, "Admission note (optional)", "admission_note")
        Text(
            "If the joining date is left empty, the hostel office records it before billing.",
            style = MaterialTheme.typography.bodySmall,
            color = LocalHostelTokens.current.subtitleInk
        )
    }
}

/** Why the student is leaving, their last day (today or earlier) and an optional note. */
@Composable
fun ExitDetailsFields(
    value: ExitInput,
    onChange: (ExitInput) -> Unit,
    modifier: Modifier = Modifier,
    reasons: List<Pair<String, String>> = EXIT_REASONS,
    /** False where the request has no note field (graduation), so nothing typed is lost. */
    showNote: Boolean = true
) {
    val today = LocalDate.now()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (reasons.size > 1) {
            OptionSelector(
                label = "Reason for leaving",
                placeholder = "Choose reason (optional)",
                options = reasons,
                selected = value.reason,
                onSelect = { onChange(value.copy(reason = it)) },
                tag = "exit_reason"
            )
        }
        DateSelector(
            label = "Last day in the hostel",
            placeholder = "Choose last day (optional)",
            selected = value.lastDay,
            min = today.minusYears(STAY_MAX_YEARS_BACK),
            max = today,
            onSelect = { onChange(value.copy(lastDay = it)) },
            tag = "exit_last_day"
        )
        if (showNote) NoteField(value.note, { onChange(value.copy(note = it)) }, "Note (optional)", "exit_note")
        Text(
            "The last day cannot be in the future. If a student will leave later, the hostel office records the planned departure in GCES Office. " +
                "If the last day is left empty, the office records it before billing.",
            style = MaterialTheme.typography.bodySmall,
            color = LocalHostelTokens.current.subtitleInk
        )
    }
}

@Composable
private fun OptionSelector(
    label: String,
    placeholder: String,
    options: List<Pair<String, String>>,
    selected: String?,
    onSelect: (String?) -> Unit,
    tag: String
) {
    val tokens = LocalHostelTokens.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selected }?.second
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = tokens.headingInk)
        Box(Modifier.fillMaxWidth()) {
            Surface(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(tag),
                shape = ShapeInnerSlot,
                color = tokens.tonalWellFill,
                border = BorderStroke(1.dp, tokens.cardBorder)
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        selectedLabel ?: placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selectedLabel != null) tokens.headingInk else tokens.subtitleInk
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = label, tint = tokens.brandPrimary)
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.background(tokens.cardSurface)) {
                if (selected != null) {
                    DropdownMenuItem(text = { Text("Not specified", color = tokens.subtitleInk) }, onClick = { onSelect(null); expanded = false })
                }
                options.forEach { (code, text) ->
                    DropdownMenuItem(
                        text = { Text(text, color = tokens.headingInk) },
                        onClick = { onSelect(code); expanded = false },
                        modifier = Modifier.testTag("${tag}_$code")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateSelector(
    label: String,
    placeholder: String,
    selected: String?,
    min: LocalDate,
    max: LocalDate,
    onSelect: (String?) -> Unit,
    tag: String
) {
    val tokens = LocalHostelTokens.current
    var open by rememberSaveable { mutableStateOf(false) }
    val date = selected?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = tokens.headingInk)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = { open = true },
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag(tag),
                shape = ShapeInnerSlot,
                color = tokens.tonalWellFill,
                border = BorderStroke(1.dp, tokens.cardBorder)
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        date?.format(DISPLAY) ?: placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (date != null) tokens.headingInk else tokens.subtitleInk
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = label, tint = tokens.brandPrimary)
                }
            }
            if (date != null) {
                TextButton(onClick = { onSelect(null) }, modifier = Modifier.testTag("${tag}_clear")) { Text("Clear") }
            }
        }
    }
    if (open) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: max.coerceAtMost(LocalDate.now())).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val d = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return !d.isBefore(min) && !d.isAfter(max)
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { onSelect(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    open = false
                }, modifier = Modifier.testTag("${tag}_confirm")) { Text("Use this date") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
        ) { DatePicker(state = picker) }
    }
}

@Composable
private fun NoteField(value: String?, onChange: (String?) -> Unit, label: String, tag: String) {
    OutlinedTextField(
        value = value.orEmpty(),
        onValueChange = { onChange(it.take(500).ifEmpty { null }) },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth().testTag(tag),
        maxLines = 3
    )
}
