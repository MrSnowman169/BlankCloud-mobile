package com.mrsnowman.blankcloud.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrsnowman.blankcloud.BuildConfig
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.widget.BigWidget
import com.mrsnowman.blankcloud.widget.WideWidget
import com.mrsnowman.blankcloud.widget.Widgets
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.asImageBitmap
import com.mrsnowman.blankcloud.link.PcLink
import com.mrsnowman.blankcloud.player.Player

/*
 * Settings: a short list of three sections — Sound, Interface, Connection — each opening its own
 * page, and the version with the author at the very bottom.
 */

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Section(title)
    Panel(Modifier.padding(horizontal = 12.dp).fillMaxWidth()) { Column { content() } }
}

@Composable
private fun Page(title: String, back: String = "", content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Header(title, onBack = { Ui.setPage = back })
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SwitchRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val p = pal
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { T(title, size = 15.sp); if (sub.isNotEmpty()) T(sub, color = p.dim, size = 12.sp, lines = 3) }
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = p.a, checkedThumbColor = p.bg, uncheckedTrackColor = p.deep, uncheckedThumbColor = p.dim))
    }
}

@Composable
fun SettingsTab() {
    val noMove = still
    AnimatedContent(Ui.setPage, transitionSpec = {
        val dir = if (targetState.isEmpty()) -1 else 1
        maybe(noMove, (slideInHorizontally(tween(240)) { it / 5 * dir } + fadeIn(tween(240))) togetherWith (slideOutHorizontally(tween(180)) { -it / 5 * dir } + fadeOut(tween(150))))
    }, label = "settings") { page ->
        when (page) {
            "sound" -> SoundPage()
            "look" -> LookPage()
            "widgets" -> WidgetsPage()
            "link" -> LinkPage()
            else -> SettingsHome()
        }
    }
}

@Composable
private fun SettingsHome() {
    val p = pal
    val set by Store.settings.collectAsState()
    val online by PcLink.online.collectAsState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight), verticalArrangement = Arrangement.SpaceBetween) {
            Column {
                Header(S("tab.settings"))
                Spacer(Modifier.height(6.dp))
                RowItem(Icons.Rounded.GraphicEq, S("set.sound"), listOf(S("q." + set.quality), "${set.boost}%", if (set.eq.enabled) S("p.eq") else "").filter { it.isNotEmpty() }.joinToString(" · "), tint = p.a) { Ui.setPage = "sound" }
                RowItem(Icons.Rounded.Palette, S("set.look"), listOf(Style.of(set.style).title, themeTitle(set.theme), Lang.names[Lang.index]).joinToString(" · "), tint = p.b) { Ui.setPage = "look" }
                RowItem(Icons.Rounded.Wifi, S("set.link"), PcLink.active?.let { it.name + " · " + S(if (online) "pc.online" else "pc.offline") } ?: S("pc.none"), tint = p.play) { Ui.setPage = "link" }
                UpdateCard()
            }
            // three quick taps on the version turn something on; one more tap turns it off
            var taps by remember { mutableIntStateOf(0) }
            var last by remember { mutableLongStateOf(0L) }
            Column(Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) {
                val now = android.os.SystemClock.uptimeMillis()
                if (set.snow) { Store.update { it.copy(snow = false) }; taps = 0 }
                else {
                    taps = if (now - last < 1200) taps + 1 else 1
                    if (taps >= 3) { Store.update { it.copy(snow = true) }; taps = 0 }
                }
                last = now
            }.padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                T(S("set.version") + " " + BuildConfig.VERSION_NAME, color = p.dim, size = 13.sp)
                T("Made by MrSnowman", color = p.b, size = 13.sp, bold = true)
            }
        }
    }
}

@Composable
private fun SoundPage() {
    val p = pal
    val set by Store.settings.collectAsState()
    Page(S("set.sound")) {
        Group(S("set.quality")) {
            listOf("high", "medium", "low").forEach { q ->
                val on = set.quality == q
                Row(Modifier.fillMaxWidth().clickable { if (!on) { Store.update { it.copy(quality = q) }; Player.reload() } }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(20.dp).clip(CircleShape).border(2.dp, if (on) p.a else p.dim, CircleShape), contentAlignment = Alignment.Center) { if (on) Box(Modifier.size(10.dp).clip(CircleShape).background(p.a)) }
                    Spacer(Modifier.width(12.dp))
                    Column { T(S("q.$q"), size = 15.sp, bold = on); T(S("q.$q.note"), color = p.dim, size = 12.sp, lines = 2) }
                }
            }
            T(S("set.qualityNote"), color = p.dim, size = 12.sp, lines = 3)
        }
        Group(S("set.boost")) {
            var drag by remember { mutableStateOf<Float?>(null) }
            val v = drag ?: set.boost.toFloat()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(v, { drag = it; Player.applyBoost(it.toInt()) }, Modifier.weight(1f), valueRange = 100f..200f, steps = 19,
                    onValueChangeFinished = { drag?.let { d -> Store.update { it.copy(boost = d.toInt()) } }; drag = null },
                    colors = SliderDefaults.colors(thumbColor = if (v > 100f) p.play else p.a, activeTrackColor = if (v > 100f) p.play else p.a, inactiveTrackColor = p.deep, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent))
                T("${v.toInt()}%", Modifier.width(56.dp), color = if (v > 100f) p.play else p.text, size = 16.sp, bold = true, align = TextAlign.End)
            }
            T(S("set.boostNote"), color = p.dim, size = 12.sp, lines = 3)
        }
        Section(S("p.eq"))
        Panel(Modifier.padding(horizontal = 12.dp).fillMaxWidth()) { Column { EqPanel() } }
        T(S("l.formats"), Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = p.dim, size = 12.sp, lines = 3)
        Group(S("set.headphones")) {
            SwitchRow(S("set.pauseUnplug"), S("set.pauseUnplugNote"), set.pauseOnUnplug) { v -> Player.setPauseOnUnplug(v) }
        }
    }
}

fun themeTitle(name: String) = when (name) { "adapted" -> S("th.adapted"); "custom" -> S("th.custom"); else -> name }

/** A small picture of what a style looks like, drawn in the current colors. */
@Composable
private fun StyleCard(st: Style, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = pal
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(0.8f).clip(shape).background(p.bg).border(if (on) 2.dp else 1.dp, if (on) p.a else p.line, shape)) {
            val w = size.width; val h = size.height
            when (st) {
                Style.Legacy -> {
                    drawCircle(p.c, w * 0.26f, Offset(w / 2, h * 0.36f)); drawCircle(p.bg, w * 0.06f, Offset(w / 2, h * 0.36f))
                    for (k in 0..2) drawRoundRect(if (k == 0) p.a else p.deep, Offset(w * 0.14f, h * (0.68f + k * 0.09f)), Size(w * (0.72f - k * 0.14f), h * 0.045f), androidx.compose.ui.geometry.CornerRadius(6f))
                }
                Style.Static -> { // Legacy with a cover that faces you, and nothing but the bars moving
                    drawRoundRect(p.c, Offset(w * 0.26f, h * 0.14f), Size(w * 0.48f, w * 0.48f), androidx.compose.ui.geometry.CornerRadius(8f))
                    for (k in 0..6) drawRect(p.a, Offset(w * (0.16f + k * 0.1f), h * (0.74f - (k * 37 % 5) * 0.025f)), Size(w * 0.06f, h * (0.08f + (k * 37 % 5) * 0.025f)))
                }
                Style.Ascii -> { // a framed terminal: a pixel cover and lines of text
                    val sw = 1.5f
                    drawRect(p.dim, Offset(w * 0.06f, h * 0.05f), Size(w * 0.88f, h * 0.90f), style = Stroke(sw))
                    drawRect(p.dim, Offset(w * 0.09f, h * 0.075f), Size(w * 0.82f, h * 0.85f), style = Stroke(sw))
                    val n = 8; val cs = w * 0.44f / n
                    for (y in 0 until n) for (x in 0 until n) {
                        val f = ((x * 3 + y * 5) % 7) / 7f
                        drawRect(lerp(lerp(p.c, p.a, f), p.b, (y / n.toFloat()) * 0.6f), Offset(w * 0.28f + x * cs, h * 0.13f + y * cs), Size(cs, cs))
                    }
                    for (k in 0..2) drawRect(if (k == 0) p.a else p.dim, Offset(w * 0.16f, h * (0.62f + k * 0.09f)), Size(w * (0.62f - k * 0.12f), h * 0.04f))
                    for (k in 0..9) drawRect(if (k < 6) p.a else p.dim.copy(alpha = 0.5f), Offset(w * (0.16f + k * 0.068f), h * 0.86f), Size(w * 0.05f, h * 0.035f))
                }
                Style.Retro -> {
                    drawRect(p.a, Offset(w * 0.08f, h * 0.08f), Size(w * 0.84f, h * 0.13f))
                    for (k in 0..3) drawRect(if (k == 1) p.text else p.dim, Offset(w * 0.12f, h * (0.30f + k * 0.11f)), Size(w * (if (k == 1) 0.76f else 0.55f), h * 0.05f))
                    drawRect(p.dim, Offset(w * 0.08f, h * 0.80f), Size(w * 0.84f, h * 0.12f), style = Stroke(2f))
                    var y = 0f
                    while (y < h) { drawRect(Color.Black.copy(alpha = 0.22f), Offset(0f, y), Size(w, 2f)); y += 5f }
                }
                Style.Cyber -> {
                    var x = 0f
                    while (x < w) { drawLine(p.c.copy(alpha = 0.25f), Offset(x, 0f), Offset(x, h)); x += w / 6 }
                    drawLine(cyberYellow, Offset(w * 0.1f, h * 0.14f), Offset(w * 0.6f, h * 0.14f), 4f)
                    drawLine(p.a, Offset(w * 0.1f, h * 0.3f), Offset(w * 0.1f, h * 0.62f), 5f)
                    for (k in 0..2) drawRect(if (k == 0) cyberYellow else p.a.copy(alpha = 0.7f), Offset(w * 0.18f, h * (0.31f + k * 0.11f)), Size(w * (0.66f - k * 0.1f), h * 0.05f))
                    for (k in 0..7) drawRect(if (k < 5) p.a else p.deep, Offset(w * (0.1f + k * 0.1f), h * 0.8f), Size(w * 0.07f, h * 0.07f))
                }
                Style.Zen -> {
                    drawArc(p.text.copy(alpha = 0.8f), -200f, 320f, false, Offset(w * 0.25f, h * 0.16f), Size(w * 0.5f, w * 0.5f), style = Stroke(5f, cap = StrokeCap.Round))
                    drawLine(p.dim, Offset(w * 0.38f, h * 0.70f), Offset(w * 0.62f, h * 0.70f), 1.5f)
                    drawLine(p.dim.copy(alpha = 0.6f), Offset(w * 0.28f, h * 0.80f), Offset(w * 0.72f, h * 0.80f), 1.5f)
                }
                Style.Cosmos -> {
                    drawRect(Brush.radialGradient(listOf(lerp(p.bg, p.c, 0.5f), p.bg), Offset(w / 2, h * 0.36f), w * 0.8f))
                    drawCircle(Brush.linearGradient(listOf(p.a, p.b)), w * 0.2f, Offset(w / 2, h * 0.36f))
                    drawOval(p.text.copy(alpha = 0.5f), Offset(w * 0.14f, h * 0.30f), Size(w * 0.72f, h * 0.12f), style = Stroke(1.5f))
                    for (k in 0..8) drawCircle(p.text.copy(alpha = 0.7f), 1.6f, Offset(w * ((k * 37 % 90) / 100f + 0.05f), h * ((k * 53 % 90) / 100f + 0.05f)))
                    drawRoundRect(p.panel, Offset(w * 0.14f, h * 0.74f), Size(w * 0.72f, h * 0.13f), androidx.compose.ui.geometry.CornerRadius(20f))
                }
            }
        }
        T(st.title, Modifier.padding(top = 5.dp), color = if (on) p.a else p.dim, size = 10.sp, bold = on)
    }
}

@Composable
private fun LookPage() {
    val p = pal
    val set by Store.settings.collectAsState()
    val st by Player.state.collectAsState()
    var edit by remember { mutableStateOf(false) }
    Page(S("set.look")) {
        Spacer(Modifier.height(6.dp))
        RowItem(Icons.Rounded.Widgets, S("set.widgets"), widgetTitle(set.widgetStyle) + " · " + (if (set.widgetTheme == "auto") S("wg.auto") else themeTitle(set.widgetTheme)), tint = p.a) { Ui.setPage = "widgets" }
        Group(S("set.lang")) { Chips(Lang.codes.zip(Lang.names), set.lang.ifEmpty { Lang.codes[Lang.index] }) { c -> Store.update { it.copy(lang = c) } } }
        Group(S("set.theme")) {
            androidx.compose.foundation.layout.FlowRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                (themes + autoTheme(set.accent) + p.copy(name = "adapted")).forEach { th ->
                    val on = th.name == set.theme || (th.name == "custom" && themes.none { it.name == set.theme } && set.theme != "adapted")
                    Column(Modifier.clickable(remember { MutableInteractionSource() }, null) { Store.update { it.copy(theme = th.name) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(48.dp).clip(CircleShape).background(if (th.name == "adapted") Brush.sweepGradient(listOf(Color(0xFFFF6B6B), Color(0xFFFFD93D), Color(0xFF6BCB77), Color(0xFF4D96FF), Color(0xFFC77DFF), Color(0xFFFF6B6B))) else Brush.linearGradient(listOf(th.a, th.b, th.c)))
                            .border(if (on) 3.dp else 0.dp, if (on) p.text else Color.Transparent, CircleShape))
                        T(themeTitle(th.name), Modifier.padding(top = 4.dp), color = if (on) p.text else p.dim, size = 11.sp, bold = on)
                    }
                }
            }
            if (set.theme == "adapted") T(S("th.adaptedNote"), color = p.dim, size = 12.sp, lines = 3)
            Row(Modifier.fillMaxWidth().clickable { edit = true }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                T(S("set.accent"), Modifier.weight(1f), size = 15.sp)
                Box(Modifier.size(22.dp).clip(CircleShape).background(hex(set.accent))); Spacer(Modifier.width(8.dp)); T(set.accent, color = p.dim, size = 13.sp)
            }
        }
        Group(S("set.style")) {
            // seven styles: rows of four, so the pictures stay readable
            Style.entries.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { s -> StyleCard(s, s.id == set.style, Modifier.weight(1f)) { Store.update { it.copy(style = s.id) } } }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (set.style == Style.Static.id) T(S("set.staticNote"), color = p.dim, size = 12.sp, lines = 3)
            if (set.style == Style.Ascii.id) T(S("set.asciiNote"), color = p.dim, size = 12.sp, lines = 3)
            T(S("set.pcNote"), color = p.dim, size = 12.sp, lines = 3)
        }
        Group(S("set.viz")) {
            Chips(vizKinds.map { it to S("viz.$it") }, set.viz) { v -> Store.update { it.copy(viz = v) } }
            // the real thing: it moves when music plays
            val lv = rememberLevels(st.playing && !st.buffering)
            when (set.viz) {
                "off" -> {}
                "orb" -> Canvas(Modifier.fillMaxWidth().height(110.dp)) { lv.tick; drawOrb(lv, p, size.minDimension * 0.24f) }
                else -> Visualizer(lv, set.viz, Modifier.fillMaxWidth().padding(top = 6.dp).height(46.dp))
            }
            if (!st.playing) T(S("set.vizNote"), Modifier.padding(top = 6.dp), color = p.dim, size = 12.sp, lines = 2)
            Spacer(Modifier.height(6.dp))
            SwitchRow(S("set.live"), S("set.liveNote"), set.liveCover) { v -> Store.update { it.copy(liveCover = v) } }
            SwitchRow(S("set.recs"), S("set.recsNote"), set.recs) { v -> Store.update { it.copy(recs = v) }; if (v) com.mrsnowman.blankcloud.player.Recs.refresh() else com.mrsnowman.blankcloud.player.Recs.off() }
        }
    }
    if (edit) ColorDialog(set.accent, { edit = false }) { v -> edit = false; Store.update { it.copy(accent = v, theme = "custom") } }
}

private fun widgetTitle(id: String) = if (id == "auto") S("wg.auto") else Style.of(id).title

/** The home-screen widgets: their style and colors, their own or the app's, with a live picture of both. */
@Composable
private fun WidgetsPage() {
    val p = pal
    val set by Store.settings.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val rev by Widgets.revision.collectAsState()
    val d = androidx.compose.ui.platform.LocalDensity.current.density
    var wide by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var big by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(rev, set.widgetStyle, set.widgetTheme, set.style, set.theme, set.accent, set.snow) {
        wide = Widgets.preview(330, 92, d); big = Widgets.preview(190, 200, d)
    }
    Page(S("set.widgets"), back = "look") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            wide?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().aspectRatio(330f / 92f)) }
            big?.let { Image(it.asImageBitmap(), null, Modifier.width(190.dp).height(200.dp)) }
        }
        Group(S("wg.style")) {
            Chips(listOf("auto" to S("wg.auto")) + Style.entries.map { it.id to it.title }, set.widgetStyle) { v -> Store.update { it.copy(widgetStyle = v) } }
        }
        Group(S("wg.theme")) {
            Chips(listOf("auto" to S("wg.auto")) + (themes.map { it.name } + "custom" + "adapted").map { it to themeTitle(it) }, set.widgetTheme) { v -> Store.update { it.copy(widgetTheme = v) } }
            T(S("wg.note"), color = p.dim, size = 12.sp, lines = 4)
        }
        if (Widgets.canPin(ctx)) Group(S("wg.add")) {
            BigButton(S("wg.addWide"), icon = Icons.Rounded.Widgets) { Widgets.pin(ctx, WideWidget::class.java) }
            Spacer(Modifier.height(8.dp))
            BigButton(S("wg.addBig"), icon = Icons.Rounded.Widgets) { Widgets.pin(ctx, BigWidget::class.java) }
        }
    }
}

/** The paired computers: tap to make one active, rename it, forget it. */
@Composable
fun DeviceList(onPicked: () -> Unit = {}) {
    val p = pal
    val set by Store.settings.collectAsState()
    val online by PcLink.online.collectAsState()
    var rename by remember { mutableStateOf("") }
    var forget by remember { mutableStateOf("") }
    if (set.devices.isEmpty()) T(S("pc.none"), Modifier.padding(vertical = 8.dp), color = p.dim, size = 14.sp)
    set.devices.forEach { d ->
        val active = d.id == set.activeDevice
        Row(Modifier.fillMaxWidth().clickable { PcLink.activate(d.id); onPicked() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Computer, null, Modifier.size(24.dp), tint = if (active && online) p.play else if (active) p.a else p.dim)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                T(d.name, size = 16.sp, bold = active)
                T(listOf(d.hosts.firstOrNull().orEmpty(), if (active) S(if (online) "pc.online" else "pc.offline") else "").filter { it.isNotEmpty() }.joinToString(" · "), color = if (active && online) p.play else p.dim, size = 12.sp)
            }
            IconBtn(Icons.Rounded.Edit, size = 38.dp, tint = p.dim, desc = S("rename")) { rename = d.id }
            IconBtn(Icons.Rounded.Delete, size = 38.dp, tint = p.dim, desc = S("pc.forget")) { forget = d.id }
        }
    }
    set.devices.firstOrNull { it.id == rename }?.let { d -> InputDialog(S("rename"), S("name"), d.name, { rename = "" }) { n -> PcLink.rename(d.id, n); rename = "" } }
    set.devices.firstOrNull { it.id == forget }?.let { d -> PickDialog(S("pc.forgetAsk", d.name), listOf(S("pc.forget"), S("cancel")), { forget = "" }) { k -> if (k == 0) PcLink.forget(d.id); forget = "" } }
}

@Composable
private fun LinkPage() {
    val p = pal
    val set by Store.settings.collectAsState()
    val online by PcLink.online.collectAsState()
    val pc by PcLink.state.collectAsState()
    var edit by remember { mutableStateOf("") }
    Page(S("set.link")) {
        Group(S("set.keys")) {
            listOf("yt" to set.youtubeApiKey, "sc" to set.soundcloudClientId).forEach { (id, v) ->
                Row(Modifier.fillMaxWidth().clickable { edit = id }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(S("set.$id"), Modifier.weight(1f), size = 15.sp); T(S(if (v.isNotEmpty()) "set.set" else "set.unset"), color = if (v.isNotEmpty()) p.play else p.dim, size = 13.sp)
                }
            }
            T(S("set.keysNote"), color = p.dim, size = 12.sp, lines = 4)
        }
        Group(S("set.session")) {
            val d = PcLink.active
            if (d == null) T(S("pc.none"), color = p.dim, size = 14.sp)
            else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (online) p.play else p.dim)); Spacer(Modifier.width(10.dp))
                    T(d.name, Modifier.weight(1f), size = 16.sp, bold = true)
                    T(S(if (online) "pc.online" else "pc.offline"), color = if (online) p.play else p.dim, size = 13.sp)
                }
                T(listOfNotNull(PcLink.address.takeIf { it.isNotEmpty() }?.let { "$it:${d.port}" }, pc?.version?.takeIf { it.isNotEmpty() && online }?.let { "BlankCloud $it" },
                    pc?.track?.takeIf { online }?.display).joinToString(" · "), Modifier.padding(top = 4.dp), color = p.dim, size = 12.sp, lines = 2)
                Spacer(Modifier.height(8.dp))
                BigButton(S("set.reconnect")) { PcLink.start() }
            }
        }
        Group(S("pc.title")) {
            DeviceList()
            Spacer(Modifier.height(8.dp))
            BigButton(S("pc.add"), primary = true, icon = Icons.Rounded.QrCodeScanner) { Ui.scanAsk++ }
            Spacer(Modifier.height(8.dp))
            CodeEntry()
        }
        Group(S("set.help")) { ConnectHelp() }
    }
    when (edit) {
        "yt" -> InputDialog(S("set.yt"), "AIza…", set.youtubeApiKey, { edit = "" }) { v -> edit = ""; Store.update { it.copy(youtubeApiKey = v) } }
        "sc" -> InputDialog(S("set.sc"), "client_id", set.soundcloudClientId, { edit = "" }) { v -> edit = ""; Store.update { it.copy(soundcloudClientId = v) } }
    }
}
