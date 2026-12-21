package com.mrsnowman.blankcloud.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.mrsnowman.blankcloud.player.Spectrum
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** A control gives way under the finger and springs back. */
fun Modifier.pressScale(src: InteractionSource, to: Float = 0.92f): Modifier = composed {
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) to else 1f, spring(dampingRatio = 0.45f, stiffness = 700f), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }
}

/** A row slides and fades in when it first shows; the first rows of a list come one after another. */
fun Modifier.appear(index: Int = 0): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (index in 0..14) delay(index * 24L)
        a.animateTo(1f, tween(280))
    }
    graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 28f }
}

/**
 * The sound as the interface sees it, eased frame by frame: bars rise at once and fall softly.
 * Reading [tick] inside a draw block redraws it every frame without recomposing anything.
 */
class Levels {
    val bands = FloatArray(Spectrum.BANDS)
    var beat by mutableFloatStateOf(0f)
    var tick by mutableIntStateOf(0)
    private var t = 0f

    fun step(playing: Boolean, dt: Float) {
        t += dt
        val f = if (playing) Spectrum.now() else null
        val k = (dt * 60f).coerceIn(0.3f, 3f)
        var b = 0f
        for (i in bands.indices) {
            val target = when {
                !playing -> 0.03f
                f != null -> f.bands[i]
                // nothing to analyse (a format the tap cannot read): a calm idle motion, clearly not the beat
                else -> 0.16f + 0.12f * (sin(t * (1.1f + i % 5 * 0.3f) + i * 1.3f) + 1f) / 2f
            }
            val rate = if (target > bands[i]) 0.62f else 0.13f
            bands[i] += (target - bands[i]) * min(1f, rate * k)
        }
        if (f != null) b = f.beat
        beat = if (b > beat) beat + (b - beat) * min(1f, 0.8f * k) else beat * (1f - min(0.9f, 0.10f * k))
        tick++
    }
}

@Composable
fun rememberLevels(playing: Boolean): Levels {
    val lv = remember { Levels() }
    LaunchedEffect(playing) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now -> lv.step(playing, ((now - last) / 1e9f).coerceIn(0f, 0.1f)); last = now }
    }
    return lv
}

val vizKinds = listOf("bars", "mirror", "wave", "dots", "orb", "off")

/** The strip visualizer, live from the signal. "orb" is drawn around the cover instead, "off" draws nothing. */
@Composable
fun Visualizer(lv: Levels, kind: String, modifier: Modifier = Modifier) {
    val p = pal
    val s = sty
    Canvas(modifier) {
        lv.tick
        val n = Spectrum.BANDS
        val gap = if (s == Style.Retro || s == Style.Ascii) 4.dp.toPx() else 3.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        fun col(i: Int) = when (s) {
            Style.Cyber -> if (lv.bands[i] > 0.82f) cyberYellow else lerp(p.a, cyberMagenta, i / n.toFloat())
            Style.Zen -> p.text.copy(alpha = 0.75f)
            else -> lerp(p.a, p.b, i / n.toFloat())
        }
        when (kind) {
            "mirror" -> for (i in 0 until n) {
                val h = max(2.dp.toPx(), size.height * lv.bands[i])
                drawRoundRect(col(i), Offset(i * (w + gap), (size.height - h) / 2), Size(w, h), if (s.mono) CornerRadius.Zero else CornerRadius(w / 2))
            }
            "wave" -> {
                val path = Path()
                val line = Path()
                fun y(i: Int) = size.height * (1f - 0.94f * lv.bands[i.coerceIn(0, n - 1)])
                path.moveTo(0f, size.height); path.lineTo(0f, y(0)); line.moveTo(0f, y(0))
                for (i in 1 until n) {
                    val x0 = (i - 1) * size.width / (n - 1); val x1 = i * size.width / (n - 1); val mx = (x0 + x1) / 2
                    path.cubicTo(mx, y(i - 1), mx, y(i), x1, y(i)); line.cubicTo(mx, y(i - 1), mx, y(i), x1, y(i))
                }
                path.lineTo(size.width, size.height); path.close()
                drawPath(path, Brush.verticalGradient(listOf(p.a.copy(alpha = 0.45f), Color.Transparent)))
                drawPath(line, Brush.horizontalGradient(listOf(p.a, p.b)), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            }
            "dots" -> {
                val rows = max(3, (size.height / (w + gap)).toInt())
                val cell = size.height / rows
                for (i in 0 until n) {
                    val lit = (lv.bands[i] * rows + 0.3f).toInt()
                    for (r in 0 until rows) {
                        val on = r < lit
                        val c = if (on) (if (r >= rows - 1) p.play else col(i)) else p.deep.copy(alpha = 0.6f)
                        val o = Offset(i * (w + gap) + w / 2, size.height - (r + 0.5f) * cell)
                        if (s.mono) drawRect(c, Offset(o.x - w / 2, o.y - cell * 0.36f), Size(w, cell * 0.72f)) else drawCircle(c, min(w, cell) * 0.42f, o)
                    }
                }
            }
            "bars" -> for (i in 0 until n) {
                val h = max(2.dp.toPx(), size.height * lv.bands[i])
                when (s) {
                    Style.Retro, Style.Ascii -> { // stacked blocks, like a hi-fi display
                        val blocks = (h / (5.dp.toPx())).toInt().coerceAtLeast(1)
                        for (k in 0 until blocks) drawRect(if (k * 5.dp.toPx() > size.height * 0.75f) p.play else col(i), Offset(i * (w + gap), size.height - (k + 1) * 5.dp.toPx()), Size(w, 3.5.dp.toPx()))
                    }
                    Style.Zen -> drawLine(col(i), Offset(i * (w + gap) + w / 2, size.height), Offset(i * (w + gap) + w / 2, size.height - h), 1.5.dp.toPx(), StrokeCap.Round)
                    else -> drawRoundRect(Brush.verticalGradient(listOf(col(i), col(i).copy(alpha = 0.35f)), size.height - h, size.height), Offset(i * (w + gap), size.height - h), Size(w, h),
                        if (s == Style.Cyber) CornerRadius.Zero else CornerRadius(w / 2.5f))
                }
            }
        }
    }
}

/** The pulsar: the spectrum bent into a ring around the cover, breathing with the beat. Call from a square draw area. */
fun DrawScope.drawOrb(lv: Levels, p: Palette, inner: Float) {
    val n = Spectrum.BANDS
    val c = Offset(size.width / 2, size.height / 2)
    val room = (size.minDimension / 2 - inner).coerceAtLeast(4f)
    val r0 = inner + room * 0.12f * lv.beat
    for (k in 0 until n * 2) { // mirrored halves: the ring closes without a seam
        val i = if (k < n) k else 2 * n - 1 - k
        val a = (k / (n * 2f)) * 2 * PI.toFloat() - PI.toFloat() / 2
        val len = room * (0.10f + 0.85f * lv.bands[i])
        drawLine(lerp(p.a, p.b, i / n.toFloat()).copy(alpha = 0.9f), Offset(c.x + cos(a) * r0, c.y + sin(a) * r0), Offset(c.x + cos(a) * (r0 + len), c.y + sin(a) * (r0 + len)), 3.dp.toPx(), StrokeCap.Round)
    }
}
