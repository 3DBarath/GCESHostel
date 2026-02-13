package com.barath.gceshostel.ui.util

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Full-screen overlay for disabled users
 * Blocks all interaction with the app and shows disable information
 */
@Composable
fun DisabledUserOverlay(
    modifier: Modifier = Modifier,
    reason: String?,
    disabledUntil: String?,
    onLogout: () -> Unit,
    onRefresh: () -> Unit,
    isRefreshing: Boolean = false
) {
    LaunchedEffect(Unit) {
        onRefresh()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .wrapContentHeight(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Icon
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(64.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Account Disabled",
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }

                Text(
                    text = if (isRefreshing) "Checking Status..." else "Account Disabled",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isRefreshing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )

                if (!isRefreshing && !reason.isNullOrBlank()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            text = reason,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Time remaining (if timed disable)
                if (!isRefreshing && !disabledUntil.isNullOrBlank()) {
                    var timeText: String? = null
                    try {
                        val until = LocalDateTime.parse(disabledUntil, DateTimeFormatter.ISO_DATE_TIME)
                        val now = LocalDateTime.now()

                        if (until.isAfter(now)) {
                            val daysRemaining = ChronoUnit.DAYS.between(now, until)
                            val hoursRemaining = ChronoUnit.HOURS.between(now, until) % 24

                            timeText = when {
                                daysRemaining > 0 -> "$daysRemaining day(s) and $hoursRemaining hour(s)"
                                hoursRemaining > 0 -> "$hoursRemaining hour(s)"
                                else -> "Less than 1 hour"
                            }
                        } else {
                            timeText = "Time expired. Please refresh status."
                        }
                    } catch (e: Exception) {
                        // Invalid date format, ignore
                    }

                    if (timeText != null) {
                        Text(
                            text = "Auto-enable in: $timeText",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }

                // Contact message
                if (!isRefreshing) {
                    Text(
                        text = "Please contact your class representative or hostel admin for more information",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Refresh Button
                    Button(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(if (isRefreshing) "Checking..." else "Check Status")
                    }

                    // Logout button
                    Button(
                        onClick = onLogout,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Logout")
                    }
                }
            }
        }
    }
}

object DisabledUserHelper {
    fun formatDateTime(isoString: String?): String {
        if (isoString.isNullOrBlank()) return "Unknown"
        return try {
            val dateTime = LocalDateTime.parse(isoString, DateTimeFormatter.ISO_DATE_TIME)
            dateTime.format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a"))
        } catch (e: Exception) {
            isoString
        }
    }
}
