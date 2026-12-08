package com.mrsnowman.blankcloud.ui

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.background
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
)

/**
 * Adaptive: upright the cover sits on top and the controls under it; on its side the cover
 * goes left and the controls right. With [lyrics] on, the cover shrinks and the text takes the room.
 */
@Composable
fun DeckPane(d: Deck, modifier: Modifier = Modifier, lyrics: (@Composable (Modifier) -> Unit)? = null, extra: @Composable () -> Unit = {}) {
    val p = pal
    val tick = frameTime()
    val pos = remember(tick) { d.pos() }
    val frac = if (d.dur > 0) (pos / d.dur).toFloat().coerceIn(0f, 1f) else 0f
    val t = d.track
    @Composable
    fun Titles(center: Boolean) {
        Column(horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
            if (d.caption.isNotEmpty()) T(d.caption, color = p.dim, size = 12.sp, upper = true, spacing = 1.sp)
            T(t?.title ?: S("p.nothing"), color = p.text, size = 21.sp, bold = true, lines = 2, align = if (center) TextAlign.Center else null)
            T(t?.artist.orEmpty(), color = p.b, size = 15.sp)
        }
    }
    @Composable
    fun Controls() {
        SeekBar(pos, d.dur, onSeek = d.onSeek)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { T(fmtDur(pos), color = p.dim, size = 12.sp); T(fmtDur(d.dur), color = p.dim, size = 12.sp) }
        Spacer(Modifier.height(6.dp))
        Transport(d.playing, d.buffering, Modifier.fillMaxWidth(), onPrev = d.onPrev, onToggle = d.onToggle, onNext = d.onNext)
        Spacer(Modifier.height(10.dp))
        ModeRow(d.liked, d.wave, d.shuffle, d.repeat, Modifier.fillMaxWidth(), d.onLike, d.onWave, d.onShuffle, d.onRepeat)
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        if (wide) Row(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (lyrics != null) {
                Column(Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    // low screen: a small cover beside the titles leaves the room to the buttons
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        CoverArt(t?.cover.orEmpty(), d.playing && !d.buffering, Modifier.width(if (sty == Style.Retro) 120.dp else 76.dp), frac)
                        Spacer(Modifier.width(12.dp)); Titles(false)
                    }
                    Spacer(Modifier.height(4.dp)); Controls(); extra()
                }
                Spacer(Modifier.width(16.dp))
                lyrics(Modifier.weight(0.58f).fillMaxHeight())
            } else {
                Box(Modifier.weight(0.45f).fillMaxHeight(), contentAlignment = Alignment.Center) { CoverArt(t?.cover.orEmpty(), d.playing && !d.buffering, Modifier.fillMaxHeight(0.86f), frac) }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(0.55f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                    Titles(false); Spacer(Modifier.height(8.dp)); Controls(); extra()
                }
            }
        } else Column(Modifier.fillMaxSize().padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (lyrics != null) {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CoverArt(t?.cover.orEmpty(), d.playing && !d.buffering, Modifier.width(if (sty == Style.Retro) 150.dp else 92.dp), frac)
                    Spacer(Modifier.width(14.dp)); Titles(false)
                }
                lyrics(Modifier.weight(1f).fillMaxWidth())
                Controls()
            } else {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    // the cover never grows past the room it has: a short screen gets a smaller one
                    val ratio = if (sty == Style.Retro) 1.58f else 1f
                    val w = minOf(maxWidth * (if (sty == Style.Retro) 1f else 0.86f), maxHeight * 0.96f * ratio, 380.dp)
                    CoverArt(t?.cover.orEmpty(), d.playing && !d.buffering, Modifier.width(w), frac)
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
        onLike = { t?.let(Store::toggleLike) }, onWave = { Player.toggleWave() }, onShuffle = { Player.toggleShuffle() }, onRepeat = { Player.cycleRepeat(); Ui.say(S("p.rep" + Player.state.value.repeat)) })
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
        DeckPane(deck, Modifier.weight(1f), lyrics = if (Ui.karaoke) ({ m -> LyricsView(lyr, lyrState, { Player.position }, Player.duration, set.karaokeSize, m) }) else null) {
            if (!Ui.karaoke) { Spacer(Modifier.height(8.dp)); Visualizer(st.playing && !st.buffering, Modifier.fillMaxWidth().height(34.dp)) }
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
    val set by Store.settings.collectAsState()
    val info = remember { Player.eqInfo() }
    fun save(e: EqPreset) { Store.update { it.copy(eq = e) }; Player.applyEq(e) }
    val colors = SliderDefaults.colors(thumbColor = p.a, activeTrackColor = p.a, inactiveTrackColor = p.deep)
    ModalBottomSheet(onDismissRequest = { Ui.eq = false }, containerColor = lerp(p.bg, p.deep, 0.85f), contentColor = p.text) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(S("p.eq"), Modifier.weight(1f), color = p.a, size = 19.sp, bold = true, upper = true)
                Switch(set.eq.enabled, { save(set.eq.copy(enabled = it)) }, colors = SwitchDefaults.colors(checkedTrackColor = p.a, checkedThumbColor = p.bg, uncheckedTrackColor = p.deep, uncheckedThumbColor = p.dim))
            }
            if (info == null) { T(S("eq.na"), Modifier.padding(vertical = 20.dp), color = p.dim, lines = 3); return@Column }
            val bands = List(info.bands.size) { set.eq.bands.getOrElse(it) { 0 } }
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                eqPresets.forEach { (id, shape) ->
                    val on = set.eq.preset == id
                    T(S("eq.$id"), Modifier.clip(sty.btnShape).background(if (on) p.a else p.panel).clickable {
                        val lv = List(info.bands.size) { b -> (shape[(b * (shape.size - 1) / (info.bands.size - 1).coerceAtLeast(1))] * info.max).toInt() }
                        save(set.eq.copy(enabled = true, bands = lv, preset = id))
                    }.padding(horizontal = 11.dp, vertical = 7.dp), color = if (on) p.bg else p.dim, size = 13.sp, bold = on)
                }
            }
            info.bands.forEachIndexed { b, hz ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T(if (hz >= 1000) "%.0fk".format(hz / 1000f) else "$hz", Modifier.width(44.dp), color = p.dim, size = 12.sp)
                    Slider(bands[b].toFloat(), { v -> save(set.eq.copy(enabled = true, bands = bands.toMutableList().also { it[b] = v.toInt() }, preset = "custom")) },
                        Modifier.weight(1f), valueRange = info.min.toFloat()..info.max.toFloat(), colors = colors)
                    T("%+d dB".format(bands[b] / 100), Modifier.width(52.dp), color = p.text, size = 12.sp, align = TextAlign.End)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(S("eq.bass"), Modifier.width(110.dp), color = p.dim, size = 12.sp, lines = 2)
                Slider(set.eq.bass.toFloat(), { v -> save(set.eq.copy(enabled = true, bass = v.toInt())) }, Modifier.weight(1f), valueRange = 0f..1000f, colors = colors)
            }
        }
    }
}
