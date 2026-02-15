package com.barath.gceshostel.ui.screen.menu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.common.dto.WeeklyMenuDto
import com.barath.gceshostel.ui.components.ExpressiveCard
import java.util.*

// --- Constants ---
val DAYS_OF_WEEK = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
val DAY_KEYS = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

// --- Helpers ---

fun getTodayDayIndex(): Int {
    val calendar = Calendar.getInstance()
    // Calendar.DAY_OF_WEEK: Sun=1, Mon=2, ... Sat=7
    // Convert to 0-6 (Mon-Sun): (day + 5) % 7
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

// --- Composables ---

@Composable
fun DaySelector(
    selectedDayIndex: Int,
    onDaySelected: (Int) -> Unit
) {
    ScrollableTabRow(
        selectedTabIndex = selectedDayIndex,
        edgePadding = 16.dp,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.primary,
        indicator = { tabPositions ->
            if (selectedDayIndex < tabPositions.size) {
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedDayIndex]),
                    height = 3.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        divider = {}
    ) {
        DAYS_OF_WEEK.forEachIndexed { index, title ->
            Tab(
                selected = selectedDayIndex == index,
                onClick = { onDaySelected(index) },
                text = {
                    Text(
                        text = title,
                        style = if (selectedDayIndex == index) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedDayIndex == index) FontWeight.Bold else FontWeight.Normal
                    )
                },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun GenericMenuCard(
    title: String,
    content: String,
    isEditable: Boolean = false,
    onValueChange: ((String) -> Unit)? = null
) {
    ExpressiveCard(
        onClick = {},
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        containerColor = if (isEditable) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh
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
            } else {
                Text(
                    text = content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
