package com.barath.gceshostel.ui.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barath.gceshostel.R
import com.barath.gceshostel.data.cloud.RateLimitManager
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapePill
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import javax.inject.Inject

@Composable
fun RateLimitIndicator(
    remaining: Int?,
    retryAfterSeconds: Long?,
    isBanned: Boolean,
    onClearBan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var countdown by remember(retryAfterSeconds) { mutableLongStateOf(retryAfterSeconds ?: 0L) }

    LaunchedEffect(retryAfterSeconds) {
        countdown = retryAfterSeconds ?: 0L
        while (countdown > 0L) {
            delay(1000L)
            countdown--
            if (countdown <= 0L) {
                onClearBan()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = isBanned && countdown > 0L,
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
                        contentDescription = stringResource(R.string.rate_limit_icon_desc),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.rate_limit_exceeded),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = stringResource(R.string.rate_limit_retry_in, formatCountdown(countdown)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !isBanned && remaining != null && remaining in 1..10,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val tokens = LocalHostelTokens.current
            val count = remaining ?: 0
            val label = if (count == 1) {
                stringResource(R.string.rate_limit_attempt_remaining)
            } else {
                stringResource(R.string.rate_limit_attempts_remaining, count)
            }
            Surface(
                color = tokens.warningBg,
                shape = ShapePill,
                shadowElevation = if (tokens.isDark) 0.dp else 1.dp,
                border = BorderStroke(1.dp, tokens.warningInk.copy(alpha = 0.25f)),
                modifier = Modifier.wrapContentWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = stringResource(R.string.rate_limit_warning_desc),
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

@Deprecated("Pass state directly to stateless RateLimitIndicator")
@Composable
fun RateLimitIndicator(
    rateLimitManager: RateLimitManager = hiltViewModel<RateLimitViewModel>().rateLimitManager
) {
    val remaining by rateLimitManager.rateLimitRemaining.collectAsStateWithLifecycle()
    val retryAfter by rateLimitManager.retryAfterSeconds.collectAsStateWithLifecycle()
    val isBanned by rateLimitManager.isBanned.collectAsStateWithLifecycle()

    RateLimitIndicator(
        remaining = remaining,
        retryAfterSeconds = retryAfter,
        isBanned = isBanned,
        onClearBan = { rateLimitManager.clearBan() }
    )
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

@Preview(name = "RateLimit Banned Light", showBackground = true)
@Preview(
    name = "RateLimit Banned Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun RateLimitBannedPreview() {
    GCESHostelTheme {
        RateLimitIndicator(
            remaining = 0,
            retryAfterSeconds = 45,
            isBanned = true,
            onClearBan = {}
        )
    }
}

@Preview(name = "RateLimit Warning", showBackground = true)
@Composable
private fun RateLimitWarningPreview() {
    GCESHostelTheme {
        RateLimitIndicator(
            remaining = 3,
            retryAfterSeconds = null,
            isBanned = false,
            onClearBan = {}
        )
    }
}
