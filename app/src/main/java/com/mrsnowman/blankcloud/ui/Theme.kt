package com.mrsnowman.blankcloud.ui

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.request.allowHardware
import coil3.toBitmap
import com.mrsnowman.blankcloud.link.PcTheme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** The same palette as a desktop theme: accent, second accent, deep accent, text, dim, deep, play. */
data class Palette(
    val name: String, val a: Color, val b: Color, val c: Color,
    val text: Color, val dim: Color, val deep: Color, val play: Color,
    val bg: Color = Color(0xFF0B0E14),
) {
    val panel: Color get() = lerp(bg, deep, 0.42f)
    val line: Color get() = lerp(bg, c, 0.55f)
    val grad: Brush get() = Brush.horizontalGradient(listOf(a, b))
}

fun lerp(x: Color, y: Color, t: Float) = androidx.compose.ui.graphics.lerp(x, y, t)

fun hex(s: String, fallback: Color = Color.White): Color = runCatching {
    val h = s.trim().removePrefix("#")
    val v = (if (h.length == 3) h.map { "$it$it" }.joinToString("") else h).toLong(16)
    Color(0xFF000000 or v)
}.getOrDefault(fallback)

private fun rgb(r: Int, g: Int, b: Int) = Color(r, g, b)

val themes: List<Palette> = listOf(
    Palette("chrome", rgb(143, 211, 255), rgb(198, 180, 255), rgb(111, 134, 166), hex("#DCE2EA"), hex("#6C7689"), hex("#2C3240"), hex("#A6F0C8")),
    Palette("aqua", rgb(64, 196, 204), rgb(150, 226, 120), rgb(60, 120, 170), hex("#E6F3F5"), hex("#5F7F88"), hex("#22343A"), hex("#C8F0A0")),
    Palette("sunset", rgb(255, 180, 140), rgb(255, 140, 180), rgb(170, 120, 200), hex("#F2E6E8"), hex("#8A7680"), hex("#3A2E35"), hex("#FFD98C")),
    Palette("mono", rgb(225, 225, 225), rgb(160, 160, 160), rgb(95, 95, 95), hex("#E0E0E0"), hex("#7A7A7A"), hex("#333333"), hex("#FFFFFF")),
    Palette("neon", rgb(0, 255, 240), rgb(255, 60, 220), rgb(60, 124, 255), hex("#C8D2E6"), hex("#5A6488"), hex("#2A2F55"), hex("#B4FF3C")),
    // darker, quieter palettes (desktop 2.15): muted accents and deep panels
    Palette("midnight", rgb(120, 160, 240), rgb(170, 140, 240), rgb(60, 70, 110), hex("#C4CBE8"), hex("#5A6290"), hex("#1C2033"), hex("#9AD7A0")),
    Palette("forest", rgb(120, 200, 140), rgb(200, 190, 110), rgb(60, 100, 70), hex("#D3DCCB"), hex("#5E6E5A"), hex("#1D2620"), hex("#E8C872")),
    Palette("ember", rgb(240, 140, 80), rgb(220, 100, 100), rgb(120, 60, 50), hex("#E8D8CC"), hex("#7A6058"), hex("#2A1C18"), hex("#F4D06F")),
    Palette("abyss", rgb(70, 200, 200), rgb(90, 140, 225), rgb(30, 80, 100), hex("#C8E0E4"), hex("#4E6E78"), hex("#10242A"), hex("#7FE3B0")),
    // for pure black (OLED) screens: bright accents, almost black panels
    Palette("void", rgb(200, 130, 255), rgb(90, 220, 255), rgb(80, 60, 120), hex("#E6E6F0"), hex("#5C5C70"), hex("#16161E"), hex("#5CFFB0"), bg = Color(0xFF000000)),
)

private fun hsl(h: Float, s: Float, l: Float): Color = Color.hsl(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))

/** "custom" theme built from one accent color — the same recipe as on the desktop. */
fun autoTheme(accent: String): Palette {
    val c = hex(accent, Color(0xFF9F8CFF))
    val mx = max(c.red, max(c.green, c.blue)); val mn = min(c.red, min(c.green, c.blue))
    val l0 = (mx + mn) / 2
    val d = mx - mn
    val s0 = if (d == 0f) 0f else d / (1 - abs(2 * l0 - 1))
    val h = when {
        d == 0f -> 0f
        mx == c.red -> 60 * (((c.green - c.blue) / d) % 6)
        mx == c.green -> 60 * ((c.blue - c.red) / d + 2)
        else -> 60 * ((c.red - c.green) / d + 4)
    }
    val s = max(0.35f, s0)
    val l = min(0.8f, max(0.62f, l0))
    return Palette("custom", hsl(h, s, l), hsl(h + 40, s * 0.9f, min(0.82f, l + 0.03f)), hsl(h - 20, s * 0.55f, 0.47f),
        hsl(h, 0.18f, 0.9f), hsl(h, 0.14f, 0.52f), hsl(h, 0.22f, 0.2f), hsl(h + 150, 0.55f, 0.76f))
}

fun paletteOf(name: String, accent: String): Palette = themes.firstOrNull { it.name == name } ?: autoTheme(accent)

private fun hueDist(a: Float, b: Float): Float { val d = abs(a - b); return min(d, 360f - d) }

/**
 * A random vivid spot of the cover, as on the desktop (adapt.go): a pixel that is neither grey
 * nor too dark nor washed out, preferably 35°+ away from [prevHue] (so the next track of the same
 * album takes another color of its cover), averaged with its like-colored 3×3 neighbours.
 * Null when under 1 % of the cover qualifies. Returns the color and its hue.
 */
fun coverSpot(bmp: android.graphics.Bitmap, prevHue: Float, rnd: Random = Random.Default): Pair<String, Float>? {
    val w = bmp.width; val h = bmp.height
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    val hue = FloatArray(px.size) { -1f }
    val all = ArrayList<Int>(); val far = ArrayList<Int>()
    val hsl = FloatArray(3)
    for (i in px.indices) {
        androidx.core.graphics.ColorUtils.colorToHSL(px[i], hsl)
        if (hsl[1] < 0.28f || hsl[2] < 0.25f || hsl[2] > 0.85f) continue
        hue[i] = hsl[0]
        all += i
        if (prevHue >= 0 && hueDist(hsl[0], prevHue) >= 35f) far += i
    }
    if (all.isEmpty() || all.size < px.size / 100) return null
    val pool = if (far.isNotEmpty() && far.size >= px.size / 200) far else all // a stray pixel or two is no "other color"
    val i = pool[rnd.nextInt(pool.size)]
    val x = i % w; val y = i / w
    var r = 0f; var g = 0f; var b = 0f; var k = 0
    for (dy in -1..1) for (dx in -1..1) {
        val nx = x + dx; val ny = y + dy
        if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
        val j = ny * w + nx
        if (hue[j] < 0 || hueDist(hue[j], hue[i]) > 30f) continue // an edge must not muddy the color
        r += (px[j] shr 16 and 255); g += (px[j] shr 8 and 255); b += (px[j] and 255); k++
    }
    return "#%02X%02X%02X".format((r / k).toInt(), (g / k).toInt(), (b / k).toInt()) to hue[i]
}

/** What the adapted theme shows now: the widgets take the same color as the app. */
object Adapt {
    @Volatile var key = ""     // the track
    @Volatile var accent = ""
    @Volatile var hue = -1f    // of the last spot (-1: none)
}

/** The cover's most prominent vivid color (hue histogram weighted by saturation), as on the desktop; grey covers give silver. */
fun coverAccent(bmp: android.graphics.Bitmap): String {
    val bins = 24
    val w = FloatArray(bins); val sr = FloatArray(bins); val sg = FloatArray(bins); val sb = FloatArray(bins)
    val px = IntArray(bmp.width * bmp.height)
    bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
    val hsl = FloatArray(3)
    for (c in px) {
        androidx.core.graphics.ColorUtils.colorToHSL(c, hsl)
        val s = hsl[1]; val l = hsl[2]
        if (s < 0.18f || l < 0.12f || l > 0.92f) continue
        val k = s * (1 - abs(l - 0.5f) * 1.4f)
        val b = (hsl[0] / 360f * bins).toInt() % bins
        w[b] += k; sr[b] += (c shr 16 and 255) * k; sg[b] += (c shr 8 and 255) * k; sb[b] += (c and 255) * k
    }
    fun score(i: Int) = w[i] + 0.5f * (w[(i + 1) % bins] + w[(i + bins - 1) % bins])
    val best = (0 until bins).maxByOrNull(::score) ?: 0
    if (w[best] < px.size * 0.01f) return "#B8C4D6"
    return "#%02X%02X%02X".format((sr[best] / w[best]).toInt().coerceIn(0, 255), (sg[best] / w[best]).toInt().coerceIn(0, 255), (sb[best] / w[best]).toInt().coerceIn(0, 255))
}

/**
 * The "adapted" theme: a color from a random spot of the playing track's cover, a new one for
 * every track (even on one album, whose tracks share the cover); grey covers give their most
 * prominent color or silver. Empty until a cover is read.
 */
@Composable
fun adaptedAccent(trackKey: String, cover: String, on: Boolean): String {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var accent by remember { androidx.compose.runtime.mutableStateOf(Adapt.accent) }
    LaunchedEffect(trackKey, cover, on) {
        if (!on || cover.isEmpty()) return@LaunchedEffect
        if (Adapt.key == trackKey && Adapt.accent.isNotEmpty()) { accent = Adapt.accent; return@LaunchedEffect } // the same track: keep its color
        runCatching {
            val res = coil3.SingletonImageLoader.get(ctx).execute(coil3.request.ImageRequest.Builder(ctx).data(cover).size(48).allowHardware(false).build())
            val bmp = res.image?.toBitmap() ?: return@runCatching
            val spot = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { coverSpot(bmp, Adapt.hue) }
            val col = spot?.first ?: coverAccent(bmp)
            Adapt.hue = spot?.second ?: -1f
            Adapt.key = trackKey; Adapt.accent = col
            accent = col
        }
    }
    return accent
}

/** smoothstep, as the desktop's color fade */
private val Smooth = androidx.compose.animation.core.Easing { t -> t * t * (3 - 2 * t) }

/** Every color of the palette flows to its new value: changing the theme or the track never snaps. */
@Composable
fun animated(p: Palette, ms: Int = 900): Palette {
    @Composable fun c(x: Color) = androidx.compose.animation.animateColorAsState(x, androidx.compose.animation.core.tween(ms, easing = Smooth), label = "pal").value
    return Palette(p.name, c(p.a), c(p.b), c(p.c), c(p.text), c(p.dim), c(p.deep), c(p.play), c(p.bg))
}

fun paletteOf(t: PcTheme): Palette = Palette(t.name, hex(t.a), hex(t.b), hex(t.c), hex(t.text), hex(t.dim), hex(t.deep), hex(t.play))

/** Interface style: the same as on the desktop. A style is shapes, type, frames, backdrop and the cover's form. */
enum class Style(val id: String, val title: String) {
    Legacy("legacy", "Legacy"), Static("static", "Static"), Ascii("ascii", "ASCII"), Retro("retro", "Retro"), Cyber("cyber", "Cyberpunk"), Zen("zen", "Zen"), Cosmos("cosmos", "Cosmos");

    /** Static looks like Legacy, only nothing moves but the visualizer (as on the desktop). */
    val still: Boolean get() = this == Static
    /** the style the screens are drawn in */
    val look: Style get() = if (this == Static) Legacy else this

    val mono: Boolean get() = this == Retro || this == Cyber || this == Legacy || this == Ascii
    val font: FontFamily get() = if (mono) FontFamily.Monospace else if (this == Zen) FontFamily.Serif else FontFamily.SansSerif
    val upper: Boolean get() = this == Retro || this == Cyber
    val shape: Shape
        get() = when (this) {
            Legacy, Static -> RoundedCornerShape(10.dp)
            Retro, Ascii -> RoundedCornerShape(0.dp)
            Cyber -> CutCornerShape(topStart = 0.dp, topEnd = 14.dp, bottomEnd = 0.dp, bottomStart = 14.dp)
            Zen -> RoundedCornerShape(2.dp)
            Cosmos -> RoundedCornerShape(22.dp)
        }
    val btnShape: Shape
        get() = when (this) {
            Legacy, Static -> RoundedCornerShape(8.dp)
            Retro, Ascii -> RoundedCornerShape(0.dp)
            Cyber -> CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp)
            Zen, Cosmos -> CircleShape
        }

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } ?: Legacy }
}

val cyberYellow = Color(0xFFFCEE0A)
val cyberMagenta = Color(0xFFFF006E)

val LocalPalette = staticCompositionLocalOf { themes[0] }
val LocalStyle = staticCompositionLocalOf { Style.Legacy }
val LocalStill = staticCompositionLocalOf { false }

val pal: Palette @Composable get() = LocalPalette.current
val sty: Style @Composable get() = LocalStyle.current
/** the Static style: no transitions, no spinning or jumping cover, no color fades, no press bounce */
val still: Boolean @Composable get() = LocalStill.current

@Composable
fun BcTheme(p: Palette, s: Style, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides p, LocalStyle provides s.look, LocalStill provides s.still, LocalContentColor provides p.text, content = content)
}

/** A screen-change transition, or none at all in the Static style. */
fun <S> androidx.compose.animation.AnimatedContentTransitionScope<S>.maybe(still: Boolean, t: androidx.compose.animation.ContentTransform): androidx.compose.animation.ContentTransform =
    if (still) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None else t

/** Text in the style's typeface. */
@Composable
fun T(
    text: String, modifier: Modifier = Modifier, color: Color = pal.text, size: TextUnit = 15.sp,
    bold: Boolean = false, lines: Int = 1, upper: Boolean = false, align: androidx.compose.ui.text.style.TextAlign? = null,
    spacing: TextUnit = TextUnit.Unspecified,
) {
    Text(
        // U+FE0E: the heart of "♥ Liked" stays a plain glyph in the text color, not an emoji
        (if (upper && sty.upper) text.uppercase() else text).replace("♥", "♥\uFE0E"), modifier,
        style = TextStyle(color = color, fontSize = size, fontFamily = sty.font, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, letterSpacing = spacing),
        maxLines = lines, overflow = TextOverflow.Ellipsis, textAlign = align,
    )
}

/** A frame in the style: rounded card, DOS double line, HUD corner brackets, bare paper, or a thin orbit line. */
@Composable
fun Panel(modifier: Modifier = Modifier, focused: Boolean = false, pad: PaddingValues = PaddingValues(12.dp), content: @Composable BoxScope.() -> Unit) {
    val p = pal
    val s = sty
    val edge = if (focused) p.b else p.line
    val m = when (s) {
        Style.Legacy, Style.Static -> modifier.clip(s.shape).background(p.panel).border(1.dp, edge, s.shape)
        Style.Retro -> modifier.background(p.panel).drawBehind {
            val w = 1.5.dp.toPx(); val g = 3.dp.toPx()
            drawRect(edge, style = Stroke(w))
            drawRect(edge, Offset(g, g), Size(size.width - 2 * g, size.height - 2 * g), style = Stroke(w))
        }
        Style.Cyber -> modifier.clip(s.shape).background(p.panel.copy(alpha = 0.55f)).drawBehind {
            val w = 2.dp.toPx(); val l = 18.dp.toPx()
            val col = if (focused) cyberYellow else p.a
            drawLine(col, Offset(0f, 0f), Offset(l, 0f), w * 2); drawLine(col, Offset(0f, 0f), Offset(0f, l), w * 2)
            drawLine(col, Offset(size.width, size.height), Offset(size.width - l, size.height), w * 2)
            drawLine(col, Offset(size.width, size.height), Offset(size.width, size.height - l), w * 2)
        }
        Style.Zen -> modifier
        Style.Ascii -> modifier.asciiBox(edge, double = focused).padding(horizontal = 6.dp, vertical = 8.dp) // ┌─┐ around it, room for the frame inside
        Style.Cosmos -> modifier.clip(s.shape).background(p.panel.copy(alpha = 0.5f)).border(1.dp, edge.copy(alpha = 0.7f), s.shape)
    }
    Box(m.padding(pad), content = content)
}

@Composable
fun IconBtn(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 44.dp, tint: Color = pal.text, on: Boolean = false, filled: Boolean = false, desc: String? = null, onClick: () -> Unit) {
    val p = pal
    val s = sty
    val src = remember { MutableInteractionSource() }
    val base = modifier.size(size).pressScale(src).then(if (filled || sty == Style.Retro) Modifier.snowy(s.btnShape) else Modifier)
    val ink: Color
    val m: Modifier
    when (s) {
        Style.Retro -> { // a bevelled key of an old deck
            val bg = if (filled) p.a else if (on) lerp(p.deep, p.a, 0.5f) else p.deep
            m = base.background(bg).drawBehind {
                val w = 2.dp.toPx()
                drawLine(Color.White.copy(alpha = 0.28f), Offset(0f, w / 2), Offset(this.size.width, w / 2), w); drawLine(Color.White.copy(alpha = 0.28f), Offset(w / 2, 0f), Offset(w / 2, this.size.height), w)
                drawLine(Color.Black.copy(alpha = 0.55f), Offset(0f, this.size.height - w / 2), Offset(this.size.width, this.size.height - w / 2), w)
                drawLine(Color.Black.copy(alpha = 0.55f), Offset(this.size.width - w / 2, 0f), Offset(this.size.width - w / 2, this.size.height), w)
            }
            ink = if (filled) p.bg else if (on) p.text else tint
        }
        Style.Cyber -> {
            m = base.clip(s.btnShape).background(if (filled) cyberYellow else if (on) p.a.copy(alpha = 0.16f) else Color.Transparent)
                .border(1.dp, if (filled) cyberYellow else if (on) p.a else p.c.copy(alpha = 0.4f), s.btnShape)
            ink = if (filled) Color.Black else if (on) p.a else tint
        }
        Style.Zen -> {
            m = base.then(if (filled) Modifier.border(1.dp, p.text.copy(alpha = 0.7f), CircleShape) else Modifier).clip(CircleShape)
            ink = if (on) p.a else tint
        }
        Style.Cosmos -> {
            m = base.drawBehind { if (filled) drawCircle(Brush.radialGradient(listOf(p.a.copy(alpha = 0.45f), Color.Transparent), radius = this.size.minDimension * 0.85f), this.size.minDimension * 0.85f) }
                .clip(CircleShape).background(if (filled) Brush.linearGradient(listOf(p.a, p.b)) else androidx.compose.ui.graphics.SolidColor(if (on) p.a.copy(alpha = 0.2f) else Color.Transparent))
            ink = if (filled) p.bg else if (on) p.a else tint
        }
        Style.Ascii -> { // a key of the terminal: [▶], inverted when it is the main one
            m = base.background(if (filled) p.a else if (on) p.a.copy(alpha = 0.16f) else Color.Transparent).asciiBrackets(if (filled) p.bg else if (on) p.a else p.dim, (size.value * 0.36f).sp)
            ink = if (filled) p.bg else if (on) p.a else tint
        }
        Style.Legacy, Style.Static -> {
            m = base.clip(s.btnShape).background(if (filled) p.a else if (on) p.a.copy(alpha = 0.18f) else Color.Transparent)
                .then(if (on) Modifier.border(1.dp, p.a.copy(alpha = 0.6f), s.btnShape) else Modifier)
            ink = if (filled) p.bg else if (on) p.a else tint
        }
    }
    Box(m.clickable(src, ripple(), onClick = onClick), contentAlignment = Alignment.Center) {
        androidx.compose.animation.Crossfade(icon, animationSpec = androidx.compose.animation.core.tween(160), label = "icon") { ic -> Icon(ic, desc, Modifier.size(size * (if (s == Style.Ascii) 0.42f else 0.52f)), tint = ink) }
    }
}

/** A clock that ticks every frame (seconds); drives backdrops and spinning covers. */
@Composable
fun frameTime(): Float {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { t = (it - start) / 1e9f }
    }
    return t
}

/** The backdrop of a style: plain dark, CRT scanlines, HUD grid, quiet paper, or a drifting starfield. */
@Composable
fun Backdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val p = pal
    val s = sty
    val stars = remember { List(140) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat()) } }
    val t = if (s == Style.Cosmos || s == Style.Retro) frameTime() else 0f
    Box(modifier.fillMaxSize().background(p.bg)) {
        Canvas(Modifier.fillMaxSize()) {
            when (s) {
                Style.Ascii -> drawRect(lerp(p.bg, p.deep, 0.12f)) // a plain terminal
                Style.Legacy, Style.Static -> drawRect(Brush.verticalGradient(listOf(lerp(p.bg, p.c, 0.16f), p.bg, p.bg)))
                Style.Retro -> {
                    drawRect(lerp(p.bg, p.c, 0.08f))
                    val step = 4.dp.toPx()
                    var y = 0f
                    while (y < size.height) { drawRect(Color.Black.copy(alpha = 0.16f), Offset(0f, y), Size(size.width, step / 2)); y += step }
                    val gy = (t * 60f) % (size.height + 200f) - 100f // the glow line drifting down the tube
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, p.a.copy(alpha = 0.07f), Color.Transparent), gy - 60f, gy + 60f), Offset(0f, gy - 60f), Size(size.width, 120f))
                }
                Style.Cyber -> {
                    val step = 28.dp.toPx()
                    var x = 0f
                    while (x < size.width) { drawLine(p.c.copy(alpha = 0.10f), Offset(x, 0f), Offset(x, size.height)); x += step }
                    var y = 0f
                    while (y < size.height) { drawLine(p.c.copy(alpha = 0.10f), Offset(0f, y), Offset(size.width, y)); y += step }
                    drawRect(Brush.verticalGradient(listOf(cyberMagenta.copy(alpha = 0.08f), Color.Transparent), 0f, size.height * 0.4f))
                }
                Style.Zen -> drawRect(Brush.radialGradient(listOf(lerp(p.bg, p.text, 0.045f), p.bg), radius = size.maxDimension * 0.8f))
                Style.Cosmos -> {
                    drawRect(Brush.radialGradient(listOf(lerp(p.bg, p.c, 0.22f), p.bg), Offset(size.width * 0.5f, size.height * 0.3f), size.maxDimension * 0.75f))
                    stars.forEachIndexed { i, (x, y, z) ->
                        val tw = 0.45f + 0.55f * kotlin.math.sin(t * (0.6f + z * 1.8f) + i).let { (it + 1) / 2 }
                        val px = ((x + t * 0.004f * (0.3f + z)) % 1f) * size.width
                        drawCircle(lerp(p.text, p.a, z).copy(alpha = tw * (0.25f + 0.6f * z)), (0.6f + z * 1.4f).dp.toPx() / 1.6f, Offset(px, y * size.height))
                    }
                }
            }
        }
        content()
        // what lies over the picture: the tube's scanlines (retro), a glitch line now and then (cyber)
        if (s == Style.Retro || s == Style.Cyber) {
            val tt = if (s == Style.Cyber) frameTime() else 0f
            Canvas(Modifier.fillMaxSize()) {
                if (s == Style.Retro) {
                    val step = 3.dp.toPx()
                    var y = 0f
                    while (y < size.height) { drawRect(Color.Black.copy(alpha = 0.13f), Offset(0f, y), Size(size.width, step / 2)); y += step }
                    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.38f)), radius = size.maxDimension * 0.72f))
                } else if (tt % 5.2f < 0.11f) {
                    val y = (Random(tt.toInt()).nextFloat() * 0.9f + 0.05f) * size.height
                    drawRect(p.a.copy(alpha = 0.22f), Offset(0f, y), Size(size.width, 3.dp.toPx()))
                    drawRect(cyberMagenta.copy(alpha = 0.18f), Offset(size.width * 0.2f, y + 6.dp.toPx()), Size(size.width * 0.55f, 1.5.dp.toPx()))
                }
            }
        }
    }
}

fun fmtDur(sec: Double): String {
    val s = sec.toInt().coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}


/** The app's own icon, for the top of the home screen. */
@Composable
fun AppLogo(size: Dp = 30.dp, modifier: Modifier = Modifier) {
    // the launcher foreground keeps its picture in the middle 56 %: enlarge it to fill the box
    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.mrsnowman.blankcloud.R.drawable.ic_fg), null,
        modifier.size(size).graphicsLayer { scaleX = 1.72f; scaleY = 1.72f })
}
