package com.mrsnowman.blankcloud.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.link.PcLink
import com.mrsnowman.blankcloud.player.Player

/*
 * Everything that makes a style a different app, not a different color: the tab bar, the titles,
 * the list rows, the buttons and the mini player are built separately for each of the five.
 *   Legacy  — the plain player: rounded, icons, a vinyl record.
 *   Retro   — a DOS program: no pictures in lists, inverted bars, F-keys, bevelled buttons, scanlines.
 *   Cyber   — a HUD: cut corners, hex addresses, yellow / magenta signals, segmented meters.
 *   Zen     — paper: serif, no icons where a word will do, hairlines, a lot of air.
 *   Cosmos  — glass in space: floating rounded cards, glow, gradients.
 */

private val pill = RoundedCornerShape(50)

@Composable
fun Header(title: String, onBack: (() -> Unit)? = null, logo: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) {
    val p = pal
    when (sty) {
        Style.Ascii -> Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 6.dp, top = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) T("[←]", Modifier.clickable(onClick = onBack).padding(horizontal = 6.dp, vertical = 8.dp), color = p.a, size = 16.sp, bold = true)
                T((if (logo) "░▒▓ " else if (onBack == null) "> " else " ") + title, Modifier.weight(1f).padding(vertical = 8.dp), color = p.a, size = 19.sp, bold = true)
                actions()
            }
            Box(Modifier.fillMaxWidth().height(12.dp).asciiRule(p.line, "═"))
        }
        Style.Retro -> Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp).background(p.a).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) T("[←]", Modifier.clickable(onClick = onBack).padding(8.dp), color = p.bg, size = 15.sp, bold = true)
            if (logo) { Spacer(Modifier.width(6.dp)); AppLogo(26.dp) }
            T((if (onBack == null && !logo) " ■ " else " ") + title.uppercase(), Modifier.weight(1f).padding(vertical = 8.dp), color = p.bg, size = 16.sp, bold = true)
            androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides p.copy(text = p.bg, dim = p.bg)) { actions() }
        }
        Style.Cyber -> Column(Modifier.fillMaxWidth().padding(start = if (onBack != null) 2.dp else 14.dp, end = 8.dp, top = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, size = 40.dp, tint = p.a, onClick = onBack)
                if (logo) { AppLogo(28.dp); Spacer(Modifier.width(8.dp)) } else T("//", color = cyberYellow, size = 20.sp, bold = true)
                val blink = frameTime() % 1f < 0.5f
                T(" " + title.uppercase() + if (blink) "_" else " ", Modifier.weight(1f), color = p.text, size = 20.sp, bold = true, spacing = 1.sp)
                actions()
            }
            Canvas(Modifier.fillMaxWidth().height(8.dp).padding(start = if (onBack != null) 12.dp else 0.dp)) {
                drawLine(p.a, Offset(0f, 2f), Offset(size.width * 0.62f, 2f), 2.dp.toPx())
                drawLine(p.a, Offset(size.width * 0.62f, 2f), Offset(size.width * 0.62f + 8.dp.toPx(), 8.dp.toPx()), 2.dp.toPx())
                drawLine(p.c.copy(alpha = 0.6f), Offset(size.width * 0.62f + 8.dp.toPx(), 8.dp.toPx()), Offset(size.width, 8.dp.toPx()), 1.dp.toPx())
            }
        }
        Style.Zen -> Box(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp)) {
            if (onBack != null) T("←", Modifier.align(Alignment.CenterStart).clickable(onClick = onBack).padding(horizontal = 18.dp, vertical = 8.dp), color = p.dim, size = 20.sp)
            Column(Modifier.align(Alignment.Center).padding(horizontal = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (logo) { AppLogo(28.dp); Spacer(Modifier.width(12.dp)) }
                    T(title.lowercase(), color = p.text, size = 24.sp, spacing = 3.sp, align = TextAlign.Center)
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.width(28.dp).height(1.dp).background(p.dim))
            }
            Row(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp)) { actions() }
        }
        Style.Cosmos -> Row(Modifier.fillMaxWidth().padding(start = if (onBack != null) 4.dp else 18.dp, end = 8.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, onClick = onBack)
            if (logo) { AppLogo(30.dp); Spacer(Modifier.width(10.dp)) }
            androidx.compose.material3.Text(if (logo) title else "✦ $title", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(brush = Brush.horizontalGradient(listOf(p.a, p.b)), fontSize = 25.sp, fontWeight = FontWeight.Bold, fontFamily = sty.font))
            actions()
        }
        Style.Legacy, Style.Static -> Row(Modifier.fillMaxWidth().padding(start = if (onBack != null) 4.dp else 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, onClick = onBack)
            if (logo) { AppLogo(30.dp); Spacer(Modifier.width(10.dp)) }
            T(title, Modifier.weight(1f), color = p.a, size = 22.sp, bold = true)
            actions()
        }
    }
}

@Composable
fun Section(title: String) {
    val p = pal
    when (sty) {
        Style.Ascii -> Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            T("──┤ ", color = p.dim, size = 13.sp); T(title, color = p.b, size = 13.sp, bold = true); T(" ├", color = p.dim, size = 13.sp)
            Box(Modifier.weight(1f).height(16.dp).asciiRule(p.dim, size = 13.sp))
        }
        Style.Retro -> T("══ ${title.uppercase()} ══", Modifier.padding(start = 12.dp, top = 14.dp, bottom = 4.dp), color = p.b, size = 13.sp, bold = true)
        Style.Cyber -> Row(Modifier.padding(start = 14.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(cyberYellow)); Spacer(Modifier.width(8.dp)); T(title.uppercase(), color = p.a, size = 12.sp, bold = true, spacing = 2.sp)
        }
        Style.Zen -> T(title.lowercase(), Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 6.dp), color = p.dim, size = 13.sp, spacing = 3.sp, align = TextAlign.Center)
        Style.Cosmos -> T("✧ $title", Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp), color = p.b, size = 14.sp, bold = true)
        Style.Legacy, Style.Static -> T(title.uppercase(), Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp), color = p.dim, size = 12.sp, bold = true, spacing = 1.5.sp)
    }
}

/** A line of a menu or of a list of folders / playlists. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RowItem(icon: ImageVector, title: String, sub: String = "", tint: Color = pal.b, onLong: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val p = pal
    val s = sty
    val src = remember { MutableInteractionSource() }
    val click = Modifier.combinedClickable(src, ripple(), onClick = onClick, onLongClick = onLong)
    when (s) {
        Style.Ascii -> Row(Modifier.fillMaxWidth().then(click).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            T(">", color = tint, size = 15.sp, bold = true); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { T(title, size = 15.sp); if (sub.isNotEmpty()) T(sub, color = p.dim, size = 12.sp) }
            trailing?.invoke()
        }
        Style.Retro -> Row(Modifier.fillMaxWidth().then(click).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            T("►", color = tint, size = 13.sp); Spacer(Modifier.width(10.dp))
            T(title.uppercase(), Modifier.weight(1f), size = 15.sp)
            if (sub.isNotEmpty()) T(sub, color = p.dim, size = 12.sp)
            trailing?.invoke()
        }
        Style.Zen -> Column(Modifier.fillMaxWidth().then(click).padding(horizontal = 28.dp)) {
            Row(Modifier.padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { T(title, size = 17.sp); if (sub.isNotEmpty()) T(sub, color = p.dim, size = 12.sp) }
                trailing?.invoke()
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(p.dim.copy(alpha = 0.35f)))
        }
        else -> {
            val card = s == Style.Cosmos
            Box(if (card) Modifier.padding(horizontal = 12.dp, vertical = 4.dp) else Modifier) {
                Row(
                    Modifier.fillMaxWidth().then(if (card) Modifier.clip(RoundedCornerShape(20.dp)).background(p.panel.copy(alpha = 0.55f)).border(1.dp, p.line.copy(alpha = 0.5f), RoundedCornerShape(20.dp)) else Modifier)
                        .then(click).padding(horizontal = 16.dp, vertical = if (card) 13.dp else 12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (s == Style.Cyber) Box(Modifier.size(34.dp).clip(CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp)).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(20.dp), tint = tint) }
                    else Icon(icon, null, Modifier.size(26.dp), tint = tint)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        T(title, size = 16.sp, upper = true)
                        if (sub.isNotEmpty()) T(sub, color = p.dim, size = 12.sp)
                    }
                    trailing?.invoke()
                }
            }
        }
    }
}

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, primary: Boolean = false, icon: ImageVector? = null, onClick: () -> Unit) {
    val p = pal
    val s = sty
    val src = remember { MutableInteractionSource() }
    val m = modifier.fillMaxWidth().heightIn(min = 50.dp).pressScale(src, 0.96f).snowy(when (s) { Style.Cyber -> CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp); Style.Zen, Style.Cosmos -> pill; else -> s.btnShape })
    val ink: Color
    val box: Modifier
    when (s) {
        Style.Ascii -> { // a framed key; the main one is inverted
            ink = if (primary) p.bg else p.text
            box = m.background(if (primary) p.a else Color.Transparent).asciiBox(if (primary) p.bg else p.dim, double = primary)
        }
        Style.Retro -> { // a button with a hard shadow, as drawn in text mode
            ink = if (primary) p.bg else p.text
            box = m.padding(end = 4.dp, bottom = 4.dp).drawBehind { drawRect(Color.Black.copy(alpha = 0.7f), Offset(4.dp.toPx(), 4.dp.toPx()), size) }.background(if (primary) p.a else p.deep).border(1.5.dp, if (primary) p.text else p.dim)
        }
        Style.Cyber -> {
            val sh = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp)
            ink = if (primary) Color.Black else p.a
            box = m.clip(sh).background(if (primary) cyberYellow else p.panel.copy(alpha = 0.6f)).border(1.dp, if (primary) cyberYellow else p.a.copy(alpha = 0.7f), sh)
        }
        Style.Zen -> {
            ink = if (primary) p.text else p.dim
            box = m.then(if (primary) Modifier.border(1.dp, p.text.copy(alpha = 0.6f), pill) else Modifier).clip(pill)
        }
        Style.Cosmos -> {
            ink = if (primary) p.bg else p.text
            box = m.clip(pill).background(if (primary) Brush.horizontalGradient(listOf(p.a, p.b)) else Brush.horizontalGradient(listOf(p.panel.copy(alpha = 0.7f), p.panel.copy(alpha = 0.7f)))).border(1.dp, p.line.copy(alpha = if (primary) 0f else 0.6f), pill)
        }
        Style.Legacy, Style.Static -> {
            ink = if (primary) p.bg else p.text
            box = m.clip(s.btnShape).background(if (primary) p.a else p.panel)
        }
    }
    Row(box.clickable(src, ripple(), onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null && s != Style.Zen && s != Style.Retro && s != Style.Ascii) { Icon(icon, null, Modifier.size(22.dp), tint = if (primary) ink else p.a); Spacer(Modifier.width(10.dp)) }
        T(if (s == Style.Retro) "[ $text ]" else if (s == Style.Zen) text.lowercase() else text, color = ink, size = 16.sp, bold = primary && s != Style.Zen, upper = true, lines = 2, align = TextAlign.Center,
            spacing = if (s == Style.Zen) 2.sp else androidx.compose.ui.unit.TextUnit.Unspecified)
    }
}

/** A choice out of a few: source of the search, kind of results, preset… */
@Composable
fun Chip(text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = pal
    val s = sty
    val bg by animateColorAsState(if (on) (if (s == Style.Cyber) cyberYellow else p.a) else if (s == Style.Zen) Color.Transparent else p.panel, label = "chip")
    val shape = when (s) { Style.Retro -> RoundedCornerShape(0.dp); Style.Cyber -> CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp); Style.Legacy, Style.Static -> RoundedCornerShape(8.dp); else -> pill }
    if (s == Style.Ascii) { // [ text ], inverted when chosen
        T("[$text]", modifier.background(if (on) p.a else Color.Transparent).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 7.dp),
            color = if (on) p.bg else p.dim, size = 13.sp, bold = on)
        return
    }
    val m = when (s) {
        Style.Zen -> modifier.clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp)
        Style.Retro -> modifier.background(bg).border(1.dp, if (on) p.text else p.dim).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp)
        else -> modifier.clip(shape).background(bg).then(if (s == Style.Cosmos && !on) Modifier.border(1.dp, p.line.copy(alpha = 0.6f), shape) else Modifier).clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 8.dp)
    }
    if (s == Style.Zen) Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
        T(text.lowercase(), color = if (on) p.text else p.dim, size = 14.sp, spacing = 1.sp)
        Box(Modifier.padding(top = 3.dp).size(4.dp).clip(CircleShape).background(if (on) p.text else Color.Transparent))
    } else T(text, m, color = if (on) (if (s == Style.Cyber) Color.Black else p.bg) else if (s == Style.Retro) p.text else p.dim, size = 13.sp, bold = on, upper = true)
}

@Composable
fun Chips(items: List<Pair<String, String>>, current: String, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    Row(modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, name) -> Chip(name, id == current) { onPick(id) } }
    }
}

// ---------- the tab bar ----------

@Composable
fun NavBar(rail: Boolean) {
    val p = pal
    val s = sty
    val online by PcLink.online.collectAsState()
    val items = listOf(Icons.Rounded.LibraryMusic to "tab.home", Icons.Rounded.Search to "tab.search", Icons.Rounded.Computer to "tab.pc", Icons.Rounded.Settings to "tab.settings")
    fun go(i: Int) { Ui.tab = i; Ui.browse.clear(); Ui.setPage = ""; if (i != 0) { Ui.openList = null; Ui.openFolder = null } }

    @Composable
    fun Item(i: Int, m: Modifier) {
        val (ic, key) = items[i]
        val on = Ui.tab == i
        val dot = i == 2 && online
        val tint by animateColorAsState(if (on) (if (s == Style.Cyber) cyberYellow else p.a) else p.dim, label = "tab")
        when (s) {
            Style.Ascii -> Box(m.background(if (on) p.a else Color.Transparent).clickable { go(i) }.padding(vertical = 12.dp, horizontal = 2.dp), contentAlignment = Alignment.Center) {
                T("${i + 1}:" + S(key) + if (dot) "•" else "", color = if (on) p.bg else p.dim, size = 12.sp, bold = on)
            }
            Style.Retro -> Box(m.background(if (on) p.a else Color.Transparent).clickable { go(i) }.padding(vertical = 10.dp, horizontal = 2.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    T("F${i + 1}${if (dot) "•" else ""}", color = if (on) p.bg else p.b, size = 17.sp, bold = true)
                    T(S(key).uppercase(), color = if (on) p.bg else p.text, size = 12.5.sp, bold = on)
                }
            }
            Style.Zen -> Column(m.clickable(remember { MutableInteractionSource() }, null) { go(i) }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val ink by animateColorAsState(if (on) p.text else p.dim.copy(alpha = 0.75f), label = "zen")
                Box {
                    Icon(ic, S(key), Modifier.size(25.dp), tint = ink)
                    if (dot) Box(Modifier.size(6.dp).align(Alignment.TopEnd).clip(CircleShape).background(p.play))
                }
                Box(Modifier.padding(top = 7.dp).size(4.dp).clip(CircleShape).background(if (on) p.text else Color.Transparent))
            }
            Style.Cosmos -> Row(m.padding(4.dp).clip(pill).background(if (on) Brush.horizontalGradient(listOf(p.a.copy(alpha = 0.9f), p.b.copy(alpha = 0.9f))) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                .clickable { go(i) }.padding(vertical = 10.dp, horizontal = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Icon(ic, null, Modifier.size(22.dp), tint = if (on) p.bg else p.dim)
                    if (dot) Box(Modifier.size(7.dp).align(Alignment.TopEnd).clip(CircleShape).background(p.play))
                }
                AnimatedVisibility(on && !rail, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) { T(" " + S(key), color = p.bg, size = 12.sp, bold = true) }
            }
            else -> Column(m.clickable { go(i) }.padding(vertical = 6.dp, horizontal = if (rail) 10.dp else 0.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (s == Style.Cyber) Box(Modifier.padding(bottom = 5.dp).width(34.dp).height(2.dp).background(if (on) cyberYellow else Color.Transparent))
                Box(if (s == Style.Legacy) Modifier.clip(pill).background(if (on) p.a.copy(alpha = 0.16f) else Color.Transparent).padding(horizontal = 16.dp, vertical = 3.dp) else Modifier) {
                    Icon(ic, null, Modifier.size(24.dp), tint = tint)
                    if (dot) Box(Modifier.size(8.dp).align(Alignment.TopEnd).clip(CircleShape).background(p.play))
                }
                T((if (s == Style.Cyber) "//" else "") + S(key), color = tint, size = if (s == Style.Cyber) 10.sp else 11.sp, bold = on, upper = true)
            }
        }
    }

    val bg = when (s) {
        Style.Ascii -> Modifier.background(lerp(p.bg, p.deep, 0.12f)).then(if (rail) Modifier else Modifier.asciiTopRule(p.line))
        Style.Retro -> Modifier.background(p.deep).drawBehind { drawLine(p.dim, Offset(0f, 0f), Offset(if (rail) 0f else size.width, if (rail) size.height else 0f), 2.dp.toPx()) }
        Style.Cyber -> Modifier.background(p.bg.copy(alpha = 0.92f)).drawBehind { drawLine(p.a.copy(alpha = 0.6f), Offset(0f, 0f), Offset(if (rail) 0f else size.width, if (rail) size.height else 0f), 1.dp.toPx()) }
        Style.Zen -> Modifier.padding(horizontal = if (rail) 0.dp else 10.dp)
        Style.Cosmos -> Modifier.padding(horizontal = if (rail) 8.dp else 14.dp, vertical = 8.dp).clip(RoundedCornerShape(32.dp)).background(p.panel.copy(alpha = 0.8f)).border(1.dp, p.line.copy(alpha = 0.6f), RoundedCornerShape(32.dp))
        Style.Legacy, Style.Static -> Modifier.background(lerp(p.bg, p.deep, 0.35f))
    }
    if (rail) Column(Modifier.fillMaxHeight().width(if (s == Style.Retro || s == Style.Zen) 112.dp else 92.dp).then(bg)) { items.indices.forEach { Item(it, Modifier.weight(1f).fillMaxWidth()) } }
    else Row(Modifier.fillMaxWidth().then(bg).snowy(if (s == Style.Cosmos) RoundedCornerShape(32.dp) else androidx.compose.ui.graphics.RectangleShape).padding(vertical = if (s == Style.Retro) 0.dp else 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) { items.indices.forEach { Item(it, Modifier.weight(if (s == Style.Cosmos && Ui.tab == it) 2.2f else 1f)) } }
}

// ---------- the mini player ----------

@Composable
fun MiniPlayer() {
    val p = pal
    val s = sty
    val st by Player.state.collectAsState()
    val t = st.track ?: return
    val tick = frameTime()
    val frac = remember(tick) { if (Player.duration > 0) (Player.position / Player.duration).toFloat().coerceIn(0f, 1f) else 0f }
    val open = Modifier.clickable { Ui.player = true }
    val title = t.title
    val sub = t.artist.ifBlank { st.name }

    @Composable
    fun Buttons() {
        IconBtn(Icons.Rounded.SkipPrevious, size = 40.dp, onClick = { Player.prev() })
        Spacer(Modifier.width(4.dp))
        IconBtn(if (st.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, size = 40.dp, filled = s == Style.Cosmos || s == Style.Cyber, onClick = { Player.toggle() })
        Spacer(Modifier.width(4.dp))
        IconBtn(Icons.Rounded.SkipNext, size = 40.dp, onClick = { Player.next() })
    }
    when (s) {
        Style.Ascii -> Column(Modifier.fillMaxWidth().snowy().background(lerp(p.bg, p.deep, 0.12f)).asciiTopRule(p.line).then(open)) {
            Row(Modifier.padding(start = 10.dp, end = 6.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelThumb(t.cover, 40.dp); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    T((if (st.playing) "▶ " else "‖ ") + title, color = p.play, size = 14.sp, bold = true)
                    T(sub, color = p.dim, size = 12.sp)
                }
                Buttons()
            }
            AsciiBar(frac, Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp).height(16.dp), 11.sp)
        }
        Style.Retro -> Column(Modifier.fillMaxWidth().snowy().background(p.deep).then(open).drawBehind { drawLine(p.dim, Offset(0f, 0f), Offset(size.width, 0f), 2.dp.toPx()) }.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T((if (st.playing) "► " else "‖ ") + title.uppercase(), color = p.play, size = 14.sp, bold = true)
                    T(sub.uppercase(), color = p.dim, size = 12.sp)
                }
                Buttons()
            }
            Canvas(Modifier.fillMaxWidth().padding(top = 5.dp).height(8.dp)) { // [████░░░░]
                val n = 44; val gap = 2.dp.toPx(); val w = (size.width - gap * (n - 1)) / n
                for (k in 0 until n) drawRect(if (k / n.toFloat() < frac) p.a else p.dim.copy(alpha = 0.35f), Offset(k * (w + gap), 0f), Size(w, size.height))
            }
        }
        Style.Zen -> Column(Modifier.fillMaxWidth().snowy().then(open)) {
            Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawRect(p.dim.copy(alpha = 0.4f)); drawRect(p.text, size = Size(size.width * frac, size.height)) }
            Row(Modifier.padding(horizontal = 28.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { T(title, size = 15.sp); T(sub, color = p.dim, size = 12.sp) }
                Buttons()
            }
        }
        Style.Cosmos -> Box(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            Row(Modifier.fillMaxWidth().snowy(pill).clip(pill).background(p.panel.copy(alpha = 0.85f)).border(1.dp, p.a.copy(alpha = 0.45f), pill).then(open)
                .drawBehind { drawRect(Brush.horizontalGradient(listOf(p.a.copy(alpha = 0.28f), p.b.copy(alpha = 0.28f))), size = Size(size.width * frac, size.height)) }
                .padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.rotate(rememberSpin(st.playing, 9f))) { Thumb(t.cover, 44.dp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { T(title, size = 14.sp, bold = true); T(sub, color = p.dim, size = 12.sp) }
                Buttons()
            }
        }
        Style.Cyber -> Column(Modifier.fillMaxWidth().snowy().background(p.bg.copy(alpha = 0.92f)).then(open)) {
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                val n = 48; val gap = 2.dp.toPx(); val w = (size.width - gap * (n - 1)) / n
                for (k in 0 until n) drawRect(if (k / n.toFloat() < frac) (if (k % 12 == 11) cyberYellow else p.a) else p.deep, Offset(k * (w + gap), 0f), Size(w, size.height))
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumb(t.cover, 42.dp); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { T(title.uppercase(), size = 14.sp, bold = true); T("> $sub", color = p.a, size = 11.sp) }
                Buttons()
            }
        }
        Style.Legacy, Style.Static -> Column(Modifier.fillMaxWidth().snowy().background(lerp(p.bg, p.deep, 0.75f)).then(open)) {
            Canvas(Modifier.fillMaxWidth().height(2.dp)) { drawRect(Brush.horizontalGradient(listOf(p.a, p.b)), size = Size(size.width * frac, size.height)) }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumb(t.cover, 42.dp); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) { T(title, size = 14.sp, bold = true); T(sub, color = p.dim, size = 12.sp) }
                Buttons()
            }
        }
    }
}

// ---------- a row of a track list ----------

private fun kindLabel(k: String) = when (k) { "artist" -> S("kind.artist"); "album" -> S("kind.album"); "playlist" -> S("kind.playlist"); else -> "" }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(t: Track, index: Int = -1, current: Boolean = false, sub: String? = null, trailing: String? = null, onMore: (() -> Unit)? = null, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val p = pal
    val s = sty
    if (t.kind == "head") { Section(S(t.title)); return }
    val page = t.kind.isNotEmpty() // an artist, an album or a playlist: opens instead of playing
    val title = if (page && t.title.startsWith("sec.")) S(t.title) else t.title
    val under = sub ?: if (page) listOf(kindLabel(t.kind), t.artist, t.info).filter { it.isNotBlank() }.joinToString(" · ") else t.artist
    val dur = trailing ?: if (page) "" else if (t.duration > 0) fmtDur(t.duration.toDouble()) else ""
    val tag = when (t.source) { "yt" -> "YT" to Color(0xFFE8667A); "sc" -> "SC" to Color(0xFFF0A060); "sp" -> "SP" to Color(0xFF5FD38A); else -> null }
    val src = remember { MutableInteractionSource() }
    val click = Modifier.combinedClickable(src, ripple(), onClick = onClick, onLongClick = onLong ?: onMore)
    val base = Modifier.fillMaxWidth().appear(index)

    @Composable
    fun More() {
        if (page) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(22.dp), tint = p.dim)
        else if (onMore != null) IconBtn(Icons.Rounded.MoreVert, size = 36.dp, tint = if ((s == Style.Retro || s == Style.Ascii) && current) p.bg else p.dim, onClick = onMore)
    }
    when (s) {
        Style.Ascii -> { // a line of the terminal's list: the cursor line is inverted
            val ink = if (current) p.bg else p.text
            Row(base.background(if (current) p.a else Color.Transparent).then(click).padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T(if (current) "▶" else if (page) "+" else " ", Modifier.width(16.dp), color = ink, size = 13.sp, bold = true)
                if (index >= 0 && !page) { T("%02d".format(index + 1), color = if (current) p.bg else p.dim, size = 13.sp); Spacer(Modifier.width(8.dp)) }
                if (page) { PixelThumb(t.cover, 36.dp); Spacer(Modifier.width(10.dp)) }
                Column(Modifier.weight(1f)) {
                    T(title, color = ink, size = 14.sp, bold = current || page)
                    if (under.isNotEmpty()) T(under, color = if (current) p.bg else p.dim, size = 12.sp)
                }
                if (tag != null && !page) { T("[${tag.first}]", color = if (current) p.bg else tag.second, size = 11.sp); Spacer(Modifier.width(6.dp)) }
                T(dur, color = if (current) p.bg else p.dim, size = 12.sp)
                More()
            }
        }
        Style.Retro -> { // text mode: a number, the name, the time; the playing line is inverted
            val ink = if (current) p.bg else p.text
            Row(base.background(if (current) p.a else Color.Transparent).then(click).padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T(if (current) "►" else if (page) "+" else " ", Modifier.width(16.dp), color = ink, size = 13.sp, bold = true)
                if (index >= 0 && !page) { T("%02d".format(index + 1), color = if (current) p.bg else p.dim, size = 13.sp); Spacer(Modifier.width(10.dp)) }
                Column(Modifier.weight(1f)) {
                    T(title.uppercase(), color = ink, size = 14.sp, bold = current || page)
                    if (under.isNotEmpty()) T(under, color = if (current) p.bg else p.dim, size = 12.sp)
                }
                T(dur, color = if (current) p.bg else p.dim, size = 12.sp)
                More()
            }
        }
        Style.Zen -> Column(base.then(click).padding(horizontal = 28.dp)) {
            Row(Modifier.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page) { Thumb(t.cover, 40.dp, round = true); Spacer(Modifier.width(14.dp)) }
                Column(Modifier.weight(1f)) {
                    T((if (current) "● " else "") + title, color = if (current) p.a else p.text, size = 16.sp)
                    if (under.isNotEmpty()) androidx.compose.material3.Text(under, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(color = p.dim, fontSize = 12.sp, fontFamily = s.font, fontStyle = FontStyle.Italic))
                }
                T(dur, color = p.dim, size = 12.sp)
                More()
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(p.dim.copy(alpha = 0.3f)))
        }
        Style.Cosmos -> Box(base.padding(horizontal = 12.dp, vertical = 3.dp)) {
            val sh = RoundedCornerShape(22.dp)
            Row(Modifier.fillMaxWidth().clip(sh).background(if (current) Brush.horizontalGradient(listOf(p.a.copy(alpha = 0.30f), p.b.copy(alpha = 0.16f))) else Brush.horizontalGradient(listOf(p.panel.copy(alpha = 0.5f), p.panel.copy(alpha = 0.3f))))
                .border(1.dp, if (current) p.a.copy(alpha = 0.7f) else p.line.copy(alpha = 0.35f), sh).then(click).padding(start = 8.dp, end = 6.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumb(t.cover, 46.dp, round = true); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { T(title, color = if (current) p.play else p.text, bold = current, size = 15.sp); T(under, color = p.dim, size = 12.sp) }
                T(dur, color = if (current) p.play else p.dim, size = 12.sp)
                More()
            }
        }
        Style.Cyber -> Row(base.then(if (current) Modifier.background(Brush.horizontalGradient(listOf(cyberYellow.copy(alpha = 0.13f), Color.Transparent))) else Modifier)
            .drawBehind { drawRect(if (current) cyberYellow else p.c.copy(alpha = 0.35f), size = Size(3.dp.toPx(), size.height)) }.then(click).padding(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (index >= 0 && !page) { T("%04X".format(0x400 + index * 16), color = if (current) cyberYellow else p.dim, size = 11.sp); Spacer(Modifier.width(8.dp)) }
            Thumb(t.cover, 44.dp, round = t.kind == "artist"); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { T(title.uppercase(), color = if (current) cyberYellow else p.text, bold = true, size = 14.sp); T(under, color = p.a.copy(alpha = 0.8f), size = 11.sp) }
            if (dur.isNotEmpty()) T(dur, Modifier.border(1.dp, (if (current) cyberYellow else p.c).copy(alpha = 0.6f)).padding(horizontal = 5.dp, vertical = 1.dp), color = if (current) cyberYellow else p.dim, size = 11.sp)
            More()
        }
        Style.Legacy, Style.Static -> Row(base.then(if (current) Modifier.background(p.a.copy(alpha = 0.10f)) else Modifier).then(click).padding(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Thumb(t.cover, 46.dp, round = t.kind == "artist"); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { T(title, color = if (current) p.play else p.text, bold = current, size = 15.sp); T(under, color = p.dim, size = 12.sp) }
            if (tag != null && !page) { T(tag.first, color = tag.second, size = 11.sp, bold = true); Spacer(Modifier.width(8.dp)) }
            T(dur, color = if (current) p.play else p.dim, size = 12.sp)
            More()
        }
    }
}
