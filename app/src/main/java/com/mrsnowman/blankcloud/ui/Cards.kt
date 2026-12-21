package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrsnowman.blankcloud.data.Playlist

/*
 * The cards of the home screen. One quiet surface, a hairline around it, and a short eased answer
 * to the finger — the surface lightens and gives way a little; each style cuts the same card its own way.
 */

@Composable
fun cardShape(): Shape = when (sty) {
    Style.Retro, Style.Ascii -> RoundedCornerShape(0.dp)
    Style.Cyber -> CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp)
    Style.Zen -> RoundedCornerShape(20.dp)
    Style.Cosmos -> RoundedCornerShape(24.dp)
    Style.Legacy, Style.Static -> RoundedCornerShape(16.dp)
}

/** A pressable card in the manner of the current style. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Card(modifier: Modifier = Modifier, glow: Color? = null, onLong: (() -> Unit)? = null, onClick: () -> Unit, content: @Composable () -> Unit) {
    val p = pal
    val s = sty
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val shape = cardShape()
    val rest = when (s) {
        Style.Retro -> p.deep
        Style.Ascii -> Color.Transparent
        Style.Cyber -> p.panel.copy(alpha = 0.55f)
        Style.Zen -> Color.Transparent
        Style.Cosmos -> p.panel.copy(alpha = 0.5f)
        Style.Legacy, Style.Static -> lerp(p.bg, p.text, 0.045f)
    }
    val fill by animateColorAsState(if (pressed) lerp(rest.copy(alpha = 1f), p.a, 0.16f) else rest, tween(150, easing = FastOutSlowInEasing), label = "card")
    val line by animateColorAsState(when {
        pressed -> p.a.copy(alpha = 0.7f)
        s == Style.Retro || s == Style.Ascii -> p.dim
        s == Style.Cyber -> p.a.copy(alpha = 0.45f)
        s == Style.Zen -> p.dim.copy(alpha = 0.35f)
        s == Style.Cosmos -> p.line.copy(alpha = 0.55f)
        else -> p.text.copy(alpha = 0.08f)
    }, tween(150, easing = FastOutSlowInEasing), label = "ring")
    Box(
        modifier.pressScale(src, 0.97f).snowy(shape)
            .then(if (s == Style.Retro) Modifier.padding(end = 4.dp, bottom = 4.dp).drawBehind { drawRect(Color.Black.copy(alpha = 0.6f), Offset(4.dp.toPx(), 4.dp.toPx()), size) } else Modifier)
            .clip(shape).background(fill)
            .then(if (glow != null && s != Style.Retro && s != Style.Ascii) Modifier.background(Brush.linearGradient(listOf(glow.copy(alpha = 0.26f), glow.copy(alpha = 0.06f), Color.Transparent))) else Modifier)
            .then(if (s == Style.Ascii) Modifier.asciiBox(line, double = glow != null, size = 10.sp) // ┌─┐ drawn with characters
                  else Modifier.border(if (s == Style.Retro) 1.5.dp else if (s == Style.Zen) 0.7.dp else 1.dp, line, shape))
            .combinedClickable(src, ripple(color = p.a), onClick = onClick, onLongClick = onLong),
    ) { content() }
}

/** The liked tracks: the largest thing on the home screen, one tap from playing. */
@Composable
fun LikedHero(pl: Playlist, onMenu: () -> Unit, onPlay: () -> Unit, onOpen: () -> Unit) {
    val p = pal
    val s = sty
    val covers = remember(pl.tracks.size) { pl.tracks.asReversed().map { it.cover }.filter { it.isNotEmpty() }.distinct().take(4) }
    Card(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().appear(0), glow = p.play, onLong = onMenu, onClick = onOpen) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(if (s == Style.Retro || s == Style.Ascii) RoundedCornerShape(0.dp) else if (s == Style.Cyber) CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) else CircleShape)
                .background(Brush.linearGradient(listOf(p.play.copy(alpha = 0.9f), p.a.copy(alpha = 0.7f)))), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Favorite, null, Modifier.size(26.dp), tint = p.bg)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                T(pl.name.removePrefix("♥︎ ").removePrefix("♥ "), size = 20.sp, bold = true, upper = true)
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (s == Style.Ascii && covers.isNotEmpty()) { // a row of tiny pixel covers
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { covers.forEach { c -> PixelThumb(c, 18.dp, n = 6) } }
                        Spacer(Modifier.width(8.dp))
                    } else if (s != Style.Retro && covers.isNotEmpty()) {
                        Row { covers.forEachIndexed { k, c -> Box(Modifier.offset(x = (-7 * k).dp).size(22.dp).clip(CircleShape).border(1.5.dp, p.bg, CircleShape)) { Art(c, Modifier.fillMaxSize()) } } }
                        Spacer(Modifier.width((8 - 7 * (covers.size - 1)).coerceAtLeast(-14).dp))
                    }
                    T(listInfo(pl.tracks), color = p.dim, size = 13.sp)
                }
            }
            IconBtn(Icons.Rounded.PlayArrow, size = 48.dp, filled = true, desc = S("m.play"), onClick = onPlay)
        }
    }
}

/** A square playlist card: its covers as a mosaic, the name, how much is inside. */
@Composable
fun PlaylistCard(pl: Playlist, index: Int, modifier: Modifier = Modifier, onMenu: (() -> Unit)?, onOpen: () -> Unit) {
    val p = pal
    val s = sty
    val covers = remember(pl.tracks.size, pl.name) { pl.tracks.map { it.cover }.filter { it.isNotEmpty() }.distinct().take(4) }
    Card(modifier.appear(index), onLong = onMenu, onClick = onOpen) {
        Column(Modifier.padding(10.dp)) {
            val inner = when (s) { Style.Retro, Style.Ascii -> RoundedCornerShape(0.dp); Style.Cyber -> CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp); Style.Zen -> RoundedCornerShape(14.dp); Style.Cosmos -> RoundedCornerShape(16.dp); else -> RoundedCornerShape(10.dp) }
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(inner).background(Brush.linearGradient(listOf(lerp(p.c, p.a, 0.25f), p.deep))), contentAlignment = Alignment.Center) {
                when {
                    s == Style.Retro -> T("♫", color = p.a, size = 46.sp, bold = true)
                    s == Style.Ascii && covers.size >= 4 -> Column(Modifier.fillMaxSize()) {
                        for (r in 0..1) Row(Modifier.weight(1f)) { for (c in 0..1) PixelArt(covers[r * 2 + c], Modifier.weight(1f).fillMaxSize(), n = 10) }
                    }
                    s == Style.Ascii && covers.isNotEmpty() -> PixelArt(covers[0], Modifier.fillMaxSize())
                    s == Style.Ascii -> T("♫", color = p.a, size = 46.sp, bold = true)
                    covers.size >= 4 -> Column(Modifier.fillMaxSize()) {
                        for (r in 0..1) Row(Modifier.weight(1f)) { for (c in 0..1) Art(covers[r * 2 + c], Modifier.weight(1f).fillMaxSize()) }
                    }
                    covers.isNotEmpty() -> Art(covers[0], Modifier.fillMaxSize())
                    else -> Icon(Icons.Rounded.QueueMusic, null, Modifier.fillMaxSize(0.36f), tint = p.text.copy(alpha = 0.45f))
                }
            }
            Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T(pl.name, size = 15.sp, bold = true, upper = true)
                    T(listInfo(pl.tracks), color = p.dim, size = 12.sp, lines = 2)
                }
                if (onMenu != null) IconBtn(Icons.Rounded.MoreVert, size = 32.dp, tint = p.dim, onClick = onMenu)
            }
        }
    }
}

/** A small action tile: an icon over a word or two. */
@Composable
fun ActionTile(icon: ImageVector, text: String, modifier: Modifier = Modifier, sub: String = "", index: Int = 0, onClick: () -> Unit) {
    val p = pal
    Card(modifier.appear(index), onClick = onClick) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 13.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, Modifier.size(24.dp), tint = p.a)
            Spacer(Modifier.height(7.dp))
            T(text, size = 12.5.sp, lines = 2, align = TextAlign.Center, upper = true)
            if (sub.isNotEmpty()) T(sub, color = p.dim, size = 11.sp, align = TextAlign.Center)
        }
    }
}
