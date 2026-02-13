package com.barath.gceshostel.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.barath.gceshostel.data.cloud.RateLimitManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import javax.inject.Inject

/**
 * Global rate limit indicator that shows:
 * 1. Remaining requests when approaching limit
 * 2. Countdown timer when banned
 */
@Composable
fun RateLimitIndicator(
    rateLimitManager: RateLimitManager = hiltViewModel<RateLimitViewModel>().rateLimitManager
) {
    val remaining by rateLimitManager.rateLimitRemaining.collectAsState()
    val retryAfter by rateLimitManager.retryAfterSeconds.collectAsState()
    val isBanned by rateLimitManager.isBanned.collectAsState()

    // Countdown state for banned timer
    var countdown by remember { mutableStateOf(retryAfter ?: 0L) }

    // Update countdown every second
    LaunchedEffect(retryAfter) {
        countdown = retryAfter ?: 0L
        while (countdown > 0) {
            delay(1000)
            countdown--
            if (countdown.toInt() == 0) {
                rateLimitManager.clearBan()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        // Show ban countdown (high priority)
        AnimatedVisibility(
            visible = isBanned && countdown > 0,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Rate limited",
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Rate Limit Exceeded",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "Retry in ${formatCountdown(countdown)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Show low limit warning (lower priority)
        AnimatedVisibility(
            visible = !isBanned && remaining != null && remaining!! in 1..10,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Approaching limit",
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$remaining requests remaining",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
    }
}

/**
 * Format countdown seconds into human-readable format
 */
private fun formatCountdown(seconds: Long): String {
    return when {
        seconds < 60 -> "${seconds}s"
        seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
        else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    }
}

/**
 * Simple ViewModel to inject RateLimitManager
 */
@HiltViewModel
class RateLimitViewModel @Inject constructor(
    val rateLimitManager: RateLimitManager
) : ViewModel()
