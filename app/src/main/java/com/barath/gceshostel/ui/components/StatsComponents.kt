package com.barath.gceshostel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapeInnerSlot

@Composable
fun MealStatsCard(
    mealName: String,
    icon: ImageVector,
    total: Long,
    male: Long,
    female: Long,
    maleVerified: Long,
    femaleVerified: Long,
    maleAuto: Long,
    femaleAuto: Long
) {
    val tokens = LocalHostelTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = tokens.cardSurface,
        shape = ShapeBentoTile,
        border = BorderStroke(1.dp, tokens.cardBorder),
        shadowElevation = if (tokens.isDark) 2.dp else 4.dp
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(ShapeInnerSlot)
                            .background(tokens.tonalWellFill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = tokens.brandPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = mealName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = tokens.headingInk
                    )
                }
                Surface(
                    color = tokens.brandContainerActive,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = total.toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.onBrandContainerActive,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider(color = tokens.dividerHairline)

            GenderStatsRow("Male", Icons.Filled.Male, male, maleVerified, maleAuto)
            GenderStatsRow("Female", Icons.Filled.Female, female, femaleVerified, femaleAuto)
        }
    }
}

@Composable
fun GenderStatsRow(
    gender: String,
    icon: ImageVector,
    totalCount: Long,
    verified: Long,
    auto: Long
) {
    val tokens = LocalHostelTokens.current
    val totalProcessed = verified + auto
    val verifiedWeight = if (totalProcessed > 0) (verified.toFloat() / totalProcessed).coerceIn(0f, 1f) else 0f

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tokens.brandPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = gender,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = tokens.headingInk
                )
            }

            Text(
                text = "$totalCount Total",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tokens.headingInk
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(tokens.tonalWellFill)
        ) {
            if (verified > 0 && verifiedWeight > 0f) {
                Box(
                    Modifier
                        .weight(verifiedWeight)
                        .fillMaxHeight()
                        .background(tokens.brandPrimary)
                )
            }
            if (auto > 0 && (1f - verifiedWeight) > 0f) {
                Box(
                    Modifier
                        .weight((1f - verifiedWeight).coerceAtLeast(0.01f))
                        .fillMaxHeight()
                        .background(tokens.brandPrimary.copy(alpha = 0.35f))
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(tokens.brandPrimary, CircleShape)
                )
                Text(
                    text = "Verified: $verified",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.subtitleInk
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(tokens.brandPrimary.copy(alpha = 0.35f), CircleShape)
                )
                Text(
                    text = "Auto: $auto",
                    style = MaterialTheme.typography.labelMedium,
                    color = tokens.subtitleInk
                )
            }
        }
    }
}
