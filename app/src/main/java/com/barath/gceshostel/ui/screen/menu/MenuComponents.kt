package com.barath.gceshostel.ui.screen.menu

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.common.dto.WeeklyMenuDto
import com.barath.gceshostel.ui.components.ExpressiveCard
import java.util.*



val DAYS_OF_WEEK = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
val DAY_KEYS = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")


fun getTodayDayIndex(): Int {
    val calendar = Calendar.getInstance()


    val day = calendar.get(Calendar.DAY_OF_WEEK)
    return (day + 5) % 7
}

fun getMenuValueForDay(dto: WeeklyMenuDto?, dayKey: String): String {
    if (dto == null) return "Not Set"
    return when (dayKey) {
        "mon" -> dto.mon
        "tue" -> dto.tue
        "wed" -> dto.wed
        "thu" -> dto.thu
        "fri" -> dto.fri
        "sat" -> dto.sat
        "sun" -> dto.sun
        else -> ""
    }
}


@Composable
fun DaySelector(
    selectedDayIndex: Int,
    onDaySelected: (Int) -> Unit
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DAYS_OF_WEEK.forEachIndexed { index, title ->
            FilterChip(
                selected = selectedDayIndex == index,
                onClick = { onDaySelected(index) },
                label = {
                    Text(
                        text = title,
                        style = if (selectedDayIndex == index)
                            MaterialTheme.typography.titleSmall
                        else
                            MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedDayIndex == index) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = Color.Transparent,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedDayIndex == index,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = Color.Transparent
                )
            )
        }
    }
}

private val mealColors: @Composable (String) -> Color = { title ->
    when (title.lowercase()) {
        "breakfast" -> MaterialTheme.colorScheme.secondaryContainer
        "lunch" -> MaterialTheme.colorScheme.primaryContainer
        "dinner" -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenericMenuCard(
    title: String,
    content: String,
    isEditable: Boolean = false,
    onValueChange: ((String) -> Unit)? = null
) {
    val cardColor = if (isEditable) MaterialTheme.colorScheme.surface else mealColors(title)
    ExpressiveCard(
        onClick = {},
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        containerColor = cardColor
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (isEditable && onValueChange != null) {
                OutlinedTextField(
                    value = content,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Enter items...") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    )
                )
            } else if (content.isBlank() || content == "Not Set") {
                Text(
                    text = "Not set",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                )
            } else {
                // Split by comma or newline and render as chips
                val items = content.split(",", "\n")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                if (items.size <= 1) {
                    Text(
                        text = content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items.forEach { item ->
                            SuggestionChip(
                                onClick = {},
                                label = {
                                    Text(
                                        text = item,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                                ),
                                border = null
                            )
                        }
                    }
                }
            }
        }
    }
}
