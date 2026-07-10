package com.barath.gceshostel.ui.screen.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
            val isToday = getTodayDayIndex() == index
            FilterChip(
                selected = selectedDayIndex == index,
                onClick = { onDaySelected(index) },
                label = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = title,
                            style = if (selectedDayIndex == index)
                                MaterialTheme.typography.titleSmall
                            else
                                MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selectedDayIndex == index) FontWeight.Bold else FontWeight.Normal
                        )
                        if (isToday) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(5.dp)
                                    .background(
                                        color = if (selectedDayIndex == index)
                                            MaterialTheme.colorScheme.onPrimary
                                        else
                                            MaterialTheme.colorScheme.primary,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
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
    when (title.lowercase(Locale.ROOT)) {
        "breakfast" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.12f)
        "lunch" -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.12f)
    }
}

@Composable
fun parseMenuText(text: String): AnnotatedString {
    val isDark = isSystemInDarkTheme()
    val goldColor = if (isDark) Color(0xFFFFD700) else Color(0xFFC59000)
    val regex = """\$([^$]+)\$""".toRegex()
    return buildAnnotatedString {
        var lastIndex = 0
        regex.findAll(text).forEach { matchResult ->
            val start = matchResult.range.first
            val end = matchResult.range.last
            
            if (start > lastIndex) {
                append(text.substring(lastIndex, start))
            }
            
            val tokenContent = matchResult.groupValues[1]
            withStyle(style = SpanStyle(color = goldColor, fontWeight = FontWeight.Bold)) {
                append(tokenContent)
            }
            lastIndex = end + 1
        }
        if (lastIndex < text.length) {
            append(text.substring(lastIndex))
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
    val cardColor = if (isEditable) MaterialTheme.colorScheme.surface else mealColors(title)
    
    val (icon, tintColor, badgeContainerColor) = when (title.lowercase(Locale.ROOT)) {
        "breakfast" -> Triple(
            Icons.Default.Coffee, 
            MaterialTheme.colorScheme.primary, 
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        )
        "lunch" -> Triple(
            Icons.Default.Restaurant, 
            MaterialTheme.colorScheme.secondary, 
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
        )
        else -> Triple(
            Icons.Default.NightsStay, 
            MaterialTheme.colorScheme.tertiary, 
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
        )
    }

    ExpressiveCard(
        onClick = {},
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        containerColor = cardColor
    ) {
        Column(modifier = Modifier.padding(4.dp)) {
            // Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(color = badgeContainerColor, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tintColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when (title.lowercase(Locale.ROOT)) {
                            "breakfast" -> "Morning Meal"
                            "lunch" -> "Midday Meal"
                            else -> "Evening Meal"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                thickness = 1.dp
            )
            Spacer(modifier = Modifier.height(12.dp))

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
                    text = "Not set yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    modifier = Modifier.padding(start = 4.dp)
                )
            } else {
                val items = content.split(",", "\n")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 4.dp)
                ) {
                    items.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(
                                        color = tintColor.copy(alpha = 0.7f),
                                        shape = CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = parseMenuText(item),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
