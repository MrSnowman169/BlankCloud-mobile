package com.mrsnowman.blankcloud.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrsnowman.blankcloud.net.Sources
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Karaoke, as on the desktop: the line being sung stands exactly in the middle of the room it
 * has, large and bright, filling with color as it is sung; the others shrink and fade with
 * distance. The text glides to the next line. A tap on a line jumps to it; a drag looks ahead.
 */
@Composable
fun LyricsView(lyr: Sources.Lyrics?, state: String, pos: () -> Double, dur: Double, sizeStep: Int, modifier: Modifier = Modifier, onSeek: ((Double) -> Unit)? = null) {
    val p = pal
    if (lyr == null || lyr.lines.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) { T(S(if (state == "loading") "k.search" else "k.none"), color = p.dim, size = 16.sp) }
        return
    }
    var now by remember { mutableDoubleStateOf(pos()) }
    LaunchedEffect(lyr) { while (true) withFrameNanos { now = pos() } }
    val cur by remember(lyr, dur) {
        derivedStateOf {
            if (lyr.synced) lyr.lines.indexOfLast { it.at <= now + 0.15 }
            else if (dur > 0) ((now / dur) * lyr.lines.size).toInt().coerceIn(0, lyr.lines.size - 1) else 0
        }
    }
    val centers = remember(lyr) { IntArray(lyr.lines.size) }
    var measured by remember(lyr) { mutableIntStateOf(0) }
    val scroll = remember(lyr) { Animatable(0f) }
    var manual by remember(lyr) { mutableFloatStateOf(0f) } // looking ahead with a finger; lets go by itself
    LaunchedEffect(cur, measured) {
        if (measured == 0) return@LaunchedEffect
        val c = centers.getOrElse(cur.coerceAtLeast(0)) { 0 }.toFloat()
        if (scroll.value == 0f && scroll.targetValue == 0f) scroll.snapTo(c) else scroll.animateTo(c, spring(dampingRatio = 0.9f, stiffness = 70f))
    }
    LaunchedEffect(manual) { if (manual != 0f) { delay(3500); val a = Animatable(manual); a.animateTo(0f, tween(500)) { manual = value } } }
    val big = (17 + sizeStep * 5).sp
    Box(modifier.clipToBounds().pointerInput(lyr) { detectVerticalDragGestures { ch, dy -> ch.consume(); manual -= dy } }) {
        Layout(content = {
            lyr.lines.forEachIndexed { i, l ->
                val end = lyr.lines.getOrNull(i + 1)?.at ?: (l.at + 4)
                LyricLine(l.text, i - cur, big,
                    fill = { if (lyr.synced) ((now - l.at) / (end - l.at).coerceAtLeast(0.3)).toFloat().coerceIn(0f, 1f) else 0f },
                    onClick = if (lyr.synced && onSeek != null) ({ onSeek(l.at); manual = 0f }) else null)
            }
        }) { ms, c ->
            val w = Constraints(minWidth = c.maxWidth, maxWidth = c.maxWidth)
            val ps = ms.map { it.measure(w) }
            var y = 0
            var changed = false
            ps.forEachIndexed { i, pl -> val ctr = y + pl.height / 2; if (centers[i] != ctr) { centers[i] = ctr; changed = true }; y += pl.height }
            if (changed || measured == 0) measured++
            layout(c.maxWidth, c.maxHeight) {
                val off = c.maxHeight / 2f - scroll.value - manual
                var yy = 0
                for (pl in ps) {
                    val top = yy + off
                    if (top + pl.height > -c.maxHeight / 2 && top < c.maxHeight * 1.5f) pl.place(0, top.roundToInt())
                    yy += pl.height
                }
            }
        }
        if (!lyr.synced) T(S("k.plain"), Modifier.align(Alignment.TopCenter).padding(4.dp), color = p.dim, size = 11.sp)
    }
}

/** [d] is the distance from the line being sung: 0 is the line itself, negative is already sung. */
@Composable
private fun LyricLine(text: String, d: Int, size: TextUnit, fill: () -> Float, onClick: (() -> Unit)?) {
    val p = pal
    val s = sty
    val isCur = d == 0
    val scale by animateFloatAsState(if (isCur) 1f else 0.74f, spring(dampingRatio = 0.8f, stiffness = 120f), label = "ls")
    val alpha by animateFloatAsState(if (isCur) 1f else (0.62f - abs(d) * 0.11f).coerceAtLeast(0.12f), tween(350), label = "la")
    val shown = if (s.upper) text.uppercase() else text
    Box(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 7.dp).graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha },
        contentAlignment = Alignment.Center,
    ) {
        val base = TextStyle(fontSize = size, fontFamily = s.font, fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center, lineHeight = size * 1.22f)
        if (isCur) {
            val f = fill()
            Text(shown, style = base.copy(brush = Brush.horizontalGradient(0f to p.b, f.coerceAtLeast(0.001f) to p.a, (f + 0.02f).coerceAtMost(1f) to p.text, 1f to p.text)))
        } else Text(shown, style = base.copy(color = if (d < 0) p.dim else p.text))
    }
}
