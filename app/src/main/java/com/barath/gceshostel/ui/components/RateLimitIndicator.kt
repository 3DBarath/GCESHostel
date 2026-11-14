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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.data.cloud.RateLimitManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import javax.inject.Inject


@Composable
fun RateLimitIndicator(
    rateLimitManager: RateLimitManager = hiltViewModel<RateLimitViewModel>().rateLimitManager
) {
    val remaining by rateLimitManager.rateLimitRemaining.collectAsStateWithLifecycle()
    val retryAfter by rateLimitManager.retryAfterSeconds.collectAsStateWithLifecycle()
    val isBanned by rateLimitManager.isBanned.collectAsStateWithLifecycle()


    var countdown by remember { mutableStateOf(retryAfter ?: 0L) }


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


        AnimatedVisibility(
            visible = !isBanned && remaining != null && remaining!! in 1..10,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val tokens = com.barath.gceshostel.ui.theme.LocalHostelTokens.current
            val count = remaining ?: 0
            val label = if (count == 1) "1 attempt remaining" else "$count attempts remaining"
            Surface(
                color = tokens.warningBg,
                shape = com.barath.gceshostel.ui.theme.ShapePill,
                shadowElevation = 4.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, tokens.warningInk.copy(alpha = 0.25f)),
                modifier = Modifier.wrapContentWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Approaching limit",
                        tint = tokens.warningInk,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.warningInk
                    )
                }
            }
        }
    }
}


private fun formatCountdown(seconds: Long): String {
    return when {
        seconds < 60 -> "${seconds}s"
        seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
        else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    }
}


@HiltViewModel
class RateLimitViewModel @Inject constructor(
    val rateLimitManager: RateLimitManager
) : ViewModel()
