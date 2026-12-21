package com.mrsnowman.blankcloud.widget

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.mrsnowman.blankcloud.ui.Palette
import com.mrsnowman.blankcloud.ui.Style
import com.mrsnowman.blankcloud.ui.cyberMagenta
import com.mrsnowman.blankcloud.ui.cyberYellow
import com.mrsnowman.blankcloud.ui.lerp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Draws a widget of any size in any style. Long ones are a strip with the cover on the left, the rest have it on top. */
object WidgetArt {
    class Spec(
        val style: Style, val p: Palette, val title: String, val artist: String, val cover: Bitmap?,
        val playing: Boolean, val liked: Boolean, val repeat: Int, val snow: Boolean,
    )

    /** [keys]: the row of buttons, shared 1:1:3:1:1 (or 1:3:1 without the outer two). [round]: the corners, px; only the lower ones unless [roundTop]. */
    class Art(val bmp: Bitmap, val keys: RectF, val five: Boolean, val round: Float, val roundTop: Boolean)

    private fun Color.i(alpha: Float = 1f): Int = copy(alpha = alpha).toArgb()

    fun draw(s: Spec, w: Int, h: Int, d: Float): Art = Painter(s, w, h, d).run()

    private class Painter(val s: Spec, wi: Int, hi: Int, val d: Float) {
        val w = wi.toFloat(); val h = hi.toFloat()
        val p = s.p
        val st = s.style
        val bmp: Bitmap = Bitmap.createBitmap(wi, hi, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pt = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val wide = w >= h * 1.9f
        val face: Typeface = if (st.mono) Typeface.MONOSPACE else if (st == Style.Zen) Typeface.SERIF else Typeface.SANS_SERIF
        val ink = p.text.i()
        val panel: Color = when (st) { Style.Cyber -> lerp(p.bg, p.deep, 0.30f); Style.Cosmos, Style.Zen -> lerp(p.bg, p.deep, 0.25f); else -> p.panel }

        fun fill(color: Int): Paint { pt.reset(); pt.isAntiAlias = true; pt.isFilterBitmap = true; pt.color = color; return pt }
        fun line(color: Int, width: Float): Paint { fill(color); pt.style = Paint.Style.STROKE; pt.strokeWidth = width; pt.strokeCap = Paint.Cap.ROUND; pt.strokeJoin = Paint.Join.ROUND; return pt }
        fun shade(sh: Shader): Paint { fill(-1); pt.shader = sh; return pt }

        // ---------- shapes ----------

        fun cut(r: RectF, k: Float) = Path().apply {
            moveTo(r.left, r.top); lineTo(r.right - k, r.top); lineTo(r.right, r.top + k); lineTo(r.right, r.bottom)
            lineTo(r.left + k, r.bottom); lineTo(r.left, r.bottom - k); close()
        }
        fun rounded(r: RectF, top: Float, bottom: Float = top) = Path().apply { addRoundRect(r, floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom), Path.Direction.CW) }
        fun oval(r: RectF) = Path().apply { addOval(r, Path.Direction.CW) }

        fun coverShape(r: RectF): Path = when (st) {
            Style.Legacy, Style.Static -> if (wide) oval(r) else Path().apply { addRect(r, Path.Direction.CW) }
            Style.Retro, Style.Ascii -> Path().apply { addRect(r, Path.Direction.CW) }
            Style.Cyber -> cut(r, min(r.height(), r.width()) * 0.14f)
            Style.Zen, Style.Cosmos -> oval(r)
        }

        // ---------- the cover ----------

        fun cover(r: RectF) {
            c.save(); c.clipPath(coverShape(r))
            val b = s.cover
            if (b == null) {
                placeholder(r)
            } else {
                // wide video pictures are cut to the square in the middle: that is where the cover is
                val k = max(r.width() / b.width, r.height() / b.height)
                val m = Matrix().apply { setScale(k, k); postTranslate(r.centerX() - b.width * k / 2, r.centerY() - b.height * k / 2) }
                c.drawBitmap(b, m, fill(-1))
            }
            c.restore()
        }

        /** No cover: a beamed note on five flowing lines. */
        fun placeholder(r: RectF) {
            c.drawRect(r, fill(lerp(p.text, Color.White, 0.6f).i()))
            val u = min(r.width(), r.height()); val x0 = r.centerX() - u / 2; val y0 = r.centerY() - u / 2
            fun x(v: Float) = x0 + v * u
            fun y(v: Float) = y0 + v * u
            val g = LinearGradient(x(0f), 0f, x(1f), 0f, p.bg.i(), lerp(p.dim, Color.White, 0.55f).i(), Shader.TileMode.CLAMP)
            for (k in 0..3) {
                val o = k * 0.105f
                line(-1, u * 0.022f).shader = g
                c.drawPath(Path().apply { moveTo(r.left, y(0.62f + o)); cubicTo(x(0.3f), y(0.30f + o), x(0.62f), y(0.62f + o), r.right, y(0.30f + o)) }, pt)
            }
            fill(-1).shader = LinearGradient(x(0.2f), y(0.8f), x(0.75f), y(0.3f), p.bg.i(), p.dim.i(), Shader.TileMode.CLAMP)
            c.drawPath(Path().apply {
                moveTo(x(0.30f), y(0.34f)); lineTo(x(0.70f), y(0.20f)); lineTo(x(0.70f), y(0.66f)); lineTo(x(0.645f), y(0.66f)); lineTo(x(0.645f), y(0.33f))
                lineTo(x(0.355f), y(0.43f)); lineTo(x(0.355f), y(0.80f)); lineTo(x(0.30f), y(0.80f)); close()
                addOval(RectF(x(0.20f), y(0.72f), x(0.355f), y(0.86f)), Path.Direction.CW); addOval(RectF(x(0.545f), y(0.58f), x(0.70f), y(0.72f)), Path.Direction.CW)
            }, pt)
        }

        /** What frames the cover in the style. */
        fun coverFrame(r: RectF) {
            when (st) {
                Style.Retro, Style.Ascii -> c.drawRect(r, line(p.line.i(), 1.5f * d))
                Style.Cyber -> {
                    c.drawPath(coverShape(r), line(p.a.i(0.8f), 1.5f * d))
                    val l = r.width() * 0.18f
                    line(cyberYellow.i(), 3f * d); c.drawLine(r.left, r.top, r.left + l, r.top, pt); c.drawLine(r.left, r.top, r.left, r.top + l, pt)
                }
                Style.Zen -> { val q = RectF(r).apply { inset(-3.5f * d, -3.5f * d) }; c.drawArc(q, -200f, 318f, false, line(p.text.i(0.75f), 1.6f * d)) }
                Style.Cosmos -> {
                    c.save(); c.rotate(-18f, r.centerX(), r.centerY())
                    val q = RectF(r).apply { inset(-r.width() * 0.10f, r.height() * 0.33f) }
                    c.drawArc(q, 0f, 180f, false, line(p.a.i(0.9f), 1.4f * d))
                    c.drawCircle(q.centerX() + q.width() * 0.35f, q.centerY() + q.height() * 0.36f, 2.6f * d, fill(p.b.i()))
                    c.restore()
                }
                Style.Legacy, Style.Static -> {}
            }
        }

        // ---------- the body ----------

        fun body(shape: Path, all: RectF) {
            when (st) {
                Style.Legacy, Style.Static -> c.drawPath(shape, fill(panel.i()))
                Style.Retro, Style.Ascii -> {
                    c.drawPath(shape, fill(panel.i()))
                    var y = 0f; fill(Color.Black.i(0.16f)); while (y < h) { c.drawRect(0f, y, w, y + 1.5f * d, pt); y += 3f * d }
                    for (k in 0..1) { val q = RectF(all).apply { inset(d + k * 3 * d, d + k * 3 * d) }; c.drawRect(q, line(p.line.i(), 1.4f * d)) }
                }
                Style.Cyber -> {
                    c.drawPath(shape, fill(panel.i(0.94f)))
                    c.save(); c.clipPath(shape)
                    c.drawRect(all, shade(LinearGradient(0f, 0f, 0f, h * 0.6f, cyberMagenta.i(0.14f), 0, Shader.TileMode.CLAMP)))
                    line(p.c.i(0.14f), d); val step = 20 * d
                    var x = step; while (x < w) { c.drawLine(x, 0f, x, h, pt); x += step }
                    var y = step; while (y < h) { c.drawLine(0f, y, w, y, pt); y += step }
                    c.restore()
                    c.drawPath(shape, line(p.a.i(0.55f), 1.5f * d))
                    val l = 22 * d; line(p.a.i(), 4f * d)
                    c.drawLine(0f, 0f, l, 0f, pt); c.drawLine(0f, 0f, 0f, l, pt); c.drawLine(w, h, w - l, h, pt); c.drawLine(w, h, w, h - l, pt)
                }
                Style.Zen -> c.drawPath(shape, shade(RadialGradient(w / 2, h / 2, max(w, h) * 0.7f, lerp(panel, p.text, 0.06f).i(0.94f), panel.i(0.94f), Shader.TileMode.CLAMP)))
                Style.Cosmos -> {
                    c.drawPath(shape, shade(RadialGradient(if (wide) h / 2 else w / 2, if (wide) h / 2 else h * 0.35f, max(w, h) * 0.8f, lerp(p.bg, p.c, 0.45f).i(), lerp(p.bg, p.deep, 0.1f).i(), Shader.TileMode.CLAMP)))
                    val rnd = Random(7)
                    c.save(); c.clipPath(shape)
                    repeat((w * h / (d * d) / 420f).toInt().coerceIn(20, 160)) { val z = rnd.nextFloat(); c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * h, (0.4f + z * 0.9f) * d, fill(lerp(p.text, p.a, z).i(0.2f + 0.6f * rnd.nextFloat()))) }
                    c.restore()
                    c.drawPath(shape, line(p.a.i(0.35f), d))
                }
            }
        }

        // ---------- text ----------

        fun font(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = if (bold) Typeface.create(face, Typeface.BOLD) else face }
        fun say(t: String) = if (st.upper) t.uppercase() else t

        /** One line centred on [cy]. */
        fun text(t: String, x: Float, cy: Float, width: Float, f: TextPaint, center: Boolean = false) {
            if (width < 10 * d || t.isEmpty()) return
            val v = TextUtils.ellipsize(say(t), f, width, TextUtils.TruncateAt.END).toString()
            val m = f.fontMetrics
            c.drawText(v, if (center) x + (width - f.measureText(v)) / 2 else x, cy - (m.ascent + m.descent) / 2, f)
        }

        /** Up to [lines] lines from [top]; gives back the height taken. */
        fun block(t: String, x: Float, top: Float, width: Float, f: TextPaint, lines: Int, center: Boolean): Float {
            if (width < 10 * d) return 0f
            val v = say(t)
            val l = StaticLayout.Builder.obtain(v, 0, v.length, f, width.toInt()).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false)
                .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL).build()
            c.save(); c.translate(x, top); l.draw(c); c.restore()
            return l.height.toFloat()
        }

        /** The thin line under the title that melts at its ends. */
        fun rule(x0: Float, x1: Float, y: Float) {
            val k = (if (st == Style.Cyber) p.a else p.text)
            c.drawRect(x0, y, x1, y + max(1f, d), shade(LinearGradient(x0, 0f, x1, 0f, intArrayOf(k.i(0f), k.i(0.4f), k.i(0f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)))
        }

        // ---------- buttons ----------

        fun tri(x: Float, y: Float, r: Float, dir: Int, color: Int) {
            val path = Path().apply { moveTo(x - dir * r * 0.75f, y - r); lineTo(x + dir * r * 0.95f, y); lineTo(x - dir * r * 0.75f, y + r); close() }
            fill(color); pt.style = Paint.Style.FILL_AND_STROKE; pt.strokeWidth = r * 0.22f; pt.strokeJoin = Paint.Join.ROUND
            c.drawPath(path, pt)
        }
        fun skip(x: Float, y: Float, r: Float, dir: Int, color: Int) {
            tri(x - dir * r * 0.25f, y, r * 0.72f, dir, color)
            c.drawLine(x + dir * r, y - r * 0.85f, x + dir * r, y + r * 0.85f, line(color, r * 0.32f))
        }
        fun playPause(x: Float, y: Float, r: Float, color: Int) {
            if (!s.playing) { tri(x + r * 0.06f, y, r, 1, color); return }
            fill(color)
            for (k in intArrayOf(-1, 1)) { val q = RectF(x + k * r * 0.52f - r * 0.28f, y - r, x + k * r * 0.52f + r * 0.28f, y + r); c.drawRoundRect(q, r * 0.16f, r * 0.16f, pt) }
        }
        fun heart(x: Float, y: Float, r: Float) {
            val q = Path().apply {
                moveTo(x, y + r * 0.95f); cubicTo(x - r * 1.5f, y - r * 0.1f, x - r * 1.0f, y - r * 1.15f, x - r * 0.45f, y - r * 0.9f)
                cubicTo(x - r * 0.2f, y - r * 0.85f, x, y - r * 0.6f, x, y - r * 0.5f)
                cubicTo(x, y - r * 0.6f, x + r * 0.2f, y - r * 0.85f, x + r * 0.45f, y - r * 0.9f)
                cubicTo(x + r * 1.0f, y - r * 1.15f, x + r * 1.5f, y - r * 0.1f, x, y + r * 0.95f); close()
            }
            c.drawPath(q, if (s.liked) fill(p.a.i()) else line(ink, r * 0.22f))
        }
        fun repeatIcon(x: Float, y: Float, r: Float) {
            val on = s.repeat != 0
            val col = if (on) p.a.i() else ink
            val a = r * 0.85f; val b = r * 0.6f
            line(col, r * 0.22f)
            c.drawPath(Path().apply { moveTo(x - a, y - b * 0.15f); lineTo(x - a, y - b); lineTo(x + a * 0.65f, y - b) }, pt)
            c.drawPath(Path().apply { moveTo(x + a, y + b * 0.15f); lineTo(x + a, y + b); lineTo(x - a * 0.65f, y + b) }, pt)
            tri(x + a * 0.85f, y - b, r * 0.28f, 1, col); tri(x - a * 0.85f, y + b, r * 0.28f, -1, col)
            val mark = when (s.repeat) { 2 -> "1"; 3 -> "≈"; else -> "" }
            if (mark.isNotEmpty()) { val f = font(r * 0.95f, col, true); c.drawText(mark, x - f.measureText(mark) / 2, y - (f.fontMetrics.ascent + f.fontMetrics.descent) / 2, f) }
        }

        /** The play button: what lies under it belongs to the style. */
        fun playKey(x: Float, y: Float, r: Float, bare: Boolean) {
            val q = RectF(x - r, y - r, x + r, y + r)
            var col = p.bg.i()
            if (bare) col = ink
            else when (st) {
                Style.Legacy, Style.Static -> {
                    c.drawCircle(x, y, r * 1.55f, shade(RadialGradient(x, y, r * 1.55f, intArrayOf(p.a.i(0.5f), p.a.i(0.42f), p.a.i(0f)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)))
                    c.drawCircle(x, y, r, fill(p.a.i()))
                }
                Style.Retro, Style.Ascii -> {
                    c.drawRect(q, fill(p.a.i()))
                    line(Color.White.i(0.35f), 2 * d).strokeCap = Paint.Cap.BUTT; c.drawLine(q.left, q.top, q.right, q.top, pt); c.drawLine(q.left, q.top, q.left, q.bottom, pt)
                    line(Color.Black.i(0.55f), 2 * d).strokeCap = Paint.Cap.BUTT; c.drawLine(q.left, q.bottom, q.right, q.bottom, pt); c.drawLine(q.right, q.top, q.right, q.bottom, pt)
                }
                Style.Cyber -> { c.drawPath(cut(q, r * 0.45f), fill(cyberYellow.i())); col = Color.Black.i() }
                Style.Zen -> { c.drawCircle(x, y, r, line(p.text.i(0.7f), 1.3f * d)); col = ink }
                Style.Cosmos -> {
                    c.drawCircle(x, y, r * 1.5f, shade(RadialGradient(x, y, r * 1.5f, p.a.i(0.5f), p.a.i(0f), Shader.TileMode.CLAMP)))
                    c.drawCircle(x, y, r, shade(LinearGradient(q.left, q.top, q.right, q.bottom, p.a.i(), p.b.i(), Shader.TileMode.CLAMP)))
                }
            }
            playPause(x, y, r * if (bare) 0.95f else 0.42f, col)
        }

        fun keys(z: RectF, five: Boolean, icon: Float, play: Float, bare: Boolean) {
            val u = z.width() / if (five) 7f else 5f
            val y = z.centerY()
            var x = z.left
            if (five) { heart(x + u / 2, y, icon); x += u }
            skip(x + u / 2, y, icon, -1, ink); x += u
            playKey(x + u * 1.5f, y, play, bare); x += 3 * u
            skip(x + u / 2, y, icon, 1, ink); x += u
            if (five) repeatIcon(x + u / 2, y, icon * 1.1f)
        }

        // ---------- snow that lies ----------

        fun drift(x0: Float, x1: Float, y: Float, top: Float) {
            if (!s.snow || x1 - x0 < 12 * d) return
            val path = Path(); path.moveTo(x0, y)
            val n = ((x1 - x0) / (3 * d)).toInt()
            for (k in 0..n) {
                val t = k / n.toFloat()
                val edge = min(1f, min(t, 1 - t) * 9)
                val v = 0.55f + 0.28f * sin(t * 13f + 1f) + 0.17f * sin(t * 37f + 2f)
                path.lineTo(x0 + (x1 - x0) * t, y - top * edge * v)
            }
            path.lineTo(x1, y); path.close()
            c.drawPath(path, fill(Color.White.i(0.93f)))
        }

        // ---------- the two layouts ----------

        fun run(): Art = if (wide) strip() else tall()

        fun strip(): Art {
            val all = RectF(0f, 0f, w, h)
            val legacy = st == Style.Legacy
            val round = when (st) { Style.Legacy, Style.Static -> h / 2; Style.Cosmos -> min(h / 2, 28 * d); Style.Zen -> 14 * d; else -> 0f }
            val shape = if (st == Style.Cyber) cut(all, min(18 * d, h * 0.2f)) else rounded(all, round)
            body(shape, all)
            val pad = if (legacy) h * 0.066f else max(8 * d, h * 0.11f)
            val cv = RectF(pad, pad, h - pad, h - pad)
            if (st == Style.Cosmos) cv.offset(4 * d, 0f)
            if (legacy) { // the light around the cover
                c.save(); c.clipPath(shape)
                val g = p.text
                c.drawCircle(cv.centerX(), cv.centerY(), h * 0.72f, shade(RadialGradient(cv.centerX(), cv.centerY(), h * 0.72f, intArrayOf(g.i(0.30f), g.i(0.26f), g.i(0f)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)))
                c.restore()
            }
            cover(cv); coverFrame(cv)
            val x0 = cv.right + h * 0.07f + 5 * d
            val x1 = w - if (legacy) h * 0.34f else max(12 * d, pad)
            val tw = x1 - x0
            val fs = (h * 0.165f).coerceIn(11 * d, 24 * d)
            val ty = h * if (legacy) 0.205f else 0.22f
            text(s.title, x0, ty, if (legacy) w - h * 0.2f - x0 else tw, font(fs, ink, (st == Style.Retro || st == Style.Ascii) || st == Style.Cyber))
            val ry = ty + fs * 0.85f
            rule(x0 - 6 * d, x1 + if (legacy) h * 0.1f else 0f, ry)
            drift(x0, x0 + tw * 0.8f, ry, 4 * d)
            val fs2 = fs * 0.74f
            if (h > 64 * d) text(s.artist, x0, ry + fs2 * 1.1f, tw, font(fs2, p.dim.i()))
            val five = tw > 5 * 38 * d
            val cy = h * 0.79f
            val half = min(h - cy, max(22 * d, h * 0.2f))
            val z = RectF(x0 - 4 * d, cy - half, x1, cy + half)
            val icon = min((h * 0.085f).coerceIn(6.5f * d, 13 * d), z.width() / (if (five) 7f else 5f) * 0.33f)
            val bare = legacy || h < 80 * d
            keys(z, five, icon, if (bare) icon * 1.15f else min(h * 0.16f, 24 * d), bare)
            z.bottom = h; z.top = max(ry + fs2 * 1.8f, h * 0.5f) // a finger is bigger than an icon
            return art(z, five, round, true)
        }

        fun tall(): Art {
            val all = RectF(0f, 0f, w, h)
            val legacy = st == Style.Legacy
            val panelH = (h * 0.45f).coerceIn(min(104 * d, h * 0.62f), max(h * 0.45f, 104 * d).coerceAtMost(210 * d).coerceAtLeast(min(104 * d, h * 0.62f)))
            val top = h - panelH
            val bottomR = min(w * 0.46f, panelH * 0.78f)
            val round = when (st) { Style.Legacy, Style.Static -> bottomR; Style.Cosmos -> 28 * d; Style.Zen -> 14 * d; else -> 0f }
            val shape = when (st) { Style.Legacy, Style.Static -> rounded(all, 20 * d, bottomR); Style.Cyber -> cut(all, 20 * d); else -> rounded(all, round) }
            if (legacy) {
                c.save(); c.clipPath(shape)
                // the picture goes on under the glassy upper edge of the panel
                val over = panelH * 0.28f
                cover(RectF(0f, 0f, w, top + over))
                val k = panel
                c.drawRect(0f, top, w, h, shade(LinearGradient(0f, top, 0f, top + over, intArrayOf(lerp(k, p.text, 0.18f).i(0.82f), k.i(0.97f), k.i()), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)))
                c.restore()
                // clipping leaves a jagged edge: the corners are wiped once more, smoothly
                val inv = Path().apply { addRect(all, Path.Direction.CW); addPath(shape); fillType = Path.FillType.EVEN_ODD }
                fill(-1).blendMode()
                c.drawPath(inv, pt); pt.xfermode = null
                drift(6 * d, w - 6 * d, top + 1, 5 * d)
            } else {
                body(shape, all)
                val pad = 12 * d
                val box = RectF(pad, pad, w - pad, top - 2 * d)
                val r = if ((st == Style.Retro || st == Style.Ascii) || st == Style.Cyber) box
                else { val sz = min(box.width(), box.height()) - 6 * d; RectF(box.centerX() - sz / 2, box.centerY() - sz / 2, box.centerX() + sz / 2, box.centerY() + sz / 2) }
                cover(r); coverFrame(r)
                if (r === box) drift(r.left, r.right, r.bottom + 1, 5 * d)
            }
            val inset = if (legacy) max(14 * d, w * 0.1f) else 16 * d
            val tw = w - 2 * inset
            val center = !legacy && st != Style.Retro && st != Style.Ascii && st != Style.Cyber
            val fs = min(w * 0.078f, panelH * 0.135f).coerceIn(11 * d, 24 * d)
            val fs2 = fs * 0.76f
            val ft = font(fs, ink, (st == Style.Retro || st == Style.Ascii) || st == Style.Cyber)
            val two = panelH > 128 * d && (s.artist.isEmpty() || ft.measureText(say(s.title)) > tw)
            var y = top + panelH * 0.045f + 2 * d
            y += block(s.title, inset, y, tw, ft, if (two) 2 else 1, center)
            if (!two || panelH > 170 * d) if (s.artist.isNotEmpty()) y += block(s.artist, inset, y, tw, font(fs2, lerp(p.dim, p.text, 0.35f).i()), 1, center)
            y += 4 * d
            rule(inset * 0.6f, w - inset * 0.6f, y)
            val room = h - y - if (legacy) panelH * 0.10f else 6 * d
            val play = min(room * 0.33f, min(34 * d, w * 0.13f))
            val cy = y + room * 0.52f
            val side = w * if (legacy) 0.10f else 0.07f
            val five = !legacy && tw > 5 * 52 * d
            val z = RectF(side, cy - play, w - side, cy + play)
            keys(z, five, (play * 0.36f).coerceIn(6 * d, 13 * d), play, false)
            z.top = y; z.bottom = h
            // the touch row must be centred where the icons are, not in the rest of the panel: both only matter sideways
            return art(z, five, round, !legacy)
        }

        fun Paint.blendMode() { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR) }

        fun art(z: RectF, five: Boolean, round: Float, roundTop: Boolean): Art {
            if ((st == Style.Retro || st == Style.Ascii)) { // the tube's lines over everything, faintly
                var y = 0f; fill(Color.Black.i(0.10f)); while (y < h) { c.drawRect(0f, y, w, y + 1.2f * d, pt); y += 3f * d }
            }
            return Art(bmp, z, five, round, roundTop)
        }
    }

    // ---------- snow that falls ----------

    private val sheets = object : LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?) = size > 8
    }

    /** One sheet of flakes the size of the widget: far ones small and pale, near ones large. No flake crosses its upper or lower edge, so sheets join unseen. */
    @Synchronized
    fun snow(wDp: Float, hDp: Float, near: Boolean): Bitmap = sheets.getOrPut("$wDp×$hDp×$near") {
        val k = min(1.6f, kotlin.math.sqrt(220_000f / (wDp * hDp)))
        val w = (wDp * k).toInt().coerceAtLeast(8); val h = (hDp * k).toInt().coerceAtLeast(8)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val rnd = Random(if (near) 11 else 5)
        val pt = Paint(Paint.ANTI_ALIAS_FLAG)
        val n = (wDp * hDp / if (near) 1500f else 750f).toInt().coerceIn(8, 160)
        repeat(n) {
            val r = (if (near) 1.3f + rnd.nextFloat() * 1.5f else 0.6f + rnd.nextFloat() * 0.8f) * k
            pt.color = Color.White.i(if (near) 0.6f + rnd.nextFloat() * 0.3f else 0.35f + rnd.nextFloat() * 0.25f)
            pt.maskFilter = BlurMaskFilter(r * 0.5f, BlurMaskFilter.Blur.NORMAL)
            c.drawCircle(rnd.nextFloat() * w, r * 1.6f + rnd.nextFloat() * (h - r * 3.2f), r, pt)
        }
        b
    }
}
