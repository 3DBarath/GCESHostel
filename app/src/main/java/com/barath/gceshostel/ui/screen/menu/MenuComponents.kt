package com.barath.gceshostel.ui.screen.menu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val tokens = com.barath.gceshostel.ui.theme.LocalHostelTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DAYS_OF_WEEK.forEachIndexed { index, title ->
            val isSelected = selectedDayIndex == index
            val isToday = getTodayDayIndex() == index

            val scale by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (isSelected) 1.04f else 1f,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.72f,
                    stiffness = 480f
                ),
                label = "MenuDayScale"
            )

            Surface(
                onClick = { onDaySelected(index) },
                modifier = Modifier
                    .weight(1f)
                    .height(68.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(
                        elevation = if (isSelected) 8.dp else 2.dp,
                        shape = RoundedCornerShape(18.dp),
                        ambientColor = tokens.brandPrimary.copy(alpha = 0.08f),
                        spotColor = tokens.brandPrimary.copy(alpha = 0.12f)
                    ),
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) tokens.brandPrimary else tokens.cardSurface,
                border = if (!isSelected) BorderStroke(1.dp, tokens.tonalWellFill) else null
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title.first().toString(),
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isSelected) Color.White else tokens.headingInk
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = title.lowercase().take(3).replaceFirstChar { it.titlecase() },
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) Color.White.copy(alpha = 0.85f) else tokens.subtitleInk
                        )
                    )
                    if (isSelected) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    } else if (isToday) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(tokens.brandPrimary)
                        )
                    }
                }
            }
        }
    }
}

private val mealColors: @Composable (String) -> Color = { title ->
    when (title.lowercase(Locale.ROOT)) {
        "breakfast" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.12f)
        "lunch" -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.12f)
        "snacks" -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.12f)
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
        "snacks" -> Triple(
            Icons.Default.Cookie, 
            MaterialTheme.colorScheme.tertiary, 
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
        )
        else -> Triple(
            Icons.Default.NightsStay, 
            MaterialTheme.colorScheme.primary, 
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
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
