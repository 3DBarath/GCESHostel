package com.barath.gceshostel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.common.data.AdminLevel

@Composable
fun SectionTitle(title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 4.dp)
    ) {
        // Left accent bar — premium pattern used in high-end Material apps
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(18.dp)
                .background(
                    MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(2.dp)
                )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ProfileItem(icon: ImageVector, label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun AdminBadge(level: AdminLevel) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (level.name != "NONE") "${level.name} ADMIN" else level.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ColorPickerDialog(
    isDark: Boolean,
    onDismiss: () -> Unit,
    onColorSelected: (Color, Boolean) -> Unit
) {
    // Quick discrete standard colors 
    val commonColors = listOf(
        Pair("Red", Color(0xFFE53935)),
        Pair("Pink", Color(0xFFD81B60)),
        Pair("Purple", Color(0xFF8E24AA)),
        Pair("Deep Purple", Color(0xFF5E35B1)),
        Pair("Indigo", Color(0xFF3949AB)),
        Pair("Blue", Color(0xFF1E88E5)),
        Pair("Light Blue", Color(0xFF039BE5)),
        Pair("Cyan", Color(0xFF00ACC1)),
        Pair("Teal", Color(0xFF00897B)),
        Pair("Green", Color(0xFF43A047)),
        Pair("Light Green", Color(0xFF7CB342)),
        Pair("Lime", Color(0xFFC0CA33)),
        Pair("Yellow", Color(0xFFFDD835)),
        Pair("Amber", Color(0xFFFFB300)),
        Pair("Orange", Color(0xFFFB8C00)),
        Pair("Deep Orange", Color(0xFFF4511E)),
        Pair("Brown", Color(0xFF6D4C41)),
        Pair("Blue Grey", Color(0xFF546E7A))
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick Custom Theme Color") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Select a base color. Material 3 will intelligently generate primary, secondary, tertiary, surface, and background tones based on this.",
                    style = MaterialTheme.typography.bodySmall
                )

                // Colors Grid
                val chunkedColors = commonColors.chunked(6)
                chunkedColors.forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        rowColors.forEach { (name, color) ->
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(color = color, shape = CircleShape)
                                    .clickable {
                                        onColorSelected(color, isDark)
                                    }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
