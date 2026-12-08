package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.net.Sources
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Degrees that grow while [playing] — a record that keeps its angle when paused. */
@Composable
fun rememberSpin(playing: Boolean, secPerTurn: Float = 8f): Float {
    var deg by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now -> deg = (deg + (now - last) / 1e9f * 360f / secPerTurn) % 360f; last = now }
    }
    return deg
}

@Composable
private fun Art(url: String, modifier: Modifier) {
    val p = pal
    Box(modifier.background(Brush.linearGradient(listOf(p.c, p.deep))), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.MusicNote, null, Modifier.fillMaxSize(0.4f), tint = p.text.copy(alpha = 0.35f))
        if (url.isNotEmpty()) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/**
 * The cover the way the style shows it: a spinning record (legacy), a cassette (retro),
 * a hologram (cyber), an ensō (zen), a planet with a moon on its orbit (cosmos).
 * [progress] 0…1 moves the tape / the moon.
 */
@Composable
fun CoverArt(url: String, playing: Boolean, modifier: Modifier = Modifier, progress: Float = 0f, onClick: (() -> Unit)? = null) {
    val p = pal
    val s = sty
    val click = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    when (s) {
        Style.Legacy -> {
            val deg = rememberSpin(playing)
            Box(modifier.aspectRatio(1f).clip(CircleShape).then(click).rotate(deg), contentAlignment = Alignment.Center) {
                Art(url, Modifier.fillMaxSize())
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2
                    for (k in 1..5) drawCircle(Color.Black.copy(alpha = 0.16f), r * (0.36f + k * 0.11f), style = Stroke(1.dp.toPx()))
                    drawCircle(Color.Black.copy(alpha = 0.35f), r, style = Stroke(r * 0.06f))
                    drawCircle(p.bg, r * 0.17f)
                    drawCircle(p.a, r * 0.17f, style = Stroke(2.dp.toPx()))
                    drawCircle(p.text, r * 0.035f)
                }
            }
        }
        Style.Retro -> {
            val deg = rememberSpin(playing, 3f)
            Box(modifier.aspectRatio(1.58f).background(lerp(p.deep, p.c, 0.35f)).border(2.dp, p.dim).then(click).padding(8.dp)) {
                Row(Modifier.fillMaxSize()) {
                    Art(url, Modifier.fillMaxSize().weight(0.42f).border(2.dp, p.text))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(0.58f)) {
                        Box(Modifier.fillMaxWidth().height(18.dp).background(p.text), contentAlignment = Alignment.CenterStart) {
                            T(" SIDE A", color = p.bg, size = 11.sp, bold = true)
                        }
                        Canvas(Modifier.fillMaxSize().padding(top = 6.dp).background(Color.Black)) {
                            val cy = size.height * 0.48f
                            val rMax = size.height * 0.40f
                            fun reel(cx: Float, fill: Float) {
                                drawCircle(lerp(p.deep, p.dim, 0.6f), rMax * (0.45f + 0.55f * fill), Offset(cx, cy))
                                drawCircle(p.text, rMax * 0.36f, Offset(cx, cy))
                                drawCircle(Color.Black, rMax * 0.16f, Offset(cx, cy))
                                for (k in 0 until 3) {
                                    val a = (deg + k * 120f) * PI.toFloat() / 180f
                                    drawLine(Color.Black, Offset(cx + cos(a) * rMax * 0.16f, cy + sin(a) * rMax * 0.16f), Offset(cx + cos(a) * rMax * 0.34f, cy + sin(a) * rMax * 0.34f), 3.dp.toPx())
                                }
                            }
                            reel(size.width * 0.27f, 1f - progress)
                            reel(size.width * 0.73f, progress)
                            drawRect(Brush.horizontalGradient(listOf(p.a, p.b)), Offset(0f, size.height - 6.dp.toPx()), Size(size.width, 6.dp.toPx()))
                        }
                    }
                }
            }
        }
        Style.Cyber -> {
            val t = frameTime()
            val shape = CutCornerShape(topEnd = 22.dp, bottomStart = 22.dp)
            Box(modifier.aspectRatio(1f).then(click)) {
                Art(url, Modifier.fillMaxSize().padding(8.dp).clip(shape).drawWithContent {
                    drawContent()
                    drawRect(p.a.copy(alpha = 0.16f))
                    val step = 3.dp.toPx()
                    var y = 0f
                    while (y < size.height) { drawRect(Color.Black.copy(alpha = 0.28f), Offset(0f, y), Size(size.width, step / 2)); y += step }
                    val by = (t * 0.35f % 1.3f - 0.15f) * size.height // the scanning beam
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, cyberYellow.copy(alpha = 0.35f), Color.Transparent), by - 30f, by + 30f), Offset(0f, by - 30f), Size(size.width, 60f))
                })
                Canvas(Modifier.fillMaxSize()) {
                    val l = size.width * 0.14f; val w = 3.dp.toPx()
                    drawLine(p.a, Offset(0f, 0f), Offset(l, 0f), w); drawLine(p.a, Offset(0f, 0f), Offset(0f, l), w)
                    drawLine(cyberMagenta, Offset(size.width, size.height), Offset(size.width - l, size.height), w)
                    drawLine(cyberMagenta, Offset(size.width, size.height), Offset(size.width, size.height - l), w)
                }
            }
        }
        Style.Zen -> {
            val deg = rememberSpin(playing, 40f)
            Box(modifier.aspectRatio(1f).then(click), contentAlignment = Alignment.Center) {
                Art(url, Modifier.fillMaxSize(0.72f).clip(CircleShape).rotate(deg))
                Canvas(Modifier.fillMaxSize().rotate(deg * 0.5f)) {
                    // the ensō: one brush stroke, thick where it starts, thin where it ends, never closed
                    val r = size.minDimension / 2 * 0.9f
                    val c = Offset(size.width / 2, size.height / 2)
                    val n = 90
                    for (k in 0 until n) {
                        val f = k / n.toFloat()
                        val a0 = (-200f + f * 325f) * PI.toFloat() / 180f
                        val a1 = (-200f + (f + 1.2f / n) * 325f) * PI.toFloat() / 180f
                        drawLine(p.text.copy(alpha = 0.85f - 0.55f * f), Offset(c.x + cos(a0) * r, c.y + sin(a0) * r), Offset(c.x + cos(a1) * r, c.y + sin(a1) * r),
                            (r * 0.10f) * (1f - 0.8f * f) + 1f, StrokeCap.Round)
                    }
                }
            }
        }
        Style.Cosmos -> {
            val deg = rememberSpin(playing, 30f)
            Box(modifier.aspectRatio(1f).then(click), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Brush.radialGradient(listOf(p.a.copy(alpha = 0.28f), Color.Transparent), radius = size.minDimension * 0.5f), size.minDimension * 0.5f)
                }
                Art(url, Modifier.fillMaxSize(0.62f).clip(CircleShape).rotate(deg).drawWithContent {
                    drawContent()
                })
                Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2, size.height / 2)
                    val pr = size.minDimension * 0.31f
                    // the night side
                    drawCircle(Brush.linearGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)), Offset(c.x - pr * 0.3f, c.y - pr * 0.5f), Offset(c.x + pr, c.y + pr)), pr, c)
                    drawCircle(p.a.copy(alpha = 0.5f), pr, c, style = Stroke(1.5.dp.toPx()))
                    // the orbit and the moon that travels with the track
                    val rx = size.width * 0.47f; val ry = size.height * 0.16f
                    val n = 72
                    for (k in 0 until n) {
                        val a = k / n.toFloat() * 2 * PI.toFloat()
                        val done = k / n.toFloat() <= progress
                        val behind = sin(a) < 0 && kotlin.math.abs(cos(a)) < 0.62f
                        if (!behind) drawCircle(if (done) p.b else p.dim.copy(alpha = 0.5f), if (done) 1.6.dp.toPx() else 1.dp.toPx(), Offset(c.x - cos(a) * rx, c.y + sin(a) * ry))
                    }
                    val ma = progress * 2 * PI.toFloat()
                    drawCircle(p.play, 5.dp.toPx(), Offset(c.x - cos(ma) * rx, c.y + sin(ma) * ry))
                }
            }
        }
    }
}

/** Small square cover for lists and the mini player. */
@Composable
fun Thumb(url: String, size: Dp = 46.dp) {
    val s = sty
    val shape = when (s) { Style.Zen, Style.Cosmos -> CircleShape; Style.Cyber -> CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp); Style.Retro -> RoundedCornerShape(0.dp); else -> RoundedCornerShape(6.dp) }
    Art(url, Modifier.size(size).clip(shape))
}

/** Progress line with a handle; drag or tap to seek. */
@Composable
fun SeekBar(pos: Double, dur: Double, modifier: Modifier = Modifier, onSeek: (Double) -> Unit) {
    val p = pal
    val s = sty
    var drag by remember { mutableStateOf<Float?>(null) }
    val frac = drag ?: if (dur > 0) (pos / dur).toFloat().coerceIn(0f, 1f) else 0f
    Canvas(
        modifier.fillMaxWidth().height(28.dp)
            .pointerInput(dur) { detectTapGestures { o -> if (dur > 0) onSeek((o.x / size.width).coerceIn(0f, 1f) * dur) } }
            .pointerInput(dur) {
                detectDragGestures(onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { drag?.let { if (dur > 0) onSeek(it * dur) }; drag = null }, onDragCancel = { drag = null }) { ch, _ ->
                    drag = (ch.position.x / size.width).coerceIn(0f, 1f)
                }
            }
    ) {
        val cy = size.height / 2
        val x = size.width * frac
        when (s) {
            Style.Cyber -> { // a segmented charge bar
                val n = 40; val gap = 2.dp.toPx(); val w = (size.width - gap * (n - 1)) / n
                for (k in 0 until n) drawRect(if (k / n.toFloat() < frac) (if (k % 10 == 9) cyberYellow else p.a) else p.deep, Offset(k * (w + gap), cy - 5.dp.toPx()), Size(w, 10.dp.toPx()))
            }
            Style.Retro -> {
                drawRect(p.deep, Offset(0f, cy - 4.dp.toPx()), Size(size.width, 8.dp.toPx()))
                drawRect(Brush.horizontalGradient(listOf(p.c, p.a)), Offset(0f, cy - 4.dp.toPx()), Size(x, 8.dp.toPx()))
                drawRect(p.b, Offset(x - 3.dp.toPx(), cy - 9.dp.toPx()), Size(6.dp.toPx(), 18.dp.toPx()))
            }
            Style.Zen -> {
                drawLine(p.dim.copy(alpha = 0.5f), Offset(0f, cy), Offset(size.width, cy), 1.dp.toPx())
                drawLine(p.text, Offset(0f, cy), Offset(x, cy), 1.dp.toPx())
                drawCircle(p.text, 4.dp.toPx(), Offset(x, cy))
            }
            else -> {
                drawLine(p.deep, Offset(0f, cy), Offset(size.width, cy), 4.dp.toPx(), StrokeCap.Round)
                drawLine(Brush.horizontalGradient(listOf(p.a, p.b)), Offset(0f, cy), Offset(x, cy), 4.dp.toPx(), StrokeCap.Round)
                drawCircle(p.text, 7.dp.toPx(), Offset(x, cy))
                drawCircle(p.b, 4.dp.toPx(), Offset(x, cy))
            }
        }
    }
}

/** Bars that dance while music plays (decorative: driven by time, not by the signal). */
@Composable
fun Visualizer(playing: Boolean, modifier: Modifier = Modifier, bars: Int = 24) {
    val p = pal
    val t = if (playing) frameTime() else 0f
    Canvas(modifier) {
        val gap = 3.dp.toPx(); val w = (size.width - gap * (bars - 1)) / bars
        for (k in 0 until bars) {
            val v = if (playing) (0.25f + 0.75f * ((sin(t * (2.1f + k % 5 * 0.7f) + k * 1.3f) + sin(t * 3.7f + k * 0.4f)) / 4f + 0.5f)).coerceIn(0.06f, 1f) else 0.08f
            val h = size.height * v
            drawRect(lerp(p.a, p.b, k / bars.toFloat()).copy(alpha = 0.85f), Offset(k * (w + gap), size.height - h), Size(w, h))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(t: Track, index: Int = -1, current: Boolean = false, sub: String? = null, trailing: String? = null, onMore: (() -> Unit)? = null, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val p = pal
    val s = sty
    Row(
        Modifier.fillMaxWidth().then(if (current && s != Style.Zen) Modifier.background(p.a.copy(alpha = 0.10f)) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLong ?: onMore).padding(horizontal = 14.dp, vertical = if (s == Style.Zen) 11.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (s == Style.Cyber && index >= 0) { T("%04X".format(0x400 + index * 16), color = if (current) cyberYellow else p.dim, size = 11.sp); Spacer(Modifier.width(8.dp)) }
        if (s == Style.Retro && index >= 0) { T("%02d".format(index + 1), color = p.dim, size = 13.sp); Spacer(Modifier.width(8.dp)) }
        if (s != Style.Zen || t.cover.isNotEmpty()) { Thumb(t.cover, if (s == Style.Zen) 38.dp else 46.dp); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            T(t.title, color = if (current) p.play else p.text, bold = current, size = 15.sp)
            T(sub ?: t.artist, color = p.dim, size = 12.sp)
        }
        val tag = when (t.source) { "yt" -> "YT" to Color(0xFFE8667A); "sc" -> "SC" to Color(0xFFF0A060); "sp" -> "SP" to Color(0xFF5FD38A); else -> null }
        if (tag != null && s != Style.Zen) { T(tag.first, color = tag.second, size = 11.sp, bold = true); Spacer(Modifier.width(8.dp)) }
        T(trailing ?: if (t.duration > 0) fmtDur(t.duration.toDouble()) else "", color = if (current) p.play else p.dim, size = 12.sp)
        if (onMore != null) IconBtn(Icons.Rounded.MoreVert, size = 36.dp, tint = p.dim, onClick = onMore)
    }
}

/** prev · play · next with optional side buttons, sized for a thumb. */
@Composable
fun Transport(
    playing: Boolean, buffering: Boolean, modifier: Modifier = Modifier, big: Dp = 68.dp,
    onPrev: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit,
) {
    val p = pal
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icons.Rounded.SkipPrevious, size = big * 0.78f, onClick = onPrev)
        Box(contentAlignment = Alignment.Center) {
            IconBtn(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, size = big, filled = true, onClick = onToggle)
            if (buffering) androidx.compose.material3.CircularProgressIndicator(Modifier.size(big + 8.dp), color = p.b, strokeWidth = 2.dp)
        }
        IconBtn(Icons.Rounded.SkipNext, size = big * 0.78f, onClick = onNext)
    }
}

@Composable
fun ModeRow(liked: Boolean, wave: Boolean, shuffle: Boolean, repeat: Int, modifier: Modifier = Modifier, onLike: () -> Unit, onWave: () -> Unit, onShuffle: () -> Unit, onRepeat: () -> Unit) {
    val p = pal
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        IconBtn(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, tint = if (liked) p.play else p.text, on = liked, desc = S("m.like"), onClick = onLike)
        IconBtn(Icons.Rounded.Waves, on = wave, desc = S("p.wave"), onClick = onWave)
        IconBtn(Icons.Rounded.Shuffle, on = shuffle, desc = S("p.shuffle"), onClick = onShuffle)
        Box(contentAlignment = Alignment.BottomEnd) {
            IconBtn(when (repeat) { 2 -> Icons.Rounded.RepeatOne; 3 -> Icons.Rounded.GraphicEq; else -> Icons.Rounded.Repeat }, on = repeat != 0, desc = S("p.rep$repeat"), onClick = onRepeat)
        }
    }
}

/**
 * Karaoke, the same idea as on the desktop: the line being sung is large and bright in the
 * middle, the others fade with distance. [pos] is asked every frame.
 */
@Composable
fun LyricsView(lyr: Sources.Lyrics?, state: String, pos: () -> Double, dur: Double, sizeStep: Int, modifier: Modifier = Modifier) {
    val p = pal
    if (lyr == null || lyr.lines.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) { T(S(if (state == "loading") "k.search" else "k.none"), color = p.dim, size = 16.sp) }
        return
    }
    val t = frameTime() // re-reads the position every frame
    val now = remember(t) { pos() }
    val cur = if (lyr.synced) lyr.lines.indexOfLast { it.at <= now + 0.15 } else if (dur > 0) ((now / dur) * lyr.lines.size).toInt().coerceIn(0, lyr.lines.size - 1) else 0
    val list = rememberLazyListState()
    BoxWithConstraints(modifier) {
        val half = with(androidx.compose.ui.platform.LocalDensity.current) { (maxHeight / 2).roundToPx() }
        LaunchedEffect(cur, half) { if (cur >= 0) list.animateScrollToItem(cur, -half + half / 5) }
        val big = (14 + sizeStep * 5).sp
        LazyColumn(Modifier.fillMaxSize(), state = list, horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = maxHeight / 2)) {
            itemsIndexed(lyr.lines) { i, l ->
                val d = kotlin.math.abs(i - cur)
                val isCur = i == cur
                // how much of the line is sung: by the time to the next line
                val fill = if (isCur && lyr.synced) {
                    val end = lyr.lines.getOrNull(i + 1)?.at ?: (l.at + 4)
                    ((now - l.at) / (end - l.at).coerceAtLeast(0.3)).toFloat().coerceIn(0f, 1f)
                } else 0f
                Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = if (isCur) 12.dp else 6.dp).alpha(if (isCur) 1f else (0.62f - d * 0.11f).coerceAtLeast(0.14f)), contentAlignment = Alignment.Center) {
                    if (isCur) {
                        androidx.compose.material3.Text(
                            if (sty.upper) l.text.uppercase() else l.text,
                            style = androidx.compose.ui.text.TextStyle(
                                brush = Brush.horizontalGradient(0f to p.b, fill.coerceAtLeast(0.001f) to p.a, (fill + 0.02f).coerceAtMost(1f) to p.text, 1f to p.text),
                                fontSize = big, fontFamily = sty.font, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = big * 1.25f,
                            ),
                        )
                    } else T(l.text, color = if (i < cur) p.dim else p.text, size = (13 + sizeStep).sp, lines = 3, align = TextAlign.Center)
                }
            }
        }
        if (!lyr.synced) T(S("k.plain"), Modifier.align(Alignment.TopCenter).padding(4.dp), color = p.dim, size = 11.sp)
    }
}
