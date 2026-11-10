package com.barath.gceshostel.ui.screen

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.barath.gceshostel.ui.components.LoadingButton
import com.barath.gceshostel.ui.theme.GCESHostelTheme
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.LocalHostelTokens

// ─── Pre-allocated Static Shapes & Geometries ─────────────────────────────
private val ResilienceBentoShape = RoundedCornerShape(32.dp)
private val ActionButtonShape = RoundedCornerShape(100.dp)
private val DiagnosticChipShape = RoundedCornerShape(14.dp)
private val DecorativeSquircleShape = RoundedCornerShape(28.dp)

/**
 * 14-corner organic scalloped squircle polygon for the hero emblem medallion halo.
 */
private val ScallopedMedallionPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 14,
    innerRadius = 0.82f,
    rounding = CornerRounding(radius = 0.4f)
)

/**
 * 12-point scalloped backdrop polygon providing gentle high-key daylight luminance.
 */
private val ScallopedBackdropPolygon = RoundedPolygon.star(
    numVerticesPerRadius = 12,
    innerRadius = 0.75f,
    rounding = CornerRounding(radius = 0.45f)
)

// ─── Semantic Resilience Tokens (Update Sanctuary) ────────────────────────
private val UpdateCyanBg = Color(0xFFE0F2FE)
private val UpdateCyanInk = Color(0xFF0369A1)
private val UpdateHalo = Color(0xFFBAE6FD)

/**
 * Scalloped Emblem Medallion: 96dp organic scalloped squircle container rotated -12deg
 * with a phase-deferred infinite transition gentle breathing animation.
 */
@Composable
private fun ScallopedEmblemMedallion(
    haloColor: Color,
    innerGlowColor: Color,
    iconTint: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val rawMedallionPath = remember { ScallopedMedallionPolygon.toPath().asComposePath() }

    // Phase-deferred infinite transition with proper duration damping to prevent idle battery drain
    val infiniteTransition = rememberInfiniteTransition(label = "UpdateMedallionBreathing")
    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "BreathingScale"
    )

    Box(
        modifier = modifier.size(96.dp),
        contentAlignment = Alignment.Center
    ) {
        // Scalloped Halo Medallion rotated -12deg
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = breathingScale
                    scaleY = breathingScale
                    rotationZ = -12f
                    clip = false
                }
        ) {
            val sizePx = size.minDimension
            val left = size.width / 2f - sizePx / 2f
            val top = size.height / 2f - sizePx / 2f

            val matrix = Matrix().apply {
                translate(left, top)
                scale(sizePx, sizePx)
            }
            val finalPath = Path().apply {
                addPath(rawMedallionPath)
                transform(matrix)
            }
            drawPath(path = finalPath, color = haloColor, style = Fill)
        }

        // Inner circular glow & centered update sanctuary hero icon
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(innerGlowColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(34.dp),
                tint = iconTint
            )
        }
    }
}

/**
 * Lead Material 3 Expressive UI Mandatory Update Screen.
 * Frames application update notices in an elevated sanctuary bento card with
 * reassuring copy and a confident 100dp pill recovery button.
 */
@Composable
fun UpdateScreen(
    lockMessage: String?,
    onRefresh: () -> Unit,
    isRefreshing: Boolean
) {
    val tokens = LocalHostelTokens.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBg),
        contentAlignment = Alignment.Center
    ) {
        // Expressive Daylight Backdrop with soft organic pastel blobs
        ExpressiveDaylightBackdrop(tokens = tokens, modifier = Modifier.fillMaxSize())

        // Centered Elevated Sanctuary Bento Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = ResilienceBentoShape,
                    ambientColor = tokens.headingInk.copy(alpha = 0.08f),
                    spotColor = tokens.headingInk.copy(alpha = 0.12f)
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.85f),
                    shape = ResilienceBentoShape
                ),
            shape = ResilienceBentoShape,
            color = tokens.cardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Scalloped Emblem Medallion: 96dp organic squircle rotated -12deg
                ScallopedEmblemMedallion(
                    haloColor = UpdateHalo,
                    innerGlowColor = UpdateCyanBg,
                    iconTint = UpdateCyanInk,
                    icon = Icons.Rounded.SystemUpdate,
                    contentDescription = "System Update Required"
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Harmonious Reassuring Typography: Bold 26sp Grotesk
                Text(
                    text = "A Fresh Update is Here",
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Default,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = tokens.headingInk
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Reassuring, empathetic explanatory copy in SubtitleInk
                Text(
                    text = "We have rolled out performance improvements and new features to enhance your GCES Hostel experience.",
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Default,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 20.sp,
                        color = tokens.subtitleInk
                    ),
                    textAlign = TextAlign.Center
                )

                // Optional admin lock message displayed in a 14dp borderless tonal well
                val noticeMessage = lockMessage?.takeIf { it.isNotBlank() }
                if (noticeMessage != null) {
                    Spacer(modifier = Modifier.height(18.dp))

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(DiagnosticChipShape)
                            .background(tokens.tonalWellFill),
                        shape = DiagnosticChipShape,
                        color = tokens.tonalWellFill
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = UpdateCyanInk
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = noticeMessage,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontFamily = FontFamily.Default,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = tokens.subtitleInk,
                                    lineHeight = 18.sp
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Confident 100dp Pill CTA with integrated spring touch and loading indicator
                LoadingButton(
                    onClick = onRefresh,
                    loading = isRefreshing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = ActionButtonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.brandPrimary,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh Status",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Refresh Status",
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = FontFamily.Default,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        )
                    )
                }
            }
        }
    }
}

// ─── Daylight Previews ────────────────────────────────────────────────────
@Preview(name = "Update Screen - Boys Cerulean", showBackground = true)
@Composable
private fun UpdateScreenBoysPreview() {
    GCESHostelTheme(isFemale = false, darkTheme = false) {
        UpdateScreen(
            lockMessage = "System upgraded to v2.4 with improved food token management.",
            onRefresh = {},
            isRefreshing = false
        )
    }
}

@Preview(name = "Update Screen - Loading State", showBackground = true)
@Composable
private fun UpdateScreenLoadingPreview() {
    GCESHostelTheme(isFemale = true, darkTheme = false) {
        UpdateScreen(
            lockMessage = null,
            onRefresh = {},
            isRefreshing = true
        )
    }
}

