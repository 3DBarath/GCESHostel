package com.barath.gceshostel.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.barath.common.data.AdminLevel
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens
import com.barath.gceshostel.ui.theme.ShapeBentoTile
import com.barath.gceshostel.ui.theme.ShapePill

private val SharedScallopedPath: Path by lazy(LazyThreadSafetyMode.NONE) {
    RoundedPolygon.star(
        numVerticesPerRadius = 12,
        innerRadius = 0.74f,
        rounding = CornerRounding(radius = 0.42f)
    ).toPath().asComposePath()
}

/**
 * Shared Ambient Daylight / Midnight Backdrop used across Login, Home, Error, Maintenance, and Update screens
 * to avoid generic flat backgrounds while remaining clean and restrained.
 */
@Composable
fun HostelAmbientBackdrop(
    tokens: HostelPaletteTokens = LocalHostelTokens.current,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val gradient = Brush.verticalGradient(
                    colors = listOf(
                        tokens.blobAccentPrimary.copy(alpha = if (tokens.isDark) 0.36f else 0.72f),
                        tokens.canvasBg,
                        tokens.blobAccentSecondary.copy(alpha = if (tokens.isDark) 0.24f else 0.45f)
                    )
                )
                onDrawBehind {
                    drawRect(gradient)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .size(280.dp)
                .align(Alignment.TopEnd)
                .offset(x = 76.dp, y = (-68).dp)
                .drawWithCache {
                    val scale = size.minDimension * 0.9f
                    val matrix = Matrix().apply {
                        translate(size.width / 2f, size.height / 2f)
                        scale(scale, scale)
                    }
                    val finalPath = Path().apply {
                        addPath(SharedScallopedPath)
                        transform(matrix)
                    }
                    val blobColor = tokens.blobAccentPrimary.copy(alpha = if (tokens.isDark) 0.34f else 0.85f)
                    onDrawBehind {
                        drawPath(
                            path = finalPath,
                            color = blobColor,
                            style = Fill
                        )
                    }
                }
        )

        Box(
            modifier = Modifier
                .size(180.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-58).dp, y = 46.dp)
                .rotate(-14f)
                .clip(RoundedCornerShape(42.dp))
                .background(tokens.blobAccentSecondary.copy(alpha = if (tokens.isDark) 0.28f else 0.70f))
        )
    }
}

/**
 * Shared Scalloped Emblem Medallion for Hero state cards & brand crests.
 */
@Composable
fun HostelEmblemMedallion(
    backgroundColor: Color,
    iconTint: Color,
    icon: ImageVector,
    contentDescription: String? = null,
    size: Dp = 96.dp,
    iconSize: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val scale = this.size.minDimension * 0.5f
                val matrix = Matrix().apply {
                    translate(this@drawWithCache.size.width / 2f, this@drawWithCache.size.height / 2f)
                    scale(scale, scale)
                }
                val finalPath = Path().apply {
                    addPath(SharedScallopedPath)
                    transform(matrix)
                }
                onDrawBehind {
                    drawPath(path = finalPath, color = backgroundColor, style = Fill)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    val tokens = LocalHostelTokens.current
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.SemiBold
        ),
        color = tokens.brandPrimary,
        modifier = modifier.padding(start = 4.dp, bottom = 4.dp)
    )
}

@Composable
fun ProfileItem(icon: ImageVector, label: String, value: String) {
    HostelInfoRow(
        icon = icon,
        title = label,
        subtitle = value,
        invertHierarchy = true
    )
}

@Composable
fun AdminBadge(level: AdminLevel, modifier: Modifier = Modifier) {
    val tokens = LocalHostelTokens.current
    Surface(
        color = tokens.committeeGoldBg,
        shape = ShapePill,
        border = BorderStroke(1.dp, tokens.committeeGoldBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = tokens.committeeGoldInk,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = level.displayName,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = tokens.committeeGoldInk,
                maxLines = 1
            )
        }
    }
}

private val CHUNKED_COMMON_COLORS = listOf(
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
).chunked(5)

@Composable
fun ColorPickerDialog(
    isDark: Boolean,
    onDismiss: () -> Unit,
    onColorSelected: (Color, Boolean) -> Unit
) {
    val tokens = LocalHostelTokens.current

    AlertDialog(
        containerColor = tokens.cardSurface,
        shape = ShapeBentoTile,
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Pick Custom Theme Color",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.headingInk
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Select a base color. The portal generates matching surfaces, cards, and accent tones automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.subtitleInk
                )

                CHUNKED_COMMON_COLORS.forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        rowColors.forEach { (name, color) ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .semantics { contentDescription = "Select $name theme color" }
                                    .clickable { onColorSelected(color, isDark) },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(1.5.dp, tokens.cardBorder, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}
