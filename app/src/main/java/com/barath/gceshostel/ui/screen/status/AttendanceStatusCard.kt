package com.barath.gceshostel.ui.screen.status

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun AttendanceStatusCard(
    isPresent: Boolean,
    isLoading: Boolean,
    onToggleAttendance: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val color by animateColorAsState(
        if (isPresent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        label = "attendanceColor"
    )
    val icon = if (isPresent) Icons.Default.Apartment else Icons.Default.Home
    val text = if (isPresent) "YOU ARE AT HOSTEL" else "YOU ARE AT HOME"

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isPresent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left side: Icon and Status Text
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = color
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
            }

            // Right side: Toggle Switch
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 3.dp,
                    color = color
                )
            } else {
                Switch(
                    checked = isPresent,
                    onCheckedChange = onToggleAttendance,
//                    colors = SwitchDefaults.colors(
//                        checkedThumbColor = MaterialTheme.colorScheme.primary,
//                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
//                        checkedBorderColor = MaterialTheme.colorScheme.background,
//                        uncheckedThumbColor = MaterialTheme.colorScheme.error,
//                        uncheckedTrackColor = MaterialTheme.colorScheme.errorContainer
//                    )
                )
            }
        }
    }
}
