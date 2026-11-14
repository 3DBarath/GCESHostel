package com.barath.gceshostel.ui.util

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.ui.components.HostelEmblemMedallion
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.components.PolygonLoader
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeHeroCard
import com.barath.gceshostel.ui.theme.ShapeInnerSlot
import com.barath.gceshostel.ui.theme.ShapePill
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val DISPLAY_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")

@Composable
fun DisabledUserOverlay(
    modifier: Modifier = Modifier,
    reason: String?,
    disabledUntil: String?,
    onLogout: () -> Unit,
    onRefresh: () -> Unit,
    isRefreshing: Boolean = false
) {
    val tokens = LocalHostelTokens.current

    LaunchedEffect(Unit) {
        onRefresh()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.canvasBg.copy(alpha = 0.88f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            shape = ShapeHeroCard,
            color = tokens.cardSurface,
            tonalElevation = 2.dp,
            shadowElevation = if (tokens.isDark) 0.dp else 4.dp,
            border = BorderStroke(1.dp, tokens.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isRefreshing) {
                    Box(
                        modifier = Modifier.size(88.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PolygonLoader(
                            modifier = Modifier.size(56.dp),
                            color = tokens.brandPrimary,
                            strokeWidth = 3.dp
                        )
                    }
                } else {
                    HostelEmblemMedallion(
                        backgroundColor = tokens.scoreCoralBg,
                        iconTint = tokens.scoreCoralInk,
                        icon = Icons.Rounded.Lock,
                        contentDescription = "Account Disabled",
                        size = 88.dp,
                        iconSize = 36.dp
                    )
                }

                Text(
                    text = if (isRefreshing) "Checking Status..." else "Account Disabled",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isRefreshing) tokens.brandPrimary else tokens.scoreCoralInk,
                    textAlign = TextAlign.Center
                )

                if (!isRefreshing && !reason.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeInnerSlot,
                        color = tokens.scoreCoralBg,
                        border = BorderStroke(1.dp, tokens.scoreCoralInk.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = reason,
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.scoreCoralInk,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (!isRefreshing && !disabledUntil.isNullOrBlank()) {
                    val timeText = remember(disabledUntil) {
                        try {
                            val until = LocalDateTime.parse(disabledUntil, DateTimeFormatter.ISO_DATE_TIME)
                            val now = LocalDateTime.now()

                            if (until.isAfter(now)) {
                                val daysRemaining = ChronoUnit.DAYS.between(now, until)
                                val hoursRemaining = ChronoUnit.HOURS.between(now, until) % 24

                                when {
                                    daysRemaining > 0 -> "$daysRemaining day(s) and $hoursRemaining hour(s)"
                                    hoursRemaining > 0 -> "$hoursRemaining hour(s)"
                                    else -> "Less than 1 hour"
                                }
                            } else {
                                "Time expired. Please refresh status."
                            }
                        } catch (_: Exception) {
                            null
                        }
                    }

                    if (timeText != null) {
                        Surface(
                            shape = ShapePill,
                            color = tokens.tonalWellFill,
                            border = BorderStroke(1.dp, tokens.cardBorder)
                        ) {
                            Text(
                                text = "Auto-enable in: $timeText",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.headingInk,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (!isRefreshing) {
                    Text(
                        text = "Please contact your class representative or hostel admin for more information.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.subtitleInk,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LoadingButton(
                        onClick = onRefresh,
                        loading = isRefreshing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("disabled_refresh_button"),
                        shape = ShapePill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.brandPrimary,
                            contentColor = tokens.onBrandPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isRefreshing) "Checking" else "Check", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onLogout,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("disabled_logout_button"),
                        shape = ShapePill,
                        border = BorderStroke(1.dp, tokens.scoreCoralInk.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = tokens.scoreCoralInk
                        )
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Logout", fontWeight = FontWeight.Bold, maxLines = 1)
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
            dateTime.format(DISPLAY_DATE_TIME_FORMATTER)
        } catch (e: Exception) {
            isoString
        }
    }
}
