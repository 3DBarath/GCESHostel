package com.barath.gceshostel.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.barath.gceshostel.ui.theme.GirlsBlossomDarkPalette
import com.barath.gceshostel.ui.theme.GirlsBlossomLightPalette
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.barath.gceshostel.R
import com.barath.gceshostel.ui.theme.HostelPaletteTokens
import com.barath.gceshostel.ui.theme.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

// The mess and greeting use campus time, even when the phone is in a different zone.
internal fun campusMinute(epochMillis: Long): Int =
    ((epochMillis / 60_000 + 330) % 1440).toInt()

@Composable
internal fun rememberCampusMinute(): Int {
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return 13 * 60
    var minute by remember { mutableIntStateOf(campusMinute(System.currentTimeMillis())) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                minute = campusMinute(now)
                delay(60_000 - now % 60_000)
            }
        }
    }
    return minute
}

internal data class SkyTime(val daylight: Boolean, val progress: Float)

internal fun skyTime(minute: Int): SkyTime {
    val hour = minute / 60f
    val day = hour >= 5f && hour < 19f
    val progress = if (day) (hour - 5f) / 14f else ((hour + 5f) % 24f) / 10f
    return SkyTime(day, progress)
}

internal data class SkyPalette(
    val top: Color,
    val mid: Color,
    val horizon: Color,
    val hill: Color,
    val orb: Color,
    val cloud: Color,
    val bird: Color,
    val star: Color,
    val night: Float,
    val warmth: Float,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float
)

private data class SkyKeyframe(val minute: Int, val palette: SkyPalette)

private fun lerpFloat(from: Float, to: Float, fraction: Float): Float = from + (to - from) * fraction

private val nightPalette = SkyPalette(
    top = Color(0xFF08162E), mid = Color(0xFF132E52), horizon = Color(0xFF243A5E),
    hill = Color(0xFF11243C), orb = Color(0xFFFFE6AE), cloud = Color(0xFFDCE8FF),
    bird = Color(0xFF0E1E33), star = Color(0xFFFFFFFF),
    night = 1f, warmth = 0f, tintR = .38f, tintG = .46f, tintB = .64f
)

private val skyKeyframes = listOf(
    SkyKeyframe(0, nightPalette),
    SkyKeyframe(255, nightPalette),
    SkyKeyframe(
        300,
        SkyPalette(
            top = Color(0xFF2B3468), mid = Color(0xFF8A5A9E), horizon = Color(0xFFFFA37E),
            hill = Color(0xFF33405E), orb = Color(0xFFFFB45A), cloud = Color(0xFFFFC4B2),
            bird = Color(0xFF2E2438), star = Color(0xFFE8EEFF),
            night = .65f, warmth = .85f, tintR = .66f, tintG = .56f, tintB = .62f
        )
    ),
    SkyKeyframe(
        390,
        SkyPalette(
            top = Color(0xFF6D5BD0), mid = Color(0xFFFF8FAB), horizon = Color(0xFFFFC98A),
            hill = Color(0xFF66785E), orb = Color(0xFFFFCF7A), cloud = Color(0xFFFFDCC8),
            bird = Color(0xFF46324E), star = Color(0xFFFFF3E0),
            night = .12f, warmth = 1f, tintR = .94f, tintG = .82f, tintB = .72f
        )
    ),
    SkyKeyframe(
        480,
        SkyPalette(
            top = Color(0xFF2F8DE4), mid = Color(0xFF8ED4FF), horizon = Color(0xFFDFF6FF),
            hill = Color(0xFF639C68), orb = Color(0xFFFFE6AE), cloud = Color.White,
            bird = Color(0xFF27405E), star = Color.White,
            night = 0f, warmth = 0f, tintR = 1f, tintG = 1f, tintB = 1f
        )
    ),
    SkyKeyframe(
        720,
        SkyPalette(
            top = Color(0xFF2485E8), mid = Color(0xFF6FC2FF), horizon = Color(0xFFD8F3FF),
            hill = Color(0xFF5B9A63), orb = Color(0xFFFFEBB0), cloud = Color.White,
            bird = Color(0xFF27405E), star = Color.White,
            night = 0f, warmth = 0f, tintR = 1f, tintG = 1f, tintB = 1f
        )
    ),
    SkyKeyframe(
        960,
        SkyPalette(
            top = Color(0xFF3A8FE0), mid = Color(0xFF83C6F7), horizon = Color(0xFFF2EFD2),
            hill = Color(0xFF6A9A5F), orb = Color(0xFFFFDF8A), cloud = Color(0xFFFFF6E8),
            bird = Color(0xFF2A445F), star = Color.White,
            night = 0f, warmth = 0f, tintR = 1f, tintG = .99f, tintB = .96f
        )
    ),
    SkyKeyframe(
        1050,
        SkyPalette(
            top = Color(0xFF6056B8), mid = Color(0xFFFF9E64), horizon = Color(0xFFFFC46B),
            hill = Color(0xFF77704F), orb = Color(0xFFFFB45A), cloud = Color(0xFFFFC9A8),
            bird = Color(0xFF3D324E), star = Color(0xFFFFF3E0),
            night = .08f, warmth = .55f, tintR = .98f, tintG = .88f, tintB = .74f
        )
    ),
    SkyKeyframe(
        1125,
        SkyPalette(
            top = Color(0xFF50409A), mid = Color(0xFFFF6B4A), horizon = Color(0xFFFFBE6B),
            hill = Color(0xFF5E4B55), orb = Color(0xFFFF8A3D), cloud = Color(0xFFFFA98A),
            bird = Color(0xFF352A45), star = Color(0xFFFFEEDD),
            night = .35f, warmth = 1f, tintR = .96f, tintG = .74f, tintB = .58f
        )
    ),
    SkyKeyframe(
        1170,
        SkyPalette(
            top = Color(0xFF2C2A63), mid = Color(0xFF8A517E), horizon = Color(0xFFFF8A5C),
            hill = Color(0xFF2E3852), orb = Color(0xFFFFD9A0), cloud = Color(0xFFFFB49A),
            bird = Color(0xFF1E2A3F), star = Color(0xFFFFEEDD),
            night = .6f, warmth = .7f, tintR = .74f, tintG = .64f, tintB = .68f
        )
    ),
    SkyKeyframe(1260, nightPalette),
    SkyKeyframe(1440, nightPalette)
)

internal fun skyPalette(minute: Int): SkyPalette {
    val normalized = ((minute % 1440) + 1440) % 1440
    val index = skyKeyframes.indexOfFirst { normalized < it.minute } - 1
    val from = skyKeyframes[index.coerceAtLeast(0)]
    val to = skyKeyframes[index.coerceAtLeast(0) + 1]
    val fraction = (normalized - from.minute).toFloat() / (to.minute - from.minute)
    if (fraction == 0f || from.palette === to.palette) return from.palette
    val a = from.palette
    val b = to.palette
    return SkyPalette(
        top = lerp(a.top, b.top, fraction), mid = lerp(a.mid, b.mid, fraction),
        horizon = lerp(a.horizon, b.horizon, fraction), hill = lerp(a.hill, b.hill, fraction),
        orb = lerp(a.orb, b.orb, fraction), cloud = lerp(a.cloud, b.cloud, fraction),
        bird = lerp(a.bird, b.bird, fraction), star = lerp(a.star, b.star, fraction),
        night = lerpFloat(a.night, b.night, fraction), warmth = lerpFloat(a.warmth, b.warmth, fraction),
        tintR = lerpFloat(a.tintR, b.tintR, fraction), tintG = lerpFloat(a.tintG, b.tintG, fraction),
        tintB = lerpFloat(a.tintB, b.tintB, fraction)
    )
}

@Composable
internal fun HomeSky(
    minute: Int,
    tokens: HostelPaletteTokens,
    modifier: Modifier,
    loginBanner: Boolean = false
) {
    val time = remember(minute) { skyTime(minute) }
    val blendTop = loginBanner && !tokens.isDark
    val darkBlossom = loginBanner && tokens == GirlsBlossomDarkPalette
    val blossom = darkBlossom || (blendTop && tokens == GirlsBlossomLightPalette)
    val palette = remember(minute, blossom, darkBlossom) {
        val sky = skyPalette(minute)
        if (!blossom) sky else sky.copy(
            top = lerp(if (darkBlossom) Color(0xFF9B4C76) else Color(0xFFE995B1), Color(0xFF361C38), sky.night),
            mid = lerp(if (darkBlossom) Color(0xFFE38C9E) else Color(0xFFF6AFBF), Color(0xFF56304B), sky.night),
            horizon = lerp(Color(0xFFFFDECE), Color(0xFF734662), sky.night),
            hill = lerp(Color(0xFFBA6E8C), Color(0xFF47243D), sky.night)
        )
    }
    val reduced = rememberReducedMotion()
    val phase = remember { mutableStateOf(0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(reduced, lifecycle) {
        if (reduced) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                phase.value = (System.currentTimeMillis() % 60000L) / 60000f
                delay(100)
            }
        }
    }

    val campus = ImageBitmap.imageResource(R.drawable.campus_hostel)
    val tint = remember(palette) {
        ColorFilter.colorMatrix(ColorMatrix().apply {
            setToScale(palette.tintR, palette.tintG, palette.tintB, 1f)
        })
    }

    // Isolate the alpha mask so the real sign-in backdrop shows through the sky.
    val layer = if (blendTop) modifier.graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    } else modifier
    Canvas(layer) {
        val w = size.width
        val h = size.height
        val motion = if (reduced) 0f else phase.value * 2f * PI.toFloat()
        // The sky follows campus time independently of the app theme.
        val base = when {
            darkBlossom && time.daylight -> Color(0xFFCA7999)
            blossom -> tokens.canvasBg
            !time.daylight -> tokens.canvasBg
            tokens.isDark -> Color(0xFFACD9F2)
            else -> Color(0xFFE5F3FF)
        }
        drawRect(
            Brush.verticalGradient(
                0f to palette.top, .48f to palette.mid, .74f to palette.horizon, 1f to base
            )
        )
        val radius = minOf(28.dp.toPx(), w * .072f)
        val x = w * (.50f + .10f * time.progress)
        val y = h * (.52f - .16f * sin(PI * time.progress).toFloat())
        val center = Offset(x, y)
        if (time.daylight) {
            if (palette.warmth > 0f) {
                drawCircle(
                    Brush.radialGradient(
                        listOf(palette.orb.copy(alpha = .6f * palette.warmth), palette.orb.copy(alpha = 0f)),
                        center, radius * 2.4f
                    ),
                    radius * 2.4f, center
                )
            }
            drawCircle(palette.orb, radius, center)
            repeat(3) { i ->
                val dx = sin(motion + i) * 14.dp.toPx()
                drawLine(
                    palette.cloud.copy(alpha = .82f),
                    Offset(x - radius * 1.55f + dx, y + i * 9.dp.toPx()),
                    Offset(x + dx, y + i * 9.dp.toPx()), 4.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            }
            if (minute < 8 * 60) {
                repeat(3) { i ->
                    val bird = Offset(w * .57f + i * 18.dp.toPx(), h * .31f - i % 2 * 7.dp.toPx())
                    for (direction in listOf(-1, 1)) {
                        drawLine(palette.bird, bird, bird + Offset(direction * 5.dp.toPx(), -3.dp.toPx()), 1.dp.toPx())
                    }
                }
            }
        } else {
            repeat(28) { i ->
                val point = Offset(w * (.51f + (i * 37 % 49) / 100f), h * (.27f + (i * 17 % 25) / 100f))
                if ((point - center).getDistance() > radius * 1.1f) {
                    drawCircle(
                        palette.star.copy(alpha = palette.night),
                        (1f + .35f * cos(i + motion * 6)).dp.toPx(), point
                    )
                }
            }
            val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, radius)) }
            val shade = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(center - Offset(radius * .46f, radius * .37f), radius))
            }
            drawPath(Path.combine(PathOperation.Difference, moon, shade), palette.orb)
        }

        val hill = Path().apply {
            moveTo(0f, h * .93f)
            cubicTo(w * .32f, h * .78f, w * .56f, h * 1.15f, w, h * .62f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(hill, palette.hill)
        drawRect(
            Brush.horizontalGradient(
                0f to base.copy(alpha = .88f), .5f to base.copy(alpha = .78f), 1f to base.copy(alpha = 0f),
                startX = 0f, endX = w * .72f
            ),
            topLeft = Offset.Zero, size = Size(w * .72f, h)
        )
        // Keep the daytime ridge visible against both light and dark canvases.
        if (time.daylight) {
            val ridge = Path().apply {
                moveTo(0f, h * .73f)
                cubicTo(w * .16f, h * .62f, w * .24f, h * .92f, w * .58f, h * .76f)
                lineTo(w, h * .66f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            val shadow = when {
                tokens.isDark -> tokens.canvasBg
                blossom -> Color(0xFF692E51)
                else -> Color(0xFF163957)
            }
            drawPath(ridge, lerp(palette.mid, shadow, .36f))
            drawPath(hill, lerp(palette.mid, shadow, .66f))
        }
        // Preserve the facade's 2:1 aspect ratio and leave the left side clear for text.
        val width = minOf(w * .62f, 224.dp.toPx()).toInt()
        val height = width / 2
        val left = w.toInt() - width
        val top = h.toInt() - height
        drawImage(
            image = campus, dstOffset = IntOffset(left, top),
            dstSize = IntSize(width, height), colorFilter = tint
        )
        if (palette.night > 0f) {
            // Upper window bays measured on the 1024 x 512 campus artwork.
            val unit = width / 1024f
            for (bay in 0..14) {
                val brightness = (palette.night * 3 - (bay * 7 % 4)).coerceIn(0f, 1f)
                if (brightness == 0f) continue
                val windowX = left + (73 + bay * 60) * unit
                drawRect(
                    Color(0xFFFFD88B).copy(alpha = brightness * .8f),
                    Offset(windowX, top + 252 * unit), Size(25 * unit, 28 * unit)
                )
            }
        }
        drawPath(Path().apply {
            moveTo(0f, h * .92f)
            cubicTo(w * .5f, h * .86f, w * .7f, h * 1.1f, w, h * .91f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }, tokens.canvasBg)
        if (blendTop) {
            drawRect(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    endY = h * .32f
                ),
                blendMode = BlendMode.DstIn
            )
        }
    }
}
