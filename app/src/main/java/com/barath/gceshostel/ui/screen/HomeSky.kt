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
import androidx.compose.ui.graphics.Brush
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

internal data class SkyTime(val daylight: Boolean, val progress: Float, val warmth: Float)

internal fun skyTime(minute: Int): SkyTime {
    val hour = minute / 60f
    val day = hour >= 5f && hour < 19f
    val progress = if (day) (hour - 5f) / 14f else ((hour + 5f) % 24f) / 10f
    val warmth = when {
        !day -> 0f
        hour < 8 -> (8f - hour) / 3f
        else -> ((hour - 16f) / 3f).coerceAtLeast(0f)
    }
    return SkyTime(day, progress, warmth)
}

@Composable
internal fun HomeSky(minute: Int, tokens: HostelPaletteTokens, modifier: Modifier) {
    val time = remember(minute) { skyTime(minute) }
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
    val night = when {
        !time.daylight -> 1f
        minute < 360 -> (360 - minute) / 60f
        else -> ((minute - 1050) / 90f).coerceIn(0f, 1f)
    }
    val tint = remember(night, tokens.isDark) {
        val shade = if (tokens.isDark) .24f + .55f * night else .62f * night
        ColorFilter.colorMatrix(ColorMatrix().apply {
            setToScale(1f - shade, 1f - shade * .85f, 1f - shade * .58f, 1f)
        })
    }

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val motion = if (reduced) 0f else phase.value * 2f * PI.toFloat()
        val dark = tokens.isDark
        val base = tokens.canvasBg
        val blue = tokens.brandContainerActive
        val sky = if (time.daylight) blue else if (dark) Color(0xFF102B49) else Color(0xFFA9BEDF)
        val gold = Color(0xFFFFB45A)
        val horizon = lerp(base, gold, time.warmth * if (dark) .15f else .58f)
        drawRect(Brush.verticalGradient(listOf(lerp(base, sky, .64f), horizon, base)))
        val radius = minOf(34.dp.toPx(), w * .085f)
        val x = w * (.76f + .12f * time.progress)
        val y = h * (.52f - .16f * sin(PI * time.progress).toFloat())
        val center = Offset(x, y)
        if (time.daylight) {
            drawCircle(lerp(Color(0xFFFFE6AE), gold, time.warmth), radius, center)
            repeat(3) { i ->
                val dx = sin(motion + i) * 14.dp.toPx()
                drawLine(
                    Color.White.copy(alpha = if (dark) .26f else .76f),
                    Offset(x - radius * 1.55f + dx, y + i * 9.dp.toPx()),
                    Offset(x + dx, y + i * 9.dp.toPx()), 4.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            }
            if (minute < 8 * 60) {
                repeat(3) { i ->
                    val bird = Offset(w * .57f + i * 18.dp.toPx(), h * .31f - i % 2 * 7.dp.toPx())
                    for (direction in listOf(-1, 1)) {
                        drawLine(tokens.subtitleInk, bird, bird + Offset(direction * 5.dp.toPx(), -3.dp.toPx()), 1.dp.toPx())
                    }
                }
            }
        } else {
            repeat(28) { i ->
                val point = Offset(w * (.51f + (i * 37 % 49) / 100f), h * (.27f + (i * 17 % 25) / 100f))
                if ((point - center).getDistance() > radius * 1.1f) {
                    drawCircle(if (dark) Color.White else Color(0xFF445E88),
                        (1f + .35f * cos(i + motion * 6)).dp.toPx(), point)
                }
            }
            val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, radius)) }
            val shade = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(center - Offset(radius * .46f, radius * .37f), radius))
            }
            drawPath(Path.combine(PathOperation.Difference, moon, shade), Color(0xFFFFE6AE))
        }

        val hill = Path().apply {
            moveTo(0f, h * .93f)
            cubicTo(w * .32f, h * .78f, w * .56f, h * 1.15f, w, h * .62f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(hill, lerp(base, tokens.brandPrimary, if (dark) .26f else .46f))
        // Preserve the facade's 2:1 aspect ratio and leave the left side clear for text.
        val width = minOf(w * .62f, 224.dp.toPx()).toInt()
        val height = width / 2
        val left = w.toInt() - width
        val top = h.toInt() - height
        drawImage(
            image = campus, dstOffset = IntOffset(left, top),
            dstSize = IntSize(width, height), colorFilter = tint
        )
        if (night > 0f) {
            // Upper window bays measured on the 1024 x 512 campus artwork.
            val unit = width / 1024f
            for (bay in 0..14) {
                val brightness = (night * 3 - (bay * 7 % 4)).coerceIn(0f, 1f)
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
        }, base)
    }
}
