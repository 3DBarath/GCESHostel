package com.barath.gceshostel.ui.screen.token

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.common.dto.MessReductionLock
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

private fun pretty(iso: String?): String =
    iso?.let { runCatching { LocalDate.parse(it).format(DAY) }.getOrNull() ?: it } ?: "-"

/**
 * Shown while the student is away on an approved mess reduction: from the
 * leaving day until the day before they are back, attendance, tokens and meal
 * changes are closed (the server refuses them too).
 */
@Composable
fun MessReductionAwayBanner(lock: MessReductionLock, modifier: Modifier = Modifier) {
    val tokens = LocalHostelTokens.current
    Surface(
        color = tokens.scoreCoralBg.copy(alpha = if (tokens.isDark) 0.55f else 0.78f),
        shape = ShapeBentoTile,
        modifier = modifier.fillMaxWidth().testTag("mess_reduction_away_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = tokens.headingInk, modifier = Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Away on mess reduction",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.headingInk
                )
                Text(
                    "Leaving ${pretty(lock.leaveDate)}, back on ${pretty(lock.backOn)}. " +
                        "Attendance, reviews, tokens and meal changes are closed until you are back. " +
                        "You can still view the app. Meal and token counts exclude these dates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.headingInk
                )
            }
        }
    }
}
