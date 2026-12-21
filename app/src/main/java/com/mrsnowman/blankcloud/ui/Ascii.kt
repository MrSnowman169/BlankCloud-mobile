package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * The ASCII style: the interface of the terminal version, on a phone. Frames are drawn with
 * box characters in a monospace face, bars with blocks, and covers as pixel art: the half-block
 * picture the desktop shows with X (cover.go, Render mode 1), turning around its vertical axis.
 */

private val mono = FontFamily.Monospace

private fun TextMeasurer.line(text: String, color: Color, size: TextUnit): TextLayoutResult =
    measure(text, TextStyle(color = color, fontSize = size, fontFamily = mono), softWrap = false, maxLines = 1)

/** Width and height of one character cell of the monospace face at [size]. */
private fun TextMeasurer.cell(size: TextUnit): Pair<Float, Float> {
    val r = line("──────────", Color.White, size)
    return r.size.width / 10f to r.size.height.toFloat()
}

/** A frame of box characters around the element: ┌──┐ │ │ └──┘ (or ╔═╗ when [double]). */
fun Modifier.asciiBox(color: Color, double: Boolean = false, size: TextUnit = 11.sp): Modifier = composed {
    val tm = rememberTextMeasurer()
    drawWithCache {
        val (cw, ch) = tm.cell(size)
        val cols = (this.size.width / cw).toInt().coerceAtLeast(2)
        val rows = (this.size.height / ch).toInt().coerceAtLeast(1)
        val g = if (double) "═║╔╗╚╝" else "─│┌┐└┘" // line, side, corners
        val top = tm.line(g[2] + g[0].toString().repeat(cols - 2) + g[3], color, size)
        val bottom = tm.line(g[4] + g[0].toString().repeat(cols - 2) + g[5], color, size)
        val side = tm.line(g[1].toString(), color, size)
        val x0 = (this.size.width - cols * cw) / 2
        val y0 = (this.size.height - rows * ch) / 2
        onDrawWithContent {
            drawContent()
            drawText(top, topLeft = Offset(x0, y0))
            if (rows >= 2) drawText(bottom, topLeft = Offset(x0, y0 + (rows - 1) * ch))
            for (r in 1 until rows - 1) {
                drawText(side, topLeft = Offset(x0, y0 + r * ch))
                drawText(side, topLeft = Offset(x0 + (cols - 1) * cw, y0 + r * ch))
            }
        }
    }
}

/** A line of one character across the element, vertically in its middle: ──────── */
fun Modifier.asciiRule(color: Color, char: String = "─", size: TextUnit = 11.sp): Modifier = composed {
    val tm = rememberTextMeasurer()
    drawWithCache {
        val (cw, ch) = tm.cell(size)
        val cols = (this.size.width / cw).toInt().coerceAtLeast(1)
        val l = tm.line(char.repeat(cols), color, size)
        onDrawWithContent { drawContent(); drawText(l, topLeft = Offset(0f, (this.size.height - ch) / 2)) }
    }
}

/** A ──── line along the top edge of the element, with room made for it. */
fun Modifier.asciiTopRule(color: Color, size: TextUnit = 11.sp): Modifier = composed {
    val tm = rememberTextMeasurer()
    drawWithCache {
        val (cw, _) = tm.cell(size)
        val l = tm.line("─".repeat((this.size.width / cw).toInt().coerceAtLeast(1)), color, size)
        onDrawWithContent { drawContent(); drawText(l, topLeft = Offset(0f, 0f)) }
    }.padding(top = 10.dp)
}

/** [frame] [ ] brackets at both ends of a button, in the middle of its height. */
fun Modifier.asciiBrackets(color: Color, size: TextUnit = 15.sp): Modifier = composed {
    val tm = rememberTextMeasurer()
    drawWithCache {
        val l = tm.line("[", color, size); val r = tm.line("]", color, size)
        onDrawWithContent {
            drawContent()
            val y = (this.size.height - l.size.height) / 2
            drawText(l, topLeft = Offset(0f, y))
            drawText(r, topLeft = Offset(this.size.width - r.size.width, y))
        }
    }
}

/** A text bar ████████░░░░ across the width; [frac] 0…1 of it is done. */
fun DrawScope.drawAsciiBar(tm: TextMeasurer, frac: Float, done: Color, rest: Color, size: TextUnit = 13.sp) {
    val (cw, ch) = tm.cell(size)
    val cols = (this.size.width / cw).toInt().coerceAtLeast(1)
    val n = (cols * frac.coerceIn(0f, 1f) + 0.5f).toInt()
    val y = (this.size.height - ch) / 2
    if (n > 0) drawText(tm.line("█".repeat(n), done, size), topLeft = Offset(0f, y))
    if (n < cols) drawText(tm.line("░".repeat(cols - n), rest, size), topLeft = Offset(n * cw, y))
}

@Composable
fun AsciiBar(frac: Float, modifier: Modifier = Modifier, size: TextUnit = 13.sp) {
    val p = pal
    val tm = rememberTextMeasurer()
    Canvas(modifier) { drawAsciiBar(tm, frac, p.a, p.dim.copy(alpha = 0.6f), size) }
}

/** The cover as an n × n grid of colors (null until it is read; the same picture is read once). */
@Composable
fun rememberPixels(url: String, n: Int): IntArray? {
    val ctx = LocalContext.current
    var px by remember(url, n) { mutableStateOf(pixelCache["$n|$url"]) }
    LaunchedEffect(url, n) {
        if (url.isEmpty() || px != null) return@LaunchedEffect
        px = runCatching {
            val res = coil3.SingletonImageLoader.get(ctx).execute(coil3.request.ImageRequest.Builder(ctx).data(url).size(n * 4).allowHardware(false).build())
            val bmp = res.image?.toBitmap() ?: return@runCatching null
            // the middle square, each pixel the average of its area (as RenderFlat on the desktop)
            val side = minOf(bmp.width, bmp.height)
            val sq = android.graphics.Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
            val small = android.graphics.Bitmap.createScaledBitmap(sq, n, n, true)
            IntArray(n * n).also { small.getPixels(it, 0, n, 0, 0, n, n) }
        }.getOrNull()?.also { pixelCache["$n|$url"] = it }
    }
    return px
}

private val pixelCache = object : LinkedHashMap<String, IntArray>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, IntArray>?) = size > 120
}

/** No cover: rings of the theme's colors, like the desktop's placeholder. */
private fun placeholder(n: Int, p: Palette): IntArray = IntArray(n * n) { i ->
    val x = i % n - n / 2f; val y = i / n - n / 2f
    val d = kotlin.math.sqrt(x * x + y * y) / (n / 2f)
    val c = lerp(lerp(p.c, p.a, ((sin(d * 9f) + 1) / 2)), p.deep, d.coerceIn(0f, 1f) * 0.7f)
    android.graphics.Color.rgb((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
}

/**
 * The pixel-art cover of the player: a card of n × n colored blocks turning around its vertical
 * axis while the music plays, seen in perspective, with a chrome glint sweeping over the front
 * and a dark tinted back — the desktop's half-block cover (cover.go, Render).
 */
@Composable
fun PixelCover(url: String, playing: Boolean, modifier: Modifier = Modifier, n: Int = 40) {
    val p = pal
    val px = rememberPixels(url, n) ?: remember(n, p.a, p.c) { placeholder(n, p) }
    val deg = rememberSpin(playing, 14f)
    Canvas(modifier) {
        val angle = Math.toRadians(deg.toDouble()).toFloat()
        val cs = cos(angle); val sn = sin(angle)
        val d = 3.2f // camera distance: the strength of the perspective
        val back = cs < 0
        val shade = 0.35f + 0.65f * abs(cs)
        val glint = ((angle / (2 * Math.PI.toFloat()) * 3f) % 1f) * 3.2f - 1.6f
        val cell = minOf(size.width, size.height) / n
        val ox = (size.width - cell * n) / 2; val oy = (size.height - cell * n) / 2
        for (row in 0 until n) for (col in 0 until n) {
            val sx = (col + 0.5f) / n * 2 - 1
            val sy = (row + 0.5f) / n * 2 - 1
            val den = d * cs + sx * sn
            if (abs(den) < 1e-4f) continue
            val x = sx * d / den
            if (x < -1 || x > 1) continue
            val s = d / (d - x * sn)
            val y = sy / s
            if (y < -1 || y > 1) continue
            val tx = ((x + 1) / 2 * (n - 1) + 0.5f).toInt().coerceIn(0, n - 1)
            val ty = ((y + 1) / 2 * (n - 1) + 0.5f).toInt().coerceIn(0, n - 1)
            val c = px[ty * n + (if (back) n - 1 - tx else tx)]
            var r = (c shr 16 and 255).toFloat(); var g = (c shr 8 and 255).toFloat(); var b = (c and 255).toFloat()
            var k = shade
            if (back) { // the back: mirrored, darker, tinted
                k *= 0.45f
                r = r * 0.4f + 120f * 0.6f; g = g * 0.4f + 110f * 0.6f; b = b * 0.4f + 190f * 0.6f
            } else {
                val gl = 1 - abs((x + y * 0.5f) - glint) * 2.2f
                if (gl > 0) { r += gl * 120; g += gl * 120; b += gl * 140 }
            }
            drawRect(Color((r * k).coerceIn(0f, 255f) / 255f, (g * k).coerceIn(0f, 255f) / 255f, (b * k).coerceIn(0f, 255f) / 255f),
                Offset(ox + col * cell, oy + row * cell), Size(cell + 0.6f, cell + 0.6f))
        }
    }
}

/** A small flat pixel-art cover for lists and the mini player. */
@Composable
fun PixelThumb(url: String, size: Dp = 44.dp, n: Int = 12, modifier: Modifier = Modifier) {
    val p = pal
    val px = rememberPixels(url, n) ?: remember(n, p.a, p.c) { placeholder(n, p) }
    Canvas(modifier.size(size)) { drawPixels(px, n) }
}

/** A flat pixel grid filling the element (playlist mosaics). */
@Composable
fun PixelArt(url: String, modifier: Modifier, n: Int = 16) {
    val p = pal
    val px = rememberPixels(url, n) ?: remember(n, p.a, p.c) { placeholder(n, p) }
    Canvas(modifier) { drawPixels(px, n) }
}

private fun DrawScope.drawPixels(px: IntArray, n: Int) {
    val cw = size.width / n; val ch = size.height / n
    for (i in px.indices) drawRect(Color(px[i] or (0xFF shl 24)), Offset(i % n * cw, i / n * ch), Size(cw + 0.6f, ch + 0.6f))
}
