package com.barath.gceshostel.ui.screen.menu

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barath.common.dto.WeeklyMenuDto
import com.barath.gceshostel.ui.components.ExpressiveCard
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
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
    val tokens = LocalHostelTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DAYS_OF_WEEK.forEachIndexed { index, title ->
            val isSelected = selectedDayIndex == index
            val isToday = getTodayDayIndex() == index

            val scale by animateFloatAsState(
                targetValue = if (isSelected) 1.03f else 1f,
                animationSpec = spring(
                    dampingRatio = 0.74f,
                    stiffness = 480f
                ),
                label = "MenuDayScale"
            )

            Surface(
                onClick = { onDaySelected(index) },
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .testTag("menu_day_${title.lowercase()}")
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) tokens.brandPrimary else tokens.cardSurface,
                tonalElevation = if (isSelected) 2.dp else 0.dp,
                shadowElevation = if (tokens.isDark) 0.dp else if (isSelected) 3.dp else 1.dp,
                border = if (!isSelected) BorderStroke(1.dp, tokens.cardBorder) else null
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title.first().toString(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = if (isSelected) tokens.onBrandPrimary else tokens.headingInk
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = title.lowercase().take(3).replaceFirstChar { it.titlecase() },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (isSelected) {
                            tokens.onBrandPrimary.copy(alpha = 0.85f)
                        } else {
                            tokens.subtitleInk
                        }
                    )
                    if (isSelected) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(tokens.onBrandPrimary)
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

private val MENU_HIGHLIGHT_REGEX = """\$([^$]+)\$""".toRegex()

@Composable
fun parseMenuText(text: String): AnnotatedString {
    val tokens = LocalHostelTokens.current
    val goldColor = if (tokens.isDark) Color(0xFFF5C451) else Color(0xFFC58A00)
    return remember(text, goldColor) {
        buildAnnotatedString {
            var lastIndex = 0
            MENU_HIGHLIGHT_REGEX.findAll(text).forEach { matchResult ->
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
}

@Composable
fun GenericMenuCard(
    title: String,
    content: String,
    isEditable: Boolean = false,
    onValueChange: ((String) -> Unit)? = null
) {
    val tokens = LocalHostelTokens.current

    val (icon, tintColor, badgeContainerColor) = when (title.lowercase(Locale.ROOT)) {
        "breakfast" -> Triple(
            Icons.Default.Coffee,
            tokens.brandPrimary,
            tokens.tonalWellFill
        )
        "lunch" -> Triple(
            Icons.Default.Restaurant,
            tokens.successInk,
            tokens.successBg
        )
        "snacks" -> Triple(
            Icons.Default.Cookie,
            tokens.committeeGoldInk,
            tokens.committeeGoldBg
        )
        else -> Triple(
            Icons.Default.NightsStay,
            tokens.onBrandContainerActive,
            tokens.brandContainerActive
        )
    }

    ExpressiveCard(
        onClick = null,
        modifier = Modifier.fillMaxWidth(),
        containerColor = tokens.cardSurface
    ) {
        Column(modifier = Modifier.padding(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ShapeInnerSlot)
                        .background(badgeContainerColor),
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
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk,
                    modifier = Modifier.weight(1f)
                )
                if (title.lowercase(Locale.ROOT) != "snacks" && !isEditable) {
                    Surface(
                        color = badgeContainerColor,
                        shape = ShapePill
                    ) {
                        Text(
                            text = when (title.lowercase(Locale.ROOT)) {
                                "breakfast" -> "7:30 - 9:15"
                                "lunch" -> "12:15 - 2:00"
                                else -> "7:30 - 9:00"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = tintColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(
                color = tokens.dividerHairline,
                thickness = 1.dp
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (isEditable && onValueChange != null) {
                OutlinedTextField(
                    value = content,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("menu_edit_${title.lowercase()}"),
                    placeholder = {
                        Text(
                            "Enter items separated by commas...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.subtitleInk
                        )
                    },
                    shape = ShapeInnerSlot,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.headingInk),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = tokens.tonalWellFill,
                        unfocusedContainerColor = tokens.tonalWellFill.copy(alpha = 0.65f),
                        focusedBorderColor = tokens.brandPrimary,
                        unfocusedBorderColor = tokens.cardBorder,
                        cursorColor = tokens.brandPrimary
                    )
                )
            } else if (content.isBlank() || content == "Not Set") {
                Text(
                    text = "Not set yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.subtitleInk.copy(alpha = 0.7f),
                    modifier = Modifier.padding(start = 4.dp)
                )
            } else {
                val items = content.split(",", "\n")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }

                Column(
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.padding(start = 4.dp)
                ) {
                    items.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(tintColor.copy(alpha = 0.75f))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = parseMenuText(item),
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.bodyInk
                            )
                        }
                    }
                }
            }
        }
    }
}
