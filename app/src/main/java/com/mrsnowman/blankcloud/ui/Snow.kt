package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/*
 * Snow with weight. Every flake has a place and a speed: it falls at the speed its size allows,
 * is carried by a wind that comes in gusts, and is pushed aside by a finger. The near, large flakes
 * land on what stands in their way — buttons, the tab bar, the mini player — and lie there as a drift
 * that levels itself, slides off the edges, is blown off by a strong gust and is knocked down by a touch.
 * Every one to three minutes the weather changes: from a few flakes to a blizzard and back.
 */

/** Which sheet of the interface a control belongs to: snow lies only on the one on top (0 the app, 1 the player). */
val LocalSnowLayer = compositionLocalOf { 0 }

object SnowField {
    var on by mutableStateOf(false)
    /** The sheet that is in front now. */
    var top = 0

    class Surface(val layer: Int) {
        var l = 0f; var t = 0f; var r = 0f
        var open = false           // its top edge is on the screen and not cut by a scrolling list
        var h = FloatArray(0)      // the drift along the top edge, px, one value per [bin]
        var rl = 0f; var rr = 0f   // the upper corners: how far in they reach, px
        var cut = false            // cut off straight, not round
        var base = FloatArray(0)   // how far below [t] the real edge is in each bin
        var hold = FloatArray(0)   // how well snow stays there: 1 on the flat, 0 on a steep side

        /** The outline of the upper edge for [bins] columns: round corners go down as a circle does. */
        fun shape(bins: Int, bin: Float) {
            h = FloatArray(bins); base = FloatArray(bins); hold = FloatArray(bins)
            for (b in 0 until bins) {
                val cx = (b + 0.5f) * bin; val w = r - l
                val rad: Float; val into: Float // the corner this column is in, how far from its inner end
                if (cx < rl) { rad = rl; into = rl - cx } else if (w - cx < rr) { rad = rr; into = rr - (w - cx) } else { rad = 0f; into = 0f }
                if (rad < 1f) { hold[b] = 1f; continue }
                if (cut) { base[b] = into; hold[b] = 0.4f; continue }
                val up = kotlin.math.sqrt(max(0f, rad * rad - into * into))
                base[b] = rad - up
                hold[b] = ((up / rad - 0.5f) / 0.5f).coerceIn(0f, 1f) // nothing stays on a side steeper than 60°
            }
        }
    }

    val surfaces = ArrayList<Surface>()

    // the finger: where it is and whether it has just come down
    var fx = -1f; var fy = -1f; var fDown = false; var fTap = false
}

/** Snow can lie on this control, along the upper edge of its [shape]. Costs nothing while it does not snow. */
fun Modifier.snowy(shape: Shape = RectangleShape): Modifier = composed {
    if (!SnowField.on) return@composed this
    val layer = LocalSnowLayer.current
    val s = remember { SnowField.Surface(layer) }
    DisposableEffect(Unit) { SnowField.surfaces.add(s); onDispose { SnowField.surfaces.remove(s) } }
    val density = LocalDensity.current
    onGloballyPositioned { c ->
        val b = c.boundsInRoot()
        val cs = shape as? CornerBasedShape
        val size = Size(c.size.width.toFloat(), c.size.height.toFloat())
        val most = min(size.width, size.height) / 2
        val rl = cs?.topStart?.toPx(size, density)?.coerceAtMost(most) ?: 0f
        val rr = cs?.topEnd?.toPx(size, density)?.coerceAtMost(most) ?: 0f
        if (rl != s.rl || rr != s.rr) { s.rl = rl; s.rr = rr; s.h = FloatArray(0) } // another shape: the snow lies down anew
        s.cut = cs is CutCornerShape
        s.l = b.left; s.r = b.right; s.t = b.top
        s.open = b.width > 8f && b.height > 4f && abs(c.positionInRoot().y - b.top) < 1f
    }
}

/** Lets the snow feel the finger without taking the touch from anything. */
fun Modifier.snowTouch(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            val c = e.changes.firstOrNull() ?: break
            if (!SnowField.on) { if (!c.pressed) break else continue }
            if (c.pressed) {
                if (!SnowField.fDown) SnowField.fTap = true
                SnowField.fx = c.position.x; SnowField.fy = c.position.y; SnowField.fDown = true
            } else { SnowField.fDown = false; break }
        }
        SnowField.fDown = false
    }
}

private const val MAX = 520

@Composable
fun Snow(modifier: Modifier = Modifier) {
    val d = LocalDensity.current.density
    var frame by remember { mutableIntStateOf(0) }
    // flakes as plain arrays: nothing is allocated while it snows
    val x = remember { FloatArray(MAX) }; val y = remember { FloatArray(MAX) }
    val vx = remember { FloatArray(MAX) }; val vy = remember { FloatArray(MAX) }
    val r = remember { FloatArray(MAX) }; val ph = remember { FloatArray(MAX) }
    val live = remember { BooleanArray(MAX) }
    val sim = remember { object { var w = 0f; var hgt = 0f; var t = 0f; var want = 90f; var have = 0f; var next = 0f; var wind = 0f; var gust = 0f; var gustT = 0f; var relax = 0f; var org = Offset.Zero } }
    val bin = 3f * d
    val path = remember { Path() }

    DisposableEffect(Unit) { SnowField.on = true; onDispose { SnowField.on = false; SnowField.surfaces.clear() } }

    fun spawn(i: Int, fromTop: Boolean) {
        val near = Random.nextFloat()
        r[i] = (0.7f + near * near * 2.9f) * d
        x[i] = Random.nextFloat() * (sim.w + 240f * d) - 120f * d
        y[i] = if (fromTop) -Random.nextFloat() * 60f * d - r[i] else Random.nextFloat() * sim.hgt
        vx[i] = sim.wind; vy[i] = (30f + r[i] / d * 34f) * d
        ph[i] = Random.nextFloat() * 6.28f
        live[i] = true
    }
    /** A handful of snow comes off a drift and falls on. */
    fun shed(s: SnowField.Surface, b: Int, push: Float) {
        var left = s.h[b]; s.h[b] = 0f
        var i = 0
        while (left > 0.6f * d && i < MAX) {
            if (!live[i]) {
                r[i] = (1.6f + Random.nextFloat() * 1.6f) * d
                x[i] = s.l + (b + Random.nextFloat()) * bin; y[i] = s.t + s.base[b] + 2f * d
                vx[i] = push + (Random.nextFloat() - 0.5f) * 90f * d; vy[i] = -Random.nextFloat() * 50f * d
                ph[i] = Random.nextFloat() * 6.28f; live[i] = true
                left -= 1.4f * d
            }
            i++
        }
    }

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f); last = now
            if (sim.w <= 0f) return@withFrameNanos
            sim.t += dt
            // the weather: a new strength every one to three minutes
            if (sim.t >= sim.next) {
                val k = Random.nextFloat()
                sim.want = when { sim.next == 0f -> 110f; k < 0.22f -> 35f; k < 0.55f -> 110f; k < 0.85f -> 240f; else -> 480f }
                sim.next = sim.t + 60f + Random.nextFloat() * 120f
            }
            sim.have += (sim.want - sim.have) * min(1f, dt * 0.25f)
            val heavy = (sim.have / 480f).coerceIn(0f, 1f)
            // the wind: a slow drift that changes sides, and gusts on top of it, stronger in heavy snow
            sim.gustT -= dt
            if (sim.gustT <= 0f) { sim.gust = (Random.nextFloat() - 0.5f) * (60f + 420f * heavy) * d; sim.gustT = 2.5f + Random.nextFloat() * 7f }
            val base = (sin(sim.t * 0.11f) * 26f + sin(sim.t * 0.043f + 1.7f) * 34f) * d * (0.5f + heavy)
            sim.wind += (base + sim.gust - sim.wind) * min(1f, dt * 0.9f)
            sim.gust *= (1f - min(1f, dt * 0.35f))

            // as many flakes in the air as the weather wants
            var n = 0
            for (i in 0 until MAX) if (live[i]) n++
            var need = sim.have.toInt() - n
            if (need > 0) { var i = 0; var per = 1 + (need / 20); while (i < MAX && per > 0) { if (!live[i]) { spawn(i, sim.t > 0.3f); per-- }; i++ } }

            val surf = SnowField.surfaces
            val topL = SnowField.top
            val fingerR = 70f * d
            for (i in 0 until MAX) {
                if (!live[i]) continue
                val near = (r[i] / d - 0.7f) / 2.9f                       // 0 far … 1 near
                val fall = (30f + r[i] / d * 34f) * d
                val sway = sin(sim.t * (0.9f + near) + ph[i]) * 16f * d
                val tx = sim.wind * (0.45f + near * 0.75f) + sway
                vx[i] += (tx - vx[i]) * min(1f, dt * 1.6f)
                vy[i] += (fall - vy[i]) * min(1f, dt * 1.3f)
                if (SnowField.fDown) { // the finger pushes the air
                    val dx = x[i] - SnowField.fx; val dy = y[i] - SnowField.fy
                    val q = dx * dx + dy * dy
                    if (q < fingerR * fingerR && q > 1f) { val k = (1f - q / (fingerR * fingerR)) * 900f * d * dt / kotlin.math.sqrt(q); vx[i] += dx * k; vy[i] += dy * k }
                }
                val py = y[i]
                x[i] += vx[i] * dt; y[i] += vy[i] * dt
                // landing: only the near flakes, only on the sheet in front, only from above
                if (near > 0.38f && vy[i] > 0f) for (k in surf.indices) {
                    val s = surf[k]
                    if (!s.open || s.layer != topL || x[i] < s.l || x[i] > s.r) continue
                    val b = ((x[i] - s.l) / bin).toInt()
                    if (b < 0 || b >= s.h.size) continue
                    val top = s.t + s.base[b] - s.h[b]
                    if (py <= top && y[i] >= top) {
                        val edge = min(b, s.h.size - 1 - b)
                        val cap = min(8.5f * d * s.hold[b], (edge + 1) * 1.5f * d)   // a drift is a mound: low at the edges
                        if (s.h[b] < cap) {
                            val add = r[i] * 1.5f
                            s.h[b] += add * 0.34f
                            if (b > 0) s.h[b - 1] += add * 0.22f
                            if (b < s.h.size - 1) s.h[b + 1] += add * 0.22f
                            if (b > 1) s.h[b - 2] += add * 0.11f
                            if (b < s.h.size - 2) s.h[b + 2] += add * 0.11f
                            live[i] = false
                        }
                        break
                    }
                }
                if (y[i] > sim.hgt + 12f * d || x[i] < -160f * d || x[i] > sim.w + 160f * d) live[i] = false
            }

            // the drifts: sized to their control, levelled, blown and knocked off
            sim.relax += dt
            val doRelax = sim.relax > 0.05f
            if (doRelax) sim.relax = 0f
            val blow = abs(sim.wind) > 150f * d
            for (k in surf.indices) {
                val s = surf[k]
                val bins = max(0, ((s.r - s.l) / bin).toInt())
                if (s.h.size != bins) s.shape(bins, bin)
                if (bins == 0) continue
                if (SnowField.fTap && s.layer == topL && SnowField.fx >= s.l && SnowField.fx <= s.r && SnowField.fy >= s.t - 16f * d && SnowField.fy <= s.t + 90f * d) {
                    val c = ((SnowField.fx - s.l) / bin).toInt()
                    for (b in max(0, c - 14)..min(bins - 1, c + 14)) if (s.h[b] > 0.5f * d) shed(s, b, (b - c) * 6f * d)
                }
                if (!doRelax) continue
                for (b in 0 until bins - 1) { // snow does not stand in a wall: it slides to the lower side
                    val diff = s.h[b] - s.h[b + 1]
                    if (abs(diff) > 1.6f * d) { val m = diff * 0.22f; s.h[b] -= m; s.h[b + 1] += m }
                }
                for (b in 0 until bins) {
                    if (s.h[b] <= 0f) continue
                    val over = s.h[b] - 8.5f * d * s.hold[b]               // on a round side it slips away
                    if (over > 0f && s.base[b] > 0f) s.h[b] -= over * 0.25f
                    s.h[b] -= 0.0004f * d * (1.6f - heavy)                 // it settles and melts, faster in a light snowfall
                    if (blow && s.h[b] > 2f * d && Random.nextFloat() < 0.012f) shed(s, b, sim.wind * 0.6f)
                    if (s.h[b] < 0f) s.h[b] = 0f
                }
            }
            SnowField.fTap = false
            frame++
        }
    }

    Canvas(modifier.fillMaxSize().onGloballyPositioned { sim.org = it.positionInRoot() }) {
        frame // redraw every frame
        sim.w = size.width; sim.hgt = size.height
        val ox = -sim.org.x; val oy = -sim.org.y
        val white = Color.White
        for (i in 0 until MAX) {
            if (!live[i]) continue
            val near = (r[i] / d - 0.7f) / 2.9f
            drawCircle(white.copy(alpha = 0.28f + near * 0.62f), r[i], Offset(x[i] + ox, y[i] + oy))
        }
        val topL = SnowField.top
        for (s in SnowField.surfaces) {
            if (!s.open || s.layer != topL || s.h.size < 3) continue
            var any = false
            for (v in s.h) if (v > 0.4f) { any = true; break }
            if (!any) continue
            path.reset()
            val y0 = s.t + oy + 1f
            val n = s.h.size
            path.moveTo(s.l + ox, y0 + if (s.rl > 0f) s.base[0] else 0f)
            for (b in 0 until n) path.lineTo(s.l + ox + (b + 0.5f) * bin, y0 + s.base[b] - s.h[b])
            path.lineTo(s.l + ox + n * bin, y0 + if (s.rr > 0f) s.base[n - 1] else 0f)
            // back along the control itself, so the snow hugs its curve
            if (s.rl > 0f || s.rr > 0f) for (b in n - 1 downTo 0) path.lineTo(s.l + ox + (b + 0.5f) * bin, y0 + s.base[b])
            path.close()
            drawPath(path, white.copy(alpha = 0.93f))
        }
    }
}
