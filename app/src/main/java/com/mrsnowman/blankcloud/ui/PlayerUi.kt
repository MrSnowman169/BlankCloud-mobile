package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mrsnowman.blankcloud.data.EqPreset
import com.mrsnowman.blankcloud.data.Store
import com.mrsnowman.blankcloud.data.Track
import com.mrsnowman.blankcloud.net.Sources
import com.mrsnowman.blankcloud.player.Local
import com.mrsnowman.blankcloud.player.Player

/** Everything a "now playing" screen shows and does — the phone's own player and the PC remote share it. */
class Deck(
    val track: Track?, val playing: Boolean, val buffering: Boolean, val pos: () -> Double, val dur: Double,
    val liked: Boolean, val wave: Boolean, val shuffle: Boolean, val repeat: Int, val caption: String,
    val onToggle: () -> Unit, val onPrev: () -> Unit, val onNext: () -> Unit, val onSeek: (Double) -> Unit,
    val onLike: () -> Unit, val onWave: () -> Unit, val onShuffle: () -> Unit, val onRepeat: () -> Unit,
    val onArtist: (() -> Unit)? = null,
)

/**
 * Adaptive: upright the cover sits on top and the controls under it; on its side the cover
 * goes left and the controls right. With [lyrics] on, the cover shrinks and the text takes the room.
 */
@Composable
fun DeckPane(d: Deck, modifier: Modifier = Modifier, lyrics: (@Composable (Modifier) -> Unit)? = null, lv: Levels? = null, live0: Boolean = false, orb: Boolean = false, extra: @Composable () -> Unit = {}) {
    val p = pal
    val tick = frameTime()
    val pos = remember(tick) { d.pos() }
    val frac = if (d.dur > 0) (pos / d.dur).toFloat().coerceIn(0f, 1f) else 0f
    val t = d.track
    val noMove = still
    // the Static style: the cover faces you and stays, it neither spins nor jumps to the beat
    val spin = d.playing && !d.buffering && !noMove
    val live = live0 && !noMove
    @Composable
    fun Titles(center: Boolean, small: Boolean = false) {
        // a new track: the old title leaves upwards, the new one rises into its place
        androidx.compose.animation.AnimatedContent(t, transitionSpec = {
            maybe(noMove, (androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(300)) { it / 2 } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(300))) togetherWith
                (androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(200)) { -it / 2 } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160))))
        }, contentKey = { it?.key }, label = "titles") { tr ->
            Column(if (center) Modifier.fillMaxWidth() else Modifier, horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
                if (d.caption.isNotEmpty() && !small) T(d.caption, color = p.dim, size = 12.sp, upper = true, spacing = 1.sp)
                T(tr?.title ?: S("p.nothing"), color = p.text, size = if (small) 17.sp else 21.sp, bold = true, lines = if (small) 1 else 2, align = if (center) TextAlign.Center else null)
                T(tr?.artist.orEmpty(), (if (d.onArtist != null && tr != null && tr.artist.isNotBlank()) Modifier.clickable { d.onArtist.invoke() } else Modifier).padding(vertical = 2.dp), color = p.b, size = if (small) 13.sp else 15.sp)
            }
        }
    }
    @Composable
    fun Controls(compact: Boolean = false) {
        SeekBar(pos, d.dur, onSeek = d.onSeek)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { T(fmtDur(pos), color = p.dim, size = 12.sp); T(fmtDur(d.dur), color = p.dim, size = 12.sp) }
        Spacer(Modifier.height(if (compact) 0.dp else 6.dp))
        Transport(d.playing, d.buffering, Modifier.fillMaxWidth(), big = if (compact) 56.dp else 68.dp, onPrev = d.onPrev, onToggle = d.onToggle, onNext = d.onNext)
        if (!compact) {
            Spacer(Modifier.height(10.dp))
            ModeRow(d.liked, d.wave, d.shuffle, d.repeat, Modifier.fillMaxWidth(), d.onLike, d.onWave, d.onShuffle, d.onRepeat)
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        if (wide) Row(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (lyrics != null) {
                // karaoke on its side: the text owns the larger half and stands in its middle
                Column(Modifier.weight(0.38f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CoverArt(t?.cover.orEmpty(), spin, Modifier.width(if (sty == Style.Retro) 110.dp else 64.dp), frac, lv = lv, live = live)
                        Spacer(Modifier.width(12.dp)); Titles(false, small = true)
                    }
                    Spacer(Modifier.height(4.dp)); Controls(compact = true); extra()
                }
                Spacer(Modifier.width(12.dp))
                lyrics(Modifier.weight(0.62f).fillMaxHeight())
            } else {
                Box(Modifier.weight(0.45f).fillMaxHeight(), contentAlignment = Alignment.Center) { CoverArt(t?.cover.orEmpty(), spin, Modifier.fillMaxHeight(0.86f), frac, lv = lv, live = live, orb = orb) }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(0.55f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                    Titles(false); Spacer(Modifier.height(8.dp)); Controls(); extra()
                }
            }
        } else Column(Modifier.fillMaxSize().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (lyrics != null) {
                // karaoke: a thin line of what plays on top, the controls below, and all the room between is the text
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    CoverArt(t?.cover.orEmpty(), spin, Modifier.width(if (sty == Style.Retro) 92.dp else 54.dp), frac, lv = lv, live = live)
                    Spacer(Modifier.width(12.dp)); Titles(false, small = true)
                }
                lyrics(Modifier.weight(1f).fillMaxWidth())
                Controls(compact = true)
            } else {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    // the cover never grows past the room it has: a short screen gets a smaller one
                    val ratio = if (sty == Style.Retro) 1.58f else 1f
                    val w = minOf(maxWidth * (if (sty == Style.Retro) 1f else 0.86f), maxHeight * 0.96f * ratio, 380.dp)
                    CoverArt(t?.cover.orEmpty(), spin, Modifier.width(w), frac, lv = lv, live = live, orb = orb)
                }
                Titles(true); Spacer(Modifier.height(10.dp)); Controls()
            }
            extra()
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun PlayerScreen() {
    val p = pal
    val st by Player.state.collectAsState()
    val lib by Store.library.collectAsState()
    val set by Store.settings.collectAsState()
    val jobs by Local.jobs.collectAsState()
    val t = st.track
    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { kb?.hide() }
    var lyr by remember { mutableStateOf<Sources.Lyrics?>(null) }
    var lyrState by remember { mutableStateOf("none") }
    LaunchedEffect(t?.key, Ui.karaoke) {
        if (t == null || !Ui.karaoke) return@LaunchedEffect
        lyr = null; lyrState = "loading"
        lyr = runCatching { Sources.lyrics(t, if (t.duration > 0) t.duration.toDouble() else Player.duration) }.getOrNull()
        lyrState = if (lyr == null) "none" else "ok"
    }
    LaunchedEffect(st.error) { if (st.error.isNotEmpty()) Ui.say(S("p.fail", st.error)) }
    val deck = Deck(t, st.playing, st.buffering, { Player.position }, Player.duration, t != null && lib.playlists.first().tracks.any { it.key == t.key },
        st.wave, st.shuffle, st.repeat, if (st.wave) "≈ " + S("p.wave") else st.name,
        onToggle = { Player.toggle() }, onPrev = { Player.prev() }, onNext = { Player.next() }, onSeek = { Player.seek(it) },
        onLike = { t?.let(Store::toggleLike) }, onWave = { Player.toggleWave() }, onShuffle = { Player.toggleShuffle() }, onRepeat = { Player.cycleRepeat(); Ui.say(S("p.rep" + Player.state.value.repeat)) },
        onArtist = { t?.let(::openArtist) })
    val lv = rememberLevels(st.playing && !st.buffering)
    // the pulsar needs a round cover to go around: the cassette of Retro gets bars instead
    val viz = if (set.viz == "orb" && sty == Style.Retro) "bars" else set.viz
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icons.Rounded.ExpandMore, onClick = { Ui.player = false; Ui.karaoke = false })
            Spacer(Modifier.weight(1f))
            if (Ui.karaoke) {
                IconBtn(Icons.Rounded.TextDecrease, tint = p.dim) { Store.update { it.copy(karaokeSize = (it.karaokeSize - 1).coerceAtLeast(1)) } }
                IconBtn(Icons.Rounded.TextIncrease, tint = p.dim) { Store.update { it.copy(karaokeSize = (it.karaokeSize + 1).coerceAtMost(4)) } }
            }
            IconBtn(Icons.Rounded.Lyrics, on = Ui.karaoke, desc = S("p.karaoke")) { Ui.karaoke = !Ui.karaoke }
            IconBtn(Icons.AutoMirrored.Rounded.QueueMusic, desc = S("p.queue")) { Ui.queue = true }
            IconBtn(Icons.Rounded.Equalizer, on = set.eq.enabled, desc = S("p.eq")) { Ui.eq = true }
            if (t != null && !t.isLocal) IconBtn(Icons.Rounded.Download, tint = if (jobs.containsKey(t.key)) p.play else p.text, desc = S("m.download")) {
                if (!jobs.containsKey(t.key)) Local.download(t) { ok -> Ui.say(S(if (ok) "m.downloaded" else "m.downloadFail", t.title)) }
            }
        }
        DeckPane(deck, Modifier.weight(1f), lyrics = if (Ui.karaoke) ({ m -> LyricsView(lyr, lyrState, { Player.position }, Player.duration, set.karaokeSize, m) { Player.seek(it) } }) else null,
            lv = lv, live0 = set.liveCover, orb = viz == "orb") {
            if (!Ui.karaoke && viz != "off" && viz != "orb") { Spacer(Modifier.height(8.dp)); Visualizer(lv, viz, Modifier.fillMaxWidth().height(46.dp)) }
        }
    }
    if (Ui.queue) QueueSheet(st.queue, st.index, onDismiss = { Ui.queue = false }) { Player.jump(it) }
    if (Ui.eq) EqSheet()
}

/** The queue: what was played above, the current track, what comes next below. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(queue: List<Track>, index: Int, onDismiss: () -> Unit, onJump: (Int) -> Unit) {
    val p = pal
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (index - 2).coerceAtLeast(0))
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = lerp(p.bg, p.deep, 0.85f), contentColor = p.text) {
        T(S("p.queue") + "  " + (index + 1).coerceAtLeast(0) + " / " + queue.size, Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = p.a, size = 17.sp, bold = true, upper = true)
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding(), state = list) {
            itemsIndexed(queue) { i, t ->
                if (i == 0 && index > 0) T(S("p.before"), Modifier.padding(start = 16.dp, top = 6.dp), color = p.dim, size = 11.sp, bold = true, upper = true)
                if (i == index + 1) T(S("p.next"), Modifier.padding(start = 16.dp, top = 10.dp), color = p.dim, size = 11.sp, bold = true, upper = true)
                Box(Modifier.then(if (i < index) Modifier.background(androidx.compose.ui.graphics.Color.Transparent) else Modifier)) {
                    TrackRow(t, i, current = i == index, sub = if (i < index) "✓ " + t.artist else null) { onJump(i) }
                }
            }
        }
    }
}

private val eqPresets: List<Pair<String, List<Float>>> = listOf(
    // shape over the bands from low to high, −1…1 of the device's range
    "flat" to listOf(0f, 0f, 0f, 0f, 0f), "bassP" to listOf(0.6f, 0.35f, 0f, 0f, 0.1f), "vocal" to listOf(-0.2f, 0.1f, 0.45f, 0.35f, 0f),
    "treble" to listOf(0f, 0f, 0.1f, 0.4f, 0.6f), "rock" to listOf(0.45f, 0.2f, -0.15f, 0.25f, 0.45f),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqSheet() {
    val p = pal
    ModalBottomSheet(onDismissRequest = { Ui.eq = false }, containerColor = lerp(p.bg, p.deep, 0.85f), contentColor = p.text) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 16.dp)) { EqPanel() }
    }
}

/**
 * The equalizer as a picture: every band is a handle on one curve. Drag a handle (or anywhere in
 * its column) up and down; the curve and the glow under it follow.
 */
@Composable
fun EqPanel() {
    val p = pal
    val set by Store.settings.collectAsState()
    val info = remember { Player.eqInfo() }
    fun save(e: EqPreset) { Store.update { it.copy(eq = e) }; Player.applyEq(e) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        T(S("p.eq"), Modifier.weight(1f), color = p.a, size = 19.sp, bold = true, upper = true)
        Switch(set.eq.enabled, { save(set.eq.copy(enabled = it)) }, colors = SwitchDefaults.colors(checkedTrackColor = p.a, checkedThumbColor = p.bg, uncheckedTrackColor = p.deep, uncheckedThumbColor = p.dim))
    }
    if (info == null) { T(S("eq.na"), Modifier.padding(vertical = 20.dp), color = p.dim, lines = 3); return }
    val n = info.bands.size
    val bands = List(n) { set.eq.bands.getOrElse(it) { 0 } }
    Chips(eqPresets.map { it.first to S("eq." + it.first) } + if (set.eq.preset == "custom") listOf("custom" to S("eq.custom")) else emptyList(), if (set.eq.enabled) set.eq.preset else "") { id ->
        val shape = eqPresets.firstOrNull { it.first == id }?.second ?: return@Chips
        save(set.eq.copy(enabled = true, bands = List(n) { b -> (shape[(b * (shape.size - 1) / (n - 1).coerceAtLeast(1))] * info.max).toInt() }, preset = id))
    }
    val on = set.eq.enabled
    val span = (info.max - info.min).toFloat().coerceAtLeast(1f)
    // eased towards the saved levels: a preset reshapes the curve instead of jumping
    val shown = bands.map { androidx.compose.animation.core.animateFloatAsState(it.toFloat(), androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 300f), label = "eq").value }
    Row(Modifier.fillMaxWidth()) { bands.forEach { T("%+d".format(it / 100), Modifier.weight(1f), color = if (on) p.text else p.dim, size = 12.sp, align = TextAlign.Center) } }
    androidx.compose.foundation.Canvas(
        Modifier.fillMaxWidth().height(190.dp).padding(vertical = 4.dp).pointerInput(n, info.min, info.max) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val b = (down.position.x / (size.width / n.toFloat())).toInt().coerceIn(0, n - 1)
                // only a touch on a handle moves it: anywhere else the page scrolls as usual
                val handleY = 14.dp.toPx() + (size.height - 28.dp.toPx()) * (1f - ((Store.s.eq.bands.getOrElse(b) { 0 }) - info.min) / span)
                if (kotlin.math.abs(down.position.y - handleY) > 30.dp.toPx()) return@awaitEachGesture
                fun put(y: Float) {
                    val pad = 14.dp.toPx()
                    val f = 1f - ((y - pad) / (size.height - 2 * pad)).coerceIn(0f, 1f)
                    val v = ((info.min + f * span) / 50f).toInt() * 50 // steps of half a decibel
                    val cur = Store.s.eq
                    val lv = List(n) { cur.bands.getOrElse(it) { 0 } }.toMutableList().also { it[b] = if (kotlin.math.abs(v) < 60) 0 else v }
                    save(cur.copy(enabled = true, bands = lv, preset = "custom"))
                }
                down.consume(); put(down.position.y)
                drag(down.id) { ch -> ch.consume(); put(ch.position.y) }
            }
        }
    ) {
        val pad = 14.dp.toPx()
        val h = size.height - 2 * pad
        val cw = size.width / n
        fun x(i: Int) = cw * (i + 0.5f)
        fun y(v: Float) = pad + h * (1f - (v - info.min) / span)
        val zero = y(0f)
        val ink = if (on) p.a else p.dim
        // the grid: the 0 dB line and a quiet column under every band
        for (i in 0 until n) drawLine(p.deep, Offset(x(i), pad), Offset(x(i), pad + h), 3.dp.toPx(), StrokeCap.Round)
        drawLine(p.dim.copy(alpha = 0.5f), Offset(0f, zero), Offset(size.width, zero), 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        val line = androidx.compose.ui.graphics.Path()
        line.moveTo(0f, y(shown[0]))
        line.lineTo(x(0), y(shown[0]))
        for (i in 1 until n) { val mx = (x(i - 1) + x(i)) / 2; line.cubicTo(mx, y(shown[i - 1]), mx, y(shown[i]), x(i), y(shown[i])) }
        line.lineTo(size.width, y(shown[n - 1]))
        val area = androidx.compose.ui.graphics.Path().apply { addPath(line); lineTo(size.width, zero); lineTo(0f, zero); close() }
        drawPath(area, Brush.verticalGradient(listOf(ink.copy(alpha = 0.35f), ink.copy(alpha = 0.05f), ink.copy(alpha = 0.35f)), pad, pad + h))
        drawPath(line, if (on) Brush.horizontalGradient(listOf(p.a, p.b)) else androidx.compose.ui.graphics.SolidColor(p.dim), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        for (i in 0 until n) {
            drawLine(ink.copy(alpha = 0.7f), Offset(x(i), zero), Offset(x(i), y(shown[i])), 3.dp.toPx(), StrokeCap.Round)
            drawCircle(p.bg, 10.dp.toPx(), Offset(x(i), y(shown[i])))
            drawCircle(if (on) lerp(p.a, p.b, i / (n - 1f).coerceAtLeast(1f)) else p.dim, 8.dp.toPx(), Offset(x(i), y(shown[i])))
            drawCircle(p.bg, 3.dp.toPx(), Offset(x(i), y(shown[i])))
        }
    }
    Row(Modifier.fillMaxWidth()) { info.bands.forEach { hz -> T(if (hz >= 1000) "%.0fk".format(hz / 1000f) else "$hz", Modifier.weight(1f), color = p.dim, size = 12.sp, align = TextAlign.Center) } }
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        T(S("eq.bass"), Modifier.width(110.dp), color = p.dim, size = 13.sp, lines = 2)
        Slider(set.eq.bass.toFloat(), { v -> save(set.eq.copy(enabled = true, bass = v.toInt())) }, Modifier.weight(1f), valueRange = 0f..1000f,
            colors = SliderDefaults.colors(thumbColor = p.a, activeTrackColor = p.a, inactiveTrackColor = p.deep))
    }
}
